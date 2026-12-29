package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import java.util.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

/** The league supplies content IDs only. Game assets never use an uploader's path or URL. */
public final class TeamMedia {
    static final int DEMO=900000001;
    static final String[] SLOTS={"logo","art1","art2","art3","cue1","cue2","cue3"};
    private record Data(byte[] bytes,BufferedImage image,PulseTexture texture,BakedGlyph glyph){}
    private static final LinkedHashMap<String,Data> cache=new LinkedHashMap<>(128,.75f,true);
    private static final LinkedHashMap<String,String> queue=new LinkedHashMap<>();
    private static final Set<String> loading=new HashSet<>();
    private static final Map<String,Long> retry=new HashMap<>();
    private static volatile Map<Integer,BakedGlyph> glyphs=Map.of();
    private static final int PRIVATE=0xf0000;
    private static long next;
    private static int generation;
    private static SupportSound playing;
    private static String pending;
    private static long deadline;

    static String id(int club,String slot){
        return Phl.state==null?"":Phl.state.asset(club,slot);
    }
    static String choice(int club,boolean art){
        String prefix=art?"art":"cue";
        String chosen=(art?Phl.prefs.arts:Phl.prefs.cues).get(club);
        if(chosen!=null && chosen.startsWith(prefix) && !id(club,chosen).isEmpty())return chosen;
        for(int i=1;i<=3;i++)if(!id(club,prefix+i).isEmpty())return prefix+i;
        return prefix+"1";
    }
    static void cycle(int club,boolean art){
        String prefix=art?"art":"cue";
        int n=choice(club,art).charAt(3)-'1';
        for(int d=1;d<=3;d++){
            String slot=prefix+(1+(n+d)%3);
            if(!id(club,slot).isEmpty()){
                (art?Phl.prefs.arts:Phl.prefs.cues).put(club,slot);Phl.save();return;
            }
        }
    }
    static int count(int club,boolean art){
        int n=0;
        for(int i=1;i<=3;i++)if(!id(club,(art?"art":"cue")+i).isEmpty())n++;
        return n;
    }
    static void need(int club,String slot){
        String hash=id(club,slot);
        if(hash.isEmpty() || cache.get(hash)!=null || loading.contains(hash) || queue.size()>=256)return;
        if(System.nanoTime()<retry.getOrDefault(hash,0L))return;
        queue.putIfAbsent(hash,slot);
    }
    static void sync(State state){
        if(state.media()==null)return;
        var clubs=new LinkedHashSet<Integer>();
        for(var p:state.players())if(p.online() && p.fan()>0)clubs.add(p.fan());
        if(state.cheer()!=null)need(state.cheer().club(),state.cheer().slot());
        if(state.sprays()!=null)for(var p:state.sprays())need(p.club(),p.slot());
        for(int club:clubs)need(club,"logo");
        // Keep space for shop previews and on-demand effects in a crowded lobby.
        int budget=Math.max(0,128-clubs.size());
        for(int club:clubs){
            if(budget<=0)break;
            for(String slot:state.media().getOrDefault(club,Map.of()).keySet()){
                if(slot.equals("logo"))continue;
                if(budget--<=0)break;
                need(club,slot);
            }
        }
        rebuild();
    }
    static BufferedImage decode(byte[] bytes,String slot)throws IOException{
        if(slot.startsWith("cue"))return null;
        int n=slot.equals("logo")?128:256;
        if(bytes.length<24 || ByteBuffer.wrap(bytes).getInt(16)!=n || ByteBuffer.wrap(bytes).getInt(20)!=n)
            throw new IOException("Invalid dimensions");
        var img=ImageIO.read(new ByteArrayInputStream(bytes));
        if(img==null || img.getWidth()!=n || img.getHeight()!=n)throw new IOException();
        return img;
    }
    static void install(String hash,byte[] data,BufferedImage img){
        if(cache.containsKey(hash))return;
        PulseTexture tex=null;
        if(img!=null){
            tex=new PulseTexture("media/"+hash);
            try(var c=tex.begin(img.getWidth(),img.getHeight(),0xffffffff)){c.g.drawImage(img,0,0,null);}
            tex.upload();
        }
        cache.put(hash,new Data(data,img,tex,img!=null && img.getWidth()==128?tex.logoGlyph():null));
        if(cache.size()>160){
            Data expired=cache.pollFirstEntry().getValue();
            if(expired.texture!=null)expired.texture.close();
        }
        rebuild();
    }
    static void pump(){
        long now=System.nanoTime();
        if(pending!=null && (now>=deadline || !Phl.live()))pending=null;
        if(pending!=null && cache.containsKey(pending)){
            if(Phl.prefs.fanSounds)play(cache.get(pending).bytes);
            pending=null;
        }
        if(!Phl.live() || queue.isEmpty() || loading.size()>=3 || now<next)return;
        next=now+180_000_000L;
        var entry=queue.pollFirstEntry();
        String hash=entry.getKey(),slot=entry.getValue();
        if(cache.containsKey(hash))return;
        int session=generation;
        String token=Phl.audioToken();
        loading.add(hash);
        Thread.startVirtualThread(()->{
            try{
                var data=fetchMedia(token,hash,!slot.startsWith("cue"));
                var img=decode(data,slot);
                Minecraft.getInstance().execute(()->{
                    if(session!=generation)return;
                    loading.remove(hash);retry.remove(hash);
                    install(hash,data,img);
                });
            }catch(Exception e){
                Minecraft.getInstance().execute(()->{
                    if(session!=generation)return;
                    loading.remove(hash);
                    if(retry.size()>256)retry.clear();
                    retry.put(hash,System.nanoTime()+8_000_000_000L);
                });
            }
        });
    }
    static BufferedImage custom(String hash){
        Data d=cache.get(hash);
        if(d!=null)return d.image;
        if(!loading.contains(hash) && queue.size()<256 && System.nanoTime()>=retry.getOrDefault(hash,0L))
            queue.putIfAbsent(hash,"art1");
        return null;
    }
    static BufferedImage image(int club,String slot){
        need(club,slot);
        var d=cache.get(id(club,slot));
        return d==null?null:d.image;
    }
    static Identifier spray(int club,String slot){
        String hash=id(club,slot);
        if(hash.isEmpty())hash=id(club,"logo");
        var d=cache.get(hash);
        return d==null || d.texture==null?null:d.texture.identifier();
    }
    static boolean sound(int club,String slot){
        String hash=id(club,slot);
        if(hash.isEmpty())return false;
        need(club,slot);
        var d=cache.get(hash);
        if(d!=null)play(d.bytes);
        else {pending=hash;deadline=System.nanoTime()+2_500_000_000L;}
        return true;
    }
    static void play(byte[] data){
        if(!Phl.prefs.sounds || Phl.prefs.voiceVolume<=0){Phl.notice("Включите звуки и громкость реплик");return;}
        var manager=Minecraft.getInstance().getSoundManager();
        if(playing!=null)manager.stop(playing);
        playing=new SupportSound(data,Phl.prefs.voiceVolume*.006f);
        manager.play(playing);
    }
    private static void rebuild(){
        if(Phl.state==null || Phl.state.media()==null)return;
        var current=new HashMap<Integer,BakedGlyph>();
        for(var e:Phl.state.media().entrySet()){
            var d=cache.get(e.getValue().get("logo"));
            if(d!=null && d.glyph!=null)current.put(code(e.getKey()),d.glyph);
        }
        glyphs=Map.copyOf(current);
    }
    static int code(int club){return PRIVATE+Math.floorMod(club-1,65536-64);}
    static int character(int club){return id(club,"logo").isEmpty()?0xe100+Support.slot(club):code(club);}
    public static boolean matches(FontDescription font){return Support.FONT.equals(font);}
    public static GlyphSource wrap(GlyphSource delegate){
        return new GlyphSource(){
            @Override public BakedGlyph getGlyph(int cp){
                if(cp<PRIVATE)return delegate.getGlyph(cp);
                var actual=glyphs.get(cp);
                return actual==null?delegate.getGlyph(0xe100+(cp-PRIVATE)%64):actual;
            }
            @Override public BakedGlyph getRandomGlyph(RandomSource random,int width){
                return delegate.getRandomGlyph(random,width);
            }
        };
    }
    static void reset(){
        generation++;pending=null;glyphs=Map.of();
        if(playing!=null)Minecraft.getInstance().getSoundManager().stop(playing);
        playing=null;
        for(var d:cache.values())if(d.texture!=null)d.texture.close();
        cache.clear();queue.clear();retry.clear();loading.clear();
    }
}
