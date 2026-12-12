# NTM 控制面板汉化（NTM Control Panel Chinese Localization）

给 **HBM's Nuclear Tech - Community Edition（NTM-CE）** 及其附加包 **Leafia / NTM-IT** 的
**自定义控制面板** 做的完整汉化。

以 Forge **coremod** 形式实现：**不修改任何游戏文件**，删掉附属包即完全还原。

---

## 特性

- ✅ 控制面板全界面汉化：控件类型、按钮、节点标题、端口、事件名、枚举、查询字段
- ✅ 覆盖 **39 个可控制方块类**（CE 10 + Leafia 29），RBMK 34 种部件、炮塔 21 种、门 5 种、DFC / PWR / LFTR / ZIRNOX 全套
- ✅ 词典 **470 组**（940 个字符串常量），逐版积累
- ✅ **类文件零改动**：只在绘制层（`FontRenderer`）翻译，注册键 / NBT / 枚举常量名全部保持原样，存档安全
- ✅ 自带资源包 `zh_cn.lang`（728 键），覆盖走 i18n 的方块 / 物品 / 描述
- ✅ 启动日志会打印版本与词条数，装没装上一眼可见

---

## 兼容性

| 项目 | 版本 |
| --- | --- |
| Minecraft | 1.12.2 |
| Forge | 14.23.5.2859 |
| NTM-CE | 2.6.1.0 |
| Leafia Addon | CE_Addon（nuke-fix / 常规版均可） |

---

## 安装

1. 把 `NTM面板汉化_附属包.jar` 放进 `.minecraft/mods/`
2. 把 `NTM_CE_自定义控制面板_汉化资源包.zip` 放进 `.minecraft/resourcepacks/`，游戏内启用
3. 启动游戏，日志里出现下面这行就说明生效：

```
[DSH-Lang] NTM 控制面板汉化 v28 | build 2026-12-04 | by BILIBILI XHUAND
```

**卸载**：删掉附属包，回到全英文，其它文件不用动。

---

## 构建

需要 JDK 8+（推荐 JDK 8 或 21）。

```powershell
# 默认路径按 PCL2 的目录结构，按需修改 build.ps1 顶部的变量
.\build.ps1
```

产物：`build/NTM面板汉化_附属包.jar`

手动编译等价于：

```bash
javac --release 8 -encoding UTF-8 \
  -cp "launchwrapper-1.12.jar;forge-1.12.2-14.23.5.2859.jar;asm-debug-all-5.2.jar" \
  -d build/classes src/main/java/dsh/*.java

jar cfm build/NTM面板汉化_附属包.jar src/main/resources/META-INF/MANIFEST.MF -C build/classes .
```

---

## 原理

```
Minecraft 启动
  └─ Forge 读取 MANIFEST 的 FMLCorePlugin: dsh.LangCorePlugin
      └─ LangTransformer 挂进类加载链
          ├─ 命中 FontRenderer → ASM 改写 drawString 系列方法，把 String 参数交给 Tr.tr()
          │     └─ Tr.tr() 查词典：整串命中 / 前缀匹配 / 递归后缀 / 保留前导空格
          └─ 命中 GuiControlEdit → 在 drawScreen 末尾注入水印绘制
```

**为什么不用资源包？**
控制面板的 GUI 里 **0 处** `I18n` / `StatCollector` 调用，文字全是写死在 class 常量池里的字面量，
资源包没有任何入口能改。

**为什么不在常量池里改？**
早期版本（v1–v9）确实这么做过，结果 71 条"显示文本"同时是注册键，改了之后菜单项点不动。
从 v11 起改成 **只改绘制层**：类文件 0 字节改动，注册键、NBT、枚举名全部安全。

---

## 目录结构

```
src/main/java/dsh/
  LangCorePlugin.java     coremod 入口（IFMLLoadingPlugin）
  LangTransformer.java    IClassTransformer：FontRenderer / GuiControlEdit 两处注入
  Tr.java                 词典与翻译规则（470 组）
  Watermark.java          面板角落水印（文本以 XOR 存储，运行时还原）
  Patch.java              常量池重写工具（历史方案，保留作参考）
  LangTable.java          按类的词表入口（历史方案，当前为空）
src/main/resources/META-INF/MANIFEST.MF
resourcepack/             资源包源文件（pack.mcmeta + assets/*/lang/zh_cn.lang）
tools/                    分析脚本（常量池扫描、可控制方块与事件表生成）
docs/                     汉化说明、完整修改记录、方块与事件表
```

---

## 已知限制

- **不翻译**同时作为注册键 / NBT 键 / 枚举常量名的字符串（改了会断存档、断连线）
- `SubElementPlacement` 里的「安全」「连接」按钮在原版 CE 2.6.1.0 中**本就没有点击分支**，不是汉化导致的
- 查询字段由方块在运行期提供，冷门机器可能还有未收录的词条，可自行在 `Tr.java` 里加一行 `put("原名", "中文")`

---

## 授权与转载

**版权所有 (c) 2026 XHUAND，保留所有权利。** 详见 [LICENSE](LICENSE)。

| 场景 | 是否允许 |
| --- | --- |
| 整合包直接收录**原文件**（不改动） | ✅ 允许，保留署名即可 |
| 个人使用、阅读源码、提交 PR | ✅ 允许 |
| 修改后对外分发（"修复版""加强版""整合版"） | ❌ 需书面授权 |
| 把翻译文本 / 词典用于其他项目 | ❌ 需书面授权 |
| 商业使用（付费下载、付费整合包、广告变现） | ❌ 需书面授权 |
| 移除、遮挡、替换作者署名 / 水印 / 启动横幅 | ❌ 明确禁止 |

需要授权请开 Issue 说明用途。

> 说明：本项目从未以 MIT 或其他宽松协议发布过任何版本，上述条款自首个公开
> 版本起适用。水印与启动横幅中的 `BY BILIBILI XHUAND` 是作者标识，
> 也是判断"是否为官方构建"的依据之一。
