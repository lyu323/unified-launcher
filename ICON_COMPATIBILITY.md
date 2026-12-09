# 换图标后，如何确保应用兼容性（v4.0.4 图标重设计）

新图标不是「换一张 PNG」就完事。Android 的启动器图标在不同系统版本、不同 ROM、
不同形状裁切下走的是不同资源路径，少一层就可能在某台设备上回退成默认机器人图标，
或者被裁掉关键元素。v4.0.3 按四层处理。

## 1. 密度层：5 档 PNG

| 目录 | 尺寸 | 适用 dpi |
| --- | --- | --- |
| `mipmap-mdpi` | 48 | ~160 |
| `mipmap-hdpi` | 72 | ~240 |
| `mipmap-xhdpi` | 96 | ~320 |
| `mipmap-xxhdpi` | 144 | ~480 |
| `mipmap-xxxhdpi` | 192 | ~640 |

v4.0.4 改为 **1536px 超采样**（统一渐变光弧 / 60 格刻度环 / 26 层玻璃菱形），再一次性 LANCZOS 缩到 5 档，避免每档单独画导致的边缘锯齿与色差。
用 `mipmap-*` 而不是 `drawable-*`：启动器可能取比当前密度更大的一档去做动效缩放。

## 2. 形状层：方 + 圆两套

- `ic_launcher.png`：圆角方底（圆角半径 22.5%）
- `ic_launcher_round.png`：纯圆形裁切
- Manifest 同时声明 `android:icon` 与 `android:roundIcon`

只给方图时，部分 ROM（含 OriginOS / 三星 One UI）会用圆形遮罩硬裁，边缘光环会被切掉；
给两套后由启动器自己选。

## 3. 自适应层：SDK 26+

`res/mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml`：

```xml
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
```

关键处理：**前景只画图形、透明底，并把内容缩到画布中央 66% 安全区**。
自适应图标会被系统按圆形 /  squircles / 圆角方 / 浮层等形状裁切，并做视差动效，
外圈内容超出安全区就会被切掉。背景单独一层是纯渐变，不带图形，动效时不会露边。

## 4. 回退层：SDK 23–25

`minSdkVersion=23`。SDK < 26 不认 `adaptive-icon`，系统自动回退到
`mipmap-*` 里的静态 PNG。因此每个密度目录仍保留完整的 4 张静态图，
并且 `res/mipmap/ic_launcher.png` 这个历史路径也保留，任何残留引用都不会断。

## 5. 不改「应用身份」

图标属于资源，不属于身份。以下三项**全部保持不变**，所以是直接覆盖升级、数据全留：

- 包名 `net.lyu323.unified`
- 签名密钥（v4.0.0 以来同一把，v1/v2/v3 签名）
- `versionCode` 只递增（3 → 4），不回退、不改 applicationId

## 6. 实际验证方式

| 检查 | 命令 / 手段 | 期望 |
| --- | --- | --- |
| 资源编译 | `aapt2 compile --dir res` | 22 个图标资源全部通过，XML 无解析错 |
| 资源链接 | `aapt2 link --manifest AndroidManifest.xml` | `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round` 都能解析 |
| 清单核对 | `aapt dump badging UnifiedLauncher-v4.0.3.apk` | versionCode 4 / versionName 4.0.3 / application-label 正常 |
| APK 结构 | `zipfile.namelist()` | 5 个密度目录 ×4 PNG + 2 个 anydpi-v26 XML |
| 签名 | `apksigner verify --verbose` | v1 / v2 / v3 全 true，1 signer |
| 覆盖安装 | 同包名同签名直接装 | 不卸载、令牌 / 配置 / 主题保留 |

## 7. 已知不会覆盖的情况

- 某些极老第三方启动器只认 `drawable-*/ic_launcher`：会回退到系统默认图标，属启动器行为，App 侧无解；
- 桌面已经缓存旧图标：换图标后个别 ROM 需重启一次桌面才刷新，这是系统图标缓存，不是资源缺失；
- `vivo` 安装页的「未备案」提示与图标无关，是侧载 APK 的通用合规提示。



## 8. v4.0.4 图标重设计（用户反馈「不够美观细腻」）

| 元素 | 旧版 | v4.0.4 |
| --- | --- | --- |
| 画布 | 768px 超采样 | **1536px** 超采样 |
| 主环 | 两个纯色椭圆 + 白菱形 | **逐段插值的统一光弧**（青→蓝→紫闭环）+ 三层高斯底纹 |
| 细节 | 几个轨道点 | **60 格渐变刻度环** + 带独立底纹的轨道点 |
| 中心 | 双层平涂菱形 | **26 层内部渐变玻璃菱形** + 白色外描边 + 斜向高光 + 内阴影 + 顶点星芒 |
| 底 | 平涂渐变方底 | 对角渐变 + 中心径向微光 + 极细网格 + 内描边 |

四层兼容与「不改应用身份」的结论**完全不变**：5 密度、方圆两套、
adaptive 66% 安全区、SDK 23–25 静态回退、同包名同签名、versionCode 递增。
