# Sheverying 包名更正

14.6.7（versionCode 73）将历史拼写错误的 `cn.ying.sherverying` 改为 `cn.ying.sheverying`，main 和 compat-api24 同步。Ding 的 main、ndsc、ndsc-api24 从 v177 起使用新包名；打卡助手自身仍为 `cn.ying.ding`。

Android 7 请使用 compat-api24 的 14.6.8（versionCode 74）：14.6.7 的包名已正确，但启动器对无 shebang 的系统 pm 脚本缺少显式 shell 调用。此修复无需再次更改 Ding v177 或普通 main 版。

改动覆盖 applicationId、原生启动器、服务端管理器查找、ServiceStarter、内置 rish、Tasker 直接控制广播及拒绝原因字段、权限分组、Binder 扩展字段和诊断 Provider。上游 Shizuku 的兼容权限、Java 类名和通用 Provider 别名继续沿用，不影响既有 Shizuku 客户端协议。

## 手机迁移顺序

1. 在旧 Sheverying 中记录需要保留的设置，导出需要保留的启动日志，并停止 Shizuku 服务。
2. 卸载旧包 `cn.ying.sherverying`。如启用了设备管理员或设备所有者功能，先按原设备管理方式处理该状态，再卸载，不要盲目清除设备数据。
3. 安装新 Sheverying：Android 7 使用最低 API 24 制品，Android 11 及以上可使用 main 制品。新版无法覆盖旧包；新旧包还共用上游兼容 Provider authority，因此不要尝试同时安装。
4. 安装对应分支的 Ding v177。Ding 包名和签名不变，可以覆盖安装，无需卸载或清除其配置。
5. 在新 Sheverying 中重新检查权限、后台保活和自动化设置，必要时开启自动化连接器。内置认证令牌沿用原构建值；Ding 中已有的自定义令牌需要与新应用一致。
6. 通过新应用展示的命令激活，再重新授予/检查 Ding 的 Shizuku 授权。Android 7 通常仍需电脑 USB ADB 激活，重启后按旧系统限制重新操作。

不要复用 `/data/app/...-1/...` 之类旧的安装路径。查询新路径可执行 `adb shell pm path cn.ying.sheverying`；启动命令以新应用首页复制的内容为准。旧 Tasker 任务若显式指定包名、广播 action 或组件所属包，需要重新选择新插件或修改为新包名。

新诊断日志入口为 `content://cn.ying.sheverying.diagnostics/`，仍只允许应用自身、ADB shell 和 root 读取。仅改包名不会将旧包的私有数据自动迁移到新包。

共享 `../deploy/` 的默认 APK、制品元数据及批量脚本仍面向旧部署集合，本轮使用新制品手动迁移。切换批量流程时应同时更新脚本、APK 和校验元数据，避免影响尚未迁移的原公司设备；历史发布记录保留原包名。
