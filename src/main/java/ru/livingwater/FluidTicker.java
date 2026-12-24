package ru.livingwater;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import ru.livingwater.core.FlowRules;
import ru.livingwater.core.FluidPhysics;
import ru.livingwater.core.Regions;
import ru.livingwater.core.Settings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class FluidTicker {
    private static final class Budget {
        long time = -1;
        int used;
    }

    private static final Map<ResourceKey<Level>, Budget> BUDGETS = new HashMap<>();
    /** Неполные клетки, которые могут высохнуть, наполниться дождём или застыть. */
    private static final Map<ResourceKey<Level>, LinkedHashSet<Long>> PUDDLES = new HashMap<>();

    private FluidTicker() {
    }

    public static void clear() {
        BUDGETS.clear();
        PUDDLES.clear();
    }

    /** @return true, если тик обработан модом и ванильную логику надо пропустить */
    public static boolean tick(ServerLevel level, BlockPos pos, FluidState state) {
        boolean lava = state.getType().isSame(Fluids.LAVA);
        if (!lava && !state.getType().isSame(Fluids.WATER)) return false;
        if (!LivingWater.isRealistic(level, pos, lava)) return false;
        // Затопленные блоки и водоросли держат свою воду и никуда её не льют
        if (!(level.getBlockState(pos).getBlock() instanceof LiquidBlock)) return true;

        Settings s = LivingWater.SETTINGS;
        Budget budget = BUDGETS.computeIfAbsent(level.dimension(), k -> new Budget());
        if (budget.time != level.getGameTime()) {
            budget.time = level.getGameTime();
            budget.used = 0;
        }
        if (++budget.used > s.get("maxUpdates")) {
            level.scheduleTick(pos, state.getType(), 1 + level.getRandom().nextInt(4));
            return true;
        }

        LevelGrid grid = new LevelGrid(level, lava);
        if (isReservoir(level, pos, lava) && state.getAmount() < 8) {
            grid.set(pos.getX(), pos.getY(), pos.getZ(), 8);
        } else if (absorbedByOcean(level, pos, lava)) {
            grid.set(pos.getX(), pos.getY(), pos.getZ(), 0);
            return true;
        }

        FlowRules rules = lava
                ? new FlowRules(s.get("lavaViscosity"), Math.min(8, s.get("searchDistance")), s.get("searchNodes"), s.on("lavaPressure"))
                : new FlowRules(s.get("waterViscosity"), s.get("searchDistance"), s.get("searchNodes"), s.on("waterPressure"));
        FluidPhysics.Result result = FluidPhysics.step(grid, pos.getX(), pos.getY(), pos.getZ(), rules, level.getRandom().nextInt(4));
        if (result.moved()) effects(level, pos, lava, result);

        FluidState after = level.getFluidState(pos);
        if (!after.isEmpty() && after.getAmount() < 8) {
            LinkedHashSet<Long> set = PUDDLES.computeIfAbsent(level.dimension(), k -> new LinkedHashSet<>());
            if (set.size() < 20000) set.add(pos.asLong());
        }
        return true;
    }

    private static boolean isOceanOrRiver(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).is(BiomeTags.IS_OCEAN) || level.getBiome(pos).is(BiomeTags.IS_RIVER);
    }

    private static boolean isReservoir(ServerLevel level, BlockPos pos, boolean lava) {
        if (!LivingWater.SETTINGS.on("infiniteOceans")) return false;
        if (lava) return level.dimension() == Level.NETHER && pos.getY() < 32;
        // Только верхние 16 блоков моря: в пещерах под океаном вода остаётся конечной
        int sea = level.getSeaLevel();
        return level.dimension() == Level.OVERWORLD && pos.getY() < sea && pos.getY() >= sea - 16
                && isOceanOrRiver(level, pos);
    }

    /** Лишняя вода, вылитая поверх моря, растворяется в нём. */
    private static boolean absorbedByOcean(ServerLevel level, BlockPos pos, boolean lava) {
        if (lava || !LivingWater.SETTINGS.on("infiniteOceans") || level.dimension() != Level.OVERWORLD) return false;
        if (pos.getY() != level.getSeaLevel() || !isOceanOrRiver(level, pos)) return false;
        FluidState below = level.getFluidState(pos.below());
        return below.getType().isSame(Fluids.WATER) && below.isSource() && level.getFluidState(pos).getAmount() < 8;
    }

    private static void effects(ServerLevel level, BlockPos pos, boolean lava, FluidPhysics.Result result) {
        Settings s = LivingWater.SETTINGS;
        boolean splash = result.fallen() >= 3 && !level.getBlockState(pos.below(2)).isAir();
        if (splash && s.on("splashes") && level.getRandom().nextInt(3) == 0) {
            level.sendParticles(lava ? ParticleTypes.LAVA : ParticleTypes.SPLASH,
                    pos.getX() + 0.5, pos.getY() - 0.1, pos.getZ() + 0.5, lava ? 2 : 14, 0.35, 0.1, 0.35, 0.05);
            if (!lava) {
                level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                        1, 0.25, 0.05, 0.25, 0.01);
            }
        }
        if (s.on("sounds") && (splash || result.spread() >= 2) && level.getRandom().nextInt(48) == 0) {
            level.playSound(null, pos, lava ? SoundEvents.LAVA_POP : SoundEvents.WATER_AMBIENT,
                    SoundSource.BLOCKS, 0.5f, 0.8f + level.getRandom().nextFloat() * 0.4f);
        }
    }

    public static void serverTick(MinecraftServer server) {
        int time = server.getTickCount();
        if (time % 10 == 0) springs(server);
        if (time % 100 == 0) puddles(server);
    }

    private static void springs(MinecraftServer server) {
        for (Regions.Spring spring : LivingWater.regions.springs) {
            for (ServerLevel level : server.getAllLevels()) {
                if (!level.dimension().location().toString().equals(spring.dim)) continue;
                BlockPos pos = new BlockPos(spring.x, spring.y, spring.z);
                if (!level.isLoaded(pos)) continue;
                LevelGrid grid = new LevelGrid(level, spring.lava);
                int amount = grid.amount(spring.x, spring.y, spring.z);
                if (amount >= 0 && amount < 8) grid.set(spring.x, spring.y, spring.z, 8);
                else if (amount == 8) {
                    FluidState state = level.getFluidState(pos);
                    level.scheduleTick(pos, state.getType(), 1);
                }
            }
        }
    }

    private static void puddles(MinecraftServer server) {
        Settings s = LivingWater.SETTINGS;
        for (ServerLevel level : server.getAllLevels()) {
            LinkedHashSet<Long> set = PUDDLES.get(level.dimension());
            if (set == null || set.isEmpty()) continue;
            List<Long> batch = new ArrayList<>(500);
            for (Long packed : set) {
                batch.add(packed);
                if (batch.size() >= 500) break;
            }
            for (Long packed : batch) {
                set.remove(packed);
                BlockPos pos = BlockPos.of(packed);
                if (!level.isLoaded(pos)) continue;
                BlockState state = level.getBlockState(pos);
                FluidState fluid = state.getFluidState();
                if (!(state.getBlock() instanceof LiquidBlock) || fluid.getAmount() >= 8) continue;
                boolean lava = fluid.getType().isSame(Fluids.LAVA);
                if (!LivingWater.isRealistic(level, pos, lava)) continue;
                LevelGrid grid = new LevelGrid(level, lava);
                if (lava) {
                    if (s.on("lavaCooling") && fluid.getAmount() <= 2 && level.getRandom().nextInt(8) == 0) {
                        level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
                        level.levelEvent(1501, pos, 0);
                        continue;
                    }
                } else if (s.on("rainRefill") && level.isRainingAt(pos.above())) {
                    if (level.getRandom().nextInt(4) == 0) {
                        grid.set(pos.getX(), pos.getY(), pos.getZ(), fluid.getAmount() + 1);
                    }
                } else if (s.on("evaporation") && fluid.getAmount() == 1 && level.getRandom().nextInt(10) == 0) {
                    grid.set(pos.getX(), pos.getY(), pos.getZ(), 0);
                    continue;
                }
                set.add(packed);
            }
        }
    }
}
