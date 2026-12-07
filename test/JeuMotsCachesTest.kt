import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class JeuMotsCachesTest {
    @Test
    fun toutesLesGrillesSontJouables() {
        assertTrue(grillesMotsCaches.size > 1)
        for (grille in grillesMotsCaches) {
            assertEquals(8, grille.lignes.size)
            assertTrue(grille.lignes.all { it.length == 8 })
            assertEquals(3, grille.mots.size)
            var partie = PartieMotsCaches(grille)
            for (mot in grille.mots) {
                val selection = trouver(grille, mot)
                assertTrue(selection != null, "$mot absent de $grille")
                partie = partie.selectionner(selection.first, selection.second)
                assertTrue(mot in partie.motsTrouves)
            }
            assertTrue(partie.victoire)
        }
        assertTrue(nouvellePartieMotsCaches(Random(1)).motsTrouves.isEmpty())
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
        for (ligne in 0..7) for (colonne in 0..7) {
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