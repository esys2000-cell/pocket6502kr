// PC test for kegs_machine.c: the app's start (kegs_machine_start), the
// picture, keyboard input and battery RAM, on a real KEGS boot.
//
// Usage: kegs_input_test <rom03> <scratch dir>
// Run by ctest (android/families/apple/src/test/cpp); skipped when the ROM isn't there.
// Build with -DNDK_KEYCODES_H='"<ndk>/.../android/keycodes.h"' to also check
// the Android key table against the NDK header (CMake does this when it
// finds an NDK).

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include "kegs_globals.h"
#include "kegs_machine.h"
#include "kegs_test_util.h"
#ifdef NDK_KEYCODES_H
#include NDK_KEYCODES_H   // full path to the NDK's android/keycodes.h
#define NDK_KEYCODES 1
#endif


// [want] on any row of a kegs_machine_read_text_screen result, the bytes
// decoded as AppleTextScreen does: normal text is high-bit ASCII; inverse
// $00-$3F; $40-$7F flashing, or with ALTCHARSET MouseText ($40-$5F, read as
// blanks) and inverse lower case ($60-$7F).
static int text_screen_has(const int *scr, const char *want) {
    int columns = scr[1];
    int alt = (scr[0] & APPLE_TEXT_ALTCHARSET) != 0;
    for (int r = 0; r < 24; r++) {
        char line[81];
        for (int x = 0; x < columns; x++) {
            int b = scr[2 + r * columns + x] & 0xff;
            int c;
            if (b >= 0x80) c = b & 0x7f;
            else if (alt && b >= 0x60) c = b;
            else if (alt && b >= 0x40) c = ' ';
            else c = (b & 0x3f) < 0x20 ? (b & 0x3f) + 0x40 : (b & 0x3f);
            line[x] = (char)c;
        }
        line[columns] = 0;
        if (strstr(line, want)) return 1;
    }
    return 0;
}

// What KEGS drew (the frame the app shows): how many colours (up to 16
// counted) and how many pixels aren't black.
static int frame_colours(long *lit) {
    const Kimage *k = &g_mainwin_kimage;
    word32 seen[16];
    int n = 0;
    *lit = 0;
    for (int y = 0; y < k->a2_height; y++) {
        const word32 *row = k->wptr + (size_t)y * k->a2_width_full;
        for (int x = 0; x < k->a2_width; x++) {
            word32 p = row[x] & 0xffffff;
            if (p) (*lit)++;
            int i = 0;
            while (i < n && seen[i] != p) i++;
            if (i == n && n < 16) seen[n++] = p;
        }
    }
    return n;
}

static int a2_for_char(int ch) {
    for (int i = 0; i < 0x7f; i++) if (g_a2_key_to_ascii[i][1] == ch) return i;
    return -1;
}

// Where the picture is in the frame the app shows (kegs_machine_copy_frame),
// with or without the border: the first and last column, over the 400
// picture rows, that isn't the border's colour (each row's first pixel).
static void picture_columns(int border, int *first, int *last) {
    int w, h;
    kegs_machine_frame_size(border, &w, &h);
    uint32_t *frame = malloc((size_t)w * h * 4);
    kegs_machine_copy_frame(frame, border);
    *first = w;
    *last = -1;
    int top = border ? BASE_MARGIN_TOP : 0;
    for (int y = top; y < top + A2_WINDOW_HEIGHT; y++) {
        const uint32_t *row = frame + (size_t)y * w;
        for (int x = 0; x < w; x++) {
            if (row[x] == row[0]) continue;
            if (x < *first) *first = x;
            if (x > *last) *last = x;
        }
    }
    free(frame);
}

