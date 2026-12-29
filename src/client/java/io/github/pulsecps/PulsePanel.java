package io.github.pulsecps;

import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PulseScreen.*;
import static io.github.pulsecps.PulseHud.*;

/** A single frosted sheet. Primary controls share the same 4px grid as their hit boxes. */
final class PulsePanel {
    private static final String[] GLYPHS={"mouse","sliders","server","widgets","palette"};
    private static final int HAIR=0x1affffff, TRACK=0x6405080a, ROW=0x12ffffff;
    private final Motion motion=new Motion();
    private String hot="";
    private int sub;
    private double entry,mx,my;
    void pointer(double x,double y){mx=x;my=y;}
    void press(double x,double y){motion.press(x,y);}
    private int accent(Settings s) {
        double r=0,g=0,b=0,sum=0;
        int selected=s.useCustomAccent?ACCENTS.length:s.accent;
        for(int i=0;i<=ACCENTS.length;i++) {
            double w=motion.at("color."+i,i==selected?1:0,175);
            int rgb=i==ACCENTS.length?s.customAccent:ACCENTS[i];
            r+=w*(rgb>>>16&255);g+=w*(rgb>>>8&255);b+=w*(rgb&255);
            sum+=w;
        }
        if(sum<=0)return s.accentArgb();
        return 0xff000000|((int)Math.round(r/sum)<<16)|((int)Math.round(g/sum)<<8)|(int)Math.round(b/sum);
    }
    private boolean over(String name){return hot.equals(name);}
    private double heat(String name){return motion.at("hover."+name,over(name)?1:0,0,145);}
    private int hover(String name,int base,int active){return Motion.tint(base,active,heat(name));}
    boolean moving(){return motion.moving() || easing;}
    private boolean easing;
    private long swapped;
    private int lastTab=-1;
    float reveal(){return (float)entry;}

