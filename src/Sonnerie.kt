import ru.titovtima.musicTheory.Chord
import ru.titovtima.musicTheory.Key
import ru.titovtima.musicTheory.Note
import ru.titovtima.musicTheory.NoteWithOctave
import javax.sound.midi.MidiSystem

// ---------- Outils basés sur la bibliothèque MusicTheory ----------

// Valeur spéciale = un silence
const val SILENCE = -1

// Une note à partir de son nom et de son octave. Ex : note("C", 5)
fun note(nom: String, octave: Int): Int =
    NoteWithOctave(Note(nom), octave).noteId

// Les notes d'un accord. Ex : accord("Am", 4) donne La, Do, Mi
// Les notes d'un accord. Ex : accord("Am", 4) donne La, Do, Mi
// La bibliothèque lit le nom de l'accord (note de départ + type),
// et on ajoute les écarts en demi-tons selon le type d'accord
fun accord(nom: String, octave: Int): List<Int> {
    val chord = Chord(nom)
    val racine = chord.note.noteId + 12 * octave
    val ecarts = when (chord.type) {
        "" -> listOf(0, 4, 7)         // majeur
        "m" -> listOf(0, 3, 7)        // mineur
        "7" -> listOf(0, 4, 7, 10)
        "m7" -> listOf(0, 3, 7, 10)
        "maj7" -> listOf(0, 4, 7, 11)
        "dim" -> listOf(0, 3, 6)
        "sus4" -> listOf(0, 5, 7)
        "sus2" -> listOf(0, 2, 7)
        else -> listOf(0, 4, 7)
    }
    return ecarts.map { racine + it }
}

// Les notes d'une gamme. Ex : gamme("C", 5) = do ré mi fa sol la si do
fun gamme(nomTonalite: String, octave: Int): List<Int> {
    val tonalite = Key(nomTonalite)
    val depart = tonalite.tonic.noteId + 12 * octave
    return tonalite.mode.degrees.map { depart + it } + (depart + 12)
}

// ---------- Les sonneries ----------

// Un nom, un instrument MIDI, des notes (venant de MusicTheory) et la durée d'une note
// Instruments MIDI : 0 piano, 10 boîte à musique, 11 vibraphone, 12 marimba, 73 flûte, 80 son électronique
// Pour ajouter une sonnerie, ajoute une ligne ici
enum class TypeSonnerie(val nom: String, val instrument: Int, val notes: List<Int>, val dureeNoteMs: Int) {
    BOITE_A_MUSIQUE(
        "Boîte à musique", 10,
        accord("C", 5) + accord("C", 5).reversed(),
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

// ---------- Le lecteur de son (synthétiseur MIDI de Java) ----------

object Sonnerie {
    @Volatile
    private var enCours = false

    @Volatile
    private var choix = TypeSonnerie.BOITE_A_MUSIQUE

    // Sert à arrêter proprement l'ancien son quand on en relance un autre
    @Volatile
    private var ticket = 0
    private var threadCourant: Thread? = null

    // Les noms des sonneries disponibles
    fun liste(): List<String> = TypeSonnerie.entries.map { it.nom }

    // Lance la sonnerie en boucle. Si elle joue déjà, change juste de sonnerie.
    @Synchronized
    fun demarrer(nom: String) {
        choix = TypeSonnerie.entries.firstOrNull { it.nom == nom } ?: TypeSonnerie.entries.first()
        if (enCours) return
        enCours = true
        ticket++
        val monTicket = ticket
        val ancienThread = threadCourant

        // Thread = le son tourne en parallèle, l'appli ne se fige pas
        val thread = Thread {
            try {
                ancienThread?.join()
                if (!enCours || monTicket != ticket) return@Thread
                val synthe = MidiSystem.getSynthesizer()
                try {
                    synthe.open()
                    val canal = synthe.channels[0]
                    var instrumentActuel = -1

                    while (enCours && monTicket == ticket) {
                        val type = choix
                        if (type.instrument != instrumentActuel) {
                            canal.programChange(type.instrument)
                            instrumentActuel = type.instrument
                        }
                        for (idNote in type.notes) {
                            if (!enCours || monTicket != ticket) break
                            if (idNote == SILENCE) {
                                Thread.sleep(type.dureeNoteMs.toLong())
                            } else {
                                val midi = idNote + 12 // octave 4 = Do central (MIDI 60)
                                canal.noteOn(midi, 100)
                                Thread.sleep(type.dureeNoteMs.toLong())
                                canal.noteOff(midi)
                            }
                        }
                        if (enCours && monTicket == ticket) Thread.sleep(400)
                    }
                    canal.allNotesOff()
                } finally {
                    synthe.close()
                }
            } catch (e: Exception) {
                println("Erreur sonnerie : ${e.message}")
                synchronized(this) {
                    if (monTicket == ticket) enCours = false
                }
            }
        }
        thread.isDaemon = true
        threadCourant = thread
        thread.start()
    }

    @Synchronized
    fun arreter() {
        enCours = false
        ticket++
    }
}