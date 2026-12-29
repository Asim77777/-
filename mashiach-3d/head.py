"""Stylised 3D caricature heads, sculpted as distance fields and re-posed every frame."""
import numpy as np,bpy
from sdf import *
from bl import *
EYE=np.array([.335,-.655,.1],F);ER=.215
KIND=dict(
 N=dict(skin=(.68,.375,.24),lipc=(.50,.215,.16),brow=(.17,.135,.11),iris=(.050,.024,.010),lipr=.030,mw=.285,bw=.030,lid=.80),
 E=dict(skin=(.60,.325,.195),lipc=(.42,.175,.13),brow=(.13,.10,.085),iris=(.040,.018,.008),lipr=.040,mw=.29,bw=.036,lid=.86),
 M=dict(skin=(.66,.40,.25),lipc=(.5,.2,.15),brow=(.7,.68,.64),iris=(.08,.05,.03),lipr=.04,mw=.25,bw=.045,lid=.9))
NEUTRAL=dict(open=.75,joy=0.,look=(0.,0.),raise_=0.,sad=0.,mo=0.,ms=-.2,pool=0.,stream=0.,flush=0.,t=0.)
def shape(kind,s,mouth=True):
    N=kind!='E';jd=.13*s['mo'];sm=max(0,s['ms']);cr=.07*sm+.03*s['joy'];rz=.05*s['raise_'];sd=s['sad']
    def f(p):
        p=p.astype(F);q=mirror(p);x,y,z=q[...,0],q[...,1],q[...,2]
        if N:
            d=ell(q,(0,.14,.42),(.80,1.0,.90));d=smin(d,ell(q,(0,-.2,-.25),(.73,.74,1.0)),.25)
            d=smin(d,ell(q,(0,-.2,-.74-jd),(.60,.60,.46)),.25);d=smin(d,ell(q,(.42,-.34,-.70-jd*.8),(.22,.28,.28)),.2)      # jaw, jowls
            d=smin(d,ell(q,(0,-.70,-1.0-jd),(.25,.21,.18)),.2);d=smin(d,ell(q,(0,-.28,-1.08-jd),(.50,.46,.24)),.22)             # chin, second chin
            d=smin(d,ell(q,(.42,-.63,-.23+cr),(.27,.24,.24)),.2);d=smin(d,ell(q,(0,-.73,-.55),(.38,.24,.34)),.22)
            d=smin(d,ell(q,(.31,-.79,.315+rz),(.25,.13,.11)),.2)
            d=smin(d,cap(q,(0,-.80,.22),(0,-1.10,-.18),.085,.125),.15);d=smin(d,ell(q,(0,-1.13,-.235),(.150,.150,.135)),.09);d=smin(d,ell(q,(.135,-1.0,-.27),(.095,.12,.09)),.07)
        else:
            d=ell(q,(0,.12,.30),(.88,1.0,.84));d=smin(d,ell(q,(0,-.2,-.25),(.84,.74,.86)),.25)
            d=smin(d,ell(q,(0,-.18,-.62-jd),(.70,.65,.46)),.25);d=smin(d,ell(q,(.48,-.36,-.54-jd*.8),(.27,.32,.32)),.2)
            d=smin(d,ell(q,(0,-.70,-.88-jd),(.30,.21,.19)),.2);d=smin(d,ell(q,(0,-.26,-.98-jd),(.60,.50,.24)),.22)
            d=smin(d,ell(q,(.46,-.62,-.20+cr),(.29,.25,.25)),.2);d=smin(d,ell(q,(0,-.73,-.52),(.40,.24,.32)),.22)
            d=smin(d,ell(q,(.32,-.79,.312+rz),(.26,.15,.12)),.2)
            d=smin(d,cap(q,(0,-.79,.20),(0,-1.04,-.16),.10,.15),.16);d=smin(d,ell(q,(0,-1.07,-.21),(.185,.155,.14)),.1);d=smin(d,ell(q,(.18,-.97,-.24),(.115,.125,.095)),.07)
        # nostrils, sockets, folds
        d=smax(d,-ell(q,(.075,-1.06,-.355 if N else -.335),(.045,.075,.05)),.05)
        d=smax(d,-ell(q,(.34,-.99,.095),(.215,.175,.135+.02*rz/.05)),.13)
        d=smin(d,ell(q,(.35,-.77-.03*s['joy'],-.115+.075*s['joy']),(.18,.10,.05+.03*s['joy'])),.07)                                   # eye bags
        k=.022+.022*sm;zf=0 if N else .04
        d=smax(d,-cap(q,(.20,-1.02,-.20+zf),(.375,-.94,-.44+zf),k),.075);d=smax(d,-cap(q,(.375,-.94,-.44+zf),(.43,-.84,-.72+zf-jd*.6),k*.9),.075)
        d=smax(d,-cap(q,(0,-.93,-.80-jd*.8),(.14,-.90,-.82-jd*.8),.008),.14)
        front=ss(-.35,-.75,y)
        d=d+front*(.003+.006*max(s['raise_'],sd*.7))*np.sin((z-.03*np.cos(x*4))*62)*gs(z,.62+rz,.15)*ss(.62,.3,x)   # forehead lines
        d=d+front*.012*(1-.5*s['raise_'])*gs(x,.055,.018)*gs(z,.33,.10)                                            # frown lines
        d=d+.007*(.4+s['joy'])*np.sin((z-.06)*70+x*8)*gs(x,.64,.06)*gs(z,.08,.13)*ss(-.3,-.5,y)                    # crow's feet
        if mouth and s['mo']>.01:
            w,zu,zl,zc=mouthdim(kind,s);qm=q.copy();qm[...,2]-=.13*s['ms']*np.minimum(1.3,(x/w)**2)**1.4;d=smax(d,-ell(qm,(0,-.92,zc),(w*.93,.42,max(.02,(zu-zl)*.5))),.03)
        return d
    return f
