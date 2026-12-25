"""Kreslení textur: povrchy 64×64 počítané z přírodních vzorů a rostliny kreslené po listech. Souřadnice kresby jsou 0..16."""
import math, random, os, numpy as np
from PIL import Image, ImageDraw
from tvary import rgb, smooth, unit
R=64; SS=4
def h(c): return tuple(int(c[i:i+2],16) for i in (0,2,4)) if isinstance(c,str) else tuple(int(v) for v in c[:3])
def sh(c,e): return tuple(max(0,min(255,int(v+e))) for v in h(c))
def mix(a,b,t): a,b=h(a),h(b); return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
def ramp(t,cs):
    cs=np.array([h(c) for c in cs],float); q=np.clip(t,0,1)*(len(cs)-1); i=np.minimum(q.astype(int),len(cs)-2); f=(q-i)[...,None]; return cs[i]*(1-f)+cs[i+1]*f
def noise(seed,fx,fy,n=R,o=4):
    """Šum, který na okrajích navazuje."""
    rng=np.random.default_rng(seed); r=np.zeros((n,n)); w=0
    for k in range(o):
        a,b=fx*2**k,fy*2**k
        if max(a,b)>n: break
        g=rng.random((b,a)); y,x=np.arange(n)*b/n,np.arange(n)*a/n; i,j=y.astype(int),x.astype(int); u,v=(y-i)[:,None],(x-j)[None]; u,v=u*u*(3-2*u),v*v*(3-2*v)
        r+=.5**k*((g[i][:,j]*(1-v)+g[i][:,(j+1)%a]*v)*(1-u)+(g[(i+1)%b][:,j]*(1-v)+g[(i+1)%b][:,(j+1)%a]*v)*u); w+=.5**k
    r/=w; return (r-r.min())/(r.max()-r.min()+1e-9)
def cells(seed,count,n=R,ax=1.,ay=1.,warp=0.):
    """Buňky (kameny, šupiny): vzdálenost k okraji, číslo buňky, poloha v buňce."""
    rng=np.random.default_rng(seed); k=max(1,int(round(math.sqrt(count)))); gx,gy=np.meshgrid(range(k),range(k)); p=np.stack([(gx+.15+.7*rng.random((k,k)))/k,(gy+.15+.7*rng.random((k,k)))/k],-1).reshape(-1,2)*n
    y,x=np.mgrid[0:n,0:n].astype(float)
    if warp: x=x+(noise(seed+1,4,4,n)-.5)*warp; y=y+(noise(seed+2,4,4,n)-.5)*warp
    dx=(x[...,None]-p[:,0]+n/2)%n-n/2; dy=(y[...,None]-p[:,1]+n/2)%n-n/2; d=np.hypot(dx*ax,dy*ay); o=np.argsort(d,-1); a=np.take_along_axis(d,o[...,:1],-1)[...,0]; b=np.take_along_axis(d,o[...,1:2],-1)[...,0]; i=o[...,0]
    t=lambda q:np.take_along_axis(q,i[...,None],-1)[...,0]
    return b-a,i,t(dx),t(dy),rng.random(len(p))
def relief(H,k=1.,light=(-.55,-.75,.6)):
    gx=(np.roll(H,-1,1)-np.roll(H,1,1))*k; gy=(np.roll(H,-1,0)-np.roll(H,1,0))*k; N=unit(np.stack([-gx,-gy,np.ones_like(H)],-1)); return N@unit(np.array(light))/.52
class T:
    """Hotová textura."""
    def __init__(s,a,alpha=None): a=np.clip(a,0,255); s.a=np.concatenate([a,np.full(a.shape[:2]+(1,),255.) if alpha is None else alpha[...,None]],-1)
    @property
    def im(s): return Image.fromarray(s.a.astype(np.uint8),'RGBA')
    def save(s,path): os.makedirs(os.path.dirname(path),exist_ok=True); s.im.save(path)
