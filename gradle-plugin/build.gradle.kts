tasks.register("publishAllPublicationsToMavenCentralRepository") {
    description = "发布到 MavenCentral 仓库"
    group = "publishing"

    val tasks = listOf("util", "source", "ohos-target").map { name ->
        ":$name:publishAllPublicationsToMavenCentralRepository"
    }.toTypedArray()
    dependsOn(*tasks)
}