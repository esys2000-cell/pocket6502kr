// START A PROGRAM (DISK_BROWSER_DESIGN.md, "START A TITLE DIRECTLY"): when DOS 3.3
// boots, it runs its greeting program from two places in memory, the name at
// $AA75 and the command at $9E42. Between DOS being loaded and DOS reading
// them, this writes the chosen file's name and command there, so DOS starts
// that file instead of the disk's menu. Only memory changes; the disk is
// never written.
//
// No JNI or Android here, so a desktop test program can use the same code.
// Every function must be called with the machine's lock held (gEmuMutex in
// the app), as they touch the CPU's memory and AppleWin's I/O table.
#pragma once

#include <string>

namespace autostart {

enum Result {
    NONE = 0,       // nothing asked for this boot
    WAITING = 1,    // armed: waiting for DOS
    STARTED = 2,    // DOS used our name
    GAVE_UP = 3,    // no standard DOS 3.3 seen in time: booted normally
    NOT_USED = 4,   // the name was written, but DOS never ran it
    CANCELLED = 5,  // RESET, a disk swap, a state load or a stop came first
    DIRECT = 6      // started without DOS: loaded and jumped to (startDirect)
};

/** DOS command bytes for $9E42. */
constexpr unsigned char CMD_RUN = 0x06;
constexpr unsigned char CMD_BRUN = 0x34;
constexpr unsigned char CMD_EXEC = 0x14;

/** The command for a DOS 3.3 file type letter (A, I, B, T); 0 if it can't be started. */
unsigned char commandForType(char type);

/**
 * Arms for the boot that's about to run: [name] as in the DOS catalog (at
 * most 30 characters), [command] one of the CMD_ values. Wraps slot 6's
 * entry in the I/O table, so the check runs when the drive motor is switched
 * off. Call after the machine is built (AppleWin fills the table then).
 * Returns false (and stays NONE) for an empty name or an unknown command.
 */
bool arm(const std::string &name, unsigned char command);

/** After every video frame: the backup check, the confirmation and the time limits. */
void afterFrame();

/**
 * START A PROGRAM without DOS, for a binary file on a disk whose boot sector
 * isn't DOS 3.3's (a loader such as Beautiful Boot: START_WITHOUT_DOS.md).
 * Runs the machine from power-on until the boot ROM is about to run the
 * disk's boot sector ($0801), then, instead of it: puts what Beautiful Boot
 * leaves for its files in memory ([tsList], the file's first track/sector
 * list, at $0200; ($42) = $0300; $0478 = 0), copies [data] ([length] bytes,
 * the file without its 4-byte header) to [address] and jumps there.
 *
 * Call right after the machine is built, before its first frame. Returns
 * true (result DIRECT) once it has jumped; false (GAVE_UP: the machine just
 * goes on booting) when the boot ROM didn't get there, or for bad arguments
 * (NONE). The file must end below $C000.
 */
bool startDirect(int address, const unsigned char *data, int length, const unsigned char *tsList);

/** RESET, a disk swap, a state load or a stop: stops waiting, puts the I/O table back. */
void cancel();

Result result();

} // namespace autostart
