# Publication Android

Le projet utilise `targetSdk 36`, requis pour les nouvelles applications mobiles soumises à Google Play depuis le 31 août 2026. Consultez [les exigences Google Play](https://developer.android.com/google/play/requirements/target-sdk) avant chaque nouvelle publication.

## Installer l’APK de test

Le workflow produit toujours l’artefact `saisie-intervention-test`, contenant `app-debug.apk`. Ce fichier est signé avec une clé de débogage temporaire et peut être installé sur Android 10 ou supérieur, mais ne convient pas à une publication.

1. Ouvrez **Actions → Android** et sélectionnez l’exécution correspondant à votre branche.
2. Dans **Artifacts**, téléchargez `saisie-intervention-test` et extrayez le ZIP.
3. Transférez `app-debug.apk` sur votre smartphone, puis ouvrez-le.
4. Autorisez l’installation depuis cette source uniquement si Android le demande.

La clé de débogage peut changer entre deux exécutions. Si Android refuse une mise à jour pour conflit de signature, désinstallez l’ancienne version de test avant d’installer la nouvelle. Cette désinstallation efface les données locales de l’application.

## 1. Créer la clé de publication

Sur votre ordinateur, avec un JDK installé, exécutez :

```bash
keytool -genkeypair -v -keystore saisie-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias saisie
```

Choisissez des mots de passe robustes. Conservez le fichier `saisie-release.jks` et ses mots de passe dans un gestionnaire de mots de passe ou sur un support chiffré hors ligne. Ne les envoyez dans aucun chat et ne les committez jamais.

Sans cette clé, vous ne pourrez pas signer les futures mises à jour avec la même identité. Pour Google Play, l’AAB est téléversé avec votre clé de téléchargement dans le cadre de Play App Signing.

## 2. Ajouter les secrets GitHub

Dans le dépôt, ouvrez **Settings → Secrets and variables → Actions → New repository secret**, puis créez :

| Secret | Valeur |
| --- | --- |
| `ANDROID_KEYSTORE` | Contenu du fichier JKS encodé en Base64 |
| `ANDROID_KEYSTORE_PASSWORD` | Mot de passe du keystore |
| `ANDROID_KEY_ALIAS` | `saisie` |
| `ANDROID_KEY_PASSWORD` | Mot de passe de la clé |

Pour encoder le keystore sous Linux :

```bash
base64 -w 0 saisie-release.jks
```

Sous macOS :

```bash
base64 -i saisie-release.jks | pbcopy
```

Sous Windows PowerShell :

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("saisie-release.jks")) | Set-Clipboard
```

Collez le résultat Base64 dans la valeur du secret `ANDROID_KEYSTORE`.

## 3. Compiler et récupérer les fichiers signés

Ouvrez **Actions → Android → Run workflow**, ou poussez une branche `vibe/**`. À la fin du workflow, téléchargez l’artefact `saisie-intervention-signed`.

Il contient :

- `app-release.apk` pour une installation Android directe ;
- `app-release.aab` pour Google Play.

Le workflow vérifie l’alignement de l’APK avec `zipalign` et sa signature avec `apksigner`. Sans les quatre secrets, l’artefact `saisie-intervention-unsigned` est produit uniquement pour contrôler la compilation ; il ne convient pas à une publication.

## 4. Vérifier avant diffusion

Installez l’APK sur un appareil Android 10 ou supérieur et testez notamment :

- la création et la réouverture d’une saisie après fermeture de l’application ;
- la prise de photo et l’import depuis la galerie ;
- l’import de fichiers DOCX, XLSX et JSON ;
- les exports CSV, XLSX, ZIP et Word ainsi que leur emplacement dans **Téléchargements** ;
- le partage de photos.

La sélection de dossiers HTML avec `webkitdirectory` dépend des capacités du WebView Android et peut ne pas énumérer les fichiers comme sur ordinateur. Les imports de fichiers unitaires et les exports via `SaisieBridge` sont pris en charge par le wrapper.
