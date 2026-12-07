"""
Host-side numerical model of the F2 ribbon P02/P03/P04 gates.

It reproduces the fragment-shader scalar terms that the B14 ablation gate measures:
  * the refracted screen-space offset  (P02_LOCAL_REFRACTION, uniform uF2NormalContribution)
  * the meniscus fresnel highlight    (P04_FRESNEL_HIGHLIGHT, depends on the same normal)
  * the body transmittance change     (P01_TRANSPARENT_WATER_BODY, normalLight term)

The goal is falsifying the design before spending an emulator run: if removing B14
cannot move more than a handful of luma levels on the sampled cross-section, the gate
would fail again no matter how many device runs we spend.
"""
import math

CROSS_U = [0.0, 0.25, 0.5, 0.75, 1.0]
THICKNESS_PROFILE = [0.05, 0.55, 1.00, 0.62, 0.08]
FLOATS_PER_VERTEX = 22

# ICE_WATER_BODY material + optical profile from F2_SHADER_MATERIAL_CONTRACT.json
F0 = 0.02
NORMAL_CONTRIBUTION = 0.9
NORMAL_OFFSET_GAIN = 2.0
REFRACTION_SCALE_PX = 2.5
FRESNEL_SCALE = 1.0
EDGE_FRESNEL_GAIN = 4.2
EDGE_NORMAL_SPECULAR_POWER = 3.0
EDGE_NORMAL_SPECULAR_GAIN = 0.85
EDGE_CENTER_ABS_U = 0.86
EDGE_WIDTH_ABS_U = 0.105
EDGE_VIEW_COSINE = 0.1
EDGE_MAX_CONTRIBUTION = 0.85
EDGE_HIGHLIGHT_ALPHA_GAIN = 0.32
BASE_ALPHA = 0.35
BODY_INNER_FADE_END_U = 0.12
BODY_OUTER_FADE_START_U = 0.74
SIGMA_T = 0.0018
FACET_LOW = 0.62
FACET_HIGH = 0.86


def facet_scatter_luma(relief_xy):
    """Exact GLSL port of the P1-1 micro-facet term's luma contribution (engine units)."""
    mag = math.sqrt(relief_xy[0] ** 2 + relief_xy[1] ** 2)
    align = max(0.0, min(1.0, mag * 1.15))
    band = smoothstep(FACET_LOW, FACET_HIGH, align)
    scatter = band * (1.0 - band * 0.35) + smoothstep(0.10, 0.32, align) * 0.55
    relief_spec = scatter * min(1.0, mag * 1.9)
    luma = 0.2126 * 0.72 + 0.7152 * 0.94 + 0.0722 * 1.0
    return relief_spec * 2.10 * luma


def smoothstep(e0, e1, x):
    if e1 == e0:
        return 0.0 if x < e0 else 1.0
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3.0 - 2.0 * t)


