package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;
import static io.github.pulsecps.PixelArt.*;
import java.util.function.Consumer;

/** Shared cell editing controls. Drawing coordinates stay in texture space at every GUI scale. */
final class PixelBrush {
    private static final String[] TOOLS={"Кисть","Ластик","Заливка","Пипетка"};
    private static final String[] HELP={
        "Закрасьте клетку или проведите линию. Правая кнопка стирает.",
        "Вернуть прозрачность выбранным клеткам. Плавные линии останутся на месте.",
        "Закрасить соседние клетки того же цвета. Границы считаются только по пикселям.",
        "Нажмите на нарисованную клетку, чтобы взять её цвет."
    };
    private static final int[] SWATCH={0xf7fbff,0x101521,0x65efcc,0x55beff,0x9d87ff,0xff85be,0xff4a59,0xff942b,0xffd25c,0xa6ec54};
    private final PhlScreen ui;
    private PixelArt grid;
    private boolean show=true;
    private int tool,size=1,zone;
    private double left,top,w,h;
    private int rgb;
    PixelBrush(PhlScreen ui,boolean signature,String data){
        this.ui=ui;grid=PixelArt.decode(data,signature);
        zone=signature?SIGN:0;rgb=SWATCH[signature?2:8];
    }
    void bounds(int z,double cx,double cy,double width,double height){
        zone=z;left=cx-width/2;top=cy-height/2;w=width;h=height;
    }
    String packed(){return grid.encode();}
    boolean empty(){return grid.empty();}
    boolean used(int z){return grid.used(z);}
    int history(boolean forward){return grid.history(forward,zone);}
    void clear(){if(!busy())grid.clear(zone);}
    void release(){grid.end();}
    boolean active(){return grid.active();}
    private int u(double x){return Math.clamp((int)((x-left)*columns(zone)/w),0,columns(zone)-1);}
    private int v(double y){return Math.clamp((int)((y-top)*rows(zone)/h),0,rows(zone)-1);}
    private boolean inside(double x,double y){return x>=left && y>=top && x<left+w && y<top+h;}
    boolean down(double x,double y,boolean erase){
        if(!inside(x,y))return false;
        if(busy())return true;
        if(tool==3 && !erase){
            int color=grid.at(zone,u(x),v(y));
            if(color==0)notice("Выберите закрашенную клетку");else select(color);
        }else if(!grid.begin(zone,u(x),v(y),erase || tool==1?0:rgb|0xff000000,size,!erase && tool==2)){
            notice("Можно использовать 15 цветов. Выберите один из них пипеткой.");
        }
        return true;
    }
    boolean drag(double x,double y){
        if(!active())return false;
        grid.drag(u(x),v(y));
        if(!inside(x,y))release();
        return true;
    }
    private void select(int argb){rgb=argb&0xffffff;if(tool!=2)tool=0;}
    private void hex(String code){
        ui.dialog("Цвет пикселя",code,7,"Выбрать",text->{
            if(!text.matches("#?[0-9a-fA-F]{6}")){hex(text);notice("Введите цвет в виде #58E5C2");return;}
            select(Integer.parseInt(text.replace("#",""),16));
        });
    }
    static void modes(PhlScreen ui,PulseCanvas c,boolean pixel,Consumer<Boolean> choose,boolean sign){
        int l=405,step=169;
        if(classic()){
            c.box(l,19,step*2,43,12,LeagueArt.RECESS);
        }else{
            c.box(l,19,step*2,43,22,Crystal.WELL);
        }
        for(int i=0;i<2;i++){
            boolean grid=i==1,on=grid==pixel;
            int x=l+i*step;
            boolean over=ui.hot(x,19,step,43,()->{if(!on && !busy())choose.accept(grid);});
            ui.tip(sign?(grid?"Рисовать автограф по клеткам. Плавный образец останется доступен.":"Подписать от руки плавными линиями. Пиксельный образец хранится отдельно."):
                (grid?"Пиксельный слой поверх плавных линий. Рисуйте и стирайте по клеткам.":"Плавные линии и трафареты под пикселями. Сохраняются оба слоя."));
            if(classic()){
                if(on || over)c.box(x+3,22,step-6,37,9,on?alpha(c.raw,46):HAIR);
                if(on)c.border(x+3,22,step-6,37,9,alpha(c.raw,68));
            }else{
                if(on)Crystal.choice(c,x+3,22,step-6,37);
                else c.box(x+3,22,step-6,37,19,alpha(WHITE,(int)(ui.heat("mode."+i,over)*22)));
            }
            int color=on?c.accent:over?FG:SUB;
            if(grid){
                for(int j=0;j<4;j++)c.rect(x+21+j%2*8,34+j/2*8,6,6,color);
            }else{
                var old=c.g.getStroke();c.pen(2.2f,color);
                c.g.draw(new java.awt.geom.CubicCurve2D.Double(x+23,47,x+29,45,x+34,22,x+31,41));
                c.g.draw(new java.awt.geom.CubicCurve2D.Double(x+31,41,x+29,55,x+37,40,x+42,39));
                c.g.setStroke(old);
            }
            c.center(grid?"По клеткам":"Плавно",x+98,41,16,SEMI,color);
        }
    }
    void tools(PulseCanvas c,int y){
        boolean sign=zone==SIGN;
        for(int i=0;i<4;i++){
            int n=i,x=L+105*i;
            ui.button(TOOLS[i],x,y,98,i==tool?1:0,()->tool=n);
            ui.tip(HELP[i]);
        }
        int width=sign?134:116;
        ui.btn(show?"Скрыть сетку":"Вернуть сетку",L+420,y,width,()->show=!show);
        ui.tip("Сетка видна только в редакторе. Выключите её, чтобы оценить рисунок.");
        if(sign){
            ui.btn("Очистить",795,y,175,this::clear);ui.tip("Убрать все клетки этого автографа. Ctrl+Z вернёт их.");
        }else for(int i=1;i<=3;i++){
            int n=i,x=780+(i-1)*65;
            boolean over=ui.hot(x,y,60,38,()->{size=n;if(tool>1)tool=0;});
            ui.tip("Размер кисти и ластика в клетках.");
            c.box(x,y,60,38,10,n==size?alpha(c.raw,50):over?HAIR:TRACK);
            c.center(n+"×"+n,x+30,y+19,15,SEMI,n==size?c.accent:FG);
        }
    }
    void palette(PulseCanvas c,int y){
        boolean sign=zone==SIGN;
        for(int i=0;i<SWATCH.length;i++){
            int value=SWATCH[i],x=L+17+(sign?36:39)*i;
            boolean hover=ui.hot(x-17,y,34,38,()->select(value));
            ui.tip("Цвет новых клеток. Старые пиксели сохранят свой цвет.");
            if(classic()){
                if(rgb==value || hover)c.border(x-15,y+4,30,30,6,rgb==value?WHITE:SUB);
                c.box(x-12,y+7,24,24,4,0xff000000|value);
            }else{
                double f=ui.heat("pixelSwatch."+i,hover);
                if(rgb==value || f>0)c.border(x-15,y+4,30,30,8,rgb==value?WHITE:alpha(SUB,(int)(220*f)));
                c.box(x-12-f,y+7-f,24+2*f,24+2*f,6,0xff000000|value);
            }
        }
        var code=String.format("#%06X",rgb);
        ui.btn(code,sign?594:630,y,sign?109:119,()->hex(code));
        ui.tip("Задать свой цвет. В одном рисунке можно использовать до 15 цветов.");
        if(sign){
            ui.btn("Отменить",715,y,124,()->{if(!busy())history(false);});ui.tip("Отменить целый штрих, заливку или очистку. Ctrl+Z.");
            ui.btn("Вернуть",849,y,121,()->{if(!busy())history(true);});ui.tip("Повторить отменённый шаг. Ctrl+Y.");
        }else{
            ui.btn("Очистить участок",778,y,192,this::clear);
            ui.tip("Убрать только пиксели на этой части клюшки. Плавные линии останутся.");
        }
    }
    void overlay(PulseCanvas c,double mx,double my){
        int cols=columns(zone),rows=rows(zone);
        double dx=w/cols,dy=h/rows;
        if(zone==SIGN){
            for(int y=0;y<rows;y++)for(int x=0;x<cols;x++){
                int cell=grid.at(zone,x,y);
                if(cell!=0)c.rect(left+x*dx,top+y*dy,dx+.12,dy+.12,cell);
            }
        }
        if(show){
            var old=c.g.getRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING);
            c.g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_OFF);
            for(int x=0;x<=cols;x++)guide(c,left+x*dx,top,1,h,x%4==0);
            for(int y=0;y<=rows;y++)guide(c,left,top+y*dy,w,1,y%4==0);
            c.g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,old);
        }
        if(inside(mx,my)){
            int r=tool>1?1:size,a=u(mx)-(r-1)/2,b=v(my)-(r-1)/2;
            int x=Math.max(0,a),y=Math.max(0,b);
            double ww=(Math.min(cols,a+r)-x)*dx,hh=(Math.min(rows,b+r)-y)*dy;
            double xx=left+x*dx,yy=top+y*dy;
            c.rect(xx,yy,ww,hh,tool==0?rgb|0x59000000:0x42ffffff);
            c.border(xx-.5,yy-.5,ww+1,hh+1,0,0xff070e16);
            c.border(xx+.5,yy+.5,ww-1,hh-1,0,WHITE);
        }
    }
    private void guide(PulseCanvas c,double x,double y,double w,double h,boolean major){
        if(zone!=SIGN)c.rect(x+(w==1?1:0),y+(h==1?1:0),w,h,0x4208121c);
        c.rect(x,y,w,h,zone==SIGN?(major?0x4aaed5df:0x24aed5df):(major?0x82eaf6ff:0x51eaf6ff));
    }
}
