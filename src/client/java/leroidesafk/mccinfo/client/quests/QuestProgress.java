package leroidesafk.mccinfo.client.quests;

import leroidesafk.mccinfo.Mccinfo;
import leroidesafk.mccinfo.client.ModConfig;
import leroidesafk.mccinfo.client.gui.OverlayStyle;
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

public final class QuestProgress {
	private static final String TITLE = "ISLAND REWARDS";
	private static final String QUEST_MARKER = "to finish the quest";
	private static final Pattern PERCENT = Pattern.compile("^(\\d+(?:\\.\\d+)?)%$");
	private static final Pattern CLAIMS = Pattern.compile("^(?:Daily Claims|Stored Rewards):\\s*([\\d,]+)\\s*/\\s*([\\d,]+)$");
	// Frame and palette of sup.png
	private static final Identifier TEXTURE = Mccinfo.id("textures/gui/ui/sup.png");
	private static final int TEXTURE_SIZE = 128;
	private static final int FRAME_WIDTH = 26;
	private static final int FRAME_HEIGHT = 9;
	private static final int BAR_X = 5;
	private static final int BAR_Y = 2;
	private static final int BAR_WIDTH = 16;
	private static final int TEXEL_PIXELS = 3;
	private static final int SLOT_SIZE = 16;
	private static final int GAP_TEXELS = 1;
	private static final int PALETTE_Y = 9;
	private static final int PALETTE_COLORS = 5;
	private static final int PALETTE_HEIGHT = 2;

	private QuestProgress() {
	}

	// Island Rewards menu on MCC Island
	private static boolean active() {
		if (!ModConfig.get().questProgress || !OverlayStyle.onMccIsland() || !Permissions.has(Permissions.Perm.UTILS)) {
			return false;
		}
		Screen screen = Minecraft.getInstance().gui.screen();
		return screen instanceof AbstractContainerScreen<?> && screen.getTitle().getString().toUpperCase(Locale.ROOT).contains(TITLE);
	}

	// Bar under the slot, its color blended from the palette
	public static void extractBar(GuiGraphicsExtractor graphics, Slot slot) {
		if (!slot.hasItem() || slot.container instanceof Inventory || !active()) {
			return;
		}
		double percent = percent(slot.getItem());
		if (percent < 0.0) {
			return;
		}
		int guiScale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		float texel = SlotIndicators.texelPixels(TEXEL_PIXELS, guiScale);
		float x = (slot.x + SLOT_SIZE / 2.0F) * guiScale - FRAME_WIDTH * texel / 2.0F;
		float y = (slot.y + SLOT_SIZE) * guiScale + GAP_TEXELS * texel;
		graphics.pose().pushMatrix();
		graphics.pose().translate(Math.round(x) / (float) guiScale, Math.round(y) / (float) guiScale);
		graphics.pose().scale(texel / guiScale, texel / guiScale);
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0.0F, 0.0F, FRAME_WIDTH, FRAME_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
		int filled = (int) Math.round(BAR_WIDTH * Math.min(100.0, percent) / 100.0);
		if (filled > 0) {
			double position = Math.max(0.0, Math.min(100.0, percent)) / 100.0 * (PALETTE_COLORS - 1);
			int index = Math.min(PALETTE_COLORS - 2, (int) position);
			int alpha = (int) Math.round((position - index) * 255.0);
			stretch(graphics, index, filled, 0xFFFFFFFF);
			if (alpha > 0) {
				stretch(graphics, index + 1, filled, alpha << 24 | 0xFFFFFF);
			}
		}
		graphics.pose().popMatrix();
	}

	// One palette column stretched over the bar
	private static void stretch(GuiGraphicsExtractor graphics, int column, int width, int color) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, BAR_X, BAR_Y, column, PALETTE_Y, width, PALETTE_HEIGHT, 1, PALETTE_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE, color);
	}

	// Quest progress, or Daily Claims and Stored Rewards
	private static double percent(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) {
			return -1.0;
		}
		boolean quest = false;
		for (Component line : lore.lines()) {
			String text = line.getString().replaceAll("\\p{Co}", "").strip();
			Matcher claims = CLAIMS.matcher(text);
			if (claims.matches()) {
				return claimed(claims);
			}
			if (!quest) {
				quest = text.toLowerCase(Locale.ROOT).contains(QUEST_MARKER);
				continue;
			}
			Matcher matcher = PERCENT.matcher(text);
			if (matcher.matches()) {
				try {
					return Double.parseDouble(matcher.group(1));
				} catch (NumberFormatException e) {
					return -1.0;
				}
			}
		}
		return -1.0;
	}

	private static double claimed(Matcher matcher) {
		try {
			double total = Double.parseDouble(matcher.group(2).replace(",", ""));
			return total <= 0.0 ? -1.0 : Double.parseDouble(matcher.group(1).replace(",", "")) / total * 100.0;
		} catch (NumberFormatException e) {
			return -1.0;
		}
	}
}
