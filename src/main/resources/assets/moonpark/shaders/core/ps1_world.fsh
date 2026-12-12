#version 150

// Moonlight Park: lighting (lamps + flashlights), fog, affine texture warp and 15-bit dithering.

uniform sampler2D Sampler0;

uniform vec4 uLightPos[16];   // xyz, radius
uniform vec4 uLightCol[16];   // rgb
uniform int uLightCount;
uniform vec4 uSpotPos[4];     // xyz, power (0 = off)
uniform vec4 uSpotDir[4];
uniform vec3 uAmbient;
uniform vec3 uFogColor;
uniform vec2 uFogRange;
uniform int uMode;            // 0 = lit surfaces, 1 = additive glow
uniform float uAffine;
uniform vec3 uTint;

in vec4 vColor;
in vec3 vWorld;
in vec3 vNormal;
in float vEmissive;
in float vDist;
in vec2 vUvP;
in vec3 vUvA;

out vec4 fragColor;

float bayer4(vec2 p) {
    ivec2 i = ivec2(mod(p, 4.0));
    int idx = i.x + i.y * 4;
    float m[16] = float[16](0.0, 8.0, 2.0, 10.0, 12.0, 4.0, 14.0, 6.0, 3.0, 11.0, 1.0, 9.0, 15.0, 7.0, 13.0, 5.0);
    return m[idx] / 16.0;
}

void main() {
    vec2 uvAffine = abs(vUvA.z) > 1e-5 ? vUvA.xy / vUvA.z : vUvP;
    vec2 uv = mix(vUvP, uvAffine, uAffine);
    vec4 tex = texture(Sampler0, uv);
    float fog = smoothstep(uFogRange.x, uFogRange.y, vDist);
    vec3 col;
    if (uMode == 1) {
        float k = vEmissive > 1.03 ? 0.0 : fog;
        col = tex.rgb * vColor.rgb * (1.0 - k);
    } else {
        if (tex.a < 0.5) discard;
        vec3 albedo = tex.rgb * vColor.rgb;
        vec3 n = length(vNormal) > 0.01 ? normalize(vNormal) : vec3(0.0, 1.0, 0.0);
        vec3 light = uAmbient * (0.62 + 0.38 * n.y);
        for (int i = 0; i < 16; i++) {
            if (i >= uLightCount) break;
            vec3 L = uLightPos[i].xyz - vWorld;
            float dist = length(L);
            float att = clamp(1.0 - dist / uLightPos[i].w, 0.0, 1.0);
            att = att * att * (3.0 - 2.0 * att);
            float ndl = max(dot(n, L / max(dist, 0.001)), 0.0) * 0.7 + 0.3;
            light += uLightCol[i].rgb * att * ndl * 1.9;
        }
        for (int i = 0; i < 4; i++) {
            vec4 sp = uSpotPos[i];
            if (sp.w <= 0.0) continue;
            vec3 L = sp.xyz - vWorld;
            float dist = length(L);
            vec3 l = L / max(dist, 0.001);
            float cosA = dot(-l, normalize(uSpotDir[i].xyz));
            float cone = smoothstep(0.84, 0.955, cosA) + smoothstep(0.6, 0.84, cosA) * 0.12;
            float att = clamp(1.0 - dist / 21.0, 0.0, 1.0);
            att = att * (0.35 + 0.65 * att);
            float ndl = max(dot(n, l), 0.0) * 0.75 + 0.25;
            light += vec3(1.0, 0.93, 0.78) * cone * att * ndl * 1.9 * sp.w;
        }
        float e = clamp(vEmissive, 0.0, 1.0);
        col = albedo * (light + e * 1.25);
        col = mix(col, uFogColor, fog * (1.0 - e * 0.6));
    }
    col *= uTint;
    float d = bayer4(gl_FragCoord.xy) - 0.5;
    col = floor(clamp(col, 0.0, 1.0) * 31.0 + d + 0.5) / 31.0;
    fragColor = vec4(col, 1.0);
}
