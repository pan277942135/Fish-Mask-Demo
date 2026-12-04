#!/usr/bin/env python3
"""Prepare the F0.2 source, material and event contracts without touching production code."""
from __future__ import annotations
import json, re
from pathlib import Path

ROOT=Path(__file__).resolve().parents[4]
BASE=ROOT/'design/stage04-05-waterlight'
OUT=BASE/'f0.2'
SRC=BASE/'source'
F01=BASE/'f0.1'
M=json.loads((F01/'RESOURCE_VISUAL_MAPPING_V1.0.json').read_text())

SLOTS={
'A01':('stage04.anchor_resolution','Tab2WaterWorldSceneRenderer → TaskEnergyController / TaskEnergyRibbonRenderer'),
'A02':('orb_energy.main_ribbon_geometry','TaskEnergyRibbonRenderer'),
'A03':('orb_energy.secondary_left_geometry','TaskEnergyRibbonRenderer'),
'A04':('orb_energy.secondary_right_geometry','TaskEnergyRibbonRenderer'),
'A05':('orb_energy.gold_filament_geometry','TaskEnergyRibbonRenderer'),
'A06':('orb_energy.particle_atlas','TaskEnergyRibbonRenderer particle-material adapter'),
'A07':('orb_energy.droplet_atlas','TaskEnergyRibbonRenderer particle-material adapter'),
'A08':('orb_energy.source_glow_mask','TaskEnergyRibbonRenderer'),
'A09':('orb_energy.photo_contact_glow_mask','PerimeterWaterLightRenderer contact pass'),
'A10':('orb_energy.flow_map','TaskEnergyRibbonRenderer shader material'),
'A11':('orb_energy.normal_map','TaskEnergyRibbonRenderer shader material'),
'A12':('orb_energy.coverage_mask','TaskEnergyRibbonRenderer shader material'),
'A13':('orb_energy.progress_color_lut','TaskEnergyRibbonRenderer shader material'),
'A14':('orb_energy.path_family_geometry','TaskEnergyGeometry / TaskEnergyRibbonRenderer'),
'A15':('orb_energy.material_config','Tab2WaterWorldSceneRenderer material adapter'),
'B01':('perimeter.live_photo_frame_geometry','PhotoFrameGeometry / PerimeterPathGeometry'),
'B02':('perimeter.main_ribbon_geometry','PerimeterWaterLightRenderer'),
'B03':('perimeter.secondary_left_geometry','PerimeterWaterLightRenderer'),
'B04':('perimeter.secondary_right_geometry','PerimeterWaterLightRenderer'),
'B05':('perimeter.emerald_filament_geometry','PerimeterWaterLightRenderer'),
'B06':('perimeter.gold_filament_geometry','PerimeterWaterLightRenderer'),
'B07':('perimeter.corner_top_left_geometry','PerimeterWaterLightRenderer'),
'B08':('perimeter.corner_top_right_geometry','PerimeterWaterLightRenderer'),
'B09':('perimeter.corner_bottom_left_geometry','PerimeterWaterLightRenderer'),
'B10':('perimeter.corner_bottom_right_geometry','PerimeterWaterLightRenderer'),
'B11':('perimeter.sparkle_atlas','PerimeterWaterLightRenderer sparkleProgram'),
'B12':('perimeter.droplet_atlas','PerimeterWaterLightRenderer sparkleProgram'),
'B13':('perimeter.flow_map','TaskWaterLightShaders perimeter material'),
'B14':('perimeter.normal_map','TaskWaterLightShaders perimeter material'),
'B15':('perimeter.layer_coverage_maps','TaskWaterLightShaders perimeter material'),
'B16':('perimeter.local_bloom_masks','PerimeterWaterLightRenderer contact/corner optics'),
'B17':('perimeter.progress_color_lut','TaskWaterLightShaders perimeter material adapter'),
'B18':('perimeter.material_config','PerimeterWaterLightRenderer material adapter'),
}
ROLE_OVERRIDES={
'B05':'Original interior filament: perimeter role rejected; possible Stage05 candidate remains unresolved. Revised v1 candidate is perimeter-only.',
'B06':'Original interior filament: perimeter role rejected; possible Stage05 candidate remains unresolved. Revised v1 candidate is perimeter-only.',
}


def paths_for(item):
    return item['filePaths']


