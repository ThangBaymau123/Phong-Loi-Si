"""Bake the Meshy fracture into independently animated fragments. NumPy and SciPy."""
import json,struct
from pathlib import Path
import numpy as np
from scipy.sparse import coo_matrix,csgraph

s=Path('art/meshy-10890f75.glb').read_bytes()
n=struct.unpack_from('<I',s,12)[0]
g=json.loads(s[20:20+n])
def arr(i,d):
    v=g['bufferViews'][i]
    return np.frombuffer(s,dtype=d,offset=28+n+v.get('byteOffset',0),count=v['byteLength']//4).reshape(-1,3)
p=arr(1,'<f4')[:,[0,2,1]].copy()
p*=np.array([3.6,1.9,-3.6])
p[:,1]-=p[:,1].min()
t=arr(0,'<u4')
graph=coo_matrix((np.ones(t.size),(t.flatten(),np.roll(t,1,axis=1).flatten())),shape=(len(p),len(p)))
count,group=csgraph.connected_components(graph,False)
a,b,c=p[t].transpose(1,0,2)
normal=np.cross(b-a,c-a)
normal/=np.maximum(1e-10,np.linalg.norm(normal,axis=1,keepdims=True))
# Iridescent facets. Sharp bevels reflect cyan against dark indigo.
light=np.clip(normal@np.array([-.41,.19,.85]),0,1)**2
edge=(1-abs(normal[:,1]))**2
color=np.clip([12,6,40]+light[:,None]*[60,190,212]+edge[:,None]*[88,45,119],0,255).astype('u1')
with open('src/main/resources/assets/phongloisi/models/rift.bin','wb') as f:
    f.write(struct.pack('>H',count))
    for i in range(count):
        faces=group[t[:,0]]==i
        points,ids=np.unique(t[faces].ravel(),return_inverse=True)
        coords=p[points]
        f.write(struct.pack('>HH',len(points),int(faces.sum())))
        f.write(coords.astype('>f4').tobytes())
        f.write(ids.astype('>u2').tobytes())
        f.write(color[faces].tobytes())

# Standalone, colored GLB in Minecraft block units. Bottom center origin.
verts=p[t].reshape(-1,3)
rgba=np.repeat(np.column_stack([color,np.full(len(color),255,dtype='u1')]),3,axis=0)
binary=verts.astype('<f4').tobytes()+rgba.tobytes()
doc={'asset':{'version':'2.0'},'scene':0,'scenes':[{'nodes':[0]}],'nodes':[{'mesh':0,'name':'Phong Loi Si - Rift'}],
     'meshes':[{'primitives':[{'attributes':{'POSITION':0,'COLOR_0':1},'material':0}]}],
     'materials':[{'doubleSided':True,'extensions':{'KHR_materials_unlit':{}}}],'extensionsUsed':['KHR_materials_unlit'],
     'buffers':[{'byteLength':len(binary)}],
     'bufferViews':[{'buffer':0,'byteLength':verts.nbytes},{'buffer':0,'byteOffset':verts.nbytes,'byteLength':rgba.nbytes}],
     'accessors':[{'bufferView':0,'componentType':5126,'type':'VEC3','count':len(verts),'min':verts.min(0).tolist(),'max':verts.max(0).tolist()},
                  {'bufferView':1,'componentType':5121,'type':'VEC4','normalized':True,'count':len(verts)}]}
j=json.dumps(doc).encode()
j+=b' '*(-len(j)%4)
Path('art/Phong-Loi-Rift.glb').write_bytes(struct.pack('<4sIII4s',b'glTF',2,28+len(binary)+len(j),len(j),b'JSON')+j+struct.pack('<I4s',len(binary),b'BIN\x00')+binary)
print(count,'fragments',len(t),'triangles',np.ptp(p,axis=0))
