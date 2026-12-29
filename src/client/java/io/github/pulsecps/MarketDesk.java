package io.github.pulsecps;

import java.util.*;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;

final class MarketDesk {
    private static final String[] MODES={"Купить","Продать","Мои лоты","Сделки"};
    private static final String[] KINDS={"all","sticker","paint","souvenir","stick"};
    private static final String[] FILTERS={"Все","Наклейки","Скины","Сувениры","Клюшки"};
    private final PhlScreen u;
    private final StickPreview preview=new StickPreview();
    private final Map<Numbered,java.awt.image.BufferedImage> thumbnails=new LinkedHashMap<>();
    private int mode,page,kind,sort;
    private Lot inspected;
    private String search="";
    MarketDesk(PhlScreen ui){u=ui;}
    void reset(){thumbnails.clear();mode=page=kind=sort=0;search="";inspected=null;}
    boolean back(){if(inspected==null)return false;inspected=null;return true;}
    void choose(int index){
        if(mode!=index)search="";
        inspected=null;mode=index;page=0;refreshClubs();
    }
    Map<String,Object> query(){return Map.of("mode",mode,"page",page,"kind",KINDS[kind],"sort",sort,"search",search);}
    static boolean whole(Drop item){return "stick".equals(item.kind()) || "souvenir".equals(item.kind());}
    void complete(String op){
        if(op.equals("sell"))choose(2);
        if(op.equals("buyoffer"))choose(3);
        if(op.equals("unsell"))choose(1);
    }
    private void playerFilter(){
        if(!search.isEmpty()){search="";choose(mode);return;}
        u.dialog(mode==3?"Ник игрока":"Ник продавца","",16,"Найти",v->{search=v.strip();choose(mode);});
    }
    String hint(){
        if(u.extra.overlay())return "Вернитесь назад, чтобы продолжить просмотр лотов.";
        if(inspected!=null && whole(inspected.item()) && (mode==1 || mode==2))return "Вместе с клюшкой вы передаёте оформление и StatTrak. Старый номер перестанет действовать.";
        if(inspected!=null && whole(inspected.item()))return "После покупки новый номер появится в «Моих вещах». Перенесите его на меч на наковальне.";
        return switch(mode){
            case 1->"Для продажи целой клюшки сначала получите номер в разделе «Клюшка».";
            case 2->"Чтобы изменить цену, снимите лот и выставьте его заново.";
            case 3->"Нажмите на предмет, чтобы посмотреть его на момент сделки.";
            default->"Нажмите на предмет для осмотра или на ник для просмотра профиля.";
        };
    }
    private String player(Lot lot){return mode==3 && lot.mine()?lot.buyer():lot.owner();}
    private void trade(PulseCanvas c,Lot lot,int y){
        if(mode==1){
            if(lot.equipped())u.btn("Снять в «Моих вещах»",750,y+13,220,()->u.collection(1));
            else u.btn("Указать цену",796,y+13,174,()->u.offerPrice(lot.item()));
        }else if(mode==3){
            c.fitRight(lot.mine()?"Продано":"Куплено",R,y+20,212,15,MEDIUM,SUB);
            c.fitRight((lot.mine()?"+":"−")+lot.price()+" PHL",R,y+43,219,16,SEMI,lot.mine()?c.accent:FG);
        }else{
            c.fitRight(lot.price()+" PHL",832,y+32,123,16,SEMI,FG);
            if(lot.mine())u.btn("Снять лот",846,y+13,124,()->u.confirmOffer(lot));
            else if(self().coins()<lot.price())c.center("Мало PHL",908,y+32,14,MEDIUM,AMBER);
            else u.btn("Купить",846,y+13,124,()->u.confirmOffer(lot));
        }
    }
    private void inspect(PulseCanvas c,Lot lot){
        var d=lot.item();
        u.btn("‹   Назад",L,94,137,this::back);
        c.fitRight(d.name(),R,112,577,22,BOLD,FG);
        c.box(L,141,333,270,18,TRACK);
        var card=lot.card();
        if(card!=null){
            var style=card.style();
            preview.draw(c,card.sticker(),card.charm(),style,0,card.model(),card.altai());
            var f=style.finish();
            int layers=f==null?0:f.count();
            c.text(lot.goals()<0?"Без StatTrak":"StatTrak    "+lot.goals(),591,171,21,BOLD,lot.goals()<0?SUB:AMBER);
            c.fit(f!=null && f.paint()!=null?"Скин   "+f.paint().name():"Своя расцветка",591,212,377,16,SEMI,FG);
            c.fit(style.signature()==null || style.signature().isBlank()?"Без автографа":"Автограф   "+style.signature(),591,246,377,16,MEDIUM,SOFT);
            c.fit(DESIGNS[1][card.charm()]+(style.holo()?"   ·   Голография":""),591,280,377,16,MEDIUM,SOFT);
            c.text("Наклейки   "+layers+" / 5",591,315,16,MEDIUM,SUB);
            if(f!=null && f.paint()!=null)c.fitRight(String.format(Locale.ROOT,"Float   %.4f",f.paint().wear()),R,315,180,14,MEDIUM,SUB);
            for(int i=0;i<layers;i++){
                var decal=f.at(i).sticker();
                int x=591+i*75;
                Cases.icon(c,decal,x,338,68,57);
                if(u.hot(x,338,68,57,()->{}))u.tip(decal.name());
            }
        }else{
            Cases.icon(c,d,L+23,166,287,214);
            c.fit(d.season(),591,194,375,20,SEMI,FG);
            c.text(Cases.TIERS[d.rarity()],591,238,17,SEMI,StickerArt.INKS[d.rarity()]);
            if(!"sticker".equals(d.kind()))c.text(String.format(Locale.ROOT,"Float   %.4f",d.wear()),591,280,16,MEDIUM,SUB);
            if(lot.goals()>=0)c.text("StatTrak   "+lot.goals(),591,320,18,SEMI,AMBER);
        }
        u.rule(427);
        if(mode==1)c.fit(d.serial()==null?"Предмет № "+d.id():d.serial(),L,466,432,17,SEMI,FG);
        else u.btn((mode==3 && lot.mine()?"Покупатель   ":"Продавец   ")+player(lot),L,447,333,()->u.extra.show(player(lot)));
        trade(c,lot,434);
    }
    void draw(PulseCanvas c){
        if(!live() || self()==null){u.title(prefs.join?"Подключение к PHL…":"Войдите в PHL",135);return;}
        if(inspected!=null){inspect(c,inspected);return;}
        if(mode!=1)u.btn(switch(sort){case 1->"Дешевле";case 2->"Дороже";default->"Новые";},487,22,105,()->{sort=(sort+1)%3;choose(mode);});
        u.btn("Мои вещи",602,22,148,()->u.collection(1));
        for(int i=0;i<4;i++){
            int n=i;
            u.button(MODES[i],L+123*i,94,114,mode==i?1:0,()->choose(n));
        }
        if(mode==0 || mode==3)u.btn(search.isEmpty()?"По нику":search+"  ×",724,94,131,this::playerFilter);
        c.fitRight(self().coins()+" PHL",R,113,109,17,SEMI,c.accent);
        for(int i=0;i<KINDS.length;i++){
            int n=i,x=L+(i==0?0:60+(i-1)*109),w=i==0?54:106;
            boolean over=u.hot(x,143,w,35,()->{kind=n;choose(mode);});
            c.center(FILTERS[i],x+w*.5,159,15,SEMI,n==kind?FG:over?c.accent:SUB);
            if(n==kind)c.rect(x+7,176,w-14,2,c.accent);
        }
        Market book=state.market();
        if(book==null || book.mode()!=mode || !KINDS[kind].equals(book.kind()) || book.search()!=null && (!search.equals(book.search()) || sort!=book.sort())){
            u.hint("Загружаем предложения…",232);return;
        }
        // Keep the requested page while a poll still contains the previous one.
        int last=Math.max(0,(book.total()-1)/5);
        if(book.page()!=Math.min(page,last)){u.hint("Загружаем страницу…",232);return;}
        page=book.page();
        if(book.total()==0){
            String[] title={"Пока нет предложений","Нет свободных предметов","Вы пока ничего не продаёте","Здесь появятся ваши сделки"};
            c.center(kind==0?title[mode]:"В этой категории пока пусто",600,288,21,SEMI,FG);
            if(!search.isEmpty())u.btn("Сбросить поиск",497,329,206,this::playerFilter);
            else if(kind!=0)u.btn("Все категории",497,329,206,()->{kind=0;choose(mode);});
            else if(mode==1)u.btn("Открыть кейсы",497,329,206,()->u.collection(0));
            else if(mode==3)u.btn("Открыть предложения",497,329,206,()->choose(0));
            else u.btn("Выставить предмет",497,329,206,()->choose(1));
            return;
        }
        int count=(book.total()+4)/5;
        if(page>0)u.btn("‹",772,141,46,()->{page=book.page()-1;refreshClubs();});
        c.center((page+1)+" / "+count,871,160,14,SEMI,SUB);
        if(page+1<count)u.btn("›",924,141,46,()->{page=book.page()+1;refreshClubs();});
        int y=187;
        for(var lot:book.lots()){
            var d=lot.item();
            u.rule(y);
            if(u.hot(L,y+2,322,61,()->inspected=lot)){
                c.box(L,y+2,322,61,10,HAIR);u.tip("Осмотреть предмет");
            }
            if(lot.card()==null)Cases.icon(c,d,L+3,y+5,82,54);
            else{
                var icon=thumbnails.computeIfAbsent(lot.card(),card->preview.thumbnail(c,card));
                if(thumbnails.size()>10)thumbnails.remove(thumbnails.keySet().iterator().next());
                if(icon!=null)c.g.drawImage(icon,L+10,y+2,68,61,null);
            }
            c.fit(d.name(),333,y+20,224,17,SEMI,FG);
            c.fit(d.season()+"   ·   "+Cases.TIERS[d.rarity()],333,y+43,220,14,MEDIUM,StickerArt.INKS[d.rarity()]);
            String detail=d.serial()!=null?d.serial():lot.goals()>=0?"StatTrak   "+lot.goals():
                "sticker".equals(d.kind()) || "stick".equals(d.kind())?"№ "+d.id():String.format(Locale.ROOT,"Float   %.4f",d.wear());
            if(mode==1)c.fit(whole(d)?"Клюшка":d.kind().equals("paint")?"Раскраска":"Наклейка",566,y+20,148,15,SEMI,FG);
            else {
                boolean hover=u.hot(560,y+4,142,30,()->u.extra.show(player(lot)));
                c.box(560,y+4,142,30,8,hover?0xeb485664:0xbe37424e);
                c.border(560,y+4,142,30,8,hover?c.accent:0x47dce4ec);
                c.fit(player(lot),568,y+19,126,15,SEMI,hover?c.accent:FG);
                if(hover)u.tip("Профиль игрока");
            }
            c.fit(detail,568,y+47,149,13,MEDIUM,whole(d)?AMBER:SUB);
            trade(c,lot,y);
            y+=65;
        }
    }
}
