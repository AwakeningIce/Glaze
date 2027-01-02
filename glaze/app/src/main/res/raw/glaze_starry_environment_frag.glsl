#version 300 es
// Port of iOS StarrySkyShaders.metal: periodic aurora + reflected normal-mapped ocean.
// Coordinates: GL textures are bottom-up; reflection UV's Y distortion is inverted vs Metal.
precision highp float;
precision highp sampler2D;
in vec2 vUV;
out vec4 fragColor;
uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec2 projectionScale;
uniform float animationTime;
uniform float waterSpeedScale;
uniform float solarPixelStep;
uniform int reflectionPass;
uniform bool auroraEnabled, waterEnabled;
uniform sampler2D normalTexture, reflectionTexture, auroraTexture;
#if defined(WATER_DETAIL_PASS) || defined(SOLAR_DISC_PASS)
uniform sampler2D sourceTexture;
#endif
#ifdef AURORA_NOISE_LOOKUP
uniform highp sampler2D auroraNoiseTexture;
#endif
const float kTwoPi = 6.28318530718;
const bool kStarryFogEnabled = false;
uniform bool kStarryAuroraVariationEnabled;
const bool kStarrySecondWaveEnabled = false;
uniform bool kStarrySpecularEnabled;
struct StarrySceneConfiguration {
    vec4 skyZenith;
    vec4 skyMid;
    vec4 skyHorizon;
    vec4 skyGlow;
    // Optional stop between horizon and mid; w > 0.5 enables it (iOS skyAboveHorizon).
    vec4 skyAboveHorizon;
    vec4 star;
    vec4 meteorA;
    vec4 meteorB;
    vec4 meteorColor;
    vec4 constellationA;
    vec4 constellationB;
    vec4 constellationColor;
    vec4 constellationLineColor;
    vec4 scatterAndPolaris;
    vec4 auroraGlobalA;
    vec4 auroraGlobalB;
    vec4 auroraLayer1A;
    vec4 auroraLayer1B;
    vec4 auroraLayer1Bottom;
    vec4 auroraLayer1Mid;
    vec4 auroraLayer1Top;
    vec4 auroraLayer2A;
    vec4 auroraLayer2B;
    vec4 auroraLayer2Bottom;
    vec4 auroraLayer2Mid;
    vec4 auroraLayer2Top;
    vec4 auroraLayer3A;
    vec4 auroraLayer3B;
    vec4 auroraLayer3Bottom;
    vec4 auroraLayer3Mid;
    vec4 auroraLayer3Top;
    vec4 oceanA;
    vec4 waterColor;
    vec4 lightColor;
    vec4 light;
    vec4 shininess;
    vec4 wave1;
    vec4 wave2;
    vec4 wave3;
    vec4 bloom;
    vec4 fog;
    vec4 renderOptions;
};


uniform StarrySceneConfiguration configuration;
struct OuterPalette {
    vec4 skyZenith;
    vec4 skyMid;
    vec4 skyHorizon;
    vec4 skyGlow;
    vec4 skyAboveHorizon;
    vec4 oceanA;
    vec4 waterColor;
    vec4 lightColor;
    vec4 light;
    vec4 shininess;
    vec4 fog;
    vec4 auroraGlobalA;
    vec4 auroraGlobalB;
    vec4 auroraLayer1A;
    vec4 auroraLayer1B;
    vec4 auroraLayer1Bottom;
    vec4 auroraLayer1Mid;
    vec4 auroraLayer1Top;
    vec4 auroraLayer2A;
    vec4 auroraLayer2B;
    vec4 auroraLayer2Bottom;
    vec4 auroraLayer2Mid;
    vec4 auroraLayer2Top;
    vec4 auroraLayer3A;
    vec4 auroraLayer3B;
    vec4 auroraLayer3Bottom;
    vec4 auroraLayer3Mid;
    vec4 auroraLayer3Top;
};
uniform OuterPalette outerConfig;
uniform vec4 solarDisc;      // turned world direction, angular radius (chord)
uniform vec4 solarSkySun;    // real sun world direction, sun disc opacity
uniform vec4 solarLight;     // radiance, corona, spread, warmth
uniform vec4 solarAir;       // twilight strength, aurora gain, stars, atmospheric reach
uniform vec4 solarMoonDisc;
uniform vec4 solarMoonLight; // phase, brightness, halo, illuminated fraction
uniform vec4 solarLunarLimb; // light axis xy, use apparent orientation z
uniform vec4 solarSkyBlend;  // twilight tint, morning blue mix, outer daylight, horizon softness
uniform vec4 solarShadows;   // wave shade, cat opacity, cast length, twilight gain
uniform vec4 solarSea;       // reflection, glint, elevation-driven daylight, twilight
uniform vec4 casterFoot;
uniform vec4 casterAspectAndFlip;
uniform sampler2D companionTexture;
float sourceWrap(float value, float period) {
    return mod(mod(value, period) + period, period);
}

