package io.github.pulseobserver.mixin;
import io.github.pulseobserver.AttackWindow;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class AttackMixin {
    @Shadow public ServerPlayer player;
    // This accessor runs only after vanilla switches to the game thread
    // and excludes spectators and clients that have not finished loading.
    @Inject(method="handleAttack",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/game/ServerboundAttackPacket;entityId()I",ordinal=0))
    private void pulseobserver$packet(ServerboundAttackPacket packet,CallbackInfo ci){
        AttackWindow.packet(player,packet.entityId());
    }
}
