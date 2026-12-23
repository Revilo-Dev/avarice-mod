#version 330
#extension GL_ARB_separate_shader_objects : require
layout(location = 0) in vec3 worldRay;
layout(location = 1) flat in float mistTime;
layout(location = 2) flat in vec4 daylight;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 uv = (worldRay.xy / 0.075 - vec2(0.5, 13.0)) / vec2(8.0, 13.0);
    vec3 origin = vec3(daylight.x * 0.3, daylight.y * 0.3, -max(daylight.z * 0.3, 0.08));
    vec3 surface = vec3(worldRay.xy / 0.075 * 0.3, 0.0);
    vec3 ray = normalize(surface - origin);
    float nearest = 1000.0;
    float light = 0.0;
    for (int i = 0; i < 64; i++) {
        float height = float(i) * 0.42;
        float depth = 1.0 + float(i) * 0.65;
        float top = abs(ray.y) > 0.0001 ? (height - origin.y) / ray.y : -1.0;
        vec3 p = origin + ray * top;
        if (top > 0.0 && top < nearest && abs(p.x) < 3.0 && p.z >= depth && p.z <= depth + 0.65) {
            nearest = top;
            float tread = (p.z - depth) / 0.65;
            float side = smoothstep(0.0, 0.18, 3.0 - abs(p.x));
            float grain = 0.96 + 0.04 * sin(p.x * 29.0 + p.z * 17.0) * sin(p.z * 43.0);
            float bevel = 0.04 * (1.0 - smoothstep(0.0, 0.06, tread));
            light = (0.45 + 0.12 * tread + bevel) * mix(0.55, 1.0, side) * grain * exp(-top * 0.07);
        }
        float front = (depth - origin.z) / ray.z;
        p = origin + ray * front;
        if (front > 0.0 && front < nearest && abs(p.x) < 3.0 && p.y >= height - 0.42 && p.y < height) {
            nearest = front;
            float riser = clamp((p.y - height + 0.42) / 0.42, 0.0, 1.0);
            float side = smoothstep(0.0, 0.18, 3.0 - abs(p.x));
            light = mix(0.28, 0.48, riser) * mix(0.55, 1.0, side) * exp(-front * 0.07);
        }
    }
    float fade = 1.0 - smoothstep(0.65, 1.0, max(abs(uv.x), abs(uv.y)));
    fragColor = vec4(vec3(0.72, 0.40, 0.20) * light * fade, 1.0);
}
