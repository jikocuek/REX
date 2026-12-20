import math
def f(n): 
    s=("%.2f"%n).rstrip('0').rstrip('.')
    return s
def ell(cx,cy,rx,ry): return f"M{f(cx-rx)},{f(cy)} a{f(rx)},{f(ry)} 0 1,0 {f(2*rx)},0 a{f(rx)},{f(ry)} 0 1,0 {f(-2*rx)},0 z"
def circ(cx,cy,r): return ell(cx,cy,r,r)
def S(c,a=1): return ("solid",c,a)
def R(cx,cy,r,stops): return ("radial",cx,cy,r,stops)
def L(x1,y1,x2,y2,stops): return ("linear",x1,y1,x2,y2,stops)

HAIR=R(44,34,46,[(0,"#6479B8"),(.5,"#2C3760"),(1,"#121830")])
HAIR2=R(48,26,40,[(0,"#6F85C6"),(.55,"#313E6C"),(1,"#1A2142")])
SKIN=R(46,48,34,[(0,"#FFF5EC"),(.6,"#F9D7C2"),(1,"#E8AC92")])
CUP=R(24,54,12,[(0,"#FFFFFF"),(.6,"#C4CBC5"),(1,"#7E8780")])
CUP2=R(82,54,12,[(0,"#FFFFFF"),(.6,"#C4CBC5"),(1,"#7E8780")])
IRL=R(44,57,8,[(0,"#B5FFD8"),(.5,"#35CC8E"),(1,"#0F6B3A")])
IRR=R(64,57,8,[(0,"#B5FFD8"),(.5,"#35CC8E"),(1,"#0F6B3A")])
BODY=R(44,92,42,[(0,"#FFFFFF"),(.6,"#DCE8DF"),(1,"#9DB8A5")])
MINT=L(66,24,82,50,[(0,"#D5FFE5"),(1,"#3FD08F")])

# (path, fill, stroke) ; stroke=(color,width,alpha,cap) or None
shapes=[
 (ell(20,72,9,21),HAIR,None),(ell(88,72,9,21),HAIR,None),
 (ell(54,54,31,33),HAIR,None),
 ("M28,108 C28,92 38,86 54,86 C70,86 80,92 80,108 Z",BODY,None),
 (ell(54,84,6.5,5),S("#E3AF97"),None),
 ("M45,87 L54,99 L63,87",("none",),("#0F6B3A",2.6,1,"round")),
 (circ(54,103,3.2),S("#FF4A2B"),None),
 (ell(54,58,23,22),SKIN,None),
 (ell(38,67,4.6,2.4),S("#FF8FA0",.55),None),(ell(70,67,4.6,2.4),S("#FF8FA0",.55),None),
 (ell(44,60,5.8,7.2),S("#161B33"),None),(ell(64,60,5.8,7.2),S("#161B33"),None),
 (ell(44,61.2,4.4,5.8),IRL,None),(ell(64,61.2,4.4,5.8),IRR,None),
 (ell(44,62,1.9,3),S("#0A1020"),None),(ell(64,62,1.9,3),S("#0A1020"),None),
 (circ(42.2,57.6,2),S("#FFFFFF"),None),(circ(62.2,57.6,2),S("#FFFFFF"),None),
 (circ(46,64,1),S("#FFFFFF",.9),None),(circ(66,64,1),S("#FFFFFF",.9),None),
 ("M37.5,56 Q44,51.5 50.5,55.5",("none",),("#121830",1.8,1,"round")),
 ("M57.5,55.5 Q64,51.5 70.5,56",("none",),("#121830",1.8,1,"round")),
 ("M51,70.5 Q54,73.5 57,70.5",("none",),("#B5544A",1.4,1,"round")),
 ("M23,56 C21,31 38,21 54,21 C70,21 87,31 85,56 C80,46 75,41 70,37 C66,45 58,47 54,38 C50,47 42,45 38,37 C33,41 28,46 23,56 Z",HAIR2,None),
 ("M66,25 C75,29 81,38 83,52 C79,45 75,41 70,37 C70,32 69,28 66,25 Z",MINT,None),
 ("M33,33 C39,27 47,24 56,24",("none",),("#FFFFFF",2.6,.35,"round")),
 ("M25,57 C23,22 85,22 83,57",("none",),("#2A2F2B",3.8,1,"round")),
 ("M28,44 C34,30 50,26 62,27",("none",),("#FFFFFF",1.2,.25,"round")),
 (ell(25,59,6.6,8.8),CUP,None),(ell(83,59,6.6,8.8),CUP2,None),
 (ell(25,59,3.6,5.2),S("#3A403B"),None),(ell(83,59,3.6,5.2),S("#3A403B"),None),
 (circ(83,59,2.1),S("#FF4A2B"),None),
 ("M30,28 h14 a2,2 0 0 1 2,2 v10 a2,2 0 0 1 -2,2 h-14 a2,2 0 0 1 -2,-2 v-10 a2,2 0 0 1 2,-2 z",S("#0F6B3A"),("#9EF5B0",.8,1,"round")),
 ("M32.5,32 H41.5 L32.5,38 H41.5",("none",),("#F2EFE8",1.8,1,"round")),
]