    void paint(PulseCanvas c,Settings s,int tab,String hover,int part,Area focus,
               Relay.State status,String error,ClickMeter.Reading probe,int[] taps,long last,boolean tested,Input input,StylePicker picker,boolean copied) {
        hot=hover;sub=part;
        motion.begin(System.nanoTime(),s.motion);
        entry=motion.at("open",1,0,220);
        double cursor=motion.at("selected",tab,210);
        c.theme(accent(s));
        if(classic()){
            c.box(0,0,W,H,24,0xb40e1014);
            if(tab!=2)c.rect(464,92,1,312,HAIR);
        }else{
            Crystal.base(c,W,H);
            if(tab<2 || tab>=3){
                c.box(16,79,440,338,21,0x3e010918);
                c.box(472,79,433,338,21,0x36010918);
            }
        }
        c.rect(24,68,W-48,1,HAIR);
        c.rect(24,428,W-48,1,HAIR);
        header(c,s,tab,cursor);
        var transform=c.g.getTransform();
        var composite=c.g.getComposite();
        var clip=c.g.getClip();
        if(lastTab!=tab){swapped=System.nanoTime();lastTab=tab;}
        double shift=s.motion?Math.signum(tab-cursor)*Math.pow(1-Math.clamp((System.nanoTime()-swapped)/205e6,0,1),3):0;
        easing=Math.abs(shift)>.001;
        c.g.clip(new java.awt.geom.Rectangle2D.Double(10,72,W-20,350));
        c.g.translate(16*shift,0);
        c.g.setComposite(java.awt.AlphaComposite.SrcOver.derive((float)(1-.37*Math.min(1,Math.abs(shift)))));
        if(tab<2){
            
            if(tab==0)meter(c,s,probe,taps,last,tested);else layout(c,s);
            preview(c,s,tab==0 && tested ? probe : SAMPLE);
        }else if(tab==3)widgets(c,s,input);
        else if(tab==4)style(c,s,picker,copied);
        else server(c,s,status);
        c.g.setTransform(transform);c.g.setComposite(composite);c.g.setClip(clip);
        footer(c,s,error,tab==4 && picker.boat);
        if(focus!=null)c.border(focus.x(),focus.y(),focus.w(),focus.h(),10,c.accent);
    }
    private void header(PulseCanvas c,Settings s,int tab,double cursor) {
        if(!classic()){
            c.box(TAB_START,11,TAB_STEP*5,46,23,Crystal.WELL);
            Crystal.choice(c,TAB_START+3+TAB_STEP*cursor,14,TAB_STEP-6,40);
        }
        c.icon("pulse",42,34,30,c.accent);
        c.text("NotPulse",66,34,22,BOLD,FG);
        for(int i=0;i<GLYPHS.length;i++) {
            int x=TAB_START+TAB_STEP*i;
            double active=motion.at("tab"+i,tab==i?1:0,180);
            int color=Motion.tint(hover("tab"+i,SUB,FG),c.accent,active);
            c.box(x+3,15,TAB_STEP-6,38,classic()?10:19,hover("tab"+i,0x00ffffff,ROW));
            String label=tr("tab"+i);
            double origin=x+TAB_STEP*.5-(width(label,15,SEMI)+24)*.5;
            c.icon(GLYPHS[i],origin+8,34,16+2*heat("tab"+i),color);
            c.text(label,origin+24,34,15,SEMI,color);
        }

        if(classic())c.box(TAB_START+12+TAB_STEP*cursor,66,TAB_STEP-24,3,1.5,c.accent);
        c.fitRight(tr("others"),748,34,78,14,SEMI,hover("others",SUB,FG));
        toggle(c,"others",756,34,s.showOthers);
        Crystal.appearance(c,833,34,heat("appearance"),s.iosMenu);
        if(classic()){
            c.box(864,16,36,36,8,hover("close",0x00ffffff,ROW));
        }else{
            c.dot(882,34,18,hover("close",0x15ffffff,0x55ff776e));
        }
        c.icon("close",882,34,20,hover("close",SUB,FG));
    }
    private void toggle(PulseCanvas c,String id,int x,int y,boolean on) {
        double f=motion.at("toggle."+id,on?1:0,180);
        if(classic()){
            c.box(x,y-11,40,22,11,Motion.tint(0xff565e65,c.raw,f));
            c.dot(x+11+18*f,y,8,Motion.tint(WHITE,foreground(c.raw),f));
            c.border(x-2,y-13,44,26,13,hover(id,0x00ffffff,alpha(WHITE,92)));
        }else{
            Crystal.toggle(c,x-1,y,f,heat(id),true);
        }
    }
    private void label(PulseCanvas c,String id,int y) {
        c.box(24,y-30,424,60,8,hover(id,0x00ffffff,ROW));
        c.text(tr(id),36,y-10,16,SEMI,FG);
        c.fit(tr(id+".tip"),36,y+12,312,14,MEDIUM,SUB);
    }
    private void meter(PulseCanvas c,Settings s,ClickMeter.Reading probe,int[] taps,long last,boolean tested){
        c.text(tr("clicks"),36,100,18,SEMI,FG);
        c.box(24,122,424,60,8,hover("window",0x00ffffff,ROW));
        c.text(tr("window"),36,142,16,SEMI,FG);
        c.fit(tr("window.tip"),36,164,204,14,MEDIUM,SUB);
        if(classic()){
            c.box(248,132,192,40,10,TRACK);
        }else{
            c.box(248,132,192,40,20,TRACK);
        }
        double selected=motion.at("window",s.peak==5?0:s.peak==10?1:2,170);
        if(classic()){
            c.box(251+64*selected,135,58,34,8,0x38ffffff);
        }else{
            Crystal.choice(c,251+64*selected,135,58,34);
        }
        for(int i=0;i<3;i++){
            int x=248+64*i;
            boolean active=PERIODS[i]==s.peak;
            if(classic()){
                if(!active && over("window") && sub==i)c.box(x+3,135,58,34,8,ROW);
            }else{
                if(!active && over("window") && sub==i)c.box(x+3,135,58,34,17,ROW);
            }
            c.center(i==2?tr("off"):PERIODS[i]+tr("sec"),x+32,152,14,SEMI,active?FG:SUB);
        }
        c.rect(36,184,400,1,HAIR);
        label(c,"weakness",216);toggle(c,"weakness",396,216,s.weakness);
        c.rect(36,248,400,1,HAIR);
        label(c,"stock",280);toggle(c,"stock",396,280,s.stock);
        if(classic()){
            c.box(24,328,424,76,12,TRACK);
            c.border(24,328,424,76,12,hover("bench",HAIR,c.accent));
        }else{
            c.box(24,328,424,76,16,TRACK);
            c.border(24,328,424,76,16,hover("bench",HAIR,c.accent));
        }
        boolean flag=probe.regular();
        c.icon("mouse",48,352,16,flag?AMBER:c.accent);
        c.text(tr("test"),64,352,15,SEMI,FG);
        c.fit(tr(flag?"flag":tested?"testing":"test.tip"),40,380,236,14,MEDIUM,flag?AMBER:SUB);
        c.right(probe.cps()+" CPS"+(flag?" "+c.mark(s.marker):""),428,352,16,SEMI,flag?AMBER:FG);
        int max=1;
        for(int count:taps)max=Math.max(max,count);
        int slot=(int)((last/100_000_000L)%taps.length);
        for(int i=0;i<taps.length;i++){
            int n=taps[(slot+1+i)%taps.length];
            double height=motion.at("bar"+i,n==0?2:4+16d*n/max,92);
            c.box(292+i*5,390-height,3,height,1.5,n==0?0x4cffffff:flag?AMBER:c.accent);
        }
    }
    private void slider(PulseCanvas c,String id,int y,int value,int min,int max) {
        c.text(tr(id),36,y,16,SEMI,FG);
        c.right(value+"%",436,y,15,SEMI,c.accent);
        double length=(value-min)*400d/(max-min);
        c.box(36,y+22,400,4,2,0x33ffffff);
        if(length>0)c.box(36,y+22,length,4,2,c.accent);
        c.dot(36+length,y+24,7+heat(id)*2,FG);
    }
    private void layout(PulseCanvas c,Settings s){
        c.text(tr("appearance"),36,100,18,SEMI,FG);
        slider(c,"scale",140,s.scale,75,150);
        slider(c,"back",204,s.background,0,100);
        c.rect(36,248,400,1,HAIR);
        c.text(tr("corner"),36,270,16,SEMI,FG);
        boolean free=s.x!=0 && s.x!=1 || s.y!=0 && s.y!=1;
        int choice=(int)(s.x+s.y*2);
        c.text(tr(free?"free":"corner"+choice),36,292,14,MEDIUM,SUB);
        for(int i=0;i<4;i++){
            int x=272+i*42;
            boolean active=!free && i==choice;
            c.box(x,264,38,32,8,active?alpha(c.accent,36):over("corner") && sub==i?ROW:TRACK);
            int color=active?c.accent:SUB;
            c.border(x+9,273,20,14,3,color);
            c.box(x+(i%2==0?12:19),i<2?276:281,7,3,1,color);
        }
        c.rect(36,320,400,1,HAIR);
        label(c,"motion",362);
        toggle(c,"motion",396,362,s.motion);
    }
    static double previewScale(Settings s){return Math.min(Math.min(1.70,1.26*s.scale/100d),Math.min(184d,144d*s.scale/100d+40)/baseHeight(s,POTIONS));}
    private void preview(PulseCanvas c,Settings s,ClickMeter.Reading reading){
        c.text(tr("preview"),480,100,18,SEMI,FG);
        String toggle=PulseClient.toggle.getTranslatedKeyMessage().getString();
        String prefs=PulseClient.configure.getTranslatedKeyMessage().getString();
        c.fitRight(tr("others")+"  "+toggle+"     "+tr("config")+"  "+prefs,896,100,252,13,MEDIUM,SUB);
        Vista.draw(c,480,124,416,224);
        c.border(480,124,416,224,12,hover("preview",HAIR,c.accent));
        c.rect(680,235,16,2,0xafffffff);
        c.rect(687,228,2,16,0xafffffff);
        double f=previewScale(s);
        int w=baseWidth(s),h=baseHeight(s,POTIONS);
        var transform=c.g.getTransform();
        double xPos=motion.at("preview.x",s.x,over("preview")?40:205);
        double yPos=motion.at("preview.y",s.y,over("preview")?40:205);
        c.g.translate(496+xPos*(384-f*w),140+yPos*(192-f*h));
        c.g.scale(f,f);
        PulseHud.paint(c,s,reading,POTIONS,false);
        c.g.setTransform(transform);
        if(classic()){
            c.box(480,364,416,40,10,hover("move",alpha(WHITE,19),alpha(WHITE,42)));
            c.border(480,364,416,40,10,HAIR);
        }else{
            Crystal.button(c,480,364,416,40,WHITE,false,true,heat("move"),motion.pressure(480,364,416,40),mx,my);
        }
        double x=688-(width(tr("move"),15,SEMI)+24)/2;
        c.icon("move",x+8,384,16,FG);
        c.text(tr("move"),x+24,384,15,SEMI,FG);
    }
    private void field(PulseCanvas c,String text,int x,int y,int w,int cursor,String hint){
        c.box(x,y,w,40,9,TRACK);c.border(x,y,w,40,9,cursor>=0?c.accent:HAIR);
        var clip=c.g.getClip();
        c.g.clip(new java.awt.geom.Rectangle2D.Double(x+10,y,w-20,40));
        double caret=cursor<0?0:width(text.substring(0,Math.min(text.length(),cursor)),15,MEDIUM);
        double left=x+12-Math.max(0,caret-w+26);
        c.text(text.isEmpty()?hint:text,left,y+20,15,MEDIUM,text.isEmpty()?SUB:FG);
        if(cursor>=0)c.rect(left+caret,y+11,1.5,18,c.accent);
        c.g.setClip(clip);
    }
    private void widgets(PulseCanvas c,Settings s,Input f){
        
        c.text(tr("weather"),28,106,17,SEMI,FG);
        toggle(c,"weather",396,106,s.weather);
        field(c,f.city(),28,134,296,f.cityCursor(),tr("city"));
        c.box(332,134,112,40,9,hover("find",alpha(c.accent,40),alpha(c.accent,68)));
        c.center(tr("find"),388,154,15,SEMI,c.accent);
        c.fit(f.detail(),29,192,316,13,MEDIUM,SUB);
        if(f.more())c.right(tr("nextCity"),440,192,13,SEMI,c.accent);
        c.rect(28,209,408,1,HAIR);
        c.text(tr("bitcoin"),28,234,17,SEMI,FG);
        toggle(c,"bitcoin",396,234,s.bitcoin);
        if(classic()){
            c.box(28,260,416,38,10,TRACK);
        }else{
            c.box(28,260,416,38,19,TRACK);
        }
        double slot=416d/3;
        if(classic()){
            c.box(31+slot*motion.at("currency",java.util.List.of(MONEY).indexOf(s.currency),180),263,slot-6,32,8,0x33ffffff);
        }else{
            Crystal.choice(c,31+slot*motion.at("currency",java.util.List.of(MONEY).indexOf(s.currency),180),263,slot-6,32);
        }
        for(int i=0;i<3;i++)c.center(MONEY[i],28+slot*(i+.5),279,14,SEMI,s.currency.equals(MONEY[i])?FG:SUB);
        c.rect(28,315,408,1,HAIR);
        c.text(tr("marker"),28,337,16,SEMI,FG);
        field(c,f.mark(),28,358,112,f.markCursor(),"!");
        for(int i=0;i<SIGNS.length;i++){
            double x=152+292d/SIGNS.length*i;
            boolean active=SIGNS[i].equals(s.marker);
            c.box(x+2,358,54,40,9,active?alpha(AMBER,44):TRACK);
            c.center(SIGNS[i],x+29,378,17,BOLD,active?AMBER:SOFT);
        }
        c.text(tr("more"),488,106,17,SEMI,FG);
        boolean[] enabled={s.fps,s.ping,s.clock,s.record,s.graph};
        for(int i=0;i<EXTRAS.length;i++){
            String id=EXTRAS[i];int y=152+i*56;
            c.box(480,y-26,416,52,9,hover(id,0x00ffffff,ROW));
            c.text(tr(id),492,y-9,15,SEMI,FG);
            c.fit(tr(id+".tip"),492,y+11,318,13,MEDIUM,SUB);
            toggle(c,id,848,y,enabled[i]);
            if(i<4)c.rect(492,y+28,392,1,HAIR);
        }
    }

