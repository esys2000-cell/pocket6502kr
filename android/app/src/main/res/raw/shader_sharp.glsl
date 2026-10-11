// SHARP: crisp, square pixels at any size, without the blur of plain
// smoothing and without the uneven pixels of no smoothing.
// (Declarations and helpers are in shader_common.glsl.)
void main() {
    gl_FragColor = vec4(texture2D(uFrame, sharpUv(vTexCoord)).rgb, 1.0);
}
