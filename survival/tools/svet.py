# Tvorba světa: co, kde a jak často
W=ROOT+'/data/survival/'
for d in('worldgen','forge','loot_table/chests'): shutil.rmtree(W+d,ignore_errors=True)
def feat(n,o): J(W+f'worldgen/configured_feature/{n}.json',o)
def placed(n,pl,f=None): J(W+f'worldgen/placed_feature/{n}.json',{'feature':'survival:'+(f or n),'placement':pl})
def modifier(n,biomes,feats,step): J(W+f'forge/biome_modifier/{n}.json',{'type':'forge:add_features','biomes':biomes,'features':['survival:'+x for x in feats],'step':step})
OVER='#minecraft:is_overworld'
for n,step in(('water','lakes'),('rooms','surface_structures'),('caves','underground_decoration'),('forest','vegetal_decoration'),('finish','top_layer_modification')):
    feat(n,{'type':'survival:'+n,'config':{}}); placed(n,[]); modifier(n,OVER,[n],step)
for w in('willow','beech','maple','pine'): feat(w+'_tree',{'type':f'survival:{w}_tree','config':{}})
def ore_f(n,size,count,lo,hi,targets,shape='trapezoid',air=0.0,rare=None):
    feat('ore_'+n,{'type':'minecraft:ore','config':{'size':size,'discard_chance_on_air_exposure':air,'targets':[{'target':{'predicate_type':'minecraft:tag_match','tag':t},'state':{'Name':'survival:'+b}} for t,b in targets]}})
    placed('ore_'+n,[({'type':'minecraft:rarity_filter','chance':rare} if rare else {'type':'minecraft:count','count':count}),{'type':'minecraft:in_square'},{'type':'minecraft:height_range','height':{'type':'minecraft:'+shape,'min_inclusive':{'absolute':lo},'max_inclusive':{'absolute':hi}}},{'type':'minecraft:biome'}])
SR,DR='minecraft:stone_ore_replaceables','minecraft:deepslate_ore_replaceables'
ore_f('tin',9,9,-20,110,[(SR,'tin_ore'),(DR,'deepslate_tin_ore')]); ore_f('silver',7,5,-50,40,[(SR,'silver_ore'),(DR,'deepslate_silver_ore')]); ore_f('titanium',4,3,-80,-20,[(DR,'deepslate_titanium_ore')],air=.4)
for g in('ruby','sapphire','topaz'): ore_f(g,3,1,-90,0,[(DR,f'deepslate_{g}_ore')],air=.3)
ore_f('amber',5,2,55,90,[('minecraft:dirt','amber_ore')],'uniform')
modifier('ores',OVER,['ore_'+x for x in('tin','silver','titanium','ruby','sapphire','topaz','amber')],'underground_ores')
S_=lambda b,**p:{'Name':full(b),**({'Properties':p} if p else {})}
def prov(b): return {'type':'minecraft:simple_state_provider','state':S_(b)}
for g in('ruby','sapphire','topaz'):
    feat(g+'_geode',{'type':'minecraft:geode','config':{'blocks':{'filling_provider':prov('minecraft:air'),'inner_layer_provider':prov(g+'_crystal'),'alternate_inner_layer_provider':prov('minecraft:amethyst_block'),'middle_layer_provider':prov('minecraft:calcite'),'outer_layer_provider':prov('minecraft:smooth_basalt'),
      'inner_placements':[S_(g+'_cluster',facing='up',waterlogged='false')],'cannot_replace':'#minecraft:features_cannot_replace','invalid_blocks':'#minecraft:geode_invalid_blocks'},
      'layers':{'filling':1.7,'inner_layer':2.2,'middle_layer':3.2,'outer_layer':4.2},'crack':{'generate_crack_chance':.95,'base_crack_size':2.0,'crack_point_offset':2},'use_potential_placements_chance':.35,'use_alternate_layer0_chance':.083,'placements_require_layer0_alternate':False,
      'outer_wall_distance':{'type':'minecraft:uniform','min_inclusive':4,'max_inclusive':6},'distribution_points':{'type':'minecraft:uniform','min_inclusive':3,'max_inclusive':4},'point_offset':{'type':'minecraft:uniform','min_inclusive':1,'max_inclusive':2},'min_gen_offset':-16,'max_gen_offset':16,'noise_multiplier':.05,'invalid_blocks_threshold':1}})
    placed(g+'_geode',[{'type':'minecraft:rarity_filter','chance':90},{'type':'minecraft:in_square'},{'type':'minecraft:height_range','height':{'type':'minecraft:uniform','min_inclusive':{'above_bottom':6},'max_inclusive':{'absolute':24}}},{'type':'minecraft:biome'}])
