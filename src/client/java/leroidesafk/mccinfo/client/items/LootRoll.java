package leroidesafk.mccinfo.client.items;

import com.mojang.blaze3d.platform.InputConstants;
import leroidesafk.mccinfo.client.PrivateKeys;
import leroidesafk.mccinfo.client.mixin.accessor.ContainerHoveredSlotAccessor;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Roll Loot: random loot of a Loot Preview
public final class LootRoll {
	private static final String LOOT_PREVIEW = "loot_preview";
	private static final String NAME_PREFIX = "name:";
	private static final String ACTION_MARK = "> ";
	private static final Pattern NUMBER = Pattern.compile("\\d[\\d,]*");
	private static final FontDescription MCC_ICON_FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("mcc", "icon"));
	private static final int LABEL_COLOR = 0xA8B0B0;
	private static final int VALUE_COLOR = 0xFFFFFF;
	private static final int AMOUNT_LINE = 2;
	private static final String AMOUNT_VALUES = "PublicBukkitValues";
	private static final String AMOUNT_KEY = "mcc:amount";
	private static final double FULL = 100.0;
	private static final double FULL_TABLE = 99.5;
	private static final double TABLE_TOLERANCE = 0.6;
	private static final double EXACT_TOLERANCE = 0.0005;
	private static final InputConstants.Key LEFT_CLICK = InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LEFT);
	private static final InputConstants.Key RIGHT_CLICK = InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_RIGHT);

	private record Table(int rolls, List<NeuCrafts.Reward> rewards, double total) {
	}

	private LootRoll() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof AbstractContainerScreen<?>) {
				ScreenMouseEvents.allowMouseClick(screen).register((current, event) -> !click(current, event));
				ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> !press(current, event));
			}
		});
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> tooltip(stack, lines));
	}

	private static boolean click(Screen screen, MouseButtonEvent event) {
		boolean all = PrivateKeys.ROLL_LOOT_ALL.usable() && PrivateKeys.ROLL_LOOT_ALL.matchesMouse(event);
		if (!all && !(PrivateKeys.ROLL_LOOT.usable() && PrivateKeys.ROLL_LOOT.matchesMouse(event))) {
			return false;
		}
		return rollAt(screen, event.x(), event.y(), all);
	}

	private static boolean press(Screen screen, KeyEvent event) {
		if (screen.getFocused() instanceof EditBox) {
			return false;
		}
		boolean all = PrivateKeys.ROLL_LOOT_ALL.usable() && PrivateKeys.ROLL_LOOT_ALL.matches(event);
		if (!all && !(PrivateKeys.ROLL_LOOT.usable() && PrivateKeys.ROLL_LOOT.matches(event))) {
			return false;
		}
		Minecraft client = Minecraft.getInstance();
		return rollAt(screen, client.mouseHandler.getScaledXPos(client.getWindow()), client.mouseHandler.getScaledYPos(client.getWindow()), all);
	}

	// Item to roll: Summary result, craft result, list or slot
	private static boolean rollAt(Screen screen, double x, double y, boolean all) {
		if (!(screen instanceof AbstractContainerScreen<?> container) || !container.getMenu().getCarried().isEmpty()) {
			return false;
		}
		String id = NeuItems.listedIdAt(screen, x, y);
		int count = 1;
		Screen parent = screen;
		if (screen instanceof LootRollScreen summary && summary.onResult(x, y)) {
			id = summary.crate();
			count = summary.times();
			parent = summary.parent();
		} else if (screen instanceof CraftScreen craftScreen && craftScreen.resultAt(x, y) != null) {
			id = craftScreen.resultAt(x, y);
		} else if ((id == null || craft(id) == null) && NeuItems.overList(screen, x, y)) {
			id = NeuItems.idOf(NeuItems.hovered());
		} else if (id == null) {
			Slot slot = ((ContainerHoveredSlotAccessor) screen).mccinfo$getHoveredSlot();
			if (slot == null || !slot.hasItem()) {
				return false;
			}
			id = NeuItems.idOf(slot.getItem());
			count = slot.getItem().getCount();
		}
		NeuCrafts.Craft craft = id == null ? null : craft(id);
		if (craft == null) {
			return false;
		}
		int times = all ? Math.max(1, count) : 1;
		NeuItems.clickSound();
		Minecraft.getInstance().gui.setScreen(LootRollScreen.create(id, times, roll(craft, times), parent));
		return true;
	}

	static NeuCrafts.Craft craft(String id) {
		for (NeuCrafts.Craft craft : NeuCrafts.crafts()) {
			if (LOOT_PREVIEW.equals(craft.type()) && id.equals(craft.result())) {
				return craft;
			}
		}
		return null;
	}

	private static boolean bound(PrivateKeys.Key key) {
		return key.usable() && !key.key().equals(InputConstants.UNKNOWN);
	}

	// View Recipes, View Uses and Roll Loot lines
	private static void tooltip(ItemStack stack, List<Component> lines) {
		Minecraft client = Minecraft.getInstance();
		if (!(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
			return;
		}
		double x = client.mouseHandler.getScaledXPos(client.getWindow());
		double y = client.mouseHandler.getScaledYPos(client.getWindow());
		boolean listed = NeuItems.overList(screen, x, y);
		String id = listed ? NeuItems.listedIdAt(screen, x, y, false) : NeuItems.idOf(stack);
		boolean view = id != null && (listed || screen instanceof CraftScreen || screen instanceof LootRollScreen);
		String rolled = id != null ? id : NeuItems.idOf(stack);
		boolean loot = rolled != null && craft(rolled) != null;
		boolean recipes = view && NeuCrafts.canOpen(id, true);
		boolean uses = view && NeuCrafts.canOpen(id, false);
		boolean one = loot && bound(PrivateKeys.ROLL_LOOT);
		boolean all = loot && stack.getCount() >= 2 && bound(PrivateKeys.ROLL_LOOT_ALL);
		if (!recipes && !uses && !one && !all) {
			return;
		}
		String last = lines.isEmpty() ? "" : lines.getLast().getString();
		if (!last.isBlank() && !last.contains(ACTION_MARK)) {
			lines.add(Component.empty());
		}
		if (recipes) {
			lines.add(CosmeticPreview.actionLine(LEFT_CLICK, 0, LEFT_CLICK.getDisplayName(), "View Recipes"));
		}
		if (uses) {
			lines.add(CosmeticPreview.actionLine(RIGHT_CLICK, 0, RIGHT_CLICK.getDisplayName(), view && craft(id) != null ? "Preview the Loot" : "View Uses"));
		}
		if (one) {
			lines.add(CosmeticPreview.actionLine(PrivateKeys.ROLL_LOOT, "Roll Loot"));
		}
		if (all) {
			lines.add(CosmeticPreview.actionLine(PrivateKeys.ROLL_LOOT_ALL, "Roll Loot x" + stack.getCount()));
		}
	}

	// Each table rolled, one reward per roll when it sums to 100 %
	static Map<String, Long> roll(NeuCrafts.Craft craft, int times) {
		ThreadLocalRandom random = ThreadLocalRandom.current();
		Map<String, Long> totals = new LinkedHashMap<>();
		for (NeuCrafts.Reward reward : craft.items()) {
			if (reward.bundle() != null) {
				reward.bundle().items().forEach(member -> totals.putIfAbsent(member.item(), 0L));
			} else {
				totals.putIfAbsent(key(reward), 0L);
			}
		}
		for (Table table : tables(craft)) {
			long rolls = (long) table.rolls() * times;
			for (long i = 0; i < rolls; i++) {
				if (table.total() < FULL_TABLE) {
					for (NeuCrafts.Reward reward : table.rewards()) {
						if (random.nextDouble() * FULL < chance(reward)) {
							give(totals, reward, random);
						}
					}
					continue;
				}
				double target = random.nextDouble() * table.total();
				for (NeuCrafts.Reward reward : table.rewards()) {
					target -= chance(reward);
					if (target < 0) {
						give(totals, reward, random);
						break;
					}
				}
			}
		}
		totals.values().removeIf(count -> count == null || count <= 0);
		totals.remove(null);
		return totals;
	}

	// Rewards grouped into tables of the same rolls
	private static List<Table> tables(NeuCrafts.Craft craft) {
		List<Table> tables = new ArrayList<>();
		List<NeuCrafts.Reward> current = new ArrayList<>();
		double sum = 0;
		int rolls = 0;
		for (NeuCrafts.Reward reward : craft.items()) {
			double chance = chance(reward);
			int rewardRolls = rolls(reward);
			if (!current.isEmpty() && (rewardRolls != rolls || chance >= FULL || Math.abs(sum - FULL) <= EXACT_TOLERANCE || sum + chance > FULL + TABLE_TOLERANCE)) {
				tables.add(new Table(rolls, List.copyOf(current), sum));
				current.clear();
				sum = 0;
			}
			rolls = rewardRolls;
			current.add(reward);
			sum += chance;
		}
		if (!current.isEmpty()) {
			tables.add(new Table(rolls, List.copyOf(current), sum));
		}
		return tables;
	}

	private static double chance(NeuCrafts.Reward reward) {
		return reward.chance() == null ? FULL : Math.max(0.0, reward.chance());
	}

	private static int rolls(NeuCrafts.Reward reward) {
		return reward.rolls() == null ? 1 : Math.max(1, reward.rolls());
	}

	private static String key(NeuCrafts.Reward reward) {
		return reward.item() != null ? reward.item() : reward.name() != null ? NAME_PREFIX + reward.name() : null;
	}

	private static void give(Map<String, Long> totals, NeuCrafts.Reward reward, ThreadLocalRandom random) {
		int count = Math.max(1, reward.count());
		if (reward.bundle() != null) {
			if (reward.bundle().random()) {
				NeuCrafts.Reward member = pick(reward.bundle().items(), random);
				if (member != null) {
					add(totals, member.item(), (long) Math.max(1, member.count()) * count);
				}
			} else {
				for (NeuCrafts.Reward member : reward.bundle().items()) {
					add(totals, member.item(), (long) Math.max(1, member.count()) * count);
				}
			}
			return;
		}
		add(totals, key(reward), reward.amount() == null ? count : amount(reward.amount(), count, random));
	}

	private static NeuCrafts.Reward pick(List<NeuCrafts.Reward> members, ThreadLocalRandom random) {
		double total = 0;
		for (NeuCrafts.Reward member : members) {
			total += weight(member);
		}
		double target = random.nextDouble() * total;
		for (NeuCrafts.Reward member : members) {
			target -= weight(member);
			if (target < 0) {
				return member;
			}
		}
		return members.isEmpty() ? null : members.getLast();
	}

	private static double weight(NeuCrafts.Reward member) {
		return member.chance() == null ? 1.0 : Math.max(0.0, member.chance());
	}

	private static long amount(String text, int fallback, ThreadLocalRandom random) {
		Matcher matcher = NUMBER.matcher(text);
		List<Long> values = new ArrayList<>();
		while (matcher.find() && values.size() < 2) {
			values.add(Long.parseLong(matcher.group().replace(",", "")));
		}
		if (values.isEmpty()) {
			return fallback;
		}
		long min = Math.min(values.getFirst(), values.getLast());
		long max = Math.max(values.getFirst(), values.getLast());
		return random.nextLong(min, max + 1);
	}

	private static void add(Map<String, Long> totals, String key, long count) {
		if (key != null && count > 0) {
			totals.merge(key, count, Long::sum);
		}
	}

	static ItemStack stack(String key, long count) {
		int shown = (int) Math.min(count, Integer.MAX_VALUE);
		if (key.startsWith(NAME_PREFIX)) {
			return NeuCrafts.unknown(key.substring(NAME_PREFIX.length())).copyWithCount(shown);
		}
		ItemStack base = NeuItems.stack(key);
		if (base.isEmpty()) {
			return NeuCrafts.unknown(key).copyWithCount(shown);
		}
		String icon = NeuItems.costIcon(key);
		if (icon == null) {
			return base.copyWithCount(shown);
		}
		ItemStack stack = base.copyWithCount(1);
		ItemLore lore = stack.get(DataComponents.LORE);
		List<Component> lines = new ArrayList<>(lore == null ? List.of() : lore.lines());
		int at = Math.min(AMOUNT_LINE, lines.size());
		lines.add(at, Component.empty());
		lines.add(at, amountLine(count, icon));
		stack.set(DataComponents.LORE, new ItemLore(lines));
		CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		CompoundTag values = tag.getCompound(AMOUNT_VALUES).orElseGet(CompoundTag::new);
		values.putLong(AMOUNT_KEY, count);
		tag.put(AMOUNT_VALUES, values);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		return stack;
	}

	private static Component amountLine(long count, String icon) {
		MutableComponent line = Component.empty().withStyle(style -> style.withColor(VALUE_COLOR).withItalic(false));
		line.append(Component.literal("Amount: ").withColor(LABEL_COLOR));
		line.append(Component.literal(String.format(Locale.US, "%,d", count)).withColor(VALUE_COLOR));
		line.append(Component.literal(icon).withStyle(style -> style.withColor(VALUE_COLOR).withFont(MCC_ICON_FONT)));
		return line;
	}
}
