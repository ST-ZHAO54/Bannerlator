package com.winlator.star.store

import android.content.Context
import java.io.File

/** Non-Steam store folder import removed (Steam uses [SteamFolderAdopt]). */
object StoreFolderImport {
    class Game(val id: String, val name: String, val keys: List<String>)
    class Found(val folder: File, val game: Game?)
    class Result(val found: List<Found>, val games: List<Game>)

    fun candidates(ctx: Context, store: StoreInstallLocations.Store): List<Game> = emptyList()
    fun scan(ctx: Context, store: StoreInstallLocations.Store, picked: File): Result = Result(emptyList(), emptyList())
    fun adopt(ctx: Context, store: StoreInstallLocations.Store, game: Game, folder: File): String? =
        "Only Steam store is supported."
}
