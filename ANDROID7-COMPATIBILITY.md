# Android 7 兼容分支

分支 `compat-api24`，由 main 创建，最低运行版本为 Android 7.0 / API 24。主工程及独立 api 工程保持一致，compileSdk 37、targetSdk 37 和正式签名不变。

Android 11 的历史进程退出记录仅在 API 30 以上查询；旧系统仍写启动日志。旧系统在 TCP ADB 监听不可用时提示连接电脑激活，不再进入 Android 11 的 mDNS/TLS 配对发现流程。旧版首页显示 TCP 入口，隐藏无线配对、自动配对和无线调试重开设置，不写入不存在的无线调试设置。

用户服务启动在 API 24/25 改用 Shell 的输出重定向和有界轮询等待，保留原 15 秒超时和中断行为，清理使用 destroy。API 26 以上仍用原限时等待和强制清理。Release Lint 开启依赖模块检查，覆盖后台服务、启动器及 provider；已有版本判断和旧系统 receiver 注册的检查器误报做了明确处理。

## 激活与功能边界

- Android 7 没有 Android 11 的系统无线调试配对功能。非 root 设备通常需在每次重启后通过电脑 USB ADB 激活，或使用设备已经存在且授权可用的 TCP ADB 通道。root 激活仍可用。
- USB 调试开关、WRITE_SECURE_SETTINGS 权限及 APK 的兼容改动不能替代缺失的系统无线调试功能。
- 将服务授权给 Ding 后，Ding 可使用 Shell 截图；Android 7 没有无障碍直接截图接口。
- Ding 的 ADB 中继还要求手机上 TCP 5555 可用，仅安装两个 APK 不会自动建立这个监听。

## 测试范围

最低版本和 Android API 调用通过 Manifest / Android Lint 检查。新增 API 24、25、27 的配置与通知测试；还需在老手机确认安装、授权、USB 激活、Shell 命令、截图及重启后的恢复。

本地构建的 signing.properties 路径已修复为仓库内原正式 keystore 的相对路径，签名证书与旧版一致；没有变更签名材料。

