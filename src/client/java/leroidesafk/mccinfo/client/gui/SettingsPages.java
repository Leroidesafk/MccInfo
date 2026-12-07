package leroidesafk.mccinfo.client.gui;

import leroidesafk.mccinfo.client.ModConfig;
import leroidesafk.mccinfo.client.PrivateKeys;
import leroidesafk.mccinfo.client.chat.MccApi;
import leroidesafk.mccinfo.client.chat.ModChat;
import leroidesafk.mccinfo.client.fishing.FishCollectionScreen;
import leroidesafk.mccinfo.client.items.BetterItemAmounts;
import leroidesafk.mccinfo.client.parkour.ParkourSplits;
import leroidesafk.mccinfo.client.relay.ModUsers;
import leroidesafk.mccinfo.client.relay.Permissions;
import leroidesafk.mccinfo.client.relay.SpotSync;
import leroidesafk.mccinfo.client.voice.VoiceAdmin;
import leroidesafk.mccinfo.client.voice.VoiceChat;
import leroidesafk.mccinfo.client.voice.VoiceDeviceScreen;
import leroidesafk.mccinfo.client.voice.VoiceGroupScreen;
import leroidesafk.mccinfo.client.voice.VoiceSettings;
import leroidesafk.mccinfo.client.voice.VoiceVolumesScreen;
import leroidesafk.mccinfo.client.widget.Widgets;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

public final class SettingsPages {
	// Minimum width of the key and Open buttons
	static final int KEY_WIDTH = 70;
	// Range of the Show Improvement From slider
	private static final int IMPROVEMENT_MIN = -10;
	private static final int IMPROVEMENT_MAX = 10;
	// Room for the chevron of a dropdown
	private static final int DROPDOWN_EXTRA = 20;

	// Cards and sections added by optional modules
	private static final java.util.Map<String, List<java.util.function.Supplier<List<SettingsPanel.Card>>>> EXTRA_CARDS = new java.util.HashMap<>();
	private static final java.util.Map<String, List<java.util.function.Supplier<List<SettingsPanel.Section>>>> EXTRA_SECTIONS = new java.util.HashMap<>();

	// Menu screen, parent of the screens opened from it
	private final Screen screen;
	// Key waiting for a new binding
	private PrivateKeys.Key listening;
	private boolean listeningPtt;
	// Api Key field
	private static final int TOKEN_MAX_LENGTH = 256;
	private static final String NOXCREW_ACCOUNT_URL = "https://gateway.noxcrew.com/account";
	private EditBox tokenBox;

	SettingsPages(Screen screen) {
		this.screen = screen;
	}

	// Admin page at the bottom of the left column
	interface FooterPage {
		SettingsPanel.Page build(SettingsPages pages);

		List<EditBox> inputs();

		boolean submit(EditBox box);
	}

	// Admin page given by the private module
	private static FooterPage footerPage;

	// Cards of the General section of the Keybinds page
	private static final List<Supplier<SettingsPanel.Card>> GENERAL_CARDS = new ArrayList<>();

	static void addGeneralCard(Supplier<SettingsPanel.Card> card) {
		GENERAL_CARDS.add(card);
	}

	// Text fields of the private module and what Enter does in them
	private static final List<Supplier<List<EditBox>>> EXTRA_INPUTS = new ArrayList<>();
	private static final List<java.util.function.Predicate<EditBox>> EXTRA_SUBMITS = new ArrayList<>();

	static void addInputs(Supplier<List<EditBox>> inputs, java.util.function.Predicate<EditBox> submit) {
		EXTRA_INPUTS.add(inputs);
		EXTRA_SUBMITS.add(submit);
	}

	static void setFooterPage(FooterPage page) {
		footerPage = page;
	}

	// Admin page, else Moderator page for the staff
	SettingsPanel.Page footer() {
		SettingsPanel.Page page = footerPage == null ? null : footerPage.build(this);
		if (page == null && Permissions.isStaff() && Permissions.isRegistered()) {
			return moderator();
		}
		return page;
	}

	// Text fields of the bottom pages
	List<EditBox> footerInputs() {
		List<EditBox> inputs = new ArrayList<>();
		inputs.add(tokenBox());
		if (footerPage != null) {
			inputs.addAll(footerPage.inputs());
		}
		for (Supplier<List<EditBox>> extra : EXTRA_INPUTS) {
			inputs.addAll(extra.get());
		}
		return inputs;
	}

	// Enter in a text field
	boolean submitFooter(EditBox box) {
		if (box == this.tokenBox) {
			saveToken();
			return true;
		}
		if (footerPage != null && footerPage.submit(box)) {
			return true;
		}
		return EXTRA_SUBMITS.stream().anyMatch(submit -> submit.test(box));
	}

	// Moderator page
	private SettingsPanel.Page moderator() {
		List<SettingsPanel.Card> moderation = List.of(SettingsPanel.Card.of("moderator_panel", text("screen.mccinfo.moderator.title"),
				text("screen.mccinfo.settings.moderator_panel.open_description"),
				new SettingsPanel.Action(() -> text("screen.mccinfo.settings.open"), KEY_WIDTH, () -> {
					Minecraft client = Minecraft.getInstance();
					client.gui.setScreen(new leroidesafk.mccinfo.client.moderator.ModeratorScreen(client.gui.screen()));
				})));
		List<SettingsPanel.Card> keys = PrivateKeys.MODERATOR_PANEL.usable() ? List.of(keyCard(PrivateKeys.MODERATOR_PANEL)) : List.of();
		return new SettingsPanel.Page("moderator", text("screen.mccinfo.settings.moderator"), SettingsPanel.ICON_ADMIN, List.of(
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.moderation"), moderation),
				new SettingsPanel.Section(text("screen.mccinfo.events.whitelist"), keys)));
	}

	// Key shown as stars when not focused
	private EditBox tokenBox() {
		if (this.tokenBox == null) {
			this.tokenBox = new EditBox(Minecraft.getInstance().font, 0, 0, 40, 9, text("screen.mccinfo.settings.api_token.token"));
			this.tokenBox.setBordered(false);
			this.tokenBox.setMaxLength(TOKEN_MAX_LENGTH);
			this.tokenBox.setValue(ModConfig.get().apiToken);
			this.tokenBox.moveCursorToStart(false);
			this.tokenBox.setHint(text("screen.mccinfo.settings.api_token.hint").copy().withColor(0xFF8C8C8C));
			EditBox box = this.tokenBox;
			this.tokenBox.addFormatter((value, offset) -> box.isFocused() ? null
					: net.minecraft.util.FormattedCharSequence.forward("*".repeat(value.length()), Style.EMPTY));
		}
		return this.tokenBox;
	}

	// Saves the key and checks it with the API
	private void saveToken() {
		ModConfig config = ModConfig.get();
		config.apiToken = tokenBox().getValue().strip();
		config.save();
		tokenBox().setValue(config.apiToken);
		tokenBox().moveCursorToStart(false);
		tokenBox().setFocused(false);
		MccApi.check();
	}

	private void clearToken() {
		tokenBox().setValue("");
		saveToken();
	}

	// Api Key page
	SettingsPanel.Page apiToken() {
		String status = switch (MccApi.state()) {
			case NONE -> "screen.mccinfo.settings.api_token.none";
			case CHECKING -> "screen.mccinfo.settings.api_token.checking";
			case VALID -> "screen.mccinfo.settings.api_token.valid";
			case INVALID -> "screen.mccinfo.settings.api_token.invalid";
			case UNREACHABLE -> "screen.mccinfo.settings.api_token.unreachable";
		};
		List<SettingsPanel.Card> cards = List.of(SettingsPanel.Card.of("api_token_get", text("screen.mccinfo.settings.api_token.get"),
				text("screen.mccinfo.settings.api_token.get.description"),
				new SettingsPanel.Action(() -> text("screen.mccinfo.settings.open"), KEY_WIDTH, () -> com.mojang.blaze3d.Blaze3D.openUri(java.net.URI.create(NOXCREW_ACCOUNT_URL)))),
				SettingsPanel.Card.of("api_token",
				text(status),
				text("screen.mccinfo.settings.api_token.description"),
				new SettingsPanel.Input(tokenBox()),
				new SettingsPanel.Action(() -> text("screen.mccinfo.settings.api_token.save"), 0, this::saveToken),
				new SettingsPanel.Action(() -> text("screen.mccinfo.settings.api_token.clear"), 0, this::clearToken)));
		return new SettingsPanel.Page("api_token", text("screen.mccinfo.settings.api_token"), SettingsPanel.ICON_API_TOKEN, List.of(
				new SettingsPanel.Section(text("screen.mccinfo.settings.api_token"), cards)));
	}

