// Ciekły metal: metakule, których rozmiar pulsuje pasmami widma
vec3 preset(vec2 uv) {
    vec2 p = (uv - 0.5) * vec2(uAspect, 1.0);
    float f = 0.0;
    vec3 acc = vec3(0.0);
    for (int i = 0; i < 8; i++) {
        float fi = float(i);
        float s = spec(fi / 8.0 + 0.04);
        vec2 c = 0.3 * vec2(sin(uTime * (0.31 + fi * 0.07) + fi * 2.1),
                            cos(uTime * (0.37 + fi * 0.05) + fi * 1.3)) * vec2(uAspect * 0.9, 1.0);
        float rad = 0.045 + s * 0.08 + uBeat * 0.015;
        float v = rad * rad / (dot(p - c, p - c) + 0.0001);
        f += v;
        acc += v * rainbow(fi / 8.0 + uTime * 0.03);
    }
    vec3 col = acc / max(f, 0.0001);
    float body = smoothstep(0.85, 1.0, f);
    float rim = smoothstep(0.95, 1.05, f) - smoothstep(1.05, 1.5, f);
    vec3 c = col * body * 0.85 + vec3(1.0) * rim * 0.35 * (0.4 + uTreble * 1.5);
    c += pow(clamp(f - 1.0, 0.0, 1.0), 3.0) * 0.25;
    vec3 pv = texture2D(uPrev, (uv - 0.5) * 1.004 + 0.5 + vec2(0.0, 0.0015)).rgb * 0.9;
    return max(c, pv * vec3(0.95, 0.9, 1.0));
}
