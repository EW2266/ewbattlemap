#!/usr/bin/env python3
"""Write an empty 3x3x3 structure template (gzipped NBT) used by GameTests.
DataVersion 3955 = Minecraft 1.21.1 (world_version in the MC version.json).
Usage: python3 -I tools/make_empty_structure.py src/main/resources/data/ewturnbase/structure/empty.nbt"""
import gzip, struct, sys

def s(x): b = x.encode(); return struct.pack('>H', len(b)) + b
def named(t, name, payload): return bytes([t]) + s(name) + payload
def int_list(vals): return bytes([3]) + struct.pack('>i', len(vals)) + b''.join(struct.pack('>i', v) for v in vals)
def compound(*entries): return b''.join(entries) + b'\x00'
def empty_list(type_id): return bytes([type_id]) + struct.pack('>i', 0)

air = compound(named(8, 'Name', s('minecraft:air')))
blocks = [compound(named(9, 'pos', int_list([x, y, z])), named(3, 'state', struct.pack('>i', 0)))
          for x in range(3) for y in range(3) for z in range(3)]
root = compound(
    named(3, 'DataVersion', struct.pack('>i', 3955)),
    named(9, 'size', int_list([3, 3, 3])),
    named(9, 'palette', bytes([10]) + struct.pack('>i', 1) + air),
    named(9, 'blocks', bytes([10]) + struct.pack('>i', len(blocks)) + b''.join(blocks)),
    named(9, 'entities', empty_list(10)),
)
with gzip.open(sys.argv[1], 'wb') as f:
    f.write(bytes([10]) + s('') + root)
