package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import org.gradle.api.Action
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.HasConfigurableValue
import org.gradle.api.tasks.Nested
import org.gradle.kotlin.dsl.newInstance
import org.gradle.kotlin.dsl.property
import org.jetbrains.kotlin.gradle.plugin.mpp.DefaultCInteropSettings
import java.util.*
import javax.inject.Inject

@DslMarker
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
private annotation class OhosTargetExtensionExtensionDsl

@OhosTargetExtensionExtensionDsl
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

    var cinterop: Action<NamedDomainObjectContainer<DefaultCInteropSettings>>? = null
        private set

    fun harmonyApp(action: Action<HarmonyAppConfig>) {
        action.execute(harmonyApp)
    }

    fun cinterop(action: Action<NamedDomainObjectContainer<DefaultCInteropSettings>>) {
        this.cinterop = action
    }
}

@OhosTargetExtensionExtensionDsl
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