#!/usr/bin/env python3
"""内核完整性校验（v6.7.4）。

两种口径，互不替代：
  --libs DIR   严格校验：按 kernels.sha256 逐项比对 sha256（本地/CI 注入后内核目录）
  --apk FILE   结构校验：检查 APK 内 lib/* 条目齐全、无重复、是 ELF 且达体积阈值
                （CI 上游二进制版本可能更新，哈希以 --libs 为准，这里不强制）

静态核验只证明"文件在、结构对"，能不能 exec 看 TESTING.md 真机清单。
"""
import hashlib
import os
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MANIFEST = os.path.join(ROOT, 'kernels.sha256')
MIN_KERNEL_BYTES = 100000  # 与 EngineRegistry.MIN_KERNEL_BYTES 一致


def load_manifest():
    items = []
    with open(MANIFEST, encoding='utf-8') as f:
        for line in f:
            line = line.strip()
            if not line or line.startswith('#'):
                continue
            h, path = line.split(None, 1)
            items.append((h.strip(), path.strip().lstrip('./')))
    return items


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def check_libs(root):
    items = load_manifest()
    bad = 0
    for h, path in items:
        p = os.path.join(root, path)
        if not os.path.isfile(p):
            print(' MISS  ' + path); bad += 1; continue
        with open(p, 'rb') as f:
            got = sha256(f.read())
        if got != h:
            print(' HASH  ' + path + ' (期望 ' + h[:12] + '…，实际 ' + got[:12] + '…)')
            bad += 1
    print('内核目录：%d 项，%d 项异常' % (len(items), bad))
    return bad == 0


def check_apk(apk):
    items = load_manifest()
    want = dict((p, h) for h, p in items)
    bad = 0
    with zipfile.ZipFile(apk) as z:
        names = [i.filename for i in z.infolist()
                 if i.filename.startswith('lib/') and i.filename.endswith('.so')]
        dup = set(n for n in names if names.count(n) > 1)
        if dup:
            print(' DUP   重复条目: ' + ', '.join(sorted(dup))); bad += len(dup)
        seen = set()
        for name in names:
            seen.add(name)
            data = z.read(name)
            if data[:4] != b'\x7fELF':
                print(' ELF   非 ELF: ' + name); bad += 1
            if len(data) < MIN_KERNEL_BYTES:
                print(' SIZE  过小: %s (%d bytes)' % (name, len(data))); bad += 1
        missing = sorted(set(want) - seen)
        for p in missing:
            print(' MISS  ' + p); bad += 1
        extra = sorted(seen - set(want))
        for p in extra:
            print(' EXTRA 未登记条目: ' + p)
    print('APK 内核：清单 %d 项，包内 %d 项，%d 项异常' % (len(want), len(names), bad))
    return bad == 0


def main():
    if len(sys.argv) == 3 and sys.argv[1] == '--libs':
        ok = check_libs(sys.argv[2])
    elif len(sys.argv) == 3 and sys.argv[1] == '--apk':
        ok = check_apk(sys.argv[2])
    else:
        print('用法: verify_kernels.py --libs <内核根目录> | --apk <APK>')
        return 2
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main())
