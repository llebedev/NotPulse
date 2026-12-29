package io.github.pulsecps;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import static io.github.pulsecps.PhlApi.*;

/** Local spectator shot. No camera entity, teleport, change of game mode or server packet. */
public final class PuckCamera implements RinkShot.Space {
    private static PuckCamera current;
    private static final double R=.27;
    private final Rink rink;
    private final ClientLevel world;
    private final Vec3 centre;
    private final boolean north;
    private final double halfX,halfZ;
    private final RinkShot path;
    private final int matchId;
    private Boat puck;
    private int missing;
    private long last;
    private RinkShot.Lens shot;
    private float partial;
    private long markerUntil;

    private PuckCamera(Minecraft mc,Rink r){
        world=mc.level;rink=r;
        north="Z".equals(r.axis());
        centre=new Vec3(r.x()+.5,r.y(),r.z()+.5);
        halfX=north?14.5:26.5;halfZ=north?26.5:14.5;
        int side=(north?centre.x-mc.player.getX():mc.player.getZ()-centre.z)<0?-1:1;
        path=new RinkShot(centre,north,side);
        matchId=activeMatch()==null?0:activeMatch().id();
    }
    private static Match activeMatch(){
        var m=Phl.match();
        return m!=null && m.active()?m:null;
    }
    private static Rink selected(){
        var m=activeMatch();
        if(m!=null && m.rink()!=null)return m.rink();
        return Phl.dim.isEmpty()?null:new Rink(Phl.centerX,Phl.centerY,Phl.centerZ,Phl.alongZ?"Z":"X",Phl.dim);
    }
    private static void message(String text){
        var mc=Minecraft.getInstance();
        Phl.notice(text);
        if(mc.player!=null && mc.gui.screen()==null)
            mc.player.sendOverlayMessage(Component.literal(text));
    }
    public static boolean active(){return current!=null;}
    public static boolean filming(){return current!=null && current.shot!=null;}
    static void reset(){current=null;}
    private static void stop(String msg){reset();message(msg);}
    static boolean toggle(Minecraft mc){
        if(active()){stop("Камера выключена");return false;}
        if(mc.level==null || mc.player==null || ReplayBridge.active())return false;
        Rink r=selected();
        if(r==null){message("Карта льда → Задать центр карты");return false;}
        var cam=new PuckCamera(mc,r);
        String reason=cam.unavailable(mc);
        if(reason!=null){message(reason);return false;}
        cam.puck=cam.find(mc);
        if(cam.puck==null){message("На поле нет свободной шайбы");return false;}
        current=cam;
        message("Камера шайбы   ·   Мышь — ракурс   ·   "+Phl.label(Phl.camera)+" — выход");
        return true;
    }
    private boolean inside(Vec3 p){
        return Math.abs(p.x-centre.x)<halfX && Math.abs(p.z-centre.z)<halfZ;
    }
    private String unavailable(Minecraft mc){
        var p=mc.player;
        if(p==null || world!=mc.level || ReplayBridge.active() || !p.isAlive() || p.isSleeping()
                || p.isPassenger() || mc.getCameraEntity()!=p)return "Камера недоступна";
        if(!world.dimension().identifier().toString().equals(rink.dim())
                || p.distanceToSqr(centre)>68*68)return "Подойдите к выбранному полю";
        var m=activeMatch();
        if((m==null?0:m.id())!=matchId || !rink.equals(selected()))return "Поле или матч изменились";
        if(!p.isSpectator()){
            if(m!=null && Phl.self()!=null && m.side(Phl.self().id())>=0)
                return "Камера доступна зрителям матча";
            if(inside(p.position()) && p.getY()<centre.y+4)return "Для просмотра перейдите на трибуну";
        }
        return null;
    }
    private boolean eligible(Boat b){
        return b!=null && b.isAlive() && !b.isRemoved() && !b.isVehicle() && !b.isPassenger()
                && !b.isInvisible() && !b.isInWater() && !b.isInLava() && inside(b.position())
                && b.getY()>=centre.y-.65 && b.getY()<centre.y+9;
    }
    private Boat find(Minecraft mc){
        var zone=new AABB(centre.x-halfX,centre.y-1,centre.z-halfZ,centre.x+halfX,centre.y+9,centre.z+halfZ);
        Boat best=null;double cost=Double.MAX_VALUE;
        for(var b:world.getEntitiesOfClass(Boat.class,zone)){
            if(!eligible(b))continue;
            double distance=centre.distanceTo(b.position());
            double score=distance*.1-Math.min(1,b.getDeltaMovement().horizontalDistance())*8;
            if(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity()==b)return b;
            if(score<cost){cost=score;best=b;}
        }
        return best;
    }
    static void tick(Minecraft mc){
        var c=current;
        if(c==null)return;
        var reason=c.unavailable(mc);
        if(reason!=null){stop(reason);return;}
        var o=mc.options;
        if(mc.gui.screen()==null && (o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown()
                || o.keyRight.isDown() || o.keyJump.isDown() || o.keyShift.isDown())){
            stop("Камера выключена");return;
        }
        if(mc.isPaused())return;
        if(c.eligible(c.puck)){c.missing=0;return;}
        if(++c.missing>=6 && c.missing%3==0)c.puck=c.find(mc);
        if(c.missing>50 && !c.eligible(c.puck))stop("Шайба покинула поле");
    }
    public static void adjust(double dx,double dy){
        if(current!=null)current.path.trim(-dx*.009,dy*.007);
    }
    public static float fov(){
        var window=Minecraft.getInstance().getWindow();
        double aspect=window.getWidth()/(double)Math.max(1,window.getHeight());
        float angle=current.shot.fov();
        if(aspect>=16./9)return angle;
        // Preserve the horizontal framing on 4:3 and 16:10 displays.
        return (float)Math.min(95,Math.toDegrees(2*Math.atan(Math.tan(Math.toRadians(angle*.5))*16/(9*aspect))));
    }
    public static boolean position(Camera camera,float partial){
        var c=current;
        if(c==null)return false;
        var mc=Minecraft.getInstance();
        if(mc.gameRenderer.mainCamera()!=camera || mc.level!=c.world || mc.player==null
                || camera.entity()!=mc.player || ReplayBridge.active())return false;
        long now=System.nanoTime();
        double dt=c.last==0 || mc.isPaused()?0:(now-c.last)*1e-9;
        c.last=now;
        if(c.eligible(c.puck) && (!mc.isPaused() || c.shot==null)){
            var aim=c.puck.getPosition(partial).add(0,c.puck.getBbHeight()*.5,0);
            c.partial=partial;
            c.shot=c.path.step(aim,dt,c);
            if(c.shot==null){stop("Нет свободного ракурса на поле");return false;}
        }
        if(c.shot!=null && !c.free(c.shot.eye())){
            stop("Обзор перекрыт");return false;
        }
        return c.shot!=null;
    }
    public static Vec3 eye(){return current.shot.eye();}
    public static float yaw(){return current.shot.yaw();}
    public static float pitch(){return current.shot.pitch();}

