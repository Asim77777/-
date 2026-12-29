"""Stylised 3D caricature heads, sculpted as distance fields and re-posed every frame."""
import numpy as np,bpy
from sdf import *
from bl import *
EYES=dict(N=((.315,-.690,.10),.180),E=((.335,-.690,.075),.176),M=((.32,-.69,.10),.182))
AZ=np.radians(64)
KIND=dict(
 N=dict(skin=(.66,.405,.300),lipc=(.50,.225,.18),brow=(.30,.255,.22),iris=(.060,.032,.014),lipr=.017,mw=.295,bw=.024,lid=.74,z0=-.60),
 E=dict(skin=(.56,.340,.235),lipc=(.40,.175,.135),brow=(.15,.12,.105),iris=(.040,.018,.008),lipr=.024,mw=.31,bw=.027,lid=.66,z0=-.55),
 M=dict(skin=(.60,.35,.22),lipc=(.45,.19,.15),brow=(.7,.68,.64),iris=(.08,.05,.03),lipr=.024,mw=.25,bw=.045,lid=.86,z0=-.575))
NEUTRAL=dict(open=.75,joy=0.,look=(0.,0.),raise_=0.,sad=0.,mo=0.,ms=-.2,pool=0.,stream=0.,flush=0.,t=0.)
def lidang(kind,s,uu):
    """elevation of the upper and lower lid edge; uu = -1 inner corner .. 1 outer corner"""
    A=np.radians;op=s['open'];joy=s['joy'];sh=np.clip(1-np.abs(uu)**2.3,0,1);dr={'N':6.,'E':9.,'M':3.}[kind]
    up=KIND[kind]['lid']*op*(A(29)-A(3 if kind=='E' else 0)*uu)*sh;mid=A(30)*joy*sh-A(5)*(1-min(op,1))*sh*(1-joy)-A(4)*joy-A(dr)*uu*(1-.5*joy)
    return mid+up-A(2),mid-(.55*min(1,op)+.25*max(0,op-1))*A(23)*sh-A(2.6)
def eyepolar(kind,q):
    E,R=EYES[kind];e=q-np.array(E,F);rad=np.sqrt((e*e).sum(-1))+1e-6;return rad,np.arctan2(e[...,0],-e[...,1])/AZ,np.arcsin(np.clip(e[...,2]/rad,-1,1))
def groove(q,pts,r,k):
    """soft crease carved along a polyline"""
    d=9.
    for a,b in zip(pts,pts[1:]):d=np.minimum(d,cap(q,a,b,0.))
    return np.exp(-(np.maximum(d,0)/r)**2)*k
