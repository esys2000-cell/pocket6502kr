#include "apple2roms_data.h"

#include "resource.h"

extern unsigned char CHARSET82_bmp[];
extern unsigned int CHARSET82_bmp_len;
extern unsigned char CHARSET8M_bmp[];
extern unsigned int CHARSET8M_bmp_len;
extern unsigned char CHARSET8C_bmp[];
extern unsigned int CHARSET8C_bmp_len;

namespace {
unsigned char unusedApple2JPlusVideoRom[2048] = {};
unsigned char unusedBase64AVideoRom[4096] = {};
}

namespace apple2roms {
const std::map<
    uint32_t,
    std::pair<const unsigned char *, unsigned int>
> data = {
    {IDB_CHARSET82, {CHARSET82_bmp, CHARSET82_bmp_len}},
    {IDB_CHARSET8M, {CHARSET8M_bmp, CHARSET8M_bmp_len}},
    {IDB_CHARSET8C, {CHARSET8C_bmp, CHARSET8C_bmp_len}},
    // AppleWin builds every clone's character table at startup. Pocket6502
    // doesn't expose these models, so exact-size blank data avoids requiring
    // or embedding their copyrighted video ROMs.
    {
        IDR_APPLE2_JPLUS_VIDEO_ROM,
        {unusedApple2JPlusVideoRom, sizeof(unusedApple2JPlusVideoRom)}
    },
    {
        IDR_BASE64A_VIDEO_ROM,
        {unusedBase64AVideoRom, sizeof(unusedBase64AVideoRom)}
    },
};
}
