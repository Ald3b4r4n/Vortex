# Gera todos os ícones do Vortex (Android, Windows, Linux). Uso: python3 tools/make_icons.py
import cairo, math, sys, os
import numpy as np
from PIL import Image
STOPS=[(0.0,(0x22,0xD3,0xEE)),(0.36,(0x7C,0x5C,0xFF)),(0.70,(0xF4,0x72,0xB6)),(1.0,(0x22,0xD3,0xEE))]
def lut():
    t=np.linspace(0,1,1024); out=np.zeros((1024,3))
    for (a,ca),(b,cb) in zip(STOPS,STOPS[1:]):
        m=(t>=a)&(t<=b); f=((t[m]-a)/(b-a))[:,None]
        out[m]=np.array(ca)+(np.array(cb)-np.array(ca))*f
    return out
LUT=lut()
def rounded(ctx,x,y,w,h,r):
    ctx.new_sub_path()
    ctx.arc(x+w-r,y+r,r,-math.pi/2,0); ctx.arc(x+w-r,y+h-r,r,0,math.pi/2)
    ctx.arc(x+r,y+h-r,r,math.pi/2,math.pi); ctx.arc(x+r,y+r,r,math.pi,1.5*math.pi); ctx.close_path()
def to_np(surf):
    S=surf.get_width(); a=np.ndarray((S,S,4),np.uint8,surf.get_data()).copy().astype(np.float32)/255
    return a  # BGRA premultiplied
def bg(S,shape):
    surf=cairo.ImageSurface(cairo.FORMAT_ARGB32,S,S); ctx=cairo.Context(surf)
    if shape is None: return to_np(surf)
    if shape=='square': rounded(ctx,0,0,S,S,S*0.22)
    elif shape=='circle': ctx.arc(S/2,S/2,S/2,0,2*math.pi)
    else: ctx.rectangle(0,0,S,S)
    ctx.clip()
    g=cairo.LinearGradient(0,0,S,S); g.add_color_stop_rgb(0,0x1A/255,0x20/255,0x42/255); g.add_color_stop_rgb(1,0x05/255,0x07/255,0x10/255)
    ctx.set_source(g); ctx.paint()
    glow=cairo.RadialGradient(S*0.5,S*0.5,0,S*0.5,S*0.5,S*0.56)
    glow.add_color_stop_rgba(0,0x7C/255,0x5C/255,0xFF/255,0.38); glow.add_color_stop_rgba(1,0x7C/255,0x5C/255,0xFF/255,0)
    ctx.set_source(glow); ctx.paint()
    return to_np(surf)
def over(dst,rgb,alpha):
    # dst BGRA premult; rgb HxWx3 (RGB 0..1), alpha HxW
    a=alpha[...,None]
    src=np.concatenate([rgb[...,::-1]*a,a],axis=2)
    return src+dst*(1-a)
def render(S,shape,path,scale=0.66,rot=-35):
    img=bg(S,shape)
    cx=cy=S/2; s=S*scale; stroke=s*0.085
    yy,xx=np.mgrid[0:S,0:S]+0.5
    ang=(np.degrees(np.arctan2(yy-cy,xx-cx)))%360
    for i in range(4):
        r=(s/2-stroke/2)*(1-i*0.22); sweep=250-i*25; start=(i*70+rot)%360; w=stroke*(1-i*0.12)
        m=cairo.ImageSurface(cairo.FORMAT_A8,S,S); c=cairo.Context(m)
        c.set_line_width(w); c.set_line_cap(cairo.LINE_CAP_ROUND)
        c.arc(cx,cy,r,math.radians(start),math.radians(start+sweep)); c.stroke()
        stride=m.get_stride(); mask=np.ndarray((S,stride),np.uint8,m.get_data())[:, :S].astype(np.float32)/255
        rel=((ang-start)%360)/sweep  # 0 at tail start, 1 at head
        rel=np.where(rel>1.08, 0.0, np.clip(rel,0,1))
        alpha=mask*(0.30+0.70*rel**0.8)
        col=LUT[(((ang-rot)%360)/360*1023).astype(int)]/255
        img=over(img,col,alpha)
    # core glow
    d=np.hypot(xx-cx,yy-cy)/(s*0.17)
    core=np.clip(1-d,0,1)**1.6
    corecol=np.stack([0.13+0.87*np.clip(1-d*1.6,0,1),0.83+0.17*np.clip(1-d*1.6,0,1),0.93+0.07*np.clip(1-d*1.6,0,1)],axis=2)
    img=over(img,corecol,core)
    # unpremultiply to RGBA
    a=img[...,3:4]; rgb=np.where(a>0,img[...,:3]/np.maximum(a,1e-6),0)[...,::-1]
    out=(np.concatenate([rgb,a],axis=2)*255).clip(0,255).astype(np.uint8)
    Image.fromarray(out,'RGBA').save(path)

if __name__ == '__main__':
    import os
    R = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    os.makedirs('/tmp/vortex-icons', exist_ok=True)
    os.chdir('/tmp/vortex-icons')
    render(1024, 'square', 'master.png')
    render(1024, 'circle', 'master_round.png')
    render(1024, None, 'master_fg.png', scale=0.42)
    m = Image.open('master.png'); mr = Image.open('master_round.png'); fg = Image.open('master_fg.png')
    for d, f in {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}.items():
        p = f'{R}/android/src/main/res/mipmap-{d}'; os.makedirs(p, exist_ok=True)
        s = int(48 * f)
        m.resize((s, s), Image.LANCZOS).save(f'{p}/ic_launcher.png')
        mr.resize((s, s), Image.LANCZOS).save(f'{p}/ic_launcher_round.png')
        fs = int(108 * f); fg.resize((fs, fs), Image.LANCZOS).save(f'{p}/ic_launcher_foreground.png')
    for d in ('desktop/icons', 'desktop/src/main/resources', 'docs'):
        os.makedirs(f'{R}/{d}', exist_ok=True)
    m.resize((512, 512), Image.LANCZOS).save(f'{R}/desktop/icons/vortex.png')
    m.resize((256, 256), Image.LANCZOS).save(f'{R}/desktop/src/main/resources/vortex.png')
    m.resize((256, 256), Image.LANCZOS).save(f'{R}/docs/icon.png')
    m.resize((256, 256), Image.LANCZOS).save(f'{R}/desktop/icons/vortex.ico',
        sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
    print('ícones gerados')
