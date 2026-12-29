package io.github.free_appstore.kmp_module_sync.source.gradle.plugin

import org.gradle.api.Action
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.HasConfigurableValue
import org.gradle.api.tasks.Nested
import org.gradle.kotlin.dsl.newInstance
import org.gradle.kotlin.dsl.property
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet
import java.util.*
import javax.inject.Inject

@DslMarker
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
private annotation class SourceExtensionDsl

@SourceExtensionDsl
open class SourceExtension @Inject constructor(
    objects: ObjectFactory
) {

    val locale = objects.property<Locale>()
        .convention(Locale.ENGLISH)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    val targetProjectPath = objects.property<String>()
        .convention(null)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    @get:Nested
    val commonExtra = objects.newInstance<CommonExtraConfig>()

    fun commonExtra(action: Action<CommonExtraConfig>) {
        action.execute(commonExtra)
    }
}

@SourceExtensionDsl
open class CommonExtraConfig @Inject constructor(
    objects: ObjectFactory
) {

    val enabled = objects.property<Boolean>()
        .convention(true)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    val sourceSetGroupName = objects.property<String>()
        .convention("commonExtra")
        .apply(HasConfigurableValue::finalizeValueOnRead)

    var mainSourceSetAction: Action<KotlinSourceSet>? = null
        private set

    var testSourceSetAction: Action<KotlinSourceSet>? = null
        private set

    fun mainSourceSet(action: Action<KotlinSourceSet>) {
        this.mainSourceSetAction = action
    }

    fun testSourceSet(action: Action<KotlinSourceSet>) {
        this.testSourceSetAction = action
    }
}