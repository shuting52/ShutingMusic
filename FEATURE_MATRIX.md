# 功能矩阵（v2.0.0-beta）

| 功能 | 源码 | 状态 | 编译 | 测试 | 真机 | 外部依赖/未完成原因 |
|---|---|---|---|---|---|---|
| 本地导入/播放/队列/收藏/历史/断点续播 | ui/App.kt, playback/ | 已实现 | 是 | 单元(歌词) | v1已装运行 | - |
| Liquid Glass 动态流光/7+1主题 | ui/glass/Glass.kt | 已实现(兼容降级) | 是 | - | 待验 | AGSL折射未做 |
| 黑胶/封面/歌词三模式 | ui/player/PlayerScreen.kt | 已实现 | 是 | - | 待验 | - |
| 后台播放/通知/锁屏/耳机 | playback/PlaybackService.kt | 已实现 | 是 | - | 待验 | - |
| 应用内更新(直链进度+直接安装) | update/Updater.kt | 已实现 | 是 | - | 待验 | beta Release+update.json(SHA-256)接通，清单在phase1分支 |
| 固定签名 v1+v2+v3 | app/build.gradle.kts | 已实现 | 是 | apksigner验 | 待验 | 与v1 debug签名不同，首次需卸载旧版 |
| 自建歌单 | data/LibraryStore.kt, ui/App.kt | 基础版(新建/删除/播放全部) | 是 | - | 待验 | 拖动排序/批量添加未做 |
| 听歌统计 | ui/App.kt | 基础版(次数/时长/常听) | 是 | - | 待验 | 图表/年度报告未做 |
| 均衡器8预设 | playback/PlaybackService.kt | 已实现(真实AudioSession) | 是 | - | 待验 | 自定义频段滑杆未做 |
| 音调±12半音/倍速 | playback/PlayerController.kt | 已实现(PlaybackParameters) | 是 | - | 待验 | - |
| 歌词 LRC/SRT/VTT/TTML/ASS | lyrics/LrcParser.kt | 已实现逐行 | 是 | 单元 | 待验 | 逐字扫光/翻译/罗马音未做 |
| 桌面悬浮歌词 | lyrics/FloatingLyricsService.kt | 基础版(拖动/位置保存) | 是 | - | 待验 | 逐字/双语未做 |
| 桌面小组件 | widget/PlayerWidget.kt | 4x2基础版 | 是 | - | 待验 | 多尺寸/封面同步未做 |
| Subsonic/Navidrome音源 | source/SubsonicSource.kt | 接口+搜索已实现 | 是 | - | 待验 | 需用户自备服务器账号，配置UI未做 |
| 六大平台聚合 | source/MusicSource.kt | 架构+未配置标注 | 是 | - | - | 无授权接口，不伪造 |
| 下载管理器 | - | 未实现 | - | - | - | 后续阶段 |
| AI识曲/人声分离/K歌 | - | 未实现 | - | - | - | 需授权服务/合规模型 |
| 频谱可视化 | - | 未实现 | - | - | - | 需PCM tap，避免录音权限 |
| 数据备份导出 | - | 未实现 | - | - | - | 后续阶段 |
