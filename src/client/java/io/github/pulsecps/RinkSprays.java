package io.github.pulsecps;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** Snapshot on the game thread. No player, level or network access while submitting quads. */
final class RinkSprays {
    private static final Identifier SHEET=Identifier.fromNamespaceAndPath("pulsecps","textures/font/crests.png");
    private record Print(double x,double y,double z,int slot,int color,float rightX,float rightZ,Identifier texture){}
    private static BlockPos test;
    private static long placed;
    private static String world;
    static void local(BlockPos floor,String dim){test=floor.immutable();world=dim;placed=System.nanoTime();}
    static void clear(){test=null;}
    private static final RenderStateDataKey<List<Print>> PRINTS=RenderStateDataKey.create();
    static void install(){
        LevelExtractionEvents.END_EXTRACTION.register(ctx->{
            ctx.levelState().setData(PRINTS,List.of());
            var mc=Minecraft.getInstance();
            if(!Phl.live() || !Phl.prefs.graffiti || ReplayBridge.active() || mc.gui.hud.isHidden())return;
            var sprays=Phl.state.sprays();
            var rink=Phl.match().rink();
            if(test!=null){
                double age=(System.nanoTime()-placed)/1e9;
                if(age>=12 || rink!=null && Phl.match().active() || Phl.self().fan()!=TeamMedia.DEMO
                        || !ctx.level().dimension().identifier().toString().equals(world))clear();
                else if(!ctx.level().getBlockState(test).isAir()){
                    int a=(int)(160*Math.min(1,Math.min(age*4,(12-age)/3)));
                    ctx.levelState().setData(PRINTS,List.of(new Print(test.getX()+.5,test.getY()+1.009,test.getZ()+.5,
                        Support.slot(TeamMedia.DEMO),PulseCanvas.alpha(0xffffff,a),1,0,null)));
                    return;
                }
            }
            if(rink==null || sprays==null || sprays.isEmpty()
                    || !ctx.level().dimension().identifier().toString().equals(rink.dim()))return;
            var visible=new ArrayList<Print>(4);
            double now=Phl.now();
            for(var p:sprays){
                double alpha=Math.min(1,Math.min((now-p.at())/.25,(p.until()-now)/3));
                if(alpha<=0 || !Support.present(mc,p.by()))continue;
                var floor=new BlockPos(p.x(),rink.y()-1,p.z());
                if(mc.player.distanceToSqr(p.x()+.5,rink.y(),p.z()+.5)>64*64
                        || ctx.level().getBlockState(floor).isAir() || !ctx.level().getBlockState(floor.above()).isAir())continue;
                boolean alongZ=rink.axis().equals("Z");
                float x=alongZ?0:p.z()>rink.z()?-1:1;
                float z=alongZ?(p.x()>rink.x()?1:-1):0;
                visible.add(new Print(p.x()+.5,rink.y()+.009,p.z()+.5,Support.slot(p.club()),
                        PulseCanvas.alpha(0xffffff,(int)Math.round(alpha*160)),x,z,
                        TeamMedia.spray(p.club(),p.slot()==null?"art1":p.slot())));
                if(visible.size()==4)break;
            }
            ctx.levelState().setData(PRINTS,List.copyOf(visible));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var visible=ctx.levelState().getData(PRINTS);
            if(visible==null || visible.isEmpty())return;
            var cam=ctx.levelState().cameraRenderState.pos;
            var stack=ctx.poseStack();
            for(var p:visible){
                stack.pushPose();
                stack.translate(p.x-cam.x,p.y-cam.y,p.z-cam.z);
                ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(p.texture==null?SHEET:p.texture,false),(pose,v)->{
                    corner(pose,v,p,0,0);corner(pose,v,p,0,1);
                    corner(pose,v,p,1,1);corner(pose,v,p,1,0);
                });
                stack.popPose();
            }
        });
    }
    private static void corner(PoseStack.Pose pose,VertexConsumer v,Print p,int u,int t){
        float x=(u-.5f)*1.5f,z=(t-.5f)*1.5f;
        float tx=(p.slot%8*64+1+62*u)/512f,tz=(p.slot/8*64+1+62*t)/512f;
        if(p.texture!=null){tx=u;tz=t;}
        v.addVertex(pose,p.rightX*x-p.rightZ*z,0,p.rightZ*x+p.rightX*z)
                .setColor(p.color).setUv(tx,tz).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0x00f000f0).setNormal(pose,0,1,0);
    }
}
