package ru.livingwater.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.livingwater.FluidTicker;
import ru.livingwater.LivingWater;

@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void livingwater$tick(Level level, BlockPos pos, FluidState state, CallbackInfo ci) {
        if (level instanceof ServerLevel server && FluidTicker.tick(server, pos, state)) ci.cancel();
    }

    /** Обычная вода из зоны не вытекает наружу, иначе получился бы бесконечный насос. */
    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void livingwater$keepInZone(LevelAccessor accessor, BlockPos pos, BlockState blockState,
                                        Direction direction, FluidState state, CallbackInfo ci) {
        if (accessor instanceof Level level) {
            boolean lava = state.getType().isSame(Fluids.LAVA);
            if (LivingWater.inVanillaZone(level, pos.relative(direction.getOpposite()))
                    && !LivingWater.inVanillaZone(level, pos)
                    && LivingWater.SETTINGS.on(lava ? "lavaRealistic" : "waterRealistic")) {
                ci.cancel();
            }
        }
    }
}
