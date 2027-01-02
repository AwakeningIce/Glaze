#version 300 es
precision highp float;
uniform vec3 cameraRight,cameraUp,cameraForward;
uniform vec4 cameraPosition,centerAndRadius,glowColor,material,glass,core,halo;
uniform vec2 projectionScale;
uniform mat3 orientation;
uniform float facingPass;
in vec2 local;
out vec4 fragColor;
void main() {
 float d=dot(local,local);float glow=exp(-d*1.2)*(1.0-smoothstep(1.9*.75,1.9,sqrt(d)));
 // Additive light has no surface coverage. The resolved flight texture is later
 // composited with premultiplied alpha; opaque alpha here would mask the sky
 // with the halo quad, including the pixels where its glow is already zero.
 fragColor=vec4(halo.rgb*halo.w*glow*cameraPosition.w,0.0);
}
