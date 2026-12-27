# EarCapture · 听筒内录

手机外放扬声器损坏、听筒还能用时，可以尝试用听筒临时听视频、音乐或游戏声音。最初为 vivo Y200i 的应急需求开发。支持 Android 12 及以上，无需 Root、Shizuku、ADB 或电脑。

**[下载 Android 安装包](https://github.com/LiYH2008/EarCapture/releases/download/v0.1/EarCapture.apk)** · [版本说明](https://github.com/LiYH2008/EarCapture/releases/tag/v0.1)

> 实验版，尚未在 Y200i 真机验证。无法彻底禁用扬声器，切换设备时可能短暂外放。若损坏的扬声器会发出刺耳杂音，请先用耳机应急。

## 快速使用

1. 退出其他音频路由工具，暂停播放，把**媒体音量调到 0**。测试时手机先远离耳朵。
2. 打开「听筒内录」，点击「授权并检测」，允许录音和系统共享请求。
3. 切到目标应用播放一段普通视频，再于 15 秒内返回查看信号。检测阶段没有回放声音。
4. 显示已检测到信号后，点击「启用听筒回放」，再回到视频。保持媒体音量为 0。
5. 用完从通知或主界面停止内录。先暂停原应用，再按需恢复媒体音量。

## 听不到声音？

| 现象 | 处理方法 |
| --- | --- |
| 无法确认听筒输出 | 断开蓝牙和有线耳机，结束通话，退出其他路由工具后再试 |
| 一直没有内录信号 | 换一个允许内录的播放器测试。部分系统会同时静音内录，若仍无信号请停止使用 |
| 回放中断 | 检查媒体音量、通信模式和输出设备是否改变，确认系统共享仍在运行 |
| 有延迟 | 内录和回放都需要缓冲，音画可能不同步 |

## 原理与权限

使用 [Android AudioPlaybackCapture](https://developer.android.com/media/platform/av-capture) 捕获允许内录的媒体、游戏和未分类音频，混合为单声道，再用通信类型的 AudioTrack 请求听筒输出。应用检查媒体音量、通信模式和系统报告的输出设备，发现异常时停止。系统改道和应用检测之间可能存在时间差。

不接管通话、闹钟、铃声或通知。无法绕过其他应用的内录限制。系统录音和共享授权用于获取内部音频，程序不采集麦克风或屏幕画面，不保存音频，没有联网权限。前台服务通知提供停止入口。

## 本地构建

Windows PowerShell，JDK 17 或以上，Android SDK Platform 35 和 Build Tools 35。请将路径替换为本机安装位置。

~~~powershell
./src/build.ps1 -Jdk 'C:\jdk-17' -BuildTools 'C:\Android\Sdk\build-tools\35.0.0' -AndroidJar 'C:\Android\Sdk\platforms\android-35\android.jar'
~~~

输出为 outputs/EarCapture.apk。脚本在本地生成调试签名，使用不同签名构建的 APK 不能直接覆盖安装。

反馈时请附机型、系统版本、播放器名称及检测提示，无需提供私人音视频。
