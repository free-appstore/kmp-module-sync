package io.github.free_appstore.kmp.module_sync.publisher.gradle.plugin

import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.ModuleSyncDataService
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.register

@Suppress("unused")
class ModuleSyncPublisherGradlePlugin : Plugin<Project> {

    override fun apply(target: Project) {
        val ext = target.extensions.create<ModuleSyncPublisherExtension>("moduleSyncPublisher")
        val serviceProvider = target.gradle.sharedServices.registerIfAbsent(
            "moduleSyncData",
            ModuleSyncDataService::class.java,
        ) {

        }
        val collectDataTask = target.tasks.register<ModuleSyncPublisherCollectDataTask>("moduleSyncPublisherCollectData") {
            group = "kmp-module-sync"
            moduleName.set(project.name)
            moduleData.set(project.provider { ext.syncId.orNull ?: (project.group as? String) ?: "" })
            language.set(ext.language)
            service.set(serviceProvider)
        }
        val aggregateTask = target.tasks.register("moduleSyncAggregate") {
            group = "kmp-module-sync"
            dependsOn(collectDataTask)
        }
        target.gradle.projectsEvaluated {
            val allCollectDataTasks = target.rootProject.allprojects
                .flatMap {
                    listOfNotNull(
                        it.tasks.findByName("moduleSyncConsumerCollectData"),
                        it.tasks.findByName("moduleSyncPublisherCollectData"),
                    )
                }

            aggregateTask.configure {
                dependsOn(allCollectDataTasks)
            }
        }
    }
}