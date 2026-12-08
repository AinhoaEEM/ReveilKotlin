// Classes de la bibliothèque MusicTheory (déclarée dans module.yaml)
import ru.titovtima.musicTheory.Chord
import ru.titovtima.musicTheory.Key
import ru.titovtima.musicTheory.Note
import ru.titovtima.musicTheory.NoteWithOctave
// API MIDI de Java : synthétiseur intégré pour jouer des sons
import javax.sound.midi.MidiSystem

// ---------- Outils basés sur la bibliothèque MusicTheory ----------

// Valeur spéciale = un silence
const val SILENCE = -1

// Une note à partir de son nom et de son octave. Ex : note("C", 5)
fun note(nom: String, octave: Int): Int =
    NoteWithOctave(Note(nom), octave).noteId

// Les notes d'un accord. Ex : accord("Am", 4) donne La, Do, Mi
// On ajoute des écarts en demi-tons à la note de départ, selon le type d'accord
fun accord(nom: String, octave: Int): List<Int> {
    val chord = Chord(nom)
    val racine = chord.note.noteId + 12 * octave        // 12 demi-tons par octave
    // "when" = équivalent du switch, mais renvoie une valeur
    val ecarts = when (chord.type) {
        "" -> listOf(0, 4, 7)         // majeur
        "m" -> listOf(0, 3, 7)        // mineur
        "7" -> listOf(0, 4, 7, 10)
        "m7" -> listOf(0, 3, 7, 10)
        "maj7" -> listOf(0, 4, 7, 11)
        "dim" -> listOf(0, 3, 6)
        "sus4" -> listOf(0, 5, 7)
        "sus2" -> listOf(0, 2, 7)
        else -> listOf(0, 4, 7)       // type inconnu : majeur par défaut
    }
    return ecarts.map { racine + it }    // map : transforme chaque écart en une vraie note
}

// Les notes d'une gamme. Ex : gamme("C", 5) = do ré mi fa sol la si do
fun gamme(nomTonalite: String, octave: Int): List<Int> {
    val tonalite = Key(nomTonalite)
    val depart = tonalite.tonic.noteId + 12 * octave
    return tonalite.mode.degrees.map { depart + it } + (depart + 12)   // + l'octave finale
}

// ---------- Les sonneries ----------

// Un nom, un instrument MIDI, des notes et la durée d'une note
// Instruments MIDI : 0 piano, 10 boîte à musique, 11 vibraphone, 12 marimba, 73 flûte, 80 son électronique
// Pour ajouter une sonnerie, ajoute une ligne ici
enum class TypeSonnerie(val nom: String, val instrument: Int, val notes: List<Int>, val dureeNoteMs: Int) {
    BOITE_A_MUSIQUE(
        "Boîte à musique", 10,
        accord("C", 5) + accord("C", 5).reversed(),     // montée puis descente
        300
    ),
    PIANO_DOUX(
        "Piano doux", 0,
        accord("Am", 4) + accord("Am", 4).reversed(),
        500
    ),
    MARIMBA(
        "Marimba (gamme de Do)", 12,
        gamme("C", 5),
        180
    ),
    VIBRAPHONE(
        "Vibraphone (gamme de La mineur)", 11,
        gamme("Am", 4),
        250
    ),
    FLUTE(
        "Flûte", 73,
        accord("G", 5) + accord("G", 5).reversed(),
        300
    ),
    BIP(
        "Bip électronique", 80,
        listOf(note("A", 5), SILENCE, note("A", 5), SILENCE),
        120
    )
}

// ---------- Le lecteur de son ----------

// "object" = singleton : une seule instance dans toute l'appli (Sonnerie.demarrer() directement)
object Sonnerie {
    // @Volatile : la valeur est visible tout de suite par tous les threads
    // (le thread du son et celui de l'interface)
    @Volatile
    private var enCours = false

    @Volatile
    private var choix = TypeSonnerie.BOITE_A_MUSIQUE

    // Les noms des sonneries disponibles
    fun liste(): List<String> = TypeSonnerie.entries.map { it.nom }

    // Lance la sonnerie en boucle. Si elle joue déjà, change juste de sonnerie.
    fun demarrer(nom: String) {
        // Cherche la sonnerie par son nom ; sinon (?:) prend la première
        choix = TypeSonnerie.entries.firstOrNull { it.nom == nom } ?: TypeSonnerie.entries.first()
        if (enCours) return     // la boucle relira "choix" toute seule
        enCours = true
        // Thread = le son tourne en parallèle, l'appli ne se fige pas
        val thread = Thread { jouer() }
        thread.isDaemon = true  // ne bloque pas la fermeture de l'appli
        thread.start()
    }

    // Arrête la sonnerie : la boucle voit enCours = false et se termine
    fun arreter() {
        enCours = false
    }

    // Boucle du son (exécutée dans le thread)
    private fun jouer() {
        try {
            val synthe = MidiSystem.getSynthesizer()   // synthétiseur logiciel de Java
            try {
                synthe.open()
                val canal = synthe.channels[0]
                var instrumentActuel = -1

                while (enCours) {
                    val type = choix
                    // On ne change d'instrument que s'il est différent
                    if (type.instrument != instrumentActuel) {
                        canal.programChange(type.instrument)
                        instrumentActuel = type.instrument
                    }
                    for (idNote in type.notes) {
                        if (!enCours) break
                        if (idNote == SILENCE) {
                            Thread.sleep(type.dureeNoteMs.toLong())    // pause
                        } else {
                            val midi = idNote + 12 // octave 4 = Do central (MIDI 60)
                            canal.noteOn(midi, 100)                    // joue la note
                            Thread.sleep(type.dureeNoteMs.toLong())    // la laisse sonner
                            canal.noteOff(midi)                        // coupe la note
                        }
                    }
                    if (enCours) Thread.sleep(400)    // pause entre deux répétitions
                }
                canal.allNotesOff()
            } finally {
                synthe.close()    // libère toujours le synthétiseur, même en cas d'erreur
            }
        } catch (e: Exception) {
            println("Erreur sonnerie : ${e.message}")
            enCours = false
        }
    }
}
