"""Dřevo, listí, rudy, kovy a krystaly v jemném pixelovém stylu: 32×32 bodů, vlastní kresba dřeva, měkké stíny a hloubka.
Nahrazuje stejnojmenné malíře z malba.py; výsledek je zvětšený na 64×64, aby seděl k ostatním texturám."""
import random, math, numpy as np
import malba as M
from malba import T, rgb, sh, noise, relief
from PIL import Image
N=32
def sh_hex(c,e): return '%02x%02x%02x'%tuple(int(max(0,min(255,v))) for v in sh(c,e))
def _t(g,al=None): k=np.ones((2,2,1)); return T(np.kron(g,k),None if al is None else np.kron(al,k[...,0]))
def _n(seed,fy,fx,o=2): return noise(seed,fx,fy,N,o)
def _tones(L,col,lo,hi,n=9):
    """Jas 0..1 převede na n odstínů barvy; tmavé odstíny jdou do chladna, světlé do tepla."""
    q=np.round(np.clip(L,0,1)*(n-1))/(n-1); b=np.array(rgb(col),float); e=lo+(hi-lo)*q; g=b[None,None]*(1+e[...,None]/128.); w=(q-.5)[...,None]*np.array([7.,2.,-7.]); return np.clip(g+w,0,255)
def _norm(L): a,b=np.percentile(L,3),np.percentile(L,97); return np.clip((L-a)/(b-a+1e-6),0,1)
def _light(H,k): 
    """Světlo zleva shora na výškové mapě."""
    return (np.roll(H,-1,0)-np.roll(H,1,0)+np.roll(H,-1,1)-np.roll(H,1,1))*k
def bark(seed,cs,style='v'):
    y,x=np.mgrid[0:N,0:N]; f=_n(seed+3,16,16,2)
    if style=='v':                      # propletené svislé hřebeny
        w=(_n(seed+1,4,3)-.5)*7+(_n(seed+2,8,4)-.5)*3; H=np.abs(np.sin((x+w)/N*math.pi*6))**.6; H=H*.75+.25*_n(seed+5,5,16); br=_n(seed+6,9,6); H=np.where(br>.72,H*.45,H); L=H*.72+f*.28+_light(H,.22); lo,hi=-74,34
    elif style=='plates':               # šupiny borovice
        e,i,_,_,v=M.cells(seed,22,ax=1.5,ay=.62,warp=9); e,i=e[::2,::2],i[::2,::2]; H=np.clip(e/4.5,0,1); L=.2+H*.42+.22*v[i]+.24*(f-.5)+_light(H,.13); lo,hi=-72,40
    else:                               # hladký buk s čárkami
        H=.6*_n(seed,3,3)+.4*_n(seed+4,20,5); d=_n(seed+5,18,5,2); L=.32+H*.5+(f-.5)*.18; L=np.where(d>.76,L-.3,L); lo,hi=-34,34
    g=_tones(L,cs[1],lo,hi)
    m=_n(seed+8,4,3); g=np.where((m>.74)[...,None]&(L>.35)[...,None],g*.72+np.array(rgb('66773f'))*.28,g)   # náznak mechu
    return _t(g)
def rings(seed,wood,brk):
    y,x=np.mgrid[0:N,0:N]-(N-1)/2; n=_n(seed,4,4); r=np.maximum(abs(x),abs(y))*.62+np.hypot(x,y)*.42+(n-.5)*2.4
    L=.55+.33*np.sin(r*1.5+(_n(seed+1,2,2)-.5)*2)+(_n(seed+2,16,16)-.5)*.3-.012*r; L=np.where(r<1.8,.12,L); R_=random.Random(seed); a=np.arctan2(y,x)
    for k in range(3): q=R_.uniform(-3,3); L=np.where((np.abs((a-q+3.1416)%6.2832-3.1416)*r<.55)&(r>3)&(r<9),L-.3,L)
    g=_tones(L,wood,-44,24); m=np.maximum(abs(x),abs(y)); b=bark(seed+4,[sh_hex(brk,12),brk,sh_hex(brk,-20)]).a[::2,::2,:3]
    g=np.where((m>14)[...,None],b,g); g=np.where(((m<14)&(m>12.9))[...,None],g*.8,g); return _t(g)
