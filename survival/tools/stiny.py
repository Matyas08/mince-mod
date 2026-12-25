# Stíny rostlin: tmavý obrys, vržené stíny mezi listy a květy, tmavší spodek. Běží až po namalování všech textur.
from PIL import ImageFilter
def stin(path,obrys=.5,vrh=.75,dole=.3):
    im=Image.open(path).convert('RGBA'); a=np.asarray(im).astype(float); al=a[...,3]>127; c=a[...,:3]; h_,w_=al.shape
    if not al.any(): return
    m=lambda q,dy,dx:np.pad(q,((max(dy,0),max(-dy,0)),(max(dx,0),max(-dx,0)))+((0,0),)*(q.ndim-2),mode='edge')[max(-dy,0):max(-dy,0)+h_,max(-dx,0):max(-dx,0)+w_]
    bl=lambda q,r:np.asarray(Image.fromarray(np.clip(q,0,255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r))).astype(float)
    L=c@np.array([.3,.59,.11]); W=bl(al*255.,3)/255+1e-3; mean=bl(np.where(al,L,0),3)/W
    k=1+np.clip((L-mean)/70,-.34,.2)                                   # výraznější světlo a tma
    top=np.maximum(m(np.where(al,L,0),2,1),m(np.where(al,L,0),3,2)); k*=1-vrh*np.clip((top-L-10)/110,0,.5)   # stín pod světlejší částí
    k*=1-dole*np.linspace(0,1,h_)[:,None]**1.6
    edge=al&~(m(al,1,0)&m(al,0,1)&m(al,-1,0)&m(al,0,-1)); low=al&~(m(al,-1,0)&m(al,0,-1))
    k=np.where(low,k*(1-obrys),np.where(edge,k*(1-obrys*.55),k))
    o=a.copy(); o[...,:3]=np.where(al[...,None],np.clip(c*k[...,None],0,255),c); Image.fromarray(o.astype(np.uint8),'RGBA').save(path)
_B=A+'textures/block/'
for f_ in sorted(os.listdir(_B)):
    n_=f_[:-4]
    if any(x in n_ for x in('_door','_trapdoor','_ore_overlay','tent_','sleeping')): continue
    if n_ in('boletus','chanterelle','fly_agaric','parasol','honey_fungus','glowcap','bluecap','shadecap'): stin(_B+f_,0,.5,0)
    elif (np.asarray(Image.open(_B+f_).convert('RGBA'))[...,3]<128).any():
        flat_=n_.endswith('_top') or any(x in n_ for x in('leaves','moss_patch','lichen','duckweed','lily','willow_branches','glow_roots','fallen_leaf'))
        stin(_B+f_,.28 if 'leaves' in n_ or n_=='duckweed' else .5,.75,0 if flat_ else .3)
