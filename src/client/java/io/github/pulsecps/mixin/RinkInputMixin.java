package io.github.pulsecps.mixin;

import io.github.pulsecps.PuckCamera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class RinkInputMixin {
    @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    private void phl$watch(CallbackInfoReturnable<Boolean> cir){
        if(PuckCamera.active())cir.setReturnValue(false);
    }
    @Inject(method={"startUseItem","pickBlockOrEntity"},at=@At("HEAD"),cancellable=true)
    private void phl$passive(CallbackInfo ci){if(PuckCamera.active())ci.cancel();}
    @Inject(method="continueAttack",at=@At("HEAD"),cancellable=true)
    private void phl$noMining(boolean down,CallbackInfo ci){if(down && PuckCamera.active())ci.cancel();}
}
