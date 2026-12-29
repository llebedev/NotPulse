package io.github.pulsecps;

import java.net.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RelayTest {
    @Test void fixedEndpointAndResponse() {
        var id=UUID.randomUUID();
        var request=Relay.request(new Relay.Report(id,34,40,5,true,null));
        assertEquals(URI.create("https://cps.shimsk.ru/v1/pulse"),request.uri());
        assertEquals("POST",request.method());
        var peers=Relay.decode("{\"players\":{\""+id+"\":{\"cps\":31,\"regular\":true}}}");
        assertEquals(new Relay.Peer(31,true),peers.get(id));
        var relay=new Relay();
        relay.tick(0,null,new ClickMeter.Reading(34,40,true),5,null);
        assertEquals(Relay.State.IDLE,relay.state());
    }

    @Test void negotiateOnlySupportedRates() {
        for(String value : new String[]{"", "0", "16", "200", "bad"}) {
            var h=java.net.http.HttpHeaders.of(java.util.Map.of("X-Pulse-Interval-Ms",java.util.List.of(value)),(k,v)->true);
            assertEquals(value.equals("200")?200:650,Relay.period(h));
        }
    }

    @Test void slowHandshakeCannotTriggerImmediateRateLimit(){
        long ms=1_000_000L;
        assertEquals(650*ms,Relay.nextPoll(0,40*ms,650));
        assertEquals(200*ms,Relay.nextPoll(0,50*ms,200));
        for(long delay : new long[]{100,180,380,660,1500,6500}){
            assertTrue(Relay.nextPoll(0,delay*ms,650)-delay*ms>=520*ms);
            assertTrue(Relay.nextPoll(0,delay*ms,200)-delay*ms>=150*ms);
        }
    }

    @Test void distinguishNetworkFailures(){
        assertEquals(Relay.Problem.TLS,Relay.classify(new javax.net.ssl.SSLHandshakeException("test")));
        assertEquals(Relay.Problem.NETWORK,Relay.classify(new ConnectException()));
        assertEquals(Relay.Problem.DNS,Relay.classify(new java.io.IOException(new java.nio.channels.UnresolvedAddressException())));
        assertEquals(Relay.Problem.TIMEOUT,Relay.classify(new java.net.http.HttpTimeoutException("test")));
        assertEquals(Relay.Problem.RESPONSE,Relay.classify(new IllegalStateException()));
    }

    @Test void malformedRosterRejected() {
        assertThrows(RuntimeException.class, ()-> Relay.decode("{}"));
        assertThrows(RuntimeException.class, ()-> Relay.decode("{\"players\":{\"a\":{}}}"));
        assertThrows(RuntimeException.class, ()-> Relay.decode("{\"players\":{\""+UUID.randomUUID()+
                "\":{\"cps\":-1,\"regular\":false}}}"));
    }
}
