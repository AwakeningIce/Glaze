#version 300 es
precision highp float;

uniform vec4 colorAAndIntensity;
uniform vec4 colorBAndTime;
uniform vec4 miscParams; // z: depthPass (-1 back, 0 both, 1 front)

in vec2 vPointCoord;
in float vTwinkle;
in float vSide;
in float vDepth;
in float vVis;

out vec4 fragColor;

vec3 sgSanitize(vec3 c) {
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return clamp(c, vec3(0.0), vec3(64.0));
}

void main() {
    float depthPass = miscParams.z;
    if (depthPass < -0.5 && vDepth > 0.0) discard;
    if (depthPass > 0.5 && vDepth <= 0.0) discard;

    float d = length(vPointCoord - 0.5);
    float a = 1.0 - smoothstep(0.0, 0.5, d);
    vec3 col = mix(colorAAndIntensity.rgb, colorBAndTime.rgb, smoothstep(-0.85, 0.85, vSide));
    float back = mix(0.45, 1.0, smoothstep(-0.45, 0.45, vDepth));
    fragColor = vec4(sgSanitize(col * a * a * vTwinkle * colorAAndIntensity.w * back * vVis), 0.0);
}
