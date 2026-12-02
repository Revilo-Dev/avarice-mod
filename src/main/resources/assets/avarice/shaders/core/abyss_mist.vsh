#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) out vec3 worldRay;
layout(location = 1) flat out float mistTime;
layout(location = 2) flat out vec4 daylight;

void main() {
    vec2 uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
    vec2 ndc = uv * 2.0 - 1.0;
    vec3 eyeRay = vec3(ndc * ColorModulator.xy, -1.0);
    worldRay = transpose(mat3(ModelViewMat)) * eyeRay;
    mistTime = ColorModulator.w;
    daylight = vec4(ModelViewMat[3].xyz, ColorModulator.z);
    gl_Position = vec4(ndc, 0.0, 1.0);
}
