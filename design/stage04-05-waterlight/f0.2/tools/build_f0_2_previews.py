#!/usr/bin/env python3
"""Build F0.2 static review previews and candidate SVGs from the accepted F0.1 source pack.

This script creates design evidence only. It never edits application code or the F0.1 pack.
"""
from __future__ import annotations
import json, math, re, shutil, xml.etree.ElementTree as ET
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = Path(__file__).resolve().parents[4]
BASE = ROOT / "design/stage04-05-waterlight"
OUT = BASE / "f0.2"
SRC = BASE / "source"
MAPPING = json.loads((BASE / "f0.1/RESOURCE_VISUAL_MAPPING_V1.0.json").read_text())
REF_A = BASE / "references/03_灵动水能释放.png"
REF_B = BASE / "references/05_PATH_TO_FISH_光丝寻鱼.png"
PACK = BASE / "STAGE04_05_WATERLIGHT_RESOURCE_PACK_V1.zip"

FONT_PATHS = [
    "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
    "/usr/share/fonts/truetype/liberation2/LiberationSans-Regular.ttf",
]
FONT_BOLD_PATHS = [
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    "/usr/share/fonts/truetype/liberation2/LiberationSans-Bold.ttf",
]

def font(size: int, bold: bool = False):
    paths = FONT_BOLD_PATHS if bold else FONT_PATHS
    for path in paths:
        if Path(path).exists():
            return ImageFont.truetype(path, size=size)
    return ImageFont.load_default()


def ensure_inputs():
    dst = OUT / "inputs"
    dst.mkdir(parents=True, exist_ok=True)
    shutil.copy2(REF_A, dst / REF_A.name)
    shutil.copy2(REF_B, dst / REF_B.name)
    shutil.copy2(PACK, dst / PACK.name)


def candidate_svg(resource_id: str, title: str, color: str, width: float, opacity: float, side: str) -> str:
    # B01/B02 photo-local boundary: centerline follows live-photo frame at 1000x1200 local units.
    # Each half is an open lower-contact -> side -> upper-center lane, not a fixed device path.
    if side == "left":
        d = ("M 500 1182 C 365 1182 230 1182 95 1182 "
             "C 49.71 1182 13 1147.97 13 1106 "
             "C 13 768.67 13 431.33 13 94 "
             "C 13 52.03 49.71 18 95 18 "
             "C 230 18 365 18 500 18")
    else:
        d = ("M 500 1182 C 635 1182 770 1182 905 1182 "
             "C 950.29 1182 987 1147.97 987 1106 "
             "C 987 768.67 987 431.33 987 94 "
             "C 987 52.03 950.29 18 905 18 "
             "C 770 18 635 18 500 18")
    return f'''<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" width="1000" height="1200" viewBox="0 0 1000 1200" role="img">
<title>{title}</title>
<desc>F0.2 perimeter-lane candidate derived from the B01 live rounded frame. Local-photo design coordinates only; runtime mapping uses PhotoFrameGeometry and PerimeterArcLengthTable. Static candidate, not production-wired.</desc>
<path id="{resource_id}" d="{d}" fill="none" stroke="{color}" stroke-width="{width:g}" stroke-linecap="round" stroke-linejoin="round" opacity="{opacity:g}"/>
</svg>
'''


def parse_svg(path: Path):
    root = ET.parse(path).getroot()
    vb = [float(v) for v in root.attrib.get("viewBox", "0 0 1000 1200").split()]
    paths = []
    for element in root.iter():
        if element.tag.endswith("path") and element.attrib.get("d"):
            d = element.attrib["d"]
            tokens = re.findall(r"[A-Za-z]|[-+]?(?:\d*\.\d+|\d+\.?\d*)(?:[eE][-+]?\d+)?", d)
            i = 0; cmd = None; current = None; start = None; curves = []
            while i < len(tokens):
                if tokens[i].isalpha():
                    cmd = tokens[i]; i += 1
                    if cmd in ("Z", "z"):
                        if current and start and current != start:
                            curves.append((current, current, start, start))
                            current = start
                        continue
                if cmd in ("M", "m"):
                    x, y = float(tokens[i]), float(tokens[i + 1]); i += 2
                    if cmd == "m" and current: x, y = current[0] + x, current[1] + y
                    current = (x, y); start = current; cmd = "L" if cmd == "M" else "l"
                elif cmd in ("C", "c"):
                    if current is None: raise ValueError(f"Cubic before move in {path}")
                    pts = [float(v) for v in tokens[i:i+6]]; i += 6
                    if len(pts) != 6: raise ValueError(f"Bad cubic in {path}")
                    if cmd == "c":
                        pts = [pts[0]+current[0], pts[1]+current[1], pts[2]+current[0], pts[3]+current[1], pts[4]+current[0], pts[5]+current[1]]
                    end = (pts[4], pts[5]); curves.append((current, (pts[0],pts[1]), (pts[2],pts[3]), end)); current=end
                elif cmd in ("L", "l"):
                    x, y = float(tokens[i]), float(tokens[i+1]); i += 2
                    if cmd == "l": x, y = current[0]+x, current[1]+y
                    end=(x,y); curves.append((current,current,end,end)); current=end
                else:
                    raise ValueError(f"Unsupported SVG path command {cmd!r} in {path}")
            paths.append({"id": element.attrib.get("id", path.stem), "curves": curves,
                          "stroke": element.attrib.get("stroke", "#ffffff"),
                          "width": float(element.attrib.get("stroke-width", "2")),
                          "opacity": float(element.attrib.get("opacity", "1"))})
    return tuple(vb), paths


