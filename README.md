<img src="app/src/main/assets/about_icon_sdr.png" alt="云岭星球" height="64">

# CSUSTPlanet-Android

云岭星球是面向长沙理工大学学生的校园服务工具，本仓库为 Android 原生客户端。应用支持课表与日程、成绩与绩点、考试安排、课程与学习通作业、宿舍电量、空教室、校园地图、桌面小组件及实时更新等功能。

本应用的校园网络层由 [csustkit-rs](https://github.com/zHElEARN/csustkit-rs) 提供支持，支持 Android 8.0 及以上系统与 `arm64-v8a` 架构设备。

## 下载安装

请前往 [云岭星球官网](https://planet.zhelearn.com) 获取最新版本的下载方式。

## 本地构建

构建本项目需要 JDK 17、Android SDK 37.1、NDK `28.2.13676358`，并依赖本地编译发布的 [csustkit-rs](https://github.com/zHElEARN/csustkit-rs) Android 库。构建 Release 包还需安装 `cargo-about` 用于生成开源许可清单。

1. 构建 csustkit-rs

   克隆 [csustkit-rs](https://github.com/zHElEARN/csustkit-rs) 仓库，配置好 Rust 工具链、`cargo-ndk` 与 `aarch64-linux-android` 目标后，在 `csustkit-rs` 根目录发布本地 Maven 产物：

   ```bash
   ./android/gradlew -p android publishReleasePublicationToDistributionRepository
   ```

   构建产物会生成在 `csustkit-rs/android/build/maven` 目录。

2. 克隆项目

   ```bash
   git clone https://github.com/zHElEARN/CSUSTPlanet-Android.git
   cd CSUSTPlanet-Android
   ```

3. 项目配置

   - **构建配置**

     复制配置模板，并将 `csustkitDir` 指向本地 `csustkit-rs` 仓库根目录，同时按需填写后端 API 等配置：

     ```bash
     cp user.properties.template user.properties
     ```

   - **签名配置**

     仅在构建 Release 包时需要。复制签名模板，并将对应的 PKCS12 密钥库文件放入 `signing/` 目录：

     ```bash
     cp signing.properties.template signing.properties
     ```

4. 构建与运行

   使用 Android Studio 打开项目即可直接调试运行，也可以通过 Gradle 命令行构建：

   ```bash
   # 构建 Debug 包
   ./gradlew :app:assembleDebug

   # 构建 Release 包
   ./gradlew :app:assembleRelease
   ```

## 相关项目

| 仓库 | 说明 |
| --- | --- |
| [CSUSTPlanet](https://github.com/zHElEARN/CSUSTPlanet) | 云岭星球 iOS、iPadOS 与 macOS 客户端 |
| [CSUSTPlanet-Android](https://github.com/zHElEARN/CSUSTPlanet-Android) | 云岭星球 Android 客户端 |
| [CSUSTKit](https://github.com/zHElEARN/CSUSTKit) | 长沙理工大学校园服务 Swift 库 |
| [csustkit-rs](https://github.com/zHElEARN/csustkit-rs) | 长沙理工大学校园服务 Rust 库 |
| [go-csust-planet](https://github.com/zHElEARN/go-csust-planet) | 云岭星球配套后端服务与管理后台 |
| [csust-planet-share](https://github.com/zHElEARN/csust-planet-share) | 云岭星球官网与多端下载分享页 |

## 贡献

欢迎为 CSUSTPlanet-Android 做出贡献，你可以 Fork 本仓库，完成修改后提交 Pull Request。

如果你在使用过程中遇到问题或有改进建议，也欢迎提交 Issue。

## 许可证

本项目采用 [MIT License](LICENSE) 开源。

---

_免责声明: 本项目仅供学习与技术研究使用，请勿用于任何非法用途。在使用过程中请遵守学校相关网络安全规定。_
