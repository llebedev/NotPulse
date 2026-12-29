package io.github.pulsecps.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.SDLEventHandler;
import io.github.pulsecps.PulseClient;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDL_Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Copy the SDL event time before Minecraft queues the callback and SDL reuses its buffer. */
@Mixin(SDLEventHandler.class)
abstract class SdlTimeMixin {
    @WrapOperation(method="handleMouseButtonEvent", at=@At(value="INVOKE",
            target="Lnet/minecraft/client/Minecraft;execute(Ljava/lang/Runnable;)V"))
    private void pulsecps$withTime(Minecraft client,Runnable task,Operation<Void> original,SDL_Event event) {
        long timestamp=event.button().timestamp();
        original.call(client,(Runnable)()->PulseClient.inputEvent(timestamp,task));
    }
}
