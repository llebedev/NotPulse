package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/** Item names survive an anvil, containers, drops and transfers on a vanilla server.
 * A serial identifies a shared record, never a secret or proof of ownership. */
final class StickRegistry {
    private static final Pattern SERIAL=Pattern.compile("PHL-[A-Z2-9]{8}");
    private static final Map<String,Numbered> known=new LinkedHashMap<>(128,.75f,true);
    private static final Set<String> seen=new LinkedHashSet<>();
    static List<String> rack=List.of();
    private static String lastHeld="";
    static void handChanged(Minecraft mc){
        var hand=mc.player.getMainHandItem();
        var stick=get(hand);
        String now=(stick!=null?"+":"")+label(hand);
        if(!lastHeld.equals(now)){
            lastHeld=now;
            if(Phl.live())Phl.refreshClubs();
        }
    }
    static void reset(){lastHeld="";known.clear();seen.clear();rack=List.of();}
    static String label(ItemStack stack){
        if(stack==null || stack.isEmpty())return "";
        var text=stack.get(DataComponents.CUSTOM_NAME);
        if(text==null)return "";
        String name=text.getString().strip().toUpperCase(Locale.ROOT);
        return SERIAL.matcher(name).matches()?name:"";
    }
    static Numbered get(ItemStack stack){
        String code=label(stack);
        if(code.isEmpty())return null;
        if(seen.size()<96)seen.add(code);
        var stick=known.get(code);
        return stick!=null && stick.item().equals(Phl.item(stack))?stick:null;
    }
    static Inventory scan(Minecraft mc,boolean lobby){
        var stick=lobby || mc.player==null?null:get(mc.player.getMainHandItem());
        var ids=new ArrayList<String>(12);
        var it=seen.iterator();
        while(it.hasNext() && ids.size()<12){ids.add(it.next());it.remove();}
        return new Inventory(stick==null?"":stick.serial(),ids,mc.gui.screen() instanceof PhlScreen s && s.needsRack());
    }
    static void receive(State state){
        if(state.missingSticks()!=null)state.missingSticks().forEach(known::remove);
        if(state.rack()!=null)rack=state.rack();
        if(state.sticks()!=null)for(var stick:state.sticks()){
            if(stick.sticker()<0 || stick.sticker()>3 || stick.charm()<0 || stick.charm()>3 ||
                    stick.model()<0 || stick.model()>2 || stick.style()==null)continue;
            known.put(stick.serial(),stick);
        }
        while(known.size()>128)known.remove(known.keySet().iterator().next());
    }
}
