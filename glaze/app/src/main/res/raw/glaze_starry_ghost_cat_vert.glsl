#version 300 es
precision highp float;
uniform vec3 cameraForward;
uniform vec3 cameraRight;
uniform vec3 cameraUp;
uniform vec2 projectionScale;
uniform vec4 footAndSize;
uniform vec3 rightAndAspect;
uniform bool reflected;
uniform bool facesRight;
out vec2 uv;
void main() {
    vec2 corners[4] = vec2[4](vec2(-.5,0),vec2(.5,0),vec2(-.5,1),vec2(.5,1));
    vec2 coordinates[4] = vec2[4](vec2(1,1),vec2(0,1),vec2(1,0),vec2(0,0));
    vec2 corner = corners[gl_VertexID];
    vec3 point = footAndSize.xyz + vec3(rightAndAspect.x,0,rightAndAspect.y)*corner.x*footAndSize.w*rightAndAspect.z
        + vec3(0,corner.y*footAndSize.w,0);
    vec3 direction = point - vec3(0,reflected ? -2.0 : 2.0,.01);
    float depth = dot(direction,cameraForward);
    vec2 projected = vec2(dot(direction,cameraRight),dot(direction,cameraUp)) / max(depth*projectionScale,vec2(.0001));
    gl_Position = depth > .001 ? vec4(projected,.16,1) : vec4(2,2,1,1);
    uv = coordinates[gl_VertexID];
    if(facesRight) uv.x=1.0-uv.x;
}
