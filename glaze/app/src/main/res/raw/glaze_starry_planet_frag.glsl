#version 300 es
precision highp float;
precision highp int;
precision highp sampler2D;
uniform vec4 uMaterial[40];
#define uQuad uMaterial[0]
#define uBodyX uMaterial[1]
#define uBodyY uMaterial[2]
#define uBodyZ uMaterial[3]
#define uLight uMaterial[4]
#define uColorR uMaterial[5]
#define uColorG uMaterial[6]
#define uColorB uMaterial[7]
#define uShadowTint uMaterial[8]
#define uShadowLift uMaterial[9]
#define uLimbTint uMaterial[10]
#define uHazeLit uMaterial[11]
#define uHazeDark uMaterial[12]
#define uRimColor uMaterial[13]
#define uHeightWeights uMaterial[14]
#define uGlowColor uMaterial[15]
#define uGlowWeights uMaterial[16]
#define uGlowAndOpal uMaterial[17]
#define uOpalA uMaterial[18]
#define uOpalB uMaterial[19]
#define uHaloColor uMaterial[20]
#define uHalo uMaterial[21]
#define uRingNormal uMaterial[22]
#define uRing uMaterial[23]
#define uRingShadowTint uMaterial[24]
#define uRingAxisX uMaterial[25]
#define uRingAxisZ uMaterial[26]
#define uRingOrbit uMaterial[27]
#define uRingAges uMaterial[28]
#define uRingSeeds uMaterial[29]
#define uCloudColor uMaterial[30]
#define uCloudShade uMaterial[31]
#define uCloud uMaterial[32]
#define uCloudNoise uMaterial[33]
#define uCloudLayer0 uMaterial[34]
#define uCloudLayer1 uMaterial[35]
#define uCloudLayer2 uMaterial[36]
#define uCloudLook0 uMaterial[37]
#define uCloudLook1 uMaterial[38]
#define uCloudLook2 uMaterial[39]

in vec2 vLocal;
in vec2 vNdc;
flat in vec2 vLightOnScreen;
flat in float vRadiusInPixels;
uniform float uTime, uReflected;
uniform vec4 uFrameOutput;
uniform vec4 uHorizonLens; // horizontal, vertical, lensBlend, enableClip
uniform vec2 uHorizonCamY; // signed forward.y, signed up.y
uniform vec4 uWaterCenter; // xyz: presented center * dist (body radii), w: eye height (<=0 disabled)
uniform float uWaterTanR;
uniform vec3 uWaterCamRight, uWaterCamUp, uWaterCamForward;
uniform sampler2D surface, ringBand, cloudMap, cloudNoise, normalMap;
out vec4 fragColor;
const float kPlanetTwoPi = 6.28318530718;

float skyPlanetHorizonFade() {
    if (uHorizonLens.w <= 0.5) {
        return 1.0;
    }
    float px = vNdc.x * uHorizonLens.x;
    float py = vNdc.y * uHorizonLens.y;
    float b = uHorizonLens.z;
    float k = 1.0 + b;
    float q = (px * px + py * py) / (k * k);
    float disc = max(1.0 + q * (1.0 - b * b), 0.0);
    float z = (-q * b + sqrt(disc)) / (1.0 + q);
    float t = (z + b) / k;
    float rayY = uHorizonCamY.x * z + uHorizonCamY.y * (py * t);
    return smoothstep(0.0, 0.004, rayY);
}

// Arrival sea-plane cut (matches iOS skyPlanetWaterlineMask when waterline > 1.0):
// hides the submerged part of a planet touching the ocean in both main and reflection passes.
float skyPlanetWaterlineCut(bool isReflection) {
    if (uWaterCenter.w <= 0.0 || uWaterTanR <= 0.0) {
        return 1.0;
    }
    vec2 plane = vNdc * uHorizonLens.xy;
    float b = uHorizonLens.z;
    float k = 1.0 + b;
    float q = dot(plane, plane) / (k * k);
    float disc = max(1.0 + q * (1.0 - b * b), 0.0);
    float z = (-q * b + sqrt(disc)) / (1.0 + q);
    float t = (z + b) / k;
    vec3 ray = normalize(uWaterCamForward * z + uWaterCamRight * (plane.x * t) + uWaterCamUp * (plane.y * t));
    if (isReflection) {
        ray.y = -ray.y;
    }
    float bDot = dot(ray, uWaterCenter.xyz);
    float sDisc = bDot * bDot - 1.0 / (uWaterTanR * uWaterTanR);
    float hitY = ray.y * (sDisc > 0.0 ? bDot - sqrt(sDisc) : bDot);
    return smoothstep(-0.012, 0.012, hitY + uWaterCenter.w);
}
vec3 skyPlanetToSRGB(vec3 linear) {
    vec3 c = clamp(linear, 0.0, 1.0);
    vec3 encoded = 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055;
    return mix(encoded, c * 12.92, lessThanEqual(c, vec3(0.0031308)));
}

