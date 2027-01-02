// Optical and art equations: iOS StarrySkyCrystalShaders.metal / StarrySkyComposite.h @ f85031a.
// stars-v2: shape cube exit + studio environment cube + diamondTrace.
precision highp float;
precision highp int;
precision highp samplerCube;
precision highp sampler2D;
uniform highp samplerCube shapeMap;
uniform highp samplerCube studio;
uniform mat3 orientation;
uniform vec3 cameraRight,cameraUp,cameraForward;
uniform vec4 glass,cameraPosition,centerAndRadius,optics,emission,artFacet,artEdge,artRim,artEnvironment,artPalette,artSeam,artDirection,coreAppearance,glassLook;

// Legacy lighting-frag helpers (BVH path retired; kept so probes still compile).
uniform sampler2D vertexTexture, boundsTexture, trianglesTexture;
uniform int lightingWidth;
uniform int bvhNodeCount, bvhTriangleCount;
struct CrystalStarVertex { vec3 position; vec3 normal; };
vec4 fetchData(sampler2D source,int index) { return texelFetch(source,ivec2(index%1024,index/1024),0); }
CrystalStarVertex vertexAt(int index) { return CrystalStarVertex(fetchData(vertexTexture,index*2).xyz,fetchData(vertexTexture,index*2+1).xyz); }

struct CrystalStarOut { vec3 normal; vec3 view; vec3 local; vec3 localNormal; vec3 barycentric; vec3 edgeMask; };
float sat(float x) { return clamp(x,0.0,1.0); }
const float kCrystalBoundRadiusSquared = 1.03;
const vec3 kCrystalLuma = vec3(0.2126, 0.7152, 0.0722);
const float kStudioBlurLod = 6.0;

float crystalHash(vec3 p) {
    p = fract(p * 0.3183099 + 0.1);
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}
float crystalNoise(vec3 p) {
    vec3 cell = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(mix(crystalHash(cell), crystalHash(cell + vec3(1, 0, 0)), f.x),
            mix(crystalHash(cell + vec3(0, 1, 0)), crystalHash(cell + vec3(1, 1, 0)), f.x), f.y),
        mix(mix(crystalHash(cell + vec3(0, 0, 1)), crystalHash(cell + vec3(1, 0, 1)), f.x),
            mix(crystalHash(cell + vec3(0, 1, 1)), crystalHash(cell + vec3(1, 1, 1)), f.x), f.y),
        f.z
    );
}

vec3 diamondEnvironment(vec3 worldRay, float lod) {
    vec3 ray = vec3(dot(worldRay, cameraRight), dot(worldRay, cameraUp), -dot(worldRay, cameraForward));
    float t = coreAppearance.z;
    float phase = fract(sin(emission.x * 12.9898 + 2.0 * 78.233) * 43758.5453);
    float yaw = t * 0.13 + phase * 6.2832;
    float pitch = 0.35 * sin(t * 0.13 * 0.7 + phase * 12.0);
    ray = vec3(ray.x, cos(pitch)*ray.y - sin(pitch)*ray.z, sin(pitch)*ray.y + cos(pitch)*ray.z);
    ray = vec3(cos(yaw)*ray.x + sin(yaw)*ray.z, ray.y, -sin(yaw)*ray.x + cos(yaw)*ray.z);
    vec3 radiance = textureLod(studio, ray, lod).rgb;
    if (coreAppearance.y > 0.0) {
        radiance += vec3(coreAppearance.y * exp(-dot(radiance, kCrystalLuma) / coreAppearance.y));
    }
    return radiance * optics.z;
}

float crystalSchlick(float cosine, float f0) {
    float m = sat(1.0 - cosine);
    float m2 = m * m;
    return f0 + (1.0 - f0) * m2 * m2 * m;
}
vec3 crystalFilm(float cosine) {
    return 0.6 + 0.4 * cos(6.28318 * (vec3(0.0, 0.33, 0.67) + cosine * 1.4 + 0.1));
}

