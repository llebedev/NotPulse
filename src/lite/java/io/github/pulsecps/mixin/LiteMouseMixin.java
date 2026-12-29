package io.github.pulsecps.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.pulsecps.PulseClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class LiteMouseMixin {
    @Inject(method = "onButton(JLnet/minecraft/client/input/MouseButtonInfo;I)V", at = @At("HEAD"))
    private void pulsecps$observe(long window, MouseButtonInfo input, int action, CallbackInfo ci) {
        if ((action != InputConstants.PRESS && action != InputConstants.RELEASE) || input.button() != InputConstants.MOUSE_BUTTON_LEFT) return;
        Minecraft mc = Minecraft.getInstance();
        if ((window == 0 || window == mc.getWindow().handle()) && mc.isWindowActive()
                && mc.player != null && mc.level != null && mc.gui.screen() == null
                && mc.gui.overlay() == null && mc.mouseHandler.isMouseGrabbed() && !mc.isPaused()) {
            PulseClient.button(action == InputConstants.PRESS);
        }
    }
}
