"""Chroma-key magenta (#FF00FF) sprite sources -> alpha PNGs in drawable-nodpi.
Keying: alpha from magenta-ness (min(R,B) high, G low). Feathered edge + despill."""
from PIL import Image
import numpy as np, glob, os, sys

def key(im):
    a = np.asarray(im.convert('RGB')).astype(np.int32)
    r, g, b = a[...,0], a[...,1], a[...,2]
    # magenta-ness: how close to (255,0,255)
    m = np.minimum(r, b) - g          # high for magenta, low elsewhere
    alpha = np.clip((170 - m) * 4, 0, 255).astype(np.uint8)
    # fully magenta -> 0, clearly not -> 255
    out = np.dstack([a.astype(np.uint8), alpha])
    # despill: on semi-transparent edge pixels, pull magenta tint down
    semi = (alpha > 0) & (alpha < 255)
    res = out.copy()
    avg = ((res[...,0].astype(np.int32) + res[...,2].astype(np.int32)) // 2)
    over = np.minimum(res[...,0], res[...,2]) > res[...,1]
    fix = semi & over
    res[...,0] = np.where(fix, np.minimum(res[...,0], res[...,1] + 40), res[...,0])
    res[...,2] = np.where(fix, np.minimum(res[...,2], res[...,1] + 40), res[...,2])
    return Image.fromarray(res, 'RGBA')

def bbox_alpha(im):
    al = np.asarray(im)[...,3]
    ys, xs = np.where(al > 12)
    return xs.min(), ys.min(), xs.max()+1, ys.max()+1

def split_sheet(path):
    im = Image.open(path)
    a = np.asarray(im.convert('RGB')).astype(np.int32)
    r,g,b = a[...,0], a[...,1], a[...,2]
    m = np.minimum(r,b) - g
    colHas = (m < 120).any(axis=0)
    runs = []
    inrun = False
    for x, v in enumerate(colHas):
        if v and not inrun: start = x; inrun = True
        if not v and inrun: runs.append((start, x)); inrun = False
    if inrun: runs.append((start, len(colHas)))
    # merge runs separated by tiny gaps (< 12 px)
    merged = []
    for s,e in runs:
        if merged and s - merged[-1][1] < 12: merged[-1] = (merged[-1][0], e)
        else: merged.append((s,e))
    print('column runs:', merged)
    return im, merged

os.makedirs('app/res/drawable-nodpi', exist_ok=True)

hero = glob.glob('assets-src/media-generation-hero-sheet-*.webp')[0]
im, runs = split_sheet(hero)
assert len(runs) == 4, f'expected 4 poses, got {len(runs)}'
names = ['hero_idle','hero_walk1','hero_walk2','hero_jump']
for (s,e), name in zip(runs, names):
    crop = im.crop((s, 0, e, im.height))
    k = key(crop)
    bb = bbox_alpha(k)
    k = k.crop(bb)
    # normalize: resize to height 256 keeping aspect
    k = k.resize((max(1, round(k.width * 256 / k.height)), 256), Image.LANCZOS)
    k.save(f'app/res/drawable-nodpi/{name}.png')
    print(name, k.size)

tw = glob.glob('assets-src/media-generation-turtle-walk-*.webp')[0]
k = key(Image.open(tw))
k = k.crop(bbox_alpha(k))
k = k.resize((max(1, round(k.width * 256 / k.height)), 256), Image.LANCZOS)
k.save('app/res/drawable-nodpi/turtle_walk.png')
print('turtle_walk', k.size)

shells = glob.glob('assets-src/media-generation-turtle-shell-*.webp')
if shells:
    k = key(Image.open(shells[0]))
    k = k.crop(bbox_alpha(k))
    k = k.resize((max(1, round(k.width * 256 / k.height)), 256), Image.LANCZOS)
    k.save('app/res/drawable-nodpi/turtle_shell.png')
    print('turtle_shell', k.size)
else:
    print('SHELL NOT PRESENT YET')

# ---- cast (added for the loading-screen cast) ----
for name in ['cast_bolt','cast_nova','cast_gearbeard','cast_vex']:
    hits = glob.glob(f'assets-src/media-generation-{name.replace("_","-")}-*.webp') or glob.glob(f'assets-src/*{name.split("_")[1]}*.webp')
    print(name, 'source:', hits)
    if hits:
        k = key(Image.open(hits[0]))
        k = k.crop(bbox_alpha(k))
        k = k.resize((max(1, round(k.width * 256 / k.height)), 256), Image.LANCZOS)
        k.save(f'app/res/drawable-nodpi/{name}.png')
        print(name, k.size)
