"""Original 20 s cue: hushed strings -> light breaks -> swell and choir on the hug. python3 music.py out.wav"""
import sys,wave,numpy as np
SR=48000;D=20;N=SR*D;t=np.arange(N)/SR;rng=np.random.default_rng(4);L=np.zeros(N);R=np.zeros(N)
f=lambda m:440*2**((m-69)/12)
def env(a,b,at,rl):return np.clip((t-a)/at,0,1)**1.5*np.clip((b+rl-t)/rl,0,1)**1.5
def add(x,p=0):
    global L,R;L+=x*np.cos((p+1)*np.pi/4);R+=x*np.sin((p+1)*np.pi/4)
def strings(m,a,b,g,bright,p=0,at=.9,rl=1.3):
    e=env(a,b,at,rl)
    for d in(-.06,.0,.07):
        ph=2*np.pi*np.cumsum(f(m+d)*(1+.0028*np.sin(2*np.pi*5.1*t+m+d*30)))/SR+rng.uniform(0,6)
        add(sum(np.sin(k*ph)/k**(2.5-bright) for k in range(1,9))*e*g/3,p+d*5)
def choir(m,a,b,g,p=0):
    e=env(a,b,1.1,1.4);ph=2*np.pi*np.cumsum(f(m)*(1+.004*np.sin(2*np.pi*4.7*t+m)))/SR
    x=0
    for k in range(1,14):
        h=f(m)*k;x=x+np.sin(k*ph+k)*(np.exp(-((h-750)/260)**2)+.6*np.exp(-((h-1150)/220)**2)+.12/k)
    add(x*e*g,p)
def bell(m,a,g,p=0):
    u=np.clip(t-a,0,None);on=(t>=a)
    add(on*sum(w*np.sin(2*np.pi*f(m)*r*u)*np.exp(-u*q) for r,w,q in((1,1,1.6),(2.0,.45,2.6),(3.01,.2,4.5),(5.4,.08,8)))*np.clip(u/.004,0,1)*g,p)
# chords: (start,end,notes,bass,gain,brightness)
C=[(0,4.1,[62,65,69],38,.05,.1),(4.1,6.6,[62,65,70],34,.10,.5),(6.6,9.2,[60,65,69,72],41,.12,.7),(9.2,11.4,[62,67,70],43,.10,.5),
   (11.4,13.2,[61,64,69,73],45,.12,.7),(13.2,15.4,[62,66,69,74],38,.17,1.0),(15.4,16.9,[62,67,71,74],43,.17,1.0),(16.9,18.0,[61,64,69,76],45,.17,1.0),(18.0,19.0,[62,66,69,74,78],38,.17,1.0)]
for a,b,ns,bs,g,br in C:
    for i,m in enumerate(ns):strings(m,a,b,g,br,(i/len(ns)-.4)*1.1)
    strings(bs,a,b,g*1.3,br*.6);strings(bs+12,a,b,g*.7,br*.6,-.3)
    if a>=4:[choir(m+(12 if a>=13 else 0),a,b,g*.55,p) for m,p in zip(ns[-3:],(-.6,0,.6))]
# melody: violin line
for m,a,b in((69,6.8,7.7),(72,7.7,8.5),(77,8.5,9.4),(74,9.6,10.5),(70,10.5,11.3),(73,11.5,12.3),(76,12.3,13.1),(78,13.3,14.4),(81,14.4,15.4),(79,15.5,16.2),(78,16.2,16.9),(76,16.9,17.9),(78,17.9,19.0)):
    strings(m,a,b,.13 if a<13 else .19,.9,.25,.18,.5)
for m,a in((86,4.5),(89,4.75),(94,5.0),(81,6.7),(84,7.2),(89,7.7),(93,8.2),(82,10),(86,10.5),(85,12),(90,13.4),(93,13.7),(98,14.0),(93,15.6),(95,15.9),(98,16.4),(97,17.2),(98,18.1),(102,18.4),(105,18.7)):bell(m,a,.045,rng.uniform(-.7,.7))
# timpani on the light and on the hug, donkey hoofs, dawn wind
for a,g,m in((4.5,.35,34),(13.3,.6,38),(13.75,.3,38),(18.05,.45,38)):
    u=np.clip(t-a,0,None);add((t>=a)*np.sin(2*np.pi*f(m)*(u+.012*(1-np.exp(-u*30))))*np.exp(-u*2.6)*g)
u=np.clip(t-12,0,1.3);nz=rng.normal(size=N);nz=nz-np.convolve(nz,np.ones(6)/6,'same');add(nz*(u/1.3)**3*np.where(t<13.3,1,np.exp(-np.clip(t-13.3,0,None)*2))*.05)
k=0
while(a:=k*np.pi/2/4.4)<9.8:
    v=np.clip((a-5.6)/1,0,1)*np.clip((9.8-a)/1,0,1)
    if v>0:
        i=int(a*SR);n=int(.07*SR);q=np.arange(n)/SR;s=(np.sin(2*np.pi*(430+60*(k%2))*q)*.7+rng.normal(size=n)*.25)*np.exp(-q*75)*.1*v;L[i:i+n]+=s;R[i:i+n]+=s*.8
    k+=1
w=np.fft.irfft(np.fft.rfft(rng.normal(size=N))*np.exp(-((np.fft.rfftfreq(N,1/SR)-420)/260)**2),N);add(w/np.abs(w).max()*.06*(1-np.clip((t-3)/4,0,1))*(.7+.3*np.sin(t*1.3)))
# hall reverb
n=int(2.6*SR);q=np.arange(n)/SR;out=[]
for x in(L,R):
    ir=rng.normal(size=n)*np.exp(-q*2.3)*np.clip(q/.02,0,1);ir=np.convolve(ir,np.ones(5)/5,'same');ir/=np.sqrt((ir**2).sum())
    M=1<<int(np.ceil(np.log2(N+n)));wet=np.fft.irfft(np.fft.rfft(x,M)*np.fft.rfft(ir,M),M)[:N];out.append(x*.75+wet*.4)
m=np.stack(out,1);m*=(np.clip(t/.4,0,1)*np.clip((20-t)/1.1,0,1))[:,None]
m=np.tanh(m/np.abs(m).max()*1.35);m*=.84/np.abs(m).max()
o=wave.open(sys.argv[1],'wb');o.setnchannels(2);o.setsampwidth(2);o.setframerate(SR);o.writeframes((m*32767).astype('<i2').tobytes())
