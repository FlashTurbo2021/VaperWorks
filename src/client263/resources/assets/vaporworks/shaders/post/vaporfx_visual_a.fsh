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
    float t = Intensity.y * 1150.0;
    float pulse = 0.5 + 0.5 * sin(t * 2.7);
    vec2 centered = texCoord - vec2(0.5);
    float radius = length(centered);
    float wave = sin(radius * 34.0 - t * 4.0) * (0.006 + pulse * 0.003);
    vec2 warped = clamp(texCoord + centered * wave / max(radius, 0.05)
        + vec2(sin(texCoord.y * 22.0 + t * 1.8), cos(texCoord.x * 17.0 - t)) * 0.0035, 0.0, 1.0);

    // A wandering double image creates apparent movement in still scenery.
    vec2 ghostOffset = vec2(0.018 * sin(t * 0.67), 0.012 * cos(t * 0.53));
    vec3 scene = texture(InSampler, warped).rgb;
    vec3 ghost = texture(InSampler, clamp(warped + ghostOffset, 0.0, 1.0)).rgb;
    vec2 split = vec2((4.0 + pulse * 5.0) / InSize.x, 0.0);
    vec3 splitColor = vec3(texture(InSampler, clamp(warped + split, 0.0, 1.0)).r,
                           scene.g,
                           texture(InSampler, clamp(warped - split, 0.0, 1.0)).b);
    float apparition = smoothstep(0.35, 0.9, sin(texCoord.x * 10.0 + t * 0.9)
        * sin(texCoord.y * 13.0 - t * 0.7));
    vec3 color = mix(splitColor, ghost.bgr, apparition * 0.34);
    color = mix(color, vec3(color.r * 1.08, color.g * 0.92, color.b * 1.25), 0.42);
    color += vec3(0.035, 0.012, 0.065) * pulse;
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
    fragColor = mix(texture(InSampler, texCoord), fragColor, Intensity.x);
}
