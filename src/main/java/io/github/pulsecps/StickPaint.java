package io.github.pulsecps;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;

/** Five editable panels on the actual blade and shaft. UVs, stamps and brush sizes
 * are shared by the close-up editor, equipment preview and the world renderer. */
final class StickPaint {
    static final int LIMIT=32, BUDGET=456;
    static final int PEN=0,ERASER=1,BOLT=2,STAR=3,STRIPES=4,NUMBER=5;
    static DecalSurface.Frame frame(int i){
        int zone=i==0?0:i==4?2:1;
        double width=i==0?3.62:i==4?3.98:11.2/3;
        return new DecalSurface.Frame(zone,0,i==0?6.12:i==4?16.87:8.15+width*(i-2),i==0?1:0,
                0,0,width,i==0?1.50:i==4?.89:.86,0);
    }
    record Line(int zone,int tool,int size,int rgb,ArrayList<Integer> xy){
        Line(int zone,int tool,int size,int rgb){this(zone,tool,size,rgb&0xffffff,new ArrayList<>());}
        void append(int x,int y){
            int p=Math.clamp(x,0,255)*256+Math.clamp(y,0,255);
            if(xy.size()<2048 && (xy.isEmpty() || tool<=ERASER && xy.getLast()!=p))xy.add(p);
        }
    }
    static String encode(List<Line> lines){
        if(lines.isEmpty())return null;
        if(lines.size()>LIMIT)throw new IllegalArgumentException();
        var paths=new ArrayList<List<Integer>>();
        var squash=new double[lines.size()];
        for(var line:lines){
            var f=frame(line.zone);
            squash[paths.size()]=f.h()/f.w();
            paths.add(line.xy);
        }
        var keep=TraceReducer.simplify(paths,8,squash,(BUDGET-5*lines.size())/2);
        var bytes=ByteBuffer.allocate(BUDGET);
        for(int i=0;i<lines.size();i++){
            var line=lines.get(i);
            bytes.putInt(((line.zone<<5|line.tool<<2|line.size)<<24)|(line.rgb&0xffffff));
            int count=bytes.position();
            bytes.put((byte)0);
            for(int j=0;j<keep[i].length;j++)if(keep[i][j])bytes.putShort(line.xy.get(j).shortValue());
            bytes.put(count,(byte)((bytes.position()-count-1)/2));
        }
        return "P"+Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOf(bytes.array(),bytes.position()));
    }
    static List<Line> decode(String data){
        if(data==null)return List.of();
        if(!data.matches("P[A-Za-z0-9_-]{10,608}"))throw new IllegalArgumentException();
        var buf=ByteBuffer.wrap(Base64.getUrlDecoder().decode(data.substring(1)));
        List<Line> lines=new ArrayList<>();
        while(buf.hasRemaining()){
            if(buf.remaining()<7 || lines.size()==LIMIT)throw new IllegalArgumentException();
            int h=buf.getInt(),n=buf.get()&255;
            var l=new Line(h>>>29,(h>>>26)&7,(h>>>24)&3,h);
            if(l.zone>4 || l.tool>NUMBER || l.size>2 || n==0 || n*2>buf.remaining() || l.tool>1 && n!=(l.tool==NUMBER?2:1))throw new IllegalArgumentException();
            for(int i=0;i<n;i++)l.xy.add(buf.getShort()&65535);
            if(l.tool==NUMBER && l.xy.get(1)>99)throw new IllegalArgumentException();
            lines.add(l);
        }
        return lines;
    }
    record Panel(DecalSurface.Frame frame,BufferedImage image){}
    private static final LinkedHashMap<String,List<Panel>> cache=new LinkedHashMap<>(16,.75f,true);
    static List<Panel> panels(String data){return panels(data,null);}
    static List<Panel> panels(String data,String pixels){
        if(data==null && pixels==null)return List.of();
        String key=data+"."+pixels;
        var result=cache.get(key);
        if(result!=null)return result;
        List<Line> lines;
        try{lines=decode(data);}catch(IllegalArgumentException ex){return List.of();}
        PixelArt grid;
        try{grid=PixelArt.decode(pixels,false);}catch(IllegalArgumentException ex){grid=new PixelArt(false);}
        result=new ArrayList<>();
        for(int i=0;i<5;i++){
            int zone=i;
            if(!grid.used(zone) && lines.stream().noneMatch(l->l.zone==zone))continue;
            var f=frame(zone);
            int w=512,h=(int)Math.round(w*f.h()/f.w());
            var img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
            var g=img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            for(var l:lines)if(l.zone==zone)draw(g,l,w,h);
            // Composite the two layers once, on one surface, so there is no depth fighting.
            if(grid.used(zone)){
                g.setComposite(AlphaComposite.SrcOver);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.drawImage(grid.image(zone,1),0,0,w,h,null);
            }
            g.dispose();
            result.add(new Panel(f,img));
        }
        if(cache.size()>=24)cache.pollFirstEntry();
        cache.put(key,result);
        return result;
    }
    static double diameter(int tool,int size,double h){
        return h*(tool>=BOLT?.31+size*.22:(.033+size*size*.028)*(tool==ERASER?2.3:1));
    }
    private static void draw(Graphics2D g,Line l,int w,int h){
        g.setComposite(l.tool==ERASER?AlphaComposite.Clear:AlphaComposite.SrcOver);
        g.setColor(new Color(l.rgb));
        double diam=diameter(l.tool,l.size,h);
        double x=(l.xy.getFirst()>>>8)*w/255.,y=(l.xy.getFirst()&255)*h/255.;
        if(l.tool>=BOLT){
            var shape=stamp(l.tool,x,y,diam,l.tool==NUMBER?l.xy.get(1):0);
            g.setStroke(new BasicStroke((float)Math.max(1.2,diam*.052),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            int lum=(l.rgb>>>16)*3+((l.rgb>>>8)&255)*6+(l.rgb&255);
            g.setColor(new Color(lum>1000?0x0b121e:0xf2f5ff));g.draw(shape);
            g.setColor(new Color(l.rgb));g.fill(shape);return;
        }
        if(l.xy.size()==1){g.fill(new Ellipse2D.Double(x-diam*.5,y-diam*.5,diam,diam));return;}
        var p=new Path2D.Double();
        p.moveTo(x,y);
        for(int j=1;j<l.xy.size();j++){
            int v=l.xy.get(j);
            double a=(v>>>8)*w/255.,b=(v&255)*h/255.;
            p.quadTo(x,y,(x+a)*.5,(y+b)*.5);x=a;y=b;
        }
        p.lineTo(x,y);
        g.setStroke(new BasicStroke((float)diam,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(p);
    }
    static Shape stamp(int tool,double x,double y,double size,int number){
        if(tool==NUMBER){
            var font=new Font(Font.SANS_SERIF,Font.BOLD,128);
            var shape=font.createGlyphVector(new java.awt.font.FontRenderContext(null,true,true),Integer.toString(number)).getOutline();
            var b=shape.getBounds2D();
            var tx=AffineTransform.getTranslateInstance(x,y);
            tx.scale(size*.78/b.getHeight(),size/b.getHeight());
            tx.shear(-.12,0);tx.translate(-b.getCenterX(),-b.getCenterY());
            return tx.createTransformedShape(shape);
        }
        var path=new Path2D.Double();
        if(tool==BOLT){
            path.moveTo(.04,-.5);path.lineTo(-.34,.08);path.lineTo(-.07,.08);
            path.lineTo(-.22,.5);path.lineTo(.38,-.1);path.lineTo(.09,-.1);path.lineTo(.33,-.5);
        }else if(tool==STAR){
            for(int i=0;i<10;i++){
                double a=i*Math.PI/5-Math.PI/2,r=i%2==0?.5:.23;
                if(i==0)path.moveTo(0,-r);else path.lineTo(Math.cos(a)*r,Math.sin(a)*r);
            }
        }else for(int i=-1;i<=1;i++){
            double a=.27*i;
            path.moveTo(a-.25,.46);path.lineTo(a+.06,-.46);
            path.lineTo(a+.24,-.46);path.lineTo(a-.07,.46);path.closePath();
        }
        path.closePath();
        var t=AffineTransform.getTranslateInstance(x,y);t.scale(size,size);
        return t.createTransformedShape(path);
    }
}