def xml_fill(fill,pre):
    if fill[0]=="none": return ""
    if fill[0]=="solid":
        a=f' android:fillAlpha="{fill[2]}"' if fill[2]!=1 else ""
        return f' android:fillColor="{fill[1]}"{a}'
    return None
def grad_xml(fill, ind):
    if fill[0]=="radial":
        _,cx,cy,r,st=fill
        g=f'<gradient android:type="radial" android:centerX="{cx}" android:centerY="{cy}" android:gradientRadius="{r}">'
    else:
        _,x1,y1,x2,y2,st=fill
        g=f'<gradient android:type="linear" android:startX="{x1}" android:startY="{y1}" android:endX="{x2}" android:endY="{y2}">'
    items="".join(f'<item android:offset="{o}" android:color="{c}"/>' for o,c in st)
    return f'{ind}<aapt:attr name="android:fillColor">\n{ind}    {g}{items}</gradient>\n{ind}</aapt:attr>\n'

def vector_paths(ind="    "):
    out=""
    for d,fill,stroke in shapes:
        attrs=f'android:pathData="{d}"'
        inner=""
        if fill[0]=="solid":
            attrs+=f' android:fillColor="{fill[1]}"'
            if fill[2]!=1: attrs+=f' android:fillAlpha="{fill[2]}"'
        elif fill[0]=="none":
            attrs+=' android:fillColor="#00000000"'
        else:
            inner=grad_xml(fill,ind+"    ")
        if stroke:
            c,w,a,cap=stroke
            attrs+=f' android:strokeColor="{c}" android:strokeWidth="{w}" android:strokeLineCap="{cap}" android:strokeLineJoin="round"'
            if a!=1: attrs+=f' android:strokeAlpha="{a}"'
        if inner: out+=f'{ind}<path {attrs}>\n{inner}{ind}</path>\n'
        else: out+=f'{ind}<path {attrs} />\n'
    return out

HEAD='<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    xmlns:aapt="http://schemas.android.com/aapt"\n    android:width="108dp" android:height="108dp"\n    android:viewportWidth="108" android:viewportHeight="108">\n'
res="/home/claude/ZR/app/src/main/res/drawable/"
open(res+"ic_mascot.xml","w").write(HEAD+vector_paths()+"</vector>\n")
open(res+"ic_launcher_foreground.xml","w").write(HEAD+'    <group android:scaleX="0.8" android:scaleY="0.8" android:translateX="10.8" android:translateY="9">\n'+vector_paths("        ")+"    </group>\n</vector>\n")
open(res+"ic_launcher_bg.xml","w").write(HEAD+'''    <path android:pathData="M0,0 h108 v108 h-108 z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="radial" android:centerX="54" android:centerY="40" android:gradientRadius="82">
                <item android:offset="0" android:color="#B8FFCB"/><item android:offset="0.55" android:color="#3DBE7A"/><item android:offset="1" android:color="#0F6B3A"/>
            </gradient>
        </aapt:attr>
    </path>
</vector>
''')
# SVG preview
defs="";body="";n=0
for d,fill,stroke in shapes:
    fa=""
    if fill[0]=="solid": fa=f'fill="{fill[1]}" fill-opacity="{fill[2]}"'
    elif fill[0]=="none": fa='fill="none"'
    else:
        n+=1
        if fill[0]=="radial":
            _,cx,cy,r,st=fill
            defs+=f'<radialGradient id="g{n}" gradientUnits="userSpaceOnUse" cx="{cx}" cy="{cy}" r="{r}">'
        else:
            _,x1,y1,x2,y2,st=fill
            defs+=f'<linearGradient id="g{n}" gradientUnits="userSpaceOnUse" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}">'
        defs+="".join(f'<stop offset="{o}" stop-color="{c}"/>' for o,c in st)+("</radialGradient>" if fill[0]=="radial" else "</linearGradient>")
        fa=f'fill="url(#g{n})"'
    sa=""
    if stroke:
        c,w,a,cap=stroke; sa=f'stroke="{c}" stroke-width="{w}" stroke-opacity="{a}" stroke-linecap="{cap}" stroke-linejoin="round"'
    body+=f'<path d="{d}" {fa} {sa}/>'
svg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="432" height="432"><defs><radialGradient id="bg" gradientUnits="userSpaceOnUse" cx="54" cy="40" r="82"><stop offset="0" stop-color="#B8FFCB"/><stop offset=".55" stop-color="#3DBE7A"/><stop offset="1" stop-color="#0F6B3A"/></radialGradient>{defs}</defs><rect width="108" height="108" fill="url(#bg)"/>{body}</svg>'
open("preview.svg","w").write(svg)
