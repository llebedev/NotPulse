package io.github.pulsecps;

/** Local secondary motion in metres. Only the held model and its attached rig inherit this transform. */
final class StickInertia {
    private static final class Spring {
        double x,v;
        void reset(){x=v=0;}
        // Exact solution of x'' + 2a x' + (a²+b²)x = 0 between velocity samples.
        void advance(double dt,double a,double b,double impulse){
            double e=Math.exp(-a*dt),c=Math.cos(b*dt),s=Math.sin(b*dt)/b;
            double next=e*(x*c+(v+a*x)*s);
            v=Math.clamp(e*(v*c-(a*v+(a*a+b*b)*x)*s)+impulse,-1.7,1.7);
            x=next;
        }
    }
    private final Spring side=new Spring(),lift=new Spring(),depth=new Spring();
    private long last;
    private double vx,vy,vz,stride,pace,breath,rest;
    float x,y,z,pitch,roll;

    void reset(){
        side.reset();lift.reset();depth.reset();
        last=0;stride=pace=breath=rest=0;
        x=y=z=pitch=roll=0;
    }

    void update(long now,double yaw,double dx,double dy,double dz,boolean grounded,double action){
        double dt=(now-last)*1e-9;
        if(last==0 || dt<0 || dt>.2){
            reset();
        }else if(dt>0){
            // Difference in world space first. Turning on the same line of travel
            // must not generate a braking impulse.
            double angle=Math.toRadians(yaw),c=Math.cos(angle),s=Math.sin(angle);
            double forward=Math.clamp((dz-vz)*c-(dx-vx)*s,-7.,7.);
            double lateral=Math.clamp((vx-dx)*c+(vz-dz)*s,-7.,7.);
            double vertical=Math.clamp(dy-vy,-7.,9.);
            side.advance(dt,10,12,-.115*lateral);
            depth.advance(dt,10,10,.135*forward);
            lift.advance(dt,11,15,-.14*vertical+.072*Math.min(0,forward));

            double speed=grounded?Math.min(7,Math.hypot(dx,dz)):0;
            stride=(stride+speed*dt*2.35)%(2*Math.PI);
            pace+=(Math.min(1,speed/4.5)-pace)*(-Math.expm1(-dt*12));
            rest+=(1-action-rest)*(-Math.expm1(-dt*(action>.25?16:4)));
            breath=(breath+dt*1.57)%(2*Math.PI);
            double step=pace*(1-.78*action);
            double lean=Math.sin(stride)*step;
            double bounce=(Math.cos(2*stride)-.18*Math.sin(stride))*step;
            double inhale=rest*(1-.72*pace)*Math.sin(breath);
            double carried=1-.55*action;
            x=(float)(carried*side.x+.009*lean);
            y=(float)(carried*lift.x+.007*bounce+.0045*inhale);
            z=(float)(carried*depth.x+.0025*inhale);
            pitch=(float)(.31*y-.18*z+.003*bounce);
            roll=(float)(-.48*x-.006*lean);
        }
        vx=dx;vy=dy;vz=dz;last=now;
    }
}
