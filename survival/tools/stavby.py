"""Plátno na stavby z kostek: skládání, napojení plotů a schodů a zápis do souboru struktury (.nbt)."""
import gzip, random, struct

DIRS={'north':(0,-1),'south':(0,1),'west':(-1,0),'east':(1,0)}
OPP={'north':'south','south':'north','west':'east','east':'west'}
CW={'north':'east','east':'south','south':'west','west':'north'}
CCW={v:k for k,v in CW.items()}
DATA_VERSION=3955

def parse(s):
    """'oak_stairs[facing=north]' -> ('minecraft:oak_stairs', {'facing':'north'})"""
    s=s.replace('cut_sandstone_stairs','sandstone_stairs').replace('cut_red_sandstone_stairs','red_sandstone_stairs') # řezaný pískovec schody nemá
    n,_,p=s.partition('['); n=n if ':' in n else 'minecraft:'+n
    return n,dict(q.split('=') for q in p.rstrip(']').split(',') if q)

THIN=('stairs','slab','fence','wall','pane','door','lantern','torch','carpet','bed','chest','flower','tulip','poppy','dandelion','cornflower','daisy','bluet','allium','grass','fern','bush','sapling','lily',
      'water','lava','cauldron','bell','chain','ladder','rail','pot','candle','campfire','lectern','composter','stonecutter','grindstone','anvil','banner','leaves','sign','air','hopper','rod','button','plate',
      'wheat','carrots','potatoes','beetroots','cane','cactus','bars','farmland','path','stand','head','skull','snow','_crop','lavender','lupine','reeds','cattail','bluebell','yarrow','heather','duckweed','jigsaw','amethyst_cluster','vine','roots','egg','cake','bamboo','stem','void')
FULL=('grass_block','carved_pumpkin','glowstone','hay_block','snow_block','mushroom_stem','bedrock')
def solid(b):
    if not b: return False
    n=b[0].split(':')[1]
    return n in FULL or not any(t in n for t in THIN)

