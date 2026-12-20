"""Generator maskot ZR (gaya anime cel-shaded, warna datar).
Jalankan: python3 tools_mascot_generator.py  -> menulis drawable + preview.svg
"""
import os
HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "app/src/main/res/drawable/")

def f(n):
    return ("%.2f" % n).rstrip("0").rstrip(".")
def ell(cx, cy, rx, ry):
    return f"M{f(cx-rx)},{f(cy)} a{f(rx)},{f(ry)} 0 1,0 {f(2*rx)},0 a{f(rx)},{f(ry)} 0 1,0 {f(-2*rx)},0 z"
def circ(cx, cy, r): return ell(cx, cy, r, r)
def mx(d):
    """cermin horizontal terhadap x=54 untuk path yang memakai perintah absolut M/C/L/Q/A."""
    import re
    out = []
    for tok in re.findall(r"[MLCQAZ][^MLCQAZ]*|Z", d):
        c = tok[0]
        nums = [float(x) for x in re.findall(r"-?\d+\.?\d*", tok[1:])]
        if c == "Z": out.append("Z"); continue
        if c == "A":
            rx, ry, rot, la, sw, x, y = nums
            out.append(f"A{f(rx)},{f(ry)} {f(rot)} {int(la)} {int(1-sw)} {f(108-x)},{f(y)}")
        else:
            pts = [f(108 - nums[i]) + "," + f(nums[i+1]) for i in range(0, len(nums), 2)]
            out.append(c + " ".join(pts))
    return "".join(out)

INK = "#1B1F3A"; HAIR = "#262C55"; HAIR_D = "#171B38"; HAIR_L = "#5560B0"
MINT = "#6BF0A6"; MINT_D = "#1FBF7A"; SKIN = "#FFE4D5"; SKIN_D = "#F2BDA6"
IRIS_T = "#0F6B3A"; IRIS_B = "#45D894"; WHITE = "#FFFFFF"; REC = "#FF4A2B"

# (path, fill|None, stroke|None) stroke=(color,width,alpha)
S = []
def add(d, fill=None, stroke=None, a=1.0): S.append((d, fill, stroke, a))

# rambut belakang + helai samping
add("M22,60 C17,28 36,14 54,14 C72,14 91,28 86,60 C88,74 87,86 80,92 C79,82 77,72 75,64 L33,64 C31,72 29,82 28,92 C21,86 20,74 22,60 Z", HAIR_D, (INK, 1.2, 1))
# badan (hoodie)
add("M24,108 C24,95 37,89 54,89 C71,89 84,95 84,108 Z", MINT_D, (INK, 1.2, 1))
add("M24,108 C24,101 28,97 33,94 C34,100 36,105 38,108 Z", "#13955C")
add("M44,89.5 L54,99 L64,89.5", None, ("#F4FFF8", 2.4, 1))
add(circ(54, 103.5, 3.1), REC)
# leher
add("M48,80 L48,89 C50,92 58,92 60,89 L60,80 Z", SKIN_D, (INK, 1.0, 1))
# wajah
add("M30,58 C30,44 40,38 54,38 C68,38 78,44 78,58 C78,72 68,84.5 54,84.5 C40,84.5 30,72 30,58 Z", SKIN, (INK, 1.2, 1))
add("M31,62 C32,74 41,83 54,83.5 C46,80 38,74 36,64 Z", SKIN_D, None, .55)
# pipi merona
add(ell(36.5, 71, 4.2, 2.3), "#FF8FA0", None, .55)
add(ell(71.5, 71, 4.2, 2.3), "#FF8FA0", None, .55)
# mata (kiri m=1, kanan m=-1)
def eye(cx, m):
    X = lambda o: f(cx + m * o)
    add(ell(cx, 63.5, 6.6, 8.2), WHITE)
    add(ell(cx, 64.3, 5.0, 6.7), IRIS_B)
    add(f"M{X(-5)},64.3 A5,6.7 0 0 {1 if m == 1 else 1} {X(5)},64.3 Z", IRIS_T)
    add(ell(cx, 65.3, 2.3, 3.6), "#0A1226")
    add(circ(cx + 2.3, 60.2, 2.0), WHITE)
    add(circ(cx - 2.3, 68.2, 1.1), WHITE, None, .95)
    add(f"M{X(-7.2)},61 C{X(-7)},55.5 {X(-3.5)},54.4 {X(0)},54.5 C{X(4)},54.6 {X(6.6)},56.4 {X(7.4)},60.2", None, (INK, 2.3, 1))
    add(f"M{X(-7.2)},61 L{X(-8.8)},59.4", None, (INK, 1.6, 1))