def create_matrix():
    rows=[]
    for item in M:
        rid=item['resourceId']; slot,consumer=SLOTS[rid]
        current_owner = 'TaskEnergyRibbonRenderer' if rid.startswith('A') else 'PerimeterWaterLightRenderer'
        if rid=='A01': current_owner='Tab2WaterWorldSceneRenderer / TaskEnergyController'
        if rid=='A14': current_owner='TaskEnergyGeometry / TaskEnergyRibbonRenderer'
        if rid=='B01': current_owner='PhotoFrameGeometry / PerimeterPathGeometry / PerimeterArcLengthTable'
        source_disposition='SOURCE_RETAINED'
        candidate_files=[]
        if rid=='B05':
            source_disposition='PERIMETER_ROLE_REJECTED; STAGE05_CANDIDATE_UNRESOLVED'
            candidate_files=['geometry/B05_B06_REVISED_CANDIDATES/B05_perimeter_lane_candidate_v1.svg']
        if rid=='B06':
            source_disposition='PERIMETER_ROLE_REJECTED; STAGE05_CANDIDATE_UNRESOLVED'
            candidate_files=['geometry/B05_B06_REVISED_CANDIDATES/B06_perimeter_lane_candidate_v1.svg']
        layer=item['renderLayer']
        rows.append({
          'resourceId':rid,
          'group':'A' if rid.startswith('A') else 'B',
          'name':item['resourceName'],
          'resourceType':item['resourceType'],
          'sourceFiles':paths_for(item),
          'candidateFiles':candidate_files,
          'sourceGeometryDisposition':source_disposition,
          'visualRole':ROLE_OVERRIDES.get(rid,item['visualResponsibility']),
          'coordinateSpace':item['normalizedBounds']['space'],
          'sourceNativeFiles':item['nativeFiles'],
          'sourceColors':item['color'].get('sourceColors',[]),
          'sourceAlpha':item['nativeAlpha'],
          'zOrder':item.get('zOrderBackToFront'),
          'eventGate':item.get('motion'),
          'materialSlot':slot,
          'shaderConsumer':consumer,
          'currentRenderOwner':current_owner,
          'currentProductionUseOfExactF0File':'NOT_FOUND_IN_APP_SRC_MAIN',
          'runtimeStatus':'CONTRACT_DEFINED_RUNTIME_PENDING',
          'evidenceSource':f"design/stage04-05-waterlight/f0.1/RESOURCE_VISUAL_MAPPING_V1.0.json#{rid}",
          'notes':('The named existing owner is a reuse target only; it does not currently load this F0 file.' if rid not in ('B05','B06') else 'Original stays immutable; rejected as a perimeter lane, unresolved as a Stage05 authored candidate; revised edge lane is perimeter-only, static and not loaded by Main.')
        })
    data={'schemaVersion':'1.0','sourceMainSha':'9a0638ad85c397bbf8eb94587b8d84e2f060a872','resourceCount':len(rows),
          'runtimeBindingClaim':'NONE; all exact F0 source files remain unbound in production',
          'statusDefinitions':{
            'EXISTING_RUNTIME_VERIFIED':'Exact resource file is loaded and consumed by current production runtime.',
            'CONTRACT_DEFINED_RUNTIME_PENDING':'Slot and consumer are specified, exact resource is not yet runtime-wired.',
            'REFERENCE_ONLY':'Used only for static comparison, not production rendering.',
            'UNBOUND':'No consumer contract has been assigned.',
            'UNRESOLVED':'Evidence is insufficient to assign a reliable role.'},
          'resources':rows}
    (OUT/'materials/RESOURCE_MATERIAL_BINDING_MATRIX_V1.0.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')
    md=['# RESOURCE MATERIAL BINDING MATRIX V1.0','',f"Source baseline: `{data['sourceMainSha']}`. Exact F0 files are design-pack assets; none is loaded from `app/src/main`.",'',
        'The existing Main renderer named below is the intended single owner/consumer. `CONTRACT_DEFINED_RUNTIME_PENDING` means the contract is defined; it does not claim runtime integration.', '',
        '| ID | Source file(s) | Slot | Consumer | Render owner | State | Role / disposition |','|---|---|---|---|---|---|---|']
    for x in rows:
        md.append(f"| {x['resourceId']} | {'<br>'.join(x['sourceFiles'])} | `{x['materialSlot']}` | {x['shaderConsumer']} | {x['currentRenderOwner']} | `{x['runtimeStatus']}` | {x['visualRole']} |")
    md += ['', '## State summary','',f"- `CONTRACT_DEFINED_RUNTIME_PENDING`: {len(rows)} resources.", '- `EXISTING_RUNTIME_VERIFIED`: 0 exact F0 resources.', '- `REFERENCE_ONLY`: 0 among the 33 A/B resources; the two archived PNGs are outside this matrix and remain `REFERENCE_ONLY`.', '- `UNBOUND`: 0 after the contract map.', '- `UNRESOLVED`: 0 in the binding matrix. R06 asset provenance is tracked separately.', '',
           '## Texture channel contracts','',
           '- A12 is a 512×1024 grayscale L8 coverage image (R8/RED at GLES3 upload); proposed U is ribbon cross-section, V is progress along the path. Read `.r` as coverage; linear filtering and clamp-to-edge; never treat it as a visible gray sprite.',
           '- A13 is RGBA 256×16, alpha is 255 at every texel and all 16 rows are identical. Proposed U is normalized stream progress, V=0.5; linear filtering and clamp-to-edge. RGB is a color lookup; alpha is not opacity.',
           '- B17 is RGBA 256×16, alpha is 255 at every texel and all rows are identical. Proposed U is normalized live perimeter progress/material phase, V=0.5; linear filtering and clamp-to-edge. Sample RGB only; keep lane coverage/opacity separate.',
           '- A12/A13/B17 PNGs contain no embedded ICC/gamma profile. GPU color-space conversion remains an implementation contract to verify; do not infer a production color pipeline from file mode.',
           '- Flow and normal maps, coverage masks, bloom masks and LUTs are shader inputs. Sprite atlases are sampled per sprite cell, not drawn as full-sheet backgrounds.', '',
           '## Runtime reuse boundary','',
           'Current Main already has Task Energy, perimeter, contact, refraction, dynamic droplet, branch and receipt owners. These existing implementations consume their own current assets/material bundles. F0 resource IDs A01–A15/B01–B18 are not in `app/src/main` and have no exact runtime file binding. Next production work must adapt the existing owners only; no second Orb or perimeter renderer.']
    (OUT/'materials/RESOURCE_MATERIAL_BINDING_MATRIX_V1.0.md').write_text('\n'.join(md)+'\n')
    return data


