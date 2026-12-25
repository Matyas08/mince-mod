"""Dřevo, listí, rudy, kovy a krystaly v pixelovém stylu původní hry: 16×16 bodů, málo odstínů, jasné hrany.
Nahrazuje stejnojmenné malíře z malba.py; výsledek je zvětšený na 64×64, aby seděl k ostatním texturám."""
import random, math, numpy as np
from malba import T, rgb, sh
def _t(g,al=None):
    a=np.kron(np.asarray(g,float),np.ones((4,4,1))); return T(a) if al is None else T(a,np.kron(np.asarray(al,float),np.ones((4,4))))
def _pal(c,steps): return [np.array(sh(c,e),float) for e in steps]
def _runs(r,n,lo,hi,tones):
    """Řada n bodů složená z úseků stejného odstínu, navazuje sama na sebe."""
    o=[]; last=None
    while len(o)<n:
        t=r.choice([q for q in tones if q!=last] or tones); last=t; o+=[t]*r.randint(lo,hi)
    k=r.randrange(n); o=o[:n]; return o[k:]+o[:k]
def bark(seed,cs,style='v'):
    r=random.Random(seed); lt,md,dk=(rgb(c) for c in cs); P=[np.array(sh(cs[2],-26),float),np.array(sh(cs[2],-6),float),np.array(md,float),np.array(lt,float),np.array(sh(cs[0],14),float)]; g=np.zeros((16,16),int)
    if style=='v':                      # rozpraskaná kůra: svislé hřebeny a tmavé rýhy
        for x in range(16): g[:,x]=_runs(r,16,2,6,[2,2,3] if x%4 in(1,2) else [1,2,3] if x%4==3 else [0,1,1])
        for x in range(0,16,4):
            for _ in range(2): y=r.randrange(16); g[[y,(y+1)%16],x]=2; g[[(y+3)%16,(y+4)%16],(x+1)%16]=0
        for x in(1,5,9,13): 
            for y in range(16):
                if g[y,x]==3 and r.random()<.3: g[y,x]=4
    elif style=='plates':               # borovice: šupiny s tmavými spárami
        for x0,w in((0,4),(4,3),(7,5),(12,4)):
            y=r.randrange(5); e=y+16
            while y<e:
                h=min(r.randint(4,6),e-y); h=e-y if e-y-h<3 else h; b=r.choice((2,2,3))
                for i in range(h):
                    for j in range(w): g[(y+i)%16,x0+j]=0 if j==w-1 or i==h-1 else min(4,b+1) if i==0 and j<w-2 else b-(r.random()<.22)
                y+=h
    else:                               # buk: hladká světlá kůra s vodorovnými čárkami
        for x in range(16): g[:,x]=_runs(r,16,4,9,[2,3,3] if x%5 else [2,2,3])
        for _ in range(7):
            y,x,w=r.randrange(16),r.randrange(16),r.randint(2,4)
            for j in range(w): g[y,(x+j)%16]=1; g[(y+1)%16,(x+j)%16]=4
        P[1]=np.array(sh(cs[2],-14),float)
    return _t(np.array(P)[g])
def rings(seed,wood,brk):
    r=random.Random(seed); P=_pal(wood,(-62,-42,-24,-10,4)); g=np.zeros((16,16,3)); B=_pal(brk,(-26,-8,8))
    for y in range(16):
        for x in range(16):
            d=max(abs(x-7.5),abs(y-7.5)); q=int(d); corner=abs(x-7.5)==abs(y-7.5)
            if q==7: c=r.choice(B)
            elif q==0: c=P[1]
            else: t={6:3,5:1,4:3,3:2,2:0,1:3}[q]; t=t+(r.random()<.2)-(r.random()<.2); c=P[max(0,min(4,2 if corner and q in(5,2) else t))]
            g[y,x]=c
    for _ in range(2):                  # drobná prasklina
        a=r.choice(((0,1),(0,-1),(1,0),(-1,0))); s=r.choice((-2,2))
        for k in range(3,6): g[int(7.5+a[1]*k+a[0]*s),int(7.5+a[0]*k+a[1]*s)]=P[0]
    return _t(g)
def _boards(r,n,m,wood,steps=(-22,-10,0,10)):
    """Léta svisle: n řad, m sloupců."""
    P=_pal(wood,steps); g=np.zeros((n,m,3))
    for x in range(m): g[:,x]=[P[t] for t in _runs(r,n,3,8,[0,1,2] if x%3==0 else [1,2,3])]
    return g
def stripped(seed,wood): return _t(_boards(random.Random(seed),16,16,wood,(-16,-7,1,9)))
def planks(seed,wood):
    r=random.Random(seed); g=np.zeros((16,16,3)); P=_pal(wood,(-58,-30,-13,-2,8,19))
    for row,cut in enumerate((11,3,14,6)):
        b=r.choice((0,0,-1)); y=row*4
        g[y]=[P[t+b] for t in _runs(r,16,3,7,[4,5,5])]; g[y+1]=[P[t+b] for t in _runs(r,16,3,8,[3,4])]; g[y+2]=[P[t+b] for t in _runs(r,16,2,6,[2,3,3,4])]
        g[y+3]=[P[t] for t in _runs(r,16,4,9,[0,1])]; g[y:y+3,cut]=P[1]; g[y:y+3,(cut+1)%16]=P[5]
        g[y+1,(cut-2)%16]=P[1]; g[y+1,(cut+3)%16]=P[1]
    return _t(g)
