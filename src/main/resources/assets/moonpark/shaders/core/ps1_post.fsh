#version 150

// Moonlight Park: CRT/VHS presentation of the low-res frame.

uniform sampler2D Sampler0;
uniform vec2 InRes;
uniform float Time;
uniform vec4 Flash;     // rgb + amount (damage flash, fades)
uniform float Noise;    // extra static (jumpscares, being chased)

in vec2 texCoord;
out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    vec2 uv = texCoord;
    // slow VHS tracking band rolling down the picture
    float bandPos = fract(Time * 0.06);
    float band = 1.0 - smoothstep(0.0, 0.025, abs(1.0 - uv.y - bandPos));
    float row = floor(uv.y * InRes.y);
    uv.x += band * 0.006 * sin(Time * 37.0 + row * 1.7);
    uv.x += Noise * (hash(vec2(row, floor(Time * 30.0))) - 0.5) * 0.05;

    float px = 1.0 / InRes.x;
    vec3 c;
    c.r = texture(Sampler0, uv + vec2(px * 0.7, 0.0)).r;
    c.g = texture(Sampler0, uv).g;
    c.b = texture(Sampler0, uv - vec2(px * 0.7, 0.0)).b;

    float line = sin(uv.y * InRes.y * 3.14159);
    c *= 0.84 + 0.16 * line * line;
    c += band * 0.05;

    float g = hash(uv * 911.0 + fract(Time * 3.1) * 17.0) - 0.5;
    c += g * (0.035 + Noise * 0.45);

    vec2 q = texCoord - 0.5;
    c *= 1.0 - dot(q, q) * 0.85;
    c = mix(c, Flash.rgb, clamp(Flash.a, 0.0, 1.0));
    fragColor = vec4(c, 1.0);
}