    /** A brief location cue on player crossings. Never paint over solid scenery. */
    static void drawCue(GuiGraphicsExtractor g,Minecraft mc){
        var c=current;
        if(c==null || c.shot==null || mc.level!=c.world || !c.eligible(c.puck))return;
        var cam=mc.gameRenderer.mainCamera();
        Vec3 eye=cam.position(),pos=c.puck.getPosition(c.partial).add(0,c.puck.getBbHeight()*.5,0);
        for(var player:c.world.players()){
            if(player.isSpectator() || player.isInvisible() || !player.isAlive())continue;
            var at=player.getPosition(c.partial);
            var bb=player.getBoundingBox().move(at.subtract(player.position())).inflate(.065);
            if(bb.contains(eye) || bb.clip(eye,pos).isPresent()){
                c.markerUntil=c.last+260_000_000L;
                break;
            }
        }
        if(c.markerUntil<=c.last || c.blocked(eye,pos))return;
        var ray=pos.subtract(eye);
        var v=cam.rotation().transformInverse(new org.joml.Vector3f((float)ray.x,(float)ray.y,(float)ray.z));
        var window=mc.getWindow();
        double r=-v.z*Math.tan(Math.toRadians(cam.getFov()*.5));
        if(r<=.01)return;
        double scale=.5/window.getGuiScale();
        int x=(int)Math.round(scale*(window.getWidth()+window.getHeight()*v.x/r));
        int y=(int)Math.round(scale*window.getHeight()*(1-v.y/r));
        int a=(int)(235*StickMotion.ease(0,200_000_000,c.markerUntil-c.last));
        if(a<=0)return;
        int ink=a<<24|0x101820;
        int accent=a<<24|(PulseCanvas.readable(PulseClient.settings.accentArgb())&0xffffff);
        int u=Math.max(1,(int)Math.round(window.getHeight()/720./window.getGuiScale()));
        g.fill(x-2*u,y-2*u,x+2*u,y+2*u,ink);
        g.fill(x-u,y-u,x+u,y+u,accent);
        for(int sign=-1;sign<=1;sign+=2){
            int tx=x+sign*7*u;
            g.fill(tx-3*u,y-2*u,tx+3*u,y+2*u,ink);
            g.fill(tx-2*u,y-u,tx+2*u,y+u,accent);
        }
    }

