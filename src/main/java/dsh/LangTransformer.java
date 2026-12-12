// Copyright (c) 2026 XHUAND. All rights reserved.
// 见仓库根目录 LICENSE：允许整合包原样收录，禁止改动后分发与移除署名。
package dsh;

import java.util.Map;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 类加载期的字节码改写器。
 *
 * <p>只做两件事，互不影响：
 * <ol>
 *   <li><b>FontRenderer</b>：给 3 个 drawString 重载的开头插入
 *       {@code s = Tr.tr(s)}，实现「画的时候翻译」；</li>
 *   <li><b>GuiControlEdit</b>：在面板的 drawScreen 每个 return 前插入
 *       {@code Watermark.inject(this)}，画出角落水印。</li>
 * </ol>
 *
 * <p>为什么改 FontRenderer 就够了？
 * 所有可见文字最终都会经过 {@code drawString(String, ...)} 系列方法，
 * 在这里统一拦截，等价于「给整个游戏换了一套字体渲染管线」，
 * 而不需要逐个 GUI 类去改常量池 —— 也就不会碰到注册键、NBT 键、枚举常量名。
 *
 * <p>为什么用 {@code COMPUTE_MAXS} 而不是 {@code COMPUTE_FRAMES}？
 * 计算栈帧需要解析类型继承关系，而运行时 Minecraft 的类名是混淆过的，
 * 在没有完整类路径的情况下极易抛出 {@code TypeNotPresentException}；
 * 我们注入的指令不改变控制流、不产生新的跳转目标，原有 StackMapTable 仍然有效，
 * 所以只需要重算 max_stack。
 */
public class LangTransformer implements IClassTransformer {

    /** 目标类：Minecraft 的字体渲染器（在 transformedName 里是 MCP 名）。 */
    private static final String FONT = "net.minecraft.client.gui.FontRenderer";

    /** 目标类：NTM-CE 的控制面板编辑界面（模组类，名字不会被重映射）。 */
    private static final String PANEL_GUI = "com.hbm.inventory.control_panel.GuiControlEdit";

