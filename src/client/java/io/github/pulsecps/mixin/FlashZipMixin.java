package io.github.pulsecps.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.pulsecps.ReplayBridge;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.nio.file.Path;
import java.util.zip.ZipOutputStream;

@Pseudo
@Mixin(targets="com.moulberry.flashback.record.ReplayExporter",remap=false)
abstract class FlashZipMixin {
    @Inject(method="export",at=@At(value="INVOKE",target="Ljava/util/zip/ZipOutputStream;closeEntry()V",
            ordinal=0,shift=At.Shift.AFTER),require=0)
    private static void notpulse$save(Path source,Path dest,String name,CallbackInfo ci,@Local ZipOutputStream zip){
        ReplayBridge.packFlash(source,zip);
    }
}