class C:
    """Plátno pro kreslení s vyhlazením; souřadnice 0..w odpovídají pixelům původní hry, výsledek je čtyřikrát jemnější."""
    def __init__(s,w=16,hh=None,seed=0,k=4,wrap=False): s.w,s.h=w,hh or w; s.k=k; s.q=k*SS; s.i=Image.new('RGBA',(s.w*s.q,s.h*s.q)); s.d=ImageDraw.Draw(s.i); s.r=random.Random(seed); s.wrap=wrap; s.dark=0; s._d=None
    def poly(s,pts,c,e=0):
        s._d=None; c=sh(c,e)+(255,)
        for ox in((-s.w,0,s.w) if s.wrap else (0,)):
            for oy in((-s.h,0,s.h) if s.wrap else (0,)): s.d.polygon([((x+ox)*s.q,(y+oy)*s.q) for x,y in pts],fill=c)
    def ell(s,x,y,rx,ry,c,e=0,rot=0): s.poly([(x+math.cos(a)*rx*math.cos(rot)-math.sin(a)*ry*math.sin(rot),y+math.cos(a)*rx*math.sin(rot)+math.sin(a)*ry*math.cos(rot)) for a in (i*math.pi/10 for i in range(20))],c,e)
    def p(s,x,y,c,e=0,a=255): s.ell(x+.5,y+.5,.62,.62,c,e)
    def line(s,x0,y0,x1,y1,c,c2=None,w=1): s.stem([(x0+.5,y0+.5),(x1+.5,y1+.5)],c,c2,.5*w+.12,.5*w+.12)
    def stem(s,pts,c,c2=None,w0=.4,w1=.2,light=16):
        """Zužující se stonek podél křivky."""
        q=[]; n=len(pts)
        for i in range(n-1):
            a,b,c_,d=pts[max(i-1,0)],pts[i],pts[i+1],pts[min(i+2,n-1)]
            for k in range(6):
                t=k/6; q.append(tuple(.5*(2*b[j]+(-a[j]+c_[j])*t+(2*a[j]-5*b[j]+4*c_[j]-d[j])*t*t+(-a[j]+3*b[j]-3*c_[j]+d[j])*t**3) for j in(0,1)))
        q.append(pts[-1]); m=len(q)
        for i in range(m-1):
            (x0,y0),(x1,y1)=q[i],q[i+1]; L=math.hypot(x1-x0,y1-y0) or 1; nx,ny=-(y1-y0)/L,(x1-x0)/L; a=w0+(w1-w0)*i/(m-1); b=w0+(w1-w0)*(i+1)/(m-1); col=mix(c,c2 or c,i/(m-1)); e=.06
            s.poly([(x0+nx*a,y0+ny*a),(x1+nx*b,y1+ny*b),(x1-nx*b,y1-ny*b),(x0-nx*a,y0-ny*a)],col); g=light if nx<0 or(nx==0 and ny<0) else -light
            s.poly([(x0+nx*a,y0+ny*a),(x1+nx*b,y1+ny*b),(x1+nx*b*.2,y1+ny*b*.2),(x0+nx*a*.2,y0+ny*a*.2)],col,g)
        return q
    def leaf(s,x,y,L,W,ang,c,e=0,shape='oval',vein=-26):
        """List ze dvou různě osvětlených polovin; ang 0 = nahoru."""
        ca,sa=math.sin(ang),-math.cos(ang); P=lambda t,q:(x+ca*L*t-sa*W*q,y+sa*L*t+ca*W*q)
        prof={'oval':[(0,0),(.12,.28),(.32,.5),(.55,.48),(.78,.28),(1,0)],'lance':[(0,0),(.15,.35),(.4,.5),(.7,.3),(1,0)],'round':[(0,.05),(.08,.35),(.3,.52),(.62,.52),(.88,.3),(1,.0)],'heart':[(.06,0),(-.05,.25),(.05,.48),(.3,.55),(.6,.38),(1,0)],'needle':[(0,.35),(.5,.5),(.85,.35),(1,0)],
              'maple':[(0,.03),(.12,.2),(.06,.5),(.3,.34),(.36,.62),(.52,.3),(.68,.36),(.72,.16),(1,0)],'oak':[(0,.05),(.15,.22),(.25,.12),(.38,.42),(.48,.22),(.62,.5),(.74,.28),(.9,.3),(1,0)],'jag':[(0,0),(.1,.3),(.2,.28),(.28,.48),(.38,.42),(.5,.5),(.6,.36),(.72,.34),(.82,.18),(1,0)]}[shape]
        up=ca*.55-sa*.0; s.poly([P(t,q) for t,q in prof]+[P(0,0)],c,e+13+6*up); s.poly([P(t,-q) for t,q in prof]+[P(0,0)],c,e-9)
        if vein: s.stem([P(0,0),P(.92,0)],sh(c,e+vein),None,.045*W+.03,.02,0)
        if vein and W>1.6:
            for t in(.25,.45,.62):
                for g in(-1,1): s.stem([P(t,0),P(t+.16,g*.32)],sh(c,e+vein*.7),None,.03*W,.01,0)
    def ball(s,x,y,r,c,spec=60,ry=None):
        ry=ry or r; s.ell(x,y,r,ry,c,-44)
        for k,e in((.86,-18),(.68,2),(.48,18)): s.ell(x-r*(1-k)*.45,y-ry*(1-k)*.55,r*k,ry*k,c,e)
        if spec: s.ell(x-r*.34,y-ry*.4,r*.17,ry*.15,c,spec+60)
    def blob(s,x,y,rx,ry,c,n=6,light=22):
        x,y=x+.5,y+.5; rx+=.35; ry+=.35; s.ell(x,y,rx,ry,c,-light)
        for k,e in((.9,-.45),(.75,0),(.55,.45),(.35,.8)): s.ell(x-rx*(1-k)*.45,y-ry*(1-k)*.5,rx*k,ry*k,c,light*e)
        for _ in range(int(rx*ry*n*.25)):
            a=s.r.random()*6.28; q=math.sqrt(s.r.random())*.85; s.ell(x+math.cos(a)*q*rx,y+math.sin(a)*q*ry,.28,.22,c,s.r.randint(-n*2,n*2)+light*(-math.cos(a)*q*.5-math.sin(a)*q*.6))
    def noise(s,cs,n=6):
        for _ in range(s.w*s.h): s.ell(s.r.random()*s.w,s.r.random()*s.h,1,1,s.r.choice(cs),s.r.randint(-n,n))
        s.d.rectangle((0,0,0,0),fill=s.i.getpixel((1,1)))
    def outline(s,k=.45): s.dark=k
    def arr(s):
        a=np.asarray(s.i,float); n=SS; H,W=a.shape[:2]; al=a[...,3:]/255; m=lambda q:q.reshape(H//n,n,W//n,n,-1).mean((1,3)); A=m(al); c=m(a[...,:3]*al)/np.maximum(A,1e-6); on=A[...,0]>.42
        if s.dark:
            e=np.zeros_like(on)
            for ax in(0,1):
                for d in(1,-1): e|=~np.roll(on,d,ax)
            c=np.where((e&on)[...,None],c*(s.dark+.25),c)
        if on.any(): c[~on]=c[on].mean(0)   # průhledná místa nesou barvu rostliny, v dálce pak netmavne okraj
        return np.concatenate([c,np.where(on,255.,0)[...,None]],-1)
    @property
    def im(s): return Image.fromarray(np.clip(s.arr(),0,255).astype(np.uint8),'RGBA')
    def grain(s,k=.05): s.g=k; return s
    def save(s,path): os.makedirs(os.path.dirname(path),exist_ok=True); s.im.save(path)
# --- dřevo ---
def bark(seed,cs,style='v'):
    n=noise(seed,3,2); f=noise(seed+3,16,8,o=3); x=np.arange(R)[None]/R*2*math.pi
    if style=='v':
        H=1-np.abs(np.sin(x*3.5+(noise(seed+1,3,3)-.5)*9)); H=.6*(1-H)**.7+.4*noise(seed+2,12,2,o=3); c=ramp(H*.85+f*.2-.05,[sh(cs[2],-30),cs[2],cs[1],cs[0],sh(cs[0],16)]); k=1.9
    elif style=='plates':
        e,i,_,_,v=cells(seed,20,ax=1.5,ay=.62,warp=14); H=smooth(.3,5,e); c=ramp(.25+.5*v[i]+.35*(f-.5),[cs[2],cs[1],cs[0],sh(cs[0],20)])*(.62+.38*H)[...,None]; H=H*.7+f*.3; k=.9
    else:
        H=.75*n+.25*f; c=ramp(H,[cs[2],cs[1],cs[0],sh(cs[0],14)]); l=smooth(.7,.8,noise(seed+5,4,24,o=2)); c=c*(1-.24*l)[...,None]; H=H-l*.12; k=1.6
    m=smooth(.66,.84,noise(seed+8,4,3))*.4; c=c*(1-m[...,None])+rgb('6f7d4a')*m[...,None]
    return T(c*(relief(H,k)[...,None]*.75+.25)*(.93+.14*f[...,None]))
def rings(seed,wood,brk):
    y,x=np.mgrid[0:R,0:R]-R/2+.5; n=noise(seed,4,4); r=np.hypot(x,y)*.55+np.maximum(abs(x),abs(y))*.5+(n-.5)*5; c=ramp(.5+.5*np.sin(r*1.05+(noise(seed+1,2,2)-.5)*5)*.8+(noise(seed+2,12,12)-.5)*.4,[sh(wood,-34),wood,sh(wood,14)]); c=c*(1.05-.012*r)[...,None]
    a=np.arctan2(y,x)
    for k in range(5): q=random.Random(seed+k).uniform(-3.1,3.1); c=c*(1-.4*smooth(.05,.0,np.abs((a-q+.05*np.sin(r*.6)+3.14)%6.28-3.14))*(r>4)*(r<24))[...,None]
    b=smooth(28.2,29.4,np.maximum(abs(x),abs(y))+(n-.5)*3); bk=bark(seed+4,[sh(brk,12),brk,sh(brk,-20)]).a[...,:3]*.85
    return T(c*(1-b[...,None])+bk*b[...,None])
def grain(seed,wood,n=R,fy=1.,knots=2):
    y,x=np.mgrid[0:n,0:n].astype(float); r=random.Random(seed); w=(noise(seed,2,3,n)-.5)*16
    for _ in range(knots):
        kx,ky,q=r.uniform(8,n-8),r.uniform(8,n-8),r.uniform(3,5); d=np.hypot((x-kx)*1.,(y-ky)*.45); w+=np.sign(x-kx)*8*np.exp(-(d/q)**2)
    g=.5+.5*np.sin((x+w)*.95); t=.45*g+.35*noise(seed+1,20,2,n,3)+.2*noise(seed+2,32,6,n,2); return ramp(t,[sh(wood,-30),sh(wood,-8),sh(wood,6),sh(wood,18)])
def stripped(seed,wood): c=grain(seed,wood); return T(c*(.94+.1*noise(seed+4,3,2))[...,None])
def planks(seed,wood):
    out=np.zeros((R,R,3)); r=random.Random(seed)
    for row in range(4):
        g=np.rot90(grain(seed+row*7,sh(wood,r.randint(-9,9)),knots=1 if row%2 else 0))[row*16:row*16+16].copy(); cut=(13,45,26,56)[row]
        yy=np.arange(16); g*=np.where(yy==0,1.13,np.where(yy==15,.5,np.where(yy==14,.8,1.)))[:,None,None]; g[:15,cut]*=.5; g[:15,(cut+1)%R]*=1.1
        for nx in((cut-4)%R,(cut+5)%R): g[4:6,nx:nx+2]*=.45; g[11:13,nx:nx+2]*=.45
        out[row*16:row*16+16]=g
    return T(out)
def panel_(c,x0,y0,x1,y1,sunk):
    """Vyvýšené nebo zapuštěné pole s hranami."""
    a,b=(.62,1.2) if sunk else (1.18,.62)
    c[y0:y0+2,x0:x1]*=a; c[y0:y1,x0:x0+2]*=a; c[y1-2:y1,x0:x1]*=b; c[y0:y1,x1-2:x1]*=b
def door(seed,wood,style):
    big=np.concatenate([grain(seed,wood),grain(seed+9,wood)],0)*.97; al=np.full((128,64),255.); panel_(big,0,0,64,128,False)
    if style=='plain':
        for x in(16,32,48): big[:,x-1:x+1]*=.5; big[:,x+1:x+2]*=1.12
        for y in(20,100): big[y:y+12]=np.rot90(grain(seed+y,sh(wood,-12)))[:12]; panel_(big,0,y,64,y+12,False)
        al[34:50,14:50]=0; big[31:53,11:53]*=.8
        al[34:50,31:33]=255
    if style=='diamond':
        for y0,y1 in((70,92),(98,120)): panel_(big,9,y0,55,y1,True)
        yy,xx=np.mgrid[0:128,0:64]; d=np.abs(xx-31.5)/22+np.abs(yy-34)/26; big*=np.where((d>1)&(d<1.16),.7,1)[...,None]; al[d<1]=0; al[(d<1)&((np.abs((xx-31.5)/22-(yy-34)/26)<.07)|(np.abs((xx-31.5)/22+(yy-34)/26)<.07))]=255
    if style=='slits':
        for y0,y1 in((70,92),(98,120)): panel_(big,9,y0,29,y1,True); panel_(big,35,y0,55,y1,True)
        for x in(12,22,34,44): al[12:52,x:x+7]=0; big[10:54,x-2:x+9]*=.8
    yy,xx=np.mgrid[0:128,0:64]; k=np.hypot(xx-55,yy-66); big=np.where((k<3.2)[...,None],rgb('c8a24a')*(1.25-.12*k)[...,None],big); al[k<3.2]=255
    return T(big[:64],al[:64]),T(big[64:],al[64:])
def trapdoor(seed,wood,style):
    c=grain(seed,wood); al=np.full((R,R),255.); panel_(c,0,0,64,64,False); panel_(c,8,8,56,56,True)
    for x in(12,24,36,48): c[10:54,x-2:x]*=.6
    if style=='slits':
        for x in(14,26,38): al[14:50,x:x+7]=0
    elif style=='diamond': yy,xx=np.mgrid[0:R,0:R]; d=np.abs(xx-31.5)+np.abs(yy-31.5); al[(d<17)&(np.abs(xx-31.5)>1.5)&(np.abs(yy-31.5)>1.5)]=0
    else: al[20:30,14:50]=0; al[34:44,14:50]=0
    for y in(4,58):
        for x in(4,58): c[y:y+3,x:x+3]=rgb('5a5650')
    return T(c,al)
# --- listí a rostliny ---
LEAFY={'willow':('lance',3.6,1.),'beech':('oval',2.9,1.9),'maple':('maple',3.7,3.3),'pine':('needle',3.6,.34)}
def leafy(seed,cs,kind='beech',n=150):
    """Čtverec listí: vzadu tmavé, vepředu světlé listy, mezi nimi mezery."""
    c=C(seed=seed,wrap=True); sp,L,W=LEAFY[kind]; r=c.r; n={'pine':620,'willow':230}.get(kind,n)
    for i in range(n):
        t=i/n; x,y=r.random()*16,r.random()*16; e=-62+74*t+r.randint(-7,7); a=r.random()*6.28 if kind!='willow' else 3.14+r.gauss(0,.6); q=r.uniform(.75,1.15)
        c.leaf(x,y,L*q,W*q,a,r.choice(cs),e,sp,vein=0 if kind=='pine' or t<.35 else -18)
    return c
def tuft(seed,cs,kind):
    """Chomáč listí s volným okrajem, vyčnívá z bloku."""
    c=C(seed=seed); sp,L,W=LEAFY[kind]; r=c.r; n={'pine':420,'willow':170}.get(kind,120)
    for k in range(9): a=k*.7; c.stem([(8,8),(8+math.cos(a)*3.5,8+math.sin(a)*3.5),(8+math.cos(a+.2)*6.2,8+math.sin(a+.2)*6.2)],'5a4632',None,.16,.06)
    for i in range(n):
        t=i/n; a=r.random()*6.283; q=math.sqrt(r.random())*(7.1-L*.42)*(1-.28*t); x,y=8+math.cos(a)*q,8+math.sin(a)*q; c.leaf(x,y,L*r.uniform(.7,1.05),W*r.uniform(.7,1.05),a+1.57+r.gauss(0,.7),r.choice(cs),-46+66*t+r.randint(-7,7)-math.sin(a)*8,sp,vein=0 if kind=='pine' or t<.3 else -18)
    return c
STEM=['4f8a34','3f7429','62a042']
def twigleaves(c,q,cs,L,W,shape='oval',step=3,both=True,start=0,e=0):
    """Listy podél stonku vráceného z C.stem."""
    for n,i in enumerate(range(start,len(q)-1,step)):
        (x0,y0),(x1,y1)=q[i],q[i+1]; a=math.atan2(x1-x0,-(y1-y0))
        for g in((-1,1) if both else ((-1)**n,)): c.leaf(x0,y0,L*c.r.uniform(.8,1.1),W*c.r.uniform(.85,1.1),a+g*c.r.uniform(.8,1.2),c.r.choice(cs),e+c.r.randint(-10,10),shape)
def flower(seed,style,col,col2='f2d544',stems=3):
    c=C(seed=seed); r=c.r; dark=sh(STEM[1],-12)
    for _ in range(12): x=r.uniform(3,13); c.stem([(8+(x-8)*.4,16),(8+(x-8)*.8,13.5),(x+(x-8)*.15,r.uniform(10.5,13))],dark,STEM[0],.32,.05)
    xs={1:[8],2:[5.2,10.8],3:[3.8,8.2,12.4]}[stems]
    if style in('star','puff','drop'): xs=xs+[6,10.4]
    for i,x in enumerate(xs):
        top=[4.6,2.6,5.6,7.4,8.2][i]+(1.6 if style in('star','drop') else 0); lean=r.uniform(-.9,.9); fx=x+lean; q=c.stem([(8+(x-8)*.55,16),(x-lean*.4,(16+top)/2),(fx,top)],STEM[1],STEM[2],.3,.18)
        twigleaves(c,q[:-3],STEM,3.4 if style!='spike' else 2.6,1. if style!='puff' else 2.2,'lance' if style!='puff' else 'round',2 if style=='spike' else 3,True,1)
        if style=='spike':
            for y in np.arange(top+5.8,top-2.3,-.42):
                w=.9*math.sin(min(1,max(.12,(y-top+2.4)/4.5))*1.57)+.12
                for _ in range(4): dx=r.uniform(-w,w); c.leaf(fx+dx,y+.3,1.05,.8,dx*1.1,mix(col,col2,.5*(1-abs(dx))*r.random()),r.randint(-18,16),'round',0)
        elif style=='bell':
            c.stem([(fx,top),(fx+.6,top-1.4),(fx+2,top-1.4)],STEM[1],None,.18,.1)
            for dx,dy in((-1.6,.6),(1.7,1.2),(-1.4,3),(1.4,3.8),(2,-1),(0,-.4)):
                X,Y=fx+dx,top+dy; c.stem([(fx,Y-.9),(X*.6+fx*.4,Y-1),(X,Y-.4)],STEM[1],None,.1,.08); c.poly([(X-.5,Y-.4),(X+.5,Y-.4),(X+.85,Y+1.1),(X+1.15,Y+1.7),(X+.5,Y+1.45),(X,Y+1.8),(X-.5,Y+1.45),(X-1.15,Y+1.7),(X-.85,Y+1.1)],col,-6); c.poly([(X-.5,Y-.4),(X-.05,Y-.4),(X-.2,Y+1.4),(X-1.15,Y+1.7),(X-.85,Y+1.1)],col,24)
        elif style=='star':
            for k in range(5): a=k*1.2566+lean; c.leaf(fx,top,1.75,1.5,a,col,r.randint(-10,14),'round',-14)
            c.ell(fx,top,.55,.5,col2); c.ell(fx-.1,top-.1,.25,.22,col2,50)
        elif style=='umbel':
            for k in range(26): a=r.uniform(-1,1); X,Y=fx+a*2.7,top-1+a*a*.9+r.uniform(-.5,.4); (k<9 and c.stem([(fx,top+1.2),(X,Y+.3)],STEM[0],None,.1,.07)); c.ell(X,Y,.5,.4,col,r.randint(-26,12)); c.ell(X,Y,.14,.12,'e8c860')
        elif style=='drop':
            c.stem([(fx,top),(fx+.7,top-.8),(fx+1.4,top)],STEM[2],None,.14,.1)
            for a,e in((2.5,-14),(3.75,-6),(3.14,12)): c.leaf(fx+1.4,top-.1,2.2,1.2,a,col,e,'oval',0)
            c.ell(fx+1.4,top+.1,.35,.3,'7fae5a')
        elif style=='puff':
            for k in range(6): a=k*1.047; c.leaf(fx,top,1.7,1.4,a,col,r.randint(-20,10),'round',-22)
            c.ell(fx,top,.6,.55,col2,-30)
            for _ in range(7): c.ell(fx+r.uniform(-.6,.6),top+r.uniform(-.5,.5),.14,.14,col2,30)
    return c
def bush(seed,stage,cs,fruit=None,fc2=None,twig='6b4a2c',shape='jag',spec=55,size=.8,cluster=True):
    c=C(seed=seed); r=c.r; S=(4,8,13,14)[stage]; n=(3,5,8,8)[stage]; tips=[]
    for layer in range(2):
        for i in range(n):
            a=(i+.5)/n*2-1+r.uniform(-.12,.12); L=S*r.uniform(.75,1.05)*(1-.22*a*a); X=8+a*6.2*min(1,S/10); q=c.stem([(8+a*.8,16),(8+a*3,16-L*.55),(X,16-L*(1-.1*layer))],sh(twig,-14*(1-layer)),mix(twig,cs[0],.5),.26,.08); tips.append(q)
            twigleaves(c,q,cs,3.1*(.7 if stage==0 else 1),2.1*(.7 if stage==0 else 1),shape,2,True,2 if stage else 1,-40+40*layer+r.randint(-14,14))
    if stage>=2 and fruit:
        for k in range(7 if stage==2 else 15):
            q=r.choice(tips); x,y=q[r.randrange(5,len(q))]; x+=r.uniform(-1.2,1.2); y+=r.uniform(-.2,1.6); x=min(14.6,max(1.4,x)); y=max(1.5,y)
            if stage==2: 
                for a in range(5): c.leaf(x,y,.9,.7,a*1.256,fc2 or 'f0e8e0',r.randint(-14,8),'round',0)
                c.ell(x,y,.25,.25,'d8c060')
            elif cluster:
                for dy,m in((.75,2),(.25,3),(-.25,3),(-.65,2)):
                    for b in range(m): c.ball(x+(b-(m-1)/2)*.52,y+dy,.36,fruit,spec)
            else: c.ball(x,y,size,fruit,spec)
    return c
def blades(seed,cs,n=9,top=2,spread=3,head=None):
    c=C(seed=seed); r=c.r; n=n*4
    for i in range(n):
        t=i/n; x=8+r.uniform(-6.5,6.5); L=(16-top)*r.uniform(.45,1)*(1-abs(x-8)/16); b=(x-8)*.12*spread/3+r.uniform(-.35,.35)*spread; c.stem([(x,16.2),(x+b*.25,16-L*.6),(x+b,16-L)],sh(r.choice(cs),-46+40*t),sh(r.choice(cs),-10+26*t),.36,.03,9)
        if head and r.random()<.3: c.ell(x+b,16-L,.35,.6,head)
    return c
def lichen(seed,cs):
    c=C(seed=seed,wrap=True); r=c.r
    for _ in range(22):
        x,y,q=r.random()*16,r.random()*16,r.uniform(.8,2.3); b=r.choice(cs)
        for ring in(1,.72,.45):
            n=int(9+q*5)
            for k in range(n): a=k/n*6.283+ring*3; m=q*ring*r.uniform(.8,1.12); c.leaf(x+math.cos(a)*m*.45,y+math.sin(a)*m*.45,m*.62,m*.5,a+1.57,b,int(26*(1-ring))-10+r.randint(-9,9),'round',0)
    return c
# --- kámen, rudy, krystaly ---
def stones(seed,count,cs,ax=1.,ay=1.,gap=1.6,warp=8,dirt='4a4640'):
    e,i,dx,dy,v=cells(seed,count,ax=ax,ay=ay,warp=warp); n=noise(seed+4,8,8); H=np.sqrt(np.clip(e/9,0,1)); c=ramp(v[i]*.9+(n-.5)*.35,cs)*(.86+.28*n)[...,None]; m=smooth(gap*.4,gap*1.3,e)[...,None]; s=relief(H,2.4)[...,None]
    return T((c*(.3+.7*s))*m+rgb(dirt)*(.7+.4*n[...,None])*(1-m))
def ore(seed,cols,n=6):
    """Jen zrna rudy s broušenými ploškami, kámen pod nimi je z původní hry."""
    c=C(seed=seed); r=c.r
    for x,y in[(3.4,3.4),(10.6,2.6),(6.6,8.6),(12.6,9.4),(3.2,12.4),(10.4,13.2),(14,5.6)][:n]:
        for k in range(r.choice((2,3))):
            X,Y=x+r.uniform(-1.1,1.1)*(k>0),y+r.uniform(-1.1,1.1)*(k>0); q=r.uniform(.85,1.5)*(1 if k==0 else .7); m=r.choice((5,6,7)); a0=r.random()*6; P=[(X+math.cos(a0+j/m*6.283)*q*r.uniform(.8,1.15),Y+math.sin(a0+j/m*6.283)*q*r.uniform(.75,1.)) for j in range(m)]; top=(X-q*.2,Y-q*.28)
            c.poly([(px*1.0+(px-X)*.24,py+(py-Y)*.24+.12) for px,py in P],cols[-1],-46)
            for j in range(m):
                A,B=P[j],P[(j+1)%m]; mx,my=(A[0]+B[0])/2-X,(A[1]+B[1])/2-Y; l=(-mx*.6-my*.8)/q; c.poly([A,B,top],cols[0] if l>.3 else cols[1] if l>-.35 else cols[-1],int(l*20)+r.randint(-8,8))
    return c
def crystal(seed,col):
    """Broušené plochy s odlesky a hloubkou."""
    e,i,dx,dy,v=cells(seed,9,ax=1.7,ay=.6,warp=0); a=v[i]*6.283; tilt=(dx*np.cos(a)+dy*np.sin(a))/14; t=.32+.34*v[(i*7+3)%len(v)]+tilt*.8+.12*(noise(seed+1,3,5)-.5); w=rgb(col); c=ramp(.3+t*.42,[w*.34,w*.62,w*.92,w*.72+255*.24,w*.4+255*.58]); edge=smooth(1.4,.2,e); c=c+(255-c)*(edge*.26)[...,None]
    streak=smooth(.8,.96,noise(seed+3,14,2,o=2))*.22; c=c+(255-c)*streak[...,None]; return T(c,np.full((R,R),232.))
def facet(seed,col):
    """Povrch krystalového hranolu: šest stěn vedle sebe, nahoře špička."""
    r=random.Random(seed); y,x=np.mgrid[0:R,0:R]/R; k=(x*6).astype(int); f=np.array([.42,.72,.95,.6,.34,.82])[k]; w=rgb(col); t=f*.62+.3*(1-y)+.1*(noise(seed,24,2,o=2)-.5); c=ramp(t,[w*.25,w*.6,w,w*.5+127,(255,255,255)]); ed=np.minimum((x*6)%1,1-(x*6)%1); c=c+(255-c)*(smooth(.09,.0,ed)*.5)[...,None]; return T(c)
def metal_block(seed,col):
    b=noise(seed,2,32,o=2)*.5+noise(seed+1,3,3)*.5; c=ramp(b,[sh(col,-14),col,sh(col,16)]); panel_(c,0,0,64,64,False); panel_(c,6,6,58,58,True); y,x=np.mgrid[0:R,0:R]
    for a in(11,52):
        for d in(11,52): q=np.hypot(x-a,y-d); c=np.where((q<2.6)[...,None],rgb(sh(col,30))*(1.1-.1*(x-a+y-d)/2)[...,None],np.where((q<3.4)[...,None],c*.6,c))
    return T(c)
def cloth(seed,col,stripe=None,at=(),n=128,k=1.):
    y,x=np.mgrid[0:n,0:n]; w=.5+.25*np.sin(x*math.pi/1.5)+.25*np.sin(y*math.pi/1.5); f=noise(seed,3,3,n); c=np.broadcast_to(rgb(col),(n,n,3)).copy()
    for a,b in at: c=np.where(((y>=a)&(y<b))[...,None],rgb(stripe),c)
    return T(c*(.9+.09*w+.16*(f-.5)*k+.07*(noise(seed+2,32,32,n,2)-.5))[...,None])
# --- předměty ---
def ingot(col):
    c=C(seed=1); c.poly([(1.4,11),(9.4,13.6),(14.8,8.6),(6.6,6)],col,-60)
    c.poly([(2.6,8.4),(10,10.6),(9.6,13.4),(1.4,11)],col,-14); c.poly([(10,10.6),(13.4,7),(14.8,8.6),(9.6,13.4)],col,-46); c.poly([(2.6,8.4),(6.8,4.8),(13.4,7),(10,10.6)],col,30); c.poly([(3.8,8.2),(7.2,5.4),(9,6),(5.4,8.8)],col,58); return c
def raw(seed,col):
    c=C(seed=seed); r=c.r
    for x,y,q in((8.6,9.4,4.6),(5.4,7.6,2.9),(10.6,6,2.6)):
        m=8; P=[(x+math.cos(j/m*6.283)*q*r.uniform(.85,1.12),y+math.sin(j/m*6.283)*q*.86*r.uniform(.85,1.1)) for j in range(m)]; t=(x-q*.25,y-q*.3)
        for j in range(m): A,B=P[j],P[(j+1)%m]; l=(-((A[0]+B[0])/2-x)*.6-((A[1]+B[1])/2-y)*.8)/q; c.poly([A,B,t],col,int(l*52)+r.randint(-12,12))
    return c
def gem(col):
    c=C(seed=2); O=[(5,2.4),(11,2.4),(14,6),(8,14.2),(2,6)]; I=[(6,6),(10,6)]
    for P,e in(([(5,2.4),(2,6),(6,6)],26),([(5,2.4),(11,2.4),(10,6),(6,6)],62),([(11,2.4),(14,6),(10,6)],8),([(2,6),(6,6),(8,14.2)],-12),([(6,6),(10,6),(8,14.2)],24),([(10,6),(14,6),(8,14.2)],-46)): c.poly(P,col,e)
    c.poly([(5.6,3),(7.8,3),(6.8,5.2),(5.8,5.2)],'ffffff'); return c
def tool(kind,col,handle='7a5230'):
    c=C(seed=3); rot=lambda P:[(8+(x*.7071-y*.7071),8+(x*.7071+y*.7071)) for x,y in P]   # kreslí se svisle, pak se nakloní doprava
    def f(P,cc,e=0): c.poly(rot(P),cc,e)
    if kind=='sword':
        f([(-1.15,3.4),(-1.15,-8),(0,-10),(0,3.4)],col,34); f([(1.15,3.4),(1.15,-8),(0,-10),(0,3.4)],col,-26); f([(-.22,3.4),(-.22,-7.6),(.22,-7.6),(.22,3.4)],col,-8); f([(-2.9,3.2),(2.9,3.2),(2.5,4.5),(-2.5,4.5)],col,-50); f([(-2.8,3.3),(2.8,3.3),(2.7,3.8),(-2.7,3.8)],col,6)
        for k in range(5): f([(-.65,4.5+k*.8),(.65,4.5+k*.8),(.65,5.2+k*.8),(-.65,5.2+k*.8)],handle,-24 if k%2 else 12)
        f([(-1,8.4),(1,8.4),(.7,9.9),(-.7,9.9)],col,-14); return c
    f([(-.72,-7),(0,-7),(0,9.8),(-.72,9.4)],handle,18); f([(.72,-7),(0,-7),(0,9.8),(.72,9.4)],handle,-22)
    if kind=='pickaxe': f([(-7.6,-3.2),(-5,-6.2),(-1.4,-7.7),(1.4,-7.7),(5,-6.2),(7.6,-3.2),(4.6,-4.9),(1.3,-5.7),(-1.3,-5.7),(-4.6,-4.9)],col,-26); f([(-7.6,-3.2),(-5,-6.2),(-1.4,-7.7),(1.4,-7.7),(5,-6.2),(7.6,-3.2),(4.7,-5.6),(1.3,-6.7),(-1.3,-6.7),(-4.7,-5.6)],col,30); f([(-1.2,-8),(1.2,-8),(1.2,-5.3),(-1.2,-5.3)],col,-6)
    if kind in('axe','hatchet'):
        k=1. if kind=='axe' else .78; f([(1.3,-7.4*k-1),(1.3,-3),(-1.6,-3.4),(-5.4*k,-1.2*k-1),(-6*k,-5*k-.6),(-5*k,-9*k),(-1.6,-6.8*k-.8)],col,2); f([(-3.9*k,-2.6*k-.8),(-5.4*k,-1.2*k-1),(-6*k,-5*k-.6),(-5*k,-9*k),(-3.9*k,-7.9*k-.3),(-4.7*k,-5*k-.6)],col,48); f([(1.3,-3.8),(1.3,-3),(-1.6,-3.4),(-3.4*k,-2.6*k-.6),(-1.6,-4.3)],col,-36)
    if kind=='shovel': f([(-1.9,-4.2),(-2.3,-7.6),(-1.2,-10),(0,-10.6),(0,-4.2)],col,28); f([(1.9,-4.2),(2.3,-7.6),(1.2,-10),(0,-10.6),(0,-4.2)],col,-20); f([(-.8,-3),(.8,-3),(1,-4.6),(-1,-4.6)],col,-34)
    if kind=='hoe': f([(1.2,-7.8),(1.2,-5.9),(-3.4,-5.7),(-5.8,-3.6),(-5.6,-6),(-3.8,-7.8)],col,-20); f([(1.2,-7.8),(1.2,-6.9),(-3.4,-6.8),(-5.7,-4.8),(-5.6,-6),(-3.8,-7.8)],col,30)
    return c
def armor_icon(part,col):
    c=C(seed=4)
    P={'helmet':[(2.4,12),(2.4,7),(4,4),(8,2.6),(12,4),(13.6,7),(13.6,12),(10.8,12),(10.6,8.2),(5.4,8.2),(5.2,12)],'chestplate':[(1.6,3.8),(5,2.2),(6.2,4.4),(9.8,4.4),(11,2.2),(14.4,3.8),(14.4,8.4),(11.8,8.4),(11.6,13.6),(8,14.4),(4.4,13.6),(4.2,8.4),(1.6,8.4)],'leggings':[(3.4,2),(12.6,2),(13,14),(9.2,14),(8.4,6.4),(7.6,6.4),(6.8,14),(3,14)],'boots':[(3,4),(7,4),(7,12.6),(1.4,12.6),(1.4,9.8),(3,9)]}[part]
    sets=[P]+([[(16-x,y) for x,y in P][::-1]] if part=='boots' else [])
    for Q in sets:
        cx=sum(x for x,_ in Q)/len(Q); cy=sum(y for _,y in Q)/len(Q); c.poly(Q,col,-34); c.poly([(cx+(x-cx)*.86-.15,cy+(y-cy)*.86-.2) for x,y in Q],col,6)
        c.poly([(cx+(min(x,cx)-cx)*.66,cy+(y-cy)*.66-.3) for x,y in Q],col,32)
    if part=='chestplate': c.stem([(8,4.8),(8,14)],sh(col,-46),None,.16,.1,0); c.stem([(4.6,9.6),(8,10.6),(11.4,9.6)],sh(col,-46),None,.14,.14,0)
    if part=='helmet': c.stem([(8,2.8),(8,8)],sh(col,46),None,.3,.2,8)
    if part=='leggings': c.poly([(3.3,2),(12.7,2),(12.8,3.8),(3.2,3.8)],col,-50); c.poly([(7.2,2.2),(8.8,2.2),(8.8,3.6),(7.2,3.6)],col,60)
    return c
def berry(col,n=3,leaf=True,cluster=True):
    c=C(seed=5)
    if leaf: c.leaf(8,5.6,5,3,.9,'5a9a3a',0,'jag'); c.leaf(8,5.6,4.6,2.8,-1.1,'4f8a34',0,'jag')
    for x,y in((5.4,10.2),(10.8,11),(8,7.4)):
        c.stem([(8,5),(x,y-1.6)],'6f8a3a',None,.2,.14)
        if cluster:
            for dy,m in((1.9,2),(1,3),(0,4),(-1,3),(-1.7,2)):
                for b in range(m): c.ball(x+(b-(m-1)/2)*1.02,y+dy,.74,col)
        else: c.ball(x,y,2.5,col); c.ell(x,y+.2,.5,.4,col,-50)
    return c
def meat(col,fat='e8c8b8',cooked=False):
    c=C(seed=6); O=[(2.2,8.2),(3.6,4.8),(7,3.2),(11,3.8),(13.6,6.6),(13.4,10),(10.4,12.6),(6,12.6),(3,11)]; cx,cy=8,8; s=lambda k,ox=0,oy=0:[(cx+(x-cx)*k+ox,cy+(y-cy)*k+oy) for x,y in O]
    c.poly(s(1.03,.2,.5),col,-60); c.poly(s(1),fat,-60 if cooked else 0); c.poly(s(.86),col,-10); c.poly(s(.66,-.4,-.4),col,16)
    for a,b in(((4.6,8.4),(8,6.4)),((6,10.4),(10.4,8)),((8.4,11.2),(11.8,9.2))): c.stem([a,((a[0]+b[0])/2,(a[1]+b[1])/2-.4),b],'4a2412' if cooked else fat,None,.3 if cooked else .16,.12,0)
    c.ball(5.6,6.6,1.1,'efe6d2',20); return c
def pouch(col,marks):
    c=C(seed=7); O=[(5.4,5.2),(3.4,8.4),(3,11.4),(4.6,14),(11.4,14),(13,11.4),(12.6,8.4),(10.6,5.2)]; c.poly(O,col,-20); c.poly([(8+(x-8)*.82-.4,9.8+(y-9.8)*.84-.3) for x,y in O],col,6); c.poly([(5.6,4.8),(4.2,2.4),(6.6,3),(8,2.2),(9.4,3),(11.8,2.4),(10.4,4.8)],col,-6)
    for x in(6.6,8,9.4): c.stem([(x,5.6),(x+(x-8)*.5,8)],sh(col,-44),None,.13,.05,0)
    c.stem([(5.2,5),(8,5.5),(10.8,5)],'8a6a40',None,.36,.36); 
    for x,y in((6.2,9.8),(9.6,9.2),(8,11.8),(10.6,11.8),(5.4,12)): c.ball(x,y,.72,marks,30)
    return c
