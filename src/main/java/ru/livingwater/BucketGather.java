package ru.livingwater;

import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Пустым ведром можно собрать неполную воду из соседних клеток, если в сумме набирается целый блок. */
public final class BucketGather {
    private BucketGather() {
    }

    public static void register() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!(world instanceof ServerLevel level) || player.isSpectator() || !stack.is(Items.BUCKET)
                    || !LivingWater.SETTINGS.on("bucketGather")) {
                return InteractionResultHolder.pass(stack);
            }
            Vec3 from = player.getEyePosition();
            Vec3 to = from.add(player.getViewVector(1.0f).scale(player.blockInteractionRange()));
            BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
            if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
            BlockPos start = hit.getBlockPos();
            FluidState first = level.getFluidState(start);
            if (first.isEmpty() || first.isSource() || !(level.getBlockState(start).getBlock() instanceof LiquidBlock)
                    || !level.mayInteract(player, start)) {
                return InteractionResultHolder.pass(stack);
            }
            boolean lava = first.getType().isSame(Fluids.LAVA);
            if (!LivingWater.isRealistic(level, start, lava)) return InteractionResultHolder.pass(stack);

            LevelGrid grid = new LevelGrid(level, lava);
            List<BlockPos> cells = new ArrayList<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            Set<BlockPos> seen = new HashSet<>();
            queue.add(start);
            seen.add(start);
            int total = 0;
            while (!queue.isEmpty() && total < 8 && seen.size() < 200) {
                BlockPos pos = queue.poll();
                int amount = grid.amount(pos.getX(), pos.getY(), pos.getZ());
                if (amount <= 0) continue;
                cells.add(pos);
                total += amount;
                for (Direction dir : Direction.values()) {
                    BlockPos next = pos.relative(dir);
                    if (seen.add(next)) queue.add(next);
                }
            }
            if (total < 8) {
                player.displayClientMessage(Component.translatable("message.livingwater.not_enough", total), true);
                return InteractionResultHolder.pass(stack);
            }
            int need = 8;
            for (BlockPos pos : cells) {
                if (need <= 0) break;
                int amount = grid.amount(pos.getX(), pos.getY(), pos.getZ());
                int taken = Math.min(amount, need);
                grid.set(pos.getX(), pos.getY(), pos.getZ(), amount - taken);
                need -= taken;
            }
            level.playSound(null, start, lava ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL,
                    SoundSource.BLOCKS, 1.0f, 1.0f);
            ItemStack full = new ItemStack(lava ? Items.LAVA_BUCKET : Items.WATER_BUCKET);
            return InteractionResultHolder.success(ItemUtils.createFilledResult(stack, player, full));
        });
    }
}
