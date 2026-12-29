package io.github.pulsecps;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Rotation of a solid cylinder about a prescribed (Minecraft) trajectory.
 * Units are blocks and seconds. Mass cancels in both inertia and impulses.
 * Packets give no strike point, so the lever arm is inferred, never random.
 */
public final class PuckDynamics {
    private static final int STEPS=8;
    private static final double STEP=1.0/(20*STEPS);
    private final double r,h,transverse,axial;
    private final Quaterniond old=new Quaterniond(),q=new Quaterniond(),turn=new Quaterniond();
    private final Vector3d momentum=new Vector3d(),normal=new Vector3d(),omega=new Vector3d();
    private double px,py,pz,vx,vy,vz,gap,oldGap;
    private int tick,hitTime;
    private boolean started,touch;
    public record Pose(double x,double y,double z,double w,double lift) {}

    public PuckDynamics(double width,double height){
        r=width*.5; h=height*.5;
        transverse=(3*r*r+4*h*h)/12;
        axial=r*r*.5;
    }
    private void reset(int time,double x,double y,double z,double floor,int hurt){
        px=x;py=y;pz=z;tick=time;oldGap=gap=floor;hitTime=hurt;touch=floor<.01;
        vx=vy=vz=0;started=true;momentum.zero();old.identity();q.identity();
    }
    public void tick(int time,double x,double y,double z,double floor,int hurt,int side){
        double dx=x-px,dy=y-py,dz=z-pz;
        if(!started || time!=tick+1 || dx*dx+dy*dy+dz*dz>16){
            reset(time,x,y,z,floor,hurt);return;
        }
        tick=time;px=x;py=y;pz=z;
        old.set(q);oldGap=gap;gap=floor;
        double u=dx*20,v=dy*20,w=dz*20;
        double speed=Math.hypot(u,w),lastSpeed=Math.hypot(vx,vz);
        double kick=Math.hypot(u-vx,w-vz);
        boolean hit=hurt>hitTime;
        hitTime=hurt;
        // Spin comes from the tangential component of a deflection. For a
        // straight strike the direction flag supplies the missing handedness.
        double cross=vz*u-vx*w;
        double tangent=lastSpeed>.25?cross/lastSpeed:0;
        if(kick>.7 || hit){
            double spin=Math.abs(tangent)>.35?tangent:
                    (speed>lastSpeed+.7 || hit?Math.copySign(Math.min(kick,speed),side):0);
            momentum.y+=r*.14*Math.clamp(spin,-14,14);
        }
        // v is measured from the displayed entity, including packet interpolation.
        // Transfer the upward impulse at an eccentric contact on the disc.
        if(v>.18 && (oldGap<.025 || v-vy>1.1 || hit)){
            double vertical=Math.max(0,v-Math.max(0,vy));
            double arm=r*(.13+.16*Math.clamp(vertical/8,0,1));
            double impulse=arm*vertical;
            if(speed>.08){
                momentum.x+=w/speed*impulse;
                momentum.z-=u/speed*impulse;
            }else momentum.x+=impulse*.44;
        }
        if(momentum.lengthSquared()>1e-14 || Math.abs(q.x)+Math.abs(q.z)>1e-8){
            for(int i=1;i<=STEPS;i++){
                double distance=oldGap+(gap-oldGap)*i/STEPS;
                integrate(distance,Math.min(vy,v),speed);
            }
        }else touch=gap<.01;
        vx=u;vy=v;vz=w;
    }

    private double support(double cos,double sin){
        // Three points of the bevel profile, measured from the centre.
        return Math.max(Math.max(r*.93*sin+h*cos,r*.984*sin+h*.94*cos),
                        r*sin+h*.82*cos);
    }

    private void integrate(double distance,double incoming,double speed){
        q.transformUnitPositiveY(normal);
        double cos=Math.min(1,Math.abs(normal.y)),sin=Math.hypot(normal.x,normal.z);
        double sign=normal.y<0?-1:1;
        boolean contact=distance<=support(cos,sin)-h+.004;
        if(contact){
            // Shortest restoring axis to either flat face. It works upside down too.
            double ax=sin>1e-9?-normal.z*sign/sin:0,az=sin>1e-9?normal.x*sign/sin:0;
            if(!touch && sin>.002){
                double lever=Math.max(.04*r,r*cos-h*sin);
                double vn=incoming+lever*(ax*momentum.x+az*momentum.z)/transverse;
                double impulse=-1.16*Math.min(0,vn)/(1+lever*lever/transverse);
                momentum.x+=ax*lever*impulse;
                momentum.z+=az*lever*impulse;
            }
            // Damped edge rocking, then rolling friction on the flat surface.
            double torque=transverse*18*18*Math.atan2(sin,cos);
            momentum.x+=(ax*torque-24*momentum.x)*STEP;
            momentum.z+=(az*torque-24*momentum.z)*STEP;
            momentum.y*=Math.exp(-STEP*(speed<.12?3.9:.66));
        }else{
            // During free flight conserve angular momentum apart from weak air drag.
            momentum.mul(Math.exp(-.18*STEP));
        }
        touch=contact;
        // World inverse inertia for an axisymmetric rigid body, I^-1 L.
        double along=normal.dot(momentum)*(1/axial-1/transverse);
        omega.set(momentum).mul(1/transverse).fma(along,normal);
        double rate=omega.length();
        if(rate>21){
            momentum.mul(21/rate);omega.mul(21/rate);rate=21;
        }
        if(rate>1e-9){
            turn.fromAxisAngleRad(omega.x,omega.y,omega.z,rate*STEP);
            q.premul(turn).normalize();
        }
    }

    public Pose sample(double fraction){
        double t=Math.clamp(fraction,0,1);
        Quaterniond a=old.slerp(q,t,new Quaterniond()).normalize();
        double cos=Math.clamp(Math.abs(1-2*(a.x*a.x+a.z*a.z)),0,1);
        double gapNow=oldGap+(gap-oldGap)*t;
        double lift=Math.max(0,support(cos,Math.sqrt(1-cos*cos))-h-gapNow);
        return new Pose(a.x,a.y,a.z,a.w,lift);
    }
}