def write_configs(matrix):
    a=json.loads((SRC/'orb-energy-release/config/A15_layer_order_material.json').read_text())
    a['schema_version']='1.1'; a['supersedes']='source/orb-energy-release/config/A15_layer_order_material.json'
    a['runtime_status']='CONTRACT_DEFINED_RUNTIME_PENDING'
    a['material_bindings']=[
      {'resource_id':'A08','slot':'orb_energy.source_glow_mask','shader_consumer':'TaskEnergyRibbonRenderer','visible_layer':False},
      {'resource_id':'A09','slot':'orb_energy.photo_contact_glow_mask','shader_consumer':'PerimeterWaterLightRenderer contact pass','visible_layer':False},
      {'resource_id':'A10','slot':'orb_energy.flow_map','sampler':'uEnergyFlowTex','channels':{'R':'direction-x','G':'direction-y','B':'flow-strength'},'visible_layer':False},
      {'resource_id':'A11','slot':'orb_energy.normal_map','sampler':'uEnergyNormalTex','channels':'tangent-space XYZ remapped to [0,1]','visible_layer':False},
      {'resource_id':'A12','slot':'orb_energy.coverage_mask','sampler':'uEnergyCoverageTex','texture':'GL_R8 / GL_RED','channel':'R only','uv':{'u':'across_ribbon_width','v':'normalized_orb_to_contact_path_distance'},'filter':'LINEAR','wrap':'CLAMP_TO_EDGE','visible_layer':False},
      {'resource_id':'A13','slot':'orb_energy.progress_color_lut','sampler':'uEnergyColorLut','texture':'GL_RGBA8','uv':{'u':'normalized_stream_progress','v':0.5},'filter':'LINEAR','wrap':'CLAMP_TO_EDGE','alpha':'constant 1.0; do not use as coverage'},
      {'resource_id':'A06','slot':'orb_energy.particle_atlas','shader_consumer':'TaskEnergyRibbonRenderer particle-material adapter','cell_grid':[4,4],'visible_layer':'sprite instances only'},
      {'resource_id':'A07','slot':'orb_energy.droplet_atlas','shader_consumer':'TaskEnergyRibbonRenderer particle-material adapter','cell_grid':[4,2],'visible_layer':'sprite instances only'},
    ]
    a['sampling_contract']={'uvOrigin':'top-left','textureCoordinates':'[0,1]','colorSpace':'PNG has no embedded ICC/gamma profile; GPU sRGB handling must be verified in runtime adapter','blend':'existing pass blend contract; do not infer from asset file'}
    (OUT/'materials/A15_material_binding_v1.1.json').write_text(json.dumps(a,ensure_ascii=False,indent=2)+'\n')
    b=json.loads((SRC/'photo-perimeter/config/B18_layer_order_material.json').read_text())
    b['schema_version']='1.1'; b['supersedes']='source/photo-perimeter/config/B18_layer_order_material.json'
    b['runtime_status']='CONTRACT_DEFINED_RUNTIME_PENDING'
    b['layer_geometry_overrides']=[
      {'resource_id':'B05','candidate':'geometry/B05_B06_REVISED_CANDIDATES/B05_perimeter_lane_candidate_v1.svg','role':'PERIMETER_LANE','active_interval':'actual left-side arc progress'},
      {'resource_id':'B06','candidate':'geometry/B05_B06_REVISED_CANDIDATES/B06_perimeter_lane_candidate_v1.svg','role':'PERIMETER_LANE','active_interval':'actual right-side arc progress'},
    ]
    b['material_bindings']=[
      {'resource_id':'B11','slot':'perimeter.sparkle_atlas','sampler':'uSparkleAtlas','cell_grid':[4,4],'visible_layer':'sparse sprite instances only'},
      {'resource_id':'B12','slot':'perimeter.droplet_atlas','sampler':'uDropletAtlas','cell_grid':[4,2],'visible_layer':'sparse sprite instances only'},
      {'resource_id':'B13','slot':'perimeter.flow_map','sampler':'uLayerFlowTex','channels':{'R':'direction-x','G':'direction-y','B':'strength'},'filter':'LINEAR','wrap':'CLAMP_TO_EDGE'},
      {'resource_id':'B14','slot':'perimeter.normal_map','sampler':'uLayerNormalTex','channels':'tangent-space XYZ remapped to [0,1]','filter':'LINEAR','wrap':'CLAMP_TO_EDGE'},
      {'resource_id':'B15','slot':'perimeter.coverage_by_lane','sampler':'uLayerCoverageTex','files':['source/photo-perimeter/textures/B15_alpha_coverage_main_l.png','source/photo-perimeter/textures/B15_alpha_coverage_emerald_l.png','source/photo-perimeter/textures/B15_alpha_coverage_secondary_l.png','source/photo-perimeter/textures/B15_alpha_coverage_gold_l.png'],'texture':'GL_R8 / GL_RED','filter':'LINEAR','wrap':'CLAMP_TO_EDGE'},
      {'resource_id':'B16','slot':'perimeter.local_bloom_fields','sampler':'uLocalBloomTex','files':['source/photo-perimeter/textures/B16_local_bloom_top_left_l.png','source/photo-perimeter/textures/B16_local_bloom_top_right_l.png','source/photo-perimeter/textures/B16_local_bloom_bottom_left_l.png','source/photo-perimeter/textures/B16_local_bloom_bottom_right_l.png','source/photo-perimeter/textures/B16_local_bloom_top_join_l.png','source/photo-perimeter/textures/B16_local_bloom_bottom_contact_l.png'],'texture':'GL_R8 / GL_RED','filter':'LINEAR','wrap':'CLAMP_TO_EDGE'},
      {'resource_id':'B17','slot':'perimeter.progress_color_lut','sampler':'uPerimeterColorLut','texture':'GL_RGBA8','uv':{'u':'normalized live perimeter arc progress/material phase','v':0.5},'filter':'LINEAR','wrap':'CLAMP_TO_EDGE','alpha':'constant 1.0; opacity comes from separate layer/coverage controls'},
    ]
    b['sampling_contract']={'uvOrigin':'top-left','u':'normalized progress along live PerimeterArcLengthTable','v':'material row; current B17 rows are pixel-identical so sample 0.5','colorSpace':'PNG has no embedded ICC/gamma profile; GPU sRGB handling must be verified','frameSource':'PhotoFrameGeometry + current PerimeterArcLengthTable','staticBorderForbidden':True}
    (OUT/'materials/B18_layer_order_material_v1.1.json').write_text(json.dumps(b,ensure_ascii=False,indent=2)+'\n')


