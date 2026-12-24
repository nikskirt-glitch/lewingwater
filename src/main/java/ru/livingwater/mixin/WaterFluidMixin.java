package ru.livingwater.mixin;

import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.WaterFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.livingwater.LivingWater;

@Mixin(WaterFluid.class)
public abstract class WaterFluidMixin {
    @Inject(method = "getTickDelay", at = @At("HEAD"), cancellable = true)
    private void livingwater$delay(LevelReader level, CallbackInfoReturnable<Integer> cir) {
        if (LivingWater.SETTINGS.on("waterRealistic")) {
            int delay = LivingWater.SETTINGS.get("waterDelay");
            cir.setReturnValue(delay);
        }
    }
}
