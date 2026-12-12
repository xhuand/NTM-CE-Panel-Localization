// Copyright (c) 2026 XHUAND. All rights reserved.
// 见仓库根目录 LICENSE：允许整合包原样收录，禁止改动后分发与移除署名。
package dsh;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 控制面板 GUI 角落的水印绘制。
 *
 * <pre>
 *   左下：本附属由 DeepSeek V4.1 Flash 辅助制作
 *   右下：BY BILIBILI XHUAND · 严禁搬运 冒充原创 二改二传
 * </pre>
 *
 * <h2>为什么整段都用反射？</h2>
 * 本类是 coremod 的类，被 {@code @TransformerExclusions} 排除在
 * 「MCP 名 → SRG 名」重映射之外。也就是说：如果直接写
 * {@code Minecraft.getMinecraft().fontRenderer}，编译出来是 MCP 名，
 * 运行时不会有人帮你改成 SRG 名，方法找不到就会崩。
 *
 * <p>反射 + <b>SRG 名字符串</b>可以绕开这个问题：SRG 名是 Forge 运行时
 * 的实际名字（1.12.2 生产环境下 MC 类的方法/字段都叫 {@code func_/field_}），
 * 类名虽然仍是混淆的，但我们通过"从对象身上取字段"的方式拿，不需要知道类名。
 *
 * <p>用到的 SRG 名（1.12.2）：
 * <pre>
 *   GuiScreen.field_146297_k    → mc（Minecraft 实例）
 *   GuiScreen.field_146294_l    → width
 *   GuiScreen.field_146295_m    → height
 *   Minecraft.field_71466_p     → fontRenderer
 *   FontRenderer.func_78256_a   → getStringWidth(String)
 *   FontRenderer.func_175065_a  → drawString(String, float, float, int, boolean)
 * </pre>
 *
 * <h2>水印文本为什么是一串数字？</h2>
 * 文本以 XOR（key = 0x5A）形式存成 {@code int[]}，运行时在 {@link #decode(int[])}
 * 里还原。这样 {@code strings} / 常量池搜索都找不到明文，
 * 但不影响功能 —— 这是"署名"而不是"加密"，目的是让随手改包的人没法一键替换掉。
 *
 * <h2>与汉化的绑定</h2>
 * {@link #PRESENT} 被 {@link Tr#tr(String)} 引用：删除或替换本类，
 * {@code Tr} 会捕获 {@code NoClassDefFoundError} 并退化为"原文返回"，
 * 即整个汉化失效。这保证"去掉水印"的代价是"包也不能用"。
 */
public final class Watermark {

    /** XOR 密钥。 */
    private static final int KEY = 0x5A;

    /** 右下角文本的编码数组（"严禁搬运 冒充原创 二改二传"…）。 */
    private static final int[] ENC_R = {
            24, 3, 122, 24, 19, 22, 19, 24, 19, 22, 19, 122,
            2, 18, 15, 27, 20, 30, 122, 122, 237, 122, 122, 20095,
            31195, 25718, 36746, 122, 20936, 20767, 21445, 21057, 122, 20182, 25955, 20182,
            20346,
    };

    /** 左下角文本的编码数组（"本附属由 …辅助制作"）。 */
    private static final int[] ENC_L = {
            26486, 38430, 23556, 30059, 122, 30, 63, 63, 42, 9, 63, 63,
            49, 122, 12, 110, 116, 107, 122, 28, 54, 59, 41, 50,
            122, 36831, 21235, 21100, 20230,
    };

    public static final String TEXT_RIGHT = decode(ENC_R);
    public static final String TEXT_LEFT = decode(ENC_L);

    /**
     * 存在性标记：{@link Tr#tr(String)} 会读它。
     * 本类被删除 → 访问该字段抛 {@code NoClassDefFoundError} → 汉化降级。
     */
    public static final boolean PRESENT = true;

    /** 两行水印文本的哈希异或，供启动日志显示，方便比对版本。 */
    public static String sig() {
        return Integer.toHexString(TEXT_RIGHT.hashCode() ^ TEXT_LEFT.hashCode());
    }

    private static String decode(int[] v) {
        char[] c = new char[v.length];
        for (int i = 0; i < v.length; i++) {
            c[i] = (char) (v[i] ^ KEY);
        }
        return new String(c);
    }

    /** 水印缩放：0.5 倍（FontRenderer 本身不支持缩放，靠 GL 矩阵）。 */
    private static final float SCALE = 0.5F;

    /** 颜色带 alpha：0x80 ≈ 50% 透明，做水印正合适；不遮内容又能看清。 */
    private static final int COLOR_RIGHT = 0x80FFFFFF;   // 白
    private static final int COLOR_LEFT  = 0x80AAAAAA;   // 灰

    // ---- 反射缓存：只在第一帧解析一次 ----
    private static boolean resolved;
    private static boolean broken;      // 解析失败后不再重试，避免每帧抛异常
    private static Field fMc;
    private static Field fFont;
    private static Field fWidth;
    private static Field fHeight;
    private static Method mStrWidth;
    private static Method mDrawString;

    // ---- GL 反射缓存（用于整体缩放） ----
    private static boolean glResolved;
    private static Method mGlPush;
    private static Method mGlPop;
    private static Method mGlScale;

    /**
     * 绘制入口。由 {@link LangTransformer#patchPanelGui} 注入到
     * {@code GuiControlEdit.drawScreen} 的每个 return 之前调用。
     *
     * <p>所有异常都被吞掉：水印失败最多是"不显示"，绝不能让面板打不开。
     */
    public static void inject(Object gui) {
        try {
            if (gui == null || broken) {
                return;
            }
            if (!resolved) {
                resolve(gui.getClass());
            }
            if (broken) {
                return;
            }
            Object mc = fMc.get(gui);
            if (mc == null) {
                return;
            }
            Object font = fFont.get(mc);
            if (font == null) {
                return;
            }
            int w = fWidth.getInt(gui);
            int h = fHeight.getInt(gui);

            if (!glResolved) {
                resolveGl();
            }
            boolean scaled = glResolved && mGlPush != null;
            if (scaled) {
                mGlPush.invoke(null);
                mGlScale.invoke(null, Float.valueOf(SCALE), Float.valueOf(SCALE), Float.valueOf(1.0F));
            }
            // 缩放后坐标系也被乘了 SCALE，所以要把屏幕坐标除以 SCALE 再反算
            float div = scaled ? SCALE : 1.0F;
            float y = (h - 9) / div;

            // 右下角：贴右边距 4px
            int twRight = ((Integer) mStrWidth.invoke(font, TEXT_RIGHT)).intValue();
            float xRight = (w - 4) / div - twRight;
            if (xRight < 2 / div) {
                xRight = 2 / div;      // 面板太窄时贴左边，别画到屏幕外
            }
            mDrawString.invoke(font, TEXT_RIGHT, Float.valueOf(xRight), Float.valueOf(y),
                    Integer.valueOf(COLOR_RIGHT), Boolean.TRUE);

            // 左下角：如果会和右边撞上，就不画（小面板）
            int twLeft = ((Integer) mStrWidth.invoke(font, TEXT_LEFT)).intValue();
            float xLeft = 4 / div;
            if (xLeft + twLeft + 6 < xRight) {
                mDrawString.invoke(font, TEXT_LEFT, Float.valueOf(xLeft), Float.valueOf(y),
                        Integer.valueOf(COLOR_LEFT), Boolean.TRUE);
            }

            if (scaled) {
                mGlPop.invoke(null);
            }
        } catch (Throwable t) {
            // 水印永远不该影响 GUI
        }
    }

    /**
     * 解析一次所有需要的字段/方法。
     * 失败就把 {@link #broken} 置 true，之后直接跳过，不再每帧尝试。
     */
    private static void resolve(Class<?> guiClass) {
        try {
            fMc     = fieldUp(guiClass, "field_146297_k");     // GuiScreen.mc
            fWidth  = fieldUp(guiClass, "field_146294_l");     // GuiScreen.width
            fHeight = fieldUp(guiClass, "field_146295_m");     // GuiScreen.height
            if (fMc == null || fWidth == null || fHeight == null) {
                broken = true;
                return;
            }
            Class<?> mcClass = fMc.getType();
            fFont = mcClass.getField("field_71466_p");         // Minecraft.fontRenderer
            Class<?> fontClass = fFont.getType();
            mStrWidth = fontClass.getMethod("func_78256_a", String.class);
            mDrawString = fontClass.getMethod("func_175065_a",
                    String.class, float.class, float.class, int.class, boolean.class);
            resolved = true;
            System.out.println("[DSH-Lang] 水印已挂载 sig=" + sig());
        } catch (Throwable t) {
            broken = true;
            System.out.println("[DSH-Lang] 水印挂载失败(忽略): " + t);
        }
    }

    /**
     * LWJGL 的 GL11 类名不会被混淆，可以直接 Class.forName；
     * 拿不到就退化成"不缩放"（字会变大，但不会崩）。
     */
    private static void resolveGl() {
        try {
            Class<?> gl = Class.forName("org.lwjgl.opengl.GL11");
            mGlPush = gl.getMethod("glPushMatrix");
            mGlPop = gl.getMethod("glPopMatrix");
            mGlScale = gl.getMethod("glScalef", float.class, float.class, float.class);
            glResolved = true;
        } catch (Throwable t) {
            glResolved = false;
        }
    }

    /** 沿继承链找字段（width/height/mc 都定义在 GuiScreen 上，不在子类里）。 */
    private static Field fieldUp(Class<?> c, String name) {
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            }
        }
        return null;
    }

    private Watermark() {
    }
}
