//! 统一隧道启动器 · Rust 核心逻辑层
//!
//! 从 Java 层迁移过来的纯函数：主题派色 / 撞色避让 / Lattice 签名 /
//! 节点四源合并 / 内核输出归因 / 端口校验。无第三方依赖，便于交叉编译到 Android。

/// 16 套主题：背景 / 卡片 / 正文 / 次要 / 分隔线 / 强调色（与 Theme.SETS 逐值一致）
pub const SETS: [[i32; 6]; 16] = [
    [(0xFFFDF3F5u32 as i32), (0xFFFFFFFFu32 as i32), (0xFF2E2429u32 as i32), (0xFF8E7D84u32 as i32), (0xFFF0E1E6u32 as i32), (0xFFB8657Cu32 as i32)],
    [(0xFFF0F5FCu32 as i32), (0xFFFFFFFFu32 as i32), (0xFF22303Fu32 as i32), (0xFF7C8CA0u32 as i32), (0xFFDDE7F3u32 as i32), (0xFF4A7FC1u32 as i32)],
    [(0xFF12151Bu32 as i32), (0xFF1E242Eu32 as i32), (0xFFE8EDF5u32 as i32), (0xFF8D9AAEu32 as i32), (0xFF2C3542u32 as i32), (0xFFC98BA3u32 as i32)],
    [(0xFFF0FAF6u32 as i32), (0xFFFFFFFFu32 as i32), (0xFF22382Fu32 as i32), (0xFF7C9A8Cu32 as i32), (0xFFDDF2E8u32 as i32), (0xFF3E9B76u32 as i32)],
    [(0xFFFDF5EEu32 as i32), (0xFFFFFFFFu32 as i32), (0xFF3A2E26u32 as i32), (0xFF9A8576u32 as i32), (0xFFF2E4D6u32 as i32), (0xFFD07A45u32 as i32)],
    [(0xFFEFF7FFu32 as i32), (0xFFFFFFFFu32 as i32), (0xFF223349u32 as i32), (0xFF7C90A8u32 as i32), (0xFFD9E8F8u32 as i32), (0xFF3E8FD6u32 as i32)],
    [(0xFFF7F3FFu32 as i32), (0xFFFFFFFFu32 as i32), (0xFF322A45u32 as i32), (0xFF8F83A8u32 as i32), (0xFFE7DDF6u32 as i32), (0xFF8B6BD9u32 as i32)],
    [(0xFFF3F5F8u32 as i32), (0xFFFFFFFFu32 as i32), (0xFF2B333Du32 as i32), (0xFF808B98u32 as i32), (0xFFE1E6ECu32 as i32), (0xFF5C6B7Au32 as i32)],
    [(0xFFF5FAEEu32 as i32), (0xFFFFFFFFu32 as i32), (0xFF2C3823u32 as i32), (0xFF879877u32 as i32), (0xFFE3EFD5u32 as i32), (0xFF6FA83Au32 as i32)],
    [(0xFFFFF2F0u32 as i32), (0xFFFFFFFFu32 as i32), (0xFF3D2A28u32 as i32), (0xFFA08683u32 as i32), (0xFFF6E0DDu32 as i32), (0xFFE0685Eu32 as i32)],
    [(0xFFEDF8F9u32 as i32), (0xFFFFFFFFu32 as i32), (0xFF1F3A3Du32 as i32), (0xFF76979Au32 as i32), (0xFFD6EBECu32 as i32), (0xFF228C97u32 as i32)],
    [(0xFFFCF4F3u32 as i32), (0xFFFFFFFFu32 as i32), (0xFF3B2B2Fu32 as i32), (0xFF9A838Au32 as i32), (0xFFF0E0DFu32 as i32), (0xFFC08088u32 as i32)],
    [(0xFFF9F5EFu32 as i32), (0xFFFFFFFFu32 as i32), (0xFF382F27u32 as i32), (0xFF948675u32 as i32), (0xFFEBE1D3u32 as i32), (0xFF9A7450u32 as i32)],
    [(0xFF101A2Bu32 as i32), (0xFF1B2740u32 as i32), (0xFFE9F0FFu32 as i32), (0xFF93A4C0u32 as i32), (0xFF2A3A57u32 as i32), (0xFF6FA8FFu32 as i32)],
    [(0xFFFCFAEBu32 as i32), (0xFFFFFFFFu32 as i32), (0xFF3A3520u32 as i32), (0xFF968D63u32 as i32), (0xFFEFE9C9u32 as i32), (0xFFC9A227u32 as i32)],
    [(0xFFF7FAFCu32 as i32), (0xFFFFFFFFu32 as i32), (0xFF283845u32 as i32), (0xFF8296A5u32 as i32), (0xFFE1EDF3u32 as i32), (0xFF6E93B0u32 as i32)],
];