    /**
     * Forge 对每个类调用一次。
     *
     * @param name          类的内部名（可能是混淆名，如 {@code bib}）
     * @param transformedName 反混淆后的名字（MCP 名，如 {@code net.minecraft.client.gui.FontRenderer}）
     * @param basicClass    原始字节码；返回 null 表示"不处理"
     */
    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null) {
            return null;
        }

        // ---- 1) 控制面板 GUI：注入水印 ----
        if (PANEL_GUI.equals(transformedName) || PANEL_GUI.equals(name)) {
            try {
                byte[] out = patchPanelGui(basicClass);
                System.out.println("[DSH-Lang] 已注入面板水印");
                return out;
            } catch (Throwable t) {
                // 注入失败不能让游戏起不来：退回原始字节码，最多是没有水印
                System.out.println("[DSH-Lang] 水印注入失败(忽略): " + t);
                return basicClass;
            }
        }

        // ---- 2) 字体渲染：注入翻译 ----
        if (FONT.equals(transformedName) || FONT.equals(name)) {
            try {
                byte[] out = patchFont(basicClass);
                System.out.println("[DSH-Lang] 已挂载绘制层翻译 (FontRenderer)");
                return out;
            } catch (Throwable t) {
                System.out.println("[DSH-Lang] 绘制层补丁失败: " + t);
                return basicClass;
            }
        }

        // ---- 3) 兜底：按类查词表（历史方案，当前 LangTable 为空） ----
        Map<String, String> table = LangTable.TABLE.get(transformedName);
        if (table == null) {
            table = LangTable.TABLE.get(name);
        }
        if (table == null) {
            return basicClass;
        }
        byte[] out = Patch.apply(basicClass, table);
        if (out != basicClass) {
            System.out.println("[DSH-Lang] 已汉化 " + (transformedName != null ? transformedName : name)
                    + " (" + table.size() + " 个词条)");
        }
        return out;
    }

    /**
     * 往 {@code GuiControlEdit#func_73863_a(int,int,float)}（即 drawScreen）的
     * 每个 {@code RETURN} 之前插入一句 {@code Watermark.inject(this)}。
     *
     * <p>细节：
     * <ul>
     *   <li>用描述符 {@code (IIF)V} 定位，而不是只靠方法名 —— 方法名在不同映射下
     *       可能是 {@code drawScreen} 或 {@code func_73863_a}；</li>
     *   <li>插在每个 return 前而不是方法开头：GUI 的后续绘制会覆盖先画的内容，
     *       画在最上层才不会被面板背景遮住；</li>
     *   <li>{@code ALOAD 0} 把 {@code this} 作为参数传给 inject，
     *       这样 Watermark 不必依赖任何编译期类型。</li>
     * </ul>
     */
    private static byte[] patchPanelGui(byte[] bytes) {
        ClassReader cr = new ClassReader(bytes);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        ClassVisitor cv = new ClassVisitor(Opcodes.ASM5, cw) {
            @Override
            public MethodVisitor visitMethod(int access, String mname, String desc, String sig, String[] ex) {
                MethodVisitor mv = super.visitMethod(access, mname, desc, sig, ex);
                boolean target = "(IIF)V".equals(desc)
                        && ("func_73863_a".equals(mname) || "drawScreen".equals(mname));
                if (!target) {
                    return mv;
                }
                return new MethodVisitor(Opcodes.ASM5, mv) {
                    @Override
                    public void visitInsn(int opcode) {
                        if (opcode == Opcodes.RETURN) {
                            super.visitVarInsn(Opcodes.ALOAD, 0);                       // this
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "dsh/Watermark", "inject",
                                    "(Ljava/lang/Object;)V", false);                    // Watermark.inject(this)
                        }
                        super.visitInsn(opcode);
                    }
                };
            }
        };
        cr.accept(cv, 0);
        return cw.toByteArray();
    }

    /**
     * 给 FontRenderer 的三个入口方法插入翻译：
     * <pre>
     *   drawString(String, float, float, int, boolean)   (Ljava/lang/String;FFIZ)I
     *   drawString(String, int,   int,   int)            (Ljava/lang/String;III)I
     *   getStringWidth(String)                           (Ljava/lang/String;)I
     * </pre>
     *
     * <p>{@code getStringWidth} 也要处理，否则中文变长后，右对齐/居中会算错位置。
     *
     * <p>注入位置是 {@code visitCode()} 之后、原方法体之前：
     * 此时局部变量表已经就绪，第 1 个局部变量（slot 1）就是 {@code String} 参数
     * （slot 0 是 this）。
     */
    private static byte[] patchFont(byte[] bytes) {
        ClassReader cr = new ClassReader(bytes);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        ClassVisitor cv = new ClassVisitor(Opcodes.ASM5, cw) {
            @Override
            public MethodVisitor visitMethod(int access, String mname, String desc, String sig, String[] ex) {
                MethodVisitor mv = super.visitMethod(access, mname, desc, sig, ex);
                final boolean target = "(Ljava/lang/String;FFIZ)I".equals(desc)
                        || "(Ljava/lang/String;III)I".equals(desc)
                        || "(Ljava/lang/String;)I".equals(desc);
                if (!target) {
                    return mv;
                }
                return new MethodVisitor(Opcodes.ASM5, mv) {
                    @Override
                    public void visitCode() {
                        super.visitCode();
                        super.visitVarInsn(Opcodes.ALOAD, 1);                        // s
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "dsh/Tr", "tr",
                                "(Ljava/lang/String;)Ljava/lang/String;", false);    // Tr.tr(s)
                        super.visitVarInsn(Opcodes.ASTORE, 1);                       // s = ...
                    }
                };
            }
        };
        cr.accept(cv, 0);
        return cw.toByteArray();
    }
}
