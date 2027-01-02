#version 300 es
precision highp float;

uniform vec3 colA;
uniform vec4 satParams; // x: quadSizeWorld, y: time, z: intensity, w: depthPass

in vec2 vPointCoord;
in vec2 vClip;
in float vFadeEdge;
in float vTwinkle;
in float vDepth;

out vec4 fragColor;

vec3 sgSanitize(vec3 c) {
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return clamp(c, vec3(0.0), vec3(64.0));
}

void main() {
    float depthPass = satParams.w;
    if (depthPass < -0.5 && vDepth > 0.0) discard;
    if (depthPass > 0.5 && vDepth <= 0.0) discard;

    vec2 p = (vPointCoord - 0.5) * 2.0;
    vec2 a = abs(p) / 0.45;
    float star = 1.0 - smoothstep(0.75, 1.0, sqrt(a.x) + sqrt(a.y));
    float r2 = dot(p, p);
    float core = exp(-r2 * 60.0);
    float halo = exp(-r2 * 6.0) * 0.22 * (1.0 - smoothstep(0.7, 1.0, sqrt(r2)));
    float edge = max(abs(vClip.x), abs(vClip.y));
    float inside = mix(1.0, 1.0 - smoothstep(0.88, 1.0, edge), vFadeEdge);
    vec3 col = mix(colA, vec3(1.0), core * 0.6);
    fragColor = vec4(sgSanitize(col * (star * 0.95 + core * 1.6 + halo) * vTwinkle * satParams.z * inside), 0.0);
}
