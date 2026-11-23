#version 330
// Adapted from Create Broken Bad client shader, Create Fly community (CC0).
#moj_import <minecraft:globals.glsl>
uniform sampler2D InSampler;
in vec2 texCoord;
layout(std140) uniform SamplerInfo { vec2 OutSize; vec2 InSize; };
out vec4 fragColor;
layout(std140) uniform VaporworksVisualIntensity { vec4 Intensity; };
void main() {
    float t = GameTime * 1100.0;
    vec2 uv = clamp(texCoord + vec2(sin(t * 5.0 + texCoord.y * 23.0) * 0.003, 0.0), 0.0, 1.0);
    vec3 color = texture(InSampler, uv).rgb;
    float gray = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(color, vec3(gray * 0.92, gray, gray * 0.88), 0.58);
    float edge = smoothstep(0.75, 0.2, length((texCoord - 0.5) * vec2(1.0, 0.8)));
    fragColor = vec4(clamp(color * (0.62 + 0.38 * edge), 0.0, 1.0), 1.0);
    fragColor = mix(texture(InSampler, texCoord), fragColor, Intensity.x);
}
