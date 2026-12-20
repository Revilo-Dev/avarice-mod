#version 330
#extension GL_ARB_separate_shader_objects : require
layout(location = 0) in vec3 worldRay;
layout(location = 1) flat in float mistTime;
layout(location = 2) flat in vec4 daylight;
layout(location = 0) out vec4 fragColor;
float cell(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(cell(i), cell(i + vec2(1, 0)), f.x), mix(cell(i + vec2(0, 1)), cell(i + vec2(1, 1)), f.x), f.y);
}
void main() {
    vec3 ray = normalize(worldRay);
    float height = clamp(ray.y, 0.0, 1.0);
    vec3 sky = mix(vec3(0.73, 0.87, 1.0), vec3(0.12, 0.43, 0.88), sqrt(height));
    if (ray.y > 0.015) {
        vec2 p = ray.xz / max(ray.y, 0.08) * 1.8 + vec2(mistTime * 0.012, mistTime * 0.004);
        float cloud = noise(p) * 0.58 + noise(p * 2.1) * 0.28 + noise(p * 4.3) * 0.14;
        float cover = smoothstep(0.49, 0.70, cloud) * smoothstep(0.02, 0.16, ray.y);
        sky = mix(sky, mix(vec3(0.86, 0.91, 0.98), vec3(1.0), smoothstep(0.5, 0.8, cloud)), cover);
    }
    float sun = pow(max(dot(ray, normalize(daylight.xyz)), 0.0), 420.0);
    sky += vec3(1.0, 0.85, 0.56) * sun * 0.45;
    fragColor = vec4(sky, 1.0);
}
