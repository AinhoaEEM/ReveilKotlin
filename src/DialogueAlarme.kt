import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ===================== PETITS COMPOSANTS RÉUTILISABLES =====================

// Une "pastille" cliquable : jaune si elle est sélectionnée, grise sinon
// Sert pour les jours et pour la difficulté
@Composable
fun Pastille(texte: String, selectionnee: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(if (selectionnee) Jaune else Color(0xFFF0EFF8), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center      // texte centré dans la pastille
    ) {
        Text(texte, fontSize = 12.sp, fontWeight = if (selectionnee) FontWeight.Bold else FontWeight.Normal)
    }
}

// Une liste déroulante : un bouton qui affiche le choix actuel et ouvre un menu
@Composable
fun ListeDeroulante(
    valeur: String,
    choix: List<String>,
    onChoix: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var ouvert by remember { mutableStateOf(false) }   // menu ouvert ou fermé
    Box(modifier) {
        OutlinedButton(onClick = { ouvert = true }, modifier = Modifier.fillMaxWidth()) {
            Text(valeur, maxLines = 1, modifier = Modifier.weight(1f))
            Text("▾")
        }
        // Le menu s'affiche seulement quand expanded = true
        DropdownMenu(expanded = ouvert, onDismissRequest = { ouvert = false }) {
            for (c in choix) {
                DropdownMenuItem(onClick = { onChoix(c); ouvert = false }) { Text(c) }
            }
        }
    }
}

// ===================== FENÊTRE DE CRÉATION / MODIFICATION =====================

// Même signature qu'avant : main.kt n'a pas besoin d'être modifié (il suffit de supprimer l'ancien DialogueAlarme)
@Composable
fun DialogueAlarme(
    alarmeDeDepart: Alarme,
    onValider: (Alarme) -> Unit,
    onAnnuler: () -> Unit,
    demarrerApercu: (String) -> Unit,
    arreterApercu: () -> Unit,
    erreurSauvegarde: String? = null
) {
    val sonneries = remember { Sonnerie.liste() }

    // Heure et minutes dans deux champs séparés (plus simple à taper que "07:30")
    var heureTexte by remember { mutableStateOf(alarmeDeDepart.heure.substringBefore(':')) }
    var minuteTexte by remember { mutableStateOf(alarmeDeDepart.heure.substringAfter(':')) }
    var jours by remember { mutableStateOf(lireJours(alarmeDeDepart.jours)) }
    // Si aucune sonnerie n'était choisie, on affiche la première de la liste
    var sonnerie by remember { mutableStateOf(alarmeDeDepart.sonnerie.ifEmpty { sonneries.first() }) }
    var niveau by remember { mutableStateOf(alarmeDeDepart.niveau) }
    var theme by remember { mutableStateOf(alarmeDeDepart.theme) }
    var ecoute by remember { mutableStateOf(false) }   // true = on écoute un aperçu

    // Validation : heure entre 0 et 23, minutes entre 0 et 59
    val h = heureTexte.toIntOrNull()
    val m = minuteTexte.toIntOrNull()
    val heureValide = h != null && h in 0..23 && m != null && m in 0..59
    // Le bouton "Valider" n'est actif que si tout est correct
    val formulaireValide = heureValide && jours.isNotEmpty()

    // Ferme la fenêtre en coupant d'abord le son
    fun fermer() {
        arreterApercu()
        onAnnuler()
    }

    AlertDialog(
        onDismissRequest = { fermer() },
        title = { Text("Alarme") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                erreurSauvegarde?.let { Text(it, color = MaterialTheme.colors.error) }

                // ----- Heure -----
                Text("Heure", fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = heureTexte,
                        // filter { isDigit } : n'accepte que des chiffres ; take(2) : 2 caractères maximum
                        onValueChange = { heureTexte = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Heure") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(90.dp)
                    )
                    Text("  :  ", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = minuteTexte,
                        onValueChange = { minuteTexte = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Min") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(90.dp)
                    )
                }
                if (!heureValide) {
                    Text(
                        "Heures de 00 à 23, minutes de 00 à 59.",
                        color = MaterialTheme.colors.error,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(16.dp))

                // ----- Jours -----
                Text("Jours", fontWeight = FontWeight.Bold)
                // Raccourcis pour choisir plusieurs jours d'un coup
                Row {
                    TextButton(onClick = { jours = joursSemaine.toSet() }) { Text("Tous") }
                    TextButton(onClick = { jours = joursSemaine.take(5).toSet() }) { Text("Semaine") }   // Lun à Ven
                    TextButton(onClick = { jours = setOf("Sam", "Dim") }) { Text("Week-end") }
                }
                // Une pastille par jour ; weight(1f) = elles se partagent la largeur à parts égales
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (jour in joursSemaine) {
                        Pastille(
                            texte = jour,
                            selectionnee = jour in jours,
                            modifier = Modifier.weight(1f)
                        ) {
                            // "+" ajoute le jour à l'ensemble, "-" le retire
                            jours = if (jour in jours) jours - jour else jours + jour
                        }
                    }
                }
                if (jours.isEmpty()) {
                    Text("Choisis au moins un jour.", color = MaterialTheme.colors.error, fontSize = 12.sp)
                }
                Spacer(Modifier.height(16.dp))

                // ----- Sonnerie -----
                Text("Sonnerie", fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ListeDeroulante(
                        valeur = sonnerie,
                        choix = sonneries,
                        onChoix = {
                            sonnerie = it
                            if (ecoute) demarrerApercu(it)   // change le son en direct pendant l'écoute
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    // Bouton écouter / arrêter l'aperçu
                    OutlinedButton(onClick = {
                        if (ecoute) {
                            arreterApercu()
                            ecoute = false
                        } else {
                            demarrerApercu(sonnerie)
                            ecoute = true
                        }
                    }) {
                        Text(if (ecoute) "⏹" else "▶")
                    }
                }
                Spacer(Modifier.height(16.dp))

                // ----- Difficulté -----
                Text("Difficulté", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (choix in NiveauDifficulte.entries) {
                        Pastille(
                            texte = choix.nom,
                            selectionnee = niveau == choix,
                            modifier = Modifier.weight(1f)
                        ) { niveau = choix }
                    }
                }
                // Rappel de ce que contient le niveau choisi
                Text(
                    "Grille ${niveau.taille} × ${niveau.taille}, ${niveau.nombreMots} mots à trouver",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Spacer(Modifier.height(16.dp))

                // ----- Thème -----
                Text("Thème des mots", fontWeight = FontWeight.Bold)
                ListeDeroulante(
                    valeur = theme.nom,
                    choix = ThemeMotsCaches.entries.map { it.nom },
                    // retrouve le thème à partir de son nom affiché
                    onChoix = { nom -> theme = ThemeMotsCaches.entries.first { it.nom == nom } }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = formulaireValide,    // grisé tant que le formulaire est incorrect
                onClick = {
                    arreterApercu()
                    ecoute = false
                    // padStart : "7" devient "07" pour avoir toujours le format HH:mm
                    val heure = "${heureTexte.padStart(2, '0')}:${minuteTexte.padStart(2, '0')}"
                    onValider(
                        alarmeDeDepart.copy(
                            heure = heure,
                            jours = formaterJours(jours),
                            sonnerie = sonnerie,
                            niveau = niveau,
                            theme = theme
                        )
                    )
                }
            ) { Text("Valider") }
        },
        dismissButton = {
            TextButton(onClick = { fermer() }) { Text("Annuler") }
        }
    )
}
