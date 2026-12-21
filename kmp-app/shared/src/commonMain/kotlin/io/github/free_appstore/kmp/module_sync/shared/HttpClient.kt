package io.github.free_appstore.kmp.module_sync.shared

import io.ktor.client.*
import io.ktor.client.engine.*

expect val HttpClientEngineFactory: HttpClientEngineFactory<*>

val httpClient = HttpClient(HttpClientEngineFactory)