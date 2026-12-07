package leroidesafk.mccinfo.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

// Tab list of MCC Island: score columns joined to their names
public final class TabLayout {
	private static final FontDescription HUD_FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("mcc", "hud"));
	private static final FontDescription PADDING_FONT = new FontDescription.Resource(Identifier.withDefaultNamespace("padding"));
	public static final int COLUMN_GAP = 5;

	private TabLayout() {
	}

	// Name split around its dots
	private record Parts(MutableComponent before, MutableComponent dots, MutableComponent after, boolean paddingBefore, boolean textAfter) {
	}

	private static Parts split(Component name) {
		if (name == null) {
			return null;
		}
		MutableComponent before = Component.empty();
		MutableComponent dots = Component.empty();
		MutableComponent after = Component.empty();
		int[] stage = {0};
		boolean[] paddingBefore = {true};
		boolean[] textAfter = {false};
		name.visit((style, text) -> {
			boolean isDots = !text.isEmpty() && HUD_FONT.equals(style.getFont()) && text.chars().allMatch(c -> c == '.');
			if (stage[0] == 0 && isDots) {
				stage[0] = 1;
			} else if (stage[0] == 1 && !isDots && !text.isEmpty()) {
				stage[0] = 2;
			}
			Component part = Component.literal(text).setStyle(style);
			if (stage[0] == 0) {
				before.append(part);
				paddingBefore[0] &= text.isEmpty() || PADDING_FONT.equals(style.getFont());
			} else if (stage[0] == 1) {
				dots.append(part);
			} else {
				after.append(part);
				textAfter[0] |= !text.isBlank() && !PADDING_FONT.equals(style.getFont());
			}
			return Optional.empty();
		}, Style.EMPTY);
		return stage[0] == 0 ? null : new Parts(before, dots, after, paddingBefore[0], textAfter[0]);
	}

	// Number entry, the dots come first
	private static boolean scoreEntry(Component name) {
		Parts parts = split(name);
		return parts != null && parts.paddingBefore();
	}

	// Name columns joined to the score column on their right
	public static boolean[] fusedColumns(List<PlayerInfo> infos, int rows, int cols, Function<PlayerInfo, Component> names) {
		boolean[] scores = new boolean[cols];
		for (int i = 0; i < infos.size() && rows > 0; i++) {
			int col = i / rows;
			if (col < cols && !scores[col] && scoreEntry(names.apply(infos.get(i)))) {
				scores[col] = true;
			}
		}
		boolean[] fused = new boolean[cols];
		for (int col = 0; col + 1 < cols; col++) {
			fused[col] = !scores[col] && scores[col + 1];
		}
		return fused;
	}

	public static boolean joined(boolean[] fused, int col) {
		return col > 0 && col - 1 < fused.length && fused[col - 1];
	}

	// Shift that keeps the joined columns centered
	public static int columnShift(boolean[] fused, int col) {
		int total = 0;
		int before = 0;
		for (int c = 0; c < fused.length; c++) {
			if (fused[c]) {
				total++;
				if (c < col) {
					before++;
				}
			}
		}
		return total * COLUMN_GAP / 2 - before * COLUMN_GAP;
	}

	// Dots cut so the number touches the right edge
	public static boolean draw(GuiGraphicsExtractor graphics, Font font, Component name, int x, int y, int color, int right) {
		Parts parts = split(name);
		if (parts == null) {
			return false;
		}
		int dotsStart = x + font.width(parts.before());
		int dotsEnd = parts.textAfter() ? right - font.width(parts.after()) : right;
		graphics.text(font, parts.before(), x, y, color);
		if (dotsEnd > dotsStart) {
			graphics.enableScissor(dotsStart, y - 1, dotsEnd, y + 9);
			graphics.text(font, parts.dots(), dotsStart, y, color);
			graphics.disableScissor();
		}
		if (parts.textAfter()) {
			graphics.text(font, parts.after(), dotsEnd, y, color);
		}
		return true;
	}
}
