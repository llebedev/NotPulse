package io.github.pulsecps;

import static io.github.pulsecps.Phl.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PulseCanvas.*;
import java.awt.RadialGradientPaint;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Club packs are a separate inventory. Neither preview nor equip changes the voice wheel. */
final class SupportShop {
    private int selected,page;
    private boolean ownedOnly;
    private BufferedImage atlas;
    private static final int ROWS=5;
    private static final SupportPack EXAMPLE=new SupportPack(TeamMedia.DEMO,"Полярис");

    private void crest(PulseCanvas c,int id,int x,int y,int size){
        var logo=TeamMedia.image(id,"logo");
        if(logo!=null){c.g.drawImage(logo,x,y,size,size,null);return;}
        if(atlas==null){
            try(var in=Minecraft.getInstance().getResourceManager().open(
                    Identifier.fromNamespaceAndPath("pulsecps","textures/font/crests.png"))){
                atlas=ImageIO.read(in);
            }catch(Exception e){c.icon("pulse",x+size*.5,y+size*.5,size,Support.tint(id));return;}
        }
        int slot=Support.slot(id),w=atlas.getWidth()/8,h=atlas.getHeight()/8;
        int u=slot%8*w,v=slot/8*h;
        c.g.drawImage(atlas,x,y,x+size,y+size,u,v,u+w,v+h,null);
    }

    void draw(PhlScreen ui,PulseCanvas c){
        if(directory==null){ui.hint("Загружаем команды…",136);return;}
        if(state.supportPrice()<=0){ui.hint("Обновите сервер PHL для доступа к наборам.",136);return;}
        List<SupportPack> list=new ArrayList<>();
        for(var t:directory)list.add(new SupportPack(t.id(),t.name()));
        if(state.supports()!=null)for(var owned:state.supports())
            if(list.stream().noneMatch(p->p.id()==owned.id()))list.add(owned);
        var me=self();
        if(ownedOnly)list.removeIf(p->!state.hasPack(p.id()));
        list.add(EXAMPLE);
        if(list.stream().noneMatch(p->p.id()==selected)){
            var first=list.stream().filter(p->p.id()==me.fan()).findFirst().orElse(list.getFirst());
            selected=first.id();page=list.indexOf(first)/ROWS;
        }
        int pages=(list.size()+ROWS-1)/ROWS;
        page=Math.clamp(page,0,pages-1);
        var pack=list.stream().filter(p->p.id()==selected).findFirst().orElse(list.getFirst());
        c.rect(477,100,1,400,0x23ffffff);
        c.text("Наборы",232,111,19,BOLD,FG);
        ui.btn(ownedOnly?"Все наборы":"Мои наборы",329,91,129,()->{
            ownedOnly=!ownedOnly;selected=0;page=0;
        });
        for(int i=page*ROWS;i<Math.min(list.size(),(page+1)*ROWS);i++){
            int y=135+i%ROWS*56;
            var p=list.get(i);
            boolean on=ui.hot(230,y,228,53,()->selected=p.id());
            boolean active=pack.id()==p.id();
            int tint=Support.tint(p.id());
            c.box(230,y,228,53,11,active?alpha(tint,37):on?0x22ffffff:0x0cffffff);
            if(active)c.border(230,y,228,53,11,alpha(tint,100));
            crest(c,p.id(),240,y+10,33);
            c.fit(p.name(),285,y+17,160,15,SEMI,FG);
            String text=me.fan()==p.id()?"Выбран":p.id()==TeamMedia.DEMO?"Бесплатная проба":state.hasPack(p.id())?"В коллекции":state.supportPrice()+" PHL";
            c.text(text,285,y+37,13,MEDIUM,active?tint:SUB);
        }
        if(pages>1){
            ui.btn("‹",232,425,56,()->{page=Math.max(0,page-1);selected=list.get(page*ROWS).id();});
            c.center((page+1)+" / "+pages,345,444,15,SEMI,SUB);
            ui.btn("›",402,425,56,()->{page=Math.min(pages-1,page+1);selected=list.get(page*ROWS).id();});
        }
        if(ownedOnly && list.size()==1){
            c.text("Покупок пока нет",232,231,16,SEMI,FG);
            c.text("Откройте все наборы.",232,261,14,MEDIUM,SUB);
        }else if(list.size()==1){
            c.text("Команд пока нет",232,231,16,SEMI,FG);
            c.text("Набор появится, когда",232,261,14,MEDIUM,SUB);
            c.text("судья создаст команду.",232,283,14,MEDIUM,SUB);
        }
        preview(ui,c,pack,me,pack.id()==TeamMedia.DEMO);
        ui.btn("Граффити   /   "+(prefs.graffiti?"Вкл":"Выкл"),232,467,220,()->{prefs.graffiti=!prefs.graffiti;save();});
        ui.btn("Сигналы команд   /   "+(prefs.fanSounds?"Вкл":"Выкл"),498,467,235,()->{prefs.fanSounds=!prefs.fanSounds;save();});
        c.fitRight("Личные настройки",970,486,219,14,MEDIUM,SUB);
    }

