package io.github.pulsecps.mixin;

import io.github.pulsecps.PuckCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class RinkCameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Shadow protected abstract void setPosition(Vec3 position);

    // Between vanilla entity alignment and frustum extraction, in the same frame.
    @Inject(method="alignWithEntity",at=@At("RETURN"))
    private void phl$dolly(float partial,CallbackInfo ci){
        if(PuckCamera.position((Camera)(Object)this,partial)){
            detached=true;
            setPosition(PuckCamera.eye());
            setRotation(PuckCamera.yaw(),PuckCamera.pitch());
        }
    }
    @Inject(method="calculateFov",at=@At("RETURN"),cancellable=true)
    private void phl$lens(float partial,CallbackInfoReturnable<Float> cir){
        if(PuckCamera.filming() && (Object)this==net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera())
            cir.setReturnValue(PuckCamera.fov());
    }
    @Inject(method="extractRenderState",at=@At("RETURN"))
    private void phl$detached(CameraRenderState state,DeltaTracker tracker,CallbackInfo ci){
        if(PuckCamera.filming() && (Object)this==net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera())
            state.isFirstPerson=false;
    }
}