def shape(kind,s,mouth=True):
    N=kind!='E';jd=.13*s['mo'];sm=max(0,s['ms']);cr=.07*sm+.03*s['joy'];rz=.05*s['raise_'];sd=s['sad'];E0,ER=EYES[kind];ex,ey,ez=E0
    def f(p):
        p=p.astype(F);q=mirror(p);x,y,z=q[...,0],q[...,1],q[...,2]
        if N:
            d=ell(q,(0,.14,.46),(.80,1.0,.93));d=smin(d,ell(q,(0,-.2,-.25),(.765,.75,1.0)),.25)
            d=smin(d,ell(q,(0,-.20,-.76-jd),(.66,.61,.47)),.25);d=smin(d,ell(q,(.50,-.38,-.80-jd*.8),(.215,.28,.30)),.15)      # jaw, hanging jowls
            d=smin(d,ell(q,(0,-.77,-1.02-jd),(.235,.17,.155)),.17);d=smin(d,ell(q,(0,-.30,-1.17-jd),(.47,.45,.23)),.18)          # chin, second chin
            d=smin(d,ell(q,(.45,-.60,-.30+cr),(.27,.245,.30)),.24);d=smin(d,ell(q,(0,-.74,-.56),(.36,.23,.33)),.22)
            d=smin(d,ell(q,(.30,-.80,.315+rz),(.25,.125,.10)),.18);d=smin(d,ell(q,(0,-.74,.62),(.42,.19,.22)),.3)                 # brow bone, high forehead
            d=smin(d,cap(q,(0,-.80,.24),(0,-1.02,-.04),.074,.092),.13);d=smin(d,cap(q,(0,-1.02,-.04),(0,-1.13,-.22),.092,.115),.06)
            d=smin(d,ell(q,(0,-1.165,-.262),(.162,.140,.132)),.07);d=smin(d,ell(q,(.158,-1.005,-.290),(.092,.118,.084)),.055)
            nz_=-.372
        elif kind=='E':
            d=ell(q,(0,.12,.27),(.90,1.0,.82));d=smin(d,ell(q,(0,-.2,-.25),(.84,.74,.84)),.25)
            d=smin(d,ell(q,(0,-.18,-.60-jd),(.74,.66,.47)),.25);d=smin(d,ell(q,(.53,-.36,-.60-jd*.8),(.27,.32,.33)),.18)
            d=smin(d,ell(q,(0,-.74,-.90-jd),(.25,.175,.15)),.17);d=smin(d,ell(q,(0,-.30,-1.02-jd),(.62,.51,.25)),.2)
            d=smin(d,ell(q,(.50,-.60,-.25+cr),(.285,.26,.28)),.2);d=smin(d,ell(q,(0,-.74,-.52),(.41,.24,.32)),.22)
            d=smin(d,ell(q,(.33,-.80,.29+rz),(.27,.145,.12)),.18)
            d=smin(d,cap(q,(0,-.79,.20),(0,-.98,-.08),.100,.128),.15);d=smin(d,cap(q,(0,-.98,-.08),(0,-1.05,-.18),.128,.16),.07)
            d=smin(d,ell(q,(0,-1.085,-.215),(.205,.158,.150)),.08);d=smin(d,ell(q,(.212,-.955,-.262),(.112,.128,.096)),.055)
            nz_=-.345
        else:
            d=ell(q,(0,.14,.42),(.80,1.0,.90));d=smin(d,ell(q,(0,-.2,-.25),(.73,.74,1.0)),.25);d=smin(d,ell(q,(0,-.2,-.74-jd),(.60,.60,.46)),.25)
            d=smin(d,ell(q,(.42,-.63,-.23+cr),(.25,.23,.22)),.2);d=smin(d,ell(q,(0,-.73,-.55),(.38,.24,.34)),.22);d=smin(d,ell(q,(.31,-.79,.315+rz),(.25,.13,.11)),.2)
            d=smin(d,cap(q,(0,-.80,.22),(0,-1.08,-.18),.078,.105),.13);d=smin(d,ell(q,(0,-1.12,-.225),(.125,.125,.115)),.08);d=smin(d,ell(q,(.12,-1.0,-.26),(.08,.11,.08)),.06);nz_=-.34
        w,zu,zl,zc=mouthdim(kind,s);z0=KIND[kind]['z0']
        d=smax(d,-ell(q,(.078 if N else .105,-1.075 if N else -1.0,nz_),(.045 if N else .062,.072,.048)),.035)
        # eye: socket, lids that flow into the face, opening
        d=smax(d,-ell(q,(ex+.005,-1.0,ez+.005),(.205,.215,.135+.02*rz/.05)),.12)
        rad,uu,el=eyepolar(kind,q);eu,eo=lidang(kind,s,np.clip(uu,-1,1));mg=np.minimum(eu-el,el-eo)*ER;near=ss(ER+.16,ER+.03,rad)
        lid=smax(rad-(ER+.013),mg+.016,.02);d=smin(d,lid,.075);d=smax(d,-smax(rad-(ER+.07),-mg-.002,.01),.012)
        cl=1-min(1,s['open']);d=d+near*.017*(1-.6*cl)*(1-.35*max(0,s['open']-1))*np.exp(-((el-eu-np.radians(15))/.075)**2)*ss(1.25,.7,np.abs(uu))*ss(-.4,.1,el)
        d=smin(d,ell(q,(ex+.07,-.845+.0*rz,ez+.172+rz*.8),(.175,.045,.05)),.07) if not N else smin(d,ell(q,(ex+.09,-.835,ez+.185+rz*.8),(.14,.035,.04)),.07)
        # bags: a soft pad and two creases below it
        j=s['joy'];bz=ez-.205+.07*j;d=smin(d,ell(q,(ex+.01,-.815,bz),(.170,.078 if N else .074,.058+.02*j)),.05 if N else .06)
        gz=bz-.075;arc=[(ex-.185,-.86,gz+.085),(ex-.09,-.88,gz+.005),(ex+.03,-.87,gz-.018),(ex+.15,-.79,gz+.02),(ex+.23,-.70,gz+.09)]
        d=d+groove(q,arc,.030,.026 if N else .021)
        # folds from the nose to the mouth, and from the mouth down
        k=.020+.022*sm;zf=0 if N else .045;nx=.0 if N else .055
        d=smax(d,-cap(q,(.215+nx,-1.0,-.23+zf),(.365+nx,-.94,-.45+zf),k*.8,k),.07);d=smax(d,-cap(q,(.365+nx,-.94,-.45+zf),(.425+nx,-.85,-.66+zf-jd*.4),k*.95,k*.4),.07)
        d=d+groove(q,[(w*1.02,-.93,z0+.02+.13*s['ms']-jd*.3),(w*1.22,-.87,z0-.14-jd*.8),(w*1.26,-.80,z0-.30-jd)],.045,(.030 if N else .018)*(1-.5*sm))
        d=d+groove(q,[(.02,-.95,z0-.155-jd),(.13,-.93,z0-.17-jd),(.20,-.88,z0-.21-jd)],.05,.030)                         # under the lower lip
        fr=ss(-.40,-.72,y);d=d+fr*.010*gs(x,0,.026)*ss(z0+.05,z0+.10,z)*ss(-.33,-.40,z);d=d-fr*.008*gs(x,.055,.02)*ss(z0+.05,z0+.10,z)*ss(-.33,-.40,z)
        # lips swell out of the skin around the opening
        zz=z-.13*s['ms']*np.minimum(1.3,(x/w)**2)**1.4;dist=np.abs(zz-zc)-.5*(zu-zl)*np.sqrt(np.clip(1-(x/w)**2,0,1));up=(zz>zc);lw=np.where(up,.042,.056) if N else np.where(up,.052,.066)
        d=d-fr*(.020 if N else .027)*np.exp(-(np.maximum(dist-.004,0)/lw)**2)*ss(1.16,.62,x/w)*np.where(up,.85,1.1);d=d+fr*.016*np.exp(-(dist/.011)**2)*ss(1.10,.95,x/w)*(1-min(1,s['mo']*4))
        # expression lines
        wob=.020*np.sin(p[...,0]*6+1)+.012*np.sin(p[...,0]*13);hf=max(s['raise_'],sd*.7)
        for zl_,am in((.50,.8),(.60,1.),(.71,.9),(.82,.5)):d=d+fr*(.0045+.013*hf)*am*np.exp(-((z-zl_-rz-wob*(1+zl_)-.05*x*x)/.017)**2)*ss(.60,.34,x)
        d=d+fr*(.013+.010*sd)*(1-.4*s['raise_'])*np.exp(-((x-.050-.08*(z-.30))/.016)**2)*gs(z,.33,.10);d=d+fr*.010*np.exp(-((z-.175)/.014)**2)*ss(.11,.05,x)
        for i,(dz,sl) in enumerate(((.05,.35),(-.02,.02),(-.09,-.30),(-.15,-.62))):
            t=np.clip((x-ex-.21)/.20,0,1);d=d+(.005+.012*j)*np.exp(-((z-ez-dz*1.0-sl*(x-ex-.21)*.8)/.013)**2)*np.clip(np.sin(np.pi*t),0,1)**.7*ss(-.25,-.42,y)
        if mouth and s['mo']>.01:
            qm=q.copy();qm[...,2]-=.13*s['ms']*np.minimum(1.3,(x/w)**2)**1.4;d=smax(d,-ell(qm,(0,-.92,zc),(w*.93,.42,max(.02,(zu-zl)*.5))),.03)
        return d
    return f
