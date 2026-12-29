package io.github.pulsecps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.awt.AlphaComposite;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteOrder;

/** Retained texture, one blit per visible layer. All raster work runs only on invalidation. */
final class PulseTexture implements AutoCloseable {
    private final Identifier id;
    private DynamicTexture gpu;
    private BufferedImage cpu;
    private int[] rgba;
    private int width, height;

    PulseTexture(String name) { id=Identifier.fromNamespaceAndPath("pulsecps","runtime/"+name); }
    boolean needsSize(int w,int h) {return cpu==null || w!=width || h!=height;}
    PulseCanvas begin(int w,int h,int accent) {
        if(needsSize(w,h)) {
            width=w;height=h;
            cpu=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
            rgba=new int[w*h];
            gpu=new DynamicTexture(id::toString,w,h,false);
            Minecraft.getInstance().getTextureManager().register(id,gpu);
        }
        var graphics=cpu.createGraphics();
        graphics.setComposite(AlphaComposite.Clear);
        graphics.fillRect(0,0,w,h);
        graphics.setComposite(AlphaComposite.SrcOver);
        return new PulseCanvas(graphics,accent);
    }
    Identifier identifier(){return id;}
    net.minecraft.client.gui.font.glyphs.BakedGlyph logoGlyph(){
        return new net.minecraft.client.gui.font.glyphs.BakedSheetGlyph(
                com.mojang.blaze3d.font.GlyphInfo.simple(10),
                net.minecraft.client.gui.font.GlyphRenderTypes.createForColorTexture(id),
                gpu.getTextureView(),0,1,0,1,0,9,-1,8);
    }
    private final MenuLight light=new MenuLight();
    // Metadata in the fully transparent outside corner, preserved by the RGBA upload.
    void uploadMenu(int accent) {
        cpu.setRGB(0,0,accent&0xffffff);
        upload();
    }
    void menu(GuiGraphicsExtractor graphics,int x,int y,int scale,Settings s,double u,double v,float alpha){
        light.update(s,u,v);
        blit(graphics,x,y,scale,true,false,100,alpha);
    }
    void upload() {
        int[] pixels=((DataBufferInt)cpu.getRaster().getDataBuffer()).getData();
        for(int i=0;i<pixels.length;i++) {
            int v=pixels[i];
            rgba[i]=(v&0xff00ff00)|((v&255)<<16)|((v>>>16)&255);
        }
        gpu.getPixels().getPixelBytes().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(rgba);
        gpu.upload();
    }
    void blit(GuiGraphicsExtractor g,int pixelX,int pixelY,int scale) {
        blit(g,pixelX,pixelY,scale,false,false,0);
    }
    void blit(GuiGraphicsExtractor g,int pixelX,int pixelY,int scale,boolean menu,boolean twoRows,int opacity) {
        blit(g,pixelX,pixelY,scale,menu,twoRows,opacity,1);
    }
    void blit(GuiGraphicsExtractor g,int pixelX,int pixelY,int scale,boolean menu,boolean twoRows,int opacity,float visibility) {
        var pose=g.pose();
        pose.pushMatrix();
        try {
        pose.scale(1f/scale);
        if(!Glass.submit(g,gpu,pixelX,pixelY,width,height,menu,twoRows,opacity,visibility,light))
            g.blit(RenderPipelines.GUI_TEXTURED,id,pixelX,pixelY,0,0,width,height,width,height);
        } finally {pose.popMatrix();}
    }
    @Override public void close() {
        if(gpu!=null) Minecraft.getInstance().getTextureManager().release(id);
        gpu=null;cpu=null;rgba=null;
    }
}
