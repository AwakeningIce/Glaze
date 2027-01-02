#version 300 es
precision highp float;

uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec4 cameraPosition, centerAndRadius;
uniform vec2 projectionScale; // x: tanHalfH, y: tanHalfV
uniform vec2 lensParams;      // x: lensBlend, y: lensShiftY
uniform vec2 viewportSize;
uniform mat3 orientation;
uniform vec4 auraParams;      // x: strength, y: time, z: viewportH

layout(location = 0) in vec4 instancePosSize; // xyz, size
layout(location = 1) in float instancePhase;

out vec2 vPointCoord;
out float vTwinkle;
out float vSide;

void main() {
    vec2 corner = vec2((gl_VertexID == 1 || gl_VertexID == 3) ? 1.0 : -1.0, gl_VertexID >= 2 ? 1.0 : -1.0);
    vPointCoord = corner * 0.5 + 0.5;

    vec3 pos = instancePosSize.xyz;
    float aSize = instancePosSize.w;
    float aPhase = instancePhase;
    float starRadius = max(centerAndRadius.w, 1e-4);
    float time = auraParams.y;

    vec3 relP = (centerAndRadius.xyz + orientation * (pos * starRadius)) - cameraPosition.xyz;
    vec3 relC = centerAndRadius.xyz - cameraPosition.xyz;
    vec3 camP = vec3(dot(relP, cameraRight), dot(relP, cameraUp), dot(relP, cameraForward));
    float camCX = dot(relC, cameraRight);

    float s = max(sin(time * (0.7 + aPhase * 1.3) + aPhase * 41.0), 0.0);
    float s2 = s * s;
    vSide = (camP.x - camCX) / starRadius;
    vTwinkle = s2 * s2 * s2;

    float sizePx = aSize * starRadius * (0.5 * viewportSize.y) / max(camP.z * projectionScale.y, 1e-3);
    float cameraDistance = length(relP);
    float blend = lensParams.x;
    float w = (camP.z + blend * cameraDistance) / (1.0 + blend);
    if (w <= 0.001) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }
    vec4 proj = vec4(
        camP.x / projectionScale.x,
        camP.y / projectionScale.y + lensParams.y * w,
        0.5 * w,
        w
    );
    float quadPx = max(1.0, sizePx);
    proj.xy += corner * (quadPx / viewportSize) * w;
    gl_Position = proj;
}