pub const OK: i32 = (0xFF3E9B6Cu32 as i32);
pub const ERR: i32 = (0xFFCC5566u32 as i32);
pub const INFO: i32 = (0xFF5B8DEFu32 as i32);
pub const WARN: i32 = (0xFFD98B3Au32 as i32);
pub const CHM: i32 = (0xFF4A7FC1u32 as i32);
pub const MEF: i32 = (0xFF8B6BD9u32 as i32);
pub const PANEL: i32 = (0xFF1E8A6Eu32 as i32);

/// RGB 线性插值（与 Java Theme.mix 一致）
pub fn mix(a: i32, b: i32, t: f32) -> i32 {
    let t = t.clamp(0.0, 1.0);
    let ch = |shift: i32| -> i32 {
        let x = ((a >> shift) & 255) as f32;
        let y = ((b >> shift) & 255) as f32;
        (x * (1.0 - t) + y * t) as i32
    };
    (0xFF000000u32 as i32) | (ch(16) << 16) | (ch(8) << 8) | ch(0)
}

/// 加权 RGB 色距（0.30 R / 0.59 G / 0.11 B）
pub fn dist(a: i32, b: i32) -> i32 {
    let r = ((a >> 16) & 255) - ((b >> 16) & 255);
    let g = ((a >> 8) & 255) - ((b >> 8) & 255);
    let bl = (a & 255) - (b & 255);
    (0.30 * (r * r) as f64 + 0.59 * (g * g) as f64 + 0.11 * (bl * bl) as f64).sqrt() as i32
}

/// 撞色避让：候选色与强调色色距 <110 就往后挑，全撞则取互补色
pub fn pick(accent: i32, candidates: &[i32]) -> i32 {
    for &c in candidates {
        if dist(c, accent) >= 110 {
            return c;
        }
    }
    (0xFF000000u32 as i32)
        | ((255 - ((accent >> 16) & 255)) << 16)
        | ((255 - ((accent >> 8) & 255)) << 8)
        | (255 - (accent & 255))
}

/// 完整色板，25 个槽位（索引约定见 lib.rs 的 slot 注释）
pub fn palette(id: i32) -> [i32; 25] {
    let id = id.clamp(0, SETS.len() as i32 - 1) as usize;
    let a = SETS[id];
    let mut p = [0i32; 25];
    let (bg, card, text, muted, line, accent) = (a[0], a[1], a[2], a[3], a[4], a[5]);
    let dark_skin = (bg & (0x00FFFFFFu32 as i32)) < 0x404040;
    p[0] = bg;
    p[1] = card;
    p[2] = text;
    p[3] = muted;
    p[4] = line;
    p[5] = accent;
    p[6] = mix(accent, card, 0.80);
    p[7] = mix(accent, card, 0.90);
    p[8] = mix(accent, card, 0.93);
    p[9] = mix(accent, card, 0.96);
    p[10] = mix(accent, text, if dark_skin { 0.12 } else { 0.20 });
    p[11] = if dark_skin { mix(card, text, 0.08) } else { mix(text, (0xFF101010u32 as i32), 0.35) };
    p[12] = if dark_skin { card } else { (0xFFFFFFFFu32 as i32) };
    p[13] = bg & (0x00FFFFFFu32 as i32);
    p[14] = p[6];
    p[15] = (0xFFFFFFFFu32 as i32);
    p[16] = mix(text, muted, 0.45);
    p[17] = pick(accent, &[OK, (0xFF2E86C1u32 as i32), (0xFF6D5BD0u32 as i32), (0xFF1C7A8Cu32 as i32)]);
    p[18] = pick(accent, &[ERR, (0xFFB23A6Bu32 as i32), (0xFFD2465Au32 as i32), (0xFF8B4AC4u32 as i32)]);
    p[19] = pick(accent, &[INFO, (0xFF2E86C1u32 as i32), (0xFF7A5BD0u32 as i32), (0xFF1C8C9Bu32 as i32)]);
    p[20] = pick(accent, &[WARN, (0xFFB4762Eu32 as i32), (0xFFA8578Bu32 as i32), (0xFF7C8B2Eu32 as i32)]);
    p[21] = pick(accent, &[CHM, (0xFF2E7BB8u32 as i32), (0xFF5B6FD0u32 as i32), (0xFF2C7E91u32 as i32)]);
    p[22] = pick(accent, &[MEF, (0xFF9B59B6u32 as i32), (0xFFB0568Cu32 as i32), (0xFF5067C9u32 as i32)]);
    p[23] = pick(accent, &[PANEL, (0xFF1E6E9Cu32 as i32), (0xFF7A4EA8u32 as i32), (0xFF2A6F76u32 as i32)]);
    p[24] = if dark_skin { 1 } else { 0 };
    p
}

