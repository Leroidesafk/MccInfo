package leroidesafk.mccinfo.client.items;

import leroidesafk.mccinfo.Mccinfo;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

// Advanced tooltip lines kept under the lines added by other mods
public final class AdvancedTooltipLines {
	private static final Identifier TAKE_OUT = Mccinfo.id("advanced_lines_out");
	private static final Identifier PUT_BACK = Mccinfo.id("advanced_lines_back");
	private static final String DURABILITY_KEY = "item.durability";
	private static final Map<List<Component>, List<Component>> HELD = Collections.synchronizedMap(new IdentityHashMap<>());

	private AdvancedTooltipLines() {
	}

	static void register() {
		ItemTooltipCallback.EVENT.addPhaseOrdering(TAKE_OUT, Event.DEFAULT_PHASE);
		ItemTooltipCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, PUT_BACK);
		// Taken out before the callbacks, put back after
		ItemTooltipCallback.EVENT.register(TAKE_OUT, (stack, context, flag, lines) -> {
			if (!flag.isAdvanced()) {
				return;
			}
			int start = advancedStart(stack, lines);
			if (start < 0) {
				return;
			}
			List<Component> tail = lines.subList(start, lines.size());
			HELD.put(lines, new ArrayList<>(tail));
			tail.clear();
		});
		ItemTooltipCallback.EVENT.register(PUT_BACK, (stack, context, flag, lines) -> {
			List<Component> tail = HELD.remove(lines);
			if (tail != null) {
				lines.addAll(tail);
			}
		});
	}

	private static int advancedStart(ItemStack stack, List<Component> lines) {
		String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		for (int i = lines.size() - 1; i >= 0; i--) {
			Component line = lines.get(i);
			if (line.getContents() instanceof PlainTextContents && line.getSiblings().isEmpty() && id.equals(line.getString())) {
				if (i > 0 && lines.get(i - 1).getContents() instanceof TranslatableContents translatable && DURABILITY_KEY.equals(translatable.getKey())) {
					return i - 1;
				}
				return i;
			}
		}
		return -1;
	}
}
