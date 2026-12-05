#version 330 core

in vec2 v_TexCoord;

uniform sampler2D u_Texture;
uniform float u_WorldScale; // hdrPaperWhiteNits / hdrHudNits (linear luminance ratio)

out vec4 fragColor;

vec3 srgbToLinear(vec3 c) {
    vec3 s = sign(c);
    vec3 a = abs(c);
    vec3 lo = a / 12.92;
    vec3 hi = pow((a + 0.055) / 1.055, vec3(2.4));
    return s * mix(lo, hi, greaterThan(a, vec3(0.04045)));
}

vec3 linearToSrgb(vec3 c) {
    vec3 s = sign(c);
    vec3 a = abs(c);
    vec3 lo = a * 12.92;
    vec3 hi = 1.055 * pow(a, vec3(1.0 / 2.4)) - 0.055;
    return s * mix(lo, hi, greaterThan(a, vec3(0.0031308)));
}

void main() {
    vec4 sampled = texture(u_Texture, v_TexCoord);
    vec3 scaled = linearToSrgb(srgbToLinear(sampled.rgb) * u_WorldScale);
    fragColor = vec4(scaled, sampled.a);
}
