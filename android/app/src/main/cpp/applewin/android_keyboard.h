#pragma once

#include <cstdint>

#include "StdAfx.h"
#include "android_keyboard_state.h"

void AndroidKeyDown(int64_t pressToken, int logicalKey);
void AndroidKeyUp(int64_t pressToken);
void AndroidReleaseAllKeys();
void AndroidKeyboardUpdate(uint64_t cumulativeCycles);
void AndroidSetCapsLock(bool enabled);

/** Starts typing [text] (Apple key codes, RETURN = 0x0D), replacing any paste. */
void AndroidPasteStart(const uint8_t *text, size_t length);
void AndroidPasteCancel();
/** Characters still to be typed, or -1 when no paste is running. */
int AndroidPasteRemaining();

