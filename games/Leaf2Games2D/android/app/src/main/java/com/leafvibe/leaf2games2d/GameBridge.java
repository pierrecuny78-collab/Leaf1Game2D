package com.leafvibe.leaf2games2d;
final class GameBridge {
 static { System.loadLibrary("leafgame"); }
 static native void nativeNewGame();
 static native void nativeMove(int dx,int dy);
 static native void nativeCollect();
 static native void nativeHatch();
 static native void nativeBattle();\n static native void nativeDungeon();\n static native void nativeEvent();
 static native void nativeRestore(String snapshot);
 static native String nativeSnapshot();
}
