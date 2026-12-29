package io.github.pulsecps;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Standalone CPS edition. Only the meter, input, relay and CPS replay tracks are shared. */
public final class PulseClient implements ClientModInitializer {
    private static final String ID="notpulselite";
    private static final int MINT=0x5fe2bc;
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("notpulse-lite.json");
    private static final Gson JSON=new Gson();
    private static final ClickMeter clicks=new ClickMeter();
    static final Relay relay=new Relay();
    private static LocalPlayer current;
    private static final class Preferences {
        boolean shareCps;
        boolean showOthers=true;
    }
    private static Preferences settings=new Preferences();
    private KeyMapping toggle,sharing;
    private boolean toggleHeld,offline;

    @Override public void onInitializeClient(){
        try{
            if(Files.isRegularFile(FILE)){
                var saved=JSON.fromJson(Files.readString(FILE),Preferences.class);
                if(saved!=null)settings=saved;
            }
        }catch(IOException | com.google.gson.JsonParseException e){
            LoggerFactory.getLogger(ID).warn("Cannot read Lite settings",e);
        }
        var category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID,"main"));
        toggle=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pulsecps.toggle",
                InputConstants.Type.KEYBOARD,InputConstants.KEY_K,category));
        sharing=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pulsecps.sharing",
                InputConstants.Type.KEYBOARD,InputConstants.KEY_END,category));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(ID,"meter"),(g,delta)->draw(g));
    }

    private static boolean persist(){
        try{
            Files.createDirectories(FILE.getParent());
            Path tmp=FILE.resolveSibling("notpulse-lite.json.tmp");
            Files.writeString(tmp,JSON.toJson(settings));
            Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);
            return true;
        }catch(IOException e){
            LoggerFactory.getLogger(ID).warn("Cannot save Lite settings",e);
            return false;
        }
    }

    private static void draw(GuiGraphicsExtractor g){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null || mc.gui.hud.isHidden() || mc.gui.screen()!=null || mc.gui.overlay()!=null)return;
        var reading=ReplayBridge.active()?ReplayBridge.read(null,false):clicks.read(System.nanoTime(),0);
        if(reading==null)return;
        var label=Component.literal(Integer.toString(reading.cps())).withColor(MINT)
                .append(Component.literal(" CPS").withColor(0xf5f8fc));
        if(reading.regular())label.append(Component.literal(" !").withStyle(ChatFormatting.GOLD));
        int right=16+mc.font.width(label);
        g.fill(5,5,right,21,0xc411161d);
        g.fill(5,5,7,21,0xff000000|MINT);
        g.text(mc.font,label,11,9,0xffffffff,false);
    }

    private void tick(Minecraft mc){
        boolean replay=ReplayBridge.active();
        ReplayBridge.tick(mc);
        if(current!=mc.player || replay!=ReplayBridge.active()){
            current=mc.player;
            clicks.clear();
            relay.stop();
            offline=false;
        }
        boolean pressed=toggle.consumeClick() && !toggleHeld;
        while(toggle.consumeClick()){}
        toggleHeld=toggle.isDown();
        if(current==null || mc.level==null || ReplayBridge.active())return;
        if(pressed && mc.gui.screen()==null && mc.gui.overlay()==null){
            settings.showOthers=!settings.showOthers;
            if(!persist())current.sendSystemMessage(Component.translatable("pulse.error.save"));
            current.sendOverlayMessage(Component.translatable(settings.showOthers?"pulse.othersOn":"pulse.othersOff"));
        }

        boolean networkGame=mc.hasSingleplayerServer()
                ? mc.getSingleplayerServer()!=null && mc.getSingleplayerServer().getPlayerCount()>1
                : mc.isMultiplayerServer();
        if(sharing.consumeClick() && mc.gui.screen()==null && mc.gui.overlay()==null){
            while(sharing.consumeClick()){}
            confirmMultiplayer(mc);
        }
        if(!networkGame || !settings.shareCps){
            if(relay.state()!=Relay.State.IDLE)relay.stop();
            offline=false;
        }else{
            long now=System.nanoTime();
            relay.tick(now,current.getUUID(),clicks.read(now,0),0,clicks.evidence());
            if(!offline && relay.state()==Relay.State.ERROR){
                offline=true;
                current.sendOverlayMessage(Component.translatable("pulse.offline"));
            }else if(offline && relay.state()==Relay.State.ONLINE){
                offline=false;
                current.sendOverlayMessage(Component.translatable("pulse.connected"));
            }
        }
        ReplayBridge.sampleRM();
    }

    private static void confirmMultiplayer(Minecraft mc){
        var connection=mc.getConnection();
        mc.gui.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(accepted->{
            if(connection==null || mc.getConnection()!=connection)return;
            settings.shareCps=accepted;
            if(!accepted)relay.stop();
            if(!persist() && mc.player!=null)mc.player.sendSystemMessage(Component.translatable("pulse.error.save"));
            mc.gui.setScreen(null);
        },Component.translatable("pulse.online.title"),Component.translatable("pulse.online.detail"),
                Component.translatable("pulse.online.accept"),Component.translatable("pulse.online.leave")));
    }

    private static long inputTime;
    public static void inputEvent(long timestamp, Runnable task) {
        long previous = inputTime;
        inputTime = timestamp;
        try { task.run(); } finally { inputTime = previous; }
    }

    static long eventTime(){return inputTime;}
    public static void button(boolean pressed) {
        if(ReplayBridge.active())return;
        long now = System.nanoTime();
        long event = inputTime == 0 ? now : inputTime;
        if (pressed) clicks.press(now, event, inputTime != 0);
        else clicks.release(event, inputTime != 0);
    }

    static void sample(CpsTrack track,int time){
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || !mc.isSameThread())return;
        var frame=new java.util.HashMap<UUID,ClickMeter.Reading>();
        UUID self=mc.player.getUUID();
        for(var player:mc.level.players()){
            Relay.Peer peer=relay.get(player.getUUID());
            if(peer!=null)frame.put(player.getUUID(),new ClickMeter.Reading(peer.cps(),0,peer.regular()));
        }
        frame.put(self,clicks.read(System.nanoTime(),0));
        track.frame(time,self,frame);
    }

    public static Component decorate(UUID uuid, Component name) {
        Relay.Peer peer;
        if(ReplayBridge.active()){
            var saved=ReplayBridge.read(uuid,true);
            if(saved==null)return name;
            peer=new Relay.Peer(saved.cps(),saved.regular());
        } else {
            if(current==null || current.getUUID().equals(uuid))return name;
            peer=relay.display(uuid,true);
        }
        if(peer==null)return name;
        // Hide only the number. Preserve warnings, the recording owner's label.
        if(!settings.showOthers && !(ReplayBridge.active() && ReplayBridge.owner(uuid))){
            return peer.regular()?Component.empty().append(Component.literal("[!] ").withStyle(ChatFormatting.GOLD)).append(name):name;
        }
        var badge = Component.empty().append(Component.literal("[" + peer.cps() + " CPS")
                .withColor(MINT));
        if (peer.regular()) badge.append(Component.literal(" !").withStyle(ChatFormatting.GOLD));
        return badge.append(Component.literal("] ").withColor(MINT)).append(name);
    }
}