def write_event_schema():
    schema={
      '$schema':'https://json-schema.org/draft/2020-12/schema',
      '$id':'https://fish-mask.invalid/contracts/STAGE04_05_EVENT_SCHEMA_V1.1.json',
      'title':'Fish Mask Stage 04-05 Dynamic Event',
      'type':'object','additionalProperties':False,
      'required':['schemaVersion','eventType','hostInstanceId','sessionId','contextEpoch','photoGenerationId','taskId','replayToken','layoutRevision','eventId','eventSequence','timestampMonotonicMs','timestampMonotonicNs','pathSourceKind','pathId','sourceAnchor','targetAnchor','contourIdentity','branchId','geometryRevision','frameId','progress','drawReceiptIdentity','upstreamEventIds','payload'],
      'properties':{
        'schemaVersion':{'const':'1.1'},
        'eventType':{'enum':['ORB_RELEASE','PHOTO_CONTACT','PERIMETER_START','PERIMETER_READY','PATH_TO_FISH','FISH_ENERGY_ARRIVED','FLOW_CANCELLED','FLOW_FAILED']},
        'hostInstanceId':{'type':'string','minLength':1},'sessionId':{'type':'string','minLength':1},
        'contextEpoch':{'type':'integer','minimum':0},'photoGenerationId':{'type':'integer','minimum':1},
        'taskId':{'type':'integer','minimum':0},'replayToken':{'type':'integer','minimum':0},'layoutRevision':{'type':'integer','minimum':0},
        'eventId':{'type':'string','minLength':1},'eventSequence':{'type':'integer','minimum':1},
        'timestampMonotonicMs':{'type':'integer','minimum':0},'timestampMonotonicNs':{'type':'integer','minimum':1},
        'pathSourceKind':{'oneOf':[{'enum':['AUTHORED_R06_ASSET','LIVE_CONTOUR_DERIVED','UNRESOLVED']},{'type':'null'}]},
        'pathId':{'type':['string','null']},'sourceAnchor':{'oneOf':[{'$ref':'#/$defs/anchor'},{'type':'null'}]},
        'targetAnchor':{'oneOf':[{'$ref':'#/$defs/anchor'},{'type':'null'}]},
        'contourIdentity':{'type':['string','null']},'branchId':{'type':['string','null']},
        'geometryRevision':{'type':['string','null']},'frameId':{'type':'integer','minimum':1},
        'progress':{'type':'number','minimum':0,'maximum':1},
        'drawReceiptIdentity':{'oneOf':[{'$ref':'#/$defs/drawReceiptIdentity'},{'type':'null'}]},
        'upstreamEventIds':{'type':'array','items':{'type':'string','minLength':1},'uniqueItems':True},
        'payload':{'type':'object'},
      },
      '$defs':{
        'anchor':{'type':'object','additionalProperties':False,'required':['anchorType','coordinateSpace','positionPx','side','fraction'],
          'properties':{'anchorType':{'enum':['ORB_EMITTER','PHOTO_BOTTOM_CONTACT','PERIMETER_FRONTIER','ACTIVE_PERIMETER','REAL_MASK_CONTOUR','PERIMETER_LOOP_COMPLETE']},
            'coordinateSpace':{'const':'GL_SURFACE_PHYSICAL_PX_TOP_LEFT'},
            'positionPx':{'oneOf':[{'type':'array','prefixItems':[{'type':'number'},{'type':'number'}],'minItems':2,'maxItems':2},{'type':'null'}]},
            'side':{'oneOf':[{'enum':['LEFT','RIGHT','CENTER']},{'type':'null'}]},
            'fraction':{'oneOf':[{'type':'number','minimum':0,'maximum':1},{'type':'null'}]} }},
        'drawReceiptIdentity':{'type':'object','additionalProperties':False,'required':['receiptType','identityKey','frameId','receiptTimestampNs','metrics'],
          'properties':{'receiptType':{'enum':['OrbEnergyOutputReceipt','PhotoEnergyContactReceipt','PerimeterFlowDrawReceipt','PerimeterFlowSequenceReceipt','FishEnergyBranchDrawReceipt']},
            'identityKey':{'type':'string','minLength':1},'frameId':{'type':'integer','minimum':1},'receiptTimestampNs':{'type':'integer','minimum':1},
            'metrics':{'type':'object','properties':{'anchorErrorPx':{'type':'number','minimum':0},'glError':{'const':0},'branchProgress':{'type':'number','minimum':0,'maximum':1}},'additionalProperties':True}}}
      },
      'allOf':[
        {'if':{'properties':{'eventType':{'const':'ORB_RELEASE'}},'required':['eventType']},'then':{'properties':{'drawReceiptIdentity':{'$ref':'#/$defs/drawReceiptIdentity'},'pathId':{'type':'null'},'pathSourceKind':{'type':'null'}}}},
        {'if':{'properties':{'eventType':{'const':'PHOTO_CONTACT'}},'required':['eventType']},'then':{'properties':{'drawReceiptIdentity':{'$ref':'#/$defs/drawReceiptIdentity'},'targetAnchor':{'$ref':'#/$defs/anchor'}}}},
        {'if':{'properties':{'eventType':{'const':'PERIMETER_READY'}},'required':['eventType']},'then':{'properties':{'drawReceiptIdentity':{'$ref':'#/$defs/drawReceiptIdentity'},'progress':{'const':1}}}},
        {'if':{'properties':{'eventType':{'const':'PATH_TO_FISH'}},'required':['eventType']},'then':{'properties':{'pathSourceKind':{'enum':['AUTHORED_R06_ASSET','LIVE_CONTOUR_DERIVED']},'pathId':{'type':'string','minLength':1},'sourceAnchor':{'$ref':'#/$defs/anchor'},'targetAnchor':{'$ref':'#/$defs/anchor'},'contourIdentity':{'type':'string','minLength':1},'branchId':{'type':'string','minLength':1},'geometryRevision':{'type':'string','minLength':1},'drawReceiptIdentity':{'$ref':'#/$defs/drawReceiptIdentity'}}}},
        {'if':{'properties':{'eventType':{'const':'FISH_ENERGY_ARRIVED'}},'required':['eventType']},'then':{'properties':{'pathSourceKind':{'enum':['AUTHORED_R06_ASSET','LIVE_CONTOUR_DERIVED']},'pathId':{'type':'string','minLength':1},'sourceAnchor':{'$ref':'#/$defs/anchor'},'targetAnchor':{'$ref':'#/$defs/anchor'},'contourIdentity':{'type':'string','minLength':1},'branchId':{'type':'string','minLength':1},'drawReceiptIdentity':{'$ref':'#/$defs/drawReceiptIdentity'},'progress':{'const':1}}}},
      ],
      'streamRules':{
        'idempotency':'Deduplicate by (hostInstanceId,sessionId,contextEpoch,photoGenerationId,taskId,replayToken,layoutRevision,eventId). Replaying identical eventId with identical payload is idempotent; same ID with different payload is rejected.',
        'ordering':'eventSequence strictly increases per full identity tuple; timestampMonotonicNs strictly increases per accepted event; reject stale identities.',
        'invalidation':'A change to photoGenerationId, contextEpoch, replayToken or layoutRevision invalidates earlier paths/receipts; geometryRevision change also invalidates the path.',
        'gating':'Reject any event without all upstream accepted receipt identities. No event can skip its required predecessor.',
        'perimeterReady':'Must reference a current PerimeterFlowSequenceReceipt: >=24 contiguous frame IDs, >=250000000 ns, flow clock increases, L1/L2/L3 and L4 actual draw evidence, no GL error.',
        'pathToFish':'Emit only after actual live geometry or a provenance-confirmed authored R06 path is resolved and drawn for the current contour/photo identity.',
        'arrived':'FISH_ENERGY_ARRIVED only after current FishEnergyBranchDrawReceipt passes full identity, progress>=0.999, anchorErrorPx<=0.5, GL_NO_ERROR, all six current passes and the arrival spark.'
      }
    }
    (OUT/'contracts/STAGE04_05_EVENT_SCHEMA_V1.1.json').write_text(json.dumps(schema,ensure_ascii=False,indent=2)+'\n')


