#!/usr/bin/env python3
"""仓库疑似凭据残留扫描（v6.7.4）。

只报"哪个文件哪一行像密钥"，不打印匹配到的内容本身。
白名单是项目里公开/演示性质的常量，改了口径要同步改这里。
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SKIP_DIRS = {'.git', 'classes', 'dexout', 'gen', 'out', 'rust/out', 'libs'}
SKIP_EXT = {'.apk', '.idsig', '.jks', '.zip', '.gz', '.so', '.jar', '.png', '.jpg', '.base64'}
WHITELIST = ('chmlfrp2026',)  # 仓库内演示证书口令，非用户凭据

PATTERNS = [
    ('GitHub token', re.compile(r'\bgh[pousr]_[A-Za-z0-9]{20,}')),
    ('OpenAI 式密钥', re.compile(r'\bsk-[A-Za-z0-9_-]{20,}')),
    # 只认带 padding 的独立长串；源码里的长路径（src/... .java）不算凭据
    ('长 base64 凭据', re.compile(r'(?<![A-Za-z0-9+/=])[A-Za-z0-9+/]{40,}={1,2}(?![A-Za-z0-9+/=])')),
    ('长 hex 凭据', re.compile(r'\b[0-9a-fA-F]{48,}\b')),
    ('赋值式密钥', re.compile(r'(?i)(api[_-]?key|app[_-]?secret|bot[_-]?token|access[_-]?token)\s*[:=]\s*["\']?[A-Za-z0-9+/_-]{24,}')),
]


def scan():
    hits = []
    for base, dirs, files in os.walk(ROOT):
        dirs[:] = [d for d in dirs if d not in SKIP_DIRS and not d.startswith('.')]
        for fn in files:
            if os.path.splitext(fn)[1].lower() in SKIP_EXT:
                continue
            p = os.path.join(base, fn)
            rel = os.path.relpath(p, ROOT)
            # sha256 清单与签名指纹是公开校验数据，不是凭据
            if rel in ('kernels.sha256', 'signing/fingerprint.txt'):
                continue
            try:
                text = open(p, encoding='utf-8', errors='strict').read()
            except (UnicodeDecodeError, OSError):
                continue
            for i, line in enumerate(text.splitlines(), 1):
                if any(w in line for w in WHITELIST):
                    continue
                for name, pat in PATTERNS:
                    if pat.search(line):
                        hits.append((rel, i, name))
                        break
    return hits


def main():
    hits = scan()
    for rel, line, name in hits:
        print(' HIT  %s:%d  (%s)' % (rel, line, name))
    print('疑似凭据残留：%d 处' % len(hits))
    return 1 if hits else 0


if __name__ == '__main__':
    sys.exit(main())
