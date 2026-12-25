"""Schválený vzhled bloků ve stylu současného Minecraftu: dřevo, listí, kameny, kovy a krystaly na 16×16 bodů."""
import random, math, numpy as np
from malba import T, noise, cells, rgb
from pixely import ORE
def _t(g,al=None): k=np.ones((4,4,1)); return T(np.kron(np.clip(g,0,255),k),None if al is None else np.kron(al,k[...,0]))
P16=lambda *c:np.array([rgb(x) for x in c],float)
def runs(r,n,lo,hi,t):
    o=[];l=None
    while len(o)<n: q=r.choice([x for x in t if x!=l] or t); l=q; o+=[q]*r.randint(lo,hi)
    k=r.randrange(n); o=o[:n]; return np.array(o[k:]+o[:k])
def nz(s,fx,fy,o=1): a=noise(s,fx,fy,16,o); return (a.argsort(None).argsort()/255.).reshape(16,16)   # rovnoměrně 0..1
Q=lambda a,*t:np.digitize(a,t)
# ---- dřevo ----  odstíny: 0 spára … 5 světlo
W={'willow':dict(cs='Vrba',b=('38321f','4e462f','655a3e','7b6f50','91845f'),p=('6f5c36','8f7a4a','a68f58','b59d64','c3ac71','d0bb82'),l=('24400f','33591a','467626','5b9134','76ad48')),
   'beech':dict(cs='Buk',b=('6b6a60','85847a','96958a','a5a498','b6b5a9'),p=('8c6a46','b08a60','c59d70','d2ab7e','deba8d','eac99d'),l=('1f4a14','2d6420','3f8430','57a142','78bd5c')),
   'maple':dict(cs='Javor',b=('2f2822','433930','574b3f','6b5d4f','7e6f5f'),p=('6e4021','925830','ab6a3c','bd7947','ca8855','d79a68'),l=('7a2408','a33a10','c9541a','e4752a','f5984a')),
   'pine':dict(cs='Borovice',b=('4a2715','693a20','84502e','9b633b','b47a4c'),p=('8a6330','b08442','c89a52','d6a95f','e2b86f','edc984'),l=('1b3a1e','285229','396d38','4f8849','6ba35f'))}
def prkna(k,s):
    r=random.Random(s); P=P16(*W[k]['p']); g=np.zeros((16,16),int)
    for row,cut in enumerate(((5,None,12,None),(None,3,None,10),(8,None,2,None),(None,13,None,6))[s%4]):
        y=row*4; b=(0,-1,0,0)[(row+s)%4]
        g[y]=runs(r,16,4,9,[4,5])+b; g[y+1]=runs(r,16,3,8,[3,4])+b; g[y+2]=runs(r,16,3,8,[2,3,3])+b; g[y+3]=runs(r,16,5,11,[0,1,1])
        if cut is not None: g[y:y+3,cut]=1; g[y:y+2,(cut+1)%16]=5
        elif k=='pine': x=r.randrange(3,12); g[y+1,x:x+2]=1; g[y,x:x+2]=3; g[y+2,x:x+2]=2; g[y+1,x-1]=2; g[y+1,(x+2)%16]=2
    return P[np.clip(g,0,5)]
def kura(k,s):
    P=P16(*W[k]['b']); r=random.Random(s)
    if k=='beech':
        g=Q(nz(s,3,2,2),.12,.5,.86)+1
        for _ in range(8):
            y,x,w=r.randrange(16),r.randrange(16),r.randint(2,4)
            for j in range(w): g[y,(x+j)%16]=0 if j else 1; g[(y+1)%16,(x+j)%16]=4
    elif k=='pine':
        e,i,_,_,v=cells(s,16,n=16,ax=1.25,ay=.7,warp=0); g=2+(v[i]>.5)*1; E=(np.roll(i,-1,1)!=i)|(np.roll(i,-1,0)!=i); L=(np.roll(i,1,0)!=i); g=np.where(L,4,g); g=np.where(E,0,g); g=np.where((g==2)&(nz(s+1,8,8)>.8),1,g)
    else:
        w=(noise(s,2,3,16,1)-.5)*3.4; x=np.mgrid[0:16,0:16][1]+w; a=(x/(4 if k=='willow' else 3.2))%1; a=np.where(a<.27,0,np.where(a<.5,4,np.where(a<.76,3,2))); br=nz(s+3,8,8); g=np.where((br>.95),1,a); g=np.where((a==4)&(nz(s+4,8,5)>.55),3,g); g=np.where((a==0)&(nz(s+5,6,6)>.72),1,g)
    return P[g.astype(int)]
