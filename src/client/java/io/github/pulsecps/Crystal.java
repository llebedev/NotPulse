package io.github.pulsecps;

import java.awt.GradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import static io.github.pulsecps.PulseCanvas.*;

/** Shared material and hit feedback for the league, settings and title control. */
final class Crystal {
    private Crystal(){}
    static final int BASE=0xcc080f1c, WELL=0x5b010611, RULE=0x1ddef3ff;
    static void gradient(PulseCanvas c,double x,double y,double w,double h,double r,int top,int bottom){
        c.g.setPaint(new GradientPaint(0,(float)y,color(top),0,(float)(y+h),color(bottom)));
        c.g.fill(rounded(x,y,w,h,r));
    }
    static void light(PulseCanvas c,double x,double y,double r,int rgb,int opacity){
        if(opacity<1)return;
        c.g.setPaint(new RadialGradientPaint((float)x,(float)y,(float)r,new float[]{0,.53f,1},
            new java.awt.Color[]{color(alpha(rgb,opacity)),color(alpha(rgb,opacity/3)),color(alpha(rgb,0))}));
        c.g.fill(new Ellipse2D.Double(x-r,y-r,2*r,2*r));
    }
    static void base(PulseCanvas c,int w,int h){
        gradient(c,0,0,w,h,31,0xc80c1423,0xda080f1b);
        var clip=c.g.getClip();
        c.g.clip(rounded(0,0,w,h,31));
        light(c,75,-60,345,c.raw,24);
        light(c,w-21,h+98,307,0xff6694ff,19);
        c.g.setClip(clip);
    }
    static void choice(PulseCanvas c,double x,double y,double w,double h){
        gradient(c,x,y,w,h,h*.49,0x33ffffff,0x1cdae9ff);
        c.border(x,y,w,h,h*.49,0x32ffffff);
    }
    static void toggle(PulseCanvas c,double x,double y,double value,double hover,boolean enabled){
        int tint=Motion.tint(0xff525c6b,c.raw,value);
        int ink=enabled?WHITE:0xff99a3b2;
        c.box(x,y-12,42,24,12,enabled?tint:alpha(tint,85));
        if(hover>.01)c.border(x-2,y-14,46,28,14,alpha(WHITE,(int)(hover*98)));
        double extra=hover*2;
        double l=x+2.5+(18-extra)*value;
        c.box(l-1,y-8.5,21+extra,20,10,0x28000000);
        c.box(l,y-9.5,19+extra,19,9.5,ink);
    }
    static void button(PulseCanvas c,double x,double y,double w,double h,int tint,boolean main,boolean plain,double t,double pressure,double mx,double my){
        double r=Math.min(h/2,Math.min(w*.5,16));
        int a=main?Motion.tint(tint,WHITE,.07+.105*t):alpha(tint,(int)((plain?24:46)+t*18));
        int b=main?Motion.tint(tint,0xff173450,.07):alpha(tint,(int)((plain?13:24)+t*14));
        gradient(c,x,y,w,h,r,a,b);
        if(t>.02){
            var clip=c.g.getClip();c.g.clip(rounded(x,y,w,h,r));
            light(c,Math.clamp(mx,x+4,x+w-4),Math.clamp(my,y,y+h),Math.min(w*.72+22,92),WHITE,(int)(t*39));
            c.g.setClip(clip);
        }
        if(pressure>0)c.box(x,y,w,h,r,alpha(BLACK,(int)(pressure*34)));
        c.border(x,y,w,h,r,alpha(main?WHITE:tint,(int)((main?51:20)+t*47)));
    }
    static void sheet(PulseCanvas c,int x,int y,int w,int h){
        if(classic()){
            c.box(0,0,1000,586,24,0xba06090b);
            c.box(x,y,w,h,18,PANEL);
            c.border(x,y,w,h,18,EDGE);
            return;
        }
        c.box(0,0,1000,586,31,0x9e030611);
        gradient(c,x,y,w,h,25,0xfa202e40,0xff101825);
        c.border(x,y,w,h,25,0x39e5f5ff);
    }
    static void appearance(PulseCanvas c,int x,int y,double hover,boolean ios){
        c.box(x-19,y-19,38,38,ios?19:10,alpha(WHITE,(int)(18+30*hover)));
        c.icon("appearance",x,y,21,Motion.tint(FG,c.accent,hover));
    }
    static void star(PulseCanvas c,double x,double y,double radius,boolean solid,int color){
        var star=new java.awt.geom.Path2D.Double();
        for(int i=0;i<10;i++){
            double a=i*Math.PI/5,r=radius*(i%2==0?1:.52);
            double u=x+r*Math.sin(a),v=y-r*Math.cos(a);
            if(i==0)star.moveTo(u,v);else star.lineTo(u,v);
        }
        star.closePath();c.pen(1.6,color);if(solid)c.g.fill(star);c.g.draw(star);
    }
    static void magnifier(PulseCanvas c,double x,double y,int tint){
        c.pen(1.9,tint);
        c.g.draw(new Ellipse2D.Double(x-7,y-7,11,11));
        c.g.draw(new java.awt.geom.Line2D.Double(x+3,y+3,x+7,y+7));
    }
    static void arrow(PulseCanvas c,double x,double y,double width,boolean right,int tint){
        var tf=c.g.getTransform();
        c.g.translate(x,y);
        c.g.scale(right?1:-1,1);
        c.icon("arrow",0,0,width,tint);c.g.setTransform(tf);
    }
}