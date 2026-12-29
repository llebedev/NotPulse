package io.github.pulsecps;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

final class DecalLayer {
    private static final LinkedHashMap<BufferedImage,PulseTexture> textures=new LinkedHashMap<>(96,.75f,true);
    private static int seq;
    static void clear(){textures.values().forEach(PulseTexture::close);textures.clear();}
    private static PulseTexture texture(BufferedImage img){
        var tex=textures.get(img);
        if(tex==null){
            if(textures.size()>=192)textures.pollFirstEntry().getValue().close();
            tex=new PulseTexture("ink_"+seq++);
            try(var c=tex.begin(img.getWidth(),img.getHeight(),0xffffffff)){c.g.drawImage(img,0,0,null);}
            tex.upload();textures.put(img,tex);
        }
        return tex;
    }
    static void onSurface(PoseStack pose,SubmitNodeCollector nodes,int light,BufferedImage img,StickMesh.Part surface,boolean holo){
        float phase=holo?StickGear.phase():0;
        var layer=RenderTypes.entityCutout(texture(img).identifier());
        nodes.submitCustomGeometry(pose,layer,(p,out)->{
            var v=surface.vertices();
            for(int i=0;i<v.length;i+=24)for(int j=0;j<4;j++){
                int k=i+Math.min(2,j)*8;
                int tint=holo?StickGear.foil((int)(v[k+6]*20),phase+v[k+7]*.3f):-1;
                out.addVertex(p,v[k]/16,v[k+1]/16,v[k+2]/16).setColor(tint).setUv(v[k+6],v[k+7])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p,v[k+3],v[k+4],v[k+5]);
            }
        });
    }
    static void put(PoseStack pose,SubmitNodeCollector nodes,int light,BufferedImage img,
                    double y,double z,double width,double height,double angle,double depth){
        var tex=texture(img);
        float w=(float)(width/32),h=(float)(height/32);
        var layer=RenderTypes.entityCutout(tex.identifier());
        for(int side=-1;side<=1;side+=2){
            pose.pushPose();
            pose.translate((float)(8+side*depth)/16,(float)y/16,(float)z/16);
            pose.rotate(Axis.YP.rotationDegrees(side*90));pose.rotate(Axis.ZP.rotation((float)angle));
            nodes.submitCustomGeometry(pose,layer,(p,out)->{
                for(int i=0;i<4;i++){
                    int u=i==1 || i==2?1:0,v=i<2?1:0;
                    out.addVertex(p,u==1?w:-w,v==1?-h:h,0).setColor(-1).setUv(u,v)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p,0,0,1);
                }
            });
            pose.popPose();
        }
    }
}