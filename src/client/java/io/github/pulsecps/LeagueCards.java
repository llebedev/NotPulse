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
    static void profile(LeaguePlus page,PulseCanvas c,Profile p){
        var u=page.u;
        Result r=p.stats();
        Career h=p.career();
        Crystal.gradient(c,L,148,290,359,20,0xff293c4a,0xff101b26);
        c.border(L,148,290,359,20,alpha(c.raw,143));
        for(int i=0;i<4;i++){
            int x=301+17*i;
            c.g.setColor(new java.awt.Color(alpha(c.raw,22+i*12),true));
            c.g.fillPolygon(new int[]{x,x+12,x+72,x+60},new int[]{282,282,149,149},4);
        }
        c.box(380,169,108,108,9,0xff0f1b24);
        c.text("OVR",255,179,15,BOLD,c.accent);
        c.fit(p.overall()>0?""+p.overall():"—",250,222,107,55,BOLD,FG);
        c.fit(r==null?"PHL":Rankings.ROLES[r.position()],255,263,113,17,SEMI,SOFT);
        c.fit(p.name(),253,309,246,28,BOLD,FG);
        c.fit((p.tag().isBlank()?"":"["+p.tag()+"]  ")+(p.plus()?"PHL+    ":"")+
            (p.registered()?p.online()?"В сети":"Не в сети":"Без клиента PHL"),254,340,248,15,SEMI,p.online()?c.accent:SUB);
        c.rect(252,362,250,1,HAIR);
        if(r!=null){
            boolean goalie=r.position()==2;
            String[] labels=goalie?new String[]{"КН","Отбито","Пропущено"}:new String[]{"Голы","Передачи","Место"};
            String[] vals=goalie?new String[]{r.coefficient(),""+r.saves(),""+r.conceded()}:new String[]{""+r.goals(),""+r.assists(),"#"+r.place()};
            for(int i=0;i<3;i++){
                c.fit(labels[i],249+i*87,388,82,14,MEDIUM,SOFT);
                c.fit(vals[i],249+i*87,421,79,25,BOLD,c.accent);
            }
            c.fit(goalie?"Голы   "+r.goals()+"     Передачи   "+r.assists()+"     #"+r.place():
                r.position()==0?"OVR выше за голы":"OVR выше за передачи",250,472,252,15,MEDIUM,SOFT);
        }else c.fit("Статист ещё не добавил показатели игрока.",252,400,249,16,MEDIUM,SUB);
        c.text("Карьера",550,167,23,BOLD,FG);
        if(p.registered() && self()!=null && !p.name().equalsIgnoreCase(self().name()))
            u.btn("Автограф",826,147,144,()->u.confirm("Попросить автограф у "+p.name()+"?",()->command("askink",p.name())));
        String[] labels={"Игры","Победы","Серия","MVP","Похвалы"};
        int[] values={h==null?0:h.games(),h==null?p.wins():h.wins(),h==null?0:h.streak(),h==null?0:h.mvp(),p.praised()};
        for(int i=0;i<5;i++){
            c.fit(labels[i],550+i*86,211,79,14,MEDIUM,SUB);
            c.fit(""+values[i],550+i*86,241,78,23,SEMI,FG);
        }
        if(h==null)return;
        c.fit("Дебют   "+date(h.debut())+"    ·    Команд за карьеру   "+h.teams().size(),550,276,420,15,MEDIUM,SOFT);
        c.rect(550,299,420,1,HAIR);
        c.text("История переходов",550,329,18,SEMI,FG);
        int pages=(h.total()+4)/5;
        if(pages>1){
            if(h.page()>0)u.btn("‹",823,310,40,()->{page.careerPage=h.page()-1;refreshClubs();});
            c.center((h.page()+1)+" / "+pages,896,329,14,MEDIUM,SUB);
            if(h.page()+1<pages)u.btn("›",930,310,40,()->{page.careerPage=h.page()+1;refreshClubs();});
        }
        int y=369;
        if(h.moves().isEmpty())c.text("Переходов пока нет",550,y,16,MEDIUM,SUB);
        for(Move event:h.moves()){
            String label=switch(event.kind()){case "join"->"Вступил";case "leave"->"Вышел";case "closed"->"Клуб закрыт";default->"В составе";};
            c.text(date(event.at()),550,y,14,MEDIUM,SUB);
            c.fit(event.label(),655,y,190,16,SEMI,FG);
            c.fitRight(label,R,y,118,14,SEMI,event.kind().equals("join")?c.accent:SOFT);
            y+=32;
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