// A premultiplied linear color as a compositor expects it from an sRGB layer: the color
// encoded first, then multiplied by coverage. Encoding the premultiplied color instead
// brightens every translucent pixel (a halo, a fade) far past what it covers.
vec4 skyPlanetOverlayOutput(vec4 premultiplied) {
    if (premultiplied.a <= 0.0) {
        return vec4(0.0);
    }
    return vec4(skyPlanetToSRGB(premultiplied.rgb / premultiplied.a) * premultiplied.a, premultiplied.a);
}

vec3 skyPlanetToLinear(vec3 color) {
    // Clamp first: the color matrix can push a channel of a saturated orange below zero, and
    // the cubic would turn it positive (and the orange pink).
    vec3 c = max(color, 0.0);
    return c * (c * (c * 0.305306 + 0.682171) + 0.012523);
}

// Premultiplied `top` over premultiplied `bottom`.
vec4 skyPlanetOver(vec4 top, vec4 bottom) {
    return top + bottom * (1.0 - top.a);
}

vec3 skyPlanetToObject(vec3 n) {
    return vec3(dot(uBodyX.xyz, n), dot(uBodyY.xyz, n), dot(uBodyZ.xyz, n));
}

vec3 skyPlanetToPlanet(vec3 v) {
    return uBodyX.xyz * v.x + uBodyY.xyz * v.y + uBodyZ.xyz * v.z;
}

// Three.js sphere UVs of an object-space normal: u = 0.25 faces +z, v = 0 is the north pole
// (the image's top row).
vec2 skyPlanetSphereUV(vec3 objectNormal) {
    return vec2(
        fract(atan(objectNormal.z, -objectNormal.x) / kPlanetTwoPi),
        acos(clamp(objectNormal.y, -1.0, 1.0)) / 3.14159265359
    );
}

// Screen gradients of a sphere UV. The u seam jumps from 1 to 0; take each gradient from
// whichever u is continuous there.
void skyPlanetGradients(vec2 uv, out vec2 dx, out vec2 dy) {
    dx = dFdx(uv);
    dy = dFdy(uv);
    float seamU = fract(uv.x + 0.5);
    float seamDX = dFdx(seamU), seamDY = dFdy(seamU);
    dx.x = abs(seamDX) < abs(dx.x) ? seamDX : dx.x;
    dy.x = abs(seamDY) < abs(dy.x) ? seamDY : dy.x;
}

float skyPlanetCoverage(float distance) {
    return clamp((1.0 - distance) / max(fwidth(distance), 0.0001) + 0.5, 0.0, 1.0);
}

// The ring's clumps: three waves around it whose phase drifts with radius.
float skyPlanetClumps(float phi, float t, vec2 seed) {
    return sin(phi * 3.0 + t * 31.0 + seed.x) * 0.5 + sin(phi * 5.0 - t * 53.0 + seed.y) * 0.3
        + sin(phi * 2.0 + t * 17.0 + seed.x + seed.y) * 0.2;
}