def _grain(seed,wood,lo=-32,hi=22,knots=1,n=N,m=N):
    """Léta svisle, stáčejí se kolem suků."""
    y,x=np.mgrid[0:N,0:N].astype(float); r=random.Random(seed); w=(_n(seed,3,3)-.5)*5; K=[]
    for _ in range(knots): ky,kx=r.uniform(6,N-6),r.uniform(6,N-6); d=np.hypot(x-kx,(y-ky)*.5); w+=np.sign(x-kx)*3*np.exp(-(d/2.4)**2); K.append((ky,kx))
    q=_n(seed+1,2,14,2); q2=np.take_along_axis(q,(np.round(x+w).astype(int))%N,1); L=_norm(q2)*.6+.2*_norm(_n(seed+2,5,16,2))+.2*_n(seed+3,2,3)
    for ky,kx in K: d=np.hypot(x-kx,(y-ky)*.6); L=np.where(d<1.1,.0,np.where(d<2.1,L*.55,L))
    return _tones(L,wood,lo,hi)[:n,:m]
def stripped(seed,wood): return _t(_grain(seed,wood,-26,14,2))
def planks(seed,wood):
    """Čtyři dlouhá prkna s podélnou kresbou; jen dvě mají spoj."""
    r=random.Random(seed); g=np.zeros((N,N,3)); tone=[5,-8,1,-4]; r.shuffle(tone)
    for row,cut in enumerate((None,9,None,23)):
        a=np.rot90(_grain(seed+row*13+1,sh_hex(wood,tone[row]+5),-36,20,row%2))[4:12].copy()
        if cut: a[:,cut:]=np.rot90(_grain(seed+row*13+7,sh_hex(wood,tone[row]-4),-36,20,0))[4:12][:,cut:]
        a[0]*=1.1; a[6]*=.9; a[7]*=.6
        if cut: a[:7,cut]*=.6; a[1:7,cut+1]*=1.07
        g[row*8:row*8+8]=a
    return _t(g)
def _panel(g,y0,x0,y1,x1,up=True):
    """Vyvýšené nebo zapuštěné pole: světlá a tmavá hrana s měkkým přechodem."""
    a,b=(1.17,.56) if up else (.52,1.16)
    g[y0,x0:x1]*=a; g[y0+1:y1,x0]*=a; g[y1-1,x0+1:x1]*=b; g[y0+1:y1-1,x1-1]*=b
    if not up: g[y0+1,x0+1:x1-1]*=.8; g[y0+2:y1-1,x0+1]*=.86
