---
sessionId: session-261207-101317-13bg
---

# Objectifs

### Résultat attendu
Lorsqu’une alarme se déclenche, une grille de mots cachés apparaît et la sonnerie continue jusqu’à ce que tous les mots aient été trouvés. La victoire arrête automatiquement la sonnerie ; aucun bouton d’arrêt ou de report n’est proposé.

### Fonctionnement
- Afficher une grille de 8 × 8 et trois mots français à trouver. Sélectionner un mot en cliquant sur sa première puis sa dernière lettre ; les mots peuvent être horizontaux, verticaux ou diagonaux, dans les deux sens.
- Mettre en évidence les mots trouvés et afficher la progression. Une sélection incorrecte ou déjà trouvée ne valide pas la partie.
- Si d’autres alarmes arrivent pendant une partie, les conserver dans l’ordre de déclenchement : chaque alarme nécessite sa propre victoire, sans interrompre la sonnerie entre deux parties.
- Bloquer la fermeture normale de la fenêtre tant qu’une alarme est active. L’édition et l’aperçu sonore ne doivent pas interrompre l’alarme.

### Limites
Le réveil fonctionne pendant que l’application est ouverte. Une fermeture forcée du processus, une coupure du système, une mise en sourdine externe ou une défaillance audio ne peuvent pas être empêchées par l’application.

# Conception technique

### Situation actuelle
`src/main.kt` contient l’état Compose dans `App`, la vérification de l’heure et le dialogue d’alarme avec un bouton d’arrêt. `DialogueAlarme` commande l’aperçu via le même objet `Sonnerie` que l’alarme ; `main` ferme actuellement l’application sans condition. `src/Sonnerie.kt` joue les mélodies MIDI en boucle.

### Changements
- Conserver la coordination dans `App`, selon votre choix. Remplacer le dialogue d’arrêt par le dialogue de jeu et ne permettre l’appel d’arrêt de l’alarme qu’après vérification de la victoire. L’aperçu reste librement arrêtable lorsqu’aucune alarme ne sonne.
- Au déclenchement, fermer ou neutraliser l’édition et arrêter son aperçu **avant** de démarrer la sonnerie. Empêcher les anciens rappels de l’éditeur de modifier ou d’arrêter le son pendant une alarme.
- Détecter toutes les alarmes correspondant à une minute, y compris pendant une partie, et les mettre en attente sans remplacer la partie en cours. Après une victoire, passer directement à la suivante ; arrêter le son uniquement après la dernière victoire. Ne pas déclencher deux fois la même occurrence lors des vérifications répétées.
- Partager avec la fenêtre l’état d’alarme active comme unique source de vérité pour refuser `onCloseRequest` pendant la sonnerie. Chaque occurrence possède une identité distincte afin de créer une nouvelle partie sans la réinitialiser lors des recompositions.
- Utiliser plusieurs grilles prédéfinies et vérifiées, choisies aléatoirement : elles restent jouables sans connexion et sans risque d’échec de génération.

### Contrats
- `PartieMotsCaches` contient la grille, les mots à trouver et les mots déjà trouvés ; une nouvelle partie commence sans mot trouvé.
- Une sélection est valide si les deux cases définissent une ligne horizontale, verticale ou diagonale dont les lettres correspondent à un mot demandé, dans l’un ou l’autre sens. Les mots croisés restent sélectionnables et visibles.
- Le dialogue signale la victoire seulement lorsque tous les mots distincts sont trouvés ; `App` vérifie cet état avant la transition de l’alarme.

### Fichiers
- Modifier `src/main.kt` : déclenchement, file d’attente, intégration du jeu, protection de l’aperçu et fermeture de la fenêtre.
- Ajouter `src/JeuMotsCaches.kt` : grilles et règles indépendantes de l’interface.
- Ajouter `src/DialogueMotsCaches.kt` : grille et interactions Compose, dans le style des dialogues existants.
- Ajouter `test/JeuMotsCachesTest.kt` et `test/AlarmeJeuTest.kt` pour les règles et les transitions ; adapter `module.yaml` uniquement si nécessaire aux tests.

### Schéma
```mermaid
graph LR
  A[App et file d’alarmes] --> J[Dialogue de jeu]
  J --> R[Règles de mots cachés]
  R -->|victoire| A
  A --> S[Sonnerie MIDI]
  F[Fenêtre] -->|fermeture autorisée ou non| A
```

# Vérification

### Tests automatisés
- Vérifier chaque grille fournie : dimensions, présence et sélection possible de tous ses mots.
- Couvrir les sélections horizontales, verticales et diagonales dans les deux sens, les croisements, les sélections invalides et les doublons ; la victoire ne survient qu’après le dernier mot.
- Tester les transitions avec une horloge et une sonnerie substituables : déclenchement, aperçu déjà actif, absence d’arrêt avant victoire, fermeture normale bloquée, plusieurs occurrences en attente et arrêt après la dernière victoire.
- Vérifier qu’une recomposition ne réinitialise pas la partie et qu’une nouvelle alarme commence une nouvelle grille. Lancer les tests et la compilation du projet avec l’outillage Kotlin existant.

# Delivery Steps

### ✓ Step 1: Créer les règles et les grilles du jeu
Le jeu dispose de grilles jouables et de règles de victoire testées.

- Ajouter `src/JeuMotsCaches.kt` avec plusieurs grilles françaises prédéfinies et leur choix aléatoire.
- Implémenter la sélection en ligne droite, la progression et la victoire sur tous les mots.
- Ajouter `test/JeuMotsCachesTest.kt` pour vérifier les grilles, directions, croisements et sélections invalides.

### ✓ Step 2: Construire le dialogue de mots cachés
Le joueur peut trouver les mots dans une grille Compose et suivre sa progression.

- Ajouter `src/DialogueMotsCaches.kt` avec sélection par deux clics et mise en évidence des mots trouvés.
- Afficher les mots recherchés, les instructions et la progression, sans commande d’arrêt ou de fermeture.
- Conserver la partie pendant les recompositions et signaler la victoire uniquement après résolution complète.

### ✓ Step 3: Relier le jeu au cycle de l’alarme
Chaque alarme reste active jusqu’à la victoire et les alarmes suivantes sont traitées dans l’ordre.

- Modifier `src/main.kt` pour lancer le jeu à la sonnerie, mettre les occurrences supplémentaires en attente et autoriser l’arrêt après la dernière victoire seulement.
- Protéger la sonnerie contre l’aperçu, les rappels de l’éditeur et la fermeture normale de la fenêtre.
- Ajouter `test/AlarmeJeuTest.kt` avec une horloge et une sonnerie substituables ; vérifier aussi la compilation et l’ensemble des tests.