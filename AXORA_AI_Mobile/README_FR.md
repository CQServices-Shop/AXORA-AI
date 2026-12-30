# AXORA AI Mobile — Android

Projet Android natif Kotlin + Jetpack Compose, interface minimaliste sombre.

## Fonctions
- Chat multi-tour avec modèle IA exécuté localement via LiteRT-LM.
- Import d'un modèle `.litertlm` dans le stockage privé de l'application.
- Dictée vocale via le service SpeechRecognizer d'Android.
- Lecture des réponses via TextToSpeech Android.
- Option pour activer/désactiver les réponses vocales.
- Pas de clé API ni de serveur IA distant.

## Prérequis
- Android Studio récent
- JDK 17
- Android SDK Platform 36
- Téléphone Android API 26 ou supérieur
- Internet pour le premier Gradle Sync et le téléchargement du modèle

## Générer l'APK
1. Décompresse le ZIP.
2. Ouvre Android Studio, puis **Open** et sélectionne le dossier `AXORA_AI_Mobile`.
3. Accepte le Gradle Sync et attends le téléchargement des dépendances.
4. Branche ton téléphone ou démarre un émulateur.
5. Choisis **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. APK debug : `app/build/outputs/apk/debug/app-debug.apk`.

Pour créer un APK release signé : **Build > Generate Signed Bundle / APK > APK**, crée un keystore et conserve-le en lieu sûr.

## Installer le modèle local
AXORA utilise LiteRT-LM. Le modèle n'est pas inclus dans l'APK : il pèse plusieurs centaines de Mo et son utilisation est soumise à ses conditions de licence.

Modèle de départ :
https://huggingface.co/litert-community/Gemma3-1B-IT

- Lis et accepte les conditions de licence Gemma sur la page du modèle.
- Télécharge `gemma3-1b-it-int4.litertlm` (environ 584 Mo selon le dépôt).
- Dans AXORA : Paramètres > Importer un fichier .litertlm > sélectionne le fichier.
- Attends le chargement. Les messages sont ensuite traités sur le téléphone, hors ligne.

Un modèle d'environ 0,6 Go peut nécessiter nettement plus de RAM pendant son exécution. Les performances dépendent du téléphone.

## Confidentialité vocale
Le moteur de langage fonctionne localement. La dictée utilise le fournisseur SpeechRecognizer installé par Android ; selon l'appareil, la reconnaissance peut nécessiter Internet. La synthèse vocale utilise le moteur TTS du téléphone.

## Détails
Package `com.axora.ai` • Version 1.0.0 • Min SDK 26 • Target SDK 36.

Le projet est fourni comme base complète à ouvrir dans Android Studio. La compilation doit être effectuée sur un poste équipé d'Android Studio/Gradle ; elle n'a pas été exécutée dans cet environnement.
