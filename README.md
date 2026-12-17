# Advanced XRay (Fabric) 26.4.0.8 — Minecraft 26.4 迁移版

[English version](README.en.md)

基于 [AdvancedXRay/xray-fabric](https://github.com/AdvancedXRay/xray-fabric)（作者 ErrorMikey）的修改版，面向 Minecraft 26.4 / Java 25 / Fabric，纯客户端方块线框透视（无深度测试线框，非改材质）。

> 许可证说明：上游仓库 `LICENSE` 为 GNU GPL v3.0，本仓库按 GPL-3.0 发布并附完整 `LICENSE`。原 jar 内 `fabric.mod.json` 曾写 `MIT`，与上游仓库许可证不一致；本仓库的 `fabric.mod.json` 已改回 `GPL-3.0`。原始版权归 ErrorMikey / AdvancedXRay 团队；Ghostar 为本仓库共同作者（26.3.0.5 HUD 计数、26.3.0.6 修复、26.3.0.7 当前 Y），修改见下方「改动」。

## 改动

### 26.4.0.8（Minecraft 26.4 迁移）

- 更新至 Minecraft 26.4、Fabric Loader 0.20.1、Fabric API 0.169.4+26.4、Java 25。
- 迁移 Fabric Loom 1.19.7 / Gradle 9.8.0，更新 GUI 提取、HUD 注册、RenderPipeline、流体与数学 API。
- 补齐 GUI 背景与图标资源，保留原有 HUD 计数、当前 Y、区块扫描与无深度测试线框功能。
- 增加 GitHub Actions 构建与 JAR artifact 上传；Release 由维护者手动发布。

### 26.3.0.7（相对 26.3.0.6）

- **当前 Y 轴格数**（`HudOverlay`）：在标题下方、计数列表上方多一行「当前 Y: N」，显示玩家脚下方块的 Y 坐标（跟计数一起每 500ms 刷新），挖矿时一眼就知道自己在哪个高度。
- 版本号 → `26.3.0.7`。

### 26.3.0.6（相对 26.3.0.5）

- **修复默认按键**（`XRay`）：原写死键码 `92`/`103` 是旧 GLFW 编号，在 26.3 的 SDL 输入下对应小键盘键，`\`/`G` 按了没反应。已改用官方常量 `InputConstants.KEY_BACKSLASH`（49）/`KEY_G`（10），已在游戏里改过绑定的不受影响。
- **扫描性能**（`ChunkScanTask`）：每区块只读一次开关与目标列表（快照副本，顺带避免后台扫描时主线程改列表的并发风险），全区块复用一个可变坐标对象，不再每格新建坐标。
- **实时更新修残留**（`ScanController.onBlockChange`）：方块从一种目标变成另一种时，旧颜色线框会被清掉，不再新旧双色叠加；同一次变化只刷新一次渲染。
- **保存防丢**（`ScanStore.save`）：写文件前先建好配置目录。
- **菜单小修**（`ScanManageScreen`）：「看向的方块」改用精确眼睛位置射线；编辑标签条目（`xray:block_tag`，界面暂不支持）时改为聊天提示，不再闪退；关菜单按键改用官方 `KeyMapping.matches`。
- `fabric.mod.json` 图标改回 jar 内实际存在的 `logo-small.jpg`（原 `icon.png` 缺失）；版本号 → `26.3.0.6`。
- 已验证：0.6 jar 与 0.5 逐文件比对，仅上述 5 个类（11 个 class 文件）+ 版本/图标 + 3 个语言文件不同，其余逐字节一致。**仍未在真机游戏内实测**（按键与计数请按 `docs/验证清单-26.3.0.5.md` 验，0.6 默认键应直接可用）。

### 26.3.0.5（相对 26.3.0.4）

- **左上角扫描计数**（`HudOverlay`）：透视开启时，在「透视已激活」下方按启用条目逐行显示色块 + 名称 + 扫描到的方块数，没扫到显示 `0`（变灰）；岩浆单独一行（开启显示岩浆时），末尾总计；计数每 500ms 刷新，列表过长自动折叠。计数按方块本身逐条重测，同色条目（如钻石矿/深层钻石矿）分开计数。
- **修复实时岩浆颜色**（`ScanController.onBlockChange`）：原常量 `16711680`（`0x00FF0000`，alpha=0）改为与全量扫描一致的 `-65536`（`0xFFFF0000`）。
- 新增语言键 `xray.hud.total`、`xray.hud.more`（en/zh/fr）；版本号 `26.3.0.4` → `26.3.0.5`。
- 其余逻辑未动。已验证：26.3.0.5 jar 与 26.3.0.4 逐文件比对，仅上述两类 + 版本号 + 语言文件不同，其余条目逐字节一致。**尚未在真机游戏内实测**，验证清单见 `docs/验证清单-26.3.0.5.md`。

## 源码来源（请先读）

本仓库的 Java 源码由 `advanced-xray-fabric-26.3.0.4.jar` 经 Vineflower 反编译得到，再叠加上述修改，并非上游仓库的原始工程快照。反编译代码可读但可能与上游原始源码在命名/格式上有差异；如需上游原始工程，请以上游仓库为准。

## 构建

当前使用标准 Fabric Loom 工程构建：JDK 25、Gradle 9.8.0、Loom 1.19.7、Loader 0.20.1、Fabric API 0.169.4+26.4。GUI 资源已补回到 `src/client/resources/assets/xray/`。

本地构建（需已安装 Gradle 9.8.0）：

```bash
gradle --no-daemon clean build
```

产物位于 `build/libs/`。GitHub Actions 会自动执行构建并上传 JAR artifact；本仓库不会自动创建 Release。

## 使用

把 `advanced-xray-fabric-26.4.0.8.jar` 放进 mods 文件夹（删掉旧版，不要两个一起留），`config/xray/` 配置可保留。默认按键为 `\` 开关透视、`G` 开菜单（0.6 已按 26.3 SDL 键码修正；若仍没反应，去按键设置重绑）。

## 目录

- `src/client/java/pro/mikey/xray/` — Java 源码（26 个文件）
- `src/client/resources/` — `fabric.mod.json`、mixin 配置、access widener、语言文件
- `docs/` — 读懂笔记与游戏内验证清单