float crystalTraceExit(vec3 p, vec3 d, out vec3 exitNormal) {
    float pd = dot(p, d);
    float tMax = -pd + sqrt(max(pd * pd - dot(p, p) + kCrystalBoundRadiusSquared, 0.0));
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
        float denominator = dot(s.xyz, d);
        if (denominator > 0.05) t = clamp((s.w - dot(s.xyz, p)) / denominator, ta, tb);
    }
    exitNormal = normalize(s.xyz);
    return t;
}

vec3 diamondTrace(CrystalStarOut s) {
    mat3 rotation = orientation;
    vec3 direction = transpose(rotation) * normalize(s.view);
    vec3 normal = normalize(transpose(rotation) * s.normal);
    if (emission.z != 0.0) {
        vec3 grain = vec3(crystalNoise(s.local * 70.0), crystalNoise(s.local * 70.0 + 7.1),
            crystalNoise(s.local * 70.0 + 13.7)) - 0.5;
        normal = normalize(normal + grain * emission.z);
    }
    float facing = -dot(normal, direction);
    if (facing < 0.05) {
        normal = normalize(normal - direction * (0.05 - facing));
        facing = -dot(normal, direction);
    }
    float ior = max(optics.x, 1.01);
    float dispersion = optics.y;
    float f0 = pow((ior - 1.0) / (ior + 1.0), 2.0);
    float fresnel = sat(crystalSchlick(facing, f0) * glassLook.z);
    vec3 reflection = diamondEnvironment(rotation * reflect(direction, normal), 0.0)
        * mix(vec3(1.0), crystalFilm(facing), glassLook.y);

    vec3 tint = glass.rgb;
    vec3 sigma = -log(clamp(tint, vec3(0.02), vec3(1.0))) * optics.w;
    vec3 d = refract(direction, normal, 1.0 / ior);
    vec3 p = s.local;
    vec3 throughput = vec3(1.0);
    vec3 inner = vec3(0.0);
    int bounces = int(clamp(emission.w, 0.0, 8.0));
    for (int bounce = 0; bounce < 8; ++bounce) {
        if (bounce >= bounces) break;
        vec3 exitNormal;
        float distance = crystalTraceExit(p, d, exitNormal);
        p += d * distance;
        throughput *= exp(-sigma * distance);
        float alignment = dot(exitNormal, d);
        if (alignment < 0.05) exitNormal = normalize(exitNormal + d * (0.05 - alignment));
        vec3 green = refract(d, -exitNormal, ior);
        if (dot(green, green) > 0.0) {
            float exitFresnel = crystalSchlick(dot(green, exitNormal), f0);
            vec3 light;
            if (dispersion > 0.0) {
                vec3 red = refract(d, -exitNormal, ior - dispersion);
                vec3 blue = refract(d, -exitNormal, ior + dispersion);
                if (dot(blue, blue) == 0.0) blue = green;
                light = vec3(diamondEnvironment(rotation * red, 0.0).r,
                             diamondEnvironment(rotation * green, 0.0).g,
                             diamondEnvironment(rotation * blue, 0.0).b);
            } else {
                light = diamondEnvironment(rotation * green, 0.0);
            }
            inner += throughput * (1.0 - exitFresnel) * light;
            throughput *= exitFresnel;
        }
        d = reflect(d, -exitNormal);
    }
    inner += throughput * diamondEnvironment(rotation * d, 0.0);
    float ambient = dot(diamondEnvironment(rotation * normal, kStudioBlurLod), kCrystalLuma);
    inner = mix(inner, tint * (ambient * 1.6 + 0.12), glassLook.x);
    vec3 color = mix(inner, reflection, fresnel);
    color += reflection * fresnel * glassLook.w * smoothstep(1.5, 6.0, dot(reflection, kCrystalLuma));
    return color;
}

vec3 diamondPaletteHue(float h) {
    return clamp(abs(fract(h+vec3(0,2.0/3.0,1.0/3.0))*6.0-3.0)-1.0,0.0,1.0);
}
float diamondSwatchHue(vec3 c) {
    float hi=max(c.r,max(c.g,c.b)), lo=min(c.r,min(c.g,c.b));
    float d=max(hi-lo,0.0001);
    float h=hi==c.r ? (c.g-c.b)/d : (hi==c.g ? 2.0+(c.b-c.r)/d : 4.0+(c.r-c.g)/d);
    return fract(h/6.0+1.0);
}

