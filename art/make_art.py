#!/usr/bin/env python3
"""Draws every QUAZIX image that goes into the app. Needs gcc, rsvg-convert and Pillow.
Usage: python3 art/make_art.py <official source tree>   (writes into overlay/)"""
import glob, os, shutil, subprocess, sys, tempfile
from PIL import Image, ImageDraw
HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'overlay', 'TMessagesProj', 'src', 'main', 'res')
SRC = os.path.join(sys.argv[1], 'TMessagesProj', 'src', 'main', 'res')
TMP = tempfile.mkdtemp()
DENS = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}
subprocess.check_call(['gcc', '-O3', '-march=native', '-ffast-math', HERE + '/mark.c', '-o', TMP + '/mark', '-lm'])

def mark(size, bg, zoom):
    raw = subprocess.check_output([TMP + '/mark', str(size), str(int(bg)), str(zoom)])
    return Image.frombytes('RGBA', (size, size), raw)

def save(im, folder, name, q=92, lossless=False):
    d = os.path.join(RES, folder); os.makedirs(d, exist_ok=True)
    im.save(os.path.join(d, name + '.webp'), quality=q, lossless=lossless, method=6)

def tint(im, hue, sat):
    """Moves the fire colors to another hue; hue None is grayscale."""
    a = im.getchannel('A'); h, s, v = im.convert('RGB').convert('HSV').split()
    if hue is None: s = s.point(lambda x: 0)
    else:
        h = h.point(lambda x: int(((x if x < 128 else x - 256) * .75 + hue / 360 * 255) % 256)); s = s.point(lambda x: int(x * sat))
    r = Image.merge('HSV', (h, s, v)).convert('RGB'); r.putalpha(a); return r

COLORS = {'fire': None, 'gold': (26, .72), 'ice': (182, .85), 'pink': (308, .82), 'acid': (88, .9), 'eclipse': (None, 0)}
FILES = {'': 'fire', '6_': 'gold', '4_': 'ice', '3_': 'pink', '5_': 'acid', '2_': 'eclipse'}
full = mark(1024, 1, 1.12)          # legacy icons: the whole square is visible
fore = mark(1024, 1, 1.12 * 72 / 108)  # adaptive icons: only the middle 72 of 108dp is
previews = []
for name, t in COLORS.items():
    f1, f2 = (full, fore) if t is None else (tint(full, *t), tint(fore, *t))
    previews.append(f1)
    n = [k for k, v in FILES.items() if v == name][0]
    base = 'ic_launcher' if n == '' else 'icon_%slauncher' % n
    for den, s in DENS.items():
        save(f2.convert('RGB').resize((int(108 * s),) * 2, Image.LANCZOS), 'mipmap-' + den, 'quazix_fg_' + name)
        px = int(48 * s)
        for suffix, r in (('', .22), ('_round', .5)):
            m = Image.new('L', (px * 4,) * 2); pad = px * 4 * .04
            ImageDraw.Draw(m).rounded_rectangle((pad, pad, px * 4 - pad, px * 4 - pad), radius=(px * 4 - 2 * pad) * r, fill=255)
            i = f1.resize((px, px), Image.LANCZOS); i.putalpha(m.resize((px, px), Image.LANCZOS))
            save(i, 'mipmap-' + den, base + suffix)
    d = os.path.join(RES, 'mipmap-anydpi-v26'); os.makedirs(d, exist_ok=True)
    for suffix in ('', '_round'):
        open(os.path.join(d, base + suffix + '.xml'), 'w').write('''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/quazix_icon_bg" />
    <foreground android:drawable="@mipmap/quazix_fg_%s" />
    <monochrome android:drawable="@mipmap/quazix_mono" />
</adaptive-icon>
''' % name)

MONO = '''<svg xmlns="http://www.w3.org/2000/svg" viewBox="%s" width="1024" height="1024"><defs>
<path id="b" d="M23 46 A29 29 0 1 1 52 75 H29 Q23 75 23 69 Z"/>
<g id="r" transform="translate(52 47) rotate(20)"><ellipse rx="46" ry="12"/></g>
<g id="f" transform="translate(52 47) rotate(20)"><path d="M46 0 A46 12 0 0 1 -46 0"/></g>
<mask id="m1"><rect x="-60" y="-60" width="240" height="240" fill="#fff"/><use href="#b" fill="#000" stroke="#000" stroke-width="7"/></mask>
<mask id="m2"><rect x="-60" y="-60" width="240" height="240" fill="#fff"/><use href="#f" fill="none" stroke="#000" stroke-width="17"/></mask></defs>
<g mask="url(#m1)"><use href="#r" fill="none" stroke="#fff" stroke-width="7"/></g>
<g mask="url(#m2)"><use href="#b" fill="#fff"/></g>
<use href="#f" fill="none" stroke="#fff" stroke-width="7" stroke-linecap="round"/></svg>'''
def mono(box):
    open(TMP + '/m.svg', 'w').write(MONO % box)
    subprocess.check_call(['rsvg-convert', TMP + '/m.svg', '-o', TMP + '/m.png']); return Image.open(TMP + '/m.png').convert('RGBA')
