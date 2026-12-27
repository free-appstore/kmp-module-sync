package io.github.free_appstore.kmp_module_sync.source.gradle.plugin

import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.HasConfigurableValue
import org.gradle.kotlin.dsl.property
import java.util.*
import javax.inject.Inject

open class SourceExtension @Inject constructor(
    objects: ObjectFactory
) {

    val locale = objects.property<Locale>()
        .convention(Locale.ENGLISH)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    val targetProjectPath = objects.property<String>()
        .convention(null)
        .apply(HasConfigurableValue::finalizeValueOnRead)
}