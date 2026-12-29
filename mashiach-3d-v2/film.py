"""python film.py <out dir> <w> <h> <samples> <first:last[:step] | t,t,...>   -  20 s, 24 fps, one continuous camera move"""
import sys,os,time,math,numpy as np,bpy
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from sdf import *
from bl import *
import look,world,body,head as H
from mathutils import Vector
FPS=24
def key(t,ks):
    if t<=ks[0][0]:return ks[0][1]
    for a,b in zip(ks,ks[1:]):
        if t<=b[0]:return a[1]+(b[1]-a[1])*float(ss(a[0],b[0],t))
    return ks[-1][1]
def spl(t,T,V):
    V=np.asarray(V,float);n=len(T);t=min(max(t,T[0]),T[-1]);d=[(V[i+1]-V[i])/(T[i+1]-T[i]) for i in range(n-1)]
    def m(i):
        if i in(0,n-1):return 0*V[0]
        a,b=d[i-1],d[i];return np.where(a*b<=0,0,2*a*b/np.where(np.abs(a+b)<1e-9,1,a+b))
    i=min(n-2,int(np.searchsorted(T,t,side='right'))-1);h=T[i+1]-T[i];u=(t-T[i])/h
    return (2*u**3-3*u*u+1)*V[i]+(u**3-2*u*u+u)*h*m(i)+(3*u*u-2*u**3)*V[i+1]+(u**3-u*u)*h*m(i+1)
def mpos(t):return np.array([15.2-.48*(t-4),3.6-.17*(t-4)])
MY=math.atan2(-.48,.17)   # walking direction
m1,m2=mpos(6.8),mpos(8.9)
KT=[0,4,6.8,8.9,11.0,12.4,14.4,16.6,19.0,20]
POS=[(-1.6,-17.5,5.0),(.2,-14.6,5.7),(m1[0]-11.4,m1[1]-11.2,4.2),(m2[0]-9.0,m2[1]-8.8,4.6),(-.2,-9.6,6.35),(2.0,-9.6,6.15),(.5,-13.2,5.9),(-.7,-12.2,5.9),(-5.6,-18.6,6.7),(-5.9,-19.2,6.9)]
TGT=[(0,0,4.9),(.1,0,5.7),(m1[0],m1[1],4.3),(m2[0],m2[1],4.9),(-1.12,0,6.42),(1.22,0,6.22),(.05,0,5.55),(0,0,5.75),(3.25,.6,4.6),(3.2,.6,4.6)]
LENS=[55,60,60,60,64,64,60,60,37.5,37.5]
ACT=dict(
 N=dict(by=[(0,-.30),(3.6,-.22),(5.2,.55),(12.0,.45),(13.6,.40)],hy=[(0,-.12),(1.2,-.12),(1.7,.30),(2.5,.30),(3.0,-.10),(3.7,0),(4.7,.62),(11.6,.40),(12.7,.60),(14.2,-.10),(17.2,-.10),(18.5,.22)],lx=[(0,-.4),(1.1,-.4),(1.4,.9),(2.5,.9),(2.9,-.4),(3.7,0),(4.2,.9),(11.4,.55),(12.2,.9),(17,.3),(18,.7)]),
 E=dict(by=[(0,.30),(3.8,.26),(5.3,.50),(11.8,.35),(13.6,-.42)],hy=[(0,.12),(2.2,.12),(2.7,-.35),(3.3,-.35),(3.7,.1),(4.9,.60),(11.4,.45),(12.7,-.45),(14.2,.10),(17.2,.10),(18.5,.62)],lx=[(0,.4),(2.0,.4),(2.4,-.9),(3.2,-.9),(3.6,.3),(4.3,.9),(11.2,.5),(12.1,-.8),(17,-.2),(18,.8)]))
