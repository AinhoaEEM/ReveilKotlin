---
sessionId: session-261207-101317-13bg
---

# Objectifs

### Résultat attendu
Chaque alarme dispose de son propre niveau et de son propre thème de mots cachés, choisis lors de sa création ou de sa modification. À son déclenchement, une nouvelle grille est créée selon ces réglages.

### Fonctionnement
- Proposer quatre niveaux : facile (6 × 6, 2 mots), normal (8 × 8, 3 mots), difficile (10 × 10, 5 mots) et extrême (12 × 12, 8 mots).
- Proposer cinq thèmes : métiers, présidents de France et du monde, footballeurs, pays et animaux. Les noms de personnes sont représentés par leur nom de famille ; les mots du jeu sont affichés en majuscules sans accents ni espaces.
- Pour les alarmes existantes ou nouvelles sans choix explicite, utiliser le niveau normal et le thème animaux. Les réglages restent en mémoire, comme les autres paramètres actuels des alarmes ; aucune persistance après fermeture n’est ajoutée.
- Conserver la sélection par première et dernière lettre, la progression, les mots croisés et la victoire après tous les mots. La sonnerie continue jusqu’à la victoire ; les alarmes en attente nécessitent chacune leur propre partie.
- Les grilles restent utilisables dans la fenêtre actuelle, y compris aux niveaux élevés, sans permettre de fermer ou d’arrêter l’alarme avant la victoire.

# Conception technique

### Situation actuelle
`Alarme`, `DialogueAlarme` et `EtatReveil` dans `src/main.kt` portent les réglages, l’édition et la file d’attente. `src/JeuMotsCaches.kt` contient deux grilles fixes, des dimensions codées à 8 et les règles de sélection ; `src/DialogueMotsCaches.kt` dessine également toujours 8 lignes et colonnes. `test/JeuMotsCachesTest.kt` et `test/AlarmeJeuTest.kt` reposent sur ces grilles et coordonnées.

### Décisions et changements
- Conserver la coordination existante dans `EtatReveil` ; ajouter les réglages au modèle `Alarme` avec des valeurs par défaut et les exposer dans `DialogueAlarme` à la manière du choix de sonnerie. La création et la modification conservent leurs valeurs ; afficher aussi le thème et le niveau sur `CarteAlarme`. Rendre le contenu de l’éditeur défilable si nécessaire pour garder tous les choix et boutons accessibles dans la fenêtre actuelle.
- Fournir un vocabulaire local, distinct et adapté à chaque thème. Chaque combinaison doit disposer d’au moins autant de mots admissibles que nécessaire, chaque mot ayant une longueur comprise entre 2 et la taille de grille ; normaliser les accents et espaces avant dédoublonnage et affichage.
- Générer à chaque occurrence une grille carrée et des mots distincts selon les réglages : choisir aléatoirement les mots admissibles, tenter un placement en ligne droite dans les huit directions avec croisements compatibles, puis remplir les cases libres de lettres aléatoires. Le nombre d’essais doit être borné. En cas d’échec, placer les mots sélectionnés sur des lignes distinctes, ce qui garantit une grille complète puisque le nombre de mots ne dépasse pas le nombre de lignes ; aucune connexion ni dépendance externe n’est nécessaire.
- Remplacer les bornes fixes de sélection et d’affichage par les dimensions réelles de la grille, tout en conservant la validation des mots dans les deux sens. Dans le dialogue, utiliser une zone de grille défilable adaptée à la fenêtre et garder des cases lisibles et cliquables même en 12 × 12 ; le défilement ne réinitialise pas la sélection ou la progression.
- Créer la partie à partir des réglages de l’alarme au moment où son occurrence est mise en file. Les réglages et la partie de chaque occurrence restent stables pendant l’attente et les recompositions ; les rappels obsolètes, la fermeture de fenêtre, l’aperçu et la sonnerie restent protégés comme actuellement.

### Contrats
- `NiveauDifficulte` associe à chaque niveau sa taille et son nombre de mots ; `ThemeMotsCaches` identifie les cinq catégories et leurs libellés.
- `Alarme` reçoit `niveau: NiveauDifficulte = NORMAL` et `theme: ThemeMotsCaches = ANIMAUX` en paramètres additionnels ; les constructions existantes continuent de fonctionner.
- `nouvellePartieMotsCaches(niveau, theme, random)` produit une `PartieMotsCaches` initialement vierge. `EtatReveil.creerPartie` accepte le niveau et le thème afin de rester substituable dans les tests.
- `GrilleMotsCaches` garantit une grille carrée non vide et des mots distincts non vides qui tiennent dans ses dimensions ; la génération garantit en plus leur présence effective. Les coordonnées restent zéro-indexées et les sélections hors limites sont rejetées.