modifier('geodes',OVER,[g+'_geode' for g in('ruby','sapphire','topaz')],'local_modifications')
for b in('tin_ore','silver_ore','amber_ore')+tuple('deepslate_'+x+'_ore' for x in('tin','silver','titanium','ruby','sapphire','topaz')): tag('block','forge:ores',b); tag('item','forge:ores',b)
# kořist v truhlách
def pool(a,b,*es): return {'rolls':uni(a,b),'entries':[dict(ent(i,[cnt(x,y)] if y>1 else []),weight=w) for i,w,x,y in es]}
def chest(n,*pools): J(W+f'loot_table/chests/{n}.json',{'type':'minecraft:chest','pools':list(pools)})
MAP=lambda ch:{'rolls':1,'entries':[ent('old_map')],'conditions':[{'condition':'minecraft:random_chance','chance':ch}]}
chest('camp',pool(4,7,('minecraft:coal',10,3,8),('cooked_venison',7,1,3),('minecraft:bread',8,1,3),('rope',6,1,2),('mushroom_skewer',5,1,2),('minecraft:torch',8,4,10),('hazelnut',6,3,7),('minecraft:string',5,2,5),('minecraft:stone_axe',2,1,1),('raspberry',5,2,6)),MAP(.25))
chest('cabin',pool(5,8,('minecraft:bread',8,1,4),('minecraft:iron_ingot',8,2,6),('fur',7,1,3),('strawberry_seeds',4,2,4),('flax_seeds',4,2,4),('cabbage_seeds',4,2,4),('pea_seeds',4,2,4),('pepper_seeds',4,2,4),('bronze_ingot',6,2,5),('minecraft:book',6,1,3),('minecraft:gold_nugget',6,3,9),('amber',4,1,3),('antler',3,1,1),('mushroom_soup',4,1,1),('minecraft:iron_axe',2,1,1)),MAP(.45))
chest('cellar',pool(6,9,('silver_ingot',9,2,6),('minecraft:gold_ingot',8,2,6),('minecraft:emerald',7,2,5),('ruby',3,1,2),('sapphire',3,1,2),('topaz',3,1,2),('minecraft:experience_bottle',7,3,8),('minecraft:golden_apple',3,1,1),('minecraft:diamond',4,1,2),('titanium_ingot',4,1,3),('minecraft:iron_sword',2,1,1),('minecraft:ender_pearl',5,1,3)),MAP(.8))
chest('crystal',pool(6,9,('ruby',8,1,4),('sapphire',8,1,4),('topaz',8,1,4),('minecraft:diamond',7,1,4),('titanium_ingot',7,2,5),('silver_ingot',7,3,7),('minecraft:amethyst_shard',6,4,10),('minecraft:golden_apple',4,1,2),('minecraft:experience_bottle',7,4,10)))
chest('zipline',{'rolls':1,'entries':[ent('pulley')]},pool(1,3,('rope',5,1,2),('minecraft:bread',5,1,2),('minecraft:torch',5,2,6)))
LANG.update({
'survival.diary.0.0':'Podzim. Chata je hotová a stojí pevně. Vlastníma rukama, trám po trámu. Kdyby mě viděl táta!','survival.diary.0.1':'V noci to pod podlahou duní. Nejdřív jsem myslel, že jezevec. Ale jezevec nenosí lucernu.','survival.diary.0.2':'Našel jsem starou štolu a schoval ji pod koberec. Kdo tohle čteš: žebřík je pevný, já ho dělal. Zeď vzadu ne, tu dělal bratranec.',
'survival.diary.1.0':'Recept na dobré ráno: hrst borůvek, dva hřiby a hlavně nejíst tu červenou s puntíky. Soused ji snědl a dva dny mluvil s plotem.','survival.diary.1.1':'V jeskyních roste houba, co svítí. Když ji sníš, vidíš ve tmě jako kočka. Modrá zase dává sílu do rukou.','survival.diary.1.2':'Jdu hledat horký pramen u hor. Prý zahojí i zlomené srdce. Na rýmu ale nezabírá, to už vím.',
'survival.diary.2.0':'Dnešní počty: srnčí stopy 14, divočáci 6, medvěd 1. Ten medvěd počítal mě.','survival.diary.2.1':'Kdo se skrčí a jde pomalu, tomu jelen neuteče. Kdo dupe, ten uvidí jen bílý ocásek.','survival.diary.2.2':'Medvědice s malým není k mazlení. Opakuji: NENÍ k mazlení. Píšu levou rukou.',
'survival.diary.3.0':'Mapa ukazuje jeskyni plnou krystalů. Jdeme tam tři a poklad si rozdělíme na třetiny.','survival.diary.3.1':'Jdeme tam dva. Poklad si rozdělíme na půl.','survival.diary.3.2':'Krystaly zpívají, když do nich ťukneš. Je to nejhezčí zvuk na světě. Mapu nechávám v chatě, ať ho slyší i někdo další.'})
for n,o in SPAWNS: J(W+f'forge/biome_modifier/spawns_{n}.json',o)

tag('entity_type','minecraft:can_breathe_under_water','crayfish','salamander','beaver')
