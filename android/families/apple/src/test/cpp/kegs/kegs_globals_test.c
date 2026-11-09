// Every global in kegs_globals.h has the size KEGS defines it with.
//
// The glue sees KEGS's globals only through kegs_globals.h's declarations;
// C can't check them against definitions in other files. The linker can:
// each symbol's size is in this executable's symbol table. nm's list is
// given as the argument (CMake runs nm on this binary after linking).
//
// Usage: kegs_globals_test <nm -S output of this binary>

#include <stdio.h>
#include <string.h>
#include "kegs_globals.h"

typedef struct {
    const char *name;
    const void *addr;           // links in the KEGS file defining it
    size_t size;
} Declared;

#define KEGS_ENTRY(type, name, dims) { #name, &(name), sizeof(name) },
static const Declared s_declared[] = { KEGS_GLOBALS(KEGS_ENTRY) };
#undef KEGS_ENTRY

#define NUM_DECLARED (sizeof s_declared / sizeof s_declared[0])

int main(int argc, char **argv) {
    if (argc != 2) {
        fprintf(stderr, "usage: %s <nm -S output>\n", argv[0]);
        return 2;
    }
    FILE *f = fopen(argv[1], "r");
    if (!f) return 2;
    size_t found[NUM_DECLARED];
    memset(found, 0, sizeof found);
    char line[512];
    while (fgets(line, sizeof line, f)) {
        unsigned long long addr, size;
        char kind, name[256];
        if (sscanf(line, "%llx %llx %c %255s", &addr, &size, &kind, name) != 4) continue;
        for (size_t i = 0; i < NUM_DECLARED; i++) {
            if (!strcmp(name, s_declared[i].name)) found[i] = (size_t)size;
        }
    }
    fclose(f);
    int fail = 0;
    for (size_t i = 0; i < NUM_DECLARED; i++) {
        if (found[i] != s_declared[i].size) {
            printf("FAIL  %s: declared %zu bytes, KEGS defines %zu\n", s_declared[i].name,
                   s_declared[i].size, found[i]);
            fail++;
        }
    }
    if (fail) printf("%d of %zu FAILED\n", fail, NUM_DECLARED);
    else printf("all %zu match\n", NUM_DECLARED);
    return fail ? 1 : 0;
}
