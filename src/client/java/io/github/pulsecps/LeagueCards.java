package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;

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
}
