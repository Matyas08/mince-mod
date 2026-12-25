#!/usr/bin/env python3
"""Vyrobí všechny textury, modely, recepty, kořist, značky a české texty modu Survival.
Spuštění: python3 tools/generuj.py (z kterékoli složky). Soubory v resources neupravuj ručně, přepíšou se."""
import json, os, sys, math, shutil
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from malba import *
from tvary import *
ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','src','main','resources'); A=ROOT+'/assets/survival/'; D=ROOT+'/data/survival/'
for d in ('blockstates','models','textures/block','textures/item','shaders'): shutil.rmtree(A+d,ignore_errors=True)
for d in ('recipe','loot_table/blocks'): shutil.rmtree(D+d,ignore_errors=True)
LANG={}; TAGS={}
def J(path,o): os.makedirs(os.path.dirname(path),exist_ok=True); json.dump(o,open(path,'w'),ensure_ascii=False,separators=(',',':'))
def tb(n,c): c.save(A+f'textures/block/{n}.png')
def ti(n,c): c.save(A+f'textures/item/{n}.png')
def full(n): return n if ':' in n else 'survival:'+n
def TX(n): return n if ':' in n else 'survival:block/'+n
def tag(kind,name,*ids): TAGS.setdefault((kind,name),[]).extend(('#'+full(i[1:]) if i[0]=='#' else full(i)) for i in ids)
def both(name,*ids): tag('block',name,*ids); tag('item',name,*ids)
def model(n,parent=None,tex=None,**k):
    m=dict(k)
    if parent: m['parent']=parent
    if tex: m['textures']={a:TX(b) for a,b in tex.items()}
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
MATS=set(); ART={}
def pic(n):
    """Textura jako pole pro kreslení ikon."""
    p=A+'textures/block/'+n+'.png'; return np.asarray(Image.open(p).convert('RGBA')) if os.path.exists(p) else np.full((4,4,4),150)
def obj(n,o,tex,rt=CUT,**k):
    """Zapíše hladký model; tex: jméno v modelu → textura."""
    p=A+f'models/obj/{n}.obj'; os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w').write(o.text('vse.mtl')); MATS.update(o.q)
    model(n,'minecraft:block/block',{**tex,'particle':next(iter(tex.values()))},render_type=rt,ambientocclusion=False,loader='forge:obj',model=f'survival:models/obj/{n}.obj',flip_v=True,automatic_culling=False,**k); ART[n]=(o,tex)
def icon(n,item_=None,yaw=30,pitch=18,**k):
    o,tex=ART[n]; q=[(v,t) for t,qs in o.q.items() for v in qs]; im=render(q,{t:pic(x) for t,x in tex.items()},64,yaw,pitch,**k); i=item_ or n
    p=A+f'textures/item/{i}.png'; os.makedirs(os.path.dirname(p),exist_ok=True); im.save(p); item_flat(i)
four=lambda n:[M(n)]+[M(n,y=r) for r in(90,180,270)]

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
    tb(w+'_planks',planks(s+3,wd)); tb(w+'_leaves',leafy(s+4,lf,w)); tb(w+'_leaves_tuft',tuft(s+6,lf,w))
    a,b=door(s+5,wd,ds); tb(w+'_door_top',a); tb(w+'_door_bottom',b); tb(w+'_trapdoor',trapdoor(s+7,wd,ds))
    im=Image.new('RGBA',(64,128)); im.paste(a.im,(0,0)); im.paste(b.im,(0,64)); im=im.resize((29,58),Image.LANCZOS); di=Image.new('RGBA',(64,64)); di.paste(im,(17,3)); al=np.asarray(di).copy(); al[...,3]=np.where(al[...,3]>120,255,0); Image.fromarray(al).save((os.makedirs(A+'textures/item',exist_ok=True),A+f'textures/item/{w}_door.png')[1])
    sap=C(seed=s)
    if w=='pine':
        q=sap.stem([(8,16),(8.2,9),(8,2)],bk[1],lf[1],.4,.12)
        for k in range(230): t=sap.r.random(); y=14-12*t; x=8+sap.r.uniform(-1,1)*(1-t)*5.2; sap.leaf(x,y,2.6,.3,(1.9 if x>8 else -1.9)+sap.r.uniform(-.5,.5),sap.r.choice(lf),sap.r.randint(-30,24),'needle',0)
    else:
        q=sap.stem([(8,16),(7.7,11),(8.3,6.5)],bk[1],bk[0],.45,.2)
        for a_ in(-1.1,-.55,0,.5,1.05): b_=sap.stem([(8,9.5),(8+a_*3,7),(8+a_*5,5+abs(a_)*2.4)],bk[1],None,.2,.08); twigleaves(sap,b_,lf,{'willow':3.4,'maple':3.4}.get(w,2.8),{'willow':.95,'maple':3.1}.get(w,1.9),LEAFY[w][0],2,True,1)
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
    le=w+'_leaves'; E8=lambda y0,y1,r_:[{'from':[8+y0,y0+8,8],'to':[8+y1,y1+8,8],'rotation':{'origin':[8,8,8],'axis':'y','angle':r_},'shade':False,'faces':{f_:{'texture':'#t','uv':[0,0,16,16]} for f_ in('north','south')}},{'from':[8,y0+8,8+y0],'to':[8,y1+8,8+y1],'rotation':{'origin':[8,8,8],'axis':'y','angle':r_},'shade':False,'faces':{f_:{'texture':'#t','uv':[0,0,16,16]} for f_ in('east','west')}}]
    model(le,'minecraft:block/block',{'all':le,'t':le+'_tuft','particle':le},render_type=MIP,render_type_fast=MIP,ambientocclusion=False,elements=[{'from':[0,0,0],'to':[16,16,16],'faces':{f_:{'texture':'#all','cullface':f_} for f_ in('north','south','east','west','up','down')}}]+E8(-15,15,45 if w!='willow' else 22.5)+[{'from':[-6,8,-6],'to':[22,8,22],'rotation':{'origin':[8,8,8],'axis':'x','angle':22.5},'shade':False,'faces':{f_:{'texture':'#t','uv':[0,0,16,16]} for f_ in('up','down')}}]); state(le,{'':[M(le),M(le,y=90),M(le,x=90),M(le,x=90,y=90),M(le,x=180),M(le,x=180,y=90)]}); item_block(le); both('minecraft:leaves',le); tag('block','minecraft:mineable/hoe',le)
    sa=w+'_sapling'
    loot(le,alt(ent(le,cond=[SHEAR]),ent(sa,cond=[BOOM,{'condition':'minecraft:table_bonus','enchantment':'minecraft:fortune','chances':[.05,.0625,.0833,.1]}])),ent('minecraft:stick',[cnt(1,2)],[{'condition':'minecraft:inverted','term':SHEAR},{'condition':'minecraft:random_chance','chance':.03}]))
    model(sa,'minecraft:block/cross',{'cross':sa},render_type=CUT); state(sa); item_flat(sa,'survival:block/'+sa); drop(sa); both('minecraft:saplings',sa)
