package com.rainbowdev.pocket.libretro;

// The engine process, as the app's process calls it (LibretroService and
// AppEngineProcess). Results are HostCodes.kt's codes. Input and close are
// one-way: they're delivered in order, and nothing waits on them. Every
// other call waits, so it can't overtake what came before it.
interface ILibretroEngine {
    // The core is a file name in the app's native libraries.
    int load(String coreLibrary, String content, String systemFolder, String saveFolder,
             in String[] optionKeys, in String[] optionValues, in int[] typing);
    // Why the last call that failed did (the core's or the host's words); may be empty.
    String lastMessage();
    // The frames' shared memory, once loaded.
    ParcelFileDescriptor frames();
    long framesSize();

    void run();
    void setPaused(boolean paused);
    void reset();
    void setSpeedPercent(int percent);
    void setVolume(int percent);
    void setMuted(boolean muted);
    // A core option, as the game's, changed from the next frame.
    void setOption(String key, String value);

    int insert(String path);
    int eject();
    int saveState(String path);
    int loadState(String path);

    oneway void key(int code, boolean down);
    oneway void joypad(int port, int buttons);
    int type(in byte[] keys);
    void cancelTyping();
    int typingRemaining();

    // Stops the game; the process ends after.
    oneway void close();
}
