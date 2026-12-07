package leroidesafk.mccinfo.client.mixin.items;

import leroidesafk.mccinfo.client.fishing.SupplyDurability;
import leroidesafk.mccinfo.client.quests.LoginStreak;
import leroidesafk.mccinfo.client.quests.QuestProgress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Bars and boxes under the slots, behind the hover highlight
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerQuestBarMixin {
	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	@Inject(method = "extractContents", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractSlotHighlightBack(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void mccinfo$extractQuestBars(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		for (Slot slot : this.menu.slots) {
			if (slot.isActive()) {
				QuestProgress.extractBar(graphics, slot);
				LoginStreak.extractBox(graphics, slot);
				SupplyDurability.extractBar(graphics, slot);
			}
		}
	}
}
