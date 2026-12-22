# Sheverying

Sheverying 是面向 Android 的 Shizuku / Shevery 服务管理器，基于 Shizuku 与 Shevery 项目构建。它支持通过无线调试启动服务、在启动后恢复服务，并提供供自动化工具调用的控制接口。

[English](README.EN.md)

## 主要功能

- 使用无线调试启动 Android 系统服务，也支持项目提供的 root 启动路径。
- 在设备重启或应用更新后尝试恢复服务。
- 管理应用授权，并提供 Shizuku 兼容的 API、广播和 Provider 接口。
- 提供自动化控制接口，可由 Tasker 类工具请求启动服务。

启动方式和后台恢复能力会受到 Android 版本、厂商系统及设备设置影响。

## Dhizuku 与应用冻结

打开底部 **设备管理员** 标签页。如果当前设备或资料已由 Dhizuku 管理，点 **授予 Dhizuku 权限**。也可以打开 **设置说明**，复制 ADB 命令把 Sheverying 设为设备所有者或当前资料的所有者。授权后可按应用名称或包名查找已安装的应用，包括系统内置应用。冻结会把应用从启动器中隐藏，已冻结的应用仍可在本页解冻。

上游 Shevery 15.0.r1151 的所有者功能还包括通过 DPM 启用 ADB、安装和卸载应用、委派 Android 管理范围、转移或停用所有者。Shevery 担任所有者时，也能向第三方应用提供 Dhizuku API，支持一次性授权、授权名单和兼容套件。上游提供了应用隐藏接口和冻结权限委派，新标签页提供直接操作入口。

上游在 14.6 系列移除了通过 Dhizuku 启动 Shevery 服务的路径。此页的冻结操作使用 Android 设备策略，适用于当前用户或资料。[上游所有者指南](https://github.com/HmnDev-Tech/shevery/blob/0dbe6afa/docs/device-owner.md) · [移除启动入口的提交](https://github.com/HmnDev-Tech/shevery/commit/4b8cb5e1)

## 兼容性

- 应用 ID 为 `cn.ying.sheverying`。
- 更正包名后的首次安装请按[迁移步骤](PACKAGE-MIGRATION.md)操作，旧包需先卸载。
- 保留 Shizuku 兼容 authority `moe.shizuku.privileged.api` 和相关服务接口。
- 最低支持 Android 7.0（API 24）。Android 10 及以下非 root 设备重启后通常需要电脑激活；系统无线调试配对仍仅限 Android 11 及以上。详见 [旧版兼容说明](ANDROID7-COMPATIBILITY.md)。
- 当前版本为 `14.6.5`，`versionCode` 为 `71`。应用、服务和 API 版本从根目录 `version.properties` 读取。

覆盖安装需要 APK 使用与设备上已安装版本相同的签名密钥。使用不同密钥构建的 APK 需要先卸载旧版，卸载可能清除应用数据。若要继续给现有安装升级，请安全保管并使用同一 release keystore。

## 自动化令牌

连接器默认开启。自动化令牌在构建时从未跟踪的 `.automation-token` 文件嵌入 APK，同一工作副本重复构建会复用该值，旧的随机令牌偏好不参与认证。显式关闭过连接器的用户设置仍会保留。

CI 发布使用 `RELEASE_AUTOMATION_TOKEN` Secret；内部手机部署使用本地构建，其 `.automation-token` 必须与 Ding 的内置令牌一致。两种 APK 的令牌可以不同，但沿用同一 release key。第三方自动化工具可从设置页复制对应 APK 的令牌。

`14.6.4` 修复连接器默认关闭的问题。内部本地构建还会核对与 Ding 的令牌兼容性；使用当前 release key 签名的 `14.6.3` 可直接覆盖更新，保留配对和权限。不能仅因签名和版本一致就把 CI APK 当作内部部署包。

## 构建与测试

需要 JDK 21、Android SDK、Android NDK `30.0.16248370` 和 CMake `3.22.1`。项目使用 Gradle Wrapper。

运行单元测试并构建 Debug 版本：

```shell
./gradlew :manager:testDebugUnitTest :manager:assembleDebug
```

构建 Release 版本：

```shell
./gradlew :manager:assembleRelease -PrequireReleaseSigning=true
```

只构建 arm64 APK 时追加 `-PtargetAbi=arm64-v8a`。Windows 使用 `gradlew.bat`。

Release 构建读取本机 `signing.properties` 中的签名配置，缺少有效 keystore 时直接失败，不回退到 debug 签名；Debug 构建仍可使用 Android 的开发签名。该配置和 keystore 不应提交到仓库。覆盖现有安装必须沿用同一 release key。

正式发布通过 GitHub Actions 的版本标签流程完成。仓库管理员需要配置 `RELEASE_KEYSTORE_BASE64`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD` 和 `RELEASE_AUTOMATION_TOKEN` 五项 Secrets。推送与 `version.properties` 一致的 `v*` 标签后，工作流运行单元测试、使用 release key 构建 arm64 APK、校验证书指纹，并创建或更新对应 Release。正式 APK 请从 [Releases](https://github.com/ying-zhang/sheverying/releases) 下载；内部 Ding 手机使用令牌匹配的本地构建。

## 许可证与上游

项目主体采用 Apache-2.0。Shizuku、Nightzuku、图标和第三方依赖保留各自版权及许可证；请查看对应目录中的许可文件。

上游项目：[Shevery](https://github.com/HmnDev-Tech/shevery) · [Shizuku](https://github.com/RikkaApps/Shizuku)
