# Builds smooth 3D knife meshes and their finishes. Run from the project root.
import math, os, glob, shutil, struct, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage
A='src/main/resources/assets/visualclient'
for d in ('items','models','textures/knife','mesh'): shutil.rmtree(f'{A}/{d}',ignore_errors=True)
os.makedirs(A+'/mesh'); os.makedirs(A+'/textures/knife')

def bez(ctrl,t):
    q=[np.array(p,float) for p in ctrl]
    while len(q)>1: q=[(1-t)*a+t*b for a,b in zip(q,q[1:])]
    return q[0]
def path(*segs):
    """Join Bezier segments and return f(t), t in 0..1, evenly spaced by length."""
    pts=np.array([bez(s,t) for s in segs for t in np.linspace(0,1,120)])
    l=np.r_[0,np.cumsum(np.linalg.norm(np.diff(pts,axis=0),axis=1))]
    return lambda t: np.array([np.interp(t*l[-1],l,pts[:,i]) for i in (0,1)])
def unit(v):
    n=np.linalg.norm(v); return v/n if n>1e-9 else np.array([0,0,1.0])

class Mesh:
    def __init__(s): s.q={'blade':[], 'grip':[], 'trim':[], 'dark':[]}
    def grid(s,mat,P,UV,flip=False,normals=None):
        """P: rows x cols x 3 surface. Normals are smooth within one grid."""
        P=np.array(P); du=np.gradient(P,axis=0); dv=np.gradient(P,axis=1)
        N=np.cross(du,dv); N=np.array([[unit(n) for n in r] for r in N])
        if flip: N=-N
        if normals is not None: N=normals
        for i in range(P.shape[0]-1):
            for j in range(P.shape[1]-1):
                s.q[mat].append([(P[a,b],N[a,b],UV(a,b)) for a,b in ((i,j),(i+1,j),(i+1,j+1),(i,j+1))])
    def save(s,name):
        for mat,quads in s.q.items():
            if not quads: continue
            with open(f'{A}/mesh/{name}.{mat}.bin','wb') as f:
                f.write(struct.pack('>i',len(quads)))
                for quad in quads:
                    for p,n,uv in quad:
                        f.write(struct.pack('>8f',*((p-8)/16),*n,*uv))

def blade(m,spine,edge,T,z0=8.0,n=44,taper_from=0.6,mat='blade'):
    """Lofted blade: flat spine, crisp grind line, needle-thin edge."""
    ts=np.linspace(0,1,n)
    thick=[T*(1-0.93*max(0,(t-taper_from)/(1-taper_from))**1.6) for t in ts]
    bands=[[(0,0.62),(0.04,0.9),(0.1,1.0)],[(0.1,1.0),(0.35,0.93),(0.56,0.82)],[(0.56,0.82),(0.78,0.43),(0.985,0.02)]]
    for side in (1,-1):
        for band in bands:
            P=[[ [*(spine(t)*(1-v)+edge(t)*v), z0+side*thick[i]*h/2] for v,h in band] for i,t in enumerate(ts)]
            mid=np.array(P)
            du=np.gradient(mid,axis=0); dv=np.gradient(mid,axis=1); N=np.cross(du,dv)
            N=np.array([[unit(x if x[2]*side>0 else -x) for x in r] for r in N])
            N[-1]=N[-2]
            m.grid(mat,P,lambda i,j:(ts[i],band[j][0]),normals=N)
    P=[[ [*spine(t),z0+k*thick[i]*0.31] for k in (-1,1)] for i,t in enumerate(ts)]
    out=[unit(np.r_[spine(t)-edge(t),0]) for t in ts]
    m.grid(mat,P,lambda i,j:(ts[i],0.02),normals=np.array([[o,o] for o in out]))
    P=[[ [*(spine(0)*(1-v)+edge(0)*v),z0+k*T/2*0.9] for k in (-1,1)] for v in np.linspace(0,1,6)]
    d=unit(np.r_[spine(0)-spine(0.03),0]); m.grid(mat,P,lambda i,j:(0,i/5),normals=np.array([[d,d]]*6))

