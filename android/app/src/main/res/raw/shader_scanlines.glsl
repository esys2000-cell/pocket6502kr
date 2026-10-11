// SCANLINES: thin dark lines between the Apple II's 192 lines, on a flat
// picture, as on a CRT.
// (Declarations and helpers are in shader_common.glsl.)

// How dark the gaps between lines are: 0 is none.
uniform float uDarkness;

void main() {
    vec3 color = texture2D(uFrame, lineCentreUv(vTexCoord)).rgb;
    gl_FragColor = vec4(color * scanline(vTexCoord, uDarkness), 1.0);
}
