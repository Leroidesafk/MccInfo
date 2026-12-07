package leroidesafk.mccinfo.client.fishing;

import leroidesafk.mccinfo.Mccinfo;
import leroidesafk.mccinfo.client.ModConfig;
import leroidesafk.mccinfo.client.gui.OverlayStyle;
import leroidesafk.mccinfo.client.items.GrayscaleItems;
import leroidesafk.mccinfo.client.items.SlotIndicators;
import leroidesafk.mccinfo.client.relay.Permissions;
import net.minecraft.client.Minecraft;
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

// Durability bars and broken tint in the Fishing Supplies menu
public final class SupplyDurability {
	private static final String TITLE = "FISHING SUPPLIES";
	private static final String BROKEN = "out of uses";
	private static final Pattern USES = Pattern.compile("^Uses Remaining:\\s*([\\d,]+)\\s*/\\s*([\\d,]+)$");
	// Frames of sup.png, top rows above the slot, bottom rows under it
	private static final Identifier TEXTURE = Mccinfo.id("textures/gui/ui/sup.png");
	private static final int TEXTURE_SIZE = 128;
	private static final int FRAME_WIDTH = 20;
	private static final int FRAME_HEIGHT = 5;
	private static final int TOP_FRAME_Y = 11;
	private static final int BOTTOM_FRAME_Y = 16;
	private static final int TOP_ROWS_END = 36;
	private static final int OFFSET_X = -2;
	private static final int TOP_OFFSET_Y = -7;
	private static final int BOTTOM_OFFSET_Y = 18;
	private static final int BAR_X = 2;
	private static final int TOP_BAR_Y = 2;
	private static final int BOTTOM_BAR_Y = 1;
	private static final int BAR_WIDTH = 16;
	private static final int PALETTE_Y = 9;
	private static final int PALETTE_COLORS = 5;
	private static final int PALETTE_HEIGHT = 2;
	private static final String REPAIR = "click to repair";
	private static final SlotIndicators.Sheet ICONS = new SlotIndicators.Sheet(Mccinfo.id("textures/gui/ui/infos.png"), 32, 8, 3);
	private static final int REPAIRABLE_ICON = 12;
	private static final int NOT_REPAIRABLE_ICON = 13;

	private SupplyDurability() {
	}

	// Icon: repairable, or broken and not repairable
	public static void extractRepairIcon(GuiGraphicsExtractor graphics, Slot slot) {
		if (!ModConfig.get().supplyBrokenTint || !supply(slot)) {
			return;
		}
		ItemStack stack = slot.getItem();
		if (repairable(stack)) {
			SlotIndicators.bottomCorner(graphics, slot, ICONS, REPAIRABLE_ICON, true);
		} else if (percent(stack) == 0.0) {
			SlotIndicators.bottomCorner(graphics, slot, ICONS, NOT_REPAIRABLE_ICON, true);
		}
	}

	private static boolean repairable(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) {
			return false;
		}
		for (Component line : lore.lines()) {
			if (line.getString().toLowerCase(Locale.ROOT).contains(REPAIR)) {
				return true;
			}
		}
		return false;
	}

	private static boolean inPanel() {
		if (!OverlayStyle.onMccIsland() || !Permissions.has(Permissions.Perm.UTILS)) {
			return false;
		}
		Screen screen = Minecraft.getInstance().gui.screen();
		return screen instanceof AbstractContainerScreen<?> && screen.getTitle().getString().toUpperCase(Locale.ROOT).contains(TITLE);
	}

	private static boolean supply(Slot slot) {
		return slot.hasItem() && !(slot.container instanceof Inventory) && inPanel();
	}

	public static void beginTint(Slot slot) {
		if (ModConfig.get().supplyBrokenTint && supply(slot) && percent(slot.getItem()) == 0.0) {
			GrayscaleItems.beginRed();
		}
	}

	public static void extractBar(GuiGraphicsExtractor graphics, Slot slot) {
		if (!ModConfig.get().supplyDurability || !supply(slot)) {
			return;
		}
		double percent = percent(slot.getItem());
		if (percent < 0.0) {
			return;
		}
		boolean top = slot.getContainerSlot() < TOP_ROWS_END;
		int frameY = top ? TOP_FRAME_Y : BOTTOM_FRAME_Y;
		graphics.pose().pushMatrix();
		graphics.pose().translate(slot.x + OFFSET_X, slot.y + (top ? TOP_OFFSET_Y : BOTTOM_OFFSET_Y));
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0.0F, frameY, FRAME_WIDTH, FRAME_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
		// Palette fill blended like the quest bars
		int filled = (int) Math.round(BAR_WIDTH * Math.min(100.0, percent) / 100.0);
		if (filled > 0) {
			double position = Math.max(0.0, Math.min(100.0, percent)) / 100.0 * (PALETTE_COLORS - 1);
			int index = Math.min(PALETTE_COLORS - 2, (int) position);
			int alpha = (int) Math.round((position - index) * 255.0);
			stretch(graphics, index, filled, top ? TOP_BAR_Y : BOTTOM_BAR_Y, 0xFFFFFFFF);
			if (alpha > 0) {
				stretch(graphics, index + 1, filled, top ? TOP_BAR_Y : BOTTOM_BAR_Y, alpha << 24 | 0xFFFFFF);
			}
		}
		graphics.pose().popMatrix();
	}

	private static void stretch(GuiGraphicsExtractor graphics, int column, int width, int y, int color) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, BAR_X, y, column, PALETTE_Y, width, PALETTE_HEIGHT, 1, PALETTE_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE, color);
	}

	// Uses left in percent, 0 when out of uses, -1 without uses
	private static double percent(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) {
			return -1.0;
		}
		for (Component line : lore.lines()) {
			String text = line.getString().replaceAll("\\p{Co}", "").strip();
			if (text.toLowerCase(Locale.ROOT).contains(BROKEN)) {
				return 0.0;
			}
			Matcher matcher = USES.matcher(text);
			if (matcher.matches()) {
				try {
					double total = Double.parseDouble(matcher.group(2).replace(",", ""));
					return total <= 0.0 ? -1.0 : Double.parseDouble(matcher.group(1).replace(",", "")) / total * 100.0;
				} catch (NumberFormatException e) {
					return -1.0;
				}
			}
		}
		return -1.0;
	}
}
