#!/usr/bin/env python3
"""Vyrobí všechny textury, modely, recepty, kořist, značky a české texty modu Survival.
Spuštění: python3 tools/generuj.py (z kterékoli složky). Soubory v resources neupravuj ručně, přepíšou se."""
import json, os, sys, math, shutil
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from malba import *
ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','src','main','resources'); A=ROOT+'/assets/survival/'; D=ROOT+'/data/survival/'
for d in ('blockstates','models','textures/block','textures/item'): shutil.rmtree(A+d,ignore_errors=True)
for d in ('recipe','loot_table/blocks'): shutil.rmtree(D+d,ignore_errors=True)
LANG={}; TAGS={}
def J(path,o): os.makedirs(os.path.dirname(path),exist_ok=True); json.dump(o,open(path,'w'),ensure_ascii=False,separators=(',',':'))
def tb(n,c): c.save(A+f'textures/block/{n}.png')
def ti(n,c): c.save(A+f'textures/item/{n}.png')
def full(n): return n if ':' in n else 'survival:'+n
def T(n): return n if ':' in n else 'survival:block/'+n
def tag(kind,name,*ids): TAGS.setdefault((kind,name),[]).extend(('#'+full(i[1:]) if i[0]=='#' else full(i)) for i in ids)
def both(name,*ids): tag('block',name,*ids); tag('item',name,*ids)
def model(n,parent=None,tex=None,**k):
    m=dict(k)
    if parent: m['parent']=parent
    if tex: m['textures']={a:T(b) for a,b in tex.items()}
    J(A+f'models/block/{n}.json',m)
def state(n,v=None): J(A+f'blockstates/{n}.json',{'variants':v or {'':{'model':f'survival:block/{n}'}}})
def M(n,**k): return {'model':f'survival:block/{n}',**k}
def item_block(n,m=None): J(A+f'models/item/{n}.json',{'parent':f'survival:block/{m or n}'})
def item_flat(n,tex=None): J(A+f'models/item/{n}.json',{'parent':'minecraft:item/generated','textures':{'layer0':tex or f'survival:item/{n}'}})
def item_tool(n): J(A+f'models/item/{n}.json',{'parent':'minecraft:item/handheld','textures':{'layer0':f'survival:item/{n}'}})
def block(n,cs): LANG['block.survival.'+n]=cs
def item(n,cs): LANG['item.survival.'+n]=cs
# --- kořist ---
BOOM={'condition':'minecraft:survives_explosion'}
SILK={'condition':'minecraft:match_tool','predicate':{'predicates':{'minecraft:enchantments':[{'enchantments':'minecraft:silk_touch','levels':{'min':1}}]}}}
SHEAR={'condition':'minecraft:any_of','terms':[{'condition':'minecraft:match_tool','predicate':{'items':'minecraft:shears'}},SILK]}
def uni(a,b): return {'type':'minecraft:uniform','min':a,'max':b}
def cnt(a,b=None): return {'function':'minecraft:set_count','count':a if b is None else uni(a,b)}
FORT={'function':'minecraft:apply_bonus','enchantment':'minecraft:fortune','formula':'minecraft:ore_drops'}
def ent(i,fn=(),cond=()):
    e={'type':'minecraft:item','name':full(i)}
    if fn: e['functions']=list(fn)
    if cond: e['conditions']=list(cond)
    return e
def loot(n,*pools): J(D+f'loot_table/blocks/{n}.json',{'type':'minecraft:block','pools':[p if 'rolls' in p else {'rolls':1,'entries':[p]} for p in pools]})
def drop(n,i=None): loot(n,ent(i or n,cond=[BOOM]))
def alt(*e): return {'type':'minecraft:alternatives','children':list(e)}
def prop(n,**k): return {'condition':'minecraft:block_state_property','block':full(n),'properties':{a:str(b) for a,b in k.items()}}
# --- recepty ---
NR=[0]
def ing(i): 
    if isinstance(i,list): return [ing(x) for x in i]
    return {'tag':full(i[1:])} if i[0]=='#' else {'item':full(i)}
def res(r,c=1): return {'id':full(r),'count':c}
def shaped(r,pat,_n=1,_name=None,cat='misc',**key): J(D+f'recipe/{_name or r.split(":")[-1]}.json',{'type':'minecraft:crafting_shaped','category':cat,'pattern':pat,'key':{k:ing(v) for k,v in key.items()},'result':res(r,_n)})
def shapeless(r,items,c=1,name=None): J(D+f'recipe/{name or r.split(":")[-1]}.json',{'type':'minecraft:crafting_shapeless','category':'misc','ingredients':[ing(i) for i in items],'result':res(r,c)})
def cook(r,i,xp=.35,food=False):
    for t,s in ([('smelting',200),('smoking',100),('campfire_cooking',600)] if food else [('smelting',200),('blasting',100)]):
        src=i if isinstance(i,str) else i[0]
        J(D+f'recipe/{r}_{t}_{src.split(":")[-1]}.json',{'type':'minecraft:'+t,'category':'food' if food else 'misc','ingredient':ing(i),'result':{'id':full(r)},'experience':xp,'cookingtime':s})
CUT='minecraft:cutout'; MIP='minecraft:cutout_mipped'

# ================= DŘEVA =================
WOODS=[('willow','vrb','Vrbov',['7d7257','6b6049','5a503c'],'b99f6a',['5f8f3a','6fa246','4f7c30'],'v','plain'),
 ('beech','buk','Bukov',['9a978c','8b887c','7c796e'],'d8b083',['58a03a','69b347','4a8a30'],'smooth','diamond'),
 ('maple','javor','Javorov',['6f5f52','5f5046','4e4139'],'c98a55',['d9672a','e8892f','c2461f'],'v','slits'),
 ('pine','borovice','Borov',['a0623c','8a4f30','6f3f28'],'d9a860',['3f6b3a','4b7a42','345a31'],'plates','plain')]
G={'willow':('vrby','vrba'),'beech':('buku','buk'),'maple':('javoru','javor'),'pine':('borovice','borovice')}
STAIR=None
def stairs_state(n):
    v={}
    rot={'east':0,'south':90,'west':180,'north':270}
    for f,r in rot.items():
        for half in('bottom','top'):
            for s in('straight','inner_right','outer_right','inner_left','outer_left'):
                y=r
                if s.endswith('left') and half=='bottom': y=(r+270)%360
                if s.endswith('right') and half=='top': y=(r+90)%360
                m={'model':f'survival:block/{n}'+{'s':'','i':'_inner','o':'_outer'}[s[0]]}
                if half=='top': m['x']=180
                if y: m['y']=y
                if len(m)>1: m['uvlock']=True
                v[f'facing={f},half={half},shape={s}']=m
    state(n,v)
def door_state(n):
    v={}
    for f,r in {'east':0,'south':90,'west':180,'north':270}.items():
        for half in('lower','upper'):
            for hinge in('left','right'):
                for o in(False,True):
                    y=(r+((90 if hinge=='left' else 270) if o else 0))%360
                    m={'model':f'survival:block/{n}_{"bottom" if half=="lower" else "top"}_{hinge}{"_open" if o else ""}'}
                    if y: m['y']=y
                    v[f'facing={f},half={half},hinge={hinge},open={str(o).lower()}']=m
    state(n,v)
