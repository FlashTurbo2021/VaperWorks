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
    float t = Intensity.y * 950.0;
    vec2 drift = vec2(sin(texCoord.y * 13.0 + t), cos(texCoord.x * 10.0 - t * 0.7)) * 0.006;
    vec3 a = texture(InSampler, clamp(texCoord + drift, 0.0, 1.0)).rgb;
    vec3 b = texture(InSampler, clamp(texCoord - drift * 1.8, 0.0, 1.0)).rgb;
    float haze = 0.18 + 0.1 * sin(t * 1.6);
    vec3 color = mix(a, b, haze);
    color = mix(color, vec3(color.r * 1.05, color.g * 1.14, color.b * 0.90), 0.48);
    fragColor = vec4(clamp(color + vec3(0.012, 0.025, 0.007), 0.0, 1.0), 1.0);
    fragColor = mix(texture(InSampler, texCoord), fragColor, Intensity.x);
}
