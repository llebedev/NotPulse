package io.github.pulsecps;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.pulsecps.mixin.StickLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import java.util.function.Consumer;

/** Replace only the drawing of resolved PHL layers. The vanilla item transform,
 * hand, player visibility, physics matrices and stack data stay with the owner. */
final class ForgeRenderer implements SpecialModelRenderer<ForgeRenderer.Draw> {
    static final String[] CHARMS={"","Puck","Heart","Cup"};
    static final String[] CHAIN={"Mount","Link1","Link2","Link3","Link4"};
    static final Identifier MAP=Identifier.fromNamespaceAndPath("pulsecps","textures/phl/forge.png");
    static final Identifier DETAIL_MAP=Identifier.fromNamespaceAndPath("pulsecps","textures/phl/forge_detail.png");
    private static final ForgeRenderer INSTANCE=new ForgeRenderer();
    private static final StickMesh PRO=load(true,false),RINK=load(false,false);
    // Geometry is a local graphics option. All owners keep their published colourway.
    private static final class Detailed {
        static final StickMesh PRO=load(true,true),RINK=load(false,true);
    }
    static StickMesh mesh(boolean high){
        return mesh(high,Phl.prefs.model());
    }
    static StickMesh mesh(boolean high,int model){
        if(model==2)return null; // Vanilla composite from PHL fallback
        if(model==1){
            StickMesh selected=high?Detailed.PRO:Detailed.RINK;
            if(selected!=null)return selected;
        }
        return high?PRO:RINK;
    }
    private static StickMesh load(boolean high,boolean sculpted){
        try{return new StickMesh(high,sculpted);}
        catch(Exception e){
            org.slf4j.LoggerFactory.getLogger("NotPulse").warn("Cannot load Blender stick, keeping item model",e);
            return null;
        }
    }

    record Skin(boolean altai,int sticker,PhlApi.Style style){
        boolean foil(){return sticker!=0 && style.holo();}
        float u(){return (foil()?320:altai?160:0)/512f;}
        float v(){return sticker/8f;}
        float tile(String slot){return slot.equals("Blade")?u():altai && slot.equals("BladeEdge")?.3125f:0;}
        // The grip shares one atlas strip. Tint each existing ring without extra geometry.
        int band(String slot,int base,float[] v,int a,int b,int c){
            if(style.wrap()==0 || !(slot.equals("Grip") || slot.equals("Thread")))return base;
            float u=(v[a+6]+v[b+6]+v[c+6])*512/3;
            int ring=Math.clamp((int)((u-27)/24.48),0,6);
            int dye=style.tape()>=0?style.tape():altai?0xf18a32:0xe3eeed;
            int contrast=((dye>>16)*3+((dye>>8)&255)*6+(dye&255))>1340?0x202c38:0xe4eff5;
            return switch(style.wrap()){
                case 1 -> ring%2==1?contrast:base;
                case 2 -> ring==2 || ring==3?contrast:base;
                case 3 -> ring<3?(style.shaft()<0?0x405469:style.shaft()):base;
                case 4 -> slot.equals("Thread")?contrast:base;
                default -> base;
            };
        }
        int color(StickMesh.Material mat){
            int dye=style.tape()>=0?style.tape():altai?0xf18a32:0xe3eeed;
            return switch(mat.slot()){
                case "Shaft" -> style.shaft()>=0?style.shaft():altai?0x403b39:mat.rgb();
                case "Grip" -> dye;
                case "Thread" -> (dye&0xfefefe)>>1;
                case "Accent" -> altai?0xff7926:mat.rgb();
                default -> mat.rgb();
            };
        }
    }
    record Draw(StickMesh mesh,String part,Skin skin){}
    static boolean bind(StickLayers state,ItemDisplayContext context,StickGear.Look look){
        int sticker=look.sticker(),charm=look.charm();
        boolean altai=look.altai();
        int at=sticker==0?1:2;
        StickMesh mesh=mesh(context.firstPerson(),look.model());
        if(mesh==null || state.phl$count()!=at+(charm==0?0:6))return false;
        var layers=state.phl$layers();
        Skin skin=new Skin(altai,sticker,look.style());
        layers[0].setupSpecialModel(INSTANCE,new Draw(mesh,"Body",skin));
        // A decal is a UV selection on the blade. Keep the layer index for the
        // existing charm solver, but never submit the old box over the surface.
        if(sticker>0)layers[1].setupSpecialModel(INSTANCE,null);
        if(charm>0){
            for(int i=0;i<6;i++)layers[at+i].setupSpecialModel(INSTANCE,
                    new Draw(mesh,i==5?CHARMS[charm]:CHAIN[i],skin));
            // Static attach in the inventory and third person, including left-handed players.
            // The first-person solver replaces these before each submit.
            boolean tip=context.firstPerson()?Phl.altaiGrip():altai;
            int side=(context.leftHand()?-1:1)*(tip?-1:1);
            var sockets=StickSockets.at(tip,side);
            Matrix4f mount=sockets.mount(new Matrix4f(),1f/16);
            layers[at].setLocalTransform(mount);
            var fixed=sockets.hanging();
            for(int i=1;i<=5;i++)layers[at+i].setLocalTransform(fixed);
        }
        return true;
    }

