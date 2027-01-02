package com.leafvibe.leaf1game2d;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Deque;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.Locale;

/**
 * LeafDragons — original dragon kingdom game.
 * All rules live in the C++ core (leaf::dragons, engine/src/dragons.cpp);
 * this activity renders the JSON snapshot and forwards touch commands.
 * LeafStudio2D (studio module) is untouched by this game.
 */
public class MainActivity extends Activity {
    private static final boolean NATIVE_READY;
    private static final String NATIVE_ERROR;
    static {
        boolean ok = false; String err = "";
        try { System.loadLibrary("leafengine"); ok = true; }
        catch (Throwable t) { err = String.valueOf(t); }
        NATIVE_READY = ok; NATIVE_ERROR = err;
    }
    private native String nativeDragonsCommand(String commandJson);
    // Legacy native entry points kept for compatibility with older tools.
    private native void nativeMove(int dx, int dy);
    private native void nativeCollectEgg();
    private native int nativeHatchEgg();
    private native void nativeRestoreHatched(int count);
    private native int nativeHatched();
    private native int nativeCreatureCount();
    private native int nativeLastHatchRarity();
    private native void nativeWinBattle();
    private native void nativeRestore(int coins, int xp, int level, int eggs);
    private native int[] nativeFrame();
    private native int nativeCoins();
    private native int nativeXp();
    private native int nativeLevel();
    private native int nativeEggs();

    private static final int SCR_KINGDOM = 0, SCR_DRAGONS = 1, SCR_INDEX = 2,
            SCR_ISLANDS = 3, SCR_EXPLORE = 4, SCR_BATTLE = 5, SCR_ADVENTURE = 6,
            SCR_MORE = 7, SCR_BREED = 8, SCR_ROUTE = 9, SCR_WORLD = 10,
            SCR_INTERIOR = 11, SCR_TITLES = 12, SCR_EVOLUTION = 13,
            SCR_SHOP = 14, SCR_CUSTOMIZE = 15, SCR_THEMED = 16, SCR_TOWERS = 17,
            SCR_STRUCTURES = 18, SCR_TRADE = 19, SCR_EVO_INDEX = 20, SCR_AGES = 21,
            SCR_INVENTORY = 22, SCR_EGGS = 23, SCR_TEAM = 24, SCR_MENU = 25, SCR_GUILD = 26,
            SCR_WORLD3D = 27, SCR_STRATEGY = 28, SCR_KINGDOM16 = 29, SCR_PET_DETAIL = 30,
            SCR_RAID25 = 31, SCR_RAID_BATTLE25 = 32, SCR_MODE26 = 33,
            SCR_ARENA27 = 34, SCR_CLAN27 = 35, SCR_SHEET27 = 36, SCR_KINGDOMS28 = 37,
            SCR_PLAY32 = 38, SCR_LEGEND33 = 39, SCR_ATELIER34 = 40, SCR_TITANS35 = 41,
            SCR_WAR36 = 42, SCR_EVO_TREE38 = 43, SCR_DEVELOP38 = 44, SCR_HYBRID42 = 45,
            SCR_DIM43 = 46, SCR_PICK44 = 47, SCR_OPP44 = 48,
            SCR_BUILD45 = 49, SCR_WILD45 = 50, SCR_SEARCH46 = 51, SCR_DEFIS47 = 52,
            SCR_EXPED48 = 53, SCR_ATELIER50 = 54; // 50 atelier de création
    private static final String[] NAV = {"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"};
    private static final int[] NAV_SCREENS = {SCR_MENU, SCR_WORLD3D, SCR_EGGS, SCR_BATTLE};
    private static final String[] DECOR_IDS = {"arbre", "rocher", "fontaine", "chateau",
            "tour", "nid", "portail_decor", "cristal", "ruine", "phare"};

    private JSONObject state;
    private int screen = SCR_MENU;
    private final Deque<Integer> navHistory = new ArrayDeque<>();
    private final Deque<Integer> navForward = new ArrayDeque<>();
    private int lastScreen = SCR_MENU;
    private boolean suppressHistory = false;
    private final Map<Integer, Float> scrollByScreen = new HashMap<>();
    private float scroll = 0f; // 15.1: jamais scrollFor() avant scrollByScreen (crash 15.0)
    private int attackScope = 0;
    private boolean breedShowResults = true, breedShowCatalog = false;
    private int eggsTab15 = 0; // 0 Œufs 1 Index 2 Élevage
    private float scrollFor(int scr) { if (scrollByScreen == null) return 0f; Float v = scrollByScreen.get(scr); return v == null ? 0f : v; }
    private void saveScroll() { if (scrollByScreen != null) scrollByScreen.put(screen, scroll); }
    private int selectedDragon = -1;
    private int breedA = -1, breedB = -1;
    private int shopElement = 0;
    private final Map<String, JSONObject> speciesMap = new HashMap<>();
    private int maxRarity = 4;
    private String indexQuery = "";
    private int indexElement = -1, indexRarity = -1, indexOwned = 0, indexPage = 0, indexPlan = -1, indexKind = -1, rivalPage = 0, indexSort = 0;
    private int breedElemA = -1, breedElemB = -1, breedPageA = 0, breedPageB = 0;
    private String breedQueryA = "", breedQueryB = "", breedPreviewKey = "", breedPreviewPending = "";
    private int themedSelected = 0, towerPickElement = -1;
    private int structureKind = 0, structurePage = 0, evoIndexPage = 0, evoIndexPlan = -1;
    private String structureSelectedKind = "", structureSelectedItem = "";
    private long loadingStart = System.currentTimeMillis();
    private String transitionTitle = "", transitionSubtitle = "", transitionIcon = "🐉";
    private long transitionStart = 0, transitionUntil = 0, transitionDuration = 0;
    private Runnable transitionClear = null; // 36 file unique annulable
    private boolean loadFailedSaveExisted = false; // 36 ne jamais écraser une save illisible
    private String lastPersistedSave = null; private boolean lastPersistedValid = false;
    private float questsAnchorY = -1f, dungeonAnchorY = -1f; // 36 ancres Quêtes/Donjons
    private boolean pendingQuestsJump = false;
    private String selectedSpecies = "";
    // 21.0 fiche pet plein écran : retour exact liste + navigation précédent/suivant
    private String detailSpeciesId = ""; private int detailDragonId = -1;
    private int detailReturnScreen = SCR_INDEX; private float detailReturnScroll = 0;
    private final List<String> detailListIds = new ArrayList<>();
    private boolean detailListDragons = false; private int detailStage = -1;
    private int evo38Stage = 0, evo38Branch = 0, dev38Tab = 0, coEvo38Partner = -1, dev38Page = 0;
    private List<JSONObject> indexCache = null;
    private String indexCacheKey = "";
    private int selectedPlacementUid = -1;
    private int selectedWorldUid = -1; private String selectedWorldItem = "", selectedWorldKind = "", selectedWorldLabel = "";
    private String interiorBuildingId = "", interiorBuildingLabel = "";
    private float camX = 0, camY = 0, camZoom = 1f;
    private int worldTab = 0, titleFamily = 0, titlePage = 0;
    private String titleQuery = "", indexTitle = "";
    private int evolutionMode = 0;
    private String decorSelected = "";
    private String shopCategory = "Dragons";
    private int shopElementFilter = -1;
    private boolean shopOffersOnly = false;
    private long hatchAnimUntil = 0;
    private int hatchDragonId = -1;
    private float islandSceneTop = 19, islandSceneBottom = 105;
    private boolean islandPan = false;
    private float avatarLocalX = 50f, avatarLocalY = 50f;
    private float avatarTargetX = -1f, avatarTargetY = -1f;
    private boolean avatarInit = false;
    private String searchQuery = "";
    private int sortMode = 0;
    private boolean favOnly = false;
    private String toastMsg = "";
    private long toastUntil = 0;
    private long rewardBurstUntil = 0;
    private boolean safeStartup = false;
    private String startupError = "";
    private FrameLayout rootLayout;
    private SharedPreferences prefs;
    private int profileSlot = 1;
    private GameView view;
    private LeafGLView glView;
    private World3DRenderer world3DView;
    private Raid3DView raid3DView;
    private RaidFilamentView raidFilamentView; // 30 raid pets GLB 3D (principal)
    private boolean raidFilamentFailed = false;
    private Raid25.Battle raidBattle;
    private Raid25.Assets raidAssets;
    private Raid25.Audio raidAudio;
    private JSONObject raidSelectedTarget;
    private JSONObject visit28Target;
    private String raidScope = "world";
    private int mode26 = 0; // 0 village 1 ville 2 arène 3 boss 4 campagne 5 MMO 6 raid 7 ligues/clan
    // 29 : showcase hebdo (duo auto, aperçu manuel) + rangées menu défilantes.
    private int showcaseDuo29 = -1;
    private int hubCat37 = -1; private float petYaw37 = 0f; private int cineFromStage37 = -1;
    private boolean kingdomMenu41=false, kingdomMore41=false, raidMore41=false, menuAll41=false, battleMore41=false;
    private int menuPet40Id = -1; private String menuReact40 = ""; private long menuReact40Start = 0;
    private float menuPet40Yaw = 0f, menuPet40Zoom = 1f;
    private float menuPet40X = -999, menuPet40Y = -999, menuPet40W = 0, menuPet40H = 0; // -1 auto semaine, 0 Soleil/Lune, 1 Épée/Bouclier
    private float menuRowA29 = 0f, menuRowB29 = 0f; // décalages horizontaux des rangées
    private float menuRowsTop29 = 0f, menuRowsBottom29 = 0f; // zone tactile des rangées
    private int social26Index = 0, boss26Wave = 1, mmo26Chat = 0;
    private long promotion26Until = 0;
    private final Arena27 arena27 = new Arena27();
    private final Play32 play32 = new Play32(); // 32 hub jeux jouables
    private final Legend33 legend33 = new Legend33(); // 33 arbre géant 2027
    private final Anime34 anime34 = new Anime34(); // 34 tout IA anime
    private final Titans35 titans35 = new Titans35(); // 35 titans IA massifs
    private final War36 war36 = new War36(); // 36 guerre/base/guilde Castle Clash originale
    private final Hybrid42 hybrid42 = new Hybrid42(); // 42 GDD hybride 5 piliers
    private final Dimensions43 dimensions43 = new Dimensions43(); // 43 dimensions
    private float menu43Pos = -1f, menu43Target = -1f; private boolean menu43Flip = false;
    private boolean menuSummon43 = false;
    private String pick44Context = "menu"; private int pick44Return = SCR_MENU;
    private String building45Id = ""; private int building45Tab = 0;
    private boolean arenaRecorded47 = false; // 47 record arène une fois
    private int opp45Tier = -1, opp45Shape = -1; // filtres adversaires 45
    private String pick44Query = ""; private int pick44Filter = 0, pick44Sort = 0;
    // 46 rassemblement : recherche universelle, favoris, récents, hub ouvert.
    private String search46Query = ""; private int search46Hub = -1, search46Show = 0, hub46Open = -1;
    // 48 : boutique unique (onglet courant), expédition, retour visuel récolte.
    private int shopTab48 = 3; // 0 Œufs 1 Nourriture 2 Objets 3 Bâtiments 4 Décor 5 Cosmétiques 6 Échange
    private int expeditionHours48 = 4;
    // 50 atelier de création : onglet + brouillon local (sauvegardé au toucher).
    private int atelier50Tab = 0; // 0 Créer 1 Défi & jeux 2 Réglages
    private int create50Dragon = -1, create50Palette = 0, create50Accessory = 0, create50Aura = 0;
    private int banner50C1 = 2, banner50C2 = 6, banner50Emblem = 0;
    private String challenge50Mode = "combat"; private int challenge50Diff = 2;
    private int pose50Detail = -1; // fiche pet : -1 rotation, 0..3 pose IA
    private String harvestFx48Text = ""; private float harvestFx48X = 50f, harvestFx48Y = 30f;
    private long harvestFx48Start = 0L;
    static final String[] SHOP48_TABS = {"🥚 Œufs", "🍖 Nourriture", "🎒 Objets",
            "🏠 Bâtiments", "🌳 Décor", "✨ Cosmétiques", "🔁 Échange"};
    static final String[] TEAM48_GAMES = {"raid", "arena", "combat", "minigames", "expedition"};
    static final String[] TEAM48_LABELS = {"🏰 Raid", "🃏 Arène", "⚔️ Combat",
            "🎮 Mini-jeux", "🧭 Expédition"};
    private JSONObject opp44Target; private boolean scout44 = false;
    private String sheet27Item = "tour_cristal", sheet27Label = "Tour Cristal Leaf";
    private boolean raidResultShown = false;
    private boolean filamentFailed = false;
    private int world3dIsland = -999;
    private boolean world3dMoveMode = false;
    private long world3dLastSync = 0;
    private int strategyTab = 0;
    private long hatchAnimStart = 0;
    private boolean activityResumed = true;
    private long summonAnimStart = 0, battleAnimStart = 0, evolutionAnimStart = 0, captureAnimStart = 0;
    // 22.0 cinématiques plein écran des résultats importants (plus de petit toast seul)
    private String cineKind = "", cineTitle = "", cineMsg = "";
    private long cineStart = 0, cineDuration = 3600;
    private int cineCount = 1, cineDragonId = -1;
    private String selectedEggId = "oeuf_era_0";
    private int invRarity = -1, invElement = -1, invSort = 0, invPage = 0;
    private boolean invEquippedOnly = false, invMulti = false;
    private final Set<Integer> invSelected = new HashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ToneGenerator tones;

    private boolean soundOn() {
        return prefs.getBoolean("sound", true)
                && !"0".equals(prefs.getString("set50_sfx", "1"));
    }
    private void playMusic50(String name) {
        if (raidAudio != null && musicOn50()) raidAudio.playMusic(name);
    }
    private boolean musicOn50() {
        return prefs.getBoolean("sound", true)
                && !"0".equals(prefs.getString("set50_music", "1"));
    }
    private boolean vibrationOn() { return prefs.getBoolean("vibration", true); }
    private boolean calmMode() { return prefs.getBoolean("calm", false); }
    private float textScale() { return prefs.getFloat("text_scale", 1f); }
    private int loadingMode() { return prefs.getInt("loading_mode", 1); } // 0 rapide, 1 normal, 2 réduit
    private int glQuality() {
        if (calmMode()) return 0;
        String q50 = prefs == null ? "auto" : prefs.getString("set50_quality", "auto");
        if ("beau".equals(q50)) return 2;
        if ("fluide".equals(q50)) return 1;
        return prefs.getInt("gl_quality", 3);
    } // 0 Calme 1 Équilibré 2 Élevé 3 Auto LOD FPS
    private boolean glEnabled() { return !safeStartup && prefs != null && prefs.getBoolean("gl_enabled", true); }
    /** 49 pets du royaume : IA toutes les vues (défaut, même artwork que
     *  Menu/fiche) ou 3D procédural 48. Persisté moteur v49 + prefs miroir. */
    private boolean petModeIA49() {
        JSONObject v49 = state == null ? null : state.optJSONObject("v49");
        if (v49 != null && v49.has("pet_mode"))
            return !"procedural".equals(v49.optString("pet_mode"));
        return prefs == null || prefs.getBoolean("pet_mode49_ia", true);
    }
    /** 50 réglage graphisme/gameplay (moteur v50, prefs miroir immédiat). */
    private String setting50(String key, String def) {
        JSONObject v50 = state == null ? null : state.optJSONObject("v50");
        JSONObject set = v50 == null ? null : v50.optJSONObject("settings");
        if (set != null && set.has(key)) return set.optString(key, def);
        return prefs == null ? def : prefs.getString("set50_" + key, def);
    }
    private boolean buildingModeIA50() {
        return !"procedural".equals(setting50("building_mode", "ia"));
    }
    private void setSetting50(String key, String value) {
        if (prefs != null) prefs.edit().putString("set50_" + key, value).apply();
        command("v50_setting", extra("key", key, "value", value), true);
        if ("reminders".equals(key)) {
            JSONObject world = state == null ? null : state.optJSONObject("world");
            boolean cur = world == null || world.optBoolean("notifications", true);
            if (cur != "1".equals(value)) command("set_notifications", null, false);
        }
        if ("cam_zoom".equals(key) && world3DView instanceof World3DView)
            ((World3DView) world3DView).setCamZoom50(
                    "0".equals(value) ? 0 : "2".equals(value) ? 2 : 1);
        applyFacet50();
    }
    private void cycleSetting50(String key, String[] values) {
        String cur = setting50(key, values[0]);
        int i = 0;
        for (int k = 0; k < values.length; k++) if (values[k].equals(cur)) i = k;
        setSetting50(key, values[(i + 1) % values.length]);
    }
    /** 50 applique réglages facettes au royaume 3D (immédiat, sans perte). */
    private void applyFacet50() {
        if (!(world3DView instanceof World3DView)) return;
        World3DView w = (World3DView) world3DView;
        w.setBuildingMode50(buildingModeIA50());
        int decor = 2;
        try { decor = Integer.parseInt(setting50("decor_density", "2")); }
        catch (Throwable ignored) {}
        String amb = setting50("ambience", "auto");
        boolean nightMode = "nuit".equals(amb)
                || ("auto".equals(amb) && isNight50());
        int variantVisual = -1, variantPalette = 0;
        JSONObject v50 = state == null ? null : state.optJSONObject("v50");
        JSONObject var = v50 == null ? null : v50.optJSONObject("variant");
        if (var != null && var.optInt("dragon_id", -1) >= 0) {
            JSONObject d = dragonById(var.optInt("dragon_id"));
            if (d != null) variantVisual = petArt48(d);
            variantPalette = var.optInt("palette");
        }
        w.setFacet50(decor, "1".equals(setting50("shadows", "1")), nightMode,
                variantVisual, variantPalette);
        syncWorld3D(true);
    }
    private boolean isNight50() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return h >= 21 || h < 7;
    }
    private void cancelTransition() {
        if (transitionClear != null) { handler.removeCallbacks(transitionClear); transitionClear = null; }
        transitionUntil = 0; transitionDuration = 0;
    }
    private void showTransition(String title, String subtitle, String icon, Runnable after) {
        // 36: changement d'écran immédiat (historique cohérent, retour possible
        // pendant l'overlay), voile visuel <=250 ms, un seul postDelayed annulable.
        // Le premier chargement garde son écran dédié (drawLoading).
        cancelTransition();
        if (after != null) after.run();
        int mode = loadingMode();
        if (mode == 2 || calmMode()) { if (view != null) view.invalidate(); return; }
        transitionTitle = title; transitionSubtitle = subtitle; transitionIcon = icon;
        transitionDuration = mode == 0 ? 160 : 250;
        transitionStart = System.currentTimeMillis(); transitionUntil = transitionStart + transitionDuration;
        transitionClear = () -> { transitionClear = null; transitionUntil = 0;
                if (view != null) view.invalidate(); };
        handler.postDelayed(transitionClear, transitionDuration);
        if (view != null) view.invalidate();
    }
    private String mode26Title() {
        String[] t={"Village social","Ville vivante","Arène pets 3v3","Boss en vagues","Campagne idle héros","Monde MMO","Raid royaume ennemi","Ligues & guerre de clan"};
        return t[Math.max(0,Math.min(t.length-1,mode26))];
    }
    private android.graphics.Bitmap decodeAsset50(String path, int maxDim) {
        try {
            android.graphics.BitmapFactory.Options bounds =
                    new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (java.io.InputStream in = getAssets().open(path)) {
                android.graphics.BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0) return null;
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim)
                sample *= 2;
            android.graphics.BitmapFactory.Options opts =
                    new android.graphics.BitmapFactory.Options();
            opts.inSampleSize = sample;
            try (java.io.InputStream in = getAssets().open(path)) {
                return android.graphics.BitmapFactory.decodeStream(in, null, opts);
            }
        } catch (Throwable ignored) { return null; }
    }
    private void ensureArenaSprites28() {
        if (raidAssets == null || arena27.petSprites != null) return;
        try {
            anime34.setContext(this);
            arena27.petSprites = new android.graphics.Bitmap[48];
            titans35.setContext(this);
            for (int i = 0; i < 48; i++) {
                arena27.petSprites[i] = titans35.pet(i); // 35.0 titans massifs
                if (arena27.petSprites[i] == null)
                    arena27.petSprites[i] = i < 16 ? anime34.bitmap("pets", i)
                            : raidAssets.bitmap("pets_hd", i - 16, 384);
            }
            arena27.buildingSprites = new android.graphics.Bitmap[16];
            for (int i = 0; i < 16; i++) arena27.buildingSprites[i] = anime34.bitmap("buildings", i);
            arena27.cardSprites = new android.graphics.Bitmap[16];
            for (int i = 0; i < 16; i++) arena27.cardSprites[i] = anime34.bitmap("icons", i);
            arena27.iconSprites = arena27.cardSprites;
            // 50 tours/pont d'arène IA détourés.
            arena27.arenaKing50 = decodeAsset50("facet50/decor/arena_king.webp", 512);
            arena27.arenaTower50 = decodeAsset50("facet50/decor/arena_tower.webp", 512);
            arena27.arenaBridge50 = decodeAsset50("facet50/decor/arena_bridge.webp", 512);
            arena27.bgAnime = anime34.background("battle");
            play32.iconSprites = arena27.cardSprites;
            play32.decor50 = new android.graphics.Bitmap[Facet50.DECOR_NAMES.length];
            for (int i = 0; i < Facet50.DECOR_NAMES.length; i++)
                play32.decor50[i] = decodeAsset50(Facet50.decorPath(i), 256);
            play32.bgAnime = anime34.background("kingdom");
            play32.bgBattle = anime34.background("battle");
            legend33.iconSprites = arena27.cardSprites;
            legend33.bgAnime = anime34.background("tree");
        } catch (Throwable ignored) {}
    }

    // 37 registre unique de routes : 5 catégories, chaque contenu une porte.
    static final String[] HUB37 = {"🏰 Royaume","⚔️ Guerre","🐉 Pets","🎮 Jeux","⭐ Légende"};
    static final String[][] ROUTES37 = {
        {"royaume","0","🏰","Mon royaume"},{"iles","0","🏝️","Îles & pets errants"},
        {"batiments","0","🧱","Bâtiments, habitats & tours"},{"placement","0","🏗️","Placement"},
        {"boutique","0","🛍️","Boutique"},{"visiter","0","👀","Visiter / Scout"},
        {"ages","0","🏰","Âges & rivaux"},{"tours","0","🗼","Tours gardiennes"},
        {"personnaliser","0","🎨","Personnaliser"},
        {"mmo4d44","1","🕰️","Monde MMO 4D"},{"wild5d44","1","🌌","Monde sauvage 5D"},
        {"adversaires44","1","👀","Adversaires & royaumes"},
        {"dimensions43","1","🌌","Dimensions 43"},{"sanctuaire42","1","🏰","Sanctuaire 42"},{"raid","1","🏰","Raid ennemi"},{"guerre","1","⚔️","Guerre"},
        {"combat","1","⚔️","Combat & donjons"},{"arene","1","🃏","Arène Élixir Leaf"},
        {"clan","1","🏆","Guerre de clan"},{"aventure","1","🗺️","Aventure"},
        {"guilde","1","🛡️","Guilde"},{"boss","1","👹","Boss par vagues"},
        {"campagne","1","⭐","Campagne idle"},
        {"oeufs","2","🥚","Œufs & Index"},{"mespets","2","🐉","Mes pets"},
        {"elevage","2","💞","Élevage"},{"equipe","2","🃏","Équipe"},
        {"trade","2","🔁","Échange (Boutique)"},{"inventaire","2","🎒","Inventaire"},
        {"titres","2","👑","Titres"},{"evolutions","2","🌿","Évolutions"},
        {"titans","2","🦖","Titans"},
        {"jeux","3","🎮","Jeux"},{"atelier","3","🎨","Atelier Anime"},
        {"village","3","🏡","Village"},{"ville","3","🏙️","Ville"},
        {"mmosim","3","🌍","Monde partagé"},{"monde","3","🌐","Monde & événements"},
        {"legende","4","🌳","Légende Vivante"},{"quetes","4","📜","Quêtes"},
        {"forge","4","🔨","Forge"},{"strategie","4","♟️","Stratégie"},
        {"reglages","4","☰","Plus & réglages"},
        {"invocation","2","✦","Invocation"},
        {"choisir_pet","2","🐉","Choisir mon pet"},
        {"style_pet","2","🎨","Style du pet"},
        {"elevage_equipes","2","🥚","Élevage & équipes"},
        {"defis47","3","🏆","Défis, difficultés & records"},
        {"expeditions48","0","🧭","Expéditions"},
        {"recherche","4","🔍","Recherche universelle"},
        {"favoris","4","⭐","Mes favoris"},
        {"recents","4","🕘","Récents"},
        {"atelier50","2","🎨","Atelier de création"}};
    private void openRoute37(String id) {
        // 46 : chaque ouverture nourrit les récents (moteur v46, dédoublonné).
        if (!"recherche".equals(id) && !"favoris".equals(id) && !"recents".equals(id))
            command("v46_nav", extra("action", "visit", "route", id), false);
        switch (id) {
            case "royaume": goScreen(SCR_WORLD3D,"Mon royaume","Ton royaume en 3D, bâtiments et pets…","🏰"); break;
            case "iles": goScreen(SCR_THEMED,"Îles","Îles achetables directement, pets errants partout…","🏝️"); break;
            case "batiments": building45Id=""; goScreen(SCR_BUILD45,"Bâtiments & habitats","Chacun son rôle, stats, compétence, pets dedans…","🧱"); break;
            case "placement": goScreen(SCR_STRUCTURES,"Placement","Pose bâtiments, habitats, tours et décors…","🏗️"); break;
            case "boutique": openBoutique48(3); break;
            case "visiter": goScreen(SCR_OPP44,"Adversaires","Progression, niveau et royaume 3D…","👀"); break;
            case "ages": goScreen(SCR_AGES,"Âges & rivaux","Histoire, défense, raids et musée…","🏰"); break;
            case "tours": building45Id=""; building45Tab=3; goScreen(SCR_BUILD45,"Tours gardiennes","Stats, compétences et gardiens…","🗼"); break;
            case "personnaliser": goScreen(SCR_CUSTOMIZE,"Personnaliser","Thème, sol, bannière, avatar…","🎨"); break;
            case "mmo4d44": openDimensions43(0); break;
            case "wild5d44": goScreen(SCR_WILD45,"Monde sauvage 5D","Village, rivières, ponts, pets à capturer…","🌌"); break;
            case "adversaires44": goScreen(SCR_OPP44,"Adversaires","Progression, niveau et royaume 3D…","👀"); break;
            case "dimensions43": openDimensions43(0); break;
            case "sanctuaire42": openHybrid42(); break;
            case "raid": raidScope="world"; goScreen(SCR_RAID25,"Raid ennemi","Scout, tes pets GLB sur la base ennemie…","⚔️"); break;
            case "guerre": openWar36(); break;
            case "combat": goScreen(SCR_BATTLE,"Combat","Arènes, donjons, tournois…","⚔️"); break;
            case "arene": openMode26(2); break;
            case "clan": openMode26(7); break;
            case "aventure": goScreen(SCR_ADVENTURE,"Aventure","Chapitres et boss…","🗺️"); break;
            case "guilde": goScreen(SCR_GUILD,"Guilde","Membres, boss, quêtes…","🛡️"); break;
            case "boss": openMode26(3); break;
            case "campagne": openMode26(4); break;
            case "oeufs": goScreen(SCR_EGGS,"Œufs & Index","Œufs, index des 2 000, élevage…","🥚"); break;
            case "mespets": goScreen(SCR_DRAGONS,"Mes pets","Nourris-les : ils évoluent au palier…","🐉"); break;
            case "elevage": goScreen(SCR_BREED,"Élevage","Parents visibles et combinaisons…","💞"); break;
            case "equipe": goScreen(SCR_TEAM,"Équipe","Deck de combat…","🃏"); break;
            case "trade": openBoutique48(6); break;
            case "inventaire": goScreen(SCR_INVENTORY,"Inventaire","Pets, objets et actions…","🎒"); break;
            case "titres": goScreen(SCR_TITLES,"Titres","Titres attrayants, effets réels…","👑"); break;
            case "evolutions": goScreen(SCR_EVO_INDEX,"Évolutions","Formes par nourriture, silhouettes mystère…","🌿"); break;
            case "titans": openTitans35(); break;
            case "jeux": openPlay32(null); break;
            case "atelier": openAtelier34(); break;
            case "village": openMode26(0); break;
            case "ville": openMode26(1); break;
            case "mmosim": openMode26(5); break;
            case "monde": goScreen(SCR_WORLD,"Monde","Événements, dresseurs, marché…","🌐"); break;
            case "legende": openLegend33(); break;
            case "quetes": pendingQuestsJump=true; goScreen(SCR_MORE,"Quêtes","Quêtes du jour et événement…","📜"); break;
            case "forge": strategyTab=3; goScreen(SCR_STRATEGY,"Forge","Équipements et runes…","🔨"); break;
            case "strategie": goScreen(SCR_STRATEGY,"Stratégie","Bâtiments, attaques et modes…","♟️"); break;
            case "invocation": screen = SCR_MENU; menuSummon43 = true; hub46Open = -1; if (view != null) view.invalidate(); break;
            case "choisir_pet": openPick44("menu", SCR_MENU); break;
            case "style_pet": openDimensions43(4); break;
            case "elevage_equipes": openDimensions43(3); break;
            case "expeditions48": goScreen(SCR_EXPED48, "Expéditions", "Envoie tes pets, récolte à leur retour…", "🧭"); break;
            case "atelier50": goScreen(SCR_ATELIER50, "Atelier de création", "Crée ta variante, ta bannière, ton thème, ton défi…", "🎨"); break;
            case "defis47": goScreen(SCR_DEFIS47, "Défis, difficultés & records", "Défis du jour, modificateurs, synergies et records…", "🏆"); break;
            case "recherche": search46Show = 0; goScreen(SCR_SEARCH46, "Recherche universelle", "Modes, pets et bâtiments en un seul endroit…", "🔍"); break;
            case "favoris": search46Show = 1; goScreen(SCR_SEARCH46, "Mes favoris", "Tes entrées épinglées, toujours sous le doigt…", "⭐"); break;
            case "recents": search46Show = 2; goScreen(SCR_SEARCH46, "Récents", "Ce que tu as ouvert dernièrement…", "🕘"); break;
            case "reglages": goScreen(SCR_MORE,"Plus & réglages","Profils, conversions, réglages…","☰"); break;
            default: pendingQuestsJump=false; goScreen(SCR_MORE,"Plus & réglages","Profils, conversions, réglages…","☰"); scroll=0; break;
        }
    }
    private void openMode26(int mode) {
        mode26 = Math.max(0, Math.min(7, mode));
        if (mode26 == 6) { raidScope="world"; goScreen(SCR_RAID25,"Raid royaume ennemi","Scout, deck, déploiement 3D et butin…","🏰"); }
        else if (mode26 == 2) { ensureArenaSprites28(); setupArena45(); arena27.setClanBattle(false); arena27.reset(System.currentTimeMillis()); if (raidAudio != null) { raidAudio.setEnabled(soundOn()); playMusic50("raid45"); } goScreen(SCR_ARENA27,"Arène Élixir Leaf","Tes pets, élixir, tours et couronnes…","🃏"); }
        else if (mode26 == 7) { ensureArenaSprites28(); arena27.openClan(); goScreen(SCR_CLAN27,"Guerre de clan","Carte, étoiles, scout et replay…","🏆"); }
        else goScreen(SCR_MODE26, mode26Title(), "Mode de jeu Leaf…", "✦");
    }
    // 48 arène élixir : 6 cartes = ton équipe arène choisie (teams48.arena),
    // sinon deck puis plus forts possédés. Nom/niveau/stade/élément exacts,
    // aucune carte étrangère (emplacement libre si moins de 6 pets).
    private int petArt48(JSONObject d) {
        if (d.has("visual_index")) return d.optInt("visual_index");
        JSONObject sp = speciesOf(d.optString("species"));
        return Math.floorMod(sp.optInt("visual_seed", sp.optInt("seed", d.optInt("id") + 1)) * 31
                + bodyPlanOf(sp) * 7 + sp.optInt("element") * 13, 64);
    }
    private android.graphics.Bitmap spriteForPet48(JSONObject d, int art) {
        android.graphics.Bitmap bmp = null;
        if (d.optInt("stage") <= 2) {
            try {
                java.io.InputStream in = getAssets().open(
                        String.format("anime45/baby%02d.webp", Math.floorMod(art, 16)));
                bmp = android.graphics.BitmapFactory.decodeStream(in);
                in.close();
            } catch (Throwable ignored) {}
        }
        if (bmp == null && arena27.petSprites != null && arena27.petSprites.length > 0)
            bmp = arena27.petSprites[Math.floorMod(art, arena27.petSprites.length)];
        return bmp;
    }
    private void setupArena45() {
        try {
            java.util.List<JSONObject> pets = teamPets48("arena", 6);
            java.util.List<String> names = new ArrayList<>();
            java.util.List<Integer> arts = new ArrayList<>(), levels = new ArrayList<>(),
                    stages = new ArrayList<>(), elements = new ArrayList<>(), ids = new ArrayList<>();
            for (JSONObject d : pets) {
                JSONObject sp = speciesOf(d.optString("species"));
                names.add(d.optString("name", "Pet"));
                arts.add(petArt48(d));
                levels.add(d.optInt("level", 1));
                stages.add(d.optInt("stage", 0));
                elements.add(d.has("element") ? d.optInt("element") : sp.optInt("element"));
                ids.add(d.optInt("id"));
            }
            arena27.ownedNames45 = names.toArray(new String[0]);
            arena27.ownedArt45 = new int[arts.size()];
            arena27.ownedLevel45 = new int[levels.size()];
            arena27.ownedStage45 = new int[stages.size()];
            arena27.ownedElement48 = new int[elements.size()];
            arena27.ownedIds48 = new int[ids.size()];
            for (int i = 0; i < arts.size(); i++) {
                arena27.ownedArt45[i] = arts.get(i);
                arena27.ownedLevel45[i] = levels.get(i);
                arena27.ownedStage45[i] = stages.get(i);
                arena27.ownedElement48[i] = elements.get(i);
                arena27.ownedIds48[i] = ids.get(i);
            }
            if (arena27.ownedSprites45 == null) arena27.ownedSprites45 = new android.graphics.Bitmap[64];
            for (int i = 0; i < 64; i++)
                arena27.ownedSprites45[i] = i < pets.size()
                        ? spriteForPet48(pets.get(i), arts.get(i)) : null;
            // 47 difficulté/modificateurs réels dans l'arène.
            JSONObject m47 = state == null ? null : state.optJSONObject("modes47");
            boolean elixir47 = false, tours47 = false; int diff47 = 2;
            if (m47 != null) {
                diff47 = Math.max(1, Math.min(3, m47.optInt("difficulty", 2)));
                JSONArray mods47 = m47.optJSONArray("modifiers");
                if (mods47 != null) for (int i = 0; i < mods47.length(); i++) {
                    JSONObject mo = mods47.optJSONObject(i);
                    if (mo == null || !mo.optBoolean("on")) continue;
                    if ("elixir_double".equals(mo.optString("id"))) elixir47 = true;
                    if ("tours_fortes".equals(mo.optString("id"))) tours47 = true;
                }
            }
            arena27.setModifiers47(elixir47, tours47, diff47 - 1); // API arène 0/1/2
            arenaRecorded47 = false;
        } catch (Throwable ignored) {}
    }
    /** Pets passés aux mini-jeux : équipe mini-jeux choisie d'abord, puis deck,
     *  puis plus forts possédés (12 max pour mémoire/autobattler). */
    private java.util.List<JSONObject> ownedForPlay48() {
        java.util.List<JSONObject> out = new ArrayList<>();
        java.util.Set<Integer> seen = new HashSet<>();
        for (int id : team48Ids("minigames")) {
            JSONObject d = dragonById(id);
            if (d != null && seen.add(id)) out.add(d);
        }
        for (JSONObject d : teamPets48("combat", 12))
            if (seen.add(d.optInt("id")) && out.size() < 12) out.add(d);
        return out;
    }
    private void setupPlay48() {
        try {
            java.util.List<JSONObject> pets = ownedForPlay48();
            Play32.OwnedPet48[] arr48 = new Play32.OwnedPet48[pets.size()];
            for (int i = 0; i < pets.size(); i++) {
                JSONObject d = pets.get(i);
                JSONObject sp = speciesOf(d.optString("species"));
                int art = petArt48(d);
                arr48[i] = new Play32.OwnedPet48(d.optInt("id"), d.optString("name", "Pet"),
                        d.optInt("level", 1), d.optInt("stage", 0),
                        d.has("element") ? d.optInt("element") : sp.optInt("element"),
                        art, spriteForPet48(d, art));
            }
            play32.setOwnedPets48(arr48);
        } catch (Throwable ignored) {}
    }
    // 32.0 : hub de tous les jeux jouables visibles + raccourcis existants.
    private void openPlay32(String gameId) {
        ensureArenaSprites28();
        setupPlay48(); // 48 tes pets d'inventaire dans tous les mini-jeux
        play32.petSprites = arena27.petSprites;
        play32.buildingSprites = arena27.buildingSprites;
        play32.cardSprites = arena27.cardSprites;
        play32.iconSprites = arena27.iconSprites; play32.bgAnime = arena27.bgAnime == null ? null : play32.bgAnime;
        play32.setState(state == null ? null : state.optJSONObject("modes32"));
        JSONObject m47p = state == null ? null : state.optJSONObject("modes47");
        play32.setDifficulty47((m47p == null ? 2 : m47p.optInt("difficulty", 2)) - 1); // API jeux 0/1/2
        play32.setCallback(new Play32.Callback() {
            @Override public void onResult(String id, int score, boolean win, int wave,
                                           String oldId, String oldFeature) {
                // 47 difficulté choisie dans le hub jeux -> moteur (persistée).
                JSONObject m47r = state == null ? null : state.optJSONObject("modes47");
                int engineDiff47 = m47r == null ? 2 : m47r.optInt("difficulty", 2);
                if (play32.difficulty47() + 1 != engineDiff47)
                    command("v47_difficulty", extra("level", play32.difficulty47() + 1), false);
                command("play32_result", extra("id", id, "score", score,
                        "win", win ? 1 : 0, "wave", wave,
                        "old_id", oldId == null ? "" : oldId,
                        "old_feature", oldFeature == null ? "" : oldFeature), true);
                play32.setState(state == null ? null : state.optJSONObject("modes32"));
            }
            @Override public void onAction(String action) {
                switch (action) {
                    case "arena": openMode26(2); break;
                    case "clan": openMode26(7); break;
                    case "breed": goScreen(SCR_BREED, "Élevage", "Parents visibles, génétique et combinaisons…", "💞"); break;
                    case "evo": goScreen(SCR_EVO_INDEX, "Évolutions", "10 paliers, silhouettes mystère, races secrètes…", "🌿"); break;
                    case "trade": openBoutique48(6); break;
                    case "boutique": openBoutique48(0); break;
                    case "team48": openTeamPick48("minigames", SCR_PLAY32); break;
                    case "index": goScreen(SCR_EGGS, "Œufs (Index)", "Œufs, index des 2 000 et élevage…", "🥚"); break;
                    case "raid": openMode26(6); break;
                    case "kingdom": goScreen(SCR_WORLD3D, "Mon royaume", "Ton royaume en 3D…", "🏰"); break;
                    default: goScreen(SCR_MENU, "Menu", "Summon Showcase et tous les modes…", "☰"); break;
                }
            }
        });
        if (gameId == null || gameId.isEmpty()) play32.openHub();
        else play32.openGame(gameId, System.currentTimeMillis());
        if ("arene32".equals(gameId)) return; // déjà routé vers l'arène cartes
        goScreen(SCR_PLAY32, "Jeux", "Tous tes jeux, jouables au doigt…", "🎮");
    }
    // 33.0 : La Légende Vivante, arbre géant alimenté par les vraies actions.
    private void openLegend33() {
        ensureArenaSprites28();
        legend33.petSprites = arena27.petSprites;
        legend33.buildingSprites = arena27.buildingSprites;
        legend33.cardSprites = arena27.cardSprites;
        legend33.iconSprites = arena27.iconSprites;
        legend33.setState(state == null ? null : state.optJSONObject("legend33"));
        legend33.setCallback(new Legend33.Callback() {
            @Override public void onCommand(String op, JSONObject extra) {
                command(op, extra, true);
                legend33.setState(state == null ? null : state.optJSONObject("legend33"));
            }
            @Override public void onAction(String action) {
                switch (action) {
                    case "raid": openMode26(6); break;
                    case "capture": openPlay32("capture32"); break;
                    case "elevage": goScreen(SCR_BREED, "Élevage", "Parents visibles et combinaisons…", "💞"); break;
                    case "jeux": openPlay32(null); break;
                    case "guilde": goScreen(SCR_GUILD, "Guilde", "Membres, boss, quêtes…", "🛡️"); break;
                    case "royaume": goScreen(SCR_WORLD3D, "Mon royaume", "Ton royaume en 3D…", "🏰"); break;
                    case "collection": goScreen(SCR_EGGS, "Œufs (Index)", "Œufs, index des 2 000 et élevage…", "🥚"); break;
                    case "aventure": goScreen(SCR_ADVENTURE, "Aventure", "Chapitres méthodiques et boss…", "🗺️"); break;
                    case "rift": openLegend33(); break;
                    case "guardian": openLegend33(); break;
                    case "tree": openLegend33(); break;
                    default: openPlay32(null); break;
                }
            }
        });
        legend33.open();
        goScreen(SCR_LEGEND33, "La Légende Vivante", "Ton arbre 2027 grandit par tes vraies actions…", "🌳");
    }
    // 34.0 : Atelier Anime, 32 activités jouables, assets IA anime originaux.
    private void openAtelier34() {
        anime34.setContext(this);
        anime34.setState(state == null ? null : state.optJSONObject("modes34"));
        anime34.setCallback((op, extra) -> {
            command(op, extra, true);
            anime34.setState(state == null ? null : state.optJSONObject("modes34"));
        });
        anime34.open();
        goScreen(SCR_ATELIER34, "Atelier Anime", "32 activités jouables, tout IA anime…", "🎨");
    }
    // 35.0 : Titans IA massifs + mécanismes complétés des autres jeux.
    private void openTitans35() {
        titans35.setContext(this);
        titans35.setState(state == null ? null : state.optJSONObject("modes35"));
        titans35.setCallback((op, extra) -> {
            command(op, extra, true);
            titans35.setState(state == null ? null : state.optJSONObject("modes35"));
        });
        titans35.open();
        goScreen(SCR_TITANS35, "Titans", "Pets IA massifs, action esquive, génétique, runes, spark…", "🐲");
    }
    // 36.0 : Guerre 36 — boucle Castle Clash originale (base, cartes, raid,
    // murs/tours, compétences, butin, étoiles, guilde, boss, donjons, arène).
    private void openWar36() {
        war36.setContext(this);
        war36.setState(state == null ? null : state.optJSONObject("modes36"));
        war36.setCallback((op, extra) -> {
            command(op, extra, true);
            war36.setState(state == null ? null : state.optJSONObject("modes36"));
        });
        war36.open();
        goScreen(SCR_WAR36, "Guerre", "Base, héros cartes, raid, guilde, boss, donjons, arène…", "⚔️");
    }
    // 42.0 : Sanctuaire des Tribus — GDD hybride, 5 piliers, vue fixe.
    private void openHybrid42() {
        hybrid42.setContext(this);
        hybrid42.setState(state == null ? null : state.optJSONObject("modes42"));
        hybrid42.setCallback((op, extra) -> {
            command(op, extra, true);
            hybrid42.setState(state == null ? null : state.optJSONObject("modes42"));
        });
        hybrid42.open();
        goScreen(SCR_HYBRID42, "Sanctuaire 42", "Amitié, tribus, cartes, sanctuaire, radar…", "🏰");
    }
    // 43.0 : Dimensions — MMO 4D, sauvage 5D, hub Combat-jeux, élevage, style.
    private void openDimensions43(int tab) {
        dimensions43.setContext(this);
        dimensions43.setState(state == null ? null : state.optJSONObject("modes43"),
                state == null ? null : state.optJSONArray("dragons"));
        dimensions43.setCallback(action -> {
            if (action.startsWith("dim43_layer:"))
                command("dim43_layer", extra("layer", Integer.parseInt(action.substring(12))), true);
            else if (action.equals("dim43_echo")) command("dim43_echo", null, true);
            else if (action.equals("dim43_portal")) command("dim43_portal", null, true);
            else if (action.startsWith("dim43_biome:"))
                command("dim43_biome", extra("biome", Integer.parseInt(action.substring(12))), true);
            else if (action.equals("dim43_radar")) command("dim43_radar", null, true);
            else if (action.startsWith("style:")) {
                String[] parts = action.split(":", 3);
                command("dim43_style", extra("dragon_id", Integer.parseInt(parts[1]),
                        "style", parts.length > 2 ? parts[2] : ""), true);
            } else if (action.startsWith("game:")) {
                String id = action.substring(5);
                switch (id) {
                    case "1vs1": { JSONObject d = dragonById(menuPet40Id);
                        if (d == null && state != null && state.optJSONArray("dragons") != null
                                && state.optJSONArray("dragons").length() > 0)
                            d = state.optJSONArray("dragons").optJSONObject(0);
                        if (d != null && view != null) view.startDuel40(d); break; }
                    case "3vs3": case "6vs6": openHybrid42(); break;
                    case "cartes": openMode26(2); break;
                    case "raid": openRoute37("raid"); break;
                    case "tower": openPlay32("td32"); break;
                    case "boss": openMode26(3); break;
                    case "course": openPlay32("course32"); break;
                    case "capture": openPlay32("capture32"); break;
                    default: command("dim43_game", extra("id", id), true); break;
                }
                return;
            } else if (action.startsWith("route:")) {
                switch (action.substring(6)) {
                    case "jeux": openPlay32(null); break;
                    case "atelier": openAtelier34(); break;
                    case "guerre": openWar36(); break;
                    case "oeufs": openRoute37("oeufs"); break;
                    case "elevage": openRoute37("elevage"); break;
                    case "nourrir": openRoute37("mespets"); break;
                    case "inventaire": openRoute37("inventaire"); break;
                    case "equipes": openRoute37("equipe"); break;
                    case "trade": openRoute37("trade"); break;
                    case "summon": screen = SCR_MENU; menuSummon43 = true; if (view != null) view.invalidate(); break;
                    case "menu": screen = SCR_MENU; scroll = 0; if (view != null) view.invalidate(); break;
                    case "adversaires": goScreen(SCR_OPP44,"Adversaires","Progression, niveau et royaume 3D…","👀"); break;
                    case "pickstyle": openPick44("style", SCR_DIM43); break;
                    case "sanctuaire": openHybrid42(); break;
                    default: break;
                }
                return;
            }
            dimensions43.setState(state == null ? null : state.optJSONObject("modes43"),
                    state == null ? null : state.optJSONArray("dragons"));
            if (view != null) view.invalidate();
        });
        dimensions43.open(tab);
        goScreen(SCR_DIM43, tab == 0 ? "Monde MMO 4D" : tab == 1 ? "Monde sauvage 5D" : "Dimensions", "MMO 4D, sauvage 5D, combat et jeux…", "🌌");
    }
    // 44 choix explicite du pet : aucun remplacement aléatoire, jamais.
    private void openPick44(String context, int returnScreen) {
        pick44Context = context; pick44Return = returnScreen; pick44Query = "";
        goScreen(SCR_PICK44, "Choisir mon pet", "Recherche, filtres, favoris — tu choisis toi-même…", "🐉");
    }
    private int chosen44(String context) {
        JSONObject m = state == null ? null : state.optJSONObject("modes44");
        JSONObject ch = m == null ? null : m.optJSONObject("chosen");
        return ch == null ? -1 : ch.optInt(context, -1);
    }
    private void applyPick44(JSONObject d) {
        if (d == null) return;
        int id = d.optInt("id");
        // 48 équipe par jeu : touche = ajouter/retirer, on reste sur le sélecteur.
        if (pick44Context != null && pick44Context.startsWith("team48:")) {
            toggleTeam48(pick44Context.substring(7), d);
            if (view != null) view.invalidate();
            return;
        }
        command("pick44", extra("context", pick44Context, "dragon_id", id), false);
        switch (pick44Context) {
            case "menu": case "combat": menuPet40Id = id; selectedDragon = id; break;
            case "raid": case "team":
                if (d.optInt("deck_slot", -1) < 0)
                    command("deck_toggle", extra("dragon_id", id), true);
                break;
            case "breed_a": breedA = id; if (breedB == id) breedB = -1; breedPreviewKey = ""; break;
            case "breed_b": breedB = id; if (breedA == id) breedA = -1; breedPreviewKey = ""; break;
            case "dev": detailDragonId = id; detailSpeciesId = d.optString("species");
                selectedDragon = id; break;
            case "style": dimensions43.setChosenPet44(id); break;
            default: selectedDragon = id; break;
        }
        toastMsg = "✅ " + d.optString("name") + " choisi par toi";
        toastUntil = System.currentTimeMillis() + 2600;
        screen = pick44Return; scroll = scrollFor(screen);
        if (view != null) view.invalidate();
    }

    // ================= 48.0 récolte pleine, boutique unique, équipes, expéditions =================
    // Contrat moteur 48 (état "v48", ops v48_*) lu de façon tolérante :
    // sans v48, tout retombe sur les habitats/ops existants, jamais de plantage.
    private JSONObject v48() {
        JSONObject v = state == null ? null : state.optJSONObject("v48");
        return v == null ? new JSONObject() : v;
    }
    private boolean hasV48() { return state != null && state.optJSONObject("v48") != null; }
    /** Envoie une op 48, affiche son message, retourne ok. pet_ids = JSONArray
     *  d'ids (même format que "team" de battle_start, seul précédent du code). */
    private boolean command48(String op, JSONObject ex) {
        JSONObject r = commandRaw(op, ex);
        String msg = r.optString("msg", "");
        if (!msg.isEmpty()) { toastMsg = msg; toastUntil = System.currentTimeMillis() + 3800; }
        if (view != null) view.invalidate();
        return r.optBoolean("ok", false);
    }
    private static JSONArray idsJson48(java.util.List<Integer> ids) {
        JSONArray a = new JSONArray();
        for (Integer i : ids) a.put(i.intValue());
        return a;
    }
    /** Pulsation du badge récolte : ~1 Hz, mode calme = lente et douce. */
    private float pulse48() {
        String blink = setting50("harvest_blink", "1");
        if ("0".equals(blink) || calmMode()) {
            double t = System.currentTimeMillis() / 1400.0;
            return 0.85f + 0.15f * (float) Math.sin(t); // 50 calme
        }
        double t = System.currentTimeMillis() / ("2".equals(blink) ? 90.0 : 160.0);
        return 0.55f + 0.45f * (float) Math.sin(t);
    }
    /** Producteurs (habitats) normalisés : v48.harvest.items si présent,
     *  sinon arr("habitats") bank/bank_cap + revenus modes45. */
    private java.util.List<JSONObject> harvest48Items() {
        java.util.List<JSONObject> out = new ArrayList<>();
        JSONObject hv = v48().optJSONObject("harvest");
        JSONArray items = hv == null ? null : hv.optJSONArray("items");
        if (items != null && items.length() > 0) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i); if (it == null) continue;
                JSONObject o = new JSONObject();
                try {
                    long bank = it.optLong("bank"), cap = it.optLong("bank_cap", it.optLong("cap"));
                    o.put("element", it.optInt("element", i));
                    o.put("bank", bank); o.put("cap", cap);
                    o.put("full", it.has("full") ? it.optBoolean("full") : cap > 0 && bank >= cap);
                    o.put("income_per_min", it.optDouble("income_per_min"));
                    o.put("minutes_to_full", it.optDouble("minutes_to_full", -1));
                } catch (Exception ignored) {}
                out.add(o);
            }
            return out;
        }
        java.util.Map<Integer, JSONObject> inc45 = new HashMap<>();
        JSONObject m45 = state == null ? null : state.optJSONObject("modes45");
        JSONArray hs45 = m45 == null ? null : m45.optJSONArray("habitats");
        if (hs45 != null) for (int i = 0; i < hs45.length(); i++) {
            JSONObject h = hs45.optJSONObject(i);
            if (h != null) inc45.put(h.optInt("element", i), h);
        }
        JSONArray habs = arr("habitats");
        for (int i = 0; i < habs.length(); i++) {
            JSONObject h = habs.optJSONObject(i); if (h == null) continue;
            int el = h.has("element") ? h.optInt("element") : i;
            JSONObject h45 = inc45.get(el);
            long bank = h.optLong("bank"), cap = h.optLong("bank_cap");
            double inc = h.optDouble("income_per_min",
                    h45 == null ? 0 : h45.optDouble("income_per_min"));
            JSONObject o = new JSONObject();
            try {
                o.put("element", el); o.put("bank", bank); o.put("cap", cap);
                o.put("full", cap > 0 && bank >= cap);
                o.put("income_per_min", inc);
                o.put("minutes_to_full", cap <= 0 || bank >= cap ? 0
                        : inc > 0 ? (cap - bank) / inc : -1);
                o.put("level", h.optInt("level"));
            } catch (Exception ignored) {}
            out.add(o);
        }
        return out;
    }
    private int harvest48FullCount() {
        int n = 0;
        for (JSONObject it : harvest48Items()) if (it.optBoolean("full")) n++;
        return n;
    }
    private JSONObject harvest48ForElement(int el) {
        for (JSONObject it : harvest48Items()) if (it.optInt("element") == el) return it;
        return null;
    }
    private void harvestFx48(long amount, float x, float y) {
        harvestFx48Text = "+" + amount + " 🪙";
        harvestFx48X = x; harvestFx48Y = y;
        harvestFx48Start = System.currentTimeMillis();
    }
    /** Récolte directe d'un habitat plein (v48 si présent, sinon collect_habitat). */
    private void collect48(int element, long bank, float fx, float fy) {
        boolean ok = hasV48()
                ? command48("v48_harvest_one", extra("element", element))
                : command48("collect_habitat", extra("element", element));
        if (ok || !hasV48()) harvestFx48(bank, fx, fy);
        syncWorld3D(true);
        if (view != null) view.invalidate();
    }
    /** Tout récolter (bouton affiché dès 1 récolte pleine). */
    private void collectAll48() {
        long total = 0; int n = 0;
        for (JSONObject it : harvest48Items())
            if (it.optBoolean("full")) { total += it.optLong("bank"); n++; }
        if (n == 0) return;
        if (hasV48()) command48("v48_harvest_all_full", null);
        else for (JSONObject it : harvest48Items())
            if (it.optBoolean("full"))
                command48("collect_habitat", extra("element", it.optInt("element")));
        harvestFx48(total, 50f, 26f);
        syncWorld3D(true);
        if (view != null) view.invalidate();
    }
    // ---- Boutique unique 48 : une seule porte, 7 onglets ----
    private void openBoutique48(int tab) {
        shopTab48 = Math.max(0, Math.min(SHOP48_TABS.length - 1, tab));
        goScreen(SCR_SHOP, "🛍️ Boutique",
                "Une seule boutique — onglet " + SHOP48_TABS[shopTab48] + "…", "🛍️");
    }
    // ---- Équipes par jeu 48 (teams48 moteur, miroir local prefs en repli) ----
    private int team48Size(String game) {
        // Caps moteur 48 (v48.team_caps) : raid 8, arène/combat/mini-jeux 6,
        // expédition 4. Repli identique si le moteur 48 n'a pas encore répondu.
        JSONObject caps = v48().optJSONObject("team_caps");
        if (caps != null && caps.optInt(game, 0) > 0) return caps.optInt(game);
        if ("raid".equals(game)) return 8;
        if ("expedition".equals(game)) return 4;
        return 6;
    }
    private String team48Label(String game) {
        for (int i = 0; i < TEAM48_GAMES.length; i++)
            if (TEAM48_GAMES[i].equals(game)) return TEAM48_LABELS[i];
        return game;
    }
    private java.util.List<Integer> team48Ids(String game) {
        java.util.List<Integer> out = new ArrayList<>();
        JSONObject teams = v48().optJSONObject("teams48");
        JSONArray a = teams == null ? null : teams.optJSONArray(game);
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                int id = a.optInt(i, -1);
                if (id >= 0 && dragonById(id) != null && !out.contains(id)) out.add(id);
            }
            return out;
        }
        if (prefs != null) {
            String csv = prefs.getString("team48_" + game, "");
            if (csv != null && !csv.isEmpty()) for (String part : csv.split(",")) {
                try {
                    int id = Integer.parseInt(part.trim());
                    if (dragonById(id) != null && !out.contains(id)) out.add(id);
                } catch (Exception ignored) {}
            }
        }
        return out;
    }
    private void saveTeam48(String game, java.util.List<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) { if (i > 0) sb.append(','); sb.append(ids.get(i)); }
        if (prefs != null) prefs.edit().putString("team48_" + game, sb.toString()).apply();
        command48("v48_team_set", extra("game", game, "pet_ids", idsJson48(ids)));
    }
    private void toggleTeam48(String game, JSONObject d) {
        int id = d.optInt("id");
        java.util.List<Integer> ids = team48Ids(game);
        boolean added;
        if (ids.contains(id)) { ids.remove(Integer.valueOf(id)); added = false; }
        else if (ids.size() >= team48Size(game)) {
            toastMsg = "Équipe " + team48Label(game) + " pleine ("
                    + team48Size(game) + " max) : retire un pet d'abord";
            toastUntil = System.currentTimeMillis() + 3200;
            return;
        } else { ids.add(id); added = true; }
        saveTeam48(game, ids);
        // Raid : l'équipe 48 et le deck historique restent synchronisés.
        if ("raid".equals(game)) {
            JSONObject cur = dragonById(id);
            boolean equipped = cur != null && cur.optInt("deck_slot", -1) >= 0;
            if (added != equipped) command("deck_toggle", extra("dragon_id", id), false);
        }
        toastMsg = (added ? "✓ " : "↩️ ") + d.optString("name") + (added ? " ajouté à " : " retiré de ")
                + team48Label(game) + " (" + ids.size() + "/" + team48Size(game) + ")";
        toastUntil = System.currentTimeMillis() + 2800;
    }
    private void openTeamPick48(String game, int returnScreen) {
        pick44Context = "team48:" + game; pick44Return = returnScreen; pick44Query = "";
        goScreen(SCR_PICK44, "Équipe " + team48Label(game),
                "Choisis tes pets d'inventaire, un par un, sans hasard…", "🐉");
    }
    /** Pets effectifs d'un jeu : équipe 48 choisie, sinon deck, sinon plus forts
     *  possédés. Jamais de pet inventé : liste vide si inventaire vide. */
    private java.util.List<JSONObject> teamPets48(String game, int max) {
        java.util.List<JSONObject> out = new ArrayList<>();
        for (int id : team48Ids(game)) {
            JSONObject d = dragonById(id);
            if (d != null && out.size() < max) out.add(d);
        }
        if (!out.isEmpty()) return out;
        JSONArray all = arr("dragons");
        java.util.List<JSONObject> deck = new ArrayList<>(), rest = new ArrayList<>();
        for (int i = 0; i < all.length(); i++) {
            JSONObject d = all.optJSONObject(i); if (d == null) continue;
            if (d.optInt("deck_slot", -1) >= 0) deck.add(d); else rest.add(d);
        }
        Collections.sort(deck, (a, b) -> Integer.compare(
                a.optInt("deck_slot"), b.optInt("deck_slot")));
        Collections.sort(rest, (a, b) -> Integer.compare(
                b.optInt("power"), a.optInt("power")));
        for (JSONObject d : deck) if (out.size() < max) out.add(d);
        for (JSONObject d : rest) if (out.size() < max) out.add(d);
        return out;
    }
    private String team48Names(String game, int max) {
        StringBuilder sb = new StringBuilder();
        java.util.List<JSONObject> pets = teamPets48(game, max);
        for (int i = 0; i < pets.size(); i++) {
            if (i > 0) sb.append(" • ");
            sb.append(pets.get(i).optString("name"));
        }
        return sb.toString();
    }
    /** « utilisé dans : raid/arène/… » depuis teams48 (ou miroir local). */
    private String team48Usage(int petId) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < TEAM48_GAMES.length; i++)
            if (team48Ids(TEAM48_GAMES[i]).contains(petId)) {
                if (sb.length() > 0) sb.append(" / ");
                sb.append(TEAM48_LABELS[i]);
            }
        return sb.toString();
    }
    private int ownedCount48() { return arr("dragons").length(); }
    /** Production habitat estimée d'un pet (part de son habitat), pour le tri. */
    private double petIncome48(JSONObject d) {
        if (d == null) return 0;
        if (d.has("income_per_min")) return d.optDouble("income_per_min");
        int el = d.optInt("habitat", -1);
        if (el < 0) return 0;
        JSONObject h = harvest48ForElement(el);
        if (h == null) return 0;
        int housed = 0;
        JSONArray all = arr("dragons");
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null && o.optInt("habitat", -1) == el) housed++;
        }
        return housed <= 0 ? 0 : h.optDouble("income_per_min") / housed;
    }
    // ---- Météo du jour 48 (repli simulation12) ----
    private String[] weather48() {
        JSONObject w = v48().optJSONObject("weather48");
        if (w != null && (!w.optString("label").isEmpty() || !w.optString("kind").isEmpty())) {
            String bonus = w.optString("bonus");
            return new String[]{w.optString("label", w.optString("kind")), bonus};
        }
        JSONObject sim = state == null ? null : state.optJSONObject("simulation12");
        if (sim != null && !sim.optString("weather").isEmpty())
            return new String[]{sim.optString("weather"), ""};
        return new String[]{"", ""};
    }
    // ---- Expédition 48 (v48.expedition, minuteur local en repli) ----
    private JSONObject expedition48() {
        JSONObject e = v48().optJSONObject("expedition");
        if (e != null && (e.has("active") || e.has("ends_at"))) return e;
        JSONObject o = new JSONObject();
        try {
            long ends = prefs == null ? 0 : prefs.getLong("exp48_ends", 0);
            String csv = prefs == null ? "" : prefs.getString("exp48_pets", "");
            JSONArray ids = new JSONArray();
            if (csv != null && !csv.isEmpty()) for (String part : csv.split(","))
                try { ids.put(Integer.parseInt(part.trim())); } catch (Exception ignored) {}
            o.put("active", ends > 0);
            o.put("pet_ids", ids);
            o.put("ends_at", ends);
            o.put("ready", ends > 0 && System.currentTimeMillis() / 1000L >= ends);
            o.put("local48", true);
        } catch (Exception ignored) {}
        return o;
    }
    private void visitOpponent44(JSONObject t, String action) {
        if (t == null) return;
        opp44Target = t; visit28Target = t;
        command("opponent44", extra("bot_id", t.optString("bot_id"), "action", action), false);
        scout44 = true;
        startRaid25(t, t.optBoolean("revenge") ? "revenge" : "world");
        if (raidBattle != null) { raidBattle.paused = true;
            raidBattle.message = "🔭 VISITE 3D — tourne, zoome, puis Attaquer ou Retour adversaires"; }
    }
    private void goScreen(int target, String title, String subtitle, String icon) {
        saveScroll(); showTransition(title, subtitle, icon, () -> { screen = target; scroll = scrollFor(target); if (target == SCR_EXPLORE) syncAvatarFromState(); });
        // 45 nouvelle musique originale selon l'écran.
        if (raidAudio != null) {
            raidAudio.setEnabled(soundOn());
            if (target == SCR_ARENA27 || target == SCR_RAID_BATTLE25) playMusic50("raid45");
            else if (target == SCR_MENU || target == SCR_WORLD3D || target == SCR_BUILD45
                    || target == SCR_WILD45 || target == SCR_EGGS) playMusic50("menu45");
        }
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        installCrashJournal();
        try {
            prefs = getSharedPreferences("leafdragons", MODE_PRIVATE);
            safeStartup = prefs.getBoolean("startup_incomplete", false) || !NATIVE_READY;
            prefs.edit().putBoolean("startup_incomplete", true).commit();
            profileSlot = prefs.getInt("profile_slot", 1);
            try { tones = new ToneGenerator(AudioManager.STREAM_MUSIC, 55); } catch (Throwable ignored) {}
            if (!NATIVE_READY) throw new IllegalStateException("Moteur natif indisponible: " + NATIVE_ERROR);
            loadProfile();
            if (state == null) throw new IllegalStateException("État du jeu vide après chargement");
            view = new GameView(this);
            rootLayout = new FrameLayout(this);
            rootLayout.addView(view, new FrameLayout.LayoutParams(-1, -1));
            setContentView(rootLayout); // Canvas d'abord: premier écran garanti sans GL
            try { raidAssets = new Raid25.Assets(this); } catch (Throwable ignored) {}
            try { raidAudio = new Raid25.Audio(this); raidAudio.setEnabled(soundOn()); } catch (Throwable ignored) {}
            if (safeStartup) {
                toastMsg = "Mode sûr: OpenGL désactivé après un démarrage interrompu";
                toastUntil = System.currentTimeMillis() + 5000;
            }
            handler.postDelayed(() -> {
                if (prefs != null) prefs.edit().putBoolean("startup_incomplete", false).apply();
                if (!safeStartup && glEnabled()) attachGLViews();
                if (view != null) view.invalidate();
            }, 650);
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    // 21.0 : pets vivants partout, cadence selon qualité, pause hors écran.
                    if (!activityResumed || view == null || view.getVisibility() != View.VISIBLE) {
                        handler.postDelayed(this, 500); return;
                    }
                    view.invalidate();
                    // 36 perf: 33 ms seulement temps réel (raid/arène/hubs action),
                    // ~15 fps écrans animés, 400 ms écrans calmes/statiques, 1 s mode calme.
                    long nowMs = System.currentTimeMillis();
                    boolean overlayAnim = nowMs < transitionUntil || nowMs < toastUntil
                            || !cineKind.isEmpty() || nowMs < rewardBurstUntil;
                    boolean realtime = screen == SCR_RAID_BATTLE25 || screen == SCR_ARENA27
                            || screen == SCR_CLAN27 || screen == SCR_PLAY32 || screen == SCR_TITANS35 || screen == SCR_WAR36 || screen == SCR_HYBRID42 || screen == SCR_DIM43
                            || screen == SCR_ATELIER34 || screen == SCR_WORLD3D || screen == SCR_EXPLORE;
                    boolean animated = overlayAnim || realtime || screen == SCR_MENU
                            || screen == SCR_KINGDOM || screen == SCR_LEGEND33 || screen == SCR_BATTLE
                            || screen == SCR_DRAGONS || screen == SCR_INDEX || screen == SCR_EGGS
                            || screen == SCR_BREED || screen == SCR_SHOP || screen == SCR_ROUTE
                            || screen == SCR_ISLANDS || screen == SCR_THEMED || screen == SCR_WORLD
                            || screen == SCR_ADVENTURE || screen == SCR_KINGDOM16 || screen == SCR_PET_DETAIL;
                    int q = glQuality();
                    long delay = calmMode() ? 1000 : realtime ? 33
                            : animated ? (q == 0 ? 125 : 66) : 400;
                    handler.postDelayed(this, delay);
                }
            }, 33);
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    try { command("tick", null, false); } catch (Throwable t) { journal(t); }
                    handler.postDelayed(this, 30000);
                }
            }, 30000);
        } catch (Throwable t) {
            journal(t);
            startupError = String.valueOf(t);
            showStartupError(t);
        }
    }
    private void attachGLViews() {
        if (rootLayout == null || view == null) return;
        try {
            if (raid3DView == null) {
                raid3DView = new Raid3DView(this);
                raid3DView.setVisibility(View.GONE);
                rootLayout.addView(raid3DView, 0, new FrameLayout.LayoutParams(-1, -1));
            }
            if (raidFilamentView == null && !raidFilamentFailed) {
                // 30 : moteur Filament créé seulement à la 1re entrée en raid
                // (démarrage sûr) ; échec -> repli Raid3DView sprites 29.
                raidFilamentView = new RaidFilamentView(this);
                raidFilamentView.setFailureListener(t -> {
                    journal(t);
                    raidFilamentFailed = true;
                    handler.post(() -> {
                        try {
                            if (raidFilamentView != null) {
                                float[] cam = raidFilamentView.cameraState();
                                if (raid3DView != null)
                                    raid3DView.setCamera(cam[0], cam[1], cam[2], cam[3], cam[4]);
                                raidFilamentView.setActive(false);
                            }
                        } catch (Throwable ignored) {}
                        if (view != null) view.invalidate();
                    });
                });
                rootLayout.addView(raidFilamentView, 0, new FrameLayout.LayoutParams(-1, -1));
            }
        } catch (Throwable t) { journal(t); raid3DView = null; }
        try {
            if (glView == null) {
                glView = new LeafGLView(this);
                rootLayout.addView(glView, 0, new FrameLayout.LayoutParams(-1, -1));
            }
        } catch (Throwable t) { journal(t); glView = null; safeStartup = true; }
        try {
            if (world3DView == null && !filamentFailed) {
                // 17.0 : Filament PBR d'abord, repli OpenGL 16.0 automatique.
                FilamentWorldView filament = new FilamentWorldView(this);
                filament.setFailureListener(t -> {
                    journal(t);
                    filamentFailed = true;
                    handler.post(() -> {
                        try {
                            if (world3DView == filament) {
                                rootLayout.removeView(filament);
                                World3DView fallback = new World3DView(this);
                                fallback.setVisibility(View.GONE);
                                rootLayout.addView(fallback, 0, new FrameLayout.LayoutParams(-1, -1));
                                world3DView = fallback;
                                world3dLastSync = 0;
                                syncWorld3D(true);
                            }
                        } catch (Throwable t2) { journal(t2); world3DView = null; safeStartup = true; }
                        if (view != null) view.invalidate();
                    });
                });
                world3DView = filament;
                world3DView.setVisibility(View.GONE);
                rootLayout.addView(filament, 0, new FrameLayout.LayoutParams(-1, -1));
            }
        } catch (Throwable t) {
            journal(t); filamentFailed = true;
            try {
                World3DView fallback = new World3DView(this);
                fallback.setVisibility(View.GONE);
                rootLayout.addView(fallback, 0, new FrameLayout.LayoutParams(-1, -1));
                world3DView = fallback;
            } catch (Throwable t2) { journal(t2); world3DView = null; safeStartup = true; }
        }
    }

    private void preloadRaidDeck37() {
        if (raidFilamentView == null || state == null) return;
        JSONObject raid = state.optJSONObject("raid25");
        JSONArray cards = raid == null ? null : raid.optJSONArray("cards");
        if (cards == null) return;
        java.util.List<String> keys = new java.util.ArrayList<>();
        for (int i = 0; i < cards.length() && keys.size() < 8; i++) {
            JSONObject card = cards.optJSONObject(i); if (card == null) continue;
            String lin = card.optString("glb_lineage", "");
            int st = card.optInt("glb_stage", 0);
            if (!lin.isEmpty() && st >= 1) keys.add(lin + "-stage" + Math.max(1, Math.min(5, st)));
        }
        raidFilamentView.preloadKeys37(keys);
    }
    private void startRaid25(JSONObject target, String scope) {
        if (target == null) return;
        raidSelectedTarget = target;
        raidScope = scope == null ? "world" : scope;
        raidResultShown = false;
        raidBattle = new Raid25.Battle(state, target, raidScope, new Raid25.Listener() {
            @Override public void onRaidFinished(Raid25.Battle battle) {
                handler.post(() -> {
                    if (raidResultShown) return;
                    raidResultShown = true;
                    JSONObject extra = extra("bot_id", battle.botId, "destruction", battle.destruction(),
                            "loot_pct", Math.round(battle.lootFraction() * 100f), // 36 butin lié bâtiments détruits
                            "town_hall", battle.townHallDown() ? 1 : 0,
                            "seconds", (int)Math.round(battle.elapsed), "deployed", battle.deployed,
                            "scope", battle.scope);
                    command("raid25_finish", extra, false);
                    // 47 records/historique raid (transactionnel côté moteur).
                    command("v47_record", extra("kind", "raid",
                            "value", battle.destruction(),
                            "label", "Raid " + battle.targetName + " : "
                                    + battle.destruction() + "% • " + battle.stars()
                                    + " étoile(s) • " + Math.round(battle.elapsed) + " s"), false);
                    if (raidAudio != null) {
                        raidAudio.play(battle.stars() > 0 ? "victory" : "defeat");
                        playMusic50("menu45");
                    }
                    if (view != null) view.invalidate();
                });
            }
            @Override public void onRaidSound(String name) {
                if (raidAudio != null) raidAudio.play(name);
            }
        });
        if (raid3DView != null) { raid3DView.setPetMode49(petModeIA49()); raid3DView.setBattle(raidBattle); }
        preloadRaidDeck37();
        if (raidFilamentView != null) { raidFilamentView.setPetMode49(petModeIA49()); raidFilamentView.setBattle(raidBattle); }
        restoreRaidCamera38(); // 38 angle/zoom retrouvés, défaut isométrique -35°
        if (raidAssets != null) {
            raidAssets.preload("biomes", raidBattle.biome, 1400, () -> { if (view != null) view.postInvalidate(); });
            // 39 aucun préchargement de cartes génériques : pets possédés seulement.
        }
        if (raidAudio != null) { raidAudio.setEnabled(soundOn()); playMusic50("raid45"); }
        goScreen(SCR_RAID_BATTLE25, "Raid du royaume ennemi",
                "Déploie tes cartes dans la zone cyan et détruis la citadelle…", "⚔️");
    }
    private void leaveRaid25() {
        saveRaidCamera38();
        if (raid3DView != null) raid3DView.setActive(false);
        if (raidFilamentView != null) raidFilamentView.setActive(false);
        if (raidAudio != null) playMusic50("menu45");
        goScreen(SCR_RAID25, "Raid royaume ennemi", "Cibles, deck, butin et replays…", "🏰");
    }

    // 30 raid : Filament GLB principal, Raid3DView sprites en repli, Canvas secours.
    private boolean raidUseFilament() {
        return raidFilamentView != null && !raidFilamentFailed && !safeStartup;
    }
    private String raidRendererLabel() {
        if (raidUseFilament() && raidFilamentView.isReady())
            return petModeIA49()
                    ? "Rendu: Filament 3D — bâtiments au sol + tes pets IA de toutes les vues"
                    : "Rendu: Filament 3D — bâtiments au sol + " + raidFilamentView.glbUnitCount() + " pets GLB";
        if (raid3DView != null && !safeStartup && raid3DView.isReady())
            return "Rendu: OpenGL 3D — bâtiments et pets au sol";
        return "Rendu: Sprites secours";
    }
    // 38 caméra raid Castle Clash : orbite 360°, zoom/pan, boutons secours,
    // angle mémorisé entre raids (prefs locales, sauvegarde moteur intacte).
    private float[] raidCameraState38() {
        if (raidUseFilament()) return raidFilamentView.cameraState();
        return raid3DView == null ? new float[]{-0.62f, 0.84f, 46f, 0f, -2f} : raid3DView.cameraState();
    }
    private void applyRaidCamera38(float[] c, boolean snap) {
        if (raid3DView != null) raid3DView.setCamera38(c[0], c[1], c[2], c[3], c[4], snap);
        if (raidFilamentView != null) raidFilamentView.setCamera38(c[0], c[1], c[2], c[3], c[4], snap);
    }
    private void restoreRaidCamera38() {
        float[] c = {-0.62f, 0.84f, 46f, 0f, -2f};
        if (prefs != null) {
            c[0] = prefs.getFloat("raid38_yaw", c[0]); c[1] = prefs.getFloat("raid38_pitch", c[1]);
            c[2] = prefs.getFloat("raid38_dist", c[2]); c[3] = prefs.getFloat("raid38_panx", c[3]);
            c[4] = prefs.getFloat("raid38_panz", c[4]);
        }
        // 38 la sauvegarde moteur (modes38) fait foi si elle a déjà servi.
        JSONObject m38 = state == null ? null : state.optJSONObject("modes38");
        if (m38 != null && m38.optInt("uses", 0) > 0) {
            c[0] = (float) m38.optDouble("yaw", c[0]); c[1] = (float) m38.optDouble("pitch", c[1]);
            c[2] = (float) m38.optDouble("dist", c[2]); c[3] = (float) m38.optDouble("panx", c[3]);
            c[4] = (float) m38.optDouble("panz", c[4]);
        }
        applyRaidCamera38(c, true);
    }
    private void saveRaidCamera38() {
        if (prefs == null) return;
        float[] c = raidCameraState38();
        prefs.edit().putFloat("raid38_yaw", c[0]).putFloat("raid38_pitch", c[1])
                .putFloat("raid38_dist", c[2]).putFloat("raid38_panx", c[3])
                .putFloat("raid38_panz", c[4]).apply();
        command("camera38", extra("yaw", (double) c[0], "pitch", (double) c[1],
                "dist", (double) c[2], "panx", (double) c[3], "panz", (double) c[4]), false);
    }
    private void raidOrbitStep38(float degrees) {
        if (raidUseFilament()) raidFilamentView.orbitStep(degrees);
        else if (raid3DView != null) raid3DView.orbitStep(degrees);
        saveRaidCamera38();
    }
    private void raidZoomStep38(float factor) {
        if (raidUseFilament()) raidFilamentView.zoomStep(factor);
        else if (raid3DView != null) raid3DView.zoomStep(factor);
        saveRaidCamera38();
    }
    private void raidRecenter38() {
        applyRaidCamera38(new float[]{-0.62f, 0.84f, 46f, 0f, -2f}, false);
        saveRaidCamera38();
    }
    private void raidOrbit(float dx, float dy) {
        if (raidUseFilament()) raidFilamentView.orbit(dx, dy);
        else if (raid3DView != null) raid3DView.orbit(dx, dy);
    }
    private void raidZoomPan(float factor, float dx, float dy) {
        if (raidUseFilament()) { raidFilamentView.zoom(factor); raidFilamentView.pan(dx, dy); }
        else if (raid3DView != null) { raid3DView.zoom(factor); raid3DView.pan(dx, dy); }
    }
    private float[] raidGroundPoint(float x, float y) {
        if (raidUseFilament()) return raidFilamentView.groundPoint(x, y);
        return raid3DView == null ? null : raid3DView.groundPoint(x, y);
    }
    private float[] raidProject(boolean filament3D, float x, float y, float z) {
        return filament3D && raidFilamentView != null
                ? raidFilamentView.project(x, y, z) : raid3DView.project(x, y, z);
    }

    private void journal(Throwable error) {
        try {
            File f = new File(getFilesDir(), "leafdragons_crash.txt");
            try (FileWriter w = new FileWriter(f, true)) {
                w.write(new java.util.Date() + " " + error + "\n");
                for (StackTraceElement e : error.getStackTrace()) w.write("  " + e + "\n");
            }
        } catch (Throwable ignored) {}
    }
    private void showStartupError(Throwable t) {
        try {
            TextView tv = new TextView(this);
            tv.setText("Leaf of Legend — démarrage protégé\n\nLe jeu ne s'est pas fermé: une erreur a été isolée et ta sauvegarde n'a pas été effacée.\n\n" + t + "\n\nFerme puis rouvre l'application: le prochain lancement utilisera le mode sûr Canvas sans OpenGL. Envoie une capture de cet écran si cela recommence.");
            tv.setTextColor(0xFFFFFFFF); tv.setBackgroundColor(0xFF10251C);
            tv.setTextSize(20); tv.setPadding(48, 48, 48, 48);
            setContentView(tv);
        } catch (Throwable ignored) {}
    }

    private void installCrashJournal() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                File f = new File(getFilesDir(), "leafdragons_crash.txt");
                try (FileWriter w = new FileWriter(f, true)) {
                    w.write(new java.util.Date() + " " + error + "\n");
                    for (StackTraceElement e : error.getStackTrace()) w.write("  " + e + "\n");
                }
            } catch (Exception ignored) {}
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    private String saveKey() { return "save_profile_" + profileSlot; }

    private boolean saveLooksValid(String save) {
        if (save == null || save.isEmpty()) return false;
        try {
            JSONObject j = new JSONObject(save);
            JSONArray d = j.optJSONArray("dragons");
            JSONArray e = j.optJSONArray("eggs");
            return (d != null && d.length() > 0) || (e != null && e.length() > 0);
        } catch (Exception ex) { return false; }
    }
    private void loadProfile() {
        String raw = prefs.getString(saveKey(), "");
        String save = raw;
        loadFailedSaveExisted = false;
        lastPersistedSave = null; lastPersistedValid = false;
        if (!saveLooksValid(save)) {
            String backup = prefs.getString(saveKey() + "_backup", "");
            if (saveLooksValid(backup)) {
                // 36: garder une copie de la principale illisible avant repli.
                if (!raw.isEmpty()) prefs.edit().putString(saveKey() + "_corrupt", raw).apply();
                save = backup;
            } else if (!raw.isEmpty() || !backup.isEmpty()) {
                // 36: save existante mais illisible (principale et backup) :
                // démarrer sans jamais écraser ni l'une ni l'autre (persist -> _recovery).
                loadFailedSaveExisted = true;
                save = "";
            }
        }
        commandRaw("load", extra("save", save));
        SharedPreferences old = getSharedPreferences("leaf1game2d_progress", MODE_PRIVATE);
        if (old.contains("coins") && !prefs.getBoolean("migrated_old_" + profileSlot, false)) {
            command("migrate_old", extra(
                    "coins", old.getInt("coins", 0), "xp", old.getInt("xp", 0),
                    "level", old.getInt("level", 1), "eggs", old.getInt("eggs", 0),
                    "hatched", old.getInt("hatched", 0)), true);
            prefs.edit().putBoolean("migrated_old_" + profileSlot, true).apply();
        }
    }

    private void persist() { persist(false); }
    private void persist(boolean commit) {
        if (state == null || prefs == null) return;
        String save = state.optString("save", "");
        if (save.isEmpty()) return;
        if (loadFailedSaveExisted) {
            // 36: progression du nouveau royaume à part, save illisible intacte.
            SharedPreferences.Editor ed = prefs.edit().putString(saveKey() + "_recovery", save);
            if (commit) ed.commit(); else ed.apply();
            return;
        }
        if (save.equals(lastPersistedSave)) {
            if (commit) prefs.edit().putString(saveKey(), save).commit(); // flush onPause
            return;
        }
        String old = prefs.getString(saveKey(), "");
        // 36: pas de reparse complet à chaque persist si on connaît déjà l'ancien.
        boolean oldValid = old.equals(lastPersistedSave) ? lastPersistedValid
                : saveLooksValid(old);
        SharedPreferences.Editor ed = prefs.edit().putString(saveKey(), save);
        if (oldValid && !old.equals(save)) ed.putString(saveKey() + "_backup", old);
        if (commit) ed.commit(); else ed.apply();
        lastPersistedSave = save;
        // Contrôle structurel léger du nouveau contenu (parse complet seulement au load).
        lastPersistedValid = save.length() > 20 && save.charAt(0) == '{'
                && (save.contains("\"dragons\"") || save.contains("\"eggs\""));
    }

    private JSONObject commandRaw(String op, JSONObject extra) {
        // 36: reset/import explicites = l'utilisateur assume l'écrasement.
        if ("reset".equals(op) || "import_save".equals(op)) loadFailedSaveExisted = false;
        if (!NATIVE_READY) { toastMsg = "Moteur natif indisponible"; toastUntil = System.currentTimeMillis() + 4000; return new JSONObject(); }
        try {
            JSONObject cmd = extra == null ? new JSONObject() : extra;
            cmd.put("op", op);
            cmd.put("now", System.currentTimeMillis() / 1000L);
            JSONObject r = new JSONObject(nativeDragonsCommand(cmd.toString()));
            if (r.has("state")) {
                JSONObject oldState = state;
                JSONObject ns = r.getJSONObject("state");
                boolean freshCatalog = ns.has("catalog");
                // Réponses légères: conserver les gros tableaux déjà connus.
                if (oldState != null) {
                    for (String key : new String[]{"catalog", "skills", "elements", "title_catalog", "decor_catalog", "evolution_index", "archetype_catalog"}) {
                        if (!ns.has(key) && oldState.has(key)) ns.put(key, oldState.get(key));
                    }
                }
                state = ns;
                if (freshCatalog) {
                    rebuildSpeciesMap();
                    syncAvatarFromState();
                    indexCache = null;
                }
            }
            persist();
            return r;
        } catch (Throwable e) {
            journal(e);
            toastMsg = "Erreur isolée : " + e.getMessage();
            toastUntil = System.currentTimeMillis() + 3500;
            return new JSONObject();
        }
    }

    private void command(String op, JSONObject extra, boolean feedback) {
        // 50 confirmation avant dépenses (réglage) : achats seulement.
        if ("1".equals(setting50("confirm_spend", "0"))
                && (op.contains("buy") || op.contains("purchase"))
                && (extra == null || !extra.optBoolean("confirm50"))) {
            JSONObject ex = extra == null ? new JSONObject() : extra;
            try { ex.put("confirm50", true); } catch (Throwable ignored) {}
            confirmDialog("Confirmer la dépense ?",
                    "Tu as activé la confirmation avant dépenses (Atelier > Réglages).",
                    () -> command(op, ex, feedback));
            return;
        }
        JSONObject r = commandRaw(op, extra);
        if (r.optBoolean("ok", false) && "enter_place".equals(op))
            goScreen(SCR_INTERIOR, "Ouverture du bâtiment", "Intérieur, habitants et hasard t'attendent…", "🏠");
        if (r.optBoolean("ok", false) && ("dungeon_start".equals(op) || "dungeon_enter".equals(op) || "dungeon_next".equals(op)))
            goScreen(SCR_BATTLE, "Descente dans le donjon", "Pièges, coffres, boss et artefact d'ère…", "🕳️");
        if (r.optBoolean("ok", false) && ("bot_challenge".equals(op) || "guild_war".equals(op)
                || "raid_attack".equals(op) || "defense_wave".equals(op) || "tournament_start".equals(op) || "guild_boss".equals(op)))
            goScreen(SCR_BATTLE, "raid_attack".equals(op) ? "Visite du royaume rival" : "Préparation du combat",
                    "Dragons, héros, tours et stratégie en place…", "⚔️");
        if (r.optBoolean("ok", false) && ("world_travel".equals(op) || "route_travel".equals(op)
                || "island_travel".equals(op) || "select_island".equals(op) || "era_travel".equals(op) || "era_unlock".equals(op)))
            showTransition("Voyage en cours", "Dragons volants, nuages et nouvelle ère…", "🏝️", null);
        if (r.optBoolean("ok", false) && "egg_shop_buy".equals(op)) hatchAnimStart = System.currentTimeMillis();
        if (r.optBoolean("ok", false) && ("summon15".equals(op) || "summon_species".equals(op))) summonAnimStart = System.currentTimeMillis();
        if (r.optBoolean("ok", false) && (op.startsWith("battle_") || op.contains("boss") || op.contains("tournament"))) battleAnimStart = System.currentTimeMillis();
        if (r.optBoolean("ok", false) && ("evolve".equals(op) || op.contains("evolution")
                || (("feed".equals(op) || "feed_batch".equals(op)) && r.optString("msg","").contains("ÉVOLUTION"))))
            evolutionAnimStart = System.currentTimeMillis();
        if (r.optBoolean("ok", false) && op.contains("capture")) captureAnimStart = System.currentTimeMillis();
        String msg = r.optString("msg", "");
        boolean cine = false;
        if (r.optBoolean("ok", false)) {
            String kind = null, title = "";
            int cnt = extra == null ? 1 : Math.max(1, extra.optInt("count", 1));
            if ("egg_shop_buy".equals(op)) { kind = "egg"; title = "🥚 OUVERTURE D'ŒUF x" + cnt; }
            else if (op.startsWith("summon")) { kind = "portal"; title = "✨ PORTAIL D'INVOCATION x" + cnt; }
            else if ("trade_confirm".equals(op) || "trade_dragon".equals(op)) { kind = "trade"; title = "🔁 TRADE ACCOMPLI"; }
            else if (op.contains("capture") || "encounter_action".equals(op)) { kind = "capture"; title = "🎯 CAPTURE !"; }
            else if ("fusion".equals(op)) { kind = "fusion"; title = "🧬 FUSION !"; }
            else if ("evolve".equals(op) || op.contains("evolution") || op.startsWith("form_")) { kind = "evolution"; title = "🌿 ÉVOLUTION !"; }
            else if (op.contains("chest") || op.contains("claim") || op.contains("reward") || op.contains("quest")) { kind = "chest"; title = "🎁 RÉCOMPENSE !"; }
            else if (op.contains("forge")) { kind = "forge"; title = "⚒️ FORGE !"; }
            else if (op.contains("boss")) { kind = "boss"; title = "👑 BOSS !"; }
            else if (op.contains("upgrade") || op.contains("building") || op.startsWith("shop16") || op.startsWith("inventory16")) { kind = "building"; title = "🏰 AMÉLIORATION !"; }
            else if (("feed".equals(op) || "feed_batch".equals(op)) && msg.contains("ÉVOLUTION")) { kind = "evolution"; title = "🌿 ÉVOLUTION !"; }
            else if ("feed".equals(op) || "feed_batch".equals(op) || op.contains("train") || op.contains("talent") || op.contains("rank_up") || op.contains("grade_up")) { kind = "level"; title = "⭐ PROGRESSION !"; }
            JSONObject bat = state == null ? null : state.optJSONObject("battle");
            if (bat != null && bat.optBoolean("finished") && op.startsWith("battle")) {
                kind = bat.optBoolean("won") ? "victory" : "defeat";
                title = bat.optBoolean("won") ? "🏆 VICTOIRE !" : "💫 DÉFAITE — revanche bientôt";
            }
            if (kind != null) {
                cine = true; cineKind = kind; cineTitle = title; cineMsg = msg; cineCount = cnt;
                cineStart = System.currentTimeMillis();
                long base = "egg".equals(kind) ? (cnt >= 10 ? 9500 : cnt >= 3 ? 6800 : 4600)
                        : "portal".equals(kind) ? (cnt >= 10 ? 8000 : 4800)
                        : "evolution".equals(kind) ? 7200 : 4200; // 40 évolution maximale plein écran
                if (prefs != null && prefs.getBoolean("cine_auto", false)) base = base * 2 / 3;
                if (calmMode()) base = "evolution".equals(kind) ? 3600 : 2600;
                cineDuration = base;
                JSONArray dr = state == null ? null : state.optJSONArray("dragons");
                cineDragonId = extra != null && extra.has("dragon_id") ? extra.optInt("dragon_id")
                        : (dr != null && dr.length() > 0 ? dr.optJSONObject(dr.length() - 1).optInt("id") : -1);
                toastUntil = 0;
            }
        }
        if (feedback && !msg.isEmpty() && !cine) {
            toastMsg = msg;
            toastUntil = System.currentTimeMillis() + 3800;
            boolean ok = r.optBoolean("ok", false);
            beep(ok ? ToneGenerator.TONE_PROP_ACK : ToneGenerator.TONE_PROP_NACK);
            if (ok) { vibrate(25); rewardBurstUntil = System.currentTimeMillis() + 1400; }
        }
        if (view != null) view.invalidate();
    }

    private void beep(int tone) {
        if (!soundOn() || tones == null) return;
        try { tones.startTone(tone, 90); } catch (Exception ignored) {}
    }
    private void vibrate(long ms) {
        if (!vibrationOn()) return;
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {}
    }

    /** 12.0 : placements/habitats/tours/pets de l'île -> scène 3D. */
    private void syncWorld3D(boolean force) {
        if (world3DView == null || state == null) return;
        long nowMs = System.currentTimeMillis();
        if (!force && nowMs - world3dLastSync < 650) return;
        world3dLastSync = nowMs;
        int islandId = state.optInt("current_island");
        JSONObject island = null;
        JSONArray islands = arr("islands");
        for (int i = 0; i < islands.length(); i++) {
            JSONObject isl = islands.optJSONObject(i);
            if (isl != null && isl.optInt("id") == islandId) island = isl;
        }
        java.util.Map<String,Integer> kingdomLevels = new HashMap<>();
        JSONObject strat = state.optJSONObject("strategy12");
        JSONArray sbuild = strat == null ? null : strat.optJSONArray("buildings");
        if (sbuild != null) for (int i = 0; i < sbuild.length(); i++) {
            JSONObject b = sbuild.optJSONObject(i);
            if (b != null) kingdomLevels.put(b.optString("id"), b.optInt("level"));
        }
        java.util.Map<String,Integer> plainLevels = new HashMap<>();
        JSONArray builds = arr("buildings");
        for (int i = 0; i < builds.length(); i++) {
            JSONObject b = builds.optJSONObject(i);
            if (b != null) plainLevels.put(b.optString("id"), b.optInt("level"));
        }
        JSONObject island14 = state.optJSONObject("island14");
        int islandRing = island14 == null ? 0 : Math.max(0, Math.min(6, island14.optInt("ring")));
        float placeScale = 48f + islandRing * 7f;
        List<World3DGeometry.Entity> entities = new ArrayList<>();
        JSONArray placements = island == null ? new JSONArray() : island.optJSONArray("placements");
        if (placements != null) for (int i = 0; i < placements.length(); i++) {
            JSONObject pl = placements.optJSONObject(i);
            if (pl == null) continue;
            String kind = pl.optString("kind", "decor"), item = pl.optString("item", "arbre");
            int element = 2, level = 1;
            if (("habitat".equals(kind) || "tower".equals(kind)) && item.length() > 0
                    && Character.isDigit(item.charAt(item.length() - 1))) {
                element = item.charAt(item.length() - 1) - '0';
                JSONArray habs = arr("habitats");
                if ("habitat".equals(kind) && element < habs.length() && habs.optJSONObject(element) != null)
                    level = Math.max(1, habs.optJSONObject(element).optInt("level"));
                JSONArray towers = arr("guardian_towers");
                if ("tower".equals(kind) && element < towers.length() && towers.optJSONObject(element) != null)
                    level = Math.max(1, towers.optJSONObject(element).optInt("level"));
            } else if ("building".equals(kind)) {
                level = Math.max(1, plainLevels.containsKey(item) ? plainLevels.get(item) : 1);
                element = Math.abs(item.hashCode()) % 10;
            }
            float fx = (float) pl.optDouble("fx", 500), fy = (float) pl.optDouble("fy", 500);
            entities.add(new World3DGeometry.Entity(pl.optInt("uid"), kind, item,
                    pl.optString("label", item), (fx / 1000f - 0.5f) * placeScale,
                    (fy / 1000f - 0.5f) * (40f + islandRing * 6f), level, element, pl.optInt("rot")));
        }
        // 39 royaume vide Castle Clash : aucune base, aucun habitat, aucun village préplacé.
        // Seules les entités ci-dessus = placements sauvegardés de Pierre.
        // 13.0 : pets bulle suiveurs = équipe deck (mesh dynamique local).
        List<World3DGeometry.Pet> pets = new ArrayList<>();
        JSONArray dragons = arr("dragons");
        JSONObject bubble = state.optJSONObject("bubble13");
        float bubbleScale = bubble == null ? 0.7f
                : Math.min(1.9f, 0.45f + bubble.optInt("size") / 220f);
        for (int pass = 0; pass < 2 && pets.size() < 8; pass++)
        for (int i = 0; i < dragons.length() && pets.size() < 8; i++) {
            JSONObject d = dragons.optJSONObject(i);
            if (d == null) continue;
            boolean inDeck = d.optInt("deck_slot", -1) >= 0;
            if ((pass == 0) != inDeck) continue;
            JSONObject sp = speciesOf(d.optString("species"));
            World3DGeometry.Pet pet = new World3DGeometry.Pet(
                    Math.floorMod(sp.optInt("visual_seed", sp.optInt("seed", i + 1)) * 31 + bodyPlanOf(sp) * 7 + sp.optInt("element") * 13, 64),
                    sp.optInt("element"), d.optInt("stage"), bodyPlanOf(sp), 0, 0);
            pet.visual = petArt48(d); // 49 même artwork IA que Menu/fiche
            pet.bubble = false; // 15.0 : taps à bulles supprimés, pets animaux normaux
            pet.shiny = d.optBoolean("shiny");
            pet.variant = d.optInt("size_tier") >= 2 ? 4 : d.optInt("form") > 0 ? 3
                    : d.optBoolean("shiny") ? 1 : 0;
            pet.bubbleSize = 0f;
            if (d.optInt("size_tier") > 0) pet.scale *= 1.3f;
            pets.add(pet);
        }
        // 39 : aucun boss/participant/pet d’habitat système dans le royaume.
        // 37 pets errants de l'île courante, visibles dans le royaume 3D.
        JSONObject m37 = state.optJSONObject("modes37");
        JSONArray wander = m37 == null ? null : m37.optJSONArray("island_wanderers");
        if (wander != null && islandId >= 0 && islandId < wander.length()) {
            JSONObject wi = wander.optJSONObject(islandId);
            JSONArray wpets = wi == null ? null : wi.optJSONArray("pets");
            if (wpets != null) for (int pi = 0; pi < wpets.length(); pi++) {
                JSONObject wp = wpets.optJSONObject(pi); if (wp == null) continue;
                JSONObject sp = speciesOf(wp.optString("species"));
                World3DGeometry.Entity we = new World3DGeometry.Entity(97800 + pi, "pet16",
                        wp.optString("species"), wp.optString("name"),
                        (float) (wp.optDouble("fx", 500) / 1000.0 - 0.5) * 44f,
                        (float) (wp.optDouble("fy", 500) / 1000.0 - 0.5) * 38f,
                        2, sp.optInt("element"), bodyPlanOf(sp));
                we.plan = bodyPlanOf(sp); we.stage = 2; we.seed = wp.optInt("visual_index", pi);
                we.visual = we.seed; // 49
                entities.add(we);
            }
        }
        // 47 pets assignés visibles dans/aux alentours de leur habitat 3D,
        // récolte prête visible quand la banque est bien remplie.
        try {
            JSONObject m45 = state.optJSONObject("modes45");
            JSONArray b45 = m45 == null ? null : m45.optJSONArray("buildings");
            java.util.Map<String, World3DGeometry.Entity> placed47 = new HashMap<>();
            for (World3DGeometry.Entity e : entities)
                if ("habitat".equals(e.kind) || "building".equals(e.kind)
                        || "tower".equals(e.kind)) placed47.put(e.item, e);
            if (b45 != null) for (int i = 0; i < b45.length(); i++) {
                JSONObject b = b45.optJSONObject(i); if (b == null) continue;
                String bid = b.optString("id");
                World3DGeometry.Entity host = placed47.get(bid);
                if (host == null && "habitat".equals(b.optString("kind")))
                    host = placed47.get("habitat" + b.optInt("element"));
                if (host == null) continue;
                JSONArray inside = b.optJSONArray("pets_inside");
                if (inside != null) for (int k = 0; k < Math.min(4, inside.length()); k++) {
                    JSONObject pd = inside.optJSONObject(k); if (pd == null) continue;
                    JSONObject dsp = speciesOf(pd.optString("species"));
                    double ang = k * 1.7 + i;
                    World3DGeometry.Entity pe = new World3DGeometry.Entity(
                            96000 + i * 10 + k, "pet47", pd.optString("species"),
                            pd.optString("name"),
                            host.x + (float) Math.cos(ang) * 2.6f,
                            host.z + (float) Math.sin(ang) * 2.1f,
                            Math.max(1, pd.optInt("level")), pd.optInt("element"), 0);
                    pe.plan = pd.optInt("body_plan", bodyPlanOf(dsp));
                    pe.stage = pd.optInt("stage"); pe.shiny = pd.optBoolean("shiny");
                    pe.seed = pd.optInt("visual_index", pd.optInt("id"));
                    pe.visual = pe.seed; // 49 même artwork IA que la fiche
                    entities.add(pe);
                }
            }
            JSONArray habs45 = m45 == null ? null : m45.optJSONArray("habitats");
            if (habs45 != null) for (int i = 0; i < habs45.length(); i++) {
                JSONObject h = habs45.optJSONObject(i); if (h == null) continue;
                long bank = h.optLong("bank"), cap = h.optLong("bank_cap");
                if (cap <= 0 || bank < cap / 2) continue;
                for (World3DGeometry.Entity e : entities)
                    if ("habitat".equals(e.kind) && e.element == h.optInt("element"))
                        e.ready = true;
            }
        } catch (Throwable ignored) {}
        int theme = island == null ? 2 : island.optInt("theme", 2);
        JSONObject v50theme = state.optJSONObject("v50");
        if (v50theme != null && v50theme.optInt("theme", 0) > 0)
            theme = Facet50.themeWorld(v50theme.optInt("theme")); // 50 thème créé
        JSONObject kingdom13 = state.optJSONObject("kingdom13");
        int districts = kingdom13 == null ? 1 : kingdom13.optInt("districts_unlocked", 1);
        if (world3DView instanceof World3DView) {
            World3DView w50 = (World3DView) world3DView;
            w50.setPetMode49(petModeIA49());
            w50.setBuildingMode50(buildingModeIA50());
            int decor50 = 2;
            try { decor50 = Integer.parseInt(setting50("decor_density", "2")); }
            catch (Throwable ignored) {}
            String amb50 = setting50("ambience", "auto");
            int varVisual50 = -1, varPalette50 = 0;
            JSONObject v50s = state.optJSONObject("v50");
            JSONObject var50 = v50s == null ? null : v50s.optJSONObject("variant");
            if (var50 != null && var50.optInt("dragon_id", -1) >= 0) {
                JSONObject vd = dragonById(var50.optInt("dragon_id"));
                if (vd != null) varVisual50 = petArt48(vd);
                varPalette50 = var50.optInt("palette");
            }
            w50.setFacet50(decor50, "1".equals(setting50("shadows", "1")),
                    "nuit".equals(amb50) || ("auto".equals(amb50) && isNight50()),
                    varVisual50, varPalette50);
        }
        world3DView.setScene(entities, pets, selectedWorldUid >= 0 ? selectedWorldUid : selectedPlacementUid, theme, glQuality(), calmMode(), districts, islandRing);
        if (world3dIsland != islandId) {
            world3dIsland = islandId;
            JSONObject avatar = state.optJSONObject("avatar");
            float ax = avatar == null ? 0 : (avatar.optInt("x", 50) / 100f - 0.5f) * 44f;
            float az = avatar == null ? 8 : (avatar.optInt("y", 55) / 100f - 0.5f) * 40f;
            world3DView.setAvatar(ax, az);
            world3DView.recenter();
        }
    }

    private String screenName(int scr) {
        switch (scr) {
            case SCR_MENU: return "Menu"; case SCR_KINGDOM: return "Royaume";
            case SCR_DRAGONS: return "Dragons"; case SCR_INDEX: return "Index";
            case SCR_ISLANDS: return "Îles"; case SCR_EXPLORE: return "Explorer";
            case SCR_BATTLE: return "Combat"; case SCR_ADVENTURE: return "Aventure";
            case SCR_MORE: return "Réglages"; case SCR_BREED: return "Élevage";
            case SCR_ROUTE: return "Route 25 îles"; case SCR_WORLD: return "Monde";
            case SCR_INTERIOR: return "Intérieur"; case SCR_TITLES: return "Titres";
            case SCR_EVOLUTION: return "Évolution"; case SCR_SHOP: return "Boutique";
            case SCR_CUSTOMIZE: return "Personnaliser"; case SCR_THEMED: return "Îles thématiques";
            case SCR_TOWERS: return "Tours"; case SCR_STRUCTURES: return "Structures";
            case SCR_TRADE: return "Échange"; case SCR_EVO_INDEX: return "Évolutions";
            case SCR_AGES: return "Âges"; case SCR_INVENTORY: return "Inventaire";
            case SCR_EGGS: return "Œufs"; case SCR_TEAM: return "Équipe"; case SCR_GUILD: return "Guilde";
            case SCR_WORLD3D: return "Citadelle dragon"; case SCR_STRATEGY: return "Stratégie";
            case SCR_KINGDOM16: return "Royaume manipulable"; case SCR_PET_DETAIL: return "Fiche pet";
            case SCR_RAID25: return "Raid royaume ennemi"; case SCR_RAID_BATTLE25: return "Raid en cours";
            case SCR_MODE26: return mode26Title();
            case SCR_ARENA27: return "Arène cartes"; case SCR_CLAN27: return "Guerre de clan"; case SCR_SHEET27: return "Fiche défense";
            case SCR_KINGDOMS28: return "Royaumes"; case SCR_PLAY32: return "Jeux";
            case SCR_LEGEND33: return "La Légende Vivante";
            case SCR_ATELIER34: return "Atelier Anime";
            case SCR_TITANS35: return "Titans";
            case SCR_WAR36: return "Guerre";
            case SCR_HYBRID42: return "Sanctuaire 42";
            case SCR_DIM43: return "Mondes 4D/5D";
            case SCR_PICK44: return "Choisir mon pet";
            case SCR_OPP44: return "Adversaires";
            case SCR_BUILD45: return "Bâtiments & habitats";
            case SCR_WILD45: return "Village sauvage 5D";
            case SCR_SEARCH46: return "Recherche & favoris";
            case SCR_DEFIS47: return "Défis & records";
            case SCR_EXPED48: return "Expéditions";
            case SCR_ATELIER50: return "Atelier de création";
            default: return "Leaf of Legend";
        }
    }
    private boolean navigateBack() {
        if (navHistory.isEmpty()) return false;
        suppressHistory = true;
        navForward.push(screen);
        screen = navHistory.pop(); scroll = scrollFor(screen);
        if (view != null) view.invalidate();
        return true;
    }
    private boolean navigateForward() {
        if (navForward.isEmpty()) return false;
        suppressHistory = true;
        navHistory.push(screen);
        screen = navForward.pop(); scroll = scrollFor(screen);
        if (view != null) view.invalidate();
        return true;
    }
    @Override public void onBackPressed() {
        // 9.0 : chemin revenir/repasser. Retour = écran précédent, puis menu, puis quitter.
        // 36: retour pendant la transition = annuler le voile et revenir vraiment.
        if (System.currentTimeMillis() < transitionUntil) cancelTransition();
        if (!cineKind.isEmpty()) { cineKind = ""; if (view != null) view.invalidate(); return; }
        if (navigateBack()) return;
        if (screen != SCR_MENU) {
            saveScroll(); screen = SCR_MENU; scroll = scrollFor(screen);
            if (view != null) view.invalidate();
        } else super.onBackPressed();
    }

    @Override protected void onResume() {
        super.onResume(); activityResumed = true;
        if (view != null) view.invalidate();
        if (glView != null) try { glView.onResume(); } catch (Throwable ignored) {}
        if (world3DView != null) try { world3DView.onResume(); } catch (Throwable ignored) {}
        if (raidAudio != null) raidAudio.resume();
    }
    @Override protected void onPause() {
        activityResumed = false; // pause animations Canvas hors écran
        if (glView != null) try { glView.onPause(); } catch (Throwable ignored) {}
        if (world3DView != null) try { world3DView.onPause(); } catch (Throwable ignored) {}
        if (raid3DView != null) try { raid3DView.setActive(false); } catch (Throwable ignored) {}
        if (raidFilamentView != null) try { raidFilamentView.setActive(false); } catch (Throwable ignored) {}
        if (raidAudio != null) raidAudio.pause();
        super.onPause();
        command("tick", null, false);
        persist(true); // 36 commit synchrone en pause
    }

    private JSONArray arr(String key) {
        if (state == null) return new JSONArray();
        JSONArray a = state.optJSONArray(key);
        return a == null ? new JSONArray() : a;
    }
    private void rebuildSpeciesMap() {
        speciesMap.clear();
        JSONArray cat = arr("catalog");
        for (int i = 0; i < cat.length(); i++) {
            JSONObject sp = cat.optJSONObject(i);
            if (sp != null) {
                speciesMap.put(sp.optString("id"), sp);
                maxRarity = Math.max(maxRarity, sp.optInt("rarity"));
            }
        }
    }
    private JSONObject speciesOf(String id) {
        if (id == null) return new JSONObject();
        if (speciesMap.isEmpty() && arr("catalog").length() > 0) rebuildSpeciesMap();
        JSONObject sp = speciesMap.get(id);
        return sp == null ? new JSONObject() : sp;
    }
    private JSONObject ownedDragonForSpecies(String speciesId) {
        JSONArray ds = arr("dragons");
        for (int i = 0; i < ds.length(); i++) {
            JSONObject d = ds.optJSONObject(i);
            if (d != null && speciesId.equals(d.optString("species"))) return d;
        }
        return null;
    }
    private JSONObject currentIsland() {
        JSONArray islands = arr("islands");
        int cur = state == null ? 0 : state.optInt("current_island");
        for (int i = 0; i < islands.length(); i++) {
            JSONObject isl = islands.optJSONObject(i);
            if (isl != null && isl.optInt("id") == cur) return isl;
        }
        return islands.length() > 0 ? islands.optJSONObject(0) : null;
    }
    private long fragUniversal() {
        JSONObject f = state == null ? null : state.optJSONObject("fragments");
        return f == null ? 0 : f.optLong("universal");
    }
    private long fragSpecies(String speciesId) {
        JSONObject f = state == null ? null : state.optJSONObject("fragments");
        JSONObject sp = f == null ? null : f.optJSONObject("species");
        return sp == null ? 0 : sp.optLong(speciesId);
    }
    private void syncAvatarFromState() {
        JSONObject av = state == null ? null : state.optJSONObject("avatar");
        if (av != null) {
            avatarLocalX = (float) av.optDouble("x", 50);
            avatarLocalY = (float) av.optDouble("y", 50);
            avatarLocalX = Math.max(2f, Math.min(98f, avatarLocalX));
            avatarLocalY = Math.max(2f, Math.min(98f, avatarLocalY));
            avatarInit = true;
        }
    }
    private static String trunc(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, Math.max(1, max - 1)) + "…";
    }
    private static int rarityColor(int rarity) {
        int[] colors = {0xFF78909C, 0xFF22C55E, 0xFF42A5F5, 0xFFAB47BC, 0xFFFFA726, 0xFFEF5350};
        return colors[Math.max(0, Math.min(colors.length - 1, rarity))];
    }
    private static String formLabel(int form) {
        return form == 1 ? "Forme X" : form == 2 ? "Forme Y" : form == 3 ? "Forme Z" : "Forme —";
    }
    private String decorEmoji(String id) {
        JSONArray cat = arr("decor_catalog");
        for (int i = 0; i < cat.length(); i++) { JSONObject d = cat.optJSONObject(i);
            if (d != null && id != null && id.equals(d.optString("id"))) return d.optString("emoji", "✨"); }
        switch (id == null ? "" : id) {
            case "arbre": return "🌳";
            case "rocher": return "🪨";
            case "fontaine": return "⛲";
            case "chateau": return "🏰";
            case "tour": return "🗼";
            case "nid": return "🪺";
            case "portail_decor": return "🌀";
            case "cristal": return "🔮";
            case "ruine": return "🏛️";
            case "phare": return "🗽";
            default: return "✨";
        }
    }
    private String decorName(String id) {
        JSONArray cat = arr("decor_catalog");
        for (int i = 0; i < cat.length(); i++) { JSONObject d = cat.optJSONObject(i);
            if (d != null && id != null && id.equals(d.optString("id"))) return d.optString("name", id); }
        switch (id == null ? "" : id) {
            case "arbre": return "Arbre";
            case "rocher": return "Rocher";
            case "fontaine": return "Fontaine";
            case "chateau": return "Château";
            case "tour": return "Tour";
            case "nid": return "Nid";
            case "portail_decor": return "Portail";
            case "cristal": return "Cristal";
            case "ruine": return "Ruine";
            case "phare": return "Phare";
            default: return id == null ? "Décor" : id;
        }
    }
    static final String[] BODY_PLAN_NAMES = {"Dragon classique", "Wyverne bipède", "Quadrupède à crocs",
            "Carapacé crabe", "Scorpion", "Serpent", "Tortue", "Oiseau", "Insecte", "Léviathan",
            "Golem", "Félin ailé", "Hippocampe céleste", "Araignée cristal",
            "Chauve-souris astrale", "Renard esprit"};
    static int bodyPlanOf(JSONObject sp) {
        if (sp == null) return 0;
        if (sp.has("body_plan")) return Math.max(0, Math.min(15, sp.optInt("body_plan")));
        // Repli 5.0 si le moteur n'a pas encore fourni le plan : dérivé stable de la graine.
        return Math.abs(sp.optInt("seed", 1) / 7) % 16;
    }
    static String planNameOf(JSONObject sp) {
        String n = sp == null ? "" : sp.optString("body_plan_name");
        return n.isEmpty() ? BODY_PLAN_NAMES[bodyPlanOf(sp)] : n;
    }
    static String familyNameOf(JSONObject sp) {
        String n = sp == null ? "" : sp.optString("family_name");
        return n.isEmpty() ? "Famille " + planNameOf(sp) : n;
    }
    static String variantNameOf(JSONObject sp) {
        String n = sp == null ? "" : sp.optString("variant_name");
        if (!n.isEmpty()) return n;
        String[] v = {"Base", "Rayée", "Pâle", "Cristal"};
        return v[Math.max(0, Math.min(3, sp == null ? 0 : sp.optInt("variant")))];
    }
    static String eggPatternOf(JSONObject obj, JSONObject sp) {
        String pat = obj == null ? "" : obj.optString("egg_pattern");
        if (pat.isEmpty() && obj != null) pat = obj.optString("egg_motif");
        if (pat.isEmpty() && sp != null) pat = sp.optString("egg_pattern");
        if (pat.isEmpty() && sp != null) pat = sp.optString("egg_motif");
        return pat;
    }
    private JSONObject dragonById(int id) {
        JSONArray ds = arr("dragons");
        for (int i = 0; i < ds.length(); i++) {
            JSONObject d = ds.optJSONObject(i);
            if (d != null && d.optInt("id") == id) return d;
        }
        return null;
    }
    private String elementName(int e) {
        JSONObject el = arr("elements").optJSONObject(e);
        return el == null ? "?" : el.optString("name");
    }
    private int elementColor(int e) {
        JSONObject el = arr("elements").optJSONObject(e);
        try { return Color.parseColor(el.optString("color", "#888888")); }
        catch (Exception ex) { return Color.GRAY; }
    }
    private int elementColor2(int e) {
        JSONObject el = arr("elements").optJSONObject(e);
        try { return Color.parseColor(el.optString("color2", "#CCCCCC")); }
        catch (Exception ex) { return Color.LTGRAY; }
    }
    private static String fmtTime(long sec) {
        if (sec <= 0) return "prêt !";
        if (sec < 60) return sec + " s";
        if (sec < 3600) return (sec / 60) + " min " + (sec % 60) + " s";
        return (sec / 3600) + " h " + ((sec % 3600) / 60) + " min";
    }
    private JSONObject extra(Object... kv) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i + 1 < kv.length; i += 2) o.put(String.valueOf(kv[i]), kv[i + 1]);
        } catch (Exception ignored) {}
        return o;
    }

    private void textDialog(String title, String initial, java.util.function.Consumer<String> done) {
        EditText input = new EditText(this);
        input.setText(initial);
        input.setSelection(input.getText().length());
        new AlertDialog.Builder(this).setTitle(title).setView(input)
                .setPositiveButton("OK", (d, w) -> done.accept(input.getText().toString().trim()))
                .setNegativeButton("Annuler", null).show();
    }
    private void toast(String msg) {
        toastMsg = msg;
        toastUntil = System.currentTimeMillis() + 3800;
        if (view != null) view.invalidate();
    }
    private void confirmDialog(String title, String message, Runnable done) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton("Oui", (d, w) -> done.run())
                .setNegativeButton("Non", null).show();
    }

    private static final int REQ_EXPORT = 41, REQ_IMPORT = 42;
    private void exportSaveFile() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "leafdragons-sauvegarde-profil" + profileSlot + ".json");
        startActivityForResult(i, REQ_EXPORT);
    }
    private void importSaveFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*");
        startActivityForResult(i, REQ_IMPORT);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (request == REQ_EXPORT) {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    out.write(state.optString("save", "{}").getBytes(StandardCharsets.UTF_8));
                }
                Toast.makeText(this, "Sauvegarde exportée", Toast.LENGTH_LONG).show();
            } else if (request == REQ_IMPORT) {
                StringBuilder sb = new StringBuilder();
                try (InputStream in = getContentResolver().openInputStream(uri);
                     BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                }
                command("import_save", extra("save", sb.toString()), true);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Erreur fichier : " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------ view
    private static final class Btn {
        RectF rect; String label; int color; Runnable action;
        Btn(float x, float y, float w, float h, String label, int color, Runnable action) {
            this.rect = new RectF(x, y, x + w, y + h);
            this.label = label; this.color = color; this.action = action;
        }
    }

    final class GameView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<Btn> buttons = new ArrayList<>();
        private float downY, lastY;
        private float downX = 0, lastX = 0, pinchDist = 0, pinchMidX = 0, pinchMidY = 0;
        private boolean dragged;
        private float contentHeight = 0;
        // 46 ancres de sections (enregistrées pendant le dessin, barre rapide).
        private final java.util.List<String> anchorNames46 = new ArrayList<>();
        private final java.util.List<Float> anchorYs46 = new ArrayList<>();
        private void anchor46(String name, float y) {
            if (name == null || name.isEmpty() || y < 0) return;
            int i = anchorNames46.indexOf(name);
            if (i >= 0) { anchorYs46.set(i, y); return; }
            if (anchorNames46.size() >= 10) return;
            anchorNames46.add(name); anchorYs46.add(y);
        }
        // 36 clip tactile (px écran) : contenu scrollé entre en-tête et nav,
        // chips menu dans leur fenêtre visible. Hors clip = non enregistré.
        private boolean touchClipActive = false;
        private float touchClipL = 0, touchClipT = 0, touchClipR = 0, touchClipB = 0;
        private void setTouchClip(float l, float t, float r, float b) {
            touchClipActive = true; touchClipL = l; touchClipT = t; touchClipR = r; touchClipB = b;
        }
        private void clearTouchClip() { touchClipActive = false; }
        private void registerBtn(float x, float y, float w, float h, String label, int color, Runnable action) {
            float l = ox() + x * u(), t = (y - buttonScrollOffset) * u();
            float r = l + w * u(), b = t + h * u();
            if (touchClipActive) {
                l = Math.max(l, touchClipL); t = Math.max(t, touchClipT);
                r = Math.min(r, touchClipR); b = Math.min(b, touchClipB);
                if (r - l < 4f || b - t < 4f) return; // entièrement/partiellement hors zone visible
            }
            buttons.add(new Btn(l, t, r - l, b - t, label, color, action));
        }
        private float buttonScrollOffset = 0;
        private final List<LeafGLView.Sprite> glSprites = new ArrayList<>();
        // 10.1 : une seule source visible par créature/œuf, en maillage
        // OpenGL triangulé clippé à sa carte/son panneau. Repli Canvas
        // complet seulement si GL indisponible (jamais les deux).
        private boolean glActiveThisFrame = false;
        private boolean suppressGL = false; // photo PNG : Canvas hors écran
        private boolean suppressGLFrame = false; // transition/tutoriel devant
        // Clip GL courant en unités de design ÉCRAN (scroll déjà appliqué).
        private float glClipL = -10000f, glClipT = 0f, glClipR = 10000f, glClipB = 10000f;
        private final float[] glClipStack = new float[4 * 24];
        private int glClipDepth = 0;
        // Rectangles écran (design) que le GL ne doit jamais recouvrir :
        // bandeaux, boutons et fiches dessinés par le Canvas sous l'overlay.
        private final List<float[]> glExcludes = new ArrayList<>();
        private boolean nextSilhouette = false;
        private boolean silhouetteNow29 = false; // filtre noir du prochain mesh
        private boolean glReady() {
            return !suppressGL && glEnabled() && glView != null && glView.isReady();
        }
        private void setGLClipScreen(float l, float t, float r, float b) {
            glClipL = l; glClipT = t; glClipR = r; glClipB = b; glClipDepth = 0;
        }
        /** Clip en coordonnées de contenu (avant scroll), intersecté au clip courant. */
        private void pushGLClip(float x, float y, float w, float h) {
            if (glClipDepth >= 24) return;
            int i = glClipDepth++ * 4;
            glClipStack[i] = glClipL; glClipStack[i + 1] = glClipT;
            glClipStack[i + 2] = glClipR; glClipStack[i + 3] = glClipB;
            float sy = y - buttonScrollOffset;
            glClipL = Math.max(glClipL, x); glClipT = Math.max(glClipT, sy);
            glClipR = Math.min(glClipR, x + w); glClipB = Math.min(glClipB, sy + h);
        }
        private void popGLClip() {
            if (glClipDepth <= 0) return;
            int i = --glClipDepth * 4;
            glClipL = glClipStack[i]; glClipT = glClipStack[i + 1];
            glClipR = glClipStack[i + 2]; glClipB = glClipStack[i + 3];
        }
        /** Zone de contenu (avant scroll) interdite au GL : bouton, fiche… */
        private void addGLExclude(float x, float y, float w, float h) {
            float sy = y - buttonScrollOffset;
            glExcludes.add(new float[]{x, sy, x + w, sy + h});
        }
        /** Clip final en pixels pour un sprite centré (cx,cy contenu). */
        private float[] glClipPx(float cx, float cy, float sizeUnits) {
            float scy = cy - buttonScrollOffset, half = sizeUnits / 2f;
            float l = glClipL, t = glClipT, r = glClipR, b = glClipB;
            for (float[] ex : glExcludes) {
                if (cx + half <= ex[0] || cx - half >= ex[2]
                        || scy + half <= ex[1] || scy - half >= ex[3]) continue;
                // Couper le clip du côté où se trouve le centre du sprite.
                float penL = (cx + half) - ex[0], penR = ex[2] - (cx - half);
                float penT = (scy + half) - ex[1], penB = ex[3] - (scy - half);
                float min = Math.min(Math.min(penL, penR), Math.min(penT, penB));
                if (min == penL) r = Math.min(r, ex[0]);
                else if (min == penR) l = Math.max(l, ex[2]);
                else if (min == penT) b = Math.min(b, ex[1]);
                else t = Math.max(t, ex[3]);
            }
            return new float[]{ox() + l * u(), t * u(), ox() + r * u(), b * u()};
        }
        private void registerGLCreature(float cx, float cy, float size, JSONObject species,
                                        int stage, JSONObject dragon, boolean flip) {
            if (species == null) species = new JSONObject();
            int seed = species.optInt("visual_seed", species.optInt("seed", 1));
            if (dragon != null) seed ^= dragon.optInt("id") * 131;
            boolean shiny = dragon != null && dragon.optBoolean("shiny");
            boolean giant = dragon != null && dragon.optInt("size_tier") > 0;
            float sizeUnits = Math.max(2.2f, size * 2.15f);
            float[] clip = glClipPx(cx, cy, sizeUnits);
            boolean silhouette = nextSilhouette;
            nextSilhouette = false;
            glSprites.add(new LeafGLView.Sprite(
                    ox() + cx * u(), (cy - buttonScrollOffset) * u(),
                    sizeUnits * u(), 0, seed,
                    species.optInt("element"), species.optInt("rarity"),
                    bodyPlanOf(species), Math.max(0, Math.min(4, stage)),
                    shiny, giant, silhouette).clip(clip[0], clip[1], clip[2], clip[3]).flip(flip));
        }
        private void registerGLEgg(float cx, float cy, float size, int element, int rarity, int seed) {
            float sizeUnits = Math.max(2f, size * 1.7f);
            float[] clip = glClipPx(cx, cy, sizeUnits);
            glSprites.add(new LeafGLView.Sprite(
                    ox() + cx * u(), (cy - buttonScrollOffset) * u(),
                    sizeUnits * u(), 1, seed,
                    element, rarity, 0, 0, false, false, nextSilhouette)
                    .clip(clip[0], clip[1], clip[2], clip[3]));
            nextSilhouette = false;
        }
        private void flushGL(boolean loading) {
            if (glView == null) return;
            try {
                if (!glEnabled() || suppressGLFrame) { glView.setScene(new ArrayList<>(), 0, 0, true); glView.setHatch(-1, null, null); return; }
                int mode = loading ? 4
                        : (screen == SCR_MENU || screen == SCR_KINGDOM || screen == SCR_ROUTE
                           || screen == SCR_ISLANDS || screen == SCR_THEMED || screen == SCR_EXPLORE
                           || screen == SCR_WORLD || screen == SCR_AGES) ? 1
                        : (screen == SCR_EGGS || screen == SCR_SHOP || screen == SCR_BREED) ? 3 : 2;
                // 10.1 : overlay GL transparent, créatures/œufs maillés
                // seulement, chacun clippé à sa carte/son panneau.
                glView.setScene(new ArrayList<>(glSprites), mode, glQuality(), calmMode());
                glView.setHatch(-1, null, null);
            } catch (Throwable ignored) { /* Canvas reste le repli */ }
        }

        GameView(Context c) { super(c); setBackgroundColor(Color.TRANSPARENT); }

        private float u() {
            // Paysage 7.0 : zone sûre, ratios téléphone/tablette, aucun bouton coupé.
            float safeW = Math.max(320f, getWidth() - Math.max(24f, getWidth() * 0.035f));
            float safeH = Math.max(220f, getHeight() - Math.max(14f, getHeight() * 0.025f));
            float ratio = getWidth() / Math.max(1f, getHeight());
            // 9.0 échelle paysage : hauteur de design 76-88 unités (avant 58-72).
            // Tout devient ~25-33 % plus petit, plus de lignes/cartes visibles,
            // texte et boutons plafonnés, aucune superposition.
            float designH = ratio > 2.15f ? 88f : ratio > 1.95f ? 84f
                    : ratio > 1.7f ? 80f : ratio < 1.55f ? 76f : 78f;
            return Math.min(safeW / 104f, safeH / designH);
        }
        private float ox() { return Math.max(0, (getWidth() - 100f * u()) / 2f); }
        private float viewH() { return getHeight() / u(); }
        private String fit(String value, float maxWidth, float size) {
            if (value == null) return "";
            // 36 même taille effective que le dessin (plafonds inclus).
            paint.setTextSize(Math.min(size, 7.5f) * u() * Math.min(textScale(), 1.15f));
            if (paint.measureText(value) <= maxWidth * u()) return value;
            String out = value;
            while (out.length() > 2 && paint.measureText(out + "…") > maxWidth * u())
                out = out.substring(0, out.length() - 1);
            return out + "…";
        }
        private void text(Canvas c, String s, float x, float y, float size, int color, boolean bold) {
            // 36 borné à la colonne de contenu (100u), plus à la largeur écran.
            textW(c, s, x, y, size, color, bold, Math.max(8f, 99f - x));
        }
        private void textW(Canvas c, String s, float x, float y, float size, int color,
                           boolean bold, float maxWidth) {
            paint.setColor(color);
            paint.setTextSize(Math.min(size, 6.2f) * u() * Math.min(textScale(), 1.15f));
            paint.setFakeBoldText(bold);
            paint.setTextAlign(Paint.Align.LEFT);
            c.drawText(fit(s, Math.max(4f, maxWidth), Math.min(size, 6.2f)), x * u(), y * u(), paint);
        }
        private void textCenter(Canvas c, String s, float cx, float y, float size, int color, boolean bold) {
            // 36 centré mais ajusté : jamais plus large que sa colonne implicite.
            float leftEdge = -ox() / u(), rightEdge = leftEdge + getWidth() / u();
            float maxW = (cx >= 0 && cx <= 100f)
                    ? Math.max(10f, Math.min(98f, 2f * Math.min(cx, 100f - cx) + 6f))
                    : Math.max(10f, Math.min(98f, 2f * Math.min(cx - leftEdge, rightEdge - cx)));
            textCenterFit(c, s, cx, y, size, color, bold, maxW);
        }
        /** Texte centré qui rétrécit pour tenir dans sa colonne, jamais de chevauchement. */
        private void textCenterFit(Canvas c, String s, float cx, float y, float size,
                                   int color, boolean bold, float maxWidth) {
            if (s == null) s = "";
            float sz = Math.min(size, 7.5f);
            paint.setFakeBoldText(bold);
            paint.setTextSize(sz * u() * Math.min(textScale(), 1.15f));
            float w = paint.measureText(s) / u();
            if (w > maxWidth && w > 0) sz = Math.max(1.85f, sz * maxWidth / w); // 36 plancher lisible, ellipse ensuite
            paint.setColor(color);
            paint.setTextSize(sz * u() * Math.min(textScale(), 1.15f));
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(fit(s, maxWidth, sz), cx * u(), y * u(), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        private String compactNum(long v) {
            if (v < 10000) return String.valueOf(v);
            if (v < 1000000) return (v / 1000) + "k" + ((v % 1000) / 100);
            return (v / 1000000) + "M" + ((v % 1000000) / 100000);
        }
        /** Fond de carte élémentaire : dégradé, halo, rayons et points déterministes. */
        private Path angularPath(float x, float y, float w, float h, float cut) {
            float c = Math.min(cut, Math.min(w,h)*0.28f);
            Path q = new Path();
            q.moveTo((x+c)*u(), y*u()); q.lineTo((x+w)*u(), y*u());
            q.lineTo((x+w)*u(), (y+h-c)*u()); q.lineTo((x+w-c)*u(), (y+h)*u());
            q.lineTo(x*u(), (y+h)*u()); q.lineTo(x*u(), (y+c)*u()); q.close();
            return q;
        }
        private void elementalBackdrop(Canvas c, float x, float y, float w, float h,
                                       int element, int seed) {
            // 41 décor IA simple, aucun rayon/cercle géométrique.
            drawAnime41Cover(c, element % 3 == 0 ? "summon" : "village", x, y, w, h);
        }
        private void card(Canvas c, float x, float y, float w, float h, int color) {
            // 24.0 cadre gacha japonais anguleux : encre noire, or, cyan, aucun arrondi générique.
            Path shadow = angularPath(x+0.35f,y+0.55f,w,h,1.15f);
            paint.setShader(null); paint.setColor(0xAA000000); c.drawPath(shadow,paint);
            Path q = angularPath(x,y,w,h,1.15f);
            int alpha = Color.alpha(color);
            int dark = shiftHue(color,0,1.12f,0.42f), mid = shiftHue(color,0,1.08f,0.72f);
            if (alpha < 250) { dark=(dark&0x00FFFFFF)|(alpha<<24); mid=(mid&0x00FFFFFF)|(alpha<<24); }
            paint.setShader(new LinearGradient(x*u(),y*u(),(x+w)*u(),(y+h)*u(),
                    new int[]{0xFF05030D,dark,mid,0xFF160A2E},new float[]{0f,0.38f,0.72f,1f},Shader.TileMode.CLAMP));
            c.drawPath(q,paint); paint.setShader(null);
            // Bandeau diagonal dur, pas de gloss pastel.
            c.save(); c.clipPath(q); paint.setColor(0x2AFFD54F);
            Path band=new Path(); band.moveTo(x*u(),(y+h*0.18f)*u()); band.lineTo((x+w*0.58f)*u(),y*u());
            band.lineTo((x+w*0.78f)*u(),y*u()); band.lineTo(x*u(),(y+h*0.42f)*u()); band.close(); c.drawPath(band,paint);
            paint.setColor(0x3322D3EE); c.drawRect(x*u(),(y+h-0.65f)*u(),(x+w)*u(),(y+h)*u(),paint); c.restore();
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(2f,0.34f*u()));
            paint.setColor(0xFF05030D); c.drawPath(q,paint);
            paint.setStrokeWidth(Math.max(1f,0.14f*u())); paint.setColor(0xFFFFD54F);
            c.drawPath(angularPath(x+0.24f,y+0.24f,w-0.48f,h-0.48f,0.95f),paint);
            paint.setColor(0xAA22D3EE); paint.setStrokeWidth(Math.max(1f,0.08f*u()));
            c.drawPath(angularPath(x+0.48f,y+0.48f,w-0.96f,h-0.96f,0.75f),paint);
            paint.setStyle(Paint.Style.FILL); paint.setColor(0xFFFFD54F);
            for(float[] cn:new float[][]{{x+0.55f,y+0.55f},{x+w-0.55f,y+0.55f},{x+0.55f,y+h-0.55f},{x+w-0.55f,y+h-0.55f}}){
                Path d=new Path(); float r=0.48f;
                d.moveTo(cn[0]*u(),(cn[1]-r)*u()); d.lineTo((cn[0]+r)*u(),cn[1]*u());
                d.lineTo(cn[0]*u(),(cn[1]+r)*u()); d.lineTo((cn[0]-r)*u(),cn[1]*u()); d.close(); c.drawPath(d,paint);
            }
        }
        private void button(Canvas c, float x, float y, float w, float h, String label, int color, Runnable action) {
            // 50 thème d'interface : teinte des boutons selon le choix.
            String theme50ui = setting50("ui_theme", "nuit");
            if ("jour".equals(theme50ui)) color = shiftHue(color, 18f, 0.85f, 1.25f);
            else if ("foret".equals(theme50ui)) color = shiftHue(color, 55f, 1.0f, 1.0f);
            else if ("violet".equals(theme50ui)) color = shiftHue(color, -35f, 1.1f, 1.05f);
            else if ("ocean".equals(theme50ui)) color = shiftHue(color, 35f, 1.05f, 1.1f);
            card(c, x, y, w, h, color);
            paint.setColor(0x66000000);
            c.drawRect(x*u(),(y+h-0.8f)*u(),(x+w)*u(),(y+h)*u(),paint);
            String bs50 = setting50("button_size", "1");
            float size = Math.min(3.7f, h * 0.42f)
                    * ("0".equals(bs50) ? 0.85f : "2".equals(bs50) ? 1.18f : 1f);
            // 36 texte ajusté à la largeur réelle du bouton, plancher + ellipse.
            textCenterFit(c, label, x + w / 2f, y + h / 2f + size * 0.36f + 0.12f,
                    size, 0x88000000, true, w - 1.5f);
            textCenterFit(c, label, x + w / 2f, y + h / 2f + size * 0.36f,
                    size, Color.WHITE, true, w - 1.5f);
            registerBtn(x, y, w, h, label, color, action);
        }
        /** Zone tactile invisible (cartes dessinées à la main). */
        private void touch(float x, float y, float w, float h, Runnable action) {
            registerBtn(x, y, w, h, "", 0, action);
        }
        private void bar(Canvas c, float x, float y, float w, float h, float ratio, int color) {
            card(c, x, y, w, h, 0x66000000);
            if (ratio > 0) card(c, x, y, Math.max(2, w * Math.min(1, ratio)), h, color);
        }

        private int shiftHue(int color, float degrees, float satMul, float valMul) {
            float[] hsv = new float[3];
            Color.colorToHSV(color, hsv);
            hsv[0] = (hsv[0] + degrees % 360 + 360) % 360;
            hsv[1] = Math.max(0f, Math.min(1f, hsv[1] * satMul));
            hsv[2] = Math.max(0.05f, Math.min(1f, hsv[2] * valMul));
            return Color.HSVToColor(Color.alpha(color), hsv);
        }
        private int paletteColor(int idx, int fallback) {
            int[] pal = {0xFFEF5350, 0xFF42A5F5, 0xFF22C55E, 0xFFFFCA28, 0xFFAB47BC,
                    0xFF26A69A, 0xFFFF7043, 0xFFEC407A, 0xFF5C6BC0, 0xFF8D6E63,
                    0xFFECEFF1, 0xFF263238};
            if (idx <= 0) return fallback;
            return pal[(idx - 1) % pal.length];
        }


        // ===== 20.0 artworks IA originaux style gacha anime fantasy =====
        private final Map<String, Bitmap> artCache =
                new java.util.LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
                    @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
                        return size() > 24; } }; // 36 cache borné
        private Bitmap decodeSampledAsset(String path, int maxDim) {
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream in = getContext().getAssets().open(path)) {
                    BitmapFactory.decodeStream(in, null, bounds);
                }
                if (bounds.outWidth <= 0) return null;
                int sample = 1;
                while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2;
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                try (InputStream in = getContext().getAssets().open(path)) {
                    return BitmapFactory.decodeStream(in, null, opts);
                }
            } catch (Throwable ignored) { return null; }
        }
        private Bitmap artBitmap(String name) {
            Bitmap bmp = artCache.get(name);
            if (bmp != null) return bmp;
            // 34.0 : fonds peints IA anime originaux en priorité.
            if ("kingdom".equals(name)) {
                bmp = decodeSampledAsset("anime39/kingdom_empty.webp", 1280);
                if (bmp != null) { artCache.put(name, bmp); return bmp; }
            }
            String bg34 = "battle".equals(name) ? "battle" : null;
            if (bg34 != null) {
                titans35.setContext(getContext());
                bmp = titans35.bg(bg34); // 35.0 fonds IA cosmique/citadelle
                if (bmp == null) {
                    anime34.setContext(getContext());
                    bmp = anime34.background(bg34);
                }
                if (bmp != null) { artCache.put(name, bmp); return bmp; }
            }
            for (String ext : new String[]{".jpg", ".webp", ".png"}) {
                bmp = decodeSampledAsset("art/" + name + ext, 1280); // 36 fonds ~1280
                if (bmp != null) break;
            }
            if (bmp != null) artCache.put(name, bmp);
            return bmp;
        }
        // 34.0 sprite IA anime détouré centré (pets/bâtiments/icônes).
        private void drawAnime34(Canvas c, String group, int idx, float cx, float cy, float size) {
            anime34.setContext(getContext());
            Bitmap b = anime34.bitmap(group, idx);
            if (b == null) return;
            float sc = Math.min(size / Math.max(1, b.getWidth()), size / Math.max(1, b.getHeight()));
            float dw = b.getWidth() * sc, dh = b.getHeight() * sc;
            paint.setShader(null); paint.setAlpha(255);
            c.drawBitmap(b, null, new RectF((cx - dw/2) * u(), (cy - dh/2) * u(),
                    (cx + dw/2) * u(), (cy + dh/2) * u()), paint);
        }
        // ===== 21.0 moteur d'animation gacha temps réel =====
        // Artworks IA originaux déformés par mesh 2D (squelette procédural par zones :
        // ailes haut-côtés, tête haut-centre, crinière bandes, queue bas, respiration centre),
        // couches parallaxe, aura/particles élémentaires, orbites/engrenages/chaînes/planètes,
        // balayage holographique. Templates par élément/plan/stade -> 2000x10.
        private final Map<Integer, Bitmap> artCellCache =
                new java.util.LinkedHashMap<Integer, Bitmap>(64, 0.75f, true) {
                    @Override protected boolean removeEldestEntry(Map.Entry<Integer, Bitmap> e) {
                        return size() > 96; } }; // 36 cache borné
        private Bitmap artCellBitmap(int index) { return artCellBitmap(index, 9); }
        // 39 identité unique : même visual_index partout ; le stade choisit
        // seulement le palier d'art IA (simple -> détaillé -> titan superbe).
        private Bitmap artCellBitmap(int index, int stage) {
            int idx = Math.floorMod(index, 64);
            int tier = stage <= 2 ? 0 : stage <= 5 ? 1 : 2;
            int key = tier * 10000 + idx;
            Bitmap b = artCellCache.get(key);
            if (b != null) return b;
            if (tier == 2) {
                titans35.setContext(getContext()); b = titans35.pet(idx);
            } else if (tier == 1) {
                anime34.setContext(getContext()); b = anime34.bitmap("pets", idx % 16);
            } else {
                b = decodeSampledAsset(String.format("anime45/baby%02d.webp", idx % 16), 512); // 45 bébés originaux, moins Pokémon
                if (b == null) b = decodeSampledAsset(String.format("anime41/baby%02d.webp", idx % 16), 512);
            }
            if (b == null) { titans35.setContext(getContext()); b = titans35.pet(idx); }
            if (b != null) artCellCache.put(key, b);
            return b;
        }
        private Bitmap anime41Bitmap(String name) {
            String path = "anime41/" + name + ".webp"; Bitmap b = artCache.get(path);
            if (b == null) { b = decodeSampledAsset(path, 1280); if (b != null) artCache.put(path, b); }
            return b;
        }
        /** 49 atlas turnaround IA 8 vues d'un pet (visual_index + stade),
         *  cache borné partagé avec les artworks. */
        private Bitmap turn49Bitmap(int visual, int stage) {
            String path = Turn49.path(visual, stage);
            Bitmap b = artCache.get(path);
            if (b == null) {
                b = decodeSampledAsset(path, 2048);
                if (b != null) artCache.put(path, b);
            }
            return b;
        }
        /** 49 dessine une vue IA du pet, pieds sur groundY, ratio natif. */
        private boolean drawTurn49(Canvas c, int visual, int stage, int view,
                                   float cx, float groundY, float height,
                                   boolean shiny) {
            Bitmap b = turn49Bitmap(visual, stage);
            if (b == null) return false;
            int cellW = b.getWidth() / 8;
            int v = Math.max(0, Math.min(7, view));
            float w = height * (Turn49.CELL_W / (float) Turn49.CELL_H);
            float top = groundY - height * (Turn49.FEET_Y / (float) Turn49.CELL_H);
            paint.setShader(null); paint.setAlpha(255);
            if (shiny) paint.setColorFilter(new android.graphics.PorterDuffColorFilter(
                    0xFFFFD54F, android.graphics.PorterDuff.Mode.MULTIPLY));
            c.drawBitmap(b, new android.graphics.Rect(v * cellW, 0, (v + 1) * cellW, b.getHeight()),
                    new RectF((cx - w / 2) * u(), top * u(),
                            (cx + w / 2) * u(), (top + height) * u()), paint);
            paint.setColorFilter(null);
            return true;
        }
        private void drawAnime41Cover(Canvas c, String name, float x, float y, float w, float h) {
            Bitmap b = anime41Bitmap(name); if (b == null) { drawAnime40Cover(c, "menu", x, y, w, h); return; }
            float scale = Math.max(w / b.getWidth(), h / b.getHeight());
            float dw = b.getWidth() * scale, dh = b.getHeight() * scale;
            float drift = calmMode() ? 0 : (float)Math.sin(System.currentTimeMillis()/6000.0) * Math.min(1f, w*0.01f);
            c.save(); c.clipRect(x*u(), y*u(), (x+w)*u(), (y+h)*u()); paint.setShader(null); paint.setAlpha(255);
            c.drawBitmap(b, null, new RectF((x+(w-dw)/2+drift)*u(), (y+(h-dh)/2)*u(), (x+(w+dw)/2+drift)*u(), (y+(h+dh)/2)*u()), paint);
            c.restore();
        }
        private Bitmap anime39Bitmap(String prefix, int idx) {
            String name = "anime39/" + prefix + String.format("%02d", Math.floorMod(idx, 16)) + ".webp";
            Bitmap b = artCache.get(name);
            if (b == null) { b = decodeSampledAsset(name, 512); if (b != null) artCache.put(name, b); }
            return b;
        }
        // Décor animé IA : effets détourés qui flottent/pulsent, aucun dessin géométrique.
        private void drawAnimatedDecor39(Canvas c, float left, float top, float w, float h) {
            if (calmMode() || "0".equals(setting50("effects", "2"))) return; // 50 effets
            double t = System.currentTimeMillis() / 1000.0;
            int[] fx = {4, 12, 13, 15, 3, 10};
            for (int i = 0; i < fx.length; i++) {
                Bitmap b = anime39Bitmap("effect", fx[i]); if (b == null) continue;
                float x = left + w * (0.08f + i * 0.17f) + (float)Math.sin(t * 0.7 + i * 1.7) * 1.2f;
                float y = top + h * (0.16f + (i % 3) * 0.24f) + (float)Math.cos(t * 0.9 + i) * 1.0f;
                float size = 5.5f + (i % 3) * 1.6f;
                paint.setAlpha(150); paint.setShader(null);
                drawContain43(c, b, x, y, size, size); // 43 contain : jamais étiré
            }
            paint.setAlpha(255);
        }
        // ===== 40 interactions visibles + décors/effets IA originaux anime40 =====
        private Bitmap anime40Bitmap(String name) {
            String path = "anime40/" + name + ".webp";
            Bitmap b = artCache.get(path);
            if (b == null) { b = decodeSampledAsset(path, 1280); if (b != null) artCache.put(path, b); }
            return b;
        }
        private void drawAnime40Cover(Canvas c, String name, float x, float y, float w, float h) {
            Bitmap b = anime40Bitmap(name); if (b == null) { drawArtCover(c, "kingdom", x, y, w, h); return; }
            float scale = Math.max(w / b.getWidth(), h / b.getHeight());
            float dw = b.getWidth() * scale, dh = b.getHeight() * scale;
            float drift = calmMode() ? 0 : (float)Math.sin(System.currentTimeMillis()/5200.0) * Math.min(1.2f, w*0.012f);
            c.save(); c.clipRect(x*u(), y*u(), (x+w)*u(), (y+h)*u());
            paint.setShader(null); paint.setAlpha(255);
            c.drawBitmap(b, null, new RectF((x+(w-dw)/2+drift)*u(), (y+(h-dh)/2)*u(),
                    (x+(w+dw)/2+drift)*u(), (y+(h+dh)/2)*u()), paint);
            c.restore();
        }
        /** 43 : dessin "contain" — ratio natif préservé, centré, jamais étiré. */
        private void drawContain43(Canvas c, Bitmap b, float cx, float cy, float boxW, float boxH) {
            if (b == null) return;
            float sc = Math.min(boxW / Math.max(1, b.getWidth()), boxH / Math.max(1, b.getHeight()));
            float dw = b.getWidth() * sc, dh = b.getHeight() * sc;
            c.drawBitmap(b, null, new RectF((cx - dw/2) * u(), (cy - dh/2) * u(),
                    (cx + dw/2) * u(), (cy + dh/2) * u()), paint);
        }
        private Bitmap anime43Bitmap(String name) {
            String path = "anime43/" + name + ".webp"; Bitmap b = artCache.get(path);
            if (b == null) { b = decodeSampledAsset(path, 1280); if (b != null) artCache.put(path, b); }
            return b;
        }
        private void drawAnime43Cover(Canvas c, String name, float x, float y, float w, float h) {
            Bitmap b = anime43Bitmap(name);
            if (b == null) { drawAnime41Cover(c, "village", x, y, w, h); return; }
            float scale = Math.max(w / b.getWidth(), h / b.getHeight());
            float dw = b.getWidth() * scale, dh = b.getHeight() * scale;
            c.save(); c.clipRect(x*u(), y*u(), (x+w)*u(), (y+h)*u());
            paint.setShader(null); paint.setAlpha(255);
            c.drawBitmap(b, null, new RectF((x+(w-dw)/2)*u(), (y+(h-dh)/2)*u(),
                    (x+(w+dw)/2)*u(), (y+(h+dh)/2)*u()), paint);
            c.restore();
        }
        private void drawFx40(Canvas c, int idx, float cx, float cy, float size, int alpha) {
            Bitmap b = anime40Bitmap(String.format("fx%02d", Math.floorMod(idx,16))); if (b == null) return;
            paint.setShader(null); paint.setAlpha(Math.max(0, Math.min(255, alpha)));
            drawContain43(c, b, cx, cy, size, size); // 43 contain : jamais étiré
            paint.setAlpha(255);
        }
        private void drawAnimatedDecor40(Canvas c, float left, float top, float w, float h) {
            if (calmMode()) return;
            double t = System.currentTimeMillis()/1000.0;
            int[] fx = {0,1,5,12,14,15};
            for (int i=0;i<fx.length;i++) {
                float x = left + w*(0.07f+i*0.17f) + (float)Math.sin(t*0.65+i*1.9)*1.4f;
                float y = top + h*(0.14f+(i%3)*0.25f) + (float)Math.cos(t*0.8+i)*1.1f;
                drawFx40(c, fx[i], x, y, 4.6f+(i%3)*1.3f, 135);
            }
        }
        private void interact40(JSONObject d, String kind) {
            if (d == null) return;
            menuPet40Id = d.optInt("id"); menuReact40 = kind; menuReact40Start = System.currentTimeMillis();
            vibrate("jouer".equals(kind) ? 45 : 25);
            if ("nourrir".equals(kind)) command("feed_batch", extra("dragon_id", menuPet40Id, "count", 1), true);
            else command("pet_interact40", extra("dragon_id", menuPet40Id, "kind", kind), true);
            invalidate();
        }
        void startDuel40(JSONObject d) {
            if (d == null) return;
            menuPet40Id = d.optInt("id");
            JSONArray team = new JSONArray(); team.put(menuPet40Id);
            command("battle_start", extra("mode", "duel40", "level", 0, "team", team), true);
            goScreen(SCR_BATTLE, "Duel 1 VS 1", "Ton pet énorme contre un rival simulé hors ligne…", "⚔️");
        }
        private int animQuality() { return calmMode() ? 0 : glQuality() == 0 ? 1 : glQuality() == 1 ? 2 : 3; }
        private float smooth(float a, float b, float x) {
            float t = Math.max(0f, Math.min(1f, (x-a)/(b-a))); return t*t*(3f-2f*t);
        }
        private void drawGear(Canvas c, float cx, float cy, float r, float angle, int color) {
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f, r*0.16f*u()));
            paint.setColor(color);
            c.drawCircle(cx*u(), cy*u(), r*u(), paint);
            for (int i=0;i<8;i++) {
                double a = angle + i*Math.PI/4;
                c.drawLine((cx+(float)Math.cos(a)*r*0.95f)*u(), (cy+(float)Math.sin(a)*r*0.95f)*u(),
                        (cx+(float)Math.cos(a)*r*1.28f)*u(), (cy+(float)Math.sin(a)*r*1.28f)*u(), paint);
            }
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(cx*u(), cy*u(), r*0.28f*u(), paint);
        }
        private void drawPetFx(Canvas c, float cx, float cy, float size, int seed, int element,
                               int stage, double t, boolean front) {
            // 28.0 clarté anime : aucun effet permanent autour des pets
            // (ni aura, ni particules, ni orbites, ni engrenages, ni chaînes).
            // Seul le corps détouré est animé par le mesh.
            if (true) return;
            int q = animQuality(); if (q == 0) return;
            int col = elementColor(Math.max(0, Math.min(9, element)));
            int col2 = elementColor2(Math.max(0, Math.min(9, element)));
            float amp = 0.55f + Math.min(9, Math.max(0, stage)) * 0.09f;
            if (!front) {
                // Aura respirante + anneau orbital incliné + engrenages/planètes selon stade
                float pulse = 1f + (float)Math.sin(t*2.2+seed)*0.06f;
                paint.setShader(new android.graphics.RadialGradient(cx*u(), cy*u(), size*1.25f*u()*pulse,
                        new int[]{(col & 0x00FFFFFF)|0x66000000, (col2 & 0x00FFFFFF)|0x22000000, 0x00000000},
                        new float[]{0f,0.62f,1f}, Shader.TileMode.CLAMP));
                c.drawOval(new RectF((cx-size*1.25f)*u(),(cy-size*1.05f)*u(),(cx+size*1.25f)*u(),(cy+size*1.05f)*u()), paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f,size*0.045f*u()));
                paint.setColor((col & 0x00FFFFFF)|0xAA000000);
                c.save(); c.translate(cx*u(),cy*u()); c.rotate(-14f+(float)Math.sin(t*0.7+seed)*4f);
                c.drawOval(new RectF(-size*1.08f*u(),-size*0.34f*u(),size*1.08f*u(),size*0.34f*u()), paint);
                c.restore(); paint.setStyle(Paint.Style.FILL);
                if (stage >= 3 || element == 8) { // métal / formes avancées : engrenages dorés
                    drawGear(c, cx-size*0.92f, cy-size*0.72f, size*0.20f, (float)(t*0.9+seed), 0xCCF2C14E);
                    drawGear(c, cx+size*0.95f, cy+size*0.62f, size*0.15f, (float)(-t*1.2+seed), 0x99FFE58A);
                }
                if (stage >= 5 || element == 9) { // esprit/cosmos : planètes + chaîne orbitale
                    for (int i=0;i<3;i++) {
                        double a=t*(0.55+i*0.17)+seed+i*2.1;
                        float px=cx+(float)Math.cos(a)*size*1.12f, py=cy+(float)Math.sin(a)*size*0.42f-size*0.25f;
                        paint.setColor(i==0?0xFFFFCC80:i==1?0xFFCE93D8:0xFF80DEEA);
                        c.drawCircle(px*u(),py*u(),size*(0.10f+i*0.025f)*u(),paint);
                        paint.setColor(0xAAFFFFFF);
                        c.drawCircle((px-size*0.03f)*u(),(py-size*0.03f)*u(),size*0.03f*u(),paint);
                    }
                    paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f,size*0.035f*u()));
                    paint.setColor(0x88FFFFFF);
                    for (int i=0;i<14;i++) {
                        double a=t*0.45+seed+i*Math.PI/7;
                        float px=cx+(float)Math.cos(a)*size*1.18f, py=cy+(float)Math.sin(a)*size*0.78f;
                        c.drawCircle(px*u(),py*u(),size*0.055f*u(),paint);
                    }
                    paint.setStyle(Paint.Style.FILL);
                }
                return;
            }
            // Particules élémentaires devant (bornées par qualité)
            int n = q == 1 ? 5 : q == 2 ? 9 : 14;
            for (int i=0;i<n;i++) {
                double ph = t*(0.7+((seed+i)%5)*0.13) + i*2.399 + seed;
                float fx = cx + (float)Math.sin(ph*1.7+i)*size*0.92f;
                float rise = (float)((ph*0.23 + i*0.37) % 1.0);
                float fy = cy + size*0.95f - rise*size*1.9f;
                float r = size*(0.035f+((i*7)%4)*0.014f)*amp;
                paint.setColor(i%3==0 ? col2 : col);
                paint.setAlpha((int)(90+140*Math.sin(rise*Math.PI)));
                if (element == 0) { // flammes
                    Path f=new Path(); f.moveTo((fx-r)*u(),fy*u());
                    f.quadTo(fx*u(),(fy-r*3.2f)*u(),(fx+r)*u(),fy*u()); f.close(); c.drawPath(f,paint);
                } else if (element == 4) { // éclairs
                    if (((int)(t*3)+i)%3==0) {
                        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f,r*0.55f*u()));
                        Path z=new Path(); z.moveTo(fx*u(),(fy-r*2.6f)*u()); z.lineTo((fx-r)*u(),fy*u());
                        z.lineTo((fx+r*0.4f)*u(),fy*u()); z.lineTo((fx-r*0.5f)*u(),(fy+r*2.4f)*u());
                        c.drawPath(z,paint); paint.setStyle(Paint.Style.FILL);
                    }
                } else if (element == 1 || element == 5) { // bulles / cristaux
                    paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f,r*0.35f*u()));
                    c.drawCircle(fx*u(),fy*u(),r*u(),paint); paint.setStyle(Paint.Style.FILL);
                } else if (element == 2) { // feuilles
                    c.save(); c.translate(fx*u(),fy*u()); c.rotate((float)Math.toDegrees(ph));
                    c.drawOval(new RectF(-r*u(),-r*0.45f*u(),r*u(),r*0.45f*u()),paint); c.restore();
                } else {
                    c.drawCircle(fx*u(),fy*u(),r*u(),paint);
                    paint.setColor(0xFFFFFFFF); paint.setAlpha(170);
                    c.drawCircle((fx-r*0.3f)*u(),(fy-r*0.3f)*u(),r*0.32f*u(),paint);
                }
            }
            paint.setAlpha(255);
        }
        private void drawAnimatedBitmapMesh(Canvas c, Bitmap bmp, RectF dst, int seed, int element,
                                            int stage, boolean flip, int pose, float intensity) {
            int q = animQuality();
            double t = calmMode() ? seed : System.currentTimeMillis()/1000.0;
            float cx=(dst.left+dst.right)/2f/u(), cy=(dst.top+dst.bottom)/2f/u();
            float size=Math.max(dst.width(),dst.height())/u()/2f;
            // Ombre de contact qui respire à l'inverse du flottement
            float bob = calmMode()?0:(float)Math.sin(t*2.0+seed*1.7)*size*0.055f*intensity;
            paint.setShader(null); paint.setColor(0x66000000);
            float sh = 1f - bob/(size+0.001f)*0.55f;
            c.drawOval(new RectF((cx-size*0.78f*sh)*u(),(cy+size*0.88f)*u(),(cx+size*0.78f*sh)*u(),(cy+size*1.02f)*u()),paint);
            drawPetFx(c,cx,cy,size,seed,element,stage,t,false);
            int mesh = q==0?1:q==1?6:q==2?9:12;
            float[] verts = new float[(mesh+1)*(mesh+1)*2];
            float lean = calmMode()?0:(float)Math.sin(t*1.35+seed)*size*0.035f;
            float lunge = 0, shake = 0, squash = 0;
            if (!calmMode()) {
                if (pose==3||pose==7) lunge=(float)Math.max(0,Math.sin(t*3.4+seed))*size*0.16f*(flip?-1:1);
                if (pose==5) shake=(float)Math.sin(t*26+seed)*size*0.045f;
                if (pose==6) squash=(float)Math.abs(Math.sin(t*4.2+seed))*size*0.07f;
            }
            for (int gy=0;gy<=mesh;gy++) for (int gx=0;gx<=mesh;gx++) {
                float fx=gx/(float)mesh, fy=gy/(float)mesh;
                float nx=fx*2-1, ny=fy*2-1;
                float x=dst.left+fx*dst.width(), y=dst.top+fy*dst.height();
                if (q>0) {
                    float breathe=(float)Math.sin(t*2.3+seed)*0.018f*intensity;
                    x += nx*dst.width()*breathe; y += ny*dst.height()*breathe*0.55f;
                    float wing=smooth(0.30f,0.98f,Math.abs(nx))*smooth(0.15f,-0.95f,ny);
                    y += (float)Math.sin(t*5.2+seed+(nx>0?0:0.55))*dst.height()*0.045f*wing*intensity;
                    x += Math.signum(nx)*(float)Math.sin(t*5.2+seed)*dst.width()*0.018f*wing;
                    float head=smooth(0.15f,-0.9f,ny)*smooth(0.95f,0.05f,Math.abs(nx));
                    x += (float)Math.sin(t*1.8+seed*2.1)*dst.width()*0.022f*head;
                    y += (float)Math.sin(t*2.6+seed)*dst.height()*0.016f*head;
                    float tail=smooth(0.25f,1f,ny)*smooth(0.25f,1f,Math.abs(nx));
                    x += (float)Math.sin(t*3.1+seed+ny*4.2)*dst.width()*0.035f*tail*intensity;
                    float mane=(float)Math.sin(ny*7.5-t*4.4+seed)*dst.width()*0.010f*smooth(0.2f,0.9f,Math.abs(nx));
                    x += mane;
                    y += (bob - squash*(1-Math.abs(ny)))*u();
                    x += (lean*(1-fy) + lunge*(0.35f+0.65f*(1-fy)) + shake)*u();
                }
                int vi=(gy*(mesh+1)+gx)*2; verts[vi]=x; verts[vi+1]=y;
            }
            c.save();
            // 24.0 pet détouré libre, sans carte carrée arrondie autour.
            Path clip=new Path(); clip.addRect(dst,Path.Direction.CW); c.clipPath(clip);
            if (flip) c.scale(-1,1,cx*u(),cy*u());
            paint.setShader(null); paint.setAlpha(255);
            if (silhouetteNow29) {
                // Silhouette mystère : forme noire détourée, aucune couleur révélée.
                float[] black = new float[20]; black[18] = 1f;
                paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(
                        new android.graphics.ColorMatrix(black)));
            }
            c.drawBitmapMesh(bmp,mesh,mesh,verts,0,null,0,paint);
            if (silhouetteNow29) paint.setColorFilter(null);
            c.restore();
            drawPetFx(c,cx,cy+bob,size,seed,element,stage,t,true);
            // Aucun cadre autour du pet détouré : aura, engrenages et silhouette dominent.
            paint.setStyle(Paint.Style.FILL); paint.setAlpha(255);
        }
        private void drawArtCover(Canvas c, String name, float x, float y, float w, float h) {
            Bitmap bmp = artBitmap(name);
            RectF dst = new RectF(x*u(), y*u(), (x+w)*u(), (y+h)*u());
            if (bmp == null) { card(c, x, y, w, h, 0xFF0A0618); return; }
            // 28.0 fond lisible et calme : image peinte fixe, aucun effet par-dessus.
            float scale=Math.max(dst.width()/bmp.getWidth(),dst.height()/bmp.getHeight());
            float dw=bmp.getWidth()*scale, dh=bmp.getHeight()*scale;
            c.save(); c.clipRect(dst);
            c.drawBitmap(bmp,null,new RectF(dst.centerX()-dw/2,dst.centerY()-dh/2,
                    dst.centerX()+dw/2,dst.centerY()+dh/2),paint);
            c.restore();
        }
        private void drawArtCell(Canvas c, int index, float cx, float cy, float size, boolean flip) {
            drawArtCellAnim(c,index,cx,cy,size,flip,0,2,0,1f);
        }
        private void drawArtCellAnim(Canvas c, int index, float cx, float cy, float size, boolean flip,
                                     int element, int stage, int pose, float intensity) {
            Bitmap cell = artCellBitmap(index, stage);
            // 43 contain : la boîte reste carrée, l'image garde son ratio natif.
            float w = size*1.72f, h = size*1.72f;
            if (cell != null) {
                float sc43 = Math.min(w / Math.max(1, cell.getWidth()),
                        h / Math.max(1, cell.getHeight()));
                w = cell.getWidth() * sc43; h = cell.getHeight() * sc43;
            }
            RectF dst = new RectF((cx-w/2)*u(), (cy-h/2)*u(), (cx+w/2)*u(), (cy+h/2)*u());
            if (cell == null) {
                card(c, cx-w/2, cy-h/2, w, h, 0xFF17082E);
                textCenter(c, "✨", cx, cy+1.2f, 4.5f, 0xFFFFE58A, true);
                return;
            }
            silhouetteNow29 = nextSilhouette; nextSilhouette = false;
            drawAnimatedBitmapMesh(c,cell,dst,Math.abs(index)*17+3,element,stage,flip,pose,intensity);
            silhouetteNow29 = false;
        }
        private void drawArtCellAnim24(Canvas c, int index, float cx, float cy, float size, boolean flip,
                                     int element, int stage, int pose, float intensity,
                                     int seed, int plan, float aspect) {
            Bitmap cell = artCellBitmap(index, stage);
            // 43 : aspect = forme de la boîte seulement ; image en contain dedans.
            float boxW = size * 1.72f * aspect, boxH = size * 1.72f / Math.max(0.72f, aspect);
            float w = boxW, h = boxH;
            if (cell != null) {
                float sc43 = Math.min(boxW / Math.max(1, cell.getWidth()),
                        boxH / Math.max(1, cell.getHeight()));
                w = cell.getWidth() * sc43; h = cell.getHeight() * sc43;
            }
            RectF dst = new RectF((cx-w/2)*u(), (cy-h/2)*u(), (cx+w/2)*u(), (cy+h/2)*u());
            if (cell == null) { card(c,cx-w/2,cy-h/2,w,h,0xFF17082E); return; }
            // Palette de lignée : teinte stable par graine, saturation croissante par stade.
            float hue = ((seed % 9) - 4) * 7f + stage * 2.5f;
            float sat = 0.92f + stage * 0.035f;
            paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(
                    hueSatMatrix(hue, sat, 0.94f + stage * 0.018f)));
            silhouetteNow29 = nextSilhouette; nextSilhouette = false;
            drawAnimatedBitmapMesh(c,cell,dst,seed,element,stage,flip,pose,intensity);
            silhouetteNow29 = false;
            paint.setColorFilter(null);
            // 28.0 : aucun accessoire géométrique ajouté autour du pet détouré.
        }
        private float[] hueSatMatrix(float hueDeg, float sat, float bright) {
            double a = Math.toRadians(hueDeg), cos = Math.cos(a), sin = Math.sin(a);
            float[] m = new float[20];
            m[0]=(float)(0.213+cos*0.787-sin*0.213); m[1]=(float)(0.715-cos*0.715-sin*0.715); m[2]=(float)(0.072-cos*0.072+sin*0.928);
            m[5]=(float)(0.213-cos*0.213+sin*0.143); m[6]=(float)(0.715+cos*0.285+sin*0.140); m[7]=(float)(0.072-cos*0.072-sin*0.283);
            m[10]=(float)(0.213-cos*0.213-sin*0.787); m[11]=(float)(0.715-cos*0.715+sin*0.715); m[12]=(float)(0.072+cos*0.928+sin*0.072);
            for (int r=0;r<3;r++) for (int col=0;col<3;col++) {
                float v=m[r*5+col]; float gray=(r==0?0.213f:r==1?0.715f:0.072f);
                m[r*5+col]=(gray+(v-gray)*sat)*bright;
            }
            m[18]=1f; return m;
        }
        private void drawDragon(Canvas c, float cx, float cy, float size, JSONObject species,
                                int stage, boolean flip) {
            drawDragonEx(c, cx, cy, size, species, stage, flip, null);
        }

        private int poseOverride = -1;
        private int applyMaterial(int color, int material) {
            switch (material) {
                case 1: return shiftHue(color, 25, 0.55f, 1.28f); // cristal
                case 2: return shiftHue(color, 0, 0.35f, 1.18f);  // métal
                case 3: return shiftHue(color, -8, 1.2f, 0.78f);  // lave
                case 4: return shiftHue(color, 12, 0.4f, 1.32f);  // glace
                case 5: return shiftHue(color, 40, 0.7f, 0.48f);  // ombre
                case 6: return 0xFFFFC107;                        // or
                case 7: return shiftHue(color, 0, 0.45f, 0.82f);  // pierre
                case 8: return shiftHue(color, 18, 0.5f, 1.35f);  // verre
                case 9: return shiftHue(color, 55, 0.75f, 0.95f); // esprit
                case 10: return shiftHue(color, 35, 1.45f, 1.25f);// néon
                case 11: return shiftHue(color, -18, 0.8f, 0.72f);// bois vivant
                default: return color;
            }
        }
        private Path bezier(float[][] pts) {
            // pts in design units, already scaled by caller via u() in coordinates
            Path p = new Path();
            p.moveTo(pts[0][0] * u(), pts[0][1] * u());
            for (int i = 1; i + 2 < pts.length; i += 3)
                p.cubicTo(pts[i][0] * u(), pts[i][1] * u(), pts[i + 1][0] * u(), pts[i + 1][1] * u(),
                        pts[i + 2][0] * u(), pts[i + 2][1] * u());
            return p;
        }
        private void strokeCurve(Canvas c, float x1, float y1, float cx1, float cy1,
                                 float cx2, float cy2, float x2, float y2, float width, int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(Math.max(1.5f, width * u()));
            paint.setColor(color);
            Path p = new Path();
            p.moveTo(x1 * u(), y1 * u());
            p.cubicTo(cx1 * u(), cy1 * u(), cx2 * u(), cy2 * u(), x2 * u(), y2 * u());
            c.drawPath(p, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        private void drawWingOrganic(Canvas c, float ox, float oy, float s, int wingKind,
                                     float flap, int membrane, int bone, boolean far) {
            float a = far ? 0.62f : 1f;
            float tipX = ox - s * (far ? 1.05f : 1.25f);
            float tipY = oy - s * (far ? 0.95f : 1.12f) - flap;
            Path w = new Path();
            w.moveTo(ox * u(), oy * u());
            if (wingKind == 2) { // plume : lobes doux
                w.cubicTo((ox - s * 0.45f) * u(), (oy - s * 1.05f - flap) * u(),
                        (tipX + s * 0.25f) * u(), (tipY + s * 0.15f) * u(), tipX * u(), (tipY + s * 0.45f) * u());
                w.cubicTo((tipX + s * 0.38f) * u(), (oy - s * 0.28f) * u(),
                        (ox - s * 0.42f) * u(), (oy + s * 0.18f) * u(), ox * u(), (oy + s * 0.28f) * u());
            } else if (wingKind == 3) { // feuille
                w.cubicTo((ox - s * 0.75f) * u(), (oy - s * 1.05f - flap) * u(),
                        (tipX - s * 0.1f) * u(), (tipY + s * 0.55f) * u(), (ox - s * 0.28f) * u(), (oy + s * 0.42f) * u());
                w.cubicTo((ox - s * 0.62f) * u(), (oy - s * 0.05f) * u(), (ox - s * 0.25f) * u(), (oy - s * 0.28f) * u(), ox * u(), oy * u());
            } else if (wingKind == 4) { // libellule / cristal : deux membranes fines
                w.moveTo(ox * u(), oy * u());
                w.cubicTo((ox - s * 0.7f) * u(), (oy - s * 0.95f - flap) * u(), (tipX - s * 0.25f) * u(), (tipY + s * 0.3f) * u(), (ox - s * 0.35f) * u(), (oy - s * 0.12f) * u());
                w.cubicTo((ox - s * 0.85f) * u(), (oy - s * 0.25f) * u(), (tipX - s * 0.05f) * u(), (oy + s * 0.22f) * u(), (ox - s * 0.2f) * u(), (oy + s * 0.3f) * u());
                w.close();
            } else { // membrane festonnée
                w.cubicTo((ox - s * 0.38f) * u(), (oy - s * 0.92f - flap) * u(),
                        (tipX + s * 0.28f) * u(), (tipY - s * 0.08f) * u(), tipX * u(), tipY * u());
                w.cubicTo((tipX + s * 0.34f) * u(), (tipY + s * 0.42f) * u(),
                        (ox - s * 0.78f) * u(), (oy - s * 0.28f) * u(), (ox - s * 0.62f) * u(), (oy + s * 0.08f) * u());
                w.cubicTo((ox - s * 0.42f) * u(), (oy - s * 0.1f) * u(),
                        (ox - s * 0.3f) * u(), (oy + s * 0.3f) * u(), ox * u(), (oy + s * 0.34f) * u());
            }
            w.close();
            paint.setColor(membrane);
            paint.setAlpha((int) (225 * a));
            c.drawPath(w, paint);
            paint.setAlpha(255);
            // Doigts de l'aile
            for (int i = 0; i < 3; i++) {
                float fx = tipX + s * (0.08f + i * 0.3f);
                float fy = tipY + s * (0.05f + i * 0.3f);
                strokeCurve(c, ox, oy, (ox + fx) / 2, oy - s * 0.62f - flap * 0.7f,
                        (ox + fx) / 2, (oy + fy) / 2, fx, fy, s * 0.045f, bone);
            }
            strokeCurve(c, ox, oy, ox - s * 0.42f, oy - s * 0.9f - flap,
                    tipX + s * 0.3f, tipY - s * 0.05f, tipX, tipY, s * 0.07f, bone);
        }
        private void drawLegOrganic(Canvas c, float hipX, float hipY, float s, float swing,
                                    int color, int clawColor, boolean far) {
            float kneeX = hipX + s * 0.16f + swing;
            float kneeY = hipY + s * 0.42f;
            float footX = hipX + s * 0.3f + swing * 1.5f;
            float footY = hipY + s * 0.82f;
            int col = far ? shiftHue(color, 0, 1f, 0.72f) : color;
            strokeCurve(c, hipX, hipY, hipX - s * 0.08f, hipY + s * 0.28f, kneeX - s * 0.1f, kneeY - s * 0.12f, kneeX, kneeY, s * 0.3f, col);
            strokeCurve(c, kneeX, kneeY, kneeX + s * 0.02f, kneeY + s * 0.24f, footX - s * 0.12f, footY - s * 0.08f, footX, footY, s * 0.2f, col);
            paint.setColor(col);
            Path foot = bezier(new float[][]{{footX - s * 0.14f, footY - s * 0.06f},
                    {footX + s * 0.18f, footY - s * 0.14f}, {footX + s * 0.34f, footY + s * 0.02f}, {footX + s * 0.3f, footY + s * 0.1f},
                    {footX + s * 0.05f, footY + s * 0.14f}, {footX - s * 0.16f, footY + s * 0.1f}, {footX - s * 0.14f, footY - s * 0.06f}});
            foot.close(); c.drawPath(foot, paint);
            paint.setColor(clawColor);
            for (int i = 0; i < 3; i++) {
                float cxp = footX + s * (0.2f + i * 0.09f);
                Path claw = new Path();
                claw.moveTo(cxp * u(), (footY + s * 0.05f) * u());
                claw.quadTo((cxp + s * 0.14f) * u(), (footY + s * 0.08f) * u(), (cxp + s * 0.05f) * u(), (footY + s * 0.16f) * u());
                claw.close(); c.drawPath(claw, paint);
            }
        }

        /**
         * Dragon organique original 4.0 : silhouettes Bézier, cou/tête/museau,
         * ailes membraneuses, pattes/griffes, queue, ventre/écailles, motifs,
         * matériaux par zone, aura et animations. Aucun asset copié.
         */
        /** 20.0 : pet = artwork IA original gacha anime (carte/sprite),
         *  jamais l'ancien affichage géométrique. Repli élégant si asset absent. */
        private void drawDragonEx(Canvas c, float cx, float cy, float size, JSONObject species,
                                  int stage, boolean flip, JSONObject dragon) {
            if (species == null) species = new JSONObject();
            int seed = species.optInt("visual_seed", species.optInt("seed", 1));
            int plan = bodyPlanOf(species);
            int element = Math.max(0, Math.min(9, species.optInt("element")));
            int st = Math.max(0, Math.min(9, stage));
            // 24.0 : 32 artworks, choix stable par espèce/plan/élément (pas par stade :
            // parenté visible), transformation nette par stade via échelle/aspect/armure/aura.
            int index = Math.floorMod(seed * 31 + plan * 7 + element * 13, 64); // 39 visual_index canonique
            int pose = poseOverride >= 0 ? poseOverride : (dragon == null ? 0 : dragon.optInt("anim_pose"));
            if (screen == SCR_BATTLE && System.currentTimeMillis()-battleAnimStart < 1400) pose = flip ? 5 : 7;
            float intensity = screen == SCR_MENU || screen == SCR_BATTLE || screen == SCR_EVOLUTION ? 1.3f : 1f;
            float grow = 0.58f + st * 0.085f; // œuf/bébé -> transcendant, taille nette
            float aspect = 0.82f + ((plan * 37 + seed) % 5) * 0.11f + st * 0.018f;
            drawArtCellAnim24(c, index, cx, cy, size * grow, flip, element, st, pose, intensity,
                    seed, plan, aspect);
            // 28.0 : pet détouré propre, sans cristal, anneau ni étoiles collées autour.
        }

        private void blob(Canvas c, float x, float y, float rx, float ry, int color) {
            int keepAlpha = paint.getAlpha();
            paint.setShader(null); paint.setColor(color);
            if (keepAlpha < 255) paint.setAlpha(keepAlpha);
            c.drawOval(new RectF((x - rx) * u(), (y - ry) * u(), (x + rx) * u(), (y + ry) * u()), paint);
        }
        private void blobGrad(Canvas c, float x, float y, float rx, float ry, int color) {
            paint.setShader(new LinearGradient(0, (y - ry) * u(), 0, (y + ry) * u(),
                    shiftHue(color, 0, 0.92f, 1.24f), shiftHue(color, 0, 1.05f, 0.76f), Shader.TileMode.CLAMP));
            c.drawOval(new RectF((x - rx) * u(), (y - ry) * u(), (x + rx) * u(), (y + ry) * u()), paint);
            paint.setShader(null);
        }
        private void spikeAt(Canvas c, float x, float y, float dx, float dy, float w, int color) {
            paint.setShader(null); paint.setColor(color);
            float px = -dy, py = dx; float len = (float) Math.sqrt(px * px + py * py) + 0.001f;
            px = px / len * w; py = py / len * w;
            Path p = new Path();
            p.moveTo((x + px) * u(), (y + py) * u());
            p.quadTo((x + dx * 0.55f + px * 0.35f) * u(), (y + dy * 0.55f + py * 0.35f) * u(), (x + dx) * u(), (y + dy) * u());
            p.quadTo((x + dx * 0.55f - px * 0.35f) * u(), (y + dy * 0.55f - py * 0.35f) * u(), (x - px) * u(), (y - py) * u());
            p.close(); c.drawPath(p, paint);
        }
        private void eyeAt(Canvas c, float x, float y, float r, int iris, boolean blink, int outline, float s) {
            if (blink) { strokeCurve(c, x - r, y, x, y + r * 0.5f, x, y + r * 0.5f, x + r, y, s * 0.045f, outline); return; }
            blob(c, x, y, r, r * 1.1f, Color.WHITE);
            blob(c, x + r * 0.08f, y, r * 0.6f, r * 0.8f, iris);
            blob(c, x + r * 0.14f, y, r * 0.3f, r * 0.58f, 0xFF1A1A2E);
            blob(c, x + r * 0.3f, y - r * 0.42f, r * 0.2f, r * 0.2f, Color.WHITE);
            strokeCurve(c, x - r, y - r * 0.55f, x - r * 0.2f, y - r * 1.25f, x + r * 0.6f, y - r * 1.15f, x + r, y - r * 0.4f, s * 0.05f, outline);
        }
        private void scaleArcs(Canvas c, float x, float y, float w, float h, int color, float s) {
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f, s * 0.026f * u()));
            paint.setColor(color);
            for (int row = 0; row < 3; row++) for (int col = 0; col < 4; col++) {
                float sx = x - w / 2 + col * w / 3.2f + (row % 2) * w * 0.1f;
                float sy = y - h / 2 + row * h / 2.6f;
                c.drawArc(new RectF((sx - s * 0.13f) * u(), (sy - s * 0.09f) * u(),
                        (sx + s * 0.13f) * u(), (sy + s * 0.16f) * u()), 15, 150, false, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }
        private void furSpikes(Canvas c, float x0, float y0, float x1, float y1, int n, float len, int color, float s) {
            for (int i = 0; i < n; i++) {
                float f = n == 1 ? 0 : i / (float) (n - 1);
                float x = x0 + (x1 - x0) * f, y = y0 + (y1 - y0) * f - (float) Math.sin(f * Math.PI) * s * 0.1f;
                spikeAt(c, x, y, -len * 0.45f, -len, s * 0.09f, i % 2 == 0 ? color : shiftHue(color, 0, 1f, 0.8f));
            }
        }
        private void clawFoot(Canvas c, float x, float y, float s, int color, int claw) {
            blob(c, x, y, s * 0.2f, s * 0.1f, color);
            for (int i = 0; i < 3; i++) spikeAt(c, x + s * (0.1f + i * 0.09f), y + s * 0.04f, s * 0.16f, s * 0.07f, s * 0.035f, claw);
        }

        /** Silhouettes organiques 5.0, plans 1..11 (0 = dragon classique ci-dessus). */
        private void drawBodyPlan(Canvas c, float cx, float cy, float size, JSONObject species,
                                  int stage, boolean flip, JSONObject dragon, int plan) {
            int element = species.optInt("element");
            int seed = species.optInt("seed", 1);
            if (plan >= 12) plan = new int[]{9, 8, 7, 11}[plan - 12]; // nouveaux plans 6.0, silhouettes dédiées + accessoires
            int variant = Math.max(0, Math.min(3, species.optInt("variant")));
            int rarity = species.optInt("rarity");
            float colorShift = (float) species.optDouble("color_shift", 0);
            boolean shiny = dragon != null && dragon.optBoolean("shiny");
            int form = dragon == null ? 0 : dragon.optInt("form");
            int aura = dragon == null ? 0 : dragon.optInt("aura");
            int pose = poseOverride >= 0 ? poseOverride : (dragon == null ? 0 : dragon.optInt("anim_pose"));
            int mat1 = dragon != null && dragon.optInt("material1", -1) >= 0 ? dragon.optInt("material1")
                    : dragon != null && dragon.optInt("custom_material", -1) >= 0 ? dragon.optInt("custom_material")
                    : Math.abs(species.optInt("material", 0)) % 7;
            int mat2 = dragon == null ? 0 : Math.max(0, dragon.optInt("material2", 0));
            int mat3 = dragon == null ? 0 : Math.max(0, dragon.optInt("material3", 0));
            int main = shiftHue(elementColor(element), colorShift, 1f, 1f);
            int accent = shiftHue(elementColor2(element), colorShift * 0.7f, 1f, 1f);
            int third = shiftHue(accent, 55, 1.05f, 1.05f);
            if (dragon != null) {
                main = paletteColor(dragon.optInt("custom1"), main);
                accent = paletteColor(dragon.optInt("custom2"), accent);
                third = paletteColor(dragon.optInt("custom3"), third);
            }
            main = applyMaterial(main, mat1); accent = applyMaterial(accent, mat2); third = applyMaterial(third, mat3);
            if (variant == 2) { main = shiftHue(main, 0, 0.55f, 1.3f); accent = shiftHue(accent, 0, 0.6f, 1.25f); }
            if (variant == 3) third = 0xFF80DEEA;
            if (shiny) { main = shiftHue(main, 140, 1.1f, 1.12f); accent = shiftHue(accent, 140, 1f, 1.1f); third = 0xFFFFD54F; }
            int formColor = form == 1 ? 0xFF29B6F6 : form == 2 ? 0xFFAB47BC : form == 3 ? 0xFFFF7043 : 0;
            if (form > 0) third = formColor;
            int dark = shiftHue(main, 0, 1.05f, 0.62f);
            int outline = shiftHue(main, 0, 1.05f, 0.42f);
            int iris = shiny ? 0xFF6A1B9A : shiftHue(elementColor(element), 0, 1.1f, 0.75f);
            long nowMs = System.currentTimeMillis();
            float t = calmMode() ? 0.22f : (nowMs % 2400) / 2400f;
            double ph = t * Math.PI * 2 + seed * 0.37;
            float s = size * (stage == 0 ? 0.68f : stage == 1 ? 0.86f : 1f) * (form > 0 ? 1.07f : 1f);
            float bob = 0, lean = 0, wingSpread = 0;
            if (!calmMode()) {
                if (pose == 1) bob = (float) Math.abs(Math.sin(ph * 2)) * s * 0.06f;
                else if (pose == 2) { bob = (float) Math.abs(Math.sin(ph * 3.2)) * s * 0.11f; lean = s * 0.1f; }
                else if (pose == 3) lean = s * 0.06f;
                else if (pose == 4) { wingSpread = s * 0.2f; bob = s * 0.05f; }
                else if (pose == 6) bob = (float) Math.abs(Math.sin(ph * 2.4)) * s * 0.15f;
                else if (pose == 7) { lean = s * 0.2f; wingSpread = s * 0.16f; }
                else if (pose == 8) { lean = -s * 0.12f; bob = -s * 0.04f; }
                else bob = (float) Math.sin(ph) * s * 0.04f;
            }
            float flap = calmMode() ? 0 : (float) Math.sin(ph * (pose == 2 || pose == 4 ? 3.2 : 1.8)) * s * 0.12f + wingSpread;
            float wave = calmMode() ? 0 : (float) Math.sin(ph * 1.6 + 1.2) * s * 0.13f;
            float legSwing = calmMode() ? 0 : (pose == 1 ? (float) Math.sin(ph * 2) * s * 0.11f
                    : pose == 2 ? (float) Math.sin(ph * 3.2) * s * 0.18f : 0);
            boolean blink = !calmMode() && (nowMs + seed * 137L) % 3400 < 130;
            float headX = s * 0.95f + lean, headY = -s * 0.62f;
            c.save(); c.translate(cx * u(), (cy - bob / u()) * u()); c.scale(flip ? -1 : 1, 1);
            blob(c, 0, s * 0.82f, s * 1.15f, s * 0.16f, 0x3D000000);
            int halo = form > 0 ? formColor : shiny ? 0xFFFFD54F : aura > 0 ? paletteColor(aura, accent) : rarity >= 5 ? third : 0;
            if (halo != 0) {
                paint.setColor(halo); paint.setAlpha(38);
                c.drawCircle(0, -s * 0.2f * u(), s * 1.3f * u(), paint); paint.setAlpha(195);
                for (int i = 0; i < (calmMode() ? 4 : 8); i++) {
                    double a = ph * 0.7 + i * Math.PI * 2 / 8 + seed;
                    c.drawCircle((float) Math.cos(a) * s * 1.2f * u(),
                            (-s * 0.2f + (float) Math.sin(a) * s) * u(), s * 0.045f * u(), paint);
                }
                paint.setAlpha(255);
            }
            switch (plan) {
            case 1: { // Wyverne bipède : ailes-pattes avant, deux jambes puissantes
                strokeCurve(c, -s * 0.3f, s * 0.25f, -s * 1.1f, s * 0.65f, -s * 1.55f, s * 0.15f + wave, -s * 1.78f, -s * 0.25f + wave, s * 0.3f, dark);
                spikeAt(c, -s * 1.72f, -s * 0.22f + wave, -s * 0.34f, -s * 0.1f, s * 0.16f, third);
                drawWingOrganic(c, -s * 0.05f, -s * 0.55f, s * 1.05f, 0, flap * 0.8f, dark, outline, true);
                drawLegOrganic(c, -s * 0.28f, s * 0.28f, s * 1.05f, -legSwing, main, third, true);
                blobGrad(c, lean * 0.4f, -s * 0.08f, s * 0.52f, s * 0.62f, main);
                blob(c, s * 0.2f + lean * 0.4f, s * 0.12f, s * 0.3f, s * 0.42f, accent);
                scaleArcs(c, -s * 0.08f, -s * 0.18f, s * 0.62f, s * 0.62f, 0x553E2723, s);
                drawLegOrganic(c, s * 0.18f, s * 0.34f, s * 1.08f, legSwing, main, third, false);
                // Aile-bras proche : membrane jusqu'au sol, main griffue
                Path wa = new Path();
                wa.moveTo((s * 0.28f + lean) * u(), (-s * 0.62f) * u());
                wa.cubicTo((-s * 0.55f) * u(), (-s * 1.35f - flap) * u(), (-s * 1.35f) * u(), (-s * 1.05f - flap) * u(), (-s * 1.42f) * u(), (-s * 0.35f) * u());
                wa.cubicTo((-s * 1.0f) * u(), (s * 0.28f) * u(), (-s * 0.55f) * u(), (s * 0.62f) * u(), (-s * 0.18f) * u(), (s * 0.72f) * u());
                wa.cubicTo((s * 0.05f) * u(), (s * 0.25f) * u(), (s * 0.18f + lean) * u(), (-s * 0.2f) * u(), (s * 0.28f + lean) * u(), (-s * 0.62f) * u());
                wa.close(); paint.setColor(accent); paint.setAlpha(228); c.drawPath(wa, paint); paint.setAlpha(255);
                strokeCurve(c, s * 0.28f + lean, -s * 0.62f, -s * 0.5f, -s * 1.28f - flap, -s * 1.3f, -s * 1.05f - flap, -s * 1.42f, -s * 0.35f, s * 0.09f, dark);
                strokeCurve(c, s * 0.28f + lean, -s * 0.62f, -s * 0.45f, -s * 0.35f, -s * 0.9f, s * 0.2f, -s * 1.2f, s * 0.45f, s * 0.05f, dark);
                clawFoot(c, -s * 0.22f, s * 0.74f, s, dark, third);
                furSpikes(c, -s * 0.32f, -s * 0.52f, s * 0.22f + lean, -s * 0.78f, 4, s * 0.3f, third, s);
                headX = s * 0.78f + lean; headY = -s * 0.92f;
                strokeCurve(c, s * 0.3f + lean * 0.5f, -s * 0.5f, s * 0.62f + lean, -s * 0.78f, headX - s * 0.2f, headY + s * 0.2f, headX - s * 0.08f, headY + s * 0.12f, s * 0.36f, main);
                blobGrad(c, headX, headY, s * 0.4f, s * 0.34f, main);
                spikeAt(c, headX + s * 0.28f, headY + s * 0.02f, s * 0.52f, s * 0.16f, s * 0.17f, accent); // bec-museau
                spikeAt(c, headX - s * 0.18f, headY - s * 0.28f, -s * 0.42f, -s * 0.5f, s * 0.1f, third);
                spikeAt(c, headX + s * 0.12f, headY - s * 0.32f, -s * 0.2f, -s * 0.52f, s * 0.09f, third);
                eyeAt(c, headX + s * 0.08f, headY - s * 0.1f, s * 0.13f, iris, blink, outline, s);
                spikeAt(c, headX + s * 0.52f, headY + s * 0.14f, s * 0.05f, s * 0.2f, s * 0.05f, Color.WHITE);
                break; }
            case 2: { // Quadrupède à crocs : fourrure, crinière, grande mâchoire
                strokeCurve(c, -s * 0.78f, -s * 0.1f, -s * 1.35f, -s * 0.55f + wave, -s * 1.6f, -s * 0.05f + wave, -s * 1.5f, s * 0.38f, s * 0.34f, dark);
                blob(c, -s * 1.48f, s * 0.42f, s * 0.24f, s * 0.2f, accent);
                drawLegOrganic(c, -s * 0.55f, s * 0.22f, s * 0.92f, -legSwing, main, third, true);
                drawLegOrganic(c, s * 0.42f, s * 0.22f, s * 0.92f, legSwing, main, third, true);
                blobGrad(c, -s * 0.05f, -s * 0.12f, s * 0.92f, s * 0.5f, main);
                blob(c, s * 0.05f, s * 0.18f, s * 0.62f, s * 0.3f, accent);
                furSpikes(c, -s * 0.85f, -s * 0.42f, s * 0.55f, -s * 0.55f, 7, s * 0.42f, third, s);
                paint.setColor(dark); paint.setAlpha(150);
                for (int i = 0; i < 4; i++) blob(c, -s * 0.6f + i * s * 0.36f, -s * 0.16f, s * 0.07f, s * 0.3f, dark);
                paint.setAlpha(255);
                drawLegOrganic(c, -s * 0.34f, s * 0.3f, s * 0.95f, legSwing, main, third, false);
                drawLegOrganic(c, s * 0.62f, s * 0.3f, s * 0.95f, -legSwing, main, third, false);
                headX = s * 1.02f + lean; headY = -s * 0.42f;
                blobGrad(c, headX, headY, s * 0.46f, s * 0.42f, main);
                furSpikes(c, headX - s * 0.4f, headY - s * 0.1f, headX - s * 0.05f, headY - s * 0.42f, 4, s * 0.34f, third, s);
                spikeAt(c, headX - s * 0.22f, headY - s * 0.34f, -s * 0.08f, -s * 0.34f, s * 0.13f, dark); // oreille
                blob(c, headX + s * 0.38f, headY + s * 0.14f, s * 0.34f, s * 0.24f, accent); // museau
                blob(c, headX + s * 0.62f, headY + s * 0.02f, s * 0.11f, s * 0.09f, outline); // truffe
                eyeAt(c, headX + s * 0.08f, headY - s * 0.16f, s * 0.12f, iris, blink, outline, s);
                strokeCurve(c, headX + s * 0.18f, headY + s * 0.3f, headX + s * 0.45f, headY + s * 0.42f, headX + s * 0.62f, headY + s * 0.34f, headX + s * 0.7f, headY + s * 0.22f, s * 0.045f, outline);
                spikeAt(c, headX + s * 0.52f, headY + s * 0.3f, s * 0.02f, s * 0.34f, s * 0.07f, Color.WHITE); // grand croc
                spikeAt(c, headX + s * 0.3f, headY + s * 0.36f, s * 0.02f, s * 0.22f, s * 0.055f, Color.WHITE);
                spikeAt(c, headX + s * 0.42f, headY + s * 0.52f, s * 0.02f, -s * 0.2f, s * 0.05f, Color.WHITE);
                break; }
            case 3: { // Carapacé crabe : dôme segmenté, pinces, pattes articulées
                for (int i = 0; i < 3; i++) {
                    float lx = -s * 0.65f + i * s * 0.5f;
                    strokeCurve(c, lx, s * 0.3f, lx - s * 0.35f, s * 0.55f, lx - s * 0.5f, s * 0.75f, lx - s * 0.62f, s * 0.92f, s * 0.13f, dark);
                    strokeCurve(c, lx + s * 0.2f, s * 0.34f, lx + s * 0.5f, s * 0.6f, lx + s * 0.55f, s * 0.8f, lx + s * 0.62f, s * 0.94f, s * 0.11f, dark);
                }
                // Pince lointaine
                strokeCurve(c, -s * 0.72f, -s * 0.05f, -s * 1.25f, -s * 0.3f, -s * 1.45f, -s * 0.55f, -s * 1.4f, -s * 0.8f, s * 0.24f, dark);
                blob(c, -s * 1.42f, -s * 0.88f, s * 0.3f, s * 0.36f, dark);
                spikeAt(c, -s * 1.5f, -s * 1.08f, -s * 0.18f, -s * 0.42f, s * 0.13f, accent);
                blobGrad(c, 0, -s * 0.12f, s * 1.02f, s * 0.62f, main); // carapace
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.2f, s * 0.04f * u())); paint.setColor(outline);
                for (int i = 0; i < 4; i++) {
                    float ax = -s * 0.72f + i * s * 0.48f;
                    c.drawArc(new RectF((ax - s * 0.3f) * u(), -s * 0.78f * u(), (ax + s * 0.3f) * u(), s * 0.5f * u()), 200, 140, false, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 6; i++) spikeAt(c, -s * 0.8f + i * s * 0.32f, -s * 0.62f + Math.abs(i - 2.5f) * s * 0.07f, -s * 0.08f, -s * 0.3f, s * 0.09f, third);
                blob(c, s * 0.1f, s * 0.34f, s * 0.72f, s * 0.24f, accent);
                // Grosse pince proche
                float pinch = calmMode() ? 0 : (float) Math.abs(Math.sin(ph * 2.2)) * s * 0.12f;
                strokeCurve(c, s * 0.78f, s * 0.05f, s * 1.2f, -s * 0.1f, s * 1.38f, -s * 0.35f, s * 1.36f, -s * 0.58f, s * 0.3f, main);
                blobGrad(c, s * 1.38f, -s * 0.72f, s * 0.36f, s * 0.42f, main);
                spikeAt(c, s * 1.3f, -s * 1.02f, -s * 0.1f - pinch, -s * 0.5f, s * 0.17f, accent);
                spikeAt(c, s * 1.52f, -s * 1.0f, s * 0.22f + pinch, -s * 0.44f, s * 0.15f, accent);
                headX = s * 0.72f + lean; headY = -s * 0.78f;
                strokeCurve(c, s * 0.45f, -s * 0.55f, s * 0.55f, -s * 0.85f, headX - s * 0.1f, headY, headX - s * 0.05f, headY - s * 0.05f, s * 0.07f, dark);
                strokeCurve(c, s * 0.68f, -s * 0.58f, s * 0.8f, -s * 0.9f, headX + s * 0.14f, headY - s * 0.08f, headX + s * 0.16f, headY - s * 0.12f, s * 0.07f, dark);
                eyeAt(c, headX - s * 0.05f, headY - s * 0.1f, s * 0.13f, iris, blink, outline, s);
                eyeAt(c, headX + s * 0.2f, headY - s * 0.16f, s * 0.11f, iris, blink, outline, s);
                strokeCurve(c, s * 0.3f, -s * 0.62f, s * 0.1f, -s * 1.05f, -s * 0.25f, -s * 1.15f, -s * 0.5f, -s * 0.95f + wave * 0.5f, s * 0.04f, third);
                break; }
            case 4: { // Scorpion : queue segmentée dressée, dard, pinces
                for (int i = 0; i < 3; i++) {
                    float lx = -s * 0.45f + i * s * 0.42f;
                    strokeCurve(c, lx, s * 0.3f, lx - s * 0.3f, s * 0.6f, lx - s * 0.42f, s * 0.8f, lx - s * 0.55f, s * 0.94f, s * 0.12f, dark);
                    strokeCurve(c, lx + s * 0.15f, s * 0.34f, lx + s * 0.42f, s * 0.62f, lx + s * 0.48f, s * 0.82f, lx + s * 0.55f, s * 0.94f, s * 0.1f, dark);
                }
                // Queue en arc au-dessus du dos
                float[] qx = {-s * 0.72f, -s * 1.18f, -s * 1.42f, -s * 1.28f, -s * 0.92f, -s * 0.55f};
                float[] qy = {s * 0.02f, -s * 0.42f, -s * 0.95f, -s * 1.42f, -s * 1.62f, -s * 1.55f};
                for (int i = 0; i < qx.length; i++) {
                    float wob = wave * (i / 5f);
                    blobGrad(c, qx[i] + wob, qy[i], s * (0.3f - i * 0.025f), s * (0.26f - i * 0.02f), i % 2 == 0 ? main : accent);
                    spikeAt(c, qx[i] + wob - s * 0.12f, qy[i] - s * 0.18f, -s * 0.18f, -s * 0.22f, s * 0.06f, third);
                }
                spikeAt(c, -s * 0.5f + wave, -s * 1.52f, s * 0.42f, s * 0.34f, s * 0.13f, third); // dard
                blob(c, -s * 0.42f + wave, -s * 1.58f, s * 0.09f, s * 0.09f, 0xFF67E8F9);
                blobGrad(c, -s * 0.05f, -s * 0.02f, s * 0.88f, s * 0.46f, main);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.2f, s * 0.038f * u())); paint.setColor(outline);
                for (int i = 0; i < 4; i++) {
                    float ax = -s * 0.62f + i * s * 0.4f;
                    c.drawArc(new RectF((ax - s * 0.24f) * u(), -s * 0.52f * u(), (ax + s * 0.24f) * u(), s * 0.42f * u()), 200, 140, false, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                blob(c, s * 0.05f, s * 0.3f, s * 0.58f, s * 0.2f, accent);
                spikeAt(c, -s * 0.25f, -s * 0.42f, s * 0.05f, -s * 0.42f, s * 0.13f, third); // cristal dorsal
                spikeAt(c, s * 0.12f, -s * 0.46f, s * 0.08f, -s * 0.34f, s * 0.1f, third);
                // Pinces avant
                strokeCurve(c, s * 0.68f, s * 0.18f, s * 1.1f, s * 0.28f, s * 1.3f, s * 0.12f, s * 1.34f, -s * 0.08f, s * 0.22f, main);
                blobGrad(c, s * 1.36f, -s * 0.22f, s * 0.28f, s * 0.34f, main);
                spikeAt(c, s * 1.28f, -s * 0.46f, -s * 0.14f, -s * 0.4f, s * 0.13f, accent);
                spikeAt(c, s * 1.5f, -s * 0.44f, s * 0.2f, -s * 0.36f, s * 0.11f, accent);
                strokeCurve(c, s * 0.55f, s * 0.34f, s * 0.95f, s * 0.55f, s * 1.18f, s * 0.48f, s * 1.22f, s * 0.32f, s * 0.17f, dark);
                blob(c, s * 1.24f, s * 0.22f, s * 0.2f, s * 0.24f, dark);
                headX = s * 0.82f + lean; headY = -s * 0.34f;
                blobGrad(c, headX, headY, s * 0.34f, s * 0.3f, main);
                eyeAt(c, headX + s * 0.1f, headY - s * 0.08f, s * 0.11f, iris, blink, outline, s);
                eyeAt(c, headX - s * 0.14f, headY - s * 0.16f, s * 0.08f, iris, blink, outline, s);
                spikeAt(c, headX + s * 0.3f, headY + s * 0.12f, s * 0.3f, s * 0.14f, s * 0.08f, accent);
                break; }
            case 5: { // Serpent : anneaux au sol, cou dressé, capuche, langue
                strokeCurve(c, -s * 1.25f, s * 0.72f, -s * 0.5f, s * 0.95f, s * 0.45f, s * 0.95f, s * 0.95f, s * 0.68f, s * 0.42f, dark);
                strokeCurve(c, -s * 1.05f, s * 0.5f, -s * 0.35f, s * 0.72f, s * 0.4f, s * 0.7f, s * 0.82f, s * 0.45f, s * 0.4f, main);
                strokeCurve(c, -s * 1.55f, s * 0.55f + wave, -s * 1.75f, s * 0.1f + wave, -s * 1.5f, -s * 0.25f, -s * 1.18f, s * 0.3f, s * 0.2f, accent);
                spikeAt(c, -s * 1.52f, -s * 0.28f + wave * 0.5f, -s * 0.3f, -s * 0.3f, s * 0.12f, third);
                // Capuche
                Path hood = new Path();
                hood.moveTo((s * 0.18f + lean) * u(), (s * 0.45f) * u());
                hood.cubicTo((-s * 0.35f + lean) * u(), (-s * 0.15f) * u(), (-s * 0.3f + lean) * u(), (-s * 1.05f) * u(), (s * 0.42f + lean) * u(), (-s * 1.28f) * u());
                hood.cubicTo((s * 1.05f + lean) * u(), (-s * 1.05f) * u(), (s * 1.0f + lean) * u(), (-s * 0.1f) * u(), (s * 0.72f + lean) * u(), (s * 0.45f) * u());
                hood.close(); paint.setColor(accent); paint.setAlpha(235); c.drawPath(hood, paint); paint.setAlpha(255);
                blob(c, s * 0.12f + lean, -s * 0.62f, s * 0.17f, s * 0.24f, third);
                blob(c, s * 0.78f + lean, -s * 0.62f, s * 0.17f, s * 0.24f, third);
                strokeCurve(c, s * 0.42f, s * 0.55f, s * 0.3f + lean, -s * 0.1f, s * 0.38f + lean, -s * 0.72f, s * 0.55f + lean, -s * 1.0f, s * 0.44f, main);
                strokeCurve(c, s * 0.52f, s * 0.45f, s * 0.46f + lean, -s * 0.15f, s * 0.52f + lean, -s * 0.68f, s * 0.62f + lean, -s * 0.92f, s * 0.2f, accent);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.2f, s * 0.035f * u())); paint.setColor(outline);
                for (int i = 0; i < 4; i++) {
                    float yy = s * 0.28f - i * s * 0.3f;
                    c.drawArc(new RectF((s * 0.28f + lean) * u(), (yy - s * 0.14f) * u(), (s * 0.78f + lean) * u(), (yy + s * 0.16f) * u()), 20, 140, false, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                headX = s * 0.72f + lean; headY = -s * 1.08f;
                blobGrad(c, headX, headY, s * 0.42f, s * 0.3f, main);
                blob(c, headX + s * 0.34f, headY + s * 0.08f, s * 0.26f, s * 0.18f, accent);
                eyeAt(c, headX + s * 0.05f, headY - s * 0.1f, s * 0.12f, iris, blink, outline, s);
                spikeAt(c, headX - s * 0.12f, headY - s * 0.26f, -s * 0.25f, -s * 0.4f, s * 0.09f, third);
                float tongue = calmMode() ? s * 0.25f : s * (0.22f + (float) Math.abs(Math.sin(ph * 2.6)) * 0.3f);
                strokeCurve(c, headX + s * 0.55f, headY + s * 0.14f, headX + s * 0.55f + tongue * 0.6f, headY + s * 0.18f,
                        headX + s * 0.55f + tongue, headY + s * 0.05f, headX + s * 0.6f + tongue, headY - s * 0.06f, s * 0.045f, 0xFFEC407A);
                strokeCurve(c, headX + s * 0.55f, headY + s * 0.14f, headX + s * 0.55f + tongue * 0.6f, headY + s * 0.22f,
                        headX + s * 0.55f + tongue, headY + s * 0.3f, headX + s * 0.6f + tongue, headY + s * 0.38f, s * 0.045f, 0xFFEC407A);
                spikeAt(c, headX + s * 0.42f, headY + s * 0.18f, s * 0.02f, s * 0.2f, s * 0.05f, Color.WHITE);
                break; }
            case 6: { // Tortue : carapace à plaques, nageoires-pattes
                blob(c, -s * 0.72f, s * 0.62f, s * 0.34f, s * 0.18f, dark);
                blob(c, s * 0.62f, s * 0.62f, s * 0.36f, s * 0.19f, dark);
                clawFoot(c, -s * 0.62f, s * 0.78f, s, dark, third);
                clawFoot(c, s * 0.74f, s * 0.78f, s, dark, third);
                spikeAt(c, -s * 1.05f, s * 0.28f, -s * 0.45f, s * 0.18f, s * 0.14f, dark);
                blobGrad(c, -s * 0.08f, -s * 0.08f, s * 1.08f, s * 0.72f, main); // carapace
                blob(c, -s * 0.08f, s * 0.42f, s * 0.92f, s * 0.3f, accent); // plastron / bord
                blobGrad(c, -s * 0.08f, -s * 0.22f, s * 0.92f, s * 0.56f, main);
                // Plaques hexagonales approchées
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.4f, s * 0.045f * u())); paint.setColor(outline);
                for (int i = 0; i < 3; i++) {
                    float px = -s * 0.62f + i * s * 0.55f;
                    c.drawCircle(px * u(), (-s * 0.28f + Math.abs(i - 1) * s * 0.14f) * u(), s * 0.27f * u(), paint);
                    c.drawCircle((px + s * 0.27f) * u(), (s * 0.08f) * u(), s * 0.22f * u(), paint);
                }
                paint.setStyle(Paint.Style.FILL);
                blob(c, -s * 0.08f, -s * 0.3f, s * 0.2f, s * 0.17f, third);
                spikeAt(c, -s * 0.45f, -s * 0.68f, -s * 0.1f, -s * 0.34f, s * 0.12f, third); // cristal/mousse
                spikeAt(c, s * 0.28f, -s * 0.72f, s * 0.12f, -s * 0.28f, s * 0.1f, 0xFF22C55E);
                blob(c, -s * 0.7f, -s * 0.55f, s * 0.2f, s * 0.13f, 0xFF22C55E);
                headX = s * 1.18f + lean; headY = -s * 0.28f;
                strokeCurve(c, s * 0.82f, s * 0.05f, s * 1.05f, -s * 0.08f, headX - s * 0.18f, headY + s * 0.12f, headX - s * 0.1f, headY + s * 0.08f, s * 0.3f, accent);
                blobGrad(c, headX, headY, s * 0.36f, s * 0.3f, accent);
                blob(c, headX + s * 0.28f, headY + s * 0.1f, s * 0.2f, s * 0.15f, main);
                eyeAt(c, headX + s * 0.05f, headY - s * 0.1f, s * 0.12f, iris, blink, outline, s);
                strokeCurve(c, headX + s * 0.18f, headY + s * 0.2f, headX + s * 0.36f, headY + s * 0.28f, headX + s * 0.44f, headY + s * 0.2f, headX + s * 0.48f, headY + s * 0.12f, s * 0.04f, outline);
                break; }
            case 7: { // Oiseau : plumes en couches, bec, queue en éventail
                for (int i = 0; i < 5; i++) {
                    float a = -0.5f + i * 0.28f;
                    spikeAt(c, -s * 0.55f, s * 0.28f, -s * (1.05f - Math.abs(i - 2) * 0.12f), s * a + wave * 0.6f, s * 0.13f, i % 2 == 0 ? third : accent);
                }
                drawWingOrganic(c, -s * 0.12f, -s * 0.42f, s * 0.95f, 2, flap * 0.8f, dark, outline, true);
                strokeCurve(c, -s * 0.12f, s * 0.42f, -s * 0.18f + legSwing, s * 0.68f, -s * 0.1f + legSwing, s * 0.82f, -s * 0.02f + legSwing, s * 0.94f, s * 0.09f, 0xFFFFA726);
                strokeCurve(c, s * 0.28f, s * 0.42f, s * 0.24f - legSwing, s * 0.68f, s * 0.32f - legSwing, s * 0.82f, s * 0.42f - legSwing, s * 0.94f, s * 0.09f, 0xFFFFA726);
                clawFoot(c, s * 0.02f + legSwing, s * 0.96f, s * 0.8f, 0xFFFFA726, outline);
                clawFoot(c, s * 0.46f - legSwing, s * 0.96f, s * 0.8f, 0xFFFFA726, outline);
                blobGrad(c, s * 0.02f, -s * 0.05f, s * 0.72f, s * 0.62f, main);
                blob(c, s * 0.3f, s * 0.2f, s * 0.42f, s * 0.4f, accent); // poitrine
                // Aile en plumes superposées
                for (int i = 0; i < 4; i++) {
                    float wy = -s * 0.48f + i * s * 0.24f - flap * (0.5f - i * 0.1f);
                    spikeAt(c, s * 0.22f, wy, -s * (1.05f - i * 0.13f), s * (0.32f + i * 0.1f), s * 0.17f, i % 2 == 0 ? third : dark);
                }
                scaleArcs(c, s * 0.32f, s * 0.12f, s * 0.5f, s * 0.55f, 0x44000000, s);
                headX = s * 0.72f + lean; headY = -s * 0.72f;
                blobGrad(c, headX, headY, s * 0.42f, s * 0.4f, main);
                blob(c, headX + s * 0.12f, headY + s * 0.18f, s * 0.28f, s * 0.24f, accent);
                for (int i = 0; i < 4; i++)
                    spikeAt(c, headX - s * 0.18f + i * s * 0.14f, headY - s * 0.34f, -s * (0.35f - i * 0.12f), -s * (0.55f - Math.abs(i - 1.5f) * 0.1f) + wave * 0.4f, s * 0.09f, third);
                spikeAt(c, headX + s * 0.32f, headY - s * 0.02f, s * 0.62f, s * 0.2f, s * 0.19f, 0xFFFFA726); // bec
                spikeAt(c, headX + s * 0.34f, headY + s * 0.16f, s * 0.42f, s * 0.16f, s * 0.12f, 0xFFEF6C00);
                eyeAt(c, headX + s * 0.08f, headY - s * 0.12f, s * 0.14f, iris, blink, outline, s);
                break; }
            case 8: { // Insecte : abdomen rayé, ailes translucides, 6 pattes
                paint.setColor(accent); paint.setAlpha(120);
                blob(c, -s * 0.35f, -s * 0.95f - flap, s * 0.85f, s * 0.3f, accent);
                paint.setAlpha(165);
                blob(c, -s * 0.15f, -s * 0.72f - flap * 0.7f, s * 0.72f, s * 0.24f, 0xFF67E8F9);
                paint.setAlpha(255);
                strokeCurve(c, s * 0.1f, -s * 0.45f, -s * 0.5f, -s * 0.95f - flap, -s * 1.0f, -s * 1.05f - flap, -s * 1.25f, -s * 0.9f - flap, s * 0.035f, outline);
                for (int i = 0; i < 3; i++) {
                    float lx = -s * 0.25f + i * s * 0.38f;
                    strokeCurve(c, lx, s * 0.28f, lx - s * 0.42f, s * 0.42f, lx - s * 0.55f, s * 0.72f, lx - s * 0.62f, s * 0.95f, s * 0.09f, dark);
                    strokeCurve(c, lx + s * 0.14f, s * 0.32f, lx + s * 0.48f, s * 0.5f, lx + s * 0.52f, s * 0.76f, lx + s * 0.6f, s * 0.95f, s * 0.08f, dark);
                }
                blobGrad(c, -s * 0.78f, s * 0.02f, s * 0.68f, s * 0.48f, main); // abdomen
                paint.setColor(dark); paint.setAlpha(170);
                for (int i = 0; i < 4; i++) blob(c, -s * 1.22f + i * s * 0.3f, s * 0.02f, s * 0.075f, s * 0.4f - Math.abs(i - 1.5f) * s * 0.05f, dark);
                paint.setAlpha(255);
                spikeAt(c, -s * 1.38f, s * 0.02f, -s * 0.42f, s * 0.05f, s * 0.12f, third); // dard
                blobGrad(c, s * 0.08f, -s * 0.12f, s * 0.46f, s * 0.5f, dark); // thorax
                blob(c, s * 0.08f, s * 0.22f, s * 0.3f, s * 0.26f, accent);
                spikeAt(c, -s * 0.05f, -s * 0.52f, -s * 0.15f, -s * 0.4f, s * 0.1f, third);
                headX = s * 0.78f + lean; headY = -s * 0.42f;
                blobGrad(c, headX, headY, s * 0.4f, s * 0.38f, main);
                blob(c, headX + s * 0.16f, headY - s * 0.08f, s * 0.2f, s * 0.26f, iris); // œil composé
                paint.setColor(0xAAFFFFFF);
                for (int i = 0; i < 5; i++) c.drawCircle((headX + s * (0.06f + (i % 3) * 0.11f)) * u(), (headY - s * (0.2f - (i / 3) * 0.18f)) * u(), s * 0.035f * u(), paint);
                if (blink) blob(c, headX + s * 0.16f, headY - s * 0.08f, s * 0.2f, s * 0.06f, dark);
                strokeCurve(c, headX - s * 0.05f, headY - s * 0.34f, headX - s * 0.35f, headY - s * 0.85f, headX - s * 0.75f, headY - s * 0.95f, headX - s * 1.0f, headY - s * 0.72f + wave, s * 0.045f, dark);
                strokeCurve(c, headX + s * 0.2f, headY - s * 0.34f, headX + s * 0.25f, headY - s * 0.9f, headX + s * 0.05f, headY - s * 1.2f, headX - s * 0.3f, headY - s * 1.18f + wave, s * 0.045f, dark);
                blob(c, headX - s * 1.02f, headY - s * 0.7f + wave, s * 0.09f, s * 0.09f, third);
                blob(c, headX - s * 0.32f, headY - s * 1.2f + wave, s * 0.09f, s * 0.09f, third);
                spikeAt(c, headX + s * 0.34f, headY + s * 0.22f, s * 0.36f, s * 0.2f, s * 0.09f, dark); // mandibule
                spikeAt(c, headX + s * 0.3f, headY + s * 0.36f, s * 0.3f, -s * 0.05f, s * 0.07f, dark);
                break; }
            case 9: { // Léviathan : corps ondulant, voile dorsal, nageoires, barbillons
                Path sail = new Path();
                sail.moveTo((-s * 0.95f) * u(), (-s * 0.28f) * u());
                sail.cubicTo((-s * 0.7f) * u(), (-s * 1.15f - flap * 0.5f) * u(), (s * 0.15f) * u(), (-s * 1.25f - flap * 0.5f) * u(), (s * 0.55f) * u(), (-s * 0.5f) * u());
                sail.cubicTo((s * 0.05f) * u(), (-s * 0.72f) * u(), (-s * 0.55f) * u(), (-s * 0.55f) * u(), (-s * 0.95f) * u(), (-s * 0.28f) * u());
                sail.close(); paint.setColor(accent); paint.setAlpha(215); c.drawPath(sail, paint); paint.setAlpha(255);
                for (int i = 0; i < 4; i++)
                    strokeCurve(c, -s * 0.7f + i * s * 0.38f, -s * 0.42f, -s * 0.62f + i * s * 0.34f, -s * 0.85f, -s * 0.5f + i * s * 0.3f, -s * 1.05f - flap * 0.4f, -s * 0.42f + i * s * 0.28f, -s * 1.12f - flap * 0.5f, s * 0.04f, dark);
                strokeCurve(c, s * 0.55f, -s * 0.18f, -s * 0.25f, s * 0.28f, -s * 1.05f, -s * 0.22f + wave, -s * 1.55f, s * 0.18f + wave, s * 0.52f, dark);
                strokeCurve(c, s * 0.6f, -s * 0.3f, -s * 0.2f, s * 0.1f, -s * 1.0f, -s * 0.34f + wave, -s * 1.52f, s * 0.05f + wave, s * 0.38f, main);
                strokeCurve(c, s * 0.62f, -s * 0.05f, -s * 0.15f, s * 0.32f, -s * 0.85f, s * 0.02f + wave * 0.7f, -s * 1.35f, s * 0.22f + wave, s * 0.18f, accent);
                // Nageoire caudale
                spikeAt(c, -s * 1.52f, s * 0.08f + wave, -s * 0.5f, -s * 0.48f, s * 0.2f, accent);
                spikeAt(c, -s * 1.52f, s * 0.14f + wave, -s * 0.52f, s * 0.42f, s * 0.18f, third);
                // Nageoires latérales
                spikeAt(c, s * 0.18f, s * 0.28f, -s * 0.55f, s * 0.62f + flap * 0.4f, s * 0.2f, accent);
                spikeAt(c, -s * 0.62f, s * 0.18f + wave * 0.5f, -s * 0.42f, s * 0.55f, s * 0.16f, dark);
                scaleArcs(c, -s * 0.25f, -s * 0.18f, s * 1.1f, s * 0.42f, 0x553E2723, s);
                headX = s * 1.02f + lean; headY = -s * 0.48f;
                blobGrad(c, headX, headY, s * 0.48f, s * 0.36f, main);
                blob(c, headX + s * 0.38f, headY + s * 0.1f, s * 0.3f, s * 0.2f, accent);
                for (int i = 0; i < 3; i++)
                    spikeAt(c, headX - s * 0.34f + i * s * 0.2f, headY - s * 0.28f, -s * 0.3f, -s * 0.42f, s * 0.1f, third);
                eyeAt(c, headX + s * 0.08f, headY - s * 0.12f, s * 0.13f, iris, blink, outline, s);
                strokeCurve(c, headX + s * 0.55f, headY + s * 0.16f, headX + s * 0.95f, headY + s * 0.3f, headX + s * 1.15f, headY + s * 0.05f, headX + s * 1.05f, headY - s * 0.22f + wave * 0.5f, s * 0.04f, third);
                strokeCurve(c, headX + s * 0.5f, headY + s * 0.28f, headX + s * 0.85f, headY + s * 0.55f, headX + s * 1.05f, headY + s * 0.42f, headX + s * 0.95f, headY + s * 0.2f + wave * 0.5f, s * 0.04f, accent);
                spikeAt(c, headX + s * 0.5f, headY + s * 0.22f, s * 0.02f, s * 0.2f, s * 0.05f, Color.WHITE);
                blob(c, -s * 0.2f, s * 0.72f, s * 0.5f, s * 0.09f, 0x664FC3F7);
                blob(c, s * 0.55f, s * 0.82f, s * 0.38f, s * 0.08f, 0x664FC3F7);
                break; }
            case 10: { // Golem : roche angulaire, cœur cristal, bras massifs
                int rock = shiftHue(main, 0, 0.45f, 0.85f), rockDark = shiftHue(main, 0, 0.5f, 0.55f);
                // Bras lointain + jambe lointaine
                strokeCurve(c, -s * 0.55f, -s * 0.42f, -s * 1.05f, -s * 0.1f, -s * 1.12f, s * 0.35f, -s * 1.05f, s * 0.62f, s * 0.42f, rockDark);
                blob(c, -s * 1.05f, s * 0.72f, s * 0.3f, s * 0.26f, rockDark);
                blob(c, -s * 0.42f, s * 0.62f, s * 0.3f, s * 0.34f, rockDark);
                blob(c, -s * 0.42f, s * 0.92f, s * 0.34f, s * 0.13f, rockDark);
                // Torse polygonal
                Path torso = new Path();
                float[][] tp = {{-s * 0.72f, -s * 0.62f}, {s * 0.55f + lean, -s * 0.72f}, {s * 0.78f + lean, -s * 0.05f},
                        {s * 0.45f, s * 0.52f}, {-s * 0.38f, s * 0.55f}, {-s * 0.78f, s * 0.05f}};
                torso.moveTo(tp[0][0] * u(), tp[0][1] * u());
                for (int i = 1; i < tp.length; i++) torso.lineTo(tp[i][0] * u(), tp[i][1] * u());
                torso.close();
                paint.setShader(new LinearGradient(0, -s * 0.75f * u(), 0, s * 0.6f * u(),
                        shiftHue(rock, 0, 1f, 1.25f), rockDark, Shader.TileMode.CLAMP));
                c.drawPath(torso, paint); paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.4f, s * 0.045f * u())); paint.setColor(outline);
                c.drawPath(torso, paint);
                // Fissures lumineuses
                paint.setColor(third); paint.setStrokeWidth(Math.max(1.2f, s * 0.035f * u()));
                Path crack = new Path();
                crack.moveTo((-s * 0.5f) * u(), (-s * 0.45f) * u()); crack.lineTo((-s * 0.22f) * u(), (-s * 0.12f) * u());
                crack.lineTo((-s * 0.38f) * u(), (s * 0.22f) * u()); crack.lineTo((-s * 0.12f) * u(), (s * 0.45f) * u());
                c.drawPath(crack, paint);
                Path crack2 = new Path();
                crack2.moveTo((s * 0.55f + lean) * u(), (-s * 0.5f) * u()); crack2.lineTo((s * 0.32f) * u(), (-s * 0.18f) * u());
                crack2.lineTo((s * 0.5f) * u(), (s * 0.15f) * u());
                c.drawPath(crack2, paint);
                paint.setStyle(Paint.Style.FILL);
                // Cœur cristal pulsant
                float pulse = calmMode() ? 1f : 1f + (float) Math.sin(ph * 2) * 0.12f;
                spikeAt(c, s * 0.05f + lean * 0.5f, -s * 0.32f * pulse, 0, s * 0.62f * pulse, s * 0.2f * pulse, third);
                blob(c, s * 0.05f + lean * 0.5f, -s * 0.02f, s * 0.1f * pulse, s * 0.14f * pulse, Color.WHITE);
                // Épaules rocheuses + cristaux
                blob(c, -s * 0.72f, -s * 0.62f, s * 0.34f, s * 0.3f, rock);
                blob(c, s * 0.62f + lean, -s * 0.66f, s * 0.36f, s * 0.32f, rock);
                spikeAt(c, -s * 0.78f, -s * 0.82f, -s * 0.22f, -s * 0.48f, s * 0.13f, third);
                spikeAt(c, s * 0.7f + lean, -s * 0.88f, s * 0.2f, -s * 0.52f, s * 0.14f, accent);
                // Bras proche massif (levé en attaque)
                float armLift = pose == 7 ? -s * 0.55f : pose == 4 ? -s * 0.3f : 0;
                strokeCurve(c, s * 0.68f + lean, -s * 0.5f, s * 1.15f + lean, -s * 0.15f + armLift * 0.5f,
                        s * 1.22f + lean, s * 0.3f + armLift, s * 1.15f + lean, s * 0.58f + armLift, s * 0.46f, rock);
                blob(c, s * 1.15f + lean, s * 0.72f + armLift, s * 0.34f, s * 0.3f, rock);
                for (int i = 0; i < 3; i++) blob(c, s * (0.95f + i * 0.2f) + lean, s * 0.94f + armLift, s * 0.11f, s * 0.12f, rockDark);
                blob(c, s * 0.38f, s * 0.66f, s * 0.32f, s * 0.36f, rock);
                blob(c, s * 0.42f, s * 0.95f, s * 0.38f, s * 0.13f, rockDark);
                headX = s * 0.08f + lean; headY = -s * 1.08f;
                Path headP = new Path();
                headP.moveTo((headX - s * 0.34f) * u(), (headY + s * 0.3f) * u());
                headP.lineTo((headX - s * 0.4f) * u(), (headY - s * 0.22f) * u());
                headP.lineTo((headX - s * 0.1f) * u(), (headY - s * 0.42f) * u());
                headP.lineTo((headX + s * 0.34f) * u(), (headY - s * 0.3f) * u());
                headP.lineTo((headX + s * 0.42f) * u(), (headY + s * 0.18f) * u());
                headP.lineTo((headX + s * 0.15f) * u(), (headY + s * 0.38f) * u());
                headP.close(); paint.setColor(rock); c.drawPath(headP, paint);
                paint.setStyle(Paint.Style.STROKE); paint.setColor(outline); c.drawPath(headP, paint); paint.setStyle(Paint.Style.FILL);
                spikeAt(c, headX - s * 0.15f, headY - s * 0.38f, -s * 0.12f, -s * 0.42f, s * 0.1f, third);
                if (!blink) { blob(c, headX + s * 0.14f, headY - s * 0.05f, s * 0.09f, s * 0.11f, third);
                              blob(c, headX - s * 0.16f, headY - s * 0.05f, s * 0.07f, s * 0.09f, third); }
                else strokeCurve(c, headX, headY, headX + s * 0.14f, headY + s * 0.05f, headX + s * 0.2f, headY + s * 0.05f, headX + s * 0.28f, headY, s * 0.04f, outline);
                strokeCurve(c, headX - s * 0.05f, headY + s * 0.24f, headX + s * 0.12f, headY + s * 0.3f, headX + s * 0.24f, headY + s * 0.26f, headX + s * 0.34f, headY + s * 0.18f, s * 0.045f, outline);
                break; }
            default: { // 11 Félin ailé : oreilles, museau, ailes plume, queue touffue
                strokeCurve(c, -s * 0.8f, -s * 0.18f, -s * 1.4f, -s * 0.5f + wave, -s * 1.62f, -s * 0.05f + wave, -s * 1.45f, s * 0.3f, s * 0.16f, dark);
                blob(c, -s * 1.44f, s * 0.36f, s * 0.2f, s * 0.24f, third);
                drawWingOrganic(c, -s * 0.15f, -s * 0.5f, s * 0.95f, 2, flap * 0.8f, dark, outline, true);
                drawLegOrganic(c, -s * 0.52f, s * 0.2f, s * 0.88f, -legSwing, main, third, true);
                drawLegOrganic(c, s * 0.4f, s * 0.2f, s * 0.88f, legSwing, main, third, true);
                blobGrad(c, -s * 0.05f, -s * 0.14f, s * 0.9f, s * 0.46f, main);
                blob(c, s * 0.12f, s * 0.16f, s * 0.58f, s * 0.28f, accent);
                paint.setColor(dark); paint.setAlpha(140);
                for (int i = 0; i < 5; i++) blob(c, -s * 0.65f + i * s * 0.3f, -s * 0.2f, s * 0.055f, s * 0.24f, dark);
                paint.setAlpha(255);
                drawWingOrganic(c, s * 0.05f, -s * 0.52f, s * 1.02f, 2, flap, accent, outline, false);
                drawLegOrganic(c, -s * 0.32f, s * 0.28f, s * 0.9f, legSwing, main, third, false);
                drawLegOrganic(c, s * 0.6f, s * 0.28f, s * 0.9f, -legSwing, main, third, false);
                furSpikes(c, s * 0.55f, -s * 0.35f, s * 0.78f, s * 0.25f, 4, s * 0.3f, accent, s); // crinière poitrine
                headX = s * 1.05f + lean; headY = -s * 0.5f;
                blobGrad(c, headX, headY, s * 0.42f, s * 0.38f, main);
                spikeAt(c, headX - s * 0.26f, headY - s * 0.3f, -s * 0.12f, -s * 0.42f, s * 0.16f, dark); // oreilles
                spikeAt(c, headX + s * 0.14f, headY - s * 0.36f, s * 0.06f, -s * 0.44f, s * 0.15f, dark);
                blob(c, headX - s * 0.3f, headY - s * 0.52f, s * 0.07f, s * 0.12f, 0xFFF0ABFC);
                blob(c, headX + s * 0.18f, headY - s * 0.58f, s * 0.07f, s * 0.12f, 0xFFF0ABFC);
                blob(c, headX + s * 0.32f, headY + s * 0.14f, s * 0.28f, s * 0.2f, accent);
                blob(c, headX + s * 0.5f, headY + s * 0.04f, s * 0.09f, s * 0.07f, 0xFFEC407A);
                eyeAt(c, headX + s * 0.1f, headY - s * 0.12f, s * 0.13f, iris, blink, outline, s);
                strokeCurve(c, headX + s * 0.42f, headY + s * 0.18f, headX + s * 0.75f, headY + s * 0.12f, headX + s * 0.92f, headY + s * 0.16f, headX + s * 1.02f, headY + s * 0.1f, s * 0.025f, outline);
                strokeCurve(c, headX + s * 0.42f, headY + s * 0.24f, headX + s * 0.72f, headY + s * 0.3f, headX + s * 0.9f, headY + s * 0.34f, headX + s * 1.0f, headY + s * 0.36f, s * 0.025f, outline);
                spikeAt(c, headX + s * 0.42f, headY + s * 0.28f, s * 0.02f, s * 0.2f, s * 0.05f, Color.WHITE);
                break; }
            }
            // Variante : motifs supplémentaires lisibles
            if (variant == 1) {
                paint.setColor(third); paint.setAlpha(185);
                for (int i = 0; i < 5; i++) blob(c, -s * 0.6f + i * s * 0.3f, -s * 0.35f + (i % 2) * s * 0.3f, s * 0.09f, s * 0.13f, third);
                paint.setAlpha(255);
            } else if (variant == 3) {
                for (int i = 0; i < 4; i++)
                    spikeAt(c, -s * 0.55f + i * s * 0.38f, -s * 0.62f, s * 0.06f, -s * 0.36f, s * 0.09f, 0xFF80DEEA);
            } else if (variant == 2) {
                blob(c, s * 0.15f, s * 0.28f, s * 0.5f, s * 0.24f, 0x66FFFFFF);
            }
            if (pose == 3 || pose == 7) {
                int bc = elementColor(element);
                for (int i = 0; i < (calmMode() ? 5 : 12); i++) {
                    float dist = s * (0.55f + i * 0.16f);
                    float spread = (float) Math.sin(ph * 3 + i * 1.7) * s * (0.05f + i * 0.03f);
                    paint.setColor(i % 3 == 0 ? Color.WHITE : bc);
                    paint.setAlpha(Math.max(35, 220 - i * 15));
                    c.drawCircle((headX + dist) * u(), (headY + s * 0.12f + spread) * u(), s * (0.07f + i * 0.028f) * u(), paint);
                }
                paint.setAlpha(255);
            }
            if (pose == 5) {
                paint.setColor(0xFF90CAF9); paint.setTextSize(s * 0.42f * u()); paint.setFakeBoldText(true);
                c.drawText("Z", (headX + s * 0.4f) * u(), (headY - s * 0.55f) * u(), paint); paint.setFakeBoldText(false);
            }
            if (pose == 6) {
                paint.setColor(0xFFEC407A); paint.setTextSize(s * 0.4f * u());
                c.drawText("♥", (headX - s * 0.1f) * u(), (headY - s * 0.7f) * u(), paint);
            }
            if (form > 0) {
                paint.setColor(formColor); paint.setTextSize(s * 0.5f * u()); paint.setFakeBoldText(true);
                paint.setTextAlign(Paint.Align.CENTER);
                c.drawText(form == 1 ? "X" : form == 2 ? "Y" : "Z", 0, s * 0.2f * u(), paint);
                paint.setTextAlign(Paint.Align.LEFT); paint.setFakeBoldText(false);
            }
            paint.setShader(null); paint.setAlpha(255); paint.setStyle(Paint.Style.FILL);
            c.restore();
        }

        private void drawPerson(Canvas c, float cx, float cy, float size, JSONObject bot, boolean bubble) {
            // 34.0 : dresseur simulé représenté par son pet IA anime + emblème, plus de personnage géométrique.
            int seed34 = bot == null ? 7 : bot.optInt("avatar_seed", 7);
            float bob34 = calmMode() ? 0 : (float)Math.sin(System.currentTimeMillis()/420.0 + seed34) * size * 0.06f;
            drawAnime34(c, "pets", seed34, cx, cy - size * 0.1f + bob34, size * 2.15f);
            drawAnime34(c, "icons", bubble ? 6 : 3, cx + size * 0.72f, cy - size * 0.78f + bob34, size * 0.85f);
            if (true) return;
            int seed = bot == null ? 7 : bot.optInt("avatar_seed", 7);
            int[] skins = {0xFFFFCC99, 0xFFF1C27D, 0xFFE0AC69, 0xFFC68642, 0xFF8D5524};
            int[] hairs = {0xFF1E1B4B, 0xFF4C1D95, 0xFFFFCA28, 0xFFEF5350, 0xFF42A5F5, 0xFFAB47BC, 0xFF26A69A, 0xFFECEFF1};
            int skin = skins[Math.abs(seed) % skins.length];
            int hair = hairs[Math.abs(seed / 3) % hairs.length];
            int clothes = paletteColor(1 + Math.abs(seed / 5) % 12, 0xFF7C3AED);
            float t = calmMode() ? 0 : (System.currentTimeMillis() % 1600) / 1600f;
            float walk = calmMode() ? 0 : (float) Math.sin(t * Math.PI * 4 + seed) * size * 0.08f;
            float bob = calmMode() ? 0 : (float) Math.abs(Math.sin(t * Math.PI * 4 + seed)) * size * 0.05f;
            paint.setColor(0x3D000000);
            c.drawOval(new RectF((cx - size * 0.42f) * u(), (cy + size * 0.82f) * u(),
                    (cx + size * 0.42f) * u(), (cy + size * 1.02f) * u()), paint);
            // Jambes + chaussures
            strokeCurve(c, cx - size * 0.16f, cy + size * 0.42f, cx - size * 0.2f, cy + size * 0.62f,
                    cx - size * 0.18f + walk, cy + size * 0.78f, cx - size * 0.16f + walk, cy + size * 0.9f, size * 0.16f, 0xFF37474F);
            strokeCurve(c, cx + size * 0.16f, cy + size * 0.42f, cx + size * 0.2f, cy + size * 0.62f,
                    cx + size * 0.18f - walk, cy + size * 0.78f, cx + size * 0.16f - walk, cy + size * 0.9f, size * 0.16f, 0xFF37474F);
            // Corps / tenue
            paint.setColor(clothes);
            Path body = bezier(new float[][]{{cx - size * 0.34f, cy + size * 0.48f},
                    {cx - size * 0.42f, cy - size * 0.05f}, {cx - size * 0.22f, cy - size * 0.34f}, {cx, cy - size * 0.38f},
                    {cx + size * 0.28f, cy - size * 0.34f}, {cx + size * 0.42f, cy - size * 0.02f}, {cx + size * 0.34f, cy + size * 0.48f},
                    {cx + size * 0.12f, cy + size * 0.58f}, {cx - size * 0.14f, cy + size * 0.58f}, {cx - size * 0.34f, cy + size * 0.48f}});
            body.close(); c.drawPath(body, paint);
            paint.setColor(0xFFFFFFFF); paint.setAlpha(210);
            c.drawCircle(cx * u(), (cy + size * 0.08f) * u(), size * 0.13f * u(), paint);
            paint.setAlpha(255);
            // Bras
            strokeCurve(c, cx - size * 0.32f, cy - size * 0.18f, cx - size * 0.52f, cy + size * 0.05f,
                    cx - size * 0.5f - walk, cy + size * 0.3f, cx - size * 0.44f - walk, cy + size * 0.42f, size * 0.15f, clothes);
            strokeCurve(c, cx + size * 0.32f, cy - size * 0.18f, cx + size * 0.52f, cy + size * 0.05f,
                    cx + size * 0.5f + walk, cy + size * 0.3f, cx + size * 0.44f + walk, cy + size * 0.42f, size * 0.15f, clothes);
            paint.setColor(skin);
            c.drawCircle((cx - size * 0.44f - walk) * u(), (cy + size * 0.44f) * u(), size * 0.11f * u(), paint);
            c.drawCircle((cx + size * 0.44f + walk) * u(), (cy + size * 0.44f) * u(), size * 0.11f * u(), paint);
            // Tête
            float hy = cy - size * 0.72f - bob;
            paint.setColor(skin);
            c.drawCircle(cx * u(), hy * u(), size * 0.42f * u(), paint);
            // Cheveux / chapeau selon graine
            paint.setColor(hair);
            if (seed % 4 == 0) {
                c.drawArc(new RectF((cx - size * 0.46f) * u(), (hy - size * 0.48f) * u(),
                        (cx + size * 0.46f) * u(), (hy + size * 0.18f) * u()), 180, 180, true, paint);
                c.drawRect(new RectF((cx - size * 0.55f) * u(), (hy - size * 0.18f) * u(),
                        (cx + size * 0.55f) * u(), (hy - size * 0.02f) * u()), paint);
            } else {
                Path hairPath = bezier(new float[][]{{cx - size * 0.44f, hy + size * 0.05f},
                        {cx - size * 0.48f, hy - size * 0.42f}, {cx - size * 0.1f, hy - size * 0.58f}, {cx + size * 0.22f, hy - size * 0.5f},
                        {cx + size * 0.48f, hy - size * 0.34f}, {cx + size * 0.44f, hy + size * 0.08f}, {cx + size * 0.24f, hy - size * 0.12f},
                        {cx, hy + size * 0.02f}, {cx - size * 0.24f, hy - size * 0.14f}, {cx - size * 0.44f, hy + size * 0.05f}});
                hairPath.close(); c.drawPath(hairPath, paint);
            }
            // Visage
            paint.setColor(0xFF263238);
            c.drawCircle((cx - size * 0.15f) * u(), hy * u(), size * 0.045f * u(), paint);
            c.drawCircle((cx + size * 0.15f) * u(), hy * u(), size * 0.045f * u(), paint);
            strokeCurve(c, cx - size * 0.12f, hy + size * 0.16f, cx - size * 0.04f, hy + size * 0.26f,
                    cx + size * 0.06f, hy + size * 0.26f, cx + size * 0.13f, hy + size * 0.15f, size * 0.035f, 0xFF4C1D95);
            paint.setColor(0x55FF8A80);
            c.drawCircle((cx - size * 0.28f) * u(), (hy + size * 0.14f) * u(), size * 0.09f * u(), paint);
            c.drawCircle((cx + size * 0.28f) * u(), (hy + size * 0.14f) * u(), size * 0.09f * u(), paint);
            if (bubble && bot != null) {
                String line = trunc(bot.optString("dialogue", "Salut !"), 26);
                float bw = Math.max(22, line.length() * 1.55f);
                float bx = Math.max(2, Math.min(98 - bw, cx - bw / 2));
                float by = hy - size * 1.55f - 7;
                card(c, bx, by, bw, 7, 0xF2FFFFFF);
                paint.setColor(0xF2FFFFFF);
                Path tail = new Path();
                tail.moveTo((cx - 1.2f) * u(), (by + 7) * u());
                tail.lineTo(cx * u(), (by + 9.2f) * u());
                tail.lineTo((cx + 1.2f) * u(), (by + 7) * u());
                tail.close(); c.drawPath(tail, paint);
                textCenter(c, line, bx + bw / 2, by + 4.7f, 2.7f, 0xFF263238, true);
            }
        }
        private void drawTree(Canvas c, float x, float y, float s, int leafColor) {
            // 34.0 : arbre-maison / habitat forêt IA anime détouré.
            drawAnime34(c, "buildings", (leafColor == 0xFF22C55E) ? 5 : 15, x, y - s * 0.72f, s * 2.3f);
            if (true) return;
            strokeCurve(c, x, y, x - s * 0.08f, y - s * 0.45f, x + s * 0.05f, y - s * 0.7f, x, y - s * 0.95f, s * 0.16f, 0xFF4C1D95);
            paint.setColor(leafColor);
            c.drawCircle((x - s * 0.34f) * u(), (y - s * 1.05f) * u(), s * 0.42f * u(), paint);
            c.drawCircle((x + s * 0.34f) * u(), (y - s * 1.05f) * u(), s * 0.42f * u(), paint);
            c.drawCircle(x * u(), (y - s * 1.38f) * u(), s * 0.52f * u(), paint);
            paint.setColor(0x55FFFFFF);
            c.drawCircle((x - s * 0.18f) * u(), (y - s * 1.5f) * u(), s * 0.18f * u(), paint);
        }
        private void drawHabitatParcel(Canvas c, float cx, float cy, float w, JSONObject hab) {
            int e = hab.optInt("element"); int lvl = hab.optInt("level");
            // 22.0 habitat peint détouré (plus de socle géométrique).
            drawSpriteCell(c, "habitats", buildingSprite("", "habitat", e), cx, cy + w * 0.34f, w * 1.45f);
            if (lvl <= 0) {
                paint.setColor(0x66060A24);
                c.drawOval(new RectF((cx - w * 0.55f) * u(), (cy - w * 0.55f) * u(), (cx + w * 0.55f) * u(), (cy + w * 0.38f) * u()), paint);
                textCenter(c, "🔒", cx, cy + 1, 4.2f, Color.WHITE, true);
                textCenter(c, elementName(e) + " " + hab.optInt("buy_cost") + "🪙", cx, cy + w * 0.50f, 2.7f, Color.WHITE, true);
                return;
            }
            JSONArray ids = hab.optJSONArray("housed_ids");
            if (ids != null) {
                int shown = Math.min(3, ids.length());
                float tt = calmMode() ? 0 : (System.currentTimeMillis() % 5000) / 5000f;
                for (int i = 0; i < shown; i++) {
                    JSONObject d = dragonById(ids.optInt(i)); if (d == null) continue;
                    double a = tt * Math.PI * 2 + i * 1.7 + e;
                    float dx = cx + (float)Math.cos(a) * w * 0.28f;
                    float dy = cy - w * 0.05f + (float)Math.sin(a) * w * 0.08f + (i / 2) * w * 0.13f;
                    int savedPose = poseOverride; poseOverride = i % 3 == 0 ? 1 : 0;
                    drawDragonEx(c, dx, dy, w * 0.36f, speciesOf(d.optString("species")), d.optInt("stage"), i % 2 == 1, d);
                    poseOverride = savedPose;
                }
            }
            card(c, cx - w * 0.62f, cy + w * 0.34f, w * 1.24f, 4.4f, 0x9905030D);
            textCenterFit(c, elementName(e) + " Niv." + lvl + " " + hab.optInt("housed") + "/" + hab.optInt("capacity"),
                    cx, cy + w * 0.34f + 3.4f, 2.55f, Color.WHITE, true, w * 1.2f);
            if (hab.optLong("bank") > 0) {
                float bx = cx + w * 0.52f, by = cy - w * 0.55f;
                paint.setColor(0xFFFFC107); c.drawCircle(bx * u(), by * u(), 3.2f * u(), paint);
                textCenter(c, "🪙" + hab.optLong("bank"), bx, by + 5.4f, 2.6f, 0xFFFFE58A, true);
            }
        }
        private void touchScene(float x, float y, float w, float h, float sceneY, Runnable action) {
            float cx0 = 50, cy0 = sceneY + 43;
            float sx = cx0 + camX + (x - cx0) * camZoom;
            float sy = cy0 + camY + (y - cy0) * camZoom;
            sy = sceneY + (sy - sceneY) * 0.52f;
            touch(sx - w * camZoom / 2, sy - h * camZoom * 0.26f, w * camZoom, h * camZoom * 0.52f, action);
        }
        // ---------------------------------------------------------- 9.0 Main menu
        /** 20.0 Menu Summon Showcase : grande bannière hebdomadaire,
         *  duo Soleil/Lune ou Épée/Bouclier, taux, x1/x10, garantie,
         *  navigation claire sans superposition ni texte tronqué. */

        // ===== 21.0 direction artistique gacha anime fantasy sur TOUS les écrans =====
        // Ciel painterly saturé par écran, artwork IA en parallaxe, montagnes cel-shading
        // à contours, nuages, étoiles/particules, eau ondulante. Aucun fond plat.
        private void drawAnimeBackdrop(Canvas c, float w, float h) {
            // 28.0 fond peint calme et lisible, sans lignes de vitesse ni engrenages.
            long now=System.currentTimeMillis(); float t=calmMode()?0f:(now%60000)/1000f;
            String artName=(screen==SCR_BATTLE||screen==SCR_ADVENTURE||screen==SCR_TOWERS)?"battle"
                    :(screen==SCR_KINGDOM||screen==SCR_WORLD3D||screen==SCR_EXPLORE||screen==SCR_ISLANDS
                    ||screen==SCR_ROUTE||screen==SCR_THEMED||screen==SCR_KINGDOM16||screen==SCR_GUILD)?"kingdom":"battle";
            // 34.0 : fond nurserie pour élevage/œufs, arbre pour légende/titres.
            Bitmap art34 = null;
            if (screen==SCR_BREED||screen==SCR_EGGS||screen==SCR_DRAGONS||screen==SCR_INDEX||screen==SCR_EVO_INDEX) {
                anime34.setContext(getContext()); art34 = anime34.background("nursery");
            } else if (screen==SCR_TITLES||screen==SCR_GUILD||screen==SCR_MORE) {
                anime34.setContext(getContext()); art34 = anime34.background("tree");
            }
            Paint bg=new Paint(); bg.setShader(new LinearGradient(0,0,w,h,
                    new int[]{0xFF05030D,0xFF2A0754,0xFF071A33,0xFF3B0714},new float[]{0f,0.42f,0.74f,1f},Shader.TileMode.CLAMP));
            c.drawRect(0,0,w,h,bg);
            Bitmap art=art34!=null?art34:artBitmap(artName);
            if(art!=null){
                float scale=Math.max(w/art.getWidth(),h/art.getHeight())*1.10f;
                float dw=art.getWidth()*scale,dh=art.getHeight()*scale;
                float dx=(w-dw)/2f+(float)Math.sin(t*0.10f)*w*0.010f;
                float dy=(h-dh)/2f+(float)Math.cos(t*0.08f)*h*0.010f;
                Paint ap=new Paint(Paint.FILTER_BITMAP_FLAG); c.drawBitmap(art,null,new RectF(dx,dy,dx+dw,dy+dh),ap);
            }
            paint.setShader(null); paint.setColor(0x5205030D); c.drawRect(0,0,w,h,paint);
            drawAnimatedDecor39(c, -ox()/u(), 0, w/u(), h/u());
            paint.setStyle(Paint.Style.FILL); paint.setAlpha(255);
        }

        // ===== 21.0 fiche pet plein écran (clic carte Index/inventaire/équipe/élevage/trade/royaume) =====
        private void openPetDetailSpecies(String sid, List<String> ids) {
            detailSpeciesId = sid; detailDragonId = -1; detailStage = -1;
            detailReturnScreen = screen; detailReturnScroll = scroll;
            detailListIds.clear(); if (ids != null) detailListIds.addAll(ids);
            detailListDragons = false; selectedSpecies = sid;
            screen = SCR_PET_DETAIL; scroll = 0; invalidate();
        }
        private void openPetDetailDragon(int did, List<String> ids) {
            JSONObject d = dragonById(did); if (d == null) return;
            detailDragonId = did; detailSpeciesId = d.optString("species"); detailStage = -1;
            detailReturnScreen = screen; detailReturnScroll = scroll;
            detailListIds.clear(); if (ids != null) detailListIds.addAll(ids);
            detailListDragons = true; selectedDragon = did;
            screen = SCR_PET_DETAIL; scroll = 0; invalidate();
        }
        private void detailStep(int dir) {
            if (detailListIds.isEmpty()) return;
            String cur = detailListDragons ? String.valueOf(detailDragonId) : detailSpeciesId;
            int idx = detailListIds.indexOf(cur);
            if (idx < 0) idx = 0;
            idx = (idx + dir + detailListIds.size()) % detailListIds.size();
            detailStage = -1;
            if (detailListDragons) {
                try { detailDragonId = Integer.parseInt(detailListIds.get(idx)); } catch (Throwable e) { return; }
                JSONObject d = dragonById(detailDragonId);
                if (d != null) { detailSpeciesId = d.optString("species"); selectedDragon = detailDragonId; }
            } else { detailSpeciesId = detailListIds.get(idx); selectedSpecies = detailSpeciesId; }
            scroll = 0; invalidate();
        }
        // 29 : 10 paliers de croissance façon Monster Legends / Dragon City.
        // La nourriture monte le niveau (moteur : feed +XP, niv. max 50) ;
        // chaque palier révèle une forme plus grande + une compétence.
        // Les paliers futurs restent en silhouette mystère « ? » jusqu'à
        // leur niveau : aucune révélation en touchant la case.
        private static final String[] STAGE10_NAMES = {"Œuf", "Bébé", "Enfant", "Jeune",
                "Adolescent", "Adulte", "Alpha", "Ancien", "Légendaire", "Transcendant"};
        private static final int[] STAGE10_LEVEL = {1, 4, 10, 15, 20, 25, 30, 35, 42, 50};
        private int growthStage10(JSONObject d) {
            if (d == null) return -1;
            int lvl = d.optInt("level", 1), g = 0;
            for (int i = 0; i < 10; i++) if (lvl >= STAGE10_LEVEL[i]) g = i;
            // Le stade moteur (0 bébé / 1 jeune / 2 adulte) ne peut pas
            // dépasser le palier visuel : on prend le plus avancé des deux,
            // borné, sans jamais écrire dans la sauvegarde.
            return Math.max(g, Math.min(5, d.optInt("stage") * 2 + 1));
        }
        private String stageSkill10(JSONObject sp, int si) {
            String[] unlock = {"Éclosion", "Attaque de base", "Compétence élémentaire",
                    "Attaque spéciale", "Aura élémentaire", "Ultime", "Compétence Alpha",
                    "Passif Ancien", "Compétence légendaire", "Transcendance"};
            String skill = sp == null ? "" : sp.optString("skill");
            return unlock[Math.max(0, Math.min(9, si))]
                    + (si >= 2 && !skill.isEmpty() ? " : " + skill : "");
        }

        // 37 héros chibi armuré original (codes des images : grosse armure,
        // contour épais, un accent lumineux, arme énorme, ombre au sol).
        private void drawArmor37(Canvas c, float cx, float cy, float size, int element, int stage, float yaw) {
            // 41 effet IA détouré seulement, aucun héros géométrique.
            if (stage >= 6) drawFx40(c, element + stage, cx, cy - size * 0.55f, size * 0.9f, 180);
        }
        private long[] feedPreview37(JSONObject d, int count, boolean untilStage) {
            int level = d.optInt("level",1), xp = d.optInt("xp"), stage = d.optInt("stage");
            int[] need = {4,8,14,22,32,44,58,75};
            int target = stage < 8 ? need[stage] : 100;
            int meals = count; long cost = 0;
            if (untilStage) {
                meals = 0; int l = level, x = xp;
                while (l < target && meals < 5000) { meals++; x += 30; // 43 exact, même calcul que le moteur
                    while (l < 100 && x >= 40 + l*35) { x -= 40 + l*35; l++; } }
                if (meals == 0) meals = 1;
            }
            int l = level, x = xp;
            for (int i = 0; i < meals; i++) { cost += 10 + l*8L; x += 30;
                while (l < 100 && x >= 40 + l*35) { x -= 40 + l*35; l++; } }
            return new long[]{meals, cost, l};
        }
        private float drawPetDetail(Canvas c, float y) {
            JSONObject sp = speciesOf(detailSpeciesId);
            JSONObject d = detailDragonId > 0 ? dragonById(detailDragonId)
                    : ownedDragonForSpecies(detailSpeciesId);
            if (sp == null || !sp.has("id")) { textCenter(c, "Pet introuvable", 50, y + 10, 4.5f, Color.WHITE, true); return y + 20; }
            int revealLimit = d != null ? Math.min(8, d.optInt("stage"))
                    : (sp.optBoolean("discovered") ? 4 : -1);
            int stage = detailStage >= 0 ? Math.min(8, detailStage)
                    : Math.max(0, revealLimit);
            boolean mystery = stage > revealLimit;
            String[] stageNames = STAGE10_NAMES;
            // Barre retour / précédent / suivant (position liste conservée au retour)
            button(c, 2, y, 16, 8.5f, "◀ Retour", 0xFF6D28D9, () -> {
                screen = detailReturnScreen; scroll = detailReturnScroll; invalidate(); });
            String cur = detailListDragons ? String.valueOf(detailDragonId) : detailSpeciesId;
            int pos = detailListIds.indexOf(cur);
            button(c, 78, y, 9, 8.5f, "◀", 0xFF3949AB, () -> detailStep(-1));
            button(c, 88, y, 10, 8.5f, "▶", 0xFF3949AB, () -> detailStep(1));
            if (pos >= 0) textCenter(c, (pos + 1) + " / " + detailListIds.size(), 50, y + 6, 3.6f, 0xFFFFE58A, true);
            y += 10.5f;
            // GRAND artwork animé : majorité de l'écran, représentatif du pet
            float artW = 64, artH = 38;
            card(c, 2, y, artW, artH, rarityColor(sp.optInt("rarity")));
            drawAnime41Cover(c, stage >= 6 ? "summon" : "village", 3, y + 1, artW - 2, artH - 2); // 41 décor IA simple -> gacha
            pushGLClip(2.5f, y + 0.5f, artW - 1, artH - 1);
            nextSilhouette = mystery || (!sp.optBoolean("discovered") && d == null);
            // Taille croissante par palier : le pet grandit vraiment à l'écran.
            float petSize37 = 13f + stage * 1.55f;
            // 49 rotation réelle : les 8 vues IA du même pet défilent au
            // toucher/glisser, plus d'écrasement horizontal simulé.
            int view49 = Math.floorMod(Math.round(petYaw37 / (float) (Math.PI / 4)), 8);
            int visual49 = d != null ? petArt48(d)
                    : Math.floorMod(sp.optInt("visual_seed", sp.optInt("seed", 1)) * 31
                            + bodyPlanOf(sp) * 7 + sp.optInt("element") * 13, 64);
            // 50 pose IA choisie (attaque/joie/sommeil/repas) ou rotation 8 vues.
            boolean turnOk49 = !mystery && (pose50Detail >= 0
                    ? drawPose50(c, visual49, stage, pose50Detail,
                            2 + artW / 2f, y + artH - 4.5f, petSize37 * 1.55f,
                            d != null && d.optBoolean("shiny")
                                    ? Facet50.shinyTint() : null)
                    : drawTurn49(c, visual49, stage, view49,
                            2 + artW / 2f, y + artH - 4.5f, petSize37 * 1.55f,
                            d != null && d.optBoolean("shiny")));
            if (!turnOk49)
                drawDragonEx(c, 2 + artW / 2f, y + artH / 2f + 1, petSize37, sp, stage, false, d);
            // 41 aucun héros/armure géométrique par-dessus le pet.
            popGLClip();
            touch(2, y, artW, artH - 5, () -> { petYaw37 += (float) (Math.PI / 4);
                if (petYaw37 >= Math.PI * 2f) petYaw37 -= (float) (Math.PI * 2);
                invalidate(); }); // 49 vue suivante des 8 facettes
            if (mystery) textCenter(c, "?", 2 + artW / 2f, y + artH / 2f + 3, 9f, 0xFFFFE58A, true);
            textCenterFit(c, mystery
                            ? "Forme mystère ? • nourris-le pour l'atteindre"
                            : "Forme " + (stage + 1) + "/9 • " + stageNames[Math.min(9, stage + 1)]
                              + (pose50Detail >= 0
                                    ? " • pose " + Facet50.POSE_NAMES[pose50Detail]
                                    : " • vue " + Turn49.VIEW_NAMES[Math.floorMod(
                                            Math.round(petYaw37 / (float) (Math.PI / 4)), 8)]
                                      + " (touche le pet : 8 vues de tous les côtés)")
                              + " • " + stageSkill10(sp, stage),
                    2 + artW / 2f, y + artH - 2.2f, 3.4f, 0xFFFFE58A, true, artW - 4);
            // Panneau identité à droite
            float px = 68, pw = 30;
            card(c, px, y, pw, artH, 0xE60A0618);
            String nm = d != null && !d.optString("name").isEmpty() ? d.optString("name") : sp.optString("name");
            textCenterFit(c, nm, px + pw / 2, y + 6, 5.0f, Color.WHITE, true, pw - 3);
            textCenterFit(c, sp.optString("name"), px + pw / 2, y + 10.5f, 3.2f, 0xFF67E8F9, false, pw - 3);
            StringBuilder stars = new StringBuilder();
            for (int i = 0; i <= sp.optInt("rarity"); i++) stars.append("★");
            textCenter(c, stars.toString(), px + pw / 2, y + 15, 3.8f, 0xFFFFD54F, true);
            textCenterFit(c, sp.optString("rarity_name") + " • " + elementName(sp.optInt("element"))
                    + (sp.optInt("element2", -1) >= 0 ? " + " + elementName(sp.optInt("element2")) : ""),
                    px + pw / 2, y + 19.5f, 3.4f, Color.WHITE, true, pw - 3);
            textCenterFit(c, "👑 " + sp.optString("main_title"), px + pw / 2, y + 24, 3.4f, 0xFFFFD166, true, pw - 3);
            textCenterFit(c, titlesText(sp, 4), px + pw / 2, y + 28, 2.8f, 0xFFFFE58A, false, pw - 3);
            textCenterFit(c, d != null ? "Niv." + d.optInt("level") + " • Puiss. " + d.optInt("power")
                    + " • " + multText(d.optInt("multiplier_x100", 100))
                    : (sp.optBoolean("discovered") ? "Découvert, pas encore possédé" : "Pas encore découvert"),
                    px + pw / 2, y + 32.5f, 3.2f, 0xFF67E8F9, true, pw - 3);
            y += artH + 2.5f;
            // 50 poses IA du pet : attaque, joie, sommeil, repas/caresse.
            String[] poseLabels50 = {"⚔️ Attaque", "😊 Joie", "😴 Sommeil", "🍖 Repas"};
            for (int i = 0; i < 4; i++) {
                final int pose = i;
                button(c, 3 + i * 24, y, 22.5f, 9, poseLabels50[i],
                        pose50Detail == i ? 0xFFAD1457 : 0xFF312E81, () -> {
                            pose50Detail = pose50Detail == pose ? -1 : pose;
                            invalidate();
                        });
            }
            y += 11.5f;
            // Stats + compétences
            card(c, 2, y, 96, 17, 0xE61B4D3E);
            text(c, "PV " + sp.optInt("hp") + "   ATQ " + sp.optInt("atk") + "   DÉF " + sp.optInt("def")
                    + "   VIT " + sp.optInt("spd") + "   Total " + sp.optInt("total"), 5, y + 6, 4.0f, 0xFFFFE58A, true);
            text(c, "ATQ spé. " + sp.optInt("sp_atk") + "   DÉF spé. " + sp.optInt("sp_def")
                    + "   Préc. " + sp.optInt("acc") + "   Esquive " + sp.optInt("eva") + "   Crit. " + sp.optInt("crit"),
                    5, y + 11.5f, 3.6f, Color.WHITE, false);
            String skill = sp.optString("skill");
            if (skill.isEmpty()) skill = "Attaque " + elementName(sp.optInt("element")) + " • aura élémentaire • charge animée en combat";
            text(c, trunc("✨ Compétences : " + skill + "   •   Faiblesse : " + sp.optString("weakness"), 96),
                    5, y + 16, 3.4f, 0xFF67E8F9, false);
            y += 19.5f;
            text(c, "🌿 Formes par nourriture — 9 formes, futures en silhouette mystère ?",
                    3, y + 4.5f, 3.8f, Color.WHITE, true);
            y += 7;
            int[] evoNeed37 = {1,4,8,14,22,32,44,58,75};
            for (int si = 0; si < 9; si++) {
                final int fsi = si;
                float sx = 2 + si * 10.7f;
                card(c, sx, y, 10.2f, 15, si == stage ? 0xFFAD1457 : 0xE6173F2C);
                pushGLClip(sx, y, 10.2f, 10.5f);
                boolean lockedStage = si > revealLimit;
                nextSilhouette = lockedStage || (!sp.optBoolean("discovered") && d == null);
                drawDragonEx(c, sx + 5.1f, y + 5.6f, 2.1f + si * 0.42f, sp, si, false, d);
                popGLClip();
                if (lockedStage) textCenter(c, "?", sx + 5.1f, y + 7.2f, 4.6f, 0xFFFFE58A, true);
                textCenterFit(c, lockedStage ? "Niv." + evoNeed37[si] : stageNames[si + 1],
                        sx + 5.1f, y + 13.2f, 2.3f, lockedStage ? 0xFFD8B4FE : Color.WHITE, true, 10.4f);
                touch(sx, y, 10.2f, 15, () -> { detailStage = fsi; scroll = 0; invalidate(); });
            }
            y += 17.5f;
            // 38 arbre d'évolution plein écran + écran développement (images Pierre)
            button(c, 3, y, 30, 9, "🌿 Évolutions", 0xFF065F46, () -> {
                evo38Stage = Math.max(0, Math.min(8, stage)); scroll = 0;
                screen = SCR_EVO_TREE38; invalidate(); });
            button(c, 35, y, 30, 9, "⬆️ Développer", 0xFF155E75, () -> {
                dev38Tab = 0; scroll = 0; screen = SCR_DEVELOP38; invalidate(); });
            button(c, 67, y, 30, 9, d == null ? "🥚 Obtenir" : "🍖 Nourrir → évolution", 0xFFEF6C00, () -> {
                if (d != null) command("feed_batch", extra("dragon_id", d.optInt("id"), "until_stage", 1), true);
                else goScreen(SCR_EGGS, "Œufs (Index)", "Obtiens ce pet…", "🥚"); });
            y += 11.5f;
            if (d != null) {
                int needLvl = d.optInt("evolve_required_level", -1);
                text(c, needLvl > 0
                        ? "🍖 Nourris-le : évolution automatique au niveau " + needLvl
                          + " (pas ton niveau, pas le royaume)"
                        : "🍖 Forme finale atteinte — nourris-le pour encore monter",
                        3, y + 4, 3.6f, 0xFFFFE58A, true);
                y += 7;
                y += 1;
            }
            text(c, trunc("Origine : " + sp.optString("origin") + " • " + sp.optString("archetype_name")
                    + " • " + sp.optString("era_name"), 100), 3, y + 4, 3.4f, 0xFFD8B4FE, false);
            y += 7;
            // 22.0 fiche complète : valeur, généalogie, équipe, habitat, actions
            card(c, 2, y, 96, 15, 0xE60A0618);
            String parents = "—";
            if (d != null && (d.optInt("parent_a", -1) > 0 || d.optInt("parent_b", -1) > 0)) {
                JSONObject pa = dragonById(d.optInt("parent_a")), pb = dragonById(d.optInt("parent_b"));
                parents = (pa == null ? "?" : pa.optString("name")) + " × " + (pb == null ? "?" : pb.optString("name"))
                        + " • génération " + d.optInt("generation");
            }
            text(c, trunc("💎 Valeur trade " + (d == null ? sp.optInt("trade_value") : d.optInt("trade_value"))
                    + " • Équipe " + (d != null && d.optInt("deck_slot", -1) >= 0 ? "slot " + (d.optInt("deck_slot") + 1) : "non")
                    + " • Habitat " + (d != null && d.optInt("habitat", -1) >= 0 ? elementName(d.optInt("habitat")) : "réserve")
                    + (d != null && d.optBoolean("shiny") ? " • ✨ SHINY" : "")
                    + (d != null && d.optInt("size_tier") > 0 ? " • 🦣 GÉANT" : ""), 100), 5, y + 6, 3.6f, 0xFFFFE58A, true);
            text(c, trunc("🌳 Généalogie : " + parents
                    + (d == null ? "" : " • lien " + d.optInt("bond") + " • revenus " + d.optInt("income_min") + "/min"), 100),
                    5, y + 11.5f, 3.4f, 0xFF67E8F9, false);
            y += 17.5f;
            // 37 Équipe/Habitat/Élevage/Trade vivent dans Pets (registre).
            final String sid = sp.optString("id");
            if (d == null) button(c, 8, y, 84, 9, "🧩 Débloquer cette race secrète/peu connue — fragments ("
                    + fragSpecies(sid) + "+" + fragUniversal() + " / " + sp.optInt("fragment_cost") + ")",
                    0xFF8E24AA, () -> command("summon_species", extra("species", sid), true));
            return y + 13;
        }


        // ---- 38 arbre d'évolution plein écran (codes des images de Pierre,
        // style original : colonnes de stades, branches, chemins lumineux,
        // fiche forme stats/compétences, co-évolution A + B, aucun nom copié)
        private JSONObject coEvoPartner38(JSONObject d) {
            JSONArray ds = arr("dragons"); JSONObject first = null;
            for (int i = 0; i < ds.length(); i++) {
                JSONObject o = ds.optJSONObject(i);
                if (o == null || (d != null && o.optInt("id") == d.optInt("id"))) continue;
                if (first == null) first = o;
                if (o.optInt("id") == coEvo38Partner) return o;
            }
            return first;
        }
        private float drawEvoTree38(Canvas c, float y) {
            JSONObject sp = speciesOf(detailSpeciesId);
            JSONObject d = detailDragonId > 0 ? dragonById(detailDragonId)
                    : ownedDragonForSpecies(detailSpeciesId);
            if (sp == null) { textCenter(c, "Pet introuvable", 50, y + 10, 4.5f, Color.WHITE, true); return y + 20; }
            int reveal = d != null ? Math.min(8, d.optInt("stage")) : (sp.optBoolean("discovered") ? 4 : -1);
            String[] cols = {"Bébé","Enfant","Jeune","Ado","Adulte","Alpha","Ancien","Légend.","Transc."};
            String[] branches = {"Voie principale","Voie élémentaire","Voie secrète"};
            int[] need = {1,4,8,14,22,32,44,58,75};
            button(c, 2, y, 20, 8.5f, "◀ Fiche pet", 0xFF6D28D9, () -> { screen = SCR_PET_DETAIL; scroll = 0; invalidate(); });
            button(c, 78, y, 20, 8.5f, "🐉 Choisir pet", 0xFF3949AB,
                    () -> openPick44("dev", SCR_DEVELOP38));
            textCenterFit(c, "🌿 Arbre d'évolution — " + sp.optString("name"), 58, y + 6, 4.6f, Color.WHITE, true, 72);
            y += 11;
            // 39 lignée IA originale simple -> superbe (9 stades, même famille).
            for (int si = 0; si < 9; si++) {
                Bitmap eb = anime39Bitmap("evo", si); if (eb == null) continue;
                float ex = 4 + si * 10.4f, es = 6.5f + si * 0.55f;
                paint.setAlpha(si > reveal ? 70 : 255); paint.setShader(null);
                drawContain43(c, eb, ex + 5, y + 5, es, es); // 43 contain
            }
            paint.setAlpha(255); y += 11;
            float colW = 10.4f, x0 = 3f, nodeH = 13.5f, rowGap = 16.5f;
            // en-têtes de colonnes (stades)
            for (int si = 0; si < 9; si++) {
                card(c, x0 + si * colW, y, colW - 0.8f, 6.5f,
                        si == evo38Stage ? 0xFFAD1457 : 0xE6312E81);
                textCenterFit(c, cols[si], x0 + si * colW + colW / 2 - 0.4f, y + 4.6f, 2.5f,
                        Color.WHITE, true, colW - 1);
            }
            float treeY = y + 8.5f;
            // chemins lumineux entre nœuds (branches)
            paint.setStrokeWidth(Math.max(2f, 0.28f * u()));
            for (int b = 0; b < 3; b++) for (int si = 0; si < 8; si++) {
                float ax = x0 + si * colW + colW - 0.8f, ay = treeY + b * rowGap + nodeH / 2;
                float bx = x0 + (si + 1) * colW, by = treeY + b * rowGap + nodeH / 2;
                paint.setColor(si < reveal ? 0xFF22D3EE : 0x66475569);
                c.drawLine(ax * u(), ay * u(), bx * u(), by * u(), paint);
                // embranchement vertical vers la voie suivante
                if (b < 2 && si % 3 == 1) {
                    paint.setColor(0x885B21B6);
                    c.drawLine((bx - 0.4f) * u(), by * u(), (bx - 0.4f) * u(),
                            (treeY + (b + 1) * rowGap + nodeH / 2) * u(), paint);
                }
            }
            paint.setStrokeWidth(1f);
            for (int b = 0; b < 3; b++) for (int si = 0; si < 9; si++) {
                final int fsi = si, fb = b;
                float nx = x0 + si * colW, ny = treeY + b * rowGap;
                boolean locked = si > reveal, sel = si == evo38Stage && b == evo38Branch;
                card(c, nx, ny, colW - 0.8f, nodeH, sel ? 0xFFAD1457 : locked ? 0xE61E293B : 0xE6173F2C);
                pushGLClip(nx, ny, colW - 0.8f, 10.2f);
                nextSilhouette = locked;
                drawDragonEx(c, nx + colW / 2 - 0.4f, ny + 5.4f, 1.9f + si * 0.38f, sp, si, false, d);
                popGLClip();
                if (locked) textCenter(c, "?", nx + colW / 2 - 0.4f, ny + 7, 4.4f, 0xFFFFE58A, true);
                textCenterFit(c, locked ? "Niv." + need[si] : cols[si], nx + colW / 2 - 0.4f,
                        ny + nodeH - 1.2f, 2.2f, locked ? 0xFFD8B4FE : Color.WHITE, true, colW - 1);
                touch(nx, ny, colW - 0.8f, nodeH, () -> { evo38Stage = fsi; evo38Branch = fb; invalidate(); });
            }
            y = treeY + 3 * rowGap + 2;
            // fiche forme sélectionnée : stats de base + compétences
            int si = evo38Stage; boolean locked = si > reveal;
            float mult = 1f + si * 0.45f + evo38Branch * 0.12f;
            card(c, 2, y, 96, 30, 0xE60A2E3E);
            text(c, (locked ? "Forme mystère ?" : sp.optString("name") + " — " + cols[si])
                    + "  •  " + branches[evo38Branch] + "  •  " + elementName(sp.optInt("element"))
                    + "  •  niveau requis " + need[si], 5, y + 6, 4.0f, 0xFF67E8F9, true);
            String[] statNames = {"PHY (PV)", "STR (ATQ)", "TEN (DÉF)", "DEX (VIT)"};
            int[] statVals = {(int) (sp.optInt("hp") * mult / 4), (int) (sp.optInt("atk") * mult),
                    (int) (sp.optInt("def") * mult), (int) (sp.optInt("spd") * mult)};
            for (int i = 0; i < 4; i++) {
                float sy = y + 11 + i * 4.6f;
                text(c, statNames[i], 5, sy, 3.2f, Color.WHITE, true);
                bar(c, 24, sy - 3.2f, 26, 3.4f, Math.min(1f, statVals[i] / 220f), 0xFF22D3EE);
                text(c, String.valueOf(statVals[i]), 52, sy, 3.2f, 0xFFFFE58A, true);
            }
            text(c, "✨ Compétences", 62, y + 11, 3.4f, Color.WHITE, true);
            String[] skills = {"Base", "Élémentaire", "Spéciale", "Ultime"};
            for (int i = 0; i < 4; i++) {
                float sx = 62 + i * 9f;
                card(c, sx, y + 13.5f, 8.2f, 9, i <= si / 2 ? 0xFF6D28D9 : 0xE6334155);
                textCenter(c, i <= si / 2 ? "✨" : "🔒", sx + 4.1f, y + 19.5f, 4.2f, Color.WHITE, true);
                textCenterFit(c, skills[i], sx + 4.1f, y + 21.6f, 2.0f, Color.WHITE, true, 8.4f);
            }
            text(c, trunc(stageSkill10(sp, si + 1), 44), 62, y + 27.5f, 2.9f, 0xFFA7F3D0, false);
            y += 32.5f;
            // co-évolution : deux pets ensemble, aucun pet perdu
            JSONObject partner = coEvoPartner38(d);
            card(c, 2, y, 96, 17, 0xE62A1245);
            text(c, "💞 Co-évolution — deux pets ensemble (aucun pet perdu)", 5, y + 6, 3.8f, 0xFFF9A8D4, true);
            String aName = d == null ? sp.optString("name") : d.optString("name");
            String bName = partner == null ? "aucun partenaire" : partner.optString("name")
                    + " Niv." + partner.optInt("level");
            textCenterFit(c, aName + "  +  " + bName + "  =  forme co-évoluée (lien + puissance)",
                    50, y + 11.5f, 3.6f, Color.WHITE, true, 92);
            y += 19.5f;
            if (d != null && partner != null) {
                final int aid = d.optInt("id"), bid = partner.optInt("id");
                button(c, 3, y, 30, 9, "🔀 Changer partenaire", 0xFF3949AB, () -> {
                    JSONArray ds = arr("dragons"); boolean seen = false; int next = -1, first = -1;
                    for (int i = 0; i < ds.length(); i++) { JSONObject o = ds.optJSONObject(i);
                        if (o == null || o.optInt("id") == aid) continue;
                        if (first < 0) first = o.optInt("id");
                        if (seen) { next = o.optInt("id"); break; }
                        if (o.optInt("id") == bid) seen = true; }
                    coEvo38Partner = next > 0 ? next : first; invalidate(); });
                button(c, 35, y, 30, 9, "💞 Co-évoluer", 0xFFAD1457, () ->
                        command("coevolve38", extra("a", aid, "b", bid), true));
                button(c, 67, y, 30, 9, "🍖 Nourrir → évolution", 0xFFEF6C00, () ->
                        command("feed_batch", extra("dragon_id", aid, "until_stage", 1), true));
                y += 11.5f;
            } else {
                text(c, "Possède ce pet et un deuxième pet niveau 8+ pour co-évoluer.", 5, y + 5, 3.4f, 0xFFD8B4FE, false);
                y += 9;
            }
            return y + 4;
        }
        // ---- 38 développement du pet : liste gauche, grand pet centre,
        // stats droite, onglets Niveau/Potentiel/Percée/Éveil, compétences.
        private float drawDevelop38(Canvas c, float y) {
            JSONObject sp = speciesOf(detailSpeciesId);
            JSONObject d = detailDragonId > 0 ? dragonById(detailDragonId)
                    : ownedDragonForSpecies(detailSpeciesId);
            if (sp == null) { textCenter(c, "Pet introuvable", 50, y + 10, 4.5f, Color.WHITE, true); return y + 20; }
            button(c, 2, y, 20, 8.5f, "◀ Fiche pet", 0xFF6D28D9, () -> { screen = SCR_PET_DETAIL; scroll = 0; invalidate(); });
            textCenterFit(c, "⬆️ Développement — " + (d == null ? sp.optString("name") : d.optString("name")),
                    58, y + 6, 4.6f, Color.WHITE, true, 72);
            y += 11;
            float top = y, H = 62;
            // liste gauche des pets possédés
            JSONArray ds = arr("dragons");
            int per = 6, pages = Math.max(1, (ds.length() + per - 1) / per);
            dev38Page = Math.max(0, Math.min(pages - 1, dev38Page));
            for (int i = 0; i < per; i++) {
                int idx = dev38Page * per + i; if (idx >= ds.length()) break;
                JSONObject o = ds.optJSONObject(idx); if (o == null) continue;
                JSONObject osp = speciesOf(o.optString("species"));
                float ly = top + i * 9.4f; boolean sel = d != null && o.optInt("id") == d.optInt("id");
                card(c, 2, ly, 15, 8.8f, sel ? 0xFFAD1457 : 0xE61E293B);
                if (osp != null) { pushGLClip(2, ly, 15, 6.4f);
                    drawDragonEx(c, 9.5f, ly + 3.6f, 2.6f, osp, Math.min(8, o.optInt("stage")), false, o);
                    popGLClip(); }
                textCenterFit(c, "Niv." + o.optInt("level"), 9.5f, ly + 8.2f, 2.3f, 0xFFFFE58A, true, 14.6f);
                final int oid = o.optInt("id");
                touch(2, ly, 15, 8.8f, () -> { detailDragonId = oid;
                    JSONObject oo = dragonById(oid);
                    if (oo != null) detailSpeciesId = oo.optString("species");
                    detailStage = -1; invalidate(); });
            }
            if (pages > 1) button(c, 2, top + per * 9.4f + 1, 15, 7,
                    "Page " + (dev38Page + 1) + "/" + pages, 0xFF3949AB,
                    () -> { dev38Page = (dev38Page + 1) % pages; invalidate(); });
            // grand pet au centre
            card(c, 19, top, 42, H, rarityColor(sp.optInt("rarity")));
            int stage = d == null ? 0 : Math.min(8, d.optInt("stage"));
            pushGLClip(19.5f, top + 0.5f, 41, H - 1);
            drawDragonEx(c, 40, top + H / 2 + 2, 13f + stage * 1.55f, sp, stage, false, d);
            popGLClip();
            textCenterFit(c, STAGE10_NAMES[Math.min(9, stage + 1)] + " • " + elementName(sp.optInt("element"))
                    + " • " + sp.optString("rarity_name"), 40, top + H - 3, 3.4f, 0xFFFFE58A, true, 40);
            // panneau droite : onglets + stats
            float px = 63, pw = 35;
            card(c, px, top, pw, H, 0xE60A0618);
            String[] tabs = {"Niveau", "Potentiel", "Percée", "Éveil"};
            for (int i = 0; i < 4; i++) {
                final int ti = i;
                button(c, px + 1 + i * 8.6f, top + 1.5f, 8.2f, 7, tabs[i],
                        dev38Tab == i ? 0xFFAD1457 : 0xFF312E81,
                        () -> { dev38Tab = ti; invalidate(); });
            }
            float ry = top + 12;
            if (dev38Tab == 0) {
                text(c, "Niv. " + (d == null ? "—" : d.optInt("level") + "/100")
                        + "   Puiss. " + (d == null ? sp.optInt("total") : d.optInt("power")),
                        px + 3, ry, 3.8f, 0xFFFFE58A, true); ry += 6;
                text(c, "❤️ PV " + sp.optInt("hp") + "    ⚔️ ATQ " + sp.optInt("atk"), px + 3, ry, 3.5f, Color.WHITE, false); ry += 5.5f;
                text(c, "🛡️ DÉF " + sp.optInt("def") + "    💨 VIT " + sp.optInt("spd"), px + 3, ry, 3.5f, Color.WHITE, false); ry += 5.5f;
                text(c, "🎯 Crit. " + sp.optInt("crit") + "%   Préc. " + sp.optInt("acc"), px + 3, ry, 3.5f, Color.WHITE, false); ry += 7;
                text(c, "✨ Compétences", px + 3, ry, 3.5f, Color.WHITE, true); ry += 2;
                String[] skills = {"Base", "Élém.", "Spéciale", "Ultime"};
                for (int i = 0; i < 4; i++) {
                    float sx = px + 2 + i * 8.4f;
                    card(c, sx, ry, 7.8f, 9, i <= stage / 2 ? 0xFF6D28D9 : 0xE6334155);
                    textCenter(c, i <= stage / 2 ? "✨" : "🔒", sx + 3.9f, ry + 6, 4.0f, Color.WHITE, true);
                    textCenterFit(c, skills[i], sx + 3.9f, ry + 8.2f, 1.9f, Color.WHITE, true, 7.8f);
                }
                ry += 13;
            } else if (dev38Tab == 1) {
                text(c, "Potentiel (IV / nature)", px + 3, ry, 3.8f, 0xFF67E8F9, true); ry += 6;
                text(c, trunc(d == null ? "Possède le pet pour voir son potentiel"
                        : "Nature : " + d.optString("nature36", "—") + " • lien " + d.optInt("bond"), 34),
                        px + 3, ry, 3.4f, Color.WHITE, false); ry += 6;
                text(c, "Titres : " + trunc(titlesText(sp, 3), 30), px + 3, ry, 3.3f, 0xFFFFE58A, false); ry += 8;
            } else if (dev38Tab == 2) {
                int[] need = {1,4,8,14,22,32,44,58,75};
                text(c, "Percée — forme " + (stage + 1) + "/9", px + 3, ry, 3.8f, 0xFF67E8F9, true); ry += 6;
                text(c, stage < 8 ? "Prochaine forme au niveau " + need[stage + 1]
                        + " (nourrissage)" : "Forme finale atteinte",
                        px + 3, ry, 3.4f, Color.WHITE, false); ry += 8;
            } else {
                text(c, "Éveil — " + sp.optString("rarity_name"), px + 3, ry, 3.8f, 0xFF67E8F9, true); ry += 6;
                text(c, trunc("👑 " + sp.optString("main_title"), 34), px + 3, ry, 3.4f, 0xFFFFD166, false); ry += 6;
                text(c, trunc(stageSkill10(sp, stage + 1), 36), px + 3, ry, 3.3f, 0xFFA7F3D0, false); ry += 8;
            }
            if (d != null) {
                final int did = d.optInt("id");
                long[] p1 = feedPreview37(d, 1, false), pEvo = feedPreview37(d, 0, true);
                button(c, px + 2, top + H - 21, pw - 4, 8.5f,
                        "🍖 Nourrir ×1 • " + p1[1] + " → Niv." + p1[2], 0xFFEF6C00,
                        () -> command("feed_batch", extra("dragon_id", did, "count", 1), true));
                button(c, px + 2, top + H - 11.5f, pw - 4, 8.5f,
                        d.optInt("stage") >= 8 ? "🌿 Forme transcendante atteinte"
                        : "🌿 Nourrir jusqu'à l'évolution • " + pEvo[0] + " repas • " + pEvo[1] + "🍖 → Niv." + pEvo[2],
                        0xFFAD1457,
                        () -> { if (d.optInt("stage") < 8)
                            command("feed_batch", extra("dragon_id", did, "until_stage", 1), true); });
            }
            y = top + H + 2.5f;
            button(c, 19, y, 42, 9, "🌿 Voir l'arbre d'évolution", 0xFF065F46, () -> {
                evo38Stage = stage; scroll = 0; screen = SCR_EVO_TREE38; invalidate(); });
            button(c, 63, y, 35, 9, "💞 Co-évolution", 0xFF6D28D9, () -> {
                scroll = 0; screen = SCR_EVO_TREE38; invalidate(); });
            return y + 13;
        }
        // 44 sélecteur unique : recherche, filtres, tri, favoris, choix explicite.
        private float drawPick44(Canvas c, float y) {
            boolean team48Ctx = pick44Context.startsWith("team48:");
            String teamGame48 = team48Ctx ? pick44Context.substring(7) : "";
            String ctxLabel = team48Ctx ? "l'équipe " + team48Label(teamGame48)
                    : "menu".equals(pick44Context) ? "le menu 2D"
                    : "combat".equals(pick44Context) ? "le combat"
                    : "raid".equals(pick44Context) ? "le raid (équipé)"
                    : "breed_a".equals(pick44Context) ? "le parent A"
                    : "breed_b".equals(pick44Context) ? "le parent B"
                    : "team".equals(pick44Context) ? "l'équipe (équipé)"
                    : "dev".equals(pick44Context) ? "le développement"
                    : "style".equals(pick44Context) ? "le style" : pick44Context;
            text(c, team48Ctx ? "🐉 Équipe " + team48Label(teamGame48) + " — tes pets d'inventaire"
                            : "🐉 Choisis ton pet pour " + ctxLabel,
                    3, y + 5, 5.0f, Color.WHITE, true); y += 8;
            if (team48Ctx) {
                java.util.List<Integer> chosen48 = team48Ids(teamGame48);
                int size48 = team48Size(teamGame48);
                text(c, "Choisis : " + chosen48.size() + "/" + size48 + " — "
                                + (chosen48.isEmpty() ? "aucun pour l'instant, tes plus forts serviront"
                                   : trunc(team48Names(teamGame48, size48), 46))
                                + " • touche un pet pour l'ajouter/retirer",
                        3, y + 4, 3.3f, 0xFFFFE58A, true); y += 7;
                if (ownedCount48() < size48)
                    text(c, "Tu as " + ownedCount48() + " pet(s) possédé(s) : l'équipe fera "
                                    + ownedCount48() + "/" + size48
                                    + ", les places restantes resteront libres (aucun pet inventé).",
                            3, y + 4, 3.2f, 0xFFFFAB91, false);
                button(c, 66, y - 3, 31, 9, "✓ Valider / Retour", 0xFF2E7D32,
                        () -> { screen = pick44Return; scroll = scrollFor(screen); invalidate(); });
                y += 7;
            } else {
                text(c, "Touche exactement le pet que tu veux — aucun remplacement aléatoire.",
                        3, y + 4, 3.3f, 0xFFD8B4FE, false); y += 7;
            }
            button(c, 3, y, 30, 8.5f, "🔍 " + (pick44Query.isEmpty() ? "Chercher" : trunc(pick44Query, 14)),
                    0xFF0891B2, () -> textDialog("Chercher un pet", pick44Query,
                            v -> { pick44Query = v; scroll = 0; invalidate(); }));
            String[] filters = {"Tous", "♥ Favoris", "Équipe", "✨ Shiny"};
            for (int i = 0; i < 4; i++) {
                final int fi = i;
                button(c, 35 + i * 16.2f, y, 15.4f, 8.5f, filters[i],
                        pick44Filter == i ? 0xFFAD1457 : 0xFF312E81,
                        () -> { pick44Filter = fi; scroll = 0; invalidate(); });
            }
            y += 10.5f;
            String[] sorts = {"Tri : Puissance", "Tri : Niveau", "Tri : Nom", "Tri : Lien ♥"};
            for (int i = 0; i < 4; i++) {
                final int si = i;
                button(c, 3 + i * 24.2f, y, 23.4f, 7.5f, sorts[i],
                        pick44Sort == i ? 0xFF065F46 : 0xFF37474F,
                        () -> { pick44Sort = si; scroll = 0; invalidate(); });
            }
            y += 10;
            java.util.List<JSONObject> owned = new ArrayList<>();
            JSONArray all = arr("dragons");
            String q = pick44Query.toLowerCase(Locale.FRANCE);
            for (int i = 0; i < all.length(); i++) {
                JSONObject d = all.optJSONObject(i); if (d == null) continue;
                if (pick44Filter == 1 && !d.optBoolean("fav")) continue;
                if (pick44Filter == 2 && d.optInt("deck_slot", -1) < 0) continue;
                if (pick44Filter == 3 && !d.optBoolean("shiny")) continue;
                JSONObject sp = speciesOf(d.optString("species"));
                String hay = (d.optString("name") + " " + (sp == null ? "" : sp.optString("name")))
                        .toLowerCase(Locale.FRANCE);
                if (!q.isEmpty() && !hay.contains(q)) continue;
                owned.add(d);
            }
            Collections.sort(owned, (a, b) -> {
                if (pick44Sort == 1) return Integer.compare(b.optInt("level"), a.optInt("level"));
                if (pick44Sort == 2) return a.optString("name").compareToIgnoreCase(b.optString("name"));
                if (pick44Sort == 3) return Integer.compare(b.optInt("bond"), a.optInt("bond"));
                return Integer.compare(b.optInt("power"), a.optInt("power"));
            });
            int current = chosen44(pick44Context);
            java.util.List<Integer> teamChosen48 = team48Ctx ? team48Ids(teamGame48)
                    : java.util.Collections.emptyList();
            text(c, owned.size() + " pet(s) possédé(s) — touche pour " + (team48Ctx ? "ajouter/retirer" : "choisir"),
                    3, y + 4, 3.4f, 0xFFFFE58A, true); y += 7;
            if (owned.isEmpty()) {
                text(c, "Aucun pet ne correspond. Change la recherche ou le filtre.",
                        3, y + 6, 3.8f, Color.WHITE, false);
                return y + 14;
            }
            for (int i = 0; i < owned.size(); i++) {
                JSONObject d = owned.get(i);
                float x = 2 + (i % 6) * 16.2f; if (i % 6 == 0 && i > 0) y += 23;
                int teamPos48 = teamChosen48.indexOf(d.optInt("id"));
                boolean sel = team48Ctx ? teamPos48 >= 0 : d.optInt("id") == current;
                card(c, x, y, 15.4f, 21.5f, sel ? 0xFFAD1457 : 0xE617082E);
                if (team48Ctx && sel)
                    textCenter(c, "✓ Équipe n°" + (teamPos48 + 1), x + 7.7f, y + 3.2f,
                            2.6f, 0xFFFFE58A, true);
                JSONObject sp = speciesOf(d.optString("species"));
                if (sp != null) drawDragonEx(c, x + 7.7f, y + 7.6f, 6.4f, sp,
                        d.optInt("stage"), false, d);
                textCenterFit(c, (sel ? "✓ " : "") + (d.optBoolean("fav") ? "♥ " : "")
                                + d.optString("name"),
                        x + 7.7f, y + 16.2f, 2.55f, Color.WHITE, true, 15);
                textCenter(c, "Niv." + d.optInt("level") + " • ⚔️" + d.optInt("power")
                                + " • ♥" + d.optInt("bond"),
                        x + 7.7f, y + 19.6f, 2.35f, 0xFF67E8F9, false);
                final JSONObject fd = d;
                touch(x, y, 15.4f, 21.5f, () -> applyPick44(fd));
            }
            return y + 26;
        }
        // 44 adversaires : progression, niveau, ligue, défense, historique, visite 3D.
        // ===== 45.0 bâtiments/habitats détaillés + village sauvage 5D =====
        private Bitmap anime45Bitmap(String name) {
            String path = "anime45/" + name + ".webp";
            Bitmap b = artCache.get(path);
            if (b == null) { b = decodeSampledAsset(path, 1280); if (b != null) artCache.put(path, b); }
            return b;
        }
        private void drawAnime45Contain(Canvas c, String name, float cx, float cy, float w, float h) {
            Bitmap b = anime45Bitmap(name); if (b == null) return;
            paint.setShader(null); paint.setAlpha(255);
            drawContain43(c, b, cx, cy, w, h);
        }
        private void drawAnime45Cover(Canvas c, String name, float x, float y, float w, float h) {
            Bitmap b = anime45Bitmap(name); if (b == null) return;
            float scale = Math.max(w / b.getWidth(), h / b.getHeight());
            float dw = b.getWidth() * scale, dh = b.getHeight() * scale;
            c.save(); c.clipRect(x*u(), y*u(), (x+w)*u(), (y+h)*u());
            paint.setShader(null); paint.setAlpha(255);
            c.drawBitmap(b, null, new RectF((x+(w-dw)/2)*u(), (y+(h-dh)/2)*u(),
                    (x+(w+dw)/2)*u(), (y+(h+dh)/2)*u()), paint);
            c.restore();
        }
        private JSONObject modes45() {
            JSONObject m = state.optJSONObject("modes45");
            return m == null ? new JSONObject() : m;
        }
        private JSONObject building45ById(String id) {
            JSONArray a = modes45().optJSONArray("buildings");
            if (a != null) for (int i = 0; i < a.length(); i++) {
                JSONObject b = a.optJSONObject(i);
                if (b != null && id.equals(b.optString("id"))) return b;
            }
            return null;
        }
        private void drawBuilding45Art(Canvas c, JSONObject b, float cx, float baseY, float size) {
            // 47 vrai modèle 3D du bâtiment projeté, posé sur son empreinte.
            JSONObject st = b.optJSONObject("stats");
            int vt = st == null ? 0 : Math.max(0, Math.min(2, st.optInt("visual_tier45")));
            drawModel47Preview(c, b, cx, baseY, size * (0.92f + vt * 0.10f));
            if (vt >= 2) textCenter(c, "👑", cx, baseY - size * 1.18f, 3.4f, 0xFFFFD54F, true);
        }
        private void openBuilding45(String id) {
            building45Id = id; scroll = 0;
            goScreen(SCR_BUILD45, "Bâtiment", "Identité, stats, compétence et pets…", "🏠");
        }
        // ===== 47 aperçu 3D projeté du vrai modèle Models47 (fiche bâtiment) =====
        private final java.util.Map<String, float[]> modelPreviewCache47 = new HashMap<>();
        private void drawModel47Preview(Canvas c, JSONObject b, float cx, float baseY, float size) {
            try {
                String id = b.optString("id");
                int level = Math.max(0, b.optInt("level"));
                String key = id + "|" + level;
                float[] model = modelPreviewCache47.get(key);
                if (model == null) {
                    if (modelPreviewCache47.size() > 48) modelPreviewCache47.clear();
                    model = Models47.building(id, b.optString("kind"),
                            b.optInt("element", 2), level, 0f, 0f, 0f, 0.6f, 1f, 1, true, 1f);
                    modelPreviewCache47.put(key, model);
                }
                if (model == null || model.length < 33) return;
                float maxY = 0.1f, maxR = 0.1f;
                for (int i = 0; i + 10 < model.length; i += 11) {
                    maxY = Math.max(maxY, model[i + 1]);
                    maxR = Math.max(maxR, Math.max(Math.abs(model[i]), Math.abs(model[i + 2])));
                }
                float sc = size / Math.max(maxY, maxR * 1.15f);
                // Sol : empreinte + ombre de contact sous le modèle.
                blob(c, cx, baseY - 0.4f, size * 0.55f, size * 0.11f, 0x66000000);
                blob(c, cx, baseY - 0.7f, size * 0.48f, size * 0.09f, 0xFF2E7D32);
                int tris = model.length / 33;
                final float[] modelF = model;
        Integer[] order = new Integer[tris];
                for (int i = 0; i < tris; i++) order[i] = i;
                java.util.Arrays.sort(order, (t1, t2) -> {
                    float d1 = 0, d2 = 0;
                    for (int k = 0; k < 3; k++) {
                        d1 += modelF[(t1 * 3 + k) * 11] + modelF[(t1 * 3 + k) * 11 + 2];
                        d2 += modelF[(t2 * 3 + k) * 11] + modelF[(t2 * 3 + k) * 11 + 2];
                    }
                    return Float.compare(d1, d2);
                });
                Path path = new Path();
                for (int t : order) {
                    int o = t * 33;
                    float shade = 0.62f + 0.38f * Math.max(0f,
                            -model[o + 3] * 0.45f + model[o + 4] * 0.85f + model[o + 5] * 0.35f);
                    int r = Math.min(255, (int) (model[o + 6] * shade * 255));
                    int g = Math.min(255, (int) (model[o + 7] * shade * 255));
                    int bl = Math.min(255, (int) (model[o + 8] * shade * 255));
                    int a = Math.max(0, Math.min(255, (int) (model[o + 9] * 255)));
                    if (a < 12) continue;
                    paint.setColor((a << 24) | (r << 16) | (g << 8) | bl);
                    path.reset();
                    for (int k = 0; k < 3; k++) {
                        int vo = o + k * 11;
                        float x = model[vo], yy = model[vo + 1], z = model[vo + 2];
                        float sx = cx + (x - z) * 0.72f * sc;
                        float sy = baseY - yy * sc + (x + z) * 0.30f * sc;
                        if (k == 0) path.moveTo(sx * u(), sy * u());
                        else path.lineTo(sx * u(), sy * u());
                    }
                    path.close();
                    c.drawPath(path, paint);
                }
            } catch (Throwable ignored) {}
        }

        // ===== 47 Défis, difficultés, modificateurs, synergies, records =====
        private JSONObject modes47() {
            JSONObject m = state.optJSONObject("modes47");
            return m == null ? new JSONObject() : m;
        }
        private float drawDefis47(Canvas c, float y) {
            JSONObject m = modes47();
            anchor46("Défis & records", y);
            text(c, "🏆 Défis, difficultés & records", 3, y + 5, 5.0f, Color.WHITE, true); y += 8;
            text(c, "Défis du jour et de la semaine, difficulté réelle, modificateurs, synergies d'équipe et tes records. Adversaires simulés hors ligne.",
                    3, y + 4, 3.1f, 0xFFD8B4FE, false); y += 9;
            anchor46("Difficulté", y);
            text(c, "⚙️ Difficulté (raid, arène, jeux)", 3, y + 5, 4.2f, Color.WHITE, true); y += 8;
            int diff = Math.max(1, Math.min(3, m.optInt("difficulty", 2)));
            String[] diffNames = {"🌱 Facile", "⚔️ Normal", "👑 Héroïque"};
            for (int i = 0; i < 3; i++) {
                final int lv = i + 1;
                button(c, 3 + i * 32, y, 30, 8, diffNames[i] + (diff == lv ? " ✓" : ""),
                        diff == lv ? 0xFFF59E0B : 0xFF312E81,
                        () -> { command("v47_difficulty", extra("level", lv), true); invalidate(); });
            }
            y += 11;
            text(c, trunc(m.optString("difficulty_desc",
                    "Facile : adversaires plus doux. Héroïque : plus forts, plus de butin."), 92),
                    3, y + 4, 3.0f, 0xFFA7F3D0, false); y += 8;
            anchor46("Modificateurs", y);
            text(c, "✦ Modificateurs de partie (effets réels)", 3, y + 5, 4.2f, Color.WHITE, true); y += 8;
            JSONArray mods = m.optJSONArray("modifiers");
            if (mods != null) for (int i = 0; i < mods.length(); i++) {
                JSONObject mo = mods.optJSONObject(i); if (mo == null) continue;
                float x = 3 + (i % 2) * 48; if (i % 2 == 0 && i > 0) y += 17;
                boolean on = mo.optBoolean("on");
                card(c, x, y, 46, 15, on ? 0xE67C2D12 : 0xE61E1B4B);
                text(c, trunc((on ? "✅ " : "⬜ ") + mo.optString("label"), 34),
                        x + 2, y + 5, 3.4f, Color.WHITE, true);
                text(c, trunc(mo.optString("desc"), 40), x + 2, y + 9.6f, 2.8f, 0xFFD8B4FE, false);
                final String mid = mo.optString("id"); final boolean next = !on;
                button(c, x + 30, y + 9.5f, 14.5f, 5f, on ? "Couper" : "Activer",
                        on ? 0xFF78909C : 0xFF2E7D32,
                        () -> { command("v47_modifier", extra("id", mid, "on", next ? 1 : 0), true); invalidate(); });
            }
            if (mods != null && mods.length() > 0) y += 20;
            anchor46("Défis", y);
            text(c, "📜 Défis — récompense une seule fois, jamais perdue", 3, y + 5, 4.2f, Color.WHITE, true); y += 8;
            JSONArray chs = m.optJSONArray("challenges");
            if (chs == null || chs.length() == 0) {
                text(c, "Aucun défi chargé pour l'instant.", 3, y + 4, 3.2f, 0xFFD8B4FE, false); y += 8;
            } else for (int i = 0; i < chs.length(); i++) {
                JSONObject ch = chs.optJSONObject(i); if (ch == null) continue;
                int target = Math.max(1, ch.optInt("target", 1));
                int prog = Math.max(0, ch.optInt("progress"));
                boolean done = ch.optBoolean("done") || prog >= target;
                boolean claimed = ch.optBoolean("claimed");
                card(c, 3, y, 94, 15, claimed ? 0xE61F2937 : done ? 0xE6654D03 : 0xE61E1B4B);
                text(c, trunc(("weekly".equals(ch.optString("period")) ? "🗓️ Semaine • " : "☀️ Jour • ")
                                + ch.optString("label"), 58),
                        5, y + 5, 3.5f, Color.WHITE, true);
                text(c, trunc(ch.optString("desc") + "  •  " + prog + "/" + target
                                + "  •  +" + ch.optInt("reward_gold") + " 🪙 +" + ch.optInt("reward_food") + " 🍖", 76),
                        5, y + 9.8f, 2.9f, 0xFFFFE58A, false);
                bar(c, 5, y + 11.4f, 58, 2.8f, Math.min(1f, (float) prog / target), 0xFF22C55E);
                final String cid = ch.optString("id");
                button(c, 68, y + 4f, 27, 7.5f,
                        claimed ? "✅ Récupéré" : done ? "🎁 Récupérer" : "En cours…",
                        claimed ? 0xFF37474F : done ? 0xFFB45309 : 0xFF312E81,
                        () -> { if (done && !claimed) {
                            command("v47_challenge_claim", extra("id", cid), true); invalidate();
                        } });
                y += 17;
            }
            anchor46("Synergies", y);
            text(c, "🔥 Synergies de ton équipe (bonus réel " + m.optInt("synergy_bonus_pct") + "%)",
                    3, y + 5, 4.2f, Color.WHITE, true); y += 8;
            JSONArray syns = m.optJSONArray("synergies");
            boolean anySyn = false;
            if (syns != null) for (int i = 0; i < syns.length(); i++) {
                JSONObject sy = syns.optJSONObject(i);
                if (sy == null || !sy.optBoolean("active")) continue;
                anySyn = true;
                text(c, trunc("✦ " + sy.optString("name") + " — " + sy.optString("desc")
                                + " (+" + sy.optInt("bonus_pct") + "%)", 92),
                        3, y + 4.5f, 3.2f, 0xFFA7F3D0, false); y += 7;
            }
            if (!anySyn) {
                text(c, "Aucun combo actif : équipe des pets d'éléments complémentaires (feu+eau, plante+foudre…).",
                        3, y + 4.5f, 3.1f, 0xFFD8B4FE, false); y += 7;
            }
            button(c, 3, y, 30, 7.5f, "🃏 Voir mon équipe", 0xFF3949AB, () -> openRoute37("equipe"));
            button(c, 35, y, 30, 7.5f, "🏰 Raid", 0xFFB91C1C, () -> openRoute37("raid"));
            button(c, 67, y, 30, 7.5f, "🃏 Arène Élixir", 0xFF6D28D9, () -> openRoute37("arene"));
            y += 11;
            anchor46("Records", y);
            text(c, "🏅 Tes records", 3, y + 5, 4.2f, Color.WHITE, true); y += 8;
            JSONObject rec = m.optJSONObject("records");
            String[][] recRows = {
                    {"best_destruction", "🏰 Meilleure destruction raid", "%"},
                    {"fastest_raid_s", "⏱️ Raid le plus rapide", " s"},
                    {"arena_crowns_best", "👑 Couronnes arène (max)", ""},
                    {"combo_best", "🔥 Meilleur combo", ""},
                    {"challenge_claimed_total", "🎁 Défis récupérés", ""}};
            for (int i = 0; i < recRows.length; i++) {
                float x = 3 + (i % 2) * 48; if (i % 2 == 0 && i > 0) y += 14;
                card(c, x, y, 46, 12, 0xE617082E);
                text(c, trunc(recRows[i][1], 36), x + 2, y + 5, 3.2f, Color.WHITE, true);
                long v = rec == null ? 0 : rec.optLong(recRows[i][0]);
                text(c, v <= 0 ? "— pas encore" : v + recRows[i][2],
                        x + 2, y + 9.8f, 3.4f, 0xFFFFE58A, true);
            }
            y += 17;
            anchor46("Historique", y);
            text(c, "🕘 Historique récent", 3, y + 5, 4.2f, Color.WHITE, true); y += 8;
            JSONArray hist = m.optJSONArray("history");
            if (hist == null || hist.length() == 0) {
                text(c, "Tes raids et arènes apparaîtront ici.", 3, y + 4, 3.2f, 0xFFD8B4FE, false); y += 8;
            } else for (int i = 0; i < Math.min(10, hist.length()); i++) {
                text(c, trunc("• " + hist.optString(i), 94), 3, y + 4.5f, 3.1f, 0xFFD8B4FE, false);
                y += 6.5f;
            }
            anchor46("Tutoriels", y);
            text(c, "❓ Tutoriels courts", 3, y + 5, 4.2f, Color.WHITE, true); y += 8;
            String[][] tutos = {{"raid", "🏰 Raid"}, {"arene", "🃏 Arène"},
                    {"combat", "⚔️ Combat"}, {"capture", "🌌 Capture"}, {"batiments", "🧱 Bâtiments"}};
            for (int i = 0; i < tutos.length; i++) {
                final String topic = tutos[i][0];
                button(c, 3 + i * 19, y, 18, 7.5f, tutos[i][1], 0xFF155E75,
                        () -> { command("v47_tutorial", extra("topic", topic), true); invalidate(); });
            }
            y += 12;
            return y + 6;
        }


        /** 48 classement de production des habitats + Tout récolter. */
        private float drawHarvestRank48(Canvas c, float y) {
            java.util.List<JSONObject> items = harvest48Items();
            java.util.List<JSONObject> prod = new ArrayList<>();
            int full = 0;
            for (JSONObject it : items) {
                if (it.optBoolean("full")) full++;
                if (it.optDouble("income_per_min") > 0 || it.optLong("cap") > 0) prod.add(it);
            }
            Collections.sort(prod, (a, b) -> Double.compare(
                    b.optDouble("income_per_min"), a.optDouble("income_per_min")));
            anchor46("Récoltes & produc", y);
            text(c, "🌾 Récoltes — " + full + " pleine(s) sur " + items.size()
                    + " habitat(s) • meilleurs producteurs d'abord",
                    3, y + 5, 3.8f, 0xFFFFE58A, true);
            if (full >= 1) {
                int alpha = (int) (190 + 65 * pulse48());
                button(c, 66, y - 1, 31, 8, "🪙 Tout récolter (" + full + ")",
                        (alpha << 24) | 0xB45309, () -> collectAll48());
            }
            y += 9;
            StringBuilder sb = new StringBuilder("🏆 Production/heure : ");
            for (int i = 0; i < Math.min(4, prod.size()); i++) {
                JSONObject it = prod.get(i);
                if (i > 0) sb.append("  •  ");
                sb.append(elementName(it.optInt("element"))).append(" ")
                        .append(Math.round(it.optDouble("income_per_min") * 60)).append("🪙/h")
                        .append(it.optBoolean("full") ? " PLEIN" : "");
            }
            text(c, fit(sb.toString(), 94, 3.0f), 3, y + 4, 3.0f, 0xFFA7F3D0, false);
            drawHarvestFx48(c);
            return y + 9;
        }
        /** 48 badge PLEIN/jauge sur une carte habitat de la liste. */
        private void drawHabitatBadge48(Canvas c, JSONObject b, float x, float y) {
            if (!"habitat".equals(b.optString("kind"))) return;
            JSONObject h = harvest48ForElement(b.optInt("element", -1));
            if (h == null || h.optLong("cap") <= 0) return;
            long bank = h.optLong("bank"), cap = h.optLong("cap");
            int el = h.optInt("element");
            if (h.optBoolean("full")) {
                int alpha = (int) (185 + 70 * pulse48());
                button(c, x + 27, y + 1.2f, 17.5f, 6.4f, "🪙 PLEIN ! Récolter",
                        (alpha << 24) | 0xD97706,
                        () -> collect48(el, bank, x + 35, y));
            } else {
                double mins = h.optDouble("minutes_to_full", -1);
                text(c, fit("🪙 " + bank + "/" + cap + " • +"
                                + Math.round(h.optDouble("income_per_min") * 60) + "/h"
                                + (mins >= 0 ? " • plein dans ~" + Math.max(1, Math.round(mins)) + " min" : ""),
                        27, 2.5f), x + 17, y + 20.6f, 2.5f, 0xFFFFE58A, false);
                bar(c, x + 17, y + 21.6f, 27, 1.7f,
                        Math.min(1f, bank / (float) cap), 0xFFFFD54F);
            }
        }
        private float drawBuildings45(Canvas c, float y) {
            JSONObject sel = building45ById(building45Id);
            if (sel != null) return drawBuilding45Detail(c, y, sel);
            anchor46("Bâtiments, habitat", y); text(c, "🏰 Bâtiments, habitats & tours — chacun son rôle", 3, y + 5, 4.6f, Color.WHITE, true); y += 8;
            text(c, "38 entrées uniques : identité, compétence, stats avant/après, palier graphique qui grandit, pets dedans. Touche Entrer.",
                    3, y + 4, 3.1f, 0xFFD8B4FE, false); y += 8;
            y = drawHarvestRank48(c, y); // 48 récoltes pleines + classement production
            // 46 onglets Tous/Royaume/Habitats/Tours dans la barre rapide.
            
            JSONArray a = modes45().optJSONArray("buildings");
            java.util.List<JSONObject> list = new ArrayList<>();
            if (a != null) for (int i = 0; i < a.length(); i++) {
                JSONObject b = a.optJSONObject(i); if (b == null) continue;
                String kind = b.optString("kind");
                if (building45Tab == 1 && !"royaume".equals(kind)) continue;
                if (building45Tab == 2 && !"habitat".equals(kind)) continue;
                if (building45Tab == 3 && !"tour".equals(kind)) continue;
                list.add(b);
            }
            for (int i = 0; i < list.size(); i++) {
                JSONObject b = list.get(i);
                float x = 3 + (i % 2) * 48; if (i % 2 == 0 && i > 0) y += 34;
                card(c, x, y, 46, 32, "habitat".equals(b.optString("kind")) ? 0xE6063B2E
                        : "tour".equals(b.optString("kind")) ? 0xE62A1A5E : 0xE61E1B4B);
                drawBuilding45Art(c, b, x + 9, y + 19, 13);
                text(c, trunc(b.optString("icon") + " " + b.optString("name"), 30),
                        x + 17, y + 5, 3.5f, Color.WHITE, true);
                JSONObject st = b.optJSONObject("stats");
                text(c, "Niv." + b.optInt("level") + "/" + b.optInt("max_level")
                                + " • " + (st == null ? "" : st.optString("tier_name")),
                        x + 17, y + 9.4f, 2.9f, 0xFFFFE58A, false);
                text(c, trunc(b.optString("role"), 34), x + 17, y + 13.4f, 2.8f, 0xFFD8B4FE, false);
                text(c, trunc("✦ " + b.optString("skill"), 34), x + 17, y + 17.2f, 2.8f, 0xFFA7F3D0, false);
                JSONArray inside = b.optJSONArray("pets_inside");
                text(c, "🐉 " + (inside == null ? 0 : inside.length()) + " pet(s) dedans"
                                + (b.optString("assigned_name").isEmpty() ? ""
                                : " • " + trunc(b.optString("assigned_name"), 16)),
                        x + 2, y + 23.2f, 2.9f, Color.WHITE, false);
                drawHabitatBadge48(c, b, x, y); // 48 PLEIN clignotant / jauge
                final String bid = b.optString("id");
                button(c, x + 1.5f, y + 25f, 20, 6.2f, "🚪 Entrer", 0xFF1565C0,
                        () -> openBuilding45(bid));
                button(c, x + 23f, y + 25f, 21.5f, 6.2f,
                        "⬆️ " + compactNum(b.optLong("upgrade_cost")) + " 🪙", 0xFF2E7D32,
                        () -> upgradeBuilding45(b));
            }
            return y + 38;
        }
        private void upgradeBuilding45(JSONObject b) {
            String kind = b.optString("kind"); int el = b.optInt("element", -1);
            if ("habitat".equals(kind)) {
                if (b.optInt("level") <= 0) command("buy_habitat", extra("element", el), true);
                else command("upgrade_habitat", extra("element", el), true);
            } else if ("tour".equals(kind)) {
                command("tower_upgrade", extra("element", el), true);
            } else if (building16InfoJava(b.optString("id"))) {
                command("building16_upgrade", extra("id", b.optString("id")), true);
            } else {
                command("building_upgrade", extra("id", b.optString("id")), true);
            }
            invalidate();
        }
        private boolean building16InfoJava(String id) {
            switch (id) {
                case "hotel_ville": case "murs": case "portes": case "tours_defense":
                case "caserne": case "autel_heros": case "entrepot_or":
                case "entrepot_nourriture": case "laboratoire": case "musee":
                case "habitat_leaf": case "portail_guilde": return true;
                default: return false;
            }
        }
        private float drawBuilding45Detail(Canvas c, float y, JSONObject b) {
            String kind = b.optString("kind"); int el = b.optInt("element", -1);
            button(c, 3, y, 24, 6.8f, "◀ Tous les bâtiments", 0xE6312E81,
                    () -> { building45Id = ""; scroll = 0; invalidate(); });
            button(c, 72, y, 25, 6.8f, "🏰 Voir royaume 3D", 0xE62E7D32,
                    () -> openRoute37("royaume"));
            y += 9;
            card(c, 3, y, 94, 44, 0xE617082E);
            drawBuilding45Art(c, b, 20, y + 36, 27);
            text(c, trunc(b.optString("icon") + " " + b.optString("name"), 42),
                    38, y + 6, 4.8f, Color.WHITE, true);
            JSONObject st = b.optJSONObject("stats"), nx = b.optJSONObject("next_stats");
            text(c, "Niveau " + b.optInt("level") + "/" + b.optInt("max_level")
                            + " • palier " + (st == null ? "" : st.optString("tier_name"))
                            + " • visuel " + (st == null ? 0 : st.optInt("visual_tier45") + 1) + "/3",
                    38, y + 11, 3.2f, 0xFFFFE58A, true);
            text(c, trunc(b.optString("identity"), 72), 38, y + 15.6f, 3.0f, 0xFFD8B4FE, false);
            text(c, trunc("Rôle unique : " + b.optString("role"), 72), 38, y + 20f, 3.0f, Color.WHITE, false);
            text(c, trunc("✦ Compétence : " + b.optString("skill") + " — " + b.optString("skill_desc"), 78),
                    38, y + 24.4f, 3.0f, 0xFFA7F3D0, false);
            if (st != null && nx != null) {
                text(c, "PV " + st.optInt("hp") + " → " + nx.optInt("hp")
                                + " • DPS " + st.optInt("dps") + " → " + nx.optInt("dps")
                                + " • Portée " + st.optInt("range") + " → " + nx.optInt("range"),
                        38, y + 29f, 3.1f, Color.WHITE, true);
                text(c, "Vitesse " + st.optString("speed") + " • Cibles " + st.optString("targets")
                                + " • Production " + st.optInt("production") + " → " + nx.optInt("production")
                                + " • Compétence +" + st.optInt("skill_power_pct") + "% → +"
                                + nx.optInt("skill_power_pct") + "%",
                        38, y + 33.4f, 3.0f, 0xFF67E8F9, false);
            }
            // Aperçu des 3 paliers graphiques : petit -> intermédiaire -> royal.
            for (int t = 0; t < 3; t++) {
                float px = 8 + t * 11f;
                int vt = st == null ? 0 : st.optInt("visual_tier45");
                card(c, px, y + 36.5f, 10, 6.8f, t == vt ? 0xFFF59E0B : 0xCC241B4D);
                textCenterFit(c, t == 0 ? "Petit" : t == 1 ? "Grand" : "Royal",
                        px + 5, y + 41.2f, 2.7f, Color.WHITE, true, 9.4f);
            }
            button(c, 62, y + 36.2f, 33, 7f,
                    b.optInt("level") >= b.optInt("max_level") ? "⭐ Niveau max"
                            : "⬆️ Améliorer • " + compactNum(b.optLong("upgrade_cost")) + " 🪙"
                            + (b.optInt("upgrade_seconds") > 0 ? " • " + b.optInt("upgrade_seconds") + " s" : ""),
                    0xFF2E7D32, () -> upgradeBuilding45(b));
            y += 48;
            if ("habitat".equals(kind)) y = drawHabitat45Detail(c, y, b, el);
            else y = drawBuilding45Pets(c, y, b);
            return y + 6;
        }
        private float drawHabitat45Detail(Canvas c, float y, JSONObject b, int el) {
            JSONObject hab = null;
            JSONArray hs = modes45().optJSONArray("habitats");
            if (hs != null) for (int i = 0; i < hs.length(); i++) {
                JSONObject h = hs.optJSONObject(i);
                if (h != null && h.optInt("element") == el) hab = h;
            }
            if (hab == null) return y;
            JSONObject h48 = harvest48ForElement(el);
            boolean full48 = h48 != null && h48.optBoolean("full");
            double mins48 = h48 == null ? -1 : h48.optDouble("minutes_to_full", -1);
            card(c, 3, y, 94, 20, 0xE6063B2E);
            text(c, "🌿 Récolte selon les pets placés : " + hab.optInt("income_per_min")
                            + " or/min • " + hab.optInt("income_per_hour") + " or/heure",
                    5, y + 5.4f, 3.6f, Color.WHITE, true);
            text(c, "Banque " + hab.optLong("bank") + "/" + hab.optLong("bank_cap")
                            + " 🪙 • " + hab.optInt("housed") + "/" + hab.optInt("capacity") + " places"
                            + (full48 ? " • 🪙 PLEIN !"
                            : mins48 >= 0 ? " • plein dans ~" + Math.max(1, Math.round(mins48)) + " min" : ""),
                    5, y + 10f, 3.1f, 0xFFFFE58A, false);
            bar(c, 5, y + 12f, 52, 3.4f,
                    hab.optLong("bank_cap") <= 0 ? 0f
                            : (float) hab.optLong("bank") / hab.optLong("bank_cap"), 0xFFFFD54F);
            drawHarvestFx48(c);
            int alpha48 = (int) (185 + 70 * pulse48());
            final int el48 = el; final long bank48 = hab.optLong("bank"); final float y48 = y;
            button(c, 60, y + 4f, 35, 6.6f,
                    full48 ? "🪙 PLEIN ! Récolter +" + hab.optLong("bank")
                            : "🪙 Récolter cet habitat",
                    full48 ? (alpha48 << 24) | 0xD97706 : 0xFFB45309,
                    () -> collect48(el48, bank48, 77, y48));
            button(c, 60, y + 11.4f, 35, 5.2f, "⭐ Meilleurs producteurs", 0xFF6D28D9,
                    () -> { command("v45_habitat_best", extra("element", el), true); invalidate(); });
            y += 23;
            text(c, "🐉 Pets dedans (ils produisent) — touche un pet pour sa fiche", 3, y + 5, 4f, Color.WHITE, true);
            y += 8;
            y = drawPet45Grid(c, y, hab.optJSONArray("pets_inside"), el, true);
            text(c, "🏆 Tous les pets compatibles, meilleurs producteurs d'abord — touche Placer/Retirer",
                    3, y + 5, 4f, 0xFFFFE58A, true);
            y += 8;
            y = drawPet45Grid(c, y, hab.optJSONArray("candidates_best_first"), el, false);
            return y;
        }
        private float drawPet45Grid(Canvas c, float y, JSONArray pets, int el, boolean insideOnly) {
            if (pets == null || pets.length() == 0) {
                text(c, insideOnly ? "Aucun pet dedans pour l'instant : place tes meilleurs producteurs ci-dessous."
                        : "Aucun pet compatible possédé pour l'instant.",
                        3, y + 5, 3.2f, 0xFFD8B4FE, false);
                return y + 10;
            }
            int shown = Math.min(pets.length(), 24);
            for (int i = 0; i < shown; i++) {
                JSONObject p = pets.optJSONObject(i); if (p == null) continue;
                float x = 3 + (i % 3) * 32; if (i % 3 == 0 && i > 0) y += 27;
                boolean inside = p.optInt("habitat", -1) == el;
                card(c, x, y, 30, 25, inside ? 0xE6063B2E : 0xE61E1B4B);
                JSONObject d = dragonById(p.optInt("id"));
                if (d != null) drawDragonEx(c, x + 7.5f, y + 10, 8.5f,
                        speciesOf(d.optString("species")), d.optInt("stage"), false, d);
                text(c, trunc(p.optString("name"), 20), x + 14, y + 5, 3.3f, Color.WHITE, true);
                text(c, "Niv." + p.optInt("level") + " • stade " + (p.optInt("stage") + 1),
                        x + 14, y + 9.4f, 2.8f, 0xFFD8B4FE, false);
                text(c, "🪙 " + p.optInt("income_per_min") + "/min • "
                                + p.optInt("income_per_hour") + "/h",
                        x + 2, y + 17.4f, 2.9f, 0xFFFFE58A, true);
                final int pid = p.optInt("id");
                button(c, x + 1.5f, y + 19f, 13, 5.4f, "👀 Fiche", 0xFF312E81,
                        () -> openPetDetailDragon(pid, null));
                if (el >= 0) button(c, x + 15.5f, y + 19f, 13, 5.4f,
                        inside ? "↩️ Retirer" : "🌿 Placer", inside ? 0xFF78909C : 0xFF2E7D32,
                        () -> { command("house", extra("dragon_id", pid,
                                "element", inside ? -1 : el), true); invalidate(); });
            }
            if (pets.length() > shown)
                text(c, "… et " + (pets.length() - shown) + " autre(s) pet(s) compatible(s)",
                        3, y + 30, 3f, 0xFFD8B4FE, false);
            return y + 32;
        }
        private float drawBuilding45Pets(Canvas c, float y, JSONObject b) {
            text(c, "🐉 Pet assigné à ce bâtiment (visible dedans et dans le royaume)",
                    3, y + 5, 4f, Color.WHITE, true); y += 8;
            JSONArray inside = b.optJSONArray("pets_inside");
            if (inside != null && inside.length() > 0) {
                y = drawPet45Grid(c, y, inside, -1, true);
            } else {
                text(c, "Aucun pet assigné : choisis-en un parmi tes pets ci-dessous.",
                        3, y + 5, 3.2f, 0xFFD8B4FE, false); y += 10;
            }
            text(c, "Choisir le pet de ce bâtiment (tes pets possédés, aucun hasard)",
                    3, y + 5, 3.8f, 0xFFFFE58A, true); y += 8;
            JSONArray all = arr("dragons");
            int shown = Math.min(all.length(), 18);
            for (int i = 0; i < shown; i++) {
                JSONObject d = all.optJSONObject(i); if (d == null) continue;
                float x = 3 + (i % 3) * 32; if (i % 3 == 0 && i > 0) y += 24;
                card(c, x, y, 30, 22, 0xE61E1B4B);
                drawDragonEx(c, x + 7.5f, y + 9, 8f, speciesOf(d.optString("species")),
                        d.optInt("stage"), false, d);
                text(c, trunc(d.optString("name"), 20), x + 14, y + 5, 3.2f, Color.WHITE, true);
                text(c, "Niv." + d.optInt("level") + " • stade " + (d.optInt("stage") + 1),
                        x + 14, y + 9.4f, 2.8f, 0xFFD8B4FE, false);
                final int pid = d.optInt("id"); final String bid = b.optString("id");
                boolean isTour = "tour".equals(b.optString("kind"));
                int el = b.optInt("element", -1);
                button(c, x + 1.5f, y + 15.6f, 27, 5.6f,
                        isTour ? "🗼 Mettre gardien" : "🏠 Assigner ici", 0xFF1565C0, () -> {
                            if (isTour) command("tower_assign",
                                    extra("element", el, "dragon_id", pid), true);
                            else command("v45_building_assign",
                                    extra("id", bid, "dragon_id", pid), true);
                            invalidate();
                        });
            }
            return y + 28;
        }
        private float drawWild45(Canvas c, float y) {
            anchor46("Monde sauvage 5D", y); text(c, "🌌 Monde sauvage 5D — village aux rivières", 3, y + 5, 4.8f, Color.WHITE, true); y += 8;
            text(c, "Village vu du dessus : rivières en boucles, ponts, chemins, arbres, maisons et pets sauvages visibles. Touche un pet pour tenter la capture-amitié (chance affichée, aucun pet perdu).",
                    3, y + 4, 3.1f, 0xFFD8B4FE, false); y += 9;
            float mapY = y, mapH = 58;
            drawAnime45Cover(c, "village5d", 3, mapY, 94, mapH);
            card(c, 3, mapY, 94, mapH, 0x1405030D);
            JSONArray spots = modes45().optJSONArray("wild_spots");
            if (spots != null) for (int i = 0; i < spots.length(); i++) {
                JSONObject s = spots.optJSONObject(i); if (s == null) continue;
                float px = 3 + 94 * s.optInt("x") / 100f;
                float py = mapY + mapH * s.optInt("y") / 100f;
                float bob = calmMode() ? 0
                        : (float) Math.abs(Math.sin(System.currentTimeMillis() / 420.0 + i)) * 0.9f;
                blob(c, px, py + 3.4f, 4.6f, 1.1f, 0x55000000);
                Bitmap baby = anime45Bitmap(String.format("baby%02d",
                        Math.floorMod(s.optInt("visual_index"), 16)));
                if (baby != null) { paint.setAlpha(255); paint.setShader(null);
                    drawContain43(c, baby, px, py - bob, 11, 11); }
                card(c, px - 11, py + 4.2f, 22, 8.6f, 0xCC0A0618);
                textCenterFit(c, trunc(s.optString("species_name"), 20) + " Niv." + s.optInt("level"),
                        px, py + 8f, 2.7f, Color.WHITE, true, 21);
                textCenterFit(c, s.optString("name") + " • " + s.optInt("chance_pct") + "%",
                        px, py + 11.6f, 2.5f, 0xFFA7F3D0, false, 21);
                final int idx = s.optInt("index");
                touch(px - 8, py - 8, 16, 21, () -> {
                    command("v45_wild_capture", extra("index", idx), true); invalidate();
                });
            }
            y = mapY + mapH + 4;
            text(c, "Captures village 5D : " + modes45().optInt("wild_captures")
                            + " • Les spots changent chaque jour, les pets capturés rejoignent ton royaume.",
                    3, y + 4, 3.1f, 0xFFFFE58A, false); y += 8;
            button(c, 3, y, 30, 7f, "🕰️ Monde MMO 4D", 0xE67C3AED, () -> openDimensions43(0));
            button(c, 35, y, 30, 7f, "🏰 Royaume 3D", 0xE62E7D32, () -> openRoute37("royaume"));
            button(c, 67, y, 30, 7f, "🥚 Œufs (Index)", 0xE6AD1457, () -> openRoute37("oeufs"));
            return y + 12;
        }
        private float drawOpponents44(Canvas c, float y) {
            JSONObject raid = state.optJSONObject("raid25");
            if (raid == null) raid = new JSONObject();
            anchor46("Adversaires", y); text(c, "👀 Adversaires — 120 royaumes, toutes les formes", 3, y + 5, 5.0f, Color.WHITE, true); y += 8;
            text(c, "12 formes (losange, carré, croix, anneau, spirale, îlots…), niveaux 2 à 98 en 5 tranches. Visite 3D, scout, raid, revanche. Simulés hors ligne.",
                    3, y + 4, 3.2f, 0xFFD8B4FE, false); y += 8;
            // 46 tranches de niveau dans la barre rapide collante.
            
            String[] shape45 = {"Toutes formes", "Losange", "Carré", "Croix", "Anneau", "Spirale", "Îlots", "Étoile", "Labyrinthe"};
            int[] shapeIdx45 = {-1, 0, 1, 3, 4, 5, 6, 8, 11};
            for (int i = 0; i < shape45.length; i++) {
                final int sh = shapeIdx45[i];
                button(c, 3 + i * 10.5f, y, 9.8f, 6f, shape45[i],
                        opp45Shape == sh ? 0xFFF59E0B : 0xE6241B4D,
                        () -> { opp45Shape = sh; scroll = 0; invalidate(); });
            }
            y += 8;
            JSONArray targets = raid.optJSONArray("targets");
            java.util.List<JSONObject> list = new ArrayList<>();
            if (targets != null) for (int i = 0; i < targets.length(); i++) {
                JSONObject t = targets.optJSONObject(i); if (t != null) list.add(t);
            }
            list.removeIf(t -> (opp45Tier >= 0 && t.optInt("tier45", -1) != opp45Tier)
                    || (opp45Shape >= 0 && t.optInt("layout", -1) != opp45Shape));
            Collections.sort(list, (a, b) -> Integer.compare(a.optInt("level"), b.optInt("level")));
            text(c, list.size() + " adversaire(s) affiché(s) — du plus faible au plus fort",
                    3, y + 4, 3.1f, 0xFFFFE58A, true); y += 7;
            if (list.isEmpty()) {
                text(c, "Aucun adversaire pour l'instant.", 3, y + 6, 3.8f, Color.WHITE, false);
                return y + 14;
            }
            for (int i = 0; i < list.size(); i++) {
                JSONObject t = list.get(i);
                float x = 3 + (i % 2) * 48; if (i % 2 == 0 && i > 0) y += 37;
                card(c, x, y, 46, 35, t.optBoolean("revenge") ? 0xE64A1026 : 0xCC17082E);
                drawRaidAsset25(c, "buildings", Math.floorMod(t.optInt("layout", i) * 3 + i, 12),
                        x + 1, y + 1, 13, 14);
                drawRaidAsset25(c, "pets_hd", Math.floorMod(t.optInt("seed", i) + i * 5, 32),
                        x + 12, y + 5, 10, 10);
                text(c, trunc(t.optString("owner", t.optString("name")), 22),
                        x + 23, y + 5.5f, 3.8f, Color.WHITE, true);
                text(c, "Niv." + t.optInt("level") + " • " + t.optString("layout_name", "Forme")
                                + " • " + trunc(t.optString("guild"), 14),
                        x + 23, y + 10, 3.0f, 0xFFD8B4FE, false);
                text(c, "🏆 " + t.optString("league", "Bronze Leaf") + " • "
                                + t.optInt("league_points") + " pts",
                        x + 23, y + 14, 3.0f, 0xFFFFE58A, false);
                bar(c, x + 2, y + 16.5f, 30, 3.2f,
                        Math.max(0f, Math.min(1f, t.optInt("progression") / 100f)), 0xFF22C55E);
                text(c, t.optInt("progression") + "% " + (t.optInt("trend") > 0 ? "▲"
                                : t.optInt("trend") < 0 ? "▼" : "■"),
                        x + 33.5f, y + 19.4f, 3.0f, 0xFFA7F3D0, true);
                text(c, "⚔️" + t.optInt("power") + " 🛡️" + t.optInt("defense_power")
                                + " 🏠" + t.optInt("buildings") + " 🧱" + t.optInt("walls")
                                + " 🗼" + t.optInt("towers") + " 🐉" + t.optInt("pets"),
                        x + 2, y + 23.5f, 2.95f, Color.WHITE, false);
                text(c, "Historique : " + t.optInt("history") + " visite(s)/scout(s)"
                                + (t.optBoolean("revenge") ? " • ↩️ revanche dispo" : "")
                                + (t.optBoolean("shield_active") ? " • 🛡️ bouclier" : ""),
                        x + 2, y + 27, 2.85f, 0xFF67E8F9, false);
                final JSONObject ft = t;
                button(c, x + 1.5f, y + 28.5f, 14, 5.8f, "👀 Visiter 3D", 0xFF1565C0,
                        () -> visitOpponent44(ft, "visit"));
                button(c, x + 16.5f, y + 28.5f, 13, 5.8f, "🔭 Scout", 0xFF312E81,
                        () -> visitOpponent44(ft, "scout"));
                button(c, x + 30.5f, y + 28.5f, 14, 5.8f,
                        t.optBoolean("revenge") ? "↩️ Revanche" : "⚔️ Raid", 0xFFB91C1C,
                        () -> { scout44 = false;
                            command("opponent44", extra("bot_id", ft.optString("bot_id"),
                                    "action", ft.optBoolean("revenge") ? "revenge" : "visit"), false);
                            startRaid25(ft, ft.optBoolean("revenge") ? "revenge" : "world"); });
            }
            return y + 40;
        }
        private void drawModeTile26(Canvas c, float x, float y, float w, float h, int mode,
                                    String title, String sub, String group, int art, int color) {
            card(c,x,y,w,h,color);
            drawRaidAsset25(c,group,art,x+0.7f,y+0.7f,w-1.4f,h-7.2f);
            card(c,x+0.7f,y+h-6.6f,w-1.4f,5.9f,0xE605030D);
            textCenterFit(c,title,x+w/2,y+h-3.9f,3.15f,0xFFFFE58A,true,w-2.5f);
            textCenterFit(c,sub,x+w/2,y+h-1.15f,2.15f,Color.WHITE,false,w-2.5f);
            touch(x,y,w,h,()->openMode26(mode));
        }
        // 29 : une entrée de rangée menu (icône + libellé court + action).
        private void menuChip29(Canvas c, float x, float y, float w, float h,
                                String icon, String label, int color, Runnable action) {
            card(c, x, y, w, h, color);
            textCenter(c, icon, x + w / 2, y + h * 0.46f, 4.4f, Color.WHITE, true);
            textCenterFit(c, label, x + w / 2, y + h - 1.6f, 2.55f, 0xFFFFE58A, true, w - 1.2f);
            touch(x, y, w, h, action);
        }
        // ===== 46 RASSEMBlEMENT : recherche universelle, favoris, récents,
        // barre rapide collante (onglets contextuels + ancres + retour haut).
        private JSONObject modes46() {
            JSONObject m = state == null ? null : state.optJSONObject("modes46");
            return m == null ? new JSONObject() : m;
        }
        private java.util.List<String> strList46(String key) {
            java.util.List<String> out = new ArrayList<>();
            JSONArray a = modes46().optJSONArray(key);
            if (a != null) for (int i = 0; i < a.length(); i++) {
                String v = a.optString(i, "");
                if (!v.isEmpty() && !out.contains(v)) out.add(v);
            }
            return out;
        }
        private String norm46(String v) {
            if (v == null) return "";
            String n = java.text.Normalizer.normalize(v, java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
            return n.replace("œ", "oe").replace("æ", "ae");
        }
        private String[] route46(String id) {
            for (String[] r : ROUTES37) if (r[0].equals(id)) return r;
            return null;
        }
        private void toggleFav46(String id) {
            boolean fav = strList46("favorites").contains(id);
            command("v46_nav", extra("action", fav ? "unfav" : "fav", "route", id), false);
            toast(fav ? "☆ Retiré des favoris" : "⭐ Ajouté aux favoris");
            invalidate();
        }
        private void openSearch46(int show) {
            search46Show = show;
            command("v46_quick", extra("action",
                    show == 1 ? "fav" : show == 2 ? "recent" : "search"), false);
            goScreen(SCR_SEARCH46, show == 1 ? "Mes favoris" : show == 2 ? "Récents"
                    : "Recherche universelle",
                    "Modes, tes pets et bâtiments en un seul endroit…", "🔍");
        }
        private float drawSearch46(Canvas c, float y) {
            anchor46("Recherche", y);
            text(c, "🔍 Recherche universelle — tout, sans descendre", 3, y + 5, 4.8f, Color.WHITE, true); y += 8;
            button(c, 3, y, 62, 8.5f, search46Query.isEmpty()
                            ? "🔎 Touche pour chercher (raid, œuf, habitat, pet…)"
                            : "🔎 « " + search46Query + " » — toucher pour changer",
                    0xE6312E81, () -> textDialog("Rechercher partout", search46Query, v -> {
                        search46Query = v == null ? "" : v.trim(); scroll = 0;
                        command("v46_search", extra("query", search46Query), false);
                        invalidate();
                    }));
            button(c, 66.5f, y, 14, 8.5f, "✕ Effacer", 0xE637474F,
                    () -> { search46Query = ""; scroll = 0; invalidate(); });
            button(c, 82, y, 15, 8.5f, "☰ Menu", 0xE66D28D9,
                    () -> { screen = SCR_MENU; scroll = scrollFor(screen); invalidate(); });
            y += 11;
            String[] shows = {"Tout", "⭐ Favoris", "🕘 Récents"};
            for (int i = 0; i < 3; i++) {
                final int sh = i;
                button(c, 3 + i * 31.5f, y, 30f, 7.5f, shows[i],
                        search46Show == i ? 0xFFF59E0B : 0xE6312E81,
                        () -> { search46Show = sh; scroll = 0; invalidate(); });
            }
            String[] hubs = {"Tous hubs", "🏰 Royaume", "⚔️ Guerre", "🐉 Pets", "🎮 Jeux", "⭐ Légende"};
            float hubW = (94f - 5 * 1.4f) / 6f;
            for (int i = 0; i < hubs.length; i++) {
                final int hub = i - 1;
                button(c, 3 + i * (hubW + 1.4f), y + 9f, hubW, 7.5f, hubs[i],
                        search46Hub == hub ? 0xFFF59E0B : 0xE6241B4D,
                        () -> { search46Hub = hub; scroll = 0; invalidate(); });
            }
            y += 19;
            java.util.List<String> favs = strList46("favorites");
            java.util.List<String> recents = strList46("recents");
            String q = norm46(search46Query);
            java.util.List<String[]> results = new ArrayList<>();
            if (search46Show == 2) {
                for (String id : recents) { String[] r = route46(id); if (r != null) results.add(r); }
            } else {
                for (String[] r : ROUTES37) {
                    if (search46Show == 1 && !favs.contains(r[0])) continue;
                    results.add(r);
                }
            }
            results.removeIf(r -> (search46Hub >= 0 && Integer.parseInt(r[1]) != search46Hub)
                    || (!q.isEmpty() && !norm46(r[3] + " " + r[0] + " " + HUB37[Integer.parseInt(r[1])]).contains(q)));
            anchor46("Modes", y);
            text(c, (search46Show == 1 ? "⭐ Tes favoris" : search46Show == 2 ? "🕘 Récents"
                            : "☰ Modes et entrées") + " — " + results.size() + " résultat(s), ☆ pour épingler",
                    3, y + 4, 3.6f, 0xFFFFE58A, true); y += 7;
            if (results.isEmpty())
                text(c, search46Show == 1 ? "Aucun favori pour l'instant : touche ☆ sur une entrée."
                        : search46Show == 2 ? "Rien de récent : ouvre un mode, il apparaîtra ici."
                        : "Aucun mode ne correspond. Essaie « raid », « oeuf », « habitat »…",
                        3, y + 4, 3.4f, 0xFFD8B4FE, false);
            int cols = 3;
            float cw = (94f - (cols - 1) * 1.6f) / cols;
            for (int i = 0; i < results.size(); i++) {
                String[] r = results.get(i);
                float x = 3 + (i % cols) * (cw + 1.6f);
                float yy = y + (i / cols) * 11.4f;
                final String rid = r[0];
                boolean fav = favs.contains(rid);
                card(c, x, yy, cw, 10.2f, fav ? 0xE64A2C00 : 0xE617082E);
                textCenterFit(c, r[2] + " " + r[3], x + cw / 2 - 2.5f, yy + 4.6f, 3.4f,
                        Color.WHITE, true, cw - 9f);
                textCenterFit(c, HUB37[Integer.parseInt(r[1])], x + cw / 2 - 2.5f, yy + 8.6f,
                        2.7f, 0xFFA5B4FC, false, cw - 9f);
                touch(x, yy, cw - 8.5f, 10.2f, () -> openRoute37(rid));
                button(c, x + cw - 8f, yy + 1.2f, 7f, 7.8f, fav ? "★" : "☆",
                        fav ? 0xFFF59E0B : 0xE637474F, () -> toggleFav46(rid));
            }
            y += ((results.size() + cols - 1) / cols) * 11.4f + 3f;
            // 48 accès directs : boutique unique + onglets, expéditions,
            // récolte pleine, météo, équipes par jeu.
            {
                java.util.List<Object[]> quick48 = new ArrayList<>();
                String[][] shopKeys48 = {
                        {"boutique magasin shop store acheter achat", "🛍️ Boutique"},
                        {"oeuf oeufs egg", "🥚 Boutique › Œufs"},
                        {"nourriture manger food pack", "🍖 Boutique › Nourriture"},
                        {"objet objets carte guilde coffre", "🎒 Boutique › Objets"},
                        {"batiment habitat abri agrandir ile", "🏠 Boutique › Bâtiments"},
                        {"decor decoration arbre fontaine", "🌳 Boutique › Décor"},
                        {"cosmetique theme banniere style", "✨ Boutique › Cosmétiques"},
                        {"echange trade marche vendre", "🔁 Boutique › Échange"}};
                for (int i = 0; i < shopKeys48.length; i++) {
                    final int tab = i == 0 ? 3 : i - 1;
                    if (q.isEmpty() || norm46(shopKeys48[i][0]).contains(q))
                        quick48.add(new Object[]{shopKeys48[i][1],
                                (Runnable) () -> openBoutique48(tab)});
                }
                if (q.isEmpty() || norm46("expedition expeditions envoyer voyage").contains(q))
                    quick48.add(new Object[]{"🧭 Expéditions",
                            (Runnable) () -> openRoute37("expeditions48")});
                if (q.isEmpty() || norm46("recolte recolter plein pleine or habitat").contains(q))
                    quick48.add(new Object[]{"🪙 Récoltes (" + harvest48FullCount() + " pleine(s))",
                            (Runnable) () -> goScreen(SCR_BUILD45, "Bâtiments & habitats",
                                    "Récoltes pleines et production…", "🏠")});
                if (q.isEmpty() || norm46("meteo temps bonus jour").contains(q))
                    quick48.add(new Object[]{"🌤️ Météo : " + weather48()[0],
                            (Runnable) () -> goScreen(SCR_WORLD3D, "Royaume",
                                    "Météo du jour dans le royaume…", "🏰")});
                if (q.isEmpty() || norm46("equipe equipes pets inventaire choisir").contains(q))
                    quick48.add(new Object[]{"🐉 Équipes par jeu",
                            (Runnable) () -> goScreen(SCR_TEAM, "Équipe",
                                    "Équipes raid, arène, combat, mini-jeux, expédition…", "🃏")});
                if (!quick48.isEmpty()) {
                    anchor46("Accès directs", y);
                    text(c, "⚡ Accès directs — boutique unique, expéditions, récoltes",
                            3, y + 4, 3.6f, 0xFFFFE58A, true); y += 7;
                    for (int i = 0; i < quick48.size(); i++) {
                        float x = 3 + (i % 3) * (cw + 1.6f);
                        float yy = y + (i / 3) * 11.4f;
                        final Runnable act = (Runnable) quick48.get(i)[1];
                        button(c, x, yy, cw, 10.2f, (String) quick48.get(i)[0],
                                0xE64A148C, act::run);
                    }
                    y += ((quick48.size() + 2) / 3) * 11.4f + 3f;
                }
            }
            if (!q.isEmpty()) {
                // Tes pets possédés qui correspondent : fiche directe.
                java.util.List<JSONObject> pets = new ArrayList<>();
                JSONArray dragons = arr("dragons");
                for (int i = 0; i < dragons.length() && pets.size() < 6; i++) {
                    JSONObject d = dragons.optJSONObject(i);
                    if (d != null && norm46(d.optString("name")).contains(q)) pets.add(d);
                }
                if (!pets.isEmpty()) {
                    anchor46("Tes pets", y);
                    text(c, "🐉 Tes pets — touche pour la fiche", 3, y + 4, 3.6f, 0xFFFFE58A, true); y += 7;
                    for (int i = 0; i < pets.size(); i++) {
                        JSONObject d = pets.get(i);
                        float x = 3 + (i % 3) * (cw + 1.6f);
                        float yy = y + (i / 3) * 11.4f;
                        final int did = d.optInt("id");
                        button(c, x, yy, cw, 10.2f,
                                "🐉 " + d.optString("name") + " Niv." + d.optInt("level"),
                                0xE6065F46, () -> openPetDetailDragon(did, null));
                    }
                    y += ((pets.size() + 2) / 3) * 11.4f + 3f;
                }
                // Bâtiments/habitats/tours qui correspondent : détail direct.
                java.util.List<JSONObject> builds = new ArrayList<>();
                JSONArray ba = modes45().optJSONArray("buildings");
                if (ba != null) for (int i = 0; i < ba.length() && builds.size() < 6; i++) {
                    JSONObject b = ba.optJSONObject(i);
                    if (b != null && norm46(b.optString("name") + " " + b.optString("role")).contains(q))
                        builds.add(b);
                }
                if (!builds.isEmpty()) {
                    anchor46("Bâtiments", y);
                    text(c, "🧱 Bâtiments, habitats & tours — touche pour le détail",
                            3, y + 4, 3.6f, 0xFFFFE58A, true); y += 7;
                    for (int i = 0; i < builds.size(); i++) {
                        JSONObject b = builds.get(i);
                        float x = 3 + (i % 3) * (cw + 1.6f);
                        float yy = y + (i / 3) * 11.4f;
                        final String bid = b.optString("id");
                        button(c, x, yy, cw, 10.2f,
                                b.optString("icon", "🧱") + " " + b.optString("name"),
                                0xE62E7D32, () -> {
                                    building45Id = bid; scroll = 0;
                                    goScreen(SCR_BUILD45, "Bâtiment",
                                            "Identité, stats, compétence et pets…", "🏠");
                                });
                    }
                    y += ((builds.size() + 2) / 3) * 11.4f + 3f;
                }
            }
            return y + 6;
        }
        // Barre rapide collante 46 : toujours visible sous l'en-tête, jamais
        // besoin de descendre tout en bas pour les infos/actions du moment.
        private void drawQuickBar46(Canvas c, float left, float right) {
            float y = 10f, h = 7.4f, W = right - left;
            card(c, left, y - 0.4f, W, h + 0.8f, 0xE605030D);
            java.util.List<String[]> chips = new ArrayList<>(); // label, action id
            java.util.List<Runnable> acts = new ArrayList<>();
            // Onglets contextuels d'abord (remplacent les rangées du contenu).
            if (screen == SCR_EGGS || screen == SCR_INDEX || screen == SCR_BREED) {
                String[] tabs = {"🥚 Œufs", "📖 Index", "💞 Élevage"};
                int[] targets = {SCR_EGGS, SCR_INDEX, SCR_BREED};
                for (int i = 0; i < 3; i++) {
                    final int idx = i;
                    chips.add(new String[]{tabs[i], screen == targets[i] ? "on" : ""});
                    acts.add(() -> { eggsTab15 = idx; goScreen(targets[idx], tabs[idx],
                            "Œufs, index et élevage réunis…", "🥚"); });
                }
            } else if (screen == SCR_BUILD45) {
                String[] tabs = {"Tous", "🏰 Royaume", "🌿 Habitats", "🗼 Tours"};
                for (int i = 0; i < 4; i++) {
                    final int tab = i;
                    chips.add(new String[]{tabs[i], building45Tab == i && building45Id.isEmpty() ? "on" : ""});
                    acts.add(() -> { building45Tab = tab; building45Id = ""; scroll = 0; invalidate(); });
                }
            } else if (screen == SCR_OPP44) {
                String[] tiers = {"Tous niv.", "2-20", "21-40", "41-60", "61-80", "81-98"};
                for (int i = 0; i < tiers.length; i++) {
                    final int tier = i - 1;
                    chips.add(new String[]{tiers[i], opp45Tier == tier ? "on" : ""});
                    acts.add(() -> { opp45Tier = tier; scroll = 0; invalidate(); });
                }
            } else if (screen == SCR_STRATEGY) {
                String[] tabs = {"🏗️ Bâtim.", "🃏 Format.", "🔨 Forge", "⚔️ Attaq.", "🎮 Jeux", "🏝️ Île"};
                int[] tabIdx = {0, 1, 3, 4, 10, 11};
                for (int i = 0; i < tabs.length; i++) {
                    final int tab = tabIdx[i];
                    chips.add(new String[]{tabs[i], strategyTab == tab ? "on" : ""});
                    acts.add(() -> { strategyTab = tab; scroll = 0; invalidate(); });
                }
            } else if (screen == SCR_DRAGONS) {
                chips.add(new String[]{"🐉 Choisir", ""});
                acts.add(() -> openPick44("menu", SCR_DRAGONS));
                chips.add(new String[]{"🃏 Équipe", ""});
                acts.add(() -> openRoute37("equipe"));
                chips.add(new String[]{"💞 Élevage", ""});
                acts.add(() -> openRoute37("elevage"));
                chips.add(new String[]{"🥚 Index", ""});
                acts.add(() -> openRoute37("oeufs"));
            } else if (screen == SCR_BATTLE) {
                chips.add(new String[]{"🃏 Arène", ""});
                acts.add(() -> openRoute37("arene"));
                chips.add(new String[]{"◆ Raid", ""});
                acts.add(() -> openRoute37("raid"));
                chips.add(new String[]{"👀 Advers.", ""});
                acts.add(() -> openRoute37("adversaires44"));
                chips.add(new String[]{"🎮 Jeux", ""});
                acts.add(() -> openRoute37("jeux"));
            } else {
                // Ancres de sections de l'écran courant (max 4, hors 1re).
                int shown = 0;
                for (int i = 1; i < anchorNames46.size() && shown < 4; i++) {
                    final float ay = anchorYs46.get(i);
                    chips.add(new String[]{"⚓ " + anchorNames46.get(i), ""});
                    acts.add(() -> {
                        scroll = Math.max(0f, ay - 19.8f);
                        command("v46_quick", extra("action", "anchor"), false);
                        invalidate();
                    });
                    shown++;
                }
                if (shown == 0) {
                    chips.add(new String[]{"⭐ Favoris", ""});
                    acts.add(() -> openSearch46(1));
                    chips.add(new String[]{"🕘 Récents", ""});
                    acts.add(() -> openSearch46(2));
                }
            }
            chips.add(new String[]{"⬆ Haut", ""});
            acts.add(() -> {
                scroll = 0; saveScroll();
                command("v46_quick", extra("action", "top"), false);
                invalidate();
            });
            chips.add(new String[]{"🔍 Chercher", ""});
            acts.add(() -> openSearch46(0));
            int n = chips.size();
            float gap = 1.1f;
            float cw = (W - 2f - (n - 1) * gap) / n;
            for (int i = 0; i < n; i++) {
                final Runnable act = acts.get(i);
                button(c, left + 1f + i * (cw + gap), y, cw, h, chips.get(i)[0],
                        "on".equals(chips.get(i)[1]) ? 0xFFF59E0B
                                : i >= n - 2 ? 0xE66D28D9 : 0xE6312E81, act);
            }
            // Progression de lecture : fine barre sous la barre rapide.
            float maxS = Math.max(1f, contentHeight - (viewH() - 26.8f));
            float ratio = Math.max(0f, Math.min(1f, scroll / maxS));
            paint.setColor(0xFF22D3EE);
            c.drawRect((left + 1f) * u(), (y + h + 0.15f) * u(),
                    (left + 1f + (W - 2f) * ratio) * u(), (y + h + 0.55f) * u(), paint);
        }
        private void drawMainMenu(Canvas c) {
            // 46 MENU RASSEMBLÉ, ZÉRO DÉBORDEMENT : tout est calculé depuis
            // la largeur W et la hauteur utile navTop (paysage large/étroit,
            // portrait haut). Visible : recherche, 2 portails 4D/5D énormes,
            // 5 hubs (Royaume/Guerre/Pets/Jeux/Légende), pet 2D qui marche,
            // 6 actions contextuelles du pet. Avant : 18 boutons + nav.
            // Après : 14 boutons + nav, aucun doublon (Royaume/Œufs = nav,
            // Adversaires/Arène/Bâtiments/Élevage/Style/Invocation = hubs).
            float left = -ox() / u(), right = left + getWidth() / u(), hU = viewH(), W = right - left;
            float navTop = hU - 9f;
            drawAnime43Cover(c, "menu2d", left, 0, W, navTop);
            JSONObject m45 = modes45();
            int menuEl45 = Math.max(0, Math.min(9, m45.optInt("menu_element", 2)));
            int theme45 = elementColor(menuEl45);
            paint.setColor((0x38 << 24) | (theme45 & 0xFFFFFF));
            c.drawRect(left * u(), 0, right * u(), navTop * u(), paint);
            paint.setShader(new LinearGradient(0, 0, 0, navTop * u(),
                    (0x55 << 24) | (theme45 & 0xFFFFFF), 0x00000000, Shader.TileMode.CLAMP));
            c.drawRect(left * u(), 0, right * u(), navTop * 0.55f * u(), paint);
            paint.setShader(null);
            paint.setColor(0x2E05030D); c.drawRect(left * u(), 0, right * u(), navTop * u(), paint);
            // Bandeau haut borné : titre | recherche | profil/ressources.
            float resW = Math.min(41f, W * 0.38f), searchW = Math.min(24f, W * 0.22f);
            float titleW = Math.max(18f, W - resW - searchW - 8f);
            textW(c, "LEAF OF LEGEND", left + 3, 6.4f, 5.4f, Color.WHITE, true, titleW);
            textW(c, "46 • tout rassemblé, rien ne déborde", left + 3, 10.2f, 2.7f,
                    0xFFA5B4FC, false, titleW);
            button(c, left + 3 + titleW + 1.5f, 1.2f, searchW, 9.2f, "🔍 Chercher",
                    0xE66D28D9, () -> openSearch46(0));
            card(c, right - resW - 2, 1.2f, resW, 9.2f, 0xD90A0618);
            textCenterFit(c, "👤 " + state.optString("profile", "Royaume") + "  Niv." + state.optInt("player_level"),
                    right - resW / 2 - 2, 5.0f, 3.0f, Color.WHITE, true, resW - 2);
            textCenterFit(c, "🪙" + compactNum(state.optLong("gold")) + "   💎" + compactNum(state.optLong("gems"))
                    + "   🍖" + compactNum(state.optLong("food")) + "   🔮" + compactNum(state.optLong("orbs")),
                    right - resW / 2 - 2, 8.8f, 3.0f, 0xFFFFD54F, true, resW - 2);
            // Portails 4D/5D énormes, hauteur proportionnelle bornée.
            float portalY = 11.6f;
            float portalH = Math.max(12.5f, Math.min(16.5f, navTop * 0.23f));
            float portalW = (W - 5.2f) / 2f;
            drawAnime43Cover(c, "mmo4d", left + 2, portalY, portalW, portalH);
            card(c, left + 2, portalY, portalW, portalH, 0x3317082E);
            textCenterFit(c, "🕰️ MONDE MMO 4D", left + 2 + portalW / 2,
                    portalY + portalH * 0.52f, 5.6f, 0xFFFFE58A, true, portalW - 3);
            textCenterFit(c, "4 couches de temps • échos • portails • guilde simulée",
                    left + 2 + portalW / 2, portalY + portalH * 0.82f, 2.9f,
                    Color.WHITE, true, portalW - 3);
            touch(left + 2, portalY, portalW, portalH, () -> openDimensions43(0));
            drawAnime43Cover(c, "wild5d", left + 3.2f + portalW, portalY, portalW, portalH);
            card(c, left + 3.2f + portalW, portalY, portalW, portalH, 0x3317082E);
            textCenterFit(c, "🌌 MONDE SAUVAGE 5D", left + 3.2f + portalW * 1.5f,
                    portalY + portalH * 0.52f, 5.6f, 0xFFA7F3D0, true, portalW - 3);
            textCenterFit(c, "Village, rivières, ponts, pets à capturer",
                    left + 3.2f + portalW * 1.5f, portalY + portalH * 0.82f, 2.9f,
                    Color.WHITE, true, portalW - 3);
            touch(left + 3.2f + portalW, portalY, portalW, portalH,
                    () -> openRoute37("wild5d44"));
            // 5 hubs, grandes entrées : tout le reste vit dedans.
            float hubY = portalY + portalH + 1.4f;
            float hubH = Math.max(8.5f, Math.min(11f, navTop * 0.14f));
            float hubW = (W - 4f - 4 * 1.3f) / 5f;
            int[] hubCols = {0xE62E7D32, 0xE6B91C1C, 0xE68E24AA, 0xE61565C0, 0xE6AD1457};
            for (int ci = 0; ci < 5; ci++) {
                final int cat = ci;
                int count = 0;
                for (String[] r : ROUTES37) if (Integer.parseInt(r[1]) == ci) count++;
                float x = left + 2 + ci * (hubW + 1.3f);
                card(c, x, hubY, hubW, hubH, hub46Open == ci ? 0xFFF59E0B : hubCols[ci]);
                textCenterFit(c, HUB37[ci], x + hubW / 2, hubY + hubH * 0.48f, 4.1f,
                        Color.WHITE, true, hubW - 1.6f);
                textCenterFit(c, count + " entrées", x + hubW / 2, hubY + hubH * 0.82f,
                        2.7f, 0xFFFFE58A, true, hubW - 1.6f);
                touch(x, hubY, hubW, hubH, () -> {
                    hub46Open = hub46Open == cat ? -1 : cat;
                    menuSummon43 = false; invalidate();
                });
            }
            // Pet choisi : équipe d'abord, sinon premier possédé (inchangé 44/45).
            java.util.List<JSONObject> owned43 = new ArrayList<>();
            JSONArray all43 = arr("dragons");
            for (int pass = 0; pass < 2; pass++)
                for (int i = 0; i < all43.length(); i++) {
                    JSONObject d = all43.optJSONObject(i); if (d == null) continue;
                    if ((pass == 0) != (d.optInt("deck_slot", -1) >= 0)) continue;
                    owned43.add(d);
                }
            JSONObject modes43 = state.optJSONObject("modes43");
            int chosenMenu44 = chosen44("menu");
            if (dragonById(chosenMenu44) != null) menuPet40Id = chosenMenu44;
            else if (dragonById(menuPet40Id) == null && modes43 != null)
                menuPet40Id = modes43.optInt("menu_pet", -1);
            if (dragonById(menuPet40Id) == null && !owned43.isEmpty())
                menuPet40Id = owned43.get(0).optInt("id");
            JSONObject pet43 = dragonById(menuPet40Id);
            if (menu43Pos < 0) {
                menu43Pos = modes43 == null ? 500f : modes43.optInt("menu_x", 500);
                menu43Target = menu43Pos;
            }
            float speed43 = calmMode() ? 60f : 7f;
            if (Math.abs(menu43Target - menu43Pos) > 1f) {
                float step = Math.signum(menu43Target - menu43Pos)
                        * Math.min(Math.abs(menu43Target - menu43Pos), speed43);
                menu43Pos += step;
                menu43Flip = step < 0;
            }
            float bottomBarH = 8.2f;
            float by43 = navTop - bottomBarH - 0.8f;
            float pathY = by43 - 6.5f;
            float petX = left + 9f + (W - 18f) * (menu43Pos / 1000f);
            float petSize = Math.max(7.5f, Math.min(12.5f, navTop * 0.18f));
            boolean walking = Math.abs(menu43Target - menu43Pos) > 2f;
            float bob43 = walking && !calmMode()
                    ? -(float) Math.abs(Math.sin(System.currentTimeMillis() / 130.0)) * 1.1f : 0f;
            // Décor œuf/pet 45, petit, au-dessus du chemin à droite.
            drawAnime45Contain(c, String.format("egg%02d", menuEl45),
                    right - 6.5f, pathY - petSize * 0.55f, 9, 10);
            textCenterFit(c, "egg".equals(m45.optString("menu_source"))
                            ? "Décor : ton œuf" : "Décor : ton pet",
                    right - 6.5f, pathY + 1.2f, 2.4f, Color.WHITE, true, 14);
            for (int seg = 0; seg < 10; seg++) {
                final int target43 = seg * 111;
                touch(left + 2 + seg * (W - 4f) / 10f, pathY - petSize * 0.4f,
                        (W - 4f) / 10f, petSize * 1.5f, () -> {
                            menu43Target = Math.max(0, Math.min(1000, target43));
                            command("dim43_move", extra("x", (int) menu43Target,
                                    "pet_id", menuPet40Id), false);
                            invalidate();
                        });
            }
            if (pet43 != null) {
                menuPet40X = petX - petSize; menuPet40Y = pathY - petSize;
                menuPet40W = petSize * 2; menuPet40H = petSize * 1.9f;
                // 50 pet du Menu en facettes IA : pose joie/repas après
                // interaction, sinon profil selon le sens de marche.
                long reactAge50 = System.currentTimeMillis() - menuReact40Start;
                int menuPose50 = reactAge50 < 2600
                        ? ("nourrir".equals(menuReact40) ? Facet50.POSE_EAT
                                : Facet50.POSE_JOY)
                        : -1;
                boolean menuDrawn50 = menuPose50 >= 0
                        ? drawPose50(c, petArt48(pet43), pet43.optInt("stage"),
                                menuPose50, petX, pathY + petSize * 0.78f + bob43,
                                petSize * 1.7f * menuPet40Zoom,
                                pet43.optBoolean("shiny") ? Facet50.shinyTint() : null)
                        : drawTurn49(c, petArt48(pet43), pet43.optInt("stage"),
                                menu43Flip ? 6 : 2, petX,
                                pathY + petSize * 0.78f + bob43,
                                petSize * 1.7f * menuPet40Zoom,
                                pet43.optBoolean("shiny"));
                if (!menuDrawn50)
                    drawDragonEx(c, petX, pathY + bob43, petSize * menuPet40Zoom,
                            speciesOf(pet43.optString("species")), pet43.optInt("stage"),
                            menu43Flip, pet43);
                card(c, petX - 17, pathY + petSize * 0.82f, 34, 6.4f, 0xCC0A0618);
                textCenterFit(c, "♥ " + pet43.optString("name") + " • Niv." + pet43.optInt("level")
                                + " • lien " + pet43.optInt("bond") + "/100",
                        petX, pathY + petSize * 0.82f + 4.4f, 3.0f, 0xFFFFE58A, true, 33);
            } else {
                drawArtCellAnim(c, 8, petX, pathY, petSize, false, 6, 9, 4, 0.85f);
            }
            // Barre d'actions du pet : largeurs proportionnelles, jamais dehors.
            String[] acts46 = {"◀ Marcher", "Marcher ▶", "🐉 Choisir mon pet",
                    "⚽ Jouer", "🍖 Nourrir", "⚔️ 1 VS 1"};
            float[] frac46 = {0.13f, 0.13f, 0.22f, 0.16f, 0.16f, 0.16f};
            float ax = left + 2f, avail46 = W - 4f - 5 * 1.2f;
            for (int i = 0; i < acts46.length; i++) {
                float aw = avail46 * frac46[i] / 0.96f;
                final int ai = i;
                if (ai >= 3 && pet43 == null) { ax += aw + 1.2f; continue; }
                button(c, ax, by43, aw, bottomBarH, acts46[i],
                        ai < 2 ? 0xE60891B2 : ai == 2 ? 0xE63949AB
                                : ai == 3 ? 0xE617082E : ai == 4 ? 0xE6EF6C00 : 0xE6B91C1C,
                        () -> {
                            if (ai == 0 || ai == 1) {
                                menu43Target = Math.max(0, Math.min(1000,
                                        menu43Target + (ai == 0 ? -180 : 180)));
                                command("dim43_move", extra("x", (int) menu43Target,
                                        "pet_id", menuPet40Id), false);
                                invalidate();
                            } else if (ai == 2) openPick44("menu", SCR_MENU);
                            else if (ai == 3) interact40(pet43, "jouer");
                            else if (ai == 4) interact40(pet43, "nourrir");
                            else startDuel40(pet43);
                        });
                ax += aw + 1.2f;
            }
            // Panneau Summon Showcase (hub Pets › Invocation ou recherche).
            if (menuSummon43) {
                float pw = Math.min(64f, W - 8f), px = left + (W - pw) / 2f;
                float py = hubY + hubH + 2f;
                card(c, px, py, pw, 25, 0xF217082E);
                textCenterFit(c, "✦ SUMMON SHOWCASE — événement de la semaine ✦",
                        px + pw / 2, py + 5f, 3.6f, 0xFFFFE58A, true, pw - 4);
                textCenterFit(c, "Duo Soleil × Lune / Épée × Bouclier selon la semaine",
                        px + pw / 2, py + 9.4f, 3.0f, Color.WHITE, false, pw - 4);
                textCenterFit(c, "Commun 34% • Peu commun 28% • Rare 20% • Épique 12% • Légendaire 6%",
                        px + pw / 2, py + 13.6f, 2.8f, Color.WHITE, true, pw - 4);
                textCenterFit(c, "×10 : Épique ou mieux garanti • gemmes gagnables, aucun argent réel",
                        px + pw / 2, py + 17.4f, 2.7f, 0xFFFFE58A, false, pw - 4);
                button(c, px + 2, py + 19, pw / 2f - 3f, 5.2f, "✦ ×1 • 12 💎", 0xFF6D28D9,
                        () -> command("summon15", extra("count", 1), true));
                button(c, px + pw / 2f + 1f, py + 19, pw / 2f - 3f, 5.2f, "✦ ×10 • 100 💎", 0xFFAD1457,
                        () -> command("summon15", extra("count", 10), true));
            }
            // Panneau hub ouvert : favoris/récents en tête, puis les entrées.
            // Borné entre la rangée hubs et la barre du pet : rien ne déborde.
            if (hub46Open >= 0 && !menuSummon43) {
                float px = left + 2f, pw = W - 4f;
                float py = hubY + hubH + 1.6f;
                float ph = Math.max(14f, by43 - py - 1.6f);
                card(c, px, py, pw, ph, 0xF217082E);
                java.util.List<String> favs = strList46("favorites");
                java.util.List<String> recents = strList46("recents");
                float stripY = py + 1.6f;
                button(c, px + 2, stripY, 20, 6.8f, "⭐ Favoris (" + favs.size() + ")",
                        0xE6AD1457, () -> openSearch46(1));
                button(c, px + 23.4f, stripY, 20, 6.8f, "🕘 Récents (" + recents.size() + ")",
                        0xE6312E81, () -> openSearch46(2));
                button(c, px + 44.8f, stripY, 20, 6.8f, "🔍 Chercher",
                        0xE66D28D9, () -> openSearch46(0));
                textCenterFit(c, HUB37[hub46Open] + " — touche une entrée, ☆ dans la recherche pour épingler",
                        px + pw - 19f, stripY + 4.6f, 2.9f, 0xFFFFE58A, true, 36f);
                java.util.List<String[]> routes = new ArrayList<>();
                for (String[] r : ROUTES37)
                    if (Integer.parseInt(r[1]) == hub46Open) routes.add(r);
                // Favoris du hub d'abord, puis récents, puis le reste.
                routes.sort((a, b) -> {
                    int sa = favs.contains(a[0]) ? 0 : recents.contains(a[0]) ? 1 : 2;
                    int sb = favs.contains(b[0]) ? 0 : recents.contains(b[0]) ? 1 : 2;
                    return Integer.compare(sa, sb);
                });
                int cols = W > 130f ? 5 : 4;
                int rows = Math.max(1, (routes.size() + cols - 1) / cols);
                float gridY = stripY + 8.4f;
                float chipH = Math.min(8.6f, Math.max(5.6f,
                        (py + ph - gridY - 1.6f - (rows - 1) * 1.3f) / rows));
                float chipW = (pw - 4f - (cols - 1) * 1.4f) / cols;
                for (int i = 0; i < routes.size(); i++) {
                    String[] r = routes.get(i);
                    float x = px + 2 + (i % cols) * (chipW + 1.4f);
                    float y = gridY + (i / cols) * (chipH + 1.3f);
                    if (y + chipH > py + ph - 0.8f) break; // borné, jamais dehors
                    final String rid = r[0];
                    button(c, x, y, chipW, chipH,
                            (favs.contains(rid) ? "★ " : "") + r[2] + " " + r[3],
                            i % 2 == 0 ? 0xD9241B4D : 0xD9312E81,
                            () -> { hub46Open = -1; openRoute37(rid); });
                }
            }
            menuRowsTop29 = pathY - petSize; menuRowsBottom29 = navTop;
        }
        private void drawMenuRow29(Canvas c, float left, float right, float y,
                                   String[][] items, Runnable[] acts, boolean firstRow) {
            float chipW = 15.2f, gap = 1.4f, chipH = 9.8f;
            float total = items.length * (chipW + gap) - gap;
            float view = right - left - 10f; // place des flèches
            float maxOff = Math.max(0f, total - view);
            float off = firstRow ? menuRowA29 : menuRowB29;
            off = Math.max(0f, Math.min(maxOff, off));
            if (firstRow) menuRowA29 = off; else menuRowB29 = off;
            c.save();
            c.clipRect((left + 5f) * u(), y * u(), (right - 5f) * u(), (y + chipH) * u());
            // 36 chips partiellement clippées : tactile limité à la partie visible.
            setTouchClip(ox() + (left + 5f) * u(), y * u(), ox() + (right - 5f) * u(), (y + chipH) * u());
            for (int i = 0; i < items.length; i++) {
                float x = left + 5f + i * (chipW + gap) - off;
                if (x + chipW < left + 5f || x > right - 5f) continue;
                menuChip29(c, x, y, chipW, chipH, items[i][0], items[i][1],
                        i % 2 == 0 ? 0xD917082E : 0xD9241B4D, acts[i]);
            }
            clearTouchClip();
            c.restore();
            button(c, left + 0.6f, y + 1.4f, 4f, 7f, "◀", 0xCC312E81,
                    () -> { if (firstRow) menuRowA29 = Math.max(0f, menuRowA29 - 33f);
                            else menuRowB29 = Math.max(0f, menuRowB29 - 33f); invalidate(); });
            button(c, right - 4.6f, y + 1.4f, 4f, 7f, "▶", 0xCC312E81,
                    () -> { if (firstRow) menuRowA29 += 33f; else menuRowB29 += 33f; invalidate(); });
        }

        private void drawIsoBuilding(Canvas c, float cx, float cy, float w, float hgt,
                                     int wall, int roof, String emoji) {
            // 22.0 bâtiment peint détouré, plus de cube isométrique.
            int idx = 0;
            if ("🪺".equals(emoji) || "🥚".equals(emoji)) idx = 5;
            else if ("🔨".equals(emoji) || "⚒️".equals(emoji)) idx = 1;
            else if ("🛡️".equals(emoji) || "⚔️".equals(emoji)) idx = 2;
            else if ("🛍️".equals(emoji) || "🧪".equals(emoji)) idx = 3;
            else if ("🗼".equals(emoji) || "🏹".equals(emoji)) idx = 4;
            drawSpriteCell(c, "buildings", idx, cx, cy + w * 0.30f, w * 1.55f);
            if (emoji != null && !emoji.isEmpty())
                textCenter(c, emoji, cx + w * 0.52f, cy - hgt - w * 0.18f, Math.min(4.2f, w * 0.30f), Color.WHITE, true);
        }

        // ---------------------------------------------------------- 9.0 Royaume isométrique presque 3D
        private float drawIsoKingdom(Canvas c, float y) {
            float sceneH = 54;
            islandSceneTop = y; islandSceneBottom = y + sceneH;
            float left = -ox() / u(), right = left + getWidth() / u();
            JSONObject isl = currentIsland();
            final int islandId = isl == null ? 0 : isl.optInt("id");
            // 10.1 : créatures/œufs GL clippés au panneau de l'île, jamais
            // sur le bandeau, les boutons Recentrer/Construire ni la fiche.
            pushGLClip(left, y, right - left, sceneH);
            addGLExclude(left + 2, y + 2, Math.min(112, right - left - 42), 7.5f);
            addGLExclude(right - 38, y + 2, 17, 7.5f);
            addGLExclude(right - 20, y + 2, 18, 7.5f);
            if (selectedPlacementUid > 0) addGLExclude(left + 2, y + sceneH - 15, 58, 13.5f);
            JSONObject world = state.optJSONObject("world");
            String weather = world == null ? "Clair" : world.optString("weather", "Clair");
            int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            boolean night = hour < 6 || hour >= 20, dusk = hour >= 17 && hour < 20;
            c.save();
            c.clipRect(left * u(), y * u(), right * u(), (y + sceneH) * u());
            drawArtCover(c, "kingdom", left, y, right - left, sceneH, 255, 0.10f);
            float t = calmMode() ? 0 : (System.currentTimeMillis() % 20000) / 20000f;
            float tileW = Math.min(11.5f, (right - left - 16) / 10.5f) * camZoom;
            float tileH = tileW * 0.5f;
            float islL = left + 6 + camX, islR = right - 6 + camX;
            float islT = y + 9 + camY, islB = y + sceneH - 4 + camY;
            if (!calmMode()) for (int i = 0; i < 20; i++) {
                float px = left + ((i * 31.7f + t * 30f) % Math.max(20f, right - left));
                float py = y + 4 + ((i * 13.9f + t * 18f) % Math.max(10f, sceneH - 8));
                paint.setColor(i % 3 == 0 ? 0xCCF0ABFC : 0xAAFFF59D);
                c.drawCircle(px * u(), py * u(), 0.30f * u(), paint);
            }
            // Toucher le sol = déplacer librement l'élément sélectionné.
            for (int gz = 0; gz < 6; gz++) for (int gx = 0; gx < 10; gx++) {
                final int ffx = (gx * 100 + 50), ffy = (gz * 160 + 80);
                float zx = islL + (islR - islL) * gx / 10f;
                float zy = islT + (islB - islT) * gz / 6f;
                touch(zx, zy, (islR - islL) / 10f, (islB - islT) / 6f, () -> {
                    if (selectedPlacementUid > 0)
                        command("move_structure", extra("island_id", islandId,
                                "uid", selectedPlacementUid, "fx", ffx, "fy", ffy), true);
                });
            }
            JSONArray placements = isl == null ? null : isl.optJSONArray("placements");
            java.util.List<JSONObject> sortedPl = new java.util.ArrayList<>();
            if (placements != null) for (int i = 0; i < placements.length(); i++) {
                JSONObject pl = placements.optJSONObject(i);
                if (pl != null) sortedPl.add(pl);
            }
            sortedPl.sort((a, b) -> Double.compare(a.optDouble("fy", 500), b.optDouble("fy", 500)));
            float[][] habFree = {{120,180},{300,120},{520,110},{760,170},{90,470},{880,460},{220,820},{700,820},{420,900},{620,900}};
            JSONArray habitats = arr("habitats");
            JSONObject selectedPl = null;
            for (int i = 0; i < habitats.length() && i < habFree.length; i++) {
                JSONObject hab = habitats.optJSONObject(i);
                if (hab == null) continue;
                float cx = islL + (islR - islL) * habFree[i][0] / 1000f;
                float cy = islT + (islB - islT) * habFree[i][1] / 1000f;
                drawHabitatParcel(c, cx, cy, tileW * 1.55f, hab);
                final int el = i;
                touch(cx - tileW * 0.8f, cy - tileW * 0.75f, tileW * 1.6f, tileW * 1.1f, () -> {
                    if (hab.optInt("level") <= 0) { openBoutique48(3); }
                    else if (hab.optLong("bank") > 0) command("collect_habitat", extra("element", el), true);
                    else { screen = SCR_DRAGONS; scroll = scrollFor(screen); invalidate(); }
                });
            }
            { // nurserie centrale libre
                float cx = (islL + islR) / 2f, cy = islT + (islB - islT) * 0.52f;
                drawIsoBuilding(c, cx, cy, tileW * 1.5f, tileW * 0.62f, 0xFFFFE58A, 0xFFEF6C00, "🪺");
                JSONArray eggs = arr("eggs");
                for (int i = 0; i < Math.min(3, eggs.length()); i++)
                    drawEggObj(c, cx - tileW * 0.4f + i * tileW * 0.4f, cy + tileH * 0.55f, tileW * 0.34f, eggs.optJSONObject(i));
                touch(cx - tileW * 0.8f, cy - tileW * 0.9f, tileW * 1.6f, tileW * 1.3f,
                        () -> { screen = SCR_BREED; scroll = scrollFor(screen); invalidate(); });
            }
            for (JSONObject pl : sortedPl) {
                float cx = islL + (islR - islL) * (float) pl.optDouble("fx", 500) / 1000f;
                float cy = islT + (islB - islT) * (float) pl.optDouble("fy", 500) / 1000f;
                String kind = pl.optString("kind");
                boolean sel = pl.optInt("uid") == selectedPlacementUid;
                if (sel) {
                    paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(2f, 0.45f * u()));
                    paint.setColor(0xFFFFD54F);
                    c.drawOval(new RectF((cx - tileW * 0.72f) * u(), (cy - tileH * 0.7f) * u(),
                            (cx + tileW * 0.72f) * u(), (cy + tileH * 0.9f) * u()), paint);
                    paint.setStyle(Paint.Style.FILL);
                    selectedPl = pl;
                }
                if ("habitat".equals(kind)) {
                    String item = pl.optString("item");
                    int e = item.isEmpty() ? 2 : Math.max(0, Math.min(9, item.charAt(item.length() - 1) - '0'));
                    JSONObject fake = new JSONObject();
                    try { fake.put("element", e); fake.put("level", 1); fake.put("housed_ids", new JSONArray()); }
                    catch (Exception ignored) {}
                    drawHabitatParcel(c, cx, cy, tileW * 1.35f, fake);
                } else if ("building".equals(kind) || "batiment".equals(kind) || "tower".equals(kind)) {
                    drawIsoBuilding(c, cx, cy, tileW * 1.25f,
                            tileW * ("tower".equals(kind) ? 1.05f : 0.78f),
                            0xFFFFE58A, "tower".equals(kind) ? 0xFF6A1B9A : 0xFFAD1457,
                            decorEmoji(pl.optString("item")));
                } else if ("arbre".equals(pl.optString("item"))) {
                    drawTree(c, cx, cy + tileH * 0.3f, tileW * 0.62f, 0xFF6D28D9);
                } else {
                    paint.setColor(0x44000000);
                    c.drawOval(new RectF((cx - tileW * 0.32f) * u(), (cy + tileH * 0.1f) * u(),
                            (cx + tileW * 0.32f) * u(), (cy + tileH * 0.5f) * u()), paint);
                    textCenter(c, decorEmoji(pl.optString("item")), cx, cy + tileH * 0.25f,
                            tileW * 0.52f, Color.WHITE, true);
                }
                textCenterFit(c, pl.optString("label", pl.optString("item")),
                        cx, cy + tileH * 0.95f, 2.4f, Color.WHITE, true, tileW * 1.7f);
                final JSONObject fpl = pl;
                touch(cx - tileW * 0.62f, cy - tileW * 0.95f, tileW * 1.24f, tileW * 1.25f, () -> {
                    selectedPlacementUid = fpl.optInt("uid"); invalidate();
                });
            }
            // Créatures qui marchent sur les chemins + habitants simulés
            JSONArray dragons = arr("dragons");
            for (int i = 0; i < Math.min(6, dragons.length()); i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d == null) continue;
                float phase = calmMode() ? (i * 0.17f) : ((System.currentTimeMillis() / 14000f + i * 0.17f) % 1f);
                boolean flip = phase >= 0.5f;
                float cx = islL + 12 + (phase < 0.5f ? phase * 2 : 2 - phase * 2) * Math.max(20, islR - islL - 24);
                float cy = islB - 9 - (i % 3) * 4.5f;
                int savedPose = poseOverride; poseOverride = 1;
                drawDragonEx(c, cx, cy, tileW * 0.52f, speciesOf(d.optString("species")),
                        d.optInt("stage"), flip, d);
                poseOverride = savedPose;
            }
            JSONArray bots = arr("bots");
            int people = 0;
            for (int i = 0; i < bots.length() && people < 3; i++) {
                JSONObject b = bots.optJSONObject(i);
                if (b == null || !b.optBoolean("simulated")) continue;
                float phase = calmMode() ? 0.3f : ((System.currentTimeMillis() / 18000f + i * 0.23f) % 1f);
                float cx = islL + 16 + phase * Math.max(20, islR - islL - 32);
                float cy = islB - 6 - people * 3f;
                drawPerson(c, cx, cy, tileW * 0.42f, b, false);
                textCenterFit(c, b.optString("name"), cx, cy + tileW * 0.42f, 2.3f, Color.WHITE, true, tileW * 1.5f);
                people++;
            }
            // Météo + nuit
            if (weather.contains("Pluie") || weather.contains("Tempête")) {
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f, 0.22f * u()));
                paint.setColor(0xAAE1F5FE);
                for (int i = 0; i < 46; i++) {
                    float rx = left + ((i * 37 + (calmMode() ? 0 : System.currentTimeMillis() / 18)) % Math.max(60, (int) (right - left)));
                    float ry = y + ((i * 29 + (calmMode() ? 0 : System.currentTimeMillis() / 11)) % (int) sceneH);
                    c.drawLine(rx * u(), ry * u(), (rx - 0.7f) * u(), (ry + 2.2f) * u(), paint);
                }
                paint.setStyle(Paint.Style.FILL);
            } else if (weather.contains("Neige")) {
                paint.setColor(0xEEFFFFFF);
                for (int i = 0; i < 40; i++) {
                    float rx = left + ((i * 41 + (calmMode() ? 0 : System.currentTimeMillis() / 60)) % Math.max(60, (int) (right - left)));
                    float ry = y + ((i * 31 + (calmMode() ? 0 : System.currentTimeMillis() / 45)) % (int) sceneH);
                    c.drawCircle(rx * u(), ry * u(), 0.3f * u(), paint);
                }
            } else if (weather.contains("Brume")) {
                paint.setColor(0x55FFFFFF);
                for (int i = 0; i < 5; i++)
                    c.drawOval(new RectF(left * u(), (y + 14 + i * 8) * u(), right * u(), (y + 20 + i * 8) * u()), paint);
            }
            if (night) { paint.setColor(0x33101A3A); c.drawRect(left * u(), y * u(), right * u(), (y + sceneH) * u(), paint); }
            c.restore();
            popGLClip();
            // Bandeau + fiche bâtiment sélectionné (devant la scène, sans la recouvrir entièrement)
            card(c, left + 2, y + 2, Math.min(112, right - left - 42), 7.5f, 0xD9123B2A);
            text(c, "🏝️ " + (isl == null ? "Ton île" : isl.optString("name")) + " • " + weather
                            + (night ? " • nuit" : dusk ? " • crépuscule" : " • jour")
                            + " • touche un bâtiment, puis le sol pour le déplacer librement",
                    left + 4, y + 6.8f, 3.1f, Color.WHITE, true);
            button(c, right - 38, y + 2, 17, 7.5f, "🎯 Recentrer", 0xFF3949AB,
                    () -> { camX = 0; camY = 0; camZoom = 1f; invalidate(); });
            button(c, right - 20, y + 2, 18, 7.5f, "🏗️ Construire", 0xFFEF6C00,
                    () -> goScreen(SCR_STRUCTURES, "Structures", "Acheter, placer, tourner, ranger…", "🏗️"));
            if (selectedPl != null) {
                float px = left + 2, py = y + sceneH - 15;
                card(c, px, py, 58, 13.5f, 0xF2123B2A);
                text(c, decorEmoji(selectedPl.optString("item")) + " "
                                + trunc(selectedPl.optString("label", selectedPl.optString("item")), 26)
                                + " • placement libre",
                        px + 2, py + 4.6f, 3.4f, Color.WHITE, true);
                text(c, "Touche le sol pour déplacer librement • Entrer = intérieur + hasard",
                        px + 2, py + 8.2f, 2.8f, 0xFFD8B4FE, false);
                final int uid = selectedPl.optInt("uid");
                final String selItem = selectedPl.optString("item","chateau");
                final String selLabel = selectedPl.optString("label", selItem);
                button(c, px + 38, py + 1.5f, 18, 5.2f, "🚪 Entrer", 0xFF7C3AED,
                        () -> openBuilding(selItem, selLabel));
                button(c, px + 38, py + 7.5f, 18, 5.2f, "↻ Tourner", 0xFF3949AB,
                        () -> command("rotate_structure", extra("island_id", islandId, "uid", uid), true));
            }
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.5f, 0.35f * u()));
            paint.setColor(0xFF0D47A1);
            c.drawRect(left*u(),y*u(),right*u(),(y+sceneH)*u(),paint);
            paint.setStyle(Paint.Style.FILL);
            return y + sceneH + 3;
        }
        private float[][] isoCorners(float originX, float originY, float tileW, float tileH) {
            // coins de la grille 12x8 : haut, droite, bas, gauche (centres de tuiles extrêmes + marge)
            return new float[][]{
                    {originX + (0 - 0) * tileW / 2f, originY - tileH * 0.2f},
                    {originX + (11 - 0) * tileW / 2f + tileW / 2f, originY + 11 * tileH / 2f + tileH / 2f},
                    {originX + (11 - 7) * tileW / 2f, originY + 18 * tileH / 2f + tileH},
                    {originX + (0 - 7) * tileW / 2f - tileW / 2f, originY + 7 * tileH / 2f + tileH / 2f}};
        }
        private void drawIsoTile(Canvas c, float cx, float cy, float tileW, float tileH, int col) {
            paint.setColor(col);
            Path tile = new Path();
            tile.moveTo(cx * u(), (cy - tileH / 2f) * u());
            tile.lineTo((cx + tileW / 2f) * u(), cy * u());
            tile.lineTo(cx * u(), (cy + tileH / 2f) * u());
            tile.lineTo((cx - tileW / 2f) * u(), cy * u());
            tile.close(); c.drawPath(tile, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(0.8f, 0.14f * u()));
            paint.setColor(0x33000000); c.drawPath(tile, paint); paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x22FFFFFF);
            Path shine = new Path();
            shine.moveTo(cx * u(), (cy - tileH / 2f) * u());
            shine.lineTo((cx + tileW / 2f) * u(), cy * u());
            shine.lineTo(cx * u(), cy * u()); shine.close(); c.drawPath(shine, paint);
        }

        private float drawIslandScene(Canvas c, float y) {
            float sceneH = 45; // paysage 6.0 : île plein écran compressée verticalement
            islandSceneTop = y; islandSceneBottom = y + sceneH;
            card(c, 2, y, 96, sceneH, 0xFF0288D1);
            c.save();
            c.clipRect(2 * u(), y * u(), 98 * u(), (y + sceneH) * u());
            // Ciel + mer + nuages
            Paint sky = new Paint();
            sky.setShader(new LinearGradient(0, y * u(), 0, (y + sceneH) * u(), 0xFF22D3EE, 0xFF0277BD, Shader.TileMode.CLAMP));
            c.drawRect(2 * u(), y * u(), 98 * u(), (y + sceneH) * u(), sky);
            float t = calmMode() ? 0 : (System.currentTimeMillis() % 20000) / 20000f;
            paint.setColor(0xE6FFFFFF);
            for (int i = 0; i < 5; i++) {
                float nx = 8 + ((i * 23 + t * 18) % 92);
                float ny = y + 5 + (i % 3) * 5;
                c.drawOval(new RectF((nx - 7) * u(), ny * u(), (nx + 7) * u(), (ny + 4.5f) * u()), paint);
                c.drawOval(new RectF((nx - 4) * u(), (ny - 2.4f) * u(), (nx + 4) * u(), (ny + 2.6f) * u()), paint);
            }
            // Vagues
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.2f, 0.32f * u()));
            paint.setColor(0x88FFFFFF);
            for (int i = 0; i < 7; i++) {
                float wy = y + 34 + i * 1.7f;
                Path wave = new Path();
                wave.moveTo(2 * u(), wy * u());
                for (int x = 2; x <= 98; x += 8)
                    wave.quadTo((x + 4) * u(), (wy - 1.1f + (float) Math.sin(t * 6 + x) * 0.5f) * u(), (x + 8) * u(), wy * u());
                c.drawPath(wave, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            // Monde transformé (balayer / zoomer)
            c.save();
            c.translate(0, y * u()); c.scale(1f, 0.52f); c.translate(0, -y * u());
            c.translate((50 + camX) * u(), (y + 43 + camY) * u());
            c.scale(camZoom, camZoom);
            c.translate(-50 * u(), -(y + 43) * u());
            // Falaise de l'île flottante
            paint.setColor(0xFF4C1D95);
            Path cliff = bezier(new float[][]{{14, y + 34}, {24, y + 30}, {76, y + 30}, {86, y + 34},
                    {82, y + 58}, {68, y + 78}, {52, y + 84}, {42, y + 76}, {24, y + 62}, {16, y + 48}, {14, y + 34}});
            cliff.close(); c.drawPath(cliff, paint);
            paint.setColor(0x33FFFFFF);
            for (int i = 0; i < 6; i++) {
                float fx = 24 + i * 10;
                Path strata = new Path();
                strata.moveTo(fx * u(), (y + 42 + (i % 2) * 5) * u());
                strata.lineTo((fx + 5) * u(), (y + 58 + (i % 3) * 4) * u());
                strata.lineTo((fx + 8) * u(), (y + 44) * u());
                strata.close(); c.drawPath(strata, paint);
            }
            // Herbe organique
            paint.setShader(new LinearGradient(0, (y + 12) * u(), 0, (y + 72) * u(), 0xFF8BC34A, 0xFF7C3AED, Shader.TileMode.CLAMP));
            Path grass = bezier(new float[][]{{50, y + 10},
                    {72, y + 12}, {88, y + 24}, {87, y + 40},
                    {86, y + 56}, {70, y + 70}, {50, y + 72},
                    {30, y + 70}, {14, y + 56}, {13, y + 40},
                    {12, y + 24}, {28, y + 12}, {50, y + 10}});
            grass.close(); c.drawPath(grass, paint);
            paint.setShader(null);
            // Texture terrain 6.0 : herbe, fleurs, rochers, ombres de nuages, arbres
            for (int i=0;i<90;i++) {
                float gx=16+((i*37)%68), gy=y+16+((i*53)%52);
                paint.setColor(i%7==0?0xFFFFF59D:i%5==0?0xFFF0ABFC:0x552E7D32);
                c.drawCircle(gx*u(),gy*u(),(i%7==0?0.55f:0.35f)*u(),paint);
            }
            paint.setColor(0x33000000);
            c.drawOval(new RectF(20*u(),(y+24)*u(),44*u(),(y+32)*u()),paint);
            c.drawOval(new RectF(58*u(),(y+48)*u(),84*u(),(y+57)*u()),paint);
            for (int i=0;i<8;i++) drawTree(c,18+i*9,y+20+(i%3)*16,4.2f,i%2==0?0xFF6D28D9:0xFF22C55E);
            paint.setColor(0xFF90A4AE);
            for (int i=0;i<7;i++) c.drawOval(new RectF((20+i*10)*u(),(y+58+(i%2)*5)*u(),(24+i*10)*u(),(y+62+(i%2)*5)*u()),paint);
            // Rivière + cascade
            strokeCurve(c, 50, y + 12, 44, y + 28, 57, y + 38, 50, y + 50, 3.6f, 0xFF29B6F6);
            strokeCurve(c, 50, y + 50, 44, y + 60, 53, y + 66, 50, y + 74, 3.2f, 0xFF29B6F6);
            strokeCurve(c, 50, y + 74, 49, y + 80, 51, y + 84, 50, y + 88, 2.6f, 0xB3E5FC);
            strokeCurve(c, 48.6f, y + 16, 43, y + 30, 55, y + 40, 48.8f, y + 50, 0.8f, 0xCCFFFFFF);
            // Chemins
            strokeCurve(c, 18, y + 58, 34, y + 52, 42, y + 58, 50, y + 52, 1.5f, 0xFFC4B5FD);
            strokeCurve(c, 82, y + 58, 66, y + 52, 58, y + 58, 50, y + 52, 1.5f, 0xFFC4B5FD);
            // Habitats en parcelles vivantes
            float[][] pos = {{22, 24}, {38, 18}, {62, 18}, {78, 24}, {18, 42}, {82, 42}, {24, 60}, {76, 60}, {38, 68}, {62, 68}};
            JSONArray habitats = arr("habitats");
            // Tri par profondeur (y croissant)
            int[] order = {1, 2, 0, 3, 4, 5, 6, 7, 8, 9};
            for (int oi : order) {
                if (oi >= habitats.length()) continue;
                JSONObject hab = habitats.optJSONObject(oi);
                if (hab == null) continue;
                float hx = pos[oi][0], hy = y + pos[oi][1];
                drawHabitatParcel(c, hx, hy, 17, hab);
                final int el = oi;
                if (hab.optInt("level") <= 0) {
                    touchScene(hx, hy, 17, 13, y, () -> { openBoutique48(3); });
                } else if (hab.optLong("bank") > 0) {
                    touchScene(hx + 7, hy - 8, 11, 11, y, () -> command("collect_habitat", extra("element", el), true));
                    touchScene(hx, hy + 2, 16, 10, y, () -> { screen = SCR_DRAGONS; scroll = scrollFor(screen); invalidate(); });
                } else {
                    touchScene(hx, hy, 17, 13, y, () -> { screen = SCR_DRAGONS; scroll = scrollFor(screen); invalidate(); });
                }
            }
            // Nurserie centrale + œufs
            paint.setColor(0xFFFFE58A);
            c.drawOval(new RectF(43 * u(), (y + 40) * u(), 57 * u(), (y + 52) * u()), paint);
            paint.setColor(0x33FFFFFF);
            c.drawOval(new RectF(44.5f * u(), (y + 41.5f) * u(), 55.5f * u(), (y + 50.5f) * u()), paint);
            JSONArray eggs = arr("eggs");
            int eggShown = Math.min(3, eggs.length());
            for (int i = 0; i < eggShown; i++) {
                JSONObject egg = eggs.optJSONObject(i);
                if (egg == null) continue;
                drawEggObj(c, 46 + i * 4.2f, y + 45, 3.6f, egg);
                if (egg.optLong("ready_in") <= 0)
                    textCenter(c, "🐣!", 46 + i * 4.2f, y + 39.5f, 3.4f, 0xFFFFE58A, true);
            }
            if (eggShown == 0) textCenter(c, "🪺 Nurserie", 50, y + 47.5f, 3.2f, Color.WHITE, true);
            else {
                JSONObject firstEgg = eggs.optJSONObject(0);
                textCenter(c, firstEgg != null && firstEgg.optLong("ready_in") <= 0 ? "🐣 Prêt à éclore !" : "⏳ " + fmtTime(firstEgg == null ? 0 : firstEgg.optLong("ready_in")),
                        50, y + 54.5f, 3.1f, 0xFFFFE58A, true);
            }
            touchScene(50, y + 46, 16, 14, y, () -> { screen = SCR_BREED; scroll = scrollFor(screen); invalidate(); });
            // Décors placés sur l'île actuelle (miniatures)
            JSONObject isl = currentIsland();
            if (isl != null) {
                JSONArray placements = isl.optJSONArray("placements");
                if (placements != null) for (int i = 0; i < placements.length(); i++) {
                    JSONObject pl = placements.optJSONObject(i);
                    if (pl == null) continue;
                    float px = 14 + pl.optInt("x") * 6.5f;
                    float py = y + 15 + pl.optInt("y") * 7.5f;
                    String kind = pl.optString("kind");
                    if ("habitat".equals(kind)) {
                        int e = Math.max(0, Math.min(9, pl.optString("item").charAt(pl.optString("item").length()-1)-'0'));
                        JSONObject fake = new JSONObject();
                        try { fake.put("element", e); fake.put("level", 1); fake.put("housed_ids", new JSONArray()); } catch(Exception ignored) {}
                        drawHabitatParcel(c, px, py, 11, fake);
                    } else if ("building".equals(kind) || "tower".equals(kind)) {
                        paint.setColor(0xFFFFE58A); c.drawRect((px-3)*u(),(py-2)*u(),(px+3)*u(),(py+4)*u(),paint);
                        paint.setColor("tower".equals(kind)?0xFF6A1B9A:0xFFAD1457);
                        Path roof=new Path(); roof.moveTo((px-4)*u(),(py-2)*u()); roof.lineTo(px*u(),(py-6)*u());
                        roof.lineTo((px+4)*u(),(py-2)*u()); roof.close(); c.drawPath(roof,paint);
                        paint.setColor(0xFFFFE58A); c.drawRect((px-1)*u(),py*u(),(px+1)*u(),(py+2.5f)*u(),paint);
                    } else textCenter(c, decorEmoji(pl.optString("item")), px, py, 4.6f, Color.WHITE, true);
                    if (pl.optInt("rot")>0) textCenter(c, "↻"+pl.optInt("rot"), px+3.5f, py-3, 2.4f, Color.WHITE, true);
                }
            }
            // Personnages simulés qui se déplacent
            JSONArray bots = arr("bots");
            int people = 0;
            for (int i = 0; i < bots.length() && people < 4; i++) {
                JSONObject b = bots.optJSONObject(i);
                if (b == null || !b.optBoolean("simulated")) continue;
                float px = 16 + (float) b.optDouble("presence_x", 50) * 0.68f;
                float py = y + 18 + (float) b.optDouble("presence_y", 40) * 0.62f;
                drawPerson(c, px, py, 4.6f, b, people == 0);
                textCenter(c, trunc(b.optString("name"), 12), px, py + 6.4f, 2.5f, Color.WHITE, true);
                final String bid = b.optString("id");
                touchScene(px, py, 10, 12, y, () -> command("bot_chat", extra("bot_id", bid), true));
                people++;
            }
            // Éclosion animée récente
            if (System.currentTimeMillis() < hatchAnimUntil && hatchDragonId > 0) {
                JSONObject baby = dragonById(hatchDragonId);
                if (baby != null) {
                    paint.setColor(0xFFFFD54F); paint.setAlpha(90);
                    c.drawCircle(50 * u(), (y + 34) * u(), 13 * u(), paint);
                    paint.setAlpha(255);
                    int savedPose = poseOverride; poseOverride = 6;
                    drawDragonEx(c, 50, y + 36, 13, speciesOf(baby.optString("species")), 0, false, baby);
                    poseOverride = savedPose;
                    textCenter(c, "🐣 " + baby.optString("name") + " est né !", 50, y + 24, 4.4f, 0xFFFFE58A, true);
                }
            }
            c.restore();
            c.restore();
            // Cadre + aide
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, 0.4f * u()));
            paint.setColor(0xFF0D47A1);
            c.drawRect(2*u(),y*u(),98*u(),(y+sceneH)*u(),paint);
            paint.setStyle(Paint.Style.FILL);
            card(c, 4, y + 2, 70, 7, 0xAA0D2B1F);
            JSONArray erasBanner = arr("eras");
            JSONObject eraBanner = erasBanner.optJSONObject(state.optInt("current_era"));
            String[] eraIcons = {"🦴","🏛️","🏰","🎨","⚙️","🏙️","🤖","🌌"};
            text(c, "🏝️ " + (isl == null ? "Ton île" : isl.optString("name")) + " • "
                            + eraIcons[state.optInt("current_era") % 8] + " "
                            + (eraBanner == null ? "" : eraBanner.optString("name") + " • " + eraBanner.optString("skin")),
                    6, y + 6.8f, 3.3f, Color.WHITE, true);
            button(c, 78, y + 2, 18, 7, "🎯 Recentrer", 0xFF3949AB, () -> { camX = 0; camY = 0; camZoom = 1f; invalidate(); });
            return y + sceneH + 3;
        }

        private void drawEgg(Canvas c, float cx, float cy, float size, int element, int rarity) {
            drawEggEx(c, cx, cy, size, element, rarity, "", 0);
        }
        private void drawEggObj(Canvas c, float cx, float cy, float size, JSONObject egg) {
            if (egg == null) { drawEgg(c, cx, cy, size, 0, 0); return; }
            JSONObject sp = speciesOf(egg.optString("species"));
            drawEggEx(c, cx, cy, size, egg.optInt("element", sp.optInt("element")),
                    egg.optInt("rarity", sp.optInt("rarity")), eggPatternOf(egg, sp),
                    egg.has("variant") ? egg.optInt("variant") : sp.optInt("variant"));
        }
        /** Œuf 5.0 : coquille dégradée, motif selon egg_pattern/rareté/élément. */
        private void drawEggEx(Canvas c, float cx, float cy, float size, int element, int rarity,
                               String pattern, int variant) {
            // 45.0 : 10 œufs différents par élément (anime45), rareté en surimpression.
            {
                float t45 = calmMode() ? 0 : (System.currentTimeMillis() % 1600) / 1600f;
                float wob45 = (float) Math.sin(t45 * Math.PI * 2 + element) * size * 0.05f;
                blob(c, cx, cy + size * 0.62f, size * 0.44f, size * 0.12f, 0x44000000);
                // 50 œuf IA facettes : 4 vues qui tournent doucement.
                Bitmap egg50 = facet50Bitmap(Facet50.eggPath(element));
                if (egg50 != null) {
                    int cell50 = egg50.getWidth() / 4;
                    int view50 = calmMode() ? 0
                            : (int) ((System.currentTimeMillis() / 1100 + element) % 4);
                    float eh = size * 1.65f, ew = eh * 256f / 320f;
                    paint.setShader(null); paint.setAlpha(255); paint.setColorFilter(null);
                    c.drawBitmap(egg50, new android.graphics.Rect(view50 * cell50, 0,
                                    (view50 + 1) * cell50, egg50.getHeight()),
                            new RectF((cx - ew / 2) * u(), (cy - eh / 2) * u(),
                                    (cx + ew / 2) * u(), (cy + eh / 2) * u()), paint);
                } else {
                    drawAnime45Contain(c, String.format("egg%02d", Math.floorMod(element, 10)),
                            cx + wob45 / Math.max(1f, u()) * 0.2f, cy, size * 1.5f, size * 1.65f);
                }
                if (rarity >= 3) drawAnime34(c, "icons", 15, cx + size * 0.48f, cy - size * 0.52f, size * 0.55f);
                if (rarity >= 4) textCenter(c, "👑", cx, cy - size * 0.95f, size * 0.42f, 0xFFFFD54F, true);
                if (true) return; // ancien rendu géométrique gardé en repli code
            }
            if (glActiveThisFrame) {
                blob(c, cx, cy + size * 0.56f, size * 0.46f, size * 0.13f, 0x55000000);
                int seed = element * 1009 + rarity * 917 + variant * 131
                        + (pattern == null ? 0 : Math.abs(pattern.hashCode()) % 10007);
                registerGLEgg(cx, cy, size, element, rarity, seed);
                return;
            }
            float t = calmMode() ? 0 : (System.currentTimeMillis() % 1600) / 1600f;
            float wobble = (float) Math.sin(t * Math.PI * 2) * size * 0.04f;
            int base = elementColor(element), acc = elementColor2(element);
            if (variant == 2) base = shiftHue(base, 0, 0.55f, 1.3f);
            if (variant == 3) acc = 0xFF80DEEA;
            String pat = pattern == null ? "" : pattern.toLowerCase(Locale.FRANCE);
            int motif;
            if (pat.contains("etoile") || pat.contains("étoile") || pat.contains("star")) motif = 2;
            else if (pat.contains("ray") || pat.contains("stripe") || pat.contains("bande")) motif = 0;
            else if (pat.contains("vague") || pat.contains("wave") || pat.contains("onde")) motif = 3;
            else if (pat.contains("ecaille") || pat.contains("écaille") || pat.contains("scale")) motif = 4;
            else if (pat.contains("flamme") || pat.contains("flame") || pat.contains("feu")) motif = 5;
            else if (pat.contains("cristal") || pat.contains("crystal") || pat.contains("losange")) motif = 6;
            else if (pat.contains("anneau") || pat.contains("ring") || pat.contains("cercle")) motif = 7;
            else if (pat.contains("zig")) motif = 8;
            else if (pat.contains("pois") || pat.contains("spot") || pat.contains("tache")) motif = 1;
            else if (!pat.isEmpty()) {
                try { motif = Math.abs(Integer.parseInt(pat.trim())) % 9; }
                catch (Exception e) { motif = Math.abs(pat.hashCode()) % 9; }
            } else motif = Math.abs(element + rarity * 3) % 9;
            c.save();
            c.translate((cx + wobble / u()) * u(), cy * u());
            // Nid / ombre
            blob(c, 0, size * 0.56f, size * 0.46f, size * 0.13f, 0x55000000);
            Path shell = new Path();
            shell.moveTo(0, -size * 0.62f * u());
            shell.cubicTo(size * 0.34f * u(), -size * 0.55f * u(), size * 0.46f * u(), -size * 0.05f * u(), size * 0.42f * u(), size * 0.28f * u());
            shell.cubicTo(size * 0.36f * u(), size * 0.58f * u(), -size * 0.36f * u(), size * 0.58f * u(), -size * 0.42f * u(), size * 0.28f * u());
            shell.cubicTo(-size * 0.46f * u(), -size * 0.05f * u(), -size * 0.34f * u(), -size * 0.55f * u(), 0, -size * 0.62f * u());
            shell.close();
            paint.setShader(new LinearGradient(0, -size * 0.62f * u(), 0, size * 0.6f * u(),
                    shiftHue(base, 0, 0.9f, 1.28f), shiftHue(base, 0, 1.05f, 0.72f), Shader.TileMode.CLAMP));
            c.drawPath(shell, paint); paint.setShader(null);
            c.save(); c.clipPath(shell);
            paint.setColor(acc);
            if (motif == 0) { // rayures courbes
                paint.setAlpha(210);
                for (int i = 0; i < 4; i++) {
                    float yy = -size * 0.42f + i * size * 0.3f;
                    Path band = new Path();
                    band.moveTo(-size * 0.5f * u(), yy * u());
                    band.quadTo(0, (yy + size * 0.22f) * u(), size * 0.5f * u(), yy * u());
                    band.lineTo(size * 0.5f * u(), (yy + size * 0.13f) * u());
                    band.quadTo(0, (yy + size * 0.35f) * u(), -size * 0.5f * u(), (yy + size * 0.13f) * u());
                    band.close(); c.drawPath(band, paint);
                }
            } else if (motif == 1) { // pois
                for (int i = 0; i < 7 + rarity; i++) {
                    float px = (-0.3f + (i * 37 % 60) / 100f) * size;
                    float py = (-0.45f + (i * 53 % 90) / 100f) * size;
                    blob(c, px, py, size * (0.07f + (i % 3) * 0.025f), size * (0.07f + (i % 3) * 0.025f), acc);
                }
            } else if (motif == 2) { // étoiles
                paint.setColor(rarity >= 4 ? 0xFFFFD54F : acc);
                for (int i = 0; i < 6 + rarity; i++) {
                    float px = (-0.3f + (i * 41 % 60) / 100f) * size;
                    float py = (-0.48f + (i * 47 % 95) / 100f) * size;
                    float r = size * 0.09f;
                    Path star = new Path();
                    for (int k = 0; k < 10; k++) {
                        double a = -Math.PI / 2 + k * Math.PI / 5;
                        float rr = k % 2 == 0 ? r : r * 0.45f;
                        float sx = px + (float) Math.cos(a) * rr, sy = py + (float) Math.sin(a) * rr;
                        if (k == 0) star.moveTo(sx * u(), sy * u()); else star.lineTo(sx * u(), sy * u());
                    }
                    star.close(); c.drawPath(star, paint);
                }
            } else if (motif == 3) { // vagues
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.4f, size * 0.07f * u()));
                paint.setStrokeCap(Paint.Cap.ROUND);
                for (int row = 0; row < 4; row++) {
                    float yy = -size * 0.38f + row * size * 0.28f;
                    Path w = new Path(); w.moveTo(-size * 0.5f * u(), yy * u());
                    for (int k = 0; k < 4; k++)
                        w.quadTo((-size * 0.375f + k * size * 0.25f) * u(), (yy + (k % 2 == 0 ? -size * 0.11f : size * 0.11f)) * u(),
                                (-size * 0.25f + k * size * 0.25f) * u(), yy * u());
                    c.drawPath(w, paint);
                }
                paint.setStyle(Paint.Style.FILL);
            } else if (motif == 4) { // écailles
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.2f, size * 0.045f * u()));
                paint.setColor(shiftHue(acc, 0, 1f, 0.75f));
                for (int row = 0; row < 5; row++) for (int col = 0; col < 4; col++) {
                    float sx = -size * 0.36f + col * size * 0.24f + (row % 2) * size * 0.11f;
                    float sy = -size * 0.45f + row * size * 0.24f;
                    c.drawArc(new RectF((sx - size * 0.13f) * u(), (sy - size * 0.1f) * u(),
                            (sx + size * 0.13f) * u(), (sy + size * 0.16f) * u()), 10, 160, false, paint);
                }
                paint.setStyle(Paint.Style.FILL);
            } else if (motif == 5) { // flammes montantes
                for (int i = 0; i < 5; i++) {
                    float px = -size * 0.34f + i * size * 0.17f;
                    spikeAt(c, px, size * 0.52f, (i % 2 == 0 ? -size * 0.05f : size * 0.07f), -size * (0.55f + (i % 3) * 0.16f), size * 0.085f, i % 2 == 0 ? acc : 0xFFFFCA28);
                }
            } else if (motif == 6) { // cristaux / losanges
                for (int i = 0; i < 5 + rarity; i++) {
                    float px = (-0.3f + (i * 43 % 60) / 100f) * size;
                    float py = (-0.42f + (i * 59 % 88) / 100f) * size;
                    spikeAt(c, px, py - size * 0.12f, 0, size * 0.24f, size * 0.08f, i % 2 == 0 ? acc : 0xFF67E8F9);
                }
            } else if (motif == 7) { // anneaux
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.4f, size * 0.055f * u()));
                for (int i = 0; i < 4; i++)
                    c.drawCircle(((i % 2 == 0 ? -size * 0.16f : size * 0.17f)) * u(),
                            (-size * 0.36f + i * size * 0.27f) * u(), size * 0.13f * u(), paint);
                paint.setStyle(Paint.Style.FILL);
            } else { // zigzag
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.6f, size * 0.075f * u()));
                paint.setStrokeJoin(Paint.Join.ROUND);
                for (int row = 0; row < 3; row++) {
                    float yy = -size * 0.3f + row * size * 0.34f;
                    Path z = new Path(); z.moveTo(-size * 0.5f * u(), yy * u());
                    for (int k = 1; k <= 6; k++)
                        z.lineTo((-size * 0.5f + k * size * 0.167f) * u(), (yy + (k % 2 == 0 ? 0 : -size * 0.16f)) * u());
                    c.drawPath(z, paint);
                }
                paint.setStyle(Paint.Style.FILL);
            }
            paint.setAlpha(255);
            // Reflet
            paint.setColor(0x77FFFFFF);
            c.drawOval(new RectF(-size * 0.3f * u(), -size * 0.52f * u(), -size * 0.04f * u(), -size * 0.16f * u()), paint);
            c.restore();
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.2f, size * 0.035f * u()));
            paint.setColor(shiftHue(base, 0, 1.05f, 0.5f)); c.drawPath(shell, paint); paint.setStyle(Paint.Style.FILL);
            if (rarity >= 4) { // couronne d'étincelles pour les œufs rares
                paint.setColor(0xFFFFD54F);
                for (int i = 0; i < 6; i++) {
                    double a = t * Math.PI * 2 + i * Math.PI / 3;
                    c.drawCircle((float) Math.cos(a) * size * 0.52f * u(),
                            (float) Math.sin(a) * size * 0.6f * u(), size * 0.045f * u(), paint);
                }
            }
            paint.setAlpha(255); paint.setShader(null);
            c.restore();
        }

        @Override protected void onDraw(Canvas c) {
            try { onDrawInternal(c); }
            catch (Throwable t) {
                journal(t); safeStartup = true; glActiveThisFrame = false;
                try {
                    c.drawColor(0xFF10251C);
                    paint.setShader(null); paint.setColor(Color.WHITE); paint.setTextSize(4.2f*u());
                    c.drawText("Leaf of Legend — mode sûr", 6*u(), 12*u(), paint);
                    paint.setTextSize(3.2f*u());
                    c.drawText("Erreur d'affichage isolée, sauvegarde conservée.", 6*u(), 19*u(), paint);
                    c.drawText(String.valueOf(t), 6*u(), 25*u(), paint);
                    c.drawText("Ferme puis rouvre: Canvas sans OpenGL au prochain lancement.", 6*u(), 31*u(), paint);
                } catch (Throwable ignored) {}
            }
        }
        private void onDrawInternal(Canvas c) {
            super.onDraw(c);
            buttons.clear();
            glSprites.clear();
            glExcludes.clear();
            nextSilhouette = false;
            suppressGLFrame = false;
            float w = getWidth(), h = getHeight();
            // Historique revenir/repasser : tout changement d'écran est enregistré.
            if (screen != lastScreen) {
                anchorNames46.clear(); anchorYs46.clear(); // 46 nouvelles sections
                if (suppressHistory) suppressHistory = false;
                else { navHistory.push(lastScreen); navForward.clear(); }
                while (navHistory.size() > 40) navHistory.removeLast();
                lastScreen = screen;
            }
            // 10.1 : décision unique par image. GL prêt -> créatures/œufs
            // maillés clippés ; sinon repli Canvas complet, jamais les deux.
            glActiveThisFrame = glReady();
            float leftU = -ox() / u(), rightU = leftU + w / u(), hU = h / u();
            setGLClipScreen(leftU, 0, rightU, hU);
            boolean world3dActive = screen == SCR_WORLD3D
                    && state != null && System.currentTimeMillis() >= transitionUntil
                    && state.optBoolean("tutorial_done", false);
            // 24.0 : Royaume = vraie 3D manipulable (Filament, repli OpenGL),
            // caméra orbite/pan/zoom, picking bâtiments/pets, placement au sol.
            boolean show3d = world3dActive && world3DView != null && !safeStartup;
            if (world3DView != null) {
                world3DView.setVisibility(show3d ? View.VISIBLE : View.GONE);
                world3DView.setActive(show3d);
                if (show3d) syncWorld3D(false);
            }
            boolean raidActive = screen == SCR_RAID_BATTLE25 && raidBattle != null
                    && System.currentTimeMillis() >= transitionUntil;
            // 30 : un seul rendu avance la bataille. Filament d'abord ;
            // s'il échoue (même frame), Raid3DView sprites prend le relais.
            boolean raidFilament = raidActive && raidUseFilament();
            if (raidFilamentView != null) {
                raidFilamentView.setBattle(raidBattle);
                raidFilamentView.setActive(raidFilament);
                raidFilament = raidFilament && raidUseFilament() && raidFilamentView.isReady();
            }
            if (raid3DView != null) {
                raid3DView.setBattle(raidBattle);
                raid3DView.setActive(raidActive && !safeStartup && !raidFilament);
            }
            // 29 raid : aucun fond générique/biome derrière la base ennemie.
            if (!world3dActive && screen != SCR_RAID_BATTLE25) drawAnimeBackdrop(c, w, h);
            c.save(); c.translate(ox(), 0);
            if (state == null || System.currentTimeMillis() - loadingStart < (loadingMode() == 2 ? 250 : loadingMode() == 0 ? 900 : 1800)) {
                drawLoading(c);
                flushGL(true);
                c.restore();
                return;
            }
            if (raidActive) {
                suppressGLFrame = true;
                if (raidFilament) drawRaidSprites28(c, true);
                else if (raid3DView == null || safeStartup || !raid3DView.isReady()) drawRaidFallback25(c);
                else drawRaidSprites28(c, false);
                drawRaidBattleHUD25(c);
                drawCinematicOverlay(c); // 37 nav masquée pendant le raid
                flushGL(true);
                c.restore();
                return;
            }
            if (world3dActive) {
                suppressGLFrame = true;
                if (world3DView == null || safeStartup) drawAnimeKingdomScene(c);
                drawHeader(c);
                drawWorld3DHUD(c);
                drawNav(c); drawCinematicOverlay(c);
                drawToast(c, h / u() - 9);
                flushGL(true);
                c.restore();
                return;
            }
            if (screen == SCR_PLAY32) {
                suppressGLFrame = true;
                play32.setState(state == null ? null : state.optJSONObject("modes32"));
                c.save(); c.translate(-ox(), 0); // 36 hub pleine largeur/hauteur au-dessus nav
                play32.draw(c, w, h - 9f * u(), System.currentTimeMillis());
                c.restore();
                drawNav(c); drawCinematicOverlay(c);
                drawToast(c, h / u() - 9);
                if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
                flushGL(true); c.restore(); return;
            }
            if (screen == SCR_LEGEND33) {
                suppressGLFrame = true;
                legend33.setState(state == null ? null : state.optJSONObject("legend33"));
                c.save(); c.translate(-ox(), 0); // 36 hub pleine largeur/hauteur au-dessus nav
                legend33.draw(c, w, h - 9f * u(), System.currentTimeMillis());
                c.restore();
                drawNav(c); drawCinematicOverlay(c);
                drawToast(c, h / u() - 9);
                if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
                flushGL(true); c.restore(); return;
            }
            if (screen == SCR_ATELIER34) {
                suppressGLFrame = true;
                anime34.setContext(getContext());
                anime34.setState(state == null ? null : state.optJSONObject("modes34"));
                c.save(); c.translate(-ox(), 0); // 36 hub pleine largeur/hauteur au-dessus nav
                anime34.draw(c, w, h - 9f * u(), System.currentTimeMillis());
                c.restore();
                drawNav(c); drawCinematicOverlay(c);
                drawToast(c, h / u() - 9);
                if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
                flushGL(true); c.restore(); return;
            }
            if (screen == SCR_TITANS35) {
                suppressGLFrame = true;
                titans35.setContext(getContext());
                titans35.setState(state == null ? null : state.optJSONObject("modes35"));
                c.save(); c.translate(-ox(), 0); // 36 hub pleine largeur/hauteur au-dessus nav
                titans35.draw(c, w, h - 9f * u(), System.currentTimeMillis());
                c.restore();
                drawNav(c); drawCinematicOverlay(c);
                drawToast(c, h / u() - 9);
                if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
                flushGL(true); c.restore(); return;
            }
            if (screen == SCR_WAR36) {
                suppressGLFrame = true;
                war36.setContext(getContext());
                war36.setState(state == null ? null : state.optJSONObject("modes36"));
                c.save(); c.translate(-ox(), 0); // 36 pleine largeur/hauteur au-dessus nav
                war36.draw(c, w, h - 9f * u(), System.currentTimeMillis());
                c.restore();
                drawNav(c); drawCinematicOverlay(c);
                drawToast(c, h / u() - 9);
                if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
                flushGL(true); c.restore(); return;
            }
            if (screen == SCR_HYBRID42) {
                suppressGLFrame = true;
                hybrid42.setContext(getContext());
                hybrid42.setState(state == null ? null : state.optJSONObject("modes42"));
                c.save(); c.translate(-ox(), 0); // 42 pleine largeur/hauteur au-dessus nav
                hybrid42.draw(c, w, h - 9f * u(), System.currentTimeMillis());
                c.restore();
                drawNav(c); drawCinematicOverlay(c);
                drawToast(c, h / u() - 9);
                if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
                flushGL(true); c.restore(); return;
            }
            if (screen == SCR_DIM43) {
                suppressGLFrame = true;
                dimensions43.setContext(getContext());
                dimensions43.setState(state == null ? null : state.optJSONObject("modes43"),
                        state == null ? null : state.optJSONArray("dragons"));
                c.save(); c.translate(-ox(), 0); // 43 pleine largeur/hauteur au-dessus nav
                dimensions43.draw(c, w, h - 9f * u(), System.currentTimeMillis());
                c.restore();
                drawNav(c); drawCinematicOverlay(c);
                drawToast(c, h / u() - 9);
                if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
                flushGL(true); c.restore(); return;
            }
            if (screen == SCR_ARENA27 || screen == SCR_CLAN27 || screen == SCR_SHEET27) {
                suppressGLFrame = true;
                arena27.setSpeed50("2".equals(setting50("combat_speed", "1")) ? 2 : 1);
                arena27.autoSkill50 = "1".equals(setting50("auto_skill", "0"));
                arena27.tick(System.currentTimeMillis());
                if (!arenaRecorded47 && arena27.finished47()) {
                    arenaRecorded47 = true;
                    command("v47_record", extra("kind", "arena",
                            "value", arena27.crowns47(),
                            "label", "Arène Élixir : " + arena27.resultSummary47()), false);
                }
                // 36 arène/clan/fiche : pleine largeur, hauteur utile au-dessus nav,
                // canvas recentré (avant : décalé de ox() et cartes sous la nav).
                c.save(); c.translate(-ox(), 0);
                if (screen == SCR_ARENA27) arena27.drawArena(c, w, h - 9f * u(), System.currentTimeMillis());
                else if (screen == SCR_CLAN27) arena27.drawClan(c, w, h - 9f * u(), System.currentTimeMillis());
                else arena27.drawDefenseSheet(c, w, h - 9f * u(), sheet27Item, sheet27Label, System.currentTimeMillis());
                c.restore();
                drawNav(c); drawCinematicOverlay(c);
                if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
                flushGL(true); c.restore(); return;
            }
            if (screen == SCR_MENU) {
                boolean toastOn = System.currentTimeMillis() < toastUntil && !toastMsg.isEmpty();
                setGLClipScreen(leftU, 0, rightU, hU - 9 - (toastOn ? 12 : 0));
                suppressGLFrame = !state.optBoolean("tutorial_done", false)
                        || System.currentTimeMillis() < transitionUntil;
                drawMainMenu(c);
                drawNav(c); drawCinematicOverlay(c);
                drawToast(c, h / u() - 9);
                if (!state.optBoolean("tutorial_done", false)) drawTutorial(c);
                if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
                flushGL(System.currentTimeMillis() < transitionUntil);
                c.restore();
                return;
            }
            drawHeader(c);
            float top = 18.2f; // 46 barre rapide collante sous l'en-tête
            float bottom = h / u() - 9;
            // Jamais de GL sur l'en-tête (0..10) ni sur la navigation du bas.
            setGLClipScreen(leftU, top, rightU, bottom);
            suppressGLFrame = !state.optBoolean("tutorial_done", false)
                    || System.currentTimeMillis() < transitionUntil
                    || (System.currentTimeMillis() < toastUntil && !toastMsg.isEmpty());
            // 36 clamp stable avant dessin (pas de saut d'une frame) + saut Quêtes.
            if (pendingQuestsJump && questsAnchorY > 0) {
                scroll = Math.max(0f, questsAnchorY - (top + 2f)); pendingQuestsJump = false;
            }
            if (screen == SCR_BATTLE && state != null && state.optJSONObject("battle") != null) scroll = 0f; // 41 vue fixe
            float maxScrollPrev = Math.max(0f, contentHeight - (bottom - top) + 4f);
            if (contentHeight > 0) scroll = Math.max(0f, Math.min(maxScrollPrev, scroll));
            else scroll = Math.max(0f, scroll);
            c.save();
            c.clipRect(0, top * u(), w, bottom * u());
            c.translate(0, -scroll * u());
            buttonScrollOffset = scroll;
            setTouchClip(0, top * u(), w, bottom * u()); // 36 tactile = zone visible
            float y = top + 2;
            saveScroll();
            switch (screen) {
                case SCR_KINGDOM: y = drawKingdomPanel15(c, y); break;
                case SCR_DRAGONS: y = drawDragons(c, y); break;
                case SCR_INDEX: y = drawIndex(c, y); break;
                case SCR_ISLANDS: y = drawOpenWorld15(c, y); break;
                case SCR_EXPLORE: y = drawOpenWorld15(c, y); break;
                case SCR_BREED: y = drawBreed(c, y); break;
                case SCR_BATTLE: y = drawBattle(c, y); break;
                case SCR_ADVENTURE: y = drawAdventure(c, y); break;
                case SCR_ROUTE: y = drawOpenWorld15(c, y); break;
                case SCR_GUILD: y = drawGuild(c, y); break;
                case SCR_WORLD: y = drawWorld(c, y); break;
                case SCR_INTERIOR: y = drawInterior(c, y); break;
                case SCR_TITLES: y = drawTitles(c, y); break;
                case SCR_EVOLUTION: y = drawEvolution(c, y); break;
                case SCR_SHOP: y = drawShop(c, y); break;
                case SCR_CUSTOMIZE: y = drawCustomize(c, y); break;
                case SCR_THEMED: y = drawOpenWorld15(c, y); break;
                case SCR_TOWERS: y = drawGuardianTowers(c, y); break;
                case SCR_STRUCTURES: y = drawStructures(c, y); break;
                case SCR_TRADE: y = drawTrade(c, y); break;
                case SCR_EVO_INDEX: y = drawEvolutionIndex(c, y); break;
                case SCR_AGES: y = drawAgesKingdom(c, y); break;
                case SCR_INVENTORY: y = drawInventory(c, y); break;
                case SCR_EGGS: y = drawEggShop(c, y); break;
                case SCR_TEAM: y = drawTeam(c, y); break;
                case SCR_STRATEGY: y = drawStrategy(c, y); break;
                case SCR_WORLD3D: y = drawKingdomPanel15(c, y); break; // repli panneau si GL absent, plus de vue 2D
                case SCR_KINGDOM16: y = drawKingdom16(c, y); break;
                case SCR_PET_DETAIL: y = drawPetDetail(c, y); break;
                case SCR_EVO_TREE38: y = drawEvoTree38(c, y); break;
                case SCR_DEVELOP38: y = drawDevelop38(c, y); break;
                case SCR_RAID25: y = drawRaid25(c, y); break;
                case SCR_KINGDOMS28: y = drawKingdoms28(c, y); break;
                case SCR_PICK44: y = drawPick44(c, y); break;
                case SCR_OPP44: y = drawOpponents44(c, y); break;
                case SCR_BUILD45: y = drawBuildings45(c, y); break;
                case SCR_WILD45: y = drawWild45(c, y); break;
                case SCR_SEARCH46: y = drawSearch46(c, y); break;
                case SCR_DEFIS47: y = drawDefis47(c, y); break;
                case SCR_EXPED48: y = drawExpeditions48(c, y); break;
                case SCR_ATELIER50: y = drawAtelier50(c, y); break;
                case SCR_MODE26: y = drawMode26(c, y); break;
                default: y = drawMore(c, y); break;
            }
            contentHeight = y - top;
            buttonScrollOffset = 0;
            clearTouchClip();
            c.restore();
            float maxScroll = Math.max(0, contentHeight - (bottom - top) + 4);
            scroll = Math.max(0f, Math.min(maxScroll, scroll)); // 36 jamais scrollFor en clamp
            saveScroll();
            drawRewardBurst(c);
            drawPetCinematics(c);
            drawQuickBar46(c, leftU, rightU); // 46 toujours visible, jamais en bas
            drawNav(c); drawCinematicOverlay(c); // 9.0 : plus de HUD superposé sur la scène
            drawToast(c, bottom);
            if (!state.optBoolean("tutorial_done", false)) drawTutorial(c);
            if (System.currentTimeMillis() < transitionUntil) { buttons.clear(); drawTransition(c); }
            flushGL(System.currentTimeMillis() < transitionUntil);
            c.restore();
        }
        // ---- 12.0 HUD Citadelle dragon (Canvas par-dessus la vraie 3D) ----
        private JSONObject selectedPlacement() {
            JSONArray islands = arr("islands");
            for (int i = 0; i < islands.length(); i++) {
                JSONObject isl = islands.optJSONObject(i);
                if (isl == null || isl.optInt("id") != state.optInt("current_island")) continue;
                JSONArray pls = isl.optJSONArray("placements");
                if (pls != null) for (int k = 0; k < pls.length(); k++) {
                    JSONObject pl = pls.optJSONObject(k);
                    if (pl != null && pl.optInt("uid") == selectedPlacementUid) return pl;
                }
            }
            return null;
        }
        private JSONObject nearestPlacement() {
            JSONArray islands = arr("islands");
            JSONObject best = null; double bestD = 1e18;
            for (int i = 0; i < islands.length(); i++) {
                JSONObject isl = islands.optJSONObject(i);
                if (isl == null || isl.optInt("id") != state.optInt("current_island")) continue;
                JSONArray pls = isl.optJSONArray("placements");
                if (pls != null) for (int k = 0; k < pls.length(); k++) {
                    JSONObject pl = pls.optJSONObject(k); if (pl == null) continue;
                    double dx = pl.optDouble("fx",500)/10.0 - avatarLocalX;
                    double dy = pl.optDouble("fy",500)/10.0 - avatarLocalY;
                    double d = dx*dx + dy*dy;
                    if (d < bestD) { bestD = d; best = pl; }
                }
            }
            return best;
        }
        private void drawRewardBurst(Canvas c) {
            long remain = rewardBurstUntil - System.currentTimeMillis();
            if (remain <= 0 || calmMode()) return;
            float p = 1f - remain / 1400f;
            for (int i = 0; i < 28; i++) {
                double a = i * 2.399963;
                float r = 4f + p * 30f;
                float x = 50f + (float)Math.cos(a) * r;
                float y = 34f + (float)Math.sin(a) * r * 0.55f - p * 7f;
                paint.setShader(null);
                paint.setColor(i % 3 == 0 ? 0xFFFFD54F : i % 3 == 1 ? 0xFF22D3EE : 0xFF40C4FF);
                paint.setAlpha((int)(255 * (1f - p)));
                c.drawCircle(x*u(), y*u(), (0.55f + (i%4)*0.16f)*u(), paint);
            }
            paint.setAlpha(255);
            textCenter(c, "✨ Récompense ✨", 50, 30 - p*5f, 4.6f, 0xFFFFE58A, true);
        }
        /** 21.0 cinématiques : invocation, évolution, capture, impact combat. */
        private void drawPetCinematics(Canvas c) {
            if (calmMode()) return;
            long now = System.currentTimeMillis();
            float hU = viewH();
            long[][] events = {{summonAnimStart,2600,0},{evolutionAnimStart,2800,1},
                    {captureAnimStart,1800,2},{battleAnimStart,1400,3}};
            for (long[] ev : events) {
                long age = now-ev[0]; if (ev[0]==0 || age<0 || age>ev[1]) continue;
                float p = age/(float)ev[1];
                int kind=(int)ev[2];
                if (kind==3) { // projectile + impact + flash (combat)
                    float px=18+p*64, py=hU*0.42f-(float)Math.sin(p*Math.PI)*10f;
                    paint.setShader(null);
                    for(int i=0;i<10;i++){paint.setColor(i%2==0?0xFFFFD54F:0xFF40C4FF);paint.setAlpha(220-i*20);
                        c.drawCircle((px-i*1.7f)*u(),(py+i*0.35f)*u(),(1.15f-i*0.08f)*u(),paint);}
                    if(p>0.72f){float ip=(p-0.72f)/0.28f;paint.setColor(0xFFFFFFFF);paint.setAlpha((int)(190*(1-ip)));
                        c.drawCircle(84*u(),(hU*0.42f)*u(),(4+ip*13)*u(),paint);
                        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(0.5f*u());paint.setColor(0xFFFFD54F);
                        for(int i=0;i<12;i++){double a=i*Math.PI/6+ip;float r1=3+ip*8,r2=r1+4;
                            c.drawLine((84+(float)Math.cos(a)*r1)*u(),(hU*0.42f+(float)Math.sin(a)*r1*0.6f)*u(),
                                    (84+(float)Math.cos(a)*r2)*u(),(hU*0.42f+(float)Math.sin(a)*r2*0.6f)*u(),paint);}
                        paint.setStyle(Paint.Style.FILL);}
                    paint.setAlpha(255); continue;
                }
                // Voile + rayons + anneaux
                paint.setShader(null); paint.setColor(0xAA0B0620);
                c.drawRect(-ox(),0,getWidth(),getHeight(),paint);
                float cx=50, cy=hU*0.46f;
                paint.setColor(kind==1?0x55B9F6CA:kind==2?0x5540C4FF:0x55FFD54F);
                for(int i=0;i<16;i++){double a=i*Math.PI/8+now/2400.0;Path ray=new Path();
                    ray.moveTo(cx*u(),cy*u());
                    ray.lineTo((cx+(float)Math.cos(a-0.05)*58)*u(),(cy+(float)Math.sin(a-0.05)*34)*u());
                    ray.lineTo((cx+(float)Math.cos(a+0.05)*58)*u(),(cy+(float)Math.sin(a+0.05)*34)*u());
                    ray.close();c.drawPath(ray,paint);}
                paint.setStyle(Paint.Style.STROKE);
                for(int i=0;i<4;i++){float rp=(p*1.4f+i*0.25f)%1f;
                    paint.setStrokeWidth(Math.max(1f,(0.55f-rp*0.35f)*u()));
                    paint.setColor(i%2==0?0xFFFFD54F:0xFF80DEEA);paint.setAlpha((int)(230*(1-rp)));
                    float rr=kind==2?26-rp*17:6+rp*24;
                    c.drawOval(new RectF((cx-rr)*u(),(cy-rr*0.55f)*u(),(cx+rr)*u(),(cy+rr*0.55f)*u()),paint);}
                paint.setStyle(Paint.Style.FILL);paint.setAlpha(255);
                JSONArray dragons=arr("dragons");
                JSONObject d=dragons.length()>0?dragons.optJSONObject(dragons.length()-1):null;
                JSONObject sp=d==null?arr("catalog").optJSONObject(42):speciesOf(d.optString("species"));
                float elastic=1f+(float)Math.sin(Math.min(1f,p*1.6f)*Math.PI)*0.22f;
                float scale=(kind==2?0.75f:0.55f+0.45f*Math.min(1f,p*1.8f))*elastic;
                if(kind==1){ // pilier de lumière morphose
                    paint.setShader(new LinearGradient(0,0,0,getHeight(),0x00FFFFFF,0xCCB9F6CA,Shader.TileMode.CLAMP));
                    c.drawRect((cx-7)*u(),0,(cx+7)*u(),getHeight(),paint);paint.setShader(null);
                }
                int cineStage = d == null ? 8 : Math.min(8, d.optInt("stage"));
                if (kind == 1 && p < 0.55f) cineStage = Math.max(0, cineStage - 1);
                drawDragonEx(c,cx,cy-(float)Math.sin(p*Math.PI)*3f,21f*scale,sp,cineStage,false,d);
                if (kind == 1) drawArmor37(c,cx,cy-(float)Math.sin(p*Math.PI)*3f,13f*scale,
                        sp == null ? 0 : sp.optInt("element"), cineStage, 0f);
                if(p>0.55f&&p<0.72f){paint.setColor(0xFFFFFFFF);paint.setAlpha((int)(170*Math.sin((p-0.55f)/0.17f*Math.PI)));
                    c.drawRect(-ox(),0,getWidth(),getHeight(),paint);paint.setAlpha(255);}
                String label=kind==0?"✨ INVOCATION LÉGENDAIRE ✨":kind==1?"🌿 ÉVOLUTION !":"🎯 CAPTURE !";
                textCenter(c,label,cx,cy+24f,5.2f,0xFFFFE58A,true);
            }
        }

        /** 22.0 cinématique plein écran : œuf, portail, trade, capture, évolution,
         *  fusion, niveau, coffre, quête, victoire/défaite, bâtiment, forge, boss.
         *  Aucun résultat important ne se résume à un petit texte. */
        /** 36 toast ajusté, zone bloquante (tap = fermer, jamais traverser). */
        private void drawToast(Canvas c, float bottomU) {
            if (System.currentTimeMillis() >= toastUntil || toastMsg.isEmpty()) return;
            card(c, 4, bottomU - 11, 92, 9, 0xEE263238);
            textCenterFit(c, toastMsg, 50, bottomU - 5.2f, 3.6f, 0xFFFFE58A, true, 88);
            touch(4, bottomU - 11, 92, 9, () -> { toastUntil = 0; invalidate(); });
        }
        private void drawCinematicOverlay(Canvas c) {
            if (cineKind.isEmpty() || cineStart == 0) return;
            long age = System.currentTimeMillis() - cineStart;
            if (age < 0 || age > cineDuration) { cineKind = ""; return; }
            float p = age / (float) cineDuration;
            float left = -ox() / u(), right = left + getWidth() / u(), hU = viewH(), W = right - left;
            suppressGLFrame = true;
            buttons.clear(); // 36 modal plein écran : tap = passer, rien ne traverse
            if ("evolution".equals(cineKind) || "fusion".equals(cineKind)) drawAnime40Cover(c, "evo", left, 0, W, hU);
            else drawArtCover(c, "battle".equals(cineKind) || "victory".equals(cineKind) || "defeat".equals(cineKind)
                    || "boss".equals(cineKind) ? "battle" : "kingdom", left, 0, W, hU, 255, 0.05f);
            drawAnimatedDecor40(c, left, 0, W, hU);
            paint.setShader(null); paint.setColor(0x660B0620); c.drawRect(left * u(), 0, right * u(), getHeight(), paint);
            float cx = 50, cy = hU * 0.44f;
            // faisceaux + particules
            paint.setColor(0x44FFD54F);
            for (int i = 0; i < 18; i++) { double a = i * Math.PI / 9 + (calmMode() ? 0 : age / 2600.0);
                Path ray = new Path(); ray.moveTo(cx * u(), cy * u());
                ray.lineTo((cx + (float) Math.cos(a - 0.04) * 62) * u(), (cy + (float) Math.sin(a - 0.04) * 38) * u());
                ray.lineTo((cx + (float) Math.cos(a + 0.04) * 62) * u(), (cy + (float) Math.sin(a + 0.04) * 38) * u());
                ray.close(); c.drawPath(ray, paint); }
            for (int i = 0; i < 42; i++) {
                float px = left + ((i * 37 + (calmMode() ? 0 : age / 28)) % Math.max(20, (int) W));
                float py = (i * 23 % Math.max(12, (int) hU)) - (calmMode() ? 0 : (age / 90f + i) % 14);
                paint.setColor(i % 3 == 0 ? 0xFFFFD54F : i % 3 == 1 ? 0xFF80DEEA : 0xFFFF8A80);
                c.drawCircle(px * u(), py * u(), (0.35f + i % 4 * 0.14f) * u(), paint);
            }
            textCenterFit(c, cineTitle, cx, 8.5f, 6.2f, 0xFFFFE58A, true, 92);
            JSONObject d = cineDragonId > 0 ? dragonById(cineDragonId) : null;
            JSONArray dr = arr("dragons");
            if (d == null && dr.length() > 0) d = dr.optJSONObject(dr.length() - 1);
            JSONObject sp = d == null ? arr("catalog").optJSONObject(42) : speciesOf(d.optString("species"));
            if ("egg".equals(cineKind)) {
                JSONObject shop = state.optJSONObject("egg_shop");
                JSONArray last = shop == null ? null : shop.optJSONArray("last_results");
                int n = last == null ? 1 : Math.max(1, Math.min(cineCount, last.length()));
                if (p > 0.80f && last != null && last.length() > 1) {
                    textCenter(c, "🎉 Résumé de l'ouverture x" + n, cx, cy - 24, 5f, Color.WHITE, true);
                    for (int i = 0; i < Math.min(10, last.length()); i++) {
                        JSONObject r0 = last.optJSONObject(i); if (r0 == null) continue;
                        float x = 7 + (i % 5) * 17.5f, yy = cy - 19 + (i / 5) * 24;
                        card(c, x, yy, 16.5f, 22, rarityColor(r0.optInt("rarity")));
                        card(c, x + 0.6f, yy + 0.6f, 15.3f, 20.8f, 0xE6173F2C);
                        drawDragonEx(c, x + 8.25f, yy + 8.5f, 5.6f, speciesOf(r0.optString("species")), 1, false, dragonById(r0.optInt("dragon_id")));
                        textCenterFit(c, r0.optString("species_name"), x + 8.25f, yy + 16.5f, 2.8f, Color.WHITE, true, 15.5f);
                        textCenterFit(c, r0.optString("rarity_name") + (r0.optBoolean("shiny") ? " ✨SHINY" : "") + (r0.optInt("size_tier") > 0 ? " 🦣GÉANT" : ""),
                                x + 8.25f, yy + 20.2f, 2.5f, 0xFFFFE58A, true, 15.5f);
                    }
                } else {
                    float seq = Math.min(0.999f, p / 0.80f) * n;
                    int idx = Math.min(n - 1, (int) seq); float lp = seq - idx;
                    JSONObject r0 = last != null && idx < last.length() ? last.optJSONObject(idx) : null;
                    JSONObject rsp = r0 == null ? sp : speciesOf(r0.optString("species"));
                    JSONObject rd = r0 == null ? d : dragonById(r0.optInt("dragon_id"));
                    if (n > 1) textCenter(c, "Œuf " + (idx + 1) + " / " + n, cx, cy - 25, 4.4f, Color.WHITE, true);
                    if (lp < 0.55f) {
                        float shake = calmMode() ? 0 : (float) Math.sin(age / 45.0) * (0.4f + lp * 2.2f);
                        drawEggEx(c, cx + shake, cy, 15f + lp * 3f, rsp == null ? 2 : rsp.optInt("element"),
                                r0 == null ? 3 : r0.optInt("rarity"), "", idx % 4);
                        // fissures + lumière
                        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(0.45f * u());
                        paint.setColor(0xFFFFFFFF);
                        for (int i = 0; i < 5; i++) { float fx = cx - 8 + i * 4 + shake;
                            c.drawLine(fx * u(), (cy - 9 + lp * 4) * u(), (fx + (i % 2 == 0 ? 2.4f : -2.4f)) * u(), (cy + lp * 9) * u(), paint); }
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(0x66FFF9C4); c.drawCircle(cx * u(), cy * u(), (8 + lp * 16) * u(), paint);
                    } else {
                        float rp = (lp - 0.55f) / 0.45f;
                        if (rp < 0.25f) { paint.setColor(0xFFFFFFFF); paint.setAlpha((int) (220 * (1 - rp / 0.25f)));
                            c.drawRect(left * u(), 0, right * u(), getHeight(), paint); paint.setAlpha(255); }
                        // éclats de coquille
                        paint.setColor(0xFFFFE58A);
                        for (int i = 0; i < 14; i++) { double a = i * Math.PI / 7;
                            float rr = 8 + rp * 24;
                            c.drawCircle((cx + (float) Math.cos(a) * rr) * u(), (cy + (float) Math.sin(a) * rr * 0.6f + rp * rp * 8) * u(), 0.9f * u(), paint); }
                        drawDragonEx(c, cx, cy - (float) Math.sin(rp * Math.PI) * 3f, 23f * (0.6f + 0.4f * rp), rsp, 1, false, rd);
                        if (r0 != null) {
                            textCenterFit(c, (r0.optBoolean("discovered") ? "" : "🆕 NOUVEAU !  ") + r0.optString("species_name")
                                            + (r0.optBoolean("shiny") ? "  ✨ SHINY" : "") + (r0.optInt("size_tier") > 0 ? "  🦣 GÉANT" : ""),
                                    cx, cy + 21, 5.2f, 0xFFFFE58A, true, 92);
                            textCenterFit(c, r0.optString("rarity_name") + " • valeur " + r0.optInt("value")
                                            + (rsp == null ? "" : " • 👑 " + rsp.optString("main_title")),
                                    cx, cy + 26, 3.8f, Color.WHITE, true, 92);
                        }
                    }
                }
            } else if ("trade".equals(cineKind)) {
                JSONObject other = dr.length() > 1 ? dr.optJSONObject(dr.length() - 2) : d;
                float swap = calmMode() ? 0.5f : Math.min(1f, p * 1.5f);
                float x1 = 24 + swap * 52, x2 = 76 - swap * 52;
                drawPerson(c, 14, cy + 8, 9, null, false);
                drawPerson(c, 86, cy + 8, 9, null, true);
                drawDragonEx(c, x1, cy - 4, 16.5f, sp, d == null ? 5 : d.optInt("stage"), false, d);
                if (other != null) drawDragonEx(c, x2, cy - 4, 16.5f, speciesOf(other.optString("species")), other.optInt("stage"), true, other);
                textCenter(c, "✓  ⇄  ✓", cx, cy + 14, 6f, 0xFF67E8F9, true);
                textCenter(c, "Double acceptation • coffre d'échange ouvert", cx, cy + 20, 4f, Color.WHITE, true);
            } else if ("chest".equals(cineKind) || "forge".equals(cineKind) || "building".equals(cineKind)) {
                if ("building".equals(cineKind)) drawSpriteCell(c, "buildings", 0, cx, cy + 16, 34);
                else textCenter(c, "forge".equals(cineKind) ? "⚒️" : "🎁", cx, cy + 6 - (calmMode() ? 0 : (float) Math.abs(Math.sin(age / 300.0)) * 4f), 17f, Color.WHITE, true);
                drawDragonEx(c, cx - 24, cy + 8, 10f, sp, d == null ? 5 : d.optInt("stage"), false, d);
                drawDragonEx(c, cx + 24, cy + 8, 10f, sp, d == null ? 5 : Math.min(9, d.optInt("stage") + 1), true, d);
            } else {
                // portail / capture / évolution / fusion / niveau / victoire / défaite / boss
                paint.setStyle(Paint.Style.STROKE);
                for (int i = 0; i < 4; i++) { float rp = (p * 1.3f + i * 0.25f) % 1f;
                    paint.setStrokeWidth(Math.max(1f, (0.6f - rp * 0.4f) * u()));
                    paint.setColor(i % 2 == 0 ? 0xFFFFD54F : 0xFF80DEEA); paint.setAlpha((int) (235 * (1 - rp)));
                    float rr = "capture".equals(cineKind) ? 28 - rp * 19 : 7 + rp * 25;
                    c.drawOval(new RectF((cx - rr) * u(), (cy - rr * 0.62f) * u(), (cx + rr) * u(), (cy + rr * 0.62f) * u()), paint); }
                paint.setStyle(Paint.Style.FILL); paint.setAlpha(255);
                boolean evo37 = "evolution".equals(cineKind) || "fusion".equals(cineKind);
                int stage = d == null ? 8 : Math.min(8, d.optInt("stage"));
                if (evo37 && p < 0.55f) stage = Math.max(0, stage - 1); // ancienne forme, puis flash, nouvelle
                if (evo37) { // pilier de lumière original
                    paint.setShader(new LinearGradient(0,0,0,getHeight(),0x00FFFFFF,0xCCB9F6CA,Shader.TileMode.CLAMP));
                    c.drawRect((cx-8)*u(),0,(cx+8)*u(),getHeight(),paint); paint.setShader(null);
                }
                float evoSize = (evo37 ? 27f : 19f) * (0.55f + 0.45f * Math.min(1f, p * 1.8f)); // 40 prend tout l’écran
                drawDragonEx(c, cx, cy - (calmMode() ? 0 : (float) Math.sin(p * Math.PI) * 3f),
                        evoSize, sp, stage, "defeat".equals(cineKind), d);
                if (evo37) for (int k=0;k<8;k++) drawFx40(c, k%2==0?15:14,
                        cx+(float)Math.cos(k*Math.PI/4+age/900.0)*24f,
                        cy+(float)Math.sin(k*Math.PI/4+age/900.0)*15f, 7f, 220);
                if (evo37) drawArmor37(c, cx, cy, evoSize * 0.62f,
                        sp == null ? 0 : sp.optInt("element"), stage, 0f);
                if (evo37 && p >= 0.52f && p < 0.66f) {
                    paint.setColor(0xFFFFFFFF);
                    paint.setAlpha((int) (200 * Math.sin((p - 0.52f) / 0.14f * Math.PI)));
                    c.drawRect(left * u(), 0, right * u(), getHeight(), paint); paint.setAlpha(255);
                }
                if (d != null) textCenterFit(c, d.optString("name") + " • Niv." + d.optInt("level") + " • Puiss. " + d.optInt("power")
                                + (sp == null ? "" : " • 👑 " + sp.optString("main_title")),
                        cx, cy + 22, 4.4f, 0xFFFFE58A, true, 92);
            }
            if (!cineMsg.isEmpty())
                textCenterFit(c, cineMsg, cx, hU - 17.5f, 3.9f, Color.WHITE, true, 94);
            boolean auto = prefs != null && prefs.getBoolean("cine_auto", false);
            button(c, 58, hU - 14.5f, 18, 6.5f, auto ? "⚡ Auto OUI" : "⚡ Auto NON", 0xFF3949AB,
                    () -> { prefs.edit().putBoolean("cine_auto", !auto).apply(); invalidate(); });
            button(c, 77.5f, hU - 14.5f, 18, 6.5f, p > 0.80f ? "✓ Continuer" : "⏩ Passer", 0xFFAD1457,
                    () -> { if (p > 0.80f) cineKind = ""; else cineStart = System.currentTimeMillis() - (long) (cineDuration * 0.81f); invalidate(); });
        }
        // ---- 16.0 Royaume manipulable : bâtiments, magasin, placement, guilde ----

        // 37 palier rendu : taille/hauteur + bannière/cristaux/couronne dorée.
        private void drawBuildingTier37(Canvas c, float cx, float baseY, float size, int tier, int art) {
            tier = Math.max(0, Math.min(5, tier));
            float sc = 0.82f + tier * 0.17f, ht = 0.8f + tier * 0.34f;
            float w = size * sc, h = size * ht;
            paint.setShader(null); paint.setColor(0x55000000);
            c.drawOval(new RectF((cx-w*0.55f)*u(),(baseY-1.2f)*u(),(cx+w*0.55f)*u(),(baseY+1.2f)*u()),paint);
            // 45 palier graphique réel : petit -> grand -> royal (anime45).
            int vt45 = tier <= 1 ? 0 : tier <= 3 ? 1 : 2;
            drawAnime45Contain(c, "building" + Math.floorMod(art, 6) + "_t" + vt45,
                    cx, baseY - h / 2, w * 1.25f, h * 1.15f);
            if (tier >= 3) { paint.setColor(0xFFAD1457);
                Path flag = new Path(); flag.moveTo(cx*u(),(baseY-h)*u());
                flag.lineTo((cx+size*0.34f)*u(),(baseY-h+size*0.12f)*u());
                flag.lineTo(cx*u(),(baseY-h+size*0.24f)*u()); flag.close(); c.drawPath(flag,paint); }
            if (tier >= 4) { paint.setColor(0xFF80DEEA);
                c.drawCircle((cx-w*0.42f)*u(),(baseY-size*0.18f)*u(),size*0.10f*u(),paint);
                c.drawCircle((cx+w*0.42f)*u(),(baseY-size*0.18f)*u(),size*0.10f*u(),paint); }
            if (tier >= 5) { paint.setColor(0xFFFFD54F);
                c.drawCircle(cx*u(),(baseY-h-size*0.10f)*u(),size*0.13f*u(),paint); }
        }
        private int tierOfLevel37(int level) {
            if (level >= 15) return 5; if (level >= 10) return 4;
            if (level >= 6) return 3; if (level >= 3) return 2;
            if (level >= 1) return 1; return 0;
        }
        // 37 liste unique : bâtiments du royaume (chantier) + bâtiments
        // simples, groupés, un bouton d'amélioration par bâtiment routé
        // vers l'op historique. Aucune sauvegarde fusionnée.
        private float drawBuildingsUnique37(Canvas c, float y) {
            anchor46("Tous tes bâtiments", y); text(c, "🏰 Tous tes bâtiments — un seul endroit, palier visible", 3, y + 5, 4.2f, Color.WHITE, true);
            y += 9;
            JSONObject strat = state.optJSONObject("strategy12");
            JSONArray sb = strat == null ? null : strat.optJSONArray("buildings");
            if (sb != null) for (int i = 0; i < sb.length(); i++) {
                JSONObject b = sb.optJSONObject(i); if (b == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 24;
                card(c, x, y, 46, 22, 0xE61E1B4B);
                drawBuildingTier37(c, x + 8, y + 20, 11, b.optInt("tier", tierOfLevel37(b.optInt("level"))),
                        Math.floorMod(i * 3, 12));
                text(c, fit(b.optString("name") + " Niv." + b.optInt("level"), 30, 3.6f),
                        x + 16, y + 6, 3.6f, Color.WHITE, true);
                text(c, fit("Palier " + b.optString("tier_name") + " → " + b.optString("next_tier_name"), 30, 2.9f),
                        x + 16, y + 10.5f, 2.9f, 0xFF67E8F9, false);
                final String bid = b.optString("id");
                if (b.optBoolean("building"))
                    button(c, x + 16, y + 13, 27, 7, "🏗️ Finir " + b.optInt("speedup_gems") + "💎",
                            0xFF8E24AA, () -> command("building_speedup", extra("id", bid), true));
                else button(c, x + 16, y + 13, 27, 7,
                        "⬆ Chantier " + b.optLong("cost") + "🪙", 0xFF7C3AED,
                        () -> { command("building_start_upgrade", extra("id", bid), true); syncWorld3D(true); });
                if (i == sb.length() - 1) y += 24;
            }
            JSONArray plain = arr("buildings");
            for (int i = 0; i < plain.length(); i++) {
                JSONObject b = plain.optJSONObject(i); if (b == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 24;
                card(c, x, y, 46, 22, 0xE6245C40);
                drawBuildingTier37(c, x + 8, y + 20, 11, tierOfLevel37(b.optInt("level")),
                        Math.floorMod(i * 2 + 2, 12));
                text(c, fit(b.optString("name") + " Niv." + b.optInt("level"), 30, 3.6f),
                        x + 16, y + 6, 3.6f, Color.WHITE, true);
                text(c, fit(b.optString("desc"), 30, 2.9f), x + 16, y + 10.5f, 2.9f, 0xFF67E8F9, false);
                final String bid = b.optString("id");
                button(c, x + 16, y + 13, 27, 7, "⬆ " + b.optLong("cost") + "🪙",
                        0xFFEF6C00, () -> { command("building_upgrade", extra("id", bid), true); syncWorld3D(true); });
                if (i == plain.length() - 1) y += 24;
            }
            return y + 4;
        }
        private float drawKingdom16(Canvas c, float y) {
            JSONObject k = state.optJSONObject("kingdom16");
            anchor46("Bâtiments & palier", y); text(c, "🧱 Bâtiments & paliers", 3, y + 5, 5.4f, Color.WHITE, true);
            y += 12;
            if (k == null) { text(c, "Royaume en chargement…", 3, y + 6, 4, Color.WHITE, false); return y + 12; }
            card(c, 3, y, 94, 15, 0xE60A0618);
            text(c, "🎨 " + k.optString("theme_name") + " • sol " + k.optString("ground_name")
                    + " • bannière " + (k.optInt("banner") + 1), 5, y + 6, 3.6f, 0xFFFFE58A, true);
            button(c, 5, y + 8, 29, 6, "🎨 Thème", 0xFF6A1B9A,
                    () -> command("kingdom16_personalize", extra("what", "theme"), true));
            button(c, 36, y + 8, 29, 6, "🌱 Sol", 0xFF6D28D9,
                    () -> command("kingdom16_personalize", extra("what", "ground"), true));
            button(c, 67, y + 8, 28, 6, "🚩 Bannière", 0xFFAD1457,
                    () -> { command("kingdom16_personalize", extra("what", "banner"), true); syncWorld3D(true); });
            y += 18;
            anchor46("Bâtiments uniques", y); text(c, "🏗️ Bâtiments uniques — touche Améliorer, Entrer, Stocker ou Supprimer", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 8;
            JSONArray catalog = k.optJSONArray("catalog");
            if (catalog != null) for (int i = 0; i < catalog.length(); i++) {
                JSONObject b = catalog.optJSONObject(i); if (b == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 31;
                JSONObject st = b.optJSONObject("stats"), nx = b.optJSONObject("next_stats");
                card(c, x, y, 46, 29, 0xE6245C40);
                drawBuildingTier37(c, x + 7.5f, y + 15.5f, 13,
                        st == null ? 1 : st.optInt("tier", 1), Math.floorMod(i * 2 + 1, 12));
                text(c, fit(b.optString("name") + " Niv." + b.optInt("level"), 30, 3.8f),
                        x + 15, y + 6, 3.8f, Color.WHITE, true);
                if (st != null && nx != null)
                    text(c, "❤️" + st.optInt("hp") + "→" + nx.optInt("hp") + "  ⚔️" + st.optInt("dps")
                            + "→" + nx.optInt("dps") + "  🎯" + st.optInt("range"),
                            x + 15, y + 11, 3.0f, 0xFFFFE58A, false);
                text(c, fit("Palier " + (st == null ? "" : st.optString("tier_name"))
                        + (b.optInt("stored") > 0 ? " • stocké x" + b.optInt("stored") : ""), 30, 3.0f),
                        x + 15, y + 15.5f, 3.0f, 0xFF67E8F9, false);
                final String bid = b.optString("id");
                button(c, x + 2, y + 17.5f, 20, 5.5f, "⬆ " + b.optLong("upgrade_cost") + "🪙", 0xFF7C3AED,
                        () -> { command("building16_upgrade", extra("id", bid), true); syncWorld3D(true); });
                final String bName = b.optString("name");
                button(c, x + 24, y + 17.5f, 20, 5.5f, "🏠 Entrer", 0xFF0891B2,
                        () -> openBuilding(bid, bName));
                button(c, x + 2, y + 23.5f, 20, 5.5f, "📦 Stocker", 0xFF3949AB,
                        () -> { command("building16_store", extra("id", bid), true); syncWorld3D(true); });
                button(c, x + 24, y + 23.5f, 20, 5.5f, "🗑️ Supprimer", 0xFF8E2424,
                        () -> { command("building16_delete", extra("id", bid), true); syncWorld3D(true); });
                if (i == catalog.length() - 1) y += 31;
            }
            y += 4;
            y = drawBuildingsUnique37(c, y);
            anchor46("Objets du royaume", y);
            button(c, 3, y, 94, 10, "🛍️ Boutique › Objets — pets, bâtiments, décorations, cartes", 0xFFAD1457,
                    () -> openBoutique48(2));
            y += 13;
            anchor46("Inventaire de plac", y); text(c, "🎒 Inventaire de placement — pose ce que tu as acheté ou stocké", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 8;
            JSONArray inv = k.optJSONArray("inventory");
            if (inv == null || inv.length() == 0) {
                text(c, "Vide : achète à la Boutique › Objets ou stocke un bâtiment.", 5, y + 5, 3.4f, 0xFF67E8F9, false);
                y += 9;
            } else for (int i = 0; i < inv.length(); i++) {
                JSONObject it = inv.optJSONObject(i); if (it == null) continue;
                float x = (i % 3) * 32 + 3;
                if (i % 3 == 0 && i > 0) y += 20;
                card(c, x, y, 30, 18, 0xE60A0618);
                drawRaidAsset25(c, "buildings", Math.floorMod(i * 2, 12), x + 1, y + 1, 9, 8);
                textCenterFit(c, it.optString("name") + " x" + it.optInt("count"),
                        x + 19, y + 6, 3.2f, Color.WHITE, true, 21);
                final String iid = it.optString("id");
                button(c, x + 3, y + 9, 24, 7, "🏗️ Placer en 3D", 0xFF7C3AED,
                        () -> { command("inventory16_place", extra("id", iid), true); syncWorld3D(true); });
                if (i == inv.length() - 1) y += 20;
            }
            y += 4;
            anchor46("Habitats habités", y); text(c, "🌿 Habitats habités — tes pets y marchent, visibles en 3D", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 8;
            JSONArray habitats = k.optJSONArray("habitats");
            if (habitats != null) for (int e = 0; e < habitats.length(); e++) {
                JSONObject h = habitats.optJSONObject(e); if (h == null) continue;
                JSONArray pets = h.optJSONArray("pets");
                int n = pets == null ? 0 : pets.length();
                float x = (e % 5) * 19.4f + 3;
                if (e % 5 == 0 && e > 0) y += 19;
                card(c, x, y, 18.6f, 17, n > 0 ? 0xE66D28D9 : 0xE637474F);
                textCenterFit(c, "Habitat " + (e + 1) + " Niv." + h.optInt("level"), x + 9.3f, y + 5.5f, 3.0f, Color.WHITE, true, 17);
                textCenter(c, n + "/" + h.optInt("capacity") + " pets", x + 9.3f, y + 10, 3.2f, 0xFFFFE58A, true);
                if (n > 0) {
                    JSONObject d0 = pets.optJSONObject(0);
                    JSONObject sp = d0 == null ? null : speciesOf(d0.optString("species"));
                    drawDragonEx(c, x + 9.3f, y + 14.5f, 3.4f, sp, d0 == null ? 1 : d0.optInt("stage"), false, null);
                }
                if (e == habitats.length() - 1) y += 19;
            }
            y += 4;
            JSONObject wild = k.optJSONObject("wild");
            card(c, 3, y, 94, 24, 0xE61B4D3E);
            text(c, "🌍 Pet sauvage concret : " + (wild == null ? "" : wild.optString("name")
                    + " — " + wild.optString("step_name")), 5, y + 6, 3.8f, Color.WHITE, true);
            if (wild != null && wild.optInt("max_hp") > 0)
                bar(c, 5, y + 9, 60, 3.5f, wild.optInt("hp") / (float) Math.max(1, wild.optInt("max_hp")), 0xFF22C55E);
            button(c, 5, y + 15, 28, 7, "👣 Approcher", 0xFF6D28D9,
                    () -> command("wild16_approach", null, true));
            button(c, 35, y + 15, 28, 7, "⚔️ Affaiblir", 0xFFEF6C00,
                    () -> command("wild16_weaken", null, true));
            button(c, 65, y + 15, 30, 7, "🎉 Capturer", 0xFFAD1457,
                    () -> command("wild16_capture", null, true));
            y += 28;
            JSONObject boss = k.optJSONObject("boss");
            JSONObject guild = k.optJSONObject("guild");
            card(c, 3, y, 94, 30, 0xE66A1B2A);
            text(c, "👹 Boss de guilde 3D : " + (boss == null ? "" : boss.optString("name")
                    + " Niv." + boss.optInt("level")), 5, y + 6, 4.0f, Color.WHITE, true);
            if (boss != null && boss.optInt("max_hp") > 0)
                bar(c, 5, y + 9, 70, 4, boss.optInt("hp") / (float) Math.max(1, boss.optInt("max_hp")), 0xFFEF5350);
            text(c, "Participants visibles : " + (boss == null || boss.optJSONArray("participants") == null
                    ? 0 : boss.optJSONArray("participants").length())
                    + " • guilde niv." + (guild == null ? 1 : guild.optInt("level"))
                    + " • dons " + (guild == null ? 0 : guild.optInt("donations"))
                    + " • quêtes " + (guild == null ? 0 : guild.optInt("quests_done"))
                    + " • coffres " + (guild == null ? 0 : guild.optInt("coffers")), 5, y + 17, 3.2f, 0xFFFFE58A, false);
            button(c, 5, y + 20, 21, 7, "🛡️ Rejoindre", 0xFF3949AB,
                    () -> command("boss16_join", null, true));
            button(c, 28, y + 20, 21, 7, "⚔️ Attaquer", 0xFFAD1457,
                    () -> command("boss16_attack", null, true));
            button(c, 51, y + 20, 21, 7, "📜 Quête guilde", 0xFF6D28D9,
                    () -> command("guild16_quest", null, true));
            button(c, 74, y + 20, 21, 7, "🪙 Donner 200", 0xFFEF6C00,
                    () -> command("guild16_donate", null, true));
            y += 34;
            anchor46("Visiter les royaum", y); text(c, "🏰 Visiter les royaumes des autres dresseurs", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 8;
            JSONArray visits = k.optJSONArray("visits");
            if (visits != null) for (int i = 0; i < visits.length(); i++) {
                JSONObject v = visits.optJSONObject(i); if (v == null) continue;
                float x = (i % 4) * 24 + 3;
                if (i % 4 == 0 && i > 0) y += 20;
                card(c, x, y, 22, 18, v.optBoolean("visited") ? 0xE66D28D9 : 0xE637474F);
                drawRaidAsset25(c, "buildings", Math.floorMod(i * 3, 12), x + 1, y + 1, 9, 9);
                textCenterFit(c, v.optString("owner"), x + 15, y + 6, 3.2f, Color.WHITE, true, 13);
                textCenter(c, "Niv." + v.optInt("level"), x + 11, y + 10.5f, 3.0f, 0xFFFFE58A, false);
                final String vid = v.optString("id");
                button(c, x + 2, y + 12, 18, 5.5f, "👀 Visiter", 0xFF3949AB,
                        () -> command("visit16_kingdom", extra("id", vid), true));
                if (i == visits.length() - 1) y += 20;
            }
            y += 4;
            JSONObject evo = k.optJSONObject("evolution");
            text(c, "🌳 Arbre d'évolutions — " + (evo == null ? "" : evo.optString("name"))
                    + " : 5 stades × 6 branches", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 8;
            JSONArray tree = evo == null ? null : evo.optJSONArray("tree");
            if (tree != null) for (int stage = 0; stage < tree.length(); stage++) {
                JSONArray row = tree.optJSONArray(stage); if (row == null) continue;
                for (int br = 0; br < row.length(); br++) {
                    JSONObject node = row.optJSONObject(br); if (node == null) continue;
                    float x = br * 16 + 3;
                    card(c, x, y, 15, 13, node.optBoolean("unlocked") ? 0xE66D28D9 : 0xE637474F);
                    nextSilhouette = !node.optBoolean("unlocked");
                    drawArtCellAnim(c, Math.floorMod(br * 5 + stage * 7, 32), x + 7.5f, y + 4.6f,
                            2.6f + stage * 0.5f, false, Math.floorMod(br + stage, 10), 4, 3, 0.9f);
                    if (!node.optBoolean("unlocked"))
                        textCenter(c, "?", x + 7.5f, y + 6.4f, 4.4f, 0xFFFFE58A, true);
                    textCenterFit(c, node.optString("branch"), x + 7.5f, y + 10.2f, 2.7f, Color.WHITE, true, 14);
                    textCenter(c, "⚡" + node.optInt("power"), x + 7.5f, y + 12.8f, 2.5f, 0xFFFFE58A, false);
                }
                y += 15;
            }
            text(c, "Chaque pet des 2 000 a son arbre complet : change de pet dans l'Index, puis reviens ici.",
                    3, y + 5, 3.2f, 0xFF67E8F9, false);
            return y + 10;
        }


        // ===== 22.0 Citadelle dragon 2.5D : fond peint + sprites détourés =====
        private float animeX(float fx) { return 50f + camX + ((8f + fx / 1000f * 84f) - 50f) * camZoom; }
        private float animeY(float fy) { float hU = viewH(); float base = 20f + fy / 1000f * (hU - 38f);
            return hU * 0.52f + camY + (base - hU * 0.52f) * camZoom; }
        private void drawArtCover(Canvas c, String name, float x, float y, float w, float h, int alpha, float par) {
            Bitmap art = artBitmap(name); if (art == null) return;
            float scale = Math.max(w * u() / art.getWidth(), h * u() / art.getHeight()) * 1.12f;
            float dw = art.getWidth() * scale / u(), dh = art.getHeight() * scale / u();
            float t = calmMode() ? 0f : (System.currentTimeMillis() % 60000) / 1000f;
            float dx = x + (w - dw) / 2f + camX * par + (float)Math.sin(t * 0.11f) * 0.35f;
            float dy = y + (h - dh) / 2f + camY * par * 0.6f;
            Paint ap = new Paint(Paint.FILTER_BITMAP_FLAG); ap.setAlpha(alpha);
            c.save(); c.clipRect(x * u(), y * u(), (x + w) * u(), (y + h) * u());
            c.drawBitmap(art, null, new RectF(dx * u(), dy * u(), (dx + dw) * u(), (dy + dh) * u()), ap);
            c.restore();
        }
        private void drawSpriteCell(Canvas c, String sheet, int idx, float cx, float baseY, float w) {
            // 34.0 : bâtiments/habitats IA anime détourés individuels.
            Bitmap b34 = anime39Bitmap("building", idx + ("habitats".equals(sheet) ? 2 : 0));
            if (b34 != null) {
                float sc = w / Math.max(1, b34.getWidth());
                float dw = b34.getWidth() * sc, dh = b34.getHeight() * sc;
                float bob = calmMode() ? 0 : (float)Math.sin(System.currentTimeMillis()/900.0 + idx) * 0.18f;
                paint.setShader(null); paint.setAlpha(255);
                c.drawBitmap(b34, null, new RectF((cx - dw/2) * u(), (baseY - dh + bob) * u(),
                        (cx + dw/2) * u(), (baseY + bob) * u()), paint);
                return;
            }
            Bitmap bmp = artBitmap(sheet); if (bmp == null) return;
            int cw = bmp.getWidth() / 3, ch = bmp.getHeight() / 2;
            android.graphics.Rect src = new android.graphics.Rect((idx % 3) * cw, (idx / 3) * ch, (idx % 3 + 1) * cw, (idx / 3 + 1) * ch);
            float h = w * ch / Math.max(1f, cw); // 43 ratio natif de la cellule
            float bob = calmMode() ? 0f : (float)Math.sin(System.currentTimeMillis() / 700.0 + idx * 1.7 + cx) * 0.18f;
            paint.setColor(0x44000000);
            c.drawOval(new RectF((cx - w * 0.42f) * u(), (baseY - 1.2f) * u(), (cx + w * 0.42f) * u(), (baseY + 1.4f) * u()), paint);
            Paint sp = new Paint(Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(bmp, src, new RectF((cx - w / 2f) * u(), (baseY - h + bob) * u(),
                    (cx + w / 2f) * u(), (baseY + bob) * u()), sp);
        }
        private int buildingSprite(String item, String kind, int element) {
            String it = item == null ? "" : item.toLowerCase(Locale.FRANCE);
            if ("habitat".equals(kind)) {
                int[] map = {0, 1, 2, 4, 3, 5, 5, 0, 4, 5};
                return map[Math.max(0, Math.min(9, element))];
            }
            if (it.contains("forge") || it.contains("atelier") || it.contains("caserne")) return 1;
            if (it.contains("guilde") || it.contains("hotel") || it.contains("musee")) return 2;
            if (it.contains("magasin") || it.contains("shop") || it.contains("entrepot") || it.contains("laboratoire")) return 3;
            if (it.contains("tour") || it.contains("defense") || it.contains("mur") || it.contains("porte")) return 4;
            if (it.contains("oeuf") || it.contains("egg") || it.contains("autel") || it.contains("nid")) return 5;
            return 0;
        }
        private void drawAnimeKingdomScene(Canvas c) {
            float hU = viewH(), left = -ox() / u(), right = left + getWidth() / u();
            drawArtCover(c, "kingdom", left, 0, right - left, hU, 255, 0.16f);
            // Voile bas léger pour lisibilité, sans masquer la peinture.
            paint.setShader(new LinearGradient(0, hU * 0.55f * u(), 0, hU * u(),
                    0x00060A24, 0x66060A24, Shader.TileMode.CLAMP));
            c.drawRect(left * u(), hU * 0.55f * u(), right * u(), hU * u(), paint);
            paint.setShader(null);
            // Déplacement avatar (joystick ou destination), concret dans la scène.
            if (joyActive && (Math.abs(joyDx) > 0.08f || Math.abs(joyDy) > 0.08f)) {
                avatarLocalX = Math.max(3f, Math.min(97f, avatarLocalX + joyDx * 0.85f));
                avatarLocalY = Math.max(5f, Math.min(96f, avatarLocalY + joyDy * 0.85f));
            } else if (avatarTargetX >= 0) {
                float dx = avatarTargetX - avatarLocalX, dy = avatarTargetY - avatarLocalY;
                double dist = Math.hypot(dx, dy);
                if (dist < 1.4) { avatarTargetX = -1; avatarTargetY = -1;
                    command("explore_move", extra("x", avatarLocalX, "y", avatarLocalY), false); }
                else { avatarLocalX += dx / dist * 0.8f; avatarLocalY += dy / dist * 0.8f; }
            }
            // Placements réels du joueur, triés par profondeur, sprites peints.
            JSONArray islands = arr("islands"); JSONObject island = null;
            for (int i = 0; i < islands.length(); i++) {
                JSONObject isl = islands.optJSONObject(i);
                if (isl != null && isl.optInt("id") == state.optInt("current_island")) island = isl;
            }
            List<JSONObject> pls = new ArrayList<>();
            JSONArray placements = island == null ? null : island.optJSONArray("placements");
            if (placements != null) for (int i = 0; i < placements.length(); i++) {
                JSONObject pl = placements.optJSONObject(i); if (pl != null) pls.add(pl);
            }
            Collections.sort(pls, (a, b) -> Double.compare(a.optDouble("fy", 500), b.optDouble("fy", 500)));
            int drawn = 0;
            for (JSONObject pl : pls) {
                if (drawn >= 26) break;
                String kind = pl.optString("kind", "decor"), item = pl.optString("item", "");
                if ("decor".equals(kind) && drawn > 14) continue;
                int element = Math.abs(item.hashCode()) % 10;
                if (item.length() > 0 && Character.isDigit(item.charAt(item.length() - 1)))
                    element = item.charAt(item.length() - 1) - '0';
                float fx = (float) pl.optDouble("fx", 500), fy = (float) pl.optDouble("fy", 500);
                float cx = animeX(fx), baseY = animeY(fy);
                float depth = 0.72f + fy / 1000f * 0.55f;
                float w = ("habitat".equals(kind) ? 19f : "tower".equals(kind) ? 13f : 16f) * depth * camZoom;
                if (cx < left - 18 || cx > right + 18 || baseY < 8 || baseY > hU + 8) continue;
                boolean sel = pl.optInt("uid") == selectedPlacementUid;
                if (sel) { paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.5f, 0.28f * u()));
                    paint.setColor(0xFFFFE58A);
                    c.drawOval(new RectF((cx - w * 0.52f) * u(), (baseY - 2.2f) * u(), (cx + w * 0.52f) * u(), (baseY + 2.2f) * u()), paint);
                    paint.setStyle(Paint.Style.FILL); }
                drawSpriteCell(c, "habitat".equals(kind) ? "habitats" : "buildings",
                        buildingSprite(item, kind, element), cx, baseY, w);
                String label = pl.optString("label", item);
                if (!label.isEmpty() && camZoom > 0.72f) {
                    card(c, cx - 8, baseY + 0.6f, 16, 4.6f, 0x9905030D);
                    textCenterFit(c, label, cx, baseY + 4.0f, 2.55f, Color.WHITE, true, 15.5f);
                }
                final int uid = pl.optInt("uid");
                touch(cx - w / 2f, baseY - w * 0.78f, w, w * 0.82f,
                        () -> { selectedPlacementUid = uid; invalidate(); });
                drawn++;
            }
            if (drawn == 0) {
                card(c, 24, hU * 0.42f, 52, 13, 0xD905030D);
                textCenterFit(c, "Royaume vide : place tes bâtiments", 50, hU * 0.42f + 5.2f, 3.6f, Color.WHITE, true, 50);
                textCenterFit(c, "Boutique / Inventaire -> touche le sol", 50, hU * 0.42f + 10f, 3.0f, 0xFFFFE58A, false, 50);
            }
            // Pets de l'équipe : grands, animés, directement dans le royaume.
            JSONArray drs = arr("dragons"); List<JSONObject> shown = new ArrayList<>();
            for (int pass = 0; pass < 2 && shown.size() < 3; pass++)
                for (int i = 0; i < drs.length() && shown.size() < 3; i++) {
                    JSONObject dd = drs.optJSONObject(i); if (dd == null) continue;
                    if ((pass == 0) != (dd.optInt("deck_slot", -1) >= 0)) continue;
                    shown.add(dd);
                }
            for (int i = 0; i < shown.size(); i++) {
                JSONObject dd = shown.get(i); JSONObject ssp = speciesOf(dd.optString("species"));
                float px = 30f + i * 20f, py = hU - 28f + (i % 2) * 2.5f;
                drawDragonEx(c, px, py, 17.5f, ssp, dd.optInt("stage"), false, dd);
                card(c, px - 7.5f, py + 11.2f, 15, 4.8f, 0xD90A0618);
                textCenterFit(c, dd.optString("name"), px, py + 14.8f, 2.8f, Color.WHITE, true, 14.5f);
                final int did = dd.optInt("id");
                touch(px - 9, py - 11, 18, 23, () -> openPetDetailDragon(did, null));
            }
            // Avatar dresseur anime (silhouette peinte simple, marche par rebond).
            float ax = animeX(avatarLocalX * 10f), ay = animeY(avatarLocalY * 10f);
            float bounce = (joyActive || avatarTargetX >= 0) && !calmMode()
                    ? Math.abs((float)Math.sin(System.currentTimeMillis() / 130.0)) * 0.8f : 0f;
            paint.setColor(0x55000000);
            c.drawOval(new RectF((ax - 3.6f) * u(), (ay + 3.8f) * u(), (ax + 3.6f) * u(), (ay + 5.8f) * u()), paint);
            paint.setColor(0xFF2A0754);
            Path cape = new Path(); cape.moveTo((ax - 3.2f) * u(), (ay + 4.5f - bounce) * u());
            cape.quadTo(ax * u(), (ay - 5.5f - bounce) * u(), (ax + 3.2f) * u(), (ay + 4.5f - bounce) * u());
            cape.close(); c.drawPath(cape, paint);
            paint.setColor(0xFFFFCC80); c.drawCircle(ax * u(), (ay - 4.6f - bounce) * u(), 2.7f * u(), paint);
            paint.setColor(0xFF17082E);
            c.drawArc(new RectF((ax - 3.1f) * u(), (ay - 8.2f - bounce) * u(), (ax + 3.1f) * u(), (ay - 2.8f - bounce) * u()), 180, 180, true, paint);
            textCenter(c, "🍃", ax + 3.0f, ay - 7.2f - bounce, 3.4f, Color.WHITE, false);
            // Pétales / lucioles en parallaxe.
            if (!calmMode()) for (int i = 0; i < 26; i++) {
                float t = (System.currentTimeMillis() % 20000) / 1000f;
                float px = left + ((i * 37.7f + t * (2 + i % 4)) % Math.max(1f, right - left));
                float py = 14 + ((i * 23.3f + t * 3.1f) % Math.max(10f, hU - 28));
                paint.setColor(i % 3 == 0 ? 0xCCF0ABFC : 0xAAFFF59D);
                c.drawCircle(px * u(), py * u(), 0.32f * u(), paint);
            }
        }

        private String[] buildingDef(String id) {
            // 24.0 audit bâtiments : chaque ID a sa pièce, sa fonction et son action.
            // Aucun écran générique, aucun doublon entre bâtiments/décors/village/habitats.
            if (id != null && id.startsWith("village_")) {
                String[] b = buildingDef(id.substring(8));
                return new String[]{b[0], "Village vivant — " + b[1],
                        b[2] + " (quartier des villageois)", b[3]};
            }
            if (id != null && id.matches("habitat[0-9]")) {
                int e = id.charAt(id.length()-1) - '0';
                return new String[]{"🏡", "Habitat " + elementName(e) + " habité",
                        "Pets " + elementName(e) + " visibles, production et placement propres",
                        "🐉 Pets " + elementName(e)};
            }
            switch (id == null ? "" : id) {
                case "hotel_ville": return new String[]{"🏰","Salle du trône cristal","Profils, lois, croissance et quêtes royales","👤 Gérer profils"};
                case "chateau": return new String[]{"👑","Salle du trône Leaf","Quêtes royales, trésor et audiences des dresseurs","👑 Quêtes royales"};
                case "murs": return new String[]{"🧱","Chemin de ronde obsidienne","Gardes, bannières et défense du périmètre","🛡️ Tester les murs"};
                case "portes": return new String[]{"🚪","Poste des portes gardiennes","Visiteurs, dresseurs et entrées fortifiées","⚔️ Partir en campagne"};
                case "tours_defense": return new String[]{"🗼","Plateforme d'artillerie cristal","Cibles sol/air, gardien et portée des tours","🎯 Tester les tours"};
                case "tour": return new String[]{"🔭","Observatoire de la tour du guet","Observation lointaine et alerte des raids","🔭 Observer les raids"};
                case "caserne": return new String[]{"⚔️","Cour d'entraînement des compagnons","Formation, rôles et pets défenseurs","🃏 Former l'équipe"};
                case "autel_heros": return new String[]{"✨","Sanctuaire des héros","Talents, invocation et lien héroïque","✨ Talents héros"};
                case "temple": return new String[]{"🌿","Temple d'évolution","Évolutions moins chères et branches renforcées","🌿 Préparer une évolution"};
                case "sanctuaire": return new String[]{"🕊️","Jardin de méditation cristal","Soin, lien, endurance et calme des pets","💚 Méditer et soigner"};
                case "entrepot_or": return new String[]{"🪙","Coffre-fort du trésor","Or protégé, coffres et butin de défense","🎁 Ouvrir le coffre"};
                case "entrepot_nourriture": return new String[]{"🍖","Grenier royal et cuisine","Réserves, repas et nourriture des héros","🍖 Collecter les réserves"};
                case "ferme": return new String[]{"🌾","Grange des récoltes","Nourriture chaque minute et récoltes de saison","🌾 Récolter la ferme"};
                case "serre": return new String[]{"🌺","Serre tropicale intérieure","Nourriture rare, plantes chaudes et baies","🌺 Récolter la serre"};
                case "jardin": return new String[]{"🌷","Serre des quatre saisons","Événements saisonniers et nourriture fleurie","🌷 Récolter le jardin"};
                case "laboratoire": return new String[]{"🔬","Laboratoire des ères","Runes, technologies et évolutions expérimentales","🧬 Voir les évolutions"};
                case "musee": return new String[]{"🏛️","Galerie des reliques Leaf","Frise des ères, artefacts et culture du royaume","🏛️ Visiter le musée"};
                case "bibliotheque": return new String[]{"📚","Rayonnages secrets vivants","Talents, cartes et savoir des dresseurs","📚 Lire les talents"};
                case "observatoire": return new String[]{"🔭","Coupole des constellations","Étoiles, shiny et présages célestes","⭐ Lire les constellations"};
                case "ecole": return new String[]{"🎓","Salle des cartes de stratégie","Stratégie, entraînement et métiers efficaces","🎓 Cours de stratégie"};
                case "habitat_leaf": return new String[]{"🌿","Enclos vivant Leaf","Pets placés visibles qui marchent et dorment","🐉 Voir les pets placés"};
                case "nid": return new String[]{"🪺","Nurserie perchée","Œufs au chaud et bébés dragons protégés","🪺 Surveiller le nid"};
                case "nurserie": return new String[]{"🥚","Salle d'incubation gacha","Œufs qui éclosent plus vite sous cristal","🥚 Ouvrir les œufs"};
                case "portail_guilde": return new String[]{"🛡️","Hall de guilde","Boss, quêtes, coffres et membres simulés","🛡️ Entrer en guilde"};
                case "portail": return new String[]{"🌀","Portail d'expéditions","Expéditions longues et rentables vers les îles","🧭 Lancer une expédition"};
                case "portail_decor": return new String[]{"🌌","Entre-mondes ancien","Anomalies, voyages et pets sauvages rares","🌌 Explorer l'anomalie"};
                case "cristal": return new String[]{"🔮","Cœur de cristal mystique","Énergie et fragments de races secrètes","🔮 Récolter l'énergie"};
                case "rocher": return new String[]{"🪨","Grotte des échos runiques","Minerais, runes et vibrations anciennes","⛏️ Miner les runes"};
                case "ruine": return new String[]{"🏺","Temple enfoui oublié","Fossiles, secrets et reliques enfouies","🏺 Fouiller la ruine"};
                case "grotte": return new String[]{"🦇","Galeries sonores","Donjon miniature, échos et trésors cachés","🦇 Explorer la grotte"};
                case "volcan": return new String[]{"🌋","Chambre de magma","Feu, minerais brûlants et boss de lave","🌋 Affronter la lave"};
                case "glacier": return new String[]{"🧊","Palais de givre","Glace, fossiles gelés et cristaux froids","🧊 Extraire le givre"};
                case "forge": return new String[]{"🔥","Cœur de la forge volcanique","Équipements puissants et amélioration des pets","⚒️ Forger un équipement"};
                case "atelier": return new String[]{"🛠️","Forge des inventeurs","Outils, runes et prototypes Leaf","🛠️ Fabriquer un outil"};
                case "boutique": return new String[]{"🛍️","Boutique unique","Une seule boutique : œufs, nourriture, objets, bâtiments, décor, cosmétiques, échange","🛍️ Ouvrir la Boutique"};
                case "marche": return new String[]{"🔁","Échange (Boutique)","Onglet Échange de la Boutique unique, dresseurs simulés","🔁 Ouvrir l'échange"};
                case "fontaine": return new String[]{"⛲","Source souterraine claire","Soin, eau pure et perles lumineuses","💧 Boire et soigner"};
                case "mare": return new String[]{"🪷","Reflet secret aux nénuphars","Poissons, perles et calme des pets eau","🪷 Pêcher des perles"};
                case "cascade": return new String[]{"🌊","Grotte derrière la chute","Énergie eau et trésors cachés par la cascade","🌊 Chercher derrière la chute"};
                case "puits": return new String[]{"🪣","Puits profond du village","Eau fraîche qui renforce fermes et maisons","🪣 Puiser l'eau"};
                case "arbre": return new String[]{"🌳","Canopée aux lucioles","Fruits, baies et nids dans l'arbre ancien","🍎 Récolter les fruits"};
                case "phare": return new String[]{"🗽","Chambre de la lumière","Navigation, signaux et routes entre îles","💡 Allumer le phare"};
                case "pont": return new String[]{"🌈","Arche des voyageurs","Passage, rencontres et dresseurs de passage","🌈 Traverser le pont"};
                case "route": return new String[]{"🛤️","Carrefour des quartiers","Routes du village, bonheur et livraisons","🛤️ Inspecter les routes"};
                case "theatre": return new String[]{"🎭","Scène secrète des dragons","Spectacles, charme et titres attrayants","🎭 Voir les titres"};
                case "maison": return new String[]{"🏠","Maison des villageois","Logement, métiers et bonheur des habitants","🏠 Gérer les habitants"};
                case "deco": return new String[]{"🌸","Jardin de décoration du village","Fontaines, fleurs et bonheur du quartier","🌸 Décorer le village"};
                default:
                    if (id != null && id.startsWith("habitat")) return new String[]{"🏡","Habitat élémentaire habité","Pets de cet élément, production et placement","🐉 Mes dragons"};
                    return new String[]{"✦","Intérieur " + id,"Fonction propre à " + id,"✦ Utiliser " + id};
            }
        }
        private String buildingUpgradeId(String id) {
            switch (id == null ? "" : id) {
                case "sanctuaire": case "temple": return "autel_heros";
                case "cristal": case "forge": case "atelier": return "laboratoire";
                case "boutique": case "marche": return "entrepot_or";
                case "nurserie": case "nid": return "habitat_leaf";
                case "chateau": return "hotel_ville"; case "tour": return "tours_defense";
                case "ferme": case "serre": case "jardin": return "entrepot_nourriture";
                case "portail": case "portail_decor": return "portail_guilde";
                default: return id == null ? "hotel_ville" : id;
            }
        }
        private void openBuilding(String id, String label) {
            interiorBuildingId = id == null ? "" : id;
            interiorBuildingLabel = label == null || label.isEmpty() ? id : label;
            String[] def = buildingDef(interiorBuildingId);
            goScreen(SCR_INTERIOR, interiorBuildingLabel, def[1] + " — " + def[2], def[0]);
        }
        private void performBuildingAction(String id) {
            switch (id == null ? "" : id) {
                case "hotel_ville": case "chateau": goScreen(SCR_MORE,"Profils","Personnage et profils…","👤"); break;
                case "murs": case "tours_defense": command("defense_test",null,true); break;
                case "tour": goScreen(SCR_WORLD,"Observation des raids","Royaumes rivaux et défense…","🔭"); break;
                case "portes": goScreen(SCR_BATTLE,"Campagne","Donjons, arènes, tournois…","⚔️"); break;
                case "caserne": goScreen(SCR_TEAM,"Équipe","Formation et deck…","🃏"); break;
                case "autel_heros": strategyTab=6; goScreen(SCR_STRATEGY,"Héros","Talents et XP héros…","✨"); break;
                case "temple": goScreen(SCR_EVO_INDEX,"Temple d'évolution","Branches, chances et pitié…","🌿"); break;
                case "sanctuaire": command("collect",null,true); goScreen(SCR_TEAM,"Sanctuaire cristal","Équipe apaisée et soignée…","🕊️"); break;
                case "entrepot_or": command("chest_open",null,true); break;
                case "entrepot_nourriture": case "ferme": case "serre": case "jardin": case "arbre": command("collect",null,true); toastMsg="Récolte propre à ce bâtiment collectée"; toastUntil=System.currentTimeMillis()+2600; break;
                case "laboratoire": goScreen(SCR_EVO_INDEX,"Évolutions","Branches et chances…","🌿"); break;
                case "musee": goScreen(SCR_TITLES,"Musée Leaf","Reliques, titres et frise des ères…","🏛️"); break;
                case "bibliotheque": goScreen(SCR_INDEX,"Bibliothèque vivante","2000 espèces et talents…","📚"); break;
                case "observatoire": goScreen(SCR_WORLD,"Observatoire astral","Constellations, shiny et royaumes…","🔭"); break;
                case "ecole": strategyTab=7; goScreen(SCR_STRATEGY,"École des dresseurs","Stratégie, métiers et village…","🎓"); break;
                case "habitat_leaf": goScreen(SCR_DRAGONS,"Habitat Leaf","Pets placés et fiches…","🌿"); break;
                case "nid": goScreen(SCR_EGGS,"Nid douillet","Œufs au chaud et bébés…","🪺"); break;
                case "nurserie": goScreen(SCR_EGGS,"Nurserie","Incubation accélérée et éclosion…","🥚"); break;
                case "portail_guilde": goScreen(SCR_GUILD,"Guilde","Boss et quêtes simulés…","🛡️"); break;
                case "portail": goScreen(SCR_ROUTE,"Portail d'expéditions","Route des 25 îles et expéditions…","🧭"); break;
                case "portail_decor": goScreen(SCR_EXPLORE,"Entre-mondes","Anomalies, pets sauvages et capture…","🌌"); break;
                case "cristal": case "rocher": case "ruine": case "grotte": case "volcan": case "glacier":
                    command("collect",null,true); strategyTab=3; goScreen(SCR_STRATEGY,"Fragments du lieu","Fragments pour débloquer des races secrètes/peu connues…","🔮"); break;
                case "forge": strategyTab=3; goScreen(SCR_STRATEGY,"Forge volcanique","Équipements et runes…","🔥"); break;
                case "atelier": strategyTab=3; goScreen(SCR_STRATEGY,"Atelier Leaf","Outils, prototypes et runes…","🛠️"); break;
                case "boutique": openBoutique48(3); break;
                case "marche": openBoutique48(6); break;
                case "fontaine": case "mare": case "cascade": case "puits": command("collect",null,true); goScreen(SCR_TEAM,"Source du lieu","Équipe soignée, vérifie tes pets…","💧"); break;
                case "phare": case "pont": goScreen(SCR_ROUTE,"Route des 25 îles","Voyage structuré…","🧭"); break;
                case "route": strategyTab=7; goScreen(SCR_STRATEGY,"Routes du village","Quartiers, bonheur et livraisons…","🛤️"); break;
                case "theatre": goScreen(SCR_TITLES,"Titres","Titres attrayants et effets…","👑"); break;
                case "maison": strategyTab=7; goScreen(SCR_STRATEGY,"Village","Villageois et métiers…","🏡"); break;
                case "deco": goScreen(SCR_STRUCTURES,"Structures","Placer et décorer…","🏗️"); break;
                default:
                    if (id != null && id.startsWith("habitat")) goScreen(SCR_DRAGONS,"Mes dragons","Habitats et fiches…","🐉");
                    else if (id != null && id.startsWith("village_")) performBuildingAction(id.substring(8));
                    else goScreen(SCR_KINGDOM16,"Royaume manipulable","Stats et placement…","🏰");
            }
        }

        /** 48 position écran (unités Canvas) d'un habitat placé, via la vraie
         *  projection caméra 3D (Filament ou OpenGL) ; null si hors champ. */
        private float[] projectHabitat48(int element) {
            try {
                JSONObject island = currentIsland();
                JSONArray pls = island == null ? null : island.optJSONArray("placements");
                if (pls == null || world3DView == null) return null;
                JSONObject island14 = state.optJSONObject("island14");
                int ring = island14 == null ? 0
                        : Math.max(0, Math.min(6, island14.optInt("ring")));
                float placeScale = 48f + ring * 7f;
                for (int i = 0; i < pls.length(); i++) {
                    JSONObject pl = pls.optJSONObject(i); if (pl == null) continue;
                    String kind = pl.optString("kind"), item = pl.optString("item");
                    boolean isHab = "habitat".equals(kind)
                            || item.equals("habitat" + element);
                    if (!isHab) continue;
                    int el = item.length() > 0 && Character.isDigit(item.charAt(item.length() - 1))
                            ? item.charAt(item.length() - 1) - '0' : -1;
                    if (el != element) continue;
                    float wx = ((float) pl.optDouble("fx", 500) / 1000f - 0.5f) * placeScale;
                    float wz = ((float) pl.optDouble("fy", 500) / 1000f - 0.5f)
                            * (40f + ring * 6f);
                    int theme = island.optInt("theme", 2);
                    float wy = World3DGeometry.terrainHeight(wx, wz, theme) + 4.6f;
                    float[] pr = world3DView instanceof FilamentWorldView
                            ? ((FilamentWorldView) world3DView).project(wx, wy, wz)
                            : world3DView instanceof World3DView
                            ? ((World3DView) world3DView).project(wx, wy, wz) : null;
                    if (pr == null) return null;
                    return new float[]{(pr[0] - ox()) / u(), pr[1] / u()};
                }
            } catch (Throwable ignored) {}
            return null;
        }
        /** 48 chiffres gagnés qui montent après une récolte (simple, fluide). */
        private void drawHarvestFx48(Canvas c) {
            long age = System.currentTimeMillis() - harvestFx48Start;
            if (harvestFx48Start == 0 || age < 0 || age > 1500 || harvestFx48Text.isEmpty())
                return;
            float p = age / 1500f;
            int alpha = (int) (255 * (1f - p));
            paint.setAlpha(alpha);
            textCenter(c, harvestFx48Text, harvestFx48X,
                    harvestFx48Y - (calmMode() ? 2f : p * 9f), 4.6f,
                    0xFFFFD54F, true);
            paint.setAlpha(255);
        }
        /** 48 bouton « 🪙 Récolter » clignotant sur chaque habitat PLEIN
         *  (bank >= cap), jauges sur les producteurs non pleins, compteur
         *  global + Tout récolter dès 1 pleine, météo du jour. Dessiné en
         *  dernier du HUD : jamais caché par l'interface, zone tactile large. */
        private void drawHarvest48(Canvas c, float left, float right, float hU) {
            java.util.List<JSONObject> items = harvest48Items();
            int full = 0; long totalBank = 0, totalCap = 0;
            for (JSONObject it : items) {
                if (it.optBoolean("full")) full++;
                totalBank += it.optLong("bank"); totalCap += it.optLong("cap");
            }
            float pulse = pulse48();
            // Météo du jour + bonus, sous la carte titre.
            String[] w48 = weather48();
            if (!w48[0].isEmpty()) {
                card(c, left + 2, 21, 31, 7.5f, 0xCC0A0618);
                textCenterFit(c, "🌤️ " + w48[0]
                                + (w48[1].isEmpty() ? "" : " • " + w48[1]),
                        left + 17.5f, 26.2f, 2.9f, 0xFFFFE58A, true, 29.5f);
            }
            // Compteur global + Tout récolter (dès 1 récolte pleine).
            float cx = (left + right) / 2f;
            if (full >= 1) {
                int alpha = (int) (190 + 65 * pulse);
                float bw = 40f * (0.97f + 0.05f * pulse);
                button(c, cx - bw / 2f, 10.8f, bw, 8.6f,
                        "🪙 " + full + (full > 1 ? " récoltes pleines" : " récolte pleine")
                                + " — Tout récolter",
                        (alpha << 24) | 0xB45309, () -> collectAll48());
            } else if (totalCap > 0) {
                card(c, cx - 19, 10.8f, 38, 8.6f, 0xCC0A0618);
                textCenterFit(c, "🌾 Récoltes " + totalBank + "/" + totalCap + " 🪙",
                        cx, 16.4f, 3.1f, 0xFFA7F3D0, true, 36f);
            }
            // Badges projetés sur les bâtiments/habitats.
            int fallbackIdx = 0;
            for (JSONObject it : items) {
                long bank = it.optLong("bank"), cap = it.optLong("cap");
                if (cap <= 0) continue;
                int el = it.optInt("element");
                float[] pos = projectHabitat48(el);
                boolean projected = pos != null;
                float bx, by;
                if (projected) { bx = pos[0]; by = pos[1]; }
                else if (it.optBoolean("full")) {
                    // Habitat plein non placé/hors champ : rangée de repli visible.
                    bx = left + 16 + (fallbackIdx % 4) * 22f;
                    by = 33 + (fallbackIdx / 4) * 11f;
                    fallbackIdx++;
                } else continue;
                bx = Math.max(left + 12f, Math.min(right - 12f, bx));
                by = Math.max(23f, Math.min(hU - 25f, by));
                if (it.optBoolean("full")) {
                    float bw = 20f * (0.94f + 0.10f * pulse), bh = 8.8f;
                    int alpha = (int) (185 + 70 * pulse);
                    final int fel = el; final long fbank = bank;
                    final float fbx = bx, fby = by;
                    button(c, bx - bw / 2f, by - bh / 2f, bw, bh,
                            "🪙 Récolter +" + bank,
                            (alpha << 24) | 0xD97706,
                            () -> collect48(fel, fbank, fbx, fby - 4f));
                    // Zone tactile généreuse autour du badge.
                    touch(bx - bw / 2f - 2.5f, by - bh / 2f - 2.5f, bw + 5f, bh + 5f,
                            () -> collect48(fel, fbank, fbx, fby - 4f));
                } else if (projected && bank > 0) {
                    // Jauge de remplissage lisible au-dessus du producteur.
                    bar(c, bx - 7.5f, by - 1.2f, 15, 2.2f,
                            Math.min(1f, bank / (float) cap), 0xFFFFD54F);
                    textCenterFit(c, bank + "/" + cap, bx, by + 4.6f, 2.4f,
                            Color.WHITE, true, 16f);
                }
            }
            drawHarvestFx48(c);
        }
        private void drawWorld3DHUD(Canvas c) {
            float hU = viewH(), left = -ox() / u(), right = left + getWidth() / u();
            JSONObject strat = state.optJSONObject("strategy12");
            card(c, left + 2, 11, 30, 9, 0xCC0A0618);
            textCenterFit(c, "🏰 Mon royaume", left + 17, 15, 3.5f, Color.WHITE, true, 28);
            textCenterFit(c, "Glisse • pince • 2 doigts", left + 17, 18.6f, 2.45f, 0xFF67E8F9, false, 28);
            button(c, right - 14, 11, 12, 8, kingdomMenu41 ? "✕" : "＋ Menu", 0xE6AD1457,
                    () -> { kingdomMenu41 = !kingdomMenu41; invalidate(); });
            if (kingdomMenu41) {
                String[] labels = {"⚔️ Raid formes", "🛍️ Boutique", "⬆️ Améliorer", "🎨 Personnaliser", "🏗️ Placer", "🏝️ Îles", "👀 Visiter"};
                for (int i = 0; i < labels.length; i++) { final int idx = i;
                    button(c, right - 27, 19.5f + i * 6.9f, 25, 6.3f, labels[i], 0xE6170A2E, () -> {
                        kingdomMenu41 = false;
                        if (idx == 0) openRoute37("raid"); else if (idx == 1) openRoute37("boutique");
                        else if (idx == 2) openRoute37("batiments");
                        else if (idx == 3) openRoute37("personnaliser");
                        else if (idx == 4) openRoute37("placement"); else if (idx == 5) openRoute37("iles");
                        else openRoute37("visiter"); }); }
            }
            float jx = left + 13, jy = hU - 24;
            paint.setColor(0xAA0A0618); c.drawCircle(jx*u(),jy*u(),10.5f*u(),paint);
            paint.setColor(0xCC7C3AED); c.drawCircle((jx+joyDx*6f)*u(),(jy+joyDy*6f)*u(),5.2f*u(),paint);
            textCenter(c,"🕹️",jx+joyDx*6f,jy+joyDy*6f+1.7f,4.6f,Color.WHITE,true);
            textCenter(c,"Joueur",jx,jy+13.5f,2.8f,Color.WHITE,true);
            JSONObject sel = selectedPlacement();
            boolean hasSel = selectedWorldUid >= 0 || sel != null;
            if (hasSel) {
                String item = selectedWorldUid >= 0 ? selectedWorldItem : sel.optString("item","");
                String label = selectedWorldUid >= 0 ? selectedWorldLabel : sel.optString("label",item);
                String kind = selectedWorldUid >= 0 ? selectedWorldKind : sel.optString("kind","");
                int uid = selectedWorldUid >= 0 ? selectedWorldUid : sel.optInt("uid");
                boolean synthetic = false; // 39 aucun bâtiment système
                String[] def = buildingDef(item);
                float px = 29, pw = 48, py = hU - 35;
                card(c, px, py, pw, 24, 0xF20A0618);
                text(c, fit(def[0]+" "+label, pw-4, 3.9f), px+2, py+5.5f, 3.9f, Color.WHITE, true);
                text(c, fit(def[1]+" • "+def[2], pw-4, 2.8f), px+2, py+10, 2.8f, 0xFF67E8F9, false);
                final String fItem=item, fLabel=label; final int fUid=uid;
                String[] acts=kingdomMore41?new String[]{world3dMoveMode?"✓ Sol…":"↔️ Déplacer","📦 Stocker","🗑️ Supprimer","－ Moins"}:new String[]{"⬆ Améliorer","🏠 Entrer","＋ Plus"};
                for(int i=0;i<acts.length;i++){
                    final int ai=i;
                    button(c, px+1.5f+i*(45f/acts.length), py+12.5f, 45f/acts.length-0.8f, 8.5f, acts[i],
                            ai==0?0xFF7C3AED:ai==1?0xFF0891B2:ai==2?0xFFEF6C00:ai==3?0xFF3949AB:0xFF8E2424, () -> {
                        if(!kingdomMore41 && ai==2){kingdomMore41=true;invalidate();}
                        else if(kingdomMore41 && ai==3){kingdomMore41=false;invalidate();}
                        else if(!kingdomMore41 && ai==0){command("building16_upgrade",extra("id",buildingUpgradeId(fItem)),true);syncWorld3D(true);}
                        else if(!kingdomMore41 && ai==1){openBuilding(fItem,fLabel);}
                        else if(kingdomMore41 && ai==0){world3dMoveMode=!world3dMoveMode;invalidate();}
                        else if(kingdomMore41 && ai==1){
                            if(synthetic){
                                command("building16_store",extra("id",buildingUpgradeId(fItem)),true);
                            }else command("store_structure",extra("island_id",state.optInt("current_island"),"uid",fUid),true);
                            selectedWorldUid=-1;selectedPlacementUid=-1;syncWorld3D(true);
                        }else{
                            if(synthetic){
                                command("building16_delete",extra("id",buildingUpgradeId(fItem)),true);
                            }else command("sell_structure",extra("island_id",state.optInt("current_island"),"uid",fUid,"confirm",true),true);
                            selectedWorldUid=-1;selectedPlacementUid=-1;syncWorld3D(true);
                        }
                    });
                }
            } else if (strat != null) {
                card(c, 34, hU - 24, 38, 13, 0xCC0A0618);
                textCenter(c, "♟️ Puissance formation " + strat.optInt("formation_power"), 53, hU - 18.5f, 3.4f, Color.WHITE, true);
                textCenter(c, "Touche un bâtiment", 53, hU - 14, 3.0f, 0xFFFFE58A, false);
            }
            // 37 zoom au pincement seulement, aucun bouton ＋/－/🎯.
            drawHarvest48(c, left, right, hU); // 48 en dernier : jamais caché
        }

        // ---- 12.0 Stratégie, chantiers, simulations énormes ----
        private float drawStrategy(Canvas c, float y) {
            JSONObject strat = state.optJSONObject("strategy12");
            JSONObject sim = state.optJSONObject("simulation12");
            anchor46("Stratégie & simula", y); text(c, "♟️ Stratégie & simulations", 3, y + 5, 5.4f, Color.WHITE, true);
            button(c, 72, y, 25, 9, "🏰 Citadelle dragon", 0xFF7C3AED,
                    () -> goScreen(SCR_WORLD3D, "Citadelle dragon", "Bâtiments en vraie 3D…", "🏰"));
            y += 12;
            String[] tabs = {"🏗️ Bâtiments", "🃏 Formation", "✨ Compétences",
                    "🔨 Forge", "⚔️ Attaques", "🌍 Monde ouvert", "⭐ XP Héros",
                    "🏡 Village", "🃏 Cartes", "🌍 Simulations", "🎮 Jeux", "🏝️ Île"};
            for (int i = 0; i < tabs.length; i++) {
                final int tab = i;
                button(c, 2 + (i % 5) * 19.4f, y + (i / 5) * 10.5f, 18.6f, 9, tabs[i],
                        strategyTab == i ? 0xFFAD1457 : 0xFF37474F,
                        () -> { strategyTab = tab; scroll = 0; invalidate(); });
            }
            y += 34;
            if (strategyTab == 10) return drawModesTab(c, y);
            if (strategyTab == 11) return drawIslandTab(c, y);
            if (strat == null) { text(c, "Stratégie en chargement…", 3, y + 6, 4, Color.WHITE, false); return y + 12; }
            if (strategyTab == 0) {
                text(c, "Ouvriers " + strat.optInt("workers_busy") + "/" + strat.optInt("workers")
                        + " • chaque palier : plus grand, plus haut, nouvelles couleurs/toit/bannière",
                        3, y + 5, 3.5f, 0xFFFFE58A, true);
                y += 9;
                JSONArray buildings = strat.optJSONArray("buildings");
                if (buildings != null) for (int i = 0; i < buildings.length(); i++) {
                    JSONObject b = buildings.optJSONObject(i); if (b == null) continue;
                    float x = (i % 2 == 0) ? 3 : 51;
                    if (i % 2 == 0 && i > 0) y += 25;
                    card(c, x, y, 46, 23, b.optBoolean("building") ? 0xFF4A148C : 0xFF1E1B4B);
                    text(c, fit(b.optString("name") + " • Niv." + b.optInt("level"), 42, 3.9f),
                            x + 3, y + 6, 3.9f, Color.WHITE, true);
                    text(c, fit("Palier " + b.optString("tier_name") + " → " + b.optString("next_tier_name")
                            + " • taille " + b.optInt("visual_scale_pct") + "%→"
                            + b.optInt("next_visual_scale_pct") + "%", 42, 3.0f),
                            x + 3, y + 11, 3.0f, 0xFF67E8F9, false);
                    text(c, "Prod " + b.optInt("production") + " • Déf " + b.optInt("defense")
                            + " • Portée " + b.optInt("range") + " • Dégâts " + b.optInt("damage"),
                            x + 3, y + 15.5f, 2.9f, 0xFFFFE58A, false);
                    final String bid = b.optString("id");
                    if (b.optBoolean("building")) {
                        button(c, x + 3, y + 17, 40, 5.5f,
                                "🏗️ " + fmtTime(b.optLong("ready_in")) + " • finir " + b.optInt("speedup_gems") + "💎",
                                0xFF8E24AA, () -> command("building_speedup", extra("id", bid), true));
                    } else {
                        button(c, x + 3, y + 17, 40, 5.5f,
                                "⬆ Chantier " + b.optLong("cost") + "🪙 • " + fmtTime(b.optLong("build_seconds")),
                                0xFF7C3AED, () -> command("building_start_upgrade", extra("id", bid), true));
                    }
                    if (i == buildings.length() - 1) y += 25;
                }
                y += 3;
                String[] layouts = {"Défense", "Attaque", "Beauté"};
                for (int i = 0; i < layouts.length; i++) {
                    final String name = layouts[i];
                    button(c, 3 + i * 32, y, 15, 9, "💾 " + name, 0xFF3949AB,
                            () -> command("layout_save", extra("name", name), true));
                    button(c, 19 + i * 32, y, 15, 9, "▶ " + name, 0xFF0891B2,
                            () -> { command("layout_load", extra("name", name), true); syncWorld3D(true); });
                }
                y += 12;
                button(c, 3, y, 46, 10, "🛡️ Tester ma défense (vagues)", 0xFFEF6C00,
                        () -> command("defense_test", null, true));
                button(c, 51, y, 46, 10, "⚔️ Vague réelle du royaume", 0xFFAD1457,
                        () -> command("defense_wave", null, true));
                y += 13;
                JSONArray replay = strat.optJSONArray("battle_replay");
                if (replay != null) for (int i = Math.max(0, replay.length() - 3); i < replay.length(); i++) {
                    text(c, fit("• " + replay.optString(i), 92, 3.1f), 4, y + 4, 3.1f, 0xFFD8B4FE, false);
                    y += 6;
                }
                return y + 4;
            }
            if (strategyTab == 1) {
                text(c, "Puissance formation " + strat.optInt("formation_power")
                        + " • IA : " + strat.optString("ai_mode"), 3, y + 5, 4.0f, 0xFFFFE58A, true);
                button(c, 74, y, 23, 9, "🤖 Changer IA", 0xFF5E35B1,
                        () -> command("strategy_ai", null, true));
                y += 12;
                JSONArray formation = strat.optJSONArray("formation");
                if (formation != null) for (int i = 0; i < formation.length(); i++) {
                    JSONObject f = formation.optJSONObject(i); if (f == null) continue;
                    float x = 3 + (i % 3) * 32;
                    if (i % 3 == 0 && i > 0) y += 31;
                    card(c, x, y, 30, 29, i < 3 ? 0xFF6A1B2A : 0xFF1E1B4B);
                    JSONObject sp = speciesOf(f.optString("species"));
                    if (f.optInt("dragon_id") >= 0) drawDragonEx(c, x + 15, y + 10, 7, sp, 2, false, null);
                    textCenter(c, fit(f.optString("position"), 28, 3.0f), x + 15, y + 19, 3.0f, 0xFF67E8F9, false);
                    textCenter(c, fit(f.optString("dragon_name") + " • " + f.optInt("power"), 28, 3.4f),
                            x + 15, y + 23, 3.4f, Color.WHITE, true);
                    final int slot = f.optInt("slot");
                    button(c, x + 2, y + 24.5f, 12.5f, 4.2f, "🔁 Dragon", 0xFF3949AB,
                            () -> command("strategy_formation", extra("slot", slot), true));
                    String[] roles = {"Tank", "Dégâts", "Soin", "Contrôle", "Invocation", "Vitesse"};
                    int ri = 0; for (int k = 0; k < roles.length; k++) if (roles[k].equals(f.optString("role"))) ri = k;
                    final String nextRole = roles[(ri + 1) % roles.length];
                    button(c, x + 15.5f, y + 24.5f, 12.5f, 4.2f, f.optString("role"), 0xFFAD1457,
                            () -> command("strategy_formation", extra("slot", slot, "role", nextRole), true));
                    if (i == formation.length() - 1) y += 31;
                }
                y += 3;
                JSONArray recs = strat.optJSONArray("recommendations");
                if (recs != null) for (int i = 0; i < recs.length(); i++) {
                    text(c, fit("💡 " + recs.optString(i), 92, 3.3f), 4, y + 4, 3.3f, 0xFFFFE58A, false);
                    y += 6.5f;
                }
                return y + 4;
            }
            if (strategyTab == 2) {
                text(c, "Actives, passives, talents, runes, crêtes, artefacts, familiers, montures, transcendance",
                        3, y + 5, 3.5f, 0xFFFFE58A, true);
                y += 9;
                JSONArray skills = strat.optJSONArray("skills");
                if (skills != null) for (int i = 0; i < skills.length(); i++) {
                    JSONObject sk = skills.optJSONObject(i); if (sk == null) continue;
                    float x = (i % 2 == 0) ? 3 : 51;
                    if (i % 2 == 0 && i > 0) y += 22;
                    card(c, x, y, 46, 20, 0xFF263238);
                    text(c, fit(sk.optString("name") + " • Niv." + sk.optInt("level"), 42, 3.8f),
                            x + 3, y + 6, 3.8f, Color.WHITE, true);
                    text(c, fit(sk.optString("kind") + " • " + sk.optString("desc"), 42, 2.9f),
                            x + 3, y + 11, 2.9f, 0xFFD8B4FE, false);
                    text(c, "Énergie " + sk.optInt("energy") + " • recharge " + sk.optInt("cooldown")
                            + " • effet +" + sk.optInt("effect_pct") + "%", x + 3, y + 15, 2.9f, 0xFFFFE58A, false);
                    final String sid = sk.optString("id");
                    button(c, x + 27, y + 12.5f, 16, 6, "⬆ " + sk.optLong("cost") + "🪙", 0xFF7C3AED,
                            () -> command("skill_upgrade", extra("id", sid), true));
                    if (i == skills.length() - 1) y += 22;
                }
                return y + 4;
            }

            if (strategyTab == 3) return drawForge15Tab(c, y);
            if (strategyTab == 4) return drawAttacksTab(c, y);
            if (strategyTab == 5) return drawOpenWorld15(c, y);
            if (strategyTab == 6) return drawIdleTab(c, y);
            if (strategyTab == 7) return drawVillageTab(c, y);
            if (strategyTab == 8) return drawCards15Tab(c, y);
            // Simulations énormes hors ligne.
            if (sim != null) {
                card(c, 3, y, 94, 20, 0xFF4A148C);
                text(c, fit("🌍 " + sim.optString("season") + " • " + sim.optString("weather")
                        + " • " + sim.optString("migration"), 90, 3.8f), 6, y + 7, 3.8f, Color.WHITE, true);
                text(c, fit(sim.optString("note"), 90, 3.1f), 6, y + 13, 3.1f, 0xFFFFE58A, false);
                text(c, "Priorité de saison : " + sim.optString("season_choice"), 6, y + 17.5f, 3.2f, 0xFF67E8F9, false);
                y += 23;
            }
            button(c, 3, y, 30, 10, "⏩ +1 jour simulé", 0xFFEF6C00,
                    () -> command("simulation_advance", extra("days", 1), true));
            button(c, 35, y, 30, 10, "⏩ +7 jours", 0xFFAD1457,
                    () -> command("simulation_advance", extra("days", 7), true));
            button(c, 67, y, 30, 10, "🌱 Priorité saison", 0xFF0891B2,
                    () -> command("season_choice", null, true));
            y += 13;
            button(c, 3, y, 46, 10, "🩺 Diagnostic exportable", 0xFF37474F,
                    () -> command("diagnostic_export", null, true));
            JSONObject diag = state.optJSONObject("diagnostic");
            JSONArray dlog = diag == null ? null : diag.optJSONArray("log");
            if (dlog != null && dlog.length() > 0)
                text(c, fit("• " + dlog.optString(dlog.length() - 1), 46, 3.0f), 51, y + 6, 3.0f, 0xFF67E8F9, false);
            y += 13;
            anchor46("Marché simulé", y); text(c, "📈 Marché simulé", 3, y + 5, 4.4f, Color.WHITE, true); y += 8;
            JSONArray market = sim == null ? null : sim.optJSONArray("market");
            if (market != null) for (int i = 0; i < market.length(); i++) {
                JSONObject m = market.optJSONObject(i); if (m == null) continue;
                float x = 3 + (i % 3) * 32;
                if (i % 3 == 0 && i > 0) y += 16;
                card(c, x, y, 30, 14, 0xFF263238);
                textCenter(c, m.optString("name"), x + 15, y + 6, 3.5f, Color.WHITE, true);
                textCenter(c, m.optInt("index") + " • " + m.optString("trend"), x + 15, y + 11, 3.2f, 0xFFFFE58A, false);
                if (i == market.length() - 1) y += 16;
            }
            y += 3;
            anchor46("Royaumes simulés q", y); text(c, "👑 Royaumes simulés qui progressent", 3, y + 5, 4.4f, Color.WHITE, true); y += 8;
            JSONArray kingdoms = sim == null ? null : sim.optJSONArray("kingdoms");
            if (kingdoms != null) for (int i = 0; i < kingdoms.length(); i++) {
                JSONObject k = kingdoms.optJSONObject(i); if (k == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 17;
                card(c, x, y, 46, 15, 0xFF1E1B4B);
                text(c, fit(k.optString("name") + " • Niv." + k.optInt("level"), 42, 3.6f),
                        x + 3, y + 6, 3.6f, Color.WHITE, true);
                text(c, fit("Puissance " + k.optInt("power") + " • " + k.optString("activity"), 42, 3.0f),
                        x + 3, y + 11.5f, 3.0f, 0xFF67E8F9, false);
                if (i == kingdoms.length() - 1) y += 17;
            }
            y += 3;
            JSONArray journal = sim == null ? null : sim.optJSONArray("journal");
            if (journal != null) for (int i = Math.max(0, journal.length() - 5); i < journal.length(); i++) {
                text(c, fit("• " + journal.optString(i), 92, 3.1f), 4, y + 4, 3.1f, 0xFFD8B4FE, false);
                y += 6;
            }
            JSONArray mechanics = strat.optJSONArray("mechanics");
            if (mechanics != null) {
                y += 2;
                text(c, "Mécaniques intégrées (originales) :", 3, y + 4, 3.6f, Color.WHITE, true); y += 7;
                for (int i = 0; i < mechanics.length(); i++) {
                    text(c, fit("• " + mechanics.optString(i), 92, 3.0f), 4, y + 4, 3.0f, 0xFF67E8F9, false);
                    y += 5.5f;
                }
            }
            return y + 4;
        }



        // ---- 14.0 Île agrandissable + terraformage ----
        private float drawIslandTab(Canvas c, float y) {
            JSONObject isl = state.optJSONObject("island14");
            if (isl == null) { text(c, "Île en chargement…", 3, y + 6, 4, Color.WHITE, false); return y + 12; }
            card(c, 3, y, 94, 22, 0xFF2A0754);
            text(c, fit("🏝️ " + isl.optString("ring_name") + " • taille " + isl.optInt("size_pct")
                    + "% • bonus île +" + isl.optInt("bonus_pct") + "%", 90, 4.2f),
                    6, y + 7, 4.2f, Color.WHITE, true);
            text(c, "🪵 Bois " + isl.optLong("wood") + " • 🪨 Pierre " + isl.optLong("stone")
                    + " • 🔧 Outils " + isl.optLong("tools")
                    + " (village : collecte, métiers, modes)", 6, y + 13, 3.4f, 0xFFFFE58A, false);
            text(c, fit(isl.optString("note"), 90, 3.0f), 6, y + 18.5f, 3.0f, 0xFF67E8F9, false);
            y += 25;
            JSONArray rings = isl.optJSONArray("rings");
            if (rings != null) for (int i = 0; i < rings.length(); i++) {
                JSONObject r = rings.optJSONObject(i); if (r == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 24;
                card(c, x, y, 46, 22, r.optBoolean("unlocked") ? 0xFF1B5E20
                        : r.optBoolean("next") ? 0xFF6A1B4D : 0xFF263238);
                text(c, fit((r.optBoolean("unlocked") ? "✅ " : r.optBoolean("next") ? "🔓 " : "🔒 ")
                        + r.optString("name") + " • " + r.optInt("size_pct") + "%", 42, 3.8f),
                        x + 3, y + 6, 3.8f, Color.WHITE, true);
                text(c, fit(r.optString("desc"), 42, 2.9f), x + 3, y + 11, 2.9f, 0xFFD8B4FE, false);
                if (r.optBoolean("next")) {
                    button(c, x + 3, y + 13.5f, 40, 7,
                            "🏝️ Agrandir " + r.optLong("cost_gold") + "🪙 " + r.optLong("cost_wood")
                                    + "🪵 " + r.optLong("cost_stone") + "🪨 • Niv." + r.optInt("req_level"),
                            0xFFAD1457, () -> { command("island_expand", null, true); syncWorld3D(true); });
                } else {
                    text(c, r.optBoolean("unlocked") ? "Anneau ouvert en 3D"
                            : "Niveau " + r.optInt("req_level") + " requis, après l'anneau précédent",
                            x + 3, y + 17, 3.0f, 0xFFFFE58A, false);
                }
                if (i == rings.length() - 1) y += 24;
            }
            y += 3;
            text(c, "🛠️ Terraformage (plages, falaises, ponts, rivières, parcelles, forêts)",
                    3, y + 5, 4.0f, Color.WHITE, true);
            y += 9;
            JSONArray terra = isl.optJSONArray("terraform");
            if (terra != null) for (int i = 0; i < terra.length(); i++) {
                JSONObject t = terra.optJSONObject(i); if (t == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 21;
                card(c, x, y, 46, 19, 0xFF1E1B4B);
                text(c, fit(t.optString("name") + " • Niv." + t.optInt("level")
                        + " (+" + t.optInt("bonus_pct") + "%/niv)", 42, 3.7f),
                        x + 3, y + 6, 3.7f, Color.WHITE, true);
                text(c, fit(t.optString("desc"), 42, 2.9f), x + 3, y + 11, 2.9f, 0xFFD8B4FE, false);
                final String tid = t.optString("id");
                button(c, x + 24, y + 12, 19, 6,
                        "⬆ " + t.optLong("cost_gold") + "🪙 " + t.optLong("cost_wood") + "🪵 "
                                + t.optLong("cost_stone") + "🪨",
                        0xFF7C3AED, () -> { command("terraform", extra("id", tid), true); syncWorld3D(true); });
                if (i == terra.length() - 1) y += 21;
            }
            button(c, 3, y + 2, 46, 10, "🏰 Voir l'île en 3D", 0xFF7C3AED,
                    () -> goScreen(SCR_WORLD3D, "Citadelle dragon", "Île agrandie en 3D…", "🏝️"));
            return y + 16;
        }

        // ---- 14.0 Idle XP Hero : stages, forge, talents, hors ligne, prestige ----
        private float drawIdleTab(Canvas c, float y) {
            JSONObject idle = state.optJSONObject("idle14");
            if (idle == null) { text(c, "XP Héros en chargement…", 3, y + 6, 4, Color.WHITE, false); return y + 12; }
            card(c, 3, y, 94, 24, 0xFF4A148C);
            text(c, fit("⭐ Stage " + idle.optInt("stage") + " • vague " + idle.optInt("wave") + "/5"
                    + (idle.optBoolean("boss") ? " • 👑 BOSS" : "")
                    + " • puissance " + idle.optInt("power") + " vs " + idle.optInt("enemy_power")
                    + " • victoire " + idle.optInt("win_chance_pct") + "%", 90, 4.1f),
                    6, y + 7, 4.1f, Color.WHITE, true);
            text(c, "Prestige " + idle.optInt("prestige") + " • réputation " + idle.optInt("reputation")
                    + " • boss vaincus " + idle.optLong("boss_wins")
                    + " • coffre hors ligne " + idle.optLong("offline_gold") + "🪙",
                    6, y + 13, 3.4f, 0xFFFFE58A, false);
            text(c, fit(idle.optString("note"), 90, 2.9f), 6, y + 19, 2.9f, 0xFF67E8F9, false);
            y += 27;
            button(c, 3, y, 30, 11, idle.optBoolean("boss") ? "👑 Combattre le boss" : "⚔️ Combattre la vague",
                    0xFFAD1457, () -> command("idle_fight", null, true));
            button(c, 35, y, 30, 11, idle.optBoolean("auto") ? "🤖 Auto : OUI" : "🤖 Auto : non",
                    0xFF5E35B1, () -> command("idle_auto", null, true));
            button(c, 67, y, 30, 11, "🎁 Coffre " + idle.optLong("offline_gold") + "🪙",
                    0xFFEF6C00, () -> command("offline_claim", null, true));
            y += 14;
            button(c, 3, y, 46, 10, idle.optBoolean("daily_ready") ? "📅 Quête du jour prête !" : "📅 Quête du jour faite",
                    0xFF0891B2, () -> command("daily14_claim", null, true));
            button(c, 51, y, 46, 10, idle.optBoolean("prestige_ready")
                            ? "👑 Prestige (réputation permanente)" : "👑 Prestige dès le stage 30",
                    0xFF6A1B4D, () -> command("prestige", null, true));
            y += 14;
            anchor46("Forge d'équipement", y); text(c, "🔨 Forge d'équipements (rareté tous les 5 niveaux)", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 9;
            JSONArray gear = idle.optJSONArray("gear");
            if (gear != null) for (int i = 0; i < gear.length(); i++) {
                JSONObject ge = gear.optJSONObject(i); if (ge == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 20;
                card(c, x, y, 46, 18, 0xFF263238);
                text(c, fit(ge.optString("name") + " • Niv." + ge.optInt("level")
                        + " " + ge.optString("rarity"), 42, 3.7f), x + 3, y + 6, 3.7f, Color.WHITE, true);
                text(c, fit(ge.optString("desc"), 42, 2.9f), x + 3, y + 11, 2.9f, 0xFFD8B4FE, false);
                final String gid = ge.optString("id");
                button(c, x + 28, y + 11.5f, 15, 6, "🔨 " + ge.optLong("cost") + "🪙",
                        0xFF7C3AED, () -> command("gear_forge", extra("id", gid), true));
                if (i == gear.length() - 1) y += 20;
            }
            y += 3;
            anchor46("Talents du héros", y); text(c, "🌟 Talents du héros", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 9;
            JSONArray talents = idle.optJSONArray("talents");
            if (talents != null) for (int i = 0; i < talents.length(); i++) {
                JSONObject t = talents.optJSONObject(i); if (t == null) continue;
                float x = 3 + (i % 3) * 32;
                if (i % 3 == 0 && i > 0) y += 20;
                card(c, x, y, 30, 18, 0xFF1E1B4B);
                textCenter(c, fit(t.optString("name") + " " + t.optInt("level"), 28, 3.4f),
                        x + 15, y + 6, 3.4f, Color.WHITE, true);
                textCenter(c, fit(t.optString("desc"), 28, 2.7f), x + 15, y + 10.5f, 2.7f, 0xFFD8B4FE, false);
                final String tid = t.optString("id");
                button(c, x + 5, y + 12, 20, 5.5f, "⬆ " + t.optLong("cost") + "🪙",
                        0xFF7C3AED, () -> command("talent14_up", extra("id", tid), true));
                if (i == talents.length() - 1) y += 20;
            }
            return y + 4;
        }

        // ---- 14.0 Village vivant (Little Village) ----
        private float drawVillageTab(Canvas c, float y) {
            JSONObject v = state.optJSONObject("village14");
            if (v == null) { text(c, "Village en chargement…", 3, y + 6, 4, Color.WHITE, false); return y + 12; }
            card(c, 3, y, 94, 24, 0xFF2A0754);
            text(c, fit("🏡 Villageois " + v.optInt("villagers") + "/" + v.optInt("capacity")
                    + " • bonheur " + v.optInt("happiness") + "% • visiteurs " + v.optInt("visitors")
                    + " • métiers " + v.optInt("assigned") + "/" + v.optInt("villagers"), 90, 4.1f),
                    6, y + 7, 4.1f, Color.WHITE, true);
            text(c, "🪵 " + v.optLong("wood") + " • 🪨 " + v.optLong("stone") + " • 🔧 " + v.optLong("tools")
                    + " • collecte prête : " + v.optInt("collect_ready_min") + " min (plafond 8 h)",
                    6, y + 13, 3.4f, 0xFFFFE58A, false);
            text(c, fit(v.optString("note"), 90, 2.9f), 6, y + 19, 2.9f, 0xFF67E8F9, false);
            y += 27;
            button(c, 3, y, 46, 11, "🧺 Collecter la production", 0xFFAD1457,
                    () -> command("village_collect", null, true));
            button(c, 51, y, 46, 11, "🏰 Voir le village en 3D", 0xFF7C3AED,
                    () -> goScreen(SCR_WORLD3D, "Citadelle dragon", "Village en 3D…", "🏡"));
            y += 14;
            anchor46("Métiers (touche po", y); text(c, "👷 Métiers (touche pour assigner un villageois libre)", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 9;
            JSONArray jobs = v.optJSONArray("jobs");
            if (jobs != null) for (int i = 0; i < jobs.length(); i++) {
                JSONObject j = jobs.optJSONObject(i); if (j == null) continue;
                final String jid = j.optString("id");
                button(c, 3 + i * 19.4f, y, 18.6f, 10,
                        j.optString("name") + " " + j.optInt("count"), 0xFF37474F,
                        () -> command("village_job", extra("id", jid), true));
            }
            y += 13;
            anchor46("Bâtiments du villa", y); text(c, "🏘️ Bâtiments du village", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 9;
            JSONArray buildings = v.optJSONArray("buildings");
            if (buildings != null) for (int i = 0; i < buildings.length(); i++) {
                JSONObject b = buildings.optJSONObject(i); if (b == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 21;
                card(c, x, y, 46, 19, 0xFF1E1B4B);
                text(c, fit(b.optString("name") + " x" + b.optInt("count"), 42, 3.8f),
                        x + 3, y + 6, 3.8f, Color.WHITE, true);
                text(c, fit(b.optString("desc"), 42, 2.9f), x + 3, y + 11, 2.9f, 0xFFD8B4FE, false);
                final String bid = b.optString("id");
                button(c, x + 20, y + 12.5f, 23, 6,
                        "🏗️ " + b.optLong("cost_gold") + "🪙 " + b.optLong("cost_wood") + "🪵 "
                                + b.optLong("cost_stone") + "🪨",
                        0xFF7C3AED, () -> { command("village_build", extra("id", bid), true); syncWorld3D(true); });
                if (i == buildings.length() - 1) y += 21;
            }
            return y + 4;
        }

        // ---- 14.0 Modes inspirés des captures ----
        private float drawModesTab(Canvas c, float y) {
            JSONObject m = state.optJSONObject("modes14");
            if (m == null) { text(c, "Modes en chargement…", 3, y + 6, 4, Color.WHITE, false); return y + 12; }
            card(c, 3, y, 94, 20, 0xFF4A148C);
            text(c, fit("🎮 " + m.optLong("plays") + " parties • 🔥 série quiz " + m.optInt("quiz_streak")
                    + " (record " + m.optInt("quiz_best_streak") + ") • 🐟 " + m.optInt("fish_caught")
                    + " poissons (record " + m.optInt("fish_record_cm") + " cm) • ⚗️ "
                    + m.optInt("recipes") + " recettes", 90, 4.0f), 6, y + 7, 4.0f, Color.WHITE, true);
            text(c, fit(m.optString("note"), 90, 3.0f), 6, y + 13.5f, 3.0f, 0xFF67E8F9, false);
            y += 23;
            y = drawPlay32Section(c, y); // 32.0 : jeux jouables + arène progression
            y = drawModes31Section(c, y); // 31.0 : intégration exhaustive
            y = drawModes30Section(c, y); // 30.0 : modes précédents
            card(c, 3, y, 94, 20, 0xFF263238);
            text(c, fit("🌍 Quiz : " + m.optString("quiz_question"), 90, 3.8f),
                    6, y + 7, 3.8f, Color.WHITE, true);
            JSONArray choices = m.optJSONArray("quiz_choices");
            if (choices != null) for (int i = 0; i < Math.min(3, choices.length()); i++) {
                final int choice = i;
                button(c, 6 + i * 30, y + 11, 27, 7.5f, choices.optString(i), 0xFF3949AB,
                        () -> command("quiz_answer", extra("choice", choice), true));
            }
            y += 23;
            JSONArray modes = m.optJSONArray("modes");
            if (modes != null) for (int i = 0; i < modes.length(); i++) {
                JSONObject mo = modes.optJSONObject(i); if (mo == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 22;
                card(c, x, y, 46, 20, 0xFF1E1B4B);
                text(c, fit(mo.optString("name") + " • Niv." + mo.optInt("level")
                        + " • " + mo.optInt("wins") + " victoires", 42, 3.6f),
                        x + 3, y + 6, 3.6f, Color.WHITE, true);
                text(c, fit(mo.optString("desc"), 42, 2.8f), x + 3, y + 11, 2.8f, 0xFFD8B4FE, false);
                final String mid = mo.optString("id");
                // 32.0 : plus de bouton de probabilité — chaque mode ouvre son vrai jeu.
                button(c, x + 3, y + 13.5f, 40, 6,
                        "▶ Jouer pour de vrai (Jeux)",
                        0xFF2E7D32,
                        () -> openPlay32(play32ForMode14(mid)));
                if (i == modes.length() - 1) y += 22;
            }
            return y + 4;
        }


        // ---- 32.0 Jeux jouables visibles + progression arène cartes ----
        private String play32ForMode14(String modeId) {
            switch (modeId) {
                case "capture": return "capture32";
                case "oeufs_village": return "agriculture32";
                case "construction": return "construction32";
                case "survie": return "survie32";
                case "clans": return "guilde32";
                case "roi": return "histoire32";
                case "td": return "td32";
                case "alchimie": return "alchimie32";
                case "cartes": return "deck32";
                case "minijeux": return "memoire32";
                case "histoire": return "histoire32";
                case "quiz": return "quiz32";
                case "peche": return "peche32";
                case "roguelike": return "roguelike32";
                case "defense_magique": return "td32";
                case "pixel": return "course32";
                case "mmo": return "mmo32";
                case "cache": return "capture32";
                case "clicker": return "clicker32";
                case "donjon_idle": return "campagne32";
                case "tour_conquete": return "roguelike32";
                case "factions": return "autobattler32";
                case "lane": return "arene32";
                default: return null;
            }
        }
        private String play32ForFeature31(String featureId) {
            switch (featureId) {
                case "maze31": return "labyrinthe32";
                case "cooking31": return "cuisine32";
                case "mining31": return "mine32";
                case "expedition31": return "expedition32";
                case "roguelike31": return "roguelike32";
                case "world_boss31": return "boss32";
                default: return null;
            }
        }
        private float drawPlay32Section(Canvas c, float y) {
            JSONObject m32 = state.optJSONObject("modes32");
            JSONObject arena = m32 == null ? null : m32.optJSONObject("arena");
            card(c, 3, y, 94, 24, 0xFF14532D);
            text(c, fit("🎮 Nouveautés 32.0 — " + (m32 == null ? 30 : m32.optInt("total"))
                    + " jeux jouables au doigt, zéro bouton de probabilité", 90, 4.1f),
                    6, y + 7, 4.1f, Color.WHITE, true);
            text(c, fit(arena == null ? "Arène cartes : trophées, couronnes, coffres et ligues"
                    : "🃏 Arène " + arena.optString("league") + " • " + arena.optInt("trophies")
                    + "🏆 • couronnes " + arena.optInt("crowns") + " • coffre "
                    + arena.optInt("chest_progress") + "/10 • V " + arena.optInt("wins")
                    + " / D " + arena.optInt("losses") + " • série " + arena.optInt("streak")
                    + " • 🏹 TD record vague " + (m32 == null ? 0 : m32.optInt("td_best_wave")),
                    90, 3.1f), 6, y + 13.5f, 3.1f, 0xFFB9F6CA, false);
            button(c, 6, y + 16, 28, 7, "🎮 Tous les jeux 32", 0xFF2E7D32,
                    () -> openPlay32(null));
            button(c, 36, y + 16, 28, 7, "🏹 Tower Defense", 0xFFB91C1C,
                    () -> openPlay32("td32"));
            button(c, 66, y + 16, 28, 7, "🃏 Arène cartes", 0xFF6D28D9,
                    () -> openMode26(2));
            return y + 27;
        }

        // ---- 30.0 Nouveaux modes : donjon quotidien, tour infinie, pêche au
        // timing, passe de saison, familier, succès, collection par élément ----
        private float drawModes30Section(Canvas c, float y) {
            JSONObject m30 = state.optJSONObject("modes30");
            if (m30 == null) return y;
            JSONObject syn = m30.optJSONObject("synergy");
            card(c, 3, y, 94, 18, 0xFF311B92);
            text(c, fit("✨ Nouveautés 30.0 • ⚡ Synergies d'équipe +" + (syn == null ? 0 : syn.optInt("pct"))
                    + "% de puissance", 90, 4.1f), 6, y + 7, 4.1f, Color.WHITE, true);
            JSONArray synLines = syn == null ? null : syn.optJSONArray("lines");
            StringBuilder synText = new StringBuilder();
            if (synLines != null) for (int i = 0; i < synLines.length(); i++) {
                if (i > 0) synText.append(" • ");
                synText.append(synLines.optString(i));
            }
            text(c, fit(synText.toString(), 90, 2.9f), 6, y + 13.5f, 2.9f, 0xFF67E8F9, false);
            y += 21;
            // Donjon quotidien | Tour infinie
            JSONObject dd = m30.optJSONObject("daily_dungeon");
            JSONObject tw = m30.optJSONObject("tower");
            card(c, 3, y, 46, 27, 0xFF4A148C);
            text(c, fit("🗝️ Donjon quotidien " + (dd == null ? "" : dd.optString("element_name")), 42, 3.8f),
                    6, y + 6, 3.8f, Color.WHITE, true);
            text(c, fit("Essais restants " + (dd == null ? 0 : dd.optInt("attempts_left")) + "/3 • victoire "
                    + (dd == null ? 0 : dd.optInt("win_chance_pct")) + "%", 42, 3.0f),
                    6, y + 11.5f, 3.0f, 0xFFFFE58A, false);
            text(c, fit("Fragments " + (dd == null ? "" : dd.optString("element_name"))
                    + " + gemmes à la 3e victoire", 42, 2.8f), 6, y + 16, 2.8f, 0xFFD8B4FE, false);
            button(c, 6, y + 19, 40, 6.5f,
                    "▶ Entrer " + (dd == null ? 0 : dd.optInt("cost_food")) + "🍖",
                    dd != null && dd.optInt("attempts_left") > 0 ? 0xFFAD1457 : 0xFF37474F,
                    () -> command("daily_dungeon30", null, true));
            card(c, 51, y, 46, 27, 0xFF1A237E);
            text(c, fit("♜ Tour infinie • étage " + (tw == null ? 0 : tw.optInt("next_floor"))
                    + (tw != null && tw.optBoolean("boss_next") ? " 👹 BOSS" : ""), 42, 3.8f),
                    54, y + 6, 3.8f, Color.WHITE, true);
            text(c, fit("Record " + (tw == null ? 0 : tw.optInt("best")) + " • palier "
                    + (tw == null ? 0 : tw.optInt("checkpoint")) + " • victoire "
                    + (tw == null ? 0 : tw.optInt("win_chance_pct")) + "%", 42, 3.0f),
                    54, y + 11.5f, 3.0f, 0xFFFFE58A, false);
            text(c, fit(tw == null ? "" : tw.optString("modifier"), 42, 2.8f),
                    54, y + 16, 2.8f, 0xFFD8B4FE, false);
            button(c, 54, y + 19, 40, 6.5f,
                    "▶ Monter " + (tw == null ? 0 : tw.optInt("cost_food")) + "🍖", 0xFF3949AB,
                    () -> command("endless_tower30", null, true));
            y += 30;
            // Calendrier 7 jours
            JSONArray cal = dd == null ? null : dd.optJSONArray("calendar");
            if (cal != null && cal.length() > 0) {
                card(c, 3, y, 94, 15, 0xFF263238);
                StringBuilder calText = new StringBuilder("📅 ");
                for (int i = 0; i < cal.length(); i++) {
                    JSONObject d = cal.optJSONObject(i); if (d == null) continue;
                    if (i > 0) calText.append("  •  ");
                    calText.append(i == 0 ? "Auj." : "+" + i + "j").append(" ")
                            .append(d.optString("dungeon_element"));
                }
                text(c, fit(calText.toString(), 90, 3.2f), 6, y + 6.5f, 3.2f, Color.WHITE, true);
                JSONObject today = cal.optJSONObject(0);
                text(c, fit("Événement du jour : " + (today == null ? "" : today.optString("event")),
                        90, 2.9f), 6, y + 12, 2.9f, 0xFF67E8F9, false);
                y += 18;
            }
            // Pêche interactive au timing
            JSONObject fish = m30.optJSONObject("fishing");
            card(c, 3, y, 94, 28, 0xFF004D40);
            text(c, fit("🎣 Pêche au timing • collection " + (fish == null ? 0 : fish.optInt("distinct"))
                    + "/12 • record " + (fish == null ? 0 : fish.optInt("best_cm")) + " cm • météo "
                    + (fish == null ? "" : fish.optString("weather"))
                    + (fish != null && fish.optInt("weather_bonus") > 0
                        ? " (+" + fish.optInt("weather_bonus") + ")" : ""), 90, 3.8f),
                    6, y + 6.5f, 3.8f, Color.WHITE, true);
            float gaugeX = 6, gaugeW = 88, gaugeY = y + 10;
            card(c, gaugeX, gaugeY, gaugeW, 4.5f, 0xFF102027);
            card(c, gaugeX + gaugeW * 0.42f, gaugeY, gaugeW * 0.16f, 4.5f, 0xFF2E7D32); // zone parfaite
            card(c, gaugeX + gaugeW * 0.47f, gaugeY, gaugeW * 0.06f, 4.5f, 0xFFFFD54F); // centre doré
            long phase = System.currentTimeMillis() % 1600;
            float cursor = phase < 800 ? phase / 800f : (1600 - phase) / 800f;
            card(c, gaugeX + gaugeW * cursor - 0.8f, gaugeY - 1, 1.6f, 6.5f, 0xFFFFFFFF);
            text(c, fit("Ferre quand le curseur est dans le vert/doré : meilleur timing = poisson plus rare !",
                    90, 2.9f), 6, y + 19.5f, 2.9f, 0xFFB2DFDB, false);
            button(c, 6, y + 21.5f, 88, 6, "🎣 Ferrer ! (5🍖 appât)", 0xFF00897B, () -> {
                long ph = System.currentTimeMillis() % 1600;
                float pos = ph < 800 ? ph / 800f : (1600 - ph) / 800f;
                int quality = Math.max(0, Math.min(100, Math.round(100 - Math.abs(pos - 0.5f) * 200)));
                command("fishing_cast30", extra("quality", quality), true);
            });
            y += 31;
            // Passe de saison
            JSONObject pass = m30.optJSONObject("season_pass");
            card(c, 3, y, 94, 24, 0xFF6A1B4D);
            text(c, fit("🎟️ Passe de saison • palier " + (pass == null ? 0 : pass.optInt("tier_reached"))
                    + "/30 • " + (pass == null ? 0 : pass.optInt("points")) + " pts • encore "
                    + (pass == null ? 0 : pass.optInt("ends_in_days")) + " jours", 90, 3.9f),
                    6, y + 6.5f, 3.9f, Color.WHITE, true);
            int passPoints = pass == null ? 0 : pass.optInt("points");
            bar(c, 6, y + 9.5f, 88, 3.2f, (passPoints % 100) / 100f, 0xFFFFD54F);
            text(c, fit("Prochaine récompense : " + (pass == null ? "" : pass.optString("next_reward"))
                    + " • points en jouant modes, donjon, tour, quiz, pêche", 90, 2.9f),
                    6, y + 17, 2.9f, 0xFFF8BBD0, false);
            final int claimTier = pass == null ? 0 : pass.optInt("next_claimable");
            button(c, 6, y + 18.5f, 88, 5.5f,
                    claimTier > 0 ? "🎁 Récupérer le palier " + claimTier
                            : "Palier suivant à " + (pass == null ? 100 : pass.optInt("points_next_tier")) + " pts",
                    claimTier > 0 ? 0xFFAD1457 : 0xFF37474F,
                    () -> command("season_pass_claim30",
                            extra("tier", claimTier > 0 ? claimTier
                                    : (pass == null ? 1 : pass.optInt("tier_reached") + 1)), true));
            y += 27;
            // Familier compagnon
            JSONObject comp = m30.optJSONObject("companion");
            card(c, 3, y, 94, 24, 0xFF33691E);
            text(c, fit("🐾 Familier " + (comp == null ? "" : comp.optString("name"))
                    + " • lien niv." + (comp == null ? 0 : comp.optInt("bond_level"))
                    + " (+" + (comp == null ? 0 : comp.optInt("xp_bonus_pct")) + "% XP) • soins restants "
                    + (comp == null ? 0 : comp.optInt("cares_left")) + "/6", 90, 3.9f),
                    6, y + 6.5f, 3.9f, Color.WHITE, true);
            bar(c, 6, y + 9.5f, 88, 3.2f,
                    (comp == null ? 0 : comp.optInt("bond")) / 200f, 0xFFAED581);
            button(c, 6, y + 15, 28, 7, "🍖 Nourrir 20", 0xFF558B2F,
                    () -> command("companion_care30", extra("action", "feed"), true));
            button(c, 36, y + 15, 28, 7, "🎾 Jouer 30🪙", 0xFF558B2F,
                    () -> command("companion_care30", extra("action", "play"), true));
            button(c, 66, y + 15, 28, 7, "💪 Entraîner 35🍖", 0xFF558B2F,
                    () -> command("companion_care30", extra("action", "train"), true));
            y += 27;
            // Succès : disponibles d'abord, puis les plus proches
            text(c, fit("🏆 Succès " + m30.optInt("achievements_claimed") + "/"
                    + m30.optInt("achievements_total")
                    + (m30.optInt("achievements_available") > 0
                        ? " • " + m30.optInt("achievements_available") + " à récupérer !" : ""),
                    90, 4.0f), 3, y + 5, 4.0f, Color.WHITE, true);
            y += 8;
            JSONArray ach = m30.optJSONArray("achievements");
            if (ach != null) {
                java.util.List<JSONObject> rows = new ArrayList<>();
                for (int i = 0; i < ach.length(); i++) {
                    JSONObject a = ach.optJSONObject(i);
                    if (a != null && !a.optBoolean("claimed")) rows.add(a);
                }
                Collections.sort(rows, (a, b) -> {
                    if (a.optBoolean("available") != b.optBoolean("available"))
                        return a.optBoolean("available") ? -1 : 1;
                    float ra = a.optInt("goal") == 0 ? 0 : a.optInt("progress") * 1f / a.optInt("goal");
                    float rb = b.optInt("goal") == 0 ? 0 : b.optInt("progress") * 1f / b.optInt("goal");
                    return Float.compare(rb, ra);
                });
                int shown = Math.min(6, rows.size());
                for (int i = 0; i < shown; i++) {
                    JSONObject a = rows.get(i);
                    card(c, 3, y, 94, 12.5f, a.optBoolean("available") ? 0xFF4E342E : 0xFF263238);
                    text(c, fit((a.optBoolean("available") ? "🏆 " : "▫️ ") + a.optString("name")
                            + " • " + a.optString("desc") + " (" + a.optInt("progress")
                            + "/" + a.optInt("goal") + ")", 62, 3.3f),
                            6, y + 5.5f, 3.3f, Color.WHITE, true);
                    bar(c, 6, y + 8, 58, 2.6f,
                            a.optInt("goal") == 0 ? 0 : a.optInt("progress") * 1f / a.optInt("goal"),
                            0xFFFFD54F);
                    if (a.optBoolean("available")) {
                        final String aid = a.optString("id");
                        button(c, 67, y + 2.5f, 27, 7.5f,
                                "🎁 " + a.optInt("gold") + "🪙 " + a.optInt("gems") + "💎", 0xFFAD1457,
                                () -> command("achievement_claim30", extra("id", aid), true));
                    } else {
                        text(c, a.optInt("gold") + "🪙 " + a.optInt("gems") + "💎",
                                70, y + 7.5f, 3.2f, 0xFFFFE58A, false);
                    }
                    y += 14.5f;
                }
            }
            y += 2;
            // Collection par élément
            anchor46("Collection par élé", y); text(c, "📚 Collection par élément (espèces découvertes)", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 8;
            JSONArray coll = m30.optJSONArray("element_collection");
            if (coll != null) for (int i = 0; i < coll.length(); i++) {
                JSONObject e = coll.optJSONObject(i); if (e == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 15.5f;
                card(c, x, y, 46, 13.5f, 0xFF1E1B4B);
                text(c, fit(e.optString("name") + " " + e.optInt("discovered") + "/" + e.optInt("total")
                        + (e.optInt("next_tier") > 0 ? " • palier " + e.optInt("next_tier") : " • complet !"),
                        42, 3.4f), x + 3, y + 6, 3.4f, Color.WHITE, true);
                bar(c, x + 3, y + 8.5f, 24, 2.6f,
                        e.optInt("total") == 0 ? 0 : e.optInt("discovered") * 1f / e.optInt("total"),
                        0xFF67E8F9);
                if (e.optInt("claimable_tier") > 0) {
                    final int element = e.optInt("element");
                    final int tier = e.optInt("claimable_tier");
                    button(c, x + 29, y + 7, 15, 5.5f, "🎁 " + tier, 0xFFAD1457,
                            () -> command("element_collection_claim30",
                                    extra("element", element, "tier", tier), true));
                }
                if (i == coll.length() - 1) y += 15.5f;
            }
            return y + 5;
        }

        // ---- 31.0 Intégration exhaustive : pièges, bouclier/revanche,
        // recherches, runes, courrier, calendrier, marchand, labyrinthe… ----
        private float drawModes31Section(Canvas c, float y) {
            JSONObject m31 = state.optJSONObject("modes31");
            if (m31 == null) return y;
            card(c, 3, y, 94, 20, 0xFF311B92);
            text(c, fit("🧩 Nouveautés 31.0 • " + m31.optInt("total")
                    + " fonctionnalités • 🏰 défense " + m31.optInt("defense_power")
                    + (m31.optInt("shield_hours_left") > 0
                        ? " • 🛡️ bouclier " + m31.optInt("shield_hours_left") + " h" : "")
                    + (m31.optInt("boost_hours_left") > 0
                        ? " • ⚡ boost " + m31.optInt("boost_hours_left") + " h" : ""),
                    90, 4.1f), 6, y + 7, 4.1f, Color.WHITE, true);
            text(c, fit("🪖 Troupes de clan " + m31.optInt("clan_troops") + "/"
                    + m31.optInt("clan_capacity") + " • 🧹 tickets " + m31.optInt("sweep_tickets")
                    + " • 🤝 " + m31.optInt("friends") + " amis • 📅 série "
                    + m31.optInt("login_streak") + " jours"
                    + (m31.optBoolean("revenge_ready")
                        ? " • 🔥 revanche contre " + m31.optString("last_attacker") : ""),
                    90, 3.1f), 6, y + 13.5f, 3.1f, 0xFF67E8F9, false);
            y += 23;
            button(c, 3, y, 22.5f, 9, "🫧 Souffler bulle", 0xFF1565C0,
                    () -> command("bubble_blow", null, true));
            button(c, 26.5f, y, 22.5f, 9, "🫧 Enchanter souffle", 0xFF6A1B9A,
                    () -> command("bubble_enchant", extra("id", "souffle"), true));
            button(c, 50, y, 22.5f, 9, "🧪 Potion boost bulle", 0xFFAD1457,
                    () -> command("bubble_potion", extra("kind", "use_boost"), true));
            button(c, 73.5f, y, 23.5f, 9, "🛍️ Boutique › Objets", 0xFF2E7D32,
                    () -> openBoutique48(2));
            y += 12;
            JSONArray log = m31.optJSONArray("defense_log");
            if (log != null && log.length() > 0) {
                card(c, 3, y, 94, 13, 0xFF263238);
                StringBuilder sb = new StringBuilder("📜 Journal de défense : ");
                for (int i = 0; i < log.length(); i++) {
                    if (i > 0) sb.append(" • ");
                    sb.append(log.optString(i));
                }
                text(c, fit(sb.toString(), 90, 3.1f), 6, y + 8, 3.1f, 0xFFFFE58A, false);
                y += 16;
            }
            JSONArray entries = m31.optJSONArray("entries");
            String lastCat = "";
            int col = 0;
            if (entries != null) for (int i = 0; i < entries.length(); i++) {
                JSONObject e = entries.optJSONObject(i); if (e == null) continue;
                String cat = e.optString("cat");
                if (!cat.equals(lastCat)) {
                    if (col == 1) { y += 24; col = 0; }
                    lastCat = cat;
                    text(c, "— " + cat + " —", 3, y + 5, 3.9f, 0xFFFFD54F, true);
                    y += 8;
                }
                float x = (col == 0) ? 3 : 51;
                card(c, x, y, 46, 21, 0xFF1E1B4B);
                text(c, fit(e.optString("name"), 42, 3.6f), x + 3, y + 6, 3.6f, Color.WHITE, true);
                text(c, fit(e.optString("desc"), 42, 2.7f), x + 3, y + 11, 2.7f, 0xFFD8B4FE, false);
                text(c, fit(e.optString("status"), 42, 2.9f), x + 3, y + 15.5f, 2.9f, 0xFF67E8F9, false);
                final String fid = e.optString("id");
                boolean maxed = e.optInt("max_level") > 0 && e.optInt("level") >= e.optInt("max_level");
                String play32Id = play32ForFeature31(fid);
                if (play32Id != null) {
                    // 32.0 : labyrinthe/cuisine/mine/expédition/roguelike/boss = vrais jeux.
                    button(c, x + 24, y + 13.5f, 19, 6.5f,
                            "▶ Jouer 32", 0xFF2E7D32,
                            () -> openPlay32(play32Id));
                } else {
                    button(c, x + 24, y + 13.5f, 19, 6.5f,
                            maxed ? "MAX" : "▶ " + e.optString("cost_label"),
                            maxed ? 0xFF37474F : 0xFFAD1457,
                            () -> command("feature31", extra("id", fid), true));
                }
                col++;
                if (col == 2 || i == entries.length() - 1) { y += 24; col = 0; }
            }
            return y + 4;
        }

        private float drawAttacksTab(Canvas c, float y) {
            JSONObject k = state.optJSONObject("kingdom13");
            if (k == null) { text(c, "Attaques en chargement…", 3, y + 6, 4, Color.WHITE, false); return y + 12; }
            card(c, 3, y, 94, 20, 0xFF4A148C);
            text(c, "⚔️ Ligue " + k.optString("league") + " • " + k.optInt("league_points")
                    + " pts • ⭐ " + k.optInt("raid_stars") + " • butin " + k.optLong("raid_loot_gold") + " or",
                    6, y + 7, 4.0f, Color.WHITE, true);
            text(c, "Puissance d'attaque " + k.optInt("attack_power") + " • armée Niv."
                    + k.optInt("army_level") + " • districts " + k.optInt("districts_unlocked") + "/7"
                    + (k.optBoolean("shield_active") ? " • 🛡️ bouclier actif" : ""),
                    6, y + 13, 3.4f, 0xFFFFE58A, false);
            text(c, fit(k.optString("note"), 90, 3.0f), 6, y + 17.5f, 3.0f, 0xFF67E8F9, false);
            y += 23;
            anchor46("Districts du grand", y); text(c, "🏙️ Districts du grand royaume", 3, y + 5, 4.0f, Color.WHITE, true); y += 8;
            JSONArray districts = k.optJSONArray("districts");
            if (districts != null) for (int i = 0; i < districts.length(); i++) {
                JSONObject d = districts.optJSONObject(i); if (d == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 19;
                card(c, x, y, 46, 17, d.optBoolean("unlocked") ? 0xFF1E1B4B
                        : d.optBoolean("next") ? 0xFF6A1B4D : 0xFF37474F);
                text(c, fit((d.optBoolean("unlocked") ? "✓ " : "🔒 ") + d.optString("name")
                        + " • bonus " + d.optInt("bonus_pct") + "%", 42, 3.6f), x + 3, y + 6, 3.6f, Color.WHITE, true);
                text(c, fit(d.optString("desc"), 42, 2.9f), x + 3, y + 11, 2.9f, 0xFFD8B4FE, false);
                if (d.optBoolean("next")) {
                    final int did = d.optInt("id");
                    button(c, x + 24, y + 9.5f, 19, 6.5f,
                            "Débloquer " + d.optLong("cost_gold") + "🪙", 0xFFEF6C00,
                            () -> { command("district_unlock", extra("id", did), true); syncWorld3D(true); });
                }
                if (i == districts.length() - 1) y += 19;
            }
            y += 3;
            button(c, 3, y, 46, 10, "🪖 Entraîner armée (" + k.optLong("army_cost_food") + " nourriture)",
                    0xFF7C3AED, () -> command("army_train", null, true));
            text(c, "🔮 Sorts de royaume", 51, y + 6, 3.8f, Color.WHITE, true);
            y += 13;
            JSONArray spells = k.optJSONArray("spells");
            if (spells != null) for (int i = 0; i < spells.length(); i++) {
                JSONObject sp = spells.optJSONObject(i); if (sp == null) continue;
                float x = 3 + (i % 3) * 32;
                if (i % 3 == 0 && i > 0) y += 17;
                card(c, x, y, 30, 15, 0xFF263238);
                text(c, fit(sp.optString("name") + " " + sp.optInt("level"), 27, 3.3f),
                        x + 2, y + 5.5f, 3.3f, Color.WHITE, true);
                final String sid = sp.optString("id");
                button(c, x + 2, y + 8, 26, 6, "⬆ " + sp.optLong("cost") + "🪙", 0xFF5E35B1,
                        () -> command("spell_upgrade", extra("id", sid), true));
                if (i == spells.length() - 1) y += 17;
            }
            y += 3;
            String[] scopes = {"🌍 Mondial", "🛡️ Guerre guilde", "↩️ Revanches"};
            for (int i = 0; i < 3; i++) {
                final int sc = i;
                button(c, 3 + i * 32, y, 30, 9, scopes[i],
                        attackScope == i ? 0xFFAD1457 : 0xFF37474F,
                        () -> { attackScope = sc; scroll = 0; invalidate(); });
            }
            y += 12;
            JSONArray guilds = k.optJSONArray("guild_rivals");
            if (attackScope == 1 && guilds != null) {
                for (int i = 0; i < guilds.length(); i++) {
                    JSONObject gld = guilds.optJSONObject(i); if (gld == null) continue;
                    text(c, "🛡️ " + gld.optString("name") + " • " + gld.optInt("members")
                            + " membres simulés • puissance " + gld.optInt("power")
                            + " • guerre " + gld.optInt("war_points") + " pts",
                            4, y + 4, 3.3f, 0xFFD8B4FE, false);
                    y += 6;
                }
                y += 2;
            }
            JSONArray opponents = k.optJSONArray("opponents");
            int shown = 0;
            if (opponents != null) for (int i = 0; i < opponents.length() && shown < 12; i++) {
                JSONObject o = opponents.optJSONObject(i); if (o == null) continue;
                if (attackScope == 2 && !o.optBoolean("revenge")) continue;
                float x = (shown % 2 == 0) ? 3 : 51;
                if (shown % 2 == 0 && shown > 0) y += 23;
                card(c, x, y, 46, 21, o.optBoolean("shield_active") ? 0xFF37474F : 0xFF6A1B2A);
                text(c, fit(o.optString("name") + " • Niv." + o.optInt("level"), 42, 3.7f),
                        x + 3, y + 6, 3.7f, Color.WHITE, true);
                text(c, fit(o.optString("guild") + " • défense " + o.optInt("defense_power")
                        + " • victoire " + o.optInt("win_chance_pct") + "%", 42, 3.0f),
                        x + 3, y + 11, 3.0f, 0xFFFFE58A, false);
                text(c, o.optBoolean("shield_active") ? "🛡️ Bouclier de paix actif"
                        : "Butin " + o.optLong("loot_gold") + " or • " + o.optLong("loot_gum") + " chewing-gum",
                        x + 3, y + 15.5f, 3.0f, 0xFF67E8F9, false);
                final String bid = o.optString("bot_id");
                final String scope = attackScope == 1 ? "guild" : attackScope == 2 ? "revenge" : "world";
                button(c, x + 3, y + 16.5f, 19, 4.5f, "🔭 Reconnaître", 0xFF3949AB,
                        () -> command("raid_scout", extra("bot_id", bid), true));
                button(c, x + 24, y + 16.5f, 19, 4.5f, "⚔️ Attaquer", 0xFFAD1457,
                        () -> command("raid_attack13", extra("bot_id", bid, "scope", scope), true));
                shown++;
            }
            if (shown > 0) y += 23;
            if (shown == 0)
                text(c, attackScope == 2 ? "Aucune revanche en attente : perds une attaque simulée et elle apparaîtra ici."
                        : "Aucun adversaire disponible pour le moment.", 4, y + 5, 3.4f, 0xFFFFE58A, false);
            return y + 8;
        }

        private void drawLoading(Canvas c) {
            float hUnits = getHeight() / u();
            Paint sky = new Paint();
            sky.setShader(new LinearGradient(0, 0, 0, getHeight(), 0xFF7EC8E3, 0xFF17082E, Shader.TileMode.CLAMP));
            c.drawRect(-ox(), 0, getWidth(), getHeight(), sky);
            // Île flottante originale + dragons de la collection en vol
            paint.setColor(0xFF4C1D95);
            Path cliff = bezier(new float[][]{{18,hUnits-18},{82,hUnits-18},{68,hUnits-4},{50,hUnits-1},{32,hUnits-5},{18,hUnits-18}});
            cliff.close(); c.drawPath(cliff, paint);
            paint.setColor(0xFF22C55E);
            c.drawOval(new RectF(14*u(),(hUnits-24)*u(),86*u(),(hUnits-12)*u()), paint);
            for (int i=0;i<6;i++) drawTree(c, 24+i*10, hUnits-16-(i%2)*2, 5, i%2==0?0xFF6D28D9:0xFF22C55E);
            JSONArray dragons = arr("dragons");
            for (int i=0;i<Math.min(4,Math.max(1,dragons.length()));i++) {
                JSONObject d = dragons.optJSONObject(i);
                JSONObject sp = d==null ? arr("catalog").optJSONObject(i*37) : speciesOf(d.optString("species"));
                float bob = calmMode()?0:(float)Math.sin(System.currentTimeMillis()/450.0+i)*1.4f;
                drawDragonEx(c, 20+i*20, 24+bob+(i%2)*5, 11, sp, d==null?2:d.optInt("stage"), i%2==1, d);
            }
            textCenter(c, "🏰 Leaf of Legend", 50, 12, 7, Color.WHITE, true);
            textCenter(c, "24.0 • Dragons gacha japonais détourés, encre noire et cel-shading dur, pets armurés animés, Œufs (Index), Combat", 50, 18, 3.8f, 0xFFFFE58A, true);
            float p = Math.min(1f, (System.currentTimeMillis()-loadingStart)/(loadingMode() == 2 ? 250f : loadingMode() == 0 ? 900f : 1800f));
            bar(c, 24, hUnits-10, 52, 3.2f, p, 0xFFFFD166);
            String[] tips={"Astuce : touche les bulles d'or sur les habitats.",
                "Astuce : chaque bâtiment peut être placé sur ton île.",
                "Astuce : les îles s'achètent avec des gemmes gagnées en jeu.",
                "Astuce : l'index montre toutes les évolutions possibles."};
            textCenter(c, tips[(int)(p*tips.length)%tips.length], 50, hUnits-3.5f, 3.2f, Color.WHITE, false);
        }
        private void drawTransition(Canvas c) {
            float hUnits = viewH();
            Paint sky = new Paint();
            sky.setShader(new LinearGradient(0, 0, 0, getHeight(), 0xFF123B5C, 0xFF17082E, Shader.TileMode.CLAMP));
            c.drawRect(-ox(), 0, getWidth(), getHeight(), sky);
            paint.setColor(0xE6FFFFFF);
            for (int i = 0; i < 6; i++) {
                float nx = 8 + ((i * 19 + (calmMode() ? 0 : (System.currentTimeMillis() / 90) % 24)) % 88);
                c.drawOval(new RectF((nx - 7) * u(), (10 + (i % 3) * 7) * u(), (nx + 7) * u(), (15 + (i % 3) * 7) * u()), paint);
            }
            paint.setColor(0xFF22C55E);
            c.drawOval(new RectF(18*u(), (hUnits-25)*u(), 82*u(), (hUnits-13)*u()), paint);
            paint.setColor(0xFF4C1D95);
            Path cliff = bezier(new float[][]{{24,hUnits-16},{76,hUnits-16},{62,hUnits-5},{50,hUnits-2},{38,hUnits-6},{24,hUnits-16}});
            cliff.close(); c.drawPath(cliff, paint);
            for (int i = 0; i < 5; i++) drawTree(c, 30+i*10, hUnits-17-(i%2)*2, 4.5f, i%2==0?0xFF6D28D9:0xFF22C55E);
            JSONArray dragons = arr("dragons");
            for (int i = 0; i < Math.min(4, Math.max(1, dragons.length())); i++) {
                JSONObject d = dragons.optJSONObject(i);
                JSONObject sp = d == null ? arr("catalog").optJSONObject(i*41) : speciesOf(d.optString("species"));
                float bob = calmMode() ? 0 : (float) Math.sin(System.currentTimeMillis()/420.0+i) * 1.2f;
                drawDragonEx(c, 18+i*21, hUnits*0.42f+bob+(i%2)*4, 10, sp, d==null?2:d.optInt("stage"), i%2==1, d);
            }
            textCenter(c, transitionIcon, 50, hUnits*0.20f, 9, Color.WHITE, true);
            textCenter(c, fit(transitionTitle, 88, 5.4f), 50, hUnits*0.20f+8, 5.4f, Color.WHITE, true);
            textCenter(c, fit(transitionSubtitle, 88, 3.7f), 50, hUnits*0.20f+14, 3.7f, 0xFFFFE58A, false);
            float p = transitionDuration <= 0 ? 1f : Math.min(1f,
                    (System.currentTimeMillis()-transitionStart)/(float)transitionDuration);
            bar(c, 24, hUnits-10, 52, 3.2f, p, 0xFFFFD166);
            textCenter(c, "🏰 Leaf of Legend — astuce : touche un bâtiment pour Améliorer, Entrer, Stocker", 50, hUnits-3.5f, 3.1f, Color.WHITE, false);
            // 16.0 emblème château/bouclier/dragons du chargement
            paint.setColor(0xFFFFD54F);
            Path shield = new Path();
            shield.moveTo(44*u(), (hUnits*0.30f)*u()); shield.lineTo(56*u(), (hUnits*0.30f)*u());
            shield.lineTo(56*u(), (hUnits*0.30f+7)*u()); shield.lineTo(50*u(), (hUnits*0.30f+11)*u());
            shield.lineTo(44*u(), (hUnits*0.30f+7)*u()); shield.close(); c.drawPath(shield, paint);
            textCenter(c, "🏰", 50, hUnits*0.30f+6.5f, 6.5f, Color.WHITE, true);
            textCenter(c, "🐉", 40, hUnits*0.30f+6, 6f, Color.WHITE, true);
            textCenter(c, "🐉", 60, hUnits*0.30f+6, 6f, Color.WHITE, true);
        }
        private void drawSideHud(Canvas c) {
            if (screen != SCR_KINGDOM) return;
            JSONObject daily = state.optJSONObject("daily");
            card(c, 1, 11, 15, 17, 0xCC0A0618);
            textCenter(c, "🎉 Jour", 8.5f, 15, 3.1f, 0xFFFFE58A, true);
            textCenter(c, daily==null?"":trunc(daily.optString("surprise"),12), 8.5f, 19, 2.7f, Color.WHITE, false);
            button(c, 2, 21, 13, 6, daily!=null&&daily.optBoolean("claimed")?"✓ Pris":"🎁 Ouvrir", 0xFFAD1457,
                    () -> command("daily_claim", null, true));
            card(c, 84, 11, 15, 17, 0xCC0A0618);
            textCenter(c, "⚔️ Ligue", 91.5f, 15, 3.1f, 0xFFFFE58A, true);
            textCenter(c, state.optString("arena_league"), 91.5f, 19, 2.9f, Color.WHITE, true);
            button(c, 85, 21, 13, 6, "Arène", 0xFFEF6C00,
                    () -> { screen=SCR_BATTLE; scroll=scrollFor(screen); invalidate(); });
        }

        private void drawHeader(Canvas c) {
            float left = -ox() / u(), right = left + getWidth() / u();
            card(c, left, 0, right - left, 9.5f, 0xE60A0618);
            button(c, left + 1, 1, 9, 7.5f, "◀ Retour", navHistory.isEmpty() ? 0xFF37474F : 0xFF6D28D9,
                    () -> { if (!navigateBack()) { saveScroll(); screen = SCR_MENU; scroll = scrollFor(screen); invalidate(); } });
            // 37 en-tête 1 bouton : Retour seulement (Menu = nav du bas).
            // 36 colonnes bornées : titre | profil/XP | ressources, aucune superposition.
            float avail = Math.max(30f, right - (left + 12f));
            float titleW = avail * 0.32f, profW = avail * 0.27f, resW = avail * 0.37f;
            float titleX = left + 12f, profX = titleX + titleW + 1.5f, resX = right - resW - 1f;
            textW(c, "🏰 Leaf of Legend", titleX, 4.2f, 4.2f, Color.WHITE, true, titleW);
            StringBuilder crumb = new StringBuilder("Menu");
            if (!navHistory.isEmpty()) crumb.append(" › ").append(screenName(navHistory.peek()));
            crumb.append(" › ").append(screenName(screen));
            textW(c, screenName(screen), titleX, 8.2f, 2.8f, 0xFF67E8F9, false, titleW);
            textW(c, state.optString("profile", "Royaume") + " Niv." + state.optInt("player_level"),
                    profX, 4.2f, 3.3f, 0xFF67E8F9, true, profW);
            bar(c, profX, 5.6f, Math.max(8f, profW - 1f), 2.0f,
                    state.optInt("player_xp_next") == 0 ? 0
                            : state.optInt("player_xp") / (float) state.optInt("player_xp_next"),
                    0xFF22D3EE);
            textW(c, "🪙" + compactNum(state.optLong("gold")) + "  🍖" + compactNum(state.optLong("food"))
                            + "  💎" + compactNum(state.optLong("gems")) + "  🔮" + compactNum(state.optLong("orbs")),
                    resX, 5.8f, 3.6f, 0xFFFFE58A, true, resW);
            touch(resX, 0.5f, resW, 8.5f, () -> goScreen(SCR_MORE, "Portefeuille",
                    "Ressources, quêtes, conversions et réglages…", "⭐"));
        }

        private void drawNav(Canvas c) {
            float hUnits = getHeight() / u();
            float left = -ox() / u(), widthU = getWidth() / u();
            card(c, left, hUnits - 8.5f, widthU, 8.5f, 0xF205030D);
            float bw = widthU / NAV.length;
            for (int i = 0; i < NAV.length; i++) {
                final int target = i;
                int targetScreen = NAV_SCREENS[i];
                int color = screen == targetScreen ? 0xFF6D28D9 : 0xFF17082E;
                button(c, left + i * bw + 0.5f, hUnits - 7.8f, bw - 1f, 7, NAV[i], color, () -> {
                    beep(ToneGenerator.TONE_PROP_BEEP);
                    if (targetScreen == screen) { scroll = 0; saveScroll(); invalidate(); } // 36 re-tap onglet actif = haut
                    else goScreen(targetScreen, NAV[target].substring(2), "Ouverture de la zone du royaume…", NAV[target].substring(0, 2));
                });
            }
        }

        private void drawTutorial(Canvas c) {
            buttons.clear(); // 36 modal : seul son bouton est touchable
            float hUnits = getHeight() / u();
            paint.setColor(0xCC000000);
            c.drawRect(0, 0, getWidth(), getHeight(), paint);
            card(c, 6, hUnits * 0.22f, 88, 52, 0xFF17082E);
            textCenter(c, "Bienvenue dans ton royaume ! 🐉", 50, hUnits * 0.22f + 9, 5, Color.WHITE, true);
            String[] lines = {
                    "1. Tes dragons produisent de l'or dans leurs habitats.",
                    "2. Nourris-les (🍖), fais-les évoluer, reproduis-les.",
                    "3. Les œufs éclosent à la nurserie, sans argent réel.",
                    "4. Donjon : bouton violet Royaume/Combat, puis Entrer.",
                    "5. Route des 25 îles : voyage structuré, joystick et destination au toucher.",
                    "6. Titres attrayants : guide 👑, effets et échanges réels.",
                    "7. Tout est sauvegardé automatiquement sur ton téléphone.",
                    "LeafStudio2D reste intact dans le dépôt, promis."
            };
            float y = hUnits * 0.22f + 17;
            for (String line : lines) {
                textCenterFit(c, line, 50, y, 3.7f, 0xFFEDE9FE, false, 84);
                y += 6.2f;
            }
            button(c, 25, y + 2, 50, 10, "C'est parti !", 0xFF7C3AED,
                    () -> command("tutorial_done", null, false));
        }

        private float drawKingdom(Canvas c, float y) {
            // Île principale 4.0 : habitats vivants, dragons dedans, œufs, personnages.
            y = drawIsoKingdom(c, y);
            long bankTotal = 0;
            JSONArray habitatsBank = arr("habitats");
            for (int i = 0; i < habitatsBank.length(); i++) {
                JSONObject hb = habitatsBank.optJSONObject(i);
                if (hb != null) bankTotal += hb.optLong("bank");
            }
            button(c, 3, y, 45, 10, bankTotal > 0 ? "🪙 Collecter bulles " + bankTotal : "🪙 Récolter", 0xFFEF6C00, () -> command("collect", null, true));
            long chestIn = state.optLong("chest_ready_in");
            button(c, 52, y, 45, 10, chestIn <= 0 ? "🎁 Coffre prêt !" : "🎁 Coffre " + fmtTime(chestIn),
                    chestIn <= 0 ? 0xFF8E24AA : 0xFF312E81, () -> command("chest_open", null, true));
            y += 13;
            button(c, 3, y, 94, 11, "🛍️ Boutique — Œufs • Nourriture • Objets • Bâtiments • Décor • Cosmétiques • Échange", 0xFFAD1457,
                    () -> openBoutique48(3));
            y += 14;
            button(c, 3, y, 23, 11, "🎒 Inventaire", 0xFFAD1457,
                    () -> goScreen(SCR_INVENTORY, "Inventaire deck", "Tes pets en grandes cartes…", "🎒"));
            button(c, 27, y, 23, 11, "📖 Index 2000", 0xFF3949AB,
                    () -> goScreen(SCR_INDEX, "Index des espèces", "2 000 espèces, 1 000 archétypes…", "📖"));
            button(c, 51, y, 23, 11, "🥚 Œufs", 0xFFEF6C00,
                    () -> openBoutique48(0));
            button(c, 75, y, 22, 11, "🃏 Équipe", 0xFF0891B2,
                    () -> goScreen(SCR_TEAM, "Équipe deck", "6 pets et leurs multiplicateurs…", "🃏"));
            y += 14;
            button(c, 3, y, 30, 10, "🏝️ Mes îles", 0xFF0891B2,
                    () -> goScreen(SCR_ISLANDS, "Tes îles", "Toutes les îles et leurs habitants…", "🏝️"));
            button(c, 35, y, 30, 10, "🧭 Explorer", 0xFFEF6C00,
                    () -> goScreen(SCR_EXPLORE, "Exploration", "Routes, herbes, grottes et rencontres…", "🧭"));
            button(c, 67, y, 30, 10, "🐉 Fiches dragons", 0xFF6D28D9,
                    () -> goScreen(SCR_DRAGONS, "Mes dragons", "Fiches, habitats et évolutions…", "🐉"));
            y += 13;
            button(c, 3, y, 22, 10, "🕳️ Donjon", 0xFF6A1B9A,
                    () -> goScreen(SCR_BATTLE, "Arènes et donjons", "Équipe, héros et stratégie…", "⚔️"));
            button(c, 26.5f, y, 22, 10, "🧭 Route des 25 îles", 0xFF0891B2,
                    () -> { screen = SCR_ROUTE; scroll = scrollFor(screen); invalidate(); });
            button(c, 50, y, 22, 10, "🌍 Monde vivant", 0xFFAD1457,
                    () -> goScreen(SCR_WORLD, "Monde vivant", "Villes, zones et personnages simulés…", "🌍"));
            button(c, 73.5f, y, 23.5f, 10, "👑 Titres", 0xFF6A1B9A,
                    () -> goScreen(SCR_TITLES, "Guide des titres", "Titres attrayants et effets réels…", "👑"));
            y += 13;
            button(c, 3, y, 46, 10, "☁️ Îles flottantes thématiques", 0xFF0891B2,
                    () -> goScreen(SCR_THEMED, "Monde ouvert", "Pets sauvages et îles à acheter sur place…", "🌍"));
            button(c, 51, y, 46, 10, "🗼 Tours gardiennes", 0xFF6A1B9A,
                    () -> goScreen(SCR_TOWERS, "Tours gardiennes", "Gardiens élémentaires du royaume…", "🗼"));
            y += 13;
            button(c, 3, y, 30, 10, "🏗️ Structures", 0xFFEF6C00,
                    () -> goScreen(SCR_STRUCTURES, "Structures plaçables", "Bâtiments et décors de tes îles…", "🏗️"));
            button(c, 35, y, 30, 10, "🔁 Échange (Boutique)", 0xFF8E24AA,
                    () -> openBoutique48(6));
            button(c, 67, y, 30, 10, "🌿 Évolutions", 0xFF6D28D9,
                    () -> goScreen(SCR_EVO_INDEX, "Index des évolutions", "Toutes les branches, à chaque stade…", "🌿"));
            y += 13;
            button(c, 3, y, 46, 10, "🏰 Âges & royaumes rivaux", 0xFF6A1B9A,
                    () -> goScreen(SCR_AGES, "Âges & royaumes", "Histoire, défense, raids et musée…", "🏰"));
            button(c, 51, y, 46, 10, "🗺️ Toutes les îles", 0xFF0891B2,
                    () -> { goScreen(SCR_ROUTE, "Route des 25 îles", "Toutes les îles et leurs animaux…", "🗺️"); });
            y += 13;
            JSONArray activeEvents = arr("events");
            if (activeEvents.length() > 0) {
                JSONObject ev = activeEvents.optJSONObject(0);
                card(c, 3, y, 94, 15, 0xFF4A148C);
                text(c, "🎉 " + ev.optString("name") + " • " + ev.optInt("progress") + "/" + ev.optInt("goal")
                        + " • œuf " + ev.optString("exclusive_name"), 6, y + 9.5f, 3.9f, Color.WHITE, true);
                y += 18;
            }
            text(c, "Habitats (production d'or)", 3, y + 4, 4.6f, Color.WHITE, true);
            y += 7;
            JSONArray habitats = arr("habitats");
            for (int i = 0; i < habitats.length(); i++) {
                JSONObject hab = habitats.optJSONObject(i);
                if (hab == null) continue;
                int e = hab.optInt("element");
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 21;
                int level = hab.optInt("level");
                card(c, x, y, 46, 19, level > 0 ? 0xFF1E1B4B : 0xFF37474F);
                paint.setColor(elementColor(e));
                c.drawCircle((x + 7) * u(), (y + 7) * u(), 4.5f * u(), paint);
                text(c, elementName(e), x + 14, y + 7.5f, 4.4f, Color.WHITE, true);
                if (level > 0) {
                    text(c, "Niv. " + level + "  •  " + hab.optInt("housed") + "/" + hab.optInt("capacity")
                                    + "  •  " + hab.optInt("income_per_min") + "🪙/min",
                            x + 3, y + 13.5f, 3.3f, 0xFFD8B4FE, false);
                    if (hab.optLong("bank") > 0) text(c, "🫧 " + hab.optLong("bank") + " or à collecter sur l'île",
                            x + 3, y + 17.5f, 3.1f, 0xFFFFE58A, true);
                    if (level < 5) {
                        final int el = e;
                        button(c, x + 24, y + 11, 20, 7, "⬆ " + hab.optInt("upgrade_cost") + "🪙",
                                0xFF7C3AED, () -> command("upgrade_habitat", extra("element", el), true));
                    }
                } else {
                    final int el = e;
                    button(c, x + 3, y + 11, 40, 7, "Construire " + hab.optInt("buy_cost") + "🪙",
                            0xFFEF6C00, () -> command("buy_habitat", extra("element", el), true));
                }
                if (i == habitats.length() - 1) y += 21;
            }
            y += 3;
            button(c, 3, y, 94, 9, "🧱 Bâtiments & paliers (liste unique)", 0xFF6D28D9,
                    () -> openRoute37("batiments"));
            y += 12;
            JSONObject counters = state.optJSONObject("counters");
            JSONObject stats = state.optJSONObject("stats");
            if (counters != null && stats != null) {
                textCenter(c, counters.optInt("species") + " espèces • " + counters.optInt("elements")
                                + " éléments • " + stats.optInt("species_owned") + " espèces chez toi • "
                                + stats.optInt("hatched") + " éclosions",
                        50, y + 5, 3.5f, 0xFF67E8F9, false);
                y += 9;
            }
            return y;
        }

        private void hatchEgg(int eggId, int element) {
            JSONObject extra = new JSONObject();
            try { extra.put("egg_id", eggId); extra.put("element", element); } catch (Exception ignored) {}
            JSONObject resp = commandRaw("hatch_place", extra);
            if (resp != null && !resp.optString("msg").isEmpty()) toast(resp.optString("msg"));
            if (resp != null && resp.optBoolean("ok")) {
                JSONArray dragons = arr("dragons");
                int best = -1;
                for (int i = 0; i < dragons.length(); i++) {
                    JSONObject d = dragons.optJSONObject(i);
                    if (d != null) best = Math.max(best, d.optInt("id"));
                }
                hatchDragonId = best;
                hatchAnimUntil = System.currentTimeMillis() + 6000;
                screen = SCR_KINGDOM; scroll = scrollFor(screen); camX = 0; camY = 0; camZoom = 1f;
                vibrate(120); beep(ToneGenerator.TONE_PROP_ACK);
            }
            invalidate();
        }
        private void saveDragonPhoto(JSONObject d) {
            try {
                int w = Math.max(720, getWidth());
                Bitmap bmp = Bitmap.createBitmap(w, w, Bitmap.Config.ARGB_8888);
                Canvas bc = new Canvas(bmp);
                Paint bg = new Paint();
                bg.setShader(new LinearGradient(0, 0, 0, w, 0xFF22D3EE, 0xFF17082E, Shader.TileMode.CLAMP));
                bc.drawRect(0, 0, w, w, bg);
                suppressGL = true; boolean wasGL = glActiveThisFrame; glActiveThisFrame = false;
                drawDragonEx(bc, 50, 52, 30, speciesOf(d.optString("species")), d.optInt("stage"), false, d);
                glActiveThisFrame = wasGL; suppressGL = false;
                java.io.File dir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
                if (dir == null) dir = getFilesDir();
                java.io.File file = new java.io.File(dir, "LeafOfLegend-" + d.optString("name", "dragon") + ".png");
                java.io.FileOutputStream out = new java.io.FileOutputStream(file);
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                out.close();
                toast("📸 Photo sauvée : " + file.getName());
            } catch (Exception e) {
                toast("Photo impossible : " + e.getMessage());
            }
        }
        // ===== 48 EXPÉDITIONS : ses pets partent 1/4/8 h =====
        // ===== 50 ATELIER DE CRÉATION + FACETTES PARTOUT =====
        private Bitmap facet50Bitmap(String path) {
            Bitmap b = artCache.get(path);
            if (b == null) {
                b = decodeSampledAsset(path, 1024);
                if (b != null) artCache.put(path, b);
            }
            return b;
        }
        /** 50 pose IA d'un pet (attaque/joie/sommeil/repas), pieds sur groundY. */
        private boolean drawPose50(Canvas c, int visual, int stage, int pose,
                                   float cx, float groundY, float height,
                                   float[] tint) {
            Bitmap b = facet50Bitmap(Facet50.posePath(visual, stage));
            if (b == null) return false;
            int cellW = b.getWidth() / 4;
            int v = Math.max(0, Math.min(3, pose));
            float w = height * (Facet50.CELL_W / (float) Facet50.CELL_H);
            float top = groundY - height * (Facet50.FEET_Y / (float) Facet50.CELL_H);
            paint.setShader(null); paint.setAlpha(255);
            if (tint != null && (tint[0] != 1f || tint[1] != 1f || tint[2] != 1f)) {
                float[] m = {tint[0], 0, 0, 0, 0, 0, tint[1], 0, 0, 0,
                        0, 0, tint[2], 0, 0, 0, 0, 0, 1, 0};
                paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(m));
            }
            c.drawBitmap(b, new android.graphics.Rect(v * cellW, 0, (v + 1) * cellW, b.getHeight()),
                    new RectF((cx - w / 2) * u(), top * u(),
                            (cx + w / 2) * u(), (top + height) * u()), paint);
            paint.setColorFilter(null);
            return true;
        }
        /** 50 bâtiment IA facettes (vue 0..3), base sur groundY. */
        private boolean drawBuilding50(Canvas c, String id, int view,
                                       float cx, float groundY, float height,
                                       float tint50) {
            int idx = Facet50.buildingIndex(id);
            if (idx < 0) return false;
            Bitmap b = facet50Bitmap(Facet50.buildingPath(idx));
            if (b == null) return false;
            int cellW = b.getWidth() / 4;
            int v = Math.max(0, Math.min(3, view));
            float w = height * (Facet50.CELL_W / (float) Facet50.CELL_H);
            float top = groundY - height * (Facet50.FEET_Y / (float) Facet50.CELL_H);
            paint.setShader(null); paint.setAlpha(255);
            if (tint50 < 0.99f) {
                float[] m = {tint50, 0, 0, 0, 0, 0, tint50, 0, 0, 0,
                        0, 0, tint50, 0, 0, 0, 0, 0, 1, 0};
                paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(m));
            } else paint.setColorFilter(null);
            c.drawBitmap(b, new android.graphics.Rect(v * cellW, 0, (v + 1) * cellW, b.getHeight()),
                    new RectF((cx - w / 2) * u(), top * u(),
                            (cx + w / 2) * u(), (top + height) * u()), paint);
            paint.setColorFilter(null);
            return true;
        }
        private boolean drawBuilding50(Canvas c, String id, int view,
                                       float cx, float groundY, float height) {
            return drawBuilding50(c, id, view, cx, groundY, height, 1f);
        }
        /** 50 icône IA boutique/interface (atlas 16). */
        private boolean drawIcon50(Canvas c, int icon, float cx, float cy, float size) {
            Bitmap b = facet50Bitmap("facet50/decor/icons50.webp");
            if (b == null) return false;
            int cell = b.getWidth() / 4;
            int i = Math.floorMod(icon, 16);
            paint.setShader(null); paint.setAlpha(255); paint.setColorFilter(null);
            c.drawBitmap(b, new android.graphics.Rect((i % 4) * cell, (i / 4) * cell,
                            (i % 4 + 1) * cell, (i / 4 + 1) * cell),
                    new RectF((cx - size / 2) * u(), (cy - size / 2) * u(),
                            (cx + size / 2) * u(), (cy + size / 2) * u()), paint);
            return true;
        }
        private JSONObject v50() {
            return state == null ? null : state.optJSONObject("v50");
        }
        private java.util.List<JSONObject> ownedPets50() {
            java.util.List<JSONObject> out = new ArrayList<>();
            JSONArray dragons = arr("dragons");
            for (int i = 0; i < dragons.length(); i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d != null) out.add(d);
            }
            return out;
        }
        private void saveVariant50() {
            JSONObject var = v50() == null ? null : v50().optJSONObject("variant");
            String name = var == null ? "" : var.optString("name");
            String title = var == null ? "" : var.optString("title");
            JSONObject ex = extra("dragon_id", create50Dragon,
                    "palette", create50Palette, "accessory", create50Accessory,
                    "aura", create50Aura, "name", name, "title", title);
            command("v50_create_pet", ex, true);
            applyFacet50();
        }
        private void photo50() {
            try {
                int W = 1080, H = 1080;
                Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
                Canvas pc = new Canvas(bmp);
                Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG);
                JSONObject ban = v50() == null ? null : v50().optJSONObject("banner");
                int[] cols = {0xFFEF5350, 0xFF42A5F5, 0xFF66BB6A, 0xFF8D6E63,
                        0xFFFFCA28, 0xFFB3E5FC, 0xFFFFEE58, 0xFF5E35B1,
                        0xFF90A4AE, 0xFF26A69A};
                int c1 = ban == null ? 2 : ban.optInt("c1", 2);
                int c2 = ban == null ? 6 : ban.optInt("c2", 6);
                pp.setShader(new LinearGradient(0, 0, 0, H,
                        cols[Math.floorMod(c1, 10)], cols[Math.floorMod(c2, 10)],
                        Shader.TileMode.CLAMP));
                pc.drawRect(0, 0, W, H, pp);
                pp.setShader(null); pp.setColor(0xFF2E7D32);
                pc.drawRect(0, H * 0.78f, W, H, pp);
                // Bâtiments IA du royaume en fond, pets poses joie devant.
                String[] bg = {"hotel_ville", "ferme", "habitat_leaf", "tour"};
                for (int i = 0; i < bg.length; i++) {
                    Bitmap bb = facet50Bitmap(Facet50.buildingPath(
                            Facet50.buildingIndex(bg[i])));
                    if (bb == null) continue;
                    int cell = bb.getWidth() / 4;
                    float bw = W * 0.30f, bh = bw * 320f / 256f;
                    float bx = W * (0.02f + i * 0.24f), by = H * 0.80f - bh;
                    pc.drawBitmap(bb, new android.graphics.Rect(0, 0, cell, bb.getHeight()),
                            new RectF(bx, by, bx + bw, by + bh), pp);
                }
                java.util.List<JSONObject> pets = ownedPets50();
                int n = Math.min(4, pets.size());
                for (int i = 0; i < n; i++) {
                    JSONObject d = pets.get(i);
                    Bitmap pb = facet50Bitmap(Facet50.posePath(
                            petArt48(d), d.optInt("stage")));
                    if (pb == null) continue;
                    int cell = pb.getWidth() / 4;
                    float pw = W * 0.24f, ph = pw * 320f / 256f;
                    float px = W * (0.04f + i * 0.24f), py = H * 0.97f - ph;
                    pc.drawBitmap(pb, new android.graphics.Rect(cell, 0, cell * 2, pb.getHeight()),
                            new RectF(px, py, px + pw, py + ph), pp);
                }
                pp.setColor(Color.WHITE); pp.setTextSize(54f);
                pp.setFakeBoldText(true); pp.setTextAlign(Paint.Align.CENTER);
                pp.setShadowLayer(6f, 0, 3f, 0xAA000000);
                pc.drawText("Leaf of Legend — mon royaume", W / 2f, 80f, pp);
                String motto = ban == null ? "" : ban.optString("motto");
                if (!motto.isEmpty()) {
                    pp.setTextSize(40f);
                    pc.drawText("« " + motto + " »", W / 2f, 140f, pp);
                }
                java.io.File dir = getExternalFilesDir(
                        android.os.Environment.DIRECTORY_PICTURES);
                if (dir == null) dir = getFilesDir();
                java.io.File f = new java.io.File(dir,
                        "leaf-royaume-" + System.currentTimeMillis() + ".png");
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
                bmp.recycle();
                command("v50_photo", null, true);
                toast("📸 Photo enregistrée : " + f.getName());
            } catch (Throwable t) {
                toast("📸 Photo impossible : " + t.getMessage());
            }
            invalidate();
        }
        private float drawAtelier50(Canvas c, float y) {
            anchor46("Atelier de création", y);
            text(c, "🎨 Atelier de création — crée, règle, personnalise", 3, y + 5,
                    5.0f, Color.WHITE, true);
            text(c, "Facettes IA partout : pets poses, bâtiments 4 vues, décor, œufs, icônes. Tout est sauvegardé.",
                    3, y + 11, 3.4f, 0xFFD8B4FE, false);
            y += 16;
            String[] tabs = {"✨ Créer", "🏆 Défi & jeux", "🎛️ Réglages"};
            for (int i = 0; i < 3; i++) {
                final int tab = i;
                button(c, 3 + i * 32, y, 30, 10, tabs[i],
                        atelier50Tab == i ? 0xFFAD1457 : 0xFF312E81,
                        () -> { atelier50Tab = tab; scroll = 0; invalidate(); });
            }
            y += 14;
            if (atelier50Tab == 0) return drawCreate50(c, y);
            if (atelier50Tab == 1) return drawChallenge50(c, y);
            return drawSettings50(c, y);
        }
        private float drawCreate50(Canvas c, float y) {
            java.util.List<JSONObject> pets = ownedPets50();
            JSONObject var = v50() == null ? null : v50().optJSONObject("variant");
            if (create50Dragon < 0 && var != null && var.optInt("dragon_id", -1) >= 0) {
                create50Dragon = var.optInt("dragon_id");
                create50Palette = var.optInt("palette");
                create50Accessory = var.optInt("accessory");
                create50Aura = var.optInt("aura");
            }
            JSONObject base = dragonById(create50Dragon);
            if (base == null && !pets.isEmpty()) {
                base = pets.get(0); create50Dragon = base.optInt("id");
            }
            text(c, "✨ Ta variante de pet (base = un de tes pets)", 3, y + 5, 4.4f,
                    Color.WHITE, true);
            y += 9;
            card(c, 3, y, 94, 34, 0xFF1E1B4B);
            if (base != null) {
                boolean ok = drawPose50(c, petArt48(base), base.optInt("stage"),
                        Facet50.POSE_JOY, 22, y + 32, 30,
                        Facet50.paletteTint(create50Palette));
                if (!ok) drawPetThumb48(c, base, 10, y + 3, 24, 28);
                String vname = var == null ? "" : var.optString("name");
                String vtitle = var == null ? "" : var.optString("title");
                text(c, vname.isEmpty() ? base.optString("name") : vname,
                        40, y + 9, 4.6f, Color.WHITE, true);
                text(c, vtitle.isEmpty() ? "Donne-lui un titre attrayant !"
                                : "« " + vtitle + " »",
                        40, y + 15.5f, 3.6f, 0xFFFFE58A, false);
                text(c, "Palette : " + Facet50.PALETTE_NAMES[create50Palette]
                                + " • " + Facet50.ACCESSORY_NAMES[create50Accessory]
                                + " • Aura " + Facet50.AURA_NAMES[create50Aura],
                        40, y + 22, 3.4f, 0xFFD8B4FE, false);
                text(c, "Visible Menu, fiche, royaume et raid (teinte + pose joie).",
                        40, y + 28, 3.2f, 0xFF81C784, false);
            } else {
                text(c, "🥚 Aucun pet possédé : ouvre un œuf à la Boutique.", 6, y + 12,
                        3.8f, 0xFFFFE58A, true);
            }
            y += 37;
            button(c, 3, y, 30, 10, "🐉 Changer de pet", 0xFF0891B2, () -> {
                if (pets.isEmpty()) return;
                int i = 0;
                for (int k = 0; k < pets.size(); k++)
                    if (pets.get(k).optInt("id") == create50Dragon) i = k;
                create50Dragon = pets.get((i + 1) % pets.size()).optInt("id");
                invalidate();
            });
            button(c, 35, y, 30, 10, "🎨 Palette", 0xFF6D28D9, () -> {
                create50Palette = (create50Palette + 1) % Facet50.PALETTE_NAMES.length;
                invalidate();
            });
            button(c, 67, y, 30, 10, "👑 Accessoire", 0xFF6D28D9, () -> {
                create50Accessory = (create50Accessory + 1) % Facet50.ACCESSORY_NAMES.length;
                invalidate();
            });
            y += 13;
            button(c, 3, y, 30, 10, "✨ Aura", 0xFF6D28D9, () -> {
                create50Aura = (create50Aura + 1) % Facet50.AURA_NAMES.length;
                invalidate();
            });
            button(c, 35, y, 30, 10, "✏️ Nom", 0xFF0891B2, () ->
                    textDialog("Nom de ta variante",
                            var == null ? "" : var.optString("name"), v -> {
                                command("v50_create_pet", extra(
                                        "dragon_id", create50Dragon,
                                        "palette", create50Palette,
                                        "accessory", create50Accessory,
                                        "aura", create50Aura, "name", v,
                                        "title", var == null ? "" : var.optString("title")), true);
                                applyFacet50(); invalidate();
                            }));
            button(c, 67, y, 30, 10, "🏷️ Titre", 0xFF0891B2, () ->
                    textDialog("Titre attrayant (ex : Légende dorée)",
                            var == null ? "" : var.optString("title"), v -> {
                                command("v50_create_pet", extra(
                                        "dragon_id", create50Dragon,
                                        "palette", create50Palette,
                                        "accessory", create50Accessory,
                                        "aura", create50Aura,
                                        "name", var == null ? "" : var.optString("name"),
                                        "title", v), true);
                                applyFacet50(); invalidate();
                            }));
            y += 13;
            button(c, 3, y, 62, 11, "💾 Enregistrer ma variante", 0xFF2E7D32,
                    this::saveVariant50);
            button(c, 67, y, 30, 11, "🗑️ Supprimer", 0xFF37474F, () -> {
                command("v50_delete_creation", extra("what", "variant"), true);
                applyFacet50(); invalidate();
            });
            y += 16;
            // Bannière de royaume
            JSONObject ban = v50() == null ? null : v50().optJSONObject("banner");
            if (ban != null) {
                banner50C1 = ban.optInt("c1", banner50C1);
                banner50C2 = ban.optInt("c2", banner50C2);
                banner50Emblem = ban.optInt("emblem", banner50Emblem);
            }
            int[] cols = {0xFFEF5350, 0xFF42A5F5, 0xFF66BB6A, 0xFF8D6E63,
                    0xFFFFCA28, 0xFFB3E5FC, 0xFFFFEE58, 0xFF5E35B1,
                    0xFF90A4AE, 0xFF26A69A};
            text(c, "🚩 Ta bannière de royaume", 3, y + 5, 4.4f, Color.WHITE, true);
            y += 9;
            paint.setShader(new LinearGradient(3 * u(), y * u(), 97 * u(), (y + 16) * u(),
                    cols[Math.floorMod(banner50C1, 10)], cols[Math.floorMod(banner50C2, 10)],
                    Shader.TileMode.CLAMP));
            c.drawRect(3 * u(), y * u(), 97 * u(), (y + 16) * u(), paint);
            paint.setShader(null);
            textCenter(c, Facet50.EMBLEM_NAMES[Math.floorMod(banner50Emblem, 10)],
                    50, y + 10, 6f, Color.WHITE, true);
            String motto = ban == null ? "" : ban.optString("motto");
            if (!motto.isEmpty())
                textCenter(c, "« " + motto + " »", 50, y + 15, 3.6f, Color.WHITE, true);
            y += 19;
            button(c, 3, y, 22.5f, 10, "🎨 Couleur 1", 0xFF6D28D9, () -> {
                banner50C1 = (banner50C1 + 1) % 10; invalidate(); });
            button(c, 27.5f, y, 22.5f, 10, "🎨 Couleur 2", 0xFF6D28D9, () -> {
                banner50C2 = (banner50C2 + 1) % 10; invalidate(); });
            button(c, 52, y, 22.5f, 10, "⭐ Emblème", 0xFF6D28D9, () -> {
                banner50Emblem = (banner50Emblem + 1) % 10; invalidate(); });
            button(c, 76.5f, y, 20.5f, 10, "✏️ Devise", 0xFF0891B2, () ->
                    textDialog("Devise de ton royaume", motto, v -> {
                        command("v50_create_banner", extra("c1", banner50C1,
                                "c2", banner50C2, "emblem", banner50Emblem,
                                "motto", v), true);
                        invalidate();
                    }));
            y += 13;
            button(c, 3, y, 94, 11, "💾 Enregistrer ma bannière", 0xFF2E7D32, () ->
                    command("v50_create_banner", extra("c1", banner50C1,
                            "c2", banner50C2, "emblem", banner50Emblem,
                            "motto", motto), true));
            y += 16;
            // Thème de royaume
            int theme50 = v50() == null ? 0 : v50().optInt("theme");
            text(c, "🌈 Thème de royaume : " + Facet50.THEME_NAMES[Math.floorMod(theme50, 8)],
                    3, y + 5, 4.4f, Color.WHITE, true);
            y += 9;
            for (int i = 0; i < 8; i++) {
                final int th = i;
                button(c, 3 + (i % 4) * 24, y + (i / 4) * 12, 22.5f, 10,
                        Facet50.THEME_NAMES[i],
                        theme50 == i ? 0xFFAD1457 : 0xFF312E81, () -> {
                            command("v50_theme", extra("theme", th), true);
                            syncWorld3D(true); invalidate();
                        });
            }
            y += 27;
            text(c, "Le thème change sol, ciel et décor du royaume 3D. Tes placements restent.",
                    3, y + 4, 3.3f, 0xFFD8B4FE, false);
            return y + 10;
        }
        private float drawChallenge50(Canvas c, float y) {
            JSONObject ch = v50() == null ? null : v50().optJSONObject("challenge");
            java.util.List<Integer> team = team48Ids("combat");
            text(c, "🏆 Ton défi personnalisé (tes pets, tes règles)", 3, y + 5, 4.4f,
                    Color.WHITE, true);
            y += 9;
            card(c, 3, y, 94, 24, 0xFF1E1B4B);
            text(c, "Mode : " + challenge50Mode + " • Difficulté " + challenge50Diff
                            + " • Équipe combat : " + team.size() + " pet(s)",
                    6, y + 8, 3.8f, Color.WHITE, true);
            if (ch != null)
                text(c, "Parties " + ch.optInt("plays") + " • Victoires "
                                + ch.optInt("wins") + " • Record " + ch.optLong("best"),
                        6, y + 15, 3.6f, 0xFFFFE58A, false);
            text(c, "Récompense en or si tu gagnes. Aucun pet inventé.",
                    6, y + 21, 3.3f, 0xFFD8B4FE, false);
            y += 27;
            String[] modes = {"combat", "raid", "arene", "defense", "boss"};
            button(c, 3, y, 30, 10, "🎮 Mode : " + challenge50Mode, 0xFF6D28D9, () -> {
                int i = 0;
                for (int k = 0; k < modes.length; k++)
                    if (modes[k].equals(challenge50Mode)) i = k;
                challenge50Mode = modes[(i + 1) % modes.length];
                invalidate();
            });
            button(c, 35, y, 30, 10, "⭐ Difficulté " + challenge50Diff, 0xFF6D28D9, () -> {
                challenge50Diff = challenge50Diff % 3 + 1; invalidate(); });
            button(c, 67, y, 30, 10, "🐉 Mon équipe", 0xFF0891B2,
                    () -> openTeamPick48("combat", SCR_ATELIER50));
            y += 13;
            button(c, 3, y, 94, 12, "🏆 Créer et jouer mon défi", 0xFFEF6C00, () -> {
                JSONArray arrTeam = new JSONArray();
                for (int id : team48Ids("combat")) arrTeam.put(id);
                JSONObject mods = new JSONObject();
                try { mods.put("butin_double", 0); } catch (Throwable ignored) {}
                commandRaw("v50_challenge_set", extra("mode", challenge50Mode,
                        "difficulty", challenge50Diff, "team", arrTeam, "mods", mods));
                command("v50_challenge_play", null, true);
                invalidate();
            });
            y += 16;
            text(c, "🛡️ Nouveaux jeux avec tes pets d'inventaire", 3, y + 5, 4.4f,
                    Color.WHITE, true);
            y += 9;
            button(c, 3, y, 45, 11, "🛡️ Défense de vagues (8)", 0xFF2E7D32, () -> {
                JSONArray arrTeam = new JSONArray();
                for (int id : team48Ids("combat")) arrTeam.put(id);
                command("v50_defense", extra("team", arrTeam), true);
                invalidate();
            });
            button(c, 52, y, 45, 11, "👹 Boss rush (5 boss)", 0xFFAD1457, () -> {
                JSONArray arrTeam = new JSONArray();
                for (int id : team48Ids("combat")) arrTeam.put(id);
                command("v50_boss_rush", extra("team", arrTeam), true);
                invalidate();
            });
            y += 14;
            button(c, 3, y, 45, 11, "📸 Photo du royaume", 0xFF0891B2, this::photo50);
            button(c, 52, y, 45, 11, "📖 Livre de visites", 0xFF6D28D9, () -> {
                command("v50_guestbook", null, true); invalidate(); });
            y += 14;
            JSONObject counts = v50() == null ? null : v50().optJSONObject("counts");
            if (counts != null)
                text(c, "Collections : photos " + counts.optInt("photo")
                                + " • défenses " + counts.optInt("defense")
                                + " (record " + counts.optInt("defense_best") + " vagues)"
                                + " • boss rush " + counts.optInt("boss_rush")
                                + " • visites " + counts.optInt("guestbook"),
                        3, y + 5, 3.4f, 0xFF81C784, false);
            y += 10;
            JSONArray guest = v50() == null ? null : v50().optJSONArray("guestbook");
            if (guest != null && guest.length() > 0) {
                text(c, "📖 Dernière visite : " + trunc(guest.optString(guest.length() - 1), 64),
                        3, y + 4, 3.3f, 0xFFD8B4FE, false);
                y += 8;
            }
            text(c, "👥 Préréglages d'équipes nommés", 3, y + 5, 4.4f, Color.WHITE, true);
            y += 9;
            button(c, 3, y, 45, 11, "💾 Enregistrer mon équipe combat", 0xFF2E7D32, () ->
                    textDialog("Nom de l'équipe", "Mes héros", name -> {
                        JSONArray arrTeam = new JSONArray();
                        for (int id : team48Ids("combat")) arrTeam.put(id);
                        command("v50_team_preset", extra("game", "combat",
                                "name", name, "team", arrTeam), true);
                        invalidate();
                    }));
            button(c, 52, y, 45, 11, "👥 Voir / appliquer", 0xFF312E81, () -> {
                JSONArray presets = v50() == null ? null
                        : v50().optJSONArray("team_presets");
                if (presets == null || presets.length() == 0) {
                    toast("Aucun préréglage : enregistre d'abord ton équipe.");
                    return;
                }
                JSONObject first = presets.optJSONObject(0);
                if (first != null) {
                    command("v50_team_preset_apply",
                            extra("key", first.optString("key")), true);
                    invalidate();
                }
            });
            y += 14;
            JSONArray presets = v50() == null ? null : v50().optJSONArray("team_presets");
            if (presets != null) for (int i = 0; i < Math.min(4, presets.length()); i++) {
                JSONObject pr = presets.optJSONObject(i);
                if (pr == null) continue;
                final String key = pr.optString("key");
                text(c, "👥 " + key + " • puissance " + pr.optLong("power"),
                        3, y + 5, 3.5f, Color.WHITE, false);
                button(c, 70, y, 27, 9, "🗑️ Supprimer", 0xFF37474F, () -> {
                    command("v50_team_preset_delete", extra("key", key), true);
                    invalidate();
                });
                y += 11;
            }
            return y + 6;
        }
        private float settingRow50(Canvas c, float y, String label, String key,
                                   String[] values, String[] labels) {
            String cur = setting50(key, values[0]);
            String curLabel = cur;
            for (int i = 0; i < values.length; i++)
                if (values[i].equals(cur)) curLabel = labels[i];
            button(c, 3, y, 94, 10, label + " : " + curLabel, 0xFF312E81,
                    () -> { cycleSetting50(key, values); invalidate(); });
            return y + 12.5f;
        }
        private float drawSettings50(Canvas c, float y) {
            text(c, "🎛️ Graphisme — préréglages en un toucher", 3, y + 5, 4.4f,
                    Color.WHITE, true);
            y += 9;
            String preset = v50() == null ? "personnalise" : v50().optString("preset");
            String[][] presets = {{"beau", "✨ Beau"}, {"fluide", "💨 Fluide"},
                    {"calme", "🌙 Calme"}, {"personnalise", "🎨 Perso"}};
            for (int i = 0; i < 4; i++) {
                final String pr = presets[i][0];
                button(c, 3 + i * 24, y, 22.5f, 10, presets[i][1],
                        preset.equals(pr) ? 0xFFAD1457 : 0xFF312E81, () -> {
                            commandRaw("v50_preset", extra("preset", pr));
                            // Miroir prefs immédiat depuis l'état moteur.
                            JSONObject set = v50() == null ? null
                                    : v50().optJSONObject("settings");
                            if (set != null && prefs != null) {
                                android.content.SharedPreferences.Editor ed = prefs.edit();
                                java.util.Iterator<String> it = set.keys();
                                while (it.hasNext()) {
                                    String k = it.next();
                                    ed.putString("set50_" + k, set.optString(k));
                                }
                                ed.apply();
                            }
                            applyFacet50(); invalidate();
                        });
            }
            y += 14;
            button(c, 3, y, 94, 10, petModeIA49()
                            ? "🐉 Pets : IA facettes + poses — toucher pour 3D procédural"
                            : "🐉 Pets : 3D procédural 48 — toucher pour IA facettes",
                    0xFF6D28D9, () -> {
                        boolean next = !petModeIA49();
                        prefs.edit().putBoolean("pet_mode49_ia", next).apply();
                        command("v49_pet_mode", extra("mode", next ? "ia" : "procedural"), true);
                        if (world3DView instanceof World3DView)
                            ((World3DView) world3DView).setPetMode49(next);
                        invalidate();
                    });
            y += 12.5f;
            y = settingRow50(c, y, "🏰 Bâtiments", "building_mode",
                    new String[]{"ia", "procedural"},
                    new String[]{"IA toutes les facettes", "3D procédural 47"});
            y = settingRow50(c, y, "🌳 Densité du décor", "decor_density",
                    new String[]{"0", "1", "2"},
                    new String[]{"Aucun", "Moitié", "Plein"});
            y = settingRow50(c, y, "✨ Effets / particules", "effects",
                    new String[]{"0", "1", "2"},
                    new String[]{"Coupés", "Doux", "Plein"});
            y = settingRow50(c, y, "🌑 Ombres", "shadows",
                    new String[]{"0", "1"}, new String[]{"Non", "Oui"});
            y = settingRow50(c, y, "🎨 Qualité", "quality",
                    new String[]{"auto", "beau", "fluide"},
                    new String[]{"Auto (FPS)", "Beau", "Fluide"});
            y = settingRow50(c, y, "🖼️ Thème d'interface", "ui_theme",
                    new String[]{"nuit", "jour", "foret", "violet", "ocean"},
                    new String[]{"Nuit", "Jour", "Forêt", "Violet", "Océan"});
            y = settingRow50(c, y, "🔘 Taille des boutons", "button_size",
                    new String[]{"0", "1", "2"},
                    new String[]{"Petits", "Normaux", "Grands"});
            y = settingRow50(c, y, "🌗 Ambiance", "ambience",
                    new String[]{"auto", "jour", "nuit", "meteo"},
                    new String[]{"Auto (heure)", "Jour", "Nuit", "Météo"});
            y = settingRow50(c, y, "🎥 Vitesse caméra", "cam_speed",
                    new String[]{"0", "1", "2"},
                    new String[]{"Lente", "Normale", "Rapide"});
            y = settingRow50(c, y, "🔍 Zoom par défaut", "cam_zoom",
                    new String[]{"0", "1", "2"},
                    new String[]{"Près", "Normal", "Loin"});
            text(c, "🎮 Gameplay", 3, y + 5, 4.4f, Color.WHITE, true);
            y += 9;
            y = settingRow50(c, y, "⭐ Difficulté par défaut", "difficulty_default",
                    new String[]{"1", "2", "3"},
                    new String[]{"Facile", "Normal", "Héroïque"});
            y = settingRow50(c, y, "⏩ Vitesse de combat", "combat_speed",
                    new String[]{"1", "2"}, new String[]{"x1", "x2"});
            y = settingRow50(c, y, "🤖 Compétences auto", "auto_skill",
                    new String[]{"0", "1"}, new String[]{"Manuelles", "Automatiques"});
            y = settingRow50(c, y, "🪙 Clignotement récolte pleine", "harvest_blink",
                    new String[]{"0", "1", "2"},
                    new String[]{"Calme", "Normal", "Fort"});
            y = settingRow50(c, y, "🔔 Rappels", "reminders",
                    new String[]{"0", "1"}, new String[]{"Non", "Oui"});
            y = settingRow50(c, y, "🎵 Musique", "music",
                    new String[]{"0", "1"}, new String[]{"Coupée", "Oui"});
            y = settingRow50(c, y, "🔊 Effets sonores", "sfx",
                    new String[]{"0", "1"}, new String[]{"Coupés", "Oui"});
            y = settingRow50(c, y, "🛡️ Confirmation avant dépenses", "confirm_spend",
                    new String[]{"0", "1"}, new String[]{"Non", "Oui"});
            text(c, "Chaque réglage est enregistré dans ta sauvegarde (v50).",
                    3, y + 5, 3.3f, 0xFF81C784, false);
            return y + 11;
        }
        private float drawExpeditions48(Canvas c, float y) {
            anchor46("Expéditions", y);
            text(c, "🧭 Expéditions — envoie tes pets, récolte au retour", 3, y + 5,
                    5.0f, Color.WHITE, true);
            text(c, "Tes vrais pets d'inventaire partent chercher or et nourriture pendant que tu joues ailleurs.",
                    3, y + 11, 3.4f, 0xFFD8B4FE, false);
            y += 16;
            JSONObject ex = expedition48();
            boolean active = ex.optBoolean("active");
            long endsAt = ex.optLong("ends_at");
            long remain = endsAt - System.currentTimeMillis() / 1000L;
            boolean ready = ex.optBoolean("ready") || (active && remain <= 0);
            if (active) {
                card(c, 3, y, 94, 30, ready ? 0xE61B4D3E : 0xFF1E1B4B);
                text(c, ready ? "🎉 Expédition terminée : tes pets sont rentrés !"
                                : "🧭 Expédition en cours…",
                        6, y + 7, 4.2f, Color.WHITE, true);
                JSONArray petIds = ex.optJSONArray("pet_ids");
                StringBuilder names = new StringBuilder();
                if (petIds != null) for (int i = 0; i < petIds.length(); i++) {
                    JSONObject d = dragonById(petIds.optInt(i));
                    if (d != null) names.append(i > 0 ? ", " : "").append(d.optString("name"));
                }
                text(c, names.length() == 0 ? "Tes pets sont en route"
                                : "En route : " + trunc(names.toString(), 52),
                        6, y + 13.5f, 3.5f, 0xFFD8B4FE, false);
                if (ex.optLong("reward_gold") > 0 || ex.optLong("reward_food") > 0)
                    text(c, "Récompense annoncée : +" + ex.optLong("reward_gold") + " 🪙  +"
                                    + ex.optLong("reward_food") + " 🍖",
                            6, y + 19.5f, 3.5f, 0xFFFFE58A, true);
                if (!ready) text(c, "Retour dans " + formatDuration48(remain),
                        6, y + 25.5f, 3.8f, 0xFF67E8F9, true);
                if (ready) {
                    float pulse = pulse48();
                    button(c, 52, y + 16, 42, 11, "🪙 Récolter l'expédition",
                            pulse > 0.72f ? 0xFFEF6C00 : 0xFF2E7D32,
                            () -> collectExpedition48());
                }
                return y + 36;
            }
            int expSize48 = team48Size("expedition");
            java.util.List<Integer> team = team48Ids("expedition");
            java.util.List<JSONObject> pets = teamPets48("expedition", expSize48);
            text(c, "🐉 Ton équipe d'expédition (" + team.size() + "/" + expSize48 + " choisis)", 3, y + 5,
                    4.0f, Color.WHITE, true); y += 9;
            float slotW48 = 94f / expSize48 - 2f;
            for (int i = 0; i < expSize48; i++) {
                float x = 3 + i * (slotW48 + 2f);
                card(c, x, y, slotW48, 30, 0xFF1E1B4B);
                if (i < pets.size()) {
                    JSONObject d = pets.get(i);
                    drawPetThumb48(c, d, x + slotW48 / 2 - 8, y + 1, 16, 17);
                    textCenterFit(c, d.optString("name"), x + slotW48 / 2, y + 22, 3.4f, Color.WHITE, true, slotW48 - 2);
                    textCenter(c, "Niv." + d.optInt("level", 1) + " • stade " + d.optInt("stage"),
                            x + slotW48 / 2, y + 26.5f, 3.0f, 0xFFD8B4FE, false);
                } else {
                    textCenter(c, "🥚", x + slotW48 / 2, y + 13, 8f, Color.WHITE, false);
                    textCenter(c, "Emplacement libre", x + slotW48 / 2, y + 23, 3.2f, 0xFFFFE58A, true);
                }
            }
            y += 33;
            if (ownedCount48() < expSize48)
                text(c, "Tu as " + ownedCount48() + " pet(s) : l'expédition part avec ceux que tu as, "
                                + "ouvre des œufs à la Boutique pour compléter l'équipe.",
                        3, y + 5, 3.4f, 0xFFFFE58A, false);
            else if (team.isEmpty())
                text(c, "Aucune équipe choisie : tes pets les plus forts partent, ou choisis les tiens.",
                        3, y + 5, 3.4f, 0xFFD8B4FE, false);
            y += 9;
            button(c, 3, y, 45, 10, "🐉 Choisir mes pets", 0xFF0891B2,
                    () -> openTeamPick48("expedition", SCR_EXPED48));
            int[] hours = {1, 4, 8};
            for (int i = 0; i < 3; i++) {
                final int h = hours[i];
                button(c, 51 + i * 15.5f, y, 14.5f, 10, h + " h",
                        expeditionHours48 == h ? 0xFFAD1457 : 0xFF312E81,
                        () -> { expeditionHours48 = h; invalidate(); });
            }
            y += 13;
            boolean canSend = !pets.isEmpty();
            button(c, 3, y, 94, 12,
                    canSend ? "🧭 Envoyer " + pets.size() + " pet(s) pour " + expeditionHours48 + " h"
                            : "🥚 Aucun pet possédé : ouvre un œuf à la Boutique",
                    canSend ? 0xFFEF6C00 : 0xFF37474F,
                    () -> { if (canSend) startExpedition48(pets); else openBoutique48(0); });
            return y + 17;
        }
        private String formatDuration48(long sec) {
            if (sec <= 0) return "maintenant";
            long h = sec / 3600, m = (sec % 3600) / 60, ss = sec % 60;
            if (h > 0) return h + " h " + m + " min";
            if (m > 0) return m + " min " + ss + " s";
            return ss + " s";
        }
        private void startExpedition48(java.util.List<JSONObject> pets) {
            java.util.List<Integer> ids = new java.util.ArrayList<>();
            for (JSONObject d : pets) ids.add(d.optInt("id"));
            if (hasV48()) {
                command48("v48_expedition_start",
                        extra("pet_ids", idsJson48(ids), "hours", expeditionHours48));
            } else {
                StringBuilder csv = new StringBuilder();
                for (int id : ids) csv.append(csv.length() > 0 ? "," : "").append(id);
                prefs.edit()
                        .putLong("exp48_ends", System.currentTimeMillis() / 1000L
                                + expeditionHours48 * 3600L)
                        .putString("exp48_pets", csv.toString()).apply();
                toast("🧭 Expédition envoyée pour " + expeditionHours48
                        + " h (minuteur local, récompense au retour)");
            }
            invalidate();
        }
        private void collectExpedition48() {
            boolean ok = command48("v48_expedition_collect", null);
            if (ok) {
                prefs.edit().remove("exp48_ends").remove("exp48_pets").apply();
            } else if (!hasV48()) {
                toast("Tes pets sont rentrés ; la récompense sera réclamée dès que le moteur 48 répond.");
            }
            invalidate();
        }
        /** Vignette exacte d'un pet possédé (sprite bébé ou adulte selon stade). */
        private void drawPetThumb48(Canvas c, JSONObject d, float x, float y, float w, float h) {
            int art = petArt48(d);
            android.graphics.Bitmap sprite = spriteForPet48(d, art);
            if (sprite != null) drawContain43(c, sprite, x + w / 2, y + h / 2, w, h);
            else drawRaidAsset25(c, "pets_hd", art, x, y, w, h);
        }
        // ===== 48 BOUTIQUE UNIQUE : une seule porte, 7 onglets =====
        // Œufs / Nourriture / Objets / Bâtiments / Décor / Cosmétiques / Échange.
        // Réutilise en interne egg_shop, catalogue shop, shop16, guilde, cartes
        // et trade — présentés comme onglets, plus aucune boutique séparée.
        private String shop48TabLabel(int i) {
            // Même ordre que v48.shop48.tabs moteur ; libellés emoji côté UI.
            return SHOP48_TABS[i];
        }
        private float drawShop(Canvas c, float y) {
            anchor46("Boutique", y);
            text(c, "🛍️ Boutique — une seule boutique, tout est ici", 3, y + 5, 5.2f,
                    Color.WHITE, true);
            text(c, "Or et gemmes du jeu seulement — aucun achat réel • échange et guilde simulés hors ligne",
                    3, y + 10.5f, 3.3f, 0xFFD8B4FE, false);
            y += 14;
            float tw = (94f - 6 * 1.2f) / 7f;
            // 50 icônes IA des onglets (œuf, nourriture, potion, maison,
            // feuille, étoile, clé) au-dessus de chaque onglet.
            int[] tabIcons50 = {6, 2, 3, 14, 12, 10, 7};
            for (int i = 0; i < SHOP48_TABS.length; i++)
                drawIcon50(c, tabIcons50[i], 3 + i * (tw + 1.2f) + tw / 2, y + 3.2f, 6.4f);
            y += 7;
            for (int i = 0; i < SHOP48_TABS.length; i++) {
                final int tab = i;
                button(c, 3 + i * (tw + 1.2f), y, tw, 9, shop48TabLabel(i),
                        shopTab48 == i ? 0xFFAD1457 : 0xFF312E81,
                        () -> { shopTab48 = tab; scroll = 0; invalidate(); });
            }
            y += 12;
            switch (shopTab48) {
                case 0: { // Œufs (+ œufs du catalogue Dragons)
                    y = drawEggShop(c, y);
                    text(c, "🥚 Œufs du catalogue", 3, y + 5, 4.2f, Color.WHITE, true);
                    return drawShopCatalog48(c, y + 8, new String[]{"Dragons"});
                }
                case 1: { // Nourriture : packs + réserves du royaume
                    card(c, 3, y, 94, 16, 0xE61B4D3E);
                    text(c, "🍖 Nourriture du royaume : " + state.optLong("food")
                                    + " • orbes 🔮 " + state.optLong("orbs"),
                            6, y + 6.5f, 3.8f, Color.WHITE, true);
                    text(c, "Les packs ci-dessous donnent nourriture, orbes et fragments (monnaie du jeu).",
                            6, y + 11.5f, 3.1f, 0xFFD8B4FE, false);
                    button(c, 66, y + 3, 28, 9, "🌾 Récolter les fermes", 0xFF2E7D32,
                            () -> command("collect", null, true));
                    return drawShopCatalog48(c, y + 19, new String[]{"Packs"});
                }
                case 2: return drawShopObjects48(c, y); // Objets
                case 3: return drawShopCatalog48(c, y,
                        new String[]{"Bâtiments", "Habitats", "Abris pets", "Agrandir"});
                case 4: return drawShopCatalog48(c, y, new String[]{"Décor"});
                case 5: { // Cosmétiques : personnalisation royaume + style pet
                    text(c, "✨ Cosmétiques — thème, sol, bannière et style de ton pet",
                            3, y + 5, 4.2f, Color.WHITE, true); y += 9;
                    button(c, 3, y, 30, 10, "🎨 Thème du royaume", 0xFF6A1B9A,
                            () -> command("kingdom16_personalize", extra("what", "theme"), true));
                    button(c, 35, y, 30, 10, "🌱 Sol du royaume", 0xFF6D28D9,
                            () -> command("kingdom16_personalize", extra("what", "ground"), true));
                    button(c, 67, y, 30, 10, "🚩 Bannière", 0xFFAD1457,
                            () -> { command("kingdom16_personalize", extra("what", "banner"), true);
                                    syncWorld3D(true); });
                    y += 13;
                    button(c, 3, y, 45, 10, "🐉 Style de mon pet", 0xFF0891B2,
                            () -> openDimensions43(4));
                    button(c, 51, y, 46, 10, "🎨 Personnaliser un pet", 0xFF3949AB,
                            () -> goScreen(SCR_CUSTOMIZE, "Personnaliser",
                                    "Aura, pose, matériaux…", "🎨"));
                    y += 13;
                    text(c, "Fontaines, arbres et statues : onglet 🌳 Décor de cette même boutique.",
                            3, y + 5, 3.2f, 0xFFD8B4FE, false);
                    return y + 11;
                }
                default: { // Échange (simulé hors ligne, dit comme tel)
                    text(c, "🔁 Échange simulé hors ligne — dresseurs simulés, aucun vrai joueur",
                            3, y + 5, 3.6f, 0xFFFFE58A, true);
                    return drawTrade(c, y + 8);
                }
            }
        }
        /** Catalogue shop existant filtré par catégories de l'onglet courant. */
        private float drawShopCatalog48(Canvas c, float y, String[] cats) {
            button(c, 3, y, 45, 9, shopElementFilter < 0 ? "Élément : Tous" : "Élément : " + elementName(shopElementFilter),
                    0xFF0891B2, () -> { shopElementFilter = shopElementFilter >= 9 ? -1 : shopElementFilter + 1; scroll = 0; invalidate(); });
            button(c, 52, y, 45, 9, shopOffersOnly ? "🏷️ Offres seulement" : "Tout afficher",
                    0xFF5E35B1, () -> { shopOffersOnly = !shopOffersOnly; scroll = 0; invalidate(); });
            y += 12;
            java.util.Set<String> wanted = new HashSet<>(java.util.Arrays.asList(cats));
            JSONArray shop = arr("shop");
            int shown = 0;
            for (int i = 0; i < shop.length(); i++) {
                JSONObject item = shop.optJSONObject(i);
                if (item == null || !wanted.contains(item.optString("category"))) continue;
                if (shopElementFilter >= 0 && item.optInt("element", -1) != shopElementFilter) continue;
                if (shopOffersOnly && item.optInt("price") > 900 && item.optInt("gems") == 0) continue;
                float x = (shown % 2 == 0) ? 3 : 51;
                if (shown % 2 == 0 && shown > 0) y += 37;
                boolean locked = item.optBoolean("locked");
                card(c, x, y, 46, 35, locked ? 0xFF37474F : 0xFF1E1B4B);
                String cat = item.optString("category");
                if ("Packs".equals(cat)) drawAnime41Cover(c, "packs", x + 3, y + 1.5f, 40, 17);
                else if ("Agrandir".equals(cat)) drawAnime41Cover(c, "village", x + 3, y + 1.5f, 40, 17);
                else drawRaidAsset25(c, "Dragons".equals(cat) ? "pets_hd" : "buildings",
                        Math.floorMod(item.optString("id").hashCode(), 12), x + 13, y + 1, 20, 17.5f);
                if (locked) textCenter(c, "🔒 Niveau " + item.optInt("required_level") + " requis", x + 23, y + 21, 3.5f, 0xFFFFAB91, true);
                textCenterFit(c, item.optString("name"), x + 23, y + 25, 3.9f, Color.WHITE, true, 43);
                textCenterFit(c, item.optString("desc"), x + 23, y + 29, 2.9f, 0xFFD8B4FE, false, 43);
                String price = item.optInt("gems") > 0 ? item.optInt("gems") + " 💎"
                        : item.optInt("price") + " 🪙";
                final String cat2 = cat;
                final String id = item.optString("id");
                button(c, x + 6, y + 30.5f, 34, 6.5f, locked ? "🔒 " + price : "Acheter " + price,
                        locked ? 0xFF312E81 : 0xFF7C3AED,
                        () -> command("shop_buy", extra("category", cat2, "id", id), true));
                shown++;
            }
            if (shown > 0) y += 37;
            if (shown == 0) {
                textCenter(c, "Rien ici avec ce filtre : change d'élément ou affiche tout.", 50, y + 7, 3.8f, 0xFFFFE58A, false);
                y += 13;
            }
            return y + 4;
        }
        /** Onglet Objets : ancien magasin royaume (shop16), objets de guilde
         *  (simulés) et cartes — tous dans la boutique unique. */
        private float drawShopObjects48(Canvas c, float y) {
            anchor46("Objets du royaume", y);
            text(c, "🎒 Objets du royaume — pets, bâtiments, décorations, cartes à poser",
                    3, y + 5, 4.0f, Color.WHITE, true); y += 9;
            JSONObject k = state.optJSONObject("kingdom16");
            JSONArray shop16 = k == null ? null : k.optJSONArray("shop");
            if (shop16 != null) for (int i = 0; i < shop16.length(); i++) {
                JSONObject it = shop16.optJSONObject(i); if (it == null) continue;
                float x = (i % 3) * 32 + 3;
                if (i % 3 == 0 && i > 0) y += 24;
                card(c, x, y, 30, 22, 0xE64A148C);
                drawRaidAsset25(c, i % 3 == 0 ? "pets_hd" : "buildings",
                        Math.floorMod(i * 3 + 2, i % 3 == 0 ? 32 : 12), x + 9, y + 0.5f, 12, 10);
                textCenterFit(c, it.optString("name"), x + 15, y + 12.5f, 3.2f, Color.WHITE, true, 28);
                final String iid = it.optString("id");
                button(c, x + 3, y + 15, 24, 6, "Acheter " + it.optLong("price_gold") + "🪙", 0xFFEF6C00,
                        () -> command("shop16_buy", extra("id", iid), true));
                if (i == shop16.length() - 1) y += 24;
            }
            y += 4;
            anchor46("Objets de guilde", y);
            text(c, "🛡️ Objets de guilde (guilde simulée hors ligne)", 3, y + 5, 4.0f, Color.WHITE, true);
            button(c, 62, y - 1, 35, 8, "🎁 Coffre guilde 300🪙", 0xFF2E7D32,
                    () -> command("guild16_shop", null, true));
            y += 9;
            JSONObject guild = state.optJSONObject("guild");
            JSONArray gshop = guild == null ? null : guild.optJSONArray("shop");
            if (gshop != null) for (int i = 0; i < gshop.length(); i++) {
                JSONObject item = gshop.optJSONObject(i); if (item == null) continue;
                float x = 3 + (i % 2) * 48;
                if (i % 2 == 0 && i > 0) y += 18;
                card(c, x, y, 46, 16, 0xFF17082E);
                text(c, trunc(item.optString("name"), 24), x + 3, y + 6, 3.6f, Color.WHITE, true);
                text(c, trunc(item.optString("desc"), 26), x + 3, y + 11, 3.1f, 0xFFD8B4FE, false);
                final String iid = item.optString("id");
                button(c, x + 31, y + 4, 13, 8, item.optInt("cost") + "🪙", 0xFFEF6C00,
                        () -> command("guild_shop_buy", extra("id", iid), true));
                if (i == gshop.length() - 1) y += 18;
            }
            y += 4;
            anchor46("Cartes", y);
            text(c, "🃏 Cartes — rotation quotidienne, raretés et coffres", 3, y + 5, 4.0f, Color.WHITE, true);
            y += 9;
            JSONObject ex = state.optJSONObject("extras15");
            JSONArray cshop = ex == null ? null : ex.optJSONArray("card_shop");
            if (cshop != null) for (int i = 0; i < cshop.length(); i++) {
                JSONObject it = cshop.optJSONObject(i); if (it == null) continue;
                float x = 3 + (i % 3) * 31.5f;
                if (i % 3 == 0 && i > 0) y += 20;
                card(c, x, y, 30, 18, 0xFF263238);
                textCenter(c, trunc(it.optString("name"), 20), x + 15, y + 6, 3.3f, Color.WHITE, true);
                textCenter(c, it.optString("rarity") + " x" + it.optInt("quantity"), x + 15, y + 10.5f, 3.0f, 0xFFFFE58A, false);
                final String cid = it.optString("id");
                button(c, x + 3, y + 12, 24, 5.5f, "Acheter " + it.optInt("price_gold") + "🪙", 0xFF7C3AED,
                        () -> command("card_shop_buy15", extra("id", cid), true));
                if (i == cshop.length() - 1) y += 20;
            }
            return y + 6;
        }
        private float drawCustomize(Canvas c, float y) {
            JSONObject d = dragonById(selectedDragon);
            if (d == null) {
                textCenter(c, "Choisis d'abord un dragon dans l'onglet Dragons.", 50, y + 10, 4.2f, Color.WHITE, true);
                button(c, 25, y + 16, 50, 10, "🐉 Mes dragons", 0xFF6D28D9,
                        () -> { screen = SCR_DRAGONS; scroll = scrollFor(screen); invalidate(); });
                return y + 30;
            }
            text(c, "🎨 Personnaliser " + d.optString("name"), 3, y + 5, 5.2f, Color.WHITE, true);
            text(c, speciesOf(d.optString("species")).optString("name") + " • " + elementName(d.optInt("element"))
                    + " • Niv." + d.optInt("level"), 3, y + 10.5f, 3.6f, 0xFFD8B4FE, false);
            y += 13;
            // Piédestal + dragon animé
            card(c, 14, y, 72, 52, 0xFF0A0618);
            paint.setColor(0xFF22D3EE); paint.setAlpha(70);
            c.drawCircle(50 * u(), (y + 25) * u(), 23 * u(), paint);
            paint.setAlpha(255);
            paint.setColor(0x33FFFFFF);
            c.drawOval(new RectF(30 * u(), (y + 42) * u(), 70 * u(), (y + 50) * u()), paint);
            paint.setColor(0xFFA78BFA);
            c.drawOval(new RectF(33 * u(), (y + 40.5f) * u(), 67 * u(), (y + 47) * u()), paint);
            drawDragonEx(c, 50, y + 27, 24, speciesOf(d.optString("species")), d.optInt("stage"), false, d);
            y += 55;
            // Animations
            String[] poses = {"🧍 Repos", "🚶 Marche", "🏃 Course", "🔥 Souffle", "✨ Pose", "😴 Sommeil", "😊 Heureux"};
            for (int i = 0; i < poses.length; i++) {
                float x = 3 + (i % 4) * 24;
                if (i % 4 == 0 && i > 0) y += 11;
                final int pose = i;
                button(c, x, y, 22, 9, poses[i], d.optInt("anim_pose") == i ? 0xFFAD1457 : 0xFF37474F,
                        () -> command("customize_set", extra("dragon_id", d.optInt("id"), "field", "anim_pose", "value", pose), false));
                if (i == poses.length - 1) y += 11;
            }
            y += 3;
            // Couleurs par zone
            String[] zones = {"Primaire (corps)", "Secondaire (ventre/ailes)", "Tertiaire (cornes/crête)"};
            String[] fields = {"custom1", "custom2", "custom3"};
            int[] current = {d.optInt("custom1"), d.optInt("custom2"), d.optInt("custom3")};
            for (int z = 0; z < 3; z++) {
                text(c, zones[z], 3, y + 4.5f, 4.1f, Color.WHITE, true);
                y += 7;
                for (int i = -1; i < 12; i++) {
                    float x = 3 + (i + 1) * 7.25f;
                    int col = i < 0 ? 0xFF312E81 : paletteColor(i, 0xFF888888);
                    paint.setColor(col);
                    c.drawCircle((x + 3) * u(), (y + 3.4f) * u(), 3.1f * u(), paint);
                    if (current[z] == i) {
                        paint.setStyle(Paint.Style.STROKE);
                        paint.setStrokeWidth(Math.max(2f, 0.55f * u()));
                        paint.setColor(0xFFFFE58A);
                        c.drawCircle((x + 3) * u(), (y + 3.4f) * u(), 3.6f * u(), paint);
                        paint.setStyle(Paint.Style.FILL);
                    }
                    if (i < 0) textCenter(c, "∅", x + 3, y + 4.8f, 3.4f, Color.WHITE, true);
                    final int value = i;
                    final String field = fields[z];
                    touch(x, y, 7, 7, () -> command("customize_set",
                            extra("dragon_id", d.optInt("id"), "field", field, "value", value), false));
                }
                y += 9;
            }
            // Matériaux par zone + aura
            JSONArray matNames = d.optJSONArray("material_names");
            String[] matFields = {"material1", "material2", "material3"};
            int[] matCurrent = {d.optInt("material1"), d.optInt("material2"), d.optInt("material3")};
            for (int z = 0; z < 3; z++) {
                final String field = matFields[z];
                final int next = (Math.max(0, matCurrent[z]) + 1) % 12;
                button(c, 3, y, 94, 9,
                        "Matériau " + zones[z] + " : " + (matNames == null ? "Naturel" : matNames.optString(z, "Naturel")) + " → changer",
                        0xFF5E35B1,
                        () -> command("customize_set", extra("dragon_id", d.optInt("id"), "field", field, "value", next), false));
                y += 11;
            }
            button(c, 3, y, 45, 10, "🌈 Aura : " + d.optInt("aura") + " →", 0xFFAD1457,
                    () -> command("customize_set", extra("dragon_id", d.optInt("id"), "field", "aura",
                            "value", (d.optInt("aura") + 1) % 12), false));
            button(c, 52, y, 45, 10, d.optBoolean("fav") ? "⭐ Favori" : "☆ Favori", 0xFFEF6C00,
                    () -> command("favorite", extra("dragon_id", d.optInt("id")), false));
            y += 13;
            button(c, 3, y, 45, 10, "📸 Photo PNG", 0xFF0891B2, () -> saveDragonPhoto(d));
            button(c, 52, y, 45, 10, "↩️ Fiche du dragon", 0xFF6D28D9,
                    () -> { screen = SCR_DRAGONS; scroll = scrollFor(screen); invalidate(); });
            return y + 14;
        }

        private List<JSONObject> filteredDragons() {
            List<JSONObject> list = new ArrayList<>();
            JSONArray dragons = arr("dragons");
            String q = searchQuery.toLowerCase(Locale.FRANCE);
            for (int i = 0; i < dragons.length(); i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d == null) continue;
                if (favOnly && !d.optBoolean("fav")) continue;
                if (!q.isEmpty() && !d.optString("name").toLowerCase(Locale.FRANCE).contains(q)
                        && !speciesOf(d.optString("species")).optString("name")
                                .toLowerCase(Locale.FRANCE).contains(q)) continue;
                list.add(d);
            }
            Collections.sort(list, (a, b) -> {
                switch (sortMode) {
                    case 1: return Integer.compare(b.optInt("level"), a.optInt("level"));
                    case 2: return Integer.compare(b.optInt("rarity"), a.optInt("rarity"));
                    case 3: return a.optString("name").compareToIgnoreCase(b.optString("name"));
                    default: return Integer.compare(b.optInt("power"), a.optInt("power"));
                }
            });
            return list;
        }

        private float drawDragons(Canvas c, float y) {
            button(c, 3, y, 45, 9, "🥚 Élevage / Nurserie", 0xFFAD1457,
                    () -> { screen = SCR_BREED; scroll = scrollFor(screen); invalidate(); });
            button(c, 52, y, 45, 9, "📖 Index des 2000 espèces", 0xFF3949AB,
                    () -> goScreen(SCR_INDEX, "Index des espèces", "2 000 espèces, 1 000 archétypes…", "📖"));
            y += 12;
            String[] sorts = {"Puissance", "Niveau", "Rareté", "Nom"};
            button(c, 3, y, 30, 9, "🔍 " + (searchQuery.isEmpty() ? "Chercher" : searchQuery), 0xFF0891B2,
                    () -> textDialog("Chercher un dragon", searchQuery, v -> { searchQuery = v; scroll = 0; invalidate(); }));
            button(c, 35, y, 30, 9, "Tri : " + sorts[sortMode], 0xFF5E35B1,
                    () -> { sortMode = (sortMode + 1) % 4; scroll = 0; invalidate(); });
            button(c, 67, y, 30, 9, favOnly ? "⭐ Favoris" : "☆ Tous", 0xFFAD1457,
                    () -> { favOnly = !favOnly; scroll = 0; invalidate(); });
            y += 12;
            List<JSONObject> list = filteredDragons();
            text(c, list.size() + " dragon(s) — touche une carte", 3, y + 4, 4, 0xFF67E8F9, false);
            y += 7;
            for (int i = 0; i < list.size(); i++) {
                JSONObject d = list.get(i);
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 30;
                boolean selected = d.optInt("id") == selectedDragon;
                card(c, x, y, 46, 28, selected ? 0xFF6D28D9 : 0xFF1E1B4B);
                JSONObject sp = speciesOf(d.optString("species"));
                drawDragonEx(c, x + 23, y + 13, 10, sp, d.optInt("stage"), false, d);
                textCenter(c, (d.optBoolean("fav") ? "⭐ " : "") + d.optString("name"),
                        x + 23, y + 24.5f, 4, Color.WHITE, true);
                textCenter(c, elementName(d.optInt("element")) + " • Niv." + d.optInt("level")
                                + " • " + sp.optString("rarity_name"),
                        x + 23, y + 28 - 0.5f, 3.1f, 0xFFD8B4FE, false);
                textCenter(c, trunc("👑 " + d.optString("main_title"), 24), x + 23, y + 8.5f, 3.1f, 0xFFFFD166, true);
                String badge = (d.optBoolean("shiny") ? "✨SHINY " : "")
                        + (d.optInt("form") > 0 ? formLabel(d.optInt("form")) + " " : "")
                        + (d.optBoolean("companion") ? "🧭" : "");
                if (!badge.isEmpty())
                    textCenter(c, badge, x + 23, y + 5, 3.2f, 0xFFFFE58A, true);
                final int id = d.optInt("id");
                touch(x, y, 46, 28, () -> { selectedDragon = id; invalidate(); });
                if (i == list.size() - 1) y += 30;
            }
            if (list.isEmpty()) { textCenter(c, "Aucun dragon trouvé", 50, y + 8, 4.5f, Color.WHITE, false); y += 14; }
            y += 3;
            JSONObject d = dragonById(selectedDragon);
            if (d != null) {
                JSONObject sp = speciesOf(d.optString("species"));
                card(c, 3, y, 94, 90, 0xFF17082E);
                drawDragonEx(c, 20, y + 17, 13, sp, d.optInt("stage"), false, d);
                text(c, d.optString("name"), 36, y + 8, 5.4f, Color.WHITE, true);
                text(c, sp.optString("name") + " • " + elementName(d.optInt("element"))
                        + (sp.optInt("element2") >= 0 ? " + " + elementName(sp.optInt("element2")) : "")
                        + " • " + sp.optString("rarity_name"), 36, y + 14, 3.7f, 0xFFD8B4FE, false);
                text(c, "Palier " + (growthStage10(d) + 1) + "/10 " + STAGE10_NAMES[growthStage10(d)]
                        + " • Niveau " + d.optInt("level")
                        + " • Puissance " + d.optInt("power"), 36, y + 19.5f, 3.9f, Color.WHITE, false);
                text(c, "PV " + sp.optInt("hp") + "  ATQ " + sp.optInt("atk")
                        + "  DÉF " + sp.optInt("def") + "  VIT " + sp.optInt("spd"),
                        36, y + 25, 3.7f, 0xFFFFE58A, false);
                text(c, d.optInt("habitat") >= 0
                        ? "Habitat : " + elementName(d.optInt("habitat")) : "Dans la réserve",
                        36, y + 30.5f, 3.7f, 0xFF67E8F9, false);
                JSONArray compat = d.optJSONArray("habitat_compatible");
                String compatText = compat == null ? elementName(d.optInt("element"))
                        : elementName(compat.optInt(0)) + (compat.length() > 1 ? " + " + elementName(compat.optInt(1)) : "");
                text(c, "🪙 Revenus " + d.optInt("income_per_min") + "/min (" + d.optInt("income_per_hour") + "/h)"
                                + "  •  Habitats : " + compatText,
                        6, y + 37, 3.6f, 0xFFFFE58A, true);
                text(c, "💞 Reproduction : " + d.optString("breeding_label") + " (" + d.optInt("breeding_odds") + "%)"
                                + "  •  🥚 Incubation " + fmtTime(d.optLong("incubation_sec")),
                        6, y + 42.5f, 3.5f, 0xFFD8B4FE, false);
                JSONArray traits = d.optJSONArray("traits");
                text(c, "🧬 Traits : " + (traits == null ? "" : traits.optString(0) + " • " + traits.optString(1) + " • " + traits.optString(2)),
                        6, y + 48, 3.5f, 0xFF67E8F9, false);
                int stars = d.optInt("stars");
                text(c, "★".repeat(Math.max(0, Math.min(10, stars))) + (stars == 0 ? "☆" : "")
                                + "  Rang " + Math.max(1, d.optInt("rank", 1))
                                + "  Grade " + Math.max(1, d.optInt("grade", 1))
                                + (d.optBoolean("shiny") ? "  ✨ SHINY" : "")
                                + (d.optInt("form") > 0 ? "  " + formLabel(d.optInt("form")) : ""),
                        6, y + 53.5f, 3.8f, 0xFFFFE58A, true);
                long frags = Math.max(d.optLong("fragments_species"), fragSpecies(sp.optString("id")));
                text(c, (d.optBoolean("companion") ? "🧭 Compagnon d'exploration  •  " : "")
                                + "🧩 Fragments (races secrètes/peu connues, pas l'évolution) : "
                                + frags + "/" + sp.optInt("fragment_cost")
                                + "  (universels : " + fragUniversal() + ")",
                        6, y + 59, 3.6f, 0xFF67E8F9, false);
                titleBadges(c, d, 6, y + 60.5f, 88, 4);
                text(c, trunc(titlesText(d, 8) + " • échange +" + d.optInt("title_trade_bonus") + "% • puissance +" + d.optInt("title_power_bonus") + "%", 64),
                        6, y + 70.5f, 3.3f, 0xFFFFD166, false);
                text(c, "Force " + d.optInt("force") + " • Endurance " + d.optInt("endurance") + " • Rôle " + d.optString("role")
                        + " • Position " + d.optInt("formation") + " • Lien " + d.optInt("bond") + " • Talent " + d.optInt("talent_level"),
                        6, y + 75.5f, 3.4f, 0xFFD8B4FE, false);
                bar(c, 36, y + 33.5f, 56, 3, d.optInt("xp_next") == 0 ? 0
                        : d.optInt("xp") / (float) d.optInt("xp_next"), 0xFF22D3EE);
                final int id = d.optInt("id");
                float by = y + 79;
                button(c, 4, by, 22, 8, "🍖 Nourrir " + d.optInt("feed_cost"), 0xFFEF6C00,
                        () -> command("feed", extra("dragon_id", id), true));
                button(c, 27.5f, by, 22, 8, "🌿 Évoluer", 0xFF8E24AA,
                        () -> { selectedDragon = id; screen = SCR_EVOLUTION; scroll = scrollFor(screen); invalidate(); });
                button(c, 51, by, 22, 8, "✏️ Nom", 0xFF0891B2,
                        () -> textDialog("Nouveau nom", d.optString("name"),
                                v -> command("rename", extra("dragon_id", id, "name", v), true)));
                button(c, 74.5f, by, 22, 8, d.optBoolean("fav") ? "⭐ Favori" : "☆ Favori", 0xFFAD1457,
                        () -> command("favorite", extra("dragon_id", id), true));
                y += 93;
                button(c, 3, y, 22, 9, "🎨 Personnaliser", 0xFFAD1457,
                        () -> { selectedDragon = id; screen = SCR_CUSTOMIZE; scroll = scrollFor(screen); invalidate(); });
                int otherHabitat = compat != null && compat.length() > 1
                        ? (d.optInt("habitat") == compat.optInt(0) ? compat.optInt(1) : compat.optInt(0))
                        : d.optInt("element");
                button(c, 27, y, 22, 9, "↔️ Déplacer", 0xFF0891B2,
                        () -> command("house", extra("dragon_id", id, "element", otherHabitat), true));
                button(c, 51, y, 22, 9, d.optBoolean("wishlist") ? "💖 Souhait ✓" : "🤍 Souhaits", 0xFF8E24AA,
                        () -> command("wishlist_toggle", extra("dragon_id", id), true));
                button(c, 75, y, 22, 9, "💰 Vendre " + d.optInt("sell_value"), 0xFFEF6C00,
                        () -> confirmDialog("Vendre " + d.optString("name") + " ?",
                                "Vente pour " + d.optInt("sell_value") + " or. Favori et compagnon sont protégés. Irréversible.",
                                () -> command("sell_dragon", extra("dragon_id", id, "confirm", true), true)));
                y += 12;
                button(c, 3, y, 18, 9, "🎯 Rôle", 0xFF3949AB, () -> command("set_role", extra("dragon_id", id), true));
                button(c, 22, y, 18, 9, "♟️ Position", 0xFF0891B2, () -> command("set_formation", extra("dragon_id", id), true));
                button(c, 41, y, 18, 9, "💪 Endurance", 0xFFEF6C00, () -> command("train_endurance", extra("dragon_id", id), true));
                button(c, 60, y, 18, 9, "🌟 Talent", 0xFF8E24AA, () -> command("talent_up", extra("dragon_id", id), true));
                button(c, 79, y, 18, 9, "🎒 Équiper", 0xFFAD1457, () -> command("equip_item", extra("dragon_id", id), true));
                y += 12;
                button(c, 3, y, 94, 10, "🌿 Arbre d'évolutions à chances (branches, raretés, pitié)", 0xFF6D28D9,
                        () -> { selectedDragon = id; screen = SCR_EVOLUTION; scroll = scrollFor(screen); invalidate(); });
                y += 13;
                button(c, 3, y, 30, 9, "🏠 Habitat élément", 0xFF7C3AED,
                        () -> command("house", extra("dragon_id", id, "element", d.optInt("element")), true));
                button(c, 35, y, 30, 9, "🧭 Expédition", 0xFF3949AB, () -> {
                    screen = SCR_MORE; scroll = scrollFor(screen); invalidate();
                });
                button(c, 67, y, 30, 9, "🕊️ Libérer", 0xFF312E81,
                        () -> confirmDialog("Libérer " + d.optString("name") + " ?",
                                "Il repartira en liberté contre de l'or. Irréversible.",
                                () -> command("release", extra("dragon_id", id), true)));
                y += 13;
                text(c, "🌟 Évolution du dragon", 3, y + 4, 4.4f, Color.WHITE, true);
                y += 7;
                button(c, 3, y, 18, 9, "★ Fusion", 0xFFEF6C00, () -> {
                    boolean hasDup = false;
                    JSONArray allD = arr("dragons");
                    for (int k = 0; k < allD.length(); k++) {
                        JSONObject o = allD.optJSONObject(k);
                        if (o != null && o.optInt("id") != id
                                && o.optString("species").equals(d.optString("species"))
                                && !o.optBoolean("fav") && !o.optBoolean("companion")
                                && !o.optBoolean("locked") && o.optInt("deck_slot", -1) < 0) hasDup = true;
                    }
                    if (!hasDup) {
                        toastMsg = "Fusion : il faut un doublon — les fragments servent aux races secrètes";
                        toastUntil = System.currentTimeMillis() + 3600; invalidate();
                    } else confirmDialog("Fusion d'étoiles ?",
                            "Fusionner un doublon de la même espèce pour gagner une étoile ? Les fragments ne sont pas utilisés.",
                            () -> command("fusion", extra("dragon_id", id), true));
                });
                button(c, 22, y, 18, 9, "⬆ Rang", 0xFF3949AB,
                        () -> command("rank_up", extra("dragon_id", id), true));
                button(c, 41, y, 18, 9, "⬆ Grade", 0xFF0891B2,
                        () -> command("grade_up", extra("dragon_id", id), true));
                button(c, 60, y, 18, 9, "🎨 Style", 0xFF8E24AA,
                        () -> { selectedDragon = id; screen = SCR_CUSTOMIZE; scroll = scrollFor(screen); invalidate(); });
                button(c, 79, y, 18, 9, d.optBoolean("companion") ? "🧭 Suivi ✓" : "🧭 Suivre", 0xFF7C3AED,
                        () -> command("companion", extra("dragon_id", id), true));
                y += 12;
                text(c, "Éveil de forme (par les branches d'évolution, sans fragments) :", 3, y + 5, 4, 0xFFD8B4FE, true);
                String[] formNames = {"Forme X", "Forme Y", "Forme Z"};
                int[] formColors = {0xFF0288D1, 0xFF8E24AA, 0xFFEF6C00};
                for (int f = 1; f <= 3; f++) {
                    final int form = f;
                    button(c, 32 + (f - 1) * 22, y, 20, 9,
                            (d.optInt("form") == f ? "✓ " : "") + formNames[f - 1], formColors[f - 1],
                            () -> { selectedDragon = id; screen = SCR_EVOLUTION; scroll = scrollFor(screen);
                                    toastMsg = "Forme " + formNames[form - 1] + " : via les branches d'évolution — fragments réservés aux races secrètes";
                                    toastUntil = System.currentTimeMillis() + 4200; invalidate(); });
                }
                y += 13;
            }
            return y;
        }

        // ---------------------------------------------------------- Index
        private List<JSONObject> filteredSpecies() {
            JSONArray cat = arr("catalog");
            JSONObject stats = state.optJSONObject("stats");
            String key = indexSort + "|" + indexQuery + "|" + indexElement + "|" + indexRarity + "|" + indexOwned + "|" + indexPlan + "|" + indexKind + "|" + indexTitle
                    + "|" + cat.length() + "|" + arr("dragons").length()
                    + "|" + (stats == null ? 0 : stats.optInt("species_owned"));
            if (indexCache != null && key.equals(indexCacheKey)) return indexCache;
            Set<String> owned = new HashSet<>();
            JSONArray dragons = arr("dragons");
            for (int i = 0; i < dragons.length(); i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d != null) owned.add(d.optString("species"));
            }
            String q = indexQuery.toLowerCase(Locale.FRANCE);
            List<JSONObject> list = new ArrayList<>();
            for (int i = 0; i < cat.length(); i++) {
                JSONObject sp = cat.optJSONObject(i);
                if (sp == null) continue;
                if (indexElement >= 0 && sp.optInt("element") != indexElement
                        && sp.optInt("element2", -1) != indexElement) continue;
                if (indexRarity >= 0 && sp.optInt("rarity") != indexRarity) continue;
                if (indexPlan >= 0 && bodyPlanOf(sp) != indexPlan) continue;
                if (indexKind >= 0 && sp.optInt("creature_kind", -1) != indexKind) continue;
                boolean isOwned = owned.contains(sp.optString("id"));
                if (indexOwned == 1 && !isOwned) continue;
                if (indexOwned == 2 && isOwned) continue;
                if (!indexTitle.isEmpty()) {
                    boolean hasTitle = false; JSONArray tt = sp.optJSONArray("titles");
                    if (tt != null) for (int ti = 0; ti < tt.length(); ti++) { JSONObject t = tt.optJSONObject(ti);
                        if (t != null && indexTitle.equals(t.optString("label"))) hasTitle = true; }
                    if (!hasTitle) continue;
                }
                if (!q.isEmpty() && !sp.optString("name").toLowerCase(Locale.FRANCE).contains(q)
                        && !sp.optString("id").toLowerCase(Locale.FRANCE).contains(q)
                        && !planNameOf(sp).toLowerCase(Locale.FRANCE).contains(q)
                        && !familyNameOf(sp).toLowerCase(Locale.FRANCE).contains(q)
                        && !sp.optString("archetype_name").toLowerCase(Locale.FRANCE).contains(q)
                        && !sp.optString("creature_kind_name").toLowerCase(Locale.FRANCE).contains(q)
                        && !sp.optString("era_name").toLowerCase(Locale.FRANCE).contains(q)
                        && !variantNameOf(sp).toLowerCase(Locale.FRANCE).contains(q)
                        && !titlesText(sp, 8).toLowerCase(Locale.FRANCE).contains(q)) continue;
                list.add(sp);
            }
            if (indexSort == 1) Collections.sort(list, (a, b) -> b.optInt("rarity") - a.optInt("rarity"));
            else if (indexSort == 2) Collections.sort(list, (a, b) -> a.optString("name").compareTo(b.optString("name")));
            else if (indexSort == 3) Collections.sort(list, (a, b) -> b.optInt("total") - a.optInt("total"));
            else if (indexSort == 4) Collections.sort(list, (a, b) -> a.optInt("era") - b.optInt("era"));
            indexCache = list;
            indexCacheKey = key;
            return list;
        }

        private float drawIndex(Canvas c, float y) {
            y = drawEggsTabs15(c, y);
            JSONObject progress = state.optJSONObject("index_progress");
            anchor46("Livre de collectio", y); text(c, "📖 Livre de collection — Index de dingue", 3, y + 5, 5.2f, Color.WHITE, true);
            // Anneaux de progression décorés (découvertes / possédées / archétypes).
            if (progress != null) {
                float[][] rings = {{78, progress.optInt("discovered") / 2000f},
                        {86, progress.optInt("owned_species") / 2000f},
                        {94, progress.optInt("archetypes_discovered") / 1000f}};
                String[] ringLabels = {"Vues", "À moi", "Types"};
                for (int i = 0; i < 3; i++) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(2f, 0.55f * u()));
                    paint.setColor(0xFF37474F);
                    c.drawCircle(rings[i][0] * u(), (y + 1) * u(), 3.4f * u(), paint);
                    paint.setColor(i == 0 ? 0xFFFFD54F : i == 1 ? 0xFF22D3EE : 0xFF4FC3F7);
                    c.drawArc(new RectF((rings[i][0] - 3.4f) * u(), (y - 2.4f) * u(),
                            (rings[i][0] + 3.4f) * u(), (y + 4.4f) * u()),
                            -90, 360 * Math.max(0f, Math.min(1f, rings[i][1])), false, paint);
                    paint.setStyle(Paint.Style.FILL);
                    textCenter(c, Math.round(rings[i][1] * 100) + "%", rings[i][0], y + 2.2f, 2.4f, Color.WHITE, true);
                    textCenter(c, ringLabels[i], rings[i][0], y + 7.6f, 2.3f, 0xFF67E8F9, false);
                }
            }
            if (progress != null) {
                text(c, progress.optInt("discovered") + "/2000 espèces • "
                                + progress.optInt("archetypes_discovered") + "/1000 archétypes • "
                                + progress.optInt("owned_species") + " possédées",
                        42, y + 5, 3.8f, 0xFFFFE58A, true);
                y += 8;
                JSONArray byEra = progress.optJSONArray("by_era");
                if (byEra != null) {
                    StringBuilder sb = new StringBuilder("Ères : ");
                    for (int i = 0; i < byEra.length(); i++) {
                        JSONObject g = byEra.optJSONObject(i);
                        if (g != null) sb.append(g.optString("name")).append(" ").append(g.optInt("pct")).append("%  ");
                    }
                    text(c, trunc(sb.toString(), 92), 3, y + 4, 3.2f, 0xFF67E8F9, false);
                    y += 6;
                }
                JSONArray rewards = progress.optJSONArray("rewards");
                if (rewards != null) {
                    float rx = 3;
                    for (int i = 0; i < rewards.length() && rx < 88; i++) {
                        JSONObject r = rewards.optJSONObject(i);
                        if (r == null || r.optBoolean("claimed")) continue;
                        final String rid = r.optString("id");
                        boolean avail = r.optBoolean("available");
                        button(c, rx, y, 16, 8, (avail ? "🎁 " : "🔒 ") + r.optInt("threshold"),
                                avail ? 0xFF7C3AED : 0xFF37474F,
                                () -> command("index_reward_claim", extra("reward_id", rid), true));
                        rx += 17.5f;
                    }
                    y += 10;
                }
                button(c, 3, y, 30, 9, "🎒 Inventaire deck", 0xFFAD1457,
                        () -> goScreen(SCR_INVENTORY, "Inventaire deck", "Tes pets en grandes cartes…", "🎒"));
                button(c, 35, y, 30, 9, "🥚 Œufs (Boutique)", 0xFFEF6C00,
                        () -> openBoutique48(0));
                button(c, 67, y, 30, 9, "🃏 Équipe deck", 0xFF0891B2,
                        () -> goScreen(SCR_TEAM, "Équipe deck", "6 pets et multiplicateurs…", "🃏"));
                y += 12;
            }
            JSONObject stats = state.optJSONObject("stats");
            text(c, (stats == null ? 0 : stats.optInt("discovered_species")) + " découvertes • "
                            + (stats == null ? 0 : stats.optInt("species_owned")) + " possédées / "
                            + arr("catalog").length(),
                    48, y + 5, 3.6f, 0xFF67E8F9, false);
            y += 8;
            button(c, 3, y, 30, 9, "🔍 " + (indexQuery.isEmpty() ? "Chercher" : indexQuery), 0xFF0891B2,
                    () -> textDialog("Chercher une espèce", indexQuery,
                            v -> { indexQuery = v; indexPage = 0; scroll = 0; invalidate(); }));
            button(c, 35, y, 30, 9, indexElement < 0 ? "Élément : tous"
                            : "Élément : " + elementName(indexElement), 0xFF5E35B1,
                    () -> { int maxEl = Math.max(0, arr("elements").length() - 1);
                            indexElement = indexElement >= maxEl ? -1 : indexElement + 1;
                            indexPage = 0; invalidate(); });
            String rarityLabel = "Rareté : toutes";
            if (indexRarity >= 0) {
                rarityLabel = "Rareté " + indexRarity;
                JSONArray cat = arr("catalog");
                for (int i = 0; i < cat.length(); i++) {
                    JSONObject sp = cat.optJSONObject(i);
                    if (sp != null && sp.optInt("rarity") == indexRarity) {
                        rarityLabel = sp.optString("rarity_name", rarityLabel);
                        break;
                    }
                }
            }
            final String rl = rarityLabel;
            button(c, 67, y, 30, 9, rl, 0xFFAD1457,
                    () -> { indexRarity = indexRarity >= maxRarity ? -1 : indexRarity + 1; indexPage = 0; scroll = 0; invalidate(); });
            y += 11;
            String[] ownedLabels = {"Toutes", "✓ Possédées", "Manquantes"};
            button(c, 3, y, 30, 9, ownedLabels[indexOwned], 0xFF3949AB,
                    () -> { indexOwned = (indexOwned + 1) % 3; indexPage = 0; scroll = 0; invalidate(); });
            List<JSONObject> list = filteredSpecies();
            int pages = Math.max(1, (list.size() + 15) / 16);
            if (indexPage >= pages) indexPage = pages - 1;
            if (indexPage < 0) indexPage = 0;
            button(c, 35, y, 30, 9, "👑 " + (indexTitle.isEmpty() ? "Titre : tous" : indexTitle), 0xFF6A1B9A,
                    () -> { String[] cycle = {"", "Exclusif", "Événement", "Donjon", "Guilde", "Saison", "Collector", "Légendaire", "Mythique", "Tank", "Endurant", "Shiny"};
                            int cur = 0; for (int i = 0; i < cycle.length; i++) if (cycle[i].equals(indexTitle)) cur = i;
                            indexTitle = cycle[(cur + 1) % cycle.length]; indexPage = 0; scroll = 0; invalidate(); });
            button(c, 67, y, 30, 9, "👑 Guide des titres", 0xFFAD1457,
                    () -> goScreen(SCR_TITLES, "Guide des titres", "Titres attrayants et effets réels…", "👑"));
            y += 11;
            button(c, 3, y, 46, 9, indexPlan < 0 ? "🦴 Plan corporel : tous"
                            : "🦴 " + BODY_PLAN_NAMES[indexPlan], 0xFF0891B2,
                    () -> { indexPlan = indexPlan >= 11 ? -1 : indexPlan + 1; indexPage = 0; scroll = 0; invalidate(); });
            String[] kinds = {"Dragon","Licorne","Insecte","Phénix","Griffon","Kraken","Cerbère","Sphinx","Pégase","Hydre","Chimère","Tortue-monde","Renard esprit","Loup lunaire","Ours cristal","Serpent","Crabe","Scorpion","Araignée","Chauve-souris","Hippocampe","Golem","Fée","Lutin","Robot","Dinosaure","Mammouth","Requin volant","Basilic","Manticore","Kelpie","Selkie","Vouivre","Qilin","Baku","Tanuki","Kitsune","Roc","Garuda","Naga","Fenrir","Jörmungandr miniature","Valkyrie animale","Djinn","Génie des sables","Esprit de forêt","Gardien de pierre","Chat astral","Chouette oracle","Axolotl royal"};
            button(c, 51, y, 46, 9, indexKind < 0 ? "🐾 Type : tous (50)" : "🐾 " + kinds[indexKind], 0xFFAD1457,
                    () -> { indexKind = indexKind >= 49 ? -1 : indexKind + 1; indexPage = 0; scroll = 0; invalidate(); });
            y += 11;
            String[] sortLabels = {"Tri : catalogue", "Tri : rareté ↓", "Tri : nom A→Z", "Tri : puissance ↓", "Tri : ère"};
            button(c, 3, y, 22, 9, sortLabels[indexSort], 0xFF00838F,
                    () -> { indexSort = (indexSort + 1) % 5; indexPage = 0; scroll = 0; invalidate(); });
            button(c, 26, y, 22, 9, "↺ Filtres", 0xFF312E81,
                    () -> { indexPlan = -1; indexKind = -1; indexElement = -1; indexRarity = -1; indexOwned = 0;
                            indexTitle = ""; indexQuery = ""; indexPage = 0; scroll = 0; invalidate(); });
            button(c, 51, y, 46, 9, "🏰 Âges & archétypes", 0xFF6A1B9A,
                    () -> goScreen(SCR_AGES, "Âges & archétypes", "1 000 types, chacun son truc…", "🏰"));
            y += 11;
            button(c, 35, y, 14, 9, "◀ Préc.", 0xFF312E81,
                    () -> { if (indexPage > 0) { indexPage--; } invalidate(); });
            textCenter(c, "Page " + (indexPage + 1) + "/" + pages + " • " + list.size(), 66, y + 6, 3.8f, Color.WHITE, true);
            button(c, 83, y, 14, 9, "Suiv. ▶", 0xFF312E81,
                    () -> { if (indexPage < pages - 1) { indexPage++; } invalidate(); });
            y += 12;
            int from = indexPage * 16;
            int to = Math.min(list.size(), from + 16);
            if (list.isEmpty()) {
                textCenter(c, "Aucune espèce ne correspond aux filtres", 50, y + 8, 4.2f, Color.WHITE, false);
                y += 14;
            }
            for (int i = from; i < to; i++) {
                JSONObject sp = list.get(i);
                int slot = i - from;
                float x = 2 + (slot % 4) * 24.2f;
                if (slot % 4 == 0 && slot > 0) y += 33;
                JSONObject owned = ownedDragonForSpecies(sp.optString("id"));
                boolean selected = sp.optString("id").equals(selectedSpecies);
                card(c, x, y, 23, 31, rarityColor(sp.optInt("rarity")));
                card(c, x + 0.7f, y + 0.7f, 21.6f, 29.6f, selected ? 0xFF6D28D9 : 0xFF160A2E);
                if (sp.optBoolean("exclusive")) card(c, x + 1.4f, y + 1.4f, 20.2f, 28.2f, 0xFF1E1B4B);
                pushGLClip(x + 0.7f, y + 0.7f, 21.6f, 19.4f);
                nextSilhouette = !sp.optBoolean("discovered");
                drawDragonEx(c, x + 10.5f, y + 11.0f, 9.4f, sp, 2, false, owned);
                nextSilhouette = !sp.optBoolean("discovered");
                drawEggEx(c, x + 18.4f, y + 16.8f, 4.0f, sp.optInt("element"), sp.optInt("rarity"),
                        eggPatternOf(null, sp), sp.optInt("variant"));
                popGLClip();
                if (!sp.optBoolean("discovered")) {
                    textCenter(c, "?", x + 4.2f, y + 19, 4.6f, 0xFFFFD166, true);
                    textCenterFit(c, "Indice : " + sp.optString("era_name") + " • "
                                    + elementName(sp.optInt("element")) + " • "
                                    + trunc(sp.optString("exclusivity_source"), 14),
                            x + 11.5f, y + 19.2f, 2.2f, 0xFFFFE58A, false, 21.6f);
                }
                StringBuilder stars = new StringBuilder();
                for (int si = 0; si <= sp.optInt("rarity"); si++) stars.append("★");
                textCenter(c, stars.toString(), x + 11.5f, y + 3.6f, 2.4f, 0xFFFFD54F, true);
                paint.setColor(elementColor(sp.optInt("element")));
                c.drawCircle((x + 3.4f) * u(), (y + 4.2f) * u(), 2.1f * u(), paint);
                if (sp.optInt("element2", -1) >= 0) {
                    paint.setColor(elementColor(sp.optInt("element2")));
                    c.drawCircle((x + 7.2f) * u(), (y + 4.2f) * u(), 2.1f * u(), paint);
                }
                textCenter(c, owned != null && owned.optBoolean("shiny") ? "✨" : trunc(sp.optString("main_title"), 11),
                        x + 15.5f, y + 5.2f, 2.5f, 0xFFFFD166, true);
                textCenterFit(c, sp.optString("name"), x + 11.5f, y + 22.2f, 3.1f, Color.WHITE, true, 21.6f);
                textCenterFit(c, sp.optString("archetype_name", planNameOf(sp)), x + 11.5f, y + 25.6f, 2.5f, 0xFF67E8F9, false, 21.6f);
                textCenterFit(c, familyNameOf(sp) + " • " + variantNameOf(sp), x + 11.5f, y + 28.8f, 2.4f, 0xFFFFE58A, false, 21.6f);
                if (owned != null) textCenter(c, "✓", x + 20.2f, y + 9.5f, 3.6f, 0xFF22D3EE, true);
                final String sid = sp.optString("id");
                touch(x, y, 23, 31, () -> {
                    List<String> ids = new ArrayList<>();
                    for (JSONObject o : filteredSpecies()) ids.add(o.optString("id"));
                    openPetDetailSpecies(sid, ids);
                });
                if (slot == to - from - 1) y += 33;
            }
            y += 2;
            button(c, 20, y, 28, 9, "◀ Page précédente", 0xFF312E81,
                    () -> { if (indexPage > 0) { indexPage--; } invalidate(); });
            button(c, 52, y, 28, 9, "Page suivante ▶", 0xFF312E81,
                    () -> { if (indexPage < pages - 1) { indexPage++; } invalidate(); });
            y += 13;
            JSONObject sp = selectedSpecies.isEmpty() ? null : speciesOf(selectedSpecies);
            if (sp != null && sp.has("id")) {
                JSONObject owned = ownedDragonForSpecies(sp.optString("id"));
                card(c, 3, y, 94, 128, 0xFF17082E);
                card(c, 3, y, 94, 3, rarityColor(sp.optInt("rarity")));
                pushGLClip(3.7f, y + 3.7f, 29.6f, 32);
                nextSilhouette = !sp.optBoolean("discovered");
                drawDragonEx(c, 17, y + 17, 12, sp, 2, false, owned);
                nextSilhouette = !sp.optBoolean("discovered");
                drawEggEx(c, 28.5f, y + 28, 6, sp.optInt("element"), sp.optInt("rarity"),
                        eggPatternOf(null, sp), sp.optInt("variant"));
                popGLClip();
                text(c, sp.optString("name") + (sp.optBoolean("exclusive") ? " ⭐" : "")
                                + (owned != null && owned.optBoolean("shiny") ? " ✨" : ""),
                        35, y + 9, 5.2f, Color.WHITE, true);
                text(c, elementName(sp.optInt("element"))
                                + (sp.optInt("element2", -1) >= 0 ? " + " + elementName(sp.optInt("element2")) : "")
                                + " • " + sp.optString("rarity_name")
                                + (sp.optString("form_symbol").isEmpty() ? "" : " • " + sp.optString("form_symbol")),
                        35, y + 15, 3.8f, 0xFFD8B4FE, false);
                text(c, "PV " + sp.optInt("hp") + "  ATQ " + sp.optInt("atk") + "  DÉF " + sp.optInt("def")
                                + "  VIT " + sp.optInt("spd") + "  Total " + sp.optInt("total"),
                        35, y + 21, 3.8f, 0xFFFFE58A, true);
                text(c, "ATQ spé. " + sp.optInt("sp_atk") + "  DÉF spé. " + sp.optInt("sp_def")
                                + "  Préc. " + sp.optInt("acc") + "  Esquive " + sp.optInt("eva")
                                + "  Crit. " + sp.optInt("crit"),
                        35, y + 26.5f, 3.6f, Color.WHITE, false);
                text(c, trunc("🐾 " + sp.optString("archetype_name") + " • " + sp.optString("era_name") + " • " + planNameOf(sp), 52),
                        35, y + 32, 3.5f, 0xFF67E8F9, true);
                text(c, "Taille " + sp.optDouble("height") + " m • Poids " + sp.optDouble("weight") + " kg"
                                + (owned != null ? " • ✓ Dans ton royaume" : " • Pas encore possédé"),
                        35, y + 37.5f, 3.6f, 0xFF67E8F9, false);
                String evo = sp.optString("evolution");
                JSONObject evoSp = speciesOf(evo);
                if (evoSp.has("name")) evo = evoSp.optString("name");
                titleBadges(c, sp, 6, y + 41, 88, 4);
                text(c, trunc("Titres : " + titlesText(sp, 8) + " • " + sp.optString("exclusivity_type") + " • " + sp.optString("exclusivity_source"), 64), 6, y + 50, 3.3f, 0xFFFFD166, false);
                text(c, trunc("Origine : " + sp.optString("origin"), 56), 6, y + 45, 3.6f, Color.WHITE, false);
                text(c, trunc("🐾 " + sp.optString("archetype_signature") + " • Accessoire : " + sp.optString("archetype_accessory"), 64), 6, y + 53.5f, 3.4f, Color.WHITE, false);
                text(c, trunc("Faiblesse : " + sp.optString("weakness") + "   Évolution : " + evo, 56),
                        6, y + 58, 3.6f, Color.WHITE, false);
                text(c, trunc("Source : œuf " + sp.optString("era_name") + " / île " + elementName(sp.optInt("element"))
                                + " • habitat " + elementName(sp.optInt("element"))
                                + " • évolution : " + evo, 76), 6, y + 61, 3.4f, 0xFF67E8F9, true);
                JSONObject tree = sp.optJSONObject("evolution_tree");
                if (tree != null) {
                    text(c, "🌿 Arbre d'évolution de cette créature (petit → grand super beau) :",
                            6, y + 66, 3.6f, 0xFF67E8F9, true);
                    JSONArray stages = tree.optJSONArray("stages");
                    if (stages != null) for (int si = 0; si < stages.length(); si++) {
                        JSONObject st = stages.optJSONObject(si); if (st == null) continue;
                        float sx = 10 + si * 18;
                        pushGLClip(sx - 8.4f, y + 66.5f, 16.8f, 15.5f);
                        drawDragonEx(c, sx, y + 74.5f, 3.0f + si * 1.05f, sp, si, false, owned);
                        popGLClip();
                        textCenterFit(c, st.optString("name"), sx, y + 84.5f, 2.6f, Color.WHITE, true, 17.4f);
                        textCenterFit(c, st.optInt("scale_pct") + "% • " + st.optInt("chance_pct") + "%",
                                sx, y + 87.8f, 2.5f, 0xFFFFE58A, false, 17.4f);
                        textCenterFit(c, st.optString("class") + " • " + st.optString("rarity_name"),
                                sx, y + 91, 2.4f, 0xFFD8B4FE, false, 17.4f);
                    }
                    JSONArray branches = tree.optJSONArray("branches");
                    if (branches != null) for (int bi = 0; bi < branches.length(); bi++) {
                        JSONObject br = branches.optJSONObject(bi); if (br == null) continue;
                        float bx = 6 + (bi % 3) * 31, by = y + 94 + (bi / 3) * 9;
                        card(c, bx, by, 29, 8, 0xFF1E1B4B);
                        text(c, br.optString("name") + " → " + br.optString("target_name")
                                + " " + br.optInt("chance_pct") + "%", bx + 1.5f, by + 5.4f, 2.7f, Color.WHITE, true);
                    }
                    text(c, "Pitié : bonus après chaque échec, garantie après 5, créature jamais perdue. Fragments = races secrètes, pas évolution.",
                            6, y + 114, 3.2f, 0xFFFFE58A, false);
                }
                final String sid = sp.optString("id");
                button(c, 8, y + 117, 84, 8, "🧩 Débloquer cette race secrète/peu connue — fragments ("
                                + fragSpecies(sid) + "+" + fragUniversal() + " / " + sp.optInt("fragment_cost") + ")",
                        0xFF8E24AA, () -> command("summon_species", extra("species", sid), true));
                y += 132;
            }
            return y;
        }

        // ---------------------------------------------------------- Îles
        private float drawIslands(Canvas c, float y) {
            text(c, "🏝️ Tes 25 îles finies (" + state.optInt("islands_owned") + "/25)", 3, y + 5, 5.2f, Color.WHITE, true);
            button(c, 55, y, 20, 8, "🧭 Route 25 îles", 0xFF0891B2, () -> { screen = SCR_ROUTE; scroll = scrollFor(screen); invalidate(); });
            button(c, 77, y, 20, 8, "🕹️ Explorer", 0xFF7C3AED, () -> goScreen(SCR_EXPLORE, "Exploration", "Joystick ou destination au toucher…", "🧭"));
            y += 10;
            button(c, 3, y, 46, 8, "🌍 Monde ouvert", 0xFF0891B2, () -> goScreen(SCR_THEMED, "Monde ouvert", "Pets sauvages et îles à acheter sur place…", "🌍"));
            button(c, 51, y, 46, 8, "🗼 Tours gardiennes", 0xFF6A1B9A, () -> goScreen(SCR_TOWERS, "Tours gardiennes", "Gardiens élémentaires du royaume…", "🗼"));
            y += 11;
            JSONArray islands = arr("islands");
            List<JSONObject> shown = new ArrayList<>();
            for (int i = 0; i < islands.length() && shown.size() < 25; i++) {
                JSONObject isl = islands.optJSONObject(i);
                if (isl != null) shown.add(isl);
            }
            int cur = state.optInt("current_island");
            for (JSONObject isl : shown) {
                boolean owned = isl.optBoolean("owned");
                boolean isCur = isl.optInt("id") == cur;
                card(c, 3, y, 94, 17, isCur ? 0xFF6D28D9 : owned ? 0xFF1E1B4B : 0xFF37474F);
                text(c, (owned ? "🏝️ " : "🔒 ") + trunc(isl.optString("name"), 24)
                                + (isCur ? "  (actuelle)" : ""), 6, y + 6.5f, 4.3f, Color.WHITE, true);
                text(c, trunc(isl.optString("theme_name"), 22) + " • " + isl.optInt("width") + "×" + isl.optInt("height")
                                + " • placement libre"
                                + (owned ? " • " + (isl.optJSONArray("placements") == null ? 0
                                        : isl.optJSONArray("placements").length()) + " éléments"
                                        : " • " + isl.optString("lock_reason")),
                        6, y + 12.5f, 3.5f, 0xFFD8B4FE, false);
                final int islandId = isl.optInt("id");
                final String islandName = isl.optString("name");
                if (!owned) {
                    button(c, 66, y + 4, 28, 9, "Acheter " + isl.optLong("cost_gems") + "💎", 0xFFEF6C00,
                            () -> confirmDialog("Acheter " + islandName + " ?",
                                    "Pour " + isl.optLong("cost_gems") + " gemmes gagnées en jeu.",
                                    () -> command("buy_island", extra("island_id", islandId, "confirm", true), true)));
                } else {
                    if (!isCur) button(c, 50, y + 4, 15, 9, "Aller", 0xFF7C3AED,
                            () -> { command("select_island", extra("island_id", islandId), true);
                                    selectedPlacementUid = -1; });
                    button(c, 66, y + 4, 14, 9, "⬆ Grandir", 0xFF3949AB,
                            () -> command("expand_island", extra("island_id", islandId), true));
                    button(c, 81, y + 4, 14, 9, "✏️ Nom", 0xFF0891B2,
                            () -> textDialog("Nom de l'île", islandName,
                                    v -> command("rename_island",
                                            extra("island_id", islandId, "name", v), true)));
                }
                y += 19;
            }
            JSONObject isl = currentIsland();
            if (isl == null) return y;
            final int islandId = isl.optInt("id");
            text(c, "🗺️ " + isl.optString("name") + " — touche un élément, puis le sol pour le déplacer librement",
                    3, y + 5, 4.1f, Color.WHITE, true);
            y += 8;
            if (!decorSelected.isEmpty())
                text(c, "Placement en cours : " + decorEmoji(decorSelected) + " " + decorName(decorSelected)
                        + " — touche le sol où tu veux", 3, y + 4, 3.8f, 0xFFFFE58A, true);
            y += 6;
            float mapH = 52;
            card(c, 3, y, 94, mapH, 0xFF0277BD);
            Path grass = bezier(new float[][]{{50,y+3},{80,y+6},{95,y+mapH*0.5f},{80,y+mapH-4},
                    {50,y+mapH-1},{20,y+mapH-4},{5,y+mapH*0.5f},{20,y+6},{50,y+3}});
            grass.close(); paint.setColor(0xFF22C55E); c.drawPath(grass, paint);
            strokeCurve(c, 12, y+mapH-10, 34, y+mapH-16, 62, y+mapH-12, 88, y+mapH-16, 1.5f, 0xFFC4B5FD);
            JSONArray placements = isl.optJSONArray("placements");
            java.util.List<JSONObject> sorted = new java.util.ArrayList<>();
            if (placements != null) for (int i = 0; i < placements.length(); i++) {
                JSONObject pl = placements.optJSONObject(i);
                if (pl != null) sorted.add(pl);
            }
            sorted.sort((a,b) -> Double.compare(a.optDouble("fy",500), b.optDouble("fy",500)));
            for (JSONObject pl : sorted) {
                float px = 3 + 94 * (float) pl.optDouble("fx",500) / 1000f;
                float py = y + mapH * (float) pl.optDouble("fy",500) / 1000f;
                boolean selected = pl.optInt("uid") == selectedPlacementUid;
                if (selected) { paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(2f, 0.4f*u())); paint.setColor(0xFFFFD54F);
                    c.drawOval(new RectF((px-6)*u(),(py-4)*u(),(px+6)*u(),(py+4.5f)*u()), paint);
                    paint.setStyle(Paint.Style.FILL); }
                String icon = "habitat".equals(pl.optString("kind")) ? "🏠" : decorEmoji(pl.optString("item"));
                textCenter(c, icon, px, py, 5.2f, Color.WHITE, true);
                textCenter(c, trunc(pl.optString("label", decorName(pl.optString("item"))), 12),
                        px, py + 5.6f, 2.6f, Color.WHITE, true);
                final JSONObject fpl = pl;
                touch(px-6, py-6, 12, 12, () -> {
                    selectedPlacementUid = fpl.optInt("uid"); decorSelected = ""; invalidate();
                });
            }
            for (int gz = 0; gz < 5; gz++) for (int gx = 0; gx < 10; gx++) {
                final int ffx = gx*100+50, ffy = gz*200+100;
                touch(3+gx*9.4f, y+gz*mapH/5f, 9.4f, mapH/5f, () -> {
                    if (selectedPlacementUid >= 0)
                        command("move_item", extra("island_id", islandId,
                                "uid", selectedPlacementUid, "fx", ffx, "fy", ffy), true);
                    else if (!decorSelected.isEmpty())
                        command("place_item", extra("island_id", islandId, "kind", "decor",
                                "item", decorSelected, "fx", ffx, "fy", ffy), true);
                    invalidate();
                });
            }
            y += mapH + 3;
            if (selectedPlacementUid >= 0) {
                button(c, 3, y, 94, 10, "🚪 Entrer dans ce bâtiment / décor (intérieur propre)", 0xFF8E24AA,
                        () -> { JSONObject pl = selectedPlacement();
                                if (pl != null) openBuilding(pl.optString("item","chateau"), pl.optString("label", pl.optString("item","Château Leaf")));
                                else openBuilding("chateau", "Château Leaf"); });
                y += 13;
                button(c, 3, y, 45, 9, "📦 Ranger l'élément choisi", 0xFF312E81,
                        () -> { command("store_item", extra("island_id", islandId,
                                "uid", selectedPlacementUid), true);
                                selectedPlacementUid = -1; });
                button(c, 52, y, 45, 9, "✖ Désélectionner", 0xFF37474F,
                        () -> { selectedPlacementUid = -1; invalidate(); });
                y += 12;
            }
            anchor46("Décors fonctionnel", y); text(c, "🎨 Décors fonctionnels (chacun s'ouvre : intérieur + effet)", 3, y + 5, 4.6f, Color.WHITE, true);
            y += 9;
            JSONObject inventory = state.optJSONObject("decor_inventory");
            JSONArray decorCatalog = arr("decor_catalog");
            int decorCount = decorCatalog.length() > 0 ? decorCatalog.length() : DECOR_IDS.length;
            for (int i = 0; i < decorCount; i++) {
                JSONObject decorInfo = decorCatalog.length() > 0 ? decorCatalog.optJSONObject(i) : null;
                String decor = decorInfo == null ? DECOR_IDS[i] : decorInfo.optString("id");
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 16;
                int stock = inventory == null ? 0 : inventory.optInt(decor);
                card(c, x, y, 46, 14.5f, decor.equals(decorSelected) ? 0xFF6D28D9 : 0xFF1E1B4B);
                text(c, decorEmoji(decor) + " " + trunc(decorName(decor), 18) + "  •  stock " + stock,
                        x + 3, y + 5.5f, 3.9f, Color.WHITE, true);
                if (decorInfo != null) text(c, trunc(decorInfo.optString("function") + " • " + decorInfo.optInt("cost") + "🪙", 30),
                        x + 3, y + 9, 3f, 0xFFD8B4FE, false);
                button(c, x + 2, y + 7.5f, 20, 6.5f, "🪙 Acheter", 0xFFEF6C00,
                        () -> command("buy_decor", extra("decor", decor), true));
                button(c, x + 24, y + 7.5f, 20, 6.5f, stock > 0 ? "📍 Placer" : "Stock 0",
                        stock > 0 ? 0xFF7C3AED : 0xFF312E81,
                        () -> { decorSelected = decor; selectedPlacementUid = -1; scroll = 0; invalidate(); });
                if (i == decorCount - 1) y += 16;
            }
            return y + 3;
        }

        // ---------------------------------------------------------- Explorer
        private float exploreZoneY = 0, exploreZoneH = 70;
        private boolean joyActive = false;
        private float joyDx = 0, joyDy = 0, faceDir = 1;
        private long lastExploreSend = 0;
        private final float[][] companionPos = new float[3][2];
        private boolean companionInit = false;

        private float drawExplore(Canvas c, float y) {
            JSONObject isl = currentIsland();
            JSONObject av = state.optJSONObject("avatar");
            if (!avatarInit) syncAvatarFromState();
            text(c, "🧭 Explorer " + (isl == null ? "" : isl.optString("name")), 3, y + 5, 5.2f, Color.WHITE, true);
            text(c, "Pas : " + (av == null ? 0 : av.optLong("steps"))
                            + " • Captures : " + (state.optJSONObject("stats") == null ? 0
                                    : state.optJSONObject("stats").optInt("captures")),
                    58, y + 5, 3.7f, 0xFF67E8F9, false);
            y += 8;
            float viewportH = getHeight() / u();
            exploreZoneY = y;
            exploreZoneH = Math.max(56f, viewportH - 17 - 13 - y - 6);
            int seed = isl == null ? 7 : isl.optInt("seed", isl.optInt("id") + 7);
            int themeHue = Math.abs((isl == null ? "" : isl.optString("theme")).hashCode()) % 360;
            // Ciel + sol procédural selon le thème de l'île.
            card(c, 3, y, 94, exploreZoneH, shiftHue(0xFF22D3EE, themeHue - 200, 0.7f, 1f));
            paint.setColor(shiftHue(0xFF22C55E, themeHue - 120, 0.85f, 1f));
            c.drawOval(new RectF(-10 * u(), (y + exploreZoneH * 0.25f) * u(),
                    110 * u(), (y + exploreZoneH * 1.25f) * u()), paint);
            paint.setColor(shiftHue(0xFF7C3AED, themeHue - 120, 0.85f, 0.9f));
            c.drawOval(new RectF(8 * u(), (y + exploreZoneH * 0.45f) * u(),
                    92 * u(), (y + exploreZoneH * 1.1f) * u()), paint);
            // Chemin de pierres structuré : port → place → bâtiments.
            paint.setColor(0xFFC4B5FD);
            for (int i = 0; i < 22; i++) {
                float px = 8 + i * 4.0f;
                float py = y + exploreZoneH * 0.62f + (float) Math.sin(i * 0.55) * exploreZoneH * 0.10f;
                c.drawOval(new RectF((px - 2.2f) * u(), (py - 1.1f) * u(), (px + 2.2f) * u(), (py + 1.1f) * u()), paint);
            }
            paint.setColor(0xFFA78BFA);
            for (int i = 0; i < 10; i++) {
                float px = 50 + (float) Math.sin(i * 0.8) * 9;
                float py = y + exploreZoneH * 0.20f + i * exploreZoneH * 0.075f;
                c.drawOval(new RectF((px - 2) * u(), (py - 1) * u(), (px + 2) * u(), (py + 1) * u()), paint);
            }
            // Décor naturel déterministe (même île = même paysage).
            long rng = seed * 2654435761L + 97;
            String[] nature = {"🌳", "🌲", "🌸", "🪨", "🌿", "🍄", "🌼"};
            for (int i = 0; i < 26; i++) {
                rng = rng * 6364136223846793005L + 1442695040888963407L;
                float px = 6 + ((rng >>> 33) % 8800) / 100f;
                rng = rng * 6364136223846793005L + 1442695040888963407L;
                float py = y + 8 + ((rng >>> 33) % 1000) / 1000f * (exploreZoneH - 14);
                textCenter(c, nature[i % nature.length], px, py, 4.2f, Color.WHITE, false);
            }
            // Éléments placés sur l'île.
            if (isl != null) {
                JSONArray placements = isl.optJSONArray("placements");
                if (placements != null) for (int i = 0; i < placements.length(); i++) {
                    JSONObject pl = placements.optJSONObject(i);
                    if (pl == null) continue;
                    float px = 9 + pl.optInt("x") * 11.4f;
                    float py = y + 10 + pl.optInt("y") / 5f * (exploreZoneH - 18);
                    String icon = "dragon".equals(pl.optString("kind")) ? "🐉"
                            : "habitat".equals(pl.optString("kind")) ? "🏠"
                            : decorEmoji(pl.optString("item"));
                    textCenter(c, icon, px, py, 6f, Color.WHITE, true);
                }
            }
            // Dragons sauvages décoratifs déterministes.
            JSONArray cat = arr("catalog");
            if (cat.length() > 0) {
                for (int i = 0; i < 3; i++) {
                    int idx = Math.abs(seed * 31 + i * 337 + 13) % cat.length();
                    JSONObject sp = cat.optJSONObject(idx);
                    float px = 18 + ((seed * (i + 5) * 37) % 64);
                    float py = y + 14 + ((seed * (i + 3) * 53) % 40) / 40f * (exploreZoneH - 30);
                    drawDragon(c, px, py, 7, sp, 2, i % 2 == 1);
                }
            }
            float avatarScreenX = 5 + avatarLocalX / 100f * 90f;
            float avatarScreenY = y + 8 + avatarLocalY / 100f * (exploreZoneH - 14);
            // Compagnons qui suivent.
            List<JSONObject> companions = new ArrayList<>();
            JSONArray dragons = arr("dragons");
            for (int i = 0; i < dragons.length() && companions.size() < 3; i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d != null && d.optBoolean("companion")) companions.add(d);
            }
            if (!companionInit) {
                for (int i = 0; i < 3; i++) {
                    companionPos[i][0] = avatarScreenX;
                    companionPos[i][1] = avatarScreenY;
                }
                companionInit = true;
            }
            for (int i = 0; i < companions.size(); i++) {
                JSONObject d = companions.get(i);
                float targetX = avatarScreenX - faceDir * (11 + i * 9);
                float targetY = avatarScreenY + 3 + (i % 2) * 5;
                companionPos[i][0] += (targetX - companionPos[i][0]) * 0.14f;
                companionPos[i][1] += (targetY - companionPos[i][1]) * 0.14f;
                drawDragonEx(c, companionPos[i][0], companionPos[i][1], 8,
                        speciesOf(d.optString("species")), d.optInt("stage"), faceDir < 0, d);
            }
            // Dresseurs simulés visibles sur l'île.
            JSONArray bots = arr("bots");
            for (int i = 0; i < Math.min(7, bots.length()); i++) {
                JSONObject b = bots.optJSONObject(i); if (b == null || !b.optBoolean("simulated")) continue;
                float bx = 6 + (float) b.optDouble("x", 50) * 0.88f;
                float by = y + 10 + (float) b.optDouble("y", 50) / 100f * (exploreZoneH - 18);
                paint.setColor(0x44000000); c.drawOval(new RectF((bx - 3) * u(), (by + 3.5f) * u(), (bx + 3) * u(), (by + 5.5f) * u()), paint);
                textCenter(c, "🧑", bx, by + 2, 5.5f, Color.WHITE, true);
                textCenter(c, trunc(b.optString("name") + " Niv." + b.optInt("level"), 16), bx, by + 7.5f, 2.7f, Color.WHITE, true);
            }
            JSONObject worldInfo = state.optJSONObject("world");
            if (worldInfo != null) text(c, worldInfo.optString("day_phase") + " • " + worldInfo.optString("weather") + " • " + worldInfo.optString("season"),
                    4, y + 6, 3.5f, 0xFFD8B4FE, true);
            // Avatar.
            paint.setColor(0x55000000);
            c.drawOval(new RectF((avatarScreenX - 4) * u(), (avatarScreenY + 4.5f) * u(),
                    (avatarScreenX + 4) * u(), (avatarScreenY + 7) * u()), paint);
            paint.setColor(0xFF3949AB);
            c.drawRect((avatarScreenX-3.2f)*u(),(avatarScreenY-1)*u(),(avatarScreenX+3.2f)*u(),(avatarScreenY+5.5f)*u(),paint);
            paint.setColor(0xFFFFCC80);
            c.drawCircle(avatarScreenX * u(), (avatarScreenY - 4) * u(), 3.4f * u(), paint);
            paint.setColor(0xFF6D28D9);
            c.drawArc(new RectF((avatarScreenX - 3.8f) * u(), (avatarScreenY - 8.2f) * u(),
                    (avatarScreenX + 3.8f) * u(), (avatarScreenY - 2.6f) * u()), 180, 180, true, paint);
            textCenter(c, "🍃", avatarScreenX + 3.4f, avatarScreenY - 7.5f, 3.6f, Color.WHITE, false);
            paint.setColor(0xFF263238);
            c.drawCircle((avatarScreenX + faceDir * 1.3f) * u(), (avatarScreenY - 4) * u(), 0.45f * u(), paint);
            y += exploreZoneH + 3;
            textCenter(c, companions.isEmpty()
                            ? "Joystick en bas à gauche • choisis un compagnon dans Dragons (🧭 Suivre)"
                            : "Joystick en bas à gauche • ✋ Interagir près d'un dragon sauvage",
                    50, y + 4, 3.6f, 0xFF67E8F9, false);
            return y + 8;
        }

        private void drawExploreOverlay(Canvas c) {
            float hUnits = getHeight() / u();
            JSONObject encounter = state.optJSONObject("encounter");
            if (encounter != null && !encounter.isNull("species")) {
                joyActive = false; joyDx = 0; joyDy = 0;
                paint.setColor(0xAA000000);
                c.drawRect(0, 0, getWidth(), getHeight(), paint);
                float top = hUnits * 0.2f;
                card(c, 6, top, 88, 62, 0xFF17082E);
                JSONObject sp = speciesOf(encounter.optString("species"));
                JSONObject wild = new JSONObject();
                try {
                    wild.put("shiny", encounter.optBoolean("shiny"));
                } catch (Exception ignored) {}
                drawDragonEx(c, 50, top + 18, 14, sp, 2, true, wild);
                textCenter(c, (encounter.optBoolean("monster") ? "👹 Monstre : " : "🐉 Sauvage : ")
                                + encounter.optString("name", sp.optString("name"))
                                + "  Niv. " + encounter.optInt("level")
                                + (encounter.optBoolean("shiny") ? "  ✨ SHINY" : ""),
                        50, top + 33, 4.8f, Color.WHITE, true);
                bar(c, 22, top + 35.5f, 56, 3.5f,
                        encounter.optInt("max_hp") == 0 ? 0
                                : encounter.optInt("hp") / (float) encounter.optInt("max_hp"),
                        0xFFEF5350);
                textCenter(c, "PV " + encounter.optInt("hp") + "/" + encounter.optInt("max_hp")
                                + " • Capture " + Math.round(encounter.optDouble("catch_rate") > 1
                                        ? encounter.optDouble("catch_rate")
                                        : encounter.optDouble("catch_rate") * 100) + " %"
                                + " • 🔮 Orbes : " + state.optLong("orbs"),
                        50, top + 43, 3.9f, 0xFFFFE58A, true);
                button(c, 10, top + 46, 38, 10, "⚔️ Attaquer", 0xFFEF6C00,
                        () -> command("encounter_action", extra("action", "attack"), true));
                button(c, 52, top + 46, 38, 10, "🍖 Nourrir", 0xFF7C3AED,
                        () -> command("encounter_action", extra("action", "feed"), true));
                button(c, 10, top + 57.5f, 38, 10, "🔮 Lancer une orbe", 0xFF8E24AA,
                        () -> command("encounter_action", extra("action", "orb"), true));
                button(c, 52, top + 57.5f, 38, 10, "🏃 Fuir", 0xFF312E81,
                        () -> command("encounter_action", extra("action", "flee"), true));
                return;
            }
            // Destination au toucher : le dresseur marche vers le point marqué.
            if (avatarTargetX >= 0 && !joyActive) {
                float dx = avatarTargetX - avatarLocalX, dy = avatarTargetY - avatarLocalY;
                double dist = Math.hypot(dx, dy);
                if (dist < 1.2) {
                    avatarTargetX = -1; avatarTargetY = -1;
                    command("explore_move", extra("x", avatarLocalX, "y", avatarLocalY), false);
                } else {
                    avatarLocalX += dx / dist * 1.05f;
                    avatarLocalY += dy / dist * 1.05f;
                    if (Math.abs(dx) > 0.4f) faceDir = dx > 0 ? 1 : -1;
                    long nowMs = System.currentTimeMillis();
                    if (nowMs - lastExploreSend >= 600) {
                        lastExploreSend = nowMs;
                        command("explore_move", extra("x", avatarLocalX, "y", avatarLocalY), false);
                    }
                    invalidate();
                }
            }
            // Déplacement local fluide + envoi throttlé au moteur C++.
            if (joyActive && (Math.abs(joyDx) > 0.08f || Math.abs(joyDy) > 0.08f)) {
                avatarLocalX = Math.max(2f, Math.min(98f, avatarLocalX + joyDx * 1.15f));
                avatarLocalY = Math.max(2f, Math.min(98f, avatarLocalY + joyDy * 1.15f));
                if (Math.abs(joyDx) > 0.15f) faceDir = joyDx > 0 ? 1 : -1;
                long now = System.currentTimeMillis();
                if (now - lastExploreSend >= 600) {
                    lastExploreSend = now;
                    command("explore_move", extra("x", avatarLocalX, "y", avatarLocalY), false);
                }
            }
            float jx = 18, jy = hUnits - 30;
            paint.setColor(0x66000000);
            c.drawCircle(jx * u(), jy * u(), 11.5f * u(), paint);
            paint.setColor(0xFF6D28D9);
            paint.setAlpha(210);
            c.drawCircle(jx * u(), jy * u(), 10.5f * u(), paint);
            paint.setAlpha(255);
            paint.setColor(0xFFA5D6A7);
            c.drawCircle((jx + joyDx * 6.5f) * u(), (jy + joyDy * 6.5f) * u(), 5f * u(), paint);
            textCenter(c, "🕹️", jx + joyDx * 6.5f, jy + joyDy * 6.5f + 1.6f, 4.5f, Color.WHITE, true);
            button(c, 70, hUnits - 38, 27, 12, "✋ Interagir", 0xFFEF6C00,
                    () -> command("explore_interact", null, true));
            button(c, 70, hUnits - 52, 27, 12, "🚪 Entrer lieu proche", 0xFF8E24AA,
                    () -> { JSONObject pl = nearestPlacement();
                            if (pl != null) openBuilding(pl.optString("item","portail_decor"), pl.optString("label", pl.optString("item","Entre-mondes")));
                            else openBuilding("portail_decor", "Entre-mondes"); });
            button(c, 70, hUnits - 66, 27, 12, "🧭 Route des 25 îles", 0xFF0891B2,
                    () -> { screen = SCR_ROUTE; scroll = scrollFor(screen); invalidate(); });
            button(c, 70, hUnits - 80, 27, 12, "☰ Menu", 0xFF37474F,
                    () -> { saveScroll(); screen = SCR_MENU; scroll = scrollFor(screen); invalidate(); });
            // Mini-carte : toi, dresseurs simulés, destination.
            card(c, 79, 19, 18, 18, 0xCC102018);
            textCenter(c, "mini-carte", 88, 23.5f, 2.6f, Color.WHITE, true);
            JSONArray miniBots = arr("bots");
            paint.setColor(0xFF4FC3F7);
            for (int i = 0; i < Math.min(7, miniBots.length()); i++) {
                JSONObject b = miniBots.optJSONObject(i);
                if (b == null || !b.optBoolean("simulated")) continue;
                c.drawCircle((80.5f + (float) b.optDouble("x", 50) * 0.15f) * u(),
                        (25 + (float) b.optDouble("y", 50) * 0.10f) * u(), 0.7f * u(), paint);
            }
            if (avatarTargetX >= 0) {
                textCenter(c, "✕", 80.5f + avatarTargetX * 0.15f, 26 + avatarTargetY * 0.10f, 3.2f, 0xFFFF5252, true);
            }
            paint.setColor(0xFFFFD54F);
            c.drawCircle((80.5f + avatarLocalX * 0.15f) * u(), (25 + avatarLocalY * 0.10f) * u(), 1.1f * u(), paint);
            textCenter(c, "Touche le sol : destination", 50, hUnits - 13.5f, 3.2f, 0xFFEDE9FE, true);
        }

        private List<JSONObject> breedCandidates(int elemFilter, String query) {
            List<JSONObject> list = new ArrayList<>();
            JSONArray dragons = arr("dragons");
            String q = query == null ? "" : query.toLowerCase(Locale.FRANCE);
            for (int i = 0; i < dragons.length(); i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d == null || d.optInt("stage") < 1) continue;
                JSONObject sp = speciesOf(d.optString("species"));
                if (elemFilter >= 0 && d.optInt("element") != elemFilter
                        && sp.optInt("element2", -1) != elemFilter) continue;
                if (!q.isEmpty() && !d.optString("name").toLowerCase(Locale.FRANCE).contains(q)
                        && !sp.optString("name").toLowerCase(Locale.FRANCE).contains(q)
                        && !planNameOf(sp).toLowerCase(Locale.FRANCE).contains(q)) continue;
                list.add(d);
            }
            Collections.sort(list, (a, b) -> b.optInt("level") - a.optInt("level"));
            return list;
        }
        private void maybeBreedPreview() {
            if (breedA < 0 || breedB < 0 || breedA == breedB) return;
            String key = breedA + "|" + breedB;
            JSONObject pv = state == null ? null : state.optJSONObject("breed_preview");
            if (pv != null && pv.optInt("a", -1) == breedA && pv.optInt("b", -1) == breedB) {
                breedPreviewKey = key; return;
            }
            if (key.equals(breedPreviewKey) || key.equals(breedPreviewPending)) return;
            breedPreviewPending = key;
            final int a = breedA, b = breedB;
            handler.post(() -> {
                commandRaw("breed_preview", extra("a", a, "b", b));
                breedPreviewKey = key; breedPreviewPending = "";
                if (view != null) view.invalidate();
            });
        }
        private float drawBreedColumn(Canvas c, float x, float y, boolean isA) {
            JSONObject sel = dragonById(isA ? breedA : breedB);
            int elem = isA ? breedElemA : breedElemB;
            String query = isA ? breedQueryA : breedQueryB;
            card(c, x, y, 46, 25, sel == null ? 0xFF37474F : 0xFF6A1B4D);
            textCenter(c, isA ? "💙 Parent 1" : "💗 Parent 2", x + 23, y + 5.5f, 4.2f, Color.WHITE, true);
            if (sel != null) {
                JSONObject sp = speciesOf(sel.optString("species"));
                drawDragonEx(c, x + 12.5f, y + 16, 7.1f, sp, sel.optInt("stage"), !isA, sel);
                text(c, trunc(sel.optString("name"), 13), x + 23, y + 12, 3.8f, Color.WHITE, true);
                text(c, elementName(sel.optInt("element")) + " Niv." + sel.optInt("level"), x + 23, y + 17, 3.1f, 0xFFD8B4FE, false);
                text(c, trunc(sp.optString("rarity_name") + " • " + planNameOf(sp), 20), x + 23, y + 21.5f, 2.8f, 0xFFFFE58A, false);
                final int selId = sel.optInt("id");
                touch(x, y, 46, 25, () -> openPetDetailDragon(selId, null)); // 21 parent -> fiche grand
            } else {
                textCenter(c, "Touche un dragon ci-dessous", x + 23, y + 15, 3.4f, 0xFFECEFF1, false);
                textCenter(c, "jeune ou adulte", x + 23, y + 20, 3.2f, 0xFF94A3B8, false);
            }
            float fy = y + 27;
            button(c, x, fy, 22, 7.5f, "🔍 " + (query.isEmpty() ? "Chercher" : trunc(query, 9)), 0xFF0891B2,
                    () -> textDialog(isA ? "Chercher parent 1" : "Chercher parent 2", query, v -> {
                        if (isA) { breedQueryA = v; breedPageA = 0; } else { breedQueryB = v; breedPageB = 0; }
                        invalidate();
                    }));
            button(c, x + 24, fy, 22, 7.5f, elem < 0 ? "Élément : tous" : elementName(elem), 0xFF5E35B1,
                    () -> {
                        int maxEl = Math.max(0, arr("elements").length() - 1);
                        int next = elem >= maxEl ? -1 : elem + 1;
                        if (isA) { breedElemA = next; breedPageA = 0; } else { breedElemB = next; breedPageB = 0; } scroll = 0;
                        invalidate();
                    });
            // Rail d'éléments rapide (pastilles)
            float ry = fy + 9.5f;
            int nEl = Math.min(10, Math.max(1, arr("elements").length()));
            for (int e = 0; e < nEl; e++) {
                float px = x + 2.6f + e * 4.35f;
                paint.setColor(elementColor(e));
                c.drawCircle(px * u(), ry * u(), (elem == e ? 2.3f : 1.7f) * u(), paint);
                if (elem == e) { paint.setColor(Color.WHITE); c.drawCircle(px * u(), ry * u(), 0.8f * u(), paint); }
                final int fe = e;
                touch(px - 2.1f, ry - 2.1f, 4.2f, 4.2f, () -> {
                    if (isA) { breedElemA = breedElemA == fe ? -1 : fe; breedPageA = 0; }
                    else { breedElemB = breedElemB == fe ? -1 : fe; breedPageB = 0; }
                    scroll = 0;
                    invalidate();
                });
            }
            List<JSONObject> list = breedCandidates(elem, query);
            int perPage = 5;
            int pages = Math.max(1, (list.size() + perPage - 1) / perPage);
            int page = isA ? breedPageA : breedPageB;
            page = Math.max(0, Math.min(page, pages - 1));
            if (isA) breedPageA = page; else breedPageB = page;
            float ly = ry + 4;
            if (list.isEmpty()) {
                textCenter(c, "Aucun dragon ici", x + 23, ly + 7, 3.4f, 0xFFFFE58A, false);
                textCenter(c, "(filtre ou niveau 4+)", x + 23, ly + 12, 3f, 0xFFD8B4FE, false);
            }
            for (int i = page * perPage; i < Math.min(list.size(), page * perPage + perPage); i++) {
                JSONObject d = list.get(i);
                JSONObject sp = speciesOf(d.optString("species"));
                boolean picked = d.optInt("id") == breedA || d.optInt("id") == breedB;
                card(c, x, ly, 46, 15.5f, picked ? 0xFFAD1457 : 0xFF1E1B4B);
                card(c, x, ly, 2.2f, 15.5f, rarityColor(sp.optInt("rarity")));
                drawDragonEx(c, x + 10.5f, ly + 8.5f, 5.5f, sp, d.optInt("stage"), false, d);
                text(c, trunc(d.optString("name"), 14) + "  Niv." + d.optInt("level"), x + 18, ly + 5.5f, 3.5f, Color.WHITE, true);
                text(c, trunc(elementName(d.optInt("element"))
                                + (sp.optInt("element2", -1) >= 0 ? "+" + elementName(sp.optInt("element2")) : "")
                                + " • " + sp.optString("rarity_name"), 24), x + 18, ly + 10, 2.9f, 0xFFD8B4FE, false);
                text(c, trunc("👑 " + titlesText(d, 2), 26), x + 18, ly + 14, 2.7f, 0xFFFFD166, false);
                final int id = d.optInt("id");
                touch(x, ly, 46, 15.5f, () -> {
                    if (isA) breedA = breedA == id ? -1 : id;
                    else breedB = breedB == id ? -1 : id;
                    if (breedA >= 0 && breedA == breedB) { if (isA) breedB = -1; else breedA = -1; }
                    breedPreviewKey = "";
                    maybeBreedPreview();
                    invalidate();
                });
                ly += 17;
            }
            float py = y + 27 + 9.5f + 4 + perPage * 17 + 1;
            button(c, x, py, 13, 7, "◀", 0xFF312E81, () -> {
                if (isA) breedPageA = Math.max(0, breedPageA - 1); else breedPageB = Math.max(0, breedPageB - 1);
                invalidate();
            });
            textCenter(c, (page + 1) + "/" + pages + " • " + list.size(), x + 23, py + 5, 3.2f, Color.WHITE, true);
            button(c, x + 33, py, 13, 7, "▶", 0xFF312E81, () -> {
                if (isA) breedPageA = Math.min(pages - 1, breedPageA + 1); else breedPageB = Math.min(pages - 1, breedPageB + 1);
                invalidate();
            });
            return py + 9;
        }
        private float drawBreedPreview(Canvas c, float y) {
            JSONObject a = dragonById(breedA), b = dragonById(breedB);
            if (a == null || b == null) {
                card(c, 3, y, 94, 16, 0xFF263238);
                textCenter(c, "🥚 Choisis deux parents : l'aperçu des bébés, leurs chances,", 50, y + 7, 3.7f, 0xFFD8B4FE, false);
                textCenter(c, "l'incubation et l'XP apparaîtront ici avant de lancer.", 50, y + 12.5f, 3.7f, 0xFFD8B4FE, false);
                return y + 19;
            }
            maybeBreedPreview();
            JSONObject pv = state.optJSONObject("breed_preview");
            boolean fresh = pv != null && pv.optInt("a", -1) == breedA && pv.optInt("b", -1) == breedB
                    && pv.optJSONArray("outcomes") != null && pv.optJSONArray("outcomes").length() > 0;
            text(c, "👶 Bébés possibles" + (fresh ? "" : " (aperçu local, moteur en attente)"), 3, y + 5, 4.8f, Color.WHITE, true);
            y += 8;
            if (fresh) {
                JSONArray outcomes = pv.optJSONArray("outcomes");
                int shown = Math.min(5, outcomes.length());
                float cardW = shown <= 3 ? 30 : 18.2f;
                for (int i = 0; i < shown; i++) {
                    JSONObject o = outcomes.optJSONObject(i); if (o == null) continue;
                    float x = 3 + i * (cardW + 1.2f);
                    JSONObject sp = speciesOf(o.optString("species"));
                    card(c, x, y, cardW, 40, rarityColor(o.optInt("rarity", sp.optInt("rarity"))));
                    card(c, x + 0.7f, y + 0.7f, cardW - 1.4f, 38.6f, 0xFF160A2E);
                    if (sp.has("id")) drawDragonEx(c, x + cardW / 2 - 2, y + 13, shown <= 3 ? 7.2f : 5.1f, sp, 0, false, null);
                    drawEggEx(c, x + cardW - 4.2f, y + 19, 4.4f, o.optInt("element", sp.optInt("element")),
                            o.optInt("rarity", sp.optInt("rarity")),
                            o.optString("egg_pattern").isEmpty() ? eggPatternOf(null, sp) : o.optString("egg_pattern"),
                            sp.optInt("variant"));
                    textCenter(c, trunc(o.optString("name", sp.optString("name")), shown <= 3 ? 18 : 13),
                            x + cardW / 2, y + 24.5f, 3.1f, Color.WHITE, true);
                    textCenter(c, o.optDouble("percent") == Math.floor(o.optDouble("percent"))
                                    ? ((long) o.optDouble("percent")) + " %" : String.format(Locale.FRANCE, "%.1f %%", o.optDouble("percent")),
                            x + cardW / 2, y + 29.5f, 4.2f, 0xFFFFE58A, true);
                    textCenter(c, trunc(o.optString("rarity_name", sp.optString("rarity_name")), 14),
                            x + cardW / 2, y + 34, 2.7f, 0xFFD8B4FE, false);
                    textCenter(c, trunc((o.optString("body_plan_name").isEmpty() ? planNameOf(sp) : o.optString("body_plan_name"))
                                    + " • " + (o.optString("variant_name").isEmpty() ? variantNameOf(sp) : o.optString("variant_name")), 18),
                            x + cardW / 2, y + 37.8f, 2.4f, 0xFF67E8F9, false);
                    bar(c, x + 2, y + 38.8f, cardW - 4, 1.6f, (float) Math.min(1, o.optDouble("percent") / 100.0), 0xFFFFD54F);
                }
                y += 43;
                long incub = pv.optLong("incubation_seconds");
                textCenter(c, "⏳ Incubation " + (incub > 0 ? fmtTime(incub) : "selon l'œuf")
                                + "  •  ⭐ XP +" + pv.optLong("xp_reward")
                                + "  •  Total " + (pv.optDouble("total_percent") == Math.floor(pv.optDouble("total_percent"))
                                    ? ((long) pv.optDouble("total_percent")) : pv.optDouble("total_percent")) + " %",
                        50, y + 5, 3.9f, 0xFFFFE58A, true);
                y += 9;
                // Arbre de vie : compatibilité, lignée, traits hérités.
                card(c, 3, y, 94, 24, 0xFF311B92);
                text(c, "🌳 Compatibilité " + pv.optInt("compatibility") + "% • "
                        + trunc(pv.optString("lineage"), 52), 6, y + 6.5f, 3.8f, Color.WHITE, true);
                bar(c, 6, y + 9, 60, 3, pv.optInt("compatibility") / 100f, 0xFF22D3EE);
                JSONArray traits = pv.optJSONArray("inherited_traits");
                StringBuilder tb = new StringBuilder("Traits hérités possibles : ");
                if (traits != null) for (int i = 0; i < Math.min(4, traits.length()); i++) {
                    JSONObject t = traits.optJSONObject(i);
                    if (t != null) tb.append(t.optString("trait")).append(" ")
                            .append(t.optInt("chance_pct")).append("%  ");
                }
                text(c, trunc(tb.toString(), 74), 6, y + 17.5f, 3.3f, 0xFFFFE58A, false);
                text(c, "Chances des bébés : total exactement 100% (aperçu = tirage réel).", 6, y + 22.5f, 3.1f, 0xFFD8B4FE, false);
                y += 27;
            } else {
                JSONObject spa = speciesOf(a.optString("species")), spb = speciesOf(b.optString("species"));
                JSONObject[] guesses = {spa, spb, spa};
                String[] labels = {"comme Parent 1", "comme Parent 2", "mélange des éléments"};
                int[] pct = {42, 42, 16};
                for (int i = 0; i < 3; i++) {
                    float x = 3 + i * 32;
                    card(c, x, y, 30, 34, 0xFF1E1B4B);
                    drawDragonEx(c, x + 12, y + 12, 7.4f, guesses[i], 0, false, null);
                    drawEggEx(c, x + 24.5f, y + 17, 4.6f, guesses[i].optInt("element"), guesses[i].optInt("rarity"),
                            eggPatternOf(null, guesses[i]), guesses[i].optInt("variant"));
                    textCenter(c, trunc(guesses[i].optString("name"), 16), x + 15, y + 23, 3.2f, Color.WHITE, true);
                    textCenter(c, "≈ " + pct[i] + " % • " + labels[i], x + 15, y + 28.5f, 2.9f, 0xFFFFE58A, false);
                    textCenter(c, trunc(planNameOf(guesses[i]), 18), x + 15, y + 32.5f, 2.6f, 0xFF67E8F9, false);
                }
                y += 37;
                textCenter(c, "⏳ Incubation et XP exactes : fournies par le moteur à l'aperçu.", 50, y + 5, 3.6f, 0xFFD8B4FE, false);
                y += 9;
            }
            button(c, 15, y, 70, 11, "💞 Lancer la reproduction (100 🪙)", 0xFFAD1457,
                    () -> command("breed_start", extra("a", breedA, "b", breedB), true));
            return y + 15;
        }
        private float drawBreed(Canvas c, float y) {
            y = drawEggsTabs15(c, y);
            anchor46("Élevage", y); text(c, "💞 Élevage — les deux parents d'abord", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            JSONObject topA = dragonById(breedA), topB = dragonById(breedB);
            card(c, 3, y, 44, 30, 0xFF4A2C5A); card(c, 53, y, 44, 30, 0xFF263238);
            if (topA != null) { drawDragonEx(c, 25, y + 13, 10, speciesOf(topA.optString("species")), topA.optInt("stage"), false, topA);
                textCenter(c, trunc("Parent 1 : " + topA.optString("name"), 28), 25, y + 26, 3.6f, Color.WHITE, true); }
            else textCenter(c, "Parent 1 : choisis ci-dessous", 25, y + 16, 3.8f, Color.WHITE, true);
            textCenter(c, "💞", 50, y + 17, 6, Color.WHITE, true);
            if (topB != null) { drawDragonEx(c, 75, y + 13, 10, speciesOf(topB.optString("species")), topB.optInt("stage"), true, topB);
                textCenter(c, trunc("Parent 2 : " + topB.optString("name"), 28), 75, y + 26, 3.6f, Color.WHITE, true); }
            else textCenter(c, "Parent 2 : choisis ci-dessous", 75, y + 16, 3.8f, Color.WHITE, true);
            y += 33;
            button(c, 3, y, 44, 9, "🐉 Choisir le parent A précis", 0xFF3949AB,
                    () -> openPick44("breed_a", SCR_BREED));
            button(c, 53, y, 44, 9, "🐉 Choisir le parent B précis", 0xFF6D28D9,
                    () -> openPick44("breed_b", SCR_BREED));
            y += 11;
            button(c, 3, y, 23, 10, "👶 Résultats possibles", breedShowResults ? 0xFFAD1457 : 0xFF312E81,
                    () -> { breedShowResults = !breedShowResults; invalidate(); });
            button(c, 27, y, 16, 10, "↻ Relancer", 0xFFEF6C00,
                    () -> command("breed_relaunch15", null, true));
            button(c, 44, y, 27, 10, "📖 Index des combinaisons", breedShowCatalog ? 0xFFAD1457 : 0xFF0891B2,
                    () -> { breedShowCatalog = !breedShowCatalog; invalidate(); });
            button(c, 72, y, 25, 10, "🎉 Événements & chances", 0xFF6A1B9A,
                    () -> { breedShowCatalog = true; invalidate(); });
            y += 13;
            if (breedShowResults) y = drawBreedPreview(c, y);
            if (breedShowCatalog) {
                JSONObject cat = state.optJSONObject("breed_catalog15");
                text(c, "📖 Toutes les combinaisons par éléments • relances " + (cat == null ? 0 : cat.optLong("relaunch_count")),
                        3, y + 5, 4.4f, Color.WHITE, true); y += 8;
                if (cat != null) {
                    JSONArray combos = cat.optJSONArray("combos");
                    if (combos != null) for (int i = 0; i < combos.length(); i++) {
                        JSONObject co = combos.optJSONObject(i); if (co == null) continue;
                        float x = 3 + (i % 2) * 48;
                        if (i % 2 == 0 && i > 0) y += 13;
                        card(c, x, y, 46, 11, co.optInt("event_bonus_pct") > 0 ? 0xFF6A1B9A : 0xFF17082E);
                        text(c, trunc(co.optString("label") + " → " + co.optString("required"), 34),
                                x + 3, y + 5, 3.3f, Color.WHITE, true);
                        text(c, "commun " + co.optInt("common_pct") + "% • rare " + co.optInt("rare_pct")
                                + "% • événement +" + co.optInt("event_bonus_pct") + "%",
                                x + 3, y + 9.5f, 3.0f, 0xFFFFE58A, false);
                        if (i == combos.length() - 1) y += 13;
                    }
                    JSONArray evs = cat.optJSONArray("events");
                    if (evs != null) for (int i = 0; i < evs.length(); i++) {
                        JSONObject ev = evs.optJSONObject(i); if (ev == null) continue;
                        text(c, trunc("🎉 " + ev.optString("name") + " : il faut " + ev.optString("desc")
                                + " • bonus " + ev.optInt("bonus_pct") + "%", 76), 3, y + 4, 3.4f, 0xFFFFD166, true);
                        y += 6.5f;
                    }
                }
                y += 3;
            }
            anchor46("Nurserie", y); text(c, "🥚 Nurserie — œufs en incubation", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            JSONArray eggs = arr("eggs");
            if (eggs.length() == 0) {
                textCenter(c, "Aucun œuf. Reproduis deux dragons jeunes ou adultes !", 50, y + 6, 4, 0xFFD8B4FE, false);
                y += 12;
            }
            for (int i = 0; i < eggs.length(); i++) {
                JSONObject egg = eggs.optJSONObject(i);
                if (egg == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 36;
                card(c, x, y, 46, 34, 0xFF1E1B4B);
                drawEggObj(c, x + 23, y + 11, 9, egg);
                long readyIn = egg.optLong("ready_in");
                JSONObject eggSp = speciesOf(egg.optString("species"));
                textCenter(c, "Œuf " + elementName(egg.optInt("element"))
                                + (egg.optString("variant_name").isEmpty() ? "" : " • " + egg.optString("variant_name")),
                        x + 23, y + 20, 3.8f, Color.WHITE, true);
                if (egg.optLong("xp_reward") > 0 || eggSp.has("id"))
                    textCenter(c, trunc((eggSp.has("id") ? planNameOf(eggSp) + " • " : "")
                                    + (egg.optLong("xp_reward") > 0 ? "⭐ XP +" + egg.optLong("xp_reward") : ""), 30),
                            x + 23, y + 24.2f, 2.8f, 0xFFFFE58A, false);
                if (egg.optInt("generation") > 0)
                    textCenter(c, "🌳 Génération " + egg.optInt("generation")
                                    + (egg.optJSONArray("inherited_traits") != null
                                       && egg.optJSONArray("inherited_traits").length() > 0
                                       ? " • " + trunc(egg.optJSONArray("inherited_traits").optString(0), 18) : ""),
                            x + 23, y + 24.2f, 2.7f, 0xFF67E8F9, false);
                final int eggId = egg.optInt("id");
                if (readyIn <= 0) {
                    JSONArray compat = egg.optJSONArray("habitat_compatible");
                    int e0 = compat == null ? egg.optInt("element") : compat.optInt(0);
                    int e1 = compat != null && compat.length() > 1 ? compat.optInt(1) : -1;
                    button(c, x + 2, y + 26.5f, e1 >= 0 ? 20 : 28, 6.5f,
                            "🐣→" + elementName(e0), 0xFF7C3AED, () -> hatchEgg(eggId, e0));
                    if (e1 >= 0) button(c, x + 23, y + 26.5f, 20, 6.5f,
                            "🐣→" + elementName(e1), 0xFF0891B2, () -> hatchEgg(eggId, e1));
                    else button(c, x + 31, y + 26.5f, 13, 6.5f, "Réserve", 0xFF312E81,
                            () -> hatchEgg(eggId, -1));
                } else {
                    button(c, x + 5, y + 27f, 36, 5.5f,
                            "⏳ " + fmtTime(readyIn) + " (💎 accélérer)", 0xFFEF6C00,
                            () -> command("egg_hatch", extra("egg_id", eggId, "speedup", true), true));
                }
                if (i == eggs.length() - 1) y += 36;
            }
            y += 4;
            anchor46("Choisir / changer", y); text(c, "💞 Choisir / changer les parents (100 🪙)", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            JSONObject breed = state.optJSONObject("breed");
            if (breed != null && breed.optInt("a") >= 0) {
                JSONObject a = dragonById(breed.optInt("a"));
                JSONObject b = dragonById(breed.optInt("b"));
                card(c, 3, y, 94, 30, 0xFF4A2C5A);
                if (a != null) drawDragonEx(c, 22, y + 14, 10, speciesOf(a.optString("species")), a.optInt("stage"), false, a);
                textCenter(c, "💞", 50, y + 15, 7, Color.WHITE, true);
                if (b != null) drawDragonEx(c, 78, y + 14, 10, speciesOf(b.optString("species")), b.optInt("stage"), true, b);
                long readyIn = breed.optLong("ready_in");
                button(c, 20, y + 22, 60, 7.5f,
                        readyIn <= 0 ? "🥚 Récupérer l'œuf !" : "⏳ Œuf dans " + fmtTime(readyIn) + " (💎 accélérer)",
                        readyIn <= 0 ? 0xFF7C3AED : 0xFF8E24AA,
                        () -> command("breed_claim", extra("speedup", readyIn > 0), true));
                y += 34;
            } else {
                float colY = y;
                float endA = drawBreedColumn(c, 2, colY, true);
                float endB = drawBreedColumn(c, 52, colY, false);
                y = Math.max(endA, endB) + 2;
                y = drawBreedPreview(c, y);
            }
            // Suggestions de couples + généalogie des parents choisis + historique.
            JSONArray sugg = arr("breed_suggestions");
            if (sugg.length() > 0) {
                anchor46("Couples conseillés", y); text(c, "💡 Couples conseillés (compatibilité)", 3, y + 5, 4.6f, Color.WHITE, true); y += 9;
                for (int i = 0; i < Math.min(4, sugg.length()); i++) {
                    JSONObject sg = sugg.optJSONObject(i); if (sg == null) continue;
                    final int sa = sg.optInt("a"), sb = sg.optInt("b");
                    card(c, 3, y, 94, 13, 0xFF17082E);
                    text(c, trunc(sg.optString("a_name") + " × " + sg.optString("b_name")
                            + " • " + sg.optInt("score") + "% • " + sg.optString("reason")
                            + " • bébé gén." + sg.optInt("generation"), 64), 6, y + 8.5f, 3.5f, Color.WHITE, false);
                    button(c, 78, y + 2.5f, 17, 8, "Choisir", 0xFFAD1457,
                            () -> { breedA = sa; breedB = sb; breedPreviewKey = ""; scroll = 0; invalidate(); });
                    y += 15;
                }
            }
            JSONObject pa = dragonById(breedA), pb = dragonById(breedB);
            if (pa != null || pb != null) {
                anchor46("Arbre de vie des p", y); text(c, "🌳 Arbre de vie des parents", 3, y + 5, 4.6f, Color.WHITE, true); y += 9;
                JSONObject[] parents = {pa, pb};
                for (int i = 0; i < 2; i++) {
                    JSONObject d = parents[i]; if (d == null) continue;
                    float x = i == 0 ? 3 : 51;
                    card(c, x, y, 46, 26, 0xFF263238);
                    text(c, trunc(d.optString("name") + " • gén." + d.optInt("generation"), 26), x + 3, y + 6, 3.7f, Color.WHITE, true);
                    JSONArray gp = d.optJSONArray("parents");
                    StringBuilder line = new StringBuilder("Parents : ");
                    if (gp == null || gp.length() == 0) line.append("fondateur");
                    else for (int k = 0; k < gp.length(); k++) {
                        JSONObject o = gp.optJSONObject(k);
                        if (o != null) line.append(o.optString("name")).append(k + 1 < gp.length() ? " × " : "");
                    }
                    text(c, trunc(line.toString(), 34), x + 3, y + 11.5f, 3.1f, 0xFFD8B4FE, false);
                    JSONArray gg = d.optJSONArray("grandparents");
                    text(c, "Grands-parents : " + (gg == null ? 0 : gg.length())
                            + " • Descendants : " + (d.optJSONArray("children") == null ? 0 : d.optJSONArray("children").length()),
                            x + 3, y + 16.5f, 3.1f, 0xFFFFE58A, false);
                    JSONArray tr = d.optJSONArray("inherited_traits");
                    text(c, trunc("Traits : " + (tr == null || tr.length() == 0 ? "—" : tr.optString(0)), 34),
                            x + 3, y + 21.5f, 3.1f, 0xFF67E8F9, false);
                }
                y += 29;
            }
            JSONArray hist = arr("breed_history");
            if (hist.length() > 0) {
                anchor46("Historique des œuf", y); text(c, "📜 Historique des œufs de lignée", 3, y + 5, 4.6f, Color.WHITE, true); y += 9;
                for (int i = Math.max(0, hist.length() - 5); i < hist.length(); i++) {
                    text(c, trunc("• " + hist.optString(i), 70), 3, y + 4, 3.3f, 0xFFD8B4FE, false); y += 6;
                }
            }
            return y;
        }



        private float drawMode26(Canvas c, float y) {
            String[] tabs={"🏡 Village","🏙️ Ville","⚔️ Arène","👹 Boss","⭐ Idle","🌍 MMO","🏰 Raid","🏆 Ligues"};
            text(c,mode26Title(),3,y+5,5.0f,Color.WHITE,true); y+=8;
            for(int i=0;i<tabs.length;i++){final int m=i;
                button(c,2+i*12.1f,y,11.4f,8,tabs[i],mode26==i?0xFFAD1457:0xFF17082E,()->openMode26(m));}
            y+=10;
            // 28.0 épuré : pas de bannière chargée, le mode commence tout de suite.
            if(mode26==0){
                String[] villages={"Village Émeraude de Lina","Sanctuaire Soleil de Milo","Port Lune de Sana","Jardin Engrenages de Theo"};
                String[] seasons={"Printemps des feuilles","Été céleste","Automne magma","Hiver abyssal"};
                int likes=prefs.getInt("social26_likes",89), today=prefs.getInt("social26_today",9), total=prefs.getInt("social26_total",125);
                card(c,3,y,94,18,0xFF17082E);
                text(c,"☀ "+seasons[(int)((System.currentTimeMillis()/86400000L)%4)]+" • Jour éternel actif",6,y+6,4.0f,0xFFFFE58A,true);
                text(c,"❤️ "+likes+"   Aujourd'hui "+today+"   Total visites "+total+"   •   "+villages[Math.floorMod(social26Index,4)],6,y+12,3.6f,Color.WHITE,false);
                text(c,"Livre d'or : « Ton sanctuaire dragon est magnifique ! » — dresseur simulé",6,y+16.5f,3.2f,0xFFD8B4FE,false); y+=21;
                for(int i=0;i<4;i++){drawRaidAsset25(c,"buildings",i*3,3+i*24,y,22,15);
                    textCenterFit(c,villages[i],14+i*24,y+18,2.8f,Color.WHITE,true,22);}
                y+=21;
                button(c,3,y,22,10,"👀 Visiter",0xFF6D28D9,()->{command("visit16_kingdom",null,true);});
                button(c,27,y,22,10,"❤️ J'aime",0xFFAD1457,()->{prefs.edit().putInt("social26_likes",likes+1).putInt("social26_today",today+1).putInt("social26_total",total+1).apply();command("bot_gift",null,true);invalidate();});
                button(c,51,y,22,10,"📖 Livre d'or",0xFF312E81,()->{social26Index++;command("bot_chat",null,true);invalidate();});
                button(c,75,y,22,10,"🎲 Aléatoire",0xFFEF6C00,()->{social26Index+=(int)(Math.random()*4)+1;invalidate();}); y+=13;
                button(c,3,y,30,10,"▶ Jouer village 32",0xFF2E7D32,()->openPlay32("village_social32"));
                button(c,35,y,30,10,"👥 Amis simulés",0xFF17082E,()->{worldTab=1;goScreen(SCR_WORLD,"Amis et dresseurs","Profils, decks et progression simulés…","👥");});
                button(c,67,y,30,10,"🏡 Mon village 3D",0xFF7C3AED,()->goScreen(SCR_WORLD3D,"Mon village","Base Leaf en vraie 3D…","🏡")); y+=13;
            } else if(mode26==1){
                card(c,3,y,94,17,0xFF17082E);
                text(c,"🏙️ Ville vivante — héros, habitants et pets circulent entre les bâtiments",6,y+6,4.0f,0xFFFFE58A,true);
                text(c,"🪙 "+compactNum(state.optLong("gold"))+"  💎 "+compactNum(state.optLong("gems"))+"  🍖 "+compactNum(state.optLong("food"))+"  🔮 "+compactNum(state.optLong("orbs"))+"  •  Événement : Fête des Engrenages",6,y+12,3.6f,Color.WHITE,false);
                text(c,"Quête du jour : aide 3 habitants, collecte les ressources, parle au forgeron.",6,y+16,3.3f,0xFFD8B4FE,false); y+=20;
                String[] npc={"Forgeron","Marchande","Garde","Alchimiste","Dresseuse","Maire"};
                for(int i=0;i<6;i++){drawRaidAsset25(c,"buildings",i*2,3+i*15.7f,y,14.5f,14);
                    drawRaidAsset25(c,"pets_hd",(i*5+2)%32,5+i*15.7f,y+8,10,9);
                    textCenterFit(c,npc[i],10.2f+i*15.7f,y+17.5f,2.7f,Color.WHITE,true,14);}
                y+=21;
                button(c,3,y,22,10,"▶ Jouer ville 32",0xFF2E7D32,()->openPlay32("village_vivant32"));
                button(c,27,y,22,10,"🎁 Collecter",0xFFEF6C00,()->command("village_collect",null,true));
                button(c,51,y,22,10,"📜 Quête",0xFF6D28D9,()->command("quest_claim",null,true));
                button(c,75,y,22,10,"🏰 Entrer ville 3D",0xFF312E81,()->goScreen(SCR_WORLD3D,"Ville vivante","Bâtiments et habitants en 3D…","🏙️")); y+=13;
            } else if(mode26==2){
                text(c,"⚔️ Arène pets 3 contre 3 — compétences, ultimes et classement",3,y+5,4.4f,0xFFFFE58A,true); y+=8;
                for(int i=0;i<3;i++){drawRaidAsset25(c,"pets_hd",i*7+1,5+i*18,y,16,17);
                    drawRaidAsset25(c,"cards",i*5,62+i*12,y,10,17);
                    textCenter(c,"PV "+(82-i*13)+"%",13+i*18,y+20,2.8f,0xFF86EFAC,true);}
                textCenter(c,"VS",55,y+10,5.0f,0xFFFFD54F,true); y+=24;
                button(c,3,y,30,11,"⚔️ Lancer 3v3",0xFFB91C1C,()->command("battle_start",extra("mode","arene","level",0),true));
                button(c,35,y,30,11,"🃏 Arène cartes 32",0xFF6D28D9,()->openMode26(2));
                button(c,67,y,30,11,"👥 Équipe",0xFF312E81,()->goScreen(SCR_TEAM,"Équipe 3v3","Choisis tes pets et compétences…","⚔️")); y+=14;
            } else if(mode26==3){
                JSONObject k16=state.optJSONObject("kingdom16"); JSONObject boss=k16==null?null:k16.optJSONObject("boss");
                int hp=boss==null?7411990:boss.optInt("hp",7411990), max=boss==null?7687999:Math.max(1,boss.optInt("max_hp",7687999));
                text(c,"👹 BOSS EN VAGUES — Vague "+boss26Wave+"/20",3,y+5,5.0f,0xFFFFE58A,true); y+=8;
                drawRaidAsset25(c,"pets_hd",19,28,y,44,27); y+=29;
                bar(c,3,y,94,7,Math.max(0.03f,(float)hp/max),0xFFDC2626);
                textCenterFit(c,compactNum(hp)+" / "+compactNum(max)+" PV • x"+(20-boss26Wave+1),50,y+5.2f,3.4f,Color.WHITE,true,90); y+=10;
                String[] rank={"1. Toi — 673,7K dégâts","2. Lina — 398,4K","3. Milo — 135,1K"};
                for(int i=0;i<3;i++){card(c,3,y,94,7,0xFF17082E);text(c,rank[i],6,y+5,3.4f,Color.WHITE,i==0);y+=8.5f;}
                button(c,3,y,30,11,"▶ Jouer boss 32",0xFF2E7D32,()->openPlay32("boss32"));
                button(c,35,y,30,11,"💥 Attaquer",0xFFB91C1C,()->command("boss16_attack",null,true));
                button(c,67,y,30,11,"🌊 Vague suivante",0xFFEF6C00,()->{boss26Wave=boss26Wave%20+1;command("defense_wave",null,true);invalidate();}); y+=14;
            } else if(mode26==4){
                JSONObject idle=state.optJSONObject("idle14");
                text(c,"⭐ Campagne idle héros — tes héros avancent, tu déclenches les compétences",3,y+5,4.3f,0xFFFFE58A,true); y+=8;
                for(int i=0;i<4;i++){drawRaidAsset25(c,"cards",i*4+1,4+i*24,y,21,20);
                    textCenterFit(c,"Héros "+(i+1)+" • Ultime prêt",14.5f+i*24,y+23.5f,2.8f,Color.WHITE,true,22);}
                y+=27;
                card(c,3,y,94,13,0xFF17082E);
                text(c,"Stage "+(idle==null?1:idle.optInt("stage",1))+" • Vague "+(idle==null?1:idle.optInt("wave",1))+"/5 • Coffre hors ligne plafonné 12 h • Prestige sans perdre tes pets",6,y+8,3.5f,Color.WHITE,false); y+=16;
                button(c,3,y,22,11,"▶ Jouer idle 32",0xFF2E7D32,()->openPlay32("campagne32"));
                button(c,27,y,22,11,"⚔️ Combattre",0xFFB91C1C,()->command("idle_fight",null,true));
                button(c,51,y,22,11,"🤖 Auto",0xFF6D28D9,()->command("idle_auto",null,true));
                button(c,75,y,22,11,"🎁 Coffre",0xFFEF6C00,()->command("offline_claim",null,true)); y+=14;
            } else if(mode26==5){
                card(c,3,y,58,30,0xFF17082E);
                text(c,"🗺️ Minimap — Ville de Cristal",6,y+6,3.8f,0xFFFFE58A,true);
                for(int i=0;i<9;i++){paint.setColor(i==4?0xFFFFD54F:0xFF22D3EE);
                    c.drawCircle((12+(i%3)*18)*u(),(y+13+(i/3)*7)*u(),1.5f*u(),paint);}
                text(c,"! Quête principale   ⚔️ Arène   🌀 Portail",6,y+29,3.0f,Color.WHITE,false);
                drawRaidAsset25(c,"buildings",8,64,y,15,15); drawRaidAsset25(c,"pets_hd",12,81,y,15,15);
                textCenterFit(c,prefs.getBoolean("mount26",false)?"🐉 Monture active":"🐉 Monture prête",88,y+18,2.8f,Color.WHITE,true,18);
                y+=34;
                String[] chat={"Aria : on farme le boss ?","Ranger : j'arrive au portail !","Système : événement dans 10 min"};
                card(c,3,y,94,15,0xE605030D);
                text(c,"💬 Chat simulé hors ligne — "+chat[Math.floorMod(mmo26Chat,3)],6,y+6,3.4f,Color.WHITE,false);
                text(c,"Quête : parle à l'Ancienne du village • Récompense 500 XP + 1 200 or",6,y+12,3.3f,0xFFD8B4FE,false); y+=18;
                button(c,3,y,22,11,"▶ Jouer MMO 32",0xFF2E7D32,()->openPlay32("mmo32"));
                button(c,27,y,22,11,"🌀 Portail",0xFF6D28D9,()->goScreen(SCR_EXPLORE,"Monde MMO","Exploration, pets sauvages et capture…","🌍"));
                button(c,51,y,22,11,"🐉 Monture",0xFFEF6C00,()->{prefs.edit().putBoolean("mount26",!prefs.getBoolean("mount26",false)).apply();invalidate();});
                button(c,75,y,22,11,"💬 Parler",0xFF312E81,()->{mmo26Chat++;command("bot_chat",null,true);invalidate();}); y+=14;
            } else if(mode26==7){
                JSONObject raid=state.optJSONObject("raid25");
                String[] leagues={"Bronze","Argent","Or","Cristal","Maître","Champion","Titan Leaf"};
                int pts=raid==null?0:raid.optInt("league_points");
                text(c,"🏆 Ligues — divisions, bonus de butin et promotion",3,y+5,4.6f,0xFFFFE58A,true); y+=8;
                for(int i=0;i<leagues.length;i++){float x=3+i*13.4f;
                    drawRaidAsset25(c,"effects",i==6?11:9,x,y,12,13);
                    textCenterFit(c,leagues[i],x+6,y+16.5f,2.6f,i==6?0xFFFFD54F:Color.WHITE,true,13);
                    textCenterFit(c,(400+i*600)+" 🏆",x+6,y+20,2.4f,0xFFD8B4FE,false,13);}
                y+=24;
                card(c,3,y,94,13,0xFF17082E);
                text(c,"Ta ligue : "+(raid==null?"Bronze Leaf":raid.optString("league","Bronze Leaf"))+" • "+pts+" pts • Bonus butin jusqu'à +"+(10+Math.min(90,pts/40))+"%",6,y+8,3.6f,Color.WHITE,false); y+=16;
                text(c,"⚔️ Guerre de clan — carte des bases, étoiles et attaques restantes",3,y+5,4.3f,0xFFFFE58A,true); y+=8;
                for(int i=0;i<6;i++){float x=4+(i%3)*32, yy=y+(i/3)*17;
                    drawRaidAsset25(c,"buildings",i*2,x,yy,28,13);
                    textCenterFit(c,(i<3?"★":"☆")+" Base "+(i+1)+" • "+(i%3)+"/3 étoiles",x+14,yy+16,2.7f,Color.WHITE,true,29);}
                y+=37;
                button(c,3,y,22,11,"🔭 Scout",0xFF312E81,()->{raidScope="guild";goScreen(SCR_RAID25,"Guerre de clan","Scout une base ennemie…","🔭");});
                button(c,27,y,22,11,"⚔️ Attaquer",0xFFB91C1C,()->command("clan_war15",null,true));
                button(c,51,y,22,11,"▶️ Replay",0xFF6D28D9,()->{raidScope="guild";goScreen(SCR_RAID25,"Replays de guerre","Journal et replays persistants…","▶️");});
                button(c,75,y,22,11,"🏆 Promotion",0xFFEF6C00,()->{promotion26Until=System.currentTimeMillis()+4200;command("league_claim15",null,true);invalidate();}); y+=14;
                if(System.currentTimeMillis()<promotion26Until){
                    card(c,18,y,64,30,0xF217082E); drawRaidAsset25(c,"effects",11,42,y+1,16,14);
                    textCenterFit(c,"🏆 PROMOTION !",50,y+20,5.2f,0xFFFFE58A,true,60);
                    textCenterFit(c,"Nouvelle division • bonus de butin augmenté",50,y+26,3.2f,Color.WHITE,false,60); y+=33;
                }
            } else {
                button(c,3,y,94,14,"🏰 Entrer dans le raid royaume ennemi",0xFFB91C1C,()->openMode26(6)); y+=17;
            }
            return y;
        }

        private void drawRaidAsset25(Canvas c, String group, int index, float x, float y, float w, float h) {
            // 34.0 : sprites IA anime détourés en priorité partout (raid, cartes, effets).
            anime34.setContext(getContext());
            Bitmap bmp = null;
            if ("pets_hd".equals(group)) bmp = anime34.bitmap("pets", index);
            else if ("buildings".equals(group)) bmp = anime34.bitmap("buildings", index);
            else if ("cards".equals(group)) bmp = anime34.bitmap("icons", index);
            else if ("effects".equals(group)) bmp = anime34.bitmap("icons", 8 + Math.floorMod(index, 8));
            if (bmp == null) bmp = raidAssets == null ? null : raidAssets.bitmap(group, index, Math.max(256, (int)(w * 18)));
            if (bmp == null) {
                card(c, x, y, w, h, 0xFF2A1450);
                textCenter(c, "🐉", x + w / 2, y + h / 2 + 2, 6, 0xFFFFD54F, true);
                return;
            }
            boolean cutout = !"biomes".equals(group) && !"effects".equals(group);
            float scale = cutout ? Math.min(w / bmp.getWidth(), h / bmp.getHeight())
                    : Math.max(w / bmp.getWidth(), h / bmp.getHeight());
            float dw = bmp.getWidth() * scale, dh = bmp.getHeight() * scale;
            c.save(); c.clipRect(x * u(), y * u(), (x + w) * u(), (y + h) * u());
            c.drawBitmap(bmp, null, new RectF((x + (w - dw) / 2) * u(), (y + (h - dh) / 2) * u(),
                    (x + (w + dw) / 2) * u(), (y + (h + dh) / 2) * u()), paint);
            c.restore();
            // 28.0 : aucun cadre doré autour des pets/bâtiments détourés (background eraser).
        }


        // ===== 28.0 Mon royaume + Visiter les royaumes des autres (scout) =====
        private float drawKingdoms28(Canvas c, float y) {
            JSONObject raid = state.optJSONObject("raid25"); if (raid == null) raid = new JSONObject();
            anchor46("Mon royaume", y); text(c, "🏰 Mon royaume", 3, y + 5, 5.2f, Color.WHITE, true); y += 8;
            card(c, 3, y, 94, 24, 0xCC17082E);
            drawRaidAsset25(c, "buildings", 0, 5, y + 1, 24, 22);
            drawRaidAsset25(c, "pets_hd", 4, 31, y + 2, 20, 20);
            text(c, state.optString("profile", "Royaume") + " • Niv." + state.optInt("player_level"),
                    54, y + 8, 4.2f, 0xFFFFE58A, true);
            text(c, "🪙 " + compactNum(state.optLong("gold")) + "   💎 " + compactNum(state.optLong("gems"))
                    + "   🏆 " + raid.optString("league", "Bronze Leaf"), 54, y + 14, 3.5f, Color.WHITE, false);
            button(c, 54, y + 16, 40, 7, "Entrer dans mon royaume 3D", 0xFF2E7D32,
                    () -> goScreen(SCR_WORLD3D, "Mon royaume", "Ton royaume en 3D…", "🏰"));
            y += 28;
            anchor46("Royaumes des autre", y); text(c, "👀 Royaumes des autres dresseurs — visite et scout", 3, y + 5, 5.0f, Color.WHITE, true); y += 8;
            text(c, "Chaque base est différente : disposition, murs, tours, ressources, héros et pets gardiens.",
                    3, y + 4, 3.3f, 0xFFD8B4FE, false); y += 8;
            JSONArray targets = raid.optJSONArray("targets");
            if (targets == null || targets.length() == 0) {
                text(c, "Aucun royaume à visiter pour l'instant.", 3, y + 5, 3.6f, Color.WHITE, false);
                return y + 10;
            }
            if (visit28Target == null) visit28Target = targets.optJSONObject(0);
            for (int i = 0; i < Math.min(8, targets.length()); i++) {
                JSONObject t = targets.optJSONObject(i); if (t == null) continue;
                float x = 3 + (i % 2) * 48;
                if (i % 2 == 0 && i > 0) y += 30;
                boolean sel = visit28Target != null && t.optString("name").equals(visit28Target.optString("name"));
                card(c, x, y, 46, 28, sel ? 0xE61E3A5F : 0xCC17082E);
                drawRaidAsset25(c, "buildings", Math.floorMod(t.optInt("layout", i) * 3 + i, 12), x + 1, y + 1, 16, 17);
                drawRaidAsset25(c, "pets_hd", Math.floorMod(t.optInt("seed", i) + i * 5, 32), x + 15, y + 6, 13, 13);
                text(c, trunc(t.optString("name"), 24), x + 29, y + 6, 3.6f, Color.WHITE, true);
                text(c, "Niv." + t.optInt("level") + " • " + trunc(t.optString("guild"), 18), x + 29, y + 11, 3.0f, 0xFFD8B4FE, false);
                text(c, trunc(t.optString("layout_name", "Base"), 24), x + 29, y + 15.5f, 3.0f, 0xFF67E8F9, false);
                text(c, "🧱" + t.optInt("walls") + " 🗼" + t.optInt("towers") + " 👑" + t.optInt("heroes")
                        + " 🐉" + t.optInt("pets") + " • Butin " + t.optInt("loot_gold") + " or",
                        x + 2, y + 23.5f, 3.1f, 0xFFFFE58A, false);
                final JSONObject target = t;
                button(c, x + 29, y + 18, 8.5f, 7.5f, "👀", 0xFF1565C0,
                        () -> { visit28Target = target; invalidate(); });
                button(c, x + 38.5f, y + 18, 6.5f, 7.5f, "🔭", 0xFF312E81,
                        () -> { visit28Target = target;
                                toastMsg = "Scout " + target.optString("name") + " : défense "
                                        + target.optInt("defense_power") + ", murs " + target.optInt("walls")
                                        + ", tours " + target.optInt("towers");
                                toastUntil = System.currentTimeMillis() + 4200; invalidate(); });
                touch(x, y, 28, 28, () -> { visit28Target = target; invalidate(); });
            }
            y += 33;
            // Aperçu scout de la base visitée : bâtiments détourés posés au sol.
            JSONObject t = visit28Target;
            text(c, "🔭 Scout : " + t.optString("name") + " — " + t.optString("layout_name", "base ennemie"),
                    3, y + 5, 4.6f, 0xFFFFE58A, true); y += 8;
            // Sol réel de la base scoutée (pas un fond biome générique).
            card(c, 3, y, 94, 34, 0xFF1B4D3E);
            paint.setColor(0x3322C55E);
            for (int i = 0; i < 5; i++)
                c.drawOval(new RectF((8 + i * 18) * u(), (y + 4 + (i % 2) * 13) * u(),
                        (28 + i * 18) * u(), (y + 17 + (i % 2) * 13) * u()), paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(2f, 0.45f * u()));
            paint.setColor(0xCC8D6E63);
            c.drawOval(new RectF(7 * u(), (y + 2) * u(), 93 * u(), (y + 32) * u()), paint);
            paint.setStyle(Paint.Style.FILL);
            int layout = Math.floorMod(t.optInt("layout", 0), 4);
            float[][] spots = {{42,2},{18,6},{66,6},{30,13},{54,13},{8,16},{76,16},{42,19}};
            for (int i = 0; i < spots.length; i++) {
                float sx = spots[i][0] + (layout == 1 ? (i % 2 == 0 ? -4 : 4) : layout == 2 ? (i - 4) * 1.2f : 0);
                drawRaidAsset25(c, "buildings", i == 0 ? 0 : Math.floorMod(i * 2 + layout, 12),
                        3 + sx, y + spots[i][1], i == 0 ? 17 : 13, i == 0 ? 16 : 12);
            }
            for (int i = 0; i < 3; i++)
                drawRaidAsset25(c, "pets_hd", Math.floorMod(t.optInt("seed", 0) + i * 7, 32),
                        16 + i * 26, y + 23, 12, 11);
            y += 37;
            text(c, "Défense " + t.optInt("defense_power") + " • Murs " + t.optInt("walls")
                    + " • Tours " + t.optInt("towers") + " • Héros " + t.optInt("heroes")
                    + " • Pets " + t.optInt("pets") + " • Butin " + t.optInt("loot_gold") + " or, "
                    + t.optInt("loot_gems") + " gemmes, " + t.optInt("loot_fragments") + " fragments",
                    3, y + 4, 3.3f, Color.WHITE, false); y += 8;
            final JSONObject target = t;
            button(c, 3, y, 30, 10, "👀 Visiter", 0xFF1565C0,
                    () -> { visit28Target = target;
                            toastMsg = "Visite de " + target.optString("name") + " — base, héros et pets gardiens ci-dessus";
                            toastUntil = System.currentTimeMillis() + 3600; invalidate(); });
            button(c, 35, y, 30, 10, "🔭 Scout", 0xFF312E81,
                    () -> { visit28Target = target;
                            toastMsg = "Scout : " + target.optString("layout_name") + ", murs " + target.optInt("walls")
                                    + ", tours " + target.optInt("towers") + ", héros " + target.optInt("heroes")
                                    + ", pets " + target.optInt("pets") + ", défense " + target.optInt("defense_power");
                            toastUntil = System.currentTimeMillis() + 4600; invalidate(); });
            button(c, 67, y, 30, 10, "⚔️ Attaquer", 0xFFB91C1C,
                    () -> startRaid25(target, target.optBoolean("revenge") ? "revenge" : "world"));
            y += 13;
            button(c, 25, y, 50, 9, "🏰 Retour à mon royaume", 0xFF2E7D32,
                    () -> goScreen(SCR_WORLD3D, "Mon royaume", "Ton royaume en 3D…", "🏰"));
            return y + 13;
        }

        // ===== 28.0 raid lisible : bâtiments et pets détourés posés dans la base =====
        private int raidBuildingArt28(int kind, String name) {
            if (kind == 0) return 0; if (kind == 7) return 1;
            if (kind == 1) return name != null && name.contains("Magma") ? 3 : 2;
            if (kind == 2) return name != null && name.contains("Mine") ? 6 : 5;
            if (kind == 3) return 9; if (kind == 4) return 7;
            if (kind == 5) return 10; if (kind == 6) return 8; return 6;
        }
        // 30 : filament3D=true -> sol+pets GLB par RaidFilamentView, ici
        // seulement bâtiments/murs sprites posés au sol, barres de vie et
        // pets non-3D (surplus >12, GLB absent, chargement) en sprite détouré.
        private void drawRaidSprites28(Canvas c, boolean filament3D) {
            if (raidBattle == null || (!filament3D && raid3DView == null)) return;
            // 38 tri par profondeur caméra réelle (NDC z décroissant = loin
            // d'abord) : correct sous tous les angles d'orbite 360°, là où le
            // tri par z monde se trompait dès qu'on tournait la carte.
            java.util.List<Object[]> items = new java.util.ArrayList<>();
            for (Raid25.Building b : raidBattle.buildings)
                items.add(new Object[]{raidProject(filament3D, b.x, 0, b.z)[2], b});
            for (Raid25.Unit u : raidBattle.units) if (u.alive)
                items.add(new Object[]{raidProject(filament3D, u.x, 0, u.z)[2], u});
            items.sort((a, b) -> Float.compare((Float) b[0], (Float) a[0]));
            for (Object[] it : items) {
                if (it[1] instanceof Raid25.Building) {
                    Raid25.Building b = (Raid25.Building) it[1];
                    float[] p = raidProject(filament3D, b.x, 0, b.z);
                    float sx = p[0] / u() - ox() / u(), sy = p[1] / u();
                    // 38 échelle perspective réelle : 1 unité monde projetée.
                    float[] px = raidProject(filament3D, b.x + 1f, 0, b.z);
                    float[] pz = raidProject(filament3D, b.x, 0, b.z + 1f);
                    float unit = (float) (Math.hypot(px[0] - p[0], px[1] - p[1])
                            + Math.hypot(pz[0] - p[0], pz[1] - p[1])) * 0.5f / u();
                    float size = Math.max(4f, Math.min(30f, b.radius * 3.4f * unit
                            * (0.82f + Math.max(0, Math.min(5, b.tier)) * 0.17f))); // 37 palier
                    if (b.kind == 7) size *= 0.62f;
                    if (b.alive) {
                        // 50 bâtiment IA facettes en raid (vue selon caméra),
                        // dégâts = assombrissement ; repli 47 si réglage.
                        if (buildingModeIA50()) {
                            String[] raidIds50 = {"hotel_ville", "tower_2",
                                    "entrepot_or", "habitat_2", "autel_heros",
                                    "laboratoire", "portail_guilde", "murs",
                                    "ferme", "entrepot_nourriture",
                                    "laboratoire"};
                            String bid50 = b.kind >= 0 && b.kind < raidIds50.length
                                    ? raidIds50[b.kind] : "boutique";
                            float yaw50 = raidCameraState38()[0];
                            int view50 = Facet50.buildingViewFor(
                                    Math.atan2(Math.sin(yaw50), Math.cos(yaw50)), -1);
                            float hpF50 = Math.max(0f, Math.min(1f,
                                    b.hp / Math.max(1f, b.maxHp)));
                            drawBuilding50(c, bid50, view50, sx, sy + size * 0.12f,
                                    size * 1.25f, 0.45f + 0.55f * hpF50);
                        }
                        // 47 bâtiment 3D Models47 au sol (Filament/OpenGL) :
                        // overlay = barre de vie, nom, butin seulement.
                        bar(c, sx - size * 0.32f, sy - size * 0.98f, size * 0.64f, 1.1f,
                                Math.max(0f, b.hp / Math.max(1f, b.maxHp)), 0xFF22C55E);
                        if (b.kind == 2 || b.kind == 8)
                            textCenter(c, "💰", sx + size * 0.36f, sy - size * 0.92f, 3.4f, Color.WHITE, true);
                        if (b.tier >= 5) textCenter(c, "👑", sx, sy - size * 1.08f, 3.2f, Color.WHITE, true);
                        if (b.kind != 7 && size >= 9f)
                            textCenterFit(c, b.name, sx, sy + 2.6f, 2.3f, Color.WHITE, true, size + 6);
                    } else {
                        // 47 décombres 3D au sol, pas d'icône flottante.
                    }
                } else {
                    Raid25.Unit u = (Raid25.Unit) it[1];
                    float[] p = raidProject(filament3D, u.x, u.flying ? 2.2f : 0, u.z);
                    float sx = p[0] / u() - ox() / u(), sy = p[1] / u();
                    float[] upx = raidProject(filament3D, u.x + 1f, 0, u.z);
                    float[] upz = raidProject(filament3D, u.x, 0, u.z + 1f);
                    float[] ug = raidProject(filament3D, u.x, 0, u.z);
                    float uunit = (float) (Math.hypot(upx[0] - ug[0], upx[1] - ug[1])
                            + Math.hypot(upz[0] - ug[0], upz[1] - ug[1])) * 0.5f / u();
                    float size = Math.max(4f, Math.min(26f, (u.hero ? 5.2f : 3.9f) * uunit));
                    boolean glb3D = filament3D && raidFilamentView != null && raidFilamentView.isUnit3D(u);
                    if (petModeIA49()) {
                        // 49 raid : même pet IA que la fiche, vue selon
                        // l'angle caméra raid / direction de l'unité.
                        float yaw49 = raidCameraState38()[0];
                        float eyeX49 = (float) Math.sin(yaw49), eyeZ49 = (float) Math.cos(yaw49);
                        float head49 = u.friendly ? (float) Math.PI : 0f;
                        if (u.targetBuilding != null)
                            head49 = (float) Math.atan2(u.targetBuilding.x - u.x,
                                    u.targetBuilding.z - u.z);
                        else if (u.targetUnit != null)
                            head49 = (float) Math.atan2(u.targetUnit.x - u.x,
                                    u.targetUnit.z - u.z);
                        int view49 = Turn49.viewFor(Math.atan2(eyeX49, eyeZ49) - head49, -1);
                        int stage49 = u.petStage >= 0 ? u.petStage : (u.hero ? 7 : 4);
                        // 50 pose attaque IA au contact de la cible.
                        boolean attack50 = u.friendly && u.targetBuilding != null
                                && Math.hypot(u.targetBuilding.x - u.x,
                                        u.targetBuilding.z - u.z) < 4.5f
                                && (System.currentTimeMillis() / 700) % 2 == 0;
                        if (attack50 && drawPose50(c, u.cardArt, stage49,
                                Facet50.POSE_ATTACK, sx,
                                sy + (u.flying ? size * 0.30f : 0f),
                                size * 1.02f, null)) {
                            // pose attaque dessinée
                        } else if (!drawTurn49(c, u.cardArt, stage49, view49, sx,
                                sy + (u.flying ? size * 0.30f : 0f), size * 1.02f, false))
                            drawArtCellAnim(c, u.cardArt, sx, sy - size * 0.42f,
                                    size * 0.52f, !u.friendly, u.element, stage49, 3, 0.9f);
                    } else if (!glb3D && filament3D) {
                        // 47 pet GLB en chargement : sprite exact en attendant.
                        int pet = u.cardArt;
                        drawArtCellAnim(c, pet, sx, sy - size * 0.42f, size * 0.52f, !u.friendly,
                                u.element, u.hero ? 7 : 4, 3, 0.9f);
                    } else if (!filament3D) {
                        // 47 repli OpenGL : pet 3D Models47 déjà dessiné au sol.
                    } else {
                        // Barre au-dessus du modèle GLB (hauteur selon vol/héros).
                        float[] top = raidProject(true, u.x, u.flying ? 4.9f : u.hero ? 3.1f : 2.1f, u.z);
                        sy = top[1] / u() + size * 0.98f;
                    }
                    bar(c, sx - size * 0.30f, sy - size * 0.98f, size * 0.60f, 1.0f,
                            Math.max(0f, u.hp / Math.max(1f, u.maxHp)),
                            u.friendly ? 0xFF22D3EE : 0xFFEF4444);
                }
            }
            // Projectiles : 3D lumineux en Filament, points Canvas en repli.
            if (filament3D && raidFilamentView != null && raidFilamentView.hasRendered()) return;
            for (Raid25.Projectile pr : raidBattle.projectiles) {
                float[] p = raidProject(filament3D, pr.x, pr.y, pr.z);
                paint.setColor(pr.color);
                c.drawCircle(p[0] - ox(), p[1], Math.max(2f, 0.32f * u()), paint);
            }
        }

        private float drawRaid25(Canvas c, float y) {
            JSONObject raid = state.optJSONObject("raid25");
            if (raid == null) raid = new JSONObject();
            anchor46("RAID", y); text(c, "🏰 RAID — déploie tes cartes dans un royaume ennemi", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 8;
            text(c, "Choisis une cible, reconnais murs/tours/ressources/héros/pets, puis joue tes cartes en 3D pour le butin.",
                    3, y + 4, 3.4f, 0xFFD8B4FE, false);
            y += 7;
            card(c, 3, y, 94, 15, 0xFF17082E);
            text(c, "🏆 " + raid.optString("league", "Bronze Leaf") + " • " + raid.optInt("league_points") + " pts"
                    + " • Victoires " + raid.optInt("wins") + " • Défaites " + raid.optInt("losses")
                    + " • Record " + raid.optInt("best_destruction") + "%", 6, y + 6, 3.8f, 0xFFFFE58A, true);
            text(c, "Butin total : " + raid.optLong("loot_gold") + " or • " + raid.optLong("loot_gems")
                    + " gemmes • " + raid.optLong("loot_fragments") + " fragments • "
                    + raid.optInt("cards_won") + " cartes • " + raid.optInt("eggs_won") + " œufs"
                    + (raid.optBoolean("shield_active") ? " • 🛡️ bouclier actif" : ""), 6, y + 12, 3.4f, Color.WHITE, false);
            y += 18;
            String[] scopes = {"🌐 Mondial", "🛡️ Guilde", "↩️ Revanche"};
            String[] scopeIds = {"world", "guild", "revenge"};
            for (int i = 0; i < 3; i++) {
                final String sc = scopeIds[i];
                button(c, 3 + i * 32, y, 30, 9, scopes[i], sc.equals(raidScope) ? 0xFF7C3AED : 0xFF312E81,
                        () -> { raidScope = sc; invalidate(); });
            }
            y += 12;
            button(c, 67, y - 12, 30, 9, raidMore41 ? "－ Moins" : "＋ Plus", 0xFF155E75,
                    () -> { raidMore41 = !raidMore41; invalidate(); });
            if (raidMore41) {
                button(c, 3, y, 30, 9, "⏩ +1 jour", 0xFF155E75, () -> command("raid25_simulate", extra("days", 1), true));
                button(c, 35, y, 30, 9, "👹 Boss / Tournoi", 0xFF6A1B9A,
                        () -> goScreen(SCR_GUILD, "Guilde", "Boss, guerre et tournois simulés…", "🛡️"));
                y += 12;
            }
            anchor46("Choisis tes pets d", y); text(c, "🃏 Choisis tes pets de raid — touche pour équiper / retirer (6 max)", 3, y + 5, 4.4f, Color.WHITE, true);
            button(c, 62, y - 1, 35, 8, "🐉 Équipe raid (mes pets)", 0xFF3949AB,
                    () -> openTeamPick48("raid", SCR_RAID25));
            y += 8;
            java.util.List<JSONObject> owned41 = new ArrayList<>();
            JSONArray all41 = arr("dragons");
            for (int i = 0; i < all41.length(); i++) { JSONObject d = all41.optJSONObject(i); if (d != null) owned41.add(d); }
            Collections.sort(owned41, (a,b) -> {
                int as=a.optInt("deck_slot",-1), bs=b.optInt("deck_slot",-1);
                if ((as>=0)!=(bs>=0)) return as>=0?-1:1;
                return Integer.compare(b.optInt("power"), a.optInt("power")); });
            int deckCount41 = 0; for (JSONObject d : owned41) if (d.optInt("deck_slot",-1) >= 0) deckCount41++;
            text(c, deckCount41 == 0 ? "Aucun pet équipé : les 6 plus forts partiront. Touche un pet pour choisir toi-même."
                    : deckCount41 + " pet(s) équipé(s) : seuls ceux-ci partiront en raid.", 3, y + 4, 3.3f, 0xFFFFE58A, false);
            y += 7;
            for (int i = 0; i < owned41.size(); i++) {
                JSONObject d = owned41.get(i); JSONObject dsp = speciesOf(d.optString("species"));
                float x = 2 + (i % 6) * 16.2f; if (i % 6 == 0 && i > 0) y += 21;
                boolean sel = d.optInt("deck_slot",-1) >= 0;
                card(c, x, y, 15.4f, 19.5f, sel ? 0xFFAD1457 : 0xE617082E);
                if (dsp != null) drawDragonEx(c, x + 7.7f, y + 7.2f, 6.2f, dsp, d.optInt("stage"), false, d);
                textCenterFit(c, (sel ? "✓ " : "") + d.optString("name"), x + 7.7f, y + 15.6f, 2.55f, Color.WHITE, true, 15);
                textCenter(c, "Niv." + d.optInt("level") + " • " + d.optInt("power"), x + 7.7f, y + 18.6f, 2.35f, 0xFF67E8F9, false);
                final int did41 = d.optInt("id");
                touch(x, y, 15.4f, 19.5f, () -> command("deck_toggle", extra("dragon_id", did41), true));
            }
            if (!owned41.isEmpty()) y += 23;
            anchor46("Cibles ennemies", y); text(c, "🎯 Cibles ennemies", 3, y + 5, 4.8f, Color.WHITE, true);
            button(c, 58, y - 1, 39, 8, "👀 Adversaires & progression", 0xFF1565C0,
                    () -> goScreen(SCR_OPP44, "Adversaires", "Progression, niveau et royaume 3D…", "👀"));
            y += 8;
            JSONArray targets = raid.optJSONArray("targets");
            if (targets != null) for (int i = 0; i < Math.min(12, targets.length()); i++) {
                JSONObject t = targets.optJSONObject(i); if (t == null) continue;
                float x = 3 + (i % 2) * 48;
                if (i % 2 == 0 && i > 0) y += 31;
                card(c, x, y, 46, 29, t.optBoolean("shield_active") ? 0xFF263238 : 0xFF17082E);
                // Aperçu de la vraie base : bâtiment + pet gardien détourés.
                drawRaidAsset25(c, "buildings", Math.floorMod(t.optInt("layout", i) * 3 + i, 12),
                        x + 1.5f, y + 1.5f, 11, 15);
                drawRaidAsset25(c, "pets_hd", Math.floorMod(t.optInt("seed", i) + i * 5, 32),
                        x + 11.5f, y + 6, 8.5f, 10.5f);
                text(c, trunc(t.optString("name"), 24), x + 20, y + 6, 3.7f, Color.WHITE, true);
                text(c, "Niv." + t.optInt("level") + " • " + trunc(t.optString("guild"), 18), x + 20, y + 11, 3.1f, 0xFFD8B4FE, false);
                text(c, trunc(t.optString("layout_name", "Base ennemie"), 24), x + 20, y + 15.5f, 3.0f, 0xFF67E8F9, false);
                text(c, "🧱" + t.optInt("walls") + " 🗼" + t.optInt("towers") + " 👑" + t.optInt("heroes")
                        + " 🐉" + t.optInt("pets") + " ⚔️" + t.optInt("defense_power"), x + 15.5f, y + 22, 3.2f, Color.WHITE, false);
                text(c, "Butin " + t.optInt("loot_gold") + " or • " + t.optInt("loot_gems") + " gemmes • "
                        + t.optInt("loot_fragments") + " fragments", x + 15.5f, y + 26, 3.0f, 0xFFFFE58A, false);
                final JSONObject target = t;
                if (t.optBoolean("shield_active")) {
                    button(c, x + 31, y + 18, 13, 8, "🛡️ Bouclier", 0xFF37474F,
                            () -> { toastMsg = "Bouclier de paix actif sur ce royaume simulé"; toastUntil = System.currentTimeMillis() + 3000; invalidate(); });
                } else {
                    button(c, x + 29, y + 18, 15, 8, t.optBoolean("revenge") ? "↩️ Revanche" : "⚔️ Attaquer", 0xFFB91C1C,
                            () -> startRaid25(target, t.optBoolean("revenge") ? "revenge" : raidScope));
                }
                button(c, x + 2, y + 19.5f, 12, 7, "🔭 Scout", 0xFF312E81, () -> {
                    raidSelectedTarget = target; visit28Target = target; preloadRaidDeck37();
                    toastMsg = "Scout : " + target.optString("layout_name") + ", murs " + target.optInt("walls")
                            + ", tours " + target.optInt("towers") + ", héros " + target.optInt("heroes")
                            + ", pets " + target.optInt("pets");
                    toastUntil = System.currentTimeMillis() + 4200; invalidate();
                });
            }
            y += 34;
            if (raidMore41) {
                text(c, "🏆 Classement, replays et journal : voir Guerre / Guilde.", 3, y + 5, 3.4f, 0xFFD8B4FE, false);
                y += 9;
            }
            text(c, raid.optString("note"), 3, y + 5, 3.2f, 0xFF67E8F9, false);
            return y + 10;
        }

        private void drawRaidFallback25(Canvas c) {
            // 29 repli Canvas : le royaume ennemi lui-même en plein écran —
            // sol de la base, chemins, enceinte et zone de déploiement,
            // bâtiments et pets détourés posés dessus. Aucun fond biome.
            float w = getWidth() / u(), h = getHeight() / u();
            Paint ground = new Paint();
            ground.setShader(new LinearGradient(0, 0, 0, getHeight(),
                    new int[]{0xFF1B4D3E, 0xFF2E7D32, 0xFF14532D}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, getWidth(), getHeight(), ground);
            // Parcelles et chemins de la base (sol, pas des formes de bâtiments).
            paint.setShader(null);
            for (int i = 0; i < 7; i++) {
                paint.setColor(i % 2 == 0 ? 0x3322C55E : 0x22059669);
                c.drawOval(new RectF((6 + i * 13) * u(), (16 + (i % 3) * 15) * u(),
                        (24 + i * 13) * u(), (30 + (i % 3) * 15) * u()), paint);
            }
            paint.setColor(0x55D6C48A);
            Path road = new Path();
            road.moveTo(50 * u(), 14 * u()); road.lineTo(54 * u(), 14 * u());
            road.lineTo(72 * u(), (h - 26) * u()); road.lineTo(28 * u(), (h - 26) * u());
            road.close(); c.drawPath(road, paint);
            // Enceinte de la base ennemie.
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(2f, 0.5f * u()));
            paint.setColor(0xCC8D6E63);
            c.drawOval(new RectF(9 * u(), 13 * u(), 91 * u(), (h - 24) * u()), paint);
            paint.setStyle(Paint.Style.FILL);
            // 37 périmètre cyan tout le tour = deployZoneOk.
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(2f, 0.55f * u()));
            paint.setColor(0xCC22D3EE);
            c.drawOval(new RectF(9 * u(), 13 * u(), 91 * u(), (h - 24) * u()), paint);
            paint.setStyle(Paint.Style.FILL);
            textCenter(c, "Périmètre de déploiement — carte en bas, puis touche le tour de la base",
                    50, h - 21.5f, 2.8f, 0xFF67E8F9, true);
            java.util.List<Object[]> items = new java.util.ArrayList<>();
            for (Raid25.Building b : raidBattle.buildings) items.add(new Object[]{b.z, b});
            for (Raid25.Unit unit : raidBattle.units) if (unit.alive) items.add(new Object[]{unit.z, unit});
            items.sort((a, b) -> Float.compare((Float) a[0], (Float) b[0]));
            for (Object[] it : items) {
                if (it[1] instanceof Raid25.Building) {
                    Raid25.Building b = (Raid25.Building) it[1];
                    float sx = 50 + (b.x - b.z) * 1.55f, sy = 38 + (b.x + b.z) * 0.78f;
                    float size = b.kind == 7 ? 6f : b.kind == 0 ? 15f : 10.5f;
                    if (b.alive) {
                        drawRaidAsset25(c, "buildings", raidBuildingArt28(b.kind, b.name),
                                sx - size / 2, sy - size * 0.92f, size, size);
                        bar(c, sx - size * 0.32f, sy - size * 0.98f, size * 0.64f, 1.1f,
                                Math.max(0f, b.hp / Math.max(1f, b.maxHp)), 0xFF22C55E);
                    } else textCenter(c, "💥", sx, sy, 3.4f, Color.WHITE, true);
                } else {
                    Raid25.Unit unit = (Raid25.Unit) it[1];
                    float sx = 50 + (unit.x - unit.z) * 1.55f, sy = 38 + (unit.x + unit.z) * 0.78f;
                    drawArtCellAnim(c, unit.cardArt,
                            sx, sy - 4f, unit.hero ? 6.5f : 5f, !unit.friendly, unit.element, 4, 3, 0.9f);
                }
            }
            textCenter(c, "🏰 " + raidBattle.targetName + " — bâtiments et pets détourés", 50, 13, 3.4f, 0xFFFFE58A, true);
        }

        private void drawRaidBattleHUD25(Canvas c) {
            if (raidBattle == null) return;
            float hU = getHeight() / u();
            float bottom = hU - 0.8f; // 37 pleine hauteur, nav masquée
            // Bandeau supérieur : cible, destruction, étoiles, minuteur, butin.
            card(c, 1, 0.7f, 98, 11.5f, 0xE617082E);
            text(c, "⚔️ " + raidBattle.shapeName45() + " • " + trunc(raidBattle.targetName, 26),
                    3, 5.2f, 4.2f, Color.WHITE, true);
            int stars = raidBattle.stars();
            textW(c, "Destruction " + raidBattle.destruction() + "%  "
                    + (stars >= 1 ? "⭐" : "☆") + (stars >= 2 ? "⭐" : "☆") + (stars >= 3 ? "⭐" : "☆")
                    + "  ⏱️ " + raidBattle.secondsLeft() + "s  🏰 " + (raidBattle.townHallDown() ? "détruite" : "debout"),
                    3, 10.2f, 3.7f, 0xFFFFE58A, true, 54);
            JSONObject t = raidBattle.target;
            float lootF = raidBattle.lootFraction(); // 36 butin lié bâtiments de butin détruits
            textW(c, "Butin gagné ~" + Math.round(t.optInt("loot_gold") * lootF) + "/"
                    + t.optInt("loot_gold") + " or • " + Math.round(t.optInt("loot_gems") * lootF)
                    + " gemmes • " + Math.round(t.optInt("loot_fragments") * lootF) + " fragments",
                    58, 5.2f, 3.2f, 0xFF67E8F9, false, 23);
            textCenterFit(c, raidRendererLabel(), 69.5f, 10.2f, 2.9f, 0xFFA7F3D0, false, 23);
            button(c, 82, 6.2f, 7.5f, 5.4f, raidBattle.paused ? "▶" : "⏸", 0xFF312E81,
                    () -> { raidBattle.paused = !raidBattle.paused; invalidate(); });
            button(c, 90.5f, 6.2f, 8, 5.4f, raidBattle.speedMul > 1 ? "x2" : "x1", 0xFF155E75,
                    () -> { raidBattle.speedMul = raidBattle.speedMul > 1 ? 1f : 2f; invalidate(); });
            // Message + ultime + retraite.
            card(c, 18, 12.7f, 64, 7.2f, 0xCC17082E);
            textCenterFit(c, raidBattle.message, 50, 17.4f, 3.5f, Color.WHITE, true, 62);
            float ult = 0;
            for (Raid25.Unit unit : raidBattle.units)
                if (unit.alive && unit.friendly) ult = Math.max(ult, unit.ultimate);
            button(c, 1, 12.7f, 15.5f, 7.2f, ult >= 100 ? "✨ Compétence !" : "✨ " + Math.round(ult) + "%",
                    ult >= 100 ? 0xFFB45309 : 0xFF312E81, () -> { raidBattle.useUltimate(); invalidate(); });
            // 45 boutons compétence par pet déployé : délai visible puis clic.
            int skillIdx45 = 0;
            for (Raid25.Unit unit : raidBattle.units) {
                if (!unit.alive || !unit.friendly || skillIdx45 >= 6) continue;
                final Raid25.Unit fu = unit;
                float bx = 1 + skillIdx45 * 16.4f;
                String label = fu.deployDelay45 > 0
                        ? "⏳ " + trunc(fu.name, 10) + " " + String.format(java.util.Locale.FRANCE, "%.1f", fu.deployDelay45) + "s"
                        : fu.skillCooldown45 > 0
                        ? "✦ " + trunc(fu.skill45, 12) + " " + Math.round(fu.skillCooldown45) + "s"
                        : "✦ " + trunc(fu.skill45, 14) + " !";
                button(c, bx, 20.5f, 15.6f, 6.6f, label,
                        fu.deployDelay45 <= 0 && fu.skillCooldown45 <= 0 ? 0xFFB45309 : 0xCC312E81,
                        () -> { raidBattle.useSkill45(fu.petId); invalidate(); });
                skillIdx45++;
            }
            if (scout44 && !raidBattle.finished) {
                button(c, 18, 20.5f, 31, 8, "⚔️ Attaquer ce royaume", 0xFFB91C1C,
                        () -> { scout44 = false; raidBattle.paused = false;
                            raidBattle.message = "⚔️ Raid lancé : déploie tes cartes sur le périmètre cyan"; invalidate(); });
                button(c, 51, 20.5f, 31, 8, "↩️ Retour adversaires", 0xFF312E81,
                        () -> { scout44 = false; saveRaidCamera38();
                            if (raid3DView != null) raid3DView.setActive(false);
                            if (raidFilamentView != null) raidFilamentView.setActive(false);
                            goScreen(SCR_OPP44, "Adversaires", "Progression, niveau et royaume 3D…", "👀"); });
            }
            button(c, 83.5f, 12.7f, 15.5f, 7.2f, raidBattle.finished ? "↩️ Retour" : "🏳️ Retraite", 0xFF7F1D1D,
                    () -> { if (raidBattle.finished) leaveRaid25(); else raidBattle.surrender(); invalidate(); });
            if (!raidBattle.effects.isEmpty()) {
                Raid25.Effect fx = raidBattle.effects.get(raidBattle.effects.size() - 1);
                drawRaidAsset25(c, "effects", Math.max(0, Math.min(15, fx.art)), 44, 20.5f, 12, 10);
            }
            // 41 caméra aux gestes, un seul bouton secours.
            if (!raidBattle.finished) button(c, 91, 21.5f, 8, 6.5f, "◎", 0xE67C3AED,
                    () -> { raidRecenter38(); invalidate(); });
            textCenter(c, "🃏 Carte puis périmètre cyan • 1 doigt tourner • pincer zoomer • 2 doigts déplacer",
                    50, bottom - 25.6f, 2.7f, 0xFFFFE58A, true);
            // Mana / élixir.
            float manaY = bottom - 24.5f;
            card(c, 1, manaY, 98, 5.2f, 0xE617082E);
            for (int i = 0; i < 10; i++) {
                float x = 3 + i * 9.4f;
                card(c, x, manaY + 0.8f, 8.2f, 3.6f, raidBattle.mana >= i + 1 ? 0xFF0891B2 : 0xFF1E293B);
            }
            textCenter(c, "💧 Mana " + String.format(java.util.Locale.FRANCE, "%.1f", raidBattle.mana) + "/10",
                    50, manaY + 4.1f, 3.2f, Color.WHITE, true);
            // Main de 8 cartes + prochaine.
            float cardY = bottom - 18.6f, cardH = 17.8f;
            for (int i = 0; i < raidBattle.hand.size(); i++) {
                Raid25.CardDef card = raidBattle.hand.get(i);
                float x = 1 + i * 11.55f;
                boolean selected = i == raidBattle.selected;
                boolean affordable = raidBattle.mana >= card.cost;
                card(c, x, cardY - (selected ? 1.6f : 0), 10.8f, cardH,
                        selected ? 0xFF7C3AED : affordable ? 0xFF17082E : 0xFF263238);
                // 39 carte du bas = exactement le pet possédé qui sera déployé.
                drawArtCellAnim(c, card.visualIndex, x + 5.4f,
                        cardY - (selected ? 1.6f : 0) + 5.6f, 5.2f, false,
                        card.element, card.petStage, 3, 0.9f);
                textCenterFit(c, card.name, x + 5.4f, cardY - (selected ? 1.6f : 0) + 13.2f, 2.45f, Color.WHITE, true, 10.4f);
                textCenterFit(c, "⏳" + String.format(java.util.Locale.FRANCE, "%.1f", card.deployDelay45)
                                + "s ✦" + trunc(card.skill45, 10) + " 💧" + card.cost, x + 5.4f,
                        cardY - (selected ? 1.6f : 0) + 16.2f, 2.7f,
                        affordable ? 0xFF67E8F9 : 0xFFFFAB91, true, 10.4f);
                final int idx = i;
                if (!raidBattle.finished) touch(x, cardY - 1.6f, 10.8f, cardH + 1.6f,
                        () -> { raidBattle.selected = idx; raidBattle.message = card.name + " sélectionné : touche le périmètre cyan autour de la base (sort : la base)."; invalidate(); });
            }
            if (raidBattle.finished) {
                buttons.clear(); // 36 fin de raid modale (nav rajoutée après le HUD)
                card(c, 22, 24, 56, 30, 0xF217082E);
                drawRaidAsset25(c, "effects", stars > 0 ? 11 : 12, 43, 25.5f, 14, 11);
                textCenter(c, stars > 0 ? "🏆 VICTOIRE !" : "💫 DÉFAITE — revanche disponible",
                        50, 41.5f, 5.2f, stars > 0 ? 0xFFFFE58A : 0xFFFFAB91, true);
                textCenter(c, raidBattle.destruction() + "% détruit • " + stars + " étoile(s) • "
                        + raidBattle.deployed + " carte(s) déployée(s)", 50, 46.5f, 3.7f, Color.WHITE, false);
                textCenterFit(c, state.optJSONObject("raid25") == null ? "" :
                        state.optJSONObject("raid25").optString("last_result"), 50, 50.5f, 3.0f, 0xFFD8B4FE, false, 54);
                button(c, 34, 52.5f, 32, 8, "🎁 Récupérer / Retour", 0xFF7C3AED, () -> leaveRaid25());
            }
        }

        private float drawBattle(Canvas c, float y) {
            JSONObject battle = state.optJSONObject("battle");
            if (battle == null || battle.optBoolean("finished", false) && false) {
                // fallthrough to menu when no battle object
            }
            if (battle == null) {
                anchor46("Combat", y); text(c, "⚔️ Combat", 3, y + 5, 5.2f, Color.WHITE, true);
                y += 8;
                card(c,3,y,94,17,0xFF1B4D3E);
                drawRaidAsset25(c,"buildings",0,5,y+1,20,15);
                drawRaidAsset25(c,"pets_hd",4,76,y+1,19,15);
                card(c,27,y+2,46,13,0xE605030D);
                textCenterFit(c,"🏰 RAID ROYAUME ENNEMI",50,y+7,4.6f,0xFFFFE58A,true,44);
                textCenterFit(c,"Déploie tes cartes • les pets attaquent les bâtiments • butin",50,y+12,2.9f,Color.WHITE,false,44);
                touch(3,y,94,17,()->openMode26(6));
                y += 19;
                // 37 : plus de hub doublon ici (Jeux/Arène/Clan/Guerre = registre Guerre).
                java.util.List<JSONObject> combatTeam48 = teamPets48("combat", 6);
                textCenter(c, combatTeam48.isEmpty()
                        ? "Ton équipe combat : aucun pet possédé, ouvre un œuf à la Boutique"
                        : "Équipe combat (tes pets) : " + trunc(team48Names("combat", 6), 52),
                        50, y + 5, 4, 0xFFD8B4FE, false);
                button(c, 30, y + 7, 40, 8, "🐉 Équipe combat (mes pets)", 0xFF3949AB,
                        () -> openTeamPick48("combat", SCR_BATTLE)); y += 9;
                // 47 difficulté + synergies + défis, sans bouton doublon.
                JSONObject m47b = state.optJSONObject("modes47");
                int diff47b = m47b == null ? 2 : m47b.optInt("difficulty", 2);
                int syn47b = m47b == null ? 0 : m47b.optInt("synergy_bonus_pct");
                card(c, 3, y, 94, 10, 0xE617082E);
                text(c, "⚙️ Difficulté " + (diff47b == 1 ? "Facile" : diff47b == 3 ? "Héroïque" : "Normal")
                                + " • 🔥 Synergies équipe +" + syn47b + "%"
                                + " • Vue fixe : attaques et fuite visibles ensemble",
                        5, y + 6.5f, 3.2f, 0xFFFFE58A, true);
                button(c, 72, y + 1.5f, 23, 7, "🏆 Défis & records", 0xFF6D28D9,
                        () -> openRoute37("defis47"));
                y += 13;
                List<JSONObject> list = filteredDragons();
                for (int i = 0; i < Math.min(3, list.size()); i++) {
                    JSONObject d = list.get(i);
                    pushGLClip(6 + i * 30, y + 1, 28, 21);
                    drawDragonEx(c, 20 + i * 30, y + 11.5f, 9.5f, speciesOf(d.optString("species")), d.optInt("stage"), false, d);
                    popGLClip();
                    textCenterFit(c, d.optString("name") + " Niv." + d.optInt("level"), 20 + i * 30, y + 25.5f, 3.6f, Color.WHITE, true, 28.5f);
                }
                y += 29;
                // 41 quelques grandes entrées, le reste rassemblé dans Plus.
                button(c, 3, y, 45, 11, "⚔️ DUEL 1 VS 1 plein écran", 0xFFB91C1C,
                        () -> { java.util.List<JSONObject> ct48 = teamPets48("combat", 1);
                            JSONObject cp = !ct48.isEmpty() ? ct48.get(0)
                                    : dragonById(chosen44("combat"));
                            startDuel40(cp != null ? cp : (list.isEmpty() ? null : list.get(0))); });
                button(c, 50, y, 47, 11, "🏆 Arène 3v3 — " + state.optString("arena_league")
                                + " (" + state.optInt("arena_points") + " pts)", 0xFFEF6C00,
                        () -> command("battle_start", extra("mode", "arene", "level", 0), true));
                y += 14;
                button(c, 8, y, 84, 11, "👹 Boss gardien (gros butin)", 0xFF8E24AA,
                        () -> command("battle_start", extra("mode", "boss", "level", 0), true));
                y += 14;
                button(c, 8, y, 84, 10, battleMore41 ? "－ Moins de modes" : "＋ Plus de modes", 0xFF312E81,
                        () -> { battleMore41 = !battleMore41; invalidate(); });
                y += 13;
                if (battleMore41) {
                // 37 actions directes seulement ; le reste vit dans Guerre (registre).
                if (battleMore41) button(c, 3, y, 30, 9, "🏆 Tournoi éclair", 0xFF312E81,
                        () -> command("tournament15", null, true));
                button(c, 35, y, 30, 9, "👹 Guerre de boss", 0xFF312E81,
                        () -> command("boss_war15", null, true));
                button(c, 67, y, 30, 9, "🏰 Visiter un royaume", 0xFF312E81,
                        () -> command("visit_kingdom15", null, true));
                y += 12;
                button(c, 8, y, 41, 11, "🕳️ Donjons ↓", 0xFF6A1B9A, () -> { scroll = dungeonAnchorY > 0 ? Math.max(0f, dungeonAnchorY - 12f) : 55; invalidate(); });
                button(c, 51, y, 41, 11, "🏟️ Tournoi", 0xFFAD1457,
                        () -> command("tournament_start", null, true));
                y += 14;
                button(c, 8, y, 41, 11, "🛡️ Boss de guilde", 0xFF3949AB,
                        () -> command("guild_boss", null, true));
                button(c, 51, y, 41, 11, "👹 Monstre sauvage", 0xFF6A1B9A,
                        () -> command("battle_start", extra("mode", "monstre", "level", 0), true));
                y += 16;
                }
                JSONObject tourney = state.optJSONObject("tournament");
                if (tourney != null) {
                    card(c, 3, y, 94, 20, 0xFF4A2C5A);
                    text(c, "🏆 Tournoi — manche " + tourney.optInt("wins") + "/" + tourney.optInt("rounds_total", 5)
                            + " • récompense : " + tourney.optString("reward_name"), 6, y + 7, 4.1f, Color.WHITE, true);
                    bar(c, 6, y + 10, 88, 3.2f, tourney.optInt("rounds_total", 5) == 0 ? 0
                            : tourney.optInt("wins") / (float) tourney.optInt("rounds_total", 5), 0xFFFFD54F);
                    text(c, "Sélectionne ton équipe (3 plus puissants), adversaire et récompense visibles avant de combattre.",
                            6, y + 17.5f, 3.3f, 0xFFD8B4FE, false);
                    y += 23;
                }
                JSONArray eventIsland = arr("event_island");
                if (eventIsland.length() > 0) {
                    anchor46("Île événement", y); text(c, "🌋 Île événement — boss et tâches", 3, y + 5, 4.8f, Color.WHITE, true);
                    y += 8;
                    for (int i = 0; i < eventIsland.length(); i++) {
                        JSONObject boss = eventIsland.optJSONObject(i);
                        if (boss == null) continue;
                        float x = 3 + i * 19;
                        card(c, x, y, 17.5f, 30, boss.optBoolean("locked") ? 0xFF37474F : 0xFF6A1B9A);
                        JSONObject bsp = speciesOf(boss.optString("species"));
                        drawDragonEx(c, x + 8.75f, y + 11, 7.5f, bsp, 2, true, null);
                        if (boss.optBoolean("locked")) textCenter(c, "🔒", x + 8.75f, y + 12, 5, Color.WHITE, true);
                        textCenter(c, trunc(boss.optString("name"), 14), x + 8.75f, y + 21, 2.7f, Color.WHITE, true);
                        textCenter(c, boss.optInt("progress") + "/" + boss.optInt("goal"), x + 8.75f, y + 25, 3, 0xFFFFE58A, true);
                        textCenter(c, trunc(boss.optString("task"), 16), x + 8.75f, y + 28.5f, 2.4f, 0xFFD8B4FE, false);
                    }
                    y += 33;
                }
                JSONObject strategy = state.optJSONObject("strategy");
                if (strategy != null) {
                    card(c, 3, y, 94, 22, 0xFF17082E);
                    text(c, "♟️ Analyse d'équipe • puissance " + strategy.optInt("team_power"), 6, y + 6, 4.3f, Color.WHITE, true);
                    text(c, trunc(strategy.optString("advice"), 62), 6, y + 12, 3.5f, 0xFFD8B4FE, false);
                    JSONArray weak = strategy.optJSONArray("weaknesses");
                    text(c, weak == null || weak.length() == 0 ? "Aucune faiblesse majeure" : trunc("⚠️ " + weak.optString(0), 62),
                            6, y + 18, 3.5f, 0xFFFFE58A, false);
                    y += 26;
                }
                dungeonAnchorY = y; // 36 ancre du bouton Donjons
            text(c, "🕳️ Donjons des ères — routes, boss, artefacts", 3, y + 5, 5f, Color.WHITE, true);
                y += 9;
                String[] routeNames = {"💰 Route Trésors", "🧩 Route Fragments", "🏛️ Route Artefacts"};
                int currentRoute = arr("dungeons").length() > 0 && arr("dungeons").optJSONObject(0) != null
                        ? arr("dungeons").optJSONObject(0).optInt("route") : 0;
                for (int r = 0; r < 3; r++) {
                    final int route = r;
                    button(c, 3 + r * 32, y, 30, 9, (currentRoute == r ? "✓ " : "") + routeNames[r],
                            currentRoute == r ? 0xFF7C3AED : 0xFF312E81,
                            () -> command("dungeon_route", extra("route", route), true));
                }
                y += 12;
                JSONArray dungeons = arr("dungeons");
                for (int i = 0; i < dungeons.length(); i++) {
                    JSONObject d = dungeons.optJSONObject(i); if (d == null) continue;
                    card(c, 3, y, 94, 18, d.optBoolean("unlocked", true) ? 0xFF263238 : 0xFF37474F);
                    JSONObject excl = speciesOf(d.optString("exclusive_species"));
                    text(c, trunc(d.optString("name"), 26) + " • " + d.optString("era_name") + " • étage " + d.optInt("floor")
                                    + " • puissance " + d.optInt("recommended_power"),
                            6, y + 6.5f, 4.1f, Color.WHITE, true);
                    text(c, trunc((d.optBoolean("unlocked", true) ? "👑 " : "🔒 Ère à débloquer • ")
                                    + (excl.has("name") ? excl.optString("name") + " • " : "") + d.optString("desc"), 52),
                            6, y + 13, 3.4f, 0xFFFFD166, false);
                    final String dungeonId = d.optString("id", "donjon0");
                    if (d.optBoolean("sweep_available"))
                        button(c, 56, y + 4.5f, 17, 9, "⚡ Balayer", 0xFF0891B2,
                                () -> command("dungeon_sweep", extra("dungeon_id", dungeonId), true));
                    button(c, 74, y + 4.5f, 20, 9, d.optBoolean("unlocked", true) ? "⚔️ Entrer" : "🔒 Ère",
                            d.optBoolean("unlocked", true) ? 0xFFEF6C00 : 0xFF312E81,
                            () -> {
                                if (d.optBoolean("unlocked", true)) command("dungeon_start", extra("dungeon_id", dungeonId), true);
                                else goScreen(SCR_AGES, "Ère à débloquer", "Frise historique et royaume…", "🏰");
                            });
                    y += 20;
                }
                textCenter(c, "Chaque élément bat les deux suivants du cercle :", 50, y + 4, 3.7f, 0xFF67E8F9, false);
                textCenter(c, "Feu→Eau→Nature→Terre→Foudre→Glace→Lumière→Ombre→Métal→Esprit→Feu",
                        50, y + 9.5f, 3.3f, 0xFFFFE58A, false);
                return y + 14;
            }
            // 41 combat UNE vue fixe : action + attaques + cartes visibles
            // ensemble, aucun basculer haut/bas, aucun scroll pendant le combat.
            float avail41 = Math.max(52f, viewH() - 21f);
            float arenaH41 = Math.max(34f, avail41 - 30f);
            text(c, "⚔️ " + battle.optString("mode") + " — tour " + battle.optInt("turn"), 3, y + 5, 4.6f, Color.WHITE, true);
            textW(c, battle.optString("terrain") + " • " + battle.optString("weather") + " • Combo " + battle.optInt("combo"),
                    52, y + 5, 3.2f, 0xFFFFE58A, false, 45);
            y += 7;
            drawAnime41Cover(c, "duel40".equals(battle.optString("mode")) ? "village" : "packs", 2, y, 96, arenaH41);
            drawAnimatedDecor40(c, 2, y, 96, arenaH41);
            JSONArray enemy = battle.optJSONArray("enemy");
            JSONArray player = battle.optJSONArray("player");
            JSONObject hero = null;
            // Ennemis à droite, tes pets à gauche : face à face, énormes.
            if (enemy != null) for (int i = 0; i < enemy.length(); i++) {
                JSONObject f = enemy.optJSONObject(i); if (f == null) continue;
                float cx = enemy.length() == 1 ? 74 : 60 + i * 17;
                float cy = y + arenaH41 * 0.46f;
                int saved = poseOverride; poseOverride = f.optInt("hp") > 0 ? 7 : 5;
                pushGLClip(cx - 14, y, 28, arenaH41 - 7);
                drawDragonEx(c, cx, cy, enemy.length() == 1 ? 19f : 12.5f,
                        speciesOf(f.optString("species")), f.optInt("stage"), true, f);
                popGLClip(); poseOverride = saved;
                textCenterFit(c, f.optString("name") + " Niv." + f.optInt("level"), cx, y + arenaH41 - 5.6f, 3.3f, Color.WHITE, true, 27);
                bar(c, cx - 11, y + arenaH41 - 4.6f, 22, 2.4f,
                        f.optInt("max_hp") == 0 ? 0 : f.optInt("hp") / (float) f.optInt("max_hp"), 0xFFEF5350);
                textCenter(c, f.optInt("hp") + "/" + f.optInt("max_hp"), cx, y + arenaH41 - 0.6f, 2.9f, 0xFFFFCDD2, false);
            }
            if (player != null) for (int i = 0; i < player.length(); i++) {
                JSONObject f = player.optJSONObject(i); if (f == null) continue;
                if (hero == null && f.optInt("hp") > 0) hero = f;
                float cx = player.length() == 1 ? 26 : 14 + i * 17;
                float cy = y + arenaH41 * 0.46f;
                int saved = poseOverride; poseOverride = f.optInt("hp") > 0 ? 3 : 5;
                pushGLClip(cx - 14, y, 28, arenaH41 - 7);
                drawDragonEx(c, cx, cy, player.length() == 1 ? 19f : 12.5f,
                        speciesOf(f.optString("species")), f.optInt("stage"), false, f);
                popGLClip(); poseOverride = saved;
                textCenterFit(c, f.optString("name") + " Niv." + f.optInt("level"), cx, y + arenaH41 - 5.6f, 3.3f, Color.WHITE, true, 27);
                bar(c, cx - 11, y + arenaH41 - 4.6f, 22, 2.4f,
                        f.optInt("max_hp") == 0 ? 0 : f.optInt("hp") / (float) f.optInt("max_hp"), 0xFF22C55E);
                textCenter(c, f.optInt("hp") + "/" + f.optInt("max_hp"), cx, y + arenaH41 - 0.6f, 2.9f, 0xFFD8B4FE, false);
            }
            textCenter(c, "⚔️ VS ⚔️", 50, y + arenaH41 * 0.48f, 5.2f, 0xFFFFE58A, true);
            y += arenaH41 + 1.5f;
            JSONArray log = battle.optJSONArray("log");
            if (log != null && log.length() > 0)
                textCenterFit(c, log.optString(log.length() - 1), 50, y + 3.6f, 3.3f, 0xFFEDE9FE, false, 94);
            y += 5.5f;
            if (battle.optBoolean("finished", false)) {
                textCenter(c, battle.optBoolean("won", false) ? "🏆 VICTOIRE !" : "💤 Défaite…",
                        50, y + 6, 6.5f, battle.optBoolean("won", false) ? 0xFFFFE58A : 0xFFFFAB91, true);
                y += 9;
                if ("donjon".equals(battle.optString("mode")) && battle.optBoolean("won", false)) {
                    button(c, 8, y, 41, 10, "⬇ Étage suivant", 0xFF6A1B9A, () -> command("dungeon_next", null, true));
                    button(c, 51, y, 41, 10, "Retour", 0xFF7C3AED, () -> command("battle_flee", null, false));
                } else button(c, 15, y, 70, 10, "Retour", 0xFF7C3AED, () -> command("battle_flee", null, false));
                return y + 12;
            }
            if (hero != null) {
                int element = hero.optInt("element");
                JSONArray skills = arr("skills").optJSONArray(element);
                if (skills != null) for (int i = 0; i < Math.min(4, skills.length()); i++) {
                    JSONObject sk = skills.optJSONObject(i); if (sk == null) continue;
                    float x = 2 + i * 24.5f; final int idx = i;
                    String[] kinds = {"💥", "💚", "🛡️", "☠️", "💫"};
                    boolean lockedSkill = idx >= 3 && hero.optInt("level") < 10;
                    button(c, x, y, 23.5f, 9.5f, lockedSkill ? "🔒 Niv.10"
                                    : kinds[Math.min(4, sk.optInt("kind"))] + " " + sk.optString("name"),
                            lockedSkill ? 0xFF312E81 : 0xFFB91C1C,
                            () -> { if (lockedSkill) toast("🔒 Attaque verrouillée : dragon niveau 10 requis");
                                    else { command("battle_action", extra("skill", idx), true); vibrate(60); } });
                }
                y += 11;
                String[][] cards = {{"carte_soin", "💚 Soin"}, {"carte_bouclier", "🛡️ Bouclier"},
                        {"carte_tempete", "⛈️ Tempête"}, {"carte_terrain", "🌍 Terrain"}};
                for (int i = 0; i < cards.length; i++) {
                    final String cardId = cards[i][0];
                    button(c, 2 + i * 19.5f, y, 18.5f, 8.5f, cards[i][1], 0xFF6A1B9A,
                            () -> command("battle_card", extra("card", cardId), true));
                }
                button(c, 80, y, 18, 8.5f, "🏃 Fuir", 0xFF312E81, () -> command("battle_flee", null, true));
                y += 10;
            }
            return y + 2;
        }

        private float drawAdventure(Canvas c, float y) {
            JSONObject adv = state.optJSONObject("adventure15");
            anchor46("Aventure méthodiqu", y); text(c, "🗺️ Aventure méthodique — grille de chapitres", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            if (adv == null) { text(c, "Aventure en chargement…", 3, y + 6, 4, Color.WHITE, false); return y + 12; }
            text(c, "⭐ " + adv.optInt("total_stars") + " étoiles 17.0 • chapitre " + adv.optInt("chapter")
                    + " • nœud " + adv.optInt("node") + "/12 • quasi infini, sans long balayage",
                    3, y + 5, 3.9f, 0xFFFFE58A, true);
            y += 9;
            JSONArray chapters = adv.optJSONArray("chapters");
            if (chapters != null) for (int ci = 0; ci < chapters.length(); ci++) {
                JSONObject ch = chapters.optJSONObject(ci); if (ch == null) continue;
                card(c, 3, y, 94, 30, ci == 0 ? 0xFF1E1B4B : 0xFF263238);
                text(c, trunc(ch.optString("name") + " • " + ch.optInt("stars") + "/" + ch.optInt("max_stars") + " ⭐", 58),
                        6, y + 7, 4.2f, Color.WHITE, true);
                JSONArray nodes = ch.optJSONArray("nodes");
                if (nodes != null) for (int ni = 0; ni < nodes.length(); ni++) {
                    JSONObject nd = nodes.optJSONObject(ni); if (nd == null) continue;
                    float x = 5 + ni * 7.6f;
                    final int chapter = ch.optInt("chapter"), node = nd.optInt("node");
                    button(c, x, y + 11, 7, 15,
                            !nd.optBoolean("unlocked") ? "🔒" : node + (nd.optBoolean("boss") ? "👹" : "")
                                    + "\n" + "⭐".repeat(Math.max(0, nd.optInt("stars"))),
                            !nd.optBoolean("unlocked") ? 0xFF312E81
                                    : nd.optInt("stars") > 0 ? 0xFF7C3AED : 0xFFEF6C00,
                            () -> {
                                if (!nd.optBoolean("unlocked")) toast("Termine d'abord le nœud précédent");
                                else command("adventure15_play", extra("chapter", chapter, "node", node), true);
                            });
                }
                y += 33;
            }
            text(c, "Ancienne aventure : " + state.optInt("total_stars") + " ⭐ conservées dans ta sauvegarde.",
                    3, y + 5, 3.6f, 0xFFD8B4FE, false);
            return y + 10;
        }

        // ---------------------------------------------------------- Titres attrayants
        private String titlesText(JSONObject obj, int max) {
            JSONArray titles = obj == null ? null : obj.optJSONArray("titles");
            if (titles == null || titles.length() == 0) return obj == null ? "" : obj.optString("main_title", "Commun");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(max, titles.length()); i++) {
                JSONObject t = titles.optJSONObject(i); if (t == null) continue;
                if (sb.length() > 0) sb.append(" • ");
                sb.append(t.optString("icon")).append(" ").append(t.optString("label"));
            }
            return sb.toString();
        }
        private void titleBadges(Canvas c, JSONObject obj, float x, float y, float w, int max) {
            JSONArray titles = obj == null ? null : obj.optJSONArray("titles");
            if (titles == null) return;
            float cx = x;
            for (int i = 0; i < Math.min(max, titles.length()); i++) {
                JSONObject t = titles.optJSONObject(i); if (t == null) continue;
                String label = t.optString("icon") + " " + t.optString("label");
                float bw = Math.min(w - (cx - x), 7 + label.length() * 1.65f);
                if (bw < 12) break;
                int color = 0xFF37474F;
                try { color = Color.parseColor(t.optString("color", "#FFD166")); } catch (Exception ignored) {}
                card(c, cx, y, bw, 6.5f, color);
                textCenter(c, trunc(label, 18), cx + bw / 2, y + 4.6f, 2.9f, 0xFFD8B4FE, true);
                cx += bw + 1.2f;
            }
        }
        private float drawTitles(Canvas c, float y) {
            anchor46("Guide des titres a", y); text(c, "👑 Guide des titres attrayants", 3, y + 5, 5.2f, Color.WHITE, true);
            JSONArray titles = arr("title_catalog");
            text(c, titles.length() + " titres • cumulables • effets réels", 55, y + 5, 3.5f, 0xFFFFE58A, true);
            y += 9;
            String[] families = {"Toutes", "Prestige", "Source", "Forme", "Rôle", "Personnalité"};
            button(c, 3, y, 45, 9, "Famille : " + families[titleFamily], 0xFF6A1B9A,
                    () -> { titleFamily = (titleFamily + 1) % families.length; titlePage = 0; scroll = 0; invalidate(); });
            button(c, 52, y, 45, 9, "🔍 " + (titleQuery.isEmpty() ? "Chercher un titre" : titleQuery), 0xFF0891B2,
                    () -> textDialog("Chercher un titre", titleQuery, v -> { titleQuery = v; titlePage = 0; scroll = 0; invalidate(); }));
            y += 12;
            List<JSONObject> list = new ArrayList<>();
            String q = titleQuery.toLowerCase(Locale.FRANCE);
            for (int i = 0; i < titles.length(); i++) {
                JSONObject t = titles.optJSONObject(i); if (t == null) continue;
                if (titleFamily > 0 && !families[titleFamily].equals(t.optString("family"))) continue;
                if (!q.isEmpty() && !t.optString("label").toLowerCase(Locale.FRANCE).contains(q)
                        && !t.optString("family").toLowerCase(Locale.FRANCE).contains(q)) continue;
                list.add(t);
            }
            int pages = Math.max(1, (list.size() + 9) / 10);
            titlePage = Math.max(0, Math.min(titlePage, pages - 1));
            text(c, list.size() + " titre(s) • page " + (titlePage + 1) + "/" + pages, 3, y + 4, 3.8f, 0xFF67E8F9, false);
            button(c, 68, y, 13, 8, "◀", 0xFF312E81, () -> { if (titlePage > 0) titlePage--; invalidate(); });
            button(c, 83, y, 13, 8, "▶", 0xFF312E81, () -> { if (titlePage < pages - 1) titlePage++; invalidate(); });
            y += 11;
            for (int i = titlePage * 10; i < Math.min(list.size(), titlePage * 10 + 10); i++) {
                JSONObject t = list.get(i);
                int color = 0xFF37474F; try { color = Color.parseColor(t.optString("color", "#FFD166")); } catch (Exception ignored) {}
                card(c, 3, y, 94, 17, 0xFF17082E); card(c, 3, y, 3, 17, color);
                text(c, t.optString("icon") + " " + t.optString("label") + "  •  " + t.optString("family")
                        + "  •  rareté titre " + t.optInt("rarity"), 8, y + 5.5f, 4.2f, Color.WHITE, true);
                text(c, trunc(t.optString("source") + " • " + t.optString("availability"), 62), 8, y + 10.5f, 3.3f, 0xFFD8B4FE, false);
                text(c, "Effet +" + t.optInt("power_bonus") + "% puissance • échange +" + t.optInt("trade_bonus")
                        + "% • désir bots " + t.optInt("bot_desire") + " • " + trunc(t.optString("effect"), 34),
                        8, y + 15, 3.2f, 0xFFFFE58A, false);
                y += 19;
            }
            button(c, 20, y, 60, 9, "Retour au Monde vivant", 0xFF0891B2,
                    () -> goScreen(SCR_WORLD, "Monde vivant", "Villes, zones et personnages simulés…", "🌍"));
            return y + 13;
        }

        // ------------------------------------------------ Route des 25 îles (11.0, remplace l'archipel)
        private float drawRoute(Canvas c, float y) {
            JSONObject route = state.optJSONObject("route_25");
            anchor46("Route des 25 îles", y); text(c, "🧭 Route des 25 îles finies", 3, y + 5, 5.2f, Color.WHITE, true);
            text(c, "Pas d'archipel infini : une route claire, île après île.", 48, y + 5, 3.5f, 0xFF67E8F9, false);
            y += 9;
            button(c, 3, y, 30, 9, "🕹️ Explorer à pied", 0xFFEF6C00,
                    () -> goScreen(SCR_EXPLORE, "Exploration", "Joystick ou touche ta destination…", "🧭"));
            button(c, 35, y, 30, 9, "🏝️ Mes îles / acheter", 0xFF0891B2,
                    () -> { screen = SCR_ISLANDS; scroll = scrollFor(screen); invalidate(); });
            button(c, 67, y, 30, 9, "🏰 Retour royaume", 0xFF7C3AED,
                    () -> goScreen(SCR_KINGDOM, "Ton royaume", "Habitats et bâtiments…", "🏰"));
            y += 12;
            JSONArray nodes = route == null ? null : route.optJSONArray("nodes");
            float mapY = y, mapH = 86;
            card(c, 2, mapY, 96, mapH, 0xFF0B3D5C);
            // Eau, écume, nuages : profondeur sans recouvrir les nœuds.
            paint.setColor(0x4433B5E5);
            for (int i = 0; i < 30; i++)
                c.drawOval(new RectF((5 + (i * 37 % 88)) * u(), (mapY + 5 + (i * 29 % 74)) * u(),
                        (11 + (i * 37 % 88)) * u(), (mapY + 7 + (i * 29 % 74)) * u()), paint);
            paint.setColor(0x55FFFFFF);
            for (int i = 0; i < 5; i++)
                c.drawOval(new RectF((8 + i * 19) * u(), (mapY + 3 + (i % 2) * 4) * u(),
                        (24 + i * 19) * u(), (mapY + 8 + (i % 2) * 4) * u()), paint);
            if (nodes != null) {
                // Chemin serpentant 5 x 5 : la route se lit d'un coup d'œil.
                float[][] pos = new float[Math.min(25, nodes.length())][2];
                for (int i = 0; i < pos.length; i++) {
                    int row = i / 5, col = i % 5;
                    if (row % 2 == 1) col = 4 - col;
                    pos[i][0] = 11 + col * 19.5f;
                    pos[i][1] = mapY + 11 + row * 16.5f;
                }
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, 0.55f * u()));
                paint.setColor(0xAAFFE58A);
                Path path = new Path();
                for (int i = 0; i < pos.length; i++) {
                    if (i == 0) path.moveTo(pos[i][0] * u(), pos[i][1] * u());
                    else path.lineTo(pos[i][0] * u(), pos[i][1] * u());
                }
                c.drawPath(path, paint);
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < pos.length; i++) {
                    JSONObject n = nodes.optJSONObject(i);
                    if (n == null) continue;
                    boolean owned = n.optBoolean("owned"), current = n.optBoolean("current"), next = n.optBoolean("next");
                    float cx = pos[i][0], cy = pos[i][1];
                    paint.setColor(0x55000000);
                    c.drawOval(new RectF((cx - 7) * u(), (cy + 2.5f) * u(), (cx + 7) * u(), (cy + 6) * u()), paint);
                    paint.setColor(current ? 0xFFFFD54F : owned ? 0xFF22C55E : next ? 0xFFFFB74D : 0xFF312E81);
                    c.drawOval(new RectF((cx - 7.5f) * u(), (cy - 5) * u(), (cx + 7.5f) * u(), (cy + 5) * u()), paint);
                    paint.setColor(owned || next ? 0xFF6D28D9 : 0xFF37474F);
                    c.drawOval(new RectF((cx - 5.5f) * u(), (cy - 4) * u(), (cx + 5.5f) * u(), (cy + 3) * u()), paint);
                    textCenter(c, current ? "📍" : owned ? "🏝️" : next ? "🔓" : "🔒", cx, cy + 1.8f, 4.4f, Color.WHITE, true);
                    textCenterFit(c, (i + 1) + " " + n.optString("name"), cx, cy + 8.6f, 2.5f, Color.WHITE, true, 18.5f);
                    textCenter(c, owned ? (current ? "Tu es ici" : "Route " + n.optInt("travel_cost") + "🪙")
                                    : next ? n.optInt("cost_gems") + "💎 • Niv." + n.optInt("required_level")
                                    : trunc(n.optString("lock_reason"), 18),
                            cx, cy - 6.2f, 2.4f, 0xFFFFE58A, true);
                    final int islandId = n.optInt("island_id");
                    final boolean isOwned = owned, isNext = next;
                    touch(cx - 9, cy - 8, 18, 17, () -> {
                        if (isOwned) {
                            command("route_travel", extra("island_id", islandId), true);
                            goScreen(SCR_EXPLORE, "Arrivée sur l'île", "Déplace ton dresseur au joystick ou au toucher…", "🧭");
                        } else if (isNext) {
                            screen = SCR_ISLANDS; scroll = scrollFor(screen); invalidate();
                        }
                    });
                }
            }
            y += mapH + 4;
            textCenter(c, "Touche une île possédée pour y voyager • la suivante s'achète en gemmes gagnées en jeu",
                    50, y + 4, 3.5f, 0xFF67E8F9, false);
            return y + 10;
        }

        // ------------------------------------------------ Hall de guilde vivant (11.0)
        private float drawGuild(Canvas c, float y) {
            JSONObject guild = state.optJSONObject("guild");
            anchor46("Hall de la Guilde", y); text(c, "🛡️ Hall de la Guilde Leaf", 3, y + 5, 5.4f, Color.WHITE, true);
            text(c, "Membres simulés hors ligne, qui progressent avec toi.", 52, y + 5, 3.4f, 0xFF67E8F9, false);
            y += 9;
            if (guild == null) { textCenter(c, "Guilde en chargement…", 50, y + 8, 4, Color.WHITE, false); return y + 16; }
            // Bannière personnalisable + niveau + boss.
            int[] bannerColors = {0xFFAD1457,0xFF0891B2,0xFF3949AB,0xFFEF6C00,0xFF00838F,0xFF6D28D9,
                    0xFF6A1B9A,0xFFC62828,0xFF312E81,0xFF3B0764,0xFF7C3AED,0xFF311B92};
            int banner = Math.max(0, Math.min(11, guild.optInt("banner")));
            card(c, 3, y, 94, 30, bannerColors[banner]);
            card(c, 4, y + 1, 92, 28, 0xE60A0618);
            text(c, "🚩 " + guild.optString("banner_name") + " • Guilde Niv." + guild.optInt("level")
                    + " • " + guild.optInt("members_count") + " membres", 6, y + 7, 4.6f, Color.WHITE, true);
            text(c, trunc(guild.optString("mission"), 62), 6, y + 13, 3.5f, 0xFFD8B4FE, false);
            bar(c, 6, y + 15.5f, 52, 3.2f,
                    guild.optInt("xp_next") == 0 ? 0 : guild.optInt("xp") / (float) guild.optInt("xp_next"), 0xFFFFD54F);
            text(c, "XP " + guild.optInt("xp") + "/" + guild.optInt("xp_next")
                    + " • Boss " + guild.optInt("boss_hp") + "/" + guild.optInt("boss_max")
                    + " • Guerre " + guild.optInt("war_points") + " pts, " + guild.optInt("war_wins") + " victoires",
                    6, y + 23.5f, 3.5f, 0xFFFFE58A, true);
            button(c, 72, y + 4, 22, 8, "🚩 Bannière", 0xFF6A1B9A,
                    () -> command("guild_banner", null, true));
            button(c, 72, y + 14, 22, 8, "👹 Boss", 0xFFAD1457,
                    () -> { command("guild_boss", null, true); screen = SCR_BATTLE; scroll = scrollFor(screen); });
            y += 34;
            button(c, 3, y, 30, 10, "💰 Donner 250🪙", 0xFFEF6C00,
                    () -> command("guild_donate", null, true));
            button(c, 35, y, 30, 10, "⚔️ Guerre simulée", 0xFFAD1457,
                    () -> { command("guild_war", null, true); screen = SCR_BATTLE; scroll = scrollFor(screen); });
            button(c, 67, y, 30, 10, "🧑 Dresseurs", 0xFF0891B2,
                    () -> { worldTab = 1; goScreen(SCR_WORLD, "Dresseurs simulés", "Profils, decks, objectifs et progression…", "🧑"); });
            y += 14;
            // Membres : avatar, rôle, niveau, contribution, présence, aide.
            anchor46("Membres du hall", y); text(c, "👥 Membres du hall", 3, y + 5, 4.8f, Color.WHITE, true); y += 9;
            JSONArray members = guild.optJSONArray("members");
            if (members != null) for (int i = 0; i < members.length(); i++) {
                JSONObject m = members.optJSONObject(i); if (m == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 19;
                card(c, x, y, 46, 17, m.optBoolean("simulated") ? 0xFF17082E : 0xFF4A148C);
                JSONObject person = new JSONObject();
                try {
                    person.put("avatar_seed", m.optInt("avatar_seed"));
                    person.put("avatar_color", m.optInt("avatar_color"));
                    person.put("name", m.optString("name"));
                } catch (Exception ignored) {}
                drawPerson(c, x + 6, y + 8.5f, 5.2f, person, false);
                text(c, trunc(m.optString("name"), 24), x + 12, y + 5.5f, 3.5f, Color.WHITE, true);
                text(c, trunc(m.optString("role") + " • Niv." + m.optInt("level") + " • "
                        + (m.optBoolean("online") ? "🟢 en ligne" : "⚪ absent"), 30), x + 12, y + 10, 3.0f, 0xFFD8B4FE, false);
                text(c, "Contribution " + m.optInt("contribution") + " • " + trunc(m.optString("activity"), 18),
                        x + 12, y + 14.5f, 2.9f, 0xFFFFE58A, false);
                if (m.optBoolean("simulated")) {
                    final String mid = m.optString("id");
                    button(c, x + 34, y + 2, 10.5f, 6.5f, "🤝 Aider", 0xFF0891B2,
                            () -> command("guild_help", extra("bot_id", mid), true));
                }
                if (i == members.length() - 1) y += 19;
            }
            y += 3;
            // Chat simulé + envoi.
            anchor46("Chat de guilde (si", y); text(c, "💬 Chat de guilde (simulé)", 3, y + 5, 4.8f, Color.WHITE, true); y += 9;
            card(c, 3, y, 94, 34, 0xFFD8B4FE);
            JSONArray chat = guild.optJSONArray("chat");
            int from = chat == null ? 0 : Math.max(0, chat.length() - 5);
            float cy = y + 6;
            if (chat != null) for (int i = from; i < chat.length(); i++) {
                text(c, trunc(chat.optString(i), 68), 6, cy, 3.3f, 0xFFEDE9FE, false);
                cy += 5.6f;
            }
            y += 37;
            button(c, 3, y, 46, 9, "💬 Écrire à la guilde", 0xFF0891B2,
                    () -> textDialog("Message de guilde", "Bonjour la guilde !",
                            v -> command("guild_chat", extra("text", v), true)));
            button(c, 51, y, 46, 9, "👋 Dire bonjour", 0xFF7C3AED,
                    () -> command("guild_chat", extra("text", "Bonjour la guilde, on avance ensemble !"), true));
            y += 13;
            // Quêtes coop + boutique + classement.
            anchor46("Quêtes coopérative", y); text(c, "📜 Quêtes coopératives", 3, y + 5, 4.8f, Color.WHITE, true); y += 9;
            JSONArray quests = guild.optJSONArray("quests");
            if (quests != null) for (int i = 0; i < quests.length(); i++) {
                JSONObject q = quests.optJSONObject(i); if (q == null) continue;
                card(c, 3, y, 94, 15, q.optBoolean("claimed") ? 0xFF37474F : 0xFF1E1B4B);
                text(c, q.optString("name") + " • " + q.optInt("progress") + "/" + q.optInt("goal")
                        + " • +" + q.optInt("gold") + "🪙 +" + q.optInt("gems") + "💎", 6, y + 6.5f, 3.7f, Color.WHITE, true);
                bar(c, 6, y + 9, 58, 2.8f, q.optInt("goal") == 0 ? 0
                        : q.optInt("progress") / (float) q.optInt("goal"), 0xFFFFD54F);
                final String qid = q.optString("id");
                button(c, 70, y + 3.5f, 24, 8,
                        q.optBoolean("claimed") ? "✓ Pris" : q.optBoolean("done") ? "🎁 Réclamer" : "En cours",
                        q.optBoolean("done") && !q.optBoolean("claimed") ? 0xFFEF6C00 : 0xFF312E81,
                        () -> command("guild_quest_claim", extra("quest_id", qid), true));
                y += 17;
            }
            anchor46("Objets de guilde", y);
            button(c, 3, y, 94, 10, "🛍️ Boutique › Objets — objets de guilde (simulés hors ligne)", 0xFFAD1457,
                    () -> openBoutique48(2));
            y += 13;
            anchor46("Classement des gui", y); text(c, "🏆 Classement des guildes (simulé)", 3, y + 5, 4.8f, Color.WHITE, true); y += 9;
            JSONArray ranking = guild.optJSONArray("ranking");
            if (ranking != null) for (int i = 0; i < ranking.length(); i++) {
                JSONObject r = ranking.optJSONObject(i); if (r == null) continue;
                card(c, 3, y, 94, 11, r.optBoolean("simulated") ? 0xFF17082E : 0xFF4A148C);
                text(c, "#" + r.optInt("rank") + "  " + r.optString("name")
                        + (r.optBoolean("simulated") ? " (simulée)" : " (toi)")
                        + " • " + r.optInt("points") + " points", 6, y + 7.5f, 3.8f, Color.WHITE, true);
                y += 13;
            }
            return y + 4;
        }
        // ------------------------------------------------ Îles thématiques 5.0
        private int themeKindOf(JSONObject isl, int fallback) {
            String t = (isl.optString("theme") + " " + isl.optString("theme_name") + " " + isl.optString("name"))
                    .toLowerCase(Locale.FRANCE);
            if (t.contains("volcan") || t.contains("feu") || t.contains("lave") || t.contains("braise")) return 1;
            if (t.contains("glace") || t.contains("givre") || t.contains("neige")) return 2;
            if (t.contains("désert") || t.contains("desert") || t.contains("sable") || t.contains("dune")) return 3;
            if (t.contains("marais") || t.contains("ombre") || t.contains("violet") || t.contains("champi")) return 4;
            if (t.contains("forêt") || t.contains("foret") || t.contains("rivière") || t.contains("riviere") || t.contains("sylvestre")) return 5;
            if (t.contains("pierre") || t.contains("cité") || t.contains("cite") || t.contains("temple") || t.contains("ruine")) return 6;
            if (t.contains("cristal") || t.contains("astral") || t.contains("étoile") || t.contains("etoile")) return 7;
            if (isl.has("theme")) {
                try { return Math.abs(Integer.parseInt(isl.optString("theme").trim())) % 8; }
                catch (Exception ignored) {}
            }
            return Math.abs(fallback) % 8;
        }
        private String bonusTextOf(JSONObject o) {
            String b = o.optString("bonus");
            if (!b.isEmpty() && !b.startsWith("{")) {
                try { double v = Double.parseDouble(b); if (v != 0) return "+" + (v == Math.floor(v) ? (long) v : v) + " %"; }
                catch (Exception e) { return b; }
            }
            JSONObject bo = o.optJSONObject("bonus");
            if (bo != null && bo.length() > 0) return bo.toString().replaceAll("[{}\"]", "").replace(",", " • ");
            StringBuilder sb = new StringBuilder();
            if (o.optDouble("bonus_income_pct") != 0) sb.append("revenus +").append((long) o.optDouble("bonus_income_pct")).append(" %");
            if (o.optDouble("bonus_defense") != 0) { if (sb.length() > 0) sb.append(" • "); sb.append("défense +").append((long) o.optDouble("bonus_defense")); }
            if (o.optDouble("bonus_event_pct") != 0) { if (sb.length() > 0) sb.append(" • "); sb.append("événements +").append((long) o.optDouble("bonus_event_pct")).append(" %"); }
            if (o.optDouble("bonus_pct") != 0) { if (sb.length() > 0) sb.append(" • "); sb.append("+").append((long) o.optDouble("bonus_pct")).append(" %"); }
            return sb.length() == 0 ? "bonus à découvrir" : sb.toString();
        }
        private List<JSONObject> themedIslandsList() {
            List<JSONObject> list = new ArrayList<>();
            JSONArray arr = arr("themed_islands");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(o);
            }
            if (!list.isEmpty()) return list;
            // Repli visuel si le moteur n'a pas encore fourni themed_islands.
            String[][] fb = {
                    {"Prairie Arc-en-ciel", "Prairie", "0"}, {"Île Volcan", "Volcan", "1"},
                    {"Île de Glace", "Glace", "2"}, {"Île Désert", "Désert", "3"},
                    {"Marais Violet", "Marais", "4"}, {"Forêt Rivière", "Forêt", "5"},
                    {"Cité de Pierre", "Pierre", "6"}, {"Île Cristal", "Cristal", "7"}};
            for (int i = 0; i < fb.length; i++)
                list.add(extra("id", i, "name", fb[i][0], "theme", Integer.parseInt(fb[i][2]),
                        "theme_name", fb[i][1], "unlocked", i == 0, "current", i == 0,
                        "cost", i * 2500, "level", i == 0 ? 1 : 0, "bonus", "+" + (i * 5) + " % revenus"));
            return list;
        }
        private void drawCloud(Canvas c, float cx, float cy, float w, int alpha) {
            paint.setColor(0xFFFFFFFF); paint.setAlpha(alpha);
            blob(c, cx, cy, w * 0.5f, w * 0.16f, 0xFFFFFFFF);
            blob(c, cx - w * 0.28f, cy + w * 0.04f, w * 0.3f, w * 0.13f, 0xFFFFFFFF);
            blob(c, cx + w * 0.3f, cy + w * 0.03f, w * 0.32f, w * 0.14f, 0xFFFFFFFF);
            paint.setAlpha(255);
        }
        private void drawThemedIslandArt(Canvas c, float cx, float cy, float w, int kind, boolean locked, int level) {
            float bobI = calmMode() ? 0 : (float) Math.sin(System.currentTimeMillis() / 900.0 + cx) * w * 0.02f;
            cy += bobI;
            int[] tops = {0xFF22C55E, 0xFF4C1D95, 0xFF67E8F9, 0xFFFFCC80, 0xFF4A3B5C, 0xFF6D28D9, 0xFFC4B5FD, 0xFF7CB342};
            int[] sides = {0xFF8D6E63, 0xFF3B0764, 0xFF4FC3F7, 0xFFA78BFA, 0xFF311B4D, 0xFF5D4037, 0xFFA1887F, 0xFF4C1D95};
            int top = locked ? shiftHue(tops[kind], 0, 0.35f, 0.75f) : tops[kind];
            int side = locked ? shiftHue(sides[kind], 0, 0.35f, 0.7f) : sides[kind];
            drawCloud(c, cx, cy + w * 0.42f, w * 1.25f, locked ? 130 : 205);
            // Dessous rocheux en pointe
            Path under = new Path();
            under.moveTo((cx - w * 0.48f) * u(), cy * u());
            under.cubicTo((cx - w * 0.4f) * u(), (cy + w * 0.34f) * u(), (cx - w * 0.12f) * u(), (cy + w * 0.52f) * u(), cx * u(), (cy + w * 0.66f) * u());
            under.cubicTo((cx + w * 0.14f) * u(), (cy + w * 0.5f) * u(), (cx + w * 0.4f) * u(), (cy + w * 0.32f) * u(), (cx + w * 0.48f) * u(), cy * u());
            under.close(); paint.setColor(side); c.drawPath(under, paint);
            paint.setColor(shiftHue(side, 0, 1f, 0.72f));
            for (int i = 0; i < 3; i++) blob(c, cx - w * 0.24f + i * w * 0.24f, cy + w * (0.16f + (i % 2) * 0.1f), w * 0.09f, w * 0.05f, shiftHue(side, 0, 1f, 0.72f));
            blobGrad(c, cx, cy, w * 0.52f, w * 0.2f, top);
            blob(c, cx, cy - w * 0.03f, w * 0.42f, w * 0.14f, shiftHue(top, 0, 0.95f, 1.12f));
            float gy = cy - w * 0.1f;
            switch (kind) {
                case 0: { // arc-en-ciel + arbre + mare
                    int[] rb = {0xFFEF5350, 0xFFFFA726, 0xFFFFEE58, 0xFF22C55E, 0xFF42A5F5};
                    paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1.4f, w * 0.035f * u()));
                    for (int i = 0; i < rb.length; i++) {
                        paint.setColor(rb[i]); paint.setAlpha(locked ? 110 : 220);
                        c.drawArc(new RectF((cx - w * (0.34f - i * 0.035f)) * u(), (gy - w * (0.34f - i * 0.035f)) * u(),
                                (cx + w * (0.34f - i * 0.035f)) * u(), (gy + w * 0.2f) * u()), 180, 180, false, paint);
                    }
                    paint.setStyle(Paint.Style.FILL); paint.setAlpha(255);
                    drawTree(c, cx - w * 0.3f, gy, w * 0.16f, 0xFF7C3AED);
                    blob(c, cx + w * 0.18f, cy - w * 0.02f, w * 0.16f, w * 0.06f, 0xFF4FC3F7);
                    break; }
                case 1: { // volcan + lave
                    spikeAt(c, cx, gy + w * 0.05f, 0, -w * 0.5f, w * 0.3f, 0xFF5D4037);
                    blob(c, cx, gy - w * 0.42f, w * 0.13f, w * 0.06f, 0xFFFF5722);
                    strokeCurve(c, cx, gy - w * 0.4f, cx + w * 0.12f, gy - w * 0.15f, cx + w * 0.2f, gy + w * 0.05f, cx + w * 0.3f, cy + w * 0.12f, w * 0.06f, 0xFFFF7043);
                    blob(c, cx - w * 0.3f, gy - w * 0.02f, w * 0.12f, w * 0.07f, 0xFF37474F);
                    break; }
                case 2: { // pics de glace
                    for (int i = 0; i < 4; i++)
                        spikeAt(c, cx - w * 0.32f + i * w * 0.2f, gy + w * 0.06f, (i % 2 == 0 ? -w * 0.04f : w * 0.05f), -w * (0.3f + (i % 3) * 0.12f), w * 0.09f, i % 2 == 0 ? 0xFF22D3EE : 0xFFE1F5FE);
                    blob(c, cx + w * 0.1f, cy, w * 0.3f, w * 0.08f, 0xFF4FC3F7);
                    break; }
                case 3: { // dunes + cactus
                    blob(c, cx - w * 0.15f, gy + w * 0.04f, w * 0.34f, w * 0.12f, 0xFFFFE082);
                    blob(c, cx + w * 0.22f, gy + w * 0.08f, w * 0.28f, w * 0.1f, 0xFFFFCC80);
                    strokeCurve(c, cx + w * 0.28f, gy + w * 0.05f, cx + w * 0.28f, gy - w * 0.25f, cx + w * 0.28f, gy - w * 0.35f, cx + w * 0.28f, gy - w * 0.42f, w * 0.09f, 0xFF7C3AED);
                    strokeCurve(c, cx + w * 0.28f, gy - w * 0.22f, cx + w * 0.42f, gy - w * 0.22f, cx + w * 0.42f, gy - w * 0.36f, cx + w * 0.42f, gy - w * 0.42f, w * 0.07f, 0xFF7C3AED);
                    break; }
                case 4: { // champignons violets + tentacule
                    for (int i = 0; i < 3; i++) {
                        float mx = cx - w * 0.3f + i * w * 0.28f;
                        blob(c, mx, gy - w * 0.08f, w * 0.05f, w * 0.12f, 0xFFD1C4E9);
                        blob(c, mx, gy - w * 0.2f, w * 0.15f, w * 0.09f, 0xFF8E24AA);
                        blob(c, mx - w * 0.05f, gy - w * 0.22f, w * 0.03f, w * 0.025f, 0xFF67E8F9);
                    }
                    strokeCurve(c, cx + w * 0.38f, cy, cx + w * 0.5f, gy - w * 0.2f, cx + w * 0.34f, gy - w * 0.42f, cx + w * 0.2f, gy - w * 0.38f, w * 0.07f, 0xFF7B1FA2);
                    break; }
                case 5: { // forêt + rivière en cascade
                    drawTree(c, cx - w * 0.32f, gy, w * 0.2f, 0xFF6D28D9);
                    drawTree(c, cx + w * 0.3f, gy - w * 0.02f, w * 0.17f, 0xFF7C3AED);
                    spikeAt(c, cx + w * 0.02f, gy + w * 0.02f, 0, -w * 0.42f, w * 0.16f, 0xFF33691E);
                    strokeCurve(c, cx + w * 0.02f, gy - w * 0.3f, cx - w * 0.1f, gy - w * 0.05f, cx + w * 0.08f, cy + w * 0.08f, cx + w * 0.02f, cy + w * 0.42f, w * 0.07f, 0xFF29B6F6);
                    break; }
                case 6: { // temple de pierre
                    paint.setColor(0xFFEFEBE9);
                    c.drawRect((cx - w * 0.34f) * u(), (gy - w * 0.34f) * u(), (cx + w * 0.34f) * u(), (gy - w * 0.26f) * u(), paint);
                    for (int i = 0; i < 4; i++)
                        c.drawRect((cx - w * 0.3f + i * w * 0.18f) * u(), (gy - w * 0.26f) * u(),
                                (cx - w * 0.22f + i * w * 0.18f) * u(), gy * u(), paint);
                    spikeAt(c, cx, gy - w * 0.34f, 0, -w * 0.2f, w * 0.36f, 0xFFC4B5FD);
                    break; }
                default: { // cristaux
                    for (int i = 0; i < 4; i++)
                        spikeAt(c, cx - w * 0.3f + i * w * 0.19f, gy + w * 0.05f, (i % 2 == 0 ? -w * 0.06f : w * 0.07f),
                                -w * (0.32f + (i % 3) * 0.14f), w * 0.1f, i % 2 == 0 ? 0xFFF48FB1 : 0xFF80DEEA);
                    drawTree(c, cx + w * 0.34f, gy, w * 0.13f, 0xFF22C55E);
                    break; }
            }
            if (level > 1) {
                paint.setColor(0xFFFFD54F);
                for (int i = 0; i < Math.min(5, level); i++)
                    c.drawCircle((cx - w * 0.24f + i * w * 0.12f) * u(), (cy + w * 0.3f) * u(), w * 0.035f * u(), paint);
            }
            if (locked) textCenter(c, "🔒", cx, cy - w * 0.05f, w * 0.34f, Color.WHITE, true);
        }
        private float drawThemedIslands(Canvas c, float y) {
            anchor46("Îles flottantes th", y); text(c, "☁️ Îles flottantes thématiques", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            List<JSONObject> list = themedIslandsList();
            themedSelected = Math.max(0, Math.min(themedSelected, list.size() - 1));
            // Carte ciel avec les 8 îles
            float mapY = y, mapH = 76;
            card(c, 2, mapY, 96, mapH, 0xFF7EC8E3);
            paint.setColor(0xFFA8DCF0); c.drawRect(2 * u(), mapY * u(), 98 * u(), (mapY + mapH * 0.55f) * u(), paint);
            drawCloud(c, 16, mapY + 12, 22, 170); drawCloud(c, 84, mapY + 9, 26, 150);
            drawCloud(c, 50, mapY + mapH - 7, 34, 190); drawCloud(c, 12, mapY + mapH - 14, 20, 150);
            float[][] pos = {{20, 24}, {50, 15}, {80, 24}, {34, 40}, {67, 40}, {18, 58}, {50, 60}, {82, 58}};
            for (int i = 0; i < Math.min(8, list.size()); i++) {
                JSONObject isl = list.get(i);
                float cx = pos[i][0], cy = mapY + pos[i][1];
                boolean unlocked = isl.optBoolean("unlocked") || isl.optBoolean("owned");
                if (i == themedSelected) {
                    paint.setColor(0xFFFFD54F); paint.setAlpha(120);
                    c.drawCircle(cx * u(), (cy - 2) * u(), 13.5f * u(), paint); paint.setAlpha(255);
                }
                drawThemedIslandArt(c, cx, cy, 21, themeKindOf(isl, i), !unlocked, isl.optInt("level"));
                textCenter(c, trunc(isl.optString("name"), 17), cx, cy + 12.5f, 2.9f, 0xFFD8B4FE, true);
                if (isl.optBoolean("current")) textCenter(c, "📍 tu es ici", cx, cy - 13, 2.9f, 0xFFB71C1C, true);
                final int idx = i;
                touch(cx - 12, cy - 12, 24, 26, () -> { themedSelected = idx; invalidate(); });
            }
            y += mapH + 3;
            // Détail de l'île choisie
            JSONObject sel = list.get(themedSelected);
            boolean selUnlocked = sel.optBoolean("unlocked") || sel.optBoolean("owned");
            final int selId = sel.optInt("id", themedSelected);
            card(c, 3, y, 94, 30, sel.optBoolean("current") ? 0xFF6D28D9 : 0xFF1E1B4B);
            drawThemedIslandArt(c, 17, y + 14, 22, themeKindOf(sel, themedSelected), !selUnlocked, sel.optInt("level"));
            text(c, trunc(sel.optString("name"), 30) + (sel.optBoolean("current") ? "  📍" : ""), 32, y + 7, 4.6f, Color.WHITE, true);
            text(c, trunc((sel.optString("theme_name").isEmpty() ? sel.optString("theme") : sel.optString("theme_name"))
                    + " • Niveau " + sel.optInt("level") + " • " + bonusTextOf(sel), 48), 32, y + 13, 3.5f, 0xFFD8B4FE, false);
            if (!selUnlocked) {
                long cost = sel.optLong("unlock_gems", sel.optLong("cost_gems"));
                button(c, 32, y + 17, 60, 9.5f, "🔓 Acheter — " + cost + " 💎", 0xFFEF6C00,
                        () -> confirmDialog("Débloquer " + sel.optString("name") + " ?",
                                "Pour " + cost + " gemmes gagnées en jeu.", () -> command("island_unlock", extra("island_id", selId, "confirm", true), true)));
            } else {
                if (!sel.optBoolean("current"))
                    button(c, 32, y + 17, 28, 9.5f, "✈️ Voyager ici", 0xFF7C3AED,
                            () -> command("island_travel", extra("island_id", selId), true));
                button(c, sel.optBoolean("current") ? 32 : 63, y + 17, sel.optBoolean("current") ? 60 : 29, 9.5f,
                        "⬆ Améliorer " + sel.optLong("upgrade_cost", sel.optLong("cost")) + "🪙", 0xFF3949AB,
                        () -> command("island_upgrade", extra("island_id", selId), true));
            }
            y += 34;
            // Toutes les îles en cartes
            for (int i = 0; i < list.size(); i++) {
                JSONObject isl = list.get(i);
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 42;
                boolean unlocked = isl.optBoolean("unlocked") || isl.optBoolean("owned");
                card(c, x, y, 46, 40, i == themedSelected ? 0xFF6D28D9 : unlocked ? 0xFF1E1B4B : 0xFF37474F);
                drawThemedIslandArt(c, x + 23, y + 13, 24, themeKindOf(isl, i), !unlocked, isl.optInt("level"));
                textCenter(c, trunc(isl.optString("name"), 22), x + 23, y + 25.5f, 3.6f, Color.WHITE, true);
                textCenter(c, trunc("Niv." + isl.optInt("level") + " • " + bonusTextOf(isl), 30), x + 23, y + 29.5f, 2.9f, 0xFFD8B4FE, false);
                final int id = isl.optInt("id", i);
                final int idx = i;
                touch(x, y, 46, 30, () -> { themedSelected = idx; invalidate(); });
                if (!unlocked) {
                    button(c, x + 3, y + 31.5f, 40, 7.5f, "🔓 " + isl.optLong("unlock_gems", isl.optLong("cost_gems")) + " 💎", 0xFFEF6C00,
                            () -> { themedSelected = idx;
                                    confirmDialog("Débloquer " + isl.optString("name") + " ?",
                                            "Pour " + isl.optLong("unlock_gems", isl.optLong("cost_gems")) + " gemmes gagnées en jeu.",
                                            () -> command("island_unlock", extra("island_id", id, "confirm", true), true)); });
                } else {
                    if (!isl.optBoolean("current"))
                        button(c, x + 3, y + 31.5f, 19, 7.5f, "✈️ Voyager", 0xFF7C3AED,
                                () -> command("island_travel", extra("island_id", id), true));
                    else textCenter(c, "📍 actuelle", x + 12.5f, y + 36.5f, 3.2f, 0xFFFFE58A, true);
                    button(c, x + 24, y + 31.5f, 19, 7.5f, "⬆ Améliorer", 0xFF3949AB,
                            () -> command("island_upgrade", extra("island_id", id), true));
                }
                if (i == list.size() - 1) y += 42;
            }
            y += 3;
            button(c, 3, y, 46, 9, "🧭 Route 25 îles", 0xFF0891B2, () -> { screen = SCR_ROUTE; scroll = scrollFor(screen); invalidate(); });
            button(c, 51, y, 46, 9, "🗼 Tours gardiennes", 0xFF6A1B9A, () -> goScreen(SCR_TOWERS, "Tours gardiennes", "Gardiens élémentaires du royaume…", "🗼"));
            return y + 13;
        }

        // ------------------------------------------------ Tours gardiennes 5.0
        private List<JSONObject> guardianTowersList() {
            List<JSONObject> list = new ArrayList<>();
            JSONArray arr = arr("guardian_towers");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(o);
            }
            if (!list.isEmpty()) return list;
            int n = Math.max(1, Math.min(10, arr("elements").length() == 0 ? 10 : arr("elements").length()));
            for (int e = 0; e < n; e++)
                list.add(extra("element", e, "level", 0, "dragon_id", -1, "cost", 1500 + e * 500,
                        "bonus_income_pct", 0, "bonus_defense", 0, "bonus_event_pct", 0));
            return list;
        }
        private void drawGuardianTowerArt(Canvas c, float cx, float baseY, float w, float h,
                                          int element, int level, JSONObject dragon) {
            int ec = elementColor(element), ec2 = elementColor2(element);
            float tw = w * 0.52f;
            drawCloud(c, cx, baseY + 1.5f, w * 1.15f, 165);
            // Corps de pierre segmenté, légèrement conique
            Path body = new Path();
            body.moveTo((cx - tw / 2) * u(), baseY * u());
            body.cubicTo((cx - tw * 0.46f) * u(), (baseY - h * 0.45f) * u(), (cx - tw * 0.4f) * u(), (baseY - h * 0.8f) * u(), (cx - tw * 0.38f) * u(), (baseY - h) * u());
            body.lineTo((cx + tw * 0.38f) * u(), (baseY - h) * u());
            body.cubicTo((cx + tw * 0.4f) * u(), (baseY - h * 0.8f) * u(), (cx + tw * 0.46f) * u(), (baseY - h * 0.45f) * u(), (cx + tw / 2) * u(), baseY * u());
            body.close();
            paint.setShader(new LinearGradient((cx - tw / 2) * u(), 0, (cx + tw / 2) * u(), 0,
                    0xFFB0A49A, 0xFF6D6259, Shader.TileMode.CLAMP));
            c.drawPath(body, paint); paint.setShader(null);
            c.save(); c.clipPath(body);
            paint.setColor(0x55000000);
            for (int i = 1; i < 5; i++) c.drawRect((cx - tw / 2) * u(), (baseY - h * i / 5f) * u(), (cx + tw / 2) * u(), (baseY - h * i / 5f + 0.7f) * u(), paint);
            paint.setColor(ec); paint.setAlpha(90);
            c.drawRect((cx - tw / 2) * u(), (baseY - h) * u(), (cx + tw / 2) * u(), (baseY - h * 0.82f) * u(), paint);
            paint.setAlpha(255);
            // Fenêtre lumineuse
            blob(c, cx, baseY - h * 0.62f, tw * 0.14f, h * 0.09f, 0xFFFFE082);
            blob(c, cx, baseY - h * 0.3f, tw * 0.11f, h * 0.07f, ec2);
            c.restore();
            // Bannière élémentaire
            Path banner = new Path();
            banner.moveTo((cx - tw * 0.2f) * u(), (baseY - h * 0.98f) * u());
            banner.lineTo((cx + tw * 0.2f) * u(), (baseY - h * 0.98f) * u());
            banner.lineTo((cx + tw * 0.2f) * u(), (baseY - h * 0.72f) * u());
            banner.lineTo(cx * u(), (baseY - h * 0.8f) * u());
            banner.lineTo((cx - tw * 0.2f) * u(), (baseY - h * 0.72f) * u());
            banner.close(); paint.setColor(ec); c.drawPath(banner, paint);
            blob(c, cx, baseY - h * 0.9f, tw * 0.09f, tw * 0.09f, Color.WHITE);
            // Créneaux + cristal sommital
            paint.setColor(0xFF8D8178);
            for (int i = 0; i < 4; i++)
                c.drawRect((cx - tw * 0.42f + i * tw * 0.23f) * u(), (baseY - h - h * 0.07f) * u(),
                        (cx - tw * 0.42f + i * tw * 0.23f + tw * 0.15f) * u(), (baseY - h) * u(), paint);
            float pulse = calmMode() ? 1f : 1f + (float) Math.sin(System.currentTimeMillis() / 600.0 + element) * 0.1f;
            spikeAt(c, cx, baseY - h - h * 0.06f, 0, -h * 0.24f * pulse, tw * 0.13f, ec2);
            blob(c, cx, baseY - h - h * 0.14f, tw * 0.06f, tw * 0.06f, Color.WHITE);
            if (dragon != null) {
                // Queue enroulée autour de la tour + gardien posé au sommet
                JSONObject sp = speciesOf(dragon.optString("species"));
                strokeCurve(c, cx - tw * 0.55f, baseY - h * 0.22f, cx + tw * 0.2f, baseY - h * 0.34f,
                        cx + tw * 0.62f, baseY - h * 0.5f, cx - tw * 0.1f, baseY - h * 0.62f, w * 0.07f,
                        shiftHue(ec, 0, 1f, 0.85f));
                strokeCurve(c, cx - tw * 0.1f, baseY - h * 0.62f, cx - tw * 0.66f, baseY - h * 0.74f,
                        cx - tw * 0.3f, baseY - h * 0.92f, cx + tw * 0.25f, baseY - h * 0.98f, w * 0.06f, ec);
                drawDragonEx(c, cx, baseY - h - h * 0.12f, w * 0.27f, sp, dragon.optInt("stage"), false, dragon);
            } else {
                textCenter(c, "perchoir libre", cx, baseY - h - h * 0.16f, 2.9f, 0xFFECEFF1, false);
            }
            if (level > 0) {
                paint.setColor(0xFFFFD54F);
                for (int i = 0; i < Math.min(5, level); i++)
                    c.drawCircle((cx - tw * 0.32f + i * tw * 0.16f) * u(), (baseY + 0.8f) * u(), w * 0.035f * u(), paint);
            }
        }
        private float drawGuardianTowers(Canvas c, float y) {
            anchor46("Tours gardiennes", y); text(c, "🗼 Tours gardiennes", 3, y + 5, 5.2f, Color.WHITE, true);
            text(c, "un gardien par élément", 58, y + 5, 3.6f, 0xFF67E8F9, false);
            y += 9;
            List<JSONObject> towers = guardianTowersList();
            if (towerPickElement >= 0) {
                card(c, 3, y, 94, 13, 0xFF4A148C);
                textCenter(c, "Choisis le gardien " + elementName(towerPickElement) + " (élément compatible)",
                        50, y + 8.5f, 4.1f, Color.WHITE, true);
                y += 16;
                List<JSONObject> compat = new ArrayList<>(), others = new ArrayList<>();
                JSONArray dragons = arr("dragons");
                for (int i = 0; i < dragons.length(); i++) {
                    JSONObject d = dragons.optJSONObject(i); if (d == null) continue;
                    JSONObject sp = speciesOf(d.optString("species"));
                    if (d.optInt("element") == towerPickElement || sp.optInt("element2", -1) == towerPickElement) compat.add(d);
                    else others.add(d);
                }
                List<JSONObject> show = compat.isEmpty() ? others : compat;
                if (compat.isEmpty())
                    textCenter(c, "Aucun dragon de cet élément : le moteur dira si un autre peut garder.", 50, y + 5, 3.5f, 0xFFFFE58A, false);
                y += compat.isEmpty() ? 9 : 1;
                int shown = Math.min(8, show.size());
                for (int i = 0; i < shown; i++) {
                    JSONObject d = show.get(i);
                    JSONObject sp = speciesOf(d.optString("species"));
                    float x = (i % 2 == 0) ? 3 : 51;
                    if (i % 2 == 0 && i > 0) y += 19;
                    card(c, x, y, 46, 17, 0xFF1E1B4B);
                    drawDragonEx(c, x + 10.5f, y + 9.5f, 5.7f, sp, d.optInt("stage"), false, d);
                    text(c, trunc(d.optString("name"), 15) + " Niv." + d.optInt("level"), x + 18, y + 7, 3.6f, Color.WHITE, true);
                    text(c, trunc(elementName(d.optInt("element")) + " • " + planNameOf(sp) + " • " + titlesText(d, 1), 28),
                            x + 18, y + 12.5f, 2.9f, 0xFFD8B4FE, false);
                    final int did = d.optInt("id"), el = towerPickElement;
                    touch(x, y, 46, 17, () -> {
                        command("tower_assign", extra("element", el, "dragon_id", did), true);
                        towerPickElement = -1; invalidate();
                    });
                    if (i == shown - 1) y += 19;
                }
                if (show.isEmpty()) { textCenter(c, "Aucun dragon pour l'instant.", 50, y + 6, 3.8f, Color.WHITE, false); y += 12; }
                button(c, 25, y, 50, 9, "✖ Annuler le choix", 0xFF312E81,
                        () -> { towerPickElement = -1; invalidate(); });
                y += 13;
            }
            for (int i = 0; i < towers.size(); i++) {
                JSONObject tw = towers.get(i);
                int element = tw.optInt("element", i);
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 62;
                JSONObject guardian = tw.optInt("dragon_id", -1) >= 0 ? dragonById(tw.optInt("dragon_id")) : null;
                card(c, x, y, 46, 60, guardian != null ? 0xFF2E4A5C : 0xFF37474F);
                card(c, x, y, 46, 3, elementColor(element));
                textCenter(c, elementName(element) + " • Niv." + tw.optInt("level"), x + 23, y + 8, 4, Color.WHITE, true);
                drawGuardianTowerArt(c, x + 23, y + 44, 30, 22, element, tw.optInt("level"), guardian);
                textCenter(c, guardian == null ? "Aucun gardien" : trunc("🛡️ " + guardian.optString("name") + " Niv." + guardian.optInt("level"), 26),
                        x + 23, y + 47.5f, 3.3f, guardian == null ? 0xFF94A3B8 : 0xFFFFE58A, true);
                textCenter(c, trunc(bonusTextOf(tw), 34), x + 23, y + 51.5f, 2.9f, 0xFFD8B4FE, false);
                final int el = element;
                if (guardian == null) {
                    button(c, x + 3, y + 53, 19, 6.5f, "🛡️ Assigner", 0xFF7C3AED,
                            () -> { towerPickElement = el; scroll = 0; invalidate(); });
                } else {
                    button(c, x + 3, y + 53, 19, 6.5f, "↩ Retirer", 0xFFAD1457,
                            () -> command("tower_unassign", extra("element", el), true));
                }
                button(c, x + 24, y + 53, 19, 6.5f, "⬆ " + tw.optLong("cost") + "🪙", 0xFF3949AB,
                        () -> command("tower_upgrade", extra("element", el), true));
                if (i == towers.size() - 1) y += 62;
            }
            y += 3;
            button(c, 3, y, 46, 9, "🌍 Monde ouvert", 0xFF0891B2, () -> goScreen(SCR_THEMED, "Monde ouvert", "Pets sauvages et îles à acheter sur place…", "🌍"));
            button(c, 51, y, 46, 9, "🏰 Royaume", 0xFF7C3AED, () -> { screen = SCR_KINGDOM; scroll = scrollFor(screen); invalidate(); });
            return y + 13;
        }

        // ---------------------------------------------------------- Intérieur
        private float drawInterior(Canvas c, float y) {
            if (!interiorBuildingId.isEmpty()) {
                String[] def = buildingDef(interiorBuildingId);
                int el = Math.floorMod(interiorBuildingId.hashCode(), 10);
                card(c, 3, y, 94, 54, 0xF20A0618);
                textCenter(c, def[0], 50, y+15, 11, Color.WHITE, true);
                textCenterFit(c, interiorBuildingLabel, 50, y+24, 5.4f, 0xFFFFE58A, true, 88);
                textCenterFit(c, def[1], 50, y+31, 4.3f, Color.WHITE, true, 88);
                textCenterFit(c, def[2], 50, y+38, 3.7f, 0xFF67E8F9, false, 88);
                JSONArray dragons = arr("dragons");
                if (dragons.length()>0) { JSONObject d=dragons.optJSONObject(0); if(d!=null) drawDragonEx(c,20,y+46,8,speciesOf(d.optString("species")),d.optInt("stage"),false,d); }
                textCenter(c, "✦  ◆  ✦", 72, y+47, 5, 0xFFFFD54F, true);
                y += 58;
                final String bid = interiorBuildingId;
                button(c, 3, y, 46, 11, def[3], 0xFFAD1457, () -> performBuildingAction(bid));
                button(c, 51, y, 46, 11, "⬆ Améliorer ce bâtiment", 0xFF7C3AED,
                        () -> { command("building16_upgrade",extra("id",buildingUpgradeId(bid)),true); syncWorld3D(true); });
                y += 14;
                button(c, 3, y, 46, 10, "🏰 Retour base 3D", 0xFF0891B2,
                        () -> goScreen(SCR_WORLD3D,"Base Leaf 3D","Orbite, zoom, placement…","🏰"));
                button(c, 51, y, 46, 10, "🏗️ Manipuler / stocker", 0xFF3949AB,
                        () -> goScreen(SCR_KINGDOM16,"Royaume manipulable","Stats, placement…","🏗️"));
                return y + 14;
            }
            JSONObject in = state.optJSONObject("interior");
            if (in == null || !in.optBoolean("active")) {
                textCenter(c, "Entre dans un bâtiment ou un décor depuis Îles / Route / Explorer", 50, y + 12, 4.5f, Color.WHITE, true);
                button(c, 20, y + 22, 60, 10, "🧭 Route des 25 îles", 0xFF0891B2, () -> { screen = SCR_ROUTE; scroll = scrollFor(screen); invalidate(); });
                return y + 40;
            }
            card(c, 3, y, 94, 52, 0xFF1E1B4B);
            paint.setColor(0xFF4C1D95); c.drawRect(8 * u(), (y + 34) * u(), 92 * u(), (y + 50) * u(), paint);
            paint.setColor(0xFFFFE58A); c.drawCircle(82 * u(), (y + 12) * u(), 5 * u(), paint);
            textCenter(c, decorEmoji(in.optString("item")) + " " + in.optString("label"), 50, y + 9, 5.2f, Color.WHITE, true);
            textCenter(c, in.optString("room") + " • pièce " + (in.optInt("room_index") + 1) + "/3", 50, y + 16, 4.2f, 0xFFFFE58A, true);
            textCenter(c, "🧑 " + in.optString("npc") + " (dresseur simulé)", 50, y + 24, 4, Color.WHITE, false);
            textCenter(c, "Le hasard change selon le lieu, l'heure et tes visites.", 50, y + 31, 3.6f, 0xFFC4B5FD, false);
            JSONArray dragons = arr("dragons");
            if (dragons.length() > 0) { JSONObject d = dragons.optJSONObject(0); if (d != null) drawDragonEx(c, 24, y + 42, 9, speciesOf(d.optString("species")), d.optInt("stage"), false, d); }
            textCenter(c, "🎁  🗝️  ✨  📜", 68, y + 44, 6, Color.WHITE, true);
            y += 56;
            String[] choices = {"🎲 Explorer le hasard", "💬 Parler / aider", "🎮 Mini-jeu / atelier", "🔎 Chercher un secret"};
            for (int i = 0; i < choices.length; i++) {
                final int choice = i;
                button(c, i % 2 == 0 ? 3 : 51, y + (i / 2) * 13, 46, 10, choices[i], i == 0 ? 0xFF8E24AA : i == 1 ? 0xFF0891B2 : i == 2 ? 0xFFEF6C00 : 0xFF3949AB,
                        () -> command("interior_action", extra("choice", choice), true));
            }
            y += 29;
            button(c, 20, y, 60, 10, "🚪 Ressortir sur l'île", 0xFF312E81,
                    () -> { command("interior_exit", null, false); screen = SCR_ROUTE; scroll = scrollFor(screen); invalidate(); });
            return y + 14;
        }

        // ---------------------------------------------------------- Monde vivant
        private float drawAgesKingdom(Canvas c, float y) {
            JSONObject kingdom = state.optJSONObject("kingdom");
            JSONObject museum = state.optJSONObject("museum");
            anchor46("Âges, histoire & r", y); text(c, "🏰 Âges, histoire & royaumes", 3, y + 5, 5.4f, Color.WHITE, true);
            text(c, "Puissance " + (kingdom==null?0:kingdom.optInt("power")) + " • 🏆 " + (kingdom==null?0:kingdom.optInt("trophies"))
                    + (kingdom!=null&&kingdom.optBoolean("shield_active") ? " • 🛡️ Bouclier actif" : ""),
                    58, y + 5, 3.6f, 0xFFFFE58A, true);
            y += 8;
            // Frise des 8 ères
            JSONArray eras = arr("eras");
            for (int i = 0; i < eras.length(); i++) {
                JSONObject e = eras.optJSONObject(i); if (e == null) continue;
                float x = 2 + i * 12.1f;
                boolean unlocked = e.optBoolean("unlocked"), current = e.optBoolean("current");
                card(c, x, y, 11.3f, 25, current ? 0xFFAD1457 : unlocked ? 0xFF1E1B4B : 0xFF37474F);
                String[] icons = {"🦴","🏛️","🏰","🎨","⚙️","🏙️","🤖","🌌"};
                textCenter(c, icons[i%8], x+5.65f, y+8, 5.5f, Color.WHITE, true);
                textCenter(c, fit(e.optString("name"), 10.8f, 2.7f), x+5.65f, y+14, 2.7f, Color.WHITE, true);
                textCenter(c, unlocked ? (current ? "✓ Ici" : "Voyager") : "Niv."+e.optInt("required_level"), x+5.65f, y+19, 2.6f, 0xFFFFE58A, true);
                textCenter(c, unlocked ? "" : e.optInt("unlock_cost")+"🪙", x+5.65f, y+23, 2.5f, Color.WHITE, false);
                final int era = e.optInt("id");
                touch(x, y, 11.3f, 25, () -> command(unlocked ? "era_travel" : "era_unlock", extra("era", era), true));
            }
            y += 28;
            JSONObject curEra = eras.optJSONObject(state.optInt("current_era"));
            if (curEra != null) {
                card(c, 3, y, 94, 13, 0xFF17082E);
                text(c, fit(curEra.optString("name") + " • " + curEra.optString("skin") + " — " + curEra.optString("desc"), 90, 3.5f),
                        6, y+8.5f, 3.5f, Color.WHITE, false);
                y += 16;
            }
            // Archétypes résumé + accès index filtré
            JSONObject counters = state.optJSONObject("counters");
            card(c, 3, y, 94, 15, 0xFF4A148C);
            text(c, "🐾 " + (counters==null?1000:counters.optInt("archetypes")) + " archétypes • "
                    + (counters==null?50:counters.optInt("creature_kinds")) + " types : dragon, licorne, insecte, phénix… chacun son talent, rôle, habitat et accessoire",
                    6, y+9.5f, 3.5f, Color.WHITE, true);
            y += 18;
            button(c, 3, y, 30, 9, "📖 Index par type", 0xFF3949AB,
                    () -> goScreen(SCR_INDEX, "Index des archétypes", "Filtre par type, ère, plan et titre…", "📖"));
            button(c, 35, y, 30, 9, "🛡️ Vague de défense", 0xFFEF6C00,
                    () -> command("defense_wave", null, true));
            button(c, 67, y, 30, 9, "🏛️ Musée (" + (museum==null?0:museum.optInt("artifact_total")) + " artefacts)", 0xFF8E24AA,
                    () -> command("museum_donate", null, true));
            y += 12;
            // Bâtiments du royaume (amélioration sans plafond pratique)
            text(c, "🏰 Royaume défensif — améliorable jusqu'à l'infini", 3, y+5, 4.8f, Color.WHITE, true);
            y += 8;
            JSONArray buildings = kingdom == null ? new JSONArray() : kingdom.optJSONArray("buildings");
            if (buildings != null) for (int i = 0; i < buildings.length(); i++) {
                JSONObject b = buildings.optJSONObject(i); if (b == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 20;
                card(c, x, y, 46, 18, 0xFF1E1B4B);
                text(c, fit(b.optString("name") + " • Niv." + b.optInt("level"), 42, 3.8f), x+3, y+6, 3.8f, Color.WHITE, true);
                text(c, fit(b.optString("desc"), 42, 3f), x+3, y+11, 3f, 0xFFD8B4FE, false);
                final String bid = b.optString("id");
                button(c, x+24, y+12, 20, 5.5f, "⬆ " + b.optLong("cost") + "🪙", 0xFF7C3AED,
                        () -> command("kingdom_upgrade", extra("id", bid), true));
                if (i == buildings.length()-1) y += 20;
            }
            y += 3;
            // Héros
            JSONObject hero = kingdom == null ? null : kingdom.optJSONObject("hero");
            text(c, "🦸 Héros du royaume" + (hero==null?"":" • puissance " + hero.optInt("power")), 3, y+5, 4.8f, Color.WHITE, true);
            y += 8;
            String[][] heroBtns = {{"level","Niveau"},{"talent","Talent"},{"equipment","Équipement"},{"rune","Rune"}};
            for (int i = 0; i < 4; i++) {
                final String kind = heroBtns[i][0];
                int lvl = hero == null ? 0 : hero.optInt(kind);
                button(c, 3+i*24.2f, y, 23, 9, "⬆ " + heroBtns[i][1] + " " + lvl, 0xFF5E35B1,
                        () -> command("hero_upgrade", extra("kind", kind), true));
            }
            y += 12;
            // Royaumes rivaux simulés : visiter / reconnaître / raid
            text(c, "👑 Royaumes rivaux simulés — visiter et combattre", 3, y+5, 4.8f, Color.WHITE, true);
            y += 8;
            JSONArray rivals = arr("rival_kingdoms");
            int pages = Math.max(1, (rivals.length()+5)/6);
            if (rivalPage >= pages) rivalPage = pages-1;
            button(c, 35, y, 14, 8, "◀", 0xFF312E81, () -> { if (rivalPage>0) rivalPage--; invalidate(); });
            textCenter(c, "Page " + (rivalPage+1) + "/" + pages, 58, y+5.5f, 3.6f, Color.WHITE, true);
            button(c, 70, y, 14, 8, "▶", 0xFF312E81, () -> { if (rivalPage<pages-1) rivalPage++; invalidate(); });
            y += 10;
            for (int i = rivalPage*6; i < Math.min(rivals.length(), rivalPage*6+6); i++) {
                JSONObject r = rivals.optJSONObject(i); if (r == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > rivalPage*6) y += 24;
                card(c, x, y, 46, 22, r.optBoolean("scouted") ? 0xFF4A148C : 0xFF263238);
                JSONObject team = speciesOf(r.optString("team_species"));
                drawDragonEx(c, x+8, y+11, 6.5f, team, 2, true, null);
                text(c, fit(r.optString("owner") + " • Niv." + r.optInt("level"), 28, 3.6f), x+16, y+6, 3.6f, Color.WHITE, true);
                text(c, fit(r.optString("era_name") + " • défense " + r.optInt("defense_power"), 28, 3f), x+16, y+11, 3f, 0xFFD8B4FE, false);
                text(c, "Butin " + r.optInt("loot_gold") + "🪙 • 🏆" + r.optInt("trophies")
                        + (r.optBoolean("shield_active") ? " • 🛡️" : ""), x+16, y+16, 3f, 0xFFFFE58A, false);
                final String botId = r.optString("bot_id");
                button(c, x+3, y+17.5f, 19, 4.5f, "🔭 Reconnaître", 0xFF0891B2,
                        () -> command("raid_scout", extra("bot_id", botId), true));
                button(c, x+24, y+17.5f, 19, 4.5f, "⚔️ Visiter/raid", 0xFFEF6C00,
                        () -> command("raid_attack", extra("bot_id", botId), true));
                if (i == Math.min(rivals.length(), rivalPage*6+6)-1) y += 24;
            }
            y += 3;
            JSONArray history = kingdom == null ? null : kingdom.optJSONArray("history");
            if (history != null && history.length() > 0) {
                text(c, "📜 Historique raids/défense", 3, y+5, 4.4f, Color.WHITE, true); y += 8;
                for (int i = Math.max(0, history.length()-4); i < history.length(); i++) {
                    text(c, fit("• " + history.optString(i), 92, 3.2f), 5, y+4, 3.2f, 0xFFD8B4FE, false); y += 6;
                }
            }
            return y + 4;
        }
        private float drawWorld(Canvas c, float y) {
            JSONObject world = state.optJSONObject("world");
            anchor46("Monde vivant simul", y); text(c, "🌍 Monde vivant simulé", 3, y + 5, 5.4f, Color.WHITE, true);
            text(c, world == null ? "" : world.optString("season") + " • " + world.optString("day_phase") + " • " + world.optString("weather"),
                    52, y + 5, 3.5f, 0xFF67E8F9, false);
            y += 9;
            String[] tabs = {"🎉 Événements", "🧑 Dresseurs", "🧺 Marché", "🛡️ Guilde", "👑 Titres"};
            for (int i = 0; i < tabs.length; i++) {
                final int tab = i;
                button(c, 2 + i * 19.4f, y, 18.4f, 9, tabs[i], worldTab == i ? 0xFFAD1457 : 0xFF37474F,
                        () -> { if (tab == 4) { screen = SCR_TITLES; scroll = scrollFor(screen); } else { worldTab = tab; scroll = 0; } invalidate(); });
            }
            y += 12;
            button(c, 3, y, 46, 8, "🌍 Monde ouvert", 0xFF0891B2, () -> goScreen(SCR_THEMED, "Monde ouvert", "Pets sauvages et îles à acheter sur place…", "🌍"));
            button(c, 51, y, 46, 8, "🗼 Tours gardiennes", 0xFF6A1B9A, () -> goScreen(SCR_TOWERS, "Tours gardiennes", "Gardiens élémentaires du royaume…", "🗼"));
            y += 11;
            JSONObject daily = state.optJSONObject("daily");
            if (daily != null) {
                card(c, 3, y, 94, 17, 0xFF4A148C);
                text(c, "🌅 Jour vivant • " + daily.optString("weather") + " • " + daily.optString("surprise")
                        + " • visiteur " + daily.optString("visitor_name"), 6, y+6, 3.8f, Color.WHITE, true);
                text(c, "Collection du jour : " + daily.optString("collection_name")
                        + " • marché " + daily.optInt("market_modifier_pct") + "% • série douce " + daily.optInt("streak")
                        + " • aucun jour manqué puni", 6, y+11.5f, 3.4f, 0xFFFFE58A, false);
                button(c, 76, y+3, 18, 10, daily.optBoolean("claimed")?"✓ Pris":"🎁 Surprise", 0xFFAD1457,
                        () -> command("daily_claim", null, true));
                y += 20;
            }
            text(c, "🗺️ Monde immersif — villes, port, forêt, désert, neige, volcan, arène, guilde", 3, y+4, 4.2f, Color.WHITE, true);
            y += 7;
            JSONArray zones = arr("world_zones");
            for (int i=0;i<zones.length();i++) {
                JSONObject z=zones.optJSONObject(i); if(z==null) continue;
                float x=3+(i%4)*24; if(i%4==0&&i>0)y+=19;
                card(c,x,y,22,17,z.optBoolean("current")?0xFF6D28D9:0xFF1E1B4B);
                textCenter(c,trunc(z.optString("name"),16),x+11,y+5,3.1f,Color.WHITE,true);
                textCenter(c,trunc(z.optString("type")+" • "+z.optString("services"),20),x+11,y+9,2.6f,0xFFD8B4FE,false);
                final String zid=z.optString("id");
                button(c,x+2,y+11,18,5,z.optBoolean("current")?"📍 Ici":"Voyager",0xFF0891B2,
                        () -> command("world_travel", extra("zone",zid), true));
                if(i==zones.length()-1)y+=19;
            }
            JSONArray powers = arr("hero_powers");
            for (int i=0;i<powers.length();i++) {
                JSONObject pw=powers.optJSONObject(i); if(pw==null) continue;
                final String pid=pw.optString("id");
                button(c,3+i*24,y+2,22,8,(pw.optBoolean("unlocked")?"✓ ":"🦸 ")+pw.optString("name")+" "+pw.optInt("cost_gems")+"💎",
                        pw.optBoolean("unlocked")?0xFF6D28D9:0xFF6A1B9A,
                        () -> command("hero_power_unlock", extra("power",pid), true));
            }
            y += 13;
            if (worldTab == 0) {
                JSONArray events = arr("events");
                for (int i = 0; i < events.length(); i++) {
                    JSONObject e = events.optJSONObject(i); if (e == null) continue;
                    card(c, 3, y, 94, 27, 0xFF4A148C);
                    text(c, "🎉 " + e.optString("name") + " • " + e.optString("track") + " • étape " + e.optInt("stage"), 6, y + 6, 4.4f, Color.WHITE, true);
                    text(c, trunc(e.optString("desc"), 58), 6, y + 11.5f, 3.5f, 0xFFE1BEE7, false);
                    bar(c, 6, y + 14, 58, 3.4f, e.optInt("goal") == 0 ? 0 : e.optInt("progress") / (float) e.optInt("goal"), 0xFFFFD166);
                    text(c, e.optInt("progress") + "/" + e.optInt("goal") + " • reste " + fmtTime(e.optLong("ends_in"))
                            + " • œuf " + e.optString("exclusive_name") + " 👑 Événement", 6, y + 22.5f, 3.4f, 0xFFFFE58A, false);
                    final String eid = e.optString("id");
                    button(c, 68, y + 13, 26, 9, "Réclamer", 0xFFEF6C00, () -> command("event_claim", extra("event_id", eid), true));
                    y += 30;
                }
                JSONObject next = state.optJSONObject("next_event");
                if (next != null) { text(c, "Prochain : " + next.optString("name") + " — " + trunc(next.optString("desc"), 42), 3, y + 5, 3.8f, 0xFF67E8F9, false); y += 10; }
                button(c, 3, y, 45, 10, "🕳️ Aller au donjon", 0xFF6A1B9A, () -> goScreen(SCR_BATTLE, "Arènes et donjons", "Équipe, héros et stratégie…", "⚔️"));
                button(c, 52, y, 45, 10, "🧭 Route 25 îles", 0xFF0891B2, () -> { screen = SCR_ROUTE; scroll = scrollFor(screen); invalidate(); });
                y += 14;
            } else if (worldTab == 1) {
                text(c, "Dresseurs simulés hors ligne : ils progressent, visitent, négocient et défient.", 3, y + 4, 3.6f, 0xFF67E8F9, false); y += 8;
                JSONArray bots = arr("bots");
                int shown = 0;
                for (int i = 0; i < bots.length() && shown < 14; i++) {
                    JSONObject b = bots.optJSONObject(i); if (b == null || !b.optBoolean("simulated")) continue;
                    card(c, 3, y, 94, 34, 0xFF17082E);
                    drawPerson(c, 10, y + 12, 6.5f, b, false);
                    text(c, b.optString("name") + " (simulé) • Niv." + b.optInt("level") + " • " + b.optString("league") + " " + b.optInt("points"), 18, y + 6, 4.1f, Color.WHITE, true);
                    text(c, trunc(b.optString("personality") + " • " + b.optString("mood") + " • " + b.optString("location") + " • " + b.optString("guild"), 58), 18, y + 11.5f, 3.3f, 0xFFD8B4FE, false);
                    text(c, trunc("💬 « " + b.optString("dialogue") + " »", 58), 18, y + 16, 3.3f, Color.WHITE, false);
                    text(c, trunc("Collection " + b.optInt("collection") + " • souhaite " + b.optString("wishlist_name")
                            + " • réputation " + b.optInt("reputation") + " • relation " + b.optInt("relation"), 62), 6, y + 20.5f, 3.2f, 0xFFFFE58A, false);
                    text(c, trunc("Style " + b.optString("style") + " • Préfère " + b.optString("preference")
                            + " • Objectif : " + b.optString("goal") + " • " + b.optString("last_active")
                            + (b.optBoolean("online") ? " 🟢" : " ⚪"), 70), 6, y + 25, 3.1f, 0xFF67E8F9, false);
                    bar(c, 6, y + 26.5f, 40, 2.4f, b.optInt("progress_pct") / 100f, 0xFF22D3EE);
                    text(c, "Progression " + b.optInt("progress_pct") + "% vers Niv." + (b.optInt("level") + 1)
                            + " (+" + b.optInt("recent_gain") + " XP récents) • contribution guilde " + b.optInt("contribution"),
                            48, y + 28.5f, 2.9f, 0xFFD8B4FE, false);
                    JSONArray deckSp = b.optJSONArray("deck_species");
                    if (deckSp != null) for (int di = 0; di < Math.min(3, deckSp.length()); di++) {
                        JSONObject dsp = speciesOf(deckSp.optString(di));
                        if (dsp.has("id")) drawDragonEx(c, 84 + di * 6.5f, y + 10, 4.2f, dsp, 2, di == 1, null);
                    }
                    final String bid = b.optString("id");
                    button(c, 6, y + 29.5f, 16, 5.5f, "💬 Parler", 0xFF0891B2, () -> command("bot_chat", extra("bot_id", bid), true));
                    button(c, 24, y + 29.5f, 16, 5.5f, "🏝️ Visiter", 0xFF3949AB, () -> command("bot_visit", extra("bot_id", bid), true));
                    button(c, 42, y + 29.5f, 16, 5.5f, "🎁 Cadeau", 0xFFAD1457, () -> command("bot_gift", extra("bot_id", bid), true));
                    button(c, 60, y + 29.5f, 16, 5.5f, "🤝 Aider", 0xFF6D28D9, () -> command("bot_help", extra("bot_id", bid), true));
                    button(c, 78, y + 29.5f, 16, 5.5f, "⚔️ Défier", 0xFFEF6C00, () -> { command("bot_challenge", extra("bot_id", bid), true); screen = SCR_BATTLE; scroll = scrollFor(screen); });
                    y += 37; shown++;
                }
                JSONArray journal = arr("trainer_journal");
                if (journal.length() > 0) {
                    anchor46("Journal des dresse", y); text(c, "📜 Journal des dresseurs", 3, y + 5, 4.6f, Color.WHITE, true); y += 9;
                    for (int i = Math.max(0, journal.length() - 6); i < journal.length(); i++) {
                        text(c, trunc("• " + journal.optString(i), 70), 3, y + 4, 3.3f, 0xFFD8B4FE, false); y += 6;
                    }
                }
            } else if (worldTab == 2) {
                text(c, "Marché simulé : prix fluctuants, contre-offres, enchères, échanges de dragons titrés.", 3, y + 4, 3.6f, 0xFF67E8F9, false); y += 8;
                JSONArray market = arr("market");
                for (int i = 0; i < market.length(); i++) {
                    JSONObject o = market.optJSONObject(i); if (o == null) continue;
                    card(c, 3, y, 94, 34, o.optBoolean("sold") ? 0xFF37474F : 0xFF1E1B4B);
                    text(c, (o.optBoolean("sold") ? "✓ Vendu • " : "") + o.optString("item_name") + " • " + o.optInt("price") + "🪙 • demande " + o.optInt("demand") + "%", 6, y + 6, 4.2f, Color.WHITE, true);
                    text(c, trunc(o.optString("bot_name") + " (simulé) • " + o.optString("want") + " • désir titres " + o.optInt("bot_desire"), 64), 6, y + 11.5f, 3.4f, 0xFFD8B4FE, false);
                    text(c, "Valeur comparée ~" + o.optInt("value") + "🪙 • prix " + o.optInt("price") + "🪙 • anti-arnaque : confirme avant échange",
                            6, y + 20.5f, 3.2f, 0xFFFFE58A, false);
                    titleBadges(c, o, 6, y + 14, 88, 3);
                    final String oid = o.optString("id"); final int price = o.optInt("price"); final String kind = o.optString("kind");
                    if (!o.optBoolean("sold")) {
                        if ("dragon_trade".equals(kind)) {
                            button(c, 6, y + 24, 60, 7.5f, "🔁 Échanger mon dragon sélectionné (valeur comparée)", 0xFF8E24AA,
                                    () -> { if (selectedDragon < 0) { toastMsg = "Sélectionne d'abord un dragon dans Dragons"; toastUntil = System.currentTimeMillis() + 2500; invalidate(); }
                                            else confirmDialog("Échanger ce dragon ?", "Protection : favoris/compagnons refusés. Les titres comptent dans la valeur.",
                                                    () -> command("trade_dragon", extra("offer_id", oid, "dragon_id", selectedDragon), true)); });
                        } else {
                            button(c, 6, y + 24, 21, 7.5f, "Acheter", 0xFFEF6C00, () -> command("market_buy", extra("offer_id", oid), true));
                            button(c, 29, y + 24, 24, 7.5f, "💬 Négocier -15%", 0xFF0891B2,
                                    () -> command("negotiate", extra("offer_id", oid, "price", (int) (price * 0.85)), true));
                            button(c, 55, y + 24, 18, 7.5f, "Accord -5%", 0xFF6D28D9,
                                    () -> command("negotiate", extra("offer_id", oid, "price", (int) (price * 0.95)), true));
                            button(c, 75, y + 24, 19, 7.5f, "🔨 Enchère", 0xFF6A1B9A,
                                    () -> command("auction_bid", extra("offer_id", oid, "price", (int) (price * 1.10) + 50), true));
                        }
                    }
                    y += 37;
                }
                anchor46("Inventaire échange", y); text(c, "Inventaire échangeable", 3, y + 5, 4.6f, Color.WHITE, true); y += 9;
                JSONArray inv = arr("inventory");
                for (int i = 0; i < inv.length(); i++) {
                    JSONObject it = inv.optJSONObject(i); if (it == null) continue;
                    final String item = it.optString("id");
                    card(c, 3, y, 94, 12, 0xFF17082E);
                    text(c, it.optString("name") + " x" + it.optInt("count") + " • valeur ~" + it.optInt("value") + "🪙", 6, y + 7.5f, 3.8f, Color.WHITE, false);
                    button(c, 72, y + 2.5f, 22, 7, "Vendre 1", 0xFFEF6C00, () -> command("market_sell", extra("item", item, "qty", 1), true));
                    y += 14;
                }
                JSONArray hist = arr("trade_history");
                if (hist.length() > 0) { anchor46("Historique récent", y); text(c, "Historique récent", 3, y + 5, 4.4f, Color.WHITE, true); y += 9;
                    for (int i = Math.max(0, hist.length() - 6); i < hist.length(); i++) { text(c, trunc("• " + hist.optString(i), 64), 3, y + 4, 3.4f, 0xFFD8B4FE, false); y += 6; } }
            } else if (worldTab == 3) {
                JSONObject guild = state.optJSONObject("guild");
                card(c, 3, y, 94, 34, 0xFF17082E);
                text(c, "🛡️ " + (guild == null ? "Guilde Leaf" : guild.optString("name")) + " • Niv." + (guild == null ? 1 : guild.optInt("level")), 6, y + 7, 5, Color.WHITE, true);
                text(c, guild == null ? "" : trunc(guild.optString("mission"), 60), 6, y + 14, 3.7f, 0xFFD8B4FE, false);
                text(c, "Boss " + (guild == null ? 0 : guild.optInt("boss_hp")) + "/" + (guild == null ? 0 : guild.optInt("boss_max"))
                        + " • Guerre points " + (guild == null ? 0 : guild.optInt("war_points")) + " • victoires " + (guild == null ? 0 : guild.optInt("war_wins")), 6, y + 21, 3.7f, 0xFFFFE58A, false);
                text(c, "Membres simulés visibles sur les îles, rôles et progression.", 6, y + 28, 3.6f, 0xFF67E8F9, false);
                y += 38;
                button(c, 3, y, 30, 10, "🛡️ Hall de guilde", 0xFF0891B2, () -> goScreen(SCR_GUILD, "Hall de guilde", "Membres, chat, quêtes…", "🛡️"));
                button(c, 35, y, 30, 10, "👹 Boss guilde", 0xFF6A1B9A, () -> { command("guild_boss", null, true); screen = SCR_BATTLE; scroll = scrollFor(screen); });
                button(c, 67, y, 30, 10, "⚔️ Guerre simulée", 0xFFAD1457, () -> { command("guild_war", null, true); screen = SCR_BATTLE; scroll = scrollFor(screen); });
                y += 14;
                JSONArray bots = arr("bots"); int shown = 0;
                for (int i = 0; i < bots.length() && shown < 10; i++) {
                    JSONObject b = bots.optJSONObject(i); if (b == null || !b.optBoolean("simulated")) continue;
                    text(c, "🧑 " + b.optString("name") + " • " + b.optString("role") + " • Niv." + b.optInt("level") + " • " + b.optString("guild"), 3, y + 4, 3.7f, Color.WHITE, false);
                    y += 7; shown++;
                }
            }
            return y + 4;
        }

        // ---------------------------------------------------------- Arbre d'évolutions à chances
        private float drawEvolution(Canvas c, float y) {
            JSONObject d = dragonById(selectedDragon);
            if (d == null && arr("dragons").length() > 0) d = arr("dragons").optJSONObject(0);
            anchor46("Évolutions", y); text(c, "🌿 Évolutions — 10 paliers, branches à chances", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            if (d == null) { textCenter(c, "Aucun dragon", 50, y + 10, 4.5f, Color.WHITE, false); return y + 20; }
            JSONObject sp = speciesOf(d.optString("species"));
            JSONObject tree = d.optJSONObject("evolution_tree");
            card(c, 3, y, 94, 30, 0xFF17082E);
            pushGLClip(4.5f, y + 1.5f, 26, 27);
            drawDragonEx(c, 17.5f, y + 15, 11, sp, d.optInt("stage"), false, d);
            popGLClip();
            text(c, d.optString("name") + " • " + sp.optString("name") + " • Niv." + d.optInt("level"), 32, y + 7, 4.6f, Color.WHITE, true);
            titleBadges(c, d, 32, y + 10, 62, 3);
            text(c, "Palier " + (growthStage10(d) + 1) + "/10 " + STAGE10_NAMES[growthStage10(d)]
                    + " • Niv." + d.optInt("level") + " • Pitié " + (tree == null ? 0 : tree.optInt("pity")) + "/5"
                    + (tree != null && tree.optInt("pity") >= 5 ? " • PROCHAINE GARANTIE" : " • garantie après 5 échecs")
                    + " • Tentatives " + (tree == null ? 0 : tree.optInt("attempts")), 32, y + 22, 3.7f, 0xFFFFE58A, true);
            text(c, "Échec = jamais de perte : pitié + fragments pour races secrètes (pas pour évoluer).", 32, y + 27, 3.4f, 0xFFD8B4FE, false);
            y += 34;
            // 20.0 arbre 10 stades, un pet à la fois, artwork qui grandit.
            card(c, 3, y, 94, 24, 0xE6160B33);
            text(c, "🌳 10 paliers : œuf → transcendant, taille croissante, futurs en silhouette ?", 5, y+5, 3.6f, 0xFFFFE58A, true);
            int curPalier = growthStage10(d);
            for (int si=0; si<10; si++) {
                float sx = 8 + si*9.2f;
                boolean lockedStage = si > curPalier;
                nextSilhouette = lockedStage;
                drawDragonEx(c, sx, y+14.5f, 1.9f+si*0.48f, sp, si, false, d);
                if (lockedStage) textCenter(c, "?", sx, y+16.2f, 4.2f, 0xFFFFE58A, true);
                textCenterFit(c, lockedStage ? "Niv."+STAGE10_LEVEL[si] : STAGE10_NAMES[si], sx, y+22.2f, 2.4f,
                        si==curPalier?0xFFFFD54F:lockedStage?0xFFD8B4FE:Color.WHITE, si==curPalier, 9);
                if (si<9) textCenter(c, "›", sx+4.6f, y+15.5f, 3.4f, 0xFFFFE58A, true);
            }
            y += 27;
            String[] modes = {"aucun", "securiser", "mutation"};
            String[] modeLabels = {"Mode : aucun objet", "🛡️ Sécuriser (+15%, Carte Bouclier)", "🧬 Mutation (+rare, Minerai astral)"};
            button(c, 3, y, 94, 9, modeLabels[evolutionMode], 0xFF6A1B9A,
                    () -> { evolutionMode = (evolutionMode + 1) % 3; invalidate(); });
            y += 12;
            JSONArray branches = tree == null ? null : tree.optJSONArray("branches");
            if (branches != null) for (int i = 0; i < branches.length(); i++) {
                JSONObject b = branches.optJSONObject(i); if (b == null) continue;
                JSONObject target = speciesOf(b.optString("target_species"));
                int chance = b.optInt("chance");
                // Mode adjustment preview (engine recalculates exactly at attempt).
                int shownChance = chance;
                if (evolutionMode == 1) shownChance = Math.min(b.optInt("cap"), chance + 15);
                if (evolutionMode == 2) shownChance = Math.min(b.optInt("cap"), chance + (i >= 4 ? 12 : -5));
                if (tree.optInt("pity") >= 5) shownChance = 100;
                card(c, 3, y, 94, 42, i >= 4 ? 0xFF311B92 : i >= 2 ? 0xFF4A2C5A : 0xFF1E1B4B);
                pushGLClip(4.5f, y + 1.5f, 21, 19);
                // Branches mutation/secrète : race peu connue en silhouette ?,
                // révélée par l'évolution réussie ou débloquée aux fragments.
                nextSilhouette = i >= 4;
                drawDragonEx(c, 15, y + 11, 8.6f, target, Math.min(9, growthStage10(d) + 1), false, null);
                popGLClip();
                if (i >= 4) textCenter(c, "?", 15, y + 13, 6f, 0xFFFFE58A, true);
                text(c, b.optString("name") + " → " + b.optString("target_name"), 27, y + 7, 4.5f, Color.WHITE, true);
                text(c, elementName(b.optInt("target_element")) + " • rareté " + b.optInt("target_rarity")
                        + " • " + b.optString("target_role") + " • 👑 " + b.optString("main_title")
                        + " + " + b.optString("branch_title"), 27, y + 12.5f, 3.5f, 0xFFFFD166, false);
                JSONObject stats = b.optJSONObject("stats");
                text(c, stats == null ? "" : "PV " + stats.optInt("hp") + " ATQ " + stats.optInt("atk")
                        + " DÉF " + stats.optInt("def") + " VIT " + stats.optInt("spd")
                        + " End. " + stats.optInt("endurance") + " Total " + stats.optInt("total"), 27, y + 17.5f, 3.5f, Color.WHITE, false);
                JSONObject bd = b.optJSONObject("breakdown");
                text(c, bd == null ? "" : "Chance : base " + bd.optInt("base") + " + niveau " + bd.optInt("niveau")
                        + " + lien " + bd.optInt("lien") + " + entraînement " + bd.optInt("entraînement")
                        + " + prestige " + bd.optInt("prestige") + " + habitat/temple " + (bd.optInt("habitat") + bd.optInt("temple"))
                        + " + pitié " + bd.optInt("pitié") + " = " + shownChance + "% (plafond " + b.optInt("cap") + "%)",
                        6, y + 24, 3.3f, 0xFFD8B4FE, false);
                JSONObject out = b.optJSONObject("outcomes");
                text(c, out == null ? "" : "Succès " + shownChance + "% • partiel " + out.optInt("partiel")
                        + "% • instable " + out.optInt("instable") + "% • reste " + out.optInt("reste")
                        + "% • Shiny " + b.optInt("shiny_chance") + "% • Forme X/Y/Z " + b.optInt("form_chance") + "%",
                        6, y + 29, 3.4f, 0xFFFFE58A, true);
                text(c, b.optString("conditions") + " • " + b.optString("next_branches"), 6, y + 34, 3.2f, 0xFF67E8F9, false);
                final int branch = i; final int dragonId = d.optInt("id"); final String mode = modes[evolutionMode];
                final String confirmText = b.optString("name") + " → " + b.optString("target_name")
                        + "\nSuccès " + shownChance + "% • échec sans perte, pitié +1"
                        + "\nCoût " + b.optInt("cost_gold") + " or + " + b.optInt("cost_food") + " nourriture"
                        + (evolutionMode == 1 ? "\nObjet : Carte Bouclier Leaf" : evolutionMode == 2 ? "\nObjet : Minerai astral" : "");
                button(c, 58, y + 35, 36, 6.5f, b.optBoolean("eligible") ? "✨ Tenter " + shownChance + "%" : "Niv. " + b.optInt("required_level") + " requis",
                        b.optBoolean("eligible") ? 0xFFEF6C00 : 0xFF312E81,
                        () -> confirmDialog("Confirmer l'évolution ?", confirmText,
                                () -> command("evolution_attempt", extra("dragon_id", dragonId, "branch", branch, "mode", mode), true)));
                y += 45;
            }
            JSONArray history = tree == null ? null : tree.optJSONArray("history");
            if (history != null && history.length() > 0) {
                anchor46("Historique d'évolu", y); text(c, "📜 Historique d'évolution", 3, y + 5, 4.6f, Color.WHITE, true); y += 9;
                for (int i = Math.max(0, history.length() - 8); i < history.length(); i++) {
                    text(c, trunc("• " + history.optString(i), 66), 3, y + 4, 3.3f, 0xFFD8B4FE, false); y += 6;
                }
            }
            button(c, 20, y + 2, 60, 9, "Retour aux dragons", 0xFF0891B2,
                    () -> { screen = SCR_DRAGONS; scroll = scrollFor(screen); invalidate(); });
            return y + 15;
        }


        private float drawStructures(Canvas c, float y) {
            text(c, "🏗️ Structures — habitats, bâtiments, tours, décors plaçables", 3, y+5, 5, Color.WHITE, true);
            text(c, "Achète, sélectionne, puis touche le sol où tu veux : placement libre, sans quadrillage.", 3, y+10, 3.4f, 0xFFD8B4FE, false);
            y += 14;
            String[] kinds={"habitat","building","tower","decor"};
            String[] labels={"🏝️ Abris pets","🏠 Bâtiments","🗼 Tours","🌳 Décors"};
            for(int i=0;i<4;i++){ final int k=i;
                button(c,3+i*24,y,22,8,labels[i],structureKind==i?0xFFEF6C00:0xFF37474F,
                        ()->{structureKind=k;structurePage=0;scroll = 0; invalidate();}); }
            y += 11;
            List<JSONObject> items=new ArrayList<>();
            JSONArray cat=arr("structure_catalog");
            for(int i=0;i<cat.length();i++){JSONObject o=cat.optJSONObject(i);
                if(o!=null&&kinds[structureKind].equals(o.optString("kind")))items.add(o);}
            int per=8, pages=Math.max(1,(items.size()+per-1)/per);
            structurePage=Math.max(0,Math.min(structurePage,pages-1));
            for(int i=0;i<per;i++){
                int idx=structurePage*per+i; if(idx>=items.size())break;
                JSONObject o=items.get(idx); float x=3+(i%4)*24; if(i%4==0&&i>0)y+=24;
                boolean sel=o.optString("kind").equals(structureSelectedKind)&&o.optString("item").equals(structureSelectedItem);
                card(c,x,y,22,22,sel?0xFFEF6C00:0xFF1E1B4B);
                drawRaidAsset25(c,"buildings",Math.floorMod(idx*2+structureKind,12),x+6,y+0.5f,10,8);
                textCenter(c,trunc(o.optString("label"),18),x+11,y+10.5f,3.0f,Color.WHITE,true);
                textCenter(c,o.optInt("cost")+"🪙 • possédé "+o.optInt("owned"),x+11,y+14f,2.8f,0xFFFFE58A,false);
                final String kind=o.optString("kind"), item=o.optString("item");
                button(c,x+2,y+15,8.6f,6,"Acheter",0xFF7C3AED,
                        ()->command("buy_structure",extra("kind",kind,"item",item),true));
                button(c,x+11.4f,y+15,8.6f,6,o.optInt("owned")>0?"Poser":"—",0xFF3949AB,
                        ()->{structureSelectedKind=kind;structureSelectedItem=item;invalidate();});
                if(i==per-1||idx==items.size()-1)y+=24;
            }
            button(c,3,y,22,7,"◀ Page",0xFF312E81,()->{structurePage=Math.max(0,structurePage-1);invalidate();});
            textCenter(c,"Page "+(structurePage+1)+"/"+pages,50,y+5,3.4f,Color.WHITE,true);
            button(c,75,y,22,7,"Page ▶",0xFF312E81,()->{structurePage=Math.min(pages-1,structurePage+1);invalidate();});
            y+=10;
            JSONObject isl=currentIsland(); if(isl==null)return y;
            final int islandId=isl.optInt("id");
            text(c,"🗺️ "+isl.optString("name")+" — placement libre • sélection : "+
                    (structureSelectedItem.isEmpty()?"aucune":structureSelectedItem),3,y+4,4,Color.WHITE,true);
            y+=7;
            float mapH=46;
            card(c,3,y,94,mapH,0xFF0277BD);
            Path grass = bezier(new float[][]{{50,y+3},{78,y+6},{94,y+mapH*0.5f},{78,y+mapH-4},
                    {50,y+mapH-1},{22,y+mapH-4},{6,y+mapH*0.5f},{22,y+6},{50,y+3}});
            grass.close(); paint.setColor(0xFF22C55E); c.drawPath(grass,paint);
            strokeCurve(c,12,y+mapH-10,34,y+mapH-16,62,y+mapH-12,88,y+mapH-16,1.5f,0xFFC4B5FD);
            JSONArray placements=isl.optJSONArray("placements");
            java.util.List<JSONObject> sorted=new java.util.ArrayList<>();
            if(placements!=null)for(int i=0;i<placements.length();i++){JSONObject pl=placements.optJSONObject(i);
                if(pl!=null)sorted.add(pl);}
            sorted.sort((a,b)->Double.compare(a.optDouble("fy",500),b.optDouble("fy",500)));
            for(JSONObject pl:sorted){
                float px=3+94*(float)pl.optDouble("fx",500)/1000f;
                float py=y+mapH*(float)pl.optDouble("fy",500)/1000f;
                boolean sel=pl.optInt("uid")==selectedPlacementUid;
                if(sel){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(2f,0.4f*u()));
                    paint.setColor(0xFFFFD54F);
                    c.drawOval(new RectF((px-6)*u(),(py-4)*u(),(px+6)*u(),(py+4.5f)*u()),paint);
                    paint.setStyle(Paint.Style.FILL);}
                // Placement détouré posé au sol, aucun emoji-forme/cube.
                drawRaidAsset25(c,"habitat".equals(pl.optString("kind"))?"pets_hd":"buildings",
                        Math.floorMod(pl.optInt("uid")*3+Math.abs(pl.optString("item").hashCode())%7,
                                "habitat".equals(pl.optString("kind"))?32:12),
                        px-5.5f,py-9,11,10);
                textCenter(c,trunc(pl.optString("label",pl.optString("item")),13),px,py+5.4f,2.5f,Color.WHITE,true);
                final JSONObject fpl=pl;
                touch(px-6,py-6,12,12,()->{selectedPlacementUid=fpl.optInt("uid");invalidate();});
            }
            for(int gz=0;gz<5;gz++)for(int gx=0;gx<10;gx++){
                final int ffx=gx*100+50, ffy=gz*200+100;
                touch(3+gx*9.4f,y+gz*mapH/5f,9.4f,mapH/5f,()->{
                    if(selectedPlacementUid>0)command("move_structure",extra("island_id",islandId,"uid",selectedPlacementUid,"fx",ffx,"fy",ffy),true);
                    else if(!structureSelectedItem.isEmpty())command("place_structure",extra("island_id",islandId,"kind",structureSelectedKind,"item",structureSelectedItem,"fx",ffx,"fy",ffy),true);
                });
            }
            y+=mapH+3;
            button(c,3,y,22,8,"↻ Tourner",0xFF3949AB,()->command("rotate_structure",extra("island_id",islandId,"uid",selectedPlacementUid),true));
            button(c,27,y,22,8,"📦 Ranger",0xFF0891B2,()->{command("store_structure",extra("island_id",islandId,"uid",selectedPlacementUid),true);selectedPlacementUid=-1;});
            button(c,51,y,22,8,"💰 Vendre",0xFFAD1457,()->confirmDialog("Vendre la structure ?","Habitat occupé et tour gardée sont protégés.",
                    ()->command("sell_structure",extra("island_id",islandId,"uid",selectedPlacementUid,"confirm",true),true)));
            button(c,75,y,22,8,"🏝️ Îles 💎",0xFFEF6C00,()->{screen=SCR_THEMED;scroll=scrollFor(screen);invalidate();});
            return y+12;
        }
        private float drawTrade(Canvas c, float y) {
            text(c,"🔁 Fenêtre d'échange sécurisée (simulée)",3,y+5,5.2f,Color.WHITE,true);
            text(c,"Deux offres visibles • valeur expliquée • tout changement annule les acceptations • double acceptation + compte à rebours.",3,y+10,3.3f,0xFFD8B4FE,false);
            y+=14;
            JSONObject tr=state.optJSONObject("trade_session");
            if(tr==null||!tr.optBoolean("active")){
                JSONObject board=state.optJSONObject("trade_board");
                button(c,3,y,30,9,"🔄 Actualiser",0xFF0891B2,()->command("trade_refresh",null,true));
                button(c,35,y,30,9,"🔎 Rechercher",0xFF3949AB,()->{
                    String[] qs={"","exclusif","légendaire","feu","eau","nature","tank","shiny"};
                    String cur=board==null?"":board.optString("query");
                    int idx=0; for(int i=0;i<qs.length;i++) if(qs[i].equals(cur)) idx=i;
                    command("trade_search",extra("query",qs[(idx+1)%qs.length],
                            "element",board==null?-1:board.optInt("element",-1),
                            "rarity",board==null?-1:board.optInt("rarity",-1),
                            "sort",board==null?0:board.optInt("sort")),true);
                });
                button(c,67,y,30,9,"⇅ Trier valeur",0xFF6A1B9A,()->{
                    int sort=board==null?0:(board.optInt("sort")+1)%4;
                    command("trade_search",extra("query",board==null?"":board.optString("query"),
                            "element",board==null?-1:board.optInt("element",-1),
                            "rarity",board==null?-1:board.optInt("rarity",-1),"sort",sort),true);
                });
                y+=12;
                text(c,"Dresseurs simulés hors ligne • offres cohérentes avec ton niveau "
                        +(board==null?"":board.optInt("player_level"))
                        +" • actualisation #"+(board==null?0:board.optInt("refresh"))
                        +(board!=null&&!board.optString("query").isEmpty()?" • recherche : "+board.optString("query"):""),
                        3,y+4,3.3f,0xFFFFE58A,false); y+=8;
                JSONArray offers=board==null?null:board.optJSONArray("offers");
                if(offers!=null)for(int i=0;i<Math.min(8,offers.length());i++){
                    JSONObject o=offers.optJSONObject(i); if(o==null)continue;
                    float x=3+(i%4)*24; if(i%4==0&&i>0)y+=27;
                    card(c,x,y,22,25,0xFF1E1B4B);
                    JSONObject sp=speciesOf(o.optString("species"));
                    drawDragonEx(c,x+11,y+9,7,sp,2,false,null);
                    textCenter(c,trunc(o.optString("species_name"),16),x+11,y+16.5f,2.9f,Color.WHITE,true);
                    textCenter(c,o.optString("rarity_name")+" • valeur "+o.optInt("value"),x+11,y+20,2.6f,0xFFFFE58A,false);
                    textCenter(c,trunc(o.optString("bot_name")+" Niv."+o.optInt("level")+" • "+o.optInt("coherence")+"%",18),x+11,y+23.2f,2.5f,0xFFD8B4FE,false);
                    final String bid=o.optString("bot_id"), ospec=o.optString("species");
                    touch(x,y,22,25,()->openPetDetailSpecies(ospec,null));
                    if(i==Math.min(8,offers.length())-1)y+=27;
                }
                text(c,"Ou choisis directement un dresseur simulé :",3,y+4,4.2f,Color.WHITE,true);y+=7;
                JSONArray bots=arr("bots");int shown=0;
                for(int i=0;i<bots.length()&&shown<8;i++){JSONObject b=bots.optJSONObject(i);
                    if(b==null||!b.optBoolean("simulated"))continue;
                    float x=3+(shown%4)*24;if(shown%4==0&&shown>0)y+=24;
                    card(c,x,y,22,22,0xFF1E1B4B);drawPerson(c,x+11,y+8,5,b,false);
                    textCenter(c,trunc(b.optString("name"),16),x+11,y+16,3.1f,Color.WHITE,true);
                    final String bid=b.optString("id");
                    button(c,x+2,y+17,18,4.5f,"Trader",0xFF8E24AA,()->command("trade_start",extra("bot_id",bid),true));
                    shown++;if(shown==8||i==bots.length()-1)y+=24;
                }
                return y+4;
            }
            card(c,3,y,44,30,0xFF1E1B4B);card(c,53,y,44,30,0xFF4A2C5A);
            textCenter(c,"Ton offre • "+tr.optInt("my_value"),25,y+6,4,Color.WHITE,true);
            textCenter(c,tr.optString("bot_name")+" • "+tr.optInt("bot_value"),75,y+6,4,Color.WHITE,true);
            JSONArray mine=tr.optJSONArray("my_dragons"), theirs=tr.optJSONArray("bot_dragons");
            if(mine!=null)for(int i=0;i<mine.length();i++){JSONObject d=mine.optJSONObject(i);
                drawDragonEx(c,12+i*13,y+17,7,speciesOf(d.optString("species")),d.optInt("stage"),false,dragonById(d.optInt("id")));
                textCenter(c,trunc(d.optString("name"),12),12+i*13,y+25,2.8f,0xFFFFE58A,true);}
            if(theirs!=null)for(int i=0;i<theirs.length();i++){JSONObject d=theirs.optJSONObject(i);
                drawDragonEx(c,62+i*13,y+17,7,speciesOf(d.optString("species")),1,true,null);
                textCenter(c,trunc(d.optString("name"),12),62+i*13,y+25,2.8f,0xFFFFE58A,true);}
            y+=33;
            textCenter(c,"Équité : "+tr.optString("fairness")+" • toi "+(tr.optBoolean("my_accept")?"✓":"…")+
                    " • dresseur "+(tr.optBoolean("bot_accept")?"✓":"…"),50,y+4,4,0xFFFFE58A,true);y+=7;
            text(c,"Touche tes dragons/objets pour ajouter ou retirer (favoris/compagnons protégés) :",3,y+4,3.8f,Color.WHITE,true);y+=7;
            JSONArray dragons=arr("dragons");
            for(int i=0;i<Math.min(12,dragons.length());i++){JSONObject d=dragons.optJSONObject(i);if(d==null)continue;
                float x=3+(i%6)*16;if(i%6==0&&i>0)y+=20;
                card(c,x,y,15,18,d.optBoolean("fav")||d.optBoolean("companion")?0xFF37474F:0xFF17082E);
                drawDragonEx(c,x+7.5f,y+8,6,speciesOf(d.optString("species")),d.optInt("stage"),false,d);
                textCenter(c,trunc(d.optString("name"),11),x+7.5f,y+16,2.7f,Color.WHITE,true);
                final int did=d.optInt("id");
                touch(x,y,15,18,()->command("trade_toggle_dragon",extra("dragon_id",did),true));
                if(i==Math.min(12,dragons.length())-1)y+=20;
            }
            JSONArray inv=arr("inventory");
            for(int i=0;i<Math.min(4,inv.length());i++){JSONObject it=inv.optJSONObject(i);if(it==null)continue;
                final String item=it.optString("id");
                button(c,3+i*24,y,22,7,"🎒 "+trunc(it.optString("name"),13),0xFF3949AB,
                        ()->command("trade_toggle_item",extra("item",item),true));}
            y+=10;
            button(c,3,y,22,9,"💬 Contre-offre",0xFF0891B2,()->command("trade_bot_offer",null,true));
            button(c,27,y,22,9,"✓ Accepter",0xFF7C3AED,()->command("trade_accept",null,true));
            long remain=tr.optLong("deadline")-System.currentTimeMillis()/1000L;
            button(c,51,y,22,9,remain>0?"⏳ "+remain+" s":"🔒 Confirmer",remain>0?0xFF312E81:0xFFEF6C00,
                    ()->confirmDialog("Confirmer le trade ?","Vérifie les deux offres. Le transfert est définitif dans la partie.",
                            ()->command("trade_confirm",extra("confirm",true),true)));
            button(c,75,y,22,9,"✖ Annuler",0xFFAD1457,()->command("trade_cancel",null,true));
            return y+13;
        }
        private float drawEvolutionIndex(Canvas c, float y) {
            text(c,"🌿 Évolutions — 2 000 lignées × 10 stades = 20 000 formes",3,y+5,5,Color.WHITE,true);
            text(c,"Œuf → Bébé → Enfant → Jeune → Adolescent → Adulte → Alpha → Ancien → Légendaire → Transcendant • packs par familles, cache supprimable.",3,y+10,3.2f,0xFFD8B4FE,false);
            y+=14;
            button(c,3,y,30,8,"Plan : "+(evoIndexPlan<0?"Tous":BODY_PLAN_NAMES[evoIndexPlan]),0xFF3949AB,
                    ()->{evoIndexPlan=evoIndexPlan>=15?-1:evoIndexPlan+1;evoIndexPage=0;scroll = 0; invalidate();});
            button(c,35,y,30,8,"📖 Bestiaire 2000",0xFF0891B2,()->{screen=SCR_INDEX;scroll=scrollFor(screen);invalidate();});
            button(c,67,y,30,8,"🐉 Mes dragons",0xFFEF6C00,()->{screen=SCR_DRAGONS;scroll=scrollFor(screen);invalidate();});
            y+=11;
            List<JSONObject> fams=new ArrayList<>();
            JSONArray idx=arr("evolution_index");
            for(int i=0;i<idx.length();i++){JSONObject f=idx.optJSONObject(i);
                if(f!=null&&(evoIndexPlan<0||f.optInt("body_plan")==evoIndexPlan))fams.add(f);}
            int per=6,pages=Math.max(1,(fams.size()+per-1)/per);
            evoIndexPage=Math.max(0,Math.min(evoIndexPage,pages-1));
            for(int i=0;i<per;i++){int fi=evoIndexPage*per+i;if(fi>=fams.size())break;
                JSONObject f=fams.get(fi);float x=3+(i%2)*48;if(i%2==0&&i>0)y+=31;
                card(c,x,y,46,29,0xFF17082E);
                text(c,trunc(f.optString("family_name"),24)+" • "+f.optString("body_plan_name"),x+3,y+5,3.5f,Color.WHITE,true);
                text(c,"Possédées "+f.optInt("owned")+"/4 • découvertes "+f.optInt("discovered")+"/4 • "+f.optString("pity"),x+3,y+9.5f,2.8f,0xFFFFE58A,false);
                JSONArray vars=f.optJSONArray("variants");
                if(vars!=null)for(int v=0;v<vars.length();v++){JSONObject sp=vars.optJSONObject(v);if(sp==null)continue;
                    drawDragonEx(c,x+7+v*11,y+19,6.5f,speciesOf(sp.optString("species")),v==0?0:v==1?1:2,false,null);
                    drawEggObj(c,x+7+v*11,y+26,3,speciesOf(sp.optString("species")));
                    textCenter(c,sp.optBoolean("owned")?"✓":sp.optBoolean("discovered")?"•":"?",x+7+v*11,y+13,3,0xFFFFE58A,true);
                    final String vsid=sp.optString("species");
                    touch(x+2+v*11,y+11,10,17,()->{selectedSpecies=vsid;screen=SCR_INDEX;scroll=scrollFor(screen);invalidate();});}
                if(i==per-1||fi==fams.size()-1)y+=31;
            }
            button(c,3,y,22,8,"◀ Page",0xFF312E81,()->{evoIndexPage=Math.max(0,evoIndexPage-1);invalidate();});
            textCenter(c,"Page "+(evoIndexPage+1)+"/"+pages+" • "+fams.size()+" familles",50,y+5.5f,3.6f,Color.WHITE,true);
            button(c,75,y,22,8,"Page ▶",0xFF312E81,()->{evoIndexPage=Math.min(pages-1,evoIndexPage+1);invalidate();});
            return y+12;
        }
        // ---------------------------------------------------------- 8.0 Inventaire / Équipe / Œufs
        private void drawKeyRail(Canvas c, float y) {
            String[] labels = {"🎒 Inventaire", "🥚 Œufs (Index)", "🃏 Équipe", "🔁 Échange"};
            int[] targets = {SCR_INVENTORY, SCR_EGGS, SCR_TEAM, SCR_TRADE};
            for (int i = 0; i < 4; i++) {
                final int target = targets[i];
                button(c, 1, y + i * 11, 13, 10, labels[i],
                        screen == target ? 0xFFAD1457 : 0xFF17082E,
                        () -> { if (target == SCR_TRADE) openBoutique48(6);
                                else goScreen(target, labels[target == SCR_INVENTORY ? 0 : target == SCR_EGGS ? 1 : 2].substring(2),
                                "Grandes cartes, chances exactes, multiplicateurs réels…", "🐉"); });
            }
        }
        private String multText(int x100) { return "x" + (x100 / 100) + "." + String.format(Locale.FRANCE, "%02d", x100 % 100); }
        private List<JSONObject> inventoryList() {
            List<JSONObject> list = new ArrayList<>();
            JSONArray dragons = arr("dragons");
            String q = searchQuery.toLowerCase(Locale.FRANCE);
            for (int i = 0; i < dragons.length(); i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d == null) continue;
                JSONObject sp = speciesOf(d.optString("species"));
                if (invRarity >= 0 && sp.optInt("rarity") != invRarity) continue;
                if (invElement >= 0 && sp.optInt("element") != invElement && sp.optInt("element2", -1) != invElement) continue;
                if (invEquippedOnly && d.optInt("deck_slot", -1) < 0) continue;
                if (favOnly && !d.optBoolean("fav")) continue;
                if (!q.isEmpty() && !d.optString("name").toLowerCase(Locale.FRANCE).contains(q)
                        && !sp.optString("name").toLowerCase(Locale.FRANCE).contains(q)
                        && !sp.optString("archetype_name").toLowerCase(Locale.FRANCE).contains(q)) continue;
                list.add(d);
            }
            Collections.sort(list, (a, b) -> {
                switch (invSort) {
                    case 1: return Integer.compare(b.optInt("level"), a.optInt("level"));
                    case 2: return Integer.compare(speciesOf(b.optString("species")).optInt("rarity"),
                            speciesOf(a.optString("species")).optInt("rarity"));
                    case 3: return a.optString("name").compareToIgnoreCase(b.optString("name"));
                    case 4: return Integer.compare(b.optInt("trade_value"), a.optInt("trade_value"));
                    case 5: return Integer.compare(b.optInt("power"), a.optInt("power"));
                    case 6: return Double.compare(petIncome48(b), petIncome48(a));
                    default: return Integer.compare(b.optInt("multiplier_x100"), a.optInt("multiplier_x100"));
                }
            });
            return list;
        }
        private float drawInventory(Canvas c, float y) {
            JSONObject deck = state.optJSONObject("deck");
            JSONObject mult = deck == null ? null : deck.optJSONObject("multipliers");
            text(c, "🎒 Inventaire deck — tes pets en grandes cartes", 15, y + 5, 5.2f, Color.WHITE, true);
            text(c, "Deck puissance " + (deck == null ? 0 : deck.optInt("power"))
                            + " • Or " + multText(mult == null ? 100 : mult.optInt("gold", 100))
                            + " • Gemmes " + multText(mult == null ? 100 : mult.optInt("gems", 100))
                            + " • XP " + multText(mult == null ? 100 : mult.optInt("xp", 100))
                            + " • Combat " + multText(mult == null ? 100 : mult.optInt("combat", 100)),
                    15, y + 10.5f, 3.6f, 0xFFFFE58A, true);
            drawKeyRail(c, y + 13);
            float fy = y + 13;
            String[] sorts = {"Multiplicateur", "Niveau", "Rareté", "Nom", "Valeur trade", "Puissance", "Production/h"};
            button(c, 15, fy, 20, 9, "🔍 " + (searchQuery.isEmpty() ? "Chercher" : trunc(searchQuery, 10)), 0xFF0891B2,
                    () -> textDialog("Chercher un pet", searchQuery, v -> { searchQuery = v; invPage = 0; scroll = 0; invalidate(); }));
            button(c, 36, fy, 20, 9, "Tri : " + sorts[invSort], 0xFF5E35B1,
                    () -> { invSort = (invSort + 1) % sorts.length; invPage = 0; scroll = 0; invalidate(); });
            button(c, 57, fy, 20, 9, invRarity < 0 ? "Rareté : toutes" : "Rareté " + invRarity, 0xFFAD1457,
                    () -> { invRarity = invRarity >= 4 ? -1 : invRarity + 1; invPage = 0; scroll = 0; invalidate(); });
            button(c, 78, fy, 20, 9, invElement < 0 ? "Élément : tous" : elementName(invElement), 0xFF3949AB,
                    () -> { invElement = invElement >= 9 ? -1 : invElement + 1; invPage = 0; scroll = 0; invalidate(); });
            fy += 11;
            button(c, 15, fy, 20, 9, invEquippedOnly ? "🃏 Équipés ✓" : "🃏 Équipés", 0xFF6D28D9,
                    () -> { invEquippedOnly = !invEquippedOnly; invPage = 0; scroll = 0; invalidate(); });
            button(c, 36, fy, 20, 9, favOnly ? "⭐ Favoris ✓" : "☆ Favoris", 0xFFAD1457,
                    () -> { favOnly = !favOnly; invPage = 0; scroll = 0; invalidate(); });
            button(c, 57, fy, 20, 9, invMulti ? "☑ Multi ✓ (" + invSelected.size() + ")" : "☐ Sélection multi", 0xFFEF6C00,
                    () -> { invMulti = !invMulti; if (!invMulti) invSelected.clear(); invalidate(); });
            button(c, 78, fy, 20, 9, "✨ Meilleur deck", 0xFF6A1B9A,
                    () -> command("deck_auto", null, true));
            fy += 11;
            button(c, 15, fy, 27, 9, "🧬 Fusionner doublons", 0xFFEF6C00,
                    () -> confirmDialog("Fusionner les doublons ?",
                            "Les doublons non protégés renforcent le meilleur exemplaire. Verrouillés, favoris, compagnon et équipés sont intacts.",
                            () -> command("inventory_fuse_duplicates", null, true)));
            button(c, 43, fy, 27, 9, "🃏 Équiper sélection", 0xFF6D28D9, () -> {
                for (Integer id : new ArrayList<>(invSelected)) command("deck_toggle", extra("dragon_id", id), false);
                toastMsg = "Sélection équipée/déséquipée dans le deck"; toastUntil = System.currentTimeMillis() + 3000; invalidate();
            });
            button(c, 71, fy, 27, 9, "🔁 Échange (Boutique)", 0xFF3949AB,
                    () -> openBoutique48(6));
            fy += 12;
            List<JSONObject> list = inventoryList();
            Map<String, Integer> duplicates = new HashMap<>();
            JSONArray all = arr("dragons");
            for (int i = 0; i < all.length(); i++) {
                JSONObject d = all.optJSONObject(i);
                if (d != null) duplicates.put(d.optString("species"), duplicates.getOrDefault(d.optString("species"), 0) + 1);
            }
            int perPage = 8, pages = Math.max(1, (list.size() + perPage - 1) / perPage);
            if (invPage >= pages) invPage = pages - 1;
            text(c, list.size() + " pet(s) • page " + (invPage + 1) + "/" + pages, 15, fy + 4, 3.8f, 0xFF67E8F9, true);
            button(c, 58, fy - 2, 13, 8, "◀ Préc.", 0xFF312E81,
                    () -> { if (invPage > 0) invPage--; invalidate(); });
            button(c, 72, fy - 2, 13, 8, "Suiv. ▶", 0xFF312E81,
                    () -> { if (invPage < pages - 1) invPage++; invalidate(); });
            fy += 7;
            float gridY = fy;
            int from = invPage * perPage, to = Math.min(list.size(), from + perPage);
            for (int i = from; i < to; i++) {
                JSONObject d = list.get(i);
                JSONObject sp = speciesOf(d.optString("species"));
                int slot = i - from;
                float x = 15 + (slot % 4) * 14.2f;
                float cy = gridY + (slot / 4) * 27;
                boolean selected = d.optInt("id") == selectedDragon || invSelected.contains(d.optInt("id"));
                card(c, x, cy, 13.4f, 25.5f, rarityColor(sp.optInt("rarity")));
                card(c, x + 0.6f, cy + 0.6f, 12.2f, 24.3f, selected ? 0xFF6D28D9 : 0xFF160A2E);
                pushGLClip(x + 0.6f, cy + 0.6f, 12.2f, 13);
                drawDragonEx(c, x + 6.7f, cy + 7.2f, 5.6f, sp, d.optInt("stage"), false, d);
                popGLClip();
                textCenterFit(c, d.optString("name"), x + 6.7f, cy + 15.5f, 2.9f, Color.WHITE, true, 12.4f);
                textCenter(c, multText(d.optInt("multiplier_x100", 100)) + " • Niv." + d.optInt("level"),
                        x + 6.7f, cy + 18.8f, 2.7f, 0xFFFFE58A, true);
                textCenter(c, trunc(sp.optString("rarity_name") + " • " + elementName(sp.optInt("element")), 15),
                        x + 6.7f, cy + 21.8f, 2.4f, 0xFFD8B4FE, false);
                String badges = (d.optInt("deck_slot", -1) >= 0 ? "🃏" + (d.optInt("deck_slot") + 1) + " " : "")
                        + (d.optBoolean("fav") ? "⭐" : "") + (d.optBoolean("locked") ? "🔒" : "")
                        + (d.optBoolean("shiny") ? "✨" : "")
                        + (d.optInt("size_tier") > 0 ? "🦣" : "")
                        + (duplicates.getOrDefault(d.optString("species"), 1) > 1
                                ? " ×" + duplicates.get(d.optString("species")) : "");
                textCenter(c, badges, x + 6.7f, cy + 24.5f, 2.6f, 0xFFFFD166, true);
                final int id = d.optInt("id");
                touch(x, cy, 13.4f, 25.5f, () -> {
                    selectedDragon = id;
                    if (invMulti) { if (!invSelected.remove(id)) invSelected.add(id); invalidate(); }
                    else {
                        List<String> ids = new ArrayList<>();
                        for (JSONObject o : inventoryList()) ids.add(String.valueOf(o.optInt("id")));
                        openPetDetailDragon(id, ids);
                    }
                });
            }
            if (list.isEmpty()) textCenter(c, "Aucun pet avec ces filtres — ouvre un œuf !", 43, gridY + 14, 4.2f, Color.WHITE, true);
            // Fiche détail panneau droit
            JSONObject d = dragonById(selectedDragon);
            if (d == null && !list.isEmpty()) d = list.get(0);
            float dx = 72.5f, dy = gridY;
            card(c, dx, dy, 26.5f, 61, 0xFF0A0618);
            if (d != null) {
                JSONObject sp = speciesOf(d.optString("species"));
                card(c, dx, dy, 26.5f, 2.2f, rarityColor(sp.optInt("rarity")));
                pushGLClip(dx + 0.6f, dy + 2.6f, 25.3f, 15.2f);
                drawDragonEx(c, dx + 13.2f, dy + 10.2f, 7.2f, sp, d.optInt("stage"), false, d);
                popGLClip();
                textCenterFit(c, d.optString("name"), dx + 13.2f, dy + 20.5f, 4, Color.WHITE, true, 25f);
                textCenter(c, trunc(sp.optString("archetype_name"), 24), dx + 13.2f, dy + 22.5f, 2.9f, 0xFF67E8F9, false);
                textCenter(c, sp.optString("rarity_name") + " • " + elementName(sp.optInt("element"))
                                + " • " + sp.optString("era_name"), dx + 13.2f, dy + 25.8f, 2.9f, Color.WHITE, false);
                textCenter(c, "Niv." + d.optInt("level") + " • " + multText(d.optInt("multiplier_x100", 100))
                                + " • Puiss. " + d.optInt("power"), dx + 13.2f, dy + 29.2f, 3.2f, 0xFFFFE58A, true);
                textCenter(c, (d.optBoolean("shiny") ? "✨ Shiny • " : "") + d.optString("size_name", "Normal")
                                + " • Trade " + d.optInt("trade_value"), dx + 13.2f, dy + 32.5f, 3, 0xFFFFD166, false);
                textCenter(c, trunc("👑 " + d.optString("main_title"), 24), dx + 13.2f, dy + 35.8f, 3, 0xFFFFD166, true);
                String usage48 = team48Usage(d.optInt("id"));
                textCenterFit(c, usage48.isEmpty() ? "Utilisé dans : aucune équipe choisie"
                                : "Utilisé dans : " + usage48,
                        dx + 13.2f, dy + 39.2f, 2.7f, 0xFF67E8F9, true, 25.5f);
                textCenter(c, "Production habitat ~" + Math.round(petIncome48(d)) + " 🪙/min",
                        dx + 13.2f, dy + 42.4f, 2.7f, 0xFFA7F3D0, false);
                final int id = d.optInt("id");
                button(c, dx + 1.5f, dy + 44f, 23.5f, 7.5f,
                        d.optInt("deck_slot", -1) >= 0 ? "🃏 Retirer du deck" : "🃏 Équiper au deck",
                        0xFF6D28D9, () -> command("deck_toggle", extra("dragon_id", id), true));
                button(c, dx + 1.5f, dy + 52.3f, 11.5f, 7.5f, d.optBoolean("locked") ? "🔓 Ouvrir" : "🔒 Verrouiller",
                        0xFF312E81, () -> command("pet_lock", extra("dragon_id", id), true));
                button(c, dx + 13.8f, dy + 52.3f, 11.2f, 7.5f, d.optBoolean("fav") ? "⭐ Favori" : "☆ Favori",
                        0xFFAD1457, () -> command("favorite", extra("dragon_id", id), true));
            }
            return gridY + 65;
        }
        private float drawTeam(Canvas c, float y) {
            JSONObject deck = state.optJSONObject("deck");
            JSONObject mult = deck == null ? null : deck.optJSONObject("multipliers");
            text(c, "🃏 Équipe — 6 grandes créatures, médailles et rangs", 15, y + 5, 5.4f, Color.WHITE, true);
            text(c, "Puissance du deck : " + (deck == null ? 0 : deck.optInt("power"))
                            + " • les multiplicateurs sont réels (or habitats/combats, gemmes, XP, combat).",
                    15, y + 10.5f, 3.6f, 0xFFFFE58A, true);
            drawKeyRail(c, y + 13);
            float x0 = 15, cy = y + 14;
            JSONArray slots = deck == null ? null : deck.optJSONArray("slots");
            for (int i = 0; i < 6; i++) {
                float x = x0 + (i % 3) * 28.5f;
                float yy = cy + (i / 3) * 31;
                int id = slots == null ? -1 : slots.optInt(i, -1);
                JSONObject d = dragonById(id);
                card(c, x, yy, 27, 29, d == null ? 0xFF37474F : rarityColor(speciesOf(d.optString("species")).optInt("rarity")));
                card(c, x + 0.7f, yy + 0.7f, 25.6f, 27.6f, 0xFF160A2E);
                textCenter(c, "Slot " + (i + 1), x + 13.5f, yy + 5, 3.4f, 0xFFFFD166, true);
                if (d == null) {
                    textCenter(c, "Vide", x + 13.5f, yy + 15, 4.5f, Color.WHITE, true);
                    textCenter(c, "Équipe un pet dans l'inventaire", x + 13.5f, yy + 20, 3, 0xFFD8B4FE, false);
                } else {
                    JSONObject sp = speciesOf(d.optString("species"));
                    pushGLClip(x + 0.7f, yy + 6.5f, 25.6f, 13.5f);
                    drawDragonEx(c, x + 13.5f, yy + 13.2f, 6.2f, sp, d.optInt("stage"), false, d);
                    popGLClip();
                    textCenterFit(c, d.optString("name"), x + 13.5f, yy + 23.5f, 3.6f, Color.WHITE, true, 25.6f);
                    textCenter(c, multText(d.optInt("multiplier_x100", 100)) + " • Niv." + d.optInt("level")
                                    + (d.optBoolean("shiny") ? " ✨" : "") + (d.optInt("size_tier") > 0 ? " 🦣" : ""),
                            x + 13.5f, yy + 25.5f, 3.2f, 0xFFFFE58A, true);
                    final int did = d.optInt("id");
                    touch(x, yy, 27, 29, () -> openPetDetailDragon(did, null));
                }
            }
            float by = cy + 64;
            card(c, 15, by, 84, 17, 0xFF0A0618);
            text(c, "🪙 Or " + multText(mult == null ? 100 : mult.optInt("gold", 100))
                            + "    💎 Gemmes " + multText(mult == null ? 100 : mult.optInt("gems", 100))
                            + "    ⭐ XP " + multText(mult == null ? 100 : mult.optInt("xp", 100))
                            + "    ⚔️ Combat " + multText(mult == null ? 100 : mult.optInt("combat", 100)),
                    18, by + 7, 4.2f, 0xFFFFE58A, true);
            text(c, "Plus tes pets équipés sont rares, shiny, géants et montés, plus le deck rapporte. Aucun argent réel.",
                    18, by + 13, 3.5f, 0xFFD8B4FE, false);
            by += 20;
            button(c, 15, by, 27, 10, "✨ Meilleur deck auto", 0xFF6A1B9A, () -> command("deck_auto", null, true));
            button(c, 43, by, 27, 10, "🐉 Choisir un pet précis", 0xFFAD1457,
                    () -> openPick44("team", SCR_TEAM));
            button(c, 71, by, 28, 10, "🥚 Ouvrir des œufs", 0xFFEF6C00,
                    () -> openBoutique48(0));
            by += 13;
            button(c, 15, by, 27, 9, "Vider le deck", 0xFF312E81, () -> command("deck_clear", null, true));
            button(c, 43, by, 27, 9, "⚔️ Aller combattre", 0xFFEF6C00,
                    () -> goScreen(SCR_BATTLE, "Combat", "Arènes, donjons et raids…", "⚔️"));
            button(c, 71, by, 28, 9, "📖 Voir l'index", 0xFF3949AB,
                    () -> goScreen(SCR_INDEX, "Index", "2 000 espèces, 1 000 archétypes…", "📖"));
            by += 13;
            anchor46("Équipes par jeu", by);
            text(c, "🐉 Équipes par jeu — tes pets d'inventaire partout", 15, by + 5,
                    4.4f, Color.WHITE, true); by += 9;
            text(c, "Choisis qui part au raid, à l'arène, au combat, aux mini-jeux et en expédition.",
                    15, by + 4, 3.3f, 0xFFD8B4FE, false); by += 8;
            for (int i = 0; i < TEAM48_GAMES.length; i++) {
                final String game = TEAM48_GAMES[i];
                float x = 15 + (i % 2) * 42.5f;
                float yy = by + (i / 2) * 13;
                java.util.List<Integer> ids48 = team48Ids(game);
                button(c, x, yy, 41.5f, 11.5f,
                        TEAM48_LABELS[i] + " " + ids48.size() + "/" + team48Size(game)
                                + (ids48.isEmpty() ? " (plus forts)" : ""),
                        ids48.isEmpty() ? 0xFF312E81 : 0xFF065F46,
                        () -> openTeamPick48(game, SCR_TEAM));
            }
            by += 3 * 13;
            text(c, trunc("Raid : " + team48Names("raid", 6), 62), 15, by + 4, 3.1f, 0xFFFFE58A, false);
            text(c, trunc("Arène : " + team48Names("arena", 6), 62), 15, by + 8.5f, 3.1f, 0xFF67E8F9, false);
            return by + 13;
        }

        private float drawEggsTabs15(Canvas c, float y) {
            // 46 onglets Œufs/Index/Élevage dans la barre rapide collante :
            // plus de rangée doublon dans le contenu.
            return y;
        }
        private float drawKingdomPanel15(Canvas c, float y) {
            anchor46("Mon royaume", y); text(c, "🏰 Mon royaume", 3, y + 5, 5.4f, Color.WHITE, true);
            drawRaidAsset25(c, "buildings", 0, 58, y - 1, 17, 15);
            drawRaidAsset25(c, "pets_hd", 4, 76, y + 2, 13, 12);
            drawRaidAsset25(c, "buildings", 4, 89, y + 1, 10, 13);
            y += 16;
            int shown = 0;
            for (String[] r : ROUTES37) {
                if (!"0".equals(r[1]) || "royaume".equals(r[0])) continue;
                final String rid = r[0];
                button(c, 3 + (shown % 2) * 48, y + (shown / 2) * 12, 46, 10,
                        r[2] + " " + r[3], 0xFF17082E, () -> openRoute37(rid));
                shown++;
            }
            y += ((shown + 1) / 2) * 12 + 2;
            button(c, 3, y, 94, 11, "▶ Entrer dans mon royaume 3D", 0xFF7C3AED,
                    () -> goScreen(SCR_WORLD3D, "Royaume", "Citadelle dragon, bâtiments et pets…", "🏰"));
            return y + 15;
        }
        private float drawOpenWorld15(Canvas c, float y) {
            // 37 écran Îles unique : pets errants, 25 îles achetables
            // directement (aucun ordre, aucun niveau joueur), îles
            // thématiques, anneau/terraformage. Aucun contenu supprimé.
            JSONObject ow = state.optJSONObject("openworld15");
            JSONObject m37 = state.optJSONObject("modes37");
            anchor46("Îles & pets errant", y); text(c, "🏝️ Îles & pets errants", 3, y + 5, 5.4f, Color.WHITE, true);
            button(c, 68, y, 29, 9, "🏰 Mon royaume", 0xFF7C3AED,
                    () -> goScreen(SCR_WORLD3D, "Royaume", "Citadelle dragon…", "🏰"));
            y += 12;
            if (ow != null) {
                card(c, 3, y, 94, 30, 0xFF17452F);
                text(c, "🌿 Pet sauvage : " + ow.optString("wild_name") + "  Niv." + ow.optInt("wild_level"),
                        6, y + 7, 4.2f, Color.WHITE, true);
                bar(c, 6, y + 10, 58, 3.5f, ow.optInt("wild_max_hp") == 0 ? 0
                        : ow.optInt("wild_hp") / (float) ow.optInt("wild_max_hp"), 0xFF22D3EE);
                text(c, "PV " + ow.optInt("wild_hp") + "/" + ow.optInt("wild_max_hp")
                        + " • capture " + ow.optInt("capture_chance_pct") + "%", 6, y + 17, 3.4f, 0xFFFFE58A, false);
                button(c, 6, y + 19.5f, 21, 8.5f, "🔎 Chercher", 0xFF0891B2,
                        () -> command("wild_encounter15", null, true));
                button(c, 29, y + 19.5f, 21, 8.5f, "⚔️ Attaquer", 0xFFEF6C00,
                        () -> command("wild_action15", extra("action", "attack"), true));
                button(c, 52, y + 19.5f, 21, 8.5f, "✨ Capturer", 0xFFAD1457,
                        () -> command("wild_action15", extra("action", "capture"), true));
                button(c, 75, y + 19.5f, 19, 8.5f, "🏃 Fuir", 0xFF312E81,
                        () -> command("wild_action15", extra("action", "flee"), true));
                y += 34;
            }
            text(c, "🐾 Pets errants sur chaque île (même avant l'achat) — touche une île pour l'acheter directement",
                    3, y + 5, 3.8f, 0xFFA7F3D0, true); y += 9;
            JSONArray wander = m37 == null ? null : m37.optJSONArray("island_wanderers");
            JSONArray islands = ow == null ? null : ow.optJSONArray("islands");
            if (islands != null) for (int i = 0; i < islands.length(); i++) {
                JSONObject isl = islands.optJSONObject(i); if (isl == null) continue;
                float x = 3 + (i % 3) * 32;
                if (i % 3 == 0 && i > 0) y += 27;
                boolean owned = isl.optBoolean("owned");
                card(c, x, y, 30, 25, owned ? 0xFF6D28D9 : 0xFF1E3A5F);
                textCenterFit(c, isl.optString("name"), x + 15, y + 5, 3.1f, Color.WHITE, true, 28);
                JSONObject wi = wander != null && i < wander.length() ? wander.optJSONObject(i) : null;
                JSONArray pets = wi == null ? null : wi.optJSONArray("pets");
                if (pets != null) for (int k = 0; k < Math.min(3, pets.length()); k++) {
                    JSONObject wp = pets.optJSONObject(k); if (wp == null) continue;
                    float bob = calmMode() ? 0 : (float) Math.sin(System.currentTimeMillis() / 420.0 + wp.optDouble("phase")) * 0.7f;
                    JSONObject sp = speciesOf(wp.optString("species"));
                    drawDragonEx(c, x + 6 + k * 9, y + 13 + bob, 4.2f, sp, 1, false, null);
                }
                textCenter(c, owned ? "✓ à toi" : "Acheter " + isl.optInt("cost_gems") + "💎",
                        x + 15, y + 22.5f, 3.2f, 0xFFFFE58A, true);
                final int islandId = isl.optInt("id", i);
                if (!owned) touch(x, y, 30, 25, () -> confirmDialog(
                        "Acheter " + isl.optString("name") + " ?",
                        isl.optInt("cost_gems") + " gemmes gagnées en jeu. Ses pets errants restent visibles.",
                        () -> command("openworld_buy_island", extra("island_id", islandId), true)));
                else touch(x, y, 30, 25, () -> command("wander37", extra("island_id", islandId), true));
                if (i == islands.length() - 1) y += 27;
            }
            y += 4;
            anchor46("Îles thématiques", y); text(c, "🎨 Îles thématiques — bonus quand c'est ton île courante", 3, y + 5, 4.4f, Color.WHITE, true);
            y += 9;
            JSONArray themed = arr("themed_islands");
            for (int i = 0; i < themed.length(); i++) {
                JSONObject t = themed.optJSONObject(i); if (t == null) continue;
                float x = 3 + (i % 2) * 48;
                if (i % 2 == 0 && i > 0) y += 21;
                boolean unlocked = t.optBoolean("unlocked");
                card(c, x, y, 46, 19, t.optBoolean("current") ? 0xFF6D28D9 : 0xFF1E1B4B);
                text(c, fit(t.optString("name") + " Niv." + t.optInt("level"), 42, 3.6f), x + 3, y + 6, 3.6f, Color.WHITE, true);
                text(c, fit(t.optString("bonus_desc"), 42, 2.7f), x + 3, y + 10.5f, 2.7f, 0xFF67E8F9, false);
                final int tid = t.optInt("id", i);
                if (!unlocked) button(c, x + 3, y + 12, 40, 6, "🔓 Acheter " + t.optInt("unlock_gems") + "💎",
                        0xFFEF6C00, () -> confirmDialog("Débloquer " + t.optString("name") + " ?",
                                t.optInt("unlock_gems") + " gemmes gagnées en jeu.",
                                () -> command("island_unlock", extra("island_id", tid, "confirm", true), true)));
                else if (!t.optBoolean("current")) {
                    button(c, x + 3, y + 12, 19, 6, "✈️ Voyager", 0xFF7C3AED,
                            () -> command("island_travel", extra("island_id", tid), true));
                    button(c, x + 24, y + 12, 19, 6, "⬆ " + t.optLong("upgrade_cost") + "🪙", 0xFF3949AB,
                            () -> command("island_upgrade", extra("island_id", tid), true));
                } else button(c, x + 3, y + 12, 40, 6, "📍 Actuelle • ⬆ " + t.optLong("upgrade_cost") + "🪙",
                        0xFF3949AB, () -> command("island_upgrade", extra("island_id", tid), true));
                if (i == themed.length() - 1) y += 21;
            }
            y += 4;
            anchor46("Anneau & terraform", y); text(c, "🛠️ Anneau & terraformage de ton île", 3, y + 5, 4.4f, Color.WHITE, true);
            y += 9;
            y = drawIslandTab(c, y);
            return y + 6;
        }
        private float drawForge15Tab(Canvas c, float y) {
            JSONObject f = state.optJSONObject("forge15");
            anchor46("Forge & personnage", y); text(c, "🔨 Forge & personnage", 3, y + 5, 5.2f, Color.WHITE, true); y += 10;
            if (f == null) return y + 8;
            text(c, "👤 " + f.optString("character_style_name") + " • " + f.optString("character_color_name")
                    + " • " + f.optString("character_title_name") + " • puissance forge " + f.optInt("power"),
                    3, y + 5, 3.8f, 0xFFFFE58A, true); y += 9;
            button(c, 3, y, 30, 9, "🎭 Style", 0xFF6A1B9A, () -> command("character15", extra("part", "style"), true));
            button(c, 35, y, 30, 9, "🎨 Couleur", 0xFFAD1457, () -> command("character15", extra("part", "color"), true));
            button(c, 67, y, 30, 9, "👑 Titre", 0xFFEF6C00, () -> command("character15", extra("part", "title"), true));
            y += 12;
            JSONArray items = f.optJSONArray("items");
            if (items != null) for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i); if (it == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 22;
                card(c, x, y, 46, 20, 0xFF1E1B4B);
                text(c, it.optString("name") + " Niv." + it.optInt("level"), x + 3, y + 6, 4, Color.WHITE, true);
                text(c, "Puissance +" + it.optInt("power"), x + 3, y + 11, 3.2f, 0xFF67E8F9, false);
                final String id = it.optString("id");
                button(c, x + 3, y + 13, 40, 6, "Forger " + it.optLong("cost_gold") + "🪙 " + it.optInt("cost_tools") + "🔧",
                        0xFFEF6C00, () -> command("forge15", extra("id", id), true));
                if (i == items.length() - 1) y += 22;
            }
            return y + 6;
        }
        private float drawCards15Tab(Canvas c, float y) {
            JSONObject cd = state.optJSONObject("cards15");
            anchor46("Cartes", y); text(c, "🃏 Cartes : tower defense & arène", 3, y + 5, 5.2f, Color.WHITE, true); y += 11;
            if (cd == null) return y + 8;
            card(c, 3, y, 46, 34, 0xFF263238);
            text(c, "🗼 Tower defense Niv." + cd.optInt("td_level"), 6, y + 7, 4.2f, Color.WHITE, true);
            text(c, "Place tes cartes pets sur le chemin", 6, y + 13, 3.3f, 0xFF67E8F9, false);
            text(c, "Puissance " + cd.optInt("td_power"), 6, y + 18, 3.5f, 0xFFFFE58A, true);
            button(c, 6, y + 23, 40, 9, "🃏 Placer les cartes", 0xFF7C3AED,
                    () -> command("td_card15", null, true));
            card(c, 51, y, 46, 34, 0xFF4A148C);
            text(c, "⚔️ Arène cartes Niv." + cd.optInt("arena_level"), 54, y + 7, 4.2f, Color.WHITE, true);
            text(c, "Déploie tes cartes en temps réel simulé", 54, y + 13, 3.3f, 0xFFE1BEE7, false);
            text(c, "Puissance " + cd.optInt("arena_power"), 54, y + 18, 3.5f, 0xFFFFE58A, true);
            button(c, 54, y + 23, 40, 9, "🃏 Déployer", 0xFFAD1457,
                    () -> command("arena_card15", null, true));
            y += 39;
            text(c, "🏆 Tournois gagnés " + cd.optInt("tournament_wins")
                    + " • dégâts boss " + cd.optInt("boss_war_damage")
                    + " • visites royaumes " + cd.optInt("kingdom_visits"), 3, y + 5, 3.7f, Color.WHITE, true);
            y += 9;
            JSONArray replays = cd.optJSONArray("replays");
            if (replays != null) for (int i = Math.max(0, replays.length() - 6); i < replays.length(); i++) {
                text(c, trunc("▶ " + replays.optString(i), 72), 3, y + 4, 3.3f, 0xFFD8B4FE, false); y += 6;
            }
            y += 4;
            JSONObject ex = state.optJSONObject("extras15");
            if (ex != null) {
                text(c, "📅 Calendrier hebdo : raids, ombre, méga, heure de raid, spotlight, découvertes",
                        3, y + 5, 4.4f, Color.WHITE, true); y += 8;
                JSONArray cal = ex.optJSONArray("calendar");
                if (cal != null) for (int i = 0; i < cal.length(); i++) {
                    JSONObject d = cal.optJSONObject(i); if (d == null) continue;
                    float x = 3 + i * 13.4f;
                    card(c, x, y, 12.6f, 16, i == 0 ? 0xFFAD1457 : 0xFF263238);
                    textCenter(c, trunc(d.optString("label"), 18), x + 6.3f, y + 6, 2.5f, Color.WHITE, true);
                    textCenter(c, "+" + d.optInt("bonus_pct") + "%", x + 6.3f, y + 11.5f, 2.8f, 0xFFFFE58A, true);
                }
                y += 19;
                text(c, "🏟️ Arène lanes — élixir " + ex.optInt("elixir") + " • prochaine carte • 🗑️ poubelle = recycler",
                        3, y + 5, 4.4f, Color.WHITE, true); y += 8;
                JSONArray lanes = ex.optJSONArray("lanes");
                if (lanes != null) for (int i = 0; i < lanes.length(); i++) {
                    JSONObject l = lanes.optJSONObject(i); if (l == null) continue;
                    float x = 3 + i * 31.5f;
                    card(c, x, y, 30, 15, 0xFF17082E);
                    textCenter(c, l.optString("name"), x + 15, y + 6, 3.4f, Color.WHITE, true);
                    textCenter(c, "Tour " + l.optInt("tower_hp") + " PV • ennemi " + l.optInt("enemy_power"),
                            x + 15, y + 11.5f, 2.9f, 0xFFFFE58A, false);
                }
                y += 18;
                JSONArray hand = ex.optJSONArray("hand");
                if (hand != null) for (int i = 0; i < hand.length(); i++) {
                    JSONObject hc = hand.optJSONObject(i); if (hc == null) continue;
                    float x = 3 + i * 11.8f;
                    card(c, x, y, 11, 18, 0xFF4A148C);
                    textCenter(c, trunc(hc.optString("name"), 14), x + 5.5f, y + 6, 2.4f, Color.WHITE, true);
                    textCenter(c, hc.optString("rarity") + " • coût " + hc.optInt("cost"), x + 5.5f, y + 11, 2.3f, 0xFFFFE58A, false);
                    textCenter(c, "x" + hc.optInt("owned"), x + 5.5f, y + 15.5f, 2.6f, 0xFF67E8F9, true);
                }
                y += 21;
                JSONObject hero = ex.optJSONObject("hero");
                if (hero != null) {
                    text(c, "🦸 Fiche héros Niv." + hero.optInt("level") + " • puissance " + hero.optInt("power")
                            + " • PV " + hero.optInt("hp") + " • ATQ " + hero.optInt("attack")
                            + " • DÉF " + hero.optInt("defense"), 3, y + 5, 4.2f, Color.WHITE, true);
                    y += 8;
                    JSONArray sk = hero.optJSONArray("skills");
                    if (sk != null) for (int i = 0; i < sk.length(); i++) {
                        JSONObject k = sk.optJSONObject(i); if (k == null) continue;
                        text(c, "✨ " + k.optString("name") + " Niv." + k.optInt("level"),
                                3 + i * 31.5f, y + 4, 3.4f, 0xFF67E8F9, true);
                    }
                    y += 7;
                    button(c, 3, y, 30, 9, "⬆ Compétence héros", 0xFF6A1B9A,
                            () -> command("hero_skill15", null, true));
                    button(c, 35, y, 30, 9, "🏆 Bonus ligue", 0xFFEF6C00,
                            () -> command("league_claim15", null, true));
                    y += 12;
                }
                JSONObject altar = ex.optJSONObject("altar");
                if (altar != null) {
                    text(c, "🔮 Autel d'invocation — Commun 34% • Peu commun 28% • Rare 20% • Épique 12% • Légendaire 6% • ×10 garanti Épique+",
                            3, y + 5, 4.0f, Color.WHITE, true); y += 8;
                    button(c, 3, y, 45, 10, "🔮 Invoquer x1 (" + altar.optInt("cost_x1_gems") + "💎)", 0xFFAD1457,
                            () -> command("summon15", extra("count", 1), true));
                    button(c, 51, y, 45, 10, "🔮 Invoquer x3 (" + altar.optInt("cost_x3_gems") + "💎)", 0xFF6A1B9A,
                            () -> command("summon15", extra("count", 3), true));
                    y += 13;
                }
                JSONObject war = ex.optJSONObject("clan_war");
                if (war != null) {
                    text(c, "🗺️ Guerre de clan (carte) — ⭐ " + war.optInt("stars_total")
                            + " • attaques restantes " + war.optInt("attacks_left"), 3, y + 5, 4.4f, Color.WHITE, true);
                    y += 8;
                    JSONArray map = war.optJSONArray("map");
                    if (map != null) for (int i = 0; i < map.length(); i++) {
                        JSONObject n = map.optJSONObject(i); if (n == null) continue;
                        float x = 3 + i * 9.4f;
                        card(c, x, y, 8.6f, 14, n.optBoolean("scouted") ? 0xFF6D28D9 : 0xFF37474F);
                        textCenter(c, "" + n.optInt("node"), x + 4.3f, y + 6, 3.2f, Color.WHITE, true);
                        textCenter(c, "⭐".repeat(Math.max(0, n.optInt("stars"))), x + 4.3f, y + 11, 2.4f, 0xFFFFE58A, true);
                    }
                    y += 17;
                    button(c, 3, y, 30, 9, "🔎 Scout", 0xFF0891B2,
                            () -> command("clan_war15", extra("action", "scout"), true));
                    button(c, 35, y, 30, 9, "⚔️ Attaquer", 0xFFEF6C00,
                            () -> command("clan_war15", extra("action", "attack"), true));
                    y += 12;
                }
                anchor46("Cartes", y);
                button(c, 3, y, 94, 10, "🛍️ Boutique › Objets — cartes, rotation quotidienne et coffres", 0xFFAD1457,
                        () -> openBoutique48(2));
                y += 13;
                JSONArray leagues = ex.optJSONArray("leagues");
                if (leagues != null) {
                    StringBuilder sb = new StringBuilder("🏆 Ligues : ");
                    for (int i = 0; i < leagues.length(); i++) {
                        JSONObject l = leagues.optJSONObject(i); if (l == null) continue;
                        sb.append(l.optString("name")).append(" +").append(l.optInt("loot_bonus_pct")).append("%  ");
                    }
                    text(c, trunc(sb.toString(), 78), 3, y + 5, 3.6f, 0xFFFFE58A, true); y += 8;
                }
                JSONObject chest = ex.optJSONObject("chest");
                if (chest != null) {
                    card(c, 3, y, 94, 24, 0xFF3B0764);
                    text(c, "👑 Victoire — couronnes " + chest.optInt("crowns")
                            + (chest.optBoolean("ready") ? " • coffre prêt !" : " • coffre en préparation")
                            + " • ouvert x" + chest.optInt("opens"), 6, y + 7, 4.2f, Color.WHITE, true);
                    JSONArray rw = chest.optJSONArray("rewards");
                    StringBuilder sb = new StringBuilder();
                    if (rw != null) for (int i = 0; i < rw.length(); i++)
                        sb.append(rw.optString(i)).append(i + 1 < rw.length() ? " • " : "");
                    text(c, trunc(sb.length() == 0 ? chest.optString("preview") : sb.toString(), 76),
                            6, y + 13, 3.4f, 0xFFFFE58A, false);
                    button(c, 6, y + 16, 40, 7, "🎁 Ouvrir le coffre", 0xFFEF6C00,
                            () -> command("chest_open15", null, true));
                    button(c, 50, y + 16, 40, 7, "↻ Rejouer (arène cartes)", 0xFFAD1457,
                            () -> command("arena_card15", null, true));
                    y += 27;
                }
                JSONObject elite = ex.optJSONObject("elite_defense");
                if (elite != null) {
                    card(c, 3, y, 94, 20, 0xFF263238);
                    text(c, "🛡️ Défense élite — " + elite.optString("name") + " Niv." + elite.optInt("level")
                            + " • PV " + elite.optInt("hp") + " • DPS " + elite.optInt("dps"), 6, y + 7, 4.2f, Color.WHITE, true);
                    text(c, "Zone " + elite.optString("zone") + " • vitesse " + elite.optString("speed")
                            + " • cibles " + elite.optString("targets") + " • portée " + elite.optInt("range"),
                            6, y + 14, 3.6f, 0xFFFFE58A, false);
                    y += 23;
                }
                JSONObject siege = ex.optJSONObject("siege");
                if (siege != null) {
                    text(c, "🔨 Machine de siège Niv." + siege.optInt("level")
                            + " • PV " + siege.optInt("hp_before") + "→" + siege.optInt("hp_after")
                            + " • DPS " + siege.optInt("dps_before") + "→" + siege.optInt("dps_after")
                            + " • " + siege.optLong("cost_gold") + "🪙 • " + siege.optInt("time_seconds")
                            + "s • 🔨x" + siege.optInt("hammer_cost"), 3, y + 5, 3.9f, Color.WHITE, true);
                    y += 8;
                    button(c, 3, y, 45, 9, "🔨 Améliorer la machine", 0xFFEF6C00,
                            () -> command("siege_upgrade15", null, true));
                    button(c, 51, y, 45, 9, "🏆 Promotion de ligue", 0xFFAD1457,
                            () -> command("league_claim15", null, true));
                    y += 12;
                }
                anchor46("Choisis 1 récompen", y); text(c, "🎁 Choisis 1 récompense parmi 2 cartes", 3, y + 5, 4.4f, Color.WHITE, true); y += 8;
                JSONArray choice = ex.optJSONArray("reward_choice");
                if (choice != null) for (int i = 0; i < choice.length(); i++) {
                    JSONObject rc = choice.optJSONObject(i); if (rc == null) continue;
                    float x = 3 + i * 48;
                    card(c, x, y, 46, 18, 0xFF4A148C);
                    textCenter(c, rc.optString("name") + " • " + rc.optString("rarity"), x + 23, y + 7, 3.8f, Color.WHITE, true);
                    textCenter(c, rc.optString("progress"), x + 23, y + 12, 3.2f, 0xFFFFE58A, false);
                    final String rid = rc.optString("id");
                    touch(x, y, 46, 18, () -> command("reward_choice15", extra("id", rid), true));
                }
                y += 21;
                JSONObject field = ex.optJSONObject("arena_field");
                if (field != null) {
                    text(c, "🏟️ Arène : " + field.optInt("towers") + " tours • " + field.optInt("bridges")
                            + " ponts • rivière • élixir " + field.optInt("elixir")
                            + " • timer " + field.optInt("timer_seconds") + "s", 3, y + 5, 4.2f, Color.WHITE, true);
                    y += 8;
                }
                text(c, "🏺 Index des reliques — groupes, raretés, stats, effets et lore (18 reliques)",
                        3, y + 5, 4.4f, Color.WHITE, true); y += 8;
                JSONArray relics = ex.optJSONArray("relics");
                if (relics != null) for (int i = 0; i < relics.length(); i++) {
                    JSONObject r = relics.optJSONObject(i); if (r == null) continue;
                    float x = 3 + (i % 3) * 31.5f;
                    if (i % 3 == 0 && i > 0) y += 16;
                    card(c, x, y, 30, 14, r.optBoolean("owned") ? 0xFF6D28D9 : 0xFF37474F);
                    textCenter(c, trunc(r.optString("name"), 20), x + 15, y + 5.5f, 3.1f, Color.WHITE, true);
                    textCenter(c, r.optString("group") + " • " + r.optString("rarity")
                            + " • +" + r.optInt("stat_bonus_pct") + "%", x + 15, y + 10.5f, 2.8f, 0xFFFFE58A, false);
                    if (i == relics.length() - 1) y += 16;
                }
                button(c, 3, y, 45, 9, "🏺 Obtenir une relique", 0xFF6A1B9A,
                        () -> command("relic_claim15", null, true));
                button(c, 51, y, 45, 9, "🐉 Emblème : " + ex.optString("emblem_name"), 0xFF0891B2,
                        () -> command("emblem15", null, true));
                y += 12;
                JSONObject village = ex.optJSONObject("village_dense");
                if (village != null) {
                    text(c, "🏘️ Village dense — murs " + village.optInt("walls")
                            + " • défenses " + village.optInt("defenses")
                            + " • or/h " + village.optInt("gold_rate")
                            + " • nourriture/h " + village.optInt("food_rate"), 3, y + 5, 4.2f, Color.WHITE, true);
                    y += 8;
                    button(c, 3, y, 45, 10, "⚔️ Attack (attaquer)", 0xFFEF6C00,
                            () -> command("kingdom_attack15", extra("scope", "mondial"), true));
                    button(c, 51, y, 45, 10, "🛍️ Boutique", 0xFF7C3AED,
                            () -> openBoutique48(3));
                    y += 13;
                }
                JSONObject lobby = ex.optJSONObject("lobby");
                if (lobby != null) {
                    text(c, "🎴 Lobby cartes — coffres slots " + lobby.optInt("chest_slots")
                            + " • timers : Prêt, 12 min, 1 h, 3 h", 3, y + 5, 4.4f, Color.WHITE, true);
                    y += 8;
                    button(c, 3, y, 30, 10, "⚔️ Battle", 0xFFAD1457,
                            () -> command("arena_card15", null, true));
                    button(c, 35, y, 30, 10, "🛍️ Boutique", 0xFF7C3AED,
                            () -> openBoutique48(3));
                    button(c, 67, y, 30, 10, "🃏 Cards", 0xFF6A1B9A,
                            () -> command("td_card15", null, true));
                    y += 13;
                }
            }
            return y + 4;
        }

        private float drawEggShop(Canvas c, float y) {
            y = drawEggsTabs15(c, y);
            JSONObject shop = state.optJSONObject("egg_shop");
            JSONArray eggs = shop == null ? new JSONArray() : shop.optJSONArray("eggs");
            if (eggs == null) eggs = new JSONArray();
            JSONObject deck = state.optJSONObject("deck");
            text(c, fit("🥚 Œufs — onglet de la Boutique unique (" + eggs.length() + " œufs)", 54, 5.0f),
                    15, y + 5, 5.0f, Color.WHITE, true);
            button(c, 72, y - 1, 27, 8, "🛍️ Boutique (onglets)", 0xFFAD1457,
                    () -> openBoutique48(0));
            text(c, "Monnaie du jeu seulement • chances exactes • pitié garantie • deck puissance "
                            + (deck == null ? 0 : deck.optInt("power")) + " • œufs ouverts "
                            + (shop == null ? 0 : shop.optLong("opened")),
                    15, y + 10.5f, 3.6f, 0xFFFFE58A, true);
            drawKeyRail(c, y + 13);
            float ey = y + 13;
            // Sélecteur d'œufs par ère / île / événement
            for (int i = 0; i < eggs.length(); i++) {
                JSONObject e = eggs.optJSONObject(i);
                if (e == null) continue;
                float x = 15 + (i % 6) * 14.2f;
                float yy = ey + (i / 6) * 10;
                boolean sel = selectedEggId.equals(e.optString("id"));
                boolean unlocked = e.optBoolean("unlocked");
                final String eid = e.optString("id");
                button(c, x, yy, 13.4f, 9, (unlocked ? "" : "🔒") + trunc(e.optString("name").replace("Œuf ", ""), 11),
                        sel ? 0xFFAD1457 : unlocked ? 0xFF1E1B4B : 0xFF37474F,
                        () -> { selectedEggId = eid; invalidate(); });
            }
            ey += ((eggs.length() + 5) / 6) * 10 + 2;
            JSONObject egg = null;
            for (int i = 0; i < eggs.length(); i++) {
                JSONObject e = eggs.optJSONObject(i);
                if (e != null && selectedEggId.equals(e.optString("id"))) egg = e;
            }
            if (egg == null && eggs.length() > 0) egg = eggs.optJSONObject(0);
            if (egg == null) return ey + 10;
            final JSONObject selectedEgg = egg;
            card(c, 15, ey, 84, 58, 0xFF2A1A2E);
            card(c, 15, ey, 84, 2.4f, 0xFFFFD166);
            // Fond de décor propre à cet œuf (catégorie + décor nommés).
            paint.setColor(elementColor(egg.optInt("element")));
            c.drawOval(new RectF(17*u(), (ey+4)*u(), 37*u(), (ey+30)*u()), paint);
            paint.setColor(0xFF22C55E);
            c.drawOval(new RectF(18*u(), (ey+24)*u(), 36*u(), (ey+31)*u()), paint);
            drawTree(c, 20, ey + 27, 4.5f, 0xFF6D28D9);
            drawTree(c, 34, ey + 27, 4f, 0xFF7C3AED);
            drawEggEx(c, 27, ey + 17, 11, egg.optInt("element"), 4,
                    egg.optString("background"), egg.optInt("quality") % 4);
            textCenter(c, trunc(egg.optString("category") + " • " + egg.optString("background_name"), 24),
                    27, ey + 34, 2.8f, 0xFFFFE58A, true);
            text(c, egg.optString("name") + (egg.optBoolean("limited") ? " ⭐ LIMITÉ" : ""), 38, ey + 8, 5, Color.WHITE, true);
            text(c, trunc(egg.optString("desc"), 62), 38, ey + 13.5f, 3.5f, 0xFFE1BEE7, false);
            String price = egg.optLong("cost_gems") > 0 ? egg.optLong("cost_gems") + " 💎" : egg.optLong("cost_gold") + " 🪙";
            text(c, "Prix x1 : " + price + " • x3 -5% • x10 -10% • " + egg.optInt("pool_count") + " pets possibles",
                    38, ey + 18.5f, 3.8f, 0xFFFFE58A, true);
            text(c, "Pitié épique+ : " + egg.optInt("pity_epic") + "/" + egg.optInt("pity_epic_at", 30)
                            + " • légendaire/secret : " + egg.optInt("pity_legend") + "/" + egg.optInt("pity_legend_at", 100)
                            + " • ✨ shiny " + (egg.optInt("shiny_chance_per_mille") / 10.0) + "%"
                            + " • 🦣 géant " + (egg.optInt("giant_chance_per_mille") / 10.0) + "%",
                    38, ey + 23.5f, 3.4f, 0xFFD8B4FE, false);
            if (!egg.optBoolean("unlocked"))
                text(c, "🔒 Verrouillé : débloque son ère ou son île d'abord.", 38, ey + 28.5f, 3.7f, 0xFFFFAB91, true);
            else if ((deck == null ? 0 : deck.optInt("power")) < egg.optInt("required_deck_power"))
                text(c, "🔒 Monde verrouillé : puissance de deck " + (deck == null ? 0 : deck.optInt("power"))
                        + "/" + egg.optInt("required_deck_power") + " requise.", 38, ey + 28.5f, 3.7f, 0xFFFFAB91, true);
            // Chances exactes
            JSONArray outcomes = egg.optJSONArray("outcomes");
            float oy = ey + 32;
            text(c, "Chances exactes (total 100%) :", 17, oy + 4, 3.8f, Color.WHITE, true);
            oy += 6;
            if (outcomes != null) for (int i = 0; i < outcomes.length(); i++) {
                JSONObject o = outcomes.optJSONObject(i);
                if (o == null) continue;
                float x = 17 + (i % 3) * 27;
                float yy = oy + (i / 3) * 8;
                text(c, o.optString("name") + " " + o.optDouble("chance_pct") + "%", x, yy + 4, 3.4f,
                        o.optBoolean("secret") ? 0xFFFFD166 : Color.WHITE, true);
                bar(c, x, yy + 5, 24, 2.2f, (float) (o.optDouble("chance_pct") / 100.0),
                        rarityColor(o.optInt("rarity")));
            }
            ey += 61;
            // Pets possibles
            text(c, "Pets possibles dans cet œuf (exemples) :", 15, ey + 5, 4.2f, Color.WHITE, true);
            ey += 8;
            JSONArray sample = egg.optJSONArray("sample");
            if (sample != null) for (int i = 0; i < Math.min(6, sample.length()); i++) {
                JSONObject sp = speciesOf(sample.optJSONObject(i).optString("species"));
                JSONObject info = sample.optJSONObject(i);
                float x = 15 + i * 14.2f;
                card(c, x, ey, 13.4f, 24, rarityColor(info.optInt("rarity")));
                card(c, x + 0.6f, ey + 0.6f, 12.2f, 22.8f, 0xFF160A2E);
                drawDragonEx(c, x + 6.7f, ey + 8.5f, 5.2f, sp, 2, false,
                        info.optBoolean("discovered") ? ownedDragonForSpecies(info.optString("species")) : null);
                textCenter(c, trunc(info.optString("name"), 12), x + 6.7f, ey + 15.5f, 2.8f, Color.WHITE, true);
                textCenter(c, trunc(info.optString("rarity_name"), 12), x + 6.7f, ey + 18.8f, 2.6f, 0xFFFFE58A, true);
                textCenter(c, info.optBoolean("discovered") ? "✓ index" : "? nouveau", x + 6.7f, ey + 22, 2.6f, 0xFF67E8F9, false);
            }
            ey += 27;
            // Achats x1 x3 x10 + chance + auto-éclosion
            int[] counts = {1, 3, 10};
            for (int i = 0; i < 3; i++) {
                final int count = counts[i];
                long totalGold = egg.optLong("cost_gold") * count * (count == 10 ? 90 : count == 3 ? 95 : 100) / 100;
                long totalGems = egg.optLong("cost_gems") * count * (count == 10 ? 90 : count == 3 ? 95 : 100) / 100;
                String label = "🥚 Ouvrir x" + count + " — " + (totalGems > 0 ? totalGems + "💎" : totalGold + "🪙");
                button(c, 15 + i * 28.5f, ey, 27, 11, label, i == 2 ? 0xFFAD1457 : 0xFF7C3AED, () -> {
                    Runnable buy = () -> command("egg_shop_buy",
                            extra("egg_id", selectedEgg.optString("id"), "count", count, "confirm", true), true);
                    if (totalGold >= 5000 || totalGems > 0)
                        confirmDialog("Ouvrir " + selectedEgg.optString("name") + " x" + count + " ?",
                                "Coût : " + (totalGems > 0 ? totalGems + " gemmes gagnables" : totalGold + " or")
                                        + ". Chances exactes affichées ci-dessus, pitié incluse. Aucun argent réel.",
                                buy);
                    else buy.run();
                });
            }
            ey += 14;
            button(c, 15, ey, 27, 10, "🍀 Chance : " + (shop == null ? 0 : shop.optInt("luck_charges")) + " (+10 / 3💎)",
                    0xFF6D28D9, () -> command("egg_luck_buy", extra("packs", 1), true));
            button(c, 43, ey, 27, 10, shop != null && shop.optBoolean("auto_hatch")
                            ? "⚡ Auto-éclosion OUI" : "🐣 Auto-éclosion NON (nurserie)",
                    0xFF3949AB, () -> command("egg_auto_hatch_toggle", null, true));
            button(c, 71, ey, 28, 10, "🎒 Voir mon inventaire", 0xFFAD1457,
                    () -> goScreen(SCR_INVENTORY, "Inventaire deck", "Tes nouveaux pets en cartes…", "🎒"));
            ey += 13;
            JSONArray last = shop == null ? null : shop.optJSONArray("last_results");
            if (last != null && last.length() > 0) {
                text(c, "🎉 Dernière ouverture :", 15, ey + 5, 4.2f, 0xFFFFD166, true);
                ey += 8;
                for (int i = 0; i < Math.min(10, last.length()); i++) {
                    JSONObject r = last.optJSONObject(i);
                    if (r == null) continue;
                    float x = 15 + (i % 5) * 17;
                    float yy = ey + (i / 5) * 22;
                    JSONObject sp = speciesOf(r.optString("species"));
                    card(c, x, yy, 16, 20, rarityColor(r.optInt("rarity")));
                    card(c, x + 0.6f, yy + 0.6f, 14.8f, 18.8f, 0xFF160A2E);
                    drawDragonEx(c, x + 8, yy + 7.5f, 4.8f, sp, 0, false, dragonById(r.optInt("dragon_id")));
                    textCenter(c, trunc(r.optString("species_name"), 14), x + 8, yy + 14, 2.8f, Color.WHITE, true);
                    textCenter(c, (r.optBoolean("secret") ? "SECRET " : r.optString("rarity_name"))
                                    + (r.optBoolean("shiny") ? " ✨" : "") + (r.optInt("size_tier") > 0 ? " 🦣" : ""),
                            x + 8, yy + 17.5f, 2.6f, 0xFFFFE58A, true);
                }
                ey += last.length() > 5 ? 46 : 24;
            }
            JSONArray history = shop == null ? null : shop.optJSONArray("history");
            if (history != null && history.length() > 0) {
                text(c, "Historique récent : " + history.length() + " ouverture(s) gardée(s) • événement limité encore "
                        + fmtTime(shop.optLong("event_ends_in")), 15, ey + 5, 3.5f, 0xFFD8B4FE, false);
                ey += 9;
            }
            return ey + 4;
        }

        private float drawMore(Canvas c, float y) {
            button(c, 3, y, 30, 10, "🌍 Monde vivant", 0xFFAD1457, () -> goScreen(SCR_WORLD, "Monde vivant", "Villes, zones et personnages simulés…", "🌍"));
            button(c, 35, y, 30, 10, "🧭 Route 25 îles", 0xFF0891B2, () -> { screen = SCR_ROUTE; scroll = scrollFor(screen); invalidate(); });
            button(c, 67, y, 30, 10, "👑 Titres", 0xFF6A1B9A, () -> goScreen(SCR_TITLES, "Guide des titres", "Titres attrayants et effets réels…", "👑"));
            y += 13;
            button(c, 3, y, 45, 10, "🥚 Élevage / Nurserie", 0xFFAD1457,
                    () -> { screen = SCR_BREED; scroll = scrollFor(screen); invalidate(); });
            button(c, 52, y, 45, 10, "🧭 Explorer les îles", 0xFFEF6C00,
                    () -> goScreen(SCR_EXPLORE, "Exploration", "Routes, herbes, grottes et rencontres…", "🧭"));
            y += 13;
            // Événement en cours
            JSONObject event = state.optJSONObject("event");
            if (event != null && event.has("name")) {
                anchor46("Événement", y); text(c, "🎉 Événement", 3, y + 5, 5.2f, Color.WHITE, true);
                y += 8;
                card(c, 3, y, 94, 24, 0xFF4A2C5A);
                text(c, trunc(event.optString("name"), 34)
                                + (event.optInt("element", -1) >= 0
                                        ? " • " + elementName(event.optInt("element")) : ""),
                        6, y + 6.5f, 4.5f, Color.WHITE, true);
                text(c, trunc(event.optString("desc"), 54), 6, y + 12, 3.6f, 0xFFE1BEE7, false);
                bar(c, 6, y + 14, 58, 3.5f,
                        event.optInt("goal") == 0 ? 0
                                : event.optInt("progress") / (float) event.optInt("goal"), 0xFFFFCA28);
                text(c, event.optInt("progress") + "/" + event.optInt("goal")
                                + " • +" + event.optLong("reward_gold") + "🪙 +"
                                + event.optLong("reward_gems") + "💎 +"
                                + event.optLong("reward_fragments") + "🧩 • "
                                + fmtTime(event.optLong("ends_in")),
                        6, y + 21.5f, 3.5f, 0xFFFFE58A, false);
                boolean claimable = !event.optBoolean("claimed")
                        && event.optInt("progress") >= event.optInt("goal");
                button(c, 70, y + 13, 24, 9,
                        event.optBoolean("claimed") ? "✅ Récupéré" : "🎁 Récupérer",
                        claimable ? 0xFF7C3AED : 0xFF312E81,
                        () -> command("event_claim", null, true));
                y += 27;
            }
            // Donjons
            JSONArray dungeons = arr("dungeons");
            if (dungeons.length() > 0) {
                anchor46("Donjons (dragons e", y); text(c, "🕳️ Donjons (dragons exclusifs)", 3, y + 5, 5.2f, Color.WHITE, true);
                y += 9;
                for (int i = 0; i < dungeons.length(); i++) {
                    JSONObject d = dungeons.optJSONObject(i);
                    if (d == null) continue;
                    card(c, 3, y, 94, 17, 0xFF263238);
                    text(c, trunc(d.optString("name"), 30) + " • " + elementName(d.optInt("element")),
                            6, y + 6.5f, 4.3f, Color.WHITE, true);
                    JSONObject excl = speciesOf(d.optString("exclusive_species"));
                    text(c, "Étage " + d.optInt("floor") + " • Record " + d.optInt("best")
                                    + (excl.has("name") ? " • ⭐ " + excl.optString("name") : "")
                                    + " • " + trunc(d.optString("desc"), 26),
                            6, y + 12.5f, 3.5f, 0xFF94A3B8, false);
                    final int dungeonId = d.optInt("id");
                    button(c, 74, y + 4, 20, 9, "⚔️ Entrer", 0xFFEF6C00, () -> {
                        command("dungeon_start", extra("dungeon_id", dungeonId), true);
                        screen = SCR_BATTLE; scroll = scrollFor(screen); invalidate();
                    });
                    y += 19;
                }
                y += 2;
            }
            // Tournoi + guilde
            JSONObject tournament = state.optJSONObject("tournament");
            JSONObject guild = state.optJSONObject("guild");
            anchor46("Tournoi et guilde", y); text(c, "🏟️ Tournoi et guilde", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            card(c, 3, y, 46, 24, 0xFF3B0764);
            text(c, "🏟️ Tournoi", 6, y + 6.5f, 4.4f, Color.WHITE, true);
            if (tournament != null) {
                JSONObject reward = speciesOf(tournament.optString("reward_species"));
                text(c, "Victoires " + tournament.optInt("wins") + " • Manche "
                                + tournament.optInt("round") + (tournament.optBoolean("active") ? " • en cours" : ""),
                        6, y + 12.5f, 3.5f, 0xFFFFCCBC, false);
                text(c, reward.has("name") ? "Récompense : " + trunc(reward.optString("name"), 20) : "",
                        6, y + 17.5f, 3.5f, 0xFFFFE58A, false);
            }
            card(c, 51, y, 46, 24, 0xFF283593);
            text(c, "🛡️ " + trunc(guild == null ? "Guilde" : guild.optString("name", "Guilde"), 20),
                    54, y + 6.5f, 4.4f, Color.WHITE, true);
            if (guild != null) {
                text(c, "Niv. " + guild.optInt("level") + " • XP " + guild.optLong("xp")
                                + " • Dons " + guild.optLong("donations"),
                        54, y + 12.5f, 3.5f, 0xFFC5CAE9, false);
                bar(c, 54, y + 14.5f, 40, 3,
                        guild.optLong("boss_max") == 0 ? 0
                                : guild.optLong("boss_hp") / (float) guild.optLong("boss_max"), 0xFFEF5350);
                text(c, "Boss : " + guild.optLong("boss_hp") + "/" + guild.optLong("boss_max"),
                        54, y + 21.5f, 3.5f, 0xFFFFCDD2, false);
            }
            y += 27;
            button(c, 3, y, 30, 10, "🏟️ Lancer le tournoi", 0xFFAD1457, () -> {
                command("tournament_start", null, true);
                screen = SCR_BATTLE; scroll = scrollFor(screen); invalidate();
            });
            button(c, 35, y, 30, 10, "🎁 Donner à la guilde", 0xFF3949AB,
                    () -> command("guild_donate", null, true));
            button(c, 67, y, 30, 10, "👹 Boss de guilde", 0xFF6A1B9A, () -> {
                command("guild_boss", null, true);
                screen = SCR_BATTLE; scroll = scrollFor(screen); invalidate();
            });
            y += 14;
            // Classement des bots
            JSONArray bots = arr("bots");
            if (bots.length() > 0) {
                anchor46("Classement du roya", y); text(c, "🏆 Classement du royaume", 3, y + 5, 5.2f, Color.WHITE, true);
                y += 9;
                List<JSONObject> ranking = new ArrayList<>();
                for (int i = 0; i < bots.length(); i++) {
                    JSONObject b = bots.optJSONObject(i);
                    if (b != null) ranking.add(b);
                }
                Collections.sort(ranking, (a, b) -> Long.compare(b.optLong("points"), a.optLong("points")));
                for (int i = 0; i < Math.min(10, ranking.size()); i++) {
                    JSONObject b = ranking.get(i);
                    card(c, 3, y, 94, 9.5f, i == 0 ? 0xFF6D4C00 : 0xFF1E1B4B);
                    text(c, (i + 1) + ". " + trunc(b.optString("name"), 24), 6, y + 6.5f, 4, Color.WHITE, true);
                    text(c, b.optLong("points") + " pts • " + trunc(b.optString("league"), 16)
                                    + " • " + trunc(b.optString("guild"), 18),
                            48, y + 6.5f, 3.7f, 0xFFD8B4FE, false);
                    y += 11;
                }
                y += 3;
            }
            // Conversion + orbes/packs/fragments
            JSONObject conversion = state.optJSONObject("conversion");
            anchor46("Conversion et trés", y); text(c, "💱 Conversion et trésors", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            if (conversion != null) {
                text(c, "Aujourd'hui : " + conversion.optInt("count") + " conversion(s)"
                                + " • taux " + conversion.optLong("rate") + "🪙 = 1💎",
                        3, y + 4, 3.8f, 0xFF67E8F9, false);
                y += 7;
            }
            long[] goldAmounts = {1000, 10000, 100000};
            for (int i = 0; i < goldAmounts.length; i++) {
                final long amount = goldAmounts[i];
                button(c, 3 + i * 32, y, 30, 10, amount + "🪙 → 💎", 0xFF3949AB,
                        () -> command("convert_gold", extra("amount", amount), true));
            }
            y += 13;
            long[] gemAmounts = {1, 10, 50};
            for (int i = 0; i < gemAmounts.length; i++) {
                final long amount = gemAmounts[i];
                button(c, 3 + i * 32, y, 30, 10, amount + "💎 → 🪙", 0xFF0891B2,
                        () -> command("convert_gems", extra("amount", amount), true));
            }
            y += 13;
            button(c, 3, y, 30, 10, "🔮 Acheter des orbes", 0xFF8E24AA,
                    () -> command("buy_orbs", null, true));
            text(c, "🔮 " + state.optLong("orbs") + " orbes • 🧩 " + fragUniversal() + " fragments universels (races secrètes)",
                    36, y + 6.5f, 3.9f, Color.WHITE, true);
            y += 13;
            String[] packs = {"petit", "moyen", "grand"};
            String[] packLabels = {"🎁 Pack petit", "🎁 Pack moyen", "🎁 Pack grand"};
            for (int i = 0; i < packs.length; i++) {
                final String pack = packs[i];
                button(c, 3 + i * 32, y, 30, 10, packLabels[i], 0xFFEF6C00,
                        () -> command("buy_pack", extra("pack", pack), true));
            }
            y += 13;
            JSONObject fragments = state.optJSONObject("fragments");
            JSONArray fragElements = fragments == null ? null : fragments.optJSONArray("elements");
            if (fragElements != null) {
                StringBuilder sb = new StringBuilder("🧩 Fragments par élément (races secrètes/peu connues) : ");
                for (int i = 0; i < Math.min(10, fragElements.length()); i++) {
                    if (i > 0) sb.append(" • ");
                    sb.append(elementName(i)).append(" ").append(fragElements.optLong(i));
                }
                text(c, trunc(sb.toString(), 58), 3, y + 4, 3.4f, 0xFF67E8F9, false);
                y += 7;
                if (sb.length() > 58) {
                    text(c, trunc(sb.substring(58), 58), 3, y + 4, 3.4f, 0xFF67E8F9, false);
                    y += 7;
                }
            }
            JSONObject stats2 = state.optJSONObject("stats");
            if (stats2 != null) {
                textCenter(c, "Captures " + stats2.optInt("captures")
                                + " • Donjons gagnés " + stats2.optInt("dungeons_won")
                                + " • Tournois " + stats2.optInt("tournament_wins")
                                + " • Dons guilde " + stats2.optInt("guild_donations")
                                + " • ✨ " + stats2.optInt("shiny_owned"),
                        50, y + 4, 3.5f, 0xFFFFE58A, false);
                y += 9;
            }
            questsAnchorY = y; // 36 ancre du chip Quêtes
            anchor46("Quêtes du jour", y); text(c, "🎯 Quêtes du jour", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            JSONArray quests = arr("quests");
            for (int i = 0; i < quests.length(); i++) {
                JSONObject q = quests.optJSONObject(i);
                if (q == null) continue;
                card(c, 3, y, 94, 14, 0xFF1E1B4B);
                text(c, q.optString("name"), 6, y + 6, 4, Color.WHITE, true);
                text(c, q.optInt("progress") + "/" + q.optInt("goal")
                                + "  •  +" + q.optInt("gold") + "🪙"
                                + (q.optInt("gems") > 0 ? " +" + q.optInt("gems") + "💎" : ""),
                        6, y + 11.5f, 3.5f, 0xFFD8B4FE, false);
                boolean done = q.optInt("progress") >= q.optInt("goal") && !q.optBoolean("claimed");
                final String id = q.optString("id");
                button(c, 72, y + 3, 23, 8,
                        q.optBoolean("claimed") ? "✅ Fait" : done ? "🎁 Récupérer" : "En cours",
                        done ? 0xFF7C3AED : 0xFF312E81,
                        () -> command("quest_claim", extra("id", id), true));
                y += 16;
            }
            y += 2;
            text(c, "🎡 Roue, coffre et boutique (sans argent réel)", 3, y + 5, 5, Color.WHITE, true);
            y += 9;
            long wheelIn = state.optLong("wheel_ready_in");
            long chestIn = state.optLong("chest_ready_in");
            button(c, 3, y, 45, 11, wheelIn <= 0 ? "🎡 Tourner la roue !" : "🎡 Roue " + fmtTime(wheelIn),
                    wheelIn <= 0 ? 0xFF8E24AA : 0xFF312E81, () -> command("wheel_spin", null, true));
            button(c, 52, y, 45, 11, chestIn <= 0 ? "🎁 Ouvrir le coffre !" : "🎁 Coffre " + fmtTime(chestIn),
                    chestIn <= 0 ? 0xFFEF6C00 : 0xFF312E81, () -> command("chest_open", null, true));
            y += 14;
            button(c, 3, y, 45, 11, "🥚 Œuf " + elementName(shopElement) + " (toucher : changer)",
                    elementColor(shopElement) == 0xFFFFEE58 ? 0xFFEF6C00 : elementColor(shopElement),
                    () -> { shopElement = (shopElement + 1) % 10; invalidate(); });
            button(c, 52, y, 45, 11, "Acheter cet œuf", 0xFF7C3AED,
                    () -> command("buy_egg", extra("element", shopElement), true));
            y += 14;
            button(c, 3, y, 45, 11, "🍖 +250 nourriture", 0xFFEF6C00,
                    () -> command("buy_food", null, true));
            button(c, 52, y, 45, 11, "💎 1000🪙 → 1 gemme", 0xFF3949AB,
                    () -> command("exchange_gems", null, true));
            y += 16;
            anchor46("Expéditions", y); text(c, "🧭 Expéditions", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            JSONArray expeditions = arr("expeditions");
            for (int i = 0; i < expeditions.length(); i++) {
                JSONObject e = expeditions.optJSONObject(i);
                if (e == null) continue;
                JSONObject d = dragonById(e.optInt("dragon_id"));
                card(c, 3, y, 94, 14, 0xFF283593);
                text(c, (d == null ? "Dragon" : d.optString("name")) + " — expédition "
                                + new String[]{"courte", "moyenne", "longue"}[Math.min(2, e.optInt("kind"))],
                        6, y + 6, 4.1f, Color.WHITE, true);
                long readyIn = e.optLong("ready_in");
                text(c, readyIn <= 0 ? "De retour !" : "Retour dans " + fmtTime(readyIn),
                        6, y + 11.5f, 3.6f, 0xFFC5CAE9, false);
                final int dragonId = e.optInt("dragon_id");
                button(c, 70, y + 3, 25, 8, readyIn <= 0 ? "🎁 Butin" : "⏳ Attendre",
                        readyIn <= 0 ? 0xFF7C3AED : 0xFF312E81,
                        () -> command("expedition_claim", extra("dragon_id", dragonId), true));
                y += 16;
            }
            JSONObject selected = dragonById(selectedDragon);
            textCenter(c, selected == null
                            ? "Choisis un dragon dans l'onglet Dragons, puis reviens ici."
                            : "Envoyer " + selected.optString("name") + " en expédition :",
                    50, y + 5, 4, 0xFFD8B4FE, false);
            y += 8;
            if (selected != null) {
                String[] kinds = {"Courte 5 min", "Moyenne 30 min", "Longue 2 h"};
                for (int k = 0; k < 3; k++) {
                    final int kind = k;
                    button(c, 3 + k * 32, y, 30, 10, kinds[k], 0xFF3949AB,
                            () -> command("expedition_start",
                                    extra("dragon_id", selectedDragon, "kind", kind), true));
                }
                y += 13;
            }
            y += 2;
            anchor46("Profils (3 royaume", y); text(c, "👤 Profils (3 royaumes séparés)", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            for (int slot = 1; slot <= 3; slot++) {
                final int s = slot;
                button(c, 3 + (slot - 1) * 32, y, 30, 10,
                        (profileSlot == slot ? "✅ " : "") + "Profil " + slot,
                        profileSlot == slot ? 0xFF7C3AED : 0xFF312E81, () -> {
                            if (profileSlot != s) {
                                persist();
                                profileSlot = s;
                                prefs.edit().putInt("profile_slot", s).apply();
                                selectedDragon = -1;
                                loadProfile();
                                toastMsg = "Profil " + s + " chargé";
                                toastUntil = System.currentTimeMillis() + 3000;
                                invalidate();
                            }
                        });
            }
            y += 13;
            button(c, 3, y, 45, 10, "✏️ Nom du royaume", 0xFF0891B2,
                    () -> textDialog("Nom du royaume", state.optString("profile"),
                            v -> command("set_profile", extra("profile", v), true)));
            button(c, 52, y, 45, 10, "📤 Partager la sauvegarde", 0xFF0891B2, () -> {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, state.optString("save", "{}"));
                startActivity(Intent.createChooser(share, "Sauvegarde Leaf of Legend"));
            });
            y += 13;
            button(c, 3, y, 45, 10, "💾 Exporter JSON", 0xFF3949AB, MainActivity.this::exportSaveFile);
            button(c, 52, y, 45, 10, "📥 Importer JSON", 0xFF3949AB, MainActivity.this::importSaveFile);
            y += 15;
            anchor46("Réglages", y); text(c, "⚙️ Réglages", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            button(c, 3, y, 30, 10, soundOn() ? "🔊 Sons oui" : "🔇 Sons non", 0xFF312E81,
                    () -> { prefs.edit().putBoolean("sound", !soundOn()).apply(); invalidate(); });
            button(c, 35, y, 30, 10, vibrationOn() ? "📳 Vibration oui" : "📴 Vibration non", 0xFF312E81,
                    () -> { prefs.edit().putBoolean("vibration", !vibrationOn()).apply(); invalidate(); });
            button(c, 67, y, 30, 10, calmMode() ? "🌙 Mode calme oui" : "✨ Animations oui", 0xFF312E81,
                    () -> { prefs.edit().putBoolean("calm", !calmMode()).apply(); invalidate(); });
            y += 13;
            // 49 pets du royaume : IA toutes les vues (défaut) / 3D procédural 48.
            button(c, 3, y, 94, 10, petModeIA49()
                            ? "🐉 Pets du royaume : IA toutes les vues (8 facettes) — toucher pour 3D procédural"
                            : "🐉 Pets du royaume : 3D procédural 48 — toucher pour IA toutes les vues",
                    0xFF6D28D9, () -> {
                        boolean next = !petModeIA49();
                        prefs.edit().putBoolean("pet_mode49_ia", next).apply();
                        command("v49_pet_mode", extra("mode", next ? "ia" : "procedural"), true);
                        if (world3DView instanceof World3DView)
                            ((World3DView) world3DView).setPetMode49(next);
                        invalidate();
                    });
            y += 13;
            // 50 bâtiments/décor IA facettes ou 3D procédural 47.
            button(c, 3, y, 94, 10, buildingModeIA50()
                            ? "🏰 Bâtiments : IA toutes les facettes (4 vues) — toucher pour 3D procédural 47"
                            : "🏰 Bâtiments : 3D procédural 47 — toucher pour IA toutes les facettes",
                    0xFF6D28D9, () -> setSetting50("building_mode",
                            buildingModeIA50() ? "procedural" : "ia"));
            y += 13;
            button(c, 3, y, 94, 10, "🎨 Atelier de création — variante, bannière, thème, défi, réglages",
                    0xFFAD1457, () -> openRoute37("atelier50"));
            y += 13;
            button(c, 3, y, 45, 10, "🔤 Texte : " + Math.round(textScale() * 100) + " %", 0xFF312E81,
                    () -> {
                        float next = textScale() >= 1.3f ? 0.9f : textScale() + 0.2f;
                        prefs.edit().putFloat("text_scale", next).apply();
                        invalidate();
                    });
            JSONObject worldSettings = state.optJSONObject("world");
            button(c, 52, y, 45, 10, worldSettings != null && worldSettings.optBoolean("notifications", true)
                            ? "🔔 Rappels événements oui" : "🔕 Rappels événements non", 0xFF312E81,
                    () -> command("set_notifications", null, true));
            y += 13;
            String[] loadLabels = {"⏩ Chargements rapides", "🐉 Chargements normaux", "🌙 Chargements réduits"};
            button(c, 3, y, 45, 10, loadLabels[loadingMode()], 0xFF0891B2,
                    () -> { prefs.edit().putInt("loading_mode", (loadingMode() + 1) % 3).apply(); invalidate(); });
            y += 13;
            button(c, 3, y, 45, 10, "🎨 Qualité graphique", 0xFF0891B2, () -> command("set_quality", null, true));
            y += 13;
            String[] glLabels = {"🌙 OpenGL Calme", "⚖️ OpenGL Équilibré", "✨ OpenGL Élevé", "🤖 OpenGL Auto (FPS)"};
            button(c, 3, y, 45, 10, glEnabled() ? glLabels[Math.min(3, glQuality())] : "🖼️ OpenGL coupé (Canvas)", 0xFF3949AB,
                    () -> { int next = (glQuality() + 1) % 4;
                            prefs.edit().putInt("gl_quality", next).putBoolean("gl_enabled", true)
                                    .putBoolean("calm", next == 0).apply(); invalidate(); });
            button(c, 52, y, 45, 10, glEnabled() ? "Couper OpenGL (repli Canvas)" : "Activer OpenGL", 0xFF312E81,
                    () -> { prefs.edit().putBoolean("gl_enabled", !glEnabled()).apply(); invalidate(); });
            y += 13;
            button(c, 3, y, 94, 10, "🗑️ Recommencer le royaume", 0xFFB71C1C,
                    () -> confirmDialog("Tout recommencer ?",
                            "Le royaume du profil " + profileSlot + " sera effacé. Les autres profils et LeafStudio2D ne sont pas touchés.",
                            () -> command("reset", extra("confirm", true), true)));
            y += 15;
            text(c, "📜 Journal du royaume", 3, y + 5, 5, Color.WHITE, true);
            y += 9;
            String journal = state.optString("journal", "");
            String[] lines = journal.split("\n");
            int from = Math.max(0, lines.length - 8);
            for (int i = from; i < lines.length; i++) {
                if (!lines[i].trim().isEmpty()) {
                    text(c, lines[i], 4, y + 4, 3.3f, 0xFF67E8F9, false);
                    y += 5;
                }
            }
            y += 4;
            textCenter(c, "Leaf of Legend 50.0.0 — facettes IA partout, Atelier de création, gacha japonais strict, pets individuels détourés, Lobby, Citadelle dragon manipulable, Œufs (Index), Combat, aucun achat réel, aucune pub.",
                    50, y + 4, 3.4f, 0xFF81C784, false);
            return y + 9;
        }

        private boolean joystickTouch(MotionEvent event) {
            // Le joystick est prioritaire sur le défilement dans Explorer.
            if ((screen != SCR_EXPLORE && screen != SCR_WORLD3D) || state == null) return false;
            JSONObject encounter = state.optJSONObject("encounter");
            if (screen == SCR_EXPLORE && encounter != null && !encounter.isNull("species")) return false;
            float hUnits = getHeight() / u();
            float jx = screen == SCR_WORLD3D ? -ox() / u() + 13 : 18;
            float jy = screen == SCR_WORLD3D ? hUnits - 24 : hUnits - 30;
            float tx = (event.getX() - ox()) / u(), ty = event.getY() / u();
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                double dist = Math.hypot(tx - jx, ty - jy);
                if (dist > 15) return false;
                joyActive = true;
                dragged = true; // empêche le clic et le scroll
                updateJoystick(tx - jx, ty - jy);
                invalidate();
                return true;
            }
            if (!joyActive) return false;
            if (action == MotionEvent.ACTION_MOVE) {
                updateJoystick(tx - jx, ty - jy);
                invalidate();
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                joyActive = false;
                joyDx = 0; joyDy = 0;
                if (world3DView != null) world3DView.setJoystick(0,0);
                if (screen == SCR_WORLD3D) {
                    command("explore_move", extra("x", avatarLocalX, "y", avatarLocalY), false);
                } else {
                    // Position finale envoyée à l'arrêt du joystick.
                    command("explore_move", extra("x", avatarLocalX, "y", avatarLocalY), false);
                }
                invalidate();
                return true;
            }
            return true;
        }
        private void updateJoystick(float dx, float dy) {
            double len = Math.hypot(dx, dy);
            double max = 9.0;
            if (len > max) { dx *= max / len; dy *= max / len; len = max; }
            joyDx = (float) (dx / max);
            joyDy = (float) (dy / max);
            if (screen == SCR_WORLD3D && world3DView != null) world3DView.setJoystick(joyDx, joyDy);
            if (Math.abs(joyDx) > 0.15f) faceDir = joyDx > 0 ? 1 : -1;
        }

        private boolean isHubScreen36() {
            return screen == SCR_PLAY32 || screen == SCR_LEGEND33 || screen == SCR_ATELIER34
                    || screen == SCR_TITANS35 || screen == SCR_WAR36 || screen == SCR_HYBRID42 || screen == SCR_DIM43 || screen == SCR_ARENA27 || screen == SCR_CLAN27
                    || screen == SCR_SHEET27 || screen == SCR_RAID_BATTLE25 || screen == SCR_WORLD3D;
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            // 36 overlays modaux : cinématique (tap = passer), tutoriel (son bouton
            // seul), transition (voile bref). Rien ne traverse vers l'écran dessous.
            boolean cineOn = !cineKind.isEmpty()
                    && System.currentTimeMillis() - cineStart <= cineDuration;
            boolean tutoOn = state != null && !state.optBoolean("tutorial_done", false)
                    && (screen == SCR_MENU || !isHubScreen36());
            if (cineOn || tutoOn || System.currentTimeMillis() < transitionUntil) {
                if (event.getActionMasked() == MotionEvent.ACTION_UP
                        && System.currentTimeMillis() >= transitionUntil) {
                    float tx = event.getX(), ty = event.getY();
                    boolean hit = false;
                    for (int i = buttons.size() - 1; i >= 0; i--) {
                        Btn b = buttons.get(i);
                        if (b.rect.contains(tx, ty)) { b.action.run(); hit = true; break; }
                    }
                    if (!hit && cineOn) { // tap-to-skip plein écran
                        double pr = cineDuration <= 0 ? 1
                                : (System.currentTimeMillis() - cineStart) / (double) cineDuration;
                        if (pr > 0.80) cineKind = "";
                        else cineStart = System.currentTimeMillis() - (long) (cineDuration * 0.81f);
                    }
                    invalidate();
                }
                return true;
            }
            if (joystickTouch(event)) return true;
            float x = event.getX(), y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = lastX = x; downY = lastY = y;
                    dragged = false;
                    float yUnits = y / u();
                    islandPan = screen == SCR_KINGDOM
                            && yUnits >= islandSceneTop - scroll && yUnits <= islandSceneBottom - scroll;
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                    if ((screen == SCR_KINGDOM || screen == SCR_WORLD3D || screen == SCR_RAID_BATTLE25 || screen == SCR_MENU) && event.getPointerCount() >= 2) {
                        pinchDist = (float) Math.hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1));
                        pinchMidX = (event.getX(0)+event.getX(1))/2f; pinchMidY = (event.getY(0)+event.getY(1))/2f;
                        dragged = true;
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (screen == SCR_MENU && event.getPointerCount() >= 2 && pinchDist > 0) {
                        float nd40 = (float) Math.hypot(event.getX(0)-event.getX(1), event.getY(0)-event.getY(1));
                        menuPet40Zoom = Math.max(0.75f, Math.min(1.65f, menuPet40Zoom * nd40 / pinchDist));
                        pinchDist = nd40; dragged = true; invalidate(); return true;
                    }
                    if ((screen == SCR_KINGDOM || screen == SCR_WORLD3D || screen == SCR_RAID_BATTLE25) && event.getPointerCount() >= 2 && pinchDist > 0) {
                        float nd = (float) Math.hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1));
                        float mx=(event.getX(0)+event.getX(1))/2f, my=(event.getY(0)+event.getY(1))/2f;
                        if (screen == SCR_WORLD3D && world3DView != null) {
                            world3DView.zoom(nd / pinchDist);
                            world3DView.pan(mx-pinchMidX, my-pinchMidY);
                        }
                        if (screen == SCR_RAID_BATTLE25) {
                            raidZoomPan(nd / pinchDist, mx-pinchMidX, my-pinchMidY);
                        }
                        camZoom = Math.max(0.62f, Math.min(2.4f, camZoom * nd / pinchDist));
                        pinchDist = nd; pinchMidX=mx; pinchMidY=my; dragged = true; invalidate(); return true;
                    }
                    float dy = (lastY - y) / u();
                    if (Math.abs(y - downY) > 14 || Math.abs(x - downX) > 14) dragged = true;
                    if (dragged && screen == SCR_MENU && menuPet40W > 0
                            && downX/u() >= menuPet40X && downX/u() <= menuPet40X+menuPet40W
                            && downY/u() >= menuPet40Y && downY/u() <= menuPet40Y+menuPet40H) {
                        menuPet40Yaw = Math.max(-1f, Math.min(1f, menuPet40Yaw + (x-lastX)/u()*0.08f));
                        menuPet40Zoom = Math.max(0.75f, Math.min(1.65f, menuPet40Zoom - (y-lastY)/u()*0.01f));
                        lastX=x; lastY=y; invalidate(); return true;
                    }
                    // 43 : glisser horizontal sur le chemin 2D = le pet marche.
                    if (dragged && screen == SCR_MENU && downY / u() >= menuRowsTop29
                            && downY / u() <= menuRowsBottom29) {
                        menu43Target = Math.max(0f, Math.min(1000f,
                                menu43Target + (x - lastX) / u() * 14f));
                        lastX = x; lastY = y; invalidate(); return true;
                    }
                    if (dragged && screen == SCR_RAID_BATTLE25) {
                        raidOrbit(x-lastX, y-lastY);
                        invalidate();
                    } else if (dragged && screen == SCR_WORLD3D) {
                        // 24.0 vraie 3D : 1 doigt orbite, pince zoom, 2 doigts pan.
                        if (world3DView != null) {
                            String cs = setting50("cam_speed", "1");
                            float f50 = "0".equals(cs) ? 0.55f : "2".equals(cs) ? 1.7f : 1f;
                            world3DView.orbit((x-lastX) * f50, (y-lastY) * f50);
                        }
                        camX = Math.max(-24f, Math.min(24f, camX + (x - lastX) / u() * 0.55f));
                        camY = Math.max(-14f, Math.min(14f, camY + (y - lastY) / u() * 0.45f));
                        invalidate();
                    } else if (dragged && islandPan) {
                        camX = Math.max(-55f, Math.min(55f, camX + (x - lastX) / u()));
                        camY = Math.max(-45f, Math.min(45f, camY + (y - lastY) / u()));
                        invalidate();
                    } else if (dragged) {
                        scroll += dy;
                        float maxS = Math.max(0f, contentHeight - (viewH() - 19f) + 4f);
                        scroll = Math.max(0f, Math.min(maxS, scroll)); // 36 clamp stable
                        invalidate();
                    }
                    lastX = x; lastY = y;
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!dragged) {
                        if (screen == SCR_LEGEND33 && y < getHeight() - 9*u()) {
                            legend33.touch(x, y, getWidth(), getHeight() - 9f * u(), // 36 pleine zone
                                    System.currentTimeMillis());
                            invalidate(); return true;
                        }
                        if (screen == SCR_WAR36 && y < getHeight() - 9*u()) {
                            war36.touch(x, y, getWidth(), getHeight() - 9f * u(),
                                    System.currentTimeMillis());
                            invalidate(); return true;
                        }
                        if (screen == SCR_HYBRID42 && y < getHeight() - 9*u()) {
                            hybrid42.touch(x, y, getWidth(), getHeight() - 9f * u(),
                                    System.currentTimeMillis());
                            invalidate(); return true;
                        }
                        if (screen == SCR_DIM43 && y < getHeight() - 9*u()) {
                            dimensions43.touch(x, y);
                            invalidate(); return true;
                        }
                        if (screen == SCR_TITANS35 && y < getHeight() - 9*u()) {
                            titans35.touch(x, y, getWidth(), getHeight() - 9f * u(), // 36 pleine zone
                                    System.currentTimeMillis());
                            invalidate(); return true;
                        }
                        if (screen == SCR_ATELIER34 && y < getHeight() - 9*u()) {
                            anime34.touch(x, y, getWidth(), getHeight() - 9f * u(), // 36 pleine zone
                                    System.currentTimeMillis());
                            invalidate(); return true;
                        }
                        if (screen == SCR_PLAY32 && y < getHeight() - 9*u()) {
                            play32.touch(x, y, getWidth(), getHeight() - 9f * u(), // 36 pleine zone
                                    System.currentTimeMillis());
                            invalidate(); return true;
                        }
                        if ((screen == SCR_ARENA27 || screen == SCR_CLAN27 || screen == SCR_SHEET27)
                                && y < getHeight() - 9*u() && arena27.touch(x, y, getWidth(), getHeight() - 9f * u(), System.currentTimeMillis())) { // 36 zone utile
                            String act = arena27.consumeAction();
                            if ("claim".equals(act)) {
                                // 32.0 : le résultat arène alimente trophées/couronnes/coffres/ligues.
                                command("arena32_result", extra(
                                        "battle_id", arena27.resultBattleId(),
                                        "player_crowns", arena27.resultPlayerCrowns(),
                                        "enemy_crowns", arena27.resultEnemyCrowns(),
                                        "outcome", arena27.resultOutcome(),
                                        "clan", arena27.resultClan() ? 1 : 0), true);
                            }
                            else if ("replay".equals(act)) { if (screen != SCR_CLAN27) arena27.reset(System.currentTimeMillis()); }
                            else if ("scout".equals(act)) { /* modale scout Arena27, rester sur la carte de clan */ }
                            else if ("attack".equals(act)) { screen=SCR_ARENA27; scroll=0; }
                            else if ("upgrade".equals(act)) { command("building16_upgrade",extra("id",buildingUpgradeId(sheet27Item)),true); }
                            else if ("hammer".equals(act)) { command("building16_upgrade",extra("id",buildingUpgradeId(sheet27Item)),true); toastMsg="🔨 Marteau Leaf : amélioration lancée"; toastUntil=System.currentTimeMillis()+3200; }
                            else if ("close".equals(act)) { screen=SCR_WORLD3D; scroll=scrollFor(screen); }
                            invalidate(); return true;
                        }
                        // Buttons are stored in screen coordinates (see button()).
                        boolean hit = false;
                        for (int i = buttons.size() - 1; i >= 0; i--) {
                            Btn b = buttons.get(i);
                            if (b.rect.contains(x, y)) {
                                b.action.run();
                                invalidate();
                                hit = true;
                                break;
                            }
                        }
                        if (!hit && screen == SCR_RAID_BATTLE25 && raidBattle != null) {
                            float[] ground = raidGroundPoint(x, y);
                            if (ground == null) {
                                float tx = (x - ox()) / u(), ty = y / u();
                                float gx = ((tx - 50f) / 1.55f + (ty - 38f) / 0.78f) / 2f;
                                float gz = ((ty - 38f) / 0.78f - (tx - 50f) / 1.55f) / 2f;
                                ground = new float[]{gx, gz};
                            }
                            raidBattle.deploySelected(ground[0], ground[1]);
                            invalidate();
                        }
                        if (!hit && screen == SCR_WORLD3D && state != null) {
                            World3DGeometry.Entity picked = world3DView == null ? null : world3DView.pick(x,y);
                            float[] ground = world3DView == null ? null : world3DView.groundPoint(x,y);
                            if (world3dMoveMode && ground != null && (selectedWorldUid >= 0 || selectedPlacementUid > 0)) {
                                if (selectedWorldUid >= 90000) {
                                    prefs.edit().putString("basepos24_"+(selectedWorldUid-90000), ground[0]+","+ground[1]).apply();
                                    toastMsg="Bâtiment déplacé en 3D"; toastUntil=System.currentTimeMillis()+2600;
                                } else {
                                    float fx=Math.max(0f,Math.min(1000f,(ground[0]/48f+0.5f)*1000f));
                                    float fy=Math.max(0f,Math.min(1000f,(ground[1]/40f+0.5f)*1000f));
                                    command("move_structure",extra("island_id",state.optInt("current_island"),
                                            "uid",selectedPlacementUid,"fx",fx,"fy",fy),true);
                                }
                                world3dMoveMode=false; syncWorld3D(true);
                            } else if (picked != null && !"pet16".equals(picked.kind) && !"boss16".equals(picked.kind)) {
                                selectedWorldUid=picked.uid; selectedWorldItem=picked.item;
                                selectedWorldKind=picked.kind; selectedWorldLabel=picked.label;
                                selectedPlacementUid = picked.uid;
                                syncWorld3D(true);
                            } else if (picked != null) {
                                toastMsg="🐉 "+picked.label+" — touche son habitat pour gérer tes pets";
                                toastUntil=System.currentTimeMillis()+3200;
                            } else if (ground != null) {
                                selectedWorldUid=-1; selectedPlacementUid=-1;
                                if (world3DView != null) world3DView.setDestination(ground[0],ground[1]);
                                avatarTargetX=Math.max(3f,Math.min(97f,(ground[0]/48f+0.5f)*100f));
                                avatarTargetY=Math.max(5f,Math.min(96f,(ground[1]/40f+0.5f)*100f));
                                command("explore_destination",extra("x",avatarTargetX,"y",avatarTargetY),false);
                                syncWorld3D(true);
                            }
                            invalidate();
                        }
                        if (!hit && screen == SCR_EXPLORE && state != null) {
                            float tx = (x - ox()) / u();
                            float tyContent = y / u() + scroll;
                            float lx = (tx - 5f) / 90f * 100f;
                            float ly = (tyContent - exploreZoneY - 8f)
                                    / Math.max(10f, exploreZoneH - 14f) * 100f;
                            if (lx >= 2 && lx <= 98 && ly >= 2 && ly <= 98) {
                                avatarTargetX = lx; avatarTargetY = ly;
                                command("explore_destination", extra("x", lx, "y", ly), false);
                                invalidate();
                            }
                        }
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragged = false;
                    return true;
            }
            return super.onTouchEvent(event);
        }
    }
}
