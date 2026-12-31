package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.Phl.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.PulseCanvas.*;
import java.util.Arrays;
import java.math.BigDecimal;

/** Server ranks the full list before applying the name filter. A draft holds
 * its original revision while the referee edits, including across polls. */
final class Rankings {
    static final String[] ROLES={"Атака","Ассист","Вратарь"};
    private static final String[] LABELS={"Голы","Передачи","Коэф. надёжности","Пропущено","Отбито"};
    private final PhlScreen ui;
    private String search="",nick;
    private final int[] values=new int[5];
    private long revision;
    private int page,original;
    int position;
    Rankings(PhlScreen ui){this.ui=ui;}
    RankingQuery query(){return new RankingQuery(position,page,search);}
    String hint(){
        if(nick!=null)return "Выберите роль сверху. Нажмите на число для ввода.";
        return switch(position){
            case 0->"Сначала по голам, при равенстве по передачам";
            case 1->"Сначала по передачам, при равенстве по голам";
            default->"Меньший КН выше. При равном КН учитываем отбитые броски.";
        };
    }
    void select(int n){position=n;page=0;refreshClubs();}
    boolean back(){
        if(nick==null)return false;
        nick=null;select(original);return true;
    }
    void saved(String op,String arg){
        if(nick!=null && (arg.startsWith(nick+"|"+revision+"|") || arg.equals(nick+"|"+revision))){
            nick=null;page=0;search="";refreshClubs();
        }
    }
    private void nameDialog(String title,String action,java.util.function.Consumer<String> job){
        ui.dialog(title,"",16,action,name->{
            if(!name.matches("[A-Za-z0-9_]{1,16}")){notice("Проверьте ник Minecraft");return;}
            job.accept(name);
        });
    }
    private void create(String name){
        original=position;nick=name;revision=0;Arrays.fill(values,0);
    }
    private void open(Result r){
        original=position;nick=r.name();revision=r.rev();
        values[0]=r.goals();values[1]=r.assists();values[2]=r.gaa();
        values[3]=r.conceded();values[4]=r.saves();
    }
    private String value(int i){return i==2?BigDecimal.valueOf(values[i],2).toPlainString().replace('.',','):""+values[i];}
    private void enter(int i){
        ui.dialog(LABELS[i]+"  ·  "+nick,value(i),6,"Применить",v->{
            if(i==2){
                v=v.replace(',','.');
                if(!v.matches("[0-9]{1,3}([.][0-9]{1,2})?")){notice("Введите КН от 0 до 999,99");return;}
                values[i]=new BigDecimal(v).movePointRight(2).intValueExact();
            }else if(v.matches("[0-9]{1,6}"))values[i]=Integer.parseInt(v);
            else notice("Введите целое число от 0 до 999999");
        });
    }
    private void editor(PulseCanvas c){
        c.text(nick,L,112,25,BOLD,FG);
        c.text(revision==0?"Новая запись":"Изменение статистики",L,144,14,MEDIUM,SUB);
        ui.btn("Назад",R-120,95,120,this::back);
        for(int i=0;i<(position==2?5:2);i++){
            int k=i,x=L+(i%2)*380,y=174+(i/2)*83;
            c.text(LABELS[i],x,y+9,15,SEMI,SOFT);
            ui.btn("−",x,y+27,62,()->values[k]=Math.max(0,values[k]-1));
            ui.btn(value(i),x+70,y+27,204,()->enter(k));
            ui.btn("+",x+282,y+27,62,()->values[k]=Math.min(k==2?99999:999999,values[k]+1));
        }
        if(position==2){
            c.text("КН вводится вручную",L+380,360,16,SEMI,FG);
            c.text("Можно ввести дробь, например 1,75",L+380,389,14,MEDIUM,SUB);
        }else if(original==2 && revision!=0){
            c.text("После смены роли показатели вратаря будут удалены.",L,295,15,MEDIUM,AMBER);
        }
        ui.rule(438);
        if(revision>0)ui.button("Удалить запись",L,462,161,2,()->ui.confirm("Удалить статистику "+nick+"?",()->command("delstat",nick+"|"+revision)));
        ui.action("Сохранить",R-194,462,194,()->{
            String data=nick+"|"+revision+"|"+position+"|"+values[0]+"|"+values[1];
            if(position==2)data+="|"+values[2]+"|"+values[3]+"|"+values[4];
            command("putstat",data);
        });
    }
    void draw(PulseCanvas c){
        var me=self();
        if(me==null){ui.intro();return;}
        if(nick!=null && me.stats()){editor(c);return;}
        boolean keeper=position==2;
        if(!search.isEmpty())ui.btn(search+"  ×",L,92,193,()->{search="";page=0;refreshClubs();});
        else ui.btn("Поиск по нику",L,92,163,()->nameDialog("Ник или его часть","Найти",v->{search=v;page=0;refreshClubs();}));
        if(me.ref()){
            ui.btn("Код статиста",441,92,153,()->nameDialog("Выдать доступ статиста","Выдать код",v->command("statcode",v)));
            ui.btn("Отозвать доступ",602,92,165,()->nameDialog("Ник статиста","Отозвать",v->ui.confirm("Отозвать доступ у "+v+"?",()->command("unstat",v))));
        }
        if(me.stats())ui.action("+   Добавить",R-176,92,176,()->nameDialog("Ник игрока Minecraft","Продолжить",this::create));
        var b=state.ranking();
        if(b==null || b.position()!=position || !search.equals(b.search())){ui.hint("Загружаем рейтинг…",184);return;}
        int goals=keeper?573:731,assists=keeper?660:875;
        c.text("№",L+13,157,14,SEMI,SUB);
        c.center("OVR",L+69,157,14,BOLD,SUB);
        c.text(keeper?"Игрок  /  Команда":"Игрок",L+104,157,14,SEMI,SUB);
        if(!keeper)c.text("Команда",L+288,157,14,SEMI,SUB);
        c.right("Голы",goals,157,14,SEMI,position==0?c.accent:SUB);
        c.right("Передачи",assists,157,14,SEMI,position==1?c.accent:SUB);
        if(keeper){
            c.right("КН",735,157,14,SEMI,c.accent);
            c.right("Пропущено",842,157,14,SEMI,SUB);
            c.right("Отбито",921,157,14,SEMI,SUB);
        }
        ui.rule(175);
        if(b.total()==0)c.center(search.isEmpty()?"В этой роли пока нет игроков":"По этому нику никого нет",599,296,19,SEMI,SUB);
        int y=198;
        for(var r:b.rows()){
            boolean mine=r.name().equalsIgnoreCase(me.name());
            boolean over=ui.hot(L,y-20,me.stats()?290:R-L,40,()->ui.extra.show(r.name()));
            if(me.stats())over|=ui.hot(L+290,y-20,R-L-290,40,()->open(r));
            if(classic()){
                if(mine || over)c.box(L,y-19,R-L,38,9,over?HAIR:alpha(c.raw,26));
            }else{
                double heat=ui.heat("rank."+y,over);
                if(mine || heat>0)c.box(L,y-19,R-L,38,13,alpha(mine?c.raw:WHITE,(int)((mine?26:0)+22*heat)));
            }
            c.fit(""+r.place(),L+8,y,35,16,BOLD,switch(r.place()){
                case 1->CardRating.Series.GOLD.text;case 2->CardRating.Series.SILVER.text;case 3->CardRating.Series.BRONZE.text;default->SUB;});
            int ovr=CardRating.rating(r);
            var tier=CardRating.series(ovr);
            c.center(ovr==0?"—":""+ovr,L+69,y,18,BOLD,tier.text);
            String team=r.team()==null || r.team().isBlank()?"Без команды":r.team();
            c.fit(r.name(),L+104,keeper?y-8:y,keeper?184:174,keeper?15:16,SEMI,mine?c.accent:FG);
            c.fit(team,keeper?L+104:L+288,keeper?y+9:y,keeper?184:144,keeper?13:15,MEDIUM,SOFT);
            if(over)ui.tip(r.name()+"  ·  "+team+"  ·  "+tier.title);
            c.right(""+r.goals(),goals,y,16,SEMI,position==0?c.accent:SOFT);
            c.right(""+r.assists(),assists,y,16,SEMI,position==1?c.accent:SOFT);
            if(keeper){
                c.right(r.coefficient(),735,y,16,BOLD,c.accent);
                c.right(""+r.conceded(),842,y,16,SEMI,SOFT);
                c.right(""+r.saves(),921,y,16,SEMI,SOFT);
            }
            if(me.stats())c.right("›",955,y,20,MEDIUM,over?FG:SUB);
            y+=40;
        }
        ui.rule(461);
        c.text("Игроков   "+b.total(),L,490,15,SEMI,SOFT);
        if(me.stats())c.text("Ник — профиль, показатели — правка",L+148,490,14,MEDIUM,SUB);
        if(b.total()>7){
            int pages=(b.total()+6)/7;
            if(b.page()>0)ui.btn("‹",763,471,52,()->{page=b.page()-1;refreshClubs();});
            c.center((b.page()+1)+" / "+pages,866,490,15,SEMI,FG);
            if(b.page()+1<pages)ui.btn("›",918,471,52,()->{page=b.page()+1;refreshClubs();});
        }
    }
}
