// START A PROGRAM experiment: start a binary (B) file without DOS.
//
// Boots DISK in drive 1 as an Apple IIe. When the Disk II boot ROM has loaded
// the disk's boot sector and is about to run it ($0801), the boot sector is
// not run: the file NAME is read from the disk's DOS 3.3 catalog (VTOC at
// track 17), copied to its load address, and the CPU jumps there, the way
// BRUN or a loader such as Beautiful Boot would. The disk is never written.
//
// Usage: direct_harness DISK NAME [SECONDS]   (default 8 emulated seconds)
// Prints the result, the video mode and the text screen, and writes the
// memory at the end to DUMP (default direct.mem next to the binary) for hgr.py.
#include "StdAfx.h"
#include "frontends/common2/gnuframe.h"
#include "frontends/common2/programoptions.h"
#include "frontends/common2/commoncontext.h"
#include "frontends/common2/ptreeregistry.h"
#include "linux/context.h"
#include "linux/paddle.h"
#include "Core.h"
#include "CPU.h"
#include "Memory.h"
#include "CardManager.h"
#include "Interface.h"
#include "Video.h"

#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <unistd.h>
#include <string>
#include <vector>

void addKeyToBuffer(BYTE key);   // AppleWin (linux/duplicates/Keyboard.cpp)

struct HeadlessFrame : public common2::GNUFrame {
    using common2::GNUFrame::GNUFrame;
    void VideoPresentScreen() override {}
    std::shared_ptr<SoundBuffer> CreateSoundBuffer(uint32_t, uint32_t, int, const char *) override { return nullptr; }
    int FrameMessageBox(LPCSTR, LPCSTR, UINT) override { return IDOK; }
};

namespace {

std::vector<unsigned char> gDisk;   // a 140 KB DOS-order image

const unsigned char *sector(int t, int s) {
    if (t < 0 || t > 34 || s < 0 || s > 15) return nullptr;
    return &gDisk[(t * 16 + s) * 256];
}

// The file's bytes as DOS stores them (for B: 2-byte address, 2-byte length, data).
bool readFile(const std::string &want, std::vector<unsigned char> &out, int &type) {
    const unsigned char *vtoc = sector(17, 0);
    if (!vtoc || vtoc[3] != 3) return false;
    int t = vtoc[1], s = vtoc[2], guard = 0;
    while (t && guard++ < 32) {
        const unsigned char *c = sector(t, s);
        if (!c) return false;
        for (int i = 0; i < 7; i++) {
            const unsigned char *e = c + 0x0B + i * 35;
            if (e[0] == 0 || e[0] == 0xFF) continue;
            std::string name;
            for (int k = 0; k < 30; k++) name += char(e[3 + k] & 0x7F);
            while (!name.empty() && name.back() == ' ') name.pop_back();
            if (name != want) continue;
            type = e[2] & 0x7F;
            int lt = e[0], ls = e[1], lists = 0;
            while (lt && lists++ < 64) {            // the track/sector list chain
                const unsigned char *list = sector(lt, ls);
                if (!list) return false;
                for (int p = 0; p < 122; p++) {
                    const int dt = list[12 + p * 2], ds = list[13 + p * 2];
                    if (dt == 0 && ds == 0) return true;   // end of file
                    const unsigned char *d = sector(dt, ds);
                    if (!d) return false;
                    out.insert(out.end(), d, d + 256);
                }
                lt = list[1]; ls = list[2];
            }
            return true;
        }
        t = c[1]; s = c[2];
    }
    return false;
}

void printScreen() {
    static const int base[24] = {0x400,0x480,0x500,0x580,0x600,0x680,0x700,0x780,0x428,0x4A8,0x528,0x5A8,
                                 0x628,0x6A8,0x728,0x7A8,0x450,0x4D0,0x550,0x5D0,0x650,0x6D0,0x750,0x7D0};
    for (int r = 0; r < 24; r++) {
        std::string s;
        for (int c = 0; c < 40; c++) { char ch = mem[base[r] + c] & 0x7f; if (ch < 32) ch += 64; s += ch; }
        while (!s.empty() && s.back() == ' ') s.pop_back();
        if (!s.empty()) printf("|%s\n", s.c_str());
    }
}

} // namespace