def mouthdim(kind,s):
    w=KIND[kind]['mw']*(1+.18*s['ms']-.22*s['mo']*(1-max(0,s['ms'])));z0=KIND[kind]['z0']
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
    m=Mat('skin'+kind,Subsurface_Weight=.24,Subsurface_Scale=.055,Specular_IOR_Level=.46);m.b.inputs['Subsurface Radius'].default_value=(1,.30,.14)
    a=m.n('ShaderNodeAttribute',attribute_name='Col');c=m.mul(a.outputs['Color'],m.noise(6,6,.6),.80,1.20);c=m.mul(c,m.noise(34,4,.65),.88,1.12)
    def mixc(c,fac,col):
        x=m.n('ShaderNodeMix',data_type='RGBA');m.l(fac,x.inputs[0]);m.l(c,x.inputs[6]);x.inputs[7].default_value=(*col,1);return x.outputs[2]
    def rng(sock,a0,a1,lo,hi):
        r=m.n('ShaderNodeMapRange');r.inputs['From Min'].default_value=a0;r.inputs['From Max'].default_value=a1;r.inputs['To Min'].default_value=lo;r.inputs['To Max'].default_value=hi;m.l(sock,r.inputs['Value']);return r.outputs[0]
    c=mixc(c,rng(m.noise(9.5,5,.7,.8),.56,.74,0,.34),(.62,.20,.13))                                    # capillaries
    c=mixc(c,rng(m.noise(13,2,.4),.67,.74,0,.18),(.30,.15,.09))                                      # age spots
    v=m.n('ShaderNodeTexVoronoi',i_Scale=48);m.l(m.obj(),v.inputs['Vector']);dot=rng(v.outputs['Distance'],.10,.26,1,0);x=m.n('ShaderNodeMath',operation='MULTIPLY');m.l(dot,x.inputs[0]);m.l(a.outputs['Alpha'],x.inputs[1]);c=mixc(c,x.outputs[0],(.13,.115,.11))   # stubble
    m.l(c,m.b.inputs['Base Color']);m.l(rng(m.noise(20,3),.35,.65,.38,.54),m.b.inputs['Roughness'])
    v=m.n('ShaderNodeTexVoronoi',i_Scale=70);m.l(m.obj(),v.inputs['Vector']);v2=m.n('ShaderNodeTexVoronoi',i_Scale=34,feature='SMOOTH_F1');m.l(m.obj(),v2.inputs['Vector'])
    m.bump([(m.noise(14,6,.62),.16,.022),(v2.outputs['Distance'],.16,.010),(v.outputs['Distance'],.22,.0055),(m.noise(150,2),.15,.003)]);return m.m
