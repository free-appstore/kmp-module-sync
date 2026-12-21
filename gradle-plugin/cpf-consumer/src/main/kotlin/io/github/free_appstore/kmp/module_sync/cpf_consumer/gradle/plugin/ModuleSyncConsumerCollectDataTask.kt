package io.github.free_appstore.kmp.module_sync.cpf_consumer.gradle.plugin

import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.ModuleSyncDataService
import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.ModuleSyncLanguage
import org.gradle.api.DefaultTask
import org.gradle.api.provider.Property
import org.gradle.api.services.ServiceReference
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction

abstract class ModuleSyncConsumerCollectDataTask : DefaultTask() {
    @get:Input
    abstract val moduleName: Property<String>

    @get:Input
    abstract val moduleData: Property<String>

    @get:Input
    abstract val language: Property<ModuleSyncLanguage>

    @get:ServiceReference
    abstract val service: Property<ModuleSyncDataService>

    @TaskAction
    fun collect() {
        ModuleSyncLanguage.current.set(language.get())
        service.get().consumerData[moduleName.get()] = moduleData.get()

        logger.error("moduleName: ${moduleName.get()}, moduleData: ${moduleData.get()}")
    }
}