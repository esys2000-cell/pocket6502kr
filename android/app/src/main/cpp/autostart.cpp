// See autostart.h.
#include "autostart.h"

#include "StdAfx.h"
#include "Core.h"
#include "CPU.h"
#include "Memory.h"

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

// DOS has loaded itself: a RUN / BRUN / EXEC command and a name (not blank).
// Before that both are empty ($9E42 = $00).
bool dosReady() {
    const BYTE command = mem[kCommandAt];
    const BYTE first = mem[kNameAt];
    return (command == CMD_RUN || command == CMD_BRUN || command == CMD_EXEC) &&
        (first & 0x80) && first != 0xA0;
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
    std::memcpy(mem + kNameAt, gName, kNameLength);
    mem[kCommandAt] = gCommand;
    gSwapped = true;
    gSwappedAt = g_nCumulativeCycles;
    gCopiesAtSwap = copiesOfName();
    // The motor-off wrap has done its job; the confirmation runs per frame.
    restoreIo();
}

// Every access goes on to the real drive; on motor off, the check runs first.
// (check() may put the real entries back, so the real handler is read before.)
BYTE __stdcall ioRead(WORD pc, WORD addr, BYTE write, BYTE value, ULONG cycles) {
    const iofunction real = gDiskRead;
    if ((addr & 0xF) == 0x8) check();   // $C0E8: drive motor off
    return real(pc, addr, write, value, cycles);
}
BYTE __stdcall ioWrite(WORD pc, WORD addr, BYTE write, BYTE value, ULONG cycles) {
    const iofunction real = gDiskWrite;
    if ((addr & 0xF) == 0x8) check();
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
    check();   // the backup, for a DOS that doesn't switch the motor off first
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

Result result() { return gResult; }

} // namespace autostart
