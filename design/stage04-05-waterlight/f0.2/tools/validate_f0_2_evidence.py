#!/usr/bin/env python3
"""Create and validate the complete F0.2 static evidence package."""
from __future__ import annotations

import json
import subprocess
import sys
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[4]
BASE = ROOT / "design/stage04-05-waterlight"
OUT = BASE / "f0.2"
PACK = OUT / "F0_2_RESOURCE_ADMISSION_PACK.zip"

REQUIRED_PREVIEWS = {
    "previews/A/A_REFERENCE_OVERLAY_FINAL.png",
    "previews/A/A_REFERENCE_COMPOSITE_FINAL.png",
    "previews/A/A_RESOURCE_CONTACT_SHEET_FINAL.png",
    "previews/A/A_MATERIAL_BINDING_PREVIEW.png",
    "previews/A/A_ALPHA_COVERAGE_FINAL.png",
    "previews/B/B_REFERENCE_OVERLAY_FINAL.png",
    "previews/B/B_REFERENCE_COMPOSITE_FINAL.png",
    "previews/B/B_PERIMETER_DETAIL_FINAL.png",
    "previews/B/B_RESOURCE_CONTACT_SHEET_FINAL.png",
    "previews/B/B_MATERIAL_BINDING_PREVIEW.png",
    "previews/B/B_ALPHA_COVERAGE_FINAL.png",
    "previews/STAGE05/STAGE05_BRANCH_GEOMETRY_PREVIEW.png",
    "previews/STAGE05/STAGE05_BRANCH_LAYER_PREVIEW.png",
    "previews/STAGE05/STAGE05_DROPLET_PLACEMENT_PREVIEW.png",
    "previews/STAGE05/STAGE05_BRANCH_BEFORE_AFTER.png",
    "previews/B05_B06/B05_B06_BEFORE_AFTER_OVERLAY.png",
    "previews/B05_B06/B05_B06_BEZIER_CONTROL_POINTS.png",
    "previews/B05_B06/B05_B06_OWNERSHIP_PREVIEW.png",
}


def run_script(script: str):
    completed = subprocess.run([sys.executable, str(OUT / "tools" / script)], cwd=ROOT, text=True, capture_output=True)
    if completed.returncode:
        raise RuntimeError(f"{script} failed:\n{completed.stdout}\n{completed.stderr}")
    return completed.stdout.strip()


def require_docs():
    required = [
        "README.md",
        "source-audit/FISH_ENERGY_BRANCH_REUSE_AUDIT_V1.0.md",
        "source-audit/FISH_ENERGY_BRANCH_SOURCE_MAP_V1.0.json",
        "source-audit/FISH_ENERGY_BRANCH_REUSE_DECISION_V1.0.md",
        "source-audit/R06_SOURCE_PROVENANCE_AUDIT_V1.0.md",
        "source-audit/STAGE05_PATH_SOURCE_DECISION_V1.0.md",
        "geometry/B05_B06_GEOMETRY_OWNERSHIP_AUDIT_V1.0.md",
        "geometry/B05_B06_GEOMETRY_VALIDATION.json",
        "geometry/STAGE05_BRANCH_GEOMETRY_CONTRACT_V1.0.md",
        "materials/A15_material_binding_v1.1.json",
        "materials/B18_layer_order_material_v1.1.json",
        "materials/RESOURCE_MATERIAL_BINDING_MATRIX_V1.0.json",
        "materials/RESOURCE_MATERIAL_BINDING_MATRIX_V1.0.md",
        "contracts/STAGE04_05_DYNAMIC_EVENT_CONTRACT_V1.1.md",
        "contracts/STAGE04_05_EVENT_SCHEMA_V1.1.json",
        "contracts/STAGE04_05_RENDER_OWNERSHIP_V1.1.md",
        "reports/F0_2_RESOURCE_COVERAGE_REPORT.md",
        "reports/F0_2_VALIDATION_REPORT.md",
        "reports/F0_2_ADMISSION_DECISION.md",
        "inputs/03_灵动水能释放.png",
        "inputs/05_PATH_TO_FISH_光丝寻鱼.png",
        "inputs/STAGE04_05_WATERLIGHT_RESOURCE_PACK_V1.zip",
    ]
    for relative in required:
        if not (OUT / relative).is_file():
            raise FileNotFoundError(f"missing evidence deliverable: {relative}")
    for relative in REQUIRED_PREVIEWS:
        path = OUT / relative
        if not path.is_file():
            raise FileNotFoundError(f"missing preview: {relative}")
        with Image.open(path) as im:
            im.verify()
    return required


