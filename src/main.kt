// ===================== IMPORTS =====================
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
import kotlinx.coroutines.delay      // attendre sans bloquer l'interface
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Properties

// ===================== MODÈLE DE DONNÉES =====================

// Une alarme = une heure, des jours, un état, une sonnerie, un niveau et un thème
// "data class" : Kotlin génère automatiquement equals, toString et copy()
data class Alarme(
    val heure: String,
    val jours: String,
    val active: Boolean,
    val sonnerie: String = "",
    val niveau: NiveauDifficulte = NiveauDifficulte.NORMAL,
    val theme: ThemeMotsCaches = ThemeMotsCaches.ANIMAUX
)

val joursSemaine = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")

// Transforme "Lun, Mar" en ensemble {"Lun", "Mar"}
fun lireJours(texte: String): Set<String> =
    texte.split(',').map { it.trim() }.filter { it in joursSemaine }.toSet()

// Remet les jours dans l'ordre de la semaine, séparés par des virgules
fun formaterJours(jours: Set<String>): String =
    joursSemaine.filter { it in jours }.joinToString(", ")

// Jour d'aujourd'hui, écrit comme dans les alarmes
// dayOfWeek.ordinal vaut 0 pour lundi, 1 pour mardi... : c'est l'index dans joursSemaine
fun jourAujourdhui(date: LocalDate = LocalDate.now()): String =
    joursSemaine[date.dayOfWeek.ordinal]

// ===================== SAUVEGARDE / CHARGEMENT (fichier .properties) =====================

// Lit les alarmes depuis le fichier (liste vide si le fichier n'existe pas encore)
fun chargerAlarmes(chemin: Path): List<Alarme> {
    if (Files.notExists(chemin)) return emptyList()
    val p = Properties()
    // .use { } ferme automatiquement le fichier à la fin
    Files.newInputStream(chemin).use { p.load(it) }
    val nombre = p.getProperty("nombre").toInt()
    // List(n) { i -> ... } : construit une liste de n éléments
    return List(nombre) { i ->
        val prefixe = "alarme.$i."
        Alarme(
            heure = p.getProperty(prefixe + "heure"),
            jours = p.getProperty(prefixe + "jours"),
            active = p.getProperty(prefixe + "active") == "true",
            sonnerie = p.getProperty(prefixe + "sonnerie"),
            // valueOf : retrouve la valeur d'enum à partir de son nom texte
            niveau = NiveauDifficulte.valueOf(p.getProperty(prefixe + "niveau")),
            theme = ThemeMotsCaches.valueOf(p.getProperty(prefixe + "theme"))
        )
    }
}

// Écrit les alarmes dans le fichier
fun sauvegarderAlarmes(chemin: Path, alarmes: List<Alarme>) {
    val p = Properties()
    p.setProperty("nombre", alarmes.size.toString())
    // forEachIndexed : parcourt la liste avec l'index (i) et l'élément (a)
    alarmes.forEachIndexed { i, a ->
        val prefixe = "alarme.$i."
        p.setProperty(prefixe + "heure", a.heure)
        p.setProperty(prefixe + "jours", a.jours)
        p.setProperty(prefixe + "active", a.active.toString())
        p.setProperty(prefixe + "sonnerie", a.sonnerie)
        p.setProperty(prefixe + "niveau", a.niveau.name)   // .name = nom de l'enum en texte
        p.setProperty(prefixe + "theme", a.theme.name)
    }
    Files.createDirectories(chemin.parent)    // crée le dossier s'il n'existe pas
    Files.newOutputStream(chemin).use { p.store(it, "Alarmes") }
}

// Couleurs de l'appli (format ARGB : FF = opaque, puis rouge, vert, bleu)
val Fond = Color(0xFF3D3B96)
val Jaune = Color(0xFFFFC233)

// ===================== LOGIQUE DU RÉVEIL (sans interface) =====================

// Une alarme qui sonne actuellement, avec sa partie de mots cachés
data class OccurrenceAlarme(val alarme: Alarme, val partie: PartieMotsCaches)

// Cette classe décide QUAND une alarme sonne et ce qui se passe ensuite
// (une seule alarme à la fois)
class EtatReveil {
    // mutableStateOf : état Compose. Quand "occurrence" change, l'interface se redessine toute seule.
    // "private set" : seule cette classe peut la modifier ; l'extérieur peut seulement la lire.
    var occurrence by mutableStateOf<OccurrenceAlarme?>(null)
        private set

    // Propriétés calculées : recalculées à chaque lecture
    val alarmeActive: Boolean get() = occurrence != null
    val fermetureAutorisee: Boolean get() = !alarmeActive   // pas de fermeture pendant une alarme

