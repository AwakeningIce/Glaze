#version 300 es
precision highp float;
precision highp sampler2D;
in vec2 vUV;
out vec4 fragColor;
uniform sampler2D scene, bloomTexture;
uniform mediump vec4 bloom;
uniform vec3 gradeRed, gradeGreen, gradeBlue;
uniform mediump float gradingStrength;
uniform bool flipForReadback;
uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec2 projectionScale;
uniform vec4 solarDisc, solarSkySun, solarSkyBlend, solarSea;

float twilightSector(vec3 ray, vec3 axis) {
    float horizontal = dot(ray.xz, ray.xz);
    float cosine = dot(ray.xz, axis.xz) * inversesqrt(max(horizontal * dot(axis.xz, axis.xz), 1e-10));
    float weight = smoothstep(0.5, 0.965925826, cosine);
    return weight * smoothstep(0.0, 0.94, horizontal);
}

float localDaylight(vec3 ray) {
    return mix(solarSea.z, solarSkyBlend.z, 1.0 - twilightSector(ray, solarSkySun.xyz));
}

// Natural cubic through the supplied display-RGB control points:
// (0, 0), (91, 72), (160, 147), (255, 255), applied in sRGB.
float skyCurve(float value) {
    if (value >= 1.0) return value;
    if (value < 91.0 / 255.0) {
        return value * (0.7062354214 + value * value * 0.6672374559);
    }
    if (value < 160.0 / 255.0) {
        float x = value - 91.0 / 255.0;
        return 72.0 / 255.0 + x * (0.9611555308 + x * (0.7143365704 - x * 0.9217690659));
    }
    float x = value - 160.0 / 255.0;
    return 147.0 / 255.0 + x * (1.1452674316 + x * (-0.0339230243 + x * 0.0303521796));
}

// Chebyshev-Lobatto interpolation of 1.055*t^(5/3)-.055 in t = linear^(1/4).
// On [.0031308, 1] the transfer error is below .00007. Keep the exact linear toe.
vec3 displaySrgb(vec3 linear) {
    vec3 c = clamp(linear, 0.0, 1.0);
    vec3 t = sqrt(sqrt(c));
    vec3 encoded = (((0.078856286 * t - 0.331755193) * t + 1.121852795) * t
                   + 0.195458522) * t - 0.064412410;
    return mix(encoded, c * 12.92, lessThanEqual(c, vec3(.0031308)));
}

void main() {
    // Window surfaces use GL's native orientation; only CPU bitmap rows need the final flip.
    vec2 uv = vec2(vUV.x, flipForReadback ? 1.0 - vUV.y : vUV.y);
    mediump vec3 b = texture(bloomTexture, uv).rgb;
    vec3 rawScene = texture(scene,uv).rgb;
    if (any(isnan(rawScene)) || any(isinf(rawScene))) rawScene = vec3(0.0);
    vec3 rawBloom = b * bloom.x;
    if (any(isnan(rawBloom)) || any(isinf(rawBloom))) rawBloom = vec3(0.0);
    vec3 c = max(rawScene + rawBloom,0.0);
    if (any(isnan(c)) || any(isinf(c))) c = vec3(0.0);
    float effectiveGrading = gradingStrength;
    if (solarDisc.w > 0.0 && solarSkyBlend.z != solarSea.z) {
        vec2 p = (uv * 2.0 - 1.0) * projectionScale;
        vec3 ray = normalize(cameraForward + cameraRight * p.x + cameraUp * p.y);
        effectiveGrading = clamp(localDaylight(ray), 0.0, 1.0);
    }
    if (effectiveGrading > 0.0) {
        // Preserve HDR highlights and cancellation between signed grade coefficients.
        if (max(c.r, max(c.g, c.b)) > 4.0) {
            vec3 graded = max(vec3(dot(gradeRed,c), dot(gradeGreen,c), dot(gradeBlue,c)), 0.0);
            c = mix(c, graded, effectiveGrading);
        } else {
            mediump vec3 shaded = c;
            mediump vec3 red = gradeRed, green = gradeGreen, blue = gradeBlue;
            mediump vec3 graded = max(vec3(dot(red,shaded), dot(green,shaded), dot(blue,shaded)), 0.0);
            c = mix(shaded, graded, effectiveGrading);
        }
    }
    if (any(isnan(c)) || any(isinf(c))) c = vec3(0.0);
    c = displaySrgb(c);
    if (effectiveGrading > 0.0) {
        c = mix(c, vec3(skyCurve(c.r), skyCurve(c.g), skyCurve(c.b)), effectiveGrading);
    }
    fragColor = vec4(c,1);
}
