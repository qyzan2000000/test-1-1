# Builds the anti-aliased shapes, icons and font definitions for the menu and HUD. Run from the project root.
import json, math, os, shutil
import numpy as np
from PIL import Image, ImageDraw
A='src/main/resources/assets/visualclient'
G=A+'/textures/gui'
shutil.rmtree(G,ignore_errors=True); os.makedirs(G)
def white(alpha,name,blur=False):
    im=Image.new('RGBA',(alpha.shape[1],alpha.shape[0]),(255,255,255,0))
    im.putalpha(Image.fromarray(np.clip(alpha*255+0.5,0,255).astype(np.uint8)))
    im.save(f'{G}/{name}.png',optimize=True)
    if blur: json.dump({"texture":{"blur":True,"clamp":True}},open(f'{G}/{name}.png.mcmeta','w'))
# one disc per corner radius, so corners are drawn 1:1 with screen pixels
for r in range(1,97):
    p=(np.arange(2*r*4)+0.5)/4-r
    inside=(p[None,:]**2+p[:,None]**2<=r*r).astype(float)
    white(inside.reshape(2*r,4,2*r,4).mean((1,3)),f'c{r}')
# soft drop shadow, used as a nine-slice with 24px corners
p=np.arange(64)+0.5
d=np.maximum(np.abs(p-32)-8,0)
dist=np.hypot(d[None,:],d[:,None])
white(np.clip(1-dist/24,0,1)**2,'shadow',True)
# vignette: clear in the middle, solid at the very edge
p=(np.arange(256)+0.5)/256
edge=np.minimum(p,1-p)
x=np.clip(1-edge/0.2,0,1)**2; y=np.clip(1-edge/0.25,0,1)**2
white(1-(1-x[None,:])*(1-y[:,None]),'vignette',True)
# category icons, drawn large and shrunk to each exact size
def icon(name,draw):
    big=Image.new('L',(480,480),0); draw(ImageDraw.Draw(big))
    for s in range(1,9):
        white(np.array(big.resize((10*s,10*s),Image.LANCZOS))/255.0,f'icon_{name}_{s}')
def box(d,x,y,w,h,r=50): d.rounded_rectangle([x,y,x+w,y+h],r,fill=255)
def hud(d):
    box(d,20,20,200,200); box(d,260,20,200,130); box(d,20,260,200,200); box(d,260,190,200,270)
def visuals(d):
    d.polygon([(240+math.cos(a)*230,240+math.sin(a)*(150 if math.sin(a)>0 else 150)) for a in np.linspace(0,2*math.pi,80)],fill=255)
    d.ellipse([140,140,340,340],fill=0); d.ellipse([190,190,290,290],fill=255)
def star(d,cx,cy,r):
    d.polygon([(cx+math.cos(i*math.pi/4)*(r if i%2==0 else r*0.28),cy+math.sin(i*math.pi/4)*(r if i%2==0 else r*0.28)) for i in range(8)],fill=255)
def effects(d): star(d,190,270,200); star(d,380,100,100)
def world(d):
    d.ellipse([30,30,450,450],outline=255,width=50)
    d.ellipse([150,30,330,450],outline=255,width=40); d.line([40,240,440,240],fill=255,width=40)
def knife(d):
    d.polygon([(440,30),(455,190),(250,345),(160,255)],fill=255)
    d.line([(110,245),(265,400)],fill=255,width=55)
    d.line([(150,335),(55,430)],fill=255,width=85)
def client(d):
    for i in range(8):
        a=i*math.pi/4; d.line([240,240,240+math.cos(a)*215,240+math.sin(a)*215],fill=255,width=80)
    d.ellipse([90,90,390,390],fill=255); d.ellipse([170,170,310,310],fill=0)
for n,f in (('hud',hud),('visuals',visuals),('effects',effects),('world',world),('knife',knife),('client',client)): icon(n,f)
# fonts: one definition per size and screen density, so text is never resampled
F=A+'/font'
for f in os.listdir(F):
    if f.endswith('.json'): os.remove(f'{F}/{f}')
for style,file,size in (('ui','medium',8.5),('small','medium',7.0),('title','semibold',11.0)):
    for half in range(2,17):
        json.dump({"providers":[{"type":"ttf","file":f"visualclient:{file}.ttf","size":size,"oversample":half/2,"shift":[0,0]},
            {"type":"reference","id":"minecraft:default"}]},open(f'{F}/{style}_{half}.json','w'))
