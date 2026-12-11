## 第二十五步：统一壳移除 Cpolar，改为纯 CHM 单引擎

**此后 Cpolar 单包与统一壳内 CPO 侧均停止更新，不再发布新版本。**

### 删除范围（全部清除）
- `src/net/lyu323/unified/cpo/` 整个包（40 个类）：CpolarService / CpolarConfig / CpolarUrls / CpolarApi / CpolarOfficial / CpolarKernel / BootReceiver / CpolarTile / ApkProvider 等
- APK 内 `lib/arm64-v8a/libcpolar.so`、`lib/armeabi-v7a/libcpolar.so` 两个内核二进制
- Manifest 里 6 个 CPO 组件（Activity / Service / Provider / 2 Receiver / Tile）与 `cpo_app_name` 字符串资源
- 主界面 171 处 CPO 引用：CPO 卡、CPO 登录分组、CPO 详情分支、CPO 启停/配置/通知/自启/凭据字段、CPO 官方信息弹窗、社区 Cpolar 入口
- 顶层类里的 CPO 分支：BuildInfo / LiveState / PublicUrl / VersionScan / SplashStage / CredVault / VersionHistory / EnginePanel
- 构建脚本里的 CPO 内核打包逻辑

### 保留（CHM 侧与通用功能一个没动）
ChmlFrp 登录（OAuth / 自动续期 / 凭据保险箱）、隧道/节点/日志/我的/设置、功能页三段导航、内置网站（模板/编辑/上传/下载站/绑定隧道）、社区帖子广场/我的/发现、GitHub 后端 API、链路真相、多 Host 探活、ROM 保活引导、单隧道单通知、检查更新、联系作者 QQ、底部六页 Dock。

### 实测结果
- APK 30,591,764 → **16,906,810 字节**（少 13.7 MB，即两个 cpolar 内核）
- 组件 13 → 7，权限 8 项不变，证书不变，包名不变
- dex / Manifest / resources / 全部受控条目：**零 cpo/cpolar 字符串**
- 源码 .java、res、AndroidManifest.xml、build.sh：**零 cpo/cpolar**
- libfrpc.so 三个 ABI 全部保留（第三方闭源内核，内部 `DCPOP` / `scpolint` 等是 Go 运行时的偶然字节串，与 Cpolar 无关，未改动）

### 边界
- libfrpc.so 是第三方二进制，未做任何字节修改；改动会破坏 CHM 内核。
- 版本历史类 `VersionHistory` 里含 cpo 的历史条目已删除；仓库历史提交不受 API 重写影响。
- **未做联网真机回归**：装上请确认 CHM 登录、隧道启停、内置网站、社区都正常。
