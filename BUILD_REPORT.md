# 构建报告 v2.0.0-beta
- ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease：APK 生成成功
- ./gradlew :app:assembleRelease :app:lintDebug：BUILD SUCCESSFUL（修复 UnstableApi lint 错误后）
- 包名 com.shuting.music，versionName 2.0.0-beta，versionCode 5，minSdk 26 / targetSdk 35
- 签名：固定正式证书 CN=Shuting Music，SHA-256 54a63327c7eac496f7c696d4cf92bc541849acadaee705aba66424e5fc002962
- apksigner verify：v2=true，v3=true；v1 在 minSdk 26 上不适用（apksigner 自动省略，Android 8+ 用 v2/v3）
- 与 v1 debug 签名不同：首次安装本版需卸载旧版（数据会清），此后同签名覆盖升级无需卸载