for i,(w,_,adj,bk,wd,lf,bs,ds) in enumerate(WOODS):
    s=100+i*20; g,nom=G[w]
    tb(w+'_log',bark(s,bk,bs)); tb(w+'_log_top',rings(s,wd,bk[1])); tb('stripped_'+w+'_log',stripped(s+1,wd)); tb('stripped_'+w+'_log_top',rings(s+2,wd,sh(wd,-14)))
    tb(w+'_planks',planks(s+3,wd)); tb(w+'_leaves',leafy(s+4,lf,.86))
    a,b=door(s+5,wd,ds); tb(w+'_door_top',a); tb(w+'_door_bottom',b); tb(w+'_trapdoor',trapdoor(s+7,wd,ds))
    di=C(seed=1)
    for x in range(8):
        for y in range(14):
            q=(a if y<7 else b).px[min(15,x*2+1),min(15,(y%7)*2+1)]
            if q[3]: di.p(4+x,1+y,q)
    ti(w+'_door',di)
    sap=C(seed=s); sap.line(8,8,8,15,bk[1]); 
    for _ in range(46): q=sap.r.random()*6.28;z=math.sqrt(sap.r.random()); sap.p(8+math.cos(q)*z*(4.5 if w!='pine' else 3),6.5+math.sin(q)*z*4.6,sap.r.choice(lf),sap.r.randint(-14,14))
    tb(w+'_sapling',sap)
    names={'_log':f'Kmen {g}','_wood':f'Dřevo {g}','_planks':f'{adj}á prkna','_stairs':f'{adj}é schody','_slab':f'{adj}á deska','_fence':f'{adj}ý plot','_fence_gate':f'{adj}á branka','_door':f'{adj}é dveře','_trapdoor':f'{adj}ý poklop','_pressure_plate':f'{adj}á nášlapná deska','_button':f'{adj}é tlačítko','_leaves':f'Listí {g}' if w!='pine' else 'Borové jehličí','_sapling':f'Sazenice {g}'}
    for k,v in names.items(): block(w+k,v)
    block(f'stripped_{w}_log',f'Oloupaný kmen {g}'); block(f'stripped_{w}_wood',f'Oloupané dřevo {g}')
    for p in('','stripped_'):
        l,wo=p+w+'_log',p+w+'_wood'
        model(l,'minecraft:block/cube_column',{'end':l+'_top','side':l}); model(l+'_horizontal','minecraft:block/cube_column_horizontal',{'end':l+'_top','side':l}); model(wo,'minecraft:block/cube_column',{'end':l,'side':l})
        state(l,{'axis=x':M(l+'_horizontal',x=90,y=90),'axis=y':M(l),'axis=z':M(l+'_horizontal',x=90)}); state(wo,{'axis=x':M(wo,x=90,y=90),'axis=y':M(wo),'axis=z':M(wo,x=90)})
        for n in(l,wo): item_block(n); drop(n); both(f'survival:{w}_logs',n)
        shaped(wo,['##','##'],3,**{'#':l})
    both('minecraft:logs_that_burn',f'#{w}_logs')
    pl=w+'_planks'; P='survival:block/'+pl
    model(pl,'minecraft:block/cube_all',{'all':pl}); state(pl); item_block(pl); drop(pl); both('minecraft:planks',pl); shapeless(pl,[f'#{w}_logs'],4)
    st=w+'_stairs'
    for suf,par in(('','stairs'),('_inner','inner_stairs'),('_outer','outer_stairs')): model(st+suf,'minecraft:block/'+par,{k:pl for k in('bottom','top','side')})
    stairs_state(st); item_block(st); drop(st); both('minecraft:wooden_stairs',st); shaped(st,['#  ','## ','###'],4,cat='building',**{'#':pl})
    sl=w+'_slab'
    model(sl,'minecraft:block/slab',{k:pl for k in('bottom','top','side')}); model(sl+'_top','minecraft:block/slab_top',{k:pl for k in('bottom','top','side')})
    state(sl,{'type=bottom':M(sl),'type=double':M(pl),'type=top':M(sl+'_top')}); item_block(sl); both('minecraft:wooden_slabs',sl); shaped(sl,['###'],6,cat='building',**{'#':pl})
    loot(sl,ent(sl,[dict(cnt(2),conditions=[prop(sl,type='double')]),{'function':'minecraft:explosion_decay'}]))
    fe=w+'_fence'
    model(fe+'_post','minecraft:block/fence_post',{'texture':pl}); model(fe+'_side','minecraft:block/fence_side',{'texture':pl}); model(fe+'_inventory','minecraft:block/fence_inventory',{'texture':pl})
    J(A+f'blockstates/{fe}.json',{'multipart':[{'apply':M(fe+'_post')}]+[{'when':{d:'true'},'apply':M(fe+'_side',y=r,uvlock=True)} for d,r in(('north',0),('east',90),('south',180),('west',270))]})
    item_block(fe,fe+'_inventory'); drop(fe); both('minecraft:wooden_fences',fe); shaped(fe,['#s#','#s#'],3,**{'#':pl,'s':'minecraft:stick'})
    fg=w+'_fence_gate'
    for suf,par in(('',''),('_open','_open'),('_wall','_wall'),('_wall_open','_wall_open')): model(fg+suf,'minecraft:block/template_fence_gate'+par,{'texture':pl})
    state(fg,{f'facing={f},in_wall={str(iw).lower()},open={str(o).lower()}':M(fg+('_wall' if iw else '')+('_open' if o else ''),uvlock=True,y=r) for f,r in(('south',0),('west',90),('north',180),('east',270)) for iw in(0>1,1>0) for o in(0>1,1>0)})
    item_block(fg); drop(fg); both('minecraft:fence_gates',fg); shaped(fg,['s#s','s#s'],**{'#':pl,'s':'minecraft:stick'})
    dr=w+'_door'
    for pt in('bottom','top'):
        for hg in('left','right'):
            for op in('','_open'): model(f'{dr}_{pt}_{hg}{op}',f'minecraft:block/door_{pt}_{hg}{op}',{'bottom':dr+'_bottom','top':dr+'_top'},render_type=CUT)
    door_state(dr); item_flat(dr); both('minecraft:wooden_doors',dr); loot(dr,ent(dr,cond=[prop(dr,half='lower'),BOOM])); shaped(dr,['##','##','##'],3,**{'#':pl})
    td=w+'_trapdoor'
    for suf in('_bottom','_top','_open'): model(td+suf,'minecraft:block/template_orientable_trapdoor'+suf,{'texture':td},render_type=CUT)
    v={}
    for f,r in(('north',0),('east',90),('south',180),('west',270)):
        for half in('bottom','top'):
            v[f'facing={f},half={half},open=false']=M(td+'_'+half,y=r)
            v[f'facing={f},half={half},open=true']=M(td+'_open',y=(r+180)%360,x=180) if half=='top' else M(td+'_open',y=r)
    state(td,v); item_block(td,td+'_bottom'); drop(td); both('minecraft:wooden_trapdoors',td); shaped(td,['###','###'],2,**{'#':pl})
    pp=w+'_pressure_plate'; model(pp,'minecraft:block/pressure_plate_up',{'texture':pl}); model(pp+'_down','minecraft:block/pressure_plate_down',{'texture':pl})
    state(pp,{'powered=false':M(pp),'powered=true':M(pp+'_down')}); item_block(pp); drop(pp); both('minecraft:wooden_pressure_plates',pp); shaped(pp,['##'],**{'#':pl})
    bu=w+'_button'
    for suf in('','_pressed','_inventory'): model(bu+suf,'minecraft:block/button'+suf,{'texture':pl})
    v={}
    for face,x in(('floor',0),('wall',90),('ceiling',180)):
        for f,r in(('north',0),('east',90),('south',180),('west',270)):
            for pw in('false','true'):
                m=M(bu+('_pressed' if pw=='true' else '')); y=(r+(180 if face=='ceiling' else 0))%360
                if x: m['x']=x
                if y: m['y']=y
                if face=='wall': m['uvlock']=True
                v[f'face={face},facing={f},powered={pw}']=m
    state(bu,v); item_block(bu,bu+'_inventory'); drop(bu); both('minecraft:wooden_buttons',bu); shapeless(bu,[pl])
    le=w+'_leaves'; model(le,'minecraft:block/cube_all',{'all':le},render_type=MIP); state(le); item_block(le); both('minecraft:leaves',le); tag('block','minecraft:mineable/hoe',le)
    sa=w+'_sapling'
    loot(le,alt(ent(le,cond=[SHEAR]),ent(sa,cond=[BOOM,{'condition':'minecraft:table_bonus','enchantment':'minecraft:fortune','chances':[.05,.0625,.0833,.1]}])),ent('minecraft:stick',[cnt(1,2)],[{'condition':'minecraft:inverted','term':SHEAR},{'condition':'minecraft:random_chance','chance':.03}]))
    model(sa,'minecraft:block/cross',{'cross':sa},render_type=CUT); state(sa); item_flat(sa,'survival:block/'+sa); drop(sa); both('minecraft:saplings',sa)
