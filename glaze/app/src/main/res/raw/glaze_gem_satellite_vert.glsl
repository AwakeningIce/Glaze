#version 300 es
precision highp float;

uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec4 cameraPosition, centerAndRadius;
uniform vec2 projectionScale; // x: tanHalfH, y: tanHalfV
uniform vec2 lensParams;      // x: lensBlend, y: lensShiftY
uniform vec2 viewportSize;
uniform mat3 ringRotation;
uniform vec3 ringDims;        // x: ringRadius, y: tube, z: widthMul
uniform vec4 satPositions[3]; // xyz in unit ring space, w = phase
uniform vec4 satParams;       // x: quadSizeWorld (relative to ring unit), y: time, z: intensity, w: depthPass

out vec2 vPointCoord;
out vec2 vClip;
out float vFadeEdge;
out float vTwinkle;
out float vDepth;

void main() {
    vec2 corner = vec2((gl_VertexID == 1 || gl_VertexID == 3) ? 1.0 : -1.0, gl_VertexID >= 2 ? 1.0 : -1.0);
    vPointCoord = corner * 0.5 + 0.5;

    vec4 sat = satPositions[gl_InstanceID];
    float phase = sat.w;
    float time = satParams.y;
    float ringRadius = ringDims.x;
    float unit = max(centerAndRadius.w * ringRadius, 1e-4);

    vec3 relC = centerAndRadius.xyz - cameraPosition.xyz;
    vec3 camC = vec3(dot(relC, cameraRight), dot(relC, cameraUp), dot(relC, cameraForward));
    vec3 relP = (centerAndRadius.xyz + ringRotation * (sat.xyz * unit)) - cameraPosition.xyz;
    vec3 camP = vec3(dot(relP, cameraRight), dot(relP, cameraUp), dot(relP, cameraForward));

    float sizePx = satParams.x * unit * (0.5 * viewportSize.y) / max(camP.z * projectionScale.y, 1e-3);
    vTwinkle = 0.85 + 0.15 * sin(time * (1.7 + phase) + phase * 20.0);
    vDepth = -(camP.z - camC.z) / unit;

    float cameraDistance = length(relP);
    float blend = lensParams.x;
    float w = (camP.z + blend * cameraDistance) / (1.0 + blend);
    if (w <= 0.001) {
        vClip = vec2(2.0);
        vFadeEdge = ringDims.y;
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }
    vec4 proj = vec4(
        camP.x / projectionScale.x,
        camP.y / projectionScale.y + lensParams.y * w,
        0.5 * w,
        w
    );
    float quadPx = max(2.0, sizePx);
    proj.xy += corner * (quadPx / viewportSize) * w;
    vClip = proj.xy / max(proj.w, 1e-4);
    vFadeEdge = ringDims.y;
    gl_Position = proj;
}
