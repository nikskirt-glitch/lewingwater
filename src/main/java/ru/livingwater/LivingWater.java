package ru.livingwater;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.livingwater.core.Regions;
import ru.livingwater.core.Settings;

public class LivingWater implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("livingwater");
    public static final String CONFIG = "livingwater.json";
    public static final Settings SETTINGS = new Settings();
    public static Regions regions = new Regions();

    @Override
    public void onInitialize() {
        ConfigStore.load(SETTINGS, CONFIG);
        PayloadTypeRegistry.playS2C().register(SyncPayload.TYPE, SyncPayload.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(LwCommands.build("livingwater"));
            dispatcher.register(LwCommands.build("lw"));
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> regions = ConfigStore.loadRegions(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            FluidTicker.clear();
            regions = new Regions();
        });
        ServerTickEvents.END_SERVER_TICK.register(FluidTicker::serverTick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));
        BucketGather.register();
    }

    public static void sync(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, SyncPayload.TYPE)) {
            ServerPlayNetworking.send(player, new SyncPayload(ConfigStore.toJson(SETTINGS)));
        }
    }

    public static void syncAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sync(player);
    }

    public static boolean inVanillaZone(Level level, BlockPos pos) {
        if (regions.zones.isEmpty()) return false;
        return regions.inZone(level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ());
    }

    /** Работает ли в этой точке реалистичная физика. */
    public static boolean isRealistic(Level level, BlockPos pos, boolean lava) {
        if (!SETTINGS.on(lava ? "lavaRealistic" : "waterRealistic")) return false;
        String dimension = level.dimension() == Level.NETHER ? "nether"
                : level.dimension() == Level.END ? "end" : "overworld";
        if (!SETTINGS.on(dimension)) return false;
        if (inVanillaZone(level, pos)) return false;
        if (!lava && !SETTINGS.on("realOceans")
                && (level.getBiome(pos).is(BiomeTags.IS_OCEAN) || level.getBiome(pos).is(BiomeTags.IS_RIVER))) {
            return false;
        }
        return true;
    }
}
