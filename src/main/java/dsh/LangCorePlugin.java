// Copyright (c) 2026 XHUAND. All rights reserved.
// 见仓库根目录 LICENSE：允许整合包原样收录，禁止改动后分发与移除署名。
package dsh;

import java.util.Map;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

/**
 * coremod 入口。
 *
 * <p>为什么必须是 coremod，而不是普通 Mod？
 * <ul>
 *   <li>普通 Mod 只能在 Forge 初始化完成后拿到已经注册好的对象，
 *       而控制面板的文字是<b>写死在 class 常量池里的字面量</b>，没有 i18n 入口，</li>
 *   <li>要改这些字面量，必须在类<b>被加载的那一刻</b>拿到字节码 —— 这正是
 *       {@link IFMLLoadingPlugin} 提供的能力。</li>
 * </ul>
 *
 * <p>三个注解/字段的作用：
 * <ul>
 *   <li>{@code @MCVersion("1.12.2")}：声明适配版本，版本不符时 Forge 会直接拒绝加载，
 *       避免把 1.12.2 的字节码注入到别的版本里造成难以定位的崩溃。</li>
 *   <li>{@code @TransformerExclusions({"dsh."})}：<b>关键</b>。它告诉 Forge 不要对我们自己的类
 *       做「MCP 名 → SRG 名」的重映射。本 mod 通过反射用 SRG 名访问 Minecraft，
 *       如果 dsh 包也被重映射，反射里的字符串不会跟着变，就会全部失效。</li>
 *   <li>{@link #getASMTransformerClass()}：返回真正干活的 transformer。</li>
 * </ul>
 *
 * <p>本类不提供 ModContainer（{@code getModContainerClass()} 返回 null）：
 * 我们不需要物品/方块/配置，只需要类加载期的一次改写机会，
 * 因此也不会在模组列表里出现一个多余的条目。
 */
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.TransformerExclusions({ "dsh." })
public class LangCorePlugin implements IFMLLoadingPlugin {

    /**
     * 构建标识：每次发版改这里。
     * 启动日志里会打出来，方便玩家确认自己装的是哪一版（也是排查"装没装对"的最快方式）。
     */
    static final String BUILD = "NTM 控制面板汉化 v28 | build 2026-12-04 | by BILIBILI XHUAND";

    /** 只打一次横幅，避免某些环境重复调用 injectData 造成刷屏。 */
    private static boolean bannerPrinted;

    /**
     * 注册 transformer。返回值里的类名会被 Forge 实例化，
     * 必须实现 {@code net.minecraft.launchwrapper.IClassTransformer}。
     */
    @Override
    public String[] getASMTransformerClass() {
        return new String[] { "dsh.LangTransformer" };
    }

    /** 不需要 ModContainer：本 mod 不注册任何游戏内容。 */
    @Override
    public String getModContainerClass() {
        return null;
    }

    /** 不需要 setup 钩子。 */
    @Override
    public String getSetupClass() {
        return null;
    }

    /**
     * Forge 在启动早期调用一次，参数里是游戏目录等信息（本 mod 用不到）。
     *
     * <p>这里只做一件事：打一行横幅 + 词条数。
     * 词条数取自 {@link Tr#size()}，它会触发 Tr 的静态初始化，
     * 因此这一行同时也证明了「词典确实被加载了」。
     */
    @Override
    public void injectData(Map<String, Object> data) {
        if (!bannerPrinted) {
            bannerPrinted = true;
            System.out.println("[DSH-Lang] " + BUILD);
            System.out.println("[DSH-Lang] 词条 " + Tr.size() + " 组，来源: dsh.Tr");
            System.out.println("[DSH-Lang] 水印签名 sig=" + Watermark.sig());
        }
    }

    /** 不使用 AccessTransformer。 */
    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
