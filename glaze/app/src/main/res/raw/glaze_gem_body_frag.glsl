#version 300 es
precision highp float;
precision highp int;
precision highp samplerCube;

uniform samplerCube shapeMap;
uniform samplerCube studio;
uniform mat3 orientation;
uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec4 cameraPosition, centerAndRadius;
uniform vec4 glass, optics, emission, coreAppearance, glassLook;

uniform vec4 rimAAndStrength;      // rgb: rimA, w: rim * globalRim
uniform vec4 rimBAndRimVary;       // rgb: rimB, w: rimVary
uniform vec4 reflTintAndRimFacets; // rgb: reflTint, w: rimFacets
uniform vec4 coreColorAndGlow;     // rgb: coreColor, w: coreGlow
uniform vec4 farColorAndBoost;     // rgb: farColor, w: farBoost
uniform vec4 paramsA;              // x: coreHalo, y: facetLight, z: ridge, w: darkGlass
uniform vec4 paramsB;              // x: farK, y: time, z: opacity, w: sampleMode (0=2x atlas, 1=4x premul)
uniform vec2 shapeDiag;            // x: diagonal arm scale (0 = 4-point), y: diag exponent

in vec3 vView;
in vec3 vLocal;
flat in vec3 vLocalNormal;
flat in vec3 vFaceNormal;

out vec4 fragColor;

const vec3 kSGLuma = vec3(0.2126, 0.7152, 0.0722);
const float kSGBoundRadius2 = 1.03;
const float kSGOutlineP = 0.54;
const float kSGValleyR = 0.3917;
const float kSGEdgeWidth = 0.018;
const float kStudioBlurLod = 6.0;

float sat(float x) { return clamp(x, 0.0, 1.0); }
float sgPow(float x, float y) { return x <= 1e-6 ? 0.0 : pow(x, y); }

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
    float s = sat((1.0 - rc) / (1.0 - kSGValleyR));
    float P = 2.0 * k + (phi >= 0.0 ? 1.0 : -1.0) * s;
    float a = P * 0.7853982 - time * 0.1;
    float w = 0.5 + 0.5 * (0.6 * sin(a * 3.0 + 0.9) + 0.4 * sin(a * 5.0 + 2.6));
    return smoothstep(0.2, 0.82, w);
}

float sgSuperDist(vec2 q, float P, out vec2 edgeDir) {
    vec2 a = max(abs(q), vec2(1e-4));
    vec2 ap = pow(a, vec2(P));
    float sum = max(ap.x + ap.y, 1e-6);
    float g = pow(sum, 1.0 / P);
    vec2 grad = pow(a, vec2(P - 1.0)) * pow(sum, 1.0 / P - 1.0);
    vec2 sgn = vec2(q.x + 1e-6 >= 0.0 ? 1.0 : -1.0, q.y + 1e-6 >= 0.0 ? 1.0 : -1.0);
    edgeDir = normalize(grad * sgn);
    return (1.0 - g) / max(length(grad), 1e-3);
}

vec2 sgRot2(vec2 v, float a) {
    float c = cos(a), s = sin(a);
    return vec2(c * v.x - s * v.y, s * v.x + c * v.y);
}

float sgOutlineDist(vec2 q, out vec2 edgeDir) {
    float d = sgSuperDist(q, kSGOutlineP, edgeDir);
    if (shapeDiag.x > 0.0) {
        vec2 e2;
        float d2 = sgSuperDist(sgRot2(q, -0.7853982) / shapeDiag.x, shapeDiag.y, e2) * shapeDiag.x;
        if (d2 > d) {
            d = d2;
            edgeDir = sgRot2(e2, 0.7853982);
        }
    }
    return d;
}

vec3 sgDarkGlassCurve(vec3 c, float darkGlass) {
    float l = dot(c, kSGLuma);
    float k = smoothstep(0.25, 1.4, l);
    return c * mix(1.0, k * k * 1.5 + 0.06, darkGlass);
}

float sgSchlick(float cosine, float f0) {
    float m = sat(1.0 - cosine);
    float m2 = m * m;
    return f0 + (1.0 - f0) * m2 * m2 * m;
}

