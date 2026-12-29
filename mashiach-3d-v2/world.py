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
BV,BT=rbox();SV,ST=rbox(9)
def lump(p,ph,k):
    o=0;f=1.;a=1.
    for i in range(4):o=o+a*np.sin(p[:,0]*k*f+ph[i]+1.7*np.sin(p[:,1]*k*f*.8+ph[i+1]))*np.sin(p[:,2]*k*f*1.1+ph[i+2]+1.3*np.sin(p[:,0]*k*f*.7+ph[i]));f*=1.93;a*=.58
    return o
def stones(name,items,mat,parent=None,rough=.02,bev=.05):
    """items: (centre, half size, yaw/rotation-about-y)"""
    V,T,C=[],[],[]
    for i,(c,h,rot) in enumerate(items):
        h=np.array(h);fine=rough>0;bv,bt=(SV,ST) if fine else (BV,BT);g=np.sign(bv)*np.abs(bv)**(.72 if fine else 1.);p=g*h;b=min(bev*(.7+.8*rg.random()),h.min()*.5);q=np.clip(p,-(h-b),h-b);d=p-q;l=np.linalg.norm(d,axis=1,keepdims=True)+1e-9;p=q+d/l*np.minimum(l,b)
        if fine:
            ph=rg.uniform(0,6.28,8);n=lump(p,ph,2.6)[:,None];nn=p/h;edge=np.sort(np.abs(nn),axis=1)[:,1:2];p=p+d/l*0+nn/np.linalg.norm(nn,axis=1,keepdims=True)*(n*rough-np.maximum(0,n-.25)*rough*2.6*np.clip((edge-.72)/.28,0,1))
            p=p@(np.eye(3)+np.array([[0,0,1],[0,0,0],[-1,0,0]])*rg.normal()*.006)
        if rot is not None:
            a,ax=rot;co,s=np.cos(a),np.sin(a);R=np.array([[co,0,s],[0,1,0],[-s,0,co]]) if ax=='y' else np.array([[co,-s,0],[s,co,0],[0,0,1]]);p=p@R.T
        V.append(p+np.array(c));T.append(bt+i*len(bv));w=rg.random();C.append(np.broadcast_to(np.array([1,.90+.09*w,.74+.22*w])*(.78+.34*rg.random()),p.shape))
    return mesh(name,np.concatenate(V),np.concatenate(T),mat,col=np.concatenate(C),parent=parent)
def stonemat(name,base,rough=.8,haze=0,sc=1,pit=1.):
    m=Mat(name,Specular_IOR_Level=.4);a=m.n('ShaderNodeAttribute',attribute_name='Col');b=m.n('ShaderNodeVectorMath',operation='MULTIPLY');m.l(a.outputs['Color'],b.inputs[0]);b.inputs[1].default_value=base
    def rng(sock,a0,a1,lo,hi):
        r=m.n('ShaderNodeMapRange');r.inputs['From Min'].default_value=a0;r.inputs['From Max'].default_value=a1;r.inputs['To Min'].default_value=lo;r.inputs['To Max'].default_value=hi;m.l(sock,r.inputs['Value']);return r.outputs[0]
    def mixc(c,fac,col):
        x=m.n('ShaderNodeMix',data_type='RGBA');m.l(fac,x.inputs[0]);m.l(c,x.inputs[6]);x.inputs[7].default_value=(*col,1);return x.outputs[2]
    n1=m.noise(.55*sc,6,.62,.6);n2=m.noise(4.2*sc,8,.68,.3);n3=m.noise(26*sc,5,.7);c=m.mul(b.outputs[0],n1,.62,1.30);c=m.mul(c,n2,.68,1.26);c=m.mul(c,n3,.86,1.12)
    c=mixc(c,rng(m.noise(1.1*sc,7,.7,1.2),.55,.72,0,.45),tuple(np.array(base)*np.array([.95,.70,.46])))                     # iron stains
    c=mixc(c,rng(m.noise(1.9*sc,8,.72,.4),.58,.76,0,.40*pit),tuple(np.array(base)*np.array([.36,.36,.36])))                  # soot and lichen
    v=m.n('ShaderNodeTexVoronoi',i_Scale=7.5*sc);w=m.n('ShaderNodeVectorMath',operation='ADD');nn=m.n('ShaderNodeTexNoise',i_Scale=3*sc);m.l(m.obj(),nn.inputs['Vector']);m.l(m.obj(),w.inputs[0]);m.l(nn.outputs['Color'],w.inputs[1]);m.l(w.outputs[0],v.inputs['Vector']);hole=rng(v.outputs['Distance'],.05,.30,0,1);c=mixc(c,rng(v.outputs['Distance'],.04,.22,.55*pit,0),tuple(np.array(base)*.30))
    m.l(c,m.b.inputs['Base Color']);m.l(rng(n2,.3,.7,rough+.14,rough-.12),m.b.inputs['Roughness']);m.bump([(n2,.55*(.45+.55*pit),.085),(hole,.50*pit,.05),(n3,.42,.018)]);return m
