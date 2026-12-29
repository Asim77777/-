"""Suits, arms, hands, the donkey and its rider."""
import numpy as np,bpy
from sdf import *
from bl import *
import head as H
def interp(z,T,i):return np.interp(z,[r[0] for r in T],[r[i] for r in T])
def cloth(name,col,rough=.85,weave=230,var=.12):
    m=Mat(name,Roughness=rough,Sheen_Weight=.10,Sheen_Roughness=.35,Specular_IOR_Level=.3);c=m.n('ShaderNodeRGB');c.outputs[0].default_value=(*col,1)
    mp=m.n('ShaderNodeMapping');mp.inputs['Rotation'].default_value=(0,.75,0);mp.inputs['Scale'].default_value=(1,.25,.22);m.l(m.obj(),mp.inputs[0]);tw=m.noise(weave*.55,2,.6,vec=mp.outputs[0]);x=m.mul(c.outputs[0],m.noise(3,4),1-var,1+var);x=m.mul(x,tw,1-var*2.6,1+var*2.6);m.l(x,m.b.inputs['Base Color'])
    m.bump([(m.noise(2.6,5,.55,1.1),.35,.07),(tw,.40,.006),(m.noise(weave,1),.25,.004)]);return m.m
def folds(X,Y,Z,s=1.):
    """broad soft creases with sharper valleys"""
    a=np.sin(Z*5.2+2.3*np.sin(X*2.1+s)+1.2*np.sin(Y*3+Z*1.7));b=np.sin(X*7+Z*3.1+1.8*np.sin(Z*2.7+s*2));return .6*(1-np.abs(a))**2.2+.4*(1-np.abs(b))**2.5
def bez(P,n):
    t=np.linspace(0,1,n)[:,None];a,b,c,d=P;return (1-t)**3*a+3*(1-t)**2*t*b+3*(1-t)*t*t*c+t**3*d
def tube(C,r,m,ref=np.array([0,-1.,0.3]),squash=1):
    T=np.gradient(C,axis=0);T/=np.linalg.norm(T,axis=1,keepdims=True)+1e-9;A=ref-(T@ref)[:,None]*T;A/=np.linalg.norm(A,axis=1,keepdims=True)+1e-9;B=np.cross(T,A)
    t=np.arange(m)/m*2*np.pi;r=np.asarray(r);r=r if r.ndim==2 else np.broadcast_to(r[:,None],(len(C),m))
    return (C[:,None]+(r*np.cos(t))[...,None]*A[:,None]*squash+(r*np.sin(t))[...,None]*B[:,None]).reshape(-1,3)
def handmesh():
    def f(p):
        # fingers along +x, palm faces -z
        d=ell(p,(.02,0,0),(.27,.23,.12))
        for i,(y,L,z) in enumerate(((-.17,.30,-.02),(-.06,.36,0),(.05,.34,0),(.155,.26,-.02))):
            a=(.18,y*.85,z);b=(.24+L*.5,y*1.02,z-.02);c=(.22+L*.98,y*1.04,z-.13);k=smin(cap(p,a,b,.068,.062),cap(p,b,c,.062,.052),.02);d=smin(d,k,.03)
        t=smin(cap(p,(-.08,-.16,-.02),(.10,-.32,-.07),.085,.07),cap(p,(.10,-.32,-.07),(.28,-.36,-.12),.07,.055),.03);d=smin(d,t,.06);return smin(d,cap(p,(-.32,0,0),(-.1,0,0),.135,.15),.08)
    return march(f,(-.5,-.55,-.4),(.75,.4,.3),64)