def _frame(g,y0,x0,y1,x1,wood,up=True):
    hi,lo=_pal(wood,(24,-48)); a,b=(hi,lo) if up else (lo,hi)
    g[y0,x0:x1]=a; g[y0:y1,x0]=a; g[y1-1,x0:x1]=b; g[y0:y1,x1-1]=b
def door(seed,wood,style):
    r=random.Random(seed); g=_boards(r,32,16,wood); al=np.full((32,16),255.); dk,md,hi=_pal(wood,(-52,-30,16))
    for x in(4,8,12): g[:,x-1]=dk; g[:,x]=hi if x!=8 else md
    _frame(g,0,0,32,16,wood)
    def bar(y): g[y:y+3,1:15]=np.rot90(_boards(r,14,3,sh_hex(wood,-12)))[:3]; g[y,1:15]=hi; g[y+2,1:15]=dk
    def win(y0,x0,y1,x1): g[y0-1:y1+1,x0-1:x1+1]=dk; al[y0:y1,x0:x1]=0
    if style=='plain':
        bar(2); bar(16); bar(27); win(7,3,13,7); win(7,9,13,13)
    elif style=='diamond':
        for y0 in(17,24): g[y0:y0+6,3:13]=_boards(r,6,10,sh_hex(wood,-8)); _frame(g,y0,3,y0+6,13,wood,False)
        g[2:15,2:14]=_boards(r,13,12,wood)
        for y in range(16):
            for x in range(16):
                d=abs(x-7.5)+abs(y-8.)
                if d<=5.6: g[y,x]=dk
                if d<=4.6 and x not in(7,8) and y!=8: al[y,x]=0
    else:
        for x0 in(2,9):
            for y0 in(17,24): g[y0:y0+6,x0:x0+5]=_boards(r,6,5,sh_hex(wood,-8)); _frame(g,y0,x0,y0+6,x0+5,wood,False)
        for x in(3,5,9,11): win(3,x,13,x+1)
        for x in(4,10): g[3:13,x]=md
    for y,x in((3,0),(27,0)): g[y:y+2,x:x+2]=rgb('4a4744'); g[y,x]=rgb('6c6864')
    g[15:17,13]=rgb('c8a24a'); g[15,13]=rgb('ecca72'); g[17,13]=rgb('6e5420'); al[14:18,12:15]=255
    return _t(g[:16],al[:16]),_t(g[16:],al[16:])
def sh_hex(c,e): return '%02x%02x%02x'%tuple(int(max(0,min(255,v))) for v in sh(c,e))
def trapdoor(seed,wood,style):
    r=random.Random(seed); g=_boards(r,16,16,wood); al=np.full((16,16),255.); dk,md,hi=_pal(wood,(-52,-30,16))
    for x in(4,8,12): g[:,x-1]=dk; g[:,x]=hi
    g[:3]=np.rot90(_boards(r,16,3,sh_hex(wood,-6))); g[13:]=np.rot90(_boards(r,16,3,sh_hex(wood,-6))); g[2]=dk; g[13]=hi; _frame(g,0,0,16,16,wood)
    if style=='slits':
        for x in(4,7,10): g[4:12,x-1:x+3]=dk
        for x in(4,7,10): al[5:11,x:x+2]=0; g[4:12,x+2]=md
    elif style=='diamond':
        for y in range(3,13):
            for x in range(16):
                d=abs(x-7.5)+abs(y-7.5)
                if d<=5: g[y,x]=dk
                if d<=4 and d>1: al[y,x]=0
    else:
        for y in(5,9): g[y-1:y+3,3:13]=dk; al[y:y+2,4:12]=0
    for y in(1,14):
        for x in(1,14): g[y,x]=rgb('4a4744')
    return _t(g,al)
def leafy(seed,cs,kind='beech',n=0):
    """Listí: shluky světlých bodů nad tmavým pozadím a mezery, tvar shluku podle stromu."""
    r=random.Random(seed); S={'willow':((0,0),(1,0),(2,0)),'beech':((0,0),(0,1),(1,0),(1,1)),'maple':((0,1),(1,0),(1,1),(1,2),(2,1)),'pine':((0,0),(1,1),(2,2))}[kind]
    P=[np.array(sh(cs[2],-40),float),np.array(sh(cs[2],-20),float),np.array(sh(cs[2],0),float),np.array(rgb(cs[0]),float),np.array(sh(cs[1],14),float),np.array(sh(cs[1],36),float)]
    g=np.zeros((16,16),int)-1
    for y in range(16):
        for x in range(16):
            if r.random()<.62: g[y,x]=r.choice((0,0,1))
    for i in range({'maple':30,'beech':38,'willow':46,'pine':44}[kind]):
        y,x,b=r.randrange(16),r.randrange(16),1 if i<14 else 2 if i<28 else 3; f=r.choice((1,-1))
        for k,(dy,dx) in enumerate(S): g[(y+dy)%16,(x+dx*f)%16]=min(5,b+(2 if k==0 else 1 if k==1 else 0))
    # jen pár mezer, aby byla koruna hustá
    holes=[(y,x) for y in range(16) for x in range(16) if g[y,x]<0]; r.shuffle(holes)
    for y,x in holes[34:]: g[y,x]=0
    return _t(np.array(P)[np.maximum(g,0)],np.where(g<0,0,255))
