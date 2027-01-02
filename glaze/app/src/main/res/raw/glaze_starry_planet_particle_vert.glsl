#version 300 es
precision highp float;

layout(location=0) in vec4 directionAndRadius;
layout(location=1) in vec4 particleAppearance;

uniform vec3 cameraForward, cameraRight, cameraUp;
uniform vec4 worldRotation;
uniform vec2 projectionScale, viewport;
uniform float lensBlend, mirror, flipForReadback;

out vec2 local, ndc;
flat out vec4 appearance;

const vec2 corners[4] = vec2[4](vec2(-1.0, -1.0), vec2(1.0, -1.0), vec2(-1.0, 1.0), vec2(1.0, 1.0));

vec3 rotateDirection(vec3 p) {
    return p + 2.0 * cross(worldRotation.xyz, cross(worldRotation.xyz, p) + worldRotation.w * p);
}

void main() {
    vec3 d = rotateDirection(normalize(directionAndRadius.xyz));
    vec3 cam = vec3(dot(d, cameraRight), dot(d, cameraUp), dot(d, cameraForward));
    appearance = particleAppearance;
    float kind = particleAppearance.z;
    float extent = kind > 6.5 ? 5.5 : 1.6;
    local = corners[gl_VertexID] * extent;
    ndc = vec2(2.0);
    gl_Position = vec4(2.0, 2.0, 1.0, 1.0);

    float len = length(cam);
    float denom = cam.z + lensBlend * len;
    float minDepth = 0.001 * (1.0 - lensBlend) - 0.35 * lensBlend;
    if (cam.z <= minDepth || denom <= 0.001 * (1.0 + lensBlend) || appearance.x <= 0.001) return;

    float lensScale = (1.0 + lensBlend) / denom;
    vec2 center = cam.xy * lensScale / projectionScale;
    float radius = max(directionAndRadius.w * viewport.y / projectionScale.y, 0.45);
    float angle = appearance.y * mirror;
    float c = cos(angle);
    float s = sin(angle);
    vec2 oriented = mat2(c, s, -s, c) * local;
    ndc = center + oriented * radius * 2.0 / viewport;
    gl_Position = vec4(ndc.x, ndc.y * flipForReadback, 0.0, 1.0);
}
