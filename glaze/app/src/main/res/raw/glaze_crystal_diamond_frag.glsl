in vec3 vNormal,vView,vLocal,vBarycentric;
flat in vec3 vLocalNormal,vEdgeMask,vFaceNormal;
flat in int vTriangle;
out vec4 fragColor;

#ifdef ATLAS_FINISH
// iOS diamondAtlasSample: soft-clip each ray before averaging.
vec3 diamondAtlasSample(CrystalStarOut s, vec2 offset) {
    s.local += dFdx(s.local) * offset.x + dFdy(s.local) * offset.y;
    s.view += dFdx(s.view) * offset.x + dFdy(s.view) * offset.y;
    vec3 color = artFacet.x < 0.999 ? diamondTrace(s) : vec3(0.0);
    vec4 shaded = diamondAppearance(s, color);
    return glassStarSoftClip(shaded.rgb / max(shaded.a, 0.0001));
}
#endif

void main() {
    if(dot(vFaceNormal,vView)>=0.0) discard;
    CrystalStarOut s=CrystalStarOut(vNormal,vView,vLocal,vLocalNormal,vBarycentric,vEdgeMask);
#ifdef ATLAS_FINISH
    // Temporarily disable ATLAS_FINISH home-look inside diamondAppearance samples by
    // reconstructing soft-clip + lift + compress like starryAtlasCrystalStarFragment.
    float alpha = cameraPosition.w * mix(1.0, artRim.z, artFacet.x);
    vec3 clipped = 0.25 * (
        diamondAtlasSample(s, vec2(-0.125, -0.375)) +
        diamondAtlasSample(s, vec2(0.375, -0.125)) +
        diamondAtlasSample(s, vec2(-0.375, 0.125)) +
        diamondAtlasSample(s, vec2(0.125, 0.375)));
    vec3 look = glassStarLift(clipped, uint(clamp(emission.x, 0.0, 4.0)));
    fragColor = diamondAtlasCompress(vec4(look * alpha, alpha));
#else
    fragColor = diamondAppearance(s, opticalLight(s));
#endif
}
