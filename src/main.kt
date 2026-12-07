import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

// Une alarme = une heure, des jours, un état et le nom de la sonnerie
// (sonnerie vide = la première sonnerie de la liste)
data class Alarme(
    val heure: String,
    val jours: String,
    val active: Boolean,
    val sonnerie: String = "",
    val niveau: NiveauDifficulte = NiveauDifficulte.NORMAL,
    val theme: ThemeMotsCaches = ThemeMotsCaches.ANIMAUX
)

val Fond = Color(0xFF3D3B96)
val Jaune = Color(0xFFFFC233)

// Donne le jour d'aujourd'hui, écrit comme dans les alarmes
fun jourAujourdhui(date: LocalDate = LocalDate.now()): String = when (date.dayOfWeek) {
    DayOfWeek.MONDAY -> "Lun"
    DayOfWeek.TUESDAY -> "Mar"
    DayOfWeek.WEDNESDAY -> "Mer"
    DayOfWeek.THURSDAY -> "Jeu"
    DayOfWeek.FRIDAY -> "Ven"
    DayOfWeek.SATURDAY -> "Sam"
    DayOfWeek.SUNDAY -> "Dim"
}

data class OccurrenceAlarme(val id: Long, val alarme: Alarme, val partie: PartieMotsCaches)

class EtatReveil(
    private val horloge: () -> LocalDateTime = { LocalDateTime.now() },
    private val demarrerSon: (String) -> Unit = Sonnerie::demarrer,
    private val arreterSon: () -> Unit = Sonnerie::arreter,
    private val creerPartie: (NiveauDifficulte, ThemeMotsCaches) -> PartieMotsCaches = { niveau, theme ->
        nouvellePartieMotsCaches(niveau, theme)
    }
) {
    var occurrence by mutableStateOf<OccurrenceAlarme?>(null)
        private set
    val alarmeActive: Boolean get() = occurrence != null
    val fermetureAutorisee: Boolean get() = !alarmeActive
    private val attente = ArrayDeque<OccurrenceAlarme>()
    private val minutesDeclenchees = mutableSetOf<LocalDateTime>()
    private var derniereMinute: LocalDateTime? = null
    private var prochainId = 0L
    private var apercuActif = false

    fun demarrerApercu(nom: String) {
        if (alarmeActive) return
        apercuActif = true
        demarrerSon(nom)
    }

    fun arreterApercu() {
        if (alarmeActive || !apercuActif) return
        apercuActif = false
        arreterSon()
    }

    fun verifierAlarmes(alarmes: List<Alarme>, fermerEdition: () -> Unit) {
        val minute = horloge().truncatedTo(ChronoUnit.MINUTES)
        if (minute == derniereMinute || minute in minutesDeclenchees) return
        derniereMinute = minute
        val heure = minute.format(DateTimeFormatter.ofPattern("HH:mm"))
        val jour = jourAujourdhui(minute.toLocalDate())
        val declenchees = alarmes.filter { alarme ->
            alarme.active && alarme.heure == heure &&
                alarme.jours.split(',').any { it.trim() == jour }
        }
        if (declenchees.isEmpty()) return
        minutesDeclenchees.add(minute)

        if (!alarmeActive) {
            fermerEdition()
            arreterApercu()
        }
        for (alarme in declenchees) {
            val nouvelle = OccurrenceAlarme(prochainId++, alarme, creerPartie(alarme.niveau, alarme.theme))
            if (occurrence == null) {
                occurrence = nouvelle
                demarrerSon(alarme.sonnerie)
            } else {
                attente.addLast(nouvelle)
            }
        }
    }

    fun modifierPartie(id: Long, partie: PartieMotsCaches) {
        val actuelle = occurrence ?: return
        if (actuelle.id == id && actuelle.partie.grille == partie.grille) {
            occurrence = actuelle.copy(partie = partie)
        }
    }

    fun validerVictoire(id: Long) {
        val actuelle = occurrence ?: return
        if (actuelle.id != id || !actuelle.partie.victoire) return
        if (attente.isNotEmpty()) {
            occurrence = attente.removeFirst()
        } else {
            arreterSon()
            occurrence = null
        }
    }
}

