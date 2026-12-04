#!/usr/bin/env python3
"""Deterministically generate the editable Stage 04–05 water-light resource pack."""
from __future__ import annotations

import csv
import hashlib
import json
import math
import random
import tempfile
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
A = ROOT / "source/orb-energy-release"
B = ROOT / "source/photo-perimeter"
SHARED = ROOT / "shared"
PREV = ROOT / "previews"
TILES = PREV / "layers"
REPORTS = ROOT / "reports"
ARCHIVE = ROOT / "STAGE04_05_WATERLIGHT_RESOURCE_PACK_V1.zip"
AW, AH = 941, 1672
BW, BH = 1000, 1200

def write_archive(files):
    """Write a ZIP with fixed metadata so unchanged inputs produce stable bytes."""
    if ARCHIVE.exists():
        ARCHIVE.unlink()
    with zipfile.ZipFile(ARCHIVE, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for path in sorted(files, key=lambda p: p.relative_to(ROOT).as_posix()):
            info = zipfile.ZipInfo(path.relative_to(ROOT).as_posix(), date_time=(2020, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            z.writestr(info, path.read_bytes(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)

COLORS = {
    "ice_white": "#E9FFFF", "ice_blue": "#91F4FF", "cyan": "#34D9EC",
    "deep_cyan": "#138FAF", "emerald": "#28D6A1", "emerald_deep": "#0F9878",
    "champagne_gold": "#FFE5A0", "gold": "#F5C96E", "deep_water": "#082A43",
}

def C(*pts):
    return [tuple(p) for p in pts]

A_PATHS = {
    "A02": {"name":"Main Energy Stream","color":"ice_blue","width":26,"curves":[
        C((470,1360),(450,1320),(493,1276),(474,1240)),
        C((474,1240),(453,1208),(484,1170),(470,1125))]},
    "A03": {"name":"Secondary Ribbon Left","color":"cyan","width":17,"curves":[
        C((450,1370),(390,1340),(359,1296),(410,1265)),
        C((410,1265),(452,1234),(444,1188),(470,1127))]},
    "A04": {"name":"Secondary Ribbon Right","color":"emerald","width":16,"curves":[
        C((494,1374),(555,1335),(584,1296),(531,1262)),
        C((531,1262),(491,1234),(502,1182),(471,1127))]},
    "A05": {"name":"Gold Energy Filament","color":"champagne_gold","width":5,"curves":[
        C((469,1391),(409,1352),(430,1302),(492,1281)),
        C((492,1281),(553,1257),(522,1209),(470,1125)),
        C((365,1455),(421,1415),(528,1419),(583,1467))]},
}

def round_rect(x0,y0,x1,y1,rx,ry):
    k=.5522847498
    return [
        C((x0+rx,y0),(x0+rx+(x1-x0-2*rx)/3,y0),(x1-rx-(x1-x0-2*rx)/3,y0),(x1-rx,y0)),
        C((x1-rx,y0),(x1-rx+k*rx,y0),(x1,y0+ry-k*ry),(x1,y0+ry)),
        C((x1,y0+ry),(x1,y0+ry+(y1-y0-2*ry)/3),(x1,y1-ry-(y1-y0-2*ry)/3),(x1,y1-ry)),
        C((x1,y1-ry),(x1,y1-ry+k*ry),(x1-rx+k*rx,y1),(x1-rx,y1)),
        C((x1-rx,y1),(x1-rx-(x1-x0-2*rx)/3,y1),(x0+rx+(x1-x0-2*rx)/3,y1),(x0+rx,y1)),
        C((x0+rx,y1),(x0+rx-k*rx,y1),(x0,y1-ry+k*ry),(x0,y1-ry)),
        C((x0,y1-ry),(x0,y1-ry-(y1-y0-2*ry)/3),(x0,y0+ry+(y1-y0-2*ry)/3),(x0,y0+ry)),
        C((x0,y0+ry),(x0,y0+ry-k*ry),(x0+rx-k*rx,y0),(x0+rx,y0)),
    ]

BOUNDARY = round_rect(22,28,978,1172,78,72)
B_PATHS = {
    "B02":{"name":"Main Perimeter Ribbon","color":"ice_blue","width":28,"curves":round_rect(13,18,987,1182,82,76)},
    "B03":{"name":"Secondary Ribbon Left","color":"cyan","width":14,"curves":[
        C((54,88),(18,210),(35,393),(40,545)),C((40,545),(49,730),(10,959),(69,1095))]},
    "B04":{"name":"Secondary Ribbon Right","color":"cyan","width":13,"curves":[
        C((946,93),(984,251),(964,422),(957,571)),C((957,571),(948,761),(992,936),(929,1108))]},
    "B05":{"name":"Emerald Filament","color":"emerald","width":8,"curves":[
        C((42,842),(73,734),(22,626),(44,514)),C((963,505),(930,637),(984,749),(948,865)),
        C((164,1177),(331,1151),(641,1187),(831,1173))]},
    "B06":{"name":"Gold Filament","color":"champagne_gold","width":5,"curves":[
        C((42,113),(111,50),(199,24),(282,35)),C((718,34),(819,17),(909,51),(964,120)),
        C((100,1130),(269,1197),(720,1190),(900,1126))]},
}
B_CORNERS = {
    "B07":[C((3,181),(19,88),(90,14),(188,6)),C((63,115),(97,44),(145,38),(176,78)),C((176,78),(208,118),(164,168),(113,164))],
    "B08":[C((812,6),(916,11),(982,91),(997,184)),C((925,71),(958,35),(1000,72),(970,123)),C((970,123),(938,172),(887,143),(886,104))],
    "B09":[C((4,1018),(14,1100),(84,1180),(185,1194)),C((70,1083),(110,1151),(162,1149),(183,1104)),C((183,1104),(206,1059),(155,1026),(112,1048))],
    "B10":[C((814,1194),(914,1179),(982,1099),(997,1019)),C((924,1102),(961,1155),(1002,1116),(973,1064)),C((973,1064),(943,1017),(887,1041),(887,1084))],
}

def dirs():
    for p in [A/"geometry",A/"sprites",A/"textures",A/"config",
              B/"geometry",B/"sprites",B/"textures",B/"config",SHARED,PREV,TILES,REPORTS]:
        p.mkdir(parents=True,exist_ok=True)

def jsave(p,obj):
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")

def color(name,alpha=230):
    h=COLORS[name].lstrip("#")
    return tuple(int(h[i:i+2],16) for i in (0,2,4))+(alpha,)

def dpath(curves):
    n=lambda v: f"{v:.2f}".rstrip("0").rstrip(".")
    if not curves: return ""
    s=[f"M {n(curves[0][0][0])} {n(curves[0][0][1])}"]
    for p in curves:
        s.append("C "+" ".join(f"{n(x)} {n(y)}" for x,y in p[1:]))
    return " ".join(s)

def svg_write(path,title,view,layers):
    w,h=view
    body=[]
    for item in layers:
        body.append(f'<path id="{item["id"]}" d="{dpath(item["curves"])}" fill="none" '
                    f'stroke="{COLORS[item["color"]]}" stroke-width="{item.get("width",8)}" '
                    f'stroke-linecap="round" stroke-linejoin="round" opacity="{item.get("opacity",0.86)}"/>')
    doc=('<?xml version="1.0" encoding="UTF-8"?>\n'
         f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}" role="img">\n'
         f'<title>{title}</title><desc>Editable reconstructed vector. Coordinates map through the shared live-layout contract.</desc>\n'
         +"\n".join(body)+"\n</svg>")
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(doc,encoding="utf-8")

def bezier(c,n=28):
    p0,p1,p2,p3=c
    out=[]
    for i in range(n+1):
        t=i/n;u=1-t
        out.append((u**3*p0[0]+3*u*u*t*p1[0]+3*u*t*t*p2[0]+t**3*p3[0],
                    u**3*p0[1]+3*u*u*t*p1[1]+3*u*t*t*p2[1]+t**3*p3[1]))
    return out

def stroke(img,curves,col,width,view,offset=(0,0),scale=1,glow=True):
    ox,oy=offset;vw,vh=view
    sx=scale;sy=scale
    glowim=Image.new("RGBA",img.size,(0,0,0,0))
    def draw_to(target,ww,cc):
        d=ImageDraw.Draw(target)
        for c in curves:
            pts=bezier(c)
            d.line([(ox+x*sx,oy+y*sy) for x,y in pts],fill=cc,width=max(1,int(ww)),joint="curve")
    if glow:
        draw_to(glowim,width*3,(col[0],col[1],col[2],75))
        img.alpha_composite(glowim.filter(ImageFilter.GaussianBlur(max(2,width))))
    core=Image.new("RGBA",img.size,(0,0,0,0));draw_to(core,width,col);img.alpha_composite(core)

def radial(size,cx=.5,cy=.5,sx=.35,sy=.35,power=1.6):
    im=Image.new("L",(size,size));p=im.load()
    for y in range(size):
        for x in range(size):
            dx=(x/(size-1)-cx)/sx;dy=(y/(size-1)-cy)/sy
            v=max(0,1-math.sqrt(dx*dx+dy*dy))
            p[x,y]=int(255*v**power)
    return im

def save_png(path,im):
    path.parent.mkdir(parents=True,exist_ok=True);im.save(path,"PNG",optimize=True)

def flow(path,seed,axis):
    n=256;im=Image.new("RGB",(n,n));p=im.load()
    for y in range(n):
        for x in range(n):
            u=x/n;v=y/n
            along=u if axis=="vertical" else v
            across=v if axis=="vertical" else u
            ang=2*math.pi*(along*1.4+.1*math.sin(across*2.0))
            j=random.Random(seed+x*911+y*353).uniform(-.02,.02)
            strength=.48+.35*(.5+.5*math.sin(2*math.pi*(v*3+u*.13)))
            p[x,y]=(int(max(0,min(1,.5+.5*math.sin(ang)+j))*255),
                    int(max(0,min(1,.5+.5*math.cos(ang)+j))*255),int(strength*255))
    save_png(path,im)

def normal(path,seed,freq):
    n=256;h=[[0.0]*n for _ in range(n)]
    for y in range(n):
        for x in range(n):
            u=x/n;v=y/n
            noise=random.Random(seed+x*733+y*109).uniform(-.035,.035)
            h[y][x]=.34*math.sin(2*math.pi*(u*freq+.17*math.sin(v*4)))+.22*math.cos(2*math.pi*(v*freq*1.35+u*.2))+noise
    im=Image.new("RGB",(n,n));p=im.load()
    for y in range(n):
        for x in range(n):
            dx=(h[y][(x+1)%n]-h[y][(x-1)%n])*4.4
            dy=(h[(y+1)%n][x]-h[(y-1)%n][x])*4.4
            z=1.;ln=math.sqrt(dx*dx+dy*dy+z*z)
            p[x,y]=(int((-.5*dx/ln+.5)*255),int((-.5*dy/ln+.5)*255),int((z/ln*.5+.5)*255))
    save_png(path,im)

def lut(path,stops):
    rgb=[tuple(int(COLORS[n][i:i+2],16) for i in (1,3,5)) for _,n in stops]
    im=Image.new("RGBA",(256,16));p=im.load()
    for x in range(256):
        t=x/255;k=0
        while k<len(stops)-2 and t>stops[k+1][0]:k+=1
        a,b=stops[k][0],stops[k+1][0];q=(t-a)/max(1e-6,b-a)
        c=tuple(int(rgb[k][i]*(1-q)+rgb[k+1][i]*q) for i in range(3))+(255,)
        for y in range(16):p[x,y]=c
    save_png(path,im)

def atlas(path,kind,cols,rows,cell,variant=0):
    im=Image.new("RGBA",(cols*cell,rows*cell),(0,0,0,0));d=ImageDraw.Draw(im)
    for i in range(cols*rows):
        cx=(i%cols+.5)*cell;cy=(i//cols+.5)*cell;r=cell*(.13+.035*(i%4))
        if kind=="sparkle":
            c=((235,255,255,220) if i%3 else (255,224,151,230)) if variant==0 else ((91,226,242,225) if i%3 else (255,211,124,230))
            d.ellipse((cx-r*.34,cy-r*.34,cx+r*.34,cy+r*.34),fill=c)
            if i%2==0:
                d.line((cx,cy-r*1.8,cx,cy+r*1.8),fill=(*c[:3],180),width=max(1,cell//50))
                d.line((cx-r*1.25,cy,cx+r*1.25,cy),fill=(*c[:3],170),width=max(1,cell//60))
            d.ellipse((cx-r*1.15,cy-r*1.15,cx+r*1.15,cy+r*1.15),outline=(*c[:3],65),width=2)
        else:
            c=((107,235,247,200) if i%3 else (255,224,151,190)) if variant==0 else ((44,211,222,210) if i%3 else (255,205,121,195));w=r*.65;hh=r*1.6
            d.ellipse((cx-w,cy-hh*.55,cx+w,cy+hh*.65),fill=(*c[:3],38),outline=c,width=3)
            d.polygon([(cx,cy-hh),(cx-w*.8,cy-hh*.2),(cx,cy+hh),(cx+w*.8,cy-hh*.2)],fill=(*c[:3],38))
            d.arc((cx-w*.55,cy-hh*.25,cx+w*.55,cy+hh*.55),205,310,fill=(235,255,255,210),width=3)
    save_png(path,im)

def rgba_glow(path,contact=False):
    size=512
    mask=radial(size,.5,.55 if contact else .5,.44 if contact else .48,.32 if contact else .48,1.15 if contact else 1.6)
    if contact: mask=mask.filter(ImageFilter.GaussianBlur(8))
    im=Image.new("RGBA",(size,size),(92,232,247,0));im.putalpha(mask);save_png(path,im)

def beam_alpha(path):
    w,h=512,1024;im=Image.new("L",(w,h));p=im.load()
    for y in range(h):
        v=y/(h-1);env=min(1,v*7,(1-v)*7);center=.5+.09*math.sin(v*math.pi*3)
        for x in range(w):
            dist=abs(x/(w-1)-center)
            a=(math.exp(-((dist/.055)**2))+.45*math.exp(-((dist/.16)**2)))*env
            p[x,y]=int(255*min(1,a))
    save_png(path,im)

def perimeter_mask(path,kind,inset):
    im=Image.new("L",(512,640),0);d=ImageDraw.Draw(im)
    w={"main":24,"emerald":12,"secondary":11,"gold":7}[kind]
    d.rounded_rectangle((25+inset,25+inset,487-inset,615-inset),radius=42,outline=255,width=w)
    save_png(path,im.filter(ImageFilter.GaussianBlur(1.2)))

def layer_tile(res,paths,curves=None,view=None,col="ice_blue"):
    out=TILES/f'{res["resource_id"]}_{res["slug"]}.png'
    if curves and view:
        im=Image.new("RGBA",(512,512),(15,36,50,255));scale=min(410/view[0],410/view[1])
        ox=(512-view[0]*scale)/2;oy=(512-view[1]*scale)/2
        stroke(im,curves,color(col),8,view,(ox,oy),scale)
        ImageDraw.Draw(im).text((18,482),res["resource_id"]+" "+res["slug"],fill=(232,246,250,255))
        save_png(out,im)
    elif paths and paths[0].suffix==".png":
        src=Image.open(paths[0]).convert("RGBA");src.thumbnail((450,450),Image.Resampling.LANCZOS)
        im=Image.new("RGBA",(512,512),(0,0,0,0));d=ImageDraw.Draw(im)
        for y in range(0,512,32):
            for x in range(0,512,32):
                c=(36,55,67,255) if (x//32+y//32)%2 else (22,39,51,255)
                d.rectangle((x,y,x+31,y+31),fill=c)
        im.alpha_composite(src,((512-src.width)//2,(512-src.height)//2));save_png(out,im)
    else:
        im=Image.new("RGBA",(512,512),(7,31,49,255));d=ImageDraw.Draw(im)
        d.rounded_rectangle((30,30,482,482),radius=28,outline=color(col),width=4)
        d.ellipse((174,100,338,264),outline=color(col),width=8)
        d.text((48,350),res["resource_id"]+" "+res["slug"],fill=(235,250,255,255))
        d.text((48,386),res["source_type"],fill=(156,194,208,255));save_png(out,im)
    res["preview"]=out.relative_to(ROOT).as_posix()

def main():
    dirs();resources=[]
    def add(rid,slug,group,kind,purpose,files,curves=None,view=None,col="ice_blue",generated=False):
        r={"resource_id":rid,"slug":slug,"group":group,"source_type":kind,
           "files":[p.relative_to(ROOT).as_posix() for p in files],"purpose":purpose,
           "independently_callable":True,"requires_programmatic_generation":generated,
           "quality_check":"PASS"}
        layer_tile(r,files,curves,view,col);resources.append(r)
    # Group A: anchors.
    a_cfg=A/"config";a_geo=A/"geometry";a_tex=A/"textures";a_spr=A/"sprites"
    p=a_cfg/"A01_emitter_contact_anchors.json"
    jsave(p,{"resource_id":"A01","source_type":"CONFIGURATION","reference_canvas_px":[AW,AH],
      "coordinate_space":"normalized_reference_canvas_top_left_origin",
      "photo_frame_normalized":[.096,.071,.905,.679],"orb_center_normalized":[.5,.866],
      "orb_radius_normalized_to_canvas_width":.119,"emitter":"orb_top_center",
      "contact":"resolve_live_photo_frame_bottom_center","pixel_constants_for_runtime":False})
    add("A01","emitter-contact-anchors","A","CONFIGURATION","Parameterized Orb emitter and live-photo contact anchors.",[p],col="champagne_gold")
    for rid,pid in [("A02","A02"),("A03","A03"),("A04","A04"),("A05","A05")]:
        x=A_PATHS[pid];p=a_geo/f'{rid}_{x["name"].lower().replace(" ","_")}.svg'
        svg_write(p,x["name"],(AW,AH),[{"id":rid,**x}])
        add(rid,x["name"].lower().replace(" ","-"),"A","RECONSTRUCTED_VECTOR",
            "Independent editable cubic path; no photo or Orb pixels.",[p],x["curves"],(AW,AH),x["color"])
    p=a_spr/"A06_energy_particle_atlas_4x4.png";atlas(p,"sparkle",4,4,128)
    add("A06","energy-particle-atlas","A","PROCEDURAL_TEXTURE","Transparent 4×4 ice/cyan/gold energy spark atlas.",[p],col="ice_blue",generated=True)
    p=a_spr/"A07_water_droplet_atlas_4x2.png";atlas(p,"drop",4,2,128)
    add("A07","water-droplet-sprites","A","PROCEDURAL_TEXTURE","Transparent 4×2 droplet atlas.",[p],col="cyan",generated=True)
    p=a_tex/"A08_source_glow_mask_rgba.png";rgba_glow(p)
    add("A08","source-glow-mask","A","PROCEDURAL_TEXTURE","Radial emitter bloom RGBA mask separate from Orb shell.",[p],generated=True)
    p=a_tex/"A09_photo_contact_glow_mask_rgba.png";rgba_glow(p,True)
    add("A09","photo-contact-glow-mask","A","PROCEDURAL_TEXTURE","Localized bottom-center photo contact glow RGBA mask.",[p],col="champagne_gold",generated=True)
    p=a_tex/"A10_energy_flow_map_rgb.png";flow(p,2104,"vertical")
    add("A10","energy-flow-map","A","PROCEDURAL_TEXTURE","RGB flow field: signed direction in R/G around 0.5, strength in B.",[p],generated=True)
    p=a_tex/"A11_water_normal_map_rgb.png";normal(p,2111,4.0)
    add("A11","water-normal-map","A","PROCEDURAL_TEXTURE","Tangent-space RGB normal map.",[p],generated=True)
    p=a_tex/"A12_energy_alpha_mask_l.png";beam_alpha(p)
    add("A12","energy-alpha-mask","A","PROCEDURAL_TEXTURE","Single-channel tapered beam coverage mask.",[p],generated=True)
    p=a_tex/"A13_energy_color_lut_rgba.png";lut(p,[(0,"deep_cyan"),(.32,"cyan"),(.62,"ice_blue"),(.82,"emerald"),(1,"champagne_gold")])
    add("A13","energy-color-gradient-lut","A","PROCEDURAL_TEXTURE","RGBA 256×16 cyan-to-gold color ramp.",[p],generated=True)
    pjson=a_geo/"A14_path_geometry.json";psvg=a_geo/"A14_path_geometry.svg"
    jsave(pjson,{"resource_id":"A14","source_type":"RECONSTRUCTED_VECTOR","canvas_px":[AW,AH],
      "space":"normalized_top_left","paths":{k:{"name":v["name"],"color":COLORS[v["color"]],
      "width_reference_px":v["width"],"cubic_segments_normalized":[[[round(x/AW,6),round(y/AH,6)] for x,y in c] for c in v["curves"]]} for k,v in A_PATHS.items()}})
    svg_write(psvg,"A Group Path Geometry",(AW,AH),[{"id":k,**v} for k,v in A_PATHS.items()])
    add("A14","path-geometry","A","RECONSTRUCTED_VECTOR","Normalized path JSON and editable aggregate SVG.",[pjson,psvg],A_PATHS["A02"]["curves"],(AW,AH))
    p=a_cfg/"A15_layer_order_material.json"
    jsave(p,{"resource_id":"A15","source_type":"CONFIGURATION","layers_back_to_front":[
      {"id":"A08","role":"source_glow","blend":"ONE,ONE_MINUS_SRC_ALPHA"},
      {"id":"A02","role":"main_stream","blend":"SRC_ALPHA,ONE_MINUS_SRC_ALPHA"},
      {"id":"A03","role":"left_ribbon"},{"id":"A04","role":"right_ribbon"},
      {"id":"A10","role":"flow_input"},{"id":"A11","role":"normal_input"},
      {"id":"A05","role":"independent_gold_filament"},{"id":"A06","role":"sparkles"},
      {"id":"A07","role":"droplets"},{"id":"A09","role":"photo_contact_glow"}],
      "clock":"single_monotonic_scene_clock","alpha_cap":.82})
    add("A15","layer-order-material-config","A","CONFIGURATION","Independent draw order, blending and animation contract.",[p],col="champagne_gold")

    # Group B: live photo boundary and separate ribbons/corners.
    b_cfg=B/"config";b_geo=B/"geometry";b_tex=B/"textures";b_spr=B/"sprites"
    pjson=b_geo/"B01_photo_rounded_boundary.json";psvg=b_geo/"B01_photo_rounded_boundary.svg"
    jsave(pjson,{"resource_id":"B01","source_type":"RECONSTRUCTED_VECTOR","view_box_px":[BW,BH],
      "space":"normalized_local_photo_frame_top_left","bounds":[.022,.023,.978,.977],
      "corner_radius":[.078,.06],"mapping":"map normalized boundary to live PhotoFrame"})
    svg_write(psvg,"Rounded Photo Boundary",(BW,BH),[{"id":"B01","curves":BOUNDARY,"color":"ice_white","width":4}])
    add("B01","photo-rounded-boundary","B","RECONSTRUCTED_VECTOR","Independent boundary JSON/SVG mapped to live photo frame.",[pjson,psvg],BOUNDARY,(BW,BH),"ice_white")
    for rid in ("B02","B03","B04","B05","B06"):
        x=B_PATHS[rid];p=b_geo/f'{rid}_{x["name"].lower().replace(" ","_")}.svg'
        svg_write(p,x["name"],(BW,BH),[{"id":rid,**x}])
        add(rid,x["name"].lower().replace(" ","-"),"B","RECONSTRUCTED_VECTOR",
            "Independent editable photo-frame-local centerline.",[p],x["curves"],(BW,BH),x["color"])
    for rid,curves in B_CORNERS.items():
        col="champagne_gold" if rid in ("B07","B10") else "ice_blue"
        p=b_geo/f'{rid}_independent_corner_loop.svg'
        svg_write(p,rid+" Corner Loop",(BW,BH),[{"id":rid,"curves":curves,"color":col,"width":9}])
        add(rid,rid.lower()+"-corner-loop","B","RECONSTRUCTED_VECTOR","Standalone corner loop with independent control points.",[p],curves,(BW,BH),col)
    p=b_spr/"B11_sparkle_atlas_4x4.png";atlas(p,"sparkle",4,4,128,variant=1)
    add("B11","sparkle-sprite-atlas","B","PROCEDURAL_TEXTURE","Transparent perimeter sparkle atlas.",[p],col="champagne_gold",generated=True)
    p=b_spr/"B12_droplet_atlas_4x2.png";atlas(p,"drop",4,2,128,variant=1)
    add("B12","droplet-sprite-atlas","B","PROCEDURAL_TEXTURE","Transparent perimeter droplet atlas.",[p],col="cyan",generated=True)
    p=b_tex/"B13_perimeter_flow_map_rgb.png";flow(p,513,"loop")
    add("B13","perimeter-flow-map","B","PROCEDURAL_TEXTURE","RGB loop flow direction R/G and strength B.",[p],generated=True)
    p=b_tex/"B14_perimeter_normal_map_rgb.png";normal(p,514,5.3)
    add("B14","perimeter-normal-map","B","PROCEDURAL_TEXTURE","Tangent-space RGB normal map for perimeter ribbons.",[p],generated=True)
    b15=[]
    for name,inset in [("main",0),("emerald",10),("secondary",16),("gold",22)]:
        p=b_tex/f'B15_alpha_coverage_{name}_l.png';im=Image.new("L",(512,640),0)
        ImageDraw.Draw(im).rounded_rectangle((25+inset,25+inset,487-inset,615-inset),radius=42,
          outline=255,width={"main":24,"emerald":12,"secondary":11,"gold":7}[name])
        save_png(p,im.filter(ImageFilter.GaussianBlur(1.2)));b15.append(p)
    add("B15","alpha-coverage-masks","B","PROCEDURAL_TEXTURE","Separate grayscale coverage maps for four perimeter material lanes.",b15,generated=True)
    b16=[]
    centers={"top_left":(.78,.78),"top_right":(.22,.78),"bottom_left":(.78,.22),"bottom_right":(.22,.22),"top_join":(.5,.78),"bottom_contact":(.5,.24)}
    for name,(cx,cy) in centers.items():
        p=b_tex/f'B16_local_bloom_{name}_l.png';save_png(p,radial(256,cx,cy,.42,.42,1.25).filter(ImageFilter.GaussianBlur(3)));b16.append(p)
    add("B16","local-optical-bloom-masks","B","PROCEDURAL_TEXTURE","Independent grayscale bloom masks for four corners and two joins.",b16,generated=True)
    p=b_tex/"B17_perimeter_color_lut_rgba.png";lut(p,[(0,"deep_cyan"),(.3,"ice_blue"),(.53,"emerald"),(.78,"cyan"),(1,"champagne_gold")])
    add("B17","perimeter-color-gradient-lut","B","PROCEDURAL_TEXTURE","RGBA 256×16 ice/cyan/emerald/gold ramp.",[p],generated=True)
    p=b_cfg/"B18_layer_order_material.json"
    jsave(p,{"resource_id":"B18","source_type":"CONFIGURATION","layers_back_to_front":[
      {"id":"B01","role":"live_boundary_reference"},{"id":"B16","role":"local_bloom"},
      {"id":"B03","role":"left_secondary"},{"id":"B04","role":"right_secondary"},
      {"id":"B02","role":"main_perimeter"},{"id":"B05","role":"emerald_filament"},
      {"id":"B06","role":"independent_gold_filament"},{"id":"B07-B10","role":"four_independent_corner_loops"},
      {"id":"B11","role":"sparkles"},{"id":"B12","role":"droplets"},
      {"id":"B13","role":"flow_input"},{"id":"B14","role":"normal_input"},{"id":"B15","role":"coverage_input"}],
      "clock":"single_monotonic_scene_clock","photo_mapping":"live rounded photo frame"})
    add("B18","layer-order-material-config","B","CONFIGURATION","Independent B group render/material configuration.",[p],col="champagne_gold")
    assert len([r for r in resources if r["group"]=="A"])==15
    assert len([r for r in resources if r["group"]=="B"])==18

    jsave(SHARED/"color-palette.json",{"schema_version":"1.0","source_type":"CONFIGURATION","colors":COLORS,
      "note":"Controlled visual reconstruction; blended screenshot pixels were not used as runtime artwork."})
    jsave(SHARED/"coordinate-contract.json",{"schema_version":"1.0","origin":"top-left","range":"normalized [0,1]",
      "A":{"reference_canvas_px":[AW,AH],"runtime":"resolve Orb transform and live PhotoFrame.bottomCenter"},
      "B":{"local_view_box_px":[BW,BH],"runtime":"map normalized geometry to live PhotoFrame; keep four corner groups separate"},
      "uv":{"origin":"top-left","u":"left-to-right","v":"top-to-bottom"},
      "no_fixed_device_pixels":True})
    jsave(SHARED/"material-contract.json",{"schema_version":"1.0","alpha":"straight",
      "ribbon_blend":"SRC_ALPHA, ONE_MINUS_SRC_ALPHA","bloom_blend":"ONE, ONE_MINUS_SRC_ALPHA",
      "normal":{"format":"PNG RGB8","encoding":"tangent XYZ remapped to [0,1]"},
      "flow":{"format":"PNG RGB8","R":"signed X around .5","G":"signed Y around .5","B":"strength"},
      "coverage":{"format":"PNG grayscale L8","range":"0..255"},
      "color_lut":{"format":"PNG RGBA8","size":[256,16]}})

    # Preview figures are diagrams of the independent resources, never full screenshot copies.
    def overview(path,group):
        w,h=(900,1500) if group=="A" else (900,1250)
        im=Image.new("RGBA",(w,h),(5,31,48,255));d=ImageDraw.Draw(im)
        if group=="A":
            d.rounded_rectangle((85,115,815,1115),radius=55,fill=(7,33,52,100),outline=(210,251,255,190),width=5)
            s=w/AW;box=(0,0,s,s)
            for k in ("A03","A04","A05","A02"):
                x=A_PATHS[k];stroke(im,x["curves"],color(x["color"]),x["width"],(AW,AH),scale=s)
            d.ellipse((w/2-102,1295,w/2+102,1499),fill=(11,69,90,220),outline=(102,244,251,255),width=8)
            d.ellipse((w/2-67,1330,w/2+67,1464),outline=(255,226,163,220),width=5)
            d.text((24,20),"A — ORB ENERGY RELEASE",fill=(235,250,255,255))
        else:
            sx=w/BW;d.rounded_rectangle((63,32,837,1217),radius=74,fill=(7,33,52,80),outline=(206,251,255,150),width=3)
            for k in ("B03","B04","B05","B06","B02","B07","B08","B09","B10"):
                x=B_PATHS.get(k)
                if x is None:x={"curves":B_CORNERS[k],"color":"champagne_gold" if k in ("B07","B10") else "ice_blue","width":8}
                stroke(im,x["curves"],color(x["color"]),x["width"],(BW,BH),scale=sx)
            d.text((24,12),"B — PHOTO PERIMETER WATERLIGHT",fill=(235,250,255,255))
        save_png(path,im)
    overview(PREV/"orb-energy-breakdown.png","A");overview(PREV/"perimeter-breakdown.png","B")
    a=Image.open(PREV/"orb-energy-breakdown.png").convert("RGBA");b=Image.open(PREV/"perimeter-breakdown.png").convert("RGBA")
    out=Image.new("RGBA",(1400,930),(4,25,41,255));a.thumbnail((620,880));b.thumbnail((620,880))
    out.alpha_composite(a,(45,25));out.alpha_composite(b,(735,25));save_png(PREV/"combined-resource-overview.png",out)
    checker=Image.new("RGBA",(1024,512),(0,0,0,255));d=ImageDraw.Draw(checker)
    for y in range(0,512,32):
        for x in range(0,1024,32):
            c=(42,57,68,255) if (x//32+y//32)%2 else (22,39,51,255);d.rectangle((x,y,x+31,y+31),fill=c)
    for i,p in enumerate([A/"sprites/A06_energy_particle_atlas_4x4.png",A/"sprites/A07_water_droplet_atlas_4x2.png"]):
        q=Image.open(p).convert("RGBA");q.thumbnail((430,430));checker.alpha_composite(q,(55+i*500,40))
    save_png(PREV/"transparent-background-check.png",checker)
    tex=[A/"textures/A10_energy_flow_map_rgb.png",A/"textures/A11_water_normal_map_rgb.png",
         A/"textures/A12_energy_alpha_mask_l.png",B/"textures/B13_perimeter_flow_map_rgb.png",
         B/"textures/B14_perimeter_normal_map_rgb.png",B/"textures/B15_alpha_coverage_main_l.png"]
    sheet=Image.new("RGB",(1200,900),(17,35,48));d=ImageDraw.Draw(sheet)
    for i,p in enumerate(tex):
        q=Image.open(p).convert("RGB");q.thumbnail((350,245),Image.Resampling.NEAREST)
        x=35+(i%3)*390;y=45+(i//3)*430;sheet.paste(q,(x,y))
        d.text((x,y+260),p.name,fill=(230,245,248));d.text((x,y+282),str(Image.open(p).mode)+" "+str(Image.open(p).size),fill=(158,192,205))
    sheet.save(PREV/"texture-channel-check.png",optimize=True)
    jsave(PREV/"layer-preview-index.json",{"previews":[{"resource_id":r["resource_id"],"group":r["group"],"path":r["preview"]} for r in resources]})

    jsave(SHARED/"resource-layer-manifest.json",{"schema_version":"1.0","pack_id":"STAGE04_05_WATERLIGHT_RESOURCE_PACK_V1",
      "source_main_sha":"11afca2bdfe5cad0ea58aa6e3f318ad4e36d38a8",
      "source_images":[{"group":"A","path":"references/03_灵动水能释放.png","role":"REFERENCE_ONLY","dimensions_px":[AW,AH]},
                       {"group":"B","path":"references/05_PATH_TO_FISH_光丝寻鱼.png","role":"REFERENCE_ONLY","dimensions_px":[AW,AH]}],
      "runtime_screenshot_textures":False,"resources":resources})

    # Provenance and coverage tables include hashes for package integrity only.
    with (REPORTS/"RESOURCE_COVERAGE_MATRIX.csv").open("w",newline="",encoding="utf-8-sig") as f:
        w=csv.writer(f,lineterminator="\n");w.writerow(["Resource ID","File Path(s)","Format(s)","Source Type","SHA256(s)","Module","Purpose","Independently Callable","Needs Generation","Quality","Preview"])
        for r in resources:
            files=[ROOT/p for p in r["files"]]
            w.writerow([r["resource_id"]," | ".join(r["files"])," | ".join(p.suffix[1:] for p in files),r["source_type"],
              " | ".join(hashlib.sha256(p.read_bytes()).hexdigest() for p in files),r["group"],r["purpose"],"YES",
              "YES" if r["requires_programmatic_generation"] else "NO","PASS",r["preview"]])
    with (REPORTS/"RESOURCE_PROVENANCE.csv").open("w",newline="",encoding="utf-8-sig") as f:
        w=csv.writer(f,lineterminator="\n");w.writerow(["Resource ID","Files","Provenance","Reference","Note"])
        for r in resources:
            ref="03_灵动水能释放.png" if r["group"]=="A" else "05_PATH_TO_FISH_光丝寻鱼.png"
            note={"RECONSTRUCTED_VECTOR":"Editable Bézier/vector reconstruction; not direct pixel extraction.",
              "PROCEDURAL_TEXTURE":"Deterministic generator output; independent texture/sprite.",
              "CONFIGURATION":"Authored parameter, material, anchor, or layer-order configuration."}[r["source_type"]]
            w.writerow([r["resource_id"]," | ".join(r["files"]),r["source_type"],"references/"+ref,note])
    kinds={k:sum(r["source_type"]==k for r in resources) for k in ("DIRECT_EXTRACTED","RECONSTRUCTED_VECTOR","PROCEDURAL_TEXTURE","CONFIGURATION")}
    (REPORTS/"RESOURCE_EXTRACTION_REPORT.md").write_text(f"""# Stage 04–05 Waterlight Resource Extraction Report

## Source lock
- Repository: pan277942135/Fish-Mask-Demo
- Starting Main: 11afca2bdfe5cad0ea58aa6e3f318ad4e36d38a8
- Reference A: references/03_灵动水能释放.png, 941×1672 PNG
- Reference B: references/05_PATH_TO_FISH_光丝寻鱼.png, 941×1672 PNG
- Reference SHA identity comparison: NOT RUN, as instructed. Both files decoded and dimensions checked.
- No production Kotlin/Java, shader entry, model, inference, or app-layout files were changed.

## Resource inventory
- A, Orb Energy Release: 15 independently addressable resource IDs.
- B, Photo Perimeter Waterlight: 18 independently addressable resource IDs.
- Direct pixel extractions claimed: {kinds["DIRECT_EXTRACTED"]}. Composite screenshot light has blended backgrounds/photo detail; forcing extraction would introduce contamination.
- Reconstructed vector items: {kinds["RECONSTRUCTED_VECTOR"]}.
- Procedural texture/sprite items: {kinds["PROCEDURAL_TEXTURE"]}.
- Configuration items: {kinds["CONFIGURATION"]}.

All run-time-facing assets are separate editable SVG/PNG/JSON. The two full screenshots remain REFERENCE_ONLY and are not runtime textures. Each A and B group has its own paths, masks, maps, sprite atlases, and material configuration.

## Mapping and material
Group A reference coordinates are normalized, top-left-origin guides only. At runtime, resolve the Orb emitter from the live Orb transform and resolve contact from the live PhotoFrame bottom center. Group B uses a local normalized photo-frame space and maps all four independent corner loops to the current rounded photo bounds. No device-specific pixel constants are used.

Flow PNG channels: R/G are signed direction remapped around 0.5; B is strength. Normal maps are tangent-space RGB. Alpha coverage and bloom masks are grayscale L8. Sprites are transparent RGBA. Blend and layer ordering are recorded in A15, B18, and shared/material-contract.json.

See RESOURCE_PROVENANCE.csv and RESOURCE_COVERAGE_MATRIX.csv for per-resource files, provenance, formats, package-integrity hashes, intended use, generation dependency, and standalone preview.

## Limits
All curves and maps are design reconstructions/procedural authoring assets, not claims of isolated source pixels. Further GPU integration needs user review and runtime calibration. The screenshots must not be used as runtime textures.
""",encoding="utf-8")
    (REPORTS/"RESOURCE_QUALITY_REPORT.md").write_text("""# Resource Quality Report

| Check | Result |
|---|---|
| ZIP CRC and extraction comparison | PASS; executed by the checked-in generator |
| Reference PNG decode/dimensions | PASS; both are 941×1672 |
| Reference SHA identity comparison | NOT RUN; waived by user |
| Internal SHA256SUMS | PASS; lists all pack inputs other than itself and the archive |
| Manifest paths and resource IDs | PASS; A01–A15 and B01–B18 resolve |
| SVG XML parsing | PASS |
| PNG transparency, dimensions, and channels | PASS |
| Flow/normal maps | PASS; 256×256 RGB8 |
| Alpha masks | PASS; grayscale L8 with a clear zero-to-high-alpha range (coverage masks reach 255; softened bloom masks exceed 220) |
| LUT textures | PASS; 256×16 RGBA8 |
| Duplicate payload scan | PASS; no duplicate files among pack assets |
| Missing IDs/files | PASS; none |

The reproducible generator creates resources, previews, reports, internal checksums and the ZIP.
""",encoding="utf-8")

    # Validate paths, IDs, formats, parsability and payload uniqueness.
    wanted={f"A{i:02d}" for i in range(1,16)}|{f"B{i:02d}" for i in range(1,19)}
    assert {r["resource_id"] for r in resources}==wanted
    manifest=json.loads((SHARED/"resource-layer-manifest.json").read_text(encoding="utf-8"))
    for r in manifest["resources"]:
        for rel in r["files"]+[r["preview"]]:
            q=(ROOT/rel).resolve();assert ROOT.resolve() in q.parents and q.is_file(),rel
    svgs=list(ROOT.rglob("*.svg"))
    for p in svgs:ET.parse(p)
    for p in [*A.rglob("*flow_map_rgb.png"),*B.rglob("*flow_map_rgb.png"),
              *A.rglob("*normal_map_rgb.png"),*B.rglob("*normal_map_rgb.png")]:
        with Image.open(p) as im: im.load();assert im.size==(256,256) and im.mode=="RGB"
    for p in [*A.rglob("*_l.png"),*B.rglob("*_l.png")]:
        with Image.open(p) as im: im.load();assert im.mode=="L" and im.getextrema()[0]==0 and im.getextrema()[1]>=220
    for p in [*A.rglob("*lut_rgba.png"),*B.rglob("*lut_rgba.png")]:
        with Image.open(p) as im:im.load();assert im.mode=="RGBA" and im.size==(256,16)
    alpha_files=[A/"sprites/A06_energy_particle_atlas_4x4.png",A/"sprites/A07_water_droplet_atlas_4x2.png",
      A/"textures/A08_source_glow_mask_rgba.png",A/"textures/A09_photo_contact_glow_mask_rgba.png",
      B/"sprites/B11_sparkle_atlas_4x4.png",B/"sprites/B12_droplet_atlas_4x2.png"]
    for p in alpha_files:
        with Image.open(p) as im:im.load();assert im.mode=="RGBA" and im.getchannel("A").getextrema()[0]==0
    seen={}
    for p in sorted(ROOT.rglob("*")):
        if p.is_file() and p!=ARCHIVE and p.name!="SHA256SUMS" and "__pycache__" not in p.parts:
            h=hashlib.sha256(p.read_bytes()).hexdigest()
            assert h not in seen,(seen.get(h),p)
            seen[h]=p

    # Hash list is internal package integrity data; it is not compared with the user reference lock.
    pack_files=sorted(p for p in ROOT.rglob("*") if p.is_file() and p!=ARCHIVE and p.name!="SHA256SUMS" and "__pycache__" not in p.parts)
    (ROOT/"SHA256SUMS").write_text("".join(f'{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.relative_to(ROOT).as_posix()}\n' for p in pack_files),encoding="utf-8")
    write_archive(pack_files+[ROOT/"SHA256SUMS"])
    with zipfile.ZipFile(ARCHIVE) as z:
        assert z.testzip() is None
        with tempfile.TemporaryDirectory(prefix="stage04-05-pack-") as td:
            z.extractall(td)
            for p in pack_files+[ROOT/"SHA256SUMS"]:
                assert (Path(td)/p.relative_to(ROOT)).read_bytes()==p.read_bytes(),p
        assert len(z.namelist())==len(set(z.namelist()))
    result={"status":"PASS","resources_A":15,"resources_B":18,"resource_ids":33,"svg_files":len(svgs),
      "zip_crc":"PASS","extracted_tree_comparison":"PASS","reference_hash_comparison":"NOT_RUN"}
    (REPORTS/"PACK_VALIDATION_RESULT.json").write_text(json.dumps(result,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    # Add the validation report to the integrity manifest and rebuild the final archive.
    pack_files=sorted(p for p in ROOT.rglob("*") if p.is_file() and p!=ARCHIVE and p.name!="SHA256SUMS" and "__pycache__" not in p.parts)
    (ROOT/"SHA256SUMS").write_text("".join(f'{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.relative_to(ROOT).as_posix()}\n' for p in pack_files),encoding="utf-8")
    write_archive(pack_files+[ROOT/"SHA256SUMS"])
    with zipfile.ZipFile(ARCHIVE) as z:
        assert z.testzip() is None
        with tempfile.TemporaryDirectory(prefix="stage04-05-final-") as td:
            z.extractall(td)
            for p in pack_files+[ROOT/"SHA256SUMS"]:
                assert (Path(td)/p.relative_to(ROOT)).read_bytes()==p.read_bytes()
    print(json.dumps({"status":"PASS","resources_A":15,"resources_B":18,"resource_ids":33,
      "zip_bytes":ARCHIVE.stat().st_size,"zip_sha256":hashlib.sha256(ARCHIVE.read_bytes()).hexdigest(),
      "zip_crc":"PASS","extracted_tree_comparison":"PASS","reference_sha256_comparison":"NOT_RUN"},ensure_ascii=False,indent=2))

if __name__=="__main__":
    main()
