#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Patch CONSTANT_Utf8 display strings inside .class files (variable length safe).

Usage:
  python classpatch.py scan  <classfile> <text> [<text> ...]
  python classpatch.py patch <classfile> <mapping.json> [--out OUT]
  python classpatch.py scanjar <root_dir> <mapping.json>
"""
import json
import os
import struct
import sys

TAG_SIZES = {
    1: None,   # Utf8 (variable)
    3: 4, 4: 4, 5: 8, 6: 8,
    7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4,
    15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2,
}


class ClassFile:
    def __init__(self, data):
        self.data = data
        self.parse()

    def parse(self):
        d = self.data
        if d[:4] != b"\xca\xfe\xba\xbe":
            raise ValueError("not a class file")
        self.minor, self.major = struct.unpack(">HH", d[4:8])
        (self.cp_count,) = struct.unpack(">H", d[8:10])
        self.cp = [None]      # list of dicts, index-aligned (1-based)
        self.cp_offsets = [None]  # (start, end) per entry
        pos = 10
        i = 1
        while i < self.cp_count:
            tag = d[pos]
            start = pos
            pos += 1
            if tag == 1:
                (length,) = struct.unpack(">H", d[pos:pos + 2])
                raw = d[pos + 2:pos + 2 + length]
                self.cp.append({"tag": 1, "bytes_off": pos + 2, "len_off": pos, "len": length, "raw": raw})
                pos += 2 + length
                self.cp_offsets.append((start, pos))
                i += 1
            else:
                size = TAG_SIZES.get(tag)
                if size is None:
                    raise ValueError("unknown cp tag %d at %d" % (tag, pos))
                payload = d[pos:pos + size]
                entry = {"tag": tag, "payload": payload}
                if tag in (7, 8, 16, 19, 20):
                    entry["v"] = struct.unpack(">H", payload)[0]
                elif tag in (9, 10, 11, 12, 17, 18):
                    entry["a"], entry["b"] = struct.unpack(">HH", payload)
                elif tag == 15:
                    entry["ref_kind"] = payload[0]
                    entry["ref"] = struct.unpack(">H", payload[1:3])[0]
                elif tag in (5, 6):
                    pass
                self.cp.append(entry)
                pos += size
                self.cp_offsets.append((start, pos))
                if tag in (5, 6):
                    self.cp.append(None)
                    self.cp_offsets.append((start, pos))
                    i += 2
                else:
                    i += 1
        self.cp_end = pos
        self.cp_start = 10
        self.rest = d[pos:]

    # ---------- helpers ----------
    def utf8(self, idx):
        if idx <= 0 or idx >= len(self.cp):
            return None
        e = self.cp[idx]
        if not e or e.get("tag") != 1:
            return None
        return e["raw"].decode("utf-8", "replace")

    def utf8_index_of(self, text):
        out = []
        for idx in range(1, len(self.cp)):
            e = self.cp[idx]
            if e and e.get("tag") == 1:
                try:
                    if e["raw"].decode("utf-8") == text:
                        out.append(idx)
                except UnicodeDecodeError:
                    pass
        return out

    def name_usages(self):
        """Utf8 indices referenced as class/field/method/attribute/enum-ish names."""
        used = set()
        for e in self.cp:
            if not e:
                continue
            if e["tag"] == 7:
                used.add(e["v"])                                  # class name
            elif e["tag"] == 16:
                used.add(e["v"])                                  # method type descriptor
            elif e["tag"] == 12:
                used.add(e["a"])                                  # name
                used.add(e["b"])                                  # descriptor
            elif e["tag"] == 19:
                used.add(e["v"])                                  # module
            elif e["tag"] == 20:
                used.add(e["v"])                                  # package
            elif e["tag"] == 15:
                pass
        # member + attribute names need structural parse of the tail
        try:
            used |= self._member_and_attr_names()
        except Exception:
            pass
        return used

    def _member_and_attr_names(self):
        d = self.rest
        used = set()
        pos = 0
        (self_access, self_class, super_class) = struct.unpack(">HHH", d[0:6])
        pos = 6
        (ic,) = struct.unpack(">H", d[pos:pos + 2]); pos += 2 + 2 * ic
        (fc,) = struct.unpack(">H", d[pos:pos + 2]); pos += 2
        for _ in range(fc):
            _, name_i, desc_i, ac = struct.unpack(">HHHH", d[pos:pos + 8]); pos += 8
            used.add(name_i); used.add(desc_i)
            pos, used = self._attrs(d, pos, ac, used)
        (mc,) = struct.unpack(">H", d[pos:pos + 2]); pos += 2
        for _ in range(mc):
            _, name_i, desc_i, ac = struct.unpack(">HHHH", d[pos:pos + 8]); pos += 8
            used.add(name_i); used.add(desc_i)
            pos, used = self._attrs(d, pos, ac, used)
        (ac,) = struct.unpack(">H", d[pos:pos + 2]); pos += 2
        pos, used = self._attrs(d, pos, ac, used)
        return used

    def _attrs(self, d, pos, count, used):
        for _ in range(count):
            name_i, length = struct.unpack(">HI", d[pos:pos + 6]); pos += 6
            used.add(name_i)
            body = d[pos:pos + length]
            if self.utf8(name_i) == "Code":
                sub_pos = 0
                _, _ = struct.unpack(">HH", body[0:4])
                (code_len,) = struct.unpack(">I", body[4:8])
                sub_pos = 8 + code_len
                (etl,) = struct.unpack(">H", body[sub_pos:sub_pos + 2]); sub_pos += 2 + 8 * etl
                (sac,) = struct.unpack(">H", body[sub_pos:sub_pos + 2]); sub_pos += 2
                self._attrs(body, sub_pos, sac, used)
            pos += length
        return pos, used

    def verify(self):
        """Strict structural check: walk members/attributes and require exact consumption."""
        d = self.rest
        pos = 6
        (ic,) = struct.unpack(">H", d[pos:pos + 2]); pos += 2 + 2 * ic
        (fc,) = struct.unpack(">H", d[pos:pos + 2]); pos += 2
        for _ in range(fc):
            _, n, ds, ac = struct.unpack(">HHHH", d[pos:pos + 8]); pos += 8
            pos, _ = self._attrs(d, pos, ac, set())
        (mc,) = struct.unpack(">H", d[pos:pos + 2]); pos += 2
        for _ in range(mc):
            _, n, ds, ac = struct.unpack(">HHHH", d[pos:pos + 8]); pos += 8
            pos, _ = self._attrs(d, pos, ac, set())
        (ac,) = struct.unpack(">H", d[pos:pos + 2]); pos += 2
        pos, _ = self._attrs(d, pos, ac, set())
        if pos != len(d):
            raise ValueError("structure parse mismatch: %d != %d" % (pos, len(d)))
        return True

    def string_literals(self):
        idx = set()
        for e in self.cp:
            if e and e["tag"] == 8:
                idx.add(e["v"])
        return idx

    def rebuild(self, replacements):
        """replacements: {utf8_index: new_text}"""
        out = bytearray()
        out += self.data[:self.cp_start]
        for i in range(1, self.cp_count):
            e = self.cp[i]
            if e is None:
                continue
            if e["tag"] == 1:
                raw = e["raw"]
                if i in replacements:
                    raw = replacements[i].encode("utf-8")
                out.append(1)
                out += struct.pack(">H", len(raw))
                out += raw
            else:
                out.append(e["tag"])
                out += e["payload"]
        out += self.rest
        return bytes(out)


def scan(path, targets):
    cf = ClassFile(open(path, "rb").read())
    names = cf.name_usages()
    lits = cf.string_literals()
    for t in targets:
        idxs = cf.utf8_index_of(t)
        for idx in idxs:
            role = []
            if idx in lits:
                role.append("literal")
            if idx in names:
                role.append("NAME")
            print("%-40s idx=%-5d %s" % (t, idx, ",".join(role) or "unused"))


def patch(path, mapping, out_path=None):
    data = open(path, "rb").read()
    cf = ClassFile(data)
    names = cf.name_usages()
    lits = cf.string_literals()
    repl = {}
    report = []
    for src, dst in mapping.items():
        for idx in cf.utf8_index_of(src):
            if idx in names:
                report.append(("SKIP-NAME-COLLISION", src, dst, idx))
                continue
            if idx not in lits:
                report.append(("SKIP-NO-LITERAL", src, dst, idx))
                continue
            repl[idx] = dst
            report.append(("OK", src, dst, idx))
    if not repl:
        return report, None
    new = cf.rebuild(repl)
    ClassFile(new)  # verification parse
    if out_path:
        with open(out_path, "wb") as f:
            f.write(new)
    return report, new


def main():
    mode = sys.argv[1]
    if mode == "scan":
        scan(sys.argv[2], sys.argv[3:])
    elif mode == "patch":
        mapping = json.load(open(sys.argv[3], encoding="utf-8"))
        out = sys.argv[5] if len(sys.argv) > 5 and sys.argv[4] == "--out" else None
        report, _ = patch(sys.argv[2], mapping, out)
        for r in report:
            print("%s\t%s\t->\t%s\tidx=%s" % r)
    elif mode == "scanjar":
        root = sys.argv[2]
        mapping = json.load(open(sys.argv[3], encoding="utf-8"))
        targets = list(mapping.keys())
        for dirpath, _, files in os.walk(root):
            for fn in files:
                if not fn.endswith(".class"):
                    continue
                p = os.path.join(dirpath, fn)
                try:
                    cf = ClassFile(open(p, "rb").read())
                except Exception as exc:
                    print("ERR", p, exc)
                    continue
                names = cf.name_usages()
                lits = cf.string_literals()
                for t in targets:
                    for idx in cf.utf8_index_of(t):
                        role = []
                        if idx in lits:
                            role.append("literal")
                        if idx in names:
                            role.append("NAME")
                        print("%s\t%s\t%s" % (os.path.relpath(p, root), t, ",".join(role) or "unused"))
    else:
        print(__doc__)
        sys.exit(1)


if __name__ == "__main__":
    main()