    private boolean free(Vec3 p){
        return world.hasChunkAt(net.minecraft.core.BlockPos.containing(p))
                && world.noBlockCollision(null,new AABB(p,p).inflate(R));
    }
    private Vec3 sight(Vec3 from,Vec3 to){
        var hit=world.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,puck));
        if(hit.getType()==HitResult.Type.MISS && free(to))return to;
        double d=to.distanceTo(from);
        double reach=Math.min(d,hit.getLocation().distanceTo(from))-.46;
        for(;reach>1.3;reach-=.45){
            var v=from.lerp(to,reach/d);
            if(v.y>=centre.y+1.12 && free(v))return v;
        }
        return null;
    }
    private boolean blocked(Vec3 a,Vec3 b){
        return world.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,puck))
                .getType()!=HitResult.Type.MISS;
    }
    @Override public double traffic(Vec3 puck,Vec3 wanted,Vec3 travel,Vec3 truck){
        double risk=0;
        var lead=puck.add(travel.scale(.18));
        var end=puck.add(travel.scale(.37));
        var soon=wanted.add(truck.scale(.18));
        var later=wanted.add(truck.scale(.37));
        for(var player:world.players()){
            if(player.isSpectator() || !player.isAlive() || player.isInvisible() ||
                    Math.abs(player.getY()-centre.y)>5 || !inside(player.position()))continue;
            Vec3 p=player.getPosition(partial);
            double w=player.getBbWidth(),h=player.getBbHeight();
            var pace=new Vec3(player.getX()-player.xo,0,player.getZ()-player.zo);
            double mult=Math.min(20,9/Math.max(.01,pace.horizontalDistance()));
            risk=Math.max(risk,RinkShot.screen(puck,wanted,p,w,h));
            if(risk>=1)return 1;
            risk=Math.max(risk,RinkShot.screen(lead,soon,p.add(pace.scale(.18*mult)),w,h));
            risk=Math.max(risk,.88*RinkShot.screen(end,later,p.add(pace.scale(.37*mult)),w,h));
        }
        return risk;
    }
    @Override public double railLimit(Vec3 line,boolean alongZ,int side){
        // A thin horizontal slice above the boards catches standing supports.
        // Work in world axes; the positive rink width points west on a Z rink.
        int direction=alongZ?-side:side;
        var a=line.add(alongZ?5*direction:-10,-.04,alongZ?-10:5*direction);
        var b=line.add(alongZ?14*direction:10,.04,alongZ?10:14*direction);
        double limit=14;
        for(var shape:world.getBlockCollisions(null,new AABB(a,b))){
            var box=shape.bounds();
            double gap=alongZ?Math.max(box.minZ-line.z,line.z-box.maxZ)
                             :Math.max(box.minX-line.x,line.x-box.maxX);
            double front=alongZ?(direction>0?box.minX-line.x:line.x-box.maxX)
                               :(direction>0?box.minZ-line.z:line.z-box.maxZ);
            limit=Math.min(limit,RinkShot.setback(gap,Math.max(5,front)));
        }
        return limit;
    }
    @Override public double rise(Vec3 focus,Vec3 wanted,Vec3 projected,Vec3 future){
        // Fixed probes in front of the rail, including sightlines to a moving
        // puck. Forecast only while the normal boom would be obstructed.
        if(!blocked(wanted,future) && !blocked(wanted,focus) && !blocked(future,projected)
                && free(wanted) && free(future))return 0;
        for(double dy=1;dy<=5;dy+=1){
            var high=path.bound(wanted.add(0,dy,0));
            var end=path.bound(future.add(0,dy,0));
            if(free(high) && free(end) && !blocked(high,end)
                    && !blocked(high,focus) && !blocked(end,projected))return dy;
        }
        return 0;
    }
    @Override public Vec3 frame(Vec3 focus,Vec3 wanted){
        if(!world.hasChunkAt(net.minecraft.core.BlockPos.containing(focus))
                || !world.hasChunkAt(net.minecraft.core.BlockPos.containing(wanted)))return null;
        Vec3 best=sight(focus,wanted);
        // Keep a consistent screen direction. Try a higher boom and then two
        // small lateral offsets when a post or the roof cuts off the main shot.
        if(best!=wanted){
            var arm=wanted.subtract(focus);
            double distance=best==null?0:best.distanceTo(focus);
            for(int i=0;i<3;i++){
                var test=path.bound(focus.add(arm.yRot(i==0?0:i==1?.54f:-.54f)).add(0,i==0?2.3:-1.6,0));
                var option=sight(focus,test);
                if(option!=null && option.distanceTo(focus)>distance+1){
                    best=option;distance=option.distanceTo(focus);
                }
            }
        }
        return best;
    }
    @Override public Vec3 sweep(Vec3 from,Vec3 to){
        if(!free(from))return null;
        // Minkowski sweep over the whole inter-frame segment. Even a frame drop
        // cannot tunnel through a pane, slab, goal post or overhang.
        var box=new AABB(from,to).inflate(R);
        double dist=from.distanceTo(to);
        if(dist<1e-8)return from;
        double limit=dist;
        for(var shape:world.getBlockCollisions(null,box)){
            for(var obstacle:shape.toAabbs()){
                var hit=obstacle.inflate(R).clip(from,to);
                if(hit.isPresent())limit=Math.min(limit,Math.max(0,from.distanceTo(hit.get())-.005));
            }
        }
        Vec3 next=from.lerp(to,limit/dist);
        if(limit<dist){
            // Rise along a blocked rail instead of pushing through the obstacle.
            Vec3 up=path.bound(next.add(0,Math.min(.18,dist-limit),0));
            if(world.noBlockCollision(null,new AABB(from,up).inflate(R)))next=up;
        }
        return free(next)?next:from;
    }
}
