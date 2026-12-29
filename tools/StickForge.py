"""Blender 5.2 --background --factory-startup --python tools/StickForge.py
PHL model pixels (1/16 block). Blender Z up, output glTF Y up.
"""
import bpy, bmesh, math, sys, struct, random, zlib
from pathlib import Path
from math import sin, cos, pi
from mathutils import Vector
ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'src/main/resources/assets/pulsecps'
MESH=OUT/'forge'
MESH.mkdir(exist_ok=True,parents=True)
ART=OUT/'textures/phl/forge.png'
BLEND=ROOT/'build/forge'
BLEND.mkdir(exist_ok=True,parents=True)
bpy.ops.wm.read_factory_settings(use_empty=True)
scene=bpy.context.scene
scene.unit_settings.system='METRIC'
scene.unit_settings.scale_length=.0625
C,S=cos(pi/8),sin(pi/8)
# Each blade variant has a 160 x 64 region. Paint, print and foil share one depth sample.
N=512
rng=random.Random(3107)
pixels=bytearray([255]*(N*N*3))
def pix(x,y,rgb):
    if 0<=x<N and 0<=y<N:
        n=(y*N+x)*3
        pixels[n:n+3]=bytes(rgb)
def rect(x,y,w,h,rgb):
    for v in range(y,y+h):
        for u in range(x,x+w):pix(u,v,rgb)
