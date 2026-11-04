// PC test for the IIgs disks (kegs_machine.c): which disk boots from which
// slot, writes reaching the image file, WRITE PROTECT, and the startup slot
// in battery RAM.
//
// Usage: kegs_disk_test <rom03> <rom01> <dos33.dsk> <prodos.po> <scratch dir> [gsos.po]
// The disks are copied into the scratch dir first, so the originals are
// never written. Exits 77 (ctest: skipped) when a file isn't there; the
// GS/OS check is skipped alone without its disk.

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include "defc.h"
#include "kegs_machine.h"

#define SKIP 77

extern byte *g_slow_memory_ptr;
extern int g_cur_a2_stat;

static int s_fail;
static FILE *s_out;
#define CHECK(cond, ...) do { \
    if (cond) { fprintf(s_out, "ok    "); } else { fprintf(s_out, "FAIL  "); s_fail++; } \
    fprintf(s_out, __VA_ARGS__); fprintf(s_out, "\n"); } while (0)

static void run(int frames) {
    for (int i = 0; i < frames; i++) {
        kegs_machine_pad_frame();
        kegs_machine_frame();
    }
}

static int screen_contains(const char *want) {
    static const int rows[24] = {
        0x400,0x480,0x500,0x580,0x600,0x680,0x700,0x780,
        0x428,0x4a8,0x528,0x5a8,0x628,0x6a8,0x728,0x7a8,
        0x450,0x4d0,0x550,0x5d0,0x650,0x6d0,0x750,0x7d0 };
    for (int r = 0; r < 24; r++) {
        char line[41];
        for (int c = 0; c < 40; c++) {
            int ch = g_slow_memory_ptr[rows[r] + c] & 0x7f;
            line[c] = (ch < 0x20) ? (char)(ch + 0x40) : (char)ch;
        }
        line[40] = 0;
        if (strstr(line, want)) return 1;
    }
    return 0;
}

static void type(const char *s) {
    for (; *s; s++) kegs_machine_type(*s);
}

static int copy_file(const char *from, const char *to) {
    FILE *in = fopen(from, "rb"), *out = in ? fopen(to, "wb") : NULL;
    if (!out) {
        if (in) fclose(in);
        return -1;
    }
    char buf[65536];
    size_t n;
    while ((n = fread(buf, 1, sizeof buf, in)) > 0) fwrite(buf, 1, n, out);
    fclose(in);
    fclose(out);
    return 0;
}

static unsigned long long file_hash(const char *path) {
    FILE *f = fopen(path, "rb");
    unsigned long long h = 1469598103934665603ULL;
    int c;
    if (!f) return 0;
    while ((c = fgetc(f)) != EOF) { h ^= (unsigned)c; h *= 1099511628211ULL; }
    fclose(f);
    return h;
}

// A new machine with [disk] in [slot] drive 1, booted the way the app does:
// the startup slot set to that slot.
static void boot(const char *rom, const char *disk, int slot) {
    kegs_machine_new(rom, NULL, 0, NULL, 0);
    if (disk) kegs_machine_insert(slot, 0, disk);
    kegs_machine_set_startup_slot(disk ? slot : 0);
    run(900);
}

