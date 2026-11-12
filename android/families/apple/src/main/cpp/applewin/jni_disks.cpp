// Floppy and hard disks (insert, eject, flush, drive lights) and save states.
#include "jni_internal.h"
#include "autostart.h"

using namespace pocket6502;

extern "C" {

// Disk insert/eject hold gEmuMutex, so the emulator thread simply waits
// between two frames. (They used to stop and restart that thread, which
// could race with nativeStop.) A disk swap never restarts the machine:
// multi-disk games expect the running machine to see the new media.
// AppleWin's reason a disk image was refused, in words for the user
// (ImageError_e, DiskImage.h).
static const char *imageErrorText(ImageError_e err) {
    switch (err) {
        case eIMAGE_ERROR_BAD_SIZE:
            return "its size isn't a 5.25\" disk's";
        case eIMAGE_ERROR_UNSUPPORTED:
        case eIMAGE_ERROR_BAD_FILE:
        case eIMAGE_ERROR_BAD_POINTER:
            return "it isn't a 5.25\" disk image the Apple II can read";
        case eIMAGE_ERROR_UNSUPPORTED_HDV:
            return "it's a hard disk image: it goes in the HD drive";
        case eIMAGE_ERROR_GZ:
        case eIMAGE_ERROR_ZIP:
        case eIMAGE_ERROR_UNABLE_TO_OPEN_GZ:
        case eIMAGE_ERROR_UNABLE_TO_OPEN_ZIP:
            return "the archive couldn't be unpacked";
        case eIMAGE_ERROR_REJECTED_MULTI_ZIP:
            return "the .zip holds more than one disk";
        case eIMAGE_ERROR_UNABLE_TO_OPEN:
        case eIMAGE_ERROR_FAILED_TO_GET_PATHNAME:
            return "the file couldn't be opened";
        default:
            return "the Apple II couldn't use it";
    }
}

// Returns 0, -1 not running, -2 no disk card, -3 the image was refused
// (why: nativeGetLastError()).
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeInsertDisk(JNIEnv *env, jobject, jstring path, jint drive) {
    const std::string diskPath = jstringToString(env, path);
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    setLastError("");
    LOGI("Hot-swapping disk (drive %d): %s", drive, diskPath.c_str());
    // A disk swap ends START A PROGRAM: it was for the disk that booted.
    autostart::cancel();

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT6) != CT_Disk2) {
        cardManager.Insert(SLOT6, CT_Disk2);
    }
    auto *disk2Card = dynamic_cast<Disk2InterfaceCard*>(cardManager.GetObj(SLOT6));
    if (!disk2Card) return -2;

    const int driveNum = (drive == 2) ? DRIVE_2 : DRIVE_1;
    const ImageError_e err = disk2Card->InsertDisk(
        driveNum, diskPath, IMAGE_USE_FILES_WRITE_PROTECT_STATUS, IMAGE_DONT_CREATE);
    if (err != eIMAGE_ERROR_NONE) {
        LOGE("InsertDisk error: %d", err);
        setLastError(imageErrorText(err));
        return -3;
    }
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeEjectDisk(JNIEnv *, jobject, jint drive) {
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT6) != CT_Disk2) return -2;
    auto *disk2Card = dynamic_cast<Disk2InterfaceCard*>(cardManager.GetObj(SLOT6));
    if (!disk2Card) return -2;

    autostart::cancel();
    const int driveNum = (drive == 2) ? DRIVE_2 : DRIVE_1;
    disk2Card->EjectDisk(driveNum);
    LOGI("Ejected floppy drive %d", drive);
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeInsertHardDisk(JNIEnv *env, jobject, jstring path, jint drive) {
    const std::string diskPath = jstringToString(env, path);
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    LOGI("Inserting hard disk (drive %d): %s", drive, diskPath.c_str());

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT7) != CT_GenericHDD) {
        cardManager.Insert(SLOT7, CT_GenericHDD);
    }
    auto *hdCard = dynamic_cast<HarddiskInterfaceCard*>(cardManager.GetObj(SLOT7));
    if (!hdCard) return -2;

    const int driveNum = (drive == 2) ? HARDDISK_2 : HARDDISK_1;
    if (!hdCard->Insert(driveNum, diskPath)) {
        LOGE("InsertHardDisk failed for drive %d", drive);
        return -3;
    }
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeEjectHardDisk(JNIEnv *, jobject, jint drive) {
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT7) != CT_GenericHDD) return -2;
    auto *hdCard = dynamic_cast<HarddiskInterfaceCard*>(cardManager.GetObj(SLOT7));
    if (!hdCard) return -2;

    const int driveNum = (drive == 2) ? HARDDISK_2 : HARDDISK_1;
    hdCard->Unplug(driveNum);
    LOGI("Ejected hard disk drive %d", drive);
    return 0;
}

