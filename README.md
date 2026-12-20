# Lunora · 0.3.1

Application Android hors ligne pour les cours de japonais A1. Android 8 ou plus récent. Kotlin, Compose Material 3, Media3. Interface française avec modes clair, sombre et automatique.

## Apprentissage

Les exercices fonctionnent sans importer de manuel. Depuis Accueil, ouvrir la semaine actuelle. Le premier lancement de cette version fixe le début de la semaine 1. Chaque tranche de sept jours fait avancer le programme jusqu’à la semaine 26. Ouvrir une semaine pour en changer l’objectif, l’activité principale et la leçon proposée, ou la définir comme semaine actuelle. L’association aux leçons est une proposition modifiable répartie sur les 26 semaines.

- **Exercices** regroupe les tableaux de kana (46 de base, 25 voisés ou semi-voisés et 33 combinaisons par alphabet), 114 kanji avec lectures sélectionnées, 506 mots et expressions, 48 exercices de grammaire et 26 textes originaux. Les contenus de niveau débutant restent à relire par un enseignant.
- **Écriture** est accessible sur les fiches des signes individuels. Suivre le point de départ et les traits animés, choisir la tolérance. Ce guidage géométrique ne fait pas de reconnaissance d’écriture. Le carnet quotidien est accessible sous chaque texte.
- **Audio** utilise uniquement une voix Android japonaise locale installée. Les quiz visuels, les fiches, le tracé et les révisions restent accessibles sans voix.
- **Révisions** propose en priorité les cartes dues puis les ajouts manuels et le vocabulaire ou les kanji des semaines commencées. Les limites partagées sont de 7 nouvelles cartes et 80 révisions par jour par défaut. La rétention cible vaut 90 %. Les intervalles FSRS-6 sont déterministes, avec une étape de réapprentissage à une minute. Le paquet personnel accepte les fichiers TSV UTF-8 de deux colonnes, jusqu’à 2 000 lignes par import, 300 caractères par champ. L’export des cartes est distinct de la sauvegarde de la progression.
- **Progrès** affiche la réussite aux quiz, les sept derniers jours, les échéances et une estimation de la maîtrise. Le test du samedi pioche dans les sept derniers jours. Le bilan de 32 questions est un entraînement interne sans équivalence officielle JLPT.

## Ressources et licences

