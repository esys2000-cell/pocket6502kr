// What the KEGS PC tests share: their checks and messages, frames run as
// the app runs them, typing, the text screen, files.
#ifndef KEGS_TEST_UTIL_H
#define KEGS_TEST_UTIL_H

#include <stdio.h>

#define TEST_SKIP 77                // ctest SKIP_RETURN_CODE

// The test's messages go to what was stdout when test_init ran; KEGS's own
// log goes to stdout (test_log_to moves it to a file).
extern FILE *g_test_out;
extern int g_test_failures;

void test_init(void);
void test_log_to(const char *path);

#define CHECK(cond, ...) do { \
        int ok_ = (cond) != 0; \
        fprintf(g_test_out, ok_ ? "ok    " : "FAIL  "); \
        if (!ok_) g_test_failures++; \
        fprintf(g_test_out, __VA_ARGS__); \
        fprintf(g_test_out, "\n"); \
    } while (0)

// One frame as the app runs it (jni_kegs.c run_frame, without the
// picture): the touchpad's moves, then KEGS. KEGS's error, or 0.
int test_frame(void);
void test_run(int frames);
// Runs on until a disk write under way ends, as the app does before a
// flush (kegs_machine_finish_disk_write).
void test_finish_disk_write(void);

// Types [s] as key presses (KEGS buffers them; BASIC drops some when
// there are many: kegs_machine_paste then).
void test_type(const char *s);

// 40-column text page 1 (bank E0, shadowed) as 24 lines; the flashing
// cursor is '_'.
void test_screen_text(char out[24][41]);
int test_screen_contains(const char *want);
// A line starting with [want] and a space (the cursor may be further on).
int test_screen_has_line(const char *want);
void test_print_screen(void);

// FNV-1a: of the Apple area of the frame KEGS drew, and of a file.
unsigned long long test_frame_hash(void);
unsigned long long test_file_hash(const char *path);

int test_copy_file(const char *from, const char *to);
long test_file_size(const char *path);

#endif
