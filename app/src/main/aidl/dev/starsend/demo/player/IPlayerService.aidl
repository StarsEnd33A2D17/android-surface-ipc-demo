package dev.starsend.demo.player;

import android.view.Surface;

interface IPlayerService {
    void setSurface(in Surface surface);
    void play(String videoPath);
    void pause();
    void stop();
    void release();
}
