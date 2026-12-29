package io.github.pulsecps;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;
import static io.github.pulsecps.PulseCanvas.*;

/** Tiny, original layered landscape for comparing the HUD against light and dark scenery. */
final class Vista {
    private static final int SKY=0xff162738, HORIZON=0xff87a6ad, MOON=0xffe6f4e9,
            FAR=0xff526f80, RIDGE=0xff344f60, LAKE=0xff426573, PINE=0xff162f36,
            SHORE=0xff1d4147, NEAR=0xff0a1e25;
    private static final BufferedImage SCENE=landscape();

    static void draw(PulseCanvas c,int x,int y,int w,int h) {
        var clip=c.g.getClip();
        c.g.clip(rounded(x,y,w,h,12));
        int offset=28;
        c.g.drawImage(SCENE,x,y,x+w,y+h,0,offset,300,offset+162,null);
        c.g.setClip(clip);
    }

    private static BufferedImage landscape() {
        var image=new BufferedImage(300,248,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        var rand=new Random(9707);
        g.setPaint(new GradientPaint(0,0,color(SKY),0,154,color(HORIZON)));
        g.fillRect(0,0,300,248);
        for(int i=0;i<64;i++) {
            g.setColor(color(alpha(WHITE,45+rand.nextInt(145))));
            g.fillRect(rand.nextInt(300),rand.nextInt(99),1,1);
        }
        g.setColor(color(MOON));g.fillRect(236,44,21,21);
        g.setColor(color(alpha(WHITE,37)));
        g.fillRect(210,66,50,2);g.fillRect(244,63,45,3);
        g.fillRect(52,104,75,3);g.fillRect(42,107,68,2);
        ridge(g,FAR,0,93,30,111,57,101,88,124,111,99,134,116,172,78,192,103,206,93,245,129,300,102);
        ridge(g,RIDGE,0,84,38,126,60,117,129,157,157,147,198,116,220,122,284,82,300,94);
        g.setPaint(new GradientPaint(0,164,color(HORIZON),0,248,color(LAKE)));
        g.fillRect(0,164,300,84);
        for(int i=0;i<180;i++) {
            g.setColor(color(alpha(i%3==0?MOON:RIDGE,35+rand.nextInt(50))));
            g.fillRect(rand.nextInt(300),164+rand.nextInt(84),rand.nextInt(28)+2,rand.nextInt(2)+1);
        }
        for(int i=0;i<2;i++) {
            g.setColor(color(i==0?SHORE:PINE));
            for(int x=0;x<300;x+=3) {
                double d=Math.abs(x-145)/145d;
                int ground=(int)(166-47*d*d+i*9);
                int h=(int)(5+(rand.nextInt(19)+8)*d);
                tree(g,x,ground,h);
                g.fillRect(x,ground,3,165+i*4-ground+(int)(d*13));
            }
        }
        g.setColor(color(NEAR));
        for(int x=0;x<300;x+=3) {
            double d=Math.abs(x-152)/150d;
            if(d<.38)continue;
            int y=(int)(258-d*56);
            int h=(int)(d*d*(30+rand.nextInt(73)));
            if(rand.nextInt(3)==0)tree(g,x,y,h);
            g.fillRect(x,y,3,40);
        }
        tree(g,32,220,115);tree(g,280,228,104);
        g.dispose();
        return image;
    }
    private static void ridge(Graphics2D g,int col,int...points) {
        g.setColor(color(col));
        for(int i=0;i<points.length-2;i+=2) {
            for(int x=points[i];x<points[i+2];x+=4) {
                int y=points[i+1]+(points[i+3]-points[i+1])*(x-points[i])/(points[i+2]-points[i]);
                g.fillRect(x,y,5,170-y);
            }
        }
    }
    private static void tree(Graphics2D g,int x,int y,int h) {
        int unit=Math.max(1,h/24);
        g.fillRect(x-unit/2,y-h,unit,h+3);
        for(int i=0;i<5;i++){
            int top=y-h+i*h/7, radius=Math.max(1,h*(i+3)/45);
            for(int j=0;j<4;j++) {
                int half=radius*(j+1)/4;
                g.fillRect(x-half,top+j*h/14,half*2+1,h/14+1);
            }
        }
    }
}
