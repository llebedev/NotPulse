package io.github.pulsecps;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Component;

/** Model-space lettering. The two sides have opposite normals and read along the shaft. */
public interface StickPrint {
    record Mark(PhlApi.Style style,StickMesh body){}
    void phl$mark(Object style,boolean pack);
    static void print(PoseStack pose,SubmitNodeCollector nodes,int light,Object data,boolean pack){
        var mark=(Mark)data;var style=mark.style();
        var f=style.finish();
        if(style.mural()!=null || style.pixels()!=null){
            var body=mark.body()==null?PixelPreview.body:mark.body().pieces.get("Body");
            for(var panel:StickPaint.panels(style.mural(),style.pixels()))
                DecalLayer.onSurface(pose,nodes,light,panel.image(),DecalSurface.mesh(body,panel.frame(),-1),false);
        }
        if(f!=null)for(int layer=0;layer<f.count();layer++){
            var markLayer=f.at(layer);
            var decal=StickerArt.onStick(markLayer.sticker(),markLayer.zone());
            if(decal!=null){
                var body=mark.body()==null?PixelPreview.body:mark.body().pieces.get("Body");
                var projection=DecalSurface.frame(markLayer,decal.getWidth(),decal.getHeight());
                DecalLayer.onSurface(pose,nodes,light,decal,DecalSurface.mesh(body,projection,layer),style.holo() && markLayer.sticker().id()<0);
            }
        }
        pose.pushPose();
        pose.translate(.5f,.25f/16,7.75f/16);
        pose.rotate(Axis.XP.rotationDegrees(22.5f));
        pose.translate(-.5f,0,0);
        if(f!=null && f.paint()!=null)
            DecalLayer.put(pose,nodes,light,StickerArt.wear(f.paint()),7.45,.5,10,.77,Math.PI/2,pack?.507:.488);
        if(style.author()!=0){
            var ink=StickerArt.signature(style.signature(),style.drawing());
            double w=StickerArt.inkWidth(ink,style.tracking());
            DecalLayer.put(pose,nodes,light,ink,style.tracking()?6.03:6.42,.5,
                    w,w*ink.getHeight()/ink.getWidth(),Math.PI/2,pack?.519:.504);
        }
        pose.translate(.5f,0,0);
        if(style.tracking())label(pose,nodes,light,Component.literal(style.counter()),8.86f,2.0f,pack?.514f:.573f,0xffffb14d);
        pose.popPose();
    }
    private static void label(PoseStack pose,SubmitNodeCollector nodes,int light,Component text,float y,float length,float depth,int color){
        var line=text.getVisualOrderText();
        int width=Minecraft.getInstance().font.width(line);
        float scale=Math.min(.062f,length/(width+3))/16;
        for(int side=-1;side<=1;side+=2){
            pose.pushPose();
            pose.translate(side*depth/16,(y-.25f)/16,.5f/16);
            pose.rotate(Axis.YP.rotationDegrees(side*90));
            pose.rotate(Axis.ZP.rotationDegrees(90));
            pose.scale(scale,-scale,scale);
            nodes.submitText(pose,-width*.5f,-4f,line,false,Font.DisplayMode.NORMAL,light,color,depth>.55f?0:0xf00c1119,0);
            pose.popPose();
        }
    }
}