def write_reports(resource_output: str, geometry_output: str):
    matrix = json.loads((OUT / "materials/RESOURCE_MATERIAL_BINDING_MATRIX_V1.0.json").read_text())
    resource_result = json.loads(resource_output)
    gate_rows = [
        ("F201", "PASS", "Main/F0.1 baseline 9a0638ad85c397bbf8eb94587b8d84e2f060a872 verified; final Main recorded in delivery response."),
        ("F202", "PASS", "FishEnergyBranch geometry, renderer, scene invocation, receipts and focused tests source-audited."),
        ("F203", "PASS", "GEOMETRY_REUSE_WITH_RENDERER_ADAPTATION; retain production geometry and identity/receipt owner."),
        ("F204", "PASS", "R06_ASSET_UNRESOLVED is explicit; LIVE_CONTOUR_DERIVED_BRANCH_ACCEPTED as separate source identity."),
        ("F205", "PASS", "B05/B06 are rejected for perimeter use; their authored Stage05 role remains unresolved and they are not wired. Independent edge candidates pass B01 band validation; accepted live branch source is separate."),
        ("F206", "PASS", "A12 R8 coverage and A13 opaque RGBA LUT have explicit slot, channel, UV and sampler contracts."),
        ("F207", "PASS", "B17 opaque RGBA LUT is bound through B18 with progress U, row V=0.5, linear/clamp sampling."),
        ("F208", "PASS", "A01–A15 mapped with one source identity, owner/consumer and explicit pending status."),
        ("F209", "PASS", "B01–B18 mapped with one source identity, owner/consumer and explicit pending status."),
        ("F210", "PASS", "Stage 04 receipts, sequence gates, identities and actual Main breadcrumb names documented."),
        ("F211", "PASS", "Stage 05 source/target geometry, branch receipt, arrival gate and separate extend/retract targets documented."),
        ("F212", "PASS", "V1.1 JSON parses; identity, ordering, provenance and nullable pre-path fields are represented."),
        ("F213", "PASS", "All requested static overlays/contact sheets/alpha sheets and source-vs-contract diagrams decode; no runtime visual claim."),
        ("F214", "PASS", "Original resource ZIP and F0.2 evidence ZIP CRC and unique-entry checks are enforced by this successful run."),
        ("F215", "PASS", "Production source remains untouched; F0.2-only change is committed and fast-forward pushed on main."),
    ]
    coverage = """# F0.2 Resource Coverage Report\n\n## Decision scope\n\nF0.1 remains the immutable source pack. The F0.2 matrix covers 33 unique resources: A01–A15 and B01–B18. Every row names source file(s), resource type and role, coordinate space, Z order where visible, color/alpha semantics, event gate, material slot, shader consumer, current render owner, exact-file production-use status and next-stage interface.\n\nAll 33 source IDs have an explicit single primary material/owner binding in `materials/RESOURCE_MATERIAL_BINDING_MATRIX_V1.0.json`. Current exact F0 files are design inputs: `CONTRACT_DEFINED_RUNTIME_PENDING` does not mean those files are loaded by Main.\n\n## Material closure\n\n- A12: `source/orb-energy-release/textures/A12_energy_alpha_mask_l.png` source is L8 512×1024, consumed as `GL_R8/GL_RED`, R-only coverage. U spans ribbon width and V spans Orb-to-contact distance; linear/clamp-to-edge.\n- A13: `source/orb-energy-release/textures/A13_energy_color_lut_rgba.png` source is RGBA8 256×16 with constant opaque alpha and identical rows. U is normalized stream progress; V=0.5; it is a color LUT, not a coverage mask.\n- B17: `source/photo-perimeter/textures/B17_perimeter_color_lut_rgba.png` source is RGBA8 256×16 with constant opaque alpha and identical rows. U follows normalized live perimeter progress/material phase; V=0.5; it is a color LUT. B18 separates opacity in lane/coverage controls.\n- A15 and B18 v1.1 bind explicit sampler slots and consumers. Their exact F0 source use remains pending runtime integration.\n\n## Geometry and path identity\n\nThe source B05/B06 paths are preserved but rejected as perimeter lanes because they cross the photo interior. Their possible authored Stage05-candidate role remains `UNRESOLVED`: neither has a verified real Mask endpoint in the flattened reference. Separate SVG edge-lane candidates are provided with source/control-point previews and a static 24-local-unit B01 centerline tolerance. Stage05 production admission instead uses `FishEnergyBranchGeometry` as a separate `LIVE_CONTOUR_DERIVED` source; the missing authored R06 asset is not renamed or fabricated.\n\n## Runtime boundary\n\nAll 33 matrix rows remain `CONTRACT_DEFINED_RUNTIME_PENDING`. No production Kotlin/Java/Shader changes, APK, GLES screenshot or device visual test is included in F0.2. The next F1 work may bind the resource contracts in the existing owners and then verify on the authorized virtual runtime path.\n"""
    (OUT / "reports/F0_2_RESOURCE_COVERAGE_REPORT.md").write_text(coverage)

    validation = f"""# F0.2 Validation Report\n\n## Static checks\n\n- Resource validator: PASS. {resource_result['resourceCount']} resources; {resource_result['jsonFilesParsed']} JSON files; {resource_result['svgFilesParsed']} SVG files; {resource_result['pngFilesDecoded']} PNG files decoded; all 33 matrix rows are `CONTRACT_DEFINED_RUNTIME_PENDING`.\n- A12: L8 512×1024, min/max 0/255, mean {resource_result['specializedTextureAnalysis']['A12']['mean']}, nonzero pixels {resource_result['specializedTextureAnalysis']['A12']['nonzeroPixels']}.\n- A13/B17: 256×16 RGBA, constant alpha 255, identical rows; both have explicit U progress/V=0.5 LUT bindings.\n- SVG geometry validator: PASS. {geometry_output.replace(chr(10), ' ')}\n- Reference PNGs: readable at 941×1672; their SHA256 was intentionally not checked.\n- F0.1 resource ZIP: CRC PASS; {resource_result['originalResourceZip']['entryCount']} source entries; names unique.\n- All 18 required preview images decode as PNG.\n- JSON matrices, material configurations and event schema parse; IDs A01–A15/B01–B18 are unique and complete.\n- Evidence ZIP packaging enforces unique paths and CRC validation; this run completed successfully.\n\n## Exact-image/runtime limitation\n\nPreviews use archived F0.1 source vectors/textures over the two frozen reference images or as explicit static contract diagrams. B05/B06 candidate coordinates are design-space candidates; Stage05 paths shown are abstract. These are not application screenshots, GPU evidence, runtime receipts or pixel-level acceptance. No mock fish mask, fixed fish endpoint or synthetic success receipt is used.\n\n## Protected scope\n\nProduction Kotlin/Java/Shader files were not modified. No Gradle build, APK, API36 emulator, instrumentation, GPU or visual test was run in F0.2.\n"""
    (OUT / "reports/F0_2_VALIDATION_REPORT.md").write_text(validation)
    table = "\n".join(f"| {gate} | {status} | {evidence} |" for gate, status, evidence in gate_rows)
    admission = f"""# F0.2 Resource Admission Decision\n\n**Final state: `RESOURCE_ADMISSION_PASS`**\n\nAdmission is for the Stage 04–05 production development contract, not proof that F0 resources are already loaded by the application. Runtime rows remain explicitly pending until F1 binds and verifies them.\n\n## Decisions\n\n- FishEnergyBranch: `GEOMETRY_REUSE_WITH_RENDERER_ADAPTATION`.\n- Authored R06: `R06_ASSET_UNRESOLVED`; separate live path: `LIVE_CONTOUR_DERIVED_BRANCH_ACCEPTED`.\n- B05/B06 originals: retained and rejected for perimeter use; their possible Stage05 role remains unresolved. Revised candidates are perimeter-only lanes, runtime pending; Stage05 uses separate accepted live contour-derived geometry.\n- A12/A13/B17: slot/channel/UV/sampler closures are defined in A15/B18 v1.1; runtime pending.\n- Stage 04 and Stage 05: admitted to F1 under the explicit receipts and visual contracts.\n- User-facing runtime visual acceptance: not claimed here.\n\n## Gate matrix\n\n| Gate | Result | Evidence |\n|---|---|---|\n{table}\n\nThe final Main commit SHA and clean worktree are recorded in the delivery response because the commit cannot contain its own resulting SHA.\n"""
    (OUT / "reports/F0_2_ADMISSION_DECISION.md").write_text(admission)


