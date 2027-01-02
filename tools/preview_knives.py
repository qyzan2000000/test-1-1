# Renders the knife meshes with the same lighting as Knife.java. Run from the project root.
import math, struct, os
import numpy as np
from PIL import Image, ImageDraw, ImageFont
A='src/main/resources/assets/visualclient'
W,H=2400,2100
img=np.zeros((H,W,3)); img[:]=np.linspace(44,14,H)[:,None,None]; img[...,2]*=1.3
zb=np.full((H,W),-1e18)
def R(ax,d):
    a=math.radians(d); c,s=math.cos(a),math.sin(a); m=np.eye(3); i,j={'x':(1,2),'y':(2,0),'z':(0,1)}[ax]
    m[i,i]=c; m[j,j]=c; m[i,j]=-s; m[j,i]=s; return m
L=np.array([-0.35,0.6,0.72]); L/=np.linalg.norm(L); HV=L+(0,0,1); HV/=np.linalg.norm(HV)
def draw(name,skin,at,scale,rz,ry=-26,rx=10,shift=(8,8),dx=0):
    M=R('x',rx)@R('y',ry)@R('z',rz); off=(np.array([shift[0]-dx,shift[1],8])-8)/16
    for mat in ('blade','grip','trim','dark'):
        f=f'{A}/mesh/{name}.{mat}.bin'
        if not os.path.exists(f): continue
        tex=np.array(Image.open(f'{A}/textures/knife/{skin}_{mat}.png').convert('RGB'),float)
        data=open(f,'rb').read(); q=np.frombuffer(data[4:],'>f4').reshape(-1,4,8).astype(float)
        for quad in q:
            p=(quad[:,:3]-off)@M.T*16; n=quad[:,3:6]@M.T
            n=np.where(n[:,2:3]<-0.2,-n,n)
            shade=np.minimum(1,0.52+0.38*np.maximum(0,n@L)+0.7*np.maximum(0,n@HV)**28)
            s=[(at[0]+v[0]*scale,at[1]-v[1]*scale,v[2]) for v in p]
            for tri in ((0,1,2),(0,2,3)):
                (ax,ay,az),(bx,by,bz),(cx,cy,cz)=[s[i] for i in tri]
                den=(by-cy)*(ax-cx)+(cx-bx)*(ay-cy)
                if abs(den)<1e-9: continue
                lx,hx=max(0,int(min(ax,bx,cx))),min(W-1,int(max(ax,bx,cx))+1); ly,hy=max(0,int(min(ay,by,cy))),min(H-1,int(max(ay,by,cy))+1)
                if hx<lx or hy<ly: continue
                X,Y=np.meshgrid(np.arange(lx,hx+1)+0.5,np.arange(ly,hy+1)+0.5)
                l0=((by-cy)*(X-cx)+(cx-bx)*(Y-cy))/den; l1=((cy-ay)*(X-cx)+(ax-cx)*(Y-cy))/den; l2=1-l0-l1
                d=l0*az+l1*bz+l2*cz
                sub=zb[ly:hy+1,lx:hx+1]; ok=(l0>=-1e-6)&(l1>=-1e-6)&(l2>=-1e-6)&(d>sub)
                if not ok.any(): continue
                ip=lambda vals: sum(l*vals[i] for l,i in zip((l0,l1,l2),tri))[ok]
                U=ip(quad[:,6]); V=ip(quad[:,7]); S=ip(shade)
                col=tex[np.clip((V*255).astype(int),0,255),np.clip((U*255).astype(int),0,255)]
                sub[ok]=d[ok]; img[ly:hy+1,lx:hx+1][ok]=col*S[:,None]
# three knives up close
draw('karambit','galaxy',(470,620),62,-30,shift=(10.4,8))
for dx,n in ((-0.7,'bali_handle_a'),(0.7,'bali_handle_b'),(0,'bali_blade')):
    draw(n,'sakura',(1300,640),48,-26,shift=(8,8.6),dx=dx)
draw('dagger','void',(2000,640),52,-26,shift=(8,10))
# every finish
names=['galaxy','fade','crimson','emerald','gold','steel','lava','frost','sakura','circuit','dragon','void']
for i,s in enumerate(names):
    draw('karambit',s,(330+(i%4)*580,1390+(i//4)*270),29,-74,ry=-18,shift=(9.6,8))
out=Image.fromarray(np.clip(img,0,255).astype(np.uint8)).resize((1200,1050),Image.LANCZOS)
d=ImageDraw.Draw(out); font=ImageFont.load_default(size=20)
for i,s in enumerate(names):
    d.text((165+(i%4)*290,(1390+(i//4)*270)//2+55),s.title(),fill=(230,232,245),font=font,anchor='mm')
out.save('/tmp/knife-preview.png')
