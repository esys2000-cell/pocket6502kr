// INPUT -> WORDS: the Apple's text screen as both engines give it
// (AppleWin's and KEGS's nativeReadTextScreen): [flags, columns,
// 24 x columns screen bytes as stored]. The flags say what's showing;
// Kotlin's AppleTextScreen reads them by these names.
#pragma once

#define APPLE_TEXT_ROWS 24

// All 24 rows are text.
#define APPLE_TEXT_MODE 1
// Text under graphics: the 4 rows at the bottom.
#define APPLE_TEXT_MIXED 2
// Page 2 is showing.
#define APPLE_TEXT_PAGE2 4
// The alternate character set is on (ALTCHARSET; never on a II or II Plus).
#define APPLE_TEXT_ALTCHARSET 8
// ...and it has MouseText at $40-$5F (an enhanced IIe, the IIgs).
#define APPLE_TEXT_MOUSETEXT 16
