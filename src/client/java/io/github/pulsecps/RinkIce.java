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

import java.util.ArrayDeque;
import java.util.HashMap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;

/** Bounded, local-only skate cuts, ice spray and short puck ribbons. */
final class RinkIce {
    private static final Identifier RUBBER=Identifier.fromNamespaceAndPath("pulsecps","textures/phl/puck.png");
    private record Trace(Vec3 a,Vec3 b,Vec3 side,Vec3 velocity,int color,int born,int life,boolean puck){}
    private record Quad(Vec3 a,Vec3 b,Vec3 left,Vec3 right,int color){}
    private static final RenderStateDataKey<List<Quad>> KEY=RenderStateDataKey.create();
    private static final ArrayDeque<Trace> traces=new ArrayDeque<>();
    private static final HashMap<Integer,Vec3> velocities=new HashMap<>();
    private static Object world;
    private static int tick;
    private static long step;
    private static void add(Trace t){
        if(traces.size()>=512)traces.removeFirst();
        traces.add(t);
    }
    static void puck(AbstractBoat boat){
        var s=PulseClient.settings;
        if(!s.puckTrail || boat.isInvisible() || world!=boat.level() || !boat.level().isClientSide())return;
        Vec3 a=new Vec3(boat.xo,boat.yo+.125,boat.zo),b=boat.position().add(0,.125,0);
        Vec3 d=b.subtract(a);
        double speed=d.length();
        if(speed<.085 || speed>4 || boat.tickCount<3)return;
        var across=new Vec3(-d.z,0,d.x).normalize();
        if(across.lengthSqr()<.5)across=new Vec3(1,0,0);
        int color=s.accentArgb()&0xffffff;
        double width=Math.min(.18,.065+speed*.11);
        add(new Trace(a,b,across.scale(width),null,0x51000000|color,tick,10,true));
        add(new Trace(a,b,across.scale(width*.42),null,0xdf000000|color,tick,9,true));
    }
    static void tick(Minecraft mc){
        if(world!=mc.level){
            world=mc.level;traces.clear();velocities.clear();
        }
        if(mc.level==null || mc.player==null || mc.isPaused())return;
        tick++;step=System.nanoTime();
        var s=PulseClient.settings;
        traces.removeIf(t->tick-t.born>=t.life || (t.puck?!s.puckTrail || !s.puck:!s.iceFx));
        if(!s.iceFx){velocities.clear();return;}
        velocities.keySet().removeIf(id->mc.level.getEntity(id)==null);
        for(var p:mc.level.players()){
            if(!p.onGround() || p.isInvisible() || p.isSpectator() || p.isPassenger() || p.distanceToSqr(mc.player)>4096){
                velocities.remove(p.getId());continue;
            }
            var block=mc.level.getBlockState(BlockPos.containing(p.getX(),p.getY()-.06,p.getZ())).getBlock();
            if(block!=Blocks.ICE && block!=Blocks.FROSTED_ICE && block!=Blocks.BLUE_ICE && block!=Blocks.PACKED_ICE){
                velocities.remove(p.getId());continue;
            }
            Vec3 v=new Vec3(p.getX()-p.xo,0,p.getZ()-p.zo);
            double speed=v.length();
            Vec3 old=velocities.put(p.getId(),v);
            if(speed>1.8 || Math.abs(p.getY()-p.yo)>.12){velocities.remove(p.getId());continue;}
            if(speed<.055 && (old==null || old.length()<.1))continue;
            Vec3 axis=(speed>.055?v:old).normalize();
            Vec3 side=new Vec3(-axis.z,0,axis.x);
            Vec3 end=p.position().add(0,.014,0);
            for(int i=-1;i<=1;i+=2){
                Vec3 foot=end.add(side.scale(i*.135));
                add(new Trace(foot.subtract(v),foot,side.scale(.012),null,0x96edfcff,tick,29,false));
            }
            if(old==null)continue;
            var slip=old.subtract(v);
            double scrape=Math.max(0,old.length()-speed)+Math.abs(slip.dot(side));
            if(scrape<.055)continue;
            var rng=java.util.concurrent.ThreadLocalRandom.current();
            for(int i=0;i<Math.min(7,(int)(24*scrape));i++){
                Vec3 pos=end.add(side.scale(rng.nextDouble(-.18,.18)));
                var impulse=slip.scale(.37).add(side.scale(rng.nextDouble(-.11,.11))).add(0,rng.nextDouble(.06,.15),0);
                add(new Trace(pos,pos.add(0,.04,0),side.scale(.023),impulse,0xd4e5faff,tick,10,false));
            }
        }
    }
    static void install(){
        LevelExtractionEvents.END_EXTRACTION.register(ctx->{
            var mc=Minecraft.getInstance();
            List<Quad> frame=new ArrayList<>(traces.size());
            ctx.levelState().setData(KEY,frame);
            if(mc.level!=world || mc.player==null)return;
            double fraction=Math.clamp((System.nanoTime()-step)/5e7,0,1);
            for(var t:traces){
                double age=tick-t.born+fraction,fade=Math.max(0,1-age/t.life);
                var a=t.a;var b=t.b;
                if(t.velocity!=null){
                    var shift=t.velocity.scale(age).add(0,-.018*age*age,0);
                    if(shift.y<0)continue;
                    a=a.add(shift);b=b.add(shift);
                }
                int color=(t.color&0xffffff)|((int)((t.color>>>24)*fade)<<24);
                double w=t.puck?Math.sqrt(fade):1;
                frame.add(new Quad(a,b,t.side.scale(w),t.side.scale(t.puck?Math.min(1,w+.065):w),color));
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var frame=ctx.levelState().getData(KEY);
            if(frame==null || frame.isEmpty())return;
            var cam=ctx.levelState().cameraRenderState.pos;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucent(RUBBER,false),(pose,v)->{
                for(var q:frame){
                    var a=q.a.subtract(cam);var b=q.b.subtract(cam);
                    point(pose,v,a.subtract(q.left),q.color);point(pose,v,a.add(q.left),q.color);
                    point(pose,v,b.add(q.right),q.color);point(pose,v,b.subtract(q.right),q.color);
                }
            });
        });
    }
    private static void point(PoseStack.Pose pose,VertexConsumer v,Vec3 p,int color){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(.5f,.985f)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(pose,0,1,0);
    }
}
