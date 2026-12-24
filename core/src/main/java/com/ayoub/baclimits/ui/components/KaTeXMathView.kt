package com.ayoub.baclimits.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.webkit.WebViewAssetLoader
import com.ayoub.baclimits.data.LocalizedMessage
import com.ayoub.baclimits.data.SolutionStepData
import com.ayoub.baclimits.ui.i18n.AppStrings
import com.ayoub.baclimits.ui.theme.OledColors
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

class AndroidMathBridge(
    private val onMetricsUpdate: (heightCssPx: Int, overflows: Boolean) -> Unit,
    private val onNodeTapCallback: ((String) -> Unit)? = null,
    private val onDragStartCallback: ((String) -> Unit)? = null,
    private val onDragDropCallback: ((dragId: String, targetId: String, action: String) -> Unit)? = null,
    private val onHapticCallback: ((String) -> Unit)? = null
) {
    @JavascriptInterface
    fun onMetrics(heightCssPx: Int, overflows: Boolean) {
        onMetricsUpdate(heightCssPx, overflows)
    }

    @JavascriptInterface
    fun onNodeTap(nodeId: String) {
        onNodeTapCallback?.invoke(nodeId)
    }

    @JavascriptInterface
    fun onDragStart(nodeId: String) {
        onDragStartCallback?.invoke(nodeId)
    }

    @JavascriptInterface
    fun onDragDrop(dragId: String, targetId: String, action: String) {
        onDragDropCallback?.invoke(dragId, targetId, action)
    }

    @JavascriptInterface
    fun onHaptic(kind: String) {
        onHapticCallback?.invoke(kind)
    }
}

