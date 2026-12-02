俄影译 RuSub — 原生安卓 APK 工程包（适配一加 13 / ColorOS 16.0.3.501）
==========================================================================

【功能特性】
1. 直接悬浮在官方 YouTube App 之上（基于安卓 AccessibilityService + SYSTEM_ALERT_WINDOW 系统悬浮窗）；
2. 支持 3 种字幕源语言切换：
   - 自动识别（俄语/英语字幕均可）
   - 仅俄语字幕（RU -> 简体中文）
   - 仅英语字幕（专为“俄语原声但 YouTube 只配了英文字幕”的视频设计）
3. 支持一键切换「字幕上方 / 字幕下方」、手指自由拖动位置、点「小窗」展开口语详情与历史字幕；
4. 内置本地俄语+英语离线翻译词库，并可开关「纯离线模式（0 API 请求）」；联网时仅调用严格锁定的免费层级 API。

【无需电脑 / 无需 Android Studio，3 分钟云端免费生成 .apk】
1. 在 GitHub 创建一个免费的仓库（公开或私有均可），把本压缩包解压后的全部文件上传进去（务必包含 .github/workflows/build-apk.yml）。
2. 打开仓库顶部的 Actions 标签页，点击「Build RuSub Android APK」→「Run workflow」。
3. 等待约 2~3 分钟编译完成后，点击底部 Artifacts 里的「rusub-oneplus13-apk」即可下载真正的 app-debug.apk 并安装到一加 13！

【有电脑的用户（Android Studio）】
- 直接用 Android Studio 打开解压后的文件夹，点击 Build -> Build Bundle(s) / APK(s) -> Build APK(s) 即可生成 .apk。

【一加 13（ColorOS 16.0.3.501）安装后权限设置】
1. 安装完成后打开「俄影译悬浮字幕」，先开启悬浮窗权限；
2. 若在无障碍设置里看到“受限设置”，前往：设置 -> 应用管理 -> 俄影译悬浮字幕 -> 右上角三个点 -> 允许受限设置，然后开启「俄影译 · YouTube 字幕捕获服务」即可在官方 YouTube App 中使用。