def tube(m,mat,f,rx,rz,z0=8.0,n=30,k=14,closed=False,square=1.0):
    """Sweep a rounded cross-section along a path; rx is in-plane, rz is depth."""
    ts=np.linspace(0,1,n); rxf=rx if callable(rx) else (lambda t:rx); rzf=rz if callable(rz) else (lambda t:rz)
    P=[];N=[]
    for t in ts:
        c=f(t); e=0.004
        a,b=(f((t-e)%1),f((t+e)%1)) if closed else (f(max(0,t-e)),f(min(1,t+e)))
        d=unit(b-a); side=np.array([-d[1],d[0]])
        row=[];nr=[]
        for a_ in np.linspace(0,2*math.pi,k+1):
            cs,sn=math.cos(a_),math.sin(a_)
            cx=math.copysign(abs(cs)**square,cs); cz=math.copysign(abs(sn)**square,sn)
            row.append([*(c+side*cx*rxf(t)),z0+cz*rzf(t)])
            nr.append(unit(np.r_[side*math.copysign(abs(cs)**(2-square),cs)/rxf(t), math.copysign(abs(sn)**(2-square),sn)/rzf(t)]))
        P.append(row);N.append(nr)
    m.grid(mat,P,lambda i,j:(ts[i],j/k),normals=np.array(N))
    if not closed:
        for i,s in ((0,-1),(n-1,1)):
            c=f(ts[i]); d=unit(np.r_[f(min(1,ts[i]+0.004))-f(max(0,ts[i]-0.004)),0])*s
            cap=[[[*c,z0]]*(k+1),P[i]]
            m.grid(mat,cap,lambda a,b:(ts[i],b/k),normals=np.array([[d]*(k+1)]*2))
def ring(m,mat,x,y,R,r,rz=None,z0=8.0):
    circ=lambda t: np.array([x+R*math.cos(2*math.pi*t),y+R*math.sin(2*math.pi*t)])
    tube(m,mat,circ,r,rz or r,z0=z0,n=44,k=14,closed=True)
def screw(m,x,y,r,depth,z0=8.0):
    for s in (1,-1):
        prof=[(r,0),(r,depth*0.8),(r*0.75,depth),(r*0.4,depth*1.05),(0.01,depth*1.07)]
        P=[[[x+a*math.cos(t),y+a*math.sin(t),z0+s*h] for a,h in prof] for t in np.linspace(0,2*math.pi,17)]
        N=[[unit(np.array([math.cos(t)*w,math.sin(t)*w,s*(1-w)])) for w in (1,0.9,0.5,0.25,0)] for t in np.linspace(0,2*math.pi,17)]
        m.grid('trim',P,lambda i,j:(i/24,j/4),normals=np.array(N))

# ---- Karambit, drawn facing the player. Outlines are given as positions on a
# 1858x1057 screen (ring centre at 1345,505), 40 pixels to one model unit.
def scr(*pts): return [((x-1345)/40+8, 1.7-(y-505)/40) for x,y in pts]
def loft(m,mat,left,right,T,round_=0.35,n=52,z0=8.0,profile=None,mats=None):
    """Solid between two outlines with a rounded cross-section."""
    ts=np.linspace(0,1,n); vs=np.linspace(0,1,15)
    prof=profile or (lambda v: max(0.0,1-(2*v-1)**2)**round_*0.94+0.06)
    for side in (1,-1):
        P=np.array([[[*(left(t)*(1-v)+right(t)*v), z0+side*(T(t) if callable(T) else T)/2*prof(v)] for v in vs] for t in ts])
        du=np.gradient(P,axis=0); dv=np.gradient(P,axis=1); N=np.cross(du,dv)
        N=np.array([[unit(x if x[2]*side>0 else -x) for x in r] for r in N])
        for mt,j0,j1 in (mats or [(mat,0,14)]):
            m.grid(mt,P[:,j0:j1+1],lambda i,j,j0=j0:(ts[i],vs[j+j0]),normals=N[:,j0:j1+1])
    for edge,v in ((left,0),(right,1)):       # close the sides
        P=[[[*edge(t),z0+k*(T(t) if callable(T) else T)/2*prof(v)] for k in (-1,1)] for t in ts]
        out=[unit(np.r_[edge(t)-(left(t)+right(t))/2,0]) for t in ts]
        m.grid(mat,P,lambda i,j:(ts[i],v),normals=np.array([[o,o] for o in out]))
