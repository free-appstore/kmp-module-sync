package io.github.free_appstore.kmp.module_sync.ohos_target.gradle.plugin

import org.gradle.api.model.ObjectFactory
import org.gradle.kotlin.dsl.property
import java.util.*
import javax.inject.Inject

open class OhosTargetExtension @Inject constructor(
    objects: ObjectFactory
) {

    val locale = objects.property<Locale>().convention(Locale.ENGLISH)

    val sourceProjectPath = objects.property<String>().convention(null)
}