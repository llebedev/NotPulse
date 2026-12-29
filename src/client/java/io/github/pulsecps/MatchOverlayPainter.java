package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;

/** Shared by the in-game overlay and the settings sample. */
final class MatchOverlayPainter {
    static void draw(PulseCanvas c,MatchOverlay v){
        int w=v.width(),h=v.height(),mid=w/2;
        if(h==0)return;
        if(classic()){
            c.box(0,0,w,h,14,0xe2091018);
        }else{
            Crystal.gradient(c,0,0,w,h,16,0xd7162537,0xec090f1a);
            c.border(0,0,w,h,16,0x2ad5e9ff);
        }
        boolean score=!v.score().isEmpty(),clock=!v.time().isEmpty();
        int y=0;
        if(v.top()){
            int cy=v.bottom()?20:23;
            if(v.names()){
                int room=score || clock?121:156;
                c.fit(v.home(),15,cy,room,16,SEMI,0xff98caff);
                c.fitRight(v.away(),w-15,cy,room,16,SEMI,0xffffa397);
            }
            if(score){
                int max=v.names()?84:w-24;
                int font=24;
                while(font>10 && width(v.score(),font,BOLD)>max)font--;
                c.center(v.score(),mid,cy,font,BOLD,WHITE);
            }else if(clock)c.center(v.time(),mid,v.bottom()?31:cy,25,BOLD,c.accent);
            y=46;
        }
        if(v.bottom() || v.singleClock()){
            int cy=v.top()?(score?53:45):23;
            if(!v.period().isEmpty()){
                c.text(v.period(),15,cy,13,MEDIUM,0xffb6c4ce);
                c.fitRight(v.status(),w-15,cy,clock?120:218,13,SEMI,0xffe6edf2);
            }
            if(clock && (score || !v.names()))c.center(v.time(),mid,cy,26,BOLD,c.accent);
            y=v.top()?(score?76:65):46;
        }
        if(!v.keys().isEmpty()){
            if(y>0)c.rect(14,y-1,w-28,1,0x33ffffff);
            c.fit(v.keys(),15,y+(y==0?19:14),w-30,13,SEMI,0xffe4edf5);
        }
        if(!v.bench().isEmpty()){
            int bh=h==38 && v.line().isEmpty()?38:29;
            int fs=14;
            while(fs>10 && width(v.bench(),fs,SEMI)>w-22)fs--;
            c.fit(v.bench(),13,h-bh/2-2,w-24,fs,SEMI,AMBER);
            h-=bh;
        }
        if(!v.line().isEmpty()){
            int font=15;
            while(font>10 && width(v.line(),font,SEMI)>w-24)font--;
            if(width(v.line(),font,SEMI)>w-24)c.fit(v.line(),12,h-16,w-24,font,SEMI,c.accent);
            else c.center(v.line(),mid,h-(h==38?19:16),font,SEMI,c.accent);
        }
    }
}
