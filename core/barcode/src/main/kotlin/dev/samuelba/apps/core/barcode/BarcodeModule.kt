package dev.samuelba.apps.core.barcode

import dev.samuelba.apps.core.domain.codec.CodeEncoder
import dev.samuelba.apps.core.domain.codec.CodeImageExporter
import dev.samuelba.apps.core.domain.codec.CodeImageReader
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class BarcodeModule {
    @Binds
    abstract fun encoder(impl: ZxingCodeEncoder): CodeEncoder

    @Binds
    abstract fun reader(impl: MlKitCodeImageReader): CodeImageReader

    @Binds
    abstract fun exporter(impl: AndroidCodeImageExporter): CodeImageExporter
}
