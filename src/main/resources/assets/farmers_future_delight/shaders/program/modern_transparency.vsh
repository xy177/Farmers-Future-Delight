#version 120

uniform int Phase;
uniform mat3 ViewToWorld;
uniform bool CylindricalFog;
uniform bool CloudGeometry;
uniform float ChunkVisibility;
varying float EnvironmentalDistance;
varying float RenderDistance;
varying float SectionVisibility;
varying vec4 VertexColor;
varying vec2 AtlasUV;
varying vec2 LightmapUV;

void main() {
    vec4 position = gl_ModelViewMatrix * gl_Vertex;
    vec3 relative = ViewToWorld * position.xyz;
    EnvironmentalDistance = length(position.xyz);
    RenderDistance = CylindricalFog ? max(length(relative.xz), abs(relative.y)) : abs(position.z);
    SectionVisibility = mix(1.0, ChunkVisibility, clamp((EnvironmentalDistance - 16.0) / 16.0, 0.0, 1.0));
    VertexColor = gl_Color;
    AtlasUV = gl_MultiTexCoord0.xy;
    LightmapUV = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    gl_Position = Phase == 3 || CloudGeometry ? gl_Vertex : ftransform();
}