def mouthdim(kind,s):
    w=KIND[kind]['mw']*(1+.18*s['ms']-.22*s['mo']*(1-max(0,s['ms'])));z0=-.575 if kind!='E' else -.545
    zu=z0+.045*s['mo'];zl=z0-.30*s['mo'];return w,zu,zl,(zu+zl)/2
def front_y(f,x,z,y0=-1.6,it=26):
    """March along +y from the front to the surface."""
    y=np.full(x.shape,y0,F);p=np.stack([x,y,z],-1).astype(F)
    for _ in range(it):p[...,1]+=np.clip(f(p),-.2,.3)*.9
    return p[...,1]
def icodirs(n):
    import bmesh
    b=bmesh.new();bmesh.ops.create_icosphere(b,subdivisions=n,radius=1);v=np.array([q.co[:] for q in b.verts],F);t=np.array([[a.index for a in q.verts] for q in b.faces]);b.free()
    th=np.arccos(np.clip(-v[:,1],-1,1));a=th/np.pi;t2=th*(.50+.50*a**1.3);r=np.hypot(v[:,0],v[:,2])+1e-9
    return np.stack([v[:,0]/r*np.sin(t2),-np.cos(t2),v[:,2]/r*np.sin(t2)],-1).astype(F),t
C0=np.array([0,-.12,-.18],F)
def skin_mat(kind):
    m=Mat('skin'+kind,Roughness=.47,Subsurface_Weight=.16,Subsurface_Scale=.09,Specular_IOR_Level=.42);m.b.inputs['Subsurface Radius'].default_value=(1,.32,.16)
    a=m.n('ShaderNodeAttribute',attribute_name='Col');c=m.mul(a.outputs['Color'],m.noise(7,5),.86,1.14);c=m.mul(c,m.noise(38,3),.93,1.07);m.l(c,m.b.inputs['Base Color'])
    v=m.n('ShaderNodeTexVoronoi',i_Scale=62);m.l(m.obj(),v.inputs['Vector']);m.bump([(m.noise(16,4),.12,.02),(v.outputs['Distance'],.10,.006),(m.noise(110,2),.10,.004)]);return m.m