vec3 referenceCrystal(CrystalStarOut s) {
    vec3 n = normalize(s.normal);
    vec3 localN = normalize(s.localNormal);
    vec3 v = -normalize(s.view);
    float t = coreAppearance.z;
    float azimuth = artDirection.x + 0.2*sin(t*0.065);
    float elevation = artDirection.y;
    vec3 key = normalize(vec3(sin(azimuth)*cos(elevation),sin(elevation),cos(azimuth)*cos(elevation)));
    vec3 fill = normalize(vec3(0.65,-0.45,0.6));
    float lit = pow(sat(dot(n,key)*0.5+0.5),mix(3.0,0.7,artEnvironment.w));
    float fillLit = sat(dot(n,fill)*0.5+0.5);
    float angle = atan(localN.y,localN.x) + artEdge.y*6.283185;
    bool colored = artPalette.y < 0.5;
    vec3 violet = vec3(0.58,0.25,0.93), ice = vec3(0.38,0.78,1.0), mint = vec3(0.28,1.0,0.67);
    if (!colored) violet = mix(vec3(1.0),violet,sat(artSeam.z));
    float hue = fract(angle/6.283185+0.12)*3.0;
    vec3 tint = hue < 1.0 ? mix(violet,ice,hue) : (hue < 2.0 ? mix(ice,mint,hue-1.0) : mix(mint,violet,hue-2.0));
    vec3 base = vec3(0.84,0.94,1);
    if (colored) {
        float mainHue = diamondSwatchHue(max(glass.rgb,vec3(0.001)));
        float adjacentHue = mainHue + 0.045*sin(angle);
        float selectedValue = max(glass.r,max(glass.g,glass.b));
        float selectedSaturation = (selectedValue-min(glass.r,min(glass.g,glass.b)))/max(selectedValue,0.0001);
        float saturation = artPalette.w > 0.5 ? selectedSaturation : 0.48;
        float value = artPalette.w > 0.5 ? selectedValue : 1.0;
        tint = mix(vec3(1.0),diamondPaletteHue(adjacentHue),saturation)*value;
        base = mix(vec3(1.0),diamondPaletteHue(mainHue),artPalette.w > 0.5 ? saturation*0.25 : 0.12)*value;
    }
    tint = mix(vec3(1.0),tint,artEdge.x);
    vec3 facetTint = mix(base,tint,artFacet.w);
    if (colored) {
        float luma = dot(facetTint,vec3(0.2126,0.7152,0.0722));
        facetTint = max(mix(vec3(luma),facetTint,max(artPalette.x,0.0)),vec3(0.0));
    }
    facetTint *= clamp(artPalette.z,0.0,2.0);
    float facing = sat(dot(n,v));
    float facet = mix(1.0,0.22+0.78*lit,artFacet.z);
    vec3 warm = mix(vec3(0.72,0.87,1),vec3(1,0.91,0.75),artDirection.z);
    vec3 environmentTint = mix(vec3(1.0),vec3(0.45,0.72,1),artDirection.w);
    vec3 light = environmentTint*artEnvironment.x + warm*lit*artEnvironment.y
        + vec3(0.55,0.85,1)*fillLit*artEnvironment.z;
    if (colored) light = mix(light,vec3(dot(light,vec3(0.2126,0.7152,0.0722))),0.85);
    vec3 body = facetTint*artFacet.y*facet*light*optics.z;
    body += facetTint*artRim.w*(0.15+0.30*facing);
    float rim = pow(1.0-facing,max(artRim.y,0.5))*artRim.x;
    float outline = pow(abs(s.local.x),2.0/3.0)+pow(abs(s.local.y),2.0/3.0);
    float width = max(artEdge.w,0.003);
    float seam = exp(-pow((outline-1.0)/width,2.0));
    float edgeFacing = pow(abs(v.z),6.0);
    float edge = seam*edgeFacing*artEdge.z;
    vec3 reflected = reflect(-v,n);
    float whiteReflection = pow(sat(dot(reflected,key)),mix(70.0,8.0,artEnvironment.w))*artEnvironment.y*0.65;
    vec3 aa = max(fwidth(s.barycentric),vec3(0.0001));
    vec3 lines = (1.0-smoothstep(vec3(artSeam.y)-aa,vec3(artSeam.y)+aa,s.barycentric))*s.edgeMask;
    float facetSeam = max(lines.x,max(lines.y,lines.z))*artSeam.x;
    return body + vec3(0.90,0.97,1)*(rim+edge+whiteReflection+facetSeam);
}