	Screen screen() {
		return this.screen;
	}

	// Message when the relay is unreachable
	static void offline() {
		if (Minecraft.getInstance().player != null) {
			Minecraft.getInstance().player.sendOverlayMessage(Component.translatable("message.mccinfo.mccinfo.offline").withStyle(ChatFormatting.RED));
		}
	}

	// Pages of the two left boxes, by permission
	List<List<SettingsPanel.Page>> groups() {
		List<SettingsPanel.Page> utils = new ArrayList<>();
		if (Permissions.canOpenKeys()) {
			utils.add(keybinds());
		}
		if (Permissions.has(Permissions.Perm.SEE_MAP) || Permissions.has(Permissions.Perm.UTILS)) {
			utils.add(fishing());
		}
		List<SettingsPanel.Section> utilsExtra = extraSections("utils");
		if (Permissions.has(Permissions.Perm.UTILS) || !utilsExtra.isEmpty() || !extraCards("utils.exchange").isEmpty()) {
			utils.add(utils(utilsExtra));
		}
		if (Permissions.has(Permissions.Perm.UTILS)) {
			utils.add(chat());
		}
		if (Permissions.has(Permissions.Perm.UTILS)) {
			utils.add(parkour());
		}
		if (Permissions.has(Permissions.Perm.VOICE_CHAT)) {
			utils.add(voiceChat());
		}
		if (Permissions.has(Permissions.Perm.UTILS)) {
			utils.add(widgets());
		}
		List<SettingsPanel.Page> events = Permissions.has(Permissions.Perm.EVENTS) ? List.of(halloween(), summer()) : List.of();
		return List.of(utils, events);
	}

	// Key binding in progress
	boolean listening() {
		return this.listening != null || this.listeningPtt;
	}

	void bind(InputConstants.Key key) {
		bind(key, 0);
	}

	void bind(InputConstants.Key key, int modifiers) {
		if (this.listening != null) {
			this.listening.set(key, modifiers);
			this.listening = null;
		}
		if (this.listeningPtt) {
			VoiceSettings.setPttKey(key);
			this.listeningPtt = false;
		}
	}

	void stopListening() {
		this.listening = null;
		this.listeningPtt = false;
	}

	// Shortcuts for the cards
	static Component text(String key) {
		return Component.translatable(key);
	}

	static SettingsPanel.Toggle toggle(java.util.function.BooleanSupplier value, java.util.function.Consumer<Boolean> onChange) {
		return new SettingsPanel.Toggle(value, onChange);
	}

	// Keybinds page
	private SettingsPanel.Page keybinds() {
		List<SettingsPanel.Card> layout = List.of(SettingsPanel.Card.of("keyboard_layout", text("screen.mccinfo.keyboard.title"),
				text("screen.mccinfo.settings.keyboard_layout.description"),
				new SettingsPanel.Action(() -> text("screen.mccinfo.settings.keyboard_layout.open"), KEY_WIDTH, () -> {
					Minecraft client = Minecraft.getInstance();
					client.gui.setScreen(new KeyboardLayoutScreen(client.gui.screen()));
				})));
		List<SettingsPanel.Card> general = new ArrayList<>();
		for (Supplier<SettingsPanel.Card> supplier : GENERAL_CARDS) {
			SettingsPanel.Card card = supplier.get();
			if (card != null) {
				general.add(card);
			}
		}
		List<SettingsPanel.Card> keys = new ArrayList<>();
		for (PrivateKeys.Key key : PrivateKeys.ALL) {
			if (key.usable() && !key.admin && key != PrivateKeys.MODERATOR_PANEL) {
				keys.add(keyCard(key, true));
			}
		}
		return new SettingsPanel.Page("keybinds", text("screen.mccinfo.events.whitelist"), SettingsPanel.ICON_KEYBINDS, List.of(
				new SettingsPanel.Section(text("screen.mccinfo.keyboard.title"), layout),
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.general"), general),
				new SettingsPanel.Section(text("screen.mccinfo.events.whitelist"), keys)));
	}

	// Keys with a link to their page
	private record PageInfo(int icon, String name) {
	}

	private static final java.util.Map<String, PageInfo> KEY_PAGES = java.util.Map.of(
			"utils", new PageInfo(SettingsPanel.ICON_UTILS, "screen.mccinfo.settings.utils"),
			"widgets", new PageInfo(SettingsPanel.ICON_WIDGETS, "screen.mccinfo.settings.widgets"),
			"voice_chat", new PageInfo(SettingsPanel.ICON_VOICE, "screen.mccinfo.settings.voice_chat"),
			"fishing", new PageInfo(SettingsPanel.ICON_FISHING, "screen.mccinfo.events.fishing"),
			"chat", new PageInfo(SettingsPanel.ICON_CHAT, "screen.mccinfo.settings.section.chat"));

	// Key card, with a link to the page of the key when listed
	SettingsPanel.Card keyCard(PrivateKeys.Key key) {
		return keyCard(key, false);
	}

	private SettingsPanel.Card keyCard(PrivateKeys.Key key, boolean linked) {
		SettingsPanel.Action bind = new SettingsPanel.Action(() -> keyLabel(key), KEY_WIDTH, () -> this.listening = key);
		PageInfo page = !linked || key.page == null ? null : KEY_PAGES.get(key.page);
		if (page == null) {
			return SettingsPanel.Card.of("key_" + key.id, text(key.translationKey), Component.empty(), bind);
		}
		String section = key.section == null ? null : text(key.section).getString();
		SettingsPanel.PageLink link = new SettingsPanel.PageLink(page.icon(), key.page, section,
				() -> Component.translatable("screen.mccinfo.settings.go_to", text(page.name())));
		return SettingsPanel.Card.of("key_" + key.id, text(key.translationKey), Component.empty(), link, bind);
	}

	// Key name, or the held modifiers while waiting for a key
	private Component keyLabel(PrivateKeys.Key key) {
		if (key != this.listening) {
			return key.displayName();
		}
		int held = PrivateKeys.heldModifiers(net.minecraft.client.Minecraft.getInstance().getWindow());
		Component name = held != 0 ? PrivateKeys.modifiersName(held).copy().append("...") : key.displayName();
		return Component.literal("> ").append(name.copy().withStyle(ChatFormatting.YELLOW)).append(" <");
	}

