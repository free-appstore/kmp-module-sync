package io.github.free_appstore.kmp.module_sync.shared

import io.ktor.client.engine.*
import io.ktor.client.engine.js.*

actual val HttpClientEngineFactory: HttpClientEngineFactory<*>
    get() = Js