# visící vrbové proutí
wb=C(seed=77)
for i in range(7):
    x=1.2+i*2.25; q=wb.stem([(x,-1),(x+wb.r.uniform(-.5,.5),6),(x+wb.r.uniform(-.6,.6),wb.r.uniform(11,17.5))],'7a7a3e','8aa04a',.13,.07); twigleaves(wb,q,['5f8f3a','6fa246','7fb052'],2.9,.7,'lance',2,True,0,-26 if i%2 else 6)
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
MOSS=['5f7f2c','6f9234','4f6f26','7fa040']; mp=lichen(90,MOSS); tb('moss_patch',mp); mp=lichen(91,MOSS)
for k_ in range(2):
    q_=lichen(92+k_,MOSS); mp.i.alpha_composite(q_.i)
tb('moss_patch_2',mp)
for i,(w,adj,g) in enumerate(STUMPS):
    own=w in G; lg=TX(w+'_log') if own else f'minecraft:block/{w}_log'; tp=lg+'_top'; ins='survival:block/stripped_'+w+'_log' if own else f'minecraft:block/stripped_{w}_log'
    n=w+'_stump'; block(n,f'Pařez {g}'); both('survival:stumps',n)
    sd=i*1.7; ang=np.linspace(0,2*math.pi,21)
    def stump(k,y1,low=0): return Grid(np.array([[(8+math.cos(t)*rr,y,8+math.sin(t)*rr) for t in ang[:-1] for rr in[(5.7+.35*math.sin(3*t+sd)+.25*math.sin(5*t+sd*2)+2.1*max(0,math.cos(2.5*t+sd))**2*(1-y/7.5)**3.2)*k]]+[(8+math.cos(0)*0,y,8)] for y in(low,1.1,2.4,4.2,y1)]))
    for age in range(3):
        o=Obj(); g_=stump(1,7.2); g_.P[:,-1]=g_.P[:,0]; g_=Grid(g_.P); o.grid('side',g_,rep=2); rim=g_.P[-1]; cen=np.array([8,7.35,8])
        def disk(tx,yy,k=1.): o.add(tx,[[(np.array([8+(rim[j2][0]-8)*k*(m),yy+(0 if m else .15),8+(rim[j2][2]-8)*k*m]),(.5+(rim[j2][0]-8)*m/13.4,.5+(rim[j2][2]-8)*m/13.4),np.array([0,1.,0])) for j2,m in((j,1),(j,0),(j+1,0),(j+1,1))] for j in range(20)])
        disk('top',7.2)
        if age:
            for q_ in((1.035,1.07) if age==2 else (1.04,)): m_=stump(q_,7.35); m_.P[:,-1]=m_.P[:,0]; o.grid('moss' if q_<1.05 else 'moss2',Grid(m_.P),rep=2)
            disk('moss' if age==1 else 'moss2',7.42,1.03)
        obj(f'{n}_{age}',o,{'side':lg,'top':tp,'moss':'moss_patch','moss2':'moss_patch_2'})
    state(n,{f'moss={a}':M(f'{n}_{a}') for a in range(3)}); item_block(n,n+'_0')
    loot(n,alt(ent(n,cond=[SILK]),ent('minecraft:stick',[cnt(2,5)])),ent('minecraft:moss_carpet',[cnt(1)],[prop(n,moss=2)]))
    n='hollow_'+w+'_log'; block(n,f'Dutý kmen {g}'); both('survival:hollow_logs',n)
    out_=tube([(8,0,8,7.9,7.9),(8,16,8,7.9,7.9)],hint=(0,0,1),seg=16,sub=1,cap=(None,None),power=2.7); inn=tube([(8,0,8,5.3,5.3),(8,16,8,5.3,5.3)],hint=(0,0,1),seg=16,sub=1,cap=(None,None),power=2.4); out_=Grid(out_.P[1:3]); inn=Grid(inn.P[1:3]); inn.N=-inn.N; inn.rev=not inn.rev
    base=Obj().grid('side',out_,rep=2).grid('in',inn,rep=2)
    for row,ny in((0,-1.),(1,1.)): base.add('top',[[(p_,(p_[0]/16,p_[2]/16),np.array([0,ny,0])) for p_ in(out_.P[row][j],inn.P[row][j],inn.P[row][j+1],out_.P[row][j+1])][::(1 if (ny>0) else -1)] for j in range(16)])
    tx_={'side':lg,'in':ins,'top':tp}; obj(n,base,tx_)
    # po otočení na x/z je nahoře strana s = jih
    ms=Obj(); ms.q={k:list(v) for k,v in base.q.items()}; sh2=tube([(8,0,8,8.15,8.15),(8,16,8,8.15,8.15)],hint=(0,0,1),seg=16,sub=1,cap=(None,None),power=2.7); ms.grid('moss',Grid(sh2.P[1:3]),rep=2); obj(n+'_mossy',ms,{**tx_,'moss':'moss_patch'})
    ax={'x':dict(x=270,y=90),'y':{},'z':dict(x=270)}
    state(n,{f'axis={a},mossy={m}':M(n+('_mossy' if m=='true' else ''),**r) for a,r in ax.items() for m in('false','true')}); item_block(n); drop(n)
    shapeless((('survival:' if own else 'minecraft:')+w+'_planks'),[n],3,f'{w}_planks_from_hollow')
    tag('block','minecraft:mineable/axe',n,w+'_stump')

# ================= KVĚTINY, PODROST, HOUBY =================
FLOWERS=[('bluebell','Zvonek','bell','6a6fe0','ffffff',2,'blue'),('lavender','Levandule','spike','8a5fd0','c9a8ee',3,'purple'),('lupine','Lupina','spike','d0508a','f2c0d8',2,'pink'),('snowdrop','Sněženka','drop','f4f7f2','d8e8d0',3,'white'),
 ('primrose','Petrklíč','star','f5e06a','f0a020',3,'yellow'),('heather','Vřes','spike','b8569c','e2a4cf',3,'magenta'),('yarrow','Řebříček','umbel','eee6dc','ffffff',2,'light_gray'),('forget_me_not','Pomněnka','star','6db4ee','f7e25a',3,'light_blue')]
for i,(n,cs,st,a,b,k,dye) in enumerate(FLOWERS):
    cross(n,cs,flower(200+i,st,a,b,k)); drop(n); both('minecraft:small_flowers',n); shapeless(f'minecraft:{dye}_dye',[n],1,f'{dye}_dye_from_{n}')
