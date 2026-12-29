package io.github.pulsecps;

import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.Phl.*;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.StickPaint.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.joml.Matrix4f;

/** A straight-on view of an actual model section. Both sides use the same print. */
final class PaintDesk {
    private static final String[] PARTS={"Крюк","Низ древка","Середина","Верх древка","Обмотка"};
    private static final String[] TOOLS={"Кисть","Ластик","Молния","Звезда","Полосы","Число"};
    private static final int[] COLORS={0xf7fbff,0x101521,0x65efcc,0x55beff,0x9d87ff,0xff85be,0xff4a59,0xff942b,0xffd25c,0xa6ec54};
    private static final int TOP=150,HEIGHT=204,WIDTH=R-L;
    private static final double CX=(L+R)/2.,CY=TOP+HEIGHT*.5;
    private final PhlScreen ui;
    private final StickPreview preview=new StickPreview(WIDTH*2,HEIGHT*2);
    private final Matrix4f view=new Matrix4f();
    private final String original,originalGrid;
    private final PixelBrush grid;
    private boolean pixel;
    boolean pixel(){return pixel;}
    void mode(boolean next){release();pixel=next;}
    private final ArrayList<Line> lines=new ArrayList<>();
    private record Edit(int zone,List<Line> snapshot){}
    private final ArrayDeque<Edit> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private int zone,tool,size=1,rgb=COLORS[8],number=17;
    private Line stroke;
    private double w,h;
    private String packed;
    PaintDesk(PhlScreen ui,String data,String pixels){
        this.ui=ui;packed=original=data;
        lines.addAll(decode(data));
        originalGrid=pixels;grid=new PixelBrush(ui,false,pixels);
        pixel=pixels!=null;
        int first=lines.isEmpty()?0:lines.getLast().zone();
        if(pixel)for(int i=0;i<5;i++)if(grid.used(i)){first=i;break;}
        section(first);
    }
    boolean dirty(){return !Objects.equals(original,packed) || !Objects.equals(originalGrid,grid.packed());}
    private void section(int id){
        release();zone=id;
        var f=frame(zone);
        double px=Math.min((WIDTH-48)/f.w(),(HEIGHT-26)/f.h());
        w=f.w()*px;h=f.h()*px;grid.bounds(id,CX,CY,w,h);
        view.identity().translate((WIDTH-302)/28f,(286-HEIGHT)/28f,0).scale((float)(2*px/28))
            .rotateY((float)(Math.PI*.5)).rotateZ((float)Math.PI).rotateX(id==0?0:(float)Math.PI*3/8)
            .translate(-8,(float)-f.worldY(),(float)-f.worldZ());
    }
    private void saveStep(){
        undo.push(new Edit(zone,List.copyOf(lines)));
        if(undo.size()>64)undo.removeLast();
        redo.clear();
    }
    void history(boolean forward){
        if(busy())return;
        release();
        if(pixel){section(grid.history(forward));return;}
        var src=forward?redo:undo;
        if(src.isEmpty())return;
        var edit=src.pop();
        (forward?undo:redo).push(new Edit(edit.zone,List.copyOf(lines)));
        lines.clear();lines.addAll(edit.snapshot);section(edit.zone);
        packed=encode(lines);
    }
    private void clearPanel(){
        if(busy() || lines.stream().noneMatch(l->l.zone()==zone))return;
        saveStep();lines.removeIf(l->l.zone()==zone);packed=encode(lines);
    }
    private boolean inside(double x,double y){return Math.abs(x-CX)<=w*.5 && Math.abs(y-CY)<=h*.5;}
    boolean down(double x,double y,boolean erase){
        if(pixel)return grid.down(x,y,erase);
        if(!inside(x,y))return false;
        if(busy())return true;
        if(lines.size()>=LIMIT){notice("Уже 32 штриха. Отмените штрих или очистите участок.");return true;}
        if((erase || tool==ERASER) && lines.stream().noneMatch(l->l.zone()==zone))return true;
        saveStep();stroke=new Line(zone,erase?ERASER:tool,size,rgb);lines.add(stroke);
        drag(x,y);
        if(tool>=BOLT && !erase)release();
        return true;
    }
    boolean drag(double x,double y){
        if(pixel)return grid.drag(x,y);
        if(stroke==null)return false;
        stroke.append((int)Math.round(255*(.5+(x-CX)/w)),(int)Math.round(255*(.5+(y-CY)/h)));
        if(stroke.tool()==NUMBER && stroke.xy().size()==1)stroke.xy().add(number);
        packed=encode(lines);
        if(!inside(x,y))release();
        return true;
    }
    void release(){stroke=null;grid.release();}
    private void jersey(){
        ui.dialog("Число на клюшке от 0 до 99",Integer.toString(number),2,"Выбрать",text->{
            if(!text.matches("[0-9]{1,2}")){jersey();notice("Введите одну или две цифры");return;}
            number=Integer.parseInt(text);tool=NUMBER;
            notice("Нажмите на клюшку, чтобы поставить число "+number);
        });
    }
    private void custom(String code){
        ui.dialog("Цвет кисти",code,7,"Выбрать",value->{
            if(!value.matches("#?[0-9a-fA-F]{6}")){custom(value);notice("Введите цвет в виде #58E5C2");return;}
            selectColor(Integer.parseInt(value.replace("#",""),16));
        });
    }
    private void selectColor(int value){rgb=value;if(tool==ERASER)tool=PEN;}
    private void action(PulseCanvas c,String label,int x,int y,int width,boolean active,Runnable fn,String tip){
        if(active)ui.action(label,x,y,width,fn);else ui.btn(label,x,y,width,fn);
        ui.tip(tip);
    }
    void draw(PulseCanvas c,PhlApi.Style base,double mx,double my){
        ui.btn("‹   Назад",L,96,102,ui::leavePaint);
        for(int i=0;i<5;i++){
            int n=i,x=346+i*126;
            action(c,PARTS[i],x,96,120,zone==i,()->section(n),"Увеличить этот участок. Рисунки на остальных частях сохранятся.");
        }
        c.box(L,TOP,WIDTH,HEIGHT,13,LeagueArt.RECESS);
        var clip=c.g.getClip();c.g.clip(rounded(L,TOP,WIDTH,HEIGHT,13));
        preview.viewport(c,view,base.withPaint(packed,grid.packed()),0,prefs.model(),prefs.dragons(),L,TOP,WIDTH,HEIGHT);
        for(int i=0;i<4;i++){
            double x=CX+((i&1)==0?-1:1)*(w/2+2),y=CY+(i<2?-1:1)*(h/2+2);
            c.rect(x-((i&1)==0?0:10),y,11,1,c.accent);c.rect(x,y-(i<2?0:10),1,11,c.accent);
        }
        if(pixel)grid.overlay(c,mx,my);
        else if(inside(mx,my)){
            double d=diameter(tool,size,h);
            if(tool>=BOLT){c.g.setColor(new java.awt.Color(rgb));c.g.fill(stamp(tool,mx,my,d,number));}
            else {
                c.border(mx-d/2-1,my-d/2-1,d+2,d+2,d*.5+1,0xe9121212);
                c.border(mx-d/2,my-d/2,d,d,d*.5,WHITE);
            }
        }
        c.g.setClip(clip);c.border(L,TOP,WIDTH,HEIGHT,13,HAIR);
        if(pixel){
            grid.tools(c,366);
            grid.palette(c,414);
        }else smoothTools(c);
        ui.btn("Отменить",L,474,125,()->history(false));ui.tip("Отменить последнее действие в выбранном слое. Ctrl+Z.");
        ui.btn("Вернуть",365,474,110,()->history(true));ui.tip("Повторить отменённое действие. Ctrl+Y.");
        if(pixel)c.fit("Сетка   "+PixelArt.columns(zone)+" × "+PixelArt.rows(zone),498,493,177,15,SEMI,SOFT);
        else c.fit("Штрихи   "+lines.size()+" / "+LIMIT,498,493,177,15,SEMI,lines.size()==LIMIT?AMBER:SOFT);
        if(dirty())ui.action("Сохранить рисунки",704,474,266,this::submit);
        else ui.btn("К оформлению",704,474,266,ui::leavePaint);
    }
    private void submit(){
        var base=Phl.self().design();
        if(!Objects.equals(original,base.mural()) || !Objects.equals(originalGrid,base.pixels())){
            notice("Рисунок уже изменён. Откройте редактор заново.");return;
        }
        String pixels=grid.packed()==null?"clear":grid.packed();
        if(Objects.equals(original,packed))command("paintgrid",pixels);
        else command("paintstick",(packed==null?"clear":packed)+(Objects.equals(originalGrid,grid.packed())?"":"."+pixels));
    }
    private void smoothTools(PulseCanvas c){
        for(int i=0;i<TOOLS.length;i++){
            int n=i,x=L+89*i;
            action(c,i==NUMBER?"№ "+number:TOOLS[i],x,366,83,i==tool,()->{if(n==NUMBER)jersey();else tool=n;},
                i==NUMBER?"Введите число и поставьте его на клюшку. Это украшение, оно не влияет на StatTrak.":i==0?"Зажмите левую кнопку и ведите по клюшке.":i==1?
                "Стирает только ваши рисунки. Можно зажать правую кнопку.":
                "Нажмите на модель, чтобы поставить знак. Размер выбирается справа.");
        }
        for(int i=0;i<3;i++){
            int n=i,x=778+i*66;boolean over=ui.hot(x,366,60,38,()->size=n);
            ui.tip("Размер кисти, ластика или знака. Уже нанесённые линии не изменятся.");
            c.box(x,366,60,38,10,n==size?alpha(c.raw,50):over?HAIR:TRACK);
            c.dot(x+30,385,3+n*3,n==size?c.accent:FG);
        }
        for(int i=0;i<COLORS.length;i++){
            int n=i,x=L+17+39*i;
            boolean over=ui.hot(x-18,412,37,42,()->selectColor(COLORS[n]));
            ui.tip("Выбрать цвет для следующих штрихов.");
            if(rgb==COLORS[n] || over)c.dot(x,433,16,rgb==COLORS[n]?WHITE:SUB);
            c.dot(x,433,14,0xff151820);c.dot(x,433,12,0xff000000|COLORS[n]);
        }
        var code=String.format("#%06X",rgb);
        ui.btn(code,630,414,119,()->custom(code));ui.tip("Введите свой цвет в формате HEX. Например #71FCBD.");
        ui.btn("Очистить участок",778,414,192,this::clearPanel);ui.tip("Снять рисунки с выбранной части. Действие можно отменить.");
    }
}
