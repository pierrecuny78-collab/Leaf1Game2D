package com.leafvibe.leaf1game2d;

import android.content.Context;
import android.graphics.Color;
import android.opengl.Matrix;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.Surface;
import android.view.SurfaceView;

import com.google.android.filament.Box;
import com.google.android.filament.Camera;
import com.google.android.filament.Engine;
import com.google.android.filament.EntityManager;
import com.google.android.filament.Filament;
import com.google.android.filament.IndexBuffer;
import com.google.android.filament.IndirectLight;
import com.google.android.filament.LightManager;
import com.google.android.filament.Material;
import com.google.android.filament.MaterialInstance;
import com.google.android.filament.RenderableManager;
import com.google.android.filament.Renderer;
import com.google.android.filament.Scene;
import com.google.android.filament.SwapChain;
import com.google.android.filament.TransformManager;
import com.google.android.filament.VertexBuffer;
import com.google.android.filament.View;
import com.google.android.filament.Viewport;
import com.google.android.filament.android.UiHelper;
import com.google.android.filament.gltfio.Animator;
import com.google.android.filament.gltfio.AssetLoader;
import com.google.android.filament.gltfio.FilamentAsset;
import com.google.android.filament.gltfio.FilamentInstance;
import com.google.android.filament.gltfio.Gltfio;
import com.google.android.filament.gltfio.ResourceLoader;
import com.google.android.filament.gltfio.UbershaderProvider;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 30.0 partie B — raid principal en vraie 3D Filament (Castle Clash) :
 * territoire ennemi au sol (tablier du biome, plateforme compartimentée,
 * allées, zone de déploiement, socles/ombres/anneaux, décombres, impacts,
 * projectiles lumineux 3D) et pets GLB animés déployés par les cartes
 * (models/lineages/<lignée>-stage<N>.glb via gltfio, même pattern que
 * FilamentWorldView : AssetLoader + ResourceLoader + UbershaderProvider).
 * 47 bâtiments/murs/ferme/habitats/tours : modèles 3D détaillés
 * Models47 posés au sol (fondation y=0, empreinte, ombre de contact)
 * dans le mesh statique Filament, dégâts par paliers HP et décombres
 * 3D à la destruction ; parties animées (moulin, drapeaux, fumée)
 * dans la couche dynamique opaque bornée. L'overlay Canvas ne dessine
 * plus que barres de vie, noms et pets sans GLB.
 *
 * Animation racine procédurale (les GLB actuels sont mono-nœud sans rig) :
 * marche (bob + pitch + squash selon la vitesse réelle), flottement/vol
 * (hauteur + roulis), attaque au contact (lunging vers la cible déduit du
 * cooldown), tir (recul + cabrage, le projectile 3D part vers la cible).
 * Si un GLB riggé arrive un jour, son Animator glTF est joué en plus.
 *
 * Budget perf : max 12 pets GLB simultanés, instances gltfio poolées et
 * réutilisées par lignée+stade (géométrie partagée, max 24 instances),
 * 1 nouveau GLB chargé par frame au plus (le pet reste en sprite détouré
 * en attendant), sol statique reconstruit seulement au changement de
 * bataille, couche dynamique (ombres/effets/projectiles) en buffers
 * préalloués mis à jour sans réallocation d'entités.
 *
 * Démarrage sûr : le moteur n'est créé qu'à la première activation du raid
 * (jamais au lancement de l'app). Tout échec (moteur, matériau, GLB
 * absents en série, exception de frame) signale FailureListener et
 * MainActivity bascule sur Raid3DView sprites 29, puis Canvas secours.
 * La logique Raid25.Battle n'est pas modifiée : cette vue l'avance via
 * battle.update(dt) exactement comme Raid3DView le faisait, et un seul
 * des deux rendus est actif à la fois (MainActivity arbitre).
 */
public final class RaidFilamentView extends SurfaceView implements Choreographer.FrameCallback {
    public interface FailureListener { void onRaidFilamentFailed(Throwable t); }

    private static final int MAX_GLB_UNITS = 12;
    private static final int MAX_POOL_INSTANCES = 24;
    private static final int DYN_MAX_VERTS = 24000;
    /** cardArt 0..15 -> lignée GLB (cartes 8..15 = sorts, jamais déployées). */
    private static final String[] LINEAGE_BY_CARD = {
            "lunadragon",   // 0 Héros Dragon
            "pyrofang",     // 1 Héros Phénix (volant)
            "terragolem",   // 2 Golems Cristal
            "lunafox",      // 3 Meute Foudre
            "hydroserpent", // 4 Serpent Abysses (volant)
            "kryscrab",     // 5 Chevalier Engrenage
            "leafwyvern",   // 6 Canon-Dragon (siège)
            "luxlantern",   // 7 Forteresse volante (siège volant)
            "umbrastinger", "solfin", "sylstag", "voltwing",
            "terratortoise", "rubyspider", "umbrashark", "pyroape"};

