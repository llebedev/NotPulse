package io.github.pulsecps;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** glTF 2.0 subset for the bundled Blender exports: flat nodes in PHL pixels,
 * indexed triangles, float normals and one UV set. No filesystem/network URI resolution. */
final class StickMesh {
    record Material(String slot,int rgb,float roughness,float metal){}
    record Part(Material material,float[] vertices,int[] indices){}
    final Map<String,Part[]> pieces;
    static final int STRIDE=8;
    private static JsonObject at(JsonArray a,int i){return a.get(i).getAsJsonObject();}
    private static int integer(JsonObject o,String key){return o.get(key).getAsInt();}
    private static int optional(JsonObject o,String key){return o.has(key)?integer(o,key):0;}
    private final JsonObject doc;
    private final ByteBuffer bin;
    private record Attribute(int offset,int stride,int type,int count){}
    private Attribute attr(int i,String type,int width) throws IOException{
        var a=at(doc.getAsJsonArray("accessors"),i);
        var v=at(doc.getAsJsonArray("bufferViews"),integer(a,"bufferView"));
        int kind=integer(a,"componentType"),count=integer(a,"count");
        if(!a.get("type").getAsString().equals(type) || count<=0 || count>100_000 ||
                (width>1?kind!=5126:kind!=5121 && kind!=5123 && kind!=5125))
            throw new IOException("Unexpected PHL vertex data");
        int bytes=width*(kind==5121?1:kind==5123?2:4);
        int step=v.has("byteStride")?integer(v,"byteStride"):bytes;
        int offset=optional(v,"byteOffset")+optional(a,"byteOffset");
        if(offset<0 || step<bytes || offset+(count-1L)*step+bytes>bin.limit())throw new IOException("Truncated attribute");
        return new Attribute(offset,step,kind,count);
    }
    private void copy(float[] vertices,JsonObject attrs,String name,int width,int first)throws IOException{
        var a=attr(integer(attrs,name),"VEC"+width,width);
        if(a.count*STRIDE!=vertices.length)throw new IOException(name);
        for(int i=0;i<a.count;i++)for(int n=0;n<width;n++){
            float v=bin.getFloat(a.offset+i*a.stride+4*n);
            if(!Float.isFinite(v))throw new IOException("Invalid "+name);
            vertices[i*STRIDE+first+n]=v;
        }
    }
    private Part part(JsonObject item)throws IOException{
        var attrs=item.getAsJsonObject("attributes");
        int count=attr(integer(attrs,"POSITION"),"VEC3",3).count;
        float[] vertices=new float[count*STRIDE];
        copy(vertices,attrs,"POSITION",3,0);
        copy(vertices,attrs,"NORMAL",3,3);
        copy(vertices,attrs,"TEXCOORD_0",2,6);
        var a=attr(integer(item,"indices"),"SCALAR",1);
        if(a.count%3!=0 || item.has("mode") && integer(item,"mode")!=4)throw new IOException("Expected triangles");
        int[] ix=new int[a.count];
        for(int i=0;i<ix.length;i++){
            int p=a.offset+i*a.stride;
            int k=switch(a.type){
                case 5121 -> bin.get(p)&255;
                case 5123 -> bin.getShort(p)&65535;
                default -> bin.getInt(p);
            };
            if(k<0 || k>=count)throw new IOException("Out of range vertex");
            ix[i]=k*STRIDE;
        }
        var mat=at(doc.getAsJsonArray("materials"),integer(item,"material"));
        var pbr=mat.getAsJsonObject("pbrMetallicRoughness");
        var factor=pbr.getAsJsonArray("baseColorFactor");
        int rgb=0;
        for(int i=0;i<3;i++)rgb=rgb<<8|(int)Math.round(255*Math.pow(factor.get(i).getAsFloat(),1/2.2));
        return new Part(new Material(mat.get("name").getAsString(),rgb,
                pbr.get("roughnessFactor").getAsFloat(),pbr.get("metallicFactor").getAsFloat()),vertices,ix);
    }
    final boolean sculpted;
    StickMesh(boolean high,boolean sculpted)throws IOException{
        this.sculpted=sculpted;
        String name=high?"Pro":"Rink";
        var file="/assets/pulsecps/forge/"+(sculpted?"detail/":"")+name.toLowerCase(java.util.Locale.ROOT)+".glb";
        ByteBuffer b;
        try(var in=StickMesh.class.getResourceAsStream(file)){
            if(in==null)throw new IOException(file);
            b=ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
        }
        if(b.getInt()!=0x46546c67 || b.getInt()!=2 || b.getInt()!=b.limit())throw new IOException("glTF header");
        int n=b.getInt();
        if(b.getInt()!=0x4e4f534a || n<=0 || n>b.remaining())throw new IOException("glTF JSON");
        doc=JsonParser.parseString(new String(b.array(),20,n,StandardCharsets.UTF_8)).getAsJsonObject();
        b.position(20+n);
        if(b.getInt()!=b.remaining()-4 || b.getInt()!=0x004e4942)throw new IOException("glTF buffer");
        bin=b.slice().order(ByteOrder.LITTLE_ENDIAN);
        var data=new HashMap<String,Part[]>();
        for(var value:doc.getAsJsonArray("nodes")){
            var node=value.getAsJsonObject();
            String id=node.get("name").getAsString();
            if(!id.startsWith(name) || node.has("matrix") || node.has("rotation") || node.has("translation") || node.has("scale"))
                throw new IOException("Apply transforms in Blender: "+id);
            var mesh=at(doc.getAsJsonArray("meshes"),integer(node,"mesh"));
            var list=new ArrayList<Part>();
            for(var prim:mesh.getAsJsonArray("primitives"))list.add(part(prim.getAsJsonObject()));
            data.put(id.substring(name.length()),list.toArray(Part[]::new));
        }
        for(String id:new String[]{"Body","Track","Mount","Link1","Link2","Link3","Link4","Puck","Heart","Cup"})
            if(!data.containsKey(id))throw new IOException("GLB missing "+id);
        pieces=Map.copyOf(data);
    }
}
