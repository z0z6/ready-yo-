
void main() {
    vec3 c = clamp(preset(vUv), 0.0, 1.0);
    vec3 p = texture2D(uPrev, vUv).rgb;
    gl_FragColor = vec4(mix(p, c, uMix), 1.0);
}
