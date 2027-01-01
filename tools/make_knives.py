import json, zlib, os, glob, math, random
import numpy as np
from PIL import Image, ImageDraw
A='src/main/resources/assets/visualclient'
for f in glob.glob(A+'/items/*')+glob.glob(A+'/models/item/*')+glob.glob(A+'/textures/item/*'): os.remove(f)
S=12; X0,Y0,W,H=-2,-6,22,28          # pixels per model unit, drawing area

def curve(*pts,n=40):               # Bezier through control points
    out=[]
    for i in range(n+1):
        t=i/n; q=list(pts)
        while len(q)>1: q=[((1-t)*a[0]+t*b[0],(1-t)*a[1]+t*b[1]) for a,b in zip(q,q[1:])]
        out.append(q[0])
    return out
def P(pts): return [((x-X0)*S,(y-Y0)*S) for x,y in pts]
def blank(): return Image.new('L',(W*S,H*S),0)
def poly(m,pts,v=255): ImageDraw.Draw(m).polygon(P(pts),fill=v)
def disc(m,x,y,r,v=255): ImageDraw.Draw(m).ellipse(P([(x-r,y-r),(x+r,y+r)]),fill=v)

def rects(a):                       # merge filled pixels into rectangles
    a=a.copy(); out=[]
    ys,xs=np.nonzero(a)
    for y,x in zip(ys,xs):
        if not a[y,x]: continue
        w=1
        while x+w<a.shape[1] and a[y,x+w]: w+=1
        h=1
        while y+h<a.shape[0] and a[y+h,x:x+w].all(): h+=1
        a[y:y+h,x:x+w]=False
        out.append((float(x/S+X0),float(y/S+Y0),float((x+w)/S+X0),float((y+h)/S+Y0)))
    return out
def erode(a):
    o=a.copy()
    o[1:]&=a[:-1]; o[:-1]&=a[1:]; o[:,1:]&=a[:,:-1]; o[:,:-1]&=a[:,1:]
    return o

def box(r,t,tex,bounds):
    x1,y1,x2,y2=r; bx1,by1,bx2,by2=bounds
    u=lambda x:round(min(16,max(0,(x-bx1)/(bx2-bx1)*16)),3); v=lambda y:round(min(16,max(0,(by2-y)/(by2-by1)*16)),3)
    uv=[u(x1),v(y2),u(x2),v(y1)]
    return {"from":[x1,y1,round(8-t/2,3)],"to":[x2,y2,round(8+t/2,3)],
            "faces":{s:{"texture":"#"+tex,"uv":uv} for s in ("north","south","east","west","up","down")}}

def solid(mask,thick,edge,body):
    """Stack thinner-outside, thicker-inside layers so the cross-section is rounded."""
    a=np.array(mask)>127
    ys,xs=np.nonzero(a); bounds=(xs.min()/S+X0,ys.min()/S+Y0,xs.max()/S+X0,ys.max()/S+Y0)
    out=[]; cur=a
    for depth,scale,tex in ((0,0.14,edge),(2,0.38,edge),(2,0.6,edge),(2,0.8,body),(3,0.93,body),(4,1.0,body)):
        for _ in range(depth): cur=erode(cur)
        out+=[box(r,round(thick*scale,3),tex,bounds) for r in rects(cur)]
    return out
def flat(mask,thick,tex):
    a=np.array(mask)>127; ys,xs=np.nonzero(a); b=(xs.min()/S+X0,ys.min()/S+Y0,xs.max()/S+X0,ys.max()/S+Y0)
    return [box(r,thick,tex,b) for r in rects(a)]

parts={}
# ---- Karambit: claw blade with a needle tip; ring centre stays at (8, 1.7)
m=blank(); poly(m,curve((6.9,8.8),(6.6,15.4),(11.5,16.2),(16.4,10.4))+curve((16.4,10.4),(11.6,13.4),(9.2,12.4),(9.4,8.8)))
k=solid(m,0.8,'edge','skin')
g=blank(); poly(g,curve((6.8,9.2),(7.9,7.0),(6.3,5.4),(7.2,2.8))+curve((9.0,2.9),(10.2,4.2),(8.8,4.9),(9.4,5.9))+curve((9.4,5.9),(10.2,6.9),(9.0,7.4),(9.6,9.2)))
for y,r in ((4.3,0.55),(6.0,0.62),(7.7,0.55)): disc(g,8.15,y,r,0)
k+=solid(g,1.35,'grip','grip')
for y,r in ((4.3,0.55),(6.0,0.62),(7.7,0.55)):          # metal liners in the holes
    c=blank(); disc(c,8.15,y,r+0.2); disc(c,8.15,y,r,0); k+=flat(c,1.45,'trim')
