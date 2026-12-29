package io.github.pulsecps.mixin;

import io.github.pulsecps.TeamMedia;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.network.chat.FontDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Font.class)
abstract class TeamFontMixin {
    @Inject(method="getGlyphSource",at=@At("RETURN"),cancellable=true)
    private void notpulse$team(FontDescription font,CallbackInfoReturnable<GlyphSource> cir){
        if(TeamMedia.matches(font))cir.setReturnValue(TeamMedia.wrap(cir.getReturnValue()));
    }
}
