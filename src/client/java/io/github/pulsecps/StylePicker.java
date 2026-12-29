package io.github.pulsecps;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.LinearGradientPaint;
import java.awt.geom.Path2D;
import static io.github.pulsecps.PulseCanvas.*;

/** Retain hue even while dragging through white or black. All values belong to the screen draft. */
final class StylePicker {
    static final PulseScreen.Area SQUARE=new PulseScreen.Area(36,136,400,168);
    static final PulseScreen.Area HUE=new PulseScreen.Area(36,316,400,30);
    private static final LinearGradientPaint RAINBOW=new LinearGradientPaint(36,0,436,0,
            new float[]{0,1/6f,2/6f,.5f,4/6f,5/6f,1},
            new Color[]{Color.RED,Color.YELLOW,Color.GREEN,Color.CYAN,Color.BLUE,Color.MAGENTA,Color.RED});
    private float hue,saturation,brightness;
    String hex;
    int cursor=-1;
    boolean selected,boat;
    void target(Settings s,boolean editBoat){
        boat=editBoat;
        sync(s);
    }
    void preset(Settings s,int index){
        if(boat){
            s.followAccent(false);
            s.boatPreset=index==ACCENTS.length?-1:index;
        }else{
            s.useCustomAccent=index==ACCENTS.length;
            if(!s.useCustomAccent)s.accent=index;
        }
        sync(s);
    }
    private void set(Settings s,int argb){
        if(boat)s.setBoatColor(argb);
        else {s.useCustomAccent=true;s.customAccent=argb;}
    }
    private int colorOf(Settings s){return boat?s.boatArgb():s.accentArgb();}


    StylePicker(Settings s){sync(s);}
    StylePicker(int rgb){sync(rgb);}
    void sync(Settings s){sync(colorOf(s));}
    void sync(int rgb){
        float[] hsv=Color.RGBtoHSB(rgb>>16&255,rgb>>8&255,rgb&255,null);
        if(hsv[1]>0)hue=hsv[0];
        saturation=hsv[1];brightness=hsv[2];
        hex=format(rgb);
    }
    private static String format(int rgb){return Integer.toHexString(rgb|0xff000000).substring(2).toUpperCase(java.util.Locale.ROOT);}
    boolean complete(){return hex.length()==6;}
    void type(Settings s,String value){
        hex=value;
        if(!complete())return;
        set(s,0xff000000|Integer.parseInt(value,16));
        sync(s);
    }
    void pick(Settings s,boolean hueBar,boolean pointer,double x,double y,int dx,int dy) {
        set(s,pick(hueBar,pointer,x,y,dx,dy));
    }
    int pick(boolean hueBar,boolean pointer,double x,double y,int dx,int dy){
        if(hueBar)hue=unit(pointer?(x-HUE.x())/HUE.w():hue+dx/360.);
        else {
            saturation=unit(pointer?(x-SQUARE.x())/SQUARE.w():saturation+dx*.01);
            brightness=unit(pointer?1-(y-SQUARE.y())/SQUARE.h():brightness-dy*.01);
        }
        int argb=Color.HSBtoRGB(hue,saturation,brightness);
        hex=format(argb);
        return argb;
    }
    private static float unit(double f){return (float)Math.clamp(f,0,1);}

    void paint(PulseCanvas c,Settings s){paint(c,colorOf(s));}
    void paint(PulseCanvas c,int argb) {
        var g=c.g;
        var bounds=rounded(SQUARE.x(),SQUARE.y(),SQUARE.w(),SQUARE.h(),11);
        g.setPaint(new GradientPaint(36,0,Color.WHITE,436,0,Color.getHSBColor(hue,1,1)));
        g.fill(bounds);
        g.setPaint(new GradientPaint(0,136,new Color(0,true),0,304,Color.BLACK));g.fill(bounds);
        g.setPaint(RAINBOW);g.fill(rounded(36,325,400,12,6));
        handle(c,36+saturation*400,136+(1-brightness)*168,argb);
        handle(c,36+hue*400,331,Color.HSBtoRGB(hue,1,1));
        c.box(36,364,40,40,10,argb);c.border(36,364,40,40,10,0x55ffffff);
        c.box(88,364,186,40,10,0x6604080a);
        c.border(88,364,186,40,10,!complete()?CORAL:cursor>=0?c.accent:0x26ffffff);
        c.text("HEX",102,384,13,SEMI,SUB);
        c.text("#",154,384,16,SEMI,SUB);
        if(selected)c.box(166,373,width(hex,16,SEMI)+4,22,3,alpha(c.accent,80));
        c.text(hex,168,384,16,SEMI,FG);
        if(cursor>=0 && !selected)c.rect(168+width(hex.substring(0,Math.min(cursor,hex.length())),16,SEMI),374,1.5,20,c.accent);
    }
    private static void handle(PulseCanvas c,double x,double y,int color){
        c.dot(x,y,10,0x80000000);c.dot(x,y,8.5,WHITE);c.dot(x,y,6,color);
    }