eye(43, 1)
eye(65, -1)
# mulut kecil
add("M50.6,74.2 Q54,77.6 57.4,74.2", None, ("#9C4747", 1.4, 1))
# poni
add("M26,60 C24,34 40,24 54,24 C68,24 84,34 82,60 C79,52 77,48 73,43 C71,51 67,55 62.5,55 C60.5,49 58,44 54,40 C50,44 47.5,49 45.5,55 C41,55 37,51 35,43 C31,48 29,52 26,60 Z", HAIR, (INK, 1.2, 1))
add("M33,36 C39,30 47,28 56,28", None, (HAIR_L, 2.4, .9))
add("M63,26 C72,30 79,39 80.5,56 C77,50 74.5,46.5 71.5,43 C71.5,37 69,30.5 63,26 Z", MINT)
add("M54,25 C49,15 55,8.5 63,11 C58,13 57.5,18 59.5,25 Z", HAIR, (INK, 1.0, 1))
# headphone
add("M24.5,60 C21,18 87,18 83.5,60", None, (INK, 6.2, 1))
add("M24.5,60 C21,18 87,18 83.5,60", None, ("#F4F7F3", 3.8, 1))
add(ell(25, 63, 6.4, 9.4), "#F4F7F3", (INK, 1.3, 1))
add(ell(83, 63, 6.4, 9.4), "#F4F7F3", (INK, 1.3, 1))
add(ell(25, 63, 3.4, 5.6), "#2B3158")
add(ell(83, 63, 3.4, 5.6), "#2B3158")
add(circ(83, 63, 2.2), REC)
add(circ(25, 63, 1.5), MINT)

HEAD = ('<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp" android:height="108dp"\n'
        '    android:viewportWidth="108" android:viewportHeight="108">\n')

def paths(ind="    "):
    out = ""
    for d, fill, stroke, a in S:
        t = f'{ind}<path android:pathData="{d}"'
        t += f' android:fillColor="{fill}"' if fill else ' android:fillColor="#00000000"'
        if fill and a != 1: t += f' android:fillAlpha="{a}"'
        if stroke:
            c, w, sa = stroke
            t += (f' android:strokeColor="{c}" android:strokeWidth="{w}"'
                  ' android:strokeLineCap="round" android:strokeLineJoin="round"')
            if sa != 1 or (not fill and a != 1): t += f' android:strokeAlpha="{sa if sa != 1 else a}"'
        out += t + " />\n"
    return out

def write(name, txt):
    with open(RES + name, "w") as fh: fh.write(txt)

write("ic_mascot.xml", HEAD + paths() + "</vector>\n")
write("ic_launcher_foreground.xml", HEAD +
      '    <group android:scaleX="0.72" android:scaleY="0.72" android:translateX="15.1" android:translateY="14">\n' +
      paths("        ") + "    </group>\n</vector>\n")
write("ic_launcher_bg.xml", HEAD +
      '    <path android:pathData="M0,0 h108 v108 h-108 z" android:fillColor="#0E1F17" />\n'
      '    <path android:pathData="M54,18 a36,36 0 1,0 0.01,0 z" android:fillColor="#1F7A52" />\n'
      '    <path android:pathData="M54,26 a28,28 0 1,0 0.01,0 z" android:fillColor="#6BF0A6" />\n'
      "</vector>\n")

# preview
body = ""
for d, fill, stroke, a in S:
    at = f'fill="{fill}" fill-opacity="{a}"' if fill else 'fill="none"'
    if stroke:
        c, w, sa = stroke
        at += f' stroke="{c}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round" stroke-opacity="{sa}"'
    body += f'<path d="{d}" {at}/>'
open(os.path.join(HERE, "preview.svg"), "w").write(
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="432" height="432">'
    '<rect width="108" height="108" fill="#0E1F17"/><circle cx="54" cy="54" r="36" fill="#1F7A52"/>'
    '<circle cx="54" cy="54" r="28" fill="#6BF0A6"/>' + body + "</svg>")
print("ok", len(S), "shapes")
