# Lunora · 0.2.1

Premier lecteur Android hors ligne pour les cours de japonais A1. Android 8 ou plus récent. Kotlin, Compose Material 3, Media3. Interface française avec modes clair, sombre et automatique.

## Accueil et préférences

L’accueil propose la reprise du dernier cours et une liste quotidienne de quatre activités. Les minutes correspondent aux blocs cochés manuellement, sans minuteur. La liste se réinitialise à la date locale suivante.

Au lancement, toucher l’écran permet de passer les 2,6 secondes d’animation. Dans Paramètres, on peut la désactiver ou la revoir. L’en-tête conserve uniquement le logo à gauche. Le bouton soleil ou lune à droite active un mode fixe.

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

Les positions et les associations reposent sur les numéros imprimés. La vérification visuelle et auditive sur appareil reste à faire. Les écrans utilisent la planche Nolu et le visuel du croissant fournis dans le projet. La position, les préférences et la séance du jour sont enregistrés via SharedPreferences. Le suivi Room, les révisions espacées, les kana, le tracé, les transcriptions, la séance guidée, les rappels et l’export chiffré restent à développer.
