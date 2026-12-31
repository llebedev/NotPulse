package io.github.pulsecps;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import static io.github.pulsecps.PhlApi.*;

/** Decals are drawn once per design. A signature has no edition badge. */
final class StickerArt {
    static final int[] INKS={0xffc7deef,0xff55c1ff,0xffed86ff,0xffffce62};
    private static final LinkedHashMap<String,BufferedImage> art=new LinkedHashMap<>(96,.75f,true);
    private static final String script=script();
    private static String script(){
        for(String name:new String[]{"Segoe Script","Brush Script MT","URW Chancery L","Comic Sans MS"}){
            if(!new Font(name,Font.BOLD,22).getFamily().equalsIgnoreCase("Dialog"))return name;
        }
        return Font.SERIF;
    }
    static BufferedImage sticker(Drop d){
        if(d.id()<0)return legacy(-d.id());
        if(d.hash()!=null){
            var original=TeamMedia.custom(d.hash());
            if(original==null)return null;
            var key="png/"+d.hash();var prior=art.get(key);
            if(prior!=null)return prior;
            int r=0,b=0,l=original.getWidth(),t=original.getHeight();
            for(int y=0;y<original.getHeight();y++)for(int x=0;x<original.getWidth();x++)
                if((original.getRGB(x,y)>>>24)>12){l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);}
            if(l>r || t>b){l=t=0;r=original.getWidth()-1;b=original.getHeight()-1;}
            var copy=new BufferedImage(r-l+1,b-t+1,BufferedImage.TYPE_INT_ARGB);
            var g=copy.createGraphics();g.drawImage(original,-l,-t,null);g.dispose();
            if(art.size()>=80)art.pollFirstEntry();
            art.put(key,copy);return copy;
        }
        return draw(d.name(),d.season(),d.rarity());
    }
    static BufferedImage onStick(Drop item,int zone){
        if(zone==0 || item.id()<0 || item.hash()!=null)return sticker(item);
        // Keep the autograph large on narrow shafts by putting the edition beside it.
        String key="rail/"+item.name()+"/"+item.season()+"/"+item.rarity();
        if(art.containsKey(key))return art.get(key);
        Color ink=new Color(INKS[item.rarity()]);
        var img=new BufferedImage(696,162,BufferedImage.TYPE_INT_ARGB);
        var g=img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        int[] xs={24,69,681,632},ys={134,26,26,134};
        var plate=new Polygon(xs,ys,4);
        trace(g,plate,13,new Color(0x060b14));trace(g,plate,6,ink);
        g.setPaint(new GradientPaint(0,0,new Color(0x30374a),20,136,new Color(0x080e17)));g.fill(plate);
        for(int x:new int[]{489,505}){g.setColor(ink);g.fillPolygon(new int[]{x,x+45,x+55,x+10},ys,4);}
        g.setColor(ink);g.fill(letters(g,item.name(),273,80,386,76));
        g.setColor(ink);g.setFont(PulseCanvas.font(38,PulseCanvas.BOLD));g.drawString("PHL",561,79);
        String tag=item.season().toUpperCase(java.util.Locale.ROOT);
        g.setFont(PulseCanvas.font(22,PulseCanvas.BOLD));
        g.translate(551,109);g.scale(Math.min(1,88./g.getFontMetrics().stringWidth(tag)),1);
        g.drawString(tag,0,0);g.dispose();
        if(art.size()>=80)art.pollFirstEntry();art.put(key,img);return img;
    }
    static Finish placement(Drop item,java.util.List<Finish> layers){
        // Prefer an unused part of the stick, then a free spot along the shaft.
        int[][] spots={{0,0},{1,-76},{2,0},{1,76},{1,0}};
        int[] best=spots[0];int high=-1;
        for(var spot:spots){
            int room=201;
            for(var layer:layers)if(layer.zone()==spot[0])room=Math.min(room,Math.abs(spot[1]-layer.x()));
            if(room>high){high=room;best=spot;}
        }
        return new Finish(item,null,best[1],0,best[0]==0?94:best[0]==2?86:74,0,best[0],0);
    }
    static Drop stock(int id){
        return new Drop(-id,"sticker",new String[]{"","Разряд","Пламя","Звезда"}[id],"PHL",null,0,0,0,0,0,0,null,null);
    }
    static Style moved(Style style,int id){
        var f=style.finish();
        if(id<=0 || f==null || f.size()==0 || f.sticker()!=null)return style;
        return new Style(style.shaft(),style.tape(),style.holo(),style.tracking(),style.goals(),style.author(),
                style.signature(),new Finish(stock(id),f.paint(),f.x(),f.y(),f.size(),f.angle(),f.zone(),f.face()),style.drawing(),style.mural(),style.pixels(),style.wrap());
    }
    private static BufferedImage legacy(int id){
        String key="legacy"+id;
        if(art.containsKey(key))return art.get(key);
        var im=new BufferedImage(288,192,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=im.createGraphics();
        try(var stream=StickerArt.class.getResourceAsStream("/assets/pulsecps/models/item/phl/decal_"+id+".json")){
            var doc=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8));
            var elements=doc.getAsJsonObject().getAsJsonArray("elements");
            for(int i=8;i<elements.size();i++){
                var el=elements.get(i).getAsJsonObject();
                var a=el.getAsJsonArray("from");var b=el.getAsJsonArray("to");
                var uv=el.getAsJsonObject("faces").getAsJsonObject("east").getAsJsonArray("uv");
                int rgb=PixelPreview.enamel[uv.get(0).getAsInt()*32+512*uv.get(1).getAsInt()*32];
                g.setColor(new Color(rgb));
                g.fillRect(Math.round((a.get(2).getAsFloat()-5)*96),Math.round((2-b.get(1).getAsFloat())*96),
                        Math.round((b.get(2).getAsFloat()-a.get(2).getAsFloat())*96)+1,
                        Math.round((b.get(1).getAsFloat()-a.get(1).getAsFloat())*96)+1);
            }
        }catch(Exception e){return null;}finally{g.dispose();}
        art.put(key,im);return im;
    }
    static BufferedImage drawExample(String name,String season){return draw(name,season,3);}
    static float inkWidth(BufferedImage ink,boolean tracking){
        return Math.min(tracking?2.58f:4.94f,.76f*ink.getWidth()/ink.getHeight());
    }
    static BufferedImage signature(String nick,String drawing){
        if(drawing!=null){
            String key="ink/"+drawing;
            var img=art.get(key);
            if(img!=null)return img;
            try{
                img=PixelArt.encoded(drawing)?PixelArt.decode(drawing,true).image(PixelArt.SIGN,12):PenTrace.decode(drawing).texture();
                if(art.size()>=80)art.pollFirstEntry();
                art.put(key,img);return img;
            }catch(IllegalArgumentException ignored){}
        }
        return draw(nick,"",3);
    }
    private static void trace(Graphics2D g,Shape path,float width,Color color){
        g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(color);g.draw(path);
    }
    private static Shape letters(Graphics2D g,String name,int x,int y,int width,int height){
        var glyph=PulseCanvas.font(110,PulseCanvas.BOLD).createGlyphVector(g.getFontRenderContext(),name).getOutline();
        var bounds=glyph.getBounds2D();
        var mat=AffineTransform.getTranslateInstance(x,y);
        mat.shear(-.2,0);
        mat.scale(Math.min(1.7,width/Math.max(1,bounds.getWidth())),height/Math.max(1,bounds.getHeight()));
        mat.translate(-bounds.getCenterX(),-bounds.getCenterY());
        return mat.createTransformedShape(glyph);
    }
    private static BufferedImage patch(String key,String text,String season,int tier){
        var image=new BufferedImage(512,330,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Color ink=new Color(INKS[tier]),dark=new Color(0x0b1627),pearl=new Color(0xf4fbff);
        var foil=new LinearGradientPaint(80,30,363,302,new float[]{0,.29f,.45f,.52f,.75f,1},
            new Color[]{ink.darker(),pearl,ink,ink.darker(),tier==2?Color.CYAN:ink,pearl});
        var badge=new Polygon(new int[]{89,256,423,396,256,116},new int[]{75,17,75,231,312,231},6);
        trace(g,badge,23,dark);trace(g,badge,15,pearl);
        g.setPaint(foil);g.fill(badge);
        var old=g.getTransform();
        g.translate(256,165);g.scale(.88,.9);g.translate(-256,-165);
        g.setColor(dark);g.fill(badge);g.setTransform(old);
        for(int i=0;i<2;i++){
            if(i==1){g.translate(512,0);g.scale(-1,1);}
            for(int j=0;j<3;j++){
                int x=28+17*j,y=59+24*j;
                var wing=new Polygon(new int[]{x,x+134-j*11,x+144-j*11,x+14},new int[]{y,y+29,y+42,y+16},4);
                trace(g,wing,9,dark);g.setPaint(foil);g.fill(wing);
            }
            g.setTransform(old);
        }
        g.setColor(ink);
        for(int i=0;i<=tier;i++){
            int x=256+36*i-18*tier;
            g.fillPolygon(new int[]{x,x+5,x+16,x+8,x+10,x,x-10,x-8,x-16,x-5},
                          new int[]{54,64,65,73,84,78,84,73,65,64},10);
        }
        g.rotate(-.061,256,160);
        var band=new Polygon(new int[]{47,492,464,20},new int[]{99,99,212,212},4);
        trace(g,band,21,dark);trace(g,band,11,ink);g.setColor(dark);g.fill(band);
        var words=letters(g,text,256,154,397,78);
        g.translate(0,5);trace(g,words,5,ink.darker().darker());g.translate(0,-5);
        g.setPaint(new LinearGradientPaint(0,111,0,197,new float[]{0,.48f,.5f,1},
            new Color[]{ink,pearl,ink,ink.brighter()}));g.fill(words);
        g.setTransform(old);
        g.setColor(pearl);g.fill(letters(g,"PHL  "+season.toUpperCase(java.util.Locale.ROOT),256,248,178,22));
        g.setColor(ink);g.fillPolygon(new int[]{232,280,256},new int[]{269,269,282},3);
        if(tier>=2){
            g.setColor(pearl);
            for(int x:new int[]{58,453}){
                int y=x==58?220:87;
                g.fillPolygon(new int[]{x,x+4,x+26,x+4,x,x-4,x-26,x-4},
                              new int[]{y-34,y-5,y,y+5,y+34,y+5,y,y-5},8);
            }
        }
        g.dispose();
        if(art.size()>=80)art.pollFirstEntry();art.put(key,image);return image;
    }
    private static BufferedImage draw(String text,String season,int rarity){
        String key=rarity+"/"+season+"/"+text;
        if(art.containsKey(key))return art.get(key);
        if(!season.isBlank())return patch(key,text,season,rarity);
        int w=512,h=150;
        var im=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        Color ink=new Color(INKS[rarity]),dark=new Color(0x0b121f),edge=ink.darker().darker();
        var font=new Font(script,Font.BOLD|Font.ITALIC,154);
        var glyph=font.createGlyphVector(g.getFontRenderContext(),text).getOutline();
        var b=glyph.getBounds2D();
        var transform=new AffineTransform();
        transform.translate(250,69);
        transform.rotate(-.058);
        transform.shear(-.095,0);
        transform.scale(Math.min(2.6,429/Math.max(1,b.getWidth())),88/Math.max(1,b.getHeight()));
        transform.translate(-b.getCenterX(),-b.getCenterY());
        Shape word=transform.createTransformedShape(glyph);
        var tail=new Path2D.Double();
        tail.moveTo(55,130);
        tail.curveTo(144,97,430,90,482,92);
        tail.curveTo(426,94,272,134,209,131);
        var cut=new Area(word);
        cut.add(new Area(new BasicStroke(5,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND).createStrokedShape(tail)));
        g.translate(0,5);trace(g,cut,15,dark);g.translate(0,-5);
        trace(g,cut,19,edge);trace(g,cut,16,dark);trace(g,cut,3,ink);
        g.setPaint(new LinearGradientPaint(0,0,35,130,new float[]{0,.35f,.48f,.64f,.91f,1},
                new Color[]{ink,Color.WHITE,ink,ink.darker(),ink.brighter(),Color.WHITE}));g.fill(cut);
        g.dispose();
        if(art.size()>=80)art.pollFirstEntry();
        art.put(key,im);
        return im;
    }
    static BufferedImage wear(Drop paint){
        String key="wear"+paint.seed()+"/"+paint.wear()+"/"+paint.name()+"/"+paint.rarity();
        if(art.containsKey(key))return art.get(key);
        var im=new BufferedImage(768,64,BufferedImage.TYPE_INT_ARGB);
        var g=im.createGraphics();var rnd=new java.util.Random(paint.seed());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Color ink=new Color(paint.tape());
        g.setPaint(new GradientPaint(0,0,ink.brighter(),0,64,ink.darker()));
        int type=paint.rarity();
        if(type==0){
            for(int i=0;i<5;i++){
                int x=20+27*i;
                g.fillPolygon(new int[]{x,x+12,x+48,x+36},new int[]{0,0,64,64},4);
            }
            g.fillRect(593,4,162,5);g.fillRect(600,13,142,2);
        }else if(type==1){
            int xx=0;
            while(xx<730){
                int y=rnd.nextInt(10,48);
                g.fillPolygon(new int[]{xx,xx+40,xx+97,xx+45},new int[]{64,y,64,y+11},4);xx+=62;
            }
        }else if(type==2){
            for(int j=0;j<5;j++){
                var ribbon=new Path2D.Double();
                for(int i=0;i<=768;i+=3){
                    double v=33+18*Math.sin(i/43.+j*.3+paint.seed()%16)+8*Math.sin(i/16.+j*.24);
                    if(i==0)ribbon.moveTo(i,v);else ribbon.lineTo(i,v);
                }
                g.setStroke(new BasicStroke(j==0?6:2));g.draw(ribbon);
            }
        }else{
            for(int i=0;i<18;i++){
                int x=i*46;
                g.fillPolygon(new int[]{x,x+22,x+44,x+22},new int[]{32,6,32,14},4);
                g.fillPolygon(new int[]{x,x+22,x+44,x+22},new int[]{32,58,32,50},4);
            }
            g.fillRect(0,0,768,4);g.fillRect(0,60,768,4);
        }
        if(paint.serial()!=null){
            g.setColor(new Color(0x16131d));g.fillRoundRect(34,7,269,50,12,12);
            g.setColor(ink);g.setFont(new Font("SansSerif",Font.BOLD,29));
            g.drawString(paint.serial(),48,42);
        }
        g.setStroke(new BasicStroke(1.4f));
        for(int i=0;i<paint.wear()*290;i++){
            int x=rnd.nextInt(765),y=i%4==0?rnd.nextInt(64):rnd.nextBoolean()?rnd.nextInt(10):54+rnd.nextInt(10);
            int dx=3+rnd.nextInt(23);
            g.setColor(new Color(0x242631));g.drawLine(x,y+1,x+dx,y-3);
            g.setColor(new Color(0xb9c2c8));g.drawLine(x,y,x+dx,y-4);
        }
        g.dispose();
        if(art.size()>=80)art.pollFirstEntry();
        art.put(key,im);return im;
    }
}