m=Mesh()
# blade: thick pale edges around the coloured flat, needle tip at the lower left
inner=path(scr((1285,765),(1255,860),(1150,955),(985,983)))
outer=path(scr((1432,815),(1392,958),(1200,1018),(985,983)))
fade_=lambda t: 0.62*(1-0.9*max(0,(t-0.6)/0.4)**1.5)
loft(m,'blade',inner,outer,fade_,profile=lambda v: min(1.0,0.08+min(v,1-v)*4.6),
     mats=[('trim',0,3),('blade',3,11),('trim',11,14)])
# handle: ONE sculpted piece (ring, finger holes, back and collar), rounded on every edge
def closed(pts,n=16):                       # smooth closed curve through the points
    P_=np.array(pts,float); out=[]; k=len(P_)
    for i in range(k):
        p0,p1,p2,p3=P_[(i-1)%k],P_[i],P_[(i+1)%k],P_[(i+2)%k]
        for t in np.linspace(0,1,n,endpoint=False):
            out.append(0.5*(2*p1+(p2-p0)*t+(2*p0-5*p1+4*p2-p3)*t*t+(3*p1-p0-3*p2+p3)*t**3))
    return out
RES=96; GX,GY,GW,GH=2.0,-9.0,14.0,14.0       # distance field area in model units
def px(pts): return [((x-GX)*RES,(y-GY)*RES) for x,y in pts]
def ellipse(cx,cy,rx,ry):
    (x,y),=scr((cx,cy)); return [(x+rx/40*math.cos(q),y+ry/40*math.sin(q)) for q in np.linspace(0,2*math.pi,60)]
mask=Image.new('L',(int(GW*RES),int(GH*RES)),0); d_=ImageDraw.Draw(mask)
d_.polygon(px(ellipse(1345,505,60,55)),fill=255)
d_.polygon(px(closed(scr((1352,458),(1398,472),(1442,508),(1464,560),(1474,625),(1478,692),(1456,738),(1440,778),
    (1450,828),(1428,840),(1382,818),(1320,790),(1264,776),(1258,752),(1282,732),(1322,724),(1344,712),
    (1352,692),(1343,661),(1353,630),(1343,598),(1353,568),(1346,540),(1330,525)))),fill=255)
d_.polygon(px(ellipse(1343,505,30,28)),fill=0)
HOLES=[(1392,568),(1393,630),(1390,692)]
for x,y in HOLES: d_.polygon(px(ellipse(x,y,33,23)),fill=0)
inside=np.array(mask.filter(ImageFilter.GaussianBlur(4)))>127
sdf=(ndimage.distance_transform_edt(inside)-ndimage.distance_transform_edt(~inside))/RES
sdf=ndimage.gaussian_filter(sdf,5)
def sample(a_,x,y): return ndimage.map_coordinates(a_,[[(y-GY)*RES-0.5],[(x-GX)*RES-0.5]],order=1)[0]
ys_,xs_=np.mgrid[0:sdf.shape[0],0:sdf.shape[1]]
mx=(xs_+0.5)/RES+GX; my=(ys_+0.5)/RES+GY
def line(p0,p1):                             # distance from every point to a segment
    (ax,ay),(bx,by)=scr(p0,p1); vx,vy=bx-ax,by-ay
    t=np.clip(((mx-ax)*vx+(my-ay)*vy)/(vx*vx+vy*vy),0,1); return np.hypot(mx-ax-t*vx,my-ay-t*vy)
R_=0.5
h=0.6*np.sqrt(np.clip(1-(1-np.clip(sdf/R_,0,1))**2,0,1))
groove=np.full(h.shape,9.0)
for p0,p1 in (((1428,535),(1448,590)),((1448,590),(1452,665)),((1452,665),(1428,722))):
    groove=np.minimum(groove,line(p0,p1))
h-=0.09*np.exp(-(groove/0.09)**2)                                  # engraved line along the back
h+=0.14*np.clip((0.55-line((1285,768),(1438,818)))/0.25,0,1)*np.clip(sdf/0.25,0,1)   # raised collar
h=ndimage.gaussian_filter(h,5)
for p0,p1 in (((1275,738),(1352,752)),((1352,752),(1452,798))):   # crisp seam between grip and collar
    h-=0.11*np.exp(-(line(p0,p1)/0.075)**2)*np.clip(sdf/0.15,0,1)
