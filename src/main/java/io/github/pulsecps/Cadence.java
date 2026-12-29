package io.github.pulsecps;

import java.util.Arrays;

/**
 * Local timing evidence. Time in nanoseconds, independent of CPS and the displayed peak.
 * The relay receives just the result. No input trace leaves the client.
 */
final class Cadence {
    private static final long MS=1_000_000L, MIN_RUN=2400*MS, HOLD=4000*MS;
    private static final int CAP=512, MIN_GAPS=36;
    private final long[] down=new long[CAP], held=new long[CAP];
    private final ImpulseRun impulses=new ImpulseRun();
    private int size, head;
    private boolean flagged, nativeTime;
    private long lastMatch;

    private RhythmEvidence lastEvidence;
    RhythmEvidence evidence(){return flagged?lastEvidence:null;}
    void clear() { size=head=0;flagged=false;lastEvidence=null;impulses.clear(); }
    private void mark(long now,String fallback){
        var sample=impulses.metrics();
        if(sample!=null)lastEvidence=sample.rule().isEmpty()?sample.as(fallback):sample;
        flagged=true;lastMatch=now;
    }

    private int index(int age) {return (head-age)&(CAP-1);}
    private long time(int age) {return down[index(age)];}

    void press(long event, long arrival, boolean precise) {
        if(impulses.press(event,precise))mark(arrival,"pulse");
        if(size>0) {
            long gap=event-time(0);
            // Never use coalesced events or splice samples across a pause / clock change.
            if(precise!=nativeTime || gap<4*MS || gap>260*MS) size=0;
        }
        nativeTime=precise;
        head=index(-1);down[head]=event;held[head]=-1;
        size=Math.min(CAP,size+1);
        if(size<=MIN_GAPS || time(0)-time(size-1)<MIN_RUN) return;
        int n=MIN_GAPS;
        while(n+1<size && time(0)-time(n)<MIN_RUN)n++;
        // Test a straight clock first, then short repeating cycles, using complete cycles only.
        for(int period=1;period<=4;period++) {
            int steps=n+(period-n%period)%period;
            if(steps>=size)continue;
            if(matches(steps,period)){
                mark(arrival,period==1?"clock":"cycle");break;
            }
        }
    }

    void release(long event,boolean precise) {
        impulses.up(event,precise);
        if(size==0 || nativeTime!=precise || held[head]>=0)return;
        long duration=event-time(0);
        if(duration>=0 && duration<=260*MS)held[head]=duration;
    }

    boolean active(long now) {
        if(flagged && now-lastMatch>=HOLD) flagged=false;
        return flagged;
    }

    private final double[] phaseOffsets=new double[4];

    private boolean matches(int n,int period) {
        double mean=(time(0)-time(n))/(double)n;
        if(mean<5*MS || mean>200*MS)return false;
        int cycles=n/period;
        // A tiny SD of individual gaps alone is not enough. Measure drift from the
        // repeated timing template over the whole run, including the intervening beats.
        Arrays.fill(phaseOffsets,0);
        for(int i=1;i<=n;i++)phaseOffsets[i%period]+=(time(0)-time(i)-i*mean)/cycles;
        double tolerance=Math.min(1.6*MS,mean*.027);
        double residual=0,scatter=0,holdMean=0,holdM2=0;
        int durations=0, outliers=0;
        for(int i=1;i<=n;i++) {
            double error=time(0)-time(i)-i*mean-phaseOffsets[i%period];
            if(Math.abs(error)>4*tolerance)return false;
            if(Math.abs(error)>2.5*tolerance)outliers++;
            residual+=error*error;
            long gap=time(i-1)-time(i);
            double diff=gap-mean-phaseOffsets[i%period]+phaseOffsets[(i-1)%period];
            scatter+=diff*diff;
            long duration=held[index(i)];
            if(duration>=0 && duration<gap) {
                double d=duration-holdMean;
                holdMean+=d/++durations;
                holdM2+=d*(duration-holdMean);
            }
        }
        if(outliers>n/20 || residual>n*tolerance*tolerance || scatter>n*3*tolerance*tolerance)return false;
        int block=(cycles/3)*period;
        double band=Math.min(.012*mean, .85*MS);
        for(int section=0;section<3;section++) {
            int start=section==2?n-block:section*block;
            if(Math.abs((time(start)-time(start+block))/(double)block-mean)>band)return false;
        }
        // Alternating human techniques and frame-locked input can resemble a cycle.
        // Require independent evidence from releases in those cases.
        boolean repeatHold=durations*10>=n*9 && holdM2<=durations*Math.pow(Math.min(1.8*MS,mean*.035),2);
        if(period>1 || durations>0) return repeatHold;
        // A down-only source must be extremely stable and unpatterned.
        return residual<=n*Math.pow(Math.min(.65*MS,mean*.012),2);
    }
}
