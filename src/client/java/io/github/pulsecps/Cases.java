package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;
import java.util.*;

final class Cases {
    static final String[] TIERS={"Стандарт","Редкая","Эпическая","Легендарная"};
    private final PhlScreen u;
    int section,page,selected,offset,tools;
    private final ArrayList<Drop> batch=new ArrayList<>();
    void showGifts(){section(1);tools=1;}
    void showUpgrade(){section(1);page=0;tools=2;refreshClubs();}
    boolean pool;
    int poolPage;
    private Drop prize;
    private final StickPreview preview=new StickPreview();
    final DecalEditor editor;
    private CaseOpening opening;
    private Crate pendingCase;
    Cases(PhlScreen ui){u=ui;editor=new DecalEditor(ui);}
    boolean rolling(){return opening!=null && opening.active();}
    boolean moving(){return rolling() || section==2 && editor.moving();}
    String hint(){
        if(tools==2)return "Сначала выберите рисунок, который хотите сохранить. Затем ещё две наклейки той же редкости.";
        if(tools==1)return "Брелок перейдёт в коллекцию другого игрока. Копия у вас не останется.";
        if(rolling())return "Приз уже в коллекции. Анимацию можно пропустить.";
        if(prize!=null)return "Предмет сохранён в коллекции";
        if(section==2 && editor.picking)return "Нажмите на наклейку, чтобы добавить её или перейти к уже надетой.";
        if(section==2)return "ЛКМ   Выбрать и двигать     ПКМ   Вращать     Колесо   Масштаб"+
                (editor.full()?"     Все места заняты":"     +   Добавить");
        if(editor.dirty())return "В примерке остались несохранённые изменения";
        if(section==1)return editor.full()?"Чтобы добавить другую наклейку, сначала снимите одну из пяти.":"Наклейку можно примерить до сохранения";
        return "Перед открытием проверьте шансы и цену в PHL";
    }
    boolean skip(){
        if(!rolling())return false;
        opening.skip();return true;
    }
    boolean back(){
        if(skip())return true;
        if(tools!=0){section(1);return true;}
        if(editor.picking){editor.closePicker();return true;}
        if(pool){pool=false;return true;}
        if(prize!=null){section(0);return true;}
        if(section!=0){section(section==2?1:0);return true;}
        return false;
    }
    void reset(){batch.clear();tools=0;pool=false;prize=null;opening=null;editor.clear();section=page=offset=0;}
    void section(int i){if(i!=2 && u.inFit()){u.page(CASES);if(u.inFit())return;}batch.clear();tools=0;pool=false;section=i;prize=null;opening=null;editor.closePicker();editor.release();refreshClubs();}
    void complete(String op){
        if(!u.extra.locker || state.collection()==null)return;
        if(op.equals("upgrade")){page=0;section(1);return;}
        if(op.equals("opencase")){
            page=0;section=0;pool=false;prize=state.collection().prize();
            if(prize!=null && pendingCase!=null)opening=new CaseOpening(u,pendingCase,prize);
            pendingCase=null;
        }
        if(op.equals("place"))editor.saved(state.collection().finish());
    }
    private void equip(Drop d){
        if(d.serial()!=null){u.copySerial(d.serial());return;}
        if(d.kind().equals("sticker")){section(2);editor.choose(d);return;}
        command("equipdrop",d.kind()+"|"+d.id());section(1);
    }
    private static String kind(String kind){
        return switch(kind){case "paint"->"Раскраска";case "souvenir"->"Сувенир";case "stick"->"Клюшка";default->"Наклейка";};
    }
    private static String pct(int w){return (w%100==0?""+(w/100):String.format(Locale.ROOT,"%.2f",w*.01))+"%";}
    private static String wear(Drop d){return String.format(Locale.ROOT,"Float  %.4f",d.wear());}
    static void icon(PulseCanvas c,Drop d,int x,int y,int w,int h){
        if("sticker".equals(d.kind())){
            var img=StickerArt.sticker(d);
            if(img==null){c.center("…",x+w/2.,y+h/2.,15,MEDIUM,SUB);return;}
            double zoom=Math.min((double)w/img.getWidth(),(double)h/img.getHeight());
            int a=(int)(zoom*img.getWidth()),b=(int)(zoom*img.getHeight());
            c.g.drawImage(img,x+(w-a)/2,y+(h-b)/2,a,b,null);
        }else{
            int a=0xff000000|d.shaft(),b=0xff000000|d.tape();
            c.box(x,y+h*.32,w,h*.36,h*.14,a);
            c.g.drawImage(StickerArt.wear(d),x,y+(int)(h*.32),(int)(w*.69),(int)(h*.36),null);
            c.box(x+w*.68,y+h*.32,w*.32,h*.36,h*.14,b);
            for(int i=1;i<5;i++)c.rect(x+w*(.68+i*.061),y+h*.32,1,h*.36,0x50000000);
            c.border(x,y+h*.32,w,h*.36,h*.14,HAIR);
        }
    }
    private static List<String> itemsPool(Crate crate){return crate.items().getFirst().pool();}
    void draw(PulseCanvas c){
        if(prize!=null){reveal(c);return;}
        if(!live() || state.collection()==null){
            u.title(!prefs.join?"Войдите в PHL":"Загружаем коллекцию…",146);return;
        }
        Locker box=state.collection();
        if(tools==1){gifts(c);return;}
        if(tools==2){if(box.decals())upgrade(c,box);else u.title("Загружаем наклейки…",146);return;}
        if(section==2){editor.draw(c,box);return;}
        if(box.decals()){u.title("Загружаем коллекцию…",146);return;}
        if(section==1){inventory(c,box);return;}
        int n=box.cases().size();
        if(n==0){u.title("Пока нет кейсов",150);return;}
        selected=Math.clamp(selected,0,n-1);
        Crate crate=box.cases().get(selected);
        if(pool && itemsPool(crate)!=null){
            var people=itemsPool(crate);
            u.btn("‹   Назад",L,96,116,()->pool=false);
            c.fit(crate.title()+"    /    "+people.size()+" игроков",373,115,412,18,BOLD,FG);
            if(poolPage>0)u.btn("‹",854,96,51,()->poolPage--);
            if((poolPage+1)*8<people.size())u.btn("›",919,96,51,()->poolPage++);
            for(int i=poolPage*8;i<Math.min(people.size(),poolPage*8+8);i++){
                int xx=L+375*(i%2),yy=154+i%8/2*83;
                String name=people.get(i);
                c.box(xx,yy,357,74,10,TRACK);
                var sample=StickerArt.drawExample(name,crate.items().getFirst().season());
                c.g.drawImage(sample,xx+9,yy+4,102,66,null);
                c.fit(name,xx+131,yy+37,211,17,SEMI,FG);
            }
            u.hint("У каждого игрока одинаковый шанс. Цвет наклейки определяется отдельно.",503);return;
        }
        c.text("Ваш баланс",L,113,15,MEDIUM,SUB);
        c.right(self().coins()+" PHL",490,113,18,BOLD,AMBER);
        for(int i=0;i<Math.min(n,5);i++){
            int idx=selected/5*5+i;
            if(idx>=n)break;
            int y=146+i*60;
            var a=box.cases().get(idx);
            boolean on=idx==selected,over=u.hot(L,y,269,54,()->{selected=idx;offset=0;});
            if(classic()){
                if(on || over)c.box(L,y,269,54,11,on?alpha(c.raw,31):HAIR);
                if(on)c.box(L,y+11,3,32,1.5,c.accent);
                c.fit(a.title(),L+14,y+18,244,16,SEMI,on?c.accent:FG);
                c.text(kind(a.kind())+"   ·   "+a.price()+" PHL",L+14,y+39,13,MEDIUM,SUB);
            }else{
                double f=u.heat("case."+i,over);
                c.box(L,y,269,54,15,alpha(on?c.raw:WHITE,(int)((on?39:9)+17*f)));
                c.icon(a.kind().equals("sticker")?"decal":a.kind().equals("paint")?"palette":"case",L+26,y+27,21+2*f,on?c.accent:SUB);
                c.fit(a.title(),L+51,y+18,198,16,SEMI,on?c.accent:FG);
                c.text(kind(a.kind())+"   ·   "+a.price()+" PHL",L+51,y+39,13,MEDIUM,SUB);
                if(on)c.icon("arrow",L+248,y+27,16,c.accent);
            }
        }
        if(itemsPool(crate)!=null){
            u.btn("Все игроки",318,462,111,()->{pool=true;poolPage=0;});
        }
        if(n>5){
            u.btn("‹",L,462,64,()->{selected=Math.max(0,selected/5*5-5);offset=0;});
            u.btn("›",435,462,64,()->{selected=Math.min(n-1,selected/5*5+5);offset=0;});
        }
        c.rect(522,99,1,405,HAIR);
        c.fit(crate.title(),548,114,315,22,BOLD,FG);
        var items=crate.items();
        if(items.size()>5){
            u.btn("‹",866,95,47,()->offset=Math.max(0,offset-5));
            u.btn("›",922,95,47,()->offset=offset+5<items.size()?offset+5:0);
        }
        if(offset>=items.size())offset=0;
        for(int i=offset;i<Math.min(offset+5,items.size());i++){
            var d=items.get(i);int y=151+(i-offset)*50;
            var example=d.pool()!=null?new Drop(0,d.kind(),d.pool().get(i%d.pool().size()),d.season(),null,d.rarity(),0,0,0,0,0,null,null):d;
            icon(c,example,548,y,75,46);
            c.fit(d.name(),642,y+14,220,16,SEMI,FG);
            c.fit(kind(d.kind())+"  ·  "+TIERS[d.rarity()],642,y+34,230,13,MEDIUM,StickerArt.INKS[d.rarity()]);
            c.right(pct(d.weight()),R,y+22,16,BOLD,SOFT);
        }
        int chance=items.stream().filter(d->"souvenir".equals(d.kind())).mapToInt(Drop::weight).sum();
        String hint=chance>0?"Сувенир "+pct(chance)+". В остальных случаях — раскраска.":
                items.getFirst().pool()!=null?"Случайный ник из серии. Каждый равновероятен.":crate.price()==50?"Одна наклейка из набора":"Износ от 0.0200 до 0.3200";
        c.fit(hint,548,422,419,14,MEDIUM,SUB);
        if(self().coins()>=crate.price()){
            u.action("Открыть за "+crate.price()+" PHL",548,462,422,()->{
                String key=crate.code()+"|"+UUID.randomUUID().toString().replace("-","");
                u.confirm(crate.title()+"   ·   Списать "+crate.price()+" PHL?",()->{
                    if(!busy()){pendingCase=crate;command("opencase",key);}
                });
            });
        }else c.center("Не хватает "+(crate.price()-self().coins())+" PHL",759,481,17,SEMI,AMBER);
    }
    private void reveal(PulseCanvas c){
        if(opening==null){section(1);return;}
        if(!opening.draw(c,preview))return;
        Drop d=prize;
        c.fit(d.serial()!=null?d.serial():d.kind().equals("sticker")?"Наклейка в коллекции":wear(d),L,459,333,18,BOLD,FG);
        c.fit(d.serial()!=null?"Название каменного меча на наковальне":d.kind().equals("sticker")?"Примерьте её на любой части клюшки":"Раскраска добавлена в коллекцию",L,490,353,14,MEDIUM,SUB);
        u.btn("К кейсам",606,454,139,()->section(0));
        u.action(d.serial()!=null?"Скопировать номер":d.kind().equals("sticker")?"Примерить":"Надеть",757,454,213,()->equip(d));
    }
    private void gifts(PulseCanvas c){
        u.btn("‹   К вещам",L,96,132,()->section(1));
        c.text("Подарить брелок",387,115,19,BOLD,FG);
        u.btn("В магазин",810,96,160,()->{u.page(STICK);u.gearPage(1);});
        String[][] art={
            {"  #####  "," #+++++# ","#+++++++#","#########","#.......#"," #.....# ","  #####  "},
            {" ++   ++ ","+##+ +##+","#+######+","#########"," ####### ","  #####  ","   ###   ","    #    "},
            {" ####### ","#+#######","#+##### #"," ####### ","  #####  ","    #    ","   ###   ","  #####  "}};
        for(int i=0;i<3;i++){
            int id=i+1,x=L+249*i,ink=new int[]{0xff84bbdf,0xffff6271,0xffffcf34}[i];
            boolean owned=self().hasGear(1,id);
            c.box(x,160,236,266,16,TRACK);
            for(int r=0;r<art[i].length;r++)for(int col=0;col<9;col++){
                char pixel=art[i][r].charAt(col);
                if(pixel!=' ')c.rect(x+64+col*12,188+r*12,12,12,pixel=='+'?WHITE:pixel=='.'?0xff385574:ink);
            }
            c.center(DESIGNS[1][id],x+118,311,18,BOLD,FG);
            c.center(self().charm()==id?"На клюшке":owned?"В коллекции":"Нет в коллекции",x+118,339,14,MEDIUM,SUB);
            if(owned)u.btn("Подарить",x+20,369,196,()->u.giftName(id));
        }
        var g=state.gift();
        if(g!=null)c.fit("Последний подарок   ·   "+DESIGNS[1][g.charm()]+" от "+g.sender(),L,474,720,16,SEMI,c.accent);
        else u.hint("Укажите ник игрока с профилем PHL. Если у него уже есть такой брелок, он останется у вас.",474);
    }
    private void upgrade(PulseCanvas c,Locker box){
        u.btn("‹   К вещам",L,96,132,()->section(1));
        c.text("Улучшение наклейки   ·   "+batch.size()+" / 3",383,115,18,BOLD,FG);
        if(box.page()>0)u.btn("‹",775,96,50,()->{page=box.page()-1;refreshClubs();});
        c.center((box.page()+1)+" / "+Math.max(1,(box.total()+5)/6),873,115,15,SEMI,FG);
        if((box.page()+1)*6<box.total())u.btn("›",920,96,50,()->{page=box.page()+1;refreshClubs();});
        if(box.total()==0){u.hint("В коллекции нет свободных наклеек. Откройте кейс или снимите лот с продажи.",205);
            u.action("Выбрать кейс",L,244,197,()->section(0));return;}
        int i=0;
        for(var d:box.items()){
            int x=L+i%3*249,y=148+i/3*141;i++;
            int idx=-1;
            for(int j=0;j<batch.size();j++)if(batch.get(j).id()==d.id())idx=j;
            int slot=idx;
            String blocked=box.finish().index(d.id())>=0?"Сначала снимите с клюшки":d.rarity()==3?"Высшая редкость":
                !batch.isEmpty() && d.rarity()!=batch.getFirst().rarity()?"Другая редкость":"";
            boolean over=u.hot(x,y,236,133,()->{
                if(slot>=0)batch.remove(slot);
                else if(!blocked.isEmpty())notice(blocked);
                else if(batch.size()<3)batch.add(d);
                else notice("Снимите выбор с одной из трёх наклеек");
            });
            c.box(x,y,236,133,12,slot>=0?alpha(c.raw,37):over?HAIR:TRACK);
            if(slot>=0)c.border(x,y,236,133,12,c.accent);
            icon(c,d,x+45,y+4,146,83);
            c.center(d.name(),x+118,y+98,14,SEMI,FG);
            c.center(slot==0?"Сохраняем рисунок":slot>0?"На обмен":blocked.isEmpty()?TIERS[d.rarity()]:blocked,
                     x+118,y+118,13,MEDIUM,slot>=0?c.accent:blocked.isEmpty()?StickerArt.INKS[d.rarity()]:SUB);
        }
        if(batch.isEmpty()){u.hint("Три наклейки одной редкости дадут одну уровнем выше. Выберите любимый рисунок.",469);return;}
        Drop first=batch.getFirst();
        c.fit(first.name()+"   →   "+TIERS[first.rarity()+1],L,456,469,16,SEMI,StickerArt.INKS[first.rarity()+1]);
        c.fit("Две другие наклейки исчезнут после обмена",L,486,469,14,MEDIUM,SUB);
        if(batch.size()==3){
            String ids=first.id()+"|"+batch.get(1).id()+"|"+batch.get(2).id();
            u.action("Обменять 3 на 1",732,454,238,()->u.confirm("Оставить «"+first.name()+"» и потратить две другие?",()->command("upgrade",ids)));
        }else u.btn("Сбросить выбор",732,454,238,batch::clear);
    }
    private void inventory(PulseCanvas c,Locker box){
        c.fit("Вещи   ·   "+box.total(),L,115,120,18,BOLD,FG);
        u.btn("Подарить брелок",357,96,160,this::showGifts);
        u.btn("Улучшить",525,96,114,this::showUpgrade);
        u.btn("Продать",647,96,106,()->u.openMarket(1));
        if(box.total()==0){u.hint("Здесь появятся награды из открытых кейсов.",202);u.action("Выбрать кейс",L,249,203,()->section(0));return;}
        if(box.page()>0)u.btn("‹",775,96,50,()->{page=box.page()-1;refreshClubs();});
        c.center((box.page()+1)+" / "+((box.total()+5)/6),873,115,15,SEMI,FG);
        if((box.page()+1)*6<box.total())u.btn("›",920,96,50,()->{page=box.page()+1;refreshClubs();});
        int i=0;
        for(var d:box.items()){
            int y=148+i++*60;
            u.rule(y);icon(c,d,L,y+3,84,54);
            c.fit(d.name(),333,y+20,248,17,SEMI,FG);
            c.fit(d.season()+"   ·   "+TIERS[d.rarity()],333,y+41,241,14,MEDIUM,StickerArt.INKS[d.rarity()]);
            boolean decal="sticker".equals(d.kind());
            var active=box.finish().paint();
            int idx=decal?editor.slot(box.finish(),d.id()):-1;
            c.fit(d.serial()!=null?d.serial():idx>=0?(editor.dirty()?"Примерка":"На клюшке")+"  ·  "+(idx+1):decal?"Наклейка":wear(d),586,y+31,136,14,MEDIUM,idx>=0?c.accent:SUB);
            if(decal){
                if(idx>=0){
                    u.btn("Снять",728,y+11,94,()->editor.takeOff(box.finish(),d.id()));
                    u.btn("Изменить",831,y+11,138,()->equip(d));
                }else if(editor.full())u.btn("Занято 5 из 5",790,y+11,177,()->{section(2);notice("Выберите наклейку и нажмите «Снять»");});
                else u.btn("Примерить",790,y+11,177,()->equip(d));
            }else if(active!=null && active.id()==d.id())u.btn("Снять",790,y+11,177,()->command("equipdrop",d.kind()+"|0"));
            else u.btn(d.serial()!=null?"Копировать номер":"Надеть",790,y+11,177,()->equip(d));
        }
    }
}
