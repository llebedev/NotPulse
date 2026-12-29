package io.github.pulsecps;

import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Four interlocked rings and a weighted pendant. Positions are relative to the pin
 * in camera axes, measured in sixteenths of a block. All integration is local.
 */
final class CharmChain {
    static final int LINKS=4, BODY=LINKS+1;
    static final float PITCH=.60f;
    private static final double STEP=1./240;
    private static final float H=(float)STEP;
    private static final int PASSES=12;
    private final Vector3f[] pos=vectors(),prev=vectors(),vel=vectors(),normal=vectors();
    private final float[] twist=new float[BODY+1],spin=new float[BODY+1];
    private final float[] inverse={0,1,1,1,1,.33f};
    private final Vector3f previousPin=new Vector3f(),drive=new Vector3f(),filtered=new Vector3f();
    private final Vector3f force=new Vector3f(),gravity=new Vector3f(),scratch=new Vector3f();
    private final Capsule shaft=new Capsule(),blade=new Capsule();
    private double carry;
    private float oldYaw,oldPitch,bodyLength,bodyRadius,inertia;
    private int kind;
    private long stamp;
    private boolean running;
    private static Vector3f[] vectors(){
        var v=new Vector3f[BODY+1];
        for(int i=0;i<v.length;i++)v[i]=new Vector3f();
        return v;
    }
    private static final class Capsule {
        final Vector3f origin=new Vector3f(),axis=new Vector3f();
        float length,radius;
        void set(Vector3fc start,Vector3fc end,float size){
            origin.set(start);
            length=axis.set(end).sub(start).length();
            if(length>0)axis.div(length);
            radius=size;
        }
    }

    void colliders(Vector3fc tip,Vector3fc heel,Vector3fc handle,float scale){
        shaft.set(heel,handle,.575f*scale);
        blade.set(tip,heel,.72f*scale);
    }
    void clear(){running=false;stamp=0;}
    float length(int i){return i==BODY?bodyLength:PITCH;}
    Vector3fc node(int i){return pos[i];}
    float twist(int i){return twist[i];}
    private void configure(int charm){
        kind=charm;
        bodyLength=charm==3?1.20f:1.12f;
        bodyRadius=charm==2?.70f:charm==3?.88f:.81f;
        // The small enamel heart reacts faster than the puck and the solid trophy.
        inverse[BODY]=charm==2?.51f:charm==3?.255f:.34f;
        inertia=charm==2?1.31f:charm==3?.73f:1;
    }
    private void rest(){
        carry=0;filtered.zero();drive.zero();pos[0].zero();
        for(int i=1;i<=BODY;i++){
            pos[i].set(pos[i-1]).fma(length(i),gravity);
            vel[i].zero();twist[i]=spin[i]=0;
        }
        constrain();
    }

    /** Project acceleration of the real mount, view rotation and skating into the pin frame. */
    void update(long now,int charm,Vector3fc pin,float yaw,float pitch,Vector3fc skating,boolean animate){
        double dt=(now-stamp)*1e-9;
        float turn=(float)Math.IEEEremainder(yaw-oldYaw,360d);
        float tilt=pitch-oldPitch;
        gravity.set(0,-1,-.60f*(float)Math.sin(Math.toRadians(pitch))).normalize();
        if(!animate || !running || kind!=charm || dt<0 || dt>.20 || Math.abs(turn)>110 ||
                Math.abs(tilt)>95 || pin.distanceSquared(previousPin)>225){
            configure(charm);
            rest();
        }else{
            // A second draw of the same view cannot advance physics twice.
            if(dt<.0002)return;
            drive.set(pin).sub(previousPin).mul(.46f)
                    .add(.084f*turn,-.084f*tilt,0).div((float)dt)
                    .add(skating);
            limit(drive,35);
            carry+=dt;
            while(carry>=STEP){
                advance();
                carry-=STEP;
            }
        }
        previousPin.set(pin);oldYaw=yaw;oldPitch=pitch;stamp=now;running=animate;
    }

