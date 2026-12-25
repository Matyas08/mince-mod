"""Kůra větviček, rudy a drúzy krystalů v pixelovém stylu (dřevo, kameny, kovy a krystaly jsou v bloky.py).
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
def facet(seed,col,*_,**__):
    x=np.mgrid[0:N,0:N][1]; f=np.array([.38,.62,.86,.55,.3,.72])[(x*6)//N]; e=(x*6)%N<6; L=f*.7+.3*_n(seed,3,20)+np.where(e,.2,0); return _t(_tones(L,col,-56,48,9))
def hrube(im,odstinu=10):
    """Zmenší hotovou texturu na polovinu bodů a omezí počet odstínů (kameny, uhlíky)."""
    a=np.asarray(im.convert('RGBA')).astype(float); h,w=a.shape[:2]; q=a.reshape(h//2,2,w//2,2,4).mean((1,3)); L=q[...,:3]@np.array([.3,.59,.11]); s=max(1,(L.max()-L.min())/odstinu); q[...,:3]=np.clip(q[...,:3]*(np.round(L/s)*s/np.maximum(L,1))[...,None],0,255); q[...,3]=255
    return Image.fromarray(np.kron(q,np.ones((2,2,1))).astype(np.uint8),'RGBA')
