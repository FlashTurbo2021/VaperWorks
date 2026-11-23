#version 330
#extension GL_ARB_separate_shader_objects : require
// Adapted from Create Broken Bad client shader, Create Fly community (CC0).
// Time is supplied in Intensity.y; 26.3 GLSL has no moj_import preprocessor.

uniform sampler2D InSampler;
layout(location = 0) in vec2 texCoord;
layout(std140) uniform SamplerInfo { vec2 OutSize; vec2 InSize; };
layout(location = 0) out vec4 fragColor;

layout(std140) uniform VaporworksVisualIntensity { vec4 Intensity; };
void main() {
    float t = Intensity.y * 1600.0;
    float tremor = (sin(t * 13.0) + 0.6 * sin(t * 21.0)) * 3.0 / InSize.x;
    vec2 uv = clamp(texCoord + vec2(tremor, sin(t * 8.0) * 1.5 / InSize.y), 0.0, 1.0);
    vec3 color = texture(InSampler, uv).rgb;
    float gray = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(color, vec3(gray), 0.82);
    float grain = fract(sin(dot(floor(texCoord * InSize) + floor(t * 12.0),
        vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    float vignette = 1.0 - smoothstep(0.22, 0.78, length((texCoord - 0.5) * vec2(1.0, 0.85)));
    float shadow = smoothstep(0.75, 0.95,
        sin(texCoord.x * 9.0 + t * 0.65) * sin(texCoord.y * 7.0 - t * 0.4));
    color = color * (0.38 + 0.62 * vignette) * (1.0 - shadow * 0.28) + grain * 0.075;
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
    fragColor = mix(texture(InSampler, texCoord), fragColor, Intensity.x);
}
