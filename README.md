# QD3

QD3 是面向 Android QQ 的 Kotlin LSPosed 模块。项目以 Material 3 Expressive 为设计目标，逐步改造联系人、消息、聊天、频道、空间等页面，复用 QQ 的数据、导航和动作回调。

**当前源码基线为 0.6.23。适配目标为 QQ 9.5.5（版本代码 17600）。** 界面覆盖和登录后验收仍在进行。具体进度见[适配与测试状态](docs/STATUS.md)。

## 构建

需要 JDK 21、Android SDK 36 和仓库自带的 Gradle Wrapper。代码直接适配 QQ 现有的 Android View。

```bash
./gradlew :app:assembleDebug :app:testModernDebugUnitTest :app:testLegacyDebugUnitTest
./gradlew :app:lintModernDebug :app:lintLegacyDebug :probe:assembleDebug :probe:lintDebug
```

- `app/src/main/kotlin/dev/qd3` 包含共享实现。 `Target.kt` 管理版本和资源标识，`Module.kt` 注册适配入口。
- `app/src/modern` 适用于支持 libxposed API 101 的框架。
- `app/src/legacy` 适用于传统 Xposed API 82。Modern 和 Legacy 使用同一个应用标识，每次只安装一个。
- `probe` 是独立测试应用，使用虚构内容检验组件。它不会打包进 QD3 模块。

如需在本地开发测试，在授权设备上安装对应变体，在 LSPosed 中启用 QD3 并选中 QQ，然后重启 QQ。遇到兼容问题可在 LSPosed 中禁用 QD3 并重启 QQ，无需清除 QQ 数据。运行 Probe 回归需另备独立模拟器和自行取得的目标 QQ 版本。

```bash
tools/check-probe.sh emulator-5554
```

更换命令中的序列号以匹配独立测试模拟器。建议将任何公开的问题报告限定为去敏后的错误或复现步骤，避免附上会话、帐号信息或登录凭据。

## 许可证

QD3 原创代码和文档使用 [MIT 许可证](LICENSE)。Gradle Wrapper 及其启动脚本沿用 [Apache-2.0](gradle/wrapper/LICENSE)。仓库仅包含项目源码和构建所需文件，不包含 QQ APK、QQ 反编译源码、真实账号数据或设备截图。QD3 是独立项目，与腾讯、Google 和 LSPosed 无隶属关系。
