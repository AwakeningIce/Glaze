#version 300 es
precision highp float;
uniform vec3 cameraRight,cameraUp,cameraForward;
uniform vec4 cameraPosition,centerAndRadius,glowColor,material,glass,core,halo;
uniform vec2 projectionScale;
uniform mat3 orientation;
uniform float facingPass;
out vec2 local;
void main() {
 vec2 corners[4]=vec2[4](vec2(-1,-1),vec2(1,-1),vec2(-1,1),vec2(1,1));
 local=corners[gl_VertexID]*1.9;
 vec3 relative=centerAndRadius.xyz-cameraPosition.xyz;float depth=dot(relative,cameraForward);
 vec2 center=vec2(dot(relative,cameraRight),dot(relative,cameraUp))/(depth*projectionScale);
 gl_Position=depth<=.001?vec4(2,2,1,1):vec4(center+local*centerAndRadius.w/depth/projectionScale,.5,1);
}
