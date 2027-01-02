#version 300 es
precision highp float;
layout(location=0) in vec4 directionAndRadius;
layout(location=1) in vec4 particleAppearance;
uniform vec3 cameraForward,cameraRight,cameraUp;
uniform vec4 worldRotation;
uniform vec2 projectionScale,viewport,glow;
uniform float lensBlend;
uniform float mirror;
out vec2 local,ndc;
flat out vec4 appearance;
vec3 rotateDirection(vec3 p) { return p+2.0*cross(worldRotation.xyz,cross(worldRotation.xyz,p)+worldRotation.w*p); }
vec3 haloProfile(float kind) { return kind<.5?vec3(.24,.01,.025):(kind<1.5?vec3(.95,.26,.5):(kind>2.5?vec3(1.25,.08,.12):vec3(2.6,.55,.85))); }
void main() {
    vec2 corners[4]=vec2[4](vec2(-1,-1),vec2(1,-1),vec2(-1,1),vec2(1,1));
    vec3 d=rotateDirection(normalize(directionAndRadius.xyz));float depth=dot(d,cameraForward);
    appearance=particleAppearance;
    float sigma=haloProfile(appearance.z).x*sqrt(clamp(glow.x,.25,1.0));
    local=corners[gl_VertexID]*(appearance.z>3.5?2.5:max(appearance.z<.5?1.5:1.0,3.0*sigma));
    ndc=vec2(2);gl_Position=vec4(2,2,1,1);
    float minDepth = 0.001 * (1.0 - lensBlend) - 0.35 * lensBlend;
    float denom = depth + lensBlend * length(d);
    if (depth <= minDepth || denom <= 0.001 * (1.0 + lensBlend) || appearance.x <= .001) return;
    vec2 center = vec2(dot(d, cameraRight), dot(d, cameraUp)) * ((1.0 + lensBlend) / denom) / projectionScale;
    float radius=max(directionAndRadius.w*viewport.y/projectionScale.y,.45);
    float angle=appearance.y*mirror;
    vec2 oriented=mat2(cos(angle),sin(angle),-sin(angle),cos(angle))*local;
    ndc=center+oriented*radius*2.0/viewport;
    gl_Position=vec4(ndc,0,1);
}
