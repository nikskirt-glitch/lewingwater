package ru.livingwater.mixin;

import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.LavaFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.livingwater.LivingWater;

@Mixin(LavaFluid.class)
public abstract class LavaFluidMixin {
    @Inject(method = "getTickDelay", at = @At("HEAD"), cancellable = true)
    private void livingwater$delay(LevelReader level, CallbackInfoReturnable<Integer> cir) {
        if (LivingWater.SETTINGS.on("lavaRealistic")) {
            int delay = LivingWater.SETTINGS.get("lavaDelay");
            if (level.dimensionType().ultraWarm()) delay = Math.max(1, delay / 3);
            cir.setReturnValue(delay);
        }
    }
}
