import kotlin.math.abs
import kotlin.random.Random
import java.text.Normalizer
import java.util.Locale

enum class NiveauDifficulte(val nom: String, val taille: Int, val nombreMots: Int) {
    FACILE("Facile", 6, 2),
    NORMAL("Normal", 8, 3),
    DIFFICILE("Difficile", 10, 5),
    EXTREME("Extrême", 12, 8)
}

private fun normaliserMot(mot: String): String =
    Normalizer.normalize(mot, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("\\s+"), "")
        .uppercase(Locale.ROOT)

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

data class CaseGrille(val ligne: Int, val colonne: Int)

data class GrilleMotsCaches(val lignes: List<String>, val mots: Set<String>)

data class PartieMotsCaches(
    val grille: GrilleMotsCaches,
    val motsTrouves: Map<String, List<CaseGrille>> = emptyMap()
) {
    val victoire: Boolean get() = motsTrouves.keys.containsAll(grille.mots)


    fun selectionner(debut: CaseGrille, fin: CaseGrille): PartieMotsCaches {
        val differenceLigne = fin.ligne - debut.ligne
        val differenceColonne = fin.colonne - debut.colonne
        // La sélection doit être une ligne, une colonne ou une diagonale parfaite
        if (differenceLigne != 0 && differenceColonne != 0 &&
            abs(differenceLigne) != abs(differenceColonne)
        ) return this

        val longueur = maxOf(abs(differenceLigne), abs(differenceColonne)) + 1
        val pasLigne = differenceLigne.compareTo(0)
        val pasColonne = differenceColonne.compareTo(0)
        // Toutes les cases entre le début et la fin
        val cases = (0 until longueur).map {
            CaseGrille(debut.ligne + it * pasLigne, debut.colonne + it * pasColonne)
        }
        // Assemble les lettres de ces cases en un texte
        val lettres = cases.map { grille.lignes[it.ligne][it.colonne] }.joinToString("")
        val mot = grille.mots.firstOrNull { it == lettres || it == lettres.reversed() } ?: return this
        if (mot in motsTrouves) return this
        return copy(motsTrouves = motsTrouves + (mot to cases))
    }
}

// Génère une nouvelle partie : choisit des mots au hasard et les place dans la grille
fun nouvellePartieMotsCaches(
    niveau: NiveauDifficulte = NiveauDifficulte.NORMAL,
    theme: ThemeMotsCaches = ThemeMotsCaches.ANIMAUX
): PartieMotsCaches {
    val taille = niveau.taille
    val admissibles = theme.vocabulaire.filter { it.length <= taille }
    val mots = admissibles.shuffled().take(niveau.nombreMots)
    val cases = Array(taille) { CharArray(taille) }
    val directions = listOf(-1 to -1, -1 to 0, -1 to 1, 0 to -1, 0 to 1, 1 to -1, 1 to 0, 1 to 1)
    val motsPlaces = mutableListOf<String>()

    for (mot in mots) {
        repeat(100) {
            if (mot !in motsPlaces) {
                val ligne = Random.nextInt(taille)
                val colonne = Random.nextInt(taille)
                val (dl, dc) = directions.random()
                val finLigne = ligne + dl * (mot.length - 1)
                val finColonne = colonne + dc * (mot.length - 1)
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
    val lignes = cases.map { ligne ->
        ligne.map { if (it == '\u0000') ('A' + Random.nextInt(26)) else it }.joinToString("")
    }
    return PartieMotsCaches(GrilleMotsCaches(lignes, motsPlaces.toSet()))
}
