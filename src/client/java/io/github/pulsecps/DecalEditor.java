package io.github.pulsecps;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.awt.RadialGradientPaint;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.Phl.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.PulseCanvas.*;

/** A virtual camera around the actual stick. Draft edits stay here until one signed-in save. */
final class DecalEditor {
    private static final int TOP_Y=145, HEIGHT=230, WIDTH=R-L;
    private static final double DENSITY=1.5;
    private static final String[] PARTS={"Крюк","Древко","Обмотка"};
    private final StickPreview preview=new StickPreview(1107,345);
    private final PhlScreen ui;
    private final Matrix4f view=new Matrix4f();
    private Drop selected,requested;
    private boolean pinned;
    void preselect(Drop d){requested=d;}
    private int x,y,angle,size,zone,face,gesture,active;
    private final ArrayList<Finish> layers=new ArrayList<>(Finish.LIMIT);
    private Finish original;
    private record Removed(int index,Finish placement){}
    private final java.util.ArrayDeque<Removed> removed=new java.util.ArrayDeque<>();
    boolean picking;
    int page;
    private double roll,tilt,zoom,cy,cz,axis,scale,ty,tz,targetScale,targetAxis,targetRoll;
    private double lastX,lastY,grabU,grabV;
    private long previous;
    private boolean overview,animating,editing;
    private BufferedImage sprite;
    DecalEditor(PhlScreen ui){this.ui=ui;}
    boolean moving(){return !picking && (gesture!=0 || animating);}
    void clear(){
        selected=null;sprite=null;previous=0;animating=editing=picking=false;release();
        layers.clear();removed.clear();original=null;requested=null;pinned=false;page=active=0;
    }
    void release(){gesture=0;}
    void closePicker(){if(picking){picking=false;refreshClubs();}}
    void openPicker(){
        if(layers.size()>=Finish.LIMIT){notice("Все пять мест заняты. Снимите одну наклейку.");return;}
        release();page=0;picking=true;refreshClubs();
    }
    private void store(){
        if(selected!=null)layers.set(active,draft());
    }
    private Finish draft(){return new Finish(selected,null,x,y,size,angle,zone,face);}
    private Finish layout(Finish f){store();return f.withLayers(layers);}
    private void select(int idx,boolean center){
        store();
        active=idx;pinned=false;
        var item=layers.get(idx);
        selected=item.sticker();zone=item.zone();face=item.face();
        x=item.x();y=item.y();angle=item.angle();size=item.scale();
        sprite=StickerArt.onStick(selected,zone);
        if(center)focus(false);
    }
    private void load(Finish f){
        layers.clear();removed.clear();original=f;selected=null;sprite=null;
        if(f.sticker()==null && self().sticker()>0)
            layers.add(new Finish(StickerArt.stock(self().sticker()),null,f.x(),f.y(),f.scale(),f.angle(),f.zone(),f.face()));
        for(int i=0;i<f.count();i++){
            var item=f.at(i);
            layers.add(new Finish(item.sticker(),null,item.x(),item.y(),item.scale(),item.angle(),item.zone(),item.face()));
        }
        if(!layers.isEmpty())select(Math.min(active,layers.size()-1),true);
        else focus(true);
        editing=false;
    }
    void saved(Finish f){
        // Keep the chosen layer and camera stable across a successful save.
        if(original!=null && layout(f).encodeLayers().equals(f.encodeLayers())){
            original=f;removed.clear();editing=false;
        }else load(f);
    }
    private void sync(Finish f){
        if(original==null)load(f);
        else if(original.layoutRev()!=f.layoutRev()){
            boolean changed=editing;
            load(f);
            if(changed)notice("Раскладку уже изменили. Загружена актуальная версия.");
        }
    }
    int index(int id){
        for(int i=0;i<layers.size();i++)if(layers.get(i).sticker().id()==id)return i;
        return -1;
    }
    boolean dirty(){return editing;}
    int slot(Finish f,int id){sync(f);return index(id);}
    boolean full(){return layers.size()>=Finish.LIMIT;}
    void choose(Drop item){
        if(busy()){notice("Дождитесь сохранения");return;}
        sync(state.collection().finish());
        int n=index(item.id());
        if(n<0){
            if(full()){notice("Все места заняты. Выберите наклейку и нажмите «Снять».");return;}
            store();
            removed.removeIf(r->r.placement().sticker().id()==item.id());
            layers.add(StickerArt.placement(item,layers));
            n=layers.size()-1;
            editing=true;
        }
        closePicker();select(n,true);
    }
    void remove(int i){
        if(i<0 || i>=layers.size() || busy())return;
        store();removed.push(new Removed(i,layers.remove(i)));
        if(removed.size()>Finish.LIMIT)removed.removeLast();
        selected=null;sprite=null;release();editing=true;
        if(!layers.isEmpty())select(Math.min(i,layers.size()-1),true);
        else {active=0;focus(true);}
    }
    private void restore(){
        if(busy() || full() || removed.isEmpty())return;
        store();
        var last=removed.pop();
        int idx=Math.min(last.index(),layers.size());
        layers.add(idx,last.placement());
        selected=null;select(idx,true);editing=true;
    }
    private void resetSelected(){
        if(busy())return;
        var rest=new ArrayList<>(layers);rest.remove(active);
        var item=StickerArt.placement(selected,rest);
        x=item.x();y=angle=face=0;size=item.scale();zone=item.zone();
        editing=true;focus(false);
    }
    void takeOff(Finish f,int id){
        int i=slot(f,id);
        if(i<0 || busy())return;
        boolean staged=editing;
        remove(i);
        if(!staged)save();
        else notice("Снято в примерке. Нажмите «Сохранить» для применения.");
    }
    private DecalSurface.Frame frame(){
        sprite=StickerArt.onStick(selected,zone);
        return DecalSurface.frame(draft(),sprite==null?1:sprite.getWidth(),sprite==null?1:sprite.getHeight());
    }
    private void focus(boolean all){
        overview=all;zoom=1;tilt=-.09;
        targetRoll=(face<0?Math.PI:0)+.16;
        targetAxis=all?.98:zone==0?(face<0?Math.PI-.065:-.065):Math.PI*3/8-.032;
        targetScale=all?28:zone==0?85:zone==1?134:128;
        if(all){ty=9.15;tz=10.4;}
        else if(zone==0){ty=1.1;tz=6.75;}
        else{
            double t=zone==1?8.15:16.87;
            sprite=StickerArt.onStick(selected,zone);
            if(sprite!=null && zone==1)t=frame().u();
            ty=.25+t*DecalSurface.COS-.5*DecalSurface.SIN;
            tz=7.75+t*DecalSurface.SIN+.5*DecalSurface.COS;
        }
        animating=true;
    }
    private void region(int part){
        if(busy())return;
        if(zone!=part){
            zone=part;x=y=0;
            if(zone==1 && self().design().author()!=0)x=62;
            editing=true;
        }
        focus(false);
    }
    private void save(){
        if(busy())return;
        if(original==null || original.layoutRev()!=state.collection().finish().layoutRev()){
            clear();notice("Оформление изменилось. Проверьте наклейки.");return;
        }
        command("place",layout(original).encodeLayers());
    }
    private double ease(double a,double b,double k){
        if(Math.abs(b-a)<.0008)return b;
        animating=true;return a+(b-a)*k;
    }
    private void camera(){
        long ns=System.nanoTime();
        double k=previous==0 || !PulseClient.settings.motion?1:1-Math.exp(-Math.max(1,ns-previous)/48e6);
        previous=ns;animating=false;
        cy=ease(cy,ty,k);cz=ease(cz,tz,k);scale=ease(scale,targetScale*zoom,k);
        axis=ease(axis,targetAxis,k);roll=ease(roll,targetRoll,k);
        view.identity().translate((float)((WIDTH*DENSITY*.5-302)/28),(float)((286-HEIGHT*DENSITY*.5)/28),0)
            .scale((float)(scale*DENSITY/28)).rotateY((float)tilt).rotateX((float)roll)
            .rotateY((float)(Math.PI*.5)).rotateZ((float)Math.PI).rotateX((float)axis)
            .translate(-8,(float)-cy,(float)-cz);
    }
    private boolean inside(double a,double b){return a>=L && a<R && b>=TOP_Y && b<TOP_Y+HEIGHT;}
    private Vector3f hit(double a,double b){
        return preview.unproject((a-L)*DENSITY,(b-TOP_Y)*DENSITY);
    }
    private Vector3f plane(double a,double b){
        var inverse=new Matrix4f(view).invert();
        var pt=inverse.transformPosition(new Vector3f((float)(((a-L)*DENSITY-302)/28),(float)((286-(b-TOP_Y)*DENSITY)/28),0));
        var ray=inverse.transformDirection(new Vector3f(0,0,1));
        if(Math.abs(ray.x)<.12*ray.length())return null;
        return pt.fma(((ray.x<0?7.5f:8.5f)-pt.x)/ray.x,ray);
    }
    private double u(Vector3f p){return zone==0?p.z:DecalSurface.along(p.y,p.z);}
    private double v(Vector3f p){return zone==0?p.y:DecalSurface.across(p.y,p.z);}
    boolean down(double a,double b,boolean right,boolean twice){
        if(picking || selected==null || sprite==null || previous==0 || busy())return false;
        lastX=a;lastY=b;
        if(!right && b>=410 && b<=447){
            if(a>=L-4 && a<=567)gesture=3;
            else if(a>=626 && a<=R+3)gesture=4;
            if(gesture!=0){drag(a,b);return true;}
        }
        if(!inside(a,b))return false;
        if(!right && a>=R-155 && b<=TOP_Y+53)return false;
        if(right){gesture=2;return true;}
        int picked=preview.stickerAt((a-L)*DENSITY,(b-TOP_Y)*DENSITY);
        // The thumbnail can pin a hidden layer for a drag even if another decal covers it.
        if(pinned && picked>=0 && picked!=active){
            var p=plane(a,b);var f=frame();
            if(p!=null){
                double du=u(p)-f.u(),dv=v(p)-f.v(),co=Math.cos(f.angle()),si=Math.sin(f.angle());
                if(Math.abs(du*co+dv*si)<=f.w()*.51 && Math.abs(dv*co-du*si)<=f.h()*.51)picked=active;
            }
        }
        pinned=false;
        if(picked>=0 && picked<layers.size()){
            if(picked!=active)select(picked,false);
            if(twice){focus(false);return true;}
        }
        var pt=hit(a,b);
        if(pt==null){gesture=2;return true;}
        int part=pt.z<8.28 && pt.y<2.1?0:DecalSurface.along(pt.y,pt.z)<14.6?1:2;
        if(picked>=0)part=zone;
        if(twice){region(part);return true;}
        if(face!=0 && (pt.x-8)*face<0){notice("Разверните клюшку или смените сторону");return true;}
        var on=plane(a,b);
        if(on==null){notice("Поверните клюшку лицевой стороной");return true;}
        boolean same=zone==part;
        zone=part;
        var f=frame();
        double du=u(on)-f.u(),dv=v(on)-f.v(),co=Math.cos(f.angle()),si=Math.sin(f.angle());
        boolean grab=picked>=0 || same && Math.abs(du*co+dv*si)<=f.w()*.54 && Math.abs(dv*co-du*si)<=f.h()*.54;
        grabU=grab?du:0;grabV=grab?dv:0;
        gesture=1;
        if(!grab)drag(a,b);
        return true;
    }
    boolean drag(double a,double b){
        if(gesture==0)return false;
        if(gesture==2){
            roll=targetRoll=roll+(b-lastY)*.015;
            tilt=Math.clamp(tilt+(a-lastX)*.009,-1.23,1.23);
        }else if(gesture==3){
            size=(int)Math.round(20+80*Math.clamp((a-L-6)/318,0,1));editing=true;
        }else if(gesture==4){
            angle=(int)Math.round(360*Math.clamp((a-637)/327,0,1))-180;
            if(Math.abs(angle)<4)angle=0;
            editing=true;
        }else if(gesture==1){
            var p=plane(a,b);
            if(p!=null){
                var hit=hit(a,b);
                if(hit!=null){
                    int part=hit.z<8.28 && hit.y<2.1?0:DecalSurface.along(hit.y,hit.z)<14.6?1:2;
                    if(part!=zone){zone=part;grabU=grabV=0;}
                }
                var f=frame();
                x=f.placeX(u(p)-grabU);y=f.placeY(v(p)-grabV);editing=true;
            }
        }
        lastX=a;lastY=b;
        return true;
    }
    boolean wheel(double a,double b,double steps){
        if(picking || selected==null || sprite==null || busy())return false;
        if(inside(a,b)){
            if(zoom==1 && steps>0){
                var anchor=hit(a,b);
                if(anchor!=null){ty=anchor.y;tz=anchor.z;}
            }
            zoom=Math.clamp(zoom*Math.pow(1.16,steps),.6,4.7);
            animating=true;return true;
        }
        if(b>=380 && b<454){
            if(a<600)size=Math.clamp(size+(int)Math.signum(steps)*2,20,100);
            else angle=Math.clamp(angle+(int)Math.signum(steps)*3,-180,180);
            editing=true;return true;
        }
        return false;
    }
    private void track(PulseCanvas c,int xx,int ww,String label,String value,double t){
        c.text(label,xx,397,15,SEMI,FG);c.right(value,xx+ww,397,15,BOLD,c.accent);
        c.box(xx+6,426,ww-12,5,2.5,0x33b4cde4);
        double len=(ww-12)*t;
        c.box(xx+6,426,len,5,2.5,c.raw);c.dot(xx+6+len,428,9,0x7706131a);c.dot(xx+6+len,428,6,WHITE);
    }
    void draw(PulseCanvas c,Locker box){
        var f=box.finish();
        sync(f);
        if(requested!=null && !busy()){var next=requested;requested=null;choose(next);}
        if(picking){picker(c,box);return;}
        if(selected==null){
            ui.title("Наклейки на клюшке",115);
            c.right("0 / 5",R,115,17,SEMI,SUB);
            stage(c,f);
            ui.hint(editing?"После сохранения клюшка останется без наклеек. Все копии останутся у вас.":
                    "Добавьте до пяти наклеек. Каждую можно двигать отдельно.",409);
            if(editing){
                ui.btn("Добавить",L,465,170,this::openPicker);
                ui.btn("Вернуть",654,465,128,this::restore);
                ui.action("Сохранить",794,465,176,this::save);
            }else ui.action("Добавить наклейку",L,464,240,this::openPicker);
            return;
        }
        sprite=StickerArt.onStick(selected,zone);
        c.box(L,93,323,40,11,LeagueArt.RECESS);
        for(int i=0;i<3;i++){
            int n=i,l=L+3+106*i;boolean over=ui.hot(l,95,105,36,()->region(n));
            ui.tip("Перенести выбранную наклейку на эту часть клюшки.");
            if(zone==i || over)c.box(l,96,105,34,9,zone==i?alpha(c.raw,49):HAIR);
            c.center(PARTS[i],l+53,113,15,SEMI,zone==i?c.accent:FG);
        }
        c.text("Сторона",578,113,14,MEDIUM,SUB);
        c.box(655,93,315,40,11,LeagueArt.RECESS);
        for(int i=0;i<3;i++){
            int side=i==2?-1:i,l=658+103*i;
            boolean over=ui.hot(l,95,102,36,()->{
                if(busy())return;
                if(face!=side)editing=true;
                face=side;focus(overview);
            });
            ui.tip("На какой стороне клюшки показать эту наклейку.");
            if(face==side || over)c.box(l,96,102,34,9,face==side?alpha(c.raw,49):HAIR);
            c.center(i==0?"Обе":i==1?"Лицевая":"Обратная",l+51,113,14,SEMI,face==side?c.accent:FG);
        }
        stage(c,f);
        track(c,L,330,"Размер",size+"%",(size-20)/80.);
        track(c,631,339,"Поворот",angle+"°",(angle+180)/360.);
        c.fit((active+1)+"   "+selected.name(),L,457,209,14,BOLD,StickerArt.INKS[selected.rarity()]);
        c.right(layers.size()+" / 5",L+313,457,14,SEMI,SUB);
        for(int i=0;i<Finish.LIMIT;i++){
            int idx=i,left=L+i*64;
            boolean filled=i<layers.size();
            boolean over=ui.hot(left,470,58,43,()->{
                if(filled){select(idx,true);pinned=true;}else openPicker();
            });
            ui.tip(filled?"Выбрать эту наклейку для перемещения и поворота.":"Выбрать ещё одну наклейку из своих вещей.");
            c.box(left,470,58,43,9,i==active?alpha(c.raw,43):over?HAIR:LeagueArt.RECESS);
            if(filled){
                Cases.icon(c,layers.get(i).sticker(),left+4,473,50,37);
                if(i==active)c.border(left,470,58,43,9,c.accent);
            }else c.center("+",left+29,491,24,MEDIUM,over?FG:SUB);
        }
        ui.btn("Снять",563,473,105,()->remove(active));ui.tip("Снять выбранную наклейку. Она останется в коллекции.");
        if(!removed.isEmpty() && !full())ui.btn("Вернуть",678,473,119,this::restore);
        else ui.btn("Сбросить",678,473,119,this::resetSelected);
        if(editing)ui.action("Сохранить",807,473,163,this::save);
        else c.center("Сохранено",888,492,16,SEMI,c.accent);
    }
    private void stage(PulseCanvas c,Finish f){
        var clip=c.g.getClip();
        c.g.clip(rounded(L,TOP_Y,WIDTH,HEIGHT,16));
        c.g.setPaint(new RadialGradientPaint(585,226,440,new float[]{0,1},new Color[]{color(0xff304354),color(0xff0a131c)}));
        c.g.fillRect(L,TOP_Y,WIDTH,HEIGHT);
        for(int i=0;i<WIDTH;i+=18)for(int j=0;j<HEIGHT;j+=18)c.dot(L+i,TOP_Y+j,.78,0x1acdeeff);
        camera();
        if(sprite!=null || selected==null){
            var base=self().design();
            var style=new Style(base.shaft(),base.tape(),base.holo(),false,0,base.author(),base.signature(),layout(f),base.drawing(),base.mural(),base.pixels(),base.wrap());
            preview.viewport(c,view,style,self().charm(),prefs.model(),prefs.dragons(),L,TOP_Y,WIDTH,HEIGHT);
            if(layers.size()>1)preview.highlight(c,active,L,TOP_Y,DENSITY);
        }else c.center("Загружаем наклейку…",601,263,18,SEMI,SUB);
        c.g.setClip(clip);c.border(L,TOP_Y,WIDTH,HEIGHT,16,HAIR);
        if(selected==null)return;
        c.box(R-153,TOP_Y+9,144,38,10,0xdb0d151e);
        ui.btn(overview?"К наклейке":"Вся клюшка",R-153,TOP_Y+9,144,()->focus(!overview));
    }
    private void picker(PulseCanvas c,Locker box){
        ui.btn("‹   Назад",L,96,116,this::closePicker);
        c.text("Добавить наклейку",368,115,20,BOLD,FG);
        if(!box.decals()){ui.hint("Загружаем наклейки…",200);return;}
        if(box.page()>0)ui.btn("‹",772,95,50,()->{page=box.page()-1;refreshClubs();});
        if(box.total()>6)c.center((box.page()+1)+" / "+((box.total()+5)/6),871,114,15,SEMI,FG);
        if((box.page()+1)*6<box.total())ui.btn("›",920,95,50,()->{page=box.page()+1;refreshClubs();});
        for(int i=0;i<box.items().size();i++){
            var item=box.items().get(i);
            int l=L+i%3*249,top=148+i/3*141;
            int slot=index(item.id());
            boolean over=ui.hot(l,top,239,132,()->choose(item));
            c.box(l,top,239,132,13,over?alpha(c.raw,30):LeagueArt.RECESS);
            if(over || slot>=0)c.border(l,top,239,132,13,over?c.accent:alpha(c.raw,96));
            Cases.icon(c,item,l+20,top+4,199,82);
            c.fit(item.name(),l+14,top+97,210,16,SEMI,FG);
            c.fit(slot<0?item.season()+"  ·  "+Cases.TIERS[item.rarity()]:"На клюшке   ·   "+(slot+1),l+14,top+117,211,13,MEDIUM,
                    slot<0?StickerArt.INKS[item.rarity()]:c.accent);
        }
        int owned=0;
        for(int i=1;i<=3;i++)if(self().hasGear(0,i)){
            var item=StickerArt.stock(i);
            int left=L+owned++*246,slot=index(item.id());
            boolean over=ui.hot(left,442,237,62,()->choose(item));
            c.box(left,442,237,62,11,over?alpha(c.raw,35):TRACK);
            Cases.icon(c,item,left+12,451,62,43);
            c.text(item.name(),left+88,462,16,SEMI,FG);
            c.text(slot<0?"Из мастерской":"На клюшке   ·   "+(slot+1),left+88,484,13,MEDIUM,slot<0?SUB:c.accent);
        }
        if(box.total()==0){
            ui.hint(owned>0?"Внизу доступны наклейки из мастерской.":"У вас пока нет наклеек. Они выпадают из кейсов за 50 PHL.",235);
            ui.action("К кейсам",L,276,160,()->ui.extra.cases.section(0));
        }
    }
}
