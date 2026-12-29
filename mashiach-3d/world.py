"""Jerusalem-stone courtyard at golden hour."""
import numpy as np,bpy
from sdf import *
from bl import *
SUN=np.array([.74,.64,.30]);SUN/=np.linalg.norm(SUN)
rg=np.random.default_rng(11)
def rbox(n=5):
    g=np.linspace(-1,1,n);V=[];T=[]
    for ax in range(3):
        for s in(-1,1):
            u,v=np.meshgrid(g,g);p=np.zeros((n*n,3));p[:,ax]=s;p[:,(ax+1)%3]=u.ravel();p[:,(ax+2)%3]=v.ravel();f=grid_faces(n,n)
            T.append((f if s>0 else f[:,::-1])+len(V)*n*n);V.append(p)
    return np.concatenate(V),np.concatenate(T)
BV,BT=rbox()
def stones(name,items,mat,parent=None,rough=.02,bev=.05):
    """items: (centre, half size, yaw/rotation-about-y)"""
    V,T,C=[],[],[]
    for i,(c,h,rot) in enumerate(items):
        h=np.array(h);b=min(bev,h.min()*.5);p=BV*np.array(h);q=np.clip(p,-(h-b),h-b);d=p-q;l=np.linalg.norm(d,axis=1,keepdims=True)+1e-9;p=q+d/l*np.minimum(l,b);p=p+(np.sin(p*9+rg.uniform(0,6,3))*np.sin(p[:,[1,2,0]]*7+rg.uniform(0,6,3)))*rough
        if rot is not None:
            a,ax=rot;co,s=np.cos(a),np.sin(a);R=np.array([[co,0,s],[0,1,0],[-s,0,co]]) if ax=='y' else np.array([[co,-s,0],[s,co,0],[0,0,1]]);p=p@R.T
        V.append(p+np.array(c));T.append(BT+i*len(BV));C.append(np.broadcast_to(np.array([1,.93+.05*rg.random(),.82+.12*rg.random()])*(.72+.42*rg.random()),p.shape))
    return mesh(name,np.concatenate(V),np.concatenate(T),mat,col=np.concatenate(C),parent=parent)
def stonemat(name,base,rough=.8,haze=0,sc=1):
    m=Mat(name,Roughness=rough,Specular_IOR_Level=.35);a=m.n('ShaderNodeAttribute',attribute_name='Col');b=m.n('ShaderNodeVectorMath',operation='MULTIPLY');m.l(a.outputs['Color'],b.inputs[0]);b.inputs[1].default_value=base
    c=m.mul(b.outputs[0],m.noise(1.3*sc,6,.6),.70,1.22);c=m.mul(c,m.noise(11*sc,4,.65),.80,1.15);m.l(c,m.b.inputs['Base Color']);m.bump([(m.noise(5*sc,8,.65),.45,.10),(m.noise(34*sc,4,.6),.3,.02)]);return m
def hazed(m,k):
    """aerial perspective by camera distance"""
    g=m.n('ShaderNodeCameraData');r=m.n('ShaderNodeMapRange');r.inputs['From Min'].default_value=22;r.inputs['From Max'].default_value=k;r.inputs['To Max'].default_value=.62;m.l(g.outputs['View Distance'],r.inputs['Value'])
    e=m.n('ShaderNodeEmission');e.inputs[0].default_value=(1.0,.47,.17,1);e.inputs[1].default_value=.62;x=m.n('ShaderNodeMixShader');m.l(r.outputs[0],x.inputs[0]);m.l(m.b.outputs[0],x.inputs[1]);m.l(e.outputs[0],x.inputs[2]);m.l(x.outputs[0],m.t.nodes['Material Output'].inputs['Surface']);return m
def leaves(name,P,size,mat,up=.3):
    n=len(P);d=rg.normal(size=(n,3));d[:,2]+=up;d/=np.linalg.norm(d,axis=1,keepdims=True);a=np.cross(d,rg.normal(size=(n,3)));a/=np.linalg.norm(a,axis=1,keepdims=True);L=(size*(.6+.8*rg.random(n)))[:,None];w=L*.20
    V=np.stack([P-d*L,P+a*w,P+d*L,P-a*w],1).reshape(-1,3);c=np.repeat((.55+.9*rg.random(n))[:,None]*np.array([1,1,1]),4,0);return mesh(name,V,np.arange(4*n).reshape(-1,4),mat,smooth=False,col=c)
