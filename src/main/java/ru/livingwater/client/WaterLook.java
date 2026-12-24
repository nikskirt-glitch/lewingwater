package ru.livingwater.client;

import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;

/** Цвет воды: выбранный оттенок плюс потемнение на глубине. */
public class WaterLook extends SimpleFluidRenderHandler {
    private static final int[] TINTS = {0x3F76E4, 0x3FD9D0, 0x1D4ED8, 0x5C6B3C};

    public WaterLook() {
        super(ResourceLocation.withDefaultNamespace("block/water_still"),
                ResourceLocation.withDefaultNamespace("block/water_flow"),
                ResourceLocation.withDefaultNamespace("block/water_overlay"));
    }

    @Override
    public int getFluidColor(BlockAndTintGetter view, BlockPos pos, FluidState state) {
        int choice = LivingWaterClient.LOOK.get("waterColor");
        if (view == null || pos == null) return TINTS[choice];
        int color = choice == 0 ? BiomeColors.getAverageWaterColor(view, pos) : TINTS[choice];
        if (!LivingWaterClient.LOOK.on("depthShade")) return color;
        int depth = 0;
        BlockPos.MutableBlockPos below = pos.mutable();
        while (depth < 8) {
            below.move(0, -1, 0);
            if (!view.getFluidState(below).is(FluidTags.WATER)) break;
            depth++;
        }
        float k = 1.0f - depth * 0.055f;
        int r = (int) (((color >> 16) & 255) * k * k);
        int g = (int) (((color >> 8) & 255) * k);
        int b = (int) ((color & 255) * (0.35f + 0.65f * k));
        return r << 16 | g << 8 | b;
    }
}
