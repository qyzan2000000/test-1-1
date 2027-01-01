# What the karambit looks like in first person: same numbers as Knife.java (70 degree hand FOV)
import math, struct, numpy as np
from PIL import Image
exec(open('tools/preview_knives.py').read().split('def draw(')[0].replace('W,H=2400,2100','W,H=1858,1057'))
import sys
if len(sys.argv)>1: img[:]=np.array(Image.open(sys.argv[1]).convert('RGB'),float)
else: img[:]=(128,132,138); img[:520]=(150,180,220)

F=(H/2)/math.tan(math.radians(35))
def T(x,y,z): m=np.eye(4); m[:3,3]=(x,y,z); return m
def R4(ax,d): m=np.eye(4); m[:3,:3]=R(ax,d); return m
def S(k): return np.diag([k,k,k,1.0])
def raster(P,col_of):  # P: 4 view-space corners
    s=[(W/2+F*p[0]/-p[2],H/2-F*p[1]/-p[2],-1/p[2]) for p in P]
    for tri in ((0,1,2),(0,2,3)):
        (ax,ay,az),(bx,by,bz),(cx,cy,cz)=[s[i] for i in tri]
        den=(by-cy)*(ax-cx)+(cx-bx)*(ay-cy)
        if abs(den)<1e-9: continue
        lx,hx=max(0,int(min(ax,bx,cx))),min(W-1,int(max(ax,bx,cx))+1); ly,hy=max(0,int(min(ay,by,cy))),min(H-1,int(max(ay,by,cy))+1)
        if lx>hx or ly>hy: continue
        X,Y=np.meshgrid(np.arange(lx,hx+1)+0.5,np.arange(ly,hy+1)+0.5)
        l=[((by-cy)*(X-cx)+(cx-bx)*(Y-cy))/den,((cy-ay)*(X-cx)+(ax-cx)*(Y-cy))/den]; l.append(1-l[0]-l[1])
        d=l[0]*az+l[1]*bz+l[2]*cz
        sub=zb[ly:hy+1,lx:hx+1]; ok=(l[0]>=-1e-6)&(l[1]>=-1e-6)&(l[2]>=-1e-6)&(d>sub)
        if not ok.any(): continue
        sub[ok]=d[ok]; img[ly:hy+1,lx:hx+1][ok]=col_of(l,tri,ok)
# vanilla arm, moved by the same numbers as Knife.java
def quat(x,y,z,w):
    m=np.eye(4); m[:3,:3]=[[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]]; return m
arm=T(0.5245,-1.1978,-1.6987)@quat(0.1419,-0.6746,0.6465,0.3268)@T(0.64,-0.6,-0.72)@R4('y',45)@T(-1,3.6,3.5)@R4('z',120)@R4('x',200)@R4('y',-135)@T(5.6,0,0)@T(-5/16,2/16,0)@R4('z',math.degrees(0.1))
c=[np.array([x,y,z,1.0]) for x in (-3/16,1/16) for y in (-2/16,10/16) for z in (-2/16,2/16)]
for i,f in enumerate([(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]):
    raster([(arm@c[k])[:3] for k in f],lambda l,t,ok,i=i: np.array((70,44,30))*(0.6+0.08*i))
skin='galaxy'
M=T(0.397,0.0224,-0.72)@R4('y',-5)@S(0.61)@T(0,(8-1.7)/16,0)
for mat in ('blade','grip','trim','dark'):
    try: data=open(f'{A}/mesh/karambit.{mat}.bin','rb').read()
    except FileNotFoundError: continue
    tex=np.array(Image.open(f'{A}/textures/knife/{skin}_{mat}.png').convert('RGB'),float)
    for q in np.frombuffer(data[4:],'>f4').reshape(-1,4,8).astype(float):
        P=[(M@np.r_[v[:3],1])[:3] for v in q]
        n=q[:,3:6]@M[:3,:3].T; n/=np.linalg.norm(n,axis=1)[:,None]; n=np.where(n[:,2:3]<-0.2,-n,n)
        sh=np.minimum(1,0.52+0.38*np.maximum(0,n@L)+0.7*np.maximum(0,n@HV)**28)
        def col(l,t,ok,q=q,sh=sh,tex=tex):
            ip=lambda a: sum(w*a[i] for w,i in zip(l,t))[ok]
            return tex[np.clip((ip(q[:,7])*255).astype(int),0,255),np.clip((ip(q[:,6])*255).astype(int),0,255)]*ip(sh)[:,None]
        raster(P,col)
Image.fromarray(np.clip(img,0,255).astype(np.uint8)).save('/tmp/hand.png')
