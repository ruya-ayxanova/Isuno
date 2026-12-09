val webView: WebView = findViewById(R.id.webView)

webView.settings.javaScriptEnabled = true

webView.webViewClient = object : WebViewClient() {

override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {

// İstekleri burada yakalayıp analiz edebilirsiniz

return super.shouldInterceptRequest(view, request)

}

}

webView.loadUrl("[https://www.google.com](https://www.google.com)")