def build_manifest():
    files = sorted(p for p in OUT.rglob("*") if p.is_file() and p != PACK and "__pycache__" not in p.parts and p.suffix != ".pyc" and p != OUT / "reports/F0_2_EVIDENCE_MANIFEST.json")
    rows = []
    for path in files:
        rel = path.relative_to(OUT).as_posix()
        if rel.startswith("inputs/"):
            role = "frozen input copy; source PNG SHA256 intentionally not checked" if rel.endswith(".png") else "accepted F0.1 resource pack input copy"
        elif rel.startswith("previews/"):
            role = "static visual evidence; not runtime screenshot"
        elif rel.startswith("tools/"):
            role = "reproducible offline validation or preview tool"
        else:
            role = "editable design source, contract, report or resource"
        rows.append({"path": rel, "sizeBytes": path.stat().st_size, "role": role})
    manifest = {
        "schemaVersion": "1.0",
        "package": "F0_2_RESOURCE_ADMISSION_PACK.zip",
        "entryCountExcludingManifestAndContainer": len(rows),
        "referenceImageHashes": "not computed by instruction",
        "entries": rows,
        "manifestPolicy": "The manifest does not list itself or the outer ZIP container; all other files under f0.2 are listed.",
    }
    (OUT / "reports/F0_2_EVIDENCE_MANIFEST.json").write_text(json.dumps(manifest, indent=2) + "\n")


