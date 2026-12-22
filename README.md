# kmp-module-sync

基于 Kotlin Multiplatform + Compose Multiplatform 的多端项目示例，演示如何让独立的 HarmonyOS (OHOS) 工程复用 KMP 模块的
`commonMain` 源码。

`kmp-app/shared` 是多端共享代码的唯一来源，通过 Gradle 插件同步到 `harmony-app/shared`，实现 Android / Desktop (JVM) /
iOS / Web (JS & WasmJS) / HarmonyOS 共享同一份业务与 UI 代码。

## 模块说明

### `kmp-app`

| 模块         | 作用                                                                                                                                                                                                                             |
|--------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `shared`     | KMP 共享模块（Android、Desktop、iOS、Web），`commonMain` 是共享代码的唯一来源，含各平台实现、`ohosMain`（OHOS 平台实现与 cinterop）及 Compose 资源。应用 `source` 插件将 `commonMain`/`commonTest` 同步到 `harmony-app/shared`。 |
| `androidApp` | Android 原生应用入口。                                                                                                                                                                                                           |
| `desktopApp` | Desktop (JVM) 原生应用入口（Compose Desktop）。                                                                                                                                                                                  |
| `iosApp`     | iOS 原生应用入口（Xcode 工程）。                                                                                                                                                                                                 |
| `webApp`     | Web 原生应用入口（JS / WasmJS）。                                                                                                                                                                                                |

### `harmony-app`

独立的 OHOS 工程（被根工程 `includeBuild` 引入）。

| 模块         | 作用                                                                                                                                                                                                                                                                                                               |
|--------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `harmonyApp` | 原生 HarmonyOS 工程（ArkTS / hvigor），`entry` 通过 N-API 加载 `libkn.so` 渲染 Compose UI。                                                                                                                                                                                                                        |
| `shared`     | 仅产出 OHOS 制品的 Kotlin 桥接模块，声明 `ohosArm64`/`ohosX64` 目标并生成 `libkn.so`、`libkn_api.h` 与 Compose 资源。自身不提供 `commonMain` 实现，应用 `ohos-target` 插件复用来源工程的 ohos 源码；提供 `publishDebugBinariesToHarmonyApp` / `publishReleaseBinariesToHarmonyApp` 任务把制品复制到 `harmonyApp`。 |

### `gradle-plugin`（被根工程 `includeBuild` 引入）。

| 模块                        | 插件 ID                                               | 作用                                                                                                                                                                                                                                                                                                                                                                                                                                 |
|-----------------------------|-------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `source-gradle-plugin`      | `io.github.free-appstore.kmp.module-sync.source`      | 用于源码侧（`kmp-app/shared`）。配置 `moduleSyncSource { targetProjectPath }`，注册 `syncCommonMainToTarget` 任务，把 `src/commonMain` 与 `src/commonTest` 同步到目标工程的构建目录。                                                                                                                                                                                                                                                |
| `ohos-target-gradle-plugin` | `io.github.free-appstore.kmp.module-sync.ohos-target` | 用于 OHOS 目标侧（harmony-app/shared），配置 moduleSyncOhosTarget { sourceProjectPath }。ohos-target 插件将 harmony-app/shared 定位为 CPF 的 OHOS Kotlin 胶水层：该模块不提供 ohosMain、commonMain 等源码内容，只保留 build.gradle.kts 与生成的 build 目录；ohosMain 等源集及 cinterop 全部从 sourceProjectPath 指向的项目（kmp-app/shared）读取，同时把同步生成的 commonMain / commonTest 源码、资源和 Compose 资源挂载到目标工程。 |
| `util-gradle-plugin`        | —                                                     | 公共工具：`resolvePath` 路径解析、`LocalizedMessage` 中英文消息本地化。                                                                                                                                                                                                                                                                                                                                                              |

## 同步流程

```bash
# 1. 同步来自 kmp-app/shared 的 commonMain / commonTest 至 harmony-app/shared 工程中去
./gradlew :kmp-app:shared:syncCommonMainToTarget

# 2. 编译 OHOS 桥接制品并发布到原生工程，未来会集成到 ohos-target 插件中去
./gradlew :harmony-app:shared:publishDebugBinariesToHarmonyApp
./gradlew :harmony-app:shared:publishReleaseBinariesToHarmonyApp

# 3. 用鸿蒙开发工具打开 harmony-app/harmonyApp 构建运行
```

## 其他构建命令

- Android：`./gradlew :kmp-app:androidApp:assembleDebug`
- Desktop：`./gradlew :kmp-app:desktopApp:run`
- Web：`./gradlew :kmp-app:webApp:wasmJsBrowserDevelopmentRun` / `./gradlew :kmp-app:webApp:jsBrowserDevelopmentRun`
- iOS：用 Xcode 打开 `kmp-app/iosApp` 运行