SUIT=dict(N=dict(col=(.013,.019,.042),shirt=(.36,.50,.72),tie=(.50,.012,.014),w=1.0,hz=6.55),E=dict(col=(.012,.016,.030),shirt=(.78,.77,.74),tie=(.010,.014,.035),w=1.10,hz=6.38))
class Man:
    def __init__(b,kind):
        b.k=kind;K=b.K=SUIT[kind];w=K['w'];b.root=empty('man'+kind);b.hp=empty('hp'+kind,(0,-.08,K['hz']),b.root);b.head=H.Head(kind,b.hp)
        belly=.06 if kind=='N' else .16
        b.T=T=[(2.0,1.14*w,.80+belly,0),(2.6,1.10*w,.80+belly,0),(3.3,1.12*w,.78+belly,0),(4.1,1.27*w,.76,0),(4.65,1.36*w,.70,0),(4.95,1.26*w,.62,.02),(5.15,.92*w,.52,.05),(5.32,.56*w,.46,.06),(5.42,.46*w,.42,.06)]
        su=cloth('suit'+kind,K['col']);sh=cloth('shirt'+kind,K['shirt'],.75,300,.05);ti=cloth('tie'+kind,K['tie'],.38,160,.08);b.su,b.sh=su,sh
        from scipy.interpolate import PchipInterpolator as PI
        Z=[r[0] for r in T];b.fa,b.fb,b.fy=[PI(Z,[r[i] for r in T]) for i in(1,2,3)]
        z=np.linspace(2.0,5.42,170);t=np.arange(220)/220*2*np.pi;e=2/2.5;C,Sn=np.cos(t),np.sin(t);a,d,y0=b.fa(z)[:,None],b.fb(z)[:,None],b.fy(z)[:,None]
        fold=.012*np.sin(z[:,None]*9+np.sin(t*3)*2)*ss(3.9,2.9,z)[:,None]
        X=a*np.sign(C)*np.abs(C)**e;Y=y0+d*np.sign(Sn)*np.abs(Sn)**e;Zz=np.broadcast_to(z[:,None],X.shape);fr=ss(0,-.5,Sn)[None];pull=np.exp(-((Zz-3.25-.55*np.abs(np.abs(X)-.15))/.05)**2)*ss(.12,.3,np.abs(X))*ss(1.0,.6,np.abs(X))*fr;fold=fold+.045*folds(X,Y,Zz)*ss(5.0,4.4,Zz)*(1-.55*fr*ss(3.4,3.8,Zz))+.014*pull-.02;X=X*(1+fold);Y=y0+(Y-y0)*(1+fold);mesh('jacket',np.stack([X,Y,Zz],-1).reshape(-1,3),grid_faces(170,220,True),su,parent=b.root)
        P=lambda *A,**k:b.patch(*A,**k)
        V=lambda z:np.clip((z-3.35)/1.9,0,1)
        P(lambda z:-.50*V(z)**.8-.02,lambda z:.50*V(z)**.8+.02,3.35,5.36,.012,sh,round_=0)
        tw=lambda z:min(.10+.10*ss(5.0,3.6,z),.50*V(z)**.8+.015)
        P(lambda z:-tw(z),tw,3.36,5.06,.045,ti,round_=.05)
        kv,kt=march(lambda p:ell(p,(0,0,0),(.155,.11,.15)),(-.2,)*3,(.2,)*3,20);mesh('knot',kv*np.array([1,1,1])+np.array([0,b.front(0,5.10)-.06,5.10],F),kt,ti,parent=b.root)
        for sd in(-1,1):
            inner=lambda z:.46*V(z)**.85-.01
            def outer(z):
                n=ss(4.52,4.40,z);wd=(.50*V(z)**.7+.03);return inner(z)+wd*(1-.20*gs(z,4.50,.05))*(.80+.20*n if True else 1)*ss(5.40,5.0,z)**.4
            P((lambda z:inner(z)) if sd>0 else (lambda z:-outer(z)),(lambda z:outer(z)) if sd>0 else (lambda z:-inner(z)),3.30,5.38,.055,su,thick=.045,round_=.012)
            # shirt collar wings
            ph=np.linspace(.13,np.pi,40);q=np.linspace(0,1,6);zt=5.58;lo=5.34-.30*np.exp(-((ph-.33)/.30)**2);r0,r1=.50,.66;R=(r0+(r1-r0)*q[:,None])*w**.5;zz=zt+(lo-zt)*q[:,None]
            v=np.stack([sd*np.sin(ph)*R,.02-np.cos(ph)*R*.98,zz],-1);o=mesh('collar',v.reshape(-1,3),grid_faces(6,40),sh,parent=b.root);m=o.modifiers.new('t','SOLIDIFY');m.thickness=.035
            m=o.modifiers.new('s','SUBSURF');m.render_levels=1
        nv,nt=march(lambda p:cap(p,(0,0,-.6),(0,-.02,.6),.50),(-.6,-.6,-1.2),(.6,.6,1.2),40);mesh('neck',nv+np.array([0,.05,5.45],F),nt,b.head.skm,col=np.broadcast_to(np.array(H.KIND[kind]['skin'],F)*.9,nv.shape),parent=b.root)
        P(lambda z:-.95*w,lambda z:.07-.30*ss(2.6,2.0,z)**2,2.01,3.37,.012,su,thick=.03)
        for sd in(-1,1):P((lambda z:.42) if sd>0 else (lambda z:-.92),(lambda z:.92) if sd>0 else (lambda z:-.42),2.74,2.92,.045,su,thick=.03)
        P(lambda z:.56,lambda z:.98,4.02,4.12,.035,su,thick=.025)
        bt=Mat('btn'+kind,Base_Color=(.01,.01,.012),Roughness=.3);gv,gt=march(lambda p:ell(p,(0,0,0),(.06,.03,.06)),(-.08,)*3,(.08,)*3,16)
        for z in(3.15,2.65):mesh('btn',gv+np.array([.05,b.front(.05,z)-.02,z],F),gt,bt.m,parent=b.root)
        if kind=='E':b.rosette()
        else:
            g=Mat('pin',Base_Color=(.8,.8,.82),Metallic=1.,Roughness=.25);mesh('pin',gv*np.array([1.1,.8,1.1])+np.array([.72,b.front(.72,4.62)-.12,4.62],F),gt,g.m,parent=b.root)
        # legs + shoes
        sm=Mat('shoe'+kind,Base_Color=(.012,.009,.008),Roughness=.18,Coat_Weight=.6);sv,st=march(lambda p:smax(smin(ell(p,(0,-.30,.14),(.29,.52,.22)),ell(p,(0,.12,.22),(.27,.34,.30)),.15),-(p[...,2]),.03),(-.4,-.95,-.1),(.4,.6,.6),50)
        for sd in(-1,1):
            z=np.linspace(2.35,.12,120);C=np.stack([sd*(.52*w+.03*(2.3-z)),.02+.05*np.sin(z*1.5),z],-1);r=np.interp(z,[0,.4,1.3,2.35],[.36,.33,.40,.55])*w;t=np.arange(56)/56*2*np.pi
            rr=r[:,None]*(1+.07*(folds(np.cos(t)*1.2+sd,np.sin(t)*1.2,z[:,None]*1.2,2.)-.25)+.03*np.sin(z[:,None]*13+np.sin(t)*2)*ss(1.2,.2,z)[:,None]);mesh('leg',tube(C,rr,56,np.array([1.,0,0])),grid_faces(120,56,True),su,parent=b.root)
            mesh('shoe',sv+np.array([sd*.62*w,0,0],F),st,sm.m,parent=b.root)
        # arms (world space, rebuilt each frame)
        hv,ht=handmesh();b.arm=[mesh('sleeve',np.zeros((140*48,3)),grid_faces(140,48,True),su) for _ in(0,1)];b.cuff=[mesh('cuff',np.zeros((6*24,3)),grid_faces(6,24,True),sh,sub=1) for _ in(0,1)]
        b.hand=[mesh('hand',hv*np.array([1,-sd,1],F)*1.18,ht if sd<0 else ht[:,::-1],b.head.skm,col=np.broadcast_to(np.array(H.KIND[kind]['skin'],F)*np.array([1,.9,.88],F),hv.shape)) for sd in(-1,1)]
        b.drops=[mesh('drop',gv*np.array([.8,1.6,1.25]),gt,H.shared()['tear']) for _ in range(6)]
        for o in b.drops:o.visible_shadow=False
    def front(b,x,z):
        a,d,y0=b.fa(z),b.fb(z),b.fy(z);return y0-d*np.clip(1-np.abs(np.clip(x/a,-1,1))**2.5,0,1)**(1/2.5)
    def patch(b,l,r,z0,z1,off,mat,thick=0,round_=0):
        n,m=46,14;z=np.linspace(z0,z1,n)[:,None];u=np.linspace(0,1,m)[None];L=np.array([l(q) for q in z[:,0]])[:,None];R=np.array([r(q) for q in z[:,0]])[:,None];x=L+(R-L)*u
        y=b.front(x,np.broadcast_to(z,x.shape))-off-round_*np.sin(np.pi*u)**.6;o=mesh('patch',np.stack([x,y,np.broadcast_to(z,x.shape)],-1).reshape(-1,3),grid_faces(n,m),mat,parent=b.root)
        if thick:q=o.modifiers.new('t','SOLIDIFY');q.thickness=thick;q.offset=0;q=o.modifiers.new('s','SUBSURF');q.render_levels=1
        return o
    def rosette(b):
        x0,z0=.80,4.36;y0=float(b.front(x0,z0))-.13;w=Mat('petal',Base_Color=(.80,.79,.78),Roughness=.7,Subsurface_Weight=.2,Subsurface_Scale=.05).m;V=[];T=[];n=0
        for ring,(k,R,h) in enumerate(((11,.21,0),(9,.155,.05),(7,.10,.09),(4,.05,.12))):
            for i in range(k):
                a=i/k*6.283+ring*.4;u,v=np.meshgrid(np.linspace(-1,1,7),np.linspace(0,1,6));r=R*(.35+.75*v)*(1-.10*u*u);t=a+u*.42;yy=-h-.05*v**2-.02*np.cos(u*3)*v
                V.append(np.stack([np.cos(t)*r+x0,yy+y0,np.sin(t)*r+z0],-1).reshape(-1,3));T.append(grid_faces(6,7)+n);n+=42
        o=mesh('rosette',np.concatenate(V),np.concatenate(T),w,parent=b.root);m=o.modifiers.new('t','SOLIDIFY');m.thickness=.012;m=o.modifiers.new('s','SUBSURF');m.render_levels=1
        bl=cloth('rib',(.015,.09,.55),.4);wh=cloth('ribw',(.75,.75,.74),.5)
        for sg,ln in((-.20,.62),(.10,.66)):
            for j,(o0,mt,wd) in enumerate(((-.055,bl,.045),(0,wh,.03),(.055,bl,.045))):
                q=np.linspace(0,1,14)[:,None];u=np.linspace(-1,1,3)[None];x=x0+sg*q*1.0+o0+u*wd*.62;z=z0-.10-ln*q+.04*np.abs(o0+u*wd)*0;y=b.front(x,z)-.085-.03*np.sin(q*5);mesh('ribbon',np.stack([x,np.broadcast_to(y,x.shape),np.broadcast_to(z,x.shape)],-1).reshape(-1,3),grid_faces(14,3),mt,parent=b.root)
    def place(b,x,y,yaw,lean,head,sob):
        """head: (yaw,pitch,roll) relative to the body"""
        from mathutils import Matrix,Euler
        b.root.location=(x,y,sob*.02);b.root.rotation_euler=(0,lean,yaw);b.hp.rotation_euler=Euler((head[1],head[2],head[0]),'YXZ');b.M=np.array(Matrix.Translation((x,y,sob*.02))@Euler((0,lean,yaw)).to_matrix().to_4x4())
        b.hM=b.M@np.array(Matrix.Translation(b.hp.location)@b.hp.rotation_euler.to_matrix().to_4x4())
    def w(b,p):return (b.M@np.array([*p,1.]))[:3]
    def shoulder(b,sd):return b.w((sd*1.17*b.K['w'],.03,4.78))
    def setarm(b,i,elbow,hand,palm,fdir=None):
        """i=0 character's right arm (screen left), 1 = left; palm = world normal the palm faces"""
        S0=b.shoulder((-1,1)[i]);E=np.asarray(elbow,float);h=np.asarray(hand,float);n=140;u=np.linspace(0,1,n)
        C=bez((S0,S0+(E-S0)*.85,E+(h-E)*.12,h),n);C[0]=S0+(S0-C[15])*.35;r=np.interp(u,[0,.10,.25,.5,.75,1],[.04,.43,.40,.345,.30,.265])*b.K['w']**.6;t=np.arange(48)/48*2*np.pi
        bend=1-abs(np.dot((E-S0)/np.linalg.norm(E-S0),(h-E)/np.linalg.norm(h-E)));wr=.035+.05*bend
        rr=r[:,None]*(1+wr*np.sin(u[:,None]*46+1.6*np.sin(t+i))*(gs(u,.5,.2)+.45*gs(u,.93,.10)+.3*gs(u,.12,.1))[:,None]+.02*np.sin(u[:,None]*21+t*2)+.085*(folds(np.cos(t)*1.3+i,np.sin(t)*1.3,u[:,None]*5.2,1.+i)-.25)*ss(0,.2,u)[:,None])
        ref=np.array([0,-1.,.3]);move(b.arm[i],tube(C,rr,48,ref));d=C[-1]-C[-12];d/=np.linalg.norm(d);q=np.linspace(-.12,.09,6)
        move(b.cuff[i],tube(h+q[:,None]*d,np.array([.235,.24,.24,.24,.235,.215])*b.K['w']**.5,24,ref))
        from mathutils import Matrix
        x=np.asarray(fdir,float) if fdir is not None else d;x=x/np.linalg.norm(x);z=-np.asarray(palm,float);z=z-x*(z@x);z/=np.linalg.norm(z);y=np.cross(z,x);M=np.eye(4);M[:3,0],M[:3,1],M[:3,2]=x,y,z;M[:3,3]=h+d*.16+x*.26;b.hand[i].matrix_world=Matrix(M)
    def dropfall(b,s):
        for j,o in enumerate(b.drops):
            o.hide_render=s['stream']<.9;sd=(-1,1)[j%2];u=(s['t']*.62+j*.37+(0 if b.k=='N' else .21))%1;p=(b.hM@np.array([sd*.47,-.80,-.90,1]))[:3]
            o.location=(p[0]+sd*.03,p[1]-.10-.25*u,p[2]-u*u*3.4);o.scale=(.85*(1-.5*u),)*3
