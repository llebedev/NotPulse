package io.github.pulsecps;

import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Avoid resolving optional targets when starting Minecraft without replay mods. */
public final class ReplayMixins implements IMixinConfigPlugin {
    @Override public boolean shouldApplyMixin(String target,String mixin){
        if(target.startsWith("com.moulberry.flashback."))return FabricLoader.getInstance().isModLoaded("flashback");
        if(target.startsWith("com.replaymod."))return FabricLoader.getInstance().isModLoaded("replaymod");
        return true;
    }
    @Override public void onLoad(String name){}
    @Override public String getRefMapperConfig(){return null;}
    @Override public void acceptTargets(Set<String> own,Set<String> other){}
    @Override public List<String> getMixins(){return null;}
    @Override public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
    @Override public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){}
}