def _big(seed,wood): return np.concatenate([_grain(seed,wood,-32,24,1),_grain(seed+9,wood,-32,24,1)],0)
def _hinge(g,y,x,w=5): g[y:y+3,x:x+w]=np.array(rgb('4b4845')); g[y,x:x+w]=np.array(rgb('77726c')); g[y+2,x:x+w]=np.array(rgb('2c2a28')); g[y+1,x+w-2]=np.array(rgb('8d8780'))
def door(seed,wood,style):
    g=_big(seed,wood); al=np.full((64,32),255.); dark=sh_hex(wood,-14)
    for x in(8,16,24): g[:,x]*=.6; g[:,x+1]*=1.08
    _panel(g,0,0,64,32)
    def bar(y): g[y:y+6,1:31]=np.rot90(_grain(seed+y,dark,-28,14,0))[:6,1:31]; _panel(g,y,1,y+6,31); g[y+6,1:31]*=.68
    def win(y0,x0,y1,x1): g[y0-2:y1+2,x0-2:x1+2]=_grain(seed+x0,dark,-20,10,0,y1-y0+4,x1-x0+4); _panel(g,y0-2,x0-2,y1+2,x1+2); g[y0-1:y1+1,x0-1:x1+1]*=.62; al[y0:y1,x0:x1]=0
    def field(y0,x0,y1,x1): g[y0:y1,x0:x1]=_grain(seed+y0+x0,wood,-32,8,0,y1-y0,x1-x0); _panel(g,y0,x0,y1,x1,False)
    if style=='plain': bar(4); bar(32); bar(54); win(15,6,27,14); win(15,18,27,26)
    elif style=='diamond':
        g[3:32,3:29]=_grain(seed+31,wood,-28,12,0,29,26); field(35,5,47,27); field(49,5,61,27); yy,xx=np.mgrid[0:64,0:32]; d=abs(xx-15.5)+abs(yy-16.5)
        g[(d<13)&(d>11)]*=1.14; g[d<=11]*=.62; al[(d<=9.4)&(abs(xx-15.5)>1)&(abs(yy-16.5)>1)]=0
    else:
        for x0 in(4,18): field(35,x0,47,x0+10); field(49,x0,61,x0+10)
        for x in(6,11,18,23): win(6,x,28,x+3)
    for y in(7,55): _hinge(g,y,0)
    for (y,x),c in {(31,26):'f0d484',(31,27):'d9b558',(32,26):'d9b558',(32,27):'a97f34',(33,26):'8f6a2a',(33,27):'5f4518',(34,26):'c8a24a',(35,26):'8a672a'}.items(): g[y,x]=np.array(rgb(c)); al[y,x]=255
    return _t(g[:32],al[:32]),_t(g[32:],al[32:])
def trapdoor(seed,wood,style):
    g=_grain(seed,wood,-30,14,1); al=np.full((N,N),255.); dark=sh_hex(wood,-10)
    for x in(8,16,24): g[:,x]*=.6; g[:,x+1]*=1.08
    if style=='slits':
        for x in(8,14,20): g[8:24,x-1:x+5]*=.62; al[9:23,x:x+4]=0
    elif style=='diamond':
        yy,xx=np.mgrid[0:N,0:N]; d=abs(xx-15.5)+abs(yy-15.5); g[d<=11]*=.62; al[(d<=9)&(d>2.1)&(abs(xx-15.5)>1)&(abs(yy-15.5)>1)]=0
    else:
        for y in(10,18): g[y-1:y+5,6:26]*=.62; al[y:y+4,7:25]=0
    for y in(0,26): g[y:y+6]=np.rot90(_grain(seed+y+3,dark,-28,14,0))[:6]; _panel(g,y,0,y+6,32)
    g[6]*=.68; g[6:26,0]*=1.15; g[6:26,31]*=.58
    for y in(2,28):
        for x in(2,28): g[y:y+2,x:x+2]=np.array(rgb('56524e')); g[y,x]=np.array(rgb('8d8780')); g[y+1,x+1]=np.array(rgb('2c2a28'))
    return _t(g,al)
SHAPE={'beech':['.ab.','abbc','abcc','.cd.'],'willow':['a.','ab','bc','bc','cd','.d'],'maple':['..a..','abbbc','.bbc.','ab.cd','..d..'],'pine':['a....','.b...','..b..','...c.','....d']}
def leafy(seed,cs,kind='beech',n=0):
    """Listí z jednotlivých lístků: tmavé vzadu, světlé vepředu, každý lístek vrhá stín na ten pod ním."""
    r=random.Random(seed); g=np.zeros((N,N,3)); al=np.zeros((N,N)); S=SHAPE[kind]; k={'beech':150,'willow':165,'maple':112,'pine':290}[kind]
    for i in range(k):
        t=i/k; c=r.choice(cs); base=-50+58*t+r.randint(-7,7); y0,x0=r.randrange(N),r.randrange(N); f=r.random()<.5; s=[l[::-1] for l in S] if f else S; s=s if kind!='pine' or r.random()<.5 else s[::-1]
        px={(j,q):ch for j,l in enumerate(s) for q,ch in enumerate(l) if ch!='.'}
        if t<.32 and r.random()<.3: continue
        for (j,q) in px:
            a,b=(y0+j+1)%N,(x0+q+1)%N
            if (j+1,q+1) not in px and al[a,b]: g[a,b]*=.7
        for (j,q),ch in px.items(): a,b=(y0+j)%N,(x0+q)%N; g[a,b]=np.array(sh(c,base+{'a':20,'b':5,'c':-7,'d':-20}[ch])); al[a,b]=255
    # hustá koruna: většinu děr vyplní temné listí
    m=_n(seed+5,10,10,2); fill=(al==0)&(m<np.percentile(m,58)); g[fill]=np.array(sh(cs[2],-52)); al[fill]=255; return _t(g,al)
