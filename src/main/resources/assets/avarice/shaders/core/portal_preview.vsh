#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
layout(location = 0) out vec2 texCoord;
void main() {
    vec2 corners[6] = vec2[6](vec2(0,0), vec2(1,0), vec2(1,1), vec2(0,0), vec2(1,1), vec2(0,1));
    vec2 p = corners[gl_VertexIndex];
    texCoord = mix(ColorModulator.xy, ColorModulator.zw, vec2(p.x, 1.0 - p.y));
    gl_Position = ModelViewMat * vec4(p, 0.0, 1.0);
}
