package io.github.pulsecps;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;

/** Model replacement only. Geometry and the optional box share the vanilla render origin. */
public final class PuckRenderer {
    private PuckRenderer(){}
    public interface Carrier { PuckDynamics notpulse$motion(); }
    private record Frame(PuckDynamics.Pose pose,int ink){}
    private static final Frame VANILLA=new Frame(null,0);
    private static final RenderStateDataKey<Frame> FRAME=RenderStateDataKey.create();
    private static final Identifier RUBBER=Identifier.fromNamespaceAndPath("pulsecps","textures/phl/puck.png");

    public static PuckDynamics tick(AbstractBoat boat,AbstractBoat.Status status,PuckDynamics motion){
        if(!PulseClient.settings.puck || !(boat instanceof Boat) || boat.isVehicle() || boat.isPassenger()
                || boat.isInWater() || boat.isUnderWater() || boat.isInLava()
                || (status!=AbstractBoat.Status.ON_LAND && status!=AbstractBoat.Status.IN_AIR))return null;
        if(motion==null)motion=new PuckDynamics(boat.getBbWidth(),boat.getBbHeight());
        var b=boat.getBoundingBox();
        double clearance=boat.getBbWidth()*.5;
        // A remote onGround flag can precede the interpolated position by several ticks.
        if(status==AbstractBoat.Status.ON_LAND && Math.abs(boat.getY()-boat.yo)<1e-6)clearance=0;
        else{
            // The tilted lower rim meets the surface before the centre of the base.
            var probe=new AABB(b.minX+.002,b.minY-clearance,b.minZ+.002,b.maxX-.002,b.minY+.002,b.maxZ-.002);
            for(var shape:boat.level().getBlockCollisions(boat,probe)){
                double gap=b.minY-shape.max(Direction.Axis.Y);
                if(gap>=-.025)clearance=Math.min(clearance,Math.max(0,gap));
            }
        }
        motion.tick(boat.tickCount,boat.getX(),boat.getY(),boat.getZ(),clearance,boat.getHurtTime(),boat.getHurtDir());
        RinkIce.puck(boat);
        return motion;
    }

    public static void extract(AbstractBoat boat,BoatRenderState state,float partial){
        var body=((Carrier)boat).notpulse$motion();
        var s=PulseClient.settings;
        boolean visible=body!=null && s.puck && !boat.isVehicle() && !boat.isPassenger() && !state.isInvisible
                && state.boundingBoxWidth>0 && state.boundingBoxHeight>0;
        state.setData(FRAME,visible?new Frame(body.sample(partial),s.boatArgb()):VANILLA);
    }
    public static boolean submit(BoatRenderState state,PoseStack pose,SubmitNodeCollector nodes){
        Frame frame=state.getData(FRAME);
        if(frame==null || frame.pose==null)return false;
        var a=frame.pose;
        float r=.5f*state.boundingBoxWidth,h=.5f*state.boundingBoxHeight;
        int light=state.lightCoords;
        var model=state.distanceToCameraSq>32*32?FAR:NEAR;
        pose.pushPose();
        pose.translate(0,h+(float)a.lift(),0);
        pose.rotate(new Quaternionf((float)a.x(),(float)a.y(),(float)a.z(),(float)a.w()));
        nodes.submitCustomGeometry(pose,RenderTypes.entitySolid(RUBBER),
                (p,v)->model.draw(p,v,r,h,light,frame.ink));
        pose.popPose();
        return true;
    }

    // A lathed profile with recessed rubber, two radiused shoulders and a thin mould line.
    private static final int CAP=0,BAND=1,LIP=2,STRIPE=3,MARK=4;
    private static final Mesh NEAR=new Mesh(48),FAR=new Mesh(20);
    private record Section(float r,float y,float nx,float ny){}
    private static final Section[] PROFILE={
        new Section(0,1,0,1), new Section(.93f,1,0,1),
        new Section(.984f,.94f,.76f,.65f),new Section(1,.82f,1,0),
        new Section(1,.65f,1,0),new Section(1,.575f,1,0),
        new Section(1,-.575f,1,0),new Section(1,-.65f,1,0),
        new Section(1,-.82f,1,0),new Section(.984f,-.94f,.76f,-.65f),
        new Section(.93f,-1,0,-1),new Section(0,-1,0,-1)
    };
    private static final int[] MAP={CAP,LIP,LIP,LIP,STRIPE,BAND,STRIPE,LIP,LIP,LIP,CAP};
    private static final class Mesh {
        final int count;
        final float[] x,z;
        Mesh(int segments){
            count=segments;x=new float[count+1];z=new float[count+1];
            for(int i=0;i<count;i++){
                double angle=2*Math.PI*i/count;
                x[i]=(float)Math.cos(angle);z[i]=(float)Math.sin(angle);
            }
            x[count]=1;
        }
        void draw(PoseStack.Pose p,VertexConsumer v,float r,float h,int light,int ink){
            for(int row=0;row<MAP.length;row++){
                int map=MAP[row];
                Section a=PROFILE[row],b=PROFILE[row+1];
                for(int i=0;i<count;i++){
                    int color=map==STRIPE && i<count/6?ink:0xffffffff;
                    int tile=map==STRIPE && i<count/6?MARK:map;
                    vertex(p,v,a,i,r,h,light,color,tile);
                    vertex(p,v,a,i+1,r,h,light,color,tile);
                    vertex(p,v,b,i+1,r,h,light,color,tile);
                    vertex(p,v,b,i,r,h,light,color,tile);
                }
            }
        }
        void vertex(PoseStack.Pose p,VertexConsumer out,Section ring,int i,float r,float h,int light,int color,int map){
            float cx=x[i],cz=z[i],u,v;
            if(map==CAP){
                u=(ring.y>0?.25f:.75f)+cx*ring.r*.258f;
                v=.25f+cz*ring.r*.258f*Math.signum(ring.y);
            }else{
                u=(float)i/count;
                v=switch(map){
                    case BAND -> (.5f-ring.y/.575f*.5f)*.295f+.53125f;
                    case STRIPE -> .88f;
                    case MARK -> .985f;
                    default -> .945f;
                };
            }
            out.addVertex(p,r*ring.r*cx,h*ring.y,r*ring.r*cz)
               .setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
               .setLight(light).setNormal(p,ring.nx*cx,ring.ny,ring.nx*cz);
        }
    }
}
