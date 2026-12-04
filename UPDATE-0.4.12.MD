# GPTWEB 0.4.12-bêta — Dots d'origine et boutons centrés

## Correctifs apportés

- **Dots** utilise **la même et unique session GeckoView** que le navigateur habituel de GPTWEB. Aucune nouvelle session ni aucun contexte de connexion séparé : les cookies ChatGPT préexistants sont réutilisés.
- Avant Dots, le programme sauvegarde dans les préférences privées Android le facteur de police exact, l'ajustement automatique, le mode User-Agent, le viewport et l'URL de retour. Les réglages sont restaurés dès qu'on quitte Dots : navigation hors de Dots, autre bouton, accueil, paramètres, retour Android, mise en arrière-plan ou fermeture. Une sauvegarde persistante permet aussi la récupération après une interruption brutale.
- Pour éviter une sortie prématurée, un événement de l'ancienne URL arrivé pendant le chargement ne provoque pas de restauration avant que Dots ait effectivement été détecté.
- **Boutons configurables** : les icônes PNG sont centrées grâce à ImageSpan (et non plus à un CompoundDrawable positionné à gauche). Les fonds gris permanents ont été supprimés ; les boutons conservent leurs zones tactiles et un effet d'appui. Dimensions, ordre et emplacements de la barre restent identiques.
- Ouverture directe des liens HTTP(S) externes conservée (menu Ouvrir/Copier uniquement sur appui long).
- Aucun changement des fichiers personnels de `SDCARD/Apps/GPTWEB`, de `ModeBureau`, `TailleTexte`, `Config.ini`, de Chrome ou des autres applications.

## Mise à jour incrémentielle depuis GPTWEB 0.4.11

La version 0.4.11 a connu deux builds signés (code interne 23 et 24). **Un seul petit utilitaire détecte automatiquement lequel est installé et télécharge uniquement son correctif spécifique.**

1. Télécharger puis installer `GPTWEB-Correctif-0.4.11-to-0.4.12.apk` (environ **2,01 Mio**).
2. Ouvrir **GPTWEB Correctif** puis toucher **Vérifier et appliquer le correctif**.
3. L'utilitaire vérifie l'empreinte SHA-256 de l'APK 0.4.11 installé et choisit le correctif adapté (environ **1,96 Mio**).
4. Il reconstruit localement un APK 0.4.12 de 201,4 Mio, en vérifie l'empreinte, puis demande l'installation Android. Prévoir **230 Mio libres** sur le stockage.
5. Conserver la 0.4.11 installée pendant l'opération : **ne pas la désinstaller**. Les données de l'application et de la carte SD sont préservées.

L'utilitaire refuse les versions de départ non reconnues sans les modifier. L'APK complet existe en solution de repli.

## Vérification et limites

- Compilation Android Release et signature conservée.
- Correctifs depuis les deux APK 0.4.11 : reconstruction **octet pour octet** du même APK 0.4.12 signé.
- Tests automatisés des URL, de la capture et de la restauration de session, du cycle de vie, de la barre, des styles Dots et des liens.
- **Contrôle réel sur smartphone indispensable** : l'ouverture effective de Dots, le retour du zoom après sortie et l'alignement visuel des icônes n'ont pas encore été vérifiés sur le Galaxy. Aucune installation distante n'a été effectuée.
- L'exécution des scripts Python `.py` personnalisés reste non implémentée.

## Empreintes SHA-256

- APK 0.4.12 : `3FD9C006FAACAB4E3299A5B1C59AC593101179108E719207F5EDF60DCD25E83E`.
- Utilitaire : `428DB5F0F816E0ADABC85B35B3C2143AF04D6A55CBBE3AAB364DA42E51941228`.
- Delta depuis 0.4.11 (code 24) : `8DB562C0BE3E66CDEEBBB93CCB9292D3BF07E4C651F1BC6FCC1D54D8457509C6`.
- Delta depuis 0.4.11 (code 23) : `D3FC2297B2585FE8ED10B69410DE9087B9F1D416A2FEE8A36939ACF5DEB7C575`.
