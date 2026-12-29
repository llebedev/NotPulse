package io.github.pulsecps.mixin;

import io.github.pulsecps.GoalReplay;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GoalReplayMixin {
    @Inject(method="renderLevel",at=@At("RETURN"))
    private void phl$instant(CallbackInfo ci){GoalReplay.capture(((GameRenderer)(Object)this).mainRenderTarget());}
}