small, wide = mono('2 0 100 100'), mono('-48 -51 200 200')
for den, s in DENS.items():
    save(wide.resize((int(108 * s),) * 2, Image.LANCZOS), 'mipmap-' + den, 'quazix_mono', lossless=True)
    if den != 'xxxhdpi':
        save(small.resize((int(24 * s),) * 2, Image.LANCZOS), 'drawable-' + den, 'notification', lossless=True)

# contact/call badge, terms screen, intro
for den, s in DENS.items():
    save(Image.open(os.path.join(RES, 'mipmap-' + den, 'ic_launcher_round.webp')), 'drawable-' + den, 'ic_launcher_dr')
def disc(px):
    i = mark(px, 1, 1.02); m = Image.new('L', (px * 2,) * 2)
    ImageDraw.Draw(m).ellipse((2, 2, px * 2 - 3, px * 2 - 3), fill=255); i.putalpha(m.resize((px, px), Image.LANCZOS)); return i
sphere = disc(600)
save(sphere, 'drawable-nodpi', 'quazix_sphere')
for den, s in list(DENS.items())[:4]:
    save(sphere.resize((int(86 * s),) * 2, Image.LANCZOS), 'drawable-' + den, 'logo_middle')
    save(Image.new('RGBA', (int(82 * s), int(74 * s))), 'drawable-' + den, 'intro_tg_plane', lossless=True)
save(mark(720, 0, 1.0), 'drawable-nodpi', 'quazix_mark')
save(mark(960, 0, 1.0 * 192 / 320), 'drawable-nodpi', 'tg_splash_320')
d = os.path.join(RES, 'drawable'); os.makedirs(d, exist_ok=True)
open(d + '/quazix_icon_bg.xml', 'w').write('''<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#0D080A" />
</shape>
''')
WORD = [('M25.5,12.5 a18,18 0 1,0 0.02,0 Z M25,31 L46,51', 0), ('M60,9.5 V33 a16,16 0 0,0 32,0 V9.5', 0), ('M104,51.5 L123,13 L142,51.5', 0),
        ('M153,12.75 H188 L156,48.25 H190', 0), ('M206,9.5 V51.5', 0), ('M221,9.5 L258,51.5 M258,9.5 L221,51.5', 0)]
for name, w, h in (('telegram_logo_2', '90dp', '20.408922dp'), ('telegram_logo', '115dp', '26.08dp')):
    body = ''.join('    <path android:strokeColor="#FFFFFFFF" android:strokeWidth="6.5" android:strokeLineJoin="miter" android:strokeMiterLimit="8" android:pathData="%s" />\n' % p for p, _ in WORD)
    open('%s/%s.xml' % (d, name), 'w').write('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:height="%s" android:viewportHeight="61" android:viewportWidth="269" android:width="%s">\n%s</vector>\n' % (h, w, body))
open(TMP + '/w.svg', 'w').write('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 269 61" width="1076" height="244"><rect width="269" height="61" fill="#120c0e"/>' + ''.join('<path d="%s" fill="none" stroke="#ff9a45" stroke-width="6.5" stroke-miterlimit="8"/>' % p for p, _ in WORD) + '</svg>')
subprocess.check_call(['rsvg-convert', TMP + '/w.svg', '-o', TMP + '/w.png'])
if len(sys.argv) > 2:
    s = Image.new('RGB', (1500, 900), (60, 60, 64)); x = 10
    for p in previews: s.paste(p.convert('RGB').resize((240, 240)), (x, 10)); x += 248
    s.paste(small.resize((240, 240)), (10, 270), small.resize((240, 240))); s.paste(small.resize((48, 48), 1), (270, 270), small.resize((48, 48), 1)); s.paste(small.resize((24, 24), 1), (330, 270), small.resize((24, 24), 1))
    s.paste(wide.resize((240, 240)), (400, 270), wide.resize((240, 240))); s.paste(sphere.resize((240, 240)), (660, 270), sphere.resize((240, 240)))
    s.paste(Image.open(TMP + '/w.png'), (10, 540)); s.paste(fore.convert('RGB').resize((240, 240)), (920, 270)); s.save(sys.argv[2])
shutil.rmtree(TMP)