    private void preview(PhlScreen ui,PulseCanvas c,SupportPack p,Player me,boolean demo){
        int id=p.id(),tint=Support.tint(id);
        c.box(498,96,472,146,16,0x61040910);
        var clip=c.g.getClip();
        c.g.clip(rounded(498,96,472,146,16));
        c.g.setPaint(new RadialGradientPaint(578,166,185,new float[]{0,1},
                new Color[]{color(alpha(tint,72)),color(alpha(tint,0))}));
        c.g.fillRect(498,96,472,146);
        c.g.setClip(clip);
        c.border(498,96,472,146,16,alpha(tint,61));
        crest(c,id,518,113,111);
        Club team=directory.stream().filter(t->t.id()==id && t.manages(me)).findFirst().orElse(null);
        c.fit(p.name(),647,129,team==null?306:178,25,BOLD,FG);
        if(team!=null)ui.btn("Изменить",833,107,125,()->ui.editPack(team));
        c.text("Значок у ника и в чате",647,166,14,MEDIUM,SUB);
        crest(c,id,647,185,23);
        String tag=Support.tag(p.name());
        c.text(tag,677,197,15,BOLD,tint);
        double x=686+width(tag,15,BOLD);
        c.fit(me.name(),x,197,947-x,16,SEMI,FG);
        String art=TeamMedia.choice(id,true),cue=TeamMedia.choice(id,false);
        var img=TeamMedia.image(id,art);
        if(img!=null)c.g.drawImage(img,498,256,54,54,null);else crest(c,id,498,256,54);
        boolean local=demo && (!match().active() || match().rink()==null);
        int paints=TeamMedia.count(id,true),sounds=TeamMedia.count(id,false);
        c.fit(label(Support.spray)+"    Граффити "+(paints>0?art.charAt(3):""),566,270,258,17,SEMI,FG);
        c.fit(local?"Наведитесь на пол  ·  12 с":"У длинного борта  ·  12 с",566,295,261,14,MEDIUM,SUB);
        if(paints>1)ui.btn("Следующее ›",832,262,138,()->TeamMedia.cycle(id,true));
        c.fit(label(Support.cheer)+"    Сигнал "+(sounds>0?cue.charAt(3):""),498,337,185,17,SEMI,FG);
        c.fit(local?"Проба без матча, только у вас":"«Вперёд, "+p.name()+"!»  ·  раз в 30 с",498,362,322,14,MEDIUM,SUB);
        if(sounds>1)ui.btn("Далее ›",712,325,110,()->TeamMedia.cycle(id,false));
        TeamMedia.need(id,cue);
        ui.btn("▶   Слушать",832,325,138,()->{
            if(!prefs.sounds || prefs.voiceVolume==0)notice("Включите звук и громкость реплик");
            else Support.cue(id);
        });
        if(me.fan()==id){
            c.text("Набор активен",498,415,16,SEMI,tint);
            ui.btn("Снять набор",800,396,170,()->command("support","0"));
        }else if(demo){
            c.text("Бесплатно  ·  0 PHL",498,415,16,SEMI,c.accent);
            ui.action("Попробовать",768,396,202,()->command("support",""+id));
        }else if(state.hasPack(id)){
            c.text("В коллекции",498,415,16,SEMI,SUB);
            ui.action("Выбрать",800,396,170,()->command("support",""+id));
        }else{
            int price=state.supportPrice();
            if(me.coins()<price)c.text("Не хватает "+(price-me.coins())+" PHL",498,415,15,SEMI,AMBER);
            else c.text("Баланс   "+me.coins()+" PHL",498,415,15,SEMI,SUB);
            ui.action("Купить за "+price+" PHL",766,396,204,()->{
                if(me.coins()<price){notice("За победу в матче начисляется 10 PHL");return;}
                ui.dialog("Купить «"+p.name()+"» за "+price+" PHL?","",0,"Купить",s->command("buysupport",""+id));
            });
        }
        c.rect(498,448,472,1,0x23ffffff);
    }
}
