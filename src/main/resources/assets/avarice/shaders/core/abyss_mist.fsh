#version 330
#extension GL_ARB_separate_shader_objects : require

layout(location = 0) in vec3 worldRay;
layout(location = 1) flat in float mistTime;
layout(location = 2) flat in vec4 daylight;
layout(location = 0) out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.11369, 0.13787));
    p += dot(p, p.yzx + 19.19);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 cell = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec4 a = vec4(hash(cell), hash(cell + vec3(1, 0, 0)),
                  hash(cell + vec3(0, 1, 0)), hash(cell + vec3(1, 1, 0)));
    vec4 b = vec4(hash(cell + vec3(0, 0, 1)), hash(cell + vec3(1, 0, 1)),
                  hash(cell + vec3(0, 1, 1)), hash(cell + vec3(1, 1, 1)));
    vec4 z = mix(a, b, f.z);
    return mix(mix(z.x, z.y, f.x), mix(z.z, z.w, f.x), f.y);
}

void main() {
    vec3 ray = normalize(worldRay);
    vec3 wind = vec3(0.048, 0.003, -0.018) * mistTime;
    vec3 shear = vec3(-0.020, 0.012, 0.027) * mistTime;
    float horizon = exp(-4.2 * abs(ray.y + 0.035));
    vec3 color = mix(vec3(0.018, 0.020, 0.026), vec3(0.055, 0.065, 0.082), horizon);
    vec3 mist = vec3(0.0);
    float transmittance = 1.0;

    for (int layer = 0; layer < 9; ++layer) {
        float step = float(layer) + 0.5;
        float distance = 0.27 + step * step * 0.077;
        vec3 p = ray * distance * vec3(1.0, 2.0, 1.0);
        vec3 advected = p - wind;
        float bank = noise(advected * 0.97);
        float curl = noise(p * 2.6 + vec3(bank * 2.7, 1.4, -bank * 1.7) - wind * 1.7 + shear);
        float body = smoothstep(0.42, 0.73, bank * 0.74 + curl * 0.26);
        float ribbon = smoothstep(0.50, 0.79, curl) * smoothstep(0.34, 0.65, bank);
        float alpha = (body * 0.31 + ribbon * 0.19) * (0.76 + horizon * 0.24);
        vec3 shade = mix(vec3(0.074, 0.092, 0.121), vec3(0.220, 0.261, 0.304), curl);
        mist += transmittance * alpha * shade;
        transmittance *= 1.0 - alpha;
    }

    color = color * transmittance + mist;
    float phase = daylight.w;
    float veil = 1.0;
    if (phase > 0.01) {
        float angularDistance = acos(clamp(dot(ray, daylight.xyz), -1.0, 1.0));
        float opening = smoothstep(0.19, 0.96, phase) * 3.40;
        float tornEdge = (noise(ray * 9.0 + wind) - 0.5) * 0.18;
        float edge = angularDistance - opening + tornEdge;
        veil = smoothstep(-0.10, 0.10, edge);
        float ignited = smoothstep(0.10, 0.25, phase);
        float rim = exp(-abs(edge) * 15.0) * ignited * (1.0 - smoothstep(0.76, 0.98, phase));
        float core = exp(-angularDistance * angularDistance * 46.0) * ignited;
        color += vec3(0.95, 0.52, 0.17) * rim * 0.40;
        color += vec3(0.73, 0.52, 0.27) * core * (1.0 - smoothstep(0.27, 0.54, phase));
    }
#ifdef TOWER_PORTAL
    float shimmer = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = vec3(clamp(0.72 + shimmer * 3.0, 0.72, 1.0));
    veil = 1.0;
#endif
    fragColor = vec4(color, veil);
}
