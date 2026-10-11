// OFF: copies the picture straight to the screen, unchanged.
// (Declarations are in shader_common.glsl.)
void main() {
    gl_FragColor = texture2D(uFrame, vTexCoord);
}
