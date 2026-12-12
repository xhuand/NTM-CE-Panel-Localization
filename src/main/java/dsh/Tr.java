// Copyright (c) 2026 XHUAND. All rights reserved.
// 见仓库根目录 LICENSE：允许整合包原样收录，禁止改动后分发与移除署名。
package dsh;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 绘制层词典：把「画面上的英文」翻译成中文。
 *
 * <h2>为什么是"词典"而不是 lang 文件</h2>
 * 控制面板的文字没有走 Minecraft 的 i18n 系统（全项目 0 处 {@code I18n} /
 * {@code StatCollector} 调用），资源包覆盖不到；而直接改 class 里的字面量
 * 又会连带改掉注册键（v9 的教训）。所以改成"画的时候查表"：
 * {@link LangTransformer} 在 {@code FontRenderer.drawString} 入口调用本类，
 * 类文件的字节码保持原样。
 *
 * <h2>三条匹配规则（按优先级）</h2>
 * <ol>
 *   <li><b>整串命中</b>：{@code MAP.get(s)} 直接返回值。事件名、枚举显示名走这条。</li>
 *   <li><b>前导空格保留</b>：像 {@code "    POWER            (RS)"} 这种靠空格对齐的表盘标签，
 *       先剥掉前导空格，翻译剩下的部分，再把空格拼回去。</li>
 *   <li><b>前缀匹配</b>：形如 {@code "Label: value"} / {@code "Label value"} 的配置项，
 *       取最长的一个已知前缀翻译，分隔符（空格/冒号）原样保留，剩下的部分递归再翻。</li>
 * </ol>
 *
 * <p>前缀规则只在"下一个字符是空格或冒号"时生效，所以 {@code "update"} 不会被
 * {@code "up"} 误伤。递归深度上限 {@link #MAX_DEPTH}，防止病态输入导致栈溢出。
 *
 * <h2>为什么 keys 按长度倒序</h2>
 * 前缀匹配取第一个命中项，长键优先可以保证 {@code "Base Signal"} 先于 {@code "Base"} 命中。
 *
 * <h2>词典规模</h2>
 * 470 组，覆盖：控件类型 / 控件变体 / 节点标题 / 端口 / 事件名 / 事件字段 /
 * 数学与逻辑运算 / 红石模式 / IC10 指令 / 方块查询字段（RBMK、PWR、ZIRNOX、
 * 涡轮、DFC、电池、储罐、泵、加热器）等。
 */
public final class Tr {

    private static final Map<String, String> MAP = new HashMap<String, String>();
    private static final List<String> KEYS = new ArrayList<String>();

    /**
     * 登记一条词条。
     * KEYS 只在"首次出现"时追加，保证前缀匹配的候选不重复；
     * 后登记的重复 key 只覆盖译文，不改变顺序。
     */
    private static void put(String k, String v) {
        if (MAP.put(k, v) == null) {
            KEYS.add(k);
        }
    }

    /**
     * 词典本体。分块登记（事件 / 字段 / 控件 / 节点 / 枚举 / 方块字段…），
     * 每块开头的注释说明这批词的来源，方便后续维护时定位。
     */
    static {
        // ---------- control panel events ----------
        put("ctrl_press", "按下");
        put("tick", "每刻");
        put("initialize", "初始化");
        put("redstone_input", "红石输入");
        put("door_open_state", "门开状态");
        put("door_toggle", "门开关");
        put("passcode", "密码");
        put("turret_set_target", "炮塔设定目标");
        put("players", "玩家");
        put("passive", "被动");
        put("hostile", "敌对");
        put("machines", "机械");
        put("turret_switch", "炮塔开关");
        put("lever_toggle", "拉杆切换");
        put("spinny_light_power", "旋转灯功率");
        put("siren_set_state", "警报状态");
        put("tank_set_mode", "储罐模式");
        put("rbmk_ctrl_set_color", "RBMK 颜色");
        put("rbmk_ctrl_set_level", "RBMK 棒位");
        put("rbmk_crane_move", "RBMK 吊车移动");
        put("rbmk_crane_load", "RBMK 吊车装载");
        // ---------- control event fields ----------
        put("isOn", "开启");
        put("isPushed", "按下");
        put("isLit", "点亮");
        put("isSneaking", "潜行");
        put("isPowered", "通电");
        put("isWeaklyPowered", "弱充能");
        put("isStronglyPowered", "强充能");
        put("isBlacklistFilter", "黑名单");
        put("isCoverOpen", "罩子打开");
        put("color", "颜色");
        // ---------- enum display names ----------
        put("Local", "本地");
        put("Global", "全局");
        put("NOT", "非");
        put("AND", "与");
        put("OR", "或");
        put("XOR", "异或");
        put("NAND", "与非");
        put("NOR", "或非");
        put("XNOR", "同或");
        put("ADD", "加");
        put("SUB", "减");
        put("MULT", "乘");
        put("DIV", "除");
        put("MOD", "取模");
        put("POW", "幂");
        put("LOG", "对数");
        put("EXP", "指数");
        put("SQRT", "平方根");
        put("ABS", "绝对值");
        put("EQUAL", "等于");
        put("GREATER", "大于");
        put("LESS", "小于");
        put("GEQUAL", "大于等于");
        put("LEQUAL", "小于等于");
        put("CLAMP", "钳制");
        put("MAX", "取最大");
        put("MIN", "取最小");
        put("FLOOR", "向下取整");
        put("CEIL", "向上取整");
        put("ROUND", "四舍五入");
        put("IS_POWERED", "已通电");
        put("IS_WEAKLY_POWERED", "弱充能");
        put("IS_STRONGLY_POWERED", "强充能");
        put("GENERIC", "通用");
        put("NUMBER", "数值");
        put("STRING", "文本");
        put("ENUM", "枚举");
        put("COMPOSITE", "组合");
        put("ERROR", "错误");
        // ---------- directions ----------
        put("north", "北");
        put("south", "南");
        put("east", "东");
        put("west", "西");
        put("up", "上");
        put("down", "下");
        // ---------- node / control labels ----------
        put("Back", "返回");
        put("Lever", "拉杆");
        put("Unknown", "未知");
        put("Unknown Control", "未知控件");
        put("RNG", "随机数");
        put("Event Data", "事件数据");
        put("tag", "标签");
        put("from index", "源索引");
        put("to index", "目标索引");
        put("Input 1", "输入1");
        put("Input 2", "输入2");
        put("Start", "起点");
        put("End", "终点");
        put("Shortened", "简写");
        put("Show Full", "完整显示");
        put("Greater/equal", "大于等于");
        put("Less/equal", "小于等于");
        // ---------- config slider labels (drawn as "<name> <value>") ----------
        put("Width", "宽度");
        put("Height", "高度");
        put("Angle", "角度");
        put("Text Scale", "文字缩放");
        put("White Text", "白色文字");
        put("Segments", "分段数");
        put("X Line Span", "X 轴格距");
        put("Y Line Div", "Y 轴格数");
        put("Decimals", "小数位");
        put("Txt Offs.", "文字偏移");
        put("Theme", "主题");
        put("Positions", "档位");
        put("Digits", "位数");
        put("Decimal", "小数");
        put("Min", "最小");
        put("Max", "最大");
        put("POWER", "功率");
        put("Offset Tile X", "X 偏移");
        put("Offset Tile Y", "Y 偏移");
        put("Scale", "缩放");
        put("Length", "长度");
        put("Division", "分度");
        put("Subdivision", "细分");
        put("Offset", "偏移");
        put("Clamp", "钳制");
        put("Console", "控制台");
        put("Light", "浅色");
        put("Dark", "深色");
        // ---------- other mods that register panel controls ----------
        put("NTM-IT RBMK Rod Grid", "RBMK 燃料棒网格");
        put("master_level", "主控棒位");
        put("tank_e_buffer", "电力缓冲罐");
        put("capacity_e_buffer", "电力缓冲容量");
        put("capacity_coolant", "冷却液容量");
        put("capacity_hotcoolant", "热冷却液容量");
        put("tank_coolant", "冷却液罐");
        put("tank_hotcoolant", "热冷却液罐");
        put("temp_highest", "最高温度");
        put("temp_average", "平均温度");
        put("temp_lowest", "最低温度");
        put("maxFill", "最大填充量");
        put("set_pump_buffer", "设置泵缓冲");
        put("set_pump_pressure", "设置泵压力");
        put("set_pump_priority", "设置泵优先级");
        put("priority", "优先级");
        put("size", "大小");
        put("pump", "泵");
        put("heater_set", "加热器开关");
        put("burner_set", "燃烧器开关");
        put("zirnox_ctrl_set_level", "设置 ZIRNOX 棒位");
        put("pwr_ctrl_set_level", "设置 PWR 棒位");
        put("pwr_computer_set_level", "设置主棒位");
        put("pwr_computer_set_master", "总控开关");
        put("lftr_ctrl_set_level", "设置 LFTR 棒位");
        put("heatPerTick", "每刻热量");
        put("maxHeat", "最高温度");
        put("co2", "CO₂");
        put("compression", "压缩比");
        put("depletion", "损耗");
        put("meltingPoint", "熔点");
        put("torch_set_state", "火把开关");
        put("set_pulser_active", "起爆器开关");
        put("set_pulser_detonation", "起爆");
        put("setIOMode", "设置输入输出模式");
        put("set_absorber_level", "设置吸收器等级");
        put("set_booster_level", "设置增幅等级");
        put("set_booster_active", "增幅器开关");
        put("set_stabilizer_level", "设置稳定器等级");
        put("active", "运行中");
        put("code", "代码");
        put("charging", "充电中");
        put("timeRemaining", "剩余时间");
        put("input", "输入");
        put("output", "输出");
        put("perTick", "每刻");
        put("perSecond", "每秒");
        put("perSecSmooth", "每秒(平滑)");
        put("rps", "转速");
        put("generated", "发电量");
        put("turbulence", "湍流");
        put("ioMode", "输入输出模式");
        put("maxCharge", "最大电量");
        put("stress", "负载");
        put("received", "接收");
        put("emitted", "发射");
        put("tankA", "储罐 A");
        put("tankB", "储罐 B");
        put("lens_health", "透镜损耗");
        put("core_expel", "堆芯喷射");
        put("core_collapse", "堆芯坍缩");
        put("core_energy", "堆芯能量");
        put("core_potent", "堆芯势能");
        put("core_temp", "堆芯温度");
        put("core_stabilization", "堆芯稳定度");
        put("setGlobalVar", "设置全局变量");
        put("getGlobalVar", "读取全局变量");
        put("name", "名称");
        put("value", "值");
        put("time", "时间");
        put("mode", "模式");
        put("type", "类型");
        put("left", "左");
        put("right", "右");
        put("t0_fluidAmount", "槽0 流体量");
        put("t1_fluidAmount", "槽1 流体量");
        put("t0_fluidType", "槽0 流体类型");
        put("t1_fluidType", "槽1 流体类型");
        put("steamType", "蒸汽类型");
        put("enrichment", "浓缩度");
        put("c_coreHeat", "堆芯温度");
        put("c_heat", "温度");
        put("c_maxHeat", "最高温度");
        put("xenon", "氙毒");
        put("maxProgress", "最大进度");
        put("progress", "进度");
        put("gas", "气体");
        put("amount", "数量");
        put("capacity", "容量");
        put("fill", "填充量");
        put("burner", "燃烧器");
        put("charge", "电量");
        put("Cancel Event", "取消事件");
        put("do cancel", "执行取消");
        put("Broadcast", "广播");
        put("Cancel", "取消");
        put("heat", "温度");
        put("level", "档位");
        put("targetLevel", "目标档位");
        put("RSIM_steam", "RSIM 蒸汽");
        put("RSIM_feed", "RSIM 进料");
        put("energy", "能量");
        put("power", "功率");
        put("flux", "通量");
        put("pressure", "压力");
        put("temperature", "温度");
        put("control", "控制棒");
        put("flow", "流量");
        put("steam", "蒸汽");
        put("feed", "进料");
        put("water", "水");
        put("coolant", "冷却液");
        put("Functions", "函数");
        put("relative branch", "相对跳转");
        put("-1 if invalid", "无效时为 -1");
        put("Labels register with name.", "标签会以名字注册。");
        put("StackOverflow", "栈溢出");
        put("StackUnderflow", "栈下溢");
        put("CompileError", "编译错误");
        put("Already compiled!", "已编译！");
        put("UnrecognizedInstruction", "无法识别的指令");
        put("IncorrectArgumentCount", "参数数量错误");
        put("IncorrectVariable", "变量错误");
        put("OutOfInstructions", "指令越界");
        put("OutOfRegisterBounds", "寄存器越界");
        put("Branch to line b if a == 0", "若 a 等于 0 则跳转到第 b 行");
        put("Branch to line c if a == b", "若 a 等于 b 则跳转到第 c 行");
        put("Skip b lines if a == 0", "若 a 等于 0 则跳过 b 行");
        put("Skip c lines if a == b", "若 a 等于 b 则跳过 c 行");
        put("Branch to line b if a != 0", "若 a 不等于 0 则跳转到第 b 行");
        put("Branch to line c if a != b", "若 a 不等于 b 则跳转到第 c 行");
        put("Skip b lines if a != 0", "若 a 不等于 0 则跳过 b 行");
        put("Skip c lines if a != b", "若 a 不等于 b 则跳过 c 行");
        put("Branch to line b if a > 0", "若 a 大于 0 则跳转到第 b 行");
        put("Branch to line b if a > b", "若 a 大于 b 则跳转到第 c 行");
        put("Branch to line c if a > b", "若 a 大于 b 则跳转到第 c 行");
        put("Skip b lines if a > 0", "若 a 大于 0 则跳过 b 行");
        put("Skip c lines if a > b", "若 a 大于 b 则跳过 c 行");
        put("Branch to line b if a >= 0", "若 a 大于等于 0 则跳转到第 b 行");
        put("Branch to line b if a >= b", "若 a 大于等于 b 则跳转到第 c 行");
        put("Branch to line c if a >= b", "若 a 大于等于 b 则跳转到第 c 行");
        put("Skip b lines if a >= 0", "若 a 大于等于 0 则跳过 b 行");
        put("Skip c lines if a >= b", "若 a 大于等于 b 则跳过 c 行");
        put("Branch to line b if a < 0", "若 a 小于 0 则跳转到第 b 行");
        put("Branch to line b if a < b", "若 a 小于 b 则跳转到第 c 行");
        put("Branch to line c if a < b", "若 a 小于 b 则跳转到第 c 行");
        put("Skip b lines if a < 0", "若 a 小于 0 则跳过 b 行");
        put("Skip c lines if a < b", "若 a 小于 b 则跳过 c 行");
        put("Branch to line b if a <= 0", "若 a 小于等于 0 则跳转到第 b 行");
        put("Branch to line b if a <= b", "若 a 小于等于 b 则跳转到第 c 行");
        put("Branch to line c if a <= b", "若 a 小于等于 b 则跳转到第 c 行");
        put("Skip b lines if a <= 0", "若 a 小于等于 0 则跳过 b 行");
        put("Skip c lines if a <= b", "若 a 小于等于 b 则跳过 c 行");
        put("Jump execution to line a", "跳转到第 a 行");
        put("Skip execution by a lines", "跳过 a 行执行");
        put("Register = a", "寄存器 = a");
        put("Register = a + b", "寄存器 = a + b");
        put("Register = a - b", "寄存器 = a - b");
        put("Register = a * b", "寄存器 = a × b");
        put("Register = a ^ b", "寄存器 = a ^ b");
        put("Register = exp(a)", "寄存器 = exp(a)");
        put("Register = log(a)", "寄存器 = log(a)");
        put("Register = square root of a", "寄存器 = √a");
        put("Register = max of a or b", "寄存器 = a、b 中较大者");
        put("Register = min of a or b", "寄存器 = a、b 中较小者");
        put("Value of key in Output = a", "输出中该键的值 = a");
        put("Strength", "强度");
        put("Default", "默认");
        put("Base", "底数");
        put("position", "位置");
        put("Position", "位置");
        put("Add", "加");
        put("Subtract", "减");
        put("Multiply", "乘");
        put("Divide", "除");
        put("Modulo", "取模");
        put("Power", "功率/幂");
        put("Logarithm", "对数");
        put("Exponent", "指数");
        put("Square root", "平方根");
        put("Absolute", "绝对值");
        put("Equal", "等于");
        put("Greater", "大于");
        put("Less", "小于");
        put("Floor", "向下取整");
        put("Ceil", "向上取整");
        put("Round", "四舍五入");
        put("Weak Power", "弱充能");
        put("Strong Power", "强充能");
        put("Is Powered", "是否通电");
        put("Is Weak", "是否弱充能");
        put("Is Strong", "是否强充能");
        put("Weak", "弱");
        put("Strong", "强");
        put("Delay", "延迟");
        put("Value", "数值");
        put("Key", "键");
        put("Base Signal", "基础信号");
        put("Modified Signal", "修饰信号");
        put("Edit Body", "编辑函数体");
        put("Resize", "调整大小");
        put("Variables", "变量");
        put("Security", "安全");
        put("Connections", "连接");
        put("New", "新建");
        put("Edit", "编辑");
        put("Delete", "删除");
        put("ID: ", "ID：");
        put("N : ", "数值: ");
        put("S : ", "文本: ");
        put("P : ", "组合: ");
        put("Paste", "粘贴");
        put("Shift+A to add node", "Shift+A 添加节点");
        put("Select Control Type", "选择控件类型");
        put("Done", "完成");
        put("<Click to edit>", "<点击编辑>");
        put("Receivable Events", "可接收事件");
        put("Sendable Events", "可发送事件");
        put("Continue", "继续");
        put("Create Links", "创建连接");
        put("Height ", "高度 ");
        put("Angle ", "角度 ");
        put("Digits ", "位数 ");
        put("Scale ", "缩放 ");
        put("Width ", "宽度 ");
        put("Positions ", "档位 ");
        put("ID:", "ID：");
        put("Number", "数值");
        put("String", "文本");
        put("R ", "红 ");
        put("G ", "绿 ");
        put("B ", "蓝 ");
        put("Bulk Query", "批量查询");
        put("Reset State", "重置状态");
        put("Edit Code", "编辑代码");
        put("Error", "错误");
        put("Line", "行");
        put("Loop", "循环");
        put("String Add", "字符串拼接");
        put("Input ", "输入 ");
        put("Uptime", "运行时间");
        put("Downtime", "停机时间");
        put("Clock Signal", "时钟信号");
        put("Is Error", "是否错误");
        put("Random", "随机数");
        put("New Value", "新值");
        put("Summary", "摘要");
        put("Trim Count", "修剪数量");
        put("Clear", "清空");
        put("Enable", "启用");
        put("MULTIPLY", "相乘");
        put("AVERAGE", "平均值");
        put("HIGHEST", "最大");
        put("LOWEST", "最小");
        put("OFF -> ON", "关 → 开");
        put("ON -> OFF", "开 → 关");
        put("ALWAYS", "总是");
        put("ARMED", "已武装");
        put("AZ_5", "AZ-5");
        put("BLEEP", "哔声");
        put("BUTTON", "按钮");
        put("BUTTON_ACCEPT", "按钮·确认");
        put("BUTTON_DENY", "按钮·取消");
        put("CLICK_ACCEPT", "点击·确认");
        put("CLICK_INVALID", "点击·无效");
        put("KEYPAD", "键盘");
        put("POP", "弹出");
        put("SHUTDOWN", "关闭");
        put("TIMER", "计时器");
        put("Frequency", "频率");
        put("Signal", "信号");
        put("Volume", "音量");
        put("Pitch", "音高");
        put("Set", "置位");
        put("Reset", "复位");
        put("Highest", "最高");
        put("Lowest", "最低");
        put("Highest/Lowest", "最高/最低");
        put("Button", "按钮");
        put("Switch", "开关");
        put("Slider", "滑块");
        put("Knob", "旋钮");
        put("Dial", "表盘");
        put("Display", "显示屏");
        put("Indicator", "指示灯");
        put("Meter", "仪表");
        put("Label", "标签");
        put("Push Button", "普通按钮");
        put("Emergency Push Button", "紧急按钮");
        put("Encased Push Button", "带罩按钮");
        put("Toggle Switch", "拨动开关");
        put("Rotary Toggle Switch", "旋转开关");
        put("Vertical Slider", "垂直滑块");
        put("Control Knob", "旋钮");
        put("7-seg Display", "七段数码管");
        put("Text Display", "文本显示屏");
        put("Square Dial", "方形表盘");
        put("Large Dial", "大型表盘");
        put("Indicator Lamp", "指示灯");
        put("Indicator Lamp (RGB)", "RGB 指示灯");
        put("Input", "输入");
        put("Output", "输出");
        put("Math", "数学");
        put("Boolean", "布尔");
        put("Logic", "逻辑");
        put("Pack", "组合");
        put("Boolean Node", "布尔节点");
        put("Math Node", "数学节点");
        put("Pack Read", "组合读取");
        put("Pack Write", "组合写入");
        put("Function", "函数");
        put("Buffer", "缓冲");
        put("Conditional", "条件");
        put("Get Variable", "读取变量");
        put("Query Block", "查询方块");
        put("Redstone Input", "红石输入");
        put("Set Variable", "设置变量");
        put("Redstone Output", "红石输出");
        put("Utility", "实用");
        put("Text", "文本");
        put("Pulse", "脉冲");
        put("SR Latch", "SR锁存器");
        put("Bulk Query Block", "批量方块查询");
        put("Graph Bounds", "图表范围");
        put("Receive RoR", "RoR接收");
        put("Graph Add", "图表追加");
        put("Play Sound", "播放声音");
        put("Transmit RoR", "RoR发送");
        put("IC10 Sequence", "IC10序列");
        put("Add String", "拼接字符串");
        put("Format", "格式化");
        put("SIPfx", "SI前缀");
        put("Substring", "子串");
        put("Cache", "缓存");
        put("Clock", "时钟");
        put("Decimal RNG", "小数随机数");
        put("Summarizer", "汇总器");
        put("Text to Number", "文本转数字");
        put("Boxed Label", "框式标签");
        put("Graph", "图表");
        put("Horizontal Lever", "水平拉杆");
        put("Horizontal Meter", "水平仪表");
        put("Large Button", "大型按钮");
        put("Large Switch", "大型开关");
        put("Nixie Tube", "辉光管");
        put("RBMK Display", "RBMK显示屏");
        put("Text Indicator", "文本指示器");
        put("Vertical Lever", "垂直拉杆");
        put("Vertical Meter", "垂直仪表");
    }

    /**
     * 第二个静态块：把 KEYS 按长度倒序。
     * 必须在词典填完之后执行，前缀匹配才能做到"最长优先"。
     */
    static {
        KEYS.sort(new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return b.length() - a.length();
            }
        });
    }

    /**
     * 对外入口。除了翻译，还承担一个"完整性检查"：
     * {@link Watermark#PRESENT} 是水印类的存在标记，一旦有人删掉水印类，
     * 这里会捕获 {@code NoClassDefFoundError} 并直接返回原文 ——
     * 也就是"去掉水印 = 汉化失效"。
     *
     * @param s 画面上即将绘制的字符串，可能为 null
     * @return 翻译后的字符串；没有对应词条时原样返回
     */
    public static String tr(String s) {
        try {
            if (!Watermark.PRESENT) {
                return s;   // 水印类被删/被替换 -> 汉化自动降级为原文
            }
        } catch (Throwable t) {
            return s;
        }
        return tr(s, 0);
    }

    /** 前缀匹配允许的分隔符：空格和冒号（对应 "Label value" 与 "Label: value"）。 */
    private static boolean isSep(char c) {
        return c == ' ' || c == ':';
    }

    /** 递归深度上限：正常文本 1~2 层就够，超过说明输入异常，直接放弃。 */
    private static final int MAX_DEPTH = 3;

    /**
     * 实际匹配逻辑（递归）。
     *
     * @param s     待翻译字符串
     * @param depth 当前递归层数
     */
    private static String tr(String s, int depth) {
        if (s == null || s.isEmpty() || depth > MAX_DEPTH) {
            return s;
        }
        String v = MAP.get(s);
        if (v != null) {
            return v;
        }
        // 规则 2：保留前导空格。表盘标签靠空格对齐，例如 "    POWER            (RS)"
        int lead = 0;
        while (lead < s.length() && s.charAt(lead) == ' ') {
            lead++;
        }
        if (lead > 0 && lead < s.length()) {
            String head = s.substring(0, lead);
            String rest = s.substring(lead);
            String r = tr(rest, depth + 1);
            if (r != rest) {
                return head + r;
            }
        }
        // 规则 3：前缀匹配。KEYS 已按长度倒序，第一个命中的就是最长前缀。
        for (int i = 0; i < KEYS.size(); i++) {
            String k = KEYS.get(i);
            int n = k.length();
            if (n >= s.length() || !s.startsWith(k)) {
                continue;
            }
            if (!isSep(s.charAt(n))) {
                continue;
            }
            int p = n;
            while (p < s.length() && isSep(s.charAt(p))) {
                p++;
            }
            String sep = s.substring(n, p);
            String rest = s.substring(p);
            String trRest = tr(rest, depth + 1);
            return MAP.get(k) + sep + trRest;
        }
        return s;
    }

    /** 词条数量，启动横幅会打印，用来确认词典已加载。 */
    public static int size() {
        return MAP.size();
    }

    private Tr() {
    }
}
