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

## GPTWEB 0.4.10 — barre paramétrable et distribution incrémentielle

- Menu : bouton Retour supprimé de la barre (Retour physique Android conservé) ; Accueil et Paramètres restent fixes et toujours présents. Cinq emplacements configurables [Bt0] à [Bt4], dont Bt0 désactivé par défaut ; hauteur et largeurs des boutons existants conservées.
- Chaque section [BtN] possède Actif, Icon, Image, Texte, Action. Actions natives Dots, Modele, Prompts, Raccourci, Accueil, Retour et Parametres réaffectables sans recompilation. Les anciens boutons sont utilisés comme compatibilité lorsque les sections [BtN] n'existent pas dans Config.ini.
- L'espace de statut ne montre plus le message permanent de modèle/effort. Les autres paramètres d'affichage restent inchangés.
- Les actions .py sous /Carte SD/Apps/GPTWEB/Ressources/ sont reconnues comme des références à des scripts, **mais l'interpréteur Python 3 embarqué n'est PAS encore intégré** à cette bêta. Une tentative d'exécution affiche un avertissement sans lancer le script. Ne pas annoncer cette fonctionnalité comme opérationnelle.
- Paramètres comporte une entrée Mises à jour, présentant la version courante et les releases GitHub. Les correctifs sont installés avec l'utilitaire distinct GPTWEB Correctif.
- Distribution : APK complet 0.4.10 et correctif binaire 0.4.9 → 0.4.10. Le correctif nécessite l'APK source original exact ; l'utilitaire vérifie les empreintes SHA-256 avant téléchargement et après reconstruction, puis lance l'installateur Android. L'installation exige confirmation de l'utilisateur.
- Aucun remplacement ou effacement des fichiers privés de SDCARD/Apps/GPTWEB ; Config.ini utilisateur reste intact. Cette section décrit l'architecture et n'est pas une preuve d'exécution réelle sur smartphone.

## GPTWEB 0.4.11 — correction de l'isolement Dots et de la barre

- La barre supérieure conserve la même hauteur et la même largeur des boutons : Accueil, espace flexible, Bt0 (masqué par défaut), Bt1, Bt2, Bt3, Bt4, Paramètres. Plus aucun espace flexible entre Bt4 et Paramètres.
- Avant Dots, GPTWEB enregistre le facteur de taille de police global GeckoRuntime, le réglage de police automatique, le User-Agent et le viewport de la session smartphone normale.
- Dots est créé dans un contexte de stockage GeckoView indépendant (contextId gptweb-dots-storage-v1), afin de ne pas réutiliser les cookies et données de site du navigateur principal. **Première connexion ChatGPT dans Dots potentiellement nécessaire** ; les données Dots de ce contexte persistent entre ouvertures.
- En sortie de Dots (autre action, Accueil, Paramètres, retour Android, navigation hors Dots, application placée en arrière-plan ou destruction), GPTWEB réattache la session normale, restitue les réglages sauvegardés, désactive puis ferme la session Dots et élimine ainsi ses styles locaux.
- Le content-script Dots nettoie aussi sa feuille de style à pagehide et visibilitychange, sans enregistrer le zoom dans les préférences Android ni dans ChatGPT.
- Le zoom CSS à 300 % reste limité à la page Dots. Les préférences du fichier Config.ini sur la carte SD restent inchangées.
- La correction est vérifiée par tests logiciels et compilation, mais le rendu et le fonctionnement exacts sur smartphone doivent être vérifiés avant de considérer le défaut visuel résolu.

## Correctif liens de la 0.4.11 republiee (04/12/2026)

- **Clic simple sur un lien HTTP(S) externe** (dans une réponse ChatGPT, dans un popup ou dans une nouvelle fenêtre Web) : ouverture immédiate du navigateur externe Android via ACTION_VIEW. Aucune boîte « Lien HTTP(S) » lors du clic ordinaire.
- **Appui long sur un lien** : menu « Ouvrir / Copier le lien / Annuler » conservé uniquement pour cette interaction.
- Vérification des URLs HTTP/HTTPS avant ouverture et anti-doublon sur les événements répétés du même clic.
- Préférences d'apparence, barre de navigation, vue Dots et fichiers privés sur SD inchangés. Clé INI historique LiensMenuOuvrirCopier conservée pour compatibilité et reinterpretée comme activation de l'interception vers le navigateur externe.
- **VersionName 0.4.11 inchangé ; versionCode 24** afin de différencier le nouvel APK signé du paquet initial v0.4.11-beta (versionCode 23).
- La Release Github v0.4.11-beta remplace le paquet initial par le paquet corrigé. Les références SHA256 du correctif binaire et de l'installateur doivent être mises à jour ensemble.

## GPTWEB 0.4.12 — correction Dots et centrage des icônes (04/12/2026)

- **Dots** revient à la session GeckoView **unique** préexistante. Une seconde session, un contexte `contextId` séparé ou de nouveaux cookies ne sont plus créés.
- Juste avant d'ouvrir Dots, GPTWEB sauvegarde les valeurs réellement actives : taille de police globale GeckoRuntime, ajustement automatique, User-Agent, viewport et URL de retour. L'instantané est inscrit avec `commit()` dans les préférences privées Android `dots_display_backup`, **pas dans Config.ini ni sur la carte SD**.
- Au clic Dots, la même session est temporairement réglée en desktop User-Agent + viewport, puis charge `https://chatgpt.com/dots`; le zoom CSS 300 % reste limité à cette URL et aux sous-pages Dots.
- Dès qu'une autre page est chargée, ou qu'on quitte Dots via un bouton, Retour Android, Paramètres, changement d'application ou fermeture, les réglages exacts sont restaurés. La nouvelle page visitée directement depuis Dots n'est pas écrasée ; depuis le menu GPTWEB, retour à l'URL sauvegardée. Après une interruption brutale, récupération de l'instantané privé avant chargement de la session standard.
- **Barre** : aucune modification des dimensions, des emplacements ou de l'ordre Accueil, espace, Bt0..Bt4, Paramètres. Tous les boutons paramétrables ont un fond transparent et une zone tactile avec effet d'appui, sans rectangle gris permanent. Chaque PNG est dessiné par un ImageSpan au centre de son bouton (plus de CompoundDrawable décalé à gauche). Le bouton Bt0 reste inactif par défaut et Paramètres reste fixe.
- Les clics HTTP(S) externes continuent d'ouvrir directement le navigateur Android ; appui long pour copier un lien.
- Les tests Android/JavaScript valident la logique et la compilation ; l'efficacité visuelle réelle et le retour du zoom sur Samsung restent à contrôler par essais sur appareil.