c=blank(); disc(c,8,1.7,1.95); disc(c,8,1.7,1.15,0); k+=solid(c,1.1,'grip','grip')
c=blank(); poly(c,[(6.75,8.7),(9.55,8.7),(9.55,9.35),(6.75,9.35)]); k+=flat(c,1.45,'trim')
parts['karambit']=k
# ---- Butterfly: pins at x=7.3 and 8.7, y=8
m=blank(); poly(m,curve((6.9,7.5),(7.6,7.0),(8.4,7.0),(9.1,7.5))+curve((9.1,7.5),(9.5,9.4),(8.6,9.6),(9.35,10.8))
    +curve((9.35,10.8),(9.6,14.5),(9.1,17),(7.7,19.6))+curve((7.7,19.6),(7.9,17.4),(7.4,16.4),(6.65,15.2))
    +curve((6.65,15.2),(6.5,12.5),(6.65,11),(6.75,10.6))+curve((6.75,10.6),(7.4,9.6),(6.5,9.2),(6.9,7.5)))
for x in (7.3,8.7): disc(m,x,8,0.28,0)
b=solid(m,0.75,'edge','skin')
c=blank(); poly(c,curve((8.15,10.6),(7.7,11),(7.75,15),(8.05,15.8))+curve((8.05,15.8),(8.4,15),(8.45,11),(8.15,10.6))); b+=flat(c,0.8,'dark')
parts['bali_blade']=b
for n,sg in (('a',-1),('b',1)):
    g=blank(); poly(g,curve((7.35,8.1),(7.3,9.0),(8.7,9.0),(8.65,8.1))+curve((8.65,8.1),(8.45,4),(9.0,0),(8.65,-2.0))
        +curve((8.65,-2.0),(8.5,-3.0),(7.5,-3.0),(7.35,-2.0))+curve((7.35,-2.0),(7.0,0),(7.55,4),(7.35,8.1)))
    for y in (-0.3,1.9,4.1): 
        c=blank(); poly(c,curve((8,y),(8.6,y+0.2),(8.6,y+1.4),(8,y+1.6))+curve((8,y+1.6),(7.4,y+1.4),(7.4,y+0.2),(8,y)))
        g=Image.fromarray(np.where(np.array(c)>127,0,np.array(g)).astype(np.uint8))
    h=solid(g,1.15,'grip','grip')
    for y in (8,-1.6):
        c=blank(); disc(c,8,y,0.38); h+=flat(c,1.3,'trim')
    parts['bali_handle_'+n]=h
# ---- Dagger
m=blank(); poly(m,curve((6.9,8),(6.9,11),(5.9,14),(8,20.4))+curve((8,20.4),(10.1,14),(9.1,11),(9.1,8)))
k=solid(m,0.9,'edge','skin')
c=blank(); poly(c,[(7.85,9),(8.15,9),(8.02,17.5),(7.98,17.5)]); k+=flat(c,0.96,'edge')
g=blank(); poly(g,curve((7.2,7.5),(8.0,5.5),(6.7,3.5),(7.4,1.6))+curve((8.6,1.6),(9.3,3.5),(8.0,5.5),(8.8,7.5))); k+=solid(g,1.4,'grip','grip')
for y in (2.8,4.2,5.6):
    c=blank(); poly(c,[(7.35,y),(8.65,y+0.45),(8.65,y+0.75),(7.35,y+0.3)]); k+=flat(c,1.48,'trim')
c=blank(); poly(c,curve((4.9,8.9),(6.4,7.3),(7.2,7.2),(8,7.2))+curve((8,7.2),(8.8,7.2),(9.6,7.3),(11.1,8.9))
    +curve((11.1,8.9),(9.4,8.2),(6.6,8.2),(4.9,8.9))); k+=solid(c,1.6,'trim','trim')
c=blank(); poly(c,curve((7.2,1.8),(6.4,0.6),(8,-0.6),(8,-0.9))+curve((8,-0.9),(8,-0.6),(9.6,0.6),(8.8,1.8))); k+=solid(c,1.5,'trim','trim')
parts['dagger']=k