_shared={}
def shared():
    if _shared:return _shared
    e=Mat('eye',Roughness=.04,Coat_Weight=1.,Coat_Roughness=.02,Specular_IOR_Level=.6);a=e.n('ShaderNodeAttribute',attribute_name='Col');e.l(a.outputs['Color'],e.b.inputs['Base Color']);_shared['eye']=e.m
    w=Mat('tear');T=w.t;a=w.n('ShaderNodeBsdfTransparent');a.inputs[0].default_value=(.97,.99,1,1);g=w.n('ShaderNodeBsdfGlossy');g.inputs['Roughness'].default_value=.03
    fr=w.n('ShaderNodeLayerWeight',i_Blend=.42);mr=w.n('ShaderNodeMapRange');mr.inputs['To Min'].default_value=.05;mr.inputs['To Max'].default_value=.45;w.l(fr.outputs['Fresnel'],mr.inputs['Value'])
    mx=w.n('ShaderNodeMixShader');w.l(mr.outputs[0],mx.inputs[0]);w.l(a.outputs[0],mx.inputs[1]);w.l(g.outputs[0],mx.inputs[2]);em=w.n('ShaderNodeEmission');em.inputs[0].default_value=(.75,.88,1,1);em.inputs[1].default_value=.9;m2=w.n('ShaderNodeMixShader');m2.inputs[0].default_value=.10;w.l(mx.outputs[0],m2.inputs[1]);w.l(em.outputs[0],m2.inputs[2]);w.l(m2.outputs[0],T.nodes['Material Output'].inputs['Surface']);_shared['tear']=w.m
    t=Mat('teeth',Base_Color=(.80,.74,.62),Roughness=.18,Coat_Weight=.5,Subsurface_Weight=.1,Subsurface_Scale=.03);_shared['teeth']=t.m
    g=Mat('tongue',Base_Color=(.42,.09,.08),Roughness=.3,Subsurface_Weight=.2,Subsurface_Scale=.06);_shared['tongue']=g.m
    return _shared
def hairmat(name,col,rough=.45,var=.35):
    m=Mat(name,Roughness=rough,Specular_IOR_Level=.35);i=m.n('ShaderNodeHairInfo');c=m.n('ShaderNodeRGB');c.outputs[0].default_value=(*col,1);m.l(m.mul(c.outputs[0],i.outputs['Random'],1-var,1+var),m.b.inputs['Base Color']);return m.m
def grow(f,root,dirfn,step,k,lift,rng):
    """Grow strands over the surface of f: advect along dirfn and hold them at height lift(i)."""
    p=root.astype(F);out=[p-grad(f,p)*.01]
    for i in range(1,k):
        n=grad(f,p,.02);d=dirfn(p,i/(k-1));d=d-(d*n).sum(-1,keepdims=True)*n*.9;d/=np.linalg.norm(d,axis=-1,keepdims=True)+1e-6
        p=p+d*step;n=grad(f,p,.02);p=p+n*np.clip(lift(i/(k-1))-f(p),-.12,.12)[:,None]*.8;out.append(p)
    return np.stack(out,1)
def nz(p,s,seed):
    r=np.random.default_rng(seed);o=0
    for _ in range(5):o=o+np.sin(p@(r.normal(size=3)*s).astype(F)+r.uniform(0,6.3))
    return o/5
