# -*- coding: utf-8 -*-
"""Build the per-block event table (markdown)."""
import io
import re
import struct
import sys
import zipfile

sys.path.insert(0, r"D:\dsh\work")
from classpatch import ClassFile

JARS = [
    (r"D:\PCL2\.minecraft\versions\切尔诺贝利项目\mods\NTM-CE-1.12.2-2.6.1.0.jar", "CE"),
    (r"D:\PCL2\.minecraft\versions\切尔诺贝利项目\mods\NTM_Cursed_Edition-CE_Addon-nuke-fix.jar", "Leafia"),
]

ZH = {}
for p in (r"D:\dsh\work\ce_lang\zh_cn.lang",
          r"D:\PCL2\.minecraft\versions\切尔诺贝利项目\assets\leafia\lang\zh_cn.lang"):
    try:
        for line in io.open(p, encoding="utf-8", errors="replace"):
            if "=" in line and not line.lstrip().startswith("#"):
                k, v = line.split("=", 1)
                ZH[k.strip()] = v.strip()
    except IOError as e:
        print("skip", p, e)

EVENTS = {
    "ctrl_press": "按下", "tick": "每刻", "initialize": "初始化",
    "redstone_input": "红石输入", "door_open_state": "门开状态",
    "door_toggle": "切换门", "passcode": "密码",
    "turret_set_target": "设定炮塔目标", "turret_switch": "炮塔启用",
    "players": "目标:玩家", "passive": "目标:被动", "hostile": "目标:敌对",
    "machines": "目标:机械", "lever_toggle": "拉杆切换",
    "spinny_light_power": "旋转灯功率", "siren_set_state": "警报开关",
    "tank_set_mode": "储罐模式", "rbmk_ctrl_set_color": "设定 RBMK 颜色",
    "rbmk_ctrl_set_level": "设定 RBMK 棒位", "rbmk_crane_move": "吊车移动",
    "rbmk_crane_load": "吊车装料", "heater_set": "加热器开关",
    "burner_set": "燃烧器开关", "torch_set_state": "火把开关",
    "pwr_ctrl_set_level": "设定 PWR 棒位",
    "pwr_computer_set_level": "设定主棒位",
    "pwr_computer_set_master": "总控开关",
    "lftr_ctrl_set_level": "设定 LFTR 棒位",
    "zirnox_ctrl_set_level": "设定 ZIRNOX 棒位",
    "set_pulser_active": "起爆器开关", "set_pulser_detonation": "起爆",
    "set_booster_active": "增幅器开关", "set_booster_level": "增幅等级",
    "set_absorber_level": "吸收器等级",
    "set_stabilizer_level": "稳定器等级",
    "set_pump_buffer": "泵缓冲", "set_pump_pressure": "泵压力",
    "set_pump_priority": "泵优先级", "charge": "充电",
}

NAME_HINT = {
    "TileEntityBMPowerBox": "tile.bm_power_box.name",
    "TileEntityBlastDoor": "tile.blast_door.name",
    "TileEntityControlPanel": "tile.control_panel_custom.name",
    "TileEntityDoorGeneric": "tile.door_garage.name",
    "TileEntityMachineFluidTank": "tile.machine_fluid_tank.name",
    "TileEntityMachineSiren": "tile.machine_siren.name",
    "TileEntityRBMKBase": "tile.rbmk_rod.name",
    "TileEntityRBMKCraneConsole": "tile.rbmk_crane_console.name",
    "TileEntitySpinnyLight": "tile.spinny_light.name",
    "TileEntityTurretBaseNT": "tile.turret_chekhov.name",
}


def interfaces(cf):
    d = cf.rest
    (ic,) = struct.unpack_from(">H", d, 6)
    return [cf.utf8(cf.cp[struct.unpack_from(">H", d, 8 + 2 * i)[0]]["v"]) for i in range(ic)]


rows = []
for jar, tag in JARS:
    z = zipfile.ZipFile(jar)
    for n in z.namelist():
        if not n.endswith(".class"):
            continue
        try:
            cf = ClassFile(z.read(n))
        except Exception:
            continue
        if not any("IControllable" in i for i in interfaces(cf)):
            continue
        cls = n[:-6].split("/")[-1]
        lits = {cf.utf8(i) for i in cf.string_literals()}
        ev = [e for e in EVENTS if e in lits]
        rows.append((tag, cls, ev))
    z.close()

out = ["| # | 方块 | 类 | 支持的事件 |", "|---|---|---|---|"]
i = 0
for tag, cls, ev in sorted(rows, key=lambda r: (r[0], r[1])):
    i += 1
    key = NAME_HINT.get(cls)
    name = ZH.get(key, "") if key else ""
    if not name:
        snake = re.sub(r"(?<!^)(?=[A-Z])", "_", cls).lower()
        for cand in ("tile.%s.name" % snake, "tile.%s.name" % snake.replace("tile_entity_", ""),
                     "tile.%s.name" % snake.replace("mixin_tile_entity_", "")):
            if ZH.get(cand):
                name = ZH[cand]
                break
    label = ("%s（%s）" % (name, cls)) if name else cls
    out.append("| %d | %s | %s | %s |" % (i, label, tag, "、".join(EVENTS[e] for e in ev) if ev else "（无事件，仅作为变量源/目标）"))
io.open(r"D:\dsh\out\NTM-CE-控制面板汉化\可控方块与事件表.md", "w", encoding="utf-8", newline="\n").write("\n".join(out))
print("\n".join(out))