vec3 sgFilmTint(float cosine) {
    return 0.6 + 0.4 * cos(6.28318 * (vec3(0.0, 0.33, 0.67) + cosine * 1.4 + 0.1));
}

mat3 sgEnvMatrix(mat3 modelRotation) {
    float t = coreAppearance.z;
    float phase = fract(sin(emission.x * 12.9898 + 2.0 * 78.233) * 43758.5453);
    float yaw = t * 0.13 + phase * 6.2832;
    float pitch = 0.35 * sin(t * 0.13 * 0.7 + phase * 12.0);
    float cp = cos(pitch), sp = sin(pitch);
    float cy = cos(yaw), sy = sin(yaw);
    mat3 worldToCam = transpose(mat3(cameraRight, cameraUp, -cameraForward));
    mat3 pitchMat = mat3(vec3(1.0, 0.0, 0.0), vec3(0.0, cp, sp), vec3(0.0, -sp, cp));
    mat3 yawMat = mat3(vec3(cy, 0.0, -sy), vec3(0.0, 1.0, 0.0), vec3(sy, 0.0, cy));
    return yawMat * pitchMat * worldToCam * modelRotation;
}

vec3 sgEnvSample(vec3 localRay, mat3 localToEnv, float envIntensity, float lod) {
    return textureLod(studio, localToEnv * localRay, lod).rgb * envIntensity;
}

float sgTraceExit(vec3 p, vec3 d, out vec3 exitNormal) {
    float pd = dot(p, d);
    float tMax = -pd + sqrt(max(pd * pd - dot(p, p) + kSGBoundRadius2, 0.0));
    float ta = 0.0, tb = tMax;
    for (int i = 1; i <= 4; ++i) {
        float ti = tMax * float(i) / 4.0;
        vec3 q = p + d * ti;
        vec4 s = textureLod(shapeMap, q, 0.0);
        if (dot(s.xyz, q) > s.w) { tb = ti; break; }
        ta = ti;
    }
    float t = tb;
    vec4 s = vec4(0.0, 0.0, 1.0, 1.0);
    for (int k = 0; k < 2; ++k) {
        s = textureLod(shapeMap, p + d * t + 1e-4, 0.0);
        float denom = dot(s.xyz, d);
        if (denom > 0.05) t = clamp((s.w - dot(s.xyz, p)) / denom, ta, tb);
    }
    exitNormal = normalize(s.xyz);
    return t;
}