def cubic(p0, p1, p2, p3, t):
    u=1-t
    return (u*u*u*p0[0]+3*u*u*t*p1[0]+3*u*t*t*p2[0]+t*t*t*p3[0],
            u*u*u*p0[1]+3*u*u*t*p1[1]+3*u*t*t*p2[1]+t*t*t*p3[1])


def sample_path(parsed, steps=28):
    points=[]
    for path in parsed:
        for curve in path["curves"]:
            for j in range(steps+1):
                p=cubic(*curve,j/steps)
                if not points or p != points[-1]: points.append(p)
    return points


def checker(size, cell=18):
    im=Image.new("RGBA",size,(242,248,249,255)); d=ImageDraw.Draw(im)
    for y in range(0,size[1],cell):
        for x in range(0,size[0],cell):
            if (x//cell+y//cell)%2: d.rectangle((x,y,x+cell-1,y+cell-1),fill=(211,224,226,255))
    return im


def draw_svg_paths(canvas: Image.Image, svg_path: Path, transform, alpha_scale=1.0, label_points=False, color_override=None):
    vb, paths = parse_svg(svg_path)
    d=ImageDraw.Draw(canvas,"RGBA")
    for path in paths:
        rgba=(tuple(color_override) if color_override else hex_rgb(path["stroke"]))+(int(255*path["opacity"]*alpha_scale),)
        pts=[]
        for curve in path["curves"]:
            for j in range(29):
                t=j/28
                px,py=cubic(*curve,t); pts.append(transform(px,py))
            if label_points:
                p0,c1,c2,p3=curve
                q0,q1,q2,q3=[transform(*q) for q in curve]
                d.line([q0,q1,q2,q3],fill=(40,48,56,120),width=1)
                for q,col in [(q0,(255,255,255,255)),(q1,(0,200,255,255)),(q2,(255,100,0,255)),(q3,(255,255,255,255))]:
                    r=3;d.ellipse((q[0]-r,q[1]-r,q[0]+r,q[1]+r),fill=col,outline=(15,35,45,255))
        if len(pts)>1:
            d.line(pts,fill=rgba,width=max(1,round(path["width"]*((transform(1,0)[0]-transform(0,0)[0]+transform(0,1)[1]-transform(0,0)[1])/2))),joint="curve")
    return canvas


def hex_rgb(value):
    s=value.lstrip("#")
    return tuple(int(s[i:i+2],16) for i in (0,2,4))


def tint_mask(mask: Image.Image, color):
    if mask.mode == "RGBA":
        alpha=mask.getchannel("A")
    elif mask.mode == "L": alpha=mask
    else: alpha=mask.convert("RGBA").getchannel("A")
    result=Image.new("RGBA",mask.size,tuple(color)+(0,))
    result.putalpha(alpha)
    return result


def fit_rgba(asset: Path, w, h):
    im=Image.open(asset).convert("RGBA")
    im.thumbnail((w,h),Image.Resampling.LANCZOS)
    return im


def stamp_header(content: Image.Image, title: str, subtitle: str, footer: str):
    # Preserve the content canvas as-is and add explicit static-review metadata around it.
    out=Image.new("RGBA",(content.width,content.height+78),(7,29,42,255))
    out.alpha_composite(content,(0,58))
    d=ImageDraw.Draw(out)
    d.text((18,10),title,font=font(22,True),fill=(238,251,253,255))
    d.text((18,36),subtitle,font=font(12),fill=(137,216,226,255))
    d.rectangle((0,out.height-20,out.width,out.height),fill=(7,29,42,255))
    d.text((18,out.height-18),footer,font=font(10),fill=(188,211,216,255))
    return out


def save_png(im, path):
    path.parent.mkdir(parents=True,exist_ok=True)
    im.save(path,format="PNG",optimize=True)


def reference_overlay(group: str, composite: bool):
    ref_path=REF_A if group=="A" else REF_B
    ref=Image.open(ref_path).convert("RGBA")
    layer=Image.new("RGBA",ref.size,(0,0,0,0))
    if group=="A":
        by_id={x["resourceId"]:x for x in MAPPING}
        if composite:
            for rid in ("A08","A09"):
                p=BASE/by_id[rid]["filePaths"][0]
                glow=Image.open(p).convert("RGBA").resize((250,250),Image.Resampling.LANCZOS)
                # Static placement estimates, visibly labeled; no runtime alignment implied.
                xy=(345,1300) if rid=="A08" else (370,1010)
                layer.alpha_composite(glow,xy)
        for rid in ("A02","A03","A04","A05"):
            svg=BASE/by_id[rid]["filePaths"][0]
            draw_svg_paths(layer,svg,lambda x,y:(x,y),alpha_scale=0.78)
        # Atlas cells are placed as a static preview along the independently reconstructed plume.
        if composite:
            for rid, count in (("A06",5),("A07",6)):
                path=BASE/by_id[rid]["filePaths"][0]
                atlas=Image.open(path).convert("RGBA")
                cols,rows=(4,4) if rid=="A06" else (4,2)
                cw,ch=atlas.width//cols,atlas.height//rows
                for j in range(count):
                    cell=atlas.crop(((j%cols)*cw,(j//cols)*ch,(j%cols+1)*cw,(j//cols+1)*ch))
                    cell.thumbnail((24,24),Image.Resampling.LANCZOS)
                    x=470+(j%3-1)*34; y=1205-j*42
                    layer.alpha_composite(cell,(x,y))
    else:
        # B-local coordinates -> measured preview rectangle on the 941x1672 reference.
        def bmap(x,y): return (90+x*0.76,142+y*0.865)
        for rid in [f"B{i:02d}" for i in range(1,11)]:
            if rid in ("B05","B06"): continue
            item=next(x for x in MAPPING if x["resourceId"]==rid)
            svg_rel=next(p for p in item["filePaths"] if p.lower().endswith('.svg'))
            draw_svg_paths(layer,BASE/svg_rel,bmap,alpha_scale=.55)
        for name,color in (("B05_perimeter_lane_candidate_v1.svg",(40,214,161)),("B06_perimeter_lane_candidate_v1.svg",(255,229,160))):
            draw_svg_paths(layer,OUT/"geometry/B05_B06_REVISED_CANDIDATES"/name,bmap,alpha_scale=.72)
        if composite:
            # Sparse, nonuniform source atlas placements show sprite usage, not density acceptance.
            for rid,count,cols,rows in (("B11",7,4,4),("B12",6,4,2)):
                item=next(x for x in MAPPING if x["resourceId"]==rid)
                atlas=Image.open(BASE/item["filePaths"][0]).convert("RGBA")
                cw,ch=atlas.width//cols,atlas.height//rows
                placements=[(70,170),(870,190),(78,940),(860,950),(150,110),(780,1090),(470,1180)]
                for j in range(count):
                    cell=atlas.crop(((j%cols)*cw,(j//cols)*ch,(j%cols+1)*cw,(j//cols+1)*ch))
                    cell.thumbnail((22,22),Image.Resampling.LANCZOS)
                    layer.alpha_composite(cell,placements[j])
    base=Image.alpha_composite(ref,layer)
    base=stamp_header(base,f"{group} REFERENCE {'COMPOSITE' if composite else 'OVERLAY'} — STATIC REVIEW", "Source vectors/textures over the archived 941×1672 reference; not a runtime screenshot.", "IDs/layers and source provenance are indexed in the F0.2 matrix. Static coordinate mapping only.")
    return base


def contact_sheet(group):
    entries=[x for x in MAPPING if x["resourceId"].startswith(group)]
    cols=4; cw,ch=300,270; rows=math.ceil(len(entries)/cols)
    out=Image.new("RGBA",(cols*cw,rows*ch),(8,27,39,255)); d=ImageDraw.Draw(out)
    for idx,item in enumerate(entries):
        x=(idx%cols)*cw;y=(idx//cols)*ch
        d.rounded_rectangle((x+6,y+6,x+cw-6,y+ch-6),radius=9,fill=(17,48,63,255),outline=(80,138,151,255),width=1)
        box=(x+16,y+18,x+cw-16,y+ch-60)
        d.rectangle(box,fill=(225,239,240,255))
        paths=item["filePaths"]
        try:
            if item["resourceType"]=="RECONSTRUCTED_VECTOR":
                im=Image.new("RGBA",(320,180),(13,37,52,255))
                for file in paths:
                    p=BASE/file
                    if p.suffix.lower()==".svg":
                        vb,parsed=parse_svg(p); vx,vy,vw,vh=vb
                        s=min(290/vw,155/vh); ox=x+cw/2-(vw*s)/2; oy=y+100-(vh*s)/2
                        def tr(a,b,s=s,ox=ox,oy=oy,vx=vx,vy=vy):return (ox+(a-vx)*s,oy+(b-vy)*s)
                        draw_svg_paths(out,p,tr,alpha_scale=.9)
            elif item["resourceType"]=="CONFIGURATION":
                d.rounded_rectangle((x+32,y+42,x+cw-32,y+186),radius=8,fill=(23,57,71,255),outline=(119,185,190,255))
                d.text((x+48,y+78),"JSON / DESIGN CONTROL",font=font(17,True),fill=(209,239,240,255))
                d.text((x+48,y+108),"Not a rendered bitmap",font=font(13),fill=(161,208,215,255))
            else:
                im=Image.open(BASE/paths[0]).convert("RGBA")
                im.thumbnail((cw-40,ch-95),Image.Resampling.LANCZOS)
                if item["resourceType"]=="PROCEDURAL_TEXTURE" and im.mode=="RGBA":
                    bg=checker((cw-40,ch-95)); bg.alpha_composite(im,((bg.width-im.width)//2,(bg.height-im.height)//2)); im=bg
                out.alpha_composite(im,(x+(cw-im.width)//2,y+20+(155-im.height)//2))
        except Exception as e:
            d.text((x+20,y+75),f"Preview parse error: {e}",font=font(12),fill=(255,120,120,255))
        d.text((x+16,y+ch-54),f"{item['resourceId']}  {item['resourceName'][:28]}",font=font(16,True),fill=(244,253,254,255))
        d.text((x+16,y+ch-31),f"{item['resourceType']} · {item['renderLayer']} · STATIC",font=font(11),fill=(143,207,215,255))
    title=Image.new("RGBA",(out.width,58),(7,29,42,255)); td=ImageDraw.Draw(title)
    td.text((16,10),f"{group} RESOURCE CONTACT SHEET — {len(entries)} IDs",font=font(22,True),fill=(240,252,253,255))
    td.text((16,36),"Every tile identifies source ID, source type, layer role and static-preview status.",font=font(12),fill=(139,211,221,255))
    result=Image.new("RGBA",(out.width,out.height+58),(7,29,42,255)); result.alpha_composite(title,(0,0)); result.alpha_composite(out,(0,58))
    return result


def material_preview(group):
    w,h=1200,930
    out=Image.new("RGBA",(w,h),(7,28,42,255)); d=ImageDraw.Draw(out)
    d.text((30,18),f"{group} MATERIAL BINDING — CONTRACT ONLY",font=font(27,True),fill=(239,252,253,255))
    d.text((30,58),"F0.1 source assets are not loaded by current production. Slots below are defined for a future adapter.",font=font(15),fill=(153,214,221,255))
    ids=(['A08','A09','A10','A11','A12','A13'] if group=='A' else ['B11','B12','B13','B14','B15','B16','B17'])
    y=112
    for rid in ids:
        item=next(x for x in MAPPING if x['resourceId']==rid)
        d.rounded_rectangle((26,y,1174,y+103),radius=10,fill=(15,49,65,255),outline=(66,129,144,255),width=1)
        d.text((42,y+12),f"{rid} · {item['resourceName']}",font=font(17,True),fill=(242,252,253,255))
        p=BASE/item['filePaths'][0]
        try:
            im=Image.open(p).convert('RGBA'); im.thumbnail((250,70),Image.Resampling.LANCZOS)
            out.alpha_composite(im,(420,y+16))
        except Exception: pass
        slot=item['resourceId']
        row=next(x for x in MATRIX_ROWS if x['resourceId']==slot)
        d.text((700,y+16),f"slot: {row['materialSlot']}",font=font(13,True),fill=(151,226,217,255))
        d.text((700,y+40),f"consumer: {row['shaderConsumer'][:52]}",font=font(11),fill=(187,212,217,255))
        d.text((700,y+62),"CONTRACT_DEFINED_RUNTIME_PENDING",font=font(11,True),fill=(255,209,125,255))
        y+=112
    d.text((30,h-35),"PNG metadata is untagged; color-space conversion and GPU sampling remain runtime-pending. Static diagram only.",font=font(12),fill=(177,200,206,255))
    return out


def alpha_sheet(group):
    ids=(['A06','A07','A08','A09','A12','A13'] if group=='A' else ['B11','B12','B15','B16','B17'])
    entries=[]
    for rid in ids:
        item=next(x for x in MAPPING if x['resourceId']==rid)
        for path in item['filePaths']:
            entries.append((rid,item,path))
    cols=3; cw,ch=360,280; rows=math.ceil(len(entries)/cols)
    out=Image.new('RGBA',(cols*cw,rows*ch+84),(7,28,42,255)); d=ImageDraw.Draw(out)
    d.text((18,12),f"{group} ALPHA / COVERAGE — SOURCE CHANNEL REVIEW",font=font(23,True),fill=(239,252,253,255))
    d.text((18,44),"White means source alpha/coverage; RGBA LUTs are shown as color, not coverage. Static diagnostics.",font=font(12),fill=(151,216,223,255))
    for idx,(rid,item,relative_path) in enumerate(entries):
        x=(idx%cols)*cw;y=(idx//cols)*ch+84
        d.rounded_rectangle((x+6,y+6,x+cw-6,y+ch-6),radius=8,fill=(17,48,63,255),outline=(74,137,151,255))
        p=BASE/relative_path
        im=Image.open(p)
        if rid in ('A13','B17'):
            im=im.convert('RGBA')
        else:
            if im.mode=='RGBA': im=im.getchannel('A')
            elif im.mode!='L': im=im.convert('RGBA').getchannel('A')
            im=Image.merge('RGBA',(im,im,im,Image.new('L',im.size,255)))
        im.thumbnail((cw-38,ch-74),Image.Resampling.LANCZOS)
        out.alpha_composite(im,(x+(cw-im.width)//2,y+16+(ch-90-im.height)//2))
        native=next((f for f in item['nativeFiles'] if f['path']==relative_path),item['nativeFiles'][0])
        d.text((x+18,y+ch-47),f"{rid} · {Path(relative_path).name[:31]}",font=font(13,True),fill=(239,252,253,255))
        d.text((x+18,y+ch-26),f"{native['mode']} · source channel only; no runtime claim",font=font(10),fill=(151,216,223,255))
    return out


def draw_schematic(title, mode):
    w,h=1120,820; im=Image.new('RGBA',(w,h),(7,28,42,255)); d=ImageDraw.Draw(im)
    d.text((28,18),title,font=font(24,True),fill=(240,252,253,255))
    d.text((28,54),"STATIC CONTRACT DIAGRAM · no runtime Mask/Contour sample or device coordinates",font=font(13),fill=(255,209,125,255))
    frame=(280,140,840,720)
    d.rounded_rectangle(frame,radius=42,outline=(117,197,211,255),width=5,fill=(14,51,68,130))
    d.text((frame[0]+16,frame[1]+12),"PhotoFrameGeometry · local diagram only",font=font(13),fill=(183,226,230,255))
    source=(frame[0],frame[3]-140)
    d.ellipse((source[0]-10,source[1]-10,source[0]+10,source[1]+10),fill=(62,224,187,255),outline=(255,255,255,255),width=2)
    d.text((42,frame[3]-160),"sourceAnchor = ACTIVE_PERIMETER\nreal sample from current arc table",font=font(14,True),fill=(115,238,204,255))
    d.line((155,frame[3]-146,source[0]-12,source[1]),fill=(115,238,204,255),width=2)
    target=(frame[2]-120,frame[1]+170)
    d.rounded_rectangle((target[0]-76,target[1]-54,target[0]+76,target[1]+54),radius=12,outline=(255,219,146,220),width=3)
    d.text((target[0]-58,target[1]-26),"REAL CONTOUR\ninput at runtime",font=font(13,True),fill=(255,224,162,255),align='center')
    if mode in ('layers','droplets','before_after'):
        path=[source,(source[0]+100,source[1]-110),(target[0]-135,target[1]+165),target]
        if mode=='layers':
            for color,width in [((113,224,248,60),44),((50,214,186,90),24),((198,246,252,240),8),((255,218,143,240),3)]:
                d.line(path,fill=color,width=width,joint='curve')
            d.text((42,120),"illustrative renderer layers only:\nouter halo / soft body / core / gold filament\nCurrent source has one continuous branch pass per layer.",font=font(14),fill=(193,223,229,255))
        elif mode=='droplets':
            d.line(path,fill=(110,221,235,180),width=5,joint='curve')
            for t in (.22,.48,.71):
                px=source[0]*(1-t)+target[0]*t; py=source[1]*(1-t)+target[1]*t
                r=5+int(t*3);d.ellipse((px-r,py-r,px+r,py+r),fill=(160,248,252,210),outline=(255,229,160,220),width=1)
            d.text((40,118),"placement concept only. Main currently has no branch-specific moving droplets.",font=font(14),fill=(193,223,229,255))
        elif mode=='before_after':
            d.line(path,fill=(92,211,235,220),width=18,joint='curve')
            d.line(path,fill=(255,224,160,255),width=4,joint='curve')
            d.text((40,118),"CONTRACT SKETCH — compare against source widths and continuous gold pass;\nproposed adaptation is not implemented or runtime-verified.",font=font(14),fill=(193,223,229,255))
    else:
        d.text((45,frame[1]+125),"No line is drawn because a real Mask/Contour sample is not included in F0.2.",font=font(15),fill=(211,227,230,255))
    d.text((frame[0]+12,frame[3]+18),"No fixed fish path · no mock BBox · no synthetic success receipt",font=font(13,True),fill=(255,209,125,255))
    return im


def b05_before_after():
    ref=Image.open(REF_B).convert('RGBA')
    # side-by-side source and candidate overlays over copies of the same reference.
    canvas=Image.new('RGBA',(941*2,1672+126),(7,28,42,255)); d=ImageDraw.Draw(canvas)
    canvas.alpha_composite(ref,(0,64)); canvas.alpha_composite(ref,(941,64))
    def tr(x,y):return (90+x*.76,142+y*.865+64)
    raw=Image.new('RGBA',ref.size,(0,0,0,0))
    for rid,color in [('B05',(255,48,165)),('B06',(255,140,48))]:
        item=next(x for x in MAPPING if x['resourceId']==rid)
        draw_svg_paths(raw,BASE/item['filePaths'][0],lambda x,y:(90+x*.76,142+y*.865),alpha_scale=.95,color_override=color)
    # Label raw routes distinctly with thicker visual annotation colors.
    canvas.alpha_composite(raw,(0,64))
    def right_tr(x,y): return (941+90+x*.76,142+y*.865+64)
    for fname,color in [('B05_perimeter_lane_candidate_v1.svg',(40,214,161)),('B06_perimeter_lane_candidate_v1.svg',(255,229,160))]:
        path=OUT/'geometry/B05_B06_REVISED_CANDIDATES'/fname
        draw_svg_paths(canvas,path,right_tr,alpha_scale=.95)
    d.rectangle((0,0,canvas.width,62),fill=(7,29,42,255))
    d.text((16,8),"B05/B06 SOURCE vs REVISED EDGE-LANE CANDIDATES",font=font(22,True),fill=(240,252,253,255))
    d.text((16,37),"Left: original paths; right: local-photo perimeter candidates. Same reference, static mapping only.",font=font(12),fill=(159,218,224,255))
    d.text((15,1678),"LEFT — ORIGINAL B05 magenta / B06 orange; both cross photo interior. RIGHT — F0.2 candidate B05 emerald / B06 gold.",font=font(13,True),fill=(240,252,253,255))
    d.text((15,1700),"Source geometry rejected for its perimeter role; candidate paths are not exact-pixel extraction and remain runtime-pending.",font=font(11),fill=(255,211,140,255))
    return canvas


def stage05_before_after():
    """Compare audited production profile with the proposed F1 renderer contract.

    Both panels are abstract and use no fish silhouette, fixed screen target, or
    synthetic runtime receipt. The target side only diagrams independent visual layers.
    """
    w,h=1420,790
    im=Image.new('RGBA',(w,h),(7,28,42,255)); d=ImageDraw.Draw(im)
    d.text((28,18),"STAGE05 CURRENT RENDERER vs F1 VISUAL CONTRACT",font=font(24,True),fill=(240,252,253,255))
    d.text((28,52),"STATIC CONTRACT DIAGRAM · illustrative anchors only · no runtime Mask/Contour sample, fish location, or draw receipt",font=font(13),fill=(255,209,125,255))
    panels=[(28,94,690,744),(730,94,1392,744)]
    titles=["CURRENT MAIN · GEOMETRY REUSED", "F1 TARGET · RENDERER ADAPTATION"]
    subtitles=["One live contour-derived branch; 720 ms one-way reveal.", "Same live geometry/identity; lighter material and independent droplets."]
    for box,title,subtitle in zip(panels,titles,subtitles):
        x0,y0,x1,y1=box
        d.rounded_rectangle(box,radius=14,fill=(13,44,59,255),outline=(74,137,151,255),width=2)
        d.text((x0+20,y0+16),title,font=font(18,True),fill=(239,252,253,255))
        d.text((x0+20,y0+48),subtitle,font=font(12),fill=(164,218,225,255))
        frame=(x0+112,y0+100,x1-56,y1-74)
        d.rounded_rectangle(frame,radius=35,outline=(117,197,211,255),width=4,fill=(14,51,68,255))
        d.text((frame[0]+14,frame[1]+12),"PhotoFrameGeometry · local diagram only",font=font(11),fill=(183,226,230,255))
        source=(frame[0],frame[3]-112)
        d.ellipse((source[0]-8,source[1]-8,source[0]+8,source[1]+8),fill=(62,224,187,255),outline=(255,255,255,255),width=2)
        target=(frame[2]-70,frame[1]+105)
        d.ellipse((target[0]-11,target[1]-11,target[0]+11,target[1]+11),fill=(255,219,146,255),outline=(255,255,255,255),width=2)
        d.text((source[0]+12,source[1]+10),"ACTIVE PERIMETER · illustrative",font=font(9,True),fill=(115,238,204,255))
        d.text((target[0]-106,target[1]-28),"CONTOUR ANCHOR · illustrative",font=font(9,True),fill=(255,224,162,255))
        points=[source,(source[0]+86,source[1]-88),(target[0]-100,target[1]+82),target]
        if box==panels[0]:
            d.line(points,fill=(113,224,248,55),width=38,joint='curve')
            d.line(points,fill=(50,214,186,100),width=22,joint='curve')
            d.line(points,fill=(198,246,252,235),width=9,joint='curve')
            d.line(points,fill=(255,218,143,245),width=6,joint='curve')
            d.ellipse((target[0]-27,target[1]-27,target[0]+27,target[1]+27),outline=(255,238,191,240),width=4)
            note="Five continuous ribbon passes + arrival spark\nNo branch-specific moving drops; gold pass is continuous"
        else:
            d.line(points,fill=(92,211,235,48),width=24,joint='curve')
            d.line(points,fill=(80,219,222,112),width=9,joint='curve')
            # Broken filament segments are a visual target only; they do not assert
            # runtime timing, a second branch, or an accepted arrival receipt.
            for t in (.12,.21,.30,.39,.48,.57,.66,.75,.84,.93):
                cx=source[0]*(1-t)+target[0]*t
                cy=source[1]*(1-t)+target[1]*t
                r=3 if t not in (.12,.48,.84) else 5
                d.line((cx-r*1.6,cy-r*1.6,cx+r*1.6,cy+r*1.6),fill=(255,222,155,240),width=2)
            for t in (.25,.53,.78):
                cx=source[0]*(1-t)+target[0]*t
                cy=source[1]*(1-t)+target[1]*t
                d.ellipse((cx-5,cy-8,cx+5,cy+8),fill=(157,239,247,115),outline=(208,250,249,235),width=1)
            note="Broken fine gold filament + restrained transparent waterlight\nIndependent moving droplets; 350–450 ms extend / 690–950 ms retract"
        d.multiline_text((x0+18,y1-56),note,font=font(12,True),fill=(201,228,232,255),spacing=5)
    return im


def control_points_image():
    w,h=1450,920; im=Image.new('RGBA',(w,h),(7,28,42,255)); d=ImageDraw.Draw(im)
    d.text((28,18),"B05/B06 BEZIER CONTROL POINTS — SOURCE AND CANDIDATE",font=font(24,True),fill=(240,252,253,255))
    d.text((28,52),"Photo-local 1000×1200 geometry; 1 diagram pixel = 0.65 local units. Handles shown; no runtime coordinates.",font=font(13),fill=(158,218,224,255))
    panels=[(28,105,690,850),(760,105,1422,850)]
    files=[('B05_emerald_filament.svg','B05_perimeter_lane_candidate_v1.svg'),('B06_gold_filament.svg','B06_perimeter_lane_candidate_v1.svg')]
    for pi,(box,pair) in enumerate(zip(panels,files)):
        x0,y0,x1,y1=box; d.rounded_rectangle(box,radius=10,fill=(13,44,59,255),outline=(74,137,151,255))
        d.text((x0+16,y0+12),('B05 emerald' if pi==0 else 'B06 gold')+' · solid source / bright candidate',font=font(15,True),fill=(240,252,253,255))
        def tr(x,y):return (x0+26+x*.58,y0+58+y*.58)
        # local photo geometry guide
        a,b=tr(22,28),tr(978,1172); d.rounded_rectangle((a[0],a[1],b[0],b[1]),radius=44,outline=(86,127,141,255),width=2)
        raw=SRC/'photo-perimeter/geometry'/pair[0]; cand=OUT/'geometry/B05_B06_REVISED_CANDIDATES'/pair[1]
        draw_svg_paths(im,raw,tr,alpha_scale=.55,label_points=True)
        draw_svg_paths(im,cand,tr,alpha_scale=1,label_points=True)
        d.text((x0+16,y1-47),"Dark: original handles · vivid: candidate handles",font=font(12),fill=(183,218,224,255))
    return im


def ownership_preview():
    im=Image.new('RGBA',(1200,720),(7,28,42,255));d=ImageDraw.Draw(im)
    d.text((30,22),"B05/B06 OWNERSHIP DECISION",font=font(25,True),fill=(239,252,253,255))
    d.text((30,62),"Resource geometry decision from original control points + archived reference images.",font=font(14),fill=(158,218,224,255))
    boxes=[(30,120,570,640),(630,120,1170,640)]
    for b in boxes:d.rounded_rectangle(b,radius=12,fill=(15,49,65,255),outline=(74,137,151,255),width=2)
    d.text((55,145),"B05 original geometry",font=font(20,True),fill=(255,153,202,255))
    d.text((55,183),"PERIMETER ROLE REJECTED · STAGE05 UNRESOLVED",font=font(14,True),fill=(255,212,140,255))
    d.text((55,224),"• Route traverses photo interior.\n• Endpoints do not encode a live fish contour.\n• Frozen references show edge waterlight, not a fixed\n  emerald line across the subject.\n• Keep the source SVG untouched for provenance.",font=font(15),fill=(218,234,237,255),spacing=10)
    d.text((655,145),"B06 original geometry",font=font(20,True),fill=(255,194,105,255))
    d.text((655,183),"PERIMETER ROLE REJECTED · STAGE05 UNRESOLVED",font=font(14,True),fill=(255,212,140,255))
    d.text((655,224),"• Top-edge segment then long diagonal through\n  photo to the lower-right.\n• Both ends are static local points, not a live\n  perimeter + real contour identity pair.\n• Keep original; do not rename it R06.",font=font(15),fill=(218,234,237,255),spacing=10)
    d.text((50,550),"Source SVGs stay immutable. Stage05 authored use remains UNRESOLVED.",font=font(13,True),fill=(145,238,205,255))
    d.text((50,580),"New edge candidates are perimeter-only and runtime-pending.",font=font(13),fill=(255,218,150,255))
    return im


def build():
    ensure_inputs()
    # Independent, editable candidates; original F0.1 files remain untouched.
    cand_dir=OUT/'geometry/B05_B06_REVISED_CANDIDATES';cand_dir.mkdir(parents=True,exist_ok=True)
    (cand_dir/'B05_perimeter_lane_candidate_v1.svg').write_text(candidate_svg('B05','B05 Emerald Perimeter Lane Candidate','#28D6A1',6.0,.72,'left'))
    (cand_dir/'B06_perimeter_lane_candidate_v1.svg').write_text(candidate_svg('B06','B06 Champagne Gold Perimeter Filament Candidate','#FFE5A0',3.5,.78,'right'))
    # Matrix is assembled by prepare_f0_2.py before this preview builder runs.
    global MATRIX_ROWS
    matrix_path=OUT/'materials/RESOURCE_MATERIAL_BINDING_MATRIX_V1.0.json'
    MATRIX_ROWS=json.loads(matrix_path.read_text())['resources'] if matrix_path.exists() else []
    for group in ('A','B'):
        save_png(reference_overlay(group,False),OUT/f'previews/{group}/{group}_REFERENCE_OVERLAY_FINAL.png')
        save_png(reference_overlay(group,True),OUT/f'previews/{group}/{group}_REFERENCE_COMPOSITE_FINAL.png')
        save_png(contact_sheet(group),OUT/f'previews/{group}/{group}_RESOURCE_CONTACT_SHEET_FINAL.png')
        save_png(material_preview(group),OUT/f'previews/{group}/{group}_MATERIAL_BINDING_PREVIEW.png')
        save_png(alpha_sheet(group),OUT/f'previews/{group}/{group}_ALPHA_COVERAGE_FINAL.png')
    # B edge detail crop around the estimated photo frame from the static reference mapping.
    b=Image.open(REF_B).convert('RGBA').crop((70,125,870,1210)).resize((1120,1519),Image.Resampling.LANCZOS)
    save_png(stamp_header(b,'B PERIMETER DETAIL — STATIC REFERENCE MAPPING','Local photo frame enlarged; candidate lanes and baked reference effects are not runtime evidence.','No fixed device coordinates. Runtime owner must use current PhotoFrameGeometry.'),OUT/'previews/B/B_PERIMETER_DETAIL_FINAL.png')
    save_png(draw_schematic('STAGE05 BRANCH GEOMETRY — LIVE INPUT CONTRACT','geometry'),OUT/'previews/STAGE05/STAGE05_BRANCH_GEOMETRY_PREVIEW.png')
    save_png(draw_schematic('STAGE05 BRANCH LAYERS — SOURCE RENDERER / FUTURE VISUAL CONTRACT','layers'),OUT/'previews/STAGE05/STAGE05_BRANCH_LAYER_PREVIEW.png')
    save_png(draw_schematic('STAGE05 DROPLET PLACEMENT — FUTURE MATERIAL ADAPTATION','droplets'),OUT/'previews/STAGE05/STAGE05_DROPLET_PLACEMENT_PREVIEW.png')
    save_png(stage05_before_after(),OUT/'previews/STAGE05/STAGE05_BRANCH_BEFORE_AFTER.png')
    before=b05_before_after()
    save_png(before,OUT/'previews/B05_B06/B05_B06_BEFORE_AFTER_OVERLAY.png')
    cp=control_points_image()
    save_png(cp,OUT/'previews/B05_B06/B05_B06_CONTROL_POINTS.png')
    save_png(cp.copy(),OUT/'previews/B05_B06/B05_B06_BEZIER_CONTROL_POINTS.png')
    save_png(ownership_preview(),OUT/'previews/B05_B06/B05_B06_OWNERSHIP_PREVIEW.png')

if __name__=='__main__':
    build()
