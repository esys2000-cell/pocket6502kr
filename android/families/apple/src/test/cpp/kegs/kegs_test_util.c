// See kegs_test_util.h.

#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <unistd.h>
#include "kegs_globals.h"
#include "kegs_machine.h"
#include "kegs_test_util.h"

FILE *g_test_out;
int g_test_failures;

void test_init(void) {
    fflush(stdout);
    g_test_out = fdopen(dup(1), "w");
    setvbuf(g_test_out, NULL, _IONBF, 0);
}

void test_log_to(const char *path) {
    fflush(stdout);
    if (!freopen(path, "w", stdout)) fprintf(g_test_out, "      (KEGS's log: can't write %s)\n", path);
}

int test_frame(void) {
    kegs_machine_pad_frame();
    return kegs_machine_frame();
}

void test_run(int frames) {
    for (int i = 0; i < frames; i++) test_frame();
}

void test_finish_disk_write(void) {
    kegs_machine_finish_disk_write(test_frame);
}

void test_type(const char *s) {
    for (; *s; s++) kegs_machine_type(*s);
}

void test_screen_text(char out[24][41]) {
    static const int rows[24] = {
        0x400, 0x480, 0x500, 0x580, 0x600, 0x680, 0x700, 0x780,
        0x428, 0x4a8, 0x528, 0x5a8, 0x628, 0x6a8, 0x728, 0x7a8,
        0x450, 0x4d0, 0x550, 0x5d0, 0x650, 0x6d0, 0x750, 0x7d0 };
    for (int r = 0; r < 24; r++) {
        for (int c = 0; c < 40; c++) {
            int b = g_slow_memory_ptr[rows[r] + c], ch = b & 0x7f;
            if (b == 0xff) ch = '_';
            out[r][c] = (ch < 0x20) ? (char)(ch + 0x40) : (char)ch;
        }
        out[r][40] = 0;
    }
}

int test_screen_contains(const char *want) {
    char t[24][41];
    test_screen_text(t);
    for (int r = 0; r < 24; r++) {
        if (strstr(t[r], want)) return 1;
    }
    return 0;
}

int test_screen_has_line(const char *want) {
    char t[24][41];
    test_screen_text(t);
    size_t n = strlen(want);
    for (int r = 0; r < 24; r++) {
        if (!strncmp(t[r], want, n) && t[r][n] == ' ') return 1;
    }
    return 0;
}

void test_print_screen(void) {
    char t[24][41];
    test_screen_text(t);
    for (int r = 0; r < 24; r++) fprintf(g_test_out, "      |%s|\n", t[r]);
}

#define FNV_START 1469598103934665603ULL
#define FNV_PRIME 1099511628211ULL

unsigned long long test_frame_hash(void) {
    const Kimage *k = &g_mainwin_kimage;
    unsigned long long h = FNV_START;
    for (int y = 0; y < k->a2_height; y++) {
        const word32 *row = k->wptr + (size_t)y * k->a2_width_full;
        for (int x = 0; x < k->a2_width; x++) {
            h ^= row[x];
            h *= FNV_PRIME;
        }
    }
    return h;
}

unsigned long long test_file_hash(const char *path) {
    FILE *f = fopen(path, "rb");
    if (!f) return 0;
    unsigned long long h = FNV_START;
    int c;
    while ((c = fgetc(f)) != EOF) {
        h ^= (unsigned)c;
        h *= FNV_PRIME;
    }
    fclose(f);
    return h;
}

int test_copy_file(const char *from, const char *to) {
    FILE *a = fopen(from, "rb"), *b = a ? fopen(to, "wb") : NULL;
    int ok = a && b;
    char buf[64 * 1024];
    size_t n;
    while (ok && (n = fread(buf, 1, sizeof buf, a)) > 0) ok = fwrite(buf, 1, n, b) == n;
    if (a) fclose(a);
    if (b && fclose(b)) ok = 0;
    return ok ? 0 : -1;
}

long test_file_size(const char *path) {
    struct stat st;
    return stat(path, &st) ? -1 : (long)st.st_size;
}
