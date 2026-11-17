package com.rainbowdev.pocket.saves

/** The save list in memory. */
class MemorySaveList : SaveList {
    val saved = mutableListOf<GameBookmark>()
    var session: GameBookmark? = null
    val played = mutableListOf<String>()
    var lookedUp = 0
    override fun count() = saved.size
    override fun save(bookmark: GameBookmark) { saved += bookmark }
    override fun markPlayed(id: String) { played += id }
    override fun newSessionId() = "session-1"
    override fun session(): GameBookmark? { lookedUp++; return session }
    override fun replaceSession(session: GameBookmark) { this.session = session }
    override fun deleteSession() { session = null }
}
