#!/usr/bin/env python3
"""Porte dex Leaf : 0 classe référencée manquante hors framework, 0 R manquante."""
import struct
import sys
import zipfile

FRAMEWORK_PREFIXES = (
    "Landroid/", "Ljava/", "Ljavax/", "Lkotlin/", "Lkotlinx/",
    "Lorg/json/", "Lorg/w3c/", "Lorg/xml/", "Lorg/apache/",
    "Lsun/", "Lcom/android/", "Ldalvik/", "Ljava/lang/",
)

def uleb(data, off):
    result = 0
    shift = 0
    while True:
        b = data[off]
        off += 1
        result |= (b & 0x7f) << shift
        if not b & 0x80:
            return result, off
        shift += 7

def parse_dex(data):
    if data[:3] != b"dex":
        raise ValueError("pas un dex")
    def u32(off):
        return struct.unpack_from("<I", data, off)[0]
    string_ids_size, string_ids_off = u32(56), u32(60)
    type_ids_size, type_ids_off = u32(64), u32(68)
    class_defs_size, class_defs_off = u32(96), u32(100)
    strings = []
    for i in range(string_ids_size):
        off = u32(string_ids_off + i * 4)
        _, p = uleb(data, off)
        end = data.index(b"\x00", p)
        strings.append(data[p:end].decode("utf-8", "replace"))
    types = []
    for i in range(type_ids_size):
        descriptor_idx = u32(type_ids_off + i * 4)
        types.append(strings[descriptor_idx])
    defined = set()
    for i in range(class_defs_size):
        class_idx = u32(class_defs_off + i * 32)
        defined.add(types[class_idx])
    referenced = {t for t in types if t.startswith("L") and t.endswith(";")}
    return defined, referenced

def gate(path):
    defined, referenced = set(), set()
    with zipfile.ZipFile(path) as z:
        dex_names = [n for n in z.namelist() if n.endswith(".dex")]
        if not dex_names:
            print(path, "AUCUN DEX")
            return False
        for name in dex_names:
            d, r = parse_dex(z.read(name))
            defined |= d
            referenced |= r
    missing = sorted(t for t in referenced - defined
                     if not t.startswith(FRAMEWORK_PREFIXES))
    missing_r = [t for t in missing if "/R" in t or t.endswith("/R;") or "$R" in t]
    print(f"{path}: {len(defined)} classes définies, {len(referenced)} types référencés, "
          f"{len(missing)} manquante(s) hors framework, {len(missing_r)} classe(s) R manquante(s)")
    for t in missing[:40]:
        print("  MANQUANTE", t)
    return not missing and not missing_r

if __name__ == "__main__":
    ok = all(gate(p) for p in sys.argv[1:])
    sys.exit(0 if ok else 1)
