package io.github.pulsecps;

import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A small depth-buffered orthographic viewport. The league menu can open outside
 * a world, so no client player, item renderer or mutable physics rig is needed. */
final class StickPreview {
    static final int SHAFT=1,TAPE=2,STICKER=3,CHARM=4,COUNTER=5;
    private final int W,H;
    private Matrix4f view=StickPreview.VIEW;
    private final Matrix4f previous=new Matrix4f();
    private int[] projection;
    private int projW,projH;
    StickPreview(){this(600,540);}
    StickPreview(int width,int height){W=width;H=height;}
    private static final Matrix4f VIEW=new Matrix4f().rotationXYZ(-.921f,1.158f,-2.322f).translate(-8,-9,-11);
    private record Key(StickMesh mesh,boolean pack,boolean tip,ForgeRenderer.Skin skin,int charm,int highlight,int accent,long animation){}
    private Key key;
    private BufferedImage image;
    private int[] pixels,map;
    private final int[][] atlases=new int[2][];
    private float[] depth;
    private byte[] areas,decals;
    private byte layer;
    private boolean foil;
    private final int[] leftInk=new int[5],topInk=new int[5],rightInk=new int[5],bottomInk=new int[5];
    // Four quiet crop marks over the selected print, without changing its colour.
    void highlight(PulseCanvas c,int id,int x,int y,double density){
        if(leftInk[id]>=rightInk[id])return;
        double l=x+leftInk[id]/density-6,t=y+topInk[id]/density-6;
        double r=x+rightInk[id]/density+6,b=y+bottomInk[id]/density+6;
        double w=Math.min(9,Math.min(r-l,b-t)*.26);
        for(int i=0;i<4;i++){
            double xx=(i&1)==0?l:r,yy=i<2?t:b;
            c.box((i&1)==0?xx:xx-w+2,yy,w,2,1,c.accent);
            c.box(xx,i<2?yy:yy-w+2,2,w,1,c.accent);
        }
    }
    int stickerAt(double x,double y){
        int i=(int)x,j=(int)y;
        if(decals==null || i<0 || i>=W || j<0 || j>=H)return -1;
        int closest=65,index=-1;
        for(int v=Math.max(0,j-8);v<=Math.min(H-1,j+8);v++)
            for(int u=Math.max(0,i-8);u<=Math.min(W-1,i+8);u++){
                int dist=(u-i)*(u-i)+(v-j)*(v-j);
                if(dist<closest && decals[v*W+u]>0){closest=dist;index=decals[v*W+u]-1;}
            }
        return index;
    }
    private float phase;
    private final Vector3f a=new Vector3f(),b=new Vector3f(),d=new Vector3f();
    private final Vector3f normal=new Vector3f();
    private static int[] atlas(boolean detailed){
        var id=detailed?ForgeRenderer.DETAIL_MAP:ForgeRenderer.MAP;
        try(var stream=StickPreview.class.getResourceAsStream("/assets/pulsecps/"+id.getPath())){
            return ImageIO.read(stream).getRGB(0,0,512,512,null,0,512);
        }catch(Exception e){return null;}
    }
    int pick(double x,double y){
        if(areas==null)return 0;
        // The extracted hover position is quantized to menu pixels. Snap clicks to
        // the same pixel centre, then use the nearest visible face in a 6px halo.
        int u=((int)x-249)*2+1,v=((int)y-131)*2+1;
        if(u<0 || u>=W || v<0 || v>=H)return 0;
        int result=areas[u+W*v];
        if(result!=0)return result;
        int best=145;
        for(int j=Math.max(-12,-v);j<=Math.min(12,H-1-v);j++){
            for(int i=Math.max(-12,-u);i<=Math.min(12,W-1-u);i++){
                int dist=i*i+j*j;
                if(dist>=best)continue;
                int region=areas[u+i+W*(v+j)];
                if(region!=0){result=region;best=dist;}
            }
        }
        return result;
    }
    void draw(PulseCanvas c,int sticker,int charm,PhlApi.Style style){
        draw(c,sticker,charm,style,0);
    }
    void draw(PulseCanvas c,int sticker,int charm,PhlApi.Style style,int highlight){
        draw(c,sticker,charm,style,highlight,Phl.prefs.model(),Phl.prefs.dragons());
    }
    void draw(PulseCanvas c,int sticker,int charm,PhlApi.Style style,int highlight,int model,boolean altai){
        view=VIEW;
        if(raster(c,sticker,charm,style,highlight,model,altai))
            c.g.drawImage(image,249,131,300,270,null);
    }
    BufferedImage thumbnail(PulseCanvas c,PhlApi.Numbered card){
        view=VIEW;
        if(!raster(c,card.sticker(),card.charm(),card.style(),0,card.model(),card.altai()) || !previous.equals(view))return null;
        var small=new BufferedImage(160,144,BufferedImage.TYPE_INT_ARGB);
        var g=small.createGraphics();
        try{
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image,0,0,160,144,null);
        }finally{g.dispose();}
        return small;
    }
    void viewport(PulseCanvas c,Matrix4f camera,PhlApi.Style style,int charm,int model,boolean altai,
                  int x,int y,int width,int height){
        view=camera;
        if(raster(c,0,charm,style,0,model,altai))
            c.g.drawImage(image,x,y,width,height,null);
    }
    // Pixel centre and inverse depth agree with the rasterizer even when looking at the back face.
    Vector3f unproject(double px,double py){
        if(depth==null)return null;
        int x=(int)px,y=(int)py;
        if(x<0 || y<0 || x>=W || y>=H)return null;
        float z=depth[x+W*y];
        if(!Float.isFinite(z))return null;
        return new Matrix4f(previous).invert().transformPosition(new Vector3f((x+.5f-302)/28,(286-y-.5f)/28,z));
    }
    private boolean raster(PulseCanvas c,int sticker,int charm,PhlApi.Style style,int highlight,int model,boolean altai){
        style=StickerArt.moved(style.dressed(),sticker);
        var finish=style.finish();
        if(finish!=null && finish.sticker()!=null)sticker=0;
        var skin=new ForgeRenderer.Skin(altai,Math.clamp(sticker,0,3),style);
        var next=new Key(ForgeRenderer.mesh(true,model==1?1:0),model==2,Phl.prefs.grip==StickMotion.ALTAI,skin,Math.clamp(charm,0,3),highlight,c.accent,(skin.foil() || style.holo() && finish!=null && finish.count()>0) && PulseClient.settings.motion?System.nanoTime()/100_000_000:0);
        if(image==null){
            image=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
            pixels=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
            depth=new float[W*H];areas=new byte[W*H];decals=new byte[W*H];
        }
        int index=next.mesh!=null && next.mesh.sculpted?1:0;
        if(atlases[index]==null)atlases[index]=atlas(index==1);
        map=atlases[index];
        if(map==null || next.mesh==null){
            c.center("Модель недоступна",398,265,14,PulseCanvas.MEDIUM,PulseCanvas.SUB);return false;
        }
        if(!next.equals(key) || !previous.equals(view)){
            previous.set(view);
            key=next;phase=StickGear.phase();
            Arrays.fill(leftInk,W);Arrays.fill(topInk,H);Arrays.fill(rightInk,0);Arrays.fill(bottomInk,0);
            Arrays.fill(pixels,0);Arrays.fill(depth,Float.NEGATIVE_INFINITY);Arrays.fill(areas,(byte)0);Arrays.fill(decals,(byte)0);
            if(key.pack){
                if(PixelPreview.texture!=null){
                    map=PixelPreview.texture;
                    render(PixelPreview.body,view,0);
                    if(key.skin.sticker()!=0 && PixelPreview.enamel!=null){
                        map=PixelPreview.enamel;
                        render(PixelPreview.decals[key.skin.sticker()],view,STICKER);
                    }
                    map=atlases[index];
                }
            }else mesh("Body",view,0);
            if(style.tracking())mesh("Track",view,COUNTER);
            if(key.charm>0){
                int side=view.m02()>0?1:-1;
                var socket=StickSockets.at(key.tip,side);
                var origin=new Matrix4f(view).translate(socket.x(),socket.y(),socket.z());
                float size=socket.size();
                mesh("Mount",new Matrix4f(view).mul(socket.mount(new Matrix4f(),1)),CHARM);
                // The preview chain hangs in the picture plane and shows the enamel face.
                var pin=origin.transformPosition(new Vector3f());
                var chain=new Matrix4f().translation(pin).rotateZ(-.13f).rotateX(1.5707963f)
                        .scale(size).translate(-StickSockets.X,-StickSockets.Y,-StickSockets.Z);
                for(int i=1;i<=4;i++)mesh(ForgeRenderer.CHAIN[i],chain,CHARM);
                mesh(ForgeRenderer.CHARMS[key.charm],chain,CHARM);
            }
            if(highlight!=0){
                // Trace the selected zone outside its silhouette. Do not recolour
                // the chosen paint while the pointer is over a swatch.
                for(int j=3;j<H-3;j++)for(int i=3;i<W-3;i++){
                    int k=j*W+i;
                    if(areas[k]!=highlight)continue;
                    for(int y=-3;y<=3;y++)for(int x=-3;x<=3;x++){
                        int n=k+y*W+x;
                        if(x*x+y*y<=9 && areas[n]!=highlight && pixels[n]==0)pixels[n]=key.accent;
                    }
                }
            }
            if(finish!=null && finish.paint()!=null)band(StickerArt.wear(finish.paint()),7.7f,10f);
            if(style.mural()!=null || style.pixels()!=null){
                var body=key.pack?PixelPreview.body:key.mesh.pieces.get("Body");
                for(var panel:StickPaint.panels(style.mural(),style.pixels()))
                    project(DecalSurface.mesh(body,panel.frame(),-1),view,panel.image());
            }
            if(finish!=null)for(int i=0;i<finish.count();i++){
                var placement=finish.at(i);
                var decal=StickerArt.onStick(placement.sticker(),placement.zone());
                if(decal==null)previous.zero();
                else{
                    var pl=DecalSurface.frame(placement,decal.getWidth(),decal.getHeight());
                    var body=key.pack?PixelPreview.body:key.mesh.pieces.get("Body");
                    layer=(byte)(i+1);
                    foil=style.holo() && placement.sticker().id()<0;
                    project(DecalSurface.mesh(body,pl,i),view,decal);
                    layer=0;foil=false;
                }
            }
            if(style.tracking())mark(style.counter(),8.86f,2,true);
            if(style.author()!=0){
                var ink=StickerArt.signature(style.signature(),style.drawing());
                band(ink,style.tracking()?6.28f:6.67f,StickerArt.inkWidth(ink,style.tracking()));
            }
        }
        return true;
    }
    private void project(StickMesh.Part mesh,Matrix4f view,BufferedImage img){
        if(mesh.vertices().length==0)return;
        projection=((DataBufferInt)img.getRaster().getDataBuffer()).getData();
        projW=img.getWidth();projH=img.getHeight();
        render(new StickMesh.Part[]{mesh},view,STICKER);
        projection=null;
    }
    private void band(BufferedImage img,float y,float len){
        var shaft=new Matrix4f(view).translate(8,.25f,7.75f).rotateX((float)Math.PI/8);
        int side=shaft.m02()>0?1:-1;
        float depth=key.pack?(len>6?.507f:.519f):(len>6?.488f:.504f);
        shaft.translate(side*depth,y-.25f,.5f).rotateY(side*(float)Math.PI/2).rotateZ((float)Math.PI/2);
        float w=len/2,h=len>6?.38f:w*img.getHeight()/img.getWidth();
        var vertices=new float[]{-w,-h,0,0,0,1,0,1, w,-h,0,0,0,1,1,1, w,h,0,0,0,1,1,0, -w,h,0,0,0,1,0,0};
        project(new StickMesh.Part(new StickMesh.Material("Decal",0xffffff,1,0),vertices,new int[]{0,8,16,0,16,24}),shaft,img);
    }
    private void mark(String text,float y,float max,boolean counter){
        var shaft=new Matrix4f(view).translate(8,.25f,7.75f).rotateX((float)Math.PI/8);
        var point=shaft.transformPosition(new Vector3f(shaft.m02()>0?.52f:-.52f,y-.25f,.5f));
        var g=image.createGraphics();
        try{
            g.translate(302+point.x*28,286-point.y*28);
            g.rotate(-Math.atan2(shaft.m11(),shaft.m10()));
            g.setFont(new Font(counter?Font.MONOSPACED:Font.SANS_SERIF,counter?Font.BOLD:Font.BOLD|Font.ITALIC,22));
            int span=g.getFontMetrics().stringWidth(text);
            double scale=Math.min(.64,28*max/(span+7));
            g.scale(scale,scale);
            if(!counter){g.setColor(new Color(0x0c1119));g.fillRect(-span/2-3,-11,span+6,21);}
            g.setColor(new Color(counter?0xffb14d:0xfcfbef));
            g.drawString(text,-span/2,7);
        }finally{g.dispose();}
    }
    private static void point(Matrix4f view,Vector3f out,float[] v,int pos){
        view.transformPosition(out.set(v[pos],v[pos+1],v[pos+2]));
        out.x=302+out.x*28;out.y=286-out.y*28;
    }
    private void mesh(String name,Matrix4f view,int fixedArea){
        render(key.mesh.pieces.get(name),view,fixedArea);
    }
    private void render(StickMesh.Part[] batch,Matrix4f view,int fixedArea){
        for(var part:batch){
            float[] vertices=part.vertices();int[] indices=part.indices();
            var mat=part.material();
            int region=fixedArea!=0?fixedArea:switch(mat.slot()){
                case "Blade","PackBlade" -> STICKER;
                case "Shaft","PackShaft" -> SHAFT;
                case "Grip","Thread" -> TAPE;
                default -> 0;
            };
            var skin=key.skin;
            int color=skin.color(mat);
            for(int i=0;i<indices.length;i+=3){
                int l=indices[i],m=indices[i+1],n=indices[i+2];
                point(view,a,vertices,l);point(view,b,vertices,m);point(view,d,vertices,n);
                float dx=b.x-a.x,dy=b.y-a.y,ex=d.x-a.x,ey=d.y-a.y;
                float area=dx*ey-dy*ex;
                if(area>=-.001f)continue;
                int left=Math.max(0,(int)Math.min(a.x,Math.min(b.x,d.x)));
                int right=Math.min(W-1,(int)Math.max(a.x,Math.max(b.x,d.x)));
                int top=Math.max(0,(int)Math.min(a.y,Math.min(b.y,d.y)));
                int bottom=Math.min(H-1,(int)Math.max(a.y,Math.max(b.y,d.y)));
                view.transformDirection(normal.set(vertices[l+3],vertices[l+4],vertices[l+5])).normalize();
                float shade=.74f+.3f*Math.max(0,.35f*normal.x+.55f*normal.y+.76f*normal.z);
                boolean blade=region==STICKER && !key.pack && projection==null;
                float u0=vertices[l+6]+skin.tile(mat.slot()),v0=vertices[l+7]+(blade?skin.v():0);
                float du=vertices[m+6]-vertices[l+6],dv=vertices[m+7]-vertices[l+7];
                float eu=vertices[n+6]-vertices[l+6],ev=vertices[n+7]-vertices[l+7];
                int tint=blade && skin.foil()?StickGear.foil((int)(vertices[l+6]*34),phase+vertices[l+7]*2.2f):skin.band(mat.slot(),color,vertices,l,m,n);
                for(int y=top;y<=bottom;y++)for(int x=left;x<=right;x++){
                    float rx=x+.5f-a.x,ry=y+.5f-a.y;
                    float t=(rx*ey-ry*ex)/area,u=(ry*dx-rx*dy)/area;
                    if(t<-.0001f || u<-.0001f || t+u>1.0001f)continue;
                    float z=a.z+t*(b.z-a.z)+u*(d.z-a.z);
                    int k=y*W+x;
                    if(z<=depth[k])continue;
                    if(projection!=null){
                        int ixu=Math.clamp((int)((u0+t*du+u*eu)*projW),0,projW-1);
                        int iyv=Math.clamp((int)((v0+t*dv+u*ev)*projH),0,projH-1);
                        int pixel=projection[iyv*projW+ixu];
                        if((pixel>>>24)<64)continue;
                        depth[k]=z;decals[k]=layer;
                        if(layer>0){
                            int i0=layer-1;
                            leftInk[i0]=Math.min(leftInk[i0],x);topInk[i0]=Math.min(topInk[i0],y);
                            rightInk[i0]=Math.max(rightInk[i0],x);bottomInk[i0]=Math.max(bottomInk[i0],y);
                        }
                        pixels[k]=foil?StickGear.foil(ixu*20/projW,phase+iyv*.3f/projH):pixel|0xff000000;
                        continue;
                    }
                    depth[k]=z;areas[k]=(byte)region;
                    int tx=(int)((u0+t*du+u*eu)*512),ty=(int)((v0+t*dv+u*ev)*512);
                    int tex=map[(ty&511)*512+(tx&511)];
                    int px=0xff000000;
                    for(int bit=0;bit<=16;bit+=8)px|=Math.min(255,(int)((tint>>bit&255)*(tex>>bit&255)*shade/255))<<bit;
                    pixels[k]=px;
                }
            }
        }
    }
}
