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
    float t = Intensity.y * 1250.0;
    vec2 block = floor(texCoord * InSize / 4.0) * 4.0 / InSize;
    vec3 color = texture(InSampler, block).rgb;
    float gray = dot(color, vec3(0.2126, 0.7152, 0.0722));
    float flicker = 0.68 + 0.16 * sin(t * 9.0);
    float ring = smoothstep(0.52, 0.15, length(texCoord - 0.5));
    fragColor = vec4(vec3(gray * flicker * (0.5 + 0.5 * ring)), 1.0);
    fragColor = mix(texture(InSampler, texCoord), fragColor, Intensity.x);
}
