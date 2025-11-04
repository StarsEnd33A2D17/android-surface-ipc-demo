package dev.starsend.demo.player;

import android.view.Surface;
import dev.starsend.demo.player.IPlayerCallback;

interface IPlayerService {
    void setSurface(in Surface surface);
    void play(String videoPath);
    void pause();
    void stop();
    void release();
    boolean isPlaying();
    long getCurrentPosition();
    long getDuration();
    void registerCallback(IPlayerCallback callback);
    void unregisterCallback();
    int getProcessId();

    // Performance metrics from service process
    long getMemoryPss();
    long getMemoryPrivateDirty();
    int getThreadCount();
    float getCpuUsage();  // Service自己计算的CPU使用率

    // Initialize CPU time baseline for accurate measurement
    void seedCpuTimeBaseline();

    // Video dimensions
    int getVideoWidth();
    int getVideoHeight();
}
