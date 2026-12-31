package io.github.pulsecps;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

final class PhlApi {
    static final Gson JSON=new Gson();
    record Drop(int id,String kind,String name,String season,String hash,int rarity,int weight,
                int shaft,int tape,int seed,double wear,String serial,List<String> pool){}
    // The top-level fields remain the first layer for readers from before 2.36.
    record Finish(Drop sticker,Drop paint,int x,int y,int size,int angle,int zone,int face,List<Finish> extra,long layoutRev){
        static final int LIMIT=5;
        Finish(Drop sticker,Drop paint,int x,int y,int size,int angle,int zone,int face){
            this(sticker,paint,x,y,size,angle,zone,face,null,0);
        }
        Finish(Drop sticker,Drop paint,int x,int y,int size,int angle){this(sticker,paint,x,y,size,angle,0,0);}
        int scale(){return size==0?88:size;}
        int count(){return sticker==null?0:1+(extra==null?0:Math.min(LIMIT-1,extra.size()));}
        Finish at(int i){return i==0?this:extra.get(i-1);}
        int index(int id){
            for(int i=0;i<count();i++)if(at(i).sticker.id()==id)return i;
            return -1;
        }
        Finish withLayers(List<Finish> layers){
            if(layers.size()>LIMIT)throw new IllegalArgumentException("Too many stickers");
            if(layers.isEmpty())return new Finish(null,paint,0,0,0,0,0,0,null,layoutRev);
            var first=layers.getFirst();
            return new Finish(first.sticker,paint,first.x,first.y,first.scale(),first.angle,first.zone,first.face,
                    List.copyOf(layers.subList(1,layers.size())),layoutRev);
        }
        String encodeLayers(){
            StringBuilder out=new StringBuilder("v2|").append(layoutRev);
            for(int i=0;i<count();i++){
                Finish d=at(i);
                out.append('|').append(d.sticker.id()).append(',').append(d.x).append(',').append(d.y)
                   .append(',').append(d.scale()).append(',').append(d.angle).append(',').append(d.zone).append(',').append(d.face);
            }
            return out.toString();
        }
    }
    record Crate(String code,String title,String kind,int price,List<Drop> items){}
    record Locker(int total,int page,List<Drop> items,Drop prize,List<Crate> cases,Finish finish,boolean decals){}
    record Profile(String name,String tag,int wins,int praised,boolean online,boolean plus,boolean registered,List<String> clubs,Result stats,int overall,Career career){}
    record Move(String label,String kind,double at){}
    record Career(int games,int wins,int streak,int mvp,double debut,List<String> teams,List<Move> moves,int total,int page){}
    record LinePlayer(String name,int overall,int position){}
    record Lineup(int club,List<LinePlayer> players,int rated,double average){
        String rating(){return rated==0?"—":String.format(Locale.ROOT,"%.1f",average);}
    }
    record Forecast(int[] ids,String[] names,int home,int[] games,int[] wins,int[] elo,int[] head,
                    Lineup[] lineups,boolean fixture,int base){
        boolean hasLineups(){return lineups!=null && lineups.length==2;}
        boolean hasRatings(){return hasLineups() && lineups[0].rated()>0 && lineups[1].rated()>0;}
    }
    record Event(int period,int elapsed,int side,String kind,String info){}
    record Report(int game,int total,int page,List<Event> events,List<Event> allEvents){}
    record Table(String status,String done,int side,String[] names,int[] score,double[] pads,double x,double y,double vx,double vy,double delay){}
    record Style(int shaft,int tape,boolean holo,boolean tracking,int goals,int author,String signature,Finish finish,String drawing,String mural,String pixels,int wrap){
        Style(int shaft,int tape,boolean holo,boolean tracking,int goals,int author,String signature,Finish finish,String drawing,String mural,String pixels){
            this(shaft,tape,holo,tracking,goals,author,signature,finish,drawing,mural,pixels,0);
        }
        Style withWrap(int value){return new Style(shaft,tape,holo,tracking,goals,author,signature,finish,drawing,mural,pixels,value);}
        Style(int shaft,int tape,boolean holo,boolean tracking,int goals,int author,String signature,Finish finish,String drawing){
            this(shaft,tape,holo,tracking,goals,author,signature,finish,drawing,null,null);
        }
        Style withMural(String art){return withPaint(art,pixels);}
        Style withPaint(String art,String grid){return new Style(shaft,tape,holo,tracking,goals,author,signature,finish,drawing,art,grid,wrap);}
        Style(int shaft,int tape,boolean holo,boolean tracking,int goals,int author,String signature,Finish finish){
            this(shaft,tape,holo,tracking,goals,author,signature,finish,null);
        }
        Style withFinish(Finish f){return new Style(shaft,tape,holo,tracking,goals,author,signature,f,drawing,mural,pixels,wrap);}
        Style(int shaft,int tape,boolean holo,boolean tracking,int goals,int author,String signature){
            this(shaft,tape,holo,tracking,goals,author,signature,null);
        }
        Style dressed(){
            // An equipped finish supplies defaults per part. -1 alone means "use the base".
            if(finish==null || finish.paint==null || shaft>=0 && tape>=0)return this;
            return new Style(shaft<0?finish.paint.shaft:shaft,tape<0?finish.paint.tape:tape,holo,tracking,goals,author,signature,finish,drawing,mural,pixels,wrap);
        }
        static final Style STOCK=new Style(-1,-1,false,false,0,0,"");
        String encode(){return shaft+":"+tape+":"+(holo?1:0)+":"+(tracking?1:0)+":"+author+":"+wrap;}
        String counter(){return String.format(Locale.ROOT,"%04d",goals);}
        int flags(int decal){return (shaft>=0?1:0)|(tape>=0?2:0)|(holo && decal>0?4:0);}
    }
    record Ink(int id,String name,boolean incoming,String drawing,String alternate){}
    record Ballot(double until,boolean eligible,int mine,int total,List<Integer> winners){}
    record Penalty(int player,int seconds,String reason,double remaining,String uid,int slot){
        Penalty(int player,int seconds,String reason,double remaining){this(player,seconds,reason,remaining,null,0);}
        double left(Match m,double sampled,double now){
            double dt=m.phase.equals("play")?Math.max(0,Math.min(m.until,now)-sampled):0;
            return Math.max(0,remaining-dt);
        }
    }
    // An empty item means the owner has opted out. Null is reserved for old clients.
    record StickDisplay(String item,boolean altai){
        static final StickDisplay HIDDEN=new StickDisplay("",false);
        static StickDisplay of(boolean shared,String item,boolean altai){
            if(!shared || item==null || !item.matches("[a-z0-9._-]{1,64}:[a-z0-9._/-]{1,160}"))return HIDDEN;
            return new StickDisplay(item,altai);
        }
    }
    record Burst(double at,int side,int end){}
    record Player(int id, UUID uuid,String name,String role,int coins,int wins,int praised,
                  String tag,boolean plus,boolean online,int kit,int owned,int purchased,int sticker,int charm,int fan,String fanName,Style style,StickDisplay display) {
        Style design(){return style==null?Style.STOCK:style;}
        boolean hasGear(int slot,int n){return n==0 || (purchased&(1<<(slot*3+n-1)))!=0;}
        boolean ref(){return "ref".equals(role) || "admin".equals(role);}
        boolean canAssign(){return "stat".equals(role) || "admin".equals(role);}
        boolean stats(){return ref() || "stat".equals(role);}
        String rank(){return wins>=50?"Легенда":wins>=20?"Мастер":wins>=5?"Капитан":wins>0?"Игрок":"Новичок";}
    }
    record Rink(int x,int y,int z,String axis,String dim){}
    record Advantage(int team,double left){}
    record Match(int id,String phase,String home,String away,List<List<Integer>> teams,
                 int[] score,int period,double left,double until,double late,double start,
                 int ref,List<Integer> consent,long rev,String note,List<Integer> votes,Rink rink,int earned,int thanked,double finished,int[] captains,
                 boolean chooseScorer,int goalSide,int scorer,double goalAt,List<Penalty> penalties,Ballot ballot,Burst burst,
                 List<Advantage> advantages,int nextSide,int roundNo,int[] tries,boolean bonusShot,boolean shootWin,boolean bonusWin,boolean redoBonus,String prepared){
        boolean readyClock(){return phase.equals("pause") && prepared!=null;}
        String timerCommand(){
            return switch(phase){
                case "announced","break" -> "prepare";
                case "play" -> "pause";
                default -> "play";
            };
        }
        String stage(){
            if(phase.equals("shoot"))return bonusShot?"Буллит 14.2":"Буллиты  ·  "+roundNo;
            if(phase.equals("otwait"))return "До овертайма";
            return period==4?shootWin?"По буллитам":"Овертайм  2×2":"Период  "+period+" из 3";
        }
        boolean hasBench(){return switch(phase){case "play","goal","pause","break"->true;default->false;};}
        List<Penalty> serving(double sampled,double now){
            return penalties==null || penalties.isEmpty()?List.of():penalties.stream().filter(p->p.left(this,sampled,now)>0).toList();
        }
        boolean scored(Player viewer){return viewer!=null && (viewer.role.equals("ref") || viewer.role.equals("admin") && ref==viewer.id) && score!=null && score.length==2;}
        String label(){
            if(readyClock())return "К старту";
            return switch(phase){
                case "otwait"->"Перед ОТ";case "shoot"->"Бросок · "+team(nextSide);case "announced"->"Анонс";case "play"->period==4?"Овертайм":"Игра";case "pause"->"Пауза";
                case "break"->"Перерыв";case "goal"->"Гол";case "review"->"Проверка";
                case "final"->"Завершён";case "cancelled"->"Аннулирован";default->"Нет матча";
            };
        }
        boolean active(){return !Set.of("idle","final","cancelled").contains(phase);}
        int side(int id){return teams.get(0).contains(id)?0:teams.get(1).contains(id)?1:-1;}
        boolean captain(int id){int n=side(id);return n>=0 && id>0 &&
                (captains!=null && captains.length==2?captains[n]:teams.get(n).stream().filter(i->i>0).findFirst().orElse(0))==id;}
        String timerAction(double now){
            if(readyClock())return "Пуск таймера";
            return switch(phase){
                case "announced" -> teams.stream().anyMatch(List::isEmpty) || now<Math.max(late,start)?"":"Подготовить";
                case "play" -> remaining(now)>0?"Пауза":"";
                case "pause","goal" -> period==4 && phase.equals("goal")?"К итогу":"Продолжить";
                case "break" -> "Период "+(period+1);
                default -> "";
            };
        }
        String team(int n){return n==0?home:away;}
        int remaining(double now){return (int)Math.ceil(Math.max(0,phase.equals("play") || phase.equals("otwait") || phase.equals("shoot")?until-now:left));}
        String status(double now){
            if(phase.equals("announced")){
                if(late>now)return "Опоздание  "+duration(late-now);
                if(start<=now)return "К старту";
                if(start-now>1800)return "До игры  "+duration(start-now);
                return "Раскатка  "+duration(start-now);
            }
            if(phase.equals("goal"))return scorer!=0?note:"Гол";
            return label();
        }
    }
    record Sound(double at,int voice,int kit,String by,int side){}
    record Club(int id,String name,List<String> names,int rev,int captain,String captainName){
        boolean manages(Player me){return me!=null && (me.ref() || me.id()==captain);}
        String ref(){return id==-1?"me":id+":"+rev;}
    }
    record SupportPack(int id,String name){}
    record Spray(String by,int club,int x,int z,double at,double until,String slot){}
    record Cheer(String by,String team,int club,double at,String slot){}
    record Receipt(long id,int amount,String sender){}
    record Numbered(String serial,int maker,String item,int model,boolean altai,int sticker,int charm,Style style){}
    record Inventory(String held,List<String> sticks,boolean rack){}
    record RankingQuery(int position,int page,String search){}
    record Result(String name,int position,int goals,int assists,int gaa,int conceded,int saves,long rev,int place,String team){
        String coefficient(){return String.format(Locale.ROOT,"%d,%02d",gaa/100,gaa%100);}
    }
    record Ranking(int position,int page,String search,int total,List<Result> rows){}
    record Gift(long id,int charm,String sender){}
    record Task(String code,int goal,int prize,int amount,boolean claimed){}
    record Pick(int game,int stake,int settled,int paid){}
    record Daily(int day,double reset,List<Task> tasks,int side,int stake,int[] pools,boolean eligible,Pick last){
        int ready(){return tasks.stream().filter(t->!t.claimed() && t.amount()>=t.goal()).mapToInt(Task::prize).sum();}
    }
    record ArenaSignal(int game,int ref,double at,String cue){}
    record Lot(long id,int price,String owner,boolean mine,Drop item,boolean equipped,String buyer,int goals,Numbered card){}
    record Market(int mode,int page,String kind,int total,List<Lot> lots,String search,int sort){}
    record Candidate(int uid,String name,boolean tracking){}
    record GoalRow(long event,int version,int game,int period,int elapsed,String team,List<Candidate> players,int author,double expires){}
    record GoalList(int page,int total,List<GoalRow> rows){}
    record TipEvent(long id,double at,int sender,String name,String target,int recipient,boolean answered){}
    record TipFeed(int game,boolean enabled,int left,List<TipEvent> events){}
    record State(double now,int me,List<Player> players,Match match,List<Match> history,Sound sound,List<Club> clubs,
                 List<SupportPack> supports,int supportPrice,List<Spray> sprays,Cheer cheer,Map<Integer,Map<String,String>> media,Receipt receipt,List<Ink> autographs,Ranking ranking,String statCode,List<Numbered> sticks,String serial,List<String> rack,
                 Profile profile,Report report,Locker collection,ArenaSignal arena,Market market,List<String> missingSticks,Daily daily,Gift gift,int payout,GoalList goalDesk,TipFeed tips,Forecast forecast){
        List<Ink> ink(){return autographs==null?List.of():autographs;}
        String benchLine(double t){
            if(match.advantages!=null && !match.advantages.isEmpty()){
                var line=new StringJoiner("   ·   ");
                for(var a:match.advantages){
                    double left=a.left-(match.phase.equals("play")?Math.max(0,t-now):0);
                    if(left> -10)line.add(match.team(a.team)+(left>0?"   +1   ":"   уход   ")+duration(left>0?left:left+10));
                }
                return line.toString();
            }
            var active=new ArrayList<>(match.serving(now,t));
            if(active.isEmpty())return "";
            active.sort(Comparator.comparingInt(p->p.player==me?0:1));
            StringJoiner line=new StringJoiner("   ·   ");
            for(var p:active.subList(0,Math.min(2,active.size()))){
                String nick=p.player==me?"Вы":name(p.player);
                if(nick.length()>12 && active.size()>1)nick=nick.substring(0,11)+"…";
                line.add(nick+"  "+duration(p.left(match,now,t)));
            }
            return "Штраф   "+line+(active.size()>2?"   +"+(active.size()-2):"");
        }
        String asset(int club,String slot){
            return media==null || slot==null?"":media.getOrDefault(club,Map.of()).getOrDefault(slot,"");
        }
        boolean hasPack(int id){return supports!=null && supports.stream().anyMatch(p->p.id==id);}
        Player player(int id){for(var p:players)if(p.id==id)return p;return null;}
        Player self(){return player(me);}
        String name(int id){Player p=player(id);return p==null?"—":p.name;}
    }
    static String duration(double seconds){
        int n=(int)Math.clamp(Math.ceil(seconds),0,99_999_999);
        return (n>=3600?n/3600+" ч ":"")+((n%3600)/60<10?"0":"")+n%3600/60+":"+(n%60<10?"0":"")+n%60;
    }
    private static class Net {
        static final HttpClient CLIENT=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }
    static final class Rejected extends RuntimeException{Rejected(String why){super(why);}}
    static final int UPLOAD_LIMIT=16*1024*1024;
    private static final String MUSIC="https://cps.shimsk.ru/v1/phl/goal-song";
    static String songId(byte[] bytes)throws Exception{
        return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
    }
    private static final String ART="https://cps.shimsk.ru/v1/phl/support/";
    static byte[] fetchMedia(String token,String hash,boolean image)throws Exception{
        if(!hash.matches("[0-9a-f]{64}"))throw new java.io.IOException();
        byte[] body=transfer(HttpRequest.newBuilder(URI.create(ART+hash)).timeout(Duration.ofSeconds(9)),token,image);
        if(!songId(body).equals(hash))throw new java.io.IOException();
        return body;
    }
    static byte[] draftMedia(String token,String ref,String slot,int offset,java.nio.file.Path file)throws Exception{
        boolean image=!slot.startsWith("cue");
        int max=image?4*1024*1024:UPLOAD_LIMIT;
        if(!java.nio.file.Files.isRegularFile(file) || java.nio.file.Files.size(file)>max)
            throw new Rejected(image?"Нужна картинка до 4 МБ":"Нужен звук до 16 МБ");
        byte[] data;
        try(var in=java.nio.file.Files.newInputStream(file)){data=in.readNBytes(max+1);}
        if(data.length<8 || data.length>max)throw new Rejected("Проверьте размер файла");
        return transfer(HttpRequest.newBuilder(URI.create(MUSIC)).timeout(Duration.ofSeconds(55))
            .header("Content-Type","application/octet-stream").header("X-PHL-Club",ref)
            .header("X-PHL-Slot",slot).header("X-PHL-Start",String.valueOf(offset))
            .POST(HttpRequest.BodyPublishers.ofByteArray(data)),token,image);
    }
    private static byte[] transfer(HttpRequest.Builder request,String token,boolean image)throws Exception{
        var result=Net.CLIENT.send(request.header("Authorization",token).build(),
                HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(),524288));
        if(result.statusCode()==413)throw new Rejected("Файл больше 16 МБ");
        if(result.statusCode()==403)throw new Rejected("Проверьте права в лиге");
        if(result.statusCode()==429)throw new Rejected("Сервер занят. Попробуйте через несколько секунд");
        byte[] b=result.body();
        if(result.statusCode()==400){
            var obj=JsonParser.parseString(new String(b,StandardCharsets.UTF_8)).getAsJsonObject();
            if(obj.has("error"))throw new Rejected(obj.get("error").getAsString());
        }
        if(result.statusCode()!=200 || b.length<8 || (image
                ? (b[0]&255)!=137 || b[1]!='P' || b[2]!='N' || b[3]!='G'
                : b[0]!='O' || b[1]!='g' || b[2]!='g' || b[3]!='S'))
            throw new java.io.IOException();
        return b;
    }
    record Sample(State state,long start,long finish,Table table){
        Sample(State state,long start,long finish){this(state,start,finish,null);}
    }
    static Sample request(UUID uuid,String name,String key,String op,String arg,int match,long rev)throws Exception{
        return request(uuid,name,key,op,arg,match,rev,false,false,null,0,null,null);
    }
    static Sample request(UUID uuid,String name,String key,String op,String arg,int match,long rev,boolean lobby,boolean clubs,StickDisplay display,int netEnd,RankingQuery ranking,Inventory inventory)throws Exception{
        return request(uuid,name,key,op,arg,match,rev,lobby,clubs,display,netEnd,ranking,inventory,Map.of());
    }
    static Sample request(UUID uuid,String name,String key,String op,String arg,int match,long rev,boolean lobby,boolean clubs,StickDisplay display,int netEnd,RankingQuery ranking,Inventory inventory,Map<String,Object> more)throws Exception{
        var fields=new HashMap<String,Object>(Map.of("protocol",2,"clubs",clubs,"lobby",lobby,"uuid",uuid.toString(),"key",key,"name",name,"op",op,"arg",arg,"match",match,"rev",rev));
        // The entire POST, including a full handwritten autograph, fits the relay's 1 KiB cap.
        fields.put("noSongs",true);
        if(op.equals("signink") || op.equals("paintstick") || op.equals("paintgrid")){
            if(op.equals("paintstick") && arg.contains(".")){
                int split=arg.indexOf('.');
                String token=UUID.randomUUID().toString().replace("-","").substring(0,16);
                fields.put("arg",arg.substring(split+1));
                fields.put("op","paintgrid");
                fields.put("stage",token);
                send(uuid,fields,true);
                fields.remove("stage");
                fields.put("commit",token);
                fields.put("op",op);
                fields.put("arg",arg.substring(0,split));
            }
            fields.put("scorerPicker",true);
            return send(uuid,fields,true);
        }
        fields.put("rewards",true);
        fields.put("tips",true);
        fields.put("media",true);
        if(inventory!=null){
            fields.put("held",inventory.held());
            fields.put("sticks",inventory.sticks());
            if(inventory.rack())fields.put("rack",true);
        }
        if(ranking!=null)fields.put("ranking",ranking);
        fields.put("workshop",true);
        fields.put("scorerPicker",true);
        if("poll".equals(op) && display!=null)fields.put("display",display);
        if("goal".equals(op) && netEnd!=0)fields.put("netEnd",netEnd);
        fields.putAll(more);
        if(JSON.toJson(fields).getBytes(StandardCharsets.UTF_8).length>1024)fields.remove("sticks");
        return send(uuid,fields,true);
    }
    static Table pong(UUID uuid,String name,String key,String action,int y,String foe)throws Exception{
        return send(uuid,Map.of("protocol",2,"uuid",uuid.toString(),"key",key,"name",name,"op","pong",
                         "pong",Map.of("action",action,"y",y,"opponent",foe)),false).table();
    }
    private static Sample send(UUID uuid,Map<String,Object> fields,boolean normal)throws Exception{
        String payload=JSON.toJson(fields);
        var request=HttpRequest.newBuilder(URI.create("https://cps.shimsk.ru/v1/phl"))
                .timeout(Duration.ofSeconds(6)).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload)).build();
        var client=Net.CLIENT;long start=System.nanoTime();
        var result=client.send(request,HttpResponse.BodyHandlers.limiting(
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8),768_000));
        long finish=System.nanoTime();
        if(result.statusCode()==429)throw new Rejected("Слишком много запросов. Пробуем снова…");
        if(result.statusCode()==400){
            var obj=JsonParser.parseString(result.body()).getAsJsonObject();
            throw new Rejected(obj.has("error")?obj.get("error").getAsString():"Проверьте ввод");
        }
        if(result.statusCode()!=200)throw new java.io.IOException();
        if(!normal)return new Sample(null,start,finish,JSON.fromJson(result.body(),Table.class));
        State s=JSON.fromJson(result.body(),State.class);
        if(s==null || s.self()==null || !uuid.equals(s.self().uuid()) || s.match==null)throw new java.io.IOException();
        return new Sample(s,start,finish);
    }
}
