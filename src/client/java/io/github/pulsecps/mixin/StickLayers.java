package io.github.pulsecps.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemStackRenderState.class)
public interface StickLayers {
    @Accessor("activeLayerCount") int phl$count();
    @Accessor("layers") ItemStackRenderState.LayerRenderState[] phl$layers();
}
