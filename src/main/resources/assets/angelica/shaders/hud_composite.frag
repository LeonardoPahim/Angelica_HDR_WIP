#version 330 core

in vec2 v_TexCoord;

uniform sampler2D u_Texture;
uniform sampler2D u_Depth;
uniform float u_HudBrightness;

out vec4 fragColor;

void main() {
    vec4 color = texture(u_Texture, v_TexCoord);
    color.rgb *= u_HudBrightness;
    fragColor = color;
    gl_FragDepth = texture(u_Depth, v_TexCoord).r;
}
