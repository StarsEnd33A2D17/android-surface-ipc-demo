# Surface Service Player Demo

这个项目用于测试通过AIDL传递Surface的方式，在独立进程的Service中使用ExoPlayer (Media3)播放视频，并对比跨进程模式与本地集成模式的性能差异。

## 项目结构

- **app** - 主应用模块，包含MainActivity、UI和性能监控
- **player** - 播放器模块，包含在独立进程中运行的PlayerService

## 功能特性

### 双模式播放
- **Service跨进程模式** - 播放器运行在独立进程中，通过AIDL通信
- **Local本地集成模式** - 播放器直接在主进程中运行

### 性能监控与对比
- 实时监控CPU使用率、内存占用、线程数等性能指标
- 自动统计启动时间、平均性能、标准差等
- 智能对比两种模式的性能差异
- 生成详细的性能分析报告

## 架构说明

### 通过AIDL跨进程通信

1. **IPlayerService.aidl** - 定义了跨进程通信接口
   - `setSurface(Surface)` - 传递Surface给独立进程
   - `play(String)` - 播放视频
   - `pause()` / `stop()` / `release()` - 控制播放
   - `getProcessId()` - 获取Service进程ID
   - `registerCallback(IPlayerCallback)` - 注册回调监听

2. **IPlayerCallback.aidl** - 播放事件回调接口
   - `onFirstFrameRendered()` - 首帧渲染完成
   - `onPlaybackEnded()` - 播放自然结束

3. **PlayerService** - 运行在独立进程 `:player` 中
   - 使用ExoPlayer (Media3)进行视频播放
   - 接收来自主进程的Surface进行渲染
   - 通过回调通知播放事件

4. **性能监控架构**
   - `PerformanceMonitor` - 实时采集性能数据
   - `SystemMetricsCollector` - 收集系统级性能指标
   - `PerformanceMetricsManager` - 管理和分析性能数据
   - `PlaybackController` - 统一的播放控制和生命周期管理

## 使用说明

### 添加视频文件

将视频文件放置到以下位置：
```
app/src/main/res/raw/sample.mp4
```

### 构建和运行

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

### 功能测试

1. **模式切换** - 使用顶部RadioButton切换Service/Local模式
2. **播放控制** - Play/Pause/Stop按钮控制播放
3. **性能监控** - 实时查看性能指标，播放结束后查看对比报告
4. **进程验证** - 检查进程ID确认跨进程隔离是否生效

### 性能测试流程

1. 启动应用，默认为Service模式
2. 点击Play播放视频，观察性能指标
3. 播放完成或点击Stop停止
4. 切换到Local模式
5. 再次播放视频
6. 查看屏幕上显示的性能对比报告

## 性能指标说明

- **启动时间** - 从play调用到首帧渲染的时间
- **CPU使用率** - 应用进程的CPU占用百分比
- **内存PSS** - 进程实际物理内存占用（Proportional Set Size）
- **线程数** - 应用进程的线程总数
- **进程ID** - 用于验证进程隔离

## 技术要点

### Surface跨进程传递
Android允许通过Binder传递Surface对象，实现跨进程渲染：
```
// AIDL接口
void setSurface(in Surface surface);

// Service端接收
override fun setSurface(surface: Surface?) {
    exoPlayer?.setVideoSurface(surface)
}
```

### 播放结束自动停止采样
监听ExoPlayer的播放状态，当播放自然结束时自动停止性能采样：
```kotlin
override fun onPlaybackStateChanged(playbackState: Int) {
    if (playbackState == Player.STATE_ENDED) {
        stopMonitoring()
    }
}
```

### 独立进程配置
在AndroidManifest.xml中配置Service运行在独立进程：
```xml
<service
    android:name=".PlayerService"
    android:process=":player"
    android:exported="false" />
```

## 注意事项

1. 视频文件需要放在`app/src/main/res/raw/`目录下
2. Service进程会占用额外内存，这是正常现象
3. 跨进程通信有一定性能开销，适合需要进程隔离的场景
4. 性能数据受设备性能和系统状态影响，建议多次测试取平均值

## License

此项目仅用于技术演示和学习目的。
