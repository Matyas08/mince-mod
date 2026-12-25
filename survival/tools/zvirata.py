# Zvířata: modely (kvádry s automaticky rozloženou texturou), srst, kořist, výskyt
shutil.rmtree(A+'critters',ignore_errors=True); shutil.rmtree(A+'textures/entity',ignore_errors=True); shutil.rmtree(D+'loot_table/entities',ignore_errors=True)
class Zoo:
    def __init__(s,name,cs,w=64,hh=64):
        s.n=name;s.cv=C(w,hh,seed=sum(map(ord,name)));s.parts={};s.u=s.v=s.row=0;s.w=w;s.h=hh;LANG['entity.survival.'+name]=cs;LANG[f'item.survival.{name}_spawn_egg']='Vejce: '+cs[0].lower()+cs[1:]
        J(A+f'models/item/{name}_spawn_egg.json',{'parent':'minecraft:item/template_spawn_egg'})
    def part(s,n,pivot,parent='',rot=(0,0,0)): s.parts[n]={'parent':parent,'pivot':list(pivot),'rot':list(rot),'boxes':[]};s.cur=n;return s
    def box(s,o,d,paint,inf=0,noise=7,mirror=False):
        w,hh,dd=d;W=2*(w+dd);H=hh+dd
        if s.u+W>s.w: s.u=0;s.v+=s.row;s.row=0
        assert s.v+H<=s.h,(s.n,'textura je malá',s.v+H); u,v=s.u,s.v;s.u+=W;s.row=max(s.row,H)
        s.parts[s.cur]['boxes'].append([u,v,*o,*d,inf,int(mirror)])
        f=paint if callable(paint) else (lambda *a:paint)
        for side,x0,y0,ww,h2,e in(('t',u+dd,v,w,dd,10),('d',u+dd+w,v,w,dd,-20),('r',u,v+dd,dd,hh,-4),('f',u+dd,v+dd,w,hh,0),('l',u+dd+w,v+dd,dd,hh,-4),('b',u+2*dd+w,v+dd,w,hh,-8)):
            for x in range(ww):
                for y in range(h2):
                    c=f(side,x,y,ww,h2)
                    if c is None: continue
                    k=0
                    if isinstance(c,tuple) and len(c)==2: c,k=c
                    s.cv.p(x0+x,y0+y,c,k+e+s.cv.r.randint(-noise,noise))
        return s
    def legs(s,x,zf,zb,y,d,paint,shin=None):
        for i,(sx,z) in enumerate(((-x,zf),(x,zf),(-x,zb),(x,zb))): s.part(f'leg{i}',(sx,y,z)).box((-d[0]/2,0,-d[2]/2),d,paint)
        return s
    def save(s): J(A+f'critters/{s.n}.json',{'size':[s.w,s.h],'parts':s.parts}); s.cv.save(A+f'textures/entity/{s.n}.png')
