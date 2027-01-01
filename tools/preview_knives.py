# Textured close-up of every knife (software renderer, run from the project root)
import json, math
import numpy as np
from PIL import Image, ImageDraw
A='src/main/resources/assets/visualclient'
W,H=1800,1200
img=np.zeros((H,W,3)); img[:]=np.linspace(46,18,H)[:,None,None]; img[...,2]*=1.25
zb=np.full((H,W),-1e18)
def R(ax,d):
    a=math.radians(d); c,s=math.cos(a),math.sin(a); m=np.eye(3); i,j={'x':(1,2),'y':(2,0),'z':(0,1)}[ax]
    m[i,i]=c; m[j,j]=c; m[i,j]=-s; m[j,i]=s; return m
def draw(name,skin,at,scale,rz,ry=-24,rx=8,shift=(8,8),dx=0):
    tex={k:np.array(Image.open(f'{A}/textures/item/{skin}_{k}.png').convert('RGB'),float) for k in ('skin','edge','grip','trim')}
    tex['dark']=np.array(Image.open(f'{A}/textures/item/dark.png').convert('RGB'),float)
    M=R('x',rx)@R('y',ry)@R('z',rz)
    light=np.array([-0.35,0.55,0.76])
    for e in json.load(open(f'{A}/models/item/{name}.json'))['elements']:
        (x1,y1,z1),(x2,y2,z2)=e['from'],e['to']
        f=e['faces']['south']; u1,v1,u2,v2=f['uv']; t=tex[f['texture'][1:]]
        faces=[((0,0,1),[(x1,y1,z2),(x2,y1,z2),(x2,y2,z2),(x1,y2,z2)]),((1,0,0),[(x2,y1,z1),(x2,y1,z2),(x2,y2,z2),(x2,y2,z1)]),
               ((-1,0,0),[(x1,y1,z1),(x1,y1,z2),(x1,y2,z2),(x1,y2,z1)]),((0,1,0),[(x1,y2,z1),(x2,y2,z1),(x2,y2,z2),(x1,y2,z2)]),
               ((0,-1,0),[(x1,y1,z1),(x2,y1,z1),(x2,y1,z2),(x1,y1,z2)])]
        for n,q in faces:
            nv=M@np.array(n,float)
            if nv[2]<=0: continue
            shade=0.55+0.5*max(0,nv@light)
            pts=[M@(np.array(p,float)-(shift[0]-dx,shift[1],8)) for p in q]
            s=[(at[0]+p[0]*scale,at[1]-p[1]*scale,p[2]) for p in pts]
            uv=[((min(max(p[0],x1),x2)-x1)/max(x2-x1,1e-6)*(u2-u1)+u1,(y2-p[1])/max(y2-y1,1e-6)*(v2-v1)+v1) for p in q]
            for tri in ((0,1,2),(0,2,3)):
                (ax,ay,az),(bx,by,bz),(cx,cy,cz)=[s[i] for i in tri]
                den=(by-cy)*(ax-cx)+(cx-bx)*(ay-cy)
                if abs(den)<1e-9: continue
                lx,hx=max(0,int(min(ax,bx,cx))),min(W-1,int(max(ax,bx,cx))+1); ly,hy=max(0,int(min(ay,by,cy))),min(H-1,int(max(ay,by,cy))+1)
                X,Y=np.meshgrid(np.arange(lx,hx+1)+0.5,np.arange(ly,hy+1)+0.5)
                l0=((by-cy)*(X-cx)+(cx-bx)*(Y-cy))/den; l1=((cy-ay)*(X-cx)+(ax-cx)*(Y-cy))/den; l2=1-l0-l1
                d=l0*az+l1*bz+l2*cz
                sub=zb[ly:hy+1,lx:hx+1]; ok=(l0>=-1e-6)&(l1>=-1e-6)&(l2>=-1e-6)&(d>sub)
                if not ok.any(): continue
                U=sum(l*uv[i][0] for l,i in zip((l0,l1,l2),tri))[ok]; V=sum(l*uv[i][1] for l,i in zip((l0,l1,l2),tri))[ok]
                col=t[np.clip((V/16*63).round().astype(int),0,63),np.clip((U/16*63).round().astype(int),0,63)]
                sub[ok]=d[ok]; img[ly:hy+1,lx:hx+1][ok]=np.clip(col*shade,0,255)
draw('karambit','galaxy',(430,600),46,-28,shift=(10,8))
for dx,n in ((-0.72,'bali_handle_a'),(0.72,'bali_handle_b'),(0,'bali_blade')):
    draw(n,'fade',(990,610),41,-24,shift=(8,8),dx=dx)
draw('dagger','crimson',(1500,610),43,-24,shift=(8,9.5))
for i,s in enumerate(('emerald','gold','steel')):
    draw('karambit',s,(330+i*600,1060),19,-70,shift=(9,8))
out=Image.fromarray(img.astype(np.uint8)).resize((1200,800),Image.LANCZOS)
out.save('/tmp/knife-preview.png')
