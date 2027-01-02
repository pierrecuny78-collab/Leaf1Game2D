package com.leafvibe.leaf1game2d;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Arena27 — arène de cartes autonome (Canvas uniquement, aucune dépendance d'état).
 *
 * API pour MainActivity :
 *   Arena27 a = new Arena27();
 *   a.reset(now);                       // nouvelle bataille d'arène
 *   a.openClan();                       // écran guerre de clan
 *   a.tick(now);                        // logique (idempotent par timestamp)
 *   a.drawArena(canvas, w, h, now);
 *   a.drawClan(canvas, w, h, now);
 *   a.drawDefenseSheet(canvas, w, h, item, label, now);
 *   boolean handled = a.touch(x, y, w, h, now);
 *   String action = a.consumeAction();  // "", "replay", "scout", "attack",
 *                                       // "upgrade", "hammer", "close", "claim"
 *
 * "claim" = récupérer coffre/or/bonus de victoire (une seule fois par bataille),
 * distinct de "replay" = rejouer une nouvelle bataille.
 * Le mode tactile suit le dernier écran dessiné (arène / clan / fiche défense).
 * IA, clan, scout et replay sont simulés hors ligne.
 */
public final class Arena27 {
    // 28.0 sprites détourés fournis par MainActivity (background eraser).
    public Bitmap[] petSprites, buildingSprites, cardSprites, iconSprites;
    public Bitmap arenaKing50, arenaTower50, arenaBridge50; // 50 IA détourés
    public Bitmap bgAnime; // 34 fond arène peint IA anime
    // 45 cartes joueur = pets possédés exacts de Pierre (nom/niveau/stade/art).
    public String[] ownedNames45 = new String[0];
    public int[] ownedArt45 = new int[0], ownedLevel45 = new int[0], ownedStage45 = new int[0];
    // 48 équipe arène choisie : ids + éléments exacts de ses pets.
    public int[] ownedIds48 = new int[0], ownedElement48 = new int[0];
    public Bitmap[] ownedSprites45;
    /** 48 nombre de cartes-pet réellement à lui (0..6), jamais de doublon forcé. */
    public int ownedCount48() {
        return ownedNames45 == null ? 0 : Math.min(6, ownedNames45.length);
    }
    private boolean owned45(int cardIdx) {
        return cardIdx >= 0 && cardIdx < ownedCount48();
    }
    private boolean freeSlot48(int cardIdx) {
        return cardIdx >= 0 && cardIdx < 6 && !owned45(cardIdx);
    }
    private String ownedName45(int cardIdx) {
        return owned45(cardIdx) ? ownedNames45[cardIdx]
                : freeSlot48(cardIdx) ? "Emplacement libre" : DECK[cardIdx].name;
    }
    private static final String[] ELEMENT48 = {"Feu", "Eau", "Nature", "Électrique",
            "Glace", "Terre", "Air", "Ombre", "Lumière", "Cristal"};
    private String ownedElementName48(int cardIdx) {
        int e = cardIdx < ownedElement48.length ? ownedElement48[cardIdx] : -1;
        return e >= 0 && e < ELEMENT48.length ? ELEMENT48[e] : "";
    }
    private Bitmap sprite(Bitmap[] arr, int idx) {
        return arr == null || arr.length == 0 ? null : arr[Math.floorMod(idx, arr.length)];
    }
    private void drawSprite(Canvas c, Bitmap b, float cx, float cy, float size, boolean flip) {
        if (b == null) return;
        // 43 contain : ratio natif préservé, jamais étiré.
        float sc43 = Math.min(size / Math.max(1, b.getWidth()), size / Math.max(1, b.getHeight()));
        float dw43 = b.getWidth() * sc43, dh43 = b.getHeight() * sc43;
        RectF dst = new RectF(cx - dw43 / 2, cy - dh43 / 2, cx + dw43 / 2, cy + dh43 / 2);
        p.setShader(null); p.setAlpha(255); p.setStyle(Paint.Style.FILL);
        if (flip) { c.save(); c.scale(-1, 1, cx, cy); c.drawBitmap(b, null, dst, p); c.restore(); }
        else c.drawBitmap(b, null, dst, p);
    }

    // ------------------------------------------------------------------ data
    private static final class Card {
        final String name, kind; final int cost, count, color;
        final float hp, dps, speed, range, splash;
        final boolean flying, spell, hero, buildingHunter, freeze;
        Card(String n, String k, int cost, float hp, float dps, float sp, float rg,
             int cnt, float splash, boolean fly, boolean spell, boolean hero,
             boolean bh, boolean frz, int color) {
            name = n; kind = k; this.cost = cost; this.hp = hp; this.dps = dps;
            speed = sp; range = rg; count = cnt; this.splash = splash;
            flying = fly; this.spell = spell; this.hero = hero;
            buildingHunter = bh; freeze = frz; this.color = color;
        }
    }

    private static final Card[] DECK = {
        new Card("Géant Feuille", "Troupe", 5, 2300, 170, 0.95f, 1.1f, 1, 0f, false, false, false, true, false, 0xFF43A047),
        new Card("Dragonnet", "Pet", 4, 720, 150, 1.7f, 3.2f, 1, 1.3f, true, false, false, false, false, 0xFF8E24AA),
        new Card("Meute de Loups", "Troupe", 3, 280, 95, 2.0f, 1.0f, 4, 0f, false, false, false, false, false, 0xFF546E7A),
        new Card("Héros Phénix", "Héros", 6, 1350, 230, 1.5f, 3.6f, 1, 1.6f, true, false, true, false, false, 0xFFFB8C00),
        new Card("Fées Archères", "Troupe", 3, 320, 115, 1.6f, 5.2f, 2, 0f, false, false, false, false, false, 0xFFEC407A),
        new Card("Golem Cristal", "Troupe", 7, 3400, 210, 0.72f, 1.2f, 1, 1.7f, false, false, false, false, false, 0xFF00ACC1),
        new Card("Boule de Feu", "Sort", 4, 0, 680, 0, 0, 1, 2.6f, false, true, false, false, false, 0xFFE53935),
        new Card("Gel Royal", "Sort", 3, 0, 60, 0, 0, 1, 3.1f, false, true, false, false, true, 0xFF29B6F6),
    };

    private static final class Unit {
        int card, team; float x, y, hp, maxHp, cool, stun, phase, nova;
        float buff47 = 1f; // 47 combo élémentaire : multiplicateur de dégâts borné
        boolean alive = true;
        Unit(int c, int t, float x, float y, float hpMul) {
            card = c; team = t; this.x = x; this.y = y;
            hp = maxHp = DECK[c].hp * hpMul; phase = (x * 7f + y * 13f) % 6.28f;
        }
    }

    private static final class Tower {
        int team; boolean king, alive = true, active;
        float x, y, hp, maxHp, cool, flash;
        Unit target47; // 47 cible actuelle (portée visualisée)
        Tower(int t, boolean k, float x, float y, float hp) {
            team = t; king = k; this.x = x; this.y = y; this.hp = maxHp = hp;
            active = !k;
        }
        float dps() { return king ? 115f : 95f; }
        float range() { return king ? 7.2f : 7.6f; }
        float radius() { return king ? 1.9f : 1.45f; }
    }

    private static final class Proj {
        float x, y, dmg, splash; int team, color; Unit tu; Tower tt;
        float vx47, vy47; // 47 direction pour la traînée
        Proj(float x, float y, Unit u, Tower t, int team, float dmg, float splash, int color) {
            this.x = x; this.y = y; tu = u; tt = t; this.team = team;
            this.dmg = dmg; this.splash = splash; this.color = color;
        }
    }

    private static final class Fx {
        float x, y, r, ttl, max; int color; String text;
        Fx(float x, float y, float r, float ttl, int color, String text) {
            this.x = x; this.y = y; this.r = r; this.ttl = max = ttl;
            this.color = color; this.text = text;
        }
    }

    private static final class Node {
        final String name; int stars; final int loot, diff; final float x, y;
        Node(String n, int s, int loot, int diff, float x, float y) {
            name = n; stars = s; this.loot = loot; this.diff = diff; this.x = x; this.y = y;
        }
    }

    // ----------------------------------------------------------------- state
    private static final int MODE_ARENA = 0, MODE_CLAN = 1, MODE_SHEET = 2;
    private int mode = MODE_ARENA;
    private String pendingAction = "";
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rng = new Random(27027L);

    // battle
    private final List<Unit> units = new ArrayList<>();
    private final List<Tower> towers = new ArrayList<>();
    private final List<Proj> projs = new ArrayList<>();
    private final List<Fx> fxs = new ArrayList<>();
    private final List<Integer> queue = new ArrayList<>();      // player card cycle
    private final List<Integer> enemyQueue = new ArrayList<>();
    private final List<String> log = new ArrayList<>();
    private float elixir = 5f, enemyElixir = 5f, timeLeft = 180f, countdown = 0f;
    private float aiThink = 2f, suddenDeath = 0f, shake = 0f;
    private int selected = -1, playerCrowns = 0, enemyCrowns = 0;
    private boolean finished = false, claimed = false, started = false;
    private String enemyName = "Rival Lina", message = "Choisis une carte, puis touche ta moitié d'arène !";
    private int rewardGold = 0, rewardBonus = 0, chestTier = 0;
    private float enemyHpMul = 1f, aiRate = 1f;
    // 32.0 : résultat transmis une seule fois au moteur (arena32_result).
    private int winner32 = -2; // 0 joueur, 1 ennemi, -1 nul, -2 en cours
    private boolean clanBattle32 = false;
    private String battleId32 = "";
    private static int battleSeq32 = 0;
    public int resultPlayerCrowns() { return playerCrowns; }
    public int resultEnemyCrowns() { return enemyCrowns; }
    public int resultOutcome() { return winner32 == 0 ? 1 : winner32 == 1 ? -1 : 0; }
    public boolean resultClan() { return clanBattle32; }
    public String resultBattleId() { return battleId32; }
    public boolean resultFinished() { return finished; }
    // ---- 47.0 : modificateurs, pause/vitesse, combo élémentaire, records ----
    private boolean modElixirDouble47 = false, modTowersStrong47 = false;
    private int difficulty47 = 1; // 0 Facile, 1 Normal, 2 Héroïque
    private boolean paused47 = false, help47 = false, logOpen47 = false, pausedBeforePanel47 = false;
    private int speed47 = 1; // x1 / x2
    public void setSpeed50(int speed) { speed47 = speed == 2 ? 2 : 1; }
    public boolean autoSkill50 = false; // 50 compétences auto (déploiement auto)
    private float elapsed47 = 0f;
    private int lastDeployCard47 = -1; private float lastDeployAt47 = -99f;
    private int comboCount47 = 0, deployments47 = 0;
    private String comboName47 = "", bestMoment47 = "";
    private long comboUntil47 = 0L;
    private static final String[] ELEMENT47 = {"Nature","Ombre","Nature","Feu","Lumière","Cristal","Feu","Glace"};
    private float diffHp47() { return difficulty47 == 0 ? 0.85f : difficulty47 == 2 ? 1.20f : 1f; }
    private float diffAi47() { return difficulty47 == 0 ? 0.80f : difficulty47 == 2 ? 1.30f : 1f; }
    private float diffElixir47() { return difficulty47 == 0 ? 0.85f : difficulty47 == 2 ? 1.15f : 1f; }
    private float towerHpMul47() { return modTowersStrong47 ? 1.30f : 1f; }
    private float towerDps47(Tower t) { return t.dps() * (modTowersStrong47 ? 1.25f : 1f); }
    private String difficultyName47() { return difficulty47 == 0 ? "Facile" : difficulty47 == 2 ? "Héroïque" : "Normal"; }
    /** 47 : à appeler avant reset() (ou en partie : les PV des tours sont rescalés
     *  proportionnellement). elixirDouble = élixir x2 dès le début pour les deux
     *  camps ; toursFortes = tours +30% PV et +25% DPS (deux camps) ;
     *  difficulty 0/1/2 = PV/dégâts, réactivité IA et élixir de l'adversaire simulé. */
    public void setModifiers47(boolean elixirDouble, boolean toursFortes, int difficulty) {
        float oldMul = towerHpMul47();
        modElixirDouble47 = elixirDouble; modTowersStrong47 = toursFortes;
        difficulty47 = Math.max(0, Math.min(2, difficulty));
        float ratio = towerHpMul47() / oldMul;
        if (ratio != 1f && started && !towers.isEmpty())
            for (Tower t : towers) { t.maxHp *= ratio; if (t.alive) t.hp *= ratio; }
    }
    /** 47 : couronnes du joueur (records côté MainActivity). */
    public int crowns47() { return playerCrowns; }
    /** 47 : partie terminée (équivalent resultFinished, nom court 47). */
    public boolean finished47() { return finished; }
    /** 47 : résumé texte pour records/historique côté MainActivity. */
    public String resultSummary47() {
        String issue = !finished ? "En cours" : winner32 == 0 ? "Victoire" : winner32 == 1 ? "Défaite" : "Match nul";
        return issue + " " + playerCrowns + "-" + enemyCrowns + " contre " + enemyName
                + " • " + difficultyName47()
                + (modElixirDouble47 ? " • élixir x2" : "") + (modTowersStrong47 ? " • tours fortes" : "")
                + " • combos " + comboCount47 + " • déploiements " + deployments47
                + (bestMoment47.isEmpty() ? "" : " • meilleur moment : " + bestMoment47);
    }
    public void setClanBattle(boolean clan) { clanBattle32 = clan; }
    private long lastTick = 0L;

    // clan
    private final Node[] nodes = {
        new Node("Village Brume", 3, 180, 1, 0.16f, 0.20f),
        new Node("Port des Pins", 3, 220, 1, 0.38f, 0.13f),
        new Node("Mine Rubis", 2, 340, 2, 0.62f, 0.18f),
        new Node("Tour Sable", 2, 380, 2, 0.85f, 0.12f),
        new Node("Lac Miroir", 1, 460, 3, 0.24f, 0.42f),
        new Node("Fort Cendre", 1, 560, 3, 0.52f, 0.38f),
        new Node("Citadelle Orage", 0, 720, 4, 0.80f, 0.44f),
        new Node("Antre Dragon", 0, 900, 5, 0.34f, 0.66f),
        new Node("Palais Givre", 0, 1100, 5, 0.64f, 0.68f),
        new Node("Cœur du Clan Rival", 0, 1600, 6, 0.50f, 0.88f),
    };
    private int clanSel = 6;
    private boolean scoutOpen = false, replayOpen = false;
    private long replayStart = 0L;

    // defense sheet
    private String sheetItem = "", sheetLabel = "";
    private int sheetLevel = 1;
    private boolean sheetHammered = false;

    public Arena27() { reset(0L); }

    // ------------------------------------------------------------------- API
    public void reset(long now) {
        mode = MODE_ARENA;
        units.clear(); projs.clear(); fxs.clear(); towers.clear(); log.clear();
        float thp47 = towerHpMul47();
        towers.add(new Tower(1, false, 3.6f, 6.2f, 2600 * thp47));
        towers.add(new Tower(1, false, 14.4f, 6.2f, 2600 * thp47));
        towers.add(new Tower(1, true, 9f, 3.1f, 4200 * thp47));
        towers.add(new Tower(0, false, 3.6f, 25.8f, 2600 * thp47));
        towers.add(new Tower(0, false, 14.4f, 25.8f, 2600 * thp47));
        towers.add(new Tower(0, true, 9f, 28.9f, 4200 * thp47));
        queue.clear(); enemyQueue.clear();
        int[] order = {0, 1, 2, 6, 4, 3, 5, 7};
        int[] eorder = {2, 4, 1, 7, 0, 5, 3, 6};
        for (int i : order) queue.add(i);
        for (int i : eorder) enemyQueue.add(i);
        elixir = 5f; enemyElixir = 5f; timeLeft = 180f; countdown = 2.4f;
        aiThink = 3.2f; suddenDeath = 0f; shake = 0f; selected = -1;
        playerCrowns = 0; enemyCrowns = 0;
        finished = false; claimed = false; started = true;
        winner32 = -2;
        battleId32 = "arena32-" + now + "-" + (++battleSeq32);
        rewardGold = 0; rewardBonus = 0; chestTier = 0;
        message = ownedCount48() >= 6
                ? "Tes 6 pets sont prêts : choisis une carte, touche ta moitié d'arène !"
                : ownedCount48() == 0
                ? "Aucun pet possédé : emplacements libres, ouvre un œuf puis Équipe › Arène."
                : "Tes " + ownedCount48() + "/6 pets sont prêts, le reste = emplacements libres (Équipe › Arène).";
        paused47 = false; help47 = false; logOpen47 = false;
        elapsed47 = 0f; lastDeployCard47 = -1; lastDeployAt47 = -99f;
        comboCount47 = 0; deployments47 = 0; comboName47 = ""; bestMoment47 = "";
        lastTick = now;
        addLog("Début du duel contre " + enemyName);
    }

    public void openClan() {
        mode = MODE_CLAN; scoutOpen = false; replayOpen = false;
    }

    public String consumeAction() {
        String a = pendingAction; pendingAction = ""; return a;
    }

    private void queueAction(String a) { pendingAction = a; }
    private void addLog(String s) {
        int t = Math.max(0, 180 - (int) Math.ceil(timeLeft));
        log.add(String.format("%d:%02d  %s", t / 60, t % 60, s));
        if (log.size() > 40) log.remove(0);
    }

    // ------------------------------------------------------------------ tick
    public void tick(long now) {
        if (lastTick == 0L) { lastTick = now; return; }
        float dt = Math.min(0.1f, Math.max(0f, (now - lastTick) / 1000f));
        lastTick = now;
        if (dt <= 0f) return;
        if (paused47 && mode == MODE_ARENA && !finished) return; // 47 pause : tout est gelé
        for (int s47 = 0; s47 < speed47; s47++) step47(dt); // 47 vitesse x1/x2 en sous-pas
    }
    private void step47(float dt) {
        for (int i = fxs.size() - 1; i >= 0; i--) {
            Fx f = fxs.get(i); f.ttl -= dt; if (f.ttl <= 0f) fxs.remove(i);
        }
        if (shake > 0f) shake = Math.max(0f, shake - dt * 3f);
        if (mode != MODE_ARENA || !started || finished) return;
        if (countdown > 0f) { countdown -= dt; return; }

        elapsed47 += dt;
        boolean doubleElixir = modElixirDouble47 || timeLeft <= 60f || suddenDeath > 0f;
        float regen = dt / 2.8f * (doubleElixir ? 2f : 1f);
        elixir = Math.min(10f, elixir + regen);
        enemyElixir = Math.min(10f, enemyElixir + regen * diffElixir47());

        if (suddenDeath > 0f) {
            suddenDeath -= dt;
            if (suddenDeath <= 0f) { finish(playerCrowns > enemyCrowns ? 0 : enemyCrowns > playerCrowns ? 1 : -1); return; }
        } else {
            timeLeft -= dt;
            if (timeLeft <= 0f) {
                timeLeft = 0f;
                if (playerCrowns != enemyCrowns) { finish(playerCrowns > enemyCrowns ? 0 : 1); return; }
                suddenDeath = 60f;
                message = "Mort subite : la prochaine couronne gagne !";
                addLog("Mort subite !");
            }
        }

        ai(dt);
        // 50 compétences auto : déploie la meilleure carte abordable
        // quand l'élixir déborde (le joueur peut couper dans Réglages).
        if (autoSkill50 && elixir >= 8f) {
            int best50 = -1;
            for (int i = 0; i < 4; i++) {
                Card cc = DECK[queue.get(i)];
                if (!cc.spell && elixir >= cc.cost
                        && (best50 < 0 || cc.cost > DECK[queue.get(best50)].cost))
                    best50 = i;
            }
            if (best50 >= 0) deploy(0, best50, 9f, 20f);
        }
        stepUnits(dt);
        stepTowers(dt);
        stepProjs(dt);
        units.removeIf(u -> !u.alive);
    }

    private void finish(int winner) { // 0 player, 1 enemy, -1 draw
        if (finished) return;
        finished = true; selected = -1; winner32 = winner;
        boolean win = winner == 0;
        rewardGold = win ? 140 + 90 * playerCrowns : 40 + 30 * playerCrowns;
        rewardBonus = win ? 25 * Math.max(1, playerCrowns) : 5;
        chestTier = win ? Math.max(1, playerCrowns) : 0;
        message = win ? "VICTOIRE !" : winner == 1 ? "Défaite…" : "Match nul";
        addLog(message + "  " + playerCrowns + " - " + enemyCrowns);
        if (win) for (int i = 0; i < 26; i++)
            fxs.add(new Fx(2f + rng.nextFloat() * 14f, 4f + rng.nextFloat() * 24f,
                    0.35f + rng.nextFloat() * 0.5f, 1.6f + rng.nextFloat(),
                    new int[]{0xFFFFD54F, 0xFF4FC3F7, 0xFFEC407A, 0xFF9CCC65}[i % 4], null));
    }

    private void crownCheck(Tower t) {
        if (t.team == 1) playerCrowns = t.king ? 3 : Math.min(2, playerCrowns + 1);
        else enemyCrowns = t.king ? 3 : Math.min(2, enemyCrowns + 1);
        addLog((t.team == 1 ? "Tu détruis" : enemyName + " détruit") + (t.king ? " la tour du Roi !" : " une tour de Princesse !"));
        if (t.team == 1) bestMoment47 = t.king ? "Tour du Roi détruite !" : "Tour de Princesse détruite";
        fxs.add(new Fx(t.x, t.y, 3.2f, 1.1f, 0xFFFFD54F, "★ COURONNE ★"));
        if (t.king) finish(t.team == 1 ? 0 : 1);
        else if (suddenDeath > 0f) finish(t.team == 1 ? 0 : 1);
    }

    private void damageTower(Tower t, float dmg, int byTeam) {
        if (!t.alive) return;
        t.hp -= dmg; t.flash = 0.15f;
        if (t.king) t.active = true;
        if (t.hp <= 0f) {
            t.hp = 0f; t.alive = false;
            for (Tower o : towers) if (o.team == t.team && o.king) o.active = true;
            crownCheck(t);
        }
    }

    private void damageUnit(Unit u, float dmg, float stun) {
        if (!u.alive) return;
        u.hp -= dmg;
        if (stun > 0f) u.stun = Math.max(u.stun, stun);
        if (u.hp <= 0f) {
            u.alive = false;
            fxs.add(new Fx(u.x, u.y, 0.9f, 0.55f, DECK[u.card].color, null));
        }
    }

    private void splashDamage(float x, float y, float radius, int team, float dmg, float stun, float towerFactor) {
        for (Unit u : units)
            if (u.alive && u.team != team && dist(x, y, u.x, u.y) <= radius + 0.45f)
                damageUnit(u, dmg, stun);
        for (Tower t : towers)
            if (t.alive && t.team != team && dist(x, y, t.x, t.y) <= radius + t.radius() * 0.7f)
                damageTower(t, dmg * towerFactor, team);
    }

    private static float dist(float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    // -------------------------------------------------------------- gameplay
    private boolean deploy(int team, int handIdx, float x, float y) {
        List<Integer> q = team == 0 ? queue : enemyQueue;
        if (handIdx < 0 || handIdx >= 4) return false;
        Card c = DECK[q.get(handIdx)];
        float pool = team == 0 ? elixir : enemyElixir;
        if (pool < c.cost) return false;
        if (team == 0) elixir -= c.cost; else enemyElixir -= c.cost;
        int played = q.remove(handIdx); q.add(played);

        if (c.spell) {
            fxs.add(new Fx(x, y, c.splash, 0.8f, c.color,
                    c.freeze ? "GEL !" : "BOUM !"));
            splashDamage(x, y, c.splash, team, c.dps, c.freeze ? 3f : 0f, 0.4f);
            addLog((team == 0 ? "Tu lances " : enemyName + " lance ") + c.name);
            return true;
        }
        float mul = team == 1 ? enemyHpMul * diffHp47() : 1f;
        // 47 combo élémentaire : 2 pets d'éléments complémentaires en < 8 s
        String combo47 = null; String comboPair47 = "";
        if (team == 0) {
            deployments47++;
            if (lastDeployCard47 >= 0 && lastDeployCard47 != played
                    && elapsed47 - lastDeployAt47 < 8f) {
                combo47 = comboName47(ELEMENT47[lastDeployCard47], ELEMENT47[played]);
                comboPair47 = ELEMENT47[lastDeployCard47] + "+" + ELEMENT47[played];
            }
            lastDeployCard47 = played; lastDeployAt47 = elapsed47;
        }
        for (int i = 0; i < c.count; i++) {
            float a = i * 6.283f / Math.max(1, c.count);
            float r = c.count > 1 ? 0.85f : 0f;
            float ux = clamp(x + (float) Math.cos(a) * r, 0.8f, 17.2f);
            float uy = clamp(y + (float) Math.sin(a) * r, 0.8f, 31.2f);
            Unit nu47 = new Unit(played, team, ux, uy, mul);
            if (combo47 != null) { // bonus réel borné : +15% PV, +12% dégâts
                nu47.maxHp *= 1.15f; nu47.hp = nu47.maxHp; nu47.buff47 = 1.12f;
            }
            units.add(nu47);
        }
        if (combo47 != null) {
            comboCount47++; comboName47 = combo47;
            comboUntil47 = System.currentTimeMillis() + 2600L;
            message = "COMBO " + combo47 + " ! +15% PV, +12% dégâts";
            addLog("Combo " + combo47 + " (" + comboPair47 + ") !");
            fxs.add(new Fx(x, y, 2.4f, 1.1f, 0xFFFFD54F, "COMBO " + combo47));
            if (bestMoment47.isEmpty()) bestMoment47 = "Combo " + combo47;
        }
        fxs.add(new Fx(x, y, 1.4f, 0.6f, c.color, null));
        addLog((team == 0 ? "Tu déploies " : enemyName + " déploie ") + c.name);
        return true;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static String comboName47(String e1, String e2) {
        String pair = e1.compareTo(e2) <= 0 ? e1 + "+" + e2 : e2 + "+" + e1;
        switch (pair) {
            case "Feu+Glace": return "Vapeur Royale";
            case "Lumière+Nature": return "Floraison";
            case "Lumière+Ombre": return "Éclipse";
            case "Cristal+Feu": return "Magma";
            case "Feu+Nature": return "Brasier Verdoyant";
            case "Glace+Ombre": return "Givre Noir";
            case "Cristal+Glace": return "Prisme Gelé";
            case "Cristal+Lumière": return "Arc-en-ciel";
            case "Nature+Ombre": return "Forêt Sombre";
            default: return null;
        }
    }
    private void ai(float dt) {
        aiThink -= dt;
        if (aiThink > 0f) return;
        aiThink = (0.85f + rng.nextFloat() * 0.7f) / (aiRate * diffAi47());
        // find best affordable card in hand
        int best = -1;
        for (int i = 0; i < 4; i++) {
            Card c = DECK[enemyQueue.get(i)];
            if (enemyElixir >= c.cost && (best < 0 || c.cost > DECK[enemyQueue.get(best)].cost))
                best = i;
        }
        if (best < 0) return;
        Card c = DECK[enemyQueue.get(best)];
        // threat: player units in enemy half
        Unit threat = null; float threatScore = 0f;
        for (Unit u : units) if (u.alive && u.team == 0 && u.y < 17f) {
            float s = u.hp / 100f + (17f - u.y);
            if (s > threatScore) { threatScore = s; threat = u; }
        }
        if (c.spell) {
            if (threat != null && (c.freeze ? threatScore > 14f : threatScore > 10f))
                deploy(1, best, threat.x, threat.y);
            return;
        }
        if (threat != null) { // defend near the threat, own side
            deploy(1, best, clamp(threat.x + (rng.nextFloat() - 0.5f) * 2f, 1.5f, 16.5f),
                    clamp(threat.y - 2.2f, 4.5f, 15.2f));
        } else if (enemyElixir >= c.cost + 2f || enemyElixir > 8.5f) { // attack weaker lane
            Tower left = towers.get(3), right = towers.get(4);
            float laneX = (left.alive && (!right.alive || left.hp <= right.hp)) ? 3.6f : 14.4f;
            deploy(1, best, laneX + (rng.nextFloat() - 0.5f) * 1.6f, 13.6f + rng.nextFloat());
        }
    }

    private void stepUnits(float dt) {
        for (Unit u : units) {
            if (!u.alive) continue;
            Card c = DECK[u.card];
            u.phase += dt * 6f;
            if (u.stun > 0f) { u.stun -= dt; continue; }
            u.cool = Math.max(0f, u.cool - dt);
            if (c.hero) { // hero nova aura
                u.nova -= dt;
                if (u.nova <= 0f) {
                    u.nova = 4f;
                    fxs.add(new Fx(u.x, u.y, 2.6f, 0.7f, 0xFFFFB300, "NOVA"));
                    splashDamage(u.x, u.y, 2.6f, u.team, 130f, 0f, 0.3f);
                }
            }
            // target selection
            Unit tu = null; float bestD = 5.6f;
            if (!c.buildingHunter) {
                for (Unit o : units) {
                    if (!o.alive || o.team == u.team) continue;
                    if (o.y > 16.5f != u.y > 16.5f && dist(u.x, u.y, o.x, o.y) > 3f) continue;
                    float d = dist(u.x, u.y, o.x, o.y);
                    if (d < bestD) { bestD = d; tu = o; }
                }
            }
            Tower tt = null;
            if (tu == null) {
                float bd = 1e9f;
                for (Tower t : towers) {
                    if (!t.alive || t.team == u.team) continue;
                    float d = dist(u.x, u.y, t.x, t.y) + (t.king ? 6f : 0f);
                    if (d < bd) { bd = d; tt = t; }
                }
            }
            float tx, ty, reach;
            if (tu != null) { tx = tu.x; ty = tu.y; reach = c.range + 0.45f; }
            else if (tt != null) { tx = tt.x; ty = tt.y; reach = c.range + tt.radius() * 0.75f; }
            else continue;
            float d = dist(u.x, u.y, tx, ty);
            if (d <= reach) {
                if (u.cool <= 0f) {
                    u.cool = 1f;
                    float dmg = c.dps * u.buff47 * (u.team == 1 ? enemyHpMul * diffHp47() : 1f);
                    if (c.range > 1.7f) projs.add(new Proj(u.x, u.y, tu, tt, u.team, dmg, c.splash, c.color));
                    else if (tu != null) {
                        if (c.splash > 0f) splashDamage(tx, ty, c.splash, u.team, dmg, 0f, 0.5f);
                        else damageUnit(tu, dmg, 0f);
                    } else if (tt != null) damageTower(tt, dmg, u.team);
                }
            } else {
                // pathing: cross river over nearest bridge (ground units)
                float gx = tx, gy = ty;
                if (!c.flying && (u.y < 15.4f) != (ty < 15.4f) && Math.abs(u.y - 16f) > 0.4f) {
                    gx = u.x < 9f ? 3.6f : 14.4f; gy = 16f;
                    if (dist(u.x, u.y, gx, gy) < 0.5f) { gx = tx; gy = ty; }
                }
                float gd = Math.max(0.001f, dist(u.x, u.y, gx, gy));
                float step = c.speed * dt;
                u.x += (gx - u.x) / gd * step;
                u.y += (gy - u.y) / gd * step;
                // gentle separation
                for (Unit o : units) {
                    if (o == u || !o.alive || o.team != u.team) continue;
                    float sd = dist(u.x, u.y, o.x, o.y);
                    if (sd > 0.001f && sd < 0.8f) {
                        u.x += (u.x - o.x) / sd * dt * 0.7f;
                        u.y += (u.y - o.y) / sd * dt * 0.7f;
                    }
                }
                u.x = clamp(u.x, 0.6f, 17.4f); u.y = clamp(u.y, 0.6f, 31.4f);
            }
        }
    }

    private void stepTowers(float dt) {
        for (Tower t : towers) {
            t.flash = Math.max(0f, t.flash - dt);
            if (!t.alive || !t.active) continue;
            t.cool = Math.max(0f, t.cool - dt);
            if (t.cool > 0f) continue;
            Unit best = null; float bd = t.range();
            for (Unit u : units) {
                if (!u.alive || u.team == t.team) continue;
                float d = dist(t.x, t.y, u.x, u.y);
                if (d < bd) { bd = d; best = u; }
            }
            t.target47 = best;
            if (best != null) {
                t.cool = 0.8f;
                projs.add(new Proj(t.x, t.y - 0.8f, best, null, t.team,
                        towerDps47(t) * 0.8f * (t.team == 1 ? enemyHpMul * diffHp47() : 1f), 0f,
                        t.team == 0 ? 0xFF4FC3F7 : 0xFFEF5350));
            }
        }
    }

    private void stepProjs(float dt) {
        for (int i = projs.size() - 1; i >= 0; i--) {
            Proj pr = projs.get(i);
            float tx, ty; boolean dead = false;
            if (pr.tu != null) { tx = pr.tu.x; ty = pr.tu.y; dead = !pr.tu.alive; }
            else if (pr.tt != null) { tx = pr.tt.x; ty = pr.tt.y; dead = !pr.tt.alive; }
            else { projs.remove(i); continue; }
            float d = dist(pr.x, pr.y, tx, ty);
            float step = 13f * dt;
            if (dead || d <= Math.max(0.35f, step)) {
                if (!dead) {
                    if (pr.splash > 0f) splashDamage(tx, ty, pr.splash, pr.team, pr.dmg, 0f, 0.5f);
                    else if (pr.tu != null) damageUnit(pr.tu, pr.dmg, 0f);
                    else damageTower(pr.tt, pr.dmg, pr.team);
                }
                projs.remove(i);
            } else {
                pr.vx47 = (tx - pr.x) / d; pr.vy47 = (ty - pr.y) / d;
                pr.x += pr.vx47 * step;
                pr.y += pr.vy47 * step;
            }
        }
    }

    // 36: w/h = zone utile PLEINE largeur et hauteur AU-DESSUS de la nav basse
    // (MainActivity passe getWidth() x getHeight()-9u, canvas recentré).
    // Toutes les fractions ci-dessous sont donc visibles et touchables en entier,
    // cartes main comprises (0.845h..0.988h de la zone utile, plus sous la nav).
    // -------------------------------------------------------------- geometry
    private static RectF field(float w, float h) {
        return new RectF(w * 0.035f, h * 0.072f, w * 0.965f, h * 0.775f);
    }
    private static float fx(RectF f, float x) { return f.left + x / 18f * f.width(); }
    private static float fy(RectF f, float y) { return f.top + y / 32f * f.height(); }
    private static RectF cardRect(int i, float w, float h) { // i = -1 next, 0..3 hand
        float top = h * 0.845f, bottom = h * 0.988f;
        if (i < 0) return new RectF(w * 0.015f, top + h * 0.035f, w * 0.135f, bottom);
        float x0 = w * 0.155f, cw = (w * 0.985f - x0) / 4f;
        return new RectF(x0 + i * cw + w * 0.006f, top, x0 + (i + 1) * cw - w * 0.006f, bottom);
    }
    private static RectF closeBtn(float w, float h) {
        float s = Math.min(w, h) * 0.085f;
        return new RectF(w - s - w * 0.015f, h * 0.008f, w - w * 0.015f, h * 0.008f + s);
    }
    private static RectF toolBtn47(int i, float w, float h) { // 0 pause 1 vitesse 2 aide 3 historique
        float s = Math.min(w, h) * 0.085f;
        float x = w - s - w * 0.015f, y = h * 0.082f + i * (s + h * 0.012f);
        return new RectF(x, y, x + s, y + s);
    }
    private static RectF panelBtn47(float w, float h) {
        return new RectF(w * 0.30f, h * 0.80f, w * 0.70f, h * 0.865f);
    }
    private static RectF endBtn(int i, float w, float h) { // 0 claim 1 replay 2 close
        float bw = w * 0.62f, bh = h * 0.062f, x = (w - bw) / 2f;
        float y = h * 0.60f + i * (bh + h * 0.016f);
        return new RectF(x, y, x + bw, y + bh);
    }
    private static RectF clanBtn(int i, float w, float h) { // 0 scout 1 attack 2 replay 3 close
        float bw = (w * 0.94f) / 4f, y = h * 0.885f;
        return new RectF(w * 0.03f + i * bw + w * 0.008f, y,
                w * 0.03f + (i + 1) * bw - w * 0.008f, h * 0.965f);
    }
    private static RectF sheetBtn(int i, float w, float h) { // 0 upgrade 1 hammer 2 close
        float bw = (w * 0.92f) / 3f, y = h * 0.855f;
        return new RectF(w * 0.04f + i * bw + w * 0.008f, y,
                w * 0.04f + (i + 1) * bw - w * 0.008f, h * 0.94f);
    }
    private static RectF modalClose(float w, float h) {
        return new RectF(w * 0.30f, h * 0.80f, w * 0.70f, h * 0.865f);
    }
    private static boolean in(RectF r, float x, float y) {
        return x >= r.left && x <= r.right && y >= r.top && y <= r.bottom;
    }

    // ----------------------------------------------------------------- touch
    public boolean touch(float x, float y, float w, float h, long now) {
        if (mode == MODE_CLAN) return touchClan(x, y, w, h, now);
        if (mode == MODE_SHEET) return touchSheet(x, y, w, h, now);
        return touchArena(x, y, w, h, now);
    }

    private boolean touchArena(float x, float y, float w, float h, long now) {
        if (finished) {
            if (in(endBtn(0, w, h), x, y)) {
                if (!claimed) { claimed = true; queueAction("claim"); }
                return true;
            }
            if (in(endBtn(1, w, h), x, y)) { queueAction("replay"); reset(now); return true; }
            if (in(endBtn(2, w, h), x, y) || in(closeBtn(w, h), x, y)) {
                queueAction("close"); return true;
            }
            return true; // modal overlay swallows touches
        }
        if (help47 || logOpen47) {
            if (in(panelBtn47(w, h), x, y) || in(toolBtn47(2, w, h), x, y) || in(toolBtn47(3, w, h), x, y)) {
                help47 = false; logOpen47 = false; paused47 = pausedBeforePanel47;
            }
            return true;
        }
        if (in(closeBtn(w, h), x, y)) { queueAction("close"); return true; }
        if (in(toolBtn47(0, w, h), x, y)) {
            paused47 = !paused47; message = paused47 ? "Pause — touche ▶ pour reprendre" : "C'est reparti !";
            return true;
        }
        if (in(toolBtn47(1, w, h), x, y)) {
            speed47 = speed47 == 1 ? 2 : 1; message = "Vitesse x" + speed47; return true;
        }
        if (in(toolBtn47(2, w, h), x, y)) {
            pausedBeforePanel47 = paused47; paused47 = true; help47 = true; return true;
        }
        if (in(toolBtn47(3, w, h), x, y)) {
            pausedBeforePanel47 = paused47; paused47 = true; logOpen47 = true; return true;
        }
        if (paused47) return true; // gelé : seuls les boutons ci-dessus répondent
        for (int i = 0; i < 4; i++) {
            if (in(cardRect(i, w, h), x, y)) {
                Card c = DECK[queue.get(i)];
                if (elixir < c.cost) {
                    message = "Pas assez d'élixir pour " + c.name + " (" + c.cost + ") !";
                    shake = 1f;
                } else {
                    selected = selected == i ? -1 : i;
                    message = selected < 0 ? "Carte rangée." :
                            c.name + " : touche " + (c.spell ? "la cible !" : "ta moitié d'arène !");
                }
                return true;
            }
        }
        RectF f = field(w, h);
        if (in(f, x, y)) {
            if (selected < 0) { message = "Choisis d'abord une carte en bas !"; shake = 1f; return true; }
            if (countdown > 0f) { message = "Prépare-toi…"; return true; }
            float gx = (x - f.left) / f.width() * 18f;
            float gy = (y - f.top) / f.height() * 32f;
            Card c = DECK[queue.get(selected)];
            if (!c.spell && !deployZoneOk(gx, gy)) {
                message = "Déploiement seulement de ton côté (zone cyan) !";
                shake = 1f; return true;
            }
            if (deploy(0, selected, clamp(gx, 0.7f, 17.3f), clamp(gy, 0.7f, 31.3f))) {
                message = c.name + " en action !";
                selected = -1;
            } else { message = "Pas assez d'élixir !"; shake = 1f; }
            return true;
        }
        return false;
    }

    private boolean deployZoneOk(float gx, float gy) {
        if (gy >= 16.7f) return true;
        // pocket: deeper deploy on a lane whose enemy princess fell
        if (gy >= 11.5f) {
            if (gx < 9f && !towers.get(0).alive) return true;
            if (gx >= 9f && !towers.get(1).alive) return true;
        }
        return false;
    }

    private boolean touchClan(float x, float y, float w, float h, long now) {
        if (scoutOpen || replayOpen) {
            if (in(modalClose(w, h), x, y)) { scoutOpen = false; replayOpen = false; }
            return true;
        }
        if (in(closeBtn(w, h), x, y)) { queueAction("close"); return true; }
        RectF map = clanMap(w, h);
        float bestD = Math.min(w, h) * 0.11f; int best = -1;
        for (int i = 0; i < nodes.length; i++) {
            float nx = map.left + nodes[i].x * map.width();
            float ny = map.top + nodes[i].y * map.height();
            float d = dist(x, y, nx, ny);
            if (d < bestD) { bestD = d; best = i; }
        }
        if (best >= 0) { clanSel = best; return true; }
        if (in(clanBtn(0, w, h), x, y)) { scoutOpen = true; queueAction("scout"); return true; }
        if (in(clanBtn(1, w, h), x, y)) {
            Node n = nodes[clanSel];
            enemyName = n.name;
            enemyHpMul = 0.85f + n.diff * 0.14f;
            aiRate = 0.8f + n.diff * 0.16f;
            queueAction("attack");
            clanBattle32 = true;
            reset(now);
            return true;
        }
        if (in(clanBtn(2, w, h), x, y)) {
            replayOpen = true; replayStart = now; queueAction("replay"); return true;
        }
        if (in(clanBtn(3, w, h), x, y)) { queueAction("close"); return true; }
        return false;
    }

    private boolean touchSheet(float x, float y, float w, float h, long now) {
        if (in(sheetBtn(0, w, h), x, y)) {
            sheetLevel++; sheetHammered = false; queueAction("upgrade"); return true;
        }
        if (in(sheetBtn(1, w, h), x, y)) {
            sheetHammered = true; queueAction("hammer"); return true;
        }
        if (in(sheetBtn(2, w, h), x, y) || in(closeBtn(w, h), x, y)) {
            queueAction("close"); return true;
        }
        return false;
    }

    private static RectF clanMap(float w, float h) {
        return new RectF(w * 0.04f, h * 0.115f, w * 0.96f, h * 0.70f);
    }

    // ---------------------------------------------------------- drawing util
    private void fill(int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); }
    private void stroke(int color, float width) {
        p.setStyle(Paint.Style.STROKE); p.setColor(color); p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
    }
    private void rr(Canvas c, RectF r, float rad, int color) {
        fill(color); c.drawRoundRect(r, rad, rad, p);
    }
    private void rrOutline(Canvas c, RectF r, float rad, int color, float width) {
        stroke(color, width); c.drawRoundRect(r, rad, rad, p);
    }
    private void circle(Canvas c, float x, float y, float r, int color) {
        fill(color); c.drawCircle(x, y, r, p);
    }
    private void circleOutline(Canvas c, float x, float y, float r, int color, float width) {
        stroke(color, width); c.drawCircle(x, y, r, p);
    }
    private void line(Canvas c, float x1, float y1, float x2, float y2, int color, float width) {
        stroke(color, width); c.drawLine(x1, y1, x2, y2, p);
    }
    private void text(Canvas c, String s, float x, float y, float size, int color,
                      Paint.Align align, boolean bold) {
        p.setStyle(Paint.Style.FILL); p.setColor(color); p.setTextSize(size);
        p.setTextAlign(align);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        p.setShadowLayer(size * 0.12f, 0f, size * 0.06f, 0x66000000);
        c.drawText(s, x, y, p);
        p.clearShadowLayer();
    }
    private void button(Canvas c, RectF r, String label, int color, float u, boolean enabled) {
        float rad = r.height() * 0.32f;
        rr(c, new RectF(r.left, r.top + u * 0.012f, r.right, r.bottom + u * 0.012f), rad, 0xFF263238);
        rr(c, r, rad, enabled ? color : 0xFF78909C);
        rrOutline(c, r, rad, 0xFF263238, Math.max(2f, u * 0.008f));
        // glossy top
        rr(c, new RectF(r.left + rad * 0.4f, r.top + r.height() * 0.08f,
                r.right - rad * 0.4f, r.top + r.height() * 0.42f), rad * 0.7f, 0x33FFFFFF);
        text(c, label, r.centerX(), r.centerY() + u * 0.028f, u * 0.052f,
                0xFFFFFFFF, Paint.Align.CENTER, true);
    }
    private void crown(Canvas c, float cx, float cy, float s, int color) {
        Path path = new Path();
        path.moveTo(cx - s, cy + s * 0.55f);
        path.lineTo(cx - s, cy - s * 0.45f);
        path.lineTo(cx - s * 0.45f, cy + s * 0.05f);
        path.lineTo(cx, cy - s * 0.8f);
        path.lineTo(cx + s * 0.45f, cy + s * 0.05f);
        path.lineTo(cx + s, cy - s * 0.45f);
        path.lineTo(cx + s, cy + s * 0.55f);
        path.close();
        fill(color); c.drawPath(path, p);
        stroke(0xFF5D4037, Math.max(1.5f, s * 0.16f)); c.drawPath(path, p);
    }
    private void hpBar(Canvas c, float cx, float cy, float wdt, float frac, int color, float u) {
        RectF bg = new RectF(cx - wdt / 2f, cy, cx + wdt / 2f, cy + u * 0.022f);
        rr(c, bg, u * 0.011f, 0xCC263238);
        if (frac > 0f)
            rr(c, new RectF(bg.left, bg.top, bg.left + wdt * clamp(frac, 0f, 1f), bg.bottom),
                    u * 0.011f, color);
    }

    // ------------------------------------------------------------- draw arena
    public void drawArena(Canvas c, float w, float h, long now) {
        mode = MODE_ARENA;
        tick(now);
        float u = Math.min(w, h);
        // backdrop
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF283593, 0xFF4A148C, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        drawHeader(c, w, h, u, now);
        drawField(c, w, h, u, now);
        drawElixir(c, w, h, u);
        drawHand(c, w, h, u, now);
        if (countdown > 0f && !finished) {
            String s = countdown > 1.6f ? "3" : countdown > 0.8f ? "2" : "1";
            float scale = 1f + (countdown % 0.8f) * 0.35f;
            text(c, s, w / 2f, h * 0.46f, u * 0.30f * scale, 0xFFFFD54F, Paint.Align.CENTER, true);
            text(c, "Prépare tes cartes !", w / 2f, h * 0.52f, u * 0.055f, 0xFFFFFFFF, Paint.Align.CENTER, true);
        }
        drawTools47(c, w, h, u, now);
        if (finished) drawEndOverlay(c, w, h, u, now);
        else if (help47) drawHelp47(c, w, h, u);
        else if (logOpen47) drawLog47(c, w, h, u);
        else if (paused47) {
            fill(0x66000000); c.drawRect(0, h * 0.30f, w, h * 0.52f, p);
            text(c, "⏸ PAUSE", w / 2f, h * 0.42f, u * 0.11f, 0xFFFFFFFF, Paint.Align.CENTER, true);
            text(c, "Touche ▶ à droite pour reprendre", w / 2f, h * 0.475f, u * 0.045f,
                    0xFFFFE58A, Paint.Align.CENTER, true);
        }
    }
    private void drawTools47(Canvas c, float w, float h, float u, long now) {
        String[] labels = {paused47 ? "▶" : "⏸", "x" + speed47, "?", "≡"};
        int[] colors = {paused47 ? 0xFF43A047 : 0xFF37474F, speed47 == 2 ? 0xFFFB8C00 : 0xFF37474F,
                0xFF00897B, 0xFF5E35B1};
        for (int i = 0; i < 4; i++) {
            RectF r = toolBtn47(i, w, h);
            rr(c, r, u * 0.028f, colors[i]);
            rrOutline(c, r, u * 0.028f, 0xFF263238, Math.max(2f, u * 0.007f));
            text(c, labels[i], r.centerX(), r.centerY() + u * 0.030f, u * 0.055f,
                    0xFFFFFFFF, Paint.Align.CENTER, true);
        }
        if (now < comboUntil47 && !comboName47.isEmpty()) {
            RectF b = new RectF(w * 0.18f, h * 0.085f, w * 0.82f, h * 0.145f);
            rr(c, b, u * 0.03f, 0xEE6A1B9A);
            rrOutline(c, b, u * 0.03f, 0xFFFFD54F, Math.max(2.5f, u * 0.009f));
            text(c, "✦ COMBO " + comboName47 + " ✦", b.centerX(), b.centerY() + u * 0.024f,
                    u * 0.052f, 0xFFFFD54F, Paint.Align.CENTER, true);
        }
        String mods = (modElixirDouble47 ? "Élixir x2  " : "")
                + (modTowersStrong47 ? "Tours fortes  " : "")
                + (difficulty47 != 1 ? difficultyName47() : "");
        if (!mods.trim().isEmpty())
            text(c, mods.trim(), w * 0.045f, h * 0.105f, u * 0.036f, 0xFFFFE58A, Paint.Align.LEFT, true);
    }
    private void drawHelp47(Canvas c, float w, float h, float u) {
        fill(0xB3101026); c.drawRect(0, 0, w, h, p);
        RectF panel = new RectF(w * 0.06f, h * 0.10f, w * 0.94f, h * 0.90f);
        rr(c, panel, u * 0.05f, 0xFFFFF8E1);
        rrOutline(c, panel, u * 0.05f, 0xFF00897B, Math.max(3f, u * 0.012f));
        text(c, "❓ Comment jouer", w / 2f, h * 0.185f, u * 0.070f, 0xFF00695C, Paint.Align.CENTER, true);
        String[] lines = {
            "1. Touche une carte en bas, puis ta moitié d'arène (zone cyan).",
            "2. L'élixir se remplit tout seul ; les sorts visent partout.",
            "3. Détruis ses tours de Princesse, puis le Roi = 3 couronnes.",
            "4. Combo : 2 pets d'éléments complémentaires en moins de 8 s",
            "    (Feu+Glace, Nature+Lumière, Ombre+Lumière…) = bonus réel.",
            "5. ⏸ pause, x1/x2 vitesse, ≡ historique de la partie.",
            "6. Dernière minute : élixir x2. Égalité : mort subite.",
            "Adversaire simulé hors ligne, cartes = tes pets possédés.",
        };
        for (int i = 0; i < lines.length; i++)
            text(c, lines[i], w * 0.11f, h * 0.265f + i * h * 0.058f, u * 0.040f,
                    0xFF37474F, Paint.Align.LEFT, false);
        button(c, panelBtn47(w, h), "▶ REPRENDRE", 0xFF00897B, u, true);
    }
    private void drawLog47(Canvas c, float w, float h, float u) {
        fill(0xB3101026); c.drawRect(0, 0, w, h, p);
        RectF panel = new RectF(w * 0.06f, h * 0.10f, w * 0.94f, h * 0.90f);
        rr(c, panel, u * 0.05f, 0xFF1A1A2E);
        rrOutline(c, panel, u * 0.05f, 0xFF7E57C2, Math.max(3f, u * 0.012f));
        text(c, "≡ Historique de la partie", w / 2f, h * 0.185f, u * 0.062f,
                0xFFCE93D8, Paint.Align.CENTER, true);
        int maxLines = 10, from = Math.max(0, log.size() - maxLines);
        if (log.isEmpty()) text(c, "Rien pour l'instant…", w / 2f, h * 0.40f, u * 0.045f,
                0xFFEDE7F6, Paint.Align.CENTER, false);
        for (int i = from; i < log.size(); i++)
            text(c, log.get(i), w * 0.12f, h * 0.265f + (i - from) * h * 0.047f, u * 0.040f,
                    0xFFEDE7F6, Paint.Align.LEFT, false);
        button(c, panelBtn47(w, h), "▶ REPRENDRE", 0xFF5E35B1, u, true);
    }

    private void drawHeader(Canvas c, float w, float h, float u, long now) {
        // enemy name + crowns (left), timer (center), player crowns, close (right)
        text(c, enemyName, w * 0.03f, h * 0.034f, u * 0.045f, 0xFFFFCDD2, Paint.Align.LEFT, true);
        text(c, "Toi", w * 0.03f, h * 0.064f, u * 0.045f, 0xFFBBDEFB, Paint.Align.LEFT, true);
        for (int i = 0; i < 3; i++) {
            crown(c, w * 0.30f + i * u * 0.075f, h * 0.026f, u * 0.030f,
                    i < enemyCrowns ? 0xFFFFD54F : 0xFF546E7A);
            crown(c, w * 0.30f + i * u * 0.075f, h * 0.056f, u * 0.030f,
                    i < playerCrowns ? 0xFFFFD54F : 0xFF546E7A);
        }
        float shown = suddenDeath > 0f ? suddenDeath : timeLeft;
        int sec = Math.max(0, (int) Math.ceil(shown));
        RectF pill = new RectF(w * 0.56f, h * 0.010f, w * 0.80f, h * 0.062f);
        rr(c, pill, h * 0.026f, suddenDeath > 0f || sec <= 30 ? 0xFFC62828 : 0xFF37474F);
        rrOutline(c, pill, h * 0.026f, 0xFFFFFFFF, Math.max(2f, u * 0.006f));
        text(c, String.format("%d:%02d", sec / 60, sec % 60), pill.centerX(),
                pill.centerY() + u * 0.026f, u * 0.062f, 0xFFFFFFFF, Paint.Align.CENTER, true);
        if (modElixirDouble47 || timeLeft <= 60f || suddenDeath > 0f)
            text(c, "ÉLIXIR ×2", w * 0.68f, h * 0.070f - h * 0.004f, u * 0.032f,
                    0xFFF48FB1, Paint.Align.CENTER, true);
        RectF cb = closeBtn(w, h);
        rr(c, cb, u * 0.03f, 0xFFC62828);
        rrOutline(c, cb, u * 0.03f, 0xFF263238, Math.max(2f, u * 0.008f));
        text(c, "✕", cb.centerX(), cb.centerY() + u * 0.032f, u * 0.075f,
                0xFFFFFFFF, Paint.Align.CENTER, true);
    }

    private void drawField(Canvas c, float w, float h, float u, long now) {
        RectF f = field(w, h);
        float sx = f.width() / 18f, sy = f.height() / 32f;
        float cell = Math.min(sx, sy);
        // grass checker
        for (int gy = 0; gy < 32; gy++)
            for (int gx = 0; gx < 18; gx++) {
                boolean dark = (gx + gy) % 2 == 0;
                fill(gy < 16 ? (dark ? 0xFF66BB6A : 0xFF81C784)
                             : (dark ? 0xFF43A047 : 0xFF66BB6A));
                c.drawRect(f.left + gx * sx, f.top + gy * sy,
                        f.left + (gx + 1) * sx + 1f, f.top + (gy + 1) * sy + 1f, p);
            }
        // lanes (dirt paths to bridges)
        for (float laneX : new float[]{3.6f, 14.4f}) {
            fill(0xFFD7CCC8);
            c.drawRect(fx(f, laneX - 0.85f), f.top, fx(f, laneX + 0.85f), f.bottom, p);
            fill(0xFFBCAAA4);
            for (int i = 0; i < 16; i++)
                c.drawRect(fx(f, laneX - 0.85f), f.top + i * f.height() / 16f,
                        fx(f, laneX + 0.85f), f.top + i * f.height() / 16f + 2f, p);
        }
        // 47 voies lisibles : bordures, pointillés centraux, chevrons de sens
        for (float laneX : new float[]{3.6f, 14.4f}) {
            line(c, fx(f, laneX - 0.85f), f.top, fx(f, laneX - 0.85f), f.bottom, 0xFF8D6E63, Math.max(2f, cell * 0.10f));
            line(c, fx(f, laneX + 0.85f), f.top, fx(f, laneX + 0.85f), f.bottom, 0xFF8D6E63, Math.max(2f, cell * 0.10f));
            for (int i = 0; i < 16; i++) {
                float cy47 = f.top + (i + 0.5f) * f.height() / 16f;
                if (i >= 7 && i <= 8) continue; // rivière/pont
                line(c, fx(f, laneX), cy47 - cell * 0.35f, fx(f, laneX), cy47 + cell * 0.35f,
                        0xAAFFFFFF, Math.max(2f, cell * 0.12f));
                boolean up47 = i >= 8; // ton camp : flèches vers le haut, camp adverse vers le bas
                float dir47 = up47 ? -1f : 1f;
                line(c, fx(f, laneX - 0.45f), cy47 - dir47 * cell * 0.28f, fx(f, laneX), cy47 + dir47 * cell * 0.28f,
                        0x665D4037, Math.max(2f, cell * 0.10f));
                line(c, fx(f, laneX + 0.45f), cy47 - dir47 * cell * 0.28f, fx(f, laneX), cy47 + dir47 * cell * 0.28f,
                        0x665D4037, Math.max(2f, cell * 0.10f));
            }
        }
        // deploy zone tint
        if (selected >= 0 && !DECK[queue.get(selected)].spell && !finished) {
            fill(0x5533E5FF);
            c.drawRect(f.left, fy(f, 16.7f), f.right, f.bottom, p);
            if (!towers.get(0).alive)
                c.drawRect(f.left, fy(f, 11.5f), fx(f, 9f), fy(f, 16.7f), p);
            if (!towers.get(1).alive)
                c.drawRect(fx(f, 9f), fy(f, 11.5f), f.right, fy(f, 16.7f), p);
        }
        // 47 berges sableuses de la rivière
        fill(0xFFE6CE9E);
        c.drawRect(f.left, fy(f, 15.05f), f.right, fy(f, 15.38f), p);
        c.drawRect(f.left, fy(f, 16.62f), f.right, fy(f, 16.95f), p);
        // river
        RectF river = new RectF(f.left, fy(f, 15.35f), f.right, fy(f, 16.65f));
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, river.top, 0, river.bottom,
                0xFF29B6F6, 0xFF0277BD, Shader.TileMode.CLAMP));
        c.drawRect(river, p); p.setShader(null);
        for (int i = 0; i < 26; i++) {
            float wx = f.left + ((i * 67f + now * 0.03f) % f.width());
            float wy = river.top + river.height() * (0.25f + 0.5f * ((i * 37) % 10) / 10f);
            line(c, wx, wy, wx + cell * 0.55f, wy, 0x99E1F5FE, Math.max(2f, cell * 0.10f));
        }
        // bridges (50 pont IA détouré, repli géométrique si absent)
        for (float laneX : new float[]{3.6f, 14.4f}) {
            RectF b = new RectF(fx(f, laneX - 1.05f), fy(f, 15.15f),
                    fx(f, laneX + 1.05f), fy(f, 16.85f));
            if (arenaBridge50 != null) {
                p.setShader(null); p.setAlpha(255); p.setColorFilter(null);
                c.drawBitmap(arenaBridge50, null, new RectF(
                        b.left - cell * 0.3f, b.top - cell * 0.9f,
                        b.right + cell * 0.3f, b.bottom + cell * 0.35f), p);
                continue;
            }
            rr(c, b, cell * 0.25f, 0xFF8D6E63);
            for (int i = 0; i < 5; i++) {
                float py = b.top + b.height() * i / 5f;
                line(c, b.left + 3f, py, b.right - 3f, py, 0xFF5D4037, Math.max(2f, cell * 0.09f));
            }
            line(c, b.left + cell * 0.18f, b.top, b.left + cell * 0.18f, b.bottom, 0xFF4E342E, Math.max(3f, cell * 0.16f));
            line(c, b.right - cell * 0.18f, b.top, b.right - cell * 0.18f, b.bottom, 0xFF4E342E, Math.max(3f, cell * 0.16f));
            // 47 poteaux du pont posés dans l'eau + ombre portée
            fill(0x33000000);
            c.drawOval(new RectF(b.left, b.bottom - cell * 0.25f, b.right, b.bottom + cell * 0.35f), p);
            for (float px47 : new float[]{b.left + cell * 0.18f, b.right - cell * 0.18f})
                for (float py47 : new float[]{b.top + cell * 0.2f, b.centerY(), b.bottom - cell * 0.2f}) {
                    circle(c, px47, py47, cell * 0.20f, 0xFF6D4C41);
                    circleOutline(c, px47, py47, cell * 0.20f, 0xFF3E2723, Math.max(1.5f, cell * 0.07f));
                    circle(c, px47, py47, cell * 0.08f, 0xFFBCAAA4);
                }
        }
        rrOutline(c, f, u * 0.02f, 0xFF263238, Math.max(3f, u * 0.010f));

        // 47 portée visualisée des tours qui ciblent (ellipse au sol + ligne de visée)
        for (Tower t : towers) {
            if (!t.alive || !t.active || t.target47 == null || !t.target47.alive) continue;
            if (dist(t.x, t.y, t.target47.x, t.target47.y) > t.range() * 1.05f) continue;
            float rcx = fx(f, t.x), rcy = fy(f, t.y) + cell * 0.9f;
            float rw = t.range() * sx, rh = t.range() * sy;
            fill(t.team == 0 ? 0x2233E5FF : 0x22FF5252);
            c.drawOval(new RectF(rcx - rw, rcy - rh, rcx + rw, rcy + rh), p);
            stroke(t.team == 0 ? 0x8833E5FF : 0x88FF5252, Math.max(2f, cell * 0.09f));
            c.drawOval(new RectF(rcx - rw, rcy - rh, rcx + rw, rcy + rh), p);
            line(c, rcx, fy(f, t.y) - cell * 1.6f, fx(f, t.target47.x), fy(f, t.target47.y),
                    t.team == 0 ? 0x6633E5FF : 0x66FF5252, Math.max(1.5f, cell * 0.07f));
        }
        // towers, then units sorted by y, projectiles, effects
        for (Tower t : towers) drawTower(c, f, t, cell, u, now);
        List<Unit> sorted = new ArrayList<>(units);
        sorted.sort((a, b) -> Float.compare(a.y, b.y));
        for (Unit un : sorted) if (un.alive) drawUnit(c, f, un, cell, u, now);
        for (Proj pr : projs) {
            // 47 traînée du projectile (segments de plus en plus transparents)
            for (int i47 = 4; i47 >= 1; i47--) {
                float tx47 = pr.x - pr.vx47 * i47 * 0.42f, ty47 = pr.y - pr.vy47 * i47 * 0.42f;
                int al47 = 150 - i47 * 30;
                circle(c, fx(f, tx47), fy(f, ty47), cell * (0.30f - i47 * 0.045f),
                        (al47 << 24) | (pr.color & 0xFFFFFF));
            }
            circle(c, fx(f, pr.x), fy(f, pr.y), cell * 0.30f, pr.color);
            circle(c, fx(f, pr.x), fy(f, pr.y), cell * 0.15f, 0xFFFFFFFF);
        }
        for (Fx e : fxs) {
            float frac = clamp(e.ttl / e.max, 0f, 1f);
            int alpha = (int) (200 * frac);
            circleOutline(c, fx(f, e.x), fy(f, e.y), e.r * cell * (1.6f - frac * 0.6f),
                    (alpha << 24) | (e.color & 0xFFFFFF), Math.max(2f, cell * 0.18f));
            if (e.text != null)
                text(c, e.text, fx(f, e.x), fy(f, e.y) - cell * (1.6f - frac),
                        u * 0.05f, e.color, Paint.Align.CENTER, true);
        }
        // message
        float mx = w / 2f + (shake > 0f ? (float) Math.sin(now * 0.09f) * u * 0.012f * shake : 0f);
        text(c, message, mx, h * 0.798f, u * 0.040f, 0xFFFFFFFF, Paint.Align.CENTER, true);
    }

    // 47 tours pseudo-3D isométriques détaillées, posées au sol (Canvas) :
    // fondation/socle, ombre de contact, face avant + face latérale ombrée,
    // créneaux, toit conique (princesse) ou cristal (roi), porte, fenêtres,
    // bannière d'équipe, dégâts visibles par paliers HP.
    private void poly47(Canvas c, float[] xs, float[] ys, int color) {
        Path path = new Path();
        path.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) path.lineTo(xs[i], ys[i]);
        path.close(); fill(color); c.drawPath(path, p);
    }
    private void polyOutline47(Canvas c, float[] xs, float[] ys, int color, float width) {
        Path path = new Path();
        path.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) path.lineTo(xs[i], ys[i]);
        path.close(); stroke(color, width); c.drawPath(path, p);
    }
    private void drawTower(Canvas c, RectF f, Tower t, float cell, float u, long now) {
        float cx = fx(f, t.x), cy = fy(f, t.y);
        float tw = cell * (t.king ? 3.3f : 2.6f), th = cell * (t.king ? 3.9f : 3.3f);
        int teamColor = t.team == 0 ? 0xFF1E88E5 : 0xFFE53935;
        int teamDark = t.team == 0 ? 0xFF0D47A1 : 0xFFB71C1C;
        float ground = cy + th * 0.50f;              // ligne de sol de la tour
        float dx = tw * 0.24f, dy = th * 0.13f;      // décalage isométrique
        float x0 = cx - tw / 2f - dx / 2f;           // bord gauche face avant
        float x1 = x0 + tw;                          // bord droit face avant
        float topY = ground - th;                    // haut du corps
        // ombre de contact au sol (deux couches, la tour touche le sol)
        fill(0x38000000);
        c.drawOval(new RectF(x0 - cell * 0.35f, ground - cell * 0.28f,
                x1 + dx + cell * 0.35f, ground + cell * 0.42f), p);
        fill(0x44000000);
        c.drawOval(new RectF(x0 - cell * 0.10f, ground - cell * 0.16f,
                x1 + dx + cell * 0.10f, ground + cell * 0.26f), p);
        if (!t.alive) { // ruines posées sur la fondation + couronne
            poly47(c, new float[]{x0 - cell * 0.2f, x1 + cell * 0.2f, x1 + dx + cell * 0.2f, x0 + dx - cell * 0.2f},
                    new float[]{ground - cell * 0.35f, ground - cell * 0.35f, ground - cell * 0.35f - dy, ground - cell * 0.35f - dy},
                    0xFF90A4AE);
            rr(c, new RectF(x0, ground - cell * 0.75f, x1, ground), cell * 0.25f, 0xFF78909C);
            rrOutline(c, new RectF(x0, ground - cell * 0.75f, x1, ground), cell * 0.25f,
                    0xFF37474F, Math.max(2f, cell * 0.10f));
            for (int i = 0; i < 5; i++) { // gravats
                float gx = x0 + tw * (0.12f + i * 0.19f);
                poly47(c, new float[]{gx, gx + cell * 0.55f, gx + cell * 0.28f},
                        new float[]{ground - cell * 0.55f, ground - cell * 0.55f,
                                ground - cell * (0.95f + (i % 3) * 0.28f)}, 0xFF607D8B);
            }
            crown(c, cx, ground - cell * 1.75f, cell * 0.75f, 0xFFFFD54F);
            return;
        }
        float frac = clamp(t.hp / Math.max(1f, t.maxHp), 0f, 1f);
        // 50 tour IA détourée (roi/princesse), dégâts = assombrissement,
        // bannière d'équipe + PV par-dessus ; repli géométrique si absent.
        Bitmap tower50 = t.king ? arenaKing50 : arenaTower50;
        if (tower50 != null) {
            float bh = th * 1.28f, bw = bh * 256f / 320f;
            p.setShader(null); p.setAlpha(255);
            float dmg50 = 0.5f + 0.5f * frac;
            if (t.flash > 0f) dmg50 = 1.25f;
            float[] m50 = {dmg50, 0, 0, 0, 0, 0, dmg50, 0, 0, 0,
                    0, 0, dmg50, 0, 0, 0, 0, 0, 1, 0};
            p.setColorFilter(new android.graphics.ColorMatrixColorFilter(m50));
            c.drawBitmap(tower50, null, new RectF(cx - bw / 2f,
                    ground - bh * 308f / 320f, cx + bw / 2f,
                    ground + bh * 12f / 320f), p);
            p.setColorFilter(null);
            // Bannière d'équipe lisible sur la tour IA.
            fill(teamColor);
            c.drawRect(new RectF(cx - tw * 0.20f, ground - bh * 0.62f,
                    cx + tw * 0.20f, ground - bh * 0.44f), p);
            if (t.king) crown(c, cx, ground - bh * 0.53f, cell * 0.42f, 0xFFFFD54F);
            else text(c, "★", cx, ground - bh * 0.47f, cell * 0.8f,
                    0xFFFFFFFF, Paint.Align.CENTER, true);
            if (!t.active && t.king)
                text(c, "Zzz", cx + tw * 0.55f, ground - bh * 0.85f, cell * 0.55f,
                        0xFFBBDEFB, Paint.Align.CENTER, true);
            hpBar(c, cx, ground + cell * 0.30f, tw * 1.05f, frac, teamColor, u);
            text(c, String.valueOf((int) Math.ceil(t.hp)), cx,
                    ground + cell * 0.30f - cell * 0.12f,
                    u * 0.034f, 0xFFFFFFFF, Paint.Align.CENTER, true);
            return;
        }
        // ---- fondation / socle en pierre (dalle iso + marche avant)
        float fndH = cell * 0.42f;
        poly47(c, new float[]{x1 - cell * 0.18f, x1 + dx + cell * 0.18f, x1 + dx + cell * 0.18f, x1 - cell * 0.18f},
                new float[]{ground, ground - dy, ground - dy - fndH, ground - fndH}, 0xFF78909C); // côté socle
        rr(c, new RectF(x0 - cell * 0.18f, ground - fndH, x1 + cell * 0.18f, ground),
                cell * 0.12f, 0xFF90A4AE); // face socle
        poly47(c, new float[]{x0 - cell * 0.18f, x1 + cell * 0.18f, x1 + dx + cell * 0.18f, x0 + dx - cell * 0.18f},
                new float[]{ground - fndH, ground - fndH, ground - fndH - dy, ground - fndH - dy},
                0xFFB0BEC5); // dessus socle
        rrOutline(c, new RectF(x0 - cell * 0.18f, ground - fndH, x1 + cell * 0.18f, ground),
                cell * 0.12f, 0xFF37474F, Math.max(2f, cell * 0.09f));
        // ---- corps : face latérale ombrée puis face avant
        float bodyBot = ground - fndH, bodyTop = topY + cell * 0.55f;
        poly47(c, new float[]{x1, x1 + dx, x1 + dx, x1},
                new float[]{bodyBot, bodyBot - dy, bodyTop - dy, bodyTop},
                t.flash > 0f ? 0xFFFFCC80 : 0xFFB0BEC5);
        polyOutline47(c, new float[]{x1, x1 + dx, x1 + dx, x1},
                new float[]{bodyBot, bodyBot - dy, bodyTop - dy, bodyTop},
                0xFF37474F, Math.max(2f, cell * 0.10f));
        RectF body = new RectF(x0, bodyTop, x1, bodyBot);
        rr(c, body, cell * 0.16f, t.flash > 0f ? 0xFFFFECB3 : 0xFFECEFF1);
        rrOutline(c, body, cell * 0.16f, 0xFF37474F, Math.max(2.5f, cell * 0.12f));
        // assises de pierre (avant + côté)
        for (int i = 1; i < 5; i++) {
            float yy = bodyTop + (bodyBot - bodyTop) * i / 5f;
            line(c, x0 + cell * 0.15f, yy, x1 - cell * 0.15f, yy, 0xFFB0BEC5, Math.max(1.5f, cell * 0.07f));
            line(c, x1, yy, x1 + dx, yy - dy, 0xFF90A4AE, Math.max(1.5f, cell * 0.07f));
            float jx = x0 + tw * (i % 2 == 0 ? 0.33f : 0.66f);
            line(c, jx, yy, jx, yy + (bodyBot - bodyTop) / 5f, 0xFFCFD8DC, Math.max(1.5f, cell * 0.06f));
        }
        // pierres d'angle
        for (int i = 0; i < 4; i++) {
            float yy = bodyTop + (bodyBot - bodyTop) * i / 4f;
            rr(c, new RectF(x0, yy, x0 + cell * 0.34f, yy + (bodyBot - bodyTop) / 4f - 2f), cell * 0.06f, 0xFFCFD8DC);
            rr(c, new RectF(x1 - cell * 0.34f, yy, x1, yy + (bodyBot - bodyTop) / 4f - 2f), cell * 0.06f, 0xFFCFD8DC);
        }
        // ---- plateforme sommitale iso + créneaux avant et latéraux
        poly47(c, new float[]{x0 - cell * 0.14f, x1 + cell * 0.14f, x1 + dx + cell * 0.14f, x0 + dx - cell * 0.14f},
                new float[]{bodyTop, bodyTop, bodyTop - dy, bodyTop - dy}, 0xFFCFD8DC);
        polyOutline47(c, new float[]{x0 - cell * 0.14f, x1 + cell * 0.14f, x1 + dx + cell * 0.14f, x0 + dx - cell * 0.14f},
                new float[]{bodyTop, bodyTop, bodyTop - dy, bodyTop - dy}, 0xFF37474F, Math.max(2f, cell * 0.09f));
        int merlons = t.king ? 5 : 4;
        for (int i = 0; i < merlons; i++) {
            if (frac < 0.25f && i == merlons - 1) continue; // créneau cassé quand très abîmée
            float bx = x0 + tw * i / merlons;
            RectF m = new RectF(bx + cell * 0.07f, bodyTop - cell * 0.52f,
                    bx + tw / merlons - cell * 0.07f, bodyTop + cell * 0.06f);
            rr(c, m, cell * 0.10f, 0xFFECEFF1);
            rrOutline(c, m, cell * 0.10f, 0xFF37474F, Math.max(2f, cell * 0.08f));
        }
        for (int i = 0; i < 2; i++) { // créneaux du côté iso
            float t0 = i / 2f, t1 = (i + 0.72f) / 2f;
            poly47(c, new float[]{x1 + dx * t0, x1 + dx * t1, x1 + dx * t1, x1 + dx * t0},
                    new float[]{bodyTop - dy * t0, bodyTop - dy * t1,
                            bodyTop - dy * t1 - cell * 0.52f, bodyTop - dy * t0 - cell * 0.52f}, 0xFFB0BEC5);
        }
        // ---- toit / cristal selon roi ou princesse
        float roofBase = bodyTop - cell * 0.45f;
        if (t.king) {
            // socle du cristal + cristal flottant qui pulse (dimé et fissuré si abîmé)
            float ccx = cx + dx / 4f, ccy = roofBase - cell * (0.82f + 0.08f * (float) Math.sin(now * 0.004f));
            float cr = cell * 0.78f;
            fill(0x3329B6F6); c.drawCircle(ccx, ccy, cr * 1.45f, p);
            poly47(c, new float[]{ccx, ccx + cr * 0.62f, ccx, ccx - cr * 0.62f},
                    new float[]{ccy - cr, ccy, ccy + cr, ccy},
                    frac < 0.25f ? 0xFF78909C : teamColor);
            poly47(c, new float[]{ccx, ccx + cr * 0.62f, ccx, ccx},
                    new float[]{ccy - cr, ccy, ccy + cr, ccy}, teamDark); // facette ombrée
            polyOutline47(c, new float[]{ccx, ccx + cr * 0.62f, ccx, ccx - cr * 0.62f},
                    new float[]{ccy - cr, ccy, ccy + cr, ccy}, 0xFF263238, Math.max(2f, cell * 0.09f));
            circle(c, ccx - cr * 0.18f, ccy - cr * 0.35f, cr * 0.14f, 0xCCFFFFFF);
            if (frac < 0.5f) { // fissure du cristal
                line(c, ccx - cr * 0.3f, ccy - cr * 0.6f, ccx + cr * 0.1f, ccy, 0xFF263238, Math.max(1.5f, cell * 0.07f));
                line(c, ccx + cr * 0.1f, ccy, ccx - cr * 0.15f, ccy + cr * 0.55f, 0xFF263238, Math.max(1.5f, cell * 0.07f));
            }
            crown(c, ccx, ccy - cr - cell * 0.42f, cell * 0.50f, 0xFFFFD54F);
            if (!t.active) text(c, "Zzz", x1 + dx + cell * 0.55f, roofBase - cell * 0.9f, cell * 0.55f,
                    0xFFBBDEFB, Paint.Align.CENTER, true);
        } else {
            // toit conique aux couleurs d'équipe, tuiles, faîte et fanion
            float apexX = cx + dx / 4f, apexY = roofBase - cell * 1.02f;
            if (frac < 0.25f) apexX += cell * 0.30f; // toit cassé/penché
            poly47(c, new float[]{x0 - cell * 0.22f, cx + dx / 4f, apexX},
                    new float[]{roofBase, roofBase, apexY}, teamColor);
            poly47(c, new float[]{cx + dx / 4f, x1 + dx + cell * 0.10f, apexX},
                    new float[]{roofBase, roofBase - dy, apexY}, teamDark);
            polyOutline47(c, new float[]{x0 - cell * 0.22f, x1 + dx + cell * 0.10f, apexX},
                    new float[]{roofBase, roofBase - dy, apexY}, 0xFF263238, Math.max(2f, cell * 0.09f));
            for (int i = 1; i < 3; i++) { // rangs de tuiles
                float tt = i / 3f;
                line(c, x0 - cell * 0.22f + (apexX - x0) * tt, roofBase + (apexY - roofBase) * tt,
                        x1 + dx + cell * 0.10f + (apexX - x1 - dx) * tt,
                        roofBase - dy + (apexY - roofBase + dy) * tt,
                        0x55000000, Math.max(1.5f, cell * 0.07f));
            }
            if (frac < 0.25f) // brèche dans le toit
                poly47(c, new float[]{cx - cell * 0.5f, cx + cell * 0.15f, cx - cell * 0.2f},
                        new float[]{roofBase - cell * 0.15f, roofBase - cell * 0.15f, roofBase - cell * 0.75f},
                        0xFF37474F);
            line(c, apexX, apexY, apexX, apexY - cell * 0.62f, 0xFF4E342E, Math.max(2.5f, cell * 0.10f));
            float wave = (float) Math.sin(now * 0.008f + t.x) * cell * 0.10f;
            poly47(c, new float[]{apexX, apexX + cell * 0.78f, apexX},
                    new float[]{apexY - cell * 0.62f, apexY - cell * 0.38f + wave, apexY - cell * 0.14f},
                    0xFFFFD54F);
        }
        // ---- porte voûtée + fenêtres éclairées
        float doorW = tw * 0.34f, doorH = th * 0.34f;
        RectF door = new RectF(cx - doorW / 2f, bodyBot - doorH, cx + doorW / 2f, bodyBot);
        rr(c, door, doorW * 0.45f, 0xFF5D4037);
        rrOutline(c, door, doorW * 0.45f, 0xFF3E2723, Math.max(2f, cell * 0.09f));
        line(c, cx, door.top + cell * 0.15f, cx, door.bottom, 0xFF3E2723, Math.max(2f, cell * 0.08f));
        circle(c, cx - doorW * 0.14f, door.centerY(), cell * 0.09f, 0xFFFFD54F);
        circle(c, cx + doorW * 0.14f, door.centerY(), cell * 0.09f, 0xFFFFD54F);
        for (float wx : new float[]{x0 + tw * 0.16f, x0 + tw * 0.84f}) {
            RectF win = new RectF(wx - cell * 0.30f, bodyTop + th * 0.20f,
                    wx + cell * 0.30f, bodyTop + th * 0.20f + cell * 0.78f);
            rr(c, win, cell * 0.22f, frac < 0.4f ? 0xFF546E7A : 0xFFFFE082);
            rrOutline(c, win, cell * 0.22f, 0xFF37474F, Math.max(2f, cell * 0.08f));
            line(c, wx, win.top, wx, win.bottom, 0xFF37474F, Math.max(1.5f, cell * 0.06f));
            line(c, win.left, win.centerY(), win.right, win.centerY(), 0xFF37474F, Math.max(1.5f, cell * 0.06f));
        }
        // fenêtre latérale iso
        poly47(c, new float[]{x1 + dx * 0.30f, x1 + dx * 0.72f, x1 + dx * 0.72f, x1 + dx * 0.30f},
                new float[]{bodyTop + th * 0.24f - dy * 0.3f, bodyTop + th * 0.24f - dy * 0.72f,
                        bodyTop + th * 0.24f - dy * 0.72f + cell * 0.72f,
                        bodyTop + th * 0.24f - dy * 0.3f + cell * 0.72f},
                frac < 0.4f ? 0xFF546E7A : 0xFFFFECB3);
        // ---- bannière d'équipe à pointe, emblème
        float banW = tw * 0.36f, banTop = bodyTop + cell * 0.10f, banH = th * 0.25f;
        poly47(c, new float[]{cx - banW / 2f, cx + banW / 2f, cx + banW / 2f, cx, cx - banW / 2f},
                new float[]{banTop, banTop, banTop + banH, banTop + banH + cell * 0.42f, banTop + banH},
                teamColor);
        polyOutline47(c, new float[]{cx - banW / 2f, cx + banW / 2f, cx + banW / 2f, cx, cx - banW / 2f},
                new float[]{banTop, banTop, banTop + banH, banTop + banH + cell * 0.42f, banTop + banH},
                0xFF263238, Math.max(2f, cell * 0.08f));
        line(c, cx - banW / 2f - cell * 0.12f, banTop, cx + banW / 2f + cell * 0.12f, banTop,
                0xFF4E342E, Math.max(2.5f, cell * 0.11f));
        if (t.king) crown(c, cx, banTop + banH * 0.48f, cell * 0.42f, 0xFFFFD54F);
        else text(c, "★", cx, banTop + banH * 0.72f, cell * 0.85f, 0xFFFFFFFF, Paint.Align.CENTER, true);
        // ---- dégâts visibles par paliers HP : fissures puis fumée
        if (frac < 0.66f) {
            stroke(0xFF455A64, Math.max(1.5f, cell * 0.08f));
            Path crack = new Path();
            crack.moveTo(x0 + tw * 0.18f, bodyTop + th * 0.12f);
            crack.lineTo(x0 + tw * 0.30f, bodyTop + th * 0.30f);
            crack.lineTo(x0 + tw * 0.22f, bodyTop + th * 0.48f);
            crack.lineTo(x0 + tw * 0.36f, bodyTop + th * 0.62f);
            c.drawPath(crack, p);
        }
        if (frac < 0.40f) {
            stroke(0xFF37474F, Math.max(2f, cell * 0.10f));
            Path crack2 = new Path();
            crack2.moveTo(x1 - tw * 0.14f, bodyTop + th * 0.08f);
            crack2.lineTo(x1 - tw * 0.30f, bodyTop + th * 0.34f);
            crack2.lineTo(x1 - tw * 0.18f, bodyTop + th * 0.58f);
            crack2.lineTo(x1 - tw * 0.34f, bodyTop + th * 0.78f);
            c.drawPath(crack2, p);
            // fumée animée qui monte du sommet
            for (int i = 0; i < 4; i++) {
                float ph = ((now * 0.00045f) + i * 0.25f + t.x * 0.07f) % 1f;
                float sxp = cx + dx / 4f + (float) Math.sin(ph * 9f + i) * cell * 0.35f;
                float syp = roofBase - cell * 0.6f - ph * cell * 2.0f;
                fill(Color.argb((int) (120 * (1f - ph)), 69, 90, 100));
                c.drawCircle(sxp, syp, cell * (0.28f + ph * 0.45f), p);
            }
        }
        // PV
        hpBar(c, cx + dx / 4f, ground + cell * 0.30f, tw * 1.05f, frac, teamColor, u);
        text(c, String.valueOf((int) Math.ceil(t.hp)), cx + dx / 4f, ground + cell * 0.30f - cell * 0.12f,
                u * 0.034f, 0xFFFFFFFF, Paint.Align.CENTER, true);
    }

    private void drawUnit(Canvas c, RectF f, Unit un, float cell, float u, long now) {
        Card card = DECK[un.card];
        float bob = (float) Math.abs(Math.sin(un.phase)) * cell * 0.16f;
        float flyLift = card.flying ? cell * 0.85f + (float) Math.sin(now * 0.006f + un.phase) * cell * 0.12f : 0f;
        float cx = fx(f, un.x), cy = fy(f, un.y) - bob - flyLift;
        float r = cell * (card.hero ? 0.85f : un.card == 5 || un.card == 0 ? 0.80f : 0.58f);
        int teamColor = un.team == 0 ? 0xFF29B6F6 : 0xFFEF5350;
        // 47 ombre de contact au sol (le pet touche le sol, pas flottant) + anneau d'équipe
        float groundY47 = fy(f, un.y) + r * 0.78f;
        float shW47 = card.flying ? r * 0.62f : r * 0.92f;
        fill(card.flying ? 0x2A000000 : 0x55000000);
        c.drawOval(new RectF(cx - shW47, groundY47 - r * 0.20f, cx + shW47, groundY47 + r * 0.20f), p);
        fill(0x33000000);
        c.drawOval(new RectF(cx - shW47 * 0.6f, groundY47 - r * 0.12f, cx + shW47 * 0.6f, groundY47 + r * 0.12f), p);
        if (!card.flying) { // empreintes alternées au sol
            float step47 = (float) Math.sin(un.phase) * r * 0.45f;
            fill(0x38000000);
            c.drawOval(new RectF(cx - r * 0.42f - r * 0.20f, groundY47 + step47 * 0.35f - r * 0.10f,
                    cx - r * 0.42f + r * 0.20f, groundY47 + step47 * 0.35f + r * 0.10f), p);
            c.drawOval(new RectF(cx + r * 0.42f - r * 0.20f, groundY47 - step47 * 0.35f - r * 0.10f,
                    cx + r * 0.42f + r * 0.20f, groundY47 - step47 * 0.35f + r * 0.10f), p);
        }
        circleOutline(c, cx, groundY47, r * 0.85f, teamColor, Math.max(2.5f, cell * 0.14f));
        Bitmap petSprite = un.team == 0 && owned45(un.card)
                ? sprite(ownedSprites45, un.card)
                : un.team == 0 && freeSlot48(un.card) ? null
                : sprite(petSprites, un.card * 4 + (un.team == 0 ? 1 : 17));
        if (petSprite == null && un.team == 0 && freeSlot48(un.card)) {
            text(c, "🥚", cx, cy + r * 0.9f, r * 2.2f, 0xFFFFD54F,
                    Paint.Align.CENTER, true);
            hpBar(c, cx, cy - r * 1.75f, r * 2.1f, un.hp / un.maxHp, teamColor, u);
            return;
        }
        if (petSprite != null) {
            drawSprite(c, petSprite, cx, cy, r * 3.1f, un.team != 0);
            if (un.stun > 0f) text(c, "★ ★", cx, cy - r * 1.8f, u * 0.04f, 0xFF29B6F6, Paint.Align.CENTER, true);
            hpBar(c, cx, cy - r * 1.75f, r * 2.1f, un.hp / un.maxHp, teamColor, u);
            return;
        }
        // wings / ears / horns by variant
        int variant = un.card % 4;
        if (card.flying) {
            float flap = (float) Math.sin(now * 0.02f + un.phase) * r * 0.35f;
            fill(0xCCFFFFFF);
            Path wl = new Path();
            wl.moveTo(cx - r * 0.5f, cy); wl.lineTo(cx - r * 1.7f, cy - r * 0.7f - flap);
            wl.lineTo(cx - r * 1.2f, cy + r * 0.35f); wl.close(); c.drawPath(wl, p);
            Path wr = new Path();
            wr.moveTo(cx + r * 0.5f, cy); wr.lineTo(cx + r * 1.7f, cy - r * 0.7f - flap);
            wr.lineTo(cx + r * 1.2f, cy + r * 0.35f); wr.close(); c.drawPath(wr, p);
        } else if (variant == 1) { // horns
            fill(0xFFFFECB3);
            Path hl = new Path();
            hl.moveTo(cx - r * 0.75f, cy - r * 0.55f); hl.lineTo(cx - r * 1.15f, cy - r * 1.25f);
            hl.lineTo(cx - r * 0.25f, cy - r * 0.85f); hl.close(); c.drawPath(hl, p);
            Path hr = new Path();
            hr.moveTo(cx + r * 0.75f, cy - r * 0.55f); hr.lineTo(cx + r * 1.15f, cy - r * 1.25f);
            hr.lineTo(cx + r * 0.25f, cy - r * 0.85f); hr.close(); c.drawPath(hr, p);
        } else if (variant == 2) { // ears
            fill(card.color);
            Path el = new Path();
            el.moveTo(cx - r * 0.8f, cy - r * 0.4f); el.lineTo(cx - r * 0.85f, cy - r * 1.3f);
            el.lineTo(cx - r * 0.15f, cy - r * 0.8f); el.close(); c.drawPath(el, p);
            Path er = new Path();
            er.moveTo(cx + r * 0.8f, cy - r * 0.4f); er.lineTo(cx + r * 0.85f, cy - r * 1.3f);
            er.lineTo(cx + r * 0.15f, cy - r * 0.8f); er.close(); c.drawPath(er, p);
        }
        // body + belly
        circle(c, cx, cy, r, un.stun > 0f ? 0xFF90CAF9 : card.color);
        circleOutline(c, cx, cy, r, 0xFF263238, Math.max(2.5f, cell * 0.13f));
        fill(0x66FFFFFF);
        c.drawOval(new RectF(cx - r * 0.5f, cy + r * 0.05f, cx + r * 0.5f, cy + r * 0.85f), p);
        // eyes (anime)
        float look = un.team == 0 ? -1f : 1f;
        circle(c, cx - r * 0.34f, cy - r * 0.18f, r * 0.20f, 0xFFFFFFFF);
        circle(c, cx + r * 0.34f, cy - r * 0.18f, r * 0.20f, 0xFFFFFFFF);
        circle(c, cx - r * 0.34f, cy - r * 0.18f + look * r * 0.06f, r * 0.11f, 0xFF263238);
        circle(c, cx + r * 0.34f, cy - r * 0.18f + look * r * 0.06f, r * 0.11f, 0xFF263238);
        circle(c, cx - r * 0.30f, cy - r * 0.26f, r * 0.045f, 0xFFFFFFFF);
        circle(c, cx + r * 0.38f, cy - r * 0.26f, r * 0.045f, 0xFFFFFFFF);
        // mouth + cheeks
        stroke(0xFF263238, Math.max(2f, cell * 0.09f));
        c.drawArc(new RectF(cx - r * 0.28f, cy + r * 0.05f, cx + r * 0.28f, cy + r * 0.55f),
                15f, 150f, false, p);
        circle(c, cx - r * 0.62f, cy + r * 0.22f, r * 0.16f, 0x66FF8A80);
        circle(c, cx + r * 0.62f, cy + r * 0.22f, r * 0.16f, 0x66FF8A80);
        if (card.hero) crown(c, cx, cy - r * 1.05f, r * 0.55f, 0xFFFFD54F);
        if (un.stun > 0f)
            text(c, "★ ★", cx, cy - r * 1.35f, u * 0.04f, 0xFF29B6F6, Paint.Align.CENTER, true);
        hpBar(c, cx, cy - r * 1.45f, r * 2.1f, un.hp / un.maxHp, teamColor, u);
    }

    private void drawElixir(Canvas c, float w, float h, float u) {
        RectF bar = new RectF(w * 0.155f, h * 0.806f, w * 0.985f, h * 0.838f);
        rr(c, bar, u * 0.016f, 0xFF37474F);
        float seg = bar.width() / 10f;
        for (int i = 0; i < 10; i++) {
            float frac = clamp(elixir - i, 0f, 1f);
            RectF s = new RectF(bar.left + i * seg + 2f, bar.top + 2f,
                    bar.left + (i + 1) * seg - 2f, bar.bottom - 2f);
            rr(c, s, u * 0.010f, 0xFF546E7A);
            if (frac > 0f)
                rr(c, new RectF(s.left, s.top, s.left + s.width() * frac, s.bottom),
                        u * 0.010f, 0xFFEC407A);
        }
        rrOutline(c, bar, u * 0.016f, 0xFF263238, Math.max(2f, u * 0.007f));
        // drop + count
        circle(c, w * 0.075f, h * 0.822f, u * 0.034f, 0xFFEC407A);
        circleOutline(c, w * 0.075f, h * 0.822f, u * 0.034f, 0xFF880E4F, Math.max(2f, u * 0.007f));
        text(c, String.valueOf((int) elixir), w * 0.075f, h * 0.822f + u * 0.020f,
                u * 0.05f, 0xFFFFFFFF, Paint.Align.CENTER, true);
    }

    private void drawHand(Canvas c, float w, float h, float u, long now) {
        // next card
        RectF nr = cardRect(-1, w, h);
        drawCard(c, nr, DECK[queue.get(4)], u, false, true, now);
        text(c, "SUIVANTE", nr.centerX(), nr.top - h * 0.006f, u * 0.030f,
                0xFFCE93D8, Paint.Align.CENTER, true);
        for (int i = 0; i < 4; i++) {
            RectF r = cardRect(i, w, h);
            if (i == selected) r.offset(0f, -h * 0.018f);
            drawCard(c, r, DECK[queue.get(i)], u, i == selected, false, now);
        }
    }

    private void drawCard(Canvas c, RectF r, Card card, float u, boolean sel,
                          boolean mini, long now) {
        boolean afford = mini || elixir >= card.cost;
        float rad = u * 0.028f;
        if (sel) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(now * 0.012f);
            rr(c, new RectF(r.left - u * 0.012f, r.top - u * 0.012f,
                    r.right + u * 0.012f, r.bottom + u * 0.012f), rad,
                    Color.argb(120 + (int) (100 * pulse), 255, 213, 79));
        }
        rr(c, r, rad, afford ? 0xFFFFF8E1 : 0xFFB0BEC5);
        rrOutline(c, r, rad, sel ? 0xFFFF8F00 : 0xFF263238, Math.max(2.5f, u * 0.009f));
        // art window
        RectF art = new RectF(r.left + r.width() * 0.07f, r.top + r.height() * 0.06f,
                r.right - r.width() * 0.07f, r.top + r.height() * 0.62f);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, art.top, 0, art.bottom,
                card.color, 0xFF263238, Shader.TileMode.CLAMP));
        c.drawRoundRect(art, rad * 0.7f, rad * 0.7f, p);
        p.setShader(null);
        int deckIdx = 0; for (int i = 0; i < DECK.length; i++) if (DECK[i] == card) deckIdx = i;
        Bitmap cardSprite = owned45(deckIdx) ? sprite(ownedSprites45, deckIdx)
                : freeSlot48(deckIdx) ? null : sprite(cardSprites, deckIdx * 2);
        if (cardSprite != null) {
            c.save(); c.clipRect(art);
            drawSprite(c, cardSprite, art.centerX(), art.centerY(), Math.min(art.width(), art.height()) * 1.08f, false); // 47 ratio fixe, jamais étirée ni coupée
            c.restore();
        }
        float cx = art.centerX(), cy = art.centerY();
        float cr = Math.min(art.width(), art.height()) * 0.34f;
        if (card.spell) {
            text(c, card.freeze ? "❄" : "✸", cx, cy + cr * 0.75f, cr * 1.9f,
                    0xFFFFFFFF, Paint.Align.CENTER, true);
        } else if (freeSlot48(deckIdx)) {
            text(c, "🥚", cx, cy + cr * 0.75f, cr * 1.9f,
                    0xFFFFFFFF, Paint.Align.CENTER, true);
        } else {
            int n = Math.min(card.count, 4);
            for (int i = 0; i < n; i++) {
                float ox = n == 1 ? 0f : (i - (n - 1) / 2f) * cr * 0.95f;
                float oy = n > 2 && i % 2 == 1 ? cr * 0.45f : 0f;
                circle(c, cx + ox, cy + oy, cr * 0.72f, card.color);
                circleOutline(c, cx + ox, cy + oy, cr * 0.72f, 0xFF263238, Math.max(2f, u * 0.006f));
                circle(c, cx + ox - cr * 0.24f, cy + oy - cr * 0.14f, cr * 0.13f, 0xFFFFFFFF);
                circle(c, cx + ox + cr * 0.24f, cy + oy - cr * 0.14f, cr * 0.13f, 0xFFFFFFFF);
                circle(c, cx + ox - cr * 0.24f, cy + oy - cr * 0.14f, cr * 0.07f, 0xFF263238);
                circle(c, cx + ox + cr * 0.24f, cy + oy - cr * 0.14f, cr * 0.07f, 0xFF263238);
            }
            if (card.hero) crown(c, cx, cy - cr * 1.05f, cr * 0.5f, 0xFFFFD54F);
        }
        if (!afford) rr(c, r, rad, 0x66555F66);
        // cost drop
        float dr = u * (mini ? 0.030f : 0.040f);
        circle(c, r.left + dr * 0.9f, r.top + dr * 0.9f, dr, 0xFFEC407A);
        circleOutline(c, r.left + dr * 0.9f, r.top + dr * 0.9f, dr, 0xFF880E4F, Math.max(2f, u * 0.007f));
        text(c, String.valueOf(card.cost), r.left + dr * 0.9f, r.top + dr * 0.9f + dr * 0.55f,
                dr * 1.25f, 0xFFFFFFFF, Paint.Align.CENTER, true);
        // name + kind
        float nameSize = u * (mini ? 0.026f : 0.034f);
        String cardName47 = owned45(deckIdx) || freeSlot48(deckIdx)
                ? ownedName45(deckIdx) : card.name;
        p.setTextSize(nameSize); p.setTypeface(Typeface.DEFAULT_BOLD);
        while (nameSize > u * 0.018f && p.measureText(cardName47) > r.width() * 0.92f) {
            nameSize *= 0.92f; p.setTextSize(nameSize);
        }
        text(c, cardName47,
                r.centerX(), r.top + r.height() * 0.78f, nameSize,
                0xFF263238, Paint.Align.CENTER, true);
        text(c, owned45(deckIdx)
                        ? "Ton pet Niv." + (deckIdx < ownedLevel45.length ? ownedLevel45[deckIdx] : 1)
                        + " stade " + ((deckIdx < ownedStage45.length ? ownedStage45[deckIdx] : 0) + 1)
                        + (ownedElementName48(deckIdx).isEmpty() ? ""
                                : " • " + ownedElementName48(deckIdx))
                        : freeSlot48(deckIdx) ? "Ajoute un de tes pets (Équipe)"
                        : card.kind + (card.count > 1 ? " ×" + card.count : ""), r.centerX(),
                r.top + r.height() * 0.93f, u * (mini ? 0.024f : 0.030f),
                0xFF6A1B9A, Paint.Align.CENTER, true);
    }

    private void drawEndOverlay(Canvas c, float w, float h, float u, long now) {
        fill(0xB3101026); c.drawRect(0, 0, w, h, p);
        RectF panel = new RectF(w * 0.08f, h * 0.16f, w * 0.92f, h * 0.88f);
        rr(c, panel, u * 0.05f, 0xFFFFF8E1);
        rrOutline(c, panel, u * 0.05f, 0xFF6A1B9A, Math.max(3f, u * 0.012f));
        boolean win = playerCrowns > enemyCrowns;
        text(c, win ? "VICTOIRE !" : playerCrowns == enemyCrowns ? "MATCH NUL" : "DÉFAITE",
                w / 2f, h * 0.255f, u * 0.105f, win ? 0xFFFF8F00 : 0xFF546E7A,
                Paint.Align.CENTER, true);
        for (int i = 0; i < 3; i++)
            crown(c, w / 2f + (i - 1) * u * 0.17f, h * 0.325f, u * 0.065f,
                    i < playerCrowns ? 0xFFFFD54F : 0xFFB0BEC5);
        text(c, playerCrowns + "  —  " + enemyCrowns + "   contre " + enemyName,
                w / 2f, h * 0.385f, u * 0.048f, 0xFF37474F, Paint.Align.CENTER, true);
        // chest
        float cx = w / 2f, cy = h * 0.445f, cw = u * 0.30f, ch = u * 0.20f;
        float bounce = claimed ? 0f : (float) Math.abs(Math.sin(now * 0.005f)) * u * 0.02f;
        cy -= bounce;
        rr(c, new RectF(cx - cw / 2f, cy - ch * 0.1f, cx + cw / 2f, cy + ch * 0.75f),
                u * 0.03f, chestTier >= 3 ? 0xFF8E24AA : chestTier == 2 ? 0xFFFB8C00 : 0xFF8D6E63);
        rr(c, new RectF(cx - cw / 2f, cy - ch * 0.62f, cx + cw / 2f, cy - ch * 0.05f),
                u * 0.05f, chestTier >= 3 ? 0xFFAB47BC : chestTier == 2 ? 0xFFFFB300 : 0xFFA1887F);
        rrOutline(c, new RectF(cx - cw / 2f, cy - ch * 0.62f, cx + cw / 2f, cy + ch * 0.75f),
                u * 0.04f, 0xFF263238, Math.max(3f, u * 0.010f));
        circle(c, cx, cy, u * 0.045f, 0xFFFFD54F);
        circleOutline(c, cx, cy, u * 0.045f, 0xFF5D4037, Math.max(2f, u * 0.008f));
        String chestName = chestTier >= 3 ? "Coffre Légendaire" : chestTier == 2 ? "Coffre Doré"
                : chestTier == 1 ? "Coffre d'Argent" : "Coffre de Bois";
        text(c, chestName + "   •   " + rewardGold + " or   •   bonus +" + rewardBonus,
                w / 2f, h * 0.540f, u * 0.046f, 0xFF4E342E, Paint.Align.CENTER, true);
        // 47 meilleur moment + stats de partie
        text(c, "★ Meilleur moment : " + (bestMoment47.isEmpty() ? "duel tenu jusqu'au bout" : bestMoment47),
                w / 2f, h * 0.572f, u * 0.040f, 0xFF6A1B9A, Paint.Align.CENTER, true);
        text(c, "Combos " + comboCount47 + " • déploiements " + deployments47 + " • " + difficultyName47()
                        + (modElixirDouble47 ? " • élixir x2" : "") + (modTowersStrong47 ? " • tours fortes" : ""),
                w / 2f, h * 0.592f, u * 0.036f, 0xFF78909C, Paint.Align.CENTER, false);
        button(c, endBtn(0, w, h), claimed ? "✓ RÉCUPÉRÉ" : "RÉCUPÉRER COFFRE + OR",
                0xFF43A047, u, !claimed);
        button(c, endBtn(1, w, h), "↻ REJOUER", 0xFF1E88E5, u, true);
        button(c, endBtn(2, w, h), "FERMER", 0xFF78909C, u, true);
    }

    // -------------------------------------------------------------- draw clan
    public void drawClan(Canvas c, float w, float h, long now) {
        mode = MODE_CLAN;
        tick(now);
        float u = Math.min(w, h);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF1A237E, 0xFF00695C, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p); p.setShader(null);
        int totalStars = 0;
        for (Node n : nodes) totalStars += n.stars;
        text(c, "⚔ GUERRE DE CLAN ⚔", w * 0.03f, h * 0.045f, u * 0.068f,
                0xFFFFD54F, Paint.Align.LEFT, true);
        text(c, "★ " + totalStars + " / 30    Jour de guerre : 1 j 04 h (simulé)",
                w * 0.03f, h * 0.082f, u * 0.042f, 0xFFFFFFFF, Paint.Align.LEFT, true);
        // progress
        RectF prog = new RectF(w * 0.03f, h * 0.092f, w * 0.97f, h * 0.108f);
        rr(c, prog, u * 0.010f, 0xFF37474F);
        rr(c, new RectF(prog.left, prog.top, prog.left + prog.width() * totalStars / 30f, prog.bottom),
                u * 0.010f, 0xFFFFCA28);
        RectF cb = closeBtn(w, h);
        rr(c, cb, u * 0.03f, 0xFFC62828);
        rrOutline(c, cb, u * 0.03f, 0xFF263238, Math.max(2f, u * 0.008f));
        text(c, "✕", cb.centerX(), cb.centerY() + u * 0.032f, u * 0.075f,
                0xFFFFFFFF, Paint.Align.CENTER, true);

        RectF map = clanMap(w, h);
        rr(c, map, u * 0.04f, 0xFF2E7D32);
        rrOutline(c, map, u * 0.04f, 0xFF1B5E20, Math.max(3f, u * 0.010f));
        // decorative blobs / river
        for (int i = 0; i < 14; i++) {
            float bx = map.left + map.width() * ((i * 37 % 90) + 5) / 100f;
            float by = map.top + map.height() * ((i * 53 % 90) + 5) / 100f;
            circle(c, bx, by, u * 0.045f, i % 3 == 0 ? 0xFF388E3C : 0xFF43A047);
        }
        stroke(0xFF29B6F6, u * 0.030f);
        Path river = new Path();
        river.moveTo(map.left, map.top + map.height() * 0.30f);
        river.cubicTo(map.left + map.width() * 0.35f, map.top + map.height() * 0.18f,
                map.left + map.width() * 0.60f, map.top + map.height() * 0.55f,
                map.right, map.top + map.height() * 0.42f);
        c.drawPath(river, p);
        // paths between nodes
        for (int i = 0; i + 1 < nodes.length; i++) {
            float x1 = map.left + nodes[i].x * map.width(), y1 = map.top + nodes[i].y * map.height();
            float x2 = map.left + nodes[i + 1].x * map.width(), y2 = map.top + nodes[i + 1].y * map.height();
            line(c, x1, y1, x2, y2, 0x99FFE082, Math.max(3f, u * 0.012f));
        }
        // nodes
        for (int i = 0; i < nodes.length; i++) {
            Node n = nodes[i];
            float nx = map.left + n.x * map.width(), ny = map.top + n.y * map.height();
            float r = u * 0.062f;
            if (i == clanSel) {
                float pulse = 1f + 0.12f * (float) Math.sin(now * 0.008f);
                circleOutline(c, nx, ny, r * 1.45f * pulse, 0xFFFFD54F, Math.max(3f, u * 0.012f));
            }
            fill(0x55000000);
            c.drawOval(new RectF(nx - r, ny + r * 0.55f, nx + r, ny + r * 1.05f), p);
            // mini base: walls + tower + roof
            RectF base = new RectF(nx - r * 0.85f, ny - r * 0.35f, nx + r * 0.85f, ny + r * 0.75f);
            rr(c, base, u * 0.018f, n.stars >= 3 ? 0xFFA5D6A7 : 0xFFECEFF1);
            rrOutline(c, base, u * 0.018f, 0xFF263238, Math.max(2.5f, u * 0.008f));
            Path roof = new Path();
            roof.moveTo(nx - r * 0.95f, ny - r * 0.30f);
            roof.lineTo(nx, ny - r * 1.25f);
            roof.lineTo(nx + r * 0.95f, ny - r * 0.30f);
            roof.close();
            fill(n.stars >= 3 ? 0xFF43A047 : 0xFFE53935); c.drawPath(roof, p);
            stroke(0xFF263238, Math.max(2.5f, u * 0.008f)); c.drawPath(roof, p);
            circle(c, nx, ny + r * 0.18f, r * 0.30f, 0xFFFFCCBC);
            circleOutline(c, nx, ny + r * 0.18f, r * 0.30f, 0xFF263238, Math.max(2f, u * 0.006f));
            for (int s = 0; s < 3; s++)
                text(c, "★", nx + (s - 1) * r * 0.62f, ny + r * 1.45f, u * 0.045f,
                        s < n.stars ? 0xFFFFD54F : 0xFF607D8B, Paint.Align.CENTER, true);
        }
        // selected panel
        Node sel = nodes[clanSel];
        RectF panel = new RectF(w * 0.03f, h * 0.715f, w * 0.97f, h * 0.875f);
        rr(c, panel, u * 0.035f, 0xFFFFF8E1);
        rrOutline(c, panel, u * 0.035f, 0xFF6A1B9A, Math.max(3f, u * 0.010f));
        text(c, sel.name, w * 0.06f, h * 0.758f, u * 0.058f, 0xFF263238, Paint.Align.LEFT, true);
        StringBuilder stars = new StringBuilder();
        for (int s = 0; s < 3; s++) stars.append(s < sel.stars ? "★" : "☆");
        text(c, stars.toString(), w * 0.94f, h * 0.758f, u * 0.065f, 0xFFFF8F00, Paint.Align.RIGHT, true);
        text(c, "Butin : " + sel.loot + " or    Difficulté : " + sel.diff + " / 6    "
                        + (sel.stars >= 3 ? "Base conquise !" : "Étoiles à prendre : " + (3 - sel.stars)),
                w * 0.06f, h * 0.800f, u * 0.042f, 0xFF455A64, Paint.Align.LEFT, true);
        text(c, "Scout pour voir sa défense, puis attaque en arène (IA simulée).",
                w * 0.06f, h * 0.838f, u * 0.038f, 0xFF78909C, Paint.Align.LEFT, false);
        button(c, clanBtn(0, w, h), "🔭 SCOUT", 0xFF00897B, u, true);
        button(c, clanBtn(1, w, h), "⚔ ATTAQUER", 0xFFE53935, u, true);
        button(c, clanBtn(2, w, h), "▶ REPLAY", 0xFF5E35B1, u, true);
        button(c, clanBtn(3, w, h), "FERMER", 0xFF78909C, u, true);
        if (scoutOpen) drawScout(c, w, h, u);
        if (replayOpen) drawReplay(c, w, h, u, now);
    }

    private void drawScout(Canvas c, float w, float h, float u) {
        fill(0xB3101026); c.drawRect(0, 0, w, h, p);
        RectF panel = new RectF(w * 0.07f, h * 0.14f, w * 0.93f, h * 0.89f);
        rr(c, panel, u * 0.05f, 0xFFFFF8E1);
        rrOutline(c, panel, u * 0.05f, 0xFF00897B, Math.max(3f, u * 0.012f));
        Node n = nodes[clanSel];
        text(c, "🔭 SCOUT — " + n.name, w / 2f, h * 0.215f, u * 0.062f,
                0xFF00695C, Paint.Align.CENTER, true);
        int princessHp = 2600 + n.diff * 220;
        String[] lines = {
            "Tour du Roi : " + (4200 + n.diff * 350) + " PV, se réveille si touchée",
            "Princesses : " + princessHp + " PV chacune, portée 7,6",
            "Deck probable : " + DECK[(clanSel + 1) % 8].name + ", "
                    + DECK[(clanSel + 3) % 8].name + ", " + DECK[(clanSel + 5) % 8].name,
            "Sort redouté : " + (clanSel % 2 == 0 ? "Boule de Feu" : "Gel Royal"),
            "Voie faible : " + (clanSel % 2 == 0 ? "gauche (pont ouest)" : "droite (pont est)"),
            "Élixir IA : régénération " + (n.diff >= 4 ? "rapide, défend tôt" : "normale"),
            "Butin si victoire : " + n.loot + " or + coffre",
            "Conseil : garde un sort pour sa meute, pousse après sa défense.",
        };
        for (int i = 0; i < lines.length; i++)
            text(c, "• " + lines[i], w * 0.12f, h * 0.285f + i * h * 0.058f,
                    u * 0.042f, 0xFF37474F, Paint.Align.LEFT, false);
        button(c, modalClose(w, h), "FERMER", 0xFF00897B, u, true);
    }

    private void drawReplay(Canvas c, float w, float h, float u, long now) {
        fill(0xB3101026); c.drawRect(0, 0, w, h, p);
        RectF panel = new RectF(w * 0.07f, h * 0.12f, w * 0.93f, h * 0.89f);
        rr(c, panel, u * 0.05f, 0xFF1A1A2E);
        rrOutline(c, panel, u * 0.05f, 0xFF7E57C2, Math.max(3f, u * 0.012f));
        text(c, "▶ REPLAY — dernier duel", w / 2f, h * 0.195f, u * 0.060f,
                0xFFCE93D8, Paint.Align.CENTER, true);
        List<String> lines = log.isEmpty()
                ? java.util.Arrays.asList("Aucun duel joué pour l'instant.",
                        "Attaque une base, puis reviens voir le replay !")
                : log;
        int maxLines = 11;
        int from = Math.max(0, lines.size() - maxLines);
        for (int i = from; i < lines.size(); i++)
            text(c, lines.get(i), w * 0.12f, h * 0.265f + (i - from) * h * 0.042f,
                    u * 0.040f, 0xFFEDE7F6, Paint.Align.LEFT, false);
        // fake playback progress
        float frac = Math.min(1f, (now - replayStart) / 12000f);
        RectF bar = new RectF(w * 0.12f, h * 0.755f, w * 0.88f, h * 0.778f);
        rr(c, bar, u * 0.010f, 0xFF37474F);
        rr(c, new RectF(bar.left, bar.top, bar.left + bar.width() * frac, bar.bottom),
                u * 0.010f, 0xFFAB47BC);
        circle(c, bar.left + bar.width() * frac, bar.centerY(), u * 0.026f, 0xFFFFFFFF);
        button(c, modalClose(w, h), "FERMER", 0xFF5E35B1, u, true);
    }

    // ------------------------------------------------------- defense sheet
    /** Stats dérivées du nom d'item (déterministe, sans état externe). */
    private float[] defenseStats(String item) {
        String s = (item == null ? "" : item).toLowerCase();
        // hp, dps, splash, range, attackSpeed(s), cost, buildMinutes, hammerGems, targets(0 sol 1 air 2 les deux)
        if (s.contains("mortier")) return new float[]{1500, 95, 2.4f, 11.5f, 5.0f, 1800, 240, 90, 0};
        if (s.contains("canon")) return new float[]{1100, 210, 0f, 6.5f, 0.8f, 900, 60, 35, 0};
        if (s.contains("tesla")) return new float[]{1300, 180, 0f, 6.0f, 1.1f, 1400, 120, 55, 2};
        if (s.contains("xbow") || s.contains("arbal")) return new float[]{1600, 260, 0f, 12f, 0.3f, 2600, 360, 130, 2};
        if (s.contains("tour") && s.contains("roi")) return new float[]{4200, 115, 0f, 7.2f, 0.8f, 0, 0, 0, 2};
        if (s.contains("princesse")) return new float[]{2600, 95, 0f, 7.6f, 0.8f, 0, 0, 0, 2};
        if (s.contains("tour")) return new float[]{1900, 140, 1.2f, 7.5f, 1.0f, 1200, 90, 45, 2};
        if (s.contains("mur") || s.contains("rempart")) return new float[]{3200, 0, 0f, 0f, 0f, 500, 30, 20, 0};
        if (s.contains("mine") || s.contains("extract")) return new float[]{900, 0, 0f, 0f, 0f, 700, 45, 25, 0};
        if (s.contains("coffre")) return new float[]{1400, 0, 0f, 0f, 0f, 0, 0, 0, 0};
        int hash = Math.abs(s.hashCode());
        return new float[]{1000 + hash % 1600, 60 + hash % 180, (hash % 3) * 0.9f,
                5f + (hash % 50) / 10f, 0.7f + (hash % 14) / 10f,
                600 + hash % 2000, 30 + hash % 300, 25 + hash % 110, hash % 3};
    }

    public void drawDefenseSheet(Canvas c, float w, float h, String item, String label, long now) {
        mode = MODE_SHEET;
        if (item != null && !item.equals(sheetItem)) { sheetItem = item; sheetLevel = 1; sheetHammered = false; }
        sheetLabel = label == null || label.isEmpty() ? (item == null ? "Défense" : item) : label;
        tick(now);
        float u = Math.min(w, h);
        fill(0xC2101026); c.drawRect(0, 0, w, h, p);
        RectF panel = new RectF(w * 0.045f, h * 0.045f, w * 0.955f, h * 0.965f);
        rr(c, panel, u * 0.05f, 0xFFFFF8E1);
        rrOutline(c, panel, u * 0.05f, 0xFF6A1B9A, Math.max(3f, u * 0.012f));
        text(c, sheetLabel, w / 2f, h * 0.115f, u * 0.075f, 0xFF4A148C, Paint.Align.CENTER, true);
        text(c, "Niveau " + sheetLevel + (sheetHammered ? "   •   🔨 construit au marteau !" : ""),
                w / 2f, h * 0.155f, u * 0.045f, 0xFF78909C, Paint.Align.CENTER, true);
        RectF cb = closeBtn(w, h);
        rr(c, cb, u * 0.03f, 0xFFC62828);
        rrOutline(c, cb, u * 0.03f, 0xFF263238, Math.max(2f, u * 0.008f));
        text(c, "✕", cb.centerX(), cb.centerY() + u * 0.032f, u * 0.075f,
                0xFFFFFFFF, Paint.Align.CENTER, true);

        float[] st = defenseStats(sheetItem);
        float lvlMul = 1f + (sheetLevel - 1) * 0.12f;
        // illustration: mini tower left
        drawSheetTower(c, w * 0.22f, h * 0.36f, u, now);
        // stat rows right of illustration, then full width
        String targets = st[8] >= 2 ? "Sol + Air" : st[8] >= 1 ? "Air seulement" : "Sol seulement";
        String[][] rows = {
            {"♥ Points de vie", String.valueOf(Math.round(st[0] * lvlMul)) + " PV"},
            {"⚔ Dégâts par seconde", st[1] > 0 ? Math.round(st[1] * lvlMul) + " DPS" : "—"},
            {"💥 Dégâts par coup", st[1] > 0 && st[4] > 0
                    ? String.valueOf(Math.round(st[1] * lvlMul * st[4])) : "—"},
            {"◎ Zone d'effet", st[2] > 0 ? String.format("%.1f cases (splash)", st[2]) : "Cible unique"},
            {"🎯 Cibles", targets},
            {"⏱ Vitesse d'attaque", st[4] > 0 ? String.format("1 coup / %.1f s", st[4]) : "—"},
            {"📏 Portée", st[3] > 0 ? String.format("%.1f cases", st[3]) : "—"},
            {"🪙 Coût d'amélioration", st[5] > 0 ? Math.round(st[5] * lvlMul) + " or" : "Gratuit"},
            {"🕐 Temps de construction", st[6] >= 60 ? Math.round(st[6] / 60f) + " h"
                    : st[6] > 0 ? Math.round(st[6]) + " min" : "Instantané"},
            {"🔨 Marteau instantané", st[7] > 0 ? Math.round(st[7]) + " gemmes (fini tout de suite)" : "Non requis"},
        };
        float rowY = h * 0.475f, rowH = h * 0.0365f;
        for (int i = 0; i < rows.length; i++) {
            RectF row = new RectF(w * 0.075f, rowY + i * rowH, w * 0.925f, rowY + (i + 1) * rowH - h * 0.004f);
            rr(c, row, u * 0.016f, i % 2 == 0 ? 0xFFEDE7F6 : 0xFFFFFFFF);
            text(c, rows[i][0], row.left + w * 0.025f, row.centerY() + u * 0.018f,
                    u * 0.042f, 0xFF37474F, Paint.Align.LEFT, true);
            text(c, rows[i][1], row.right - w * 0.025f, row.centerY() + u * 0.018f,
                    u * 0.042f, 0xFF4A148C, Paint.Align.RIGHT, true);
        }
        button(c, sheetBtn(0, w, h), "⬆ AMÉLIORER", 0xFF43A047, u, true);
        button(c, sheetBtn(1, w, h), "🔨 MARTEAU", 0xFFFB8C00, u, true);
        button(c, sheetBtn(2, w, h), "FERMER", 0xFF78909C, u, true);
    }

    private void drawSheetTower(Canvas c, float cx, float cy, float u, long now) {
        float tw = u * 0.30f, th = u * 0.34f;
        // range ring
        float[] st = defenseStats(sheetItem);
        circleOutline(c, cx, cy + th * 0.3f, u * 0.20f + st[3] * u * 0.008f,
                0x5533E5FF, Math.max(3f, u * 0.010f));
        fill(0x44000000);
        c.drawOval(new RectF(cx - tw * 0.6f, cy + th * 0.38f, cx + tw * 0.6f, cy + th * 0.62f), p);
        RectF body = new RectF(cx - tw / 2f, cy - th * 0.25f, cx + tw / 2f, cy + th * 0.5f);
        rr(c, body, u * 0.04f, 0xFFECEFF1);
        rrOutline(c, body, u * 0.04f, 0xFF37474F, Math.max(3f, u * 0.010f));
        for (int i = 1; i < 4; i++)
            line(c, body.left + u * 0.02f, body.top + body.height() * i / 4f,
                    body.right - u * 0.02f, body.top + body.height() * i / 4f,
                    0xFFB0BEC5, Math.max(2f, u * 0.007f));
        for (int i = 0; i < 4; i++) {
            float bx = body.left + body.width() * i / 4f;
            RectF merlon = new RectF(bx + u * 0.012f, body.top - u * 0.055f,
                    bx + body.width() / 4f - u * 0.012f, body.top + u * 0.01f);
            rr(c, merlon, u * 0.015f, 0xFFCFD8DC);
            rrOutline(c, merlon, u * 0.015f, 0xFF37474F, Math.max(2.5f, u * 0.008f));
        }
        // roof + flag waving
        Path roof = new Path();
        roof.moveTo(cx - tw * 0.62f, body.top - u * 0.04f);
        roof.lineTo(cx, body.top - u * 0.24f);
        roof.lineTo(cx + tw * 0.62f, body.top - u * 0.04f);
        roof.close();
        fill(0xFF6A1B9A); c.drawPath(roof, p);
        stroke(0xFF263238, Math.max(3f, u * 0.010f)); c.drawPath(roof, p);
        line(c, cx, body.top - u * 0.24f, cx, body.top - u * 0.36f, 0xFF4E342E, Math.max(3f, u * 0.010f));
        float wave = (float) Math.sin(now * 0.008f) * u * 0.015f;
        Path flag = new Path();
        flag.moveTo(cx, body.top - u * 0.36f);
        flag.lineTo(cx + u * 0.11f, body.top - u * 0.315f + wave);
        flag.lineTo(cx, body.top - u * 0.27f);
        flag.close();
        fill(0xFFFFD54F); c.drawPath(flag, p);
        // door + window + guardian face
        rr(c, new RectF(cx - tw * 0.16f, body.bottom - th * 0.34f, cx + tw * 0.16f, body.bottom),
                u * 0.03f, 0xFF6D4C41);
        circle(c, cx, body.top + th * 0.18f, u * 0.055f, 0xFFFFCCBC);
        circleOutline(c, cx, body.top + th * 0.18f, u * 0.055f, 0xFF37474F, Math.max(2.5f, u * 0.008f));
        circle(c, cx - u * 0.020f, body.top + th * 0.16f, u * 0.009f, 0xFF263238);
        circle(c, cx + u * 0.020f, body.top + th * 0.16f, u * 0.009f, 0xFF263238);
        crown(c, cx, body.top + th * 0.18f - u * 0.075f, u * 0.038f, 0xFFFFD54F);
        // level pips
        for (int i = 0; i < Math.min(sheetLevel, 10); i++)
            circle(c, cx + (i - (Math.min(sheetLevel, 10) - 1) / 2f) * u * 0.035f,
                    cy + th * 0.72f, u * 0.013f, 0xFFFFB300);
        // quick stats beside illustration
        float tx = u * 0.42f;
        float lvlMul = 1f + (sheetLevel - 1) * 0.12f;
        text(c, "♥ " + Math.round(st[0] * lvlMul) + " PV", tx, cy - u * 0.10f,
                u * 0.055f, 0xFFC62828, Paint.Align.LEFT, true);
        text(c, "⚔ " + (st[1] > 0 ? Math.round(st[1] * lvlMul) + " DPS" : "sans attaque"),
                tx, cy - u * 0.015f, u * 0.055f, 0xFFEF6C00, Paint.Align.LEFT, true);
        text(c, "📏 " + (st[3] > 0 ? String.format("%.1f cases", st[3]) : "—"),
                tx, cy + u * 0.07f, u * 0.055f, 0xFF1565C0, Paint.Align.LEFT, true);
        text(c, "🪙 " + (st[5] > 0 ? Math.round(st[5] * lvlMul) + " or" : "gratuit"),
                tx, cy + u * 0.155f, u * 0.055f, 0xFF8D6E00, Paint.Align.LEFT, true);
    }
}