def leafmat(name,col):
    m=Mat(name,Roughness=.5);a=m.n('ShaderNodeAttribute',attribute_name='Col');b=m.n('ShaderNodeVectorMath',operation='MULTIPLY');b.inputs[1].default_value=col;m.l(a.outputs['Color'],b.inputs[0]);m.l(b.outputs[0],m.b.inputs['Base Color'])
    t=m.n('ShaderNodeBsdfTranslucent');s=m.n('ShaderNodeVectorMath',operation='MULTIPLY');s.inputs[1].default_value=(1.7,1.5,.6);m.l(b.outputs[0],s.inputs[0]);m.l(s.outputs[0],t.inputs[0]);x=m.n('ShaderNodeMixShader');x.inputs[0].default_value=.45;m.l(m.b.outputs[0],x.inputs[1]);m.l(t.outputs[0],x.inputs[2]);m.l(x.outputs[0],m.t.nodes['Material Output'].inputs['Surface']);return m
def blob(c,r,n):
    d=rg.normal(size=(n,3));d/=np.linalg.norm(d,axis=1,keepdims=True);return np.array(c)+d*(np.array(r)*(rg.random((n,1))**.4))
def wall(x0,x1,y,z0,z1,arch=None,depth=.45,axis='x'):
    out=[];z=z0
    while z<z1-.1:
        h=.62+.30*rg.random();x=x0-rg.random()*.8
        while x<x1:
            L=.8+1.1*rg.random();cx=x+L/2;cz=z+h/2;ok=True
            if arch:
                for ax,aw,ah in arch:
                    dx=abs(cx-ax)-L*.30
                    if dx<aw and (cz<ah or np.hypot(max(dx,0),cz-ah)<aw):ok=False
            if ok:
                j=rg.random()*.10;out.append(((cx,y+j,cz) if axis=='x' else (y+j,cx,cz),(L/2-.02,depth,h/2-.02) if axis=='x' else (depth,L/2-.02,h/2-.02),None))
            x+=L
        z+=h
    return out
