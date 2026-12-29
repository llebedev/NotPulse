package io.github.pulsecps;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Tick-thread owner. The HTTP worker never touches game state. */
public final class Relay {
    public enum State { IDLE, CONNECTING, ONLINE, ERROR }
    public record Peer(int cps, boolean regular) {}
    record Report(UUID uuid, int cps, int peak, int seconds, boolean regular, RhythmEvidence evidence) {}
    private record Response(Map<UUID,Peer> players,boolean acceptsEvidence,int periodMs) {}
    public enum Problem { NONE, DNS, TLS, TIMEOUT, NETWORK, RESPONSE, BUSY, HTTP }
    private static final class StatusException extends RuntimeException {
        final int code;
        StatusException(int code){this.code=code;}
    }
    private static final int LEGACY_MS=650, FAST_MS=200;
    private static final long MS=1_000_000L;
    private static final System.Logger LOG=System.getLogger("NotPulse");
    private Problem problem=Problem.NONE;
    private int statusCode, interval=LEGACY_MS;
    private boolean compatibility, basicOnly;
    private long started;
    public Problem problem(){return problem;}
    public int statusCode(){return statusCode;}
    public int intervalMs(){return interval;}
    public void retryNow(){if(pending==null && state==State.ERROR){retry=1;problem=Problem.NONE;state=State.IDLE;}}
    static Problem classify(Throwable t) {
        Problem p=Problem.RESPONSE;
        for(Throwable q=t;q!=null;q=q.getCause()) {
            if(q instanceof StatusException status) return status.code==429?Problem.BUSY:Problem.HTTP;
            if(q instanceof java.net.UnknownHostException || q instanceof java.nio.channels.UnresolvedAddressException) return Problem.DNS;
            if(q instanceof javax.net.ssl.SSLException || q instanceof java.security.cert.CertificateException) return Problem.TLS;
            if(q instanceof HttpTimeoutException || q instanceof java.net.SocketTimeoutException) return Problem.TIMEOUT;
            if(q instanceof java.io.IOException || q instanceof InterruptedException)p=Problem.NETWORK;
        }
        return p;
    }
    // Account for delayed handshakes and long round trips. Never send a catch-up
    // request immediately after a delayed reply, even at the next client tick.
    static long nextPoll(long start,long receipt,int millis) {
        long floor=(millis==FAST_MS?150:520)*MS;
        return receipt+Math.max(floor,millis*MS-(receipt-start));
    }
    static int period(HttpHeaders headers){
        return headers.firstValue("X-Pulse-Interval-Ms").filter("200"::equals).isPresent()?FAST_MS:LEGACY_MS;
    }
    private static final Gson JSON = new Gson();
    private static final long SECOND = 1_000_000_000L;
    private static class Lazy {
        static final HttpClient CLIENT = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    }
    private final NameFlow flow=new NameFlow();
    public Peer display(UUID id,boolean smooth){
        Peer p=peers.get(id);
        return p==null || !smooth?p:new Peer(flow.displayed(id,p.cps(),System.nanoTime()),p.regular());
    }
    private Map<UUID, Peer> peers = Map.of();
    private CompletableFuture<Response> pending;
    private boolean acceptsEvidence;
    private Thread worker;
    private State state = State.IDLE;
    private long next, lastReply;
    private int retry = 1;
    public State state() { return state; }
    public Peer get(UUID id) { return peers.get(id); }

    public void stop() {
        if (pending != null) pending.cancel(true);
        if (worker != null) worker.interrupt();
        worker = null;
        pending = null;
        flow.clear();
        peers = Map.of();
        state = State.IDLE;
        acceptsEvidence=compatibility=basicOnly=false;
        interval=LEGACY_MS;
        problem=Problem.NONE;
        statusCode=0;
        retry = 1;
    }

    public static final String SERVICE = "https://cps.shimsk.ru/";
    private static final URI ENDPOINT = URI.create(SERVICE + "v1/pulse");

