#version 450

layout(std140, set = 0, binding = 0) uniform UBO {
    mat4 MVP;
} global;

layout(push_constant) uniform Push {
    vec4 SourceSize;
    vec4 OriginalSize;
    vec4 OutputSize;
    uint FrameCount;
    float RSUBPIX_R;
    float GSUBPIX_G;
    float BSUBPIX_B;
    float GAIN;
    float AMBIENT;
} params;

#pragma parameter RSUBPIX_R "Red Subpixel" 1.0 0.0 1.0 0.05
#pragma parameter GSUBPIX_G "Green Subpixel" 1.0 0.0 1.0 0.05
#pragma parameter BSUBPIX_B "Blue Subpixel" 1.0 0.0 1.0 0.05
#pragma parameter GAIN "LCD Gain" 1.15 0.5 2.0 0.05
#pragma parameter AMBIENT "Ambient Light" 0.08 0.0 0.5 0.02

#pragma stage vertex
layout(location = 0) in vec4 Position;
layout(location = 1) in vec2 TexCoord;
layout(location = 0) out vec2 vTexCoord;

void main() {
    gl_Position = global.MVP * Position;
    vTexCoord = TexCoord;
}

#pragma stage fragment
layout(location = 0) in vec2 vTexCoord;
layout(location = 0) out vec4 FragColor;
layout(set = 0, binding = 2) uniform sampler2D Source;

void main() {
    vec2 sub = fract(vTexCoord * params.OriginalSize.xy);
    vec3 raw = texture(Source, vTexCoord).rgb;
    float rowMask = smoothstep(0.02, 0.16, sub.y) * (1.0 - smoothstep(0.84, 0.98, sub.y));
    vec3 subMask = vec3(
        smoothstep(0.02, 0.12, sub.x) * (1.0 - smoothstep(0.24, 0.34, sub.x)) * params.RSUBPIX_R,
        smoothstep(0.34, 0.44, sub.x) * (1.0 - smoothstep(0.56, 0.66, sub.x)) * params.GSUBPIX_G,
        smoothstep(0.66, 0.76, sub.x) * (1.0 - smoothstep(0.88, 0.98, sub.x)) * params.BSUBPIX_B
    );
    vec3 blended = raw * mix(vec3(0.48), vec3(0.56) + subMask * 0.92, rowMask) * params.GAIN + vec3(params.AMBIENT * 0.08);
    FragColor = vec4(clamp(blended, 0.0, 1.0), 1.0);
}
