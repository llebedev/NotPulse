package io.github.pulsecps;

import static io.github.pulsecps.StickMotion.*;

/**
 * Camera-relative rigid shaft. Metres, seconds and radians. Solve in advance at 240 Hz:
 * a missed render frame or a pause never changes the release impulse or the catch.
 * The blade moves the centre of mass toward the heel by about 1.4 model pixels.
 */
final class StickDynamics {
    private static final int HZ=240;
    private static final double DT=1.0/HZ, G=9.81, TAU=2*Math.PI;
    static final double RELEASE=.90, CATCH=1.46;
    // Moment of inertia / mass of a 1.12 m rod with 16% of its mass at the blade.
    private static final double INERTIA=.84*1.12*1.12/12+.84*.16*.54*.54;
    record Body(double x,double y,double z,double angle,double yaw,double twist,
                double grip,double support,double air) {
        Body mix(Body b,double f){
            return new Body(x+(b.x-x)*f,y+(b.y-y)*f,z+(b.z-z)*f,angle+(b.angle-angle)*f,
                    yaw+(b.yaw-yaw)*f,twist+(b.twist-twist)*f,grip+(b.grip-grip)*f,
                    support+(b.support-support)*f,air+(b.air-air)*f);
        }
    }
    record Frame(Body body,double weight) {}
    static double duration(int mode){return mode==SPIN?2.90:mode==TOSS?2.66:2.48;}
    private static final class Axis {
        double p,v;
        Axis(double p){this.p=p;}
        // Compliant hand contact with viscous damping. Impulses persist across targets.
        void follow(double target,double frequency,double damping){
            v+=(frequency*frequency*(target-p)-2*damping*frequency*v)*DT;
            p+=v*DT;
        }
    }
    /** Live rotational lag in the camera frame, independent of the gesture clock. */
    static final class Sway {
        private long last;
        private double yaw,pitch;
        private final Axis lateral=new Axis(0),vertical=new Axis(0);
        void reset(){last=0;lateral.p=lateral.v=vertical.p=vertical.v=0;}
        void update(long now,double yaw,double pitch,double free){
            double dt=(now-last)*1e-9;
            if(last==0 || dt>.17 || dt<0)reset();
            else if(dt>0){
                double k=13-6*free;
                double x=Math.toRadians(Math.IEEEremainder(yaw-this.yaw,360));
                double y=Math.toRadians(pitch-this.pitch);
                advance(lateral,dt,k,-x*(.25+.35*free));
                advance(vertical,dt,k,y*(.19+.38*free));
            }
            this.yaw=yaw;this.pitch=pitch;last=now;
        }
        // Exact solution of x'' + 2k x' + k²x = 0 for each camera impulse.
        private void advance(Axis a,double dt,double k,double impulse){
            a.p=Math.clamp(a.p+impulse,-.105,.105);
            double c=a.v+k*a.p,decay=Math.exp(-k*dt);
            a.p=(a.p+c*dt)*decay;
            a.v=(a.v-k*c*dt)*decay;
        }
        float x(){return (float)lateral.p;}
        float y(){return (float)vertical.p;}
    }