    private final UiHelper uiHelper = new UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK);
    private FailureListener failureListener;
    private Engine engine; private Renderer renderer; private Scene scene;
    private View view; private Camera camera; private SwapChain swapChain;
    private Material matOpaque, matTransparent;
    private MaterialInstance instOpaque, instTransparent, instGlow;
    private int cameraEntity, sunEntity, fillEntity;
    private AssetLoader gltfLoader; private ResourceLoader gltfResources;
    private UbershaderProvider gltfMaterials;

    private Raid25.Battle battle;
    private boolean active = false, engineReady = false, failed = false;
    private boolean framePosted = false, renderedOnce = false, staticDirty = true;
    private Surface pendingSurface;
    private int surfaceW = 1, surfaceH = 1;
    private long lastFrame = 0;
    private float animTime = 0f;
    private int loadsThisFrame = 0, loadedAssetCount = 0;

    // 38 caméra Castle Clash : orbite 360° (yaw libre normalisé), inclinaison
    // large, zoom 20..74, pan relatif à l'angle, lissage cible->courant dans
    // la frame (aucun rebuild de scène au geste). Même modèle dans Raid3DView
    // pour que project()/groundPoint() concordent quel que soit le rendu.
    private float yaw = -0.62f, pitch = 0.84f, distance = 46f, panX = 0f, panZ = -2f;
    private float tYaw = yaw, tPitch = pitch, tDistance = distance, tPanX = panX, tPanZ = panZ;
    private static float wrapYaw(float a) {
        while (a > Math.PI) a -= (float) (2 * Math.PI);
        while (a < -Math.PI) a += (float) (2 * Math.PI);
        return a;
    }
    private static float clamp38(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private final float[] proj = new float[16], viewM = new float[16], mvp = new float[16];

    private static final class MeshHolder {
        int entity; VertexBuffer vb; IndexBuffer ib;
    }
    private MeshHolder staticOpaque, staticTransparent;
    private MeshHolder dynTransparent, dynGlow, dynOpaque47;
    private long buildingSig47 = Long.MIN_VALUE; private int staticRebuilds47 = 0;
    private ByteBuffer dynBufA, dynBufB;
    private final MeshBuilder dynTransBuilder = new MeshBuilder();
    private final MeshBuilder dynGlowBuilder = new MeshBuilder();
    private boolean dynFlip = false;

    private static final class AssetEntry {
        FilamentAsset asset;
        final List<FilamentInstance> free = new ArrayList<>();
        float normScale = 0.45f; // échelle pour une longueur modèle de 1
    }
    private static final class Slot {
        Raid25.Unit unit; String key; FilamentInstance instance;
        float yawDeg, prevX, prevZ, speedEst, phase, scaleBase;
        boolean placed;
    }
    private final Map<String, AssetEntry> assetsByKey = new HashMap<>();
    private final Set<String> failedKeys = new HashSet<>();
    private final IdentityHashMap<Raid25.Unit, Slot> slotByUnit = new IdentityHashMap<>();
    private int poolInstances = 0;

    public RaidFilamentView(Context context) {
        super(context);
        setVisibility(GONE);
        uiHelper.setRenderCallback(new UiHelper.RendererCallback() {
            @Override public void onNativeWindowChanged(Surface surface) {
                pendingSurface = surface;
                if (engineReady && !failed) createSwapChain();
            }
            @Override public void onDetachedFromSurface() {
                pendingSurface = null; renderedOnce = false;
                try {
                    if (swapChain != null) { engine.destroySwapChain(swapChain); swapChain = null; }
                } catch (Throwable ignored) {}
            }
            @Override public void onResized(int width, int height) {
                surfaceW = Math.max(1, width); surfaceH = Math.max(1, height);
                applyViewport();
                updateMvp();
            }
        });
        uiHelper.attachTo(this);
        updateMvp();
    }

    public void setFailureListener(FailureListener l) {
        failureListener = l;
        if (failed && l != null) post(() -> l.onRaidFilamentFailed(new IllegalStateException("Raid Filament indisponible")));
    }
    public boolean isReady() { return engineReady && !failed; }
    public boolean hasRendered() { return renderedOnce && swapChain != null; }
    public int glbUnitCount() { return hasRendered() ? slotByUnit.size() : 0; }
    /** Vrai si ce pet est dessiné en GLB 3D (sinon l'overlay le dessine en sprite). */
    public boolean isUnit3D(Raid25.Unit u) { return hasRendered() && slotByUnit.containsKey(u); }
    private volatile boolean petModeIA49 = true;
    /** 49 : mode IA = pets turnaround dessinés par l'overlay Canvas (même
     *  artwork que la fiche), aucun GLB procédural ; mode procédural = GLB 48. */
    public void setPetMode49(boolean ia) {
        if (petModeIA49 == ia) return;
        petModeIA49 = ia;
        if (ia) releaseAllSlots();
        staticDirty = true;
    }
    public float[] cameraState() { return new float[]{tYaw, tPitch, tDistance, tPanX, tPanZ}; }

    public void setBattle(Raid25.Battle battle) {
        if (this.battle == battle) return;
        this.battle = battle;
        releaseAllSlots();
        staticDirty = true;
    }
    public void setActive(boolean on) {
        if (on == active) { if (on) setVisibility(VISIBLE); return; }
        active = on;
        setVisibility(on ? VISIBLE : GONE);
        if (on) {
            lastFrame = 0;
            if (!engineReady && !failed) initEngine();
            if (engineReady && swapChain == null && pendingSurface != null) createSwapChain();
            updateMvp();
            if (!framePosted && !failed) {
                framePosted = true;
                Choreographer.getInstance().postFrameCallback(this);
            }
        }
    }

    public void orbit(float dx, float dy) {
        tYaw = wrapYaw(tYaw + dx * 0.0052f); // 38 tourner gauche/droite sans butée
        tPitch = clamp38(tPitch + dy * 0.0032f, 0.34f, 1.30f);
    }
    public void orbitStep(float degrees) { tYaw = wrapYaw(tYaw + (float) Math.toRadians(degrees)); }
    public void zoom(float factor) {
        tDistance = clamp38(tDistance / clamp38(factor, 0.5f, 2f), 20f, 74f);
    }
    public void zoomStep(float factor) { zoom(factor); }
    public void pan(float dx, float dy) {
        // Pan dans le repère caméra : intuitif sous tous les angles d'orbite.
        float scale = tDistance / 1100f;
        float rx = (float) Math.cos(tYaw), rz = (float) -Math.sin(tYaw); // droite écran au sol
        float fx = (float) -Math.sin(tYaw), fz = (float) -Math.cos(tYaw); // avant écran au sol
        tPanX = clamp38(tPanX - rx * dx * scale + fx * dy * scale, -16f, 16f);
        tPanZ = clamp38(tPanZ - rz * dx * scale + fz * dy * scale, -18f, 12f);
    }
    public void recenter() { setCamera38(-0.62f, 0.84f, 46f, 0f, -2f, false); }
    public void setCamera38(float yaw, float pitch, float distance, float panX, float panZ, boolean snap) {
        tYaw = wrapYaw(yaw); tPitch = clamp38(pitch, 0.34f, 1.30f);
        tDistance = clamp38(distance, 20f, 74f);
        tPanX = clamp38(panX, -16f, 16f); tPanZ = clamp38(panZ, -18f, 12f);
        if (snap) { this.yaw = tYaw; this.pitch = tPitch; this.distance = tDistance;
            this.panX = tPanX; this.panZ = tPanZ; updateMvp(); }
    }
    /** Lissage exponentiel, appelé une fois par frame (zéro allocation). */
    private void smoothCamera38(float dt) {
        float k = 1f - (float) Math.exp(-Math.max(0.001f, dt) * 11f);
        yaw = wrapYaw(yaw + wrapYaw(tYaw - yaw) * k);
        pitch += (tPitch - pitch) * k; distance += (tDistance - distance) * k;
        panX += (tPanX - panX) * k; panZ += (tPanZ - panZ) * k;
    }

    /** Rayon écran -> sol y=0, pour déployer exactement où Pierre touche. */
    public float[] groundPoint(float sx, float sy) {
        int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
        float[] inv = new float[16];
        if (!Matrix.invertM(inv, 0, mvp, 0)) return null;
        float nx = sx / w * 2f - 1f, ny = 1f - sy / h * 2f;
        float[] near = mul(inv, nx, ny, -1f), far = mul(inv, nx, ny, 1f);
        float dy = far[1] - near[1];
        if (Math.abs(dy) < 0.0001f) return null;
        float t = -near[1] / dy;
        if (t < 0 || t > 2) return null;
        return new float[]{near[0] + (far[0] - near[0]) * t, near[2] + (far[2] - near[2]) * t};
    }
    public float[] project(float x, float y, float z) {
        int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
        float[] p = mul(mvp, x, y, z);
        return new float[]{(p[0] * 0.5f + 0.5f) * w, (0.5f - p[1] * 0.5f) * h, p[2]};
    }
    private float[] mul(float[] m, float x, float y, float z) {
        float[] in = {x, y, z, 1f}, out = new float[4];
        Matrix.multiplyMV(out, 0, m, 0, in, 0);
        if (Math.abs(out[3]) > 0.0001f) { out[0] /= out[3]; out[1] /= out[3]; out[2] /= out[3]; }
        return out;
    }
    private void updateMvp() {
        int w = Math.max(1, getWidth() > 0 ? getWidth() : surfaceW);
        int h = Math.max(1, getHeight() > 0 ? getHeight() : surfaceH);
        float ex = panX + (float) (Math.sin(yaw) * Math.cos(pitch) * distance);
        float ey = (float) Math.sin(pitch) * distance;
        float ez = panZ + (float) (Math.cos(yaw) * Math.cos(pitch) * distance);
        Matrix.perspectiveM(proj, 0, 46f, w / (float) h, 0.5f, 190f);
        Matrix.setLookAtM(viewM, 0, ex, ey, ez, panX, 0, panZ, 0, 1, 0);
        Matrix.multiplyMM(mvp, 0, proj, 0, viewM, 0);
        if (camera != null) camera.lookAt(ex, ey, ez, panX, 0, panZ, 0, 1, 0);
    }
    private void applyViewport() {
        if (view != null) view.setViewport(new Viewport(0, 0, surfaceW, surfaceH));
        if (camera != null) camera.setProjection(46.0, (double) surfaceW / surfaceH, 0.5, 190.0, Camera.Fov.VERTICAL);
    }

    // ---------------------------------------------------------------- moteur
    private void initEngine() {
        try {
            Filament.init();
            Gltfio.init();
            engine = Engine.create(Engine.Backend.OPENGL);
            renderer = engine.createRenderer();
            scene = engine.createScene();
            view = engine.createView();
            cameraEntity = EntityManager.get().create();
            camera = engine.createCamera(cameraEntity);
            view.setScene(scene); view.setCamera(camera);
            view.setPostProcessingEnabled(true);
            view.setAntiAliasing(View.AntiAliasing.FXAA);
            try {
                View.DynamicResolutionOptions dyn = new View.DynamicResolutionOptions();
                dyn.enabled = true; dyn.minScale = 0.72f; dyn.maxScale = 1.0f;
                dyn.quality = View.QualityLevel.MEDIUM;
                view.setDynamicResolutionOptions(dyn);
            } catch (Throwable ignored) { /* FXAA reste actif */ }

            matOpaque = loadMaterial("materials/leaf_pbr.filamat.b64");
            matTransparent = loadMaterial("materials/leaf_pbr_transparent.filamat.b64");
            instOpaque = matOpaque.createInstance();
            instOpaque.setParameter("roughness", 0.72f);
            instOpaque.setParameter("metallic", 0.02f);
            instOpaque.setParameter("emissiveBoost", 0.0f);
            instTransparent = matTransparent.createInstance();
            instTransparent.setParameter("roughness", 0.4f);
            instTransparent.setParameter("metallic", 0.0f);
            instTransparent.setParameter("emissiveBoost", 0.08f);
            instGlow = matTransparent.createInstance();
            instGlow.setParameter("roughness", 0.25f);
            instGlow.setParameter("metallic", 0.05f);
            instGlow.setParameter("emissiveBoost", 0.85f);

            IndirectLight ibl = new IndirectLight.Builder()
                    .irradiance(3, new float[]{0.55f,0.65f,0.85f, 0.25f,0.35f,0.55f, 0.10f,0.18f,0.32f,
                            0.45f,0.55f,0.75f, 0.20f,0.30f,0.50f, 0.08f,0.15f,0.28f,
                            0.50f,0.60f,0.80f, 0.22f,0.32f,0.52f})
                    .intensity(30000f).build(engine);
            scene.setIndirectLight(ibl);
            sunEntity = EntityManager.get().create();
            new LightManager.Builder(LightManager.Type.SUN)
                    .color(1f, 0.94f, 0.82f).intensity(100000f)
                    .direction(-0.45f, -1f, -0.35f).castShadows(true)
                    .build(engine, sunEntity);
            scene.addEntity(sunEntity);
            fillEntity = EntityManager.get().create();
            new LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(0.65f, 0.78f, 1f).intensity(16000f)
                    .direction(0.55f, -0.65f, 0.45f).castShadows(false)
                    .build(engine, fillEntity);
            scene.addEntity(fillEntity);

            gltfMaterials = new UbershaderProvider(engine);
            gltfLoader = new AssetLoader(engine, gltfMaterials, EntityManager.get());
            gltfResources = new ResourceLoader(engine);

            dynTransparent = createDynamicHolder(instTransparent);
            dynGlow = createDynamicHolder(instGlow);
            dynOpaque47 = createDynamicHolder(instOpaque); // 47 animés bâtiments
            dynBufA = ByteBuffer.allocateDirect(DYN_MAX_VERTS * 44).order(ByteOrder.nativeOrder());
            dynBufB = ByteBuffer.allocateDirect(DYN_MAX_VERTS * 44).order(ByteOrder.nativeOrder());

            engineReady = true;
            applyViewport();
            updateMvp();
            if (pendingSurface != null) createSwapChain();
        } catch (Throwable t) {
            fail(t);
        }
    }
    private void createSwapChain() {
        try {
            if (swapChain != null) { engine.destroySwapChain(swapChain); swapChain = null; }
            swapChain = engine.createSwapChain(pendingSurface);
            applyViewport();
        } catch (Throwable t) { fail(t); }
    }
    private void fail(Throwable t) {
        if (failed) return;
        failed = true; engineReady = false; renderedOnce = false;
        releaseAllSlots();
        if (failureListener != null) failureListener.onRaidFilamentFailed(t);
    }
    private Material loadMaterial(String asset) throws Exception {
        byte[] bytes = android.util.Base64.decode(readAsset(asset), android.util.Base64.DEFAULT);
        ByteBuffer bb = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
        bb.put(bytes); bb.flip();
        return new Material.Builder().payload(bb, bytes.length).build(engine);
    }
    private byte[] readAsset(String path) throws Exception {
        try (InputStream in = getContext().getAssets().open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    // ----------------------------------------------------------------- frame
    @Override public void doFrame(long frameTimeNanos) {
        framePosted = false;
        if ((!active && !preloadActive37) || failed) return;
        framePosted = true;
        Choreographer.getInstance().postFrameCallback(this);
        if (!engineReady) return;
        if (battle == null || !active) { // scout : charger sans afficher
            String k = preloadQueue37.poll();
            if (k != null && !assetsByKey.containsKey(k) && !failedKeys.contains(k)) {
                AssetEntry e = loadAsset(k);
                if (e != null) assetsByKey.put(k, e); else failedKeys.add(k);
            }
            if (preloadQueue37.isEmpty()) preloadActive37 = false;
            return;
        }
        try {
            long now = SystemClock.uptimeMillis();
            float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1000f);
            lastFrame = now;
            loadsThisFrame = 0;
            battle.update(dt); // même avancement que Raid3DView.onDrawFrame (29)
            if (!battle.paused) animTime += dt;
            smoothCamera38(dt); // 38 orbite/zoom fluides, aucun rebuild au geste
            updateMvp();
            updateClearColor();
            long sig47 = buildingSignature47();
            if (staticDirty || sig47 != buildingSig47) {
                buildingSig47 = sig47; rebuildStaticGround(); staticDirty = false;
            }
            syncUnitSlots();
            updateUnitTransforms(dt);
            uploadDynamic();
            if (swapChain != null && uiHelper.isReadyToRender()) {
                if (renderer.beginFrame(swapChain, frameTimeNanos)) {
                    renderer.render(view);
                    renderer.endFrame();
                    renderedOnce = true;
                }
            }
        } catch (Throwable t) { fail(t); }
    }
    private void updateClearColor() {
        int biome = battle == null ? 0 : Math.floorMod(battle.biome, 4);
        int sky = new int[]{0xFF120826, 0xFF2A0705, 0xFF03182B, 0xFF101A3A}[biome];
        Renderer.ClearOptions clear = new Renderer.ClearOptions();
        clear.clearColor = new float[]{Color.red(sky) / 255f, Color.green(sky) / 255f, Color.blue(sky) / 255f, 1f};
        clear.clear = true;
        renderer.setClearOptions(clear);
    }

    // ------------------------------------------------------------- pets GLB
    private static String keyFor(Raid25.Unit u) {
        // 37 espèce/stade réels du pet de Pierre si connus, sinon carte.
        if (u.glbLineage != null && !u.glbLineage.isEmpty() && u.glbStage >= 1)
            return u.glbLineage + "-stage" + Math.max(1, Math.min(5, u.glbStage));
        String lineage = LINEAGE_BY_CARD[Math.floorMod(u.cardArt, 16)];
        int stage = u.hero ? (u.friendly ? 5 : 4) : u.siege ? 4 : 3;
        return lineage + "-stage" + stage;
    }
    private final java.util.ArrayDeque<String> preloadQueue37 = new java.util.ArrayDeque<>();
    private boolean preloadActive37 = false;
    /** 37 précharge les GLB du deck pendant le scout (borné, 1/frame). */
    public void preloadKeys37(java.util.List<String> keys) {
        if (failed || keys == null) return;
        for (String k : keys) {
            if (preloadQueue37.size() >= 8) break;
            if (k != null && !k.isEmpty() && !assetsByKey.containsKey(k)
                    && !preloadQueue37.contains(k)) preloadQueue37.add(k);
        }
        if (preloadQueue37.isEmpty()) return;
        if (!engineReady) initEngine();
        if (!engineReady || failed) { preloadQueue37.clear(); return; }
        preloadActive37 = true;
        if (!framePosted) { framePosted = true;
            Choreographer.getInstance().postFrameCallback(this); }
    }
    private static float targetLength(Raid25.Unit u) {
        return u.hero ? 3.4f : u.siege ? 2.7f : 2.05f;
    }
    private void syncUnitSlots() {
        if (petModeIA49) { // 49 pets IA turnaround par l'overlay, aucun GLB
            if (!slotByUnit.isEmpty()) releaseAllSlots();
            return;
        }
        // Libère les pets morts/partis : l'instance retourne au pool.
        List<Raid25.Unit> gone = new ArrayList<>();
        for (Map.Entry<Raid25.Unit, Slot> e : slotByUnit.entrySet())
            if (!e.getKey().alive || !battle.units.contains(e.getKey())) gone.add(e.getKey());
        for (Raid25.Unit u : gone) releaseSlot(slotByUnit.remove(u));
        // 37 éviction réelle : un pet ami peut remplacer un défenseur.
        // Priorité : héros ami, pets amis, héros défenseur, défenseurs.
        List<Raid25.Unit> candidates = new ArrayList<>();
        for (Raid25.Unit u : battle.units) if (u.alive && !slotByUnit.containsKey(u)) candidates.add(u);
        candidates.sort((a, b) -> Integer.compare(priority(a), priority(b)));
        for (Raid25.Unit u : candidates) {
            if (slotByUnit.size() >= MAX_GLB_UNITS && priority(u) <= 1) {
                Raid25.Unit evict = null;
                for (Raid25.Unit other : slotByUnit.keySet())
                    if (priority(other) >= 2) { evict = other; break; }
                if (evict != null) releaseSlot(slotByUnit.remove(evict));
            }
            if (slotByUnit.size() >= MAX_GLB_UNITS) break;
            Slot slot = acquireSlot(u);
            if (slot != null) slotByUnit.put(u, slot);
        }
    }
    private static int priority(Raid25.Unit u) {
        return u.friendly ? (u.hero ? 0 : 1) : (u.hero ? 2 : 3);
    }
    private Slot acquireSlot(Raid25.Unit u) {
        String key = keyFor(u);
        if (failedKeys.contains(key)) return null;
        AssetEntry entry = assetsByKey.get(key);
        if (entry == null) {
            if (loadsThisFrame >= 1) return null; // sprite en attendant, 1 GLB/frame
            loadsThisFrame++;
            entry = loadAsset(key);
            if (entry == null) {
                failedKeys.add(key);
                // GLB absents en série et rien de chargé : vrai échec 3D -> repli 29.
                if (loadedAssetCount == 0 && failedKeys.size() >= 3)
                    fail(new IllegalStateException("GLB raid absents: " + key));
                return null;
            }
            assetsByKey.put(key, entry);
        }
        FilamentInstance instance;
        if (!entry.free.isEmpty()) instance = entry.free.remove(entry.free.size() - 1);
        else if (poolInstances < MAX_POOL_INSTANCES) {
            try { instance = gltfLoader.createInstance(entry.asset); }
            catch (Throwable t) { return null; }
            if (instance == null) return null;
            poolInstances++;
        } else return null;
        Slot slot = new Slot();
        slot.unit = u; slot.key = key; slot.instance = instance;
        slot.prevX = u.x; slot.prevZ = u.z;
        slot.phase = u.phase;
        slot.scaleBase = entry.normScale * targetLength(u);
        slot.yawDeg = u.friendly ? -90f : 90f; // ami face -Z (base), défenseur face +Z
        try {
            for (int e : instance.getEntities()) scene.addEntity(e);
            RenderableManager rm = engine.getRenderableManager();
            for (int e : instance.getEntities()) if (rm.hasComponent(e)) {
                int inst = rm.getInstance(e);
                rm.setCastShadows(inst, true);
                rm.setReceiveShadows(inst, true);
            }
        } catch (Throwable t) {
            entry.free.add(instance);
            return null;
        }
        return slot;
    }
    private AssetEntry loadAsset(String key) {
        try {
            byte[] bytes = readAsset("models/lineages/" + key + ".glb");
            ByteBuffer bb = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
            bb.put(bytes); bb.flip();
            FilamentAsset asset = gltfLoader.createAsset(bb);
            if (asset == null) return null;
            gltfResources.loadResources(asset);
            AssetEntry entry = new AssetEntry();
            entry.asset = asset;
            Box box = asset.getBoundingBox();
            float len = box == null ? 4.4f : Math.max(0.5f, box.getHalfExtent()[0] * 2f);
            entry.normScale = 1f / len;
            entry.free.add(asset.getInstance());
            poolInstances++;
            loadedAssetCount++;
            return entry;
        } catch (Throwable t) {
            return null; // GLB absent/corrompu : ce pet reste en sprite détouré
        }
    }
    private void releaseSlot(Slot slot) {
        if (slot == null) return;
        try { for (int e : slot.instance.getEntities()) scene.removeEntity(e); }
        catch (Throwable ignored) {}
        AssetEntry entry = assetsByKey.get(slot.key);
        if (entry != null) entry.free.add(slot.instance);
    }
    private void releaseAllSlots() {
        for (Slot slot : slotByUnit.values()) releaseSlot(slot);
        slotByUnit.clear();
    }

    /** {x, z, distanceUtile} de la cible probable, ou null. Lecture seule. */
    private float[] deriveTarget(Raid25.Unit u) {
        if (u.friendly && !u.siege) {
            Raid25.Unit best = null; float bd = 7.5f;
            for (Raid25.Unit e : battle.units) if (e.alive && !e.friendly) {
                float d = (float) Math.hypot(e.x - u.x, e.z - u.z);
                if (d < bd) { bd = d; best = e; }
            }
            if (best != null) return new float[]{best.x, best.z, bd};
        }
        if (!u.friendly) {
            Raid25.Unit best = null; float bd = 13f;
            for (Raid25.Unit e : battle.units) if (e.alive && e.friendly) {
                float d = (float) Math.hypot(e.x - u.x, e.z - u.z);
                if (d < bd) { bd = d; best = e; }
            }
            if (best != null) return new float[]{best.x, best.z, bd};
            return null;
        }
        Raid25.Building best = null; float bs = 999f, bd = 999f;
        for (Raid25.Building b : battle.buildings) if (b.alive) {
            float d = (float) Math.hypot(b.x - u.x, b.z - u.z);
            float score = d + (u.siege && b.kind == 7 ? 8f : 0f) - (b.kind == 1 ? 1.2f : 0f);
            if (score < bs) { bs = score; bd = d - b.radius; best = b; }
        }
        return best == null ? null : new float[]{best.x, best.z, bd};
    }
    private void updateUnitTransforms(float dt) {
        if (slotByUnit.isEmpty()) return;
        TransformManager tm = engine.getTransformManager();
        float[] m = new float[16];
        for (Slot slot : slotByUnit.values()) {
            Raid25.Unit u = slot.unit;
            float moveX = u.x - slot.prevX, moveZ = u.z - slot.prevZ;
            float instSpeed = dt > 0.0001f ? (float) Math.hypot(moveX, moveZ) / dt : 0f;
            slot.speedEst += (instSpeed - slot.speedEst) * 0.25f;
            slot.prevX = u.x; slot.prevZ = u.z;
            boolean moving = slot.speedEst > 0.25f;

            // Cible dérivée en lecture seule (même ciblage que Raid25.Battle,
            // qui ne renseigne pas targetBuilding/targetUnit) : orientation
            // et lunging seulement, aucune logique de combat modifiée.
            float[] target = deriveTarget(u);
            boolean hasTarget = target != null;
            float tx = hasTarget ? target[0] : 0, tz = hasTarget ? target[1] : 0;
            boolean inRange = hasTarget && target[2] <= u.range + 0.35f;
            float dirX, dirZ;
            if (moving && Math.hypot(moveX, moveZ) > 0.0005f) { dirX = moveX; dirZ = moveZ; }
            else if (hasTarget) { dirX = tx - u.x; dirZ = tz - u.z; }
            else { dirX = 0; dirZ = u.friendly ? -1 : 1; }
            if (Math.hypot(dirX, dirZ) > 0.001f) {
                // Modèles générés tête vers -X : Ry(θ)·(-1,0,0) = direction visée.
                float want = (float) Math.toDegrees(Math.atan2(dirZ, -dirX));
                float diff = ((want - slot.yawDeg + 540f) % 360f) - 180f;
                slot.yawDeg += diff * Math.min(1f, dt * 7f);
            }
            float faceX = (float) -Math.cos(Math.toRadians(slot.yawDeg));
            float faceZ = (float) Math.sin(Math.toRadians(slot.yawDeg));

            // Attaque déduite du cooldown : contact = lunging, tir = recul.
            float attack = 0f;
            float sinceShot = (u.siege ? 1.5f : 0.8f) - u.cooldown;
            if (inRange && !moving && sinceShot >= 0f && sinceShot < 0.45f)
                attack = (float) Math.sin(sinceShot / 0.45f * Math.PI);
            boolean ranged = u.flying || u.siege;
            float lunge = ranged ? -0.28f * attack : 0.5f * attack;

            float t = animTime, ph = slot.phase;
            float y, pitchDeg, rollDeg, squash;
            if (u.flying) {
                y = 2.7f + (float) Math.sin(t * 2.2f + ph) * 0.28f + attack * 0.15f;
                pitchDeg = (moving ? 7f : 2f) + (float) Math.sin(t * 3.1f + ph) * 3f - attack * 10f;
                rollDeg = (float) Math.sin(t * 1.7f + ph) * 7f;
                squash = 1f + (float) Math.sin(t * 4.4f + ph) * 0.025f;
            } else if (moving) {
                float stride = t * (6f + slot.speedEst * 2.2f) + ph;
                y = Math.abs((float) Math.sin(stride)) * 0.14f; // pattes au sol, rebond >= 0
                pitchDeg = (float) Math.sin(stride) * 4.5f;
                rollDeg = (float) Math.sin(stride * 0.5f) * 3f;
                squash = 1f + (float) Math.sin(stride * 2f) * 0.035f;
            } else {
                y = Math.abs((float) Math.sin(t * 2f + ph)) * 0.045f + attack * 0.10f; // 47 jamais sous le sol
                pitchDeg = attack * 13f; // museau vers la cible pendant le lunging
                rollDeg = (float) Math.sin(t * 1.6f + ph) * 2f;
                squash = 1f + (float) Math.sin(t * 2.6f + ph) * 0.03f - attack * 0.06f;
            }
            float s = slot.scaleBase;
            Matrix.setIdentityM(m, 0);
            Matrix.translateM(m, 0, u.x + faceX * lunge, y, u.z + faceZ * lunge);
            Matrix.rotateM(m, 0, slot.yawDeg, 0f, 1f, 0f);
            Matrix.rotateM(m, 0, pitchDeg, 0f, 0f, 1f); // avant -X : Rz+ = museau bas
            Matrix.rotateM(m, 0, rollDeg, 1f, 0f, 0f);
            Matrix.scaleM(m, 0, s / squash, s * squash, s / squash);
            int root = slot.instance.getRoot();
            try {
                if (!tm.hasComponent(root)) tm.create(root);
                tm.setTransform(tm.getInstance(root), m);
                Animator animator = slot.instance.getAnimator();
                if (animator != null && animator.getAnimationCount() > 0) {
                    float dur = Math.max(0.1f, animator.getAnimationDuration(0));
                    animator.applyAnimation(0, (t + ph) % dur);
                    animator.updateBoneMatrices();
                }
            } catch (Throwable ignored) { /* un GLB sans transform ne casse pas le raid */ }
            slot.placed = true;
        }
    }

    // ------------------------------------------------------------------- sol
    /** Sol statique du territoire ennemi : même palette/compartiments que
     *  Raid3DView.buildScene (29), reconstruit seulement par bataille. */
    private void rebuildStaticGround() {
        destroyHolder(staticOpaque); destroyHolder(staticTransparent);
        staticOpaque = staticTransparent = null;
        if (battle == null) return;
        int biome = Math.floorMod(battle.biome, 4);
        int groundA = new int[]{0xFF2E5E3A,0xFF6B3A1E,0xFF14586B,0xFF3A4A7A}[biome];
        int groundB = new int[]{0xFF35704A,0xFF7A4526,0xFF1A6B82,0xFF46598F}[biome];
        int apron   = new int[]{0xFF1C3A26,0xFF452412,0xFF0C3A4A,0xFF26325A}[biome];
        int apronB  = new int[]{0xFF22452E,0xFF502B16,0xFF10465A,0xFF2E3D6B}[biome];
        int accent  = new int[]{0xFF8B5CF6,0xFFFF7043,0xFF22D3EE,0xFFFFD54F}[biome];
        int plaza   = new int[]{0xFF3E2A63,0xFF7A3B1E,0xFF175E75,0xFF4A3A7A}[biome];
        int path    = new int[]{0xFFC9B18A,0xFFD9A05B,0xFF9AD6E8,0xFFC9B8E8}[biome];
        MeshBuilder opaque = new MeshBuilder(), trans = new MeshBuilder();
        for (int x = -36; x < 36; x += 6) for (int z = -30; z < 24; z += 6)
            opaque.quad(x, -0.06f, z, x + 6, -0.06f, z, x + 6, -0.06f, z + 6, x, -0.06f, z + 6,
                    ((x + z) / 6 & 1) == 0 ? apron : apronB);
        for (int i = 0; i < 30; i++) {
            float x = -34 + hash(battle.seed * 31 + i * 17) * 68;
            float z = -28 + hash(battle.seed * 57 + i * 29) * 50;
            if (x > -23 && x < 23 && z > -19 && z < 17) continue;
            float r = 0.8f + hash(battle.seed + i * 7) * 1.7f;
            trans.disc(x, -0.03f, z, r, r * 0.62f, withAlpha(accent, 0x30), 10);
        }
        // 43 plateforme en losange (carré tourné) + losange intérieur.
        opaque.quad(0, 0, -20, 22, 0, -5, 0, 0, 10, -22, 0, -5, groundA);
        opaque.quad(0, 0.01f, -16.5f, 17.5f, 0.01f, -5, 0, 0.01f, 6.5f, -17.5f, 0.01f, -5, groundB);
        trans.disc(0, 0.03f, -5.5f, 9.5f, 6.8f, withAlpha(plaza, 0xB8), 26);
        trans.ring(0, 0.05f, -5.5f, 9.5f, withAlpha(accent, 0x66), 0f);
        trans.disc(-6.5f, 0.03f, -6.5f, 4.4f, 3.4f, withAlpha(0xFFFFD54F, 0x2E), 18);
        trans.disc(6.5f, 0.03f, -6.5f, 4.4f, 3.4f, withAlpha(0xFF22D3EE, 0x2E), 18);
        trans.disc(-10.5f, 0.03f, 5.5f, 5.2f, 3.6f, withAlpha(0xFF22C55E, 0x2E), 18);
        trans.disc(10.5f, 0.03f, 5.5f, 5.2f, 3.6f, withAlpha(0xFF22C55E, 0x2E), 18);
        trans.disc(0, 0.03f, -13.5f, 8.5f, 3.6f, withAlpha(accent, 0x2A), 20);
        trans.ribbon(0, 16, 0, -5.5f, 2.4f, 0.04f, withAlpha(path, 0x8C));
        trans.ribbon(0, 5.5f, -10.5f, 5.5f, 1.6f, 0.04f, withAlpha(path, 0x66));
        trans.ribbon(0, 5.5f, 10.5f, 5.5f, 1.6f, 0.04f, withAlpha(path, 0x66));
        trans.ribbon(-13, -1, 13, -1, 1.4f, 0.035f, withAlpha(path, 0x4D));
        Raid25.Building prevWall = null;
        for (Raid25.Building b : battle.buildings) {
            if (b.kind != 7) continue;
            if (prevWall != null)
                trans.ribbon(prevWall.x, prevWall.z, b.x, b.z, 0.85f, 0.045f, withAlpha(accent, 0x59));
            prevWall = b;
        }
        // 43 périmètre dessiné = deployZoneOk exact : losange |x|/19+|z+5|/13=1.
        float[][] dia = {{0,-18},{19,-5},{0,8},{-19,-5},{0,-18}};
        for (int e = 0; e < 4; e++) {
            trans.ribbon(dia[e][0], dia[e][1], dia[e+1][0], dia[e+1][1], 0.55f, 0.08f, 0xCC22D3EE);
            for (int i = 0; i <= 8; i++) {
                float f = i / 8f;
                trans.disc(dia[e][0] + (dia[e+1][0]-dia[e][0]) * f, 0.09f,
                        dia[e][1] + (dia[e+1][1]-dia[e][1]) * f, 0.34f, 0.22f, 0xCC22D3EE, 10);
            }
        }
        // 47 bâtiments 3D au sol + décombres + arbres hors enceinte.
        int towerIdx47 = 0;
        for (Raid25.Building b : battle.buildings) {
            if (!b.alive) {
                opaque.append47(Models47.rubble(b.x, 0f, b.z, b.radius, 1));
                continue;
            }
            String id47; int el47 = Math.floorMod(battle.biome * 2 + towerIdx47, 10);
            switch (b.kind) {
                case 0: id47 = "hotel_ville"; break;
                case 1: id47 = "tower_" + el47; towerIdx47++; break;
                case 2: id47 = b.name.contains("Mine") ? "entrepot_or" : "entrepot_or"; break;
                case 3: id47 = "habitat_" + Math.floorMod(battle.biome + 2, 10); break;
                case 4: id47 = "autel_heros"; break;
                case 6: id47 = "portail_guilde"; break;
                case 7: id47 = "murs"; break;
                case 8: id47 = "ferme"; break;
                case 9: id47 = "entrepot_nourriture"; break;
                case 10: id47 = "laboratoire"; break;
                default: id47 = "boutique"; break;
            }
            float sc47 = b.kind == 0 ? 1.55f : b.kind == 7 ? 0.72f
                    : b.kind == 8 ? 1.2f : 0.95f + b.tier * 0.07f;
            float hpFrac = Math.max(0f, Math.min(1f, b.hp / Math.max(1f, b.maxHp)));
            if (World3DGeometry.buildingIA50) continue; // 50 sprite IA overlay
            opaque.append47(Models47.building(id47,
                    b.kind == 1 ? "tower" : b.kind == 3 ? "habitat" : "building",
                    el47, Math.max(1, b.tier * 3), b.x, 0f, b.z,
                    b.kind == 7 ? (float) Math.atan2(b.z + 5f, b.x) : 0f,
                    sc47, 1, b.kind == 8 || b.kind == 3, hpFrac));
        }
        for (int i = 0; i < 14; i++) {
            float x = -30 + hash(battle.seed * 71 + i * 37) * 60;
            float z = -26 + hash(battle.seed * 97 + i * 53) * 44;
            if (x > -22 && x < 22 && z > -19 && z < 13) continue;
            if (World3DGeometry.buildingIA50) continue; // 50 décor IA overlay/royaume
            opaque.append47(Models47.decor(i % 4 == 3 ? "rocher" : "arbre",
                    Math.floorMod(battle.biome + i, 10), x, 0f, z,
                    hash(i * 31) * 6.28f, 0.9f + hash(i * 17) * 0.6f, 1));
        }
        staticOpaque = uploadStatic(opaque, instOpaque);
        staticTransparent = uploadStatic(trans, instTransparent);
        staticRebuilds47++;
    }

    /** 47 signature dégâts : rebuild statique seulement au changement de
     *  palier HP (quart) ou de destruction, jamais par frame/geste. */
    private long buildingSignature47() {
        if (battle == null) return 0;
        long sig = battle.buildings.size() * 1000003L + battle.biome;
        for (Raid25.Building b : battle.buildings) {
            int bucket = !b.alive ? 0
                    : (int) Math.ceil(4f * Math.max(0f, b.hp) / Math.max(1f, b.maxHp));
            sig = sig * 31 + bucket + b.kind * 7L;
        }
        return sig;
    }
    public int staticRebuilds47() { return staticRebuilds47; }

    /** Couche dynamique par frame : socles, ombres de contact, anneaux
     *  d'allégeance, décombres, impacts/compétences, projectiles 3D. */
    private void uploadDynamic() {
        MeshBuilder trans = dynTransBuilder, glow = dynGlowBuilder;
        trans.count = 0; glow.count = 0;
        int biome = Math.floorMod(battle.biome, 4);
        int accent = new int[]{0xFF8B5CF6,0xFFFF7043,0xFF22D3EE,0xFFFFD54F}[biome];
        float t = animTime;
        for (Raid25.Building b : battle.buildings) {
            if (!b.alive) {
                trans.disc(b.x, 0.05f, b.z, b.radius * 1.45f, b.radius * 0.95f, 0xB81A1026, 16);
                trans.disc(b.x, 0.07f, b.z, b.radius * 0.8f, b.radius * 0.52f, 0x8C2A1A33, 12);
                trans.ring(b.x, 0.08f, b.z, b.radius * 1.15f, 0x59FF7043, t * 0.6f);
                continue;
            }
            trans.disc(b.x + 0.35f, 0.055f, b.z + 0.30f, b.radius * 1.38f, b.radius * 0.82f, 0x66000000, 18);
            trans.disc(b.x, 0.065f, b.z, b.radius * 1.22f, b.radius * 0.78f,
                    withAlpha(b.kind == 0 ? 0xFFFFD54F : accent, b.kind == 7 ? 0x40 : 0x30), 18);
            if (b.kind == 1 && b.range > 0)
                trans.ring(b.x, 0.05f, b.z, b.range, 0x14FF7043, 0f);
        }
        for (Raid25.Unit u : battle.units) {
            if (!u.alive) continue;
            float s = u.hero ? 1.5f : u.siege ? 1.35f : 1f;
            float sh = u.flying ? 0.62f : 1f;
            trans.disc(u.x + (u.flying ? 0.8f : 0.22f), 0.06f, u.z + 0.2f,
                    0.95f * s * sh, 0.58f * s * sh, u.flying ? 0x40000000 : 0x66000000, 14);
            trans.ring(u.x, 0.075f, u.z, 0.85f * s, u.friendly ? 0x9922D3EE : 0x99EF4444, 0f);
            if (u.hero && u.friendly && u.ultimate >= 100f)
                trans.ring(u.x, 0.09f, u.z, 1.8f + (float) Math.sin(t * 6) * 0.18f, 0xCCFFD54F, t);
        }
        for (Raid25.Projectile p : battle.projectiles) {
            trans.disc(p.x + 0.3f, 0.07f, p.z + 0.25f, 0.42f, 0.28f, 0x4D000000, 10);
            glow.octahedron(p.x, p.y, p.z, p.splash ? 0.42f : 0.30f, p.color);
            // Traînée courte vers l'arrière du tir.
            float dx = p.tx - p.x, dy = p.ty - p.y, dz = p.tz - p.z;
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len > 0.1f)
                glow.octahedron(p.x - dx / len * 0.55f, p.y - dy / len * 0.55f,
                        p.z - dz / len * 0.55f, 0.18f, withAlpha(p.color, 0x80));
        }
        for (Raid25.Effect e : battle.effects) {
            float a = Math.max(0f, Math.min(1f, e.ttl / Math.max(0.01f, e.maxTtl)));
            int col = (e.color & 0x00FFFFFF) | ((int) (a * 150) << 24);
            trans.ring(e.x, 0.10f, e.z, e.radius * (1.25f - a * 0.25f), col, t);
            trans.disc(e.x, 0.09f, e.z, e.radius * 0.55f, e.radius * 0.38f,
                    (e.color & 0x00FFFFFF) | ((int) (a * 70) << 24), 14);
            // Colonne de compétence : anneaux qui montent en rétrécissant.
            for (int i = 0; i < 3; i++) {
                float h = 0.5f + i * 0.85f + (1f - a) * 0.6f;
                glow.ring(e.x, h, e.z, e.radius * (0.62f - i * 0.16f) * (1.15f - a * 0.15f),
                        (e.color & 0x00FFFFFF) | ((int) (a * 120) << 24), t * (1f + i * 0.4f));
            }
        }
        writeDynamic(dynTransparent, trans);
        writeDynamic(dynGlow, glow);
        // 47 parties animées des bâtiments vivants (moulin ferme, drapeaux,
        // fumée, cristaux) : couche opaque bornée DYN_MAX_VERTS.
        if (dynOpaque47 != null) {
            MeshBuilder anim47 = new MeshBuilder();
            int towerIdx47 = 0;
            for (Raid25.Building b : battle.buildings) {
                if (!b.alive || b.kind == 7) continue;
                if (World3DGeometry.buildingIA50) continue; // 50 IA, pas d'anim procédurale
                String id47; int el47 = Math.floorMod(battle.biome * 2 + towerIdx47, 10);
                switch (b.kind) {
                    case 0: id47 = "hotel_ville"; break;
                    case 1: id47 = "tower_" + el47; towerIdx47++; break;
                    case 3: id47 = "habitat_" + Math.floorMod(battle.biome + 2, 10); break;
                    case 4: id47 = "autel_heros"; break;
                    case 6: id47 = "portail_guilde"; break;
                    case 8: id47 = "ferme"; break;
                    case 9: id47 = "entrepot_nourriture"; break;
                    case 10: id47 = "laboratoire"; break;
                    default: id47 = "entrepot_or"; break;
                }
                float sc47 = b.kind == 0 ? 1.55f : b.kind == 8 ? 1.2f : 0.95f + b.tier * 0.07f;
                anim47.append47(Models47.buildingAnimated(id47,
                        b.kind == 1 ? "tower" : b.kind == 3 ? "habitat" : "building",
                        el47, Math.max(1, b.tier * 3), b.x, 0f, b.z, 0f, sc47, 1, t));
                if (anim47.count > DYN_MAX_VERTS - 3000) break;
            }
            writeDynamic(dynOpaque47, anim47);
        }
    }

    // ------------------------------------------------------------ mesh utils
    private MeshHolder uploadStatic(MeshBuilder mesh, MaterialInstance material) {
        if (mesh.count == 0) return null;
        ByteBuffer vbData = ByteBuffer.allocateDirect(mesh.count * 44).order(ByteOrder.nativeOrder());
        ByteBuffer ibData = ByteBuffer.allocateDirect(mesh.count * 4).order(ByteOrder.nativeOrder());
        mesh.writeTo(vbData);
        for (int i = 0; i < mesh.count; i++) ibData.putInt(i);
        vbData.flip(); ibData.flip();
        MeshHolder holder = new MeshHolder();
        holder.vb = new VertexBuffer.Builder()
                .vertexCount(mesh.count).bufferCount(1)
                .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 44)
                .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 12, 44)
                .attribute(VertexBuffer.VertexAttribute.COLOR, 0, VertexBuffer.AttributeType.FLOAT4, 28, 44)
                .build(engine);
        holder.vb.setBufferAt(engine, 0, vbData);
        holder.ib = new IndexBuffer.Builder()
                .indexCount(mesh.count).bufferType(IndexBuffer.Builder.IndexType.UINT).build(engine);
        holder.ib.setBuffer(engine, ibData);
        holder.entity = EntityManager.get().create();
        new RenderableManager.Builder(1)
                .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, holder.vb, holder.ib)
                .material(0, material)
                .boundingBox(new Box(0, 2, -3, 48, 12, 40))
                .culling(false).castShadows(false).receiveShadows(true)
                .build(engine, holder.entity);
        scene.addEntity(holder.entity);
        return holder;
    }
    private MeshHolder createDynamicHolder(MaterialInstance material) {
        MeshHolder holder = new MeshHolder();
        holder.vb = new VertexBuffer.Builder()
                .vertexCount(DYN_MAX_VERTS).bufferCount(1)
                .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 44)
                .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 12, 44)
                .attribute(VertexBuffer.VertexAttribute.COLOR, 0, VertexBuffer.AttributeType.FLOAT4, 28, 44)
                .build(engine);
        ByteBuffer ibData = ByteBuffer.allocateDirect(DYN_MAX_VERTS * 4).order(ByteOrder.nativeOrder());
        for (int i = 0; i < DYN_MAX_VERTS; i++) ibData.putInt(i);
        ibData.flip();
        holder.ib = new IndexBuffer.Builder()
                .indexCount(DYN_MAX_VERTS).bufferType(IndexBuffer.Builder.IndexType.UINT).build(engine);
        holder.ib.setBuffer(engine, ibData);
        holder.entity = EntityManager.get().create();
        new RenderableManager.Builder(1)
                .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, holder.vb, holder.ib, 0, 3)
                .material(0, material)
                .boundingBox(new Box(0, 2, -3, 48, 12, 40))
                .culling(false).castShadows(false).receiveShadows(true)
                .build(engine, holder.entity);
        scene.addEntity(holder.entity);
        return holder;
    }
    private void writeDynamic(MeshHolder holder, MeshBuilder mesh) {
        if (holder == null) return;
        if (mesh.count < 3) { // triangle dégénéré sous le sol, jamais de count 0
            mesh.tri(0, -10, 0, 0, -10, 0, 0, -10, 0, 0x00000000);
        }
        int count = Math.min(mesh.count, DYN_MAX_VERTS);
        count -= count % 3;
        dynFlip = !dynFlip;
        ByteBuffer buf = dynFlip ? dynBufA : dynBufB;
        buf.clear();
        mesh.writeTo(buf, count);
        buf.flip();
        holder.vb.setBufferAt(engine, 0, buf, 0, count * 44);
        RenderableManager rm = engine.getRenderableManager();
        rm.setGeometryAt(rm.getInstance(holder.entity), 0,
                RenderableManager.PrimitiveType.TRIANGLES, holder.vb, holder.ib, 0, count);
    }
    private void destroyHolder(MeshHolder holder) {
        if (holder == null || engine == null) return;
        try {
            scene.removeEntity(holder.entity);
            EntityManager.get().destroy(holder.entity);
            if (holder.vb != null) engine.destroyVertexBuffer(holder.vb);
            if (holder.ib != null) engine.destroyIndexBuffer(holder.ib);
        } catch (Throwable ignored) {}
    }
    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
    private static float hash(int n) {
        int x = n * 1103515245 + 12345; x ^= x >>> 13; x *= 1274126177;
        return ((x >>> 8) & 0xffff) / 65535f;
    }

    /** Triangles position+normale+couleur, stride logique 11 floats. */
    private static final class MeshBuilder {
        float[] data = new float[8192];
        int count = 0; // sommets
        private void v(float x, float y, float z, float nx, float ny, float nz, int color) {
            int need = (count + 1) * 11;
            if (need > data.length) {
                float[] bigger = new float[Math.max(need, data.length * 2)];
                System.arraycopy(data, 0, bigger, 0, count * 11);
                data = bigger;
            }
            int i = count++ * 11;
            data[i] = x; data[i + 1] = y; data[i + 2] = z;
            data[i + 3] = nx; data[i + 4] = ny; data[i + 5] = nz;
            data[i + 6] = Color.red(color) / 255f; data[i + 7] = Color.green(color) / 255f;
            data[i + 8] = Color.blue(color) / 255f; data[i + 9] = Color.alpha(color) / 255f;
            data[i + 10] = 0;
        }
        /** 47 concatène un modèle Models47 (stride 11, couleurs float). */
        void append47(float[] model) {
            if (model == null) return;
            int verts = model.length / 11;
            int need = (count + verts) * 11;
            if (need > data.length) {
                float[] bigger = new float[Math.max(need, data.length * 2)];
                System.arraycopy(data, 0, bigger, 0, count * 11);
                data = bigger;
            }
            System.arraycopy(model, 0, data, count * 11, verts * 11);
            count += verts;
        }
        void tri(float ax, float ay, float az, float bx, float by, float bz,
                 float cx, float cy, float cz, int color) {
            // Normale de face (les quads au sol passent par quad() normale haut).
            float ux = bx - ax, uy = by - ay, uz = bz - az;
            float wx = cx - ax, wy = cy - ay, wz = cz - az;
            float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-6f) { nx = 0; ny = 1; nz = 0; } else { nx /= len; ny /= len; nz /= len; }
            v(ax, ay, az, nx, ny, nz, color); v(bx, by, bz, nx, ny, nz, color); v(cx, cy, cz, nx, ny, nz, color);
        }
        private void triUp(float ax, float ay, float az, float bx, float by, float bz,
                           float cx, float cy, float cz, int color) {
            v(ax, ay, az, 0, 1, 0, color); v(bx, by, bz, 0, 1, 0, color); v(cx, cy, cz, 0, 1, 0, color);
        }
        void quad(float ax,float ay,float az,float bx,float by,float bz,
                  float cx,float cy,float cz,float dx,float dy,float dz,int color) {
            triUp(ax, ay, az, bx, by, bz, cx, cy, cz, color);
            triUp(ax, ay, az, cx, cy, cz, dx, dy, dz, color);
        }
        void disc(float cx, float cy, float cz, float rx, float rz, int color, int seg) {
            for (int i = 0; i < seg; i++) {
                double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
                triUp(cx, cy, cz,
                        cx + (float) Math.cos(a0) * rx, cy, cz + (float) Math.sin(a0) * rz,
                        cx + (float) Math.cos(a1) * rx, cy, cz + (float) Math.sin(a1) * rz, color);
            }
        }
        void ribbon(float x0, float z0, float x1, float z1, float w, float y, int color) {
            float dx = x1 - x0, dz = z1 - z0;
            float len = (float) Math.hypot(dx, dz);
            if (len < 0.01f) return;
            float px = -dz / len * w / 2, pz = dx / len * w / 2;
            quad(x0 - px, y, z0 - pz, x0 + px, y, z0 + pz,
                    x1 + px, y, z1 + pz, x1 - px, y, z1 - pz, color);
        }
        void ring(float cx, float cy, float cz, float r, int color, float rot) {
            for (int i = 0; i < 28; i++) {
                double a = rot + i * Math.PI * 2 / 28, a2 = rot + (i + 1) * Math.PI * 2 / 28;
                float r0 = r * 0.88f;
                quad(cx + (float) Math.cos(a) * r0, cy, cz + (float) Math.sin(a) * r0,
                        cx + (float) Math.cos(a) * r, cy, cz + (float) Math.sin(a) * r,
                        cx + (float) Math.cos(a2) * r, cy, cz + (float) Math.sin(a2) * r,
                        cx + (float) Math.cos(a2) * r0, cy, cz + (float) Math.sin(a2) * r0, color);
            }
        }
        void octahedron(float cx, float cy, float cz, float r, int color) {
            float[][] p = {{cx, cy + r, cz}, {cx, cy - r, cz},
                    {cx + r, cy, cz}, {cx - r, cy, cz}, {cx, cy, cz + r}, {cx, cy, cz - r}};
            int[][] f = {{0,2,4},{0,4,3},{0,3,5},{0,5,2},{1,4,2},{1,3,4},{1,5,3},{1,2,5}};
            for (int[] face : f)
                tri(p[face[0]][0], p[face[0]][1], p[face[0]][2],
                        p[face[1]][0], p[face[1]][1], p[face[1]][2],
                        p[face[2]][0], p[face[2]][1], p[face[2]][2], color);
        }
        void writeTo(ByteBuffer out) { writeTo(out, count); }
        void writeTo(ByteBuffer out, int verts) {
            for (int i = 0; i < verts; i++) {
                int o = i * 11;
                out.putFloat(data[o]); out.putFloat(data[o + 1]); out.putFloat(data[o + 2]);
                writeTangentQuat(out, data[o + 3], data[o + 4], data[o + 5]);
                out.putFloat(data[o + 6]); out.putFloat(data[o + 7]);
                out.putFloat(data[o + 8]); out.putFloat(data[o + 9]);
            }
        }
        /** Quaternion tangent (x,y,z,w) dont l'axe Z = normale (pattern FilamentWorldView). */
        private void writeTangentQuat(ByteBuffer out, float nx, float ny, float nz) {
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-6f) { nx = 0; ny = 1; nz = 0; len = 1; }
            nx /= len; ny /= len; nz /= len;
            float ax = Math.abs(ny) < 0.9f ? 0 : 1, ay = Math.abs(ny) < 0.9f ? 1 : 0, az = 0;
            float tx = ay * nz - az * ny, ty = az * nx - ax * nz, tz = ax * ny - ay * nx;
            float tl = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
            if (tl < 1e-6f) { tx = 1; ty = 0; tz = 0; tl = 1; }
            tx /= tl; ty /= tl; tz /= tl;
            float bx = ny * tz - nz * ty, by = nz * tx - nx * tz, bz = nx * ty - ny * tx;
            float m00 = tx, m01 = bx, m02 = nx;
            float m10 = ty, m11 = by, m12 = ny;
            float m20 = tz, m21 = bz, m22 = nz;
            float trace = m00 + m11 + m22;
            float qx, qy, qz, qw;
            if (trace > 0) {
                float s = (float) Math.sqrt(trace + 1) * 2;
                qw = 0.25f * s; qx = (m21 - m12) / s; qy = (m02 - m20) / s; qz = (m10 - m01) / s;
            } else if (m00 > m11 && m00 > m22) {
                float s = (float) Math.sqrt(1 + m00 - m11 - m22) * 2;
                qw = (m21 - m12) / s; qx = 0.25f * s; qy = (m01 + m10) / s; qz = (m02 + m20) / s;
            } else if (m11 > m22) {
                float s = (float) Math.sqrt(1 + m11 - m00 - m22) * 2;
                qw = (m02 - m20) / s; qx = (m01 + m10) / s; qy = 0.25f * s; qz = (m12 + m21) / s;
            } else {
                float s = (float) Math.sqrt(1 + m22 - m00 - m11) * 2;
                qw = (m10 - m01) / s; qx = (m02 + m20) / s; qy = (m12 + m21) / s; qz = 0.25f * s;
            }
            out.putFloat(qx); out.putFloat(qy); out.putFloat(qz); out.putFloat(qw);
        }
    }

    @Override protected void onDetachedFromWindow() {
        active = false;
        try { uiHelper.detach(); } catch (Throwable ignored) {}
        super.onDetachedFromWindow();
    }
}
