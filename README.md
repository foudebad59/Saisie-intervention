# Saisie-intervention

Application hors ligne de saisie d’interventions de métrologie, avec photos, stockage local et exports XLSX, CSV, JSON, ZIP et Word.

## Structure

- `web/` contient l’application HTML, son manifeste, son service worker et ses icônes.
- `android/` contient le wrapper Android natif avec WebView, caméra, sélection de fichiers et pont d’export `SaisieBridge`.
- `.github/workflows/android-build.yml` compile l’APK et l’AAB avec GitHub Actions.

## Compilation

Le workflow se déclenche sur les branches `main` et `vibe/**`, sur les pull requests et manuellement.

Il produit toujours l’artefact `saisie-intervention-test`, contenant un APK de test signé et installable sur Android 10 ou supérieur. Sans secrets de signature, les artefacts de publication restent non signés. Avec les quatre secrets documentés ci-dessous, il produit et vérifie aussi un APK et un AAB de publication signés.

## Publication

Suivez [le guide de publication Android](docs/PUBLICATION_ANDROID.md) pour créer votre clé privée, configurer les secrets GitHub et récupérer les artefacts signés.

Vérifiez l’`applicationId` dans `android/app/build.gradle` avant la première publication : il ne pourra plus être changé ensuite.