    private static final Body[][] MOTION={solve(INSPECT),solve(SPIN),solve(TOSS)};
    private static Body[] solve(int mode){
        var x=new Axis(.06);var y=new Axis(-.31);var z=new Axis(-.93);
        var angle=new Axis(-.36);var yaw=new Axis(-.29);var twist=new Axis(.22);
        Body[] frames=new Body[(int)Math.ceil(duration(mode)*HZ)+2];
        for(int i=0;i<frames.length;i++){
            double t=i*DT;
            double grip=.444,support=1,air=0;
            if(mode==SPIN){
                double load=ease(.17,.58,t),push=ease(.50,1.04,t),brake=ease(1.64,2.14,t);
                double coast=ease(.45,.94,t)*(1-ease(1.65,2.20,t));
                grip-=.394*coast;
                support=1-ease(.33,.69,t)+ease(1.93,2.32,t);
                if(t<.575)angle.follow(-.24-.29*load,19,.78);
                else if(t<1.619){
                    // Wrist torque falls to zero after the flick. Gravity still acts
                    // about the sliding point of support, with weak rolling friction.
                    double u=Math.clamp((t-.575)/.32,0.,1.);
                    double torque=4.78*Math.sin(u*Math.PI)+G*grip*Math.cos(angle.p)-.024*angle.v;
                    angle.v+=DT*torque/(INERTIA+grip*grip);
                    angle.p+=DT*angle.v;
                }else angle.follow(TAU-.22+.12*(1-brake),13,.72);
                yaw.follow(-.34+.65*push-.46*brake,12,.81);
                twist.follow(-.30+.68*load-.89*push+.65*brake,15,.74);
                // The wrist travels across the body. Rotating about a moving,
                // off-centre support produces an orbit rather than a fixed screen pivot.
                double offset=grip*coast;
                double drive=ease(.53,.87,t)-ease(.87,1.34,t);
                double absorb=ease(1.47,1.77,t)-ease(1.77,2.14,t);
                x.follow(-.055+.124*load-.149*push+.071*brake+.072*drive-offset*Math.cos(angle.p),24,.85);
                y.follow(-.175-.083*load+.229*push-.133*brake+.086*drive-.087*absorb-offset*Math.sin(angle.p),24,.83);
                z.follow(-.92-.28*coast-.045*push+.063*absorb,17,.86);
            }else if(mode==TOSS){
                double dip=ease(.36,.72,t),recover=ease(1.48,1.98,t);
                if(i==Math.round(RELEASE*HZ)){
                    // Impulse from both wrists. Flight is unconstrained until the palms
                    // meet the shaft again. Give it one roll around its long axis.
                    x.v=-.21;y.v=G*(CATCH-RELEASE)*.5;z.v=-.075;
                    angle.v=.61;twist.v=TAU/(CATCH-RELEASE);yaw.v=.33;
                }
                if(t>=RELEASE && t<CATCH){
                    x.p+=x.v*DT;z.p+=z.v*DT;
                    y.p+=y.v*DT-G*DT*DT/2;y.v-=G*DT;
                    angle.p+=angle.v*DT;twist.p+=twist.v*DT;yaw.p+=yaw.v*DT;
                }else{
                    boolean caught=t>=CATCH;
                    double lift=ease(.695,1.015,t);
                    x.follow(caught?-.098+.06*recover:.024,17,.8);
                    y.follow(caught?-.245+.105*recover:-.139-.222*dip+.47*lift,21,.68);
                    z.follow(-.965-.088*dip+.11*recover,17,.78);
                    angle.follow(caught?.145-.38*recover:-.17-.10*dip,17,.76);
                    yaw.follow(caught?.05-.3*recover:-.18,13,.83);
                    twist.follow(caught?TAU-.08+.31*recover:.22-.33*dip,19,.72);
                }
                air=Math.max(0,Math.min(t-RELEASE,CATCH-t));
            }else{
                double lift=ease(.04,.74,t),read=ease(.71,1.62,t),settle=ease(1.60,2.16,t);
                double press=ease(.51,.81,t)-ease(.81,1.13,t);
                double release=ease(1.34,1.64,t)-ease(1.64,1.98,t);
                grip-=.063*lift-.048*settle;
                support=1-ease(1.78,2.10,t);
                x.follow(.045-.165*lift+.158*read-.067*settle,16,.75);
                y.follow(-.27+.198*lift-.045*read-.085*settle-.047*press+.036*release,16,.74);
                z.follow(-.99+.166*lift-.128*read+.027*settle,15,.8);
                angle.follow(-.38+.268*lift-.269*read+.11*settle+.117*press-.088*release,15,.77);
                yaw.follow(-.30+.47*lift-.54*read+.15*settle,13,.78);
                twist.follow(.16-.90*lift+1.81*read-1.10*settle,14,.68);
            }
            frames[i]=new Body(x.p,y.p,z.p,angle.p,yaw.p,twist.p,grip,support,air);
        }
        return frames;
    }
    static Frame at(int mode,double t){
        if(t<=0 || t>=duration(mode))return null;
        var frames=MOTION[mode-INSPECT];
        int i=(int)(t*HZ);
        return new Frame(frames[i].mix(frames[i+1],t*HZ-i),
                ease(0,.63,t)*(1-ease(duration(mode)-.64,duration(mode),t)));
    }
}