def state(k,t):
    n=0 if k=='N' else .15;awe=float(ss(4.3,5.2,t)*(1-ss(12.4,13.4,t)));cry=float(ss(12.2,13.6,t));hug=float(ss(12.8,14.5,t));A=ACT[k]
    op=key(t,[(0,.70),(4,.70),(4.9,1.28),(11,1.12),(12.4,.95),(13.7,0),(16.9,0),(18,.80)])
    for b in((1.9,9.9,11.5) if k=='N' else (1.1,3.35,10.4,12.05)):op*=1-math.exp(-((t-b)/.075)**2)
    joy=float(ss(13.0,13.8,t)*(1-ss(16.8,17.8,t)));sob=hug*(1-.7*float(ss(16.8,18,t)))*math.sin(t*(16.5 if k=='N' else 15)+n*9)*(.5+.5*math.sin(t*3.1+n*8))**1.5
    return dict(t=t,open=op,joy=joy,look=(key(t,A['lx']),.10*awe),raise_=max(awe,.35*cry),sad=float(max(ss(9.4,11,t),cry)),pool=float(ss(9.5,10.9,t)),stream=float(ss(10.9+n*4,12.6+n*4,t)),flush=float(ss(9.5,13,t)),
     mo=max(0,key(t,[(0,0),(4.5,0),(5.3,.50),(10.2,.38),(11.2,.10),(12.4,.22),(13.8,.80),(16.8,.62),(18.2,.28)])+.10*sob),ms=key(t,[(0,-.45),(4.3,-.40),(5.2,.0),(11,.30),(13.6,1),(20,.9)])),dict(hug=hug,sob=sob,awe=awe,heart=float(ss(9.4,10.4,t+n)*(1-ss(12.3,13.2,t))),yaw=key(t,A['by']),hy=key(t,A['hy']))
