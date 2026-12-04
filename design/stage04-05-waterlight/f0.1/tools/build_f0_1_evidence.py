#!/usr/bin/env python3
"""Build F0.1's offline mapping previews and evidence archive from the frozen F0 ZIP.

This utility is design-only. It reads the F0 package and the two reference PNGs; it does not
write to the F0 package, app sources, APK inputs, or runtime assets.
"""
from __future__ import annotations

import csv
import json
import math
import re
import zipfile
from collections import Counter
from pathlib import Path
from xml.etree import ElementTree as ET

from PIL import Image, ImageDraw, ImageFont, ImageOps

HERE = Path(__file__).resolve().parents[1]
BASE = HERE.parent
PACK = BASE / "STAGE04_05_WATERLIGHT_RESOURCE_PACK_V1.zip"
REF_A = BASE / "references/03_灵动水能释放.png"
REF_B = BASE / "references/05_PATH_TO_FISH_光丝寻鱼.png"
PREV = HERE / "previews"
REPORTS = HERE / "reports"
EVIDENCE_ZIP = HERE / "F0_1_VISUAL_EVIDENCE_PACK.zip"
W, H = 941, 1672
# Directly observed by aligning the local reference PNG's rounded photo edge; this is a preview
# transform only. It is not a device-space runtime constant.
B_FRAME = (90.0, 142.0, 850.0, 1180.0)
BG = (9, 30, 43, 255)
CHECK_A = (223, 231, 231, 255)
CHECK_B = (185, 198, 200, 255)

SVG_NS = "{http://www.w3.org/2000/svg}"
NUMBER_OR_COMMAND = re.compile(r"[A-Za-z]|[-+]?(?:\d*\.\d+|\d+\.?\d*)(?:[eE][-+]?\d+)?")


META = {
    "A01": ("Orb and photo-contact anchors", "Control configuration; never a visible layer", "control", None, "Orb top-center to live photo bottom-center", "Identity-scoped; recompute from live transforms", "F0 JSON definition + approximate visual match", "HIGH"),
    "A02": ("Primary energy stream", "Visible cubic ribbon path", "energy stream", 1, "Orb upper interior to photo lower-center", "Release from Orb toward photo; end at actual frame contact", "F0 SVG geometry; endpoint visually aligns with reference", "MEDIUM"),
    "A03": ("Left secondary ribbon", "Visible cubic ribbon path", "energy stream", 2, "Left side of Orb plume to photo contact", "Follow primary stream with a leftward sweep", "F0 SVG; direction inferred from image", "MEDIUM"),
    "A04": ("Right secondary ribbon", "Visible cubic ribbon path", "energy stream", 3, "Right side of Orb plume to photo contact", "Follow primary stream with a rightward sweep", "F0 SVG; direction inferred from image", "MEDIUM"),
    "A05": ("Gold energy filament", "Visible hairline cubic path", "energy filament", 6, "Orb orbit / plume, then photo contact", "Independent slower gold filament; preserve path segments", "F0 SVG width/color; trajectory partly inferred", "MEDIUM"),
    "A06": ("Energy particle atlas", "Transparent RGBA sprite atlas; visible only as placed sprites", "particles", 7, "Along active stream and around Orb/photo contact", "Attach sprites to release fronts; deterministic frame-time motion", "F0 atlas alpha and sprite cells; placements inferred", "LOW"),
    "A07": ("Water droplet atlas", "Transparent RGBA sprite atlas; visible only as placed droplets", "water droplets", 8, "Near plume and Orb/contact wake", "Drift with local stream direction; do not tile as a border", "F0 atlas alpha and sprite cells; placements inferred", "LOW"),
    "A08": ("Orb source glow mask", "RGBA optical mask input", "source bloom", 0, "Orb release origin", "Pulse from the existing Orb release state", "F0 RGBA pixels; Orb anchor from A01", "MEDIUM"),
    "A09": ("Photo contact glow mask", "RGBA optical mask input", "contact bloom", 9, "Live photo contact point", "Activate only on validated PHOTO_CONTACT", "F0 RGBA pixels; event gate inferred from product contract", "MEDIUM"),
    "A10": ("Energy flow map", "RGB shader input: direction R/G, strength B", "material input", 4, "UVs for A02–A04", "Advect with shared visual clock; texture is not drawn", "F0 channel contract", "HIGH"),
    "A11": ("Water normal map", "RGB tangent-space shader input", "material input", 5, "UVs for A02–A04", "Sample with flow; texture is not drawn", "F0 material contract", "HIGH"),
    "A12": ("Energy alpha coverage mask", "Single-channel L8 shader coverage input", "material input", None, "Cross-section of the stream ribbons", "Modulates ribbon coverage; texture is not drawn", "F0 material contract and file pixels", "HIGH"),
    "A13": ("Energy color LUT", "RGBA color lookup texture", "material input", None, "Along stream energy progress", "Color lookup only; texture is not a standalone flare", "F0 LUT definition", "HIGH"),
    "A14": ("Aggregate path geometry", "Editable SVG plus JSON path source", "geometry control", None, "Orb-to-photo path coordinate frame", "Authoritative edit/inspection source for the A path family; avoid drawing a duplicate", "F0 vector/JSON definitions", "HIGH"),
    "A15": ("A material/layer configuration", "JSON material and draw-order configuration", "material configuration", None, "A group", "Controls order, blend, alpha cap, and shared clock", "F0 configuration", "HIGH"),
    "B01": ("Rounded photo boundary", "Geometry reference/clip input; not a visible border", "geometry control", None, "Live rounded photo bounds", "Rebuild from actual PhotoFrameGeometry; do not draw as a fixed stroke", "F0 geometry definition + measured reference frame", "MEDIUM"),
    "B02": ("Main perimeter ribbon", "Visible live-edge water ribbon centerline", "main water-light body", 4, "Photo rounded perimeter; contact at bottom-center", "Two fronts travel from contact around the live arc; reveal and width are nonuniform", "F0 SVG geometry; dynamic alpha is preview state only", "MEDIUM"),
    "B03": ("Left secondary ribbon", "Visible secondary ribbon path", "secondary water light", 2, "Photo left edge and left corners", "Flow with a phase offset from B02", "F0 SVG geometry; phase inferred", "LOW"),
    "B04": ("Right secondary ribbon", "Visible secondary ribbon path", "secondary water light", 3, "Photo right edge and right corners", "Flow with a phase offset from B02/B03", "F0 SVG geometry; phase inferred", "LOW"),
    "B05": ("Emerald energy filament", "Visible thin green path; current F0 path crosses the photo interior", "emerald energy lane", 5, "F0 path begins at left lower side, cuts through the photo interior, then bends to bottom-right", "Do not ship the authored route as a perimeter lane; requires reviewed geometry correction or a resolved source path", "F0 SVG path is explicit but conflicts with the reference-region role", "LOW"),
    "B06": ("Gold energy filament", "Visible thin gold path; current F0 path crosses the photo interior", "gold energy lane", 6, "F0 path starts upper-left, follows the top edge, then cuts diagonally across photo toward bottom-right", "Do not ship the authored route as perimeter glints; requires reviewed geometry correction or a resolved source path", "F0 SVG path is explicit but conflicts with the reference-region role", "LOW"),
    "B07": ("Top-left corner loop", "Independent visible Bezier loop", "corner water loop", 7, "Top-left photo corner", "Activate as the left contact front reaches the corner", "F0 SVG geometry; corner assignment inferred", "MEDIUM"),
    "B08": ("Top-right corner loop", "Independent visible Bezier loop", "corner water loop", 7, "Top-right photo corner", "Activate as the right contact front reaches the corner", "F0 SVG geometry; corner assignment inferred", "MEDIUM"),
    "B09": ("Bottom-left corner loop", "Independent visible Bezier loop", "corner water loop", 7, "Bottom-left photo corner", "Activate after the left bottom segment propagates", "F0 SVG geometry; corner assignment inferred", "MEDIUM"),
    "B10": ("Bottom-right corner loop", "Independent visible Bezier loop", "corner water loop", 7, "Bottom-right photo corner", "Activate after the right bottom segment propagates", "F0 SVG geometry; corner assignment inferred", "MEDIUM"),
    "B11": ("Sparkle sprite atlas", "Transparent RGBA sprite atlas; shader/quad input", "particles", 8, "Active flow fronts, corner joins, contact point", "Emit only from currently active perimeter arc locations", "F0 atlas alpha; placement inferred", "LOW"),
    "B12": ("Droplet sprite atlas", "Transparent RGBA sprite atlas; shader/quad input", "water droplets", 9, "Near active arc and corner wake", "Follow the local flow direction; no uniform scatter", "F0 atlas alpha; placement inferred", "LOW"),
    "B13": ("Perimeter flow map", "RGB shader input: direction R/G, strength B", "material input", 10, "UVs along live perimeter lanes", "Advect existing ribbons; texture itself is not drawn", "F0 channel contract", "HIGH"),
    "B14": ("Perimeter normal map", "RGB tangent-space shader input", "material input", 11, "UVs along live perimeter ribbons", "Drive refractive highlights; texture itself is not drawn", "F0 material contract", "HIGH"),
    "B15": ("Four alpha coverage masks", "Four L8 shader coverage maps", "material input", 12, "Main/emerald/secondary/gold lane cross-sections", "Modulate each lane's alpha/width coverage; not four visible textures", "F0 file dimensions/pixels and material contract", "HIGH"),
    "B16": ("Six local bloom masks", "L8 local optical bloom inputs", "contact/corner highlight", 1, "Four corners, top join, bottom contact", "Pulse only on corresponding contact/join receipts", "F0 mask locations; runtime event association inferred", "MEDIUM"),
    "B17": ("Perimeter color LUT", "RGBA color lookup texture", "material input", None, "Progress along water-light flow", "Resolve ice/cyan/emerald/gold colors; not drawn as a band", "F0 LUT definition", "HIGH"),
    "B18": ("B material/layer configuration", "JSON material and draw-order configuration", "material configuration", None, "B group", "Defines ownership/order/clock/mapping, not a visible layer", "F0 configuration", "HIGH"),
}