_shared={}
def shared():
    if _shared:return _shared
    e=Mat('eye',Roughness=.04,Coat_Weight=1.,Coat_Roughness=.02,Specular_IOR_Level=.6);a=e.n('ShaderNodeAttribute',attribute_name='Col');e.l(a.outputs['Color'],e.b.inputs['Base Color']);_shared['eye']=e.m
    w=Mat('tear');T=w.t;a=w.n('ShaderNodeBsdfTransparent');a.inputs[0].default_value=(.97,.99,1,1);g=w.n('ShaderNodeBsdfGlossy');g.inputs['Roughness'].default_value=.03
    fr=w.n('ShaderNodeLayerWeight',i_Blend=.42);mr=w.n('ShaderNodeMapRange');mr.inputs['To Min'].default_value=.05;mr.inputs['To Max'].default_value=.45;w.l(fr.outputs['Fresnel'],mr.inputs['Value'])
    mx=w.n('ShaderNodeMixShader');w.l(mr.outputs[0],mx.inputs[0]);w.l(a.outputs[0],mx.inputs[1]);w.l(g.outputs[0],mx.inputs[2]);em=w.n('ShaderNodeEmission');em.inputs[0].default_value=(.75,.88,1,1);em.inputs[1].default_value=.9;m2=w.n('ShaderNodeMixShader');m2.inputs[0].default_value=.075;w.l(mx.outputs[0],m2.inputs[1]);w.l(em.outputs[0],m2.inputs[2]);w.l(m2.outputs[0],T.nodes['Material Output'].inputs['Surface']);_shared['tear']=w.m
    t=Mat('teeth',Base_Color=(.70,.60,.45),Roughness=.2,Coat_Weight=.5,Subsurface_Weight=.1,Subsurface_Scale=.03);_shared['teeth']=t.m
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
    def __init__(h,kind,parent,res=7):
        global EYE,ER
        EYE,ER=EYES[kind];h.E,h.R=EYE,ER;h.k=kind;K=h.K=KIND[kind];h.root=empty('head'+kind,parent=parent);h.D,h.T=icodirs(res);h.t=None;sh=shared();h.rng=np.random.default_rng(3 if kind=='N' else 8)
        s=dict(NEUTRAL);h.f0=shape(kind,s);sk=h.skm=skin_mat(kind)
        v,c=h.skin(s);h.skinob=mesh('skin',v,h.T,sk,col=c,parent=h.root);h.v0=v
        # ears
        def ear(p):
            d=ell(p,(-.005,.0,.03),(.040,.180,.255));d=smin(d,ell(p,(0,-.055,-.215),(.045,.075,.095)),.07);an=np.radians(np.linspace(215,-75,40));hx=.022+.026*np.sin(np.linspace(0,np.pi,40));hy=-.165*np.cos(an+np.pi)*1.0;hz=.035+.235*np.sin(an)
            pt=np.stack([hx,.165*np.cos(an),hz],-1);pt[0]=(.02,-.10,-.02)
            he=np.full(p.shape[:-1],9.,F)
            for a_,b_ in zip(pt,pt[1:]):he=np.minimum(he,cap(p,a_,b_,.026))
            d=smin(d,he,.03);d=smax(d,-ell(p,(.075,-.055,-.02),(.075,.075,.105)),.03)
            ah=[(.03,-.01,.15),(.040,.055,.06),(.045,.062,-.05),(.04,.01,-.135),(.035,-.05,-.15)]
            he=np.full(p.shape[:-1],9.,F)
            for a_,b_ in zip(ah,ah[1:]):he=np.minimum(he,cap(p,a_,b_,.020))
            d=smin(d,he,.035)
            return smin(d,ell(p,(.035,-.125,-.035),(.026,.034,.055)),.025)
        ev,et=march(ear,(-.2,-.35,-.42),(.2,.35,.42),110)
        for sd in(-1,1):
            q=ev*({'N':1.12,'E':1.0,'M':1.0}[kind]);a=.42;q=np.stack([q[:,0]*np.cos(a)+q[:,1]*np.sin(a),-q[:,0]*np.sin(a)+q[:,1]*np.cos(a),q[:,2]],-1);q=q+np.array([.875 if kind!='E' else .915,.10,-.02],F);q[:,0]*=sd
            c=np.array(K['skin'],F)*np.array([1.08,.86,.82],F);mesh('ear',q,et if sd>0 else et[:,::-1],sk,col=np.concatenate([np.broadcast_to(c,q.shape),0*q[:,:1]],1),parent=h.root)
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
        h.nu,h.nv=41,9;lf=grid_faces(h.nv,h.nu);h.lids=[mesh('lid',np.zeros((h.nu*h.nv,3)),lf,sk,col=np.zeros((h.nu*h.nv,4)),parent=h.root,sub=1) for _ in range(4)]
        lm=Mat('lash',Base_Color=(.030,.014,.010),Roughness=.6).m;h.lash=[mesh('lash',np.zeros((33*6,3)),grid_faces(33,6,True),lm,parent=h.root) for _ in(0,1)]
        h.nl,h.nr=72,12;h.lip=mesh('lips',np.zeros((h.nl*h.nr,3)),h.loopf(),sk,col=np.zeros((h.nl*h.nr,4)),parent=h.root,sub=1)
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
        h.t=t;v=C0+h.D*t[:,None];c=h.tint(v,s);sc=h.scalp(v);hc=np.array({'N':(.50,.44,.40),'E':(.30,.24,.21),'M':(.6,.58,.55)}[h.k],F);m=(.45 if h.k=='N' else .75 if h.k=='E' else .7)*sc
        c[:,:3]=c[:,:3]*(1-m[:,None])+hc*m[:,None]
        if s['mo']>.01:
            x,y,z=np.abs(v[:,0]),v[:,1],v[:,2];w,zu,zl,zc=mouthdim(h.k,s);r=np.sqrt((x/(w*.97))**2+((z-.13*s['ms']*np.minimum(1.3,(x/w)**2)**1.4-zc)/max(.03,(zu-zl)*.53))**2);m=ss(1.13,1.05,r)*ss(-.2,-.4,y);c[:,:3]=c[:,:3]*(1-m[:,None])+np.array([.055,.010,.010],F)*m[:,None]
        return v,c
    def tint(h,v,s):
        """skin colour (rgb) and stubble density (alpha) at any point of the head"""
        K=h.K;E0,R0=EYES[h.k];x,y,z=np.abs(v[:,0]),v[:,1],v[:,2];c=np.broadcast_to(np.array(K['skin'],F),v.shape).astype(F).copy();fr=ss(-.3,-.6,y);nx=0 if h.k=='N' else .05
        red=fr*(.60*gs(x,.46,.20)*gs(z,-.20,.17)*(.5+1.2*s['flush'])+.75*np.exp(-(x/.20)**2)*gs(z,-.26,.12)*(.6+s['flush'])*ss(-.92,-1.04,y)+.40*s['flush']*gs(x,.34,.2)*gs(z,.06,.13)+.18*gs(z,.6,.2))
        c*=1+red[:,None]*np.array([.12,-.32,-.36],F)
        dk=fr*(.42 if h.k=='N' else .46)*gs(x,E0[0]-.02,.16)*gs(z,E0[2]-.17,.075);c*=1-dk[:,None]*np.array([.55,.72,.55],F)                 # under the eyes
        c*=1-(fr*.38*gs(x,E0[0],.19)*gs(z,E0[2]+.05,.10))[:,None]*np.array([.42,.70,.72],F)                                              # lids
        c*=1-(fr*.35*np.exp(-((x-.30-nx+(z+.35)*.62)/.035)**2)*gs(z,-.36,.14))[:,None]*np.array([.4,.7,.7],F)                             # folds
        w,zu,zl,zc=mouthdim(h.k,s);zz=z-.13*s['ms']*np.minimum(1.3,(x/w)**2)**1.4;dist=np.abs(zz-zc)-.5*(zu-zl)*np.sqrt(np.clip(1-(x/w)**2,0,1));up=zz>zc
        lw=np.where(up,.030+.008*gs(x,.07,.05)-.010*gs(x,0,.03),.046) if h.k=='N' else np.where(up,.040+.008*gs(x,.08,.05)-.010*gs(x,0,.03),.055)
        lw=lw*np.sqrt(np.clip(1.03-(x/w)**2,.0,1))+1e-4;m=fr*ss(1.25,.70,dist/lw)*(x<w*1.03)*.80;c=c*(1-m[:,None])+np.array(K['lipc'],F)*m[:,None]
        c*=1-(fr*.55*np.exp(-(dist/.012)**2)*ss(1.08,1.0,x/w)*(1-min(1,s['mo']*3)))[:,None]*np.array([.7,.85,.85],F)
        b=ss(-.33,-.50,z)*ss(.35,-.1,y)*ss(.95,.62,x)*(1-m*1.2)*ss(-1.02,-.96,y+.0*z) if h.k!='M' else 0*x
        if h.k!='M':
            b=np.clip(np.maximum(b,ss(-.33,-.50,z)*ss(.35,-.1,y)*(1-m*1.25)),0,1)*(1-.5*ss(-1.05,-1.2,z));st=b*(.07 if h.k=='N' else .15);c=c*(1-st[:,None])+np.array([.16,.13,.12],F)*st[:,None];b=b*(.22 if h.k=='N' else .38)
        return np.concatenate([c,b[:,None].astype(F)],1)
    def scalp(h,v):
        x,y,z=np.abs(v[:,0]),v[:,1],v[:,2]
        if h.k=='N':line=.93-.02*ss(.1,.5,x)+.02*np.sin(x*9)+.10*gs(x,.48,.15)+.012*np.sin(v[:,0]*41);side=ss(-.24,-.15,y+.30*ss(.52,.05,z)-.06*ss(.0,-.2,z))
        else:line=.745+.11*gs(x,.50,.16)+.012*np.sin(v[:,0]*37);side=ss(-.27,-.18,y+.28*ss(.50,.05,z)-.06*ss(.0,-.2,z))
        top=ss(line-.03,line+.05,z+.42*np.maximum(0,y+.55));s=ss(-.10,-.02,z)*side*ss(.5,.68,x)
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
            R=h.pick(top,62000);j=nz(R,7,1)[:,None]*.35+r.normal(size=(len(R),1))*.07
            def d(p,u):  # swept from a part on the character's left, over the top and back
                a=np.zeros_like(p);sw=ss(.62,.42,R[:,0])[:,None]
                a[:,:1]=-1.0*sw+.25*(1-sw);a[:,1:2]=.42+.55*u+.3*j+.5*(1-sw);a[:,2:]=-.25*u-.75*(1-sw);return a
            fr=ss(-.35,-.75,R[:,1])
            H=grow(f,R,d,.088,12,lambda u:(.045+.055*fr+.022*nz(R,6,4))*np.sin(np.pi*min(1,u*1.05+.10))**.7+.012+r.random(len(R))*.014,r);strands('top',H,.0017+.0008*r.random(len(H)),m,h.root)
            S=h.pick(lambda p:h.scalp(p)*ss(.76,.55,p[:,2]),42000);js=nz(S,8,2)
            def ds(p,u):a=np.zeros_like(p);a[:,1]=.75+.2*js;a[:,2]=-.65;return a
            strands('side',grow(f,S,ds,.030,6,lambda u:.008+.030*np.sin(np.pi*u*.8)+r.random(len(S))*.010,r),.0018,hairmat('hairNs',(.50,.485,.47),.4,.5),h.root)
        else:
            mt=hairmat('hairE',(.40,.375,.35),.5,.6);ms=hairmat('sideE',(.52,.50,.48),.5,.5)
            for msk,n,mm,L in((lambda p:h.scalp(p)*ss(.42,.62,p[:,2]),70000,mt,.015),(lambda p:h.scalp(p)*ss(.66,.42,p[:,2]),50000,ms,.010)):
                R=h.pick(msk,n);j=nz(R,9,3);ln=.75+.5*r.random(n);cr=r.normal(size=(n,3))*.25
                def d(p,u):a=cr.copy();a[:,1]+=.6+.3*j;a[:,2]+=.1-.7*ss(.6,.2,R[:,2]);return a.astype(F)
                strands('crop',grow(f,R,d,L,5,lambda u:(.004+.042*u*ln),r),.0018,mm,h.root)
    def brow_init(h):
        r=h.rng;n=2400 if h.k!='E' else 3000;h.bu=r.random(n)**.85;h.bv=r.normal(size=n)*.5;h.br=r.normal(size=(n,3));h.bs=np.where(np.arange(n)%2,1,-1);h.bm=hairmat('brow'+h.k,h.K['brow'],.5,.6);h.brow=None
    def pose(h,s):
        K=h.K;v,c=h.skin(s);move(h.skinob,v,c);fc=shape(h.k,s,mouth=False);base=np.array(K['skin'],F);EYE,ER=EYES[h.k]
        op=s['open'];joy=s['joy'];lx,lz=s['look']
        for o in h.eyes:o.rotation_euler=(-lz*.40+.0,0,lx*.55)
        u=np.linspace(-1,1,h.nu);sh=np.clip(1-np.abs(u)**2.3,0,1);A=np.radians
        for i,sd in enumerate((-1,1)):
            uu=u*sd
            eu,el=lidang(h.k,s,uu);W_=AZ
            for lid,(edge,sg) in enumerate(((eu,1),(el,-1))):
                E=np.stack([edge-sg*A(1.2),edge,edge+sg*A(1.2),edge+sg*A(2.6),edge+sg*A(4.5),edge+sg*A(7),edge+sg*A(9.5),edge+sg*A(12),edge+sg*A(15)]);n=h.nv
                R=(ER+np.array([-.006,.007,.0145,.0175,.0175,.015,.010,.002,-.012]))[:,None];az=u*W_*1.03
                P=np.stack([np.sin(az)*np.cos(E)*R+sd*EYE[0],-np.cos(az)*np.cos(E)*R+EYE[1],np.sin(E)*R+EYE[2]],-1).reshape(-1,3).astype(F);q=h.tint(P,s);q[:,3]=0;rim=np.repeat(np.array([.8,.8,.35,.1,0,0,0,0,0],F),h.nu)[:,None];q[:,:3]=q[:,:3]*(1-rim)+np.array([.36,.145,.115],F)*rim
                q[:,:3]*=1+s['flush']*np.array([.03,-.10,-.10],F);move(h.lids[i*2+lid],P,q)
            # lash line: a thin dark edge on the upper lid
            a=np.linspace(-1,1,33);rr=ER+.012;ee=np.interp(a,u,eu)+A(.4);cx=np.stack([np.sin(a*W_)*np.cos(ee)*rr+sd*EYE[0],-np.cos(a*W_)*np.cos(ee)*rr+EYE[1],np.sin(ee)*rr+EYE[2]],-1);t=np.arange(6)/6*2*np.pi
            rad=(.0050+.0035*joy)*np.clip(1.02-np.abs(a)**3,.12,1);move(h.lash[i],(cx[:,None]+rad[:,None,None]*np.stack([0*t,-np.cos(t),np.sin(t)],-1)).reshape(-1,3))
            # tear meniscus on the lower lid
            r=.002+.017*s['pool'];a=np.linspace(-1,1,25);e=np.interp(a*.74,u,el)+A(2.0)*s['pool'];rr=ER+.006;cx=np.stack([np.sin(a*.74*A(66))*np.cos(e)*rr+sd*EYE[0],-np.cos(a*.74*A(66))*np.cos(e)*rr+EYE[1],np.sin(e)*rr+EYE[2]],-1)
            t=np.arange(8)/8*2*np.pi;rad=r*np.sqrt(np.clip(1-a**4,.02,1));P=cx[:,None]+rad[:,None,None]*np.stack([0*t,-np.cos(t)*.6,np.sin(t)],-1);move(h.pool[i],P.reshape(-1,3));h.pool[i].hide_render=s['pool']<.05 or op<.22
            # stream running down the cheek
            L=s['stream'];h.streams[i].hide_render=L<.03
            if L>=.03:
                g=np.linspace(0,1,40);z=EYE[2]-.105-g*.86*L;x=sd*(.36+.10*np.sin(g*L*2.6)+.012*np.sin(g*L*9+i)*.6);y=front_y(fc,x,z);y=np.convolve(np.pad(y,2,'edge'),np.ones(5)/5,'valid')
                w=.66*(.030+.009*np.sin(g*23-s['t']*7+i)+.028*gs(g,.965,.030))*np.clip(g*12,0.2,1)*np.sqrt(np.clip((1-g)*26,0.02,1));t=np.arange(10)/10*2*np.pi
                P=np.stack([x,y,z],-1)[:,None]+w[:,None,None]*np.stack([np.cos(t),-.62*np.sin(t)-.1,0*t],-1);move(h.streams[i],P.reshape(-1,3).astype(F))
        # lips
        w,zu,zl,zc=mouthdim(h.k,s);n=h.nl;a=np.arange(n)/n*2*np.pi;x=np.cos(a)*w;sn=np.sin(a);k=np.abs(np.sin(a))**.8*np.sign(sn);z=np.where(sn>=0,zc+k*(zu-zc),zc+k*(zc-zl))
        corner=(x/w)**2;z=z+(.13*s['ms'])*corner**1.4-.02*(1-corner)*s['ms']*(1-s['mo']);z=np.where(sn>0,z+.012*gs(np.abs(x),.07,.05),z);y=front_y(fc,x.astype(F),z.astype(F))
        y=np.convolve(np.pad(y,3,'wrap'),np.ones(7)/7,'valid');r=K['lipr']*(.30+.70*np.abs(sn)**.7)*np.where(sn>=0,.75,1.15)*(1-.15*s['mo']);cn=np.stack([x,y+.012,z],-1);out=np.stack([np.cos(a)*.35,0*a,sn],-1);out/=np.linalg.norm(out,axis=1,keepdims=True)
        t=np.arange(h.nr)/h.nr*2*np.pi;P=cn[:,None]+(r[:,None]*np.cos(t))[...,None]*out[:,None]+(r[:,None]*np.sin(t)*.95)[...,None]*np.array([0,-1,0]);lc=np.array(K['lipc'],F)
        P=P.reshape(-1,3).astype(F);q=h.tint(P,s);mm=.55*ss(.75,.2,np.tile(np.cos(t),h.nl))[:,None];q[:,:3]=q[:,:3]*(1-mm)+lc*mm;q[:,3]=0;move(h.lip,P,q)
        hid=s['mo']<.12;yl=float(front_y(fc,np.array([0.],F),np.array([zu],F))[0]);h.teeth.location=(0,yl+.40,zu-.045);h.teeth.scale=(w/.30,)*1+(1,1);h.tongue.location=(0,yl+.34,zl+.045)
        for o in(*h.teeth.children,h.tongue):o.hide_render=hid
        # brows
        u=h.bu;sd=h.bs;bx=.115+u*.44;zb=({'N':.318+.055*np.sin(u*2.3)-.070*u**2,'E':.292+.035*np.sin(u*2.2)-.075*u**2,'M':.335+.05*np.sin(u*2.5)-.05*u**2}[h.k])+.075*s['raise_']+.075*s['sad']*(1-u)**1.5-.035*s['sad']*u-.03*(1-max(s['raise_'],s['sad']))*(1-u)**2
        th=K['bw']*(1.05-.6*u)*np.where(u<.08,.7,1);zr=zb+h.bv*th*1.2;x=(bx*sd).astype(F);L=.090*(1+.2*h.br[:,0])*(1-.3*u);pts=[]
        for g in np.linspace(0,1,4):
            xx=x+sd*g*L*(.92 if h.k!='E' else .85);zz=zr+g*L*(.42*(1-u)-.22*u-.5*h.bv*.4)+.01*h.br[:,1]*g;pts.append(np.stack([xx,zz],-1))
        Q=np.stack(pts,1).astype(F);y=front_y(fc,Q[...,0].ravel(),Q[...,1].ravel(),it=16).reshape(Q.shape[:2]);y=y-(.003+.026*np.sin(np.linspace(0,1,4)*2.2))[None]*(1+.3*h.br[:,2:3]);P=np.stack([Q[...,0],y,Q[...,1]],-1)
        if h.brow is None:h.brow=strands('brow',P,.0026,h.bm,h.root)
        else:move_strands(h.brow,P)
