#version 300 es
precision highp float;
in vec3 worldPosition, worldNormal;
in vec2 uv;
out vec4 color;
uniform float lightingLayer;
uniform highp sampler2DArray lightingChart;
uniform bool isGem;
uniform int highlightMode;
uniform float highlightLimit;
uniform sampler2D facetTexture, normalTexture;
const float PI = 3.14159265359;

vec3 linear(vec3 srgb) {
    return mix(srgb / 12.92, pow((srgb + .055) / 1.055, vec3(2.4)), step(vec3(.04045), srgb));
}

vec3 facetNormal(vec3 normal) {
    vec3 q1 = dFdx(worldPosition), q2 = dFdy(worldPosition);
    vec2 t1 = dFdx(uv), t2 = dFdy(uv);
    vec3 tangent = normalize(q1*t2.y - q2*t1.y);
    vec3 bitangent = normalize(-q1*t2.x + q2*t1.x);
    vec3 sampled = texture(normalTexture, uv).rgb * 2. - 1.;
    sampled.xy *= .55;
    return normalize(mat3(tangent, bitangent, normal) * normalize(sampled));
}

void main() {
    vec3 n = normalize(worldNormal);
    if (!gl_FrontFacing) n = -n;
    if (isGem) n = facetNormal(n);
    vec2 coord = vec2(atan(n.x, n.z) / (2. * PI), asin(clamp(n.y, -1., 1.)) / PI) + .5;
    vec4 sampleColor = texture(lightingChart, vec3(coord, lightingLayer));
    // Snapshot RGB is the sRGB encoding of associated linear radiance.
    vec3 radiance = linear(sampleColor.rgb);
    if (isGem) {
        vec3 gray = linear(texture(lightingChart, vec3(coord, lightingLayer + 1.)).rgb);
        vec3 albedo = linear(texture(facetTexture, uv).rgb);
        radiance += max(gray - radiance, vec3(0.)) * albedo / linear(vec3(.5));
    }
    float limit = sampleColor.a * highlightLimit;
    if (highlightMode == 1) radiance = min(radiance, vec3(limit));
    if (highlightMode == 2) radiance -= max(min(min(radiance.r, radiance.g), radiance.b) - limit, 0.);
    color = vec4(radiance / max(sampleColor.a, .001), sampleColor.a);
}
