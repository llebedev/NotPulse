package io.github.pulsecps;

import io.github.pulsecps.mixin.StickLayers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import com.mojang.blaze3d.vertex.PoseStack;

public final class StickGear {
    private static final Identifier[][] models=new Identifier[4][4];
    private static final Identifier[][][] custom=new Identifier[8][4][4];
    static {
        for(int i=0;i<4;i++)for(int j=0;j<4;j++){
            models[i][j]=Identifier.fromNamespaceAndPath("pulsecps","phl/stick_"+i+"_"+j);
            for(int f=1;f<8;f++)
                custom[f][i][j]=Identifier.fromNamespaceAndPath("pulsecps","phl/finish"+f+"/stick_"+i+"_"+j);
        }
    }
    static Identifier id(int sticker,int charm){return models[Math.clamp(sticker,0,3)][Math.clamp(charm,0,3)];}
    record Look(boolean altai,int model,int sticker,int charm,PhlApi.Style style){
        Look{
            style=StickerArt.moved(style.dressed(),sticker);
            if(style.finish()!=null && style.finish().sticker()!=null)sticker=0;
        }
        Look(PhlApi.Player p,boolean altai){
            this(false,0,p==null?0:Math.clamp(p.sticker(),0,3),
                    p==null?0:Math.clamp(p.charm(),0,3),p==null?Phl.prefs.localStyle():p.design());
        }
        Look(PhlApi.Numbered stick){
            this(false,0,stick.sticker(),stick.charm(),stick.style());
        }
    }
    // Resolve both the mesh and the tint layers from the same owner. The observer
    // may use an entirely different item, or have the personal model switched off.
    private static Look look(ItemStack stack,ItemDisplayContext context,ItemOwner owner){
        if(stack.isEmpty() || ReplayBridge.active())return null;
        var numbered=StickRegistry.get(stack);
        if(numbered!=null){
            boolean own=context.firstPerson() || context==ItemDisplayContext.GUI || owner!=null &&
                    owner.asLivingEntity()==Minecraft.getInstance().player;
            if(own?!Phl.prefs.stickModel:!Phl.prefs.otherSticks)return null;
            return new Look(numbered);
        }
        if(!(context.firstPerson() || context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context==ItemDisplayContext.GUI))return null;
        var local=Minecraft.getInstance().player;
        if(local==null || ReplayBridge.active())return null;
        var entity=owner==null?null:owner.asLivingEntity();
        if(entity==local || context.firstPerson() || context==ItemDisplayContext.GUI && entity==null){
            return Phl.prefs.stickModel && Phl.stick(stack)?new Look(Phl.self(),Phl.prefs.dragons()):null;
        }
        if(!(entity instanceof net.minecraft.world.entity.player.Player) || !Phl.prefs.otherSticks || !Phl.live())return null;
        var p=Phl.badges.get(entity.getUUID());
        if(p==null || !p.online())return null;
        var d=p.display();
        String selected=d==null?Phl.DEFAULT_STICK:d.item();
        if(selected==null || selected.isEmpty() || !selected.equals(Phl.item(stack)))return null;
        return new Look(p,false);
    }
    public static Identifier model(Identifier original,ItemStack stack,ItemDisplayContext context,ItemOwner owner){
        if(original.getNamespace().equals("pulsecps"))return original;
        Look look=look(stack,context,owner);
        if(look==null)return original;
        int sticker=look.sticker,charm=look.charm;
        // fallback keeps the two original boxes and atlas even if the player
        // painted a Blender preset. The holographic decal is independent.
        int flags=look.style.flags(sticker) & (look.model==2?4:7);
        if(flags!=0)return custom[flags][sticker][charm];
        return models[sticker][charm];
    }
    // The fallback stick and cosmetics share one mesh transform. Apply the difference
    // between the two first-person display transforms once, across all layers.
    static Quaternionf base(int hand){
        float rad=(float)(Math.PI/180);
        return new Quaternionf().rotationXYZ(-55*rad,hand*69*rad,-hand*158*rad);
    }
    private static Quaternionf delta(int hand,float weight){
        float rad=(float)(Math.PI/180);
        var pack=new Quaternionf().rotationXYZ(43.58f*rad,hand*27.95f*rad,hand*.33f*rad);
        return new Quaternionf().slerp(pack.mul(base(hand).conjugate()),weight);
    }
    static void applyPackGrip(PoseStack pose,int hand,float weight){
        if(weight<=0)return;
        pose.translate(hand*(-1.18f-.57f*weight)/16,(2.1f+1.9f*weight)/16,-1.7f*(1-weight)/16);
        pose.rotate(delta(hand,weight));
        float scale=1+weight*(1/.94f-1);
        pose.scale(scale,scale,scale);
        pose.translate(hand*1.18f/16,-2.1f/16,1.7f/16);
    }
    static int color(PhlApi.Style style,int index){
        int rgb=(index&1)==0?style.shaft():style.tape();
        if(index>1)rgb=((rgb&0xfefefe)>>>1)+((rgb&0xfcfcfc)>>>2);
        return 0xff000000|rgb;
    }
    static float phase(){
        if(!PulseClient.settings.motion)return .52f;
        var player=Minecraft.getInstance().player;
        return (System.nanoTime()%7_500_000_000L)/7.5e9f+(player==null?0:player.getYRot()/280+player.getXRot()/180);
    }
    static int foil(int i,float phase){
        float band=i<8?i*.09f:(i-8)*.04f;
        float flash=(float)Math.pow(Math.max(0,Math.cos((phase*2+band)*6.283)),6);
        return java.awt.Color.HSBtoRGB(phase+band,.62f-.48f*flash,.92f+.08f*flash);
    }
    private static void shimmer(StickLayers access,float phase){
        if(access.phl$count()<2)return;
        var colors=access.phl$layers()[1].tintLayers();
        colors.clear();
        for(int i=0;i<21;i++)colors.add(foil(i,phase));
    }
    public static void finish(ItemStackRenderState state,ItemStack stack,ItemDisplayContext context,ItemOwner owner){
        var look=look(stack,context,owner);
        if(look==null)return;
        StickLayers access=(StickLayers)state;
        for(int i=0;i<access.phl$count();i++)access.phl$layers()[i].setFoilType(ItemStackRenderState.FoilType.NONE);
        boolean forged=ForgeRenderer.bind(access,context,look);
        if(access.phl$count()==0)return;
        var s=look.style;
        var base=access.phl$layers()[0];
        if(!forged && look.model!=2 && (s.flags(0)&3)!=0){
            var tints=base.tintLayers();
            tints.clear();
            for(int i=0;i<4;i++)tints.add(color(s,i));
        }
        if(!forged && s.holo() && look.sticker>0)shimmer(access,phase());
        if(context!=ItemDisplayContext.GUI && (s.tracking() || s.author()>0 || s.finish()!=null || s.mural()!=null || s.pixels()!=null))
            ((StickPrint)(Object)base).phl$mark(new StickPrint.Mark(s,forged?ForgeRenderer.mesh(context.firstPerson(),look.model()):null),!forged);
    }

