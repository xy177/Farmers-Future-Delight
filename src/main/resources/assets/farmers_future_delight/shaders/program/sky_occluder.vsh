#version 120

varying vec3 viewDirection;

vec3 unproject(vec2 position, float depth) {
    vec4 point = gl_ProjectionMatrixInverse * vec4(position, depth, 1.0);
    return point.xyz / point.w;
}

void main() {
    vec2 position = gl_Vertex.xy;
    gl_Position = vec4(position, -1.0, 1.0);
    viewDirection = unproject(position, 1.0) - unproject(position, -1.0);
}