Les coordonnées des traits dans `app/src/main/assets/strokes.tsv` proviennent de [KanjiVG](https://kanjivg.tagaini.net/) © Ulrich Apel, via @madcat/kanjivg 5.0.0. Sélection de 256 signes, extraction des chemins et conversion TSV sous [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/). Voir KanjiVG-LICENSE.txt dans les assets.

Les paramètres et formules FSRS-6 ont été adaptés en Kotlin à partir de [py-fsrs 6.3.4](https://github.com/open-spaced-repetition/py-fsrs) © Open Spaced Repetition, sous licence MIT. Voir FSRS-LICENSE.txt. LearningTest compare une série de réponses avec cette version de référence.

## Accueil et préférences

L’accueil propose la reprise du dernier cours et une liste quotidienne de quatre activités. Les minutes correspondent aux blocs cochés manuellement, sans minuteur. La liste se réinitialise à la date locale suivante.

Au lancement, le croissant apparaît de haut en bas en 850 ms, reste visible 200 ms puis disparaît en 230 ms. Un toucher passe cette animation. Dans Paramètres, on peut la désactiver ou la revoir. L’en-tête conserve uniquement le logo à gauche. Le bouton soleil ou lune à droite active un mode fixe.

Le mode Auto est clair de 6 h à 18 h et sombre le reste du temps, selon l’heure locale. Le choix du filtre du manuel est indépendant. L’indicateur de la leçon affiche la position de lecture.

Nolu reste identique. Par défaut, les accents sont pêche de 6 h à 11 h, menthe de 11 h à 18 h et bleu nuit le reste du temps. Dans Paramètres, désactiver « Ambiance au fil du jour » pour conserver les accents bleus. On peut aussi rétablir les couleurs du manuel et régler la vitesse initiale des pistes. Le filtre sombre modifie le rendu des illustrations sans changer les fichiers.

## Essayer sur téléphone

1. Installer l’APK de test. Garder les ZIP intacts dans Téléchargements.
2. Choisir « Importer des packs ZIP » puis Lunora_L01.zip pour un essai ou Lunora_A1_packs.zip pour le niveau complet. Prévoir environ 350 Mo libres en plus du fichier téléchargé pour l’import complet. Laisser l’application ouverte pendant la copie.
3. Ouvrir la leçon 1. Le premier bouton de lecture lance 01-01. Sur la page 5, le bouton double enchaîne 01-10 à 01-13. Les boutons sous la page permettent aussi de choisir une piste.
4. Essayer le zoom + et −, faire glisser la page agrandie, régler la vitesse, écouter toute la page ou activer la boucle sur une piste. La lecture se met en pause en arrière-plan.
5. Revenir aux cours puis rouvrir l’application en mode avion. Vérifier la dernière page et le thème. « Retirer » supprime la copie privée et conserve la page. Le réimport global ignore les cours déjà présents.

## Compiler sur Windows

Ouvrir le dossier contenant settings.gradle.kts avec Android Studio. Installer le SDK 35 et les Build Tools 35.0.0, sélectionner un JDK 21 pour Gradle. La première synchronisation télécharge les dépendances. Dans PowerShell, à la racine du projet, lancer les commandes suivantes.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

L’APK est produit dans app/build/outputs/apk/debug. La signature de développement est locale. Une autre clé exige une désinstallation préalable qui efface les données privées. Aucune clé de signature n’est fournie.

## Refaire les packs en local

Le dossier source doit contenir le manuel français intégral de 515 pages et les 465 MP3 décompressés à sa racine. Les coordonnées de tools/Lunora_A1.json sont propres à cette édition. Les pages 42 à 505 couvrent le japonais en classe et les 18 leçons. Le manuel et les pistes de la Fondation du Japon restent réservés à l’usage personnel. Ne pas redistribuer les packs.

```powershell
py -m pip install PyMuPDF Pillow
py tools/packs.py C:\Irodori C:\Packs --lesson 1
py tools/packs.py C:\Irodori C:\Packs
```

Chaque ZIP contient manifest.json, des pages p1.webp à pN.webp et les MP3 au format 01-01.mp3. Les coordonnées sont relatives au coin supérieur gauche. Le contrôle SHA-256 des fichiers détecte une altération par rapport au manifeste. Il ne garantit pas la provenance. Utiliser uniquement des packs de confiance. Pour recréer le ZIP global, exécuter dans le dossier contenant les 19 ZIP la commande suivante.

```powershell
py -c "import zipfile,glob; z=zipfile.ZipFile('Lunora_A1_packs.zip','w',zipfile.ZIP_STORED); [z.write(f) for f in sorted(glob.glob('Lunora_L??.zip'))]; z.close()"
```

Pour exécuter aussi les tests d’intégration depuis la racine du projet, définir les deux variables avant de lancer Gradle.

```powershell
$env:LUNORA_PACKS='C:\Packs'
$env:LUNORA_BUNDLE='C:\Packs\Lunora_A1_packs.zip'
.\gradlew.bat testDebugUnitTest --rerun-tasks
```

## Périmètre

Les positions et les associations reposent sur les numéros imprimés. La vérification visuelle et auditive sur appareil reste à faire. Les écrans utilisent la planche Nolu et le visuel du croissant fournis dans le projet. La position, les préférences et la séance du jour sont enregistrés via SharedPreferences. Les données d’apprentissage restent dans les préférences privées de l’application. La migration Room, les transcriptions du manuel, les minuteurs, les rappels et la sauvegarde chiffrée restent à développer. Désinstaller efface les données locales.
