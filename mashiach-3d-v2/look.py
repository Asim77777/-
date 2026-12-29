import sys,bpy,math,time,numpy as np
sys.path.insert(0,'.');from bl import *;import head as H
def scene(w,h,smp):
    bpy.ops.wm.read_factory_settings(use_empty=True);s=bpy.context.scene;s.render.engine='CYCLES';c=s.cycles;c.samples=smp;c.use_adaptive_sampling=False;c.use_denoising=True;c.denoiser='OPENIMAGEDENOISE';c.denoising_prefilter='ACCURATE';c.denoising_quality='HIGH';c.max_bounces=5;c.diffuse_bounces=2;c.glossy_bounces=2;c.transmission_bounces=4;c.transparent_max_bounces=4;c.caustics_reflective=c.caustics_refractive=False
    s.render.resolution_x=w;s.render.resolution_y=h;s.render.use_persistent_data=True;s.view_settings.view_transform='AgX';s.view_settings.look='AgX - Medium High Contrast';return s
def light(loc,to,e,size,col):
    l=bpy.data.lights.new('l','AREA');l.energy=e;l.size=size;l.color=col;o=bpy.data.objects.new('l',l);bpy.context.scene.collection.objects.link(o);o.location=loc;aim(o,to);return o
def aim(o,to):
    from mathutils import Vector
    o.rotation_euler=(Vector(to)-Vector(o.location)).to_track_quat('-Z','Y').to_euler()
if __name__=='__main__':
    out,mode=sys.argv[1:3];sc=float(sys.argv[4]) if len(sys.argv)>4 else 1;s=scene(int(1400*sc),int(900*sc),int(sys.argv[3]) if len(sys.argv)>3 else 24)
    w=bpy.data.worlds.new('w');s.world=w;w.use_nodes=True;w.node_tree.nodes['Background'].inputs[0].default_value=(.20,.17,.20,1);w.node_tree.nodes['Background'].inputs[1].default_value=.7
    ST=dict(neutral=dict(),awe=dict(open=1.3,raise_=1,mo=.45,ms=.25,look=(.6,.1),pool=.8,sad=.4,flush=.4),cry=dict(open=.0,joy=1,mo=.8,ms=1,sad=1,raise_=.3,pool=.3,stream=1,flush=1))
    for k,x,rz in(('N',-1.35,.42),('E',1.35,-.30)):
        r=empty(k,(x,0,0));r.rotation_euler=(0,0,rz);h=H.Head(k,r);h.pose({**H.NEUTRAL,**ST[mode]})
    light((-3.5,-5,3),(0,0,0),420,3,(1,.86,.72));light((4,3,3),(0,0,.2),900,2,(1,.72,.42));light((3,-6,-1),(0,0,0),90,4,(.7,.8,1))
    c=bpy.data.cameras.new('c');c.lens=85;o=bpy.data.objects.new('c',c);s.collection.objects.link(o);o.location=(0,-12.2,.1);aim(o,(0,0,-.12));s.camera=o
    s.render.filepath=out;t=time.time();bpy.ops.render.render(write_still=True);print('render',time.time()-t)
