package io.github.pulsecps;

import net.minecraft.world.phys.Vec3;

/** Continuous sideline dolly. Coordinates are blocks, seconds and degrees. */
final class RinkShot {
    record Lens(Vec3 eye,float yaw,float pitch,float fov){}
    interface Space {
        // Trim an obstructed sight line, and sweep the lens body during a tracking move.
        Vec3 frame(Vec3 focus,Vec3 wanted);
        Vec3 sweep(Vec3 from,Vec3 to);
        default double railLimit(Vec3 line,boolean alongZ,int side){return 14;}
        default double traffic(Vec3 puck,Vec3 eye,Vec3 travel,Vec3 truck){return 0;}
        default double rise(Vec3 focus,Vec3 wanted,Vec3 projected,Vec3 future){return 0;}
    }
    private static double ease(double dt,double rate){return -Math.expm1(-rate*dt);}
    private static final class Spring {
        double x,v;
        double step(double target,double rate,double dt){
            double e=Math.exp(-rate*dt),r=x-target,c=v+rate*r;
            x=target+(r+c*dt)*e;v=(v-rate*c*dt)*e;
            return x;
        }
        void set(double target){x=target;v=0;}
    }
    /** Continuous changes of shot. Offsets are measured in rink coordinates, so a
     * cut never reverses the direction of the game or crosses the line of play. */
    private record Plan(double height,double offset,double reach,double follow,double lens,double hold){}
    private static final Plan[] SHOTS={
        new Plan(6.7,-2.8,10.8,.66,51,5.8),
        new Plan(7.7,6.8,11.4,.51,48,7.4),
        new Plan(1.34,4.2,9.3,.82,56,7.7),
        new Plan(6.2,-4.7,10.6,.68,51,6.8),
        new Plan(1.44,-3.6,9.1,.86,56,7.4),
        new Plan(8.1,-7.2,11.7,.54,48,7.8)
    };
    private int shot;
    private double shotTime,avoidUntil,avoidHeight;
    private final Spring crowd=new Spring(),pace=new Spring(),yawAxis=new Spring(),pitchAxis=new Spring();
    private final Spring rail=new Spring(),height=new Spring(),depth=new Spring(),zoom=new Spring(),boom=new Spring();
    private final Vec3 centre;
    private final boolean alongZ;
    private final int side;
    private Vec3 prev,eye,aim,velocity=Vec3.ZERO;
    private double pan,crane,clock,hold,clearance;
    private Vec3 dolly=Vec3.ZERO,previousTarget;
    RinkShot(Vec3 centre,boolean alongZ,int side){
        this.centre=centre;this.alongZ=alongZ;this.side=side<0?-1:1;
    }
    void trim(double horizontal,double vertical){
        pan=Math.clamp(pan+horizontal,-5.,5.);
        crane=Math.clamp(crane+vertical,-2.5,2.5);
    }
    private double length(Vec3 p){return alongZ?p.z:p.x;}
    private double width(Vec3 p){return alongZ?-p.x:p.z;}
    private Vec3 world(double u,double y,double v){return centre.add(alongZ?-v:u,y,alongZ?u:v);}
    Vec3 bound(Vec3 point){
        var d=point.subtract(centre);
        double x=length(d),z=width(d);
        // Inset the 53 x 29 rounded rectangle by more than the lens half-width.
        double u=Math.clamp(x,-20.5,20.5),v=Math.clamp(z,-8.5,8.5);
        double f=5.45/Math.max(5.45,Math.hypot(x-u,z-v));
        return world(u+(x-u)*f,Math.clamp(d.y,1.12,10.8),v+(z-v)*f);
    }
    private static Vec3 limited(Vec3 value,double max){
        double r=value.lengthSqr();
        return r<=max*max?value:value.scale(max/Math.sqrt(r));
    }
    // Estimate how much the lens must rise to see the puck over a moving
    // player. Work in the horizontal plane with a feathered silhouette.
    static double screen(Vec3 puck,Vec3 eye,Vec3 player,double width,double height){
        double x=eye.x-puck.x,z=eye.z-puck.z,r=x*x+z*z;
        if(r<.01)return 0;
        double dx=player.x-puck.x,dz=player.z-puck.z;
        double t=(dx*x+dz*z)/r;
        if(t<=0 || t>=1.04)return 0;
        double gap=Math.abs(dx*z-dz*x)/Math.sqrt(r);
        double radius=width*.66;
        if(gap>radius+.62)return 0;
        double top=player.y+height+.2;
        double near=Math.max(.035,t-radius/Math.sqrt(r));
        double line=puck.y+near*(eye.y-puck.y);
        // A crossing near the lens only needs a small lift. Reserve the high
        // angle for a contest right on the puck.
        double lift=Math.clamp((top+.25-line)/near/Math.max(1,puck.y+10-eye.y),0.,1.);
        return (1-StickMotion.ease(radius,radius+.62,gap))*lift;
    }
    // Ease the full rail inward around a pillar, well before the lens reaches it.
    // The limit is a function of position, independent of direction or frame time.
    static double setback(double gap,double nearFace){
        return mix(nearFace-.92,14,StickMotion.ease(2.6,10,gap));
    }
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private static void trackAngle(Spring axis,double target,double dt,double rate,double speed,double accel){
        // Integrate angular velocity, not just the angle. A deflection reverses
        // acceleration first, so the view cannot change direction in one frame.
        int n=(int)Math.ceil(dt*120);
        for(int i=0;i<n;i++){
            double h=dt/n;
            double error=target-axis.x;
            double gain=rate+Math.min(5,Math.abs(error)*.25);
            double a=error*gain*gain-2*gain*axis.v;
            double v=Math.clamp(axis.v+h*Math.clamp(a,-accel,accel),-speed,speed);
            axis.x+=(axis.v+v)*.5*h;
            axis.v=v;
        }
    }
    Lens step(Vec3 puck,double elapsed,Space space){
        double dt=Math.clamp(elapsed,0.,.08);
        boolean start=eye==null;
        if(!start && dt<=0)return lens();
        if(start)dt=0;
        clock+=dt;
        if(prev!=null && dt>0){
            Vec3 delta=puck.subtract(prev);
            var sample=delta.scale(1/Math.max(dt,delta.length()/32));
            velocity=velocity.lerp(sample,ease(dt,8));
        }
        prev=puck;
        Vec3 rel=puck.subtract(centre);
        double u=length(rel),z=width(rel);
        double speed=pace.step(StickMotion.ease(5,19,velocity.horizontalDistance()),6.4,dt);
        double close=StickMotion.ease(5,13,z*side);
        shotTime+=dt;
        Plan a=SHOTS[shot],b=SHOTS[(shot+1)%SHOTS.length];
        // A quintic crossfade moves both endpoints with zero initial and final acceleration.
        double blend=StickMotion.ease(a.hold-2.85,a.hold,shotTime);
        if(shotTime>=a.hold){shotTime-=a.hold;shot=(shot+1)%SHOTS.length;}
        double follow=mix(a.follow,b.follow,blend);
        double offset=mix(a.offset,b.offset,blend);
        double rise=mix(a.height,b.height,blend);
        double shoulder=side*(offset+.62*Math.sin(clock*.39));
        double x=u*mix(follow,.31,speed)+shoulder*(1-.82*speed)+pan;
        // Hold the sideline and pull back from the near corners. Do not swivel
        // through a vertical view as the puck reaches the boards.
        double shore=StickMotion.ease(7.5,13.7,side*z);
        x=mix(x,u*.63+shoulder+pan,shore);
        double h=rise+crane+(8.8-rise)*speed*.83+Math.max(0,rel.y-.45)*.42;
        h=mix(h,Math.max(h,8.5),close);
        double w=mix(.40,.1,speed)*z+side*(mix(mix(a.reach,b.reach,blend),12.65,speed)+.26*Math.cos(.42*clock));
        double fov=mix(a.lens,b.lens,blend)+13*speed+5*close;
        if(start){rail.set(x);height.set(h);depth.set(w);zoom.set(fov);}
        double along=rail.step(x,5.9,dt);
        double up=height.step(h,4.2,dt);
        double limit=space.railLimit(world(along,3.2,0),alongZ,side);
        // Keep more standoff on high, fast shots where the lens can see over
        // the support. The sight-line and swept-body checks still run below.
        double high=StickMotion.ease(5.65,8.25,up)*StickMotion.ease(0,5,14-limit);
        up=mix(up,10.6,high);
        limit+=high*3.0;
        double out=Math.min(side*depth.step(w,4.2,dt),limit);
        Vec3 desired=bound(world(along,up,side*out));
        var travel=new Vec3(velocity.x,0,velocity.z);
        var truck=world(rail.v,0,depth.v).subtract(centre);
        double risk=space.traffic(puck,desired,travel,truck);
        if(risk>=avoidHeight && risk>0){avoidUntil=clock+.39;avoidHeight=risk;}
        else if(clock>=avoidUntil)avoidHeight=risk;
        if(start)crowd.set(risk);
        double avoid=crowd.step(avoidHeight,avoidHeight>crowd.x?6.25:3.3,dt);
        if(avoid>.001){
            var off=desired.subtract(puck);
            double inward=1-.44*avoid*(1-.63*speed);
            desired=bound(puck.add(off.x*inward,mix(off.y,centre.y+10.3-puck.y,avoid),off.z*inward));
        }
        zoom.step(fov+3*avoid,2.25,dt);
        // Preview the path before a support or scoreboard fills the shot. Lift
        // before reaching it, then hold clearance briefly through a reversal.
        Vec3 future=bound(desired.add(truck.scale(.47)));
        Vec3 projected=puck.add(velocity.x*.34,0,velocity.z*.34);
        double obstacle=space.rise(puck,desired,projected,future);
        hold-=dt;
        if(obstacle>=clearance && obstacle>0){hold=.32;clearance=obstacle;}
        else if(hold<=0)clearance=obstacle;
        double lift=boom.step(clearance,clearance>boom.x?9:3.6,dt);
        if(lift>.001)desired=bound(desired.add(0,lift,0));
        Vec3 clear=space.frame(puck,desired);
        if(clear==null)return null;
        Vec3 next=bound(clear);
        if(!start){
            // Limit acceleration after a deflection or a change of obstruction.
            // Every substep is integrated before the final swept-volume query.
            Vec3 move=eye;
            int steps=(int)Math.ceil(dt*120);
            for(int i=0;i<steps;i++){
                double step=dt/steps;
                Vec3 target=previousTarget.lerp(next,(i+1.)/steps);
                Vec3 force=target.subtract(move).scale(169).subtract(dolly.scale(26));
                dolly=limited(dolly.add(limited(force,55+24*speed).scale(step)),16+7*speed);
                move=move.add(dolly.scale(step));
            }
            previousTarget=next;
            next=space.sweep(eye,bound(move));
            if(next==null)return null;
            if(next.distanceToSqr(move)>1e-8)dolly=next.subtract(eye).scale(1/dt);
        }
        if(start)previousTarget=next;
        eye=next;
        var focus=puck.add(velocity.x*.078,.36,velocity.z*.078);
        aim=start?focus:aim.lerp(focus,ease(dt,18));
        Vec3 dir=aim.subtract(eye);
        double bearing=Math.toDegrees(Math.atan2(-dir.x,dir.z));
        double tilt=-Math.toDegrees(Math.atan2(dir.y,dir.horizontalDistance()));
        if(start){yawAxis.set(bearing);pitchAxis.set(tilt);}
        else {
            double turn=Math.IEEEremainder(bearing-yawAxis.x,360);
            trackAngle(yawAxis,yawAxis.x+turn,dt,11,91,460);
            trackAngle(pitchAxis,tilt,dt,10,60,280);
        }
        return lens();
    }
    private Lens lens(){return new Lens(eye,(float)yawAxis.x,(float)Math.clamp(pitchAxis.x,-85.,87.),(float)zoom.x);}
}
