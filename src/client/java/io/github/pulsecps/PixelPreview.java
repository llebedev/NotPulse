package io.github.pulsecps;

import com.google.gson.*;
import java.util.ArrayList;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Convert the two fallback boxes and the selected decal into preview triangles.
 * In game Minecraft itself bakes these exact models. */
final class PixelPreview {
    private static final String[] FACES={"north","south","west","east","up","down"};
    private static final int[][] CORNERS={{7,6,4,5},{2,3,1,0},{6,2,0,4},{3,7,5,1},{6,7,3,2},{0,1,5,4}};
    static final int[] enamel=load("enamel"),texture=enamel;
    static final StickMesh.Part[] body=parts("rink_pixel");
    static final StickMesh.Part[][] decals={null,parts("decal_1"),parts("decal_2"),parts("decal_3")};
    private static int[] load(String name){
        var pixels=new int[512*512];
        try(var in=PixelPreview.class.getResourceAsStream("/assets/pulsecps/textures/item/phl/"+name+".png")){
            var image=ImageIO.read(in);
            for(int y=0;y<512;y++)for(int x=0;x<512;x++)
                pixels[y*512+x]=image.getRGB(x*image.getWidth()/512,y*image.getHeight()/512);
        }catch(Exception e){return null;}
        return pixels;
    }
    private static float n(JsonArray a,int i){return a.get(i).getAsFloat();}
    private static StickMesh.Part[] parts(String name){
        var result=new ArrayList<StickMesh.Part>();
        try(var in=PixelPreview.class.getResourceAsStream("/assets/pulsecps/models/item/phl/"+name+".json")){
            for(var el:JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("elements")){
                var box=el.getAsJsonObject();
                var from=box.getAsJsonArray("from");var to=box.getAsJsonArray("to");
                var tf=new Matrix4f();
                if(box.has("rotation")){
                    var rot=box.getAsJsonObject("rotation");
                    var o=rot.getAsJsonArray("origin");
                    tf.translate(n(o,0),n(o,1),n(o,2)).rotateX((float)Math.toRadians(rot.get("angle").getAsFloat()))
                        .translate(-n(o,0),-n(o,1),-n(o,2));
                }
                for(int f=0;f<6;f++){
                    var face=box.getAsJsonObject("faces").getAsJsonObject(FACES[f]);
                    if(face==null)continue;
                    var uv=face.getAsJsonArray("uv");
                    float[] data=new float[32];
                    Vector3f[] q=new Vector3f[4];
                    for(int i=0;i<4;i++){
                        int k=CORNERS[f][i];
                        q[i]=tf.transformPosition(new Vector3f(n((k&1)==0?from:to,0),n((k&2)==0?from:to,1),n((k&4)==0?to:from,2)));
                    }
                    var normal=new Vector3f(q[3]).sub(q[0]).cross(new Vector3f(q[1]).sub(q[0])).normalize();
                    for(int i=0;i<4;i++){
                        int at=8*i;
                        data[at]=q[i].x;data[at+1]=q[i].y;data[at+2]=q[i].z;
                        data[at+3]=normal.x;data[at+4]=normal.y;data[at+5]=normal.z;
                        data[at+6]=n(uv,i==0 || i==3?0:2)/16;
                        data[at+7]=n(uv,i<2?1:3)/16;
                    }
                    result.add(new StickMesh.Part(new StickMesh.Material(n(to,1)>10?"PackShaft":"PackBlade",0xffffff,1,0),
                            data,new int[]{0,24,16,0,16,8}));
                }
            }
        }catch(Exception e){return new StickMesh.Part[0];}
        return result.toArray(StickMesh.Part[]::new);
    }
}
