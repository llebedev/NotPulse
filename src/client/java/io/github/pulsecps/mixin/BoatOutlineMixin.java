package io.github.pulsecps.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.pulsecps.BoatOutline;
import io.github.pulsecps.PuckRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractBoatRenderer.class)
abstract class BoatOutlineMixin extends EntityRenderer<AbstractBoat,BoatRenderState> {
    protected BoatOutlineMixin(EntityRendererProvider.Context context){super(context);}

    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;Lnet/minecraft/client/renderer/entity/state/BoatRenderState;F)V",at=@At("TAIL"))
    private void notpulse$sample(AbstractBoat boat,BoatRenderState state,float partial,CallbackInfo ci){
        PuckRenderer.extract(boat,state,partial);
    }
    // At HEAD the pose is translated to the interpolated entity origin. The
    // yaw, rocking and water offset of the model do not rotate the AABB.
    @Inject(method="submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",at=@At("HEAD"),cancellable=true)
    private void notpulse$outline(BoatRenderState state, PoseStack pose, SubmitNodeCollector nodes,
                                  CameraRenderState camera, CallbackInfo ci) {
        BoatOutline.submit(state,pose,nodes);
        if(PuckRenderer.submit(state,pose,nodes)){
            // Preserve vanilla labels and leashes, omit only the hull and water mask.
            super.submit(state,pose,nodes,camera);
            ci.cancel();
        }
    }
}
