package io.github.pulsecps;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Base64;

/** Bounded, pen-up separated polyline. Author, recipient and approval belong to the league. */
final class PenTrace {
    static final int WIDTH=510,HEIGHT=127,MAX_LINES=32,WORDS=228;
    static final int[] COLORS={0xffffcb67,0xfff1f5ff,0xff64e9c5,0xff78baff,0xffff88ba};
    private final ArrayList<ArrayList<Integer>> paths=new ArrayList<>();
    private int points;
    int color,weight=1,custom=-1;
    int rgb(){return custom>=0?custom:COLORS[color]&0xffffff;}
    boolean empty(){return paths.isEmpty();}
    int lines(){return paths.size();}
    void undo(){if(!paths.isEmpty())points-=paths.removeLast().size();}
    void clear(){paths.clear();points=0;}
    void begin(int x,int y){
        if(lines()>=MAX_LINES || points>=8192)throw new IllegalStateException("Нет места для нового штриха");
        paths.add(new ArrayList<>());add(x,y);
    }
    void add(int x,int y){
        if(empty() || points>=8192)return;
        int n=(Math.clamp(x,0,WIDTH)<<7)|Math.clamp(y,0,HEIGHT);
        var path=paths.getLast();
        if(!path.isEmpty() && path.getLast()==n)return;
        path.add(n);points++;
    }
    boolean valid(){
        int x0=WIDTH,x1=0,y0=HEIGHT,y1=0;boolean moved=false;
        for(var path:paths){
            if(path.size()>1)moved=true;
            for(int n:path){
                x0=Math.min(x0,n>>7);x1=Math.max(x1,n>>7);
                y0=Math.min(y0,n&127);y1=Math.max(y1,n&127);
            }
        }
        return moved && Math.max(x1-x0,y1-y0)>=6;
    }
    String encode(){
        if(!valid())throw new IllegalArgumentException("Нарисуйте автограф");
        var keep=TraceReducer.simplify(paths,7,null,WORDS-lines()+1);
        int used=lines()-1;
        for(var row:keep)for(boolean selected:row)if(selected)used++;
        var data=ByteBuffer.allocate(used*2);
        for(int i=0;i<lines();i++){
            if(i!=0)data.putShort((short)-1);
            for(int j=0;j<keep[i].length;j++)if(keep[i][j])data.putShort(paths.get(i).get(j).shortValue());
        }
        String prefix=custom>=0?"C"+weight+String.format(java.util.Locale.ROOT,"%06X",custom):""+color+weight;
        return prefix+Base64.getUrlEncoder().withoutPadding().encodeToString(data.array());
    }
    static PenTrace decode(String ink){
        if(ink==null || !ink.matches("(?:[0-4][0-2]|C[0-2][0-9a-fA-F]{6})[A-Za-z0-9_-]{6,608}"))throw new IllegalArgumentException();
        var trace=new PenTrace();
        boolean custom=ink.startsWith("C");
        if(custom)trace.custom=Integer.parseInt(ink.substring(2,8),16);
        else trace.color=ink.charAt(0)-'0';
        trace.weight=ink.charAt(1)-'0';
        var data=ByteBuffer.wrap(Base64.getUrlDecoder().decode(ink.substring(custom?8:2)));
        if(data.remaining()%2!=0)throw new IllegalArgumentException();
        boolean start=true;
        while(data.hasRemaining()){
            int n=Short.toUnsignedInt(data.getShort());
            if(n==65535){
                if(start)throw new IllegalArgumentException();
                start=true;continue;
            }
            if((n>>7)>WIDTH || start && trace.lines()>=MAX_LINES)throw new IllegalArgumentException();
            if(start)trace.begin(n>>7,n&127);else trace.add(n>>7,n&127);
            start=false;
        }
        if(start || !trace.valid())throw new IllegalArgumentException();
        return trace;
    }
    private Path2D curves(){
        var shape=new Path2D.Double();
        for(var line:paths){
            int p=line.getFirst();double x=p>>7,y=p&127;
            shape.moveTo(x,y);
            if(line.size()==1)shape.lineTo(x+.05,y);
            for(int i=1;i<line.size();i++){
                p=line.get(i);double a=p>>7,b=p&127;
                shape.quadTo(x,y,(x+a)*.5,(y+b)*.5);
                x=a;y=b;
            }
            shape.lineTo(x,y);
        }
        return shape;
    }
    private void paint(Graphics2D g,Shape path,float width,boolean bordered){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Color tint=new Color(rgb());
        if(bordered){
            g.setStroke(new BasicStroke(width+6,1,1));g.setColor(new Color(0x0b121e));g.draw(path);
        }
        g.setPaint(custom>=0?tint:new GradientPaint(0,20,tint.brighter(),12,116,tint.darker().brighter()));
        g.setStroke(new BasicStroke(width,1,1));g.draw(path);
    }
    void draw(Graphics2D parent,int l,int t,int w,int h){
        var g=(Graphics2D)parent.create();
        g.translate(l,t);g.scale((double)w/WIDTH,(double)h/HEIGHT);
        paint(g,curves(),2.3f+weight*1.6f,false);
        g.dispose();
    }
    BufferedImage texture(){
        var im=new BufferedImage(600,150,BufferedImage.TYPE_INT_ARGB);
        var g=im.createGraphics();var curve=curves();var bounds=curve.getBounds2D();
        double scale=Math.min(574/Math.max(1,bounds.getWidth()),124/Math.max(1,bounds.getHeight()));
        var tx=AffineTransform.getTranslateInstance(300,75);
        tx.scale(scale,scale);tx.translate(-bounds.getCenterX(),-bounds.getCenterY());
        paint(g,tx.createTransformedShape(curve),5+weight*2.7f,true);
        g.dispose();return im;
    }
}