def letokruhy(k,s,bk=None):
    P=P16(*W[k]['p']); r=random.Random(s); B=P16(*W[k]['b']) if bk is None else P[:4]; g=np.zeros((16,16,3))
    t={0:1,1:4,2:2,3:4,4:3,5:2,6:4}
    for y in range(16):
        for x in range(16):
            d=int(max(abs(x-7.5),abs(y-7.5))); c=abs(x-7.5)+abs(y-7.5)
            if d==7: g[y,x]=B[r.choice((1,2,2,3))]
            else:
                if c>d*2-.1+.9 and d in(2,5): q=3
                else: q=t[d]
                g[y,x]=P[max(0,min(5,q+(r.random()<.16)-(r.random()<.16)))]
    return g
def odkor(k,s):
    P=P16(*W[k]['p']); r=random.Random(s); g=np.stack([runs(r,16,5,12,[2,3] if x%5==0 else [3,4] if x%3 else [3,3,5]) for x in range(16)],1); return P[g]
def listi(k,s):
    P=P16(*W[k]['l']); r=random.Random(s); g=np.full((16,16),-1); S={'beech':['.4.','432','321','.1.'],'willow':['4.','43','32','21','.1'],'maple':['..4..','43432','.332.','32.21'],'pine':['4...','.43.','..32','...1']}[k]
    for i in range({'beech':44,'willow':40,'maple':26,'pine':50}[k]):
        y,x,f=r.randrange(16),r.randrange(16),r.random()<.5; dim=2 if i<14 else 1 if i<26 else 0
        for j,l in enumerate(S):
            for q,ch in enumerate(l[::-1] if f else l):
                if ch!='.': g[(y+j)%16,(x+q)%16]=max(0,int(ch)-dim)
    L_=[tuple(h) for h in np.argwhere(g<0)]; r.shuffle(L_)
    for h in L_[30:]: g[h]=0
    return P[np.maximum(g,0)],np.where(g<0,0.,255.)
def svisle(k,s,h=16,w=16): 
    P=P16(*W[k]['p']); r=random.Random(s); return P[np.stack([runs(r,h,4,10,[2,3] if x%4==0 else [3,4]) for x in range(w)],1)]
def ram(g,P,y0,x0,y1,x1,vys=True):
    a,b=(P[5],P[1]) if vys else (P[0],P[4]); g[y0,x0:x1]=a; g[y0:y1,x0]=a; g[y1-1,x0+1:x1]=b; g[y0+1:y1,x1-1]=b
def dvere(k,s):
    P=P16(*W[k]['p']); g=svisle(k,s,32); al=np.full((32,16),255.); 
    def okno(y0,x0,y1,x1): g[y0-1:y1+1,x0-1:x1+1]=P[1]; g[y0-1,x0-1:x1+1]=P[0]; al[y0:y1,x0:x1]=0
    if k in('willow','pine'):
        for x in(4,8,12): g[:,x]=P[1]
    ram(g,P,0,0,32,16)
    if k=='willow':
        for y in(3,16,27): g[y:y+3,1:15]=P[3]; g[y,1:15]=P[5]; g[y+2,1:15]=P[0]; g[y+1,3:7]=P[4]
        okno(8,3,14,7); okno(8,9,14,13)
    elif k=='pine':
        for y in(2,27): g[y:y+3,1:15]=P[3]; g[y,1:15]=P[5]; g[y+2,1:15]=P[0]
        for i in range(12): 
            y=24-i; x=2+i; g[y:y+2,x]=P[4]; g[y+2,x]=P[0]
        okno(7,6,13,10)
    elif k=='beech':
        for y in range(2,14):
            for x in range(2,14):
                d=abs(x-7.5)+abs(y-7.5)
                if d<=6: g[y,x]=P[1] if d>5 else P[0]
                if d<=5 and x not in(7,8) and y not in(7,8): al[y,x]=0
        for y0 in(17,24): g[y0:y0+6,3:13]=P[2]; g[y0+1:y0+5,4:12]=P[3]; ram(g,P,y0,3,y0+6,13,False)
    else:
        g[2:14,2:14]=P[1]; g[2,2:14]=P[0]
        for x in(3,6,9): al[3:13,x:x+1]=0; al[3:13,x+1]=0; g[3:13,x+2]=P[3]
        al[3:13,12]=0
        for x0 in(2,9):
            for y0 in(17,24): g[y0:y0+6,x0:x0+5]=P[2]; ram(g,P,y0,x0,y0+6,x0+5,False)
    for y in(4,26): g[y,0:3]=rgb('5c5854'); g[y+1,0:3]=rgb('3a3734')
    g[15,13]=rgb('f2d886'); g[16,13]=rgb('c8a24a'); g[17,13]=rgb('7d5f24'); al[15:18,13]=255
    return _t(g[:16],al[:16]),_t(g[16:],al[16:])
