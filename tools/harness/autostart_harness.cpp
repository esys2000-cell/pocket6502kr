// START A PROGRAM on the desktop: runs the app's autostart.cpp (android/families/apple/src/main/cpp/applewin)
// the way the app does: arm once the machine is built, afterFrame() after
// every frame. See README.md.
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
#include "autostart.h"
#include "Interface.h"
#include "Video.h"

#include <cstdio>
#include <cstdlib>
#include <string>

struct HeadlessFrame : public common2::GNUFrame {
    using common2::GNUFrame::GNUFrame;
    void VideoPresentScreen() override {}
    std::shared_ptr<SoundBuffer> CreateSoundBuffer(uint32_t, uint32_t, int, const char *) override { return nullptr; }
    int FrameMessageBox(LPCSTR, LPCSTR, UINT) override { return IDOK; }
};

int main(int argc, char **argv) {
    const double speed = getenv("SPEED") ? atof(getenv("SPEED")) : 1.0;
    common2::EmulatorOptions options;
    options.fixedSpeed = true; options.noAudio = true; options.headless = true; options.autoBoot = true;
    options.disk1 = argv[1];
    const LoggerContext logger(false);
    const RegistryContext registry(std::make_shared<common2::PTreeRegistry>());
    auto paddle = std::make_shared<Paddle>();
    auto frame = std::make_shared<HeadlessFrame>(options);
    const common2::CommonInitialisation init(frame, paddle, options);
    UseClockMultiplier(speed);
    iofunction before = IORead[0x0E];
    if (!autostart::arm(argv[2], autostart::commandForType(argv[3][0]))) { printf("ARM-FAILED\n"); return 1; }
    const uint64_t perFrame = (uint64_t)(g_fCurrentCLK6502 / 60.0);
    int frames = 0;
    while (autostart::result() == autostart::WAITING && frames < 60 * 60) {
        const DWORD ran = CpuExecute((uint32_t)perFrame, false);
        GetCardMgr().Update(ran);
        autostart::afterFrame();
        frames++;
    }
    static const char *names[] = {"NONE", "WAITING", "STARTED", "GAVE_UP", "NOT_USED", "CANCELLED"};
    printf("%s frames=%d io_restored=%d\n", names[autostart::result()], frames, IORead[0x0E] == before);
    if (getenv("SCREEN")) {
        for (int f = 0; f < 60 * atoi(getenv("SCREEN")); f++) { const DWORD ran = CpuExecute((uint32_t)perFrame, false); GetCardMgr().Update(ran); }
        static const int base[24] = {0x400,0x480,0x500,0x580,0x600,0x680,0x700,0x780,0x428,0x4A8,0x528,0x5A8,0x628,0x6A8,0x728,0x7A8,0x450,0x4D0,0x550,0x5D0,0x650,0x6D0,0x750,0x7D0};
        printf("video mode %08X pc=%04X\n", GetVideo().GetVideoMode(), regs.pc);
        for (int r = 0; r < 24; r++) { std::string s; for (int c = 0; c < 40; c++) { char ch = mem[base[r] + c] & 0x7f; if (ch < 32) ch += 64; s += ch; } while (!s.empty() && s.back() == ' ') s.pop_back(); if (!s.empty()) printf("|%s\n", s.c_str()); }
    }
    return 0;
}
