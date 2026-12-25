package com.ayoub.baclimits.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import org.json.JSONObject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoub.baclimits.data.DragDropTarget
import com.ayoub.baclimits.data.Expr
import com.ayoub.baclimits.data.MathAstDrag
import com.ayoub.baclimits.data.MathAstOps
import com.ayoub.baclimits.data.SandboxAstNode
import com.ayoub.baclimits.data.SandboxOption
import com.ayoub.baclimits.data.SandboxOptions
import com.ayoub.baclimits.data.SandboxState
import com.ayoub.baclimits.data.toPlainText
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin
import org.json.JSONArray
import com.ayoub.baclimits.ui.LabUiState
import com.ayoub.baclimits.ui.components.ArabicButtonHelp
import com.ayoub.baclimits.ui.components.ArabicHelpCatalog
import com.ayoub.baclimits.ui.components.ArabicHelpSheet
import com.ayoub.baclimits.ui.components.KaTeXFormulaView
import com.ayoub.baclimits.ui.i18n.AppStrings
import com.ayoub.baclimits.ui.theme.OledColors

private val LAB_TECHNIQUES: List<Pair<String, String>> = listOf(
    "poly_factor" to "Factoring & 0/0",
    "sqrt_conjugate" to "Square-Root Conjugate",
    "trig" to "Trig Limits",
    "nth_root" to "n-th Roots",
    "ln_limits" to "Logarithmic (ln)",
    "exp_limits" to "Exponential (exp)",
    "add_sub_zero" to "Add & Subtract ±0",
    "hybrid" to "Hybrid Multi-Tool",
    "seq_limits" to "Sequence Limits"
)

private enum class LabSheetKind {
    None,
    PickTechnique,
    PickDifficulty,
    CustomLimit,
    MulDiv,
    Factor,
    Conj2,
    ConjN,
    Expand,
    CommonDenom,
    Pivot,
    Subst,
    Identity,
    NodeInput
}

private fun nodeActionLabel(action: String): Pair<String, Color> = when (action) {
    "commute_left" -> "← Move" to Color(0xFF93C5FD)
    "commute_right" -> "Move →" to Color(0xFF93C5FD)
    "ungroup" -> "Ungroup" to Color(0xFFFBBF24)
    "std_lim", "std_lim_node" -> "Std Lim → val" to Color(0xFF4ADE80)
    "tan_sin_cos" -> "tan → sin/cos" to Color(0xFF34D399)
    "expand_trig" -> "Expand Trig" to Color(0xFF2DD4BF)
    "one_minus_cos" -> "1−cos → 2sin²" to Color(0xFF2DD4BF)
    "one_plus_cos" -> "1+cos → 2cos²" to Color(0xFF2DD4BF)
    "pythag_sin2" -> "sin² → 1−cos²" to Color(0xFF34D399)
    "pythag_cos2" -> "cos² → 1−sin²" to Color(0xFF34D399)
    "trig_simp", "trig_simp_node" -> "Trig Simp" to Color(0xFF93C5FD)
    "abs_neg" -> "|u| → −u" to Color(0xFF38BDF8)
    "abs_pos" -> "|u| → +u" to Color(0xFFFBBF24)
    "ln_expand" -> "Expand ln" to Color(0xFF34D399)
    "ln_combine" -> "Combine ln" to Color(0xFF34D399)
    "exp_expand" -> "Split exp" to Color(0xFFFB923C)
    "exp_combine" -> "Combine exp" to Color(0xFFFB923C)
    "pow_simp" -> "Powers" to Color(0xFFC084FC)
    "conj_2", "conj_2_node" -> "Conj²" to Color(0xFF2DD4BF)
    "conj_n", "conj_n_node" -> "Conjⁿ" to Color(0xFFA78BFA)
    "cancel", "cancel_node" -> "Cancel" to Color(0xFF4ADE80)
    "split_frac" -> "Split Frac" to Color(0xFFF472B6)
    "factor", "factor_node" -> "Factor" to Color(0xFF3B82F6)
    "expand", "expand_node" -> "Expand" to Color(0xFF60A5FA)
    "common_denom", "common_denom_node" -> "Com. Denom" to Color(0xFFF472B6)
    "mul_one", "mul_div" -> "× / ÷ E" to Color(0xFF2DD4BF)
    "add_zero", "add_sub" -> "+E − E" to Color(0xFFFBBF24)
    "custom_factor" -> "Pull Factor" to Color(0xFF3B82F6)
    "replace" -> "Replace" to Color(0xFFF87171)
    else -> action to Color(0xFF93C5FD)
}

private fun smartMoveColor(action: String): Color = when (action) {
    "CANCEL" -> OledColors.Green
    "ROOT_EXTRACT" -> Color(0xFFA78BFA)
    "MERGE_FRAC", "SPLIT_FRAC" -> Color(0xFFF472B6)
    "FACTOR" -> Color(0xFF3B82F6)
    "FORCED_FACTOR" -> Color(0xFF38BDF8)
    "DISTRIBUTE" -> Color(0xFF60A5FA)
    "COMMUTE" -> Color(0xFF93C5FD)
    else -> OledColors.Teal
}

