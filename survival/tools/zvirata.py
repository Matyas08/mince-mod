# Zvířata: hranaté modely z mnoha kvádrů s pixelovou srstí, kořist, výskyt. Osy: y dolů (země 24), z- je dopředu.
for d in('critters','textures/entity'): shutil.rmtree(A+d,ignore_errors=True)
shutil.rmtree(D+'loot_table/entities',ignore_errors=True)
def _n(x,y,z,s):
    n=(int(x)*374761393+int(y)*668265263+int(z)*1440662683+s*1274126177)&0xffffffff; n=((n^(n>>13))*1274126177)&0xffffffff; return ((n^(n>>16))&0xffff)/65535
def fur(base,back=None,belly=None,spots=None,amp=11,sock=None):
    """Pixelová srst ve čtyřech odstínech. Strany: u nahoře, d dole, f čelo, b záď, r/l boky (q = sloupec od čumáku, r = řádek shora)."""
    def f(s,q,r,w,hh,k):
        t=_n(q//2,r,k,3)*.55+_n(q,r,k,7)*.45; e=(-amp,-amp//3,amp//3,amp)[min(3,int(t*4))]; c=base
        if s not in'ud':
            if back and (r==0 or r==1 and hh>4 and _n(q,1,k,5)>.45): c=back
            if belly and (r==hh-1 and hh>3 or r==hh-2 and hh>5 and _n(q,2,k,6)>.5): c=belly
            e+=int(8-18*r/max(1,hh-1)) if hh>2 else 0
        if s=='u' and back: c=back
        if s=='d' and belly: c=belly
        if spots and s!='d' and c!=belly and _n(q//2+(r//2)*3,r//2,k,11)>.68: c=spots
        if sock and s!='u' and (s=='d' or r>=hh-sock[1]): c=sock[0]
        return c,e
    return f
def flat(c,amp=6): return fur(c,amp=amp)
class Zoo:
    def __init__(s,name,cs,w=128):
        s.n=name;s.parts={};s.piv={};s.items=[];s.w=w;s.k=0;LANG['entity.survival.'+name]=cs;LANG[f'item.survival.{name}_spawn_egg']='Vejce: '+cs[0].lower()+cs[1:]
        J(A+f'models/item/{name}_spawn_egg.json',{'parent':'minecraft:item/template_spawn_egg'})
    def part(s,n,pivot,parent=''): s.piv[n]=np.array(pivot,float); s.parts[n]={'parent':parent,'pivot':[round(float(v),3) for v in s.piv[n]-(s.piv[parent] if parent else 0)],'mesh':[]}; s.cur=n; return s
    def box(s,x,y,z,w,hh,d,c,rot=(0,0,0),at=None,px=(),only=None):
        """px: (strana, sloupec, řádek, barva[, odstín]); strana 's' kreslí na oba boky zrcadlově. at: střed otáčení."""
        s.k+=1; s.items.append((s.cur,(x,y,z,w,hh,d),c if callable(c) else flat(c),rot,at or (x+w/2,y+hh/2,z+d/2),px,s.k,only)); return s
    def mid(s,y,z,w,hh,d,c,**k): return s.box(-w/2,y,z,w,hh,d,c,**k)
    def two(s,x,y,z,w,hh,d,c,rot=(0,0,0),at=None,name=None,pivot=None,parent='',**k):
        """Dvojice vlevo a vpravo; x je vnitřní hrana pravého kusu."""
        for i,g in((0,-1),(1,1)):
            if name: s.part(f'{name}{i}',(pivot[0]*g,*pivot[1:]),parent)
            s.box(x if g>0 else -x-w,y,z,w,hh,d,c,rot=(rot[0],rot[1]*g,rot[2]*g),at=(at[0]*g,*at[1:]) if at else None,**k)
        return s
    def legs(s,x,zf,zb,y,up,lo,c,c2,foot=None,step=.5):
        """Nohy: stehno, holeň posunutá v kloubu a chodidlo. up/lo = (šířka, výška, hloubka)."""
        for i,(g,z,hind) in enumerate(((-1,zf,0),(1,zf,0),(-1,zb,1),(1,zb,1))):
            s.part(f'leg{i}',(g*x,y,z)); u=(up[0],up[1],up[2]+(1 if hind and up[2]>2 else 0)); top=24-lo[1]-(foot[1] if foot else 0); dz=step if hind else 0
            s.box(g*x-u[0]/2,top-u[1]+.5,z-u[2]/2,*u,c).box(g*x-lo[0]/2,top,z-lo[2]/2+dz,*lo,c2)
            if foot: s.box(g*x-foot[0]/2,24-foot[1],z-foot[2]+lo[2]/2+dz,*foot[:3],foot[3],px=[('f',q,foot[1]-1,foot[4]) for q in range(0,int(foot[0]),2)] if len(foot)>4 else ())
        return s
    def save(s):
        F=[]
        for pn,(x,y,z,w,hh,d),c,rot,at,px,k,only in s.items:
            for sd,(a,b) in {'f':(w,hh),'b':(w,hh),'r':(d,hh),'l':(d,hh),'u':(w,d),'d':(w,d)}.items():
                if only and sd not in only: continue
                F.append((pn,(x,y,z,w,hh,d),c,rot,at,px,k,sd,max(1,round(a)),max(1,round(b))))
        F.sort(key=lambda f:-f[9]); X=Y=row=0; P=[]
        for f in F:
            if X+f[8]>s.w: X=0;Y+=row;row=0
            P.append((X,Y)); X+=f[8]; row=max(row,f[9])
        H=32
        while H<Y+row: H*=2
        im=np.zeros((H,s.w,4)); s.q=[]
        for (pn,(x,y,z,w,hh,d),c,rot,at,px,k,sd,a,b),(u,v) in zip(F,P):
            for q in range(a):
                for r_ in range(b):
                    col=c(sd,q,r_,a,b,k); e=0
                    if isinstance(col[1],(int,float)): col,e=col
                    im[v+r_,u+q]=(*sh(col,e+{'u':9,'d':-20,'b':-5}.get(sd,0)),255)
            for p_ in px:
                if p_[0]==sd or p_[0]=='s' and sd in'rl':
                    if 0<=p_[1]<a and 0<=p_[2]<b: im[v+p_[2],u+p_[1]]=(*sh(p_[3],p_[4] if len(p_)>4 else 0),255)
            g_=.004+(k*7%17)*.004; x,y,z,w,hh,d=x-g_,y-g_,z-g_,w+2*g_,hh+2*g_,d+2*g_   # drobný rozdíl velikosti, ať se překryté stěny neperou
            x1,y1,z1=x+w,y+hh,z+d
            # rohy: levý horní, levý dolní, pravý dolní, pravý horní podle textury
            V={'f':[(x,y,z),(x,y1,z),(x1,y1,z),(x1,y,z)],'b':[(x,y,z1),(x,y1,z1),(x1,y1,z1),(x1,y,z1)],'r':[(x,y,z),(x,y1,z),(x,y1,z1),(x,y,z1)],'l':[(x1,y,z),(x1,y1,z),(x1,y1,z1),(x1,y,z1)],'u':[(x,y,z),(x,y,z1),(x1,y,z1),(x1,y,z)],'d':[(x,y1,z),(x,y1,z1),(x1,y1,z1),(x1,y1,z)]}[sd]
            N=np.array({'f':(0,0,-1),'b':(0,0,1),'r':(-1,0,0),'l':(1,0,0),'u':(0,-1,0),'d':(0,1,0)}[sd],float); t=.02; T4=[(u+t,v+t),(u+t,v+b-t),(u+a-t,v+b-t),(u+a-t,v+t)]
            rx,ry,rz=rot; R_=np.array([[math.cos(rz),-math.sin(rz),0],[math.sin(rz),math.cos(rz),0],[0,0,1]])@np.array([[math.cos(ry),0,math.sin(ry)],[0,1,0],[-math.sin(ry),0,math.cos(ry)]])@np.array([[1,0,0],[0,math.cos(rx),-math.sin(rx)],[0,math.sin(rx),math.cos(rx)]]); o=np.array(at,float)
            Q=[(R_@(np.array(p,float)-o)+o,(tx/s.w,ty/H),R_@N) for p,(tx,ty) in zip(V,T4)]
            if np.cross(Q[1][0]-Q[0][0],Q[2][0]-Q[1][0])@Q[0][2]<0: Q=Q[::-1]
            s.q.append((Q,'t')); s.parts[pn]['mesh'].extend(round(float(g_),4) for p,uv,n_ in Q for vec in(p-s.piv[pn],uv,n_) for g_ in vec)
        J(A+f'critters/{s.n}.json',{'parts':s.parts}); s.im=Image.fromarray(im.astype(np.uint8),'RGBA'); p=A+f'textures/entity/{s.n}.png'; os.makedirs(os.path.dirname(p),exist_ok=True); s.im.save(p); ZOO[s.n]=s
ZOO={}; BK='14100e'; WH='f4f1ea'
def eye(q,r_,iris=None): return [('s',q,r_,BK),('s',q+1,r_,iris or WH)] if iris is None else [('s',q,r_,BK),('s',q+1,r_,iris)]
# --- jelen ---
z=Zoo('deer','Jelen'); br,bk,bl='a56b3c','7f4d2a','dcc4a0'; f_=fur(br,bk,bl)
z.part('body',(0,9,0)).mid(4,-9,7,9,8,f_).mid(4.5,-1,6,8,6,f_).mid(4,5,7,8,5,f_,px=[('b',q,r_,WH) for q in range(1,6) for r_ in range(1,5)])
z.part('neck',(0,6,-8)).mid(-3,-10.5,4,12,5,f_,rot=(.5,0,0),at=(0,8,-8)).mid(1.5,-12.2,3,7,2,fur(bl,amp=9),rot=(.5,0,0),at=(0,7,-9))
z.part('head',(0,-1.6,-12),'neck').mid(-6,-16,5,5,6,fur(br,bk,bl),px=eye(1,2)+[('s',1,1,bl),('s',2,1,bl)]).mid(-4,-20,3,3,4,fur(br,bk,bl),px=[('f',q,0,BK) for q in range(3)]+[('f',1,1,BK),('u',0,0,BK),('u',1,0,BK),('u',2,0,BK)])
z.two(2,-6.5,-11.6,4,2,1,br,rot=(0,.3,-.35),at=(2,-5.5,-11),name='ear',pivot=(2,-5,-11.5),parent='head',px=[('f',q,r_,'e6c9ae') for q in(1,2) for r_ in(0,1)])
z.part('antlers',(0,-6,-12.5),'head'); an=flat('dccaa2',12)
z.two(1,-11,-13,1,5,1,an,rot=(0,0,.25),at=(1.5,-6,-12.5)).two(2.6,-15,-13,1,5,1,an,rot=(0,0,.2),at=(2.7,-10,-12.5)).two(1.6,-10,-16,1,1,3,an).two(1.6,-12,-16,1,2,1,an).two(3,-10,-13,3,1,1,an).two(5.4,-13,-13,1,4,1,an).two(3.4,-14,-15,1,1,2,an).two(3.4,-16,-15,1,2,1,an)
z.legs(2.4,-6.4,6.8,12,(3,6,4),(2,8,2),f_,fur(br,sock=('2b1f18',2)),step=.8); z.part('tail',(0,5,10)).mid(4.6,9.6,3,5,1,fur(bk),rot=(.35,0,0),at=(0,4.6,9.6),px=[('b',q,4,WH) for q in range(3)]); z.save()
# --- medvěd ---
z=Zoo('bear','Medvěd'); br,bk,bl='5d3d27','4a2f1d','7a5536'; f_=fur(br,bk,None,amp=9)
z.part('body',(0,10,0)).mid(2.5,-10,13,13,10,f_).mid(1,-8,8,2,6,fur('6b4830',amp=9)).mid(4,0,14,12,10,f_).mid(5,10,10,8,2,f_)
z.part('head',(0,8,-10)).mid(3.5,-13,8,8,4,f_).mid(3,-18,9,8,6,fur(br,bk),px=eye(1,3)).mid(6.5,-22,5,4,4,fur('a98258',bl),px=[('f',q,r_,BK) for q in(1,2,3) for r_ in(0,1)]+[('u',q,0,BK) for q in(1,2,3)]+[('s',0,3,'6a4a32'),('s',1,3,'6a4a32')])
z.two(2.5,1,-15,3,3,1,br,name='ear',pivot=(3.5,3.5,-14.5),parent='head',px=[('f',1,1,'9a7350'),('f',1,2,'9a7350')])
z.legs(4.3,-6.8,7,14,(6,7,6),(5,5,5),f_,fur(bk,amp=7),foot=(6,2,7,fur('3a2417',amp=7),'d8cdb4'),step=0); z.part('tail',(0,6,12)).mid(5.5,11.6,3,3,2,bk); z.save()
# --- veverka ---
z=Zoo('squirrel','Veverka',64); br,bk,bl='c0602c','9a4319','f3e7d3'; f_=fur(br,bk,bl)
z.part('body',(0,21,0)).mid(18.6,-3,3,4,3,f_,px=[('f',1,r_,bl) for r_ in range(1,4)]).mid(18.4,-.5,4,4,4,f_)
z.part('head',(0,19,-3)).mid(16,-6,4,4,4,fur(br,bk,bl),px=[('s',1,1,BK),('s',2,1,bl),('s',1,2,bl),('f',0,3,bl),('f',3,3,bl)]).mid(18,-7,2,2,1,bl,px=[('f',0,0,'4a2a1c'),('f',1,0,'4a2a1c')])
z.two(.8,13,-3.5,1,3,1,fur('8a3a18'),name='ear',pivot=(1.2,16,-3),parent='head',px=[('f',0,0,'4a1c0c'),('s',0,0,'4a1c0c')])
z.legs(1.3,-2,2.2,22,(1,2,2),(1,1,1),f_,br,foot=(1,1,2,fur('8a3f1c'))); tl=fur('cf6d34','e08a4c',amp=16)
z.part('tail',(0,20.6,3)).mid(19.6,3,2,2,2,tl).mid(14,4,4,7,3,tl); z.part('tail2',(0,14.5,5.5),'tail').mid(10.5,4.4,4,4,4,fur('d87a40','eba065',amp=16)).mid(11.5,8,3,3,2,fur('e08a4c',amp=14)); z.save()
# --- divočák ---
z=Zoo('boar','Divoké prase'); br,bk,bl='52423a','2f2520','6b584c'; f_=fur(br,bk,None,amp=13)
z.part('body',(0,12,0)).mid(5,-8,10,12,8,f_).mid(7,0,9,9,8,f_)
for a,b,d in((3,-8,6),(4,-2,5),(5.6,3,4)): z.mid(a,b,2,2 if d>4 else 1.6,d,fur('221a16',amp=14),px=[('s',q,0,'4a3a30') for q in range(0,d,2)])
z.part('head',(0,12,-8)).mid(7.5,-13,8,8,5,fur(br,bk),px=eye(1,3)+[('s',1,2,bk),('s',2,2,bk)]).mid(9,-16,6,6,3,fur(br,bk)).mid(10.5,-20,4,4,4,fur(bl,br),px=[('f',q,r_,'b58474') for q in range(4) for r_ in range(4)]+[('f',0,1,'4a2c26'),('f',3,1,'4a2c26'),('f',0,2,'4a2c26'),('f',3,2,'4a2c26')]).mid(14.5,-18,3,1,3,br)
z.two(2.6,3.6,-11,3,4,1,fur(bk),rot=(-.15,0,.4),at=(3.5,7.6,-10.5),name='ear',pivot=(3,7.6,-10.5),parent='head',px=[('f',1,1,'9a6e62'),('f',1,2,'9a6e62')])
for g in(-1,1): z.part('tusk'+str(g),(g*2.5,14,-17),'head').box(2 if g>0 else -3,13.6,-18.4,1,1,1,'efe5cc').box(2.4 if g>0 else -3.4,11,-18.6,1,3,1,flat('f7f0dc'))
z.legs(3,-5,5,16,(4,5,4),(3,4,3),f_,fur(bk,sock=('17110e',2),amp=8),step=.4); z.part('tail',(0,8,8)).mid(8,8,1,5,1,bk).mid(12.5,7.6,2,3,2,fur('1c1512')); z.save()
# --- bobr ---
z=Zoo('beaver','Bobr'); br,bk,bl='7a4e2b','5c381d','9c6f45'; f_=fur(br,bk,bl)
z.part('body',(0,18,0)).mid(14,-5,7,8,4,f_).mid(13,-1,9,9,7,f_).mid(16,6,6,5,1,f_)
z.part('head',(0,16.6,-5)).mid(12.5,-10,7,6,6,fur(br,bk,bl),px=eye(1,2)).mid(15,-12,5,4,2,fur(bl,br),px=[('f',q,0,BK) for q in(1,2,3)]+[('f',2,1,BK),('u',1,0,BK),('u',2,0,BK),('u',3,0,BK)]).mid(18.6,-11.6,2,2,1,flat('f09a2e',8),px=[('f',0,1,'c8701a')])
z.two(2.4,11.6,-6,2,2,1,bk,name='ear',pivot=(2.6,12.6,-5.6),parent='head')
z.legs(3,-3,4,21,(3,3,3),(2,1,2),f_,bk,foot=(3,1,4,fur('3d2a1e')),step=0)
z.part('tail',(0,20.4,6)).mid(20.6,6.5,4,2,2,br).mid(21.6,8,6,1,9,lambda s,q,r_,w,hh,k:('6a564a' if (q+r_)%3==0 else '3a2d27',0)); z.save()
# --- ježek ---
z=Zoo('hedgehog','Ježek',64); sp=lambda s,q,r_,w,hh,k:(('e4d3b0','8a6c4a','3a2a1c','5c4530')[(q*3+r_*2+k)%4],0)
z.part('body',(0,21,0)).mid(18,-2.5,6,5,6,sp).mid(17,-1.5,4,1,5,sp).mid(22.4,-3,4,1,6,'cbab84')
for a in(-2.5,-.5,1.5):
    for y,q in((16.2,-1.5),(16,1),(17,3.4)): z.box(a,y,q,1,2,1,sp,rot=(-.6,0,a*.12))
    z.two(2.6,18.4+abs(a)*.3,a,1,1,1,sp,rot=(0,0,.4)); z.two(2.8,20.4,a+.6,1,1,1,sp,rot=(0,0,.3))
z.part('head',(0,21.6,-3)).mid(19.6,-5,4,4,3,fur('d6b892','a98560'),px=[('s',1,1,BK)]).mid(21.6,-7,2,2,2,fur('c9a880'),px=[('f',q,0,BK) for q in(0,1)]+[('u',0,0,BK),('u',1,0,BK)]).two(1.4,18.8,-3.6,1.5,1.5,1,'8a6a4c')
z.legs(1.6,-1.8,2,22.4,(1,1,1),(1,1,1),'a98560','a98560',foot=(1,1,2,flat('8a6446'))); z.save()
# --- jezevec ---
z=Zoo('badger','Jezevec'); gr,bk='8d8a83','231f1d'; f_=fur(gr,'a8a59d',bk,amp=15)
z.part('body',(0,18,0)).mid(14,-6,7,7,5,f_).mid(13.4,-1,8,7.6,8,f_).mid(20.4,-5,6,1,11,bk)
hd=lambda s,q,r_,w,hh,k:(('231f1d' if w>4 and q in(1,2,w-3,w-2) or w<=3 and 0 else WH),0) if s in'uf' else (('231f1d' if r_ in(1,2) else WH if r_<4 else bk),0)
z.part('head',(0,17,-6)).mid(13.6,-11,7,6,6,hd,px=[('s',1,2,'000000'),('s',2,2,'e8e4da')]).mid(16,-14,3,3,3,fur(WH,amp=5),px=[('f',q,0,BK) for q in range(3)]+[('u',q,0,BK) for q in range(3)]+[('s',q,2,bk) for q in range(3)])
z.two(2.4,12.6,-7.4,2,2,1,bk,name='ear',pivot=(2.6,13.6,-7),parent='head',px=[('f',0,0,WH),('f',1,0,WH)])
z.legs(2.8,-4,5,20.2,(3,3,3),(3,2,3),bk,bk,foot=(3,1,4,fur('17130f'),'cfc6b4'),step=0); z.part('tail',(0,16,7)).mid(15.4,6.6,3,3,4,fur('c2bfb6',amp=16),rot=(-.5,0,0)); z.save()
# --- sova ---
z=Zoo('owl','Sova'); br,bk,cr='7d5937','513722','ead9b8'
bar=lambda s,q,r_,w,hh,k:((bk if (r_+q//2)%3==0 and _n(q,r_,k,2)>.35 else br),(_n(q,r_,k,4)-.5)*14); ch=lambda s,q,r_,w,hh,k:(('8a6238' if (r_%2 and (q+r_//2)%3==1) else cr),(_n(q,r_,k,4)-.5)*10) if s=='f' else bar(s,q,r_,w,hh,k)
z.part('body',(0,18,0)).mid(14,-2.5,6,8,5,ch).mid(21,-1.5,4,1.6,4,cr)
F=[('f',q,r_,cr) for q in range(1,7) for r_ in range(1,5)]+[('f',q,5,cr) for q in(2,3,4,5)]+[('f',q,2,c) for q,c in((1,'f7a81e'),(2,BK),(5,BK),(6,'f7a81e'))]+[('f',q,3,'f7a81e') for q in(1,2,5,6)]+[('f',q,1,'6a4326') for q in(1,2,5,6)]+[('f',3,0,cr),('f',4,0,cr)]
z.part('head',(0,14,0)).mid(8,-3.5,8,6,6,bar,px=F).mid(11,-4.5,2,2,1,flat('3a322a'),px=[('f',0,1,'5a5046')]).mid(8,-4.1,8,1,1,bk)
z.two(2,5.4,-2.6,2,3,1,bk,rot=(-.1,0,.3),at=(3,8.4,-2),name='ear',pivot=(2.6,8.4,-2),parent='head')
wg=lambda s,q,r_,w,hh,k:((bk if r_>=hh-2 or (r_%3==2 and q%2) else '6b4a2d' if r_%3==0 else br),(_n(q,r_,k,4)-.5)*12)
z.two(3,14.2,-2,1,6,5,wg,name='wing',pivot=(3.1,14.4,.5)); 
z.items+= [(f'wing{i}',(3 if g>0 else -4,20,-.5,1,2,4),wg,(0,0,0),(3.5*g,21,1.5),(),90+i,None) for i,g in((0,-1),(1,1))]
z.two(.6,22,-.6,2,1,2,cr,name='leg',pivot=(1.5,22,.4)); z.items+=[(f'leg{i}',(.6 if g>0 else -2.6,23,-2,2,1,3),flat('d9a441'),(0,0,0),(1.6*g,23,0),[('f',0,0,BK),('f',1,0,BK),('u',0,0,BK),('u',1,0,BK)],95+i,None) for i,g in((0,-1),(1,1))]
z.part('tail',(0,20.6,2)).mid(20,2,4,5,1,wg,rot=(.35,0,0),at=(0,20,2.4)); z.save()
# --- kachna ---
z=Zoo('duck','Divoká kachna',64); gr='a89f92'; f_=lambda s,q,r_,w,hh,k:(('c6beb2' if (q+r_*2)%4==0 else '8d8478' if (q+r_)%5==0 else gr),(_n(q,r_,k,4)-.5)*8)
z.part('body',(0,20,0)).mid(18,-4,5,4,3,fur('6b3a22','7d4a2e'),px=()).mid(18,-1,5,4,5,f_).mid(18.4,4,3,2,2,'1c1f1d')
gn=fur('1f7a4a','2fa468',amp=12)
z.part('neck',(0,19.5,-3.5)).mid(14.6,-4.6,2,4.4,2,gn,px=[(s_,q,3,WH) for s_ in'frlb' for q in(0,1)]); z.part('head',(0,16,-3.9),'neck').mid(11.6,-6,3,3.6,3.6,gn,px=[('s',1,1,BK),('s',2,1,'5ad090')]).mid(13.6,-9,3,1,3,fur('e6b23a',amp=7),px=[('u',1,0,'5a4418'),('u',0,2,'c08a24'),('u',2,2,'c08a24')])
dw=lambda s,q,r_,w,hh,k:(('2f5fd8' if s in'rl' and r_==2 and 2<=q<=4 else WH if s in'rl' and r_==2 and q in(1,5) else '6d655b' if r_==hh-1 or q%3==2 else '918779'),(_n(q,r_,k,4)-.5)*8)
z.two(2.4,18.2,-2,1,3,6,dw,name='wing',pivot=(2.4,18.6,-1))
z.two(.5,22,.2,1,1,1,'e07a26',name='leg',pivot=(1.2,21.8,.3)); z.items+=[(f'leg{i}',(.2 if g>0 else -2.2,23,-1.4,2,1,3),flat('ee8a2c'),(0,0,0),(1.2*g,23,0),(),95+i,None) for i,g in((0,-1),(1,1))]
z.part('tail',(0,19.4,4.2)).mid(17.6,5,4,1,3,WH,rot=(.35,0,0)).mid(16.6,5,1,1,1,'141816'); z.save()
# --- volavka ---
z=Zoo('heron','Volavka'); gr,dk='93a3b3','5f6d7c'; f_=lambda s,q,r_,w,hh,k:((dk if (q+r_*2)%5==0 else gr),(_n(q,r_,k,4)-.5)*9) if s!='d' else ('e8ecee',0)
z.part('body',(0,11,0)).mid(8,-4,5,5,9,f_,rot=(-.25,0,0),at=(0,11,0)).mid(11,-4.6,3,4,2,fur('e4e8ea'),rot=(-.25,0,0),at=(0,11,0))
nk=lambda s,q,r_,w,hh,k:(('2a2f36' if s=='f' and r_%3 and (q+r_//3)%2 else 'eef1f2'),(_n(q,r_,k,4)-.5)*7)
z.part('neck',(0,9,-3.5)).mid(4,-6.4,3,6,3,nk,rot=(.45,0,0),at=(0,9,-4)).mid(-1,-5.6,2,7,2,nk,rot=(-.12,0,0)).mid(-3,-5.6,2,3,2,nk)
z.part('head',(0,-1.6,-4.6),'neck').mid(-5,-8,3,3,5,fur('f2f4f4',amp=5),px=[('s',q,0,'1b1f26') for q in range(2,5)]+[('s',3,1,'1b1f26'),('s',4,1,'1b1f26')]+[('u',q,r_,'1b1f26') for q in(0,2) for r_ in range(5)]+[('s',1,1,'f4cf2c'),('s',2,1,BK)]).mid(-3.5,-14,1,1,6,flat('e6a838',8),px=[('u',0,0,'7a5418')]).mid(-4,-10,1,1,2,'c98a28').mid(-4.8,-3.4,1,1,4,'1b1f26',rot=(-.35,0,0)).mid(-3.8,-3.4,1,1,3,'1b1f26',rot=(-.6,0,0))
hw=lambda s,q,r_,w,hh,k:(('2b323d' if q>=w-3 or r_==hh-1 and q>3 else dk if (q+r_)%3==0 else gr),(_n(q,r_,k,4)-.5)*9)
z.two(2.4,8.4,-3,1,4,9,hw,rot=(-.25,0,0),at=(2.5,10,0),name='wing',pivot=(2.2,9,-2))
z.two(.7,13,.5,1,5,1,flat('c9a45c',8),name='leg',pivot=(1.1,13,1)); z.items+=[(f'leg{i}',b_,flat('b48e48',8),(0,0,0),(1.2*g,20,1),(),95+i,None) for i,g in((0,-1),(1,1)) for b_ in((.7 if g>0 else -1.7,18,1,1,5,1),(.2 if g>0 else -2.2,23,-1.6,2,1,3),(.7 if g>0 else -1.7,23,1.4,1,1,2))]
z.part('tail',(0,12.6,5.4)).mid(12,4.6,3,1.6,4,fur(dk),rot=(-.3,0,0)); z.save()
# --- mlok ---
z=Zoo('salamander','Mlok',64); ye='f7c61c'; sk=lambda s,q,r_,w,hh,k:((ye if s!='d' and _n(q//2+r_//2*5,(q+r_)//3,k,21)>.6 else '1b181b'),(_n(q,r_,k,4)-.5)*8)
z.part('body',(0,22,0)).mid(21,-4,3,2,8,sk).mid(20.8,-2,4,2,4,sk)
z.part('head',(0,22,-3.5)).mid(20.6,-8,4,2.4,4,lambda s,q,r_,w,hh,k:((ye if s=='u' and q in(0,3) or s in'rl' and r_==0 and q>1 else '1b181b'),0),px=[('s',1,0,BK),('u',0,1,BK),('u',3,1,BK)]).two(1.1,20,-6.4,1,1,1,flat('0b090b'),px=[('s',0,0,'3a3438')])
for i,(g,zz) in enumerate(((-1,-3),(1,-3),(-1,3),(1,3))): z.part(f'leg{i}',(g*1.4,22.4,zz)).box(1.2 if g>0 else -3.2,22,zz-.5,2,1,1,'1b181b').box(2.6 if g>0 else -3.6,22.4,zz-.8,1,1.6,1.6,flat('2a2428'),px=[('u',0,0,ye)])
z.part('tail',(0,22,4)).mid(21.2,4,2,2,4,sk); z.part('tail2',(0,22.4,8),'tail').mid(21.8,8,1,1.6,4,sk); z.save()
# --- rak ---
z=Zoo('crayfish','Rak',64); r1,r2,r3='9a5230','6e3520','c47a48'; sh_=lambda s,q,r_,w,hh,k:((r2 if s in'u' and r_%2 or s in'rl' and q%2 else r3 if _n(q,r_,k,3)>.8 else r1),(_n(q,r_,k,4)-.5)*8); c_=fur(r1,r3,r2)
z.part('body',(0,22.5,0)).mid(20.8,-3,3,2.2,5,c_,px=[('u',1,r_,r2) for r_ in range(5)]); z.part('tail',(0,22.3,2)).mid(21.2,2,3,2,2,sh_).mid(21.6,4,2,1.6,2,sh_); z.part('tail2',(0,22.4,6),'tail').mid(22.4,6,2,1,2,c_).two(.8,22.5,5.8,2,1,2,c_,rot=(0,.5,0))
z.part('head',(0,21.5,-3)).mid(21,-4,2,1.4,1.2,c_).two(.6,20.2,-3.8,1,1,1,flat('15100e'),px=[('s',0,0,'4a4440')]).two(.6,21,-8,.4,.4,5,flat('d08a58'),rot=(-.35,.3,0),at=(.6,21,-3.6))
for i,g in((0,-1),(1,1)): z.part(f'claw{i}',(g*1.4,22.5,-2.3)).box(1 if g>0 else -2,22,-4.6,1,1,3,r1).box(.8 if g>0 else -2.8,21.4,-7,2,2,3,c_).box(.6 if g>0 else -1.6,21.6,-9,1,1.4,2.4,r3).box(1.9 if g>0 else -2.9,21.6,-9.4,1,1.4,2.8,r1)
for i,(g,zz) in enumerate(((-1,-1.4),(1,-1.4),(-1,1),(1,1))):
    z.part(f'leg{i}',(g*1.4,22.6,zz)); [z.box(1.4 if g>0 else -4.4,22.4,zz-.4+o,3,.6,.6,r2,rot=(0,0,g*.42),at=(g*1.4,22.4,zz)) for o in(-.5,.7)]
z.save()
# --- vážka ---
z=Zoo('dragonfly','Vážka',64)
z.part('body',(0,21,0)).mid(20,-1.5,2,2,3,fur('1f86a8','52d0e4')); z.part('head',(0,20.7,-1.5),'body').mid(20.2,-3,1,1.4,1.5,'1a3a48').two(.3,19.8,-3.2,1.4,1.7,1.6,flat('b0305e',14),px=[('s',0,0,'f08ab0'),('f',0,0,'f08ab0')])
z.part('tail',(0,21,1.5),'body').mid(20.4,1.5,1,1,7,lambda s,q,r_,w,hh,k:(('123848' if (r_ if s in'ud' else q)%3==2 else '46c6dc'),0)).mid(20.2,8,1.4,1.2,1.4,'123848')
wg=lambda s,q,r_,w,hh,k:(('24343e' if s in'ud' and q in(0,w-1) and r_==0 else '7fb0c0' if (q+r_)%3==0 or q%4==3 else 'e2f5fa'),0)
for i,(g,zz) in enumerate(((-1,-.9),(1,-.9),(-1,.9),(1,.9))): z.part(f'wing{i}',(g*.6,20,zz),'body').box(.5 if g>0 else -7.5,19.9,zz-1,7,.1,2,wg,rot=(0,g*(.12 if i<2 else -.12),0),at=(0,20,zz))
z.save()
# --- rys ---
z=Zoo('lynx','Rys'); br,bk,bl='c89a62','a57842','f3e8d4'; sp='6a4626'; f_=fur(br,bk,bl,spots=sp)
z.part('body',(0,14,0)).mid(9.4,-7,6,8,7,f_).mid(10,0,5,7,3,f_).mid(9,3,6,8,5,f_)
z.part('head',(0,11,-7)).mid(7,-12,7,6,5,fur(br,bk,bl),px=eye(0,2,'b9cf3a')+[('f',1,2,'b9cf3a'),('f',5,2,'b9cf3a'),('f',1,1,bl),('f',5,1,bl),('f',3,0,sp),('f',2,0,sp),('f',4,0,sp),('s',2,3,sp),('s',3,3,sp)]).mid(10,-14,3,3,2,fur(bl,br,amp=6),px=[('f',1,0,'c4705e'),('u',1,0,'c4705e'),('f',1,1,'5a3a2a')])
z.two(3.2,10,-10.5,1,5,3,fur(bl,amp=12),px=[('s',0,2,sp),('s',2,3,sp),('s',1,4,sp)]).two(2.8,14,-10,1,2,2,bl)
z.two(1.6,4,-9.4,2,3,1,fur(br),name='ear',pivot=(2.4,7,-9),parent='head',px=[('f',0,1,bl),('f',0,2,bl),('b',0,1,BK),('b',1,1,BK)]); z.items+=[(f'ear{i}',(2.2 if g>0 else -3.2,1.4,-9.4,1,3,1),flat(BK,4),(0,0,0),(2.7*g,3,-9),(),95+i,None) for i,g in((0,-1),(1,1))]
z.legs(1.9,-5,5.4,16,(3,5,4),(2,5,2),f_,fur(br,spots=sp),foot=(3,2,4,fur(bl,amp=7),'8a6a4c'),step=.6); z.part('tail',(0,11.6,7.4)).mid(9.6,7.6,2,5,2,fur(br,sock=(BK,2)),rot=(.45,0,0),at=(0,9.6,8)); z.save()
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
