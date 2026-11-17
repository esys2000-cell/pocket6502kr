// Starting and stopping the machine, the emulator thread, pause, reset, model and speed.
#include "jni_internal.h"
#include "autostart.h"

using namespace pocket6502;

namespace {

static std::mutex gLastErrorMutex;
static std::string gLastError;
/** The ROM the last nativeInit missed (MissingRomError); empty when none. */
static std::string gMissingRom;

std::unique_ptr<LoggerContext> gLoggerContext;
std::shared_ptr<common2::PTreeRegistry> gRegistry;
std::unique_ptr<RegistryContext> gRegistryContext;
std::thread gEmuThread;
std::atomic<bool> gRunning{false};

bool appleModelFromAndroidId(int id, eApple2Type &model) {
    switch (id) {
        case 0: model = A2TYPE_APPLE2; return true;
        case 1: model = A2TYPE_APPLE2PLUS; return true;
        case 2: model = A2TYPE_APPLE2E; return true;
        case 3: model = A2TYPE_APPLE2EENHANCED; return true;
        default: return false;
    }
}

void emuThreadFunc() {
    LOGI("Emulator thread started, g_nAppMode=%d", g_nAppMode);
    const int64_t frameTime = 1000000 / 60;
    const auto frameDuration = std::chrono::nanoseconds(1000000000 / 60);
    auto nextFrame = std::chrono::steady_clock::now();
    int loopCount = 0;

    while (gRunning) {
        nextFrame += frameDuration;
        {
            std::lock_guard<std::mutex> lock(gEmuMutex);
            gFrame->ExecuteOneFrame(frameTime);
            AndroidKeyboardUpdate(g_nCumulativeCycles);
            // START A PROGRAM: the per-frame backup check and its time limits.
            autostart::afterFrame();
            // Frontends are responsible for presenting after emulation.
            // This mirrors libretro's retro_run() and the SDL main loop.
            // While paused the picture can't change on its own; state changes
            // that alter it (video mode, load state) redraw via
            // VideoRedrawScreen(), which presents directly.
            if (g_nAppMode == MODE_RUNNING) {
                gFrame->VideoPresentScreen();
            }
        }
        loopCount++;
        if (loopCount % 600 == 0) {
            LOGI("Emu loop: %d iterations, prod=%d", loopCount, gFramesProduced.load());
        }

        std::this_thread::sleep_until(nextFrame);

        // Avoid a long catch-up burst after suspension or heavy system load.
        const auto now = std::chrono::steady_clock::now();
        if (now - nextFrame > std::chrono::milliseconds(250)) {
            nextFrame = now;
        }
    }
    LOGI("Emulator thread stopped after %d iterations", loopCount);
}

// Tears the machine down completely. Caller holds gLifecycleMutex.
void stopEmulatorLocked() {
    gPaddleInputEnabled = false;
    gInitialized = false;
    gRunning = false;
    if (gEmuThread.joinable()) {
        gEmuThread.join();
    }
    std::shared_ptr<AndroidFrame> frame;
    {
        // Calls that passed their gInitialized check finish before this lock
        // is granted; later ones see gInitialized == false and do nothing.
        std::lock_guard<std::mutex> lock(gEmuMutex);
        autostart::cancel();
        AndroidReleaseAllKeys();
        neutralizePaddleInput();
        frame = gFrame;
        if (frame) {
            if (gFrameBegun) frame->End();
            SetFrame(std::shared_ptr<FrameBase>());
        }
        gFrameBegun = false;
        setCurrentFrame(nullptr);
    }
    frame.reset();
    stopAudio();
    Paddle::instance.reset();
    std::atomic_store_explicit(
        &gPaddle, std::shared_ptr<AndroidPaddle>(), std::memory_order_release);
    gRegistryContext.reset();
    gRegistry.reset();
    gLoggerContext.reset();
}

bool machineExists() {
    return gInitialized || gEmuThread.joinable() || gFrame || gRegistryContext;
}

} // anonymous namespace

