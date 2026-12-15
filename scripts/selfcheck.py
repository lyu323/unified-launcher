#!/usr/bin/env python3
"""v6.7.4 静态自检：版本、注册表、内核矩阵、日志覆盖、凭据、签名门禁、工程治理。"""
import os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(p): return open(os.path.join(ROOT, p), encoding='utf-8', errors='replace').read()

checks = []
def ck(name, ok, detail=''):
    checks.append((name, bool(ok), detail))

V = '6.7.4'
m = read('AndroidManifest.xml')
ck('版本号 · Manifest', 'versionName="%s"' % V in m and 'versionCode="87"' in m)
ck('版本号 · build.sh', 'VER="${VER:-%s}"' % V in read('build.sh'))
ck('版本号 · README', V in read('README.md'))
uas = ['src/net/lyu323/unified/mef/MefNet.java',
       'src/net/lyu323/unified/sakura/SakuraNet.java',
       'src/net/lyu323/unified/engine/OpenFrpApi.java']
ck('UA 全部同步', all('UnifiedLauncher/%s' % V in read(p) for p in uas))

reg = read('src/net/lyu323/unified/engine/EngineRegistry.java')
ids = re.findall(r'new E\("([A-Z]+)"', reg)
ck('引擎注册表 12 家', len(ids) == 12, str(ids))
ck('每家有独立内核名', reg.count('kernelSo') > 0 and len(set(re.findall(r'"(lib[a-z0-9]+\.so)"', reg))) == 12)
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
ck('发布脚本识别 100MB 上限', '95000000' in read('scripts/publish_release.sh') and 'releases/split' in read('scripts/publish_release.sh'))
ck('固定证书重签与门禁', 'signing/verify_signature.sh' in wf and 'unified.jks.base64' in wf)

cl = read('CHANGELOG.md').split('## v6.7.3')[1].split('## v6.7.2')[0]
ck('三段式日志', all(x in cl for x in ['### 更新', '### Bug 修复', '### 优化']))


# ---- v6.6.3 全量日志 ----
lp = read('src/net/lyu323/unified/LogPulse.java')
feed_body = lp.split('public static synchronized String feed', 1)[1].split('public static synchronized String drain', 1)[0]
ck('LogPulse 全量不丢条', '任何一条都不丢弃' in lp
   and 'return out.toString();' in feed_body
   and 'return "";' not in feed_body.replace('if (msg == null) return "";', ''))
ck('静态资源只标记不吞', 'CAT_ACCESS' in lp and 'quiet(msg) ? CAT_ACCESS' in lp)
ck('重复只计数不合并', '同类第 ' in lp and '替换' not in lp.split('StringBuilder out')[1].split('return out')[0])
ck('日志读取不截断', 'int cap = 20000;' in act and 'raw.size() - cap' in act)
ck('简洁模式改为异常过滤', '"ERROR".equals(lv) || "WARN".equals(lv)' in act)
ck('日志页全量按帧追加', 'final int last = 0;' in act and 'idx[0] - 39' in act)
ck('日志卡正文不截断', 'setMaxLines(6)' not in act)
ck('优先采用行首真实级别', 'String lv = m.group(2);' in act and 'if ("INFO".equals(l.level)) l.level = levelOf(s);' in act)
ck('内核原文带时间级别模块', 'EngineRegistry.label(s.eng) + "内核  "' in gk and 'yyyy/MM/dd HH:mm:ss' in gk)
ck('内核退出掉线原因链', '退出码 ' in gk and '连续失败 ' in gk and '最后原文 ' in gk and '中文归因' in gk)
ck('链路状态跃迁逐条记录', 'lastLinkState' in act and '链路状态变化' in act)
ck('内核日志裁剪放宽', '8000000L' in read('src/net/lyu323/unified/sakura/SakuraKernel.java')
   and 'ls.size() - 50000' in read('src/net/lyu323/unified/sakura/SakuraKernel.java'))
ck('樱花日志真实级别', 'ts + "  " + lv + "  樱花内核' in read('src/net/lyu323/unified/sakura/SakuraKernel.java'))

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

