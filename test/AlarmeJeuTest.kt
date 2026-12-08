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
import kotlin.random.Random

class AlarmeJeuTest {
    private var maintenant = LocalDateTime.of(2026, 12, 7, 7, 0)
    private val evenements = mutableListOf<String>()
    private val etat = EtatReveil(
        horloge = { maintenant },
        demarrerSon = { evenements.add("démarrer:$it") },
        arreterSon = { evenements.add("arrêter") },
        creerPartie = { _, _ -> PartieMotsCaches(grillesMotsCaches.first()) }
    )
    private val premiere = Alarme("07:00", "Lun", true, "piano")
    private val deuxieme = Alarme("07:00", "Lun", true, "flûte")
    private val suivante = Alarme("07:01", "Lun", true, "bip")

    @Test
    fun declenchementUniquementLesJoursSelectionnes() {
        fun verifierChaqueJour(jours: Set<String>) {
            val alarme = premiere.copy(jours = formaterJours(jours))
            for ((index, jour) in joursSemaine.withIndex()) {
                val date = LocalDateTime.of(2026, 12, 7, 7, 0).plusDays(index.toLong())
                val reveil = EtatReveil(
                    horloge = { date },
                    demarrerSon = {},
                    arreterSon = {},
                    creerPartie = { _, _ -> PartieMotsCaches(grillesMotsCaches.first()) }
                )
                reveil.verifierAlarmes(listOf(alarme)) {}
                assertEquals(jour in jours, reveil.alarmeActive, "Déclenchement pour $jour avec ${alarme.jours}")
            }
        }

        val selection = setOf("Lun", "Mer", "Dim")
        verifierChaqueJour(selection)
        verifierChaqueJour(selection - "Mer")
        verifierChaqueJour(emptySet())
    }

    @Test
    fun reglagesParDefautEtConservationLorsDesModifications() {
        val defaut = Alarme("08:00", "Lun", true)
        assertEquals(NiveauDifficulte.NORMAL, defaut.niveau)
        assertEquals(ThemeMotsCaches.ANIMAUX, defaut.theme)
        val modifiee = defaut.copy(niveau = NiveauDifficulte.EXTREME, theme = ThemeMotsCaches.PAYS)
        val autre = defaut.copy(niveau = NiveauDifficulte.FACILE, theme = ThemeMotsCaches.METIERS)
        assertEquals(NiveauDifficulte.EXTREME, modifiee.copy(heure = "09:00", active = false).niveau)
        assertEquals(ThemeMotsCaches.PAYS, modifiee.copy(sonnerie = "piano").theme)
        assertEquals(NiveauDifficulte.FACILE, autre.niveau)
        assertEquals(ThemeMotsCaches.METIERS, autre.theme)
        assertEquals(NiveauDifficulte.NORMAL, defaut.niveau)
        assertEquals(ThemeMotsCaches.ANIMAUX, defaut.theme)
    }

    @Test
    fun chaqueOccurrenceConserveSesReglagesEtSaPartieEnAttente() {
        val choix = mutableListOf<Pair<NiveauDifficulte, ThemeMotsCaches>>()
        val parties = mutableListOf<PartieMotsCaches>()
        val reveil = EtatReveil(
            horloge = { maintenant },
            demarrerSon = { evenements.add("démarrer:$it") },
            arreterSon = { evenements.add("arrêter") },
            creerPartie = { niveau, theme ->
                choix.add(niveau to theme)
                nouvellePartieMotsCaches(niveau, theme, Random(choix.size), 0).also { parties.add(it) }
            }
        )
        val a = premiere.copy(niveau = NiveauDifficulte.FACILE, theme = ThemeMotsCaches.METIERS)
        val b = deuxieme.copy(niveau = NiveauDifficulte.EXTREME, theme = ThemeMotsCaches.PAYS)
        val c = suivante.copy(niveau = NiveauDifficulte.DIFFICILE, theme = ThemeMotsCaches.FOOTBALLEURS)
        val alarmes = mutableListOf(a, b, c)
        reveil.verifierAlarmes(alarmes) {}
        assertEquals(listOf(a.niveau to a.theme, b.niveau to b.theme), choix)
        val premiereOccurrence = assertNotNull(reveil.occurrence)
        assertTrue(premiereOccurrence.partie === parties[0])
        alarmes[1] = b.copy(theme = ThemeMotsCaches.ANIMAUX)
        maintenant = maintenant.plusMinutes(1)
        reveil.verifierAlarmes(alarmes) {}
        assertEquals(listOf(a.niveau to a.theme, b.niveau to b.theme, c.niveau to c.theme), choix)

        fun terminer() {
            val occurrence = assertNotNull(reveil.occurrence)
            var partie = occurrence.partie
            partie.grille.mots.forEachIndexed { ligne, mot ->
                partie = partie.selectionner(CaseGrille(ligne, 0), CaseGrille(ligne, mot.length - 1))
            }
            assertTrue(partie.victoire)
            reveil.modifierPartie(occurrence.id, partie)
            reveil.validerVictoire(occurrence.id)
        }

        terminer()
        val seconde = assertNotNull(reveil.occurrence)
        assertEquals(b, seconde.alarme)
        assertTrue(seconde.partie === parties[1])
        assertEquals(12, seconde.partie.grille.lignes.size)
        assertTrue(seconde.partie.grille.mots.all { it in ThemeMotsCaches.PAYS.vocabulaire })
        reveil.validerVictoire(premiereOccurrence.id)
        assertEquals(seconde, reveil.occurrence)
        terminer()
        val troisieme = assertNotNull(reveil.occurrence)
        assertEquals(c, troisieme.alarme)
        assertTrue(troisieme.partie === parties[2])
        assertEquals(listOf("démarrer:piano"), evenements)
        terminer()
        assertTrue(reveil.fermetureAutorisee)
        assertEquals(listOf("démarrer:piano", "arrêter"), evenements)
        assertEquals(3, choix.size)
    }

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