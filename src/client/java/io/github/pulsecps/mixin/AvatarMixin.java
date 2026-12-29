package io.github.pulsecps.mixin;

import io.github.pulsecps.PulseClient;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class AvatarMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void pulsecps$decorate(Avatar entity, AvatarRenderState state, float delta, CallbackInfo ci) {
        if (state.nameTag != null && entity instanceof Player player) {
            state.nameTag = PulseClient.decorate(player.getUUID(), state.nameTag);
        }
    }
}
