package leroidesafk.mccinfo.client.chat;

import com.mojang.blaze3d.platform.InputConstants;
import leroidesafk.mccinfo.client.ModConfig;
import leroidesafk.mccinfo.client.PrivateKeys;
import leroidesafk.mccinfo.client.items.CosmeticPreview;
import leroidesafk.mccinfo.client.items.NeuItems;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Inspect and Focus on player names in the chat
public final class ChatPlayers {
	private static final FontDescription ICON_FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("mcc", "icon"));
	private static final FontDescription PADDING_FONT = new FontDescription.Resource(Identifier.withDefaultNamespace("padding"));
	private static final int MIN_NAME = 3;
	private static final int MAX_NAME = 16;

	private record Hovered(String name, Component title) {
	}

	private static Hovered hovered;
	private static Hovered nextHovered;

	private ChatPlayers() {
	}

	static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof ChatScreen) {
				ScreenEvents.afterForeground(screen).register((current, graphics, mouseX, mouseY, a) -> tooltip(graphics, mouseX, mouseY));
				ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> !keyPressed(event));
			}
		});
	}

	static boolean enabled() {
		return ModChat.available() && ModConfig.get().chatInspect;
	}

	private static boolean inspectBound() {
		PrivateKeys.Key key = PrivateKeys.INSPECT_PLAYER;
		return key.usable() && !key.key().equals(InputConstants.UNKNOWN);
	}

	private static boolean focusEnabled() {
		PrivateKeys.Key key = PrivateKeys.FOCUS_PLAYER;
		return enabled() && ModConfig.get().chatFocusClick && ModChat.focusEnabled() && key.usable() && !key.key().equals(InputConstants.UNKNOWN);
	}

	// Player name under the mouse: head icons, padding, then the name
	static void line(GuiMessage.Line line, float mouseX) {
		if (!enabled()) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		List<Style> styles = new ArrayList<>();
		List<Integer> codepoints = new ArrayList<>();
		List<Float> lefts = new ArrayList<>();
		float[] x = {0.0F};
		line.content().accept((index, style, codepoint) -> {
			styles.add(style);
			codepoints.add(codepoint);
			lefts.add(x[0]);
			x[0] += font.width(FormattedCharSequence.codepoint(codepoint, style));
			return true;
		});
		int count = styles.size();
		for (int i = 0; i < count; i++) {
			if (!PADDING_FONT.equals(styles.get(i).getFont())) {
				continue;
			}
			int start = i;
			while (start > 0 && ICON_FONT.equals(styles.get(start - 1).getFont())) {
				start--;
			}
			int nameStart = i + 1;
			while (nameStart < count && PADDING_FONT.equals(styles.get(nameStart).getFont())) {
				nameStart++;
			}
			int nameEnd = nameStart;
			while (nameEnd < count && nameChar(styles.get(nameEnd), codepoints.get(nameEnd))) {
				nameEnd++;
			}
			if (start == i || nameEnd - nameStart < MIN_NAME || nameEnd - nameStart > MAX_NAME) {
				i = nameStart - 1;
				continue;
			}
			int end = nameEnd;
			while (end < count && ICON_FONT.equals(styles.get(end).getFont())) {
				end++;
			}
			float right = end < count ? lefts.get(end) : x[0];
			if (mouseX >= lefts.get(start) && mouseX < right) {
				StringBuilder name = new StringBuilder();
				MutableComponent title = Component.empty();
				for (int k = start; k < end; k++) {
					if (k >= nameStart && k < nameEnd) {
						name.appendCodePoint(codepoints.get(k));
					}
					title.append(Component.literal(Character.toString(codepoints.get(k)))
							.withStyle(styles.get(k).withHoverEvent(null).withClickEvent(null).withInsertion(null)));
				}
				nextHovered = new Hovered(name.toString(), title);
			}
			i = end - 1;
		}
	}

	private static boolean nameChar(Style style, int codepoint) {
		return FontDescription.DEFAULT.equals(style.getFont())
				&& (codepoint >= 'a' && codepoint <= 'z' || codepoint >= 'A' && codepoint <= 'Z' || codepoint >= '0' && codepoint <= '9' || codepoint == '_');
	}

	private static List<Component> actionLines() {
		List<Component> lines = new ArrayList<>();
		if (inspectBound()) {
			lines.add(CosmeticPreview.actionLine(PrivateKeys.INSPECT_PLAYER, "Inspect"));
		}
		if (focusEnabled()) {
			lines.add(CosmeticPreview.actionLine(PrivateKeys.FOCUS_PLAYER, "Focus"));
		}
		return lines;
	}

	// Name and its key lines
	private static void tooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		hovered = enabled() ? nextHovered : null;
		nextHovered = null;
		if (hovered == null) {
			return;
		}
		List<Component> actions = actionLines();
		if (actions.isEmpty()) {
			hovered = null;
			return;
		}
		List<FormattedCharSequence> lines = new ArrayList<>();
		lines.add(hovered.title().getVisualOrderText());
		lines.add(FormattedCharSequence.EMPTY);
		actions.forEach(action -> lines.add(action.getVisualOrderText()));
		Minecraft client = Minecraft.getInstance();
		graphics.setTooltipForNextFrame(client.font, lines, Optional.empty(), DefaultTooltipPositioner.INSTANCE, mouseX, mouseY, true, null);
		NeuItems.pointer(graphics);
	}

	public static boolean mouseClicked(MouseButtonEvent event) {
		if (hovered == null || !enabled()) {
			return false;
		}
		if (inspectBound() && PrivateKeys.INSPECT_PLAYER.matchesMouse(event)) {
			inspect(hovered.name());
			return true;
		}
		if (focusEnabled() && PrivateKeys.FOCUS_PLAYER.matchesMouse(event)) {
			ModChat.focusPlayer(hovered.name());
			return true;
		}
		return false;
	}

	private static boolean keyPressed(KeyEvent event) {
		if (hovered == null || !enabled()) {
			return false;
		}
		if (inspectBound() && PrivateKeys.INSPECT_PLAYER.matches(event)) {
			inspect(hovered.name());
			return true;
		}
		if (focusEnabled() && PrivateKeys.FOCUS_PLAYER.matches(event)) {
			ModChat.focusPlayer(hovered.name());
			return true;
		}
		return false;
	}

	private static void inspect(String name) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) {
			return;
		}
		NeuItems.clickSound();
		client.player.connection.sendCommand("inspect " + name);
	}
}