# visící vrbové proutí
wb=C(seed=77)
for x in range(0,16,2):
    n=wb.r.randint(9,16)
    for y in range(n): wb.p(x+(y//5)%2,y,'5f8f3a',wb.r.randint(-20,14)); wb.p(x+(1 if y%3 else -1)+(y//5)%2,y,'6fa246',wb.r.randint(-20,10)) if y%2 else None
tb('willow_branches',wb); block('willow_branches','Vrbové proutí')
CROSS=[]
def cross(n,cs,c,tall=None):
    block(n,cs); tb(n,c); model(n,'minecraft:block/cross',{'cross':n},render_type=CUT); state(n); item_flat(n,'survival:block/'+n); CROSS.append(n)
model('willow_branches','minecraft:block/cross',{'cross':'willow_branches'},render_type=CUT); state('willow_branches'); item_flat('willow_branches','survival:block/willow_branches'); loot('willow_branches',ent('willow_branches',cond=[SHEAR])); tag('block','minecraft:climbable','willow_branches'); shaped('minecraft:lead',['ss ','sb ','  s'],1,'lead_from_willow',s='minecraft:string',b='willow_branches')

# ================= PAŘEZY A DUTÉ KMENY =================
STUMPS=[('oak','Dubov','dubu'),('spruce','Smrkov','smrku'),('birch','Březov','břízy'),('dark_oak','Černodubov','černého dubu'),('jungle','Pralesov','pralesního stromu'),('acacia','Akáciov','akácie'),('cherry','Třešňov','třešně'),('mangrove','Mangrovov','mangrovníku')]+[(w[0],w[2],G[w[0]][0]) for w in WOODS]
def el(a,b,tex,rot=None,faces='nsewud',uv=None,**k):
    names={'n':'north','s':'south','e':'east','w':'west','u':'up','d':'down'}
    f={}
    for q in faces:
        f[names[q]]={'texture':'#'+(tex[q] if isinstance(tex,dict) else tex)}
        if uv: f[names[q]]['uv']=uv
    e={'from':a,'to':b,'faces':f}
    if rot: e['rotation']={'origin':rot[0],'axis':rot[1],'angle':rot[2]}
    e.update(k); return e
for i,(w,adj,g) in enumerate(STUMPS):
    own=w in G; lg=T(w+'_log') if own else f'minecraft:block/{w}_log'; tp=lg+'_top'; ins='survival:block/stripped_'+w+'_log' if own else f'minecraft:block/stripped_{w}_log'
    n=w+'_stump'; block(n,f'Pařez {g}'); both('survival:stumps',n)
    side={'n':'side','s':'side','e':'side','w':'side','u':'top','d':'top'}
    for age in range(3):
        e=[el([2,0,2],[14,7,14],side)]+[el(a,b,side) for a,b in(([5,0,0],[9,3,2]),([14,0,7],[16,2,11]),([3,0,14],[6,2,16]),([0,0,4],[2,4,8]))]
        if age: 
            pieces=[([1.8,6.5,1.8],[14.2,7.6,9 if age==1 else 14.2]),([1.7,2 if age==1 else .5,5],[2.2,7.2,14 if age==2 else 11])]
            if age==2: pieces+=[([4,1,13.8],[12,7.2,14.4]),([13.8,2,2],[14.4,7.2,9])]
            e+=[el(a,b,'moss') for a,b in pieces]
        model(f'{n}_{age}','minecraft:block/block',{'side':lg,'top':tp,'moss':'minecraft:block/moss_block','particle':lg},elements=e)
    state(n,{f'moss={a}':M(f'{n}_{a}') for a in range(3)}); item_block(n,n+'_0')
    loot(n,alt(ent(n,cond=[SILK]),ent('minecraft:stick',[cnt(2,5)])),ent('minecraft:moss_carpet',[cnt(1)],[prop(n,moss=2)]))
    n='hollow_'+w+'_log'; block(n,f'Dutý kmen {g}'); both('survival:hollow_logs',n)
    base=[el([0,0,0],[3,16,16],{'w':'side','e':'in','n':'side','s':'side','u':'top','d':'top'}),el([13,0,0],[16,16,16],{'e':'side','w':'in','n':'side','s':'side','u':'top','d':'top'}),
          el([3,0,0],[13,16,3],{'n':'side','s':'in','u':'top','d':'top'},faces='nsud'),el([3,0,13],[13,16,16],{'s':'side','n':'in','u':'top','d':'top'},faces='nsud')]
    model(n,'minecraft:block/block',{'side':lg,'in':ins,'top':tp,'particle':lg},elements=base)
    # po otočení na x/z je nahoře strana s = jih
    model(n+'_mossy','minecraft:block/block',{'side':lg,'in':ins,'top':tp,'moss':'minecraft:block/moss_block','particle':lg},elements=base+[el([-.2,0,-.3],[16.2,16,.4],'moss'),el([-.3,1,0],[.4,15,5],'moss'),el([15.6,3,0],[16.3,12,7],'moss')])
    ax={'x':dict(x=270,y=90),'y':{},'z':dict(x=270)}
    state(n,{f'axis={a},mossy={m}':M(n+('_mossy' if m=='true' else ''),**r) for a,r in ax.items() for m in('false','true')}); item_block(n); drop(n)
    shapeless((('survival:' if own else 'minecraft:')+w+'_planks'),[n],3,f'{w}_planks_from_hollow')
    tag('block','minecraft:mineable/axe',n,w+'_stump')

# ================= KVĚTINY, PODROST, HOUBY =================
FLOWERS=[('bluebell','Zvonek','bell','6a6fe0','ffffff',2,'blue'),('lavender','Levandule','spike','8a5fd0','c9a8ee',3,'purple'),('lupine','Lupina','spike','d0508a','f2c0d8',2,'pink'),('snowdrop','Sněženka','drop','f4f7f2','d8e8d0',3,'white'),
 ('primrose','Petrklíč','star','f5e06a','f0a020',3,'yellow'),('heather','Vřes','spike','b8569c','e2a4cf',3,'magenta'),('yarrow','Řebříček','umbel','eee6dc','ffffff',2,'light_gray'),('forget_me_not','Pomněnka','star','6db4ee','f7e25a',3,'light_blue')]
for i,(n,cs,st,a,b,k,dye) in enumerate(FLOWERS):
    cross(n,cs,flower(200+i,st,a,b,k)); drop(n); both('minecraft:small_flowers',n); shapeless(f'minecraft:{dye}_dye',[n],1,f'{dye}_dye_from_{n}')
MUSH=[('boletus','Hřib',[(7,9,5,4,'7a4a26'),(12,12,2,2,'8a5630')],'e8d8b4',None,None),('chanterelle','Liška',[(5,8,3,2,'f0a63a'),(11,10,3,2,'e8952c'),(8,13,2,1,'f0a63a')],'f0b85a',None,None),
 ('fly_agaric','Muchomůrka',[(8,7,5,4,'cf2a22')],'f0e8d8','ffffff',None),('parasol','Bedla',[(8,5,6,2,'c8a67c'),(13,11,2,1,'b8946a')],'d8c8a8','8a6440',None),('honey_fungus','Václavka',[(4,10,2,2,'c08a3a'),(8,8,3,2,'b87e30'),(12,11,2,2,'c8954a'),(7,13,2,1,'c08a3a')],'e0cfa0',None,None),
 ('glowcap','Svítivka',[(5,8,3,3,'3fe0c0'),(11,6,3,3,'5ff0d8'),(13,12,2,1,'3fe0c0')],'a8e8e0','eafffa','b8fff0'),('bluecap','Modrohlávek',[(8,6,5,4,'3a5fd8'),(3,12,2,2,'4a74ea')],'9ab4e8','a8d0ff','8ab8ff'),('shadecap','Stínovka',[(6,9,4,2,'5a3a7a'),(12,7,3,2,'6d4690')],'b8a4c8','d49af0',None)]
for i,(n,cs,cap,stem,sp,gl) in enumerate(MUSH): cross(n,cs,mushroom(230+i,cap,stem,sp,gl)); drop(n); tag('item','survival:mushrooms',n)
cross('undergrowth','Lesní podrost',blades(250,['3f6b2a','4f8034','6a9a40'],12,6,3)); cross('wood_fern','Kapraď',C())
f=C(seed=251)
for a in range(-3,4):
    x1,y1=8+a*2.4,3+abs(a)*2.2; f.line(8,15,x1,y1,'2f5f28','4f8a3a')
    for k in range(3,10): t=k/10; x,y=8+(x1-8)*t,15+(y1-15)*t; w=2.6*(1-abs(t-.5)); f.p(x-w,y+.6,'4a8436',f.r.randint(-12,12)); f.p(x+w,y+.6,'5a9642',f.r.randint(-12,12)); f.p(x-w/2,y,'3f7430'); f.p(x+w/2,y,'4a8436')
tb('wood_fern',f)
f=C(seed=252)
for x0,x1,y1 in((8,3,5),(8,13,4),(7,7,2),(8,1,10),(8,15,9),(9,11,8),(7,5,9)): f.line(8,15,x1,y1,'6b4a2c','7d5a38')
for _ in range(60): f.p(f.r.gauss(8,3.4),f.r.gauss(6,2.7),f.r.choice(['4c7d34','5c9040','3f6b2c']),f.r.randint(-12,12))
cross('shrub','Keřík',f)
f=C(seed=253)
for x in(3,6,9,12): 
    f.line(x,15,x+f.r.randint(-2,2),6,'7aa050','8ab05c')
    f.blob(x+f.r.randint(-1,1),4+x%3,1.8,1.8,'f4f4f0',8,14)
cross('cotton_grass','Suchopýr',f)
cross('marsh_marigold','Blatouch',flower(254,'puff','f2c81e','f2c81e',3))
f=C(seed=255)
for i in range(7): x=2+i*2; f.line(x,0,x+f.r.randint(-1,1),f.r.randint(6,15),'8a6a48','5a4430')
f2=C(seed=256)
for i in range(6):
    x=1+i*2.7; n=f2.r.randint(8,15); f2.line(x,0,x,n,'2f6f6a','3f9a8a'); f2.p(x,n,'9affea'); f2.p(x+1,n-3,'6ad8c4')
block('glow_roots','Svítící kořínky'); tb('glow_roots',f2); model('glow_roots','minecraft:block/cross',{'cross':'glow_roots'},render_type=CUT); state('glow_roots'); item_flat('glow_roots','survival:block/glow_roots'); loot('glow_roots',ent('glow_roots',cond=[SHEAR]))
f=C(seed=257)
for a in range(5): x=2+a*3; f.line(8,15,x,5+abs(a-2)*2,'3a5a78','6a9ac0'); f.blob(x,4+abs(a-2)*2,1.4,1.4,'b0e0ff',10)
cross('crystal_flower','Krystalový květ',f); drop('crystal_flower')
f=blades(258,['3a6a5a','4a8070','7ab0a0'],10,5,4); cross('cave_grass','Jeskynní tráva',f)
for n in('undergrowth','wood_fern','cotton_grass','cave_grass'): loot(n,ent(n,cond=[SHEAR]))
loot('shrub',alt(ent('shrub',cond=[SHEAR]),ent('minecraft:stick',[cnt(1,2)]))); drop('marsh_marigold')
both('minecraft:small_flowers','marsh_marigold','crystal_flower')
# keře s plody
BUSHES=[('raspberry','Malina','Maliník','e0355a','f0c0c8',['4f8f3a','5fa045','417a30']),('blackberry','Ostružina','Ostružiník','3a2350','b8405a',['3f7030','4c8038','345f28']),('blueberry','Borůvka','Borůvčí','4a5fc0','c8d0b0',['4a7a50','5a8c5c','3c6644']),('hazelnut','Lískový oříšek','Líska','b07a3e','a8c060',['6a9a3a','7aac48','588430'])]
for i,(n,fr,bu,c1,c2,lf) in enumerate(BUSHES):
    b=n+'_bush'; block(b,bu); item(n,fr)
    for a in range(4): tb(f'{b}_{a}',bush(260+i*5,a,lf,c1,c2)); model(f'{b}_{a}','minecraft:block/cross',{'cross':f'{b}_{a}'},render_type=CUT)
    state(b,{f'age={a}':M(f'{b}_{a}') for a in range(4)}); ti(n,berry(c1)); item_flat(n); tag('item','survival:berries' if n!='hazelnut' else 'survival:nuts',n); tag('item','minecraft:fox_food',n)
    loot(b,ent(n,[cnt(2,3)],[prop(b,age=3)]),ent(n,[cnt(1)],[prop(b,age=2)]),ent(n,[cnt(1)],[prop(b,age=0)]))
# větvičky a oblázky na zemi
f=C(seed=270)
for x0,y0,x1,y1 in((2,4,12,7),(5,3,8,11),(3,12,13,10),(10,2,14,6)): f.line(x0,y0,x1,y1,'6f5030','8a6640'); f.line(x0,y0+1,x1,y1+1,'4f3820')
tb('twigs',f); block('twigs','Větvičky')
model('twigs','minecraft:block/block',{'t':'twigs','particle':'twigs'},render_type=CUT,ambientocclusion=False,elements=[el([0,.3,0],[16,.3,16],'t',faces='ud'),el([3,0,5],[11,1.2,6.2],'t',([7,0,6],'y',22.5),uv=[3,4,11,5])])
four=lambda n:[M(n)]+[M(n,y=r) for r in(90,180,270)]
state('twigs',{'':four('twigs')}); item_flat('twigs','survival:block/twigs'); loot('twigs',ent('minecraft:stick',[cnt(1,2)]))
f=C(seed=271); f.noise(['8d8a84','a09a90','767470','b0a898'],8); tb('pebble',f)
block('pebbles','Oblázky'); model('pebbles','minecraft:block/block',{'t':'pebble','particle':'pebble'},elements=[el(a,b,'t',([ (a[0]+b[0])/2,0,(a[2]+b[2])/2],'y',r)) for a,b,r in(([2,0,3],[6,2,6],22.5),([9,0,2],[12,1.5,5],-22.5),([10,0,9],[14,2.5,13],45),([4,0,10],[7,1.3,12],0),([7,0,6],[9,1,8],22.5))])
state('pebbles',{'':four('pebbles')}); f=C(seed=272)
for x,y,a,b,c in((5,10,3,2.2,'a09a90'),(11,11,2.6,2,'8d8a84'),(8,6,2.4,1.9,'b0a898')): f.blob(x,y,a,b,c,8,30)
f.outline(); ti('pebbles',f); item_flat('pebbles'); drop('pebbles')
f=C(seed=273); f.noise(['6f6c66'],6)
for _ in range(26): x,y=f.r.randrange(16),f.r.randrange(16); f.blob(x,y,f.r.choice((1.4,2,2.4)),f.r.choice((1.2,1.6)),f.r.choice(['8d8a84','a09a90','b0a898','9a8a78','7c8288']),6,34)
tb('pebble_gravel',f); block('pebble_gravel','Oblázkový břeh'); model('pebble_gravel','minecraft:block/cube_all',{'all':'pebble_gravel'}); state('pebble_gravel',{'':four('pebble_gravel')}); item_block('pebble_gravel'); drop('pebble_gravel'); shaped('pebble_gravel',['##','##'],**{'#':'pebbles'}); tag('block','minecraft:mineable/shovel','pebble_gravel')
# lišejníky
for n,cs,col in(('gray_lichen','Šedý lišejník',['a8b8a0','94a68c','bccab4']),('orange_lichen','Oranžový lišejník',['d08a30','e0a040','b87424'])):
    f=C(seed=len(n))
    for _ in range(9):
        x,y=f.r.randrange(16),f.r.randrange(16)
        for _ in range(16): f.p(f.r.gauss(x,1.6),f.r.gauss(y,1.6),f.r.choice(col),f.r.randint(-10,10))
    tb(n,f); block(n,cs); model(n,'minecraft:block/glow_lichen',{'glow_lichen':n,'particle':n},render_type=CUT)
    dirs=[('north',{}),('east',dict(y=90)),('south',dict(y=180)),('west',dict(y=270)),('up',dict(x=270)),('down',dict(x=90))]
    J(A+f'blockstates/{n}.json',{'multipart':[{'when':{d:'true'},'apply':M(n,uvlock=True,**r) if r else M(n)} for d,r in dirs]}); item_flat(n,'survival:block/'+n); loot(n,ent(n,cond=[SHEAR])); tag('block','minecraft:mineable/axe',n)
    shapeless('minecraft:light_gray_dye' if n[0]=='g' else 'minecraft:orange_dye',[n],1,'dye_from_'+n)
# voda
def tall(n,cs,lo,up):
    block(n,cs); tb(n+'_bottom',lo); tb(n+'_top',up)
    for q in('bottom','top'): model(f'{n}_{q}','minecraft:block/cross',{'cross':f'{n}_{q}'},render_type=CUT)
    state(n,{'half=lower':M(n+'_bottom'),'half=upper':M(n+'_top')}); item_flat(n,f'survival:block/{n}_top'); loot(n,ent(n,cond=[prop(n,half='lower')]))
def reedpart(seed,top,cat):
    c=C(seed=seed)
    for i,x in enumerate((2,5,8,11,14)):
        y0=(3+(i*5)%7) if top else 0; c.line(x,y0,x,15,'7aa04a' if not cat else '5f8f3a','6a8f3e'); 
        if top and cat and i%2==0:
            for y in range(y0,y0+5): c.p(x,y,'6b3f1e',14);c.p(x+1,y,'6b3f1e',-10)
            c.p(x,y0-1,'c8b070');c.p(x,y0-2,'c8b070')
        if top and not cat:
            for y in range(y0-2,y0+4): c.p(x+(y%2),y,'b89a68',c.r.randint(-14,14));c.p(x-1+(y%3==0),y,'a08458')
        if i%2: c.line(x,9,x+3,4 if not top else 8,'8ab255')
        else: c.line(x,12,x-3,7 if not top else 10,'6f9a42')
    return c
tall('reeds','Rákosí',reedpart(280,0,0),reedpart(281,1,0)); tall('cattail','Orobinec',reedpart(282,0,1),reedpart(283,1,1))
f=C(seed=284)
for i in range(6): 
    x=2+i*2.4
    for y in range(3+i%3*2,16): f.p(x+math.sin(y*.8+i)*1.1,y,'3f8a5a',f.r.randint(-14,14)); f.p(x+math.sin(y*.8+i)*1.1+(1 if y%2 else -1),y,'56a870',f.r.randint(-14,14))
block('pondweed','Vodní mor'); tb('pondweed',f); model('pondweed','minecraft:block/cross',{'cross':'pondweed'},render_type=CUT); state('pondweed'); item_flat('pondweed','survival:block/pondweed'); loot('pondweed',ent('pondweed',cond=[SHEAR]))
pad=C(seed=285)
for x in range(16):
    for y in range(16):
        d=math.hypot(x-7.5,y-7.5)
        if d<7.4 and not (abs(math.atan2(y-7.5,x-7.5)-.6)<.28 and d>1.5): pad.p(x,y,'3f8a3a',(14 if d>6.4 else 0)-(10 if int(math.degrees(math.atan2(y-7.5,x-7.5)))%45<8 else 0)+pad.r.randint(-5,5))
tb('lily_pad',pad)
for n,cs,col in(('white_water_lily','Bílý leknín','f8f4f0'),('pink_water_lily','Růžový leknín','f09ac0')):
    f=C(seed=286)
    for a,l in((-1.1,6),(-.6,7),(0,7.4),(.6,7),(1.1,6),(-1.5,5),(1.5,5)):
        for k in range(int(l)): f.p(8+math.sin(a)*k,14-math.cos(a)*k,col,k*4-18);f.p(8+math.sin(a)*k+(.8 if k<l-2 else 0),14-math.cos(a)*k,col,k*4-26)
    f.p(8,10,'f2c832');f.p(7,11,'f2c832');f.p(9,11,'f2c832'); tb(n,f); block(n,cs)
    model(n,'minecraft:block/block',{'p':'lily_pad','f':n,'particle':n},render_type=CUT,ambientocclusion=False,elements=[el([0,.25,0],[16,.25,16],'p',faces='ud'),el([3,.3,8],[13,9,8],'f',([8,0,8],'y',45),'ns',[0,3,16,16]),el([8,.3,3],[8,9,13],'f',([8,0,8],'y',45),'ew',[0,3,16,16])])
    state(n,{'':four(n)}); item_flat(n,'survival:block/'+n); drop(n)
f=C(seed=287)
for _ in range(70): x,y=f.r.randrange(16),f.r.randrange(16); f.p(x,y,f.r.choice(['6fae3a','84c048','5c9630'])); f.p(x+1,y,'6fae3a',-10)
tb('duckweed',f); block('duckweed','Okřehek'); model('duckweed','minecraft:block/block',{'p':'duckweed','particle':'duckweed'},render_type=CUT,ambientocclusion=False,elements=[el([0,.2,0],[16,.2,16],'p',faces='ud')]); state('duckweed',{'':four('duckweed')}); item_flat('duckweed','survival:block/duckweed'); drop('duckweed')
f=C(seed=288); f.noise(['cfc4a8','d9cdb0','c0b294'],6)
for _ in range(8): x,y=f.r.randrange(14),f.r.randrange(16); f.line(x,y,x+f.r.randint(1,4),y+f.r.randint(-1,1),'a89470'); f.p(x,y,'6fb0a8')
tb('thermal_stone',f); block('thermal_stone','Termální kámen'); model('thermal_stone','minecraft:block/cube_all',{'all':'thermal_stone'}); state('thermal_stone'); item_block('thermal_stone'); drop('thermal_stone'); tag('block','minecraft:mineable/pickaxe','thermal_stone')

# ================= PLODINY =================
CROPS=[('strawberry','Jahoda','Jahodník','strawberry_seeds','Semínka jahod','e03a3a'),('flax','Len','Len','flax_seeds','Lněná semínka','6a94e8'),('cabbage','Zelí','Zelí','cabbage_seeds','Semínka zelí','8ac46a'),('pea','Hrášek','Hrách','pea_seeds','Semínka hrachu','7ec83a'),('pepper','Paprika','Paprika','pepper_seeds','Semínka papriky','d83020')]
def crop_tex(n,k,col):
    c=C(seed=300+len(n)+k); g=['3f8030','4f9a3a','62b04a']
    for x in(2,6,10,14):
        hh=[2,5,8,11][k] if n!='cabbage' else [2,3,5,6][k]
        if n=='flax': c.line(x,15,x,15-hh-2,'6a9a4a','8ab45c'); [c.p(x+(1 if y%2 else -1),y,g[1]) for y in range(15-hh,15,2)]
        elif n=='cabbage':
            c.blob(x,14-hh/2,1+hh*.42,hh*.5+.5,mix('4f9a3a',col,k/3),10,24)
        else:
            c.line(x,15,x+c.r.choice((-1,0,1)),15-hh,g[0],g[2])
            for y in range(16-hh,15): 
                if c.r.random()<.8: c.p(x+c.r.choice((-2,-1,1,2)),y,c.r.choice(g),c.r.randint(-10,10))
        if k==3 and n!='cabbage':
            if n=='flax': c.blob(x,2,1.5,1.3,col,8)
            else:
                for dx,dy in((-1,6),(1,9)): c.p(x+dx,16-dy+2,col,14);c.p(x+dx,16-dy+3,col,-10);(c.p(x+dx,16-dy+4,col,-24) if n!='strawberry' else None)
        if k==2 and n in('strawberry','pea','pepper'): c.p(x+1,8,'f8f4e8')
    return c
def crop_icon(n,col):
    c=C(seed=9)
    if n=='strawberry':
        for y in range(8): 
            for x in range(-(4-abs(y-2)//2 if y<4 else 7-y),(4-abs(y-2)//2 if y<4 else 7-y)+1): c.p(8+x,5+y,col,16-x*5-y*3)
        for x,y in((6,7),(9,8),(8,10),(10,6)): c.p(x,y,'f8e08a')
        for x in range(5,12): c.p(x,4,'4f9a3a')
        c.p(8,3,'4f9a3a')
    if n=='flax':
        for x in(4,7,10,12): c.line(8,15,x,4,'8ab45c','a8c870'); c.blob(x,3,1.4,1.4,col,8)
        c.line(6,11,10,11,'d8c090')
    if n=='cabbage':
        c.blob(8,8.5,5.6,5.2,col,8,26)
        for a in(4,8,12): c.line(8,13,a,5,'c8e8a8')
    if n=='pea':
        for i in range(11): c.p(3+i,11-i*.7,col,-14);c.p(3+i,12-i*.7,col,8);c.p(3+i,13-i*.7,col,-20)
        for i in(2,5,8): c.blob(3+i,11.6-i*.7,1.2,1.2,'a8e85a',4)
    if n=='pepper': c.blob(7,9,3.6,4.4,col,6,36);c.blob(10,8.5,2.6,3.8,col,6,20);c.line(8,4,9,2,'4f8a34')
    c.outline();return c
for i,(n,cs,cr,sd,scs,col) in enumerate(CROPS):
    b=n+'_crop'; block(b,cr); item(n,cs); item(sd,scs)
    for k in range(4): tb(f'{b}_{k}',crop_tex(n,k,col)); model(f'{b}_{k}','minecraft:block/crop',{'crop':f'{b}_{k}'},render_type=CUT)
    state(b,{f'age={a}':M(f'{b}_{(0,0,1,1,2,2,2,3)[a]}') for a in range(8)})
    ti(n,crop_icon(n,col)); item_flat(n); ti(sd,pouch('c8a878',col)); item_flat(sd); ripe=prop(b,age=7)
    loot(b,ent(n,[cnt(1,3) if n!='cabbage' else cnt(1)],[ripe]),ent(sd,[cnt(1,2)],[ripe]),ent(sd,cond=[{'condition':'minecraft:inverted','term':ripe}]))
    wn='wild_'+n; block(wn,{'strawberry':'Planá jahoda','flax':'Planý len','cabbage':'Plané zelí','pea':'Planý hrách','pepper':'Planá paprika'}[n]); model(wn,'minecraft:block/cross',{'cross':b+'_3'},render_type=CUT); state(wn); item_flat(wn,f'survival:block/{b}_3'); loot(wn,ent(sd,[cnt(1,2)]),ent(n))
    tag('block','minecraft:crops',b); tag('item','minecraft:villager_plantable_seeds',sd); tag('item','minecraft:chicken_food',sd); shapeless(sd,[n],2 if n=='cabbage' else 1)
shaped('minecraft:string',['###'],2,'string_from_flax',**{'#':'flax'})

# ================= RUDY A KRYSTALY =================
METALS=[('tin','Cín','cínu','b8c4c8'),('silver','Stříbro','stříbra','dfe6f0'),('titanium','Titan','titanu','6f86a8')]
ORES=[('tin_ore','Cínová ruda',['d8e2e4','a8b8bc','7c8c90'],1,'raw_tin',1),('silver_ore','Stříbrná ruda',['f4f8ff','c4d0e0','8a98b0'],1,'raw_silver',2),('titanium_ore','Titanová ruda',['8fb0d8','5f7ca8','3f5478'],0,'raw_titanium',3),
 ('ruby_ore','Rubínová ruda',['f04858','c02038','801028'],0,'ruby',2),('sapphire_ore','Safírová ruda',['5a8cf8','2c58d0','183490'],0,'sapphire',2),('topaz_ore','Topazová ruda',['ffc84a','e89a20','a86810'],0,'topaz',2),('amber_ore','Jantarová hlína',['f8b040','d88018','a05a10'],2,'amber',0)]
NEED=[None,'minecraft:needs_stone_tool','minecraft:needs_iron_tool','minecraft:needs_diamond_tool']
def orelay(n,cs,base,ov,dr,lvl):
    block(n,cs); model(n,'minecraft:block/block',{'base':base,'ore':ov,'particle':base},render_type=CUT,elements=[el([0,0,0],[16,16,16],'base'),el([0,0,0],[16,16,16],'ore')])
    state(n); item_block(n); loot(n,alt(ent(n,cond=[SILK]),ent(dr,[FORT,{'function':'minecraft:explosion_decay'}])))
    if lvl: tag('block',NEED[lvl],n)
    tag('block','minecraft:mineable/'+('shovel' if lvl==0 else 'pickaxe'),n)
for i,(n,cs,cols,kind,dr,lvl) in enumerate(ORES):
    tb(n+'_overlay',ore(320+i,cols,7 if kind else 5)); o=n+'_overlay'
    if kind==1: orelay(n,cs,'minecraft:block/stone',o,dr,lvl); orelay('deepslate_'+n,'Hlubinná '+cs[0].lower()+cs[1:],'minecraft:block/deepslate',o,dr,lvl)
    elif kind==0: orelay('deepslate_'+n,cs,'minecraft:block/deepslate',o,dr,lvl)
    else: orelay(n,cs,'minecraft:block/dirt',o,dr,lvl)
for i,(n,cs,g,col) in enumerate(METALS):
    item('raw_'+n,f'Surov{"é" if n=="silver" else "ý"} {cs.lower()}'); ti('raw_'+n,raw(330+i,col)); item_flat('raw_'+n)
    srcs=['raw_'+n,'deepslate_'+n+'_ore']+([n+'_ore'] if n!='titanium' else [])
    for s in srcs: cook(n+'_ingot',s,.8)
METALS.append(('bronze','Bronz','bronzu','c98a3e'))
for n,cs,g,col in METALS:
    item(n+'_ingot','Ingot '+g); ti(n+'_ingot',ingot(col)); item_flat(n+'_ingot'); b=n+'_block'; block(b,'Blok '+g); tb(b,metal_block(5,col)); model(b,'minecraft:block/cube_all',{'all':b}); state(b); item_block(b); drop(b)
    shaped(b,['###','###','###'],**{'#':n+'_ingot'}); shapeless(n+'_ingot',[b],9,n+'_ingot_from_block'); tag('block','minecraft:mineable/pickaxe',b); tag('block','minecraft:needs_stone_tool' if n!='titanium' else 'minecraft:needs_iron_tool',b); tag('item','forge:ingots/'+n,n+'_ingot'); tag('block','minecraft:beacon_base_blocks',b)
shapeless('bronze_ingot',['minecraft:copper_ingot']*3+['tin_ingot'],4)
GEMS=[('ruby','Rubín','rubínu','Rubínov','e02848'),('sapphire','Safír','safíru','Safírov','3464e0'),('topaz','Topaz','topazu','Topazov','f0a628')]
for i,(n,cs,g,adj,col) in enumerate(GEMS):
    item(n,cs); ti(n,gem(col)); item_flat(n); tag('item','survival:gems',n)
    b=n+'_crystal'; block(b,f'{adj}ý krystal'); tb(b,crystal(340+i,col)); model(b,'minecraft:block/cube_all',{'all':b},render_type='minecraft:translucent'); state(b); item_block(b); drop(b); shaped(b,['##','##'],**{'#':n}); shapeless(n,[b],4,n+'_from_crystal'); tag('block','minecraft:mineable/pickaxe',b)
    k=n+'_cluster'; block(k,f'{adj}á drúza'); tb(k,cluster(350+i,col)); model(k,'minecraft:block/cross',{'cross':k},render_type=CUT)
    rot={'down':dict(x=180),'east':dict(x=90,y=90),'north':dict(x=90),'south':dict(x=90,y=180),'up':{},'west':dict(x=90,y=270)}
    state(k,{f'facing={d}':M(k,**r) for d,r in rot.items()}); item_flat(k,'survival:block/'+k); loot(k,alt(ent(k,cond=[SILK]),ent(n,[cnt(1,3),FORT]))); tag('block','minecraft:mineable/pickaxe',k)
    l=n+'_lantern'; block(l,f'{adj}á lucerna')
    model(l,'minecraft:block/block',{'c':b,'m':'bronze_block','particle':b},render_type=CUT,elements=[el([5.5,1,5.5],[10.5,8,10.5],'c'),el([4.5,0,4.5],[11.5,1,11.5],'m'),el([4.5,8,4.5],[11.5,9.5,11.5],'m'),el([6.5,9.5,6.5],[9.5,11,9.5],'m')]+[el([x,1,z],[x+1,8,z+1],'m') for x in(4.6,10.4) for z in(4.6,10.4)])
    model(l+'_hanging','minecraft:block/block',{'c':b,'m':'bronze_block','particle':b},render_type=CUT,elements=[el([5.5,2,5.5],[10.5,9,10.5],'c'),el([4.5,1,4.5],[11.5,2,11.5],'m'),el([4.5,9,4.5],[11.5,10.5,11.5],'m'),el([7.5,10.5,7.5],[8.5,16,8.5],'m')]+[el([x,2,z],[x+1,9,z+1],'m') for x in(4.6,10.4) for z in(4.6,10.4)])
    state(l,{'hanging=false':M(l),'hanging=true':M(l+'_hanging')}); item_block(l); drop(l); shaped(l,[' b ','bgb',' b '],b='bronze_ingot',g=n); tag('block','minecraft:mineable/pickaxe',l)
item('amber','Jantar'); ti('amber',raw(9,'f0a030')); item_flat('amber'); tag('item','survival:gems','amber')
block('amber_block','Jantarový blok'); tb('amber_block',crystal(349,'e8951c')); model('amber_block','minecraft:block/cube_all',{'all':'amber_block'},render_type='minecraft:translucent'); state('amber_block'); item_block('amber_block'); drop('amber_block'); shaped('amber_block',['##','##'],**{'#':'amber'}); shapeless('amber',['amber_block'],4,'amber_from_block'); tag('block','minecraft:mineable/pickaxe','amber_block')
shaped('minecraft:torch',['a','s'],6,'torch_from_amber',a='amber',s='minecraft:stick')
# nástroje a zbroj
KINDS={'sword':(['#','#','s'],'meč'),'pickaxe':(['###',' s ',' s '],'krumpáč'),'axe':(['##','#s',' s'],'sekera'),'shovel':(['#','s','s'],'lopata'),'hoe':(['##',' s',' s'],'motyka')}
PARTS={'helmet':(['###','# #'],'helma','head_armor'),'chestplate':(['# #','###','###'],'kyrys','chest_armor'),'leggings':(['###','# #','# #'],'kalhoty','leg_armor'),'boots':(['# #','# #'],'boty','foot_armor')}
def end(adj,cs): return adj+{'meč':'ý','krumpáč':'ý','kyrys':'ý','helma':'á','sekera':'á','lopata':'á','motyka':'á','kalhoty':'é','boty':'é'}[cs]+' '+cs
for m,adj,col in(('bronze','Bronzov','d09244'),('titanium','Titanov','7d9ac8')):
    for k,(pat,cs) in KINDS.items():
        n=f'{m}_{k}'; item(n,end(adj,cs)); ti(n,tool(k,col)); item_tool(n); shaped(n,pat,cat='equipment',**{'#':m+'_ingot','s':'minecraft:stick'}); tag('item','minecraft:'+k+'s',n)
    for k,(pat,cs,t) in PARTS.items():
        n=f'{m}_{k}'; item(n,end(adj,cs)); ti(n,armor_icon(k,col)); item_flat(n); shaped(n,pat,cat='equipment',**{'#':m+'_ingot'}); tag('item','minecraft:'+t,n)
    for layer in(1,2):
        c=C(64,32,seed=360+layer)
        def bx(u,v,w,hh,d,cond=lambda s,x,y:True):
            for s,x0,y0,ww,h2 in(('t',u+d,v,w,d),('d',u+d+w,v,w,d),('r',u,v+d,d,hh),('f',u+d,v+d,w,hh),('l',u+d+w,v+d,d,hh),('b',u+2*d+w,v+d,w,hh)):
                for x in range(ww):
                    for y in range(h2):
                        if cond(s,x,y): c.p(x0+x,y0+y,col,(26 if y==0 else -30 if y==h2-1 else 14 if x==0 else -14 if x==ww-1 else 0)+c.r.randint(-4,4))
        if layer==1:
            bx(0,0,8,8,8,lambda s,x,y:s=='t' or s!='d' and (y<4 or (s=='f' and x in(0,7) or s=='b' or s in'rl' and (x>1 if s=='r' else x<6)) and y<7)); bx(16,16,8,12,4,lambda s,x,y:s not in'd' and y<11); bx(40,16,4,12,4,lambda s,x,y:s=='t' or s!='d' and y<5); bx(0,16,4,12,4,lambda s,x,y:s=='d' or s!='t' and y>6)
        else: bx(0,16,4,12,4,lambda s,x,y:s=='t' or s!='d' and y<9); bx(16,16,8,12,4,lambda s,x,y:s not in'td' and y>7)
        c.save(A+f'textures/models/armor/{m}_layer_{layer}.png')
item('silver_sword','Stříbrný meč'); ti('silver_sword',tool('sword','e4ecf6')); item_tool('silver_sword'); shaped('silver_sword',['#','#','s'],cat='equipment',**{'#':'silver_ingot','s':'minecraft:stick'}); tag('item','minecraft:swords','silver_sword')
for n,cs,k,col,g in(('ruby_pickaxe','Rubínový krumpáč','pickaxe','e02848','ruby'),('sapphire_axe','Safírová sekera','axe','3464e0','sapphire'),('topaz_shovel','Topazová lopata','shovel','f0a628','topaz')):
    item(n,cs); ti(n,tool(k,col,'c8b078')); item_tool(n); tag('item','minecraft:'+k+'s',n); shaped(n,['ggg',' t ',' s '] if k=='pickaxe' else ['gg','gt',' s'] if k=='axe' else ['g','t','s'],cat='equipment',g=g,t='titanium_ingot',s='minecraft:stick')
for a in('incorrect_for_bronze_tool','incorrect_for_titanium_tool'): tag('block','survival:'+a,'#minecraft:incorrect_for_'+('stone' if 'bronze' in a else 'diamond')+'_tool')

# ================= KEMPOVÁNÍ =================
canvas='b5532f'; stripe='e6d3a8'
f=C(32,32,seed=400)
for x in range(32):
    for y in range(32): f.p(x,y,stripe if 12<=y<16 else canvas,f.r.randint(-5,5)-(10 if x%8==7 else 0)+(6 if (x+y)%2 else 0))
tb('tent_canvas',f)
def panel(front):
    c=C(48,32,seed=401)
    for x in range(48):
        for y in range(32):
            top=abs(x-23.5)-.5  # sklon 45°
            if y<top: continue
            if x in(0,47) and y>23: pass
            if front and abs(x-23.5)<(8.5 if y>14 else 8.5-(14-y)*.9): continue
            e=c.r.randint(-5,5)-(26 if y<top+2 else 0)-(18 if front and abs(x-23.5)<10.5 and y>8 else 0)
            c.p(x,y,canvas,e-12)
    return c
tb('tent_back',panel(False)); tb('tent_front',panel(True))
f=C(16,16); f.noise(['8a6238','7a5530'],6); tb('tent_pole',f)
def roof(sign):
    # deska 34×48 otočená o 45°: hledá se střed otáčení, aby výchozí poloha zůstala v mezích modelu
    L=17.3; cx=8+sign*12.2; cy=4.2; c0=(8+sign*4,4.2); a=45*(-sign)
    t=math.radians(a); ca,sa=math.cos(t),math.sin(t)
    # c' = o + R(c-o)  =>  (I-R) o = c' - R c
    bx=cx-(ca*c0[0]-sa*c0[1]); by=cy-(sa*c0[0]+ca*c0[1]); m=[[1-ca,sa],[-sa,1-ca]]; det=m[0][0]*m[1][1]-m[0][1]*m[1][0]
    o=[(bx*m[1][1]-m[0][1]*by)/det,(m[0][0]*by-m[1][0]*bx)/det,8]
    return el([round(c0[0]-L,3),c0[1]-.4,-16],[round(c0[0]+L,3),c0[1]+.4,32],'c',([round(v,3) for v in o],'z',a),uv=[0,0,16,16])
# model patří prostřední horní kostce: -16..32 vodorovně, -16..16 svisle
TE=[roof(-1),roof(1),el([-16,-16,-15.5],[-15.2,-7.5,31.5],'c',uv=[0,0,16,4]),el([31.2,-16,-15.5],[32,-7.5,31.5],'c',uv=[0,0,16,4]),
    el([-16,-16,-15],[32,16,-14.9],'b',faces='ns',uv=[0,0,16,16]),el([-16,-16,30.9],[32,16,31],'f',faces='ns',uv=[0,0,16,16]),el([7,14.8,-16],[9,16.2,32],'p',uv=[0,0,2,16]),
    el([-1,-16,30],[0,7,31],'p',uv=[0,0,1,16]),el([16,-16,30],[17,7,31],'p',uv=[0,0,1,16])]
model('tent','minecraft:block/block',{'c':'tent_canvas','b':'tent_back','f':'tent_front','p':'tent_pole','particle':'tent_canvas'},render_type=CUT,ambientocclusion=False,elements=TE,display={'gui':{'rotation':[25,205,0],'translation':[0,1,0],'scale':[.3,.3,.3]},'ground':{'scale':[.25,.25,.25]},'thirdperson_righthand':{'rotation':[75,45,0],'scale':[.2,.2,.2]},'firstperson_righthand':{'rotation':[0,45,0],'scale':[.2,.2,.2]},'fixed':{'scale':[.3,.3,.3]}})
model('tent_part',None,{'particle':'tent_canvas'}); block('tent','Stan')
v={}
for f_,r in(('north',180),('east',270),('south',0),('west',90)):
    for p in range(18): v[f'facing={f_},part={p}']=M('tent',y=r) if p==13 else M('tent_part')
state('tent',v); item_block('tent'); loot('tent',ent('tent',cond=[BOOM]))
f=C(16,16,seed=402)
for x in range(16):
    for y in range(16): f.p(x,y,'3f6f4a',f.r.randint(-5,5)+(-18 if y%4==3 else 8 if y%4==0 else 0)-(20 if x==8 else 0))
tb('sleeping_bag',f); f=C(16,16,seed=403); f.noise(['e6dcc4','d8ccb0'],5); tb('sleeping_bag_in',f); block('sleeping_bag','Spací pytel')
sb={'b':'sleeping_bag','i':'sleeping_bag_in','particle':'sleeping_bag'}
model('sleeping_bag_foot','minecraft:block/block',sb,elements=[el([1.5,0,0],[14.5,3,15],'b')]); model('sleeping_bag_head','minecraft:block/block',sb,elements=[el([1.5,0,6],[14.5,3,16],'b'),el([1.5,0,0],[14.5,1.6,7],'b'),el([2.5,1.6,1],[13.5,3.6,6],'i'),el([2,3,6],[14,3.4,8.5],'i')])
state('sleeping_bag',{f'facing={f_},part={p}':M('sleeping_bag_'+p,y=r) for f_,r in(('north',0),('east',90),('south',180),('west',270)) for p in('foot','head')})
f=C(seed=404); f.blob(8,8.5,6,4.2,'3f6f4a',6,26)
for x in(5,10): f.line(x,4,x,13,'c8a868')
f.blob(3.4,8.5,1.8,3,'e6dcc4',5);f.outline(); ti('sleeping_bag',f); item_flat('sleeping_bag'); loot('sleeping_bag',ent('sleeping_bag',cond=[prop('sleeping_bag',part='head'),BOOM])); tag('block','minecraft:beds','sleeping_bag')
# ohniště
stones=[([0,0,5],[3,3,9]),([1,0,1],[5,2.6,4]),([6,0,0],[10,3.2,3]),([11,0,1],[15,2.6,5]),([13,0,6],[16,3.4,10]),([11,0,11],[15,2.5,15]),([6,0,13],[10,3,16]),([1,0,10],[4,3.3,15])]
for lit in(0,1):
    e=[el(a,b,'s') for a,b in stones]+[el([3,0,3],[13,.6,13],'ash')]+[el([7,.5,1.5],[9,2.5,14.5],'l',([8,1,8],'y',r)) for r in(22.5,-45)]+[el([1.5,1.5,7],[14.5,3.5,9],'l',([8,1,8],'y',22.5))]
    tx={'s':'pebble_gravel','ash':'minecraft:block/coal_block' if not lit else 'minecraft:block/campfire_log_lit','l':'minecraft:block/campfire_log' if not lit else 'minecraft:block/campfire_log_lit','particle':'pebble_gravel'}
    if lit: tx['fire']='minecraft:block/campfire_fire'; e+=[el([2,2,8],[14,16,8],'fire',([8,8,8],'y',r),'ns',[0,0,16,16],shade=False) for r in(45,-45)]
    model('fire_pit'+('_lit' if lit else ''),'minecraft:block/block',tx,render_type=CUT,ambientocclusion=False,elements=e)
state('fire_pit',{f'fuel={k},lit={l}':M('fire_pit'+('_lit' if l=='true' else '')) for k in range(5) for l in('true','false')}); block('fire_pit','Ohniště'); item_block('fire_pit'); drop('fire_pit'); tag('block','minecraft:mineable/pickaxe','fire_pit')
shaped('fire_pit',['ppp','psp','ppp'],p='pebbles',s='minecraft:stick'); shaped('fire_pit',[' c ','csc',' c '],1,'fire_pit_from_cobble',c='minecraft:cobblestone',s='#minecraft:logs')
item('hatchet','Sekerka'); ti('hatchet',tool('hatchet','c8ccd4')); item_tool('hatchet'); shaped('hatchet',['#s',' s'],cat='equipment',**{'#':'minecraft:iron_ingot','s':'minecraft:stick'}); tag('item','minecraft:axes','hatchet')
f=C(seed=405); f.blob(8,9,5.6,5,canvas,6,26); f.blob(8,4,5,1.8,'3f6f4a',5,20)
for x in(5,11): f.line(x,5,x,13,stripe)
f.p(8,9,'e8c040');f.p(8,10,'c89a28');f.line(6,14,10,14,'7a3820');f.outline(); ti('camping_pack',f); item('camping_pack','Kempovací balíček'); item_flat('camping_pack')
shaped('tent',['sss','w w','wtw'],s='minecraft:stick',w='#minecraft:wool',t='minecraft:string'); shaped('sleeping_bag',['www','lll'],w='#minecraft:wool',l='#survival:hides')
tag('item','survival:hides','fur','minecraft:leather')
shaped('camping_pack',['wlw','sci','wfw'],w='#minecraft:wool',l='#survival:hides',s='minecraft:string',c='minecraft:coal',i='minecraft:iron_ingot',f='#minecraft:logs')
# lanový přejezd
model('zipline_post','minecraft:block/block',{'l':'pine_log','t':'pine_log_top','m':'bronze_block','particle':'pine_log'},elements=[el([5.5,0,5.5],[10.5,16,10.5],{'n':'l','s':'l','e':'l','w':'l','u':'t','d':'t'}),el([4.5,11.5,4.5],[11.5,14,11.5],'m')])
model('zipline_post_base','minecraft:block/block',{'l':'pine_log','t':'pine_log_top','particle':'pine_log'},elements=[el([5.5,0,5.5],[10.5,16,10.5],{'n':'l','s':'l','e':'l','w':'l','u':'t','d':'t'}),el([3,0,3],[13,2,13],'l')])
block('zipline_post','Lanový sloup'); state('zipline_post',{'half=lower':M('zipline_post_base'),'half=upper':M('zipline_post')}); f=C(seed=406); f.line(8,2,8,14,'8a4f30',w=2);f.line(6,4,11,4,'d09244');f.line(6,5,11,5,'a06a28');f.line(5,14,12,14,'6f3f28');f.outline(); ti('zipline_post',f); item_flat('zipline_post'); loot('zipline_post',ent('zipline_post',cond=[prop('zipline_post',half='lower')])); tag('block','minecraft:mineable/axe','zipline_post')
shaped('zipline_post',[' b ',' l ',' l '],2,b='bronze_ingot',l='#minecraft:logs')
f=C(seed=407)
for k,rad in((0,5.4),(1,3.6)):
    for a in range(60): t=a/60*6.283; f.p(8+math.cos(t)*rad,8+math.sin(t)*rad*.8,'c8a468' if a%4<2 else 'a08048')
f.line(12,11,14,14,'c8a468'); f.outline(); ti('rope',f); item('rope','Lano'); item_flat('rope'); shaped('rope',['f','f','f'],2,f='flax'); shaped('rope',['s','s','s'],1,'rope_from_string',s='minecraft:string')
f=C(seed=408)
for a in range(50): t=a/50*6.283; f.p(8+math.cos(t)*3.6,5+math.sin(t)*3.6,'d09244',20 if a>25 else -10); f.p(8+math.cos(t)*2.7,5+math.sin(t)*2.7,'a06a28')
f.p(8,5,'e8e8e8'); f.line(8,8,8,12,'8a8f98'); f.line(4,13,12,13,'7a5230');f.line(4,12,12,12,'9a6a40'); f.outline(); ti('pulley',f); item('pulley','Kladka'); item_flat('pulley'); shaped('pulley',[' b ','bib',' s '],b='bronze_ingot',i='minecraft:iron_ingot',s='minecraft:stick')

# ================= JÍDLO A OSTATNÍ =================
FOOD=[('venison','Zvěřina','a83238','7a4428'),('boar_meat','Kančí maso','c86058','8f5530'),('duck_meat','Kachní maso','e0a090','b87a3c')]
for n,cs,c1,c2 in FOOD:
    item(n,f'Syrov{"á" if n=="venison" else "é"} {cs[0].lower()+cs[1:]}'); ti(n,meat(c1)); item_flat(n); item('cooked_'+n,{'venison':'Pečená zvěřina','boar_meat':'Kančí pečeně','duck_meat':'Pečená kachna'}[n]); ti('cooked_'+n,meat(c2,'b07848',True)); item_flat('cooked_'+n); cook('cooked_'+n,n,.35,True); tag('item','minecraft:meat',n,'cooked_'+n)
def cray(col):
    c=C(seed=10)
    for i in range(6): c.blob(4+i*1.2,11-i,1.7-i*.05,1.7-i*.05,col,6,24)
    c.line(11,5,13,2,col);c.line(12,7,14,5,col);c.p(14,2,col);c.p(12,1,col);c.p(15,5,col)
    for i in range(3): c.p(5+i*2,14-i*2,col,-30);c.p(3+i*2,8-i*2,col,-30)
    c.outline();return c
item('crayfish_meat','Rak'); ti('crayfish_meat',cray('6a5a3e')); item_flat('crayfish_meat'); item('cooked_crayfish','Vařený rak'); ti('cooked_crayfish',cray('d8402a')); item_flat('cooked_crayfish'); cook('cooked_crayfish','crayfish_meat',.35,True)
def bowl(col,bits):
    c=C(seed=11); c.blob(8,7,6,2.4,col,8,10)
    for x,y,b in bits: c.p(x,y,b);c.p(x+1,y,b,-20)
    for y in range(8,14): 
        w=6-(y-8)*.7
        for x in range(int(8-w),int(9+w)): 
            if not (y==8 and 4<x<12): c.p(x,y,'8a5a34',14-(x-8)*4-y)
    c.outline();return c
for n,cs,col,bits,rec in(('mushroom_soup','Hřibová polévka','b08a58',[(5,6,'7a4a26'),(9,7,'7a4a26'),(8,5,'e8d8b4')],['boletus','boletus','#mushrooms','minecraft:bowl']),('cabbage_soup','Zelňačka','d0a050',[(5,6,'8ac46a'),(9,7,'8ac46a'),(7,5,'d83020')],['cabbage','pepper','minecraft:potato','minecraft:bowl']),('forest_salad','Lesní salát','6aa84a',[(5,6,'e0355a'),(9,7,'4a5fc0'),(8,5,'b07a3e')],['#berries','#berries','hazelnut','cabbage','minecraft:bowl']),('hunter_stew','Lovecký guláš','8a4024',[(5,6,'c86030'),(9,7,'7a4428'),(7,5,'e8c070')],['cooked_venison','pepper','minecraft:carrot','#mushrooms','minecraft:bowl'])):
    item(n,cs); ti(n,bowl(col,bits)); item_flat(n); shapeless(n,rec)
f=C(seed=12); f.line(2,14,14,2,'9a7040')
for x,y,q in((5,10,'7a4a26'),(8,7,'f0a63a'),(11,4,'7a4a26')): f.blob(x,y,2.4,2.2,q,8,26)
f.outline(); ti('mushroom_skewer',f); item('mushroom_skewer','Houbový špíz'); item_flat('mushroom_skewer'); shaped('mushroom_skewer',['b','c','s'],b='boletus',c='chanterelle',s='minecraft:stick'); 
f=C(seed=13); f.blob(8,9,6.4,4,'d8a050',6,20); f.blob(8,7.4,5,2.2,'7a2f60',10)
for x in(5,8,11): f.p(x,7,'e0355a');f.p(x+1,8,'4a5fc0')
f.outline(); ti('berry_pie',f); item('berry_pie','Koláč s lesním ovocem'); item_flat('berry_pie'); shapeless('berry_pie',['#berries','#berries','minecraft:sugar','minecraft:egg','minecraft:wheat'])
f=C(seed=14); f.blob(8,8,6,5.4,'7a5230',12,18)
for _ in range(34): x,y=f.r.randrange(3,13),f.r.randrange(3,13); f.line(x,y,x,y+2,'5a3a20' if f.r.random()<.5 else '9a6e44')
f.outline(); ti('fur',f); item('fur','Kožešina'); item_flat('fur'); shapeless('minecraft:leather',['fur'],1,'leather_from_fur')
f=C(seed=15); f.line(8,14,7,8,'c8b088',w=2); f.line(7,8,3,2,'d8c49c');f.line(7,8,12,3,'d8c49c');f.line(5,5,2,6,'d8c49c');f.line(10,5,13,7,'d8c49c');f.line(4,4,6,1,'d8c49c'); f.outline(); ti('antler',f); item('antler','Paroh'); item_flat('antler'); shapeless('minecraft:bone_meal',['antler'],5,'bone_meal_from_antler')
f=C(seed=16)
for x in range(2,14):
    for y in range(2,14):
        if (x,y) in((2,2),(13,3),(2,13),(12,13),(13,13)): continue
        f.p(x,y,'d8bf8a',f.r.randint(-8,8)-(16 if x in(2,13) or y in(2,13) else 0))
for a,b in((4,10),(5,9),(6,9),(7,8),(8,7),(9,7)): f.p(a,b,'8a5a30')
f.p(10,5,'c02020');f.p(11,6,'c02020');f.p(11,4,'c02020');f.p(9,6,'c02020');f.p(9,4,'c02020');f.line(4,5,6,4,'5a8a5a'); f.outline(); ti('old_map',f); item('old_map','Stará mapa'); item_flat('old_map')

# ================= DROBNOSTI =================
for n in CROSS+['undergrowth']:
    tag('block','minecraft:sword_efficient',n)
tag('block','minecraft:mineable/pickaxe'); tag('block','minecraft:enderman_holdable','pebble_gravel')
tag('item','survival:bear_food','raspberry','blackberry','blueberry','minecraft:sweet_berries','minecraft:honey_bottle','minecraft:honeycomb','minecraft:salmon','minecraft:cod')
tag('item','survival:deer_food','minecraft:apple','minecraft:wheat','minecraft:carrot','cabbage'); tag('item','survival:boar_food','minecraft:potato','minecraft:carrot','minecraft:beetroot','boletus','pea'); tag('item','survival:squirrel_food','hazelnut','pea','flax_seeds','minecraft:wheat_seeds')
tag('item','survival:duck_food','minecraft:wheat_seeds','minecraft:bread','pea','cabbage_seeds'); tag('item','survival:small_food','minecraft:apple','strawberry','raspberry','blueberry','blackberry')
tag('item','survival:beaver_food','#minecraft:saplings','minecraft:stick')
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'texty.py')).read())
for p in('zvirata.py','svet.py'):
    p=os.path.join(os.path.dirname(os.path.abspath(__file__)),p)
    if os.path.exists(p): exec(open(p).read())
for (k,n),v in TAGS.items():
    ns,p=n.split(':'); J(f'{ROOT}/data/{ns}/tags/{k}/{p}.json',{'values':sorted(set(v))})
J(A+'lang/en_us.json',LANG); J(A+'lang/cs_cz.json',LANG)
print(len(LANG),'textů')
