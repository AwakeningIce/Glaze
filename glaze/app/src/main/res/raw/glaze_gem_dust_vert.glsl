#version 300 es
precision highp float;

uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec4 cameraPosition, centerAndRadius;
uniform vec2 projectionScale; // x: tanHalfH, y: tanHalfV
uniform vec2 lensParams;      // x: lensBlend, y: lensShiftY
uniform vec2 viewportSize;    // logical/render viewport px
uniform mat3 ringRotation;
uniform vec3 ringDims;        // x: ringRadius, y: tube, z: widthMul
uniform vec4 colorBAndTime;
uniform vec4 flowParams;

layout(location = 0) in vec4 instancePosSize; // xyz, size
layout(location = 1) in float instancePhase;

out vec2 vPointCoord;
out float vTwinkle;
out float vSide;
out float vDepth;
out float vVis;

float sgRingBlur(float u, float time, float blurPhase, float depth) {
    float sPos = fract(u - time * 0.012 - blurPhase + 0.5) - 0.5;
    float sigma = sPos > 0.0 ? 0.15 : 0.26;
    float sharp = exp(-(sPos * sPos) / (sigma * sigma)) * (1.0 - smoothstep(0.34, 0.5, abs(sPos)));
    float backBlur = (1.0 - smoothstep(-0.6, 0.2, depth)) * 0.45;
    return 1.0 - sharp * (1.0 - backBlur);
}

void main() {
    vec2 corner = vec2((gl_VertexID == 1 || gl_VertexID == 3) ? 1.0 : -1.0, gl_VertexID >= 2 ? 1.0 : -1.0);
    vPointCoord = corner * 0.5 + 0.5;

    vec3 pos = instancePosSize.xyz;
    float aSize = instancePosSize.w;
    float aPhase = instancePhase;
    float time = colorBAndTime.w;
    float blurPhase = flowParams.z;
    float ringRadius = ringDims.x;
    float starRadius = centerAndRadius.w;
    float unit = max(starRadius * ringRadius, 1e-4);

    float a0 = (abs(pos.x) + abs(pos.y) < 1e-6) ? 0.0 : atan(pos.y, pos.x);
    float r0 = length(pos.xy);
    float a = a0 + time * (0.05 + 0.07 * aPhase);
    float uCoord = fract(a / 6.2832);

    vec3 relC = centerAndRadius.xyz - cameraPosition.xyz;
    vec3 camC = vec3(dot(relC, cameraRight), dot(relC, cameraUp), dot(relC, cameraForward));

    vec3 onRing = vec3(cos(a), sin(a), 0.0);
    vec3 rel0 = (centerAndRadius.xyz + ringRotation * (onRing * unit)) - cameraPosition.xyz;
    float cam0Z = dot(rel0, cameraForward);
    float depth0 = -(cam0Z - camC.z) / unit;

    float blur = sgRingBlur(uCoord, time, blurPhase, depth0);
    float spread = mix(0.45, 1.5, blur);
    vec3 p = vec3(cos(a) * (1.0 + (r0 - 1.0) * spread), sin(a) * (1.0 + (r0 - 1.0) * spread), pos.z * spread);
    vec3 relP = (centerAndRadius.xyz + ringRotation * (p * unit)) - cameraPosition.xyz;
    vec3 camP = vec3(dot(relP, cameraRight), dot(relP, cameraUp), dot(relP, cameraForward));

    float sizePx = aSize * unit * (0.5 * viewportSize.y) / max(camP.z * projectionScale.y, 1e-3);
    float vis = mix(0.15, 1.0, smoothstep(0.15, 0.55, blur)) * mix(1.0, 0.55, smoothstep(0.85, 1.0, blur));
    vis *= min(1.0, sizePx * sizePx);

    vSide = (camP.x - camC.x) / unit;
    vDepth = -(camP.z - camC.z) / unit;
    float tw = 0.5 + 0.5 * sin(time * (1.3 + aPhase * 2.1) + aPhase * 37.0);
    vTwinkle = tw * tw * tw;
    vVis = vis;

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
