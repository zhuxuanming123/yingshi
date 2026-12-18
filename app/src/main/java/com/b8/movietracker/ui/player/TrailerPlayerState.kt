package com.b8.movietracker.ui.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * 预告片播放状态：WebView 负责解码，Compose 通过 JS 桥读取进度、缓冲与控制播放。
 *
 * 为什么不用 ExoPlayer：TMDB 只给 YouTube 视频 key，没有可直接播放的媒体流地址。
 * 移动版观看页里有一个原生 `<video>` 元素，同源注入 JS 就能读到 `currentTime` /
 * `duration` / `buffered` 并调用 `play()/pause()`，从而驱动自定义控制条。
 */
@SuppressLint("SetJavaScriptEnabled")
class TrailerPlayerState(
    context: Context,
    private val videoKey: String,
) {


    /** 页面加载完成。 */
    var isReady by mutableStateOf(false)
        private set

    /** 主文档加载失败。 */
    var hasError by mutableStateOf(false)
        private set

    /** 是否正在播放。 */
    var isPlaying by mutableStateOf(false)
        private set

    /** 当前播放位置（毫秒）。 */
    var positionMs by mutableLongStateOf(0L)
        private set

    /** 总时长（毫秒），未知时为 0。 */
    var durationMs by mutableLongStateOf(0L)
        private set

    /** 已缓冲到的位置（毫秒）。 */
    var bufferedMs by mutableLongStateOf(0L)
        private set

    val webView: WebView = WebView(context.applicationContext).apply {
        setBackgroundColor(AndroidColor.BLACK)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        // 普通 WebView UA 带 "wv" 标记，YouTube 移动页会降级或拒绝播放
        settings.userAgentString = "Mozilla/5.0 (Linux; Android 13; Pixel 7) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        webChromeClient = WebChromeClient()
        webViewClient = object : WebViewClient() {
            private var retried = false

            override fun onPageFinished(view: WebView?, url: String?) {
                isReady = true
                view?.evaluateJavascript(CLEAN_PAGE_JS, null)
                // WebView 已放开自动播放，但 YouTube 页面仍可能停在「点一下才播」，
                // 这里主动 play 一次；失败就交给轮询继续尝试。
                view?.evaluateJavascript(PLAY_JS, null)
                view?.postDelayed({ view.evaluateJavascript(FIT_JS, null) }, 1_200L)
            }

            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?,
            ) {
                if (failingUrl?.startsWith("data:") == true || failingUrl == "about:blank") return
                if (!retried) {
                    retried = true
                    loadUrl(watchUrl())
                } else {
                    hasError = true
                    isReady = false
                }
            }
        }
        loadUrl(watchUrl())
    }

    /** 用户手动拖动进度时暂停轮询覆盖，避免进度条「回跳」。 */
    var isScrubbing by mutableStateOf(false)

    private var pollJob: Job? = null
    private var lastCommandAt = 0L

    /**
     * 开始轮询播放进度。
     *
     * 播放中 350ms 一次，暂停时 1200ms 一次；页面销毁时取消。
     */
    fun startPolling(scope: CoroutineScope) {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (true) {
                if (!isScrubbing) {
                    webView.evaluateJavascript(POLL_JS) { raw ->
                        parsePoll(raw)?.let { s ->
                            durationMs = s.durationMs
                            bufferedMs = s.bufferedMs
                            isPlaying = s.isPlaying
                            if (!isScrubbing && positionMs != s.positionMs) {
                                positionMs = s.positionMs
                            }
                        }
                    }
                }
                delay(if (isPlaying) 350L else 1200L)
            }
        }
    }

    fun play() {
        lastCommandAt = System.currentTimeMillis()
        isPlaying = true
        webView.evaluateJavascript(PLAY_JS, null)
    }

    fun pause() {
        lastCommandAt = System.currentTimeMillis()
        isPlaying = false
        webView.evaluateJavascript(PAUSE_JS, null)
    }

    fun toggle() {
        if (isPlaying) pause() else play()
    }

    fun seekTo(ms: Long) {
        val seconds = (ms.coerceAtLeast(0L) / 1000.0)
        positionMs = ms
        lastCommandAt = System.currentTimeMillis()
        webView.evaluateJavascript(
            "(function(){var v=document.querySelector('video');if(v){v.currentTime=$seconds;}})()",
            null,
        )
    }

    /** 页面销毁：停止加载、释放解码器与音频焦点。 */
    fun release() {
        pollJob?.cancel()
        pollJob = null
        runCatching {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.removeAllViews()
            webView.destroy()
        }
    }

    private fun watchUrl(): String =
        "https://m.youtube.com/watch?v=$videoKey&autoplay=1&playsinline=1"

    private data class Snapshot(
        val positionMs: Long,
        val durationMs: Long,
        val bufferedMs: Long,
        val isPlaying: Boolean,
    )

    private fun parsePoll(raw: String?): Snapshot? {
        if (raw.isNullOrBlank() || raw == "null" || raw == "\"\"") return null
        return runCatching {
            // evaluateJavascript 返回的是 JSON 字符串字面量，需要先剥掉一层引号
            val json = if (raw.startsWith("\"")) {
                JSONObject("{\"v\":$raw}").getString("v")
            } else {
                raw
            }
            val o = JSONObject(json)
            Snapshot(
                positionMs = (o.optDouble("t", 0.0) * 1).toLong(),
                durationMs = (o.optDouble("d", 0.0) * 1).toLong(),
                bufferedMs = (o.optDouble("b", 0.0) * 1).toLong(),
                isPlaying = o.optBoolean("p", false),
            )
        }.getOrNull()
    }

    private companion object {
        /** 关掉观看页的顶栏、简介与推荐列表，只留视频画面。 */
        const val CLEAN_PAGE_JS = """
            (function(){
              var style=document.getElementById('b8-clean');
              if(!style){
                style=document.createElement('style');
                style.id='b8-clean';
                style.textContent=
                  'html,body{margin:0!important;padding:0!important;background:#000!important;overflow:hidden!important}'+
                  'ytm-mobile-topbar-renderer,ytm-watch-metadata,ytm-single-column-watch-next-results-renderer,ytm-comment-section-renderer,ytm-engagement-panel-section-list-renderer{display:none!important}'+
                  '.ytp-chrome-bottom,.ytp-chrome-top,.ytp-gradient-bottom,.ytp-gradient-top,.ytp-pause-overlay,.ytp-unmute,.ytp-cued-thumbnail-overlay,.player-controls-content,#player-control-container{display:none!important}';
                document.head.appendChild(style);
              }
            })();
        """

        /** 读取播放位置 / 时长 / 缓冲结束点 / 是否播放中。 */
        const val FIT_JS = """
            (function(){
              var v=document.querySelector('video');
              if(!v) return 'novideo';
              var r=v.getBoundingClientRect();
              if(!r.width||!r.height) return 'nosize';
              var w=window.innerWidth, h=window.innerHeight;
              var s=Math.max(w/r.width, h/r.height);
              v.style.position='fixed';
              v.style.left='50%'; v.style.top='50%';
              v.style.width=r.width+'px'; v.style.height=r.height+'px';
              v.style.marginLeft=(-r.width/2)+'px'; v.style.marginTop=(-r.height/2)+'px';
              v.style.transform='scale('+s+')';
              v.style.transformOrigin='center center';
              v.style.zIndex='1';
              document.body.style.overflow='hidden';
              return 'ok'+(s.toFixed(2));
            })();
        """

        const val PLAY_JS = """
            (function(){
              var v=document.querySelector('video');
              if(!v) return '';
              v.muted=false;
              var p=v.play();
              if(p&&p.catch){p.catch(function(){});}
              return String(v.paused);
            })();
        """

        const val PAUSE_JS = """
            (function(){var v=document.querySelector('video');if(v&&!v.paused){v.pause();}})();
        """

        const val POLL_JS = """
            (function(){
              var v=document.querySelector('video');
              if(!v) return '';
              var b=0;
              if(v.buffered&&v.buffered.length>0){b=v.buffered.end(v.buffered.length-1);}
              return JSON.stringify({t:(v.currentTime||0)*1000,d:(v.duration||0)*1000,b:b*1000,p:!v.paused});
            })();
        """
    }
}