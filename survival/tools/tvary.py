"""Hladké 3D tvary: trubky, koule, kameny a jejich obarvení, zápis do OBJ i pro zvířata a jednoduchý náhled."""
import math, numpy as np
from PIL import Image
def rgb(c): return np.array([int(c[i:i+2],16) for i in (0,2,4)] if isinstance(c,str) else c[:3],float)
def smooth(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
def lerp(a,b,t): t=np.asarray(t)[...,None]; return rgb(a)*(1-t)+rgb(b)*t if isinstance(a,(str,tuple)) else a*(1-t)+(rgb(b) if isinstance(b,(str,tuple)) else b)*t
def _h(x,y,z,s):
    n=(x*374761393+y*668265263+z*2147483647+s*1274126177)&0xffffffff; n=((n^(n>>13))*1274126177)&0xffffffff
    return ((n^(n>>16))&0xffff)/65535.
def noise3(P,f=1.,seed=0):
    Q=np.asarray(P,float)*f+100; i=np.floor(Q).astype(np.int64); t=Q-i; t=t*t*(3-2*t); r=0
    for a in(0,1):
        for b in(0,1):
            for c in(0,1): r=r+_h(i[...,0]+a,i[...,1]+b,i[...,2]+c,seed)*np.where(a,t[...,0],1-t[...,0])*np.where(b,t[...,1],1-t[...,1])*np.where(c,t[...,2],1-t[...,2])
    return r
def fbm3(P,f=1.,seed=0,o=3): return sum(noise3(P,f*2**k,seed+k)*.5**k for k in range(o))/(2-.5**(o-1))
def unit(v): return v/np.maximum(np.linalg.norm(v,axis=-1,keepdims=True),1e-9)
def spline(rows,sub):
    R=np.array(rows,float); n=len(R)
    if sub<2 or n<3: return R
    out=[]
    for i in range(n-1):
        a,b,c,d=R[max(i-1,0)],R[i],R[i+1],R[min(i+2,n-1)]
        for k in range(sub):
            t=k/sub; q=.5*((2*b)+(-a+c)*t+(2*a-5*b+4*c-d)*t*t+(-a+3*b-3*c+d)*t**3); q[3:]=np.maximum(q[3:],.02); out.append(q)
    out.append(R[-1]); return np.array(out)
class Grid:
    """Síť bodů i×j; P body, N normály. Sloupce obíhají dokola, řádky jdou podél tvaru."""
    def __init__(s,P,wrap=True,flip=False,up=0):
        s.P=P; n,m,_=P.shape
        dj=np.roll(P,-1,1)-np.roll(P,1,1) if False else None
        if wrap: q=np.concatenate([P[:,-2:-1],P,P[:,1:2]],1)
        else: q=np.concatenate([2*P[:,:1]-P[:,1:2],P,2*P[:,-1:]-P[:,-2:-1]],1)
        dj=q[:,2:]-q[:,:-2]; di=np.empty_like(P); di[1:-1]=P[2:]-P[:-2]; di[0]=P[1]-P[0]; di[-1]=P[-1]-P[-2]
        N=np.cross(dj,di); bad=np.linalg.norm(N,axis=-1)<1e-7
        if wrap:
            C=P[:,:-1].mean(1,keepdims=True); ax=np.gradient(C[:,0],axis=0)[:,None]
            N[bad]=0
            for r,sg in((0,-1),(n-1,1)):
                if bad[r].any(): N[r]=ax[r]*sg
            s_=np.sum(unit(N)*(P-C)); 
            if s_<0:
                keep=[r for r in(0,n-1) if bad[r].any()]; K={r:N[r].copy() for r in keep}; N=-N; s.rev=True
                for r in keep: N[r]=K[r]
            else: s.rev=False
        else: s.rev=flip; N=-N if flip else N
        s.N=unit(N)
        if up and np.sum(s.N[...,1])*up<0: s.N=-s.N; s.rev=not s.rev
    def quads(s,uv):
        """uv(i,j)->(u,v); vrací seznam čtyřúhelníků (bod, uv, normála)×4"""
        n,m,_=s.P.shape; out=[]
        for i in range(n-1):
            for j in range(m-1):
                idx=[(i,j),(i,j+1),(i+1,j+1),(i+1,j)]
                if s.rev: idx=idx[::-1]
                V=[s.P[a] for a in idx]
                if np.linalg.norm(np.cross(V[2]-V[0],V[3]-V[1]))<1e-6: continue
                out.append([(s.P[a],uv(*a),s.N[a]) for a in idx])
        return out
    def sample(s,h,w):
        n,m,_=s.P.shape; y=np.linspace(0,n-1,h); x=np.linspace(0,m-1,w); i=np.minimum(y.astype(int),n-2); j=np.minimum(x.astype(int),m-2); a=(y-i)[:,None,None]; b=(x-j)[None,:,None]
        f=lambda G:(G[i][:,j]*(1-b)+G[i][:,j+1]*b)*(1-a)+(G[i+1][:,j]*(1-b)+G[i+1][:,j+1]*b)*a
        return f(s.P),unit(f(s.N))
def tube(rows,hint=(0,1,0),seg=12,sub=2,cap=(.6,.6),power=2):
    """rows: (x,y,z,šířka,tloušťka); tloušťka míří podél hint. cap: vyklenutí konců, None = rovný řez."""
    R=spline(rows,sub); C=R[:,:3]; T=np.gradient(C,axis=0); T=unit(T); H=np.array(hint,float)
    U=unit(H-T*(T@H)[:,None]); S=np.cross(T,U); a=np.linspace(0,2*math.pi,seg+1); c,s_=np.cos(a),np.sin(a)
    c=np.sign(c)*np.abs(c)**(2/power); s_=np.sign(s_)*np.abs(s_)**(2/power)
    ring=lambda i,k,off:C[i]+T[i]*off+(S[i][None]*c[:,None]*R[i,3]+U[i][None]*s_[:,None]*R[i,4])*k
    L=[]
    r0,r1=min(R[0,3:5]),min(R[-1,3:5])
    if cap[0] is None: L+=[ring(0,1e-4,0)]
    else: L+=[ring(0,k,-r0*cap[0]*q) for k,q in((1e-4,1),(.5,.87),(.87,.5))]
    L+=[ring(i,1,0) for i in range(len(R))]
    if cap[1] is None: L+=[ring(-1,1e-4,0)]
    else: L+=[ring(-1,k,r1*cap[1]*q) for k,q in((.87,.5),(.5,.87),(1e-4,1))]
    return Grid(np.array(L))
def ball(c,r,seg=10,rings=7,bump=0,seed=0,flat=None):
    r=np.array(r if hasattr(r,'__len__') else (r,)*3,float); th=np.linspace(0,math.pi,rings); ph=np.linspace(0,2*math.pi,seg+1)
    D=np.stack([np.sin(th)[:,None]*np.cos(ph)[None],-np.cos(th)[:,None]*np.ones(seg+1)[None],np.sin(th)[:,None]*np.sin(ph)[None]],-1); D[:,-1]=D[:,0]
    k=1+bump*(fbm3(D+seed*7.3,1.3,seed,2)-.5)*2 if bump else np.ones(D.shape[:2]); P=D*k[...,None]*r
    if flat is not None: P[...,1]=np.maximum(P[...,1],flat)
    return Grid(P+np.array(c,float))
def lathe(c,prof,seg=12,up=0,wob=0,seed=0,tilt=(0,0)):
    """Rotační tvar: prof = (poloměr, výška). up: kam míří plocha u plochých tvarů."""
    a=np.linspace(0,2*math.pi,seg+1); k=1+wob*np.sin(a*3+seed)+wob*.6*np.sin(a*5+seed*2); k[-1]=k[0]; P=np.array([np.stack([np.cos(a)*r_*k,np.full(seg+1,y),np.sin(a)*r_*k],-1) for r_,y in prof],float); P[:,-1]=P[:,0]
    P[...,1]+=P[...,0]*tilt[0]+P[...,2]*tilt[1]; return Grid(P+np.array(c,float),up=up)
def strip(pts,w,seg=1,turn=(1,0,0),cup=0):
    """Zahnutý list: pás podél bodů, šířka w (číslo nebo seznam)."""
    p=np.array(pts,float); T=unit(np.gradient(p,axis=0)); t=np.array(turn,float); W=np.broadcast_to(np.array(w,float),(len(p),)); up=np.cross(T,t); return Grid(np.array([[p[i]+t*W[i]*q+up[i]*cup*abs(q)*W[i] for q in np.linspace(-1,1,seg+1)] for i in range(len(p))]),wrap=False)
def cone(a,b,r,seg=6): a,b=np.array(a,float),np.array(b,float); return tube([(*a,r,r),(*(a*.5+b*.5),r*.62,r*.62),(*b,.03,.03)],hint=(0,0,1) if abs((b-a)[2])<max(abs((b-a)[0]),abs((b-a)[1])) else (0,1,0),seg=seg,sub=1,cap=(None,None))
def prism(a,b,r,seg=6,tip=.3,turn=0):
    """Krystal s rovnými stěnami: seznam čtyřúhelníků s vlastními normálami."""
    a,b=np.array(a,float),np.array(b,float); T=unit(b-a); H=np.array((1.,0,0)) if abs(T[0])<.8 else np.array((0,0,1.)); U=unit(H-T*(T@H)); S=np.cross(T,U); L=np.linalg.norm(b-a)
    ang=[turn+i*2*math.pi/seg for i in range(seg+1)]; off=lambda k,t:a+T*L*t+(S*math.cos(ang[k])+U*math.sin(ang[k]))*r*(1-.12*t)
    q=[]
    for k in range(seg):
        A,B,C_,D=off(k,0),off(k+1,0),off(k+1,1-tip),off(k,1-tip); mid=(A+B)/2-a
        for V,uv in(([A,B,C_,D],[(k/seg,1),((k+1)/seg,1),((k+1)/seg,.3),(k/seg,.3)]),([D,C_,b,b],[(k/seg,.3),((k+1)/seg,.3),((k+.5)/seg,0),((k+.5)/seg,0)])):
            n=unit(np.cross(V[1]-V[0],V[2]-V[0])); 
            if n@mid<0: n=-n; V=V[::-1]; uv=uv[::-1]
            q.append([(v,t,n) for v,t in zip(V,uv)])
    return q
class Obj:
    """Sbírá čtyřúhelníky podle textury a zapíše je jako model bloku (jednotky 0..16)."""
    def __init__(s): s.q={}
    def add(s,tex,quads,uv=(0,0,1,1)):
        u0,v0,u1,v1=uv; s.q.setdefault(tex,[]).extend([[(p,(u0+(u1-u0)*t[0],v0+(v1-v0)*t[1]),n) for p,t,n in q] for q in quads]); return s
    def grid(s,tex,g,uv=(0,0,1,1),rep=1,both=False):
        n,m,_=g.P.shape; f=lambda i,j:(abs((j/(m-1)*rep*2)%2-1) if rep>1 else j/(m-1),i/(n-1)); q=g.quads(f); s.add(tex,q,uv)
        if both: s.add(tex,[[(p,t,-n_) for p,t,n_ in k[::-1]] for k in q],uv)
        return s
    def text(s,mtl):
        o=[f'mtllib {mtl}']; vi={};ti={};ni={}; head=[]; faces=[]
        def idx(d,pre,v,k):
            key=tuple(round(float(x),k)+0. for x in v)
            if key not in d: d[key]=len(d)+1; head.append(pre+' '+' '.join(f'{x:g}' for x in key))
            return d[key]
        for t,qs in s.q.items():
            faces+=[f'o {t}',f'usemtl {t}']
            for q in qs: faces.append('f '+' '.join(f'{idx(vi,"v",np.array(p)/16,4)}/{idx(ti,"vt",(min(max(uv[0],.002),.998),1-min(max(uv[1],.002),.998)),4)}/{idx(ni,"vn",n,3)}' for p,uv,n in q))
        return '\n'.join(o+head+faces)+'\n'
def render(quads,tex,size=64,yaw=30,pitch=20,light=(-.45,.8,.5),down=False,fit=.94,ss=3,bg=None):
    """quads: [(bod,uv,normála)×4, jméno textury]; tex: jméno→pole RGBA. Kolmý průmět se stínováním."""
    n=size*ss; y,p=math.radians(yaw),math.radians(pitch); R=np.array([[1,0,0],[0,math.cos(p),-math.sin(p)],[0,math.sin(p),math.cos(p)]])@np.array([[math.cos(y),0,math.sin(y)],[0,1,0],[-math.sin(y),0,math.cos(y)]])
    if down: R=R@np.diag([-1.,-1,1.])
    V=np.array([[v[0] for v in q] for q,_ in quads],float)@R.T; N=np.array([[v[2] for v in q] for q,_ in quads],float)@R.T; UV=np.array([[v[1] for v in q] for q,_ in quads],float)
    lo,hi=V.reshape(-1,3).min(0),V.reshape(-1,3).max(0); k=fit*n/max(hi[0]-lo[0],hi[1]-lo[1]); X=(V[...,0]-(lo[0]+hi[0])/2)*k+n/2; Y=n/2-(V[...,1]-(lo[1]+hi[1])/2)*k; Z=V[...,2]
    im=np.zeros((n,n,4)); im[...,:3]=0 if bg is None else rgb(bg); im[...,3]=0 if bg is None else 255; zb=np.full((n,n),-1e9); L=unit(np.array(light,float))
    for i,(q,t) in enumerate(quads):
        T=tex[t]; th,tw=T.shape[:2]
        for tri in((0,1,2),(0,2,3)):
            x,yy,z=X[i][list(tri)],Y[i][list(tri)],Z[i][list(tri)]; x0,x1,y0,y1=int(max(0,x.min())),int(min(n-1,x.max()+1)),int(max(0,yy.min())),int(min(n-1,yy.max()+1))
            d=(yy[1]-yy[2])*(x[0]-x[2])+(x[2]-x[1])*(yy[0]-yy[2])
            if abs(d)<1e-9 or x1<x0 or y1<y0: continue
            gy,gx=np.mgrid[y0:y1+1,x0:x1+1]+.5; a=((yy[1]-yy[2])*(gx-x[2])+(x[2]-x[1])*(gy-yy[2]))/d; b=((yy[2]-yy[0])*(gx-x[2])+(x[0]-x[2])*(gy-yy[2]))/d; c=1-a-b
            zz=a*z[0]+b*z[1]+c*z[2]; ok=(a>=-1e-4)&(b>=-1e-4)&(c>=-1e-4)&(zz>zb[y0:y1+1,x0:x1+1])
            if not ok.any(): continue
            w=np.stack([a,b,c],-1)[ok]; uv=w@UV[i][list(tri)]; col=T[np.clip((uv[:,1]*th).astype(int),0,th-1),np.clip((uv[:,0]*tw).astype(int),0,tw-1)]; vis=col[:,3]>100
            nn=unit(w@N[i][list(tri)]); nn=np.where(nn[:,2:]<0,-nn,nn) if False else nn; sh=.5+.62*np.clip(nn@L,0,1); r,cc=np.nonzero(ok); r,cc=r[vis]+y0,cc[vis]+x0
            im[r,cc,:3]=np.clip(col[vis,:3]*sh[vis,None],0,255); im[r,cc,3]=255; zb[r,cc]=zz[ok][vis]
    a=im[...,3:]/255; pm=(im[...,:3]*a).reshape(size,ss,size,ss,3).mean((1,3)); al=a.reshape(size,ss,size,ss,1).mean((1,3)); out=np.concatenate([pm/np.maximum(al,1e-6),np.where(al>.45,255,0)],-1)
    return Image.fromarray(out.astype(np.uint8),'RGBA')
