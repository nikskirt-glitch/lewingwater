package ru.livingwater.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.livingwater.Displacement;
import ru.livingwater.LivingWater;

@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
    @Unique
    private static final ThreadLocal<FluidState> livingwater$before = new ThreadLocal<>();

    @Inject(method = "place", at = @At("HEAD"))
    private void livingwater$remember(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        livingwater$before.remove();
        if (context.getLevel() instanceof ServerLevel level
                && level.getBlockState(context.getClickedPos()).getBlock() instanceof LiquidBlock) {
            livingwater$before.set(level.getFluidState(context.getClickedPos()));
        }
    }

    @Inject(method = "place", at = @At("RETURN"))
    private void livingwater$displace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        FluidState before = livingwater$before.get();
        livingwater$before.remove();
        if (before == null || !cir.getReturnValue().consumesAction()) return;
        if (!(context.getLevel() instanceof ServerLevel level) || !LivingWater.SETTINGS.on("displacement")) return;
        BlockPos pos = context.getClickedPos();
        if (!level.getFluidState(pos).isEmpty()) return;
        boolean lava = before.getType().isSame(Fluids.LAVA);
        if (LivingWater.isRealistic(level, pos, lava)) Displacement.push(level, pos, before.getAmount(), lava);
    }
}
