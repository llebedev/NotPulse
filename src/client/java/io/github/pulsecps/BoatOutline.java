package io.github.pulsecps;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** Depth-tested, screen-space glow on the twelve edges of a boat's actual collision box. */
public final class BoatOutline {
    private BoatOutline() {}
    static final float[] WIDTH={20,15,11,8,5.5f,3.5f};
    static final int[] OPACITY={11,17,27,42,70,139};

    static float halo(int band,float thickness){
        return WIDTH[band]+(thickness-Settings.BOAT_DEFAULT/10f);
    }

    public static void submit(BoatRenderState state, PoseStack pose, SubmitNodeCollector nodes) {
        Settings s=PulseClient.settings;
        if(!s.boatOutline || state.isInvisible || Minecraft.getInstance().gui.hud.isHidden())return;
        float half=state.boundingBoxWidth*.5f, height=state.boundingBoxHeight;
        if(half<=0 || height<=0)return;
        float scale=(float)Math.clamp(1.3-Math.sqrt(state.distanceToCameraSq)*.025,.42,1);
        int color=s.boatArgb(), glow=s.boatGlow;
        float width=s.boatPixels();
        float coreWidth=Math.max(Math.min(1.25f,width),width*scale);
        // The translucent line pipeline keeps depth testing against terrain,
        // without letting the outer bands occlude one another or the model.
        int core=Motion.tint(color,0xffffffff,glow*.0025);
        nodes.submitCustomGeometry(pose,RenderTypes.lines(),(p,out)->
                box(p,out,half,height,core,coreWidth));
        if(glow==0)return;
        nodes.submitCustomGeometry(pose,RenderTypes.linesTranslucentNoDepthWrite(),(p,out)->{
            for(int i=0;i<WIDTH.length;i++){
                int a=Math.round(OPACITY[i]*glow*.01f);
                if(a>0)box(p,out,half,height,PulseCanvas.alpha(color,a),halo(i,width)*scale);
            }
            box(p,out,half,height,PulseCanvas.alpha(0xffffff,glow),1);
        });
    }

    private static void box(PoseStack.Pose p, VertexConsumer out, float r, float h, int color, float w) {
        // Emit each edge once from its lower coordinate toward its upper one.
        for(int i=0;i<4;i++){
            float a=(i&1)==0?-r:r, b=(i&2)==0?-r:r, y=(i&2)==0?0:h;
            vertex(p,out,-r,y,a,1,0,0,color,w);
            vertex(p,out, r,y,a,1,0,0,color,w);
            vertex(p,out,a,0,b,0,1,0,color,w);
            vertex(p,out,a,h,b,0,1,0,color,w);
            vertex(p,out,a,y,-r,0,0,1,color,w);
            vertex(p,out,a,y, r,0,0,1,color,w);
        }
    }

    private static void vertex(PoseStack.Pose p, VertexConsumer out, float x,float y,float z,
                               float nx,float ny,float nz,int color,float w) {
        out.addVertex(p,x,y,z).setColor(color).setNormal(p,nx,ny,nz).setLineWidth(w);
    }
}