/// FNV-1a 64，Lattice 数据签名短路用的稳定哈希
pub fn fnv1a64(s: &str) -> i64 {
    let mut h: u64 = 0xcbf29ce484222325;
    for b in s.as_bytes() {
        h ^= *b as u64;
        h = h.wrapping_mul(0x100000001b3);
    }
    h as i64
}

/// 节点四源合并：每行 `nodeId|...`，按 nodeId 取并集
pub fn node_union_count(sources: &[&str]) -> usize {
    let mut ids: Vec<&str> = Vec::new();
    for src in sources {
        for line in src.lines() {
            let id = line.split('|').next().unwrap_or("").trim();
            if !id.is_empty() && !ids.contains(&id) {
                ids.push(id);
            }
        }
    }
    ids.len()
}

/// 端口校验：仅允许 1024–65535 的高位端口（无 root）
pub fn port_check(port: i32) -> i32 {
    if (1024..=65535).contains(&port) { 0 } else { 1 }
}

/// 内核/接口输出归因码
pub fn diagnose(line: &str) -> i32 {
    let s = line.to_ascii_lowercase();
    let has = |k: &str| s.contains(k);
    if has("start error") || has("proxy already exists") || has("already in use") { return 1; }
    if has("cannot link") || has("library not found") || has("not found") { return 2; }
    if has("permission denied") || has("error=13") { return 3; }
    if has("connection write timeout") || has("dial tcp") || has("i/o timeout") { return 4; }
    if has(" 503") || has("http 503") || has("service unavailable") { return 5; }
    if has("401") || has("unauthorized") || has("token") && has("invalid") { return 6; }
    if has("415") || has("unsupported media type") { return 7; }
    if has(" 400") || has("bad request") { return 8; }
    if has("captcha") || has("安全验证") || has("verification") { return 9; }
    if has("mysql") || has("mariadb") && has("initialize") { return 10; }
    if has("w^X") || has("16kb") || has("page size") { return 11; }
    0
}

pub fn reason(code: i32) -> &'static str {
    match code {
        1 => "隧道已被服务端拒绝启动：同一条隧道可能已在别的客户端运行",
        2 => "内核依赖库缺失或 ABI 不匹配",
        3 => "进程被拒绝执行：二进制不在 nativeLibraryDir 或 SELinux W^X 限制",
        4 => "连不上节点：网络抖动、节点过载或本机出站被拦",
        5 => "公网返回 503：隧道离线，节点找不到对应隧道",
        6 => "凭据失效：访问密钥或令牌不正确",
        7 => "接口不接受当前提交格式（415），需换 JSON/表单/URL 参数",
        8 => "请求被拒（400）：参数或配置格式不符合当前服务端版本",
        9 => "官网要求安全验证（邮箱验证码 / WebAuthn）",
        10 => "数据库数据目录未初始化",
        11 => "二进制页对齐不满足 16KB",
        _ => "暂未归类，请看日志原始输出",
    }
}