    private void advance(){
        // A short compliant mounting absorbs render/tick jitter. Uniform speed generates no force.
        force.set(filtered).sub(drive).mul(.115f);
        filtered.sub(force);
        float torsion=force.x*.40f+force.z*.23f;
        force.fma(405*H,gravity);
        for(int i=1;i<=BODY;i++){
            prev[i].set(pos[i]);
            vel[i].add(force).mul(i==BODY?.993f:.988f);
            limit(vel[i],38);
            pos[i].fma(H,vel[i]);
            normal[i].zero();
        }
        constrain();
        // Recover velocities after projection. Dampen sliding against the shaft without
        // damping a free swing at the same rate. Contact also imparts a short torsional kick.
        for(int i=1;i<=BODY;i++){
            float hit=normal[i].dot(vel[i]);
            vel[i].set(pos[i]).sub(prev[i]).div(H);
            if(hit<0){
                vel[i].mul(.91f);
                float rebound=-.18f*hit-vel[i].dot(normal[i]);
                if(rebound>0)vel[i].fma(rebound,normal[i]);
                if(hit< -3)spin[i]+=Math.clamp(hit*.11f*normal[i].x,-1.7f,1.7f);
            }
            limit(vel[i],38);
        }
        // Torsion travels between neighbouring rings. Each joint has its own angular
        // momentum, a return torque and a stop before it can turn through the next ring.
        for(int i=1;i<=BODY;i++){
            float angular=0;
            if(i<BODY)angular=63*(twist[i+1]-twist[i])+2.3f*(spin[i+1]-spin[i]);
            angular+=97*(twist[i-1]-twist[i])+3.4f*(spin[i-1]-spin[i]);
            float slip=vel[i].x-vel[i-1].x+.46f*(vel[i].z-vel[i-1].z);
            float kick=torsion*(i==BODY?.8f:1.1f);
            float drag=i==BODY?2.45f:3.15f;
            float response=(i==BODY?inertia:1)*(H*(angular-16*twist[i]+slip*2.7f)-kick);
            spin[i]=Math.clamp((1-H*drag)*spin[i]+response,-12,12);
        }
        for(int i=1;i<=BODY;i++){
            twist[i]+=H*spin[i];
            float stop=i==BODY?1.15f:.71f;
            float relative=twist[i]-twist[i-1];
            if(Math.abs(relative)>stop){
                twist[i]=twist[i-1]+Math.copySign(stop,relative);
                spin[i]*=-.23f;
            }
        }
    }

    private void constrain(){
        for(int pass=0;pass<PASSES;pass++){
            for(int i=1;i<=BODY;i++){
                float radius=i==BODY?bodyRadius:.16f;
                contact(i,shaft,radius);
                contact(i,blade,radius);
                // Inner edges meet before a joint folds back through its neighbour.
                if(i>1)distance(i-2,i,i==BODY?bodyLength+.23f:.995f,true);
            }
            for(int i=BODY;i>=1;i--)distance(i-1,i,length(i),false);
        }
        // Start at the fixed pin. Exactly coincident endpoints even after a hard impact.
        for(int i=1;i<=BODY;i++){
            scratch.set(pos[i]).sub(pos[i-1]);
            if(scratch.lengthSquared()<1e-9f)scratch.set(gravity);
            pos[i].set(pos[i-1]).add(scratch.normalize(length(i)));
        }
    }

    private void distance(int a,int b,float length,boolean minimum){
        scratch.set(pos[b]).sub(pos[a]);
        float squared=scratch.lengthSquared();
        if(squared<1e-10f || minimum && squared>=length*length)return;
        float correction=(1-length/(float)Math.sqrt(squared))/(inverse[a]+inverse[b]);
        pos[a].fma(correction*inverse[a],scratch);
        pos[b].fma(-correction*inverse[b],scratch);
    }
    private void contact(int i,Capsule c,float radius){
        if(c.length<=0)return;
        scratch.set(pos[i]).sub(c.origin);
        scratch.fma(-Math.clamp(scratch.dot(c.axis),0,c.length),c.axis);
        float sq=scratch.lengthSquared(),min=c.radius+radius;
        if(sq>=min*min)return;
        float d=(float)Math.sqrt(sq);
        if(d>1e-5f)scratch.div(d);else scratch.set(0,0,1);
        normal[i].set(scratch);
        pos[i].fma(min-d,scratch);
    }
    private static void limit(Vector3f v,float cap){
        if(v.lengthSquared()>cap*cap)v.normalize(cap);
    }
}
