package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;

final class GoalDesk {
    private final PhlScreen u;
    int page;
    private int roster;
    private GoalRow selected;
    GoalDesk(PhlScreen screen){u=screen;}
    void reset(){selected=null;page=roster=0;}
    boolean back(){if(selected==null)return false;selected=null;return true;}
    private String label(GoalRow g){
        return "№ "+g.game()+"    ·    "+(g.period()==4?"ОТ":g.period()+" период")+"    "+duration(Math.max(0,g.elapsed()-(g.period()-1)*420));
    }
    void draw(PulseCanvas c){
        u.btn("‹   Назад",L,94,126,u.extra::back);
        c.text("Авторы голов",382,113,21,BOLD,FG);
        var desk=state==null?null:state.goalDesk();
        if(self()==null || !self().canAssign()){u.hint("Нужен доступ статиста",225);return;}
        if(desk==null || desk.page()!=Math.min(page,Math.max(0,(desk.total()-1)/6))){u.hint("Загружаем голы…",214);return;}
        page=desk.page();
        if(selected!=null){picker(c,selected);return;}
        if(desk.total()==0){u.title("Нет голов для записи",254);u.hint("Здесь появятся голы, которые отметит судья.",302);return;}
        int pages=(desk.total()+5)/6;
        if(page>0)u.btn("‹",772,94,46,()->{page--;refreshClubs();});
        c.center((page+1)+" / "+pages,871,113,15,SEMI,SUB);
        if(page+1<pages)u.btn("›",924,94,46,()->{page++;refreshClubs();});
        int y=149;
        for(var g:desk.rows()){
            u.rule(y);
            c.text(label(g),L,y+19,15,SEMI,FG);
            c.text(g.expires()==0?"Матч идёт":"До "+u.stamp(g.expires()),L,y+41,13,MEDIUM,SUB);
            c.fit(g.team(),465,y+30,183,16,SEMI,SOFT);
            var who=g.players().stream().filter(p->p.uid()==g.author()).findFirst();
            c.fit(who.map(Candidate::name).orElse("Без автора"),657,y+30,164,15,SEMI,who.isPresent()?FG:SUB);
            u.button(who.isPresent()?"Исправить":"Назначить",833,y+11,137,who.isPresent()?0:1,()->{selected=g;roster=0;});
            y+=61;
        }
    }
    private void picker(PulseCanvas c,GoalRow g){
        c.fit(label(g)+"    /    "+g.team(),L,169,530,18,SEMI,FG);
        int pages=Math.max(1,(g.players().size()+9)/10);
        if(roster>0)u.btn("‹",771,150,46,()->roster--);
        if(pages>1)c.center((roster+1)+" / "+pages,870,169,14,SEMI,SUB);
        if(roster+1<pages)u.btn("›",924,150,46,()->roster++);
        for(int i=0;i<10 && i+roster*10<g.players().size();i++){
            var p=g.players().get(roster*10+i);
            boolean on=p.uid()==g.author();
            u.button(p.name()+(p.tracking()?"    ·    StatTrak":""),L+i%2*375,207+i/2*47,362,on?1:0,()->{
                if(on){back();return;}
                u.confirm("Записать гол на "+p.name()+"?",()->save(g,p.uid()));
            });
        }
        if(g.author()!=0)u.btn("Снять авторство",L,465,202,()->u.confirm("Оставить гол без автора?",()->save(g,0)));
        c.fitRight("StatTrak отмечен у тех, кто держал клюшку со счётчиком.",R,484,511,14,MEDIUM,SUB);
    }
    private void save(GoalRow g,int uid){
        command("author",g.event()+"|"+g.version()+"|"+uid);
        selected=null;
    }
}
