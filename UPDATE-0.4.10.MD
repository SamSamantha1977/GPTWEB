# GPTWEB — 0.4.10 bêta : mise à jour 0.4.9 → 0.4.10

## Sur smartphone en 4G

1. Télécharger puis installer `GPTWEB-Correctif-0.4.9-to-0.4.10.apk` (environ **2 Mio**) : c'est un utilitaire temporaire, distinct de GPTWEB.
2. Ouvrir « GPTWEB Correctif » et toucher « Vérifier et appliquer le correctif ». Il vérifie d'abord que GPTWEB 0.4.9 correspond **exactement** au paquet de référence.
3. L'utilitaire télécharge uniquement `GPTWEB-0.4.9-to-0.4.10.gptdelta` (**1,96 Mio**) sur GitHub, reconstitue localement l'APK complet et contrôle son empreinte SHA-256.
4. Si Android demande l'autorisation « Installer des applications inconnues » pour **GPTWEB Correctif**, l'autoriser puis revenir dans l'utilitaire et relancer l'installation.
5. Confirmer l'installation de la mise à jour GPTWEB dans la fenêtre Android. Les fichiers personnels de `Carte SD/Apps/GPTWEB` ne sont pas écrasés par l'utilitaire.

**Volume 4G : environ 4 Mio** pour l'utilitaire et le correctif (hors éventuels frais réseau). Il faut cependant **plus de 230 Mio d'espace libre** sur le téléphone pour reconstruire le nouvel APK.

Le correctif n'est **pas** un APK et ne doit pas être ouvert seul : il exige l'utilitaire. Si l'APK 0.4.9 installé est différent ou inaccessible, l'utilitaire refuse la mise à jour. Utiliser alors l'APK complet de la même Release, ou reprendre le diagnostic.

## Modifications de l'interface GPTWEB 0.4.10

- Bouton Retour retiré de la **barre visuelle** ; retour Android et navigation interne restent disponibles.
- Accueil fixe, cinq emplacements programmables `[Bt0]` à `[Bt4]`, Paramètres fixe.
- `Bt0` masqué par défaut ; `Bt1=Dots`, `Bt2=Modele`, `Bt3=Prompts`, `Bt4=Raccourci`.
- Chaque case prend `Actif`, `Icon`, `Image`, `Texte`, `Action` depuis `Config.ini`. Les anciens paramètres restent reconnus si les nouvelles sections ne sont pas présentes.
- Les dimensions initiales des boutons conservés restent identiques. Aucun indicateur permanent modèle/effort dans la barre ; les avertissements graves restent possibles.
- L'entrée `Paramètres → Mises à jour` donne accès à la version et aux publications GitHub, sans bouton supplémentaire sur la barre.

**Limite fonctionnelle documentée :** une action `Action=/Carte SD/Apps/GPTWEB/Ressources/xxx.py` est reconnue mais **non exécutable dans cette version** : Python 3 embarqué n'a pas encore été intégré.

**Statut des essais :** tests Java/JavaScript validés et APK Android compilés et signés. La compatibilité de l'exécution réelle de l'utilitaire sur le Galaxy S10 n'est pas encore vérifiée : la connexion ADB sans fil n'était pas disponible.

## Contrôle d'intégrité

- APK 0.4.9 original SHA-256 : `0399D8CD1D782C9B81B8734DCFA2EA32E9D88D3DE206D4CA31ACA25FA91BC56F`.
- APK complet 0.4.10 SHA-256 : `30118383D92D9A427BF39F03F39770A20D1B9FD1A052F18926825A30AB0A5DEB`.
- Correctif 0.4.9 → 0.4.10 SHA-256 : `D88B0A3967498DF9E9F9B1F86A2E1CBD0EA77B7FE755464C1D6E17D096E25F5B`.
- Utilitaire d'installation SHA-256 : `B0321BEB6A067C39F1463B067D3D0C180E11BD18FBB7473EA5F571C24B57A4D5`.
