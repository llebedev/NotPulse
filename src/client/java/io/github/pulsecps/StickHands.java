package io.github.pulsecps;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.entity.player.PlayerModelType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One shaft transform drives the item, both skin meshes and the existing charm rig. */
final class StickHands {
    private static final float SLOPE=(float)Math.toRadians(22.5);
    private static final float COS=(float)Math.cos(SLOPE), SIN=(float)Math.sin(SLOPE);
    private static final Vector3f CENTRE=new Vector3f(0,(.25f+8.45f*COS-.5f*SIN-8)/16,
            (7.75f+8.45f*SIN+.5f*COS-8)/16);

    private static final StickDynamics.Sway sway=new StickDynamics.Sway();
    static void apply(PoseStack pose,Matrix4f held,StickDynamics.Frame frame,float strike,int sign,float equip,
                      PlayerRenderState player,SubmitNodeCollector nodes,int light){
        // Vanilla already applied its equip offset. Work in camera space under camera bob.
        pose.translate(-sign*.56f,.52f+.6f*equip,.72f);
        var base=StickGear.base(sign);
        var mesh=held.translate(-sign*1.18f/16,2.1f/16,-1.7f/16).rotate(base).scale(.94f);
        var centre=mesh.transformPosition(new Vector3f(CENTRE));
        var orientation=mesh.getUnnormalizedRotation(new Quaternionf()).normalize();
        float scale=mesh.getScale(new Vector3f()).x;
        var body=frame==null?null:frame.body();
        float weight=frame==null?0:(float)frame.weight();
        if(body!=null){
            var camera=player.firstPersonHandsAndItems;
            sway.update(System.nanoTime(),camera.viewYRot,camera.viewXRot,StickMotion.ease(0,.14,body.air()));
            // The player raises the shaft a little as the support hand takes the load.
            float settle=(float)body.support();
            centre.lerp(new Vector3f(sign*(float)body.x()+sway.x(),
                    (float)body.y()+sway.y()+.042f*settle,(float)body.z()),weight);
            var target=new Quaternionf().rotateY((float)body.yaw()).rotateZ((float)body.angle()-(float)Math.PI/2)
                    .rotateY((float)body.twist()-(float)Math.PI/2).rotateX(-SLOPE);
            if(sign<0)target.set(target.x,-target.y,-target.z,target.w);
            target.premul(new Quaternionf().rotationXYZ(sway.y(),-sway.x(),-.65f*sway.x()));
            orientation.slerp(target,weight).normalize();
            scale+=(.94f-scale)*weight;
        }
        var avatar=player.avatarRenderState;
        if(Phl.prefs.inspectHands && avatar!=null && !avatar.isInvisible){
            Vector3f along=orientation.transform(new Vector3f(0,COS,SIN)).mul(scale/.94f);
            // The wrists coast only briefly after release, instead of sticking to the shaft.
            float free=body==null?0:(float)body.air();
            float gap=free*(float)(StickDynamics.CATCH-StickDynamics.RELEASE-free)*4.905f;
            float floatTime=(float)StickMotion.ease(0,.16,free);
            // The dominant hand already holds the stick below the frame. Never blend
            // that hand out independently of the stick, including interrupted tricks.
            float taking=(float)StickMotion.ease(.06,.72,weight);
            for(int i=0;i<2;i++){
                if(i==1 && (body==null || !player.firstPersonHandsAndItems.offHandItem.isEmpty()))break;
                int side=i==0?sign:-sign;
                float roll=body==null?0:(float)Math.sin(body.twist());
                float rest=Phl.altaiGrip()?.19f:.12f;
                float reach=i==0?(body==null?rest:rest+((float)body.grip()-rest)*taking)
                        :(Phl.altaiGrip()?-.13f:-.238f)+.024f*roll;
                float contact=i==0?1:taking*(float)body.support();
                if(contact<=.001f)continue;
                var palm=new Vector3f(centre).fma(reach,along);
                // Hands follow the launch for a moment, then open and meet the return.
                palm.add(side*(i==0?.046f:.032f)*floatTime,-gap-.026f*floatTime,
                        (i==0?.044f:.057f)*floatTime);
                // Enter and leave through the bottom of the viewport, including the
                // support hand that lets go while the main wrist spins the stick.
                palm.add(side*.21f*(1-contact),-.79f*(1-contact),.12f*(1-contact));
                if(palm.z<-.21f)arm(pose,player,nodes,light,side,palm,along,roll,
                        i==0 && body!=null?1-(float)body.support():0,floatTime,orientation,scale,reach);
            }
        }
        // Undo the built-in first person display transform once. The item renderer
        // reapplies it to each layer, including decals, counters and the chain.
        pose.translate(centre.x,centre.y,centre.z);
        pose.rotate(orientation);
        pose.scale(scale/.94f,scale/.94f,scale/.94f);
        pose.translate(-CENTRE.x*.94f,-CENTRE.y*.94f,-CENTRE.z*.94f);
        pose.rotate(base.conjugate());
        pose.translate(sign*1.18f/16,-2.1f/16,1.7f/16);
    }