# ---- v6.7.0 自托管引擎与开源边界 ----
sh = read('src/net/lyu323/unified/engine/SelfHosted.java')
ck('自托管适配器 6 家', sh.count('new Spec("') == 6, str(sh.count('new Spec("')))
ck('适配器含许可与仓库', all(x in sh for x in ['Apache-2.0','MIT','rathole-org/rathole','CharlesNg35/burrow']))
ck('适配器声明三 ABI 资产', 'public final String[] assets' in sh and 'allAssets' in sh)
ck('适配器生成配置与 argv', 'configText' in sh and 'writeConfig' in sh and 'String[] argv' in sh)
ck('适配器互斥启动', 'stopOthers' in sh and 'GenericKernel.stop(id)' in sh)
ck('注册表声明 6 家新引擎', all(('new E("%s"' % e) in reg for e in ['RTH','CHS','BOR','GST','ZRK','BUR']))
ck('矩阵原因区分上游与 CI', '官方未发布' in km and '未注入（CI 按 release 资产补齐）' in km)
ck('参数表单走适配器', 'SelfHosted.fields(eng)' in act)
ck('启动分派走适配器', 'SelfHosted.stopOthers(eng)' in act and 'SelfHosted.argv(this, eng)' in act)
ck('设置页许可折叠', 'setLicenseExpanded' in act and 'SelfHosted.attribution' in act)
ck('许可边界文档', all(x in read('THIRD_PARTY.md') for x in ['GPL-3.0','AGPL-3.0','NOASSERTION','不静态链接']))
ck('工作流 YAML 可解析', __import__('yaml').safe_load(read('.github/workflows/release.yml')) is not None)
ck('CI 注入自托管官方资产', 'sh_stage' in wf and 'rathole-org/rathole/releases/download' in wf
   and 'zrok_2.0.12_linux_arm64.tar.gz' in wf and '7f454c46' in wf)
ck('CI 体积上限', '480' in wf and 'du -sm inject/lib' in wf)
ck('CI 清理新内核条目', "'lib/*/libburrow.so'" in wf and 'zip -q -d' in wf)
ck('体积策略如实标注', '体积策略只注入 arm64' in km and '体积策略只注入 arm64' in sh)
ck('未收拢清单按许可边界', '许可边界' in km and km.count('new External(') == 6)

# ---- v6.7.1 液态玻璃层级规范 ----
lg = read('src/net/lyu323/unified/ui/LiquidGlass.java')
ck('署名与开源边界', all(x in lg for x in
   ['Kyant0/AndroidLiquidGlass', 'Apache-2.0', '未引入', '零分配自绘']))
ck('上游参数对齐', all(x in lg for x in
   ['CONTAINER_ALPHA = 0.4f', 'BLUR_DP = 8f', 'LENS_DP = 24f',
    'SPRING_STIFFNESS = 300f', 'TAB_SCALE = 1.2f', 'HIGHLIGHT_ALPHA = 0x70']))
draw_body = lg.split('protected void onDraw', 1)[1].split('cv.restoreToCount(save);', 1)[0]
ck('onDraw 零分配', 'new ' not in draw_body.replace('new float', ''))
ck('效果随按压进度渐显', all(x in lg for x in
   ['mPress', 'setPress(', 'setLensFraction(', 'chromatic aberration']))
ck('弹簧数值积分', '半隐式欧拉' in lg and 'h.post(tick)' in lg)
ck('胶囊内裁剪不盖内容', 'cv.clipPath(mClip)' in lg)
gd = read('src/net/lyu323/unified/GlassDock.java')
ck('底栏容器与透镜接入', 'LiquidGlass.container(c)' in gd and 'LiquidGlass.attach(c, dock)' in gd)
ck('按压不消费触摸', 'return false;' in lg and 'setClickable(false)' in lg)
nb = read('src/net/lyu323/unified/NavBar.java')
ck('tab 与选中块接弹簧', 'LiquidGlass.bindPress' in nb and 'setLensFraction' in nb)
ck('主玻璃参数收口', all(x in act for x in
   ['LiquidGlass.EDGE_PX', 'LiquidGlass.chromaticColors(c)',
    'LiquidGlass.LENS_DP', 'LiquidGlass.HIGHLIGHT_ALPHA']))
ck('登录胶囊弹簧回弹', 'LiquidGlass.Spring' in act and 'loginPress' in act)
ck('许可登记参考项目', 'Kyant0/AndroidLiquidGlass' in read('THIRD_PARTY.md')
   and '不引入其源码' in read('THIRD_PARTY.md'))

# ---- v6.7.2 AI 功能 ----
ae = read('src/net/lyu323/unified/ai/AiEngine.java')
ap = read('src/net/lyu323/unified/ai/AiPanel.java')
ck('四种形态统一入口', all(x in ae for x in
   ['MODE_LOCAL = 0', 'MODE_CLOUD = 1', 'MODE_OLLAMA = 2', 'MODE_NODE = 3',
    'public static void ask(', 'interface Callback']))
ck('本地排障读日志不联网', 'tailLogs(c, 360)' in ae and 'RULES' in ae
   and '完全不联网' in ae)
ck('云端 OpenAI 兼容', '/chat/completions' in ae and 'Bearer ' in ae
   and 'Authorization' in ae)
ck('本机 ollama 与回退', '/api/chat' in ae and '/v1/chat/completions' in ae
   and '127.0.0.1' in ae)
ck('选节点只给草稿', 'nodeinfo_cache' in ae and '不落盘、不执行' in ae
   and 'draft(eng)' in ae)
