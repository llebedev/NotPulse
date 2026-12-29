package io.github.pulsecps.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.pulsecps.Phl;
import io.github.pulsecps.StickGear;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class StickMixin {
    @WrapWithCondition(method="submitArmWithItem",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;swingArm(FLcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/entity/HumanoidArm;)V"))
    private boolean phl$vanillaSwing(FirstPersonHandsAndItemsRenderer renderer,float swing,PoseStack pose,
                                     int sign,HumanoidArm arm,@Local(argsOnly=true) InteractionHand hand,
                                     @Local(argsOnly=true) ItemStack item,
                                     @Local(argsOnly=true) FirstPersonHandsAndItemsRenderState state){
        return state.useItemRemainingTicks!=0 || !Phl.customSwing(item,hand);
    }

    @Inject(method="submitArmWithItem",at=@At(value="INVOKE",ordinal=1,
            target="Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void phl$animate(PlayerRenderState player,FirstPersonHandsAndItemsRenderState state,
                              float delta,float pitch,InteractionHand hand,float swing,ItemStack item,float equip,
                              PoseStack pose,SubmitNodeCollector nodes,int light,CallbackInfo ci){
        if(state.useItemRemainingTicks==0){
            Phl.pose(pose,item,hand,swing,equip,player,nodes,light);
            if(hand==InteractionHand.MAIN_HAND)StickGear.animate(state,pose);
        }
    }
}
