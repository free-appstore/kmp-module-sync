package io.github.free_appstore.kmp.module_sync.cpf_consumer.gradle.plugin

import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.ModuleSyncLanguage
import org.gradle.api.model.ObjectFactory
import org.gradle.kotlin.dsl.property
import javax.inject.Inject

open class ModuleSyncConsumerExtension @Inject constructor(
    objects: ObjectFactory
) {

    val language = objects.property<ModuleSyncLanguage>().convention(ModuleSyncLanguage.ENGLISH)

    val syncId = objects.property<String>().convention(null)
}