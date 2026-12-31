package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.Phl.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;
import java.awt.image.BufferedImage;
import java.awt.geom.Ellipse2D;
import java.util.*;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

final class PhlScreen extends Screen {
    static final int W=1000,H=586, L=232,R=970;
    static final String[] TABS={"Матч","Карта льда","Команды","Профиль","История","Звук","Мини-игры","","Экран игры","Клюшка","Топ игроков","Коллекция","Задания","Торговая площадка"};
    static final int SOUND=5, STICK=9, TOP=10, CASES=11, DAILY=12, MARKET=13, CPS_NAV=14;
    private static final int[] NAV={0,2,1,TOP,4,6,DAILY,STICK,CASES,MARKET,SOUND,8};
    private static final int[] ROWS={82,111,140,169,198,227,264,293,322,351,388,417,446};
    private static final int[] CLASSIC_ROWS={74,103,132,161,190,219,256,285,314,343,380,409,438};
    private static final int[] TINT={0xff1583ec,0xff0ba583,0xff5476e6,0xff5898cf,0xff737f9c,0xffe64f70,
        0xff9662e2,0xff66789a,0xff148bb7,0xff00a789,0xffd68622,0xff7959d6,0xffc8822c,0xff168070,0xff58758b};
    private static final String[] GEAR_TABS={"Оформление","Хват и удар","Осмотр"};
    private static final String[] SOUND_TABS={"Сигналы","Реплики","Громкость"};
    private int soundTab,dragging=-1,profileTab;
    boolean myProfile(){return tab==3;}
    double cardLight(){
        if(!PulseClient.settings.motion || callback!=null || mx<PlayerCard.X || mx>PlayerCard.X+278 || my<94 || my>508)return 0;
        return mx-PlayerCard.X+1;
    }
    static PhlScreen shortcut(){return new PhlScreen(false);}
    static final int A=0xff87c5ff,B=0xffff9388, TRACK=Crystal.WELL, HAIR=Crystal.RULE;
    final PulseTexture tex=new PulseTexture("league");
    final Map<String,BufferedImage> art=new HashMap<>();
    private final Map<String,BufferedImage> colors=new HashMap<>();
    private final List<Hot> items=new ArrayList<>();
    private final MatchDesk desk=new MatchDesk(this);
    final MarketDesk market=new MarketDesk(this);
    boolean inMarket(){return tab==MARKET;}
    void openMarket(int mode){
        if(confirmDiscard(()->openMarket(mode)))return;
        if(!inMarket())page(MARKET);
        market.choose(mode);
    }
    void collection(int section){
        page(CASES);
        if(tab==CASES)extra.cases.section(section);
    }
    private int tab,focus=-1,page,gameMode,from=-1,attempt,points;
    private double mx=-1,my=-1,zoom;
    private int gui,x0,y0,w,h;
    private long redraw,botAt,targetAt,totalMs;
    private int tx,ty;
    private String question="",acceptText="",hintText="",inputError="";
    private Field field;
    private Consumer<String> callback;
    private int limit;
    private boolean allowEmpty;
    private boolean secret,quick;
    private int tipGame;
    static PhlScreen tipping(int game){
        PhlScreen panel=new PhlScreen(true);
        panel.tipGame=game;
        panel.tab=0;
        return panel;
    }
    private void profileFrame(int x,int y,int w,int h,int radius,boolean over){
        c.box(x,y,w,h,radius,over?0xe0485664:0xd437424e);
        c.border(x,y,w,h,radius,over?c.accent:0x55dce4ec);
    }
    private void tipMenu(){
        var m=match();
        var feed=state==null?null:state.tips();
        if(!live() || m==null || feed==null || feed.game()!=tipGame || !feed.enabled() || feed.left()<=0){
            c.box(305,258,390,69,18,0xf21d2833);
            c.center("Похвалы недоступны   ·   Esc",500,292,17,SEMI,FG);
            return;
        }
        int rows=Math.max(m.teams().get(0).size(),m.teams().get(1).size());
        int pages=Math.max(1,(rows+5)/6);
        page=Math.clamp(page,0,pages-1);
        int height=151+Math.min(6,rows)*49,top=293-height/2;
        Crystal.gradient(c,208,top,584,height,22,0xfa283642,0xf916202c);
        c.border(208,top,584,height,22,0x45ffffff);
        c.text("Типнуть игрока",232,top+34,22,BOLD,FG);
        c.fitRight("Осталось похвал   "+feed.left()+" / 3",760,top+34,200,15,SEMI,c.accent);
        for(int side=0;side<2;side++){
            int x=230+side*278,col=side==0?A:B;
            c.dot(x+8,top+78,4,col);
            c.fit(m.team(side),x+22,top+77,232,16,SEMI,col);
            var team=m.teams().get(side);
            for(int j=0;j<6 && page*6+j<team.size();j++){
                int id=team.get(page*6+j),y=top+99+j*49;
                boolean mine=id==state.me();
                boolean over=!mine && hot(x,y,262,42,()->sendTip(id,tipGame,true));
                double a=heat("tip."+id,over);
                c.box(x,y,262,42,11,mine?0x18000000:Motion.tint(0x883b4956,c.accent,a*.17));
                c.border(x,y,262,42,11,over?c.accent:0x24ffffff);
                c.fit(state.name(id),x+13,y+21,194,16,SEMI,mine?SUB:FG);
                if(mine)c.right("Вы",x+248,y+21,14,MEDIUM,SUB);
                else c.icon("send",x+237+2*a,y+21,18+2*a,over?c.accent:SUB);
            }
        }
        int bottom=top+height-29;
        c.text("ЛКМ   Похвалить      Esc   Закрыть",232,bottom,14,MEDIUM,SUB);
        if(pages>1){
            if(page>0)btn("‹",605,bottom-19,46,()->page--);
            c.center((page+1)+" / "+pages,685,bottom,14,MEDIUM,SOFT);
            if(page+1<pages)btn("›",721,bottom-19,46,()->page++);
        }
    }
    private void sendTip(int id,int game,boolean close){
        if(busy() || !live() || state.tips()==null || state.tips().game()!=game || !state.tips().enabled() || state.tips().left()<=0){
            PulseAlerts.info("Похвала не отправлена","Проверьте матч и оставшиеся похвалы");return;
        }
        command("tip",id+"|"+UUID.randomUUID().toString().replace("-",""),game);
        if(close)onClose();
    }
    private UUID view;
    private int history;
    private DragonBoard board=new DragonBoard();
    private final IceMap blank=new IceMap();
    private PulseCanvas c;
    private Screen parent;
    private boolean lobby;
    private final Motion motion=new Motion();
    private final HelpBubble help=new HelpBubble();
    private boolean pointed;
    void tip(String text){if(pointed)help.offer(text);}

