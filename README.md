# EarCapture · 扬声器损坏时的听筒应急工具

手机外放扬声器坏了、听筒还能用时，可以尝试以下两种方案。两个 APK 都支持 Android 12 及以上，无需 Root，可以同时安装，请分别运行。

| 版本与下载 | 工作方式 | vivo Y200i 实测情况 |
| --- | --- | --- |
| 第一版 [下载 Shizuku 路由版 APK](https://github.com/LiYH2008/EarCapture/releases/download/route-v0.2/EarTest-Shizuku-Routing-v0.2.apk) | 普通模式请求通信听筒，另提供可选的 Shizuku 路由模式 | 旧版报告回落扬声器，v0.2 后台修复待实测 |
| 第二版 [下载免 Shizuku 内录版 APK](https://github.com/LiYH2008/EarCapture/releases/download/v0.1-dual/EarCapture-NoShizuku-InternalCapture.apk) | 捕获内部音频并尝试从听筒回放，无需 Shizuku | **尚未实机测试** |

> 两版都无法保证完全阻止外放。测试时先降低音量，手机远离耳朵。若损坏的扬声器会发出刺耳杂音，请优先用耳机应急。

## 第一版 · 听筒测试 v0.2

普通模式使用循环静音通信音轨维持会话。Shizuku 模式每秒检查已设置的策略，偏好被清空时尝试补发。可能增加耗电。划掉最近任务不再主动停止服务。使用后请返回应用点「停止并恢复默认路由」，避免只停止监测而留下策略。

1. 打开「听筒测试」，点击「普通模式 · 请求通信听筒」，再播放短音检查媒体输出。通信输出显示听筒时，媒体仍可能走扬声器。
2. 若已启动 Shizuku，可先停止普通模式，再选择「仅切换媒体」，授权后再点一次。提交请求后仍需检查实际输出。
3. 「尝试切换多类声音」还会影响通知、铃声、系统音和闹钟，可能导致漏听。使用完务必在关闭 Shizuku、卸载或改用第二版之前点「停止并恢复默认路由」，确认恢复成功。

## 第二版 · 听筒内录（未实测）
1. 退出其他音频路由工具，暂停播放，把**媒体音量调到 0**。测试时手机先远离耳朵。
2. 打开「听筒内录」，点击「授权并检测」，允许录音和系统共享请求。
3. 切到目标应用播放一段普通视频，再于 15 秒内返回查看信号。检测阶段没有回放声音。
4. 显示已检测到信号后，点击「启用听筒回放」，再回到视频。保持媒体音量为 0。
5. 用完从通知或主界面停止内录。先暂停原应用，再按需恢复媒体音量。

### 听不到声音？

| 现象 | 处理方法 |
| --- | --- |
| 无法确认听筒输出 | 断开蓝牙和有线耳机，结束通话，退出其他路由工具后再试 |
| 一直没有内录信号 | 换一个允许内录的播放器测试。部分系统会同时静音内录，若仍无信号请停止使用 |
| 回放中断 | 检查媒体音量、通信模式和输出设备是否改变，确认系统共享仍在运行 |
| 有延迟 | 内录和回放都需要缓冲，音画可能不同步 |

### 内录原理与权限

使用 [Android AudioPlaybackCapture](https://developer.android.com/media/platform/av-capture) 捕获允许内录的媒体、游戏和未分类音频，混合为单声道，再用通信类型的 AudioTrack 请求听筒输出。应用检查媒体音量、通信模式和系统报告的输出设备，发现异常时停止。系统改道和应用检测之间可能存在时间差。

不接管通话、闹钟、铃声或通知。无法绕过其他应用的内录限制。系统录音和共享授权用于获取内部音频，程序不采集麦克风或屏幕画面，不保存音频，没有联网权限。前台服务通知提供停止入口。

## 本地构建

Windows PowerShell，JDK 17 或以上，Android SDK Platform 35 和 Build Tools 35。请将路径替换为本机安装位置。

~~~powershell
./src/build.ps1 -Jdk 'C:\jdk-17' -BuildTools 'C:\Android\Sdk\build-tools\35.0.0' -AndroidJar 'C:\Android\Sdk\platforms\android-35\android.jar'
~~~

以上命令构建第二版，输出为 outputs/EarCapture.apk。将 ./src/build.ps1 换成 ./route/build.ps1 即可构建第一版，输出为 outputs/EarTest.apk。第一版附带 [Shizuku API](https://github.com/RikkaApps/Shizuku-API) 13.1.5 的 api、aidl、provider 和 shared 组件，见 [MIT 许可证](route/Shizuku-LICENSE.txt)。脚本在本地生成调试签名，使用不同签名构建的 APK 不能直接覆盖安装。

反馈时请附机型、系统版本、播放器名称及检测提示，无需提供私人音视频。