# ---- Finishes: swirled multi-colour textures
T=64
def noise(seed,n):
    r=random.Random(seed); im=Image.new('L',(n,n)); im.putdata([r.randrange(256) for _ in range(n*n)])
    return np.array(im.resize((T,T),Image.BICUBIC),float)/255
def paint(name,stops,seed=3,swirl=1.0,stars=0.0,lift=0.0,diag=0.65):
    yy,xx=np.mgrid[0:T,0:T]/(T-1)
    n1,n2,n3=noise(seed,5),noise(seed+1,9),noise(seed+2,17)
    t=(diag*(xx*0.6+(1-yy)*0.4)+swirl*(0.55*n1+0.3*n2+0.15*n3-0.5)*1.3+(1-diag)*n1)
    t=np.clip((t-t.min())/(t.max()-t.min()),0,1)
    pos=np.linspace(0,1,len(stops))
    rgb=np.stack([np.interp(t,pos,[s[c] for s in stops]) for c in range(3)],-1)
    sheen=np.exp(-((xx+yy*0.55-0.72)/0.07)**2)*0.35       # diagonal glint
    rgb=rgb+(255-rgb)*(sheen+lift)[...,None]
    r=np.random.RandomState(seed)
    rgb[r.rand(T,T)<stars]=(245,248,255)
    os.makedirs(A+'/textures/item',exist_ok=True)
    Image.fromarray(np.clip(rgb,0,255).astype(np.uint8)).convert('RGBA').save(f'{A}/textures/item/{name}.png')
# skin -> (blade colours, handle colours, trim colours, extra options)
WHITE=[(196,200,214),(240,242,248),(255,255,255),(222,226,238)]
BLACK=[(34,36,48),(96,102,124),(46,50,66),(132,138,162)]
SILVER=[(120,126,140),(220,224,232),(150,156,170)]
GOLDT=[(140,92,20),(255,226,130),(190,140,40)]
skins={
 'galaxy':([(8,6,34),(40,20,120),(120,40,200),(235,80,190),(60,120,255),(40,225,230),(20,14,70)],WHITE,SILVER,dict(stars=0.012,swirl=1.4,diag=0.35)),
 'fade':([(255,232,80),(255,150,50),(255,60,130),(180,50,220),(80,90,255),(60,200,255)],BLACK,GOLDT,dict(swirl=0.25,diag=0.9)),
 'crimson':([(18,0,4),(110,0,18),(235,20,30),(255,130,40),(150,0,20),(20,0,6)],BLACK,SILVER,dict(swirl=1.6,diag=0.3)),
 'emerald':([(2,34,30),(0,110,90),(20,200,120),(190,255,120),(0,170,170),(3,50,60)],BLACK,SILVER,dict(swirl=1.5,diag=0.4)),
 'gold':([(120,66,8),(224,150,30),(255,222,100),(255,250,200),(210,130,20),(255,205,70)],BLACK,GOLDT,dict(swirl=0.9,diag=0.5)),
 'steel':([(80,88,100),(200,206,216),(110,118,132),(245,248,252),(96,104,118),(190,196,208)],BLACK,SILVER,dict(swirl=2.2,diag=0.2))}
paint('dark',[(16,16,22),(44,46,58)],seed=9)
for s,(blade,grip,trim,o) in skins.items():
    paint(s+'_skin',blade,**o); paint(s+'_edge',blade,lift=0.42,**o)
    paint(s+'_grip',grip,seed=11,swirl=0.5); paint(s+'_trim',trim,seed=21,swirl=0.4)
for d in (A+'/models/item',A+'/items'): os.makedirs(d,exist_ok=True)
for n,els in parts.items():
    json.dump({"textures":{"particle":"#skin"},"elements":els},open(f'{A}/models/item/{n}.json','w'),separators=(',',':'))
    for s in skins:
        tex={k:f"visualclient:item/{s}_{k}" for k in ('skin','edge','grip','trim')}; tex['dark']='visualclient:item/dark'
        json.dump({"parent":f"visualclient:item/{n}","textures":tex},open(f'{A}/models/item/{n}_{s}.json','w'))
        json.dump({"model":{"type":"minecraft:model","model":f"visualclient:item/{n}_{s}"}},open(f'{A}/items/{n}_{s}.json','w'))
    print(n,len(els))
