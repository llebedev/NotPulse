package io.github.pulsecps.mixin;

import io.github.pulsecps.PuckCamera;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class RinkHudMixin {
    @Inject(method="extractCrosshair",at=@At("HEAD"),cancellable=true)
    private void phl$cleanShot(CallbackInfo ci){if(PuckCamera.filming())ci.cancel();}
}
