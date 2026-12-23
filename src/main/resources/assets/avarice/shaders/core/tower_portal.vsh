#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
layout(location = 0) out vec3 worldRay;
layout(location = 1) flat out float mistTime;
layout(location = 2) flat out vec4 daylight;
void main() {
    vec2 corners[6] = vec2[6](vec2(0,0), vec2(1,0), vec2(1,1), vec2(0,0), vec2(1,1), vec2(0,1));
    vec2 p = corners[gl_VertexIndex] * vec2(ColorModulator.z, 1.0);
    worldRay = vec3((ColorModulator.xy + p) * 0.075, 1.0);
    mistTime = ColorModulator.w;
    daylight = vec4(ModelOffset, 1.0);
    gl_Position = ModelViewMat * vec4(p, 0.0, 1.0);
}
