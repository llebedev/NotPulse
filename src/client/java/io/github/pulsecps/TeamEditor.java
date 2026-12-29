package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlScreen.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.Minecraft;

/** A preview belongs to one captain, one club revision and one media slot. */
final class TeamEditor {
    final int id;
    private static final String[] NAMES={"Логотип","Граффити 1","Граффити 2","Граффити 3","Сигнал 1","Сигнал 2","Сигнал 3"};
    private int index,offset;
    private boolean loading,closed;
    private String ref,code,error="";
    private Path file;
    private byte[] sound;
    private BufferedImage preview;
    TeamEditor(Club c){id=c.id();}
    void close(){closed=true;clear();}
    void saved(){clear();}
    private String slot(){return TeamMedia.SLOTS[index];}
    private boolean audio(){return index>=4;}
    private void clear(){code=null;preview=null;sound=null;error="";file=null;offset=0;}
    void select(Path path){
        if(closed || loading || path==null || path.getFileName()==null)return;
        String suffix=path.getFileName().toString().toLowerCase(Locale.ROOT);
        if(!suffix.matches(audio()?".+[.](wav|ogg|mp3|flac)":".+[.](png|jpeg|jpg|webp)")){
            Phl.notice(audio()?"Выберите MP3, WAV, FLAC или OGG":"Выберите PNG, JPG или WebP");return;
        }
        clear();file=path;
    }
    private void pick(){
        int selected=index;
        MediaPicker.pick(path->{if(!closed && selected==index)select(path);});
    }
    private void prepare(Club club){
        if(loading || closed || file==null || !Phl.live() || !club.manages(Phl.self()))return;
        String token=Phl.audioToken(),key=club.ref(),kind=slot();
        int seconds=offset;
        var source=file;
        error="";loading=true;
        Thread.startVirtualThread(()->{
            try{
                var data=draftMedia(token,key,kind,seconds,source);
                String hash=songId(data);
                var img=TeamMedia.decode(data,kind);
                Minecraft.getInstance().execute(()->{
                    if(closed)return;
                    loading=false;preview=img;sound=data;ref=key;code=hash;
                });
            }catch(Exception e){
                Minecraft.getInstance().execute(()->{
                    loading=false;error=e instanceof Rejected?e.getMessage():"Не удалось загрузить файл. Повторите попытку.";
                });
            }
        });
    }
    private void shift(int seconds){
        offset=Math.clamp(offset+seconds,0,600);
        sound=null;code=null;error="";
    }
    void draw(PhlScreen ui,PulseCanvas c,Club club){
        ui.btn("‹  Назад",L,91,110,ui::exitPack);
        c.fit(club.name(),362,110,322,21,BOLD,FG);
        c.right("Набор поддержки",R,110,16,SEMI,c.accent);
        ui.rule(141);
        for(int i=0;i<NAMES.length;i++){
            int n=i,y=155+i*50;
            boolean over=ui.hot(232,y,206,43,()->{if(!loading && n!=index){clear();index=n;}});
            c.box(232,y,206,43,10,index==i?alpha(c.accent,35):over?HAIR:0x0affffff);
            c.text(NAMES[i],246,y+21,15,SEMI,index==i?c.accent:FG);
            if(!TeamMedia.id(id,TeamMedia.SLOTS[i]).isEmpty())c.icon("check",416,y+21,16,c.accent);
        }
        c.rect(455,160,1,333,HAIR);
        String kind=slot();
        boolean current=!TeamMedia.id(id,kind).isEmpty();
        boolean draft=code!=null;
        boolean stale=draft && !ref.equals(club.ref());
        c.text(NAMES[index],476,175,20,BOLD,FG);
        c.fitRight(loading?"Обработка…":draft?"Предпросмотр":current?"Опубликовано":"Свободно",R,175,260,14,SEMI,c.accent);
        c.box(476,203,146,146,14,0x77070b12);
        c.border(476,203,146,146,14,HAIR);
        if(audio()){
            ui.icon("sound",549,247,44,c.accent);
            if(draft || current)ui.btn("▶  Слушать",485,292,128,()->{
                if(draft)TeamMedia.play(sound);
                else TeamMedia.sound(id,kind);
            });
        }else{
            BufferedImage img=draft?preview:TeamMedia.image(id,kind);
            if(img!=null)c.g.drawImage(img,482,209,134,134,null);
            else ui.icon("team",549,276,66,SUB);
        }
        c.fit(audio()?"MP3, WAV, FLAC или OGG  ·  до 16 МБ":"PNG, JPG или WebP  ·  до 4 МБ",642,215,328,15,SEMI,FG);
        c.fit(audio()?"Берём до 3 секунд с выбранного места":"Статика, каждая сторона от 16 до 2048 px",642,243,326,14,MEDIUM,SUB);
        c.fit(file==null?"Перетащите файл в окно игры":file.getFileName().toString(),642,278,325,15,MEDIUM,file==null?SUB:FG);
        if(!loading)ui.btn(file==null?"Выбрать файл":"Другой файл",642,310,161,this::pick);
        if(file!=null && !loading)ui.btn("Подготовить",814,310,156,()->prepare(club));
        if(audio() && file!=null && !loading){
            c.text("Начало   "+offset+" с",476,388,15,SEMI,FG);
            ui.btn("−1 с",642,369,88,()->shift(-1));ui.btn("+1 с",738,369,88,()->shift(1));
            ui.btn("+10 с",834,369,95,()->shift(10));
        }else c.fit(index==0?"Появится у ника, в чате и на витрине.":audio()?"Громкость выравнивается автоматически.":"Прозрачный фон сохранится. Размер на льду — 1,5 блока.",476,388,493,14,MEDIUM,SUB);
        if(!error.isBlank() || stale)c.fit(stale?"Состав команды изменился. Подготовьте файл заново.":error,476,425,490,14,MEDIUM,CORAL);
        else c.fit(draft?"После публикации файл загрузится у всех автоматически.":"Проверенный файл можно посмотреть перед публикацией.",476,425,493,14,MEDIUM,SUB);
        if(current && !loading)ui.btn("Убрать",476,461,119,()->ui.confirm("Убрать «"+NAMES[index]+"»?",()->Phl.command("clubasset",club.ref()+"|"+kind+"|")));
        if(file!=null && !loading)ui.btn("Сбросить",608,461,140,this::clear);
        if(draft && !stale && !loading)ui.action("Опубликовать",762,461,208,()->{
            TeamMedia.install(code,sound,preview);
            Phl.command("clubasset",ref+"|"+kind+"|"+code);
        });
    }
}
