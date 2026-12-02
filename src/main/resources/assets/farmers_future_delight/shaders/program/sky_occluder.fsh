#version 120

uniform vec2 OcclusionAngles;
varying vec3 viewDirection;

void main() {
    vec3 worldDirection = normalize(viewDirection * mat3(gl_ModelViewMatrix));
    float fragmentAngle = degrees(asin(clamp(worldDirection.y, -1.0, 1.0)));
    float alpha = 1.0 - smoothstep(OcclusionAngles.y, OcclusionAngles.x, fragmentAngle);
    gl_FragColor = vec4(gl_Fog.color.rgb, alpha);
}
