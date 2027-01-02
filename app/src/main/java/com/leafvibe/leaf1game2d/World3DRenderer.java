package com.leafvibe.leaf1game2d;

import java.util.List;

/** Contrat commun rendu 3D : Filament PBR (17.0) ou repli OpenGL ES (16.0). */
public interface World3DRenderer {
    boolean isReady();
    void setActive(boolean on);
    void setVisibility(int visibility);
    void onResume();
    void onPause();
    void setScene(List<World3DGeometry.Entity> e, List<World3DGeometry.Pet> p,
                  int selected, int theme, int quality, boolean calm, int districts, int islandRing);
    void setAvatar(float x, float z);
    float avatarX();
    float avatarZ();
    void setDestination(float x, float z);
    void setJoystick(float x, float z);
    void orbit(float dx, float dy);
    void pan(float dx, float dy);
    void zoom(float factor);
    void recenter();
    String stats();
    float[] groundPoint(float sx, float sy);
    World3DGeometry.Entity pick(float sx, float sy);
}