@SuppressLint("ViewConstructor")
private class MathCanvasWebView(context: Context) : WebView(context) {
    var allowHorizontalPan: Boolean = true
    var allowNodeDrag: Boolean = false
    var isNodeDragActive: Boolean = false
    var onTapFormula: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f
    private var isDragging = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                isDragging = false
                if (allowHorizontalPan || allowNodeDrag) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (isNodeDragActive) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                } else {
                    val dx = abs(event.x - downX)
                    val dy = abs(event.y - downY)
                    if (dx > touchSlop || dy > touchSlop) {
                        isDragging = true
                        if (dy > dx * 1.15f && !allowNodeDrag) {
                            parent?.requestDisallowInterceptTouchEvent(false)
                        } else if (dy > dx * 1.8f && allowNodeDrag) {
                            // Keep parent locked during sharp vertical breakaway drags inside Lab!
                            parent?.requestDisallowInterceptTouchEvent(true)
                        } else if (allowHorizontalPan) {
                            parent?.requestDisallowInterceptTouchEvent(true)
                        } else {
                            parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                isNodeDragActive = false
                parent?.requestDisallowInterceptTouchEvent(false)
                if (!isDragging) {
                    onTapFormula?.invoke()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                isNodeDragActive = false
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onTouchEvent(event)
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredMathWebView(
    context: Context,
    bridge: AndroidMathBridge,
    onPageReady: (WebView) -> Unit
): MathCanvasWebView {
    val assetLoader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .build()

    return MathCanvasWebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        setBackgroundColor(AndroidColor.TRANSPARENT)
        overScrollMode = View.OVER_SCROLL_NEVER
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = false
            allowFileAccess = false
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = false
            loadWithOverviewMode = false
        }

        addJavascriptInterface(bridge, "AndroidMathBridge")

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val uri = request.url
                if (uri.host == "appassets.androidplatform.net") {
                    return assetLoader.shouldInterceptRequest(uri)
                }
                // Strictly block all external network requests (100% offline sandbox)
                return WebResourceResponse("text/plain", "UTF-8", 403, "Offline", emptyMap(), null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (view != null) {
                    onPageReady(view)
                }
            }
        }

        loadUrl("https://appassets.androidplatform.net/assets/katex_stage.html")
    }
}

private fun safeDestroyWebView(wv: MathCanvasWebView) {
    try {
        wv.onTapFormula = null
        wv.stopLoading()
        wv.removeJavascriptInterface("AndroidMathBridge")
        (wv.parent as? ViewGroup)?.removeView(wv)
        wv.clearHistory()
        wv.destroy()
    } catch (_: Throwable) {
    }
}

@Composable
fun KaTeXFormulaView(
    latex: String,
    modifier: Modifier = Modifier,
    displayMode: Boolean = true,
    fontPx: Float = 20f,
    minScale: Float = 0.72f,
    centerWhenFits: Boolean = true,
    minHeightDp: Int = 56,
    onOverflowChanged: ((Boolean) -> Unit)? = null,
    onTap: (() -> Unit)? = null,
    interactive: Boolean = false,
    selectedNodeId: String? = null,
    pairNodeIds: List<String> = emptyList(),
    onNodeTap: ((String) -> Unit)? = null,
    onComputeDragTargets: ((dragId: String) -> String)? = null,
    onDragDrop: ((dragId: String, targetId: String, action: String) -> Unit)? = null,
    onHaptic: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    var measuredHeightDp by remember { mutableIntStateOf(minHeightDp) }
    var overflows by remember { mutableStateOf(false) }
    var pageReady by remember { mutableStateOf(false) }
    var isDisposed by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<MathCanvasWebView?>(null) }

    val latestLatex by rememberUpdatedState(latex)
    val latestDisplay by rememberUpdatedState(displayMode)
    val latestFontPx by rememberUpdatedState(fontPx)
    val latestMinScale by rememberUpdatedState(minScale)
    val latestCenter by rememberUpdatedState(centerWhenFits)
    val latestInteractive by rememberUpdatedState(interactive)
    val latestSelectedNode by rememberUpdatedState(selectedNodeId ?: "")
    val latestPairCsv by rememberUpdatedState(pairNodeIds.joinToString(","))
    val latestOnOverflow by rememberUpdatedState(onOverflowChanged)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnNodeTap by rememberUpdatedState(onNodeTap)
    val latestOnComputeTargets by rememberUpdatedState(onComputeDragTargets)
    val latestOnDragDrop by rememberUpdatedState(onDragDrop)
    val latestOnHaptic by rememberUpdatedState(onHaptic)

    fun pushRender(wv: WebView) {
        if (isDisposed) return
        try {
            val quoted = JSONObject.quote(latestLatex)
            val qSel = JSONObject.quote(latestSelectedNode)
            val qPair = JSONObject.quote(latestPairCsv)
            val js = "window.renderFormula($quoted, $latestDisplay, $latestFontPx, $latestMinScale, $latestCenter, $latestInteractive, $qSel, $qPair);"
            wv.evaluateJavascript(js, null)
        } catch (_: Throwable) {
        }
    }

    val bridge = remember {
        AndroidMathBridge(
            onMetricsUpdate = { heightCssPx, isOverflow ->
                if (isDisposed) return@AndroidMathBridge
                val clampedH = heightCssPx.coerceIn(minHeightDp, 460)
                webViewRef?.post {
                    if (isDisposed) return@post
                    measuredHeightDp = clampedH
                    overflows = isOverflow
                    webViewRef?.allowHorizontalPan = isOverflow
                    latestOnOverflow?.invoke(isOverflow)
                }
            },
            onNodeTapCallback = { nodeId ->
                if (isDisposed) return@AndroidMathBridge
                webViewRef?.post {
                    if (isDisposed) return@post
                    latestOnNodeTap?.invoke(nodeId)
                }
            },
            onDragStartCallback = { dragId ->
                if (isDisposed) return@AndroidMathBridge
                webViewRef?.post {
                    if (isDisposed) return@post
                    webViewRef?.isNodeDragActive = true
                    val json = latestOnComputeTargets?.invoke(dragId) ?: "{}"
                    val qJson = JSONObject.quote(json)
                    try { webViewRef?.evaluateJavascript("window.setDragTargets($qJson);", null) } catch (_: Throwable) {}
                }
            },
            onDragDropCallback = { dragId, targetId, action ->
                if (isDisposed) return@AndroidMathBridge
                webViewRef?.post {
                    if (isDisposed) return@post
                    webViewRef?.isNodeDragActive = false
                    latestOnDragDrop?.invoke(dragId, targetId, action)
                }
            },
            onHapticCallback = { kind ->
                if (isDisposed) return@AndroidMathBridge
                webViewRef?.post {
                    if (isDisposed) return@post
                    latestOnHaptic?.invoke(kind)
                }
            }
        )
    }

    val webView = remember {
        createConfiguredMathWebView(context, bridge) { wv ->
            if (!isDisposed) {
                pageReady = true
                pushRender(wv)
            }
        }.also { webViewRef = it }
    }

    LaunchedEffect(latestOnTap, interactive) {
        webView.onTapFormula = if (interactive) null else latestOnTap
    }

    LaunchedEffect(pageReady, latex, displayMode, fontPx, minScale, centerWhenFits, interactive) {
        if (pageReady && !isDisposed) {
            pushRender(webView)
        }
    }

    LaunchedEffect(pageReady, selectedNodeId, pairNodeIds, interactive) {
        if (pageReady && !isDisposed && interactive) {
            val qSel = JSONObject.quote(selectedNodeId ?: "")
            val qPair = JSONObject.quote(pairNodeIds.joinToString(","))
            try {
                webView.evaluateJavascript("window.setSelectedNode($qSel, $qPair);", null)
            } catch (_: Throwable) {
            }
        }
    }

    AndroidView(
        factory = { webView },
        update = { view ->
            if (!isDisposed) {
                view.onTapFormula = if (latestInteractive) null else latestOnTap
                view.allowHorizontalPan = overflows
                view.allowNodeDrag = latestInteractive
            }
        },
        onRelease = { view ->
            isDisposed = true
            webViewRef = null
            safeDestroyWebView(view)
        },
        modifier = modifier
            .fillMaxWidth()
            .height(measuredHeightDp.coerceAtLeast(minHeightDp).dp)
    )
}

