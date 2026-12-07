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

enum class ThemeMotsCaches(val nom: String, mots: List<String>) {
    METIERS("Métiers", listOf("médecin", "pilote", "maçon", "avocat", "coiffeur", "boulanger", "acteur", "juge", "infirmier", "vendeur", "plombier", "pompier", "jardinier", "cuisinier", "professeur")),
    PRESIDENTS("Présidents", listOf("Macron", "Chirac", "Sarkozy", "Hollande", "Mitterrand", "De Gaulle", "Lincoln", "Obama", "Washington", "Mandela", "Roosevelt", "Kennedy", "Biden", "Trump", "Jefferson")),
    FOOTBALLEURS("Footballeurs", listOf("Zidane", "Mbappé", "Messi", "Ronaldo", "Pelé", "Henry", "Benzema", "Platini", "Griezmann", "Neymar", "Haaland", "Modric", "Kanté", "Giroud", "Maradona")),
    PAYS("Pays", listOf("France", "Brésil", "Japon", "Canada", "Chine", "Inde", "Maroc", "Sénégal", "Espagne", "Portugal", "Italie", "Allemagne", "Argentine", "Norvège", "Mexique")),
    ANIMAUX("Animaux", listOf("chat", "chien", "lion", "tigre", "zèbre", "lapin", "renard", "cheval", "girafe", "éléphant", "dauphin", "panda", "koala", "tortue", "hamster"));

    val vocabulaire: List<String> = mots.map(::normaliserMot).distinct()
}

data class CaseGrille(val ligne: Int, val colonne: Int)

data class GrilleMotsCaches(val lignes: List<String>, val mots: Set<String>) {
    init {
        require(lignes.isNotEmpty() && lignes.all { it.length == lignes.size })
        require(mots.isNotEmpty() && mots.all { it.isNotEmpty() && it.length <= lignes.size })
    }
}

data class PartieMotsCaches(
    val grille: GrilleMotsCaches,
    val motsTrouves: Map<String, List<CaseGrille>> = emptyMap()
) {
    val victoire: Boolean get() = motsTrouves.keys.containsAll(grille.mots)

    fun selectionner(debut: CaseGrille, fin: CaseGrille): PartieMotsCaches {
        if (debut.ligne !in grille.lignes.indices || debut.colonne !in grille.lignes.indices ||
            fin.ligne !in grille.lignes.indices || fin.colonne !in grille.lignes.indices
        ) return this

        val differenceLigne = fin.ligne - debut.ligne
        val differenceColonne = fin.colonne - debut.colonne
        if (differenceLigne != 0 && differenceColonne != 0 &&
            abs(differenceLigne) != abs(differenceColonne)
        ) return this

        val longueur = maxOf(abs(differenceLigne), abs(differenceColonne)) + 1
        val pasLigne = differenceLigne.compareTo(0)
        val pasColonne = differenceColonne.compareTo(0)
        val cases = (0 until longueur).map {
            CaseGrille(debut.ligne + it * pasLigne, debut.colonne + it * pasColonne)
        }
        val lettres = cases.map { grille.lignes[it.ligne][it.colonne] }.joinToString("")
        val mot = grille.mots.firstOrNull { it == lettres || it == lettres.reversed() } ?: return this
        if (mot in motsTrouves) return this
        return copy(motsTrouves = motsTrouves + (mot to cases))
    }
}

fun nouvellePartieMotsCaches(
    niveau: NiveauDifficulte = NiveauDifficulte.NORMAL,
    theme: ThemeMotsCaches = ThemeMotsCaches.ANIMAUX,
    random: Random = Random.Default,
    essaisParMot: Int = 100
): PartieMotsCaches {
    require(essaisParMot >= 0)
    val taille = niveau.taille
    val admissibles = theme.vocabulaire.filter { it.length in 2..taille }
    require(admissibles.size >= niveau.nombreMots)
    val mots = admissibles.shuffled(random).take(niveau.nombreMots)
    val cases = Array(taille) { CharArray(taille) }
    val directions = listOf(-1 to -1, -1 to 0, -1 to 1, 0 to -1, 0 to 1, 1 to -1, 1 to 0, 1 to 1)

    var placementReussi = true
    for (mot in mots) {
        var place = false
        repeat(essaisParMot) {
            if (!place) {
                val ligne = random.nextInt(taille)
                val colonne = random.nextInt(taille)
                val (dl, dc) = directions.random(random)
                val finLigne = ligne + dl * (mot.length - 1)
                val finColonne = colonne + dc * (mot.length - 1)
                if (finLigne in 0 until taille && finColonne in 0 until taille &&
                    mot.indices.all { i ->
                        val lettre = cases[ligne + i * dl][colonne + i * dc]
                        lettre == '\u0000' || lettre == mot[i]
                    }
                ) {
                    mot.indices.forEach { i -> cases[ligne + i * dl][colonne + i * dc] = mot[i] }
                    place = true
                }
            }
        }
        if (!place) {
            placementReussi = false
            break
        }
    }
    if (!placementReussi) {
        cases.forEach { it.fill('\u0000') }
        mots.forEachIndexed { ligne, mot -> mot.forEachIndexed { colonne, lettre -> cases[ligne][colonne] = lettre } }
    }
    val lignes = cases.map { ligne ->
        ligne.map { if (it == '\u0000') ('A' + random.nextInt(26)) else it }.joinToString("")
    }
    return PartieMotsCaches(GrilleMotsCaches(lignes, mots.toSet()))
}