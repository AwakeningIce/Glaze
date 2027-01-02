#version 300 es
precision highp float;

uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec4 cameraPosition, centerAndRadius;
uniform vec2 projectionScale; // x: tanHalfH, y: tanHalfV
uniform vec2 lensParams;      // x: lensBlend, y: lensShiftY
uniform mat3 orientation;

out vec2 vQ;
out float vSide;

const float kSGAuraFieldHalf = 1.4;

void main() {
    vec2 corner = vec2((gl_VertexID == 1 || gl_VertexID == 3) ? 1.0 : -1.0, gl_VertexID >= 2 ? 1.0 : -1.0);
    vec2 q = corner * kSGAuraFieldHalf;
    float starRadius = centerAndRadius.w;
    vec3 worldP = centerAndRadius.xyz + orientation * (vec3(q, 0.0) * starRadius);
    vec3 relP = worldP - cameraPosition.xyz;
    vec3 relC = centerAndRadius.xyz - cameraPosition.xyz;
    vec3 camP = vec3(dot(relP, cameraRight), dot(relP, cameraUp), dot(relP, cameraForward));
    float camCX = dot(relC, cameraRight);

    vQ = q;
    vSide = (camP.x - camCX) / max(starRadius, 1e-4);

    float cameraDistance = length(relP);
    float blend = lensParams.x;
    float w = (camP.z + blend * cameraDistance) / (1.0 + blend);
    gl_Position = vec4(
        camP.x / projectionScale.x,
        camP.y / projectionScale.y + lensParams.y * w,
        0.5 * w,
        w
    );
}
