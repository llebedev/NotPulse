package io.github.pulsecps.mixin;

import io.github.pulsecps.PuckCamera;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class RinkViewMixin {
    @Inject(method="extractOptions",at=@At("TAIL"))
    private void phl$view(CallbackInfo ci){
        if(!PuckCamera.filming())return;
        var view=((GameRenderer)(Object)this).gameRenderState().optionsRenderState;
        view.cameraType=CameraType.THIRD_PERSON_BACK;
        view.bobView=false;
    }
}
