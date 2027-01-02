#version 300 es
precision highp float;

uniform vec4 colorAAndIntensity; // rgb: colorA, w: intensity
uniform vec4 colorBAndTime;      // rgb: colorB, w: time
uniform vec4 flowParams;         // x: flow, y: phase, z: blurPhase, w: energy
uniform vec4 profileParams;      // x: profileSharp, y: profileBlur, z: sharpMul, w: blurMul
uniform vec4 miscParams;         // x: fadeMin, y: depthMix, z: depthPass (-1 back, 0 both, 1 front), w: viewportH

in float vU;
in vec3 vViewPos;
in vec3 vViewNormal;
in float vSide;
in float vDepth;

out vec4 fragColor;

float sgPow(float x, float y) { return x <= 1e-6 ? 0.0 : pow(x, y); }

vec3 sgSanitize(vec3 c) {
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return clamp(c, vec3(0.0), vec3(64.0));
}

float sgRingBlur(float u, float time, float blurPhase, float depth) {
    float sPos = fract(u - time * 0.012 - blurPhase + 0.5) - 0.5;
    float sigma = sPos > 0.0 ? 0.15 : 0.26;
    float sharp = exp(-(sPos * sPos) / (sigma * sigma)) * (1.0 - smoothstep(0.34, 0.5, abs(sPos)));
    float backBlur = (1.0 - smoothstep(-0.6, 0.2, depth)) * 0.45;
    return 1.0 - sharp * (1.0 - backBlur);
}

void main() {
    float depthPass = miscParams.z;
    if (depthPass < -0.5 && vDepth > 0.0) discard;
    if (depthPass > 0.5 && vDepth <= 0.0) discard;

    vec3 V = normalize(-vViewPos);
    float time = colorBAndTime.w;
    float flow = flowParams.x;
    float phase = flowParams.y;
    float blurPhase = flowParams.z;
    float energy = flowParams.w;

    float blur = sgRingBlur(vU, time, blurPhase, vDepth);
    float facing = abs(dot(normalize(vViewNormal), V));
    float prof = sgPow(facing, mix(profileParams.x, profileParams.y, blur));

    float s1 = sin((vU * 3.0 - time * flow + phase) * 6.2832);
    float s2 = sin((vU * 7.0 - time * flow * 1.7 + phase * 2.3) * 6.2832);
    float streak = 0.6 + 0.28 * s1 + 0.12 * s2;
    float back = mix(0.5, 1.0, smoothstep(-0.45, 0.45, vDepth));

    float depthMix = miscParams.y;
    float k = mix(vSide, vSide * 0.45 - vDepth * 1.1, depthMix);
    vec3 col = mix(colorAAndIntensity.rgb, colorBAndTime.rgb, smoothstep(-0.85, 0.85, k));

    float x1 = fract(vU - time * flow * 0.22 + phase * 0.37);
    float x2 = fract(vU + 0.5 - time * flow * 0.22 + phase * 0.37);
    float h1 = sgPow(x1, 8.0) * (1.0 - smoothstep(0.95, 1.0, x1));
    float h2 = sgPow(x2, 8.0) * (1.0 - smoothstep(0.95, 1.0, x2)) * 0.65;
    float head = (h1 + h2) * energy * mix(1.0, 0.35, blur);
    col = mix(col, vec3(1.0, 0.94, 0.88), clamp(head * 0.55, 0.0, 0.6));

    float fadeMin = miscParams.x;
    float focus = mix(profileParams.z, profileParams.w, blur) * mix(1.0, fadeMin, smoothstep(0.3, 1.0, blur));
    vec3 outRGB = sgSanitize(col * prof * colorAAndIntensity.w * streak * back * focus * (1.0 + head * 2.2));
    fragColor = vec4(outRGB, 0.0);
}