def font(size: int = 14):
    try:
        return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", size)
    except OSError:
        return ImageFont.load_default()


def color_hex(value: str, alpha: int = 255):
    value = value.lstrip("#")
    if len(value) == 3:
        value = "".join(c * 2 for c in value)
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def parse_path(d: str, samples_per_curve: int = 24):
    """Sample the F0 subset of SVG path data (M/C/Z), preserving all cubic segments."""
    tokens = NUMBER_OR_COMMAND.findall(d)
    i, command, current, start = 0, None, None, None
    points, subpaths = [], []
    while i < len(tokens):
        if tokens[i].isalpha():
            command = tokens[i]
            i += 1
            if command.upper() == "Z":
                if start is not None and current is not None:
                    points.append(start)
                    current = start
                continue
        if command is None:
            break
        if command.upper() == "M":
            if len(points) > 1:
                subpaths.append(points)
            points = []
            x, y = float(tokens[i]), float(tokens[i + 1])
            i += 2
            current = (x, y)
            start = current
            points.append(current)
            command = "L" if command.isupper() else "l"
        elif command.upper() == "C":
            while i < len(tokens) and not tokens[i].isalpha():
                vals = [float(v) for v in tokens[i:i + 6]]
                if len(vals) < 6 or current is None:
                    break
                i += 6
                p0 = current
                p1, p2, p3 = (vals[0], vals[1]), (vals[2], vals[3]), (vals[4], vals[5])
                for n in range(1, samples_per_curve + 1):
                    t = n / samples_per_curve
                    omt = 1.0 - t
                    x = omt**3*p0[0] + 3*omt**2*t*p1[0] + 3*omt*t**2*p2[0] + t**3*p3[0]
                    y = omt**3*p0[1] + 3*omt**2*t*p1[1] + 3*omt*t**2*p2[1] + t**3*p3[1]
                    points.append((x, y))
                current = p3
        elif command.upper() == "L":
            if i + 1 >= len(tokens) or tokens[i].isalpha():
                continue
            x, y = float(tokens[i]), float(tokens[i + 1])
            i += 2
            current = (x, y)
            points.append(current)
        else:
            raise ValueError(f"Unsupported SVG path command {command!r}: {d[:160]}")
    if len(points) > 1:
        subpaths.append(points)
    return subpaths


def svg_paths(data: bytes):
    root = ET.fromstring(data)
    view = [float(v) for v in root.attrib.get("viewBox", "0 0 0 0").split()]
    paths = []
    for node in root.findall(f"{SVG_NS}path"):
        paths.append({
            "id": node.attrib.get("id", ""),
            "subpaths": parse_path(node.attrib.get("d", "")),
            "stroke": node.attrib.get("stroke", "#FFFFFF"),
            "stroke_width": float(node.attrib.get("stroke-width", "1")),
            "opacity": float(node.attrib.get("opacity", "1")),
        })
    return view, paths


