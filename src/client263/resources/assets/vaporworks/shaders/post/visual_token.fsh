#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D InSampler;
layout(std140) uniform VaporworksVisualToken {
    vec4 TintStrength;
    vec4 Motion;
};
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
void main() {
    float strength = TintStrength.a;
    vec2 p = texCoord * 2.0 - 1.0;
    float edge = smoothstep(0.15, 1.3, dot(p, p));
    float wave = sin(Motion.x * 1.4);
    vec2 uv = clamp(texCoord + p * (0.0025 * strength * wave * edge), vec2(0.002), vec2(0.998));
    vec2 fringe = p * (0.0018 * strength * edge);
    vec3 color = vec3(texture(InSampler, clamp(uv + fringe, vec2(0.002), vec2(0.998))).r,
                      texture(InSampler, uv).g,
                      texture(InSampler, clamp(uv - fringe, vec2(0.002), vec2(0.998))).b);
    color = mix(color, color * 0.78 + TintStrength.rgb * 0.22, strength * edge * 0.55);
    color *= 1.0 - strength * edge * 0.10;
    fragColor = vec4(color, 1.0);
}