@Composable
fun KaTeXStepsView(
    lang: String,
    hints: List<LocalizedMessage>,
    steps: List<SolutionStepData>,
    modifier: Modifier = Modifier,
    minHeightDp: Int = 120
) {
    val context = LocalContext.current
    var measuredHeightDp by remember { mutableIntStateOf(minHeightDp) }
    var pageReady by remember { mutableStateOf(false) }
    var isDisposed by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<MathCanvasWebView?>(null) }

    val payloadJson = remember(lang, hints, steps) {
        val hintsArr = JSONArray().apply {
            hints.forEach { h ->
                put(JSONObject().put("ar", h.ar).put("fr", h.fr))
            }
        }
        val stepsArr = JSONArray().apply {
            steps.forEach { s ->
                put(
                    JSONObject()
                        .put("title", JSONObject().put("ar", s.title.ar).put("fr", s.title.fr))
                        .put("explanation", JSONObject().put("ar", s.explanation.ar).put("fr", s.explanation.fr))
                        .put("latex", s.latex ?: JSONObject.NULL)
                )
            }
        }
        JSONObject()
            .put("lang", "en")
            .put("hints", hintsArr)
            .put("steps", stepsArr)
            .toString()
    }

    val latestPayload by rememberUpdatedState(payloadJson)

    fun pushDoc(wv: WebView) {
        if (isDisposed) return
        try {
            wv.evaluateJavascript("window.renderStepsDocument($latestPayload);", null)
        } catch (_: Throwable) {
        }
    }

    val bridge = remember {
        AndroidMathBridge(
            onMetricsUpdate = { heightCssPx, _ ->
                if (isDisposed) return@AndroidMathBridge
                val clampedH = heightCssPx.coerceIn(minHeightDp, 4200)
                webViewRef?.post {
                    if (isDisposed) return@post
                    measuredHeightDp = clampedH
                }
            }
        )
    }

    val webView = remember {
        createConfiguredMathWebView(context, bridge) { wv ->
            if (!isDisposed) {
                pageReady = true
                pushDoc(wv)
            }
        }.also {
            it.allowHorizontalPan = true
            webViewRef = it
        }
    }

    LaunchedEffect(pageReady, payloadJson) {
        if (pageReady && !isDisposed) {
            pushDoc(webView)
        }
    }

    AndroidView(
        factory = { webView },
        onRelease = { view ->
            isDisposed = true
            webViewRef = null
            safeDestroyWebView(view)
        },
        modifier = modifier
            .fillMaxWidth()
            .height(measuredHeightDp.dp)
    )
}