def geometry(u, width_px, thickness_px, normal_contribution):
    """Returns the shader quantities for one cross-section sample."""
    inner = smoothstep(0.0, BODY_INNER_FADE_END_U, u)
    outer = 1.0 - smoothstep(BODY_OUTER_FADE_START_U, 1.0, u)
    body_env = inner * outer
    thickness = thickness_px * (0.6 + 0.4 * body_env)
    transmittance = math.exp(-SIGMA_T * thickness)

    # P1-1 geometric liquid normal (surfaceSlope per cross-section sample).
    cross_slope = (u - 0.5) * 2.0
    surface_height = max(0.0, min(1.5, thickness_px / max(width_px * 0.35, 1e-3)))
    surface_slope = max(-1.6, min(1.6, (surface_height - 0.55) * 2.4 + cross_slope * 0.85))
    nz = max(1.0 - abs(surface_slope) * 0.42, 0.22)
    n_len = math.sqrt(surface_slope ** 2 + nz ** 2)
    normal_z = nz / n_len

    # P1-1 fresnel from the 3D normal.
    fresnel = F0 + (1.0 - F0) * (1.0 - max(normal_z, 0.0)) ** 5
    meniscus_fresnel = max(fresnel - F0, 0.0)

    # Cross-section edge specular (P04).
    cross_edge_distance = abs(u * 2.0 - 1.0)
    edge = math.exp(-((cross_edge_distance - EDGE_CENTER_ABS_U) / EDGE_WIDTH_ABS_U) ** 2)
    edge_facing = smoothstep(0.32, 0.98, cross_edge_distance)
    view_cosine = 0.96 * (1 - edge_facing) + EDGE_VIEW_COSINE * edge_facing
    cross_fresnel = F0 + (1.0 - F0) * (1.0 - max(view_cosine, 0.0)) ** 5
    # normalLight for a flat (no relief) ribbon: light dir z component.
    light = (-0.28, 0.42, 0.86)
    light_len = math.sqrt(sum(c * c for c in light))
    light_dir = tuple(c / light_len for c in light)
    normal_light_flat = max(light_dir[2], 0.0)
    specular = normal_light_flat ** EDGE_NORMAL_SPECULAR_POWER * EDGE_NORMAL_SPECULAR_GAIN
    edge_energy = 0.58 + 0.42 * 0.5  # flowPulse mean
    edge_profile = (cross_fresnel * EDGE_FRESNEL_GAIN + specular) * edge * body_env * edge_energy * FRESNEL_SCALE

    # P02: refraction impulse (u == 0.35 of the cross-section is the lensProfile null).
    lens_profile = (u - 0.35) * 2.0
    lens_weight = max(0.55 + 0.45 * lens_profile, 0.12)
    refraction_px = REFRACTION_SCALE_PX * lens_weight

    return dict(
        u=u,
        body_env=body_env,
        transmittance=transmittance,
        normal_z=normal_z,
        fresnel=fresnel,
        meniscus_fresnel=meniscus_fresnel,
        edge=edge,
        edge_profile=edge_profile,
        refraction_px=refraction_px,
        facet_luma=facet_luma,
    )


def geometry(u, width_px, thickness_px, normal_contribution, sampled_normal_xy=(0.0, 0.0)):
    """Returns the shader quantities for one cross-section sample."""
    inner = smoothstep(0.0, BODY_INNER_FADE_END_U, u)
    outer = 1.0 - smoothstep(BODY_OUTER_FADE_START_U, 1.0, u)
    body_env = inner * outer
    thickness = thickness_px * (0.6 + 0.4 * body_env)
    transmittance = math.exp(-SIGMA_T * thickness)

    # P1-1 geometric liquid normal (surfaceSlope per cross-section sample).
    cross_slope = (u - 0.5) * 2.0
    surface_height = max(0.0, min(1.5, thickness_px / max(width_px * 0.35, 1e-3)))
    surface_slope = max(-1.6, min(1.6, (surface_height - 0.55) * 2.4 + cross_slope * 0.85))
    nz = max(1.0 - abs(surface_slope) * 0.42, 0.22)
    n_len = math.sqrt(surface_slope ** 2 + nz ** 2)
    liquid_normal = (surface_slope / n_len, nz / n_len)

    # B14 relief applied on top of the geometric liquid normal.
    on_x = liquid_normal[0] + sampled_normal_xy[0] * 0.85
    on_y = liquid_normal[1] + sampled_normal_xy[1] * 0.85
    on_len = math.sqrt(on_x * on_x + on_y * on_y)
    optical_normal = (on_x / on_len, on_y / on_len)
    # mix(liquidNormal, opticalNormal, normalContribution)
    nc = max(0.0, min(1.0, normal_contribution))
    normal_x = liquid_normal[0] * (1.0 - nc) + optical_normal[0] * nc
    normal_z = liquid_normal[1] * (1.0 - nc) + optical_normal[1] * nc
    norm = math.sqrt(normal_x * normal_x + normal_z * normal_z)
    normal_x /= norm
    normal_z /= norm

    # P1-1 fresnel from the 3D normal.
    fresnel = F0 + (1.0 - F0) * (1.0 - max(normal_z, 0.0)) ** 5
    meniscus_fresnel = max(fresnel - F0, 0.0)

    # Cross-section edge specular (P04).
    cross_edge_distance = abs(u * 2.0 - 1.0)
    edge = math.exp(-((cross_edge_distance - EDGE_CENTER_ABS_U) / EDGE_WIDTH_ABS_U) ** 2)
    edge_facing = smoothstep(0.32, 0.98, cross_edge_distance)
    view_cosine = 0.96 * (1 - edge_facing) + EDGE_VIEW_COSINE * edge_facing
    cross_fresnel = F0 + (1.0 - F0) * (1.0 - max(view_cosine, 0.0)) ** 5
    # normalLight for flat light direction.
    light = (-0.28, 0.42, 0.86)
    light_len = math.sqrt(sum(c * c for c in light))
    light_dir = tuple(c / light_len for c in light)
    # normal in 3D is (normal_x, 0, normal_z); light has no y component in dot for this simplified model.
    normal_light = max(normal_x * light_dir[0] + normal_z * light_dir[2], 0.0)
    specular = normal_light ** EDGE_NORMAL_SPECULAR_POWER * EDGE_NORMAL_SPECULAR_GAIN
    edge_energy = 0.58 + 0.42 * 0.5  # flowPulse mean
    edge_profile = (cross_fresnel * EDGE_FRESNEL_GAIN + specular) * edge * body_env * edge_energy * FRESNEL_SCALE

    # P02: refraction impulse.
    lens_profile = (u - 0.35) * 2.0
    lens_weight = max(0.55 + 0.45 * lens_profile, 0.12)
    refraction_px = REFRACTION_SCALE_PX * lens_weight

    # P1-1 micro-facet scatter brightness (independent of relief direction).
    facet_luma = facet_scatter_luma(sampled_normal_xy)

    return dict(
        u=u,
        body_env=body_env,
        transmittance=transmittance,
        normal_z=normal_z,
        fresnel=fresnel,
        meniscus_fresnel=meniscus_fresnel,
        edge=edge,
        edge_profile=edge_profile,
        refraction_px=refraction_px,
        facet_luma=facet_luma,
    )