class Plan:
    """Souřadnice: x doprava, y nahoru (0 = úroveň země), z dopředu; průčelí je na jihu."""
    def __init__(s,seed=0): s.b={}; s.nbt={}; s.ent=[]; s.jig=[]; s.r=random.Random(seed)
    def set(s,x,y,z,b,nbt=None):
        s.b[x,y,z]=parse(b if isinstance(b,str) else s.r.choice(b))
        s.nbt.pop((x,y,z),None)
        if nbt: s.nbt[x,y,z]=nbt
    def add(s,x,y,z,b,nbt=None):
        if s.name(x,y,z) in(None,'air'): s.set(x,y,z,b,nbt)
    def name(s,x,y,z): b=s.b.get((x,y,z)); return b[0].split(':')[1] if b else None
    def fill(s,x0,y0,z0,x1,y1,z1,b):
        for x in range(x0,x1+1):
            for y in range(y0,y1+1):
                for z in range(z0,z1+1): s.set(x,y,z,b)
    def chest(s,x,y,z,facing,loot): s.set(x,y,z,f'chest[facing={facing}]',{'id':'minecraft:chest','LootTable':loot})
    def bed(s,x,z,facing,color,y=1):
        dx,dz=DIRS[facing]; s.set(x,y,z,f'{color}_bed[facing={facing},part=foot]'); s.set(x+dx,y,z+dz,f'{color}_bed[facing={facing},part=head]')
    def door(s,x,z,facing,wood,y=1):
        for h,half in((0,'lower'),(1,'upper')): s.set(x,y+h,z,f'{wood}_door[facing={facing},half={half}]')
    def mob(s,x,y,z,id,**nbt): s.ent.append((x+.5,y,z+.5,{'id':id if ':' in id else 'minecraft:'+id,'PersistenceRequired':Byte(1),**nbt}))
    def link(s,x,y,z,facing,pool,name='minecraft:building_entrance',final='minecraft:structure_void'):
        up=facing=='up'; s.jig.append((x,y,z,'up_north' if up else facing+'_up',name,pool,'rollable' if up else 'aligned',final))
    def slot(s,x,z,pool):
        """Místo, kde se objeví vesničan, kočka a podobně; podlaha zůstane."""
        b=s.b[x,0,z]; s.link(x,0,z,'up',pool,'minecraft:bottom',text(b))
    # --- napojení na sousedy ---
    def finish(s):
        at=lambda x,y,z:s.b.get((x,y,z))
        for (x,y,z),(n,p) in list(s.b.items()):
            k=n.split(':')[1]
            if k.endswith('_stairs'): p['shape']=s.corner(x,y,z,p)
        for (x,y,z),(n,p) in list(s.b.items()):
            k=n.split(':')[1]
            fence=k.endswith('_fence'); pane=k.endswith('glass_pane') or k=='iron_bars'; wall=k.endswith('_wall') and 'banner' not in k
            if not(fence or pane or wall): continue
            c={}
            for d,(dx,dz) in DIRS.items():
                o=at(x+dx,y,z+dz); m=o[0].split(':')[1] if o else ''
                ok=solid(o) or m.endswith('_stairs') and o[1].get('facing')==OPP[d]
                if m.endswith('fence_gate'): ok=not pane and o[1].get('facing','north') not in(d,OPP[d])
                if fence: ok=ok or m.endswith('_fence')
                elif pane: ok=ok or m.endswith('pane') or m=='iron_bars' or m.endswith('_wall') and 'banner' not in m
                else: ok=ok or m.endswith('_wall') and 'banner' not in m or m.endswith('pane') or m=='iron_bars'
                c[d]=ok
            if wall:
                over=at(x,y+1,z); tall=solid(over) or over and over[0].endswith('_wall')
                for d in DIRS: p[d]=('tall' if tall else 'low') if c[d] else 'none'
                line=c['north'] and c['south'] and not c['east'] and not c['west'] or c['east'] and c['west'] and not c['north'] and not c['south']
                p['up']='false' if line and not over else 'true'
            else:
                for d in DIRS: p[d]=str(c[d]).lower()
        return s
    def corner(s,x,y,z,p):
        f=p.get('facing','north'); half=p.get('half','bottom')
        def st(d):
            dx,dz=DIRS[d]; o=s.b.get((x+dx,y,z+dz)); return o[1] if o and o[0].endswith('_stairs') and o[1].get('half','bottom')==half else None
        def can(d): q=st(d); return not q or q.get('facing','north')!=f
        a=st(f)
        if a:
            g=a.get('facing','north')
            if g not in(f,OPP[f]) and can(OPP[g]): return 'outer_left' if g==CCW[f] else 'outer_right'
        a=st(OPP[f])
        if a:
            g=a.get('facing','north')
            if g not in(f,OPP[f]) and can(g): return 'inner_left' if g==CCW[f] else 'inner_right'
        return 'straight'
    # --- zápis ---
    def save(s,path):
        s.finish(); pos=list(s.b)+[j[:3] for j in s.jig]
        lo=[min(p[i] for p in pos) for i in range(3)]; hi=[max(p[i] for p in pos) for i in range(3)]
        pal=[]; ids={}; blocks=[]; jig={j[:3]:j for j in s.jig}
        def state(b):
            k=text(b)
            if k not in ids: ids[k]=len(pal); pal.append({'Name':b[0],**({'Properties':dict(sorted(b[1].items()))} if b[1] else {})})
            return ids[k]
        for q in sorted(set(s.b)|set(jig),key=lambda p:(p[1],p[2],p[0])):
            e={'pos':Ints([q[i]-lo[i] for i in range(3)])}
            if q in jig:
                _,_,_,o,name,pool,joint,final=jig[q]
                e['state']=state(('minecraft:jigsaw',{'orientation':o}))
                e['nbt']={'id':'minecraft:jigsaw','name':name,'target':name,'pool':pool,'joint':joint,'final_state':final,'placement_priority':0,'selection_priority':0}
            else:
                e['state']=state(s.b[q])
                if q in s.nbt: e['nbt']=s.nbt[q]
            blocks.append(e)
        ents=[{'pos':[x-lo[0],float(y-lo[1]),z-lo[2]],'blockPos':Ints([int(x//1)-lo[0],int(y//1)-lo[1],int(z//1)-lo[2]]),'nbt':n} for x,y,z,n in s.ent]
        write(path,{'DataVersion':DATA_VERSION,'size':Ints([hi[i]-lo[i]+1 for i in range(3)]),'palette':pal,'blocks':blocks,'entities':ents})
        return [hi[i]-lo[i]+1 for i in range(3)]

def text(b): return b[0]+('['+','.join(f'{k}={v}' for k,v in sorted(b[1].items()))+']' if b[1] else '')

class Byte(int): pass
class Ints(list): pass
def _tag(v):
    if isinstance(v,Byte): return 1,struct.pack('>b',v)
    if isinstance(v,int): return 3,struct.pack('>i',v)
    if isinstance(v,float): return 6,struct.pack('>d',v)
    if isinstance(v,str): e=v.encode(); return 8,struct.pack('>H',len(e))+e
    if isinstance(v,dict):
        o=b''
        for k,x in v.items(): t,d=_tag(x); e=k.encode(); o+=bytes([t])+struct.pack('>H',len(e))+e+d
        return 10,o+b'\0'
    q=[_tag(x) for x in v]; return 9,bytes([q[0][0] if q else 0])+struct.pack('>i',len(q))+b''.join(d for _,d in q)
def write(path,o):
    t,d=_tag(o)
    with open(path,'wb') as f: f.write(gzip.compress(bytes([t])+b'\0\0'+d,mtime=0))