namespace pocket6502 {

void setLastError(const std::string &message) {
    std::lock_guard<std::mutex> lock(gLastErrorMutex);
    gLastError = message;
}

std::shared_ptr<AndroidPaddle> gPaddle;
std::atomic<bool> gInitialized{false};
std::atomic<bool> gPaddleInputEnabled{false};
std::mutex gEmuMutex;
std::mutex gPaddleInputMutex;
std::mutex gLifecycleMutex;

// The IIe wires Open / Solid Apple and fire buttons 0 / 1 to the same inputs:
// each is down while a fire button or its Apple key holds it.
static int gFireButtons = 0;
static int gAppleKeys = 0;

static void applyAppleButtonsLocked() {
    const int buttonMask = gFireButtons | gAppleKeys;
    if (buttonMask & 0x1) {
        Paddle::setButtonPressed(Paddle::ourOpenApple);
    } else {
        Paddle::setButtonReleased(Paddle::ourOpenApple);
    }
    if (buttonMask & 0x2) {
        Paddle::setButtonPressed(Paddle::ourSolidApple);
    } else {
        Paddle::setButtonReleased(Paddle::ourSolidApple);
    }
}

void setPaddleButtonsLocked(int buttonMask) {
    gFireButtons = buttonMask & 0x3;
    applyAppleButtonsLocked();
}

void setAppleKeysLocked(int keyMask) {
    gAppleKeys = keyMask & 0x3;
    applyAppleButtonsLocked();
}

void neutralizePaddleInput() {
    std::lock_guard<std::mutex> inputLock(gPaddleInputMutex);
    if (const auto paddle = std::atomic_load_explicit(
            &gPaddle, std::memory_order_acquire)) {
        paddle->neutralize();
    }
    gFireButtons = 0;
    gAppleKeys = 0;
    Paddle::setButtonReleased(Paddle::ourOpenApple);
    Paddle::setButtonReleased(Paddle::ourSolidApple);
}

std::string jstringToString(JNIEnv *env, jstring value) {
    if (!value) return {};
    const char *chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

bool fileHasContent(const std::string &path) {
    struct stat info {};
    return stat(path.c_str(), &info) == 0 && info.st_size > 0;
}

} // namespace pocket6502

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeGetLastError(JNIEnv *env, jobject) {
    std::lock_guard<std::mutex> lock(gLastErrorMutex);
    return env->NewStringUTF(gLastError.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeGetMissingRom(JNIEnv *env, jobject) {
    std::lock_guard<std::mutex> lock(gLastErrorMutex);
    return gMissingRom.empty() ? nullptr : env->NewStringUTF(gMissingRom.c_str());
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeInit(
    JNIEnv *env,
    jobject,
    jstring diskPath,
    jstring disk2Path,
    jstring hdPath,
    jint appleModel,
    jstring romDirectoryPath,
    jstring startFileName,
    jint startCommand,
    jint startDirectAddress,
    jbyteArray startDirectData,
    jbyteArray startDirectTsList
) {
    LOGI("=== nativeInit START ===");
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    setLastError("");
    {
        std::lock_guard<std::mutex> lock(gLastErrorMutex);
        gMissingRom.clear();
    }
    // Only one machine at a time: a second init (e.g. a fast double tap on
    // RESET or a model switch) first shuts the previous one down cleanly.
    if (machineExists()) {
        LOGW("nativeInit: stopping the previous emulator first");
        stopEmulatorLocked();
    }

    const std::string disk = jstringToString(env, diskPath);
    LOGI("Disk path: %s", disk.empty() ? "(none, boot to ROM)" : disk.c_str());
    const std::string disk2 = jstringToString(env, disk2Path);
    if (!disk2.empty()) LOGI("Disk 2 path: %s", disk2.c_str());
    const std::string hd = jstringToString(env, hdPath);
    if (!hd.empty()) LOGI("HD path: %s", hd.c_str());
    const std::string romDirectory = jstringToString(env, romDirectoryPath);
    if (!romDirectory.empty()) LOGI("User ROM directory: %s", romDirectory.c_str());
    const std::string startFile = jstringToString(env, startFileName);
    // START A PROGRAM without DOS: the file's bytes and its first track/sector list.
    std::vector<unsigned char> directData, directTsList;
    if (startDirectData && startDirectTsList && env->GetArrayLength(startDirectTsList) == 256) {
        const jsize n = env->GetArrayLength(startDirectData);
        directData.resize(n);
        env->GetByteArrayRegion(startDirectData, 0, n, reinterpret_cast<jbyte *>(directData.data()));
        directTsList.resize(256);
        env->GetByteArrayRegion(startDirectTsList, 0, 256, reinterpret_cast<jbyte *>(directTsList.data()));
    }

    // Build the machine under gEmuMutex, so no JNI call can observe it half made.
    std::unique_lock<std::mutex> emuLock(gEmuMutex);
    try {
        LOGI("Step 1: LoggerContext");
        gLoggerContext = std::make_unique<LoggerContext>(false);

        LOGI("Step 2: PTreeRegistry");
        gRegistry = std::make_shared<common2::PTreeRegistry>();

        LOGI("Step 3: RegistryContext");
        gRegistryContext = std::make_unique<RegistryContext>(gRegistry);

        eApple2Type requestedModel;
        if (!appleModelFromAndroidId(appleModel, requestedModel)) {
            throw std::invalid_argument("Unsupported Apple II model");
        }
        SetApple2Type(requestedModel);
        GetPropertySheet().ConfigSaveApple2Type(requestedModel);

        LOGI("Step 4: EmulatorOptions");
        common2::EmulatorOptions options;
        options.fixedSpeed = true;
        options.noAudio = false;
        options.autoBoot = true;
        options.disk1 = disk;
        options.disk2 = disk2;
        options.hardDisk1 = hd;

        LOGI("Step 5: AndroidFrame");
        auto frame = std::make_shared<AndroidFrame>(options, romDirectory);
        setCurrentFrame(frame);

        LOGI("Step 6: Paddle");
        auto paddle = std::make_shared<AndroidPaddle>();
        paddle->neutralize();
        std::atomic_store_explicit(&gPaddle, paddle, std::memory_order_release);

        LOGI("Step 7: SetFrame + Paddle");
        SetFrame(frame);
        Paddle::instance = paddle;

        // Pocket6502 does not expose printer or serial peripherals. Keep those
        // slots empty so their firmware is never requested. Audio uses
        // Mockingboard C (no firmware), while floppy and HDD remain supported.
        CardManager &cardManager = GetCardMgr();
        cardManager.Insert(SLOT1, CT_Empty);
        cardManager.Insert(SLOT2, CT_Empty);
        cardManager.Insert(SLOT4, CT_MockingboardC);
        cardManager.Insert(SLOT6, CT_Disk2);

        // Match the upstream CommonInitialisation sequence. applyOptions()
        // configures slot 6 and inserts disk1 before Begin() boots the machine.
        LOGI("Step 7b: Applying emulator options");
        common2::applyOptions(options);

        LOGI("Step 8: Begin() - InitialiseEmulator(MODE_RUNNING) + Initialize");
        frame->Begin();
        gFrameBegun = true;

        LOGI("Step 9: Post-begin state: g_nAppMode=%d", g_nAppMode);

        // START A PROGRAM, for this boot only. After Begin(): AppleWin has
        // filled the I/O table the motor-off check wraps. Without DOS: run
        // to the boot sector now, before the first frame, load and jump.
        if (!directData.empty()) {
            const bool jumped = autostart::startDirect(startDirectAddress, directData.data(),
                static_cast<int>(directData.size()), directTsList.data());
            LOGI("Start a title without DOS: %s at $%04X, %zu bytes: %s", startFile.c_str(),
                 static_cast<unsigned>(startDirectAddress) & 0xFFFF, directData.size(),
                 jumped ? "jumped" : "boot sector not reached, booting normally");
        } else if (!startFile.empty()) {
            const bool armed = autostart::arm(startFile, static_cast<unsigned char>(startCommand));
            LOGI("Start a title: %s (command $%02X) %s", startFile.c_str(),
                 static_cast<unsigned>(startCommand) & 0xFF, armed ? "armed" : "not armed");
        }

        gInitialized = true;
        gPaddleInputEnabled = true;
        LOGI("=== nativeInit SUCCESS ===");
        return 0;
    } catch (const MissingRomError &e) {
        {
            std::lock_guard<std::mutex> lock(gLastErrorMutex);
            gMissingRom = e.romName;
        }
        setLastError(e.what());
        LOGE("=== nativeInit FAILED: %s ===", e.what());
        emuLock.unlock();
        stopEmulatorLocked();
        return kStartMissingRom;
    } catch (const std::exception &e) {
        setLastError(e.what());
        LOGE("=== nativeInit FAILED: %s ===", e.what());
        emuLock.unlock();
        stopEmulatorLocked();
        return -1;
    } catch (...) {
        setLastError("Unknown native exception");
        LOGE("=== nativeInit FAILED: unknown exception ===");
        emuLock.unlock();
        stopEmulatorLocked();
        return -2;
    }
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeRun(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    if (!gInitialized || gRunning) return;
    gRunning = true;
    gEmuThread = std::thread(emuThreadFunc);
    LOGI("nativeRun: emulator thread launched");
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeStop(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    stopEmulatorLocked();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetPaused(JNIEnv *, jobject, jboolean paused) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return;
    if (paused) {
        gPaddleInputEnabled = false;
        AndroidReleaseAllKeys();
        neutralizePaddleInput();
    }
    gFrame->ChangeMode(paused ? MODE_PAUSED : MODE_RUNNING);
    if (!paused) {
        gPaddleInputEnabled = true;
    }
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeReset(JNIEnv *, jobject) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return;
    gPaddleInputEnabled = false;
    AndroidReleaseAllKeys();
    neutralizePaddleInput();
    autostart::cancel();
    ResetMachineState();
    gPaddleInputEnabled = true;
}

// START A PROGRAM's outcome for this boot: autostart::Result (0 nothing asked,
// 1 waiting, 2 started, 3 gave up, 4 DOS didn't use it, 5 cancelled, 6 started without DOS).
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeGetAutoStartResult(JNIEnv *, jobject) {
    if (!gInitialized) return autostart::NONE;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    return autostart::result();
}

// The speeds AppleWin can run at a set rate (UseClockMultiplier in Core.cpp):
// anything under 1x is floored at 0.5x, and above 1x g_dwSpeed stops at
// SPEED_MAX - 1 (39 = 3.9x; SPEED_MAX itself means "unthrottled"). Kotlin
// reads these through nativeGet{Min,Max}SpeedPercent, so this is the only copy.
constexpr int kMinSpeedPercent = 50;
constexpr int kMaxSpeedPercent = (SPEED_MAX - 1) * 100 / SPEED_NORMAL;

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeGetMinSpeedPercent(JNIEnv *, jobject) {
    return kMinSpeedPercent;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeGetMaxSpeedPercent(JNIEnv *, jobject) {
    return kMaxSpeedPercent;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetSpeedPercent(
    JNIEnv *, jobject, jint percent
) {
    if (!gInitialized) return -1;
    if (percent < kMinSpeedPercent || percent > kMaxSpeedPercent) return -2;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return -1;
    UseClockMultiplier(static_cast<double>(percent) / 100.0);
    gFrame->ResetSpeed();
    return static_cast<jint>(std::lround(
        g_fCurrentCLK6502 * 100.0 / Get6502BaseClock()));
}

} // extern "C"
