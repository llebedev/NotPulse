package io.github.pulsecps;

import java.util.Arrays;

/** Rounded features of a completed window, never absolute timestamps, coordinates or raw events. */
public record RhythmEvidence(String rule, boolean sdl, int n, double spanMs, double gapMs, double cv,
        double entropy, double skew, double excess, int lag, double correlation,
        int paired, double holdMs, double spreadMs, double rateCv, double repeatShare,
        double holdIqr, double holdMad, double halfCoverage, int holdBins) {

    private static double r(double value) { return Math.rint(value*10000)/10000; }
    RhythmEvidence as(String reason) {
        return new RhythmEvidence(reason,sdl,n,spanMs,gapMs,cv,entropy,skew,excess,lag,
                correlation,paired,holdMs,spreadMs,rateCv,repeatShare,holdIqr,holdMad,halfCoverage,holdBins);
    }
    static final class Window {
        private final double[] gaps = new double[4096], holds = new double[4096], sorted = new double[4096];
        private final int[] histogram = new int[281], slices = new int[8];

        // The circular buffer includes the latest down. Only earlier buttons have a complete gap.
        RhythmEvidence measure(long[] down,long[] up,int head,int size,boolean nativeClock) {
            int mask=down.length-1, n=0, pairs=0, epochs=0;
            long time=down[head], age=0;
            Arrays.fill(histogram,0);
            while(n+1<size && (n<96 || age<2_400_000_000L) && age<6_000_000_000L) {
                int i=(head-n-1)&mask;
                long dt=down[(i+1)&mask]-down[i];
                age=time-down[i];
                if(dt>=250_000L)epochs++;
                double gap=dt/1e6;
                gaps[n]=gap;
                histogram[Math.min(280,(int)gap)]++;
                holds[n]=-1;
                if(up[i]>=0 && up[i]<=dt) sorted[pairs++]=holds[n]=up[i]/1e6;
                n++;
            }
            if(n<16 || age<1_250_000_000L)return null;
            double span=age/1e6, mean=span/n, s2=0,s3=0,s4=0,h=0;
            Arrays.fill(slices,0);
            for(int i=0;i<n;i++) {
                double d=gaps[i]-mean, q=d*d;
                s2+=q;s3+=d*q;s4+=q*q;
                slices[(int)((time-down[(head-i-1)&mask])*8/(age+1))]++;
            }
            double fluctuation=0;
            for(int count:slices)fluctuation+=Math.pow(count-n/8.,2);
            double rateCv=Math.sqrt(fluctuation/8)*8/n;
            for(int count:histogram)if(count!=0) {
                double p=(double)count/n;
                h-=p*Math.log(p)/Math.log(2);
            }
            double sd=Math.sqrt(s2/n), cv=sd/mean;
            double skew=sd<.00001?0:s3/(s2*sd), kurt=sd<.00001?0:s4*n/(s2*s2)-3;
            int lag=0;
            double correlation=0,repeatShare=0;
            if(sd>=.1 && n>=32 && mean>=12) {
                for(int k=1;k<=Math.min(24,n/4);k++) {
                    double covariance=0;
                    int matches=0;
                    for(int i=k;i<n;i++){
                        covariance+=(gaps[i]-mean)*(gaps[i-k]-mean);
                        if(holds[i]>=0 && holds[i-k]>=0 && Math.abs(holds[i]-holds[i-k])<=1.2
                                && Math.abs(gaps[i]-gaps[i-k])<=1.5)matches++;
                    }
                    double rho=covariance/s2;
                    if(rho>correlation) {
                        lag=k;correlation=rho;repeatShare=(double)matches/(n-k);
                    }
                }
            }
            Arrays.sort(sorted,0,pairs);
            double middle=pairs==0?0:sorted[pairs/2];
            double spread=pairs==0?0:sorted[pairs*9/10]-sorted[pairs/10];
            double iqr=pairs==0?0:sorted[pairs*3/4]-sorted[pairs/4];
            // Use deviations from the median, so one delayed release cannot dominate the series.
            for(int i=0;i<pairs;i++)sorted[i]=Math.abs(sorted[i]-middle);
            Arrays.sort(sorted,0,pairs);
            double mad=pairs==0?0:sorted[pairs/2];
            double coverage=0;
            int bins=0;
            String reason="";
            if(nativeClock && n>=18 && span>=1800 && epochs>=n*.9 && pairs>=n*.90) {
                // Timer jitter can move entire pulses. A repeatable down-to-up delay survives it.
                // Both halves must independently contain the same very narrow band.
                int early=0,late=0;
                long band=0;
                for(int i=0;i<n;i++) if(Math.abs(holds[i]-middle)<=.55) {
                    if(i<n/2)late++;else early++;
                    band|=1L<<(int)Math.round((holds[i]-middle+.55)*50);
                }
                coverage=Math.min((double)early/(n-n/2),(double)late/(n/2));
                bins=Long.bitCount(band);
                boolean locked=coverage>=.83;
                // A wider gap distribution needs stronger evidence on a second axis.
                // Keep the 10th–90th percentile width below half a millisecond
                // for at least 30 completed pairs and at least 2.5 seconds.
                boolean narrowHolds=pairs>=30 && span>=2500 && spread<=.45 && cv<=.25;
                if(locked && middle>=6 && middle<=22 && spread<=.85 && mean>=12 && mean<=200
                        && cv<=.32 && rateCv<=.36 && (cv<=.12 || mean<=55 || h<=3.35 || narrowHolds))
                    reason="fixed_hold";
                // Random start times can coexist with tightly timed releases.
                // Require a compact core in *both* halves and several sub-ms values.
                // Restrict this fallback to varied pacing with a precise SDL clock.
                if(reason.isEmpty() && n>=20 && span>=2300 && pairs>=.95*n && epochs>=.95*n
                        && mean>=16 && mean<=215 && cv>=.075 && cv<=.63 && rateCv<=.52
                        && middle>=7 && middle<=18 && coverage>=.72 && iqr<=.50
                        && mad<=.17 && bins>=4)
                    reason="locked_release";
                if(n>=32 && span>=2600 && lag>=2 && correlation>.69 && repeatShare>=.9 && cv>=.04)
                    reason="loop";
            }
            // Coalescing distorts individual gaps. Require a sustained extreme rate across eight slices.
            if(reason.isEmpty() && n>=120 && span>=2400 && mean<=20 && rateCv<=.15 && epochs>=32
                    && (pairs>=n*.9 || (pairs==0 && mean<=12 && rateCv<=.08)))
                reason="sustained";
            return new RhythmEvidence(reason,nativeClock,n,r(span),r(mean),r(cv),r(h),r(skew),r(kurt),
                    lag,r(correlation),pairs,r(middle),r(spread),r(rateCv),r(repeatShare),r(iqr),r(mad),r(coverage),bins);
        }
    }
}
