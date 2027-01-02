#version 300 es
precision highp float;

uniform vec4 colAAndIntensity; // rgb: warm white #fff6e6, w: strength * opacity
uniform vec4 colBAndTime;      // rgb: flare color, w: time
uniform vec4 flareGeom;        // x: halfExtent, y: rays, z: len, w: diagLen
uniform float spinC;

in vec2 vQ;

out vec4 fragColor;

vec3 sgSanitize(vec3 c) {
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return clamp(c, vec3(0.0), vec3(64.0));
}

float sgStreak(vec2 q, vec2 dir, float L) {
    float along = abs(dot(q, dir));
    float across = abs(q.x * dir.y - q.y * dir.x);
    float k = clamp(along / max(L, 1e-4), 0.0, 1.0);
    float w = 0.006 + 0.022 * (1.0 - k);
    return exp(-across * across / (w * w)) * pow(max(1.0 - k, 0.0), 2.2);
}

float sgRay(vec2 q, vec2 dir, float L) {
    vec2 d = vec2(dir.x * spinC, dir.y);
    float k = length(d);
    return k < 1e-3 ? 0.0 : sgStreak(q, d / k, L * k);
}

void main() {
    vec2 q = vQ;
    float r2 = dot(q, q);
    float len = flareGeom.z;
    float diagLen = flareGeom.w;
    float s = sgRay(q, vec2(1.0, 0.0), len) + sgRay(q, vec2(0.0, 1.0), len);
    if (flareGeom.y > 4.5) {
        s += 0.7 * (sgRay(q, vec2(0.7071, 0.7071), diagLen) + sgRay(q, vec2(0.7071, -0.7071), diagLen));
    }
    float time = colBAndTime.w;
    float breathe = 0.9 + 0.1 * sin(time * 1.2);
    float core = exp(-r2 / 0.005) * 1.3 + exp(-r2 / 0.04) * 0.2;
    vec3 col = mix(colBAndTime.rgb, colAAndIntensity.rgb, exp(-r2 / 0.03));
    col = mix(col, vec3(1.0, 0.98, 0.94), exp(-r2 / 0.004) * 0.7);
    float fadeEdge = 1.0 - smoothstep(flareGeom.x * 0.8, flareGeom.x, max(abs(q.x), abs(q.y)));
    fragColor = vec4(sgSanitize(col * (core + s * 0.9) * breathe * colAAndIntensity.w * fadeEdge), 0.0);
}