float max3(float a, float b, float c) { return max(a, max(b, c)); }
vec4 diamondAtlasCompress(vec4 c) {
    return vec4(c.rgb / (1.0 + max3(c.r, c.g, c.b)), c.a);
}
vec4 diamondAtlasExpand(vec4 c) {
    return vec4(c.rgb / max(1.0 - max3(c.r, c.g, c.b), 0.001), c.a);
}
vec3 glassStarWebHex(vec3 hex) {
    vec3 c = hex / 255.0;
    for (int i = 0; i < 2; ++i) c = mix(pow((c + 0.055) / 1.055, vec3(2.4)), c / 12.92, lessThanEqual(c, vec3(0.04045)));
    return c;
}
vec3 glassStarCore(uint slot) {
    if (slot == 0u) return glassStarWebHex(vec3(221.0, 210.0, 238.0));
    if (slot == 1u) return glassStarWebHex(vec3(242.0, 230.0, 200.0));
    if (slot == 2u) return glassStarWebHex(vec3(214.0, 229.0, 248.0));
    if (slot == 3u) return glassStarWebHex(vec3(207.0, 233.0, 220.0));
    return glassStarWebHex(vec3(242.0, 216.0, 224.0));
}
vec3 glassStarSoftClip(vec3 c) {
    float peak = max3(c.r, c.g, c.b);
    if (peak <= 0.7) return c;
    float limit = 0.7 + 0.3 * (1.0 - exp(-(peak - 0.7) / 0.3));
    return mix(c * (limit / peak), vec3(limit), smoothstep(1.0, 4.0, peak) * 0.8);
}
vec3 glassStarLift(vec3 clipped, uint slot) {
    vec3 lift = clamp(glassStarCore(slot) * 0.5, 0.0, 0.95);
    return clipped + lift * (1.0 - min(clipped, 1.0));
}
vec3 glassStarHomeLook(vec3 radiance, uint slot) {
    return glassStarLift(glassStarSoftClip(max(radiance, 0.0)), slot);
}

vec4 diamondAppearance(CrystalStarOut s, vec3 color) {
    color = mix(color, referenceCrystal(s), artFacet.x);
    float facing = sat(abs(dot(normalize(s.normal), normalize(s.view))));
    vec3 emissionTint = mix(vec3(1.0), sqrt(max(glass.rgb, vec3(0.0))), 0.65);
    color += emissionTint * coreAppearance.w * mix(0.35, 1.0, facing);
    float alpha = cameraPosition.w * mix(1.0,artRim.z,artFacet.x);
#ifdef FLIGHT
    vec3 look = glassStarHomeLook(color / max(alpha, 0.0001), uint(clamp(emission.x, 0.0, 4.0)));
    return vec4(look * alpha, alpha);
#else
    // Atlas finishes soft-clip/lift/compress in the fragment (4-ray path).
    return vec4(color * alpha, alpha);
#endif
}


vec3 diamondSurfaceReflection(CrystalStarOut s) {
    vec3 direction=transpose(orientation)*normalize(s.view);
    vec3 normal=normalize(transpose(orientation)*s.normal);
    float cosine=sat(-dot(normal,direction));
    float ior=max(optics.x,1.01);
    float f0=pow((ior-1.0)/(ior+1.0),2.0);
    return vec3(crystalSchlick(cosine,f0))*diamondEnvironment(orientation*reflect(direction,normal),0.0);
}
vec3 opticalLight(CrystalStarOut s) {
    if (artFacet.x >= 0.999) return vec3(0.0);
    return diamondTrace(s);
}
