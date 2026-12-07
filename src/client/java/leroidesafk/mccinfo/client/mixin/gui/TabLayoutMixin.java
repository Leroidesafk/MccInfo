package leroidesafk.mccinfo.client.mixin.gui;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import leroidesafk.mccinfo.client.ModConfig;
import leroidesafk.mccinfo.client.gui.TabLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

// Fix Tab List Layout
@Mixin(PlayerTabOverlay.class)
public class TabLayoutMixin {
	@Unique
	private boolean[] mccinfo$fused = new boolean[0];

	// Joined columns, kept between frames
	@ModifyVariable(method = "extractRenderState", at = @At(value = "STORE", ordinal = 0), name = "xo")
	private int mccinfo$fuseColumns(int xo, @Local(name = "i") int i, @Local(name = "col") int col, @Local(name = "rows") int rows,
			@Local(name = "cols") int cols, @Local(name = "playerInfos") List<PlayerInfo> infos) {
		if (!ModConfig.get().fixTabLayout) {
			return xo;
		}
		if (i == 0) {
			PlayerTabOverlay overlay = (PlayerTabOverlay) (Object) this;
			boolean[] fused = TabLayout.fusedColumns(infos, rows, cols, overlay::getNameForDisplay);
			if (fused.length == mccinfo$fused.length) {
				for (int c = 0; c < fused.length; c++) {
					fused[c] |= mccinfo$fused[c];
				}
			}
			mccinfo$fused = fused;
		}
		return xo + TabLayout.columnShift(mccinfo$fused, col);
	}

	// No head on a joined column
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/PlayerFaceExtractor;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;IIIZZI)V"))
	private void mccinfo$hideJoinHead(GuiGraphicsExtractor graphics, Identifier skin, int x, int y, int size, boolean hat, boolean flip, int color,
			Operation<Void> original, @Local(name = "col") int col) {
		if (!ModConfig.get().fixTabLayout || !TabLayout.joined(mccinfo$fused, col)) {
			original.call(graphics, skin, x, y, size, hat, flip, color);
		}
	}

	// Numbers aligned on the right
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
	private void mccinfo$alignScores(GuiGraphicsExtractor graphics, Font font, Component name, int x, int y, int color, Operation<Void> original,
			@Local(name = "slotWidth") int slotWidth, @Local(name = "showHead") boolean showHead) {
		if (!ModConfig.get().fixTabLayout || !TabLayout.draw(graphics, font, name, x, y, color, x + slotWidth - (showHead ? 9 : 0) - 13)) {
			original.call(graphics, font, name, x, y, color);
		}
	}
}
