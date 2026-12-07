package leroidesafk.mccinfo.client.parkour;

import leroidesafk.mccinfo.Mccinfo;
import leroidesafk.mccinfo.client.MccIsland;
import leroidesafk.mccinfo.client.ModConfig;
import leroidesafk.mccinfo.client.items.BetterItemAmounts;
import leroidesafk.mccinfo.client.items.SlotIndicators;
import leroidesafk.mccinfo.client.relay.Permissions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DojoMedals {
	private static final String DOJO_TITLE = "PARKOUR WARRIOR DOJO";
	private static final Pattern MEDALS_LINE = Pattern.compile("^Medals:\\D*(\\d+)");
	// Difficulty glyphs of the lore and their medal icons
	private static final String STANDARD_GLYPH = "";
	private static final String ADVANCED_GLYPH = "";
	private static final String EXPERT_GLYPH = "";
	private static final int STANDARD_ICON = 0;
	private static final int ADVANCED_ICON = 1;
	private static final int EXPERT_ICON = 2;
	private static final Identifier TEXTURE = Mccinfo.id("textures/gui/ui/medals.png");
	private static final int TEXTURE_SIZE = 16;
	private static final int ICON_SIZE = 8;
	private static final int ICONS_PER_ROW = TEXTURE_SIZE / ICON_SIZE;
	private static final float TEXEL_PIXELS = 3.0F;
	private static final int OFFSET_TEXELS = 2;

	private DojoMedals() {
	}

	// Best difficulty icon and medal amount of a course
	public static void extractSlot(GuiGraphicsExtractor graphics, Slot slot) {
		ModConfig config = ModConfig.get();
		if (!config.dojoMedalIcons && !config.dojoMedalAmounts || slot.getItem().isEmpty() || !MccIsland.isConnected()
				|| !Permissions.has(Permissions.Perm.UTILS) || !inDojo()) {
			return;
		}
		ItemLore lore = slot.getItem().get(DataComponents.LORE);
		if (lore == null) {
			return;
		}
		int icon = -1;
		int medals = -1;
		for (Component line : lore.lines()) {
			String text = line.getString().strip();
			if (text.contains(EXPERT_GLYPH)) {
				icon = EXPERT_ICON;
			} else if (text.contains(ADVANCED_GLYPH)) {
				icon = ADVANCED_ICON;
			} else if (text.contains(STANDARD_GLYPH)) {
				icon = STANDARD_ICON;
			}
			Matcher matcher = MEDALS_LINE.matcher(text);
			if (matcher.find()) {
				try {
					medals = Integer.parseInt(matcher.group(1));
				} catch (NumberFormatException ignored) {
					medals = -1;
				}
			}
		}
		if (config.dojoMedalIcons && icon >= 0) {
			extractIcon(graphics, slot, icon);
		}
		if (config.dojoMedalAmounts && medals >= 0) {
			BetterItemAmounts.extractMedals(graphics, Minecraft.getInstance().font, medals, slot.x, slot.y);
		}
	}

	private static boolean inDojo() {
		Screen screen = Minecraft.getInstance().gui.screen();
		return screen != null && screen.getTitle().getString().toUpperCase(Locale.ROOT).contains(DOJO_TITLE);
	}

	// Icon sticking out of the top left corner
	private static void extractIcon(GuiGraphicsExtractor graphics, Slot slot, int icon) {
		int guiScale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		float texel = SlotIndicators.texelPixels(TEXEL_PIXELS, guiScale);
		float offset = OFFSET_TEXELS * texel;
		graphics.pose().pushMatrix();
		graphics.pose().translate(Math.round(slot.x * guiScale - offset) / (float) guiScale, Math.round(slot.y * guiScale - offset) / (float) guiScale);
		graphics.pose().scale(texel / guiScale, texel / guiScale);
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, icon % ICONS_PER_ROW * ICON_SIZE, icon / ICONS_PER_ROW * ICON_SIZE, ICON_SIZE, ICON_SIZE,
				TEXTURE_SIZE, TEXTURE_SIZE);
		graphics.pose().popMatrix();
	}
}