h=ndimage.gaussian_filter(h,1.5)
gy_,gx_=np.gradient(h,1/RES)
STEP=0.12
def vert(x,y,side,edge=False):
    z=0.0 if edge else max(0.0,float(sample(h,x,y)))
    gx,gy=float(sample(gx_,x,y)),float(sample(gy_,x,y))
    if edge:
        ex,ey=float(sample(np.gradient(sdf,axis=1),x,y)),float(sample(np.gradient(sdf,axis=0),x,y))
        n=unit(np.array([-ex,-ey,0.0]))
    else: n=unit(np.array([-gx,-gy,side*1.0]))
    return (np.array([x,y,8+side*z]),n,((x-GX)/GW,(y-GY)/GH))
field=lambda x,y: float(sample(sdf,x,y))
gxs=np.arange(GX,GX+GW,STEP); gys=np.arange(GY,GY+GH,STEP)
F_=np.array([[field(x,y) for x in gxs] for y in gys])
for j in range(len(gys)-1):              # marching squares: smooth, watertight outline
    for i in range(len(gxs)-1):
        cs=[(gxs[i],gys[j],F_[j,i]),(gxs[i+1],gys[j],F_[j,i+1]),(gxs[i+1],gys[j+1],F_[j+1,i+1]),(gxs[i],gys[j+1],F_[j+1,i])]
        if max(c[2] for c in cs)<=0: continue
        poly_=[]
        for k in range(4):
            a_,b_=cs[k],cs[(k+1)%4]
            if a_[2]>0: poly_.append((a_[0],a_[1],False))
            if (a_[2]>0)!=(b_[2]>0):
                t=a_[2]/(a_[2]-b_[2]); poly_.append((a_[0]+(b_[0]-a_[0])*t,a_[1]+(b_[1]-a_[1])*t,True))
        for side in (1,-1):
            vs_=[vert(x,y,side,e) for x,y,e in poly_]
            for k in range(1,len(vs_)-1,2):
                q=[vs_[0],vs_[k],vs_[k+1],vs_[min(k+2,len(vs_)-1)]]
                m.q['grip'].append(q)
for x,y in ((1325,766),(1405,795),(1420,525)):
    (cx,cy),=scr((x,y)); screw(m,cx,cy,0.22,float(sample(h,cx,cy))+0.04)
m.save('karambit')
# ---- Butterfly (pins at x = 7.3 and 8.7, y = 8)
m=Mesh()
blade(m,path([(7.0,9.6),(6.8,12),(6.75,14.5),(6.9,16)],[(6.9,16),(7.5,17.2),(7.9,18.2),(7.7,19.8)]),
        path([(9.1,9.6),(9.5,11),(9.6,14.5),(9.1,17)],[(9.1,17),(8.7,18.4),(8.2,19.2),(7.7,19.8)]),0.66,taper_from=0.68)
tube(m,'blade',path([(8,6.9),(8,10)]),lambda t:1.25-0.15*math.sin(t*math.pi),0.3,square=0.4)
tube(m,'trim',path([(8.15,11),(8.15,15.2)]),0.13,0.36)
for x in (7.3,8.7): screw(m,x,8,0.3,0.72)
m.save('bali_blade')
for name,s in (('bali_handle_a',-1),('bali_handle_b',1)):
    m=Mesh()   # pin at (8, 8), hanging down
    for e in (-1,1):
        tube(m,'grip',path([(8+e*0.46,8.5),(8+e*0.4,4),(8+e*0.66+s*0.12,0),(8+e*0.46,-2.4)]),0.2,0.55,square=0.7)
    for y in (8.35,-2.3): tube(m,'grip',path([(7.55,y),(8.45,y)]),0.34,0.55,square=0.7)
    for y in (6.0,3.4,0.8): ring(m,'grip',8,y,0.46,0.14,0.5)
    for y in (4.7,2.1,-0.6): tube(m,'trim',path([(7.65,y),(8.35,y)]),0.12,0.4)
    screw(m,8,8,0.34,0.68); screw(m,8,-1.7,0.3,0.66)
    m.save(name)
# ---- Dagger
m=Mesh()
for s,e in ((path([(8,8.2),(7.9,14),(8,18),(8,20.6)]),path([(9.15,8.2),(9.1,11),(10.4,15),(8,20.6)])),
            (path([(8,8.2),(8.1,14),(8,18),(8,20.6)]),path([(6.85,8.2),(6.9,11),(5.6,15),(8,20.6)]))):
    blade(m,s,e,0.8,taper_from=0.55)
