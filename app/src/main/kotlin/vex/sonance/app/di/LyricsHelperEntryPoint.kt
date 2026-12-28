package vex.sonance.app.di

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import vex.sonance.app.lyrics.LyricsHelper

/** Hilt entry point exposing [LyricsHelper] to non-injected components. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface LyricsHelperEntryPoint {
  fun lyricsHelper(): LyricsHelper
}