def hazed(m,k):
    """aerial perspective by camera distance"""
    g=m.n('ShaderNodeCameraData');r=m.n('ShaderNodeMapRange');r.inputs['From Min'].default_value=22;r.inputs['From Max'].default_value=k;r.inputs['To Max'].default_value=.55;m.l(g.outputs['View Distance'],r.inputs['Value'])
    e=m.n('ShaderNodeEmission');e.inputs[0].default_value=(.95,.56,.30,1);e.inputs[1].default_value=.60;x=m.n('ShaderNodeMixShader');m.l(r.outputs[0],x.inputs[0]);m.l(m.b.outputs[0],x.inputs[1]);m.l(e.outputs[0],x.inputs[2]);m.l(x.outputs[0],m.t.nodes['Material Output'].inputs['Surface']);return m
def leaves(name,P,size,mat,up=.3):
    n=len(P);d=rg.normal(size=(n,3));d[:,2]+=up;d/=np.linalg.norm(d,axis=1,keepdims=True);a=np.cross(d,rg.normal(size=(n,3)));a/=np.linalg.norm(a,axis=1,keepdims=True);L=(size*(.6+.8*rg.random(n)))[:,None];w=L*.20
    V=np.stack([P-d*L,P+a*w,P+d*L,P-a*w],1).reshape(-1,3);c=np.repeat((.55+.9*rg.random(n))[:,None]*np.array([1,1,1]),4,0);return mesh(name,V,np.arange(4*n).reshape(-1,4),mat,smooth=False,col=c)
def leafmat(name,col):
    m=Mat(name,Roughness=.5);a=m.n('ShaderNodeAttribute',attribute_name='Col');b=m.n('ShaderNodeVectorMath',operation='MULTIPLY');b.inputs[1].default_value=col;m.l(a.outputs['Color'],b.inputs[0]);m.l(b.outputs[0],m.b.inputs['Base Color'])
    t=m.n('ShaderNodeBsdfTranslucent');s=m.n('ShaderNodeVectorMath',operation='MULTIPLY');s.inputs[1].default_value=(1.7,1.5,.6);m.l(b.outputs[0],s.inputs[0]);m.l(s.outputs[0],t.inputs[0]);x=m.n('ShaderNodeMixShader');x.inputs[0].default_value=.45;m.l(m.b.outputs[0],x.inputs[1]);m.l(t.outputs[0],x.inputs[2]);m.l(x.outputs[0],m.t.nodes['Material Output'].inputs['Surface']);return m
