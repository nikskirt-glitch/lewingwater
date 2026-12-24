package ru.livingwater.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.level.material.Fluids;
import org.lwjgl.glfw.GLFW;
import ru.livingwater.ConfigStore;
import ru.livingwater.SyncPayload;
import ru.livingwater.core.Settings;

public class LivingWaterClient implements ClientModInitializer {
    public static final String LOOK_CONFIG = "livingwater-client.json";
    /** Внешний вид: свой у каждого игрока. */
    public static final Settings LOOK = new Settings();
    /** Копия настроек сервера для меню. */
    public static final Settings SERVER = new Settings();
    public static boolean serverHasMod;

    @Override
    public void onInitializeClient() {
        ConfigStore.load(LOOK, LOOK_CONFIG);
        WaterLook water = new WaterLook();
        FluidRenderHandlerRegistry.INSTANCE.register(Fluids.WATER, Fluids.FLOWING_WATER, water);

        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE, (payload, context) -> {
            ConfigStore.fromJson(SERVER, payload.json());
            serverHasMod = true;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            serverHasMod = false;
            SERVER.reset();
        });

        KeyMapping open = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.livingwater.settings", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.livingwater"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.consumeClick()) {
                if (client.screen == null) client.setScreen(new SettingsScreen("water"));
            }
        });
    }
}