tube(m,'grip',path([(8,7.6),(8,1.6)]),lambda t:0.72+0.2*math.sin(t*math.pi),lambda t:0.62+0.14*math.sin(t*math.pi))
for y in (6.6,5.3,4.0,2.7): ring_=tube(m,'trim',path([(7.1,y-0.18),(8.9,y+0.18)]),0.11,0.82,square=0.7)
tube(m,'trim',path([(5.0,8.9),(6.6,7.4),(9.4,7.4),(11.0,8.9)]),lambda t:0.22+0.33*math.sin(t*math.pi),lambda t:0.3+0.5*math.sin(t*math.pi))
tube(m,'trim',path([(8,1.9),(8,-0.7)]),lambda t:0.95*math.sin(math.pi*(0.25+0.72*t))+0.05,lambda t:0.8*math.sin(math.pi*(0.25+0.72*t))+0.05)
screw(m,8,7.6,0.42,1.05)
m.save('dagger')

# ---- Finishes. u runs base to tip, v runs spine to edge.
T=256
yy,xx=np.mgrid[0:T,0:T]/(T-1)
def noise(seed,nx,ny=None):
    r=random.Random(seed); ny=ny or nx
    im=Image.new('L',(nx,ny)); im.putdata([r.randrange(256) for _ in range(nx*ny)])
    return np.array(im.resize((T,T),Image.BICUBIC),float)/255
def fbm(seed,base=4): return (noise(seed,base)*0.5+noise(seed+1,base*2)*0.27+noise(seed+2,base*4)*0.15+noise(seed+3,base*8)*0.08)
def ramp(t,stops):
    t=np.clip(t,0,1); p=np.linspace(0,1,len(stops))
    return np.stack([np.interp(t,p,[c[i] for c in stops]) for i in range(3)],-1)
def norm(a): return (a-a.min())/(a.max()-a.min())
def mix(a,b,w): return a+(np.array(b,float)-a)*np.clip(w,0,1)[...,None]
def stars(a,seed,count,big=6):
    im=Image.fromarray(np.clip(a,0,255).astype(np.uint8)); d=ImageDraw.Draw(im); r=random.Random(seed)
    for i in range(count):
        x,y=r.randrange(T),r.randrange(T); d.point((x,y),fill=(255,255,255))
        if i<big:
            d.line((x-4,y,x+4,y),fill=(205,220,255)); d.line((x,y-4,x,y+4),fill=(205,220,255)); d.ellipse((x-1,y-1,x+1,y+1),fill=(255,255,255))
    return np.array(im,float)
def warp(seed,k=0.5): return norm(xx*0.6+yy*0.25+(fbm(seed)-0.5)*k*2)
def cells(seed,n,stretch=2.2):
    r=np.random.RandomState(seed); pts=r.rand(n,2)
    d=np.sort(np.stack([np.hypot((xx-px)*stretch,yy-py) for px,py in pts]),axis=0)
    return d[0],d[1]-d[0]

def galaxy():
    a=ramp(norm(fbm(3)+xx*0.35),[(44,24,140),(54,60,214),(128,64,232),(206,96,232),(70,128,255),(60,40,176)])
    a=mix(a,(60,240,230),(fbm(40,5)-0.56)*4); a=mix(a,(20,10,80),(fbm(50,3)-0.62)*4)
    return stars(a,1,520,9)
def fade(): return ramp(warp(8,0.16),[(255,236,90),(255,150,46),(255,54,128),(176,46,222),(80,86,255),(70,205,255)])
def crimson():
    a=ramp(warp(5,0.8),[(10,0,2),(90,0,14),(215,12,26),(70,0,10),(245,40,30),(20,0,4)])
    web=np.abs(fbm(15,7)-0.5); return mix(a,(8,0,2),(0.035-web)*40)
def emerald():
    a=ramp(warp(6,1.0),[(1,28,24),(0,112,82),(24,208,126),(0,64,66),(150,255,170),(0,120,110),(2,30,34)]); return stars(a,4,90,2)
def gold():
    a=ramp(warp(9,0.5),[(138,82,10),(238,170,34),(255,232,128),(196,122,16),(255,214,82),(255,247,190)])
    return mix(a,(120,72,8),(0.16-cells(3,60,1.6)[1])*3)
def steel():     # damascus
    f=fbm(12,4)*9+yy*3; return ramp((np.sin(f*2*math.pi)+1)/2,[(86,94,108),(150,158,172),(232,236,244)])