# ------------------------------------------------------------------ donkey and rider (local: facing -y)
def rider():
    root=empty('mashiach');fur=Mat('fur',Roughness=.8,Sheen_Weight=.5,Subsurface_Weight=.08,Subsurface_Scale=.08);a=fur.n('ShaderNodeAttribute',attribute_name='Col');fur.l(fur.mul(a.outputs['Color'],fur.noise(5,5),.86,1.08),fur.b.inputs['Base Color']);fur.bump([(fur.noise(9,5,.6),.25,.05),(fur.noise(75,3),.35,.012)])
    W=np.array([.86,.83,.77],F);G=np.array([.30,.255,.235],F)
    def bod(p):
        q=mirror(p);d=ell(q,(0,.15,2.75),(.74,1.62,.72));d=smin(d,ell(q,(0,1.15,2.95),(.70,.72,.68)),.3);d=smin(d,ell(q,(0,-1.0,2.80),(.60,.62,.74)),.3)
        d=smin(d,cap(q,(0,-1.15,2.95),(0,-2.05,4.25),.52,.36),.3)
        for y in(-1.02,1.22):d=smin(d,cap(q,(.34,y,2.35),(.36,y,1.65),.30,.21),.2)
        return d
    v,t=march(bod,(-1,-2.8,1.3),(1,2.2,4.9),110);bv_,bt_=v,t;mesh('dbody',v,t,fur.m,col=np.broadcast_to(W,v.shape),parent=root)
    hp=empty('dhead',(0,-2.05,4.28),root)
    def hd(p):
        q=mirror(p);x=q[...,0];d=ell(q,(0,-.12,.05),(.40,.50,.46));d=smin(d,cap(q,(0,-.35,-.05),(0,-1.02,-.92),.33,.235),.2);d=smin(d,ell(q,(0,-1.12,-1.02),(.265,.26,.25)),.12)
        d=smin(d,ell(q,(.27,-.42,.12),(.13,.20,.10)),.1);d=smax(d,-ell(q,(.12,-1.36,-.98),(.05,.06,.075)),.04);d=smax(d,-cap(q,(0,-1.36,-1.19),(.22,-1.12,-1.17),.012),.03);return smax(d,-ell(q,(.385,-.42,-.03),(.09,.13,.10)),.05)
    v,t=march(hd,(-.6,-1.6,-1.5),(.6,.6,.7),110);hv_,ht_=v,t;m=ss(-.72,-1.0,v[:,2]*.75+v[:,1]*.35+.22)[:,None];m=np.maximum(m*.75,.7*gs(np.linalg.norm((np.abs(v)-np.array([.36,.44,.03]))*np.array([1,1,1]),axis=1),0,.12)[:,None]);mesh('dh',v,t,fur.m,col=W*(1-m)+G*m,parent=hp)
    ey=Mat('deye',Base_Color=(.012,.008,.006),Roughness=.04,Coat_Weight=1.).m;ev,et=march(lambda p:ell(p,(0,0,0),(.105,.125,.125)),(-.15,)*3,(.15,)*3,30)
    def ear(p):d=ell(p,(0,0,.48),(.17,.10,.52));return smax(d,-ell(p,(0,-.10,.50),(.105,.09,.42)),.03)
    av,at=march(ear,(-.25,-.2,-.1),(.25,.2,1.05),60);inn=(gs(av[:,0],0,.09)*ss(.02,-.02,av[:,1])*gs(av[:,2],.5,.35))[:,None]*.6;ec=W*(1-inn)+np.array([.55,.33,.28],F)*inn;ears=[]
    for sd in(-1,1):
        mesh('de',ev+np.array([sd*.315,-.43,-.02],F),et,ey,parent=hp);o=mesh('ear',av*1.12,at,fur.m,col=ec,parent=hp);o.location=(sd*.24,-.02,.36);o.rotation_euler=(.10,sd*.32,sd*.35);ears.append(o)
    r=np.random.default_rng(2);n=5000;u=r.random(n);R=np.stack([r.normal(size=n)*.05,-1.0-u*1.1+.40*(1-u)+.12,3.55+u*1.30],-1);mm=hairmat=H.hairmat('mane',(.62,.56,.49),.6,.4)
    k=np.linspace(0,1,7)[None,:,None];side=np.where(r.random((n,1))<.5,-1,1);P=R[:,None]+k*np.concatenate([side*.10,np.full((n,1),.14),np.full((n,1),.30)],1)[:,None]*(.6+.7*r.random((n,1,1)))+k**2*np.concatenate([side*.22,np.full((n,1),.05),np.full((n,1),-.25)],1)[:,None];strands('mane',P,.006,mm,root)
    # coat of short hair
    from bl import strands as _st
    fh=Mat('furh',Roughness=.55,Specular_IOR_Level=.3);a=fh.n('ShaderNodeAttribute',attribute_name='tone');hi=fh.n('ShaderNodeHairInfo');rp=fh.n('ShaderNodeMix',data_type='RGBA');rp.inputs[6].default_value=(.93,.89,.82,1);rp.inputs[7].default_value=(.27,.22,.20,1);fh.l(a.outputs['Fac'],rp.inputs[0]);fh.l(fh.mul(rp.outputs[2],hi.outputs['Random'],.72,1.18),fh.b.inputs['Base Color'])
    def coat(v,t,f,n,flow,par,L=.075,tone=None,keep=None):
        T=v[t];ar=np.linalg.norm(np.cross(T[:,1]-T[:,0],T[:,2]-T[:,0]),axis=1);c0=T.mean(1);ar=ar*(keep(c0) if keep else 1);i=r.choice(len(ar),n,p=ar/ar.sum());w=r.dirichlet((1,1,1),n)[...,None];p=(T[i]*w).sum(1).astype(F);nn=grad(f,p,.02)
        d=flow(p)+r.normal(size=(n,3))*.22+.25*np.stack([np.sin(p[:,1]*5+p[:,2]*7),np.sin(p[:,2]*6),np.sin(p[:,1]*8+p[:,0]*5)],-1);d=d-(d*nn).sum(1,keepdims=True)*nn;d/=np.linalg.norm(d,axis=1,keepdims=True)+1e-6;q=np.linspace(0,1,4)[None,:,None];l=(L*(.6+.8*r.random(n)))[:,None,None]
        o=_st('coat',(p[:,None]+l*q*(d[:,None]+nn[:,None]*(.55-.35*q))).astype(F),.0034,fh.m,par);at=o.data.attributes.new('tone','FLOAT','CURVE');at.data.foreach_set('value',(tone(p) if tone else np.zeros(n)).astype(F).ravel());return o
    coat(bv_,bt_,bod,110000,lambda p:np.stack([0*p[:,0],np.full(len(p),.7),np.full(len(p),-.8)],-1),root,.085)
    coat(hv_,ht_,hd,60000,lambda p:np.stack([p[:,0]*.4,p[:,1]*0+.55,np.full(len(p),.45)],-1),hp,.042,lambda p:np.clip(ss(-.72,-1.0,p[:,2]*.75+p[:,1]*.35+.22)*.8,0,1),lambda p:(np.linalg.norm(np.abs(p)-np.array([.33,.43,.0]),axis=1)>.15)*1.)
    # legs
    legs=[];hf=np.array([.09,.075,.065],F)
    lf_=lambda p:smin(cap(p,(0,0,0),(0,0,-.80),.215,.135),ell(p,(0,-.01,-.80),(.15,.155,.17)),.08);dn=lambda p:np.stack([0*p[:,0],0*p[:,0]+.1,0*p[:,0]-1],-1)
    lv,lt=march(lf_,(-.3,-.3,-1.05),(.3,.3,.3),50)
    def low(p):return smin(smin(cap(p,(0,0,0),(0,.02,-.62),.125,.095),ell(p,(0,.0,-.66),(.125,.13,.12)),.06),cap(p,(0,-.02,-.72),(0,-.10,-.86),.10,.13),.05)
    wv,wt=march(low,(-.25,-.35,-1.05),(.25,.25,.2),60);wv[:,2]=np.maximum(wv[:,2],-.98);c=ss(-.74,-.80,wv[:,2])[:,None];wc=W*(1-c)+hf*c
    for x,y,ph in((.36,-1.02,0),(-.36,-1.02,np.pi),(.36,1.24,-np.pi/2),(-.36,1.24,np.pi/2)):
        a=empty('hip',(x,y,1.86),root);mesh('ul',lv,lt,fur.m,col=np.broadcast_to(W,lv.shape),parent=a);coat(lv,lt,lf_,9000,dn,a,.06);b=empty('knee',(0,0,-.86),a);mesh('ll',wv,wt,fur.m,col=wc,parent=b);coat(wv,wt,low,8000,dn,b,.045,None,lambda p:(p[:,2]>-.70)*1.);legs.append((a,b,ph,y>0))
    # tack
    le=Mat('leather',Base_Color=(.20,.075,.025),Roughness=.45);le=le.m
    def strap(pts,rad=.032,par=hp,cl=True):
        c=np.array(pts,float);n=len(c);mesh('strap',tube(c,np.full(n,rad),8,np.array([.3,.2,1.]))if not cl else tube(np.vstack([c,c[:1]]),np.full(n+1,rad),8,np.array([.3,.2,1.])),grid_faces(n+(1 if cl else 0),8,True),le,parent=par,sub=1)
    def ring(c,nrm,f,R=1.0,n=40):
        nrm=np.array(nrm,float);nrm/=np.linalg.norm(nrm);a=np.cross(nrm,[1,0,0]);a/=np.linalg.norm(a);b=np.array([1.,0,0]);t=np.arange(n)/n*2*np.pi;d=(np.cos(t)[:,None]*b+np.sin(t)[:,None]*a);p=(np.array(c)+d*R).astype(F)
        for _ in range(30):p=p-d.astype(F)*np.clip(f(p)-.012,-.2,.3)[:,None]*.9
        return p
    strap(ring((0,-.80,-.62),(0,-.62,-.78),hd,.7));strap(ring((0,-.05,.05),(0,-.90,.25),hd,.9))
    for sd in(-1,1):
        p=np.stack([np.full(14,sd*.7),np.linspace(-.10,-.80,14),np.linspace(.02,-.62,14)],-1).astype(F)
        for _ in range(30):p[:,0]-=sd*np.clip(hd(p)-.012,-.2,.3)*.9
        strap(p,cl=False)
        q=np.linspace(0,1,24);z=np.stack([sd*(.33+.20*np.sin(q*np.pi)-.18*q),-2.85+2.0*q,3.66+1.15*q-.55*np.sin(q*np.pi)],-1);strap(z,.026,root,False)
    # clothes
    def robe(p):
        q=mirror(p);x,y,z=q[...,0],q[...,1],q[...,2];d=cap(q,(0,.12,3.7),(0,.02,5.15),.60,.50);d=smin(d,cap(q,(.42,.0,5.12),(.80,-.05,4.85),.27,.30),.25)
        d=smin(d,cap(q,(.35,0,3.62),(1.02,-.55,3.05),.52,.44),.25);d=smin(d,cap(q,(1.02,-.52,3.05),(1.08,-.30,1.70),.44,.60),.25)      # draped legs
        an=np.arctan2(y+.35,x-1.04);d=smax(d,1.52+.06*np.sin(an*5)-z,.04)
        return d+.075*np.sin(an*9+z*.9+np.sin(z*2)*.6)*ss(3.5,1.8,z)+.035*np.sin(z*8+x*6+np.sin(y*5)*1.5)*ss(5.2,4.0,z)*ss(2.6,3.2,z)+.050*np.maximum(0,np.sin(an*21+z*1.7+np.sin(z*3)*.8))**2*ss(3.6,2.2,z)-.05*(1-np.abs(np.sin(z*3.3+an*2.+np.sin(an*3))))**3*ss(3.9,3.0,z)
    def mantle(p):
        q=mirror(p);x,y,z=q[...,0],q[...,1],q[...,2];d=cap(q,(0,.10,4.1),(0,.05,5.18),.70,.56);d=smin(d,cap(q,(.45,.02,5.12),(.92,-.05,4.55),.33,.36),.25);d=smin(d,cap(q,(.92,-.05,4.55),(.62,-.80,4.08),.36,.34),.2)
        d=smax(d,-smin(ell(q,(0,-.95,4.4),(.30,.75,1.25)),ell(q,(0,-.35,5.9),(.42,.55,.5)),.1),.06);d=smax(d,3.62+.35*ss(-.2,-.7,y)-.25*ss(.2,.7,y)+.04*np.sin(x*12)-z,.05)
        return d+.040*np.sin(z*3+x*8+np.sin(y*4)*1.5)+.032*np.sin(x*19+z*5+y*8+np.sin(z*4))-.055*(1-np.abs(np.sin(z*2.6+x*3.4+1.4*np.sin(y*2.5+z))))**3-.035*(1-np.abs(np.sin(z*4.7-x*5+1.2*np.sin(y*3))))**3
    ln=cloth('linen',(.70,.63,.52),.9,120,.10);v,t=march(robe,(-1.8,-1.3,1.2),(1.8,1.0,5.8),230);mesh('robe',v,t,ln,parent=root)
    wl=Mat('tallit',Roughness=.9,Sheen_Weight=.4);a=wl.n('ShaderNodeAttribute',attribute_name='Col');wl.l(a.outputs['Color'],wl.b.inputs['Base Color']);wl.bump([(wl.noise(2.5,3),.2,.08),(wl.noise(130,1),.2,.005)])
    v,t=march(mantle,(-1.6,-1.4,3.2),(1.6,1.0,5.9),200);x=np.abs(v[:,0]);b=v[:,2]-(3.62+.35*ss(-.2,-.7,v[:,1])-.25*ss(.2,.7,v[:,1])+.04*np.sin(x*12));st=sum(ss(w,w-.012,np.abs(b-c)) for c,w in((.14,.035),(.26,.065),(.38,.035)))
    st=np.clip(st,0,1)[:,None];mesh('tallit',v,t,wl.m,col=np.array([.80,.75,.66],F)*(1-st)+np.array([.03,.085,.30],F)*st,parent=root)
    n=700;i=r.choice(np.where(b<.03)[0],n);k=np.linspace(0,1,5)[None,:,None];strands('fringe',v[i][:,None]+k*np.array([0,0,-.20])+k*r.normal(size=(n,1,3))*.025,.007,H.hairmat('fr',(.75,.7,.6)),root)
    sk=Mat('mskin',Base_Color=(.60,.35,.21),Roughness=.5,Subsurface_Weight=.15,Subsurface_Scale=.08).m;hv,ht=handmesh();fv=hv.copy()
    for sd in(-1,1):
        q=hv*np.array([1,-sd,1],F)*.95;c,s=np.cos(2.5),np.sin(2.5);o=mesh('hand',q,ht if sd<0 else ht[:,::-1],sk,parent=root);o.location=(sd*.40,-1.02,4.02);o.rotation_euler=(.5*sd,.55,np.pi/2*(-1)-sd*.9)
        ft,tt=march(lambda p:smin(ell(p,(0,-.18,0),(.15,.34,.10)),cap(p,(0,.10,.02),(0,.12,.35),.13),.1),(-.3,-.65,-.2),(.3,.4,.5),40);o=mesh('foot',ft,tt,sk,parent=root);o.location=(sd*1.05,-.52,1.22);o.rotation_euler=(.18,0,sd*.25)
        so,sw=march(lambda p:smax(ell(p,(0,-.15,-.10),(.18,.42,.30)),np.abs(p[...,2]+.10)-.035,.02),(-.3,-.65,-.2),(.3,.4,.1),40);o=mesh('sole',so,sw,le,parent=root);o.location=(sd*1.05,-.52,1.20);o.rotation_euler=(.18,0,sd*.25)
    hd2=empty('mhead',(0,-.12,6.32),root);h=H.Head('M',hd2,6);h.pose({**H.NEUTRAL,'open':.85,'ms':.35,'raise_':.25});hd2.scale=(.86,)*3
    def update(t,loc,yaw):
        ph=t*4.6;root.location=(*loc,.05*abs(np.sin(ph)));root.rotation_euler=(.012*np.sin(ph*2),.018*np.sin(ph),yaw)
        for a,b,p,hind in legs:
            a.rotation_euler=(-.40*np.sin(ph+p),0,0);b.rotation_euler=((.75 if True else 0)*max(0,np.cos(ph+p))**1.3,0,0)
        hp.rotation_euler=(.05+.05*np.sin(ph*2+.6),0,.05*np.sin(t*.9));hd2.rotation_euler=(.03*np.sin(ph*2),0,.04*np.sin(t*.7))
        for o,sd in zip(ears,(-1,1)):o.rotation_euler=(.10+.05*np.sin(ph*2+sd),sd*(.32+.10*np.sin(t*2.1+sd)),sd*.35)
    return root,update
