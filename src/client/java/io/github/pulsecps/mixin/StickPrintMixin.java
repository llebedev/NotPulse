package io.github.pulsecps.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.pulsecps.StickPrint;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackRenderState.LayerRenderState.class)
abstract class StickPrintMixin implements StickPrint {
    @Unique private Object phl$style;

    @Unique private boolean phl$pack;
    @Override public void phl$mark(Object style,boolean pack){phl$pack=pack;phl$style=style;}
    @Inject(method="clear",at=@At("HEAD"))
    private void phl$reset(CallbackInfo ci){phl$mark(null,false);}

    @Inject(method="submit",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void phl$print(PoseStack pose,SubmitNodeCollector nodes,int light,int overlay,int outline,CallbackInfo ci){
        if(phl$style!=null)StickPrint.print(pose,nodes,light,phl$style,phl$pack);
    }
}
