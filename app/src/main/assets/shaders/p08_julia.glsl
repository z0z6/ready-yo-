// Fraktal Julii: parametr c wędruje z basem i sopranami
vec3 preset(vec2 uv) {
    vec2 z = (uv - 0.5) * vec2(uAspect, 1.0) * (2.7 - uBass * 0.4);
    z = rot(uTime * 0.04) * z;
    vec2 c = vec2(-0.76 + 0.18 * sin(uTime * 0.11) + uBass * 0.05,
                  0.14 + 0.1 * cos(uTime * 0.15) + uTreble * 0.04);
    float it = 0.0;
    float m = 0.0;
    for (int i = 0; i < 72; i++) {
        z = vec2(z.x * z.x - z.y * z.y, 2.0 * z.x * z.y) + c;
        m = dot(z, z);
        if (m > 16.0) break;
        it += 1.0;
    }
    if (it >= 71.0) return vec3(0.0, 0.0, 0.02) + vec3(0.3, 0.1, 0.5) * uBeat * 0.3;
    float sm = it - log2(log2(max(m, 1.0001))) + 4.0;
    vec3 col = rainbow(sm * 0.028 + uTime * 0.04 + uBeat * 0.08);
    col *= 0.25 + 0.75 * clamp(sm / 30.0, 0.0, 1.0);
    col *= 0.55 + uLevel * 0.9 + spec(fract(sm * 0.04)) * 0.4;
    return col;
}
