// See autostart.h.
#include "autostart.h"

#include "StdAfx.h"
#include "Core.h"
#include "CPU.h"
#include "Memory.h"
#include "CardManager.h"
#include "Speaker.h"
#include "NTSC.h"

#include <cstring>

namespace autostart {
namespace {

constexpr int kNameAt = 0xAA75;     // DOS 3.3: the greeting program's name, 30 characters
constexpr int kCommandAt = 0x9E42;  // DOS 3.3: the greeting command
constexpr int kNameLength = 30;
constexpr int kDosFrom = 0x9D00;    // where DOS 3.3 sits, for finding its copy of the name
constexpr int kDosTo = 0xC000;
constexpr int kSlot6Io = 0x0E;      // $C0E0-$C0EF in IORead / IOWrite
constexpr double kGiveUpSeconds = 10.0;   // no DOS seen by then: boot normally
constexpr double kConfirmSeconds = 5.0;   // written, but DOS didn't take it by then

Result gResult = NONE;
bool gSwapped = false;
unsigned char gName[kNameLength];   // high-bit ASCII, padded with $A0, as DOS keeps it
int gNameChars = 0;
unsigned char gCommand = 0;
unsigned __int64 gArmedAt = 0;
unsigned __int64 gSwappedAt = 0;
int gCopiesAtSwap = 0;

iofunction gDiskRead = nullptr;
iofunction gDiskWrite = nullptr;

// The wrap on slot 6's I/O (below).
BYTE __stdcall ioRead(WORD pc, WORD addr, BYTE write, BYTE value, ULONG cycles);
BYTE __stdcall ioWrite(WORD pc, WORD addr, BYTE write, BYTE value, ULONG cycles);

unsigned __int64 cyclesFor(double seconds) {
    return static_cast<unsigned __int64>(Get6502BaseClock() * seconds);
}

// Writes as the CPU does: through AppleWin, which marks the page as changed.
// A plain write to `mem` is lost from save states: saving copies only the
// pages marked changed into the RAM that is saved.
void writeMemory(int address, const unsigned char *data, int length) {
    for (int i = 0; i < length; i++) {
        WriteByteToMemory(static_cast<uint16_t>(address + i), data[i]);
    }
}
void writeMemory(int address, unsigned char value) {
    WriteByteToMemory(static_cast<uint16_t>(address), value);
}

// The name slot as it was at the first disk access (power-on memory, before
// any of DOS is loaded), and as it was at the previous per-frame check.
unsigned char gNameAtStart[kNameLength];
bool gHaveStart = false;
unsigned char gNameLastFrame[kNameLength];
bool gHaveLastFrame = false;

// DOS has loaded itself: a RUN / BRUN / EXEC command, and the name slot no
// longer holds what it held before DOS loaded. "Changed", not "looks like a
// name": names may hold inverse characters (catalog art, e.g. YACHT RACE's
// "X ****APPLE][ (GAME)****"). And not just the command: some DOS versions
// load the command's page before the name's (usotsuki's cracks); swapping
// then, DOS loaded its own name over ours but kept our command (BRUN HELLO:
// a `]` prompt).
bool dosReady() {
    if (!gHaveStart) return false;
    const BYTE command = mem[kCommandAt];
    if (command != CMD_RUN && command != CMD_BRUN && command != CMD_EXEC) return false;
    if (mem[kNameAt] == 0xA0) return false;   // a blank name: nothing to run
    return std::memcmp(mem + kNameAt, gNameAtStart, kNameLength) != 0;
}

// How often DOS's area holds our name followed by a space (or the full 30
// characters). Counted right after writing it (our own copy at $AA75) and
// then each frame: one more means DOS copied it to run it.
int copiesOfName() {
    const int length = gNameChars < kNameLength ? gNameChars + 1 : kNameLength;
    int count = 0;
    for (int a = kDosFrom; a + length <= kDosTo; a++) {
        if (mem[a] == gName[0] && std::memcmp(mem + a, gName, length) == 0) count++;
    }
    return count;
}

void restoreIo() {
    // Only if the entries are still ours: AppleWin may have rebuilt the table
    // (a card change), and its new entries must stay.
    if (gDiskRead && IORead[kSlot6Io] == ioRead) IORead[kSlot6Io] = gDiskRead;
    if (gDiskWrite && IOWrite[kSlot6Io] == ioWrite) IOWrite[kSlot6Io] = gDiskWrite;
    gDiskRead = nullptr;
    gDiskWrite = nullptr;
}

void finish(Result r) {
    gResult = r;
    restoreIo();
}

// The check: once DOS is loaded, write our name and command, once.
void check() {
    if (gResult != WAITING || gSwapped || !dosReady()) return;
    writeMemory(kNameAt, gName, kNameLength);
    writeMemory(kCommandAt, gCommand);
    gSwapped = true;
    gSwappedAt = g_nCumulativeCycles;
    gCopiesAtSwap = copiesOfName();
    // The motor-off wrap has done its job; the confirmation runs per frame.
    restoreIo();
}

// Every access goes on to the real drive; on motor off, the check runs first.
// (check() may put the real entries back, so the real handler is read before.)
// The first access (the boot ROM starting the drive) takes the snapshot.
void onAccess(WORD addr) {
    if (!gHaveStart) {
        std::memcpy(gNameAtStart, mem + kNameAt, kNameLength);
        gHaveStart = true;
    }
    if ((addr & 0xF) == 0x8) check();   // $C0E8: drive motor off
}
BYTE __stdcall ioRead(WORD pc, WORD addr, BYTE write, BYTE value, ULONG cycles) {
    const iofunction real = gDiskRead;
    onAccess(addr);
    return real(pc, addr, write, value, cycles);
}
BYTE __stdcall ioWrite(WORD pc, WORD addr, BYTE write, BYTE value, ULONG cycles) {
    const iofunction real = gDiskWrite;
    onAccess(addr);
    return real(pc, addr, write, value, cycles);
}

} // namespace

unsigned char commandForType(char type) {
    switch (type) {
        case 'A': case 'I': return CMD_RUN;
        case 'B': return CMD_BRUN;
        case 'T': return CMD_EXEC;
        default: return 0;
    }
}

bool arm(const std::string &name, unsigned char command) {
    cancel();
    gResult = NONE;
    if (name.empty() || name.size() > kNameLength) return false;
    if (command != CMD_RUN && command != CMD_BRUN && command != CMD_EXEC) return false;
    for (int i = 0; i < kNameLength; i++) {
        gName[i] = i < static_cast<int>(name.size())
            ? static_cast<unsigned char>(name[i] | 0x80) : 0xA0;
    }
    gNameChars = static_cast<int>(name.size());
    gCommand = command;
    gSwapped = false;
    gHaveStart = false;
    gHaveLastFrame = false;
    gArmedAt = g_nCumulativeCycles;
    gResult = WAITING;
    gDiskRead = IORead[kSlot6Io];
    gDiskWrite = IOWrite[kSlot6Io];
    IORead[kSlot6Io] = ioRead;
    IOWrite[kSlot6Io] = ioWrite;
    return true;
}

void afterFrame() {
    if (gResult != WAITING) return;
    // The backup, for a DOS that doesn't switch the motor off first. A frame
    // can end while DOS is still copying a sector into memory (a half-written
    // name), so here the name must also be the same as at the last frame.
    // (Motor off comes after a whole read: no such worry there.)
    if (!gSwapped) {
        const bool steady = gHaveLastFrame &&
            std::memcmp(mem + kNameAt, gNameLastFrame, kNameLength) == 0;
        std::memcpy(gNameLastFrame, mem + kNameAt, kNameLength);
        gHaveLastFrame = true;
        if (steady) check();
    }
    const unsigned __int64 now = g_nCumulativeCycles;
    if (gSwapped) {
        if (copiesOfName() > gCopiesAtSwap) finish(STARTED);
        else if (now - gSwappedAt > cyclesFor(kConfirmSeconds)) finish(NOT_USED);
    } else if (now - gArmedAt > cyclesFor(kGiveUpSeconds)) {
        finish(GAVE_UP);
    }
}

void cancel() {
    if (gResult == WAITING) gResult = CANCELLED;
    restoreIo();
}

bool startDirect(int address, const unsigned char *data, int length, const unsigned char *tsList) {
    cancel();
    gResult = NONE;
    if (!data || !tsList || length <= 0 || address < 0 || address + length > 0xC000) return false;

    // Instruction by instruction until the boot ROM jumps to the boot sector
    // (about 1.7 s from power-on). The cards and the speaker are told the
    // cycles as a frame would, in 1 ms batches.
    constexpr int kBootSector = 0x0801;
    const unsigned __int64 limit = cyclesFor(5.0);
    const uint32_t batch = static_cast<uint32_t>(Get6502BaseClock() / 1000.0);
    const UINT perFrame = NTSC_GetCyclesPerFrame();
    unsigned __int64 ran = 0;
    uint32_t pending = 0;
    while (regs.pc != kBootSector && ran < limit) {
        const uint32_t cycles = CpuExecute(1, false);
        ran += cycles;
        pending += cycles;
        if (pending >= batch) {
            GetCardMgr().Update(pending);
            SpkrUpdate(pending);
            g_dwCyclesThisFrame = (g_dwCyclesThisFrame + pending) % perFrame;
            pending = 0;
        }
    }
    if (pending) {
        GetCardMgr().Update(pending);
        SpkrUpdate(pending);
        g_dwCyclesThisFrame = (g_dwCyclesThisFrame + pending) % perFrame;
    }
    // That ran ~1.7 s of sound in a fraction of the time, over a sound buffer
    // that holds 0.37 s. Left there, the buffer reads as empty (silence,
    // the beep lost) and AppleWin slows the CPU for seconds to drain it
    // (the stutter). Start the speaker afresh, as a machine reset does.
    SpkrReset();
    g_nCpuCyclesFeedback = 0;
    if (regs.pc != kBootSector) {
        gResult = GAVE_UP;
        return false;
    }

    // Beautiful Boot's hand-off first, then the file: a file that loads
    // over $0200-$04FF keeps its own bytes.
    writeMemory(0x200, tsList, 256);
    writeMemory(0x42, 0x00);
    writeMemory(0x43, 0x03);
    writeMemory(0x478, 0x00);
    writeMemory(address, data, length);
    regs.pc = static_cast<WORD>(address);
    gResult = DIRECT;
    return true;
}

Result result() { return gResult; }

} // namespace autostart
