# 开发进度

## 2026-12-20 第一阶段启动
- 仓库原状：仅 .github/workflows/build.yml，工程由 CI 现场生成，
  内嵌 MainActivity.kt 存在重复 Text / `fontSize = Text(` 语法错误。
- 已重构为标准 Android 工程：Kotlin 1.9.24、AGP 8.7.3、Gradle 8.9、
  Compose BOM 2024.09.03、Media3 1.5.1，minSdk 26 / compileSdk 35 / targetSdk 35。
- 已实现：Liquid Glass 基础材质与 7 主题、原创自适应图标、
  首页/发现/音乐库/我的、本地批量导入与元数据/封面读取、
  黑胶+封面+歌词三模式、唱针动画、悬浮底栏、迷你播放器、播放队列、
  MediaSessionService 后台播放、收藏/历史/断点续播、LRC 导入逐行同步、
  循环/随机/倍速/定时关闭、本地搜索。
- 构建与测试结果见提交说明与交付报告（以实际运行结果为准）。

## 尚未实现
在线音源、AI 功能、均衡器、下载管理、逐字歌词、AGSL 折射、
自建歌单、听歌统计、Room 迁移。详见 ROADMAP.md。

## 构建验证（2026-12-20 本地实际运行）
- `./gradlew :app:testDebugUnitTest :app:assembleDebug`：BUILD SUCCESSFUL（8m49s），单元测试通过。
- `./gradlew :app:lintDebug`：BUILD SUCCESSFUL。
- APK：com.shuting.music，versionCode 2，versionName 1.1.0，
  minSdk 26 / targetSdk 35 / compileSdk 35，18,909,819 字节，
  SHA-256 1fc79fd694703ce852593703c6d0bca91fc17bbd1e66fa41ee7ca95d34c3fa67，
  apksigner verify 通过（debug 签名）。
- GitHub：开发分支 feature/phase1-native-player 已创建；
  批量 push_files 被 GitHub 集成权限拒绝（git trees 403），
  单文件写入可用（README 已推送，commit 1c59d5c），
  其余文件与 PR 待补推。gradle-wrapper.jar 为二进制，
  连接器无法随附，CI 中由 Setup Gradle 重新生成，源码 ZIP 内含完整 jar。

## 2026-12-21 v2.0.0-beta 推进
- 应用内更新、固定正式签名(v1+v2+v3)、Liquid Glass 动态流光、8主题、
  每日推荐/常听/随机漫游、搜索历史、自建歌单基础版、听歌统计基础版、
  真实均衡器8预设、音调±12半音、LRC/SRT/VTT/TTML/ASS 歌词解析、
  桌面悬浮歌词基础版、桌面小组件、Subsonic/Navidrome 音源接口。
- 未完成与外部依赖见 FEATURE_MATRIX.md，不得虚报正式完整版，故以 beta 交付。
- 2026-12-21 用户批准：逐个推送 v2 源码到 feature/v1.1-liquid-glass、
  建 v2.0.0-beta Release 挂 APK、接通应用内更新。update.json 已填
  APK SHA-256；清单暂挂 feature/phase1-native-player 分支（已装 beta
  的 MANIFEST_URL 指向此处），PR 合并到 main 后改址并保留旧址过渡。
  gradlew.bat 与远程仅换行符差异，不重推；.github/workflows/build.yml
  因集成无 workflows 权限仍无法推送（远程为旧版），wrapper jar 为
  二进制无法经连接器推送，CI 由 Setup Gradle 重新生成。