@Composable
fun App(etat: EtatReveil) {
    // READ : la liste des alarmes affichées
    val alarmes = remember {
        mutableStateListOf(
            Alarme("07:00", "Lun, Mar, Mer, Jeu, Ven", true),
            Alarme("09:30", "Sam, Dim", false),
            Alarme("14:00", "Mer", true),
        )
    }

    // Quelle alarme est en cours d'édition ?
    //  - null = aucune fenêtre ouverte
    //  - -1   = on crée une nouvelle alarme
    //  - 0, 1, 2... = on modifie l'alarme à cette position
    var indexEdition by remember { mutableStateOf<Int?>(null) }
    var jetonEdition by remember { mutableLongStateOf(0L) }

    // Vérifie l'heure toutes les secondes
    LaunchedEffect(Unit) {
        while (true) {
            etat.verifierAlarmes(alarmes) {
                indexEdition = null
                jetonEdition++
            }
            delay(1000)
        }
    }

    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Fond)
                .padding(20.dp)
        ) {
            Text("Réveille TOI !", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("😴☀️", fontSize = 50.sp, modifier = Modifier.padding(vertical = 16.dp))
            Text("Mes alarmes", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            // Liste défilante des alarmes
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
            ) {
                for (i in alarmes.indices) {
                    CarteAlarme(
                        alarme = alarmes[i],
                        onChangement = { nouvelEtat ->
                            alarmes[i] = alarmes[i].copy(active = nouvelEtat)
                        },
                        onModifier = { if (!etat.alarmeActive) { jetonEdition++; indexEdition = i } },
                        onSupprimer = { alarmes.removeAt(i) } // DELETE : retire de la liste
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }

            Spacer(Modifier.height(12.dp))

            // CREATE : ouvre la fenêtre en mode "nouvelle alarme"
            Button(
                onClick = { if (!etat.alarmeActive) { jetonEdition++; indexEdition = -1 } },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = Jaune),
                shape = RoundedCornerShape(26.dp)
            ) {
                Text("+ Ajouter une alarme", fontWeight = FontWeight.Bold)
            }
        }

        // Fenêtre de saisie (affichée seulement si indexEdition n'est pas null)
        val i = indexEdition
        if (i != null && !etat.alarmeActive) {
            val alarmeDeDepart = if (i == -1) Alarme("08:00", "Lun", true) else alarmes[i]
            val jeton = jetonEdition
            val editionValide = { indexEdition == i && jetonEdition == jeton && !etat.alarmeActive }

            DialogueAlarme(
                alarmeDeDepart = alarmeDeDepart,
                onValider = { alarme ->
                    if (editionValide()) {
                        if (i == -1) alarmes.add(alarme) else alarmes[i] = alarme
                        indexEdition = null
                    }
                },
                onAnnuler = { if (editionValide()) indexEdition = null },
                demarrerApercu = { nom -> if (editionValide()) etat.demarrerApercu(nom) },
                arreterApercu = { if (editionValide()) etat.arreterApercu() }
            )
        }

        // Fenêtre affichée quand une alarme sonne
        val sonne = etat.occurrence
        if (sonne != null) {
            key(sonne.id) {
                DialogueMotsCaches(
                    heure = sonne.alarme.heure,
                    partie = sonne.partie,
                    onPartieChange = { etat.modifierPartie(sonne.id, it) },
                    onVictoire = { etat.validerVictoire(sonne.id) }
                )
            }
        }
    }
}