void main() {
    float time = uTime;
    bool isReflection = uReflected > 0.5;
    vec2 p = vLocal;
    float r2 = dot(p, p);
    float r = sqrt(r2);
    float fwR = fwidth(r);
    vec3 L = uLight.xyz;
    const vec3 v = vec3(0.0, 0.0, 1.0);

    // Allow a two-derivative margin around each silhouette for neighboring quad lanes.
    float reach = max(uHalo.x, uHalo.w > 0.5 ? uRing.y : 0.0);
    if (r > reach + 2.0 * fwR) {
        fragColor = vec4(0.0);
        return;
    }
    // Halo: a wide faint glow plus a bright band hugging the outline.
    vec4 result = vec4(0.0);
    {
        float t = clamp((uHalo.x - r) * uHalo.y, 0.0, 1.0);
        float t2 = t * t;
        float t8 = t2 * t2; t8 *= t8;
        mediump float alpha = (t2 * t * 0.55 + t8 * t8 * 0.75) * uHaloColor.w;
        vec3 color = mix(uHaloColor.rgb, vec3(1.0), t8 * 0.6);
        result = vec4(skyPlanetToLinear(color) * alpha, alpha);
    }

    // Body. Shaded in every pixel of a block near it (derivatives need the whole block) and
    // kept by coverage; blocks clear of it (the ring, the halo) skip it.
    float bodyCoverage = 0.0;
    float zBody = 0.0;
    if (r < 1.06 + 2.0 * fwR) {
        bodyCoverage = clamp((1.0 - r) / max(fwR, 0.0001) + 0.5, 0.0, 1.0);
        zBody = sqrt(max(1.0 - r2, 0.0));
        vec3 n = r2 < 1.0 ? vec3(p, zBody) : vec3(p / max(r, 0.0001), 0.0);
        vec3 objectNormal = skyPlanetToObject(n);
        vec2 meshUV = skyPlanetSphereUV(objectNormal);
        float meshU = meshUV.x;
        float meshV = meshUV.y;
        float sway = sin((1.0 - meshV) * 23.0 + time * uOpalB.w) * uOpalA.w;
        vec2 uv = vec2(meshU + sway, meshV);
        vec2 dx, dy;
        skyPlanetGradients(uv, dx, dy);
        vec3 tex = textureGrad(surface, uv, dx, dy).rgb;
        vec3 col = vec3(
            dot(uColorR.xyz, tex) + uColorR.w,
            dot(uColorG.xyz, tex) + uColorG.w,
            dot(uColorB.xyz, tex) + uColorB.w
        );

        float nz = n.z;
        float lit = smoothstep(-0.55, 0.65, dot(n, L));
        // Highlight like a glass ball's: most of the light's viewer-facing part is removed, so the
        // spot sits near the upper-left outline instead of washing out the middle.
        vec3 ls = normalize(L - v * (dot(L, v) * 0.62));
        vec3 hv = normalize(ls + v);
        float h = max(dot(n, hv), 0.0);
        float h8 = h * h; h8 *= h8; h8 *= h8;
        float h32 = h8 * h8; h32 *= h32;
        float sheen = h8 * 0.16 + h32 * 0.42 + h32 * h32 * 0.9;
        float pulse = 0.85 + 0.15 * sin(time * 0.9 + meshU * 19.0);
        float rp = n.x * 0.9 + n.y * 0.6;
        float c = cos(kPlanetTwoPi * rp);
        vec3 rimTint = uRimColor.rgb + vec3(c, -0.35 * c, 0.5) * uShadowLift.w;
        vec3 rainbow = cos(kPlanetTwoPi * (rp * 1.3 + vec3(0.0, 0.33, 0.67))) * (0.5 * uLimbTint.w);
        // The prototype takes the haze from the smooth light, before maps and shadows.
        vec3 haze = mix(uHazeDark.rgb, uHazeLit.rgb, lit);
        // East and north on the surface (the texture's u and v directions), in the planet frame.
        vec3 east = normalize(skyPlanetToPlanet(vec3(objectNormal.z, 0.0, -objectNormal.x + 0.0001)));
        vec3 north = cross(n, east);

        if (uCloud.w > 0.0) {
            // Normal map, baked from the texture's blurred brightness: light and highlight per pixel.
            vec2 nm = (textureGrad(normalMap, uv, dx, dy).xy - 0.5) * uCloud.w;
            float inv = inversesqrt(1.0 + dot(nm, nm));
            // How far the slope here leans toward the light (positive: toward it).
            float tilt = (nm.x * dot(east, L) + nm.y * dot(north, L)) * inv;
            lit = smoothstep(-0.55, 0.65, dot(n, L) * inv + tilt);
            // The lit side is flat-lit, so slopes also brighten or darken directly.
            col *= 1.0 + clamp(tilt, -0.45, 0.45);
            float hh = max((dot(n, hv) + nm.x * dot(east, hv) + nm.y * dot(north, hv)) * inv, 0.0);
            float hh8 = hh * hh; hh8 *= hh8; hh8 *= hh8;
            float hh32 = hh8 * hh8; hh32 *= hh32;
            sheen = hh8 * 0.16 + hh32 * 0.42 + hh32 * hh32 * 0.9;
        }
        // Relief: the texture's height sloping toward the light on screen darkens, away brightens.
        if (uLight.w > 0.0) {
            float height = dot(tex, uHeightWeights.xyz);
            float slope = dot(vec2(dFdx(height), dFdy(height)), vLightOnScreen)
                * uLight.w * vRadiusInPixels * nz;
            col *= 1.0 - clamp(slope, -0.55, 0.55);
        }
        if (uCloud.z > 0.0) {
            // The clouds' shadow: look up the cloud cover a little toward the light, two mip levels
            // softer so its edge is soft.
            float cosLatitude = max(sqrt(max(1.0 - objectNormal.y * objectNormal.y, 0.0)), 0.25);
            vec2 shadowUV = vec2(
                meshU + uCloud.x + dot(east, L) * uCloud.y * 0.5 / cosLatitude,
                meshV - dot(north, L) * uCloud.y
            );
            lit *= 1.0 - uCloud.z * textureGrad(cloudMap, shadowUV, dx * 4.0, dy * 4.0).r;
        }
        // The ring's shadow: walk from this point toward the light to the ring plane.
        if (uHalo.z > 0.0 && uHalo.w > 0.5) {
            vec3 ringN = uRingNormal.xyz;
            float along = max(-dot(n, ringN) / (dot(L, ringN) + 0.0001), 0.0);
            float ringRadius = length(n + L * along);
            float band = texture(ringBand, vec2((ringRadius - uRing.x) * uRing.z, 0.5)).a;
            lit *= 1.0 - uHalo.z * band;
        }

        col = mix(col * uShadowTint.rgb + uShadowLift.rgb, col, lit);
        // Toward the outline: darker on the unlit side, fading into haze, then a thin bright line.
        float f = 1.0 - zBody;
        float f2 = f * f;
        float f4 = f2 * f2;
        col *= mix(vec3(1.0), uLimbTint.rgb, f2 * (1.0 - lit));
        col = mix(col, haze, f2 * uHazeDark.w);
        // The water breaks a thin rainbow band into colored blotches: the reflection keeps only
        // a neutral rim line.
        vec3 rimColor = isReflection ? vec3(dot(rimTint, vec3(0.299, 0.587, 0.114))) : rimTint;
        float rainbowAmount = isReflection ? 0.0 : f4 * f2 * 1.6;
        col = mix(col, rimColor, min(f4 * f4 * f2 * uHazeLit.w * (0.5 + 0.5 * lit), 1.0));
        col += rainbow * rainbowAmount;
        // Screen toward white rather than add, so even a strong highlight never clips a color flat.
        col += (1.0 - min(col, 1.0)) * min(sheen * uShadowTint.w, 0.85);

        if (uRimColor.w > 0.0) {
            // A window reflected on glass: a crisp elliptical spot near the upper-left outline and
            // a small dot beside it. Needs full precision: these dot products sit right below 1.
            vec3 lp = L - v * dot(L, v);
            vec3 spotDirection = normalize(normalize(lp + vec3(0.0001, 0.0, 0.0)) * 0.79 + v * 0.62);
            float spotD = dot(n, spotDirection);
            float dotD = dot(n, normalize(spotDirection + vec3(-0.06, -0.34, -0.12)));
            float rough = uHeightWeights.w;
            float spot = smoothstep(0.9875 - rough * 0.01, 0.9925 + rough * 0.003, spotD);
            spot += smoothstep(0.99905 - rough * 0.0015, 0.99955 + rough * 0.0002, dotD) * 0.9 * (1.0 - 0.5 * rough);
            col = mix(col, vec3(1.0), min(spot, 1.0) * uRimColor.w * (1.0 - 0.3 * rough));
        }
        if (uGlowAndOpal.z > 0.0) {
            // Pearl sheen in two colors, flowing as the planet turns; stronger in the shadow and
            // toward the outline, and in the dark parts of the texture.
            float fo = 1.0 - max(nz, 0.0);
            float ph = dot(objectNormal, vec3(2.1, 1.3, 1.7)) * uGlowAndOpal.w + n.x * 1.4 + n.y + time * 0.04;
            float pa = 0.5 + 0.5 * cos(kPlanetTwoPi * ph);
            float pb = 0.5 + 0.5 * cos(kPlanetTwoPi * (ph * 0.63
                + dot(objectNormal, vec3(-1.3, 2.2, 0.7)) * uGlowAndOpal.w) + 1.7);
            vec3 opal = mix(uOpalA.rgb, uOpalB.rgb, pa)
                * (pb * pb * uGlowAndOpal.z * (0.35 + 0.65 * fo) * (1.0 - 0.55 * lit));
            col += opal * (1.35 - tex.g);
        }
        if (uGlowColor.w > 0.0) {
            vec3 glowSource = tex;
            float facing = 1.0;
            if (uGlowAndOpal.y > 0.5) {
                // A deeper layer: the same texture, offset and turning slower than the surface.
                vec2 deepUV = vec2(meshU + 0.37 - time * 0.006, 0.5 + (meshV - 0.5) * 0.86);
                glowSource = textureGrad(surface, deepUV, dx, dy).rgb;
                facing = max(nz, 0.0);
            }
            float glow = max(dot(glowSource, uGlowWeights.xyz) - uGlowWeights.w, 0.0)
                * facing * uGlowColor.w * pulse;
            col = uGlowAndOpal.x > 0.5
                ? mix(col, uGlowColor.rgb, min(glow, 1.0))
                : col + uGlowColor.rgb * glow;
        }
        result = skyPlanetOver(vec4(skyPlanetToLinear(col) * bodyCoverage, bodyCoverage), result);

        if (uCloudColor.w > 0.5) {
            // Clouds: three translucent shells over one cloud-cover map, each higher and pickier
            // than the one below. The bottom one reads a blurred map with a low threshold, a dim
            // haze; the top one a crisp map with a encoded threshold, only the thickest cloud tops.
            // Stacked, the clouds gain depth, and the shells' heights give real parallax at the
            // outline. Slowly drifting noise frays the edges into wisps.
            for (int k = 0; k < 3; ++k) {
                vec4 layer = k == 0 ? uCloudLayer0 : (k == 1 ? uCloudLayer1 : uCloudLayer2);
                vec4 look = k == 0 ? uCloudLook0 : (k == 1 ? uCloudLook1 : uCloudLook2);
                float shellR = r / layer.x;
                float shellR2 = shellR * shellR;
                float zShell = sqrt(max(1.0 - shellR2, 0.0));
                vec3 shellNormal = shellR2 < 1.0 ? vec3(p / layer.x, zShell) : vec3(p / max(r, 0.0001), 0.0);
                vec2 cloudUV = skyPlanetSphereUV(skyPlanetToObject(shellNormal));
                cloudUV.x += uCloud.x;
                vec2 cdx, cdy;
                skyPlanetGradients(cloudUV, cdx, cdy);
                float blur = exp2(look.x);
                float cover = textureGrad(cloudMap, cloudUV, cdx * blur, cdy * blur).r;
                // The slope comes from the cover before the noise: light falls in broad soft
                // shapes rather than grains.
                float slope = dot(vec2(dFdx(cover), dFdy(cover)), vLightOnScreen)
                    * uCloudShade.w * vRadiusInPixels * zShell;
                // The noise only frays edges: multiplied, it never makes cloud from clear sky.
                vec2 noiseUV = cloudUV * uCloudNoise.xy + vec2(1.0, 0.37) * (time * uCloudNoise.z);
                float noise = textureGrad(cloudNoise, noiseUV, cdx * uCloudNoise.x * 2.0,
                    cdy * uCloudNoise.y * 2.0).r;
                cover *= 1.0 + (noise - 0.5) * uCloudNoise.w;
                float amount = clamp((cover - layer.y) * layer.z, 0.0, 1.0);
                float shellLit = smoothstep(-0.55, 0.65, dot(shellNormal, L));
                float light = clamp(shellLit * (look.y + (1.0 - look.y) * amount) - slope, 0.0, 1.0);
                // Soft where the shell bulges past the outline.
                float edge = clamp(zShell * 3.4, 0.0, 1.0);
                float alpha = amount * amount * (3.0 - 2.0 * amount) * layer.w * edge * skyPlanetCoverage(shellR);
                vec3 cloudColor = mix(uCloudShade.rgb, uCloudColor.rgb, light);
                result = skyPlanetOver(vec4(skyPlanetToLinear(cloudColor) * alpha, alpha), result);
            }
        }
    }

    // Ring: where this pixel's line of sight crosses the ring plane.
    if (uHalo.w > 0.5) {
        vec3 ringN = uRingNormal.xyz;
        float ringZ = -(p.x * ringN.x + p.y * ringN.y) / (abs(ringN.z) > 0.0001 ? ringN.z : 0.0001);
        vec3 ringPoint = vec3(p, ringZ);
        float ringRadius = length(ringPoint);
        float bandT = (ringRadius - uRing.x) * uRing.z;
        vec4 band = texture(ringBand, vec2(bandT, 0.5));
        if (uRingOrbit.w > 0.5) {
            // The ring orbits the planet, inner radii faster. The band is even around the
            // ring, so turning it shows nothing; clumps of light and dark, each radius at its
            // own rate, make the inner ring visibly run ahead.
            vec2 inPlane = vec2(dot(ringPoint, uRingAxisX.xyz), dot(ringPoint, uRingAxisZ.xyz));
            float theta = atan(inPlane.y, inPlane.x);
            float rate = uRingOrbit.y * pow(max(length(inPlane), 0.0001) / uRingOrbit.x, -uRingOrbit.z);
            float m = skyPlanetClumps(theta + uRingAges.x * rate, bandT, uRingSeeds.xy) * uRingAges.z
                + skyPlanetClumps(theta + uRingAges.y * rate, bandT, uRingSeeds.zw) * uRingAges.w;
            // Distinct bright clumps and dark gaps, not a gentle swell, so the eye can follow them.
            float bright = smoothstep(0.2, 0.75, m);
            float gap = smoothstep(0.2, 0.75, -m);
            band.rgb *= 1.0 + 0.4 * bright - 0.25 * gap;
            band.a *= 1.0 + 0.5 * bright - 0.55 * gap;
        }
        float inBand = step(uRing.x, ringRadius) * step(ringRadius, uRing.y);
        // Hidden where it passes behind the body.
        float hidden = ringZ < zBody ? bodyCoverage : 0.0;
        float along = dot(ringPoint, L);
        float off = length(ringPoint - L * along);
        float shadow = (1.0 - smoothstep(0.82, 1.08, off)) * step(along, 0.0);
        vec3 d = normalize(ringPoint);
        float side = dot(d, L);
        float pearl = cos(side * 4.0 + d.x * 3.0);
        vec3 tint = mix(vec3(1.0), uRingShadowTint.rgb, shadow) * (0.9 + 0.12 * side)
            + vec3(pearl, -0.35 * pearl, 0.4) * 0.035;
        float gloss = max(side, 0.0);
        gloss *= gloss; gloss *= gloss;
        gloss *= 1.0 - shadow;
        vec3 ringColor = band.rgb * tint + gloss * uRingNormal.w * band.a;
        mediump float alpha = clamp(band.a, 0.0, 1.0) * uRing.w * inBand * (1.0 - hidden);
        result = skyPlanetOver(vec4(skyPlanetToLinear(ringColor) * alpha, alpha), result);
    }

    // Body-only handover leaves the sky copy in charge of coverage outside the disc.
    float waterMask = skyPlanetHorizonFade() * skyPlanetWaterlineCut(isReflection);
    float keep = (uFrameOutput.y > 0.5 ? bodyCoverage : 1.0) * waterMask;
    vec4 color = vec4(result.rgb * uFrameOutput.x, result.a) * uQuad.z * keep;
    fragColor = uFrameOutput.z > 0.5 ? skyPlanetOverlayOutput(color) : color;
}
