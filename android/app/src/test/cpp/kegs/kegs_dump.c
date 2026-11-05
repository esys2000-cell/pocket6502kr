// See kegs_dump.h.

#include <stdio.h>
#include "defc.h"
#include "kegs_dump.h"

extern char __data_start[], _end[];
extern byte *g_memory_ptr;
extern byte *g_slow_memory_ptr;
extern word32 g_mem_size_total;

void kegs_dump_state(const char *path) {
    FILE *f = fopen(path, "wb");
    if (!f) return;
    unsigned long long base = (unsigned long long)(size_t)__data_start;
    unsigned long long len = (unsigned long long)(_end - __data_start);
    fwrite(&base, 8, 1, f);
    fwrite(&len, 8, 1, f);
    fwrite(__data_start, 1, len, f);
    unsigned long long n = g_mem_size_total;
    fwrite(&n, 8, 1, f);
    fwrite(g_memory_ptr, 1, n, f);
    n = 128 * 1024;
    fwrite(&n, 8, 1, f);
    fwrite(g_slow_memory_ptr, 1, n, f);
    fclose(f);
}
