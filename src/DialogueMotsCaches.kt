import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.verticalScroll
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
    val defilementVertical = rememberScrollState()
    val defilementHorizontal = rememberScrollState()

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
            Column(Modifier.fillMaxWidth().heightIn(max = 650.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text("⏰ Réveille-toi !", style = MaterialTheme.typography.h6, fontWeight = FontWeight.Bold)
                Text("Il est $heure. Trouve tous les mots pour arrêter la sonnerie.")
                Spacer(Modifier.height(8.dp))
                Text("Clique sur la première puis la dernière lettre de chaque mot.", fontSize = 13.sp)
                Text("Fais défiler la grille avec les barres si nécessaire.", fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))

                Box(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    Column(
                        Modifier.padding(end = 12.dp, bottom = 12.dp)
                            .verticalScroll(defilementVertical)
                            .horizontalScroll(defilementHorizontal)
                    ) {
                        for (ligne in partie.grille.lignes.indices) {
                            Row {
                                for (colonne in partie.grille.lignes.indices) {
                                    val case = CaseGrille(ligne, colonne)
                                    val couleur = when {
                                        case == premiereCase -> Jaune
                                        case in casesTrouvees -> Color(0xFFB7E4B2)
                                        else -> Color(0xFFF0EFF8)
                                    }
                                    Box(
                                        modifier = Modifier.size(42.dp).padding(1.dp)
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
                    }
                    VerticalScrollbar(
                        adapter = rememberScrollbarAdapter(defilementVertical),
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(bottom = 12.dp)
                    )
                    HorizontalScrollbar(
                        adapter = rememberScrollbarAdapter(defilementHorizontal),
                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(end = 12.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text("Mots trouvés : ${partie.motsTrouves.size}/${partie.grille.mots.size}", fontWeight = FontWeight.Bold)
                Text(partie.grille.mots.joinToString("  •  ") { if (it in partie.motsTrouves) "✓ $it" else it })
                if (message.isNotEmpty()) Text(message, fontSize = 13.sp)
            }
        }
    }
}