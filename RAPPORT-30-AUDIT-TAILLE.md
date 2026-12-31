# Leaf of Legend 30.0 — Partie A : audit taille des assets

Date : 31 décembre 2026. Périmètre : `app/src/main/assets` uniquement, aucun `.java`/`.cpp` touché.

## Réponse à Pierre : non, les 100 Mo n'étaient pas nécessaires

L'APK 29.0 (98 955 765 octets) était gonflée par des formats non compressés, pas par du contenu :

- **42,6 Mo de WAV PCM brut** (musiques + sfx) : dans l'APK 29, l'audio occupait 41,7 Mo à lui seul.
- **WebP quasi sans perte** (1024×1024, ~456 Ko par pet) affichés au maximum à ~768 px.
- **GLB avec ~27 % de sommets dupliqués exacts** et indices 32 bits.
- **6,9 Mo de `art/pets24`** : ancienne génération de pets, jamais affichée depuis que `pets_hd` existe (simple repli dans le code).

Après audit : **assets 117 160 729 → 41 245 829 octets (−64,8 %)**, et APK estimée
**~37,3 Mo** à code/libs identiques (estimation par déflation des assets + parties non-assets
de l'APK release 29 ; le chiffre réel se confirmera à la compilation 30.0).
La place libérée (~62 Mo) peut servir à la qualité (modèles IA, plus de pets) sans dépasser les 100 Mo.

## ⚠️ Action requise hors assets (parent) : audio probablement silencieux en 29.0

Dans l'APK 29, **tous les assets sont déflatés** (méthode 8), y compris les WAV.
Or `Raid25.Audio` ouvre l'audio via `getAssets().openFd()` (MediaPlayer + SoundPool),
qui **échoue sur un asset compressé** : l'exception est avalée par les `catch`, donc
musiques et sfx sont très probablement **silencieux** dans la 29.0 installée.
La conversion en Ogg ne suffit pas : il faut ajouter dans `app/build.gradle` :

```gradle
android {
    androidResources { noCompress += ['ogg'] }
}
```

Coût : quasi nul (l'Ogg Vorbis ne se déflate pratiquement pas, ~+0,1 Mo).
À vérifier sur le Samsung de Pierre après compilation : musique menu/raid audible.

## Avant / après par dossier (octets)

| Dossier | Avant | Après | Δ |
|---|---:|---:|---:|
| `raid25/audio` (4 musiques) | 39 748 976 | 4 819 432 | −87,9 % |
| `raid25/sfx` (8 sons) | 2 822 752 | 390 702 | −86,2 % |
| `raid25/pets_hd` (32) | 14 601 246 | 8 597 432 | −41,1 % |
| `raid25/cards` (16) | 5 560 312 | 2 484 326 | −55,3 % |
| `raid25/buildings` (12) | 3 568 160 | 1 557 248 | −56,3 % |
| `raid25/effects` (16) | 5 010 792 | 1 572 862 | −68,6 % |
| `raid25/biomes` (4) | 3 184 002 | 1 793 046 | −43,7 % |
| `raid25/manifest.json` | 42 385 | 42 409 | mis à jour |
| **`raid25` total** | **74 538 625** | **21 257 457** | **−71,5 %** |
| `art` (dont pets24 supprimé) | 10 219 219 | 2 628 827 | −74,3 % |
| `models/lineages` (80 GLB) | 32 015 364 | 16 972 024 | −47,0 % |
| `materials` (2 .b64) | 387 521 | 387 521 | inchangé |
| **TOTAL assets** | **117 160 729** | **41 245 829** | **−64,8 %** |

Fichiers : 216 → 182.

## Ce qui a été fait, et pourquoi

### Audio : WAV → Ogg Vorbis q6 (mêmes noms de base)
`Raid25.findAudio` cherche `.wav` puis `.ogg` : la conversion est transparente pour le code,
aucun chemin cassé. q6 ≈ 160–200 kbps stéréo, transparent à l'oreille sur téléphone.
Durées identiques vérifiées par ffprobe (menu 53,33 s, raid 60,0 s, boss 54,86 s, royaume 57,14 s).
Seul bémol possible : micro-silence de boucle MediaPlayer en Ogg, inaudible en pratique.

### Images : redimensionnées à la taille d'affichage réelle, WebP q85–90
Usages vérifiés par grep dans `app/src/main/java` (`Raid25.Assets.bitmap(group,index,maxSize)`,
`drawRaidAsset25` = max(256, largeur%×18), `World3DView` inSampleSize 4) :

- `pets_hd` 1024→**768 q90** (max demandé 768 ; le décodage échantillonné actuel donnait 1024
  pour un affichage ≤768, donc aucune perte visible).
- `cards` 1024→**640 q90** (préchargées à 512, affichées ≤~380 ; 640 décode même mieux que
  l'actuel échantillonné 512).
- `buildings` 1024→**640 q90** (max ~504).
- `effects` 1024→**512 q88** (max ~288).
- `biomes` **2048×1152 conservés, q85** (fond plein écran, préchargés à 1400).
- `art/*.jpg` fonds (battle/kingdom 1600, sunmoon/swordshield 1200) recompressés q87 ;
  `sheet.jpg` 1400→1200 q87 (repli, cellules de 300 px) ; `art/buildings|habitats.webp` q88.
- Alpha détouré conservé partout (RGBA).

### GLB : soudure sans perte + quantification standard glTF (80 fichiers, 32,0 → 17,0 Mo)
- Soudure des sommets **exactement identiques** (position+normale+UV) : −27 % de sommets,
  triangles vérifiés identiques avant/après.
- Indices 32→**16 bits** (≤ ~8 000 sommets par primitive).
- Normales float32→**int16 normalisées**, UV float32→**uint16 normalisées** : attributs
  **glTF 2.0 core** (ce que produit gltfpack), positions float32 inchangées, textures JPEG
  internes inchangées (~1,0 Mo au total, déjà petites).
- **À vérifier sur Samsung** : galerie Filament du royaume (16 modèles). Si un modèle
  disparaissait, revenir aux GLB 29.0 (la soudure+indices seuls garderaient ~23 Mo).

### Supprimés (inutilisés prouvés par grep, aucun chemin cassé)
- `art/pets24/` (32 fichiers, 6 915 394 octets) : repli jamais atteint tant que `pets_hd`
  décode ; le repli suivant (`art/sheet.jpg`) reste en place. Art différent de pets_hd
  (ancienne génération), récupérable depuis la 29.0 si besoin.
- `art/hero.jpg` (124 466) et `art/icon.jpg` (48 962) : aucun `artBitmap("hero"/"icon")`
  dans le code ; l'icône lanceur vient de `res/drawable-*/ic_leaf_of_legend.png`.
- Aucun doublon par hash MD5 dans les 216 fichiers d'origine.

### Gardés malgré un usage partiel (décision assumée, chiffrage pour Pierre)
- **`music_boss.ogg` + `music_royaume.ogg`** (2 710 440 octets) : le code n'appelle que
  `playMusic("menu")` et `playMusic("raid")`. Gardées car les écrans boss/royaume existent
  et le branchement tient en une ligne ; les supprimer ne gagnerait que 2,7 Mo.
- **64 GLB sur 80** (13 556 504 octets après compression) : correction d'audit — la galerie
  `FilamentWorldView.loadGlbDemo` ne charge que **16 modèles** (stage 3 pour 12 lignées,
  stage 5 pour les 4 lignées i%4==3), pas les 16×5. Les 64 autres (stages 1, 2, 4 et
  stages 3/5 restants) sont la bibliothèque d'évolutions : gardés et compressés.
  Si Pierre préfère le minimum : les supprimer ferait passer les assets à ~27,7 Mo
  (APK ~34,5 Mo estimée), mais les évolutions 3D perdraient leurs modèles.

### Inchangés
- `materials/*.filamat.b64` : le code décode du base64 (`loadMaterial`), impossible de
  passer en binaire sans toucher au Java ; dans l'APK ils ne pèsent que ~137 Ko déflatés.
- `raid25/manifest.json` : régénéré à jour (chemins .ogg, tailles, dimensions, note noCompress).

## Vérifications effectuées
- 87 images : ouverture + décodage complet PIL, dimensions et alpha contrôlés.
- 12 audios Ogg : décodage complet ffmpeg sans erreur, durées ffprobe = durées WAV d'origine.
- 80 GLB : en-tête glTF 2.0, longueur totale, JSON, bornes bufferViews/accessors,
  indices < nombre de sommets, min/max positions présents, textures JPEG intactes ;
  627 816 sommets / 295 301 triangles après soudure.
- Résolution des chemins simulée comme le code : `Raid25.resolve` pour les 5 groupes
  (32+16+12+16+4 indices), biomes nommés, `findAudio` (4 musiques + 8 sfx en .ogg),
  `artBitmap` (sheet/battle/kingdom/sunmoon/swordshield/buildings/habitats),
  matériaux, 16 GLB de la galerie + les 80 stages : **tous présents**.
- Non vérifiable ici : rendu Filament et audio sur le Samsung de Pierre (test après compilation).
