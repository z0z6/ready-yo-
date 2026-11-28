// Zorza polarna: kurtyny światła falujące środkiem pasma
vec3 preset(vec2 uv) {
    vec2 p = uv;
    p.x *= uAspect;
    vec3 col = vec3(0.01, 0.015, 0.04) + vec3(0.0, 0.02, 0.07) * (1.0 - uv.y);
    vec2 sc = floor(uv * vec2(uAspect, 1.0) * 260.0);
    float st = step(0.996, hash(sc)) * (0.5 + 0.5 * sin(uTime * 3.0 + hash(sc + 3.0) * 20.0));
    col += st * 0.7;
    for (int i = 0; i < 4; i++) {
        float fi = float(i);
        float s = spec(0.06 + fi * 0.14);
        float y = 0.42 + fi * 0.07 + 0.08 * sin(p.x * 1.3 + uTime * 0.2 + fi)
                + 0.06 * noise(vec2(p.x * 2.0 + uTime * 0.15, fi * 3.0));
        float d = uv.y - y;
        float band = d > 0.0 ? exp(-d * (5.0 - s * 3.0)) : exp(d * 50.0);
        float rays = 0.55 + 0.45 * noise(vec2(p.x * 22.0 + fi * 10.0, uTime * 0.6));
        vec3 c = mix(vec3(0.1, 1.0, 0.55), vec3(0.65, 0.2, 1.0), clamp(d * 2.5 + fi * 0.18, 0.0, 1.0));
        col += c * band * rays * (0.18 + s * 1.1);
    }
    col *= 0.85 + uBeat * 0.35;
    vec3 pv = texture2D(uPrev, uv + vec2(0.0, -0.0015)).rgb;
    return mix(col, pv, 0.45);
}