def build():
    S=stonemat('stone',(.60,.43,.265));items=wall(-17,3.6,9.2,0,17,arch=[(-1.6,1.75,3.6),(-9.5,1.5,3.4)])+wall(9.2,16,3.6,0,17,axis='y')
    for ax,aw,ah in((-1.6,1.75,3.6),(-9.5,1.5,3.4)):
        for i in range(11):
            a=np.pi*(i+.5)/11;R=aw+.42;items.append(((ax+np.cos(a)*R,9.05,ah+np.sin(a)*R),(.42,.62,R*np.pi/11/2-.02),(-a,'y')))
        for z in np.arange(.45,ah,.9):
            for s in(-1,1):items.append(((ax+s*(aw+.35),9.05,z),(.42,.60,.43),None))
    items+=wall(3.8,46,10.2,0,1.6)+[((x,10.2,1.75),(.98,.62,.16),None) for x in np.arange(4.6,46,2)]
    stones('walls',items,S.m)
    w=Mat('wood',Base_Color=(.045,.022,.012),Roughness=.6);w.bump([(w.noise(3,6,.6,2.),.4,.05)])
    for ax,aw,ah in((-1.6,1.75,3.6),(-9.5,1.5,3.4)):
        y=10.0 if ax<20 else 12.8
        for i in range(8):
            x=ax-aw+(i+.5)*aw/4;v=BV*np.array([aw/8-.015,.08,3.0])+np.array([x,y,2.9]);mesh('door',v,BT,w.m)
    # paving: worn limestone slabs, slightly glossy
    pv=stonemat('pave',(.56,.42,.28),.34);it=[];y=-26.
    while y<11.5:
        h=1.0+.6*rg.random();x=-20-rg.random()*2
        while x<44:
            L=1.2+1.4*rg.random();it.append(((x+L/2,y+h/2,-.20+rg.normal()*.012),(L/2-.018,h/2-.018,.20),None));x+=L
        y+=h
    stones('paving',it,pv.m,rough=.007,bev=.04);d=Mat('dirt',Base_Color=(.10,.07,.045),Roughness=1.);mesh('ground',np.array([[-60,-60,-.12],[60,-60,-.12],[60,11,-.12],[-60,11,-.12]],F),np.array([[0,1,2,3]]),d.m)
    # valley: hills, houses, cypresses
    hz=hazed(stonemat('hill',(.34,.30,.13),.95,sc=.12),150);n=90;X,Y=np.meshgrid(np.linspace(-70,130,n),np.linspace(12,170,n))
    def hh(X,Y):return -9+.105*(Y-12)+4.5*np.sin(X*.045+1)*ss(20,90,Y)+3*np.sin(X*.021+Y*.05)*ss(20,60,Y)
    Z=hh(X,Y);mesh('hills',np.stack([X,Y,Z],-1).reshape(-1,3),grid_faces(n,n),hz.m,col=np.ones((n*n,3)))
    hs=hazed(stonemat('houses',(.62,.45,.29),.9,sc=.3),150);it=[]
    for _ in range(520):
        x,y=rg.uniform(-30,125),rg.uniform(30,150);s=1+y/90;it.append(((x,y,hh(x,y)+1.2*s),(rg.uniform(1.3,3.2)*s,rg.uniform(1.3,2.6)*s,rg.uniform(1.4,3.4)*s),(rg.uniform(-.4,.4),'z')))
    stones('houses',it,hs.m,rough=0,bev=.05);win=hazed(Mat('win',Base_Color=(.03,.02,.02)),150);V=[]
    for c,h,_ in it:
        for k in range(4):V.append(BV*np.array([.17,.05,.32])*(1+c[1]/90)+np.array([c[0]+rg.uniform(-.7,.7)*h[0],c[1]-h[1]*1.35,c[2]+rg.uniform(-.2,.7)*h[2]]))
    mesh('wins',np.concatenate(V),np.concatenate([BT+i*len(BV) for i in range(len(V))]),win.m)
    cy=hazed(leafmat('cyp',(.045,.065,.022)),160) if False else leafmat('cyp',(.05,.065,.022));P=[]
    for x,y,H in((6.2,17,12),(23.5,16,11),(14.6,30,13),(44,40,16),(36,22,13),(-3,24,14),(35,48,15),(44,52,15),(20,55,14),(58,60,16)):
        k=5500;u=rg.random(k)**.8;a=rg.uniform(0,6.283,k);R=H*.085*np.sin(np.pi*np.clip(u*.93+.07,0,1))**.7*rg.random(k)**.35;P.append(np.stack([x+np.cos(a)*R,y+np.sin(a)*R,hh(x,y)*(y>20)-6*(y<=20)+u*H*1.25],-1))
    leaves('cypress',np.concatenate(P),.24,cy.m,1.2)
    # olive tree, pots
    from body import tube,bez
    bk=stonemat('bark',(.20,.145,.10),.95);ol=leafmat('olive',(.125,.150,.070));base=np.array([-5.4,6.2,0]);tips=[]
    def br(a,b,c,d,r0,r1):
        C=bez([np.array(q,float) for q in(a,b,c,d)],24);mesh('br',tube(C,np.linspace(r0,r1,24)*(1+.12*np.sin(np.arange(24)*1.3)),12,np.array([1.,.2,0])),grid_faces(24,12,True),bk.m,col=np.ones((288,3)),sub=1);return C
    t=br(base,base+[.5,0,1.6],base+[-.5,.1,2.8],base+[.1,0,4.2],.52,.30)
    for i in range(9):
        a=i*2.4;e=t[15+i%8]+np.array([np.cos(a)*(1.7+.5*(i%3)),np.sin(a)*1.5,1.9+.6*(i%4)]);br(t[13+i%9],t[-1]+[0,0,.3],(t[-1]+e)/2+[0,0,.7],e,.17,.04);tips.append(e)
    leaves('olive',np.concatenate([blob(e+np.array([0,0,.2]),(1.35,1.3,1.0),3400) for e in tips]),.17,ol.m)
    pt=stonemat('pot',(.52,.36,.23),.8);gr=leafmat('shrub',(.07,.115,.030));fl=leafmat('flower',(.75,.72,.66))
    for x,y,s in((-3.9,7.6,1.),(2.7,7.9,1.15),(4.9,8.9,.9),(14.6,9.2,1.2),(18.6,9.4,1.),(16.6,9.3,.8),(-12.6,7.4,1.2)):
        q=np.linspace(0,1,18);r=np.interp(q,[0,.05,.75,.86,.88,1],[.45,.5,.74,.76,.86,.86])*s;C=np.stack([0*q+x,0*q+y,q*1.25*s],-1);mesh('pot',tube(C,r,36,np.array([1.,0,0])),grid_faces(18,36,True),pt.m,col=np.ones((18*36,3)))
        leaves('shrub',blob((x,y,1.55*s),(.95*s,.95*s,.55*s),3200),.15,gr.m);leaves('fl',blob((x,y,1.85*s),(.9*s,.9*s,.42*s),420),.085,fl.m)
    # wall lantern
    ir=Mat('iron',Base_Color=(.015,.013,.012),Metallic=.6,Roughness=.5);gl=Mat('lamp',Base_Color=(1.,.7,.35));gl.b.inputs['Emission Color'].default_value=(1,.55,.2,1);gl.b.inputs['Emission Strength'].default_value=5.
    o=np.array([2.9,8.1,7.0]);it=[((0,.35,.75),(.05,.6,.05)),((0,-.2,.5),(.03,.03,.25)),((0,-.2,.28),(.30,.30,.05)),((0,-.2,-.62),(.22,.22,.05))]+[((a*.21,-.2+b*.21,-.17),(.025,.025,.45)) for a in(-1,1) for b in(-1,1)]
    mesh('lantern',np.concatenate([BV*np.array(h)+o+np.array(c) for c,h in it]),np.concatenate([BT+i*len(BV) for i in range(len(it))]),ir.m);mesh('bulb',BV*np.array([.12,.12,.26])+o+np.array([0,-.2,-.2]),BT,gl.m)
    sky();l=bpy.data.lights.new('sun','SUN');l.energy=5.2;l.angle=.03;l.color=(1,.66,.34);s=bpy.data.objects.new('sun',l);bpy.context.scene.collection.objects.link(s)
    from mathutils import Vector
    s.rotation_euler=Vector(tuple(SUN)).to_track_quat('Z','Y').to_euler();return s