class Head:
    def __init__(h,kind,parent,res=6):
        h.k=kind;K=h.K=KIND[kind];h.root=empty('head'+kind,parent=parent);h.D,h.T=icodirs(res);h.t=None;sh=shared();h.rng=np.random.default_rng(3 if kind=='N' else 8)
        s=dict(NEUTRAL);h.f0=shape(kind,s);sk=h.skm=skin_mat(kind)
        v,c=h.skin(s);h.skinob=mesh('skin',v,h.T,sk,col=c,parent=h.root,sub=1);h.v0=v
        # ears
        def ear(p):
            d=ell(p,(0,0,0),(.075,.19,.27));d=smin(d,ell(p,(0,-.05,-.22),(.055,.09,.10)),.08);d=smax(d,-ell(p,(.09,-.02,.05),(.075,.115,.165)),.05)
            d=smin(d,cap(p,(.03,-.10,.0),(.045,.03,.12),.026),.04);return smin(d,ell(p,(.03,-.13,-.03),(.03,.045,.06)),.03)
        ev,et=march(ear,(-.2,-.35,-.42),(.2,.35,.42),70)
        for sd in(-1,1):
            q=ev.copy();a=.42;q=np.stack([q[:,0]*np.cos(a)+q[:,1]*np.sin(a),-q[:,0]*np.sin(a)+q[:,1]*np.cos(a),q[:,2]],-1);q=q+np.array([.875 if kind!='E' else .915,.10,-.02],F);q[:,0]*=sd
            c=np.array(K['skin'],F)*np.array([1.08,.86,.82],F);mesh('ear',q,et if sd>0 else et[:,::-1],sk,col=np.broadcast_to(c,q.shape),parent=h.root)
        # eyeballs: colour painted by angle from the gaze axis (local -y)
        import bmesh
        b=bmesh.new();bmesh.ops.create_uvsphere(b,u_segments=64,v_segments=120,radius=1);ev=np.array([q.co[:] for q in b.verts],F);bmesh.ops.triangulate(b,faces=b.faces);et=np.array([[a.index for a in q.verts] for q in b.faces]);b.free()
        ev=np.stack([ev[:,0],-ev[:,2],ev[:,1]],-1);ang=np.arccos(np.clip(-ev[:,1],-1,1));az=np.arctan2(ev[:,2],ev[:,0]);ir=np.array(K['iris'],F)
        fib=(.75+.35*np.sin(az*23+np.sin(az*7)*2)+.2*np.sin(az*51))[:,None];col=np.broadcast_to(np.array([.80,.75,.70],F),ev.shape).copy()
        col*=(1-.25*ss(.7,1.4,ang))[:,None]*np.array([1,1,1],F);col[:,1:]*=(1-.10*ss(.6,1.3,ang))[:,None];w=ss(.60,.555,ang)[:,None]
        ic=ir*fib*(1+1.5*gs(ang,.30,.11))[:,None]*(1-.75*gs(ang,.575,.06))[:,None];col=col*(1-w)+ic*w;w=ss(.225,.20,ang)[:,None];col=col*(1-w)+.004*w
        h.eyes=[mesh('eye',ev*ER*(1+.045*np.clip(1-ang/.52,0,1))[:,None]**1,et,sh['eye'],col=col,parent=h.root) for _ in(-1,1)]
        for o,sd in zip(h.eyes,(-1,1)):o.location=(sd*EYE[0],EYE[1],EYE[2])
        # lids, lips, tears, teeth, tongue
        h.nu,h.nv=33,14;lf=grid_faces(h.nv,h.nu);h.lids=[mesh('lid',np.zeros((h.nu*h.nv,3)),lf,sk,col=np.zeros((h.nu*h.nv,3)),parent=h.root,sub=1) for _ in range(4)]
        lm=Mat('lash',Base_Color=(.030,.014,.010),Roughness=.6).m;h.lash=[mesh('lash',np.zeros((33*6,3)),grid_faces(33,6,True),lm,parent=h.root) for _ in(0,1)]
        h.nl,h.nr=72,12;h.lip=mesh('lips',np.zeros((h.nl*h.nr,3)),h.loopf(),sk,col=np.zeros((h.nl*h.nr,3)),parent=h.root,sub=1)
        h.pool=[mesh('pool',np.zeros((25*8,3)),grid_faces(25,8,True),sh['tear'],parent=h.root,sub=1) for _ in(0,1)]
        h.streams=[mesh('stream',np.zeros((40*10,3)),grid_faces(40,10,True),sh['tear'],parent=h.root,sub=1) for _ in(0,1)]
        def tooth(p):return smax(ell(p,(0,0,0),(.5,.42,.75)),np.abs(p[...,0])-.44,.12)
        tv,tt=march(tooth,(-.6,-.6,-.9),(.6,.6,.9),16);V=[];T=[];h.teeth=empty('teeth',parent=h.root)
        for i in range(-5,6):
            a=i*.215;w=[.082,.076,.074,.07,.07,.07][abs(i)];q=tv*np.array([w,.05,.085-.004*abs(i)],F);q=np.stack([q[:,0]*np.cos(a)-q[:,1]*np.sin(a),q[:,0]*np.sin(a)+q[:,1]*np.cos(a),q[:,2]],-1)+np.array([.30*np.sin(a),-.30*np.cos(a),0],F);T.append(tt+len(V)*len(tv));V.append(q)
        mesh('teeth',np.concatenate(V),np.concatenate(T),sh['teeth'],parent=h.teeth)
        tv,tt=march(lambda p:smax(ell(p,(0,0,0),(1,1,1)),-cap(p,(0,-1.2,1.15),(0,.6,1.1),.2),.25),(-1.1,)*3,(1.1,)*3,30);h.tongue=mesh('tongue',tv*np.array([.2,.26,.08],F),tt,sh['tongue'],parent=h.root)
        
        for o in h.pool+h.streams:o.visible_shadow=False
        h.brow_init();h.hair();h.pose(s)
    def loopf(h):
        f=grid_faces(h.nl,h.nr,True);i=h.nl-1;j=np.arange(h.nr);return np.concatenate([f,np.stack([i*h.nr+j,i*h.nr+(j+1)%h.nr,(j+1)%h.nr,j],-1)])
    def skin(h,s):
        f=shape(h.k,s);K=h.K
        t,it=(np.full(len(h.D),2.0,F),34) if h.t is None else (h.t+.03,9)
        for _ in range(it):t=t-np.clip(f(C0+h.D*t[:,None]),-.1,.4)*.85
        h.t=t;v=C0+h.D*t[:,None];x,y,z=np.abs(v[:,0]),v[:,1],v[:,2];c=np.broadcast_to(np.array(K['skin'],F),v.shape).copy();fr=ss(-.3,-.6,y)
        red=fr*(.55*gs(x,.46,.20)*gs(z,-.20,.17)*(.5+1.2*s['flush'])+.6*gs(x,0,.20)*gs(z,-.24,.12)*(.6+s['flush'])*ss(-.95,-1.05,y)+.35*s['flush']*gs(x,.34,.2)*gs(z,.06,.13))
        c*=1+red[:,None]*np.array([.14,-.36,-.36],F)
        dk=fr*(.32 if h.k=='N' else .40)*gs(x,.34,.17)*gs(z,-.04,.09);c*=1-dk[:,None]*np.array([.55,.75,.62],F)
        c*=1-(fr*.35*gs(x,.34,.2)*gs(z,.12,.10))[:,None]*np.array([.5,.7,.7],F)
        if h.k!='M':
            st=ss(-.32,-.5,z)*ss(.35,-.1,y)*ss(.95,.55,x)*(1-.6*gs(x,0,.3)*gs(z,-.36,.06));st=st*(.16 if h.k=='N' else .34);c=c*(1-st[:,None])+np.array([.20,.17,.16],F)*st[:,None]
        sc=h.scalp(v);hc=np.array({'N':(.40,.385,.375),'E':(.34,.315,.295),'M':(.6,.58,.55)}[h.k],F);c=c*(1-.72*sc[:,None])+hc*.72*sc[:,None]
        if s['mo']>.01:
            w,zu,zl,zc=mouthdim(h.k,s);r=np.sqrt((x/(w*.97))**2+((z-.13*s['ms']*np.minimum(1.3,(x/w)**2)**1.4-zc)/max(.03,(zu-zl)*.53))**2);m=ss(1.04,.93,r)*fr;c=c*(1-m[:,None])+np.array([.10,.014,.014],F)*m[:,None]
        return v,c
    def scalp(h,v):
        x,y,z=np.abs(v[:,0]),v[:,1],v[:,2]
        if h.k=='N':line=.80-.02*ss(.1,.5,x)+.03*np.sin(x*9)+.07*gs(x,.50,.13);side=ss(-.36,-.24,y+.20*ss(.40,.02,z))
        else:line=.80+.10*gs(x,.46,.15);side=ss(-.36,-.26,y+.20*ss(.40,.02,z))
        top=ss(line-.03,line+.05,z+.42*np.maximum(0,y+.55));s=ss(-.17,-.08,z)*side*ss(.5,.68,x)
        earhole=1-ss(1.1,.9,np.sqrt(((y-.1)/.2)**2+((z+.02)/.24)**2))*(x>.7);back=ss(.18,.38,y)*ss(-.55,-.42,z)
        return np.clip(np.maximum(np.maximum(top*ss(-1.0,-.5,y+.4*0),s),back),0,1)*earhole
    def pick(h,mask,n):
        a=h.v0[h.T];ar=np.linalg.norm(np.cross(a[:,1]-a[:,0],a[:,2]-a[:,0]),axis=1);p=ar*mask(a.mean(1));i=h.rng.choice(len(p),n,p=p/p.sum());b=h.rng.dirichlet((1,1,1),n)[...,None];return (a[i]*b).sum(1).astype(F)
    def hair(h):
        r=h.rng;f=h.f0
        if h.k=='M':
            m=hairmat('hairM',(.86,.84,.80),.4,.2)
            def fall(R,L,k,out,fwd,seed,pull=0.):
                p=R.copy();P=[p-grad(f,p)*.01];w=nz(R,5,seed)[:,None];ln=(.6+.55*r.random((len(R),1)));v=grad(f,p,.02)*out
                for i in range(1,k):
                    u=i/(k-1);g=np.broadcast_to(np.array([0,fwd,-1.0],F)*(.35+u),p.shape).copy();g[:,:1]-=pull*p[:,:1];v=v*.72+g*.4+np.stack([np.sin(u*9+w[:,0]*7),np.cos(u*7+w[:,0]*9)*.6,0*w[:,0]],-1)*.16;v/=np.linalg.norm(v,axis=1,keepdims=True)
                    p=p+v*L/k*ln;d0=f(p);p=p+grad(f,p,.02)*np.clip(.03+.05*u-d0,0,.2)[:,None];P.append(p)
                return np.stack(P,1).astype(F)
            q=lambda p:np.abs(p[:,0])
            B=h.pick(lambda p:ss(-.62,-.74,p[:,2])*ss(.05,-.15,p[:,1])+ss(-.36,-.5,p[:,2])*ss(.38,.5,q(p))*ss(.05,-.1,p[:,1]),13000);strands('beard',fall(B,1.45,14,.45,-.05,1,.55),.0055,m,h.root)
            M=h.pick(lambda p:ss(-.40,-.44,p[:,2])*ss(-.56,-.50,p[:,2])*ss(.40,.33,q(p))*ss(-.7,-.8,p[:,1]),3500);strands('mous',fall(M,.5,8,.6,-.02,2),.005,m,h.root)
            A=h.pick(lambda p:h.scalp(p)*(p[:,2]>-.35)*(p[:,1]>-.60)*(p[:,2]<1.02),15000);strands('long',fall(A,1.55,16,.25,.55,3),.0055,m,h.root)
            f1=lambda p:smax(f(p)-.085,-(p[...,2]+.42*p[...,1]-1.07),.05);kv,kt=march(f1,(-1,-1.1,.6),(1,1.4,1.6),70);k=Mat('kippa',Base_Color=(.05,.12,.36),Roughness=.9,Sheen_Weight=.4);k.bump([(k.noise(60,2),.4,.01)]);mesh('kippa',kv,kt,k.m,parent=h.root)
            return
        if h.k=='N':
            m=hairmat('hairN',(.72,.705,.69),.36,.34);top=lambda p:h.scalp(p)*ss(.50,.66,p[:,2]+.2*np.maximum(p[:,1],0))
            R=h.pick(top,20000);j=nz(R,7,1)[:,None]*.35+r.normal(size=(len(R),1))*.07
            def d(p,u):  # swept from a part on the character's left, over the top and back
                a=np.zeros_like(p);sw=ss(.62,.42,R[:,0])[:,None]
                a[:,:1]=-1.0*sw+.25*(1-sw);a[:,1:2]=.42+.55*u+.3*j+.5*(1-sw);a[:,2:]=-.25*u-.75*(1-sw);return a
            fr=ss(-.35,-.75,R[:,1])
            H=grow(f,R,d,.088,12,lambda u:(.045+.055*fr+.022*nz(R,6,4))*np.sin(np.pi*min(1,u*1.05+.10))**.7+.012+r.random(len(R))*.014,r);strands('top',H,.0036+.0012*r.random(len(H)),m,h.root)
            S=h.pick(lambda p:h.scalp(p)*ss(.72,.55,p[:,2]),15000);js=nz(S,8,2)
            def ds(p,u):a=np.zeros_like(p);a[:,1]=.75+.2*js;a[:,2]=-.65;return a
            strands('side',grow(f,S,ds,.030,6,lambda u:.008+.030*np.sin(np.pi*u*.8)+r.random(len(S))*.010,r),.0034,hairmat('hairNs',(.42,.41,.40),.4,.45),h.root)
        else:
            mt=hairmat('hairE',(.40,.375,.35),.5,.6);ms=hairmat('sideE',(.52,.50,.48),.5,.5)
            for msk,n,mm,L in((lambda p:h.scalp(p)*ss(.42,.62,p[:,2]),26000,mt,.017),(lambda p:h.scalp(p)*ss(.66,.42,p[:,2]),20000,ms,.011)):
                R=h.pick(msk,n);j=nz(R,9,3);ln=.75+.5*r.random(n);cr=r.normal(size=(n,3))*.25
                def d(p,u):a=cr.copy();a[:,1]+=.6+.3*j;a[:,2]+=.1-.7*ss(.6,.2,R[:,2]);return a.astype(F)
                strands('crop',grow(f,R,d,L,5,lambda u:(.006+.050*u*ln),r),.0034,mm,h.root)
    def brow_init(h):
        r=h.rng;n=900 if h.k!='E' else 1100;h.bu=r.random(n)**.85;h.bv=r.normal(size=n)*.5;h.br=r.normal(size=(n,3));h.bs=np.where(np.arange(n)%2,1,-1);h.bm=hairmat('brow'+h.k,h.K['brow'],.5,.6);h.brow=None
    def pose(h,s):
        K=h.K;v,c=h.skin(s);move(h.skinob,v,c);fc=shape(h.k,s,mouth=False);base=np.array(K['skin'],F)
        op=s['open'];joy=s['joy'];lx,lz=s['look']
        for o in h.eyes:o.rotation_euler=(-lz*.40+.0,0,lx*.55)
        u=np.linspace(-1,1,h.nu);sh=np.clip(1-np.abs(u)**2.3,0,1);A=np.radians
        for i,sd in enumerate((-1,1)):
            uu=u*sd;up=K['lid']*op*(A(27)+A(4)*uu)*sh;mid=A(30)*joy*sh-A(5)*(1-op if op<1 else 0)*sh*(1-joy)-A(4)*joy
            eu=mid+up-A(2)+A(-3)*u*sd*1;el=mid-(.55*min(1,op)+.25*max(0,op-1))*A(23)*sh-A(2.6)+A(-3)*u*sd
            for lid,(edge,far) in enumerate(((eu,A(80)),(el,-A(66)))):
                w=np.linspace(0,1,h.nv-2);E=np.concatenate([[edge+(A(1.5) if lid==0 else -A(1.5))],[edge],edge+(far-edge)*w[1:,None]**1.15,[np.full_like(edge,far)]]);n=h.nv
                R=np.full((n,1),ER+.016);R[0]=ER-.004;R[1]=ER+.010;R[2]=ER+.017;R[-4:,0]-=np.array([.0,.008,.02,.04])
                az=u*A(66);X=np.sin(az)*np.cos(E)*R;Y=-np.cos(az)*np.cos(E)*R;Z=np.sin(E)*R
                P=np.stack([X+sd*EYE[0],Y+EYE[1],Z+EYE[2]],-1);q=base*np.array([.96,.86,.82],F)*np.ones((*X.shape,1),F);q[:2]*=np.array([.42,.27,.25],F)
                q=q*(1+s['flush']*np.array([.03,-.10,-.10],F));P=P.reshape(-1,3);move(h.lids[i*2+lid],P,q.reshape(-1,3))
            # lash line: a dark tapered edge on the upper lid
            a=np.linspace(-1,1,33);rr=ER+.014;ee=eu+A(.6);cx=np.stack([np.sin(a*A(66))*np.cos(ee)*rr+sd*EYE[0],-np.cos(a*A(66))*np.cos(ee)*rr+EYE[1],np.sin(ee)*rr+EYE[2]],-1);t=np.arange(6)/6*2*np.pi
            rad=(.0085+.0035*joy)*np.clip(1.02-np.abs(a)**3,.12,1);move(h.lash[i],(cx[:,None]+rad[:,None,None]*np.stack([0*t,-np.cos(t),np.sin(t)],-1)).reshape(-1,3))
            # tear meniscus on the lower lid
            r=.002+.017*s['pool'];a=np.linspace(-1,1,25);e=np.interp(a*.74,u,el)+A(2.0)*s['pool'];rr=ER+.006;cx=np.stack([np.sin(a*.74*A(66))*np.cos(e)*rr+sd*EYE[0],-np.cos(a*.74*A(66))*np.cos(e)*rr+EYE[1],np.sin(e)*rr+EYE[2]],-1)
            t=np.arange(8)/8*2*np.pi;rad=r*np.sqrt(np.clip(1-a**4,.02,1));P=cx[:,None]+rad[:,None,None]*np.stack([0*t,-np.cos(t)*.6,np.sin(t)],-1);move(h.pool[i],P.reshape(-1,3));h.pool[i].hide_render=s['pool']<.05 or op<.22
            # stream running down the cheek
            L=s['stream'];h.streams[i].hide_render=L<.03
            if L>=.03:
                g=np.linspace(0,1,40);z=EYE[2]-.105-g*.86*L;x=sd*(.36+.10*np.sin(g*L*2.6)+.012*np.sin(g*L*9+i)*.6);y=front_y(fc,x,z);y=np.convolve(np.pad(y,2,'edge'),np.ones(5)/5,'valid')
                w=(.030+.008*np.sin(g*23-s['t']*7+i)+.026*gs(g,.965,.035))*np.clip(g*12,0.2,1)*np.sqrt(np.clip((1-g)*26,0.02,1));t=np.arange(10)/10*2*np.pi
                P=np.stack([x,y,z],-1)[:,None]+w[:,None,None]*np.stack([np.cos(t),-.62*np.sin(t)-.1,0*t],-1);move(h.streams[i],P.reshape(-1,3).astype(F))
        # lips
        w,zu,zl,zc=mouthdim(h.k,s);n=h.nl;a=np.arange(n)/n*2*np.pi;x=np.cos(a)*w;sn=np.sin(a);k=np.abs(np.sin(a))**.8*np.sign(sn);z=np.where(sn>=0,zc+k*(zu-zc),zc+k*(zc-zl))
        corner=(x/w)**2;z=z+(.13*s['ms'])*corner**1.4-.02*(1-corner)*s['ms']*(1-s['mo']);z=np.where(sn>0,z+.012*gs(np.abs(x),.07,.05),z);y=front_y(fc,x.astype(F),z.astype(F))
        y=np.convolve(np.pad(y,3,'wrap'),np.ones(7)/7,'valid');r=K['lipr']*(.30+.70*np.abs(sn)**.7)*np.where(sn>=0,.75,1.15)*(1-.15*s['mo']);cn=np.stack([x,y+.012,z],-1);out=np.stack([np.cos(a)*.35,0*a,sn],-1);out/=np.linalg.norm(out,axis=1,keepdims=True)
        t=np.arange(h.nr)/h.nr*2*np.pi;P=cn[:,None]+(r[:,None]*np.cos(t))[...,None]*out[:,None]+(r[:,None]*np.sin(t)*.95)[...,None]*np.array([0,-1,0]);lc=np.array(K['lipc'],F)
        mix=np.clip(.62+.55*np.cos(t),0,1)[None,:,None]*.75;q=lc*(1-mix)+base*np.array([.95,.78,.72],F)*mix;move(h.lip,P.reshape(-1,3),np.broadcast_to(q,P.shape).reshape(-1,3))
        hid=s['mo']<.12;yl=float(front_y(fc,np.array([0.],F),np.array([zu],F))[0]);h.teeth.location=(0,yl+.40,zu-.045);h.teeth.scale=(w/.30,)*1+(1,1);h.tongue.location=(0,yl+.34,zl+.045)
        for o in(*h.teeth.children,h.tongue):o.hide_render=hid
        # brows
        u=h.bu;sd=h.bs;bx=.115+u*.44;zb=.335+.075*s['raise_']+.05*np.sin(u*2.5)-.05*u**2+.075*s['sad']*(1-u)**1.5-.035*s['sad']*u-.03*(1-max(s['raise_'],s['sad']))*(1-u)**2
        th=K['bw']*(1.05-.6*u)*np.where(u<.08,.7,1);zr=zb+h.bv*th*1.2;x=(bx*sd).astype(F);L=.090*(1+.2*h.br[:,0])*(1-.3*u);pts=[]
        for g in np.linspace(0,1,4):
            xx=x+sd*g*L*(.92 if h.k!='E' else .85);zz=zr+g*L*(.42*(1-u)-.22*u-.5*h.bv*.4)+.01*h.br[:,1]*g;pts.append(np.stack([xx,zz],-1))
        Q=np.stack(pts,1).astype(F);y=front_y(fc,Q[...,0].ravel(),Q[...,1].ravel(),it=16).reshape(Q.shape[:2]);y=y-(.003+.026*np.sin(np.linspace(0,1,4)*2.2))[None]*(1+.3*h.br[:,2:3]);P=np.stack([Q[...,0],y,Q[...,1]],-1)
        if h.brow is None:h.brow=strands('brow',P,.0048,h.bm,h.root)
        else:move_strands(h.brow,P)
