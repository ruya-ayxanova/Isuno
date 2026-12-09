import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView

val webViewClient = object : android.webkit.WebViewClient() {
    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val url = request?.url.toString()

        if (url.endsWith(".mp4") || url.endsWith(".mkv") || url.contains(".m3u8")) {
            startDownload(view?.context, url)
        }

        return super.shouldInterceptRequest(view, request)
    }

    private fun startDownload(context: Context?, url: String) {
        context?.let { ctx ->
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle("Video İndiriliyor")
                .setDescription("Medya dosyası arka planda indiriliyor")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            val downloadManager = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            downloadManager.enqueue(request)
        }
    }
}
