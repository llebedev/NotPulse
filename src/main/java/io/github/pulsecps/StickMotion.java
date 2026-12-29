package io.github.pulsecps;

/** Local hand animation. Time is in seconds, positions relative to the vanilla grip. */
final class StickMotion {
    record Pose(double x,double y,double z,double pitch,double yaw,double roll){
        Pose blend(Pose b,double t){
            return new Pose(x+(b.x-x)*t,y+(b.y-y)*t,z+(b.z-z)*t,pitch+(b.pitch-pitch)*t,
                    yaw+(b.yaw-yaw)*t,roll+(b.roll-roll)*t);
        }
    }
    static final Pose REST=new Pose(0,0,0,0,0,0);
    // time, left/right, lift, depth, pitch, yaw, roll. Loaded wrist, drive, follow through, settle.
    private static final double[][] SLAP={
        {0,0,0,0,0,0,0},
        {.072,.049,.043,.041,17,-8,-18},
        {.109,.024,.002,-.016,11,-4,-12},
        {.174,-.208,-.111,-.221,-19,16,19},
        {.227,-.393,.025,-.199,-28,26,43},
        {.273,-.396,.061,-.148,-16,28,47},
        {.367,-.133,.024,-.062,-6,9,15},
        {.449,.009,-.008,.006,2,-2,-3},
        {.526,0,0,0,0,0,0}
    };
    private static final double[][] SNAP={
        {0,0,0,0,0,0,0},
        {.044,.015,.015,.023,7,-4,-8},
        {.100,-.121,-.078,-.153,-16,12,11},
        {.144,-.264,.012,-.149,-20,19,29},
        {.195,-.202,.035,-.082,-9,14,24},
        {.265,-.025,-.002,-.018,1,1,4},
        {.323,0,0,0,0,0,0}
    };
    static final int INSPECT=2, SPIN=3, TOSS=4;
    private static final double LOOK_TIME=2.48;
    private static final Pose WIND=new Pose(.013,-.042,-.030,-5,-2,-6);
    private static final Pose SHOW=new Pose(-.473,.219,-.386,18,8,68);
    private static final Pose TILT=new Pose(-.439,.232,-.344,-5,-16,57);
    private static final Pose SETTLE=new Pose(.007,-.010,.004,1.3,-1,-2);

    // Independent, overlapping gestures. Each reaches zero speed and acceleration
    // at its endpoints, so the wrist can turn while the lift is still settling.
    static double ease(double a,double b,double t){
        double u=Math.clamp((t-a)/(b-a),0.,1.);
        return u*u*u*(10+u*(6*u-15));
    }
    private static Pose inspection(double t){
        double end=LOOK_TIME;
        if(t<=0 || t>=end)return REST;
        Pose preparation=REST.blend(WIND,ease(0,.24,t));
        Pose lifted=SHOW.blend(TILT,ease(.78,1.86,t));
        Pose ready=preparation.blend(lifted,ease(.125,.91,t));
        Pose recover=SETTLE.blend(REST,ease(end-.225,end,t));
        return ready.blend(recover,ease(end-.835,end-.14,t));
    }
    private static double channel(double[][] k,int i,int axis,double f){
        double[] a=k[i],b=k[i+1],before=k[Math.max(0,i-1)],after=k[Math.min(k.length-1,i+2)];
        double dt=b[0]-a[0];
        double va=i==0?0:dt*(b[axis]-before[axis])/(b[0]-before[0]);
        double vb=i+2==k.length?0:dt*(after[axis]-a[axis])/(after[0]-a[0]);
        double inv=1-f;
        return a[axis]*inv*inv*(1+2*f)+b[axis]*f*f*(3-2*f)+f*inv*(inv*va-f*vb);
    }
    static Pose sample(int mode,double t){
        if(mode>=INSPECT)return inspection(t);
        double[][] k=mode==1?SNAP:SLAP;
        if(t<=0 || t>=k[k.length-1][0])return REST;
        int i=0;
        while(t>k[i+1][0])i++;
        double f=(t-k[i][0])/(k[i+1][0]-k[i][0]);
        return new Pose(channel(k,i,1,f),channel(k,i,2,f),channel(k,i,3,f),channel(k,i,4,f),
                channel(k,i,5,f),channel(k,i,6,f));
    }
    private int mode=-1;
    private long start,catchAt;
    private Pose from=REST;
    private float lastSwing;
    static final int ALTAI=4;
    static final String[] GRIPS={"Классика","Низкий","Близкий","Широкий","У льда"};
    private static final Pose[] GRIP={
        REST,new Pose(.008,-.068,-.064,-8,3,7),
        new Pose(.056,.026,.076,7,-4,-9),new Pose(-.079,-.067,-.107,2,9,16),
        new Pose(.06,0,0,0,0,0)
    };
    private double entryInspect;
    private StickDynamics.Frame released;
    private double inspecting(long now){
        if(mode<0)return 0;
        double t=(now-start)*1e-9;
        if(mode<INSPECT)return entryInspect*(1-ease(0,.125,t));
        double end=StickDynamics.duration(mode);
        return ease(0,.67,t)*(1-ease(end-.69,end,t));
    }
    StickDynamics.Frame physical(long now){
        if(mode<0)return null;
        double t=(now-start)*1e-9;
        if(mode>=INSPECT)return StickDynamics.at(mode,t);
        // Keep the body at the interruption point and blend straight into the strike.
        if(released==null || t>=.145)return null;
        return new StickDynamics.Frame(released.body(),released.weight()*(1-ease(0,.145,t)));
    }
    double strikeWeight(long now){
        if(mode<0 || mode>=INSPECT)return 0;
        double t=(now-start)*1e-9;
        double end=mode==1?.323:.526;
        return ease(0,end*.26,t)*(1-ease(end*.6,end,t));
    }
    float packWeight(long now){return (float)(1-inspecting(now));}
    Pose held(long now,Pose action,int index){
        if(index==0)return action;
        Pose base=GRIP[Math.clamp(index,0,GRIP.length-1)];
        base=base.blend(REST,inspecting(now));
        return new Pose(action.x+base.x,action.y+base.y,action.z+base.z,action.pitch+base.pitch,
                action.yaw+base.yaw,action.roll+base.roll);
    }