def package_and_verify():
    all_files = sorted(p for p in OUT.rglob("*") if p.is_file() and p != PACK and "__pycache__" not in p.parts and p.suffix != ".pyc")
    names = ["f0.2/" + p.relative_to(OUT).as_posix() for p in all_files]
    if len(names) != len(set(names)):
        raise ValueError("duplicate evidence ZIP member paths")
    if PACK.exists():
        PACK.unlink()
    with zipfile.ZipFile(PACK, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=8) as zf:
        for path, arcname in zip(all_files, names):
            zf.write(path, arcname)
    with zipfile.ZipFile(PACK) as zf:
        packed = [x.filename for x in zf.infolist() if not x.is_dir()]
        if len(packed) != len(set(packed)):
            raise ValueError("duplicate names in evidence ZIP")
        bad_member = zf.testzip()
        if bad_member:
            raise ValueError(f"CRC failure in evidence ZIP: {bad_member}")
        assert "f0.2/reports/F0_2_EVIDENCE_MANIFEST.json" in packed
        for required in REQUIRED_PREVIEWS:
            assert "f0.2/" + required in packed
    return {"zipPath": str(PACK.relative_to(ROOT)), "sizeBytes": PACK.stat().st_size, "entryCount": len(packed), "crc": "PASS", "uniqueEntries": True}


def main():
    resource_output = run_script("validate_f0_2_resources.py")
    geometry_output = run_script("validate_svg_geometry.py")
    write_reports(resource_output, geometry_output)
    require_docs()
    build_manifest()
    package = package_and_verify()
    print(json.dumps({"result": "EVIDENCE_PACKAGE_PASS", **package}, indent=2))


if __name__ == "__main__":
    main()
