package ru.livingwater;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import ru.livingwater.core.FluidGrid;

/** Мир Minecraft для физики. Один объект на один вид жидкости. */
public final class LevelGrid implements FluidGrid {
    private final ServerLevel level;
    private final boolean lava;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    public LevelGrid(ServerLevel level, boolean lava) {
        this.level = level;
        this.lava = lava;
    }

    private FlowingFluid fluid() {
        return lava ? Fluids.LAVA : Fluids.WATER;
    }

    @Override
    public int amount(int x, int y, int z) {
        cursor.set(x, y, z);
        if (level.isOutsideBuildHeight(y) || !level.isLoaded(cursor)) return SOLID;
        // Зоны обычной воды для реалистичной жидкости являются стеной
        if (LivingWater.inVanillaZone(level, cursor)) return SOLID;
        BlockState state = level.getBlockState(cursor);
        FluidState here = state.getFluidState();
        if (state.getBlock() instanceof LiquidBlock) {
            return here.getType().isSame(fluid()) ? here.getAmount() : OTHER;
        }
        if (!here.isEmpty()) return SOLID;
        if (state.isAir()) return 0;
        return canWashAway(state) ? 0 : SOLID;
    }

    private static boolean canWashAway(BlockState state) {
        if (!LivingWater.SETTINGS.on("washAway")) return false;
        Block block = state.getBlock();
        if (block instanceof LiquidBlockContainer || block instanceof DoorBlock || state.is(BlockTags.SIGNS)) return false;
        if (state.is(Blocks.LADDER) || state.is(Blocks.SUGAR_CANE) || state.is(Blocks.BUBBLE_COLUMN)
                || state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL)
                || state.is(Blocks.END_GATEWAY) || state.is(Blocks.STRUCTURE_VOID)) return false;
        return !state.blocksMotion();
    }

    @Override
    public void set(int x, int y, int z, int amount) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState old = level.getBlockState(pos);
        BlockState next;
        if (amount <= 0) {
            next = Blocks.AIR.defaultBlockState();
        } else if (amount >= 8) {
            next = fluid().getSource(false).createLegacyBlock();
        } else {
            next = fluid().getFlowing(amount, false).createLegacyBlock();
        }
        if (old == next) return;
        if (!old.isAir() && !(old.getBlock() instanceof LiquidBlock)) {
            if (lava) {
                level.levelEvent(1501, pos, 0);
            } else {
                BlockEntity entity = old.hasBlockEntity() ? level.getBlockEntity(pos) : null;
                Block.dropResources(old, level, pos, entity);
            }
        }
        level.setBlock(pos, next, Block.UPDATE_ALL);
        if (amount > 0) {
            level.scheduleTick(pos, next.getFluidState().getType(), fluid().getTickDelay(level));
        }
    }

    @Override
    public void react(int x, int y, int z, int ox, int oy, int oz) {
        BlockPos from = new BlockPos(x, y, z);
        BlockPos to = new BlockPos(ox, oy, oz);
        FluidState other = level.getFluidState(to);
        // Ваниль могла успеть превратить клетку в камень раньше нас
        if (other.isEmpty() || level.getFluidState(from).isEmpty()) return;
        Block result;
        if (lava) {
            result = oy < y ? Blocks.STONE : Blocks.COBBLESTONE;
        } else {
            result = other.isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE;
        }
        level.setBlock(to, result.defaultBlockState(), Block.UPDATE_ALL);
        level.levelEvent(1501, to, 0);
        set(x, y, z, level.getFluidState(from).getAmount() - 1);
    }
}
