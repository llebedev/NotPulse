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
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

public final class PulseClient implements ClientModInitializer {
    static final String ID = "pulsecps";
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pulsecps.json");
    private static final ClickMeter clicks = new ClickMeter();
    private static final EffectClock clock = new EffectClock();
    static final Relay relay = new Relay();
    static Settings settings = new Settings();
    static ClickMeter.Reading stats = ClickMeter.Reading.ZERO;
    static EffectClock.Reading effect = EffectClock.Reading.EMPTY;
    private static LocalPlayer current;
    static KeyMapping toggle, configure, toggleBoats;
    private int stockTicks, stock;
    private boolean toggleHeld;

    @Override public void onInitializeClient() {
        try { settings = Settings.load(FILE); }
        catch (IOException e) { LoggerFactory.getLogger(ID).warn("Failed to read NotPulse settings", e); }
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        Phl.install(category);
        PulseAlerts.install();
        toggle = bind(category, "toggle", InputConstants.KEY_K);
        toggleBoats = bind(category, "boats", InputConstants.KEY_J);
        configure = bind(category, "settings", InputConstants.KEY_END);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(ID, "meter"), (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && !mc.gui.hud.isHidden()
                    && mc.gui.screen() == null && mc.gui.overlay() == null) {
                // The first frame after a press can precede the next 20 Hz simulation tick.
                var reading=ReplayBridge.active()?ReplayBridge.read(null,false):clicks.read(System.nanoTime(),settings.peak);
                if(reading!=null)PulseHud.draw(g,settings,reading,effect);
                PuckCamera.drawCue(g,mc);
                Phl.draw(g,mc);
                GoalReplay.draw(g,mc,-1);
                PulseAlerts.draw(g,mc,false);
            }
        });
    }

    static KeyMapping bind(KeyMapping.Category category, String key, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pulsecps." + key,
                InputConstants.Type.KEYBOARD, code, category));
    }

    private static boolean persist(Settings draft) {
        try { draft.save(FILE); }
        catch (IOException e) {
            LoggerFactory.getLogger(ID).error("Could not save NotPulse settings", e);
            return false;
        }
        return true;
    }

    static boolean changeDisplay(java.util.function.Consumer<Settings> update){
        Settings next=settings.copy();
        update.accept(next);
        if(!persist(next))return false;
        settings=next;
        return true;
    }

    static boolean apply(Settings draft) {
        if(!persist(draft))return false;
        Widgets.refresh();
        settings = draft;
        if(!draft.shareCps)relay.stop();
        return true;
    }

    private boolean checkedKeys;
    private void tick(Minecraft mc) {
        if(!checkedKeys){
            checkedKeys=true;
            if(!settings.leagueKeys){
                // Old profiles keep H and O in options.txt even when defaults change.
                // Leave deliberate rebindings and unbound keys untouched.
                boolean changed=false;
                if(Phl.open.matches(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_H))){
                    Phl.open.setKey(Phl.open.getDefaultKey());changed=true;
                }
                if(configure.matches(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_O))){
                    configure.setKey(configure.getDefaultKey());changed=true;
                }
                if(changed){KeyMapping.resetMapping();mc.options.save();}
                changeDisplay(v->v.leagueKeys=true);
            }
        }
        boolean wasReplay=ReplayBridge.active();
        ReplayBridge.tick(mc);
        Phl.tick(mc);
        RinkIce.tick(mc);
        if (mc.player != current || wasReplay!=ReplayBridge.active()) {
            current = mc.player;
            clicks.clear();
            relay.stop();
            stats = ClickMeter.Reading.ZERO;
            effect = clock.update(0, 20, 0);
            stock = stockTicks = 0;
        }
        boolean togglePressed=toggle.consumeClick() && !toggleHeld;
        while(toggle.consumeClick()){} // discard OS key repeats
        toggleHeld=toggle.isDown();
        if (current == null || mc.level == null) {Widgets.disconnect();return;}
        if(togglePressed && mc.gui.screen()==null && mc.gui.overlay()==null){
            if(!changeDisplay(s->s.showOthers=!s.showOthers))current.sendSystemMessage(Component.translatable("pulse.error.save"));
            else current.sendOverlayMessage(Component.translatable(settings.showOthers?"pulse.othersOn":"pulse.othersOff"));
        }
        while (toggleBoats.consumeClick()) {
            if(mc.gui.screen()!=null || mc.gui.overlay()!=null)continue;
            Settings changed=settings.copy();
            changed.boatOutline=!changed.boatOutline;
            if(!persist(changed)){
                current.sendSystemMessage(Component.translatable("pulse.error.save"));
                continue;
            }
            settings=changed;
            current.sendOverlayMessage(Component.translatable(changed.boatOutline?"pulse.boatOn":"pulse.boatOff"));
        }
        while (configure.consumeClick()) {
            if (mc.gui.screen() == null) mc.gui.setScreen(new PulseScreen(null));
        }

        long now = System.nanoTime();
        boolean wasFlagged=stats.regular();
        stats = ReplayBridge.active()?ClickMeter.Reading.ZERO:clicks.read(now, settings.peak);
        if(stats.regular() && !wasFlagged) {
            var details=clicks.evidence();
            String reason=details==null?"clock":details.rule();
            var message=Component.literal("NotPulse  "+settings.marker+"  ").withStyle(ChatFormatting.GOLD)
                    .append(Component.translatable("pulse.reason."+reason).withStyle(ChatFormatting.WHITE));
            current.sendSystemMessage(message);
            if(details!=null)LoggerFactory.getLogger(ID).info("Local rhythm alert {}",details);
        }
        if (settings.stock && stockTicks-- <= 0) {
            stock = countPotions(current);
            stockTicks = 4;
        }
        var weak = settings.weakness ? current.getEffect(MobEffects.WEAKNESS) : null;
        int duration = weak == null ? 0 : weak.isInfiniteDuration() ? -1 : weak.getDuration();
        effect = clock.update(duration, mc.level.tickRateManager().tickrate(), settings.stock ? stock : 0);
        boolean networkGame = mc.hasSingleplayerServer()
                ? mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getPlayerCount() > 1
                : mc.isMultiplayerServer();
        boolean online=networkGame && !ReplayBridge.active();
        if (online && settings.shareCps) {
            relay.tick(now, current.getUUID(), stats, settings.peak, clicks.evidence());
        } else if (relay.state() != Relay.State.IDLE) relay.stop();
        ReplayBridge.sampleRM();
        Widgets.tick(mc,settings,stats.cps(),now);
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

    static int countPotions(LocalPlayer player) {
        int count = bottles(player.getOffhandItem());
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) count += bottles(stack);
        return count;
    }

    private static int bottles(ItemStack stack) {
        if (stack.isEmpty() || !(stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION)
                || stack.is(Items.LINGERING_POTION))) return 0;
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents != null) {
            for (var effect : contents.getAllEffects()) {
                if (effect.getEffect().equals(MobEffects.WEAKNESS)) return stack.getCount();
            }
        }
        return 0;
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
        frame.put(self,clicks.read(System.nanoTime(),settings.peak));
        track.frame(time,self,frame);
    }

    public static Component decorate(UUID uuid, Component name) {
        name=Phl.decorate(uuid,name);
        Relay.Peer peer;
        if(ReplayBridge.active()){
            var saved=ReplayBridge.read(uuid,settings.motion);
            if(saved==null)return name;
            peer=new Relay.Peer(saved.cps(),saved.regular());
        } else {
            if(current==null || current.getUUID().equals(uuid))return name;
            peer=relay.display(uuid,settings.motion);
        }
        if(peer==null)return name;
        // Hide only the number. Preserve warnings, team badges and the recording owner's label.
        if(!settings.showOthers && !(ReplayBridge.active() && ReplayBridge.owner(uuid))){
            return peer.regular()?Component.empty().append(Component.literal("["+settings.marker+"] ").withStyle(ChatFormatting.GOLD)).append(name):name;
        }
        var badge = Component.empty().append(Component.literal("[" + peer.cps() + " CPS")
                .withColor(PulseCanvas.readable(settings.accentArgb()) & 0xffffff));
        if (peer.regular()) badge.append(Component.literal(" "+settings.marker).withStyle(ChatFormatting.GOLD));
        return badge.append(Component.literal("] ").withColor(PulseCanvas.readable(settings.accentArgb()) & 0xffffff)).append(name);
    }
}
