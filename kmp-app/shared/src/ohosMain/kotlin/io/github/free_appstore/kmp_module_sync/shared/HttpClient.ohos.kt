package io.github.free_appstore.kmp_module_sync.shared

import io.ktor.client.*
import io.ktor.client.engine.curl.*

actual val httpClient = HttpClient(Curl) {
    engine {
        caPath = "/etc/security/certificates"
    }
}