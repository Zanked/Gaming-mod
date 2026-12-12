#version 150

// Moonlight Park: PS1-style world shader.
// Vertex snapping to the low internal resolution gives the classic "wobbly" polygons.

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 uRes;

out vec4 vColor;
out vec3 vWorld;
out vec3 vNormal;
out float vEmissive;
out float vDist;
out vec2 vUvP;
out vec3 vUvA;   // (uv * w, w): divided in the fragment shader = affine mapping

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    vec4 clip = ProjMat * view;
    if (clip.w > 0.0) {
        vec2 grid = uRes * 0.5;
        vec2 ndc = clip.xy / clip.w;
        ndc = floor(ndc * grid + 0.5) / grid;
        clip.xy = ndc * clip.w;
    }
    gl_Position = clip;
    vColor = Color;
    vWorld = Position;
    vNormal = Normal;
    vEmissive = float(UV2.x) / 240.0;
    vDist = length(view.xyz);
    vUvP = UV0;
    vUvA = vec3(UV0 * clip.w, clip.w);
}
