package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

final class LeaguePlus {
    private final PhlScreen u;
    final Cases cases;
    String name="";
    Match report;
    int page;
    boolean locker,export,bets,authors;
    final GoalDesk goals;
    private boolean playing;
    private String foe="";
    private CompletableFuture<Table> move;
    private Table frame;
    private long next,arrived;
    private double latency;
    private String error="";
    LeaguePlus(PhlScreen ui){u=ui;cases=new Cases(u);goals=new GoalDesk(u);}
    Map<String,Object> query(){
        if(authors)return Map.of("goalDesk",Map.of("page",goals.page));
        if(!name.isEmpty())return Map.of("profile",name);
        if(report!=null)return Map.of("protocolView",Map.of("game",report.id(),"page",page,"export",export));
        if(locker && cases.section==2 && cases.editor.picking)return Map.of("collection",cases.editor.page,"decals",true);
        if(u.inMarket())return Map.of("market",u.market.query());
        if(locker && cases.tools==2)return Map.of("collection",cases.page,"decals",true);
        if(locker)return Map.of("collection",cases.page);
        if(u.needsInk())return Map.of("inkArt",true);
        return Map.of();
    }
    void show(String nick){name=nick;refreshClubs();}
    void show(Match game){report=game;page=0;refreshClubs();}
    boolean back(){
        if(authors){if(!goals.back())authors=false;return true;}
        if(bets){bets=false;return true;}
        if(playing){leave();return true;}
        if(!name.isEmpty()){name="";return true;}
        if(report!=null){report=null;export=false;return true;}
        if(u.inMarket())return u.market.back();
        return locker && cases.back();
    }
    void reset(){bets=authors=false;goals.reset();if(playing)leave();name="";report=null;export=false;locker=false;cases.reset();}
    boolean overlay(){return authors || bets || !name.isEmpty() || report!=null || playing;}
    boolean draw(PulseCanvas c,double mouse){
        if(!overlay())return false;
        if(authors){goals.draw(c);return true;}
        if(bets){u.daily.bets(c);return true;}
        if(playing){pong(c,mouse);return true;}
        u.btn("‹   Назад",L,94,121,this::back);
        if(state==null){u.hint("Войдите в лигу",189);return true;}
        if(!name.isEmpty()){
            var p=state.profile();
            if(p==null || !p.name().equalsIgnoreCase(name)){u.hint("Загружаем профиль…",189);return true;}
            c.fitRight(String.join("   /   ",p.clubs()),R,113,558,16,SEMI,SUB);
            c.box(L,156,R-L,151,18,TRACK);
            c.dot(315,230,51,alpha(c.raw,30));
            c.center(name.substring(0,1).toUpperCase(java.util.Locale.ROOT),315,230,49,BOLD,c.accent);
            c.fit((p.tag().isBlank()?"":"["+p.tag()+"]  ")+p.name(),394,202,402,30,BOLD,FG);
            c.text((p.plus()?"PHL+    ·    ":"")+(p.registered()?p.online()?"В сети":"Не в сети":"Без клиента PHL"),394,244,16,SEMI,p.online()?c.accent:SUB);
            c.text(p.wins()+" побед    ·    "+p.praised()+" похвал",394,274,15,MEDIUM,SOFT);
            if(p.registered() && self()!=null && !p.name().equalsIgnoreCase(self().name()))
                u.btn("Автограф",810,212,137,()->u.confirm("Попросить автограф у "+name+"?",()->command("askink",p.name())));
            Result r=p.stats();
            if(r==null){u.hint("Статист ещё не добавил показатели игрока.",361);return true;}
            c.text(Rankings.ROLES[r.position()]+"    /    № "+r.place(),L,351,21,BOLD,FG);
            String[] labels={"Голы","Передачи","КН","Пропущено","Отбито"};
            String[] vals={""+r.goals(),""+r.assists(),r.coefficient(),""+r.conceded(),""+r.saves()};
            u.rule(382);
            for(int i=0;i<(r.position()==2?5:2);i++){
                c.text(labels[i],L+151*i,414,15,MEDIUM,SUB);c.text(vals[i],L+151*i,458,28,BOLD,c.accent);
            }
            return true;
        }
        if(match()!=null && report.id()==match().id())report=match();
        var result=state.report();
        c.fit("№ "+report.id()+"    "+report.home()+"   —   "+report.away(),381,114,470,18,SEMI,FG);
        if(report.scored(self()))c.right(report.score()[0]+" : "+report.score()[1],R,114,24,BOLD,c.accent);
        if(result==null || report.id()!=result.game()){u.hint("Загружаем протокол…",196);return true;}
        if(result.total()==0)u.hint("Для этого матча события не записаны.",200);
        int y=172;
        for(var e:result.events()){
            u.rule(y-21);
            c.text(e.period()==4?"ОТ":"П"+e.period(),L,y,14,SEMI,SUB);
            c.text(duration(Math.max(0,e.elapsed()-(e.period()-1)*420)),L+46,y,15,BOLD,c.accent);
            c.fit(e.kind(),L+119,y,191,15,SEMI,FG);
            if(e.side()>=0)c.fit(report.team(e.side()),L+317,y,139,14,SEMI,e.side()==0?A:B);
            c.fitRight(e.info(),R,y,270,14,MEDIUM,SOFT);
            y+=43;
        }
        c.text("Событий   "+result.total()+"     ·     Новые сверху",L,487,15,MEDIUM,SUB);
        if(!report.active())u.btn("Сохранить TXT",550,468,188,()->{export=true;refreshClubs();});
        if(result.page()>0)u.btn("‹",772,468,49,()->{page=result.page()-1;refreshClubs();});
        c.center((result.page()+1)+" / "+Math.max(1,(result.total()+6)/7),869,487,15,SEMI,FG);
        if((result.page()+1)*7<result.total())u.btn("›",921,468,49,()->{page=result.page()+1;refreshClubs();});
        return true;
    }
    void complete(){
        if(!export || report==null || state.report()==null || state.report().game()!=report.id() || state.report().allEvents()==null)return;
        export=false;
        MatchLog.save(state,report);
    }
    boolean special(PulseCanvas c,Match m,boolean judge){
        if(!m.phase().equals("otwait") && !m.phase().equals("shoot") && !(m.shootWin()||m.bonusWin()))return false;
        if(!judge && self().ref() && m.side(self().id())<0 && (state.player(m.ref())==null || !state.player(m.ref()).online())){
            u.action("Принять судейство",L,308,216,()->command("take",""));return true;
        }
        boolean review=m.phase().equals("review");
        if(m.phase().equals("otwait")){
            u.title("Дальше — овертайм 2×2",322);
            u.hint("5 минут до первого гола. При ничьей начнётся серия буллитов.",363);
            if(judge)for(int i=0;i<2;i++){
                int n=i;
                if(m.score()[i]>0)u.btn("− Гол   "+m.team(i),L+268*i,395,252,()->command("undo",""+n));
            }
        }else{
            u.title(review?"Проверка результата":(m.bonusShot()?"Штрафной бросок":"Бросок "+m.roundNo())+"   ·   "+m.team(m.nextSide()),314);
            if(!review)u.hint(m.until()>0?"На попытку 30 секунд. По истечении времени засчитывается промах.":"Поставьте лодку в центр поля. Вратарь может выходить из ворот.",352);
            if(judge){
                if(review)u.action("Утвердить счёт",L,383,184,()->u.confirm("Завершить матч и выдать награды?",()->command("finish","")));
                else if(m.until()>0){
                    u.action("Гол",L,383,137,()->command("shot","1"));
                    u.btn("Мимо",L+150,383,137,()->command("shot","0"));
                }else u.action("Начать попытку",L,383,184,()->command("readyshot",""));
                if(m.redoBonus())u.btn("Вернуть попытку",432,383,179,()->command("unshot",""));
                if(m.tries()!=null && !m.bonusShot() && m.tries().length>0){
                    if(m.until()==0)u.btn("Вернуть попытку",432,383,179,()->command("unshot",""));
                    int n=m.tries().length;
                    c.right("Дом",697,390,13,MEDIUM,A);c.right("Гости",697,412,13,MEDIUM,B);
                    for(int i=Math.max(0,n-12-n%2);i<n;i++){
                        c.dot(719+32*((i-Math.max(0,n-12-n%2))/2),390+i%2*22,6,m.tries()[i]>0?c.accent:CORAL);
                    }
                }
            }else u.hint(review?"Судья проверяет итог":"По три броска, затем по одному до победы. Первыми бросают хозяева.",406);
        }
        u.btn("Составы",L,462,155,()->u.page(2));
        if(judge){
            u.btn("Сирена",400,462,106,()->signal("horn"));
            u.btn("Свисток",517,462,114,Phl::signal);
            u.btn("Стоп звук",642,462,148,()->signal("stop"));
            u.button("Аннулировать",804,462,166,2,()->u.confirm("Аннулировать матч?",()->command("cancel","")));
        }
        return true;
    }
    void join(String nick){
        if(!live()){notice("Войдите в лигу");return;}
        if(!nick.matches("[A-Za-z0-9_]{0,16}") || nick.equalsIgnoreCase(self().name())){notice("Укажите ник соперника");return;}
        foe=nick;frame=null;playing=true;error="";
        move=paddle("join",500,foe);next=System.nanoTime();
    }
    private void leave(){
        playing=false;
        if(move!=null)move.whenComplete((v,e)->paddle("exit",500,""));
        else paddle("exit",500,"");
        move=null;frame=null;
    }
    private void pong(PulseCanvas c,double mouse){
        long ns=System.nanoTime();
        double pos=Math.clamp((mouse-152)/303,.12,.88);
        if(move!=null && move.isDone()){
            try{
                frame=move.join();latency=Math.clamp((ns-next)/2e9,0,.115);arrived=ns;
                if(frame.status().equals("exit"))error="Поиск завершён";
            }catch(Exception e){error="Связь прервалась";}
            move=null;
        }
        boolean end=!error.isEmpty() || frame!=null && frame.status().equals("done");
        if(!end && move==null && ns-next>85_000_000L){move=paddle("move",(int)(pos*1000),foe);next=ns;}
        c.box(L,152,R-L,303,18,0xc309202a);
        for(int y=161;y<451;y+=17)c.rect(600,y,2,8,HAIR);
        c.border(L,152,R-L,303,18,alpha(c.raw,85));
        c.g.draw(new java.awt.geom.Ellipse2D.Double(537,240,128,128));
        if(frame!=null && frame.names()!=null){
            c.fit(frame.names()[0],L,114,275,21,BOLD,frame.side()==0?c.accent:FG);
            c.fitRight(frame.names()[1],R,114,275,21,BOLD,frame.side()==1?c.accent:FG);
            c.center(frame.score()[0]+"    :    "+frame.score()[1],601,114,29,BOLD,FG);
            for(int i=0;i<2;i++)c.box(i==0?247:943,152+(i==frame.side()?pos:frame.pads()[i])*303-36,12,72,6,i==frame.side()?c.accent:B);
            double dt=Math.clamp(latency+(ns-arrived)/1e9-frame.delay(),0,.22);
            if(!end)c.dot(L+738*Math.clamp(frame.x()+dt*frame.vx(),.035,.965),152+303*Math.clamp(frame.y()+dt*frame.vy(),.022,.978),7,WHITE);
        }else u.title("Пинг-понг    /    1 × 1",114);
        if(end || frame==null || frame.names()==null){
            c.box(338,263,525,80,15,0xee101c25);
            c.center(!error.isEmpty()?error:end?frame.done():foe.isEmpty()?"Ищем второго игрока…":"Ждём "+foe,601,303,21,BOLD,FG);
        }
        u.hint("Двигайте мышь вверх и вниз. Игра до 5 очков.",489);
        if(end)u.action("Ещё раз",680,470,123,()->join(foe));
        u.btn("Выйти",819,470,151,this::leave);
    }
}