    @Override public Draw extractArgument(ItemStack item){return null;}
    @Override public void getExtents(Consumer<Vector3fc> dst){} // resolved item layer already carries the envelope
    @Override public void submit(Draw draw,PoseStack pose,SubmitNodeCollector nodes,int light,int overlay,boolean foil,int outline){
        if(draw==null)return;
        var data=draw.mesh.pieces.get(draw.part);
        var track=draw.part.equals("Body") && draw.skin.style.tracking()?draw.mesh.pieces.get("Track"):null;
        float phase=draw.skin.foil()?StickGear.phase():0;
        nodes.submitCustomGeometry(pose,RenderTypes.entitySolid(draw.mesh.sculpted?DETAIL_MAP:MAP),(p,out)->{
            paint(p,out,data,draw.skin,phase,light,overlay);
            if(track!=null)paint(p,out,track,draw.skin,phase,light,overlay);
        });
    }

    static int light(int rgb,float glow){
        int add=(int)(255*glow);
        return 0xff000000|Math.min(255,(rgb>>16&255)+add)<<16|Math.min(255,(rgb>>8&255)+add)<<8|Math.min(255,(rgb&255)+add);
    }
    private static void paint(PoseStack.Pose pose,VertexConsumer out,StickMesh.Part[] batch,Skin skin,
                              float phase,int light,int overlay){
        // A broad overhead light streak on the polished edges. Rough tape scatters
        // the light. The game's shader still handles world lighting, fog and shadows.
        var m=pose.pose();
        float x=.35f*m.m00()+.55f*m.m01()+.76f*m.m02();
        float y=.35f*m.m10()+.55f*m.m11()+.76f*m.m12();
        float z=.35f*m.m20()+.55f*m.m21()+.76f*m.m22();
        float inv=1/(float)Math.sqrt(Math.max(1e-10f,x*x+y*y+z*z));
        x*=inv;y*=inv;z*=inv;
        for(var part:batch){
            var mat=part.material();
            int rgb=skin.color(mat);
            boolean blade=mat.slot().equals("Blade"),holo=blade && skin.foil();
            float du=skin.tile(mat.slot()),dv=blade?skin.v():0;
            float amount=(1-mat.roughness())*(.042f+.14f*mat.metal());
            var v=part.vertices();
            var ix=part.indices();
            for(int i=0;i<ix.length;i+=3){
                int band=skin.band(mat.slot(),rgb,v,ix[i],ix[i+1],ix[i+2]);
                // EntitySolid uses QUADS. A repeated last index encodes one triangle
                // without a second face, overlap or reliance on a driver polygon offset.
                for(int j=0;j<4;j++){
                    int k=ix[i+Math.min(2,j)];
                    float nx=v[k+3],ny=v[k+4],nz=v[k+5];
                    float spec=Math.max(0,nx*x+ny*y+nz*z);
                    spec*=spec;spec*=spec;spec*=spec;
                    int tint=holo?StickGear.foil((int)(v[k+6]*34),phase+.55f*x+v[k+7]*2.2f):band;
                    out.addVertex(pose,v[k]/16,v[k+1]/16,v[k+2]/16)
                            .setColor(light(tint,spec*spec*amount)).setUv(v[k+6]+du,v[k+7]+dv)
                            .setOverlay(overlay).setLight(light).setNormal(pose,nx,ny,nz);
                }
            }
        }
    }
}