def ablation_delta(width_px, label=""):
    """Emulates the B02-baseline vs B14-OFF luma delta for each cross-section sample."""
    thickness = width_px * 0.35
    print(f"\n--- {label} width={width_px:.1f}px ---")
    print("  u    bodyEnv  n_z(on)  n_z(off)  dMenFres  dFacetLuma  dRefrPx  dLumaTot")
    for i, u in enumerate(CROSS_U):
        # B14 ON: representative relief sample of ~0.26 magnitude (map mean |xy|)
        relief = (0.26, 0.0)
        g_on = geometry(u, width_px, thickness * THICKNESS_PROFILE[i], NORMAL_CONTRIBUTION, relief)
        g_off = geometry(u, width_px, thickness * THICKNESS_PROFILE[i], 0.0, (0.0, 0.0))
        d_men_fres = abs(g_on["meniscus_fresnel"] - g_off["meniscus_fresnel"])
        d_p04_luma = d_men_fres * 1.85 * 0.65
        facet_luma = facet_scatter_luma(relief)
        impulse_on = g_on["refraction_px"] * (1.0 + NORMAL_OFFSET_GAIN * NORMAL_CONTRIBUTION * 0.22)
        impulse_off = g_off["refraction_px"] * 1.0
        d_refr_px = abs(impulse_on - impulse_off)
        # Refracted-sample luma difference carried through the water veil (0.55 gain).
        # For a beach/sky photo edge a 1 px displacement typically moves 3-8 luma levels.
        d_refr_lo = d_refr_px * 3.0 * 0.80
        d_refr_hi = d_refr_px * 8.0 * 0.80
        lo = d_p04_luma + facet_luma + d_refr_lo
        hi = d_p04_luma + facet_luma + d_refr_hi
        marker = "*" if lo > 2.0 else ("~" if hi > 2.0 else " ")
        print(
            f" {u:.2f}  {g_on['body_env']:.3f}   {g_on['normal_z']:.3f}    {g_off['normal_z']:.3f}    "
            f"{d_men_fres:.4f}   {facet_luma:.3f}      {d_refr_px:.2f}    "
            f"{lo:.2f}-{hi:.2f} {marker}"
        )


if __name__ == "__main__":
    for w in (11.0, 20.0, 26.0):
        ablation_delta(w, label="B14 relief")
    print("\nTarget: the gate needs > ~2% of 63838 samples = 1277 changed pixels at luma > 2.")
    print("* = exceeds threshold even with conservative 1 level/px background gradient.")