// Make the working disk files on storage match what the emulated machine has
// written so far. AppleWin keeps the current floppy track in memory and only
// writes it back when the head moves to another track, the motor stops or the
// disk is ejected; all image writes then go through buffered stdio. Without
// this, copying a working file elsewhere can miss the most recent writes.
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeFlushDisks(JNIEnv *, jobject) {
    if (!gInitialized) return -1;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT6) == CT_Disk2) {
        auto *disk2Card =
            dynamic_cast<Disk2InterfaceCard *>(cardManager.GetObj(SLOT6));
        if (disk2Card) {
            disk2Card->FlushCurrentTrack(DRIVE_1);
            disk2Card->FlushCurrentTrack(DRIVE_2);
        }
    }
    // Hard-disk blocks are written immediately but still sit in stdio buffers.
    // fflush(nullptr) flushes every open output stream, including both.
    if (fflush(nullptr) != 0) {
        LOGE("nativeFlushDisks: fflush failed (errno=%d)", errno);
        return -2;
    }
    return 0;
}

JNIEXPORT jintArray JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeGetDiskActivity(JNIEnv *env, jobject) {
    if (!gInitialized) return nullptr;
    std::unique_lock<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return nullptr;

    int drive1Status = DISK_STATUS_OFF;
    int drive2Status = DISK_STATUS_OFF;
    int activeDrive = 1;
    int track = 0;
    int drive1Protected = 0;
    int drive2Protected = 0;

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT6) == CT_Disk2) {
        auto *disk2Card =
            dynamic_cast<Disk2InterfaceCard *>(cardManager.GetObj(SLOT6));
        if (disk2Card) {
            Disk_Status_e drive1 = DISK_STATUS_OFF;
            Disk_Status_e drive2 = DISK_STATUS_OFF;
            disk2Card->GetLightStatus(&drive1, &drive2);
            // AppleWin reports PROT whenever a WP disk is spinning, even on
            // reads. For LEDs we want activity (R/W), not the WP flag.
            if (drive1 == DISK_STATUS_PROT) drive1 = DISK_STATUS_READ;
            if (drive2 == DISK_STATUS_PROT) drive2 = DISK_STATUS_READ;
            drive1Status = drive1;
            drive2Status = drive2;
            // 1 or 2, as nativeGetDiskActivity promises: AppleWin counts from DRIVE_1 = 0.
            activeDrive = disk2Card->GetCurrentDrive() + 1;
            track = disk2Card->GetCurrentTrack();
            // Only a drive with a disk in it can be protected.
            drive1Protected = !disk2Card->IsDriveEmpty(DRIVE_1) && disk2Card->GetProtect(DRIVE_1);
            drive2Protected = !disk2Card->IsDriveEmpty(DRIVE_2) && disk2Card->GetProtect(DRIVE_2);
        }
    }

    const jint values[6] = {
        drive1Status,
        drive2Status,
        activeDrive,
        track,
        drive1Protected,
        drive2Protected
    };
    jintArray out = env->NewIntArray(6);
    if (!out) return nullptr;
    env->SetIntArrayRegion(out, 0, 6, values);
    return out;
}