def lava():
    d,e=cells(21,55); rock=ramp(fbm(22,12),[(12,8,8),(48,32,30)])
    a=mix(rock,(255,90,0),(0.14-e)*9); return mix(a,(255,232,120),(0.05-e)*22)
def frost():
    d,e=cells(31,60,2.0); a=ramp(norm(fbm(32,5)+d*0.5+(yy-0.5)*0.35),[(244,253,255),(150,232,255),(40,190,240),(18,132,214),(120,220,250),(236,252,255)])
    a=mix(a,(255,255,255),(0.045-e)*14); return mix(a,(255,255,255),(yy-0.78)*5)
def sakura():
    a=ramp(warp(41,0.4),[(40,14,44),(90,28,80),(190,70,130),(255,150,190),(255,214,228)])
    im=Image.fromarray(a.astype(np.uint8)); d=ImageDraw.Draw(im); r=random.Random(6)
    for _ in range(46):
        x,y,s,rot=r.randrange(T),r.randrange(T),r.randrange(4,11),r.random()*6.28
        col=r.choice([(255,190,215),(255,230,240),(244,130,176)])
        for i in range(5):
            t=rot+i*6.283/5; cx,cy=x+math.cos(t)*s*0.55/2,y+math.sin(t)*s*0.55
            d.ellipse((cx-s*0.2,cy-s*0.4,cx+s*0.2,cy+s*0.4),fill=col)
        d.ellipse((x-1,y-1,x+1,y+1),fill=(255,214,90))
    return np.array(im,float)
def circuit():
    im=Image.fromarray(ramp(fbm(51),[(4,10,16),(14,30,40)]).astype(np.uint8)); d=ImageDraw.Draw(im); r=random.Random(9)
    for _ in range(70):
        x,y=r.randrange(0,T,12),r.randrange(0,T,14); col=r.choice([(0,255,214),(0,190,255),(255,40,200)])
        pts=[(x,y)]
        for i in range(3):
            if i%2==0: x+=r.randrange(12,48)
            else: s=r.choice([-1,1])*14; x+=14; y+=s
            pts.append((x,y))
        d.line(pts,fill=col,width=2); d.ellipse((x-4,y-4,x+4,y+4),outline=col,width=2)
    glow=np.array(im.filter(ImageFilter.GaussianBlur(4)),float)
    return np.clip(np.array(im,float)+glow*0.9,0,255)
def dragon():
    gx=xx*15; gy=yy*8+(np.floor(gx)%2)*0.5
    fx,fy=gx%1,(gy%1)-0.5; r=np.hypot(fx*0.9,fy*1.5)
    a=ramp(warp(61,0.3),[(255,196,40),(226,66,20),(150,10,40),(70,0,90),(16,8,50)])
    a=a*(1.15-0.7*np.clip(r,0,1))[...,None]; return mix(a,(255,214,130),1-np.abs(r-0.72)*11)
def void():
    ang=np.arctan2(yy-0.45,(xx-0.55)*2.4); d=np.hypot((xx-0.55)*2.4,yy-0.45)
    swirl=(np.sin(ang*3+d*17+fbm(71)*5)+1)/2
    a=ramp(swirl*np.clip(1.25-d*0.7,0,1),[(2,0,8),(24,0,52),(96,20,190),(190,120,255),(255,240,255)])
    return stars(mix(a,(0,0,0),(0.2-d)*8),7,220,4)

def gecko():      # pebbled lizard skin with orange spots
    d,e=cells(101,420,1.6); a=ramp(warp(102,0.6),[(24,96,40),(70,176,52),(170,226,60),(46,140,60)])
    a=a*(1.12-np.clip(d*16,0,0.5))[...,None]; a=mix(a,(10,34,18),(0.012-e)*90)
    return mix(a,(255,128,24),(fbm(103,7)-0.6)*9)
def tiger():
    a=ramp(warp(111,0.3),[(255,196,56),(250,132,20),(206,80,8)])
    st=np.sin((xx*9+(fbm(112,4)-0.5)*5+np.abs(yy-0.5)*2.5)*2*math.pi); return mix(a,(16,8,6),(st-0.45)*4)