static void check_keymap(void) {
    // Letters and digits: the IIgs key that types the same character.
    for (int i = 0; i < 26; i++) {
        int a2 = kegs_a2code_for_android_key(29 + i);
        if (a2 != a2_for_char('a' + i)) {
            CHECK(0, "Android key %d (%c) -> %02x, IIgs key for '%c' is %02x",
                  29 + i, 'A' + i, a2, 'a' + i, a2_for_char('a' + i));
        }
    }
    for (int i = 0; i < 10; i++) {
        int a2 = kegs_a2code_for_android_key(7 + i);
        if (a2 != a2_for_char('0' + i)) {
            CHECK(0, "Android key %d (%d) -> %02x, IIgs key for '%d' is %02x",
                  7 + i, i, a2, i, a2_for_char('0' + i));
        }
    }
    static const struct { int android; int ch; } punct[] = {
        { 55, ',' }, { 56, '.' }, { 61, '\t' }, { 62, ' ' }, { 66, '\r' },
        { 68, '`' }, { 69, '-' }, { 70, '=' }, { 71, '[' }, { 72, ']' },
        { 73, '\\' }, { 74, ';' }, { 75, '\'' }, { 76, '/' }, { 111, 0x1b },
        { 67, 0x7f },
    };
    for (size_t i = 0; i < sizeof punct / sizeof punct[0]; i++) {
        int a2 = kegs_a2code_for_android_key(punct[i].android);
        if (a2 != a2_for_char(punct[i].ch)) {
            CHECK(0, "Android key %d -> %02x, IIgs key for %02x is %02x",
                  punct[i].android, a2, punct[i].ch, a2_for_char(punct[i].ch));
        }
    }
    CHECK(1, "key table: letters, digits and punctuation type the same character");

    // Pocket6502 key codes -> IIgs keys.
    int sh, ct, bad_apple = 0;
#define APPLE(code, held, want, wsh, wct) do { \
        int got = kegs_a2code_for_apple_key(code, held, &sh, &ct); \
        if (got != (want) || sh != (wsh) || ct != (wct)) { \
            fprintf(g_test_out, "      apple key %#x (ctrl held %d) -> %#x shift %d ctrl %d\n", code, held, got, sh, ct); \
            bad_apple++; } } while (0)
    APPLE('a', 0, a2_for_char('a'), 0, 0);
    APPLE('A', 0, a2_for_char('a'), 1, 0);
    APPLE('+', 0, a2_for_char('='), 1, 0);
    APPLE(0x0D, 0, 0x24, 0, 0);
    APPLE(0x08, 0, 0x3b, 0, 0);          // Left Arrow
    APPLE(0x08, 1, a2_for_char('h'), 0, 1);   // Ctrl-H with Ctrl held
    APPLE(0x15, 0, 0x3c, 0, 0);
    APPLE(0x0B, 0, 0x3e, 0, 0);
    APPLE(0x0A, 0, 0x3d, 0, 0);
    APPLE(0x03, 0, a2_for_char('c'), 0, 1);   // Ctrl-C
    APPLE(0x101, 0, 0x38, 0, 0);
    APPLE(0x103, 0, 0x36, 0, 0);
    APPLE(0x100, 0, -1, 0, 0);           // REPT: none
    APPLE(0x104, 0, -1, 0, 0);           // RESET alone: none
    APPLE(0x105, 0, 0x7f, 0, 1);         // CTRL + RESET: Reset with Ctrl
    APPLE(0x7F, 0, 0x33, 0, 0);
#undef APPLE
    CHECK(bad_apple == 0, "Pocket6502 key codes map to IIgs keys");
