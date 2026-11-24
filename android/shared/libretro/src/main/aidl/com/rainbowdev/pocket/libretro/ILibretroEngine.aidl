package com.rainbowdev.pocket.libretro;

// The engine process, as the app's process calls it (LibretroService and
// AppEngineProcess). Results are HostCodes.kt's codes. Input and close are
// one-way: they're delivered in order, and nothing waits on them. Every
// other call waits, so it can't overtake what came before it.
interface ILibretroEngine {
    // The core is a file name in the app's native libraries; loadingLights, bit n for its light n;
    // framePacing, FramePacing's host code.
    int load(String coreLibrary, String content, String systemFolder, String saveFolder,
             in String[] optionKeys, in String[] optionValues, in int[] typing, int loadingLights,
             int framePacing);
    // Why the last call that failed did (the core's or the host's words); may be empty.
    String lastMessage();
    // The frames' shared memory, once loaded.
    ParcelFileDescriptor frames();
    long framesSize();

    void run();
    void setPaused(boolean paused);
    void reset();
    void setSpeedPercent(int percent);
    void setFastLoading(boolean on);
    void setVolume(int percent);
    void setMuted(boolean muted);

    int insert(String path);
    int eject();
    // The tape deck's key (pocket_libretro.h's enum pocket_tape_key), and the deck now:
    // its motion then its counter, or null when the core has none.
    int pressTapeKey(int key);
    int[] tapeDeck();
    // A cassette into the deck during play, and out.
    int insertTape(String path);
    int ejectTape();
    // The core's drive (1, the first) reads its sector as these bytes, its disk unchanged.
    int readSectorAs(int drive, int sector, in byte[] bytes);
    int saveState(String path);
    int loadState(String path);
    // `size` bytes from `address` in the core's memory map's address space
    // `space` ("" for its unnamed one); null when one isn't in the map.
    byte[] readMemory(String space, long address, int size);
    // Changes core options during play, all or none; the core hears of them before its next frame.
    int setOptions(in String[] keys, in String[] values);

    oneway void key(int code, boolean down);
    oneway void joypad(int port, int buttons);
    oneway void analog(int port, int stick, int x, int y);
    oneway void mouse(int dx, int dy, int buttons);
    int type(in byte[] keys);
    void cancelTyping();
    int typingRemaining();

    // Stops the game; the process ends after.
    oneway void close();
}
