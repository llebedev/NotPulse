package io.github.pulsecps;

import java.awt.*;
import java.awt.geom.*;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Device-independent drawing operations. Coordinates are in the panel's design space. */
final class PulseCanvas implements AutoCloseable {
    static boolean classic(){return !PulseClient.settings.iosMenu;}
    static final int PANEL=0xff131e2d, SIDEBAR=0xff0e1520, BLOCK=0xff202d3f, LINE=0xff304155,
            HOVER=0xff29384b, FIELD=0xff0a1220, EDGE=0xff3a4b60, INK=0xff0b1413,
            FG=0xfff6f9ff, SUB=0xffb8c8db, SOFT=0xffdce7f3, DIM=0xffb5bbc6, OFF=0xff494c55,
            AMBER=0xffffc369, CORAL=0xffff8879, LILAC=0xffc7afff, BLACK=0xff000000, WHITE=0xffffffff;
    static final int[] ACCENTS=Settings.ACCENTS;
    static final int MEDIUM=500, SEMI=600, BOLD=700;
    private static final Font[] FACES={face(500),face(600),face(700)};
    private static final Map<Integer,Font> FONTS=new HashMap<>();
    final Graphics2D g;
    int accent, raw;

    PulseCanvas(Graphics2D graphics,int argb) {
        g=graphics;
        theme(argb);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
    // Retain the exact selected paint on large surfaces. Lift only fine strokes
    // and labels if the chosen shade would disappear against the glass.
    void theme(int argb) {
        raw=argb;
        accent=readable(raw);
    }
    static int readable(int argb) {
        if(luma(argb)>=160)return argb;
        int r=argb>>16&255,g=argb>>8&255,b=argb&255;
        int peak=Math.max(r,Math.max(g,b));
        if(peak>0 && peak<215){
            argb=0xff000000|(r*215/peak)<<16|(g*215/peak)<<8|b*215/peak;
        }
        int l=luma(argb);
        return l>=160?argb:Motion.tint(argb,WHITE,(160.-l)/(255.-l));
    }
    private static int luma(int rgb) {
        return (54*(rgb>>16&255)+183*(rgb>>8&255)+19*(rgb&255))>>8;
    }
    static int foreground(int rgb) {
        int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
        return 54*r*r+183*g*g+19*b*b<256*130*130?WHITE:INK;
    }
    private static Font face(int weight) {
        String path="/assets/pulsecps/fonts/onest"+weight+".ttf";
        try(var in=PulseCanvas.class.getResourceAsStream(path)) {
            if(in!=null) return Font.createFont(Font.TRUETYPE_FONT,in);
        } catch(IOException | FontFormatException ex) {
            org.slf4j.LoggerFactory.getLogger("pulsecps").warn("Font unavailable {}",path,ex);
        }
        return new Font(Font.SANS_SERIF,weight==500 ? Font.PLAIN : Font.BOLD,14);
    }

    static Font font(int size,int weight) {
        return FONTS.computeIfAbsent(weight*100+size,k -> FACES[weight/100-5].deriveFont((float)size));
    }
    private static final java.awt.font.FontRenderContext METRICS =
            new java.awt.font.FontRenderContext(null,true,true);
    static double width(String s,int size,int weight) {
        return rawWidth(LeagueText.show(s),size,weight);
    }
    static double rawWidth(String s,int size,int weight){
        return font(size,weight).getStringBounds(s,METRICS).getWidth();
    }
    static int alpha(int c,int a) { return (c & 0x00ffffff) | (a<<24); }
    static Color color(int argb) { return new Color(argb,true); }
    void ink(int argb) { g.setColor(color(argb)); }

    void text(String s,double x,double cy,int size,int weight,int c) {
        rawText(LeagueText.show(s),x,cy,size,weight,c);
    }
    void rawText(String s,double x,double cy,int size,int weight,int c){
        if(s.isEmpty())return;
        var face=font(size,weight);
        g.setFont(face.canDisplayUpTo(s)==-1?face:new Font(Font.DIALOG,Font.PLAIN,size));
        ink(c);
        g.drawString(s,(float)x,(float)(cy+size*.35));
    }
    void center(String s,double cx,double cy,int size,int weight,int c) {
        text(s,cx-width(s,size,weight)/2,cy,size,weight,c);
    }
    void right(String s,double end,double cy,int size,int weight,int c) {
        text(s,end-width(s,size,weight),cy,size,weight,c);
    }
    void fit(String s,double x,double cy,double max,int size,int weight,int c) {
        s=LeagueText.show(s);
        while(size>11 && width(s,size,weight)>max)size--;
        if(width(s,size,weight)>max) {
            int end=s.length();
            while(end>0 && width(s.substring(0,end)+"…",size,weight)>max)end--;
            s=s.substring(0,end)+"…";
        }
        text(s,x,cy,size,weight,c);
    }
    void fitRight(String s,double end,double cy,double max,int size,int weight,int c) {
        s=LeagueText.show(s);
        while(size>11 && width(s,size,weight)>max)size--;
        double measured=width(s,size,weight);
        if(measured>max)fit(s,end-max,cy,max,size,weight,c);
        else right(s,end,cy,size,weight,c);
    }
    String mark(String value) {
        if(font(16,BOLD).canDisplayUpTo(value)==-1)return value;
        return new Font(Font.DIALOG,Font.BOLD,16).canDisplayUpTo(value)==-1?value:"!";
    }
    void rect(double x,double y,double w,double h,int c) {
        ink(c);g.fill(new Rectangle2D.Double(x,y,w,h));
    }
    static Shape rounded(double x,double y,double w,double h,double radius) {
        return new RoundRectangle2D.Double(x,y,w,h,2*radius,2*radius);
    }
    void box(double x,double y,double w,double h,double radius,int c) {
        ink(c);g.fill(rounded(x,y,w,h,radius));
    }
    void border(double x,double y,double w,double h,double radius,int c) {
        pen(1,c);g.draw(rounded(x+.5,y+.5,w-1,h-1,radius));
    }
    void dot(double cx,double cy,double radius,int c) {
        ink(c);g.fill(new Ellipse2D.Double(cx-radius,cy-radius,radius*2,radius*2));
    }
    void pen(double stroke,int c) {
        ink(c);
        g.setStroke(new BasicStroke((float)stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    }
    private void path(double... p) {
        Path2D line=new Path2D.Double();line.moveTo(p[0],p[1]);
        for(int i=2;i<p.length;i+=2)line.lineTo(p[i],p[i+1]);
        g.draw(line);
    }
    private void ring(double x,double y,double r) {g.draw(new Ellipse2D.Double(x-r,y-r,2*r,2*r));}

    /** All icons share a 24 unit view box and round strokes. */
    void icon(String glyph,double cx,double cy,double size,int c) {
        var old=g.getTransform();
        g.translate(cx-size*.5,cy-size*.5);
        g.scale(size/24,size/24);
        pen(2.1,c);
        switch(glyph) {
            case "appearance" -> {
                // A half-filled disc reads as an appearance control, separate from the wallpaper.
                ring(12,12,9);
                g.fill(new Arc2D.Double(3,3,18,18,90,180,Arc2D.PIE));
            }
            case "pulse" -> Mark.draw(g,c);
            case "trophy" -> {
                path(6,4,18,4,18,8);
                path(6,4,6,8);
                g.draw(new Arc2D.Float(6,2,12,13,180,180,Arc2D.OPEN));
                path(6,6,2,6,3,10,7,12);
                path(18,6,22,6,21,10,17,12);
                path(12,15,12,20);
                path(8,21,16,21);
            }
            case "brush" -> {
                path(7,13,17,3,20,3,21,6,11,16);
                var tip=new Path2D.Double();tip.moveTo(11,16);
                tip.curveTo(10,22,6,19,2,21);tip.curveTo(5,18,3,13,7,13);tip.closePath();g.draw(tip);
            }
            case "ink" -> {
                var a=new Path2D.Double();a.moveTo(2,17);
                a.curveTo(7,12,16,2,11,3);a.curveTo(7,3,2,25,11,15);
                a.curveTo(16,8,9,23,17,14);a.quadTo(18,16,22,14);g.draw(a);path(4,21,21,21);
            }
            case "decal" -> {
                var a=new Path2D.Double();a.moveTo(9,21);a.curveTo(-1,18,1,3,12,3);
                a.curveTo(20,3,23,11,20,16);a.lineTo(15,21);a.closePath();g.draw(a);
                path(14,20,14,15,20,15);
            }
            case "charm" -> {ring(12,5,3);path(12,8,12,10);g.draw(rounded(6,10,12,11,4));path(10,15,14,15);}
            case "shop" -> {g.draw(rounded(4,8,16,13,3));g.draw(new Arc2D.Float(8,3,8,10,0,180,Arc2D.OPEN));path(8,8,8,11);path(16,8,16,11);}
            case "counter" -> {path(9,3,6,21);path(17,3,14,21);path(4,9,21,9);path(3,15,20,15);}
            case "people" -> {ring(9,8,4);g.draw(new Arc2D.Float(2,14,14,12,0,180,Arc2D.OPEN));path(19,8,19,14);path(16,11,22,11);}
            case "case" -> {g.draw(rounded(3,7,18,14,3));path(9,7,9,4,15,4,15,7);path(3,13,21,13);path(12,12,12,15);}
            case "send" -> {path(2,10,21,3,14,22,10,14,2,10);path(10,14,21,3);}
            case "infinite" -> {
                pen(2.1,c);
                var p=new Path2D.Double();
                p.moveTo(12,12);
                p.curveTo(-1,-6,-1,30,12,12);
                p.curveTo(25,-6,25,30,12,12);
                g.draw(p);
            }
            case "mouse" -> {
                g.draw(rounded(4.5,1.8,15,20.4,7.4));
                path(12,2,12,10);path(5,10,19,10);
                var clip=g.getClip();g.clip(rounded(5,2,14,20,7));rect(5,2,6,7,c);g.setClip(clip);
            }
            case "peak" -> {path(2,18,10,5,18,18,2,18);path(14,11,17,7,23,18,18,18);path(7,10,10,12,13,10);}
            case "sliders" -> {
                path(3,6,12,6);path(18,6,21,6);ring(15,6,3);
                path(3,18,6,18);path(12,18,21,18);ring(9,18,3);
            }
            case "server" -> {
                for(int y:new int[]{3,14}){g.draw(rounded(2,y,20,7,2.4));dot(6,y+3.5,1.15,c);}
            }
            case "flask" -> {
                path(8,3,16,3);path(10,4,10,9,4,18,4,20,6,21,18,21,20,20,20,18,14,9,14,4);
                path(7,14,17,14);
            }
            case "sun" -> {ring(12,12,4);for(int i=0;i<8;i++){g.rotate(Math.PI/4,12,12);path(12,2,12,4);}}
            case "moon" -> {var area=new Area(new Ellipse2D.Double(3,3,18,18));area.subtract(new Area(new Ellipse2D.Double(9,0,15,16)));g.fill(area);}
            case "cloud","rain","snow","storm" -> {
                var p=new Path2D.Double();p.moveTo(6,16);p.curveTo(0,16,0,8,6,8);p.curveTo(7,1,16,1,17,9);
                p.curveTo(23,8,24,16,18,16);p.closePath();g.draw(p);
                if(glyph.equals("rain")){path(8,19,7,21);path(15,19,14,21);}
                if(glyph.equals("snow")){dot(7,20,1.3,c);dot(12,21,1.3,c);dot(17,20,1.3,c);}
                if(glyph.equals("storm"))path(13,11,10,17,14,17,11,23);
            }
            case "coin" -> {ring(12,12,10);pen(1.7,c);path(8,7,14,7,16,9,16,10,14,12,9,12,15,12,17,14,16,17,8,17);path(10,6,10,18);path(13,6,13,7);path(13,17,13,18);}
            case "palette" -> {
                var outline=new Path2D.Double();
                outline.moveTo(12,2);outline.curveTo(25,2,25,17,16,15);
                outline.curveTo(10,14,18,22,10,22);outline.curveTo(-1,20,-1,2,12,2);
                g.draw(outline);
                dot(7,10,1.55,c);dot(11,6.8,1.55,c);dot(16.5,8,1.55,c);
            }
            case "widgets" -> {for(int i=0;i<4;i++)g.draw(rounded(3+(i%2)*11,3+(i/2)*11,7,7,1.6));}
            case "clock" -> {ring(12,12,9.3);path(12,6,12,12,16,14);}
            case "eye" -> {
                Path2D p=new Path2D.Double();p.moveTo(1,12);p.curveTo(7,2,17,2,23,12);
                p.curveTo(17,22,7,22,1,12);g.draw(p);ring(12,12,3);
            }
            case "move" -> {
                path(12,2,12,22);path(2,12,22,12);path(8,6,12,2,16,6);path(8,18,12,22,16,18);
                path(6,8,2,12,6,16);path(18,8,22,12,18,16);
            }
            case "reset" -> {g.draw(new Arc2D.Float(4,4,16,16,145,-280,Arc2D.OPEN));path(3,4,3,9,8,9);}
            case "check" -> {pen(2.4,c);path(4,12,10,18,20,6);}
            case "close" -> {path(6,6,18,18);path(6,18,18,6);}
            case "lock" -> {g.draw(rounded(5,10,14,11,2));g.draw(new Arc2D.Float(8,3,8,14,0,180,Arc2D.OPEN));path(12,14,12,17);}
            case "screen" -> {g.draw(rounded(2,4,20,14,2));path(12,18,12,21);path(8,21,16,21);}
            case "keyboard" -> {g.draw(rounded(2,5,20,14,3));path(8,15,16,15);
                for(int i=6;i<=18;i+=4){dot(i,9,1,c);dot(i,12,1,c);}}
            case "info" -> {ring(12,12,9);dot(12,8,1.2,c);path(12,12,12,16);}
            case "arrow" -> path(9,6,15,12,9,18);
            default -> throw new IllegalArgumentException(glyph);
        }
        g.setTransform(old);
    }
    @Override public void close(){g.dispose();}
}