# Zrna rud kreslená po bodech (16×16): W odlesk, a světlá, b základ, c tmavá, d obrys; (řádek, sloupec, tvar)
ORE={
 'tin':(['ffffff','d3e0df','a9bcbd','748b90','4b5e66'],[(1,2,['.Wab.','abbcd','.cdd.']),(2,10,['Wab.','abcd']),(6,5,['.Wa..','abbbc','bcccd','.dd..']),(7,12,['Wab','bcd']),(11,1,['.Wab','abcd','cdd.']),(12,8,['Waab.','bbccd','.ddd.']),(14,14,['Wb','cd'])]),
 'silver':(['ffffff','e6edf8','bcc8dc','8290ae','545f7e'],[(1,9,['..Wa','.Wab','abcd','bcd.']),(2,2,['.Wa','Wbc','bcd']),(6,1,['.a','Wc']),(7,5,['..Wab','.Wabc','abbcd','bcdd.']),(8,12,['.Wa','abd','cd.']),(12,2,['.Wab','abcd','cd..']),(12,10,['.Wa.','Wabc','bcd.'])]),
 'titanium':(['f2faff','a9c4dc','7391b4','4a6488','2f4260'],[(1,2,['Waaab','bcccd']),(1,11,['Wa.','bab','.cd']),(5,5,['WaabW..','bccdba.','...bccd']),(6,0,['Wa','cd']),(9,11,['Waab','bccd','cd..']),(11,2,['.Waa','Wbcd','bcd.']),(13,8,['Waab','cccd'])]),
 'ruby':(['ffd9df','ff6b7f','e0243f','a00f2c','5f0a20'],[(1,3,['.Wa.','Wabc','abbd','.cd.']),(2,11,['.W.','abc','.d.']),(6,8,['.Waa.','Wabbc','abbcd','bbccd','.cdd.']),(7,1,['.W.','abc','bcd','.d.']),(12,3,['.Wa.','abcd','.cd.']),(12,13,['.W.','abc','.d.'])]),
 'sapphire':(['e2f0ff','7db2ff','2f6cf0','1c43b4','122a74'],[(1,2,['..W..','.Wab.','Wabcd','.bcd.','..d..']),(1,11,['.W.','abd','.c.']),(6,10,['..W..','.Wab.','Wabcd','abbcd','.bcd.','..d..']),(8,2,['.W.','Wbc','abd','.d.']),(12,6,['.Wa.','abcd','.cd.']),(13,1,['W.','bd'])]),
 'topaz':(['fffbd6','ffe26a','f7b32a','c67a12','7d480e'],[(1,4,['.W..','.ab.','Wabc','abbd','abcd','.cd.']),(1,12,['W.','ab','bd','cd']),(6,9,['..W.','W.ab','abbc','abcd','bbcd','.cd.']),(8,2,['W.','ab','bc','bd']),(12,5,['.W.','abc','bcd']),(13,12,['Wa','bc','cd'])]),
 'amber':(['fff0b8','ffc04a','ee8d1c','b3590f','6c330c'],[(1,2,['.aa.','aWbc','abbd','.cd.']),(2,10,['.a.','aWb','bcd']),(6,6,['.aaa.','aWWbc','aWbbc','bbbcd','.cdd.']),(8,12,['aa','Wc','cd']),(11,1,['.aa.','aWbc','bbcd','.dd.']),(13,11,['aab','bcd'])])}
