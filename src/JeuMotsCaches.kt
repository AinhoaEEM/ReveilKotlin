import kotlin.math.abs
import kotlin.random.Random

data class CaseGrille(val ligne: Int, val colonne: Int)

data class GrilleMotsCaches(val lignes: List<String>, val mots: Set<String>) {
    init {
        require(lignes.size == 8 && lignes.all { it.length == 8 })
        require(mots.isNotEmpty() && mots.all { it.isNotEmpty() })
    }
}

data class PartieMotsCaches(
    val grille: GrilleMotsCaches,
    val motsTrouves: Map<String, List<CaseGrille>> = emptyMap()
) {
    val victoire: Boolean get() = motsTrouves.keys.containsAll(grille.mots)

    fun selectionner(debut: CaseGrille, fin: CaseGrille): PartieMotsCaches {
        if (debut.ligne !in 0..7 || debut.colonne !in 0..7 ||
            fin.ligne !in 0..7 || fin.colonne !in 0..7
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

val grillesMotsCaches = listOf(
    GrilleMotsCaches(
        listOf("SOLEILQR", "ACBDXFGH", "IHJKLMNO", "PAXLQRST", "UTVWUXYZ", "ABCDENGN", "HIJKLMEN", "OPQRSTUV"),
        setOf("SOLEIL", "CHAT", "LUNE")
    ),
    GrilleMotsCaches(
        listOf("POMMEABO", "CDEFGHII", "JKLLMNOS", "PQRXUVTE", "UVWXYNZA", "ABCDEFEU", "HIJKLMNO", "QRSTUVWX"),
        setOf("POMME", "OISEAU", "LUNE")
    )
)

fun nouvellePartieMotsCaches(random: Random = Random.Default): PartieMotsCaches =
    PartieMotsCaches(grillesMotsCaches.random(random))