def write_docs(matrix):
    d=OUT/'source-audit'
    (d/'FISH_ENERGY_BRANCH_REUSE_AUDIT_V1.0.md').write_text('''# FishEnergyBranch Reuse Audit V1.0\n\n**Baseline:** Fish-Mask-Demo Main `9a0638ad85c397bbf8eb94587b8d84e2f060a872` (F0.1 accepted Main).\n\n## Evidence\n\n- `app/src/main/java/com/yujian/fishmasklab/integration/orb/task/FishEnergyBranchGeometry.kt:116-160` requires a valid `PhotoFrameGeometry`, current photo generation and nonblank contour identity; rejects open/non-returned contours; builds a ContentScale.Fit transform from the current photo frame and mapper source dimensions; samples only perimeter fractions admitted by left/right activation progress.\n- `FishEnergyBranchGeometry.kt:164-245,267-322` chooses candidate target points from the closed production Bezier, refines the selected point on the exact cubic, requires a source on the opposite active side when a preferred scene anchor exists, builds a cubic path and clamps control points into the photo frame. All four controls are checked finite and in-frame. `ImageCoordinateMapper` supplies the EXIF-corrected source dimensions; `PhotoDisplayTransform.forFit` recomputes the same top-left Fit scale/offset formula. It does not call a mapper UV-transform object directly, so runtime integration must keep the PhotoTextureRenderer Fit transform identical.\n- `PerimeterArcLengthTable.kt:1-58` samples the shared live `PerimeterPathGeometry` at 220 points per side by default and is the geometry source used by both perimeter draws and branch source selection.\n- `Tab2WaterWorldSceneRenderer.kt:2212-2329` gates on current `PerimeterActivationReceipt`, both sides >=0.999, a valid continuous-flow sequence for the full `OrbReceiptIdentity`, current photo upload and a current real contour input. The cache key includes photo generation, session, contour identity, photo frame, Orb center, original dimensions, context, task, layout revision and replay token. It passes `layout.orbTransform.orbCenterPx` as `preferredTargetPositionPx`.\n- `FishEnergyBranchRenderer.kt:34-104,193-296` samples the cubic adaptively by flatness and maximum chord. It submits five triangle-strip layers and an arrival-spark line pass; the receipt is issued after the GL draw submissions and error check.\n- `FishEnergyBranchGeometry.kt:40-106` records host/session/context/photo/task/layout/replay/contour identity, frame, source/target, progress, layer draw counts and anchor error. Arrival requires all six pass IDs, an actual arrival spark, progress >=0.999, closed real contour, finite positions, <=0.5 px numerical anchor error and GL error 0.\n- Tests inspected: `app/src/test/java/com/yujian/fishmasklab/integration/FishEnergyBranchGeometryTest.kt` covers true cubic target anchoring, active-side restriction, fit mapping, invalid/open contours and Orb-preference behavior; `.../FishEnergyBranchReceiptTest.kt` rejects identity, anchor, frame and missing-layer failures; `.../FishEnergyBranchTessellationTest.kt` checks adaptive subdivision and caps. These are source-level test cases; they were not run in this resource-only task.\n\n## Orb-center parameter trace\n\n`preferredTargetPositionPx = layout.orbTransform.orbCenterPx` is not the branch endpoint and does not snap the target to the Orb. The endpoint is resolved on the actual closed contour Bezier via `closestPointOnCurves`. The Orb center influences target choice only as a tie-break after maximum clearance from active perimeter samples; it also influences source ranking by selecting the Orb-near point among valid angled sources. Thus it is a dynamic geometric preference, not a fixed target. The branch cache includes Orb center, so layout/Orb movement invalidates and recomputes the geometry.\n\n## What production currently draws\n\n| Pass | Current source behavior | Visual-contract gap |\n|---|---|---|\n| `outer_halo` | continuous wide translucent ribbon; half-width = 4.5% of min(photo width,height), opacity 0.84 | broad continuous halo can soften the fish/photo detail |\n| `soft_body` | continuous body; half-width = 2.0% | continuous water band, not a discrete strand |\n| `core_ribbon` | continuous core; half-width = 0.7% | uniform along existing path |\n| `gold_filament` | one continuous gold ribbon; half-width = max(2 px, 0.5% photo scale); alpha is near-opaque in shader | not a discontinuous hairline and can dominate |\n| `energy_head` | shader head envelope around current progress | exists, but no separate droplet head |\n| `arrival_spark` | 8 rays emitted only at arrival | not an along-path droplet |\n\nAll passes share one cubic centerline. Blend is straight-alpha `SRC_ALPHA, ONE_MINUS_SRC_ALPHA`, depth test is disabled during this overlay, and prior GL state is restored. Draw receipts prove that the pass calls were submitted and numerically anchored; they do not prove pixel visibility or high-fidelity appearance. Current renderer is instantiated as one `FishEnergyBranchRenderer` and the scene holds one singular branch snapshot/receipt; it does not draw two independent branch paths concurrently.\n\n## Timing and invocation\n\n`Tab2WaterWorldSceneRenderer.kt:2341` advances branch progress over `FISH_BRANCH_TRAVEL_SECONDS = 0.72`. It is one forward reveal interval. There is no separate 350–450 ms expansion and 690–950 ms local retract stage in this code. The branch remains at full progress while the current identity is active; no local-retract animation is implemented.\n\nInvocation is one live Main path: `Tab2WaterWorldCanvas` → `Tab2WaterWorldSceneRenderer` → `drawFishEnergyBranch()` → `FishEnergyBranchGeometry.create()` → the same renderer's `FishEnergyBranchRenderer.draw()`. Start waits for full perimeter coverage and the valid continuous-flow receipt, then current photo/real contour. The source point is any qualifying sample on an already active side of the current arc table, selected by geometry; it is not guaranteed to be the instantaneous propagation frontier. Since the production gate waits for both sides at 0.999 and a complete-flow receipt, this is an active perimeter source after the loop is covered.\n\n## Actual call/receipt chain\n\nCurrent durable breadcrumb names are `PHOTO_ENERGY_CONTACT_DRAW_RECEIPT` → `PERIMETER_FLOW_DRAW_RECEIPT` / `PERIMETER_CONTINUOUS_FLOW_RECEIPT` → `FISH_BRANCH_GATE(status=BRANCH_STARTING_FROM_ACTIVE_PERIMETER)` → `FISH_BRANCH_ARRIVAL_DRAW_RECEIPT` → ViewModel `FISH_BRANCH_ARRIVAL_ACCEPTED`. The normalized `PATH_TO_FISH` event name is not emitted by Main. `FISH_BRANCH_PROGRESS` is represented by current per-frame snapshot/receipt state, not a separate durable named event. This audit does not manufacture those events.\n''')
    source_map={
      'schemaVersion':'1.0','repository':'pan277942135/Fish-Mask-Demo','sourceBaseSha':'9a0638ad85c397bbf8eb94587b8d84e2f060a872',
      'decision':'GEOMETRY_REUSE_WITH_RENDERER_ADAPTATION',
      'sourceFiles':[
        {'path':'app/src/main/java/com/yujian/fishmasklab/integration/orb/task/FishEnergyBranchGeometry.kt','evidenceLines':['116-160','164-245','267-322','341-488']},
        {'path':'app/src/main/java/com/yujian/fishmasklab/integration/orb/task/FishEnergyBranchRenderer.kt','evidenceLines':['34-104','106-151','193-296','297-365']},
        {'path':'app/src/main/java/com/yujian/fishmasklab/integration/orb/task/Tab2WaterWorldSceneRenderer.kt','evidenceLines':['1347-1366','1400-1535','2212-2397','2634-2636']},
        {'path':'app/src/main/java/com/yujian/fishmasklab/integration/orb/task/PerimeterWaterLightRenderer.kt','evidenceLines':['23-100','508-631','631-750']},
        {'path':'app/src/main/java/com/yujian/fishmasklab/integration/orb/task/PerimeterArcLengthTable.kt','evidenceLines':['1-75']},
        {'path':'app/src/main/java/com/yujian/fishmasklab/integration/orb/task/PhotoFrameGeometry.kt','evidenceLines':['1-119']},
        {'path':'app/src/main/java/com/yujian/fishmasklab/domain/ImageCoordinateMapper.kt','evidenceLines':['20-70','155-197']},
        {'path':'app/src/main/java/com/yujian/fishmasklab/integration/orb/task/EnergyFlowReceipts.kt','evidenceLines':['1-237']},
        {'path':'app/src/test/java/com/yujian/fishmasklab/integration/FishEnergyBranchGeometryTest.kt','evidenceLines':['20-256']},
        {'path':'app/src/test/java/com/yujian/fishmasklab/integration/orb/task/FishEnergyBranchReceiptTest.kt','evidenceLines':['1-150']},
        {'path':'app/src/test/java/com/yujian/fishmasklab/integration/orb/task/FishEnergyBranchTessellationTest.kt','evidenceLines':['1-31']},
      ],
      'preferredTargetPositionPx':{'callsite':'Tab2WaterWorldSceneRenderer.kt:2328','actualBehavior':'dynamic preference only; never copied into target position','targetSelection':'maximum distance from active perimeter samples; Orb proximity breaks ties; final point refined on true contour Bezier','sourceSelection':'eligible opposite side to actual contour target; among valid angled points chooses Orb-near point','fixedTargetOrSnap':False},
      'geometry':{'source':'PerimeterArcLengthTable sampled points within active side progress','target':'closed ContourData Bezier; BoundaryTerminationReason.RETURNED_TO_START','transform':'PhotoDisplayTransform.forFit from current PhotoFrameGeometry + mapper original dimensions','controls':'source, inward/chord bend, contour tangent lead-in, exact target; all finite and clamped to live photo frame','identityFields':['hostInstanceId','sessionId','contextEpoch','photoGenerationId','taskId','replayToken','layoutRevision','contourIdentity','branchId','frameId']},
      'renderer':{'layers':['outer_halo','soft_body','core_ribbon','gold_filament','energy_head','arrival_spark'],'branchCountCurrent':1,'branchDroplets':False,'goldFilamentContinuous':True,'adaptiveTessellation':True,'drawReceiptPixelProof':False,'blend':'SRC_ALPHA, ONE_MINUS_SRC_ALPHA','depthTestDuringPass':False},
      'timing':{'currentForwardTravelMs':720,'expansionTargetMs':[350,450],'localRetractTargetMs':[690,950],'separateExpansionAndRetractImplemented':False},
      'testSourceReview':{'geometry':'inspected, not executed','receipt':'inspected, not executed','tessellation':'inspected, not executed'},
    }
    (d/'FISH_ENERGY_BRANCH_SOURCE_MAP_V1.0.json').write_text(json.dumps(source_map,ensure_ascii=False,indent=2)+'\n')
    (d/'FISH_ENERGY_BRANCH_REUSE_DECISION_V1.0.md').write_text('''# FishEnergyBranch Reuse Decision V1.0\n\n**Decision: `GEOMETRY_REUSE_WITH_RENDERER_ADAPTATION`.**\n\nReuse `FishEnergyBranchGeometry`, its active-perimeter arc-table sampling, true closed contour Bezier target, current Fit mapping, receipt identity checks, anchor error rule and adaptive tessellation. No replacement path solver is justified by this audit. The real target is not an Orb coordinate; the Orb center only participates in dynamic preference ranking.\n\nNext renderer work may adapt the existing owner in place: turn the continuous broad gold pass into a thin/discontinuous filament, add one or two independently moving droplet instances if the visual contract accepts them, keep the existing shared cubic and arrival receipt, and define separate expansion and local-retract phases. Do not add a second branch renderer, fixed fish coordinates, another Orb scene or a mock contour.\n\nCurrent Main supports one branch path at a time. Its 720 ms forward reveal is neither the proposed 350–450 ms expansion nor the separate 690–950 ms local retract. This decision is geometry reuse only; the current renderer does not meet the final optical/timing appearance contract and no GPU visual acceptance was run here.\n''')
    (d/'R06_SOURCE_PROVENANCE_AUDIT_V1.0.md').write_text('''# R06 Source Provenance Audit V1.0\n\n## Search scope and provenance\n\n- Fish-Mask-Demo Main baseline: `9a0638ad85c397bbf8eb94587b8d84e2f060a872`; searched current production assets/source, the Fish-Mask Git history, F0.1 resource package contents and F0.1 provenance reports. The production asset search finds Orb Resident assets/contracts but no authored photo-perimeter-to-fish R06 route.\n- AI-Orb-Demo was inspected read-only at exact commit `35f5e735d1ba2570968447ece20ffed60d2a0069` in `/tmp/fish-mask-f0_1-source-audit`; that checkout reports the exact detached HEAD and a clean status.\n- Its `AIOrbOrbitRibbons.kt` defines five `Vec3` Orb-local Resident ribbons: C01, G01, G02, A01 and A02, with independent 4400/6100/5300/3700/2900 ms periods. They orbit/overlap the Orb and have front/back depth. They are not photo-to-fish paths. `AIOrbScene.kt` separately owns the Orb-to-photo task-energy pass; that pass also does not end at a fish contour.\n- Fish-Mask Main has no active production `AIOrbScene` callsite. The integrated owner is the single `Tab2WaterWorldCanvas` / `Tab2WaterWorldSceneRenderer`, with `WaterWorldStaticRenderer` / `OrbFluidVolumeRenderer`, `TaskEnergyRibbonRenderer`, `PerimeterWaterLightRenderer` and the live branch geometry.\n- A14 is an Orb-to-photo path family. B01–B10 are photo-local geometry. Neither is an authored photo-to-fish R06 asset. The existing `FishEnergyBranchGeometry` is live geometry generated from a current perimeter receipt and true closed contour; it must retain a separate source identity.\n\n## Finding\n\n**`R06_ASSET_UNRESOLVED`.** No original photo-to-fish R06 path asset was located in the searched authorities. Do not rename C01/G01/G02/A01/A02 or A14/B paths to R06. The requested route does not depend on an authored R06 if the actual Main live branch geometry passes the reuse review.\n''')
    (d/'STAGE05_PATH_SOURCE_DECISION_V1.0.md').write_text('''# Stage 05 Path Source Decision V1.0\n\n- Original R06 photo-to-fish asset: `R06_ASSET_UNRESOLVED`.\n- Stage05 route source: `LIVE_CONTOUR_DERIVED_BRANCH` — `LIVE_CONTOUR_DERIVED`.\n- `geometryProvider = FishEnergyBranchGeometry`\n- `sourceAssetId = null`\n- `sourceAnchor = ACTIVE_PERIMETER` (a live point sampled from the current perimeter arc table after both sides are active and the continuous-flow receipt is accepted).\n- `targetSource = REAL_MASK_CONTOUR` (closed production Bezier with current contour identity and photo generation).\n- `pathIdentity = branchId + contourIdentity + photoGenerationId`, scoped further by host/session/context/task/replay/layout identity.\n- `LIVE_CONTOUR_DERIVED_BRANCH_ACCEPTED` for design-source admission. This does not mean Stage05 GPU visuals have been accepted.\n\nThe production source is one dynamic path per current scene. It is not one of the five Orb Resident curves and is independent of B05/B06. The original B05/B06 Stage05 candidate role remains unresolved and neither is used for the accepted live geometry. Runtime arrival still requires the actual six-layer FishEnergyBranchDrawReceipt and current contour identity.\n''')

    g=OUT/'geometry'
    (g/'STAGE05_BRANCH_GEOMETRY_CONTRACT_V1.0.md').write_text('''# Stage05 Branch Geometry Contract V1.0\n\n## Accepted source\n\n`LIVE_CONTOUR_DERIVED` through the existing `FishEnergyBranchGeometry`; `sourceAssetId = null`; `targetSource = REAL_MASK_CONTOUR`; `sourceAnchor = ACTIVE_PERIMETER`. The R06 asset itself remains unresolved and is not renamed.\n\n## Geometry and identity\n\n1. Wait for current identity-matched perimeter activation with both sides >=0.999 and a valid >=24-frame / >=250 ms continuous-flow receipt.\n2. Require current photo texture, `photoGenerationId`, quality-gated closed `ContourData`, `contourIdentity`, live `PhotoFrameGeometry`, `ImageCoordinateMapper`, current host/context/task/replay/layout revision.\n3. Source is sampled from a real currently active arc-table side; the production path does not guarantee the exact instantaneous propagation frontier because it starts after full loop coverage.\n4. Target is a refined point on the real contour cubic. `preferredTargetPositionPx` is a ranking preference only.\n5. The source, two controls and target form one cubic; controls are clamped to the live photo frame. Geometry changes or identity changes invalidate the cached path.\n6. Current production cardinality is one branch. Future contract may allow no more than 1–2 independent branches, each with unique branch/path identity; no path is added without real receipt-backed endpoints.\n\n## Timing and renderer work\n\nDesign targets are separate: expansion 350–450 ms; local retract 690–950 ms. Main currently has one 720 ms forward reveal and no local retract. Renderer adaptation must preserve one centerline and existing receipt owner while adding a thin broken champagne-gold line and sparse path-following water drops. Current Main gold is continuous and Main has no branch-specific moving droplet.\n\n## Evidence boundary\n\nF0.2 has no real runtime Mask/Contour pixel sample, so Stage05 PNGs are explicitly abstract contract diagrams. They do not claim runtime output or a fixed target.\n''')
    (g/'B05_B06_GEOMETRY_OWNERSHIP_AUDIT_V1.0.md').write_text('''# B05/B06 Geometry Ownership Audit V1.0\n\n## Original source geometry\n\n- B05 source: `source/photo-perimeter/geometry/B05_emerald_filament.svg`; three connected cubic segments, starting at `(42,842)` and ending at `(831,1173)` in the 1000×1200 photo-local source space; color `#28D6A1`, 8-unit stroke, opacity 0.86. It rises at the left edge then crosses the photo interior toward the center/right and loops near the lower frame.\n- B06 source: `source/photo-perimeter/geometry/B06_gold_filament.svg`; three connected cubic segments, starting at `(42,113)` and ending at `(900,1126)`; color `#FFE5A0`, 5-unit stroke, opacity 0.86. It follows the upper portion briefly, then uses a long diagonal through the photo toward bottom-right.\n- Both endpoints are static local vector endpoints. Neither stores a live perimeter frontier, contour identity or real Mask target. They cannot serve as the production live branch source as authored. Their possible role as Stage05 visual candidates remains unresolved; the flattened reference cannot confirm that either endpoint is a real fish-contour anchor.\n- F0.1 mapping identifies the B role as edge waterlight, while both source paths traverse the photo interior. The references show the intended perimeter effect, but do not prove these exact interior routes are accepted Stage05 paths. The original edge effect is already composited.\n\n## Ownership decision\n\n| Resource | Original classification | Candidate classification | Rationale |\n|---|---|---|---|\n| B05 | `REJECTED` for `PERIMETER_LANE`; `UNRESOLVED` as `STAGE05_BRANCH_CANDIDATE` | `PERIMETER_LANE` candidate only | Original has interior crossings and no verified live contour endpoint. The independent candidate follows the B01/B02 edge from lower contact to top-center. |\n| B06 | `REJECTED` for `PERIMETER_LANE`; `UNRESOLVED` as `STAGE05_BRANCH_CANDIDATE` | `PERIMETER_LANE` candidate only | Original long diagonal crosses the photo and has no verified contour endpoint. The independent candidate follows the opposite B01/B02 edge. |\n\nThe new SVG candidates are versioned under `B05_B06_REVISED_CANDIDATES/`; original source SVGs remain untouched. Candidates are strictly perimeter lanes, not Stage05 routes or pixels extracted from the flattened reference, and are not production-wired. Their sampled geometry is checked by `B05_B06_GEOMETRY_VALIDATION.json`. Stage05 continues to use live contour-derived branch geometry.\n''')
    # event schema, material files
    write_event_schema()

    (OUT/'contracts/STAGE04_05_DYNAMIC_EVENT_CONTRACT_V1.1.md').write_text('''# Stage04–05 Dynamic Event Contract V1.1\n\n## Canonical product flow\n\n`ORB_RELEASE → PHOTO_CONTACT → PERIMETER_START → PERIMETER_READY → PATH_TO_FISH → FISH_ENERGY_ARRIVED`\n\nThese are normalized contract events. Main has not yet adopted this event envelope; the table distinguishes equivalent evidence from literal event names.\n\n| Contract event | Main evidence / required receipt | Gate |\n|---|---|---|\n| `ORB_RELEASE` | Same-frame `OrbEnergyOutputReceipt` assembled after Orb, volume, composite and energy draws | Identity match, release progress >0, vertices/draw calls >0, GL error 0 |\n| `PHOTO_CONTACT` | Durable `PHOTO_ENERGY_CONTACT_DRAW_RECEIPT` | Current output/photo/refraction receipts, same photo/refraction/perimeter frame, endpoint error <=1 px, release >=0.999 and actual contact highlight draw |\n| `PERIMETER_START` | Current `TaskEnergySnapshot`, actual perimeter draw and `PerimeterActivationReceipt`; Main has no literal `PERIMETER_START` breadcrumb | Live rounded frame and arc-length table; two independent side progresses; identity current |\n| `PERIMETER_READY` | Durable `PERIMETER_CONTINUOUS_FLOW_RECEIPT` backed by `PerimeterFlowSequenceReceipt` | Full coverage; >=24 contiguous frame IDs; >=250 ms; strictly increasing frame timestamp and flow time; max adjacent-frame gap 750 ms; L1/L2/L3 calls plus L4 droplet/contact evidence; actual draw receipt GL error 0 |\n| `PATH_TO_FISH` | `FISH_BRANCH_GATE(status=BRANCH_STARTING_FROM_ACTIVE_PERIMETER)` is only a related breadcrumb; Main emits no literal `PATH_TO_FISH` event | Real live geometry exists and receives a current branch draw; never emit for unresolved path/source or stale identity |\n| `FISH_ENERGY_ARRIVED` | Durable `FISH_BRANCH_ARRIVAL_DRAW_RECEIPT`, followed by ViewModel `FISH_BRANCH_ARRIVAL_ACCEPTED`; Main has no literal normalized event | Same branch/contour/photo/session/host/context/task/replay/layout identity; progress>=0.999; error<=0.5 px; GL error 0; all six passes and arrival spark |\n\n## Identity envelope\n\nThe V1.1 JSON Schema requires `hostInstanceId`, `sessionId`, `contextEpoch`, `photoGenerationId`, `taskId`, `replayToken`, `layoutRevision`, `eventId`, per-identity `eventSequence`, monotonic milliseconds and nanoseconds, `pathSourceKind`, `pathId`, `sourceAnchor`, `targetAnchor`, `contourIdentity`, `branchId`, `geometryRevision`, `frameId`, `progress` and `drawReceiptIdentity`. Pre-path events carry explicit null path fields; the fields are not silently omitted.\n\n`pathSourceKind` is strictly one of `AUTHORED_R06_ASSET`, `LIVE_CONTOUR_DERIVED`, `UNRESOLVED`, or null before path creation. F0.2 selects `LIVE_CONTOUR_DERIVED` and leaves source asset ID null.\n\n## Ordering, identity and recovery\n\n- Deduplicate by full identity tuple plus `eventId`; the same ID/same payload is idempotent; same ID/different payload is rejected.\n- `eventSequence` and monotonic nanoseconds strictly increase within one identity tuple. A new host/session/context/photo/task/replay/layout identity starts a new stream; old events are stale.\n- A geometry revision invalidates the current path and any later branch receipts.\n- Every stage must reference the accepted upstream event/receipt; missing upstream evidence prevents progression.\n- No `PATH_TO_FISH` without resolved, drawn geometry. No `FISH_ENERGY_ARRIVED` without the real six-pass draw receipt.\n- `FLOW_CANCELLED` / `FLOW_FAILED` terminate the chain; they cannot be interpreted as success.\n\n## Separate Stage05 phases\n\nExpansion is 350–450 ms; local retract is a separate 690–950 ms phase. Those are design targets only. Current Main uses a 720 ms one-way progress interval and has no retract phase.\n''')
    (OUT/'contracts/STAGE04_05_RENDER_OWNERSHIP_V1.1.md').write_text('''# Stage04–05 Render Ownership V1.1\n\n## Single scene owners\n\n| Content | Sole existing owner | F0.2 rule |\n|---|---|---|\n| Full GLES3 scene / frame coordinator | `Tab2WaterWorldCanvas` + `Tab2WaterWorldSceneRenderer` | Keep one host and one coordinator. |\n| WaterWorld and Orb shell/volume | `WaterWorldStaticRenderer` + `OrbFluidVolumeRenderer` | Keep existing shell/volume graph; no separate production AIOrbScene. |\n| Orb-to-photo release | `TaskEnergyController` + `TaskEnergyRibbonRenderer` | Bind A resources through this owner only. |\n| Photo / refraction / perimeter | `PhotoTextureRenderer` + `PerimeterWaterLightRenderer` | Live `PhotoFrameGeometry`, one `PerimeterArcLengthTable`; no static rectangle. |\n| Live fish branch | `FishEnergyBranchGeometry` + `FishEnergyBranchRenderer` | Adapt existing branch owner; max 1 current branch (future <=2); no second renderer. |\n| Real contour | `FishContourGlowCanvas` | Keep Compose contour receipt/stability owner and true identity. |\n| Event envelope | RuntimeBreadcrumbStore / receipt handoff (future adapter) | Current Main breadcrumbs are not yet the normalized V1.1 event stream. |\n\n## Current Main draw/order and receipt facts\n\nThe scene draws Orb/WaterWorld, Orb energy, user photo, same-frame refraction snapshot, perimeter passes, then branch; real contour remains Compose-owned. Perimeter `PerimeterFlowDrawReceipt` requires actual L1/L2/L3 draw calls and L4 droplet/contact draw evidence, current V2 material, valid refraction texture and GL error 0. The continuous sequence additionally requires 24 contiguous frame IDs, >=250 ms, advancing flow time, and active layer IDs L1/L2/L3/L4. The scene only feeds sequence tracking while coverage is complete. Branch requires both side progress >=0.999 and an identity-valid sequence receipt.\n\nThe arrival receipt is emitted after all six branch calls are submitted and GL error is checked; it validates host/session/context/photo/task/layout/replay/contour identity, frame ID, progress, numerical anchor error <=0.5 px, all layer draw counts and arrival spark. This is draw-submission evidence, not visual-pixel evidence.\n''')

    (OUT/'README.md').write_text('''# F0.2 Resource Admission Pack\n\n**Task:** `FISH_MASK_F0_2_RESOURCE_ADMISSION_R1`  \n**Repository:** `pan277942135/Fish-Mask-Demo`  \n**F0.1 accepted baseline:** `9a0638ad85c397bbf8eb94587b8d84e2f060a872`  \n**Target:** `main` only.\n\nThis package audits and closes the static resource/geometry/material/event contract for Stage 04–05. It does not change production Kotlin/Java/Shader files, run Gradle/APK/GPU/device tests or claim runtime visual acceptance. Exact F0 design source files remain `CONTRACT_DEFINED_RUNTIME_PENDING` until a later implementation binds them.\n\n## Main findings\n\n- **FishEnergyBranch:** reuse geometry with renderer adaptation. `preferredTargetPositionPx` ranks actual contour candidates; it is not the endpoint. Existing branch is one 720 ms forward reveal, five continuous ribbon passes plus arrival spark; branch-specific moving droplets/retract are absent.\n- **R06:** `R06_ASSET_UNRESOLVED`; accept the independent `LIVE_CONTOUR_DERIVED_BRANCH` source through Main's current geometry (`sourceAssetId=null`). Do not rename Orb Resident curves.\n- **B05/B06:** original wide interior-crossing paths are rejected for perimeter use; their possible Stage05 authored-candidate role remains `UNRESOLVED` because the flattened reference cannot prove live Mask anchoring. New local-photo edge-lane candidates are provided and statically sampled; original files are preserved.\n- **A12/A13/B17:** v1.1 configs define actual slots, channels, UV orientation, filter and wrap; production sampling remains pending.\n- **A01–A15/B01–B18:** all 33 IDs have a source file, single owner/consumer contract and explicit status in the matrix.\n- **Event contract:** v1.1 schema preserves full identity, source provenance, anchors, branch and draw receipt; current Main evidence names and gaps are recorded.\n\n## Previews\n\n`previews/A/` and `previews/B/` contain static source overlays/composites, resource sheets, binding diagrams and channel previews. `previews/STAGE05/` contains abstract contract diagrams because no runtime Mask sample is included. `previews/B05_B06/` contains source/candidate overlays, control handles and ownership decision. None is a GLES screenshot.\n\n## Validation and evidence\n\nFrom repository root, run `python3 design/stage04-05-waterlight/f0.2/tools/validate_svg_geometry.py`, `python3 design/stage04-05-waterlight/f0.2/tools/validate_f0_2_resources.py`, `python3 design/stage04-05-waterlight/f0.2/tools/build_f0_2_previews.py`, then `python3 design/stage04-05-waterlight/f0.2/tools/validate_f0_2_evidence.py`. The evidence tool reruns both static validators, verifies every preview, writes reports/manifest, and packages the complete F0.2 evidence ZIP with CRC and unique-entry checks. It does not check SHA256 for either archived reference image.\n\nThe evidence ZIP is `F0_2_RESOURCE_ADMISSION_PACK.zip`; original reference PNGs and the original F0 resource ZIP are included as input copies.\n''')

if __name__=='__main__':
    matrix=create_matrix();write_configs(matrix);write_docs(matrix)
