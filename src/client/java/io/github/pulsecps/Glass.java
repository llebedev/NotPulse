package io.github.pulsecps;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

/** The HUD and settings are mutually exclusive. Only menus request a full, downsampled backdrop. HUD capture stays local. */
public final class Glass {
    // Startup and resource reload screens must not construct our pipeline.
    private static class Material {
        private static final RenderPipeline FILTER=RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("pulsecps","pipeline/frost"))
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
                .withVertexShader("core/screenquad")
                .withFragmentShader(Identifier.fromNamespaceAndPath("pulsecps","core/frost"))
                .withColorTargetState(ColorTargetState.DEFAULT)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withCull(false).build();
        private static final RenderPipeline LENS = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("pulsecps","pipeline/lens"))
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1)
                .withVertexShader("core/position_tex_color")
                .withFragmentShader(Identifier.fromNamespaceAndPath("pulsecps","core/lens"))
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withVertexBinding(0,DefaultVertexFormat.POSITION_TEX_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS).build();
    }
    private static TextureTarget back,soft;
    private static int x,top,width,height;
    private static boolean pending,logged;
    private static long retry;
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("NotPulse");

    static boolean submit(GuiGraphicsExtractor gui, DynamicTexture labels,int px,int py,int w,int h,
                          boolean menu,boolean twoRows,int opacity,float visibility,MenuLight light) {
        if(retry!=0 && System.nanoTime()<retry || opacity<=0 || w<=0 || h<=0)return false;
        try {
            return draw(gui,labels,px,py,w,h,menu,twoRows,opacity,visibility,light);
        } catch(RuntimeException failure){
            retry=System.nanoTime()+3_000_000_000L;pending=false;
            LOG.warn("Glass unavailable, using translucent panels",failure);
            return false;
        }
    }

    private static boolean draw(GuiGraphicsExtractor gui, DynamicTexture labels,int px,int py,int w,int h,
                                boolean menu,boolean twoRows,int opacity,float visibility,MenuLight light) {
        var renderer=Minecraft.getInstance().gameRenderer;
        var target=renderer.mainRenderTarget();
        if (Minecraft.getInstance().gui.overlay()!=null || target==null || target.getColorTexture()==null || px<0 || py<0 ||
                px+w>target.width || py+h>target.height || opacity==0 || pending) return false;
        // Use the active RenderPearl device, including OpenGL 3.3. Never bind a raw GL framebuffer.
        var compiled=RenderSystem.getCompiledPipelineNullable(Material.LENS);
        if(compiled==null || compiled.isClosed()){retry=System.nanoTime()+350_000_000L;return false;}
        var filter=RenderSystem.getCompiledPipelineNullable(Material.FILTER);
        if(filter==null || filter.isClosed()){retry=System.nanoTime()+350_000_000L;return false;}
        var format=target.getColorTexture().getFormat();
        int scale=menu?4:1;
        boolean full=menu && light.fullScreen();
        int cw=full?target.width:w,ch=full?target.height:h;
        if(back==null || (soft!=null)!=menu || cw!=width || ch!=height || back.getColorTexture().getFormat()!=format){
            release();
            width=cw;height=ch;
            back=new TextureTarget("NotPulse crop",(cw+scale-1)/scale,(ch+scale-1)/scale,format,null);
            if(menu)soft=new TextureTarget("NotPulse frost",(cw+7)/8,(ch+7)/8,format,null);
        }
        x=full?0:px;top=full?0:py;pending=true;
        var textures=TextureSetup.doubleTexture(labels.getTextureView(),labels.getSampler(),
                (soft==null?back:soft).getColorTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        int material=(Math.round(visibility*255)<<24)|(menu?light.packed():(twoRows?0xff00:0)|Math.round(opacity*2.55f));
        // UVs stay in label space. Extending the same quad gives the surrounding world
        // and the sheet a common projection, even under fractional GUI scaling.
        int dx=px-x,dy=py-top;
        renderer.gameRenderState().guiRenderState.addGuiElement(new BlitRenderState(Material.LENS,textures,
                new Matrix3x2f(gui.pose()),x,top,x+cw,top+ch,-dx/(float)w,(cw-dx)/(float)w,
                -dy/(float)h,(ch-dy)/(float)h,material,null));
        return true;
    }

    // 26.3's GL blit backend forwards width/height as end coordinates on
    // subrectangle copies. Sample the source directly and flip Y here exactly once.
    private static void filter(RenderTarget source,TextureTarget out,org.joml.Matrix4f crop){
        var transform=RenderSystem.getDynamicUniforms().writeTransform(crop);
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        try(var pass=encoder.createRenderPass(()->"NotPulse backdrop",out.getColorTextureView(),java.util.Optional.empty())){
            pass.setPipeline(RenderSystem.getCompiledPipeline(Material.FILTER));
            pass.setUniform("DynamicTransforms",transform);
            pass.setUniform("InSampler",source.getColorTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3,1,0,0);
        }
    }
    public static void capture(RenderTarget target){
        if(!pending || back==null || target==null || target.getColorTexture()==null
                || Minecraft.getInstance().gui.overlay()!=null)return;
        if(x+width>target.width || top+height>target.height)return;
        try{
            float u=1f/target.width,v=1f/target.height;
            filter(target,back,new org.joml.Matrix4f().translation(x*u,1-top*v,soft==null?0:1)
                    .scale(width*u,-height*v,1));
            if(soft!=null)filter(back,soft,new org.joml.Matrix4f().translation(0,0,1.35f));
            if(!logged){
                LOG.info("NotPulse glass active on {} (filtered viewport)",RenderSystem.getDevice().getDeviceInfo().backendName());
                logged=true;
            }
        }catch(RuntimeException failure){
            pending=false;retry=System.nanoTime()+3_000_000_000L;
            LOG.warn("Glass capture unavailable, using translucent panels",failure);
        }
    }
    public static void finish(){pending=false;}
    public static void release(){
        if(back!=null)back.destroyBuffers();
        if(soft!=null)soft.destroyBuffers();
        back=soft=null;pending=false;retry=0;
    }
    private Glass(){}
}