#ifdef NDK_KEYCODES
    static const struct { int ndk, mine; const char *name; } k[] = {
        { AKEYCODE_0, 7, "0" }, { AKEYCODE_9, 16, "9" }, { AKEYCODE_A, 29, "A" },
        { AKEYCODE_Z, 54, "Z" }, { AKEYCODE_COMMA, 55, "COMMA" },
        { AKEYCODE_PERIOD, 56, "PERIOD" }, { AKEYCODE_ALT_LEFT, 57, "ALT_LEFT" },
        { AKEYCODE_ALT_RIGHT, 58, "ALT_RIGHT" }, { AKEYCODE_SHIFT_LEFT, 59, "SHIFT_LEFT" },
        { AKEYCODE_SHIFT_RIGHT, 60, "SHIFT_RIGHT" }, { AKEYCODE_TAB, 61, "TAB" },
        { AKEYCODE_SPACE, 62, "SPACE" }, { AKEYCODE_ENTER, 66, "ENTER" },
        { AKEYCODE_DEL, 67, "DEL" }, { AKEYCODE_GRAVE, 68, "GRAVE" },
        { AKEYCODE_MINUS, 69, "MINUS" }, { AKEYCODE_EQUALS, 70, "EQUALS" },
        { AKEYCODE_LEFT_BRACKET, 71, "LEFT_BRACKET" }, { AKEYCODE_RIGHT_BRACKET, 72, "RIGHT_BRACKET" },
        { AKEYCODE_BACKSLASH, 73, "BACKSLASH" }, { AKEYCODE_SEMICOLON, 74, "SEMICOLON" },
        { AKEYCODE_APOSTROPHE, 75, "APOSTROPHE" }, { AKEYCODE_SLASH, 76, "SLASH" },
        { AKEYCODE_PAGE_UP, 92, "PAGE_UP" }, { AKEYCODE_PAGE_DOWN, 93, "PAGE_DOWN" },
        { AKEYCODE_ESCAPE, 111, "ESCAPE" }, { AKEYCODE_FORWARD_DEL, 112, "FORWARD_DEL" },
        { AKEYCODE_CTRL_LEFT, 113, "CTRL_LEFT" }, { AKEYCODE_CTRL_RIGHT, 114, "CTRL_RIGHT" },
        { AKEYCODE_CAPS_LOCK, 115, "CAPS_LOCK" }, { AKEYCODE_META_LEFT, 117, "META_LEFT" },
        { AKEYCODE_META_RIGHT, 118, "META_RIGHT" }, { AKEYCODE_SYSRQ, 120, "SYSRQ" },
        { AKEYCODE_MOVE_HOME, 122, "MOVE_HOME" }, { AKEYCODE_MOVE_END, 123, "MOVE_END" },
        { AKEYCODE_INSERT, 124, "INSERT" }, { AKEYCODE_DPAD_UP, 19, "DPAD_UP" },
        { AKEYCODE_DPAD_DOWN, 20, "DPAD_DOWN" }, { AKEYCODE_DPAD_LEFT, 21, "DPAD_LEFT" },
        { AKEYCODE_DPAD_RIGHT, 22, "DPAD_RIGHT" }, { AKEYCODE_NUMPAD_0, 144, "NUMPAD_0" },
        { AKEYCODE_NUMPAD_9, 153, "NUMPAD_9" }, { AKEYCODE_NUMPAD_DIVIDE, 154, "NUMPAD_DIVIDE" },
        { AKEYCODE_NUMPAD_MULTIPLY, 155, "NUMPAD_MULTIPLY" }, { AKEYCODE_NUMPAD_SUBTRACT, 156, "NUMPAD_SUBTRACT" },
        { AKEYCODE_NUMPAD_ADD, 157, "NUMPAD_ADD" }, { AKEYCODE_NUMPAD_DOT, 158, "NUMPAD_DOT" },
        { AKEYCODE_NUMPAD_ENTER, 160, "NUMPAD_ENTER" }, { AKEYCODE_NUMPAD_EQUALS, 161, "NUMPAD_EQUALS" },
        { AKEYCODE_BUTTON_A, 96, "BUTTON_A" }, { AKEYCODE_BUTTON_B, 97, "BUTTON_B" },
    };
    int bad = 0;
    for (size_t i = 0; i < sizeof k / sizeof k[0]; i++) {
        if (k[i].ndk != k[i].mine) {
            fprintf(g_test_out, "      AKEYCODE_%s is %d, table uses %d\n", k[i].name, k[i].ndk, k[i].mine);
            bad++;
        }
    }
    CHECK(bad == 0, "key table numbers match the NDK's android/keycodes.h (%d keys)",
          (int)(sizeof k / sizeof k[0]));
#endif
}

// Type with Android key events, like a USB keyboard: Shift around shifted chars.
static void android_type(const int *keys, int n) {
    for (int i = 0; i < n; i++) {
        int k = keys[i], shift = 0;
        if (k < 0) { shift = 1; k = -k; }
        if (shift) kegs_machine_key(kegs_a2code_for_android_key(59), 0);
        int a2 = kegs_a2code_for_android_key(k);
        kegs_machine_key(a2, 0);
        kegs_machine_key(a2, 1);
        if (shift) kegs_machine_key(kegs_a2code_for_android_key(59), 1);
    }
}