    private static void arm(PoseStack pose,PlayerRenderState player,SubmitNodeCollector nodes,
                            int light,int side,Vector3f palm,Vector3f shaft,float roll,float spinning,float free,Quaternionf rotation,float scale,float reach){
        var avatar=player.avatarRenderState;
        var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(avatar);
        var skin=avatar.skin.body().texturePath();
        boolean slim=avatar.skin.model()==PlayerModelType.SLIM;
        boolean sleeve=side>0?avatar.showRightSleeve:avatar.showLeftSleeve;
        var along=new Vector3f(shaft).normalize();
        // Aim the end of the actual arm box into the shaft. With a vertical
        // stick the point of support rolls onto the camera-facing side.
        var axis=new Vector3f(palm).sub(side*(.63f+.08f*free),-.79f,-.21f);
        axis.y=Math.max(.31f,axis.y);
        axis.z=Math.min(-.20f,axis.z);
        axis.normalize();
        float spin=spinning*spinning;
        axis.lerp(new Vector3f(-side*.29f,.42f,-.87f),.76f*spin).normalize();
        var normal=new Vector3f(axis).fma(-axis.dot(along),along);
        if(normal.lengthSquared()<1e-5f)normal.set(0,0,-1);
        normal.normalize();
        axis.lerp(normal,.87f-.59f*spin).normalize();
        var aim=new Quaternionf().rotationTo(0,1,0,axis.x,axis.y,axis.z)
                .rotateY(side*(.34f+.34f*roll+.59f*spinning-.39f*free));
        // Minkowski support radius of the rotating chamfered shaft plus the
        // player's sleeve. Compensate a little at the shared edge for rasterization.
        var n=aim.transformInverse(new Vector3f(normal));
        var local=rotation.transformInverse(new Vector3f(normal));
        float w=Math.abs(local.x),h=Math.abs(local.z*COS-local.y*SIN);
        float radius=(reach>.37f?.54f:.48f)*scale/16*(w+h-.22f*Math.min(w,h));
        float padding=sleeve?.25f:0;
        float halfX=.66f*((slim?1.5f:2)+padding)/16;
        float halfZ=.66f*(2+padding)/16;
        float clearance=radius+Math.abs(n.x)*halfX+Math.abs(n.z)*halfZ;
        palm.fma(-clearance+.0035f,normal);
        float length=Math.clamp((palm.y+.755f)/Math.max(axis.y,.42f),.51f,1.34f);
        pose.pushPose();
        pose.translate(palm.x,palm.y,palm.z);
        pose.rotate(aim);
        pose.scale(.66f,length*1.39f,.66f);
        pose.translate(0,-(10+padding)/16,0);
        pose.rotate(new Quaternionf().rotationZ(-side*.1f));
        pose.translate(side*(avatar.skin.model()==PlayerModelType.SLIM?.5f:1f)/16,0,0);
        pose.translate(side*5f/16,-2f/16,0);
        if(side>0)renderer.renderRightHand(pose,nodes,light,skin,avatar.showRightSleeve);
        else renderer.renderLeftHand(pose,nodes,light,skin,avatar.showLeftSleeve);
        pose.popPose();
    }
}
