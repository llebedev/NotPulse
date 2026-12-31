package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;

final class DailyDesk {
    private static final int[] STAKES={5,10,20,50};
    private final PhlScreen u;
    private int matchId=-1,side=-1,stake=5;
    private String pair="";

    DailyDesk(PhlScreen u){this.u=u;}
    void draw(PulseCanvas c){
        if(!live() || self()==null || state.daily()==null){
            u.title(prefs.join?"Загружаем задания…":"Войдите в PHL",146);return;
        }
        Daily d=state.daily();
        int seconds=Math.max(0,(int)(d.reset()-now()));
        c.text("Сегодня",L,111,21,BOLD,FG);
        c.right("До смены   "+seconds/3600+" ч "+seconds/60%60+" мин",R,111,14,MEDIUM,SUB);
        int y=164;
        for(var t:d.tasks()){
            boolean ready=t.amount()>=t.goal();
            String label=switch(t.code()){
                case "play"->"Сыграть матч";
                case "goals"->"Забить две шайбы";
                case "win"->"Выиграть матч";
                case "vote"->"Выбрать MVP";
                case "praise"->"Похвалить игрока";
                case "pick"->"Сделать ставку";
                case "right"->"Угадать победителя";
                default->t.code();
            };
            boolean social=t.code().equals("vote") || t.code().equals("praise");
            if(u.hot(L,y-21,R-L,40,()->{if(!ready && social)u.page(4);else if(!ready && (t.code().equals("pick") || t.code().equals("right")))u.bets();})){
                c.box(L,y-21,R-L,40,9,HAIR);
                u.tip(social?"Откройте список игроков после матча.":t.code().equals("pick") || t.code().equals("right")?
                    "Зачтём после финала, если были ставки на обе команды. При возврате задание не засчитывается.":
                    "Зачтём после финала, если вы были онлайн в составе команды. Автора гола указывает статист.");
            }
            c.fit(label,L+8,y,321,16,SEMI,t.claimed()?SUB:FG);
            c.box(570,y-3,130,6,3,TRACK);
            if(t.amount()>0)c.box(570,y-3,130*Math.min(1.,t.amount()/(double)t.goal()),6,3,ready?c.accent:SOFT);
            c.center(t.amount()+" / "+t.goal(),751,y,14,MEDIUM,ready?c.accent:SUB);
            c.right(t.claimed()?"Получено":"+"+t.prize()+" PHL",R-8,y,14,SEMI,t.claimed()?SUB:ready?c.accent:AMBER);
            c.rect(L,y+21,R-L,1,HAIR);
            y+=43;
        }
        if(d.ready()>0)u.action("Забрать "+d.ready()+" PHL",L,467,215,()->command("tasks",""+d.day()));
        else c.text("Смена в 00:00 МСК",L,486,15,MEDIUM,SUB);
        c.right(self().coins()+" PHL",R,486,17,BOLD,AMBER);
        u.btn("К ставкам",517,467,165,u::bets);
    }
    void bets(PulseCanvas c){
        u.btn("‹   К матчу",L,94,152,u.extra::back);
        if(!live() || self()==null || state.daily()==null){u.hint("Войдите в PHL",208);return;}
        c.fitRight(self().coins()+" PHL",626,113,216,18,SEMI,c.accent);
        Match game=match();
        Daily d=state.daily();
        if(game!=null && game.active()){
            c.text("Матч №"+game.id(),L,185,16,SEMI,SUB);
            Forecast f=state.forecast();
            boolean same=f!=null && f.ids()[0]==0 && game.home().equals(f.names()[0]) && game.away().equals(f.names()[1]);
            int inset=0;
            if(same && f.hasLineups() && f.lineups()[0].club()>0 && f.lineups()[1].club()>0){
                inset=56;
                for(int i=0;i<2;i++)u.shop.crest(c,f.lineups()[i].club(),L,211+i*82,44);
            }
            c.fit(game.home(),L+inset,233,284-inset,27,BOLD,FG);
            c.text("против",L,274,16,MEDIUM,SUB);
            c.fit(game.away(),L+inset,315,284-inset,27,BOLD,FG);
            if(same){
                c.fitRight(f.home()+"%",615,233,94,26,BOLD,c.accent);
                c.fitRight((100-f.home())+"%",615,315,94,26,BOLD,AMBER);
                c.fit(f.hasRatings()?"Elo и составы":"Прогноз Elo",L,357,155,15,MEDIUM,SUB);
                if(f.hasLineups())u.btn("Сравнить составы",409,338,207,u.extra::compareTeams);
            }
            if(game.phase().equals("announced")){
                long a=d.pools()[0],b=d.pools()[1];
                c.text("Общий банк   "+(a+b)+" PHL",L,398,17,SEMI,SOFT);
                c.box(L,428,383,7,3,TRACK);
                if(a>0)c.box(L,428,383.*a/(a+b),7,3,c.accent);
                if(b>0)c.box(L+383.*a/(a+b),428,383.*b/(a+b),7,3,AMBER);
                c.fit(game.home(),L,460,181,14,SEMI,c.accent);
                c.fitRight(game.away(),L+383,460,181,14,SEMI,AMBER);
            }
        }else c.text("Ждём анонса матча",L,235,23,BOLD,FG);
        c.rect(650,98,1,405,HAIR);
        odds(c,d,game);
    }
    private void odds(PulseCanvas c,Daily d,Match game){
        int x=672,w=298;
        c.text("Ставка на матч",x,111,20,BOLD,FG);
        boolean open=game!=null && game.phase().equals("announced");
        if(game!=null && (matchId!=game.id() || !pair.equals(game.home()+"|"+game.away()))){
            matchId=game.id();pair=game.home()+"|"+game.away();side=-1;stake=5;
        }
        if(!open && (game==null || !game.active() || d.stake()==0)){
            c.text("Ставки закрыты",x,163,17,SEMI,FG);
            c.text("Зрители выбирают победителя",x,197,15,MEDIUM,SUB);
            c.text("между анонсом и подготовкой",x,221,15,MEDIUM,SUB);
            c.text("первого периода.",x,245,15,MEDIUM,SUB);

        }else{
            int chosen=d.stake()>0?d.side():side;
            for(int i=0;i<2;i++){
                int k=i,y=146+i*47;
                String team=i==0?game.home():game.away();
                if(d.eligible() && d.stake()==0)u.button(team,x,y,205,chosen==i?1:0,()->side=k);
                else c.fit(team,x,y+19,204,16,SEMI,chosen==i?c.accent:FG);
                if(open)c.right(d.pools()[i]+" PHL",R,y+19,14,SEMI,SUB);
            }
            if(d.stake()>0){
                c.text("Ваша ставка   "+d.stake()+" PHL",x,268,16,SEMI,c.accent);
                if(d.eligible())u.btn("Отменить и вернуть PHL",x,298,w,()->command("pick","cancel",game.id()));
                else c.text("Расчёт после матча",x,313,15,MEDIUM,SUB);
            }else if(d.eligible()){
                for(int i=0;i<4;i++){
                    int n=STAKES[i];
                    u.button(""+n,x+i*76,247,69,stake==n?1:0,()->stake=n);
                }
                int amount=stake,team=side;
                if(team<0 || self().coins()<amount)c.center(team<0?"Выберите команду":"Не хватает PHL",x+149,319,15,SEMI,SUB);
                else u.action("Поставить "+amount+" PHL",x,300,w,()->u.confirm((team==0?game.home():game.away())+" за "+amount+" PHL?",()->{
                    if(match()==null || match().id()!=game.id() || match().rev()!=game.rev())notice("Матч изменился. Проверьте команды");
                    else command("pick",team+"|"+amount,game.id());
                }));
            }else c.text("Только для зрителей",x,275,16,SEMI,SUB);
        }
        c.text("Банк делится между победителями",x,370,14,MEDIUM,SUB);
        c.text("по размеру ставки. Если соперников",x,391,14,MEDIUM,SUB);
        c.text("нет, вернём PHL.",x,412,14,MEDIUM,SUB);
        if(d.last()!=null){
            var p=d.last();
            c.rect(x,444,w,1,HAIR);
            c.text("Матч №"+p.game()+"   ·   "+p.stake()+" PHL",x,465,14,MEDIUM,SUB);
            c.text(p.settled()==2?"Возврат "+p.paid()+" PHL":p.paid()==0?"Ставка проиграна":"Выплата "+p.paid()+" PHL",x,490,16,SEMI,FG);
        }
    }
}
