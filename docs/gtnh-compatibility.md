# GTNH 双版本兼容

目标：同一份构建产物用于 GTNH `2.8.4` 和 `2.9.2`，保留中英双语启动提示。Java ≤ 21 不执行修复流程；Java 22+ 按实际 JarFile 版本决定是否重启。

## 版本依据

整合包清单来自 DreamAssemblerXXL 的固定版本文件：

- [2.8.4 manifest](https://raw.githubusercontent.com/GTNewHorizons/DreamAssemblerXXL/master/releases/manifests/2.8.4.json)，SHA-256：`A87804902B60FE450200E68631A586CB989051F1D96BC70D5A6083C6E90A84AE`。
- [2.9.2 manifest](https://raw.githubusercontent.com/GTNewHorizons/DreamAssemblerXXL/12e0bf0544e3db0a9e90e7f49059e381efd4794c/releases/manifests/2.9.2.json)，SHA-256：`5920E38BC46B8D98679690CE658BCBCBD5B21ED1A77A2FE6DA4354EA5276927B`。

| 整合包 | lwjgl3ify | RFB | Gson |
|---|---|---|---|
| 2.8.4 | 2.1.16 | 1.0.11 | 2.10.1 |
| 2.9.2 | 3.1.0 | 1.1.1 | 2.13.2 |

lwjgl3ify 版本取自清单；RFB 与 Gson 取自对应 lwjgl3ify 标签的构建声明：

- [2.1.16 dependencies.gradle](https://github.com/GTNewHorizons/lwjgl3ify/blob/2.1.16/dependencies.gradle)
- [3.1.0 libs.versions.toml](https://github.com/GTNewHorizons/lwjgl3ify/blob/3.1.0/gradle/libs.versions.toml)

## 共同运行契约

- Minecraft 1.7.10 / Forge 10.13.4.1614 的 Mod、CoreMod、生命周期与 Tweaker 接口保持原编译基线。
- 两版均从 `<gameDir>/config/lwjgl3ify-relauncher.json` 读取配置，`customOptions` 为字符串数组，`ConfigObject.toJvmArgs()` 将其转发给子 JVM。
- 两版 RFB 插件均将 `Launch.blackboard["lwjgl3ify:rfb-booted"]` 设为 `Boolean.TRUE`；相应 Tweaker 跳过自身重启器。因此 RFB 模式不能只靠修改 JSON，本模组继续保留自己的重启流程。
- lwjgl3ify / RFB 仅用于启动兼容测试。Gradle 默认整合包基线为 2.9.2，生产编译继续使用 Minecraft 1.7.10 / Forge 接口。

## 自动验证

```bat
gradlew.bat test
gradlew.bat testGtnh284 testGtnh292
gradlew.bat testGtnh284 testGtnh292 -PcompatibilityJavaVersion=25
gradlew.bat build
```

两组兼容性任务各自启动测试 JVM（默认 Java 21，可通过 `compatibilityJavaVersion` 切换），并优先加载目标版本的真实 lwjgl3ify、RFB、Gson JAR；检查实际类来源，防止误用基础测试环境的旧依赖。测试执行真实 `RelauncherConfig.load()` 与 `toJvmArgs()`，覆盖已有配置保留、最小配置默认值、参数注入与幂等性，以及真实 RFB 的 blackboard、参数捕获、Tweaker 接口和系统类加载器定位。RFB 流程在 Java 21 下跳过，在 Java 25 下进入 headless 配置兜底。

这些测试不启动完整 Minecraft，也不验证 OpenGL、整合包所有模组、存档或真实服务器运行。完整双版本游戏验收仍需分别检查：Java 25 未加 `-D` 时重启后进入主菜单，已加 `-D` 时不提示，日志确认实际 JarFile 版本为 21；Java 21 不弹修复提示。

## 历史验证（2026-09-24，GTNH 2.8.4 / 2.9.0-beta-3）

- 基础测试：104 项通过。
- 2.8.4、2.9.0-beta-3：各 6 项真实依赖兼容性测试，在 Java 21 / Java 25 均通过，无失败或跳过。
- `spotlessApply build --offline --no-daemon -PautoUpdateBuildScript=false` 完整成功。
- 发布 JAR 最高 class major 52，未包含上述测试依赖或兼容性测试类。完整整合包运行仍待实机验收。
