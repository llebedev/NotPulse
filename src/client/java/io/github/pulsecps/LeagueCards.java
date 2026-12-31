package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;
import java.util.List;

final class LeagueCards {
    private static String date(double at){
        return at<=0?"—":java.time.Instant.ofEpochSecond((long)at).atZone(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }
    static void card(LeaguePlus page,PulseCanvas c,Profile p){
        page.face=p.name();
        PlayerCard.draw(c,p,page.u.cardLight());
    }
    static void profile(LeaguePlus page,PulseCanvas c,Profile p){
        var u=page.u;
        card(page,c,p);
        int x=548;
        var s=CardRating.series(p.overall());
        var r=p.stats();var h=p.career();
        String tag=p.tag().isBlank()?"":"["+p.tag()+"]  ";
        boolean ask=p.registered() && self()!=null && !p.name().equalsIgnoreCase(self().name());
        String tier=s.title+"    /    "+(r==null?"Пока нет OVR":Rankings.ROLES[r.position()]+"   #"+r.place());
        c.fit(tier,x,115,ask?266:420,21,BOLD,s.text);
        if(ask)u.btn("Автограф",830,96,140,()->u.confirm("Попросить автограф у "+p.name()+"?",()->command("askink",p.name())));
        String club=p.clubs().isEmpty()?"Без команды":String.join("   /   ",p.clubs());
        c.fit(tag+club,x,157,273,17,SEMI,FG);
        c.fitRight((p.plus()?"PHL+   ":"")+(p.registered()?p.online()?"В сети":"Не в сети":"Без клиента PHL"),R,157,145,14,SEMI,p.online()?c.accent:SUB);
        c.rect(x,182,R-x,1,HAIR);
        if(h==null){u.hint("Загружаем профиль…",269);return;}
        c.text("Карьера",x,210,20,BOLD,FG);
        c.fitRight("Дебют   "+date(h.debut()),R,210,230,15,MEDIUM,SOFT);
        boolean goalie=r!=null && r.position()==2;
        String[] values={h.games()==0?"—":Math.round(100.*h.wins()/h.games())+"%",
            ""+h.streak(),""+h.teams().size(),goalie?""+h.mvp():r==null?"—":""+(r.goals()+r.assists()),""+p.praised()};
        String[] keys={"Доля побед","Лучшая серия","Команд",goalie?"MVP":"Гол + пас","Похвалы"};
        int[] offset=goalie?new int[]{0,99,212,296,351,434}:new int[]{0,117,242,338,434};
        for(int i=0;i<offset.length-1;i++){
            int width=offset[i+1]-offset[i]-11;
            c.fit(values[i],x+offset[i],253,width,25,BOLD,i==0 && h.games()>0?c.accent:FG);
            c.fit(keys[i],x+offset[i],282,width,14,MEDIUM,SUB);
        }
        c.rect(x,306,R-x,1,HAIR);
        c.text("История переходов",x,336,18,SEMI,FG);
        int pages=(h.total()+4)/5;
        if(pages>1){
            if(h.page()>0)u.btn("‹",823,317,40,()->{page.careerPage=h.page()-1;refreshClubs();});
            c.center((h.page()+1)+" / "+pages,896,336,14,MEDIUM,SUB);
            if(h.page()+1<pages)u.btn("›",930,317,40,()->{page.careerPage=h.page()+1;refreshClubs();});
        }
        if(h.moves().isEmpty()){
            LeagueArt.glyph(c,2,x+14,383,SUB);
            c.text("Переходов пока нет",x+39,383,16,MEDIUM,SOFT);
        }
        int y=374;
        if(h.moves().size()>1)c.rect(x+6,y,1,31*(h.moves().size()-1),0x51d4e4f2);
        for(Move event:h.moves()){
            boolean join=event.kind().equals("join");
            String label=switch(event.kind()){case "join"->"Вступил";case "leave"->"Вышел";case "closed"->"Клуб закрыт";default->"В составе";};
            c.dot(x+6.5,y,6,0xff15212f);
            c.dot(x+6.5,y,3.8,join?c.accent:SUB);
            if(!join)c.dot(x+6.5,y,2,0xff15212f);
            c.fit(event.label(),x+24,y,175,16,SEMI,FG);
            c.fit(label,x+210,y,104,14,MEDIUM,join?c.accent:SOFT);
            c.fitRight(date(event.at()),R,y,105,14,MEDIUM,SUB);
            y+=31;
        }
    }
    private static Club find(int id){
        for(Club club:directory)if(club.id()==id)return club;
        return null;
    }
    private static void cycle(LeaguePlus page,int side,int dir){
        List<Club> list=directory;
        if(list==null || list.size()<2)return;
        int n=list.indexOf(find(side==0?page.first:page.second));
        int next=list.get(Math.floorMod(n+dir,list.size())).id();
        if(next==(side==0?page.second:page.first)){
            int temp=page.first;page.first=page.second;page.second=temp;
        }else if(side==0)page.first=next;else page.second=next;
        refreshClubs();
    }
    static void compare(LeaguePlus page,PulseCanvas c){
        var u=page.u;
        c.center("Шансы на победу",601,113,22,BOLD,FG);
        if(directory==null || directory.size()<2){u.hint(directory==null?"Загружаем команды…":"Для сравнения нужны две команды",250);return;}
        if(find(page.first)==null || find(page.second)==null){
            page.first=directory.getFirst().id();
            if(self()!=null)for(var club:directory)if(club.names().stream().anyMatch(self().name()::equalsIgnoreCase)){page.first=club.id();break;}
            page.second=directory.get(page.first==directory.getFirst().id()?1:0).id();
            refreshClubs();
        }
        c.center("VS",601,179,16,BOLD,SUB);
        for(int i=0;i<2;i++){
            int side=i,x=L+400*i;
            u.btn("‹",x,160,40,()->cycle(page,side,-1));
            u.btn("›",x+298,160,40,()->cycle(page,side,1));
            c.fit(find(i==0?page.first:page.second).name(),x+56,179,230,20,SEMI,FG);
        }
        var f=state.forecast();
        if(f==null || f.ids()[0]!=page.first || f.ids()[1]!=page.second){u.hint("Считаем прогноз…",278);return;}
        int share=f.home();
        c.text(share+"%",L,247,42,BOLD,c.accent);
        c.fitRight((100-share)+"%",R,247,144,42,BOLD,AMBER);
        c.center("Прогноз Elo",601,250,16,SEMI,SUB);
        double split=(R-L)*share/100.;
        c.box(L,288,split-2,9,4,c.accent);c.box(L+split+2,288,R-L-split-2,9,4,AMBER);
        int[][] data={f.elo(),f.games(),f.wins(),f.head()};
        String[] titles={"Рейтинг Elo","Игры","Победы","Победы в личных встречах"};
        for(int i=0;i<4;i++){
            int y=329+39*i;
            c.text(""+data[i][0],L,y,18,SEMI,FG);
            c.center(titles[i],601,y,16,MEDIUM,SOFT);
            c.fitRight(""+data[i][1],R,y,180,18,SEMI,FG);
        }
        c.center(Math.min(f.games()[0],f.games()[1])<5?"Мало данных. До пяти игр оценка ближе к 50%.":"Оценка по результатам матчей. Состав и ставки не учитываются.",601,492,15,MEDIUM,SUB);
    }
}
