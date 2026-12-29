package io.github.pulsecps;

import java.util.ArrayList;

/** Monotonic nanosecond times. All access happens on the client thread. */
public final class ClickMeter {
    private static final long SECOND = 1_000_000_000L;
    private final Cadence cadence = new Cadence();
    private final ArrayList<Long> times = new ArrayList<>();
    public record Reading(int cps, int peak, boolean regular) {
        public static final Reading ZERO = new Reading(0, 0, false);
    }

    public RhythmEvidence evidence(){return cadence.evidence();}

    public void clear() { times.clear(); cadence.clear(); }

    public void press(long now) {
        press(now,now,false);
    }

    public void press(long now,long event,boolean nativeTime) {
        times.add(now);
        cadence.press(event,now,nativeTime);
    }

    public void release(long event,boolean nativeTime) {
        cadence.release(event,nativeTime);
    }

    /** Maximum clicks in any one-second span within the selected history.
     * Moving both ends catches bursts missed by sampling only on game ticks. */
    public Reading read(long now, int seconds) {
        int expired = 0;
        while (expired < times.size() && now - times.get(expired) >= 10 * SECOND) expired++;
        if (expired != 0) times.subList(0, expired).clear();
        if (times.isEmpty()) return Reading.ZERO;

        int left = 0, peak = 0;
        for (int right = 0; right < times.size(); right++) {
            long t = times.get(right);
            if (now - t >= seconds * SECOND) {
                left = right + 1;
                continue;
            }
            while (t - times.get(left) >= SECOND) left++;
            peak = Math.max(peak, right - left + 1);
        }
        int first = times.size();
        while (first > 0 && now - times.get(first - 1) < SECOND) first--;
        return new Reading(times.size() - first, peak, cadence.active(now));
    }
}
