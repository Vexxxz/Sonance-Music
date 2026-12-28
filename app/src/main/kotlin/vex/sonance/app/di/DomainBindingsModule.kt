package vex.sonance.app.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import vex.sonance.core.repository.PlaylistRepositoryImpl
import vex.sonance.core.repository.SongRepositoryImpl
import vex.sonance.domain.repositories.PlaylistRepository
import vex.sonance.domain.repositories.SongRepository

/** Binds domain repository interfaces to their core implementations. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DomainBindingsModule {

  @Binds @Singleton abstract fun bindSongRepository(impl: SongRepositoryImpl): SongRepository

  @Binds
  @Singleton
  abstract fun bindPlaylistRepository(impl: PlaylistRepositoryImpl): PlaylistRepository
}
