package vn.hcmut.culesverse.ui.matches

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import vn.hcmut.culesverse.BuildConfig

/**
 * YouTube's own embedded player (IFrame API) in a WebView, the way YouTube allows other apps to
 * show its videos: its controls, logo and adverts stay, and nothing is downloaded (FR-07).
 * It starts at once, because it is only shown after the user tapped a highlight. It stops when
 * it leaves the screen and pauses when the app goes to the background.
 *
 * One player shows one video: wrap it in key(videoId) when the video can change.
 *
 * [onError] is called when the video cannot be played here: removed, private, embedding not
 * allowed by its owner, or no connection.
 */
@Composable
fun YouTubePlayer(videoId: String, modifier: Modifier = Modifier, onError: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val currentOnError by rememberUpdatedState(onError)
    val fullscreen = remember(activity) { activity?.let(::FullscreenVideo) }
    val webView = remember {
        WebView(context).apply { showVideo(videoId, fullscreen) { currentOnError() } }
    }

    // Back leaves full screen first, then the match page.
    BackHandler(enabled = fullscreen?.isOpen == true) { fullscreen?.close() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        webView.evaluateJavascript("if (window.player && player.pauseVideo) player.pauseVideo()", null)
        webView.onPause()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { webView.onResume() }
    DisposableEffect(webView) {
        onDispose {
            fullscreen?.close()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }
    AndroidView(factory = { webView }, modifier = modifier)
}

/** Only this one method is visible to the page's JavaScript; it arrives on a background thread. */
private class PlayerBridge(private val view: View, private val onError: () -> Unit) {
    @JavascriptInterface
    fun onError() {
        view.post(onError)
    }
}

@SuppressLint("SetJavaScriptEnabled") // the IFrame API is JavaScript; the page is our own HTML below
private fun WebView.showVideo(videoId: String, fullscreen: FullscreenVideo?, onError: () -> Unit) {
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    setBackgroundColor(android.graphics.Color.BLACK)
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.mediaPlaybackRequiresUserGesture = false // the user already tapped Play in the app
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    addJavascriptInterface(PlayerBridge(this, onError), "CulesVerse")
    webChromeClient = object : WebChromeClient() {
        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            fullscreen?.open(view, callback) ?: callback.onCustomViewHidden()
        }

        override fun onHideCustomView() {
            fullscreen?.close()
        }
    }
    webViewClient = object : WebViewClient() {
        // Links in the player (title, "Watch on YouTube") open outside, never inside this small view.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (!request.isForMainFrame) return false
            if (request.url.scheme == "https") {
                runCatching { view.context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
            }
            return true
        }

        // Without this the whole app would be closed when Android stops the WebView's process.
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            view.post(onError)
            return true
        }
    }
    loadDataWithBaseURL(APP_ORIGIN, playerHtml(videoId, APP_ORIGIN), "text/html", "utf-8", null)
}

/** YouTube asks an app to identify itself with "https://<application id>" as the referrer (else error 153). */
private const val APP_ORIGIN = "https://${BuildConfig.APPLICATION_ID}"

/** [videoId] comes from [youTubeVideoId], so it holds only letters, digits, "-" and "_". */
private fun playerHtml(videoId: String, origin: String) = """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="referrer" content="strict-origin-when-cross-origin">
<style>html, body, #player { margin: 0; width: 100%; height: 100%; background: #000; overflow: hidden; border: 0 }</style>
</head>
<body>
<div id="player"></div>
<script>
var player;
function onYouTubeIframeAPIReady() {
  player = new YT.Player('player', {
    width: '100%', height: '100%', videoId: '$videoId',
    playerVars: { autoplay: 1, playsinline: 1, rel: 0, origin: '$origin', widget_referrer: '$origin' },
    events: { onError: function () { CulesVerse.onError(); } }
  });
}
</script>
<script src="https://www.youtube.com/iframe_api" onerror="CulesVerse.onError()"></script>
</body>
</html>
"""

/**
 * The player's full-screen button: the video covers the whole window in landscape, without the
 * system bars, and everything is put back afterwards. (MainActivity handles rotation itself, see
 * the manifest, so the video keeps playing.)
 */
private class FullscreenVideo(private val activity: Activity) {
    var isOpen by mutableStateOf(false)
        private set
    private var container: FrameLayout? = null
    private var callback: WebChromeClient.CustomViewCallback? = null
    private val bars get() = WindowCompat.getInsetsController(activity.window, activity.window.decorView)

    fun open(video: View, onHidden: WebChromeClient.CustomViewCallback) {
        if (isOpen) return onHidden.onCustomViewHidden()
        val match = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        container = FrameLayout(activity).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(video, match)
        }
        callback = onHidden
        (activity.window.decorView as ViewGroup).addView(container, match)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        isOpen = true
    }

    fun close() {
        if (!isOpen) return
        isOpen = false // first: the callback below makes the WebView call close() again
        container?.let { it.removeAllViews(); (activity.window.decorView as ViewGroup).removeView(it) }
        container = null
        bars.show(WindowInsetsCompat.Type.systemBars())
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        callback?.onCustomViewHidden()
        callback = null
    }
}