def mix(a,b,u):return np.asarray(a,float)*(1-u)+np.asarray(b,float)*u
def main():
    out,w,h,smp,rng=sys.argv[1:6];s=look.scene(int(w),int(h),int(smp));os.makedirs(out,exist_ok=True);t0=time.time();s.cycles.adaptive_threshold=.06;s.cycles.max_bounces=4;s.cycles.sample_clamp_indirect=4
    sun=world.build();M=dict(N=body.Man('N'),E=body.Man('E'));_,ride=body.rider()
    key_=look.light((0,-9,8),(0,0,5),10,5,(1,.80,.62));fill=look.light((-8,-7,5),(0,0,5),10,6,(.75,.82,1.))
    mg=bpy.data.lights.new('mg','POINT');mg.energy=160;mg.color=(1,.80,.5);mg.shadow_soft_size=1.2;mo=bpy.data.objects.new('mg',mg);s.collection.objects.link(mo)
    c=bpy.data.cameras.new('c');co=bpy.data.objects.new('c',c);s.collection.objects.link(co);s.camera=co;c.dof.use_dof=True;c.clip_end=600
    if ':' in rng:q=[int(x) for x in rng.split(':')];fr=[(i,i/FPS) for i in range(*q)]
    else:fr=[(int(round(float(x)*FPS)),float(x)) for x in rng.split(',')]
    print('build',round(time.time()-t0,1),flush=True)
    for i,t in fr:
        fn=f'{out}/f{i:04d}.png'
        if os.path.exists(fn):continue
        t1=time.time();st={k:state(k,t) for k in M};hug=st['N'][1]['hug'];cam=spl(t,KT,POS);tg=spl(t,KT,TGT)
        cam=cam+np.array([math.sin(t*.9)*.05,0,math.sin(t*1.3+1)*.04])
        if os.environ.get('SHOT'):
            for k,yw,hy in(('N',.30,.16),('E',.22,.02)):st[k][1].update(yaw=yw,hy=hy,heart=0);st[k][0].update(look=(.55,.16),mo=0.,ms=.12,open=1.0 if k=='N' else 1.05,stream=.45 if k=='E' else 0.)
        for k,m in M.items():
            f,a=st[k];sd=-1 if k=='N' else 1;x=sd*(1.38+(-.36)*hug);y=(-.15 if k=='N' else .15)+(-.05 if k=='N' else .25)*hug
            br=.012*math.sin(t*1.8+sd)
            m.place(x,y,a['yaw'],-sd*.05*hug,(a['hy'],-.05*a['awe']+.05*f['sad']*(1-hug)-.03*hug+br+.025*a['sob'],-sd*.20*hug*(1-.45*float(ss(17,18.5,t)))+.03*math.sin(t*.7+sd)),a['sob'])
            near=t<4.9 or t>8.6
            if near:m.head.pose(f)
            m.dropfall(f)
        for k,m in M.items():
            f,a=st[k];o=M['E' if k=='N' else 'N'];sd=-1 if k=='N' else 1;outer=0 if k=='N' else 1
            for i_ in(0,1):
                q=(-1,1)[i_];S0=m.shoulder(q);W=m.K['w'];rest_e=m.w((q*1.52*W,.12,3.62));rest_h=m.w((q*1.42*W,-.22,2.52));e,hh,pn,fd=rest_e,rest_h,m.w((0,0,0))-m.w((q,0,0)),np.array([0,-.12,-1.])
                if i_==outer:
                    u=a['heart'];e=mix(e,m.w((q*1.55*W,-.62,3.75)),u);hh=mix(hh,m.w((q*.62,-1.16,4.18)),u);pn=mix(pn,m.w((0,1,0))-m.w((0,0,0)),u);fd=mix(fd,m.w((-q,-.05,.38))-m.w((0,0,0)),u)
                    z=(3.72 if k=='N' else 4.32)+a['sob']*.04;e=mix(e,(sd*1.75,-1.20,z-.12),hug);hh=mix(hh,(-sd*.42,-1.42,z),hug);pn=mix(pn,(0,1,0),hug);fd=mix(fd,(-sd*1,.10,.05),hug)
                else:
                    e=mix(e,(-sd*.35,1.25,4.4),hug);hh=mix(hh,o.w((-sd*.60*o.K['w'],.60,4.98)),hug);pn=mix(pn,(sd*.1,-.35,-.9),hug);fd=mix(fd,(-sd*.12,-1.,-.10),hug)
                m.setarm(i_,e,hh,pn,fd)
        mp=mpos(t);ride(t,mp,MY+math.pi/2*0+0 if False else math.atan2(-.48,.17))
        mo.location=(mp[0]+1.4,mp[1]+1.6,6.6)
        shot=os.environ.get('SHOT')            # one-off still: camera xyz, target xyz, lens, f-stop
        if shot:q=[float(x) for x in shot.split(',')];cam,tg=np.array(q[:3]),np.array(q[3:6])
        co.location=cam;look.aim(co,tg);c.lens=float(spl(t,KT,[[l] for l in LENS])[0]);c.dof.focus_distance=float(np.linalg.norm(tg-cam))-.75*(1-float(ss(17,18.5,t)))*(1 if t<5.5 or t>9.5 else .3);c.dof.aperture_fstop=key(t,[(0,.22),(5,.22),(6.6,.42),(9,.38),(11,.15),(13,.18),(17,.22),(19,.60)])
        if shot:c.lens,c.dof.aperture_fstop=q[6:8];c.dof.focus_distance=float(np.linalg.norm(tg-cam))-.6
        # dawn-cool before the light arrives, then gold
        G=float(ss(3.5,5.4,t));sun.data.energy=3.5+6.0*G;s.world.node_tree.nodes['Background'].inputs[1].default_value=.55+.35*G;s.world.node_tree.nodes['Ambient'].inputs[1].default_value=.30+.12*G
        d=(tg-cam)/np.linalg.norm(tg-cam);rt=np.array([d[1],-d[0],0]);rt/=np.linalg.norm(rt);dist=np.linalg.norm(tg-cam);S_=(dist/12)**2
        for L,off,e in((key_,rt*8.5+np.array([0,0,3.4]),380+720*G),(fill,-rt*8+np.array([0,0,1.0]),110+10*G)):
            L.location=tg-d*dist*.72+off*(dist/12);look.aim(L,tg);L.data.energy=e*S_
        s.view_settings.exposure=.05+.10*G
        s.cycles.seed=i;s.render.filepath=fn+'.tmp.png';t2=time.time();bpy.ops.render.render(write_still=True);os.replace(fn+'.tmp.png',fn);print('frame',i,'prep',round(t2-t1,1),'render',round(time.time()-t2,1),flush=True)
if __name__=="__main__":main()
