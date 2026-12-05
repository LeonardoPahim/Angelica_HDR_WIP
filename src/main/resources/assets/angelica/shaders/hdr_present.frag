#version 330 core

in vec2 v_TexCoord;

uniform sampler2D u_Texture;
uniform int u_OutputMode;        // 0 = scRGB linear Rec.709 (1.0 = 80 nits), 1 = HDR10 Rec.2020 ST.2084 PQ
uniform float u_PaperWhiteScale; // paperWhiteNits / 80.0
uniform float u_PeakScale;       // peakNits / 80.0
uniform int u_InputIsLinearHdr;  // 0 = sRGB input (decode EOTF), 1 = already linear HDR (1.0 = paper white)

out vec4 fragColor;

// Sign-preserving extended sRGB EOTF (supports values > 1.0 from float FBOs)
vec3 srgbToLinear(vec3 c) {
    vec3 s = sign(c);
    vec3 a = abs(c);
    vec3 lo = a / 12.92;
    vec3 hi = pow((a + 0.055) / 1.055, vec3(2.4));
    return s * mix(lo, hi, greaterThan(a, vec3(0.04045)));
}

// ITU-R BT.709 -> BT.2020 linear primaries matrix (column-major in GLSL)
const mat3 REC709_TO_REC2020 = mat3(
    0.6274040, 0.0690970, 0.0163916,
    0.3292820, 0.9195400, 0.0880132,
    0.0433136, 0.0113612, 0.8955950
);

// SMPTE ST 2084 (PQ) OETF: input L in [0, 1] where 1.0 = 10,000 nits
vec3 linearToPQ(vec3 L) {
    const float m1 = 2610.0 / 16384.0;
    const float m2 = 2523.0 / 32.0;
    const float c1 = 3424.0 / 4096.0;
    const float c2 = 2413.0 / 128.0;
    const float c3 = 2392.0 / 128.0;
    vec3 Lm1 = pow(max(L, vec3(0.0)), vec3(m1));
    return pow((c1 + c2 * Lm1) / (1.0 + c3 * Lm1), vec3(m2));
}

void main() {
    vec3 sampled = texture(u_Texture, v_TexCoord).rgb;

    vec3 linear709 = (u_InputIsLinearHdr != 0)
        ? (sampled * u_PaperWhiteScale)
        : (srgbToLinear(sampled) * u_PaperWhiteScale);

    if (u_OutputMode == 1) {
        vec3 linear2020 = clamp(REC709_TO_REC2020 * linear709, vec3(0.0), vec3(u_PeakScale));
        vec3 pq = linearToPQ(clamp(linear2020 * (80.0 / 10000.0), vec3(0.0), vec3(1.0)));
        fragColor = vec4(pq, 1.0);
    } else {
        // Preserve negative scRGB components for wide-gamut (P3/Rec.2020) colors
        fragColor = vec4(clamp(linear709, vec3(-u_PeakScale), vec3(u_PeakScale)), 1.0);
    }
}
