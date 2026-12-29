"""python grade.py <frames dir> <out dir> : temporal clean-up, 2x upscale, motion blur, light rays, bloom, colour, grain"""
import sys,os,glob,cv2,numpy as np
from concurrent.futures import ProcessPoolExecutor
SRC,OUT=sys.argv[1:3];fs=sorted(glob.glob(SRC+'/f*.png'))
rd=lambda f:cv2.imread(f).astype(np.float32)/255
def idx(f):return int(os.path.basename(f)[1:5])
def sm(a,b,x):x=np.clip((x-a)/(b-a),0,1);return x*x*(3-2*x)
def shutter(I,V,C,X,Y):
    # 180-degree shutter: V = pixels per frame, C = how far each vector can be trusted; gaps are filled from their surroundings
    N=np.zeros_like(V);w=np.zeros_like(C)
    for s,k in((3,1.),(25,.02),(120,.0004)):
        N+=k*cv2.GaussianBlur(V*C[...,None],(0,0),s);w+=k*cv2.GaussianBlur(C,(0,0),s)
    V=N/(w[...,None]+1e-9);n=int(np.clip(np.hypot(V[...,0],V[...,1]).max()*.5,1,48))
    if n<2:return I
    A=np.zeros_like(I);V=V.astype(np.float32)
    for q in((np.arange(n)+.5)/n*.5-.25).tolist():A+=cv2.remap(I,X+V[...,0]*q,Y+V[...,1]*q,cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE)
    return A/n
def one(i):
    cv2.setNumThreads(1);f=fs[i];I=rd(f);h,w=I.shape[:2];g=lambda a:cv2.cvtColor((a*255).astype(np.uint8),cv2.COLOR_BGR2GRAY);acc=I.copy();W=np.ones((h,w,1),np.float32)
    X,Y=np.meshgrid(np.arange(w,dtype=np.float32),np.arange(h,dtype=np.float32));D=cv2.DISOpticalFlow_create(cv2.DISOPTICAL_FLOW_PRESET_MEDIUM);V=np.zeros((h,w,2),np.float32);C=np.zeros((h,w),np.float32)
    for j in(i-2,i-1,i+1,i+2):
        if 0<=j<len(fs) and abs(idx(fs[j])-idx(f))<=2:
            J=rd(fs[j]);fl=D.calc(g(I),g(J),None);K=cv2.remap(J,X+fl[...,0],Y+fl[...,1],cv2.INTER_CUBIC,borderMode=cv2.BORDER_REPLICATE)
            d=cv2.GaussianBlur(np.abs(K-I).max(-1),(0,0),1.6);q=(np.exp(-(d/.028)**2)*(.8 if abs(i-j)==1 else .5))[...,None];acc+=K*q;W+=q
            if abs(i-j)==1:c=np.exp(-(d/.06)**2)+1e-6;V+=fl*(j-i)*c[...,None];C+=c
    I=np.clip(shutter(np.clip(acc/W,0,1),V/(C[...,None]+1e-9),np.minimum(C,1),X,Y),0,1);t=idx(f)/24
    B=cv2.resize(I,(w*2,h*2),interpolation=cv2.INTER_LANCZOS4);B=np.clip(B+.55*(B-cv2.GaussianBlur(B,(0,0),1.5)),0,1);H_,W_=B.shape[:2];s=W_/1080
    # light shafts and bloom from the brightest, warmest areas (the sun)
    L=cv2.resize(I,(135*2,240*2),interpolation=cv2.INTER_AREA);br=L.min(-1);m=sm(.80,.97,br)[...,None]*L;hh,ww=br.shape;v=sm(.93,.99,br);
    if v.sum()>30:
        yy,xx=np.mgrid[:hh,:ww];up=v*(yy<hh*.45);k=up.sum()
        if k>30:
            cx,cy=(xx*up).sum()/k,(yy*up).sum()/k;ray=np.zeros_like(m);a=m*(yy<hh*.5)[...,None]
            for q in np.linspace(1,3.2,36):
                M=np.float32([[q,0,cx*(1-q)],[0,q,cy*(1-q)]]);ray+=cv2.warpAffine(a.astype(np.float32),M,(ww,hh))*(1-(q-1)/2.4)
            ray=cv2.GaussianBlur(ray/36,(0,0),1.5);B=1-(1-B)*(1-np.clip(cv2.resize(ray,(W_,H_),interpolation=cv2.INTER_CUBIC),0,1)*np.float32([.30,.55,.85])*.9)
    bl=cv2.resize(cv2.GaussianBlur(m,(0,0),5)+.8*cv2.GaussianBlur(m,(0,0),16),(W_,H_));B=1-(1-B)*(1-np.clip(bl,0,1)*np.float32([.18,.30,.42]))
    # grade: filmic contrast, warm highlights, teal shadows, saturation
    y=(B@np.float32([.114,.587,.299]))[...,None];B=y+(B-y)*1.08;B=np.clip(B,0,1);B=B*(1-.42)+.42*(B*B*(3-2*B));B=np.power(np.clip(B*1.02-.012,0,1),1.06)
    y=(B@np.float32([.114,.587,.299]))[...,None];B+=np.float32([.022,.006,-.016])*(1-sm(.05,.42,y))+np.float32([-.022,.004,.016])*sm(.45,.8,y)*sm(1.,.9,y)
    yy,xx=np.mgrid[:H_,:W_];r=np.hypot((xx/W_-.5)*.85,(yy/H_-.48));B=np.clip(B,0,1);B*=(1-.30*sm(.38,.75,r))[...,None]
    n=np.random.default_rng(idx(f)).normal(size=(H_//1,W_//1)).astype(np.float32);n=cv2.GaussianBlur(n,(0,0),.8);B+=n[...,None]*.013*(1-.5*y)
    B*=sm(0,.7,t);wo=sm(19.35,19.95,t);B=B*(1-wo)+np.float32([.86,.95,1.])*wo
    cv2.imwrite(f'{OUT}/f{idx(f):04d}.jpg',np.clip(B*255,0,255).astype(np.uint8),[1,96])
if __name__=='__main__':
    os.makedirs(OUT,exist_ok=True)
    with ProcessPoolExecutor(4) as p:list(p.map(one,range(len(fs)),chunksize=4))
