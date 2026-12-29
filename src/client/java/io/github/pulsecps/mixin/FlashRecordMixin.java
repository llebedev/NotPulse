package io.github.pulsecps.mixin;

import io.github.pulsecps.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.nio.file.Path;

@Pseudo
@Mixin(targets="com.moulberry.flashback.record.Recorder",remap=false)
abstract class FlashRecordMixin {
    @Shadow private int writtenTicks;
    @Shadow private volatile boolean isPaused;
    @Unique private final CpsTrack notpulse$timeline=new CpsTrack();
    @Inject(method="endTick",at=@At("TAIL"),require=0)
    private void notpulse$sample(boolean end,CallbackInfo ci){
        if(!isPaused)ReplayBridge.record(notpulse$timeline,writtenTicks*50L);
    }
    @Inject(method="finish",at=@At("RETURN"),require=0)
    private void notpulse$finish(CallbackInfoReturnable<Path> ci){
        ReplayBridge.finishFlash(notpulse$timeline,ci.getReturnValue());
    }
}
