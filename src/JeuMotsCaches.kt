import kotlin.math.abs
import kotlin.random.Random
import java.text.Normalizer     // sert à retirer les accents
import java.util.Locale

// Les 4 niveaux : nom affiché, taille de la grille (taille x taille) et nombre de mots à trouver
enum class NiveauDifficulte(val nom: String, val taille: Int, val nombreMots: Int) {
    FACILE("Facile", 6, 2),
    NORMAL("Normal", 8, 3),
    DIFFICILE("Difficile", 10, 5),
    EXTREME("Extrême", 12, 8)
}

// Prépare un mot pour la grille : "Éléphant" -> "ELEPHANT"
private fun normaliserMot(mot: String): String =
    Normalizer.normalize(mot, Normalizer.Form.NFD)   // sépare les lettres de leurs accents
        .replace(Regex("\\p{M}+"), "")               // supprime les accents
        .replace(Regex("\\s+"), "")                  // supprime les espaces ("De Gaulle" -> "DeGaulle")
        .uppercase(Locale.ROOT)                      // met en majuscules

// Les thèmes : chaque thème a un nom et une liste de mots
enum class ThemeMotsCaches(val nom: String, mots: List<String>) {
    METIERS("Métiers", listOf("médecin", "pilote", "maçon", "avocat", "coiffeur", "boulanger", "acteur", "juge", "infirmier", "vendeur", "plombier", "pompier", "jardinier", "cuisinier", "professeur")),
    PRESIDENTS("Présidents", listOf("Macron", "Chirac", "Sarkozy", "Hollande", "Mitterrand", "De Gaulle", "Lincoln", "Obama", "Washington", "Mandela", "Roosevelt", "Kennedy", "Biden", "Trump", "Jefferson")),
    FOOTBALLEURS("Footballeurs", listOf("Zidane", "Mbappé", "Messi", "Ronaldo", "Pelé", "Henry", "Benzema", "Platini", "Griezmann", "Neymar", "Haaland", "Modric", "Kanté", "Giroud", "Maradona")),
    PAYS("Pays", listOf("France", "Brésil", "Japon", "Canada", "Chine", "Inde", "Maroc", "Sénégal", "Espagne", "Portugal", "Italie", "Allemagne", "Argentine", "Norvège", "Mexique")),
    ANIMAUX("Animaux", listOf("chat", "chien", "lion", "tigre", "zèbre", "lapin", "renard", "cheval", "girafe", "éléphant", "dauphin", "panda", "koala", "tortue", "hamster"));

    // Mots normalisés (sans accents, en majuscules, sans doublons)
    val vocabulaire: List<String> = mots.map(::normaliserMot).distinct()
}

// Une case de la grille, repérée par sa ligne et sa colonne
data class CaseGrille(val ligne: Int, val colonne: Int)

// La grille : une liste de lignes de texte (ex : "ABCDEF") et l'ensemble des mots cachés
data class GrilleMotsCaches(val lignes: List<String>, val mots: Set<String>)

// Une partie en cours : la grille + les mots déjà trouvés (avec leurs cases, pour les colorer en vert)
// Immuable : chaque action renvoie une NOUVELLE partie, ce qui permet à Compose de détecter le changement
data class PartieMotsCaches(
    val grille: GrilleMotsCaches,
    val motsTrouves: Map<String, List<CaseGrille>> = emptyMap()
) {
    // Victoire = tous les mots de la grille ont été trouvés
    val victoire: Boolean get() = motsTrouves.keys.containsAll(grille.mots)

    // Gère un clic "première lettre -> dernière lettre". Renvoie la nouvelle partie,
    // ou "this" (la même partie) si la sélection ne correspond à aucun mot.
    fun selectionner(debut: CaseGrille, fin: CaseGrille): PartieMotsCaches {
        val differenceLigne = fin.ligne - debut.ligne
        val differenceColonne = fin.colonne - debut.colonne
        // La sélection doit être une ligne, une colonne ou une diagonale parfaite
        if (differenceLigne != 0 && differenceColonne != 0 &&
            abs(differenceLigne) != abs(differenceColonne)
        ) return this

        val longueur = maxOf(abs(differenceLigne), abs(differenceColonne)) + 1
        // compareTo(0) donne -1, 0 ou 1 : le sens de déplacement sur chaque axe
        val pasLigne = differenceLigne.compareTo(0)
        val pasColonne = differenceColonne.compareTo(0)
        // Toutes les cases entre le début et la fin
        val cases = (0 until longueur).map {
            CaseGrille(debut.ligne + it * pasLigne, debut.colonne + it * pasColonne)
        }
        // Assemble les lettres de ces cases en un texte
        val lettres = cases.map { grille.lignes[it.ligne][it.colonne] }.joinToString("")
        // Le mot peut être sélectionné à l'endroit ou à l'envers
        val mot = grille.mots.firstOrNull { it == lettres || it == lettres.reversed() } ?: return this
        if (mot in motsTrouves) return this      // déjà trouvé
        // copy() crée la nouvelle partie avec le mot ajouté (mot to cases = une entrée de Map)
        return copy(motsTrouves = motsTrouves + (mot to cases))
    }
}

// Génère une nouvelle partie : choisit des mots au hasard et les place dans la grille
fun nouvellePartieMotsCaches(
    niveau: NiveauDifficulte = NiveauDifficulte.NORMAL,
    theme: ThemeMotsCaches = ThemeMotsCaches.ANIMAUX
): PartieMotsCaches {
    val taille = niveau.taille
    // Seuls les mots qui rentrent dans la grille sont utilisables
    val admissibles = theme.vocabulaire.filter { it.length <= taille }
    // shuffled = mélange ; take(n) = garde les n premiers
    val mots = admissibles.shuffled().take(niveau.nombreMots)
    // Tableau 2D de caractères ; '\u0000' = case vide
    val cases = Array(taille) { CharArray(taille) }
    // Les 8 directions possibles (ligne, colonne) : horizontales, verticales et diagonales
    val directions = listOf(-1 to -1, -1 to 0, -1 to 1, 0 to -1, 0 to 1, 1 to -1, 1 to 0, 1 to 1)
    // Seuls les mots réellement placés seront à trouver : la grille est donc toujours gagnable
    val motsPlaces = mutableListOf<String>()

    for (mot in mots) {
        // On essaie 100 positions au hasard
        repeat(100) {
            if (mot !in motsPlaces) {
                val ligne = Random.nextInt(taille)
                val colonne = Random.nextInt(taille)
                val (dl, dc) = directions.random()    // déstructuration d'un Pair
                val finLigne = ligne + dl * (mot.length - 1)
                val finColonne = colonne + dc * (mot.length - 1)
                // Le mot doit rester dans la grille ET chaque case doit être vide ou contenir déjà la même lettre
                if (finLigne in 0 until taille && finColonne in 0 until taille &&
                    mot.indices.all { i ->
                        val lettre = cases[ligne + i * dl][colonne + i * dc]
                        lettre == '\u0000' || lettre == mot[i]
                    }
                ) {
                    mot.indices.forEach { i -> cases[ligne + i * dl][colonne + i * dc] = mot[i] }
                    motsPlaces.add(mot)
                }
            }
        }
    }
    // Remplit les cases vides avec des lettres de A à Z, puis transforme chaque ligne en texte
    val lignes = cases.map { ligne ->
        ligne.map { if (it == '\u0000') ('A' + Random.nextInt(26)) else it }.joinToString("")
    }
    return PartieMotsCaches(GrilleMotsCaches(lignes, motsPlaces.toSet()))
}
