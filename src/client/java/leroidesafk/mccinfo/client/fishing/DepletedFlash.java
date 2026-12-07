package leroidesafk.mccinfo.client.fishing;

import leroidesafk.mccinfo.client.ModConfig;
import leroidesafk.mccinfo.client.gui.OverlayStyle;
import leroidesafk.mccinfo.client.relay.Permissions;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLVideo;

import java.util.Locale;

// Taskbar flash when the fishing spot is depleted
public final class DepletedFlash {
	private static final String DEPLETED_MESSAGE = "this spot is depleted";

	private DepletedFlash() {
	}

	public static void register() {
		// Hidden messages too, Fishing Messages can remove it from the chat
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> onMessage(message));
		ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> onMessage(message));
	}

	private static void onMessage(Component message) {
		Minecraft client = Minecraft.getInstance();
		if (!ModConfig.get().depletedFlash || !Permissions.has(Permissions.Perm.UTILS) || !OverlayStyle.onMccIsland() || client.getWindow().isFocused()) {
			return;
		}
		if (message.getString().toLowerCase(Locale.ROOT).contains(DEPLETED_MESSAGE)) {
			SDLVideo.SDL_FlashWindow(client.getWindow().handle(), SDLVideo.SDL_FLASH_UNTIL_FOCUSED);
		}
	}
}
