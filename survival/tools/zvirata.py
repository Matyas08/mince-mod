# Zvířata: hladká těla s malovanou srstí, kořist, výskyt. Osy: y dolů (země 24), z- je dopředu.
from tvary import *
from tvary import _h
for d in('critters','textures/entity'): shutil.rmtree(A+d,ignore_errors=True)
shutil.rmtree(D+'loot_table/entities',ignore_errors=True)
def coat(base,belly=None,back=None,dabs=(),blotch=None,fur=.16,vary=.12,low=.25,mark=None,seed=3):
    """Srst: hřbet, břicho, skvrny. dabs: (střed, poloměr, barva[, měkkost]), kreslí se zrcadlově vlevo i vpravo."""
    def f(P,N):
        c=np.broadcast_to(rgb(base),P.shape).copy()
        if back: c=lerp(c,back,smooth(.35,.95,-N[...,1]+(fbm3(P,.6,seed)-.5)*.5))
        if blotch: col,fr,th=blotch; c=lerp(c,col,spots(P,fr,seed)*(1-smooth(.3,.7,N[...,1]))*.85)
        if belly: c=lerp(c,belly,smooth(low,low+.5,N[...,1]+(fbm3(P,.8,seed+5)-.5)*.4))
        if mark: c=mark(P,N,c)
        Q=P*np.array([np.where(True,1,1),1,1]); Q=np.stack([np.abs(P[...,0]),P[...,1],P[...,2]],-1)
        for d in dabs:
            r=np.array(d[1] if hasattr(d[1],'__len__') else (d[1],)*3,float); q=np.linalg.norm((Q-np.array(d[0],float))/r,axis=-1); s=d[3] if len(d)>3 else .25; c=lerp(c,d[2],1-smooth(1-s,1+s,q+(fbm3(P,1.5,seed+2)-.5)*s))
        c=c*(1+vary*(fbm3(P,.45,seed+20)-.5)*2)[...,None]
        return c,fur
    return f
def plain(c,e=.08): return coat(c,fur=e,vary=.06)
def eye(iris=None,slit=False):
    def f(P,N):
        c=np.broadcast_to(rgb('0c0a09'),P.shape).copy()
        if iris:
            C=P.reshape(-1,3).mean(0); sx=np.sign(C[0]) or 1; look=unit(np.array([sx*1.,-.1,-1.1])); d=N@look; c=np.broadcast_to(rgb(iris),P.shape)*(.75+.35*np.clip(d,0,1))[...,None]; c=np.where((d>.86)[...,None],rgb('080706'),c); c=np.where((d<.35)[...,None],rgb('2a2018'),c)
        g=N@unit(np.array([.25,-.8,-.55])); return np.where((g>.93)[...,None],rgb('f4f6f8'),c),0
    return f
def feather(base,tip,edge,scale=1.3,axis=2,belly=None,cross_=1):
    """Peří v řadách jako tašky na střeše."""
    def f(P,N):
        a=P[...,axis]/scale; b=(P[...,1] if axis==2 else P[...,0]+P[...,2])/scale*1.25; row=np.floor(a); w=np.abs(((b+.5*(row%2))%1)-.5)*2; t=(a%1)+w*w*.35
        c=lerp(np.broadcast_to(rgb(base),P.shape),tip,smooth(.3,1.,t)); c=lerp(c,edge,smooth(.86,1.02,t)*.8)
        if belly: c=lerp(c,belly,smooth(.1,.7,N[...,1]))
        return c*(1+.2*(fbm3(P,1.2,4)-.5))[...,None],.07
    return f
def spots(P,f,seed):
    """Kulaté rozházené skvrny."""
    Q=P*f; i=np.floor(Q).astype(np.int64); m=np.zeros(P.shape[:-1])
    for a in(-1,0,1):
        for b in(-1,0,1):
            for c in(-1,0,1):
                k=i+np.array([a,b,c]); o=np.stack([_h(k[...,0],k[...,1],k[...,2],seed+n) for n in(1,2,3)],-1); d=np.linalg.norm(Q-(k+.15+.7*o),axis=-1); m=np.maximum(m,1-smooth(.2,.34,d+.0*o[...,0]))
    return m
