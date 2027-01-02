#version 300 es
precision highp float;
precision highp sampler2D;
uniform sampler2D artwork;
uniform float opacity, animationTime, haloPixelScale, haloMipBias, flowSpeed;
uniform bool lightAppearance;
uniform vec3 colorBlue, colorViolet;
uniform vec4 strength; // brightness, halo glow, inner glow, flicker depth
uniform vec3 legendCenter, legendWest, legendSouth;
uniform vec4 legendTransform;
uniform bool legendReflected;
uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec2 projectionScale;
uniform float lensBlend;
in vec2 ndc;
vec3 viewDirection() {
    vec2 point = ndc * projectionScale;
    float r2 = dot(point, point);
    float a = 1.0 + lensBlend;
    float z = (-r2 * lensBlend + a * sqrt(a * a + r2 * (1.0 - lensBlend * lensBlend))) / (r2 + a * a);
    vec2 xy = point * (lensBlend + z) / a;
    return cameraForward * z + cameraRight * xy.x + cameraUp * xy.y;
}
out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x),
        mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

void main() {
    vec3 ray = viewDirection();
    float nd = dot(ray, legendCenter);
    bool front = nd > 0.0;
    float denominator = max(1.0 + nd, 0.00001);
    vec3 tangent = (ray - legendCenter * nd) / denominator;
    vec2 point = vec2(dot(tangent, legendWest), dot(tangent, legendSouth)) - legendTransform.zw;
    vec2 scale = legendTransform.xy;
    vec2 artworkUV = vec2(dot(point, scale), point.y * scale.x - point.x * scale.y) / max(dot(scale, scale), 0.000001);
    if (legendReflected) artworkUV.x = 1.0 - artworkUV.x;
    // Derivatives must come before any discard in GLSL ES 3.00.
    vec2 du = dFdx(artworkUV) * haloPixelScale;
    vec2 dv = dFdy(artworkUV) * haloPixelScale;
    if (!front || any(lessThan(artworkUV, vec2(0.0))) || any(greaterThan(artworkUV, vec2(1.0)))) discard;

    float line = texture(artwork, artworkUV).a;
    // Match iOS ConstellationLegendShaders.metal: two rings of 8 taps with mip bias.
    float halo = 0.0;
    for (int index = 0; index < 8; ++index) {
        float angle = float(index) * 0.7854 + 0.3927;
        vec2 offset = du * cos(angle) + dv * sin(angle);
        halo += texture(artwork, artworkUV + offset * 2.0, 1.0 + haloMipBias).a * 0.65;
        halo += texture(artwork, artworkUV + offset * 5.0, 1.5 + haloMipBias).a * 0.35;
    }
    halo /= 8.0;
    if (line + halo < 0.002) discard;

    float band = dot(artworkUV, vec2(0.75, 0.55)) * 5.0 + noise(artworkUV * 2.2) * 2.4
        - animationTime * flowSpeed;
    vec3 tint = mix(colorBlue, colorViolet, 0.5 + 0.5 * sin(band));
    float phase = noise(artworkUV * 3.2) * 6.2832 * 2.0;
    float wave = 0.5 + 0.5 * sin(animationTime * 1.25 + phase);
    float fine = noise(artworkUV * 11.0 + vec2(0.0, animationTime * 0.35));
    float flicker = 1.0 - strength.w * (0.75 * wave + 0.25 * fine);
    float core = smoothstep(0.35, 0.95, line) * strength.z;
    vec3 lineColor = mix(tint, vec3(1.0), clamp(core, 0.0, 0.85)) * (1.0 + core * 0.6);
    float clearance = ray.y - .004;
    float waterMask = smoothstep(0.0, max(fwidth(clearance) * 1.5, .0025), clearance);
    vec3 color = (lineColor * line * strength.x + tint * halo * strength.y * 1.6) * flicker * opacity * waterMask;
    fragColor = vec4(color, 0.0);
}