    void clear(){catchAt=0;mode=-1;from=REST;lastSwing=0;entryInspect=0;released=null;}
    void inspect(long now){inspect(now,false);}
    boolean canInspect(long now){
        if(mode<0)return true;
        double elapsed=(now-start)*1e-9;
        return elapsed>=switch(mode){
            case INSPECT,SPIN,TOSS -> StickDynamics.duration(mode);
            case 1 -> .323;
            default -> .526;
        };
    }
    boolean inspect(long now,boolean spin){
        return inspect(now,spin?SPIN:INSPECT);
    }
    boolean inspect(long now,int gesture){
        if(gesture<INSPECT || gesture>TOSS || !canInspect(now))return false;
        begin(gesture,now);
        return true;
    }
    boolean strike(int style,long now){
        if(mode==style && now-start<(style==1?135_000_000L:192_000_000L))return false;
        begin(style,now);
        return true;
    }
    private void begin(int style,long now){
        entryInspect=inspecting(now);
        released=style<INSPECT?physical(now):null;
        from=read(now);mode=style;start=now;
        catchAt=switch(style){
            case TOSS -> now+Math.round(StickDynamics.CATCH*1e9);
            case SPIN -> now+2_125_000_000L; // support hand closes halfway through braking
            default -> 0;
        };
    }
    boolean takeCatch(long now){
        if(catchAt==0 || now<catchAt)return false;
        long age=now-catchAt;
        catchAt=0;
        return age<110_000_000L;
    }
    Pose action(long now,Pose animated){
        if(mode>=INSPECT)return REST;
        if(released!=null)return sample(mode,(now-start)*1e-9);
        return animated;
    }
    Pose read(long now){
        if(mode<0)return REST;
        double t=(now-start)*1e-9;
        var target=sample(mode,t);
        double f=Math.clamp(t/(mode==1?.047:.079),0.,1.);
        return f>=1 || mode>=INSPECT?target:from.blend(target,f*f*(3-2*f));
    }
    float lift(long now){
        if(mode<0 || mode>=INSPECT)return 0;
        return (float)Math.clamp((900_000_000L-(now-start))/200_000_000.,0.,1.);
    }
    Pose frame(long now,int style,float swing){
        if(swing>0 && (lastSwing<=0 || swing+.08f<lastSwing))strike(style,now);
        lastSwing=swing;
        return read(now);
    }
}