    private static final Rig rig=new Rig();
    static void reset(){rig.chain.clear();}

    // Resolve only the equipped first-person model, after the hand pose has been applied.
    // The HUD, thumbnails and other players must never advance the local simulation.
    public static void animate(FirstPersonHandsAndItemsRenderState hands,PoseStack pose){
        var player=Minecraft.getInstance().player;
        var me=Phl.self();
        if(player==null || me==null || !Phl.prefs.stickModel ||
                ReplayBridge.active() || !Phl.stick(hands.mainHandItem)){
            reset();return;
        }
        StickLayers access=(StickLayers)hands.mainHandRenderState;
        var number=StickRegistry.get(hands.mainHandItem);
        var look=number!=null?new Look(number):new Look(me,Phl.prefs.dragons());
        if(ForgeRenderer.mesh(true,look.model)==null && look.sticker>0 && look.style.holo()){
            var matrix=pose.last().pose();
            shimmer(access,phase()+matrix.m00()*.19f+matrix.m10()*.17f);
        }
        if(look.charm<=0){reset();return;}
        int n=access.phl$count();
        int at=1+(look.sticker>0?1:0);
        if(n!=at+1+CharmChain.BODY){reset();return;}
        int hand=player.getMainArm()==HumanoidArm.LEFT?-1:1;
        var v=player.getDeltaMovement();
        double yaw=Math.toRadians(hands.viewYRot);
        double cos=Math.cos(yaw),sin=Math.sin(yaw);
        rig.skating.set((float)(-v.x*cos-v.z*sin)*22,(float)v.y*20,(float)(v.x*sin-v.z*cos)*18);
        rig.draw(hands,pose,access,at,hand,look.charm);
    }

