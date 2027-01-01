import json, zlib, struct, os, glob, math
from PIL import Image, ImageDraw
A='src/main/resources/assets/visualclient'
for f in glob.glob(A+'/items/*')+glob.glob(A+'/models/item/*')+glob.glob(A+'/textures/item/*'): os.remove(f)
S=4; X0,Y0,W,H=-4,-8,24,32          # pixels per unit, canvas in model units
def P(pts): return [((x-X0)*S,(y-Y0)*S) for x,y in pts]
def canvas():
    m=Image.new('1',(W*S,H*S),0); return m,ImageDraw.Draw(m)
def disc(d,x,y,r,v): d.ellipse(P([(x-r,y-r),(x+r,y+r)]),fill=v)
def rects(mask):
    px=mask.load(); used=set(); out=[]
    for y in range(H*S):
        for x in range(W*S):
            if not px[x,y] or (x,y) in used: continue
            w=1
            while x+w<W*S and px[x+w,y] and (x+w,y) not in used: w+=1
            h=1
            while y+h<H*S and all(px[i,y+h] and (i,y+h) not in used for i in range(x,x+w)): h+=1
            used.update((i,j) for i in range(x,x+w) for j in range(y,y+h))
            out.append((x/S+X0,y/S+Y0,(x+w)/S+X0,(y+h)/S+Y0))
    return out
def erode(m):
    a=m.load(); o=m.copy(); b=o.load()
    for y in range(1,H*S-1):
        for x in range(1,W*S-1):
            if a[x,y] and not (a[x-1,y] and a[x+1,y] and a[x,y-1] and a[x,y+1]): b[x,y]=0
    return o
def box(r,t,tex):
    x1,y1,x2,y2=r
    u=lambda x:round(min(16,max(0,(x-2)/12*16)),3); v=lambda y:round(min(16,max(0,(19-y)/22*16)),3)
    uv=[u(x1),v(y2),u(x2),v(y1)]
    return {"from":[x1,y1,8-t/2],"to":[x2,y2,8+t/2],"faces":{s:{"texture":"#"+tex,"uv":uv} for s in ("north","south","east","west","up","down")}}
def layers(mask,thick,thin,tex,edge):
    e=erode(erode(mask))
    return [box(r,thin,edge) for r in rects(mask)]+[box(r,thick,tex) for r in rects(e)]

parts={}
# Butterfly blade: pins at x=7.3 and 8.7, y=8
m,d=canvas()
d.polygon(P([(6.8,7.4),(9.2,7.4),(9.3,9.4),(8.9,10),(9.25,10.6),(9.25,14.6),(8.9,16.4),(8.0,18.2),(7.6,16.2),(6.75,14.8),(6.75,10.6),(7.1,10),(6.7,9.4)]),fill=1)
disc(d,7.3,8,0.3,0); disc(d,8.7,8,0.3,0)
fm,fd=canvas(); fd.line(P([(8,10.6),(8,14.6)]),fill=1,width=2)
parts['bali_blade']=layers(m,0.55,0.18,'skin','edge')+[box(r,0.62,'dark') for r in rects(fm)]
# Handles: pin at (8, 8), hanging down to y=-2.4
for n in 'ab':
    m,d=canvas()
    d.rounded_rectangle(P([(7.35,-2.4),(8.65,8.5)]),radius=2.4,fill=1)
    for y in (0.2,2.4,4.6): d.rounded_rectangle(P([(7.75,y),(8.25,y+1.4)]),radius=1,fill=0)
    pm,pd=canvas()
    for y in (8,-1.4): disc(pd,8,y,0.35,1)
    parts['bali_handle_'+n]=layers(m,0.95,0.7,'grip','dark')+[box(r,1.1,'edge') for r in rects(pm)]
# Karambit: claw blade, handle with three finger holes, ring. Ring centre stays at (8, 1.7)
m,d=canvas()
d.polygon(P([(6.9,8.8),(9.4,8.8),(10.6,10.4),(12.4,11.6),(15.2,11.4),(14.2,13.2),(12.2,14.4),(10.2,14.2),(8.4,12.8),(7.3,11)]),fill=1)
k=layers(m,0.55,0.18,'skin','edge')
g,gd=canvas(); gd.polygon(P([(6.9,3.0),(9.1,3.0),(9.7,4.8),(9.2,6.2),(9.6,7.4),(9.4,9.2),(6.9,9.2),(7.3,7),(7.1,5)]),fill=1)
for y in (4.4,6.0,7.6): disc(gd,8.2,y,0.5,0)
k+=layers(g,1.1,0.8,'grip','grip')
r,rd=canvas(); disc(rd,8,1.7,1.9,1); disc(rd,8,1.7,1.15,0)
k+=layers(r,0.9,0.6,'grip','grip')
pm,pd=canvas()
for y in (3.4,8.6): disc(pd,8,y,0.35,1)
k+=[box(r,1.25,'dark') for r in rects(pm)]
parts['karambit']=k
# Dagger
m,d=canvas(); d.polygon(P([(6.9,8),(9.1,8),(9.35,13),(8.9,16),(8,18.8),(7.1,16),(6.65,13)]),fill=1)
k=layers(m,0.6,0.15,'skin','edge')
s,sd=canvas(); sd.line(P([(8,9),(8,16.5)]),fill=1,width=1); k+=[box(r,0.66,'edge') for r in rects(s)]
g,gd=canvas(); gd.rounded_rectangle(P([(7.25,1.8),(8.75,7.4)]),radius=2,fill=1); k+=layers(g,1.15,0.85,'grip','dark')
c,cd=canvas(); cd.rounded_rectangle(P([(5.4,7.1),(10.6,8.2)]),radius=2,fill=1); disc(cd,8,1.2,1.0,1); k+=layers(c,1.3,1.0,'edge','dark')
parts['dagger']=k

