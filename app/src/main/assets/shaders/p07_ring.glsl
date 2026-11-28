// Pierścień oscyloskopu: przebieg audio na okręgu, zostawiający spiralne echa
vec3 preset(vec2 uv) {
    vec2 p = (uv - 0.5) * vec2(uAspect, 1.0);
    float r = length(p);
    float a = atan(p.y, p.x);
    float u = a / 6.2831853 + 0.5;
    float w = wav(abs(u * 2.0 - 1.0));
    float s = spec(abs(u * 2.0 - 1.0));
    float R = 0.2 + uBass * 0.07 + w * 0.05 + s * 0.05;
    float d = abs(r - R);
    vec3 c = rainbow(u + uTime * 0.1) * (0.0035 / (d + 0.003));
    float inner = smoothstep(0.004, 0.0, abs(r - (0.06 + uBeat * 0.04)));
    c += vec3(1.0, 0.8, 0.6) * inner * 0.6;
    vec2 q = rot(0.007 + uTreble * 0.025) * (uv - 0.5);
    q *= 0.972 + 0.012 * sin(uTime * 0.4);
    vec3 pv = texture2D(uPrev, q + 0.5).rgb * 0.93 - 0.003;
    return max(pv, vec3(0.0)) + c * 0.4;
}