int main(int argc, char **argv) {
    if (argc < 3) { fprintf(stderr, "usage: direct_harness DISK NAME [SECONDS]\n"); return 2; }
    const int seconds = argc > 3 ? atoi(argv[3]) : 8;
    FILE *f = fopen(argv[1], "rb");
    if (!f) { printf("NO-DISK\n"); return 1; }
    gDisk.resize(143360);
    const size_t got = fread(gDisk.data(), 1, gDisk.size(), f);
    fclose(f);
    if (got != gDisk.size()) { printf("NOT-140K\n"); return 1; }

    std::vector<unsigned char> file;
    int type = -1;
    if (!readFile(argv[2], file, type)) { printf("NOT-IN-CATALOG\n"); return 1; }
    if (type != 0x04 && type != 0x40) { printf("NOT-BINARY type=%02X\n", type); return 1; }
    if (file.size() < 4) { printf("EMPTY\n"); return 1; }
    const int address = file[0] | file[1] << 8;
    const int length = file[2] | file[3] << 8;
    if (length == 0 || address + length > 0xC000 || 4 + length > (int)file.size()) {
        printf("BAD-HEADER address=%04X length=%04X\n", address, length); return 1;
    }

    common2::EmulatorOptions options;
    options.fixedSpeed = true; options.noAudio = true; options.headless = true; options.autoBoot = true;
    options.disk1 = argv[1];
    const LoggerContext logger(false);
    const RegistryContext registry(std::make_shared<common2::PTreeRegistry>());
    auto paddle = std::make_shared<Paddle>();
    auto frame = std::make_shared<HeadlessFrame>(options);
    const common2::CommonInitialisation init(frame, paddle, options);

    // MENUKEY=C: the reference run. Don't load anything; boot the disk as it
    // is and press C after 5 seconds, as a person picking from its menu would.
    const char *menuKey = getenv("MENUKEY");
    const uint64_t perFrame = (uint64_t)(g_fCurrentCLK6502 / 60.0);
    if (menuKey) {
        for (int i = 0; i < 60 * 5; i++) { const DWORD ran = CpuExecute((uint32_t)perFrame, false); GetCardMgr().Update(ran); }
        addKeyToBuffer((BYTE)menuKey[0]);
        printf("PRESSED %c\n", menuKey[0]);
    } else {
        // Run until the boot ROM jumps into the boot sector.
        uint64_t steps = 0;
        while (regs.pc != 0x0801 && steps++ < 20000000) CpuExecute(1, false);
        if (regs.pc != 0x0801) { printf("NEVER-REACHED-0801\n"); return 1; }
        std::memcpy(mem + address, file.data() + 4, length);
        regs.pc = static_cast<WORD>(address);
        printf("JUMPED address=%04X length=%04X\n", address, length);
    }

    for (int i = 0; i < 60 * seconds; i++) {
        const DWORD ran = CpuExecute((uint32_t)perFrame, false);
        GetCardMgr().Update(ran);
    }
    printf("video mode %08X pc=%04X\n", GetVideo().GetVideoMode(), regs.pc);
    printScreen();
    // AppleWin may change the working directory: write the dump next to the binary.
    std::string dump = getenv("DUMP") ? getenv("DUMP") : "";
    if (dump.empty()) {
        char self[4096] = {0};
        const ssize_t n = readlink("/proc/self/exe", self, sizeof self - 1);
        std::string dir = n > 0 ? std::string(self, n) : std::string("./direct_harness");
        dump = dir.substr(0, dir.rfind('/') + 1) + "direct.mem";
    }
    if (FILE *o = fopen(dump.c_str(), "wb")) { fwrite(mem, 1, 0x10000, o); fclose(o); }
    return 0;
}