# (x, z, výška, poloměr klobouku, výška klobouku, náklon)
MUSH=[('boletus','Hřib',[(7,8,7.5,4.2,3.2,.05),(11.8,11.5,4.5,2.4,2,-.12)],'7a4a26','e8d8b4',None,1.7,'d8c890'),('chanterelle','Liška',[(5.5,6,5,2.9,-1.2,.1),(10.4,7,6.2,3.3,-1.4,-.1),(8,11.6,4,2.4,-1,.15),(4,11,3,1.6,-.7,0)],'f0a02c','f2b850',None,.8,'e89a28'),
 ('fly_agaric','Muchomůrka',[(7.4,7.6,9.5,4.7,2.7,.06),(12.2,11.8,4.8,2.3,2.2,-.1)],'c8201a','f2ecdf','fbf6ea',.95,'f4eee0'),('parasol','Bedla',[(7.6,7.6,12.5,5.6,2.2,.05),(12.4,11.6,7,2.2,2.6,-.08)],'c9a980','cdb898','7f5a38',.6,'efe6d4'),('honey_fungus','Václavka',[(6,6,6.5,2.2,1.4,.1),(9.4,6.6,8,2.6,1.6,-.05),(7.6,9.6,5.2,2.1,1.4,.12),(11,10,6,2.1,1.3,-.14),(5,10.4,3.8,1.6,1.1,.1),(9.2,12.2,3.6,1.6,1,0)],'bc8236','e2cd9c','7d5220',.55,'e6d2a4'),
 ('glowcap','Svítivka',[(5.6,6.4,7,2.9,2.6,.08),(10.6,7.6,9.4,3.1,2.9,-.06),(8,11.6,4.6,2,1.9,.1),(12.8,12,3,1.3,1.3,0)],'38d8bc','b4f0e4','eafffa',.55,'c8fff2'),('bluecap','Modrohlávek',[(7.4,7.6,9.6,4.4,2.6,.05),(12,11.4,5,2.2,1.7,-.1),(3.8,11.6,3.8,1.6,1.3,0)],'2f54d4','a4baec','a8d0ff',.75,'8ab8ff'),('shadecap','Stínovka',[(6,7,8.5,3.6,3.8,.08),(11.4,9.6,6.4,2.7,3,-.1),(7,12.6,4,1.7,1.9,0)],'5c3a80','b9a6c8','c890ee',.55,'8a68a8')]
def mushroom_tex(seed,cap,stem,spots_,gill):
    c=C(seed=seed); r_=c.r; c.d.rectangle((0,0,256,256),fill=h(cap)+(255,))
    for y in range(8): c.d.rectangle((0,y*16,256,y*16+16),fill=sh(cap,22-y*6)+(255,))
    for _ in range(150): x=r_.random()*16; y=r_.random()*7; c.stem([(x,y),(x+r_.uniform(-.2,.2),y+r_.uniform(.6,2.4))],cap,None,.12,.03,0) if r_.random()<.2 else c.ell(x,y,r_.uniform(.15,.5),r_.uniform(.3,.8),cap,r_.randint(-16,16)-int(y*4)+18)
    if spots_:
        for k in range(34): x,y=r_.random()*16,r_.uniform(1.4,7.2); q=r_.uniform(.35,.8); c.ell(x,y+.12,q*1.1,q*.8,cap,-40); c.ell(x,y,q,q*.7,spots_,r_.randint(-10,6))
    c.d.rectangle((0,128,256,184),fill=h(gill)+(255,))
    for k in range(64): c.d.rectangle((k*4,128,k*4+1,184),fill=sh(gill,-46)+(255,))
    c.d.rectangle((0,184,256,256),fill=h(stem)+(255,))
    for _ in range(120): x=r_.random()*16; y=r_.uniform(11.5,15); c.stem([(x,y),(x+.1,y+r_.uniform(.8,2))],stem,None,.1,.05,0) if 0 else c.d.line((x*16,y*16,x*16+2,y*16+r_.randint(10,40)),fill=sh(stem,r_.randint(-30,14))+(255,),width=3)
    return c
for i,(n,cs,sp_,cap_,stem_,sp2,sr,gill) in enumerate(MUSH):
    o=Obj()
    for k,(x,z_,H_,R_,cH,tl) in enumerate(sp_):
        x0,z0=x-tl*H_*1.6,z_+tl*H_*.8; thick=sr*(R_/sp_[0][3])**.6; y0=H_-abs(cH)
        fat=1.55 if n in('boletus','fly_agaric') else 1.15; o.grid('m',Grid(tube([(x0,-.2,z0,thick*fat,thick*fat),((x+x0)/2,y0*.45,(z_+z0)/2,thick,thick),(x,y0+.5,z_,thick*.9,thick*.9)],hint=(0,0,1),seg=8,sub=2,cap=(None,None)).P[1:-1]),(0,.735,1,.99))
        if cH<0:   # liška: nálevka
            o.grid('m',lathe((x,y0,z_),[(thick,-.4),(R_*.6,.5),(R_,1.5)],11,wob=.07,seed=k,tilt=(tl,-tl)),(0,.52,1,.7)); o.grid('m',lathe((x,y0,z_),[(.01,.5),(R_*.5,.75),(R_*.86,1.6),(R_,1.5)],11,up=1,wob=.07,seed=k,tilt=(tl,-tl)),(0,.05,1,.48)); continue
        pr={'parasol':[(.01,1.),(.16,.97),(.3,.8),(.62,.62),(.9,.28),(1,.0)],'shadecap':[(.01,1.),(.18,.88),(.42,.62),(.66,.32),(.88,.08),(1,-.08)]}.get(n,[(.01,1.),(.34,.95),(.64,.77),(.86,.47),(.98,.14),(.96,.0)])
        o.grid('m',lathe((x,y0,z_),[(a_*R_,b_*cH) for a_,b_ in pr],12,up=1,wob=.02,seed=k,tilt=(tl,-tl)),(0,.01,1,.49)); o.grid('m',lathe((x,y0,z_),[(pr[-1][0]*R_,pr[-1][1]*cH),(thick*.8,.12*abs(cH))],12,up=-1,wob=.02,seed=k,tilt=(tl,-tl)),(0,.51,1,.7))
        if n in('fly_agaric','parasol') and k==0: o.grid('m',lathe((x,y0-1.1,z_),[(thick*.9,.5),(thick*1.9,-.3)],10,up=1),(0,.74,1,.85),both=True)
    tb(n,mushroom_tex(230+i,cap_,stem_,sp2,gill)); block(n,cs); obj(n,o,{'m':n}); state(n,{'':four(n)}); icon(n,pitch=12); drop(n); tag('item','survival:mushrooms',n); CROSS.append(n)
cross('undergrowth','Lesní podrost',blades(250,['3f6b2a','4f8034','6a9a40'],12,6,3)); cross('wood_fern','Kapraď',C())
f=C(seed=251); q=f.stem([(8,16),(8,8),(8,.2)],'4a6a2c','6f9a44',.22,.05)
for k in range(12):
    y=14.4-k*1.2; L=6.8*math.sin(min(1,(k+2)/5)*1.57)*(1-(k/12)**2)+.5
    for g_ in(-1,1):
        p=f.stem([(8,y),(8+g_*L*.55,y-.7),(8+g_*L,y-.5)],'4a7a2e','6a9a40',.1,.03); twigleaves(f,p,['3f7a2c','4f8f38','62a446'],1.05,.5,'round',1,True,1,-14 if g_>0 else 6)
