package io.github.pulsecps;

/** The duration at first observation is the reference when the client joins mid-effect. */
public final class EffectClock {
    private int previous, total;
    public record Reading(String time, int seconds, float fraction, int stock) {
        public static final Reading EMPTY = new Reading("", 0, 0, 0);
    }
    private Reading last = Reading.EMPTY;
    public Reading update(int ticks, float tickrate, int stock) {
        if (ticks <= 0 || ticks > previous) total = ticks;
        previous = ticks;
        int seconds = ticks < 0 ? -1 : (int)Math.ceil(ticks / (double)Math.max(1f, tickrate));
        String text = last.seconds == seconds ? last.time : format(seconds);
        return last = new Reading(text, seconds, ticks < 0 ? 1f : total > 0 ? ticks / (float)total : 0f, stock);
    }
    static String format(int seconds) {
        if (seconds < 0) return "∞";
        if (seconds == 0) return "";
        return seconds / 60 + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60;
    }
}