def fabric(top,h,scale,base):
    for y in range(0,h,scale):
        for x in range(0,512,scale):
            n=int((x//scale+2*(y//scale))%4)
            v=min(255,base+[9,-10,5,21][n]+rng.randrange(-9,9))
            rect(x,y+top,scale,scale,(v,v,v))
# Four texels across the shaft. Distinct wool tones pick out the wrap on a moving hand.
fabric(0,42,8,228)
fabric(326,51,9,230)
for row in range(3):
    for i in range(20):
        shade=[0,-16,11,0,9,-7][(i+row*2)%6]
        for col in range(2):
            colour=[(44,55,69),(194,87,18)][col]
            if i>=15 or i<=2:colour=(37,37,42)
            if i in (3,4):colour=(226,233,238)
            rect(160*col+i*8,396+row*10,8,10,tuple(c+shade for c in colour))
ice=(239,243,239)
bolt=['....XX','...XX.','..XX..','.XXXXX','...XX.','..XX..','.XX...']
flame=['...X...','..XX...','..XXX.X','X.XXXXX','XXXX+XX','XX+++XX','.XXXXX.']
star=['...X...','..XXX..','XXXXXXX','.XX+XX.','..XXX..','.XX.XX.','.X...X.']
for finish in range(3):
    off=160*finish
    tint=[(92,233,202),(245,111,17),(255,255,255)][finish]
    for design in range(4):
        top=50+64*design
        # 16 x 8 face, nearest neighbour at every scale. The Altai blade is
        # amber under tape, with a white toe wrap like the league pack.
        for j in range(8):
            for i in range(20):
                v=[1,3,2,1,0,2,3,1][(i+j*3)%8]
                if finish==0:
                    col=[(18,30,44),(27,39,52),(35,46,61),(44,55,67)][v]
                elif finish==1:
                    col=[(133,56,11),(168,71,7),(202,83,9),(224,105,19)][v]
                else:col=(18+5*v,)*3
                if i<=2 or i>=17:
                    col=(34,33,38) if v<2 else (44,45,46)
                if i==3 or i==4:
                    col=ice if v>0 else (193,206,214)
                if i==15:col=tint if finish==0 else (51,40,35)
                if finish==1 and i in (5,8,12,16) and not design:
                    col=(120,49,9) if v<2 else (160,64,5)
                if design and 6<=i<=14:col=(24+v*3,27+v*3,36+v*3)
                rect(off+i*8,top+j*8,8,8,col)
        if design==0 and finish==0:
            glyph=['XX...X','XXX..X','X.XX.X','X..XXX','X...XX']
            for j,row in enumerate(glyph):
                for i,k in enumerate(row):
                    if k=='X':rect(off+56+i*8,top+12+j*8,8,8,ice if i==5 else tint)
        elif design:
            glyph=[bolt,flame,star][design-1]
            for j,row in enumerate(glyph[::-1]):
                for i,k in enumerate(row):
                    if k=='.':continue
                    col=ice if finish==2 or k=='+' else [(108,255,226),(255,94,38),(255,200,40)][design-1]
                    rect(off+56+i*8,top+4+j*8,8,8,col)
for y in range(448,512):
    for x in range(64):
        r=math.hypot(x-32,y-480)
        col=ice if 22<r<24 else (25,34,41)
        if abs(x-32)<4 and abs(y-480)<14 or abs(y-480)<4 and abs(x-32)<14:col=(94,241,207)
        pix(x,y,col)
def chunk(kind,data):
    return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(kind+data))
raster=b''.join(b'\0'+pixels[i:i+N*3] for i in range(0,len(pixels),N*3))
ART.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',N,N,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raster,9))+chunk(b'IEND',b''))
image=bpy.data.images.load(str(ART))
image.pack()
materials={}
def material(name,rgb,rough,metal):
    m=bpy.data.materials.new(name)
    m.use_nodes=True
    c=tuple((int(rgb[i:i+2],16)/255)**2.2 for i in (0,2,4))+(1,)
    m.diffuse_color=c;m.roughness=rough;m.metallic=metal
    tree=m.node_tree;bs=tree.nodes['Principled BSDF']
    bs.inputs['Metallic'].default_value=metal
    bs.inputs['Roughness'].default_value=rough
    tex=tree.nodes.new('ShaderNodeTexImage');tex.image=image;tex.interpolation='Closest';tex.location=(-660,250)
    mul=tree.nodes.new('ShaderNodeMixRGB');mul.blend_type='MULTIPLY';mul.inputs[0].default_value=1
    mul.inputs[2].default_value=c;mul.location=(-310,240)
    tree.links.new(tex.outputs['Color'],mul.inputs[1]);tree.links.new(mul.outputs[0],bs.inputs['Base Color'])
    materials[name]=m
for entry in [('Shaft','405469',.32,.19),('Grip','e3eeed',.84,0),('Accent','64f1ce',.28,.32),
              ('Edge','9eaebb',.27,.63),('Carbon','293241',.37,.11),('Boot','131921',.81,0),
              ('Blade','ffffff',.42,.09),('BladeEdge','ffffff',.56,0),('Thread','96a5b0',.79,0),
              ('Ceramic','f8faf8',.32,.17),('Alloy','b8c5cc',.43,.57),('Glass','15212a',.14,.33),
              ('Gold','ffba34',.24,.75),('Ruby','fa315d',.25,.25),('Rose','ff93a3',.21,.36),
              ('Puck','ffffff',.43,.2)]:
    material(*entry)
flat=(500,490)
def blender(v):return (v[0],-v[2],v[1])
def shaft(x,t,z):
    return (8+x,.25+(t-.25)*C-(.5+z)*S,7.75+(t-.25)*S+(.5+z)*C)
def collection(name):
    col=bpy.data.collections.new(name);scene.collection.children.link(col);return col
class Mesh:
    def __init__(self):
        self.v=[];self.faces=[];self.attrs=[];self.groups={}
    def point(self,pt,group=None):
        i=len(self.v);self.v.append(blender(pt))
        if group:self.groups.setdefault(group,[]).append(i)
        return i
    def face(self,ix,mat,uv=None):
        self.faces.append(ix);self.attrs.append((mat,uv or [flat]*len(ix)))
    def bridge(self,a,b,mat):
        for i in range(len(a)):
            j=(i+1)%len(a)
            self.face([a[i],a[j],b[j],b[i]],mat)
    def finish(self,name,col):
        mesh=bpy.data.meshes.new(name)
        mesh.from_pydata(self.v,[],self.faces);mesh.update()
        for mat in dict.fromkeys(m for m,u in self.attrs):mesh.materials.append(materials[mat])
        uv=mesh.uv_layers.new(name='PHL')
        for p,(m,coords) in zip(mesh.polygons,self.attrs):
            p.material_index=mesh.materials.find(m)
            for i,(u,v) in zip(p.loop_indices,coords):uv.data[i].uv=(u/N,1-v/N)
        bm=bmesh.new();bm.from_mesh(mesh)
        bmesh.ops.recalc_face_normals(bm,faces=list(bm.faces))
        assert not any(not e.is_manifold for e in bm.edges),name
        assert all(f.calc_area()>1e-7 for f in bm.faces),name
        for f in bm.faces:f.smooth=False
        for edge in bm.edges:edge.smooth=edge.calc_face_angle()<.72
        bm.to_mesh(mesh);bm.free()
        obj=bpy.data.objects.new(name,mesh);col.objects.link(obj)
        for group,inds in self.groups.items():
            obj.vertex_groups.new(name=group).add(inds,1,'REPLACE')
        return obj

def contour(res,corner=.235):
    for j in range(4):
        for i in range(res+1):
            a=(j+i/res)*pi/2
            yield ((1 if j in (0,3) else -1)*(1-corner)+corner*cos(a),
                   (1 if j<2 else -1)*(1-corner)+corner*sin(a))

def body(hi):
    m=Mesh(); rings=[];coords={};profile=list(contour(3 if hi else 1,.145))
    # Smooth toe roll and a curved blade with increased thickness near the heel.
    for z,b,t,c,w in [(4.00,.20,1.8,.13,.314),(4.09,.12,1.90,.12,.362),
        (4.2,.10,1.96,.11,.375),(4.46,.08,1.99,.09,.38),(4.92,.065,2.00,.06,.39),
        (5.70,.052,2.01,-.015,.39),(6.48,.044,1.99,-.045,.379),(7.22,.04,1.98,-.02,.405),
        (7.77,.04,1.98,0,.435),(8.12,.05,2.02,0,.453)]:
        row=[]
        for x,h in profile:
            y=b+(h+1)*.5*(t-b)
            pt=(8+c+x*w+.032*h,y,z)
            ix=m.point(pt,'01 Blade | UV print');row.append(ix)
            coords[ix]=(x,h,pt,0)
        rings.append((row,'Blade'))
    # Inner and outer edges have different bend radii. One manifold through the elbow.
    for z0,y0,z1,y1,w in [(8.58,.12,8.29,2.08,.46),(8.98,.37,8.42,2.19,.47),(9.23,.81,8.52,2.37,.48),(9.413,1.49,8.64,2.56,.48)]:
        row=[]
        for x,h in profile:
            r=.5*(1+h)
            pt=(8+x*w,y0+(y1-y0)*r,z0+(z1-z0)*r)
            ix=m.point(pt,'02 Heel');row.append(ix);coords[ix]=(x,h,pt,1)
        rings.append((row,'Carbon'))
    def shaftrow(t,mat,r=.48,rake=0):
        row=[]
        for x,h in profile:
            u=t+rake*h
            pt=shaft(x*r,u,-h*r)
            group='03 Shaft | dye A' if t<15 else '04 Tape | dye B' if t<19.55 else '05 Cap'
            ix=m.point(pt,group);row.append(ix);coords[ix]=(x,h,pt,u)
        rings.append((row,mat))
    for t,mat,rake in [(2.92,'Shaft',0),(3.24,'Carbon',.0),(3.61,'Accent',.0),
        (3.9,'Carbon',0),(4.11,'Ceramic',0),(4.35,'Shaft',0),(4.66,'Accent',0),
        (4.99,'Shaft',0),(5.22,'Carbon',0),(5.48,'Accent',0),(5.68,'Carbon',0),
        (7.22,'Shaft',0),(7.33,'Carbon',0),(7.45,'Accent',0),(8.35,'Shaft',0),
        (9.94,'Shaft',0),(11.2,'Shaft',0),(12.98,'Shaft',0),(13.23,'Carbon',0),
        (13.48,'Accent',0),(13.66,'Shaft',0),(14.12,'Accent',0),
        (14.63,'Carbon',0),(14.76,'Ceramic',0),(14.88,'Boot',0)]:
        shaftrow(t,mat,.48,rake)
    shaftrow(14.98,'Thread',.52)
    # Worked tape: raised lips are part of the grip, never a second sleeve.
    if hi:
        for i in range(6):
            t=15.53+.68*i
            shaftrow(t,'Grip',.526,.054)
            shaftrow(t+.062,'Grip',.539,.054)
            shaftrow(t+.128,'Thread',.533,.054)
            shaftrow(t+.171,'Thread',.51,.054)
    else:
        for i in range(6):
            shaftrow(15.35+.68*i,'Grip',.526,.11)
            shaftrow(15.43+.68*i,'Thread',.514,.11)
    for t,mat,r in [(19.39,'Grip',.515),(19.50,'Carbon',.518),(19.56,'Accent',.552),
                    (19.69,'Boot',.59),(19.83,'Boot',.59),(19.92,'Edge',.54),(19.96,'Boot',.456)]:
        shaftrow(t,mat,r)
    m.face(rings[0][0],'Boot');m.face(rings[-1][0],'Boot')
    for (a,_),(b,mat) in zip(rings,rings[1:]):
        for i in range(len(profile)):
            j=(i+1)%len(profile)
            ix=[a[i],a[j],b[j],b[i]]
            side=abs(profile[i][0]+profile[j][0])>1.46
            face=mat
            if mat=='Blade' and not side:face='BladeEdge'
            uv=[]
            for n in ix:
                x,h,(xx,y,z),t=coords[n]
                if face=='Blade':uv.append((80+(z-6.02)*31,82-(y-1)*28))
                elif face=='BladeEdge':uv.append((80+(z-6.02)*31,409+10*x))
                elif face in ('Grip','Thread'):uv.append((16+(t-14.6)*36,353+20*(h if side else x)))
                elif face in ('Carbon','Shaft'):uv.append((18+(t if t else z)*23,22+17*(h if side else x)))
                else:uv.append(flat)
            m.face(ix,face,uv)
    return m

def track():
    m=Mesh()
    for side in (-1,1):
        a=None
        for distance,w,h,mat in [(.435,1.245,.418,'Carbon'),(.545,1.245,.418,'Carbon'),(.583,1.202,.368,'Edge'),
                                  (.583,1.134,.304,'Carbon'),(.560,1.114,.292,'Boot')]:
            b=[m.point(shaft(distance*side,8.86+x*w,z*h),'06 StatTrak') for x,z in contour(1,.125)]
            if a:m.bridge(a,b,mat)
            else:m.face(b,'Carbon')
            a=b
        m.face(a,'Glass')
    return m
X,Y,Z=8.57,6.3,11.16
def ring(m,center,width,length,r,flip,hi):
    steps=12 if hi else 8
    sides=6 if hi else 4
    rings=[]
    for i in range(steps):
        a=i*2*pi/steps
        pts=[]
        for j in range(sides):
            b=j*2*pi/sides
            x=(width+r*cos(b))*cos(a); y=r*sin(b);z=(length+r*cos(b))*sin(a)
            if flip:x,y=y,x
            pts.append(m.point((center[0]+x,center[1]+y,center[2]+z)))
        rings.append(pts)
    for a,b in zip(rings,rings[1:]+rings[:1]):m.bridge(a,b,'Alloy')
def mount(hi):
    m=Mesh();a=None
    for z,w,mat in [(-.658,.147,'Carbon'),(-.498,.231,'Boot'),(-.395,.231,'Alloy'),(-.337,.182,'Edge'),(-.306,.118,'Carbon'),(-.152,.107,'Alloy')]:
        b=[m.point((X+w*x,Y+w*y,Z+z)) for x,y in contour(2 if hi else 1)]
        if a:m.bridge(a,b,mat)
        else:m.face(b,'Boot')
        a=b
    m.face(a,'Alloy')
    ring(m,(X,Y,Z-.076),.16,.183,.059,True,hi)
    return m
def charm(name,hi):
    m=Mesh()
    ring(m,(X,Y,Z+2.55),.164,.255,.065,False,hi)
    if name=='Puck':
        steps=12 if hi else 8
        a=None
        for h,r,mat in [(-.37,.78,'Boot'),(-.30,.9,'Carbon'),(-.224,.9,'Edge'),(-.18,.9,'Accent'),
                          (.18,.9,'Boot'),(.224,.9,'Accent'),(.30,.9,'Edge'),(.37,.78,'Carbon')]:
            b=[m.point((X+cos(j*2*pi/steps)*r,Y+h,Z+3.54+sin(j*2*pi/steps)*r)) for j in range(steps)]
            uv=[(32+cos(j*2*pi/steps)*30,480+sin(j*2*pi/steps)*30) for j in range(steps)]
            if a:m.bridge(a,b,mat)
            else:m.face(b,'Puck',uv)
            a=b
        m.face(a,'Puck',uv)
    elif name=='Heart':
        outline=[(0,-.55),(.24,-.79),(.62,-.79),(.904,-.5),(.904,-.112),(.0,.91),(-.904,-.112),(-.904,-.5),(-.62,-.79),(-.24,-.79)]
        a=None
        for h,r,mat in [(-.31,.84,'Ruby'),(-.19,1,'Rose'),(.19,1,'Ruby'),(.31,.84,'Rose')]:
            b=[m.point((X+x*r,Y+h,Z+3.72+z*r)) for x,z in outline]
            if a:m.bridge(a,b,mat)
            else:m.face(b,'Ruby')
            a=b
        m.face(a,'Ruby')
    else:
        a=None
        for z,r,mat in [(2.703,.722,'Gold'),(2.82,.74,'Gold'),(2.88,.665,'Edge'),(3.35,.588,'Gold'),
                        (3.65,.23,'Gold'),(3.73,.14,'Edge'),(4.09,.165,'Gold'),(4.18,.52,'Gold'),(4.43,.57,'Carbon'),(4.50,.525,'Gold')]:
            b=[m.point((X+x*r,Y+y*r*.62,Z+z)) for x,y in contour(2 if hi else 1,.5)]
            if a:m.bridge(a,b,mat)
            else:m.face(b,'Gold')
            a=b
        m.face(a,'Boot')
        for s in (-1,1):ring(m,(X+s*.737,Y,Z+3.105),.306,.32,.073,False,hi)
    return m
def build(hi):
    name='Pro' if hi else 'Rink'
    col=collection(name)
    for part,obj in [('Body',body(hi)),('Track',track()),('Mount',mount(hi))]+[(p,charm(p,hi)) for p in ['Puck','Heart','Cup']]:
        obj.finish(name+part,col)
    for i in range(4):
        link=Mesh()
        ring(link,(X,Y,Z+.6*i+.3),.20,.38,.062,i%2,hi)
        link.finish(name+'Link'+str(i+1),col)
    bpy.ops.object.select_all(action='DESELECT')
    for ob in col.objects:ob.select_set(True)
    print(name,[(ob.name,sum(len(p.vertices)-2 for p in ob.data.polygons)) for ob in col.objects])
    bpy.ops.export_scene.gltf(filepath=str(MESH/(name.lower()+'.glb')),export_format='GLB',use_selection=True,
                              export_yup=True,export_animations=False,export_cameras=False,export_lights=False)
    # Blender exports MixRGB multipliers inconsistently. Keep one shared texture and
    # express artist colours in linear glTF material factors for both renderers.
    import json
    dst=MESH/(name.lower()+'.glb')
    raw=dst.read_bytes()
    end=20+struct.unpack_from('<I',raw,12)[0]
    doc=json.loads(raw[20:end])
    for m in doc['materials']:
        pbr=m['pbrMetallicRoughness']
        pbr['baseColorFactor']=list(materials[m['name']].diffuse_color)
        pbr['baseColorTexture']={'index':0}
    doc['textures']=doc['textures'][:1]
    js=json.dumps(doc,separators=(',',':')).encode()
    js+=b' '*(-len(js)%4)
    dst.write_bytes(struct.pack('<4sIII4s',b'glTF',2,len(raw)-end+20+len(js),len(js),b'JSON')+js+raw[end:])
    return col
pro=build(True)
rink=build(False)
rink.hide_viewport=rink.hide_render=True
# Editable presentation pose. Game simulation consumes the neutral space exported above.
from mathutils import Matrix
root=Vector(blender((X,Y,Z)))
eye=Vector(blender((8.91,5.25,10.36)))
for ob in pro.objects:
    if ob.name in ('ProBody','ProTrack'):continue
    twist=pi/2 if ob.name in ('ProHeart','ProPuck','ProCup') else 0
    q=Matrix.Rotation(pi/2,4,'Z') if ob.name=='ProMount' else Matrix.Rotation(2.45,4,'Z')@Matrix.Rotation(-.18,4,'X')@Matrix.Rotation(twist,4,'Y')
    ob.matrix_world=Matrix.Translation(eye)@q@Matrix.Translation(-root)
markers=collection('Rig · PHL')
for name,pos in [('Balance',shaft(0,8.70,0)),('Main',shaft(0,16.26,0)),('Support',shaft(0,5.21,0)),
                 ('Spin',shaft(0,9.55,0)),('Eye • North',(8.91,5.25,10.36)),('Eye • Altai',(7.20,1.52,4.44))]:
    obj=bpy.data.objects.new(name,None)
    markers.objects.link(obj)
    obj.empty_display_type='SPHERE';obj.empty_display_size=.104
    obj.location=blender(pos)
for obj in pro.objects:
    if obj.name in {'ProHeart','ProCup'}:obj.hide_set(True);obj.hide_render=True
bpy.ops.object.select_all(action='DESELECT')
main=pro.objects['ProBody'];main.select_set(True);bpy.context.view_layer.objects.active=main
center=Vector(blender(shaft(0,9.45,0)))
view=Vector((24,-8,3)).to_track_quat('Z','Y')
# Save neutral, reusable player grips separately from the studio pose.
guide=bpy.data.texts.new('README • NotPulse')
guide.write('''NotPulse / PHL    |    Minecraft 26.3
ProBody > Edit Mode > Vertex Groups > Select
01 Blade      UV and decal
02 Heel       joint with the shaft
03 Shaft      first player dye
04 Tape       second player dye
05 Cap        end stop
ProTrack      optional two-sided StatTrak bezel
ProMount      eyelet, followed by ProLink1 through ProLink4
ProPuck / ProHeart / ProCup   one active pendant
Rig · PHL     reference points in Blender space
Rink          alternate mesh for other players and inventory

Use Material Preview for the embedded pixel atlas. F12 renders the studio.
The game animates each part in Java. See STICK.md for export coordinates.
''')
for area in bpy.context.screen.areas:
    if area.type=='VIEW_3D':
        space=area.spaces.active
        space.region_3d.view_location=center
        space.region_3d.view_rotation=view
        space.region_3d.view_distance=21
        space.region_3d.view_perspective='ORTHO'
        space.overlay.show_overlays=False
        space.shading.type='SOLID';space.shading.color_type='MATERIAL'
        space.shading.show_cavity=True
scene.world=bpy.data.worlds.new("Rink light");scene.world.color=(.075,.095,.135)
studio=collection('Studio')
def light(name,delta,color,power,size):
    data=bpy.data.lights.new(name,'AREA');data.color=color;data.energy=power;data.shape='DISK';data.size=size
    lamp=bpy.data.objects.new(name,data);studio.objects.link(lamp);lamp.location=center+Vector(delta)
    lamp.rotation_euler=(center-lamp.location).to_track_quat('-Z','Y').to_euler()
light('Ice',(11,5,9),(.9,.98,1),2500,8)
light('Rim',(-3,6,2),(.35,.68,1),2200,7)
light('Fill',(4,-4,-10),(1,.83,.68),1250,9)
cam=bpy.data.objects.new('Hero',bpy.data.cameras.new('Hero'));studio.objects.link(cam);scene.camera=cam
cam.data.type='ORTHO';cam.data.ortho_scale=25
cam.location=center+Vector((26,-8,3))
from mathutils import Quaternion
cam.rotation_euler=(view@Quaternion((0,0,1),1.81)).to_euler()
scene.render.engine='CYCLES';scene.cycles.samples=6
scene.render.resolution_x=1600;scene.render.resolution_y=900;scene.render.resolution_percentage=100
scene.render.filepath='//North.png'
scene.view_settings.view_transform='AgX'
bpy.context.preferences.filepaths.save_version=0
bpy.ops.wm.save_as_mainfile(filepath=str(BLEND/'NotPulse.blend'))
if '--render-stick' in sys.argv:bpy.ops.render.render(write_still=True)
