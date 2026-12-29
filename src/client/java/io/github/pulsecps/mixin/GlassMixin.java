package io.github.pulsecps.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import io.github.pulsecps.Glass;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.function.Supplier;

@Mixin(GuiRenderer.class)
abstract class GlassMixin {
    @Inject(method="executeDrawRange",at=@At("HEAD"))
    private void pulsecps$copy(Supplier<String> label,RenderTarget target,GpuBufferSlice transform,
                               int start,int end,CallbackInfo ci){Glass.capture(target);}
    @Inject(method="endFrame",at=@At("HEAD"))
    private void pulsecps$end(CallbackInfo ci){Glass.finish();}
    @Inject(method="close",at=@At("HEAD"))
    private void pulsecps$close(CallbackInfo ci){Glass.release();}
}
