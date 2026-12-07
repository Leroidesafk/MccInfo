package leroidesafk.mccinfo.client.quests;

import leroidesafk.mccinfo.Mccinfo;
import leroidesafk.mccinfo.client.ModConfig;
import leroidesafk.mccinfo.client.gui.OverlayStyle;
import leroidesafk.mccinfo.client.items.SlotIndicators;
import leroidesafk.mccinfo.client.relay.Permissions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LoginStreak {
	private static final String TITLE = "ISLAND REWARDS";
	private static final Pattern STREAK = Pattern.compile("^Current Login Streak:\\s*([\\d,]+)\\s*Days?$", Pattern.CASE_INSENSITIVE);

	// Box of sup.png under the Daily Login Chest
	private static final Identifier TEXTURE = Mccinfo.id("textures/gui/ui/sup.png");
	private static final int TEXTURE_SIZE = 128;
	private static final int BOX_U = 26;
	private static final int BOX_V = 0;
	private static final int BOX_WIDTH = 30;
	private static final int BOX_HEIGHT = 13;
	private static final int TEXT_X = 7;
	private static final int TEXT_Y = 2;
	private static final int GLYPH_TOP = 2;
	private static final int TEXT_WIDTH = 16;
	private static final int TEXT_COLOR = 0xFFFFFFFF;
	private static final int MAX_CHARS = 3;
	private static final int TEXEL_PIXELS = 3;
	private static final int SLOT_SIZE = 16;
	private static final int GAP_TEXELS = 2;
	private static final String[] UNITS = {"", "k", "m", "b"};

	private LoginStreak() {
	}

	// Streak box under the slot
	public static void extractBox(GuiGraphicsExtractor graphics, Slot slot) {
		if (!ModConfig.get().loginStreak || !slot.hasItem()) {
			return;
		}
		long streak = streak(slot, slot.getItem());
		if (streak < 0L) {
			return;
		}
		int guiScale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		float texel = SlotIndicators.texelPixels(TEXEL_PIXELS, guiScale);
		float x = (slot.x + SLOT_SIZE / 2.0F) * guiScale - BOX_WIDTH * texel / 2.0F;
		float y = (slot.y + SLOT_SIZE) * guiScale + GAP_TEXELS * texel;
		graphics.pose().pushMatrix();
		graphics.pose().translate(Math.round(x) / (float) guiScale, Math.round(y) / (float) guiScale);
		graphics.pose().scale(texel / guiScale, texel / guiScale);
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, BOX_U, BOX_V, BOX_WIDTH, BOX_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
		Font font = Minecraft.getInstance().font;
		Component text = OverlayStyle.hudText(shortNumber(streak));
		graphics.text(font, text, TEXT_X + (TEXT_WIDTH - font.width(text) + 1) / 2, TEXT_Y - GLYPH_TOP, TEXT_COLOR, false);
		graphics.pose().popMatrix();
	}

	// 3 characters at most, like 1.2k
	static String shortNumber(long value) {
		String plain = Long.toString(value);
		if (plain.length() <= MAX_CHARS) {
			return plain;
		}
		double scaled = value;
		int unit = 0;
		while (scaled >= 1000.0 && unit < UNITS.length - 1) {
			scaled /= 1000.0;
			unit++;
		}
		long whole = (long) scaled;
		int wholeDigits = Long.toString(whole).length();
		if (wholeDigits + 2 <= MAX_CHARS) {
			long tenth = (long) (scaled * 10.0) % 10L;
			return tenth == 0L ? whole + UNITS[unit] : whole + "." + tenth + UNITS[unit];
		}
		if (wholeDigits + 1 <= MAX_CHARS) {
			return whole + UNITS[unit];
		}
		if (unit + 1 < UNITS.length) {
			return "0." + (whole / 100L) + UNITS[unit + 1];
		}
		return whole + UNITS[unit];
	}

	// Current Login Streak of the lore, -1 if none
	private static long streak(Slot slot, ItemStack stack) {
		if (slot == null || stack.isEmpty() || slot.container instanceof Inventory || !OverlayStyle.onMccIsland()
				|| !Permissions.has(Permissions.Perm.UTILS)) {
			return -1L;
		}
		Screen screen = Minecraft.getInstance().gui.screen();
		if (!(screen instanceof AbstractContainerScreen<?>) || !screen.getTitle().getString().toUpperCase(Locale.ROOT).contains(TITLE)) {
			return -1L;
		}
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) {
			return -1L;
		}
		for (Component line : lore.lines()) {
			Matcher matcher = STREAK.matcher(line.getString().replaceAll("\\p{Co}", "").strip());
			if (matcher.matches()) {
				try {
					return Long.parseLong(matcher.group(1).replace(",", ""));
				} catch (NumberFormatException e) {
					return -1L;
				}
			}
		}
		return -1L;
	}
}
