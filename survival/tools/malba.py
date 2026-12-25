"""Kreslení textur 16×16 (a větších) po pixelech."""
import math, random, os
from PIL import Image
def h(c): return tuple(int(c[i:i+2],16) for i in (0,2,4)) if isinstance(c,str) else tuple(c[:3])
def sh(c,e): return tuple(max(0,min(255,int(v+e))) for v in h(c))
def mix(a,b,t): a,b=h(a),h(b); return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
class C:
    """Plátno; p() klade pixel, souřadnice mimo plátno tiše zahodí."""
    def __init__(s,w=16,hh=None,seed=0): s.w,s.h=w,hh or w; s.im=Image.new('RGBA',(s.w,s.h)); s.px=s.im.load(); s.r=random.Random(seed)
    def p(s,x,y,c,e=0,a=255):
        x,y=int(round(x)),int(round(y))
        if 0<=x<s.w and 0<=y<s.h and c is not None: s.px[x,y]=sh(c,e)+(a,)
    def has(s,x,y): return 0<=x<s.w and 0<=y<s.h and s.px[x,y][3]>0
    def line(s,x0,y0,x1,y1,c,c2=None,w=1):
        n=int(max(abs(x1-x0),abs(y1-y0))*2)+1
        for i in range(n+1):
            t=i/n
            for k in range(w): s.p(x0+(x1-x0)*t+k,y0+(y1-y0)*t,mix(c,c2 or c,t))
    def blob(s,x,y,rx,ry,c,n=6,light=22):
        for i in range(int(x-rx-1),int(x+rx+2)):
            for j in range(int(y-ry-1),int(y+ry+2)):
                dx,dy=(i-x)/(rx+.01),(j-y)/(ry+.01)
                if dx*dx+dy*dy<=1: s.p(i,j,c,s.r.randint(-n,n)-(dx+dy)*light*.7)
    def noise(s,cs,n=6):
        for i in range(s.w):
            for j in range(s.h): s.p(i,j,s.r.choice(cs),s.r.randint(-n,n))
    def outline(s,k=.45):
        src=s.im.copy().load()
        for x in range(s.w):
            for y in range(s.h):
                if src[x,y][3]: continue
                q=[src[i,j] for i,j in((x-1,y),(x+1,y),(x,y-1),(x,y+1)) if 0<=i<s.w and 0<=j<s.h and src[i,j][3]]
                if q: s.px[x,y]=tuple(int(sum(v[c] for v in q)/len(q)*k) for c in range(3))+(255,)
    def edge(s,k=.72):
        """Ztmaví okraj zespodu a zprava, dodá tvaru objem."""
        src=s.im.copy().load()
        for x in range(s.w):
            for y in range(s.h):
                if src[x,y][3] and (y+1>=s.h or not src[x,y+1][3] or x+1>=s.w or not src[x+1,y][3]): s.px[x,y]=tuple(int(v*k) for v in src[x,y][:3])+(src[x,y][3],)
    def save(s,path): os.makedirs(os.path.dirname(path),exist_ok=True); s.im.save(path)

def leafy(seed,cs,density=.8,spots=()):
    c=C(seed=seed)
    for _ in range(95):
        x,y=c.r.randrange(16),c.r.randrange(16); col=c.r.choice(cs)
        for dx,dy,e in((0,0,10),(1,0,-4),(0,1,-14)): 
            if c.r.random()<density: c.px[(x+dx)%16,(y+dy)%16]=sh(col,e+c.r.randint(-5,5))+(255,)
    for col in spots:
        for _ in range(5): c.p(c.r.randrange(16),c.r.randrange(16),col)
    return c
