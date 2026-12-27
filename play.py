"""Read-only Android capture and local validation for Trail."""
from io import BytesIO
from math import isfinite
import subprocess
from PIL import Image


def capture():
    def adb(*args):
        return subprocess.check_output(['adb', *args], timeout=12)

    def check_focus():
        lines = adb('shell', 'dumpsys', 'window', 'windows').splitlines()
        if not any(b'mCurrentFocus=' in line and b'com.miHoYo.GenshinImpact/' in line for line in lines):
            raise ValueError('Global Genshin client must be in the foreground')

    check_focus()
    image = Image.open(BytesIO(adb('exec-out', 'screencap', '-p'))).convert('RGB')
    check_focus()
    if image.width <= image.height:
        raise ValueError('Landscape screen required')
    return image


def signature(image):
    w, h = image.size
    area = image.crop((round(w/8), round(h/6), round(w*7/8), round(h*5/6)))
    return list(area.convert('L').resize((24, 12), Image.Resampling.BOX).tobytes())


def valid(a):
    if len(a) != 288 or any(type(x) is not int or not 0 <= x <= 255 for x in a):
        return False
    mean = sum(a)/288
    return sum((x-mean)**2 for x in a)/288 >= 196


def similar(a,b):
    return valid(a) and valid(b) and sum(abs(x-y) for x,y in zip(a,b)) <= 14*288


def matches(im, s, aspect):
    if abs(im.width/im.height/aspect-1) > .02 or not similar(s['reference'], signature(im)):
        return False
    if 'patch' not in s:
        return True
    u,v = s['points'][0]
    x,y = int(u*320+.5),int(v*180+.5)
    small = im.convert('L').resize((320,180), Image.Resampling.BOX)
    return similar(s['patch'],list(small.crop((x-12,y-6,x+12,y+6)).tobytes()))


def actions(route):
    end=0
    if not route['steps']:
        raise ValueError('Empty route')
    for i,s in enumerate(route['steps'],1):
        a,b=s['points']
        if any(len(p)!=2 or any(not 0<=x<1 for x in p) for p in (a,b)):
            raise ValueError(f'Invalid coordinates at {i}')
        if not isfinite(s['t']) or s['t']<end or type(s['ms']) is not int or not 1<=s['ms']<=10000:
            raise ValueError(f'Invalid timing at {i}')
        if not valid(s['reference']) or ('patch' in s and not valid(s['patch'])):
            raise ValueError(f'Unclear frame at {i}')
        if s.get('mode') not in (None,'','combat','puzzle'):
            raise ValueError('Unknown gesture mode')
        if s.get('mode')=='combat' and (s['ms']>500 or sum((x-y)**2 for x,y in zip(a,b))>.0004):
            raise ValueError('Combat requires a short tap')
        end=s['t']+s['ms']/1000
        if s.get('mode') or 'result' in s:
            if not valid(s['result']) or sum(abs(x-y) for x,y in zip(s['reference'],s['result']))<25*288:
                raise ValueError(f'Insufficiently distinct result at {i}')
            if not isfinite(s['resultTime']) or s['resultTime']<end:
                raise ValueError(f'Invalid result time at {i}')
            end=s['resultTime']
