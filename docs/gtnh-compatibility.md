# GTNH 双版本兼容

目标：同一份 `jdkjarversion21enforcer-0.6.0.jar` 用于 GTNH `2.8.4` 和 `2.9.0-beta-3`，保留中英双语启动提示。Java ≤ 21 不执行修复流程；Java 22+ 按实际 JarFile 版本决定是否重启。

## 版本依据

整合包清单来自 DreamAssemblerXXL 的固定版本文件：

- [2.8.4 manifest](https://raw.githubusercontent.com/GTNewHorizons/DreamAssemblerXXL/master/releases/manifests/2.8.4.json)，SHA-256：`A87804902B60FE450200E68631A586CB989051F1D96BC70D5A6083C6E90A84AE`。
- [2.9.0-beta-3 manifest](https://raw.githubusercontent.com/GTNewHorizons/DreamAssemblerXXL/master/releases/manifests/2.9.0-beta-3.json)，SHA-256：`450FBBB50881F076C74A21F0FC501089598EA814EEAB431320613C3FDE44466B`。

| 整合包 | lwjgl3ify | RFB | Gson |
|---|---|---|---|
| 2.8.4 | 2.1.16 | 1.0.11 | 2.10.1 |
| 2.9.0-beta-3 | 3.0.31 | 1.1.1 | 2.13.2 |

lwjgl3ify 版本取自清单；RFB 与 Gson 取自对应 lwjgl3ify 标签的构建声明：

- [2.1.16 dependencies.gradle](https://github.com/GTNewHorizons/lwjgl3ify/blob/2.1.16/dependencies.gradle)
- [3.0.31 libs.versions.toml](https://github.com/GTNewHorizons/lwjgl3ify/blob/3.0.31/gradle/libs.versions.toml)

## 共同运行契约

- Minecraft 1.7.10 / Forge 10.13.4.1614 的 Mod、CoreMod、生命周期与 Tweaker 接口保持原编译基线。
- 两版均从 `<gameDir>/config/lwjgl3ify-relauncher.json` 读取配置，`customOptions` 为字符串数组，`ConfigObject.toJvmArgs()` 将其转发给子 JVM。
- 两版 RFB 插件均将 `Launch.blackboard["lwjgl3ify:rfb-booted"]` 设为 `Boolean.TRUE`；相应 Tweaker 跳过自身重启器。因此 RFB 模式不能只靠修改 JSON，本模组继续保留自己的重启流程。
- 未引入 lwjgl3ify / RFB 的生产硬依赖，也不将两套启动库打入模组 JAR。`dependencies.gradle` 保留 2.8.4 编译基线；无需为了兼容新版启动库升级整套构建插件。

## 自动验证

```bat
gradlew.bat test
gradlew.bat testGtnh284 testGtnh29Beta3
gradlew.bat testGtnh284 testGtnh29Beta3 -PcompatibilityJavaVersion=25
gradlew.bat build
```

两组兼容性任务各自启动测试 JVM（默认 Java 21，可通过 `compatibilityJavaVersion` 切换），并优先加载目标版本的真实 lwjgl3ify、RFB、Gson JAR；检查实际类来源，防止误用基础测试环境的旧依赖。测试执行真实 `RelauncherConfig.load()` 与 `toJvmArgs()`，覆盖已有配置保留、最小配置默认值、参数注入与幂等性，以及真实 RFB 的 blackboard、参数捕获、Tweaker 接口和系统类加载器定位。RFB 流程在 Java 21 下跳过，在 Java 25 下进入 headless 配置兜底。

这些测试不启动完整 Minecraft，也不验证 OpenGL、整合包所有模组、存档或真实服务器运行。完整双版本游戏验收仍需分别检查：Java 25 未加 `-D` 时重启后进入主菜单，已加 `-D` 时不提示，日志确认实际 JarFile 版本为 21；Java 21 不弹修复提示。

## 本次验证结果（2026-09-24）

- 基础测试：104 项通过。
- 2.8.4、2.9.0-beta-3：各 6 项真实依赖兼容性测试，在 Java 21 / Java 25 均通过，无失败或跳过。
- `spotlessApply build --offline --no-daemon -PautoUpdateBuildScript=false` 完整成功。
- 发布 JAR 最高 class major 52，未包含上述测试依赖或兼容性测试类。完整整合包运行仍待实机验收。