vec3 sgShadeSample(vec3 localPos, vec3 camLocal, vec3 localNormal, float px, mat3 rotation, mat3 localToEnv) {
    vec3 V = normalize(camLocal - localPos);
    vec3 n = normalize(localNormal);
    float nv = dot(n, V);
    if (nv < 0.05) {
        n = normalize(n + V * (0.05 - nv));
        nv = dot(n, V);
    }
    vec3 rd = -V;
    float ior = max(optics.x, 1.01);
    float dispersion = optics.y;
    float envIntensity = optics.z;
    float absorption = optics.w;
    float f0 = (ior - 1.0) / (ior + 1.0);
    f0 = f0 * f0;
    float F = sat(sgSchlick(nv, f0) * glassLook.z);

    vec3 refl = sgEnvSample(reflect(rd, n), localToEnv, envIntensity, 0.0);
    refl *= mix(vec3(1.0), sgFilmTint(nv), glassLook.y);
    refl *= reflTintAndRimFacets.rgb;

    vec3 tint = glass.rgb;
    vec3 sigma = -log(clamp(tint, vec3(0.02), vec3(1.0))) * absorption;
    vec3 d = refract(rd, n, 1.0 / ior);
    vec3 p = localPos;
    vec3 throughput = vec3(1.0);
    vec3 inner = vec3(0.0);
    int bounces = min(int(max(emission.w, 0.0) + 0.5), 6);
    for (int i = 0; i < 6; ++i) {
        if (i >= bounces) break;
        vec3 nOut;
        float dist = sgTraceExit(p, d, nOut);
        p += d * dist;
        throughput *= exp(-sigma * dist);
        float dn = dot(nOut, d);
        if (dn < 0.05) nOut = normalize(nOut + d * (0.05 - dn));
        vec3 tG = refract(d, -nOut, ior);
        if (dot(tG, tG) > 0.0) {
            float Fi = sgSchlick(dot(tG, nOut), f0);
            vec3 c;
            if (dispersion > 0.0) {
                vec3 tR = refract(d, -nOut, ior - dispersion);
                vec3 tB = refract(d, -nOut, ior + dispersion);
                if (dot(tB, tB) == 0.0) tB = tG;
                c = vec3(
                    sgEnvSample(tR, localToEnv, envIntensity, 0.0).r,
                    sgEnvSample(tG, localToEnv, envIntensity, 0.0).g,
                    sgEnvSample(tB, localToEnv, envIntensity, 0.0).b
                );
            } else {
                c = sgEnvSample(tG, localToEnv, envIntensity, 0.0);
            }
            inner += throughput * (1.0 - Fi) * c;
            throughput *= Fi;
        }
        d = reflect(d, -nOut);
    }
    inner += throughput * sgEnvSample(d, localToEnv, envIntensity, 0.0);

    if (glassLook.x > 0.0001) {
        float ambient = dot(sgEnvSample(n, localToEnv, envIntensity, kStudioBlurLod), kSGLuma);
        inner = mix(inner, tint * (ambient * 1.6 + 0.12), glassLook.x);
    }

    float darkGlass = paramsA.w;
    if (darkGlass > 0.0) {
        refl = sgDarkGlassCurve(refl, darkGlass);
        inner = sgDarkGlassCurve(inner, darkGlass);
    }

    vec3 color = mix(inner, refl, F);
    float lum = dot(refl, kSGLuma);
    color += refl * F * glassLook.w * smoothstep(1.5, 6.0, lum);

    vec3 rimA = rimAAndStrength.rgb;
    vec3 rimB = rimBAndRimVary.rgb;
    float rimStrength = rimAAndStrength.w;
    float rimVary = rimBAndRimVary.w;
    float rimFacets = reflTintAndRimFacets.w;
    float time = paramsB.y;

    vec2 edgeDir;
    float dist = sgOutlineDist(localPos.xy, edgeDir);
    vec3 edgeWorld = rotation * vec3(edgeDir, 0.0);
    vec3 pWorld = rotation * localPos;
    float edgeViewX = dot(cameraRight, edgeWorld);
    vec2 pViewXY = vec2(dot(cameraRight, pWorld), dot(cameraUp, pWorld));
    float side = smoothstep(-0.5, 0.5, edgeViewX * 0.75 + pViewXY.x / max(length(pViewXY), 1e-3) * 0.35);
    float fresBase = 1.0 - sat(nv);
    float fres2 = fresBase * fresBase;
    float fres = fres2 * fres2;
    float stroke = rimVary > 0.0 ? sgRimStroke(localPos.xy, time) : 1.0;
    float edgeW = kSGEdgeWidth * mix(1.0, 0.5 + 0.8 * stroke, rimVary);
    float edgeBand = 1.0 - smoothstep(0.0, max(edgeW, px * 1.5), dist);
    float rimAmt = max(fres * 0.5 * rimFacets, edgeBand) * mix(1.0, 0.12 + 1.25 * stroke, rimVary);

    float farBoost = farColorAndBoost.w;
    float farK = paramsB.x;
    float fk = farBoost * farK;
    float fm = farBoost > 0.0 ? farK : 0.0;
    vec3 farColor = farColorAndBoost.rgb;
    float shine = coreAppearance.x;
    vec3 rimCol = mix(mix(rimA, rimB, side), farColor, fm * 0.85) * (1.0 + 0.8 * fk);
    rimCol = mix(rimCol, vec3(1.0), shine * 0.4) * (1.0 + shine * 0.9);
    color += rimCol * rimAmt * rimStrength;

    float coreGlow = coreColorAndGlow.w;
    if (coreGlow > 0.0) {
        float r2 = dot(localPos.xy, localPos.xy);
        float coreHalo = paramsA.x;
        color += coreColorAndGlow.rgb * coreGlow
            * (exp(-r2 / 0.012) * 1.3 + exp(-r2 / 0.08) * 0.35 * coreHalo);
    }

    if (shine > 0.0) {
        float r2s = dot(localPos.xy, localPos.xy);
        color += mix(rimA, vec3(1.0), 0.6) * shine * (exp(-r2s / 0.02) * 1.5 + exp(-r2s / 0.12) * 0.4);
    }

    if (fk > 0.0) {
        float r2f = dot(localPos.xy, localPos.xy);
        color += mix(farColor, vec3(1.0), 0.4) * fk * exp(-r2f / 0.03) * 1.1;
        color += farColor * fk * exp(-r2f / 0.18) * 1.2;
    }

    float facetLight = paramsA.y;
    if (facetLight > 0.0) {
        mat3 viewToWorld = mat3(cameraRight, cameraUp, -cameraForward);
        vec3 nW = normalize(rotation * n);
        vec3 vW = normalize(rotation * V);
        vec3 R = reflect(-vW, nW);
        vec3 LA = normalize(viewToWorld * vec3(-0.85, 0.45, 0.45));
        vec3 LB = normalize(viewToWorld * vec3(0.85, 0.35, 0.45));
        float sA = sgPow(max(dot(R, LA), 0.0), 48.0) * 1.1 + sgPow(max(dot(nW, LA), 0.0), 3.0) * 0.05;
        float sB = sgPow(max(dot(R, LB), 0.0), 48.0) * 1.1 + sgPow(max(dot(nW, LB), 0.0), 3.0) * 0.05;
        float nearEdge = 1.0 - smoothstep(0.0, 0.18, dist);
        color += (rimA * sA + rimB * sB) * facetLight * (0.55 + 0.9 * nearEdge);
    }

    float ridge = paramsA.z;
    if (ridge > 0.0 && localPos.z > 0.0) {
        vec2 q = localPos.xy;
        float w = max(0.006, px * 1.2);
        float axisLine = 1.0 - smoothstep(0.0, w, min(abs(q.x), abs(q.y)));
        float diagLine = 1.0 - smoothstep(0.0, w, abs(abs(q.x) - abs(q.y)) * 0.7071);
        float r = length(q);
        float fade = 1.0 - smoothstep(0.0, 0.5, r);
        float core = exp(-r * r / 0.004);
        vec3 pDirW = rotation * vec3(q, 0.0);
        vec2 pDirXY = vec2(dot(cameraRight, pDirW), dot(cameraUp, pDirW));
        vec3 lineCol = mix(rimA, rimB, smoothstep(-0.3, 0.3, pDirXY.x / max(length(pDirXY), 1e-3)));
        color += lineCol * ((axisLine + diagLine * 0.25) * fade + core * 0.8) * ridge;
    }

    return color;
}

