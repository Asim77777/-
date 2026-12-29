"""Small signed-distance toolkit used to sculpt the characters."""
import numpy as np
F=np.float32
def ss(a,b,x):
    x=np.clip((x-a)/(b-a),0,1);return x*x*(3-2*x)
def gs(x,c,s):return np.exp(-((x-c)/s)**2)
def ell(p,c,r):
    c=np.asarray(c,F);r=np.asarray(r,F);q=(p-c)/r;k0=np.sqrt((q*q).sum(-1))+1e-6;g=q/r;k1=np.sqrt((g*g).sum(-1))+1e-6
    return k0*(k0-1)/k1
def cap(p,a,b,ra,rb=None):
    a=np.asarray(a,F);b=np.asarray(b,F);rb=ra if rb is None else rb;pa=p-a;ba=b-a
    h=np.clip(pa@ba/(ba@ba),0,1);d=pa-h[...,None]*ba
    return np.sqrt((d*d).sum(-1))-(ra+(rb-ra)*h)
def smin(a,b,k):
    h=np.maximum(k-np.abs(a-b),0)/k;return np.minimum(a,b)-h*h*k*.25
def smax(a,b,k):return -smin(-a,-b,k)
def mirror(p):
    q=p.copy();q[...,0]=np.abs(q[...,0]);return q
def grad(f,p,e=.004):
    g=np.stack([f(p+np.eye(3,dtype=F)[i]*e)-f(p-np.eye(3,dtype=F)[i]*e) for i in range(3)],-1)
    return g/(np.linalg.norm(g,axis=-1,keepdims=True)+1e-9)
def march(f,lo,hi,n):
    """Marching cubes; n = voxels along the longest side."""
    from skimage.measure import marching_cubes
    lo=np.array(lo,F);hi=np.array(hi,F);h=(hi-lo).max()/n;ax=[np.arange(lo[i],hi[i]+h,h,dtype=F) for i in range(3)]
    G=np.stack(np.meshgrid(*ax,indexing='ij'),-1);v=np.stack([f(G[i]) for i in range(len(ax[0]))])
    a,t,_,_=marching_cubes(v,0,spacing=(h,h,h));return a+lo,t[:,::-1]
