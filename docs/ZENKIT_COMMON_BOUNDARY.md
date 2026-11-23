# zenkit-common 第一版边界

`zenkit-common` 是共享 Android 库，不是控制所有 App 的主工程。

## 放入

- `designsystem`：ZenKit DS v1 Compose Theme、颜色、Shape、Typography
- `ui`：TopBar、Card、SettingRow、EmptyState、Dialog、Key
- `config`：DataStore / SharedPreferences 封装
- `i18n`：通用文案和 locale 工具
- `permissions`：权限请求辅助
- `notification`：通知通道工具
- `testing`：FakeClock、测试规则

## 不放入

- Calculator 表达式内核
- Clock 倒计时 / 秒表 / 闹钟算法
- Weather API 模型
- 任何具体业务页面

判断规则：只有两个以上 App 真正复用并且稳定后，才下沉到 `zenkit-common`。
