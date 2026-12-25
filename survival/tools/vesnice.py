"""Hezčí vesnice: domy, dílny, ohrady se zvířaty, zahrady a náměstí pro pět druhů krajiny.
Každá stavba je nakreslená tady a uloží se jako struktura; hra z nich vesnice skládá sama místo svých původních domů."""
import os, sys, shutil, json, random
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from stavby import *

V='minecraft:village/'
# Vzhled: krajina -> společné věci a tři styly domů
def style(log,plank,infill,roof,trim,base,wood,color,door=None): return dict(log=log,plank=plank,infill=infill,roof=roof,trim=trim,base=base,wood=wood,color=color,door=door or wood)
COB=['cobblestone','cobblestone','mossy_cobblestone','stone_bricks']; BRI=['stone_bricks','stone_bricks','mossy_stone_bricks','cracked_stone_bricks']
SAND=['cut_sandstone','sandstone','smooth_sandstone']
LAND={
'plains':dict(ground='grass_block',path='dirt_path',water=True,crops=['wheat','carrots','potatoes','beetroots'],flowers=['poppy','oxeye_daisy','cornflower','dandelion','azure_bluet','red_tulip','pink_tulip','survival:lavender','survival:lupine'],bush=['flowering_azalea_leaves[persistent=true]','azalea_leaves[persistent=true]'],leaf='oak_leaves',trunk='oak_log',house='plains',flat=False,styles=[
  style('stripped_oak_log','survival:willow_planks','white_terracotta','dark_oak','spruce',COB,'oak','red'),
  style('spruce_log','oak_planks','calcite','brick','oak',BRI,'spruce','blue'),
  style('dark_oak_log','spruce_planks','survival:beech_planks','deepslate_tile','dark_oak',BRI,'dark_oak','green'),
  style('oak_log','survival:beech_planks','yellow_terracotta','survival:maple','dark_oak',COB,'oak','yellow')]),
'taiga':dict(ground='grass_block',path='dirt_path',crops=['potatoes','wheat','beetroots'],flowers=['fern','oxeye_daisy','survival:bluebell','fern','lily_of_the_valley','survival:heather'],bush=['spruce_leaves[persistent=true]'],leaf='spruce_leaves',trunk='spruce_log',house='taiga',flat=False,styles=[
  style('spruce_log','spruce_planks','survival:pine_planks','dark_oak','spruce',COB,'spruce','red'),
  style('survival:pine_log','survival:pine_planks','spruce_planks','mossy_cobblestone','dark_oak',['mossy_cobblestone','cobblestone','mossy_stone_bricks'],'spruce','green'),
  style('stripped_spruce_log','spruce_planks','light_gray_terracotta','deepslate_tile','spruce',BRI,'dark_oak','orange')]),
'savanna':dict(ground='grass_block',path='dirt_path',crops=['wheat','beetroots','melon'],flowers=['orange_tulip','dandelion','short_grass','red_tulip','allium'],bush=['acacia_leaves[persistent=true]'],leaf='acacia_leaves',trunk='acacia_log',house='savanna',flat=False,styles=[
  style('stripped_acacia_log','acacia_planks','orange_terracotta','acacia','dark_oak',['terracotta','brown_terracotta','packed_mud'],'acacia','yellow'),
  style('acacia_log','birch_planks','yellow_terracotta','mud_brick','acacia',['mud_bricks','packed_mud','mud_bricks'],'acacia','red'),
  style('stripped_jungle_log','jungle_planks','white_terracotta','mangrove','jungle',['mud_bricks','terracotta'],'jungle','cyan')]),
'snowy':dict(ground='grass_block',path='dirt_path',crops=['beetroots','potatoes'],flowers=['white_tulip','fern','survival:snowdrop','lily_of_the_valley'],bush=['spruce_leaves[persistent=true]'],leaf='spruce_leaves',trunk='spruce_log',house='snowy',flat=False,styles=[
  style('stripped_spruce_log','spruce_planks','white_terracotta','warped','spruce',BRI,'spruce','light_blue'),
  style('spruce_log','survival:pine_planks','calcite','spruce','dark_oak',['stone_bricks','andesite','cobblestone'],'spruce','red'),
  style('dark_oak_log','spruce_planks','light_blue_terracotta','deepslate_tile','spruce',['deepslate_bricks','deepslate_bricks','cracked_deepslate_bricks'],'dark_oak','white')]),
'desert':dict(ground='sand',path='smooth_sandstone',crops=['wheat','beetroots','carrots'],flowers=['dead_bush','cactus'],bush=['potted_cactus','potted_dead_bush','potted_azalea_bush'],leaf='jungle_leaves',trunk='stripped_jungle_log',house='desert',flat=True,styles=[
  style('stripped_acacia_log','acacia_planks','smooth_sandstone','sandstone','cut_sandstone',SAND,'acacia','cyan'),
  style('stripped_jungle_log','jungle_planks','white_terracotta','smooth_sandstone','cut_sandstone',['cut_sandstone','chiseled_sandstone','cut_sandstone'],'jungle','orange'),
  style('stripped_dark_oak_log','spruce_planks','orange_terracotta','red_sandstone','cut_red_sandstone',['cut_red_sandstone','red_sandstone','cut_sandstone'],'dark_oak','blue')]),
}
ROOF_FULL={'brick':'bricks','deepslate_tile':'deepslate_tiles','mud_brick':'mud_bricks','mossy_cobblestone':'mossy_cobblestone','sandstone':'sandstone','smooth_sandstone':'smooth_sandstone','red_sandstone':'red_sandstone','cut_sandstone':'cut_sandstone','cut_red_sandstone':'cut_red_sandstone'}
def full(m): return ROOF_FULL.get(m,m+'_planks')

