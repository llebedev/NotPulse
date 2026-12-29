package io.github.pulsecps;

import java.io.*;
import java.util.*;

/** A delta track in replay milliseconds. No mouse events, world positions or external widgets. */
public final class CpsTrack {
    public static final String ENTRY="notpulse-cps.bin";
    private static final int MAGIC=0x4e505401, LIMIT=800_000;
    private static final ClickMeter.Reading ABSENT=new ClickMeter.Reading(-1,0,false);
    private record Point(int time,ClickMeter.Reading value,int startTime,double start){
        double display(double ms){return interpolate(start,value.cps(),ms-startTime);}
    }
    // Compute the origin of each transition once. A seek must never depend on the last rendered frame.
    private static Point point(List<Point> line,int time,ClickMeter.Reading r){
        Point old=line.isEmpty()?null:line.getLast();
        if(old==null || old.value.cps()<0 || r.cps()<0)return new Point(time,r,time,r.cps());
        if(old.value.cps()==r.cps())return new Point(time,r,old.startTime,old.start);
        return new Point(time,r,time,old.display(time));
    }
    private final Map<UUID,ArrayList<Point>> tracks=new HashMap<>();
    private final Set<UUID> present=new HashSet<>();
    private int count,through=-1;
    private UUID owner;
    public UUID owner(){return owner;}
    public boolean empty(){return count==0;}
    public void frame(int time,UUID self,Map<UUID,ClickMeter.Reading> values){
        if(time<0 || time<=through || count+values.size()+present.size()>LIMIT)return;
        if(owner==null)owner=self;
        through=time;
        for(UUID id:present)if(!values.containsKey(id))add(id,time,ABSENT);
        present.clear();
        for(var e:values.entrySet()){
            if(!tracks.containsKey(e.getKey()) && tracks.size()>=4096)continue;
            present.add(e.getKey());
            add(e.getKey(),time,e.getValue());
        }
    }
    private void add(UUID id,int at,ClickMeter.Reading r){
        var line=tracks.computeIfAbsent(id,k->new ArrayList<>());
        if(!line.isEmpty() && line.getLast().value.equals(r))return;
        line.add(point(line,at,r));count++;
    }
    static double interpolate(double from,double to,double elapsedMs){
        double t=Math.clamp(elapsedMs/165d,0,1);
        return from+(to-from)*t*t*(3-2*t);
    }
    public ClickMeter.Reading get(UUID id,double ms,boolean smooth){
        if(id==null || ms<0 || ms>through+250 || !Double.isFinite(ms))return null;
        var line=tracks.get(id);
        if(line==null)return null;
        int a=0,b=line.size();
        while(a<b){
            int mid=(a+b)>>>1;
            if(line.get(mid).time<=ms)a=mid+1;else b=mid;
        }
        if(a==0)return null;
        Point p=line.get(a-1);
        ClickMeter.Reading r=p.value;
        if(r.cps()<0)return null;
        if(smooth && ms-p.startTime<165)
            return new ClickMeter.Reading((int)Math.round(p.display(ms)),r.peak(),r.regular());
        return r;
    }
    public void write(OutputStream dest)throws IOException{
        DataOutputStream d=new DataOutputStream(new BufferedOutputStream(dest));
        d.writeInt(MAGIC);d.writeInt(through);
        d.writeLong(owner.getMostSignificantBits());d.writeLong(owner.getLeastSignificantBits());
        d.writeInt(tracks.size());
        for(var e:tracks.entrySet()){
            d.writeLong(e.getKey().getMostSignificantBits());d.writeLong(e.getKey().getLeastSignificantBits());
            d.writeInt(e.getValue().size());
            for(Point p:e.getValue()){
                d.writeInt(p.time);d.writeShort(Math.min(10000,p.value.cps()));
                d.writeShort(Math.min(10000,p.value.peak()));d.writeBoolean(p.value.regular());
            }
        }
        d.flush();
    }
    public static CpsTrack read(InputStream source)throws IOException{
        var d=new DataInputStream(new BufferedInputStream(source));
        if(d.readInt()!=MAGIC)throw new IOException("Unknown NotPulse track");
        var result=new CpsTrack();
        result.through=d.readInt();result.owner=new UUID(d.readLong(),d.readLong());
        int lines=d.readInt();
        if(lines<1 || lines>4096 || result.through<0)throw new IOException("Invalid track");
        for(int i=0;i<lines;i++){
            UUID id=new UUID(d.readLong(),d.readLong());
            int n=d.readInt(),prev=-1;
            if(n<1 || n>LIMIT-result.count || result.tracks.containsKey(id))throw new IOException("Invalid track length");
            ArrayList<Point> line=new ArrayList<>(Math.min(4096,n));
            result.tracks.put(id,line);result.count+=n;
            for(int j=0;j<n;j++){
                int t=d.readInt(),cps=d.readShort(),peak=d.readShort();boolean flag=d.readBoolean();
                if(t<=prev || t>result.through || cps < -1 || cps>10000 || peak<0 || peak>10000)
                    throw new IOException("Invalid track point");
                line.add(point(line,t,new ClickMeter.Reading(cps,peak,flag)));prev=t;
            }
        }
        return result;
    }
}