参考：[Shizuku 官方启动指南](https://shizuku.rikka.app/guide/setup/)。

## 2026-12-22 测试结果

`manager:testDebugUnitTest` 104 项和 `server:testDebugUnitTest` 5 项全部通过（共 109 项）。新增的 9 项兼容测试覆盖 API 24、25、27 的设置、通知和无线调试降级；另有策略测试确认旧系统无 TCP 监听时需要电脑激活，8 项进程测试覆盖 API 24/25/26/34 的退出、超时、中断和清理行为。

14.6.6（versionCode 72）正式包构建完成，含依赖模块的 Release Lint 为 0 错误；manager、rish 的四架构原生库均构建通过。最低 API 24、targetSdk 37、主程序及内置 rish DEX 均为 037。APK 面向 API 24 的签名验证通过，证书 SHA-256 与旧版相同：`4232b7bcee8fc3f3abcdd57adb80ec30ddf86d1ae9ff984d4e5d053cf69578e3`。

原始制品：`out/apk/sheverying-v14.6.6-release.apk`；便于与助手一起安装的副本：`C:/Desktop/y/ding/out/ndsc-api24/sheverying-v14.6.6-api24-release.apk`。APK SHA-256：`350234F5EC8B2A1F014F06F871FD14768C1008451B80B1C9DF849BF74386F737`。未进行真机安装或重启测试。

## 2026-12-23：电脑激活时无法找到 APK

14.6.6 在 Android 7 实机执行 `libshizuku.so` 时，出现空的 `info: apk path is`，随后报 `manager APK is invalid, outdated, or package lookup failed`。启动器原来只执行 `cmd package path`，没有兼容旧系统独立的 `pm path` 实现。

14.6.7（versionCode 73）在 API 24/25 优先执行 `/system/bin/pm path cn.ying.sheverying`，API 26 以上保持 `cmd package path` 优先；首选命令失败、没有输出或没有 base APK 时，尝试另一种查询。每条命令最多等待 5 秒，两次查询仍保持原有约 10 秒的上限。命令失败、超限、未找到 base APK 会打印区分日志。

仍只接受包管理器返回的绝对 `base.apk` 路径，并验证实际路径一致、普通文件及 ZIP 文件头；验证失败时保留已有服务，不根据启动器目录猜测 APK。输出 APK 路径后立即刷新 stdout，避免错误信息与路径日志倒序。

历史包名有拼写错误，按维护者要求，14.6.7 起统一改为 `cn.ying.sheverying`；main 和兼容分支的 APK、启动器、后台服务、内置 rish、Tasker 广播和诊断入口一起修改。Ding 的 main、ndsc、ndsc-api24 也同步使用新标识。迁移步骤见 [PACKAGE-MIGRATION.md](PACKAGE-MIGRATION.md)。

`WARNING: linker: ... unsupported flags DT_FLAGS_1=0x8000001` 出现后启动器已经执行到 `starter begin`，不是本次导致退出的错误。暂不调整 ELF 链接标志。

原生查询回归测试位于 `manager/src/test/cpp/manager_apk_test.cpp`，包含 27 项检查，覆盖 API 24/25/26/30/36 的命令顺序、查询失败回退、旧版和现代路径、split APK、CRLF、空输出和无效路径。Windows 可使用本机 LLVM-MinGW 的 `clang++.exe -std=c++17 -Wall -Wextra -Werror -O2 -static manager/src/test/cpp/manager_apk_test.cpp -o out/manager-apk-test.exe` 编译运行。

设备暂未通过本机 ADB 连接，仍需按迁移步骤安装新包后验证电脑激活及 Binder 授权。如果仍失败，先保留完整启动日志，并采集以下只读结果；不要清除应用数据：

```text
adb shell getprop ro.build.version.sdk
adb shell pm path cn.ying.sheverying
adb shell cmd package path cn.ying.sheverying
```

14.6.7 新包正式构建成功；manager 106 项、server 5 项单元测试通过，原生查询 27 项检查通过，含依赖模块的 Release Lint 为 0 错误。新增身份集成测试验证安装包、服务端常量、诊断/兼容 Provider 和四个外部控制 action 一致。制品最低 API 24、主 DEX 与 rish DEX 均为 037，四架构启动器均含新包名且不含旧包名，正式签名证书与上述 14.6.6 相同。制品 `out/apk/sheverying-v14.6.7-release.apk`，同步副本 `C:/Desktop/y/ding/out/ndsc-api24/sheverying-v14.6.7-api24-release.apk`，SHA-256 `8236BE10E150E213FAF5428593BE421A2E1594F5D9EE69595BBE49D5E20BE137`。未安装到真机；上面的实机激活问题需在新包上复测。

## 14.6.8：无 shebang 的 pm 脚本

实机 14.6.7 的 `pm path query failed (status=32512)` 解码后为退出码 127，来自原生入口执行查询命令失败。维护者采集到 `/system/bin/pm` 的前三行是普通注释，第一行不是 `#!`；同时在交互 shell 中执行 `pm path cn.ying.sheverying` 能正确返回 `/data/app/cn.ying.sheverying-2/base.apk`。这确认了上一版遗漏：这个 Android 7 ROM 的 pm 是没有 shebang 的脚本，直接 execl 无法启动它，交互 shell 会自动补上解释器。

14.6.8（versionCode 74）改为显式执行 `/system/bin/sh /system/bin/pm path cn.ying.sheverying`。超时和 APK 校验不变；同时保留查询 stderr，在执行失败时打印 errno、解码后的退出码和最多 512 字节的查询输出，便于定位其他 ROM 差异。现有日志中的原始 linker 警告不会阻止进入原生入口，仍不修改 ELF 标志。

本次改动仅在 compat-api24 分支。main 版最低 API 30，继续使用原有的 `cmd package path`；Ding 的三个分支已在 v177 完成包名更正，无需为本次 pm 脚本修复再改动或递增。

新包仍为 `cn.ying.sheverying`，使用正式原签名。已经迁移到 14.6.7 新包名的手机可直接覆盖升级到 14.6.8；仍安装历史错误包名的手机，继续按前面的首次迁移步骤处理。实际激活还需维护者安装新包后复测。

14.6.8 正式构建成功，27 项原生查询检查通过，Release Lint 为 0 错误。主程序和内置 rish DEX 均为 037，四架构原生启动器均核验包含 shell 执行路径和新的错误诊断，签名证书未变化。制品 `out/apk/sheverying-v14.6.8-release.apk`，同步副本 `C:/Desktop/y/ding/out/ndsc-api24/sheverying-v14.6.8-api24-release.apk`，SHA-256 `2C39D7CEB8C9DCCC24CED41E516A516DEA483B27470F254D6FF8BF008518FC85`。此次仅修改原生入口和版本信息，未重复执行上一版已通过的 111 项 JVM 单元测试；本机没有连接该真机，尚未验证新包实际激活。
