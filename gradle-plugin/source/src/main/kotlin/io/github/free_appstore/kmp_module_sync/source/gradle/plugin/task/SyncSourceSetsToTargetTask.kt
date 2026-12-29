package io.github.free_appstore.kmp_module_sync.source.gradle.plugin.task

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.ProjectWrapper
import org.gradle.api.tasks.Sync
import org.gradle.kotlin.dsl.register
import java.io.File

/**
 * 同步 commonMain, commonTest, nativeMain, nativeTest 到 target 项目中去
 */
internal fun ProjectWrapper.registerSyncSourceSetsToTarget(targetProjectPath: File) = configure {
    tasks.register<Sync>("syncSourceSetsToTarget") {
        group = "kmp module sync: source"

        val kmpModuleSyncDir = targetProjectPath.resolve("build/generated/kmpModuleSync")

        into(kmpModuleSyncDir)

        // common
        from(layout.projectDirectory.dir("src/commonMain")) {
            into("src/commonMain")
        }
        from(layout.projectDirectory.dir("src/commonTest")) {
            into("src/commonTest")
        }

        // native
        from(layout.projectDirectory.dir("src/nativeMain")) {
            into("src/nativeMain")
        }
        from(layout.projectDirectory.dir("src/nativeTest")) {
            into("src/nativeTest")
        }
    }
}

/**
 * 同步 commonMain, nativeMain 到 target 项目中去
 */
internal fun ProjectWrapper.registerSyncMainSourceSetsToTarget(targetProjectPath: File) = configure {
    tasks.register<Sync>("syncMainSourceSetsToTarget") {
        group = "kmp module sync: source"

        val kmpModuleSyncDir = targetProjectPath.resolve("build/generated/kmpModuleSync")

        into(kmpModuleSyncDir)
        from(layout.projectDirectory.dir("src/commonMain")) {
            into("src/commonMain")
        }
        from(layout.projectDirectory.dir("src/nativeMain")) {
            into("src/nativeMain")
        }
    }
}

/**
 * 同步 commonTest, nativeTest 到 target 项目中去
 */
internal fun ProjectWrapper.registerSyncTestSourceSetsToTarget(targetProjectPath: File) = configure {
    tasks.register<Sync>("syncTestSourceSetsToTarget") {
        group = "kmp module sync: source"

        val kmpModuleSyncDir = targetProjectPath.resolve("build/generated/kmpModuleSync")

        into(kmpModuleSyncDir)
        from(layout.projectDirectory.dir("src/commonTest")) {
            into("src/commonTest")
        }
        from(layout.projectDirectory.dir("src/nativeTest")) {
            into("src/nativeTest")
        }
    }
}