    private static Path2D polygon(double... points) {
        var p=new Path2D.Double();
        p.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)p.lineTo(points[i],points[i+1]);
        p.closePath();return p;
    }
    private static void face(PulseCanvas c,int color,double... points) {
        c.ink(color);c.g.fill(polygon(points));
    }
    private static final Path2D FRONT=polygon(-111,-13,-22,21,111,-13,111,34,-22,68,-111,34);
    private static final Path2D TOP=polygon(-111,-13,22,-47,111,-13,-22,21);
    private static final Path2D EDGES=new Path2D.Double();
    static {
        EDGES.append(FRONT,false);EDGES.moveTo(-111,-13);EDGES.lineTo(22,-47);EDGES.lineTo(111,-13);
        EDGES.moveTo(-22,21);EDGES.lineTo(-22,68);
    }
    private static void disc(PulseCanvas c,int color){
        var g=c.g;
        g.setColor(new Color(0x66000000,true));g.fillOval(-82,13,164,50);
        g.setPaint(new LinearGradientPaint(-80,0,80,0,new float[]{0,.25f,.76f,1},
                new Color[]{new Color(0x101419),new Color(0x31373e),new Color(0x1b2027),new Color(0x101419)}));
        g.fillRoundRect(-80,-14,160,50,5,5);g.fillOval(-80,9,160,50);
        var clip=g.getClip();
        g.clip(new java.awt.geom.Ellipse2D.Double(-80,-13,160,66));
        c.pen(1,0x33a2aab8);
        for(int i=-100;i<100;i+=5){g.drawLine(i,-8,i+19,48);g.drawLine(i,48,i+19,-8);}
        g.setClip(clip);
        c.pen(2,color);g.drawArc(-78,3,156,50,289,44);
        c.pen(2,0xff55606d);g.drawOval(-79,-38,158,50);
        g.setColor(new Color(0x282e36));g.fillOval(-79,-38,158,50);
        c.pen(1,0xffb3bec8);g.drawOval(-58,-31,116,36);
        face(c,0xffedf5f5,-33,-5,-26,-21,-14,-21,-20,-5);
        face(c,0xffedf5f5,11,-5,18,-21,31,-21,25,-5);
        face(c,0xff67e6c1,-26,-21,-11,-21,25,-5,11,-5);
    }
    static void preview(PulseCanvas c,Settings s) {
        var g=c.g;
        var t=g.getTransform();
        c.box(492,134,392,158,14,0x7705090f);
        c.border(492,134,392,158,14,0x1fffffff);
        int outline=s.boatArgb();
        float stroke=s.boatPixels();
        g.translate(688,203);
        for(int i=0;i<4;i++){
            int y=19+13*i;
            c.rect(-154+i*17,y,31+i*3,1.5,0x35b8d7eb);c.rect(137-i*19,y+6,25+i*5,1.5,0x35b8d7eb);
        }
        if(s.boatOutline){
            c.pen(Math.max(1,stroke*.6),alpha(outline,115));g.draw(TOP);
            g.draw(polygon(-111,34,22,0,111,34,-22,68));g.drawLine(22,-47,22,0);
        }
        if(s.puck)disc(c,outline);
        else{
            face(c,0xff754627,-92,-2,-35,20,-35,48,-92,26);
            face(c,0xffa66839,-35,20,91,-12,91,16,-35,48);
            face(c,0xffe6ab65,-92,-2,34,-34,91,-12,-35,20);
            face(c,0xff603820,-72,-1,34,-28,71,-13,-35,14);
            face(c,0xff93542c,-58,4,34,-19,56,-10,-35,14);
            face(c,0xffbe8149,-55,-6,-40,-10,-3,6,-18,10);
            face(c,0xffbe8149,5,-21,20,-25,59,-10,44,-6);
            for(int y=0;y<2;y++){
                c.pen(1,0x8653301e);g.drawLine(-35,29+9*y,91,-3+9*y);g.drawLine(-92,7+9*y,-35,29+9*y);
            }
            face(c,0xffcc945a,-10,-11,-16,-10,-85,-31,-80,-33);
            face(c,0xffebba79,12,6,18,4,75,30,69,32);
            face(c,0xffbd8048,57,31,71,26,96,39,82,44);
        }
        if(s.boatOutline) {
            for(int i=0;i<BoatOutline.WIDTH.length;i++){
                c.pen(BoatOutline.halo(i,stroke),alpha(outline,BoatOutline.OPACITY[i]*s.boatGlow/100));
                g.draw(EDGES);
            }
            c.pen(stroke,Motion.tint(outline,WHITE,s.boatGlow*.0025));g.draw(EDGES);
            c.pen(1,alpha(WHITE,s.boatGlow));g.draw(EDGES);
        }
        g.setTransform(t);
    }
}
