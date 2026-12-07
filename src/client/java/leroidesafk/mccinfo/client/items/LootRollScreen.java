package leroidesafk.mccinfo.client.items;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import leroidesafk.mccinfo.Mccinfo;
import leroidesafk.mccinfo.client.gui.OverlayStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Summary of a roll, laid out like MCC
public final class LootRollScreen extends ContainerScreen {
	private static final String SUMMARY = "summary";
	private static final String SUMMARY_FILE = "/assets/mccinfo/neu/summary.json";
	private static NeuCrafts.Layout summary;
	private static final int ROW_SIZE = 9;
	private static final int MAX_ROWS = 6;
	private static final int RESULT_GAP = 2;
	private static final int RESULT_SCALE = 3;
	private static final int RESULT_SIZE = NeuItems.SQUARE_SIZE * RESULT_SCALE;
	private static final int PLAYER_INVENTORY_HEIGHT = 97;
	private static final List<MenuType<ChestMenu>> TYPES = List.of(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3,
			MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6);

	private final String crate;
	private final int times;
	private final List<ItemStack> loot;
	private final List<String> keys;
	private final int page;
	private final Screen parent;
	private final NeuCrafts.Layout layout;

	private LootRollScreen(ChestMenu menu, Inventory inventory, Component title, String crate, int times, List<ItemStack> loot, List<String> keys,
			int page, Screen parent, NeuCrafts.Layout layout) {
		super(menu, inventory, title);
		this.crate = crate;
		this.times = times;
		this.loot = loot;
		this.keys = keys;
		this.page = page;
		this.parent = parent;
		this.layout = layout;
	}

	static LootRollScreen create(String crate, int times, Map<String, Long> totals, Screen parent) {
		List<ItemStack> loot = new ArrayList<>();
		List<String> keys = new ArrayList<>();
		totals.forEach((key, count) -> {
			loot.add(LootRoll.stack(key, count));
			keys.add(key);
		});
		return create(crate, times, List.copyOf(loot), List.copyOf(keys), 0, parent);
	}

	// Summary layout shipped with the mod
	private static NeuCrafts.Layout layout() {
		if (summary == null) {
			summary = readSummary();
		}
		return summary;
	}

	private static NeuCrafts.Layout readSummary() {
		try (InputStream input = LootRollScreen.class.getResourceAsStream(SUMMARY_FILE)) {
			if (input == null) {
				return null;
			}
			JsonObject object = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("layout");
			List<Integer> slots = new ArrayList<>();
			object.getAsJsonArray("slots").forEach(slot -> slots.add(slot.getAsInt()));
			List<NeuCrafts.Fixed> fixed = new ArrayList<>();
			object.getAsJsonArray("fixed").forEach(entry -> fixed.add(fixed(entry.getAsJsonObject())));
			return new NeuCrafts.Layout(SUMMARY, object.get("title").getAsString(), object.get("titleComponent"), object.get("size").getAsInt(),
					List.copyOf(slots), List.copyOf(fixed), fixed(object.getAsJsonObject("previous")), fixed(object.getAsJsonObject("next")), null, List.of(), null);
		} catch (IOException | RuntimeException exception) {
			Mccinfo.LOGGER.warn("Unreadable summary layout", exception);
			return null;
		}
	}

	private static NeuCrafts.Fixed fixed(JsonObject entry) {
		return new NeuCrafts.Fixed(entry.get("slot").getAsInt(), entry.get("item"));
	}

	private static LootRollScreen create(String crate, int times, List<ItemStack> loot, List<String> keys, int page, Screen parent) {
		Minecraft client = Minecraft.getInstance();
		NeuCrafts.Layout layout = layout();
		int size = layout == null ? MAX_ROWS * ROW_SIZE : layout.size();
		int rows = Math.clamp((size + ROW_SIZE - 1) / ROW_SIZE, 1, MAX_ROWS);
		SimpleContainer container = new SimpleContainer(rows * ROW_SIZE);
		List<Integer> slots = new ArrayList<>();
		if (layout != null) {
			for (NeuCrafts.Fixed fixed : layout.fixed()) {
				place(container, fixed);
			}
			slots.addAll(layout.slots());
		}
		if (slots.isEmpty()) {
			for (int slot = 0; slot < container.getContainerSize(); slot++) {
				slots.add(slot);
			}
		}
		int first = page * slots.size();
		for (int i = 0; first + i < loot.size() && i < slots.size(); i++) {
			int slot = slots.get(i);
			if (slot >= 0 && slot < container.getContainerSize()) {
				container.setItem(slot, loot.get(first + i));
			}
		}
		if (layout != null && page > 0) {
			place(container, layout.previous());
		}
		if (layout != null && page < pages(layout, loot.size()) - 1) {
			place(container, layout.next());
		}
		Inventory empty = new Inventory(client.player, new EntityEquipment());
		ChestMenu menu = new ChestMenu(TYPES.get(rows - 1), 0, empty, container, rows);
		for (int i = 0; i < menu.slots.size(); i++) {
			Slot original = menu.slots.get(i);
			Slot filled = new Slot(original.container, original.getContainerSlot(), original.x, original.y) {
				@Override
				public boolean isActive() {
					return hasItem();
				}
			};
			filled.index = original.index;
			menu.slots.set(i, filled);
		}
		Component title = layout == null ? Component.literal("Summary") : NeuCrafts.title(layout);
		return new LootRollScreen(menu, empty, title, crate, times, loot, keys, page, parent, layout);
	}