    static HttpRequest request(Report report) {
        return HttpRequest.newBuilder(ENDPOINT).timeout(Duration.ofSeconds(7))
                .header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(report))).build();
    }

    public void tick(long now,UUID self,ClickMeter.Reading reading,int seconds,RhythmEvidence details) {
        if (self == null) { stop(); return; }
        if (now - lastReply >= 4 * SECOND && !peers.isEmpty()){peers=Map.of();flow.clear();}
        if (pending != null) {
            if (!pending.isDone()) return;
            try {
                var response=pending.join();
                peers=response.players();
                flow.update(peers,now);
                acceptsEvidence=response.acceptsEvidence() && !basicOnly;
                interval=response.periodMs();
                next=nextPoll(started,now,interval);
                problem=Problem.NONE;statusCode=0;
                state = State.ONLINE;
                lastReply = now;
                retry = 1;
            } catch (CompletionException | java.util.concurrent.CancellationException failure) {
                Throwable cause=failure.getCause()==null?failure:failure.getCause();
                int code=cause instanceof StatusException e?e.code:0;
                Problem issue=classify(cause);
                if(code==400 && acceptsEvidence)basicOnly=true;
                if(issue==Problem.NETWORK || issue==Problem.TIMEOUT)compatibility=true;
                if(problem!=issue || statusCode!=code)
                    LOG.log(System.Logger.Level.WARNING,"Stats connection: "+issue+
                            (code!=0?" HTTP "+code:" "+cause.getClass().getSimpleName())+"; retry scheduled");
                problem=issue;statusCode=code;
                state = State.ERROR;
                acceptsEvidence=false;
                // Keep the last good names through a single lost update, never beyond the original TTL.
                next=now+retry*SECOND;
                retry=Math.min(10,retry*2);
            }
            pending = null;
            worker = null;
        }
        if (state != State.IDLE && now - next < 0) return;
        started=now;
        boolean http1=compatibility;
        if (state != State.ONLINE && problem==Problem.NONE) state = State.CONNECTING;
        Report report = new Report(self, reading.cps(), reading.peak(), seconds, reading.regular(),
                acceptsEvidence && reading.regular()?details:null);
        // Construct the client off the render thread, including first-time TLS initialization.
        pending = CompletableFuture.supplyAsync(() -> {
            try {
                var post=request(report);
                if(http1)post=HttpRequest.newBuilder(post,(k,v)->true).version(HttpClient.Version.HTTP_1_1).build();
                var result = Lazy.CLIENT.send(post, HttpResponse.BodyHandlers.limiting(
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), 131072));
                if (result.statusCode() != 200) throw new StatusException(result.statusCode());
                return new Response(decode(result.body()),"2".equals(result.headers().firstValue("X-Pulse-Window-Stats").orElse("")),period(result.headers()));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new CompletionException(interrupted);
            } catch (java.io.IOException io) { throw new CompletionException(io); }
        }, task -> worker = Thread.startVirtualThread(task));
    }

    static Map<UUID, Peer> decode(String source) {
        JsonObject users = JsonParser.parseString(source).getAsJsonObject().getAsJsonObject("players");
        if (users == null || users.size() > 1024) throw new IllegalArgumentException("Invalid roster");
        Map<UUID, Peer> peers = new HashMap<>();
        for (var entry : users.entrySet()) {
            UUID id = UUID.fromString(entry.getKey());
            JsonObject data = entry.getValue().getAsJsonObject();
            int cps = data.get("cps").getAsBigDecimal().intValueExact();
            if (cps < 0 || cps > 10000 || !data.getAsJsonPrimitive("regular").isBoolean()) {
                throw new IllegalArgumentException("Invalid stats");
            }
            peers.put(id, new Peer(cps, data.get("regular").getAsBoolean()));
        }
        return Map.copyOf(peers);
    }
}
