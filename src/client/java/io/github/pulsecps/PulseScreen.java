package io.github.pulsecps;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PulseHud.*;

/** Native focus, input and narration with a physical-pixel vector surface. */
public final class PulseScreen extends Screen {
    static final int W=920,H=504,TAB_START=164,TAB_STEP=100;
    static final int[] PERIODS={5,10,0};
    private final Screen parent;
    private final PulseTexture layer=new PulseTexture("settings");
    private final List<Control> controls=new ArrayList<>();
    private final HelpBubble help=new HelpBubble();
    private boolean tipShown;
    private final PulsePanel panel=new PulsePanel();
    private Settings draft=PulseClient.settings.copy();
    private StylePicker picker=new StylePicker(draft);
    private net.minecraft.client.gui.components.EditBox hex;
    private boolean syncingHex;
    private long copiedUntil;
    private int tab,gui,px,py,sw,sh,w,h;
    private double zoom;
    private String error="",hot="",focus="";
    private boolean placing,dragging,dirty=true;
    private double grabX,grabY,oldX,oldY;
    private Relay.State lastStatus;
    private int sub=-1;
    private boolean retryVisible;
    private net.minecraft.client.gui.components.EditBox town,sign;
    private String query=draft.city,mark=draft.marker,searchState="";
    private List<Feeds.Place> places=List.of();
    private java.util.concurrent.CompletableFuture<List<Feeds.Place>> search;
    private int chosen;
    private Input input;
    static final String[] MONEY={"USD","RUB","EUR"};
    static final String[] EXTRAS={"fps","ping","clock","record","graph"};
    static final String[] SIGNS={"!","?","★","⚠","✦"};
    record Input(String city,String mark,String detail,int cityCursor,int markCursor,boolean more){}
    private net.minecraft.client.gui.components.EditBox edit(String name,int x,int y,int length,int max,String value) {
        var box=new net.minecraft.client.gui.components.EditBox(minecraft.font,left(x),top(y),
                left(x+length)-left(x),top(y+40)-top(y),Component.literal(tr(name))){
            @Override public void insertText(String text) {
                if(name.equals("marker") && !text.isEmpty()){
                    setValue(Settings.validMark(text));
                    moveCursorToEnd(false);
                }else super.insertText(text);
            }
            @Override public void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){}
        };
        box.setMaxLength(max);box.setBordered(false);box.setValue(value);
        box.setResponder(v->{
            if(name.equals("city")){
                query=v;search=null;places=List.of();searchState="";
            }else{mark=v;draft.marker=Settings.validMark(v);}
            error="";dirty=true;
        });
        return addRenderableWidget(box);
    }
    private void hexField(){
        hex=new net.minecraft.client.gui.components.EditBox(minecraft.font,left(88),top(364),
                left(274)-left(88),top(404)-top(364),Component.literal(tr("hex"))){
            @Override public void insertText(String text) {
                String digits=text.strip().replaceFirst("^#","").toUpperCase(java.util.Locale.ROOT);
                if(text.isEmpty()){super.insertText(text);return;}
                if(!digits.matches("[A-F0-9]{1,6}"))return;
                if(digits.length()==6){setValue(digits);moveCursorToEnd(false);}
                else super.insertText(digits);
            }
            @Override public void onClick(MouseButtonEvent e,boolean twice){
                moveCursorToEnd(false);setHighlightPos(0);
            }
            @Override public void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){}
        };
        hex.setMaxLength(6);hex.setBordered(false);hex.setValue(picker.hex);
        hex.setResponder(v->{
            if(syncingHex)return;
            picker.type(draft,v);dirty=true;error="";copiedUntil=0;
        });
        addRenderableWidget(hex);
    }
    private void syncField(){
        if(tab==4){
            syncingHex=true;
            try{hex.setValue(picker.hex);}finally{syncingHex=false;}
        }
        copiedUntil=0;error="";
    }
    private void findCity(){
        if(search!=null || query.strip().length()<2){if(search==null)searchState=tr("short");return;}
        searchState=tr("searching");places=List.of();
        search=Feeds.find(query,minecraft.getLanguageManager().getSelected().startsWith("ru"));
    }
    private void selectCity(int index){
        chosen=index;
        var loc=places.get(index);
        draft.city=loc.name();draft.region=loc.region();
        draft.latitude=loc.latitude();draft.longitude=loc.longitude();
        draft.weather=true;error="";
    }
    private void updateSearch(){
        if(search!=null && search.isDone()){
            try{
                places=search.join();
                if(places.isEmpty())searchState=tr("notFound");
                else {selectCity(0);searchState="";}
            }catch(RuntimeException ex){searchState=tr("unavailable");}
            search=null;dirty=true;
        }
    }
    private Input fields(){
        String info=!searchState.isEmpty()?searchState:(!places.isEmpty()?
            (chosen+1)+"/"+places.size()+"   "+draft.city+"   "+draft.region:
            query.equals(draft.city) && !draft.city.isEmpty()?draft.city+"   "+draft.region:tr("provider"));
        return new Input(query,mark,info,town.isFocused()?town.getCursorPosition():-1,
                sign.isFocused()?sign.getCursorPosition():-1,places.size()>1);
    }
    private boolean cityPicked(){return !draft.city.isBlank() && search==null && searchState.isBlank()
                && (draft.city.equals(query) || !places.isEmpty());}
    private Relay.Problem lastProblem;
    private int lastCode,lastPeriod;
    private boolean canRetry() {
        return tab==2 && PulseClient.relay.state()==Relay.State.ERROR;
    }
    private final ClickMeter bench=new ClickMeter();
    private final int[] samples=new int[28];
    private boolean testing;
    private long sampledAt, lastBench, exiting;
    private void leave(){
        if(!draft.motion)minecraft.gui.setScreen(parent);
        else if(exiting==0)exiting=System.nanoTime();
    }
    private float openness(){
        if(exiting==0)return 1;
        double t=Math.clamp((System.nanoTime()-exiting)/125e6,0,1);
        return (float)(1-t*t*(3-2*t));
    }
    @Override public void tick(){
        super.tick();
        if(exiting==0)updateSearch();
        if(copiedUntil!=0 && System.nanoTime()>=copiedUntil){copiedUntil=0;dirty=true;}
        if(exiting!=0 && openness()<=0 && minecraft.gui.screen()==this)minecraft.gui.setScreen(parent);
    }
    private ClickMeter.Reading probe=ClickMeter.Reading.ZERO;

    public PulseScreen(Screen parent) {
        super(Component.literal("NotPulse"));
        this.parent=parent;
    }
    static String tr(String id){return I18n.get("pulse."+id);}
    record Area(int x,int y,int w,int h) {}

    private int left(int v) {return (int)Math.round((px+zoom*v)/gui);}
    private int top(int v) {return (int)Math.round((py+zoom*v)/gui);}
    private double local(double v) {return (v*gui-px)/zoom;}

    @Override protected void init() {
        var window=minecraft.getWindow();
        sw=window.getWidth();sh=window.getHeight();gui=window.getGuiScale();
        // Size in framebuffer pixels so the controls do not depend on Minecraft GUI scale.
        double ideal=Math.clamp(Math.min(sw/1940d,sh/1100d),.92,1.55);
        zoom=Math.min(ideal,Math.min((sw-24d)/W,(sh-24d)/H));
        zoom=Math.max(.1,zoom);
        w=(int)Math.round(W*zoom);h=(int)Math.round(H*zoom);
        px=(sw-w)/2;py=(sh-h)/2;
        dirty=true;dragging=false;hot="";focus="";
        controls.clear();
        retryVisible=canRetry();
        if(placing)return;
        control("others",664,12,140,44);
        control("appearance",811,12,44,44);
        for(int i=0;i<5;i++)control("tab"+i,TAB_START+TAB_STEP*i,12,TAB_STEP,44);
        if(tab<2){
            control("move",480,364,416,40);
            if(tab==0){
                control("window",248,132,192,40);
                control("weakness",24,184,424,64);
                control("stock",24,248,424,64);
            } else {
                control("scale",24,120,424,64);
                control("back",24,184,424,64);
                control("corner",24,248,424,64);
                control("motion",24,330,424,64);
            }
        } else if(tab==4){
            control("targetUi",36,88,200,40);
            control("targetBoat",236,88,200,40);
            controls.add(addRenderableWidget(new Control("spectrum",StylePicker.SQUARE)));
            controls.add(addRenderableWidget(new Control("hue",StylePicker.HUE)));
            hexField();
            control("copyHex",286,364,150,40);
            control("boats",480,82,416,48);
            control("puck",480,296,209,48);
            control("boatLink",694,296,202,48);
            control("thickness",480,346,201,66);
            control("glow",695,346,201,66);
        } else if(tab==3){
            control("weather",24,84,424,44);
            town=edit("city",28,134,296,52,query);
            control("find",332,134,112,40);
            control("nextCity",28,177,416,30);
            control("bitcoin",24,211,424,45);
            control("currency",28,260,416,38);
            sign=edit("marker",28,358,112,2,mark);
            control("symbols",152,358,292,40);
            for(int i=0;i<EXTRAS.length;i++)control(EXTRAS[i],480,124+56*i,416,56);
        } else {
            control("sharing",28,186,864,62);
            if(retryVisible)control("retry",744,134,140,36);
        }
        if(classic()){
            if(!ReplayBridge.active())control("league",416,444,158,44);
            control("reset",256,444,144,44);
        }else{
            if(!ReplayBridge.active())control("league",361,444,125,44);
            control("wallpaper",494,444,130,44);
            control("reset",246,444,111,44);
        }
        control("cancel",632,444,112,44);
        control("save",760,444,136,44);
        control("close",860,12,44,44);
        for(int i=0;i<=ACCENTS.length;i++)control("color"+i,20+30*i,448,30,36);
        if(tab<2)control("preview",480,124,416,224);
    }
    private void control(String id,int x,int y,int w,int h) {
        controls.add(addRenderableWidget(new Control(id,new Area(x,y,w,h))));
    }
    // A PHL quick setting is saved immediately. Only touch that field of an open editor.
    void syncDisplay(java.util.function.Consumer<Settings> update){
        update.accept(draft);
        dirty=true;
    }
    private void save() {
        if(!picker.complete()){
            tab=4;error=tr("hexError");rebuildWidgets();setFocused(hex);return;
        }
        updateSearch();
        if(search!=null || draft.weather && !cityPicked()){
            tab=3;error=tr("pickCity");rebuildWidgets();return;
        }
        draft.marker=Settings.validMark(mark);
        if(!PulseClient.apply(draft)) {error=tr("error.save");dirty=true;return;}
        leave();
    }

    private void choose(Control item,MouseButtonEvent e,int dir) {
        if(exiting!=0)return;
        String key=item.id;
        boolean pointer=e!=null;
        double x=pointer?local(e.x()):0;
        dirty=true;

        switch(key) {
            case "tab0","tab1","tab2","tab3","tab4" -> {
                int next=key.charAt(3)-'0';
                if(tab==next)return;
                tab=next;error="";
                rebuildWidgets();
                if(!pointer)setFocused(controls.get(1+tab));
            }
            case "puck" -> draft.puck=!draft.puck;
            case "boats" -> draft.boatOutline=!draft.boatOutline;
            case "targetUi","targetBoat" -> {
                picker.target(draft,key.equals("targetBoat"));
                syncField();
            }
            case "boatLink" -> {
                draft.followAccent(!draft.boatFollowAccent);
                picker.target(draft,!draft.boatFollowAccent);
                syncField();
            }
            case "thickness","glow" -> {
                boolean width=key.equals("thickness");
                int low=width?Settings.BOAT_MIN:0,high=width?Settings.BOAT_MAX:100;
                int value=width?draft.boatWidth:draft.boatGlow;
                double ratio=(x-item.a.x()-12)/(item.a.w()-24.);
                int next=pointer?(int)Math.round(low+ratio*(high-low)):value+dir*(width?1:5);
                next=Math.clamp(next,low,high);
                if(width)draft.boatWidth=next;else draft.boatGlow=next;
            }
            case "hue","spectrum" -> {
                picker.pick(draft,key.equals("hue"),pointer,x,pointer?(e.y()*gui-py)/zoom:0,dir,0);
                syncField();
            }
            case "copyHex" -> {
                if(!picker.complete()){error=tr("hexError");setFocused(hex);return;}
                minecraft.keyboardHandler.setClipboard("#"+picker.hex);
                copiedUntil=System.nanoTime()+1_300_000_000L;
            }
            case "others" -> draft.showOthers=!draft.showOthers;
            case "weather" -> {
                draft.weather=!draft.weather;error="";
                if(!draft.weather && search!=null){search.cancel(true);search=null;searchState="";}
            }
            case "bitcoin" -> draft.bitcoin=!draft.bitcoin;
            case "fps" -> draft.fps=!draft.fps;
            case "ping" -> draft.ping=!draft.ping;
            case "clock" -> draft.clock=!draft.clock;
            case "record" -> draft.record=!draft.record;
            case "graph" -> draft.graph=!draft.graph;
            case "find" -> findCity();
            case "nextCity" -> {if(!places.isEmpty())selectCity(Math.floorMod(chosen+dir,places.size()));}
            case "currency" -> draft.currency=MONEY[pointer?segment(item,x,3):Math.floorMod(List.of(MONEY).indexOf(draft.currency)+dir,3)];
            case "symbols" -> {
                int i=pointer?segment(item,x,SIGNS.length):Math.floorMod(List.of(SIGNS).indexOf(draft.marker)+dir,SIGNS.length);
                sign.setValue(SIGNS[i]);
            }
            case "retry" -> PulseClient.relay.retryNow();
            case "appearance" -> {
                boolean ios=!draft.iosMenu;
                if(PulseClient.changeDisplay(v->v.iosMenu=ios)){
                    draft.iosMenu=ios;
                    rebuildWidgets();
                    dirty=true;
                }else{error=tr("error.save");dirty=true;}
            }
            case "wallpaper" -> {if(error.isEmpty())draft.wallpaper=!draft.wallpaper;}
            case "motion" -> draft.motion=!draft.motion;

            case "weakness" -> draft.weakness=!draft.weakness;
            case "stock" -> draft.stock=!draft.stock;

            case "sharing" -> {draft.shareCps=!draft.shareCps;rebuildWidgets();}
            case "move" -> {
                oldX=draft.x;oldY=draft.y;placing=true;rebuildWidgets();
            }
            case "window" -> {
                int now=draft.peak==5?0:draft.peak==10?1:2;
                draft.peak=PERIODS[pointer?segment(item,x,3):Math.floorMod(now+dir,3)];
            }
            case "scale","back" -> {
                boolean scale=key.equals("scale");
                int min=scale?75:0,max=scale?150:100;
                int value=scale?draft.scale:draft.background;
                int next=pointer?(int)Math.round(min+(x-36)/400*(max-min)):value+dir*5;
                next=Math.clamp(next,min,max);
                if(scale)draft.scale=next;else draft.background=next;
            }
            case "corner" -> {
                int now=(int)Math.round(draft.x)+2*(int)Math.round(draft.y);
                int i=pointer?Math.clamp((int)((x-272)/42),0,3):Math.floorMod(now+dir,4);
                draft.x=i%2;draft.y=i/2;
            }
            case "preview" -> {
                if(!pointer){oldX=draft.x;oldY=draft.y;placing=true;rebuildWidgets();}
                else {
                    double y=(e.y()*gui-py)/zoom;
                    double f=PulsePanel.previewScale(draft);
                    double a=baseWidth(draft)*f,b=baseHeight(draft,POTIONS)*f;
                    draft.x=Math.clamp((x-496-a*.5)/Math.max(1,384-a),0,1);
                    draft.y=Math.clamp((y-140-b*.5)/(192-b),0,1);
                }
            }
            case "league" -> {if(error.isEmpty())minecraft.gui.setScreen(parent instanceof PhlScreen?parent:new PhlScreen(this));}
            case "save" -> save();
            case "close","cancel" -> onClose();
            case "reset" -> {
                draft=new Settings();draft.iosMenu=PulseClient.settings.iosMenu;picker=new StylePicker(draft);copiedUntil=0;query="";mark="!";search=null;places=List.of();searchState="";
                error="";rebuildWidgets();
            }
            default -> {
                if(key.startsWith("color")){
                    int index=key.charAt(5)-'0';
                    if(tab!=4)picker.boat=false;
                    picker.preset(draft,index);syncField();
                }
            }
        }
        item.announce();
    }

    private int segment(Control c,double x,int count){
        return Math.clamp((int)((x-c.a.x)*count/c.a.w),0,count-1);
    }

    private void paintPanel(GuiGraphicsExtractor graphics,int mouseX,int mouseY) {
        String hover="",keyboard="";
        Area ring=null,over=null;
        int part=-1;
        for(var c:controls) {
            if(c.isMouseOver(mouseX,mouseY)) {
                hover=c.id;over=c.a;
                if(hover.equals("window"))part=segment(c,local(mouseX),3);
                if(hover.equals("corner") && local(mouseX)>=272)part=Math.clamp((int)((local(mouseX)-272)/42),0,3);
            }
            if(c.isFocused() && minecraft.getLastInputType().isKeyboard()){keyboard=c.id;ring=c.a;}
        }
        long time=System.nanoTime();
        if(tab==0 && lastBench!=0 && time-sampledAt>=32_000_000L){
            sampledAt=time;
            probe=bench.read(time,draft.peak);
            if(time-lastBench>2_800_000_000L)java.util.Arrays.fill(samples,0);
            if(time-lastBench>6_000_000_000L) {bench.clear();lastBench=0;probe=ClickMeter.Reading.ZERO;}
            dirty=true;
        }
        if(tab==0 && overBench(mouseX,mouseY))hover="bench";
        if(tab==4){
            int caret=hex.isFocused()?hex.getCursorPosition():-1;
            boolean selected=hex.isFocused() && !hex.getHighlighted().isEmpty();
            if(picker.cursor!=caret || picker.selected!=selected)dirty=true;
            picker.cursor=caret;picker.selected=selected;
        }
        help.begin();
        Area target=ring!=null?ring:over;
        if(target!=null && minecraft.options.languageCode.startsWith("ru")){
            help.target(target.x,target.y,target.w,target.h,target.x+target.w*.5);
            help.offer(HelpBubble.cps(ring!=null?keyboard:hover));
        }
        boolean showTip=help.ready(time);
        if(tipShown!=showTip){dirty=true;tipShown=showTip;}
        Input updated=tab==3?fields():null;
        if(!java.util.Objects.equals(input,updated)){input=updated;dirty=true;}
        var link=PulseClient.relay;
        var state=link.state();
        if(dirty || !hover.equals(hot) || part!=sub || !keyboard.equals(focus)
                || state!=lastStatus || layer.needsSize(w,h) || lastProblem!=link.problem()
                || lastCode!=link.statusCode() || lastPeriod!=link.intervalMs()) {
            lastCode=link.statusCode();lastProblem=link.problem();lastPeriod=link.intervalMs();
            hot=hover;sub=part;focus=keyboard;lastStatus=state;
            try(var c=layer.begin(w,h,draft.accentArgb())) {
                c.g.scale(zoom,zoom);
                panel.pointer(local(mouseX),(mouseY*gui-py)/zoom);
                panel.paint(c,draft,tab,hot,part,ring,state,error,probe,samples,lastBench,lastBench!=0,input,picker,copiedUntil!=0);
                if(showTip)help.draw(c,W,H,time);
            }
            if(classic())layer.upload();else layer.uploadMenu(draft.accentArgb());
            dirty=panel.moving();
        }
        layer.menu(graphics,px,py,gui,draft,mouseX/(double)width,mouseY/(double)height,openness()*(.56f+.44f*panel.reveal()));
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        if(minecraft.gui.overlay()!=null || sw<1 || sh<1) return;
        if(!placing && retryVisible!=canRetry())rebuildWidgets();
        if(!placing) {
            super.extractRenderState(g,mx,my,delta);
            paintPanel(g,mx,my);
        } else {
            if(minecraft.level==null)g.fill(0,0,width,height,PANEL);
            Box b=bounds(draft,sw,sh,gui,POTIONS);
            int tw=Math.round((float)(510*zoom)),th=Math.round((float)(66*zoom));
            if(dirty || layer.needsSize(tw,th)) {
                try(var c=layer.begin(tw,th,draft.accentArgb())) {
                    c.g.scale(zoom,zoom);
                    c.box(0,0,510,66,14,PANEL);
                    c.border(0,0,510,66,14,EDGE);
                    c.center(tr("drag"),255,21,16,SEMI,FG);
                    c.center(tr("place"),255,45,14,MEDIUM,c.accent);
                }
                layer.upload();dirty=false;
            }
            int hintY=b.y()+b.h()/2<sh/2 ? sh-th-14 : 14;
            layer.blit(g,(sw-tw)/2,hintY,gui);
            PulseHud.draw(g,draft,SAMPLE,POTIONS,true);
        }
    }

    private void move(double x,double y) {
        Box b=bounds(draft,sw,sh,gui,POTIONS);
        draft.x=Math.clamp((x-b.left())/Math.max(1,b.right()-b.left()),0,1);
        b=bounds(draft,sw,sh,gui,POTIONS);
        draft.y=Math.clamp((y-b.top())/Math.max(1,b.bottom()-b.top()),0,1);
    }
    private boolean overBench(double x,double y){
        double ax=local(x),ay=(y*gui-py)/zoom;
        return !placing && tab==0 && ax>=24 && ax<=448 && ay>=328 && ay<=404;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if(exiting!=0)return true;
        if(!placing && e.button()==InputConstants.MOUSE_BUTTON_LEFT){
            panel.press(local(e.x()),(e.y()*gui-py)/zoom);dirty=true;
        }
        if(e.button()==InputConstants.MOUSE_BUTTON_LEFT && overBench(e.x(),e.y())){
            long now=System.nanoTime(),stamp=PulseClient.eventTime();
            if(lastBench==0 || now-lastBench>2_800_000_000L)java.util.Arrays.fill(samples,0);
            long bucket=now/100_000_000L;
            for(long b=lastBench/100_000_000L+1;lastBench!=0 && b<=bucket && bucket-b<samples.length;b++)
                samples[(int)(b%samples.length)]=0;
            samples[(int)(bucket%samples.length)]++;
            bench.press(now,stamp==0?now:stamp,stamp!=0);
            testing=true;
            sampledAt=0;dirty=true;
            lastBench=now;
            return true;
        }
        if(!placing)return super.mouseClicked(e,twice);
        if(e.button()!=InputConstants.MOUSE_BUTTON_LEFT)return false;
        Box b=bounds(draft,sw,sh,gui,POTIONS);
        double x=e.x()*gui,y=e.y()*gui;
        boolean in=x>=b.x() && x<=b.x()+b.w() && y>=b.y() && y<=b.y()+b.h();
        grabX=in?x-b.x():b.w()*.5;grabY=in?y-b.y():b.h()*.5;
        move(x-grabX,y-grabY);
        dragging=true;
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(!placing)return super.mouseDragged(e,dx,dy);
        if(dragging)move(e.x()*gui-grabX,e.y()*gui-grabY);
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(testing && e.button()==InputConstants.MOUSE_BUTTON_LEFT) {
            long stamp=PulseClient.eventTime();
            bench.release(stamp==0?System.nanoTime():stamp,stamp!=0);
            testing=false;
            return true;
        }
        if(!placing)return super.mouseReleased(e);
        if(dragging && e.button()==InputConstants.MOUSE_BUTTON_LEFT)finishPlacement();
        return true;
    }
    private void finishPlacement(){placing=false;rebuildWidgets();}
    @Override public boolean keyPressed(KeyEvent key) {
        if(!placing && tab==4 && hex.isFocused() && key.key()==InputConstants.KEY_RETURN){
            if(picker.complete())setFocused(null);else error=tr("hexError");
            dirty=true;return true;
        }
        if(!placing && tab==3 && (town.isFocused() || sign.isFocused())){
            if(key.key()==InputConstants.KEY_RETURN){
                if(town.isFocused())findCity();
                else {sign.setValue(Settings.validMark(mark));setFocused(null);}
                dirty=true;return true;
            }
        }
        if(!placing)return super.keyPressed(key);
        Box b=bounds(draft,sw,sh,gui,POTIONS);
        switch(key.key()){
            case InputConstants.KEY_ESCAPE -> onClose();
            case InputConstants.KEY_RETURN -> finishPlacement();
            case InputConstants.KEY_LEFT -> move(b.x()-1,b.y());
            case InputConstants.KEY_RIGHT -> move(b.x()+1,b.y());
            case InputConstants.KEY_UP -> move(b.x(),b.y()-1);
            case InputConstants.KEY_DOWN -> move(b.x(),b.y()+1);
            default -> {return super.keyPressed(key);}
        }
        return true;
    }
    @Override public void onClose(){
        if(placing){draft.x=oldX;draft.y=oldY;finishPlacement();}
        else leave();
    }
    @Override public void removed(){layer.close();super.removed();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float dt){
        if(!placing) {
            if(minecraft.level==null) super.extractBackground(g,x,y,dt);
            if(classic())g.fill(0,0,width,height,alpha(BLACK,Math.round((minecraft.level==null?58:86)*openness())));

        }
    }

    private final class Control extends AbstractWidget {
        final String id;
        final Area a;
        Control(String id,Area a) {
            super(left(a.x),top(a.y),left(a.x+a.w)-left(a.x),top(a.y+a.h)-top(a.y),Component.literal(tr(id)));
            this.id=id;this.a=a;
            announce();
        }
        void announce() {
            String state=switch(id) {
                case "puck" -> tr(draft.puck?"on":"off");
                case "boats" -> tr(draft.boatOutline?"on":"off");
                case "glow" -> draft.boatGlow+"%";
                case "thickness" -> draft.boatPixels()+" "+tr("px");
                case "boatLink" -> tr(draft.boatFollowAccent?"on":"off");
                case "targetBoat" -> tr(picker.boat?"on":"off");
                case "targetUi" -> tr(picker.boat?"off":"on");
                case "hue","spectrum" -> "#"+picker.hex;
                case "others" -> tr(draft.showOthers?"on":"off");
                case "currency" -> draft.currency;
                case "symbols" -> draft.marker;
                case "weather" -> tr(draft.weather?"on":"off");
                case "bitcoin" -> tr(draft.bitcoin?"on":"off");
                case "fps" -> tr(draft.fps?"on":"off");
                case "ping" -> tr(draft.ping?"on":"off");
                case "clock" -> tr(draft.clock?"on":"off");
                case "record" -> tr(draft.record?"on":"off");
                case "graph" -> tr(draft.graph?"on":"off");
                case "appearance" -> tr(draft.iosMenu?"ios":"classic");
                case "wallpaper" -> tr(draft.wallpaper?"night":"world");
                case "motion" -> tr(draft.motion?"on":"off");
                case "weakness" -> tr(draft.weakness?"on":"off");
                case "stock" -> tr(draft.stock?"on":"off");

                case "sharing" -> tr(draft.shareCps?"on":"off");

                case "window" -> draft.peak==0?tr("off"):draft.peak+tr("sec");
                case "scale" -> draft.scale+"%";
                case "back" -> draft.background+"%";
                case "corner" -> tr("corner"+(int)(Math.round(draft.x)+2*Math.round(draft.y)));
                default -> "";
            };
            setMessage(Component.literal(tr(id)+" "+state));
        }
        @Override public void onClick(MouseButtonEvent e,boolean twice){choose(this,e,1);}
        @Override protected void onDrag(MouseButtonEvent e,double dx,double dy){
            if(id.equals("scale") || id.equals("back") || id.equals("preview") || id.equals("glow") || id.equals("thickness") || id.equals("spectrum") || id.equals("hue"))choose(this,e,1);
        }
        @Override public boolean keyPressed(KeyEvent e){
            boolean left=e.key()==InputConstants.KEY_LEFT,right=e.key()==InputConstants.KEY_RIGHT;
            if(id.equals("spectrum") && (e.key()==InputConstants.KEY_UP || e.key()==InputConstants.KEY_DOWN)){
                picker.pick(draft,false,false,0,0,0,e.key()==InputConstants.KEY_UP?-1:1);
                syncField();dirty=true;announce();return true;
            }
            if(!e.isSelection() && !(left || right))return false;
            if((left || right) && !List.of("window","scale","back","corner","currency","nextCity","symbols","glow","thickness","hue","spectrum").contains(id))return false;
            playDownSound(minecraft.getSoundManager());choose(this,null,left?-1:1);return true;
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput o){defaultButtonNarrationText(o);}
        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g,int x,int y,float delta){}
    }

}
