import ru.titovtima.musicTheory.Chord
import ru.titovtima.musicTheory.Key
import ru.titovtima.musicTheory.Note
import ru.titovtima.musicTheory.NoteWithOctave
import javax.sound.midi.MidiSystem


const val SILENCE = -1

fun note(nom: String, octave: Int): Int =
    NoteWithOctave(Note(nom), octave).noteId


fun accord(nom: String, octave: Int): List<Int> {
    val chord = Chord(nom)
    val racine = chord.note.noteId + 12 * octave
    val ecarts = when (chord.type) {
        "" -> listOf(0, 4, 7)
        "m" -> listOf(0, 3, 7)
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

fun gamme(nomTonalite: String, octave: Int): List<Int> {
    val tonalite = Key(nomTonalite)
    val depart = tonalite.tonic.noteId + 12 * octave
    return tonalite.mode.degrees.map { depart + it } + (depart + 12)   // + l'octave finale
}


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


object Sonnerie {

    @Volatile
    private var enCours = false

    @Volatile
    private var choix = TypeSonnerie.BOITE_A_MUSIQUE


    fun liste(): List<String> = TypeSonnerie.entries.map { it.nom }


    fun demarrer(nom: String) {

        choix = TypeSonnerie.entries.firstOrNull { it.nom == nom } ?: TypeSonnerie.entries.first()
        if (enCours) return
        enCours = true
        val thread = Thread { jouer() }
        thread.isDaemon = true
        thread.start()
    }

    fun arreter() {
        enCours = false
    }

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
                            Thread.sleep(type.dureeNoteMs.toLong())
                        } else {
                            val midi = idNote + 12 // octave 4 = Do central (MIDI 60)
                            canal.noteOn(midi, 100)
                            Thread.sleep(type.dureeNoteMs.toLong())
                            canal.noteOff(midi)
                        }
                    }
                    if (enCours) Thread.sleep(400)
                }
                canal.allNotesOff()
            } finally {
                synthe.close()
            }
        } catch (e: Exception) {
            println("Erreur sonnerie : ${e.message}")
            enCours = false
        }
    }
}
