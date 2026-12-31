package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Only the visible skaters get skin draws. The forecast always covers the entire roster. */
final class TeamCompare {
    static final float SCALE=106f/278;
    private static final int COUNT=3;
    private final int[] pages=new int[2];
    record Face(String name,int x,float y){}
    final List<Face> visible=new ArrayList<>(2*COUNT);
    private String note="";
    void reset(){pages[0]=pages[1]=0;note="";}
    String hint(){return note;}

    void portraits(GuiGraphicsExtractor graphics){
        var pose=graphics.pose();
        for(var f:visible){
            pose.pushMatrix();
            pose.translate(f.x,f.y);
            pose.scale(SCALE);
            pose.translate(-PlayerCard.X,-PlayerCard.Y);
            PlayerCard.portrait(graphics,f.name);
            pose.popMatrix();
        }
    }
    private static Club find(int id){
        if(directory!=null)for(var club:directory)if(club.id()==id)return club;
        return null;
    }
    private void cycle(LeaguePlus page,int side,int dir){
        List<Club> list=directory;
        if(list==null || list.size()<2)return;
        int n=list.indexOf(find(side==0?page.first:page.second));
        int next=list.get(Math.floorMod(n+dir,list.size())).id();
        if(next==(side==0?page.second:page.first)){
            int temp=page.first;page.first=page.second;page.second=temp;
            reset();
        }else{
            if(side==0)page.first=next;else page.second=next;
            pages[side]=0;
        }
        refreshClubs();
    }
    private static boolean current(LeaguePlus page,Forecast f){
        if(f==null)return false;
        if(!page.bets)return f.ids()[0]==page.first && f.ids()[1]==page.second;
        return f.ids()[0]==0 && match()!=null && match().active()
            && match().home().equals(f.names()[0]) && match().away().equals(f.names()[1]);
    }
    void draw(LeaguePlus page,PulseCanvas c){
        note="";
        var u=page.u;
        if(!page.bets){
            if(directory==null || directory.size()<2){
                u.hint(directory==null?"Загружаем команды…":"Для сравнения нужны две команды",250);return;
            }
            if(find(page.first)==null || find(page.second)==null){
                page.first=directory.getFirst().id();
                if(self()!=null)for(var club:directory){
                    if(club.names().stream().anyMatch(self().name()::equalsIgnoreCase)){page.first=club.id();break;}
                }
                page.second=directory.get(page.first==directory.getFirst().id()?1:0).id();
                reset();refreshClubs();
            }
        }else if(match()==null || !match().active()){u.hint("Матч завершён",252);return;}
        var f=state.forecast();
        if(!current(page,f)){u.hint("Считаем прогноз…",278);return;}
        if(!f.hasLineups()){u.hint("Обновите сервер PHL",250);return;}
        int share=f.home();
        int other=Math.abs((c.accent>>16&255)-255)<42 && (c.accent>>8&255)>128?A:AMBER;
        for(int i=0;i<2;i++){
            int side=i,x=L+390*i,logo=x+43,ink=i==0?c.accent:other;
            var squad=f.lineups()[i];
            if(!page.bets){
                u.btn("‹",x,114,34,()->cycle(page,side,-1));
                u.btn("›",x+314,114,34,()->cycle(page,side,1));
            }
            if(squad.club()>0)u.shop.crest(c,squad.club(),logo,97,68);
            else{
                LeagueArt.glyph(c,2,logo+34,114,ink);
                c.center(Support.tag(f.names()[i]),logo+34,149,18,BOLD,ink);
            }
            c.fit(f.names()[i],x+119,115,187,22,BOLD,FG);
            c.fit("Elo "+f.elo()[i]+"   ·   "+f.wins()[i]+" / "+f.games()[i]+" побед",x+119,148,189,14,MEDIUM,SOFT);
            c.fit("OVR   "+squad.rating(),x+3,277,125,18,BOLD,ink);
            c.fitRight("С рейтингом   "+squad.rated()+" / "+squad.players().size(),x+345,277,206,14,MEDIUM,SOFT);
            roster(page,c,squad,i,x);
        }
        c.center("VS",601,133,18,BOLD,SUB);
        c.text(share+"%",L,207,38,BOLD,c.accent);
        c.fitRight((100-share)+"%",R,207,146,38,BOLD,other);
        c.center("Шансы на победу",601,f.hasRatings()?191:202,18,BOLD,FG);
        if(f.hasRatings())c.center("Только Elo   "+f.base()+"%  /  "+(100-f.base())+"%",601,217,14,MEDIUM,SUB);
        double split=(R-L)*share/100.;
        c.box(L,237,split-2,8,4,c.accent);
        c.box(L+split+2,237,R-L-split-2,8,4,other);
        c.rect(601,262,1,242,HAIR);
        String source=f.fixture()?"Заявка на матч":"Составы клубов";
        String model=f.hasRatings()?"Elo и средний OVR":"Только Elo";
        if(!f.hasRatings() && Math.min(f.games()[0],f.games()[1])==0)model="Мало данных";
        note=source+"    ·    "+model+"    ·    Личные встречи   "+f.head()[0]+" – "+f.head()[1];
    }
    private void roster(LeaguePlus page,PulseCanvas c,Lineup squad,int side,int x){
        var list=squad.players();var u=page.u;
        if(list.isEmpty()){
            LeagueArt.glyph(c,2,x+174,358,SUB);
            c.center("Состав пока пуст",x+174,394,16,MEDIUM,SUB);return;
        }
        int count=(list.size()+COUNT-1)/COUNT;
        int n=pages[side]=Math.clamp(pages[side],0,count-1);
        int start=n*COUNT,end=Math.min(list.size(),start+COUNT);
        for(int j=start;j<end;j++){
            var player=list.get(j);
            int left=x+(3-(end-start))*60+1+(j-start)*120;
            boolean over=u.hot(left,298,106,162,()->page.show(player.name()));
            double hover=u.heat("lineup."+side+"."+j,over);
            float top=301-(float)(hover*5);
            PlayerCard.miniature(c,player,left,top,hover);
            visible.add(new Face(player.name(),left,top));
            if(over)u.tip(player.name()+"   ·   "+(player.overall()==0?"Пока нет OVR":"OVR "+player.overall())+"   ·   Открыть профиль");
        }
        if(count>1){
            if(n>0)u.btn("‹",x,473,47,()->pages[side]=n-1);
            c.center((n+1)+" / "+count,x+173,492,15,SEMI,SOFT);
            if(n<count-1)u.btn("›",x+300,473,47,()->pages[side]=n+1);
        }else c.center("Нажмите на карточку игрока",x+174,491,14,MEDIUM,SUB);
    }
}