    private double reveal=1;
    private long change,exit,sheetSince;
    private boolean sheetActive;
    private int direction;
    private boolean inWorld(){return minecraft.player!=null && minecraft.level!=null;}
    private record Hot(double x,double y,double w,double h,Runnable fn){
        boolean over(double a,double b){return a>=x && b>=y && a<x+w && b<y+h;}
    }
    PhlScreen(Screen parent){this(false);this.parent=parent;}
    PhlScreen(boolean wheel){
        super(Component.literal("NotPulse • PHL"));
        quick=wheel;
        if(wheel)tab=5;
    }
    @Override protected void init(){
        lobby=!inWorld();exit=0;
        var window=minecraft.getWindow();
        int sw=window.getWidth(),sh=window.getHeight();
        gui=window.getGuiScale();
        zoom=Math.min(Math.min((sw-18.)/W,(sh-18.)/H),Math.clamp(Math.min(sw/1780.,sh/1010.),.94,1.65));
        zoom=Math.max(.15,zoom);
        w=(int)(W*zoom);h=(int)(H*zoom);x0=(sw-w)/2;y0=(sh-h)/2;
        art.clear();colors.clear();redraw=0;
        if(field!=null){setFocused(null);setFocused(field);}
    }
    void icon(String key,int x,int y,int size,int rgba){
        var img=art.computeIfAbsent(key,k->{
            try(var in=minecraft.getResourceManager().open(Identifier.fromNamespaceAndPath("pulsecps","textures/phl/"+k+".png"))){
                return ImageIO.read(in);
            }catch(Exception e){return null;}
        });
        if(img==null)return;
        String id=key+"#"+rgba;
        var tinted=colors.computeIfAbsent(id,k->{
            var dest=new BufferedImage(img.getWidth(),img.getHeight(),2);
            var g=dest.createGraphics();
            g.drawImage(img,0,0,null);
            g.setComposite(java.awt.AlphaComposite.SrcIn);
            g.setColor(color(rgba));g.fillRect(0,0,img.getWidth(),img.getHeight());g.dispose();
            return dest;
        });
        c.g.drawImage(tinted,x-size/2,y-size/2,size,size,null);
    }
    boolean hot(double x,double y,double w,double h,Runnable run){
        Hot item=new Hot(x,y,w,h,run);
        items.add(item);
        boolean f=items.size()-1==focus;
        if(f && !sheetActive)c.border(x-2,y-2,w+4,h+4,10,c.accent);
        pointed=!sheetActive && (item.over(mx,my) || f);
        if(pointed)help.target(x,y,w,h,item.over(mx,my)?mx:x+w*.5);
        return pointed;
    }
    void btn(String s,int x,int y,int w,Runnable fn){button(s,x,y,w,0,fn);}
    void action(String s,int x,int y,int w,Runnable fn){button(s,x,y,w,1,fn);}
    void button(String s,int x,int y,int w,int mode,Runnable fn){
        boolean on=hot(x,y,w,38,fn);
        if(on){
            if(s.equals("+") || s.equals("−")){
                if(tab==SOUND)tip("Изменить громкость на 5%.");
                else if(tab==TOP)tip("Изменить показатель на единицу. Нажмите на число для ввода с клавиатуры.");
            }else if(tab==2 && s.equals("Убрать"))tip(library?"Исключить игрока из постоянного состава клуба.":"Убрать игрока только из состава этой встречи.");
            else if(tab==STICK && gearSlot==3 && s.equals("Снять"))tip("Снять автограф с клюшки. Он останется в списке подписей.");
            else tip(HelpBubble.phl(s));
        }
        int color=mode==1?c.raw:mode==2?CORAL:mode==3?A:mode==4?B:FG;
        if(classic()){
            LeagueArt.button(c,x,y,w,color,mode==1,mode==0,heat("btn."+x+"."+y,on));
            int size=15;while(size>10 && PulseCanvas.width(s,size,SEMI)>w-10)size--;
            c.center(s,x+w/2.,y+19,size,SEMI,mode==1?foreground(color):color);
            return;
        }
        double t=motion.at("btn."+x+"."+y,on?1:0,0,on?125:195);
        double press=motion.pressure(x,y,w,38);
        double lift=PulseClient.settings.motion?t*1.35-press*2.15:0;
        var tf=c.g.getTransform();
        c.g.translate(x+w*.5,y+19-lift);
        c.g.scale(1+lift*.006,1+lift*.012);
        c.g.translate(-x-w*.5,-y-19);
        Crystal.button(c,x,y,w,38,color,mode==1,mode==0,t,press,mx,my);
        int size=15;while(size>10 && PulseCanvas.width(s,size,SEMI)>w-10)size--;
        int ink=mode==1?foreground(color):color;
        if(s.equals("‹") || s.equals("›"))Crystal.arrow(c,x+w*.5,y+19,19,s.equals("›"),ink);
        else if(s.startsWith("‹") && w>70){
            Crystal.arrow(c,x+17,y+19,15,false,ink);
            c.fit(s.substring(1).strip(),x+29,y+19,w-35,15,SEMI,ink);
        }else c.center(s,x+w/2.,y+19,size,SEMI,ink);
        c.g.setTransform(tf);
    }
    double heat(String id,boolean target){
        return motion.at(id,target?1:0,0,target?125:190);
    }
    void title(String text,int y){c.text(text,L,y,19,SEMI,FG);}
    void hint(String text,int y){c.fit(text,L,y,R-L,14,MEDIUM,SUB);}
    void rule(int y){c.rect(L,y,R-L,1,HAIR);}
    final LeaguePlus extra=new LeaguePlus(this);
    final DailyDesk daily=new DailyDesk(this);
    private final Rankings ranks=new Rankings(this);
    RankingQuery ranking(){return tab==TOP?ranks.query():null;}
    void statCode(String player,String code){
        dialog("Код статиста для "+player,"",0,"Скопировать",v->{
            minecraft.keyboardHandler.setClipboard(code);
            notice("Код скопирован. Передайте его лично игроку");
        });
        hintText="Одноразовый код действует сутки. Ввод в профиле PHL.";
    }
    private boolean confirmDiscard(Runnable leave){
        if(pen!=null && pen.dirty() || paintDesk!=null && paintDesk.dirty()){
            if(busy()){notice("Дождитесь сохранения");return true;}
            dialog("Закрыть рисунок без сохранения?","",0,"Закрыть",v->{pen=null;paintDesk=null;leave.run();});
            hintText="Нажмите «Отмена», чтобы продолжить рисовать.";
            return true;
        }
        if(!extra.locker || !extra.cases.editor.dirty())return false;
        if(busy()){notice("Дождитесь сохранения");return true;}
        dialog("Выйти из коллекции без сохранения?","",0,"Выйти",v->{
            extra.cases.editor.clear();
            leave.run();
        });
        hintText="Чтобы сохранить изменения, вернитесь в «Наклейки».";
        return true;
    }
    void page(int next){
        if(next==7){page(0);return;}
        if(next==tab && next==CASES && extra.locker)return;
        if(confirmDiscard(()->page(next)))return;
        closePalette();pen=null;paintDesk=null;extra.reset();extra.locker=next==CASES;
        if(next==MARKET)market.reset();
        if(next==3 || next==TOP || next==CASES || next==MARKET)refreshClubs();
        ranks.back();
        desk.close();workshop=false;sampleBoard=false;closeArena();gesturePage=false;
        exitPack();
        if(next!=tab || tab==STICK || tab==SOUND){direction=Integer.compare(row(next),row(tab));change=System.nanoTime();}
        soundTab=0;
        if(next==SOUND)arenaPage=true;
        tab=next;profileTab=0;page=0;focus=-1;quick=false;gameMode=0;
        if(tab==2)teams(match()==null || !match().active());
        if(tab==STICK){gearPage(2);refreshClubs();}
    }
    // EditBox owns Minecraft's SDL text-input session. Only the painting is custom.
    private final class Field extends net.minecraft.client.gui.components.EditBox {
        int anchor;
        double scroll;
        Field(String title,String value,int max){
            super(PhlScreen.this.minecraft.font,450,47,Component.literal(title));
            setMaxLength(max);setValue(value);moveCursorToEnd(false);setHighlightPos(0);
            setResponder(v->{inputError="";redraw=0;});
        }
        @Override public void setHighlightPos(int pos){
            super.setHighlightPos(pos);anchor=Math.clamp(pos,0,getValue().length());
        }
        @Override public void insertText(String text){
            if(limit==78)text=text.replaceAll("[\\r\\n\\t]+"," ");
            if(text.matches("(?s).*[\\p{Cntrl}§|].*")){
                inputError="Уберите недопустимые символы";return;
            }
            if(getValue().length()-getHighlighted().length()+text.length()>limit){
                inputError="Можно ввести до "+limit+" символов";return;
            }
            super.insertText(text);
        }
        String display(){return secret?"•".repeat(getValue().length()):getValue();}
        double offset(String text,int i){return PulseCanvas.rawWidth(text.substring(0,i),16,MEDIUM);}
        void paint(){
            var value=display();
            double a=offset(value,getCursorPosition()),b=offset(value,anchor);
            scroll=Math.clamp(scroll,a-423,Math.max(a,0));
            scroll=Math.clamp(scroll,0,Math.max(0,offset(value,value.length())-423));
            var clip=c.g.getClip();
            c.g.clipRect(285,250,430,43);
            double x=287-scroll;
            if(a!=b)c.box(x+Math.min(a,b),257,Math.abs(a-b),28,4,alpha(c.accent,62));
            c.rawText(value,x,271,16,MEDIUM,FG);
            c.rect(x+a,260,1.5,23,c.accent);
            c.g.setClip(clip);
        }
        void clickAt(double x,boolean twice){
            if(twice){moveCursorToEnd(false);setHighlightPos(0);return;}
            var text=display();
            double last=0;
            int pos=0;
            while(pos<text.length()){
                int next=text.offsetByCodePoints(pos,1);
                double end=offset(text,next);
                if(x+scroll<(last+end)*.5)break;
                last=end;pos=next;
            }
            moveCursorTo(pos,false);
        }
    }
    private void closeDialog(){
        if(field!=null){setFocused(null);field=null;}
        finding=false;callback=null;focus=-1;inputError="";hintText="";redraw=0;items.clear();
    }
    void dialog(String title,String initial,int max,String yes,Consumer<String> job){
        closeDialog();
        sheetSince=System.nanoTime();
        question=title;limit=max;allowEmpty=false;acceptText=yes;callback=job;secret=max==32;
        if(max>0){
            field=new Field(title,initial,max);
            setFocused(field);
        }
    }
    void chooseMvp(Match m,int id){
        dialog("Отдать голос за "+state.name(id)+"?","",0,"Проголосовать",s->command("mvp",""+id,m.id()));
        hintText="Один голос на матч. Изменить выбор нельзя.";
    }
    void editPenalty(Match m,Penalty p){
        dialog("Общий срок штрафа в секундах",""+p.seconds(),3,"Изменить",s->{
            if(!s.matches("[0-9]{1,3}") || Integer.parseInt(s)<1 || Integer.parseInt(s)>600){
                editPenalty(m,p);inputError="Введите число от 1 до 600";return;
            }
            command("reterm",p.player()+"|"+s,m.id());
        });
        hintText="Уже отбытое время зачтётся. Если срок прошёл, штраф снимется.";
    }
    void confirm(String text,Runnable job){dialog(text,"",0,"Подтвердить",z->job.run());}
    void submit(){
        var job=callback;
        if(job==null || !inputError.isEmpty())return;
        String answer=field==null?"":field.getValue().strip();
        if(limit>0 && answer.isEmpty() && !allowEmpty)return;
        closeDialog();job.accept(answer);
    }
    private record Jump(String title,int target,String aliases,Runnable after){}
    private boolean finding;
    private int chosen;
    private List<Jump> shortcuts=List.of();
    private List<Jump> hits=List.of();
    private void wallpaper(){
        boolean next=!PulseClient.settings.wallpaper;
        globalDisplay(v->v.wallpaper=next);
    }
    private void findAction(){
        if(callback!=null || quick)return;
        dialog("Найти действие","",36,"Перейти",ignore->{});
        finding=true;chosen=0;
        shortcuts=actions();
        filterActions("");
        field.setResponder(this::filterActions);
    }
    private List<Jump> actions(){
        var list=new ArrayList<Jump>();
        list.add(new Jump("Входящие автографы",STICK,"запросы ответить подписать",()->gearPage(3)));
        list.add(new Jump("Рисовать на клюшке",STICK,"рисунок кисть краска роспись ластик знак узор граффити",this::startPaint));
        list.add(new Jump("Пиксельный рисунок",STICK,"рисовать по клеткам пиксели кисть сетка",()->{startPaint();if(paintDesk!=null)paintDesk.mode(true);}));
        list.add(new Jump("Пиксельный автограф",STICK,"подпись по клеткам пиксели",()->{startPen(null);if(pen!=null)pen.mode(true);}));
        list.add(new Jump("Написать автограф",STICK,"мой автограф подпись от руки ручка подписать свой рисунок",()->startPen(null)));
        list.add(new Jump("Разместить наклейки",STICK,"стикеры 3d примерка движение",this::fitStickers));
        list.add(new Jump("Ставки",0,"прогноз поставить отменить победитель",this::bets));
        if(self()!=null && self().canAssign())list.add(new Jump("Авторы голов",4,"назначить статист голы stattrak",this::authors));
        list.add(new Jump("Счёт и таймер",0,"матч судья старт период время пауза",null));
        list.add(new Jump("Продать предмет",MARKET,"выставить лот рынок продажа",()->market.choose(1)));
        list.add(new Jump("Мои лоты",MARKET,"снять с продажи отменить рынок",()->market.choose(2)));
        list.add(new Jump("История сделок",MARKET,"покупки продажи обмен",()->market.choose(3)));
        list.add(new Jump("Подарить брелок",CASES,"коллекция подарок",()->extra.cases.showGifts()));
        list.add(new Jump("Улучшить наклейку",CASES,"обмен редкость",()->extra.cases.showUpgrade()));
        list.add(new Jump("Мои предметы",CASES,"инвентарь раскраски мои вещи",()->extra.cases.section(1)));
        list.add(new Jump("Открыть кейсы",CASES,"коллекция",()->extra.cases.section(0)));
        list.add(new Jump("Громкость",SOUND,"звук тише",()->sub(2)));
        list.add(new Jump("Попросить автограф",STICK,"подпись запрос ник",this::askPlayer));
        list.add(new Jump("Подписи игроков",STICK,"мои автографы подписи снять коллекция",()->gearPage(3)));
        list.add(new Jump("Цвет и модель клюшки",STICK,"оформление мастерская древко обмотка",null));
        list.add(new Jump("Номер и StatTrak",STICK,"статтрек статтрэк счетчик",()->gearPage(4)));
        list.add(new Jump("Выбрать брелок",STICK,"брелки",()->gearPage(1)));
        list.add(new Jump("Купить наклейки",STICK,"стикеры магазин",()->gearPage(0)));
        list.add(new Jump("Хват и бросок",STICK,"меч предмет",()->sub(1)));
        list.add(new Jump("Осмотр клюшки",STICK,"анимации трюки",()->sub(2)));
        list.add(new Jump("Сигналы арены",SOUND,"сирена старт свисток войс",null));
        list.add(new Jump("Реплики",SOUND,"колесо фраз",()->sub(1)));
        list.add(new Jump("Сравнение команд",2,"шансы на победу прогноз OVR Elo VS",extra::compareTeams));
        list.add(new Jump("Наборы клуба",2,"поддержка команд граффити бандлы значок логотип звуки",()->{teams(true);supporting=true;library=false;}));
        list.add(new Jump("Состав на матч",2,"игроки",()->teams(false)));
        list.add(new Jump("Стиль меню",-1,"ios классика классический вид оформление тема",this::switchAppearance));
        if(!classic())list.add(new Jump("Изменить фон меню",-1,"обои тема темные мир стекло",this::wallpaper));
        list.add(new Jump("Настройки CPS",-1,"счетчик панель цвет интерфейса анимации",this::openCps));
        for(int i=0;i<TABS.length;i++){
            if(TABS[i].isEmpty())continue;
            String words=switch(i){
                case 0->"матч табло судья таймер гол штраф новый создать";
                case 4->"матчи архив протокол результат mvp голосование";
                case MARKET->"рынок торговля купить продать обмен лот PHL";
                case 1->"камера шайбы карта льда поле тепловая";
                case 3->"койны монеты клан тег похвала профиль карточка карьера OVR";
                case 6->"разминка игры пинг понг шахматы";
                case 8->"интерфейс hud табло отображение скрыть обводка лодка шайба эффект при голе автоповтор";
                case DAILY->"задания награды получить заработать PHL койны монеты";
                case TOP->"рейтинг статистика";
                default->"";
            };
            list.add(new Jump(TABS[i],i,words,null));
        }
        return list;
    }
    private void filterActions(String value){
        inputError="";redraw=0;chosen=0;
        var query=value.strip().toLowerCase(Locale.ROOT).replace('ё','е');
        if(query.isEmpty()){
            var out=new ArrayList<Jump>();
            for(var title:prefs.favorites)shortcuts.stream().filter(e->e.title().equals(title)).findFirst().ifPresent(out::add);
            for(var action:shortcuts)if(!out.contains(action))out.add(action);
            hits=out;return;
        }
        var words=query.split("\\s+");
        hits=shortcuts.stream().filter(item->{
            String haystack=(LeagueText.show(item.title())+" "+LeagueText.show(item.aliases())+" "+item.title()+" "+item.aliases()+" "+(item.target()<0?"":TABS[item.target()])).toLowerCase(Locale.ROOT).replace('ё','е');
            for(String word:words)if(!haystack.contains(word))return false;
            return true;
        }).toList();
    }
    private void pin(Jump item){
        if(!prefs.favorites.remove(item.title())){
            if(prefs.favorites.size()>=3){inputError="Уже три избранных действия. Снимите одну звезду.";redraw=0;return;}
            prefs.favorites.add(item.title());
        }
        save();filterActions(field.getValue());
    }
    private boolean favorite(int n){
        if(n>=prefs.favorites.size())return true;
        var pick=actions().stream().filter(j->j.title().equals(prefs.favorites.get(n))).findFirst();
        if(pick.isPresent())go(pick.get());else notice("Пока недоступно");
        return true;
    }
    private void go(Jump item){
        closeDialog();
        if(item.target()<0){
            if(item.title().equals("Настройки CPS") && confirmDiscard(item.after()))return;
            item.after().run();return;
        }
        Runnable visit=()->{
            if(tab==CASES && item.target()==CASES)extra.cases.reset();
            page(item.target());
            if(item.after()!=null)item.after().run();
        };
        if(!confirmDiscard(visit))visit.run();
    }
    private void searchPanel(){
        items.clear();
        Crystal.sheet(c,206,51,588,484);
        c.text("Быстрые действия",235,91,23,BOLD,FG);
        btn("Закрыть",655,72,109,this::closeDialog);
        c.box(233,128,534,47,classic()?10:19,Crystal.WELL);
        c.border(233,128,534,47,classic()?10:19,alpha(c.accent,155));
        Crystal.magnifier(c,256,151,c.accent);
        var tf=c.g.getTransform();c.g.translate(-10,-120);field.paint();c.g.setTransform(tf);
        if(field.getValue().isBlank())c.text("Найти действие или раздел",281,151,16,MEDIUM,SUB);
        if(hits.isEmpty())c.text("Ничего не найдено. Попробуйте другое слово.",240,222,15,MEDIUM,SUB);
        for(int i=0;i<6 && i<hits.size();i++){
            int idx=Math.clamp(chosen-4,0,Math.max(0,hits.size()-6))+i;
            var item=hits.get(idx);
            int y=189+i*47;
            boolean over=hot(233,y,486,43,()->go(item));
            double f=motion.at("result"+i,over?1:0,0,140);
            if(chosen==idx || f>0)c.box(233,y,486,43,14,chosen==idx?alpha(c.raw,43):alpha(WHITE,(int)(25*f)));
            int id=item.target()<0?CPS_NAV:item.target();
            LeagueArt.badge(c,glyph(id),255,y+21,23,TINT[id]);
            c.fit(item.title(),279,y+22,252,16,SEMI,chosen==idx?c.accent:FG);
            int k=prefs.favorites.indexOf(item.title());
            String group=item.target()<0?"Интерфейс":item.title().equals(TABS[id])?"Раздел":TABS[id];
            c.fitRight(k<0?group:"Ctrl + "+(k+1),705,y+22,158,14,MEDIUM,k<0?SUB:c.accent);
            boolean star=hot(721,y,46,43,()->pin(item));
            double a=motion.at("star"+i,star?1:0,0,140);
            if(a>0)c.dot(744,y+21,18,alpha(WHITE,(int)(a*24)));
            Crystal.star(c,744,y+21,9+a*1.6,k>=0,k>=0?AMBER:Motion.tint(SUB,FG,a));
        }
        c.fit(inputError.isEmpty()?"Звезда закрепляет действие. Быстрые клавиши Ctrl + 1, 2, 3.":inputError,239,486,517,14,MEDIUM,inputError.isEmpty()?SOFT:AMBER);
        c.text("↑ ↓   Выбор      Enter   Открыть      Esc   Назад",239,510,13,MEDIUM,SUB);
        if(!hits.isEmpty())c.right((chosen+1)+" / "+hits.size(),760,510,13,MEDIUM,SUB);
    }
    void popup(){
        if(finding){searchPanel();return;}
        items.clear();
        if(classic()){
            c.box(0,0,W,H,24,0xba06090b);
            c.box(248,179,504,225,18,PANEL);
            c.border(248,179,504,225,18,EDGE);
        }else{
            Crystal.sheet(c,248,179,504,225);
        }
        c.fit(question,274,218,445,18,SEMI,FG);
        if(field!=null){
            c.box(274,248,450,47,10,FIELD);c.border(274,248,450,47,10,inputError.isEmpty()?c.accent:CORAL);
            field.paint();
            String hint=!hintText.isEmpty()?hintText:limit==16 && acceptText.equals("Добавить")?
                    "Можно без NotPulse. Койны получают профили PHL.":"Ctrl + V   Вставить        Enter   Принять";
            c.fit(inputError.isEmpty()?hint:inputError,275,312,449,13,MEDIUM,inputError.isEmpty()?SUB:CORAL);
        }else c.fit(hintText.isEmpty()?"Нажмите «Отмена», чтобы вернуться.":hintText,275,264,449,15,MEDIUM,SUB);
        btn("Отмена",441,342,112,this::closeDialog);
        action(acceptText,565,342,159,this::submit);
    }
    void offerPrice(Drop item){
        dialog("Цена за «"+item.name()+"» в PHL","",7,"Далее",value->{
            if(!value.matches("[1-9][0-9]{0,5}|1000000")){
                offerPrice(item);inputError="Введите целое число от 1 до 1 000 000";return;
            }
            dialog("Выставить за "+value+" PHL?","",0,"Выставить",v->command("sell",item.id()+"|"+value));
            hintText=item.serial()!=null?"После продажи старый номер перестанет действовать.":item.name()+"   ·   Снять с продажи можно в «Моих лотах».";
        });
        hintText="От 1 до 1 000 000 PHL. Вы получите всю сумму.";
    }
    void confirmOffer(Lot lot){
        if(lot.mine()){
            dialog("Снять «"+lot.item().name()+"» с продажи?","",0,"Снять",v->command("unsell",""+lot.id()));
            hintText="Предмет снова появится в «Моих вещах».";
        }else{
            dialog("Купить «"+lot.item().name()+"» за "+lot.price()+" PHL?","",0,"Купить",v->command("buyoffer",lot.id()+(lot.card()==null?"":"|"+lot.goals())));
            hintText=MarketDesk.whole(lot.item())?"Вы получите номер. Назовите так меч на наковальне.":"Продавец   "+lot.owner()+"     ·     Останется "+(self().coins()-lot.price())+" PHL";
        }
    }
    void giftName(int charm){
        String item=DESIGNS[1][charm];
        dialog("Кому подарить «"+item+"»?","",16,"Далее",name->{
            if(!name.matches("[A-Za-z0-9_]{1,16}") || name.equalsIgnoreCase(self().name())){
                giftName(charm);inputError="Введите ник другого игрока";return;
            }
            String ticket=UUID.randomUUID().toString().replace("-","");
            dialog("Передать «"+item+"» игроку "+name+"?","",0,"Подарить",
                z->command("gift",charm+"|"+name+"|"+ticket));
            hintText="Брелок уйдёт из вашей коллекции. Отменить нельзя.";
        });
        hintText="Укажите ник игрока с профилем PHL. Он может быть офлайн.";
    }
    void claim(){
        dialog("Одноразовый код для "+minecraft.getUser().getName(),"",32,"Применить",str->{
            if(!prefs.join)join();
            command("claim",str);
        });
    }
    private static int glyph(int id){
        return switch(id){case CPS_NAV->12;case DAILY->13;case MARKET->14;default->id;};
    }
    private static String railTitle(int id){return id==MARKET?"Торговля":TABS[id];}
    private static int row(int section){
        int[] tabs=NAV, rows=classic()?CLASSIC_ROWS:ROWS;
        for(int i=0;i<tabs.length;i++)if(tabs[i]==section)return rows[i];
        return classic()?497:542;
    }
    private void sub(int n){
        if(tab==3){profileTab=n;focus=-1;redraw=0;return;}
        if(tab==CASES){
            direction=Integer.compare(n,extra.cases.section);
            if(direction!=0)change=System.nanoTime();
            extra.cases.section(n);redraw=0;return;
        }
        int prev=tab==TOP?ranks.position:tab==STICK?(workshop?0:gesturePage?2:1):soundTab;
        if(tab==STICK && n==0 && workshop){gearPage(2);return;}
        if(n==prev)return;
        if(tab==TOP){ranks.select(n);direction=Integer.compare(n,prev);change=System.nanoTime();redraw=0;focus=-1;return;}
        if(tab==SOUND){
            closeArena();soundTab=n;arenaPage=n==0;
        }else{
            closePalette();gesturePage=n==2;
            if(n==0)gearPage(2);else workshop=false;
        }
        focus=-1;redraw=0;direction=Integer.compare(n,prev);change=System.nanoTime();
    }
    private void segments(String[] labels,int active){
        int x=tab==TOP?404:391,step=tab==TOP?117:122;
        if(classic()){
            c.box(x,19,step*labels.length,43,12,LeagueArt.RECESS);
        }else{
            c.box(x,19,step*labels.length,43,22,Crystal.WELL);
        }
        double slide=motion.at("sub."+tab,active,215);
        if(classic()){
            c.box(x+3+step*slide,22,step-6,37,9,alpha(c.raw,45));
            c.border(x+3+step*slide,22,step-6,37,9,alpha(c.accent,54));
        }else{
            Crystal.choice(c,x+3+step*slide,22,step-6,37);
        }
        for(int i=0;i<labels.length;i++){
            int n=i,l=x+i*step;
            boolean over=hot(l,19,step,43,()->sub(n));tip(HelpBubble.phl(labels[i]));
            if(classic()){
                c.center(labels[i],l+step/2.,41,15,SEMI,i==active?c.accent:over?FG:SUB);
            }else{
                double heat=motion.at("seg"+i,over?1:0,0,145);
                if(i!=active && heat>.01)c.box(l+3,22,step-6,37,19,alpha(WHITE,(int)(23*heat)));
                c.center(labels[i],l+step/2.,41,15,SEMI,i==active?FG:Motion.tint(SUB,FG,heat));
            }
        }
    }
    private void openCps(){
        if(parent instanceof PulseScreen)onClose();
        else minecraft.gui.setScreen(new PulseScreen(this));
    }
    private void sectionTitle(String label,int y){
        c.text(label,30,y,13,SEMI,SUB);
        double start=40+PulseCanvas.width(label,13,SEMI);
        c.rect(start,y,189-start,1,HAIR);
    }
    private void classicRail(){
        c.icon("pulse",37,37,30,c.accent);
        c.text("NotPulse",61,37,21,BOLD,FG);
        c.text("PHL",157,38,13,BOLD,c.accent);
        c.rect(23,237,156,1,HAIR);
        c.rect(23,361,156,1,HAIR);
        c.rect(23,461,156,1,HAIR);
        double pos=motion.at("nav",row(tab),212);
        if(tab!=3){
            c.box(13,pos-14,176,28,10,alpha(c.raw,38));
            c.box(13,pos-9,3,18,1.5,c.accent);
        }
        for(int i=0;i<NAV.length;i++){
            int id=NAV[i],y=CLASSIC_ROWS[i];
            boolean over=hot(13,y-14.5,176,29,()->page(id));
            tip(HelpBubble.phl(TABS[id]));
            double f=motion.at("rail."+id,over?1:0,0,135);
            if(f>0)c.box(13,y-14.5,176,29,10,alpha(WHITE,(int)(f*18)));
            int color=id==tab?c.accent:Motion.tint(LeagueArt.MUTED,FG,f);
            if(id==CASES){
                c.border(29,y-6,13,15,2,color);c.rect(32,y-9,11,1,color);
                c.rect(44,y-8,1,13,color);c.dot(35.5,y+1.5,2.4,color);
            }else LeagueArt.glyph(c,id==TOP?11:glyph(id),36+f*1.5,y,color);
            c.fit(railTitle(id),55+f*1.5,y,id==DAILY||id==4?113:128,16,id==tab?BOLD:MEDIUM,color);
            if(state!=null && (id==DAILY && state.daily()!=null && state.daily().ready()>0 || id==STICK && state.ink().stream().anyMatch(Ink::incoming) ||
                id==4 && state.history().stream().anyMatch(v->v.ballot()!=null && v.ballot().eligible()
                        && v.ballot().mine()==0 && now()<v.ballot().until())))c.dot(173,y,3.8,AMBER);
        }
        var me=self();
        boolean profile=hot(13,470,176,54,()->page(3));
        tip(HelpBubble.phl("Профиль"));
        profileFrame(13,470,176,54,11,profile || tab==3);
        c.dot(36,497,16,alpha(c.raw,24));
        LeagueArt.glyph(c,3,36,497,c.accent);
        c.fit(me==null?"Профиль":me.name(),60,486,124,15,SEMI,FG);
        if(me==null)c.text("Войти в PHL",60,507,13,MEDIUM,SUB);
        else {
            if(me.stats())c.fit(me.ref()?"Судья":LeagueText.english()?"Stats":"Статист",60,507,54,13,MEDIUM,c.accent);
            int x=me.stats()?118:60;
            c.icon("coin",x+5,507,13,AMBER);
            c.fit(""+me.coins()+(me.stats()?"":" PHL"),x+16,507,169-x,13,SEMI,SOFT);
        }
        btn("Настройки CPS",16,532,171,()->{
            if(confirmDiscard(this::openCps))return;
            openCps();
        });
    }
    private void iosRail(){
        c.icon("pulse",39,33,26,c.accent);
        c.text("NotPulse",61,33,20,BOLD,FG);
        c.text("PHL",157,34,13,BOLD,c.accent);
        sectionTitle("Лига",59);c.rect(28,245,164,1,HAIR);c.rect(28,369,164,1,HAIR);
        double pos=motion.at("nav",row(tab),232);
        if(tab!=3){
            double stretch=Math.min(9,Math.abs(row(tab)-pos)*.13);
            Crystal.gradient(c,17,pos-14-stretch*.5,187,28+stretch,16,alpha(c.raw,59),alpha(c.raw,29));
            c.border(17,pos-14-stretch*.5,187,28+stretch,16,alpha(c.accent,54));
        }
        for(int i=0;i<=NAV.length;i++){
            boolean cps=i==NAV.length;
            int id=cps?CPS_NAV:NAV[i],y=cps?479:ROWS[i];
            String label=cps?"Настройки CPS":railTitle(id);
            boolean over=hot(17,y-14.5,187,29,()->{
                if(!cps)page(id);
                else if(!confirmDiscard(this::openCps))openCps();
            });
            tip(HelpBubble.phl(cps?"Настройки CPS":label));
            double f=motion.at("rail."+id,over?1:0,0,over?130:200);
            double move=PulseClient.settings.motion?f:0;
            if(f>0)c.box(17,y-14.5,187,29,16,alpha(WHITE,(int)(f*22)));
            double pull=move*Math.clamp((my-y)*.12,-1,1);
            LeagueArt.badge(c,glyph(id),37+move*1.5,y+pull,22+move*2,TINT[id]);
            c.fit(label,57+move*2,y,cps||id==DAILY||id==4?123:134,15,id==tab?BOLD:MEDIUM,id==tab?FG:Motion.tint(SOFT,WHITE,f));
            if(cps)c.icon("arrow",184+move*2,y,14,SUB);
            if(state!=null && (id==DAILY && state.daily()!=null && state.daily().ready()>0 || id==STICK && state.ink().stream().anyMatch(Ink::incoming) ||
                id==4 && state.history().stream().anyMatch(v->v.ballot()!=null && v.ballot().eligible()
                        && v.ballot().mine()==0 && now()<v.ballot().until())))c.dot(187,y,3.8,AMBER);
        }
        c.rect(28,509,164,1,HAIR);
        var me=self();
        boolean profile=hot(17,516,187,53,()->page(3));
        tip(HelpBubble.phl("Профиль"));
        double glow=motion.at("profile",profile || tab==3?1:0,0,150);
        profileFrame(17,516,187,53,17,profile || tab==3);
        if(glow>0)c.box(17,516,187,53,17,alpha(c.raw,(int)(glow*28)));
        c.dot(42,542,17,alpha(c.accent,35));
        if(me==null || me.name().isBlank())LeagueArt.glyph(c,3,42,542,c.accent);
        else c.center(me.name().substring(0,1).toUpperCase(Locale.ROOT),42,542,17,BOLD,c.accent);
        c.dot(54,554,5.5,0xff0f1b28);c.dot(54,554,3.7,live()?c.accent:AMBER);
        c.fit(me==null?"Профиль":me.name(),68,532,125,15,SEMI,FG);
        if(me==null)c.text("Войти в PHL",68,552,13,MEDIUM,SUB);
        else {
            if(me.stats())c.fit(me.ref()?"Судья":LeagueText.english()?"Stats":"Статист",68,552,53,13,MEDIUM,c.accent);
            int x=me.stats()?125:68;
            c.icon("coin",x+5,552,13,AMBER);
            c.fit(""+me.coins()+(me.stats()?"":" PHL"),x+16,552,178-x,13,SEMI,SOFT);
        }
    }
    private void switchAppearance(){
        boolean ios=classic();
        globalDisplay(v->v.iosMenu=ios);
        focus=-1;
        redraw=0;
    }
    void nav(){
        LeagueArt.surface(c);
        if(classic())classicRail();else iosRail();
        var me=self();
        if(!extra.name.isEmpty()){
            btn("‹   Назад",L,22,121,extra::back);
            c.text("Карточка игрока",375,41,23,BOLD,FG);
        }else if(extra.compare){
            btn(extra.bets?"‹   К ставкам":"‹   Назад",L,22,141,extra::back);
            c.text("Сравнение команд",396,41,23,BOLD,FG);
        }else c.fit(TABS[tab],L,41,tab==STICK||tab==TOP||tab==CASES||tab==SOUND||tab==2?154:320,25,BOLD,FG);
        if(!extra.overlay()){
        if(tab==0 || tab==4)desk.header(tab==0);
        if(tab==0){
            btn("Ставки",336,22,100,this::bets);
            if(match()!=null && match().id()>0)btn("События",446,22,113,()->extra.show(match()));
        }
        if(tab==CASES)segments(new String[]{"Кейсы","Мои вещи","Наклейки"},extra.cases.section);
        if(tab==2 && me!=null)teamTabs();
        if(tab==3 && me!=null)segments(new String[]{"Карьера","Управление","Матчи"},profileTab);
        if(tab==TOP && self()!=null)segments(Rankings.ROLES,ranks.position);
        if(tab==STICK && paintDesk!=null)PixelBrush.modes(this,c,paintDesk.pixel(),paintDesk::mode,false);
        if(tab==STICK && pen!=null && palette==null)PixelBrush.modes(this,c,pen.pixel(),pen::mode,true);
        if(tab==STICK && pen==null && paintDesk==null){
            if(inFit())btn("‹   К оформлению",413,22,179,this::closeFit);
            else segments(GEAR_TABS,workshop?0:gesturePage?2:1);
        }
        if(tab==SOUND)segments(SOUND_TABS,soundTab);
        }
        boolean appearance=hot(766,21,39,39,this::switchAppearance);
        tip(HelpBubble.phl("Стиль меню"));
        Crystal.appearance(c,785,41,heat("appearance",appearance),!classic());
        if(classic()){
            c.dot(814,41,3,live()?c.accent:AMBER);
            boolean search=hot(824,22,106,38,this::findAction);
            tip(HelpBubble.phl("Поиск"));
            LeagueArt.button(c,824,22,106,FG,false,true,heat("search",search));
            Crystal.magnifier(c,845,41,SOFT);
            c.text("Поиск",863,41,15,SEMI,FG);
        }else{
            boolean wall=hot(812,21,39,39,this::wallpaper);
            tip(PulseClient.settings.wallpaper?"Фон меню. Вернуть размытый игровой мир.":"Фон меню. Включить тёмные обои вместо игрового мира.");
            double lighting=heat("wall",wall);
            c.dot(831,41,19,alpha(WHITE,(int)(20+lighting*28)));
            c.icon(PulseClient.settings.wallpaper?"moon":"sun",831,41,18+lighting*2,PulseClient.settings.wallpaper?c.accent:FG);
            boolean search=hot(858,21,73,39,this::findAction);
            tip(HelpBubble.phl("Поиск"));
            c.box(858,21,73,39,20,alpha(WHITE,(int)(20+heat("search",search)*26)));
            Crystal.magnifier(c,875,40,FG);c.text("Ctrl K",890,41,12,SEMI,FG);
        }
        boolean close=hot(938,21,38,38,this::onClose);
        tip("Закрыть меню PHL. Клавиша Esc возвращает на шаг назад.");
        if(classic()){
            if(close)c.box(938,21,38,38,11,HAIR);
            c.icon("close",957,40,20,close?FG:SUB);
        }else{
            double cf=motion.at("close",close?1:0,0,140);
            c.dot(957,40,19,Motion.tint(0x15ffffff,0x55ff776e,cf));
            c.icon("close",957,40,19+cf*2,FG);
        }
        rule(76);rule(525);
    }
    void footer(){
        if(tab==2 && !supporting && !library && !extra.overlay() && match()!=null && match().active()){
            boolean ready=match().teams().stream().noneMatch(List::isEmpty);
            if(ready && self()!=null && self().id()==match().ref() && match().phase().equals("announced"))
                action("К матчу",801,536,169,()->page(0));
            else btn("К матчу",801,536,169,()->page(0));
            tip("Открыть табло. Время пойдёт только после пуска таймера судьёй.");
        }
        String note=message();
        if(!extra.name.isEmpty() || tab==3 && profileTab==0 && self()!=null){
            if(note.isEmpty() || note.equals("Готово"))PlayerCard.legend(c,state==null?null:state.profile());
            else c.fit(note,L,555,719,15,MEDIUM,SOFT);
            return;
        }
        if(extra.compare){
            if(note.isEmpty() || note.equals("Готово"))note=extra.comparison.hint();
            c.fit(note,L,555,730,15,MEDIUM,SOFT);
            return;
        }
        if(note.isEmpty())note=busy()?"Ждём ответ лиги…":switch(tab){
            case 0->state!=null && state.tips()!=null && state.tips().enabled()?label(tipPlayer)+"   Типнуть игрока    ·    Осталось "+state.tips().left()+" / 3":label(open)+"   Меню лиги      Esc   Назад";
            case 1->label(camera)+"   Камера шайбы      ·      Нажмите на игрока, чтобы увидеть его карту";
            case 2->supporting?"Один набор за раз. Менять купленные наборы можно бесплатно.":library?"Сохранённые команды видны всей лиге":"Состав действует только на этот матч";
            case SOUND->soundTab==0?"Прослушивание слышно только вам":soundTab==1?label(voice)+"   Колесо реплик":"Громкость на этом устройстве";
            case STICK->palette!=null?"Полоса меняет оттенок, поле — насыщенность и яркость. Esc отменяет цвет.":pen!=null && pen.pixel()?"ЛКМ рисует, ПКМ стирает. Плавный автограф хранится отдельно.":paintDesk!=null && paintDesk.pixel()?"ЛКМ рисует, ПКМ стирает только клетки. Оба слоя сохраняются вместе.":paintDesk!=null?"ЛКМ рисует, ПКМ стирает. Рисунок появится с двух сторон под наклейками.":pen!=null?"Используйте игровой росчерк. Подпись на клюшке видят другие игроки.":inFit()?extra.cases.hint():needsRack()?"У двух предметов с одинаковым номером общий счётчик":gesturePage?"Удар или смена предмета прервут осмотр":workshop?"Нажмите на деталь клюшки, чтобы изменить её":label(look)+"   Осмотр      ·      Хват сохраняется сразу";
            case DAILY->"Заберите награды до полуночи по Москве. Автора гола указывает статист.";
            case MARKET->market.hint();
            case CASES->extra.cases.hint();
            case TOP->extra.overlay()?"Esc   Назад":ranks.hint();
            case 8->"Изменения сохраняются сразу на этом устройстве";
            default->label(open)+"   Меню лиги      Esc   Назад";};
        if(extra.authors || extra.bets){
            if(message().isEmpty())note=extra.authors?"Исправления доступны во время матча и ещё 24 часа после финала.":"При отмене матча ставка возвращается на баланс.";
        }else if((tab==0 || tab==4) && self()!=null && self().canAssign() && !extra.overlay()){
            action("Авторы голов",780,536,190,this::authors);
            if(message().isEmpty())note="Выберите гол и укажите автора из состава забившей команды.";
            c.fit(note,L,555,532,14,MEDIUM,message().isEmpty()?SUB:c.accent);return;
        }else if((tab==0 || tab==4 || tab==6) && message().isEmpty() && !busy() && prefs.join && !extra.overlay() && !prefs.favorites.isEmpty()){
            for(int i=0;i<prefs.favorites.size();i++){
                int n=i,x=L+247*i;
                boolean hover=hot(x,535,238,40,()->favorite(n));
                String title=prefs.favorites.get(i);
                tip("Открыть «"+title+"». Изменить избранное можно в поиске.");
                double heat=heat("favorite"+i,hover);
                if(heat>0)c.box(x,535,238,40,17,alpha(WHITE,(int)(heat*21)));
                c.box(x+3,542,54,26,8,alpha(WHITE,25));
                c.center("Ctrl "+(i+1),x+30,555,13,SEMI,SOFT);
                c.fit(title,x+66,555,169,14,SEMI,hover?c.accent:FG);
            }
            return;
        }
        c.fit(note,L,555,tab==3?433:(tab==MARKET || tab==CASES || tab==STICK || tab==DAILY) && prefs.join?734:568,14,MEDIUM,message().isEmpty()?SUB:c.accent);
        if(tab==3 && state!=null || !prefs.join && tab!=0 && tab!=3 && tab!=2 && tab!=4){
            if(tab==3)btn("Ввести код",692,536,129,this::claim);
            if(prefs.join || state!=null || tab!=2 && tab!=4)btn(prefs.join?"Выйти из PHL":"Войти в PHL",833,536,137,this::connect);
        }
    }
    void connect(){
        if(prefs.join){
            if(live() && match().active() && match().ref()==state.me())
                confirm("Выйти из PHL и остановить матч?",Phl::join);
            else join();
            return;
        }
        confirm("Передать лиге ник и UUID для профиля и табло?",Phl::join);
    }
    private void welcome(String title,String first,String second){
        c.text(title,L,150,26,BOLD,FG);
        c.fit(first,L,203,400,16,MEDIUM,SOFT);
        c.fit(second,L,231,400,16,MEDIUM,SOFT);
        if(classic()){
            LeagueArt.rink(c,666,117,302,165,c.accent);
            c.center("53 × 29 блоков",817,306,14,MEDIUM,SUB);
        }else{
            boolean over=hot(640,94,330,236,()->page(1));
            tip("Открыть тепловую карту и настройки поля.");
            boolean active=over && PulseClient.settings.motion && callback==null;
            double u=motion.at("ice.x",active?Math.clamp((mx-810)/130.,-1.,1.):0,0,190);
            double v=motion.at("ice.y",active?Math.clamp((my-200)/73.,-1.,1.):0,0,190);
            LeagueArt.iceBoard(c,u,v,motion.at("ice.hover",active?1:0,0,205));
            c.center(over?"Тепловая карта":"Карта  53 × 29",810,316,14,SEMI,over?c.accent:SUB);
            c.icon("arrow",over?899:876,316,13,over?c.accent:SUB);
        }
        rule(347);
    }
    private void beforeGame(){
        c.text("Перед игрой",L,388,18,SEMI,FG);
        String[] names={"Карта льда","Клюшка","Мини-игры"};
        int[] tabs={1,9,6};
        for(int i=0;i<3;i++){
            int n=tabs[i],x=L+251*i;
            boolean over=hot(x,417,235,65,()->page(n));
            if(classic()){
                c.box(x,417,235,65,13,alpha(c.raw,over?37:16));
                LeagueArt.glyph(c,n,x+25,449,c.accent);
            }else{
                double heat=heat("before."+n,over);
                c.box(x,417,235,65,17,alpha(WHITE,(int)(14+heat*22)));
                LeagueArt.badge(c,n,x+25,449,26+heat*2,TINT[n]);
            }
            c.text(names[i],x+50,449,16,SEMI,FG);
            c.icon("arrow",classic()?x+211:x+209+heat("before."+n,over)*4,449,15,over?c.accent:SUB);
        }
    }
    void intro(){
        boolean code=Phl.needsCode();
        if(code){
            welcome("Нужен код доступа","Введите приглашение судьи или код","для восстановления профиля.");
            action("Ввести код",L,275,166,this::claim);
        }else if(!prefs.join){
            welcome("Хоккейная лига PHL","При входе лига получит ваш ник и UUID.","История перемещений останется у вас.");
            action("Войти в PHL",L,275,166,Phl::join);
            btn("У меня есть код",412,275,178,this::claim);
        }else{
            welcome("Подключаемся к лиге","Если соединение не установится,","проверьте интернет и повторите вход.");
            btn("Повторить вход",L,275,180,Phl::retry);
        }
        beforeGame();
    }
    void announce(boolean instant){
        dialog("Хозяева · название команды","Хозяева",18,"Далее",a->
          dialog("Гости · название команды","Гости",18,instant?"Создать":"Далее",b->{
            if(instant)command("announce",a+"|"+b+"|0");
            else dialog("До начала матча, минут","240",5,"Объявить",v->{
                if(!v.matches("[0-9]{1,5}")){notice("Укажите минуты числом");return;}
                command("announce",a+"|"+b+"|"+v);
            });
          }));
    }
    void newGame(int y){
        action("Из списка команд",L,y,159,this::libraryPage);
        btn("Ввести ники",403,y,138,()->announce(true));
        btn("Запланировать",552,y,180,()->announce(false));
    }
    void bets(){page(0);extra.bets=true;refreshClubs();}
    void authors(){page(4);extra.authors=true;refreshClubs();}
    void matchPage(){
        var m=match();var me=self();
        if(me==null){intro();return;}
        if(!live()){title("Нет связи с лигой",156);hint("Таймер появится после подключения.",203);btn("Повторить",L,252,174,Phl::retry);return;}
        if(m.id()==0){
            if(me.ref()){
                welcome("Новый матч","Выберите две команды или введите названия.","Таймер и свисток включаются отдельно.");
                action("Выбрать команды",L,275,183,this::libraryPage);
                btn("Ввести вручную",428,275,173,()->announce(true));
                if(classic()){
                    c.text("Расписание",L,392,19,SEMI,FG);
                    c.text("Три периода по 7 минут",L,435,16,MEDIUM,SUB);
                    btn("Запланировать матч",731,400,239,()->announce(false));
                }else{
                    c.icon("clock",L+19,417,31,c.accent);
                    c.text("Матч на другое время",L+54,402,19,SEMI,FG);
                    c.text("Укажите команды и время до старта",L+54,433,15,MEDIUM,SUB);
                    btn("Запланировать матч",731,398,239,()->announce(false));
                }
            }else{
                welcome("Ждём начала матча","Вы уже в лиге. Судья добавит вас в состав.","Игра длится три периода по 7 минут.");
                btn("Команды лиги",L,275,180,this::libraryPage);
                beforeGame();
            }
            return;
        }
        boolean judge=me.ref() && me.id()==m.ref(),scored=m.scored(me);
        double t=now();
        String p=m.phase();
        boolean announced=p.equals("announced");
        c.dot(L+5,107,4,p.equals("play")?c.accent:AMBER);
        c.fit("Матч № "+m.id()+"    ·    "+m.status(t),L+19,107,418,16,SEMI,FG);
        if(judge && inWorld() && m.active()){
            c.fitRight(scoreboard.status(),R,107,280,15,SEMI,scoreboard.status().endsWith("эфире")?c.accent:AMBER);
            if(mx>691 && my>=90 && my<128){
                help.target(691,91,279,36,mx);
                help.offer("На внешнее табло уходят время и до четырёх штрафов. Если оно недоступно, судить матч можно.");
            }
        }else c.fitRight("Судья   "+state.name(m.ref()),R,107,280,15,MEDIUM,SUB);
        if(classic()){
            c.box(L,135,R-L,141,18,LeagueArt.RECESS);
        }else{
            Crystal.gradient(c,L,135,R-L,141,22,0x8410293e,0xb7040a16);
        }
        var clip=c.g.getClip();
        c.g.clip(rounded(L,135,R-L,141,18));
        LeagueArt.rink(c,L+6,7,R-L-12,397,alpha(WHITE,33));
        for(int i=0;i<2;i++){
            int mid=i==0?355:847,color=i==0?A:B;
            c.g.setPaint(new java.awt.GradientPaint(i==0?L:R,174,color(alpha(color,52)),mid+(i==0?107:-107),174,color(alpha(color,0))));
            c.g.fillRect(i==0?L:724,135,246,141);
            c.box(mid-23,135,46,3,1.5,color);
            if(scored)c.center(""+m.score()[i],mid,189,53,BOLD,color);
            String team=m.team(i);
            c.center(team,mid,scored?242:189,Math.clamp((int)(4660/Math.max(1,PulseCanvas.width(team,22,BOLD))),13,22),BOLD,scored?FG:color);
            if(!scored)c.center(m.side(me.id())==i?"Ваша команда":i==0?"Хозяева":"Гости",mid,224,15,MEDIUM,SUB);
        }
        c.g.setClip(clip);
        c.center(duration(m.remaining(t)),601,189,55,BOLD,FG);
        c.center(m.stage(),601,240,16,SEMI,SUB);
        for(int n=0;n<3;n++)c.box(545+39*n,266,34,3,1.5,n<m.period()?c.accent:HAIR);
        if(!m.active()){
            title(m.earned()>0?"Победа!  +"+m.earned()+" PHL-койнов":m.note(),328);
            if(me.ref())newGame(373);
            else action("Мой профиль",L,373,182,()->page(3));
            btn("История",796,373,174,()->page(4));
            if(m.ballot()!=null)desk.invite(m,L,445,354);
            else if(m.earned()>0)hint("Награда уже на балансе. Выберите звуковой набор в разделе «Звук».",460);
            return;
        }
        boolean ready=!m.teams().get(0).isEmpty() && !m.teams().get(1).isEmpty();
        if(!inWorld()){
            title("Сейчас вы в главном меню",329);
            hint("Войдите на игровой сервер для участия в матче, судейства и записи перемещений.",371);
            btn("Посмотреть составы",L,411,222,()->page(2));return;
        }
        if(extra.special(c,m,judge))return;
        if(judge){
            if(p.equals("pause") && m.redoBonus())btn("Вернуть буллит",722,307,248,()->command("unshot",""));
            if(p.equals("play")){
                action("Пауза",L,307,166,()->command("pause",""));
                for(int i=0;i<2;i++){
                    int n=i;button("+ Гол  ·  "+m.team(i),410+i*285,307,273,3+i,()->command("goal",""+n));
                }
            }else if(announced){
                if(ready && t>=Math.max(m.late(),m.start())){
                    action("Подготовить матч",L,307,179,()->command("prepare",""));
                    btn("Составы",423,307,138,()->page(2));
                }else action("Добавить игроков",L,307,187,()->page(2));
                if(m.late()==0)btn("Опоздание +7 мин",742,307,228,()->confirm("Запустить 7 минут с момента уведомления?",()->command("late","")));
            }else{
                if(p.equals("review"))action("Утвердить счёт",L,307,194,()->confirm("Утвердить итог и начислить награды?",()->command("finish","")));
                else if(m.readyClock()){
                    action("Пуск таймера   "+label(timer),L,307,194,()->command("play",""));
                    if(!"otwait".equals(m.prepared()))btn("Отменить подготовку",438,307,219,()->command("unprepare",""));
                    c.fitRight("Время остановлено",R,326,281,15,SEMI,AMBER);
                }else action(p.equals("break")?"Подготовить период":m.timerAction(t),L,307,194,()->command(m.timerCommand(),""));
                if(!m.readyClock())for(int i=0;i<2;i++){
                    int n=i;
                    if(m.score()[i]>0 && (m.period()<4 || m.score()[i]>m.score()[1-i]))button("− Гол  ·  "+m.team(i),438+i*271,307,260,3+i,()->command("undo",""+n));
                }
            }
            int period=p.equals("break")?m.period()+1:m.period();
            String organ=period==2?"second":period==3?"third":"first";
            btn(period==2?"Рёв трибун":period==3?"Аплодисменты":"Выход на лёд",L,358,201,()->signal(organ));
            btn("Сирена",446,358,139,()->signal("horn"));
            btn("Свисток   "+label(whistle),596,358,154,Phl::signal);
            button("Остановить звук",761,358,209,2,()->signal("stop"));
            btn("Все сигналы",622,465,168,()->{page(SOUND);sub(0);});
            button("Аннулировать",804,465,166,2,()->confirm("Аннулировать матч без наград?",()->command("cancel","")));
        }else if(me.ref() && m.side(me.id())<0 && (state.player(m.ref())==null || !state.player(m.ref()).online())){
            action("Принять судейство",L,307,210,()->command("take",""));
        }else{
            int side=m.side(me.id());
            title(side<0?"Зритель":(m.captain(me.id())?"Капитан  ·  ":"Игрок  ·  ")+m.team(side),323);
            btn("Составы",824,304,146,()->page(2));
            if(m.captain(me.id()) && announced){
                var yes=m.votes();
                String title="Согласовать отмену"+"  "+yes.size()+"/2";
                if(!yes.contains(side))btn(title,544,304,262,()->confirm(title,()->command("cancelvote","")));
                else c.fitRight("Ждём второго капитана",792,323,236,14,SEMI,AMBER);
            }
            hint(announced?"Начало   "+stamp(m.start())+"     •     Раскатка   "+stamp(m.start()-1800):
                    "Таймер общий для всех. Счёт доступен судьям.",377);
        }
        if(m.period()==4 && m.advantages()!=null && !m.advantages().isEmpty()){
            c.fit(state.benchLine(t),L,413,462,16,SEMI,AMBER);
            if(judge && p.equals("goal") && m.advantages().stream().anyMatch(a->a.team()==m.goalSide() && a.left()<=0))
                btn("Отменить гол · буллит 14.2",701,395,269,()->confirm("Снять гол и дать сопернику буллит?",()->command("extra","")));
        }else if(judge && announced)hint(!ready?"Добавьте игроков с обеих сторон.":t<Math.max(m.late(),m.start())?"Начало   "+stamp(Math.max(m.late(),m.start())):"Подготовка оставит на часах 07:00. Таймер запускается отдельно.",420);
        else hint("В составах     •     Хозяева   "+m.teams().get(0).size()+"     /     Гости   "+m.teams().get(1).size()+
                (m.rink()==null?"       •       Карта не задана":"       •       Карта 53 × 29"),413);
        btn(prefs.board?"Скрыть табло":"Показать табло",L,465,177,()->{prefs.board=!prefs.board;save();});
        btn(m.rink()==null && judge?"Задать центр":"Карта льда",422,465,177,()->page(1));
    }
    String stamp(double s){
        return java.time.Instant.ofEpochSecond((long)s).atZone(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM   HH:mm"));
    }
    void circle(int x,int y,int r,int col){
        c.pen(1.7,col);c.g.draw(new Ellipse2D.Double(x-r,y-r,2*r,2*r));
    }
    private void placeRink(boolean share){
        if(!share){center(minecraft);return;}
        var p=minecraft.player;
        var axis=p.getDirection().getAxis()==net.minecraft.core.Direction.Axis.Z?"Z":"X";
        String pos=p.getBlockX()+"|"+p.getBlockY()+"|"+p.getBlockZ()+"|"+axis+"|"+minecraft.level.dimension().identifier();
        var id=match().id();
        confirm("Задать центр карты для всех?",()->{
            if(match()!=null && match().id()==id)command("rink",pos);
        });
        hintText="Центр под ногами. Длинная сторона вдоль взгляда.";
    }
    void ice(){
        if(!inWorld()){
            welcome("Карта 53 × 29","Войдите на арену в Minecraft.","Во время матча карта судьи загрузится автоматически.");
            return;
        }
        var game=match();
        boolean shared=live() && game!=null && game.active();
        boolean judge=shared && self()!=null && self().ref() && game.ref()==self().id();
        boolean canPlace=!shared || judge && Set.of("announced","pause","break").contains(game.phase());
        boolean set=recording && dim.equals(minecraft.level.dimension().identifier().toString()) &&
                (!shared || sameRink(game.rink()));
        if(!set){
            welcome("Тепловая карта",canPlace?"Встаньте на центральный блок льда.":shared && game.rink()!=null?"Перейдите в измерение матча.":"Судья ещё не задал центр карты.",
                    canPlace?"Посмотрите на ворота и нажмите кнопку ниже.":judge?"Задать центр можно во время паузы.":"Карта загрузится после настройки судьёй.");
            if(canPlace)action(shared?"Задать центр для всех":"Задать центр у себя",L,280,258,()->placeRink(shared));
            if(!shared)hint("Сейчас карту видите только вы. В матче центр задаёт судья.",370);
            return;
        }
        List<UUID> list=new ArrayList<>(names.keySet());
        var own=minecraft.player.getUUID();
        for(var player:minecraft.level.players()){
            if(!player.isSpectator() && Math.abs(player.getBlockY()-centerY)<=3 &&
                    IceMap.cell(player.getBlockX()-centerX,player.getBlockZ()-centerZ,alongZ)>=0 &&
                    !list.contains(player.getUUID()))list.add(player.getUUID());
        }
        if(list.isEmpty())list.add(own);
        if(!list.contains(view))view=list.contains(own)?own:list.getFirst();
        var data=maps.getOrDefault(view,blank);
        var selected=minecraft.level.getPlayerByUUID(view);
        String name=selected==null?names.getOrDefault(view,"—"):selected.getGameProfile().name();
        c.fit(name,L,111,205,19,SEMI,FG);
        if(list.size()>1){
            btn("‹",445,92,42,()->view=list.get(Math.floorMod(list.indexOf(view)-1,list.size())));
            btn("›",495,92,42,()->view=list.get((list.indexOf(view)+1)%list.size()));
        }
        c.fitRight(shared?"Общая карта   ·   53 × 29":"Моя карта   ·   53 × 29",R,111,399,15,SEMI,SOFT);
        int x=L,y=150,unit=11;
        for(int i=0;i<53*29;i++){
            int u=i%53,v=i/53;
            int base=((u*17+v*11+u*v)%9)<4?0xffc7e4f6:0xffd0eafb;
            if(data.cells[i]>0){
                double k=Math.sqrt((double)data.cells[i]/data.cells[data.hottest]);
                base=Motion.tint(0xffffda72,0xffdb4233,k);
            }
            c.rect(x+u*unit,y+v*unit,unit,unit,base);
            c.rect(x+u*unit,y+v*unit,unit,1,0x24ffffff);
            c.rect(x+u*unit,y+v*unit,1,unit,0x227eacc6);
        }
        for(var line:RinkLines.ICE)c.rect(x+line.x()*unit,y+line.z()*unit,line.w()*unit,line.h()*unit,line.color());
        for(var player:minecraft.level.players()){
            int idx=IceMap.cell(player.getBlockX()-centerX,player.getBlockZ()-centerZ,alongZ);
            if(idx<0 || player.isSpectator() || Math.abs(player.getBlockY()-centerY)>3)continue;
            int px=x+idx%53*unit,py=y+idx/53*unit;
            var id=player.getUUID();
            if(hot(px,py,unit,unit,()->view=id))tip(player.getGameProfile().name());
            c.rect(px,py,unit,unit,0xff121925);
            c.rect(px+2,py+2,7,7,id.equals(view)?0xff16ec99:WHITE);
        }
        int l=833;
        c.text("На льду",l,162,15,MEDIUM,SUB);
        c.text(duration(data.total/1000.),l,200,30,BOLD,FG);
        c.text("На одном блоке",l,248,14,MEDIUM,SUB);
        c.text(String.format(Locale.ROOT,"%.1f с",data.cells[data.hottest]/1000.),l,280,22,BOLD,AMBER);
        if(data.total>0){
            int px=x+data.hottest%53*unit,py=y+data.hottest/53*unit;
            c.border(px-1,py-1,13,13,1,0xff782e14);
            btn("Скачать CSV",l,332,137,()->export(view));
        }
        button(PuckCamera.active()?"Выйти":"Камера",l,384,137,PuckCamera.active()?0:1,()->{
            if(PuckCamera.toggle(minecraft))onClose();
        });
        if(canPlace)btn("Новый центр",l,436,137,()->placeRink(shared));
        else if(judge)c.fit("Центр — в паузе",l,450,138,14,MEDIUM,SUB);
        boolean over=mx>=x && mx<x+53*unit && my>=y && my<y+29*unit;
        if(over){
            int cell=(int)((mx-x)/unit)+(int)((my-y)/unit)*53;
            c.fit(String.format(Locale.ROOT,"Время на этом блоке   %.1f с",data.cells[cell]/1000.),x,496,580,15,MEDIUM,SOFT);
        }else c.fit("Зелёный квадрат — выбранный игрок. Чем краснее лёд, тем дольше он там был.",x,496,584,14,MEDIUM,SOFT);
    }
    void byName(int side){
        var m=match();
        dialog(m.team(side)+"  ·  Ник Minecraft","",16,"Добавить",s->{
            if(!s.matches("[a-zA-Z0-9_]{1,16}")){notice("Нужны латинские буквы, цифры или _");return;}
            if(match()==null || match().id()!=m.id()){notice("Матч изменился");return;}
            command("byname",side+":"+s);
            page=0;
        });
    }
    void playerPage(){
        var m=match();var me=self();
        if(me==null){intro();return;}
        if(teamEditor!=null){
            if(directory!=null)for(var club:directory)if(club.id()==teamEditor.id && club.manages(me)){
                teamEditor.draw(this,c,club);return;
            }
            exitPack();notice("Нет доступа к набору");
        }
        if(supporting){shop.draw(this,c);return;}
        if(library){clubPage();return;}
        boolean manage=inWorld() && me.ref() && me.id()==m.ref() && m.phase().equals("announced");
        var list=state.players().stream().filter(p->p.id()!=m.ref() && (m.side(p.id())>=0 || p.online() && (manage || !m.active())))
                .sorted(Comparator.comparingInt((Player p)->(m.side(p.id())+3)%3).thenComparing(Player::name)).toList();
        page=Math.clamp(page,0,Math.max(0,(list.size()-1)/6));
        c.text("Игроки    "+list.size(),L,110,16,SEMI,FG);
        if(manage){
            button("+ Хозяева",385,91,188,3,()->byName(0));
            button("+ Гости",582,91,188,4,()->byName(1));
        }else c.fit(m.id()==0?"Участники в сети":m.home()+"   —   "+m.away(),413,110,367,15,SEMI,SUB);
        if(list.isEmpty()){
            title(manage?"Кто выходит на лёд?":"Состав пока пуст",216);
            hint(manage?"Добавьте ники кнопками сверху или загрузите сохранённые команды.":"Здесь появятся участники матча.",255);
            btn("Команды лиги",L,299,190,this::libraryPage);
        }
        pager(list.size(),6);
        for(int i=page*6;i<Math.min(list.size(),page*6+6);i++){
            int y=146+(i%6)*61;
            var p=list.get(i);
            int side=m.side(p.id());
            rule(y);
            profileFrame(L,y+4,249,53,10,hot(L,y+4,249,53,()->extra.show(p.name())));
            c.dot(L+10,y+29,3.5,p.online()?c.accent:OFF);
            c.fit((p.tag().isBlank()?"":"["+p.tag()+"] ")+p.name(),L+19,y+20,212,15,SEMI,FG);
            c.text(p.id()<0?"Без профиля PHL":(p.ref()?"Судья":p.rank())+"   •   "+p.wins()+" поб.   /   "+p.praised()+" похв.",L+19,y+42,13,MEDIUM,SUB);
            c.fit(side<0?"—":(m.captain(p.id())?"К   ":"")+m.team(side),494,y+30,128,14,SEMI,side==0?A:side==1?B:DIM);
            if(manage && p.id()!=me.id()){
                if(side!=0)button("В хозяева",side<0?697:696,y+11,129,3,()->command("roster","0:"+p.id()));
                if(side!=1)button("В гости",side<0?837:696,y+11,129,4,()->command("roster","1:"+p.id()));
                if(side>=0)btn("Убрать",837,y+11,129,()->command("roster","2:"+p.id()));
            }else if(side>=0 && state.tips()!=null && state.tips().enabled() && me.id()!=p.id()){
                if(state.tips().left()>0)btn("Типнуть   ·   "+state.tips().left(),761,y+11,141,()->sendTip(p.id(),m.id(),false));
                else c.right("Лимит 3 / 3",900,y+30,14,MEDIUM,SUB);
            }else if(m.thanked()==p.id())c.right("Похвалили",891,y+29,14,SEMI,c.accent);
            else if(p.id()>0 && m.thanked()==0 && p.id()!=me.id() && m.side(me.id())>=0 && side>=0 && m.phase().equals("final"))
                btn("Похвалить",761,y+11,141,()->command("praise",""+p.id()));
        }
    }
    void pager(int total,int step){
        c.right((page+1)+" / "+Math.max(1,(total+step-1)/step),854,110,14,SEMI,SUB);
        if(total<=step)return;
        btn("‹",868,91,46,()->page=Math.max(0,page-1));
        btn("›",924,91,46,()->{if((page+1)*step<total)page++;});
    }
    private boolean library,supporting;
    final SupportShop shop=new SupportShop();
    private TeamEditor teamEditor;
    void editPack(Club club){
        exitPack();
        teamEditor=new TeamEditor(club);
    }
    void exitPack(){
        if(teamEditor!=null)teamEditor.close();
        teamEditor=null;focus=-1;redraw=0;
    }
    @Override public void onFilesDrop(List<java.nio.file.Path> paths){
        if(teamEditor!=null && callback==null){
            if(paths.size()!=1)notice("Перетащите один файл");
            else teamEditor.select(paths.getFirst());
            redraw=0;return;
        }
    }

    private int clubId,clubPage,memberPage;
    private String homeRef="",awayRef="";
    boolean needsClubs(){return extra.compare && !extra.bets || tab==2 && (library || supporting);}
    private void teams(boolean saved){
        exitPack();
        supporting=false;library=saved;page=0;focus=-1;redraw=0;
        if(saved)refreshClubs();
    }
    private void libraryPage(){page(2);teams(true);}
    void complete(String op,String arg){
        extra.complete();extra.cases.complete(op);
        if(inMarket())market.complete(op);
        if((op.equals("paintstick") || op.equals("paintgrid")) && paintDesk!=null){paintDesk=null;redraw=0;focus=-1;}
        if(pen!=null && (op.equals("signink") || op.equals("sign"))){
            if(pen.own()){
                var now=currentStyle();
                signer=now.author();signature=now.signature();drawing=now.drawing();
            }
            pen=null;redraw=0;focus=-1;
        }
        if(op.equals("design") && tab==STICK)resetStyle();
        desk.complete(op);
        if(op.equals("number") && state.serial()!=null){
            selectedSerial=state.serial();
            String number=selectedSerial;
            dialog("Номер клюшки   "+number,"",0,"Скопировать",v->copySerial(number));
            hintText="Вставьте номер на наковальне как полное название предмета.";
        }
        if(op.equals("statcode") && state.statCode()!=null)statCode(arg,state.statCode());
        if(op.equals("putstat") || op.equals("delstat"))ranks.saved(op,arg);
        if(!needsClubs())return;
        if(teamEditor!=null && op.equals("clubasset") && arg.startsWith(teamEditor.id+":"))teamEditor.saved();
        if(op.equals("clubnew") && directory!=null){
            for(var club:directory)if(club.name().equalsIgnoreCase(arg)){
                clubId=club.id();clubPage=memberPage=0;
            }
        }
        if(op.equals("pair") || op.equals("loadpair")){
            homeRef=awayRef="";page(0);
        }
        redraw=0;
    }
    void teamTabs(){
        int slot=supporting?2:library?1:0;
        if(classic()){
            c.box(391,20,366,42,12,TRACK);
        }else{
            c.box(391,20,366,42,21,TRACK);
        }
        double left=motion.at("club.tab",slot,185);
        if(classic()){
            c.box(394+left*90,23,90,36,9,alpha(c.accent,38));
        }else{
            Crystal.choice(c,394+left*90,23,90,36);
        }
        String[] titles={"Состав","Клубы","Наборы","Сравнить"};
        for(int i=0;i<4;i++){
            int n=i,x=394+90*i;
            boolean over=hot(x,22,90,38,()->{
                if(n==3){extra.compareTeams();return;}
                direction=Integer.compare(n,slot);if(direction!=0)change=System.nanoTime();
                teams(n!=0);
                if(n==2){supporting=true;library=false;}
            });
            tip(HelpBubble.phl(titles[i]));
            c.center(titles[i],x+45,41,14,SEMI,slot==i?c.accent:over?FG:SUB);
        }
    }
    void createClub(){
        dialog("Название команды","",18,"Создать",s->command("clubnew",s));
    }
    Club findClub(String key){
        return directory.stream().filter(t->t.ref().equals(key)).findFirst().orElse(null);
    }
    void clubPage(){
        var me=self();var m=match();
        if(directory==null){hint("Загружаем команды…",140);return;}
        boolean staff=me.ref();
        boolean canPair=staff && (!m.active() || inWorld() && me.id()==m.ref() && m.phase().equals("announced")
                    && m.teams().stream().allMatch(List::isEmpty));
        if(directory.isEmpty()){
            icon("team",L+47,182,70,c.accent);
            c.text("Команд пока нет",L+109,165,25,BOLD,FG);
            c.text(staff?"Сохраните состав, чтобы не вводить ники перед каждой игрой.":"Список появится, когда судья создаст первую команду.",L+109,204,15,MEDIUM,SUB);
            rule(270);
            if(staff)action("Создать команду",L,310,210,this::createClub);
            btn("К составу матча",staff?460:L,310,190,()->teams(false));return;
        }
        int total=directory.size();
        clubPage=Math.clamp(clubPage,0,(total-1)/5);
        if(directory.stream().noneMatch(k->k.id()==clubId)){
            Club first=directory.stream().filter(k->k.captain()==me.id()).findFirst().orElse(directory.getFirst());
            clubId=first.id();memberPage=0;clubPage=directory.indexOf(first)/5;
        }
        Club club=directory.stream().filter(k->k.id()==clubId).findFirst().orElseThrow();
        Club home=findClub(homeRef),away=findClub(awayRef);
        if(home==null)homeRef="";
        if(away==null)awayRef="";
        c.text("Команды  ·  "+total,L,113,16,SEMI,FG);
        if(staff)btn("+ Создать",390,94,125,this::createClub);
        c.rect(531,99,1,330,HAIR);
        for(int i=clubPage*5;i<Math.min(total,clubPage*5+5);i++){
            Club t=directory.get(i);
            int y=146+i%5*47;
            boolean on=hot(L,y,283,43,()->{clubId=t.id();memberPage=0;});
            boolean chosen=club.id()==t.id();
            if(on||chosen)c.box(L,y,283,43,10,chosen?alpha(c.accent,34):HAIR);
            boolean mine=t.captain()==me.id();
            c.fit(t.name(),L+12,y+21,mine?167:207,16,SEMI,chosen?c.accent:FG);
            if(mine)c.right("Моя",453,y+21,13,SEMI,c.accent);
            c.right(""+t.names().size(),500,y+21,15,MEDIUM,chosen?c.accent:SUB);
        }
        if(total>5){
            btn("‹",L,389,36,()->clubPage=Math.max(0,clubPage-1));
            c.center((clubPage+1)+"/"+((total+4)/5),299,408,14,SEMI,SUB);
            btn("›",330,389,36,()->clubPage=Math.min((total-1)/5,clubPage+1));
        }
        if(club.manages(me))btn("Набор поддержки",total>5?375:L,389,total>5?140:283,()->editPack(club));
        int l=551,count=club.names().size();
        boolean editable=club.manages(me);
        c.fit(club.name(),l,112,editable?211:355,20,BOLD,FG);
        if(editable){
            btn("+ Игроки",765,93,105,()->dialog("Ники через пробел или запятую","",78,"Добавить",s->{
                command("clubadd",club.ref()+"|"+s);memberPage=count/4;
            }));
            if(staff)button("Удалить",880,93,90,2,()->confirm("Удалить команду «"+club.name()+"»?",()->command("clubdelete",club.ref())));
        }
        boolean lead=club.captain()>0;
        c.fit(lead?"Капитан   "+club.captainName():"Капитан не назначен",l,162,staff?233:403,15,SEMI,lead?c.accent:SUB);
        if(staff){
            btn(lead?"Сменить":"Назначить",lead?790:843,143,lead?101:127,
                ()->dialog("Ник капитана с профилем PHL",lead?club.captainName():"",16,"Назначить",
                    s->command("clubcaptain",club.ref()+"|"+s)));
            if(lead)button("Снять",898,143,72,2,()->confirm("Снять капитана "+club.captainName()+"?",
                ()->command("clubcaptain",club.ref()+"|")));
        }
        memberPage=Math.clamp(memberPage,0,Math.max(0,(count-1)/4));
        if(count==0)c.fit(editable?"Нажмите «+ Игроки» и вставьте список ников.":"Здесь появятся игроки команды.",l,227,414,15,MEDIUM,SUB);
        for(int j=memberPage*4;j<Math.min(count,memberPage*4+4);j++){
            int y=193+j%4*47;
            String name=club.names().get(j);
            c.rect(l,y,418,1,HAIR);
            c.text(String.format(Locale.ROOT,"%02d",j+1),l,y+22,13,MEDIUM,DIM);
            c.fit(name,l+34,y+22,253,16,SEMI,FG);
            if(editable)btn("Убрать",865,y+4,105,()->command("clubdrop",club.ref()+"|"+name));
        }
        if(count>4){
            btn("‹",545,389,40,()->memberPage=Math.max(0,memberPage-1));
            c.center((memberPage+1)+"/"+((count+3)/4),609,408,13,MEDIUM,SUB);
            btn("›",632,389,40,()->memberPage=Math.min((count-1)/4,memberPage+1));
        }else c.text(count+" / 24",l,408,14,MEDIUM,SUB);
        if(canPair && count>0){
            button("Хозяева",687,389,133,3,()->{homeRef=club.ref();if(homeRef.equals(awayRef))awayRef="";});
            button("Гости",830,389,140,4,()->{awayRef=club.ref();if(awayRef.equals(homeRef))homeRef="";});
        }
        rule(443);
        if(!canPair){
            hint(editable?"Правки состава действуют для новых матчей.":"Состав меняют капитан и судья.",478);
            return;
        }
        c.text("Хозяева",L,464,13,MEDIUM,SUB);c.text("Гости",488,464,13,MEDIUM,SUB);
        c.fit(home==null?"Выберите команду":home.name(),L,493,227,17,SEMI,home==null?DIM:A);
        c.fit(away==null?"Выберите команду":away.name(),488,493,227,17,SEMI,away==null?DIM:B);
        if(home!=null && away!=null){
            String pair=home.ref()+"|"+away.ref();
            int fixture=m.id();
            action(m.active()?"Загрузить составы":"Создать матч",735,464,235,()->{
                if(match()==null || match().id()!=fixture || match().active()!=m.active()){notice("Матч изменился");return;}
                command(m.active()?"loadpair":"pair",pair);
            });
        }else c.fitRight("Назначьте обе стороны",R,482,234,14,MEDIUM,SUB);
    }
    private void grantPlayer(){
        dialog("Кому выдать PHL?","",16,"Далее",name->{
            if(!name.matches("[a-zA-Z0-9_]{1,16}")){
                grantPlayer();inputError="Введите ник Minecraft латиницей, без пробелов";return;
            }
            grantAmount(name);
        });
        hintText="Укажите ник игрока с профилем PHL. Он может быть офлайн.";
    }
    private void grantAmount(String name){
        dialog("Сколько PHL выдать игроку "+name+"?","10",7,"Далее",s->{
            if(!s.matches("[1-9][0-9]{0,5}|1000000")){
                grantAmount(name);inputError="Введите целое число от 1 до 1 000 000";return;
            }
            String token=UUID.randomUUID().toString().replace("-","");
            dialog("Начислить "+s+" PHL игроку "+name+"?","",0,"Начислить",
                ignored->command("grant",name+"|"+s+"|"+token));
            hintText="Сумма добавится к балансу. Выдача попадёт в журнал лиги.";
        });
        hintText="От 1 до 1 000 000 койнов. На следующем шаге проверьте сумму.";
    }
    void profile(){
        var me=self();
        if(me==null){intro();return;}
        var player=state.profile();
        boolean loaded=player!=null && player.name().equalsIgnoreCase(me.name());
        if(profileTab==0){
            if(loaded)LeagueCards.profile(extra,c,player);
            else hint("Загружаем профиль…",259);
            return;
        }
        if(loaded)LeagueCards.card(extra,c,player);
        if(profileTab==1){
            c.fit(me.name(),549,115,247,26,BOLD,FG);
            c.fitRight(me.rank(),R,115,154,16,SEMI,c.accent);
            c.rect(549,147,421,1,HAIR);
            icon("coin",565,185,26,AMBER);
            c.fit(me.coins()+" PHL",590,185,190,21,BOLD,AMBER);
            btn("Торговля",804,166,166,()->openMarket(0));
            if(me.ref()){
                btn("Выдать себе",549,223,198,()->grantAmount(me.name()));
                action("Выдать игроку",759,223,211,this::grantPlayer);
            }
            int tagY=me.ref()?314:260;
            c.rect(549,tagY-30,421,1,HAIR);
            c.text("Тег клана",549,tagY,15,MEDIUM,SUB);
            c.fit(me.tag().isEmpty()?"—":me.tag(),549,tagY+29,227,20,SEMI,FG);
            btn("Изменить тег",804,tagY-5,166,()->{
                dialog("Тег клана • до 10 букв или цифр",me.tag(),10,"Сохранить",s->command("tag",s));
                allowEmpty=true;hintText="Чтобы снять тег, оставьте поле пустым.";
            });
            c.rect(549,tagY+62,421,1,HAIR);
            c.text(me.plus()?"PHLPlus   Активна":"PHLPlus",549,tagY+94,18,BOLD,me.plus()?AMBER:FG);
            c.text("Особый знак и реплика о голе.",549,tagY+128,16,MEDIUM,SOFT);
            c.text("Доступ выдаёт администратор.",549,tagY+155,15,MEDIUM,SUB);
            return;
        }
        int x=561,n=0;
        c.text(me.ref()?"Мои матчи и судейство":"Мои матчи",x,124,20,SEMI,FG);
        for(var m:state.history()){
            if(m.side(me.id())<0 && m.ref()!=me.id())continue;
            int y=161+n*63;
            if(hot(x,y,407,58,()->{history=m.id();page(4);}))c.box(x,y,407,58,8,HAIR);
            c.fit(m.home()+"  —  "+m.away(),x+8,y+18,319,16,SEMI,FG);
            c.text(stamp(m.start())+"    ·    "+m.label(),x+8,y+41,13,MEDIUM,SUB);
            c.right(m.earned()>0?"+"+m.earned()+" PHL":"›",957,y+26,16,BOLD,m.earned()>0?AMBER:c.accent);
            if(++n==4)break;
        }
        if(n==0){c.text("Здесь появятся ваши игры",x,202,16,SEMI,SOFT);c.text("из последних десяти матчей лиги.",x,233,14,MEDIUM,SUB);}
        btn("История",x,450,182,()->page(4));
        btn("Команды лиги",x+195,450,213,this::libraryPage);
    }
    void historyPage(){
        if(state==null){intro();return;}
        var list=state.history();
        if(list.isEmpty()){
            welcome("Пока нет матчей","Здесь будут результаты последних десяти игр.","После матча можно будет выбрать MVP.");
            btn("К матчу",L,275,165,()->page(0));beforeGame();return;
        }
        if(history==0 || list.stream().noneMatch(v->v.id()==history))history=list.getFirst().id();
        var chosen=list.stream().filter(v->v.id()==history).findFirst().orElseThrow();
        for(int i=0;i<list.size();i++){
            var m=list.get(i);int y=96+i*41;
            boolean over=hot(L,y,363,39,()->{history=m.id();page=0;});
            if(over||m.id()==history)c.box(L,y,363,39,9,m.id()==history?alpha(c.accent,35):HAIR);
            c.fit("№ "+m.id()+"   "+m.home()+" — "+m.away(),L+10,y+20,284,14,SEMI,FG);
            if(m.scored(self()))c.right(m.score()[0]+" : "+m.score()[1],L+344,y+20,16,BOLD,c.accent);
            else if(m.earned()>0)c.right("+"+m.earned()+" PHL",L+352,y+20,14,BOLD,AMBER);
        }
        c.rect(607,99,1,399,HAIR);
        c.text(chosen.label(),630,110,16,SEMI,FG);
        var ids=new ArrayList<Integer>();chosen.teams().forEach(ids::addAll);
        if(self().ref() && !extra.overlay()){
            int latest=list.stream().filter(v->!v.active()).mapToInt(Match::id).max().orElse(0);
            if(!chosen.active())btn("Убрать матч",395,22,157,()->{
                confirm("Убрать матч № "+chosen.id()+" у всех?",()->command("archive",""+chosen.id()));
                hintText="Награды и статистика сохранятся.";
            });
            if(latest>0)btn("Очистить список",563,22,185,()->{
                confirm("Очистить историю у всех?",()->command("archiveall",""+latest));
                hintText="Скроются все завершённые матчи. Награды останутся.";
            });
        }
        pager(ids.size(),5);
        c.text(stamp(chosen.start()),630,150,14,MEDIUM,SUB);
        btn("События",842,128,128,()->extra.show(chosen));
        if(chosen.ballot()!=null)desk.invite(chosen,630,166,340);
        else c.fit("Судья   "+state.name(chosen.ref()),630,179,340,14,MEDIUM,SUB);
        for(int i=page*5;i<Math.min(ids.size(),page*5+5);i++){
            int y=210+i%5*60;
            int id=ids.get(i);
            profileFrame(630,y,196,40,10,hot(630,y,196,40,()->extra.show(state.name(id))));
            c.fit(state.name(id),641,y+21,174,15,SEMI,chosen.side(id)==0?A:B);
            if(chosen.thanked()==id)c.right("Похвалили",R,y+19,14,SEMI,c.accent);
            else if(id>0 && chosen.thanked()==0 && chosen.phase().equals("final") && ids.contains(state.me()) && id!=state.me())
                btn("Похвалить",840,y,130,()->command("praise",""+id,chosen.id()));
        }
    }
    private static final String[] THEMES={"Шум арены","Мощный бас","Синтезатор","8-битный звук"};
    private static final int[] KIT_COLORS={0xff62e3bc,0xffffa45e,0xff89caff,0xffc9a1ff};
    private int preview=-1;
    private void sendVoice(int n){
        if(!live()){cue(0,n);notice(VOICES[0][n]);return;}
        if(cooldown()>0){notice("До следующей реплики   "+cooldown()+" с");return;}
        if(n==3 && !self().plus()){notice("Четвёртая реплика доступна с PHLPlus");return;}
        if(busy()){notice("Дождитесь ответа лиги");return;}
        command("sound",""+n);onClose();
    }
    private int sector(double x,double y){
        double dx=x-500,dy=y-295,r=Math.hypot(dx,dy);
        if(r<51 || r>140)return -1;
        return Math.floorMod((int)Math.floor(Math.atan2(dx,-dy)*2/Math.PI+.5),4);
    }
    void wheel(int x,int y,int kit){
        String[] labels={"Атака","Пас","Защита","Гол +"};
        int selected=sector(mx,my),cool=live()?cooldown():0;
        int hue=KIT_COLORS[kit];
        c.dot(x,y,136,TRACK);
        for(int i=0;i<4;i++){
            int dx=i==1?92:i==3?-92:0,dy=i==0?-92:i==2?92:0;
            int color=i==3?AMBER:hue;
            double f=motion.at("sector"+i,i==selected?1:0,0,110);
            c.pen(76,alpha(color,(int)(32+f*97)));
            c.g.setStroke(new java.awt.BasicStroke(76,java.awt.BasicStroke.CAP_BUTT,java.awt.BasicStroke.JOIN_ROUND));
            c.g.draw(new java.awt.geom.Arc2D.Double(x-94,y-94,188,188,48-90*i,84,java.awt.geom.Arc2D.OPEN));
            c.center(""+(i+1),x+dx,y+dy-12,13,SEMI,color);
            c.center(labels[i],x+dx,y+dy+9,15,BOLD,i==3?AMBER:FG);
        }
        if(cool>0)c.center(cool+" с",x,y,20,BOLD,AMBER);
        else icon("sound",x,y,34,hue);
        String msg=selected>=0?VOICES[kit][selected]:"1–4   Выбрать     •     Esc   Закрыть";
        c.center(message().isEmpty()?msg:message(),500,459,14,MEDIUM,hue);
    }
    private boolean workshop;
    private InkPad pen;
    private PaintDesk paintDesk;
    private void startPaint(){
        if(!live() || self()==null){notice("Войдите в PHL");return;}
        paintDesk=new PaintDesk(this,currentStyle().mural(),currentStyle().pixels());redraw=0;focus=-1;
    }
    void leavePaint(){
        if(confirmDiscard(this::leavePaint))return;
        paintDesk=null;redraw=0;focus=-1;
    }
    boolean inFit(){return tab==STICK && extra.locker;}
    private boolean fitting(){return (tab==CASES || inFit()) && extra.cases.section==2;}
    boolean needsInk(){return tab==STICK && !extra.locker;}
    private void fitStickers(){
        if(tab!=STICK)page(STICK);
        if(tab!=STICK)return;
        extra.locker=true;extra.cases.section(2);focus=-1;redraw=0;
    }
    private void closeFit(){
        if(extra.cases.editor.picking){extra.cases.editor.closePicker();return;}
        if(confirmDiscard(this::closeFit))return;
        extra.reset();gearPage(2);refreshClubs();
    }
    private void startPen(Ink request){
        if(!live() || self()==null){notice("Войдите в PHL");return;}
        if(request==null)pen=new InkPad(this,self().id(),self().name());
        else pen=new InkPad(this,request.id(),request.name());
        focus=-1;redraw=0;
    }
    void leavePen(){
        if(confirmDiscard(this::leavePen))return;
        pen=null;redraw=0;focus=-1;
    }
    private void askPlayer(){dialog("У кого попросить автограф?","",16,"Отправить",s->command("askink",s));}
    private Ink request(){
        if(state==null)return null;
        for(var a:state.ink())if(a.incoming())return a;
        return null;
    }
    private int gearSlot,tryOn;
    static final String[][] DESIGNS={{"Все наклейки","Разряд","Пламя","Звезда"},{"Без брелка","Шайба","Сердце","Кубок"}};
    private static final int[][] COST={{0,10,15,20},{0,20,25,30}};
    private static final int[] SAMPLE={0xffa5aebb,0xff71ffe4,0xffff6271,0xffffcf34};
    private int equipped(int slot){return self()==null?0:Math.clamp(slot==0?self().sticker():self().charm(),0,3);}
    private static final int[] PAINTS={0x252A37,0xF5F6F2,0x76E6C6,0x56B9F7,0x886AFF,0xFF75B0,0xF35044,0xFD8629,0xFDD568};
    private double faceOffset;
    private int shaft,tape,wrap,signer,inkPage,styleOwner=-1;
    private String signature="",drawing;
    private boolean holo,track;
    private Style currentStyle(){return self()==null?prefs.localStyle():self().design();}
    private void resetStyle(){
        closePalette();
        var s=currentStyle();
        styleOwner=self()==null?0:self().id();
        shaft=s.shaft();tape=s.tape();wrap=s.wrap();signer=s.author();signature=s.signature();drawing=s.drawing();holo=s.holo();track=s.tracking();
    }
    private Style draft(){
        if(state!=null && signer!=0)for(var a:state.ink())
            if(!a.incoming() && signer==a.id() && a.drawing()!=null)drawing=a.drawing();
        return new Style(shaft,tape,holo,track,currentStyle().goals(),signer,signature,currentStyle().finish(),drawing,currentStyle().mural(),currentStyle().pixels(),wrap);
    }
    private void paint(boolean grip,int rgb){if(grip)tape=rgb;else shaft=rgb;}
    private StylePicker palette;
    private static final double PICK_SCALE=374./400;
    private boolean dyeGrip;
    private int dyeBefore,dyeRgb,dyeDrag;
    private int baseDye(boolean grip){
        int rgb=grip?tape:shaft;
        if(rgb>=0)return rgb;
        var f=currentStyle().finish();
        if(f!=null && f.paint()!=null)return grip?f.paint().tape():f.paint().shaft();
        return grip?0xe3eeed:0x405469;
    }
    void penPalette(int rgb){
        dyeRgb=rgb;palette=new StylePicker(rgb);
        dyeDrag=0;focus=-1;redraw=0;
    }
    private void openPalette(boolean grip){
        dyeGrip=grip;dyeBefore=grip?tape:shaft;dyeDrag=0;
        dyeRgb=baseDye(grip);
        palette=new StylePicker(dyeRgb);
        focus=-1;redraw=0;
    }
    private void closePalette(){
        palette=null;dyeDrag=0;
    }
    private void cancelPalette(){
        if(pen==null)paint(dyeGrip,dyeBefore);
        closePalette();focus=-1;redraw=0;
    }
    private void pickDye(double x,double y){
        dyeRgb=palette.pick(dyeDrag==2,true,36+(x-596)/PICK_SCALE,y,0,0)&0xffffff;
        if(pen==null)paint(dyeGrip,dyeRgb);
        redraw=0;
    }
    private void editDye(){
        dialog(pen!=null?"Цвет автографа в HEX":dyeGrip?"Цвет обмотки в HEX":"Цвет древка в HEX","#"+palette.hex,7,"Примерить",s->{
            if(palette==null)return;
            if(!s.matches("#?[0-9a-fA-F]{6}")){editDye();inputError="Нужно шесть цифр HEX, например #58E5C2";return;}
            dyeRgb=Integer.parseInt(s.replace("#",""),16);
            palette.sync(dyeRgb);if(pen==null)paint(dyeGrip,dyeRgb);
        });
        hintText="Например #58E5C2";
    }
    private void dyePage(){
        btn("‹   Назад",596,89,108,this::closePalette);
        tip(pen!=null?"Вернуться к рисунку без изменений.":"Вернуться к оформлению. Выбранный цвет останется в примерке.");
        c.text(pen!=null?"Цвет автографа":dyeGrip?"Цвет обмотки":"Цвет древка",719,108,18,SEMI,FG);
        var tf=c.g.getTransform();
        c.g.translate(596,0);c.g.scale(PICK_SCALE,1);c.g.translate(-36,0);
        palette.paint(c,0xff000000|dyeRgb);
        c.g.setTransform(tf);
        hot(644,364,175,40,this::editDye);
        tip("Ввести цвет вручную или вставить его из буфера обмена.");
        btn("Ввести HEX",827,365,143,this::editDye);
        if(pen==null){
            btn(dyeGrip?"К древку":"К обмотке",596,411,173,()->openPalette(!dyeGrip));
            tip("Выбрать цвет второй детали. Оба цвета сохраняются вместе.");
        }else action("Применить",596,411,173,()->{pen.custom(dyeRgb);closePalette();});
        btn("Копировать HEX",777,411,193,()->{
            minecraft.keyboardHandler.setClipboard("#"+palette.hex);
            notice("Скопировано  #"+palette.hex);
        });
    }
    private void paintRow(boolean grip,int y){
        int value=grip?tape:shaft;
        if(pickedPart==(grip?StickPreview.TAPE:StickPreview.SHAFT))c.box(584,y-24,392,83,12,alpha(c.raw,26));
        c.text(grip?"Цвет обмотки":"Цвет древка",596,y,16,SEMI,FG);
        btn("Сброс",759,y-19,74,()->paint(grip,-1));
        tip("Вернуть цвет этой части из раскраски или базовой модели.");
        btn("Свой цвет",841,y-19,129,()->openPalette(grip));
        c.dot(856,y,7,0xff000000|baseDye(grip));c.border(849,y-7,14,14,7,0x66ffffff);
        tip("Открыть палитру. Можно ввести свой HEX.");

        for(int i=0;i<10;i++){
            int rgb=i==9?c.raw&0xffffff:PAINTS[i],x=613+i*38;
            boolean over=hot(x-17,y+19,34,35,()->paint(grip,rgb));
            tip(i==9?"Взять текущий цвет интерфейса.":"Примерить цвет. Сохраните его кнопкой под палитрой.");
            double f=heat("paint."+grip+"."+i,over);
            int paint=0xff000000|rgb;
            double radius=12+f*2;
            if(value==rgb || f>0)c.dot(x,y+36,radius+3.5,value==rgb?FG:alpha(SUB,(int)(f*173)));
            c.dot(x,y+36,radius+1.6,0xff121a21);
            c.dot(x,y+36,radius,paint);
            if(value==rgb)c.icon("check",x,y+36,16,foreground(paint));
            else if(i==9)c.icon("palette",x,y+36,15,foreground(paint));
        }
    }
    private void toolRow(String icon,String label,String hint,int x,int y,int w,Runnable fn){
        boolean over=hot(x,y,w,40,fn);
        tip(hint);
        double f=heat("accessory."+x+"."+y,over);
        double slide=PulseClient.settings.motion?f*2:0;
        int tint=Motion.tint(c.accent,WHITE,.14);
        if(f>.01)c.box(x+1,y,w-2,40,13,alpha(WHITE,(int)(f*25)));
        c.icon(icon,x+19+slide,y+20,18+slide,tint);
        c.fit(label,x+37+slide,y+20,w-55,15,SEMI,Motion.tint(SOFT,FG,f));
        c.icon("arrow",x+w-13+slide,y+20,13,Motion.tint(SUB,FG,f));
    }
    private void colorsPage(){
        int l=596;
        paintRow(false,115);paintRow(true,196);
        c.rect(l,257,374,1,HAIR);
        var req=request();
        int n=(int)(state==null?0:state.ink().stream().filter(Ink::incoming).count());
        if(classic()){
            action("Рисовать на клюшке",l,266,176,this::startPaint);
            if(req!=null){
                action(n==1?"Подписать  "+req.name():"Ответить на запросы",780,266,190,()->{if(n==1)startPen(req);else gearPage(3);});
            }else btn("Мой автограф",780,266,190,()->startPen(null));
            var f=currentStyle().finish();
            int count=f!=null && f.count()>0?f.count():equipped(0)>0?1:0;
            btn("Наклейки   "+count+" / 5",l,312,176,this::fitStickers);
            btn("Брелок   ·   "+(equipped(1)==0?"нет":DESIGNS[1][equipped(1)]),780,312,190,()->gearPage(1));
            displayRow("Блеск наклеек",l+1,423,166,holo,true,()->holo=!holo);
            btn("Номер и StatTrak",780,404,190,()->gearPage(4));
            btn("Магазин наклеек",l,358,176,()->gearPage(0));
            btn(n>0?"Запросы   ·   "+n:"Подписи игроков",780,358,190,()->gearPage(3));
            return;
        }
        c.box(l,264,176,178,16,0x14e4f0ff);
        c.box(780,264,190,178,16,0x14e4f0ff);
        for(int i=0;i<3;i++){
            int y=307+46*i;
            c.rect(l+12,y,152,1,HAIR);c.rect(792,y,166,1,HAIR);
        }
        toolRow("brush","Рисовать",HelpBubble.phl("Рисовать на клюшке"),l,265,176,this::startPaint);
        if(req!=null){
            action(n==1?"Подписать  "+req.name():"Ответить на запросы",780,266,190,()->{if(n==1)startPen(req);else gearPage(3);});
        }else toolRow("ink","Мой автограф",HelpBubble.phl("Мой автограф"),780,265,190,()->startPen(null));
        var f=currentStyle().finish();
        int count=f!=null && f.count()>0?f.count():equipped(0)>0?1:0;
        toolRow("decal","Наклейки  "+count+"/5",HelpBubble.phl("Наклейки   "+count+" / 5"),l,311,176,this::fitStickers);
        toolRow("charm","Брелок"+(equipped(1)==0?"":" · "+DESIGNS[1][equipped(1)]),HelpBubble.phl("Брелок"),780,311,190,()->gearPage(1));
        displayRow("Блеск наклеек",l+9,423,158,holo,true,()->holo=!holo);
        toolRow("counter","Номер и StatTrak",HelpBubble.phl("Номер и StatTrak"),780,403,190,()->gearPage(4));
        toolRow("shop","Магазин наклеек",HelpBubble.phl("Магазин наклеек"),l,357,176,()->gearPage(0));
        toolRow("people",n>0?"Запросы   ·   "+n:"Подписи игроков",HelpBubble.phl("Подписи игроков"),780,357,190,()->gearPage(3));
    }
    private void autographs(){
        if(self()==null){c.text("Войдите в лигу PHL",596,174,16,MEDIUM,SUB);return;}
        var all=state.ink();
        int pages=Math.max(1,(all.size()+3)/4);
        inkPage=Math.clamp(inkPage,0,pages-1);
        btn("Запросить",596,152,127,this::askPlayer);
        btn("Написать",732,152,127,()->startPen(null));
        if(signer!=0)btn("Снять",868,152,102,()->{signer=0;signature="";drawing=null;});
        if(all.isEmpty()){
            c.text("Пока нет автографов",596,258,18,BOLD,FG);
            c.text("Нажмите «Запросить» и введите ник.",596,293,15,MEDIUM,SUB);
            c.text("Или напишите свой автограф мышью.",596,319,15,MEDIUM,SUB);
        }
        for(int j=0;j<4 && inkPage*4+j<all.size();j++){
            Ink a=all.get(inkPage*4+j);
            int y=201+j*51;boolean on=signer==a.id() && !a.incoming();
            c.fit(a.id()==state.me()?"Мой":a.name(),596,y+20,a.incoming()?164:125,15,SEMI,on?c.accent:FG);
            if(a.incoming()){
                button("Подписать",766,y,114,1,()->startPen(a));
                btn("Отказ",888,y,82,()->command("sign",a.id()+":0"));
            }else{
                var icon=StickerArt.signature(a.name(),a.drawing());
                int span=Math.round(24f*icon.getWidth()/icon.getHeight());
                var interpolation=java.awt.RenderingHints.KEY_INTERPOLATION;
                var old=c.g.getRenderingHint(interpolation);
                if(PixelArt.encoded(a.drawing()))c.g.setRenderingHint(interpolation,java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                c.g.drawImage(icon,775-span/2,y+7,span,24,null);
                c.g.setRenderingHint(interpolation,old);
                button(on?"Выбрано":"Примерить",835,y,135,on?1:0,()->{signer=a.id();signature=a.name();drawing=a.drawing();});
            }
        }
        if(pages>1){
            c.text((inkPage+1)+" / "+pages,596,427,14,SEMI,SUB);
            btn("‹",858,408,50,()->inkPage=Math.floorMod(inkPage-1,pages));
            btn("›",920,408,50,()->inkPage=(inkPage+1)%pages);
        }
    }
    void gearPage(int slot){
        closePalette();
        if(!workshop){if(styleOwner!=(self()==null?0:self().id()))resetStyle();inkPage=0;}
        if(slot==3){inkPage=0;refreshClubs();}
        pickedPart=0;gearSlot=slot;tryOn=slot>1?0:equipped(slot);workshop=true;focus=-1;redraw=0;
    }
    private int pickedPart;
    private void selectPart(int region){
        gearPage(switch(region){
            case StickPreview.STICKER -> 0;
            case StickPreview.CHARM -> 1;
            case StickPreview.COUNTER -> 4;
            default -> 2;
        });
        pickedPart=region;
        if(region==StickPreview.SHAFT || region==StickPreview.TAPE)openPalette(region==StickPreview.TAPE);
    }
    private void stickChoices(){
        c.center("NotPulse",398,119,17,SEMI,FG);
        if(workshop && !inFit() && gearSlot==2 && palette==null){
            String[] patterns={"Сплошная","Полосы","Двойная","Короткая","Кольца"};
            btn("‹",244,471,42,()->wrap=(wrap+4)%5);
            btn("›",510,471,42,()->wrap=(wrap+1)%5);
            c.center("Обмотка",398,479,13,MEDIUM,SUB);
            c.center(patterns[Math.clamp(wrap,0,4)],398,499,16,SEMI,FG);
        }else c.center("Пиксельная модель",398,490,14,MEDIUM,SUB);
    }
    boolean needsRack(){return tab==STICK && !inFit() && pen==null && paintDesk==null && workshop && gearSlot==4;}
    private String selectedSerial;
    void copySerial(String serial){
        minecraft.keyboardHandler.setClipboard(serial);
        notice("Номер скопирован. Вставьте на наковальне без другого текста");
    }
    private void numberPage(Player me,boolean dirty){
        int l=596;
        if(me==null || !live() || !inWorld()){
            c.fit("Войдите в PHL на игровом сервере",l,202,372,16,SEMI,SOFT);return;
        }
        var stack=minecraft.player.getMainHandItem();
        var held=StickRegistry.get(stack);
        var code=StickRegistry.label(stack);
        String model="0|0";
        if(held!=null){
            c.text(held.serial(),l,173,20,BOLD,c.accent);
            c.right("NotPulse",R,173,14,MEDIUM,SUB);
            c.text("StatTrak",l,226,17,SEMI,SOFT);
            if(held.style().tracking()){
                c.right(held.style().counter()+"   голов",R,226,20,BOLD,AMBER);
                c.text("Голы добавятся после утверждения матча.",l,268,14,MEDIUM,SUB);
            }else action("Установить за 50 PHL",714,206,256,()->confirm("Установить StatTrak за 50 PHL?",()->command("buytrack",held.serial())));
            if(held.maker()==me.id()){
                if(dirty)btn("Сохранить цвета профиля",l,320,374,()->command("design",draft().encode()));
                else btn("Перенести оформление на клюшку",l,320,374,()->confirm("Заменить оформление "+held.serial()+"?",()->command("imprint",held.serial()+"|"+model)));
                c.text("Номер и голы останутся прежними.",l,384,14,MEDIUM,SUB);
            }else c.text("Оформление меняет владелец клюшки.",l,349,14,MEDIUM,SUB);
        }else{
            c.text("Клюшка со своим номером",l,169,18,BOLD,FG);
            c.text("1. Возьмите клюшку и получите номер.",l,203,14,MEDIUM,SOFT);
            c.text("2. Вставьте его в название на наковальне.",l,229,14,MEDIUM,SOFT);
            c.text("3. Снова возьмите её для покупки StatTrak.",l,255,14,MEDIUM,SOFT);
            if(!code.isEmpty())c.fit("Проверяем номер. Сверьте название и предмет.",l,303,374,14,MEDIUM,AMBER);
            else if(stack.isEmpty() || !prefs.stick.equals(item(stack)))c.fit("Возьмите в руку выбранный предмет",l,303,372,15,SEMI,AMBER);
            else if(dirty)btn("Сохранить цвета профиля",l,283,374,()->command("design",draft().encode()));
            else action("Получить номер бесплатно",l,283,374,()->{
                String id=item(stack);
                confirm("Сохранить оформление и выдать номер?",()->command("number",id+"|"+model));
                hintText="До 50 номеров на профиль. Одно название — один счётчик.";
            });
            var list=StickRegistry.rack;
            if(!list.isEmpty()){
                int i=Math.max(0,list.indexOf(selectedSerial==null?"":selectedSerial));
                String serial=list.get(i);
                c.text("Мои номера    "+(i+1)+" / "+list.size(),l,353,14,SEMI,SUB);
                btn("‹",l,370,50,()->selectedSerial=list.get(Math.floorMod(i-1,list.size())));
                btn(serial+"  ·  Копировать",l+56,370,262,()->copySerial(serial));
                btn("›",920,370,50,()->selectedSerial=list.get((i+1)%list.size()));
            }
        }
        rule(457);
        c.text("Баланс",l,493,15,MEDIUM,SUB);
        c.right(me.coins()+" PHL",R,493,16,SEMI,AMBER);
    }
    private void studio(){
        if(classic()){
            c.box(L,95,333,347,17,TRACK);
            LeagueArt.rink(c,L+20,187,293,160,alpha(c.accent,59));
            c.border(L,95,333,347,17,HAIR);
            return;
        }
        Crystal.gradient(c,L,95,333,347,22,0x91042138,0xc0060d1a);
        var clip=c.g.getClip();
        c.g.clip(rounded(L,95,333,347,22));
        boolean active=mx>L && mx<L+333 && my>=140 && my<=413 && callback==null && PulseClient.settings.motion;
        double x=motion.at("studioX",active?mx:367,367,240);
        double y=motion.at("studioY",active?my:238,238,240);
        Crystal.light(c,x,y,216,c.accent,63);
        Crystal.light(c,525,397,170,0xff85aaff,64);
        var tf=c.g.getTransform();
        c.g.rotate(-.27,398,269);
        LeagueArt.rink(c,L-29,163,395,212,alpha(WHITE,54));
        c.g.setTransform(tf);
        c.g.setClip(clip);
        c.border(L,95,333,347,22,HAIR);
    }
    private void workshop(){
        var me=self();int l=596;
        if(styleOwner!=(me==null?0:me.id()))resetStyle();
        Style s=draft();
        boolean dirty=!s.equals(currentStyle());
        studio();
        var card=gearSlot==4 && inWorld()?StickRegistry.get(minecraft.player.getMainHandItem()):null;
        if(card==null)stickChoices();
        else{
            c.center("В руке    ·    "+"NotPulse",398,122,16,SEMI,c.accent);
            c.center(card.serial(),398,490,15,SEMI,SUB);
        }
        int sticker=gearSlot==0?tryOn:equipped(0);
        int hit=stickPreview.pick(mx,my);
        int show=hit;
        if(hit!=0 && card==null && prefs.stickModel && mx>=249 && mx<549 && my>=140 && my<401){
            help.target(mx-1,my-1,2,2,mx);
            help.offer(switch(hit){
                case StickPreview.SHAFT -> "Нажмите, чтобы выбрать цвет древка.";
                case StickPreview.TAPE -> "Нажмите, чтобы выбрать цвет обмотки.";
                case StickPreview.CHARM -> "Нажмите, чтобы поменять брелок.";
                case StickPreview.COUNTER -> "Нажмите, чтобы открыть настройки счётчика голов.";
                default -> "Нажмите, чтобы изменить наклейки.";
            });
        }
        if(gearSlot==2 && palette==null && mx>=586 && mx<=976 && callback==null){
            if(my>=95 && my<169)show=StickPreview.SHAFT;
            if(my>=177 && my<250)show=StickPreview.TAPE;
            if(my>=312 && my<350)show=mx<777?StickPreview.STICKER:StickPreview.CHARM;
            if(my>=404 && my<442 && mx>=780)show=StickPreview.COUNTER;
        }
        if(card==null){
            Style shown=s;
            if(gearSlot==0 && tryOn>0){
                var f=s.finish()==null?new Finish(null,null,0,0,0,0):s.finish();
                if(f.index(-tryOn)<0 && f.count()<Finish.LIMIT){
                    var layers=new java.util.ArrayList<Finish>();
                    if(f.count()==0 && equipped(0)>0 && tryOn!=equipped(0))
                        layers.add(new Finish(StickerArt.stock(equipped(0)),null,f.x(),f.y(),f.scale(),f.angle(),f.zone(),f.face()));
                    for(int i=0;i<f.count();i++)layers.add(f.at(i));
                    layers.add(StickerArt.placement(StickerArt.stock(tryOn),layers));
                    shown=s.withFinish(f.withLayers(layers));
                }
            }else if(gearSlot==0)sticker=equipped(0);
            stickPreview.draw(c,sticker,gearSlot==1?tryOn:equipped(1),shown,show);
        }
        else stickPreview.draw(c,card.sticker(),card.charm(),card.style(),0,0,false);
        if(!prefs.stickModel)btn("Включить модель",L+17,396,299,()->{prefs.stickModel=true;save();});
        else if(card!=null)c.fit(card.style().signature(),L+17,414,295,15,SEMI,c.accent);
        else if(show!=0)c.center(switch(show){
            case StickPreview.SHAFT -> "Цвет древка";
            case StickPreview.TAPE -> "Цвет обмотки";
            case StickPreview.CHARM -> "Брелок и цепочка";
            case StickPreview.COUNTER -> "StatTrak";
            default -> "Наклейка на крюке";
        },398,414,15,SEMI,c.accent);
        else if(gearSlot==2 && inWorld() && StickRegistry.get(minecraft.player.getMainHandItem())!=null){
            btn("В руке номерная клюшка  ›",L+17,395,299,()->gearPage(4));
            tip("Сейчас вы меняете профиль. Сохраните его и перенесите оформление на номерную клюшку.");
        }else if(palette!=null)c.center((dyeGrip?"Обмотка":"Древко")+"   ·   #"+palette.hex,398,414,15,SEMI,c.accent);
        else{
            if(track)c.text("StatTrak  "+s.counter(),L+17,414,15,BOLD,AMBER);
            if(signer!=0)c.fitRight(signature,547,414,171,16,SEMI,c.accent);
            if(!track && signer==0)c.center(gearSlot==4?"Оформление для нового номера":"Выберите часть клюшки",398,414,15,SEMI,c.accent);
        }
        if(gearSlot!=2){
            btn("‹   Назад",l,96,105,()->gearPage(2));
            c.fit(switch(gearSlot){case 0->"Магазин наклеек";case 1->"Брелки";case 3->"Автографы";default->"Номер и StatTrak";},
                    l+122,115,252,19,BOLD,FG);
        }
        if(gearSlot==4){numberPage(me,dirty);return;}
        if(palette!=null)dyePage();
        else if(gearSlot==2)colorsPage();
        else if(gearSlot==3)autographs();
        else decoration(me,l);
        rule(457);
        if(me==null && !prefs.join && gearSlot==2){
            if(shaft!=prefs.localShaft || tape!=prefs.localTape || wrap!=prefs.localWrap){
                btn("Отменить",l,474,124,palette==null?this::resetStyle:this::cancelPalette);
                action("Сохранить у себя",729,474,241,()->{
                    prefs.localShaft=shaft;prefs.localTape=tape;prefs.localWrap=wrap;save();resetStyle();
                });
                tip("Эти цвета видны только вам. В PHL используются цвета профиля.");
            }else c.fit("Локальные цвета видны только вам",l,493,374,15,MEDIUM,SUB);
        }else if(me==null || !live())c.text("Для сохранения войдите в PHL",l,493,15,MEDIUM,SUB);
        else if(dirty){
            btn("Отменить",l,474,124,palette==null?this::resetStyle:this::cancelPalette);
            action("Сохранить оформление",729,474,241,()->command("design",draft().encode()));
            tip("Сохранить в профиле. Для клюшки с номером перенесите оформление в разделе «Номер и StatTrak».");
        }else if(palette!=null){
            c.fit("Перетащите маркер или введите HEX",l,493,374,15,MEDIUM,SUB);
        }else{
            if(gearSlot==0){
                action("Открыть примерку",l,474,231,this::fitStickers);
            }else if(gearSlot==1 && tryOn>0 && me.hasGear(1,tryOn)){
                btn("Подарить",l,474,176,()->giftName(tryOn));
            }else if(gearSlot==2){
                btn("Кейсы и награды",l,474,176,()->page(CASES));
                btn("Запросить автограф",780,474,190,this::askPlayer);
                return;
            }else c.fit(gearSlot==2 && holo && sticker==0 && (s.finish()==null || s.finish().sticker()==null)?"Выберите наклейку":"Оформление сохранено",l,493,218,14,MEDIUM,SUB);
            c.right(me.coins()+" PHL",R,493,16,SEMI,AMBER);
        }
    }
    private void decoration(Player me,int l){
        var finish=currentStyle().finish();
        int count=finish!=null && finish.count()>0?finish.count():equipped(0)>0?1:0;
        for(int i=0;i<4;i++){
            int n=i,y=153+i*57;
            boolean over=hot(l,y,374,51,()->tryOn=n);
            if(tryOn==i || over)c.box(l,y,374,51,10,tryOn==i?alpha(c.accent,27):HAIR);
            if(tryOn==i)c.border(l,y,374,51,10,alpha(c.accent,115));
            c.dot(l+21,y+25,6,gearSlot==0 && holo && i!=0?StickGear.foil(n,StickGear.phase()):SAMPLE[i]);
            c.text(DESIGNS[gearSlot][i],l+42,y+25,16,SEMI,FG);
            String status=equipped(gearSlot)==i?"Надето":i==0?"Снять":me!=null && me.hasGear(gearSlot,i)?"Куплено":COST[gearSlot][i]+" PHL";
            if(gearSlot==0){
                if(i==0)status=count+" / 5";
                else if(finish!=null && finish.index(-i)>=0)status="На клюшке";
            }
            c.right(status,R-17,y+25,14,SEMI,equipped(gearSlot)==i || status.equals("На клюшке")?c.accent:SUB);
        }
        int slot=gearSlot,n=tryOn,price=COST[slot][n];
        String arg=slot+":"+n;
        if(me==null)c.text("Войдите в PHL для покупки",l,413,16,MEDIUM,SUB);
        else if(slot==0 && (n==0 || me.hasGear(0,n) || count>=Finish.LIMIT)){
            boolean installed=n!=0 && (n==equipped(0) || finish!=null && finish.index(-n)>=0);
            action(n==0?"Разместить наклейки":installed?"Изменить расположение":count>=Finish.LIMIT?"Освободить место":"Примерить на клюшке",l,393,374,()->{
                fitStickers();
                if(n!=0 && (installed || count<Finish.LIMIT))extra.cases.editor.preselect(StickerArt.stock(n));
            });
        }
        else if(n==equipped(slot))c.text("Выберите украшение для примерки",l,413,15,MEDIUM,SUB);
        else if(me.hasGear(slot,n))action(n==0?"Снять":"Надеть",l,393,374,()->command("wear",arg));
        else if(me.coins()<price)c.text("Не хватает "+(price-me.coins())+" PHL",l,413,15,SEMI,AMBER);
        else action("Купить и надеть   ·   "+price+" PHL",l,393,374,()->dialog(
            "Купить «"+DESIGNS[slot][n]+"» за "+price+" PHL?","",0,"Купить",s->command("buygear",arg)));
    }
    private final StickPreview stickPreview=new StickPreview();

    private boolean arenaPage,gesturePage;
    private static final String[] TRICKS={"Случайно","Осмотр","Прокрутка","Подброс"};
    private static final String[] ACTIONS={"Осмотр 60%   ·   Прокрутка 20%   ·   Подброс 20%",
        "Поднять клюшку и рассмотреть её с двух сторон",
        "Сдвинуть хват, прокрутить клюшку и перехватить её",
        "Подкинуть клюшку с разворотом и поймать на лету"};
    private void gestures(){
        boolean model=prefs.stickModel && PulseClient.settings.motion;
        c.text("Движение по клавише "+label(look),L,111,18,SEMI,FG);
        for(int i=0;i<TRICKS.length;i++){
            int n=i,y=144+i*61;
            boolean selected=prefs.gesture==i;
            boolean over=hot(L,y,R-L,54,()->{prefs.gesture=n;save();});
            tip(ACTIONS[i]);
            double f=motion.at("gesture."+i,selected?1:0,175);
            c.box(L,y,R-L,54,10,alpha(c.raw,(int)(f*30)+(over?15:0)));
            c.dot(L+21,y+27,8,selected?c.accent:DIM);
            if(!selected)c.dot(L+21,y+27,6,0xff121820);
            c.text(TRICKS[i],L+43,y+27,17,SEMI,selected?c.accent:FG);
            c.fit(ACTIONS[i],L+209,y+27,504,15,MEDIUM,selected?FG:SUB);
        }
        rule(403);
        displayRow("Руки в анимациях",L+3,447,269,prefs.inspectHands,true,()->{prefs.inspectHands=!prefs.inspectHands;save();});
        if(!model){
            c.fit("Для трюков включите модель клюшки и плавные переходы",L+2,492,633,15,MEDIUM,AMBER);
        }else if(!inWorld())c.text("Проверить можно в игре",703,448,15,MEDIUM,SUB);
        else action("Показать   ·   "+TRICKS[prefs.gesture],714,429,256,()->{
            if(!stick(minecraft.player.getMainHandItem()))notice("Возьмите выбранный предмет");
            else {Phl.inspectNow();onClose();}
        });
    }
    private void closeArena(){
        if(arenaPage){ArenaAudio.stopPreview();arenaPage=false;focus=-1;}
    }
    private void arenaSounds(){
        boolean onAir=live() && inWorld() && self()!=null && self().ref() && match()!=null && match().active() && match().ref()==self().id();
        c.text("Сигналы матча",L,107,18,SEMI,FG);
        if(onAir)button("Остановить звук",504,88,197,2,()->signal("stop"));
        displayRow("Все звуки PHL",749,107,217,prefs.sounds,true,this::toggleAudio);
        if(!classic()){
            c.box(L-9,133,R-L+18,301,17,0x3e010918);
        }
        for(ArenaCue cue:ArenaCue.values()){
            boolean playing=ArenaAudio.previewing(cue);
            int y=134+cue.ordinal()*60;
            boolean over=hot(L-7,y,R-L+(onAir?-127:14),58,()->ArenaAudio.preview(cue));tip("Послушать сигнал на своём устройстве. Остальные игроки его не услышат.");
            double f=motion.at("cue."+cue.ordinal(),playing?1:over?.56:0,0,180);
            if(f>0)c.box(L-7,y,R-L+14,58,11,alpha(c.raw,(int)(32*f)));
            c.dot(L+21,y+29,17,playing?c.raw:alpha(c.raw,34));
            if(playing)c.box(L+16,y+24,10,10,2,foreground(c.raw));
            else{
                c.g.setColor(color(c.accent));
                c.g.fillPolygon(new int[]{L+18,L+18,L+27},new int[]{y+23,y+35,y+29},3);
            }
            c.fit(cue.title,L+57,y+19,244,16,SEMI,playing?c.accent:FG);
            c.text(cue.label,L+57,y+40,13,MEDIUM,SUB);
            ArenaWave.draw(c,cue,onAir?527:557,y+29,playing?ArenaAudio.progress():0);
            if(onAir)btn("В эфир",844,y+10,126,()->signal(cue.name().toLowerCase(Locale.ROOT)));
            else c.right(String.format(Locale.ROOT,"%.1f с",cue.duration).replace('.',','),856,y+29,14,MEDIUM,SUB);
            c.right(playing?"Стоп":"Слушать",onAir?828:R-5,y+29,15,SEMI,playing || over?c.accent:SOFT);
            if(cue!=ArenaCue.WHISTLE)c.rect(L+56,y+59,R-L-56,1,HAIR);
        }
        rule(446);
        displayRow("В голосовой чат",L+3,480,215,prefs.arenaVoice,true,()->{
            prefs.arenaVoice=!prefs.arenaVoice;
            if(!prefs.arenaVoice)ArenaVoice.stopAuto();
            save();
        });
        String issue=ArenaVoice.problem();
        String route=!prefs.arenaVoice?"Сигналы слышны только в NotPulse":!issue.isEmpty()?issue:
                ArenaVoice.sending()?"Идёт передача в Simple Voice Chat":"Старт, сирена и свисток в радиусе судьи";
        c.fitRight(route,R,480,483,15,MEDIUM,issue.isEmpty() && prefs.arenaVoice?c.accent:SUB);
    }
    private void toggleAudio(){
        prefs.sounds=!prefs.sounds;
        if(!prefs.sounds)ArenaAudio.stop();
        save();
    }
    private static final int VOLUME_START=204,VOLUME_STEP=82;
    private final int[] volumeFocus=new int[4];
    private int levelValue(int index){
        return switch(index){
            case 0->prefs.organVolume;
            case 1->prefs.arenaVolume;
            case 2->prefs.voiceVolume;
            default->prefs.hitVolume;
        };
    }
    private void setLevel(int index,int value){
        switch(index){
            case 0->prefs.organVolume=value;
            case 1->prefs.arenaVolume=value;
            case 2->prefs.voiceVolume=value;
            case 3->prefs.hitVolume=value;
        }
        redraw=0;
    }
    private void commitLevel(int index,boolean listen){
        save();
        if(listen && index==2)cue(0,0);
        if(listen && index==3)impact(0);
    }
    private void stepLevel(int index,int value){
        setLevel(index,Math.clamp(value,0,100));
        commitLevel(index,true);
    }
    private void slideVolume(double x){
        setLevel(dragging,Math.clamp((int)Math.round((x-560)*100/283),0,100));
    }
    private void level(int index,String name,String hint){
        int value=levelValue(index);
        int y=VOLUME_START+VOLUME_STEP*index;
        c.text(name,L,y-10,17,SEMI,FG);
        c.text(hint,L,y+14,14,MEDIUM,SUB);
        btn("−",504,y-19,40,()->stepLevel(index,value-5));
        volumeFocus[index]=items.size();
        boolean over=hot(552,y-20,299,40,()->commitLevel(index,true));
        btn("+",861,y-19,40,()->stepLevel(index,value+5));
        double f=motion.at("level."+index,value/100.,dragging==index?0:145);
        c.box(560,y-3,283,6,3,HAIR);
        if(f>.001)c.box(560,y-3,283*f,6,3,c.raw);
        c.dot(560+283*f,y,over || dragging==index?8:6,c.accent);
        c.right(value+"%",R,y,16,SEMI,FG);
    }
    private void levels(){
        displayRow("Звуки PHL на этом устройстве",L+3,119,R-L-7,prefs.sounds,true,this::toggleAudio);
        rule(159);
        level(0,"Начало периода","Три сигнала арены");
        level(1,"Сигналы матча","Свисток, старт и сирена");
        level(2,"Реплики","Колесо звуков");
        level(3,"Клюшка","Удар и осмотр");
    }
    void audio(){
        if(soundTab==0){arenaSounds();return;}
        if(soundTab==2){levels();return;}
        var me=self();int selected=me==null?0:Math.clamp(me.kit(),0,3);
        int pack=preview<0?selected:preview;
        c.text("Наборы",L,114,18,BOLD,FG);
        if(me!=null)c.fitRight(me.coins()+" PHL",511,114,135,15,SEMI,AMBER);
        for(int i=0;i<4;i++){
            int y=147+i*82,n=i;
            boolean over=hot(L,y,286,73,()->preview=n);
            int tint=KIT_COLORS[i];
            double strength=motion.at("pack."+n,pack==n?1:0,165);
            c.box(L,y,286,73,12,alpha(tint,(int)(12+strength*29+(over?12:0))));
            if(pack==i)c.border(L,y,286,73,12,alpha(tint,143));
            LeagueArt.glyph(c,5,L+24,y+36,tint);
            c.text(PACKS[i],L+51,y+24,17,SEMI,FG);
            c.text(THEMES[i],L+51,y+48,14,MEDIUM,SUB);
            if(i==selected)c.icon("check",489,y+36,19,tint);
        }
        int x=562;
        c.rect(540,105,1,383,HAIR);
        c.text("Колесо реплик",x,114,18,BOLD,FG);
        c.fitRight(label(voice)+"   В игре",R,114,165,14,MEDIUM,SUB);
        for(int i=0;i<4;i++){
            int y=151+55*i,n=i;
            boolean on=hot(x,y,408,50,()->{cue(pack,n);notice(prefs.sounds?VOICES[pack][n]:"Звук выключен");});
            if(on)c.box(x,y,408,50,9,HAIR);
            c.text(""+(i+1),x+12,y+25,14,SEMI,KIT_COLORS[pack]);
            c.fit(VOICES[pack][i],x+45,y+25,267,16,SEMI,FG);
            if(i==3)c.right("PHL+",R-12,y+25,14,SEMI,AMBER);
            else c.icon("arrow",R-22,y+25,14,on?c.accent:SUB);
        }
        boolean owned=pack==0 || me!=null && (me.owned()&(1<<pack))!=0;
        if(selected==pack)c.text("Выбран набор «"+PACKS[pack]+"»",x,468,16,SEMI,KIT_COLORS[pack]);
        else action(owned?"Выбрать набор":"Купить за "+(pack*10)+" PHL",x,449,408,()->{
            if(me==null){notice("Для покупки войдите в PHL");return;}
            if(owned)command("kit",""+pack);
            else dialog("Купить «"+PACKS[pack]+"» за "+pack*10+" PHL?","",0,"Купить",s->command("kit",""+pack));
        });
    }
    private void stickPage(){
        if(paintDesk!=null){
            if(state!=null && self()!=null)paintDesk.draw(c,draft(),callback==null?mx:-1,my);
            else hint("Подключаемся к лиге…",150);
            return;
        }
        if(pen!=null){
            if(palette!=null){pen.swatch(c,dyeRgb);dyePage();return;}
            if(state!=null && self()!=null)pen.draw(c,draft(),callback==null?mx:-1,my);
            else hint("Подключаемся к лиге…",150);
            return;
        }
        if(inFit()){extra.cases.draw(c);return;}
        if(workshop){workshop();return;}
        if(gesturePage){gestures();return;}
        int x=595;
        studio();
        stickChoices();
        double move=motion.at("grip",prefs.grip,245);
        var tf=c.g.getTransform();
        c.g.rotate((move-prefs.grip)*.033,398,267);
        stickPreview.draw(c,equipped(0),equipped(1),currentStyle());
        c.g.setTransform(tf);
        c.fit(prefs.stickModel?"Хват · "+StickMotion.GRIPS[prefs.grip]:"Модель выкл.",L+17,414,144,15,SEMI,SUB);
        btn("Оформление",L+167,395,151,()->sub(0));
        c.text("Положение клюшки",x,118,18,BOLD,FG);
        for(int i=0;i<5;i++){
            int n=i,l=x+i%3*128,y=148+i/3*48;
            button(StickMotion.GRIPS[i],l,y,119,prefs.grip==i?1:0,()->Phl.selectGrip(n));
        }
        displayRow("Модель клюшки",x+2,272,367,prefs.stickModel,true,()->{prefs.stickModel=!prefs.stickModel;save();});
        c.rect(x,301,R-x,1,HAIR);
        c.text("Бросок",x,340,16,SEMI,SOFT);
        btn(!prefs.animation?"Обычный удар":prefs.shot==0?"Щелчок":"Кистевой",754,321,216,Phl::shotStyle);
        LeagueArt.glyph(c,10,943,340,SUB);
        c.text("Предмет",x,398,16,SEMI,SOFT);
        c.fitRight(DEFAULT_STICK.equals(prefs.stick)?"Каменный меч":prefs.stick,R,398,258,15,MEDIUM,FG);
        if(inWorld())btn("Назначить предмет",x,464,179,()->{
            var stack=minecraft.player.getMainHandItem();
            if(stack.isEmpty()){notice("Возьмите предмет в основную руку");return;}
            chooseStick(item(stack));notice("Предмет выбран");
        });
        else c.text("Выбор в игре",x,483,14,MEDIUM,SUB);
        btn("Каменный меч",786,464,184,()->{chooseStick(DEFAULT_STICK);notice("Выбран каменный меч");});
    }
    private void displayRow(String title,int x,int y,int width,boolean on,boolean enabled,Runnable action){
        boolean over=enabled && hot(x-8,y-22,width+16,44,action);
        if(over)tip(HelpBubble.phl(title));
        if(!enabled && mx>=x-8 && mx<x+width+8 && my>=y-22 && my<y+22){
            help.target(x,y-22,width,44,mx);help.offer(title.equals("След шайбы")?"Сначала включите шайбу.":"Сначала включите табло матча вверху слева.");
        }
        String id="display."+x+"."+y;
        double hover=motion.at(id+".hover",over?1:0,0,135);
        if(hover>0)c.box(x-8,y-22,width+16,44,9,alpha(WHITE,(int)(hover*20)));
        double t=motion.at(id,on?1:0,175);
        boolean master=y==111;
        c.fit(title,x,y,width-48,master?19:16,master?BOLD:MEDIUM,enabled?FG:SUB);
        if(classic()){
            int color=Motion.tint(0xff58636d,c.raw,t);
            c.box(x+width-40,y-11,40,22,11,enabled?color:alpha(color,94));
            c.dot(x+width-29+18*t,y,8,enabled?Motion.tint(WHITE,foreground(c.raw),t):SUB);
        }else{
            Crystal.toggle(c,x+width-42,y,t,hover,enabled);
        }
    }
    private void globalDisplay(Consumer<Settings> update){
        if(!PulseClient.changeDisplay(update)){notice("Не удалось сохранить настройки");return;}
        if(parent instanceof PulseScreen editor)editor.syncDisplay(update);
    }
    private boolean sampleBoard;
    private void displayPage(){
        var o=prefs.overlay;
        int left=318,right=601,wide=R-right;
        if(classic()){
            c.rect(575,99,1,397,HAIR);
        }else{
            c.box(L-11,89,left+22,420,19,0x3e010918);
            c.box(right-11,89,wide+22,420,19,0x3e010918);
        }
        displayRow("Табло матча",L,111,left,prefs.board,true,()->{prefs.board=!prefs.board;save();});
        c.rect(L,138,left,1,HAIR);

        displayRow("Названия команд",L,168,left,o.teams,prefs.board,()->{o.teams=!o.teams;save();});
        displayRow("Счёт",L,219,left,o.score,prefs.board,()->{o.score=!o.score;save();});
        displayRow("Таймер",L,270,left,o.clock,prefs.board,()->{o.clock=!o.clock;save();});
        displayRow("Период и статус",L,321,left,o.period,prefs.board,()->{o.period=!o.period;save();});
        displayRow("Подсказки клавиш",L,372,left,o.bindings,prefs.board,()->{o.bindings=!o.bindings;save();});
        displayRow("Подписи реплик",L,423,left,o.lines,prefs.board,()->{o.lines=!o.lines;save();});
        displayRow("Штрафы",L,474,left,o.bench,prefs.board,()->{o.bench=!o.bench;save();});

        var s=PulseClient.settings;
        c.text("В игре",right,111,19,BOLD,FG);
        btn(sampleBoard?"‹   Эффекты":"Пример табло",809,92,161,()->sampleBoard=!sampleBoard);
        c.rect(right,138,wide,1,HAIR);
        displayRow("CPS других игроков",right,168,wide,s.showOthers,true,()->globalDisplay(v->v.showOthers=!s.showOthers));
        displayRow("Шайба",right,219,166,s.puck,true,()->globalDisplay(v->v.puck=!s.puck));
        displayRow("След шайбы",right+188,219,wide-188,s.puckTrail,s.puck,()->globalDisplay(v->v.puckTrail=!s.puckTrail));
        displayRow("Физика льда",right+188,270,wide-188,s.iceFx,true,()->globalDisplay(v->v.iceFx=!s.iceFx));
        displayRow("Обводка лодки",right,270,166,s.boatOutline,true,()->globalDisplay(v->v.boatOutline=!s.boatOutline));
        c.rect(right,302,wide,1,HAIR);
        if(!sampleBoard){
            displayRow("Видеть чужие клюшки",right,330,wide,prefs.otherSticks,true,()->{
                prefs.otherSticks=!prefs.otherSticks;save();
            });
            displayRow("Показывать мою клюшку другим",right,376,wide,prefs.shareStick,true,()->{
                prefs.shareStick=!prefs.shareStick;save();refreshClubs();
            });
            c.rect(right,403,wide,1,HAIR);
            displayRow("Эффект при голе",right,430,wide,prefs.goalExplosion,true,()->{
                prefs.goalExplosion=!prefs.goalExplosion;if(!prefs.goalExplosion)GoalExplosion.disable();save();
            });
            displayRow("Повтор гола",right,480,157,prefs.autoReplay,true,()->{
                prefs.autoReplay=!prefs.autoReplay;GoalReplay.reset();save();
            });
            if(inWorld() && prefs.goalExplosion && !ReplayBridge.active()){
                btn("Проверить эффект",789,461,181,()->{
                    GoalExplosion.preview(minecraft);onClose();
                });
            }else c.fitRight(!prefs.goalExplosion?"Эффект выключен":"Проверка в игре",R,480,182,14,MEDIUM,SUB);
            return;
        }
        c.text("Пример табло судьи",right,331,16,SEMI,SUB);
        var sample=o.select(true,"Север","Юг","2  :  1","04:32",2,"Игра",
                label(timer)+"   Пауза       "+label(homeGoal)+"   Гол дома       "+label(awayGoal)+"   Гол гостей","Север     Вперёд, ребята!");
        if(o.bench)sample=sample.withBench("Штраф   Frost  00:47");
        if(!prefs.board || sample.height()==0){
            c.center(!prefs.board?"Табло скрыто":"Все элементы скрыты",right+wide/2,418,16,MEDIUM,SUB);
        }else{
            var transform=c.g.getTransform();
            c.g.translate(right+(wide-sample.width())/2,347);
            MatchOverlayPainter.draw(c,sample);
            c.g.setTransform(transform);
        }
    }
    void target(){
        tx=285+(int)(Math.random()*618);ty=206+(int)(Math.random()*230);
        targetAt=System.nanoTime();
    }
    void startAim(){attempt=points=0;totalMs=0;gameMode=1;target();}
    void games(){
        if(gameMode==0){
            icon("game",286,169,72,A);
            c.text("Попади в шайбу",351,147,23,BOLD,FG);
            c.text("Десять попыток на точность и реакцию",351,184,15,MEDIUM,SUB);
            action("Начать",814,152,156,this::startAim);
            rule(221);
            icon("dragon",286,284,64,c.accent);
            c.text("Драконьи шахматы",351,267,23,BOLD,FG);
            c.text("Захват короны на поле 6 × 6 против бота",351,304,15,MEDIUM,SUB);
            action("Сыграть",814,266,156,()->{board=new DragonBoard();from=-1;gameMode=2;});
            rule(346);
            c.box(257,398,7,37,3,c.accent);c.box(305,420,7,37,3,B);c.dot(289,420,6,WHITE);
            c.text("Пинг-понг",351,395,23,BOLD,FG);
            c.text("Онлайн 1 × 1   ·   До пяти очков",351,433,15,MEDIUM,SUB);
            action("Найти игру",814,378,156,()->extra.join(""));
            btn("По нику",814,428,156,()->dialog("С кем сыграть?","",16,"Ждать",extra::join));
            return;
        }
        if(gameMode==1){
            title("Попади в шайбу",110);
            c.right("Попадания   "+points+" / "+attempt,R,110,16,SEMI,c.accent);
            c.box(L,150,R-L,317,46,0xff152735);
            c.rect(600,151,2,315,0x88fa8078);
            circle(601,308,46,0x8895dbff);
            if(attempt<10){
                hot(L,150,R-L,317,()->{
                    long ms=(System.nanoTime()-targetAt)/1_000_000;
                    if(Math.hypot(mx-tx,my-ty)<=27){points++;sound("hit1",.5f);}
                    totalMs+=ms;attempt++;target();
                });
                c.dot(tx,ty,27,c.accent);c.dot(tx,ty,23,INK);icon("game",tx,ty,26,FG);
            }else{
                c.center(points+" / 10      "+totalMs/10+" мс",601,282,30,BOLD,FG);
                action("Ещё раз",517,339,168,this::startAim);
            }
            btn("К мини-играм",L,477,144,()->gameMode=0);
            return;
        }
        int start=238,top=111,d=63;
        String[] pieces={"","crown","dragon","rook","pawn"};
        for(int i=0;i<36;i++){
            int col=i%6,row=i/6,id=i,x=start+col*d,y=top+row*d;
            int piece=board.cells[i];
            boolean over=hot(x,y,d,d,()->{
                if(board.winner!=0 || board.turn!=1)return;
                if(piece>0){from=id;return;}
                if(board.move(from,id)){from=-1;botAt=System.nanoTime()+425_000_000L;sound("hit0",.3f);}
            });
            c.box(x,y,d-1,d-1,5,from==i?alpha(c.accent,85):i==board.last?alpha(A,65):over?0x35ffffff:(row+col)%2==0?0xff253440:0xff16202c);
            if(piece!=0)icon(pieces[Math.abs(piece)],x+31,y+31,39,piece>0?c.accent:B);
            if(board.turn==1 && board.legal(from,i)){
                if(piece==0)c.dot(x+31,y+31,5,c.accent);else c.border(x+2,y+2,58,58,7,c.accent);
            }
        }
        c.text("Драконьи шахматы",657,134,22,BOLD,FG);
        String result=switch(board.winner){case 1->"Вы победили";case -1->"Бот победил";case 2->"Ничья";default->board.turn==1?"Ваш ход":"Бот думает…";};
        c.text(result,657,182,18,SEMI,c.accent);
        String[] rules={"Заберите корону соперника.","Корона ходит на одну клетку.","Дракон прыгает буквой Г или", "на 1–2 клетки по диагонали.","Ладья ходит по прямой.","Пешка идёт вперёд и бьёт наискось.","На краю она становится драконом."};
        for(int i=0;i<rules.length;i++)c.fit(rules[i],657,229+i*26,310,15,MEDIUM,SOFT);
        btn("Заново",657,449,138,()->{board=new DragonBoard();from=-1;});
        btn("К мини-играм",807,449,162,()->gameMode=0);
    }
    private void draw(){
        items.clear();help.begin();
        long ns=System.nanoTime();
        motion.begin(ns,PulseClient.settings.motion);
        reveal=motion.at("open",1,0,230);
        sheetActive=callback!=null;
        if(tipGame!=0){tipMenu();return;}
        if(quick){
            c.box(320,94,360,400,24,0xec090f16);
            int chosen=self()==null?0:Math.clamp(self().kit(),0,3);
            c.center((live()?"Реплики":"Прослушивание")+"    /    "+PACKS[chosen],500,135,18,SEMI,FG);
            wheel(500,295,chosen);
        }else{
            nav();
            var transform=c.g.getTransform();
            var composite=c.g.getComposite();
            double shift=PulseClient.settings.motion && change!=0?Math.pow(1-Math.clamp((ns-change)/210e6,0,1),3):0;
            boolean direct=tab==STICK && (dyeDrag!=0 || pen!=null || paintDesk!=null || inFit()) || tab==CASES && extra.cases.section==2;
            if(direct)shift=0;
            faceOffset=direct?0:14*direction*shift+7*(1-reveal);
            c.g.translate(0,faceOffset);
            c.g.setComposite(java.awt.AlphaComposite.SrcOver.derive((float)(1-.62*shift)));
            if(!extra.draw(c,my) && !desk.draw(c,inWorld()))switch(tab){
                case DAILY->daily.draw(c);
                case MARKET->market.draw(c);
                case CASES->extra.cases.draw(c);
                case 0->matchPage();case 1->ice();case 2->playerPage();case 3->profile();
                case 4->historyPage();case SOUND->audio();case 6->games();case 8->displayPage();case STICK->stickPage();case TOP->ranks.draw(c);
            }
            c.g.setTransform(transform);c.g.setComposite(composite);
            footer();
            if(callback!=null){
                sheetActive=false;
                double t=PulseClient.settings.motion?Math.pow(1-Math.clamp((ns-sheetSince)/190e6,0,1),3):0;
                c.g.setComposite(java.awt.AlphaComposite.SrcOver.derive((float)(1-.62*t)));
                popup();
            }else help.draw(c,W,H,ns);
        }
    }
    @Override public void tick(){
        super.tick();
        if(ReplayBridge.active() || !lobby && !inWorld()){minecraft.gui.setScreen(null);return;}
        if(exit!=0 && System.nanoTime()-exit>=125_000_000L){minecraft.gui.setScreen(parent);return;}
        if(gameMode==2 && board.turn==-1 && board.winner==0 && System.nanoTime()>=botAt){board.answer();redraw=0;}
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float dt){
        if(minecraft.level==null)extractPanorama(g,dt);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta){
        if(minecraft.gui.overlay()!=null || !lobby && !inWorld())return;
        int x=(int)((mouseX*gui-x0)/zoom),y=(int)((mouseY*gui-y0)/zoom);
        long nowNs=System.nanoTime();
        if(nowNs>=redraw || extra.locker && extra.cases.moving() || extra.overlay() && tab==6 && nowNs>=redraw-96_000_000L || tab==SOUND && soundTab==0 && ArenaAudio.progress()>0 && nowNs>=redraw-75_000_000L || motion.moving() || change!=0 && nowNs-change<230_000_000L || mx!=x || my!=y || tex.needsSize(w,h)){
            mx=x;my=y;
            try(var canvas=tex.begin(w,h,PulseClient.settings.accentArgb())){
                c=canvas;c.g.scale(zoom,zoom);
                c.g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                draw();
            }
            if(quick || classic())tex.upload();else tex.uploadMenu(c.raw);
            redraw=callback!=null && nowNs-sheetSince<195_000_000L && PulseClient.settings.motion?0:nowNs+120_000_000L;
        }
        float alpha=exit==0?1:(float)Math.clamp(1-(nowNs-exit)/125e6,0,1);
        if(!quick && classic())graphics.fill(0,0,width,height,PulseCanvas.alpha(BLACK,(int)(alpha*72)));
        if(quick)tex.blit(graphics,x0,y0,gui);
        else tex.menu(graphics,x0,y0,gui,PulseClient.settings,mouseX/(double)width,mouseY/(double)height,(float)(alpha*(.54+.46*reveal)));
        if(callback==null && !quick && (!extra.face.isEmpty() || !extra.comparison.visible.isEmpty()) && exit==0 && tipGame==0){
            var pose=graphics.pose();
            pose.pushMatrix();
            pose.scale(1f/gui);
            pose.translate((float)x0,(float)y0);
            pose.scale((float)zoom);
            pose.translate(0,(float)faceOffset);
            if(!extra.face.isEmpty())PlayerCard.portrait(graphics,extra.face);
            else extra.comparison.portraits(graphics);
            pose.popMatrix();
        }
        if(callback==null)GoalReplay.draw(graphics,minecraft,x0);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(exit!=0)return true;
        if(paintDesk!=null && callback==null && (e.button()==InputConstants.MOUSE_BUTTON_LEFT || e.button()==InputConstants.MOUSE_BUTTON_RIGHT) &&
                paintDesk.down((e.x()*gui-x0)/zoom,(e.y()*gui-y0)/zoom,e.button()==InputConstants.MOUSE_BUTTON_RIGHT)){redraw=0;focus=-1;return true;}
        if(pen!=null && palette==null && callback==null && (e.button()==InputConstants.MOUSE_BUTTON_LEFT || e.button()==InputConstants.MOUSE_BUTTON_RIGHT) &&
                pen.down((e.x()*gui-x0)/zoom,(e.y()*gui-y0)/zoom,e.button()==InputConstants.MOUSE_BUTTON_RIGHT)){redraw=0;return true;}
        if(fitting() && callback==null &&
                (e.button()==InputConstants.MOUSE_BUTTON_LEFT || e.button()==InputConstants.MOUSE_BUTTON_RIGHT) &&
                extra.cases.editor.down((e.x()*gui-x0)/zoom,(e.y()*gui-y0)/zoom,e.button()==InputConstants.MOUSE_BUTTON_RIGHT,twice)){
            redraw=0;focus=-1;return true;
        }
        if(e.button()!=InputConstants.MOUSE_BUTTON_LEFT)return false;
        mx=(e.x()*gui-x0)/zoom;my=(e.y()*gui-y0)/zoom;focus=-1;
        if(palette!=null && callback==null && mx>=589 && mx<=977){
            dyeDrag=my>=130 && my<=310?1:my>=316 && my<=346?2:0;
            if(dyeDrag!=0){pickDye(mx,my);return true;}
        }
        if(tab==STICK && !inFit() && pen==null && paintDesk==null && workshop && gearSlot!=4 && callback==null && mx>=249 && mx<549 && my>=140 && my<401){
            int part=stickPreview.pick(mx,my);
            if(part!=0){selectPart(part);return true;}
        }
        if(quick && tipGame==0){int choice=sector(mx,my);if(choice>=0)sendVoice(choice);return true;}
        if(tab==SOUND && soundTab==2 && callback==null && mx>=552 && mx<=851){
            for(int i=0;i<4;i++)if(Math.abs(my-VOLUME_START-i*VOLUME_STEP)<=20){
                dragging=i;focus=volumeFocus[i];slideVolume(mx);return true;
            }
        }
        for(var item:items)if(item.over(mx,my)){
            motion.press(mx,my);item.fn.run();redraw=0;return true;
        }
        if(finding && mx>=233 && mx<=767 && my>=128 && my<=175){field.clickAt(mx-277,twice);redraw=0;return true;}
        if(finding && (mx<206 || mx>794 || my<51 || my>535)){closeDialog();return true;}
        if(!finding && field!=null && mx>=274 && mx<=724 && my>=248 && my<=295){
            field.clickAt(mx-287,twice);redraw=0;
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(tipGame!=0){page=Math.max(0,page-(int)Math.signum(dy));redraw=0;return true;}
        if(finding){chosen=Math.clamp(chosen-(int)Math.signum(dy),0,Math.max(0,hits.size()-1));redraw=0;return true;}
        if(fitting() && callback==null && extra.cases.editor.wheel((x*gui-x0)/zoom,(y*gui-y0)/zoom,dy)){
            redraw=0;return true;
        }
        return super.mouseScrolled(x,y,dx,dy);
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(dyeDrag!=0 && palette!=null && callback==null){
            pickDye((e.x()*gui-x0)/zoom,(e.y()*gui-y0)/zoom);return true;
        }
        if(paintDesk!=null && callback==null && paintDesk.drag((e.x()*gui-x0)/zoom,(e.y()*gui-y0)/zoom)){redraw=0;return true;}
        if(pen!=null && palette==null && callback==null && pen.drag((e.x()*gui-x0)/zoom,(e.y()*gui-y0)/zoom)){redraw=0;return true;}
        if(fitting() && callback==null && extra.cases.editor.drag((e.x()*gui-x0)/zoom,(e.y()*gui-y0)/zoom)){redraw=0;return true;}
        if(dragging<0)return super.mouseDragged(e,dx,dy);
        slideVolume((e.x()*gui-x0)/zoom);
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(dyeDrag!=0 && e.button()==InputConstants.MOUSE_BUTTON_LEFT){
            dyeDrag=0;return true;
        }
        if(paintDesk!=null)paintDesk.release();
        if(pen!=null)pen.release();
        extra.cases.editor.release();
        if(dragging<0 || e.button()!=InputConstants.MOUSE_BUTTON_LEFT)return super.mouseReleased(e);
        slideVolume((e.x()*gui-x0)/zoom);
        commitLevel(dragging,true);dragging=-1;
        return true;
    }
    @Override public boolean charTyped(CharacterEvent e){
        if(field==null || exit!=0)return false;
        focus=-1;redraw=0;
        return field.charTyped(e);
    }
    @Override public boolean keyPressed(KeyEvent key){
        redraw=0;
        if(exit!=0)return true;
        if(callback==null && !quick && key.hasControlDown() && key.key()==InputConstants.KEY_K){findAction();return true;}
        if(!quick && (callback==null || finding) && key.hasControlDown() && key.key()>=InputConstants.KEY_1 && key.key()<=InputConstants.KEY_3)
            return favorite(key.key()-InputConstants.KEY_1);
        if(finding){
            if(key.isEscape()){closeDialog();return true;}
            if(key.isConfirmation()){if(!hits.isEmpty())go(hits.get(chosen));return true;}
            if(key.isUp() || key.isDown() || key.isCycleFocus()){
                if(!hits.isEmpty())chosen=Math.floorMod(chosen+(key.isUp() || key.hasShiftDown()?-1:1),hits.size());
                return true;
            }
            if(key.isPaste())field.insertText(minecraft.keyboardHandler.getClipboard().strip());
            else field.keyPressed(key);
            return true;
        }
        if(quick && tipGame==0 && key.key()>=InputConstants.KEY_1 && key.key()<=InputConstants.KEY_4){
            sendVoice(key.key()-InputConstants.KEY_1);return true;
        }
        if(tab==CASES && key.key()==InputConstants.KEY_SPACE && callback==null && extra.cases.skip())return true;
        if(key.isEscape() && callback!=null){closeDialog();return true;}
        if(pen!=null && callback==null && key.hasControlDown() && (key.key()==InputConstants.KEY_Z || key.key()==InputConstants.KEY_Y)){
            pen.history(key.key()==InputConstants.KEY_Y || key.hasShiftDown());return true;
        }
        if(paintDesk!=null && callback==null && key.hasControlDown() && (key.key()==InputConstants.KEY_Z || key.key()==InputConstants.KEY_Y)){
            paintDesk.history(key.key()==InputConstants.KEY_Y || key.hasShiftDown());return true;
        }
        if(key.isEscape() && palette!=null){cancelPalette();return true;}
        if(key.isEscape() && paintDesk!=null){leavePaint();return true;}
        if(key.isEscape() && pen!=null){leavePen();return true;}
        if(key.isEscape() && inFit()){closeFit();return true;}
        if(key.isEscape() && tipGame!=0){onClose();return true;}
        if(key.isEscape() && GoalReplay.active()){GoalReplay.skip();return true;}
        if(key.isEscape() && extra.back())return true;
        if(key.isEscape() && tab==TOP && ranks.back()){focus=-1;return true;}
        if(key.isEscape() && sampleBoard){sampleBoard=false;focus=-1;return true;}
        if(key.isEscape() && desk.close()){focus=-1;return true;}
        if(key.isEscape() && (tab==STICK && (!workshop || gearSlot!=2) || tab==SOUND && soundTab!=0)){sub(0);return true;}
        if(key.isEscape() && teamEditor!=null){exitPack();return true;}
        if(tab==SOUND && soundTab==2 && callback==null && focus>=0
                && (key.key()==InputConstants.KEY_LEFT || key.key()==InputConstants.KEY_RIGHT)){
            for(int i=0;i<4;i++)if(volumeFocus[i]==focus){
                stepLevel(i,levelValue(i)+(key.key()==InputConstants.KEY_LEFT?-5:5));
                return true;
            }
        }
        if(key.isCycleFocus() && !items.isEmpty()){
            focus=Math.floorMod(focus+(key.hasShiftDown()?-1:1),items.size());return true;
        }
        if(key.isSelection() && focus>=0 && focus<items.size()){items.get(focus).fn.run();return true;}
        if(callback!=null){
            if(key.isConfirmation())submit();
            else if(field!=null){
                if(key.isPaste())field.insertText(minecraft.keyboardHandler.getClipboard().strip());
                else if(!secret || !key.isCut() && !key.isCopy())field.keyPressed(key);
            }
            return true;
        }
        return super.keyPressed(key);
    }
    @Override public void onClose(){
        if(confirmDiscard(this::onClose))return;
        if(quick || !PulseClient.settings.motion)minecraft.gui.setScreen(parent);
        else if(exit==0)exit=System.nanoTime();
    }
    @Override public void removed(){extra.reset();if(dragging>=0){save();dragging=-1;}closeArena();closeDialog();exitPack();tex.close();super.removed();}
    @Override public boolean isPauseScreen(){return false;}
}