@Composable
fun KaTeXProseView(
    text: String,
    lang: String,
    modifier: Modifier = Modifier,
    fontPx: Float = 14f,
    colorHex: String = "#e2e8f0",
    fallbackColor: Color = OledColors.TextPrimary,
    minHeightDp: Int = 22,
    dir: String = "ltr"
) {
    if (!text.contains("$")) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = fontPx.sp),
            color = fallbackColor,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    var measuredHeightDp by remember { mutableIntStateOf(minHeightDp) }
    var pageReady by remember { mutableStateOf(false) }
    var isDisposed by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<MathCanvasWebView?>(null) }

    val latestText by rememberUpdatedState(text)
    val latestDir by rememberUpdatedState(if (dir == "rtl") "rtl" else "ltr")
    val latestFontPx by rememberUpdatedState(fontPx)
    val latestColor by rememberUpdatedState(colorHex)

    fun pushProse(wv: WebView) {
        if (isDisposed) return
        try {
            val qText = JSONObject.quote(latestText)
            val qDir = JSONObject.quote(latestDir)
            val qColor = JSONObject.quote(latestColor)
            wv.evaluateJavascript("window.renderProse($qText, $qDir, $latestFontPx, $qColor);", null)
        } catch (_: Throwable) {
        }
    }

    val bridge = remember {
        AndroidMathBridge(
            onMetricsUpdate = { heightCssPx, _ ->
                if (isDisposed) return@AndroidMathBridge
                val clampedH = heightCssPx.coerceIn(minHeightDp, 900)
                webViewRef?.post {
                    if (isDisposed) return@post
                    measuredHeightDp = clampedH
                }
            }
        )
    }

    val webView = remember {
        createConfiguredMathWebView(context, bridge) { wv ->
            if (!isDisposed) {
                pageReady = true
                pushProse(wv)
            }
        }.also {
            it.allowHorizontalPan = false
            webViewRef = it
        }
    }

    LaunchedEffect(pageReady, text, lang, dir, fontPx, colorHex) {
        if (pageReady && !isDisposed) {
            pushProse(webView)
        }
    }

    AndroidView(
        factory = { webView },
        onRelease = { view ->
            isDisposed = true
            webViewRef = null
            safeDestroyWebView(view)
        },
        modifier = modifier
            .fillMaxWidth()
            .height(measuredHeightDp.coerceAtLeast(minHeightDp).dp)
    )
}

@Composable
fun FullscreenFormulaDialog(
    latex: String,
    seed: String?,
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    var zoomScale by remember { mutableFloatStateOf(1.1f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = OledColors.Surface,
            border = BorderStroke(1.dp, OledColors.BorderStrong)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomOutMap,
                            contentDescription = null,
                            tint = OledColors.Primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.expandFormula,
                            style = MaterialTheme.typography.titleMedium,
                            color = OledColors.TextPrimary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.close,
                            tint = OledColors.TextSecondary
                        )
                    }
                }

                if (!seed.isNullOrBlank()) {
                    Surface(
                        color = OledColors.SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, OledColors.Border)
                    ) {
                        Text(
                            text = seed,
                            style = MaterialTheme.typography.labelSmall,
                            color = OledColors.Teal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(OledColors.Background, RoundedCornerShape(16.dp))
                        .padding(horizontal = 8.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    KaTeXFormulaView(
                        latex = latex,
                        displayMode = true,
                        fontPx = 22f * zoomScale,
                        minScale = if (zoomScale > 1.05f) 1.0f else 0.72f,
                        centerWhenFits = true,
                        minHeightDp = 120
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${strings.zoomLabel}: ${(zoomScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = OledColors.TextSecondary
                    )
                    TextButton(onClick = { zoomScale = 1.0f }) {
                        Text("100%", color = OledColors.Primary, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { zoomScale = (zoomScale - 0.15f).coerceAtLeast(0.75f) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = OledColors.SurfaceElevated,
                            contentColor = OledColors.TextPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = null)
                    }

                    Slider(
                        value = zoomScale,
                        onValueChange = { zoomScale = it },
                        valueRange = 0.75f..2.2f,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = OledColors.Primary,
                            activeTrackColor = OledColors.Primary,
                            inactiveTrackColor = OledColors.SurfaceHighlight
                        )
                    )

                    FilledTonalIconButton(
                        onClick = { zoomScale = (zoomScale + 0.15f).coerceAtMost(2.2f) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = OledColors.SurfaceElevated,
                            contentColor = OledColors.TextPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                    }
                }
            }
        }
    }
}
