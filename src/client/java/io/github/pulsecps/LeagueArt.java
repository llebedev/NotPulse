package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import java.awt.*;
import java.awt.geom.*;

/** Physical-pixel drawing shared by the league pages. */
final class LeagueArt {
    static final int GLASS=0xd0121c28, RAIL=0x91070e19, WASH=0x10000000,
            RECESS=0x43030b12, STROKE=0x25d1f6ff, EDGE_LIGHT=0x44efffff,
            PRIMARY=0xfff3f8fc, MUTED=0xffc7d4e0, GHOST=0xff9aafbe;
    private static void line(Graphics2D g,double... coords){
        Path2D p=new Path2D.Double();
        p.moveTo(coords[0],coords[1]);
        for(int i=2;i<coords.length;i+=2)p.lineTo(coords[i],coords[i+1]);
        g.draw(p);
    }
    static void glyph(PulseCanvas c,int id,double x,double y,int col){
        Graphics2D g=(Graphics2D)c.g.create();
        g.translate(x-12,y-12);
        g.setColor(color(col));
        g.setStroke(new BasicStroke(1.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(id){
            case 0->{
                g.drawRoundRect(3,5,18,14,4,4);
                line(g,8,3,8,6);line(g,16,3,16,6);line(g,12,10,12,14);
                line(g,7,11,7,13);line(g,17,11,17,13);
            }
            case 1->{
                g.drawRoundRect(2,5,20,14,8,8);line(g,12,5,12,19);g.drawOval(9,9,6,6);
                line(g,5,12,6,12);line(g,18,12,19,12);
            }
            case 2->{g.drawOval(5,4,7,7);g.drawArc(2,14,13,10,0,180);g.drawArc(12,4,7,7,-90,165);g.drawArc(12,14,10,10,0,84);}
            case 3->{g.drawOval(8,3,8,8);g.drawArc(4,14,16,12,0,180);}
            case 4->{g.drawRoundRect(5,3,14,18,3,3);line(g,9,8,15,8);line(g,9,12,15,12);line(g,9,16,12,16);}
            case 5->{int[] bars={4,10,18,8,14,5};for(int i=0;i<bars.length;i++)line(g,2+i*4,12-bars[i]/2.,2+i*4,12+bars[i]/2.);}
            case 6->{g.drawRoundRect(3,6,18,13,8,8);line(g,6,12,10,12);line(g,8,10,8,14);line(g,15,14,15,14.2);line(g,18,11,18,11.2);}
            case 7->{g.drawRoundRect(6,2,12,20,4,4);line(g,11,18.5,13,18.5);}
            case 8->{g.drawRoundRect(2,4,20,14,4,4);line(g,8,21,16,21);line(g,12,18,12,21);line(g,6,8,10,8);}
            case 14->{
                line(g,3,11,3,20,21,20,21,11);
                line(g,2,9,5,4,19,4,22,9);
                for(int i=0;i<3;i++)g.drawArc(2+i*7,6,6,6,180,180);
                line(g,9,20,9,15,15,15,15,20);
            }
            case 13->{g.drawRoundRect(4,3,16,18,4,4);line(g,8,12,11,15,16,9);line(g,9,2,15,2);}
            case 11->{g.drawRoundRect(2,10,6,10,1,1);g.drawRoundRect(9,4,6,16,1,1);g.drawRoundRect(16,14,6,6,1,1);}
            case 10->{
                g.drawArc(4,4,16,16,31,138);
                g.drawArc(4,4,16,16,211,138);
                line(g,15,8,19,8,19,4);
                line(g,5,20,5,16,9,16);
            }
            case 9->{line(g,18,3,11,16,4,16,3,19,13,19,21,4,18,3);line(g,16,7,19,8.5);line(g,6,16,6,19);}
        }
        g.dispose();
    }
    static void rink(PulseCanvas c,double x,double y,double w,double h,int tint){
        Graphics2D g=(Graphics2D)c.g.create();
        g.translate(x,y);
        g.scale(w/530.,h/290.);
        g.setComposite(AlphaComposite.SrcOver.derive((tint>>>24)/255f));
        g.setStroke(new BasicStroke(3.2f));
        Shape boards=rounded(1,1,528,288,72);
        g.setColor(color(alpha(tint,15)));g.fill(boards);
        g.setColor(color(alpha(tint,143)));g.draw(boards);
        g.clip(boards);
        g.setColor(color(alpha(tint,99)));
        for(int n:new int[]{32,173,357,498})line(g,n,0,n,290);
        line(g,265,0,265,290);g.drawOval(218,98,94,94);
        for(int side:new int[]{0,1}){
            int goal=side==0?32:498;
            g.drawArc(goal-24,121,48,48,side==0?-90:90,180);
            for(int cy:new int[]{78,212}){
                int cx=side==0?105:425;
                g.drawOval(cx-39,cy-39,78,78);g.fillOval(cx-4,cy-4,8,8);
                g.fillOval((side==0?194:336)-4,cy-4,8,8);
            }
        }
        g.setColor(color(tint));g.fillOval(257,137,16,16);
        g.dispose();
    }
    /** Hovering the miniature ice board lifts the near edge and tracks a puck on the ice. */
    static void iceBoard(PulseCanvas c,double u,double v,double lift){
        var tf=c.g.getTransform();
        c.g.translate(810,200-6*lift);
        c.g.rotate(-.16+.038*u);
        c.g.shear(-.31+u*.06,0);
        c.g.scale(1,.79+.055*v);
        for(int i=14;i>0;i-=2)c.box(-144-i,8-i*.15,288+2*i,92+i,42,0x0e00020c);
        Crystal.gradient(c,-150,-68,300,164,43,0xff284961,0xff163049);
        for(int y=12;y>=0;y-=4)c.border(-150,-82+y,300,164,43,alpha(c.accent,y==0?155:37));
        Crystal.gradient(c,-149,-81,298,162,42,0xff26495c,0xff11273e);
        var clip=c.g.getClip();
        c.g.clip(rounded(-149,-81,298,162,42));
        Crystal.light(c,-83+u*50,-66+v*45,188,c.accent,80);
        Crystal.light(c,143,45,158,AQUA,76);
        rink(c,-148,-81,296,162,0xffcef7ff);
        c.box(-53,-74,106,148,5,0x0bdbf6ff);
        c.box(-54,-81,2,162,1,0x8946b6ff);
        c.box(51,-81,2,162,1,0x8946b6ff);
        c.box(-1,-81,2,162,1,0x99ff817d);
        c.g.setClip(clip);
        for(int side:new int[]{-1,1}){
            int x=side*135;
            c.box(x-6,-10,12,22,4,0x68bbdceb);
            c.border(x-6,-12,12,22,4,0xfffb968c);
        }
        double x=u*112,y=v*51;
        c.dot(x+2,y+5,10,0x6105070f);
        c.dot(x,y,10,0xff020911);
        c.dot(x,y-4,10,0xff485c77);c.dot(x,y-4,8.5,0xff102338);
        c.icon("pulse",x,y-4,11,c.accent);
        c.g.setTransform(tf);
    }
    private static final int AQUA=0xff69b1ff;
    private static void classicSurface(PulseCanvas c){
        c.box(0,0,1000,586,24,GLASS);
        Graphics2D g=(Graphics2D)c.g.create();
        g.clip(rounded(0,0,1000,586,24));
        g.setPaint(new GradientPaint(100,0,color(0x102e5271),480,576,color(0x3805101c)));
        g.fillRect(0,0,1000,586);
        g.setColor(color(RAIL));g.fillRect(0,0,202,586);
        g.dispose();
        c.border(.7,.7,998.6,584.6,23.5,STROKE);
        c.rect(202,19,1,548,STROKE);
    }
    static void surface(PulseCanvas c){
        if(classic()){classicSurface(c);return;}
        Crystal.base(c,1000,586);
        Crystal.gradient(c,9,9,203,568,24,0x7d091222,0x8e070e1b);
        c.border(9,9,203,568,24,0x1fe9f3ff);
    }
    static void badge(PulseCanvas c,int id,double x,double y,double size,int tint){
        if(classic()){
            if(id==12)c.icon("sliders",x,y,20,MUTED);
            else if(id==11)c.icon("decal",x,y,20,MUTED);
            else glyph(c,id==10?11:id,x,y,MUTED);
            return;
        }
        var tf=c.g.getTransform();
        c.g.translate(x,y);c.g.scale(size/24.,size/24.);
        Crystal.gradient(c,-12,-12,24,24,7,Motion.tint(tint,WHITE,.14),Motion.tint(tint,0xff0c2343,.21));
        c.g.scale(.79,.79);
        if(id==12)c.icon("sliders",0,0,20,WHITE);
        else if(id==11){
            c.border(-9,-7,15,17,3,WHITE);c.border(-8,-6,13,15,2,WHITE);
            c.pen(1.7,WHITE);line(c.g,-4,-10,8,-10,9,-9,9,5);
            c.dot(-1.5,1.5,3.2,WHITE);
        }else glyph(c,id==10?11:id,0,0,WHITE);
        c.g.setTransform(tf);
    }
    static void button(PulseCanvas c,int x,int y,int w,int tint,boolean primary,boolean plain,double over){
        int fill=primary?Motion.tint(tint,WHITE,.14*over):alpha(tint,(int)((plain?17:31)+over*25));
        c.box(x,y,w,38,10,fill);
        if(!primary)c.border(x+.5,y+.5,w-1,37,9.5,alpha(tint,(int)(24+over*58)));
        c.rect(x+11,y,w-22,1,alpha(WHITE,(int)(primary?48:20+over*19)));
    }
}
