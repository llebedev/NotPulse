package io.github.pulsecps;

import java.util.Arrays;
import java.util.LinkedHashMap;
import static io.github.pulsecps.PhlApi.*;

/** The same UV projection drives mouse placement, the CPU preview and both world LODs. */
final class DecalSurface {
    static final double COS=Math.cos(Math.PI/8),SIN=Math.sin(Math.PI/8);
    static double along(double y,double z){return (y-.25)*COS+(z-7.75)*SIN;}
    static double across(double y,double z){return .5+(y-.25)*SIN-(z-7.75)*COS;}
    record Frame(int zone,int face,double cx,double cy,double dx,double dy,double w,double h,double angle){
        double u(){return cx+dx;}
        double v(){return cy+dy;}
        double worldY(){return zone==0?v():.25+u()*COS-(.5-v())*SIN;}
        double worldZ(){return zone==0?u():7.75+u()*SIN+(.5-v())*COS;}
        double roomX(){return Math.max(0,span(zone)-Math.abs(w*Math.cos(angle))-Math.abs(h*Math.sin(angle)))*.5;}
        double roomY(){return Math.max(0,band(zone)-Math.abs(w*Math.sin(angle))-Math.abs(h*Math.cos(angle)))*.5;}
        int placeX(double x){return adjust(x-cx,roomX());}
        int placeY(double y){return adjust(y-cy,roomY());}
        private int adjust(double d,double space){
            return space<.001?0:(int)Math.round(Math.clamp(100*d/space,-100,100));
        }
    }
    private static double span(int zone){return zone==0?3.62:zone==1?11.2:3.98;}
    private static double band(int zone){return zone==0?1.50:zone==1?.86:.89;}
    static Frame frame(Finish f,int width,int height){
        int zone=f.zone();
        double a=Math.toRadians(f.angle()),sin=Math.abs(Math.sin(a)),cos=Math.abs(Math.cos(a));
        double scale=f.scale()*.01*Math.min(span(zone)/(width*cos+height*sin),band(zone)/(width*sin+height*cos));
        double w=width*scale,h=height*scale;
        return new Frame(zone,f.face(),zone==0?6.12:zone==1?8.15:16.87,zone==0?1:0,
                .005*f.x()*(span(zone)-w*cos-h*sin),.005*f.y()*(band(zone)-w*sin-h*cos),w,h,a);
    }
    private record Key(StickMesh.Part[] body,Frame frame,int layer){}
    private static final LinkedHashMap<Key,StickMesh.Part> cache=new LinkedHashMap<>(32,.75f,true);
    static StickMesh.Part mesh(StickMesh.Part[] body,Frame f){
        return mesh(body,f,0);
    }
    static StickMesh.Part mesh(StickMesh.Part[] body,Frame f,int layer){
        var k=new Key(body,f,layer);
        var found=cache.get(k);
        if(found!=null)return found;
        var builder=new DecalSurface(f,layer);
        for(var part:body)builder.add(part);
        var result=builder.finish();
        if(cache.size()>=48)cache.pollFirstEntry();
        cache.put(k,result);
        return result;
    }
    private record Point(double x,double y,double z,double u,double v){
        double bound(int edge){return switch(edge){case 0->u;case 1->1-u;case 2->v;default->1-v;};}
        Point toward(Point b,double d){
            return new Point(x+(b.x-x)*d,y+(b.y-y)*d,z+(b.z-z)*d,u+(b.u-u)*d,v+(b.v-v)*d);
        }
    }
    private final Frame f;
    private final double cos,sin,offset;
    private final Point[] p=new Point[10],q=new Point[10];
    private float[] data=new float[1024];
    private int count;
    private DecalSurface(Frame frame,int layer){offset=.018+.006*layer;f=frame;cos=Math.cos(f.angle);sin=Math.sin(f.angle);}
    private Point vertex(float[] v,int n,int side){
        double x=v[n],y=v[n+1],z=v[n+2];
        double du=f.zone==0?(z-f.u())*side:along(y,z)-f.u();
        double dv=f.zone==0?y-f.v():(across(y,z)-f.v())*side;
        // A small outward step keeps the print above the underlying fabric and painted lines.
        return new Point(x+offset*side,y,z,.5+(du*cos+dv*sin)/f.w,.5+(dv*cos-du*sin)/f.h);
    }
    private int clip(Point[] in,Point[] out,int n,int edge){
        if(n==0)return 0;
        int k=0;
        Point prev=in[n-1];double d=prev.bound(edge);
        for(int i=0;i<n;i++){
            Point curr=in[i];double e=curr.bound(edge);
            if((d<0)!=(e<0))out[k++]=prev.toward(curr,d/(d-e));
            if(e>=0)out[k++]=curr;
            prev=curr;d=e;
        }
        return k;
    }
    private void add(StickMesh.Part part){
        String slot=part.material().slot();
        if(f.zone==0 && !slot.equals("Blade") && !slot.equals("PackBlade"))return;
        if(f.zone!=0 && (slot.contains("Blade") || slot.equals("Boot")))return;
        var v=part.vertices();var ix=part.indices();
        for(int i=0;i<ix.length;i+=3){
            int a=ix[i],b=ix[i+1],c=ix[i+2];
            double dy=v[b+1]-v[a+1],dz=v[b+2]-v[a+2],dx=v[b]-v[a];
            double ey=v[c+1]-v[a+1],ez=v[c+2]-v[a+2],ex=v[c]-v[a];
            double nx=dy*ez-dz*ey,ny=dz*ex-dx*ez,nz=dx*ey-dy*ex;
            double length=Math.sqrt(nx*nx+ny*ny+nz*nz);
            if(length<.0000001 || Math.abs(nx)<.3*length)continue;
            int side=nx<0?-1:1;
            if(f.face!=0 && side!=f.face || side*((v[a]+v[b]+v[c])/3-8)<.22)continue;
            p[0]=vertex(v,a,side);p[1]=vertex(v,b,side);p[2]=vertex(v,c,side);
            int n=3;
            for(int j=0;j<4 && n>=3;j++)n=clip(j%2==0?p:q,j%2==0?q:p,n,j);
            if(n<3)continue;
            if(count+24*(n-2)>data.length)data=Arrays.copyOf(data,data.length*2);
            for(int j=1;j<n-1;j++){
                for(int l=0;l<3;l++){
                    var r=p[l==0?0:j+l-1];
                    data[count++]=(float)r.x;data[count++]=(float)r.y;data[count++]=(float)r.z;
                    data[count++]=(float)(nx/length);data[count++]=(float)(ny/length);data[count++]=(float)(nz/length);
                    data[count++]=(float)Math.clamp(r.u,0,1);data[count++]=(float)Math.clamp(r.v,0,1);
                }
            }
        }
    }
    private StickMesh.Part finish(){
        var ix=new int[count/8];for(int i=0;i<ix.length;i++)ix[i]=i*8;
        return new StickMesh.Part(new StickMesh.Material("Decal",0xffffff,1,0),Arrays.copyOf(data,count),ix);
    }
}