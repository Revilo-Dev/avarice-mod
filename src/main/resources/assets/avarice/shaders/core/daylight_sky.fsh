#version 330
#extension GL_ARB_separate_shader_objects : require
layout(location = 0) in vec3 worldRay;
layout(location = 1) flat in float mistTime;
layout(location = 2) flat in vec4 daylight;
layout(location = 0) out vec4 fragColor;
void main() {
    vec3 ray = normalize(worldRay);
    float height = clamp(ray.y * 0.7 + 0.3, 0.0, 1.0);
    vec3 sky = mix(vec3(0.83, 0.91, 1.0), vec3(0.16, 0.43, 0.87), height);
    float sun = pow(max(dot(ray, normalize(daylight.xyz)), 0.0), 420.0);
    sky += vec3(1.0, 0.85, 0.56) * sun;
    fragColor = vec4(sky, 1.0);
}
