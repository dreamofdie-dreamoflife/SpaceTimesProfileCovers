package dev.spacetimescovers;

import com.google.gson.Gson;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ProfileCovers implements ClientModInitializer {
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("spacetimescovers").resolve("config.json");
    private static final Gson JSON = new Gson();
    private record Settings(String selected) {}
    public static volatile String selected = "";
    private static KeyMapping openKey;

    static boolean isGalleryKey(net.minecraft.client.input.KeyEvent event) {
        return openKey != null && openKey.matches(event);
    }

    @Override
    public void onInitializeClient() {
        try {
            if (Files.isRegularFile(CONFIG)) {
                Settings settings = JSON.fromJson(Files.readString(CONFIG), Settings.class);
                if (settings != null && settings.selected() != null) selected = settings.selected();
            }
        } catch (IOException | RuntimeException e) {
            LoggerFactory.getLogger("ProfileCovers").warn("Unable to read selection", e);
        }

        openKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.spacetimescovers.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9,
                KeyMapping.Category.register(net.minecraft.resources.Identifier.fromNamespaceAndPath("spacetimescovers", "gallery"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new CoversScreen());
            }
        });
        Catalog.refresh();
    }

    static void select(String id) {
        selected = id;
        try {
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, JSON.toJson(new Settings(id)));
        } catch (IOException e) {
            LoggerFactory.getLogger("ProfileCovers").warn("Unable to save selection", e);
        }
    }
}
