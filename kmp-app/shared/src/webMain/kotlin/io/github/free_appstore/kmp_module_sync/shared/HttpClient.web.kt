package io.github.free_appstore.kmp_module_sync.shared

import io.ktor.client.*
import io.ktor.client.engine.js.*

actual val httpClient = HttpClient(Js)