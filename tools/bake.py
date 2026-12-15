"""Bake indexed animation data and inventory renders from the Meshy source GLB.
Run in project root. Requires numpy, Pillow, moderngl and Node meshoptimizer.
"""
import io,json,struct,subprocess,os
from pathlib import Path
import numpy as np
from PIL import Image
import moderngl

asset = Path('src/main/resources/assets/phongloisi')
for d in ('models','textures/entity','textures/item'):
    (asset/d).mkdir(exist_ok=True,parents=True)
s=Path('art/meshy-154197b2.glb').read_bytes()
n=struct.unpack_from('<I',s,12)[0]
g=json.loads(s[20:20+n])
def view(i):
    v=g['bufferViews'][i]
    offset=28+n+v.get('byteOffset',0)
    return s[offset:offset+v['byteLength']]
def arr(i,width,dtype='<f4'):
    a=g['accessors'][i]
    return np.frombuffer(view(a['bufferView']),dtype).reshape(-1,width)
p,uv,norm,idx=arr(0,3),arr(1,2),arr(2,3),arr(3,3,'<u4')
base=Image.open(io.BytesIO(view(g['images'][0]['bufferView']))).convert('RGB')
base=base.resize((4096,4096),Image.Resampling.LANCZOS)
base.save(asset/'textures/entity/wings.png',compress_level=3)
js="""
const fs=require("fs");
const {MeshoptSimplifier:S}=require("meshoptimizer");
S.ready.then(()=>{
 const b=fs.readFileSync(0), count=b.readUInt32LE();
 const p=new Float32Array(b.buffer,b.byteOffset+4,count*3);
 const a=new Float32Array(b.buffer,b.byteOffset+4+count*12,count*5);
 const i=new Uint32Array(b.buffer,b.byteOffset+4+count*32,(b.length-4-count*32)/4);
 const [lod]=S.simplifyWithAttributes(i,p,3,a,5,[.2,.2,.02,.02,.02],null,4200*3,.05,["Prune"]);
 process.stdout.write(Buffer.from(lod.buffer,lod.byteOffset,lod.byteLength));
});
"""
buf=struct.pack('<I',len(p))+p.tobytes()+np.c_[uv,norm].tobytes()+idx.tobytes()
far=np.frombuffer(subprocess.check_output(['node','-e',js],input=buf),'<u4').reshape(-1,3)
for name,tri in [('near',idx),('far',far)]:
    use,ids=np.unique(tri.ravel(),return_inverse=True)
    print(name,len(use),len(tri))
    with (asset/('models/'+name+'.bin')).open('wb') as out:
        out.write(struct.pack('>ii',len(use),len(ids)))
        out.write(np.c_[p,uv,norm][use].astype('>f4').tobytes())
        out.write(ids.astype('>u2').tobytes())

# Orthographic GL renders of the mesh for the item sprite and inspection.
c=moderngl.create_standalone_context()
prog=c.program(vertex_shader="""#version 330
in vec3 pos, normal;
in vec2 uv;
out vec2 tex;
out float light;
uniform vec3 view;
void main() {
    tex=uv;
    light=.83+.25*max(0.,dot(normal,normalize(vec3(-.35,.65,view.z))));
    gl_Position=vec4(pos.x*view.x,-pos.y*view.y,-pos.z*view.z,1);
}""",fragment_shader="""#version 330
in vec2 tex;
in float light;
uniform sampler2D img;
out vec4 frag;
void main(){frag=vec4(texture(img,tex).rgb*light,1.);}
""")
t=c.texture(base.size,3,base.tobytes());t.build_mipmaps();t.use()
vao=c.vertex_array(prog,[(c.buffer(np.c_[p,uv,norm].tobytes()),'3f 2f 3f','pos','uv','normal')],c.buffer(idx.tobytes()))
c.enable(moderngl.DEPTH_TEST)
for name,size,v in [('front',(1300,650),(1.94,3.88,1)),('back',(1300,650),(-1.94,3.88,-1)),('icon',(256,256),(1.99,2.85,1))]:
    f=c.simple_framebuffer(size,components=4);f.use();f.clear(0,0,0,0)
    prog['view'].value=v;vao.render()
    render=Image.frombytes('RGBA',size,f.read(components=4))
    if name=='icon':
        render.save(asset/'icon.png')
        render.resize((64,64),Image.Resampling.LANCZOS).save(asset/'textures/item/phong_loi_si.png')
    else: render.save('art/'+name+'.png')
