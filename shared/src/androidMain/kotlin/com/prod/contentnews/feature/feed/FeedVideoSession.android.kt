package com.prod.contentnews.feature.feed

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebChromeClient
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.view.ViewGroup
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.json.JSONObject

@Composable
actual fun rememberFeedVideoSession(enabled: Boolean): FeedVideoSession? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val session = remember(enabled, context, owner) {
        if (enabled) {
            val player = YouTubeTabPlayer(context)
            FeedVideoSession(player).also { session ->
                player.report = { id, metadata -> session.playbackReporter?.invoke(id, metadata) }
                session.pausePlayback = player::pause
            }
        } else null
    }
    DisposableEffect(session, owner) {
        val player = session?.platformPlayer as? YouTubeTabPlayer
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player?.background(true)
            if (event == Lifecycle.Event.ON_RESUME) player?.background(false)
        }
        owner.lifecycle.addObserver(observer)
        player?.background(!owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose { owner.lifecycle.removeObserver(observer); player?.close() }
    }
    return session
}

/** Exactly one WebView/IFrame per tab session. Never downloads YouTube streams. */
@SuppressLint("SetJavaScriptEnabled")
internal class YouTubeTabPlayer(context: Context) {
    var state by mutableStateOf("loading"); private set
    var ready by mutableStateOf(false); private set
    private val origin = "https://${context.packageName}/"
    private val handler = Handler(Looper.getMainLooper())
    private var clip = ""
    private var sound = false
    private var wantsPlay = false
    private var backgrounded = false
    private var closed = false
    private var lastCommand = ""
    var report: ((String, Map<String, String>) -> Unit)? = null
    private var selectedAt = 0L
    private var selections = 0
    private var reportedPlaying = false
    private var loadingTimeout: Runnable? = null
    private fun armLoadingTimeout() {
        loadingTimeout?.let(handler::removeCallbacks)
        loadingTimeout = Runnable { if (!closed && state == "loading") reportFailure() }
        handler.postDelayed(loadingTimeout!!, 20000)
    }
    val webView = WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
        setBackgroundColor(android.graphics.Color.BLACK)
        webChromeClient = WebChromeClient()
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> post { apply() } }
        addJavascriptInterface(object {
            @JavascriptInterface fun ready() { handler.post { if (!closed) { ready = true; lastCommand = ""; apply() } } }
            @JavascriptInterface fun changed(id: String, value: String) {
                handler.post {
                    if (!closed && (id == clip || id.isEmpty()) && value in setOf("loading", "playing", "paused", "blocked", "failed")) {
                        state = value
                        if ((value == "playing" && !reportedPlaying) || value == "failed" || value == "blocked") {
                            if (value == "playing") reportedPlaying = true
                            report?.invoke(clip, mapOf("state" to value, "startupKind" to if (selections <= 1) "initial" else "warm",
                                "latencyMs" to (android.os.SystemClock.elapsedRealtime() - selectedAt).coerceAtLeast(0).toString()))
                        }
                        if (value == "loading") armLoadingTimeout() else loadingTimeout?.let(handler::removeCallbacks)
                    }
                }
            }
        }, "TooBriefPlayer")
        webViewClient = object : WebViewClient() {
            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true && !closed) reportFailure()
            }
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString().orEmpty()
                return !com.prod.contentnews.util.SafeExternalUrl.isAllowedYouTubeEmbedNavigation(url)
            }
        }
        loadDataWithBaseURL(origin, html, "text/html", "UTF-8", null)
    }
    fun select(id: String, soundEnabled: Boolean, active: Boolean) {
        if (closed || !Regex("[A-Za-z0-9_-]{11}").matches(id)) return
        if (clip != id) { clip = id; state = "loading"; lastCommand = ""; selectedAt = android.os.SystemClock.elapsedRealtime(); selections++; reportedPlaying = false; armLoadingTimeout() }
        sound = soundEnabled; wantsPlay = active
        webView.post { apply() }
    }
    private fun apply() {
        if (closed || clip.isEmpty()) return
        val rect = Rect()
        val visible = webView.isShown && webView.getGlobalVisibleRect(rect) &&
            rect.width().toLong() * rect.height() > webView.width.toLong() * webView.height / 2
        val play = wantsPlay && !backgrounded && visible
        val command = "window.setClip&&window.setClip(${JSONObject.quote(clip)},$sound,$play);"
        if (command != lastCommand) { lastCommand = command; webView.evaluateJavascript(command, null) }
    }
    fun pause() { wantsPlay = false; lastCommand = ""; apply() }
    private fun reportFailure() {
        state = "failed"
        if (clip.isNotEmpty()) report?.invoke(clip, mapOf("state" to "failed",
            "startupKind" to if (selections <= 1) "initial" else "warm",
            "latencyMs" to (android.os.SystemClock.elapsedRealtime() - selectedAt).coerceAtLeast(0).toString()))
    }
    fun background(value: Boolean) { backgrounded = value; lastCommand = ""; apply() }
    fun retry() { ready = false; state = "loading"; lastCommand = ""; armLoadingTimeout(); webView.loadDataWithBaseURL(origin, html, "text/html", "UTF-8", null); webView.post { apply() } }
    fun play() { wantsPlay = true; lastCommand = ""; apply() }
    fun close() {
        if (closed) return
        pause(); closed = true
        loadingTimeout?.let(handler::removeCallbacks)
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.removeJavascriptInterface("TooBriefPlayer")
        webView.stopLoading(); webView.loadUrl("about:blank"); webView.destroy()
    }
    companion object {
        private val HTML = """
        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
        <style>html,body{margin:0;width:100%;height:100%;overflow:hidden;background:#000}
        #player{position:fixed;top:0;left:0;border:0}</style></head>
        <body><div id="player"></div><script>
        var player,ready=false,pending=null,current='';
        function sizePlayer(){var frame=document.getElementById('player');if(frame){frame.style.setProperty('width',innerWidth+'px','important');frame.style.setProperty('height',innerHeight+'px','important');}}
        addEventListener('resize',sizePlayer);
        function notify(state){TooBriefPlayer.changed(current,state);}
        window.setClip=function(id,sound,play){pending=[id,sound,play];if(!ready)return;
          if(sound)player.unMute();else player.mute();
          if(current!==id){current=id;if(play)player.loadVideoById(id);else player.cueVideoById(id);}
          if(play)player.playVideo();else player.pauseVideo();};
        function onYouTubeIframeAPIReady(){player=new YT.Player('player',{width:'100%',height:'100%',
          playerVars:{playsinline:1,autoplay:0,controls:1,enablejsapi:1,origin:'https://toobrief.com'},events:{
          onReady:function(){sizePlayer();ready=true;TooBriefPlayer.ready();if(pending)window.setClip.apply(null,pending);},
          onStateChange:function(e){notify(e.data===1?'playing':e.data===3?'loading':'paused');},
          onAutoplayBlocked:function(){notify('blocked');},onError:function(){notify('failed');}}});}
        </script><script src="https://www.youtube.com/iframe_api" onerror="notify('failed')"></script></body></html>
        """.trimIndent()
    }
    private val html get() = HTML.replace("https://toobrief.com", origin.trimEnd('/'))
}
