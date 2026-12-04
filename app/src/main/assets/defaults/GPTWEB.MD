# GPTWEB — Guide d'utilisation

## À quoi sert GPTWEB ?

GPTWEB est une application Android gratuite qui ouvre le site officiel https://chatgpt.com dans un navigateur GeckoView intégré. Elle ajoute une barre de raccourcis et un fichier de configuration `Config.ini` modifiable sans ordinateur.

GPTWEB n'est pas une application officielle d'OpenAI. Elle ne fournit ni modèle supplémentaire, ni abonnement, ni accès privilégié aux services d'OpenAI. Les modèles et outils utilisables dépendent de ton compte et des fonctions proposées par ChatGPT au moment de la connexion.

## Installation

1. Installer l'APK depuis une source de confiance ; Android peut demander l'autorisation d'installation.
2. Android décide où placer le paquet. Le manifeste demande la carte SD lorsque le téléphone le permet ; sinon l'installation interne reste fonctionnelle. Cette application ne formate jamais la carte SD.
3. Au premier lancement, se connecter à ChatGPT dans GPTWEB.
4. À la demande de configuration, ouvrir **Carte SD > Apps** dans le sélecteur Android. Si `Apps` est absent, créer ce dossier à l'aide de l'interface du sélecteur. Choisir **Utiliser ce dossier**, puis **Autoriser**. Il est également possible de choisir directement `Carte SD > Apps > GPTWEB` si ce dernier existe déjà.
5. GPTWEB crée **seulement les fichiers et dossiers manquants** dans `Apps/GPTWEB`. Si aucune carte SD n'est disponible, le dossier `Apps` du stockage partagé interne peut être sélectionné.
6. Si l'étape est ignorée, elle reste accessible par la roue dentée **Paramètres > Créer ou relier Apps/GPTWEB (Config.ini)**.

Le stockage externe est accessible via le mécanisme officiel Android de sélection de dossiers (SAF). L'accès au dossier exige l'autorisation accordée par la personne qui utilise le téléphone. Aucun droit général à tous les fichiers n'est requis.

## Arborescence créée

```text
Apps/
└── GPTWEB/
    ├── Config.ini
    ├── GPTWEB.MD
    ├── RaccBtPpt/
    └── Ressources/
        ├── Dots.png
        ├── Ppts.png
        └── Fleche-raccourci.png
```

- **Config.ini** : paramètres de modèle, d'effort et d'apparence.
- **RaccBtPpt** : fichiers texte des prompts personnels. Ce dossier est vide lors de l'installation.
- **Ressources** : icônes PNG personnalisables ; les trois icônes initiales sont génériques.
- **GPTWEB.MD** : ce guide.

## Modifier Config.ini

Ouvrir `Config.ini` avec un éditeur texte Android, par exemple QEdit. Après modification, forcer l'arrêt de GPTWEB dans les paramètres Android, puis relancer l'application. Il est aussi possible de sélectionner **Recharger Config.ini** dans les paramètres GPTWEB.

Exemple :

```ini
Model=6
Effort=Élevé
ControleAutomatique=Oui
BloquerEnvoiNonConforme=Oui

BoutonDots=/Carte SD/Apps/GPTWEB/Ressources/Dots.png
LargeurDots=40
```

**Model** correspond au nom de la version effectivement proposée dans le sélecteur ChatGPT : 6, 6.2, 5.6, etc., selon les droits du compte. GPTWEB tente de sélectionner et de vérifier cette version dans l'interface. Si cette version disparaît ou n'est plus disponible, GPTWEB ne peut pas la recréer.

**Effort** configure le niveau de raisonnement lorsque cette option existe pour le modèle choisi. Le nom du modèle et l'effort sont deux paramètres distincts.

Avec `BloquerEnvoiNonConforme=Oui`, GPTWEB tente de bloquer les envois reconnus comme non conformes. La détection repose sur le site Web, qui peut évoluer : cela ne constitue pas une garantie absolue.

## Les boutons

- **Accueil** : ouvrir la page principale de ChatGPT.
- **Dots** : ouvrir https://chatgpt.com/dots (le site peut restreindre cette page ou ne pas l'afficher dans GeckoView).
- **Modèle** : vérifier ou appliquer le modèle configuré.
- **Ppts** : sélectionner un prompt texte personnel dans `RaccBtPpt`.
- **Raccourci** : créer un raccourci Android vers la conversation actuelle.
- **Paramètres** : relier le dossier, recharger la configuration et modifier l'affichage.

Pour les boutons configurables :

- `BoutonDots=Dots` : afficher le texte Dots.
- `BoutonDots=/Carte SD/Apps/GPTWEB/Ressources/Dots.png` : afficher un PNG.
- `BoutonDots=Non` : masquer le bouton.
- `LargeurDots=40` : largeur en dp (30 à 110).

Les autres boutons utilisent les mêmes conventions. Tu peux remplacer les icônes PNG dans `Ressources` ou modifier leurs chemins dans le fichier INI. Lors d'une mise à jour, les fichiers personnels existants ne sont pas écrasés par l'assistant d'initialisation.

## Photo, fichier et navigateur

GPTWEB délègue à Android le choix de photos ou de documents à joindre au site, qui décide ensuite de les accepter. Le menu « + » et ses fonctions dépendent de la version du site et de ton abonnement.

La session ChatGPT et les cookies restent dans l'espace privé de l'application Android. Ils ne sont jamais incorporés à l'APK de distribution, au dossier des ressources ni au dépôt public.

## Stockage de l'application sur SD

La présence de `Apps/GPTWEB` ne signifie pas que le binaire Android est installé à cet endroit. Android utilise son propre système d'installation. Le manifeste contient `installLocation=preferExternal`. Sur les téléphones compatibles, utiliser **Paramètres Android > Applications > GPTWEB > Stockage > Modifier > Carte SD**, lorsque ce choix est proposé. Si Android ne le permet pas, GPTWEB fonctionne depuis la mémoire interne.

Le cache HTTP sur disque de GeckoView est désactivé afin de limiter la consommation de mémoire interne. Les données privées indispensables restent gérées par Android.

## Conditions et limites

- Gratuit ; compte ChatGPT personnel requis pour les fonctionnalités associées.
- Android 12 ou version ultérieure, architecture ARM64 pour l'APK actuel.
- Un changement de la page ChatGPT peut nécessiter une mise à jour de GPTWEB.
- Le projet n'est ni affilié ni approuvé par OpenAI.
- Ne publie jamais ton propre `Config.ini` privé, tes prompts, tes cookies, tes conversations ou tes fichiers d'identification sur un dépôt public.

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
