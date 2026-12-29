package arena;

import com.google.gson.Gson;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

/** Call tick on each game tick, including pauses. All input durations are milliseconds. */
public final class ArenaClock implements AutoCloseable {
    public record Removal(UUID id, int slot, long remainingMs) {}
    private record Penalty(String id, int slot, int seconds) {}
    private record Frame(int seconds, int tenths, boolean running, String finishId, List<Penalty> penalties) {}
    private final Gson gson = new Gson();
    private final HttpClient client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(2)).version(HttpClient.Version.HTTP_1_1).build();
    private final URI endpoint;
    private Frame last;
    private Frame pendingZero;
    private long next, rtt = -1;
    private boolean busy, closed;
    private volatile String status = "Idle";

    public ArenaClock(String endpoint) {
        this.endpoint = URI.create(endpoint);
        if (this.endpoint.getHost() == null || !Set.of("http","https").contains(this.endpoint.getScheme())
            || !this.endpoint.getPath().endsWith("/api/clock") || this.endpoint.getUserInfo() != null
            || this.endpoint.getQuery() != null || this.endpoint.getFragment() != null)
            throw new IllegalArgumentException("Expected full URL ending in /api/clock");
    }

    public String status() { return status; }

    private static int seconds(long ms) {
        if (ms < 0 || ms > 5_999_000) throw new IllegalArgumentException("Time outside 00:00..99:59");
        return (int)((ms + 999) / 1000);
    }

    public synchronized void tick(long remainingMs, boolean running, UUID finishId, List<Removal> active) {
        if (closed) return;
        int sec = seconds(remainingMs);
        int tenths = remainingMs <= 10000 ? (int)((remainingMs + 99) / 100) : -1;
        var penalties = new ArrayList<Penalty>();
        var ids = new HashSet<UUID>();
        var slots = new HashSet<Integer>();
        for (Removal p : active) {
            if (p.slot < 1 || p.slot > 4 || p.id == null || p.remainingMs <= 0 ||
                !ids.add(p.id) || !slots.add(p.slot)) throw new IllegalArgumentException("Invalid active penalty");
            penalties.add(new Penalty(p.id.toString(), p.slot, seconds(p.remainingMs)));
        }
        penalties.sort(Comparator.comparingInt(Penalty::slot));
        Frame frame = new Frame(sec, tenths, running && sec > 0,
            sec == 0 && finishId != null ? finishId.toString() : null, penalties);
        if (busy) {
            if (sec == 0 && !frame.equals(last)) pendingZero = frame;
            return;
        }
        send(frame);
    }

    private void send(Frame frame) {
        long start = System.nanoTime();
        if (frame.equals(last) && start - next < 0) return;
        var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(3))
            .header("Content-Type","application/json").header("X-Hockey-Rtt", Long.toString(rtt))
            .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(frame))).build();
        last = frame;
        next = start + 1_000_000_000L;
        busy = true;
        try {
            client.sendAsync(request, HttpResponse.BodyHandlers.discarding()).whenComplete((res, error) -> {
                synchronized (ArenaClock.this) {
                    busy = false;
                    if (closed) return;
                    if (error != null) status = "Offline";
                    else {
                        rtt = (System.nanoTime() - start) / 1_000_000;
                        status = "HTTP " + res.statusCode();
                    }
                    if (pendingZero != null) {
                        Frame zero = pendingZero;
                        pendingZero = null;
                        send(zero);
                    }
                }
            });
        } catch (RuntimeException error) {
            busy = false;
            status = "Offline";
        }
    }

    @Override public synchronized void close() {
        closed = true;
        pendingZero = null;
        client.shutdown();
        status = "Stopped";
    }
}
