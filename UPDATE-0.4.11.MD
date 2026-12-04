# GPTWEB 0.4.11-bêta — restauration intégrale après Dots

## Mise à jour en 4G depuis GPTWEB 0.4.10

1. Télécharger l'APK **GPTWEB-Correctif-0.4.10-to-0.4.11.apk** (environ 2 Mio), puis l'installer. Il actualise, si présent, l'ancien utilitaire GPTWEB Correctif.
2. Ouvrir **GPTWEB Correctif** et choisir **Vérifier et appliquer le correctif**.
3. Il vérifie d'abord l'APK **0.4.10 exact** présent sur le téléphone. Si la vérification réussit, il télécharge le patch **GPTWEB-0.4.10-to-0.4.11.gptdelta** de **1,96 Mio**.
4. Le nouvel APK est reconstruit localement et comparé à l'empreinte SHA-256 de référence avant de demander l'installation Android. Conserver au moins **230 Mio libres**.
5. Accepter l'installation Android de GPTWEB 0.4.11. Les données utilisateur dans `SDCARD/Apps/GPTWEB` restent intactes.

**Important :** ne pas désinstaller 0.4.10. Le correctif n'est pas directement installable, il a besoin de l'utilitaire et de l'APK 0.4.10 exact. Un APK complet est également fourni en recours.

## Modifications

- Barre : l'espace flexible qui se trouvait entre Bt4 et Paramètres est transféré **entre Accueil et Bt0**. Bt0 est toujours le premier bouton configurable, masqué par défaut ; Bt1…Bt4 suivent. Dimensions de la barre et de tous les boutons préservées.
- Avant chaque ouverture de Dots, capture de la taille de police globale GeckoView, du facteur automatique, du User-Agent et du viewport originaux de la session standard.
- Dots utilise désormais un **contexte de stockage GeckoView indépendant** (`contextId`), sans partager les cookies ni le stockage Web du navigateur normal de GPTWEB. Cela peut imposer une reconnexion initiale à ChatGPT dans Dots.
- Quitter Dots restaure les paramètres originaux, réattache la session smartphone, ferme et détruit la session Dots. Sorties surveillées : Accueil, autre bouton, Paramètres, retour Android, navigation hors Dots, mise en arrière-plan ou fermeture de GPTWEB.
- Le script CSS Dots nettoie aussi sa feuille de style à `pagehide` et quand la page est masquée ; il ne modifie pas les préférences persistantes des autres navigateurs.

## Validation

- Compilation Android Release et signature conservée.
- Correctif 0.4.10 → 0.4.11 reconstruit **octet pour octet** le nouvel APK.
- Tests Javascript, Java et moteur de patch réussis.
- **Test d'affichage réel sur Samsung encore nécessaire** : aucune preuve de rétablissement du zoom sur un appareil physique à cette date, la liaison distante au téléphone étant indisponible.

## Empreintes

- Base APK 0.4.10 : `30118383D92D9A427BF39F03F39770A20D1B9FD1A052F18926825A30AB0A5DEB`
- Cible APK 0.4.11 : `AE32995AEB4A869981E0D45DB05B83793C675B819362CD88B89FC33D10FBBA54`
- Patch 0.4.10 → 0.4.11 : `ABA97C0119955A95864A76E91CC6390616F5FA3E408E9DE5B202CA456189331A`
- Utilitaire v1.1 : `D44E66FDBDBC7B6BCC10F35B553E0DD3B28C458F3CFC31488F0AA9F49A79DA98`

## Correctif du 4 décembre — republication de la même 0.4.11-bêta

**VersionCode 24, même versionName 0.4.11** : nouvelle compilation signée après correction de la régression des liens.

- Clic simple sur un lien HTTP(S) : le navigateur Android externe est appelé immédiatement, sans afficher la fenêtre « Lien HTTP(S) ».
- Appui long : le menu contextuel « Ouvrir / Copier le lien / Annuler » est conservé.
- La navigation des liens internes ChatGPT reste dans GPTWEB ; les fenêtres externes et les liens ouverts depuis Dots suivent aussi cette correction.
- Les tests JavaScript de gestion des liens sont ajoutés aux autres tests de la version.
- Le correctif 0.4.10 → 0.4.11 **a été regénéré**, ainsi que l'installateur compagnon **1.1.1 (versionCode 3)**. Les anciennes empreintes de la première publication 0.4.11 ne sont plus valides.
- Les tests sur le smartphone restent à effectuer.
