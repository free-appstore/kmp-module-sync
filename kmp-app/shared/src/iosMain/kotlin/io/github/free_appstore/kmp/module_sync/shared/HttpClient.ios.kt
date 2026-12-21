package io.github.free_appstore.kmp.module_sync.shared

import io.ktor.client.engine.*
import io.ktor.client.engine.darwin.*

actual val HttpClientEngineFactory: HttpClientEngineFactory<*>
    get() = Darwin