def sky():
    w=bpy.data.worlds.new('w');bpy.context.scene.world=w;w.use_nodes=True;t=w.node_tree;N=t.nodes;bg=N['Background'];tc=N.new('ShaderNodeTexCoord')
    def m(op,a,b=None,c=None,vec=False):
        n=N.new('ShaderNodeVectorMath' if vec else 'ShaderNodeMath');n.operation=op
        for i,v in enumerate((a,b,c)):
            if v is None:continue
            if hasattr(v,'links'):t.links.new(v,n.inputs[i])
            else:n.inputs[i].default_value=v
        return n.outputs['Value'] if vec and op=='DOT_PRODUCT' else n.outputs[0]
    d=tc.outputs['Generated'];sp=N.new('ShaderNodeSeparateXYZ');t.links.new(d,sp.inputs[0]);z=sp.outputs[2]
    r=N.new('ShaderNodeValToRGB');e=r.color_ramp;e.elements[0].position=.0;e.elements[0].color=(1.0,.42,.13,1);e.elements[1].position=1;e.elements[1].color=(.10,.17,.34,1)
    for p,c in((.10,(.92,.45,.18,1)),(.26,(.55,.36,.29,1)),(.5,(.20,.25,.38,1))):q=e.elements.new(p);q.color=c
    t.links.new(z,r.inputs[0]);dt=m('MAXIMUM',m('DOT_PRODUCT',d,tuple(SUN),vec=True),0.)
    def add(a,b):return m('ADD',a,b,vec=True)
    def tint(f,c):
        n=N.new('ShaderNodeVectorMath');n.operation='SCALE';n.inputs[0].default_value=c;t.links.new(f,n.inputs['Scale']);return n.outputs[0]
    # clouds stretched along the horizon
    mp=N.new('ShaderNodeMapping');mp.inputs['Scale'].default_value=(1.6,1.6,6.5);t.links.new(d,mp.inputs[0]);no=N.new('ShaderNodeTexNoise');no.inputs['Scale'].default_value=1.7;no.inputs['Detail'].default_value=8;no.inputs['Roughness'].default_value=.58;no.inputs['Distortion'].default_value=.5;t.links.new(mp.outputs[0],no.inputs['Vector'])
    cr=N.new('ShaderNodeMapRange');cr.interpolation_type='SMOOTHSTEP';cr.inputs['From Min'].default_value=.50;cr.inputs['From Max'].default_value=.68;t.links.new(no.outputs[0],cr.inputs['Value']);cl=m('MULTIPLY',cr.outputs[0],m('MINIMUM',m('MULTIPLY',m('MAXIMUM',z,0.),9.),.85))
    c2=add(tint(m('ADD',m('MULTIPLY',m('POWER',dt,5.),1.5),.40),(1.,.60,.36)),(0,0,0));mx=N.new('ShaderNodeMix');mx.data_type='RGBA';t.links.new(cl,mx.inputs[0]);t.links.new(r.outputs[0],mx.inputs[6]);t.links.new(c2,mx.inputs[7])
    g=add(add(tint(m('MULTIPLY',m('POWER',dt,10.),.50),(1.,.46,.13)),tint(m('MULTIPLY',m('POWER',dt,110.),1.6),(1.,.62,.25))),tint(m('MULTIPLY',m('POWER',dt,2600.),38.),(1.,.86,.62)));t.links.new(add(mx.outputs[2],g),bg.inputs[0]);bg.inputs[1].default_value=1.
