#version 300 es
// Five bilinear samples per destination pixel, in linear HDR before grading.
precision highp float;
precision highp sampler2D;
in vec2 vUV;
out vec4 fragColor;
uniform sampler2D sourceTexture;
uniform vec2 texel;
uniform vec4 bloom;
uniform int extractHighlights;
vec3 sampleColor(vec2 p) {
    vec3 c = texture(sourceTexture, p).rgb;
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    c = clamp(c, vec3(0.0), vec3(16.0));
    if (extractHighlights == 1) c *= smoothstep(bloom.y, bloom.y + max(bloom.z, .0001), dot(c, vec3(.2126,.7152,.0722)));
    return c;
}
void main() {
    // The first reduction spans four source texels. Sample the four 2x2 quadrants
    // at their centers to retain isolated stars between output pixel centers.
    vec2 delta = texel * (extractHighlights == 1 ? 0.5 : 1.0);
    vec3 center = sampleColor(vUV);
    vec3 diagonals = sampleColor(vUV - delta) + sampleColor(vUV + delta)
        + sampleColor(vUV + vec2(delta.x, -delta.y)) + sampleColor(vUV + vec2(-delta.x, delta.y));
    fragColor = vec4((center + diagonals) * 0.2, 1.0);
}
