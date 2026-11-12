// Keys, paste and the paddles / joystick buttons.
#include "jni_internal.h"
#include "autostart.h"

using namespace pocket6502;

extern "C" {

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeKeyDown(
    JNIEnv *, jobject, jlong pressToken, jint keyCode
) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return;
    if (keyCode == kAndroidKeyCtrlReset) {
        // CTRL + RESET: the Apple's soft reset (memory kept), not the
        // toolbar RESET's power cycle. A START A PROGRAM still waiting stops.
        autostart::cancel();
        CtrlReset();
        return;
    }
    AndroidKeyDown(static_cast<int64_t>(pressToken), keyCode);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeKeyUp(
    JNIEnv *, jobject, jlong pressToken
) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return;
    AndroidKeyUp(static_cast<int64_t>(pressToken));
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeReleaseAllKeys(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(gEmuMutex);
    AndroidReleaseAllKeys();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetCapsLock(
    JNIEnv *, jobject, jboolean enabled
) {
    std::lock_guard<std::mutex> lock(gEmuMutex);
    AndroidSetCapsLock(enabled);
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativePasteText(
    JNIEnv *env, jobject, jbyteArray text
) {
    if (!gInitialized || !text) return -1;
    const jsize length = env->GetArrayLength(text);
    std::vector<uint8_t> bytes(static_cast<size_t>(length));
    if (length > 0) {
        env->GetByteArrayRegion(
            text, 0, length, reinterpret_cast<jbyte *>(bytes.data()));
    }
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    AndroidPasteStart(bytes.data(), bytes.size());
    return static_cast<jint>(length);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeCancelPaste(JNIEnv *, jobject) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return;
    AndroidPasteCancel();
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeGetPasteRemaining(JNIEnv *, jobject) {
    if (!gInitialized) return -1;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    return AndroidPasteRemaining();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetPaddleButtons(
    JNIEnv *, jobject, jint buttonMask
) {
    if (!gInitialized || !gPaddleInputEnabled) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gPaddleInputEnabled) return;
    setPaddleButtonsLocked(buttonMask & 0x3);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetAppleKeys(
    JNIEnv *, jobject, jint keyMask
) {
    if (!gInitialized || !gPaddleInputEnabled) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gPaddleInputEnabled) return;
    setAppleKeysLocked(keyMask & 0x3);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetPaddleAxes(
    JNIEnv *, jobject, jfloat x, jfloat y
) {
    if (
        !gInitialized || !gPaddleInputEnabled ||
        !std::isfinite(x) || !std::isfinite(y)
    ) return;
    std::lock_guard<std::mutex> inputLock(gPaddleInputMutex);
    if (!gInitialized || !gPaddleInputEnabled) return;
    if (const auto paddle = std::atomic_load_explicit(
            &gPaddle, std::memory_order_acquire)) {
        paddle->setAxes(x, y);
    }
}

} // extern "C"
