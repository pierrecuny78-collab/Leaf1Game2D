package com.leafvibe.leaf1game2d;

import android.content.Context;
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
import com.google.android.filament.Skybox;
import com.google.android.filament.SwapChain;
import com.google.android.filament.VertexBuffer;
import com.google.android.filament.View;
import com.google.android.filament.Viewport;
import com.google.android.filament.TransformManager;
import com.google.android.filament.gltfio.AssetLoader;
import com.google.android.filament.gltfio.FilamentAsset;
import com.google.android.filament.gltfio.Gltfio;
import com.google.android.filament.gltfio.ResourceLoader;
import com.google.android.filament.gltfio.UbershaderProvider;
import com.google.android.filament.android.UiHelper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/**
 * Leaf of Legend 29.0 — DÉLÈGUE au repli OpenGL sprites : les matériaux
 * Filament embarqués (leaf_pbr*.filamat) n'ont aucun paramètre sampler,
 * donc aucun sprite détouré texturé n'est possible sur ce chemin sans
 * recompiler un matériau (matc absent, assets hors périmètre). Plutôt que
 * d'afficher le royaume en volumes géométriques, ce constructeur signale
 * l'échec et MainActivity bascule sur World3DView (sol 3D + billboards
 * raid25/buildings+pets_hd+cards, même caméra orbite/zoom/pan, placement
 * conservé). Repasser SPRITE_MODE_29 à false réactive l'ancien rendu PBR
 * (sol seulement depuis la suppression des volumes dans World3DGeometry).
 * (Historique 19.0 — rendu PBR Filament aligné concepts pets, sans Godot.)
 * Même contrat que World3DView (caméra, avatar, picking, scène) pour garder
 * gameplay/sauvegarde 16.0. Repli OpenGL/Canvas géré par MainActivity si
 * l'initialisation échoue. Mesh statique reconstruit seulement si la scène
 * change ; sous-ensemble animé + dynamique déformés CPU à cadence bornée,
 * jamais de rebuild du monde sous le doigt (gestes = caméra seulement).
 */
public final class FilamentWorldView extends SurfaceView implements Choreographer.FrameCallback, World3DRenderer {
    public interface FailureListener { void onFilamentFailed(Throwable t); }
    /** 29.0 true = royaume en sprites détourés via World3DView (voir ci-dessus). */
    private static final boolean SPRITE_MODE_29 = true;

