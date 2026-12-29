package io.github.pulsecps;

/** Exponential cursor tracking, independent of input rate. Run on the GPU quad,
 * without forcing an upload of a full label texture for every cursor sample. */
final class MenuLight {
    // Red channel: 0 = HUD, 64 = cropped classic menu, 128..255 = full iOS backdrop.
    private boolean classic;
    boolean fullScreen(){return !classic;}
    private double x=.5,y=.5,wall;
    private long last;
    void update(Settings s,double u,double v){update(s,u,v,System.nanoTime());}
    void update(Settings s,double u,double v,long now){
        classic=!s.iosMenu;
        if(classic){last=0;return;}
        double dt=last==0?1:Math.clamp((now-last)*1e-9,0,1);
        last=now;
        if(!s.motion){x=y=.5;wall=s.wallpaper?1:0;return;}
        double follow=1-Math.exp(-dt*13);
        x+=(Math.clamp(u,0,1)-x)*follow;
        y+=(Math.clamp(v,0,1)-y)*follow;
        wall+=((s.wallpaper?1:0)-wall)*(1-Math.exp(-dt*14));
    }
    int packed(){
        if(classic)return 0x400000;
        return ((128+(int)Math.round(wall*127))<<16)|((int)Math.round(x*255)<<8)|(int)Math.round(y*255);
    }
}