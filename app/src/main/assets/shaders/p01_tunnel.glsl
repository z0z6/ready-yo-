// Tunel widma: pierścienie pędzą w rytm basu, szprychy od wysokich tonów
vec3 preset(vec2 uv) {
    vec2 p = (uv - 0.5) * vec2(uAspect, 1.0);
    float r = length(p);
    float a = atan(p.y, p.x);
    float speed = uTime * (0.7 + uLevel * 0.8) + uBeatCount * 0.12;
    float z = 0.32 / (r + 0.04);
    float u = a / 6.2831853 + 0.5;
    float s = spec(abs(u * 2.0 - 1.0));
    float tz = z + speed;
    float rings = pow(0.5 + 0.5 * sin(tz * 5.0), 10.0 - s * 8.0);
    float spokes = pow(0.5 + 0.5 * sin(a * 10.0 + tz * 1.5), 14.0) * (0.25 + uTreble * 1.5);
    vec3 col = rainbow(tz * 0.06 + uTime * 0.04) * (rings * (0.5 + s * 2.0) + spokes);
    col *= smoothstep(0.0, 0.3, r) * (0.55 + uBass * 1.2);
    col += vec3(1.0, 0.55, 0.25) * uBeat * 0.5 * exp(-r * 7.0);
    vec2 q = (uv - 0.5) * (0.982 - uBass * 0.02) + 0.5;
    vec3 pv = texture2D(uPrev, q).rgb * 0.88;
    return max(col, pv);
}
