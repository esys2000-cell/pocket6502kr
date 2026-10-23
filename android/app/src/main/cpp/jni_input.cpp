// Keys, paste and the paddles / joystick buttons.
#include "jni_internal.h"

using namespace pocket6502;

extern "C" {

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeKeyDown(
    JNIEnv *, jobject, jlong pressToken, jint keyCode
) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return;
    AndroidKeyDown(static_cast<int64_t>(pressToken), keyCode);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeKeyUp(
    JNIEnv *, jobject, jlong pressToken
) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return;
    AndroidKeyUp(static_cast<int64_t>(pressToken));
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeReleaseAllKeys(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(gEmuMutex);
    AndroidReleaseAllKeys();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetCapsLock(
    JNIEnv *, jobject, jboolean enabled
) {
    std::lock_guard<std::mutex> lock(gEmuMutex);
    AndroidSetCapsLock(enabled);
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativePasteText(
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
Java_com_pocket6502_core_EmulatorBridge_nativeCancelPaste(JNIEnv *, jobject) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return;
    AndroidPasteCancel();
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetPasteRemaining(JNIEnv *, jobject) {
    if (!gInitialized) return -1;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    return AndroidPasteRemaining();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetPaddleButton(
    JNIEnv *, jobject, jint button, jboolean pressed
) {
    if (!gInitialized || !gPaddleInputEnabled || button < 0 || button > 1) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gPaddleInputEnabled) return;
    const int appleButton =
        button == 0 ? Paddle::ourOpenApple : Paddle::ourSolidApple;
    if (pressed) {
        Paddle::setButtonPressed(appleButton);
    } else {
        Paddle::setButtonReleased(appleButton);
    }
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetPaddleButtons(
    JNIEnv *, jobject, jint buttonMask
) {
    if (!gInitialized || !gPaddleInputEnabled) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gPaddleInputEnabled) return;
    setPaddleButtonsLocked(buttonMask & 0x3);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetPaddleAxes(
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
