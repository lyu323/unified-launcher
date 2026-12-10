/**
 * 【新手导读 · chm 包】ChmlFrp 控制台，原样搬进合体 APK 的一整套独立代码。
 *
 * 这个包原本是一个独立 App（包名 net.lyu323.chmlfrp）。合体时只改了包名，
 * 界面、配置、令牌、日志、通知 ID 全部保留，所以老用户覆盖安装后数据不丢。
 *
 * 几个最常改的文件：
 * <ul>
 *   <li>{@link net.lyu323.unified.chm.MainActivity} —— 四页 UI 与所有按钮回调</li>
 *   <li>{@link net.lyu323.unified.chm.FrpService} —— 前台服务，用 ProcessBuilder 跑内核</li>
 *   <li>{@link net.lyu323.unified.chm.EngineInfo} —— 版本号与能力清单（新增）</li>
 *   <li>{@link net.lyu323.unified.chm.Ui} —— 纯代码画的组件与 21 套主题色板</li>
 * </ul>
 *
 * 注意：这里所有 SharedPreferences、日志文件、通知渠道都和 cpo 包互相隔离，
 * 两个引擎可以同时运行，互不干扰。
 */
package net.lyu323.unified.chm;
