package com.rui.zteplus.mate.ui

import com.rui.zteplus.mate.*
import androidx.compose.foundation.layout.height

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.rui.zteplus.mate.ZteApi

@Composable
fun PluginWebViewScreen(
    title: String,
    url: String,
    onClose: () -> Unit,
    onToast: (String) -> Unit,
    topInset: Dp = 0.dp
) {
    val p = LocalPalette.current
    var webView by remember { mutableStateOf<WebView?>(null) }

    fun syncCookie() {
        val raw = ZteApi.sessionCookie()
        if (raw.isBlank()) return
        val pair = raw.substringBefore(';').trim()
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setCookie(ZteApi.baseUrl, "$pair; Path=/")
        cm.flush()
    }

    BackHandler(enabled = true) {
        val w = webView
        if (w != null && w.canGoBack()) w.goBack() else onClose()
    }

    // 顶部由统一的固定透明毛玻璃栏覆盖（含返回键），WebView 从玻璃栏下方开始
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.bg, p.bgGradientEnd)))) {
        AndroidView(
            modifier = Modifier.fillMaxSize().padding(top = topInset),
            factory = { ctx ->
                WebView(ctx).apply {
                    configureWebView(onError = { onToast("页面加载异常，请检查连接") })
                    webView = this
                    syncCookie()
                    loadUrl(url)
                }
            },
            update = { w ->
                if (w.url == null) {
                    syncCookie()
                    w.loadUrl(url)
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun WebView.configureWebView(onError: (String) -> Unit) {
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        javaScriptCanOpenWindowsAutomatically = true
        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        userAgentString = (userAgentString.orEmpty() + " ZTEPlusMate/1.2")
    }
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
            if (url == null) return false
            return !(url.startsWith("http://") || url.startsWith("https://"))
        }

        override fun onReceivedError(
            view: WebView?,
            request: android.webkit.WebResourceRequest?,
            error: android.webkit.WebResourceError?
        ) {
            if (request?.isForMainFrame == true) onError("插件管理页加载失败")
        }
    }
}