	private static void place(SimpleContainer container, NeuCrafts.Fixed fixed) {
		if (fixed != null && fixed.slot() >= 0 && fixed.slot() < container.getContainerSize()) {
			container.setItem(fixed.slot(), NeuCrafts.decode(fixed.item()));
		}
	}

	private static int pages(NeuCrafts.Layout layout, int count) {
		if (layout.slots().isEmpty() || layout.previous() == null || layout.next() == null) {
			return 1;
		}
		return Math.max(1, (count + layout.slots().size() - 1) / layout.slots().size());
	}

	private boolean isSlot(Slot slot, NeuCrafts.Fixed fixed) {
		return fixed != null && slot.getContainerSlot() == fixed.slot();
	}

	private boolean isFixed(Slot slot) {
		return this.layout != null && this.layout.fixed().stream().anyMatch(fixed -> isSlot(slot, fixed));
	}

	private int resultLeft() {
		return this.leftPos + this.imageWidth + RESULT_GAP;
	}

	private int resultTop() {
		return this.topPos + (this.imageHeight - PLAYER_INVENTORY_HEIGHT - RESULT_SIZE) / 2;
	}

	String crate() {
		return this.crate;
	}

	int times() {
		return this.times;
	}

	Screen parent() {
		return this.parent;
	}

	boolean onResult(double x, double y) {
		return x >= resultLeft() && x < resultLeft() + RESULT_SIZE && y >= resultTop() && y < resultTop() + RESULT_SIZE;
	}

	private ItemStack badgeAt(Slot slot) {
		if (slot.container instanceof Inventory || !slot.isActive() || this.layout != null && !this.layout.slots().isEmpty() && !this.layout.slots().contains(slot.getContainerSlot())) {
			return null;
		}
		int index = this.layout == null || this.layout.slots().isEmpty() ? slot.getContainerSlot() : this.layout.slots().indexOf(slot.getContainerSlot());
		int shown = this.layout == null || this.layout.slots().isEmpty() ? this.menu.getRowCount() * ROW_SIZE : this.layout.slots().size();
		int at = this.page * shown + index;
		return at < this.keys.size() ? NeuItems.badge(this.keys.get(at)) : null;
	}

	// Blueprint badges and the rolled item with its count
	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.nextStratum();
		for (Slot slot : this.menu.slots) {
			ItemStack badge = badgeAt(slot);
			if (badge != null) {
				NeuItems.extractBadge(graphics, badge, this.leftPos + slot.x - 1 + NeuItems.SQUARE_SIZE - 1, this.topPos + slot.y - 1 + NeuItems.SQUARE_SIZE - 1);
			}
		}
		ItemStack result = NeuItems.stack(this.crate);
		if (result.isEmpty()) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(resultLeft(), resultTop());
		graphics.pose().scale(RESULT_SCALE, RESULT_SCALE);
		OverlayStyle.fillRounded(graphics, 0, 0, NeuItems.SQUARE_SIZE, NeuItems.SQUARE_SIZE, NeuItems.BOX_COLOR);
		graphics.item(result, 1, 1);
		graphics.pose().popMatrix();
		ItemStack resultBadge = NeuItems.badge(this.crate);
		if (resultBadge != null) {
			graphics.nextStratum();
			NeuItems.extractBadge(graphics, resultBadge, resultLeft() + (NeuItems.SQUARE_SIZE - 1) * RESULT_SCALE,
					resultTop() + (NeuItems.SQUARE_SIZE - 1) * RESULT_SCALE, RESULT_SCALE);
		}
		int top = resultTop() + RESULT_SIZE + NeuItems.GAP;
		NeuItems.extractBox(graphics, this.font, resultLeft(), top, resultLeft() + RESULT_SIZE, top + NeuItems.BOX_HEIGHT,
				Component.literal("x" + this.times), false, true);
		if (onResult(mouseX, mouseY)) {
			graphics.setTooltipForNextFrame(this.font, result.copyWithCount(this.times), mouseX, mouseY);
		}
	}

	// Pages like MCC: Right-Click 5 pages, Shift-Click first or last
	@Override
	protected void slotClicked(Slot slot, int slotId, int buttonNum, ContainerInput containerInput) {
		if (slot == null || slot.container instanceof Inventory || !slot.hasItem()) {
			return;
		}
		int last = this.layout == null ? 0 : pages(this.layout, this.loot.size()) - 1;
		int step = containerInput == ContainerInput.QUICK_MOVE ? last : buttonNum == 1 ? 5 : 1;
		if (this.layout != null && this.page > 0 && isSlot(slot, this.layout.previous())) {
			NeuItems.clickSound();
			this.minecraft.gui.setScreen(create(this.crate, this.times, this.loot, this.keys, Math.max(0, this.page - step), this.parent));
			return;
		}
		if (this.layout != null && this.page < last && isSlot(slot, this.layout.next())) {
			NeuItems.clickSound();
			this.minecraft.gui.setScreen(create(this.crate, this.times, this.loot, this.keys, Math.min(last, this.page + step), this.parent));
			return;
		}
		if (isFixed(slot)) {
			NeuItems.clickSound();
			this.minecraft.gui.setScreen(this.parent);
			return;
		}
		String id = NeuItems.idOf(slot.getItem());
		if (id != null && (containerInput == ContainerInput.PICKUP || containerInput == ContainerInput.QUICK_MOVE)) {
			NeuCrafts.open(this, id, buttonNum == 0);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (onResult(event.x(), event.y()) && !NeuItems.stack(this.crate).isEmpty()) {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
				NeuCrafts.open(this, this.crate, event.button() == InputConstants.MOUSE_BUTTON_LEFT);
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}
}
