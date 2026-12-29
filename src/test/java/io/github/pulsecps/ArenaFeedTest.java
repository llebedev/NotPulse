package io.github.pulsecps;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.*;
import com.google.gson.JsonObject;
import static io.github.pulsecps.PhlApi.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ArenaFeedTest {
    private static State state(int user,String phase,double until,double left){
        return JSON.fromJson("""
          {"me":%d,"now":100,"players":[{"id":1,"role":"ref"},{"id":2,"role":"ref"}],
           "match":{"id":17,"period":2,"ref":1,"phase":"%s","until":%s,"left":%s,
           "penalties":[{"player":3,"remaining":12.5,"seconds":60,"slot":2,"uid":"be82e60e-0e91-48df-ae84-1379a4f22898"}]}}
          """.formatted(user,phase,until,left),State.class);
    }
    @Test void onlyDesignatedOfficialSendsAndKeepsZeroWhileBusy() throws Exception {
        var incoming=new LinkedBlockingQueue<JsonObject>();
        var unblock=new CountDownLatch(1);
        var http=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        http.createContext("/api/clock",ex->{
            try(ex){
                incoming.add(JSON.fromJson(new String(ex.getRequestBody().readAllBytes()),JsonObject.class));
                try{unblock.await(3,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
                ex.sendResponseHeaders(204,-1);
            }
        });
        http.start();
        try(var feed=new ArenaFeed("http://127.0.0.1:"+http.getAddress().getPort()+"/api/clock")){
            feed.tick(state(2,"play",200,100),true,100);
            feed.tick(state(1,"play",200,100),false,100);
            assertEquals("Внешнее табло",feed.status());
            feed.tick(state(1,"play",110.125,120),true,100.75);
            var first=incoming.poll(4,TimeUnit.SECONDS);
            assertNotNull(first);assertEquals(10,first.get("seconds").getAsInt());
            assertEquals(94,first.get("tenths").getAsInt());
            assertTrue(first.get("running").getAsBoolean());
            var penalty=first.getAsJsonArray("penalties").get(0).getAsJsonObject();
            assertEquals(2,penalty.get("slot").getAsInt());assertEquals(12,penalty.get("seconds").getAsInt());
            feed.tick(state(1,"break",0,0),true,110.125);
            feed.tick(state(1,"play",530,420),true,110.25);
            unblock.countDown();
            var end=incoming.poll(4,TimeUnit.SECONDS);
            assertNotNull(end);assertFalse(end.get("running").getAsBoolean());
            assertEquals(0,end.get("seconds").getAsInt());
            assertEquals(ArenaFeed.sample(state(1,"break",0,0).match(),100,113).finish().toString(),end.get("finishId").getAsString());
        }finally{unblock.countDown();http.stop(0);}
    }
    @Test void pausesAndEdges(){
        var s=ArenaFeed.sample(state(1,"pause",0,46.25).match(),100,120);
        assertEquals(46250,s.time());assertEquals(12500,s.penalties().getFirst().remainingMs());
        assertFalse(s.running());
        for(var l:RinkLines.ICE){
            assertTrue(l.x()>=0 && l.z()>=0 && l.x()+l.w()<=53.001 && l.z()+l.h()<=29.001);
        }
        for(boolean turned:new boolean[]{true,false})for(int x=-28;x<=28;x++)for(int z=-28;z<=28;z++)
            assertEquals(IceMap.cell(x,z,turned)>=0,RinkLines.edge(x,z,turned)>0);
    }
}
