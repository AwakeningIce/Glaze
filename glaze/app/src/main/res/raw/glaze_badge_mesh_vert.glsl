#version 300 es
layout(location=0) in vec3 position;
layout(location=1) in vec3 normal;
layout(location=2) in vec2 textureCoordinate;
uniform mat4 model, projectionView;
out vec3 worldPosition, worldNormal;
out vec2 uv;
void main() {
    vec4 world = model * vec4(position, 1);
    worldPosition = world.xyz;
    worldNormal = mat3(model) * normal;
    uv = textureCoordinate;
    gl_Position = projectionView * world;
}