### Fichiers
- Modifier `src/JeuMotsCaches.kt` : niveaux, thèmes, vocabulaire, génération bornée avec secours et règles indépendantes de la taille.
- Modifier `src/main.kt` : paramètres par alarme, édition, affichage et transmission à la création des occurrences.
- Modifier `src/DialogueMotsCaches.kt` : dimensions variables et grille accessible par défilement.
- Modifier `test/JeuMotsCachesTest.kt` et `test/AlarmeJeuTest.kt` : couverture des combinaisons, de la génération et des transitions.

### Schéma
```mermaid
graph LR
  E[Éditeur alarme] --> A[Alarme avec réglages]
  A --> R[EtatReveil et file]
  R --> G[Générateur et vocabulaire]
  G --> J[Dialogue de jeu]
  J -->|victoire| R
  R --> S[Sonnerie]
```

# Vérification

### Scénarios automatisés
- Pour les vingt couples niveau-thème et plusieurs graines aléatoires, vérifier les dimensions, le nombre et l’appartenance des mots au thème, leur unicité, leur présence et leur sélection possible jusqu’à la victoire. Forcer également le chemin de secours et le vérifier pour chaque couple.
- Adapter les tests de directions, sens, croisements, limites, sélections invalides et doublons aux tailles variables ; vérifier que la victoire ne survient qu’au dernier mot.
- Vérifier les valeurs par défaut, la conservation des réglages par alarme et leur transmission pour plusieurs occurrences, notamment simultanées ou en attente avec des choix différents. Conserver les tests de sonnerie, d’aperçu, de fermeture, de rappels obsolètes et de recomposition.
- Vérifier l’affichage et les interactions des niveaux extrêmes avec défilement lorsque l’outillage de test Compose le permet ; lancer `kotlin.bat test` et `kotlin.bat build` et signaler toute limite de validation visuelle.

# Delivery Steps

### ✓ Step 1: Générer les grilles selon le niveau et le thème
Le moteur crée des parties jouables pour les vingt combinaisons de réglages.

- Modifier `src/JeuMotsCaches.kt` pour définir les niveaux, les thèmes et leurs vocabulaires locaux normalisés.
- Généraliser la validation des coordonnées et générer des grilles de taille variable avec placements aléatoires bornés et secours garanti.
- Maintenir provisoirement la compatibilité avec l’appel sans paramètres et les grilles utilisées par les tests de l’alarme, jusqu’à leur adaptation à l’étape 3.
- Adapter `test/JeuMotsCachesTest.kt` pour couvrir toutes les combinaisons, les graines, le secours et les règles existantes.

### ✓ Step 2: Ajouter les réglages à chaque alarme
Chaque alarme mémorise et affiche son niveau et son thème pendant la session.

- Étendre `Alarme` dans `src/main.kt` avec les valeurs par défaut et ajouter les sélecteurs à `DialogueAlarme`.
- Conserver les choix lors de la création ou modification, les afficher sur `CarteAlarme` et garder l’éditeur utilisable dans la fenêtre actuelle.
- Adapter les tests de modèle et d’édition disponibles aux réglages par défaut et aux choix distincts.

### ✓ Step 3: Transmettre les choix aux parties et à la file d’attente
Chaque occurrence lance une partie correspondant aux réglages de son alarme sans interrompre les protections existantes.

- Modifier `EtatReveil` dans `src/main.kt` pour passer les choix à la fabrique de parties lors du déclenchement.
- Adapter `test/AlarmeJeuTest.kt` aux nouvelles fabriques et vérifier les alarmes simultanées ou en attente avec des réglages différents.
- Conserver les garanties de victoire, de sonnerie, de fermeture et d’isolation des rappels obsolètes.

### ✓ Step 4: Adapter le dialogue aux grilles de toutes tailles
Le joueur peut résoudre les quatre niveaux dans la fenêtre existante.

- Modifier `src/DialogueMotsCaches.kt` pour dessiner les dimensions réelles et rendre les grandes grilles lisibles et défilables.
- Préserver les deux clics, les croisements, la progression et l’état pendant le défilement et les recompositions.
- Vérifier les interactions disponibles et lancer les tests et la compilation du projet.