#version 300 es
precision highp float;

uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec4 cameraPosition, centerAndRadius;
uniform vec2 projectionScale; // x: tanHalfH, y: tanHalfV
uniform vec2 lensParams;      // x: lensBlend, y: lensShiftY
uniform mat3 orientation;

layout(location = 0) in vec3 position;
layout(location = 1) in vec3 normal;
layout(location = 2) in vec3 faceNormal;

out vec3 vView;
out vec3 vLocal;
flat out vec3 vLocalNormal;
flat out vec3 vFaceNormal;

void main() {
    vec3 world = centerAndRadius.xyz + orientation * position * centerAndRadius.w;
    vec3 relative = world - cameraPosition.xyz;
    vec3 cam = vec3(
        dot(relative, cameraRight),
        dot(relative, cameraUp),
        dot(relative, cameraForward)
    );
    float cameraDistance = length(relative);
    float blend = lensParams.x;
    float w = (cam.z + blend * cameraDistance) / (1.0 + blend);

    vView = relative;
    vLocal = position;
    vLocalNormal = normal;
    vFaceNormal = orientation * faceNormal;
    gl_Position = vec4(
        cam.x / projectionScale.x,
        cam.y / projectionScale.y + lensParams.y * w,
        0.5 * w,
        w
    );
}
