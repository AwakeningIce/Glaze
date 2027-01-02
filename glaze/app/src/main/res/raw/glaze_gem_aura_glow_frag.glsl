#version 300 es
precision highp float;
precision highp sampler2D;

uniform sampler2D field;
uniform vec4 colorA;     // rgb: rimA
uniform vec4 colorB;     // rgb: rimB
uniform vec4 auraParams; // x: strength (aura * opacity), y: time, z: viewportH, w: stroke (0..1)

in vec2 vQ;
in float vSide;

out vec4 fragColor;

const float kSGOutlineP = 0.54;
const float kSGValleyR = 0.3917;
const float kSGAuraFieldHalf = 1.4;
const float kSGAuraFieldMax = 0.5;

vec3 sgSanitize(vec3 c) {
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return clamp(c, vec3(0.0), vec3(64.0));
}

float sgRimStroke(vec2 q, float time) {
    float th = (abs(q.x) + abs(q.y) < 1e-6) ? 0.0 : atan(q.y, q.x);
    float k = floor(th / 1.5707963 + 0.5);
    float phi = th - k * 1.5707963;
    vec2 cs = max(abs(vec2(cos(th), sin(th))), vec2(1e-4));
    float rc = pow(pow(cs.x, kSGOutlineP) + pow(cs.y, kSGOutlineP), -1.0 / kSGOutlineP);
    float s = clamp((1.0 - rc) / (1.0 - kSGValleyR), 0.0, 1.0);
    float P = 2.0 * k + (phi >= 0.0 ? 1.0 : -1.0) * s;
    float a = P * 0.7853982 - time * 0.1;
    float w = 0.5 + 0.5 * (0.6 * sin(a * 3.0 + 0.9) + 0.4 * sin(a * 5.0 + 2.6));
    return smoothstep(0.2, 0.82, w);
}

void main() {
    vec2 uv = vQ / (kSGAuraFieldHalf * 2.0) + 0.5;
    float outside = texture(field, uv).r * kSGAuraFieldMax;
    float v = mix(0.5, sgRimStroke(vQ, auraParams.y), auraParams.w);
    float g = exp(-outside / (0.004 + 0.018 * v)) * (0.1 + 1.05 * v)
            + exp(-outside / (0.018 + 0.05 * v)) * (0.02 + 0.38 * v);
    g *= (1.0 - smoothstep(kSGAuraFieldMax * 0.6, kSGAuraFieldMax, outside))
       * (1.0 - smoothstep(kSGAuraFieldHalf - 0.2, kSGAuraFieldHalf, length(vQ)));
    vec3 col = mix(colorA.rgb, colorB.rgb, smoothstep(-0.05, 0.05, vSide));
    fragColor = vec4(sgSanitize(col * g * auraParams.x), 0.0);
}