float sourceHash21(vec2 value) {
    vec3 p = fract(vec3(value.x, value.y, value.x) * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float sourcePeriodicNoise(vec2 value, float period) {
    vec2 cell = floor(value);
    vec2 fraction = fract(value);
    fraction = fraction * fraction * (3.0 - 2.0 * fraction);
    float x0 = sourceWrap(cell.x, period);
    float x1 = sourceWrap(cell.x + 1.0, period);
    float y0 = sourceWrap(cell.y, 289.0);
    float y1 = sourceWrap(cell.y + 1.0, 289.0);
    float a, b, c, d;
#ifdef AURORA_NOISE_LOOKUP
    // All current presets use integer periods <= 180. Retain exact arithmetic
    // for future fractional/larger periods instead of clamping their lattice.
    if (period > 0.0 && period <= 256.0 && period == floor(period)) {
        a = texelFetch(auroraNoiseTexture, ivec2(vec2(x0, y0) + 0.5), 0).r;
        b = texelFetch(auroraNoiseTexture, ivec2(vec2(x1, y0) + 0.5), 0).r;
        c = texelFetch(auroraNoiseTexture, ivec2(vec2(x0, y1) + 0.5), 0).r;
        d = texelFetch(auroraNoiseTexture, ivec2(vec2(x1, y1) + 0.5), 0).r;
    } else
#endif
    {
        a = sourceHash21(vec2(x0, y0));
        b = sourceHash21(vec2(x1, y0));
        c = sourceHash21(vec2(x0, y1));
        d = sourceHash21(vec2(x1, y1));
    }
    return mix(mix(a, b, fraction.x), mix(c, d, fraction.x), fraction.y);
}

float sourcePeriodicFBM3(vec2 value, float period) {
    float sum = sourcePeriodicNoise(value, period);
    value = value * 2.0 + vec2(0.0, 19.1);
    sum += 0.5 * sourcePeriodicNoise(value, period * 2.0);
    value = value * 2.0 + vec2(0.0, 19.1);
    sum += 0.25 * sourcePeriodicNoise(value, period * 4.0);
    return sum / 1.75;
}

float sourcePeriodicFBM2(vec2 value, float period) {
    float sum = sourcePeriodicNoise(value, period);
    sum += 0.5 * sourcePeriodicNoise(value * 2.0 + vec2(0.0, 19.1), period * 2.0);
    return sum / 1.5;
}

#define CFG(field) (outerT <= 0.0 ? configuration.field : (outerT >= 1.0 ? outerConfig.field : mix(configuration.field, outerConfig.field, outerT)))

vec3 sourceSkyGradient(
    vec3 direction,
    float outerT
) {
    float height = direction.y;
    float t = clamp(height, 0.0, 1.0);
    vec3 horizon = CFG(skyHorizon).rgb;
    vec3 middle = CFG(skyMid).rgb;
    vec4 zenithVec = CFG(skyZenith);
    vec3 zenith = zenithVec.rgb;
    vec3 glowColor = CFG(skyGlow).rgb;
    vec4 aboveHorizon = CFG(skyAboveHorizon);
    vec3 color = mix(horizon, middle, smoothstep(0.0, 0.32, t));
    if (aboveHorizon.w > 0.0) {
        vec3 low = mix(horizon, aboveHorizon.rgb, smoothstep(0.0, 0.12, t));
        low = mix(low, middle, smoothstep(0.06, 0.32, t));
        color = mix(color, low, clamp(aboveHorizon.w, 0.0, 1.0));
    }
    // skyZenith.w is the sky-height stop where the gradient reaches zenith (default 1).
    color = mix(color, zenith, smoothstep(0.28, zenithVec.w, t));
    mediump float glow = 1.0 - smoothstep(0.0, 0.22, abs(height));
    color = mix(color, glowColor, glow * 0.35);
    if (!kStarryFogEnabled) {
        return color;
    }
    vec4 fogVec = CFG(fog);
    float fogDistance = mix(240.0, 36.0, t);
    float fogAmount = 1.0 - exp(-fogVec.w * fogVec.w * fogDistance * fogDistance);
    return mix(color, fogVec.rgb, clamp(fogAmount, 0.0, 0.94));
}

vec3 sourceAuroraLayer(
    vec3 direction,
    float time,
    float radius,
    float speedScale,
    float seed,
    vec4 layerA,
    vec4 layerB,
    vec4 bottomColor,
    vec4 middleColor,
    vec4 topColor,
    float outerT
) {
    vec2 cameraXZ = vec2(0.0, 0.01);
    vec2 rayXZ = direction.xz;
    float a = dot(rayXZ, rayXZ);
    if (a < 0.000001) {
        return vec3(0.0);
    }
    float b = 2.0 * dot(cameraXZ, rayXZ);
    float c = dot(cameraXZ, cameraXZ) - radius * radius;
    float discriminant = b * b - 4.0 * a * c;
    if (discriminant <= 0.0) {
        return vec3(0.0);
    }
    float distance = (-b + sqrt(discriminant)) / (2.0 * a);
    if (distance <= 0.0) {
        return vec3(0.0);
    }

    float cameraY = configuration.renderOptions.y > 0.5 ? -2.0 : 2.0;
    vec3 hit = vec3(cameraXZ.x, cameraY, cameraXZ.y) + direction * distance;
    float bottomY = bottomColor.a;
    float y = (hit.y - bottomY) / max(layerA.w, 0.001);
    if (y < 0.0 || y > 1.0) {
        return vec3(0.0);
    }

    float cosine = layerA.y;
    float sine = layerA.z;
    float localX = cosine * hit.x - sine * hit.z;
    float localZ = sine * hit.x + cosine * hit.z;
    float theta = atan(localX, localZ);
    float u = sourceWrap(theta, kTwoPi) / kTwoPi;
    float span = layerB.x;
    float envelope = 1.0;
    if (span < 0.999) {
        float edge = abs(u - 0.5) / (0.5 * span);
        if (edge > 1.0) {
            return vec3(0.0);
        }
        envelope = 1.0 - smoothstep(0.55, 1.0, edge);
    }

    vec4 globalA = CFG(auroraGlobalA);
    vec4 globalB = CFG(auroraGlobalB);
    float phase = time * globalA.y * speedScale;
    float bottomPeriod = layerB.z;
    float border = 0.04;
    if (layerB.y != 0.0) {
        border += layerB.y * 0.45 * sourcePeriodicFBM2(
            vec2(u * bottomPeriod + phase * 0.06, 17.0 + seed),
            bottomPeriod
        );
    }
    float normalizedHeight = (y - border) / max(1.0 - border, 0.15);
    if (normalizedHeight <= 0.0) {
        return vec3(0.0);
    }

    float wave = globalA.w;
    float sway = (
        sourcePeriodicFBM3(vec2(u * 4.0 + phase * 0.11, phase * 0.06 + seed), 4.0) - 0.5
    ) * wave;
    float shiftedU = u + sway * (0.3 + 0.7 * y);

    float rayPeriod = globalA.z;
    float rayA = sourcePeriodicNoise(vec2(shiftedU * rayPeriod, phase * 0.5 + seed), rayPeriod);
    float rayB = sourcePeriodicNoise(
        vec2(shiftedU * rayPeriod * 3.0 + 31.7, -phase * 0.35 + seed),
        rayPeriod * 3.0
    );
    float ray = rayA * (0.35 + 0.65 * rayB);
    float rays = ray * ray * 2.0;

    float macro = sourcePeriodicFBM3(vec2(shiftedU * 3.0 - phase * 0.07, 5.2 + seed), 3.0);
    macro = 0.35 + 0.65 * smoothstep(0.25, 0.85, macro);

    float vertical = smoothstep(0.0, 0.07, normalizedHeight)
        * exp(-max(normalizedHeight, 0.0) * globalB.x);

    float globalBrightness = 1.0;
    float variation = globalB.y;
    if (kStarryAuroraVariationEnabled && variation > 0.0) {
        float breathe = sourcePeriodicFBM2(
            vec2(u * 2.0 - phase * 0.03, y * 0.7 + phase * 0.05 + seed),
            2.0
        );
        globalBrightness = 1.0 - variation + variation * 1.4 * breathe;
    }
    float alpha = rays * macro * vertical * envelope * globalBrightness
        * globalA.x * layerA.x;

    float h = clamp(normalizedHeight, 0.0, 1.0);
    float middlePosition = layerB.w;
    vec3 color = h < middlePosition
        ? mix(
            bottomColor.rgb,
            middleColor.rgb,
            smoothstep(0.0, middlePosition, h)
        )
        : mix(
            middleColor.rgb,
            topColor.rgb,
            smoothstep(middlePosition, 1.0, h)
        );
    return color * alpha;
}

vec3 sourceAurora(
    vec3 direction,
    float time,
    float outerT
) {
    return sourceAuroraLayer(
        direction, time, 320.0, 1.15, 0.0,
        CFG(auroraLayer1A), CFG(auroraLayer1B),
        CFG(auroraLayer1Bottom), CFG(auroraLayer1Mid),
        CFG(auroraLayer1Top), outerT
    ) + sourceAuroraLayer(
        direction, time, 430.0, 1.0, 137.0,
        CFG(auroraLayer2A), CFG(auroraLayer2B),
        CFG(auroraLayer2Bottom), CFG(auroraLayer2Mid),
        CFG(auroraLayer2Top), outerT
    ) + sourceAuroraLayer(
        direction, time, 560.0, 0.82, 291.0,
        CFG(auroraLayer3A), CFG(auroraLayer3B),
        CFG(auroraLayer3Bottom), CFG(auroraLayer3Mid),
        CFG(auroraLayer3Top), outerT
    );
}

vec2 sourceWaterTilt(
    sampler2D normalTexture,
    vec2 uv
) {
    return texture(normalTexture, uv).xy * 2.0 - 1.0;
}

uniform vec4 wake[32];
uniform vec4 wakeBounds;
// Tap height-field shading. Mirrors StarryWaterRippleShading / StarrySkyWaterRipple.
// options: x active (>0.5), y slope strength, z sheen, w pit radius in cells.
uniform vec4 waterRippleOptions;
uniform vec4 waterRippleDetail; // x: chaos
uniform sampler2D waterRippleTexture;

const float kWaterRippleLogRadiusMin = -1.60943791243; // log(0.2)
const float kWaterRippleLogRadiusSpan = 6.28318530718;
const float kWaterRippleNearScaleMax = 2.5;
// Convert the cell difference to the authored slope at 1024 samples per turn.
const float kWaterRippleGainPerSample = 16.0 / 1024.0;

// Water tilt (xz) from the log-polar height field around the eye.
vec2 waterRippleTilt(vec2 position, vec3 cameraPosition, float time, sampler2D normalTexture) {
    vec2 offset = position - cameraPosition.xz;
    float r = max(length(offset), 1e-4);
    float v = (log(r) - kWaterRippleLogRadiusMin) / kWaterRippleLogRadiusSpan;
    float sigma = waterRippleOptions.w;
    float size = float(textureSize(waterRippleTexture, 0).x);
    float cell = kTwoPi / size;
    float cellsPerPixel = length(fwidth(position)) / (r * cell);
    float fade = (1.0 - smoothstep(0.7, 2.0, cellsPerPixel / sigma))
        * smoothstep(0.0, 0.02, v) * (1.0 - smoothstep(0.98, 1.0, v));
    if (fade <= 0.0) return vec2(0.0);

    vec2 uv = vec2(atan(offset.y, offset.x) * 0.15915494, v);
    float g = min(sqrt(1.0 + cameraPosition.y * cameraPosition.y / (r * r)), kWaterRippleNearScaleMax);
    float chaos = waterRippleDetail.x;
    if (chaos > 0.0) {
        vec2 warp = clamp(sourceWaterTilt(normalTexture, uv * 6.0 + vec2(0.0, time * 0.012)) * 15.0, -1.5, 1.5);
        float patchy = clamp(sourceWaterTilt(normalTexture, uv * 3.0 + vec2(time * 0.008, 0.37)).x * 15.0, -1.0, 1.0);
        uv += warp * (chaos * 0.7 * sigma * g / size);
        fade *= 1.0 - min(chaos, 1.5) * 0.4 * (0.5 + 0.5 * patchy);
    }
    float e = 1.0 / size;
    float east = texture(waterRippleTexture, uv + vec2(e, 0.0)).r;
    float west = texture(waterRippleTexture, uv - vec2(e, 0.0)).r;
    float north = texture(waterRippleTexture, uv + vec2(0.0, e)).r;
    float south = texture(waterRippleTexture, uv - vec2(0.0, e)).r;
    float tangential = (east - west) * 0.5;
    float radial = (north - south) * 0.5;
    vec2 radialAxis = offset / r;
    vec2 tangentialAxis = vec2(-radialAxis.y, radialAxis.x);
    return -(radialAxis * radial + tangentialAxis * tangential)
        * (waterRippleOptions.y * (kWaterRippleGainPerSample * size) * fade * g);
}
#define CRYSTAL_WAKE_POINTS 32
vec3 crystalWakeSample(vec2 position) {
    if (wake[0].w <= 0.0 || any(lessThan(position, wakeBounds.xy)) || any(greaterThan(position, wakeBounds.zw))) { return vec3(0.0); }
    float best = 1e9;
    float side = 0.0;
    float age = 0.0;
    float phase = 0.0;
    float cap = 0.0;
    vec2 across = vec2(0.0);
    float along = 0.0;
    for (int index = 0; index < CRYSTAL_WAKE_POINTS - 1; index++) {
        vec4 a = wake[index];
        vec4 b = wake[index + 1];
        if (a.w <= 0.0 || b.w <= 0.0) { along = 0.0; continue; }
        vec2 segment = b.xy - a.xy;
        float lengthSquared = max(dot(segment, segment), 1e-8);
        float segmentLength = sqrt(lengthSquared);
        float raw = dot(position - a.xy, segment) / lengthSquared;
        float t = clamp(raw, 0.0, 1.0);
        vec2 offset = position - (a.xy + segment * t);
        // Measure in units of distance from the camera so far wakes stay legible.
        float scale = mix(a.w, b.w, t);
        float distance = length(offset) / scale;
        if (distance < best) {
            best = distance;
            across = vec2(-segment.y, segment.x) / segmentLength;
            side = dot(offset, across) / scale;
            age = mix(a.z, b.z, t);
            phase = along + segmentLength * t / scale;
            // How far past a polyline end the point lies, so the strands taper off there.
            bool opensPath = index == 0 || wake[index - 1].w <= 0.0;
            bool closesPath = index + 2 >= CRYSTAL_WAKE_POINTS || wake[index + 2].w <= 0.0;
            float beyond = (opensPath ? max(-raw, 0.0) : 0.0) + (closesPath ? max(raw - 1.0, 0.0) : 0.0);
            cap = beyond * segmentLength / scale;
        }
        along += segmentLength / (0.5 * (a.w + b.w));
    }
    if (best > 0.3) { return vec3(0.0); }
    float fade = smoothstep(0.0, 0.05, age) * (1.0 - smoothstep(0.35, 1.8, age))
        * exp(-cap * cap * 900.0);
    float thickness = 0.0028 + 0.002 * age;
    float glow = 0.0;
    float slope = 0.0;
    // Three strands with unrelated wavelengths and a slow brightness swell, so
    // they cross irregularly instead of braiding into a regular helix.
    vec3 frequency = vec3(8.0, 12.7, 17.9);
    vec3 amplitude = vec3(0.045, 0.032, 0.022);
    for (int strand = 0; strand < 3; strand++) {
        float s = float(strand);
        float wave = sin(phase * frequency[strand] + 2.1 * s)
            + 0.35 * sin(phase * frequency[strand] * 2.3 + 1.3 * s);
        float x = (side - amplitude[strand] * (1.0 + 1.1 * age) * wave) / thickness;
        float swell = 0.45 + 0.55 * smoothstep(-0.3, 0.8, sin(phase * 2.7 + 1.9 * s));
        float line = exp(-x * x) * swell * (1.0 - 0.25 * s);
        glow += line;
        slope -= 2.0 * x * line;
    }
    return vec3(glow * fade, across * slope * fade * 0.012);
}
// --- Sun & Moon atmosphere, disc, lunar phase/halo, wave shadows, cat shadow & glitter ---
float lunarGrain(vec2 uv) {
    vec2 cell = floor(uv);
    vec2 f = fract(uv);
    f = f * f * (3.0 - 2.0 * f);
    vec4 k = dot(cell, vec2(37.0, 109.0)) + vec4(0.0, 37.0, 109.0, 146.0);
    vec4 g = fract(sin(k) * 1874.39);
    return mix(mix(g.x, g.y, f.x), mix(g.z, g.w, f.x), f.y);
}

vec3 lunarRight(vec3 axis) {
    vec3 tangent = cross(axis, vec3(0.0, 1.0, 0.0));
    return dot(tangent, tangent) > 1e-12 ? normalize(tangent) : vec3(1.0, 0.0, 0.0);
}

bool conformalDiscDelta(vec3 axis, vec2 p, bool reflected, out vec2 deltaP, out float metric, out float depth, out vec3 camAxis) {
    camAxis = reflected ? vec3(axis.x, -axis.y, axis.z) : axis;
    depth = dot(camAxis, cameraForward);
    if (depth <= 0.001) return false;
    vec2 centerP = vec2(dot(camAxis, cameraRight), dot(camAxis, cameraUp)) / depth;
    deltaP = p - centerP;
    metric = 0.5 * (1.0 + depth);
    return true;
}

vec3 conformalTangentOffset(vec2 deltaP, float metric, float depth, vec3 camAxis, bool reflected) {
    vec3 v = (deltaP.x * cameraRight + deltaP.y * cameraUp) * metric;
    vec3 vTan = v - (dot(v, camAxis) / (1.0 + depth)) * (cameraForward + camAxis);
    if (reflected) vTan.y = -vTan.y;
    return vTan;
}

float lunarCoverage(vec2 uv, float penumbra, out float incident) {
    float depth = sqrt(clamp(1.0 - dot(uv, uv), 0.0, 1.0));
    float angle = kTwoPi * solarMoonLight.x;
    if (solarLunarLimb.z > 0.5) {
        float f = clamp(solarMoonLight.w, 0.0, 1.0);
        incident = dot(uv, solarLunarLimb.xy) * (2.0 * sqrt(f * (1.0 - f))) + depth * (2.0 * f - 1.0);
    } else {
        incident = uv.x * sin(angle) - depth * cos(angle);
    }
    if (solarMoonLight.w <= 0.0) return 0.0;
    if (solarMoonLight.w >= 1.0) return 1.0;
    return smoothstep(-penumbra, penumbra, incident);
}

float lunarHaloWeight(vec3 ray, float radial) {
    float fraction = solarMoonLight.w;
    if (fraction >= 1.0 || fraction <= 0.0 || radial >= 5.0) return fraction;
    vec3 axis = solarMoonDisc.xyz;
    vec3 right = lunarRight(axis);
    vec2 p = vec2(dot(ray, right), dot(ray, cross(right, axis))) / solarMoonDisc.w;
    if (solarLunarLimb.z > 0.5) {
        vec2 light = solarLunarLimb.xy;
        p = vec2(dot(p, light), dot(p, vec2(-light.y, light.x)));
    } else if (solarMoonLight.x > 0.5) {
        p.x = -p.x;
    }
    vec2 flux = vec2(0.0);
    for (int i = 0; i < 12; ++i) {
        float y = (float(i) + 0.5) * (2.0 / 12.0) - 1.0;
        float halfWidth = sqrt(1.0 - y * y);
        vec3 x = halfWidth * vec3(1.0, 1.0 - 2.0 * fraction, -1.0) - p.x;
        float d2 = (p.y - y) * (p.y - y) + 0.30 * 0.30;
        vec3 integral = x * inversesqrt(x * x + d2);
        flux += (integral.xx - integral.yz) / d2;
    }
    return mix(clamp(flux.x / max(flux.y, 1e-6), 0.0, 1.0), fraction, smoothstep(3.0, 5.0, radial));
}

float discPixelAA(vec3 ray) {
    return max(0.00002, 0.55 * solarPixelStep * max(0.5, dot(ray, cameraForward)));
}

vec3 lunarHaloOnly(vec3 base, vec3 ray, vec2 p, bool reflected) {
    vec3 axis = solarMoonDisc.xyz;
    float radius = solarMoonDisc.w;
    if (radius <= 0.0 || axis.y < -radius * 1.5 || solarMoonLight.w <= 0.0 || solarMoonLight.z <= 0.0 || solarLunarLimb.w <= 0.0) return base;
    float dist = length(ray - axis);
    vec3 haloRay = ray;
    vec2 deltaP;
    float metric;
    float depth;
    vec3 camAxis;
    if (conformalDiscDelta(axis, p, reflected, deltaP, metric, depth, camAxis) && depth > 0.1) {
        float confDist = length(deltaP) * metric;
        float w = smoothstep(0.1, 0.25, depth);
        dist = mix(dist, confDist, w);
        if (w > 0.5) {
            haloRay = axis + conformalTangentOffset(deltaP, metric, depth, camAxis, reflected);
        }
    }
    float edge = max(0.0, dist - radius) / radius;
    if (edge > 16.0) return base;
    float horizonFade = smoothstep(-radius, radius, axis.y);
    vec3 tint = mix(vec3(1.0, 0.88, 0.74), vec3(0.80, 0.90, 1.0), smoothstep(0.0, 0.22, axis.y));
    float halo = (0.19 * exp(-edge * 2.3) + 0.044 * exp(-edge * 0.48)) * horizonFade;
    float haloWeight = lunarHaloWeight(haloRay, dist / radius);
    return base + tint * halo * solarMoonLight.y * solarMoonLight.z * haloWeight * solarLunarLimb.w;
}

vec3 lunarDiscOnly(vec3 base, vec3 ray, vec2 p, bool reflected) {
    vec3 axis = solarMoonDisc.xyz;
    float radius = solarMoonDisc.w;
    if (radius <= 0.0 || axis.y < -radius * 1.5 || solarMoonLight.w <= 0.0 || solarLunarLimb.w <= 0.0) return base;
    vec2 deltaP;
    float metric;
    float depth;
    vec3 camAxis;
    if (!conformalDiscDelta(axis, p, reflected, deltaP, metric, depth, camAxis)) return base;
    float aa = max(0.00002, 0.55 * solarPixelStep * metric);
    float bound = radius + aa;
    float dist = length(deltaP) * metric;
    if (dist >= bound) return base;
    vec3 tint = mix(vec3(1.0, 0.88, 0.74), vec3(0.80, 0.90, 1.0), smoothstep(0.0, 0.22, axis.y));
    vec3 right = lunarRight(axis);
    vec3 up = cross(right, axis);
    vec3 vTan = conformalTangentOffset(deltaP, metric, depth, camAxis, reflected);
    vec2 uv = vec2(dot(vTan, right), dot(vTan, up)) / radius;
    float incident;
    float phaseSin = 2.0 * sqrt(clamp(solarMoonLight.w * (1.0 - solarMoonLight.w), 0.0, 1.0));
    float feather = min(0.042 / max(phaseSin, 0.001), 0.4 * phaseSin);
    feather *= smoothstep(0.0, 0.18, 1.0 - dist / radius);
    float penumbra = length(vec2(clamp(aa / radius, 0.012, 0.20), feather));
    float lit = lunarCoverage(uv, penumbra, incident);
    float stone = 0.64 * lunarGrain(uv * 3.1 + 2.7) + 0.25 * lunarGrain(uv * 8.3)
                + 0.11 * lunarGrain(uv * 19.0);
    float albedo = 0.97 - 0.33 * smoothstep(0.39, 0.71, stone);
    vec3 face = tint * solarMoonLight.y * albedo * (0.68 + 0.32 * sqrt(clamp(incident, 0.0, 1.0)));
    float coverage = lit * (1.0 - smoothstep(radius - aa, radius + aa, dist));
    vec3 result = mix(base, face, coverage);
    if (reflected) result = mix(base, result, smoothstep(-aa, aa, ray.y) * solarSea.x);
    return mix(base, result, solarLunarLimb.w);
}

float twilightSector(vec3 ray, vec3 axis) {
    float horizontal = dot(ray.xz, ray.xz);
    float cosine = dot(ray.xz, axis.xz) * inversesqrt(max(horizontal * dot(axis.xz, axis.xz), 1e-10));
    float weight = smoothstep(0.5, 0.965925826, cosine);
    return weight * smoothstep(0.0, 0.94, horizontal);
}

float outerPaletteWeight(vec3 ray) {
    if (solarDisc.w <= 0.0 || solarSkyBlend.z == solarSea.z) return 0.0;
    float t = 1.0 - twilightSector(ray, solarSkySun.xyz);
    return t >= 1.0 ? 1.0 : t;
}

vec3 solarAtmosphere(vec3 base, vec3 ray) {
    float weight = solarSkyBlend.x;
    if (solarDisc.w <= 0.0 || weight <= 0.0) return base;
    vec3 axis = solarSkySun.xyz;
    weight *= twilightSector(ray, axis);
    if (weight <= 0.0) return base;
    float y = axis.y;
    float violet = smoothstep(-0.155, -0.032, y);
    float gold = smoothstep(-0.037, 0.009, y);
    float clear = smoothstep(-0.014, 0.065, y);
    float daylight = smoothstep(0.25, 1.0, solarSkyBlend.y);
    float height = clamp(ray.y, 0.0, 1.0);
    float along = dot(ray.xz, axis.xz) / max(0.01, length(axis.xz));
    float forward = smoothstep(-0.34, 1.0, along);
    float h = height / sqrt(max(solarAir.w, 1e-4));

    vec3 zenith = mix(vec3(0.017, 0.018, 0.062), vec3(0.103, 0.137, 0.305), violet);
    zenith = mix(zenith, vec3(0.064, 0.18, 0.39), clear);
    vec3 low = mix(vec3(0.14, 0.105, 0.19), vec3(0.617, 0.528, 0.755), violet);
    low = mix(low, vec3(0.45, 0.53, 0.86), clear);
    vec3 tint = mix(zenith, low, exp(-height * 3.75));
    vec3 edge = mix(vec3(0.67, 0.176, 0.046), vec3(0.925, 0.335, 0.094), violet);
    edge = mix(edge, vec3(1.0, 0.493, 0.203), gold);
    edge = mix(edge, vec3(0.64, 0.427, 0.256), clear);
    float width = mix(25.0, 17.0, violet);
    float ember = solarAir.x * (0.13 + 0.87 * forward) * smoothstep(-0.24, -0.104, y);
    tint = mix(tint, edge, exp(-h * width) * ember);
    vec3 sky = pow(max(tint, 0.0), vec3(2.2));
    vec3 morning = mix(vec3(0.023, 0.151, 0.57), vec3(0.41, 0.72, 0.96), exp(-height * 3.7));
    float peach = smoothstep(0.02, 0.13, y) * (1.0 - smoothstep(0.16, 0.41, y)) * exp(-h * 12.0) * forward * solarAir.x;
    morning = mix(morning, vec3(0.91, 0.446, 0.235), clamp(peach, 0.0, 1.0) * 0.78);
    vec3 bridge = mix(sky, morning, daylight);
    vec3 nativeChroma = vec3(0.53, 0.89, 1.46);
    float lift = smoothstep(0.004, 0.155, y) * (1.0 - smoothstep(0.23, 0.46, y));
    vec3 native = base * mix(vec3(1.0), nativeChroma, lift * smoothstep(0.01, 0.36, h));
    return mix(base, bridge + (native - base) * 0.85, weight);
}

vec3 solarFan(vec3 ray) {
    float strength = solarAir.x * solarSea.w;
    if (strength <= 0.0) return vec3(0.0);
    vec3 axis = solarSkySun.xyz;
    float h = clamp(ray.y, 0.0, 1.0) / max(solarAir.w, 1e-4);
    float x = length(ray.xz - axis.xz) / max(solarAir.w, 1e-4);
    float x2 = x * x;
    float emergence = smoothstep(-0.031, 0.004, axis.y);
    float openSky = smoothstep(0.0, 0.062, axis.y);
    float broad = exp(-x2 * 11.8 - h * 8.8);
    if (broad > 0.002) {
        vec2 uv = vec2(ray.x + ray.z * 0.67, ray.y) * 38.0;
        float dust = 0.63 * lunarGrain(uv) + 0.37 * lunarGrain(uv * 2.77 + 19.7);
        broad *= 1.0 + (dust - 0.5) * 0.23 * smoothstep(0.002, 0.06, broad);
    }
    float gold = exp(-x2 * 43.0 - h * 20.0);
    vec3 peach = mix(vec3(0.61, 0.142, 0.058), vec3(0.88, 0.258, 0.063), emergence);
    peach = mix(peach, vec3(0.826, 0.326, 0.105), openSky);
    float halo = exp(-x2 * 13.5 - (h - 0.117) * (h - 0.117) * 67.0);
    vec3 light = peach * broad * smoothstep(-0.125, -0.021, axis.y);
    light += mix(vec3(0.044, 0.011, 0.004), vec3(0.147, 0.060, 0.031), emergence)
           * halo * smoothstep(0.005, 0.086, h) * smoothstep(-0.10, -0.036, axis.y);
    light += vec3(0.40, 0.284, 0.017) * gold * emergence * (1.0 - 0.36 * openSky);
    vec3 neutral = vec3(0.93, 0.67, 0.39) * light.x;
    return mix(neutral, light, solarLight.w) * strength;
}

vec3 solarMist(vec3 color, vec3 ray) {
    vec3 source = solarSkySun.xyz;
    float contact = solarSea.w * (1.0 - smoothstep(0.035, 0.19, source.y));
    vec2 delta = ray.xz - source.xz;
    float sector = exp(-dot(delta, delta) * 5.0 - max(0.0, ray.y) * 6.0);
    float lum = dot(color, vec3(0.2126, 0.7152, 0.0722));
    float knee = 0.275;
    float span = 0.163 + 0.27 * solarSea.z;
    float result = knee + span * (1.0 - exp(-max(0.0, lum - knee) / span));
    float k = min(1.0, result / max(0.0001, lum));
    vec3 bounded = color * mix(1.0, k, contact * smoothstep(0.045, 0.55, sector));
    float dist = length(ray - source);
    float local = exp(-dist * dist * 142.0) * contact * solarAir.x * smoothstep(-0.045, 0.005, source.y);
    return mix(bounded, vec3(1.0, 0.428, 0.10), clamp(local, 0.0, 1.0) * 0.82);
}

vec3 solarSkyGlow(vec3 base, vec3 ray, vec2 p, bool reflected) {
    float radius = solarDisc.w;
    if (radius <= 0.0) return base;
    vec3 axis = solarDisc.xyz;
    vec3 source = solarSkySun.xyz;
    float height = clamp(ray.y, 0.0, 1.0);
    base = lunarHaloOnly(base, ray, p, reflected);
    float dusk = solarSea.w;
    float spread = max(solarLight.z, 1e-4);
    float warmth = solarLight.w;
    float contact = 1.0 - smoothstep(radius, max(0.12, 3.0 * radius), abs(axis.y));
    float sector = dusk > 0.0 ? twilightSector(ray, source) : 1.0;
    vec3 sky = base;
    if (dusk > 0.0 && sector > 0.0) {
        sky = base + solarFan(ray);
        if (source.y < 0.19) sky = solarMist(sky, ray);
        vec2 dxz = ray.xz - source.xz;
        float nearSun = exp(-dot(dxz, dxz) * 6.0 / max(solarAir.w * solarAir.w, 1e-4));
        float low = dusk * warmth * solarAir.x * nearSun * exp(-height * 29.0 / max(solarAir.w, 1e-4));
        sky.b *= 1.0 - 0.81 * low * (1.0 - 0.75 * smoothstep(0.03, 0.093, source.y));
        sky = mix(base, sky, sector);
    }
    if (solarSkySun.w <= 0.0) return sky;
    float above = smoothstep(-radius * 1.4, radius * 1.3, axis.y);
    if (above <= 0.0) return sky;
    float d = length(ray - axis);
    vec2 deltaP;
    float metric;
    float depth;
    vec3 camAxis;
    if (conformalDiscDelta(axis, p, reflected, deltaP, metric, depth, camAxis) && depth > 0.1) {
        d = mix(d, length(deltaP) * metric, smoothstep(0.1, 0.25, depth));
    }
    float grazing = 1.0 - smoothstep(0.012, 0.29, source.y);
    vec3 gold = mix(vec3(1.0, 0.94, 0.82), vec3(1.0, 0.726, 0.205), warmth * grazing);
    float edge = max(0.0, d - radius) / spread;
    float corona = 0.27 * exp(-edge / max(radius * 0.63, 0.003))
                 + 0.108 * exp(-edge * 20.0) + 0.012 * exp(-edge * 7.5);
    vec3 glow = gold * corona * solarLight.x * solarLight.y * above;
    float grazingFade = smoothstep(0.0, radius * 1.7, height);
    glow *= mix(1.0, 0.045 + 0.15 * grazingFade, contact);
    glow *= mix(1.0, 0.47, smoothstep(0.045, 0.18, axis.y));
    glow *= mix(1.0, dusk > 0.0 ? twilightSector(ray, axis) : 1.0, dusk);
    vec3 lit = sky + glow;
    if (reflected) {
        float aa = discPixelAA(ray);
        float visible = smoothstep(-aa, aa, ray.y);
        float reflectionGain = mix(0.66, 0.047 + 0.14 * grazingFade, contact);
        lit = sky + (lit - sky) * visible * solarSea.x * reflectionGain;
    }
    return mix(sky, lit, solarSkySun.w);
}

vec3 solarDiscsOnly(vec3 base, vec3 ray, vec2 p, bool reflected) {
    if (solarDisc.w <= 0.0) return base;
    vec3 lit = lunarDiscOnly(base, ray, p, reflected);
    if (solarSkySun.w <= 0.0) return lit;
    float radius = solarDisc.w;
    vec3 axis = solarDisc.xyz;
    float above = smoothstep(-radius * 1.4, radius * 1.3, axis.y);
    if (above <= 0.0) return lit;
    vec2 deltaP;
    float metric;
    float depth;
    vec3 camAxis;
    if (!conformalDiscDelta(axis, p, reflected, deltaP, metric, depth, camAxis)) return lit;
    float aa = max(0.00002, 0.55 * solarPixelStep * metric);
    float bound = radius + aa;
    float d = length(deltaP) * metric;
    if (d >= bound) return lit;
    float limb = 1.0 - smoothstep(radius - aa, radius + aa, d);
    float grazing = 1.0 - smoothstep(0.012, 0.29, solarSkySun.y);
    vec3 gold = mix(vec3(1.0, 0.94, 0.82), vec3(1.0, 0.726, 0.205), solarLight.w * grazing);
    float mu = sqrt(clamp(1.0 - (d * d) / max(radius * radius, 1e-8), 0.0, 1.0));
    vec3 body = mix(vec3(1.0), gold, 0.52 - 0.36 * mu) * (0.78 + 0.22 * mu);
    vec3 result = mix(lit, body * solarLight.x, limb);
    if (reflected) {
        float contact = 1.0 - smoothstep(radius, max(0.12, 3.0 * radius), abs(axis.y));
        float grazingFade = smoothstep(0.0, radius * 1.7, clamp(ray.y, 0.0, 1.0));
        float visible = smoothstep(-aa, aa, ray.y);
        float reflectionGain = mix(0.66, 0.047 + 0.14 * grazingFade, contact);
        result = lit + (result - lit) * visible * solarSea.x * reflectionGain;
    }
    return mix(lit, result, solarSkySun.w);
}

float bodyGlint(vec3 ray, vec3 normal, vec4 disc) {
    if (disc.w <= 0.0 || disc.y < -disc.w) return 0.0;
    vec3 halfDir = normalize(disc.xyz - ray + vec3(0.0, 0.0001, 0.0));
    float width = 0.012 + 0.35 * disc.w;
    float slope = max(0.0, 1.0 - dot(halfDir, normal));
    float spark = exp(-slope / (width * width * 3.0));
    float sheen = exp(-slope / (width * 0.74)) * 0.105;
    return (spark + sheen) * smoothstep(-disc.w, disc.w, disc.y);
}

vec3 solarGlitter(vec3 ray, vec3 normal) {
    if (solarDisc.w <= 0.0 || solarSea.x <= 0.0 || solarSea.y <= 0.0) return vec3(0.0);
    vec3 tint = mix(vec3(1.0, 0.52, 0.20), vec3(1.0, 0.94, 0.82), solarSea.z);
    vec3 sunlight = tint * bodyGlint(ray, normal, solarDisc) * solarLight.x * solarSkySun.w;
    sunlight *= mix(0.014, 0.72, smoothstep(0.0, max(0.038, solarDisc.w), -ray.y));
    vec3 moonlight = vec3(0.54, 0.69, 0.87) * bodyGlint(ray, normal, solarMoonDisc)
                   * solarMoonLight.y * solarMoonLight.w * solarLunarLimb.w;
    return (sunlight + moonlight) * solarSea.x * solarSea.y;
}

float waveTransmission(vec3 normal, vec3 ray) {
    float sea = smoothstep(0.001, 0.034, -ray.y);
    vec2 slope = normal.xz;
    float daylight = smoothstep(-0.065, 0.08, solarDisc.y) * solarSkySun.w;
    float moonlight = smoothstep(-0.02, 0.12, solarMoonDisc.y) * solarMoonLight.w * solarLunarLimb.w * 0.52;
    float sunFacing = smoothstep(0.0, 0.14, -dot(slope, solarDisc.xz));
    float moonFacing = smoothstep(0.0, 0.14, -dot(slope, solarMoonDisc.xz));
    float silhouettes = sunFacing * daylight + moonFacing * moonlight;
    float hollows = smoothstep(0.016, 0.19, length(slope));
    float dusk = solarSea.w * solarShadows.w;
    float shade = (0.10 + 0.11 * dusk) * hollows + (0.29 + 0.28 * dusk) * silhouettes;
    return 1.0 - min(0.68, sea * shade * solarShadows.x);
}

float catOcclusion(vec2 uv) {
    vec3 s = textureLod(companionTexture, clamp(uv, 0.0, 1.0), 0.0).rgb;
    return smoothstep(0.05, 0.24, dot(s, vec3(0.299, 0.587, 0.114)));
}

float projectedCat(vec2 local, vec2 slope, vec3 axis, float stretch) {
    vec2 away = -axis.xz / max(length(axis.xz), 0.001);
    vec2 side = vec2(away.y, -away.x);
    float aspect = max(casterAspectAndFlip.x, 0.05);
    float reach = stretch * length(axis.xz) / sqrt(0.030 + pow(max(0.0, axis.y), 2.0));
    float h = dot(local, away) / max(0.04, reach);
    float x = dot(local, side) / aspect;
    if (h < -0.03 || h > 1.03 || abs(x) > 0.60) return 0.0;
    float warp = 0.035 + 0.18 * clamp(h, 0.0, 1.0);
    vec2 uv = vec2(0.5 - x, 1.0 - h);
    uv += vec2(dot(slope, side), dot(slope, away)) * warp;
    if (casterAspectAndFlip.y > 0.5) uv.x = 1.0 - uv.x;
    float blur = 0.006 + 0.054 * clamp(h, 0.0, 1.0);
    float alpha = 0.36 * catOcclusion(uv);
    alpha += 0.16 * (catOcclusion(uv + vec2(blur, 0.0))
                   + catOcclusion(uv - vec2(blur, 0.0))
                   + catOcclusion(uv + vec2(0.0, blur))
                   + catOcclusion(uv - vec2(0.0, blur)));
    float edge = 1.0 - smoothstep(0.44, 0.55, abs(x));
    return alpha * edge * smoothstep(-0.03, 0.02, h) * (1.0 - smoothstep(0.8, 1.03, h))
         * (1.0 - 0.35 * clamp(h, 0.0, 1.0));
}

float companionTransmission(vec2 position, vec3 normal) {
    vec2 local = (position - casterFoot.xz) / max(casterFoot.w, 0.01);
    if (dot(local, local) > 1.0 + 38.0 * solarShadows.z * solarShadows.z) return 1.0;
    float lowSun = solarSea.w * solarShadows.w;
    float sunWeight = smoothstep(-solarDisc.w * 1.5, solarDisc.w, solarDisc.y)
                    * (0.53 + 0.42 * lowSun) * clamp(solarLight.x, 0.0, 1.0) * solarSkySun.w;
    float moonWeight = smoothstep(-solarMoonDisc.w, 0.12, solarMoonDisc.y)
                     * solarMoonLight.w * solarLunarLimb.w * clamp(solarMoonLight.y, 0.0, 1.0) * 0.46;
    float occlusion = 0.0;
    if (sunWeight > 0.0) occlusion += sunWeight * projectedCat(local, normal.xz, solarDisc.xyz, solarShadows.z);
    if (moonWeight > 0.0) occlusion += moonWeight * projectedCat(local, normal.xz, solarMoonDisc.xyz, solarShadows.z);
    float contact = 0.52 * exp(-dot(local, local) * 27.0);
    float shadow = max(contact, occlusion) * casterAspectAndFlip.z * solarShadows.y;
    return 1.0 - min(0.82, shadow);
}

float horizonEdgeCoverage(float clearance, float rayStep) {
    if (clearance < 0.0 || solarDisc.w <= 0.0 || solarSkyBlend.w <= 0.0) return 0.0;
    float width = 4.0 * clamp(solarSkyBlend.w, 0.0, 1.0) * max(rayStep, 1e-8);
    return 1.0 - smoothstep(0.0, width, clearance);
}

vec3 sourceOcean(
    vec3 direction,
    vec2 screenUV,
    float time,
    float outerT,
    sampler2D normalTexture,
    sampler2D reflectionTexture
) {
    vec3 cameraPosition = vec3(0.0, 2.0, 0.01);
    float distanceToPlane = -cameraPosition.y / min(direction.y, -0.00001);
    vec3 worldPosition = cameraPosition + direction * distanceToPlane;
    vec2 position = worldPosition.xz;
    vec2 tilt = vec2(0.0);

    vec2 uv1 = position * configuration.wave1.x
        + configuration.wave1.zw * time;
    tilt += sourceWaterTilt(normalTexture, uv1) * configuration.wave1.y;

    if (kStarrySecondWaveEnabled && configuration.wave2.y != 0.0) {
        vec2 uv2 = position * configuration.wave2.x
            + configuration.wave2.zw * time + tilt * 0.12;
        tilt += sourceWaterTilt(normalTexture, uv2) * configuration.wave2.y;
    }

    vec2 uv3 = position * configuration.wave3.x
        + configuration.wave3.zw * time + tilt * 0.12;
    tilt += sourceWaterTilt(normalTexture, uv3) * configuration.wave3.y;

    vec3 crystalWake = crystalWakeSample(position);
    vec2 wakeTilt = crystalWake.yz;
    bool hasRipples = waterRippleOptions.x > 0.5;
    vec2 rippleTilt = hasRipples
        ? waterRippleTilt(position, cameraPosition, time, normalTexture)
        : vec2(0.0);
    vec4 oceanA = CFG(oceanA);
    vec4 lightVec = CFG(light);
    vec4 shininessVec = CFG(shininess);
    vec4 lightColorVec = CFG(lightColor);
    float attenuation = 1.0 / (1.0 + length(cameraPosition.xz - position) * 0.012);
    vec3 normal = normalize(vec3(
        tilt.x * oceanA.w * attenuation + wakeTilt.x + rippleTilt.x,
        1.0,
        tilt.y * oceanA.w * attenuation + wakeTilt.y + rippleTilt.y
    ));
    vec3 viewDirection = -direction;

    vec2 reflectionUV = screenUV
        + vec2(normal.x, normal.z) * 0.12;
    vec3 reflection = texture(reflectionTexture, reflectionUV).rgb
        * oceanA.x;

    vec3 lightDirection = vec3(
        lightVec.x,
        lightVec.y,
        shininessVec.y
    );
    vec3 color = reflection;
    if (oceanA.z < 1.0) {
        float fresnel = pow(
            max(1.0 - clamp(dot(viewDirection, normal), 0.0, 1.0), 1e-6),
            oceanA.y
        );
        float reflectivity = mix(oceanA.z, 1.0, fresnel);
        float diffuse = max(dot(normal, lightDirection), 0.0);
        vec3 lit = CFG(waterColor).rgb
            * (0.45 + lightVec.z * diffuse);
        color = mix(lit, reflection, reflectivity);
    }
    if (kStarrySpecularEnabled && lightVec.w > 0.0) {
        vec3 hv = lightDirection + viewDirection;
        if (dot(hv, hv) > 1e-8) {
            vec3 halfVector = normalize(hv);
            float specular = pow(max(dot(normal, halfVector), 1e-6), shininessVec.x)
                * lightVec.w;
            color += lightColorVec.rgb * specular;
        }
    }
    float transmission = 1.0;
    if (solarDisc.w > 0.0) {
        color *= waveTransmission(normal, direction);
        if (casterFoot.w > 0.0 && solarShadows.y > 0.0) {
            transmission = companionTransmission(position, normal);
        }
        color *= transmission;
    }
    color += vec3(0.53, 0.85, 0.95) * min(crystalWake.x, 1.5) * 0.5;
    if (hasRipples) {
        float sheen = waterRippleOptions.z;
        vec2 away = normalize(position - cameraPosition.xz + vec2(1e-5, 0.0));
        float facing = dot(rippleTilt, away);
        float side = abs(dot(rippleTilt, vec2(-away.y, away.x)));
        float lift = max(facing, 0.0) + 0.25 * side;
        float sink = max(-facing, 0.0);
        color += lightColorVec.rgb * (sheen * lift / (1.0 + lift));
        color *= 1.0 - 0.45 * min(sheen, 1.0) * sink / (1.0 + sink);
    }
    if (kStarryFogEnabled) {
        vec4 fogVec = CFG(fog);
        float fogAmount = 1.0 - exp(
            -fogVec.w * fogVec.w
                * distanceToPlane * distanceToPlane
        );
        color = mix(color, fogVec.rgb, clamp(fogAmount, 0.0, 0.94));
    }
    return color + solarGlitter(direction, normal) * transmission;
}

vec3 sourceSceneColor(
    vec3 direction,
    vec2 screenUV,
    float time,
    float outerT,
    sampler2D normalTexture,
    sampler2D reflectionTexture
) {
    if (direction.y < 0.0) {
        return sourceOcean(
            direction,
            screenUV,
            time,
            outerT,
            normalTexture,
            reflectionTexture
        );
    }
    return sourceSkyGradient(direction, outerT);
}


void main() {
#ifdef NOISE_LATTICE_PASS
    fragColor = vec4(sourceHash21(floor(gl_FragCoord.xy)), 0.0, 0.0, 1.0);
#elif defined(SOLAR_DISC_PASS)
    vec3 skyColor = texture(sourceTexture, vUV).rgb;
    if (solarDisc.w > 0.0) {
        vec2 p = (vUV * 2.0 - 1.0) * projectionScale;
        vec3 skyDir = normalize(cameraForward + cameraRight * p.x + cameraUp * p.y);
        skyColor = solarDiscsOnly(skyColor, skyDir, p, false);
    }
    fragColor = vec4(max(skyColor, 0.0), 1.0);
#else
    vec2 p = (vUV * 2.0 - 1.0) * projectionScale;
#ifdef WATER_DETAIL_PASS
    // Above-horizon pixels sample the filtered background; only compact solar/lunar discs run at native resolution.
    if (!waterEnabled || cameraForward.y + cameraUp.y * p.y >= 0.0) {
        vec3 skyColor = texture(sourceTexture, vUV).rgb;
        if (solarDisc.w > 0.0) {
            vec3 skyDir = normalize(cameraForward + cameraRight * p.x + cameraUp * p.y);
            skyColor = solarDiscsOnly(skyColor, skyDir, p, false);
        }
        fragColor = vec4(max(skyColor, 0.0), 1.0);
        return;
    }
#endif
    vec3 direction = normalize(cameraForward + cameraRight * p.x + cameraUp * p.y);
#ifndef WATER_DETAIL_PASS
    if (reflectionPass == 1) direction.y = -direction.y;
#endif
    float outerT = solarDisc.w > 0.0 ? outerPaletteWeight(direction) : 0.0;
    vec3 color;
#ifdef AURORA_PASS
    color = sourceAurora(direction, animationTime, outerT);
    fragColor = vec4(max(color, 0.0), 1.0);
#else
#ifdef WATER_DETAIL_PASS
    color = sourceOcean(direction, vUV, animationTime * waterSpeedScale, outerT, normalTexture, reflectionTexture);
#else
    float clearance = direction.y;
    float rayStep = length(vec2(dFdx(clearance), dFdy(clearance)));
    float edgeCoverage = (reflectionPass == 0 && waterEnabled) ? horizonEdgeCoverage(clearance, rayStep) : 0.0;
    if (reflectionPass == 1 || direction.y >= 0.0 || !waterEnabled) {
        color = sourceSkyGradient(direction, outerT);
        if (solarDisc.w > 0.0) color = solarAtmosphere(color, direction);
        if (auroraEnabled) color += texture(auroraTexture, vUV).rgb;
        if (solarDisc.w > 0.0) {
            color = solarSkyGlow(color, direction, p, reflectionPass == 1);
            if (reflectionPass == 1) color = solarDiscsOnly(color, direction, p, true);
        }
    } else {
        color = sourceOcean(direction, vUV, animationTime * waterSpeedScale, outerT, normalTexture, reflectionTexture);
    }
    if (edgeCoverage > 0.0) {
        vec3 tangent = normalize(vec3(direction.x, 0.0, direction.z));
        float depth = dot(tangent, cameraForward);
        if (depth > 0.001) {
            vec2 edgeNDC = vec2(dot(tangent, cameraRight), dot(tangent, cameraUp)) / (depth * projectionScale);
            vec2 edgeUV = edgeNDC * 0.5 + 0.5;
            vec3 waterline = textureLod(reflectionTexture, edgeUV, 0.0).rgb * CFG(oceanA).x;
            color = mix(color, waterline, edgeCoverage);
        }
    }
#endif
    float dither = (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(.06711056,.00583715)))) - .5) / 512.0;
    fragColor = vec4(max(color + dither, 0.0), 1.0);
#endif
#endif
}