tb('fern_frond',f); o=Obj()
for k in range(11):
    a_=k*2.4+.3; d_=np.array([math.cos(a_),0,math.sin(a_)]); L=(9.2,7.4,8.4)[k%3]; hh=(9.5,12.5,6.5)[k%3]; t_=np.array([-math.sin(a_),0,math.cos(a_)]); o.grid('f',strip([np.array([8,0,8])+d_*L*u+np.array([0,hh*(1.9*u-1.35*u*u),0]) for u in(0,.3,.62,1.)],[3.1]*4,2,t_,.22),(0,1,1,0),both=True)
block('wood_fern','Kapraď'); obj('wood_fern',o,{'f':'fern_frond'}); state('wood_fern',{'':four('wood_fern')}); icon('wood_fern',pitch=30); CROSS.append('wood_fern')
f=bush(252,1,['4c7d34','5c9040','3f6b2c','6a9e4a'],shape='oval'); f=C(seed=252)
for layer in(0,1):
    for i in range(7): a_=(i+.5)/7*2-1; q=f.stem([(8+a_,16),(8+a_*4,10.5),(8+a_*6.4,(5.2 if layer else 3)+abs(a_)*3)],'5a3f28','7d5a38',.3,.08); twigleaves(f,q,['4c7d34','5c9040','3f6b2c','6a9e4a'],2.,1.3,'oval',1,True,3,-34+36*layer)
cross('shrub','Keřík',f)
f=blades(253,['5f8540','7aa050','8ab05c'],7,7,3)
for x in(2.6,5.4,8,10.8,13.4):
    y=3.4+(x*7)%3.4; f.stem([(8+(x-8)*.6,16),(x,(16+y)/2),(x,y+1)],'7aa050','9ab46a',.17,.1)
    for k in range(46): a_=f.r.random()*6.28; q=math.sqrt(f.r.random()); f.stem([(x,y+.6),(x+math.cos(a_)*q*1.1,y+math.sin(a_)*q*1.25),(x+math.cos(a_)*q*1.7,y+math.sin(a_)*q*1.7+.3)],sh('f6f6f0',-24+int(24*q)),'ffffff',.13,.03,0)
cross('cotton_grass','Suchopýr',f)
cross('marsh_marigold','Blatouch',flower(254,'puff','f2c81e','f2c81e',3))
f2=C(seed=256)
for i in range(13):
    x=.7+i*1.2; n=f2.r.uniform(7,16); q=f2.stem([(x,-1),(x+f2.r.uniform(-.7,.7),n*.5),(x+f2.r.uniform(-1,1),n)],'1f5a56','48b8a4',.22,.07)
    for k in range(3,len(q)-1,3): (X,Y)=q[k]; f2.stem([(X,Y),(X+f2.r.uniform(-1.4,1.4),Y+1.4)],'2f7f74','5ad0ba',.09,.03)
    f2.ell(*q[-1],.62,.8,'2f9a88'); f2.ell(*q[-1],.42,.55,'a8fff0'); f2.ell(q[-1][0]-.1,q[-1][1]-.15,.18,.22,'ffffff')
block('glow_roots','Svítící kořínky'); tb('glow_roots',f2); model('glow_roots','minecraft:block/cross',{'cross':'glow_roots'},render_type=CUT); state('glow_roots'); item_flat('glow_roots','survival:block/glow_roots'); loot('glow_roots',ent('glow_roots',cond=[SHEAR]))
f=C(seed=257)
for a_ in(-1.15,-.75,-.38,0,.34,.72,1.1): L=6.5+3.5*math.cos(a_*1.2); f.leaf(8+a_*1.2,16,L,1.5,a_*.8,'4a88b8',-18 if abs(a_)>.6 else 6,'lance',30)
for x,y in((8,3.4),(4.2,6.4),(11.8,5.8)):
    f.stem([(8+(x-8)*.3,14),(x,y+3),(x,y)],'5a9ac0','a8dcf4',.16,.1)
    for k in range(7): f.leaf(x,y,2.5,1.05,k*.898,'a8dcff',-34+18*(k%3)+10,'lance',40)
    f.ell(x,y,.5,.5,'ffffff')
cross('crystal_flower','Krystalový květ',f); drop('crystal_flower')
f=blades(258,['3a6a5a','4a8070','7ab0a0'],10,5,4); cross('cave_grass','Jeskynní tráva',f)
for n in('undergrowth','wood_fern','cotton_grass','cave_grass'): loot(n,ent(n,cond=[SHEAR]))
loot('shrub',alt(ent('shrub',cond=[SHEAR]),ent('minecraft:stick',[cnt(1,2)]))); drop('marsh_marigold')
both('minecraft:small_flowers','marsh_marigold','crystal_flower')
# keře s plody
BUSHES=[('raspberry','Malina','Maliník','e0355a','f0c0c8',['4f8f3a','5fa045','417a30']),('blackberry','Ostružina','Ostružiník','3a2350','b8405a',['3f7030','4c8038','345f28']),('blueberry','Borůvka','Borůvčí','4a5fc0','c8d0b0',['4a7a50','5a8c5c','3c6644']),('hazelnut','Lískový oříšek','Líska','b07a3e','a8c060',['6a9a3a','7aac48','588430'])]
for i,(n,fr,bu,c1,c2,lf) in enumerate(BUSHES):
    b=n+'_bush'; block(b,bu); item(n,fr)
    for a in range(4): tb(f'{b}_{a}',bush(260+i*5,a,lf,c1,c2,shape={'hazelnut':'round','blueberry':'oval'}.get(n,'jag'),cluster=n in('raspberry','blackberry'),size=.62 if n=='blueberry' else .85,spec=20 if n=='hazelnut' else 55)); model(f'{b}_{a}','minecraft:block/block',{'t':f'{b}_{a}','particle':f'{b}_{a}'},render_type=CUT,ambientocclusion=False,elements=[{'from':[.4,0,z_],'to':[15.6,15.2,z_],'rotation':{'origin':[8,8,8],'axis':'y','angle':g_},'shade':False,'faces':{q_:{'texture':'#t','uv':[0,0,16,16]} for q_ in('north','south')}} for z_,g_ in((8,45),(8,-45),(6.6,0),(9.4,22.5))]+[{'from':[8,0,.4],'to':[8,15.2,15.6],'shade':False,'faces':{q_:{'texture':'#t','uv':[0,0,16,16]} for q_ in('east','west')}}])
    state(b,{f'age={a}':M(f'{b}_{a}') for a in range(4)}); ti(n,berry(c1,cluster=n in('raspberry','blackberry'))); item_flat(n); tag('item','survival:berries' if n!='hazelnut' else 'survival:nuts',n); tag('item','minecraft:fox_food',n)
    loot(b,ent(n,[cnt(2,3)],[prop(b,age=3)]),ent(n,[cnt(1)],[prop(b,age=2)]),ent(n,[cnt(1)],[prop(b,age=0)]))
