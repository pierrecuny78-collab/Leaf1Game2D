package com.leafvibe.leaf2games2d;
final class GameBridge {
    static { System.loadLibrary("leafgame"); }
    static native void nativeMove(int dx, int dy);
    static native void nativeCollect();
    static native String nativeSnapshot();
}