def snake():      # diamond-backed scales
    gx=xx*26+yy*10; gy=xx*26-yy*10; edge=np.maximum(np.abs(gx%1-0.5),np.abs(gy%1-0.5))
    a=ramp((np.sin(xx*30+fbm(121)*3)+1)/2,[(86,66,30),(168,148,84),(220,206,140)])
    a=mix(a,(34,24,12),(np.abs(yy-0.5-0.16*np.sin(xx*38))<0.13)*0.85); return mix(a,(18,14,8),(edge-0.38)*9)
def camo():
    a=np.zeros((T,T,3))+(92,104,60)
    for seed,col in ((131,(52,62,36)),(133,(150,132,88)),(135,(24,26,20))): a=mix(a,col,(fbm(seed,6)-0.57)*30)
    return a
def ocean():
    f=fbm(141,5); a=ramp(warp(142,0.5),[(2,20,60),(0,80,150),(0,160,190),(40,220,200),(6,60,120)])
    wave=np.abs(np.sin((yy*5+f*3)*math.pi*2)); return mix(a,(230,255,255),(0.16-wave)*5)
def rainbow():
    return ramp((warp(151,0.25)*1.6)%1,[(255,50,70),(255,150,30),(250,230,40),(50,220,90),(40,180,255),(120,80,255),(255,60,200),(255,50,70)])

# name -> (painter, handle colours, trim colours)
PEARL=[(236,238,244),(255,255,255),(242,244,250)]
CARBON=[(22,23,30),(54,58,72),(28,30,40),(70,74,92)]
SILVER=[(140,148,164),(240,243,250),(170,176,190)]
BRIGHT=[(232,234,242),(255,255,255),(238,240,248)]
GOLDT=[(150,98,20),(255,226,130),(196,146,40)]
FINISHES={'galaxy':(galaxy,PEARL,BRIGHT),'fade':(fade,CARBON,GOLDT),'crimson':(crimson,CARBON,SILVER),
 'emerald':(emerald,CARBON,GOLDT),'gold':(gold,CARBON,GOLDT),'steel':(steel,CARBON,SILVER),
 'lava':(lava,[(24,16,14),(58,40,34),(20,14,12)],[(255,96,0),(255,200,80),(200,50,0)]),
 'frost':(frost,PEARL,[(70,160,230),(210,245,255),(90,190,255)]),
 'sakura':(sakura,PEARL,[(214,90,140),(255,196,214),(232,120,166)]),
 'circuit':(circuit,CARBON,[(0,150,140),(100,255,230),(0,190,200)]),
 'dragon':(dragon,[(40,6,10),(100,18,20),(30,4,8)],GOLDT),
 'void':(void,CARBON,[(90,30,170),(206,160,255),(110,50,200)]),
 'gecko':(gecko,[(20,70,34),(74,160,52),(34,96,40),(120,196,60)],[(255,120,20),(255,190,80),(230,90,10)]),
 'tiger':(tiger,CARBON,GOLDT),
 'snake':(snake,[(60,46,24),(140,120,70),(84,66,34)],GOLDT),
 'camo':(camo,[(52,60,36),(100,108,66),(40,44,30)],CARBON),
 'ocean':(ocean,PEARL,[(0,120,170),(150,240,255),(0,140,190)]),
 'rainbow':(rainbow,PEARL,BRIGHT)}
def save(a,n): Image.fromarray(np.clip(a,0,255).astype(np.uint8)).convert('RGBA').save(f'{A}/textures/knife/{n}.png')
def scales():     # pale pebbled skin: the game tints it with the colours around you
    d,e=cells(101,420,1.6); v=(244-np.clip(d*16,0,0.5)*90)*(1-np.clip((0.012-e)*45,0,0.35))
    return np.repeat(v[...,None],3,-1)
for i,(name,(paint,grip,trim)) in enumerate(FINISHES.items()):
    save(paint(),name+'_blade')
    weave=((np.floor(xx*70)+np.floor(yy*24))%2)*0.03-0.015
    save(ramp(warp(80+i,0.7),grip)*(1+weave)[...,None],name+'_grip')
    save(ramp((np.sin(xx*25+fbm(90+i)*4)+1)/2,trim),name+'_trim')
    save(ramp(yy,[(104,102,114),(122,120,134)]),name+'_dark')
print('finishes:',', '.join(FINISHES))

for part in ('blade','grip','trim','dark'): save(scales()*(0.78 if part=='dark' else 1),'gecko_'+part)