// Write-protects (or unprotects) the floppy in drive 1 or 2. AppleWin checks
// the flag on every write, so it takes effect at once, and it stays until the
// disk is ejected or swapped (InsertDisk sets it from the file again).
// Returns 0 on success, -1 not running, -2 no Disk II card, -3 drive empty.
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetWriteProtect(JNIEnv *, jobject, jint drive, jboolean on) {
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT6) != CT_Disk2) return -2;
    auto *disk2Card = dynamic_cast<Disk2InterfaceCard *>(cardManager.GetObj(SLOT6));
    if (!disk2Card) return -2;
    const int driveNum = (drive == 2) ? DRIVE_2 : DRIVE_1;
    if (disk2Card->IsDriveEmpty(driveNum)) return -3;
    disk2Card->SetProtect(driveNum, on == JNI_TRUE);
    LOGI("Drive %d write-protect %s", drive, on == JNI_TRUE ? "on" : "off");
    return 0;
}

// AppleWin's save/load catch their own errors and only report them through
// FrameMessageBox(), so a failure used to look like success. Both now run
// with the machine locked, and any reported problem becomes an error code
// with the message in nativeGetLastError().
//
// They return a SaveStateResult (NativeSaveState, Engine.kt).
enum SaveStateResult { STATE_OK = 0, STATE_NOT_RUNNING = -1, STATE_NO_FILE = -2,
                       STATE_REFUSED = -3, STATE_NOT_WRITTEN = -4 };

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSaveState(JNIEnv *env, jobject, jstring jPath) {
    const std::string path = jstringToString(env, jPath);
    if (path.empty()) return STATE_NO_FILE;
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return STATE_NOT_RUNNING;
    setLastError("");

    // Write to a temporary file first: a failed save never leaves a
    // half-written state behind under the real name.
    const std::string temporary = path + ".partial";
    std::remove(temporary.c_str());
    gFrame->clearMessage();
    std::string message;
    try {
        Snapshot_SetFilename(temporary);
        Snapshot_SaveState();
    } catch (const std::exception &e) {
        message = e.what();
    }
    std::string reported;
    if (gFrame->takeMessage(reported) && message.empty()) message = reported;
    if (!message.empty()) {
        LOGE("SaveState failed: %s", message.c_str());
        std::remove(temporary.c_str());
        setLastError(message);
        return STATE_REFUSED;
    }
    if (!fileHasContent(temporary) || std::rename(temporary.c_str(), path.c_str()) != 0) {
        LOGE("SaveState: could not write %s (errno=%d)", path.c_str(), errno);
        std::remove(temporary.c_str());
        setLastError("The save state file could not be written");
        return STATE_NOT_WRITTEN;
    }
    return STATE_OK;
}

// After STATE_REFUSED AppleWin may have power-cycled the machine to undo a
// partly loaded state.
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeLoadState(JNIEnv *env, jobject, jstring jPath) {
    const std::string path = jstringToString(env, jPath);
    if (path.empty()) return STATE_NO_FILE;
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return STATE_NOT_RUNNING;
    setLastError("");
    if (!fileHasContent(path)) {
        setLastError("The save state file is missing or empty");
        return STATE_NO_FILE;
    }

    // A loaded state is another moment of another boot.
    autostart::cancel();
    gFrame->clearMessage();
    std::string message;
    try {
        Snapshot_SetFilename(path);
        Snapshot_LoadState();
    } catch (const std::exception &e) {
        message = e.what();
    }
    std::string reported;
    if (gFrame->takeMessage(reported) && message.empty()) message = reported;
    if (!message.empty()) {
        LOGE("LoadState failed: %s", message.c_str());
        setLastError(message);
        return STATE_REFUSED;
    }
    return STATE_OK;
}

} // extern "C"
