// Copyright (c) 2026 XHUAND. All rights reserved.
// 见仓库根目录 LICENSE：允许整合包原样收录，禁止改动后分发与移除署名。
package dsh;

import java.util.HashMap;
import java.util.Map;

/**
 * 按类名索引的词表（"常量池改写"方案的数据源）。
 *
 * <p><b>当前是空的，这是有意为之。</b>
 *
 * <p>v1–v9 时期这里装着 72 个类、224 条词条，加载时直接把 class 里的显示字面量改掉。
 * 后来发现其中 71 条同时是注册键（控件类型名、事件名、端口名），
 * 改了以后旧存档里的面板控件会变成"未知控件"、接线也读不回来。
 *
 * <p>v11 起改为绘制层翻译（{@link LangTransformer#patchFont} + {@link Tr}），
 * 类文件 0 字节改动，本表因此留空。
 *
 * <p>保留这个类的原因：
 * <ul>
 *   <li>二进制兼容 —— 老的 transformer 引用仍然存在；</li>
 *   <li>如果将来确实需要在常量池层做点什么（例如某段文本根本不经过 drawString），
 *       可以直接往这里塞数据，transformer 的兜底分支会自动接管。</li>
 * </ul>
 */
public final class LangTable {

    /** 类名 → (原文 → 译文)。键可以是混淆名，也可以是 MCP 名。 */
    public static final Map<String, Map<String, String>> TABLE =
            new HashMap<String, Map<String, String>>();

    private LangTable() {
    }
}
