package io.crewdna.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.view.WindowManager
import android.webkit.*
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    companion object {
        private const val BASE_URL = "https://crewdna.vercel.app"
        private const val CAMERA_PERMISSION_REQUEST = 100
    }

    private lateinit var webView: WebView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var errorView: LinearLayout
    private lateinit var contentFrame: FrameLayout

    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var cameraPhotoPath: String? = null
    private var isAppReady = false

    // File chooser launcher
    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val resultUri = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.let { intent ->
                intent.clipData?.let { clip ->
                    Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
                } ?: intent.data?.let { arrayOf(it) }
            } ?: cameraPhotoPath?.let {
                val file = File(it)
                if (file.exists()) arrayOf(Uri.fromFile(file)) else null
            }
        } else null

        fileUploadCallback?.onReceiveValue(resultUri ?: arrayOf())
        fileUploadCallback = null
    }

    // Camera permission launcher
    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled elsewhere */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash screen
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !isAppReady }

        super.onCreate(savedInstanceState)

        // Edge-to-edge
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.parseColor("#1C1210")
        window.navigationBarColor = Color.parseColor("#1C1210")
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        // Prevent screenshots in recent apps (optional security)
        // window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)

        setContentView(R.layout.activity_main)

        contentFrame = findViewById(R.id.contentFrame)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        webView = findViewById(R.id.webView)
        progressBar = findViewById(R.id.progressBar)
        errorView = findViewById(R.id.errorView)

        setupSwipeRefresh()
        setupWebView()

        // Check network and load
        if (isNetworkAvailable()) {
            loadUrl(getDeepLinkUrl() ?: BASE_URL)
        } else {
            showError()
        }

        // Retry button
        findViewById<View>(R.id.retryButton).setOnClickListener {
            if (isNetworkAvailable()) {
                hideError()
                webView.reload()
            }
        }
    }

    private fun getDeepLinkUrl(): String? {
        return intent?.data?.toString()?.takeIf { it.contains("crewdna") }
    }

    // ── WebView Setup ──────────────────────────────────────────────────

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = true
            mediaPlaybackRequiresUserGesture = false
            setSupportZoom(false)
            builtInZoomControls = false

            // Performance
            setRenderPriority(WebSettings.RenderPriority.HIGH)

            // User agent — append CrewDNA identifier
            userAgentString = "$userAgentString CrewDNA-Android/1.0"
        }

        // Cookie support
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = CrewDNAWebViewClient()
        webView.webChromeClient = CrewDNAChromeClient()

        // Scroll listener for swipe-to-refresh (only enable at top)
        webView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            swipeRefresh.isEnabled = scrollY == 0
        }
    }

    // ── Swipe to Refresh ───────────────────────────────────────────────

    private fun setupSwipeRefresh() {
        swipeRefresh.apply {
            setColorSchemeColors(
                Color.parseColor("#E85D04"),  // orange
                Color.parseColor("#E1306C"),  // magenta
                Color.parseColor("#0095F6"),  // electric blue
            )
            setProgressBackgroundColorSchemeColor(Color.parseColor("#1C1210"))
            setOnRefreshListener {
                webView.reload()
            }
        }
    }

    // ── WebView Client ─────────────────────────────────────────────────

    inner class CrewDNAWebViewClient : WebViewClient() {

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            progressBar.visibility = View.VISIBLE
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            progressBar.visibility = View.GONE
            swipeRefresh.isRefreshing = false
            isAppReady = true

            // Inject CSS to hide any mobile browser banners and ensure proper viewport
            view?.evaluateJavascript("""
                (function() {
                    // Match status bar color to app theme
                    var meta = document.querySelector('meta[name="theme-color"]');
                    if (!meta) {
                        meta = document.createElement('meta');
                        meta.name = 'theme-color';
                        document.head.appendChild(meta);
                    }
                    meta.content = '#1C1210';

                    // Add bottom padding for Android nav bar
                    document.body.style.paddingBottom = '24px';
                })();
            """.trimIndent(), null)
        }

        override fun onReceivedError(
            view: WebView?, request: WebResourceRequest?, error: WebResourceError?
        ) {
            super.onReceivedError(view, request, error)
            if (request?.isForMainFrame == true) {
                showError()
            }
        }

        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val url = request?.url?.toString() ?: return false

            // Keep CrewDNA URLs in the WebView
            if (url.contains("crewdna.vercel.app") || url.contains("crewdna.io")) {
                return false
            }

            // OAuth callbacks — keep in WebView
            if (url.contains("supabase") || url.contains("accounts.google.com") || url.contains("github.com/login")) {
                return false
            }

            // External links — open in browser
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {}
            return true
        }
    }

    // ── Chrome Client (file uploads, progress) ─────────────────────────

    inner class CrewDNAChromeClient : WebChromeClient() {

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            progressBar.progress = newProgress
        }

        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?
        ): Boolean {
            fileUploadCallback?.onReceiveValue(null)
            fileUploadCallback = filePathCallback

            val acceptTypes = fileChooserParams?.acceptTypes ?: arrayOf()
            val isImage = acceptTypes.any { it.contains("image") }

            val intents = mutableListOf<Intent>()

            // Camera intent
            if (isImage && hasCameraPermission()) {
                val photoFile = createImageFile()
                photoFile?.let {
                    cameraPhotoPath = it.absolutePath
                    val photoUri = FileProvider.getUriForFile(
                        this@MainActivity,
                        "$packageName.fileprovider",
                        it
                    )
                    intents.add(Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                        putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
                    })
                }
            }

            // File picker intent
            val pickerIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = if (isImage) "image/*" else "*/*"
                if (fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
            }

            val chooserIntent = Intent.createChooser(pickerIntent, "Select file")
            if (intents.isNotEmpty()) {
                chooserIntent.putExtra(Intent.EXTRA_INITIAL_INTENTS, intents.toTypedArray())
            }

            fileChooserLauncher.launch(chooserIntent)
            return true
        }

        // Fullscreen video support
        private var customView: View? = null
        private var customViewCallback: CustomViewCallback? = null

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            customView = view
            customViewCallback = callback
            contentFrame.addView(view)
            webView.visibility = View.GONE
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        override fun onHideCustomView() {
            contentFrame.removeView(customView)
            customView = null
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            webView.visibility = View.VISIBLE
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // ── Camera Helpers ─────────────────────────────────────────────────

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun createImageFile(): File? {
        return try {
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            File.createTempFile("CREWDNA_${timeStamp}_", ".jpg", storageDir)
        } catch (_: Exception) {
            null
        }
    }

    // ── Network ────────────────────────────────────────────────────────

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    // ── Error View ─────────────────────────────────────────────────────

    private fun showError() {
        errorView.visibility = View.VISIBLE
        webView.visibility = View.GONE
        progressBar.visibility = View.GONE
        swipeRefresh.isRefreshing = false
        isAppReady = true
    }

    private fun hideError() {
        errorView.visibility = View.GONE
        webView.visibility = View.VISIBLE
    }

    // ── Navigation ─────────────────────────────────────────────────────

    private fun loadUrl(url: String) {
        webView.loadUrl(url)
    }

    @Deprecated("Use onBackPressedDispatcher")
    override fun onBackPressed() {
        when {
            webView.canGoBack() -> webView.goBack()
            else -> super.onBackPressed()
        }
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
        CookieManager.getInstance().flush()
    }

    override fun onPause() {
        webView.onPause()
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
