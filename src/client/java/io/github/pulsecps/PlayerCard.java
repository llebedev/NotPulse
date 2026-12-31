package io.github.pulsecps;

import static io.github.pulsecps.CardRating.*;
import java.awt.GradientPaint;
import java.awt.LinearGradientPaint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;

/** Trading card at 278 x 414 logical pixels. The portrait uses the game's own skin cache. */
final class PlayerCard {
    static final int X=239,Y=94;
    private static final Shape CUT=outline();
    private static Shape outline(){
        var p=new Path2D.Double();
        p.moveTo(139,1);p.quadTo(205,1,244,20);p.quadTo(248,47,277,51);
        p.lineTo(277,353);p.curveTo(277,387,199,378,139,413);
        p.curveTo(79,378,1,387,1,353);p.lineTo(1,51);
        p.quadTo(30,47,34,20);p.quadTo(73,1,139,1);p.closePath();
        return p;
    }
    static void legend(PulseCanvas c,Profile p){
        Series[] items={Series.BRONZE,Series.SILVER,Series.GOLD,Series.ELITE};
        String[] range={"50–69","70–79","80–93","94–99"};
        for(int i=0;i<items.length;i++){
            int x=244+i*185;
            Series tier=items[i];
            boolean current=p!=null && tier==series(p.overall());
            var tf=c.g.getTransform();
            c.g.translate(x,547);c.g.scale(.047,.042);
            c.ink(tier.text);c.g.fill(CUT);
            c.g.setTransform(tf);
            c.text(tier.title,x+23,555,15,SEMI,tier.text);
            c.fitRight(range[i],x+151,555,58,14,current?BOLD:MEDIUM,current?FG:SUB);
            if(current)c.box(x,573,152,2,1,tier.text);
        }
    }
    private static void foil(PulseCanvas c,Series s,double shine){
        var g=c.g;
        int rim=s==Series.ELITE?0xffffdf93:s.light;
        g.setPaint(new LinearGradientPaint(18,45,279,378,
            new float[]{0,.25f,.46f,.58f,.77f,1},new java.awt.Color[]{
            color(s.light),color(s.mid),color(s.dark),color(s.mid),color(s.light),color(s.mid)}));
        g.fill(CUT);
        // Engraved sweep behind the sweater.
        for(int i=0;i<7;i++){
            int y=164+i*14;
            var arc=new Path2D.Double();
            arc.moveTo(-8,y);arc.curveTo(90,y-59,136,y+10,302,y-176);
            c.pen(i==1 || i==4?11:2,alpha(i%2==0?rim:s.dark,i==1?112:172));
            g.draw(arc);
        }
        for(int j=0;j<13;j++)for(int i=0;i<7;i++){
            int x=213+i*11+(j%2)*5,y=42+j*13;
            c.dot(x,y,(i+2)*.24,alpha(s.ink,54));
        }
        g.setPaint(new GradientPaint(0,75,color(s==Series.ELITE?s.dark:s.light),142,121,color(alpha(s.mid,0))));
        g.fillRect(0,0,278,215);
        // A single metallic highlight follows the pointer, without changing text contrast.
        if(shine>0){
            float x=(float)shine;
            g.setPaint(new GradientPaint(x,90,color(0x43ffffff),x+45,113,color(0x00ffffff),true));
            g.fillRect(0,0,278,210);
        }
        g.setPaint(new GradientPaint(0,228,color(s==Series.ELITE?s.mid:s.light),288,331,color(s==Series.ELITE?s.dark:s.mid)));
        g.fillRect(0,210,278,208);
        c.rect(0,209,278,1,s.dark);c.rect(0,210,278,2,rim);
        c.pen(6,alpha(s.dark,210));g.draw(CUT);
        c.pen(3,rim);g.draw(CUT);
        c.pen(1,s.dark);g.draw(CUT);
        var inset=AffineTransform.getTranslateInstance(5,5);inset.scale(268./278,403./414);
        c.pen(1,alpha(s.ink,100));g.draw(inset.createTransformedShape(CUT));
    }
    private static void jersey(PulseCanvas c,Series s){
        var g=c.g;
        int trim=s==Series.ELITE?0xffefcd89:s.mid;
        var body=new Path2D.Double();
        body.moveTo(78,209);body.lineTo(86,160);body.quadTo(88,151,108,148);
        body.lineTo(146,139);body.lineTo(201,139);body.lineTo(249,152);
        body.quadTo(264,156,268,174);body.lineTo(279,209);body.closePath();
        var clip=g.getClip();g.clip(body);
        g.setPaint(new GradientPaint(95,143,color(0xff111e30),228,238,color(0xff33455d)));
        g.fill(body);
        c.pen(10,trim);g.draw(body);
        c.rect(75,197,205,12,0xff172335);
        c.pen(4,0xfff6f7ed);
        g.drawLine(87,169,123,155);g.drawLine(223,155,268,171);
        for(int i:new int[]{-1,1}){
            int x=i<0?83:238;
            c.rect(x,183,35,5,trim);c.rect(x,191,35,2,0xffefece3);
            c.pen(2,0x64030611);g.drawLine(178+i*55,159,178+i*61,211);
        }
        c.pen(11,trim);g.drawPolyline(new int[]{138,169,207},new int[]{139,168,139},3);
        c.pen(4,0xfff2f1e7);g.drawPolyline(new int[]{138,169,207},new int[]{139,168,139},3);
        c.icon("pulse",170,193,29,trim);
        g.setClip(clip);
    }
    private static void lettering(PulseCanvas c,String text,int x,int y,int size,int limit,int ink){
        var save=c.g.getTransform();
        double width=rawWidth(text,size,BOLD);
        c.g.translate(x,y);
        c.g.scale(Math.min(.83,limit/Math.max(1,width)),1);
        c.rawText(text,-width/2,0,size,BOLD,ink);
        c.g.setTransform(save);
    }
    static void draw(PulseCanvas c,Profile p,double shine){
        var s=series(p.overall());var stats=p.stats();var h=p.career();
        var tf=c.g.getTransform();c.g.translate(X,Y);
        var clip=c.g.getClip();
        for(int i=9;i>0;i-=2){
            c.pen(i*2,0x0d000611);
            c.g.draw(AffineTransform.getTranslateInstance(0,3).createTransformedShape(CUT));
        }
        c.g.clip(CUT);
        foil(c,s,shine);
        jersey(c,s);
        lettering(c,p.overall()==0?"—":""+p.overall(),58,72,61,75,s.ink);
        c.center("OVR",59,113,15,BOLD,s.ink);
        c.rect(36,129,46,1,alpha(s.ink,133));
        c.icon("pulse",59,153,29,s.ink);
        c.center("PHL",59,180,16,BOLD,s.ink);
        lettering(c,p.name(),139,235,32,237,s.ink);
        c.rect(28,259,222,1,alpha(s.ink,125));
        c.rect(138,270,1,79,alpha(s.ink,100));
        boolean goalie=stats!=null && stats.position()==2;
        String[] titles=goalie?new String[]{"Голы","Передачи","Игры","КН","Отбито","Пропущено"}:
            new String[]{"Голы","Передачи","Игры","Победы","MVP","Похвалы"};
        String[] values={stats==null?"—":""+stats.goals(),stats==null?"—":""+stats.assists(),h==null?"—":""+h.games(),
            goalie?stats.coefficient():""+(h==null?p.wins():h.wins()),goalie?""+stats.saves():h==null?"—":""+h.mvp(),
            goalie?""+stats.conceded():""+p.praised()};
        for(int i=0;i<6;i++){
            int x=i<3?17:145,y=280+i%3*29;
            c.fit(titles[i],x+4,y,77,15,SEMI,s.ink);
            c.fitRight(values[i],x+114,y,32,19,BOLD,s.ink);
        }
        c.rect(44,359,190,1,alpha(s.ink,125));
        lettering(c,LeagueText.show(s.title).toUpperCase(java.util.Locale.ROOT),139,375,17,112,s.ink);
        c.g.setClip(clip);c.g.setTransform(tf);
    }

