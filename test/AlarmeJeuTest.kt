import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import java.time.LocalDateTime
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AlarmeJeuTest {
    private var maintenant = LocalDateTime.of(2026, 12, 7, 7, 0)
    private val evenements = mutableListOf<String>()
    private val etat = EtatReveil(
        horloge = { maintenant },
        demarrerSon = { evenements.add("démarrer:$it") },
        arreterSon = { evenements.add("arrêter") },
        creerPartie = { PartieMotsCaches(grillesMotsCaches.first()) }
    )
    private val premiere = Alarme("07:00", "Lun", true, "piano")
    private val deuxieme = Alarme("07:00", "Lun", true, "flûte")
    private val suivante = Alarme("07:01", "Lun", true, "bip")

    @Test
    fun apercuProtegeEtFermetureInterditeJusquaLaVictoire() {
        assertTrue(etat.fermetureAutorisee)
        etat.demarrerApercu("aperçu")
        etat.verifierAlarmes(listOf(premiere)) { evenements.add("fermer édition") }
        assertEquals(listOf("démarrer:aperçu", "fermer édition", "arrêter", "démarrer:piano"), evenements)
        assertTrue(etat.alarmeActive)
        assertFalse(etat.fermetureAutorisee)
        val occurrence = assertNotNull(etat.occurrence)
        etat.arreterApercu()
        etat.demarrerApercu("ancien rappel")
        etat.validerVictoire(occurrence.id)
        assertEquals(4, evenements.size)
        assertFalse(etat.fermetureAutorisee)

        resoudre()
        assertTrue(etat.fermetureAutorisee)
        assertFalse(etat.alarmeActive)
        assertEquals("arrêter", evenements.last())
        assertEquals(5, evenements.size)
    }

    @Test
    fun fileOrdonneeEtOccurrencesUniques() {
        val alarmes = listOf(premiere, deuxieme, suivante, Alarme("07:00", "Mar", true), Alarme("07:00", "Lun", false))
        etat.verifierAlarmes(alarmes) { evenements.add("fermer édition") }
        val premiereOccurrence = assertNotNull(etat.occurrence)
        etat.verifierAlarmes(alarmes) { error("déclenchement en double") }
        maintenant = maintenant.plusMinutes(1)
        etat.verifierAlarmes(alarmes) { error("l'édition est déjà fermée") }
        etat.verifierAlarmes(alarmes) { error("déclenchement en double") }
        assertEquals(premiereOccurrence, etat.occurrence)

        resoudre()
        val secondeOccurrence = assertNotNull(etat.occurrence)
        assertEquals(deuxieme, secondeOccurrence.alarme)
        assertNotEquals(premiereOccurrence.id, secondeOccurrence.id)
        assertTrue(secondeOccurrence.partie.motsTrouves.isEmpty())
        etat.validerVictoire(premiereOccurrence.id)
        assertEquals(secondeOccurrence, etat.occurrence)
        assertEquals(listOf("fermer édition", "démarrer:piano"), evenements)
        resoudre()
        val troisiemeOccurrence = assertNotNull(etat.occurrence)
        assertEquals(suivante, troisiemeOccurrence.alarme)
        assertNotEquals(secondeOccurrence.id, troisiemeOccurrence.id)
        assertTrue(troisiemeOccurrence.partie.motsTrouves.isEmpty())
        assertEquals(2, evenements.size)
        resoudre()
        assertEquals(listOf("fermer édition", "démarrer:piano", "arrêter"), evenements)
        assertTrue(etat.fermetureAutorisee)

        maintenant = maintenant.minusMinutes(1)
        etat.verifierAlarmes(alarmes) { error("minute déjà déclenchée") }
        assertFalse(etat.alarmeActive)
    }

    @Test
    fun progressionConserveeEtRappelsObsoletesIgnores() {
        etat.verifierAlarmes(listOf(premiere, deuxieme)) {}
        val occurrence = assertNotNull(etat.occurrence)
        val partie = occurrence.partie.selectionner(CaseGrille(0, 0), CaseGrille(0, 5))
        etat.modifierPartie(occurrence.id, partie)
        assertEquals(setOf("SOLEIL"), assertNotNull(etat.occurrence).partie.motsTrouves.keys)
        etat.verifierAlarmes(listOf(premiere, deuxieme)) {}
        assertEquals(partie, assertNotNull(etat.occurrence).partie)
        resoudre()
        val prochaine = assertNotNull(etat.occurrence)
        etat.modifierPartie(occurrence.id, partie)
        etat.validerVictoire(occurrence.id)
        assertEquals(prochaine, etat.occurrence)
        assertFalse(prochaine.partie.victoire)
        assertTrue(prochaine.partie.motsTrouves.isEmpty())
    }

    @Test
    fun nouvelleDateEtApercuSansAlarme() {
        etat.demarrerApercu("aperçu")
        etat.arreterApercu()
        etat.verifierAlarmes(listOf(premiere)) {}
        resoudre()
        maintenant = maintenant.plusWeeks(1)
        etat.verifierAlarmes(listOf(premiere)) {}
        assertTrue(etat.alarmeActive)
        assertEquals(listOf("démarrer:aperçu", "arrêter", "démarrer:piano", "arrêter", "démarrer:piano"), evenements)
    }

    @Test
    fun recompositionConserveLaPartieEtNouvelleOccurrenceReinitialiseLeDialogue() = runBlocking {
        val horlogeImages = BroadcastFrameClock()
        val recomposer = Recomposer(coroutineContext + horlogeImages)
        val travail = launch(horlogeImages) { recomposer.runRecomposeAndApplyChanges() }
        val composition = Composition(object : AbstractApplier<Unit>(Unit) {
            override fun insertTopDown(index: Int, instance: Unit) {}
            override fun insertBottomUp(index: Int, instance: Unit) {}
            override fun remove(index: Int, count: Int) {}
            override fun move(from: Int, to: Int, count: Int) {}
            override fun onClear() {}
        }, recomposer)
        val rafraichissement = mutableStateOf(0)
        var partieAffichee: PartieMotsCaches? = null
        var etatDialogue: Any? = null

        suspend fun recomposer() {
            Snapshot.sendApplyNotifications()
            withTimeout(5_000) {
                while (!horlogeImages.hasAwaiters) yield()
                horlogeImages.sendFrame(0)
                recomposer.awaitIdle()
            }
        }

        try {
            etat.verifierAlarmes(listOf(premiere, deuxieme)) {}
            val initiale = assertNotNull(etat.occurrence)
            composition.setContent {
                rafraichissement.value
                val occurrence = etat.occurrence
                if (occurrence != null) key(occurrence.id) {
                    etatDialogue = remember { Any() }
                    partieAffichee = occurrence.partie
                }
            }
            val premierDialogue = etatDialogue
            val partie = initiale.partie.selectionner(CaseGrille(0, 0), CaseGrille(0, 5))
            etat.modifierPartie(initiale.id, partie)
            rafraichissement.value++
            recomposer()
            assertEquals(partie, partieAffichee)
            assertTrue(premierDialogue === etatDialogue)

            resoudre()
            recomposer()
            assertTrue(premierDialogue !== etatDialogue)
            assertTrue(assertNotNull(partieAffichee).motsTrouves.isEmpty())
        } finally {
            composition.dispose()
            recomposer.close()
            travail.cancelAndJoin()
        }
    }

    private fun resoudre() {
        val occurrence = assertNotNull(etat.occurrence)
        var partie = occurrence.partie
        partie = partie.selectionner(CaseGrille(0, 0), CaseGrille(0, 5))
        partie = partie.selectionner(CaseGrille(1, 1), CaseGrille(4, 1))
        partie = partie.selectionner(CaseGrille(3, 3), CaseGrille(6, 6))
        assertTrue(partie.victoire)
        etat.modifierPartie(occurrence.id, partie)
        etat.validerVictoire(occurrence.id)
    }
}