pub fn advice(code: i32) -> &'static str {
    match code {
        1 => "先停掉另一个客户端上的同名隧道，或用官方面板强制下线后重试",
        2 => "确认对应 ABI 的 .so 已打进 APK，并检查 LD_LIBRARY_PATH",
        3 => "二进制必须随 APK 装进 nativeLibraryDir，且为 PIE",
        4 => "切换网络或节点；保活看护会自动长间隔重连",
        5 => "先确认本机端口已起，再在面板/启动器里重启该隧道",
        6 => "去用户中心重新复制长期访问密钥，或在设置里重新授权",
        7 => "本版已自动回退四种提交形态，仍失败请走 OAuth 或粘贴令牌",
        8 => "优先使用官方 toml 配置；老内核才回落 INI",
        9 => "验证交给官网页面，完成后复制 usertoken 回 App 自动识别",
        10 => "初始化数据目录后再启动数据库服务",
        11 => "用 16KB 页对齐重编内核或重打包 APK",
        _ => "复制官方原文后在日志页查看原始输出",
    }
}

/// 内置自检：返回 (通过数, 总数)
pub fn selftest() -> (usize, usize) {
    let mut ok = 0;
    let mut total = 0;
    let check = |cond: bool, ok: &mut usize, total: &mut usize| {
        *total += 1;
        if cond { *ok += 1; }
    };
    check(SETS.len() == 16, &mut ok, &mut total);
    check(mix((0xFF000000u32 as i32), (0xFFFFFFFFu32 as i32), 0.5) == (0xFF7F7F7Fu32 as i32), &mut ok, &mut total);
    check(mix((0xFF3E9B76u32 as i32), (0xFFFFFFFFu32 as i32), 1.0) == (0xFFFFFFFFu32 as i32), &mut ok, &mut total);
    check(dist((0xFF000000u32 as i32), (0xFF000000u32 as i32)) == 0, &mut ok, &mut total);
    check(dist((0xFFFFFFFFu32 as i32), (0xFF000000u32 as i32)) > 200, &mut ok, &mut total);
    check(palette(3)[5] == (0xFF3E9B76u32 as i32), &mut ok, &mut total);
    check(palette(99)[5] == SETS[15][5], &mut ok, &mut total);
    // 薄荷绿主题下在线绿必须被避开
    check(palette(3)[17] != OK, &mut ok, &mut total);
    // 樱花粉与在线绿撞色，返回的状态色必须与强调色拉开距离
    check(palette(0)[17] != OK && palette(0)[24] == 0, &mut ok, &mut total);
    // 深色主题判定
    check(palette(2)[24] == 1 && palette(0)[24] == 0, &mut ok, &mut total);
    check(fnv1a64("") == 0xcbf29ce484222325u64 as i64, &mut ok, &mut total);
    check(fnv1a64("abc") != fnv1a64("abd"), &mut ok, &mut total);
    check(node_union_count(&["1|a\n2|b", "2|c\n3|d"]) == 3, &mut ok, &mut total);
    check(port_check(8080) == 0 && port_check(80) == 1, &mut ok, &mut total);
    check(diagnose("[W] start error: proxy already exists") == 1, &mut ok, &mut total);
    check(diagnose("HTTP 415 Unsupported Media Type") == 7, &mut ok, &mut total);
    check(diagnose("一切正常") == 0, &mut ok, &mut total);
    check(!reason(1).is_empty() && !advice(1).is_empty(), &mut ok, &mut total);
    (ok, total)
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn core_logic_all_pass() {
        let (ok, total) = selftest();
        assert_eq!(ok, total, "Rust 核心自检 {}/{}", ok, total);
    }
    #[test]
    fn palette_slots_stable() {
        for id in 0..16 {
            let p = palette(id);
            assert_eq!(p[5], SETS[id as usize][5]);
            assert_eq!(p[14], p[6]);
            assert!(p[17] != 0 && p[22] != 0);
        }
    }
}
