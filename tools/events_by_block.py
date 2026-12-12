# -*- coding: utf-8 -*-
"""For every IControllable class: which control-panel events it exposes."""
import struct
import sys
import zipfile

sys.path.insert(0, r"D:\dsh\work")
from classpatch import ClassFile

JARS = [
    (r"D:\PCL2\.minecraft\versions\切尔诺贝利项目\mods\NTM-CE-1.12.2-2.6.1.0.jar", "CE"),
    (r"D:\PCL2\.minecraft\versions\切尔诺贝利项目\mods\NTM_Cursed_Edition-CE_Addon-nuke-fix.jar", "Leafia"),
]

EVENTS = {
    "door_open_state", "door_toggle", "passcode", "turret_set_target", "players",
    "passive", "hostile", "machines", "turret_switch", "lever_toggle",
    "spinny_light_power", "siren_set_state", "tank_set_mode", "rbmk_ctrl_set_color",
    "rbmk_ctrl_set_level", "rbmk_crane_move", "rbmk_crane_load", "ctrl_press",
    "redstone_input", "tick", "initialize", "isPushed", "isLit", "isOn",
    "isSneaking", "isPowered", "isWeaklyPowered", "isStronglyPowered",
}


def interfaces(cf):
    d = cf.rest
    (ic,) = struct.unpack_from(">H", d, 6)
    out = []
    for i in range(ic):
        idx = struct.unpack_from(">H", d, 8 + 2 * i)[0]
        out.append(cf.utf8(cf.cp[idx]["v"]))
    return out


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
        lits = {cf.utf8(i) for i in cf.string_literals()}
        ev = sorted(lits & EVENTS)
        rows.append((tag, n[:-6].split("/")[-1], ev))
    z.close()

for tag, cls, ev in sorted(rows):
    print("%-7s %-42s %s" % (tag, cls, "、".join(ev) if ev else "-"))
