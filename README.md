# GPTWEB (Android)

Application Android libre et gratuite pour ouvrir [ChatGPT](https://chatgpt.com) dans GeckoView, avec choix configurable du modèle, niveau d'effort, boutons et ressources personnalisables.

**Non officiel :** GPTWEB n'est ni affilié ni approuvé par OpenAI. Il ne contourne pas les droits de ton compte et n'ajoute pas de modèles indisponibles.

## Installation

L'APK Android ARM64, disponible dans les livrables du projet, demande une installation externe lorsque l'appareil le permet (`preferExternal`). Lors du premier lancement, GPTWEB te guide pour sélectionner le dossier **Apps** de la carte SD avec l'autorisation Android, puis crée `Apps/GPTWEB/{Config.ini,GPTWEB.MD,RaccBtPpt,Ressources}` sans écraser les données déjà présentes.

La carte SD ne sera jamais formatée par GPTWEB.

Le guide complet est dans **[GPTWEB.MD](GPTWEB.MD)**.

## Personnalisation

Le fichier `Config.ini` est éditable sur smartphone. Par exemple :

```ini
Model=6
Effort=Élevé
BoutonDots=/Carte SD/Apps/GPTWEB/Ressources/Dots.png
LargeurDots=40
```

Les versions de modèles disponibles sont celles de la session ChatGPT Web, selon le compte utilisé. Un modèle obsolète ou non proposé ne peut pas être forcé par GPTWEB.

## Sources et compilation

Sources : Java Android + GeckoView, sans API key OpenAI ni service payant tiers.

- SDK Android : `compileSdk 37`, `minSdk 31`, `targetSdk 34`.
- GeckoView : `org.mozilla.geckoview:geckoview:161.0.20261118180411`.
- Gradle 9.3.1 et Java 17.
- Les éléments `app/src/main/assets/defaults` sont créés au premier lancement dans le dossier choisi.
- Build : `gradle :app:assembleDebug` depuis la racine du projet, avec le SDK Android configuré.

L'APK distribué est signé avec une clé de développement locale. Pour les futures publications, il faut préserver la clé de signature de distribution si l'on souhaite mettre à jour sans désinstallation.

## Vie privée

Le dépôt ne doit contenir ni compte, ni jeton, ni fichier `Config.ini` personnel. Le profil de navigation GeckoView et les cookies restent dans le stockage privé Android.

## Licence

Le code propre à GPTWEB est mis à disposition sous licence MIT (voir `LICENSE`). GeckoView/Mozilla et les composants tiers restent soumis à leurs propres licences.

## Dots en mode ordinateur sur smartphone — v0.4.9

Le bouton **Dots** ouvre `https://chatgpt.com/dots` dans une session GeckoView **distincte**, avec User-Agent et viewport en mode ordinateur. Une adaptation CSS **locale à la page Dots** applique un zoom de 300 % et masque la barre latérale pour utiliser la largeur disponible. La mise en page recalcule sa taille à partir de `vw`/`dvh` lorsque l'écran change de dimensions ou d'orientation ; aucune valeur fixe relevée sur un PC n'est utilisée.

La vue normale GPTWEB reste ouverte en arrière-plan, sans modification de `ModeBureau`, `TailleTexte`, `Config.ini`, cookies, stockage ChatGPT ni réglages Chrome. Un clic sur Accueil, Retour, modèle, Prompts, Raccourci ou Paramètres rétablit la session smartphone. Si la navigation Dots conduit à une autre page ChatGPT, la session ordinaire est rétablie.

**Prudence** : le rendu Dots dépend des évolutions du site ChatGPT. Le zoom à 300 % et le masquage de barre sont vérifiés par tests unitaires et compilation Android ; le rendu visuel exact doit être contrôlé sur un smartphone réel. Le zoom à 300 % peut nécessiter un ajustement ultérieur selon les dimensions de l'écran.