def path_bounds(paths):
    pts = [pt for p in paths for line in p["subpaths"] for pt in line]
    if not pts:
        return None
    return [min(p[0] for p in pts), min(p[1] for p in pts), max(p[0] for p in pts), max(p[1] for p in pts)]


def alpha_stats(image: Image.Image):
    ch = image.getchannel("A")
    hist = ch.histogram()
    total = image.width * image.height
    def percentile(p):
        threshold = int((total - 1) * p)
        acc = 0
        for value, count in enumerate(hist):
            acc += count
            if acc > threshold:
                return value
        return 255
    return {
        "min": ch.getextrema()[0], "max": ch.getextrema()[1],
        "mean": round(sum(i * n for i, n in enumerate(hist)) / total, 3),
        "p01": percentile(.01), "p10": percentile(.10), "p50": percentile(.50),
        "p90": percentile(.90), "p99": percentile(.99),
        "nonzeroPixels": sum(hist[1:]), "pixelsAbove16": sum(hist[17:]),
        "pixelsAbove128": sum(hist[129:]), "pixelsAbove224": sum(hist[225:]),
        "nonzeroBounds": list(ch.getbbox()) if ch.getbbox() else None,
    }


def gray_stats(image: Image.Image):
    ch = image.convert("L")
    hist = ch.histogram()
    total = ch.width * ch.height
    return {
        "min": ch.getextrema()[0], "max": ch.getextrema()[1],
        "mean": round(sum(i * n for i, n in enumerate(hist)) / total, 3),
        "nonzeroPixels": sum(hist[1:]), "pixelsAbove128": sum(hist[129:]),
        "boundsAbove0": list(ch.getbbox()) if ch.getbbox() else None,
    }


def dominant_colors(image: Image.Image, limit=6):
    rgba = image.convert("RGBA")
    pixels = [(r, g, b) for r, g, b, a in rgba.getdata() if a >= 64]
    if not pixels:
        return []
    quant = Image.new("RGB", (len(pixels), 1))
    quant.putdata(pixels)
    quant = quant.quantize(colors=limit, method=Image.Quantize.MEDIANCUT)
    pal = quant.getpalette() or []
    hist = quant.getcolors(maxcolors=len(pixels)) or []
    out = []
    for count, index in sorted(hist, reverse=True)[:limit]:
        rgb = pal[index * 3:index * 3 + 3]
        out.append({"hex": "#%02X%02X%02X" % tuple(rgb), "shareOfAlphaVisiblePixels": round(count / len(pixels), 4)})
    return out


def source_metadata(z: zipfile.ZipFile, rel: str):
    data = z.read(rel)
    suffix = Path(rel).suffix.lower()
    if suffix == ".png":
        im = Image.open(__import__("io").BytesIO(data))
        im.load()
        item = {"nativeSizePx": [im.width, im.height], "mode": im.mode, "nativeAlphaChannel": "A" in im.getbands()}
        if "A" in im.getbands():
            item["alphaProfile"] = alpha_stats(im)
            item["colorSamples"] = dominant_colors(im)
        elif im.mode == "L":
            item["coverageProfile"] = gray_stats(im)
        else:
            item["colorSamples"] = dominant_colors(im.convert("RGBA"))
        return item
    if suffix == ".svg":
        view, paths = svg_paths(data)
        b = path_bounds(paths)
        return {
            "nativeSizePx": [int(view[2]), int(view[3])], "mode": "SVG_VECTOR",
            "nativeAlphaChannel": False,
            "vector": {"viewBox": view, "pathIds": [p["id"] for p in paths],
                       "pathBoundsPx": b,
                       "stroke": paths[0]["stroke"] if paths else None,
                       "strokeWidthPx": paths[0]["stroke_width"] if paths else None,
                       "opacity": paths[0]["opacity"] if paths else None,
                       "pathCount": len(paths)},
        }
    if suffix == ".json":
        d = json.loads(data)
        size = d.get("canvas_px") or d.get("reference_canvas_px") or d.get("view_box_px")
        return {"nativeSizePx": size, "mode": "JSON", "nativeAlphaChannel": False,
                "jsonKeys": sorted(d.keys())}
    return {"nativeSizePx": None, "mode": suffix[1:].upper(), "nativeAlphaChannel": False}


def map_path_bounds(group, bounds):
    if not bounds:
        return None
    x0, y0, x1, y1 = bounds
    if group == "A":
        return [round(x0 / W, 6), round(y0 / H, 6), round(x1 / W, 6), round(y1 / H, 6)]
    bx0, by0, bx1, by1 = B_FRAME
    return [round((bx0 + x0 / 1000 * (bx1 - bx0)) / W, 6),
            round((by0 + y0 / 1200 * (by1 - by0)) / H, 6),
            round((bx0 + x1 / 1000 * (bx1 - bx0)) / W, 6),
            round((by0 + y1 / 1200 * (by1 - by0)) / H, 6)]


