package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.SongItem
import com.example.model.TextFormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray

interface SoundCloudListener {
    fun onSoundCloudTracksReady(tracks: List<SongItem>)
    fun onSoundCloudMetadataUpdated(updates: List<SongItem>)
    fun onSoundCloudPlay(currentTrackJson: String?)
    fun onSoundCloudPause()
    fun onSoundCloudFinish()
    fun onSoundCloudProgress(relativePosition: Float, currentPositionMs: Long)
    fun onSoundCloudError(message: String)
}

class SoundCloudBridge(
    context: Context,
    private val scope: CoroutineScope,
    private val listener: SoundCloudListener
) {
    val webView: WebView = WebView(context)
    private var isReady = false

    init {
        configureWebView()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        webView.layoutParams = ViewGroup.LayoutParams(1, 1)
        webView.alpha = 0f
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = settingsUserAgent(userAgentString)
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
                if (request.resources.contains(android.webkit.PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)) {
                    request.deny()
                } else {
                    super.onPermissionRequest(request)
                }
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                if (failingUrl?.contains("soundcloud.com") == true) {
                    scope.launch(Dispatchers.Main) {
                        listener.onSoundCloudError("Không tải được danh sách SoundCloud.")
                    }
                }
            }
        }
        webView.addJavascriptInterface(JsBridge(), "AndroidBridge")
        webView.loadDataWithBaseURL(
            "https://w.soundcloud.com",
            buildWidgetHtml(),
            "text/html",
            "UTF-8",
            null
        )
    }

    private fun settingsUserAgent(base: String): String {
        return "$base Chrome/120.0.0.0 Mobile Safari/537.36"
    }

    fun skip(index: Int, autoPlay: Boolean) {
        if (!isReady) return
        evalJs("window.scSkipAndPlay($index, $autoPlay);")
    }

    fun play() {
        if (!isReady) return
        evalJs("window.scPlay();")
    }

    fun pause() {
        if (!isReady) return
        evalJs("window.scPause();")
    }

    fun seekToRatio(ratio: Float) {
        if (!isReady) return
        evalJs("window.scSeekRatio($ratio);")
    }

    fun seekToStartAndPlay() {
        if (!isReady) return
        evalJs("window.scReplayCurrent();")
    }

    fun syncMetadata() {
        if (!isReady) return
        evalJs("window.scSyncMetadata();")
    }

    fun reload() {
        isReady = false
        webView.loadDataWithBaseURL(
            "https://w.soundcloud.com",
            buildWidgetHtml(),
            "text/html",
            "UTF-8",
            null
        )
    }

    fun destroy() {
        webView.removeJavascriptInterface("AndroidBridge")
        webView.stopLoading()
        webView.destroy()
    }

    private fun evalJs(script: String) {
        scope.launch(Dispatchers.Main) {
            webView.evaluateJavascript(script, null)
        }
    }

    private inner class JsBridge {
        @JavascriptInterface
        fun onTracksReady(jsonStr: String) {
            val items = parseTracksJson(jsonStr)
            scope.launch(Dispatchers.Main) {
                isReady = true
                if (items.isEmpty()) {
                    listener.onSoundCloudError("Không tải được danh sách SoundCloud.")
                } else {
                    listener.onSoundCloudTracksReady(items)
                }
            }
        }

        @JavascriptInterface
        fun onMetadataUpdated(jsonStr: String) {
            val items = parseTracksJson(jsonStr)
            if (items.isNotEmpty()) {
                scope.launch(Dispatchers.Main) {
                    listener.onSoundCloudMetadataUpdated(items)
                }
            }
        }

        @JavascriptInterface
        fun onPlay(currentTrackJson: String?) {
            scope.launch(Dispatchers.Main) {
                listener.onSoundCloudPlay(currentTrackJson)
            }
        }

        @JavascriptInterface
        fun onPause() {
            scope.launch(Dispatchers.Main) {
                listener.onSoundCloudPause()
            }
        }

        @JavascriptInterface
        fun onFinish() {
            scope.launch(Dispatchers.Main) {
                listener.onSoundCloudFinish()
            }
        }

        @JavascriptInterface
        fun onProgress(relativePos: Double, currentPosMs: Long) {
            scope.launch(Dispatchers.Main) {
                listener.onSoundCloudProgress(relativePos.toFloat().coerceIn(0f, 1f), currentPosMs)
            }
        }

        @JavascriptInterface
        fun onError(msg: String) {
            scope.launch(Dispatchers.Main) {
                listener.onSoundCloudError(msg)
            }
        }
    }

    private fun parseTracksJson(jsonStr: String): List<SongItem> {
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val rawTitle = obj.optString("title", "")
                    val hasTitle = rawTitle.isNotBlank()
                    val artist = obj.optString("artist", "")
                    val durationMs = obj.optLong("durationMs", 0L)
                    add(
                        SongItem(
                            id = "sc_$i",
                            title = if (hasTitle) TextFormatUtils.cleanSongTitle(rawTitle) else "ĐANG TẢI TÊN BÀI ${i + 1}...",
                            fullTitle = if (hasTitle) rawTitle else "Bài hát ${i + 1}",
                            artist = artist,
                            duration = TextFormatUtils.formatMs(durationMs),
                            durationMs = durationMs,
                            isSoundCloud = true,
                            scIndex = i,
                            isLoadedMeta = hasTitle
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun buildWidgetHtml(): String = """
        <!DOCTYPE html>
        <html>
        <head><meta charset="utf-8" /></head>
        <body style="margin:0;padding:0;background:transparent;">
          <iframe id="sc-widget"
            width="100%" height="300" scrolling="no" frameborder="no" allow="autoplay"
            src="https://w.soundcloud.com/player/?url=https%3A%2F%2Fsoundcloud.com%2F1chai65%2Fsets%2Ftet-nhac%3Fsi%3Da85e5ae706b94eb8a31b3eda83d87038&auto_play=false&hide_related=true&show_comments=false&show_user=false&show_reposts=false&visual=false">
          </iframe>
          <script src="https://w.soundcloud.com/player/api.js"></script>
          <script>
            (function() {
              if (typeof SC === 'undefined' || !SC.Widget) {
                AndroidBridge.onError('Không kết nối được SoundCloud API.');
                return;
              }
              var widget = SC.Widget(document.getElementById('sc-widget'));
              function mapSounds(list) {
                return (list || []).map(function(s, idx) {
                  return {
                    index: idx,
                    title: s && s.title ? s.title : '',
                    artist: s && s.user && s.user.username ? s.user.username : '',
                    durationMs: s && s.duration ? s.duration : 0
                  };
                });
              }

              widget.bind(SC.Widget.Events.READY, function() {
                widget.getSounds(function(scSounds) {
                  if (scSounds && scSounds.length > 0) {
                    AndroidBridge.onTracksReady(JSON.stringify(mapSounds(scSounds)));
                    var retries = 0;
                    var timer = setInterval(function() {
                      retries++;
                      widget.getSounds(function(updated) {
                        if (updated && updated.length > 0) {
                          AndroidBridge.onMetadataUpdated(JSON.stringify(mapSounds(updated)));
                          var allDone = updated.every(function(u) { return Boolean(u && u.title); });
                          if (allDone || retries >= 10) clearInterval(timer);
                        }
                      });
                    }, 2500);
                  } else {
                    widget.getCurrentSound(function(s) {
                      if (!s) {
                        AndroidBridge.onError('Không tải được danh sách SoundCloud.');
                      } else {
                        AndroidBridge.onTracksReady(JSON.stringify(mapSounds([s])));
                      }
                    });
                  }
                });
              });

              widget.bind(SC.Widget.Events.PLAY_PROGRESS, function(data) {
                var rel = (data && typeof data.relativePosition === 'number') ? data.relativePosition : 0;
                var pos = (data && typeof data.currentPosition === 'number') ? Math.floor(data.currentPosition) : 0;
                AndroidBridge.onProgress(rel, pos);
              });

              widget.bind(SC.Widget.Events.PLAY, function() {
                widget.getCurrentSound(function(sound) {
                  var payload = sound ? JSON.stringify({
                    title: sound.title || '',
                    artist: sound.user && sound.user.username ? sound.user.username : '',
                    durationMs: sound.duration || 0
                  }) : '';
                  AndroidBridge.onPlay(payload);
                });
                window.scSyncMetadata();
              });

              widget.bind(SC.Widget.Events.PAUSE, function() {
                AndroidBridge.onPause();
              });

              widget.bind(SC.Widget.Events.FINISH, function() {
                AndroidBridge.onFinish();
              });

              window.scSkipAndPlay = function(idx, autoPlay) {
                widget.skip(idx);
                if (autoPlay) widget.play();
                else widget.pause();
              };
              window.scPlay = function() { widget.play(); };
              window.scPause = function() { widget.pause(); };
              window.scSeekRatio = function(ratio) {
                widget.getDuration(function(dur) {
                  if (dur) widget.seekTo(dur * ratio);
                });
              };
              window.scReplayCurrent = function() {
                widget.seekTo(0);
                widget.play();
              };
              window.scSyncMetadata = function() {
                widget.getSounds(function(updated) {
                  if (updated && updated.length > 0) {
                    AndroidBridge.onMetadataUpdated(JSON.stringify(mapSounds(updated)));
                  }
                });
              };
            })();
          </script>
        </body>
        </html>
    """.trimIndent()
}
