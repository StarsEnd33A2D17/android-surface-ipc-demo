package dev.starsend.demo.player;

interface IPlayerCallback {
    void onFirstFrameRendered();
    void onPlaybackEnded();
    void onVideoSizeChanged(int width, int height);
}