def make_mapping(z, manifest):
    mapping = []
    for row in manifest["resources"]:
        rid, group = row["resource_id"], row["group"]
        name, responsibility, layer, order, position, motion, evidence, confidence = META[rid]
        source_files = []
        vector_widths = []
        vector_opacities = []
        bounds = []
        colors = []
        for rel in row["files"]:
            info = source_metadata(z, rel)
            source_files.append({"path": rel, **info})
            colors.extend(info.get("colorSamples", []))
            vec = info.get("vector")
            if vec:
                vector_widths.append(vec["strokeWidthPx"])
                vector_opacities.append(vec["opacity"])
                if vec.get("stroke"):
                    colors.append({"hex": vec["stroke"], "source": "SVG stroke attribute"})
                if vec["pathBoundsPx"]:
                    bounds.append(vec["pathBoundsPx"])
        merged_bounds = None
        if bounds:
            merged_bounds = [min(b[0] for b in bounds), min(b[1] for b in bounds),
                             max(b[2] for b in bounds), max(b[3] for b in bounds)]
        target_width = None
        if vector_widths:
            if group == "A":
                target_width = {"nativeStrokePx": vector_widths[0], "referencePxX": vector_widths[0], "referencePxY": vector_widths[0]}
            else:
                sx, sy = (B_FRAME[2]-B_FRAME[0])/1000, (B_FRAME[3]-B_FRAME[1])/1200
                target_width = {"nativeStrokePx": vector_widths[0], "referencePxX": round(vector_widths[0]*sx, 2), "referencePxY": round(vector_widths[0]*sy, 2)}
        if merged_bounds:
            normalized = map_path_bounds(group, merged_bounds)
            bounds_space = "reference_image_normalized_941x1672"
        elif group == "A":
            normalized = [0.0, 0.0, 1.0, 1.0]
            bounds_space = "resource_uv_or_canvas"
        else:
            normalized = [round(B_FRAME[0]/W, 6), round(B_FRAME[1]/H, 6), round(B_FRAME[2]/W, 6), round(B_FRAME[3]/H, 6)]
            bounds_space = "live_photo_frame_normalized_reference_estimate"
        preview_bounds = {
            "A06": [394, 1167, 543, 1370], "A07": [377, 1198, 559, 1420],
            "A08": [342, 1320, 598, 1576], "A09": [378, 1060, 562, 1194],
            "B11": [136, 192, 805, 1112], "B12": [118, 471, 822, 1145],
            "B16": [118, 142, 822, 1180],
        }
        if rid in preview_bounds:
            x0,y0,x1,y1=preview_bounds[rid]
            normalized=[round(x0/W,6),round(y0/H,6),round(x1/W,6),round(y1/H,6)]
            bounds_space="reference_image_normalized_941x1672_preview_placement"
        position_data={"anchor":position,"pathBoundsSourcePx":merged_bounds}
        if rid=="A01":
            photo=[0.096,0.071,0.905,0.679]
            orb_center=[0.5,0.866]
            radius_y=0.119*W/H
            position_data["anchorCoordinates"]={
                "coordinateSpace":"normalized_reference_canvas_top_left_origin",
                "photoFrameLTRB":photo,
                "orbCenterUV":orb_center,
                "orbTopEmitterUV":[0.5,round(orb_center[1]-radius_y,6)],
                "orbRadiusNormalizedToCanvasWidth":0.119,
                "photoBottomCenterUV":[round((photo[0]+photo[2])/2,6),photo[3]],
                "runtimeRule":"resolve photo contact from live PhotoFrameGeometry; do not use these preview UVs as device constants",
            }
        mapping.append({
            "resourceId": rid,
            "resourceName": name,
            "filePaths": row["files"],
            "resourceType": row["source_type"],
            "renderKind": responsibility,
            "nativeFiles": source_files,
            "nativeSizePx": source_files[0].get("nativeSizePx"),
            "nativeAlpha": {"hasAlphaChannel": any(f.get("nativeAlphaChannel") for f in source_files),
                            "profiles": [{"path": f["path"], **f.get("alphaProfile", f.get("coverageProfile", {}))} for f in source_files if f.get("alphaProfile") or f.get("coverageProfile")]},
            "color": {"sourceColors": colors[:8], "description": row["purpose"]},
            "reference": "A — 03_灵动水能释放.png" if group == "A" else "B — 05_PATH_TO_FISH_光丝寻鱼.png",
            "visualRegion": row["purpose"] + " | " + position,
            "normalizedBounds": {"space": bounds_space, "boundsLTRB": normalized,
                                 "confidence": confidence,
                                 "transformNote": "A path coordinates use 941×1672 reference space; B paths map from 1000×1200 to the measured photo frame; data textures use UV space."},
            "visualResponsibility": responsibility,
            "renderLayer": layer,
            "zOrderBackToFront": order,
            "width": {"sourceStrokeAndMappedPreview": target_width,
                      "relativeToReferencePhotoWidthPct": round((target_width["referencePxX"]/760)*100, 3) if target_width else None,
                      "note": "Texture/control inputs have no visible geometric width. Raster sprite placement size is marked as preview estimate in README."},
            "position": position_data,
            "alphaTarget": {"sourceProfilePreserved": True,
                            "sourceVectorOpacity": vector_opacities[0] if vector_opacities else None,
                            "preview": "Use source RGBA alpha/vector opacity; where animated, multiply by a separate reveal/flow coverage mask. Reference-composited opacity cannot be recovered from a flattened screenshot."},
            "blendMode": ("ONE,ONE_MINUS_SRC_ALPHA" if rid == "A08" else
                          "SRC_ALPHA,ONE_MINUS_SRC_ALPHA" if rid == "A02" else
                          "not specified by F0 config; use owning material default" if rid in {"A03","A04","A05","A06","A07","A09"} else
                          "SOURCE_OR_CONTROL_DEFINED; verify runtime binding"),
            "motion": motion,
            "renderOwner": ("TaskEnergyRibbonRenderer / PerimeterWaterLightRenderer adapter contract; F0 resources are not wired into production" if group == "A" else "PerimeterWaterLightRenderer adapter contract; F0 resources are not wired into production"),
            "evidence": {"kind": evidence, "confidence": confidence,
                         "notes": "Flattened reference pixels contain blended photo/light values; resource-specific source alpha or exact runtime intensity is not directly measurable."},
            "resourceManifestPurpose": row["purpose"],
        })
    return mapping