# větvičky a oblázky na zemi
tb('twig_bark',bark(270,['8a6a48','74563a','5a4230'],'v')); tb('fallen_leaf',(lambda c:(c.leaf(8,15.5,15,12,0,'a8763a',0,'oak',-40),c)[1])(C(seed=271))); o=Obj(); rr=np.random.default_rng(5)
for x0,z0,a_,L in((2,4,.35,11),(12.6,2.4,1.9,9.5),(3,12.8,-.25,10),(8,9,2.6,4.6),(10.5,12,.9,4)):
    p=[np.array([x0+math.cos(a_)*L*t,.35+.5*math.sin(t*3.1),z0+math.sin(a_)*L*t+math.sin(t*5)*.45]) for t in(0,.35,.7,1.)]; o.grid('b',tube([(*q_,.42-.24*t,.42-.24*t) for q_,t in zip(p,(0,.35,.7,1))],seg=5,sub=1,cap=(None,None)),(0,0,.6,1)); o.grid('b',cone(p[1],p[1]+np.array([math.cos(a_+.8)*3,.7,math.sin(a_+.8)*3]),.2,4))
for k in range(7): x,z_=rr.uniform(2.5,13.5,2); a_=rr.uniform(0,6.28); d_=np.array([math.cos(a_),.12,math.sin(a_)]); t_=np.array([-d_[2],0,d_[0]]); o.grid('l',strip([np.array([x,.15,z_]),np.array([x,.5,z_])+d_*1.3,np.array([x,.2,z_])+d_*2.7],[1.1]*3,1,t_),(0,1,1,0),both=True)
block('twigs','Větvičky'); obj('twigs',o,{'b':'twig_bark','l':'fallen_leaf'}); state('twigs',{'':four('twigs')}); icon('twigs',pitch=50); loot('twigs',ent('minecraft:stick',[cnt(1,2)]))
n_=noise(272,5,5); tb('pebble',T(ramp(.55*n_+.45*noise(273,28,28,o=2),['6f6c68','8a867e','a29c92','b8b2a6'])*relief(noise(274,8,8,o=2),.55)[...,None])); o=Obj()
for k,(x,z_,a,b) in enumerate(((4,4.4,2.4,1.5),(10.6,3.6,1.8,1.1),(12.2,10.8,2.5,1.7),(5.4,11.6,2,1.2),(8.3,7.4,1.3,.8),(2.2,8.6,1,.7),(9,13.6,1.1,.7))): o.grid('p',ball((x,b*.55,z_),(a,b,a*.82),8,6,.16,k),((k%3)*.3,0,(k%3)*.3+.4,1))
block('pebbles','Oblázky'); obj('pebbles',o,{'p':'pebble'}); state('pebbles',{'':four('pebbles')}); icon('pebbles',pitch=35); drop('pebbles')
f=stones(273,34,['7c7a76','948e84','a8a094','9a8a78','7c8288','b4aca0'],gap=1.2,warp=6)
tb('pebble_gravel',f); block('pebble_gravel','Oblázkový břeh'); model('pebble_gravel','minecraft:block/cube_all',{'all':'pebble_gravel'}); state('pebble_gravel',{'':four('pebble_gravel')}); item_block('pebble_gravel'); drop('pebble_gravel'); shaped('pebble_gravel',['##','##'],**{'#':'pebbles'}); tag('block','minecraft:mineable/shovel','pebble_gravel')
# lišejníky
for n,cs,col in(('gray_lichen','Šedý lišejník',['a8b8a0','94a68c','bccab4']),('orange_lichen','Oranžový lišejník',['d08a30','e0a040','b87424'])):
    f=lichen(len(n),col)
    tb(n,f); block(n,cs); model(n,'minecraft:block/glow_lichen',{'glow_lichen':n,'particle':n},render_type=CUT)
    dirs=[('north',{}),('east',dict(y=90)),('south',dict(y=180)),('west',dict(y=270)),('up',dict(x=270)),('down',dict(x=90))]
    J(A+f'blockstates/{n}.json',{'multipart':[{'when':{d:'true'},'apply':M(n,uvlock=True,**r) if r else M(n)} for d,r in dirs]}); item_flat(n,'survival:block/'+n); loot(n,ent(n,cond=[SHEAR])); tag('block','minecraft:mineable/axe',n)
    shapeless('minecraft:light_gray_dye' if n[0]=='g' else 'minecraft:orange_dye',[n],1,'dye_from_'+n)
# voda
def tall(n,cs,lo,up):
    block(n,cs); tb(n+'_bottom',lo); tb(n+'_top',up)
    for q in('bottom','top'): model(f'{n}_{q}','minecraft:block/cross',{'cross':f'{n}_{q}'},render_type=CUT)
    state(n,{'half=lower':M(n+'_bottom'),'half=upper':M(n+'_top')}); item_flat(n,f'survival:block/{n}_top'); loot(n,ent(n,cond=[prop(n,half='lower')]))
def reeds2(seed,cat):
    c=C(16,32,seed=seed); r_=c.r
    for i in range(26): t=i/26; x=8+r_.uniform(-6,6); L=r_.uniform(9,23); b_=(x-8)*.35+r_.uniform(-2.4,2.4); c.stem([(x,32.3),(x+b_*.2,32-L*.55),(x+b_,32-L)],sh('5f8a38',-44+int(40*t)),sh('8aac50',-20+int(26*t)),.42 if cat else .34,.04,10)
    for i,x in enumerate((3,6.2,9,12.2,14)[:5 if not cat else 4]):
        y=(3.5,1.6,5,2.6,7)[i]; b_=r_.uniform(-.8,.8); c.stem([(x,32.3),(x+b_*.4,18),(x+b_,y)],'7f9a48','b0ae68',.26,.13); X=x+b_
        if cat: c.stem([(X,y),(X,y-1.6)],'c8b070',None,.12,.05); c.stem([(X,y+6),(X,y+5.6),(X,y+.9),(X,y+.5)],'5f3519',None,.72,.72,20); c.ell(X,y+.6,.7,.5,'6f4222'); c.ell(X,y+6,.7,.4,'4a2812')
        else:
            for k in range(34): t=r_.random(); c.stem([(X,y+4*t),(X+r_.uniform(-.4,1.6)*(.4+t),y+4*t-.7),(X+r_.uniform(.2,2.4)*(.3+t),y+4*t+.7)],sh('a88a5c',r_.randint(-26,30)),'d8c090',.13,.04,0)
    a_=c.arr(); return T(a_[:64,:,:3],a_[:64,:,3]),T(a_[64:,:,:3],a_[64:,:,3])