int main(int argc, char **argv) {
    if (argc < 6) {
        fprintf(stderr, "usage: %s <rom03> <rom01> <dos33.dsk> <prodos.po> <scratch dir>\n", argv[0]);
        return 2;
    }
    for (int i = 1; i <= 4; i++) {
        if (access(argv[i], R_OK)) {
            printf("skipped: \"%s\" isn't there (see kegs/CMakeLists.txt)\n", argv[i]);
            return SKIP;
        }
    }
    char rom03[1024], rom01[1024], dos_src[1024], prodos_src[1024], gsos_src[1024] = "";
    if (!realpath(argv[1], rom03) || !realpath(argv[2], rom01) ||
        !realpath(argv[3], dos_src) || !realpath(argv[4], prodos_src)) return 2;
    if (argc > 6 && !realpath(argv[6], gsos_src)) gsos_src[0] = 0;
    if (chdir(argv[5])) return 2;
    char dos[] = "dos33.dsk", prodos[] = "prodos.po", gsos[1024] = "";
    if (copy_file(dos_src, dos) || copy_file(prodos_src, prodos)) {
        fprintf(stderr, "can't copy the disks into %s\n", argv[5]);
        return 2;
    }
    // Optional 6th argument: a GS/OS 800 KB disk (copied too).
    if (argc > 6 && gsos_src[0] && !copy_file(gsos_src, "gsos.po")) strcpy(gsos, "gsos.po");

    s_out = fdopen(dup(1), "w");
    setvbuf(s_out, NULL, _IONBF, 0);
    freopen("kegs.log", "w", stdout);       // KEGS's printf noise

    unlink("config.kegs");                  // fresh battery RAM
    if (kegs_machine_start("config.kegs", rom03)) return 4;

    // Without a startup slot the ROM scans slot 7, then 5: a 5.25" disk
    // alone in slot 6 never boots (smartport.c do_c700).
    kegs_machine_new(rom03, NULL, 0, NULL, 0);
    kegs_machine_insert(6, 0, dos);
    run(900);
    CHECK(screen_contains("Check startup device!"),
          "5.25\" disk, startup slot left on scan: not booted (why the app sets it)");

    for (int r = 0; r < 2; r++) {
        const char *rom = r ? rom01 : rom03;
        const char *name = r ? "ROM 01" : "ROM 03";
        boot(rom, dos, 6);
        CHECK(screen_contains("DOS VERSION 3.3") && kegs_machine_startup_slot() == 6,
              "%s: DOS 3.3 disk in slot 6 boots with startup slot 6", name);
        boot(rom, prodos, 6);
        CHECK(screen_contains("S6,D1:/PRODOS"),
              "%s: ProDOS disk in slot 6 boots (Bitsy Bye: S6,D1:/PRODOS...)", name);
        boot(rom, NULL, 0);
        CHECK(screen_contains("Check startup device!") && kegs_machine_startup_slot() == 0,
              "%s: no disk, startup slot back to scan: Check startup device!", name);
    }

    // A 3.5" disk (slot 5) with startup slot 5: GS/OS boots into super
    // hi-res (its boot screen and then the desktop are SHR, not text).
    if (gsos[0]) {
        kegs_machine_new(rom03, NULL, 0, NULL, 0);
        kegs_machine_insert(5, 0, gsos);
        kegs_machine_set_startup_slot(5);
        int shr = 0, lit35 = 0, sides = 0;
        for (int i = 0; i < 900 && !shr; i++) {
            run(1);
            shr = (g_cur_a2_stat & ALL_STAT_SUPER_HIRES) != 0;
            KegsDriveLight d = kegs_machine_drive_light(5, 0);
            lit35 |= d.light == 1;
            if (d.light) sides |= 1 << d.side;
        }
        CHECK(shr && kegs_machine_startup_slot() == 5,
              "GS/OS 3.5\" disk in slot 5 boots (super hi-res) with startup slot 5");
        CHECK(lit35, "GS/OS boot lights the 3.5\" drive (reading)");
        CHECK(sides == 3, "GS/OS boot reads both sides of the 3.5\" disk (sides seen %#x)", sides);
    } else {
        fprintf(s_out, "skip  GS/OS 3.5\" boot (no GS/OS disk)\n");
    }

    // The startup slot is kept in config.kegs (battery RAM lines).
    boot(rom03, dos, 6);
    run(200);                               // KEGS writes config.kegs on its own
    {
        FILE *f = fopen("config.kegs", "r");
        int found = 0;
        char line[512];
        while (f && fgets(line, sizeof line, f)) {
            // bram3[20] = ... : bytes 0x20-0x2f; byte 40 (0x28) is the 9th.
            unsigned v[16];
            if (!strncmp(line, "bram3[20] =", 11) &&
                sscanf(line + 11, "%x %x %x %x %x %x %x %x %x", &v[0], &v[1], &v[2], &v[3],
                       &v[4], &v[5], &v[6], &v[7], &v[8]) == 9) {
                found = (v[8] == 6);
            }
        }
        if (f) fclose(f);
        CHECK(found, "startup slot 6 saved to config.kegs (bram3 byte 0x28)");
    }

    // Writes reach the image: DOS 3.3 SAVE. The drive light shows reading
    // and writing on drive 1 only, and goes off when the motor stops.
    unsigned long long before = file_hash(dos);
    type("10 PRINT 42\r");
    run(30);
    {
        CHECK(kegs_machine_drive_light(6, 0).light == 0, "drive light off at the prompt");
        type("SAVE TESTX\r");
        int seen_read = 0, seen_write = 0, other = 0, max_track = 0;
        for (int i = 0; i < 900; i++) {
            run(1);
            KegsDriveLight d = kegs_machine_drive_light(6, 0);
            seen_read |= d.light == 1;
            seen_write |= d.light == 2;
            if (d.light && d.track > max_track) max_track = d.track;
            other |= kegs_machine_drive_light(6, 1).light | kegs_machine_drive_light(5, 0).light;
        }
        CHECK(seen_read && seen_write && !other,
              "SAVE lights drive 1: read %d, write %d; other drives dark %d", seen_read, seen_write, !other);
        // DOS 3.3 keeps its catalog on track 17.
        CHECK(max_track >= 17 && max_track < 35, "drive light's track reaches the catalog (T%d)", max_track);
        KegsDriveLight after = kegs_machine_drive_light(6, 0);
        CHECK(after.light == 0 && after.selected && after.side == -1,
              "drive light off after the SAVE, drive 1 still selected, 5.25\" has no side");
    }
    kegs_machine_flush_all();
    CHECK(file_hash(dos) != before, "DOS 3.3 SAVE changed the disk image");

    // WRITE PROTECT: the same SAVE fails and the image stays as it is.
    CHECK(kegs_machine_set_write_protect(6, 0, 1) == 0 && kegs_machine_write_protected(6, 0),
          "write protect on");
    before = file_hash(dos);
    type("SAVE TESTY\r");
    run(900);
    kegs_machine_flush_all();
    CHECK(screen_contains("WRITE PROTECTED") && file_hash(dos) == before,
          "protected: SAVE says WRITE PROTECTED, image unchanged");
    CHECK(kegs_machine_set_write_protect(6, 0, 0) == 0 && !kegs_machine_write_protected(6, 0),
          "write protect off");
    CHECK(kegs_machine_set_write_protect(6, 1, 1) == -3, "empty drive: write protect says -3");
    CHECK(kegs_machine_has_disk(6, 0) && !kegs_machine_has_disk(6, 1) && !kegs_machine_has_disk(5, 0),
          "has_disk: slot 6 drive 1 only");

    fprintf(s_out, "%s\n", s_fail ? "SOME CHECKS FAILED" : "all checks passed");
    return s_fail ? 1 : 0;
}
