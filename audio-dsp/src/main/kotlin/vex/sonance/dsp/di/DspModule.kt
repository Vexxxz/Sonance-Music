package vex.sonance.dsp.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import vex.sonance.dsp.controller.DspController
import vex.sonance.dsp.controller.DspControllerImpl

@Module
@InstallIn(SingletonComponent::class)
abstract class DspModule {

  @Binds @Singleton abstract fun bindDspController(impl: DspControllerImpl): DspController
}
