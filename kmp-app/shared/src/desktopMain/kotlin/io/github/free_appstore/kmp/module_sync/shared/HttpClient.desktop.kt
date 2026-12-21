package io.github.free_appstore.kmp.module_sync.shared

import io.ktor.client.engine.*
import io.ktor.client.engine.okhttp.*

actual val HttpClientEngineFactory: HttpClientEngineFactory<*>
    get() = OkHttp