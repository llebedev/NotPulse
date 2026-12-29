package io.github.pulsecps.mixin;

import io.github.pulsecps.PuckDynamics;
import io.github.pulsecps.PuckRenderer;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractBoat.class)
abstract class PuckTickMixin implements PuckRenderer.Carrier {
    @Shadow private AbstractBoat.Status status;
    @Unique private PuckDynamics notpulse$body;

    @Override public PuckDynamics notpulse$motion(){return notpulse$body;}

    @Inject(method="tick",at=@At("TAIL"))
    private void notpulse$advance(CallbackInfo ci){
        var boat=(AbstractBoat)(Object)this;
        if(boat.level().isClientSide())
            notpulse$body=PuckRenderer.tick(boat,status,notpulse$body);
    }
}
