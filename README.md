# Clavier Perso Android — prototype 0.1

Clavier Android natif (IME) en Kotlin : AZERTY, suppression, majuscules, chiffres/symboles, barre d'outils, presse-papiers texte, mode une main, accès aux emojis et touche emoji remplacée par le dernier emoji utilisé. Appui long sur cette touche pour les emojis récents.

## Compiler

Compilation automatique via GitHub Actions (onglet Actions > dernier run > Artifacts > ClavierPerso-apk). Sinon: Android Studio (JDK 17) puis Build > Build APK(s). Installer l'APK, ouvrir l'application, activer et sélectionner le clavier.

## Limites du prototype

Non compilé ni testé sur appareil dans cet environnement. Pas encore d'autocorrection, de prédiction, de gestes, de thèmes, de saisie vocale ni de presse-papiers historique. Les emojis récents sont enregistrés localement. Ne pas utiliser pour saisir des mots de passe ou données sensibles avant audit et tests.
