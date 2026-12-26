# KMP Module Sync

[![KMP Module Sync](https://img.shields.io/badge/Free%20AppStore-official-brightgreen.svg)](https://github.com/free-appstore)
[![License](https://img.shields.io/badge/license-Apache%20License%202.0-blue.svg)](https://github.com/free-appstore/kmp-module-sync/blob/main/LICENSE)
[![Maven Central](https://img.shields.io/badge/maven--central-v1.0.0--alpha01-orange.svg)](https://central.sonatype.com/search?q=io.github.free-appstore.kmp-module-sync)

基于 Kotlin Multiplatform + Compose Multiplatform 的多端项目示例，演示如何让独立的 HarmonyOS (OHOS) 工程复用 KMP 模块的
`commonMain` 源码。

`kmp-app/shared` 是多端共享代码的唯一来源，通过 Gradle 插件同步到 `harmony-app/shared-bridge`，实现 Android / Desktop
(JVM) /
iOS / Web (JS & WasmJS) / HarmonyOS 共享同一份业务与 UI 代码。

<figure style="margin: 0;">
    <figcaption style="margin-bottom: 8px;">运行预览</figcaption>
    <img src="readme/compose-on-all.jpg" alt="generator" style="height: 400px; width: auto;">
</figure>

从左到右分别是：ohos(harmony), ios, android, desktop(JVM), web

## IDEA 插件

<div style="display: flex; gap: 16px; align-items: flex-start;">
    <figure style="margin: 0;">
        <figcaption style="margin-bottom: 8px;">生成器</figcaption>
        <img src="readme/generator.jpg" alt="generator" style="height: 400px; width: auto;">
    </figure>
    <figure style="margin: 0;">
        <figcaption style="margin-bottom: 8px;">工具窗口</figcaption>
        <img src="readme/tool_window.jpg" alt="tool_window" style="height: 400px; width: auto;">
    </figure>
</div>

## 模块说明

### `kmp-app`

| 模块         | 作用                                                                                                                                                                                                                                    |
|--------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `shared`     | KMP 共享模块（Android、Desktop、iOS、Web），`commonMain` 是共享代码的唯一来源，含各平台实现、`ohosMain`（OHOS 平台实现与 cinterop）及 Compose 资源。应用 `source` 插件将 `commonMain`/`commonTest` 同步到 `harmony-app/shared-bridge`。 |
| `androidApp` | Android 原生应用入口。                                                                                                                                                                                                                  |
| `desktopApp` | Desktop (JVM) 原生应用入口（Compose Desktop）。                                                                                                                                                                                         |
| `iosApp`     | iOS 原生应用入口（Xcode 工程）。                                                                                                                                                                                                        |
| `webApp`     | Web 原生应用入口（JS / WasmJS）。                                                                                                                                                                                                       |

### `harmony-app`

独立的 OHOS 工程（被根工程 `includeBuild` 引入）。

| 模块         | 作用                                                                                                                                                                                                                                                                                                               |
|--------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `harmonyApp` | 原生 HarmonyOS 工程（ArkTS / hvigor），`entry` 通过 N-API 加载 `libkn.so` 渲染 Compose UI。                                                                                                                                                                                                                        |
| `shared`     | 仅产出 OHOS 制品的 Kotlin 桥接模块，声明 `ohosArm64`/`ohosX64` 目标并生成 `libkn.so`、`libkn_api.h` 与 Compose 资源。自身不提供 `commonMain` 实现，应用 `ohos-target` 插件复用来源工程的 ohos 源码；提供 `publishDebugBinariesToHarmonyApp` / `publishReleaseBinariesToHarmonyApp` 任务把制品复制到 `harmonyApp`。 |

### `gradle-plugin`（被根工程 `includeBuild` 引入）。

| 模块                        | 插件 ID                                               | 作用                                                                                                                                                                                                                                                                                                                                                                                                                                 |
|-----------------------------|-------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `source-gradle-plugin`      | `io.github.free-appstore.kmp-module-sync.source`      | 用于源码侧（`kmp-app/shared`）。配置 `moduleSyncSource { targetProjectPath }`，注册 `syncCommonMainToTarget` 任务，把 `src/commonMain` 与 `src/commonTest` 同步到目标工程的构建目录。                                                                                                                                                                                                                                                |
| `ohos-target-gradle-plugin` | `io.github.free-appstore.kmp-module-sync.ohos-target` | 用于 OHOS 目标侧（harmony-app/shared），配置 moduleSyncOhosTarget { sourceProjectPath }。ohos-target 插件将 harmony-app/shared 定位为 CPF 的 OHOS Kotlin 胶水层：该模块不提供 ohosMain、commonMain 等源码内容，只保留 build.gradle.kts 与生成的 build 目录；ohosMain 等源集及 cinterop 全部从 sourceProjectPath 指向的项目（kmp-app/shared）读取，同时把同步生成的 commonMain / commonTest 源码、资源和 Compose 资源挂载到目标工程。 |
| `util-gradle-plugin`        | —                                                     | 公共工具：`resolvePath` 路径解析、`LocalizedMessage` 中英文消息本地化。                                                                                                                                                                                                                                                                                                                                                              |

## 配置项目

1. 需要先准备官方的一份 kmp 项目，下载 Kotlin Multiplatform IDEA 插件，后可直接 IDEA 创建项目
2. 准备 CPF-KMP-CMP 支持的 ohos 项目，只需要添加 ohosArm64 和 ohosX64
    - 项目下载地址，这里采用的是 cmp 1.12
      的基线：[点击前往](https://atomgit.com/CPF-KMP-CMP/kmp-cmp-example/tree/cmp-example-1.12)
    - 可 [点击前往](https://maven.eazytec-cloud.com/nexus/#browse/search/maven=) 搜索查看你需要的库是否支持 ohos 目标

      通常版本号为：官方版-开发版，例如：`1.12.0-0.1.0` 中 `1.12.0` 是 Compose Multiplatform 的版本
    - HarmonyOS DEVELOPERS 的教程地址：[点击前往](https://developer.huawei.com/consumer/cn/blog/topic/03228093828012444)
3. 将 CPF 项目复制到 官方 kmp 项目中，并删除 CPF 项目的 gradle/wrapper，保留 gradle/libs.versions.toml

   官方 kmp 项目和 CPF 版本的 ohos kmp 项目使用不同的版本，所以需要手动检查 官方 kmp 的依赖项在 ohos kmp
   的模块中是否添加，后续考虑制作一个依赖检查器，用来自动检查官方 kmp 的 commonMain 模块的依赖是否在 ohos kmp 模块中存在并根据
   CPF 版本规则检查版本号

   然后在 kmp 项目的 settings.gradle.kts 中添加
   `includeBuild("harmony-app")`，这里 harmony-app 是 CPF 项目目录的名称
4. 将 CPF 项目的 ohos 胶水模块的 ohosMain 复制到 kmp 模块和 commonMain 同级的目录中去，并删除 其他包括 commonMain
   等目标，并在 build.gradle.kts 中仅保留 ohos 目标，并删除下方 `tasks.register<Copy>("publish...` 区域的代码，此任务已被集成到
   ohos-target Gradle 插件中去了
5. 在 kmp 源代码模块中添加 `io.github.free-appstore.kmp-module-sync.source` Gradle 插件，在 ohos 胶水模块中添加
   `io.github.free_appstore.kmp_module_sync.ohos_target` Gradle 插件
6. kmp 官方模块的具体配置请参考 [build.gradle.kts](kmp-app/shared/build.gradle.kts)
7. ohos 胶水模块的具体配置请参考 [build.gradle.kts](harmony-app/shared-bridge/build.gradle.kts)
8. 建议将以下文件或目录添加至 .gitignore，不需要上传 git

   因为他们通过 `publishDebugBinariesToHarmonyApp` / `publishReleaseBinariesToHarmonyApp` 任务自动生成
    - entry/libs/**/libkn.so
    - entry/src/main/cpp/include/**/arm64-v8a/libkn_api.h
    - entry/src/main/resources/rawfile/composeResources

## ohos 同步流程

其他平台请使用官方教程

```bash
# 1. 同步来自 kmp-app/shared 的 commonMain 和 commonTest 至 harmony-app/shared 工程中去

# 1.1 commonMain 和 commonTest
./gradlew :kmp-app:shared:syncCommonToTarget

# 1.2 只有 commonMain
./gradlew :kmp-app:shared:syncCommonMainToTarget

# 1.3 只有 commonTest
./gradlew :kmp-app:shared:syncCommonTestToTarget

# 2. 编译 OHOS 桥接制品并发布到原生工程

# 2.1 DEBUG
./gradlew :harmony-app:shared:publishDebugBinariesToHarmonyApp

# 2.2 RELEASE
./gradlew :harmony-app:shared:publishReleaseBinariesToHarmonyApp

# 3. 用鸿蒙开发工具打开 harmony-app/harmonyApp 构建运行
# 3.1 如果你未使用 ohosX64, 请在 鸿蒙项目/entry/build-profile.json5 里的 buildOptions.externalNativeOptions.abiFilters 中移除 x86_64
# 3.2 如果你未使用 ohosArm64，请在 鸿蒙项目/entry/build-profile.json5 里的 buildOptions.externalNativeOptions.abiFilters 中移除 arm64-v8a
```