	// Chat page
	private SettingsPanel.Page chat() {
		ModConfig config = ModConfig.get();
		List<SettingsPanel.Card> general = new ArrayList<>();
		List<SettingsPanel.Card> emojis = new ArrayList<>();
		List<SettingsPanel.Card> server = new ArrayList<>();
		List<SettingsPanel.Card> modChat = new ArrayList<>();
		// Chat section
		general.add(SettingsPanel.Card.of("chat_ping", text("screen.mccinfo.settings.chat_ping"),
				text("screen.mccinfo.settings.chat_ping.description"),
				toggle(() -> config.chatPing, value -> {
					config.chatPing = value;
					config.save();
				})));
		if (config.chatPing) {
			general.add(SettingsPanel.Card.child("ping_sound", text("screen.mccinfo.settings.ping_sound"),
					text("screen.mccinfo.settings.ping_sound.description"),
					toggle(() -> config.pingSound, value -> {
						config.pingSound = value;
						config.save();
					})));
			general.add(SettingsPanel.Card.child("ping_flash", text("screen.mccinfo.settings.ping_flash"),
					text("screen.mccinfo.settings.ping_flash.description"),
					toggle(() -> config.pingFlash, value -> {
						config.pingFlash = value;
						config.save();
					})));
		}
		general.add(SettingsPanel.Card.of("chat_copy", text("screen.mccinfo.settings.chat_copy"),
				text("screen.mccinfo.settings.chat_copy.description"),
				toggle(() -> config.chatCopy, value -> {
					config.chatCopy = value;
					config.save();
				})));
		general.add(SettingsPanel.Card.of("chat_inspect", text("screen.mccinfo.settings.chat_inspect"),
				text("screen.mccinfo.settings.chat_inspect.description"),
				toggle(() -> config.chatInspect, value -> {
					config.chatInspect = value;
					config.save();
				})));
		if (config.chatInspect && config.serverChats && config.focusReply) {
			general.add(SettingsPanel.Card.child("chat_focus_click", text("screen.mccinfo.settings.chat_focus_click"),
					text("screen.mccinfo.settings.chat_focus_click.description"),
					toggle(() -> config.chatFocusClick, value -> {
						config.chatFocusClick = value;
						config.save();
					})));
		}
		// Emojis section
		emojis.add(SettingsPanel.Card.of("emojis", text("screen.mccinfo.settings.emojis"),
				text("screen.mccinfo.settings.emojis.description"),
				toggle(() -> config.emojis, value -> {
					config.emojis = value;
					config.save();
				})));
		emojis.add(SettingsPanel.Card.of("auto_emojis", text("screen.mccinfo.settings.auto_emojis"),
				text("screen.mccinfo.settings.auto_emojis.description"),
				toggle(() -> config.autoEmojis, value -> {
					config.autoEmojis = value;
					config.save();
				})));
		// Server Chats section
		server.add(SettingsPanel.Card.of("server_chats", text("screen.mccinfo.settings.server_chats"),
				text("screen.mccinfo.settings.server_chats.description"),
				toggle(() -> config.serverChats, value -> {
					config.serverChats = value;
					config.save();
				})));
		if (config.serverChats) server.add(SettingsPanel.Card.child("focus_reply", text("screen.mccinfo.settings.focus_reply"),
				text("screen.mccinfo.settings.focus_reply.description"),
				toggle(() -> config.focusReply, value -> {
					config.focusReply = value;
					config.save();
				})));
		if (config.serverChats) server.add(SettingsPanel.Card.child("room_chats", text("screen.mccinfo.settings.room_chats"),
				text("screen.mccinfo.settings.room_chats.description"),
				toggle(() -> config.roomChats, value -> {
					config.roomChats = value;
					config.save();
				})));
		// MccInfo Chat section
		modChat.add(SettingsPanel.Card.of("mod_chat", text("screen.mccinfo.settings.mod_chat"),
				text("screen.mccinfo.settings.mod_chat.description"),
				toggle(() -> config.modChat, value -> {
					config.modChat = value;
					config.save();
					ModChat.settingsChanged();
				})));
		if (config.modChat) {
			modChat.add(SettingsPanel.Card.child("mod_chat_box", text("screen.mccinfo.settings.mod_chat_box"),
					text("screen.mccinfo.settings.mod_chat_box.description"),
					toggle(() -> config.modChatBox, value -> {
						config.modChatBox = value;
						config.save();
						ModChat.settingsChanged();
					})));
			if (config.modChatBox && Permissions.isStaff()) {
				modChat.add(SettingsPanel.Card.grandchild("mod_chat_box_channel", text("screen.mccinfo.settings.mod_chat_box_channel"),
						text("screen.mccinfo.settings.mod_chat_box_channel.description"),
						dropdown(() -> boxChannelName(config.modChatBoxChannel), BOX_CHANNELS, SettingsPages::boxChannelName, value -> {
							config.modChatBoxChannel = value;
							config.save();
							ModChat.settingsChanged();
						})));
			}
		}
		return new SettingsPanel.Page("chat", text("screen.mccinfo.settings.section.chat"), SettingsPanel.ICON_CHAT, List.of(
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.chat"), general),
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.emojis"), emojis),
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.server_chats"), server),
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.mod_chat"), modChat)));
	}

	// Utils page
	private SettingsPanel.Page utils(List<SettingsPanel.Section> extra) {
		ModConfig config = ModConfig.get();
		boolean utilsPerm = Permissions.has(Permissions.Perm.UTILS);
		// Transitions
		List<SettingsPanel.Card> transitions = new ArrayList<>();
		if (utilsPerm) transitions.add(SettingsPanel.Card.of("wipe_to_black", text("screen.mccinfo.settings.wipe_to_black"),
				text("screen.mccinfo.settings.wipe_to_black.description"),
				toggle(() -> config.wipeToBlack, value -> {
					config.wipeToBlack = value;
					config.save();
				})));
		if (utilsPerm && config.wipeToBlack) {
			transitions.add(SettingsPanel.Card.child("transition_style", text("screen.mccinfo.settings.transition_style"),
					text("screen.mccinfo.settings.transition_style.description"),
					dropdown(() -> TransitionWipe.styleName(TransitionWipe.style()), List.of(TransitionWipe.Style.values()), TransitionWipe::styleName, value -> {
						config.transitionStyle = value;
						config.save();
					})));
		}
		// Display
		List<SettingsPanel.Card> display = new ArrayList<>();
		display.add(SettingsPanel.Card.of("hide_first_person_cloak", text("screen.mccinfo.settings.hide_first_person_cloak"),
				text("screen.mccinfo.settings.hide_first_person_cloak.description"),
				toggle(() -> config.hideFirstPersonCloak, value -> {
					config.hideFirstPersonCloak = value;
					config.save();
				})));
		display.add(SettingsPanel.Card.of("show_inventory_cloak", text("screen.mccinfo.settings.show_inventory_cloak"),
				text("screen.mccinfo.settings.show_inventory_cloak.description"),
				toggle(() -> config.showInventoryCloak, value -> {
					config.showInventoryCloak = value;
					config.save();
				})));
		display.add(SettingsPanel.Card.of("hide_tab_dots", text("screen.mccinfo.settings.hide_tab_dots"),
				text("screen.mccinfo.settings.hide_tab_dots.description"),
				toggle(() -> config.hideTabDots, value -> {
					config.hideTabDots = value;
					config.save();
				})));
		display.add(SettingsPanel.Card.of("fix_tab_layout", text("screen.mccinfo.settings.fix_tab_layout"),
				text("screen.mccinfo.settings.fix_tab_layout.description"),
				toggle(() -> config.fixTabLayout, value -> {
					config.fixTabLayout = value;
					config.save();
				})));
		if (utilsPerm) display.add(SettingsPanel.Card.of("better_item_amounts", text("screen.mccinfo.settings.better_item_amounts"),
				text("screen.mccinfo.settings.better_item_amounts.description"),
				toggle(() -> config.betterItemAmounts, value -> {
					config.betterItemAmounts = value;
					config.save();
				})));
		if (utilsPerm && config.betterItemAmounts) display.add(SettingsPanel.Card.child("amount_font", text("screen.mccinfo.settings.amount_font"),
				text("screen.mccinfo.settings.amount_font.description"),
				dropdown(() -> BetterItemAmounts.amountFontName(BetterItemAmounts.amountFont()), List.of(BetterItemAmounts.AmountFont.values()),
						BetterItemAmounts::amountFontName, value -> {
							config.amountFont = value;
							config.save();
						})));
		// Navigator players and Blueprint Assembler
		if (utilsPerm) display.add(SettingsPanel.Card.of("player_numbers", text("screen.mccinfo.settings.player_numbers"),
				text("screen.mccinfo.settings.player_numbers.description"),
				toggle(() -> config.playerNumbers, value -> {
					config.playerNumbers = value;
					config.save();
				})));
		if (utilsPerm) display.add(SettingsPanel.Card.of("assembler_on_top", text("screen.mccinfo.settings.assembler_on_top"),
				text("screen.mccinfo.settings.assembler_on_top.description"),
				toggle(() -> config.assemblerOnTop, value -> {
					config.assemblerOnTop = value;
					config.save();
				})));
		// Forge and Assembler Notification and its options
		if (utilsPerm) display.add(SettingsPanel.Card.of("craft_notify", text("screen.mccinfo.settings.craft_notify"),
				text("screen.mccinfo.settings.craft_notify.description"),
				toggle(() -> config.craftNotify, value -> {
					config.craftNotify = value;
					config.save();
				})));
		if (utilsPerm && config.craftNotify) display.add(SettingsPanel.Card.child("craft_notify_toast", text("screen.mccinfo.settings.craft_notify_toast"),
				text("screen.mccinfo.settings.craft_notify_toast.description"),
				toggle(() -> config.craftNotifyToast, value -> {
					config.craftNotifyToast = value;
					config.save();
				})));
		if (utilsPerm && config.craftNotify) display.add(SettingsPanel.Card.child("craft_notify_chat", text("screen.mccinfo.settings.craft_notify_chat"),
				text("screen.mccinfo.settings.craft_notify_chat.description"),
				toggle(() -> config.craftNotifyChat, value -> {
					config.craftNotifyChat = value;
					config.save();
				})));
		if (utilsPerm && config.craftNotify) display.add(SettingsPanel.Card.child("craft_notify_sound", text("screen.mccinfo.settings.craft_notify_sound"),
				text("screen.mccinfo.settings.craft_notify_sound.description"),
				toggle(() -> config.craftNotifySound, value -> {
					config.craftNotifySound = value;
					config.save();
				})));
		if (utilsPerm) display.add(SettingsPanel.Card.of("mcc_jei", text("screen.mccinfo.settings.mcc_jei"),
				text("screen.mccinfo.settings.mcc_jei.description"),
				toggle(() -> config.mccJei, value -> {
					config.mccJei = value;
					config.save();
				})));
		if (utilsPerm) display.add(SettingsPanel.Card.of("cosmetic_preview", text("screen.mccinfo.settings.cosmetic_preview"),
				text("screen.mccinfo.settings.cosmetic_preview.description"),
				toggle(() -> config.cosmeticPreview, value -> {
					config.cosmeticPreview = value;
					config.save();
				})));
		if (utilsPerm) {
			display.add(SettingsPanel.Card.of("see_mod_badges", text("screen.mccinfo.settings.see_mod_badges"),
					text("screen.mccinfo.settings.see_mod_badges.description"),
					toggle(() -> config.seeModBadges, value -> {
						config.seeModBadges = value;
						config.save();
					})));
			display.add(SettingsPanel.Card.of("quest_lock", text("screen.mccinfo.settings.quest_lock"), text("screen.mccinfo.settings.quest_lock.description"),
					toggle(() -> config.questLock, value -> {
						config.questLock = value;
						config.save();
					})));
			display.add(SettingsPanel.Card.of("quest_progress", text("screen.mccinfo.settings.quest_progress"),
					text("screen.mccinfo.settings.quest_progress.description"),
					toggle(() -> config.questProgress, value -> {
						config.questProgress = value;
						config.save();
					})));
			display.add(SettingsPanel.Card.of("login_streak", text("screen.mccinfo.settings.login_streak"),
					text("screen.mccinfo.settings.login_streak.description"),
					toggle(() -> config.loginStreak, value -> {
						config.loginStreak = value;
						config.save();
					})));
		}
		display.addAll(extraCards("utils.navigation"));
		// Item icons
		List<SettingsPanel.Card> icons = new ArrayList<>();
		if (utilsPerm) icons.add(SettingsPanel.Card.of("not_owned_icon", text("screen.mccinfo.settings.not_owned_icon"),
				text("screen.mccinfo.settings.not_owned_icon.description"),
				toggle(() -> config.notOwnedIcon, value -> {
					config.notOwnedIcon = value;
					config.save();
				})));
		if (utilsPerm) icons.add(SettingsPanel.Card.of("missing_materials_icon", text("screen.mccinfo.settings.missing_materials_icon"),
				text("screen.mccinfo.settings.missing_materials_icon.description"),
				toggle(() -> config.missingMaterialsIcon, value -> {
					config.missingMaterialsIcon = value;
					config.save();
				})));
		if (utilsPerm) icons.add(SettingsPanel.Card.of("maxed_cosmetic_icon", text("screen.mccinfo.settings.maxed_cosmetic_icon"),
				text("screen.mccinfo.settings.maxed_cosmetic_icon.description"),
				toggle(() -> config.maxedCosmeticIcon, value -> {
					config.maxedCosmeticIcon = value;
					config.save();
				})));
		if (utilsPerm) {
			MccApi.KeyState donationKey = MccApi.state();
			icons.add(donationKey == MccApi.KeyState.NONE || donationKey == MccApi.KeyState.INVALID
					? SettingsPanel.Card.warning("wardrobe_donation_icon", text("screen.mccinfo.settings.wardrobe_donation_icon"),
							text("screen.mccinfo.settings.wardrobe_donation_icon.no_key"))
					: SettingsPanel.Card.of("wardrobe_donation_icon", text("screen.mccinfo.settings.wardrobe_donation_icon"),
							text("screen.mccinfo.settings.wardrobe_donation_icon.description"),
							toggle(() -> config.wardrobeDonationIcon, value -> {
								config.wardrobeDonationIcon = value;
								config.save();
							})));
			icons.add(donationKey == MccApi.KeyState.NONE || donationKey == MccApi.KeyState.INVALID
					? SettingsPanel.Card.warning("crate_chances", text("screen.mccinfo.settings.crate_chances"),
							text("screen.mccinfo.settings.crate_chances.no_key"))
					: SettingsPanel.Card.of("crate_chances", text("screen.mccinfo.settings.crate_chances"),
							text("screen.mccinfo.settings.crate_chances.description"),
							toggle(() -> config.crateChances, value -> {
								config.crateChances = value;
								config.save();
							})));
		}
		if (utilsPerm) icons.add(SettingsPanel.Card.of("locked_perk_icon", text("screen.mccinfo.settings.locked_perk_icon"),
				text("screen.mccinfo.settings.locked_perk_icon.description"),
				toggle(() -> config.lockedPerkIcon, value -> {
					config.lockedPerkIcon = value;
					config.save();
				})));
		if (utilsPerm) icons.add(SettingsPanel.Card.of("completed_collection_icon", text("screen.mccinfo.settings.completed_collection_icon"),
				text("screen.mccinfo.settings.completed_collection_icon.description"),
				toggle(() -> config.completedCollectionIcon, value -> {
					config.completedCollectionIcon = value;
					config.save();
				})));
		// Badges need a valid API key
		List<SettingsPanel.Card> badges = new ArrayList<>();
		MccApi.KeyState keyState = MccApi.state();
		if (keyState == MccApi.KeyState.NONE || keyState == MccApi.KeyState.INVALID) {
			badges.add(SettingsPanel.Card.warning("badges", text("screen.mccinfo.badges.title"), text("screen.mccinfo.settings.fish_collection.no_key")));
		} else {
			badges.add(SettingsPanel.Card.of("badges", text("screen.mccinfo.badges.title"), text("screen.mccinfo.settings.badges.description"),
					new SettingsPanel.Action(() -> text("screen.mccinfo.settings.open"), KEY_WIDTH,
							() -> Minecraft.getInstance().gui.setScreen(new leroidesafk.mccinfo.client.badges.BadgesScreen(this.screen)))));
			badges.addAll(badgeNotifyCards(config));
		}
		// Sections, Settings Info at the top
		List<SettingsPanel.Section> sections = new ArrayList<>();
		if (utilsPerm) {
			sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.menu"), List.of(SettingsPanel.Card.of("settings_info",
					text("screen.mccinfo.settings.settings_info"), text("screen.mccinfo.settings.settings_info.description"),
					toggle(() -> config.settingsInfo, value -> {
						config.settingsInfo = value;
						config.save();
					})))));
			sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.badges"), badges));
			sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.display"), display));
			sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.icons"), icons));
			sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.transitions"), transitions));
		}
		// Island Exchange, also needs a key
		List<SettingsPanel.Card> exchange = new ArrayList<>();
		if (utilsPerm) {
			exchange.add(keyState == MccApi.KeyState.NONE || keyState == MccApi.KeyState.INVALID
					? SettingsPanel.Card.warning("exchange_lowest_price", text("screen.mccinfo.settings.exchange_lowest_price"),
							text("screen.mccinfo.settings.exchange_lowest_price.no_key"))
					: SettingsPanel.Card.of("exchange_lowest_price", text("screen.mccinfo.settings.exchange_lowest_price"),
							text("screen.mccinfo.settings.exchange_lowest_price.description"),
							toggle(() -> config.exchangeLowestPrice, value -> {
								config.exchangeLowestPrice = value;
								config.save();
							})));
			// Tax Calculator, no key needed
			exchange.add(SettingsPanel.Card.of("exchange_tax", text("screen.mccinfo.settings.exchange_tax"),
					text("screen.mccinfo.settings.exchange_tax.description"),
					toggle(() -> config.exchangeTaxCalculator, value -> {
						config.exchangeTaxCalculator = value;
						config.save();
					})));
		}
		exchange.addAll(extraCards("utils.exchange"));
		if (!exchange.isEmpty()) {
			sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.exchange"), exchange));
		}
		sections.addAll(extra);
		return new SettingsPanel.Page("utils", text("screen.mccinfo.settings.utils"), SettingsPanel.ICON_UTILS, sections);
	}

	// Badge popularity notifications
	private List<SettingsPanel.Card> badgeNotifyCards(ModConfig config) {
		List<SettingsPanel.Card> cards = new ArrayList<>();
		cards.add(SettingsPanel.Card.of("badge_notify", text("screen.mccinfo.settings.badge_notify"), text("screen.mccinfo.settings.badge_notify.description"),
				toggle(() -> config.badgeNotify, value -> {
					config.badgeNotify = value;
					config.save();
				})));
		if (!config.badgeNotify) {
			return cards;
		}
		List<String> modes = List.of(leroidesafk.mccinfo.client.badges.BadgeNotifier.MODE_SUGGESTED, leroidesafk.mccinfo.client.badges.BadgeNotifier.MODE_GAMES);
		cards.add(SettingsPanel.Card.child("badge_notify_mode", text("screen.mccinfo.settings.badge_notify_mode"), text("screen.mccinfo.settings.badge_notify_mode.description"),
				dropdown(() -> text("screen.mccinfo.settings.badge_notify_mode." + config.badgeNotifyMode), modes,
						mode -> text("screen.mccinfo.settings.badge_notify_mode." + mode), value -> {
							config.badgeNotifyMode = value;
							config.save();
						})));
		if (leroidesafk.mccinfo.client.badges.BadgeNotifier.MODE_GAMES.equals(config.badgeNotifyMode)) {
			cards.add(new SettingsPanel.Card("badge_notify_games", text("screen.mccinfo.settings.badge_notify_games"),
					text("screen.mccinfo.settings.badge_notify_games.description"), List.of(), () -> leroidesafk.mccinfo.client.badges.Badges.modes().stream()
							.filter(mode -> mode.queue() != null)
							.map(mode -> new SettingsPanel.Chip(Component.literal(mode.name()).withStyle(config.badgeNotifyGames.contains(mode.id())
									? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY), () -> {
										if (!config.badgeNotifyGames.remove(mode.id())) {
											config.badgeNotifyGames.add(mode.id());
										}
										config.save();
									}, leroidesafk.mccinfo.client.badges.Badges.modeIcon(mode), false)).toList(), null, 1, false, false));
		}
		List<String> all = leroidesafk.mccinfo.client.badges.Badges.popularityLevels();
		List<String> levels = all.size() > 1 ? all.subList(1, all.size()) : all;
		cards.add(SettingsPanel.Card.child("badge_notify_popularity", text("screen.mccinfo.settings.badge_notify_popularity"),
				text("screen.mccinfo.settings.badge_notify_popularity.description"),
				dropdown(() -> leroidesafk.mccinfo.client.badges.Badges.levelName(config.badgeNotifyPopularity), levels,
						leroidesafk.mccinfo.client.badges.Badges::levelName, value -> {
					config.badgeNotifyPopularity = value;
					config.save();
				})));
		cards.add(SettingsPanel.Card.child("badge_notify_sound", text("screen.mccinfo.settings.badge_notify_sound"),
				text("screen.mccinfo.settings.badge_notify_sound.description"), toggle(() -> config.badgeNotifySound, value -> {
					config.badgeNotifySound = value;
					config.save();
				})));
		return cards;
	}

	// snake_case key to Title Case
	private static String words(String key) {
		StringBuilder text = new StringBuilder();
		for (String word : key.split("_")) {
			if (!word.isEmpty()) {
				text.append(text.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
			}
		}
		return text.toString();
	}

	// Parkour page
	private SettingsPanel.Page parkour() {
		ModConfig config = ModConfig.get();
		List<SettingsPanel.Card> splits = new ArrayList<>();
		splits.add(SettingsPanel.Card.of("parkour_splits", text("screen.mccinfo.settings.parkour_splits"),
				text("screen.mccinfo.settings.parkour_splits.description"),
				toggle(() -> config.parkourSplits, value -> {
					config.parkourSplits = value;
					config.save();
				})));
		splits.add(SettingsPanel.Card.of("parkour_split_timer", text("screen.mccinfo.settings.parkour_split_timer"),
				text("screen.mccinfo.settings.parkour_split_timer.description"),
				toggle(() -> config.parkourSplitTimer, value -> {
					config.parkourSplitTimer = value;
					config.save();
				})));
		splits.add(SettingsPanel.Card.of("parkour_split_chat", text("screen.mccinfo.settings.parkour_split_chat"),
				text("screen.mccinfo.settings.parkour_split_chat.description"),
				toggle(() -> config.parkourSplitChat, value -> {
					config.parkourSplitChat = value;
					config.save();
				})));
		splits.add(SettingsPanel.Card.of("parkour_split_improvements", text("screen.mccinfo.settings.parkour_split_improvements"),
				text("screen.mccinfo.settings.parkour_split_improvements.description"),
				toggle(() -> config.parkourSplitImprovements, value -> {
					config.parkourSplitImprovements = value;
					config.save();
				})));
		if (config.parkourSplitImprovements) {
			splits.add(SettingsPanel.Card.child("parkour_improvements_fishing_messages", text("screen.mccinfo.settings.parkour_improvements_fishing_messages"),
					text("screen.mccinfo.settings.parkour_improvements_fishing_messages.description"),
					toggle(() -> config.parkourImprovementsInFishingMessages, value -> {
						config.parkourImprovementsInFishingMessages = value;
						config.save();
					})));
		}
		splits.add(SettingsPanel.Card.of("parkour_improvement_at", text("screen.mccinfo.settings.parkour_improvement_at"),
				text("screen.mccinfo.settings.parkour_improvement_at.description"),
				new SettingsPanel.Slider(IMPROVEMENT_MIN, () -> IMPROVEMENT_MAX, 1, () -> config.parkourImprovementAt,
						value -> config.parkourImprovementAt = (int) Math.round(value), config::save,
						value -> Component.literal(Math.round(value) + "s"), () -> true, null, null)));
		splits.add(SettingsPanel.Card.of("parkour_split_mode", text("screen.mccinfo.settings.parkour_split_mode"),
				text("screen.mccinfo.settings.parkour_split_mode.description"),
				dropdown(() -> text(config.parkourSplitAverage ? "screen.mccinfo.settings.parkour_split_mode.average" : "screen.mccinfo.settings.parkour_split_mode.best"),
						List.of(false, true),
						average -> text(average ? "screen.mccinfo.settings.parkour_split_mode.average" : "screen.mccinfo.settings.parkour_split_mode.best"),
						average -> {
							config.parkourSplitAverage = average;
							config.save();
						})));
		splits.add(SettingsPanel.Card.of("parkour_clear_splits", text("screen.mccinfo.settings.parkour_clear_splits"),
				text("screen.mccinfo.settings.parkour_clear_splits.description"),
				new SettingsPanel.Action(() -> text("screen.mccinfo.settings.parkour_clear_splits.button"), KEY_WIDTH, () -> {
					Minecraft client = Minecraft.getInstance();
					Screen parent = client.gui.screen();
					client.gui.setScreen(new ConfirmScreen(confirmed -> {
						if (confirmed) {
							ParkourSplits.clear();
						}
						client.gui.setScreen(parent);
					}, text("screen.mccinfo.settings.parkour_clear_splits.confirm").copy().withStyle(ChatFormatting.RED),
							text("screen.mccinfo.settings.parkour_clear_splits.confirm_message")));
				})));
		// XP limit and Dojo medals
		List<SettingsPanel.Card> limit = List.of(SettingsPanel.Card.of("parkour_limit_tint", text("screen.mccinfo.settings.parkour_limit_tint"),
				text("screen.mccinfo.settings.parkour_limit_tint.description"),
				toggle(() -> config.parkourLimitTint, value -> {
					config.parkourLimitTint = value;
					config.save();
				})));
		List<SettingsPanel.Card> medals = List.of(SettingsPanel.Card.of("dojo_medal_icons", text("screen.mccinfo.settings.dojo_medal_icons"),
				text("screen.mccinfo.settings.dojo_medal_icons.description"),
				toggle(() -> config.dojoMedalIcons, value -> {
					config.dojoMedalIcons = value;
					config.save();
				})),
				SettingsPanel.Card.of("dojo_medal_amounts", text("screen.mccinfo.settings.dojo_medal_amounts"),
				text("screen.mccinfo.settings.dojo_medal_amounts.description"),
				toggle(() -> config.dojoMedalAmounts, value -> {
					config.dojoMedalAmounts = value;
					config.save();
				})));
		return new SettingsPanel.Page("parkour", text("screen.mccinfo.settings.parkour"), SettingsPanel.ICON_PARKOUR, List.of(
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.parkour_splits"), splits),
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.parkour_limit"), limit),
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.dojo_medals"), medals)));
	}

	// Widgets page
	private SettingsPanel.Page widgets() {
		ModConfig config = ModConfig.get();
		List<SettingsPanel.Card> cards = List.of(
				keyCard(Widgets.wheelKey()),
				SettingsPanel.Card.of("widget_duels", text("screen.mccinfo.settings.widget_duels"), text("screen.mccinfo.settings.widget_duels.description"),
						toggle(() -> config.widgetDuels, value -> {
							config.widgetDuels = value;
							config.save();
							Widgets.sendPrefs();
						})),
				SettingsPanel.Card.of("widget_waypoints", text("screen.mccinfo.settings.widget_waypoints"),
						text("screen.mccinfo.settings.widget_waypoints.description"),
						toggle(() -> config.widgetWaypoints, value -> {
							config.widgetWaypoints = value;
							config.save();
						})),
				SettingsPanel.Card.of("emote_sounds", text("screen.mccinfo.settings.emote_sounds"),
						text("screen.mccinfo.settings.emote_sounds.description"),
						toggle(() -> config.emoteSounds, value -> {
							config.emoteSounds = value;
							config.save();
						})));
		return new SettingsPanel.Page("widgets", text("screen.mccinfo.settings.widgets"), SettingsPanel.ICON_WIDGETS, List.of(
				new SettingsPanel.Section(text("screen.mccinfo.settings.widgets"), cards)));
	}

	// Simple Voice Chat icons and download page
	private static final Identifier SVC_MICROPHONE = Identifier.fromNamespaceAndPath("voicechat", "icons/microphone_button");
	private static final Identifier SVC_SPEAKER = Identifier.fromNamespaceAndPath("voicechat", "icons/speaker_button");
	private static final Identifier SVC_VOLUMES = Identifier.fromNamespaceAndPath("voicechat", "icons/adjust_volumes");
	private static final Identifier SVC_HIDE = Identifier.fromNamespaceAndPath("voicechat", "icons/hide_button");
	private static final String SVC_URL = "https://modrinth.com/plugin/simple-voice-chat/versions?g=";

	// Voice Chat page
	private SettingsPanel.Page voiceChat() {
		ModConfig config = ModConfig.get();
		List<SettingsPanel.Card> voice = new ArrayList<>();
		if (!VoiceChat.present()) {
			voice.add(SettingsPanel.Card.warning("voice_chat_missing", text("screen.mccinfo.settings.voice_chat_missing"),
					text("screen.mccinfo.settings.voice_chat_missing.description"),
					new SettingsPanel.Action(() -> text("screen.mccinfo.settings.voice_chat_missing.download"), 0,
							() -> com.mojang.blaze3d.Blaze3D.openUri(java.net.URI.create(SVC_URL + SharedConstants.getCurrentVersion().id() + "&l=fabric")))));
		} else {
			if (VoiceAdmin.disabled() && Permissions.isAdmin()) {
				voice.add(SettingsPanel.Card.warning("voice_chat_off", text("screen.mccinfo.settings.voice_chat_off"),
						text("screen.mccinfo.settings.voice_chat_off.admin")));
			}
			voice.add(SettingsPanel.Card.of("voice_chat", text("screen.mccinfo.settings.voice_chat"),
					text("screen.mccinfo.settings.voice_chat.description"),
					toggle(() -> config.voiceChatEnabled, value -> {
						config.voiceChatEnabled = value;
						config.save();
					})));
			if (config.voiceChatEnabled) {
				List<SettingsPanel.Control> controls = new ArrayList<>(List.of(
						new SettingsPanel.IconButton(SVC_MICROPHONE, true, VoiceChat::muted, VoiceChat::canMute,
								() -> text(!VoiceChat.canMute() ? "screen.mccinfo.settings.voice_chat_mute.ptt"
										: VoiceChat.muted() ? "screen.mccinfo.settings.voice_chat_mute.off" : "screen.mccinfo.settings.voice_chat_mute.on"),
								VoiceChat::toggleMuted),
						new SettingsPanel.IconButton(SVC_SPEAKER, true, VoiceChat::deafened, VoiceChat::canDeafen,
								() -> text(VoiceChat.deafened() ? "screen.mccinfo.settings.voice_chat_deafen.off" : "screen.mccinfo.settings.voice_chat_deafen.on"),
								VoiceChat::toggleDeafened),
						new SettingsPanel.IconButton(SVC_VOLUMES, false, () -> false, () -> true,
								() -> text("screen.mccinfo.settings.voice_chat_volumes"), () -> {
									Minecraft client = Minecraft.getInstance();
									client.gui.setScreen(new VoiceVolumesScreen(client.gui.screen()));
								}),
						new SettingsPanel.IconButton(SVC_HIDE, true, VoiceChat::hudIconsHidden, () -> true,
								() -> text(VoiceChat.hudIconsHidden() ? "screen.mccinfo.settings.voice_chat_hud.off" : "screen.mccinfo.settings.voice_chat_hud.on"),
								VoiceChat::toggleHudIcons)));
				if (VoiceSettings.available()) {
					controls.add(new SettingsPanel.Break());
					controls.add(new SettingsPanel.IconButton(SVC_MICROPHONE, true, () -> {
						VoiceSettings.micTestFrame();
						return !VoiceSettings.micTesting();
					}, VoiceSettings::micTestAvailable,
							() -> text(!VoiceSettings.micTestAvailable() ? "screen.mccinfo.settings.voice_mic_test.unavailable"
									: VoiceSettings.micTesting() ? "screen.mccinfo.settings.voice_mic_test.stop" : "screen.mccinfo.settings.voice_mic_test.start"),
							VoiceSettings::toggleMicTest));
					controls.add(new SettingsPanel.Meter(VoiceSettings::micMeter, 3));
				}
				voice.add(SettingsPanel.Card.wide("voice_chat_controls", text("screen.mccinfo.settings.voice_chat_controls"),
						text("screen.mccinfo.settings.voice_chat_controls.description"), controls.toArray(SettingsPanel.Control[]::new)));
				voice.add(SettingsPanel.Card.of("voice_chat_group", text("screen.mccinfo.settings.voice_chat_group"),
						text("screen.mccinfo.settings.voice_chat_group.description"),
						new SettingsPanel.Action(() -> text("screen.mccinfo.settings.open"), KEY_WIDTH, () -> {
							Minecraft client = Minecraft.getInstance();
							client.gui.setScreen(new VoiceGroupScreen(client.gui.screen()));
						})));
				voice.add(SettingsPanel.Card.of("voice_chat_icons", text("screen.mccinfo.settings.voice_chat_icons"),
						text("screen.mccinfo.settings.voice_chat_icons.description"),
						toggle(() -> config.voiceChatIcons, value -> {
							config.voiceChatIcons = value;
							config.save();
						})));
			}
		}
		List<SettingsPanel.Section> sections = new ArrayList<>();
		sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.voice"), voice));
		if (VoiceChat.present() && config.voiceChatEnabled && VoiceSettings.available()) {
			sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.voice_settings"), voiceSettings()));
		}
		return new SettingsPanel.Page("voice_chat", text("screen.mccinfo.settings.voice_chat"), SettingsPanel.ICON_VOICE, sections);
	}

	// Audio types of Simple Voice Chat
	private static final List<Integer> AUDIO_TYPES = List.of(VoiceSettings.AUDIO_NORMAL, VoiceSettings.AUDIO_REDUCED, VoiceSettings.AUDIO_OFF);
	private static final String[] AUDIO_TYPE_KEYS = {"normal", "reduced", "off"};

	// Simple Voice Chat settings
	private List<SettingsPanel.Card> voiceSettings() {
		List<SettingsPanel.Card> cards = new ArrayList<>();
		cards.add(SettingsPanel.Card.row("voice_devices",
				SettingsPanel.Card.of("voice_microphone", text("screen.mccinfo.settings.voice_microphone"), deviceDescription(VoiceSettings.microphone()),
						new SettingsPanel.Action(() -> text("screen.mccinfo.settings.select"), KEY_WIDTH, () -> openDevices(true))),
				SettingsPanel.Card.of("voice_speaker", text("screen.mccinfo.settings.voice_speaker"), deviceDescription(VoiceSettings.speaker()),
						new SettingsPanel.Action(() -> text("screen.mccinfo.settings.select"), KEY_WIDTH, () -> openDevices(false)))));
		cards.add(SettingsPanel.Card.of("voice_volume", text("screen.mccinfo.settings.voice_volume"), text("screen.mccinfo.settings.voice_volume.description"),
				new SettingsPanel.Slider(0, () -> Math.round(VoiceSettings.maxVolume() * 100.0), 1, () -> Math.round(VoiceSettings.volume() * 100.0),
						value -> VoiceSettings.setVolume(value / 100.0, false), VoiceSettings::saveVolume,
						value -> Component.literal(Math.round(value) + "%"), () -> true, null, null)));
		boolean canAgc = VoiceSettings.canAgc();
		boolean agc = canAgc && VoiceSettings.agc();
		if (canAgc) {
			cards.add(SettingsPanel.Card.of("voice_agc", text("screen.mccinfo.settings.voice_agc"),
					text(agc ? "screen.mccinfo.settings.voice_agc.description" : "screen.mccinfo.settings.voice_agc.warning"),
					toggle(VoiceSettings::agc, VoiceSettings::setAgc)));
		}
		if (!agc) {
			SettingsPanel.Slider gain = new SettingsPanel.Slider(VoiceSettings.MIN_GAIN, () -> VoiceSettings.MAX_GAIN, 1, VoiceSettings::gain,
					value -> VoiceSettings.setGain(value, false), VoiceSettings::saveGain,
					value -> {
						MutableComponent label = Component.translatable("screen.mccinfo.settings.voice_db", (value > 0 ? "+" : "") + Math.round(value));
						return value > VoiceSettings.GAIN_WARNING ? label.withStyle(ChatFormatting.RED) : label;
					}, () -> true, null,
					() -> VoiceSettings.gain() > VoiceSettings.GAIN_WARNING
							? Component.translatable("screen.mccinfo.settings.voice_gain.warning", Math.round(VoiceSettings.GAIN_WARNING)) : null);
			cards.add(canAgc
					? SettingsPanel.Card.child("voice_gain", text("screen.mccinfo.settings.voice_gain"), text("screen.mccinfo.settings.voice_gain.description"), gain)
					: SettingsPanel.Card.of("voice_gain", text("screen.mccinfo.settings.voice_gain"), text("screen.mccinfo.settings.voice_gain.description"), gain));
		}
		if (VoiceSettings.canDenoise()) {
			cards.add(SettingsPanel.Card.of("voice_denoiser", text("screen.mccinfo.settings.voice_denoiser"), text("screen.mccinfo.settings.voice_denoiser.description"),
					toggle(VoiceSettings::denoiser, VoiceSettings::setDenoiser)));
		}
		boolean voice = VoiceSettings.voiceActivation();
		cards.add(SettingsPanel.Card.of("voice_activation", text("screen.mccinfo.settings.voice_activation"),
				text("screen.mccinfo.settings.voice_activation.description"),
				dropdown(() -> activationName(VoiceSettings.voiceActivation()), List.of(false, true), SettingsPages::activationName, VoiceSettings::setVoiceActivation)));
		if (!voice) {
			cards.add(SettingsPanel.Card.child("voice_ptt", text("screen.mccinfo.settings.voice_ptt"), text("screen.mccinfo.settings.voice_ptt.description"),
					new SettingsPanel.Action(this::pttLabel, KEY_WIDTH, () -> {
						this.listening = null;
						this.listeningPtt = true;
					})));
		} else {
			if (VoiceSettings.canDenoise()) {
				cards.add(SettingsPanel.Card.child("voice_vad", text("screen.mccinfo.settings.voice_vad"), text("screen.mccinfo.settings.voice_vad.description"),
						toggle(VoiceSettings::vad, VoiceSettings::setVad)));
			}
			if (VoiceSettings.showsThreshold()) {
				cards.add(SettingsPanel.Card.child("voice_threshold", text("screen.mccinfo.settings.voice_threshold"),
						text("screen.mccinfo.settings.voice_threshold.description"),
						new SettingsPanel.Slider(VoiceSettings.MIN_THRESHOLD, () -> VoiceSettings.MAX_THRESHOLD, 1, VoiceSettings::threshold,
								value -> VoiceSettings.setThreshold(value, false), VoiceSettings::saveThreshold,
								value -> {
									MutableComponent label = Component.translatable("screen.mccinfo.settings.voice_db", Math.round(value));
									return value >= VoiceSettings.MAX_THRESHOLD ? label.withStyle(ChatFormatting.RED) : label;
								}, () -> true, VoiceSettings::micLevel,
								() -> VoiceSettings.threshold() >= VoiceSettings.MAX_THRESHOLD ? text("screen.mccinfo.settings.voice_threshold.warning") : null)));
			}
		}
		cards.add(SettingsPanel.Card.of("voice_audio_type", text("screen.mccinfo.settings.voice_audio_type"),
				text("screen.mccinfo.settings.voice_audio_type.description"),
				dropdown(() -> audioTypeName(VoiceSettings.audioType()), AUDIO_TYPES, SettingsPages::audioTypeName, VoiceSettings::setAudioType)));
		return cards;
	}

	// Push to talk key, between > < while waiting
	private Component pttLabel() {
		Component name = VoiceSettings.pttKeyName();
		return this.listeningPtt ? Component.literal("> ").append(name.copy().withStyle(ChatFormatting.YELLOW)).append(" <") : name;
	}

	// Names of the dropdown choices
	private static Component activationName(boolean voice) {
		return text(voice ? "screen.mccinfo.settings.voice_activation.voice" : "screen.mccinfo.settings.voice_activation.ptt");
	}

	private static Component audioTypeName(int type) {
		return text("screen.mccinfo.settings.voice_audio_type." + AUDIO_TYPE_KEYS[Math.clamp(type, 0, AUDIO_TYPE_KEYS.length - 1)]);
	}

	// Selected device, or the default one
	private static Component deviceDescription(String device) {
		Component name = device == null || device.isEmpty() ? text("screen.mccinfo.devices.default") : Component.literal(VoiceSettings.deviceName(device));
		return Component.translatable("screen.mccinfo.settings.voice_device.description", name);
	}

	// Microphone or speaker list
	private static void openDevices(boolean microphone) {
		Minecraft client = Minecraft.getInstance();
		client.gui.setScreen(new VoiceDeviceScreen(client.gui.screen(), microphone));
	}


	// Fishing page
	private SettingsPanel.Page fishing() {
		ModConfig config = ModConfig.get();
		boolean utilsPerm = Permissions.has(Permissions.Perm.UTILS);
		List<SettingsPanel.Card> display = new ArrayList<>();
		if (utilsPerm) {
			display.add(SettingsPanel.Card.of("fishing_messages", text("screen.mccinfo.events.fishing_messages"), text("screen.mccinfo.settings.fishing_messages.description"),
					toggle(() -> config.fishingMessages, value -> config.fishingMessages = value)));
			if (config.fishingMessages) {
				display.add(SettingsPanel.Card.child("fishing_messages_fishing_only", text("screen.mccinfo.settings.fishing_messages_fishing_only"),
						text("screen.mccinfo.settings.fishing_messages_fishing_only.description"),
						toggle(() -> config.fishingMessagesFishingOnly, value -> config.fishingMessagesFishingOnly = value)));
			}
			display.add(SettingsPanel.Card.of("compact_fishing_messages", text("screen.mccinfo.settings.compact_fishing_messages"),
					text("screen.mccinfo.settings.compact_fishing_messages.description"),
					toggle(() -> config.compactFishingMessages, value -> config.compactFishingMessages = value)));
			display.add(SettingsPanel.Card.of("depleted_flash", text("screen.mccinfo.settings.depleted_flash"),
					text("screen.mccinfo.settings.depleted_flash.description"),
					toggle(() -> config.depletedFlash, value -> {
						config.depletedFlash = value;
						config.save();
					})));
			display.add(SettingsPanel.Card.of("supply_durability", text("screen.mccinfo.settings.supply_durability"),
					text("screen.mccinfo.settings.supply_durability.description"),
					toggle(() -> config.supplyDurability, value -> {
						config.supplyDurability = value;
						config.save();
					})));
			display.add(SettingsPanel.Card.of("supply_broken_tint", text("screen.mccinfo.settings.supply_broken_tint"),
					text("screen.mccinfo.settings.supply_broken_tint.description"),
					toggle(() -> config.supplyBrokenTint, value -> {
						config.supplyBrokenTint = value;
						config.save();
					})));
		}
		display.addAll(extraCards("fishing.display"));

		MccApi.KeyState keyState = MccApi.state();
		boolean noKey = keyState == MccApi.KeyState.NONE || keyState == MccApi.KeyState.INVALID;
		List<SettingsPanel.Card> collection = new ArrayList<>();
		if (utilsPerm) {
			collection.add(noKey
					? SettingsPanel.Card.warning("fish_collection", text("screen.mccinfo.events.fish_collection"),
							text("screen.mccinfo.settings.fish_collection.no_key"))
					: SettingsPanel.Card.of("fish_collection", text("screen.mccinfo.events.fish_collection"),
							text("screen.mccinfo.settings.fish_collection.description"),
							new SettingsPanel.Action(() -> text("screen.mccinfo.settings.open"), KEY_WIDTH, () -> Minecraft.getInstance().gui.setScreen(new FishCollectionScreen(this.screen)))));
			collection.add(SettingsPanel.Card.of("best_island_icon", text("screen.mccinfo.settings.best_island_icon"),
					text("screen.mccinfo.settings.best_island_icon.description"),
					toggle(() -> config.bestIslandIcon, value -> config.bestIslandIcon = value)));
			collection.add(SettingsPanel.Card.of("island_wind_icons", text("screen.mccinfo.settings.island_wind_icons"),
					text("screen.mccinfo.settings.island_wind_icons.description"),
					toggle(() -> config.islandWindIcons, value -> config.islandWindIcons = value)));
			collection.add(SettingsPanel.Card.of("fish_check_icon", text("screen.mccinfo.settings.fish_check_icon"),
					text("screen.mccinfo.settings.fish_check_icon.description"),
					toggle(() -> config.fishCheckIcon, value -> config.fishCheckIcon = value)));
			collection.add(SettingsPanel.Card.of("perk_upgrade_icon", text("screen.mccinfo.settings.perk_upgrade_icon"),
					text("screen.mccinfo.settings.perk_upgrade_icon.description"),
					toggle(() -> config.perkUpgradeIcon, value -> config.perkUpgradeIcon = value)));
			// Perk levels and their style
			collection.add(SettingsPanel.Card.of("perk_levels",text("screen.mccinfo.settings.perk_levels"),
					text("screen.mccinfo.settings.perk_levels.description"),
					toggle(() -> config.perkLevels, value -> {
						config.perkLevels = value;
						config.save();
					})));
			if (config.perkLevels) {
				collection.add(SettingsPanel.Card.child("perk_level_style", text("screen.mccinfo.settings.perk_level_style"),
						text("screen.mccinfo.settings.perk_level_style.description"),
						dropdown(() -> BetterItemAmounts.perkLevelStyleName(BetterItemAmounts.perkLevelStyle()), List.of(BetterItemAmounts.PerkLevelStyle.values()),
								BetterItemAmounts::perkLevelStyleName, value -> {
									config.perkLevelStyle = value;
									config.save();
								})));
			}
		}

		List<SettingsPanel.Section> sections = new ArrayList<>();
		sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.collection"), collection));
		sections.add(new SettingsPanel.Section(text("screen.mccinfo.settings.section.display"), display));
		sections.addAll(extraSections("fishing"));
		return new SettingsPanel.Page("fishing", text("screen.mccinfo.events.fishing"), SettingsPanel.ICON_FISHING, sections);
	}

	// Halloween 2026 page
	private SettingsPanel.Page halloween() {
		ModConfig config = ModConfig.get();
		List<SettingsPanel.Card> overlays = new ArrayList<>();
		overlays.add(SettingsPanel.Card.of("event_timer", text("screen.mccinfo.settings.event_timer"), text("screen.mccinfo.settings.event_timer.description"),
				toggle(() -> config.halloweenTimer, value -> config.halloweenTimer = value)));
		overlays.add(SettingsPanel.Card.of("ticket_counter", text("screen.mccinfo.settings.ticket_counter"), text("screen.mccinfo.settings.ticket_counter.description"),
				toggle(() -> config.carnivalTickets, value -> config.carnivalTickets = value)));
		if (config.carnivalTickets) {
			overlays.add(SettingsPanel.Card.child("tickets_fishing_only", text("screen.mccinfo.settings.tickets_fishing_only"),
					text("screen.mccinfo.settings.tickets_fishing_only.description"),
					toggle(() -> config.ticketsFishingOnly, value -> config.ticketsFishingOnly = value)));
		}
		List<SettingsPanel.Card> fishing = new ArrayList<>(extraCards("halloween.fishing"));
		fishing.add(SettingsPanel.Card.of("ticket_icons", text("screen.mccinfo.settings.ticket_icons"), text("screen.mccinfo.settings.ticket_icons.description"),
				toggle(() -> config.ticketIcons, value -> config.ticketIcons = value)));
		return new SettingsPanel.Page("halloween_2026", text("screen.mccinfo.events.halloween_timer"), SettingsPanel.ICON_HALLOWEEN, List.of(
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.overlays"), overlays),
				new SettingsPanel.Section(text("screen.mccinfo.events.fishing"), fishing)));
	}

	// Summer 2026 page
	private SettingsPanel.Page summer() {
		ModConfig config = ModConfig.get();
		return new SettingsPanel.Page("summer_2026", text("screen.mccinfo.events.summer_hearts"), SettingsPanel.ICON_SUMMER, List.of(
				new SettingsPanel.Section(text("screen.mccinfo.settings.section.fish_orders"), List.of(
						SettingsPanel.Card.of("fish_heart", text("screen.mccinfo.settings.fish_heart"), text("screen.mccinfo.settings.fish_heart.description"),
								toggle(() -> config.summerHearts, value -> config.summerHearts = value))))));
	}

	// Channels of the MccInfo chat box
	private static final List<String> BOX_CHANNELS = List.of("mccinfo", "mod", "both");

	private static Component boxChannelName(String channel) {
		return text(switch (channel) {
			case "mccinfo" -> "screen.mccinfo.settings.mod_chat_box_channel.mccinfo";
			case "mod" -> "screen.mccinfo.settings.mod_chat_box_channel.mod";
			default -> "screen.mccinfo.settings.mod_chat_box_channel.both";
		});
	}

	// Dropdown as wide as its longest choice
	static <T> SettingsPanel.Dropdown dropdown(java.util.function.Supplier<Component> label, List<T> values, Function<T, Component> name,
			java.util.function.Consumer<T> select) {
		int width = 0;
		for (T value : values) {
			width = Math.max(width, Minecraft.getInstance().font.width(name.apply(value)));
		}
		return dropdown(label, values, name, select, width + DROPDOWN_EXTRA);
	}

	// Dropdown with a given width
	static <T> SettingsPanel.Dropdown dropdown(java.util.function.Supplier<Component> label, List<T> values, Function<T, Component> name,
			java.util.function.Consumer<T> select, int width) {
		return new SettingsPanel.Dropdown(label, width, values.stream().map(name).toList(), index -> select.accept(values.get(index)));
	}

	// Cards and sections of the private module, by slot
	static void addCards(String slot, java.util.function.Supplier<List<SettingsPanel.Card>> cards) {
		EXTRA_CARDS.computeIfAbsent(slot, key -> new ArrayList<>()).add(cards);
	}

	static void addSections(String page, java.util.function.Supplier<List<SettingsPanel.Section>> sections) {
		EXTRA_SECTIONS.computeIfAbsent(page, key -> new ArrayList<>()).add(sections);
	}

	// Everything added to a slot
	private static List<SettingsPanel.Card> extraCards(String slot) {
		List<SettingsPanel.Card> cards = new ArrayList<>();
		for (java.util.function.Supplier<List<SettingsPanel.Card>> supplier : EXTRA_CARDS.getOrDefault(slot, List.of())) {
			cards.addAll(supplier.get());
		}
		return cards;
	}

	private static List<SettingsPanel.Section> extraSections(String page) {
		List<SettingsPanel.Section> sections = new ArrayList<>();
		for (java.util.function.Supplier<List<SettingsPanel.Section>> supplier : EXTRA_SECTIONS.getOrDefault(page, List.of())) {
			sections.addAll(supplier.get());
		}
		return sections;
	}
}
