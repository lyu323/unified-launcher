#!/usr/bin/env python3
"""v6.6.2 静态自检：版本、注册表、内核矩阵、日志覆盖、凭据、签名门禁。"""
import os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(p): return open(os.path.join(ROOT, p), encoding='utf-8', errors='replace').read()

checks = []
def ck(name, ok, detail=''):
    checks.append((name, bool(ok), detail))

V = '6.6.2'
m = read('AndroidManifest.xml')
ck('版本号 · Manifest', 'versionName="%s"' % V in m and 'versionCode="81"' in m)
ck('版本号 · build.sh', 'VER="${VER:-%s}"' % V in read('build.sh'))
ck('版本号 · README', V in read('README.md'))
uas = ['src/net/lyu323/unified/mef/MefNet.java',
       'src/net/lyu323/unified/sakura/SakuraNet.java',
       'src/net/lyu323/unified/engine/OpenFrpApi.java']
ck('UA 全部同步', all('UnifiedLauncher/%s' % V in read(p) for p in uas))

reg = read('src/net/lyu323/unified/engine/EngineRegistry.java')
ids = re.findall(r'new E\("([A-Z]+)"', reg)
ck('引擎注册表 6 家', len(ids) == 6, str(ids))
ck('每家有独立内核名', reg.count('kernelSo') > 0 and len(set(re.findall(r'"(lib[a-z0-9]+\.so)"', reg))) == 6)
ck('内核阈值统一', 'MIN_KERNEL_BYTES = 100000L' in reg)

km = read('src/net/lyu323/unified/engine/KernelMatrix.java')
ck('矩阵 3 ABI', 'arm64-v8a' in km and 'armeabi-v7a' in km and 'x86_64' in km)
ck('矩阵按注册表识别', 'engineOfEntry' in km and 'kernelNames' in km)
ck('未收拢清单齐全', km.count('new External(') == 6)
ck('缺失原因按引擎区分', 'reasonOf' in km and 'SAK' in km and 'OFR' in km and 'CFD' in km)

gk = read('src/net/lyu323/unified/engine/GenericKernel.java')
ck('成功后清零失败计数', 's.fails = 0;' in gk and gk.count('s.fails = 0;') >= 2)
ck('会话内记录引擎名', 's.eng = eng' in gk and 'logFileName(s.eng' in gk)
ck('observe 仅 CFD', 'if ("CFD".equals(s.eng))' in gk)
ck('日志不落密钥', 'safeArgs' in gk)
ck('代际隔离与幂等', 's.generation' in gk and 'guardAlive' in gk)

kh = read('src/net/lyu323/unified/KernelHub.java')
ck('内核池按注册表识别', 'KernelMatrix.engineOfEntry' in kh)
ck('内核池不再漏 cloudflared', 'KernelMatrix.engineOfEntry(n).length() > 0) found.add(n)' in kh)

act = read('src/net/lyu323/unified/UnifiedActivity.java')
ck('设置页接矩阵卡', 'setBoxV.addView(kernelMatrixCard()' in act)
ck('旧引擎清单已移除', 'engineFleetCard' not in act)
ck('矩阵点随主题引擎色', 'matrixDot' in act and 'Theme.alpha(color' in act)
ck('两个折叠清单', 'setMissingExpanded' in act and 'setExternalExpanded' in act)
ck('日志清单覆盖扩展引擎', 'for (String eng : net.lyu323.unified.engine.EngineRegistry.extraIds())' in act)
ck('每日用量按趋势注册表', 'trendIds' in act or 'EngineRegistry' in act)

wf = read('.github/workflows/release.yml')
ck('CI 注入 fatedier 三 ABI', all(x in wf for x in ['android_arm64 arm64-v8a', 'linux_arm armeabi-v7a', 'linux_amd64 x86_64']))
ck('CI 注入 OpenFrp 官方源', 'commonQuery/get?key=software' in wf)
ck('CI 注入 cloudflared 三 ABI', all(x in wf for x in ['cloudflared-linux-arm64 arm64-v8a', 'cloudflared-linux-arm armeabi-v7a', 'cloudflared-linux-amd64 x86_64']))
ck('注入前清重复条目', "zip -q -d" in wf)
ck('固定证书重签与门禁', 'signing/verify_signature.sh' in wf and 'unified.jks.base64' in wf)

cl = read('CHANGELOG.md').split('## v6.6.2')[1].split('## v6.6.1')[0]
ck('三段式日志', all(x in cl for x in ['### 更新', '### Bug 修复', '### 优化']))

tok = []
for base, dirs, files in os.walk(ROOT):
    if '.git' in dirs: dirs.remove('.git')
    for f in files:
        p = os.path.join(base, f)
        try:
            if (f.endswith(('.java', '.xml', '.sh', '.yml', '.md', '.py'))
                        and f != 'selfcheck.py' and ('\x67' + 'hp_').encode() in open(p, 'rb').read()):
                tok.append(os.path.relpath(p, ROOT))
        except OSError: pass
ck('令牌零残留', not tok, str(tok))

ok = sum(1 for _, v, _ in checks if v)
for n, v, d in checks:
    print(('  OK  ' if v else ' FAIL ') + n + (('  ' + d) if d and not v else ''))
print('\n%d/%d' % (ok, len(checks)))
sys.exit(0 if ok == len(checks) else 1)
