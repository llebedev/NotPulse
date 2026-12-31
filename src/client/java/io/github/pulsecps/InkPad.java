package io.github.pulsecps;

import org.joml.Matrix4f;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.Phl.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.PulseCanvas.*;

/** Only the selected sample is sent, never the second variant or gesture timing. */
final class InkPad {
    private static final int X=L+12,Y=155,W=714,H=178;
    private static final int[] WIDTHS={2,4,6};
    private final PhlScreen ui;
    private final int owner;
    private final String name;
    private final boolean mine;
    private final StickPreview preview=new StickPreview(696,154);
    private final Matrix4f view=new Matrix4f();
    private PenTrace trace=new PenTrace();
    private String packed;
    private PixelBrush grid;
    private String savedGrid,savedPen;
    private boolean pixel,modeChosen,gridTouched;
    private static final int GRID_W=720,GRID_H=180;
    private boolean pressed,dirty,changed=true;
    InkPad(PhlScreen ui,int owner,String name){
        this.ui=ui;this.owner=owner;this.name=name;this.mine=self().id()==owner;
        grid=new PixelBrush(ui,true,null);
        grid.bounds(PixelArt.SIGN,601,244,GRID_W,GRID_H);
        loadMissingSamples();
        double t=6.67;
        view.translate((348-302)/28f,(286-77)/28f,0).scale(4.44f).rotateX(.10f)
            .rotateY((float)(Math.PI*.5)).rotateZ((float)Math.PI).rotateX((float)Math.PI*3/8)
            .translate(-8,(float)-(.25+t*DecalSurface.COS-.5*DecalSurface.SIN),
                  (float)-(7.75+t*DecalSurface.SIN+.5*DecalSurface.COS));
    }
    boolean own(){return mine;}
    boolean dirty(){return dirty || !java.util.Objects.equals(savedGrid,grid.packed());}
    boolean drawing(){return pixel?grid.active():pressed;}
    boolean pixel(){return pixel;}
    void mode(boolean next){release();modeChosen=true;pixel=next;}
    // Quick search can open the editor before the first workshop poll has delivered both samples.
    // Late data must never replace a gesture in progress, an erased layer or an explicit mode choice.
    private void loadMissingSamples(){
        if(!mine || state==null || savedGrid!=null && savedPen!=null)return;
        String active=template();
        if(active==null)return;
        if(!modeChosen && !gridTouched && !dirty)pixel=PixelArt.encoded(active);
        if(savedGrid==null && !gridTouched){
            var sample=variant(true);
            if(sample!=null){readSample(sample);savedGrid=grid.packed();}
        }
        if(savedPen==null && !dirty){
            var sample=variant(false);
            if(sample!=null){readSample(sample);savedPen=trace.valid()?trace.encode():null;}
        }
    }
    private String variant(boolean gridMode){
        String current=template();
        if(current!=null && PixelArt.encoded(current)==gridMode)return current;
        if(state!=null)for(var a:state.ink())
            if(!a.incoming() && a.id()==state.me() && a.alternate()!=null && PixelArt.encoded(a.alternate())==gridMode)return a.alternate();
        return null;
    }
    private String template(){
        if(state==null)return null;
        for(var a:state.ink())if(!a.incoming() && a.id()==state.me() && a.drawing()!=null)return a.drawing();
        var design=self().design();
        return design.author()==state.me()?design.drawing():null;
    }
    private void readSample(String sample){
        if(sample==null)return;
        try{
            if(PixelArt.encoded(sample)){
                grid=new PixelBrush(ui,true,sample);
                grid.bounds(PixelArt.SIGN,601,244,GRID_W,GRID_H);
            }else{
                trace=PenTrace.decode(sample);changed=true;
            }
        }catch(IllegalArgumentException ex){notice("Не удалось открыть образец");}
    }
    private void useTemplate(){
        String sample=variant(pixel);
        if(sample==null)sample=template();
        if(sample==null)return;
        mode(PixelArt.encoded(sample));readSample(sample);
        if(!pixel)dirty=!mine;
    }
    private void edit(){changed=true;dirty=true;}
    void history(boolean forward){
        if(busy())return;
        if(pixel)grid.history(forward);else if(!forward)undo();
    }
    private void undo(){if(!busy() && !trace.empty()){pressed=false;trace.undo();edit();}}
    private void clean(){if(!busy()){pressed=false;trace.clear();edit();}}
    private int px(double a){return (int)Math.round((a-X)*PenTrace.WIDTH/W);}
    private int py(double b){return (int)Math.round((b-Y)*PenTrace.HEIGHT/H);}
    boolean down(double a,double b,boolean erase){
        if(pixel){
            boolean hit=grid.down(a,b,erase);
            if(hit && !busy())gridTouched=true;
            return hit;
        }
        if(erase)return false;
        if(a<X-9 || b<Y-8 || a>X+W+9 || b>Y+H+8)return false;
        if(!busy()){
            try{trace.begin(px(a),py(b));pressed=true;edit();}
            catch(IllegalStateException ex){notice("Слишком много штрихов. Уберите один или очистите поле.");}
        }
        return true;
    }
    boolean drag(double a,double b){
        if(pixel)return grid.drag(a,b);
        if(!pressed)return false;
        trace.add(px(a),py(b));edit();
        if(a<X-9 || b<Y-8 || a>X+W+9 || b>Y+H+8)pressed=false;
        return true;
    }
    void release(){pressed=false;grid.release();}
    private void send(){
        if(busy())return;
        String code=pixel?grid.packed():trace.valid()?trace.encode():null;
        if(code==null){notice("Нарисуйте автограф в поле");return;}
        boolean otherEdited=pixel?dirty && !java.util.Objects.equals(savedPen,trace.valid()?trace.encode():null):
            !java.util.Objects.equals(savedGrid,grid.packed());
        Runnable save=()->command("signink",owner+":"+code);
        if(otherEdited)ui.confirm((mine?"Сохранить":"Отправить")+(pixel?" только пиксельный вариант?":" только плавный вариант?"),save);
        else save.run();
    }
    void draw(PulseCanvas c,Style base,double mx,double my){
        loadMissingSamples();
        ui.btn("‹   Назад",L,94,105,ui::leavePen);
        c.fit(mine?"Мой автограф":"Для "+name,356,113,405,20,BOLD,FG);
        if(pixel)c.fitRight("48 × 12",777,113,154,14,SEMI,SUB);
        if(template()!=null && (!mine || variant(pixel)!=null && (pixel?!java.util.Objects.equals(savedGrid,grid.packed()):dirty))){
            String label=mine?"Вернуть образец":variant(pixel)!=null?"Мой образец":pixel?"Плавный образец":"Образец по клеткам";
            ui.btn(label,796,94,174,this::useTemplate);
            ui.tip(mine?"Вернуть сохранённый вариант этой подписи.":"Взять сохранённую подпись для ответа. Проверьте её перед отправкой.");
        }
        c.box(L,144,R-L,200,15,0xe708121c);
        c.border(L,144,R-L,200,15,pressed?alpha(c.raw,175):HAIR);
        if(pixel){
            grid.overlay(c,mx,my);
            grid.tools(c,350);
            grid.palette(c,395);
        }else drawPen(c);
        String code=pixel?grid.packed():packed;
        int y=pixel?442:415;
        c.box(L,y,348,77,12,LeagueArt.RECESS);
        var clip=c.g.getClip();
        c.g.clip(rounded(L,y,348,77,12));
        var onStick=new Style(base.shaft(),base.tape(),false,false,0,state.me(),self().name(),
                base.finish(),code,base.mural(),base.pixels(),base.wrap());
        if(code!=null)preview.viewport(c,view,onStick,0,prefs.model(),prefs.dragons(),L,y,348,77);
        else c.center("Вид на клюшке",406,y+39,16,MEDIUM,SUB);
        c.g.setClip(clip);
        c.border(L,y,348,77,12,HAIR);
        if(!mine && !pixel && trace.empty())ui.btn("Подписать ником",625,y+18,345,()->command("sign",owner+":1"));
        else if(code!=null)ui.action(mine?"Сохранить на клюшке":"Отправить автограф",625,y+18,345,this::send);
        else c.center(pixel?"Закрасьте клетки на сетке":"Сначала нарисуйте автограф",798,y+38,16,MEDIUM,SUB);
        if(!pixel)c.fit(mine?"Сохранённый рисунок можно использовать в ответах игрокам.":"Получатель сможет нанести этот рисунок на свою клюшку.",L,511,734,13,MEDIUM,SOFT);
    }
    void custom(int rgb){trace.custom=rgb;edit();}
    void swatch(PulseCanvas c,int rgb){
        c.text("Предпросмотр",L,119,18,SEMI,FG);
        c.box(L,151,332,147,14,TRACK);
        if(trace.empty())c.center("Автограф",L+166,222,32,BOLD,0xff000000|rgb);
        else{
            int old=trace.custom;
            trace.custom=rgb;
            try{trace.draw(c.g,L+10,185,312,78);}finally{trace.custom=old;}
        }
        c.fit("Цвет изменится у всех штрихов",L,331,330,15,MEDIUM,SOFT);
    }
    private void drawPen(PulseCanvas c){
        for(int x=X+8;x<X+W;x+=20)for(int y=Y+7;y<Y+H;y+=20)c.dot(x,y,.92,0x24adccda);
        c.rect(X+7,Y+128,W-14,1,0x344c8093);
        if(trace.empty())c.center("Зажмите ЛКМ и нарисуйте автограф",601,241,20,MEDIUM,SOFT);
        else trace.draw(c.g,X,Y,W,H);
        for(int i=0;i<PenTrace.COLORS.length;i++){
            int ink=i,xx=L+17+39*i;
            boolean over=ui.hot(xx-18,355,36,39,()->{trace.color=ink;trace.custom=-1;edit();});
            ui.tip("Сменить цвет всего автографа. Штрихи останутся на месте.");
            if(trace.custom<0 && i==trace.color || over)c.dot(xx,375,15,trace.custom<0 && i==trace.color?WHITE:SUB);
            c.dot(xx,375,13,0xff121a21);c.dot(xx,375,11,PenTrace.COLORS[i]);
        }
        ui.btn("Свой цвет",435,356,126,()->ui.penPalette(trace.rgb()));
        c.dot(448,375,6,0xff000000|trace.rgb());
        for(int i=0;i<3;i++){
            int w=i,xx=575+42*i,sz=WIDTHS[i];
            boolean over=ui.hot(xx,356,38,38,()->{trace.weight=w;edit();});
            ui.tip("Изменить толщину всех линий автографа.");
            c.box(xx,356,38,38,10,trace.weight==i?alpha(c.raw,46):over?HAIR:TRACK);
            c.box(xx+8,375-sz*.5,22,sz,sz*.5,trace.weight==i?c.accent:FG);
        }
        ui.btn("Отменить",710,356,121,this::undo);
        ui.btn("Очистить",839,356,131,this::clean);
        if(changed){
            packed=trace.valid()?trace.encode():null;
            changed=false;
        }
    }
}
