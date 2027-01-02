#version 300 es
precision highp float;

uniform vec3 colA;
uniform vec3 colB;
uniform vec4 howlParams; // x: intensity, y: since, z: isAtlasPass, w: unused

in vec2 vQ;

out vec4 fragColor;

vec3 sgSanitize(vec3 c) {
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return clamp(c, vec3(0.0), vec3(64.0));
}

float sgDash(vec2 q, vec2 d, float head, float len, float w0, float px, out float tail) {
    float a = dot(q, d);
    float perp = abs(q.x * d.y - q.y * d.x);
    float u = (head - a) / max(len, 1e-4);
    tail = clamp(u, 0.0, 1.0);
    float front = u * len / 0.02;
    float along = u < 0.0 ? exp(-front * front) : pow(max(1.0 - u, 0.0), 1.4);
    float w = max(w0 * (1.0 - 0.55 * tail), px * 0.8);
    return along * (exp(-perp * perp / (w * w)) + exp(-perp * perp / (w * w * 10.0)) * 0.22);
}

void main() {
    vec2 q = vQ;
    float px = max(fwidth(length(q)), 1e-4);
    float since = howlParams.y;
    vec3 acc = vec3(0.0);

    for (int k = 0; k < 3; k++) {
        float fk = float(k);
        float s = since - fk * 0.17;
        if (s <= 0.0) continue;
        float head = 0.97 + 1.2 * (1.0 - exp(-s * 1.9));
        float len = mix(0.42, 0.15, fk * 0.5) * (0.65 + 0.45 * (1.0 - exp(-s * 3.0)));
        float a = smoothstep(0.0, 0.05, s) * exp(-s * 1.5) * (1.0 - smoothstep(1.7, 2.1, head)) * (1.0 - 0.18 * fk);
        for (int j = 0; j < 4; j++) {
            float ang = float(j) * 1.5707963;
            vec2 d = vec2(cos(ang), sin(ang));
            float tail;
            float v = sgDash(q, d, head, len, 0.022, px, tail);
            vec3 c = mix(mix(vec3(1.0), colA, smoothstep(0.0, 0.6, tail)), colB, smoothstep(1.3, 2.2, head) * 0.5);
            acc += c * v * a;
        }
    }

    float head0 = 0.97 + 1.2 * (1.0 - exp(-since * 1.9));
    float railA = 0.2 * smoothstep(0.0, 0.08, since) * exp(-since * 1.1);
    for (int j = 0; j < 4; j++) {
        float ang = float(j) * 1.5707963;
        vec2 d = vec2(cos(ang), sin(ang));
        float a = dot(q, d);
        float perp = abs(q.x * d.y - q.y * d.x);
        float w = max(0.006, px * 0.7);
        float on = smoothstep(0.9, 1.0, a) * (1.0 - smoothstep(head0 - 0.3, head0, a));
        float taper = 1.0 - smoothstep(1.0, 2.1, a);
        acc += colA * on * taper * railA * exp(-perp * perp / (w * w));
    }

    float tipFlash = exp(-since * 5.0) * smoothstep(0.0, 0.03, since);
    for (int j = 0; j < 4; j++) {
        float ang = float(j) * 1.5707963;
        vec2 tp = vec2(cos(ang), sin(ang)) * 0.97;
        float d2 = dot(q - tp, q - tp);
        acc += mix(vec3(1.0), colA, 0.4) * tipFlash * (exp(-d2 / 0.0025) * 0.9 + exp(-d2 / 0.02) * 0.15);
    }

    float tileFade = howlParams.z > 0.5
        ? (1.0 - smoothstep(1.32, 1.58, max(abs(q.x), abs(q.y))))
        : 1.0;
    fragColor = vec4(sgSanitize(acc * howlParams.x * tileFade), 0.0);
}