    static void miniature(PulseCanvas c,LinePlayer player,int x,double y,double hover){
        var tier=series(player.overall());
        var tf=c.g.getTransform();var clip=c.g.getClip();
        c.g.translate(x,y);c.g.scale(TeamCompare.SCALE,TeamCompare.SCALE);
        c.g.clip(CUT);
        foil(c,tier,hover>0?hover*235:0);
        jersey(c,tier);
        lettering(c,player.overall()==0?"—":""+player.overall(),56,94,69,87,tier.ink);
        lettering(c,"OVR",56,151,35,85,tier.ink);
        String name=player.name();
        if(name.length()>11)name=name.substring(0,10)+"…";
        lettering(c,name,139,256,43,246,tier.ink);
        c.rect(27,293,224,2,alpha(tier.ink,103));
        String role=player.position()<0?"Без роли":Rankings.ROLES[player.position()];
        lettering(c,LeagueText.show(role),139,333,36,221,tier.ink);
        c.g.setTransform(tf);c.g.setClip(clip);
    }

    private static void face(GuiGraphicsExtractor g,Identifier skin,int u,int v,int w,int h,int tint){
        g.blit(RenderPipelines.GUI_TEXTURED,skin,0,0,u,v,w,h,8,8,64,64,tint);
        g.blit(RenderPipelines.GUI_TEXTURED,skin,0,0,u+32,v,w,h,8,8,64,64,tint);
    }
    static void portrait(GuiGraphicsExtractor g,String name){
        var mc=Minecraft.getInstance();
        var conn=mc.getConnection();
        var player=conn==null?null:conn.getPlayerInfo(name);
        var skin=player==null?DefaultPlayerSkin.get(UUID.nameUUIDFromBytes(("OfflinePlayer:"+name).getBytes(java.nio.charset.StandardCharsets.UTF_8))):player.getSkin();
        var texture=skin.body().texturePath();
        var pose=g.pose();
        pose.pushMatrix();
        pose.translate(X+104,Y+51);
        // Oblique projection. The three faces share their corner positions exactly.
        pose.pushMatrix();pose.translate(0,-1);
        pose.mul(new org.joml.Matrix3x2f(1,0,-31f/17,1,31,-16));
        face(g,texture,8,0,106,17,0xffeeeeee);
        pose.popMatrix();
        pose.pushMatrix();pose.translate(105,0);
        pose.mul(new org.joml.Matrix3x2f(1,-.5f,0,1,0,0));
        face(g,texture,16,8,32,106,0xffaeb9ca);
        pose.popMatrix();
        face(g,texture,8,8,106,106,0xffffffff);
        pose.popMatrix();
    }
}
