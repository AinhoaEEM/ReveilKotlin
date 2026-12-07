import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun DialogueMotsCaches(
    heure: String,
    partie: PartieMotsCaches,
    onPartieChange: (PartieMotsCaches) -> Unit,
    onVictoire: (PartieMotsCaches) -> Unit
) {
    var premiereCase by remember { mutableStateOf<CaseGrille?>(null) }
    var message by remember { mutableStateOf("") }
    val casesTrouvees = partie.motsTrouves.values.flatten().toSet()

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("⏰ Réveille-toi !", style = MaterialTheme.typography.h6, fontWeight = FontWeight.Bold)
                Text("Il est $heure. Trouve tous les mots pour arrêter la sonnerie.")
                Spacer(Modifier.height(8.dp))
                Text("Clique sur la première puis la dernière lettre de chaque mot.", fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))

                for (ligne in 0..7) {
                    Row(Modifier.fillMaxWidth()) {
                        for (colonne in 0..7) {
                            val case = CaseGrille(ligne, colonne)
                            val couleur = when {
                                case == premiereCase -> Jaune
                                case in casesTrouvees -> Color(0xFFB7E4B2)
                                else -> Color(0xFFF0EFF8)
                            }
                            Box(
                                modifier = Modifier.weight(1f).aspectRatio(1f).padding(1.dp)
                                    .background(couleur, RoundedCornerShape(4.dp))
                                    .clickable {
                                        val debut = premiereCase
                                        if (debut == null) {
                                            premiereCase = case
                                            message = ""
                                        } else {
                                            premiereCase = null
                                            val resultat = partie.selectionner(debut, case)
                                            if (resultat === partie) {
                                                message = "Mot incorrect ou déjà trouvé."
                                            } else {
                                                message = "Bien joué !"
                                                onPartieChange(resultat)
                                                if (resultat.victoire) onVictoire(resultat)
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(partie.grille.lignes[ligne][colonne].toString(), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Mots trouvés : ${partie.motsTrouves.size}/${partie.grille.mots.size}", fontWeight = FontWeight.Bold)
                Text(partie.grille.mots.joinToString("  •  ") { if (it in partie.motsTrouves) "✓ $it" else it })
                if (message.isNotEmpty()) Text(message, fontSize = 13.sp)
            }
        }
    }
}