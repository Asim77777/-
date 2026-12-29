"""Blender helpers: fast mesh / strand updates and materials."""
import bpy,numpy as np
def mesh(name,v,f,mat=None,smooth=True,col=None,parent=None,quad=False,sub=0):
    me=bpy.data.meshes.new(name);k=f.shape[1];me.vertices.add(len(v));me.loops.add(f.size);me.polygons.add(len(f))
    me.vertices.foreach_set('co',np.asarray(v,np.float32).ravel());me.loops.foreach_set('vertex_index',f.astype(np.int32).ravel())
    me.polygons.foreach_set('loop_start',np.arange(0,f.size,k,dtype=np.int32))
    me.update(calc_edges=True)
    if smooth:me.shade_smooth()
    if col is not None:
        a=me.color_attributes.new('Col','FLOAT_COLOR','POINT');a.data.foreach_set('color',rgba(col).ravel())
    o=bpy.data.objects.new(name,me);bpy.context.scene.collection.objects.link(o)
    if mat:me.materials.append(mat)
    if parent:o.parent=parent
    if sub:
        m=o.modifiers.new('s','SUBSURF');m.levels=0;m.render_levels=sub
    return o
def rgba(c):
    c=np.asarray(c,np.float32)
    if c.shape[-1]==4:return c
    return np.concatenate([c,np.zeros((*c.shape[:-1],1),np.float32)],-1)
def move(o,v,col=None):
    me=o.data;me.vertices.foreach_set('co',np.asarray(v,np.float32).ravel())
    if col is not None:me.color_attributes['Col'].data.foreach_set('color',rgba(col).ravel())
    me.update();me.update_tag()
def strands(name,P,rad,mat,parent=None,taper=.25):
    """P: (n strands, k points, 3)"""
    n,k,_=P.shape;c=bpy.data.hair_curves.new(name);c.add_curves([k]*n);c.position_data.foreach_set('vector',P.astype(np.float32).ravel())
    a=c.attributes.get('radius') or c.attributes.new('radius','FLOAT','POINT')
    r=np.broadcast_to(np.asarray(rad,np.float32).reshape(-1,1),(n,k))*(1-(1-taper)*np.linspace(0,1,k)**1.6);a.data.foreach_set('value',r.astype(np.float32).ravel())
    o=bpy.data.objects.new(name,c);bpy.context.scene.collection.objects.link(o);c.materials.append(mat)
    if parent:o.parent=parent
    return o
def move_strands(o,P):o.data.position_data.foreach_set('vector',P.astype(np.float32).ravel());o.data.update_tag()
def empty(name,loc=(0,0,0),parent=None):
    o=bpy.data.objects.new(name,None);bpy.context.scene.collection.objects.link(o);o.location=loc
    if parent:o.parent=parent
    return o
def grid_faces(n,m,wrap=False):
    i,j=np.meshgrid(np.arange(n-1),np.arange(m if wrap else m-1),indexing='ij');j2=(j+1)%m
    return np.stack([i*m+j,i*m+j2,(i+1)*m+j2,(i+1)*m+j],-1).reshape(-1,4)
class Mat:
    def __init__(s,name,**kw):
        import warnings;warnings.simplefilter('ignore')
        s.m=bpy.data.materials.new(name);s.m.use_nodes=True;s.t=s.m.node_tree;s.b=s.t.nodes['Principled BSDF']
        for k,v in kw.items():s.set(k,v)
    def set(s,k,v):
        k=k.replace('_',' ');s.b.inputs[k].default_value=(*v,1) if isinstance(v,tuple) and len(v)==3 and 'Radius' not in k else v
    def n(s,typ,**kw):
        n=s.t.nodes.new(typ)
        for k,v in kw.items():
            if k.startswith('i_'):n.inputs[k[2:].replace('_',' ')].default_value=v
            else:setattr(n,k,v)
        return n
    def l(s,a,b):s.t.links.new(a,b)
    def mul(s,colsock,facsock,lo,hi):
        r=s.n('ShaderNodeMapRange');r.inputs['To Min'].default_value=lo;r.inputs['To Max'].default_value=hi;s.l(facsock,r.inputs['Value'])
        x=s.n('ShaderNodeVectorMath',operation='SCALE');s.l(colsock,x.inputs[0]);s.l(r.outputs[0],x.inputs['Scale']);return x.outputs[0]
    def bump(s,layers):
        """layers: list of (texture output socket, strength, distance)"""
        prev=None
        for sock,st,d in layers:
            b=s.n('ShaderNodeBump',i_Strength=st,i_Distance=d);s.l(sock,b.inputs['Height'])
            if prev:s.l(prev,b.inputs['Normal'])
            prev=b.outputs[0]
        s.l(prev,s.b.inputs['Normal'])
    def obj(s):
        if not hasattr(s,'_c'):s._c=s.n('ShaderNodeTexCoord').outputs['Object']
        return s._c
    def noise(s,scale,detail=4,rough=.55,dist=0,vec=None):
        n=s.n('ShaderNodeTexNoise',i_Scale=scale,i_Detail=detail,i_Roughness=rough,i_Distortion=dist);s.l(vec or s.obj(),n.inputs['Vector']);return n.outputs[0]