for n,cs,k in(('reeds','Rákosí',0),('cattail','Orobinec',1)): u_,l_=reeds2(280+k,k); tall(n,cs,l_,u_)
f=C(seed=284)
for i in range(6): x=2+i*2.4; q=f.stem([(x,16.2),(x+f.r.uniform(-1,1),10),(x+f.r.uniform(-1.4,1.4),2+i%3*2)],'3a7a4a','56a870',.16,.08); twigleaves(f,q,['3f8a5a','56a870','2f7048'],2.1,.62,'lance',1,True,0,-20 if i%2 else 6)
block('pondweed','Vodní mor'); tb('pondweed',f); model('pondweed','minecraft:block/cross',{'cross':'pondweed'},render_type=CUT); state('pondweed'); item_flat('pondweed','survival:block/pondweed'); loot('pondweed',ent('pondweed',cond=[SHEAR]))
def pad_(c,x,y,q,a0,e=0):
    P=[(x+math.cos(a0+t)*q*(1+.025*math.sin(t*9)),y+math.sin(a0+t)*q*(1+.025*math.sin(t*9))) for t in np.linspace(.22,6.06,34)]; c.poly(P+[(x,y)],'2f6f2c',e-14); c.poly([(x+(X-x)*.94-.08,y+(Y-y)*.94-.1) for X,Y in P]+[(x,y)],'458f3a',e)
    for t in np.linspace(.5,5.8,13): c.stem([(x,y),(x+math.cos(a0+t)*q*.5,y+math.sin(a0+t)*q*.5),(x+math.cos(a0+t)*q*.93,y+math.sin(a0+t)*q*.93)],sh('6fb054',e),None,.13,.03,0)
    for _ in range(int(q*5)): t=c.r.random()*5.8+.24; m=math.sqrt(c.r.random())*q*.9; c.ell(x+math.cos(a0+t)*m,y+math.sin(a0+t)*m,c.r.uniform(.1,.4),c.r.uniform(.1,.3),'458f3a',e+c.r.randint(-14,16))
pad=C(seed=285); pad_(pad,12.4,12.6,3.2,2.2,-12); pad_(pad,7,7,6.8,.4)
tb('lily_pad',pad)
tb('lily_heart',T(ramp(noise(3,20,20,o=2),['c89a18','f2c832','ffe88a'])))
for n,cs,col in(('white_water_lily','Bílý leknín','f8f4f0'),('pink_water_lily','Růžový leknín','f09ac0')):
    f=C(seed=286); f.leaf(8,16,16,12,0,mix(col,'e8f0c0',.25),-6,'oval',-10); f.leaf(8,14,13,8,0,col,8,'oval',-8); tb(n,f); o=Obj(); c0=np.array([7,.35,7]); o.add('p',[[(np.array([x,.25,z_]),(x/16,z_/16),np.array([0,1.,0])) for x,z_ in((0,0),(0,16),(16,16),(16,0))]])
    for ring,(m,L,up_) in enumerate(((9,4.6,.35),(8,3.9,.95),(6,2.9,1.9))):
        for k in range(m):
            a_=(k+ring*.5)/m*6.283; d_=np.array([math.cos(a_),0,math.sin(a_)]); t_=np.array([-d_[2],0,d_[0]]); u_=np.array([0,1.,0]); s_=1/math.hypot(1,up_); o.grid('f',strip([c0+d_*.4,c0+(d_*.55+u_*up_*.5)*L*s_,c0+(d_*.95+u_*up_*1.1)*L*s_],[1.15]*3,2,t_,.22),(0,1,1,0),both=True)
    o.grid('y',ball(c0+np.array([0,1.2,0]),(.85,.8,.85),8,6)); block(n,cs); obj(n,o,{'p':'lily_pad','f':n,'y':'lily_heart'}); state(n,{'':four(n)}); icon(n,pitch=38); drop(n)
f=C(seed=287,wrap=True)
for _ in range(210):
    x,y=f.r.random()*16,f.r.random()*16; a_=f.r.random()*6.28; q=f.r.uniform(.38,.62); e_=f.r.randint(-24,14)
    for k in range(3): f.ell(x+math.cos(a_+k*2.09)*q*.8,y+math.sin(a_+k*2.09)*q*.8,q,q*.85,'6fae3a',e_+k*7)
tb('duckweed',f); block('duckweed','Okřehek'); model('duckweed','minecraft:block/block',{'p':'duckweed','particle':'duckweed'},render_type=CUT,ambientocclusion=False,elements=[el([0,.2,0],[16,.2,16],'p',faces='ud')]); state('duckweed',{'':four('duckweed')}); item_flat('duckweed','survival:block/duckweed'); drop('duckweed')
n_=noise(288,2,3); q=.5+.5*np.sin(noise(289,3,3)*26); f=T(ramp(.25+.4*n_+.35*q,['b8a586','cbbb98','dccfae','ece4cc'])*relief(q*.5+noise(290,16,16,o=2)*.4,.7)[...,None]*(1-.12*smooth(.7,.85,noise(291,5,5)))[...,None])
tb('thermal_stone',f); block('thermal_stone','Termální kámen'); model('thermal_stone','minecraft:block/cube_all',{'all':'thermal_stone'}); state('thermal_stone'); item_block('thermal_stone'); drop('thermal_stone'); tag('block','minecraft:mineable/pickaxe','thermal_stone')

