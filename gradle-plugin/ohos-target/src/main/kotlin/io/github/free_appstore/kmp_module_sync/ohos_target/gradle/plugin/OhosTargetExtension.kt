package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import org.gradle.api.Action
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.HasConfigurableValue
import org.gradle.api.tasks.Nested
import org.gradle.kotlin.dsl.newInstance
import org.gradle.kotlin.dsl.property
import java.util.*
import javax.inject.Inject

open class OhosTargetExtension @Inject constructor(
    objects: ObjectFactory
) {

    val locale = objects.property<Locale>()
        .convention(Locale.ENGLISH)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    val sourceProjectPath = objects.property<String>()
        .convention(null)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    @get:Nested
    val harmonyApp = objects.newInstance<HarmonyAppConfig>()

    @get:Nested
    val cinterop = objects.newInstance<CInteropConfig>()

    fun harmonyApp(action: Action<HarmonyAppConfig>) {
        action.execute(harmonyApp)
    }

    fun cinterop(action: Action<CInteropConfig>) {
        action.execute(cinterop)
    }
}

open class HarmonyAppConfig @Inject constructor(
    objects: ObjectFactory
) {

    val enabled = objects.property<Boolean>()
        .convention(false)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    val projectPath = objects.property<String>()
        .convention(null)
        .apply(HasConfigurableValue::finalizeValueOnRead)
}

open class CInteropConfig @Inject constructor(
    objects: ObjectFactory
) {

    val enabled = objects.property<Boolean>()
        .convention(false)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    val defFile = objects.property<String>()
        .convention("resource.def")
        .apply(HasConfigurableValue::finalizeValueOnRead)

    val includeDir = objects.property<String>()
        .convention("include")
        .apply(HasConfigurableValue::finalizeValueOnRead)
}