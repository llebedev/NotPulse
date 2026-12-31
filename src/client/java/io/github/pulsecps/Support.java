package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.UUID;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class Support {
    static final FontDescription.Resource FONT=new FontDescription.Resource(Identifier.fromNamespaceAndPath("pulsecps","support"));
    static final int[] COLORS={0xff42e4bb,0xffff657b,0xff68bbff,0xffffbb4a,0xffc799ff,0xffb6eb4c,0xffff8550,0xff74e4ff};
    static KeyMapping spray,cheer;
    private static double lastCheer;
    static int slot(int club){return club==TeamMedia.DEMO?50:Math.floorMod(club-1,64);}
    static int tint(int club){int n=slot(club);return COLORS[(n%8+n/8)%8];}
    static void install(KeyMapping.Category category){
        spray=PulseClient.bind(category,"spray",InputConstants.KEY_R);
        cheer=PulseClient.bind(category,"cheer",InputConstants.KEY_Y);
        RinkSprays.install();
        RinkIce.install();
    }
    static void reset(){lastCheer=0;RinkSprays.clear();}
    static String tag(String name){
        if(name==null || name.isBlank())return "PHL";
        String[] parts=name.strip().toUpperCase(Locale.ROOT).split("[ _-]+");
        if(parts.length<1)return "PHL";
        if(parts.length==1)return parts[0].substring(0,Math.min(3,parts[0].length()));
        var out=new StringBuilder();
        for(String p:parts)if(!p.isEmpty() && out.length()<3)out.append(p.charAt(0));
        return out.toString();
    }
    static Component badge(int club,String name){
        var sign=Component.literal(Character.toString(TeamMedia.character(club)))
                .withStyle(s->s.withFont(FONT).withColor(0xffffff));
        return Component.empty().append(sign).append(Component.literal(" "+tag(name)+" ").withColor(tint(club)&0xffffff))
                .withStyle(s->s.withHoverEvent(new HoverEvent.ShowText(Component.literal((LeagueText.english()?"Supporting • ":"Поддержка • ")+name))));
    }
    public static Component chat(UUID sender,Component line){
        if(!Phl.live() || ReplayBridge.active())return line;
        var p=Phl.badges.get(sender);
        return p==null || p.fan()<=0?line:Component.empty().append(badge(p.fan(),p.fanName())).append(line);
    }
    static boolean present(Minecraft mc,String by){
        if(mc.player==null || mc.getConnection()==null)return false;
        if(mc.player.getGameProfile().name().equalsIgnoreCase(by))return true;
        var info=mc.getConnection().getPlayerInfo(by);
        return info!=null && !mc.isBlocked(info.getProfile().id());
    }
    static void cue(int id){cue(id,TeamMedia.choice(id,false));}
    static void cue(int id,String slot){
        if(!TeamMedia.sound(id,slot))Phl.sound("fan"+slot(id)%8,Phl.prefs.voiceVolume*.006f);
    }
    static void received(State state,boolean inGame){
        var sound=state.cheer();
        if(sound==null || sound.at()<=lastCheer)return;
        lastCheer=sound.at();
        Minecraft mc=Minecraft.getInstance();
        if(!inGame || !Phl.prefs.fanSounds || !present(mc,sound.by()))return;
        if(mc.player.chatAbilities().canReceivePlayerMessages())
            mc.player.sendSystemMessage(Component.empty().append(badge(sound.club(),sound.team()))
                .append(Component.literal(sound.by()+"  ").withColor(0xbcc7d5))
                .append(Component.literal((LeagueText.english()?"Go, ":"Вперёд, ")+sound.team()+"!").withColor(tint(sound.club())&0xffffff)));
        cue(sound.club(),sound.slot()==null?"cue1":sound.slot());
    }
    static void keys(Minecraft mc,boolean inGame){
        while(spray.consumeClick())if(inGame && mc.gui.screen()==null)act(mc,true);
        while(cheer.consumeClick())if(inGame && mc.gui.screen()==null)act(mc,false);
    }
    private static void hint(Minecraft mc,String text){mc.player.sendOverlayMessage(Component.literal(text));}
    private static void act(Minecraft mc,boolean paint){
        if(!Phl.live() || Phl.self()==null || Phl.self().fan()==0){
            hint(mc,"Нужен набор   •   "+Phl.label(Phl.open)+" → Команды → Поддержка");return;
        }
        if(Phl.busy()){hint(mc,"Дождитесь ответа лиги");return;}
        var m=Phl.match();
        int club=Phl.self().fan();
        boolean trial=club==TeamMedia.DEMO && (!m.active() || m.rink()==null);
        if(!trial && !m.active()){hint(mc,"Сначала дождитесь анонса матча");return;}
        if(!paint){
            if(!Phl.prefs.fanSounds){hint(mc,"Включите сигналы команд в разделе «Команды»");return;}
            if(trial){
                cue(club);
                mc.player.sendSystemMessage(Component.empty().append(badge(club,"Полярис"))
                        .append("Вперёд, Полярис!  •  Только вы"));
            }else Phl.command("cheer",TeamMedia.choice(club,false));
            return;
        }
        if(!Phl.prefs.graffiti){hint(mc,"Включите граффити в разделе «Команды»");return;}
        if(trial){
            if(mc.hitResult instanceof BlockHitResult hit && hit.getType()==HitResult.Type.BLOCK
                    && hit.getDirection()==Direction.UP && mc.player.getEyePosition().distanceToSqr(hit.getLocation())<=36){
                RinkSprays.local(hit.getBlockPos(),mc.level.dimension().identifier().toString());
                hint(mc,"Полярис  •  Проба на 12 с, видна только вам");
            }else hint(mc,"Наведитесь сверху на пол или лёд");
            return;
        }
        Rink r=m.rink();
        if(r==null){hint(mc,"Судья ещё не отметил поле");return;}
        if(!mc.level.dimension().identifier().toString().equals(r.dim()) ||
                !(mc.hitResult instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK ||
                hit.getDirection()!=Direction.UP || hit.getBlockPos().getY()!=r.y()-1 ||
                mc.player.getEyePosition().distanceToSqr(hit.getLocation())>36){
            hint(mc,"Наведитесь на лёд у длинного борта");return;
        }
        var pos=hit.getBlockPos();
        int dx=Math.abs(pos.getX()-r.x()),dz=Math.abs(pos.getZ()-r.z());
        boolean z=r.axis().equals("Z");
        int length=z?dz:dx,side=z?dx:dz;
        if(length>24 || side<9 || side>13){hint(mc,"Выберите одну из пяти полос у длинного борта");return;}
        Phl.command("spray",pos.getX()+"|"+pos.getZ()+"|"+TeamMedia.choice(club,true));
    }
}
