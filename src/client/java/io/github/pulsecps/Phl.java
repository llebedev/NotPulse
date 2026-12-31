package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
import java.io.IOException;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

public final class Phl {
    static final String[] PACKS={"Трибуны","Гроза","Орбита","Аркада"};
    static final String[][] VOICES={
        {"Вперёд, ребята!","Пас на центр!","Все назад!","Вот это шайба!"},
        {"Идём в атаку!","Я открыт!","Держим ворота!","Вот это пушка!"},
        {"Ускоряемся!","Принимаю пас!","Назад, к воротам!","Точно в девятку!"},
        {"В атаку!","Дай пас!","На защиту!","Гол! Красавцы!"}};
    static final String DEFAULT_STICK="minecraft:stone_sword";
    private static final StickMotion motion=new StickMotion();
    private static final StickInertia inertia=new StickInertia();
    private static boolean inspectHeld;
    private static long soundReady;
    static int cooldown(){return (int)Math.ceil(Math.max(0,soundReady-System.nanoTime())/1e9);}
    static final Path folder=FabricLoader.getInstance().getConfigDir().resolve("notpulse");
    static final class Prefs {
        boolean graffiti=true,fanSounds=true;
        boolean inspectHands=true,arenaVoice=true;
        int gesture;
        List<String> favorites=new ArrayList<>(List.of("Счёт и таймер","Рисовать на клюшке","Громкость"));
        boolean otherSticks=true,shareStick=true,goalExplosion=true,autoReplay=true;
        Map<Integer,String> arts=new HashMap<>(),cues=new HashMap<>();
        boolean join,sounds=true,animation=true,board=true,stickModel=true;
        MatchOverlay.Options overlay=new MatchOverlay.Options();
        String stick=DEFAULT_STICK;
        boolean customStick;
        int localShaft=-1,localTape=-1,localWrap;
        Style localStyle(){return new Style(localShaft,localTape,false,false,0,0,"").withWrap(localWrap);}
        int model(){return 0;}
        boolean dragons(){return false;}
        int grip,shot,voiceVolume=80,hitVolume=60,arenaVolume=60,organVolume=55;
        void normalize(){
            favorites=favorites==null?new ArrayList<>():new ArrayList<>(favorites.stream().filter(v->v!=null && v.length()<64)
                    .map(v->switch(v){case "Табло"->"Матч";case "Матчи","История матчей"->"История";case "Задания и ставки"->"Задания";default->v;})
                    .distinct().limit(3).toList());
            if(localShaft<0 || localShaft>0xffffff)localShaft=-1;
            if(localTape<0 || localTape>0xffffff)localTape=-1;
            if(overlay==null)overlay=new MatchOverlay.Options();
            if(arts==null)arts=new HashMap<>();
            if(cues==null)cues=new HashMap<>();
            if(!customStick && "minecraft:stick".equals(stick))stick=DEFAULT_STICK;
            if(stick==null || stick.isBlank())stick=DEFAULT_STICK;
            grip=Math.clamp(grip,0,StickMotion.GRIPS.length-1);
            shot=Math.clamp(shot,0,1);
            gesture=Math.clamp(gesture,0,3);
            voiceVolume=Math.clamp(voiceVolume,0,100);
            hitVolume=Math.clamp(hitVolume,0,100);
            arenaVolume=Math.clamp(arenaVolume,0,100);
            organVolume=Math.clamp(organVolume,0,100);
        }
    }
    static final ArenaFeed scoreboard=new ArenaFeed();
    static Prefs prefs=new Prefs();
    private static Path file;
    private static String key,name;
    private static UUID uuid;
    private static Object connection;
    private static final Object LOBBY=new Object();
    static State state;
    static List<Club> directory;
    static String audioToken(){return "Bearer "+uuid+"."+key;}
    static CompletableFuture<Table> paddle(String action,int y,String foe){
        var id=uuid;String nick=name,secret=key;
        return CompletableFuture.supplyAsync(()->{
            try{return PhlApi.pong(id,nick,secret,action,y,foe);}
            catch(Exception e){throw new CompletionException(e);}
        },r->Thread.startVirtualThread(r));
    }
    static void refreshClubs(){due=0;}
    static String message="";
    private static long messageEnd,received,due,hitSound;
    private static double lastSound;
    private static boolean blocked;
    static KeyMapping open,look,voice,timer,whistle,homeGoal,awayGoal,camera,skipReplay,tipPlayer,tipBack;
    private static long lastWhistle;
    private static boolean held;
    static Map<UUID,Player> badges=new HashMap<>();
    private static final LeagueClock clock=new LeagueClock();
    private static CompletableFuture<Sample> task;
    private record Command(String op,String arg,int match,long rev){}
    private static Command pending,running;
    static String lastLine="";
    static long lineUntil;
    static int centerX,centerZ,centerY;
    static String dim="";
    static boolean alongZ,recording,manual;
    static long sampleAt;
    static int game;
    static final Map<UUID,IceMap> maps=new LinkedHashMap<>();
    static final Map<UUID,String> names=new LinkedHashMap<>();
    static final PulseTexture hud=new PulseTexture("score");
    private static MatchOverlay prior;
    private static int priorAccent;
    static void install(KeyMapping.Category category){
        LeagueButton.install();
        GoalExplosion.install();
        whistle=PulseClient.bind(category,"whistle",InputConstants.KEY_U);
        timer=PulseClient.bind(category,"timer",InputConstants.KEY_F6);
        homeGoal=PulseClient.bind(category,"homeGoal",InputConstants.KEY_F7);
        awayGoal=PulseClient.bind(category,"awayGoal",InputConstants.KEY_F8);
        tipBack=PulseClient.bind(category,"tipBack",InputConstants.KEY_M);
        tipPlayer=PulseClient.bind(category,"tip",InputConstants.KEY_Z);
        skipReplay=PulseClient.bind(category,"skipReplay",InputConstants.KEY_N);
        camera=PulseClient.bind(category,"rinkCamera",InputConstants.KEY_I);
        open=PulseClient.bind(category,"phl",InputConstants.KEY_HOME);
        look=PulseClient.bind(category,"inspect",InputConstants.KEY_V);
        Support.install(category);
        voice=PulseClient.bind(category,"voice",InputConstants.KEY_G);
        AttackEntityCallback.EVENT.register((p,level,hand,target,result)->{
            Minecraft mc=Minecraft.getInstance();
            if(p==mc.player && hand==InteractionHand.MAIN_HAND && !ReplayBridge.active()
                    && stick(p.getMainHandItem()) && !p.isSpectator()){
                long hit=System.nanoTime();
                if(prefs.animation)motion.strike(prefs.shot,hit);
                if(hit-hitSound>98_000_000L){hitSound=hit;impact((int)Math.floorMod(hit,3));}
            }
            return InteractionResult.PASS;
        });
    }
    static Player self(){return state==null?null:state.self();}
    static Match match(){return state==null?null:state.match();}
    static boolean live(){return state!=null && System.nanoTime()-received<7_000_000_000L;}
    static double now(){return clock.at(System.nanoTime());}
    static String message(){return System.nanoTime()<messageEnd?message:"";}
    static void notice(String text){message=text;messageEnd=System.nanoTime()+4_000_000_000L;}
    static boolean busy(){return pending!=null || running!=null && !running.op.equals("poll");}
    static void command(String op,String arg){command(op,arg,match()==null?0:match().id());}
    static void command(String op,String arg,int match){
        if(busy()){notice("Дождитесь ответа");return;}
        if(!prefs.join || key==null){notice("Сначала подключитесь к лиге");return;}
        if(!op.equals("claim") && !live()){notice("Нет связи с лигой");return;}
        pending=new Command(op,arg,match,match()==null?0:match().rev());
        blocked=false;
    }
    static void save(){
        try{
            if(file==null)throw new IOException();
            var tmp=Files.createTempFile(folder,"phl-",".tmp");
            Files.writeString(tmp,JSON.toJson(prefs));
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
        }catch(IOException ex){notice("Не удалось сохранить профиль");}
    }
    private static void load(Minecraft mc){
        uuid=mc.player==null?mc.getUser().getProfileId():mc.player.getUUID();
        name=mc.player==null?mc.getUser().getName():mc.player.getGameProfile().name();
        prefs=new Prefs();prefs.normalize();key=null;file=null;
        try{
            Files.createDirectories(folder);
            // Keep the bound profile on offline-mode servers and on the launcher screen.
            UUID launcher=mc.getUser().getProfileId();
            Path link=folder.resolve(launcher+".profile");
            boolean sameUser=name.equalsIgnoreCase(mc.getUser().getName());
            if(sameUser)uuid=PhlProfile.resolve(folder,launcher,name,mc.player==null?null:mc.player.getUUID());
            file=folder.resolve(uuid+".json");
            if(Files.exists(file)){
                var loaded=JSON.fromJson(Files.readString(file),Prefs.class);
                if(loaded!=null){loaded.normalize();prefs=loaded;}
            }
            Path privateFile=folder.resolve(uuid+".key");
            if(!Files.exists(privateFile)){
                byte[] bytes=new byte[32];new java.security.SecureRandom().nextBytes(bytes);
                Files.writeString(privateFile,HexFormat.of().formatHex(bytes),StandardOpenOption.CREATE_NEW);
            }
            key=Files.readString(privateFile).strip();
            if(!key.matches("[a-f0-9]{64}"))throw new IOException();
            if(sameUser && mc.player!=null && !Files.exists(link))
                Files.writeString(link,uuid.toString(),StandardOpenOption.CREATE_NEW);
        }catch(Exception e){key=null;notice("Проверьте папку config/notpulse");}
    }
    static void join(){
        if(prefs.join){
            stop();
            prefs.join=false;
        }else{prefs.join=true;blocked=false;due=0;}
        save();
    }
    private static void stop(){
        scoreboard.close();
        stopGame=0;
        Support.reset();
        TeamMedia.reset();
        ArenaVoice.cancel();
        ArenaAudio.stop();
        GoalExplosion.reset();GoalReplay.reset();DecalLayer.clear();
        if(task!=null)task.cancel(true);
        if(state!=null && key!=null && connection!=LOBBY){
            UUID u=uuid;String n=name,k=key;
            Thread.startVirtualThread(()->{try{request(u,n,k,"leave","",0,0);}catch(Exception ignored){}});
        }
        PulseAlerts.disconnect();
        state=null;StickRegistry.reset();directory=null;clock.reset();task=null;pending=running=null;badges.clear();blocked=false;
        due=hitSound=received=lineUntil=soundReady=0;lastSound=0;motion.clear();inertia.reset();StickGear.reset();
    }
    private static void network(long now){
        if(!prefs.join || key==null)return;
        if(task!=null && task.isDone()){
            var done=running;running=null;
            try{
                var old=match();
                Sample sample=task.join();
                var previous=state;
                state=sample.state();
                StickRegistry.receive(state);
                if(state.gift()!=null && previous!=null && previous.daily()!=null && !state.gift().equals(previous.gift())){
                    var gift=state.gift();
                    notice(gift.sender()+" дарит брелок «"+PhlScreen.DESIGNS[1][gift.charm()]+"»");
                    var local=Minecraft.getInstance().player;
                    if(local!=null)local.sendSystemMessage(Component.literal("PHL  •  "+LeagueText.show(message())).withStyle(ChatFormatting.GOLD));
                }
                var receipt=state.receipt();
                if(previous!=null && receipt!=null && !receipt.equals(previous.receipt()) &&
                        !receipt.sender().equalsIgnoreCase(state.self().name())){
                    String credit="+"+receipt.amount()+" PHL  •  "+receipt.sender();
                    notice(credit);
                    var local=Minecraft.getInstance().player;
                    if(local!=null)local.sendSystemMessage(Component.literal(LeagueText.show(credit)).withStyle(ChatFormatting.GOLD));
                }
                if(state.clubs()!=null)directory=state.clubs();
                if(Minecraft.getInstance().gui.screen() instanceof PhlScreen screen)
                    screen.complete(done.op,done.arg);
                clock.update(state.now(),sample.start(),sample.finish());
                PulseAlerts.receive(state);
                badges.clear();
                for(var p:state.players())if(p.online()){
                    badges.put(p.uuid(),p);
                    var con=Minecraft.getInstance().getConnection();
                    var avatar=con==null?null:con.getPlayerInfo(p.name());
                    if(avatar!=null)badges.put(avatar.getProfile().id(),p);
                }
                var m=match();
                if(connection!=LOBBY)ArenaAudio.update(previous,m,live());
                if(done.op.equals("sound"))soundReady=sample.finish()+8_000_000_000L;
                TeamMedia.sync(state);
                Support.received(state,connection!=LOBBY && received!=0);
                var s=state.sound();
                if(s!=null && s.at()>lastSound && s.kit()>=0 && s.kit()<PACKS.length && s.voice()>=0 && s.voice()<4){
                    if(connection!=LOBBY && received!=0 && (s.side()<0 || m.side(state.me())==s.side() || state.me()==m.ref())){
                        lastLine=s.by()+"   "+VOICES[s.kit()][s.voice()];
                        lineUntil=now+3_000_000_000L;
                        cue(s.kit(),s.voice());
                    }
                    lastSound=s.at();
                }
                if(old!=null && old.id()==m.id() && !old.phase().equals("final") && m.phase().equals("final")
                        && m.earned()>0 && Minecraft.getInstance().player!=null)
                    Minecraft.getInstance().player.sendSystemMessage(Component.literal(LeagueText.english()?"PHL  •  Victory! +"+m.earned()+" coins":"PHL  •  Победа! +"+m.earned()+" койнов").withStyle(ChatFormatting.GOLD));
                var viewer=Minecraft.getInstance().player;
                if(viewer!=null && connection!=LOBBY){
                    if(previous!=null)for(var game:state.history()){
                        var result=game.ballot();
                        if(result==null || !result.eligible() || result.winners().isEmpty())continue;
                        if(previous.history().stream().anyMatch(g->g.id()==game.id() && g.ballot()!=null && g.ballot().winners().isEmpty())){
                            var winners=result.winners().stream().map(state::name).limit(3).toList();
                            String more=result.winners().size()>3?"  +"+(result.winners().size()-3):"";
                            PulseAlerts.winner(game.id(),String.join(", ",winners)+more);
                        }
                    }
                    if(state.ink().stream().anyMatch(a->a.incoming() && (previous==null || !previous.ink().contains(a))))
                        viewer.sendSystemMessage(Component.literal(LeagueText.show("PHL  •  У вас просят автограф. Клюшка → Запросы")).withStyle(ChatFormatting.AQUA));
                }
                received=sample.finish();
                if(connection!=LOBBY){
                    GoalExplosion.update(old,m,state.now());GoalReplay.update(old,m);
                }
                long period=m.active()?300_000_000L:1_200_000_000L;
                due=Math.max(now+40_000_000L,sample.start()+period);
                if(done.op.equals("grant")){
                    var parts=done.arg.split("[|]");
                    notice("Начислено "+parts[1]+" PHL  •  "+parts[0]);
                }else if(done.op.equals("place"))notice("Расположение наклеек сохранено");
                else if(done.op.equals("opencase"))notice("");
                else if(done.op.equals("prepare"))notice("Время стоит. Нажмите «Пуск таймера» или "+label(timer));
                else if(done.op.equals("arena"))notice(done.arg.equals("stop")?"Сигнал остановлен":"Сигнал отправлен участникам матча");
                else if(done.op.equals("author"))notice("Автор гола обновлён");
                else if(done.op.equals("tasks"))notice("Получено "+state.payout()+" PHL за задания");
                else if(done.op.equals("pick"))notice(done.arg.equals("cancel")?"Ставка отменена. Койны возвращены":"Ставка принята");
                else if(done.op.equals("gift"))notice("Брелок отправлен игроку "+done.arg.split("[|]")[1]);
                else if(done.op.equals("upgrade"))notice("Новая наклейка в «Моих вещах»");
                else if(done.op.equals("sell"))notice("Предмет выставлен. Снять его можно в разделе «Мои лоты»");
                else if(done.op.equals("unsell"))notice("Предмет возвращён в «Мои вещи»");
                else if(done.op.equals("buyoffer"))notice("Покупка в коллекции. Откройте «Мои вещи»");
                else if(done.op.equals("signink"))notice(done.arg.startsWith(state.me()+":")?"Ваш автограф на клюшке":"Автограф отправлен");
                else if(done.op.equals("askink"))notice("Запрос отправлен игроку "+done.arg);
                else if(done.op.equals("paintstick") || done.op.equals("paintgrid"))notice("Рисунки сохранены на клюшке");
                else if(done.op.equals("design")){
                    boolean numbered=viewer!=null && StickRegistry.get(viewer.getMainHandItem())!=null;
                    notice(numbered?"Профиль сохранён. Для переноса откройте «Номер и StatTrak».":"Оформление клюшки сохранено");
                }else if(done.op.equals("equipdrop") && done.arg.startsWith("paint|") && !done.arg.equals("paint|0")
                        && self()!=null && (self().design().flags(0)&3)!=0){
                    notice("Раскраска надета. Чтобы увидеть её цвета, сбросьте ручную покраску.");
                }
                else if(done.op.equals("tip"))notice("Осталось похвал   "+(state.tips()==null?0:state.tips().left()));
                else if(done.op.equals("mvp"))notice("Голос принят");
                else if(!done.op.equals("poll"))notice(done.op.equals("claim")?"Профиль подтверждён":"Готово");
            }catch(CompletionException ex){
                if(ex.getCause() instanceof Rejected r){
                    notice(r.getMessage());blocked=pending==null && state==null && done.op.equals("poll") && !r.getMessage().contains("запросов");
                    if((done.op.equals("spray") || done.op.equals("cheer")) && Minecraft.getInstance().player!=null)
                        Minecraft.getInstance().player.sendOverlayMessage(Component.literal(r.getMessage()));
                    if(done.op.equals("sound") && Minecraft.getInstance().player!=null)
                        Minecraft.getInstance().player.sendSystemMessage(Component.literal("PHL  •  "+r.getMessage()));
                }else if(done.op.equals("opencase")){
                    notice("Нет ответа. Проверьте предметы и баланс перед повторным открытием.");
                }else if(done.op.equals("grant")){
                    notice("Нет ответа. Проверьте начисление перед повтором.");
                }else{notice("Лига недоступна. Повторное подключение…");}
                if(done.op.equals("tip"))PulseAlerts.info("Похвала",message());
                // A denied cosmetic action must not stall delivery of match clock updates.
                due=now+(ex.getCause() instanceof Rejected && !done.op.equals("poll") && !blocked?300_000_000L:3_000_000_000L);
            }finally{task=null;}
        }
        if(stopGame!=0 && task==null && pending==null){
            if(match()!=null && match().id()==stopGame)pending=new Command("arena","stop",stopGame,match().rev());
            stopGame=0;
        }
        if(task!=null || blocked || pending==null && now<due)return;
        Command job=pending==null?new Command("poll","",0,0):pending;
        pending=null;running=job;
        UUID u=uuid; String n=name,k=key;
        boolean lobby=connection==LOBBY;
        boolean clubs=Minecraft.getInstance().gui.screen() instanceof PhlScreen screen && screen.needsClubs();
        var ranking=Minecraft.getInstance().gui.screen() instanceof PhlScreen screen?screen.ranking():null;
        Map<String,Object> more=Minecraft.getInstance().gui.screen() instanceof PhlScreen screen?screen.extra.query():Map.of();
        var inventory=StickRegistry.scan(Minecraft.getInstance(),lobby);
        var display=StickDisplay.of(prefs.shareStick,prefs.stick,prefs.dragons());
        int end=job.op.equals("goal")?GoalExplosion.end():0;
        task=CompletableFuture.supplyAsync(()->{
            try{return request(u,n,k,job.op,job.arg,job.match,job.rev,lobby,clubs,display,end,ranking,inventory,more);}
            catch(Exception e){throw new CompletionException(e);}
        },r->Thread.startVirtualThread(r));
    }
    static boolean needsCode(){return blocked;}
    static void retry(){blocked=false;due=0;}
    static String link(){return !prefs.join?"Локально":blocked?"Нужен код":live()?"В сети":state==null?"Входим…":"Нет связи";}
    private static boolean pressed(KeyMapping binding){
        boolean click=binding.consumeClick();
        while(binding.consumeClick()){} // discard repeats queued within a single frame
        return click;
    }
    static String label(KeyMapping binding){
        if(binding.isUnbound())return "—";
        String code=binding.saveString();
        if(LeagueText.english() && code.startsWith("key.keyboard.") && code.length()==14)
            return code.substring(13).toUpperCase(java.util.Locale.ROOT);
        return binding.getTranslatedKeyMessage().getString();
    }
    static String controls(Match m,double t){
        String action=m.timerAction(t);
        if(action.isEmpty())return "";
        return label(timer)+"  "+action+(m.phase().equals("play")?
            "      "+label(homeGoal)+"  Гол дома      "+label(awayGoal)+"  Гол гостей":"");
    }
    private static void signalMessage(String text){
        notice(text);
        var mc=Minecraft.getInstance();
        if(mc.player!=null && mc.gui.screen()==null)mc.player.sendOverlayMessage(Component.literal(LeagueText.show(text)));
    }
    private static int stopGame;
    static boolean stoppingArena(){return stopGame!=0;}
    static void signal(){signal("whistle");}
    static void signal(String cue){
        var me=self();var m=match();var mc=Minecraft.getInstance();
        if(!live() || me==null || !me.ref() || m==null || !m.active() || me.id()!=m.ref() ||
                mc.player==null || ReplayBridge.active()){
            signalMessage("Сигналы доступны судье текущего матча");return;
        }
        if(cue.equals("stop")){
            ArenaVoice.cancel();ArenaAudio.stop();stopGame=m.id();
        }else command("arena",cue);
    }
    private static boolean signalHeld;
    private static void refereeKeys(Minecraft mc,boolean inGame){
        boolean blow=pressed(whistle);
        if(blow && !signalHeld && inGame && mc.gui.screen()==null && mc.gui.overlay()==null && !mc.isPaused())signal();
        signalHeld=whistle.isDown();
        String result=ArenaVoice.poll();
        if(!result.isEmpty())signalMessage(result);
        boolean time=pressed(timer),home=pressed(homeGoal),away=pressed(awayGoal);
        boolean repeat=held;
        held=timer.isDown() || homeGoal.isDown() || awayGoal.isDown();
        if(repeat || !inGame || mc.gui.screen()!=null || mc.gui.overlay()!=null || mc.isPaused() ||
                (time?1:0)+(home?1:0)+(away?1:0)!=1 || busy() || !live())return;
        Match m=match();Player me=self();
        long tick=System.nanoTime();
        if(m==null || me==null || !me.ref() || m.ref()!=me.id() || !m.scored(me)
                || tick-lastWhistle<350_000_000L || m.timerAction(now()).isEmpty())return;
        if(!time && !m.phase().equals("play"))return;
        lastWhistle=tick;
        if(time)command(m.timerCommand(),"");
        else command("goal",home?"0":"1");
    }
    static void tick(Minecraft mc){
        Object conn=mc.player==null || mc.level==null || ReplayBridge.active()?null:mc.getConnection();
        if(!ReplayBridge.active() && mc.player==null && mc.gui.screen() instanceof PhlScreen)conn=LOBBY;
        if(connection!=conn){
            PuckCamera.reset();stop();connection=conn;
            dim="";maps.clear();names.clear();game=0;recording=false;manual=false;
            if(conn!=null)load(mc);
        }
        boolean tipPressed=pressed(tipPlayer);
        boolean returning=pressed(tipBack);
        if(pressed(skipReplay))GoalReplay.skip();
        GoalReplay.tick();
        boolean toggleView=pressed(camera);
        boolean lookPressed=pressed(look) && !inspectHeld;
        inspectHeld=look.isDown();
        refereeKeys(mc,conn!=null && conn!=LOBBY);
        if(conn==null)return;
        long now=System.nanoTime();
        if(conn!=LOBBY && prefs.join)StickRegistry.handChanged(mc);
        network(now);
        scoreboard.tick(state,conn!=LOBBY && live() && prefs.join,now());
        Support.keys(mc,conn!=LOBBY);
        ArenaAudio.tick();
        TeamMedia.pump();
        if(conn==LOBBY)return;
        var fixture=match();
        if(live() && fixture!=null && fixture.active() && fixture.rink()!=null){
            var field=fixture.rink();
            if(mc.level.dimension().identifier().toString().equals(field.dim()) &&
                    (!sameRink(field) || game!=fixture.id() || manual || !recording))takeRink(mc,field);
        }else if(!manual)recording=false;
        if(toggleView && mc.gui.screen()==null && mc.gui.overlay()==null)PuckCamera.toggle(mc);
        PuckCamera.tick(mc);
        GoalExplosion.track(mc,match());
        if(!stick(mc.player.getMainHandItem()) || mc.player.isUsingItem() || mc.player.isSpectator()){
            motion.clear();inertia.reset();
        }else if(motion.takeCatch(now) && prefs.stickModel && PulseClient.settings.motion
                && mc.options.getCameraType().isFirstPerson() && mc.gui.screen()==null && !mc.isPaused()){
            sound("hit1",prefs.hitVolume/350f);
        }
        if(returning && mc.gui.screen()==null && mc.gui.overlay()==null)PulseAlerts.reply();
        if(tipPressed && mc.gui.screen()==null && mc.gui.overlay()==null){
            if(!live() || state.tips()==null || !state.tips().enabled())
                PulseAlerts.info("Типнуть игрока","Доступно во время матча и голосования за MVP");
            else if(state.tips().left()==0)PulseAlerts.info("Все три похвалы отправлены","Новые появятся в следующем матче");
            else mc.gui.setScreen(PhlScreen.tipping(state.match().id()));
        }
        while(open.consumeClick())if(mc.gui.screen()==null)mc.gui.setScreen(PhlScreen.shortcut());
        while(voice.consumeClick())if(mc.gui.screen()==null)mc.gui.setScreen(new PhlScreen(true));
        if(lookPressed && !PuckCamera.active() && mc.gui.screen()==null && mc.gui.overlay()==null && !mc.isPaused()
                && !mc.player.isUsingItem() && !mc.player.isSpectator()){
            if(stick(mc.player.getMainHandItem()))inspectNow();
            else mc.player.sendSystemMessage(Component.literal(LeagueText.english()?"NotPulse  •  Hold a stick. Choose an item in "+label(open)+" → Stick.":"NotPulse  •  Возьмите клюшку. Выбор предмета в меню "+label(open)+" → Клюшка."));
        }
        sample(mc,now);
    }
    static boolean sameRink(Rink r){
        return r!=null && r.dim().equals(dim) && r.x()==centerX && r.y()==centerY && r.z()==centerZ
                && alongZ==r.axis().equals("Z");
    }
    static void takeRink(Minecraft mc,Rink r){
        if(!mc.level.dimension().identifier().toString().equals(r.dim())){
            notice("Площадка в другом измерении");return;
        }
        if(!sameRink(r) || game!=match().id() || manual){
            dim=r.dim();centerX=r.x();centerY=r.y();centerZ=r.z();alongZ=r.axis().equals("Z");resetMap();
        }
        manual=false;recording=true;
        notice("Карта судьи загружена");
    }
    static String arena(){
        return centerX+"|"+centerY+"|"+centerZ+"|"+(alongZ?"Z":"X")+"|"+dim;
    }
    static void center(Minecraft mc){
        centerX=mc.player.getBlockX();centerZ=mc.player.getBlockZ();centerY=mc.player.getBlockY();
        dim=mc.level.dimension().identifier().toString();
        alongZ=mc.player.getDirection().getAxis()==net.minecraft.core.Direction.Axis.Z;
        resetMap();recording=true;manual=true;
    }
    static void resetMap(){maps.clear();names.clear();sampleAt=0;game=match()==null?0:match().id();}
    private static void sample(Minecraft mc,long now){
        if(!recording || mc.isPaused() || !dim.equals(mc.level.dimension().identifier().toString())){sampleAt=0;return;}
        var m=match();
        if(!manual && m!=null && m.id()>0){
            if(!live() || !m.phase().equals("play") || m.remaining(now())<=0){sampleAt=0;return;}
            if(m.id()!=game)resetMap();
        }
        if(sampleAt==0){sampleAt=now;return;}
        long ms=(now-sampleAt)/1_000_000;
        if(ms<90)return;
        sampleAt=now;
        if(ms>500)return;
        for(var p:mc.level.players()){
            if(p.isSpectator() || Math.abs(p.getBlockY()-centerY)>3)continue;
            int idx=IceMap.cell(p.getBlockX()-centerX,p.getBlockZ()-centerZ,alongZ);
            if(idx<0)continue;
            var id=p.getUUID();
            if(!maps.containsKey(id) && maps.size()>=128)continue;
            maps.computeIfAbsent(id,k->new IceMap()).add(idx,ms);
            names.putIfAbsent(id,p.getGameProfile().name());
        }
    }
    static void export(UUID id){
        IceMap map=maps.get(id);
        if(map==null){notice("Нет данных");return;}
        StringBuilder csv=new StringBuilder("x,z,ms\n");
        for(int i=0;i<map.cells.length;i++){
            int x=i%53-26,z=i/53-14;
            csv.append(centerX+(alongZ?-z:x)).append(',').append(centerZ+(alongZ?x:z)).append(',').append(map.cells[i]).append('\n');
        }
        try{
            Files.writeString(folder.resolve("ice-"+id+"-"+System.currentTimeMillis()+".csv"),csv);
            notice("CSV сохранён в config/notpulse");
        }catch(IOException e){notice("Не удалось сохранить CSV");}
    }
    static void inspectNow(){
        long now=System.nanoTime();
        if(!motion.canInspect(now))return;
        int gesture=StickMotion.INSPECT;
        if(prefs.stickModel && PulseClient.settings.motion){
            int n=java.util.concurrent.ThreadLocalRandom.current().nextInt(5);
            gesture=prefs.gesture==0?(n<3?StickMotion.INSPECT:n==3?StickMotion.SPIN:StickMotion.TOSS)
                    :StickMotion.INSPECT+prefs.gesture-1;
        }
        if(motion.inspect(now,gesture))sound("inspect",prefs.hitVolume/115f);
    }
    static void sound(String event,float volume){
        if(!prefs.sounds || volume<=0)return;
        var id=Identifier.fromNamespaceAndPath("pulsecps","phl."+event);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(id),1f,volume));
    }
    static void cue(int kit,int n){sound("kit"+kit+"_"+n,prefs.voiceVolume/100f);}
    static void impact(int i){sound("hit"+i,prefs.hitVolume/100f);}
    static String item(ItemStack stack){return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();}
    static boolean stick(ItemStack stack){return !stack.isEmpty() && (prefs.stick.equals(item(stack)) || StickRegistry.get(stack)!=null);}
    public static boolean customSwing(ItemStack stack,InteractionHand hand){
        return hand==InteractionHand.MAIN_HAND && prefs.animation && stick(stack) && !ReplayBridge.active();
    }
    public static void pose(PoseStack pose,ItemStack stack,InteractionHand hand,float swing,float equip,
                            net.minecraft.client.renderer.state.level.PlayerRenderState player,
                            net.minecraft.client.renderer.SubmitNodeCollector nodes,int light){
        if(hand!=InteractionHand.MAIN_HAND || !stick(stack) || ReplayBridge.active())return;
        if(!prefs.animation && swing>0)motion.clear();
        long now=System.nanoTime();
        var p=motion.frame(now,prefs.shot,prefs.animation?swing:0);
        boolean hold=prefs.stickModel && prefs.inspectHands && Minecraft.getInstance().player!=null && !Minecraft.getInstance().player.isSpectator();
        if(!hold && !prefs.animation && p==StickMotion.REST && prefs.grip==0)return;
        var physical=prefs.stickModel && PulseClient.settings.motion?motion.physical(now):null;
        if(physical!=null)p=motion.action(now,p);
        boolean pack=altaiGrip();
        p=motion.held(now,p,prefs.grip==StickMotion.ALTAI && !pack?0:prefs.grip);
        int dir=Minecraft.getInstance().player!=null && Minecraft.getInstance().player.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT?-1:1;
        // Vanilla lowers the item by 0.6 * equip during attack recovery. Keep the
        // physical grip steady without changing cooldowns or item switching.
        boolean same=customSwing(stack,hand) && Minecraft.getInstance().player!=null
                && stick(Minecraft.getInstance().player.getMainHandItem());
        float correction=same?.6f*equip*motion.lift(now):0;
        float strike=same && prefs.stickModel && prefs.inspectHands && PulseClient.settings.motion?(float)motion.strikeWeight(now):0;
        var mc=Minecraft.getInstance();
        if(same && prefs.stickModel && PulseClient.settings.motion && !mc.isPaused()){
            var v=mc.player.getDeltaMovement();
            double action=Math.max(physical==null?0:physical.weight(),motion.strikeWeight(now));
            inertia.update(now,player.firstPersonHandsAndItems.viewYRot,v.x*20,v.y*20,v.z*20,
                    mc.player.onGround() && !mc.player.isPassenger(),action);
            pose.translate(inertia.x,inertia.y,inertia.z);
            pose.rotate(Axis.XP.rotation(inertia.pitch));
            pose.rotate(Axis.ZP.rotation(inertia.roll));
        }else inertia.reset();
        PoseStack dest=pose;
        if(physical!=null || strike>0 || hold){
            pose=new PoseStack();
            pose.translate(dir*.56f,-.52f-.6f*equip,-.72f);
        }
        pose.translate((float)(dir*(p.x()-(same || pack?.06:0))),(float)p.y()+correction,(float)p.z());
        // Pivot at the lower grip of the NotPulse shaft instead of the model centre.
        if(prefs.stickModel)pose.translate(dir*.055f,-.155f,.078f);
        pose.rotate(Axis.ZP.rotationDegrees((float)(dir*p.roll())));
        pose.rotate(Axis.YP.rotationDegrees((float)(dir*p.yaw())));
        pose.rotate(Axis.XP.rotationDegrees((float)p.pitch()));
        if(prefs.stickModel)pose.translate(-dir*.055f,.155f,-.078f);
        if(pack)StickGear.applyPackGrip(pose,dir,motion.packWeight(now));
        if(dest!=pose)StickHands.apply(dest,pose.last().pose(),physical,strike,dir,equip,player,nodes,light);
    }
    static boolean altaiGrip(){return prefs.stickModel && prefs.grip==StickMotion.ALTAI;}
    static void selectGrip(int index){
        prefs.grip=Math.clamp(index,0,StickMotion.GRIPS.length-1);
        motion.clear();save();
    }
    static void chooseStick(String id){
        prefs.stick=id;prefs.customStick=!DEFAULT_STICK.equals(id);motion.clear();save();
    }
    static void shotStyle(){
        motion.clear();
        if(!prefs.animation){prefs.animation=true;prefs.shot=0;}
        else if(prefs.shot==0)prefs.shot=1;
        else prefs.animation=false;
        save();
    }
    static Component decorate(UUID id,Component base){
        if(!live() || ReplayBridge.active())return base;
        var p=badges.get(id);
        if(p==null)return base;
        var out=Component.empty();
        if(p.fan()>0)out.append(Support.badge(p.fan(),p.fanName()));
        if(p.ref())out.append(Component.literal(LeagueText.show("Судья ")).withStyle(ChatFormatting.GOLD));
        if(p.plus())out.append(Component.literal("✦ ").withStyle(ChatFormatting.YELLOW));
        if(!p.tag().isEmpty())out.append(Component.literal("["+p.tag()+"] ").withColor(PulseCanvas.readable(PulseClient.settings.accentArgb()) & 0xffffff));
        return out.append(base);
    }
    static void draw(GuiGraphicsExtractor graphics,Minecraft mc){
        var m=match();
        if(!prefs.join || m==null || ReplayBridge.active())return;
        if(!prefs.board){GoalExplosion.hud(graphics,mc,0);return;}
        String line=System.nanoTime()<lineUntil?lastLine:"";
        boolean active=m.active() || m.phase().equals("final") && m.finished()>0 && now()-m.finished()<30;
        if(!active && line.isEmpty())return;
        boolean connected=live(),authorized=connected && m.scored(self());
        boolean judge=authorized && m.ref()==state.me() && m.active();
        String score=authorized && prefs.overlay.score?m.score()[0]+"  :  "+m.score()[1]:"";
        var view=prefs.overlay.select(active,m.home(),m.away(),score,
                connected?duration(m.remaining(now())):"—",m.period(),connected?m.status(now()):"Нет связи",
                judge?controls(m,now()):"",line);
        if(active && connected && prefs.overlay.bench)view=view.withBench(state.benchLine(now()));
        if(view.height()==0){GoalExplosion.hud(graphics,mc,0);return;}
        int sw=mc.getWindow().getWidth(),sh=mc.getWindow().getHeight(),gui=mc.getWindow().getGuiScale();
        double scale=Math.min(PulseHud.density(sw,sh),sw/560.);
        int width=(int)Math.ceil(view.width()*scale),hh=(int)Math.ceil(view.height()*scale);
        int accent=PulseClient.settings.accentArgb();
        if(!view.equals(prior) || accent!=priorAccent || hud.needsSize(width,hh)){
            try(var c=hud.begin(width,hh,accent)){
                c.g.scale(scale,scale);
                MatchOverlayPainter.draw(c,view);
            }
            hud.upload();prior=view;priorAccent=accent;
        }
        hud.blit(graphics,(sw-width)/2,12,gui);
        GoalExplosion.hud(graphics,mc,hh);
    }
    private Phl(){}
}
