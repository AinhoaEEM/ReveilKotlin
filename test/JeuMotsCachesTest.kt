import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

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

class JeuMotsCachesTest {
    @Test
    fun toutesLesCombinaisonsEtLeSecoursSontJouables() {
        for (niveau in NiveauDifficulte.entries) for (theme in ThemeMotsCaches.entries) {
            assertTrue(theme.vocabulaire.all { it.matches(Regex("[A-Z]+")) })
            assertEquals(theme.vocabulaire.size, theme.vocabulaire.toSet().size)
            for (graine in 0..9) for (essais in listOf(100, 0)) {
                val initiale = nouvellePartieMotsCaches(niveau, theme, Random(graine), essais)
                val grille = initiale.grille
                assertEquals(niveau.taille, grille.lignes.size)
                assertTrue(grille.lignes.all { it.length == niveau.taille && it.matches(Regex("[A-Z]+")) })
                assertEquals(niveau.nombreMots, grille.mots.size)
                assertTrue(grille.mots.all { it in theme.vocabulaire && it.length in 2..niveau.taille })
                assertTrue(initiale.motsTrouves.isEmpty())
                var partie = initiale
                for ((index, mot) in grille.mots.withIndex()) {
                    val selection = trouver(grille, mot)
                    assertTrue(selection != null, "$mot absent de $grille")
                    assertTrue(mot in PartieMotsCaches(grille).selectionner(selection.second, selection.first).motsTrouves)
                    partie = partie.selectionner(selection.first, selection.second)
                    assertTrue(mot in partie.motsTrouves)
                    assertEquals(index == grille.mots.size - 1, partie.victoire)
                }
            }
        }
        assertTrue(nouvellePartieMotsCaches().motsTrouves.isEmpty())
        assertEquals(
            nouvellePartieMotsCaches(NiveauDifficulte.NORMAL, ThemeMotsCaches.ANIMAUX, Random(42)),
            nouvellePartieMotsCaches(NiveauDifficulte.NORMAL, ThemeMotsCaches.ANIMAUX, Random(42))
        )
    }

    @Test
    fun validationDesGrillesEtLimitesVariables() {
        assertFailsWith<IllegalArgumentException> { GrilleMotsCaches(emptyList(), setOf("A")) }
        assertFailsWith<IllegalArgumentException> { GrilleMotsCaches(listOf("ABC", "DE"), setOf("A")) }
        assertFailsWith<IllegalArgumentException> { GrilleMotsCaches(listOf("AB", "CD"), emptySet()) }
        assertFailsWith<IllegalArgumentException> { GrilleMotsCaches(listOf("AB", "CD"), setOf("")) }
        assertFailsWith<IllegalArgumentException> { GrilleMotsCaches(listOf("AB", "CD"), setOf("ABC")) }
        assertFailsWith<IllegalArgumentException> { nouvellePartieMotsCaches(essaisParMot = -1) }
        for (niveau in NiveauDifficulte.entries) {
            val partie = nouvellePartieMotsCaches(niveau, ThemeMotsCaches.ANIMAUX, Random(1))
            assertSame(partie, partie.selectionner(CaseGrille(niveau.taille, 0), CaseGrille(0, 0)))
            assertSame(partie, partie.selectionner(CaseGrille(0, 0), CaseGrille(0, niveau.taille)))
        }
    }

    @Test
    fun directionsEtSens() {
        val grille = grillesMotsCaches.first()
        val selections = listOf(
            "SOLEIL" to (CaseGrille(0, 0) to CaseGrille(0, 5)),
            "CHAT" to (CaseGrille(1, 1) to CaseGrille(4, 1)),
            "LUNE" to (CaseGrille(3, 3) to CaseGrille(6, 6))
        )
        for ((mot, cases) in selections) {
            assertTrue(mot in PartieMotsCaches(grille).selectionner(cases.first, cases.second).motsTrouves)
            assertTrue(mot in PartieMotsCaches(grille).selectionner(cases.second, cases.first).motsTrouves)
        }
        val diagonaleInverse = GrilleMotsCaches(
            listOf("XXXCXXXX", "XXHXXXXX", "XAXXXXXX", "TXXXXXXX", "XXXXXXXX", "XXXXXXXX", "XXXXXXXX", "XXXXXXXX"),
            setOf("CHAT")
        )
        assertTrue(PartieMotsCaches(diagonaleInverse).selectionner(CaseGrille(0, 3), CaseGrille(3, 0)).victoire)
        assertTrue(PartieMotsCaches(diagonaleInverse).selectionner(CaseGrille(3, 0), CaseGrille(0, 3)).victoire)
    }

    @Test
    fun croisementsDoublonsEtVictoire() {
        val grille = GrilleMotsCaches(
            listOf("CHATXXXX", "IXXXXXXX", "EXXXXXXX", "LXXXXXXX", "XXXXXXXX", "XXXXXXXX", "XXXXXXXX", "XXXXXXXX"),
            setOf("CHAT", "CIEL")
        )
        val initiale = PartieMotsCaches(grille)
        val premier = initiale.selectionner(CaseGrille(0, 0), CaseGrille(0, 3))
        assertFalse(premier.victoire)
        assertSame(premier, premier.selectionner(CaseGrille(0, 3), CaseGrille(0, 0)))
        val victoire = premier.selectionner(CaseGrille(3, 0), CaseGrille(0, 0))
        assertTrue(victoire.victoire)
        assertTrue(CaseGrille(0, 0) in victoire.motsTrouves.getValue("CHAT"))
        assertTrue(CaseGrille(0, 0) in victoire.motsTrouves.getValue("CIEL"))
        assertTrue(initiale.motsTrouves.isEmpty())
    }

    @Test
    fun selectionsInvalides() {
        val partie = PartieMotsCaches(grillesMotsCaches.first())
        assertSame(partie, partie.selectionner(CaseGrille(-1, 0), CaseGrille(0, 0)))
        assertSame(partie, partie.selectionner(CaseGrille(0, 0), CaseGrille(8, 0)))
        assertSame(partie, partie.selectionner(CaseGrille(0, 0), CaseGrille(2, 1)))
        assertSame(partie, partie.selectionner(CaseGrille(0, 0), CaseGrille(0, 2)))
        assertSame(partie, partie.selectionner(CaseGrille(0, 0), CaseGrille(0, 0)))
        assertFalse(partie.victoire)
    }

    private fun trouver(grille: GrilleMotsCaches, mot: String): Pair<CaseGrille, CaseGrille>? {
        for (ligne in grille.lignes.indices) for (colonne in grille.lignes.indices) {
            for (dl in -1..1) for (dc in -1..1) {
                if (dl == 0 && dc == 0) continue
                val fin = CaseGrille(ligne + dl * (mot.length - 1), colonne + dc * (mot.length - 1))
                val debut = CaseGrille(ligne, colonne)
                if (mot in PartieMotsCaches(grille).selectionner(debut, fin).motsTrouves) return debut to fin
            }
        }
        return null
    }
}