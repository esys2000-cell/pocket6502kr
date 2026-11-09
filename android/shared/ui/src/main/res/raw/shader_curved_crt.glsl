// CURVED CRT: barrel distortion, as if the picture were on a curved tube.
// For each point on screen, finds which point of the flat picture appears
// there, and draws that. Outside the tube is black.
// (Declarations and helpers are in shader_common.glsl.)

// How curved: 0 is flat; about 0.05 to 0.25 is useful.
uniform float uCurve;

void main() {
    vec2 src = curveUv(vTexCoord, uCurve);
    vec3 color = texture2D(uFrame, clamp(src, 0.0, 1.0)).rgb;
    gl_FragColor = vec4(color * tubeMask(src, uCurve), 1.0);
}
