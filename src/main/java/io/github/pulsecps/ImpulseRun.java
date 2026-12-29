package io.github.pulsecps;

import java.util.Arrays;

/**
 * Independent evidence for software clicks that send down/up in immediate succession.
 * SDL may deliver multiple clicks in one poll, so the rate is measured over a time
 * span and the cadence test uses local gaps, not accumulated clock drift.
 */
final class ImpulseRun {
    private static final long MS=1_000_000L;
    private static final int CAP=4096, MASK=CAP-1;
    private final long[] down=new long[CAP], up=new long[CAP], gaps=new long[CAP];
    private int head,size;
    private long checked;
    private boolean nativeClock;

    private final RhythmEvidence.Window window=new RhythmEvidence.Window();
    private RhythmEvidence metrics;
    private long measured;
    RhythmEvidence metrics(){return metrics;}
    void clear(){size=0;metrics=null;measured=0;}
    void up(long time,boolean precise){
        if(size>0 && nativeClock==precise && up[head]<0 && time>=down[head])up[head]=time-down[head];
    }
    boolean press(long time,boolean precise) {
        if(size>0 && (precise!=nativeClock || time<down[head] || time-down[head]>280*MS))clear();
        if(size==0)checked=time;
        nativeClock=precise;
        head=(head+1)&MASK;
        down[head]=time;up[head]=-1;
        size=Math.min(size+1,CAP);
        if(size<17 || time-checked<32*MS)return false;
        checked=time;
        if(metrics==null || time-measured>=100*MS) {
            measured=time;
            metrics=window.measure(down,up,head,size,nativeClock);
            if(metrics!=null && !metrics.rule().isEmpty())return true;
        }
        int n=0,instant=0,valid=0,epochs=0;
        long age=0;
        // A single burst, a few double clicks, or one delayed frame aren't a run.
        while(n+1<size && (n<16 || age<1250*MS)){
            int a=(head-n-1)&MASK;
            long delta=down[(a+1)&MASK]-down[a];
            gaps[n++]=delta;
            age=time-down[a];
            if(delta>=MS/4)epochs++;
            if(up[a]>=0 && up[a]<=delta){
                valid++;
                if(up[a]<=2*MS)instant++;
            }
        }
        if(age<1250*MS || epochs<12 || n<16)return false;
        double mean=(double)age/n;
        // Sustained, very fast streams may be quantized down to zero-length
        // intervals. Require complete button pairs across distinct time slices.
        if(mean<18*MS && valid*10>=9*n && instant*10>=8*n) {
            int occupied=0;
            for(int i=1;i<=n;i++) {
                int slot=(int)((time-down[(head-i)&MASK])*8/(age+1));
                occupied|=1<<slot;
            }
            return Integer.bitCount(occupied)==8;
        }
        if(mean<4*MS || mean>220*MS || valid*10<9*n)return false;
        Arrays.sort(gaps,0,n);
        long center=gaps[n/2];
        if(center<=0)return false;
        long tolerance=Math.clamp(center/10,3*MS,10*MS);
        int close=0;
        for(int i=0;i<n;i++)if(Math.abs(gaps[i]-center)<=tolerance)close++;
        // Narrowly repeated down/up pulses together with a stable spacing.
        if(instant*10>=9*n) {
            if(close*5>=4*n)return true;
            // A 100 ms timer seen on a 16 ms poll grid alternates 96 and 112 ms.
            // Accept neighbouring frame slots only when all pairs are immediate.
            if(instant==n && center>=45*MS && gaps[n*9/10]-gaps[n/10]<=18*MS
                    && Math.abs(center-mean)<10*MS)return true;
        }
        // Some clickers hold the button for a fixed short duration.
        if(n<30 || close*10<9*n || center<6*MS)return false;
        int stable=0;
        for(int i=1;i<=n;i++){
            int a=(head-i)&MASK;
            if(up[a]>=0 && up[a]<=down[(a+1)&MASK]-down[a])gaps[stable++]=up[a];
        }
        Arrays.sort(gaps,0,stable);
        return gaps[stable/2]<=14*MS && gaps[stable*9/10]-gaps[stable/10]<=2*MS
                && mean<19*MS;
    }
}
