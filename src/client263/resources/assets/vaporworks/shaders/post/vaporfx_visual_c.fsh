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
    float t = Intensity.y * 1350.0;
    vec2 center = texCoord - 0.5;
    float radius = length(center);
    float angle = sin(radius * 42.0 - t * 3.3) * 0.08;
    mat2 rotation = mat2(cos(angle), -sin(angle), sin(angle), cos(angle));
    vec2 uv = clamp(rotation * center + 0.5, 0.0, 1.0);
    vec2 ghost = vec2(0.014 * sin(t), 0.011 * cos(t * 0.8));
    vec3 color = texture(InSampler, uv).rgb;
    vec3 echo = texture(InSampler, clamp(uv + ghost, 0.0, 1.0)).rgb;
    color = mix(color, vec3(echo.b, color.g, echo.r), 0.38);
    color = mix(color, vec3(color.r * 1.16, color.g * 0.88, color.b * 1.25), 0.46);
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
    fragColor = mix(texture(InSampler, texCoord), fragColor, Intensity.x);
}