class Builder(Plan):
    def __init__(s,land,st,seed):
        super().__init__(seed); s.land=land; s.L=LAND[land]; s.S=s.L['styles'][st%len(s.L['styles'])]; s.loot=f'minecraft:chests/village/village_{land}_house'
    # --- části domu ---
    def yard(s,x0,z0,x1,z1,lush=.2):
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                s.set(x,0,z,s.L['ground']); 
                if s.r.random()<lush*(.35 if s.land=='desert' else 1): s.flower(x,z)
    def flower(s,x,z):
        f=s.r.choice(s.L['flowers'])
        if f=='cactus': f='dead_bush'
        s.set(x,1,z,f)
    def path(s,x,z0,z1,w=0):
        for z in range(z0,z1+1):
            for i in range(-w,w+1):
                s.set(x+i,0,z,s.L['path']); s.set(x+i,1,z,'air')
    def enter(s,x,z): s.link(x,1,z,'south','minecraft:empty')
    def lantern(s,x,y,z,hang=True): s.set(x,y,z,f'lantern[hanging={str(hang).lower()}]')
    def shell(s,x0,z0,x1,z1,h,y0=1,floor=True,infill=None,frame=True):
        """Hrázděné stěny: nároží a rámy z klád, podezdívka z kamene, mezi tím omítka."""
        S=s.S; log=S['log']; ax=lambda a:f'{log}[axis={a}]'
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                if floor: s.set(x,y0-1,z,S['plank'] if x0<x<x1 and z0<z<z1 else (s.r.choice(S['base']) if y0==1 else ax('x' if z in(z0,z1) else 'z')))
                ex,ez=x in(x0,x1),z in(z0,z1)
                for y in range(y0,y0+h):
                    if not(ex or ez): s.set(x,y,z,'air'); continue
                    if ex and ez: s.set(x,y,z,ax('y')); continue
                    if y==y0+h-1 and frame: s.set(x,y,z,ax('x' if ez else 'z')); continue
                    s.set(x,y,z,s.r.choice(S['base']) if y==1 else infill or S['infill'])
    def window(s,x,y,z,side,w=1,h=2,box=True,shutter=True):
        """Okno s okenicemi a truhlíkem; side říká, na které stěně je."""
        S=s.S; dx,dz=DIRS[side]; ax,az=abs(dz),abs(dx)
        for i in range(w):
            for j in range(h): s.set(x+ax*i,y+j,z+az*i,'glass_pane')
            if box: 
                s.set(x+ax*i+dx,y-1,z+az*i+dz,s.r.choice(s.L['bush']))
                if s.L['flat'] and y>3: s.set(x+ax*i+dx,y-2,z+az*i+dz,f"{S['wood']}_trapdoor[facing={side},half=top,open=false]")
        if shutter:
            for i in(-1,w):
                for j in range(h): s.set(x+ax*i+dx,y+j,z+az*i+dz,f"{S['wood']}_trapdoor[facing={side},open=true]")
    def gable(s,x0,z0,x1,z1,y,axis='x',over=1,infill=None):
        """Sedlová střecha s jinak barevným lemem, trámy ve štítu a hřebenem. Vrací výšku hřebene."""
        S=s.S
        if s.L['flat']: return s.terrace(x0,z0,x1,z1,y)
        a0,a1,b0,b1=(x0,x1,z0,z1) if axis=='x' else (z0,z1,x0,x1)   # a = podél hřebene, b = napříč
        P=(lambda a,yy,b:(a,yy,b)) if axis=='x' else (lambda a,yy,b:(b,yy,a))
        lo,hi=('south','north') if axis=='x' else ('east','west')
        i=0
        while True:
            l,h=b0-over+i,b1+over-i
            if l>h: break
            for a in range(a0-over,a1+over+1):
                m=S['trim'] if a in(a0-over,a1+over) else S['roof']
                if l==h: s.set(*P(a,y+i,l),full(m)); s.set(*P(a,y+i+1,l),f'{m}_slab') if a not in(a0-over,a1+over) else None
                else:
                    s.set(*P(a,y+i,l),f'{m}_stairs[facing={lo}]'); s.set(*P(a,y+i,h),f'{m}_stairs[facing={hi}]')
                    if i>0 and a in(a0-over,a1+over):
                        s.add(*P(a,y+i-1,l),f'{m}_stairs[facing={hi},half=top]'); s.add(*P(a,y+i-1,h),f'{m}_stairs[facing={lo},half=top]')
            if i>0:
                for a in(a0,a1):
                    for b in range(l+1,h):
                        mid=b==(b0+b1)//2; s.set(*P(a,y+i,b),f"{S['log']}[axis=y]" if mid and i!=2 else 'glass_pane' if mid else infill or S['infill'])
                for a in range(a0+1,a1):
                    for b in range(l+1,h): s.set(*P(a,y+i,b),'air')
            elif i==0:
                for a in range(a0,a1+1):
                    for b in range(l+1,h): s.add(*P(a,y,b),S['plank'] if a0<a<a1 and b0<b<b1 else (infill or S['infill']))
            i+=1
        return y+i
    def terrace(s,x0,z0,x1,z1,y):
        """Plochá pouštní střecha s cimbuřím, plachtou a květináči."""
        S=s.S
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                e=x in(x0,x1) or z in(z0,z1); s.set(x,y,z,full(S['trim']) if e else full(S['roof']))
                if e: s.set(x,y+1,z,full(S['trim']) if x in(x0,x1) and z in(z0,z1) else f"{S['trim']}_slab" if (x+z)%2 else full(S['roof']))
        for x in(x0,x1):
            for z in(z0,z1): s.set(x,y+2,z,f"{S['trim']}_slab")
        for z in range(z0,z1+1,2):
            for x,d in((x0-1,'east'),(x1+1,'west')): s.set(x,y-1,z,f"{S['wood']}_button[face=wall,facing={OPP[d]}]")
        if x1-x0>=5 and z1-z0>=5:
            for x in(x0+1,x0+3):
                for z in(z0+1,z0+3): s.set(x,y+1,z,f"{S['wood']}_fence"); s.set(x,y+2,z,f"{S['wood']}_fence")
            for x in range(x0+1,x0+4):
                for z in range(z0+1,z0+4): s.set(x,y+3,z,(S['color'] if (x-x0)%2 else 'white')+'_wool')
            s.set(x0+2,y+1,z0+2,S['color']+'_carpet'); s.set(x1-1,y+1,z1-1,'potted_cactus'); s.set(x1-1,y+1,z0+1,'decorated_pot')
        return y+3
    def chimney(s,x,z,y0,y1):
        for y in range(y0,y1): s.set(x,y,z,s.r.choice(['bricks','bricks','cobblestone'] if not s.L['flat'] else ['mud_bricks']))
        s.set(x,y1,z,'campfire[lit=true]')
        for d,(dx,dz) in DIRS.items(): s.set(x+dx,y1,z+dz,f"{s.S['wood']}_trapdoor[facing={d},open=true]")
    def porch(s,x,z,wood=None):
        """Stříška nad dveřmi na dvou sloupcích."""
        S=s.S; w=S['wood']
        for i in(-1,1):
            for y in(1,2): s.set(x+i,y,z+1,f'{w}_fence')
        for i in(-1,0,1): s.set(x+i,3,z+1,f"{S['trim'] if not s.L['flat'] else S['roof']}_slab"); s.set(x+i,3,z,f"{S['log']}[axis=x]")
        s.path(x,z+1,z+1)
        for y in(1,2): s.set(x,y,z+1,'air')
    def awning(s,x0,x1,y,z,depth=2):
        for x in range(x0,x1+1):
            for i in range(depth): s.set(x,y-(i==depth-1),z+i,(s.S['color'] if (x-x0)%2==0 else 'white')+('_wool' if i<depth-1 else '_carpet') if i<depth-1 else ((s.S['color'] if (x-x0)%2==0 else 'white')+'_wool'))
        for x in(x0,x1):
            for y_ in range(1,y-1): s.set(x,y_,z+depth-1,f"{s.S['wood']}_fence")
    def tree(s,x,z,h=5):
        for y in range(1,h+1): s.set(x,y,z,f"{s.L['trunk']}[axis=y]")
        r=2
        if s.L['leaf']=='spruce_leaves':
            for y in range(2,h+3):
                k=max(0,min(3,(h+3-y+1)//2)) if (h-y)%2 else max(0,min(2,(h+2-y)//2))
                for a in range(-k,k+1):
                    for b in range(-k,k+1):
                        if a*a+b*b<=k*k+.5: s.add(x+a,y,z+b,'spruce_leaves[persistent=true]')
            return
        for a in range(-r,r+1):
            for b in range(-r,r+1):
                for c in range(-1,3):
                    if a*a+b*b+c*c*1.6<=6.3-s.r.random()*1.3: s.add(x+a,h+c,z+b,f"{s.L['leaf']}[persistent=true]")
    def lamp(s,x,z,h=3):
        w=s.S['wood']; s.set(x,1,z,s.S['base'][0]) ; 
        for y in range(2,h+1): s.set(x,y,z,f'{w}_fence')
        s.lantern(x,h+1,z,False)
    def bench(s,x,z,facing,n=2):
        w=s.S['wood']; dx,dz=DIRS[CW[facing]]
        for i in range(n): s.set(x+dx*i,1,z+dz*i,f'{w}_stairs[facing={OPP[facing]}]')
    def table(s,x,z,thing=None):
        w=s.S['wood']; s.set(x,1,z,f'{w}_fence'); s.set(x,2,z,f"{s.S['color']}_carpet") if not thing else s.set(x,2,z,thing)
    def villager(s,x,z): s.slot(x,z,V+s.land+'/villagers')
    def cat(s,x,z): s.slot(x,z,V+'common/cats')

# --- domy ---
def cottage(s):
    """Malý domek se štítem do ulice."""
    s.yard(-4,-4,4,6); s.path(0,4,6)
    s.shell(-3,-3,3,3,4); top=s.gable(-3,-3,3,3,4 if s.L['flat'] else 5,'z') if not s.L['flat'] else s.gable(-3,-3,3,3,5)
    s.window(-2,2,3,'south',1); s.window(2,2,3,'south',1); s.window(-3,2,-1,'west',2); s.window(3,2,-1,'east',2); s.window(0,2,-3,'north',1,box=False)
    s.door(0,3,'north',s.S['door']); s.set(0,3,3,f"{s.S['log']}[axis=x]"); s.set(-1,3,4,'wall_torch[facing=south]'); s.set(1,3,4,'wall_torch[facing=south]')
    s.chimney(2,-2,1,top+1)
    s.bed(-2,-1,'north',s.S['color']); s.chest(-1,1,-2,'south',s.loot); s.set(1,1,-2,'crafting_table'); s.table(2,1); s.set(2,1,2,f"{s.S['wood']}_stairs[facing=south]"); s.set(0,1,0,s.S['color']+'_carpet'); s.lantern(0,4,0); s.set(-2,1,2,'barrel[facing=up]')
    s.villager(0,1); s.lamp(-3,6); s.bench(2,5,'south'); s.enter(0,6)

def family(s,inside=None,color=None):
    """Patrový hrázděný dům, patro přečnívá do ulice."""
    s.yard(-6,-5,6,7); s.path(0,4,7)
    s.shell(-5,-4,5,3,4); s.shell(-5,-4,5,4,4,y0=5)
    top=s.gable(-5,-4,5,4,9)
    for x in(-5,-3,3,5): s.set(x,4,4,f"{full(s.S['trim']) if s.L['flat'] else s.S['wood']+'_planks'}" if s.L['flat'] else f"{s.S['wood']}_stairs[facing=north,half=top]")
    for x in(-3,3): s.window(x if x<0 else 2,2,3,'south',2)
    s.window(-3,6,4,'south',2); s.window(2,6,4,'south',2); s.window(0,6,4,'south',1)
    for z in(-2,1): s.window(-5,6,z,'west',1); s.window(5,6,z,'east',1); s.window(-5,2,z,'west',1,box=False)
    s.door(0,3,'north',s.S['door']); s.set(1,3,4,'wall_torch[facing=south]'); s.set(-1,3,4,'wall_torch[facing=south]')
    s.chimney(4,-3,1,top+1)
    for y in range(1,5): s.set(-4,y,-3,'ladder[facing=south]')
    if inside: inside(s)
    else:
        for x in(0,1,2): s.set(x,1,-3,['smoker[facing=south]','barrel[facing=up]','crafting_table'][x])
        s.table(-2,1); s.set(-3,1,1,f"{s.S['wood']}_stairs[facing=west]"); s.set(-1,1,1,f"{s.S['wood']}_stairs[facing=east]")
    s.bed(-2,-2,'north',s.S['color'],5); s.bed(1,-2,'north','white',5); s.bed(3,2,'south',s.S['color'],5); s.chest(0,5,-3,'south',s.loot); s.set(-1,5,-3,'flower_pot'); s.set(-3,5,2,'bookshelf'); s.set(-4,5,2,'bookshelf')
    s.lantern(0,3,0); s.lantern(0,8,0); s.set(0,5,1,s.S['color']+'_carpet')
    s.villager(1,1); s.villager(-1,0); s.lamp(-5,7); s.bench(3,6,'south',2); s.enter(0,7)

def longhouse(s):
    """Nízký dům s verandou a zahrádkou."""
    s.yard(-7,-4,7,8,.3); s.path(0,4,8)
    s.shell(-6,-3,6,3,4); top=s.gable(-6,-3,6,3,5)
    w=s.S['wood']
    for x in range(-6,7):
        s.set(x,0,4,s.S['plank']); s.set(x,0,5,s.S['plank'])
        for z in(4,5): s.set(x,1,z,'air')
        s.set(x,4,5,f"{s.S['trim']}_slab" ); s.set(x,4,4,f"{s.S['trim']}_slab[type=top]")
        if x in(-6,-2,2,6):
            for y in(1,2,3): s.set(x,y,5,f"{s.S['log']}[axis=y]" if y==3 else f'{w}_fence')
        elif abs(x)>1: s.set(x,1,5,f'{w}_fence')
    for x in(-5,3): s.window(x,2,3,'south',2,box=False)
    for x in(-4,0,4): s.window(x,2,-3,'north',1)
    s.window(-6,2,0,'west',1); s.window(6,2,0,'east',1)
    s.door(0,3,'north',s.S['door']); [(s.set(x,4,4,f"{s.S['trim']}_slab[type=double]"),s.lantern(x,3,4)) for x in(-4,4)]; s.set(5,1,4,f'{w}_stairs[facing=north]'); s.set(-5,1,4,'barrel[facing=up]')
    s.chimney(-5,-2,1,top+1)
    s.bed(5,-1,'north',s.S['color']); s.bed(3,-1,'north',s.S['color']); s.chest(4,1,-2,'south',s.loot); s.table(-3,0); s.set(-4,1,0,f'{w}_stairs[facing=west]'); s.set(-2,1,0,f'{w}_stairs[facing=east]'); s.set(-3,1,-2,'crafting_table'); s.set(-2,1,-2,'furnace[facing=south]'); s.set(1,1,-2,'bookshelf'); s.set(1,2,-2,'potted_fern'); s.lantern(0,4,0)
    for x in list(range(-6,-1))+list(range(2,7)):
        s.set(x,0,7,s.L['ground']); (s.flower(x,7),s.flower(x,6)) if s.land!='desert' or x%3==0 else None
    s.villager(1,1); s.villager(0,-1); s.cat(3,4); s.enter(0,8)

SHOPS={
'butcher':('smoker[facing=south]',['smoker[facing=south,lit=true]','barrel[facing=up]','hay_block'],'butcher','red'),
'cartographer':('cartography_table',['bookshelf','cartography_table','bookshelf'],'cartographer','light_blue'),
'fletcher':('fletching_table',['target','target','hay_block'],'fletcher','white'),
'mason':('stonecutter[facing=south]',['chiseled_stone_bricks','polished_granite','polished_andesite'],'mason','light_gray'),
'tanner':('water_cauldron[level=3]',['brown_wool','barrel[facing=up]','brown_wool'],'tannery','brown'),
'shepherd':('loom[facing=south]',['red_wool','yellow_wool','light_blue_wool'],'shepherd','magenta'),
'fisher':('barrel[facing=up]',['barrel[facing=up]','blue_ice','barrel[facing=south]'],'fisher','cyan')}
def shop(kind):
    def f(s):
        """Krámek s barevnou markýzou, pultem a zbožím venku."""
        work,goods,loot,color=SHOPS[kind]; s.S=dict(s.S,color=color)
        s.yard(-5,-5,5,6,.12); s.path(0,3,6)
        s.shell(-4,-4,4,2,4); top=s.gable(-4,-4,4,2,5,'x')
        for x in range(1,4): s.set(x,1,2,s.S['plank']); s.set(x,2,2,'air'); s.set(x,3,2,'air')
        s.set(2,2,2,{'butcher':'candle[candles=2]','cartographer':'lantern','fletcher':'potted_fern','mason':'flower_pot','tanner':'candle','shepherd':'white_carpet','fisher':'lantern'}[kind])
        s.awning(0,4,4,3,2); s.path(0,3,6)
        s.door(-2,2,'north',s.S['door']); s.path(-2,3,4); s.path(-1,4,4)
        s.window(-4,2,-2,'west',2); s.window(4,2,-2,'east',2); s.window(-1,2,-4,'north',2)
        s.set(-3,3,3,'wall_torch[facing=south]')
        for i,g in enumerate(goods): s.set(1+i,1,3,g)
        s.set(3,2,3,goods[0] if 'wool' in goods[0] or 'barrel' in goods[0] else 'lantern')
        s.set(0,1,-3,work); s.set(1,1,-3,s.S['plank']); s.set(3,1,-3,'barrel[facing=up]'); s.chest(2,1,-3,'south','minecraft:chests/village/village_'+loot)
        s.bed(-3,-2,'north',color); s.set(-1,1,-3,'crafting_table'); s.lantern(0,4,-1); s.set(0,1,-1,color+'_carpet')
        s.chimney(3,-2,1,top+1) if kind=='butcher' else None
        if kind=='mason':
            for x,z,b in((-5,5,'polished_diorite'),(-5,4,'stone_bricks'),(-4,5,'chiseled_stone_bricks')): s.set(x,1,z,b)
            s.set(-5,2,5,'polished_andesite_slab')
        if kind=='fletcher': s.set(5,1,5,'hay_block'); s.set(5,2,5,'target')
        if kind=='tanner':
            for z in(-3,-1): s.set(5,1,z,f"{s.S['wood']}_fence"); s.set(5,2,z,f"{s.S['wood']}_fence")
            s.set(5,2,-2,'brown_wool'); s.set(-5,1,4,'cauldron')
        if kind=='shepherd': s.mob(-4,1,5,'sheep',Color=Byte(6)); s.mob(4,1,6,'sheep',Color=Byte(4))
        if kind=='fisher': s.cat(-3,5)
        if kind=='butcher': s.mob(-4,1,5,'pig')
        s.villager(-1,0); s.enter(0,6)
    return f

def library(s):
    def inside(s):
        for x in range(-2,4):
            for y in(1,2,3): s.set(x,y,-3,'bookshelf')
        s.set(4,1,-1,'bookshelf'); s.set(4,2,-1,'bookshelf'); s.set(-2,1,0,'lectern[facing=south]'); s.set(2,1,0,f"{s.S['wood']}_stairs[facing=east]"); s.set(4,1,2,'bookshelf'); s.set(-4,1,2,'potted_fern')
    family(s,inside)
    for x in(-4,4): s.set(x,3,4,f"{s.S['color']}_wall_banner[facing=south]")

def forge(kind):
    def f(s):
        """Otevřená kovárna s výhní."""
        work,loot={'armorer':('blast_furnace[facing=south]','armorer'),'weaponsmith':('grindstone[face=floor,facing=south]','weaponsmith'),'toolsmith':('smithing_table','toolsmith')}[kind]
        s.yard(-6,-4,6,6,.1); s.path(0,3,6)
        for x in range(0,6):
            for z in range(-3,4): s.set(x,0,z,s.r.choice(['cobblestone','stone_bricks','gravel','andesite'])); s.set(x,1,z,'air')
        s.shell(-5,-3,0,3,4)
        S=s.S
        for x,z in((5,3),(5,-3),(3,3)):
            for y in range(1,5): s.set(x,y,z,f"{S['log']}[axis=y]")
        for x in range(1,6): s.set(x,4,3,f"{S['log']}[axis=x]"); s.set(x,4,-3,f"{S['log']}[axis=x]"); 
        for z in range(-2,3): s.set(5,4,z,f"{S['log']}[axis=z]")
        for x in range(1,5): s.set(x,1,-3,s.r.choice(S['base'])); s.set(x,2,-3,s.r.choice(S['base'])); s.set(x,3,-3,s.r.choice(S['base']))
        top=s.gable(-5,-3,5,3,5)
        # výheň
        for x in(2,3,4):
            for y in(1,2,3): s.set(x,y,-2,'bricks')
        s.set(3,1,-2,'lava_cauldron'); s.set(3,2,-2,'air')
        for y in range(4,top+1): s.set(3,y,-2,'bricks')
        s.set(3,top+1,-2,'campfire[lit=true]')
        s.set(3,1,1,'anvil[facing=west]'); s.set(1,1,-2,work); s.set(4,1,2,'water_cauldron[level=3]'); s.set(4,1,-1,'barrel[facing=up]'); s.lantern(2,4,1) 
        s.set(1,1,2,'chipped_anvil[facing=north]') if kind=='toolsmith' else s.set(1,1,2,'iron_block' if kind=='armorer' else 'stripped_oak_log')
        for y in(1,2): s.set(0,y,0,'air')
        s.door(0,0,'west',S['door'])
        s.window(-3,2,3,'south',2); s.window(-5,2,-1,'west',2); s.window(-3,2,-3,'north',2)
        s.bed(-4,-1,'north',S['color']); s.chest(-3,1,-2,'south','minecraft:chests/village/village_'+loot); s.set(-4,1,2,'crafting_table'); s.lantern(-3,4,0)
        s.villager(-2,0); s.lamp(-5,6); s.set(6,1,4,'hay_block'); s.enter(0,6)
    return f

def chapel(s):
    """Kaple s věžičkou a vitrážemi."""
    s.S=dict(s.S,infill={'desert':'smooth_sandstone','savanna':'white_terracotta'}.get(s.land,'calcite'))
    s.yard(-5,-7,5,8,.25); s.path(0,5,8)
    s.shell(-3,-6,3,3,5); s.gable(-3,-6,3,3,6,'z')
    base=s.S['base']
    for x in range(-2,3):
        for z in range(2,7):
            e=abs(x)==2 or z in(2,6)
            for y in range(0,12):
                if y and not e: s.set(x,y,z,'air')
                else: s.set(x,y,z,s.r.choice(base) if y<8 or abs(x)==2 and z in(2,6) or y==11 or not e else 'air') if (y<8 or e) else None
    for x in range(-2,3):
        for z in range(2,7): s.set(x,8,z,s.S['plank'])
    top=12; r=s.S['roof'] if not s.L['flat'] else s.S['trim']
    for i in range(0,3):
        for x in range(-3+i,4-i):
            for z in range(1+i,8-i):
                ed=[]; 
                if z==1+i: ed='south'
                elif z==7-i: ed='north'
                elif x==-3+i: ed='east'
                elif x==3-i: ed='west'
                if ed: s.set(x,top+i,z,f'{r}_stairs[facing={ed}]')
                else: s.set(x,top+i,z,full(r) if i<2 else 'air')
    s.set(0,14,4,full(r)); s.set(0,15,4,f"{s.S['wood']}_fence"); s.set(0,16,4,'lightning_rod')
    s.set(0,10,4,'bell[attachment=ceiling,facing=north]'); s.set(0,11,4,s.S['plank']); 
    s.door(0,6,'north',s.S['door']); s.path(0,7,8)
    for y in(1,2,3): s.set(0,y,2,'air')
    for y,c in((4,'blue'),(5,'light_blue'),(6,'yellow')): s.set(0,y,6,f'{c}_stained_glass_pane')
    for z,c in((-4,'red'),(-1,'yellow')):
        for x,side in((-3,'west'),(3,'east')):
            for y,q in((2,c),(3,'orange'),(4,c)): s.set(x,y,z,f'{q}_stained_glass_pane')
    for y,q in((2,'blue'),(3,'magenta'),(4,'light_blue')): s.set(0,y,-6,f'{q}_stained_glass_pane')
    s.set(0,1,-5,'brewing_stand'); s.set(-1,1,-5,'candle[candles=3,lit=true]'); s.set(1,1,-5,'candle[candles=3,lit=true]')
    for z in(-3,-1): 
        for x in(-2,2): s.set(x,1,z,f"{s.S['wood']}_stairs[facing=south]")
        s.set(0,1,z,'red_carpet')
    s.set(0,1,-2,'red_carpet'); s.set(0,1,0,'red_carpet')
    s.chest(2,1,-5,'south','minecraft:chests/village/village_temple'); s.bed(-2,0,'south','white'); s.lantern(0,5,-2)
    s.villager(1,0); s.lamp(-4,8); s.lamp(4,8); s.tree(-5,-5,4) if s.land in('plains','taiga') else None; s.enter(0,8)

def tavern(s):
    """Hospoda se zahrádkou, vývěsním štítem a dvěma patry."""
    s.yard(-8,-6,8,8,.12); s.path(0,5,8)
    s.shell(-7,-5,7,3,4); s.shell(-7,-5,7,4,4,y0=5); top=s.gable(-7,-5,7,4,9)
    # vikýře
    if not s.L['flat']:
        for x in(-4,4):
            for y in(10,11): 
                for i in(-1,1): s.set(x+i,y,4,f"{s.S['log']}[axis=y]")
            s.set(x,10,4,s.S['infill']); s.set(x,11,4,'glass_pane')
            for i,f_ in((-2,'east'),(2,'west')): 
                for z in(3,4,5): s.set(x+i,11,z,f"{s.S['trim']}_stairs[facing={f_}]")
            for i,f_ in((-1,'east'),(1,'west')):
                for z in(2,3,4,5): s.set(x+i,12,z,f"{s.S['trim']}_stairs[facing={f_}]")
            for z in(1,2,3,4,5): s.set(x,13,z,f"{s.S['trim']}_slab"); s.set(x,12,z,s.S['plank']) if z<5 else None
    for x in(-7,-5,-1,1,5,7): 
        if not s.L['flat']: s.set(x,4,4,f"{s.S['wood']}_stairs[facing=north,half=top]")
    for x in(-5,3): s.window(x,2,3,'south',2)
    for x in(-5,-1,3): s.window(x,6,4,'south',2)
    for z in(-3,1): s.window(-7,2,z,'west',1); s.window(7,2,z,'east',1); s.window(-7,6,z,'west',1); s.window(7,6,z,'east',1)
    s.door(0,3,'north',s.S['door']); s.path(0,4,5)
    s.set(2,3,4,f"{s.S['color']}_wall_banner[facing=south]"); s.set(-2,3,4,f"{s.S['color']}_wall_banner[facing=south]")
    w=s.S['wood']
    for x in range(1,6): s.set(x,1,-2,f"{s.S['log']}[axis=x]" if x%2 else s.S['plank'])
    for x in range(1,7): s.set(x,1,-4,'barrel[facing=south]'); s.set(x,2,-4,'barrel[facing=south]' if x%2 else 'bookshelf')
    s.set(3,2,-2,'candle[candles=2,lit=true]')
    for x,z in((-5,0),(-5,-3),(-2,1),(4,1)):
        s.table(x,z,'candle[lit=true]'); s.set(x+1,1,z,f'{w}_stairs[facing=east]'); 
        if x>-7+1: s.set(x-1,1,z,f'{w}_stairs[facing=west]')
    s.set(-3,1,-4,'smoker[facing=south,lit=true]'); s.chimney(-3,-5,1,top+1); s.set(-2,1,-4,'crafting_table')
    for y in range(1,5): s.set(6,y,2,'ladder[facing=west]')
    for x in(-5,-2,1,4): s.bed(x,-3,'north',s.S['color'] if x%2 else 'white',5)
    s.chest(5,5,-4,'south',s.loot); s.lantern(-3,3,0); s.lantern(3,3,0); s.lantern(0,8,0)
    for x in(-6,-5,5,4): s.set(x,0,6,s.L['path'])
    for x in(-5,5): s.table(x,6); s.set(x-1,1,6,f'{w}_stairs[facing=west]'); s.set(x+1,1,6,f'{w}_stairs[facing=east]')
    s.lamp(-2,8); s.lamp(2,8); s.villager(0,1); s.villager(0,-1); s.villager(-3,2); s.cat(1,2); s.enter(0,8)

# --- zvířata ---
def fence(s,x0,z0,x1,z1,gate=None):
    w=s.S['wood']
    for x in range(x0,x1+1):
        for z in range(z0,z1+1):
            if x in(x0,x1) or z in(z0,z1):
                if (x,z)==gate: s.set(x,1,z,f'{w}_fence_gate[facing=south]')
                else:
                    s.set(x,1,z,f"{s.S['log']}[axis=y]" if x in(x0,x1) and z in(z0,z1) else f'{w}_fence')
                    if x in(x0,x1) and z in(z0,z1): s.lantern(x,2,z,False) if z==z1 else s.set(x,2,z,f"{s.S['trim']}_slab")
def pen(animals,shed=True):
    def f(s):
        """Výběh s přístřeškem, žlabem a senem."""
        s.yard(-6,-6,6,5,.12)
        for x in range(-4,5):
            for z in range(-4,4):
                if s.r.random()<.22: s.set(x,0,z,'coarse_dirt' if s.land!='desert' else 'sandstone'); s.set(x,1,z,'air')
        fence(s,-5,-5,5,4,(0,4)); s.path(0,5,5)
        if shed:
            for x in range(-5,1):
                for z in(-5,-4,-3): s.set(x,0,z,s.S['plank']); s.set(x,1,z,'air')
                for y in(1,2,3): s.set(x,y,-5,s.S['plank'])
            for y in(1,2,3): 
                s.set(-5,y,-4,s.S['plank']); s.set(-5,y,-3,f"{s.S['log']}[axis=y]"); s.set(0,y,-5,f"{s.S['log']}[axis=y]"); s.set(-5,y,-5,f"{s.S['log']}[axis=y]")
                s.set(0,y,-3,f"{s.S['wood']}_fence")
            for x in range(-6,2):
                for i,z in enumerate((-2,-3,-4,-5)): s.set(x,3+i//2+(0 if i%2==0 else 0),z,f"{s.S['roof']}_slab[type={'top' if i%2 else 'bottom'}]")
                for z in(-4,-5): s.add(x,4,z,f"{s.S['roof']}_slab")
            s.set(-4,1,-4,'hay_block[axis=x]'); s.set(-3,1,-4,'hay_block[axis=y]'); s.set(-4,2,-4,'hay_block[axis=y]'); s.lantern(-2,2,-2)
        s.set(3,1,-4,'water_cauldron[level=3]'); s.set(4,1,-4,'hay_block[axis=z]'); s.set(4,1,-3,'composter[level=4]')
        P=[(-3,0),(2,1),(-1,2),(3,-1),(0,-1),(-2,-2)]
        for (x,z),a in zip(P,animals):
            a,nb=a if isinstance(a,tuple) else (a,{}); s.set(x,1,z,'air'); s.mob(x,1,z,a,**nb)
        s.enter(0,5)
    return f
SHEEP=[('sheep',{'Color':Byte(c)}) for c in(0,6,4,12)]
BABY={'Age':-24000}
def stable(animals):
    def f(s):
        """Velká stodola se stáními."""
        s.yard(-6,-5,6,6,.1); s.path(0,4,6,1)
        s.S=dict(s.S,infill=s.S['plank'])
        s.shell(-5,-4,5,3,5); top=s.gable(-5,-4,5,3,6,'x')
        for x in range(-4,5):
            for z in range(-3,3): s.set(x,0,z,'coarse_dirt' if (x+z)%3 else 'packed_mud')
        for x in(-1,0,1):
            for y in(1,2,3): s.set(x,y,3,'air')
        for x in(-2,2):
            for y in(1,2,3,4): s.set(x,y,3,f"{s.S['log']}[axis=y]")
        for x in(-1,0,1): s.set(x,1,3,f"{s.S['wood']}_fence_gate[facing=south]")
        for x in(-2,2):
            for z in(-3,-2,-1): s.set(x,1,z,f"{s.S['wood']}_fence")
        s.window(-4,2,3,'south',1); s.window(4,2,3,'south',1); s.window(-5,2,0,'west',1); s.window(5,2,0,'east',1)
        for x in(-4,4): s.set(x,1,-3,'hay_block[axis=y]'); s.set(x,1,2,'hay_block[axis=x]')
        s.set(-3,1,-3,'water_cauldron[level=3]'); s.set(3,1,-3,'water_cauldron[level=3]'); s.lantern(0,5,0); s.lantern(-3,5,0); s.lantern(3,5,0); s.set(-4,2,-3,'hay_block[axis=y]')
        for (x,z),a in zip([(-3,-1),(3,-1),(0,-2),(0,1)],animals):
            a,nb=a if isinstance(a,tuple) else (a,{}); s.mob(x,1,z,a,**nb)
        s.chest(4,2,-3,'south','minecraft:chests/village/village_tannery'); s.set(-6,1,5,'hay_block'); s.set(-5,1,5,'hay_block[axis=x]'); s.set(5,1,5,'barrel[facing=up]'); s.lamp(-3,6); s.enter(0,6)
    return f
def coop(s):
    """Kurník na nožkách a slepice kolem."""
    s.yard(-5,-5,5,5,.15); fence(s,-5,-5,5,4,(0,4)); s.path(0,5,5); w=s.S['wood']
    for x in(-3,1):
        for z in(-4,-1): s.set(x,1,z,f"{s.S['log']}[axis=y]")
    for x in range(-3,2):
        for z in range(-4,0):
            s.set(x,2,z,s.S['plank'])
            for y in(3,4): s.set(x,y,z,s.S['infill'] if x in(-3,1) or z in(-4,-1) else 'air')
    s.set(-1,3,-1,'air'); s.set(-1,4,-1,f"{w}_trapdoor[facing=south,open=true]"); s.set(-3,4,-2,'glass_pane') ; s.set(1,4,-2,'glass_pane'); s.set(-2,3,-3,'hay_block'); s.set(0,3,-3,'hay_block')
    r=s.S['roof']
    for x in range(-4,3):
        s.set(x,5,0,f'{r}_stairs[facing=north]'); s.set(x,5,-5,f'{r}_stairs[facing=south]'); s.set(x,6,-1,f'{r}_stairs[facing=north]'); s.set(x,6,-4,f'{r}_stairs[facing=south]'); s.set(x,7,-2,f'{r}_slab'); s.set(x,7,-3,f'{r}_slab'); 
        for z in(-4,-3,-2,-1): s.add(x,5,z,s.S['infill'] if x in(-3,1) else 'air') if -3<=x<=1 else None
        for z in(-3,-2): s.set(x,6,z,s.S['plank'])
    s.set(-1,1,1,f'{w}_stairs[facing=north]'); s.set(-1,2,0,f'{w}_stairs[facing=north]')
    s.set(3,1,-3,'hay_block'); s.set(3,1,-2,'water_cauldron[level=3]'); s.set(3,1,2,'composter[level=3]')
    for x,z in((-3,2),(2,1),(0,2),(3,0),(-2,1)): s.set(x,1,z,'air'); s.mob(x,1,z,'chicken',**(BABY if x==0 else {}))
    s.enter(0,5)
def pond(s):
    """Jezírko s kachnami, můstkem a rákosím."""
    s.yard(-7,-6,7,6,.3); s.path(0,5,6); w=s.S['wood']
    for x in range(-6,7):
        for z in range(-5,5):
            d=(x/5.6)**2+(z/4.2)**2+s.r.random()*.12
            if d<1:
                s.set(x,0,z,'water'); s.set(x,1,z,'air')
                if s.r.random()<.12: s.set(x,1,z,s.r.choice(['lily_pad','survival:pink_water_lily','survival:white_water_lily']))
            elif d<1.3:
                s.set(x,0,z,s.r.choice(['sand','gravel',s.L['ground']])); s.set(x,1,z,'air')
    for z in range(-5,6):
        s.set(0,0 if abs(z)>4 else 0,z,s.L['path'] if abs(z)>4 else 'water'); s.set(0,1,z,f"{w}_slab"); 
        for x in(-1,1): s.set(x,1,z,f"{w}_slab"); 
        if z in(-4,0,4):
            for x in(-2,2): s.set(x,0,z,f"{s.S['log']}[axis=y]"); s.set(x,1,z,f'{w}_fence'); s.lantern(x,2,z,False) if z else s.set(x,2,z,f'{w}_fence')
    s.set(0,1,-5,'air');[s.set(x,1,-5,'air') for x in(-1,1)]
    s.bench(4,5,'north',2); s.bench(-5,5,'north',2)
    for x,z in((-4,-1),(-3,1),(4,0),(3,-2)): s.set(x,1,z,'air'); s.mob(x,1,z,'survival:duck')
    s.enter(0,6)
def farm(big):
    def f(s):
        """Políčka s cestičkou, strašákem a kompostem."""
        n=7 if big else 4; s.yard(-n-1,-6,n+1,5,.2); w=s.S['wood']
        for x in range(-n,n+1):
            for z in range(-5,4):
                e=abs(x)==n or z in(-5,3)
                if e: s.set(x,0,z,f"{s.S['log']}[axis={'x' if z in(-5,3) else 'z'}]"); s.set(x,1,z,'air')
        cols=[x for x in range(-n+1,n)]
        for x in cols:
            for z in range(-4,3):
                if x==0: s.set(x,0,z,s.L['path']); s.set(x,1,z,'air'); continue
                if abs(x)%4==2 and z==-1: s.set(x,0,z,'water'); s.set(x,1,z,f"{w}_trapdoor[half=bottom,open=false]"); continue
                k=(0 if x<0 else 1)+(2 if big and abs(x)>3 else 0); c=s.L['crops'][k%len(s.L['crops'])]
                s.set(x,0,z,'farmland[moisture=7]')
                if c=='melon':
                    if (x+z)%3==0: s.set(x,0,z,'grass_block'); s.set(x,1,z,'melon')
                    else: s.set(x,1,z,f'melon_stem[age={s.r.randint(3,7)}]')
                else: s.set(x,1,z,f"{c}[age={s.r.randint(2,7) if c!='beetroots' else s.r.randint(1,3)}]")
        s.set(0,0,3,s.L['path']); s.path(0,3,5)
        # strašák
        x,z=(-3 if big else -2),-3; s.set(x,0,z,'coarse_dirt'); s.set(x,1,z,f'{w}_fence'); s.set(x,2,z,'hay_block[axis=y]'); s.set(x-1,2,z,f'{w}_fence'); s.set(x+1,2,z,f'{w}_fence'); s.set(x,3,z,'carved_pumpkin[facing=south]')
        s.set(2,1,4,'composter[level=5]'); s.set(-2,1,4,'barrel[facing=up]'); s.set(-3,1,4,'hay_block'); s.lamp(3,5) 
        s.villager(0,1); s.enter(0,5)
    return f
def windmill(s):
    """Větrný mlýn s plátěnými lopatkami."""
    s.yard(-6,-6,6,7,.2); s.path(0,4,7); S=s.S
    for y in range(0,13):
        r=3.6 if y<4 else 3.2 if y<8 else 2.6
        for x in range(-4,5):
            for z in range(-4,5):
                d=(x*x+z*z)**.5
                if d>r: continue
                edge=d>r-1
                if y==0: s.set(x,y,z,S['plank'] if not edge else s.r.choice(S['base'])); continue
                if edge: s.set(x,y,z,s.r.choice(S['base']) if y<4 else S['plank'] if y in(4,8) else S['infill'])
                else: s.set(x,y,z,S['plank'] if y in(4,8) else 'air')
    r=S['roof'] if not s.L['flat'] else S['trim']
    for i,q in enumerate((3.6,2.9,2.2,1.4,.5)):
        for x in range(-4,5):
            for z in range(-4,5):
                if (x*x+z*z)**.5<=q: s.set(x,13+i,z,full(r))
    for y in range(1,6): s.set(-2,y,0,'ladder[facing=east]')
    s.door(0,3,'north',S['door']); s.set(0,3,3,s.r.choice(S['base'])); 
    for y in(6,): s.set(0,y,3,'glass_pane'); s.set(3,y,0,'glass_pane'); s.set(-3,y,0,'glass_pane')
    # lopatky
    cy,z=10,4; s.set(0,cy,3,f"{S['log']}[axis=z]"); s.set(0,cy,z,f"{S['log']}[axis=z]")
    for dx,dy,ox,oy in((1,0,0,1),(-1,0,0,-1),(0,1,-1,0),(0,-1,1,0)):
        for i in range(1,6):
            s.set(dx*i,cy+dy*i,z,f"{S['wood']}_planks")
            if i>1: s.set(dx*i+ox,cy+dy*i+oy,z,'white_wool'); 
    for x in(-2,2): s.set(x,1,-1,'hay_block'); 
    s.set(1,1,-2,'composter[level=2]'); s.chest(-1,1,-2,'south',s.loot)
    s.bed(0,-1,'north',S['color'],5); s.lantern(0,3,0); s.lantern(0,7,0); s.set(3,1,5,'hay_block'); s.set(4,1,5,'hay_block[axis=x]'); s.set(3,2,5,'hay_block[axis=z]'); s.set(-4,1,5,'barrel[facing=up]')
    s.villager(0,1); s.enter(0,7)
def market(s):
    """Tři pestré stánky u cesty."""
    s.yard(-7,-4,7,5,.08); w=s.S['wood']
    for x in range(-7,8):
        for z in range(1,5): s.set(x,0,z,s.L['path'] if s.r.random()<.8 else s.r.choice(['gravel','coarse_dirt'])if s.land!='desert' else 'cut_sandstone'); s.set(x,1,z,'air')
    G=[(-5,'red',['melon','pumpkin','hay_block']),(0,'yellow',['potted_poppy','potted_cornflower','potted_red_tulip']),(5,'light_blue',['barrel[facing=up]','decorated_pot','cake'])]
    for cx,col,goods in G:
        for x in(-2,2):
            for z in(-3,0):
                for y in range(1,4 if z else 3): s.set(cx+x,y,z,f'{w}_fence')
        for x in range(-2,3):
            c=col if x%2==0 else 'white'
            s.set(cx+x,4,-3,c+'_wool'); s.set(cx+x,4,-2,c+'_wool'); s.set(cx+x,3,-1,c+'_wool'); s.set(cx+x,3,0,c+'_wool'); s.set(cx+x,3,-3,s.S['plank']) if abs(x)<2 else None
            if abs(x)<2: s.set(cx+x,1,0,f'{w}_slab[type=top]'); s.set(cx+x,2,0,goods[x+1]) if 'hay' not in goods[x+1] else s.set(cx+x,1,0,'hay_block')
            s.set(cx+x,0,-1,s.S['plank']);s.set(cx+x,0,-2,s.S['plank']); s.set(cx+x,1,-2,'air'); s.set(cx+x,1,-1,'air')
        s.set(cx+1,1,-2,'barrel[facing=up]'); s.lantern(cx,3,-2)
        s.villager(cx,-1) if cx else None
    s.set(-7,1,2,'hay_block'); s.lamp(7,3); s.cat(2,3); s.enter(0,5)
def garden(s):
    """Včelín a altánek mezi záhony."""
    s.yard(-6,-6,6,6,.55); w=s.S['wood']
    for z in range(-1,7): s.path(0,z,z)
    for x in range(-2,3):
        for z in range(-5,0):
            c=abs(x)==2 and z in(-5,-1); s.set(x,0,z,s.S['plank']); s.set(x,1,z,'air')
            if c:
                for y in(1,2,3): s.set(x,y,z,f"{s.S['log']}[axis=y]")
            elif abs(x)==2 or z==-5: s.set(x,1,z,f'{w}_fence')
    r=s.S['roof'] if not s.L['flat'] else s.S['trim']
    for i in range(3):
        for x in range(-3+i,4-i):
            for z in range(-6+i,1-i):
                e='south' if z==-6+i else 'north' if z==-i else 'east' if x==-3+i else 'west' if x==3-i else None
                s.set(x,4+i,z,f'{r}_stairs[facing={e}]' if e else ('air' if i==0 else full(r)))
    s.set(0,7,-3,f'{r}_slab'); s.lantern(0,4,-3); s.table(0,-3); s.set(-1,1,-3,f'{w}_stairs[facing=west]'); s.set(1,1,-3,f'{w}_stairs[facing=east]')
    bee={'id':'minecraft:beehive','bees':[{'entity_data':{'id':'minecraft:bee'},'ticks_in_hive':0,'min_ticks_in_hive':600} for _ in range(2)]}
    for x in(-5,-4,4): s.set(x,1,1,f"{s.S['log']}[axis=y]"); s.set(x,2,1,'beehive[facing=south,honey_level=3]',bee); s.set(x,3,1,f"{s.S['trim']}_slab"); s.set(x,1,2,'air')
    for x in(-6,6):
        for z in range(-6,6,1): s.set(x,1,z,s.r.choice(s.L['bush']) if s.land!='desert' else 'mud_brick_wall')
    s.tree(4,-4,4) if s.land!='desert' else s.set(4,1,-4,'potted_cactus'); s.bench(3,5,'north',2) ; s.mob(-3,1,3,'rabbit')
    s.lamp(-2,5); s.enter(0,6)
def treehouse(s):
    """Dům v koruně stromu."""
    s.yard(-5,-5,5,6,.35); s.path(0,2,6); w=s.S['wood']
    for y in range(1,12):
        for x in(-1,0):
            for z in(-1,0): s.set(x,y,z,f"{s.L['trunk']}[axis=y]")
    for x,z in((-2,0),(1,-1),(0,1),(-1,-2)): s.set(x,1,z,f"{s.L['trunk']}[axis={'x' if z in(0,-1) and x in(-2,1) else 'z'}]")
    for x in range(-4,4):
        for z in range(-4,4): s.add(x,6,z,s.S['plank'])
    for x in range(-4,4):
        for z in range(-4,4):
            if x in(-4,3) or z in(-4,3): s.set(x,7,z,f'{w}_fence')
    for x in(-3,2):
        for z in(-3,1):
            for y in(7,8,9): s.set(x,y,z,f"{s.S['log']}[axis=y]")
    for x in range(-3,3):
        for z in range(-3,2):
            if x in(-3,2) or z in(-3,1):
                for y in(7,8,9): s.add(x,y,z,s.S['plank'] if y!=8 or (x+z)%2 else 'glass_pane')
            s.add(x,10,z,s.S['plank'])
    for y in(7,8): s.set(1,y,1,'air')
    for x in range(-4,4):
        for z in range(-4,3): s.add(x,11,z,f"{s.S['roof']}_slab") if s.r.random()<.95 else None
    for a in range(-6,6):
        for b in range(-6,6):
            for c in range(10,16):
                d=((a+.5)/5.4)**2+((b+.5)/5.4)**2+((c-12)/2.9)**2
                if d<1-s.r.random()*.25: s.add(a,c,b,f"{s.L['leaf']}[persistent=true]")
    for y in range(1,7): s.set(1,y,0,'ladder[facing=east]')
    s.set(1,7,0,'air'); s.bed(-2,-1,'south','lime',7); s.chest(0,7,-2,'south',s.loot) ; s.lantern(1,9,-2) ; s.lantern(-4,5,3); s.lantern(3,5,3); s.lantern(3,5,-4); s.lantern(-4,5,-4)
    s.bench(3,4,'west',2); s.mob(-3,1,3,'rabbit'); s.villager(2,3); s.enter(0,6)

# --- náměstí ---
def center(kind):
    def f(s):
        n=8; L=s.L; w=s.S['wood']
        for x in range(-n,n+1):
            for z in range(-n,n+1):
                d=(x*x+z*z)**.5
                if d>n+.6 and min(abs(x),abs(z))>1: s.set(x,0,z,L['ground']); s.flower(x,z) if s.r.random()<.5 else None; continue
                ring=6.6<d<=7.6 or 3.4<d<=4.4
                s.set(x,0,z,s.r.choice(['polished_andesite','stone_bricks'] if ring else ['cobblestone','stone_bricks','gravel','andesite',L['path']]) if s.land!='desert' else s.r.choice(['cut_sandstone','chiseled_sandstone'] if ring else ['smooth_sandstone','sandstone','smooth_sandstone']))
        if kind=='fountain':
            for x in range(-3,4):
                for z in range(-3,4):
                    d=(x*x+z*z)**.5
                    if d<=3.4: s.set(x,0,z,'prismarine_bricks'); s.set(x,1,z,'polished_andesite' if d>2.4 and s.land!='desert' else 'cut_sandstone' if d>2.4 else 'water')
            for y in(1,2,3): s.set(0,y,0,'chiseled_stone_bricks' if s.land!='desert' else 'chiseled_sandstone')
            for d,(dx,dz) in DIRS.items(): s.set(dx,3,dz,f"{'stone_brick' if s.land!='desert' else 'sandstone'}_stairs[facing={OPP[d]},half=top]")
            s.set(0,4,0,'sea_lantern'); s.set(0,5,0,'stone_brick_wall' if s.land!='desert' else 'sandstone_wall'); s.lantern(0,6,0,False)
            bell=(5,-5)
        elif kind=='tree':
            for x in range(-2,3):
                for z in range(-2,3):
                    if abs(x)==2 or abs(z)==2: s.set(x,1,z,f"{w}_stairs[facing={'south' if z==-2 else 'north' if z==2 else 'east' if x==-2 else 'west'}]")
                    else: s.set(x,1,z,L['ground'] if L['ground']!='sand' else 'grass_block')
            for y in range(2,8): s.set(0,y,0,f"{L['trunk']}[axis=y]")
            for a in range(-4,5):
                for b in range(-4,5):
                    for c in range(6,11):
                        if (a/4.4)**2+(b/4.4)**2+((c-7.5)/2.8)**2<1-s.r.random()*.2: s.add(a,c,b,f"{L['leaf']}[persistent=true]")
            for x,z in((-3,1),(2,-3),(3,2),(-2,-2)):
                y=8
                while y>4 and s.name(x,y,z) and 'leaves' in s.name(x,y,z): y-=1
                s.lantern(x,y,z)
            for x,z in((-1,-1),(1,1),(-1,1),(1,-1),(0,1),(1,0),(-1,0),(0,-1)): s.flower(x,z); s.b[x,2,z]=s.b.pop((x,1,z)); s.set(x,1,z,'grass_block')
            bell=(5,-5)
        else:
            # zvonička se střechou, pod ní studna
            for x in range(-2,3):
                for z in range(-2,3):
                    c=abs(x)==2 and abs(z)==2
                    s.set(x,0,z,s.r.choice(s.S['base']))
                    if c:
                        for y in range(1,6): s.set(x,y,z,s.r.choice(s.S['base']) if y<3 else f"{s.S['log']}[axis=y]")
                    elif abs(x)<2 and abs(z)<2: s.set(x,1,z,s.r.choice(s.S['base']) if x or z else 'water'); s.set(x,2,z,'air')
            s.set(0,0,0,'water')
            for x in range(-2,3):
                for z in range(-2,3):
                    if abs(x)==2 or abs(z)==2: s.add(x,5,z,f"{s.S['log']}[axis={'x' if abs(z)==2 else 'z'}]")
            r=s.S['roof'] if not L['flat'] else s.S['trim']
            for i in range(4):
                for x in range(-3+i,4-i):
                    for z in range(-3+i,4-i):
                        e='south' if z==-3+i else 'north' if z==3-i else 'east' if x==-3+i else 'west' if x==3-i else None
                        s.set(x,6+i,z,(f'{r}_stairs[facing={e}]' if e and i<3 else full(r)) if e or i==3 else ('air' if i==0 else full(r)))
            s.set(0,10,0,f'{w}_fence'); s.lantern(0,11,0,False); s.set(0,6,0,s.S['plank']); s.set(0,5,0,'chain') ; s.set(0,4,0,'bell[attachment=ceiling]') ; s.set(0,3,0,'air'); bell=None
            s.set(0,5,0,s.S['plank']); s.set(-1,5,0,f"{s.S['log']}[axis=x]"); s.set(1,5,0,f"{s.S['log']}[axis=x]")
        if bell:
            x,z=bell; s.set(x-1,1,z,s.S['base'][0]); s.set(x+1,1,z,s.S['base'][0])
            for i in(-1,1):
                for y in(2,3): s.set(x+i,y,z,f'{w}_fence')
            for i in(-1,0,1): s.set(x+i,4,z,s.S['plank']); s.set(x+i,5,z,f"{s.S['trim']}_slab")
            s.set(x,3,z,'bell[attachment=ceiling]')
        for x,z in((-5,-5),(-5,5),(5,5)): s.lamp(x,z,3)
        for x,z,d in((-6,3,'east'),(6,-3,'west'),(3,6,'north'),(-3,-6,'south')): s.bench(x,z,d,2)
        for x,z in((-6,-3),(6,4),(-3,6)): s.villager(x,z)
        for x,z in((4,-6),(-4,5)): s.cat(x,z)
        s.slot(2,-6,V+'common/iron_golem')
        for x,z,d in((0,-n,'north'),(0,n,'south'),(-n,0,'west'),(n,0,'east')):
            s.link(x,1,z,d,V+s.land+'/streets','minecraft:street')
        s.set(-5,1,6,'potted_poppy' if s.land!='desert' else 'potted_cactus')
    return f

# --- drobnosti podél cest ---
def small(kind):
    def f(s):
        w=s.S['wood']; b=s.S['base'][0]
        if kind=='lamp':
            s.set(0,0,0,b); 
            for y in(1,2): s.set(0,y,0,f'{w}_fence')
            s.set(0,3,0,f"{s.S['log']}[axis=y]")
            for d,(dx,dz) in DIRS.items(): s.set(dx,3,dz,f'{w}_trapdoor[facing={d},open=true]')
            s.lantern(0,4,0,False)
        elif kind=='cart':
            for x in(-1,0,1): s.set(x,0,0,f'{w}_slab[type=top]'); s.set(x,1,0,'hay_block[axis=x]' if x<1 else 'barrel[facing=up]')
            for x in(-1,1):
                for z,d in((-1,'north'),(1,'south')): s.set(x,0,z,f'{w}_trapdoor[facing={d},open=true]')
        elif kind=='planter':
            for x in(-1,0,1): s.set(x,0,0,'grass_block'); s.set(x,1,0,s.r.choice([q for q in s.L['flowers'] if q not in('cactus','dead_bush')] or ['allium']))
            for x in(-1,0,1):
                for z,d in((-1,'north'),(1,'south')): s.set(x,0,z,f'{w}_trapdoor[facing={d},open=true]')
        elif kind=='bench':
            for x in(0,1): s.set(x,0,0,f'{w}_stairs[facing=north]')
            s.set(-1,0,0,b); s.lantern(-1,1,0,False)
        elif kind=='barrels':
            s.set(0,0,0,'barrel[facing=up]'); s.set(1,0,0,'barrel[facing=south]'); s.set(0,0,1,'decorated_pot'); s.set(0,1,0,'potted_fern' if s.land!='desert' else 'potted_cactus')
        s.dn=(0,0,0)
        b0=s.b[0,0,0]; s.jig.append((0,0,0,'down_south','minecraft:bottom','minecraft:empty','rollable',text(b0)))
    return f

COMMON=[('domek',cottage,(0,1,2,3),3),('dum',family,(0,1,2),4),('veranda',longhouse,(1,2),3),('knihovna',library,(2,),2),('hospoda',tavern,(0,),3),('kaple',chapel,(1,),2),('mlyn',windmill,(0,),2),('trh',market,(0,),2),
  ('zahrada',garden,(1,),2),('jezirko',pond,(0,),2),('kurnik',coop,(0,),2),('pole',farm(False),(0,),3),('lan',farm(True),(1,),2)]+[(k,shop(k),(i,),2) for i,k in enumerate(SHOPS)]+[('kovarna_'+k,forge(k),(i,),2) for i,k in enumerate(('armorer','weaponsmith','toolsmith'))]
ANIMALS={
'plains':[('ovce',pen(SHEEP+[('sheep',{**BABY,'Color':Byte(0)})])),('prasata',pen(['pig','pig','pig',('pig',BABY)])),('staj',stable(['horse','horse','cow','cow']))],
'taiga':[('ovce',pen(SHEEP)),('kralici',pen(['rabbit']*5)),('staj',stable(['horse','cow','cow',('cow',BABY)]))],
'savanna':[('kravy',pen(['cow','cow','cow',('cow',BABY)])),('pasovci',pen(['armadillo']*3)),('staj',stable(['horse','donkey','horse','cow']))],
'snowy':[('kozy',pen(['goat','goat','goat',('goat',BABY)])),('ovce',pen(SHEEP)),('staj',stable(['cow','horse','cow','cow']))],
'desert':[('lamy',pen(['llama','llama','llama'])),('kozy',pen(['goat','goat','goat'])),('staj',stable(['donkey','horse','donkey']))]}

ZOMBIE={'plains':(['plains_fountain_01','plains_meeting_point_1','plains_meeting_point_2','plains_meeting_point_3'],1,'minecraft:zombie_plains'),
'taiga':(['taiga_meeting_point_1','taiga_meeting_point_2'],2,'minecraft:zombie_taiga'),
'savanna':([f'savanna_meeting_point_{i}' for i in(1,2,3,4)],1,'minecraft:zombie_savanna'),
'snowy':([f'snowy_meeting_point_{i}' for i in(1,2,3)],1,'minecraft:empty'),
'desert':([f'desert_meeting_point_{i}' for i in(1,2,3)],1,'minecraft:zombie_desert')}

def build(land,fn,st,seed):
    s=Builder(land,st,seed); fn(s); return s
def everything(land):
    """Vrátí (jméno, plán, váha, skupina)."""
    i=0
    for n,fn,sts,w in COMMON+[(n,fn,(k,),2) for k,(n,fn) in enumerate(ANIMALS[land])]+([('strom_dum',treehouse,(0,),1)] if land not in('desert','snowy') else []):
        for st in sts:
            if len(sts)>1 and st>=len(LAND[land]['styles']): continue
            i+=1; yield (n+(f'_{st+1}' if len(sts)>1 else ''),build(land,fn,st,i*97),w,'houses')
    for k,(n,st) in enumerate((('fountain',0),('tree',1),('well',2))): yield 'namesti_'+n,build(land,center(n),st,k+5),60,'town_centers'
    for k,(n,w) in enumerate((('lamp',5),('cart',2),('planter',3),('bench',2),('barrels',2))): yield 'drobnost_'+n,build(land,small(n),k,k+9),w,'decor'

def main(root,vanilla=None):
    out=root+'/data/survival/structure/village'; shutil.rmtree(out,ignore_errors=True); sizes={}
    for land in LAND:
        pools={'houses':[],'town_centers':[],'decor':[]}; os.makedirs(f'{out}/{land}',exist_ok=True)
        for n,p,w,g in everything(land):
            sizes[land,n]=p.save(f'{out}/{land}/{n}.nbt')
            pools[g].append({'weight':w,'element':{'element_type':'minecraft:single_pool_element','location':f'survival:village/{land}/{n}','processors':'minecraft:empty','projection':'rigid'}})
        pools['houses'].append({'weight':3,'element':{'element_type':'minecraft:empty_pool_element'}})
        # zombie vesnice zůstávají původní a stejně vzácné
        pools['town_centers']+=[{'weight':ZOMBIE[land][1],'element':{'element_type':'minecraft:legacy_single_pool_element','location':f'minecraft:village/{land}/zombie/town_centers/{q}','processors':ZOMBIE[land][2],'projection':'rigid'}} for q in ZOMBIE[land][0]]
        pools['decor'].append({'weight':2,'element':{'element_type':'minecraft:empty_pool_element'}})
        for g,e in pools.items():
            d=f'{root}/data/minecraft/worldgen/template_pool/village/{land}'; os.makedirs(d,exist_ok=True)
            json.dump({'fallback':f'minecraft:village/{land}/terminators' if g=='houses' else 'minecraft:empty','elements':e},open(f'{d}/{g}.json','w'),separators=(',',':'))
    return sizes
if __name__=='__main__':
    z=main(os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','src','main','resources')); print(len(z),'staveb, největší',max(z.items(),key=lambda q:q[1][0]*q[1][2]))