int main(int argc, char **argv) {
    if (argc < 3) {
        fprintf(stderr, "usage: %s <rom03> <scratch dir>\n", argv[0]);
        return 2;
    }
    if (access(argv[1], R_OK)) {
        // Apple's ROM isn't in the repo: ctest shows this test as skipped.
        printf("skipped: no IIgs ROM at \"%s\" (set KEGS_TEST_ROM03)\n", argv[1]);
        return TEST_SKIP;
    }
    if (chdir(argv[2])) return 2;
    test_init();

    check_keymap();

    // Battery RAM lines survive kegs_machine_write_start_config.
    FILE *f = fopen("config.kegs", "w");
    fprintf(f, "s5d1 = /old/disk.po\nbram3[00] = 01 02 03\ng_limit_speed = 0\n");
    fclose(f);
    kegs_machine_write_start_config("config.kegs", NULL, 5, NULL, 0);
    char buf[512] = { 0 };
    f = fopen("config.kegs", "r");
    size_t got = fread(buf, 1, sizeof buf - 1, f);
    buf[got] = 0;
    fclose(f);
    CHECK(!strcmp(buf, "bram3[00] = 01 02 03\n"),
          "start config keeps only the bram lines (got \"%s\")", buf);
    kegs_machine_write_start_config("config.kegs", NULL, 5, NULL, 0);
    unlink("config.kegs");   // fresh battery RAM for this test
    // KEGS stops if config.kegs is missing: start with an empty one.
    f = fopen("config.kegs", "w");
    fclose(f);

    char cfg[1024];
    snprintf(cfg, sizeof cfg, "%s/config.kegs", argv[2]);
    test_log_to("kegs.log");                // KEGS's printf noise

    // The app's start (jni_kegs.c): kegs_machine_start, then a new machine.
    int start = kegs_machine_start(cfg, argv[1]);
    CHECK(start == 0, "kegs_machine_start (returned %d)", start);
    if (start) return 4;
    kegs_machine_new(argv[1], NULL, 0, NULL, 0);
    CHECK(g_mainwin_kimage.a2_width == X_A2_WINDOW_WIDTH &&
          g_mainwin_kimage.a2_height == X_A2_WINDOW_HEIGHT,
          "frame is %dx%d, the screen and border only (no status lines)",
          g_mainwin_kimage.a2_width, g_mainwin_kimage.a2_height);

    test_run(600);
    CHECK(test_screen_contains("Check startup device!"), "no disk: IIgs says Check startup device!");
    // The text must reach the picture, not only text memory: without the
    // Apple II colours (video_set_palette) the whole frame was black.
    {
        long lit;
        int colours = frame_colours(&lit);
        CHECK(colours >= 2 && lit > 100000,
              "text screen is drawn: %d colours, %ld lit pixels", colours, lit);
    }

    kegs_machine_ctrl_reset(0);
    test_run(120);
    if (getenv("KEGS_TEST_SHOW")) test_print_screen();
    CHECK(test_screen_has_line("]") || test_screen_contains("]_ "), "Ctrl-Reset: BASIC prompt ]");

    // Where the picture sits in the frame the app shows, with a white
    // border ($C034's low nibble) so the black screen stands out from it.
    // The 560-pixel text screen is moved to the middle of the 704-pixel
    // frame (KEGS draws it at 32); super hi-res, 640 wide, stays at 32.
    {
        const char *white = "B=PEEK(49204):POKE 49204,INT(B/16)*16+15\r";
        for (const char *p = white; *p; p++) kegs_machine_type(*p);
        test_run(120);
        int first, last;
        picture_columns(1, &first, &last);
        CHECK(first == 72 && last == 72 + 560 - 1,
              "Apple II modes centred: picture at columns %d-%d (want 72-631)", first, last);
        picture_columns(0, &first, &last);
        CHECK(first == 40 && last == 40 + 560 - 1,
              "border hidden, Apple II modes centred: columns %d-%d (want 40-599)", first, last);
        const char *shr = "POKE 49193,PEEK(49193)+128\r";
        for (const char *p = shr; *p; p++) kegs_machine_type(*p);
        test_run(120);
        picture_columns(1, &first, &last);
        CHECK(first == 32 && last == 32 + 640 - 1,
              "super hi-res as drawn: picture at columns %d-%d (want 32-671)", first, last);
        int w, h;
        kegs_machine_frame_size(0, &w, &h);
        CHECK(w == 640 && h == 400, "border hidden: frame %dx%d (want 640x400)", w, h);
        const char *back = "POKE 49193,PEEK(49193)-128:POKE 49204,B\r";
        for (const char *p = back; *p; p++) kegs_machine_type(*p);
        test_run(120);
    }

    const char *line = "PRINT 6*7\r";
    for (const char *p = line; *p; p++) kegs_machine_type(*p);
    test_run(120);
    CHECK(test_screen_has_line("42"), "typed PRINT 6*7 (soft keyboard characters): 42");

    // PRINT 40+2 with Android key codes; '+' is Shift + '='.
    static const int k[] = { 44, 46, 37, 42, 48, 62, 11, 7, -70, 9, 66 };
    android_type(k, (int)(sizeof k / sizeof k[0]));
    test_run(120);
    int n42 = 0;
    {
        char t[24][41];
        test_screen_text(t);
        for (int r = 0; r < 24; r++) if (!strncmp(t[r], "42 ", 3)) n42++;
    }
    // No Caps Lock and no Shift on the letters: lower case, like a keyboard.
    CHECK(n42 == 2 && test_screen_contains("print 40+2"),
          "typed print 40+2 (Android key codes, Shift for +): 42 again");

    kegs_machine_type('?');
    kegs_machine_type('"');
    kegs_machine_type('a');
    kegs_machine_type('B');
    kegs_machine_type('"');
    kegs_machine_type('\n');
    test_run(120);
    CHECK(test_screen_has_line("aB"), "lower and upper case: ?\"aB\" prints aB");
    if (g_test_failures) test_print_screen();

    // Paste (INPUT -> PASTE, WORDS RETURN): a program and RUN, typed one
    // character at a time as the IIgs takes them. Keys pressed meanwhile
    // are ignored; when it's all taken, no paste is running.
    {
        const char *text = "HOME\r10 PRINT 11*11\r20 PRINT \"DONE\"\rRUN\r";
        int len = (int)strlen(text);
        CHECK(kegs_machine_paste_remaining() == -1, "no paste: remaining is -1");
        CHECK(kegs_machine_paste((const unsigned char *)text, len) == len, "paste starts");
        int left = kegs_machine_paste_remaining();
        CHECK(left == len, "paste: %d of %d characters left before any frame", left, len);
        kegs_machine_apple_key_down(9000, 'Z');  // ignored while pasting
        kegs_machine_apple_key_up(9000);
        test_run(240);
        CHECK(test_screen_has_line("121") && test_screen_has_line("DONE") && !test_screen_contains("Z"),
              "pasted program ran: 121, DONE, no stray Z");
        CHECK(kegs_machine_paste_remaining() == -1, "paste ended once all was taken");
        if (g_test_failures) test_print_screen();

        // Cancel: the rest of a long paste is never typed.
        static char longer[3000];
        for (int i = 0; i < (int)sizeof longer - 1; i++) longer[i] = 'X';
        longer[sizeof longer - 1] = 0;
        kegs_machine_paste((const unsigned char *)"HOME\r", 5);
        test_run(30);
        kegs_machine_paste((const unsigned char *)longer, (int)strlen(longer));
        test_run(2);
        int before_cancel = kegs_machine_paste_remaining();
        kegs_machine_cancel_paste();
        CHECK(kegs_machine_paste_remaining() == -1, "cancelled paste: remaining is -1");
        int xs[2] = { 0, 0 };
        for (int pass = 0; pass < 2; pass++) {
            test_run(pass ? 60 : 1);
            char t[24][41];
            test_screen_text(t);
            for (int r = 0; r < 24; r++) for (int c = 0; c < 40; c++) xs[pass] += t[r][c] == 'X';
        }
        // One character may have been on offer when it was cancelled.
        CHECK(before_cancel > 0 && xs[0] > 0 && xs[1] - xs[0] <= 1,
              "cancel stops the paste (%d left at cancel; %d X, then %d)",
              before_cancel, xs[0], xs[1]);
        // Clear the half-typed line for the tests below.
        kegs_machine_ctrl_reset(0);
        test_run(60);
        kegs_machine_type('\r');
        test_run(30);
    }

    // Pocket6502's key codes (KegsBridge.nativeKeyDown): characters already
    // shifted, and a Shift key (0x101) held around one, released first.
    {
        long long token = 1000;
        const char *codes = "PRINT 5*9";
        for (const char *p = codes; *p; p++) {
            long long t = token++;
            kegs_machine_apple_key_down(t, *p);
            kegs_machine_apple_key_up(t);
        }
        long long shift = token++, ret = token++;
        kegs_machine_apple_key_down(shift, 0x101);
        kegs_machine_apple_key_down(ret, 0x0D);
        kegs_machine_apple_key_up(shift);
        kegs_machine_apple_key_up(ret);
        test_run(120);
        CHECK(test_screen_has_line("45"), "Pocket6502 key codes: PRINT 5*9 + Shift-Return prints 45");
        // Left Arrow (0x08) without Ctrl is the arrow; release all lets go.
        long long left = token++;
        kegs_machine_apple_key_down(left, 0x08);
        kegs_machine_release_all_keys();
        test_run(10);
        CHECK(1, "release all after a held arrow");
    }

    // Joystick: the app's axes and buttons, read the way programs do. Only
    // with our joystick driver (android_joystick_driver.c).
#ifdef KEGS_ANDROID_DRIVERS
    {
        kegs_machine_set_paddle_axes(-1.0f, 1.0f);
        kegs_machine_set_paddle_buttons(1);
        const char *prog = "PRINT PDL(0);\",\";PDL(1);\",\";PEEK(49249)\r";
        for (const char *p = prog; *p; p++) kegs_machine_type(*p);
        test_run(120);
        if (getenv("KEGS_TEST_SHOW")) test_print_screen();
        char t[24][41];
        test_screen_text(t);
        int px = -1, py = -1, b = -1;
        for (int r = 0; r < 24; r++) {
            int x, y, v;
            if (sscanf(t[r], "%d,%d,%d", &x, &y, &v) == 3) { px = x; py = y; b = v; }
        }
        CHECK(px >= 0 && px < 10 && py > 240, "joystick: left/down reads PDL(0)=%d (~0), PDL(1)=%d (~255)", px, py);
        CHECK(b >= 128, "joystick: button 0 down reads $C061 >= 128 (got %d)", b);
        kegs_machine_set_paddle_axes(0, 0);
        kegs_machine_set_paddle_buttons(0);
    }
#endif

    // Open Apple held as a key is the Command key: $C061 and the modifier
    // register $C025 (bit 7) both see it; let go, neither does.
    {
        const char *prog = "PRINT PEEK(49249);\",\";PEEK(49189)";
        for (const char *p = prog; *p; p++) kegs_machine_type(*p);
        test_run(30);
        kegs_machine_set_apple_keys(1);          // held only for the Return
        kegs_machine_type('\r');
        test_run(90);
        kegs_machine_set_apple_keys(0);
        char t[24][41];
        test_screen_text(t);
        int c061 = -1, c025 = -1;
        for (int r = 0; r < 24; r++) {
            int a, m;
            if (sscanf(t[r], "%d,%d", &a, &m) == 2) { c061 = a; c025 = m; }
        }
        CHECK(c061 >= 128 && (c025 & 0x80),
              "Open Apple key is Command: $C061=%d (>=128), $C025=%#x (bit 7)", c061, c025);
    }

    // A flood of presses between frames (the queue holds 255) still leaves
    // room for the releases: Open Apple and Shift held, 300 more Shift
    // presses, then both let go. Once the queue plays out, neither is down.
    {
        extern word32 g_c025_val;
        kegs_machine_set_apple_keys(1);
        for (int i = 0; i < 300; i++) kegs_machine_key(KEGS_A2_SHIFT, 0);
        kegs_machine_set_apple_keys(0);
        kegs_machine_key(KEGS_A2_SHIFT, 1);
        test_run(320);
        CHECK(!(g_c025_val & 0x80) && !(g_c025_val & 0x01),
              "full key queue: releases still get in, nothing left held ($C025=%#x)", g_c025_val);
    }

    // CAPS LOCK as the app sets it at every start (MachineConfig.capsLock):
    // the modifier register $C025 bit 2 follows it, on and off.
    {
        int caps[2] = { -1, -1 };
        for (int on = 1; on >= 0; on--) {
            kegs_machine_set_caps_lock(on);
            test_run(10);
            kegs_machine_type('\r');
            test_run(30);
            const char *prog = "HOME:PRINT PEEK(49189)\r";
            kegs_machine_paste((const unsigned char *)prog, (int)strlen(prog));
            test_run(120);
            char t[24][41];
            test_screen_text(t);
            for (int r = 0; r < 24; r++) {
                int v;
                if (sscanf(t[r], "%d", &v) == 1) caps[on] = v;
            }
        }
        CHECK(caps[1] >= 0 && (caps[1] & 0x04) && caps[0] >= 0 && !(caps[0] & 0x04),
              "CAPS LOCK reaches the IIgs: $C025 %#x with it on, %#x off (bit 2)", caps[1], caps[0]);
    }

    // The RESET key with CTRL (0x105), as the app sends it, breaks a program
    // that never ends: the screen was cleared, and only a reset brings ] back.
    {
        for (const char *p = "HOME:FOR I=0 TO 1:I=0:NEXT\r"; *p; p++) kegs_machine_type(*p);
        test_run(60);
        int prompt_before = test_screen_has_line("]") || test_screen_contains("]_ ");
        long long reset = 5000;
        kegs_machine_apple_key_down(reset, 0x105);
        kegs_machine_apple_key_up(reset);
        test_run(120);
        CHECK(!prompt_before && (test_screen_has_line("]") || test_screen_contains("]_ ")),
              "CTRL + RESET key breaks a running program: BASIC prompt ] (none before: %d)",
              !prompt_before);
    }

    // Speed (SYS -> SPEED, percent of a stock IIgs): the same BASIC loop
    // takes fewer frames as the speed goes 1 MHz -> 2.8 MHz -> 8 MHz.
    {
        CHECK(kegs_machine_set_speed_percent(36) == -2 && kegs_machine_set_speed_percent(287) == -2,
              "speed: outside 37..286 is refused");
        static const int percents[3] = { 37, 100, 286 };
        int frames[3];
        for (int s = 0; s < 3; s++) {
            int running = kegs_machine_set_speed_percent(percents[s]);
            CHECK(running == percents[s], "speed %d%% runs as %d%%", percents[s], running);
            // Typed as a paste, which waits for the IIgs to take each key:
            // this line through kegs_machine_type in one go lost keys.
            static const char loop[] = "HOME:FOR I=1 TO 6000:NEXT:PRINT \"END\"\r";
            kegs_machine_paste((const unsigned char *)loop, (int)strlen(loop));
            // The last run's END stays until HOME clears it: count from the
            // typing to the new END only.
            int cleared = !test_screen_has_line("END");
            frames[s] = 0;
            while (frames[s] < 3000) {
                test_frame();
                frames[s]++;
                int end = test_screen_has_line("END");
                if (!end) cleared = 1;
                else if (cleared) break;
            }
        }
        // Measured 359 / 129 / 45 frames: the real 2.8x and 2.86x. The
        // margin leaves room for typing time and frame rounding.
        CHECK(frames[0] > frames[1] * 2 && frames[1] > frames[2] * 3 / 2,
              "speed: the loop took %d frames at 1 MHz, %d at 2.8 MHz, %d at 8 MHz",
              frames[0], frames[1], frames[2]);
        kegs_machine_set_speed_percent(100);
    }

    // WORDS (kegs_machine_read_text_screen): the text screen as the app
    // reads it, at 40 and 80 columns; super hi-res has no text.
    {
        static int scr[KEGS_TEXT_SCREEN_MAX];
        CHECK(kegs_machine_read_text_screen(scr, KEGS_TEXT_SCREEN_MAX - 1) == 0,
              "text screen: too small a buffer is refused");
        static const char hello[] = "HOME:PRINT \"LAMP BOX\"\r";
        kegs_machine_paste((const unsigned char *)hello, (int)strlen(hello));
        test_run(120);
        int n = kegs_machine_read_text_screen(scr, KEGS_TEXT_SCREEN_MAX);
        CHECK(n == 2 + 24 * 40 && scr[0] == APPLE_TEXT_MODE && scr[1] == 40 && text_screen_has(scr, "LAMP BOX"),
              "text screen at 40 columns: flags %d, %d columns, LAMP BOX on it", scr[0], scr[1]);

        static const char col80[] = "PR#3\rHOME:PRINT \"BRASS LANTERN\"\r";
        kegs_machine_paste((const unsigned char *)col80, (int)strlen(col80));
        test_run(180);
        n = kegs_machine_read_text_screen(scr, KEGS_TEXT_SCREEN_MAX);
        // Every other letter is in aux memory: the word reads whole only if both banks are.
        CHECK(n == 2 + 24 * 80 && scr[1] == 80 && text_screen_has(scr, "BRASS LANTERN"),
              "text screen at 80 columns (aux columns read too): BRASS LANTERN on it");
        CHECK(scr[0] == (APPLE_TEXT_MODE | APPLE_TEXT_ALTCHARSET | APPLE_TEXT_MOUSETEXT),
              "the 80-column firmware turns on the alternate character set: flags %d", scr[0]);

        // Inverse lower case, as an Infocom status line shows it ("West of House"):
        // with the alternate set, $60-$7F, which the primary set reads as digits.
        static const char inverse[] = "INVERSE:PRINT \"West of House\":NORMAL\r";
        kegs_machine_paste((const unsigned char *)inverse, (int)strlen(inverse));
        test_run(120);
        kegs_machine_read_text_screen(scr, KEGS_TEXT_SCREEN_MAX);
        CHECK(text_screen_has(scr, "West of House"),
              "inverse lower case reads as letters in the alternate set");

        // NEWVIDEO ($C029) bit 7: super hi-res on, then back.
        static const char shr[] = "POKE 49193,PEEK(49193)+128\r";
        kegs_machine_paste((const unsigned char *)shr, (int)strlen(shr));
        test_run(60);
        kegs_machine_read_text_screen(scr, KEGS_TEXT_SCREEN_MAX);
        int shr_flags = scr[0];
        // Typed blind: the screen is super hi-res now.
        static const char back[] = "POKE 49193,PEEK(49193)-128\r";
        kegs_machine_paste((const unsigned char *)back, (int)strlen(back));
        test_run(60);
        kegs_machine_read_text_screen(scr, KEGS_TEXT_SCREEN_MAX);
        CHECK(shr_flags == 0 && (scr[0] & APPLE_TEXT_MODE),
              "super hi-res has no text (flags %d), text again after (flags %d)", shr_flags, scr[0]);
        static const char col40[] = "PR#0\r";
        kegs_machine_paste((const unsigned char *)col40, (int)strlen(col40));
        test_run(60);
    }

    // Battery RAM: the ROM set it up at boot and KEGS saved it by itself.
    // ROM 01 uses the bram1 lines, ROM 03 the bram3 lines.
    f = fopen("config.kegs", "r");
    int bram_lines = 0, nonzero = 0;
    if (f) {
        char l[512];
        while (fgets(l, sizeof l, f)) {
            if (!strncmp(l, "bram1[", 6) || !strncmp(l, "bram3[", 6)) {
                bram_lines++;
                char *eq = strchr(l, '=');
                for (char *p = eq ? eq + 1 : l; *p; p++) if (*p > '0' && *p <= 'f' && *p != ' ') nonzero = 1;
            }
        }
        fclose(f);
    }
    CHECK(bram_lines == 32 && nonzero, "KEGS saved battery RAM to config.kegs by itself (%d bram lines)", bram_lines);

    kegs_machine_ctrl_reset(1);
    test_run(600);
    if (getenv("KEGS_TEST_SHOW")) test_print_screen();
    CHECK(test_screen_contains("Check startup device!"), "Ctrl-Open Apple-Reset reboots: Check startup device! again");

    // Slot 4: the built-in mouse port on a stock IIgs; Your Card is KEGS's
    // Mockingboard (its C4xx), from the next power-on (not a reset).
    {
        extern word32 g_c02d_int_crom;      // bit n set: slot n is a card
        const word32 slot4 = 1 << 4;
        CHECK(kegs_machine_mockingboard() == 0 && !(g_c02d_int_crom & slot4),
              "stock IIgs: slot 4 is the mouse port, no Mockingboard (c02d %02x)", g_c02d_int_crom);
        CHECK(kegs_machine_set_mockingboard(1) == 0 && kegs_machine_mockingboard() == 1,
              "MOCKINGBOARD ON sets slot 4 to Your Card in battery RAM");
        kegs_machine_new(argv[1], NULL, 0, NULL, 0);
        test_run(120);
        CHECK(g_c02d_int_crom & slot4, "after a power-on slot 4 is the card: the Mockingboard (c02d %02x)", g_c02d_int_crom);
        kegs_machine_set_mockingboard(0);
        kegs_machine_new(argv[1], NULL, 0, NULL, 0);
        test_run(120);
        CHECK(kegs_machine_mockingboard() == 0 && !(g_c02d_int_crom & slot4),
              "MOCKINGBOARD OFF: the mouse port again (c02d %02x)", g_c02d_int_crom);

        extern double g_ay8913_ampl_factor[16];
        double loudest = g_ay8913_ampl_factor[15];
        // MB VOLUME scales this KEGS table (kegs_machine.c). Guard what it
        // relies on, so a KEGS upgrade that changes the table fails here
        // rather than in someone's ears: level 0 silent, 15 full, rising.
        int rising = 1;
        for (int i = 1; i < 16; i++) rising &= g_ay8913_ampl_factor[i] > g_ay8913_ampl_factor[i - 1];
        CHECK(g_ay8913_ampl_factor[0] == 0.0 && loudest == 1.0 && rising,
              "KEGS's AY-3-8913 table is as MB VOLUME expects (0 .. 1.0, rising)");
        int half = kegs_machine_set_mockingboard_volume(50);
        double at_half = g_ay8913_ampl_factor[15];
        int full = kegs_machine_set_mockingboard_volume(100);
        CHECK(half == 50 && full == 100 && at_half > loudest * 0.49 && at_half < loudest * 0.51 &&
              g_ay8913_ampl_factor[15] == loudest && kegs_machine_set_mockingboard_volume(101) == -2,
              "Mockingboard volume scales the AY-3-8913 levels (50%%: %.3f of %.3f), and back", at_half, loudest);
    }

    // Stopping the IIgs: the emulator thread is gone before the app lets go
    // of what's held (jni_kegs.c stop_machine), so those key-ups wait in the
    // queue the next machine drops. That machine starts with nothing down.
    {
        extern word32 g_c025_val;           // bit 7 Open Apple (Command), bit 6 Option
        const word32 apple_keys = 0xc0;
        kegs_machine_set_apple_keys(3);
        kegs_machine_pad(0, 0, 1);
        test_run(4);
        // The mouse button as the phone holds it (the IIgs reads it when a program polls the mouse).
        CHECK((g_c025_val & apple_keys) == apple_keys && (g_mouse_fifo[0].buttons & 1),
              "Open Apple, Option and the mouse button held (c025 %02x, buttons %d)", g_c025_val,
              g_mouse_fifo[0].buttons);
        kegs_machine_set_apple_keys(0);
        kegs_machine_pad(0, 0, 0);
        kegs_machine_new(argv[1], NULL, 0, NULL, 0);
        test_run(4);
        CHECK(!(g_c025_val & apple_keys) && !(g_mouse_fifo[0].buttons & 1),
              "a new machine starts with no key or mouse button held (c025 %02x, buttons %d)",
              g_c025_val, g_mouse_fifo[0].buttons);
    }

    // With no GS/OS desktop (a game, here the ROM alone) the IIgs sees only
    // the mouse's moves: a swipe left from where the pointer starts after a
    // power-on, the top-left corner, still moves it, and so does a swipe
    // right after one far past the right edge.
    {
        kegs_machine_new(argv[1], NULL, 0, NULL, 0);
        test_run(120);
        int start = g_mouse_fifo[0].x;
        kegs_machine_pad(-40, 0, 0);
        test_run(2);
        int left = g_mouse_fifo[0].x - start;
        kegs_machine_pad(2000, 0, 0);
        test_run(2);
        int far = g_mouse_fifo[0].x;
        kegs_machine_pad(40, 0, 0);
        test_run(2);
        int right = g_mouse_fifo[0].x - far;
        CHECK(left == -40 && right == 40,
              "without the desktop, moves go past the screen's edges (left %d, right %d)", left, right);
    }

    fprintf(g_test_out, "%s\n", g_test_failures ? "SOME CHECKS FAILED" : "all checks passed");
    return g_test_failures ? 1 : 0;
}
