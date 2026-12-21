package io.github.free_appstore.kmp.module_sync.util.gradle.plugin

import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import java.util.concurrent.ConcurrentHashMap

abstract class ModuleSyncDataService : BuildService<BuildServiceParameters.None> {

    val publisherData = ConcurrentHashMap<String, String>()

    val consumerData = ConcurrentHashMap<String, String>()
}