// Une carte blanche pour UNE alarme
@Composable
fun CarteAlarme(
    alarme: Alarme,
    onChangement: (Boolean) -> Unit,
    onModifier: () -> Unit,
    onSupprimer: () -> Unit
) {
    Card(shape = RoundedCornerShape(20.dp), backgroundColor = Color.White) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("⏰", fontSize = 26.sp)
            Spacer(Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(alarme.heure, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${alarme.jours} • ${alarme.sonnerie.ifEmpty { "Sonnerie par défaut" }}",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Text("${alarme.niveau.nom} • ${alarme.theme.nom}", fontSize = 12.sp, color = Color.Gray)
            }

            IconButton(onClick = onModifier) { Text("✏️", fontSize = 20.sp) }
            IconButton(onClick = onSupprimer) { Text("🗑️", fontSize = 20.sp) }

            Switch(checked = alarme.active, onCheckedChange = onChangement)
        }
    }
}

// Fenêtre pour créer ou modifier une alarme
@Composable
fun DialogueAlarme(
    alarmeDeDepart: Alarme,
    onValider: (Alarme) -> Unit,
    onAnnuler: () -> Unit,
    demarrerApercu: (String) -> Unit,
    arreterApercu: () -> Unit
) {
    // Ce que l'utilisateur est en train de choisir
    var heure by remember { mutableStateOf(alarmeDeDepart.heure) }
    var jours by remember { mutableStateOf(alarmeDeDepart.jours) }
    var sonnerie by remember { mutableStateOf(alarmeDeDepart.sonnerie) }
    var niveau by remember { mutableStateOf(alarmeDeDepart.niveau) }
    var theme by remember { mutableStateOf(alarmeDeDepart.theme) }
    var ecoute by remember { mutableStateOf(false) } // true = on écoute un aperçu

    // Les sonneries disponibles
    val sonneries = remember { Sonnerie.liste() }

    // Ferme la fenêtre en coupant d'abord le son
    fun fermer() {
        arreterApercu()
        onAnnuler()
    }

    AlertDialog(
        onDismissRequest = { fermer() },
        title = { Text("Alarme") },
        text = {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = heure,
                    onValueChange = { heure = it },
                    label = { Text("Heure (ex : 07:00)") },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = jours,
                    onValueChange = { jours = it },
                    label = { Text("Jours (ex : Lun, Mar)") },
                    singleLine = true
                )
                Spacer(Modifier.height(12.dp))

                Text("Sonnerie", fontWeight = FontWeight.Bold)

                // Liste défilante des sonneries
                Column(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
                    for (nom in sonneries) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    sonnerie = nom
                                    if (ecoute) demarrerApercu(nom) // change le son en direct
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = sonnerie == nom,
                                onClick = {
                                    sonnerie = nom
                                    if (ecoute) demarrerApercu(nom)
                                }
                            )
                            Text(nom)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                // Bouton pour écouter / arrêter l'aperçu
                OutlinedButton(onClick = {
                    if (ecoute) {
                        arreterApercu()
                        ecoute = false
                    } else {
                        demarrerApercu(sonnerie)
                        ecoute = true
                    }
                }) {
                    Text(if (ecoute) "⏹ Arrêter l'écoute" else "▶ Écouter")
                }
                Spacer(Modifier.height(12.dp))
                Text("Difficulté", fontWeight = FontWeight.Bold)
                for (choix in NiveauDifficulte.entries) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { niveau = choix },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = niveau == choix, onClick = { niveau = choix })
                        Text("${choix.nom} (${choix.taille} × ${choix.taille}, ${choix.nombreMots} mots)")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Thème", fontWeight = FontWeight.Bold)
                for (choix in ThemeMotsCaches.entries) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { theme = choix },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = theme == choix, onClick = { theme = choix })
                        Text(choix.nom)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                arreterApercu()
                onValider(alarmeDeDepart.copy(heure = heure, jours = jours, sonnerie = sonnerie, niveau = niveau, theme = theme))
            }) { Text("Valider") }
        },
        dismissButton = {
            TextButton(onClick = { fermer() }) { Text("Annuler") }
        }
    )
}

fun main() = application {
    val etat = remember { EtatReveil() }
    Window(
        onCloseRequest = { if (etat.fermetureAutorisee) exitApplication() },
        title = "Réveille TOI !",
        state = rememberWindowState(size = DpSize(380.dp, 760.dp))
    ) {
        App(etat)
    }
}