def png(name,stops,grain):
    rows=b''
    for y in range(32):
        rows+=b'\0'
        for x in range(32):
            t=min(1,max(0,(y/31)*0.75+(x/31)*0.25))*(len(stops)-1); i=min(int(t),len(stops)-2); f=t-i
            k=1+grain*math.sin(x*2.3+y*0.35)+(0.16 if 12<=(x+y//2)%32<15 else 0)
            rows+=bytes(min(255,max(0,int((stops[i][c]*(1-f)+stops[i+1][c]*f)*k))) for c in range(3))+b'\xff'
    ch=lambda t,d:struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d))
    open(f'{A}/textures/item/{name}.png','wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',32,32,8,6,0,0,0))+ch(b'IDAT',zlib.compress(rows))+ch(b'IEND',b''))
# skin -> (blade, edge, grip)
skins={
 'galaxy':([(0,0,0),(0,0,0)],[(205,200,255),(120,105,230)],[(244,244,248),(196,198,208)]),
 'steel':([(225,230,236),(150,158,170)],[(245,248,252),(190,196,205)],[(58,60,68),(30,31,36)]),
 'fade':([(255,214,90),(255,95,150),(140,80,235),(70,160,255)],[(255,240,200),(200,190,255)],[(45,40,60),(22,20,30)]),
 'crimson':([(255,70,70),(120,8,20),(40,4,8)],[(255,190,190),(190,90,90)],[(40,14,16),(18,8,10)]),
 'emerald':([(120,255,200),(10,150,105),(3,50,45)],[(210,255,235),(110,200,170)],[(20,38,34),(8,18,16)]),
 'gold':([(255,238,160),(214,160,50),(140,92,20)],[(255,250,215),(235,200,110)],[(40,34,26),(18,15,10)])}
png('dark',[(40,42,48),(18,19,24)],0.03)
import random
def galaxy(name,bright):
    rnd=random.Random(7)
    def noise(n):
        im=Image.new('L',(n,n)); im.putdata([rnd.randrange(256) for _ in range(n*n)]); return im.resize((32,32),Image.BICUBIC).load()
    a,b,c=noise(5),noise(8),noise(12)
    im=Image.new('RGBA',(32,32)); px=im.load()
    for y in range(32):
        for x in range(32):
            t=max(0,min(1,(a[x,y]*0.6+b[x,y]*0.4-70)/120)); u=c[x,y]/255
            col=[(14,10,48)[i]*(1-t)+(70+90*u,60,235)[i]*t for i in range(3)]
            if rnd.random()<0.035: col=[235,240,255]
            px[x,y]=tuple(min(255,int(v*bright)) for v in col)+(255,)
    im.save(f'{A}/textures/item/{name}.png')
for s,(b,e,g) in skins.items():
    png(s+'_skin',b,0.04); png(s+'_edge',e,0.03); png(s+'_grip',g,0.04 if s=='galaxy' else 0.09)
    if s=='galaxy': galaxy(s+'_skin',1.0)
for n,els in parts.items():
    json.dump({"textures":{"particle":"#skin"},"elements":els},open(f'{A}/models/item/{n}.json','w'))
    for s in skins:
        tex={k:f"visualclient:item/{s}_{k}" for k in ('skin','edge','grip')}; tex['dark']='visualclient:item/dark'
        json.dump({"parent":f"visualclient:item/{n}","textures":tex},open(f'{A}/models/item/{n}_{s}.json','w'))
        json.dump({"model":{"type":"minecraft:model","model":f"visualclient:item/{n}_{s}"}},open(f'{A}/items/{n}_{s}.json','w'))
    print(n,len(els))

# flat preview to check the shapes
im=Image.new('RGB',(1000,520),(24,26,32)); d=ImageDraw.Draw(im)
def show(name,ox,dx=0,flip=False):
    for e in parts[name]:
        (x1,y1,_),(x2,y2,_)=e['from'],e['to']; t=e['faces']['north']['texture']
        col={'#skin':(150,170,230),'#edge':(235,238,245),'#grip':(90,80,120),'#dark':(45,45,55)}[t]
        d.rectangle([ox+(x1+dx)*16,440-y2*16-40,ox+(x2+dx)*16,440-y1*16-40],fill=col)
show('bali_handle_a',60,-0.7); show('bali_handle_b',60,0.7); show('bali_blade',60); show('karambit',340); show('dagger',660)
im.save('/tmp/knives.png')