ck('请求体 JSON 转义', 'static String js(' in ae and '\\\\n' in ae)
log_body = ap.split('private void log(String msg)', 1)[1].split('private String clip', 1)[0]
ck('密钥不落日志', '不写日志' in ae and 'cloud_key' not in log_body
   and '日志只记形态名与长度' in ap)
ck('功能页接 AI 面板', all(x in act for x in
   ['new net.lyu323.unified.ai.AiPanel(this)', 'ai.assistant()']))
ck('第三格恢复未知占位', 'renderComingSoon' in act and '正在开发中' in act
   and '敬请期待' in act and 'if (toolsTab == 2) { renderComingSoon(page); return; }' in act)
ck('分段标签回未知', '"AI 助手", "未知"' in act and '"内置网站", "AI 助手"' in act
   and 'AI 设置' not in act)
ck('AI 面板四形态 UI', all(x in ap for x in
   ['AiEngine.MODE_NAMES', 'hintOf(', 'setHint(', '"运行"', '复制结果']))
ck('AI 面板配置表单', all(x in ap for x in
   ['cloud_base', 'cloud_key', 'cloud_model', 'ollama_port', 'ollama_model'])
   and 'AiEngine.setCfg(c,' in ap and 'AiEngine.cfg(c,' in ap)
ck('AI 日志脱敏', '不记密钥' in ap and 'LogPulse.feed' in ap
   and '问题长度' in ap)
ck('AI 后台线程', 'new Thread' in ap and 'ai-ask' in ap and 'Handler' in ap)

# ---- v6.7.3 明文修复与 AI 设置内收 ----
ck('云端明文自动升级 HTTPS', 'url.toLowerCase().startsWith("http://")' in ae
   and '"https://" + url.substring("http://".length())' in ae and 'boolean upgraded' in ae)
ck('回环明文不被误伤', '"http://127.0.0.1"' in ae and '"http://localhost"' in ae)
ck('TLS/域名失败可读', 'SSLException' in ae and 'UnknownHostException' in ae
   and 'HTTPS 握手失败' in ae and '域名解析失败' in ae)
ck('保存时纠正明文地址', '明文地址已升级 HTTPS' in ap and '已自动改为 https' in ap)
ck('连接配置收进 AI 助手', 'configSection()' in ap and 'root.addView(configSection(), lp(12))' in ap
   and 'public View settings()' not in ap)
ck('折叠默认收起', 'body.setVisibility(View.GONE)' in ap and '连接配置  ⌄' in ap
   and 'setVisibility(open ? View.VISIBLE : View.GONE)' in ap)
ck('失败不报完成', 'boolean bad = r.startsWith("执行失败")' in ap
   and '(bad ? "未完成 · " : "完成 · ")' in ap)
ck('选节点引擎白名单', 'String[] known = {"SELF", "CHM", "MEF", "SAK", "OFR", "CFD"}' in ae)
ck('本机模型两条失败原因', '/api/chat：' in ae and '/v1/chat/completions：' in ae)
ck('发布说明三段式', all(x in read('RELEASE_NOTES.md') for x in
   ['## 更新', '## 优化', '## Bug 修复', 'versionCode 87']))

# ---- v6.7.4 工程治理：真机清单 / 内核校验 / 凭据扫描 ----
ck('三段式日志 · 本版', all(x in read('CHANGELOG.md').split('## v6.7.4')[1].split('## v6.7.3')[0]
   for x in ['### 更新', '### Bug 修复', '### 优化']))
tm = read('TESTING.md')
ck('真机清单入库', all(x in tm for x in
   ['静态核验 ≠ 运行核验', 'cloudflared 非 arm64', '覆盖安装后不掉登录',
    '看全部', '凭据轮换']))
ck('核查记录如实登记', '仍被活跃功能引用' in tm and '本版不动' in tm)
kmf = read('kernels.sha256')
ck('内核 sha256 清单 32 项', len([l for l in kmf.splitlines() if l and not l.startswith('#')]) == 32
   and 'lib/arm64-v8a/' in kmf and 'lib/x86_64/' in kmf)
vk = read('scripts/verify_kernels.py')
ck('内核双口径校验', all(x in vk for x in ['--libs', '--apk', 'MIN_KERNEL_BYTES', 'b\'\\x7fELF\'', 'DUP']))
ck('CI 注入后逐项核验', 'scripts/verify_kernels.py --apk' in read('.github/workflows/release.yml'))
ck('源码包排除分片', all("'releases/split/*'" in read(p) for p in
   ['.github/workflows/release.yml', 'scripts/publish_release.sh']))
ck('凭据残留扫描脚本', all(x in read('scripts/scan_secrets.py') for x in
   ['PATTERNS', 'WHITELIST', '疑似凭据残留']))

ok = sum(1 for _, v, _ in checks if v)
for n, v, d in checks:
    print(('  OK  ' if v else ' FAIL ') + n + (('  ' + d) if d and not v else ''))
print('\n%d/%d' % (ok, len(checks)))
sys.exit(0 if ok == len(checks) else 1)