# ================= PLODINY =================
CROPS=[('strawberry','Jahoda','Jahodník','strawberry_seeds','Semínka jahod','e03a3a'),('flax','Len','Len','flax_seeds','Lněná semínka','6a94e8'),('cabbage','Zelí','Zelí','cabbage_seeds','Semínka zelí','8ac46a'),('pea','Hrášek','Hrách','pea_seeds','Semínka hrachu','7ec83a'),('pepper','Paprika','Paprika','pepper_seeds','Semínka papriky','d83020')]
def crop_tex(n,k,col):
    c=C(seed=300+len(n)+k); r_=c.r; g=['3f8030','4f9a3a','62b04a']; H=[3,6.5,10,13.5][k]
    if n=='strawberry': H*=.62
    if n=='cabbage':
        for x in(2.4,6.2,10,13.8):
            q=(1.1,1.7,2.3,2.7)[k]
            for a_ in(-1.5,1.5,-1.1,1.1,-.7,.7): c.leaf(x,16,q*2.1,q*1.5,a_,'5a9a5a',r_.randint(-24,4),'round',44)
            if k>1: c.ball(x,15.6-q,q*.95,col,0); [c.stem([(x,15.6),(x+w_*.7,15.2-q),(x+w_,15.6-q*1.7)],'d4eab4',None,.11,.04,0) for w_ in(-1.2,-.4,.5,1.2)]
        return c
    for x in(1.8,5.8,9.8,13.8):
        for lay in(0,1):
            x_=x+(lay-.5)*1.3; hh=H*r_.uniform(.8,1.08); q=c.stem([(x_,16.2),(x_+r_.uniform(-.7,.7),16-hh*.55),(x_+r_.uniform(-1,1),16-hh)],g[1],g[2],.2,.09); e=-28+32*lay
            if n=='flax': twigleaves(c,q,['6a9a4a','8ab45c'],1.7,.38,'lance',1,True,0,e)
            elif n=='strawberry':
                for a_ in(-1.1,-.4,.4,1.1): c.leaf(q[-1][0],q[-1][1]+1,2.6 if k else 1.7,1.9 if k else 1.2,a_,r_.choice(g),e,'jag')
            else: twigleaves(c,q,g,{'pea':1.7,'pepper':2.5}[n]*(.75 if k==0 else 1),{'pea':1.3,'pepper':1.4}[n],'round' if n=='pea' else 'oval',2,True,1,e)
            X,Y=q[-1]
            if n=='flax' and k==3: [c.leaf(X,Y,1.15,1.,a_*1.256,col,r_.randint(-14,16),'round',-20) for a_ in range(5)]; c.ell(X,Y,.25,.25,'f4e8a0')
            if n!='flax' and k==2:
                for m in(5,9): X,Y=q[min(m,len(q)-1)]; [c.leaf(X+.8,Y,.8,.7,a_*1.256,'f8f6ee',0,'round',0) for a_ in range(5)]; c.ell(X+.8,Y,.22,.22,'e8c840')
            if n!='flax' and k==3 and lay:
                for m,g_ in((4,-1),(8,1)):
                    X,Y=q[min(m,len(q)-1)]; X+=g_*1.2; Y+=.4
                    if n=='strawberry': c.leaf(X,Y+2.3,2.4,2.1,3.14-3.14,col,0,'heart',0); c.poly([(X-1,Y),(X+1,Y),(X+.75,Y+1.2),(X,Y+2.3),(X-.75,Y+1.2)],col,6); [c.ell(X+a_,Y+b_,.12,.16,'f8e08a') for a_,b_ in((-.4,.6),(.35,.5),(0,1.2))]; [c.leaf(X,Y+.1,1.,.5,a_,g[1],0,'lance',0) for a_ in(-1.9,-1,1,1.9)]
                    if n=='pepper': c.ball(X,Y+1.2,.85,col,50,1.35); c.stem([(X,Y+.1),(X-.2*g_,Y-.7)],g[1],None,.16,.12)
                    if n=='pea': c.stem([(X,Y),(X+.25*g_,Y+1.4),(X+.7*g_,Y+2.7)],col,None,.5,.24,24); [c.ball(X+(.05+b_*.17)*g_,Y+.5+b_*.65,.3,'a8e85a',20) for b_ in range(3)]
    return c
def crop_icon(n,col):
    c=C(seed=9)
    if n=='strawberry':
        for q,e,ox in((1,-34,0),(.88,0,-.2),(.6,26,-.7)): c.poly([(8+ox+(x-8)*q,9+(y-9)*q) for x,y in((2.6,6.6),(4.6,4.2),(8,3.8),(11.4,4.2),(13.4,6.6),(12.6,10),(10.4,13),(8,14.8),(5.6,13),(3.4,10))],col,e)
        for x,y in((5.4,7),(8.2,6.6),(11,7.2),(6.6,9.4),(9.6,9.6),(8,12),(4.6,9),(11.2,10)): c.ell(x,y+.12,.34,.46,col,-60); c.ell(x,y,.26,.38,'f8e08a')
        for a_ in(-1.9,-1.1,-.2,.7,1.4,2): c.leaf(8,4.6,4.2,1.7,a_*1.15,'4f9a3a',0,'lance')
        c.stem([(8,4.6),(8.4,1.4)],'5a8a3a',None,.3,.22); return c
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
    k=n+'_cluster'; block(k,f'{adj}á drúza'); tb(k,facet(350+i,col)); o=Obj()
    for a_,b_,r_ in(((8,-.5,8),(8.4,14.6,7.6),2.1),((6.2,-.5,7),(3.2,10.4,5.4),1.5),((10,-.5,9.4),(13.2,9.2,11),1.45),((7.4,-.5,10.4),(6,8,13.6),1.25),((9.6,-.5,6),(11.4,7.2,2.8),1.2),((5,-.5,10),(1.8,5,12),.9),((11.4,-.5,7),(14.6,4.6,6),.85),((8,-.5,5),(6.8,5.4,2),.8)): o.add('c',prism(a_,b_,r_,6,.24,a_[0]))
    obj(k,o,{'c':k})
    rot={'down':dict(x=180),'east':dict(x=90,y=90),'north':dict(x=90),'south':dict(x=90,y=180),'up':{},'west':dict(x=90,y=270)}
    state(k,{f'facing={d}':M(k,**r) for d,r in rot.items()}); icon(k,pitch=10); loot(k,alt(ent(k,cond=[SILK]),ent(n,[cnt(1,3),FORT]))); tag('block','minecraft:mineable/pickaxe',k)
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
f=cloth(400,canvas,stripe,((46,66),)); y_,x_=np.mgrid[0:128,0:128]; f.a[...,:3]*=(1-.35*smooth(1.6,.2,np.abs((x_%32)-16)))[...,None]*(1+.07*np.sin(x_/128*6.283*3+np.sin(y_/18)*1.4))[...,None]; tb('tent_canvas',f)
def panel(front):
    y,x=np.mgrid[0:128,0:192]; X,Y=x/4,y/4; base=np.concatenate([cloth(401,canvas).a[...,:3]]*2,1)[:,:192]; e=np.abs(X-23.5)-.5; al=np.where(Y>=e-.2,255.,0); c=base*(.9-.22*smooth(3,0,Y-e))[...,None]*(1+.06*np.sin(X*.8+np.sin(Y*.4)))[...,None]
    if front:
        w=np.where(Y>14,8.5,8.5-(14-Y)*.9)+.35*np.sin(Y*.9); d=np.abs(X-23.5)-w; al[d<0]=0; c=c*(1-.35*smooth(1.8,0,d))[...,None]; c=np.where(((d>=0)&(d<.55))[...,None],rgb(stripe)*.85,c)
    return T(c,al)