    // Sert à ne déclencher qu'une fois par minute (on vérifie toutes les secondes)
    private var derniereMinute: LocalDateTime? = null

    // Aperçu de sonnerie (bouton "Écouter"), ignoré si une vraie alarme sonne
    fun demarrerApercu(nom: String) {
        if (alarmeActive) return
        Sonnerie.demarrer(nom)
    }

    fun arreterApercu() {
        if (alarmeActive) return
        Sonnerie.arreter()
    }

    // Appelée toutes les secondes : regarde si une alarme doit sonner maintenant
    fun verifierAlarmes(alarmes: List<Alarme>, fermerEdition: () -> Unit) {
        // On ignore les secondes : on compare à la minute près
        val minute = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
        if (minute == derniereMinute) return      // minute déjà traitée
        derniereMinute = minute

        val heure = minute.format(DateTimeFormatter.ofPattern("HH:mm"))
        val jour = jourAujourdhui(minute.toLocalDate())
        // Première alarme active, à la bonne heure, et prévue aujourd'hui
        // "?: return" = si aucune alarme trouvée (null), on quitte la fonction
        val alarme = alarmes.firstOrNull {
            it.active && it.heure == heure && jour in lireJours(it.jours)
        } ?: return

        if (alarmeActive) return        // une alarme sonne déjà : on ignore celle-ci

        fermerEdition()                 // ferme la fenêtre d'édition (callback fourni par l'interface)
        Sonnerie.arreter()              // coupe un éventuel aperçu
        occurrence = OccurrenceAlarme(alarme, nouvellePartieMotsCaches(alarme.niveau, alarme.theme))
        Sonnerie.demarrer(alarme.sonnerie)
    }

    // Met à jour la partie en cours (mots trouvés)
    // "?." : n'exécute copy() que si occurrence n'est pas null
    fun modifierPartie(partie: PartieMotsCaches) {
        occurrence = occurrence?.copy(partie = partie)
    }

    // Appelée quand tous les mots sont trouvés : arrête la sonnerie et ferme le dialogue
    fun validerVictoire() {
        if (occurrence?.partie?.victoire == true) {
            Sonnerie.arreter()
            occurrence = null
        }
    }
}

// ===================== INTERFACE (Compose) =====================