def ore(seed,cols,n=6):
    """Zrna rudy: shluky bodů se světlou hranou nahoře a tmavým stínem dole."""
    r=random.Random(seed); g=np.zeros((16,16,3)); al=np.zeros((16,16)); C_=[np.array(rgb(c),float) for c in cols]; lt,md,dk=C_[0],C_[len(C_)//2],C_[-1]; W=np.array(sh(cols[0],34),float); D=np.array(sh(cols[-1],-34),float)
    Sh=[('.ab.','abcd','.cd.'),('ab.','bccd','.dd.'),('.ab','abc','cd.'),('ab','bc','cd'),('.aab','bccd','.dd.'),('ab.','acb','.cd')]; r.shuffle(Sh); M={'a':W,'b':lt,'c':md,'d':dk}
    for (y,x),s in zip([(1,2),(2,10),(6,6),(8,12),(11,2),(12,9),(6,0)][:n],Sh+Sh):
        y+=r.randint(-1,1) if y>1 else 0
        cells={(y+j,(x+i)):ch for j,l in enumerate(s) for i,ch in enumerate(l) if ch!='.'}
        for (a,b) in cells:
            if (a+1,b) not in cells and a+1<16: g[a+1,b%16]=D; al[a+1,b%16]=150
        for (a,b),ch in cells.items(): 
            if a<16 and b<16: g[a,b]=M[ch]; al[a,b]=255
    al=np.where(al==150,255,al); return _t(g,al)
def crystal(seed,col,*_,**__):
    """Krystalový blok: šikmé plošky s ostrými hranami."""
    r=random.Random(seed); P=_pal(col,(-46,-26,-10,6,26,58)); g=np.zeros((16,16),int); K=[(r.randrange(16),r.randrange(16),r.choice((1,2,2,3,3,4))) for _ in range(9)]
    def own(y,x):
        b=min((( (abs((y-ky+8)%16-8+((x-kx+8)%16-8)*.5))+abs((x-kx+8)%16-8)*1.25),i) for i,(ky,kx,_) in enumerate(K)); return b[1]
    O=np.array([[own(y,x) for x in range(16)] for y in range(16)])
    for y in range(16):
        for x in range(16):
            i=O[y,x]; t=K[i][2]
            if O[(y-1)%16,x]!=i or O[y,(x-1)%16]!=i: t=min(5,t+1)
            if O[(y+1)%16,x]!=i or O[y,(x+1)%16]!=i: t=max(0,t-1)
            g[y,x]=t
    for i,(ky,kx,_) in list(enumerate(K))[:4]: g[ky,kx]=5
    return _t(np.array(P)[g],np.full((16,16),232.))
def facet(seed,col,*_,**__):
    r=random.Random(seed); P=_pal(col,(-24,-10,4,18,46)); g=np.zeros((16,16),int)
    for x in range(16): g[:,x]=_runs(r,16,3,8,[1,2,3] if x%4 else [0,1])
    for _ in range(6): y,x=r.randrange(14),r.randrange(16); g[y:y+2,x]=4
    return _t(np.array(P)[g])
def metal_block(seed,col,*_,**__):
    r=random.Random(seed); P=_pal(col,(-52,-26,-10,2,14,32)); g=np.zeros((16,16),int)
    for y in range(16): g[y]=_runs(r,16,3,8,{0:[4,5],1:[3,4],2:[3],3:[2,3],4:[1,2]}[y%5])
    g[0]=5; g[:,0]=5; g[15]=0; g[:,15]=0; g[1,1:15]=4; g[14,1:15]=1; g[0,15]=g[15,0]=2
    return _t(np.array(P)[g])
def hrube(im,odstinu=7):
    """Zmenší hotovou texturu na 16 bodů a omezí počet odstínů (kameny, uhlíky)."""
    a=np.asarray(im.convert('RGBA')).astype(float); h,w=a.shape[:2]; q=a.reshape(h//4,4,w//4,4,4).mean((1,3)); L=q[...,:3]@np.array([.3,.59,.11]); m=L.mean(); L2=m+(L-m)*1.35; s=max(1,(L2.max()-L2.min())/odstinu); L2=np.round(L2/s)*s; q[...,:3]=np.clip(q[...,:3]*(L2/np.maximum(L,1))[...,None],0,255); q[...,3]=255
    from PIL import Image
    return Image.fromarray(np.kron(q,np.ones((4,4,1))).astype(np.uint8),'RGBA')