tb('tent_back',panel(False)); tb('tent_front',panel(True)); tb('tent_pole',grain(402,'8a6238') if 0 else T(grain(402,'8a6238')))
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
f=cloth(403,'3f6f4a'); y_=np.mgrid[0:128,0:128][0]; q=(y_%21.34)/21.34; f.a[...,:3]*=(.72+.42*np.sin(q*math.pi)**.6)[...,None]; tb('sleeping_bag',f); tb('sleeping_bag_in',cloth(404,'e6dcc4')); block('sleeping_bag','Spací pytel'); sb={'b':'sleeping_bag','i':'sleeping_bag_in'}
def bag(rows,cap): g=tube(rows,seg=14,sub=3,cap=cap,power=2.7); g.P[...,1]=np.maximum(g.P[...,1],.05); k=np.sin(np.arange(len(g.P))*1.5)*.0; return Grid(g.P)
o=Obj().grid('b',bag([(8,1.7,0,6.4,1.7),(8,1.7,5,6.2,1.75),(8,1.65,10,5.6,1.7),(8,1.5,14,4.6,1.4)],(None,.6))); obj('sleeping_bag_foot',o,sb)
o=Obj().grid('b',bag([(8,.6,.8,5.8,.6),(8,.6,8,6.4,.6)],(.8,None))).grid('i',ball((8,1.9,3.2),(4.8,1.4,2.3),14,9)).grid('b',bag([(8,1.8,6.6,6.5,1.7),(8,1.8,9,6.6,1.9),(8,1.7,12,6.5,1.75),(8,1.7,16,6.4,1.7)],(None,None))).grid('i',bag([(8,1.9,6.2,6.3,1.75),(8,1.95,7.8,6.75,2.02)],(None,None))); obj('sleeping_bag_head',o,sb)
state('sleeping_bag',{f'facing={f_},part={p}':M('sleeping_bag_'+p,y=r) for f_,r in(('north',0),('east',90),('south',180),('west',270)) for p in('foot','head')})
f=C(seed=404); f.blob(8,8.5,6,4.2,'3f6f4a',6,26)
for x in(5,10): f.line(x,4,x,13,'c8a868')
f.blob(3.4,8.5,1.8,3,'e6dcc4',5);f.outline(); ti('sleeping_bag',f); item_flat('sleeping_bag'); loot('sleeping_bag',ent('sleeping_bag',cond=[prop('sleeping_bag',part='head'),BOOM])); tag('block','minecraft:beds','sleeping_bag')
# ohniště
tb('fire_stone',T(ramp(.5*noise(410,5,5)+.5*noise(411,24,24,o=2),['55524e','75716a','8f8a80','a49e92'])*relief(noise(412,7,7,o=2),.6)[...,None])); tb('charred',bark(413,['4a3a30','352a24','1c1613'],'v')); cl=bark(414,['4a3a30','352a24','1c1613'],'v'); q=smooth(.62,.8,noise(415,7,5)); cl.a[...,:3]=cl.a[...,:3]*(1-q[...,None])+ramp(noise(416,14,14,o=2),['d83c08','ff8a1c','ffe27a'])*q[...,None]; tb('ember',cl); ah=noise(417,9,9); tb('ash',T(ramp(ah,['26221f','4a4642','75706a']))); al_=T(ramp(ah,['26221f','5a3a2a','d84a10','ffb040'])); tb('ash_hot',al_)
def rod(a,b,r_): a,b=np.array(a,float),np.array(b,float); return tube([(*a,r_,r_),(*((a+b)/2+np.array([0,.25,0])),r_*1.06,r_*1.02),(*b,r_*.9,r_*.9)],hint=(0,1,0) if abs((b-a)[1])<8 else (0,0,1),seg=8,sub=2,cap=(None,None))
for lit in(0,1):
    o=Obj()
    for k in range(10): a_=k/10*6.283+.2; q=2.05+.35*math.sin(k*2.7); o.grid('s',ball((8+math.cos(a_)*6.1,q*.55,8+math.sin(a_)*6.1),(q*.95,q*.8,q*.9),9,7,.22,k),((k%3)*.3,0,(k%3)*.3+.4,1))
    o.grid('a',lathe((8,.35,8),[(.01,.5),(3,.4),(5.4,0)],12,up=1))
    for k in range(5): a_=k*1.2566+.5; o.grid('l',rod((8+math.cos(a_)*5.6,.9,8+math.sin(a_)*5.6),(8+math.cos(a_+.35)*.7,5.6+.4*(k%2),8+math.sin(a_+.35)*.7),.95),(0,0,1,1))
    tx={'s':'fire_stone','a':'ash_hot' if lit else 'ash','l':'ember' if lit else 'charred'}
    if lit:
        tx['f']='minecraft:block/campfire_fire'
        for a_ in(.78,2.36,0): d_=np.array([math.cos(a_),0,math.sin(a_)])*6.4; nn=np.array([-d_[2],0,d_[0]])/6.4; q=[(np.array([8,1.4,8])+d_*x+np.array([0,y,0]),(x*.5+.5,1-y/15),nn) for x,y in((-1,15),(-1,0),(1,0),(1,15))]; o.add('f',[q,[(p,t,-n_) for p,t,n_ in q[::-1]]])
    obj('fire_pit'+('_lit' if lit else ''),o,tx)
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
pt=lambda a,b,r0,r1:Grid(tube([(8,a,8,r0,r0),(8,b,8,r1,r1)],hint=(0,0,1),seg=10,sub=1,cap=(None,None)).P[1:-1]); px_={'l':'pine_log','t':'pine_log_top','m':'bronze_block'}
o=Obj().grid('l',pt(0,16,2.5,2.4)).grid('t',lathe((8,16,8),[(.01,.25),(2.4,0)],10,up=1)).grid('m',pt(11.4,14.2,3.05,3.05)).grid('m',lathe((8,14.2,8),[(2.4,.2),(3.05,0)],10,up=1)).grid('m',lathe((8,11.4,8),[(3.05,0),(2.4,-.2)],10,up=-1)).grid('m',tube([(8,12.8,4.4,.5,.5),(8,12.8,11.6,.5,.5)],seg=6,sub=1,cap=(.5,.5))); obj('zipline_post',o,px_)
o=Obj().grid('l',pt(0,16,2.7,2.5)); [o.grid('l',rod((8+math.cos(a_)*6,.4,8+math.sin(a_)*6),(8+math.cos(a_)*1.6,6.4,8+math.sin(a_)*1.6),.9)) for a_ in(.3,1.87,3.44,5.01)]; obj('zipline_post_base',o,px_)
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
im_=render(ZOO['crayfish'].q,{'t':np.asarray(ZOO['crayfish'].im)},64,150,42,down=True); im_.save(A+'textures/item/crayfish_meat.png'); a_=np.asarray(im_).astype(float); a_[...,:3]=a_[...,:3].mean(-1,keepdims=True)*np.array([2.3,.75,.4])+8; Image.fromarray(np.clip(a_,0,255).astype(np.uint8)).save(A+'textures/item/cooked_crayfish.png')
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'stiny.py')).read())
open(A+'models/obj/vse.mtl','w').write(''.join(f'newmtl {m}\nmap_Kd #{m}\n' for m in sorted(MATS)))
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'shadery.py')).read())
for (k,n),v in TAGS.items():
    ns,p=n.split(':'); J(f'{ROOT}/data/{ns}/tags/{k}/{p}.json',{'values':sorted(set(v))})
J(A+'lang/en_us.json',LANG); J(A+'lang/cs_cz.json',LANG)
print(len(LANG),'textů')
