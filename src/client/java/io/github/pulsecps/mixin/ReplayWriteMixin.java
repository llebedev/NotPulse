package io.github.pulsecps.mixin;

import io.github.pulsecps.ReplayBridge;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.replaymod.recording.packet.PacketListener",remap=false)
abstract class ReplayWriteMixin {
    @Inject(method="<init>",at=@At("RETURN"),require=0)
    private void notpulse$start(CallbackInfo ci){ReplayBridge.beginRM(this);}
    @Inject(method="channelInactive",at=@At("HEAD"),require=0)
    private void notpulse$save(CallbackInfo ci){ReplayBridge.finishRM(this);}
}