def poklop(k,s):
    P=P16(*W[k]['p']); g=svisle(k,s); al=np.full((16,16),255.)
    def okno(y0,x0,y1,x1): g[y0-1:y1+1,x0-1:x1+1]=P[1]; g[y0-1,x0-1:x1+1]=P[0]; al[y0:y1,x0:x1]=0
    if k in('willow','pine'): okno(4,4,7,12); okno(9,4,12,12)
    elif k=='maple': [okno(4,x,12,x+2) for x in(4,7,10)]; g[4:12,[6,9]]=P[2]
    else:
        for y in range(16):
            for x in range(16):
                d=abs(x-7.5)+abs(y-7.5)
                if d<=6: g[y,x]=P[1]
                if 1<d<=5 and x not in(7,8) and y not in(7,8): al[y,x]=0
    ram(g,P,0,0,16,16)
    for y in(1,14):
        for x in(1,14): g[y,x]=rgb('4a4744')
    return _t(g,al)
def termal(s):
    P=P16('b9a57c','cdbb93','dccba6','e8dabb','f3e9d2'); y=np.mgrid[0:16,0:16][0]; w=nz(s,2,2,2)*2.2; b=((y+w)/5.34)%1; g=np.where(b<.17,1,np.where(b<.36,4,np.where(b<.72,3,2))); n=nz(s+1,7,9); g=np.where(n>.93,0,np.where(n<.08,4,g)); return P[g]
def kov(n,s):
    P=P16(*ORE[n][0][::-1]) if n!='bronze' else P16('6b3a12','a05f22','cd8636','e6a655','fbd296'); lo,c,b,a,hi=P; r=random.Random(s); m=lambda t:c*(1-t)+a*t if t<.5 else b*(1-t)+a*t; b1,b2,b3=b*.93+c*.07,b,b*.7+a*.3; g=np.zeros((16,16,3))+b
    def tab(y0,x0,y1,x1):
        g[y0:y1,x0:x1]=b; g[y0,x0:x1]=a; g[y0:y1,x0]=a; g[y1-1,x0:x1]=c; g[y0:y1,x1-1]=c; g[y0,x0]=hi; g[y1-1,x1-1]=lo; g[y0,x1-1]=g[y1-1,x0]=b
    if n=='tin':
        for y in range(0,16,4): g[y]=a; g[y+1]=b3; g[y+2]=b; g[y+3]=c; g[y,runs(r,16,3,6,[0,1])==1]=hi; g[y+2,runs(r,16,3,6,[0,1])==1]=b3
        g[:,0]=np.where(np.arange(16)[:,None]%4==3,b,a); g[:,15]=c
    elif n=='silver':
        tab(0,0,16,16); 
        for y in range(2,14):
            for x in range(2,14):
                d=x+y; g[y,x]=hi if d in(11,12) else a if d in(10,13,16) else b3 if d<20 else b
        g[13,2:14]=b*.6+c*.4; g[2:14,13]=b*.6+c*.4
    elif n=='bronze':
        for y in(0,8):
            for x in(0,8): tab(y,x,y+8,x+8); g[y+2,x+2:x+4]=b3; g[y+3,x+2]=b3; g[y+5,x+4:x+6]=b*.7+c*.3
    else:
        tab(0,0,16,16); g[3:13,3:13]=b*.8+c*.2; g[2,2:14]=c; g[2:14,2]=c; g[13,3:14]=a; g[3:14,13]=a
        for y in range(3,13):
            for x in range(3,13):
                if (x-y)%6==0: g[y,x]=b3
                elif (x-y)%6==1: g[y,x]=b*.55+c*.45
        for y in(1,14):
            for x in(1,14): g[y,x]=lo
    return g