def bark(seed,cs,style='v'):
    c=C(seed=seed)
    for x in range(16):
        base=c.r.choice(cs); e=c.r.randint(-8,8)
        for y in range(16):
            if c.r.random()<.18: base=c.r.choice(cs)
            c.p(x,y,base,e+c.r.randint(-5,5))
    if style=='v':
        for _ in range(9):
            x,y=c.r.randrange(16),c.r.randrange(16)
            for k in range(c.r.randint(3,8)): c.px[x,(y+k)%16]=sh(cs[-1],-22)+(255,)
    if style=='plates':
        for y in range(0,16,4):
            for x in range(16):
                if (x+y)%5==0 or c.r.random()<.35: c.p(x,(y+(x//5)%3)%16,cs[-1],-26)
    if style=='smooth':
        for _ in range(7):
            x,y=c.r.randrange(14),c.r.randrange(16); c.p(x,y,cs[-1],-18); c.p(x+1,y,cs[-1],-18)
    return c
def rings(seed,wood,brk):
    c=C(seed=seed)
    for x in range(16):
        for y in range(16):
            d=max(abs(x-7.5),abs(y-7.5)); q=int(d+.3*math.hypot(x-7.5,y-7.5))
            c.p(x,y,brk if d>6.6 else wood,(c.r.randint(-6,6)) if d>6.6 else (-20 if q%3==0 else 6)+c.r.randint(-3,3))
    return c
def stripped(seed,wood):
    c=C(seed=seed)
    for x in range(16):
        e=c.r.randint(-9,9)
        for y in range(16): c.p(x,y,wood,e+c.r.randint(-3,3)-(16 if x in(0,15) else 0))
    return c
def planks(seed,wood):
    c=C(seed=seed)
    for row in range(4):
        e=c.r.randint(-6,6); cut=(3,11,6,14)[row]
        for x in range(16):
            for y in range(4): c.p(x,row*4+y,wood,e+(-30 if y==3 else 8 if y==0 else 0)+(-22 if x==cut and y<3 else 0)+c.r.randint(-4,4))
        for _ in range(3):
            x=c.r.randrange(12); y=row*4+c.r.randint(1,2)
            for k in range(4): c.p(x+k,y,wood,e-12)
    return c
def door(seed,wood,style):
    top,bot=C(seed=seed),C(seed=seed+1)
    for c,t in((top,1),(bot,0)):
        for x in range(16):
            for y in range(16):
                e=c.r.randint(-4,4)+(-26 if x in(0,15) or (y==0 if t else y==15) else 10 if x==1 else 0)-(10 if x%4==3 else 0)
                c.p(x,y,wood,e)
        for x in range(1,15): c.p(x,8 if t else 3,wood,-24); c.p(x,7 if t else 2,wood,14)
    for x in range(3,13):
        for y in range(3,7) if style!='diamond' else range(2,8):
            if style=='diamond' and abs(x-7.5)+abs(y-4.5)>3.6: continue
            if style=='slits' and x%3==0: continue
            top.px[x,y]=(0,0,0,0)
    for c,y in((bot,1),(bot,0)): c.p(13,y,'c8a24a',8)
    return top,bot
def trapdoor(seed,wood,style):
    c=C(seed=seed)
    for x in range(16):
        for y in range(16):
            rim=x in(0,1,14,15) or y in(0,1,14,15)
            c.p(x,y,wood,c.r.randint(-4,4)+(-24 if x in(0,15) or y in(0,15) else 8 if rim else -4-10*(x%4==3)))
            if not rim and 5<=y<=10 and x%5 in(2,3): c.px[x,y]=(0,0,0,0)
    return c
STEM=['4f8a34','3f7429','62a042']
def flower(seed,style,col,col2='f2d544',stems=3):
    c=C(seed=seed); r=c.r
    xs={1:[8],2:[5,10],3:[4,8,12]}[stems]
    for i,x in enumerate(xs):
        top=[5,3,6][i%3] if stems>1 else 4
        lean=r.choice((-1,0,1)); c.line(x+lean,top,x,15,STEM[2],STEM[1])
        for y in(10+i%2,12): c.p(x+(1 if i%2 else -1),y,STEM[0]); c.p(x+(2 if i%2 else -2),y-1,STEM[2])
        fx=x+lean
        if style=='spike':
            for y in range(top-3,top+6):
                for dx in((-1,0,1) if (y-top)%2 else (0,)): c.p(fx+dx,y,mix(col,col2,(y-top+3)/9),r.randint(-14,14))
        elif style=='bell':
            for k,(dx,dy) in enumerate(((-2,1),(2,3),(-1,5))): 
                for a,b,e in((0,0,14),(1,0,0),(0,1,-6),(1,1,-16)): c.p(fx+dx+a,top+dy+b-1,col,e)
            c.p(fx,top-1,col,20)
        elif style=='star':
            for dx,dy in((0,-1),(1,0),(0,1),(-1,0)): c.p(fx+dx,top+dy,col,r.randint(-8,14))
            for dx,dy in((1,1),(-1,-1),(1,-1),(-1,1)): c.p(fx+dx,top+dy,col,-22)
            c.p(fx,top,col2)
        elif style=='umbel':
            for dx in range(-2,3): c.p(fx+dx,top-(abs(dx)<2),col,r.randint(-16,10)); c.p(fx+dx,top+1 if abs(dx)==2 else top,col,-18)
        elif style=='drop':
            c.p(fx+1,top,STEM[2]); 
            for dx,dy,e in((1,1,10),(0,2,0),(1,2,8),(2,2,-10),(0,3,-8),(2,3,-20)): c.p(fx+dx,top+dy,col,e)
        elif style=='puff':
            for dx in(-1,0,1):
                for dy in(-1,0,1): c.p(fx+dx,top+dy,col,r.randint(-16,8))
    for _ in range(4): x=r.randint(3,12); c.line(x,15,x+r.choice((-2,2)),12,STEM[1],STEM[2])
    return c
def mushroom(seed,caps,stem='e8dcc0',spots=None,glow=None):
    """caps: seznam (x, y, poloměr, výška, barva)"""
    c=C(seed=seed)
    for x,y,rad,hh,col in caps:
        for yy in range(y,16): 
            for dx in range(-(rad>2),1): c.p(x+dx,yy,stem,-14 if dx==0 and rad>2 else 0)
        for j in range(hh+1):
            w=rad*math.sqrt(max(0,1-(j/(hh+.6))**2))
            for i in range(int(round(x-w-.5)),int(round(x+w+.5))): c.p(i,y-j,col,18*(j/hh)-(i-x)*3+c.r.randint(-5,5)-(20 if j==0 else 0))
        if spots:
            for _ in range(rad+1): c.p(x+c.r.randint(-rad+1,rad-2),y-c.r.randint(1,hh),spots)
        if glow:
            for i in range(x-rad+1,x+rad-1,2): c.p(i,y+1,glow)
    return c
def bush(seed,stage,cs,fruit=None,fc2=None,twig='6b4a2c'):
    """stage 0-3"""
    c=C(seed=seed); size=(3.2,5,6.6,6.6)[stage]
    for dx in(-2,0,2): c.line(8+dx*size/5,15-size,8,15,twig)
    for _ in range((22,60,110,110)[stage]):
        a=c.r.random()*6.283;q=math.sqrt(c.r.random())
        c.p(8+math.cos(a)*q*size*1.1,14.5-size+math.sin(a)*q*size,c.r.choice(cs),c.r.randint(-12,12)-math.sin(a)*q*14)
    if stage>=2 and fruit:
        for _ in range(4 if stage==2 else 10):
            a=c.r.random()*6.283;q=c.r.random()*.85;x,y=8+math.cos(a)*q*size,14-size+math.sin(a)*q*size
            col=fruit if stage==3 else (fc2 or 'f0e8e0'); c.p(x,y,col,16)
            if stage==3: c.p(x+1,y,col,-6);c.p(x,y+1,col,-22)
    return c
def blades(seed,cs,n=9,top=2,spread=3,head=None):
    c=C(seed=seed)
    for i in range(n):
        x=1+i*14/(n-1); y=top+c.r.randint(0,6)
        c.line(x+c.r.uniform(-spread,spread),y,x*.6+3.2,15,cs[-1],cs[0])
        if head and i%2: c.p(x,y,head)
    return c
def ore(seed,cols,n=6):
    """Jen zrnka rudy, kámen pod nimi je z původní hry."""
    c=C(seed=seed)
    pts=[(3,3),(10,2),(6,8),(12,9),(3,12),(10,13),(14,5)]
    for x,y in pts[:n]:
        for dx,dy,k in((0,0,0),(1,0,1),(0,1,1),(1,1,2),(-1,0,1),(2,1,2),(0,-1,0)):
            if c.r.random()<.86: c.p(x+dx,y+dy,cols[k%len(cols)],c.r.randint(-8,8)+(16 if k==0 else 0))
        c.p(x+1,y+2,cols[-1],-50); c.p(x+2,y+2,cols[-1],-60)
    return c
def crystal(seed,col):
    c=C(seed=seed)
    for x in range(16):
        for y in range(16):
            f=((x*2+y)//5+(x-y*2)//7)%4; c.p(x,y,col,(-26,-6,14,38)[f]+c.r.randint(-4,4),225)
    for _ in range(6): x,y=c.r.randrange(15),c.r.randrange(15); c.p(x,y,'ffffff'); c.p(x+1,y+1,col,60)
    return c
def cluster(seed,col):
    c=C(seed=seed)
    for x,top,w,lean in((3,8,2,-1),(7,1,3,0),(11,5,2,1),(13,10,1,1),(1,11,1,-1)):
        for y in range(top,16):
            t=(y-top)/(16-top); half=w*min(1,(y-top+1)/2.5)/2
            for k in range(int(math.ceil(half*2))): c.p(x+lean*(1-t)*2+k-half+.5,y,col,40-k*30+c.r.randint(-6,6))
    return c
def metal_block(seed,col):
    c=C(seed=seed)
    for x in range(16):
        for y in range(16): c.p(x,y,col,(30 if x==0 or y==0 else -38 if x==15 or y==15 else 12 if (x in(1,2) or y in(1,2)) else -10 if y%5==4 else 0)+c.r.randint(-3,3))
    return c
# --- předměty ---
def ingot(col):
    c=C(seed=1)
    for y in range(3):
        for x in range(8): c.p(5+x-y,5+y,col,40-x*2-y*6)
    for y in range(3):
        for x in range(9): c.p(2+x,8+y,col,-4-y*12-x)
        for x in range(2): c.p(11+x-(y>1),7+y-x,col,-44)
    c.outline();return c
def raw(seed,col):
    c=C(seed=seed); c.blob(7.5,8,5,4.4,col,16,34); c.blob(5,6,2,2,sh(col,24),10); c.outline();return c
def gem(col):
    c=C(seed=2)
    for y,(a,b) in enumerate(((6,9),(4,11),(3,12),(3,12),(4,11),(5,10),(6,9),(7,8))):
        for x in range(a,b+1): c.p(x,y+4,col,(46 if x+y<9 else 10 if x<8 else -26)+(-14 if y==2 else 0))
    c.p(6,5,'ffffff');c.p(5,6,'ffffff');c.outline();return c
def tool(kind,col,handle='7a5230'):
    c=C(seed=3)
    P=lambda pts,cc,e=0:[c.p(x,y,cc,e) for x,y in pts]
    if kind=='sword':
        for i in range(9): P([(5+i,10-i)],col,30);P([(6+i,10-i)],col,0);P([(6+i,11-i)],col,-34)
        P([(3,8),(4,9),(5,10),(6,11),(7,12)],handle,-20);P([(4,11),(3,12),(2,13)],handle,10);P([(1,14)],col,-10);return c
    for i in range(10): P([(3+i,13-i)],handle,8);P([(3+i,14-i)] if i else [],handle,-26)
    if kind=='pickaxe':
        P([(4,2),(5,1),(6,1),(7,1),(8,1),(9,2),(10,3),(11,3),(12,4),(12,5),(13,6),(14,7),(14,8),(14,9),(13,10)],col,24)
        P([(5,2),(6,2),(7,2),(8,2),(9,3),(10,4),(11,4),(11,5),(12,6),(13,7),(13,8),(13,9)],col,-20);P([(12,3),(13,2)],handle)
    if kind in('axe','hatchet'):
        k=0 if kind=='axe' else 1
        P([(7,1+k),(8,1+k),(6,2+k),(7,2+k),(8,2+k),(5,3+k),(6,3+k),(7,3+k),(8,3),(9,3),(5,4+k),(6,4+k),(7,4+k),(8,4),(9,4),(10,4)],col,20)
        if not k: P([(5,5),(6,5),(7,5),(8,5),(9,5),(6,6),(7,6),(8,6)],col,-24)
        else: P([(6,6),(7,6),(8,5)],col,-24)
    if kind=='shovel': 
        P([(10,2),(11,1),(12,1),(13,1),(10,3),(11,2),(12,2),(11,3),(10,4),(14,2)],col,24);P([(14,3),(14,4),(13,3),(13,4),(12,4),(12,5),(11,5),(12,3),(13,2)],col,-18)
    if kind=='hoe': P([(6,2),(7,2),(8,2),(9,2),(10,3)],col,24);P([(6,3),(7,3),(8,3),(9,3),(9,4),(10,4),(5,3)],col,-20)
    return c
def armor_icon(part,col):
    rows={'helmet':['..xxxxxxxx..','.xxxxxxxxxx.','.xxxxxxxxxx.','.xxxxxxxxxx.','.xxx....xxx.','.xxx....xxx.','.xx......xx.'],
    'chestplate':['.xx......xx.','xxxx....xxxx','xxxxx..xxxxx','xxxxxxxxxxxx','xx.xxxxxx.xx','...xxxxxx...','...xxxxxx...','...xxxxxx...','...xxxxxx...','...xxxxxx...'],
    'leggings':['..xxxxxxxx..','..xxxxxxxx..','..xxxxxxxx..','..xxx..xxx..','..xxx..xxx..','..xxx..xxx..','..xxx..xxx..','..xxx..xxx..','..xxx..xxx..'],
    'boots':['..xx....xx..','..xx....xx..','..xx....xx..','.xxx....xxx.','xxxx....xxxx','xxxx....xxxx']}[part]
    c=C(seed=4);oy=(16-len(rows))//2
    for y,row in enumerate(rows):
        for x,q in enumerate(row):
            if q=='x': c.p(x+2,y+oy,col,26-y*4-x*2+(12 if y==0 else 0))
    c.outline();return c
def berry(col,n=3,leaf=True):
    c=C(seed=5)
    for x,y in((5,10),(10,11),(8,6))[:n]:
        c.blob(x,y,2.6,2.6,col,14,30);c.p(x-1,y-1,sh(col,90))
        if leaf: c.p(x,y-3,'4f8a34');c.p(x+1,y-3,'62a042')
    c.outline();return c
def meat(col,fat='e8c8b8',cooked=False):
    c=C(seed=6);c.blob(8,8,5.6,4,col,10,24);c.blob(6,7,2.2,1.6,sh(col,24),6)
    for x in range(4,12): c.p(x,4+abs(x-8)//3,fat,0 if not cooked else -60)
    c.line(11,11,13,13,'efe6d2');c.p(14,13,'ffffff');c.p(13,14,'ffffff');c.outline();return c
def pouch(col,marks):
    c=C(seed=7);c.blob(8,9.5,4.6,4.6,col,8,20);c.line(5,5,11,5,'d8c090');c.p(6,3,col);c.p(10,3,col);c.p(7,4,col);c.p(9,4,col);c.p(8,4,col)
    for x,y in((6,9),(9,8),(8,11),(10,11)): c.p(x,y,marks)
    c.outline();return c
