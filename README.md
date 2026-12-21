# kmp-module-sync

[![Maven](https://img.shields.io/badge/Maven-Central-download.svg)](https://central.sonatype.com/search?q=cn.ktorfitx:multiplatform-core)
[![License](https://img.shields.io/badge/Apache-2.0-brightgreen.svg)](https://github.com/annotation-engine/ktorfitx/blob/master/LICENSE-2.0)
![version](https://img.shields.io/badge/version-1.0.0--alpha01-orange.svg)

这是一个基于 Kotlin Multiplatform + Compose Multiplatform 的多端项目示例，主要演示如何让 **HarmonyOS (OHOS) 工程复用 KMP
模块的 `commonMain` 源码**。

整体上，`kmp-app/shared` 是唯一的 `commonMain` 来源，通过 Gradle 插件把它同步到独立的 OHOS 工程 `harmony-app/shared`
中，从而实现 Android / Desktop (JVM) / iOS / Web (JS & WasmJS) / HarmonyOS 多端共享同一份业务与 UI 代码。

## 目录与模块

### `kmp-app`

跨平台主工程，包含共享模块和四个原生宿主工程。

| 模块                 | 作用                                                                                                                                                                                                                                                                                                                                       |
|----------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `kmp-app/shared`     | KMP 共享模块，使用 Compose Multiplatform，目标平台包括 Android、Desktop (JVM)、iOS、Web (JS / WasmJS)。`commonMain` 是多端共享代码的唯一源；此外还包含 `androidMain`、`desktopMain`、`iosMain`、`webMain` 的平台实现，以及 Compose 资源（`commonMain/composeResources`）。该模块应用了 `source` 插件，负责把 `commonMain` 同步到 OHOS 侧。 |
| `kmp-app/androidApp` | Android 原生应用入口（Gradle Android Application），依赖 `kmp-app/shared`。                                                                                                                                                                                                                                                                |
| `kmp-app/desktopApp` | Desktop (JVM) 原生应用入口，使用 Compose Desktop，依赖 `kmp-app/shared`。                                                                                                                                                                                                                                                                  |
| `kmp-app/iosApp`     | iOS 原生应用入口（Xcode 工程），以 Swift 作为宿主并调用 `kmp-app/shared` 生成的 Framework。                                                                                                                                                                                                                                                |
| `kmp-app/webApp`     | Web 原生应用入口，同时支持 JS 与 WasmJS 浏览器目标，依赖 `kmp-app/shared`。                                                                                                                                                                                                                                                                |

### `harmony-app`

独立的 OHOS 工程（作为独立 Gradle 构建被根工程 `includeBuild` 引入），使用 CPF-KMP-CMP 方案编译 Kotlin/Compose 到 OHOS。

| 模块                     | 作用                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
|--------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `harmony-app/harmonyApp` | 原生 HarmonyOS 工程（ArkTS / hvigor / 鸿蒙开发工具链），包含 `entry` 应用模块，通过 N-API 加载 `libkn.so`，并渲染 Compose 提供的 UI。                                                                                                                                                                                                                                                                                                                                     |
| `harmony-app/shared`     | 仅产出 OHOS 制品的 Kotlin 桥接模块。声明 `ohosArm64` / `ohosX64` 目标并生成共享库 `libkn.so`（导出 `libkn_api.h`）以及 Compose 资源；`ohosMain` 中只提供 OHOS 平台的 `actual` 实现（如 `HttpClient.ohos.kt`、`MainArkUIViewController.kt`）。**它本身不提供 `commonMain` 实现**，`commonMain` 由 `kmp-app/shared` 同步而来；另外提供 `publishDebugBinariesToHarmonyApp` / `publishReleaseBinariesToHarmonyApp` 任务，把 `.so`、头文件和 Compose 资源复制到 `harmonyApp`。 |

### `gradle-plugin`

Gradle 插件工程（同样通过 `includeBuild` 引入），包含 3 个模块：

| 模块                        | 插件 ID                                               | 作用                                                                                                                                                                                              |
|-----------------------------|-------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `source-gradle-plugin`      | `io.github.free-appstore.kmp.module-sync.source`      | 应用于源码侧（`kmp-app/shared`）。提供 `moduleSyncSource` 扩展（`targetProjectPath`、`locale`），并注册 `syncCommonMainToTarget` 任务，将当前模块的 `src/commonMain` 复制到目标工程的构建目录中。 |
| `ohos-target-gradle-plugin` | `io.github.free-appstore.kmp.module-sync.ohos-target` | 应用于目标侧（`harmony-app/shared`）。提供 `moduleSyncOhosTarget` 扩展（`sourceProjectPath`、`locale`），用于声明来源工程与本地化消息配置。                                                       |
| `util-gradle-plugin`        | —                                                     | 公共工具库：路径解析 `resolvePath`（支持 `//` 相对根工程、`/` 绝对路径、普通相对路径），以及 `LocalizedMessage`（中/英文消息本地化），供另外两个插件复用。                                        |

## 模块同步机制

`kmp-app/shared` 与 `harmony-app/shared` 通过上述插件解耦：

1. `kmp-app/shared` 应用 `source` 插件，并指定目标工程：

   ```kotlin
   moduleSyncSource {
       targetProjectPath = "//harmony-app/shared"
   }
   ```

2. 执行同步任务：

   ```bash
   ./gradlew :kmp-app:shared:syncCommonMainToTarget
   ```

   该任务会把 `kmp-app/shared/src/commonMain` 复制到 `harmony-app/shared` 的构建目录中。

3. `harmony-app/shared` 应用 `ohos-target` 插件，并将同步生成的目录挂到 `commonMain` 的 Kotlin 源码、资源以及 Compose
   资源目录上（见 `harmony-app/shared/build.gradle.kts`），自身无需也不应再编写 `commonMain` 实现，只需要在 `ohosMain` 中补充
   OHOS 平台的 `actual` 实现。

4. 编译 `harmony-app/shared` 得到 `libkn.so` 与 `libkn_api.h`，再通过 `publishDebugBinariesToHarmonyApp` /
   `publishReleaseBinariesToHarmonyApp` 复制到 `harmony-app/harmonyApp/entry`，由原生 OHOS 工程打包运行。

## 构建与运行

- Android 应用：`./gradlew :kmp-app:androidApp:assembleDebug`
- Desktop 应用：
    - 标准运行：`./gradlew :kmp-app:desktopApp:run`
    - 热重载：`./gradlew :kmp-app:desktopApp:hotRun --auto`
- Web 应用：
    - WasmJS（现代浏览器，速度更快）：`./gradlew :kmp-app:webApp:wasmJsBrowserDevelopmentRun`
    - JS（兼容旧浏览器）：`./gradlew :kmp-app:webApp:jsBrowserDevelopmentRun`
- iOS 应用：用 Xcode 打开 `kmp-app/iosApp` 目录并运行。
- HarmonyOS 应用：
    1. 先同步源码：`./gradlew :kmp-app:shared:syncCommonMainToTarget`
    2. 编译并发布桥接制品到原生工程：`./gradlew -p harmony-app :shared:publishDebugBinariesToHarmonyApp`
    3. 用鸿蒙开发工具打开 `harmony-app/harmonyApp` 构建运行。

## 参考

- [Kotlin Multiplatform](https://www.jetbrains.com.cn/en-us/help/kotlin-multiplatform-dev/get-started.html)
- [Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/)
- [Kotlin/Wasm](https://kotl.in/wasm/)