BLK='15110d'
def coat(top,belly,dark=None,spots=None):
    """Srst: tmavší hřbet, světlé břicho, volitelné skvrny."""
    def f(s,x,y,w,hh):
        if s=='d': return belly
        if s=='t': return (dark or top) if abs(x-(w-1)/2)<w*.22 else top
        if y>=hh-max(1,hh//4): return mix(top,belly,.75)
        if spots and (x*5+y*3)%11==0: return spots
        return mix(dark or top,top,min(1,y/2))
    return f
def face(base,eye=(1,2),ey=2,nose=None,mask=None,ec=BLK):
    def f(s,x,y,w,hh):
        if mask:
            c=mask(s,x,y,w,hh)
            if c: return c
        if s in'rl':
            q=x if s=='l' else w-1-x   # vzdálenost od čumáku
            if y==ey and q==1: return ec,0
            if y==ey-1 and q==1: return base,26
        if nose and s=='f' and y>=hh-2 and abs(x-(w-1)/2)<1.2: return nose
        return base
    return f
hoof=lambda c,h_:lambda s,x,y,w,hh:'2a2019' if y>=hh-2 or s=='d' else c
# jelen
z=Zoo('deer','Jelen',128,64); br='9a6a3e'
z.part('body',(0,9,0)).box((-4,-5,-9),(8,9,18),coat(br,'d8c0a0','7a5230','b8905c'))
z.part('neck',(0,6,-8),'',(.55,0,0)).box((-2.5,-10,-2.5),(5,11,5),coat(br,'d8c0a0','845a34'))
z.part('head',(0,-9,0),'neck',(-.55,0,0)).box((-2.5,-4,-4),(5,5,6),face(br,ey=1)).box((-1.5,-2,-8),(3,3,4),lambda s,x,y,w,hh:'2a1d16' if s=='f' and y==0 else 'c8a888' if y==2 else br)
for i,sx in((0,-1),(1,1)): z.part(f'ear{i}',(sx*2.5,-3,1),'head',(0,0,sx*.9)).box((-1,-4,-.5),(2,4,1),lambda s,x,y,w,hh:'e0c4a8' if s=='f' else br)
z.part('antlers',(0,-4,0),'head')
an='d9c6a0'
for sx in(-1,1):
    z.box((sx*2-.5,-7,0),(1,7,1),an,noise=10).box((sx*4-.5 if sx>0 else -5.5+1,-8,0),(1,5,1),an).box((min(sx*2,sx*5),-4,0) if sx>0 else (-5,-4,0),(3,1,1),an).box((sx*2-.5,-6,-4),(1,1,4),an).box((sx*4-.5 if sx>0 else -4.5,-9,-3),(1,1,3),an).box((sx*2-.5,-9,1),(1,2,1),an)
z.legs(2.4,-6.5,6.5,12,(2,12,2),hoof(br,2)); z.part('tail',(0,5,9),'',(.5,0,0)).box((-1,0,-1),(2,4,1.0 and 1),lambda s,x,y,w,hh:'f4efe4' if s in'bd' or y>1 else br); z.save()
# medvěd
z=Zoo('bear','Medvěd',128,64); br='5a3d28'
z.part('body',(0,10,0)).box((-7,-7,-10),(14,13,20),coat(br,'4a3020','68482f'))
z.part('head',(0,8,-10)).box((-4,-5,-7),(8,8,7),face(br,ey=3)).box((-2,-1,-11),(4,4,4),lambda s,x,y,w,hh:'17110d' if s=='f' and y==0 or s=='t' and y>2 else 'a5815a')
for i,sx in((0,-1),(1,1)): z.part(f'ear{i}',(sx*3.5,-4.5,-2),'head').box((-1.5,-2.5,-.5),(3,3,1),lambda s,x,y,w,hh:'8a6242' if s=='f' and x==1 and y>0 else br)
z.legs(4.4,-7,7.5,14,(5,10,5),lambda s,x,y,w,hh:'2a1c12' if y>=hh-1 or s=='d' else br); z.part('tail',(0,6,10)).box((-1.5,-1,0),(3,3,2),br); z.save()
# veverka
z=Zoo('squirrel','Veverka',32,32); br='b5562a'
z.part('body',(0,21,0)).box((-1.5,-2.5,-3),(3,3,6),coat(br,'f0e4d0'))
z.part('head',(0,19,-3)).box((-1.5,-2,-3),(3,3,3),face(br,ey=1,nose='4a2a1a'))
for i,sx in((0,-1),(1,1)): z.part(f'ear{i}',(sx*1,-2,-1),'head').box((-.5,-2,-.5),(1,2,1),'8a3a1a')
z.legs(1,-2,2,22,(1,2,1),br); z.part('tail',(0,19.5,3),'',(.5,0,0)).box((-1.5,-6,0),(3,7,2),lambda s,x,y,w,hh:mix('d87a42',br,y/7)); z.part('tail2',(0,-6,1),'tail',(.8,0,0)).box((-1.5,-3,0),(3,3,2),'d87a42'); z.save()
# divočák
z=Zoo('boar','Divoké prase',128,64); br='4a3a30'
z.part('body',(0,12,0)).box((-5,-6,-8),(10,10,16),coat(br,'5a463a','2f241d')).box((-1,-8,-8),(2,2,13),lambda s,x,y,w,hh:None if s in'rl' and (x+y)%3==0 and y==0 else '241a14')
z.part('head',(0,12,-8),'',(.15,0,0)).box((-4,-4,-7),(8,8,7),face(br,ey=3)).box((-2,0,-11),(4,4,4),lambda s,x,y,w,hh:('8a6a60' if y in(1,2) and x in(0,3) else 'b08a7c') if s=='f' else br)
for i,sx in((0,-1),(1,1)): z.part(f'ear{i}',(sx*3.5,-3.5,-3),'head',(0,0,sx*.5)).box((-1,-3,-.5),(2,3,1),br)
for sx in(-1,1): z.part('tusk'+str(sx),(sx*2.4,3,-10),'head').box((-.5,-3,-.5),(1,3,1),'f0e8d0')
z.legs(3,-5,5,16,(3,8,3),hoof(br,2)); z.part('tail',(0,8,8),'',(.3,0,0)).box((-.5,0,0),(1,5,1),br); z.save()
# bobr
z=Zoo('beaver','Bobr'); br='6a4528'
z.part('body',(0,18,0)).box((-4,-4,-5),(8,7,11),coat(br,'8a6242','553620'))
z.part('head',(0,16,-5)).box((-3,-3,-5),(6,5,5),face(br,ey=1,nose='1a120d')).box((-1,2,-5),(2,2,1),lambda s,x,y,w,hh:('f0a840',-12*x))
for i,sx in((0,-1),(1,1)): z.part(f'ear{i}',(sx*2.5,-3,-1),'head').box((-.5,-1,-.5),(1,1,1),'4a2f1c')
z.legs(2.6,-3,4,21,(2,3,2),'3a281c'); z.part('tail',(0,19,6),'',(-.1,0,0)).box((-3,-.5,0),(6,1,9),lambda s,x,y,w,hh:('3a2f2a',-14 if (x+y)%3==0 else 4)); z.save()
# ježek
z=Zoo('hedgehog','Ježek',32,32); sp='6a5440'
spike=lambda s,x,y,w,hh:('d8c4a0' if (x*3+y*5)%7==0 else '3a2c20' if (x+y*2)%3==0 else sp)
z.part('body',(0,21,0)).box((-2.5,-3,-3),(5,4,6),lambda s,x,y,w,hh:'c8a888' if s=='d' else spike(s,x,y,w,hh),noise=10)
z.part('head',(0,21.5,-3)).box((-1.5,-1.5,-2),(3,3,2),face('c8a888',ey=1)).box((-.5,0,-4),(1,1,2),lambda s,x,y,w,hh:'17100c' if s=='f' else 'b8977a')
z.legs(1.4,-2,2,22.6,(1,1.0 and 1,1),'8a6a50'); z.save()
# jezevec
z=Zoo('badger','Jezevec'); br='77756f'
z.part('body',(0,18,0)).box((-4,-4,-6),(8,7,13),lambda s,x,y,w,hh:'22201e' if s=='d' or s!='t' and y>=hh-2 else br)
stripe_=lambda s,x,y,w,hh:'201c1a' if s in'tf' and x in(1,4) or s in'rl' and y in(1,) else None
z.part('head',(0,17,-6)).box((-3,-3,-5),(6,5,5),face('f0ece2',ey=1,mask=stripe_,ec='000000')).box((-1.5,0,-8),(3,2,3),lambda s,x,y,w,hh:'17120f' if s=='f' and y==0 else 'f0ece2')
for i,sx in((0,-1),(1,1)): z.part(f'ear{i}',(sx*2.5,-3,-1),'head').box((-1,-1,-.5),(2,1,1),lambda s,x,y,w,hh:'f0ece2' if s=='t' else '201c1a')
z.legs(2.7,-4,5,20,(2,4,2),'201c1a'); z.part('tail',(0,16,7),'',(.6,0,0)).box((-1,0,0),(2,4,2),'9a978e'); z.save()
# sova
z=Zoo('owl','Sova'); br='8a6a48'
barred=lambda s,x,y,w,hh:('e6d6b8' if (y*2+x)%5 else '6a4c30') if s in'fd' else ('5a4028' if (x+y)%3==0 else br)
z.part('body',(0,18,0)).box((-3,-4,-2.5),(6,8,5),barred)
disk=lambda s,x,y,w,hh:None
def owlface(s,x,y,w,hh):
    if s=='f':
        if y in(2,3) and x in(1,2,5,6): return ('17110a',0) if (x in(2,5) and y==2) else ('f7b52c',10)
        if 1<=y<=5 and 0<x<7: return 'efe2c8'
        return '6a4c30'
    return '5a4028' if (x*3+y)%4==0 else br
z.part('head',(0,14,0)).box((-4,-6,-3),(8,6,6),owlface).box((-.5,-3,-4),(1,2,1),'d8a030')
for i,sx in((0,-1),(1,1)): z.part(f'ear{i}',(sx*3,-6,-1),'head',(0,0,sx*.3)).box((-.5,-2,-.5),(1,2,1),'5a4028')
for i,sx in((0,-1),(1,1)): z.part(f'wing{i}',(sx*3,14.5,0)).box((-.5 if sx>0 else -.5,0,-2.5),(1,7,5),lambda s,x,y,w,hh:'4a3420' if y>4 or (x+y)%3==0 else '765636')
for i,sx in((0,-1),(1,1)): z.part(f'leg{i}',(sx*1.5,22,0)).box((-1,0,-2),(2,2,3),lambda s,x,y,w,hh:'d8a030' if y==1 else 'e6d6b8')
z.part('tail',(0,21,2.5),'',(.5,0,0)).box((-2,0,-1),(4,4,1),'5a4028'); z.save()
# kachna
z=Zoo('duck','Divoká kachna',32,32)
z.part('body',(0,20,0)).box((-2.5,-2,-4),(5,4,8),lambda s,x,y,w,hh:'d8d0c0' if s=='d' or y==3 else 'a09484' if (x+y)%3 else '8a7e6e')
z.part('neck',(0,19.5,-3.5)).box((-1,-4,-1),(2,4,2),lambda s,x,y,w,hh:'f4f4ee' if y==3 else '1f6a44'); z.part('head',(0,-3.5,0),'neck').box((-1.5,-3,-2),(3,3,3),face('1f7a4c',ey=1)).box((-1,-1.5,-4),(2,1,2),'e8a838')
for i,sx in((0,-1),(1,1)): z.part(f'wing{i}',(sx*2.5,18.5,-1)).box((-.5,0,-2),(1,3,6),lambda s,x,y,w,hh:'3a5ac8' if s in'rl' and y==2 and 2<x<5 else '7a6e60')
for i,sx in((0,-1),(1,1)): z.part(f'leg{i}',(sx*1.3,22,0)).box((-1,0,-2),(2,2,2),lambda s,x,y,w,hh:'e88a28' if y==1 or s in'td' else ('e88a28',-20))
z.part('tail',(0,19,4),'',(.4,0,0)).box((-1.5,-1,0),(3,1,2),'2a2420'); z.save()
# volavka
z=Zoo('heron','Volavka'); g='8f9dab'
z.part('body',(0,11,0),'',(-.25,0,0)).box((-2.5,-3,-4),(5,5,10),lambda s,x,y,w,hh:'e8ecee' if s=='d' else g)
z.part('neck',(0,9,-3.5),'',(.25,0,0)).box((-1,-9,-1),(2,10,2),lambda s,x,y,w,hh:'2a2f36' if s=='f' and y%2 else 'e4e8ea'); z.part('head',(0,-9,0),'neck',(-.25,0,0)).box((-1.5,-2.5,-2),(3,3,4),face('f0f2f2',ey=1,mask=lambda s,x,y,w,hh:'20242a' if s in'rlb' and y==0 else None)).box((-.5,-1,-8),(1,1,6),'e0a83a').box((-.5,-2.5,2),(1,1,4),'20242a')
for i,sx in((0,-1),(1,1)): z.part(f'wing{i}',(sx*2.5,9.5,-2)).box((-.5,0,-1),(1,4,9),lambda s,x,y,w,hh:'3a4350' if y==3 or x>6 else g)
for i,sx in((0,-1),(1,1)): z.part(f'leg{i}',(sx*1.2,13,1)).box((-.5,0,-.5),(1,11,1),'c8a050').box((-1,10.9,-2),(2,0.1 and 1,2),'c8a050')
z.part('tail',(0,12,6)).box((-1.5,-1,0),(3,2,3),'6f7d8c'); z.save()
# mlok
z=Zoo('salamander','Mlok',32,32); sk=lambda s,x,y,w,hh:'f2c21c' if (x*5+y*7+w)%6<2 and s!='d' else '1c1a1c'
z.part('body',(0,22,0)).box((-1.5,-1,-3.5),(3,2,7),sk); z.part('head',(0,22,-3.5)).box((-1.5,-1.2,-3),(3,2,3),lambda s,x,y,w,hh:'000000' if s in'rl' and y==0 and x==1 else 'f2c21c' if s=='t' and x!=1 else '1c1a1c')
for i,(sx,zz) in enumerate(((-1.5,-2.5),(1.5,-2.5),(-1.5,2.5),(1.5,2.5))): z.part(f'leg{i}',(sx,22.5,zz)).box((-1.5 if sx<0 else -.5,.5,-.5),(2,1,1),'2a2628')
z.part('tail',(0,22,3.5)).box((-1,-.8,0),(2,2,4),sk); z.part('tail2',(0,0,4),'tail').box((-.5,-.6,0),(1,1,4),sk); z.save()
# rak
z=Zoo('crayfish','Rak',32,32); r_='7a4a30'
z.part('body',(0,22.5,0)).box((-1.5,-1.5,-3),(3,2,5),lambda s,x,y,w,hh:(r_,-14 if y%2 and s=='t' else 4)); z.part('tail',(0,22.3,2)).box((-1,-1,0),(2,1,3),lambda s,x,y,w,hh:(r_,-18*(y%2))); z.part('tail2',(0,0,3),'tail').box((-1.5,-1,0),(3,1,2),'8a5a3c')
z.part('head',(0,21.5,-3)).box((-1,-.5,-1),(2,1,1),lambda s,x,y,w,hh:'000000' if s=='f' else r_).box((-1.4,-.5,-5),(1,0+1,4),'9a6a48',-.35).box((.4,-.5,-5),(1,1,4),'9a6a48',-.35)
for i,sx in((0,-1),(1,1)): z.part(f'claw{i}',(sx*1.5,22.5,-2.5),'',(0,-sx*.4,0)).box((-.5,-.5,-3),(1,1,3),r_).box((-1,-.8,-6),(2,1,3),lambda s,x,y,w,hh:('9a5a38',10 if y%2 else -6))
for i,(sx,zz) in enumerate(((-1.5,-1),(1.5,-1),(-1.5,1),(1.5,1))): z.part(f'leg{i}',(sx,22.8,zz),'',(0,0,sx*.35)).box((-2 if sx<0 else 0,0,-.5),(2,1,1),'5a3622')
z.save()
# vážka
z=Zoo('dragonfly','Vážka',32,32)
z.part('body',(0,21,0)).box((-1,-1,-1.5),(2,2,3),'2f9ab8'); z.part('head',(0,-.3,-1.5),'body').box((-1,-1,-1.5),(2,2,1.5 and 1),'8a2a4a'); z.part('tail',(0,0,1.5),'body').box((-.5,-.5,0),(1,1,6),lambda s,x,y,w,hh:'1a4a6a' if y%2 and s in'td' else '48c8e0')
wing=lambda s,x,y,w,hh:'d8f4fa' if (x*3+y*2)%5 else '8ac0d0'
for i,(sx,zz) in enumerate(((-1,-.8),(1,-.8),(-1,.8),(1,.8))): z.part(f'wing{i}',(sx*.8,-1,zz),'body').box((-6 if sx<0 else 0,0,-1),(6,0+1,2),wing,-.4)
z.save()
# rys
z=Zoo('lynx','Rys'); br='c09a6a'
z.part('body',(0,14,0)).box((-3,-4,-7),(6,7,14),coat(br,'f0e4cc','a57e50','5a4028'))
z.part('head',(0,11,-7)).box((-3,-3,-5),(6,6,5),face(br,ey=2,ec='c8d040')).box((-1.5,0,-7),(3,3,2),lambda s,x,y,w,hh:'c87a6a' if s=='f' and y==0 and x==1 else 'f4ecdc').box((-4,0,-2),(1,4,2),'f0e4cc').box((3,0,-2),(1,4,2),'f0e4cc')
for i,sx in((0,-1),(1,1)): z.part(f'ear{i}',(sx*2,-3,-2),'head').box((-1,-2,-.5),(2,2,1),br).box((-.5,-4,-.5),(1,2,1),'17110d')
z.legs(1.8,-5,5,16,(2.0 and 2,8,2),lambda s,x,y,w,hh:'f0e4cc' if y>5 else ('5a4028' if (x+y*3)%7==0 else br)); z.part('tail',(0,11,7),'',(.6,0,0)).box((-1,0,-1),(2,4,2),lambda s,x,y,w,hh:'17110d' if y>2 or s=='d' else br); z.save()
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