def jantar(s):
    P=P16('9c5212','c06c1c','dc8826','f0a238','fabb58','ffe6a0'); n=nz(s,2,2,2); g=Q(n,.14,.4,.74)+1; e=(np.roll(g,1,0)<g); g=np.where(e,np.minimum(g+1,4),g)
    for y,x,b in((3,4,1),(10,10,1),(12,3,0),(6,13,0),(1,11,0)):      # vzduchové bublinky
        g[y,x]=5; g[y+1,x+1]=0
        if b: g[y,x+1]=4; g[y+1,x]=4
    return P[g]
def pal(n): lo,c,b,a,hi=P16(*ORE[n][0][::-1]); return np.array([lo*.5+c*.5,c,c*.5+b*.5,b,b*.5+a*.5,a,hi*.6+a*.4])
def rubin():
    """Čtyři velké broušené kameny: ploška uprostřed a osm stran kolem."""
    X=pal('ruby'); g=np.zeros((16,16),int)
    for y in range(16):
        for x in range(16):
            u,v=x%8-3.5,y%8-3.5; m=max(abs(u),abs(v)); c=abs(u)+abs(v)
            if c>6: q=0
            elif m<1.6: q=4 if u+v<0 else 3
            elif abs(v)>=abs(u): q=5 if v<0 else 1
            else: q=4 if u<0 else 2
            if (x%8,y%8) in((2,2),(3,1)): q=6
            if ((x//8)+(y//8))%2 and q not in(0,6): q=max(1,q-1) if (x%8)<4 else min(5,q)
            g[y,x]=q
    return X[g]
def safir():
    """Kosočtvercové plošky, každá se čtyřmi stranami."""
    X=pal('sapphire'); g=np.zeros((16,16),int)
    for y in range(16):
        for x in range(16):
            xx,yy=x,y; a=(xx%8)-3.5; b=(yy%8)-3.5; o=0
            if abs(a)+abs(b)>4: a=((xx+4)%8)-3.5; b=((yy+4)%8)-3.5; o=1
            q=(5 if a<0 else 3) if b<0 else (3 if a<0 else 1); q=min(5,max(0,q-o)); 
            if abs(a)+abs(b)>=4 and a>0 and b>0: q=0
            if (int(a+3.5),int(b+3.5)) in((2,2),) : q=6
            g[y,x]=q
    return X[g]
def topaz():
    """Svislé krystalové hranoly s hroty v různých výškách."""
    X=pal('topaz'); g=np.zeros((16,16),int); W_=[(0,5,3),(5,3,10),(8,5,6),(13,3,13)]
    for x0,w,t in W_:
        for y in range(16):
            d=(y-t)%16
            for i in range(w):
                q=5 if i==0 else 4 if i<w*.5 else 3 if i<w-1 else 1
                e=abs(i-(w-1)/2)
                if d<3: q=6 if (d>=e and i<w/2) else 4 if d>=e else 0     # hrot
                if d==15: q=max(0,q-1)
                g[y,x0+i]=q
    return X[g]
BIG=['.332..','333221','322221','.2211.'],['.332.','33221','32221','.211.'],['.33.','3322','3221','.21.'],['.332.','32221','.211.'],['332','221'],['.32','321','211'],['32','21']
def valouny(s,C,spara,tv,pokus):
    r=random.Random(s); g=np.zeros((16,16,3))+rgb(spara); o=np.zeros((16,16),int)
    for t,n in tv:
        S_=BIG[t]
        for _ in range(pokus):
            if n<=0: break
            y,x=r.randrange(16),r.randrange(16); f=r.random()<.35; c=[((y+j)%16,(x+i)%16,int(ch)) for j,l in enumerate(S_) for i,ch in enumerate(l) if ch!='.']
            if any(o[a,b] for a,b,_ in c): continue
            p=r.choice(C); n-=1
            for a,b,ch in c: g[a,b]=rgb(p[ch]); o[a,b]=1
    return g
SED=[('6f6c68','85827d','9b9892','b3b0a9'),('76716a','8d877f','a39d94','bab4aa'),('686867','7e7e7d','949493','acacaa')]; TEP=[('7f7466','988c7c','b0a493','c8bdab')]
def sterk():
    return valouny(3,SED*2+TEP,'56534f',[(0,3),(1,3),(2,4),(3,3),(5,5),(4,6),(6,14)],400)