private fun compactSmartPreview(move: DragDropTarget): String {
    val plain = move.resultExpr.toPlainText().replace("\\s+".toRegex(), " ").trim()
    if (plain.isNotEmpty() && plain.length <= 22) return "→ $plain"
    val cleanTex = move.previewLatex
        .replace(Regex("""\\(?:left|right|htmlId\{[^}]*\})"""), "")
        .replace("\\cdot", "·")
        .replace("\\sqrt", "√")
        .replace("\\frac", "")
        .replace("{", "(")
        .replace("}", ")")
        .replace("\\s+".toRegex(), " ")
        .trim()
    if (cleanTex.isNotEmpty() && cleanTex.length <= 22) return "→ $cleanTex"
    return when (move.action) {
        "CANCEL" -> "slash & reduce"
        "ROOT_EXTRACT" -> move.guard ?: "pull out of root"
        "MERGE_FRAC" -> "shared denom"
        "SPLIT_FRAC" -> "separate terms"
        "FACTOR" -> "common factor"
        "FORCED_FACTOR" -> move.guard ?: "divide each term"
        "DISTRIBUTE" -> "expand across +"
        "COMMUTE" -> "carry sign"
        else -> "preview ready"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LabScreen(
    lab: LabUiState,
    strings: AppStrings,
    onSelectTechnique: (String) -> Unit,
    onSelectDifficulty: (Int) -> Unit,
    onNewRandom: () -> Unit,
    onOpenSeedDialog: () -> Unit,
    onLoadCustomLimit: (expr: String, point: String, side: String, varName: String) -> Unit,
    onApplyAction: (action: String, scope: String, optionId: String, optionPayloadJson: String) -> Unit,
    onAstLocalTransform: (nodeId: String, rule: String, arg: String) -> Unit,
    onGroupSelected: (ids: List<String>) -> Unit,
    onCancelPair: (idA: String, idB: String) -> Unit,
    onApplySmartMove: (dragId: String, targetId: String, action: String) -> Unit,
    onSolveAnotherWay: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onJumpToStep: (Int) -> Unit,
    onToggleExpectedPlan: () -> Unit,
    onOpenFullscreen: (String) -> Unit
) {
    var activeSheet by remember { mutableStateOf(LabSheetKind.None) }
    var helpEntry by remember { mutableStateOf<ArabicButtonHelp?>(null) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }
    var pairMode by remember { mutableStateOf(false) }
    var pairNodeIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingNodeRule by remember { mutableStateOf("") }
    var slashSeq by remember { mutableIntStateOf(0) }
    var cancelSlashTrigger by remember { mutableStateOf<Triple<Int, String, String>?>(null) }
    var slashInFlight by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val curState = lab.currentState
    val curAst = lab.currentAst
    val curOracle = lab.currentOracle
    val opts = lab.options

    LaunchedEffect(lab.cursor, curAst?.body?.id) {
        selectedNodeId = null
        pairNodeIds = emptyList()
        pairMode = false
    }

    val selectedAstExpr: Expr? = remember(selectedNodeId, curAst?.body) {
        val nid = selectedNodeId ?: return@remember null
        val body = curAst?.body ?: return@remember null
        MathAstOps.findById(body, nid)
    }
    val breadcrumbs = remember(selectedNodeId, curAst?.body) {
        val nid = selectedNodeId ?: return@remember emptyList()
        val body = curAst?.body ?: return@remember emptyList()
        MathAstOps.breadcrumbsTo(body, nid)
    }
    val smartMoves: List<DragDropTarget> = remember(selectedNodeId, curAst?.body) {
        val nid = selectedNodeId ?: return@remember emptyList()
        val body = curAst?.body ?: return@remember emptyList()
        val seen = HashSet<String>()
        val priority = mapOf(
            "CANCEL" to 0,
            "ROOT_EXTRACT" to 1,
            "MERGE_FRAC" to 2,
            "SPLIT_FRAC" to 3,
            "FACTOR" to 4,
            "FORCED_FACTOR" to 5,
            "DISTRIBUTE" to 6,
            "COMMUTE" to 7
        )
        MathAstDrag.computeDropTargets(body, nid)
            .filter { seen.add("${it.action}|${it.badge}|${it.resultExpr.toPlainText()}") }
            .sortedBy { priority[it.action] ?: 9 }
    }

    val selectedNode: SandboxAstNode? = remember(selectedNodeId, curAst?.body, curState?.astNodes) {
        val nid = selectedNodeId ?: return@remember null
        if (curAst != null && selectedAstExpr != null) {
            val acts = MathAstOps.availableNodeActions(curAst.body, selectedAstExpr)
            val parentId = MathAstOps.findParent(curAst.body, nid)?.id
            SandboxAstNode(
                id = selectedAstExpr.id,
                parent = parentId,
                path = null,
                scope = "node",
                label = selectedAstExpr.toPlainText(),
                latex = "",
                kind = "",
                actions = acts
            )
        } else {
            curState?.astNodes?.firstOrNull { it.id == nid }
        }
    }

    fun showHelp(id: String) {
        ArabicHelpCatalog.forId(id)?.let {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            helpEntry = it
        }
    }

    fun sendNodeAction(node: SandboxAstNode, rule: String, arg: String = "") {
        if (curAst != null && selectedAstExpr != null) {
            onAstLocalTransform(selectedAstExpr.id, rule, arg)
            return
        }
        val obj = JSONObject()
        obj.put("rule", rule)
        if (node.path != null) {
            val pa = JSONArray()
            node.path.forEach { pa.put(it) }
            obj.put("path", pa)
        }
        if (arg.isNotBlank()) obj.put("arg", arg)
        onApplyAction("node_action", node.scope, rule, obj.toString())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // Intro Hero Card (Beginner-Friendly)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = OledColors.Surface,
            border = BorderStroke(1.dp, OledColors.Teal.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Science, contentDescription = null, tint = OledColors.Teal, modifier = Modifier.size(18.dp))
                        Text(strings.labTitle, style = MaterialTheme.typography.titleMedium, color = OledColors.Teal)
                    }
                    Surface(color = OledColors.GreenSoft, shape = RoundedCornerShape(99.dp)) {
                        Text(
                            text = strings.labNoPressureBadge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = OledColors.Green,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = strings.labIntroDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = OledColors.TextSecondary
                )
            }
        }

        // Control Bar: Any Technique | Any Level | Random | Seed
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val techLabel = LAB_TECHNIQUES.firstOrNull { it.first == lab.technique }?.second ?: lab.technique
            LabPickerChip(
                text = techLabel,
                modifier = Modifier.weight(1.35f),
                onClick = { activeSheet = LabSheetKind.PickTechnique }
            )
            val diffLabel = when (lab.difficulty) {
                1 -> "L1 Basic"
                2 -> "L2 Exam"
                else -> "L3 Hard"
            }
            LabPickerChip(
                text = diffLabel,
                modifier = Modifier.weight(0.85f),
                onClick = { activeSheet = LabSheetKind.PickDifficulty }
            )
            LabIconBtn(Icons.Rounded.Edit, "Custom limit", OledColors.Teal) { activeSheet = LabSheetKind.CustomLimit }
            LabIconBtn(Icons.Rounded.Refresh, "New random limit", OledColors.Primary, onNewRandom)
            LabIconBtn(Icons.Rounded.Tag, "Open seed", OledColors.Amber, onOpenSeedDialog)
        }

        if (lab.error != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = OledColors.RedSoft,
                border = BorderStroke(1.dp, OledColors.Red.copy(alpha = 0.5f))
            ) {
                Text(
                    text = lab.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = OledColors.Red,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (lab.isBusy && curState == null) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(150.dp),
                shape = RoundedCornerShape(18.dp),
                color = OledColors.Surface,
                border = BorderStroke(1.dp, OledColors.Border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = OledColors.Teal, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                        Text("Loading SymPy Sandbox...", style = MaterialTheme.typography.bodySmall, color = OledColors.TextSecondary)
                    }
                }
            }
        } else if (curState != null) {
            // Live Formula + X-Ray Form Card
            val (badgeBg, badgeColor) = when (curState.formStatus) {
                "indet" -> OledColors.RedSoft to OledColors.Red
                "resolved" -> OledColors.GreenSoft to OledColors.Green
                "needs_sign" -> OledColors.AmberSoft to OledColors.Amber
                else -> OledColors.PrimarySoft to Color(0xFF93C5FD)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = OledColors.Surface,
                border = BorderStroke(1.dp, OledColors.BorderStrong)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            // Live Boss Shield badge (orange shield when indeterminate, green Verified when shattered!)
                            val isIndet = curState.formStatus == "indet"
                            val isResolved = curState.formStatus == "resolved"
                            val shieldColor = when {
                                isIndet -> Color(0xFFFB923C)
                                isResolved -> OledColors.Green
                                else -> badgeColor
                            }
                            val shieldBg = when {
                                isIndet -> Color(0xFFFB923C).copy(alpha = 0.16f)
                                isResolved -> OledColors.GreenSoft
                                else -> badgeBg
                            }
                            val shatterProgress = remember { Animatable(1f) }
                            var showBurst by remember { mutableStateOf(false) }
                            LaunchedEffect(lab.shieldShatterEvent) {
                                if (lab.shieldShatterEvent > 0) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showBurst = true
                                    shatterProgress.snapTo(0f)
                                    shatterProgress.animateTo(1f, tween(520))
                                    showBurst = false
                                }
                            }
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    color = shieldBg,
                                    shape = RoundedCornerShape(99.dp),
                                    border = if (isIndet) BorderStroke(1.dp, Color(0xFFFB923C).copy(alpha = 0.7f)) else null
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (isIndet) {
                                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = shieldColor, modifier = Modifier.size(13.dp))
                                        } else if (isResolved) {
                                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = shieldColor, modifier = Modifier.size(13.dp))
                                        }
                                        Text(
                                            text = curState.formBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = shieldColor
                                        )
                                    }
                                }
                                if (showBurst) {
                                    Canvas(modifier = Modifier.size(48.dp)) {
                                        val p = shatterProgress.value
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        drawCircle(
                                            color = Color(0xFF4ADE80).copy(alpha = (1f - p) * 0.7f),
                                            radius = 12f + p * 34f,
                                            center = Offset(cx, cy),
                                            style = Stroke(width = 3f * (1f - p))
                                        )
                                        for (k in 0 until 10) {
                                            val ang = k * 0.628318f
                                            val r0 = 8f + p * 18f
                                            val r1 = 14f + p * 36f
                                            drawLine(
                                                color = (if (k % 2 == 0) Color(0xFFFB923C) else Color(0xFF2DD4BF)).copy(alpha = 1f - p),
                                                start = Offset(cx + cos(ang) * r0, cy + sin(ang) * r0),
                                                end = Offset(cx + cos(ang) * r1, cy + sin(ang) * r1),
                                                strokeWidth = 2.5f
                                            )
                                        }
                                    }
                                }
                            }
                            Surface(color = OledColors.SurfaceElevated, shape = RoundedCornerShape(99.dp)) {
                                Text(
                                    text = "Step ${lab.cursor}/${lab.history.lastIndex.coerceAtLeast(0)}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = OledColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            if (curState.equivBadge.isNotBlank()) {
                                val (eqBg, eqCol) = when (curState.equivStatus) {
                                    "ok" -> OledColors.GreenSoft to OledColors.Green
                                    "bad" -> OledColors.RedSoft to OledColors.Red
                                    else -> OledColors.SurfaceElevated to OledColors.TextSecondary
                                }
                                Surface(color = eqBg, shape = RoundedCornerShape(99.dp)) {
                                    Text(
                                        text = curState.equivBadge,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = eqCol,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (lab.isBusy) {
                                CircularProgressIndicator(color = OledColors.Teal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { onOpenFullscreen(curState.limitLatex) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.ZoomOutMap, contentDescription = "Expand", tint = OledColors.Primary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Live Touch-Interactive KaTeX expression (Kotlin Immutable AST -> <1ms KaTeX!)
                    val hasTouch = curAst != null || curState.astNodes.isNotEmpty()
                    val renderedFormula = curAst?.toInteractiveLimitKaTeX(pairNodeIds.toSet())
                        ?: curState.interactiveLatex.ifBlank { curState.limitLatex }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = OledColors.Background,
                        border = BorderStroke(1.dp, if (pairNodeIds.isNotEmpty()) Color(0xFFA78BFA).copy(alpha = 0.8f) else if (selectedNode != null) OledColors.Teal.copy(alpha = 0.7f) else OledColors.Border)
                    ) {
                        KaTeXFormulaView(
                            latex = renderedFormula,
                            displayMode = true,
                            fontPx = 21f,
                            minScale = 0.65f,
                            centerWhenFits = true,
                            minHeightDp = 96,
                            interactive = hasTouch,
                            selectedNodeId = selectedNodeId,
                            pairNodeIds = pairNodeIds,
                            onNodeTap = { nodeId ->
                                if (nodeId.isBlank()) {
                                    if (!pairMode) selectedNodeId = null
                                } else if (pairMode) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    pairNodeIds = if (nodeId in pairNodeIds) pairNodeIds - nodeId else pairNodeIds + nodeId
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    // Re-tapping the already-selected node steps UP 1 AST level automatically!
                                    if (nodeId == selectedNodeId && selectedNode?.parent != null) {
                                        selectedNodeId = selectedNode.parent
                                    } else {
                                        selectedNodeId = nodeId
                                    }
                                }
                            },
                            cancelSlashTrigger = cancelSlashTrigger,
                            onHaptic = { kind ->
                                when (kind) {
                                    "lift", "confirm" -> haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    else -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onTap = if (hasTouch) null else { { onOpenFullscreen(curAst?.toCleanLimitKaTeX() ?: curState.limitLatex) } }
                        )
                    }

                    // Sticky Scope Breadcrumb Bar + "+ Pair" Multi-select Toggle
                    if (curAst != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (breadcrumbs.isEmpty()) {
                                    Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = OledColors.Teal.copy(alpha = 0.8f), modifier = Modifier.size(13.dp))
                                    Text(
                                        text = if (pairMode) "Tap 2+ terms/factors to pair (${pairNodeIds.size} selected)" else "Tap any term/leaf inside the limit",
                                        fontSize = 10.5.sp,
                                        color = if (pairMode) Color(0xFFA78BFA) else OledColors.TextSecondary
                                    )
                                } else {
                                    breadcrumbs.forEachIndexed { idx, bc ->
                                        val isLast = idx == breadcrumbs.lastIndex
                                        Surface(
                                            modifier = Modifier.clickable { selectedNodeId = bc.id },
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (isLast) OledColors.Teal.copy(alpha = 0.24f) else OledColors.SurfaceElevated,
                                            border = BorderStroke(1.dp, if (isLast) OledColors.Teal else OledColors.Border)
                                        ) {
                                            Text(
                                                text = bc.label,
                                                fontSize = 10.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isLast) OledColors.Teal else OledColors.TextSecondary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (!isLast) Text("›", fontSize = 12.sp, color = OledColors.TextMuted)
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier.clickable {
                                    pairMode = !pairMode
                                    if (!pairMode) {
                                        pairNodeIds = emptyList()
                                    } else if (selectedNodeId != null) {
                                        pairNodeIds = listOf(selectedNodeId!!)
                                        selectedNodeId = null
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (pairMode) Color(0xFFA78BFA).copy(alpha = 0.25f) else OledColors.SurfaceElevated,
                                border = BorderStroke(1.dp, if (pairMode) Color(0xFFA78BFA) else OledColors.BorderStrong)
                            ) {
                                Text(
                                    text = if (pairMode) "Done (${pairNodeIds.size})" else "+ Pair",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (pairMode) Color(0xFFC4B5FD) else OledColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Multi-select Actions Bar (Group selected terms OR Cancel matching pair!)
                    AnimatedVisibility(visible = pairNodeIds.size >= 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier.clickable {
                                    val chosen = pairNodeIds
                                    pairMode = false
                                    pairNodeIds = emptyList()
                                    onGroupSelected(chosen)
                                },
                                shape = RoundedCornerShape(9.dp),
                                color = Color(0xFFA78BFA).copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, Color(0xFFA78BFA))
                            ) {
                                Text("Group (…)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC4B5FD), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                            if (pairNodeIds.size == 2) {
                                val (a, b) = pairNodeIds[0] to pairNodeIds[1]
                                val pairMergeMove = remember(a, b, curAst?.body) {
                                    val body = curAst?.body ?: return@remember null
                                    MathAstDrag.computeDropTargets(body, a)
                                        .firstOrNull { it.targetId == b && it.action == "MERGE_FRAC" }
                                        ?.let { a to it }
                                        ?: MathAstDrag.computeDropTargets(body, b)
                                            .firstOrNull { it.targetId == a && it.action == "MERGE_FRAC" }
                                            ?.let { b to it }
                                }
                                val pairCanCancel = remember(a, b, curAst?.body) {
                                    val body = curAst?.body ?: return@remember false
                                    MathAstDrag.computeDropTargets(body, a).any { it.targetId == b && it.action == "CANCEL" } ||
                                        MathAstDrag.computeDropTargets(body, b).any { it.targetId == a && it.action == "CANCEL" }
                                }
                                Surface(
                                    modifier = Modifier.clickable(enabled = !slashInFlight && !lab.isBusy) {
                                        if (pairCanCancel) {
                                            slashInFlight = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            cancelSlashTrigger = Triple(++slashSeq, a, b)
                                            coroutineScope.launch {
                                                delay(170L)
                                                pairMode = false
                                                pairNodeIds = emptyList()
                                                onCancelPair(a, b)
                                                slashInFlight = false
                                            }
                                        } else {
                                            pairMode = false
                                            pairNodeIds = emptyList()
                                            onCancelPair(a, b)
                                        }
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    color = OledColors.GreenSoft,
                                    border = BorderStroke(1.dp, OledColors.Green)
                                ) {
                                    Text("Cancel Pair", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = OledColors.Green, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                }
                                pairMergeMove?.let { (srcId, mv) ->
                                    Surface(
                                        modifier = Modifier.clickable(enabled = !slashInFlight && !lab.isBusy) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            pairMode = false
                                            pairNodeIds = emptyList()
                                            onApplySmartMove(srcId, mv.targetId, mv.action)
                                        },
                                        shape = RoundedCornerShape(9.dp),
                                        color = Color(0xFFF472B6).copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, Color(0xFFF472B6))
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                            Text(mv.badge, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF472B6))
                                            Text(compactSmartPreview(mv), fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = OledColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier.clickable { pairNodeIds = emptyList(); pairMode = false },
                                shape = RoundedCornerShape(9.dp),
                                color = OledColors.SurfaceElevated,
                                border = BorderStroke(1.dp, OledColors.BorderStrong)
                            ) {
                                Text("Clear", fontSize = 11.5.sp, color = OledColors.TextSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }

                    // Domain guards chip row (e.g. x ≠ 0 after cancelling x/x!)
                    if (curAst != null && curAst.domainGuards.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            curAst.domainGuards.forEach { g ->
                                Surface(color = OledColors.AmberSoft, shape = RoundedCornerShape(6.dp)) {
                                    Text("guard: $g", fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, color = OledColors.Amber, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }

                    // Surgical Node Action Bar (appears when user taps a piece INSIDE the formula!)
                    AnimatedVisibility(visible = selectedNode != null) {
                        selectedNode?.let { node ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = OledColors.Teal.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, OledColors.Teal.copy(alpha = 0.55f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = OledColors.Teal, modifier = Modifier.size(15.dp))
                                            Text(
                                                text = node.label,
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = OledColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            if (node.parent != null) {
                                                Surface(
                                                    modifier = Modifier.clickable { selectedNodeId = node.parent },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = OledColors.SurfaceElevated,
                                                    border = BorderStroke(1.dp, OledColors.Teal.copy(alpha = 0.5f))
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Parent", tint = OledColors.Teal, modifier = Modifier.size(13.dp))
                                                        Text("Parent", fontSize = 10.sp, color = OledColors.Teal, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            IconButton(onClick = { selectedNodeId = null }, modifier = Modifier.size(24.dp)) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = OledColors.TextSecondary, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                    if (smartMoves.isNotEmpty()) {
                                        Text(
                                            text = "Smart Moves (1-tap):",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OledColors.TextSecondary
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            smartMoves.forEach { move ->
                                                val col = smartMoveColor(move.action)
                                                val isCancelMove = move.action == "CANCEL"
                                                Surface(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .combinedClickable(
                                                            enabled = !lab.isBusy && !slashInFlight,
                                                            onClick = {
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                if (isCancelMove) {
                                                                    slashInFlight = true
                                                                    cancelSlashTrigger = Triple(++slashSeq, node.id, move.targetId)
                                                                    coroutineScope.launch {
                                                                        delay(170L)
                                                                        onApplySmartMove(node.id, move.targetId, move.action)
                                                                        slashInFlight = false
                                                                    }
                                                                } else {
                                                                    onApplySmartMove(node.id, move.targetId, move.action)
                                                                }
                                                            },
                                                            onLongClick = { showHelp("lab_node_touch") }
                                                        ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = col.copy(alpha = 0.18f),
                                                    border = BorderStroke(1.dp, col.copy(alpha = 0.72f))
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                                    ) {
                                                        Text(
                                                            text = move.badge,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = col,
                                                            maxLines = 1
                                                        )
                                                        Text(
                                                            text = compactSmartPreview(move),
                                                            fontSize = 9.sp,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = OledColors.TextSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    val hasSmartCommute = smartMoves.any { it.action == "COMMUTE" }
                                    val hasSmartSplit = smartMoves.any { it.action == "SPLIT_FRAC" }
                                    val filteredActions = node.actions.filterNot { act ->
                                        (hasSmartCommute && (act == "commute_left" || act == "commute_right")) ||
                                            (hasSmartSplit && act == "split_frac")
                                    }
                                    if (filteredActions.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            filteredActions.forEach { act ->
                                                val (lbl, col) = nodeActionLabel(act)
                                                val needsInput = act in setOf("mul_one", "mul_div", "add_zero", "add_sub", "custom_factor", "replace")
                                                Surface(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .combinedClickable(
                                                            enabled = !lab.isBusy && !slashInFlight,
                                                            onClick = {
                                                                if (needsInput) {
                                                                    pendingNodeRule = act
                                                                    activeSheet = LabSheetKind.NodeInput
                                                                } else {
                                                                    sendNodeAction(node, act)
                                                                }
                                                            },
                                                            onLongClick = { showHelp("lab_node_touch") }
                                                        ),
                                                    shape = RoundedCornerShape(9.dp),
                                                    color = col.copy(alpha = 0.16f),
                                                    border = BorderStroke(1.dp, col.copy(alpha = 0.6f))
                                                ) {
                                                    Text(
                                                        text = lbl,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = col,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (hasTouch && selectedNode == null && curAst == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = OledColors.Teal.copy(alpha = 0.8f), modifier = Modifier.size(13.dp))
                            Text(
                                text = "Tap any term inside the limit to edit just that part.",
                                fontSize = 10.5.sp,
                                color = OledColors.TextSecondary
                            )
                        }
                    }

                    // Plain-English Form X-ray Summary
                    Text(
                        text = curState.formSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = badgeColor
                    )

                    // Feedback note from last move
                    if (curState.note.isNotBlank()) {
                        val (nBg, nColor, nIcon) = when (curState.noteKind) {
                            "ok" -> Triple(OledColors.GreenSoft, OledColors.Green, Icons.Rounded.CheckCircle)
                            "trap" -> Triple(OledColors.RedSoft, OledColors.Red, Icons.Rounded.ErrorOutline)
                            "warn" -> Triple(OledColors.AmberSoft, OledColors.Amber, Icons.Rounded.WarningAmber)
                            else -> Triple(OledColors.PrimarySoft, Color(0xFF93C5FD), Icons.Rounded.Lightbulb)
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(11.dp),
                            color = nBg,
                            border = BorderStroke(1.dp, nColor.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(nIcon, contentDescription = null, tint = nColor, modifier = Modifier.size(16.dp))
                                Text(curState.note, style = MaterialTheme.typography.bodySmall, color = OledColors.TextPrimary)
                            }
                        }
                    }
                }
            }

            // Time-Travel Bar: Undo | Redo | Reset | Peek Plan (long-press for Arabic help)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LabMiniToolBtn("Undo", Icons.AutoMirrored.Rounded.Undo, lab.cursor > 0 && !lab.isBusy, if (lab.cursor > 0) OledColors.Primary else OledColors.TextMuted, Modifier.weight(1f), onClick = onUndo, onLongClick = { showHelp("lab_undo") })
                LabMiniToolBtn("Redo", Icons.AutoMirrored.Rounded.Redo, lab.cursor < lab.history.lastIndex && !lab.isBusy, if (lab.cursor < lab.history.lastIndex) OledColors.Primary else OledColors.TextMuted, Modifier.weight(1f), onClick = onRedo, onLongClick = { showHelp("lab_redo") })
                LabMiniToolBtn("Reset", Icons.Rounded.RestartAlt, lab.cursor > 0 && !lab.isBusy, OledColors.TextPrimary, Modifier.weight(1f), onClick = onReset, onLongClick = { showHelp("lab_reset") })
                LabMiniToolBtn("Guide", Icons.Rounded.Lightbulb, lab.expectedPlan.isNotEmpty(), OledColors.Amber, Modifier.weight(1f), onClick = onToggleExpectedPlan, onLongClick = { showHelp("lab_guide") })
            }

            // Optional collapsible strategy guide
            AnimatedVisibility(visible = lab.showExpectedPlan && lab.expectedPlan.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = OledColors.AmberSoft,
                    border = BorderStroke(1.dp, OledColors.Amber.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Suggested order for this limit (optional peek):", style = MaterialTheme.typography.labelSmall, color = OledColors.Amber)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            lab.expectedPlan.forEachIndexed { idx, tid ->
                                Surface(color = OledColors.Background.copy(alpha = 0.55f), shape = RoundedCornerShape(8.dp)) {
                                    Text("${idx + 1}. $tid", fontSize = 11.sp, color = OledColors.TextPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Sandbox Action Deck (every button clearly states what it does!)
            Text(
                text = "Tap to apply (zero typing) • Long-press any button for Arabic guide:",
                style = MaterialTheme.typography.labelSmall,
                color = OledColors.TextSecondary,
                modifier = Modifier.padding(top = 2.dp)
            )

            val enabled = !lab.isBusy
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LabActionTile("Factor", "Pull out factor (top/bottom)", Icons.Rounded.Functions, Color(0xFF3B82F6), enabled, Modifier.weight(1f), onLongClick = { showHelp("lab_factor") }) {
                        activeSheet = LabSheetKind.Factor
                    }
                    LabActionTile("Dominant Term", "Pull out max power/base", Icons.Rounded.Bolt, Color(0xFF38BDF8), enabled, Modifier.weight(1f), onLongClick = { showHelp("lab_dominant") }) {
                        onApplyAction("dominant", "whole", "", "{}")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LabActionTile("Cancel", "Cross out matching factors", Icons.Rounded.ContentCut, Color(0xFF4ADE80), enabled, Modifier.weight(1f), onLongClick = { showHelp("lab_cancel") }) {
                        onApplyAction("cancel", "whole", "", "{}")
                    }
                    LabActionTile("Simplify", "Clean messy expression", Icons.Rounded.AutoFixHigh, Color(0xFF93C5FD), enabled, Modifier.weight(1f), onLongClick = { showHelp("lab_simplify") }) {
                        onApplyAction("simplify", "whole", "", "{}")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    val hasConj2 = opts.conj2Options.isNotEmpty()
                    LabActionTile(
                        title = "Conjugate²",
                        caption = if (hasConj2) "Pick right or wrong sign" else "No √ sum/diff right now",
                        icon = Icons.Rounded.AutoFixHigh,
                        accent = Color(0xFF2DD4BF),
                        enabled = enabled && hasConj2,
                        modifier = Modifier.weight(1f),
                        onLongClick = { showHelp("lab_conj_2") }
                    ) { activeSheet = LabSheetKind.Conj2 }

                    val hasConjN = opts.conjNOptions.isNotEmpty()
                    LabActionTile(
                        title = "n-th Conjugate",
                        caption = if (hasConjN) "Order 3 or 4 conjugate" else "No ∛ / ∜ right now",
                        icon = Icons.Rounded.AutoFixHigh,
                        accent = Color(0xFFA78BFA),
                        enabled = enabled && hasConjN,
                        modifier = Modifier.weight(1f),
                        onLongClick = { showHelp("lab_conj_n") }
                    ) { activeSheet = LabSheetKind.ConjN }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LabActionTile("Expand", "Distribute parentheses", Icons.Rounded.OpenInFull, Color(0xFF60A5FA), enabled, Modifier.weight(1f), onLongClick = { showHelp("lab_expand") }) {
                        if (opts.hasFraction) activeSheet = LabSheetKind.Expand
                        else onApplyAction("expand", "whole", "", "{}")
                    }
                    LabActionTile("Common Denom", "Combine into one fraction", Icons.Rounded.MergeType, Color(0xFFF472B6), enabled, Modifier.weight(1f), onLongClick = { showHelp("lab_common_denom") }) {
                        if (opts.hasFraction) activeSheet = LabSheetKind.CommonDenom
                        else onApplyAction("common_denom", "whole", "", "{}")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LabActionTile("Add ± Pivot", "Insert +c − c to separate", Icons.Rounded.Exposure, Color(0xFFFBBF24), enabled, Modifier.weight(1f), onLongClick = { showHelp("lab_pivot") }) {
                        activeSheet = LabSheetKind.Pivot
                    }
                    val hasSubst = opts.substOptions.isNotEmpty()
                    LabActionTile(
                        title = "Substitute t",
                        caption = if (hasSubst) "t = 1/x, −x, x−x₀..." else "Not applicable for n",
                        icon = Icons.Rounded.SwapHoriz,
                        accent = Color(0xFFFB923C),
                        enabled = enabled && hasSubst,
                        modifier = Modifier.weight(1f),
                        onLongClick = { showHelp("lab_subst") }
                    ) { activeSheet = LabSheetKind.Subst }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LabActionTile("× / ÷ E", "Insert E / E anywhere", Icons.Rounded.Functions, Color(0xFF2DD4BF), enabled, Modifier.weight(1f), onLongClick = { showHelp("lab_mul_div") }) {
                        activeSheet = LabSheetKind.MulDiv
                    }
                    LabActionTile("Algebra Rule", "|x|=±x, tan, expand_trig, ln, exp, split", Icons.Rounded.UnfoldMore, Color(0xFF34D399), enabled, Modifier.weight(1f), onLongClick = { showHelp("lab_identity") }) {
                        activeSheet = LabSheetKind.Identity
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            enabled = enabled,
                            onClick = {
                                if (curAst != null) onAstLocalTransform(curAst.body.id, "evaluate", "")
                                else onApplyAction("evaluate", "whole", "", "{}")
                            },
                            onLongClick = { showHelp("lab_evaluate") }
                        ),
                    shape = RoundedCornerShape(14.dp),
                    color = if (enabled) OledColors.Green else OledColors.SurfaceElevated
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Calculate, contentDescription = null, tint = if (enabled) Color.Black else OledColors.TextMuted, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Evaluate Limit Now (Check Result)", color = if (enabled) Color.Black else OledColors.TextMuted, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                }
            }

            // Tactical Victory Card (appears ONLY after reaching a valid result — never restricts play!)
            AnimatedVisibility(visible = lab.completedResult != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = OledColors.GreenSoft,
                    border = BorderStroke(1.5.dp, OledColors.Green.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(22.dp))
                                Column {
                                    Text(
                                        text = lab.completedMedal ?: "Creative Proof",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = OledColors.Green,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = lab.completedMedalDesc ?: "Solved freely!",
                                        fontSize = 11.sp,
                                        color = OledColors.TextSecondary
                                    )
                                }
                            }
                            Surface(color = OledColors.Background.copy(alpha = 0.6f), shape = RoundedCornerShape(99.dp)) {
                                Text(
                                    text = "${lab.cursor} steps",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = OledColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onSolveAnotherWay,
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OledColors.Teal, contentColor = Color.Black),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text("Solve Another Way", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = onNewRandom,
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, OledColors.Green),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Text("Next", color = OledColors.Green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Collapsible Saved Branches Comparison (Branching Replay)
            if (lab.savedBranches.isNotEmpty()) {
                var expandBranches by remember { mutableStateOf(false) }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = OledColors.Surface,
                    border = BorderStroke(1.dp, OledColors.Teal.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { expandBranches = !expandBranches },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Previous Paths (${lab.savedBranches.size}) — tap to compare", style = MaterialTheme.typography.labelMedium, color = OledColors.Teal)
                            Text(if (expandBranches) "▲" else "▼", color = OledColors.Teal, fontSize = 11.sp)
                        }
                        AnimatedVisibility(visible = expandBranches) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                lab.savedBranches.forEach { br ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(9.dp),
                                        color = OledColors.SurfaceElevated
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("Path ${br.id} • ${br.medal}", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = OledColors.TextPrimary)
                                                Text("${br.steps} steps", fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = OledColors.Green)
                                            }
                                            Text(
                                                text = br.actions.joinToString(" → "),
                                                fontSize = 10.sp,
                                                color = OledColors.TextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Clickable Transformation Trail (Time-Travel)
            if (lab.history.size > 1) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = OledColors.Surface,
                    border = BorderStroke(1.dp, OledColors.Border)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Transformation History (tap any step to rewind)", style = MaterialTheme.typography.labelMedium, color = OledColors.TextPrimary)
                        lab.history.forEachIndexed { idx, snap ->
                            val isCurrent = idx == lab.cursor
                            val isFuture = idx > lab.cursor
                            val dotColor = when {
                                isCurrent -> OledColors.Teal
                                snap.noteKind == "trap" -> OledColors.Red
                                snap.noteKind == "warn" -> OledColors.Amber
                                else -> OledColors.Primary
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onJumpToStep(idx) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) OledColors.TealSoft else OledColors.SurfaceElevated,
                                border = BorderStroke(1.dp, if (isCurrent) OledColors.Teal else OledColors.Border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (isFuture) OledColors.TextMuted else dotColor))
                                    Text(
                                        text = "$idx. ${snap.actionLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isFuture) OledColors.TextMuted else OledColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(snap.formBadge, fontSize = 10.sp, color = if (isFuture) OledColors.TextMuted else dotColor)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    // ==================== CONTEXT-SENSITIVE ZERO-TYPING OPTION SHEETS ====================
    when (activeSheet) {
        LabSheetKind.PickTechnique -> {
            SimpleOptionSheet(
                title = "Choose Any Technique (All Unlocked)",
                subtitle = "No Focus Lock in Sandbox — explore any limit type.",
                onDismiss = { activeSheet = LabSheetKind.None }
            ) {
                LAB_TECHNIQUES.forEach { (id, label) ->
                    SheetChoiceRow(label = label, selected = lab.technique == id, accent = OledColors.Teal) {
                        activeSheet = LabSheetKind.None
                        onSelectTechnique(id)
                    }
                }
            }
        }
        LabSheetKind.PickDifficulty -> {
            SimpleOptionSheet(
                title = "Choose Any Difficulty",
                subtitle = "Start easy at L1 or jump straight to L3 challenge limits.",
                onDismiss = { activeSheet = LabSheetKind.None }
            ) {
                listOf(1 to "Level 1 — Basic (single move)", 2 to "Level 2 — Intermediate (Exam traps)", 3 to "Level 3 — Challenge (multi-layer)").forEach { (lvl, lbl) ->
                    SheetChoiceRow(label = lbl, selected = lab.difficulty == lvl, accent = OledColors.Amber) {
                        activeSheet = LabSheetKind.None
                        onSelectDifficulty(lvl)
                    }
                }
            }
        }
        LabSheetKind.Factor -> {
            FactorOptionSheet(
                opts = opts,
                onApply = { scope, opt ->
                    activeSheet = LabSheetKind.None
                    onApplyAction("factor", scope, opt.id, opt.rawJson)
                },
                onDismiss = { activeSheet = LabSheetKind.None }
            )
        }
        LabSheetKind.Expand -> {
            ScopeOnlySheet(
                title = "Where do you want to Expand?",
                subtitle = "Distribute parentheses on top, bottom, or the whole expression.",
                opts = opts.scopes,
                accent = Color(0xFF60A5FA),
                onPickScope = { sc ->
                    activeSheet = LabSheetKind.None
                    onApplyAction("expand", sc, "", "{}")
                },
                onDismiss = { activeSheet = LabSheetKind.None }
            )
        }
        LabSheetKind.CommonDenom -> {
            ScopeOnlySheet(
                title = "Where do you want Common Denominator?",
                subtitle = "Merge fractions on top, bottom, or everywhere.",
                opts = opts.scopes,
                accent = Color(0xFFF472B6),
                onPickScope = { sc ->
                    activeSheet = LabSheetKind.None
                    onApplyAction("common_denom", sc, "", "{}")
                },
                onDismiss = { activeSheet = LabSheetKind.None }
            )
        }
        LabSheetKind.Conj2 -> {
            SimpleOptionSheet(
                title = "Which Conjugate do you want to multiply by?",
                subtitle = "Try the correct sign OR test the wrong sign to watch the radical blow up!",
                onDismiss = { activeSheet = LabSheetKind.None }
            ) {
                opts.conj2Options.forEach { opt ->
                    val col = when (opt.isCorrectSign) {
                        true -> OledColors.Teal
                        false -> OledColors.Red
                        else -> OledColors.Primary
                    }
                    SheetChoiceRow(label = opt.label, selected = false, accent = col) {
                        activeSheet = LabSheetKind.None
                        onApplyAction("conj_2", opt.scope.ifBlank { "whole" }, opt.id, opt.rawJson)
                    }
                }
            }
        }
        LabSheetKind.ConjN -> {
            SimpleOptionSheet(
                title = "Choose Order-3 / Order-4 Conjugate",
                subtitle = "Multiply numerator & denominator using uⁿ − vⁿ.",
                onDismiss = { activeSheet = LabSheetKind.None }
            ) {
                opts.conjNOptions.forEach { opt ->
                    SheetChoiceRow(label = opt.label, selected = false, accent = Color(0xFFA78BFA)) {
                        activeSheet = LabSheetKind.None
                        onApplyAction("conj_n", opt.scope.ifBlank { "whole" }, opt.id, opt.rawJson)
                    }
                }
            }
        }
        LabSheetKind.Pivot -> {
            PivotOptionSheet(
                opts = opts,
                onApply = { scope, opt ->
                    activeSheet = LabSheetKind.None
                    val act = if (opt.id == "custom_add_sub") "add_sub" else "add_zero"
                    onApplyAction(act, scope, opt.id, opt.rawJson)
                },
                onDismiss = { activeSheet = LabSheetKind.None }
            )
        }
        LabSheetKind.Subst -> {
            SubstOptionSheet(
                opts = opts,
                onPickPreset = { opt ->
                    activeSheet = LabSheetKind.None
                    onApplyAction("subst", "whole", opt.id, opt.rawJson)
                },
                onPickCustom = { rawT ->
                    activeSheet = LabSheetKind.None
                    val payload = JSONObject().put("expr", rawT).toString()
                    onApplyAction("custom_subst", "whole", "custom_subst", payload)
                },
                onDismiss = { activeSheet = LabSheetKind.None }
            )
        }
        LabSheetKind.CustomLimit -> {
            CustomLimitSheet(
                onSubmit = { expr, pt, side, v ->
                    activeSheet = LabSheetKind.None
                    onLoadCustomLimit(expr, pt, side, v)
                },
                onDismiss = { activeSheet = LabSheetKind.None }
            )
        }
        LabSheetKind.MulDiv -> {
            AtomicExprSheet(
                title = "Multiply & Divide by E",
                subtitle = "Inserts E · (target / E) WITHOUT auto-cancelling — great for sin(3x)/3x or ÷x².",
                placeholder = "3x, x^2, sqrt(x)+1, sin(x)",
                opts = opts,
                accent = OledColors.Teal,
                onSubmit = { sc, expr ->
                    activeSheet = LabSheetKind.None
                    onApplyAction("mul_div", sc, "mul_div", JSONObject().put("expr", expr).toString())
                },
                onDismiss = { activeSheet = LabSheetKind.None }
            )
        }
        LabSheetKind.NodeInput -> {
            val node = selectedNode
            if (node == null) {
                activeSheet = LabSheetKind.None
            } else {
                val (rLabel, rColor) = nodeActionLabel(pendingNodeRule)
                val hint = when (pendingNodeRule) {
                    "mul_one", "mul_div" -> "3x, x^2, cos(x), sqrt(x)+1"
                    "add_zero", "add_sub" -> "1, x, sin(x), e^x"
                    "custom_factor" -> "x-2, x^2, 3^n, sin(x)"
                    else -> "Replacement expression..."
                }
                val desc = when (pendingNodeRule) {
                    "mul_one", "mul_div" -> "Multiplies & divides ONLY '${node.label}' by E without collapsing."
                    "add_zero", "add_sub" -> "Adds & subtracts E ONLY inside '${node.label}'."
                    "custom_factor" -> "Pulls factor E out of '${node.label}'."
                    else -> "Replaces ONLY '${node.label}' — live oracle checks equivalence!"
                }
                SimpleExprInputSheet(
                    title = "$rLabel on ${node.label}",
                    subtitle = desc,
                    placeholder = hint,
                    accent = rColor,
                    onSubmit = { arg ->
                        activeSheet = LabSheetKind.None
                        sendNodeAction(node, pendingNodeRule, arg)
                    },
                    onDismiss = { activeSheet = LabSheetKind.None }
                )
            }
        }
        LabSheetKind.Identity -> {
            SimpleOptionSheet(
                title = "Apply Algebraic / Trig / ln / exp Rule",
                subtitle = "Pick any rule to rewrite the expression — including sign traps to test!",
                onDismiss = { activeSheet = LabSheetKind.None }
            ) {
                opts.identityOptions.forEach { opt ->
                    val col = if (opt.label.contains("trap", ignoreCase = true)) OledColors.Red else Color(0xFF34D399)
                    SheetChoiceRow(label = opt.label, selected = false, accent = col) {
                        activeSheet = LabSheetKind.None
                        onApplyAction("identity", "whole", opt.id, opt.rawJson)
                    }
                }
            }
        }
        LabSheetKind.None -> {}
    }

    helpEntry?.let { entry ->
        ArabicHelpSheet(help = entry, onDismiss = { helpEntry = null })
    }
}

@Composable
private fun FactorOptionSheet(
    opts: SandboxOptions,
    onApply: (scope: String, opt: SandboxOption) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedScope by remember(opts) { mutableStateOf(if (opts.hasFraction) "num" else "whole") }
    var customFactor by remember { mutableStateOf("") }
    SimpleOptionSheet(
        title = "Factor: Choose Where & By What",
        subtitle = "1. Pick numerator, denominator, or whole.  2. Tap a preset or type your own factor.",
        onDismiss = onDismiss
    ) {
        if (opts.hasFraction) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                opts.scopes.forEach { sc ->
                    val sel = selectedScope == sc.id
                    Surface(
                        modifier = Modifier.weight(1f).height(38.dp).clickable { selectedScope = sc.id },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) OledColors.PrimarySoft else OledColors.SurfaceElevated,
                        border = BorderStroke(1.dp, if (sel) OledColors.Primary else OledColors.Border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(sc.label.substringBefore(" "), fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) Color(0xFF93C5FD) else OledColors.TextSecondary)
                        }
                    }
                }
            }
        }
        // Custom Factor Input
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            color = OledColors.SurfaceElevated,
            border = BorderStroke(1.dp, OledColors.Teal.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Or type your own factor:", style = MaterialTheme.typography.labelSmall, color = OledColors.Teal, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customFactor,
                        onValueChange = { customFactor = it },
                        placeholder = { Text("x-2, x^2, 2x, e^x, 3^n", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OledColors.Teal,
                            unfocusedBorderColor = OledColors.BorderStrong,
                            focusedTextColor = OledColors.TextPrimary,
                            unfocusedTextColor = OledColors.TextPrimary
                        )
                    )
                    Button(
                        onClick = {
                            val trimmed = customFactor.trim()
                            if (trimmed.isNotEmpty()) {
                                val payload = JSONObject().put("custom_factor", trimmed).toString()
                                onApply(
                                    selectedScope,
                                    SandboxOption(
                                        id = "custom_factor",
                                        label = trimmed,
                                        scope = selectedScope,
                                        rawJson = payload
                                    )
                                )
                            }
                        },
                        enabled = customFactor.trim().isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OledColors.Teal, contentColor = Color.Black),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text("Apply", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        opts.factorOptions.forEach { opt ->
            val col = if (opt.id == "wrong_fac") OledColors.Amber else OledColors.Primary
            SheetChoiceRow(label = opt.label, selected = false, accent = col) {
                onApply(selectedScope, opt)
            }
        }
    }
}

@Composable
private fun PivotOptionSheet(
    opts: SandboxOptions,
    onApply: (scope: String, opt: SandboxOption) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedScope by remember(opts) { mutableStateOf(if (opts.hasFraction) "num" else "whole") }
    var customPivot by remember { mutableStateOf("") }
    SimpleOptionSheet(
        title = "Add & Subtract a Pivot (+c − c)",
        subtitle = "Inserts zero in disguise so you can separate mixed roots, cos(ax)−cos(bx), or terms.",
        onDismiss = onDismiss
    ) {
        if (opts.hasFraction) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                opts.scopes.forEach { sc ->
                    val sel = selectedScope == sc.id
                    Surface(
                        modifier = Modifier.weight(1f).height(38.dp).clickable { selectedScope = sc.id },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) OledColors.AmberSoft else OledColors.SurfaceElevated,
                        border = BorderStroke(1.dp, if (sel) OledColors.Amber else OledColors.Border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(sc.label.substringBefore(" "), fontSize = 11.5.sp, color = if (sel) OledColors.Amber else OledColors.TextSecondary)
                        }
                    }
                }
            }
        }
        // Custom ±E input
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            color = OledColors.SurfaceElevated,
            border = BorderStroke(1.dp, OledColors.Amber.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Or type any custom pivot E (+E − E):", style = MaterialTheme.typography.labelSmall, color = OledColors.Amber, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customPivot,
                        onValueChange = { customPivot = it },
                        placeholder = { Text("1, x, sin(x), sqrt(x)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OledColors.Amber,
                            unfocusedBorderColor = OledColors.BorderStrong,
                            focusedTextColor = OledColors.TextPrimary,
                            unfocusedTextColor = OledColors.TextPrimary
                        )
                    )
                    Button(
                        onClick = {
                            val t = customPivot.trim()
                            if (t.isNotEmpty()) {
                                val p = JSONObject().put("expr", t).toString()
                                onApply(selectedScope, SandboxOption("custom_add_sub", t, selectedScope, rawJson = p))
                            }
                        },
                        enabled = customPivot.trim().isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OledColors.Amber, contentColor = Color.Black),
                        modifier = Modifier.height(50.dp)
                    ) { Text("Apply", fontWeight = FontWeight.ExtraBold) }
                }
            }
        }
        opts.pivotOptions.forEach { opt ->
            SheetChoiceRow(label = opt.label, selected = false, accent = OledColors.Amber) {
                onApply(selectedScope, opt)
            }
        }
    }
}

@Composable
private fun SubstOptionSheet(
    opts: SandboxOptions,
    onPickPreset: (SandboxOption) -> Unit,
    onPickCustom: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var customT by remember { mutableStateOf("") }
    SimpleOptionSheet(
        title = "Choose Change of Variable (t = ...)",
        subtitle = "Tap a preset or type your own substitution (SymPy inverts & shifts target!).",
        onDismiss = onDismiss
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            color = OledColors.SurfaceElevated,
            border = BorderStroke(1.dp, Color(0xFFFB923C).copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Custom substitution t = ...", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFB923C), fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customT,
                        onValueChange = { customT = it },
                        placeholder = { Text("x - pi/4, 2x, 1/x", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFB923C),
                            unfocusedBorderColor = OledColors.BorderStrong,
                            focusedTextColor = OledColors.TextPrimary,
                            unfocusedTextColor = OledColors.TextPrimary
                        )
                    )
                    Button(
                        onClick = { val t = customT.trim(); if (t.isNotEmpty()) onPickCustom(t) },
                        enabled = customT.trim().isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFB923C), contentColor = Color.Black),
                        modifier = Modifier.height(50.dp)
                    ) { Text("Apply", fontWeight = FontWeight.ExtraBold) }
                }
            }
        }
        opts.substOptions.forEach { opt ->
            SheetChoiceRow(label = opt.label, selected = false, accent = Color(0xFFFB923C)) {
                onPickPreset(opt)
            }
        }
    }
}

@Composable
private fun AtomicExprSheet(
    title: String,
    subtitle: String,
    placeholder: String,
    opts: SandboxOptions,
    accent: Color,
    onSubmit: (scope: String, expr: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedScope by remember(opts) { mutableStateOf("whole") }
    var exprText by remember { mutableStateOf("") }
    SimpleOptionSheet(title = title, subtitle = subtitle, onDismiss = onDismiss) {
        if (opts.hasFraction) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                opts.scopes.forEach { sc ->
                    val sel = selectedScope == sc.id
                    Surface(
                        modifier = Modifier.weight(1f).height(38.dp).clickable { selectedScope = sc.id },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) accent.copy(alpha = 0.2f) else OledColors.SurfaceElevated,
                        border = BorderStroke(1.dp, if (sel) accent else OledColors.Border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(sc.label.substringBefore(" "), fontSize = 11.5.sp, color = if (sel) accent else OledColors.TextSecondary)
                        }
                    }
                }
            }
        }
        QuickMathChips { tok -> exprText += tok }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = exprText,
                onValueChange = { exprText = it },
                placeholder = { Text(placeholder, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = OledColors.BorderStrong,
                    focusedTextColor = OledColors.TextPrimary,
                    unfocusedTextColor = OledColors.TextPrimary
                )
            )
            Button(
                onClick = { val t = exprText.trim(); if (t.isNotEmpty()) onSubmit(selectedScope, t) },
                enabled = exprText.trim().isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                modifier = Modifier.height(50.dp)
            ) { Text("Apply", fontWeight = FontWeight.ExtraBold) }
        }
    }
}

@Composable
private fun SimpleExprInputSheet(
    title: String,
    subtitle: String,
    placeholder: String,
    accent: Color,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var exprText by remember { mutableStateOf("") }
    SimpleOptionSheet(title = title, subtitle = subtitle, onDismiss = onDismiss) {
        QuickMathChips { tok -> exprText += tok }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = exprText,
                onValueChange = { exprText = it },
                placeholder = { Text(placeholder, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = OledColors.BorderStrong,
                    focusedTextColor = OledColors.TextPrimary,
                    unfocusedTextColor = OledColors.TextPrimary
                )
            )
            Button(
                onClick = { val t = exprText.trim(); if (t.isNotEmpty()) onSubmit(t) },
                enabled = exprText.trim().isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                modifier = Modifier.height(50.dp)
            ) { Text("Apply", fontWeight = FontWeight.ExtraBold) }
        }
    }
}

@Composable
private fun CustomLimitSheet(
    onSubmit: (expr: String, point: String, side: String, varName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var exprText by remember { mutableStateOf("") }
    var pointText by remember { mutableStateOf("0") }
    var side by remember { mutableStateOf("both") }
    var varName by remember { mutableStateOf("x") }
    SimpleOptionSheet(
        title = "Enter Any Custom Limit",
        subtitle = "Type any homework or National Exam limit (supports 'expr @ point' too!).",
        onDismiss = onDismiss
    ) {
        QuickMathChips { tok -> exprText += tok }
        OutlinedTextField(
            value = exprText,
            onValueChange = { exprText = it },
            label = { Text("Expression f(x) or u_n", fontSize = 12.sp) },
            placeholder = { Text("(sin(3x)-tan(x))/x^3", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = OledColors.Teal,
                unfocusedBorderColor = OledColors.BorderStrong,
                focusedTextColor = OledColors.TextPrimary,
                unfocusedTextColor = OledColors.TextPrimary
            )
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = pointText,
                onValueChange = { pointText = it },
                label = { Text("Target", fontSize = 12.sp) },
                placeholder = { Text("0, 1, pi, +oo, -oo", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OledColors.Primary,
                    unfocusedBorderColor = OledColors.BorderStrong,
                    focusedTextColor = OledColors.TextPrimary,
                    unfocusedTextColor = OledColors.TextPrimary
                )
            )
            listOf("x", "n").forEach { v ->
                val sel = varName == v
                Surface(
                    modifier = Modifier.size(44.dp).clickable {
                        varName = v
                        if (v == "n") pointText = "+oo"
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (sel) OledColors.Teal.copy(alpha = 0.22f) else OledColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (sel) OledColors.Teal else OledColors.Border)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(v, fontWeight = FontWeight.ExtraBold, color = if (sel) OledColors.Teal else OledColors.TextSecondary)
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("0", "0+", "0-", "1", "pi", "pi/2", "pi/4", "+oo", "-oo").forEach { pt ->
                Surface(
                    modifier = Modifier.clickable {
                        pointText = pt
                        side = when {
                            pt.endsWith("+") && pt != "+oo" -> "right"
                            pt.endsWith("-") && pt != "-oo" -> "left"
                            else -> "both"
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = OledColors.SurfaceElevated,
                    border = BorderStroke(1.dp, OledColors.BorderStrong)
                ) {
                    Text(pt, fontSize = 11.sp, color = OledColors.TextPrimary, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
            }
        }
        Button(
            onClick = { val e = exprText.trim(); if (e.isNotEmpty()) onSubmit(e, pointText.trim().ifEmpty { "0" }, side, varName) },
            enabled = exprText.trim().isNotEmpty(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = OledColors.Teal, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Open in Interactive Lab", fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun QuickMathChips(onInsert: (String) -> Unit) {
    val tokens = listOf("x", "n", "^", "(", ")", "/", "sqrt(", "sqrt[3](", "sin(", "cos(", "tan(", "ln(", "e^(", "pi", "+oo", "-oo")
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        tokens.forEach { tok ->
            Surface(
                modifier = Modifier.clickable { onInsert(tok) },
                shape = RoundedCornerShape(8.dp),
                color = OledColors.Background,
                border = BorderStroke(1.dp, OledColors.BorderStrong)
            ) {
                Text(tok, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF93C5FD), modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
            }
        }
    }
}

@Composable
private fun ScopeOnlySheet(
    title: String,
    subtitle: String,
    opts: List<SandboxOption>,
    accent: Color,
    onPickScope: (String) -> Unit,
    onDismiss: () -> Unit
) {
    SimpleOptionSheet(title = title, subtitle = subtitle, onDismiss = onDismiss) {
        opts.forEach { sc ->
            SheetChoiceRow(label = sc.label, selected = false, accent = accent) {
                onPickScope(sc.id)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleOptionSheet(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OledColors.Surface,
        contentColor = OledColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = OledColors.TextSecondary)
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = OledColors.TextSecondary)
            content()
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SheetChoiceRow(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(13.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else OledColors.SurfaceElevated,
        border = BorderStroke(1.dp, if (selected) accent else OledColors.BorderStrong)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = if (selected) accent else OledColors.TextPrimary, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LabActionTile(
    title: String,
    caption: String,
    icon: ImageVector,
    accent: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onLongClick: () -> Unit = {},
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.38f
    Surface(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(13.dp))
            .combinedClickable(
                onClick = { if (enabled) onClick() },
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(13.dp),
        color = if (enabled) accent.copy(alpha = 0.12f) else OledColors.Surface,
        border = BorderStroke(1.dp, if (enabled) accent.copy(alpha = 0.55f) else OledColors.Border)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent.copy(alpha = alpha), modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = OledColors.TextPrimary.copy(alpha = alpha), maxLines = 1)
                Text(caption, fontSize = 9.5.sp, color = OledColors.TextSecondary.copy(alpha = alpha), maxLines = 2, lineHeight = 11.sp, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LabMiniToolBtn(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val activeTint = if (enabled) tint else OledColors.TextMuted
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .combinedClickable(
                onClick = { if (enabled) onClick() },
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(11.dp),
        color = OledColors.Surface,
        border = BorderStroke(1.dp, if (enabled) tint.copy(alpha = 0.5f) else OledColors.Border)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = activeTint, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(label, fontSize = 11.5.sp, color = activeTint, maxLines = 1)
        }
    }
}

@Composable
private fun LabPickerChip(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(38.dp).clickable { onClick() },
        shape = RoundedCornerShape(11.dp),
        color = OledColors.Surface,
        border = BorderStroke(1.dp, OledColors.BorderStrong)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(text, style = MaterialTheme.typography.labelSmall, color = OledColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LabIconBtn(icon: ImageVector, desc: String, tint: Color, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(38.dp).clickable { onClick() },
        shape = RoundedCornerShape(11.dp),
        color = OledColors.Surface,
        border = BorderStroke(1.dp, OledColors.BorderStrong)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(18.dp))
        }
    }
}
