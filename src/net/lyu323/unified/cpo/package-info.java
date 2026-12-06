/**
 * 【新手导读 · cpo 包】Cpolar 控制台，和 chm 包是同一套设计思路。
 *
 * 原本是独立 App（包名 net.lyu323.cpolar），合体后只改包名，功能原样保留。
 *
 * 几个最常改的文件：
 * <ul>
 *   <li>{@link net.lyu323.unified.cpo.MainActivity} —— 四页 UI 与所有按钮回调</li>
 *   <li>{@link net.lyu323.unified.cpo.CpolarService} —— 前台服务 / 守护重连 / 通知</li>
 *   <li>{@link net.lyu323.unified.cpo.EngineInfo} —— 版本号与能力清单（新增）</li>
 *   <li>{@link net.lyu323.unified.cpo.Ui} —— 组件与主题色板</li>
 * </ul>
 *
 * 已知限制：内置 libcpolar.so 是 2022 年官方 32 位 ARM 客户端（ELF32），
 * 纯 64 位系统无法直接执行。「内核体检」页会引导导入对应架构的新内核。
 */
package net.lyu323.unified.cpo;