class Zoo:
    def __init__(s,name,cs,w=256):
        s.n=name;s.parts={};s.piv={};s.items=[];s.w=w;LANG['entity.survival.'+name]=cs;LANG[f'item.survival.{name}_spawn_egg']='Vejce: '+cs[0].lower()+cs[1:]
        J(A+f'models/item/{name}_spawn_egg.json',{'parent':'minecraft:item/template_spawn_egg'})
    def part(s,n,pivot,parent=''): s.piv[n]=np.array(pivot,float); s.parts[n]={'parent':parent,'pivot':[round(float(v),3) for v in s.piv[n]-(s.piv[parent] if parent else 0)]}; s.cur=n; return s
    def put(s,g,c,px=5.): s.items.append((s.cur,g,c,px*1.35)); return s
    def tube(s,rows,c,px=5.,**k): return s.put(tube(rows,**k),c,px)
    def ball(s,p,r,c,px=5.,**k): return s.put(ball(p,r,**k),c,px)
    def pair(s,p,r,c,**k):
        for sx in(-1,1): s.ball((p[0]*sx,p[1],p[2]),r,c,**k)
        return s
    def two(s,rows,c,name=None,pivot=None,parent='',**k):
        for i,sx in((0,-1),(1,1)):
            if name: s.part(f'{name}{i}',(pivot[0]*sx,*pivot[1:]),parent)
            s.tube([(r[0]*sx,*r[1:]) for r in rows],c,**k)
        return s
    def legs(s,x,zf,zb,top,w,c,foot='hoof',bend=1.,inn=.3):
        """Čtyři nohy s ramenem, kolenem a hlezenem."""
        H=24-top
        for i,(sx,z,hind) in enumerate(((-1,zf,0),(1,zf,0),(-1,zb,1),(1,zb,1))):
            Y=lambda t:top+H*t; X=lambda q:sx*(x-inn*q)
            if hind: rows=[(X(3.2),Y(-.5),z,.7*w,1.3*w),(X(2),Y(-.2),z-.15*w,1.35*w,2.4*w),(X(.6),Y(.08),z-.2*w,1.3*w,1.95*w),(X(0),Y(.32),z+.5*w*bend,.85*w,1.15*w),(X(0),Y(.46),z+1.25*w*bend,.68*w,.9*w),(X(0),Y(.62),z+.95*w*bend,.6*w,.68*w),(X(0),Y(.86),z+.25*w,.56*w,.62*w)]
            else: rows=[(X(3.2),Y(-.5),z+.2*w,.7*w,1.1*w),(X(2),Y(-.2),z+.1*w,1.25*w,1.9*w),(X(.6),Y(.08),z-.05*w,1.1*w,1.45*w),(X(0),Y(.36),z-.1*w,.78*w,.9*w),(X(0),Y(.46),z-.15*w,.8*w,.92*w),(X(0),Y(.6),z-.05*w,.58*w,.64*w),(X(0),Y(.86),z,.55*w,.6*w)]
            if foot=='hoof': rows+=[(X(0),Y(.93),z-.25*w,.72*w,.8*w),(X(0),24,z-.5*w,.82*w,1.05*w)]
            else: rows+=[(X(0),24-.75*w,z-.1*w,.7*w,.75*w)]
            s.part(f'leg{i}',(sx*x,top,z)).tube(rows,c,hint=(0,0,1),seg=9,sub=2,cap=(.4,None),px=4.5)
            if foot!='hoof':
                s.put(ball((sx*x,24-.45*w,z-.45*w),(.92*w,.72*w,1.25*w),seg=10,rings=7,flat=-9),c,5)
                for q in(-.62,-.21,.21,.62): s.ball((sx*x+q*w,24-.36*w,z-(1.5 if abs(q)<.5 else 1.3)*w),(.27*w,.34*w,.42*w),c,seg=6,rings=5)
        return s
    def save(s):
        pad=2; rects=[]; x=y=row=0
        for _,g,_,px in s.items:
            circ=np.linalg.norm(np.diff(g.P,axis=1),axis=-1).sum(1).max(); ln=np.linalg.norm(np.diff(g.P,axis=0),axis=-1).sum(0).mean(); ww=int(min(s.w-2*pad,max(8,circ*px))); hh=int(max(8,ln*px)); rects.append([ww,hh])
        order=sorted(range(len(rects)),key=lambda i:-rects[i][1])
        for i in order:
            ww,hh=rects[i]
            if x+ww+2*pad>s.w: x=0;y+=row;row=0
            rects[i]+=[x+pad,y+pad]; x+=ww+2*pad; row=max(row,hh+2*pad)
        h_=64
        while h_<y+row: h_*=2
        im=np.zeros((h_,s.w,4)); rng=np.random.default_rng(len(s.n)*7); s.q=[]
        for (pn,g,c,px),(ww,hh,rx,ry) in zip(s.items,rects):
            P,N=g.sample(hh,ww); col,fur=c(P,N)
            if fur:
                st=rng.random((hh//4+3,ww)); yy=np.linspace(0,hh//4+1,hh); i=yy.astype(int); t=(yy-i)[:,None]; st=st[i]*(1-t)+st[i+1]*t; st=.65*st+.35*rng.random((hh,ww)); col=col*(1+fur*(st-.5)*2)[...,None]
            col=col*(1-.16*np.clip(N[...,1],0,1))[...,None]; col=np.clip(np.pad(col,((pad,pad),(pad,pad),(0,0)),'edge'),0,255)
            im[ry-pad:ry+hh+pad,rx-pad:rx+ww+pad,:3]=col; im[ry-pad:ry+hh+pad,rx-pad:rx+ww+pad,3]=255
            n,m,_=g.P.shape; q=g.quads(lambda i,j:((rx+.5+(ww-1)*j/(m-1))/s.w,(ry+.5+(hh-1)*i/(n-1))/h_)); s.q+=[(k,'t') for k in q]
            s.parts[pn].setdefault('mesh',[]).extend(round(float(v),4 if a==1 else 2) for k in q for vert in k for a,vec in((0,vert[0]-s.piv[pn]),(1,vert[1]),(2,vert[2])) for v in vec)
        J(A+f'critters/{s.n}.json',{'parts':s.parts}); s.im=Image.fromarray(im.astype(np.uint8),'RGBA'); p=A+f'textures/entity/{s.n}.png'; os.makedirs(os.path.dirname(p),exist_ok=True); s.im.save(p); ZOO[s.n]=s
ZOO={}
def sock(col,y,base_soft=1.2): return lambda P,N,c:lerp(c,col,smooth(y-base_soft,y+base_soft*.4,P[...,1]))
# --- jelen ---
z=Zoo('deer','Jelen',384); br,bl,bk='a06e40','d9c3a2','7c5230'
fur_=coat(br,bl,bk,dabs=[((0,6.5,11),(3,3.4,2.2),'efe6d4')]); leg_=coat(br,None,None,mark=lambda P,N,c:lerp(lerp(c,'7a5232',smooth(16,20,P[...,1])),'1d1612',smooth(22.5,22.9,P[...,1])))
z.part('body',(0,9,0)).tube([(0,8.6,-9.2,2.2,2.9),(0,8.9,-7,3.1,4.1),(0,9.2,-3.5,3.5,4.4),(0,9.1,.5,3.5,4.1),(0,8.6,4.5,3.4,3.8),(0,8.3,7.5,3.,3.5),(0,8,9.3,1.9,2.4)],fur_,seg=16)
z.part('neck',(0,6,-8)).tube([(0,8.8,-6.5,2.5,3.6),(0,6.3,-8.8,2.1,2.9),(0,3,-10.4,1.65,2.2),(0,0,-11.5,1.4,1.8),(0,-1.8,-12,1.35,1.6)],coat('946238',bl,bk,low=.35),seg=12)
hd=coat(br,bl,'86592f',low=.45,dabs=[((0,-1.4,-20),(1.2,.75,.9),'17110e',.1),((1.5,-2.6,-14.9),(.45,.6,.75),'c8ab84'),((0,-.4,-19.2),(1.5,.55,1.4),'e6d8c0')])
z.part('head',(0,-1.6,-12),'neck').tube([(0,-2.3,-10.9,1.3,1.4),(0,-2.6,-12.6,1.7,1.8),(0,-2.2,-14.6,1.55,1.65),(0,-1.5,-17,1.05,1.15),(0,-1.1,-19,.9,.9),(0,-1.05,-19.9,.75,.7)],hd,seg=12)
z.pair((1.4,-2.75,-14.7),(.36,.45,.5),eye(),seg=8,rings=6)
z.two([(1.2,-3.6,-12,.5,.35),(2.5,-4.6,-11.8,1.05,.4),(3.9,-5.5,-11.6,.95,.3),(5.1,-6.2,-11.5,.15,.1)],coat('8e5f36',mark=lambda P,N,c:lerp(c,'e8d2b8',smooth(.3,.8,-N[...,2]))),'ear',(1.2,-3.6,-12),'head',hint=(0,0,1),seg=8)
z.part('antlers',(0,-3.8,-12.5),'head'); an=lambda P,N:(lerp(np.broadcast_to(rgb('8a6a48'),P.shape),'eadfc6',smooth(-7,-13,P[...,1]))*(.85+.3*noise3(P,2.2,8))[...,None],.12)
z.two([(.8,-3.6,-12.6,.55,.55),(1.7,-6,-11.8,.42,.42),(3.4,-8.6,-11.2,.38,.38),(4.6,-11.4,-11.6,.32,.32),(4.7,-14,-12.6,.05,.05)],an,hint=(0,0,1),seg=6)
for rows in([(1.2,-4.8,-12.4,.3,.3),(1.7,-5.6,-14.6,.24,.24),(1.9,-7.2,-16,.04,.04)],[(2.4,-7.2,-11.5,.3,.3),(3,-8.2,-13.6,.22,.22),(3.1,-9.8,-14.6,.04,.04)],[(4.1,-10,-11.2,.28,.28),(5.6,-11.4,-10.6,.2,.2),(6.3,-13,-10.8,.04,.04)],[(4.6,-11.6,-11.7,.26,.26),(3.7,-13,-11.2,.18,.18),(3.3,-14.4,-11.3,.04,.04)]): z.two(rows,an,hint=(0,0,1),seg=5)
z.legs(2.3,-6.2,6.6,12,1.,leg_); z.part('tail',(0,6,9.2)).tube([(0,6,9.3,.8,.6),(0,7.4,10.3,1,.6),(0,9.2,10.5,.4,.3)],coat('f0e8d8',mark=lambda P,N,c:lerp(c,bk,smooth(.2,.7,N[...,2]))),hint=(0,0,1),seg=8); z.save()
# --- medvěd ---
z=Zoo('bear','Medvěd',384); br='5c3f2a'; fur_=coat(br,'46301f','71523a',fur=.24,vary=.2)
z.part('body',(0,10,0)).tube([(0,9.6,-10.6,3.6,3.8),(0,9,-8,5.6,6.2),(0,8.6,-5,6.4,7.4),(0,9.6,0,6.6,7),(0,9.6,5,6.8,7),(0,9.8,8.6,5.8,6),(0,10.2,10.8,3.6,3.8)],fur_,seg=18)
z.part('head',(0,8,-10)).tube([(0,8.6,-8,4,4.3),(0,7.6,-10.8,3.9,4.2),(0,7,-13.4,3.8,3.9),(0,7.6,-15.6,2.9,2.9),(0,8.6,-17.6,1.9,1.9),(0,8.9,-19.8,1.6,1.5)],coat(br,'4c3524','6b4c34',fur=.22,dabs=[((0,9.6,-19.4),(2.4,2.,3.),'a88460',.4),((0,8,-21),(1.05,.85,1.1),'120d0b',.12)]),seg=14)
z.pair((1.95,6.1,-16.1),(.4,.45,.4),eye(),seg=8,rings=6)
z.two([(2.6,4.4,-12.6,1.1,.6),(3.4,2.7,-12.6,1.45,.6),(3.8,1.7,-12.6,.9,.4)],coat(br,mark=lambda P,N,c:lerp(c,'8d6a4a',smooth(.5,.9,-N[...,2])*.8)),'ear',(3,4.4,-12.6),'head',hint=(0,0,1),seg=9)
z.legs(4.2,-6.8,7.2,14,2.2,coat('51361f'[:6],None,'5c3f2a',fur=.22,mark=sock('2e1f15',21)),'paw',.5,.6); z.part('tail',(0,6.5,11)).ball((0,7,11.6),(1.3,1.4,1.2),fur_); z.save()
# --- veverka ---
z=Zoo('squirrel','Veverka',256); br='b5582a'; f_=coat(br,'f2e6d2','8e3f1c',fur=.18)
z.part('body',(0,21,0)).tube([(0,20.2,-3.4,1.05,1.1),(0,20.6,-1.8,1.4,1.5),(0,20.9,.6,1.7,1.8),(0,21.1,2.4,1.4,1.5),(0,21.1,3.3,.8,.8)],f_,seg=12,px=9)
z.part('head',(0,19,-3)).tube([(0,19.4,-2.4,1.05,1.05),(0,18.8,-3.6,1.35,1.35),(0,19,-4.8,1.,1),(0,19.5,-5.8,.5,.5)],coat(br,'f2e6d2','a04a22',low=.2,dabs=[((0,19.3,-6.2),(.35,.3,.35),'2a1712',.1),((1.1,18.5,-4.3),(.6,.62,.75),'ecd2b0',.3)]),seg=12,px=9)
z.pair((1.02,18.5,-4.3),(.3,.36,.38),eye(),seg=8,rings=6,px=8)
z.two([(.75,17.8,-3.3,.4,.22),(.95,16.8,-3.2,.42,.2),(1.05,15.6,-3.1,.06,.05)],coat('9a4420',mark=lambda P,N,c:lerp(c,'4a2012',smooth(17,16,P[...,1]))),'ear',(.8,17.8,-3.3),'head',hint=(0,0,1),seg=6,px=9)
z.legs(1.,-2,2,22,.62,coat(br,None,None,mark=sock('8e4420',23.5,.8)),'paw',1.); tl=coat('c4662f',None,None,fur=.42,mark=lambda P,N,c:lerp(c,'7e3416',smooth(-.2,.7,N[...,2]*-1)))
z.part('tail',(0,20.6,3)).tube([(0,21,2.8,.5,.5),(0,20.6,4.6,1.,1.1),(0,18.4,5.6,1.5,1.5),(0,16,5.6,1.65,1.5)],tl,hint=(0,0,1),seg=12,px=9); z.part('tail2',(0,16,5.6),'tail').tube([(0,16.2,5.6,1.6,1.5),(0,14,5.4,1.6,1.45),(0,12.4,6.3,1.3,1.2),(0,12.2,7.6,.6,.6)],tl,hint=(0,0,1),seg=12,px=9); z.save()
# --- divočák ---
z=Zoo('boar','Divoké prase',384); br='4b3d33'; f_=coat(br,'5c4a3e','2c221c',fur=.34,vary=.2)
z.part('body',(0,12,0)).tube([(0,12,-9,3.4,3.9),(0,11.4,-6.5,4.6,5.6),(0,11.3,-3,5,6.1),(0,12,1.5,4.7,5.3),(0,12.3,5.5,4.4,4.8),(0,12.4,8,3,3.4)],f_,seg=16)
rng_=np.random.default_rng(4)
for k in range(60):
    zz=-9+k*.25; yb=5.9+max(0,(zz+3)*.22)+max(0,-zz-6)*.5; x=rng_.normal(0,.25); z.tube([(x,yb+.5,zz,.34,.16),(x*1.5,yb-.55-.6*rng_.random(),zz+1.5,.03,.03)],plain('1d1612',.2),hint=(1,0,0),seg=4,sub=1,cap=(None,None))
z.part('head',(0,12,-8)).tube([(0,11.8,-7,3.7,4.6),(0,11.8,-9.6,3.6,4.2),(0,12.4,-12,2.8,3.2),(0,13.5,-15,1.9,2.2),(0,14.2,-17.6,1.55,1.6),(0,14.3,-18.4,1.6,1.65)],coat(br,'57463a','332720',fur=.3,dabs=[((0,14.2,-19),(2.1,2.1,.75),'a07a6c',.12),((.65,14.2,-19),(.4,.55,1.2),'2a1a16',.15)]),seg=14,cap=(.6,None))
z.pair((2.45,11.3,-12.4),(.34,.36,.4),eye(),seg=8,rings=6)
z.two([(2.3,8.9,-9.6,1.1,.5),(3.2,7,-9.8,1.3,.4),(3.9,5.2,-10.3,.1,.08)],coat('3f322a',fur=.3),'ear',(2.6,8.9,-9.6),'head',hint=(0,0,1),seg=8)
for sx in(-1,1): z.part('tusk'+str(sx),(sx*1.6,15.2,-16),'head').tube([(sx*1.5,15.5,-15.6,.35,.35),(sx*2.3,14.8,-16.4,.3,.3),(sx*2.5,13.2,-16.6,.05,.05)],plain('efe6cf'),hint=(0,0,1),seg=6)
z.legs(2.8,-5.2,5.2,16,1.25,coat('40332a',mark=lambda P,N,c:lerp(c,'17110e',smooth(20,22.8,P[...,1])),fur=.25)); z.part('tail',(0,10,8.4)).tube([(0,10,8.4,.4,.4),(0,12,9.4,.3,.3),(0,14.4,9.3,.5,.4)],plain('2c221c',.3),hint=(0,0,1),seg=6); z.save()
# --- bobr ---
z=Zoo('beaver','Bobr',320); br='6e4828'; f_=coat(br,'8f683f','543519',fur=.28)
z.part('body',(0,18,0)).tube([(0,18.4,-5.4,2.6,2.7),(0,18,-2.6,3.7,3.7),(0,17.8,1,4.4,4.4),(0,18.2,4,4,4),(0,19,6,2.2,2.4)],f_,seg=16,px=6)
z.part('head',(0,16.6,-5)).tube([(0,17.2,-4,2.7,2.7),(0,16.6,-6.4,2.8,2.7),(0,16.8,-8.6,2.3,2.2),(0,17.4,-10.2,1.6,1.5)],coat(br,'9a7248','5e3c20',fur=.24,dabs=[((0,16.8,-11.3),(.85,.6,.6),'17100d',.12)]),seg=14,px=6)
z.pair((2.1,15.7,-8.4),(.28,.32,.3),eye(),seg=8,rings=6,px=7).pair((2.2,14.6,-6),(.7,.75,.4),plain('4a2f1a',.2),seg=8,rings=6)
for sx in(-.42,.42): z.tube([(sx*.85,18.2,-10.9,.34,.2),(sx*.85,19.2,-11.1,.3,.14)],plain('e08a2c'),hint=(0,0,1),seg=6,sub=1,cap=(None,None))
z.legs(2.7,-3,4,21,1.35,coat('4a3020'),'paw',.4); sc=lambda P,N:(lerp(np.broadcast_to(rgb('2c2420'),P.shape),'5a4c42',smooth(.55,.95,np.abs(np.sin(P[...,0]*2.6+P[...,2]*2.6))*np.abs(np.sin(P[...,0]*2.6-P[...,2]*2.6)))),.05)
z.part('tail',(0,20.4,6)).tube([(0,20,5,1.3,1.2),(0,20.8,7,1.4,.8),(0,21.3,9.5,2.5,.5),(0,21.6,13,2.9,.42),(0,21.7,15.5,1.8,.3)],sc,seg=14,px=7); z.save()
# --- ježek ---
z=Zoo('hedgehog','Ježek',256); f_=coat('6b543d','d2b794','4a3826',low=.1)
z.part('body',(0,21,0)).ball((0,21.2,.2),(2.5,2.2,3.3),f_,seg=14,rings=10,px=8)
G=1.618034
for k in range(230):
    t=k/230; yy=1-1.32*t; r_=math.sqrt(max(0,1-yy*yy)); a=k*2*math.pi/G; d=np.array([math.cos(a)*r_,-yy,math.sin(a)*r_])
    if d[2]<-.78: continue
    p=np.array([0,21.2,.2])+d*np.array([2.45,2.15,3.2]); tip=p+unit(d+np.array([0,-.05,.85]))*(1.05+.3*rng_.random()); z.tube([(*p,.12,.12),(*(p*.35+tip*.65),.09,.09),(*tip,.01,.01)],lambda P,N,p=p:(lerp(lerp(np.broadcast_to(rgb('3a2a1c'),P.shape),'e6d6b4',smooth(.35,.7,np.linalg.norm(P-p,axis=-1))),'2a1e14',smooth(1.,1.35,np.linalg.norm(P-p,axis=-1))),0),hint=(1,0,0) if abs(d[0])<.7 else (0,1,0),seg=3,sub=1,cap=(None,None),px=5)
z.part('head',(0,21.6,-3)).tube([(0,21.6,-2.2,1.6,1.6),(0,21.9,-3.6,1.2,1.2),(0,22.4,-5,.6,.6),(0,22.5,-5.8,.32,.32)],coat('b8977a','d8c0a0','96765a',low=.1),seg=12,px=9).ball((0,22.4,-6.1),.36,plain('100c0a',0),seg=8,rings=6)
z.pair((.95,21.5,-4.1),.24,eye(),seg=8,rings=6,px=9).pair((1.35,20.5,-2.9),(.5,.55,.2),plain('8a6a50'),seg=8,rings=5)
z.legs(1.4,-1.9,2,22.4,.5,plain('8a6a50',.15),'paw',.3); z.save()
# --- jezevec ---
z=Zoo('badger','Jezevec',320); f_=coat('85837c','24211f','a3a098',fur=.32,low=.0)
def stripe_(P,N,c):
    x=np.abs(P[...,0]); m=smooth(.55,.75,x)*(1-smooth(1.7,1.95,x))*smooth(.15,.45,-N[...,1]+.35)*smooth(-13.8,-12.6,P[...,2]); return lerp(c,'171412',m)
z.part('body',(0,18,0)).tube([(0,17.6,-6.8,2.5,2.6),(0,17.4,-4,3.6,3.5),(0,17.2,0,4.2,4),(0,17.4,4,4,3.8),(0,17.8,6.6,2.6,2.6)],f_,seg=16,px=6)
z.part('head',(0,17,-6)).tube([(0,17,-5.4,2.6,2.6),(0,16.8,-7.6,2.5,2.4),(0,17.2,-9.8,1.8,1.7),(0,17.9,-12,1.15,1.05),(0,18,-13.4,.85,.8)],coat('efebe0','2a2522',None,low=.45,mark=stripe_,dabs=[((0,17.7,-14.1),(.75,.6,.6),'0f0c0b',.12)]),seg=16,px=7)
z.pair((1.45,16.5,-10.2),(.26,.28,.28),eye(),seg=8,rings=6,px=8).pair((2.1,15,-7),(.6,.65,.35),coat('26221f',mark=lambda P,N,c:lerp(c,'f2eee4',smooth(15,14.6,P[...,1]))),seg=8,rings=6)
z.legs(2.7,-4,4.4,20.2,1.2,plain('1f1b19',.3),'paw',.4); z.part('tail',(0,17,7)).tube([(0,17.2,6.8,1,1),(0,18.6,9,1.1,1),(0,20,10.6,.3,.3)],plain('b0ada4',.35),seg=9); z.save()
# --- sova ---
z=Zoo('owl','Sova',320); bk_=feather('6e4f33','8d6a48','3c2a1a',1.15,1); 
def breast(P,N):
    c,_=bk_(P,N); b=lerp(np.broadcast_to(rgb('e9dabd'),P.shape),'70502f',smooth(.62,.8,noise3(P*np.array([2.6,.75,1]),1.,5))); return lerp(c,b,smooth(.1,.45,-N[...,2])),.08
z.part('body',(0,18,0)).tube([(0,14.4,-.2,2.5,2.2),(0,16.5,0,3.2,2.9),(0,19,.3,3.1,2.8),(0,21.2,.8,2.1,2),(0,22.4,1.2,1.1,1.1)],breast,hint=(0,0,1),seg=16,px=8)
def disk(P,N):
    c=lerp(np.broadcast_to(rgb('7a5a3c'),P.shape),'4a3320',smooth(.55,.75,noise3(P,2.2,6))); x=np.abs(P[...,0]); q=np.sqrt((x-1.35)**2+(P[...,1]-11.6)**2); front=smooth(-1.2,-1.9,P[...,2]); ringed=lerp(np.broadcast_to(rgb('f0e4cc'),P.shape),'b89468',.5+.5*np.sin(q*7)); ringed=lerp(ringed,'2c1e12',smooth(1.75,2.,q)*(1-smooth(2.15,2.4,q))); return lerp(c,ringed,front*(1-smooth(2.2,2.4,q))),.1
z.part('head',(0,14,0)).ball((0,11.4,0),(3.7,3.1,3.),disk,seg=18,rings=13,px=9).pair((1.4,11.4,-2.55),(.82,.82,.42),lambda P,N:(np.where((np.hypot(np.abs(P[...,0])-1.36,P[...,1]-11.4)<.42)[...,None],rgb('0a0806'),lerp(np.broadcast_to(rgb('ffb42a'),P.shape),'c86a10',smooth(.5,.85,np.hypot(np.abs(P[...,0])-1.4,P[...,1]-11.4)))),0),seg=12,rings=9,px=14)
z.tube([(0,12,-2.8,.42,.4),(0,12.9,-3.6,.3,.34),(0,13.8,-3.3,.05,.05)],plain('2e261e',.05),hint=(0,0,1),seg=7)
z.two([(1.7,9.6,-1.4,.9,.5),(2.5,8.3,-1.3,.6,.4),(3.1,7.3,-1,.05,.05)],plain('523a24',.3),'ear',(2.2,9.3,-1.4),'head',hint=(0,0,1),seg=6)
z.two([(3.1,14.2,.2,.5,1.7),(3.5,16.5,.4,.5,2.5),(3.4,19.4,1.3,.42,2.1),(3.,22.2,2.6,.2,.7)],feather('5c4028','856240','2e1f12',1.5,1),'wing',(3.1,14.5,0),hint=(0,0,1),seg=12,px=8)
for i,sx in((0,-1),(1,1)):
    z.part(f'leg{i}',(sx*1.4,22,.4)).tube([(sx*1.3,21,.5,.95,.95),(sx*1.4,23.2,.2,.6,.6)],plain('dccbaa',.25),hint=(0,0,1),seg=8)
    for q in(-.55,0,.55): z.tube([(sx*1.4+q*.5,23.4,.1,.26,.26),(sx*1.4+q*1.2,23.6,-1.2,.24,.24),(sx*1.4+q*1.4,23.95,-1.9,.04,.04)],lambda P,N:(lerp(np.broadcast_to(rgb('cbb68c'),P.shape),'1c1712',smooth(-1.2,-1.5,P[...,2])),0),seg=5,sub=1)
z.part('tail',(0,20.6,2)).tube([(0,20,1.6,1.4,.7),(0,22,2.6,1.8,.35),(0,24,3.4,1.5,.15)],feather('5c4028','856240','2e1f12',1.1,1),hint=(0,0,1),seg=10,px=8); z.save()
# --- kachna ---
z=Zoo('duck','Divoká kachna',320)
def drake(P,N):
    c,_=feather('a49c90','c8c2b8','7a7268',.9)(P,N); c=lerp(c,'5e3420',smooth(-2.2,-3.1,P[...,2]+(P[...,1]-20)*-.25)); return lerp(c,'161a18',smooth(3.6,4.2,P[...,2])),.06
z.part('body',(0,20,0)).tube([(0,19.6,-4.4,1.4,1.5),(0,20,-2.6,2.4,2.2),(0,20.1,0,2.8,2.35),(0,19.9,2.6,2.3,1.8),(0,19.2,4.8,1.,.75)],drake,seg=16,px=9)
hg=lambda P,N:(lerp(lerp(np.broadcast_to(rgb('14563a'),P.shape),'2fa06a',smooth(.0,.9,-N[...,1])*.8),'f4f2ea',smooth(18,18.25,P[...,1])*(1-smooth(18.75,18.95,P[...,1]))),.07)
def hg2(P,N): c,f=hg(P,N); return lerp(c,'5e3420',smooth(18.75,18.95,P[...,1])),f
z.part('neck',(0,19.5,-3.5)).tube([(0,20,-3.4,1.5,1.5),(0,18.4,-4.1,1,1),(0,16.4,-4.4,.85,.9),(0,15.4,-4.5,.9,1)],hg2,hint=(0,0,1),seg=12,px=9)
z.part('head',(0,16,-3.9),'neck').tube([(0,15.2,-3.6,1.1,1.1),(0,14.8,-4.8,1.4,1.4),(0,15,-6,1.05,1.05)],hg,seg=14,px=9).tube([(0,15.2,-6.4,.75,.6),(0,15.6,-7.7,.7,.32),(0,15.7,-9,.85,.22),(0,15.8,-9.6,.6,.15)],coat('d9b23a',fur=.04,dabs=[((0,15.7,-9.8),(.4,.3,.35),'2a2418',.2)]),seg=10,px=9)
z.pair((1.15,14.5,-5.3),(.24,.28,.28),eye(),seg=8,rings=6,px=9)
def dw(P,N): c,_=feather('7f766a','a89f92','4c463e',1.2)(P,N); q=smooth(20.2,20.4,P[...,1])*(1-smooth(21.2,21.4,P[...,1]))*smooth(.2,.5,P[...,2])*(1-smooth(2.8,3.1,P[...,2])); return lerp(c,'2f55c8',q),.05
z.two([(2.1,19.6,-2.8,.25,.6),(2.65,19.9,-1.2,.35,1.5),(2.7,20,1,.35,1.5),(2.1,19.6,3.2,.25,.9),(1.3,19,5,.1,.2)],dw,'wing',(2.4,18.6,-1),hint=(0,1,0),seg=10,px=9)
for i,sx in((0,-1),(1,1)): z.part(f'leg{i}',(sx*1.2,21.8,.3)).tube([(sx*1.2,21.6,.3,.4,.4),(sx*1.2,23.6,.2,.26,.26)],plain('e0762a'),hint=(0,0,1),seg=6,sub=1).tube([(sx*1.2,23.5,.3,.3,.2),(sx*1.2,23.75,-.8,.75,.14),(sx*1.2,23.85,-1.8,1.05,.08)],plain('e8842e'),seg=8,sub=1)
z.part('tail',(0,19.4,4.2)).tube([(0,19.3,4,.9,.5),(0,18.7,5.8,.9,.2),(0,18.3,6.8,.5,.08)],coat('ebe6dc',None,'14181a'),seg=8).tube([(0,18.9,4.6,.25,.2),(0,18,5.4,.22,.18),(0,17.5,4.9,.05,.05)],plain('101412'),hint=(1,0,0),seg=5); z.save()
# --- volavka ---
z=Zoo('heron','Volavka',384); g_='8e9cab'
z.part('body',(0,11,0)).tube([(0,9.4,-4.4,1.3,1.6),(0,10,-2.4,2.3,2.6),(0,11,.6,2.5,2.7),(0,12,3.6,2,2),(0,13,6.2,.9,.9)],feather('8593a2','a5b2bf','66727f',1.5,2,'eef1f2'),seg=14,px=7)
def nk(P,N): c=np.broadcast_to(rgb('e9edee'),P.shape); s=smooth(.55,.8,-N[...,2])*smooth(.5,.62,noise3(P*np.array([2.5,1.3,1]),1.,4)); return lerp(c,'22262c',s*smooth(-1,1,P[...,1])),.08
z.part('neck',(0,9,-3.5)).tube([(0,10.4,-3,1.6,1.9),(0,7.8,-5.2,1.05,1.2),(0,5,-5,.8,.9),(0,2.4,-3.9,.72,.8),(0,.2,-4,.7,.8),(0,-1.2,-4.8,.8,.9)],nk,hint=(0,0,1),seg=12,sub=3,px=8)
crown=lambda P,N,c:lerp(c,'171a20',smooth(-2.05,-2.3,P[...,1]+(P[...,2]+5)*-.06)*smooth(.35,.6,np.abs(P[...,0])+(P[...,2]>-4.6)))
z.part('head',(0,-1,-4.6),'neck').tube([(0,-1.6,-3.8,.85,.9),(0,-1.9,-5.2,1.15,1.1),(0,-1.6,-6.8,.75,.7),(0,-1.4,-7.6,.5,.45)],coat('f2f4f4',mark=crown,fur=.05),seg=12,px=9).tube([(0,-1.4,-7.2,.5,.42),(0,-1.2,-9.6,.32,.28),(0,-.9,-13,.05,.05)],coat('e2a63a',None,'b8802a',fur=.03),seg=8).pair((.92,-1.9,-6.1),(.24,.27,.27),eye('f2d02a'),seg=8,rings=6,px=9)
for q in(-.25,.25): z.tube([(q,-2.4,-4,.2,.14),(q*1.6,-1.8,-1.6,.18,.1),(q*2.2,-.6,.4,.03,.03)],plain('171a20'),seg=5)
def hw(P,N): c,_=feather('8593a2','a5b2bf','5c6875',1.6)(P,N); return lerp(c,'262c36',smooth(4.6,5.6,P[...,2]+(P[...,1]-11)*.6)),.05
z.two([(1.9,9,-3,.4,1),(2.5,10,-1,.45,2.1),(2.6,11,2,.42,2.2),(2,12.4,5.4,.3,1.4),(1.1,13.6,8,.1,.3)],hw,'wing',(2.2,9,-2),hint=(0,1,0),seg=12,px=7)
for i,sx in((0,-1),(1,1)):
    z.part(f'leg{i}',(sx*1.1,13,1)).tube([(sx*1.1,12.6,1,.85,.95),(sx*1.1,15,1.2,.42,.45),(sx*1.1,18,1.7,.32,.34),(sx*1.1,18.6,1.7,.4,.42),(sx*1.1,19.4,1.5,.27,.28),(sx*1.1,23.5,.9,.25,.26)],coat('b8a070',mark=lambda P,N,c:lerp(np.broadcast_to(rgb('dfe5e8'),P.shape),c,smooth(14,15,P[...,1]))),hint=(0,0,1),seg=7)
    for q,l in((-.7,2.4),(0,2.8),(.7,2.4)): z.tube([(sx*1.1,23.5,.9,.2,.2),(sx*1.1+q*1.2,23.8,.9-l*.6,.15,.15),(sx*1.1+q*1.9,23.95,.9-l,.03,.03)],plain('a48c5e'),seg=5,sub=1)
z.part('tail',(0,12.6,5.4)).tube([(0,12.6,5,1.2,.6),(0,13.4,7.6,1.3,.25),(0,14,9,.7,.1)],feather('7a8796','95a2b0','55606c',1.2),seg=8); z.save()
# --- mlok ---
z=Zoo('salamander','Mlok',256)
def sk(P,N): q=np.stack([np.abs(P[...,0])*1.1,P[...,1]*.5,P[...,2]],-1); return lerp(np.broadcast_to(rgb('141214'),P.shape),'f6c417',smooth(.56,.6,noise3(q,.95,12))*smooth(-.1,.25,-N[...,1])),.03
z.part('body',(0,22,0)).tube([(0,22.2,-3.6,1.1,.8),(0,22.1,-2.2,1.35,1),(0,22.1,0,1.45,1.05),(0,22.2,2.2,1.25,.95),(0,22.3,3.6,.9,.8)],sk,seg=12,px=10)
z.part('head',(0,22,-3.5)).tube([(0,22.2,-3.2,1.1,.8),(0,22,-4.8,1.45,.85),(0,22.2,-6.2,1.1,.65),(0,22.3,-6.9,.6,.45)],sk,seg=12,px=10).pair((.95,21.5,-5.3),(.36,.36,.4),eye(),seg=8,rings=6)
for i,(sx,zz) in enumerate(((-1,-2.5),(1,-2.5),(-1,2.5),(1,2.5))):
    z.part(f'leg{i}',(sx*1.1,22.4,zz)).tube([(sx*.9,22.4,zz,.42,.4),(sx*2.3,22.7,zz-.2,.34,.32),(sx*2.7,23.7,zz-.4,.32,.3)],sk,hint=(0,0,1),seg=7,px=9)
    for q in(-.5,0,.5): z.tube([(sx*2.7,23.7,zz-.4,.18,.14),(sx*(3.4-abs(q)*.3),23.9,zz-.6+q,.08,.06)],plain('1c181a'),seg=5,sub=1)
z.part('tail',(0,22,3.5)).tube([(0,22.3,3.2,.85,.8),(0,22.5,5.4,.7,.7),(0,22.7,7.6,.5,.52)],sk,seg=10,px=10); z.part('tail2',(0,22.7,7.5),'tail').tube([(0,22.7,7.4,.5,.52),(0,23,9.4,.32,.35),(0,23.2,11.4,.06,.06)],sk,seg=9,px=10); z.save()
# --- rak ---
z=Zoo('crayfish','Rak',256); sh_=lambda sc:lambda P,N:(lerp(lerp(np.broadcast_to(rgb('6e4128'),P.shape),'a4683c',smooth(.4,.75,noise3(P,2.4,3))),'2e1a10',smooth(.82,.97,np.abs(np.sin(P[...,2]*sc)))*.8*smooth(-.2,.3,-N[...,1])),.05); r_=sh_(.0)
z.part('body',(0,22.5,0)).tube([(0,22.3,-3.4,.5,.5),(0,22.1,-2.4,1.1,1),(0,22,-.4,1.45,1.25),(0,22.1,1.8,1.25,1.1)],r_,seg=12,px=10)
z.part('tail',(0,22.3,2)).tube([(0,22.2,1.6,1.2,1.05),(0,22.4,3.4,1.05,.9),(0,22.7,5,.85,.65)],sh_(3.4),seg=12,px=10); z.part('tail2',(0,22.7,5),'tail').tube([(0,22.8,4.8,.6,.35),(0,23,7,.7,.16)],r_,seg=8,px=9)
for q in(-1.,-.5,.5,1.): z.tube([(q*.4,22.9,5.2,.35,.22),(q*1.5,23,6.6,.55,.12),(q*1.8,23.1,7.3,.4,.06)],r_,seg=7,sub=1,px=9)
z.part('head',(0,21.5,-3)).tube([(0,21.8,-2.6,.55,.45),(0,21.7,-4,.08,.08)],r_,seg=6,sub=1).pair((.6,21.4,-3.2),.28,eye(),seg=8,rings=6)
for sx in(-1,1): z.tube([(sx*.5,21.9,-3,.1,.1),(sx*1.4,20.6,-5.4,.07,.07),(sx*2.6,20.2,-8,.02,.02)],plain('8a4a2c'),seg=4).tube([(sx*.3,21.9,-3,.08,.08),(sx*.8,21.2,-4.6,.03,.03)],plain('8a4a2c'),seg=4,sub=1)
for i,sx in((0,-1),(1,1)): z.part(f'claw{i}',(sx*1.2,22.5,-2.3)).tube([(sx*1,22.4,-2,.36,.36),(sx*2.2,22.3,-3.4,.4,.42),(sx*2.1,22.4,-4.8,.45,.45)],r_,seg=8,px=9).tube([(sx*2.1,22.4,-4.6,.5,.4),(sx*2.3,22.3,-5.9,.95,.6),(sx*2.7,22.3,-7.4,.45,.35),(sx*2.4,22.3,-8.8,.05,.05)],r_,seg=10,px=9).tube([(sx*1.8,22.4,-5.6,.35,.32),(sx*1.45,22.4,-7,.3,.26),(sx*1.8,22.4,-8.5,.04,.04)],r_,seg=7,px=9)
for i,(sx,zz) in enumerate(((-1,-1),(1,-1),(-1,1),(1,1))):
    z.part(f'leg{i}',(sx*1.1,22.6,zz))
    for q in(-.4,.45): z.tube([(sx*1,22.6,zz+q*.6,.2,.2),(sx*2.4,22,zz+q*1.4,.16,.16),(sx*3.4,24,zz+q*2,.03,.03)],r_,hint=(0,0,1),seg=5,px=7)
z.save()
# --- vážka ---
z=Zoo('dragonfly','Vážka',256); db=lambda P,N:(lerp(np.broadcast_to(rgb('1f7fa0'),P.shape),'58d8e8',smooth(.1,.9,-N[...,1])),0)
z.part('body',(0,21,0)).ball((0,21,0),(.95,1,1.5),db,seg=12,rings=8,px=9); z.part('head',(0,20.7,-1.5),'body').ball((0,20.8,-1.8),(.6,.6,.5),plain('20404a'),seg=8,rings=6).pair((.55,20.6,-2),(.62,.68,.6),lambda P,N:(lerp(np.broadcast_to(rgb('5a1a3a'),P.shape),'e86a9a',smooth(.2,1,-N[...,1])),0),seg=9,rings=7,px=9)
z.part('tail',(0,21,1.5),'body').tube([(0,21,1,.6,.6),(0,20.9,3,.36,.36),(0,20.9,6,.33,.33),(0,21,8.4,.42,.34)],lambda P,N:(lerp(np.broadcast_to(rgb('3fc4dc'),P.shape),'0f2a38',smooth(.75,.95,np.abs(np.sin(P[...,2]*1.9)))),0),seg=8,px=9)
def wg(P,N): v=np.maximum(smooth(.86,.98,np.abs(np.sin(P[...,0]*3.3))),smooth(.86,.98,np.abs(np.sin(P[...,2]*5.5)))); c=lerp(np.broadcast_to(rgb('dff3f8'),P.shape),'6c98a8',v*.8); return lerp(c,'20303a',smooth(5.6,5.8,np.abs(P[...,0]))*(1-smooth(6.3,6.5,np.abs(P[...,0])))*(P[...,2]<P[...,2].mean())),0
for i,(sx,zz) in enumerate(((-1,-.7),(1,-.7),(-1,.7),(1,.7))): z.part(f'wing{i}',(sx*.6,20.2,zz),'body').tube([(sx*.5,20.2,zz,.25,.04),(sx*2.6,20.1,zz,.72 if i>1 else .5,.03),(sx*5.4,20,zz-.1,.7,.03),(sx*7,20,zz,.3,.02)],wg,hint=(0,1,0),seg=8,px=9)
z.save()
# --- rys ---
z=Zoo('lynx','Rys',384); br='c49c6a'; sp=('5e4228',.62,.6); f_=coat(br,'f1e6d0','a87e50',blotch=sp)
z.part('body',(0,14,0)).tube([(0,13.4,-7.8,2.2,2.6),(0,13.4,-5,2.9,3.6),(0,13.6,-1,2.9,3.4),(0,13.4,3.5,2.9,3.3),(0,13,6.4,2.5,2.9),(0,12.8,7.6,1.5,1.8)],f_,seg=16,px=6)
fc=coat(br,'f4ecdc','ad8455',low=.3,dabs=[((0,12.8,-13.8),(1.5,1.1,1.5),'f6f0e4'),((0,11.9,-14.1),(.5,.35,.6),'b86a5c',.12),((1.4,10.5,-12.4),(.85,.85,1.),'f4ecdc',.3),((1.7,10.1,-11.2),(.18,.9,.8),'3a2818',.4)])
z.part('head',(0,11,-7)).tube([(0,12.6,-6.6,2.3,2.7),(0,11.4,-8.8,2.7,2.7),(0,11,-10.8,2.75,2.55),(0,11.6,-12.6,1.8,1.75),(0,12.2,-13.8,1.1,1)],fc,seg=16,px=7).pair((1.5,10.5,-12.75),(.5,.46,.45),eye('b8c83a'),seg=10,rings=8,px=12)
z.two([(1.7,12,-10,.8,.8),(2.3,13.4,-9.8,.8,.8),(2.5,14.6,-9.7,.1,.1)],coat('eee2ca',blotch=('4a3420',.9,.6),fur=.3),hint=(0,0,1),seg=8)
z.two([(1.6,9.2,-9.6,1,.5),(2.2,7.4,-9.6,.85,.35),(2.6,5.9,-9.5,.18,.12),(2.8,4.2,-9.3,.03,.03)],coat(br,mark=lambda P,N,c:lerp(lerp(c,'f2e6d2',smooth(.3,.7,-N[...,2])),'120d0a',smooth(6.9,6.2,P[...,1]))),'ear',(1.8,9.2,-9.6),'head',hint=(0,0,1),seg=8)
z.legs(1.9,-5,5.4,16,1.15,coat(br,None,None,blotch=('5e4228',.8,.62),mark=sock('e8dac0',22)),'paw',.9); z.part('tail',(0,11.6,7.4)).tube([(0,11.8,7.4,.8,.8),(0,13,9.2,.85,.85),(0,14.4,10.2,.6,.6)],coat(br,mark=lambda P,N,c:lerp(c,'120d0a',smooth(12.9,13.3,P[...,1]))),seg=9); z.save()
# --- kořist ---
LOOTING=lambda a,b:{'function':'minecraft:enchanted_count_increase','enchantment':'minecraft:looting','count':uni(a,b)}
FIRE={'function':'minecraft:furnace_smelt','conditions':[{'condition':'minecraft:entity_properties','entity':'this','predicate':{'flags':{'is_on_fire':True}}}]}
def beast(n,*drops): J(D+f'loot_table/entities/{n}.json',{'type':'minecraft:entity','pools':[{'rolls':1,'entries':[ent(i,[cnt(a,b)]+([FIRE] if meat_ else [])+[LOOTING(0,1)])]} for i,a,b,meat_ in drops]})
beast('deer',('venison',1,3,1),('minecraft:leather',0,2,0)); beast('bear',('fur',1,3,0),('minecraft:bone',0,2,0)); beast('squirrel',('hazelnut',0,1,0)); beast('boar',('boar_meat',1,3,1),('minecraft:leather',0,1,0)); beast('beaver',('fur',0,1,0),('minecraft:stick',0,3,0)); beast('hedgehog'); beast('badger',('fur',0,1,0)); beast('owl',('minecraft:feather',0,2,0)); beast('duck',('duck_meat',1,1,1),('minecraft:feather',0,2,0)); beast('heron',('minecraft:feather',0,2,0)); beast('salamander'); beast('crayfish',('crayfish_meat',1,1,0)); beast('dragonfly'); beast('lynx',('fur',0,2,0))
# --- výskyt ---
def spawns(n,biomes,*who): globals()['SPAWNS'].append((n,{'type':'forge:add_spawns','biomes':biomes,'spawners':[{'type':'survival:'+w,'weight':q,'minCount':a,'maxCount':b} for w,q,a,b in who]}))
SPAWNS=[]
BIO={'forests':['#minecraft:is_forest'],'taigas':['#minecraft:is_taiga'],'plains':['minecraft:plains','minecraft:sunflower_plains','minecraft:meadow'],'wet':['minecraft:river','minecraft:swamp']}
for k,v in BIO.items(): tag('worldgen/biome','survival:'+k,*v)
spawns('forest','#survival:forests',('deer',9,2,4),('boar',6,2,4),('bear',2,1,2),('squirrel',9,1,3),('hedgehog',6,1,2),('badger',3,1,2),('owl',5,1,2),('lynx',1,1,1))
spawns('taiga','#survival:taigas',('deer',7,2,3),('bear',3,1,2),('squirrel',6,1,2),('badger',3,1,2),('owl',5,1,2),('lynx',2,1,1))
spawns('plains','#survival:plains',('deer',3,2,4),('hedgehog',4,1,2),('duck',4,2,4)); spawns('wet','#survival:wet',('duck',10,2,5),('heron',7,1,2),('beaver',4,1,2)); spawns('water','#survival:wet',('crayfish',12,1,3))
spawns('dragonflies',['minecraft:river','minecraft:swamp','minecraft:plains','minecraft:meadow'],('dragonfly',8,1,3)); spawns('caves','#minecraft:is_overworld',('salamander',6,1,2))
