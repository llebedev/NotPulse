package io.github.pulsecps;

import java.awt.*;
import java.awt.geom.*;

/** The same folded N is used in the title bar and in the Fabric icon. */
final class Mark {
    static void draw(Graphics2D g,int accent){
        var old=g.getTransform();
        g.translate(2.4,0);g.shear(-.2,0);
        g.setColor(new Color(accent,true));
        face(g,2,21,2,3,7,3,7,21);
        face(g,7,3,16.9,14,16.9,21,7,10);
        g.setColor(new Color(0xffe6fff6,true));
        face(g,17,3,22,3,22,16,17,11);
        face(g,17,13,22,18,22,21,17,21);
        g.setTransform(old);
    }
    private static void face(Graphics2D g,double... xy){
        var p=new Path2D.Double();
        p.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);
        p.closePath();g.fill(p);
    }
}