    private static final class Rig {
        static final float X=StickSockets.X,Y=StickSockets.Y,Z=StickSockets.Z;
        final CharmChain chain=new CharmChain();
        final Vector3f anchor=new Vector3f(),pin=new Vector3f(),skating=new Vector3f();
        final Vector3f tip=new Vector3f(),heel=new Vector3f(),handle=new Vector3f();
        final Vector3f local=new Vector3f(),axis=new Vector3f();
        final Matrix4f frame=new Matrix4f(),part=new Matrix4f();
        final Quaternionf view=new Quaternionf(),inverse=new Quaternionf(),joint=new Quaternionf();
        int lastGrip=-1,lastHand;

        void draw(FirstPersonHandsAndItemsRenderState hands,PoseStack pose,StickLayers access,int at,int hand,int charm){
            boolean altai=Phl.altaiGrip();
            if(lastHand!=hand || lastGrip!=Phl.prefs.grip)chain.clear();
            lastHand=hand;lastGrip=Phl.prefs.grip;
            // fallback holds the blade very low. Use its visible tip for the pin on that grip.
            var sockets=StickSockets.at(altai,altai?-hand:hand);
            float size=sockets.size();
            sockets.anchor(anchor);
            var layers=access.phl$layers();
            layers[at].setLocalTransform(sockets.mount(part,1f/16));

            // Include the actual wrist, swing, inspection, equip and camera bob transforms.
            frame.set(pose.last().pose()).translate(-hand*1.18f/16,2.1f/16,-1.7f/16)
                    .rotate(base(hand)).scale(.94f).translate(-.5f,-.5f,-.5f);
            frame.getUnnormalizedRotation(view).normalize().conjugate(inverse);
            frame.transformPosition(pin.set(anchor).div(16)).mul(16);
            view.transform(tip.set(8.15f,1.05f,4.4f).sub(anchor)).div(size);
            view.transform(heel.set(8,1.12f,8.60f).sub(anchor)).div(size);
            view.transform(handle.set(8,18.21f,15.75f).sub(anchor)).div(size);
            chain.colliders(tip,heel,handle,1/size);
            chain.update(System.nanoTime(),charm,pin,hands.viewYRot,hands.viewXRot,skating,
                    Phl.prefs.animation && PulseClient.settings.motion && !Minecraft.getInstance().isPaused());

            for(int i=1;i<=CharmChain.BODY;i++){
                var start=chain.node(i-1);
                axis.set(chain.node(i)).sub(start).normalize();
                inverse.transform(local.set(start)).mul(size).add(anchor).div(16);
                // The links alternate by a quarter turn in the meshes. Minimal rotation
                // transports the face normal along the swinging direction without Euler flips.
                // Offset the mounting eye so the enamel is readable at the side of
                // the screen. The offset is fixed to the grip, leaving torsion free.
                float rest=i==CharmChain.BODY?(altai?-1.27f:-.99f):-1.08f;
                joint.rotationTo(0,-1,0,axis.x,axis.y,axis.z).rotateX(1.5707963f)
                        .rotateZ(hand*rest+chain.twist(i)).premul(inverse);
                float origin=Z+CharmChain.PITCH*(i-1);
                layers[at+i].setLocalTransform(part.translation(local).rotate(joint)
                        .scale(size).translate(-X/16,-Y/16,-origin/16));
            }
        }
    }
}