def hazed_leaf(name,col):
    m=Mat(name,Roughness=.7);a=m.n('ShaderNodeAttribute',attribute_name='Col');b=m.n('ShaderNodeVectorMath',operation='MULTIPLY');b.inputs[1].default_value=col;m.l(a.outputs['Color'],b.inputs[0]);m.l(b.outputs[0],m.b.inputs['Base Color']);return hazed(m,150)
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
    S=stonemat('stone',(.66,.53,.38));items=wall(-17,3.6,9.2,0,17,arch=[(-1.6,1.75,3.6),(-9.5,1.5,3.4)])+wall(9.2,16,3.6,0,17,axis='y')
    for ax,aw,ah in((-1.6,1.75,3.6),(-9.5,1.5,3.4)):
        for i in range(11):
            a=np.pi*(i+.5)/11;R=aw+.42;items.append(((ax+np.cos(a)*R,9.05,ah+np.sin(a)*R),(.42,.62,R*np.pi/11/2-.02),(-a,'y')))
        for z in np.arange(.45,ah,.9):
            for s in(-1,1):items.append(((ax+s*(aw+.35),9.05,z),(.42,.60,.43),None))
    items+=wall(3.8,46,10.2,0,1.6)+[((x,10.2,1.75),(.98,.62,.16),None) for x in np.arange(4.6,46,2)]
    stones('walls',items,S.m,rough=.030,bev=.07)
    mt=stonemat('mortar',(.40,.31,.22),.95,sc=2.);q=lambda a,b,c,d:np.array([a,b,c,d],float);F4=np.array([[0,1,2,3]])
    def backing(x0,x1,y,z1,arch=()):      # lime mortar behind the joints, open under the arches
        n=int((x1-x0)/.16);m_=int(z1/.16);X,Z=np.meshgrid(np.linspace(x0,x1,n),np.linspace(0,z1,m_));f=grid_faces(m_,n);c=np.stack([X,Z],-1).reshape(-1,2)[f].mean(1);ok=np.ones(len(f),bool)
        for ax,aw,ah in arch:dx=np.abs(c[:,0]-ax);ok&=~(((dx<aw+.05)&(c[:,1]<ah))|(np.hypot(dx,c[:,1]-ah)<aw+.05))
        V=np.stack([X,0*X+y,Z],-1).reshape(-1,3);mesh('mortar',V,f[ok],mt.m,col=np.ones((len(V),3)))
    backing(-17,3.7,8.90,16,((-1.6,1.75,3.6),(-9.5,1.5,3.4)));backing(3.9,46,9.92,1.5)
    V=np.stack(np.meshgrid(np.linspace(9.3,16,40),np.linspace(0,16,90)),-1).reshape(-1,2);mesh('mortar',np.stack([0*V[:,0]+3.86,V[:,0],V[:,1]],-1),grid_faces(90,40),mt.m,col=np.ones((len(V),3)))
    w=Mat('wood',Base_Color=(.045,.022,.012),Roughness=.6);w.bump([(w.noise(3,6,.6,2.),.4,.05)])
    for ax,aw,ah in((-1.6,1.75,3.6),(-9.5,1.5,3.4)):
        y=10.0 if ax<20 else 12.8
        for i in range(8):
            x=ax-aw+(i+.5)*aw/4;v=BV*np.array([aw/8-.015,.08,3.0])+np.array([x,y,2.9]);mesh('door',v,BT,w.m)
    # paving: worn limestone slabs, slightly glossy
    pv=stonemat('pave',(.60,.49,.36),.40,pit=.45);it=[];y=-26.
    while y<11.5:
        h=1.0+.6*rg.random();x=-20-rg.random()*2
        while x<44:
            L=1.2+1.4*rg.random();it.append(((x+L/2,y+h/2,-.20+rg.normal()*.012),(L/2-.018,h/2-.018,.20),None));x+=L
        y+=h
    stones('paving',it,pv.m,rough=.012,bev=.035);d=Mat('dirt',Base_Color=(.20,.15,.10),Roughness=1.);mesh('ground',np.array([[-60,-60,-.055],[60,-60,-.055],[60,11,-.055],[-60,11,-.055]],F),np.array([[0,1,2,3]]),d.m)
    # valley: hills, houses, cypresses
    hz=hazed(stonemat('hill',(.34,.30,.13),.95,sc=.12),150);n=90;X,Y=np.meshgrid(np.linspace(-70,130,n),np.linspace(12,170,n))
    def hh(X,Y):return -9+.105*(Y-12)+4.5*np.sin(X*.045+1)*ss(20,90,Y)+3*np.sin(X*.021+Y*.05)*ss(20,60,Y)
    Z=hh(X,Y);mesh('hills',np.stack([X,Y,Z],-1).reshape(-1,3),grid_faces(n,n),hz.m,col=np.ones((n*n,3)))
    hs=hazed(stonemat('houses',(.62,.45,.29),.9,sc=.3),150);it=[]
    for _ in range(520):
        x,y=rg.uniform(-30,125),rg.uniform(30,150);s=1+y/90;it.append(((x,y,hh(x,y)+1.2*s),(rg.uniform(1.3,3.2)*s,rg.uniform(1.3,2.6)*s,rg.uniform(1.4,3.4)*s),(rg.uniform(-.4,.4),'z')))
    hs_t=[];th=np.linspace(0,np.pi/2,9)
    for (x,y,z),h,_ in it[::7]:
        R0=min(h[0],h[1])*.62;C=np.stack([0*th+x,0*th+y,z+h[2]+np.sin(th)*R0],-1)
        from body import tube
        C[:,2]+=np.linspace(0,1e-3,9);mesh('dome',tube(C,np.maximum(np.cos(th)*R0,.01),20,np.array([1.,0,0])),grid_faces(9,20,True),hs.m,col=np.ones((180,3))*.95)
    for i in range(70):                       # old city wall with battlements along a ridge
        x=-26+i*2.3;y=62+6*np.sin(i*.13);z=hh(x,y);it.append(((x,y,z+3.),(1.2,.9,4.2),None));it.append(((x-.55,y,z+7.7),(.42,.8,.55),None))
        if i%11==0:it.append(((x,y-1,z+4.6),(2.2,2.2,6.),None))
    for _ in range(330):
        x,y=rg.uniform(-30,120),rg.uniform(20,120);hs_t.append((x,y,hh(x,y)+1.,rg.uniform(.9,2.0)*(1+y/120)))
    tr=hazed_leaf('tree',(.060,.075,.030));leaves('trees',np.concatenate([blob((x,y,z+r_*.6),(r_*1.15,r_*1.15,r_*.95),420) for x,y,z,r_ in hs_t]),.42,tr.m,.6)
    stones('houses',it,hs.m,rough=0,bev=.05);win=hazed(Mat('win',Base_Color=(.03,.02,.02)),150);V=[]
    for c,h,_ in it[:520]:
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
    for p,c in((.08,(.95,.52,.24,1)),(.20,(.62,.45,.36,1)),(.36,(.30,.35,.45,1)),(.6,(.14,.22,.38,1))):q=e.elements.new(p);q.color=c
    t.links.new(z,r.inputs[0]);dt=m('MAXIMUM',m('DOT_PRODUCT',d,tuple(SUN),vec=True),0.)
    def add(a,b):return m('ADD',a,b,vec=True)
    def tint(f,c):
        n=N.new('ShaderNodeVectorMath');n.operation='SCALE';n.inputs[0].default_value=c;t.links.new(f,n.inputs['Scale']);return n.outputs[0]
    # clouds stretched along the horizon
    def fbm(off):
        mp=N.new('ShaderNodeMapping');mp.inputs['Scale'].default_value=(1.5,1.5,4.6);mp.inputs['Location'].default_value=tuple(off);t.links.new(d,mp.inputs[0]);no=N.new('ShaderNodeTexNoise')
        for k_,v_ in (('Scale',2.3),('Detail',11.),('Roughness',.57),('Distortion',.35)):no.inputs[k_].default_value=v_
        t.links.new(mp.outputs[0],no.inputs['Vector']);return no.outputs[0]
    def rg_(x,a0,a1):
        cr=N.new('ShaderNodeMapRange');cr.interpolation_type='SMOOTHSTEP';cr.inputs['From Min'].default_value=a0;cr.inputs['From Max'].default_value=a1;t.links.new(x,cr.inputs['Value']);return cr.outputs[0]
    n0=fbm((0,0,0));n1=fbm(tuple(SUN*np.array([.10,.10,.42])));cl=m('MULTIPLY',rg_(n0,.47,.60),m('MINIMUM',m('MULTIPLY',m('MAXIMUM',z,0.),8.),.93));lit=rg_(m('SUBTRACT',n0,n1),-.07,.10)
    c2=add(tint(m('MULTIPLY',lit,m('ADD',m('MULTIPLY',m('POWER',dt,4.),2.4),.75)),(1.,.63,.36)),(.23,.165,.165));mx=N.new('ShaderNodeMix');mx.data_type='RGBA';t.links.new(cl,mx.inputs[0]);t.links.new(r.outputs[0],mx.inputs[6]);t.links.new(c2,mx.inputs[7])
    g=add(add(tint(m('MULTIPLY',m('POWER',dt,10.),.50),(1.,.46,.13)),tint(m('MULTIPLY',m('POWER',dt,110.),1.6),(1.,.62,.25))),tint(m('MULTIPLY',m('POWER',dt,2600.),38.),(1.,.86,.62)));t.links.new(add(mx.outputs[2],g),bg.inputs[0]);bg.inputs[1].default_value=1.
    # the sky lights the scene more softly than it looks, for deeper shadows
    lp=N.new('ShaderNodeLightPath');b2=N.new('ShaderNodeBackground');b2.name='Ambient';t.links.new(add(mx.outputs[2],g),b2.inputs[0]);x=N.new('ShaderNodeMixShader');t.links.new(lp.outputs['Is Camera Ray'],x.inputs[0]);t.links.new(b2.outputs[0],x.inputs[1]);t.links.new(bg.outputs[0],x.inputs[2]);t.links.new(x.outputs[0],N['World Output'].inputs['Surface'])