    private final UiHelper uiHelper = new UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK);
    private FailureListener failureListener;
    private Engine engine; private Renderer renderer; private Scene scene;
    private View view; private Camera camera; private SwapChain swapChain;
    private Material matOpaque, matTransparent;
    private MaterialInstance instOpaque, instTransparent, instGlow;
    private int cameraEntity, sunEntity, fillEntity;
    private AssetLoader gltfLoader; private ResourceLoader gltfResources;
    private final List<FilamentAsset> galleryAssets = new ArrayList<>();
    private final List<float[]> galleryPos = new ArrayList<>();
    private final Map<Integer,float[]> nodeBaseTransforms = new HashMap<>(); // 21.0 nœuds nommés
    private UbershaderProvider gltfMaterials; private FilamentAsset demoAsset;
    public volatile boolean glbDemoLoaded = false;
    public volatile int glbGalleryLoaded = 0;
    private static final class Group {
        final List<Integer> entities = new ArrayList<>();
        final List<VertexBuffer> vbs = new ArrayList<>();
        final List<IndexBuffer> ibs = new ArrayList<>();
    }
    private Group baseGroup = new Group(), animGroup = new Group();
    private Group dynGroup = new Group(), markerGroup = new Group();
    private boolean ready = false, active = false, framePosted = false, failed = false;
    private int surfaceW = 1, surfaceH = 1;

    private volatile List<World3DGeometry.Entity> entities = new ArrayList<>();
    private volatile List<World3DGeometry.Pet> pets = new ArrayList<>();
    private volatile int selectedUid = -1, theme = 2, quality = 3, weather = 0, districts = 1, islandRing = 0;
    private volatile boolean calm = false, night = false;
    private volatile float avatarX = 0, avatarZ = 8, targetX = -999, targetZ = -999;
    private volatile float velX = 0, velZ = 0, joyX = 0, joyZ = 0;
    private volatile float yaw = 0.65f, pitch = 0.82f, distance = 52f, centerX = 0, centerZ = 0;
    private volatile float tYaw = 0.65f, tPitch = 0.82f, tDistance = 52f, tCenterX = 0, tCenterZ = 0;
    private volatile long staticVersion = 0, dynamicVersion = 0, petsSignature = 0;
    private long builtStatic = -1, builtDynamic = -1;
    private int builtQuality = -1, effectiveQuality = 1;
    private World3DGeometry.Mesh staticMesh, dynamicMesh, markerMesh;
    
    private long lastFrame = 0, startTime = SystemClock.uptimeMillis(), lastAnimUpload = 0;
    private float fpsEma = 60f;
    private int drawnTriangles = 0;
    private final float[] proj = new float[16], viewM = new float[16], mvp = new float[16], inv = new float[16];
    private final float[] lastMvp = new float[16], lastInverse = new float[16];
    private volatile boolean hasMvp = false;

    public FilamentWorldView(Context context) {
        super(context);
        if (SPRITE_MODE_29) {
            // Aucune initialisation moteur/GLB : échec signalé dès que
            // MainActivity pose son FailureListener (setFailureListener),
            // qui crée alors World3DView en repli sprites.
            failed = true; ready = false;
            return;
        }
        uiHelper.setRenderCallback(new UiHelper.RendererCallback() {
            @Override public void onNativeWindowChanged(Surface surface) {
                try {
                    if (swapChain != null) { engine.destroySwapChain(swapChain); swapChain = null; }
                    swapChain = engine.createSwapChain(surface);
                } catch (Throwable t) { fail(t); }
            }
            @Override public void onDetachedFromSurface() {
                try {
                    if (swapChain != null) { engine.destroySwapChain(swapChain); swapChain = null; }
                } catch (Throwable ignored) {}
            }
            @Override public void onResized(int width, int height) {
                surfaceW = Math.max(1, width); surfaceH = Math.max(1, height);
                if (view != null) view.setViewport(new Viewport(0, 0, surfaceW, surfaceH));
                if (camera != null) camera.setProjection(55.0, (double) surfaceW / surfaceH, 0.5, 260.0, Camera.Fov.VERTICAL);
            }
        });
        try {
            Filament.init();
            engine = Engine.create(Engine.Backend.OPENGL);
            renderer = engine.createRenderer();
            scene = engine.createScene();
            view = engine.createView();
            cameraEntity = EntityManager.get().create();
            camera = engine.createCamera(cameraEntity);
            view.setScene(scene); view.setCamera(camera);
            view.setPostProcessingEnabled(true);
            view.setAntiAliasing(View.AntiAliasing.FXAA);
            View.BloomOptions bloom = new View.BloomOptions();
            bloom.enabled = true; bloom.strength = 0.28f; bloom.highlight = 1.0f;
            view.setBloomOptions(bloom);
            View.FogOptions fog = new View.FogOptions();
            fog.enabled = true; fog.distance = 95f; fog.cutOffDistance = 190f;
            fog.maximumOpacity = 0.45f; fog.color = new float[]{0.62f, 0.85f, 0.98f}; // jour joyeux
            view.setFogOptions(fog);
            View.AmbientOcclusionOptions ao = new View.AmbientOcclusionOptions();
            ao.enabled = true; ao.radius = 0.55f; ao.intensity = 0.85f;
            view.setAmbientOcclusionOptions(ao);
            try {
                com.google.android.filament.ColorGrading grading = new com.google.android.filament.ColorGrading.Builder()
                        .toneMapping(com.google.android.filament.ColorGrading.ToneMapping.ACES)
                        .exposure(0.12f).contrast(1.06f).vibrance(1.12f).saturation(1.08f)
                        .build(engine);
                view.setColorGrading(grading);
                View.DynamicResolutionOptions dyn = new View.DynamicResolutionOptions();
                dyn.enabled = true; dyn.minScale = 0.72f; dyn.maxScale = 1.0f;
                dyn.quality = View.QualityLevel.MEDIUM;
                view.setDynamicResolutionOptions(dyn);
                View.MultiSampleAntiAliasingOptions msaa = new View.MultiSampleAntiAliasingOptions();
                msaa.enabled = true; msaa.sampleCount = 4;
                view.setMultiSampleAntiAliasingOptions(msaa);
            } catch (Throwable ignored) { /* FXAA/bloom/AO restent actifs */ }
            Renderer.ClearOptions clear = new Renderer.ClearOptions();
            clear.clearColor = new float[]{0.45f, 0.78f, 0.98f, 1f}; clear.clear = true; // ciel bleu jour
            renderer.setClearOptions(clear);

            matOpaque = loadMaterial("materials/leaf_pbr.filamat.b64");
            matTransparent = loadMaterial("materials/leaf_pbr_transparent.filamat.b64");
            instOpaque = matOpaque.createInstance();
            instOpaque.setParameter("roughness", 0.58f);
            instOpaque.setParameter("metallic", 0.06f);
            instOpaque.setParameter("emissiveBoost", 0.0f);
            instTransparent = matTransparent.createInstance();
            instTransparent.setParameter("roughness", 0.32f);
            instTransparent.setParameter("metallic", 0.02f);
            instTransparent.setParameter("emissiveBoost", 0.10f);
            instGlow = matTransparent.createInstance();
            instGlow.setParameter("roughness", 0.25f);
            instGlow.setParameter("metallic", 0.10f);
            instGlow.setParameter("emissiveBoost", 0.55f);

            Skybox skybox = new Skybox.Builder().color(0.45f, 0.78f, 0.98f, 1f).build(engine);
            scene.setSkybox(skybox);
            IndirectLight ibl = new IndirectLight.Builder()
                    .irradiance(3, new float[]{0.55f,0.65f,0.85f, 0.25f,0.35f,0.55f, 0.10f,0.18f,0.32f,
                            0.45f,0.55f,0.75f, 0.20f,0.30f,0.50f, 0.08f,0.15f,0.28f,
                            0.50f,0.60f,0.80f, 0.22f,0.32f,0.52f})
                    .intensity(28000f).build(engine);
            scene.setIndirectLight(ibl);

            sunEntity = EntityManager.get().create();
            new LightManager.Builder(LightManager.Type.SUN)
                    .color(1f, 0.94f, 0.82f).intensity(105000f)
                    .direction(-0.45f, -1f, -0.35f).castShadows(true)
                    .build(engine, sunEntity);
            scene.addEntity(sunEntity);
            fillEntity = EntityManager.get().create();
            new LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(0.65f, 0.78f, 1f).intensity(18000f)
                    .direction(0.55f, -0.65f, 0.45f).castShadows(false)
                    .build(engine, fillEntity);
            scene.addEntity(fillEntity);
            loadGlbDemo();
            ready = true;
        } catch (Throwable t) {
            failed = true;
            post(() -> fail(t));
        }
        uiHelper.attachTo(this);
    }


    /** 19.0 galerie des 16 lignées: GLB procéduraux sculptés/texturés NON-IA,
     *  remplaçables 1 par 1 par les GLB TRELLIS.2. Échec isolé par modèle. */
    private byte[] readAsset(String path) throws Exception {
        try (InputStream in = getContext().getAssets().open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
    private void loadGlbDemo() {
        try {
            Gltfio.init();
            gltfMaterials = new UbershaderProvider(engine);
            gltfLoader = new AssetLoader(engine, gltfMaterials, EntityManager.get());
            gltfResources = new ResourceLoader(engine);
            String[] names = {"pyrofang","umbrastinger","hydroserpent","terratortoise",
                    "voltwing","luxlantern","kryscrab","lunafox","pyroape","solfin",
                    "rubyspider","sylstag","umbrashark","lunadragon","terragolem","leafwyvern"};
            for (int i = 0; i < names.length; i++) {
                try {
                    int stage = (i % 4 == 3) ? 5 : 3;
                    byte[] bytes = readAsset("models/lineages/" + names[i] + "-stage" + stage + ".glb");
                    ByteBuffer bb = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
                    bb.put(bytes); bb.flip();
                    FilamentAsset asset = gltfLoader.createAsset(bb);
                    if (asset == null) continue;
                    gltfResources.loadResources(asset);
                    for (int e : asset.getEntities()) scene.addEntity(e);
                    double a = i * Math.PI * 2 / names.length + 0.18;
                    float radius = (i % 2 == 0) ? 13.5f : 17.5f;
                    float x = (float) Math.cos(a) * radius, z = (float) Math.sin(a) * radius * 0.88f;
                    float scale = stage == 5 ? 1.05f : 1.6f; // 21 GLB royaume grands et visibles
                    galleryAssets.add(asset);
                    galleryPos.add(new float[]{x, z, (float) (-a + Math.PI / 2), scale, i});
                    if (demoAsset == null) demoAsset = asset;
                } catch (Throwable ignored) { /* un modèle absent ne casse pas le monde */ }
            }
            glbGalleryLoaded = galleryAssets.size();
            glbDemoLoaded = glbGalleryLoaded > 0;
            updateGalleryTransforms(0f);
        } catch (Throwable ignored) {
            glbDemoLoaded = false; glbGalleryLoaded = 0;
        }
    }
    /** 21.0 GLB vivants : respiration/flottement/tilt/squash racine, Animator glTF
     *  si le modèle est riggé, sinon rotation procédurale des nœuds nommés
     *  wing/aile, tail/queue, head/tete, leg/patte, jaw/machoire (templates 2000x10). */
    private void updateGalleryTransforms(float time) {
        if (engine == null || galleryAssets.isEmpty()) return;
        TransformManager tm = engine.getTransformManager();
        for (int i = 0; i < galleryAssets.size(); i++) {
            FilamentAsset asset = galleryAssets.get(i); float[] pos = galleryPos.get(i);
            int root = asset.getRoot();
            if (!tm.hasComponent(root)) continue;
            float seed = pos[4] * 1.31f;
            float bob = calm ? 0f : (float) Math.sin(time * 2.1f + seed) * 0.20f
                    + (float) Math.max(0, Math.sin(time * 0.9f + seed * 2f)) * 0.12f;
            float y = World3DGeometry.terrainHeight(pos[0], pos[1], theme) + 0.12f + bob;
            float breathe = calm ? 1f : 1f + (float) Math.sin(time * 2.6f + seed) * 0.035f;
            float[] m = new float[16];
            Matrix.setIdentityM(m, 0);
            Matrix.translateM(m, 0, pos[0], y, pos[1]);
            Matrix.rotateM(m, 0, (float) Math.toDegrees(pos[2]) + (calm ? 0f : (float) Math.sin(time * 0.8f + seed) * 11f), 0f, 1f, 0f);
            if (!calm) {
                Matrix.rotateM(m, 0, (float) Math.sin(time * 1.7f + seed) * 4.5f, 1f, 0f, 0f); // tête/corps avant-arrière
                Matrix.rotateM(m, 0, (float) Math.sin(time * 2.3f + seed * 1.7f) * 3.5f, 0f, 0f, 1f); // roulis ailes
            }
            Matrix.scaleM(m, 0, pos[3] * breathe, pos[3] * (2f - breathe), pos[3] * breathe);
            tm.setTransform(tm.getInstance(root), m);
            try {
                com.google.android.filament.gltfio.Animator animator = asset.getInstance().getAnimator();
                if (animator != null && animator.getAnimationCount() > 0) {
                    float dur = Math.max(0.1f, animator.getAnimationDuration(0));
                    animator.applyAnimation(0, calm ? 0f : (time + seed) % dur);
                    animator.updateBoneMatrices();
                } else if (!calm) {
                    for (int e : asset.getEntities()) {
                        if (e == root || !tm.hasComponent(e)) continue;
                        String name = asset.getName(e);
                        if (name == null) continue;
                        String n = name.toLowerCase(Locale.ROOT);
                        float ang = 0f; float ax=1f, ay=0f, az=0f;
                        if (n.contains("wing") || n.contains("aile")) { ang=(float)Math.sin(time*6f+seed)*22f; az=1f; ax=0f; }
                        else if (n.contains("tail") || n.contains("queue")) { ang=(float)Math.sin(time*3.4f+seed)*16f; ay=1f; ax=0f; }
                        else if (n.contains("head") || n.contains("tete") || n.contains("tête")) { ang=(float)Math.sin(time*1.9f+seed)*9f; ay=1f; ax=0f; }
                        else if (n.contains("jaw") || n.contains("machoire") || n.contains("mâchoire")) { ang=(float)Math.max(0,Math.sin(time*2.8f+seed))*13f; }
                        else if (n.contains("leg") || n.contains("patte")) { ang=(float)Math.sin(time*4.6f+seed+(n.contains("l")?0:Math.PI))*15f; }
                        else continue;
                        float[] base = nodeBaseTransforms.get(e);
                        if (base == null) { base = new float[16]; tm.getTransform(tm.getInstance(e), base); nodeBaseTransforms.put(e, base); }
                        float[] rot = new float[16]; Matrix.setRotateM(rot,0,ang,ax,ay,az);
                        float[] out = new float[16]; Matrix.multiplyMM(out,0,base,0,rot,0);
                        tm.setTransform(tm.getInstance(e), out);
                    }
                }
            } catch (Throwable ignored) { /* un GLB sans rig ne casse pas la galerie */ }
        }
    }

    public void setFailureListener(FailureListener l) { failureListener = l; if (failed && l != null) post(() -> l.onFilamentFailed(new IllegalStateException("Filament init"))); }
    private void fail(Throwable t) {
        if (failed && ready) return;
        failed = true; ready = false;
        if (failureListener != null) failureListener.onFilamentFailed(t);
    }
    private Material loadMaterial(String asset) throws Exception {
        try (InputStream in = getContext().getAssets().open(asset)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            // Matériau stocké en base64 texte : push GitHub snapshot UTF-8 possible.
            byte[] bytes = android.util.Base64.decode(out.toByteArray(), android.util.Base64.DEFAULT);
            ByteBuffer bb = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
            bb.put(bytes); bb.flip();
            return new Material.Builder().payload(bb, bytes.length).build(engine);
        }
    }

    public boolean isReady() { return ready && !failed; }
    public void setActive(boolean on) {
        active = on;
        if (on && !framePosted) { framePosted = true; Choreographer.getInstance().postFrameCallback(this); }
    }
    public void onResume() { setActive(active); }
    public void onPause() { /* Choreographer s'arrête via active=false côté MainActivity */ }

    public void setScene(List<World3DGeometry.Entity> e, List<World3DGeometry.Pet> p,
                         int selected, int theme, int quality, boolean calm, int districts) {
        setScene(e, p, selected, theme, quality, calm, districts, islandRing);
    }
    public void setScene(List<World3DGeometry.Entity> e, List<World3DGeometry.Pet> p,
                         int selected, int theme, int quality, boolean calm, int districts, int islandRing) {
        this.islandRing = Math.max(0, Math.min(6, islandRing));
        entities = e == null ? new ArrayList<>() : e;
        selectedUid = selected; this.theme = Math.max(0, Math.min(9, theme));
        this.quality = Math.max(0, Math.min(3, quality)); this.calm = calm;
        this.districts = Math.max(0, Math.min(6, districts));
        staticVersion++;
        List<World3DGeometry.Pet> np = p == null ? new ArrayList<>() : p;
        long sig = np.size() * 1000003L + this.theme * 131L + this.quality;
        for (World3DGeometry.Pet pet : np)
            sig = sig * 31 + pet.seed + pet.element * 7L + pet.stage * 13L + pet.plan * 17L
                    + pet.variant * 19L + (pet.shiny ? 23 : 0) + (int) (pet.bubbleSize * 10);
        if (sig != petsSignature) { petsSignature = sig; pets = np; dynamicVersion++; }
    }
    public void setAvatar(float x, float z) { avatarX = x; avatarZ = z; velX = 0; velZ = 0; }
    public float avatarX() { return avatarX; }
    public float avatarZ() { return avatarZ; }
    public void setDestination(float x, float z) { targetX = x; targetZ = z; }
    public boolean hasDestination() { return targetX > -900; }
    public void setJoystick(float x, float z) {
        joyX = x; joyZ = z;
        if (x != 0 || z != 0) { targetX = -999; targetZ = -999; }
    }
    public void orbit(float dx, float dy) {
        tYaw -= dx * 0.0052f;
        tPitch = clamp(tPitch + dy * 0.0036f, 0.26f, 1.32f);
    }
    public void pan(float dx, float dy) {
        float s = tDistance * 0.0014f;
        float sin = (float) Math.sin(tYaw), cos = (float) Math.cos(tYaw);
        float lim = 30 + islandRing * 4.5f;
        tCenterX = clamp(tCenterX + (-dx * cos + dy * sin) * s, -lim, lim);
        tCenterZ = clamp(tCenterZ + (dx * sin + dy * cos) * s, -(lim - 2), lim - 2);
    }
    public void zoom(float factor) {
        if (factor < 0.996f || factor > 1.004f)
            tDistance = clamp(tDistance / clamp(factor, 0.82f, 1.22f), 18f, 88f + islandRing * 9f);
    }
    public void recenter() { tCenterX = avatarX; tCenterZ = avatarZ; tYaw = 0.65f; tPitch = 0.82f; tDistance = 52f; }
    public void cycleWeather() { weather = (weather + 1) % 4; staticVersion++; }
    public int weather() { return weather; }
    public void toggleNight() { night = !night; }
    public boolean night() { return night; }
    public String stats() {
        return Math.round(fpsEma) + " fps • " + drawnTriangles + " tris • Filament PBR + " + glbGalleryLoaded + "/16 lignées GLB" + (glbDemoLoaded ? " OK" : " fallback") + " • Q"
                + effectiveQuality + (quality == 3 ? " auto" : "");
    }
    private static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }

    public float[] project(float x, float y, float z) {
        if (!hasMvp || getWidth() == 0) return null;
        float[] in = {x, y, z, 1f}, out = new float[4];
        Matrix.multiplyMV(out, 0, lastMvp, 0, in, 0);
        if (out[3] <= 0.01f) return null;
        return new float[]{(out[0] / out[3] * 0.5f + 0.5f) * getWidth(),
                (0.5f - out[1] / out[3] * 0.5f) * getHeight(), out[3]};
    }
    public float[] groundPoint(float sx, float sy) {
        if (!hasMvp || getWidth() == 0 || getHeight() == 0) return null;
        float nx = sx / getWidth() * 2f - 1f, ny = 1f - sy / getHeight() * 2f;
        float[] near = unproject(nx, ny, -1f), far = unproject(nx, ny, 1f);
        if (near == null || far == null || Math.abs(far[1] - near[1]) < 1e-5f) return null;
        float t = -near[1] / (far[1] - near[1]);
        if (t < 0 || t > 2) return null;
        float lim = 36 + islandRing * 4.5f;
        return new float[]{clamp(near[0] + (far[0] - near[0]) * t, -lim, lim),
                clamp(near[2] + (far[2] - near[2]) * t, -(lim - 2), lim - 2)};
    }
    private float[] unproject(float x, float y, float z) {
        float[] in = {x, y, z, 1f}, out = new float[4];
        Matrix.multiplyMV(out, 0, lastInverse, 0, in, 0);
        if (Math.abs(out[3]) < 1e-6f) return null;
        return new float[]{out[0] / out[3], out[1] / out[3], out[2] / out[3]};
    }
    public World3DGeometry.Entity pick(float sx, float sy) {
        World3DGeometry.Entity best = null; float bestD = 90f;
        for (World3DGeometry.Entity e : entities) {
            float[] pr = project(e.x, World3DGeometry.terrainHeight(e.x, e.z, theme) + 2.2f, e.z);
            if (pr == null) continue;
            float d = (float) Math.hypot(pr[0] - sx, pr[1] - sy);
            if (d < bestD) { bestD = d; best = e; }
        }
        return best;
    }

    private void stepAvatar(float dt) {
        float dx = joyX, dz = joyZ;
        if (dx == 0 && dz == 0 && targetX > -900) {
            dx = targetX - avatarX; dz = targetZ - avatarZ;
            float len = (float) Math.hypot(dx, dz);
            if (len < 0.45f) { targetX = -999; targetZ = -999; dx = 0; dz = 0; }
            else { float sp = Math.min(1f, len / 4f); dx = dx / len * sp; dz = dz / len * sp; }
        }
        float speed = 8.0f;
        float k = 1f - (float) Math.exp(-dt * 7f);
        velX += (dx * speed - velX) * k;
        velZ += (dz * speed - velZ) * k;
        if (Math.abs(velX) < 0.02f && Math.abs(velZ) < 0.02f) { velX = 0; velZ = 0; return; }
        for (int i = 0; i < 2; i++) {
            float[] next = World3DGeometry.collide(avatarX + velX * dt / 2,
                    avatarZ + velZ * dt / 2, entities, islandRing);
            avatarX = next[0]; avatarZ = next[1];
        }
    }
    private void stepCamera(float dt) {
        float k = 1f - (float) Math.exp(-dt * 9f);
        yaw += (tYaw - yaw) * k; pitch += (tPitch - pitch) * k;
        distance += (tDistance - distance) * k;
        centerX += (tCenterX - centerX) * k; centerZ += (tCenterZ - centerZ) * k;
    }

    @Override public void doFrame(long frameTimeNanos) {
        framePosted = false;
        if (!active || failed) return;
        framePosted = true;
        Choreographer.getInstance().postFrameCallback(this);
        if (!ready || swapChain == null || !uiHelper.isReadyToRender()) return;
        try {
            long now = SystemClock.uptimeMillis();
            float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1000f);
            lastFrame = now;
            if (dt > 0) fpsEma = fpsEma * 0.92f + (1f / dt) * 0.08f;
            stepAvatar(dt); stepCamera(dt);
            effectiveQuality = quality == 3 ? (fpsEma < 28 ? 0 : fpsEma < 45 ? 1 : 2) : quality;
            rebuildIfNeeded(now);
            updateGalleryTransforms((now - startTime) / 1000f);
            updateCameraAndLights();
            if (renderer.beginFrame(swapChain, frameTimeNanos)) {
                renderer.render(view);
                renderer.endFrame();
            }
        } catch (Throwable t) { fail(t); }
    }

    private void updateCameraAndLights() {
        float eyeX = centerX + (float) (Math.sin(yaw) * Math.cos(pitch)) * distance;
        float eyeY = 2f + (float) Math.sin(pitch) * distance;
        float eyeZ = centerZ + (float) (Math.cos(yaw) * Math.cos(pitch)) * distance;
        camera.lookAt(eyeX, eyeY, eyeZ, centerX, 1.5f, centerZ, 0, 1, 0);
        // Matrices Android pour picking/projection identiques à l'ancien rendu.
        float aspect = (float) surfaceW / Math.max(1, surfaceH);
        Matrix.perspectiveM(proj, 0, 55f, aspect, 0.5f, 260f);
        Matrix.setLookAtM(viewM, 0, eyeX, eyeY, eyeZ, centerX, 1.5f, centerZ, 0, 1, 0);
        Matrix.multiplyMM(mvp, 0, proj, 0, viewM, 0);
        Matrix.invertM(inv, 0, mvp, 0);
        System.arraycopy(mvp, 0, lastMvp, 0, 16);
        System.arraycopy(inv, 0, lastInverse, 0, 16);
        hasMvp = true;
        // Jour/nuit : ciel + soleil.
        if (scene.getSkybox() != null) {
            // Skybox couleur fixe ; la nuit passe par lumière/fog plus sombres.
        }
        engine.getLightManager().setIntensity(engine.getLightManager().getInstance(sunEntity), night ? 12000f : 105000f);
        engine.getLightManager().setColor(engine.getLightManager().getInstance(sunEntity),
                night ? 0.55f : 1f, night ? 0.65f : 0.94f, night ? 1f : 0.82f);
        Renderer.ClearOptions clear = new Renderer.ClearOptions();
        clear.clearColor = night ? new float[]{0.04f, 0.08f, 0.20f, 1f} : new float[]{0.45f, 0.78f, 0.98f, 1f};
        clear.clear = true;
        renderer.setClearOptions(clear);
    }

    private void rebuildIfNeeded(long now) {
        boolean needStatic = builtStatic != staticVersion || builtQuality != effectiveQuality;
        boolean needDynamic = builtDynamic != dynamicVersion || builtQuality != effectiveQuality;
        boolean animTick = !calm && now - lastAnimUpload > 50; // 20 Hz déformation CPU bornée
        if (!needStatic && !needDynamic && !animTick) { updateDynamicTransform(); return; }
        if (needStatic) {
            staticMesh = World3DGeometry.buildStatic(entities, selectedUid, theme,
                    effectiveQuality, weather, districts, islandRing);
            builtStatic = staticVersion;
        }
        if (needDynamic) {
            dynamicMesh = World3DGeometry.buildDynamic(pets, theme, effectiveQuality);
            markerMesh = World3DGeometry.buildMarker(theme);
            builtDynamic = dynamicVersion;
        }
        builtQuality = effectiveQuality;
        lastAnimUpload = now;
        float time = (now - startTime) / 1000f;
        if (needStatic || needDynamic) uploadBase(time);
        uploadAnimated(time);
        updateDynamicTransform();
    }

    private void updateDynamicTransform() {
        if (engine == null) return;
        float y = World3DGeometry.terrainHeight(avatarX, avatarZ, theme);
        float[] m = new float[16];
        Matrix.setIdentityM(m, 0);
        Matrix.translateM(m, 0, avatarX, y, avatarZ);
        for (int e : dynGroup.entities) {
            int inst = engine.getTransformManager().getInstance(e);
            if (inst != 0) engine.getTransformManager().setTransform(inst, m);
        }
        float mx = targetX > -900 ? targetX : avatarX;
        float mz = targetZ > -900 ? targetZ : avatarZ;
        Matrix.setIdentityM(m, 0);
        Matrix.translateM(m, 0, mx, World3DGeometry.terrainHeight(mx, mz, theme) + 0.15f, mz);
        for (int e : markerGroup.entities) {
            int inst = engine.getTransformManager().getInstance(e);
            if (inst != 0) engine.getTransformManager().setTransform(inst, m);
        }
    }

    private void clearGroup(Group g) {
        for (int e : g.entities) { scene.removeEntity(e); EntityManager.get().destroy(e); }
        for (VertexBuffer vb : g.vbs) engine.destroyVertexBuffer(vb);
        for (IndexBuffer ib : g.ibs) engine.destroyIndexBuffer(ib);
        g.entities.clear(); g.vbs.clear(); g.ibs.clear();
    }

    private void uploadBase(float time) {
        clearGroup(baseGroup);
        drawnTriangles = 0;
        if (staticMesh != null) {
            addMesh(staticMesh, time, false, 1, baseGroup); // base non animée, une fois
            drawnTriangles += staticMesh.triangles();
        }
        if (dynamicMesh != null) drawnTriangles += dynamicMesh.triangles();
    }

    private void uploadAnimated(float time) {
        clearGroup(animGroup); clearGroup(dynGroup); clearGroup(markerGroup);
        if (staticMesh != null) addMesh(staticMesh, time, false, 2, animGroup);
        if (dynamicMesh != null) addMesh(dynamicMesh, time, false, 0, dynGroup);
        if (markerMesh != null && targetX > -900) addMesh(markerMesh, time, true, 0, markerGroup);
    }

    private static boolean animatedPart(float part) {
        return part > 0.5f && !(part > 4.5f && part < 5.5f);
    }

    /** Convertit un mesh stride 11 en renderables Filament opaque/transparent/glow.
     *  filter: 0 tout, 1 base statique, 2 parties animées seulement. */
    private void addMesh(World3DGeometry.Mesh mesh, float time, boolean glowOnly, int filter, Group group) {
        for (int pass = 0; pass < 3; pass++) {
            int count = 0;
            for (int i = 0; i < mesh.data.length; i += World3DGeometry.STRIDE * 3) {
                float part = mesh.data[i + 10], alpha = mesh.data[i + 9];
                if (filter == 1 && animatedPart(part)) continue;
                if (filter == 2 && !animatedPart(part)) continue;
                int p = glowOnly ? 2 : (part > 4.5f && part < 5.5f ? 2 : alpha < 0.99f ? 1 : 0);
                if (p == pass) count += 3;
            }
            if (count == 0) continue;
            ByteBuffer vbData = ByteBuffer.allocateDirect(count * 44).order(ByteOrder.nativeOrder());
            ByteBuffer ibData = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder());
            int vi = 0;
            for (int i = 0; i < mesh.data.length; i += World3DGeometry.STRIDE * 3) {
                float part = mesh.data[i + 10], alpha = mesh.data[i + 9];
                if (filter == 1 && animatedPart(part)) continue;
                if (filter == 2 && !animatedPart(part)) continue;
                int p = glowOnly ? 2 : (part > 4.5f && part < 5.5f ? 2 : alpha < 0.99f ? 1 : 0);
                if (p != pass) continue;
                for (int v = 0; v < 3; v++) {
                    int o = i + v * World3DGeometry.STRIDE;
                    float[] d = deform(mesh.data[o], mesh.data[o + 1], mesh.data[o + 2], part, time);
                    vbData.putFloat(d[0]); vbData.putFloat(d[1]); vbData.putFloat(d[2]);
                    float[] q = tangentQuat(mesh.data[o + 3], mesh.data[o + 4], mesh.data[o + 5]);
                    vbData.putFloat(q[0]); vbData.putFloat(q[1]); vbData.putFloat(q[2]); vbData.putFloat(q[3]);
                    vbData.putFloat(clamp(mesh.data[o + 6], 0, 1));
                    vbData.putFloat(clamp(mesh.data[o + 7], 0, 1));
                    vbData.putFloat(clamp(mesh.data[o + 8], 0, 1));
                    vbData.putFloat(clamp(alpha, 0, 1));
                    ibData.putInt(vi++);
                }
            }
            vbData.flip(); ibData.flip();
            VertexBuffer vb = new VertexBuffer.Builder()
                    .vertexCount(count).bufferCount(1)
                    .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 44)
                    .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 12, 44)
                    .attribute(VertexBuffer.VertexAttribute.COLOR, 0, VertexBuffer.AttributeType.FLOAT4, 28, 44)
                    .build(engine);
            vb.setBufferAt(engine, 0, vbData);
            IndexBuffer ib = new IndexBuffer.Builder()
                    .indexCount(count).bufferType(IndexBuffer.Builder.IndexType.UINT).build(engine);
            ib.setBuffer(engine, ibData);
            group.vbs.add(vb); group.ibs.add(ib);
            int entity = EntityManager.get().create();
            MaterialInstance inst = pass == 0 ? instOpaque : pass == 1 ? instTransparent : instGlow;
            new RenderableManager.Builder(1)
                    .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, vb, ib)
                    .material(0, inst)
                    .boundingBox(new Box(0, 4, 0, 95, 35, 95))
                    .culling(false)
                    .castShadows(pass == 0)
                    .receiveShadows(true)
                    .build(engine, entity);
            scene.addEntity(entity);
            group.entities.add(entity);
        }
    }

    private float[] deform(float x, float y, float z, float part, float t) {
        if (calm) return new float[]{x, y, z};
        if (part > 0.5f && part < 1.5f) y += (float) Math.sin(t * 2.2 + x * 0.7 + z) * 0.055f;
        else if (part > 1.5f && part < 2.5f) y += (float) Math.sin(t * 7.0 + x * 1.7) * 0.16f;
        else if (part > 2.5f && part < 3.5f) x += (float) Math.sin(t * 2.6 + y * 1.8) * 0.045f;
        else if (part > 3.5f && part < 4.5f) {
            float f = (float) (t * 0.16 + x * 0.037 + z * 0.021);
            y += (f - (float) Math.floor(f)) * 1.15f;
            x += (float) Math.sin(t * 1.8 + z) * 0.08f;
        } else if (part > 5.5f && part < 6.5f) y += (float) Math.sin(t * 1.7 + x * 0.45 + z * 0.35) * 0.055f;
        else if (part > 6.5f && part < 7.5f) {
            float f = (float) (t * 0.35 + x * 0.013 + z * 0.017);
            y -= (f - (float) Math.floor(f)) * 7.0f;
            x += (float) Math.sin(t * 2.0 + z) * 0.12f;
        } else if (part > 7.5f && part < 8.5f) {
            z += (float) Math.sin(t * 6.0) * 0.22f;
            y += (float) Math.abs(Math.sin(t * 6.0)) * 0.06f;
        } else if (part > 8.5f) {
            z -= (float) Math.sin(t * 6.0) * 0.22f;
            y += (float) Math.abs(Math.cos(t * 6.0)) * 0.06f;
        }
        return new float[]{x, y, z};
    }

    /** Quaternion tangent (x,y,z,w) dont l'axe Z = normale, pour l'éclairage Filament. */
    private float[] tangentQuat(float nx, float ny, float nz) {
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-6f) { nx = 0; ny = 1; nz = 0; len = 1; }
        nx /= len; ny /= len; nz /= len;
        // Base orthonormée t,b,n puis conversion matrice -> quaternion.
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
        return new float[]{qx, qy, qz, qw};
    }

    @Override protected void onDetachedFromWindow() {
        active = false;
        if (!SPRITE_MODE_29) uiHelper.detach(); // jamais attaché en mode sprites
        super.onDetachedFromWindow();
    }
}
