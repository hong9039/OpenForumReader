# OpenForumReader（开源免费多论坛聚合客户端）

基于 **Kotlin + Jetpack Compose (Material 3) + Room + OkHttp + Jsoup** 从零构建的开源免费 Android 论坛阅读器，无付费墙、无本地功能数量限制。

## 开箱即用预置与多引擎支持
首次启动自动预置以下三个常用论坛，并订阅代表性综合板块到聚合时间线：
- **NGA 玩家社区** (`https://bbs.nga.cn`)：`NGA` 引擎（`lite=js` JSON 接口 + `GB18030` 解码 + NGA BBCode 解析）
- **Stage1st** (`https://bbs.saraba1st.com/2b`)：`DISCUZ_X` 引擎（标准 Discuz! X Mobile JSON API）
- **4d4y / 原 HiPDA** (`https://www.4d4y.com/forum`)：`DISCUZ_CLASSIC` 引擎（经典 Discuz! 7.x HTML + `GB18030` 表单提交）

## 核心功能
1. **多引擎统一适配与内置网页登录** (`data/adapter/`, `data/nga/`, `data/discuz/`)
   - 支持添加任意数量自定义论坛站点，多站点 Cookie 独立持久化。
   - 站点登录支持**内置 WebView 网页登录一键同步 Cookie**（兼容二次验证与人工校验）、Discuz! X 账号密码登录及手动粘贴 Cookie。
2. **多源聚合时间线** (`ui/screens/TimelineScreen.kt`, `data/repository/TimelineAggregator.kt`)
   - 跨站点订阅多个板块并发拉取、自动去重并按最新回复排序。
   - 支持**关注关键词**（仅看匹配）与**屏蔽关键词**（隐藏匹配），以及实时搜索和已读/未读状态切换。
3. **本地「待续 / 稍后阅读」与收藏（无数量上限）** (`ui/screens/BookmarksScreen.kt`)
   - Room 本地存储，记录上次阅读页码与回复数。
   - 一键并发检查所有待续帖子的新回复数并展示 `+N 新回复` 徽标。
4. **账号登录、发帖与回复** (`ui/screens/SitesScreen.kt`, `ui/screens/ThreadDetailScreen.kt`, `ui/screens/ForumsScreen.kt`)
   - 支持 Discuz! X 账号密码登录，也支持导入浏览器 Cookie（便于开启了网页二次验证的站点）。
   - 支持板块内发布新主题、帖子内翻页阅读、直接回复与引用指定楼层回复。

## 构建与运行
由于本机尚未安装 JDK 与 Android SDK，请按以下任一方式编译：
1. **推荐**：使用 **Android Studio (Ladybug 2024.2+)** 直接打开目录 `/Users/home/.gemini/antigravity/scratch/OpenForumReader`，等待 Gradle Sync 完成后点击 Run 运行。
2. **命令行**：安装 JDK 17、Gradle 8.9 与 Android SDK (API 35) 后，在项目根目录执行：
   ```bash
   gradle testDebugUnitTest
   gradle assembleDebug
   ```
