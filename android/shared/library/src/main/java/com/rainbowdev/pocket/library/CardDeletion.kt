package com.rainbowdev.pocket.library

/**
 * The game grid's selected cards and folder tiles: a long press starts
 * selecting, then a tap adds or takes one away ([GameLibraryPane]). Cards
 * by game id, folders by document id.
 */
data class CardSelection(val games: Set<String> = emptySet(), val folders: Set<String> = emptySet()) {
    val isEmpty: Boolean get() = games.isEmpty() && folders.isEmpty()

    fun toggleGame(id: String) = copy(games = if (id in games) games - id else games + id)

    fun toggleFolder(documentId: String) = copy(folders = if (documentId in folders) folders - documentId else folders + documentId)
}

/**
 * What DELETE in the grid takes away for a [CardSelection]: each selected
 * card's [files] in the folder on screen (a disk it shows from another
 * folder stays: it's that folder's), and the selected [folders] with
 * everything in them. [title] and [message] are its question.
 */
class CardDeletion private constructor(
    /** How many cards and folder tiles are selected on screen. */
    val count: Int,
    val files: List<String>,
    val folders: List<GameLibrary.SubFolder>,
    val title: String,
    val message: String
) {
    val isEmpty: Boolean get() = files.isEmpty() && folders.isEmpty()

    companion object {
        /** [selection] of the folder on screen, whose cards are [games] and folder tiles [subfolders]. */
        fun of(selection: CardSelection, games: List<LibraryGame>, subfolders: List<GameLibrary.SubFolder>): CardDeletion {
            val chosenGames = games.filter { it.id in selection.games }
            val chosenFolders = subfolders.filter { it.documentId in selection.folders }
            val files = chosenGames.flatMap { game -> game.presentDisks.map { it.fileName } }.distinct()
            return CardDeletion(
                chosenGames.size + chosenFolders.size, files, chosenFolders,
                title(chosenGames, chosenFolders), message(chosenGames, chosenFolders, files.size)
            )
        }

        private fun title(games: List<LibraryGame>, folders: List<GameLibrary.SubFolder>): String {
            val one = games.singleOrNull()?.takeIf { folders.isEmpty() }?.fullTitle
                ?: folders.singleOrNull()?.takeIf { games.isEmpty() }?.let { "the folder ${it.name}" }
            if (one != null) return "Delete $one?"
            val what = listOfNotNull(
                games.size.takeIf { it > 0 }?.let { if (it == 1) "1 game" else "$it games" },
                folders.size.takeIf { it > 0 }?.let { if (it == 1) "1 folder" else "$it folders" }
            ).joinToString(" and ")
            return "Delete $what?"
        }

        private fun message(games: List<LibraryGame>, folders: List<GameLibrary.SubFolder>, fileCount: Int): String = listOfNotNull(
            if (games.isEmpty()) null
            else if (fileCount == 1) "That's 1 file in this folder." else "That's $fileCount files in this folder.",
            when (folders.size) {
                0 -> null
                1 -> "The folder goes with everything in it."
                else -> "Folders go with everything in them."
            },
            "This can't be undone."
        ).joinToString(" ")
    }
}
