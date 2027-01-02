#version 300 es
precision highp float;

uniform vec4 colorA;     // rgb: rimA
uniform vec4 colorB;     // rgb: rimB
uniform vec4 auraParams; // x: strength

in vec2 vPointCoord;
in float vTwinkle;
in float vSide;

out vec4 fragColor;

vec3 sgSanitize(vec3 c) {
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return clamp(c, vec3(0.0), vec3(64.0));
}

void main() {
    vec2 p = (vPointCoord - 0.5) * 2.0;
    float radialWindow = 1.0 - smoothstep(0.75, 1.0, length(p));
    float crossLight = (exp(-abs(p.y) * 22.0) * exp(-abs(p.x) * 2.6)
                     + exp(-abs(p.x) * 22.0) * exp(-abs(p.y) * 2.6)) * radialWindow;
    float core = exp(-dot(p, p) * 30.0);
    vec3 col = mix(colorA.rgb, colorB.rgb, smoothstep(-0.25, 0.25, vSide));
    col = mix(col, vec3(1.0), 0.45);
    fragColor = vec4(sgSanitize(col * (crossLight * 0.8 + core * 1.6) * vTwinkle * auraParams.x), 0.0);
}
