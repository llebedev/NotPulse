package io.github.pulsecps.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.pulsecps.Support;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Decorate the final displayed line, after vanilla signature, privacy and filtering checks. */
@Mixin(ChatListener.class)
abstract class SupportChatMixin {
    @ModifyArg(method="showMessageToPlayer",index=0,at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/components/ChatComponent;addPlayerMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V"))
    private Component notpulse$club(Component message,@Local(argsOnly=true) PlayerChatMessage source) {
        return Support.chat(source.sender(),message);
    }
}
