// Copyright (c) 2026 XHUAND. All rights reserved.
// 见仓库根目录 LICENSE：允许整合包原样收录，禁止改动后分发与移除署名。
package dsh;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 常量池（Constant Pool）字面量重写器 —— <b>历史方案，当前不参与翻译</b>。
 *
 * <p>v1–v9 用它直接在 class 里替换显示文本；v9 发现 71 条"显示文本"同时是
 * 注册键 / NBT 键，替换后导致菜单项点不动，于是 v11 起改用绘制层方案
 * （{@link LangTransformer#patchFont}），本类保留仅作参考与工具用途。
 *
 * <p>如果将来要重新启用，请先读懂这段：class 文件结构是
 * <pre>
 *   magic(4) minor(2) major(2) cp_count(2) [cp entries...] access(2) this(2) super(2) ...
 * </pre>
 * 每个常量池表的 tag 决定它占多少字节：
 * <pre>
 *   1  Utf8              u2 长度 + 字节串
 *   3  Integer           4
 *   4  Float             4
 *   5  Long              8（占两个槽位！）
 *   6  Double            8（占两个槽位！）
 *   7  Class             u2 name_index
 *   8  String            u2 string_index
 *   9  Fieldref          4
 *  10  Methodref         4
 *  11  InterfaceMethodref 4
 *  12  NameAndType       u2 name_index + u2 descriptor_index
 *  15  MethodHandle      3
 *  16  MethodType        u2
 *  17  Dynamic           4
 *  18  InvokeDynamic     4
 *  19  Module            u2
 *  20  Package           u2
 * </pre>
 */
public final class Patch {

    /** 一个 CONSTANT_Utf8 条目在字节数组中的位置信息。 */
    private static final class Utf8 {
        int index;      // 常量池下标（从 1 开始）
        int start;      // tag 字节的偏移
        int lenOff;     // u2 长度字段的偏移
        int dataOff;    // 实际字节串的偏移
        int len;
    }

    /**
     * 对外入口：任何异常都吞掉并原样返回，保证不会因为一个类改坏而崩游戏。
     */
    public static byte[] apply(byte[] b, Map<String, String> map) {
        try {
            return apply0(b, map);
        } catch (Throwable t) {
            System.out.println("[DSH-Lang] patch error: " + t);
            return b;
        }
    }

    // ---- 无符号读取小工具（Java 没有 unsigned，只能自己拼） ----
    private static int u1(byte[] b, int o) { return b[o] & 0xFF; }
    private static int u2(byte[] b, int o) { return ((b[o] & 0xFF) << 8) | (b[o + 1] & 0xFF); }
    private static int u4(byte[] b, int o) { return ((b[o] & 0xFF) << 24) | ((b[o + 1] & 0xFF) << 16) | ((b[o + 2] & 0xFF) << 8) | (b[o + 3] & 0xFF); }

    private static byte[] apply0(byte[] b, Map<String, String> map) throws IOException {
        // 不是 class 文件就别碰
        if (u4(b, 0) != 0xCAFEBABE) return b;
        int cpCount = u2(b, 8);
        int p = 10;
        List<Utf8> strings = new ArrayList<Utf8>();
        Set<Integer> nameIdx = new HashSet<Integer>();
        int[] entryStart = new int[cpCount];

        // ---- 第一遍：只遍历，记录每个 Utf8 的位置，以及哪些 Utf8 被当作"名字"引用 ----
        for (int i = 1; i < cpCount; i++) {
            entryStart[i] = p;
            int tag = u1(b, p);
            p++;
            switch (tag) {
                case 1: {
                    Utf8 s = new Utf8();
                    s.index = i;
                    s.start = entryStart[i];
                    s.lenOff = p;
                    s.len = u2(b, p);
                    s.dataOff = p + 2;
                    strings.add(s);
                    p += 2 + s.len;
                    break;
                }
                case 7: case 8: case 16: case 19: case 20: {
                    // Class / String / MethodType / Module / Package：都只跟一个 Utf8
                    if (tag == 7) nameIdx.add(u2(b, p));   // Class 的名字不能被翻译
                    p += 2;
                    break;
                }
                case 15: p += 3; break;                    // MethodHandle
                case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18:
                    if (tag == 12) {
                        // NameAndType 的 name 和 descriptor 都是"名字"，不能翻译
                        nameIdx.add(u2(b, p));
                        nameIdx.add(u2(b, p + 2));
                    }
                    p += 4;
                    break;
                case 5: case 6: p += 8; i++; break;        // Long/Double 占两个槽位
                default:
                    return b;                              // 未知 tag：保守起见整体放弃
            }
        }
        int cpEnd = p;

        // ---- 第二遍：决定要替换哪些 Utf8 ----
        Map<Integer, byte[]> repl = new HashMap<Integer, byte[]>();
        for (Utf8 s : strings) {
            if (nameIdx.contains(s.index)) continue;      // 字段名/方法名/类名：绝不修改
            String text = new String(b, s.dataOff, s.len, "UTF-8");
            String zh = map.get(text);
            if (zh == null) continue;
            byte[] raw = zh.getBytes("UTF-8");
            if (raw.length > 65535) continue;             // Utf8 长度是 u2
            repl.put(s.index, raw);
        }
        if (repl.isEmpty()) return b;

        // ---- 第三遍：重建常量池（长度变了，后面所有偏移都要顺延） ----
        ByteArrayOutputStream out = new ByteArrayOutputStream(b.length + 512);
        out.write(b, 0, 8);                               // magic + 版本
        out.write(b, 8, 2);                               // cp_count 原样保留
        int cursor = 10;
        for (int i = 1; i < cpCount; i++) {
            int st = entryStart[i];
            int en;
            if (i + 1 < cpCount) {
                en = entryStart[i + 1];
            } else {
                en = cpEnd;
            }
            byte[] newRaw = repl.get(i);
            if (newRaw != null) {
                out.write(b, st, 1);                      // tag = 1
                out.write((newRaw.length >>> 8) & 0xFF);   // 新长度（大端）
                out.write(newRaw.length & 0xFF);
                out.write(newRaw, 0, newRaw.length);
            } else {
                out.write(b, st, en - st);                // 其它条目原样拷贝
            }
            cursor = en;
        }
        out.write(b, cpEnd, b.length - cpEnd);            // 常量池之后的内容整体搬运
        return out.toByteArray();
    }
}
