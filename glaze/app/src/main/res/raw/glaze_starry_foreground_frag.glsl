#version 300 es
precision highp float;
precision highp sampler2D;
in vec2 local,ndc;
in vec4 shape;
flat in vec4 appearance;
flat in float pulse;
flat in float rippleGain;
flat in float solarVisibility;
flat in float faceVariant;
flat in float sourceGlass;
flat in float showcaseBody;
flat in float showcaseHalo;
flat in float vStarTipDp;
uniform bool glassStars;
uniform highp int glassPaletteOverride;
uniform float starFaceOpacity;
uniform float mirror;
uniform sampler2D diamondBody,diamondGlow,specialGemBody,specialGemGlow;
uniform sampler2D gemBand15,gemBand10,gemBand5,gemBand3;
uniform float animationTime;
uniform vec4 gemLightingCommon,gemLightingObsidian;
uniform vec3 specialFarLodTint[6];
uniform vec3 cameraRight,cameraUp,cameraForward;
uniform vec2 projectionScale;
uniform float lensBlend;
uniform vec4 worldRotation;
uniform vec4 m45Light,m45Veil,m45Placement;
uniform sampler2D m45Plate;
uniform bool lightAppearance;
uniform sampler2D backgroundSprite,focusSprite,scatterSprite;
uniform vec4 meteorTiming;
out vec4 fragColor;
vec3 linearize(vec3 c) { return mix(pow((c+.055)/1.055,vec3(2.4)),c/12.92,lessThanEqual(c,vec3(.04045))); }
vec3 web(vec3 c) { return linearize(linearize(c/255.0)); }
mediump vec3 hue(mediump vec3 c) { mediump float m=max(max(c.r,c.g),c.b); return m>1.0?c/mix(1.0,m,.82):c; }
vec3 core(float style) {
    if(style<.5) return web(vec3(214,229,248)); if(style<1.5) return web(vec3(242,230,200));
    if(style<2.5) return web(vec3(243,214,226)); if(style<3.5) return web(vec3(221,210,238)); return web(vec3(207,233,220));
}
vec3 tip(float style) {
    if(style<.5) return web(vec3(155,186,226)); if(style<1.5) return web(vec3(217,189,134));
    if(style<2.5) return web(vec3(216,159,184)); if(style<3.5) return web(vec3(172,151,207)); return web(vec3(147,198,172));
}
// iOS StarrySkyComposite.h glassStarCore / glassStarTip by palette slot.
vec3 glassStarCore(float slot) {
    if(slot<.5) return web(vec3(221,210,238)); if(slot<1.5) return web(vec3(242,230,200));
    if(slot<2.5) return web(vec3(214,229,248)); if(slot<3.5) return web(vec3(207,233,220)); return web(vec3(242,216,224));
}
vec3 glassStarTip(float slot) {
    // iOS StarrySkyComposite.h: purple/yellow/blue/green/pink tips.
    if(slot<.5) return web(vec3(172,151,207)); if(slot<1.5) return web(vec3(217,189,134));
    if(slot<2.5) return web(vec3(155,186,226)); if(slot<3.5) return web(vec3(147,198,172)); return web(vec3(217,156,174));
}
float max3(float a,float b,float c){return max(a,max(b,c));}
vec4 diamondAtlasExpand(vec4 c){return vec4(c.rgb/max(1.0-max3(c.r,c.g,c.b),0.001),c.a);}
vec3 starrySpecialGemACES(vec3 color) {
    const mat3 inputMatrix = mat3(
        vec3(0.59719, 0.07600, 0.02840),
        vec3(0.35458, 0.90834, 0.13383),
        vec3(0.04823, 0.01566, 0.83777));
    const mat3 outputMatrix = mat3(
        vec3(1.60475, -0.10208, -0.00327),
        vec3(-0.53108, 1.10813, -0.07276),
        vec3(-0.07367, -0.00605, 1.07602));
    color = inputMatrix * (max(color, 0.0) / 0.6);
    vec3 a = color * (color + 0.0245786) - 0.000090537;
    vec3 b = color * (0.983729 * color + 0.4329510) + 0.238081;
    return clamp(outputMatrix * (a / b), 0.0, 1.0);
}
vec3 specialGemBandTint(sampler2D band, float slot, vec2 xy) {
    vec2 uv = clamp(xy, vec2(-59.5, -44.5), vec2(59.5, 44.5)) / 128.0 + 0.5;
    uv.x = (slot + uv.x) / 6.0;
    vec3 rgb = textureLod(band, uv, 0.0).rgb;
    return rgb / max((rgb.r + rgb.g + rgb.b) / 3.0, 1.0 / 255.0);
}
float farLodArm(vec2 q, float ang, float len, float w0, float pix) {
    vec2 d = vec2(cos(ang), sin(ang));
    float a = dot(q, d);
    float t = a / max(len, 1e-3);
    if (t <= 0.0 || t >= 1.0) return 0.0;
    float perp = abs(q.x * d.y - q.y * d.x);
    float hw = w0 * (1.0 - t);
    float f = 1.6 * pix;
    float cov = max(min(perp + 0.5 * f, hw) - max(perp - 0.5 * f, -hw), 0.0) / f;
    float along = t < 0.25 ? mix(0.9, 0.35, t / 0.25) : 0.35 * (1.0 - t) / 0.75;
    return min(cov, 1.0) * along;
}
vec3 specialGemFarLod(vec2 bodyQ, int slot, float time, float pix) {
    float spikeLen = 1.18;
    float S = spikeLen / 0.47;
    float r = length(bodyQ);
    float rc = r / (0.16 * S);
    float core = rc < 0.35 ? mix(1.0, 0.65, rc / 0.35) : mix(0.65, 0.0, clamp((rc - 0.35) / 0.65, 0.0, 1.0));
    float halo = 0.12 * exp(-r / (0.1 * S));
    float w0 = 0.052 * S;
    float sp = 0.0;
    for (int k = 0; k < 4; k++) {
        sp += farLodArm(bodyQ, float(k) * 1.5707963, spikeLen, w0, pix);
    }
    float v = min(core + halo + sp, 1.0);
    float coreF = 1.0 - smoothstep(0.0, 0.34 * S, r);
    vec3 colA = specialFarLodTint[slot];
    vec3 colB = vec3(0.718, 0.839, 1.0);
    vec3 tint = mix(colB, colA, 0.72);
    tint = mix(tint, vec3(1.0), coreF * 0.45);
    float phase = float(slot) * 1.37;
    float tw = 0.88 + 0.12 * sin(time * (1.1 + fract(phase) * 0.8) + phase * 7.0);
    vec3 col = tint * v * tw;
    float m = max(max(col.r, col.g), col.b);
    return (m > 1.0) ? col / mix(1.0, m, 0.82) : col;
}
// GLSL leaves reversed smoothstep edges undefined; use 1-smoothstep to match Metal.
float falling(float edge,float value) { return 1.0-smoothstep(0.0,edge,value); }
vec3 viewDirection() {
    vec2 point = ndc * projectionScale;
    float r2 = dot(point, point);
    float a = 1.0 + lensBlend;
    float z = (-r2 * lensBlend + a * sqrt(a * a + r2 * (1.0 - lensBlend * lensBlend))) / (r2 + a * a);
    vec2 xy = point * (lensBlend + z) / a;
    return cameraForward * z + cameraRight * xy.x + cameraUp * xy.y;
}
vec3 rotateByInverse(vec3 v, vec4 q) {
    return v + 2.0 * cross(q.xyz, cross(q.xyz, v) - q.w * v);
}
vec2 pleiadesUV(vec3 ray, vec4 rotation, vec4 placement) {
    vec3 v = rotateByInverse(rotateByInverse(ray, rotation), placement);
    float ra = atan(-v.x, -v.z);
    float dec = asin(clamp(v.y, -1.0, 1.0));
    vec2 degreesFromCenter = vec2(ra * 57.29577951 - 56.85, dec * 57.29577951 - 24.12);
    return 0.5 + degreesFromCenter * vec2(0.913, 1.0) / (3.0 * 3.1);
}
vec3 pleiadesVeil(vec2 uv, float brightness, float detail, vec4 controls) {
    if (textureSize(m45Plate, 0).x != 1024) return vec3(0.0);
    float r = length(uv - 0.5);
    float reach = 0.37 * max(0.25, controls.y);
    float fade = (1.0 - smoothstep(0.41, 0.495, r)) * (1.0 - smoothstep(0.52 * reach, 1.18 * reach, r));
    float measured = texture(m45Plate, uv).r;
    float coarse = textureLod(m45Plate, uv, 5.0).r;
    float structure = clamp(coarse + (measured - coarse) * controls.z, 0.0, 1.0);
    float luminance = pow(structure, 2.22) * (0.058 + 0.062 * detail);
    vec3 blue = mix(vec3(0.105, 0.205, 0.76), vec3(0.33, 0.51, 1.0), structure);
    float y = dot(blue, vec3(0.2126, 0.7152, 0.0722));
    return max(vec3(0.0), mix(vec3(y), blue, controls.w)) * (luminance * fade * controls.x * brightness);
}
vec3 pleiadesPoint(vec2 p, float brightness, float detail, float pixel, vec4 controls) {
    float r2 = dot(p, p);
    float r = sqrt(r2);
    float bright = smoothstep(0.85, 1.84, brightness);
    float radius = mix(0.158, 0.088, detail) * mix(0.75, 1.0, bright);
    radius = max(0.74 * pixel, min(radius, 6.0 * pixel));
    float aa = 0.65 * pixel;
    float core = 1.0 - smoothstep(radius - aa, radius + aa, r);
    float shoulder = exp(-r2 / (3.75 * radius * radius));
    float falloff = 1.0 - smoothstep(0.52, 1.0, r);
    float spread = max(0.25, controls.z);
    float hr = r / spread;
    float halo = (0.30 * exp(-hr * 5.0) + 0.057 * exp(-r2 / (spread * spread) * 3.1))
        * (1.0 - smoothstep(0.52, 1.0, hr));
    float rayDistance = abs(abs(p.x) - abs(p.y)) * 0.707107;
    float lineWidth = max(0.004, 0.56 * pixel);
    float diffraction = exp(-rayDistance * rayDistance / (lineWidth * lineWidth))
                      * exp(-r * 3.8) * falloff * bright * min(1.0, 0.012 / lineWidth);
    vec3 white = vec3(0.91, 0.965, 1.0);
    vec3 blue = vec3(0.17, 0.335, 1.0);
    vec3 radiance = white * (core * 0.93 * controls.x + diffraction * 0.15 * controls.w)
                  + blue * (shoulder * 0.22 + halo * mix(0.115, 1.12, bright)) * controls.y;
    float visible = mix(mix(0.29, 0.68, detail), 1.0, smoothstep(0.62, 1.15, brightness));
    return radiance * brightness * visible;
}
void main() {
    vec2 p=ndc*projectionScale;
    // The camera basis (including its mirror) is orthonormal and cameraRight is horizontal.
    float rayY = (cameraForward.y + cameraUp.y * p.y) * inversesqrt(1.0 + dot(p,p));
#ifdef METEOR
    float clearance=rayY-.004;
    mediump float mask=smoothstep(0.0,max(fwidth(clearance)*1.5,.0025),clearance);
    if(mask<=0.0) discard;
    float along=shape.x,across=shape.y;
    mediump float taper=1.0-clamp(along/max(shape.z,.0001),0.0,1.0);
    mediump float width=.16+.84*pow(taper,.7);
    mediump float tail=exp(-across*across/(width*width)*2.0)*pow(taper,1.8)*smoothstep(-.8,.8,along);
    mediump float head=exp(-(along*along+across*across)/(1.25*1.25));
    mediump vec3 color=lightAppearance?vec3(1):web(vec3(236,231,255));
    fragColor=vec4(color*(tail*.9+head*1.9)*meteorTiming.w*shape.w*mask,1);
#elif defined(LINE)
    mediump float mask=smoothstep(0.0,max(fwidth(rayY)*1.5,.0025),rayY);
    if(mask<=0.0) discard;
    // Light: pre-grade #E7F5FE so the composite shows pale cyan-white #B9E8FF (iOS constellationLineColor).
    mediump vec3 color=(lightAppearance ? web(vec3(231,245,254)) : web(vec3(179,169,240)));
    float coverage = clamp(shape.y + .5 - abs(shape.x), 0.0, 1.0);
    fragColor=vec4(color*appearance.w*mask,mask*coverage);
#elif defined(LINE_GROWTH_EFFECT)
    mediump float mask=smoothstep(0.0,.0025,rayY);
    if(mask<=0.0) discard;
    float radius=length(local);
    mediump float intensity;
    if(shape.y<0.0) {
        intensity=(2.6*exp(-radius*radius*60.0)+.9*exp(-radius*radius*9.0)+.25*exp(-radius*radius*2.5))*shape.x;
    } else {
        mediump float age=shape.y;
        mediump float ringRadius=mix(.18,.92,1.0-(1.0-age)*(1.0-age));
        float band=(radius-ringRadius)/.07;
        intensity=(exp(-band*band)*1.6+exp(-radius*radius*30.0)*1.2*(1.0-age))*(1.0-age)*(1.0-age*.3);
    }
    intensity*=shape.z*mask*(1.0-smoothstep(0.72,1.0,radius));
    if(intensity<=.0005) discard;
    mediump vec3 lineColor=(lightAppearance ? web(vec3(231,245,254)) : web(vec3(179,169,240)));
    mediump vec3 color=mix(lineColor,vec3(1.0),shape.y<0.0?.8:.5);
    fragColor=vec4(color*intensity,clamp(intensity,0.0,1.0)*.6);
#else
    // Compute screen-space derivatives outside every divergent branch (GLSL ES 3.00).
    vec2 localDeriv = fwidth(local);
    float glassPix = max(max(localDeriv.x, localDeriv.y) * 2.0, 1e-4);
    mediump float mask=smoothstep((appearance.x > .5 && appearance.x < 1.5) ? 0.0 : -.002,.004,rayY)*appearance.w;
    if(mask<=0.0) discard;
    float kind=appearance.x,brightness=appearance.z;
    if (kind > 3.5) {
        // Compute derivatives before any conditional discard in GLSL ES 3.00.
        float detail = 1.0 - smoothstep(0.16, 0.56, projectionScale.y);
        float pixel = max(fwidth(local.x), 0.00001);
        vec3 clusterColor;
        if (kind < 4.5) {
            vec2 clusterUv = pleiadesUV(viewDirection(), worldRotation, m45Placement);
            clusterColor = pleiadesVeil(clusterUv, brightness, detail, m45Veil);
        } else {
            float clusterExtent = max(1.0, m45Light.z);
            if (dot(local, local) >= clusterExtent * clusterExtent) discard;
            clusterColor = pleiadesPoint(local, brightness, detail, pixel, m45Light) * pulse;
        }
        mediump float alpha = clamp(mask, 0.0, 1.0) * solarVisibility;
        fragColor = vec4(max(clusterColor, 0.0) * alpha, 0.0);
        return;
    }
    bool constellation=kind>.5&&kind<1.5;
    bool classic=constellation&&sourceGlass<.5;
    vec2 texLocal=constellation?local*(classic?1.65:2.0):local;
    vec2 uv=texLocal*.5+.5;
    vec3 tex;
    float coverage=0.0;
    mediump vec3 faceGlow=vec3(0);
    float spFarLod = 1.0 - smoothstep(7.0, 12.0, vStarTipDp);
    bool hasSpecialAtlas = textureSize(specialGemBody, 0).x >= 6 * 256;
    if(classic) tex=texture(focusSprite,uv).rgb;
    else if(kind>1.5&&kind<2.5) tex=texture(scatterSprite,uv).rgb;
    else if(constellation) {
        // OpenGL atlas has bottom-up rows; reflect only the water copy.
        vec2 faceUv=vec2(texLocal.x,texLocal.y*mirror)*.5+.5;
        vec2 glowUv=vec2(local.x,local.y*mirror)*.5+.5;
        if(faceVariant >= 4.5) {
            if (spFarLod < 1.0 && hasSpecialAtlas) {
                float spTile = clamp(floor(faceVariant - 5.0 + 0.5), 0.0, 5.0);
                float spTilePx = float(textureSize(specialGemBody, 0).y);
                faceUv.x = (clamp(faceUv.x, 0.5 / spTilePx, 1.0 - 0.5 / spTilePx) + spTile) / 6.0;
                vec4 face = texture(specialGemBody, faceUv, -0.25);
                tex = face.rgb; coverage = face.a;
                float spGlowPx = float(textureSize(specialGemGlow, 0).y);
                glowUv.x = (clamp(glowUv.x, 0.5 / spGlowPx, 1.0 - 0.5 / spGlowPx) + spTile) / 6.0;
                faceGlow = texture(specialGemGlow, glowUv).rgb;
            } else {
                tex = vec3(0.0); coverage = 0.0; faceGlow = vec3(0.0);
            }
        } else {
            float bodyTilePx = float(textureSize(diamondBody, 0).y);
            faceUv.x=(clamp(faceUv.x,0.5/bodyTilePx,1.0-0.5/bodyTilePx)+faceVariant)/5.0;
            // Dynamic atlas is linear HDR stored compressed; expand after sampling.
            vec4 face=diamondAtlasExpand(texture(diamondBody,faceUv,-1.0));
            tex=face.rgb;coverage=face.a;
            float glowTilePx = float(textureSize(diamondGlow, 0).y);
            glowUv.x=(clamp(glowUv.x,0.5/glowTilePx,1.0-0.5/glowTilePx)+faceVariant)/5.0;
            faceGlow=texture(diamondGlow,glowUv).rgb;
        }
    } else tex=texture(backgroundSprite,uv).rgb;
    if(any(greaterThan(abs(texLocal),vec2(1)))) { tex=vec3(0); coverage=0.0; }
    if(any(greaterThan(abs(local),vec2(1.0)))) { faceGlow=vec3(0.0); }
    mediump vec3 color;
    if(kind<.5) color=tex*linearize(vec3(.86,.92,1))*min(brightness*pulse,.45);
    else if(classic) {
        mediump float coreFactor=1.0-smoothstep(0.0,.34,length(texLocal)*.5);
        mediump vec3 gem=mix(tip(appearance.y),core(appearance.y),coreFactor);
        color=hue(tex*gem*brightness)*pulse;
        vec2 haloLocal=texLocal/(lightAppearance?1.0:.7);
        mediump float radialWindow=1.0-smoothstep(0.55,1.0,length(local));
        color+=hue(gem*brightness)*exp(-dot(haloLocal,haloLocal)*1.35)*mix(.02,.14,smoothstep(.55,1.45,pulse))*radialWindow;
    }
    else if(constellation && faceVariant >= 4.5 && (spFarLod >= 1.0 || hasSpecialAtlas)) {
        float gemBreath = 1.0125 * (1.0 + 0.045 * sin(animationTime * 6.28318530718 * 60.0 / 124.0));
        faceGlow *= (1.0 - smoothstep(0.76, 1.0, length(local)));
        vec3 spLinear = (mirror < 0.0)
            ? faceGlow * showcaseHalo * showcaseBody
            : (tex + faceGlow * showcaseHalo) * showcaseBody;
        color = starrySpecialGemACES(spLinear) * starFaceOpacity;
        if (abs(faceVariant - 6.0) > 0.25 && spFarLod < 1.0) {
            vec4 preset = (faceVariant >= 9.5) ? gemLightingObsidian : gemLightingCommon;
            vec2 body = texLocal / 0.52;
            vec2 xy = body * vec2(12.66, mirror < 0.0 ? 12.66 : -12.66);
            float d2 = dot(xy, xy);
            float slot = clamp(floor(faceVariant - 5.0 + 0.5), 0.0, 5.0);
            vec3 glow = specialGemBandTint(gemBand15, slot, xy) * (85.0 * exp(-d2 / 1050.0))
                      + specialGemBandTint(gemBand10, slot, xy * 1.5) * (176.0 * exp(-d2 / 238.0))
                      + specialGemBandTint(gemBand5, slot, xy * 1.3) * (323.0 * exp(-d2 / 40.0))
                      + specialGemBandTint(gemBand3, slot, xy) * (248.0 * exp(-d2 / 9.0));
            if (preset.x > 0.0) {
                vec3 hueTint = specialGemBandTint(gemBand15, slot, xy * 0.60);
                vec3 flatGlow = hueTint * (104.0 * exp(-d2 / 675.0) + 206.0 * exp(-d2 / 112.0));
                vec3 styled = mix(glow, flatGlow, 0.74) * (preset.w > 0.5 ? 0.85 : 1.0);
                glow = mix(glow, styled, clamp(preset.x, 0.0, 1.0));
            }
            glow *= preset.y;
            glow = clamp(glow * gemBreath / (3.0 * 255.0), 0.0, 1.0);
            // Match the 2.1x backlight margin and feather radially to zero before the quad edge so
            // neither normal frames nor 4x ripple expansion can produce a square cutoff or size jump.
            glow *= (1.0 - smoothstep(1.35, 2.08, length(local)));
            if (any(greaterThan(abs(local), vec2(2.1)))) glow = vec3(0.0);
            float uncovered = 1.0 - clamp(coverage, 0.0, 1.0);
            vec3 sky = lightAppearance ? vec3(0.20, 0.48, 0.87) : vec3(0.073, 0.094, 0.22);
            vec3 lift = linearize(sky + (1.0 - sky) * glow) - linearize(sky);
            vec3 behind = max(lift, 0.0) * uncovered * starFaceOpacity * showcaseBody;
            color += min(behind, max(1.0 - color, 0.0)) * (mirror < 0.0 ? 0.25 : 1.0);
        }
        if (spFarLod > 0.002) {
            int spIdx = int(clamp(floor(faceVariant - 5.0 + 0.5), 0.0, 5.0));
            vec2 bodyQ = texLocal / 0.52;
            float pix = max(max(localDeriv.x, localDeriv.y) * (2.0 / 0.52), 1e-4);
            vec3 farCol = specialGemFarLod(bodyQ, spIdx, animationTime, pix) * starFaceOpacity * showcaseHalo;
            color = mix(color, farCol, spFarLod);
            coverage = mix(coverage, 0.0, spFarLod);
        }
        coverage = (mirror < 0.0) ? 0.0 : clamp(coverage, 0.0, 1.0) * starFaceOpacity * showcaseBody;
    }
    else if(constellation) {
        // iOS home sky: atlas already holds finished glass (soft-clip + lift); only the
        // halo twinkles. Never flatten facets toward a mean color during the breath.
        mediump vec3 glassCore = glassStarCore(faceVariant);
        mediump vec3 glassTip = glassStarTip(faceVariant);
        vec3 body = max(tex / max(coverage, .0001), 0.0);
        mediump float haloRadius = length(local) * (.46 / 1.2) / (.834 * .7 / 1.4);
        mediump float glowRadialWindow = 1.0 - smoothstep(0.76, 1.0, length(local));
        mediump float edge = max(1.0 - haloRadius, 0.0) * glowRadialWindow;
        mediump float halo = (exp(-6.0 * haloRadius) + .5 * exp(-3.0 * haloRadius)) * edge * edge;
        mediump vec3 gem = mix(glassTip, glassCore, falling(.34, haloRadius * 1.2));
        mediump vec3 tint = mix(gem, vec3(1), .25) * linearize(vec3(183,214,255) / 255.0);
        mediump float bodyCoverage = clamp(coverage, 0.0, 1.0) * showcaseBody;
        float glassFarLod = 1.0 - smoothstep(8.5, 17.0, vStarTipDp);
        if (glassFarLod > 0.002) {
            // Soften dark crystal alpha at far zoom so it does not absorb bright sky background.
            bodyCoverage = mix(bodyCoverage, bodyCoverage * 0.25, glassFarLod);
        }
        mediump float glowOverBody = 1.0 - .8 * bodyCoverage;
        faceGlow *= glowRadialWindow;
        color = (body * bodyCoverage + faceGlow * glowOverBody * showcaseHalo) * starFaceOpacity;
        coverage = (mirror < 0.0) ? mix(bodyCoverage * starFaceOpacity, 0.0, glassFarLod) : bodyCoverage * starFaceOpacity;
        color += tint * halo * 1.92 * max(1.0 + (pulse - 1.0) * .35, 0.0) * starFaceOpacity * showcaseHalo * (1.0 - coverage) * (1.0 + 0.55 * glassFarLod);
        if (glassFarLod > 0.002) {
            float spikeLen = 1.05;
            float S = spikeLen / 0.47;
            float r = length(texLocal);
            float rc = r / (0.16 * S);
            float spCore = rc < 0.35 ? mix(1.0, 0.65, rc / 0.35) : mix(0.65, 0.0, clamp((rc - 0.35) / 0.65, 0.0, 1.0));
            float spHalo = 0.14 * exp(-r / (0.11 * S));
            float w0 = 0.052 * S;
            float sp = 0.0;
            for (int k = 0; k < 4; k++) {
                sp += farLodArm(texLocal, float(k) * 1.5707963, spikeLen, w0, glassPix);
            }
            float v = min(spCore + spHalo + sp, 1.0) * glowRadialWindow;
            float coreF = 1.0 - smoothstep(0.0, 0.34 * S, r);
            vec3 spTint = mix(glassTip, glassCore, 0.45);
            spTint = mix(spTint, vec3(1.0), coreF * 0.65);
            float tw = 0.90 + 0.10 * sin(animationTime * (1.1 + fract(faceVariant * 0.73) * 0.8) + faceVariant * 5.7);
            vec3 sparkle = spTint * v * tw * (mirror < 0.0 ? 0.45 : 1.0) * starFaceOpacity * showcaseHalo;
            float m = max(max(sparkle.r, sparkle.g), sparkle.b);
            if (m > 1.0) sparkle /= mix(1.0, m, 0.82);
            color += sparkle * glassFarLod;
        }
    }
    else if(kind<2.5) {
        // Match iOS scatter gems: preserve blue facets instead of clipping the whole sprite white.
        mediump float coreFactor=falling(.34,length(local)*.5);
        mediump vec3 gem=mix(web(vec3(168,196,232)),web(vec3(238,245,255)),coreFactor);
        color=hue(tex*gem*brightness)*pulse;
        mediump float halo=pow(falling(.5,length(local)*.5),2.2);
        color+=web(vec3(168,196,232))*halo*smoothstep(.70,1.30,pulse)*brightness*.10;
    }
    else color=tex*(vec3(207,226,255)/255.0)*brightness*pulse;
    // The flat gain is exactly 1 outside a reward wave. Keep its halo work
    // off the normal sky path; all fragments of a star take the same branch.
    if(rippleGain>1.0) {
        color*=clamp(rippleGain,1.0,1.8);
        mediump float received=clamp((rippleGain-1.0)/.8,0.0,1.0);
        vec2 haloLocal=(constellation && !classic) ? local * 1.4 : local;
        mediump float softHalo=exp(-dot(haloLocal,haloLocal)*.45)*(1.0-smoothstep(2.5,4.0,length(haloLocal)))*(1.0-smoothstep(2.5,4.0,length(local)));
        mediump vec3 haloTint=(constellation && !classic) ? glassStarCore(faceVariant) : (constellation ? core(appearance.y) : linearize(vec3(.86,.92,1)));
        color+=mix(haloTint,vec3(1),.35)*softHalo*received*.46;
    }
    // Classic/scatter gems stay HDR and additive through scene bloom, like iOS.
    // A local tone-map here flattens their bright/dim phases and clips halo energy.
    mediump float alpha = clamp(mask,0.0,1.0) * solarVisibility;
    fragColor=vec4(max(color,0.0)*alpha,coverage*alpha);
#endif
}
