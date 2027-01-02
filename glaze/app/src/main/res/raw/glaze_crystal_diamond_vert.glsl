#version 300 es
precision highp float;
uniform vec3 cameraRight,cameraUp,cameraForward;
uniform vec4 cameraPosition,centerAndRadius;
uniform vec2 projectionScale;
uniform mat3 orientation;
layout(location=0) in vec3 position;
layout(location=1) in vec3 normal;
layout(location=2) in vec3 barycentric;
layout(location=3) in vec3 edgeMask;
layout(location=4) in vec3 faceNormal;
out vec3 vNormal,vView,vLocal,vBarycentric;
flat out vec3 vLocalNormal,vEdgeMask,vFaceNormal;
flat out int vTriangle;
void main() {
 vec3 relative=centerAndRadius.xyz+orientation*position*centerAndRadius.w-cameraPosition.xyz;
 float depth=dot(relative,cameraForward);
 vLocalNormal=normal;vNormal=orientation*normal;vView=relative;vLocal=position;
 vBarycentric=barycentric;vEdgeMask=edgeMask;vFaceNormal=orientation*faceNormal;vTriangle=gl_VertexID/3;
 gl_Position=depth<=.001?vec4(2,2,1,1):vec4(dot(relative,cameraRight)/projectionScale.x,dot(relative,cameraUp)/projectionScale.y,.5*depth,depth);
}