// Sky preview only: change the lighting response of the original visible facets.
// No impostor, silhouette test, offset, new geometry or change to coverage.
vec3 sgCelSurface(vec3 original) {
    vec3 N = normalize(vFaceNormal);
    vec3 V = normalize(-vView);
    vec3 sun = normalize(vec3(-0.58, 0.73, 0.49));
    float diffuse = dot(N, sun);
    float middle = smoothstep(0.13, 0.19, diffuse);
    float bright = smoothstep(0.59, 0.64, diffuse);
    float glint = smoothstep(0.955, 0.97, dot(N, normalize(sun + V)));
    vec3 pigment = glass.rgb;
    vec3 warm = rimAAndStrength.rgb;
    vec3 cool = rimBAndRimVary.rgb;
    vec3 rimTint = mix(warm, cool, smoothstep(-0.53, 0.42, N.x));
    float dark = paramsA.w;
    // Retain the five existing material tints and the day/night dark-glass setting.
    vec3 base = pow(max(pigment, vec3(0.001)), vec3(1.24)) * (0.81 - 0.34 * dark);
    vec3 low = base * vec3(0.42, 0.29, 0.56) + cool * (0.038 - dark * 0.022);
    vec3 face = mix(low, base, middle);
    vec3 lit = mix(base * 1.53, vec3(1.0, 0.955, 1.08), 0.25 - 0.19 * dark);
    face = mix(face, lit, bright);
    // A grazing plane picks up its own rim colour. The highlight sits on real facets.
    float rim = 1.0 - smoothstep(0.32, 0.50, sat(dot(V, N)));
    face = mix(face, rimTint * 1.1 + 0.18, rim * 0.74);
    face = mix(face, vec3(2.3, 2.1, 1.85), glint * 0.92);
    // Preserve a restrained amount of the existing refraction, core and edge lighting.
    float sourceLevel = dot(original, kSGLuma);
    float sourceHighlight = smoothstep(0.74, 1.55, sourceLevel);
    vec3 enamel = mix(face, original, 0.11 + 0.19 * dark);
    enamel += min(original, vec3(2.35)) * sourceHighlight * 0.45;
    // 0 is the original glass, 1 uses the calibrated toon shading, 2 removes residual environment detail.
    float amount = sat(emission.y);
    float flatness = sat(emission.y - 1.0);
    vec3 result = mix(original, mix(enamel, face, flatness), amount);
    // Omni-directional, hue-preserving fill. Lift every dim sample independent of
    // its normal. The luminance knee retains the facet ordering and specular peaks.
    float strength = clamp(emission.z, 0.0, 2.0);
    if (strength <= 0.0) return result;
    float floorY = strength * 0.245;
    float y = max(dot(result, kSGLuma), 0.0);
    float liftY = sqrt(y * y + floorY * floorY) - y;
    // For unlit glass there is no reliable local chroma. Fall back to the gem hue
    // with a little diffuse white to keep the red and violet channels in gamut.
    vec3 diffuseTint = max(pigment, vec3(0.0));
    diffuseTint /= max(dot(diffuseTint, kSGLuma), 0.001);
    vec3 localHue = result / max(y, 0.001);
    vec3 tint = mix(diffuseTint, localHue, smoothstep(0.005, 0.11, y) * 0.70);
    tint = mix(tint, vec3(1.0), 0.23);
    return result + tint * liftY;
}

