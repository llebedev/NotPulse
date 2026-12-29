package io.github.pulsecps.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.pulsecps.StickGear;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
abstract class StickModelMixin {
    // Change only the model lookup. The server's stack, components and attack attributes stay intact.
    @ModifyArg(method="appendItemLayers",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/renderer/item/ItemModelResolver;getItemModel(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/item/ItemModel;"),index=0)
    private Identifier phl$model(Identifier original,@Local(argsOnly=true) ItemStack stack,
            @Local(argsOnly=true) ItemDisplayContext context,@Local(argsOnly=true) ItemOwner owner){
        return StickGear.model(original,stack,context,owner);
    }

    @Inject(method="appendItemLayers",at=@At("RETURN"))
    private void phl$glint(ItemStackRenderState state,ItemStack stack,ItemDisplayContext context,Level level,
                             ItemOwner owner,int seed,CallbackInfo ci){
        StickGear.finish(state,stack,context,owner);
    }
}