// @Composable : fonction qui décrit une partie de l'interface.
// Compose la rappelle automatiquement quand un état qu'elle lit change.
@Composable
fun App(etat: EtatReveil, chemin: Path = Path.of(System.getProperty("user.home"), ".reveilkotlin", "alarmes.properties")) {
    // mutableStateListOf : liste observable ; l'interface se met à jour quand on ajoute/supprime
    // remember : garde la valeur entre deux redessins
    val alarmes = remember { mutableStateListOf<Alarme>() }
    // "by" : permet d'utiliser la variable comme une valeur normale (sans .value)
    var erreur by remember { mutableStateOf<String?>(null) }

    // READ : charge les alarmes une seule fois, au démarrage (Unit = "ne relance jamais")
    LaunchedEffect(Unit) {
        try {
            alarmes.addAll(chargerAlarmes(chemin))
        } catch (e: Exception) {
            erreur = "Lecture impossible : ${e.message}"
        }
    }

    // Sauvegarde les alarmes, puis met la liste à l'écran à jour. Renvoie true si tout s'est bien passé.
    fun enregistrer(nouvelles: List<Alarme>): Boolean {
        return try {
            sauvegarderAlarmes(chemin, nouvelles)
            alarmes.clear()
            alarmes.addAll(nouvelles)
            erreur = null
            true
        } catch (e: Exception) {
            erreur = "Enregistrement impossible : ${e.message}"
            false
        }
    }

    // Quelle alarme est en cours d'édition ?
    //  - null = aucune fenêtre ouverte
    //  - -1   = on crée une nouvelle alarme
    //  - 0, 1, 2... = on modifie l'alarme à cette position
    var indexEdition by remember { mutableStateOf<Int?>(null) }

    // Vérifie l'heure toutes les secondes
    // LaunchedEffect : lance une coroutine liée à l'écran
    LaunchedEffect(etat) {
        while (true) {
            etat.verifierAlarmes(alarmes) { indexEdition = null }   // ferme l'édition si une alarme sonne
            delay(1000)   // attend 1 seconde SANS bloquer l'interface
        }
    }

    // MaterialTheme : applique le thème Material à tous les composants
    MaterialTheme {
        // Column : empile les éléments verticalement
        // Modifier : chaîne d'options (taille, fond, marges...)
        Column(
            modifier = Modifier
                .width(700.dp)
                .background(Fond)
                .padding(20.dp)          // dp = unité indépendante de l'écran
        ) {
            Text("Réveille TOI !", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("😴☀️", fontSize = 50.sp, modifier = Modifier.padding(vertical = 16.dp))
            Text("Mes alarmes", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))     // espace vide

            // "?.let { }" : n'exécute le bloc que si erreur n'est pas null
            erreur?.let { Text(it, color = Color.White) }

            // Liste défilante des alarmes
            Column(

                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                for (i in alarmes.indices) {
                    CarteAlarme(
                        alarme = alarmes[i],
                        // Callbacks : la carte les appelle quand l'utilisateur agit
                        onChangement = { nouvelEtat ->
                            val nouvelles = alarmes.toMutableList()
                            nouvelles[i] = nouvelles[i].copy(active = nouvelEtat)   // copie avec "active" modifié
                            enregistrer(nouvelles)
                        },
                        onModifier = { if (!etat.alarmeActive) indexEdition = i },
                        onSupprimer = {
                            val nouvelles = alarmes.toMutableList()
                            nouvelles.removeAt(i)
                            enregistrer(nouvelles)
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }

            Spacer(Modifier.height(12.dp))


            Button(
                onClick = { if (!etat.alarmeActive) indexEdition = -1 },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = Jaune),
                shape = RoundedCornerShape(26.dp)    // coins arrondis
            ) {
                Text("+ Ajouter une alarme", fontWeight = FontWeight.Bold)
            }
        }

        // Fenêtre de saisie (affichée seulement si indexEdition n'est pas null)
        // En Compose, on "affiche" un composant simplement en l'appelant dans un if
        val i = indexEdition
        if (i != null && !etat.alarmeActive) {
            val alarmeDeDepart = if (i == -1) Alarme("08:00", "Lun", true) else alarmes[i]

            DialogueAlarme(
                alarmeDeDepart = alarmeDeDepart,
                onValider = { alarme ->
                    val nouvelles = alarmes.toMutableList()
                    if (i == -1) nouvelles.add(alarme) else nouvelles[i] = alarme
                    if (enregistrer(nouvelles)) indexEdition = null   // ferme seulement si la sauvegarde a réussi
                },
                onAnnuler = { indexEdition = null },
                demarrerApercu = { nom -> etat.demarrerApercu(nom) },
                arreterApercu = { etat.arreterApercu() },
                erreurSauvegarde = erreur
            )
        }

        // Fenêtre affichée quand une alarme sonne
        val sonne = etat.occurrence
        if (sonne != null) {
            DialogueMotsCaches(
                heure = sonne.alarme.heure,
                partie = sonne.partie,
                onPartieChange = { etat.modifierPartie(it) },
                onVictoire = { etat.validerVictoire() }
            )
        }
    }
}

// Une carte blanche pour UNE alarme
// Ce composant ne garde aucun état : il reçoit les données et renvoie les actions via des callbacks
@Composable
fun CarteAlarme(
    alarme: Alarme,
    onChangement: (Boolean) -> Unit,
    onModifier: () -> Unit,
    onSupprimer: () -> Unit
) {
    Card(shape = RoundedCornerShape(20.dp), backgroundColor = Color.White) {
        // Row : place les éléments horizontalement
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("⏰", fontSize = 26.sp)
            Spacer(Modifier.width(8.dp))

            // weight(1f) : cette colonne prend la place restante, les boutons restent à droite
            Column(modifier = Modifier.weight(1f)) {
                Text(alarme.heure, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    // ifEmpty : texte de remplacement si la sonnerie est vide
                    "${alarme.jours} • ${alarme.sonnerie.ifEmpty { "Sonnerie par défaut" }}",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Text("${alarme.niveau.nom} • ${alarme.theme.nom}", fontSize = 12.sp, color = Color.Gray)
            }

            IconButton(onClick = onModifier) { Text("✏️", fontSize = 20.sp) }
            IconButton(onClick = onSupprimer) { Text("🗑️", fontSize = 20.sp) }

            // Interrupteur activé/désactivé
            Switch(checked = alarme.active, onCheckedChange = onChangement)
        }
    }
}

// Fenêtre pour créer ou modifier une alarme

// ===================== POINT D'ENTRÉE =====================

// main : première fonction exécutée. "application { }" démarre Compose Desktop.
fun main() = application {
    val etat = remember { EtatReveil() }    // créé une seule fois pour toute la durée de l'appli
    Window(
        // Clic sur la croix : on refuse de fermer si une alarme sonne
        onCloseRequest = { if (etat.fermetureAutorisee) exitApplication() },
        title = "Réveille TOI !",
        state = rememberWindowState(size = DpSize(500.dp, 760.dp))
    ) {
        App(etat)
    }
}