void main() {
    if (dot(vFaceNormal, vView) >= 0.0) discard;
    float alpha = sat(paramsB.z);
    if (paramsB.w > 0.5 && alpha < 0.003) discard;

    mat3 rotation = orientation;
    mat3 invRotation = transpose(rotation);
    mat3 localToEnv = sgEnvMatrix(rotation);
    float radius = max(centerAndRadius.w, 1e-4);
    vec3 camLocal = invRotation * ((cameraPosition.xyz - centerAndRadius.xyz) / radius);

    vec3 dx = dFdx(vLocal);
    vec3 dy = dFdy(vLocal);
    float px = length(dx.xy) + length(dy.xy);
    vec3 n = vLocalNormal;

    vec3 color;
    if (paramsB.w < 0.5) {
        vec3 c0 = min(sgShadeSample(vLocal - 0.25 * (dx + dy), camLocal, n, px, rotation, localToEnv), vec3(5.0));
        vec3 c1 = min(sgShadeSample(vLocal + 0.25 * (dx + dy), camLocal, n, px, rotation, localToEnv), vec3(5.0));
        color = sgSanitize(0.5 * (c0 + c1));
        if (emission.y > 0.0 || emission.z != 0.0) color = sgCelSurface(color);
        float bodyAlpha = sat(glass.w);
        fragColor = vec4(color * bodyAlpha, bodyAlpha);
    } else {
        vec3 c0 = min(sgShadeSample(vLocal + dx * -0.125 + dy * -0.375, camLocal, n, px, rotation, localToEnv), vec3(5.0));
        vec3 c1 = min(sgShadeSample(vLocal + dx *  0.375 + dy * -0.125, camLocal, n, px, rotation, localToEnv), vec3(5.0));
        vec3 c2 = min(sgShadeSample(vLocal + dx * -0.375 + dy *  0.125, camLocal, n, px, rotation, localToEnv), vec3(5.0));
        vec3 c3 = min(sgShadeSample(vLocal + dx *  0.125 + dy *  0.375, camLocal, n, px, rotation, localToEnv), vec3(5.0));
        color = sgSanitize(0.25 * (c0 + c1 + c2 + c3));
        fragColor = vec4(color * alpha, alpha);
    }
}