def mapping_markdown(mapping):
    def cell(value):
        return str(value).replace("|", "\\|").replace("\n", " ")
    rows = [
        "# RESOURCE VISUAL MAPPING V1.0",
        "",
        "完整机器数据见 `RESOURCE_VISUAL_MAPPING_V1.0.json`。本表把资源包里真实路径、类型、尺寸、alpha/coverage、颜色、归一化映射位置、职责、层级、宽度、混合和运动依据逐项列出。预览定位是设计映射，不是设备像素常量。",
        "",
        "| ID / 名称 | ZIP 内源路径 | 类型 / 原始尺寸 | Alpha / Coverage | 源色 | 对应图 / 归一化边界 | 职责 / 层级 / Z | 宽度 / alpha / blend | 运动 / 证据 |",
        "|---|---|---|---|---|---|---|---|---|",
    ]
    for item in mapping:
        files = "<br>".join(cell(x) for x in item["filePaths"])
        types = "<br>".join(f"{x['mode']} {x['nativeSizePx']}" for x in item["nativeFiles"])
        profiles=[]
        for f in item["nativeFiles"]:
            prof=f.get("alphaProfile") or f.get("coverageProfile")
            if prof:
                kind="A" if "alphaProfile" in f else "L8"
                profiles.append(f"{kind} min/max {prof['min']}/{prof['max']}; p50/p90/p99 {prof.get('p50','—')}/{prof.get('p90','—')}/{prof.get('p99','—')}; bbox {prof.get('nonzeroBounds',prof.get('boundsAbove0'))}")
        alpha="<br>".join(profiles) if profiles else ("无独立 alpha" if not item["nativeAlpha"]["hasAlphaChannel"] else "源 Alpha 通道")
        colors="<br>".join(x["hex"] for x in item["color"]["sourceColors"][:5]) or "纹理输入 / 无 RGB 绘制色"
        bounds=item["normalizedBounds"]
        anchor=item["position"].get("anchorCoordinates",item["position"].get("anchor"))
        btxt=f"{bounds['space']}: {bounds['boundsLTRB']} ({bounds['confidence']})<br>anchor {json.dumps(anchor,ensure_ascii=False)}"
        width=item["width"]["sourceStrokeAndMappedPreview"]
        wtxt=(f"src {width['nativeStrokePx']}px → ref {width['referencePxX']}×{width['referencePxY']}px; "
              f"photo width {item['width']['relativeToReferencePhotoWidthPct']}%" if width else "无可见几何 stroke")
        opacity=item["alphaTarget"]["sourceVectorOpacity"]
        atxt=f"{wtxt}; src vector α={opacity if opacity is not None else 'n/a'}; {item['blendMode']}"
        ztxt=f"{item['renderLayer']} / Z={item['zOrderBackToFront'] if item['zOrderBackToFront'] is not None else 'control'}"
        evidence=f"{item['evidence']['kind']} ({item['evidence']['confidence']}); {item['motion']}"
        rows.append("| " + " | ".join(cell(x) for x in [
            f"**{item['resourceId']}** {item['resourceName']}",files,types,alpha,colors,
            item['reference']+"<br>"+btxt,item['visualResponsibility']+"<br>"+ztxt,atxt,evidence
        ]) + " |")
    rows += [
        "",
        "## Alpha 与颜色边界",
        "",
        "- RGBA 像素 alpha、L8 coverage mask 和 SVG stroke opacity 是三个不同量。JSON 中逐文件保存了完整直方图摘要；可见叠加只保留来源 alpha 与 SVG opacity，不把屏幕参考图反推成精确 alpha。",
        "- `sourceColors` 对 SVG 来自 stroke 属性，对 PNG 来自可见像素量化；照片自身颜色与叠加光带已混合，不能由扁平参考图精确分离。",
        "- B05/B06 的路径几何确实跨越照片内部，与外围水光职责冲突。预览故意保留该问题，映射和准入状态不得标成完整通过。",
        "- 纹理、Flow、Normal、Alpha Mask、LUT、JSON 和 B01 几何控制不应作为独立可见图层绘制。",
        "",
    ]
    return "\n".join(rows)