    private void style(PulseCanvas c,Settings s,StylePicker picker,boolean copied){
        
        if(classic()){
            c.box(36,88,400,40,11,TRACK);
        }else{
            c.box(36,88,400,40,20,TRACK);
        }
        double slide=motion.at("colorTarget",picker.boat?1:0,175);
        if(classic()){
            c.box(39+200*slide,91,194,34,9,0x33ffffff);
        }else{
            Crystal.choice(c,39+200*slide,91,194,34);
        }
        for(int i=0;i<2;i++){
            int x=36+i*200;
            String id=i==0?"targetUi":"targetBoat";
            String title=tr(id);
            double center=x+100, origin=center-(width(title,15,SEMI)+24)*.5;
            c.box(x+3,91,194,34,9,hover(id,0x00ffffff,ROW));
            c.dot(origin+7,108,7.5,0x90ffffff);
            c.dot(origin+7,108,6.5,i==0?s.accentArgb():s.boatArgb());
            c.text(title,origin+24,108,15,SEMI,picker.boat==(i==1)?FG:SUB);
        }
        picker.paint(c,s);
        c.box(286,364,150,40,10,hover("copyHex",alpha(c.accent,30),alpha(c.accent,60)));
        c.center(tr(copied?"copied":"copyHex"),361,384,15,SEMI,c.accent);
        c.box(480,82,416,48,10,hover("boats",0x00ffffff,ROW));
        c.text(tr("boats"),492,106,18,SEMI,FG);
        String bind=Phl.label(PulseClient.toggleBoats);
        double label=Math.min(110,width(bind,14,SEMI));
        c.icon("keyboard",808-label,106,18,SUB);
        c.fitRight(bind,828,106,110,14,SEMI,FG);
        toggle(c,"boats",844,106,s.boatOutline);
        StylePicker.preview(c,s);
        c.box(480,296,209,48,10,hover("puck",0x00ffffff,ROW));
        c.fit(tr("puck"),492,320,137,15,SEMI,FG);
        toggle(c,"puck",637,320,s.puck);
        c.box(694,296,202,48,10,hover("boatLink",0x00ffffff,ROW));
        c.fit(tr("boatLink"),705,320,130,15,SEMI,FG);
        toggle(c,"boatLink",844,320,s.boatFollowAccent);
        c.rect(688,354,1,48,HAIR);
        String pixels=s.boatPixels()+" "+tr("px");
        boatSlider(c,"thickness",492,pixels,(s.boatWidth-Settings.BOAT_MIN)/(double)(Settings.BOAT_MAX-Settings.BOAT_MIN));
        boatSlider(c,"glow",707,s.boatGlow+"%",s.boatGlow/100.);
    }
    private void boatSlider(PulseCanvas c,String id,int x,String label,double fraction){
        c.text(tr(id),x,364,16,SEMI,FG);
        c.right(label,x+177,364,15,SEMI,c.accent);
        double length=177*fraction;
        c.box(x,386,177,4,2,0x33ffffff);
        if(length>0)c.box(x,386,length,4,2,c.accent);
        c.dot(x+length,388,7+heat(id)*2,FG);
    }
    private void server(PulseCanvas c,Settings s,Relay.State status){
        c.text(tr("url"),28,100,18,SEMI,FG);
        String value=tr("state."+status.name());
        var link=PulseClient.relay;
        boolean failed=status==Relay.State.ERROR;
        if(failed)value=tr("issue."+link.problem())+(link.statusCode()==0?"":"  ·  HTTP "+link.statusCode());
        if(status==Relay.State.ONLINE)value+="  /  "+net.minecraft.client.resources.language.I18n.get("pulse.period",link.intervalMs());
        c.fitRight(!s.shareCps?tr("off"):value,892,100,590,15,SEMI,failed?CORAL:c.accent);
        c.box(28,128,864,48,10,TRACK);
        c.icon("lock",54,152,17,c.accent);
        c.text(Relay.SERVICE,76,152,16,SEMI,FG);
        if(failed) {
            c.right(tr("reconnect"),726,152,14,MEDIUM,SUB);
            c.box(744,134,140,36,9,hover("retry",0x20ffffff,0x38ffffff));
            c.center(tr("retry"),814,152,14,SEMI,c.accent);
        } else c.right(tr("pinned"),872,152,14,MEDIUM,SUB);
        c.box(28,186,864,62,10,hover("sharing",0x09ffffff,ROW));
        c.text(tr("sharing"),44,205,16,SEMI,FG);
        c.fit(tr("sharing.tip"),44,229,724,13,MEDIUM,SUB);
        toggle(c,"sharing",830,206,s.shareCps);
        c.icon("lock",36,274,16,SUB);c.text(tr("privacy"),56,274,16,SEMI,FG);
        for(int i=0;i<4;i++)c.fit(tr("data"+(i+1)),28,309+i*24,860,15,MEDIUM,SUB);
    }
    private void footer(PulseCanvas c,Settings s,String error,boolean boat) {
        int customColor=boat?(s.boatColor==0?s.accentArgb():s.boatColor):s.customAccent;
        for(int i=0;i<=ACCENTS.length;i++){
            int x=35+i*30;
            boolean custom=i==ACCENTS.length;
            int rgb=custom?customColor:ACCENTS[i];
            if(custom)c.dot(x,466,12,0x88ffffff);
            c.dot(x,466,9+heat("color"+i)*2,rgb);
            boolean selected=boat
                    ? !s.boatFollowAccent && (custom?s.boatPreset<0:s.boatPreset==i)
                    : (custom?s.useCustomAccent:!s.useCustomAccent && i==s.accent);
            double active=motion.at("swatch"+i,selected?1:0,175);
            if(active>.01)c.icon("check",x,466,14*active,foreground(rgb));
            else if(custom)c.icon("palette",x,466,14,foreground(rgb));
        }
        if(classic()){
            c.rect(240,456,1,20,HAIR);
            c.box(256,444,144,44,10,hover("reset",0x00ffffff,ROW));
            c.icon("reset",276,466,16,SUB);
            c.text(tr("reset"),296,466,15,SEMI,hover("reset",SUB,FG));
            if(!error.isEmpty())c.fit(error,404,466,224,14,SEMI,CORAL);
            else if(!ReplayBridge.active()){
                c.box(416,445,158,42,11,hover("league",alpha(c.accent,26),alpha(c.accent,60)));
                c.center(tr("league")+"   →",495,466,16,BOLD,c.accent);
            }
        }else{
            c.rect(235,456,1,20,HAIR);
            c.box(246,444,111,44,21,hover("reset",0x00ffffff,ROW));
            c.icon("reset",260,466,16,SUB);
            c.fit(tr("reset"),276,466,76,15,SEMI,hover("reset",SUB,FG));
            if(!error.isEmpty())c.fit(error,366,466,258,14,SEMI,CORAL);
            else {
                if(!ReplayBridge.active()){
                    Crystal.button(c,361,444,125,44,c.accent,false,false,heat("league"),motion.pressure(361,444,125,44),mx,my);
                    c.center(tr("league"),415,466,15,BOLD,c.accent);
                    c.icon("arrow",465+heat("league")*2,466,14,c.accent);
                }
                Crystal.button(c,494,444,130,44,WHITE,false,true,heat("wallpaper"),motion.pressure(494,444,130,44),mx,my);
                c.icon(s.wallpaper?"moon":"sun",515,466,18,s.wallpaper?c.accent:FG);
                c.fit(tr("wallpaper"),533,466,83,15,SEMI,FG);
            }
        }
        if(classic()){
            c.box(632,444,112,44,10,hover("cancel",0x00ffffff,ROW));
        }else{
            c.box(632,444,112,44,20,hover("cancel",0x00ffffff,ROW));
        }
        c.center(tr("cancel"),688,466,15,SEMI,over("cancel")?FG:SUB);
        if(classic()){
            c.box(760,444,136,44,10,c.raw);
            c.border(760,444,136,44,10,HAIR);
            c.box(760,444,136,44,10,hover("save",0x00ffffff,alpha(WHITE,48)));
        }else{
            Crystal.button(c,760,444,136,44,c.raw,true,false,heat("save"),motion.pressure(760,444,136,44),mx,my);
        }
        c.center(tr("save"),828,466,15,SEMI,foreground(c.raw));
    }
}
