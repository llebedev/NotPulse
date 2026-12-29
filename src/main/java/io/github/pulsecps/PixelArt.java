package io.github.pulsecps;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Base64;

/** Fixed, indexed cell maps. 0 is transparent. One full stick fits in 456 bytes
 * (45 RGB bytes plus 822 four-bit cells), regardless of the number of gestures. */
final class PixelArt {
    static final int SIGN=5,MAX_COLORS=15;
    private static final int[] OFFSETS={0,198,354,510,666,0};
    static int columns(int zone){return zone==SIGN?48:zone==0?22:26;}
    static int rows(int zone){return zone==SIGN?12:zone==0?9:6;}
    private final boolean signature;
    private int[] cells;
    private record Step(int zone,int[] cells){}
    private final ArrayDeque<Step> past=new ArrayDeque<>(),future=new ArrayDeque<>();
    private Step before;
    private int lastX,lastY,brush,diameter;
    private String packed;
    private boolean stale;
    PixelArt(boolean signature){
        this.signature=signature;
        cells=new int[signature?576:822];
    }
    static boolean encoded(String s){return s!=null && s.startsWith("G");}
    static PixelArt decode(String data,boolean signature){
        var art=new PixelArt(signature);
        if(data==null)return art;
        if(!encoded(data) || data.length()!=(signature?445:609))throw new IllegalArgumentException();
        var raw=ByteBuffer.wrap(Base64.getUrlDecoder().decode(data.substring(1)));
        if(raw.remaining()!=45+art.cells.length/2)throw new IllegalArgumentException();
        var palette=new int[16];
        for(int i=1;i<16;i++)palette[i]=0xff000000|((raw.get()&255)<<16)|((raw.get()&255)<<8)|(raw.get()&255);
        for(int i=0;i<art.cells.length;i+=2){
            int pair=raw.get()&255;
            art.cells[i]=palette[pair>>4];art.cells[i+1]=palette[pair&15];
        }
        if(art.empty())throw new IllegalArgumentException();
        art.packed=data;
        return art;
    }
    boolean empty(){for(int value:cells)if(value!=0)return false;return true;}
    boolean used(int zone){
        for(int i=OFFSETS[zone],end=i+columns(zone)*rows(zone);i<end;i++)if(cells[i]!=0)return true;
        return false;
    }
    int at(int zone,int x,int y){return cells[OFFSETS[zone]+y*columns(zone)+x];}
    private static int find(int[] palette,int color){
        if(color==0)return 0;
        for(int i=1;i<=MAX_COLORS;i++){
            if(palette[i]==0)palette[i]=color;
            if(palette[i]==color)return i;
        }
        return -1;
    }
    private int[] palette(){
        int[] p=new int[16];
        for(int v:cells)if(find(p,v)<0)return null;
        return p;
    }
    int colors(){
        int[] p=palette();int n=0;
        if(p!=null)for(int v:p)if(v!=0)n++;
        return n;
    }
    String encode(){
        if(!stale)return packed;
        if(empty()){stale=false;return packed=null;}
        var p=palette();
        if(p==null)throw new IllegalStateException("Слишком много цветов");
        var raw=ByteBuffer.allocate(45+cells.length/2);
        for(int i=1;i<16;i++)raw.put((byte)(p[i]>>16)).put((byte)(p[i]>>8)).put((byte)p[i]);
        for(int i=0;i<cells.length;i+=2)
            raw.put((byte)((find(p,cells[i])<<4)|find(p,cells[i+1])));
        stale=false;
        return packed="G"+Base64.getUrlEncoder().withoutPadding().encodeToString(raw.array());
    }
    BufferedImage image(int zone,int scale){
        int w=columns(zone)*scale,h=rows(zone)*scale;
        var image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)image.setRGB(x,y,at(zone,x/scale,y/scale));
        return image;
    }
    void end(){
        if(before==null)return;
        if(!Arrays.equals(before.cells,cells)){
            past.push(before);
            if(past.size()>128)past.removeLast();
            future.clear();
        }
        before=null;
    }
    boolean active(){return before!=null;}
    int history(boolean forward,int fallback){
        end();
        var src=forward?future:past;
        if(src.isEmpty())return fallback;
        var step=src.pop();
        (forward?past:future).push(new Step(step.zone,cells));
        cells=step.cells;stale=true;return step.zone;
    }
    private void start(int zone){
        end();
        if((zone==SIGN)!=signature)throw new IllegalArgumentException();
        before=new Step(zone,cells);cells=cells.clone();stale=true;
    }
    void clear(int zone){
        start(zone);
        Arrays.fill(cells,OFFSETS[zone],OFFSETS[zone]+columns(zone)*rows(zone),0);
        end();
    }
    // A continuous mouse drag is one undo step, even at low frame rates.
    boolean begin(int zone,int x,int y,int argb,int width,boolean flood){
        start(zone);lastX=x;lastY=y;brush=argb;diameter=width;
        if(flood)fill(zone,x,y);else dot(zone,x,y);
        if(palette()==null){cells=before.cells;before=null;return false;}
        if(flood)end();
        return true;
    }
    private void dot(int zone,int x,int y){
        int dx=x-(diameter-1)/2,dy=y-(diameter-1)/2;
        for(int a=Math.max(0,dx);a<Math.min(columns(zone),dx+diameter);a++)
            for(int b=Math.max(0,dy);b<Math.min(rows(zone),dy+diameter);b++)
                cells[OFFSETS[zone]+b*columns(zone)+a]=brush;
    }
    void drag(int x,int y){
        if(before==null)return;
        int dx=x-lastX,dy=y-lastY,n=Math.max(Math.abs(dx),Math.abs(dy));
        if(n==0)return;
        for(int i=1;i<=n;i++)dot(before.zone,lastX+Math.round(dx*i/(float)n),lastY+Math.round(dy*i/(float)n));
        lastX=x;lastY=y;stale=true;
    }
    private void fill(int zone,int x,int y){
        int target=at(zone,x,y);
        if(target==brush)return;
        int w=columns(zone),h=rows(zone),offset=OFFSETS[zone];
        var q=new ArrayDeque<Integer>();
        q.add(y*w+x);
        while(!q.isEmpty()){
            int i=q.remove();
            if(cells[offset+i]!=target)continue;
            cells[offset+i]=brush;
            if(i%w>0)q.add(i-1);
            if(i%w<w-1)q.add(i+1);
            if(i>=w)q.add(i-w);
            if(i<(h-1)*w)q.add(i+w);
        }
    }
}
