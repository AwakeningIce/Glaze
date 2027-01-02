#version 300 es
precision highp float;

uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec4 cameraPosition, centerAndRadius;
uniform vec2 projectionScale; // x: tanHalfH, y: tanHalfV
uniform vec2 lensParams;      // x: lensBlend, y: lensShiftY
uniform mat3 ringRotation;
uniform vec3 ringDims;        // x: ringRadius, y: tube, z: widthMul
uniform vec4 braidParams;     // x: amp, y: twists (k), z: phase, w: unused

layout(location = 0) in vec4 positionAndU;
layout(location = 1) in vec4 normalAndV;

out float vU;
out vec3 vViewPos;
out vec3 vViewNormal;
out float vSide;
out float vDepth;

void main() {
    float ringRadius = ringDims.x;
    float tube = ringDims.y;
    float widthMul = ringDims.z;
    float starRadius = centerAndRadius.w;

    vec3 localP = positionAndU.xyz + normalAndV.xyz * (tube * (widthMul - 1.0));
    if (braidParams.x > 0.0) {
        float ang = positionAndU.w * 6.2831853;
        float w = braidParams.y * ang + braidParams.z;
        localP += (vec3(cos(ang), sin(ang), 0.0) * cos(w) + vec3(0.0, 0.0, 1.0) * sin(w)) * braidParams.x;
    }
    vec3 worldP = centerAndRadius.xyz + ringRotation * (localP * (ringRadius * starRadius));
    vec3 relP = worldP - cameraPosition.xyz;
    vec3 relC = centerAndRadius.xyz - cameraPosition.xyz;

    vec3 camP = vec3(
        dot(relP, cameraRight),
        dot(relP, cameraUp),
        dot(relP, cameraForward)
    );
    vec3 camC = vec3(
        dot(relC, cameraRight),
        dot(relC, cameraUp),
        dot(relC, cameraForward)
    );

    vec3 worldN = ringRotation * normalAndV.xyz;
    vec3 viewPos = vec3(camP.x, camP.y, -camP.z);
    vec3 viewNormal = vec3(
        dot(worldN, cameraRight),
        dot(worldN, cameraUp),
        -dot(worldN, cameraForward)
    );

    float r = max(starRadius * ringRadius, 1e-4);
    vU = positionAndU.w;
    vViewPos = viewPos;
    vViewNormal = viewNormal;
    vSide = (camP.x - camC.x) / r;
    vDepth = -(camP.z - camC.z) / r;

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
