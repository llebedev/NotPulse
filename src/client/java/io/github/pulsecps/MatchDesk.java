package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.Phl.*;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlScreen.*;
import java.util.ArrayList;

/** Referee and spectator views share the same server-sampled clock. */
final class MatchDesk {
    private int benchId,ballotId,offset,selected,seconds=60;
    private static final String[] FOULS={"Подножка","Задержка","Толчок","Грубость"};
    private String reason=FOULS[0];
    private final PhlScreen ui;
    MatchDesk(PhlScreen ui){this.ui=ui;}
    boolean close(){
        boolean open=benchId!=0 || ballotId!=0;
        benchId=ballotId=selected=offset=0;
        seconds=60;reason=FOULS[0];
        return open;
    }
    void complete(String op){
        if(op.equals("penalty") || op.equals("release") || op.equals("reterm")){selected=0;seconds=60;reason=FOULS[0];offset=0;}
    }
    void header(boolean matchTab){
        var m=match();
        if(benchId!=0 || ballotId!=0)ui.btn("‹  Назад",569,22,179,this::close);
        else if(matchTab && m!=null && m.hasBench()){
            int n=m.serving(state.now(),now()).size();
            ui.button("Штрафы"+(n>0?"   ·   "+n:""),569,22,179,n>0?1:0,()->benchId=m.id());
        }
    }
    void invite(Match m,int x,int y,int w){
        var b=m.ballot();
        double remain=b.until()-now();
        String label=remain>0?(b.mine()!=0?"Голос принят":b.eligible()?"Выбрать MVP":"MVP матча")+"   ·   "+duration(remain)
                :b.winners().isEmpty()?"MVP не выбран":"MVP   ·   "+state.name(b.winners().getFirst())+
                (b.winners().size()>1?"  +"+(b.winners().size()-1):"");
        ui.button(label,x,y,w,remain>0 && b.mine()==0 && b.eligible()?1:0,()->{offset=0;ballotId=m.id();});
    }
    boolean draw(PulseCanvas c,boolean inWorld){
        if(benchId==0 && ballotId==0)return false;
        if(!live() || state==null)return close();
        if(benchId!=0){
            var m=match();
            if(m.id()!=benchId || !m.hasBench())return close();
            bench(c,m,inWorld && m.ref()==state.me() && self().ref());
        }else{
            Match m=match().id()==ballotId?match():state.history().stream().filter(g->g.id()==ballotId).findFirst().orElse(null);
            if(m==null || m.ballot()==null)return close();
            ballot(c,m);
        }
        return true;
    }
    private void pages(PulseCanvas c,int count,int size){
        int pages=Math.max(1,(count+size-1)/size);
        offset=Math.clamp(offset,0,pages-1);
        if(pages==1)return;
        c.right((offset+1)+" / "+pages,852,110,14,SEMI,SUB);
        ui.btn("‹",868,91,46,()->offset=Math.floorMod(offset-1,pages));
        ui.btn("›",924,91,46,()->offset=(offset+1)%pages);
    }
    private void ballot(PulseCanvas c,Match m){
        Ballot b=m.ballot();
        boolean open=now()<b.until();
        ui.title("MVP матча   /   № "+m.id(),109);
        String status=open?"Осталось   "+duration(b.until()-now()):b.total()==0?"Никто не проголосовал":
                b.winners().isEmpty()?"Подводим итоги":b.winners().size()>1?"Победителей   "+b.winners().size():"MVP   "+state.name(b.winners().getFirst());
        c.fit(status,475,109,312,17,SEMI,AMBER);
        ui.hint("Голосов   "+b.total()+"     /     "+(b.mine()!=0?"Ваш выбор — "+state.name(b.mine()):
                !open?"Голосование завершено":b.eligible()?"Один голос за любого игрока, кроме себя":"Голосуют участники и зрители матча"),151);
        pages(c,Math.max(m.teams().get(0).size(),m.teams().get(1).size()),6);
        for(int side=0;side<2;side++){
            int x=L+378*side,col=side==0?A:B;
            c.fit(m.team(side),x,193,349,18,BOLD,col);
            var team=m.teams().get(side);
            for(int j=0;j<6 && offset*6+j<team.size();j++){
                int id=team.get(offset*6+j),y=216+j*50;
                boolean winner=b.winners().contains(id);
                c.box(x,y,360,43,9,alpha(winner?AMBER:col,winner?37:16));
                c.fit(state.name(id),x+14,y+21,207,16,SEMI,FG);
                boolean own=id==state.me() || id<0 && state.name(id).equalsIgnoreCase(self().name());
                if(open && b.eligible() && b.mine()==0 && !own)
                    ui.btn("Выбрать",x+228,y+2,126,()->ui.chooseMvp(m,id));
                else c.right(winner?"MVP":id==b.mine()?"Ваш выбор":own?"Вы":"",x+345,y+21,14,BOLD,winner?AMBER:c.accent);
            }
        }
    }
    private void bench(PulseCanvas c,Match m,boolean judge){
        double t=now();
        var penalties=m.serving(state.now(),t);
        var ids=new ArrayList<Integer>();
        for(var p:penalties)ids.add(p.player());
        if(judge)for(var side:m.teams())for(int id:side)if(!ids.contains(id))ids.add(id);
        if(!ids.contains(selected))selected=0;
        ui.title("Штрафная скамейка",109);
        c.fit(m.label()+"   ·   "+duration(m.remaining(t))+"     /     Штрафов   "+penalties.size(),487,109,300,16,SEMI,c.accent);
        pages(c,ids.size(),6);
        ui.hint(judge?"Выберите игрока. Время штрафа идёт только во время игры.":"Штрафы отсчитываются по игровому времени.",151);
        if(ids.isEmpty())ui.title("На скамейке никого нет",226);
        if(judge)c.rect(600,186,1,313,HAIR);
        for(int i=0;i<6 && offset*6+i<ids.size();i++){
            int id=ids.get(offset*6+i),y=182+i*54,col=m.side(id)==0?A:B;
            var p=penalties.stream().filter(a->a.player()==id).findFirst().orElse(null);
            int w=judge?348:R-L;
            boolean over=judge && ui.hot(L,y,w,49,()->selected=id);
            c.box(L,y,w,49,9,alpha(col,id==selected?47:over?30:14));
            if(id==selected)c.border(L,y,w,49,9,col);
            c.fit(state.name(id),L+14,y+24,189,16,SEMI,col);
            if(!judge)c.fit(m.team(m.side(id)),L+217,y+24,186,15,MEDIUM,SUB);
            if(p!=null){
                c.right(duration(p.left(m,state.now(),t)),L+w-12,y+24,19,BOLD,AMBER);
                if(!judge)c.fit(p.reason(),L+421,y+24,228,15,MEDIUM,FG);
            }else c.fitRight(m.team(m.side(id)),L+w-12,y+24,124,14,MEDIUM,SUB);
        }
        if(!judge)return;
        int x=624,id=selected;
        c.fit(id==0?"Новый штраф":state.name(id),x,203,339,19,BOLD,FG);
        for(var p:penalties)if(p.player()==id){
            c.fit(p.reason(),x,252,338,17,MEDIUM,SUB);
            c.text(duration(p.left(m,state.now(),t)),x,307,37,BOLD,AMBER);
            c.text("Назначено   "+duration(p.seconds()),x,353,15,MEDIUM,SUB);
            ui.btn("Изменить срок",x,404,346,()->ui.editPenalty(m,p));
            ui.btn("Снять штраф",x,455,346,()->ui.confirm("Снять штраф с "+state.name(id)+"?",()->command("release",""+id,m.id())));
            return;
        }
        int[] presets={30,60,120};
        for(int i=0;i<3;i++){
            int sec=presets[i];ui.button(duration(sec),x+i*81,237,75,seconds==sec?1:0,()->seconds=sec);
        }
        boolean custom=seconds!=30 && seconds!=60 && seconds!=120;
        ui.button(custom?duration(seconds):"Другое",x+243,237,103,custom?1:0,
                ()->ui.dialog("Длительность в секундах, от 1 до 600",""+seconds,3,"Выбрать",s->{
                    if(s.matches("[0-9]{1,3}") && Integer.parseInt(s)>0 && Integer.parseInt(s)<=600)seconds=Integer.parseInt(s);
                    else notice("Введите число от 1 до 600");
                }));
        for(int i=0;i<4;i++){
            String f=FOULS[i];
            ui.button(f,x+i%2*177,294+i/2*46,169,f.equals(reason)?1:0,()->reason=f);
        }
        ui.btn(java.util.List.of(FOULS).contains(reason)?"Своя причина":reason,x,386,346,()->ui.dialog("Причина штрафа","",38,"Выбрать",s->reason=s));
        if(id!=0)ui.action("Назначить   ·   "+duration(seconds),x,455,346,()->command("penalty",id+"|"+seconds+"|"+reason,m.id()));
        else c.text("Сначала выберите игрока слева",x,474,15,MEDIUM,SUB);
    }
}