STIN={'stone':'7d7d7d','deepslate':'504f53','dirt':'86613f'}
def ore(name,base):
    """Vrstva se zrny a stínem zapuštěným do dané horniny; samotná hornina je z původní hry."""
    P,L=ORE[name]; g=np.zeros((16,16,3)); al=np.zeros((16,16)); M_={}; k_=np.ones((16,16)); r=random.Random(name+base)
    for y,x,s in L:
        for j,l in enumerate(s):
            for i,ch in enumerate(l):
                if ch!='.' and y+j<16 and x+i<16: M_[y+j,x+i]=ch
    for (y,x) in M_:
        for dy,dx,k in((1,0,.62),(0,1,.74),(1,1,.8)):
            q=(y+dy,x+dx)
            if q not in M_ and q[0]<16 and q[1]<16: k_[q]=min(k_[q],k)
    for q in zip(*np.where(k_<1)): g[q]=np.array(rgb(STIN[base]))*k_[q]+r.randint(-5,5); al[q]=255
    for q,ch in M_.items(): g[q]=rgb(P['Wabcd'.index(ch)]); al[q]=255
    return T(np.kron(g,np.ones((4,4,1))),np.kron(al,np.ones((4,4))))
def crystal(seed,col,*_,**__):
    e,i,dx,dy,v=M.cells(seed,11,ax=1.6,ay=.7,warp=0); s=slice(None,None,2); e,i,dx,dy=e[s,s],i[s,s],dx[s,s],dy[s,s]; a=v[i]*6.283; L=.36+.3*v[(i*7+3)%len(v)]+(dx*np.cos(a)+dy*np.sin(a))/26+.07*(_n(seed+1,16,16)-.5)
    E=e<1.7; up=np.roll(E,1,0)|np.roll(E,1,1); L=np.where(E,L-.13,np.where(up,L+.14,L)); g=_tones(L,col,-46,50,10); r=random.Random(seed)
    for _ in range(9): y,x=r.randrange(N),r.randrange(N); g[y,x]=g[y,x]*.35+165; g[(y+1)%N,x]=g[(y+1)%N,x]*.7+76
    return _t(g,np.full((N,N),232.))
def facet(seed,col,*_,**__):
    x=np.mgrid[0:N,0:N][1]; f=np.array([.38,.62,.86,.55,.3,.72])[(x*6)//N]; e=(x*6)%N<6; L=f*.7+.3*_n(seed,3,20)+np.where(e,.2,0); return _t(_tones(L,col,-56,48,9))
def metal_block(seed,col,*_,**__):
    y,x=np.mgrid[0:N,0:N]; L=.45+.3*(_n(seed,24,2)-.5)+.25*(_n(seed+1,3,3)-.5)+.2*np.exp(-((x+y-22)/5.)**2)+.12*np.exp(-((x+y-34)/2.5)**2); g=_tones(L,col,-34,36,10); _panel(g,0,0,N,N); _panel(g,1,1,N-1,N-1); 
    for k in(10,21): g[k,2:30]*=.74; g[k+1,2:30]*=1.12
    return _t(g)
def hrube(im,odstinu=10):
    """Zmenší hotovou texturu na polovinu bodů a omezí počet odstínů (kameny, uhlíky)."""
    a=np.asarray(im.convert('RGBA')).astype(float); h,w=a.shape[:2]; q=a.reshape(h//2,2,w//2,2,4).mean((1,3)); L=q[...,:3]@np.array([.3,.59,.11]); s=max(1,(L.max()-L.min())/odstinu); q[...,:3]=np.clip(q[...,:3]*(np.round(L/s)*s/np.maximum(L,1))[...,None],0,255); q[...,3]=255
    return Image.fromarray(np.kron(q,np.ones((2,2,1))).astype(np.uint8),'RGBA')