def checker(size, cell=16):
    im = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    for y in range(0, size[1], cell):
        for x in range(0, size[0], cell):
            d.rectangle((x, y, x+cell-1, y+cell-1), fill=CHECK_A if (x//cell+y//cell)%2 == 0 else CHECK_B)
    return im


def draw_svg(paths, canvas, xscale=1.0, yscale=1.0, xoff=0.0, yoff=0.0, opacity_scale=1.0, dynamic=None):
    draw = ImageDraw.Draw(canvas, "RGBA")
    for path in paths:
        width = max(1, round(path["stroke_width"] * (abs(xscale)+abs(yscale))*0.5))
        rgba = color_hex(path["stroke"], max(0, min(255, round(255*path["opacity"]*opacity_scale))))
        for line in path["subpaths"]:
            pts = [(xoff+x*xscale, yoff+y*yscale) for x,y in line]
            if dynamic is None:
                if len(pts) > 1:
                    draw.line(pts, fill=rgba, width=width, joint="curve")
                    rad = width/2
                    for x,y in (pts[0], pts[-1]):
                        draw.ellipse((x-rad,y-rad,x+rad,y+rad), fill=rgba)
            else:
                fractions = dynamic.get("fractions", [])
                active = dynamic.get("active", lambda f: True)
                modulate = dynamic.get("modulate", lambda f: 1.0)
                for idx,(p0,p1) in enumerate(zip(pts,pts[1:])):
                    f = fractions[min(idx,len(fractions)-1)] if fractions else idx/max(1,len(pts)-2)
                    if not active(f):
                        continue
                    alpha = max(0,min(255,round(rgba[3]*modulate(f))))
                    if alpha == 0:
                        continue
                    c=rgba[:3]+(alpha,)
                    draw.line((p0,p1), fill=c, width=width)


def paste_native_rgba(layer: Image.Image, source: Image.Image, center, size):
    src = source.convert("RGBA").resize(size, Image.Resampling.LANCZOS)
    layer.alpha_composite(src, (int(center[0]-size[0]/2), int(center[1]-size[1]/2)))


def paste_atlas_cell(layer, atlas: Image.Image, cols, rows, index, center, size):
    cw, ch = atlas.width//cols, atlas.height//rows
    x=(index%cols)*cw; y=(index//cols)*ch
    tile=atlas.crop((x,y,x+cw,y+ch)).convert("RGBA")
    paste_native_rgba(layer,tile,center,size)


def alpha_composite_local(target: Image.Image, source: Image.Image, dest):
    target.alpha_composite(source.convert("RGBA"), dest)


def load_rgba(z, rel):
    return Image.open(__import__("io").BytesIO(z.read(rel))).convert("RGBA")


def load_l(z, rel):
    return Image.open(__import__("io").BytesIO(z.read(rel))).convert("L")


def render_a_overlay(z):
    overlay=Image.new("RGBA",(W,H),(0,0,0,0))
    # The two glow masks are source RGBA inputs; they are neither colorized nor alpha-boosted.
    source=load_rgba(z,"source/orb-energy-release/textures/A08_source_glow_mask_rgba.png")
    paste_native_rgba(overlay,source,(470,1448),(255,255))
    # Paths are kept in their authored 941×1672 reference coordinate space.
    for rid in ("A02","A03","A04","A05"):
        rel=f"source/orb-energy-release/geometry/{rid}_{ {'A02':'main_energy_stream','A03':'secondary_ribbon_left','A04':'secondary_ribbon_right','A05':'gold_energy_filament'}[rid] }.svg"
        _,paths=svg_paths(z.read(rel))
        draw_svg(paths,overlay)
    atlas=load_rgba(z,"source/orb-energy-release/sprites/A06_energy_particle_atlas_4x4.png")
    for idx,pt,sz in [(1,(403,1256),(18,18)),(6,(534,1248),(16,16)),(10,(407,1350),(21,21)),(13,(531,1360),(14,14)),(4,(476,1175),(17,17)),(8,(458,1310),(12,12))]:
        paste_atlas_cell(overlay,atlas,4,4,idx,pt,sz)
    drops=load_rgba(z,"source/orb-energy-release/sprites/A07_water_droplet_atlas_4x2.png")
    for idx,pt,sz in [(0,(386,1210),(18,23)),(3,(548,1210),(17,21)),(5,(386,1385),(15,20)),(6,(558,1410),(16,19)),(2,(450,1295),(12,16))]:
        paste_atlas_cell(overlay,drops,4,2,idx,pt,sz)
    contact=load_rgba(z,"source/orb-energy-release/textures/A09_photo_contact_glow_mask_rgba.png")
    paste_native_rgba(overlay,contact,(470,1127),(184,134))
    return overlay


def render_b_overlay(z):
    # B references are mapped through the measured photo frame. The geometry is rasterized in its
    # own 1000×1200 space, then transformed onto the actual 941×1672 reference without modifying it.
    local=Image.new("RGBA",(1000,1200),(0,0,0,0))
    flow=Image.open(__import__("io").BytesIO(z.read("source/photo-perimeter/textures/B13_perimeter_flow_map_rgb.png"))).convert("RGB")
    flow_samples=[flow.getpixel((x,128))[2]/255 for x in range(256)]
    b02_rel="source/photo-perimeter/geometry/B02_main_perimeter_ribbon.svg"
    _,b02=svg_paths(z.read(b02_rel))
    # Static evidence represents one propagation snapshot: two fronts originate at bottom-center,
    # stop just short of top convergence, and carry an asymmetric flow-map-driven brightness.
    main=b02[0]
    pts=main["subpaths"][0]
    start=min(range(len(pts)),key=lambda n:(pts[n][0]-500)**2+(pts[n][1]-1182)**2)
    npts=len(pts)
    def arc_fraction(idx): return ((idx-start)%npts)/npts
    def active(f):
        d=min(f,1-f)*2
        # This is deliberately an incomplete-contact snapshot: energy is only partway up the
        # left and right edges. It cannot be mistaken for a static rounded-rectangle border.
        return d < .48
    def modulation(f):
        d=min(f,1-f)*2
        tx=int((f%1)*255)
        strength=flow_samples[tx]
        pulse=.58+.32*(.5+.5*math.sin(2*math.pi*(f*3.0)+.7))
        front=max(.26,min(1.0,(.93-d)/.12))
        return max(0.0,min(1.0,strength*pulse*front))
    draw_svg([main],local,dynamic={"fractions":[arc_fraction(i) for i in range(npts)],"active":active,"modulate":modulation})
    for rid,slug in [("B03","secondary_ribbon_left"),("B04","secondary_ribbon_right")]:
        _,paths=svg_paths(z.read(f"source/photo-perimeter/geometry/{rid}_{slug}.svg"))
        for path in paths:
            def local_mod(f,rid=rid):
                p=.42+.34*(.5+.5*math.sin(2*math.pi*(f*2.4)+(0.8 if rid in {"B03","B05"} else 2.1)))
                return p
            # Keep both secondary paths in a moving lower-edge phase.
            draw_svg([path],local,dynamic={"fractions":[i/max(1,len(path['subpaths'][0])-1) for i in range(len(path['subpaths'][0]))],"active":lambda f: f >= .48,"modulate":local_mod})
    for rid in ("B07","B08","B09","B10"):
        _,paths=svg_paths(z.read(f"source/photo-perimeter/geometry/{rid}_independent_corner_loop.svg"))
        draw_svg(paths,local,opacity_scale=0.86)
    # B16 is a mask/material input, not a visible rectangle. Show it in the contact/alpha sheets;
    # do not tint its full rectangular canvas into the photo composite.
    # Sprite placements are a preview time-slice; source atlas alpha remains unchanged.
    sparkles=load_rgba(z,"source/photo-perimeter/sprites/B11_sparkle_atlas_4x4.png")
    sparkle_placements=[(0,(68,72),(28,28)),(5,(930,72),(24,24)),(10,(72,690),(19,19)),(15,(930,680),(24,24)),(3,(82,1100),(27,27)),(12,(920,1095),(26,26))]
    for idx,pt,size in sparkle_placements: paste_atlas_cell(local,sparkles,4,4,idx,pt,size)
    droplets=load_rgba(z,"source/photo-perimeter/sprites/B12_droplet_atlas_4x2.png")
    for idx,pt,size in [(0,(45,420),(17,23)),(3,(955,390),(16,22)),(4,(50,880),(15,21)),(6,(950,870),(17,22)),(1,(205,1150),(14,18)),(5,(785,1150),(15,19))]:
        paste_atlas_cell(local,droplets,4,2,idx,pt,size)
    bx0,by0,bx1,by1=B_FRAME
    mapped=local.resize((round(bx1-bx0),round(by1-by0)),Image.Resampling.LANCZOS)
    overlay=Image.new("RGBA",(W,H),(0,0,0,0))
    overlay.alpha_composite(mapped,(round(bx0),round(by0)))
    return overlay


def render_b_unresolved_paths(z):
    """Keep misrouted B05/B06 visible as separate audit evidence, not perimeter output."""
    local=Image.new("RGBA",(1000,1200),(0,0,0,0))
    for rid,slug in [("B05","emerald_filament"),("B06","gold_filament")]:
        _,paths=svg_paths(z.read(f"source/photo-perimeter/geometry/{rid}_{slug}.svg"))
        draw_svg(paths,local)
    bx0,by0,bx1,by1=B_FRAME
    mapped=local.resize((round(bx1-bx0),round(by1-by0)),Image.Resampling.LANCZOS)
    overlay=Image.new("RGBA",(W,H),(0,0,0,0))
    overlay.alpha_composite(mapped,(round(bx0),round(by0)))
    reference=Image.open(REF_B).convert("RGBA")
    composite=Image.alpha_composite(reference,overlay)
    d=ImageDraw.Draw(composite,"RGBA")
    d.rounded_rectangle((18,12,530,48),radius=8,fill=(4,25,36,210))
    d.text((28,19),"AUDIT ONLY  |  raw B05 emerald + B06 gold routes",font=font(16),fill=(245,250,250,255))
    return overlay,composite


def crop_tile(source: Image.Image, box, size):
    return source.crop(box).resize(size,Image.Resampling.LANCZOS)


def resource_visual(z, rel, size=(190,124)):
    suffix=Path(rel).suffix.lower()
    if suffix==".png":
        im=Image.open(__import__("io").BytesIO(z.read(rel))).convert("RGBA")
        # Atlases and control maps are shown as the actual texture; transparent images use checker.
        if "A" in im.getbands() and im.getchannel("A").getextrema()[0] < 255:
            canvas=checker(size)
            thumb=ImageOps.contain(im,size,Image.Resampling.LANCZOS)
            canvas.alpha_composite(thumb,((size[0]-thumb.width)//2,(size[1]-thumb.height)//2))
            return canvas
        return ImageOps.contain(im,size,Image.Resampling.LANCZOS).convert("RGBA")
    if suffix==".svg":
        view,paths=svg_paths(z.read(rel))
        canvas=Image.new("RGBA",size,(9,30,43,255))
        pad=8
        sx=(size[0]-2*pad)/view[2]; sy=(size[1]-2*pad)/view[3]
        scale=min(sx,sy)
        draw_svg(paths,canvas,xscale=scale,yscale=scale,xoff=pad,yoff=pad,opacity_scale=.95)
        return canvas
    # Configuration/control JSON is rendered as a labeled card, not a fabricated visible layer.
    canvas=Image.new("RGBA",size,(21,46,57,255))
    d=ImageDraw.Draw(canvas)
    d.rectangle((4,4,size[0]-5,size[1]-5),outline=(67,110,121,255),width=2)
    raw=z.read(rel).decode("utf-8",errors="replace")[:170]
    y=8
    for line in [raw[i:i+32] for i in range(0,len(raw),32)][:4]:
        d.text((10,y),line,font=font(11),fill=(210,232,235,255)); y+=22
    return canvas


def contact_sheet(z, manifest, group):
    rows=[r for r in manifest["resources"] if r["group"]==group]
    cols=3
    cw,ch=300,198
    canvas=Image.new("RGB",(cols*cw,math.ceil(len(rows)/cols)*ch),(10,28,41))
    d=ImageDraw.Draw(canvas)
    for idx,row in enumerate(rows):
        x=(idx%cols)*cw; y=(idx//cols)*ch
        d.rounded_rectangle((x+4,y+4,x+cw-5,y+ch-5),radius=8,fill=(18,43,56),outline=(55,94,110),width=1)
        tile=resource_visual(z,row["files"][0],(cw-22,140))
        canvas.paste(tile.convert("RGB"),(x+11,y+10))
        title=f"{row['resource_id']}  {row['slug']}"
        d.text((x+10,y+153),title,font=font(15),fill=(235,248,249))
        d.text((x+10,y+174),row["source_type"],font=font(11),fill=(162,199,205))
    return canvas


def alpha_board(z, group):
    if group=="A":
        sources=[("A06 sprite alpha","source/orb-energy-release/sprites/A06_energy_particle_atlas_4x4.png","A"),
                 ("A07 droplet alpha","source/orb-energy-release/sprites/A07_water_droplet_atlas_4x2.png","A"),
                 ("A08 source glow","source/orb-energy-release/textures/A08_source_glow_mask_rgba.png","A"),
                 ("A09 contact glow","source/orb-energy-release/textures/A09_photo_contact_glow_mask_rgba.png","A"),
                 ("A12 coverage (L8)","source/orb-energy-release/textures/A12_energy_alpha_mask_l.png","L"),
                 ("A13 LUT alpha (opaque)","source/orb-energy-release/textures/A13_energy_color_lut_rgba.png","A")]
    else:
        sources=[("B11 sparkle alpha","source/photo-perimeter/sprites/B11_sparkle_atlas_4x4.png","A"),
                 ("B12 droplet alpha","source/photo-perimeter/sprites/B12_droplet_atlas_4x2.png","A"),
                 ("B15 main coverage","source/photo-perimeter/textures/B15_alpha_coverage_main_l.png","L"),
                 ("B15 emerald coverage","source/photo-perimeter/textures/B15_alpha_coverage_emerald_l.png","L"),
                 ("B15 secondary coverage","source/photo-perimeter/textures/B15_alpha_coverage_secondary_l.png","L"),
                 ("B15 gold coverage","source/photo-perimeter/textures/B15_alpha_coverage_gold_l.png","L"),
                 ("B16 top-left local bloom","source/photo-perimeter/textures/B16_local_bloom_top_left_l.png","L"),
                 ("B16 bottom contact bloom","source/photo-perimeter/textures/B16_local_bloom_bottom_contact_l.png","L"),
                 ("B17 LUT alpha (opaque)","source/photo-perimeter/textures/B17_perimeter_color_lut_rgba.png","A")]
    cols=3; cw,ch=400,260
    canvas=Image.new("RGB",(cols*cw,math.ceil(len(sources)/cols)*ch),(12,31,44))
    d=ImageDraw.Draw(canvas)
    for idx,(label,rel,kind) in enumerate(sources):
        x=(idx%cols)*cw;y=(idx//cols)*ch
        d.text((x+12,y+8),label,font=font(15),fill=(235,246,246))
        im=Image.open(__import__("io").BytesIO(z.read(rel)))
        if kind=="A":
            alpha=im.convert("RGBA").getchannel("A")
            checker_panel=checker((190,190))
            rgba=Image.new("RGBA",im.size,(245,250,255,0));rgba.putalpha(alpha)
            thumb=ImageOps.contain(rgba,(190,190),Image.Resampling.LANCZOS)
            checker_panel.alpha_composite(thumb,((190-thumb.width)//2,(190-thumb.height)//2))
            canvas.paste(checker_panel.convert("RGB"),(x+12,y+38))
            hist=alpha.histogram(); total=im.width*im.height
            stat=alpha_stats(im.convert("RGBA"))
            prof=[stat["min"],stat["p50"],stat["p90"],stat["p99"],stat["max"]]
        else:
            alpha=im.convert("L")
            thumb=ImageOps.contain(alpha,(190,190),Image.Resampling.NEAREST)
            panel=Image.new("RGB",(190,190),(0,0,0)); panel.paste(thumb.convert("RGB"),((190-thumb.width)//2,(190-thumb.height)//2))
            canvas.paste(panel,(x+12,y+38))
            st=gray_stats(alpha); hist=alpha.histogram(); total=alpha.width*alpha.height
            prof=[st["min"],round(st["mean"]),st["max"],sum(hist[1:]),sum(hist[129:])]
        # Histogram: source alpha/coverage distribution. This does not change the stored assets.
        hx,hy=x+218,y+64; hw,hh=165,116
        d.rectangle((hx,hy,hx+hw,hy+hh),outline=(80,125,138))
        maximum=max(hist) or 1
        for bin_index in range(256):
            value=hist[bin_index]
            if value:
                px=hx+round(bin_index/255*hw)
                py=hy+hh-round(value/maximum*(hh-2))
                d.line((px,hy+hh-1,px,py),fill=(77,218,213),width=1)
        d.text((hx,hy+hh+8),f"min / p50 / p90 / p99 / max",font=font(10),fill=(168,204,210))
        d.text((hx,hy+hh+24),str(prof[:5]),font=font(11),fill=(230,241,242))
        d.text((x+12,y+232),f"{im.size[0]}×{im.size[1]}  mode={im.mode}  source values",font=font(11),fill=(161,196,203))
    return canvas


def b_detail(composite):
    canvas=Image.new("RGB",(1200,1120),(11,29,42)); d=ImageDraw.Draw(canvas)
    boxes=[("TOP LEFT",(38,105,340,415)),("TOP RIGHT",(600,105,903,415)),
           ("BOTTOM LEFT",(38,900,340,1220)),("BOTTOM RIGHT",(600,900,903,1220))]
    for i,(label,box) in enumerate(boxes):
        x=(i%2)*600;y=(i//2)*560
        tile=composite.crop(box).resize((570,500),Image.Resampling.LANCZOS)
        canvas.paste(tile,(x+15,y+45))
        d.text((x+16,y+16),label,font=font(19),fill=(235,247,248))
    d.text((18,1080),"Overlay is a static propagation snapshot; B01 remains a geometry input, not a drawn rectangle.",font=font(14),fill=(162,205,211))
    return canvas


def generate(mapping):
    PREV.mkdir(parents=True,exist_ok=True); REPORTS.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(PACK) as z:
        assert z.testzip() is None
        manifest=json.loads(z.read("shared/resource-layer-manifest.json"))
        a_overlay=render_a_overlay(z)
        b_overlay=render_b_overlay(z)
        a_ref=Image.open(REF_A).convert("RGBA")
        b_ref=Image.open(REF_B).convert("RGBA")
        assert a_ref.size==b_ref.size==(W,H)
        a_composite=Image.alpha_composite(a_ref,a_overlay)
        b_composite=Image.alpha_composite(b_ref,b_overlay)
        b_unresolved_overlay,b_unresolved_composite=render_b_unresolved_paths(z)
        a_overlay.save(PREV/"A_REFERENCE_OVERLAY_RGBA.png")
        a_composite.save(PREV/"A_REFERENCE_COMPOSITE.png")
        b_overlay.save(PREV/"B_REFERENCE_OVERLAY_RGBA.png")
        b_composite.save(PREV/"B_REFERENCE_COMPOSITE.png")
        b_unresolved_overlay.save(PREV/"B_UNRESOLVED_PATHS_OVERLAY_RGBA.png")
        b_unresolved_composite.save(PREV/"B_UNRESOLVED_PATHS_COMPOSITE.png")
        contact_sheet(z,manifest,"A").save(PREV/"A_RESOURCE_CONTACT_SHEET.png")
        contact_sheet(z,manifest,"B").save(PREV/"B_RESOURCE_CONTACT_SHEET.png")
        alpha_board(z,"A").save(PREV/"A_ALPHA_CHECK.png")
        alpha_board(z,"B").save(PREV/"B_ALPHA_CHECK.png")
        b_detail(b_composite).save(PREV/"B_PERIMETER_DETAIL.png")
        mapping_path=HERE/"RESOURCE_VISUAL_MAPPING_V1.0.json"
        mapping_path.write_text(json.dumps(mapping,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
        (HERE/"RESOURCE_VISUAL_MAPPING_V1.0.md").write_text(mapping_markdown(mapping),encoding="utf-8")
        inventory=[]
        for p in sorted(HERE.rglob("*")):
            if p.is_file() and p not in (EVIDENCE_ZIP, REPORTS/"EVIDENCE_PACK_INDEX.json") and "__pycache__" not in p.parts:
                inventory.append({"path":p.relative_to(HERE).as_posix(),"bytes":p.stat().st_size})
        for ref in (REF_A,REF_B):
            inventory.append({"path":"references/"+ref.name,"sourcePath":ref.relative_to(BASE).as_posix(),"bytes":ref.stat().st_size})
        (REPORTS/"EVIDENCE_PACK_INDEX.json").write_text(json.dumps({"files":inventory,"indexExcludedFromOwnList":True,"evidenceZipExcluded":True,"referenceImagesCopiedByteForByte":True},ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
        files=[(p.relative_to(HERE).as_posix(),p) for p in sorted(HERE.rglob("*")) if p.is_file() and p!=EVIDENCE_ZIP and "__pycache__" not in p.parts]
        files.extend(("references/"+ref.name,ref) for ref in (REF_A,REF_B))
        files.sort(key=lambda item:item[0])
        if EVIDENCE_ZIP.exists(): EVIDENCE_ZIP.unlink()
        with zipfile.ZipFile(EVIDENCE_ZIP,"w",zipfile.ZIP_DEFLATED,compresslevel=9) as out:
            for arcname,p in files:
                info=zipfile.ZipInfo(arcname,date_time=(2020,1,1,0,0,0))
                info.compress_type=zipfile.ZIP_DEFLATED
                info.external_attr=0o100644<<16
                out.writestr(info,p.read_bytes(),compress_type=zipfile.ZIP_DEFLATED,compresslevel=9)
        with zipfile.ZipFile(EVIDENCE_ZIP) as out:
            assert out.testzip() is None
            assert len(out.namelist())==len(set(out.namelist()))
        return {"manifestItems":len(mapping),"referenceDecode":"PASS","f0PackageCRC":"PASS",
                "overlayA":list(a_overlay.getchannel("A").getextrema()),
                "overlayB":list(b_overlay.getchannel("A").getextrema()),
                "evidenceZipEntries":len(files),"evidenceZipBytes":EVIDENCE_ZIP.stat().st_size}


def main():
    with zipfile.ZipFile(PACK) as z:
        manifest=json.loads(z.read("shared/resource-layer-manifest.json"))
        ids={r["resource_id"] for r in manifest["resources"]}
        assert ids=={f"A{i:02d}" for i in range(1,16)}|{f"B{i:02d}" for i in range(1,19)}
        for rel in (REF_A,REF_B):
            with Image.open(rel) as im: im.load(); assert im.size==(W,H)
        mapping=make_mapping(z,manifest)
    result=generate(mapping)
    print(json.dumps(result,ensure_ascii=False,indent=2))


if __name__=="__main__":
    main()
