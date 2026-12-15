package com.entrynav2.suite

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URI
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.Properties
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {

    private enum class AppLang(val code: String, val shortLabel: String, val displayName: String) {
        EN("en", "EN", "English"),
        IT("it", "IT", "Italiano");

        companion object {
            fun fromCode(code: String?): AppLang = if (code == "it") IT else EN
        }
    }

    private enum class ActiveTab {
        ANDROID_AUTO,
        CARPLAY,
        TERMINAL
    }

    private enum class Platform(
        val label: String,
        val repoOwner: String,
        val repoName: String,
        val accentHex: String,
        val subtitleEn: String,
        val subtitleIt: String
    ) {
        ANDROID_AUTO(
            label = "Android Auto",
            repoOwner = "Jiraiya43",
            repoName = "EntryNav2-Android-Auto",
            accentHex = "#10B981",
            subtitleEn = "Jiraiya43 • Native EntryAad plugin on iDrive",
            subtitleIt = "Jiraiya43 • Plugin EntryAad nativo su iDrive"
        ),
        CARPLAY(
            label = "Apple CarPlay",
            repoOwner = "oguzkarcan",
            repoName = "EntryNav2-CarPlay",
            accentHex = "#0A84FF",
            subtitleEn = "oguzkarcan • USB & Wireless with safe rollback",
            subtitleIt = "oguzkarcan • USB & Wireless con rollback sicuro"
        );

        fun subtitle(lang: AppLang): String = if (lang == AppLang.IT) subtitleIt else subtitleEn
    }

    private data class PlatformState(
        @Volatile var downloadedFile: File? = null,
        @Volatile var releaseTag: String? = null,
        @Volatile var releaseSha256: String? = null,
        @Volatile var releaseBody: String? = null,
        @Volatile var releaseDate: String? = null,
        @Volatile var remoteTag: String? = null,
        @Volatile var remoteBody: String? = null,
        @Volatile var remoteDate: String? = null,
        @Volatile var checksPassed: Boolean = false
    )

    companion object {
        private const val APP_VERSION = "1.0.0"
        private const val APP_AUTHOR = "audibert987"
        private const val APP_REPO_URL = "https://github.com/audibert987/EntryNav2-Suite"

        private const val PREFS_NAME = "entrynav2_suite_prefs"
        private const val KEY_LAST_IP = "last_hu_ip"
        private const val KEY_APP_LANG = "app_lang"
        private const val KEY_REMEMBER_PASS = "remember_hu_pass"
        private const val KEY_SAVED_PASS = "saved_hu_pass"
        private const val KEY_DISCLAIMER_ACCEPTED = "disclaimer_accepted_v1"
        private const val KEY_PKG_FILE_PREFIX = "pkg_file_"
        private const val KEY_PKG_TAG_PREFIX = "pkg_tag_"
        private const val KEY_PKG_SHA_PREFIX = "pkg_sha256_"
        private const val KEY_PKG_BODY_PREFIX = "pkg_body_"
        private const val KEY_PKG_DATE_PREFIX = "pkg_date_"
        private const val TERM_ACCENT_HEX = "#F59E0B"

        private val COL_BG = Color.parseColor("#0A0E14")
        private val COL_CARD = Color.parseColor("#121923")
        private val COL_INPUT = Color.parseColor("#0D131C")
        private val COL_BORDER = Color.parseColor("#233246")
        private val COL_TEXT = Color.parseColor("#F1F5F9")
        private val COL_MUTED = Color.parseColor("#94A3B8")
        private val COL_HINT = Color.parseColor("#64748B")
        private val COL_CONSOLE_BG = Color.parseColor("#070A0F")
        private val COL_DANGER = Color.parseColor("#EF4444")
        private val COL_BTN_SEC = Color.parseColor("#1C2736")
        private val COL_BTN_DISABLED = Color.parseColor("#17202C")

        private val ANSI_REGEX = Regex("\u001B\\[[;?0-9]*[ -/]*[@-~]|\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)")
        private val SHA256_HEX_REGEX = Regex("\\b[0-9A-Fa-f]{64}\\b")
        private val MAC_REGEX = Regex("\\b(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\\b")
        private val VIN_LABEL_REGEX = Regex("(?i)(vin\\s*[:=]\\s*)[A-HJ-NPR-Z0-9]{17}\\b")
        private val VIN_BMW_REGEX = Regex("\\b(?:WBA|WBS|WBY|WBX|WMW|WMZ|4US|5UX|3MW)[A-HJ-NPR-Z0-9]{14}\\b")
        private val UDID_HYPHEN_REGEX = Regex("\\b[0-9A-Fa-f]{8}-[0-9A-Fa-f]{16}\\b")
        private val UDID_LABEL_REGEX = Regex("(?i)(udid\\s*[:=]\\s*)[0-9A-Fa-f-]{24,45}\\b")
        private val SECRET_KV_REGEX = Regex("(?i)\\b(serial(?:_?number)?|pass(?:word|phrase)?|psk|auth_?key|private_?key|token)\\s*([:=])\\s*([^\\s,;\"']+)")
        private val IPV4_REGEX = Regex("(?<![\\d.vV/])((?:25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)(?:\\.(?:25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3})(?![\\d.])")
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val shellWriteExecutor = Executors.newSingleThreadExecutor()
    private val states = mapOf(
        Platform.ANDROID_AUTO to PlatformState(),
        Platform.CARPLAY to PlatformState()
    )

    @Volatile private var currentLang: AppLang = AppLang.EN
    @Volatile private var currentTab: ActiveTab = ActiveTab.ANDROID_AUTO
    @Volatile private var currentPlatform: Platform = Platform.ANDROID_AUTO
    @Volatile private var isBusy: Boolean = false
    private var isPasswordVisible: Boolean = false
    private var statusIsIdleReady: Boolean = true
    private var restoredSummary: List<String> = emptyList()

    // Interactive SSH Terminal state
    @Volatile private var shellSession: Session? = null
    @Volatile private var shellChannel: ChannelShell? = null
    @Volatile private var shellOut: OutputStream? = null
    @Volatile private var shellReaderThread: Thread? = null
    @Volatile private var isTerminalConnected: Boolean = false
    @Volatile private var isTerminalConnecting: Boolean = false
    private val commandHistory = mutableListOf<String>()
    private var historyCursor: Int = -1

    // Shared UI
    private lateinit var appTitleView: TextView
    private lateinit var appSubtitleView: TextView
    private lateinit var btnInfo: TextView
    private lateinit var btnLang: TextView
    private lateinit var statusBadge: TextView
    private lateinit var tabAndroidAuto: Button
    private lateinit var tabCarPlay: Button
    private lateinit var tabTerminal: Button
    private lateinit var hostInput: EditText
    private lateinit var btnScanIp: Button
    private lateinit var passInput: EditText
    private lateinit var btnTogglePass: ImageButton
    private lateinit var chkRememberPass: CheckBox

    // Installer UI (AA / CarPlay)
    private lateinit var platformCard: LinearLayout
    private lateinit var platformTitle: TextView
    private lateinit var platformSubtitle: TextView
    private lateinit var releaseBadge: TextView
    private lateinit var chkCleanInstall: CheckBox
    private lateinit var progressBar: ProgressBar
    private lateinit var btnDownload: Button
    private lateinit var btnVerify: Button
    private lateinit var btnInstall: Button
    private lateinit var btnExportLogs: Button
    private lateinit var btnUninstall: Button
    private lateinit var consoleCard: LinearLayout
    private lateinit var consoleTitleView: TextView
    private lateinit var logView: TextView
    private lateinit var scrollView: ScrollView
    private lateinit var btnCopyLog: Button
    private lateinit var btnClearLog: Button

    // SSH Terminal UI
    private lateinit var terminalCard: LinearLayout
    private lateinit var termStatusText: TextView
    private lateinit var btnTermConnect: Button
    private lateinit var btnTermCtrlC: Button
    private lateinit var btnTermCopy: Button
    private lateinit var btnTermClear: Button
    private lateinit var termScrollView: ScrollView
    private lateinit var termOutputView: TextView
    private lateinit var btnTermHistory: Button
    private lateinit var termCmdInput: EditText
    private lateinit var btnTermSend: Button
    private val quickCmdButtons = mutableListOf<Button>()

    private fun tr(en: String, it: String): String = if (currentLang == AppLang.IT) it else en

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = COL_BG
        window.navigationBarColor = COL_BG

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        currentLang = AppLang.fromCode(prefs.getString(KEY_APP_LANG, AppLang.EN.code))
        val savedIp = prefs.getString(KEY_LAST_IP, "") ?: ""
        val rememberPass = prefs.getBoolean(KEY_REMEMBER_PASS, false)
        val savedPass = if (rememberPass) prefs.getString(KEY_SAVED_PASS, "") ?: "" else ""
        restoredSummary = restoreCachedReleases()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COL_BG)
        }

        // Top M-Style stripe
        val mStripe = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3))
            addView(View(context).apply {
                setBackgroundColor(Color.parseColor("#00A0E9"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            })
            addView(View(context).apply {
                setBackgroundColor(Color.parseColor("#003E8C"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            })
            addView(View(context).apply {
                setBackgroundColor(Color.parseColor("#E41E26"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            })
        }
        root.addView(mStripe)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(content)

        // Header
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(8))
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4)
            }
        }
        appTitleView = TextView(this).apply {
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(COL_TEXT)
            maxLines = 1
        }
        appSubtitleView = TextView(this).apply {
            textSize = 11f
            setTextColor(COL_MUTED)
        }
        titleCol.addView(appTitleView)
        titleCol.addView(appSubtitleView)

        btnInfo = TextView(this).apply {
            text = "ⓘ"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(COL_TEXT)
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = pillBg(COL_BTN_SEC, COL_BORDER)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(5) }
            isClickable = true
            setOnClickListener { showAboutDialog() }
        }

        btnLang = TextView(this).apply {
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            setTextColor(COL_TEXT)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = pillBg(COL_BTN_SEC, COL_BORDER)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(5) }
            isClickable = true
            setOnClickListener { showLanguagePickerDialog() }
        }

        statusBadge = TextView(this).apply {
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#93C5FD"))
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = pillBg(Color.parseColor("#172554"), Color.parseColor("#2563EB"))
        }

        headerRow.addView(titleCol)
        headerRow.addView(btnInfo)
        headerRow.addView(btnLang)
        headerRow.addView(statusBadge)
        content.addView(headerRow)

        // Segmented Tabs (Android Auto | CarPlay | SSH)
        val tabContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = roundedBg(COL_CARD, COL_BORDER, 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        tabAndroidAuto = makeTabButton("Android Auto", marginEndDp = 4) { selectTab(ActiveTab.ANDROID_AUTO) }
        tabCarPlay = makeTabButton("CarPlay", marginEndDp = 4) { selectTab(ActiveTab.CARPLAY) }
        tabTerminal = makeTabButton("SSH", marginEndDp = 0) { selectTab(ActiveTab.TERMINAL) }
        tabContainer.addView(tabAndroidAuto)
        tabContainer.addView(tabCarPlay)
        tabContainer.addView(tabTerminal)
        content.addView(tabContainer)

        // Head Unit Connection Card (shared across tabs)
        val connCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(6))
            background = roundedBg(COL_CARD, COL_BORDER, 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        val ipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        hostInput = EditText(this).apply {
            setText(savedIp)
            textSize = 12.5f
            setTextColor(COL_TEXT)
            setHintTextColor(COL_HINT)
            isSingleLine = true
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = roundedBg(COL_INPUT, COL_BORDER, 8)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(6) }
        }
        btnScanIp = Button(this).apply {
            isAllCaps = false
            text = "Scan IP"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(COL_TEXT)
            minHeight = 0
            minimumHeight = dp(38)
            setPadding(dp(12), 0, dp(12), 0)
            background = roundedBg(Color.parseColor("#1D4ED8"), Color.parseColor("#3B82F6"), 8)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(38))
            setOnClickListener { runScanIpStep() }
        }
        ipRow.addView(hostInput)
        ipRow.addView(btnScanIp)

        val passRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        passInput = EditText(this).apply {
            setText(savedPass)
            textSize = 12.5f
            setTextColor(COL_TEXT)
            setHintTextColor(COL_HINT)
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = roundedBg(COL_INPUT, COL_BORDER, 8)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(6) }
        }
        btnTogglePass = ImageButton(this).apply {
            background = roundedBg(COL_BTN_SEC, COL_BORDER, 8)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(38))
            setImageDrawable(EyeDrawable(visible = false, strokeColor = COL_MUTED))
            setOnClickListener { togglePasswordVisibility() }
        }
        passRow.addView(passInput)
        passRow.addView(btnTogglePass)

        chkRememberPass = CheckBox(this).apply {
            textSize = 11.5f
            setTextColor(COL_MUTED)
            buttonTintList = ColorStateList.valueOf(Color.parseColor("#3B82F6"))
            isChecked = rememberPass
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
            setOnCheckedChangeListener { _, checked ->
                val editor = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                editor.putBoolean(KEY_REMEMBER_PASS, checked)
                if (checked) {
                    val cur = passInput.text.toString()
                    if (cur.isNotEmpty()) editor.putString(KEY_SAVED_PASS, cur)
                } else {
                    editor.remove(KEY_SAVED_PASS)
                }
                editor.apply()
            }
        }

        connCard.addView(ipRow)
        connCard.addView(passRow)
        connCard.addView(chkRememberPass)
        content.addView(connCard)

        // =====================================================================
        // SECTION A: INSTALLER (ANDROID AUTO / CARPLAY)
        // =====================================================================
        platformCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(9), dp(10), dp(9))
            background = roundedBg(COL_CARD, COL_BORDER, 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        val platHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val platTitleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        platformTitle = TextView(this).apply {
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(COL_TEXT)
        }
        platformSubtitle = TextView(this).apply {
            textSize = 11f
            setTextColor(COL_MUTED)
        }
        platTitleCol.addView(platformTitle)
        platTitleCol.addView(platformSubtitle)

        releaseBadge = TextView(this).apply {
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(9), dp(4), dp(9), dp(4))
            isClickable = true
            setOnClickListener { showChangelogDialog() }
        }
        platHeader.addView(platTitleCol)
        platHeader.addView(releaseBadge)

        chkCleanInstall = CheckBox(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
            buttonTintList = ColorStateList.valueOf(Color.parseColor("#3B82F6"))
            isChecked = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4); bottomMargin = dp(2) }
        }

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(6)
            ).apply { bottomMargin = dp(6) }
        }

        btnDownload = makeActionButton("") { runDownloadStep() }
        btnVerify = makeActionButton("") { runVerifyStep() }
        btnInstall = makeActionButton("") { confirmAndRunInstallStep() }

        val maintRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        }
        btnExportLogs = Button(this).apply {
            isAllCaps = false
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(COL_TEXT)
            minHeight = 0
            minimumHeight = dp(36)
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginEnd = dp(6) }
            setOnClickListener { runExportLogsStep() }
        }
        btnUninstall = Button(this).apply {
            isAllCaps = false
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FCA5A5"))
            minHeight = 0
            minimumHeight = dp(36)
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
            setOnClickListener { confirmAndRunUninstallStep() }
        }
        maintRow.addView(btnExportLogs)
        maintRow.addView(btnUninstall)

        platformCard.addView(platHeader)
        platformCard.addView(chkCleanInstall)
        platformCard.addView(progressBar)
        platformCard.addView(btnDownload)
        platformCard.addView(btnVerify)
        platformCard.addView(btnInstall)
        platformCard.addView(maintRow)
        content.addView(platformCard)

        // Console Log Card (visible on AA / CarPlay)
        consoleCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(COL_CONSOLE_BG, COL_BORDER, 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val consoleBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(4), dp(8), dp(4))
            setBackgroundColor(Color.parseColor("#0E141D"))
        }
        consoleTitleView = TextView(this).apply {
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(COL_MUTED)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        btnCopyLog = makeMiniButton("") {
            val cm = getSystemService(ClipboardManager::class.java)
            cm.setPrimaryClip(ClipData.newPlainText("EntryNav2SuiteLog", logView.text))
            Toast.makeText(
                this@MainActivity,
                tr("Log copied to clipboard", "Log copiato negli appunti"),
                Toast.LENGTH_SHORT
            ).show()
        }
        btnClearLog = makeMiniButton("") {
            logView.text = ""
        }
        consoleBar.addView(consoleTitleView)
        consoleBar.addView(btnCopyLog)
        consoleBar.addView(btnClearLog)

        logView = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 11f
            setTextColor(Color.parseColor("#D1FAE5"))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            text = buildWelcomeLogText(currentLang)
        }
        scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            addView(logView)
        }
        consoleCard.addView(consoleBar)
        consoleCard.addView(scrollView)
        content.addView(consoleCard)

        // =====================================================================
        // SECTION B: INTERACTIVE SSH TERMINAL
        // =====================================================================
        terminalCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = roundedBg(COL_CONSOLE_BG, blendBorder(Color.parseColor(TERM_ACCENT_HEX)), 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val termTopBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(7), dp(8), dp(7))
            setBackgroundColor(Color.parseColor("#111824"))
        }
        termStatusText = TextView(this).apply {
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(COL_MUTED)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        btnTermConnect = Button(this).apply {
            isAllCaps = false
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#1C1917"))
            minHeight = 0
            minWidth = 0
            minimumHeight = dp(28)
            minimumWidth = 0
            setPadding(dp(12), 0, dp(12), 0)
            background = roundedBg(Color.parseColor(TERM_ACCENT_HEX), Color.parseColor("#FBBF24"), 7)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(28))
            setOnClickListener {
                if (isTerminalConnected || isTerminalConnecting) {
                    disconnectTerminal(showLog = true)
                } else {
                    connectTerminal()
                }
            }
        }
        btnTermCopy = makeMiniButton("") {
            val cm = getSystemService(ClipboardManager::class.java)
            cm.setPrimaryClip(ClipData.newPlainText("EntryNav2SshOutput", termOutputView.text))
            Toast.makeText(
                this@MainActivity,
                tr("Terminal output copied", "Output terminale copiato"),
                Toast.LENGTH_SHORT
            ).show()
        }
        btnTermClear = makeMiniButton("") {
            termOutputView.text = ""
        }
        termTopBar.addView(termStatusText)
        termTopBar.addView(btnTermConnect)
        termTopBar.addView(btnTermCopy)
        termTopBar.addView(btnTermClear)
        terminalCard.addView(termTopBar)

        val quickScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.parseColor("#0D131C"))
            setPadding(dp(8), dp(5), dp(8), dp(5))
        }
        val quickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val quickCommands = listOf(
            "uname" to "uname -a",
            "df -h" to "df -h / /tmp /var/local",
            "ps AA/CP" to "ps | grep -iE 'entry|aad|carplay|aa-sup' | grep -v grep",
            "/opt/aa" to "ls -la /opt/aa /opt/hmi/data/ro/Plugins/EntryAad",
            "/opt/carplay" to "ls -la /opt/carplay /opt/hmi/data/ro/Plugins/EntryCarPlay",
            "mount /" to "mount | grep ' / '",
            "dmesg" to "dmesg | tail -n 30"
        )
        for ((label, cmd) in quickCommands) {
            val chip = Button(this).apply {
                isAllCaps = false
                text = label
                textSize = 11f
                setTextColor(Color.parseColor("#FDE68A"))
                minHeight = 0
                minWidth = 0
                minimumHeight = dp(26)
                minimumWidth = 0
                setPadding(dp(9), 0, dp(9), 0)
                background = roundedBg(Color.parseColor("#1E293B"), Color.parseColor("#475569"), 14)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(26)
                ).apply { marginEnd = dp(6) }
                setOnClickListener { sendTerminalCommand(cmd) }
            }
            quickCmdButtons.add(chip)
            quickRow.addView(chip)
        }
        quickScroll.addView(quickRow)
        terminalCard.addView(quickScroll)

        termOutputView = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 11.5f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setTextIsSelectable(true)
            text = buildWelcomeTermText(currentLang)
        }
        termScrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            addView(termOutputView)
        }
        terminalCard.addView(termScrollView)

        val termInputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setBackgroundColor(Color.parseColor("#111824"))
        }
        btnTermHistory = Button(this).apply {
            isAllCaps = false
            text = "↑"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(COL_TEXT)
            minHeight = 0
            minWidth = 0
            minimumHeight = dp(36)
            minimumWidth = dp(34)
            setPadding(0, 0, 0, 0)
            background = roundedBg(COL_BTN_SEC, COL_BORDER, 8)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(36)).apply { marginEnd = dp(5) }
            setOnClickListener { recallPreviousCommand() }
        }
        btnTermCtrlC = Button(this).apply {
            isAllCaps = false
            text = "^C"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FCA5A5"))
            minHeight = 0
            minWidth = 0
            minimumHeight = dp(36)
            minimumWidth = dp(36)
            setPadding(0, 0, 0, 0)
            background = roundedBg(Color.parseColor("#2A1215"), COL_DANGER, 8)
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(6) }
            setOnClickListener { sendTerminalCtrlC() }
        }
        termCmdInput = EditText(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12.5f
            setTextColor(COL_TEXT)
            setHintTextColor(COL_HINT)
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = roundedBg(COL_INPUT, COL_BORDER, 8)
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginEnd = dp(6) }
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                    submitInputCommand()
                    true
                } else {
                    false
                }
            }
        }
        btnTermSend = Button(this).apply {
            isAllCaps = false
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#1C1917"))
            minHeight = 0
            minWidth = 0
            minimumHeight = dp(36)
            minimumWidth = 0
            setPadding(dp(12), 0, dp(12), 0)
            background = roundedBg(Color.parseColor(TERM_ACCENT_HEX), Color.parseColor("#FBBF24"), 8)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36))
            setOnClickListener { submitInputCommand() }
        }
        termInputRow.addView(btnTermHistory)
        termInputRow.addView(btnTermCtrlC)
        termInputRow.addView(termCmdInput)
        termInputRow.addView(btnTermSend)
        terminalCard.addView(termInputRow)

        content.addView(terminalCard)

        setContentView(root)
        applyTabUi()
        checkUpdatesSilently()

        if (!prefs.getBoolean(KEY_DISCLAIMER_ACCEPTED, false)) {
            showFirstLaunchDisclaimerDialog()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        closeShellQuietly()
        unbindNetwork()
        executor.shutdownNow()
        shellWriteExecutor.shutdownNow()
    }

    // -------------------------------------------------------------------------
    // FIRST-LAUNCH DISCLAIMER & ABOUT / CREDITS DIALOG
    // -------------------------------------------------------------------------
    private fun showFirstLaunchDisclaimerDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }

        val bodyText = TextView(this).apply {
            textSize = 13f
            setTextColor(COL_TEXT)
            text = tr(
                "Unofficial & 100% Free companion app by $APP_AUTHOR.\n\n" +
                    "IMPORTANT — SSH PREREQUISITE:\n" +
                    "• Your EntryNav2 Head Unit MUST already have SSH root access unlocked and a known password.\n" +
                    "• This app does NOT unlock SSH (unlocking is an external, usually paid third-party procedure) and does NOT provide credentials.\n\n" +
                    "USE AT YOUR OWN RISK:\n" +
                    "• This app executes root commands on your Head Unit. It is provided \"AS IS\" without warranty of any kind.\n" +
                    "• Not affiliated with BMW AG, MINI, Google LLC, or Apple Inc.\n" +
                    "• Free & Source-Available (PolyForm Noncommercial 1.0.0). If you paid for this app, ask for a refund.",
                "App companion non ufficiale e 100% gratuita realizzata da $APP_AUTHOR.\n\n" +
                    "IMPORTANTE — PREREQUISITO SSH:\n" +
                    "• La tua Head Unit EntryNav2 DEVE avere gia la porta SSH root sbloccata e una password nota.\n" +
                    "• Questa app NON sblocca la porta SSH (operazione esterna di terze parti, generalmente a pagamento) e NON fornisce credenziali.\n\n" +
                    "USO A PROPRIO RISCHIO:\n" +
                    "• L'app esegue comandi root sulla centralina dell'auto ed e fornita \"COSI COM'E\" (AS-IS), senza alcuna garanzia.\n" +
                    "• Non affiliata a BMW AG, MINI, Google LLC o Apple Inc.\n" +
                    "• Gratuita e Source-Available (PolyForm Noncommercial 1.0.0). Se hai pagato per questa app, chiedi un rimborso."
            )
        }

        val chkAccept = CheckBox(this).apply {
            text = tr(
                "I understand the SSH prerequisite and accept the risks",
                "Ho capito il prerequisito SSH e accetto l'uso a mio rischio"
            )
            textSize = 12.5f
            setTextColor(Color.parseColor("#FDE68A"))
            buttonTintList = ColorStateList.valueOf(Color.parseColor("#10B981"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }

        val scroll = ScrollView(this).apply {
            addView(bodyText)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        container.addView(scroll)
        container.addView(chkAccept)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(tr("EntryNav2 Suite (Unofficial)", "EntryNav2 Suite (Non ufficiale)"))
            .setView(container)
            .setCancelable(false)
            .setNeutralButton(tr("Italiano", "English")) { d, _ ->
                val nextLang = if (currentLang == AppLang.EN) AppLang.IT else AppLang.EN
                setAppLanguage(nextLang)
                d.dismiss()
                showFirstLaunchDisclaimerDialog()
            }
            .setNegativeButton(tr("Exit", "Esci")) { _, _ -> finish() }
            .setPositiveButton(tr("Accept & Continue", "Accetta e continua")) { _, _ ->
                getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_DISCLAIMER_ACCEPTED, true)
                    .apply()
            }
            .create()

        dialog.setOnShowListener {
            val posBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            posBtn.isEnabled = false
            chkAccept.setOnCheckedChangeListener { _, checked ->
                posBtn.isEnabled = checked
            }
        }
        dialog.show()
    }

    private fun showAboutDialog() {
        val msg = tr(
            "EntryNav2 Suite (Unofficial) v$APP_VERSION\n" +
                "Author: $APP_AUTHOR\n" +
                "Repository: $APP_REPO_URL\n\n" +
                "100% FREE & NON-COMMERCIAL:\n" +
                "If you paid for this app, ask for a refund immediately.\n\n" +
                "SSH PREREQUISITE:\n" +
                "Requires an EntryNav2 Head Unit with SSH root access already unlocked and a valid password. This app does NOT unlock SSH.\n\n" +
                "CREDITS & PERMISSIONS:\n" +
                "• Android Auto module: Jiraiya43 (EntryNav2-Android-Auto)\n" +
                "• Apple CarPlay module: oguzkarcan (EntryNav2-CarPlay)\n" +
                "Published as an unofficial companion app with permission from both authors. Release archives are downloaded directly from their official GitHub repositories.\n" +
                "• SSH library: mwiede/jsch (BSD 3-Clause License)\n\n" +
                "LICENSE:\n" +
                "PolyForm Noncommercial License 1.0.0 (Source-Available, personal non-commercial use only).\n\n" +
                "TRADEMARK & LIABILITY DISCLAIMER:\n" +
                "Not affiliated with, endorsed by, or sponsored by BMW AG, MINI, Google LLC, or Apple Inc. All trademarks belong to their respective owners. Software is provided \"AS IS\" without warranty; use at your own risk.",
            "EntryNav2 Suite (Non ufficiale) v$APP_VERSION\n" +
                "Autore: $APP_AUTHOR\n" +
                "Repository: $APP_REPO_URL\n\n" +
                "100% GRATUITA E NON COMMERCIALE:\n" +
                "Se hai pagato per questa app, chiedi subito un rimborso.\n\n" +
                "PREREQUISITO SSH:\n" +
                "Richiede una Head Unit EntryNav2 con accesso SSH root gia sbloccato e password nota. Questa app NON sblocca la porta SSH.\n\n" +
                "CREDITI E AUTORIZZAZIONI:\n" +
                "• Modulo Android Auto: Jiraiya43 (EntryNav2-Android-Auto)\n" +
                "• Modulo Apple CarPlay: oguzkarcan (EntryNav2-CarPlay)\n" +
                "Pubblicata come app companion non ufficiale con il consenso di entrambi gli autori. Gli archivi vengono scaricati direttamente dalle loro repository GitHub ufficiali.\n" +
                "• Libreria SSH: mwiede/jsch (Licenza BSD 3-Clause)\n\n" +
                "LICENZA:\n" +
                "PolyForm Noncommercial License 1.0.0 (Source-Available, solo uso personale non commerciale).\n\n" +
                "MARCHI E RESPONSABILITA:\n" +
                "Non affiliata, approvata o sponsorizzata da BMW AG, MINI, Google LLC o Apple Inc. Tutti i marchi appartengono ai rispettivi proprietari. Software fornito \"COSI COM'E\" senza garanzie; uso a proprio rischio."
        )

        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(tr("About & Credits", "Info e Crediti"))
            .setMessage(msg)
            .setNegativeButton(tr("Close", "Chiudi"), null)
            .setPositiveButton("GitHub") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APP_REPO_URL)))
                } catch (_: Exception) {
                }
            }
            .show()
    }

    // -------------------------------------------------------------------------
    // LANGUAGE PICKER & WELCOME TEXTS
    // -------------------------------------------------------------------------
    private fun showLanguagePickerDialog() {
        val options = arrayOf(AppLang.EN.displayName, AppLang.IT.displayName)
        val checkedIdx = if (currentLang == AppLang.IT) 1 else 0

        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(tr("Language / Lingua", "Lingua / Language"))
            .setSingleChoiceItems(options, checkedIdx) { dialog, which ->
                val picked = if (which == 1) AppLang.IT else AppLang.EN
                setAppLanguage(picked)
                dialog.dismiss()
            }
            .setNegativeButton(tr("Cancel", "Annulla"), null)
            .show()
    }

    private fun setAppLanguage(picked: AppLang) {
        if (picked == currentLang) return
        val prevLang = currentLang
        currentLang = picked
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LANG, picked.code)
            .apply()

        if (logView.text.toString() == buildWelcomeLogText(prevLang)) {
            logView.text = buildWelcomeLogText(currentLang)
        }
        if (termOutputView.text.toString() == buildWelcomeTermText(prevLang)) {
            termOutputView.text = buildWelcomeTermText(currentLang)
        }
        applyTabUi()
    }

    private fun buildWelcomeLogText(lang: AppLang): String = buildString {
        if (lang == AppLang.IT) {
            append("EntryNav2 Suite (Non ufficiale) v$APP_VERSION pronta.\n")
            append("• Prerequisito: porta SSH root gia sbloccata sulla Head Unit.\n")
            append("• Passo 1: scarica, verifica SHA-256 e salva offline la release.\n")
            append("• Tocca il badge versione in alto a destra per il changelog.\n")
            append("• Passo 2: sempre attivo per testare ENET/Head Unit o verificare il pacchetto.\n")
            if (restoredSummary.isNotEmpty()) {
                append("• Offline gia pronti: ${restoredSummary.joinToString(" | ")}\n")
            }
        } else {
            append("EntryNav2 Suite (Unofficial) v$APP_VERSION ready.\n")
            append("• Prerequisite: Head Unit SSH root access already unlocked.\n")
            append("• Step 1: download, verify SHA-256, and cache the latest release offline.\n")
            append("• Tap the version badge on the top-right to view the changelog.\n")
            append("• Step 2: always enabled for read-only ENET/Head Unit tests or package checks.\n")
            if (restoredSummary.isNotEmpty()) {
                append("• Ready offline: ${restoredSummary.joinToString(" | ")}\n")
            }
        }
    }

    private fun buildWelcomeTermText(lang: AppLang): String {
        return if (lang == AppLang.IT) {
            "Terminale SSH EntryNav2 pronto.\n" +
                "• Richiede accesso SSH root gia sbloccato sulla Head Unit.\n" +
                "• Collega il cavo ENET, premi 'Scan IP', inserisci la password e premi 'Connetti'.\n"
        } else {
            "EntryNav2 SSH Terminal ready.\n" +
                "• Requires root SSH access already unlocked on the Head Unit.\n" +
                "• Plug in ENET, tap 'Scan IP', enter your SSH password, then tap 'Connect'.\n"
        }
    }

    // -------------------------------------------------------------------------
    // OFFLINE RELEASE PERSISTENCE, SILENT UPDATE CHECK & CHANGELOG
    // -------------------------------------------------------------------------
    private fun releasesDir(): File = File(filesDir, "releases").apply {
        if (!exists()) mkdirs()
    }

    private fun restoreCachedReleases(): List<String> {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dir = releasesDir()
        val restored = mutableListOf<String>()

        for (p in Platform.values()) {
            val fileName = prefs.getString("$KEY_PKG_FILE_PREFIX${p.name}", null)
            val tag = prefs.getString("$KEY_PKG_TAG_PREFIX${p.name}", null)
            val sha = prefs.getString("$KEY_PKG_SHA_PREFIX${p.name}", null)
            val body = prefs.getString("$KEY_PKG_BODY_PREFIX${p.name}", null)
            val date = prefs.getString("$KEY_PKG_DATE_PREFIX${p.name}", null)
            if (!fileName.isNullOrBlank()) {
                val f = File(dir, fileName)
                if (f.exists() && f.isFile && f.length() > 0L) {
                    val st = states.getValue(p)
                    st.downloadedFile = f
                    st.releaseTag = tag ?: "local"
                    st.releaseSha256 = sha?.takeIf { it.isNotBlank() }
                    st.releaseBody = body
                    st.releaseDate = date
                    restored.add("${p.label} ${st.releaseTag}")
                }
            }
        }
        return restored
    }

    private fun saveCachedRelease(
        platform: Platform,
        file: File,
        tag: String,
        sha256: String,
        body: String?,
        publishedAt: String?
    ) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val oldName = prefs.getString("$KEY_PKG_FILE_PREFIX${platform.name}", null)
        if (!oldName.isNullOrBlank() && oldName != file.name) {
            try {
                File(releasesDir(), oldName).delete()
            } catch (_: Exception) {
            }
        }
        prefs.edit()
            .putString("$KEY_PKG_FILE_PREFIX${platform.name}", file.name)
            .putString("$KEY_PKG_TAG_PREFIX${platform.name}", tag)
            .putString("$KEY_PKG_SHA_PREFIX${platform.name}", sha256)
            .putString("$KEY_PKG_BODY_PREFIX${platform.name}", body ?: "")
            .putString("$KEY_PKG_DATE_PREFIX${platform.name}", publishedAt ?: "")
            .apply()
    }

    private fun hasValidatedInternet(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java)
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun checkUpdatesSilently() {
        if (!hasValidatedInternet()) return
        Thread {
            for (p in Platform.values()) {
                try {
                    val rel = fetchLatestReleaseJson(p, silent = true)
                    val tag = rel.optString("tag_name", "").trim()
                    if (tag.isEmpty()) continue
                    val body = rel.optString("body", "")
                    val date = formatIsoDate(rel.optString("published_at", ""))
                    val st = states.getValue(p)
                    st.remoteTag = tag
                    st.remoteBody = body
                    st.remoteDate = date

                    val hasLocal = st.downloadedFile?.exists() == true
                    if (hasLocal && !st.releaseTag.isNullOrBlank() && st.releaseTag != tag) {
                        log(
                            tr(
                                "[UPDATE] New release available for ${p.label}: $tag (saved: ${st.releaseTag}). Tap the badge for changelog.",
                                "[UPDATE] Nuova release disponibile per ${p.label}: $tag (salvata: ${st.releaseTag}). Tocca il badge per il changelog."
                            )
                        )
                    }
                    runOnUiThread { applyTabUi() }
                } catch (_: Exception) {
                }
            }
        }.start()
    }

    private fun showChangelogDialog() {
        val platform = currentPlatform
        val st = states.getValue(platform)
        val hasLocal = st.downloadedFile?.exists() == true

        val isUpdateAvailable = hasLocal && !st.remoteTag.isNullOrBlank() && st.remoteTag != st.releaseTag
        val displayTag = when {
            isUpdateAvailable -> st.remoteTag
            !hasLocal && !st.remoteTag.isNullOrBlank() -> st.remoteTag
            hasLocal -> st.releaseTag
            else -> null
        }

        if (displayTag == null) {
            if (!hasValidatedInternet()) {
                Toast.makeText(
                    this,
                    tr(
                        "No release notes saved offline. Connect to the Internet to view the changelog.",
                        "Nessuna nota salvata offline. Connettiti a Internet per leggere il changelog."
                    ),
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            Toast.makeText(
                this,
                tr("Loading release notes...", "Caricamento note di rilascio..."),
                Toast.LENGTH_SHORT
            ).show()
            Thread {
                try {
                    val rel = fetchLatestReleaseJson(platform, silent = true)
                    st.remoteTag = rel.optString("tag_name", "")
                    st.remoteBody = rel.optString("body", "")
                    st.remoteDate = formatIsoDate(rel.optString("published_at", ""))
                    runOnUiThread {
                        applyTabUi()
                        showChangelogDialog()
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            tr(
                                "Failed to load changelog: ${e.message}",
                                "Impossibile recuperare il changelog: ${e.message}"
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }.start()
            return
        }

        val rawBody = when {
            isUpdateAvailable || !hasLocal -> st.remoteBody
            else -> st.releaseBody ?: st.remoteBody
        }
        val dateStr = when {
            isUpdateAvailable || !hasLocal -> st.remoteDate
            else -> st.releaseDate ?: st.remoteDate
        }

        val cleanedNotes = formatChangelogText(rawBody)
        val header = buildString {
            if (isUpdateAvailable) {
                append(
                    tr(
                        "New version available on GitHub (saved offline: ${st.releaseTag}).\n",
                        "Nuova versione disponibile su GitHub (salvata offline: ${st.releaseTag}).\n"
                    )
                )
            } else if (hasLocal) {
                append(
                    tr(
                        "Version saved offline on this phone.\n",
                        "Versione salvata offline sul telefono.\n"
                    )
                )
            } else {
                append(
                    tr(
                        "Latest release available on GitHub.\n",
                        "Ultima release disponibile su GitHub.\n"
                    )
                )
            }
            if (!dateStr.isNullOrBlank()) {
                append(tr("Release date: $dateStr\n", "Data rilascio: $dateStr\n"))
            }
            append("\n")
            append(cleanedNotes)
        }

        val builder = AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("${platform.label} • $displayTag")
            .setMessage(header)
            .setNegativeButton(tr("Close", "Chiudi"), null)

        if ((isUpdateAvailable || !hasLocal) && !isBusy) {
            val posText = if (isUpdateAvailable) {
                tr("Download $displayTag", "Scarica $displayTag")
            } else {
                tr("Download now", "Scarica ora")
            }
            builder.setPositiveButton(posText) { _, _ -> runDownloadStep() }
        }
        builder.show()
    }

    private fun formatIsoDate(iso: String?): String {
        if (iso.isNullOrBlank() || iso.length < 10) return ""
        val parts = iso.substring(0, 10).split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else iso.substring(0, 10)
    }

    private fun formatChangelogText(raw: String?): String {
        if (raw.isNullOrBlank()) {
            return tr(
                "No release notes provided by the author for this version.",
                "Nessuna nota di rilascio fornita dall'autore per questa versione."
            )
        }
        return raw.lines()
            .joinToString("\n") { line ->
                line.replace(Regex("^#{1,6}\\s*"), "• ")
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
                    .trimEnd()
            }
            .trim()
            .take(3500)
    }

    // -------------------------------------------------------------------------
    // TABS, CREDENTIALS VALIDATION & PASSWORD VISIBILITY
    // -------------------------------------------------------------------------
    private fun selectTab(tab: ActiveTab) {
        if (isBusy || currentTab == tab) return
        currentTab = tab
        if (tab == ActiveTab.ANDROID_AUTO) {
            currentPlatform = Platform.ANDROID_AUTO
            log("\n--- ${tr("Tab", "Scheda")}: ${currentPlatform.label} (${currentPlatform.repoOwner}/${currentPlatform.repoName}) ---")
        } else if (tab == ActiveTab.CARPLAY) {
            currentPlatform = Platform.CARPLAY
            log("\n--- ${tr("Tab", "Scheda")}: ${currentPlatform.label} (${currentPlatform.repoOwner}/${currentPlatform.repoName}) ---")
        }
        applyTabUi()
    }

    private fun togglePasswordVisibility() {
        isPasswordVisible = !isPasswordVisible
        val sel = passInput.selectionEnd
        passInput.inputType = if (isPasswordVisible) {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        passInput.typeface = Typeface.DEFAULT
        if (sel >= 0) passInput.setSelection(sel.coerceAtMost(passInput.text.length))
        val accent = currentAccentColor()
        btnTogglePass.setImageDrawable(
            EyeDrawable(
                visible = isPasswordVisible,
                strokeColor = if (isPasswordVisible) accent else COL_MUTED
            )
        )
    }

    private fun validateSshCredentials(host: String, pass: String, isTerminal: Boolean): Boolean {
        if (!isValidIpv4(host)) {
            val msg = tr(
                "[STOP] Invalid or empty IP address. Tap 'Scan IP' or enter the Head Unit IP.",
                "[STOP] Indirizzo IP vuoto o non valido. Premi 'Scan IP' o inserisci l'IP della Head Unit."
            )
            if (isTerminal) appendTerm("\n$msg\n") else log(msg)
            return false
        }
        if (pass.isBlank()) {
            val msg = tr(
                "[STOP] SSH root password is empty. Enter your Head Unit password (requires SSH already unlocked).",
                "[STOP] Password root SSH mancante. Inserisci la password della Head Unit (richiede SSH gia sbloccato)."
            )
            if (isTerminal) appendTerm("\n$msg\n") else log(msg)
            Toast.makeText(
                this,
                tr("Enter your Head Unit SSH password", "Inserisci la password root SSH della Head Unit"),
                Toast.LENGTH_SHORT
            ).show()
            return false
        }
        return true
    }

    private fun savePasswordIfRemembered(pass: String) {
        if (chkRememberPass.isChecked && pass.isNotEmpty()) {
            getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_PASS, pass)
                .apply()
        }
    }

    private fun formatSshError(e: Exception): String {
        val raw = e.message ?: e.javaClass.simpleName
        val lower = raw.lowercase(Locale.US)
        val sshHint = when {
            lower.contains("auth fail") || lower.contains("auth cancel") ->
                tr(
                    "\nHint: Wrong SSH password, or root SSH access is not enabled on this Head Unit.",
                    "\nSuggerimento: Password SSH errata oppure accesso root SSH non attivo su questa Head Unit."
                )
            lower.contains("refused") || lower.contains("timeout") || lower.contains("timed out") || lower.contains("unreachable") ->
                tr(
                    "\nHint: Port 22 unreachable. If SSH has never been unlocked on your EntryNav2, this app cannot connect or unlock it.",
                    "\nSuggerimento: Porta 22 non raggiungibile. Se non hai mai sbloccato SSH sulla tua EntryNav2, questa app non puo collegarsi ne sbloccarlo."
                )
            else -> ""
        }
        return "$raw$sshHint"
    }

    private fun currentAccentColor(): Int = when (currentTab) {
        ActiveTab.ANDROID_AUTO -> Color.parseColor(Platform.ANDROID_AUTO.accentHex)
        ActiveTab.CARPLAY -> Color.parseColor(Platform.CARPLAY.accentHex)
        ActiveTab.TERMINAL -> Color.parseColor(TERM_ACCENT_HEX)
    }

    // -------------------------------------------------------------------------
    // INTERACTIVE SSH TERMINAL CLIENT
    // -------------------------------------------------------------------------
    private fun connectTerminal() {
        if (isTerminalConnected || isTerminalConnecting || isBusy) return
        val host = hostInput.text.toString().trim()
        val pass = passInput.text.toString()

        if (!validateSshCredentials(host, pass, isTerminal = true)) return

        isTerminalConnecting = true
        updateTerminalControls()
        setStatus("SSH...", Color.parseColor("#451A03"), Color.parseColor(TERM_ACCENT_HEX))

        shellWriteExecutor.execute {
            try {
                val (_, netLabel) = bindNetworkForCar(allowAnyWifi = false)
                appendTerm(
                    tr(
                        "\n[SSH] Connecting to root@$host via $netLabel...\n",
                        "\n[SSH] Connessione a root@$host tramite $netLabel...\n"
                    )
                )

                val session = openSession(host, pass)
                session.serverAliveInterval = 15_000
                saveLastIp(host)
                savePasswordIfRemembered(pass)

                val channel = session.openChannel("shell") as ChannelShell
                channel.setPty(true)
                channel.setPtyType("dumb")
                channel.setPtySize(120, 40, 0, 0)

                val input = channel.inputStream
                val output = channel.outputStream
                channel.connect(10_000)

                shellSession = session
                shellChannel = channel
                shellOut = output
                isTerminalConnecting = false
                isTerminalConnected = true

                appendTerm(
                    tr(
                        "[OK] SSH session opened on root@$host.\n\n",
                        "[OK] Sessione SSH aperta su root@$host.\n\n"
                    )
                )
                setStatus(
                    tr("SSH ACTIVE", "SSH ATTIVO"),
                    Color.parseColor("#064E3B"),
                    Color.parseColor("#10B981")
                )
                runOnUiThread { updateTerminalControls() }

                val reader = Thread {
                    val buf = ByteArray(2048)
                    try {
                        while (isTerminalConnected && !Thread.currentThread().isInterrupted) {
                            val n = input.read(buf)
                            if (n == -1) break
                            if (n > 0) {
                                val raw = String(buf, 0, n, Charsets.UTF_8)
                                val cleaned = cleanTerminalText(raw)
                                if (cleaned.isNotEmpty()) {
                                    appendTerm(cleaned)
                                }
                            }
                        }
                    } catch (_: Exception) {
                    } finally {
                        if (isTerminalConnected) {
                            disconnectTerminal(showLog = true)
                        }
                    }
                }
                shellReaderThread = reader
                reader.start()
            } catch (e: Exception) {
                closeShellQuietly()
                isTerminalConnecting = false
                isTerminalConnected = false
                appendTerm(tr("[SSH ERROR] ${formatSshError(e)}\n", "[ERRORE SSH] ${formatSshError(e)}\n"))
                setStatus(tr("SSH ERROR", "SSH ERRORE"), Color.parseColor("#7F1D1D"), COL_DANGER)
                runOnUiThread { updateTerminalControls() }
            }
        }
    }

    private fun disconnectTerminal(showLog: Boolean) {
        val wasConnected = isTerminalConnected || isTerminalConnecting
        isTerminalConnected = false
        isTerminalConnecting = false
        shellWriteExecutor.execute {
            closeShellQuietly()
            if (!isBusy) unbindNetwork()
            if (showLog && wasConnected) {
                appendTerm(tr("\n[SSH] Session closed.\n", "\n[SSH] Sessione chiusa.\n"))
                setStatus(
                    tr("READY", "PRONTO"),
                    Color.parseColor("#172554"),
                    Color.parseColor("#2563EB"),
                    isReady = true
                )
            }
            runOnUiThread { updateTerminalControls() }
        }
    }

    private fun closeShellQuietly() {
        try {
            shellReaderThread?.interrupt()
        } catch (_: Exception) {
        }
        try {
            shellOut?.close()
        } catch (_: Exception) {
        }
        try {
            shellChannel?.disconnect()
        } catch (_: Exception) {
        }
        try {
            shellSession?.disconnect()
        } catch (_: Exception) {
        }
        shellReaderThread = null
        shellOut = null
        shellChannel = null
        shellSession = null
    }

    private fun submitInputCommand() {
        val cmd = termCmdInput.text.toString()
        termCmdInput.setText("")
        if (cmd.isNotBlank()) {
            if (commandHistory.lastOrNull() != cmd) {
                commandHistory.add(cmd)
                if (commandHistory.size > 40) commandHistory.removeAt(0)
            }
            historyCursor = commandHistory.size
        }
        sendTerminalCommand(cmd)
    }

    private fun sendTerminalCommand(cmd: String) {
        if (!isTerminalConnected) {
            appendTerm(
                tr(
                    "[INFO] Tap 'Connect' before sending commands.\n",
                    "[INFO] Premi 'Connetti' prima di inviare comandi.\n"
                )
            )
            return
        }
        shellWriteExecutor.execute {
            try {
                val out = shellOut ?: return@execute
                out.write("$cmd\n".toByteArray(Charsets.UTF_8))
                out.flush()
            } catch (e: Exception) {
                appendTerm(tr("\n[SEND ERROR] ${e.message}\n", "\n[ERRORE INVIO] ${e.message}\n"))
                disconnectTerminal(showLog = true)
            }
        }
    }

    private fun sendTerminalCtrlC() {
        if (!isTerminalConnected) return
        shellWriteExecutor.execute {
            try {
                val out = shellOut ?: return@execute
                out.write(byteArrayOf(3))
                out.flush()
            } catch (e: Exception) {
                appendTerm(tr("\n[^C ERROR] ${e.message}\n", "\n[ERRORE ^C] ${e.message}\n"))
            }
        }
    }

    private fun recallPreviousCommand() {
        if (commandHistory.isEmpty()) return
        historyCursor = if (historyCursor <= 0) commandHistory.size - 1 else historyCursor - 1
        val cmd = commandHistory[historyCursor]
        termCmdInput.setText(cmd)
        termCmdInput.setSelection(cmd.length)
    }

    private fun cleanTerminalText(raw: String): String {
        return ANSI_REGEX.replace(raw, "")
            .replace("\r\n", "\n")
            .replace("\r", "")
            .replace("\u0007", "")
    }

    private fun appendTerm(text: String) {
        runOnUiThread {
            if (termOutputView.length() > 50_000) {
                val current = termOutputView.text.toString()
                termOutputView.text = current.takeLast(30_000)
            }
            termOutputView.append(text)
            termScrollView.post { termScrollView.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    private fun updateTerminalControls() {
        val connected = isTerminalConnected
        val connecting = isTerminalConnecting

        termStatusText.text = when {
            connecting -> tr("● CONNECTING...", "● CONNESSIONE...")
            connected -> tr(
                "● CONNECTED (${hostInput.text.toString().trim()})",
                "● CONNESSO (${hostInput.text.toString().trim()})"
            )
            else -> tr("● DISCONNECTED", "● DISCONNESSO")
        }
        termStatusText.setTextColor(
            when {
                connecting -> Color.parseColor("#FDE68A")
                connected -> Color.parseColor("#34D399")
                else -> COL_MUTED
            }
        )

        btnTermConnect.isEnabled = !isBusy
        btnTermConnect.text = when {
            connecting -> tr("Cancel", "Annulla")
            connected -> tr("Disconnect", "Disconnetti")
            else -> tr("Connect", "Connetti")
        }
        btnTermConnect.background = if (connected || connecting) {
            roundedBg(Color.parseColor("#7F1D1D"), COL_DANGER, 7)
        } else {
            roundedBg(Color.parseColor(TERM_ACCENT_HEX), Color.parseColor("#FBBF24"), 7)
        }
        btnTermConnect.setTextColor(if (connected || connecting) Color.WHITE else Color.parseColor("#1C1917"))

        btnTermCtrlC.isEnabled = connected
        btnTermSend.isEnabled = connected
        termCmdInput.isEnabled = connected
        btnTermSend.text = tr("Send", "Invia")
        termCmdInput.hint = tr("Shell command...", "Comando shell...")
        btnTermSend.background = roundedBg(
            if (connected) Color.parseColor(TERM_ACCENT_HEX) else COL_BTN_DISABLED,
            if (connected) Color.parseColor("#FBBF24") else COL_BORDER,
            8
        )
        btnTermSend.setTextColor(if (connected) Color.parseColor("#1C1917") else Color.parseColor("#475569"))

        for (chip in quickCmdButtons) {
            chip.isEnabled = connected
            chip.alpha = if (connected) 1f else 0.45f
        }
    }

    // -------------------------------------------------------------------------
    // AUTO-DISCOVERY HEAD UNIT IP VIA ENET / LOCAL WI-FI
    // -------------------------------------------------------------------------
    private fun runScanIpStep() {
        if (isTerminalConnected || isTerminalConnecting) {
            disconnectTerminal(showLog = false)
        }
        setBusy(true, tr("SCANNING...", "SCAN IP..."))
        setProgress(null)
        executor.execute {
            try {
                val (net, netLabel) = bindNetworkForCar(allowAnyWifi = true)
                logBoth(
                    tr(
                        "\n[SCAN] Searching BMW Head Unit on: $netLabel...",
                        "\n[SCAN] Ricerca Head Unit BMW su: $netLabel..."
                    )
                )

                val localIps = collectLocalIpv4Info(net)
                if (localIps.isEmpty()) {
                    logBoth(
                        tr(
                            "[SCAN] No local IPv4 address found on active interface.",
                            "[SCAN] Nessun indirizzo IPv4 locale rilevato sull'interfaccia attiva."
                        )
                    )
                } else {
                    localIps.forEach { info ->
                        val gwLabel = info.gateway ?: tr("none", "nessuno")
                        logBoth(
                            tr(
                                "[SCAN] Local interface: ${info.ip}/${info.prefix} (gw: $gwLabel)",
                                "[SCAN] Interfaccia locale: ${info.ip}/${info.prefix} (gw: $gwLabel)"
                            )
                        )
                    }
                }

                val udpHits = discoverViaBmwUdp(localIps)
                if (udpHits.isNotEmpty()) {
                    logBoth(
                        tr(
                            "[SCAN] BMW UDP response from: ${udpHits.joinToString(", ")}",
                            "[SCAN] Risposta UDP BMW ricevuta da: ${udpHits.joinToString(", ")}"
                        )
                    )
                }

                val myIps = localIps.map { it.ip }.toSet()
                val savedIp = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_LAST_IP, null)
                val prioritySet = LinkedHashSet<String>()
                prioritySet.addAll(udpHits)
                val typedIp = hostInput.text.toString().trim()
                if (isValidIpv4(typedIp)) prioritySet.add(typedIp)
                if (savedIp != null && isValidIpv4(savedIp)) prioritySet.add(savedIp)
                localIps.mapNotNull { it.gateway }.forEach { prioritySet.add(it) }
                prioritySet.add("169.254.1.0")
                prioritySet.add("169.254.199.99")
                prioritySet.add("169.254.199.119")
                prioritySet.add("192.168.68.1")
                prioritySet.removeAll(myIps)

                logBoth(
                    tr(
                        "[SCAN] Quick SSH (port 22) probe on ${prioritySet.size} priority addresses...",
                        "[SCAN] Controllo rapido porta SSH (22) su ${prioritySet.size} indirizzi prioritari..."
                    )
                )
                var found = probeSshBatch(prioritySet.toList(), timeoutMs = 400)

                if (found.isEmpty() && localIps.isNotEmpty()) {
                    val scanList = LinkedHashSet<String>()
                    for (info in localIps) {
                        val parts = info.ip.split(".")
                        if (parts.size == 4) {
                            val base = "${parts[0]}.${parts[1]}.${parts[2]}"
                            for (host in 1..254) {
                                val candidate = "$base.$host"
                                if (candidate !in myIps && candidate !in prioritySet) {
                                    scanList.add(candidate)
                                }
                            }
                        }
                    }
                    if (scanList.isNotEmpty()) {
                        logBoth(
                            tr(
                                "[SCAN] Scanning local subnet (${scanList.size} hosts)...",
                                "[SCAN] Scansione sottorete locale (${scanList.size} host) in corso..."
                            )
                        )
                        found = probeSshBatch(scanList.toList(), timeoutMs = 300)
                    }
                }

                if (found.isEmpty()) {
                    logBoth(tr("[SCAN] No SSH Head Unit found.", "[SCAN] Nessuna Head Unit SSH trovata."))
                    logBoth(
                        tr(
                            "Check that ENET is plugged in, ignition is ON, and Ethernet/ENET Wi-Fi is active.\n" +
                                "Note: If SSH port 22 has never been unlocked on your EntryNav2, this app cannot connect or unlock it.",
                            "Verifica che il cavo ENET sia collegato, il quadro sia acceso e Ethernet/Wi-Fi ENET sia attivo.\n" +
                                "Nota: Se la porta SSH 22 non e mai stata sbloccata sulla tua EntryNav2, questa app non puo collegarsi ne sbloccarlo."
                        )
                    )
                    setStatus(tr("NOT FOUND", "NON TROVATA"), Color.parseColor("#7F1D1D"), COL_DANGER)
                } else if (found.size == 1) {
                    val (ip, banner) = found.first()
                    applyDiscoveredIp(ip, banner)
                } else {
                    logBoth(
                        tr(
                            "[SCAN] Found ${found.size} SSH devices:",
                            "[SCAN] Trovati ${found.size} dispositivi SSH:"
                        )
                    )
                    found.forEach { (ip, banner) -> logBoth("  • $ip ($banner)") }
                    runOnUiThread {
                        val labels = found.map { "${it.first}  (${it.second})" }.toTypedArray()
                        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                            .setTitle(tr("Select BMW Head Unit", "Seleziona la Head Unit BMW"))
                            .setItems(labels) { _, which ->
                                val picked = found[which]
                                applyDiscoveredIp(picked.first, picked.second)
                            }
                            .setNegativeButton(tr("Cancel", "Annulla"), null)
                            .show()
                    }
                }
            } catch (e: Exception) {
                logBoth(tr("[SCAN ERROR] ${e.message}", "[ERRORE SCAN] ${e.message}"))
            } finally {
                unbindNetwork()
                setProgress(0, hide = true)
                setBusy(false)
            }
        }
    }

    private fun applyDiscoveredIp(ip: String, banner: String) {
        saveLastIp(ip)
        runOnUiThread {
            hostInput.setText(ip)
            Toast.makeText(
                this,
                tr("Head Unit detected: $ip", "Head Unit rilevata: $ip"),
                Toast.LENGTH_SHORT
            ).show()
        }
        logBoth(
            tr(
                "[OK] BMW Head Unit found and saved: $ip ($banner)",
                "[OK] Head Unit BMW trovata e salvata: $ip ($banner)"
            )
        )
        setStatus("IP: $ip", Color.parseColor("#064E3B"), Color.parseColor("#10B981"))
    }

    private fun logBoth(msg: String) {
        if (currentTab == ActiveTab.TERMINAL) {
            appendTerm("$msg\n")
        } else {
            log(msg)
        }
    }

    private data class LocalNetInfo(val ip: String, val prefix: Int, val gateway: String?)

    private fun collectLocalIpv4Info(net: Network?): List<LocalNetInfo> {
        val result = mutableListOf<LocalNetInfo>()
        val cm = getSystemService(ConnectivityManager::class.java)
        if (net != null) {
            val lp = cm.getLinkProperties(net)
            if (lp != null) {
                val gw = lp.routes.firstOrNull {
                    it.gateway is Inet4Address && !it.gateway!!.isAnyLocalAddress
                }?.gateway?.hostAddress
                for (la in lp.linkAddresses) {
                    val addr = la.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        result.add(LocalNetInfo(host, la.prefixLength, gw))
                    }
                }
            }
        }
        if (result.isEmpty()) {
            try {
                val ifaces = Collections.list(NetworkInterface.getNetworkInterfaces())
                for (ni in ifaces) {
                    if (!ni.isUp || ni.isLoopback) continue
                    for (ia in ni.interfaceAddresses) {
                        val addr = ia.address
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val host = addr.hostAddress ?: continue
                            if (result.none { it.ip == host }) {
                                result.add(LocalNetInfo(host, ia.networkPrefixLength.toInt(), null))
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        return result
    }

    private fun discoverViaBmwUdp(localIps: List<LocalNetInfo>): Set<String> {
        val found = LinkedHashSet<String>()
        val myIps = localIps.map { it.ip }.toSet()
        val broadcasts = LinkedHashSet<String>()
        broadcasts.add("255.255.255.255")
        for (info in localIps) {
            val parts = info.ip.split(".")
            if (parts.size == 4) {
                broadcasts.add("${parts[0]}.${parts[1]}.${parts[2]}.255")
                if (parts[0] == "169" && parts[1] == "254") {
                    broadcasts.add("169.254.255.255")
                }
            }
        }

        val zgwProbe = byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x11)
        val doipProbe = byteArrayOf(0x02, 0xFD.toByte(), 0x00, 0x01, 0x00, 0x00, 0x00, 0x00)

        var sock: DatagramSocket? = null
        try {
            sock = DatagramSocket()
            sock.broadcast = true
            sock.soTimeout = 300

            for (bcast in broadcasts) {
                try {
                    val dst = InetAddress.getByName(bcast)
                    sock.send(DatagramPacket(zgwProbe, zgwProbe.size, dst, 6811))
                    sock.send(DatagramPacket(doipProbe, doipProbe.size, dst, 13400))
                } catch (_: Exception) {
                }
            }

            val deadline = System.currentTimeMillis() + 900L
            val buf = ByteArray(512)
            while (System.currentTimeMillis() < deadline) {
                try {
                    val pkt = DatagramPacket(buf, buf.size)
                    sock.receive(pkt)
                    val src = pkt.address?.hostAddress
                    if (src != null && src !in myIps) {
                        found.add(src)
                    }
                } catch (_: Exception) {
                    break
                }
            }
        } catch (_: Exception) {
        } finally {
            sock?.close()
        }
        return found
    }

    private fun probeSshBatch(ips: List<String>, timeoutMs: Int): List<Pair<String, String>> {
        if (ips.isEmpty()) return emptyList()
        val pool = Executors.newFixedThreadPool(28)
        try {
            val tasks = ips.map { ip ->
                Callable<Pair<String, String>?> {
                    val banner = probeSshHost(ip, timeoutMs)
                    if (banner != null) Pair(ip, banner) else null
                }
            }
            val futures = pool.invokeAll(tasks)
            val hits = mutableListOf<Pair<String, String>>()
            for (f in futures) {
                try {
                    val res = f.get()
                    if (res != null) hits.add(res)
                } catch (_: Exception) {
                }
            }
            return hits
        } finally {
            pool.shutdownNow()
        }
    }

    private fun probeSshHost(ip: String, timeoutMs: Int): String? {
        var socket: Socket? = null
        return try {
            socket = Socket()
            socket.connect(InetSocketAddress(ip, 22), timeoutMs)
            socket.soTimeout = 450
            val buf = ByteArray(96)
            val n = try {
                socket.getInputStream().read(buf)
            } catch (_: Exception) {
                -1
            }
            if (n > 0) {
                val line = String(buf, 0, n, Charsets.UTF_8).lineSequence().firstOrNull()?.trim() ?: ""
                if (line.startsWith("SSH-")) line else tr("SSH port 22 open", "SSH porta 22 aperta")
            } else {
                tr("SSH port 22 open", "SSH porta 22 aperta")
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    // -------------------------------------------------------------------------
    // STEP 1: DOWNLOAD LATEST GITHUB RELEASE + STRICT SHA-256 + OFFLINE SAVE
    // -------------------------------------------------------------------------
    private fun runDownloadStep() {
        if (isTerminalConnected || isTerminalConnecting) {
            disconnectTerminal(showLog = false)
        }
        val platform = currentPlatform
        val state = states.getValue(platform)

        setBusy(true, "DOWNLOAD...")
        state.checksPassed = false
        setProgress(0, hide = false)
        executor.execute {
            try {
                unbindNetwork()
                log(
                    tr(
                        "\n[${platform.label} 1/3] Checking latest release on GitHub (${platform.repoOwner}/${platform.repoName})...",
                        "\n[${platform.label} 1/3] Ricerca ultima release su GitHub (${platform.repoOwner}/${platform.repoName})..."
                    )
                )

                val rel = fetchLatestReleaseJson(platform, silent = false)
                val tag = rel.getString("tag_name")
                val body = rel.optString("body", "")
                val dateStr = formatIsoDate(rel.optString("published_at", ""))
                val isPre = rel.optBoolean("prerelease", false)
                val assets = rel.getJSONArray("assets")

                var pkgName: String? = null
                var pkgUrl: String? = null
                var pkgDigest: String? = null
                var shaUrl: String? = null

                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name = a.getString("name")
                    val url = a.getString("browser_download_url")
                    if (matchesPackageAsset(platform, name)) {
                        pkgName = name
                        pkgUrl = url
                        pkgDigest = a.optString("digest", "")
                    } else if (isChecksumAssetName(name)) {
                        shaUrl = url
                    }
                }

                if (pkgName == null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val name = a.getString("name")
                        val url = a.getString("browser_download_url")
                        if (name.endsWith(".tar.gz") || name.endsWith(".tgz") || name.endsWith(".tar")) {
                            pkgName = name
                            pkgUrl = url
                            pkgDigest = a.optString("digest", "")
                            break
                        }
                    }
                }

                if (pkgName == null || pkgUrl == null) {
                    throw RuntimeException(
                        tr(
                            "Installation archive not found in release $tag.",
                            "Archivio installazione non trovato nella release $tag."
                        )
                    )
                }
                if (pkgName.contains("'") || pkgName.contains("\"")) {
                    throw RuntimeException(tr("Invalid archive name: $pkgName", "Nome archivio non valido: $pkgName"))
                }

                val preLabel = if (isPre) " (pre-release)" else ""
                log(tr("Found release $tag$preLabel -> $pkgName", "Trovata release $tag$preLabel -> $pkgName"))

                val dir = releasesDir()
                val tmpFile = File(dir, "$pkgName.part")
                val outFile = File(dir, pkgName)
                if (tmpFile.exists()) tmpFile.delete()

                httpDownloadFile(pkgUrl, tmpFile)

                log(tr("Computing SHA-256 of downloaded archive...", "Calcolo impronta SHA-256 dell'archivio scaricato..."))
                val actualSha = sha256File(tmpFile).lowercase(Locale.US)
                val (expectedSha, shaSource) = resolveExpectedSha256(pkgName, shaUrl, pkgDigest, body)

                if (expectedSha != null) {
                    log(tr("Comparing against official SHA-256 ($shaSource)...", "Confronto con SHA-256 ufficiale ($shaSource)..."))
                    if (!expectedSha.equals(actualSha, ignoreCase = true)) {
                        tmpFile.delete()
                        throw RuntimeException(
                            tr(
                                "SHA-256 MISMATCH! File deleted for safety.\nExpected: $expectedSha\nActual:   $actualSha",
                                "IMPRONTA SHA-256 NON VALIDA! File eliminato per sicurezza.\nAtteso:   $expectedSha\nOttenuto: $actualSha"
                            )
                        )
                    }
                    log(tr("[OK] SHA-256 verified: ${actualSha.take(16)}...", "[OK] SHA-256 verificato: ${actualSha.take(16)}..."))
                } else {
                    log(
                        tr(
                            "[WARNING] No official SHA-256 published for $pkgName in $tag.",
                            "[ATTENZIONE] Nessuna impronta SHA-256 ufficiale trovata per $pkgName nella $tag."
                        )
                    )
                    val keepAnyway = confirmMissingSha256Blocking(platform, tag, pkgName, actualSha)
                    if (!keepAnyway) {
                        tmpFile.delete()
                        throw RuntimeException(
                            tr(
                                "Download cancelled because no official SHA-256 checksum was provided.",
                                "Download annullato per assenza di impronta SHA-256 ufficiale."
                            )
                        )
                    }
                    log(tr("[WARNING] User accepted unverified archive (SHA-256: ${actualSha.take(16)}...).", "[ATTENZIONE] Archivio mantenuto su conferma utente (SHA-256: ${actualSha.take(16)}...)."))
                }

                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }

                saveCachedRelease(platform, outFile, tag, actualSha, body, dateStr)
                state.downloadedFile = outFile
                state.releaseTag = tag
                state.releaseSha256 = actualSha
                state.releaseBody = body
                state.releaseDate = dateStr
                state.remoteTag = tag
                state.remoteBody = body
                state.remoteDate = dateStr

                log(
                    tr(
                        "[READY] Release $tag saved offline for ${platform.label}.",
                        "[PRONTO] Release $tag salvata offline sul telefono per ${platform.label}."
                    )
                )
                log(
                    tr(
                        "You can close the app and go to your car: connect ENET, tap 'Scan IP', enter your SSH password, then run Step 2.",
                        "Puoi chiudere l'app e scendere in auto: collega ENET, usa 'Scan IP', inserisci la password SSH e premi il passo 2."
                    )
                )
                setStatus("$tag OFFLINE", Color.parseColor("#064E3B"), Color.parseColor("#10B981"))
            } catch (e: Exception) {
                log(tr("[ERROR] ${e.message}", "[ERRORE] ${e.message}"))
                setStatus(tr("ERROR", "ERRORE"), Color.parseColor("#7F1D1D"), COL_DANGER)
            } finally {
                setProgress(0, hide = true)
                setBusy(false)
            }
        }
    }

    private fun isChecksumAssetName(name: String): Boolean {
        val lower = name.lowercase(Locale.US)
        return lower.contains("sha256") || lower.endsWith(".sha256") || lower.contains("checksum")
    }

    private fun resolveExpectedSha256(
        pkgName: String,
        shaUrl: String?,
        assetDigest: String?,
        releaseBody: String
    ): Pair<String?, String> {
        // 1. Dedicated checksum asset (.sha256 / SHA256SUMS)
        if (!shaUrl.isNullOrBlank()) {
            try {
                val shaText = httpGetText(shaUrl)
                val matchingLine = shaText.lines().firstOrNull { it.contains(pkgName) }
                val matchFromNamed = matchingLine?.let { SHA256_HEX_REGEX.find(it)?.value }
                if (matchFromNamed != null) return Pair(matchFromNamed.lowercase(Locale.US), "release checksum file")
                val firstHex = SHA256_HEX_REGEX.find(shaText)?.value
                if (firstHex != null) return Pair(firstHex.lowercase(Locale.US), "release checksum file")
            } catch (_: Exception) {
            }
        }

        // 2. Native GitHub API asset digest field ("sha256:<64-hex>")
        if (!assetDigest.isNullOrBlank() && assetDigest.startsWith("sha256:", ignoreCase = true)) {
            val hex = assetDigest.substringAfter(":").trim()
            if (SHA256_HEX_REGEX.matches(hex)) {
                return Pair(hex.lowercase(Locale.US), "GitHub API asset digest")
            }
        }

        // 3. Fallback: SHA-256 published in release notes next to the archive name
        for (line in releaseBody.lines()) {
            if (line.contains(pkgName)) {
                val hex = SHA256_HEX_REGEX.find(line)?.value
                if (hex != null) return Pair(hex.lowercase(Locale.US), "release notes")
            }
        }

        return Pair(null, "")
    }

    private fun confirmMissingSha256Blocking(
        platform: Platform,
        tag: String,
        pkgName: String,
        actualSha: String
    ): Boolean {
        if (isFinishing || isDestroyed) return false
        val latch = CountDownLatch(1)
        val accepted = AtomicBoolean(false)
        runOnUiThread {
            if (isFinishing || isDestroyed) {
                latch.countDown()
                return@runOnUiThread
            }
            AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(tr("No Official SHA-256 Found", "Nessun SHA-256 ufficiale trovato"))
                .setMessage(
                    tr(
                        "${platform.label} $tag ($pkgName) does not include an official SHA-256 checksum on GitHub.\n\n" +
                            "Computed local SHA-256:\n$actualSha\n\n" +
                            "Do you want to keep this file anyway?",
                        "${platform.label} $tag ($pkgName) non include un'impronta SHA-256 ufficiale su GitHub.\n\n" +
                            "SHA-256 calcolato sul file scaricato:\n$actualSha\n\n" +
                            "Vuoi mantenere comunque questo file?"
                    )
                )
                .setCancelable(false)
                .setNegativeButton(tr("Cancel & Delete", "Annulla ed elimina")) { _, _ ->
                    accepted.set(false)
                    latch.countDown()
                }
                .setPositiveButton(tr("Keep Anyway", "Mantieni comunque")) { _, _ ->
                    accepted.set(true)
                    latch.countDown()
                }
                .show()
        }
        try {
            latch.await()
        } catch (_: InterruptedException) {
            return false
        }
        return accepted.get()
    }

    private fun fetchLatestReleaseJson(platform: Platform, silent: Boolean): JSONObject {
        val base = "https://api.github.com/repos/${platform.repoOwner}/${platform.repoName}"
        return try {
            JSONObject(httpGetText("$base/releases/latest"))
        } catch (_: Exception) {
            if (!silent) {
                log(
                    tr(
                        "No stable release marked as 'latest': checking recent releases...",
                        "Nessuna release stabile marcata come 'latest': controllo tutte le release recenti..."
                    )
                )
            }
            val arr = JSONArray(httpGetText("$base/releases?per_page=10"))
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (!obj.optBoolean("draft", false) && obj.getJSONArray("assets").length() > 0) {
                    return obj
                }
            }
            throw RuntimeException(
                tr(
                    "No release with archive assets available on GitHub.",
                    "Nessuna release con archivio disponibile su GitHub."
                )
            )
        }
    }

    private fun matchesPackageAsset(platform: Platform, name: String): Boolean {
        val lower = name.lowercase(Locale.US)
        return when (platform) {
            Platform.ANDROID_AUTO ->
                lower.startsWith("entrynav2-android-auto-") && (lower.endsWith("-armhf.tar") || lower.endsWith("-armhf.tar.gz"))
            Platform.CARPLAY ->
                lower.startsWith("entrynav2-carplay-") && (lower.endsWith("-armhf.tar.gz") || lower.endsWith("-armhf.tar"))
        }
    }

    // -------------------------------------------------------------------------
    // STEP 2: ALWAYS ACTIVE — HEAD UNIT DIAGNOSTIC OR FULL PACKAGE VERIFY
    // -------------------------------------------------------------------------
    private fun runVerifyStep() {
        val platform = currentPlatform
        val state = states.getValue(platform)
        val pkgFile = state.downloadedFile?.takeIf { it.exists() && it.length() > 0L }
        val host = hostInput.text.toString().trim()
        val pass = passInput.text.toString()
        val doClean = chkCleanInstall.isChecked

        if (!validateSshCredentials(host, pass, isTerminal = false)) return

        setBusy(
            true,
            if (pkgFile != null) tr("TESTING...", "TEST IN CORSO...") else tr("CHECKING HU...", "CHECK HU...")
        )
        state.checksPassed = false
        setProgress(if (pkgFile != null) 0 else null, hide = false)

        executor.execute {
            var session: Session? = null
            try {
                if (pkgFile != null && !state.releaseSha256.isNullOrBlank()) {
                    log(tr("\n[CHECK] Re-verifying local archive SHA-256 before upload...", "\n[CHECK] Ri-verifica SHA-256 dell'archivio offline prima dell'invio..."))
                    val currentSha = sha256File(pkgFile)
                    if (!currentSha.equals(state.releaseSha256, ignoreCase = true)) {
                        throw RuntimeException(
                            tr(
                                "Local offline archive corrupted (SHA-256 mismatch)! Please re-download Step 1.",
                                "Archivio offline corrotto (SHA-256 non corrispondente)! Riesegui il Passo 1."
                            )
                        )
                    }
                    log(tr("[OK] Local SHA-256 intact (${currentSha.take(16)}...).", "[OK] SHA-256 locale integro (${currentSha.take(16)}...)."))
                }

                val (_, netLabel) = bindNetworkForCar(allowAnyWifi = false)
                log(
                    tr(
                        "\n[${platform.label} 2/3] Connecting SSH to root@$host via $netLabel...",
                        "\n[${platform.label} 2/3] Connessione SSH a root@$host tramite $netLabel..."
                    )
                )
                session = openSession(host, pass)
                saveLastIp(host)
                savePasswordIfRemembered(pass)
                log(tr("[OK] Connected to BMW Head Unit.", "[OK] Connesso alla Head Unit BMW."))

                if (pkgFile != null) {
                    val pkgName = pkgFile.name
                    val localLabel = state.releaseTag ?: tr("local", "locale")
                    log(
                        tr(
                            "Package verify mode ($localLabel): uploading $pkgName to /tmp...",
                            "Modalita verifica pacchetto ($localLabel): invio $pkgName in /tmp..."
                        )
                    )
                    uploadFile(session, pkgFile, "/tmp/$pkgName")
                    log(tr("[OK] Archive uploaded to /tmp.", "[OK] Archivio copiato in /tmp."))
                    setProgress(null)

                    val checkScript = when (platform) {
                        Platform.ANDROID_AUTO -> buildAndroidAutoVerifyScript(pkgName, doClean)
                        Platform.CARPLAY -> buildCarPlayVerifyScript(pkgName, doClean)
                    }

                    log(tr("Running read-only compatibility checks...", "Esecuzione controlli di compatibilita in sola lettura..."))
                    val rc = execScript(session, checkScript)
                    if (rc != 0) {
                        throw RuntimeException(
                            tr(
                                "Verification failed (code $rc). No system files were modified.",
                                "Verifica fallita (codice $rc). Nessun file di sistema modificato."
                            )
                        )
                    }

                    state.checksPassed = true
                    log(
                        tr(
                            "\n[OK] ALL CHECKS PASSED for ${platform.label}! Nothing has been written to internal flash yet.",
                            "\n[OK] TUTTI I TEST SUPERATI per ${platform.label}! Nessuna scrittura effettuata sulla memoria interna."
                        )
                    )
                    log(
                        tr(
                            "You can now tap Step 3 to install and reboot iDrive.",
                            "Ora puoi premere il pulsante 3 per installare e riavviare iDrive."
                        )
                    )
                    setStatus(tr("CHECKS PASSED", "TEST SUPERATO"), Color.parseColor("#064E3B"), Color.parseColor("#10B981"))
                } else {
                    log(
                        tr(
                            "No local release downloaded: running read-only ENET diagnostic & installed binary check...",
                            "Nessuna release scaricata localmente: avvio diagnostica ENET e test sui binari presenti sulla radio (sola lettura)..."
                        )
                    )
                    val quickScript = buildHeadUnitQuickCheckScript(platform)
                    val rc = execScript(session, quickScript)
                    if (rc != 0) {
                        throw RuntimeException(
                            tr(
                                "Head Unit compatibility check reported a blocker (@block or code $rc).",
                                "Check compatibilita sulla Head Unit ha rilevato un blocco (@block o codice $rc)."
                            )
                        )
                    }
                    log(
                        tr(
                            "\n[OK] ENET/SSH connection and read-only Head Unit check completed.",
                            "\n[OK] Connessione ENET/SSH e check Head Unit completati in sola lettura."
                        )
                    )
                    log(
                        tr(
                            "To test a new release and unlock installation (Step 3), run Step 1 first.",
                            "Per testare una nuova release e sbloccare l'installazione (passo 3), esegui prima il passo 1."
                        )
                    )
                    setStatus("HU OK", Color.parseColor("#064E3B"), Color.parseColor("#10B981"))
                }
            } catch (e: Exception) {
                log("[STOP] ${formatSshError(e)}")
                setStatus(tr("TEST FAILED", "TEST FALLITO"), Color.parseColor("#7F1D1D"), COL_DANGER)
            } finally {
                session?.disconnect()
                if (!isTerminalConnected) unbindNetwork()
                setProgress(0, hide = true)
                setBusy(false)
            }
        }
    }

    private fun buildHeadUnitQuickCheckScript(platform: Platform): String {
        val baseLines = mutableListOf(
            "set +e",
            "echo '=== 1. BMW Head Unit Info ==='",
            "if [ -f /etc/version ]; then echo \"Firmware /etc/version: \$(cat /etc/version)\"; fi",
            "echo \"Kernel: \$(uname -a)\"",
            "echo \"Uptime: \$(uptime)\"",
            "echo '=== 2. Disk Space & HMI Environment ==='",
            "df -h / /tmp /var/local 2>&1",
            "if [ -S /run/system/0/wayland-0 ]; then echo 'Wayland socket: OK (/run/system/0/wayland-0)'; else echo 'Wayland socket: not found at /run/system/0/wayland-0'; fi",
            "if [ -d /opt/hmi/data/ro/Plugins ]; then echo 'HMI Plugins dir: OK'; else echo 'WARNING: /opt/hmi/data/ro/Plugins not found'; fi"
        )

        if (platform == Platform.ANDROID_AUTO) {
            baseLines.addAll(
                listOf(
                    "echo '=== 3. Android Auto (EntryAad) Status ==='",
                    "if [ -x /opt/aa/aa-supervisor ]; then",
                    "  echo 'Existing installation detected in /opt/aa.'",
                    "  ls -la /opt/aa /opt/hmi/data/ro/Plugins/EntryAad 2>&1",
                    "  echo 'Running processes:'",
                    "  ps 2>&1 | grep -iE 'entry|aad|aa-sup' | grep -v grep || echo '(none running)'",
                    "  echo 'Running --compat on installed binary:'",
                    "  rm -f /tmp/hu_compat.log",
                    "  /opt/aa/aa-supervisor --compat > /tmp/hu_compat.log 2>&1",
                    "  RC=\$?",
                    "  if [ \$RC -ne 0 ] || grep -q '@block' /tmp/hu_compat.log; then",
                    "    XDG_RUNTIME_DIR=/run/system/0 /opt/aa/aa-supervisor --compat > /tmp/hu_compat.log 2>&1",
                    "    RC=\$?",
                    "  fi",
                    "  cat /tmp/hu_compat.log",
                    "  BLOCKED=0",
                    "  grep -q '@block' /tmp/hu_compat.log && BLOCKED=1",
                    "  rm -f /tmp/hu_compat.log",
                    "  if [ \$RC -ne 0 ] || [ \$BLOCKED -eq 1 ]; then exit 1; fi",
                    "else",
                    "  echo 'Android Auto is NOT installed yet on this Head Unit.'",
                    "  echo 'SSH OK: download the release in Step 1 for full --compat check.'",
                    "fi"
                )
            )
        } else {
            baseLines.addAll(
                listOf(
                    "echo '=== 3. Apple CarPlay (EntryCarPlay) Status ==='",
                    "if [ -x /opt/carplay/carplayd ]; then",
                    "  echo 'Existing installation detected in /opt/carplay.'",
                    "  ls -la /opt/carplay /opt/hmi/data/ro/Plugins/EntryCarPlay 2>&1",
                    "  echo 'Running processes:'",
                    "  ps 2>&1 | grep -iE 'carplay|iap2' | grep -v grep || echo '(none running)'",
                    "  echo 'Running --compat on installed binary:'",
                    "  rm -f /tmp/hu_compat.log",
                    "  LD_LIBRARY_PATH=/usr/local/lib:/opt/hmi/lib:/usr/lib:/lib XDG_RUNTIME_DIR=/run/system/0 WAYLAND_DISPLAY=wayland-0 /opt/carplay/carplayd --compat > /tmp/hu_compat.log 2>&1",
                    "  RC=\$?",
                    "  cat /tmp/hu_compat.log",
                    "  BLOCKED=0",
                    "  grep -q '@block' /tmp/hu_compat.log && BLOCKED=1",
                    "  rm -f /tmp/hu_compat.log",
                    "  if [ \$RC -ne 0 ] || [ \$BLOCKED -eq 1 ]; then exit 1; fi",
                    "else",
                    "  echo 'Apple CarPlay is NOT installed yet on this Head Unit.'",
                    "  echo 'SSH OK: download the release in Step 1 for --compat + --dry-run.'",
                    "fi"
                )
            )
        }
        return baseLines.joinToString("\n")
    }

    private fun buildAndroidAutoVerifyScript(pkgName: String, doClean: Boolean): String {
        val cleanLine = if (doClean) {
            "rm -rf /var/local/data/AA /tmp/aa_pkg /tmp/aa_ld.log /tmp/aa_compat.log"
        } else {
            "rm -rf /tmp/aa_pkg /tmp/aa_ld.log /tmp/aa_compat.log"
        }
        return listOf(
            "set -e",
            cleanLine,
            "mkdir -p /tmp/aa_pkg",
            "if echo '$pkgName' | grep -qE '\\.(tar\\.gz|tgz)\$'; then",
            "  tar -xzf '/tmp/$pkgName' -C /tmp/aa_pkg 2>/dev/null || (gzip -dc '/tmp/$pkgName' | tar -xf - -C /tmp/aa_pkg)",
            "else",
            "  tar -xf '/tmp/$pkgName' -C /tmp/aa_pkg",
            "fi",
            "D=''",
            "for d in /tmp/aa_pkg /tmp/aa_pkg/*; do [ -f \"\$d/MD5SUMS\" ] && D=\"\$d\" && break; done",
            "[ -n \"\$D\" ] || { echo 'ERROR: MD5SUMS not found.'; exit 1; }",
            "cd \"\$D\"",
            "echo '=== 1. Archive MD5 Check in RAM ==='",
            "md5sum -c MD5SUMS",
            "echo '=== 2. System Shared Libraries Check ==='",
            "L=/usr/local/lib:/opt/hmi/lib:/usr/lib:/lib",
            "for f in opt/aa/entry-aad opt/aa/aa-supervisor opt/hmi/data/ro/Plugins/EntryAad/libEntryAad.so; do",
            "  LD_TRACE_LOADED_OBJECTS=1 LD_WARN=yes LD_BIND_NOW=yes LD_LIBRARY_PATH=\$L /lib/ld-linux-armhf.so.3 \"./\$f\" 2>&1 | grep -E 'not found|undefined' >> /tmp/aa_ld.log || true",
            "done",
            "if [ -s /tmp/aa_ld.log ]; then cat /tmp/aa_ld.log; echo 'ERROR: missing libraries!'; exit 1; fi",
            "echo 'Libraries: OK (no missing symbols)'",
            "echo '=== 3. Compatibility Check (--compat) ==='",
            "set +e",
            "./opt/aa/aa-supervisor --compat > /tmp/aa_compat.log 2>&1",
            "RC=\$?",
            "if [ \$RC -ne 0 ] || grep -q '@block' /tmp/aa_compat.log; then",
            "  XDG_RUNTIME_DIR=/run/system/0 ./opt/aa/aa-supervisor --compat > /tmp/aa_compat.log 2>&1",
            "  RC=\$?",
            "fi",
            "cat /tmp/aa_compat.log",
            "if [ \$RC -ne 0 ] || grep -q '@block' /tmp/aa_compat.log; then",
            "  echo 'COMPATIBILITY BLOCKER DETECTED!'",
            "  exit 1",
            "fi"
        ).joinToString("\n")
    }

    private fun buildCarPlayVerifyScript(pkgName: String, doClean: Boolean): String {
        val cleanLine = if (doClean) {
            "rm -rf /tmp/carplay-stage /tmp/cp_compat.log /tmp/entry-carplay-service /tmp/entry-carplay-service.log /var/local/data/CarPlay/killswitch"
        } else {
            "rm -rf /tmp/carplay-stage /tmp/cp_compat.log"
        }
        return listOf(
            "set -e",
            cleanLine,
            "mkdir -p /tmp/carplay-stage",
            "if echo '$pkgName' | grep -qE '\\.(tar\\.gz|tgz)\$'; then",
            "  tar -xzf '/tmp/$pkgName' -C /tmp/carplay-stage 2>/dev/null || (gzip -dc '/tmp/$pkgName' | tar -xf - -C /tmp/carplay-stage)",
            "else",
            "  tar -xf '/tmp/$pkgName' -C /tmp/carplay-stage",
            "fi",
            "D=''",
            "for d in /tmp/carplay-stage /tmp/carplay-stage/*; do",
            "  if [ -f \"\$d/deploy/install.sh\" ] && [ -d \"\$d/install-root\" ]; then D=\"\$d\"; break; fi",
            "done",
            "[ -n \"\$D\" ] || { echo 'ERROR: deploy/install.sh or install-root not found.'; exit 1; }",
            "echo \"Stage directory: \$D\"",
            "echo '=== 1. CarPlay Compatibility Check (--compat) ==='",
            "set +e",
            "LD_LIBRARY_PATH=/usr/local/lib:/opt/hmi/lib:/usr/lib:/lib XDG_RUNTIME_DIR=/run/system/0 WAYLAND_DISPLAY=wayland-0 \"\$D/install-root/opt/carplay/carplayd\" --compat > /tmp/cp_compat.log 2>&1",
            "RC=\$?",
            "cat /tmp/cp_compat.log",
            "if [ \$RC -ne 0 ] || grep -q '@block' /tmp/cp_compat.log; then",
            "  echo 'CARPLAY COMPATIBILITY BLOCKER DETECTED!'",
            "  exit 1",
            "fi",
            "echo '=== 2. Safe Dry-Run Preview (--mode safe --dry-run) ==='",
            "set -e",
            "sh \"\$D/deploy/install.sh\" --stage \"\$D/install-root\" --mode safe --dry-run"
        ).joinToString("\n")
    }

    // -------------------------------------------------------------------------
    // STEP 3: INSTALL TO INTERNAL FLASH & REBOOT IDRIVE
    // -------------------------------------------------------------------------
    private fun confirmAndRunInstallStep() {
        val platform = currentPlatform
        val host = hostInput.text.toString().trim()
        val pass = passInput.text.toString()
        if (!validateSshCredentials(host, pass, isTerminal = false)) return

        val tag = states.getValue(platform).releaseTag ?: tr("latest release", "ultima release")
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(tr("Install ${platform.label} ($tag)", "Installa ${platform.label} ($tag)"))
            .setMessage(
                tr(
                    "All read-only checks passed.\n\n" +
                        "Make sure the engine or ignition is ON and do NOT unplug the ENET cable until iDrive begins rebooting.\n\n" +
                        "Proceed with installation?",
                    "Tutti i controlli in sola lettura sono stati superati.\n\n" +
                        "Assicurati che il motore o il quadro sia acceso e NON scollegare il cavo ENET finche lo schermo iDrive non avvia il riavvio.\n\n" +
                        "Procedere con l'installazione?"
                )
            )
            .setNegativeButton(tr("Cancel", "Annulla"), null)
            .setPositiveButton(tr("Install", "Installa")) { _, _ -> runInstallStep(platform) }
            .show()
    }

    private fun runInstallStep(platform: Platform) {
        if (isTerminalConnected || isTerminalConnecting) {
            disconnectTerminal(showLog = false)
        }
        val state = states.getValue(platform)
        val pkgFile = state.downloadedFile ?: return
        val host = hostInput.text.toString().trim()
        val pass = passInput.text.toString()

        setBusy(true, tr("INSTALLING...", "INSTALLAZIONE..."))
        setProgress(null)
        executor.execute {
            var session: Session? = null
            try {
                bindNetworkForCar(allowAnyWifi = false)
                log(
                    tr(
                        "\n[${platform.label} 3/3] Installing to Head Unit internal flash...",
                        "\n[${platform.label} 3/3] Installazione su memoria interna in corso..."
                    )
                )
                session = openSession(host, pass)
                saveLastIp(host)
                savePasswordIfRemembered(pass)

                val pkgName = pkgFile.name
                val installScript = when (platform) {
                    Platform.ANDROID_AUTO -> buildAndroidAutoInstallScript(pkgName)
                    Platform.CARPLAY -> buildCarPlayInstallScript(pkgName)
                }

                val rc = execScript(session, installScript)
                if (rc != 0) {
                    throw RuntimeException(
                        tr(
                            "Installation error (code $rc).",
                            "Errore durante l'installazione (codice $rc)."
                        )
                    )
                }

                log(tr("Sending reboot command to iDrive...", "Invio comando di riavvio a iDrive..."))
                try {
                    val rebootCmd = if (platform == Platform.CARPLAY) {
                        "systemctl reboot 2>/dev/null || reboot"
                    } else {
                        "reboot"
                    }
                    execScript(session, rebootCmd)
                } catch (_: Exception) {
                }

                state.checksPassed = false
                val menuHint = if (platform == Platform.ANDROID_AUTO) {
                    "Media -> Android Auto"
                } else {
                    tr(
                        "Media -> Apple CarPlay (full reboot takes ~3 min)",
                        "Media -> Apple CarPlay (il riavvio completo richiede ~3 min)"
                    )
                }
                log(
                    tr(
                        "\n=== DONE! BMW iDrive is rebooting now. ===",
                        "\n=== FATTO! Lo schermo BMW si sta riavviando. ==="
                    )
                )
                log(
                    tr(
                        "You can unplug the ENET cable and find ${platform.label} under $menuHint.",
                        "Puoi scollegare il cavo ENET e trovare ${platform.label} in $menuHint."
                    )
                )
                setStatus(tr("INSTALLED", "INSTALLATO"), Color.parseColor("#064E3B"), Color.parseColor("#10B981"))
            } catch (e: Exception) {
                log(tr("[ERROR] ${formatSshError(e)}", "[ERRORE] ${formatSshError(e)}"))
                setStatus(tr("ERROR", "ERRORE"), Color.parseColor("#7F1D1D"), COL_DANGER)
            } finally {
                session?.disconnect()
                unbindNetwork()
                setProgress(0, hide = true)
                setBusy(false)
            }
        }
    }

    private fun buildAndroidAutoInstallScript(pkgName: String): String = listOf(
        "D=''",
        "for d in /tmp/aa_pkg /tmp/aa_pkg/*; do [ -f \"\$d/MD5SUMS\" ] && D=\"\$d\" && break; done",
        "[ -n \"\$D\" ] || { echo 'ERROR: package directory not found in /tmp.'; exit 1; }",
        "cd \"\$D\"",
        "mount -o remount,rw /",
        "(",
        "  set -e",
        "  mkdir -p /opt/hmi/data/ro/Plugins/EntryAad /opt/aa",
        "  rm -f /opt/hmi/data/ro/Plugins/EntryAad/* /opt/aa/*",
        "  cp opt/hmi/data/ro/Plugins/EntryAad/* /opt/hmi/data/ro/Plugins/EntryAad/",
        "  cp opt/aa/* /opt/aa/",
        "  chmod 755 /opt/aa/entry-aad /opt/aa/aa-supervisor",
        "  touch /opt/aa/.installed-by-entryaad /opt/hmi/data/ro/Plugins/EntryAad/.installed-by-entryaad",
        "  sync",
        ")",
        "RC=\$?",
        "mount -o remount,ro /",
        "if [ \$RC -ne 0 ]; then echo 'COPY ERROR! Rootfs remounted read-only.'; exit 1; fi",
        "cd /",
        "md5sum -c \"\$D/MD5SUMS\" || exit 1",
        "rm -rf /tmp/aa_pkg '/tmp/$pkgName' /tmp/aa_ld.log /tmp/aa_compat.log",
        "echo '=== ALL ANDROID AUTO FILES VERIFIED OK! ==='"
    ).joinToString("\n")

    private fun buildCarPlayInstallScript(pkgName: String): String = listOf(
        "set -e",
        "D=''",
        "for d in /tmp/carplay-stage /tmp/carplay-stage/*; do",
        "  if [ -f \"\$d/deploy/install.sh\" ] && [ -d \"\$d/install-root\" ]; then D=\"\$d\"; break; fi",
        "done",
        "[ -n \"\$D\" ] || { echo 'ERROR: CarPlay stage not found in /tmp.'; exit 1; }",
        "sh \"\$D/deploy/install.sh\" --stage \"\$D/install-root\" --mode safe",
        "rm -rf /tmp/carplay-stage '/tmp/$pkgName' /tmp/cp_compat.log",
        "echo '=== CARPLAY INSTALLATION COMPLETED OK! ==='"
    ).joinToString("\n")

    // -------------------------------------------------------------------------
    // MAINTENANCE 1: SANITIZED DIAGNOSTIC LOG EXPORT + SHARE
    // -------------------------------------------------------------------------
    private fun runExportLogsStep() {
        val platform = currentPlatform
        val host = hostInput.text.toString().trim()
        val pass = passInput.text.toString()

        if (!validateSshCredentials(host, pass, isTerminal = false)) return

        setBusy(true, tr("EXPORTING...", "ESPORTA LOG..."))
        setProgress(null)
        executor.execute {
            var session: Session? = null
            try {
                val (_, netLabel) = bindNetworkForCar(allowAnyWifi = false)
                log(
                    tr(
                        "\n[LOG ${platform.label}] Connecting SSH to root@$host via $netLabel...",
                        "\n[LOG ${platform.label}] Connessione SSH a root@$host tramite $netLabel..."
                    )
                )
                session = openSession(host, pass)
                saveLastIp(host)
                savePasswordIfRemembered(pass)
                log(tr("[LOG] Collecting read-only diagnostics...", "[LOG] Raccolta diagnostica in sola lettura..."))

                val diagScript = when (platform) {
                    Platform.ANDROID_AUTO -> buildAndroidAutoLogScript()
                    Platform.CARPLAY -> buildCarPlayLogScript()
                }

                val (_, rawReport) = execScriptToBuffer(session, diagScript)
                val (cleanReport, redactedCount) = sanitizeLogReport(rawReport)

                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val prefix = if (platform == Platform.ANDROID_AUTO) "EntryNav2_AA" else "EntryNav2_CarPlay"
                val fileName = "${prefix}_Logs_$stamp.txt"
                val (savedPath, savedUri) = saveTextToDownloads(fileName, cleanReport)
                val sizeKb = cleanReport.toByteArray(Charsets.UTF_8).size / 1024.0

                log(
                    tr(
                        "[OK] Log saved: $savedPath (${"%.1f".format(Locale.US, sizeKb)} KB • $redactedCount sensitive items redacted)",
                        "[OK] Log salvato: $savedPath (${"%.1f".format(Locale.US, sizeKb)} KB • $redactedCount dati sensibili oscurati)"
                    )
                )
                runOnUiThread {
                    AlertDialog.Builder(this@MainActivity, android.R.style.Theme_Material_Dialog_Alert)
                        .setTitle(tr("Diagnostic Log Saved", "Log diagnostico salvato"))
                        .setMessage(
                            tr(
                                "File: $savedPath\n" +
                                    "Size: ${"%.1f".format(Locale.US, sizeKb)} KB\n" +
                                    "Privacy: $redactedCount sensitive items (MAC, VIN, UDID, IPs, keys) automatically redacted.\n\n" +
                                    "Do you want to share it now?",
                                "File: $savedPath\n" +
                                    "Dimensione: ${"%.1f".format(Locale.US, sizeKb)} KB\n" +
                                    "Privacy: $redactedCount elementi sensibili (MAC, VIN, UDID, IP, chiavi) oscurati automaticamente.\n\n" +
                                    "Vuoi condividerlo subito?"
                            )
                        )
                        .setNegativeButton(tr("Close", "Chiudi"), null)
                        .setPositiveButton(tr("Share", "Condividi")) { _, _ ->
                            shareLogFile(savedUri, fileName, cleanReport)
                        }
                        .show()
                }
            } catch (e: Exception) {
                log(tr("[LOG ERROR] ${formatSshError(e)}", "[ERRORE LOG] ${formatSshError(e)}"))
            } finally {
                session?.disconnect()
                if (!isTerminalConnected) unbindNetwork()
                setProgress(0, hide = true)
                setBusy(false)
            }
        }
    }

    private fun sanitizeLogReport(raw: String): Pair<String, Int> {
        var count = 0
        var text = raw

        text = MAC_REGEX.replace(text) {
            count++
            "[REDACTED_MAC]"
        }
        text = VIN_LABEL_REGEX.replace(text) { m ->
            count++
            "${m.groupValues[1]}[REDACTED_VIN]"
        }
        text = VIN_BMW_REGEX.replace(text) {
            count++
            "[REDACTED_VIN]"
        }
        text = UDID_HYPHEN_REGEX.replace(text) {
            count++
            "[REDACTED_UDID]"
        }
        text = UDID_LABEL_REGEX.replace(text) { m ->
            count++
            "${m.groupValues[1]}[REDACTED_UDID]"
        }
        text = SECRET_KV_REGEX.replace(text) { m ->
            count++
            "${m.groupValues[1]}${m.groupValues[2]}[REDACTED]"
        }
        text = IPV4_REGEX.replace(text) { m ->
            val ip = m.groupValues[1]
            if (ip.startsWith("169.254.") || ip.startsWith("127.") || ip.startsWith("0.") || ip.startsWith("255.")) {
                ip
            } else {
                count++
                "[REDACTED_IP]"
            }
        }
        return Pair(text, count)
    }

    private fun shareLogFile(uri: Uri?, fileName: String, content: String) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                if (uri != null) {
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else {
                    putExtra(Intent.EXTRA_TEXT, content.take(80_000))
                }
            }
            startActivity(Intent.createChooser(intent, tr("Share diagnostic log", "Condividi log diagnostico")))
        } catch (e: Exception) {
            Toast.makeText(
                this,
                tr("Unable to open share menu: ${e.message}", "Impossibile aprire la condivisione: ${e.message}"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun buildAndroidAutoLogScript(): String = listOf(
        "set +e",
        "echo '=================================================='",
        "echo 'EntryNav2 Android Auto - Diagnostic Report'",
        "echo \"Head Unit Date: \$(date)\"",
        "echo \"Kernel: \$(uname -a)\"",
        "echo \"Uptime: \$(uptime)\"",
        "echo '=================================================='",
        "echo ''",
        "echo '--- DISK SPACE ---'",
        "df -h / /tmp /var/local 2>&1",
        "echo ''",
        "echo '--- INSTALL FOLDERS ---'",
        "ls -la /opt/aa /opt/hmi/data/ro/Plugins/EntryAad /var/local/data/AA 2>&1",
        "echo ''",
        "echo '--- ANDROID AUTO PROCESSES ---'",
        "ps 2>&1 | grep -iE 'entry|aad|aa-sup' | grep -v grep",
        "echo ''",
        "echo '--- COMPAT CHECK ---'",
        "if [ -x /opt/aa/aa-supervisor ]; then",
        "  XDG_RUNTIME_DIR=/run/system/0 /opt/aa/aa-supervisor --compat 2>&1",
        "else",
        "  echo '/opt/aa/aa-supervisor not present.'",
        "fi",
        "echo ''",
        "echo '--- LOG FILES ---'",
        "for f in /var/local/data/AA/*.log /var/local/data/AA/*log* /tmp/*entry* /tmp/*aa*.log; do",
        "  if [ -f \"\$f\" ]; then",
        "    echo \"===== FILE: \$f (last 400 lines) =====\"",
        "    tail -n 400 \"\$f\" 2>&1",
        "  fi",
        "done",
        "echo ''",
        "echo '--- DMESG (last 150 lines) ---'",
        "dmesg 2>&1 | tail -n 150",
        "echo ''",
        "echo '--- JOURNALCTL (last 200 lines) ---'",
        "if command -v journalctl >/dev/null 2>&1; then journalctl -n 200 --no-pager 2>&1; else echo 'Not available.'; fi"
    ).joinToString("\n")

    private fun buildCarPlayLogScript(): String = listOf(
        "set +e",
        "echo '=================================================='",
        "echo 'EntryNav2 Apple CarPlay - Diagnostic Report'",
        "echo \"Head Unit Date: \$(date)\"",
        "echo \"Kernel: \$(uname -a)\"",
        "echo \"Uptime: \$(uptime)\"",
        "echo '=================================================='",
        "echo ''",
        "echo '--- DISK SPACE ---'",
        "df -h / /tmp /var/local 2>&1",
        "echo ''",
        "echo '--- INSTALL FOLDERS ---'",
        "ls -la /opt/carplay /opt/hmi/data/ro/Plugins/EntryCarPlay /var/local/data/CarPlay 2>&1",
        "echo ''",
        "echo '--- CARPLAY PROCESSES ---'",
        "ps 2>&1 | grep -iE 'carplay|iap2' | grep -v grep",
        "echo ''",
        "echo '--- CONFIGURATION ---'",
        "if [ -f /var/local/data/CarPlay/carplay.conf ]; then cat /var/local/data/CarPlay/carplay.conf 2>&1; else echo 'No carplay.conf'; fi",
        "echo ''",
        "echo '--- COMPAT CHECK ---'",
        "if [ -x /opt/carplay/carplayd ]; then",
        "  LD_LIBRARY_PATH=/usr/local/lib:/opt/hmi/lib:/usr/lib:/lib XDG_RUNTIME_DIR=/run/system/0 WAYLAND_DISPLAY=wayland-0 /opt/carplay/carplayd --compat 2>&1",
        "else",
        "  echo '/opt/carplay/carplayd not present.'",
        "fi",
        "echo ''",
        "echo '--- CARPLAY LOG FILES ---'",
        "for f in /var/local/data/CarPlay/app.log /var/local/data/CarPlay/*.log /tmp/entry-carplay-service.log; do",
        "  if [ -f \"\$f\" ]; then",
        "    echo \"===== FILE: \$f (last 400 lines) =====\"",
        "    tail -n 400 \"\$f\" 2>&1",
        "  fi",
        "done",
        "echo ''",
        "echo '--- DMESG (last 150 lines) ---'",
        "dmesg 2>&1 | tail -n 150",
        "echo ''",
        "echo '--- JOURNALCTL (last 200 lines) ---'",
        "if command -v journalctl >/dev/null 2>&1; then journalctl -n 200 --no-pager 2>&1; else echo 'Not available.'; fi"
    ).joinToString("\n")

    // -------------------------------------------------------------------------
    // MAINTENANCE 2: CLEAN INDEPENDENT UNINSTALL & REBOOT
    // -------------------------------------------------------------------------
    private fun confirmAndRunUninstallStep() {
        val platform = currentPlatform
        val host = hostInput.text.toString().trim()
        val pass = passInput.text.toString()
        if (!validateSshCredentials(host, pass, isTerminal = false)) return

        val msg = if (platform == Platform.ANDROID_AUTO) {
            tr(
                "Only folders added by Android Auto will be removed:\n" +
                    "• /opt/aa\n" +
                    "• /opt/hmi/data/ro/Plugins/EntryAad\n" +
                    "• /var/local/data/AA\n\n" +
                    "No original BMW files will be touched. iDrive will reboot when finished.",
                "Verranno rimosse esclusivamente le cartelle aggiunte da Android Auto:\n" +
                    "• /opt/aa\n" +
                    "• /opt/hmi/data/ro/Plugins/EntryAad\n" +
                    "• /var/local/data/AA\n\n" +
                    "Nessun file originale BMW verra toccato. Al termine lo schermo iDrive si riavviera."
            )
        } else {
            tr(
                "The official byte-for-byte Apple CarPlay rollback will run via:\n" +
                    "• /var/local/data/CarPlay/.install-backup/uninstall.sh\n\n" +
                    "All original files will be restored and iDrive will reboot.",
                "Verra eseguito il rollback ufficiale byte-per-byte di Apple CarPlay tramite:\n" +
                    "• /var/local/data/CarPlay/.install-backup/uninstall.sh\n\n" +
                    "Tutti i file originali verranno ripristinati e lo schermo iDrive si riavviera."
            )
        }

        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(tr("Uninstall ${platform.label}?", "Disinstallare ${platform.label}?"))
            .setMessage(msg)
            .setNegativeButton(tr("Cancel", "Annulla"), null)
            .setPositiveButton(tr("Uninstall", "Disinstalla")) { _, _ -> runUninstallStep(platform) }
            .show()
    }

    private fun runUninstallStep(platform: Platform) {
        if (isTerminalConnected || isTerminalConnecting) {
            disconnectTerminal(showLog = false)
        }
        val host = hostInput.text.toString().trim()
        val pass = passInput.text.toString()

        setBusy(true, tr("UNINSTALLING...", "DISINSTALLO..."))
        states.getValue(platform).checksPassed = false
        setProgress(null)
        executor.execute {
            var session: Session? = null
            try {
                val (_, netLabel) = bindNetworkForCar(allowAnyWifi = false)
                log(
                    tr(
                        "\n[UNINSTALL ${platform.label}] Connecting SSH to root@$host via $netLabel...",
                        "\n[DISINSTALLAZIONE ${platform.label}] Connessione SSH a root@$host tramite $netLabel..."
                    )
                )
                session = openSession(host, pass)
                saveLastIp(host)
                savePasswordIfRemembered(pass)

                val script = when (platform) {
                    Platform.ANDROID_AUTO -> buildAndroidAutoUninstallScript()
                    Platform.CARPLAY -> buildCarPlayUninstallScript()
                }

                val (rc, output) = execScriptToBuffer(session, script)
                output.lines()
                    .filter { it != "UNINSTALL_NEEDS_REBOOT" && it != "UNINSTALL_ALREADY_CLEAN" && it.isNotBlank() }
                    .forEach { log(it) }

                if (rc != 0) {
                    throw RuntimeException(
                        tr(
                            "Uninstall aborted (code $rc).",
                            "Disinstallazione interrotta (codice $rc)."
                        )
                    )
                }

                if (output.contains("UNINSTALL_NEEDS_REBOOT")) {
                    log(tr("Sending reboot command to iDrive...", "Invio comando di riavvio a iDrive..."))
                    try {
                        val rebootCmd = if (platform == Platform.CARPLAY) {
                            "systemctl reboot 2>/dev/null || reboot"
                        } else {
                            "reboot"
                        }
                        execScript(session, rebootCmd)
                    } catch (_: Exception) {
                    }
                    log(
                        tr(
                            "\n=== ${platform.label.uppercase(Locale.US)} UNINSTALLED! ===",
                            "\n=== DISINSTALLAZIONE ${platform.label.uppercase(Locale.US)} COMPLETATA! ==="
                        )
                    )
                    log(tr("BMW iDrive is rebooting now.", "Lo schermo BMW si sta riavviando."))
                    setStatus(tr("REMOVED", "RIMOSSO"), Color.parseColor("#064E3B"), Color.parseColor("#10B981"))
                } else {
                    log(
                        tr(
                            "\n=== System already clean (no reboot required). ===",
                            "\n=== Sistema gia pulito (nessun riavvio necessario). ==="
                        )
                    )
                }
            } catch (e: Exception) {
                log(tr("[UNINSTALL ERROR] ${formatSshError(e)}", "[ERRORE DISINSTALLAZIONE] ${formatSshError(e)}"))
            } finally {
                session?.disconnect()
                unbindNetwork()
                setProgress(0, hide = true)
                setBusy(false)
            }
        }
    }

    private fun buildAndroidAutoUninstallScript(): String = listOf(
        "set +e",
        "FOUND=0",
        "if [ -d /opt/aa ] || [ -d /opt/hmi/data/ro/Plugins/EntryAad ]; then",
        "  FOUND=1",
        "  echo 'Stopping Android Auto processes...'",
        "  killall aa-supervisor entry-aad 2>/dev/null || true",
        "  sleep 1",
        "  mount -o remount,rw /",
        "  if [ \$? -ne 0 ]; then echo 'ERROR: unable to remount / rw.'; exit 1; fi",
        "  rm -rf /opt/aa /opt/hmi/data/ro/Plugins/EntryAad",
        "  RC=\$?",
        "  sync",
        "  mount -o remount,ro /",
        "  if [ \$RC -ne 0 ]; then echo 'REMOVE ERROR! Rootfs remounted read-only.'; exit 1; fi",
        "  echo 'Removed /opt/aa and EntryAad; rootfs remounted read-only.'",
        "else",
        "  echo 'No Android Auto installation found.'",
        "fi",
        "rm -rf /var/local/data/AA /tmp/aa_pkg /tmp/aa_ld.log /tmp/aa_compat.log /tmp/entrynav2-android-auto-*",
        "if [ -d /opt/aa ] || [ -d /opt/hmi/data/ro/Plugins/EntryAad ]; then exit 1; fi",
        "if [ \$FOUND -eq 1 ]; then echo 'UNINSTALL_NEEDS_REBOOT'; else echo 'UNINSTALL_ALREADY_CLEAN'; fi"
    ).joinToString("\n")

    private fun buildCarPlayUninstallScript(): String = listOf(
        "set +e",
        "U='/var/local/data/CarPlay/.install-backup/uninstall.sh'",
        "if [ -f \"\$U\" ]; then",
        "  echo 'Stopping CarPlay service...'",
        "  mkdir -p /var/local/data/CarPlay /tmp/entry-carplay-service",
        "  touch /var/local/data/CarPlay/killswitch /tmp/entry-carplay-service/STOP",
        "  sleep 1",
        "  echo 'Running rollback dry-run (--dry-run)...'",
        "  sh \"\$U\" --dry-run",
        "  if [ \$? -ne 0 ]; then echo 'ERROR during CarPlay uninstall dry-run.'; exit 1; fi",
        "  echo 'Executing official CarPlay rollback...'",
        "  sh \"\$U\"",
        "  if [ \$? -ne 0 ]; then echo 'ERROR during CarPlay rollback.'; exit 1; fi",
        "  rm -rf /tmp/carplay-stage /tmp/cp_compat.log /tmp/entrynav2-carplay-*",
        "  echo 'UNINSTALL_NEEDS_REBOOT'",
        "else",
        "  if [ -d /opt/carplay ] || [ -d /opt/hmi/data/ro/Plugins/EntryCarPlay ]; then",
        "    echo 'ERROR: backup script /var/local/data/CarPlay/.install-backup/uninstall.sh not found.'",
        "    exit 1",
        "  fi",
        "  rm -rf /tmp/carplay-stage /tmp/cp_compat.log /tmp/entrynav2-carplay-*",
        "  echo 'No CarPlay installation found.'",
        "  echo 'UNINSTALL_ALREADY_CLEAN'",
        "fi"
    ).joinToString("\n")

    // -------------------------------------------------------------------------
    // SSH, NETWORK, FILE & DOWNLOAD HELPERS
    // -------------------------------------------------------------------------
    private fun openSession(host: String, pass: String): Session {
        val jsch = JSch()
        val session = jsch.getSession("root", host, 22)
        session.setPassword(pass)
        val cfg = Properties()
        cfg["StrictHostKeyChecking"] = "no"
        cfg["server_host_key"] = "ssh-rsa,rsa-sha2-512,rsa-sha2-256,ecdsa-sha2-nistp256,ssh-ed25519"
        cfg["PubkeyAcceptedAlgorithms"] = "ssh-rsa,rsa-sha2-512,rsa-sha2-256,ecdsa-sha2-nistp256,ssh-ed25519"
        cfg["PreferredAuthentications"] = "password,keyboard-interactive"
        session.setConfig(cfg)
        session.connect(10_000)
        return session
    }

    private fun uploadFile(session: Session, localFile: File, remotePath: String) {
        val channel = session.openChannel("exec") as ChannelExec
        channel.setCommand("cat > '$remotePath' 2>&1")
        val stdin = channel.outputStream
        val stdout = channel.inputStream
        channel.connect(10_000)

        val total = localFile.length().coerceAtLeast(1L)
        FileInputStream(localFile).use { fis ->
            val buf = ByteArray(16_384)
            var sent = 0L
            var lastPct = -1
            var n: Int
            while (fis.read(buf).also { n = it } != -1) {
                stdin.write(buf, 0, n)
                sent += n
                val pct = ((sent * 100) / total).toInt()
                if (pct != lastPct) {
                    setProgress(pct)
                    if (pct >= lastPct + 25 || pct == 100) {
                        log("  Upload: $pct%")
                    }
                    lastPct = pct
                }
            }
        }
        stdin.flush()
        stdin.close()

        val errOut = stdout.bufferedReader(Charsets.UTF_8).readText()
        while (!channel.isClosed) Thread.sleep(50)
        val code = channel.exitStatus
        channel.disconnect()
        if (errOut.isNotBlank()) log(errOut.trim())
        if (code != 0) throw RuntimeException(tr("Upload failed (exit $code)", "Trasferimento fallito (exit $code)"))
    }

    private fun execScript(session: Session, script: String): Int {
        val channel = session.openChannel("exec") as ChannelExec
        channel.setCommand("sh -s 2>&1")
        val stdin = channel.outputStream
        val stdout = channel.inputStream
        channel.connect(10_000)

        stdin.write(script.toByteArray(Charsets.UTF_8))
        stdin.flush()
        stdin.close()

        stdout.bufferedReader(Charsets.UTF_8).forEachLine { line -> log(line) }
        while (!channel.isClosed) Thread.sleep(50)
        val code = channel.exitStatus
        channel.disconnect()
        return code
    }

    private fun execScriptToBuffer(session: Session, script: String): Pair<Int, String> {
        val channel = session.openChannel("exec") as ChannelExec
        channel.setCommand("sh -s 2>&1")
        val stdin = channel.outputStream
        val stdout = channel.inputStream
        channel.connect(10_000)

        stdin.write(script.toByteArray(Charsets.UTF_8))
        stdin.flush()
        stdin.close()

        val output = stdout.bufferedReader(Charsets.UTF_8).readText()
        while (!channel.isClosed) Thread.sleep(50)
        val code = channel.exitStatus
        channel.disconnect()
        return Pair(code, output)
    }

    private fun saveTextToDownloads(fileName: String, content: String): Pair<String, Uri?> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw RuntimeException(tr("Unable to create file in Downloads.", "Impossibile creare il file in Download."))
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            } ?: throw RuntimeException(tr("Unable to write file in Downloads.", "Impossibile scrivere il file in Download."))
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            Pair("Download/$fileName", uri)
        } else {
            val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
            val outFile = File(dir, fileName)
            outFile.writeText(content, Charsets.UTF_8)
            Pair(outFile.absolutePath, null)
        }
    }

    @Suppress("DEPRECATION")
    private fun bindNetworkForCar(allowAnyWifi: Boolean): Pair<Network?, String> {
        val cm = getSystemService(ConnectivityManager::class.java)
        val networks = cm.allNetworks

        val ethernet = networks.firstOrNull { net ->
            cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        }
        if (ethernet != null) {
            cm.bindProcessToNetwork(ethernet)
            return Pair(ethernet, "Ethernet USB-C")
        }

        val localWifi = networks.firstOrNull { net ->
            val caps = cm.getNetworkCapabilities(net)
            caps != null &&
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        if (localWifi != null) {
            cm.bindProcessToNetwork(localWifi)
            return Pair(localWifi, tr("Local ENET Wi-Fi", "Wi-Fi locale ENET"))
        }

        if (allowAnyWifi) {
            val anyWifi = networks.firstOrNull { net ->
                cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
            if (anyWifi != null) {
                cm.bindProcessToNetwork(anyWifi)
                return Pair(anyWifi, tr("Active Wi-Fi", "Wi-Fi attivo"))
            }
        }

        cm.bindProcessToNetwork(null)
        return Pair(cm.activeNetwork, tr("default network", "rete predefinita"))
    }

    private fun unbindNetwork() {
        val cm = getSystemService(ConnectivityManager::class.java)
        cm.bindProcessToNetwork(null)
    }

    private fun httpGetText(url: String): String {
        val conn = URI(url).toURL().openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("User-Agent", "EntryNav2-Suite-Unofficial/$APP_VERSION")
        try {
            if (conn.responseCode !in 200..299) {
                throw RuntimeException("HTTP ${conn.responseCode} ($url)")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun httpDownloadFile(url: String, dest: File) {
        val conn = URI(url).toURL().openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        conn.setRequestProperty("User-Agent", "EntryNav2-Suite-Unofficial/$APP_VERSION")
        try {
            if (conn.responseCode !in 200..299) {
                throw RuntimeException(tr("Download failed (HTTP ${conn.responseCode})", "Download fallito (HTTP ${conn.responseCode})"))
            }
            val total = conn.contentLengthLong
            var readTotal = 0L
            var lastLogged = -1
            conn.inputStream.use { input ->
                FileOutputStream(dest).use { output ->
                    val buf = ByteArray(16_384)
                    var n: Int
                    while (input.read(buf).also { n = it } != -1) {
                        output.write(buf, 0, n)
                        readTotal += n
                        if (total > 0) {
                            val pct = ((readTotal * 100) / total).toInt()
                            setProgress(pct)
                            if (pct >= lastLogged + 25 || (pct == 100 && lastLogged != 100)) {
                                lastLogged = pct
                                log("  Download: $pct%")
                            }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256File(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(16_384)
            var n: Int
            while (fis.read(buf).also { n = it } != -1) {
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun saveLastIp(ip: String) {
        if (isValidIpv4(ip)) {
            getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_IP, ip)
                .apply()
        }
    }

    private fun isValidIpv4(ip: String): Boolean {
        val parts = ip.split(".")
        if (parts.size != 4) return false
        return parts.all { p ->
            val n = p.toIntOrNull()
            n != null && n in 0..255
        }
    }

    // -------------------------------------------------------------------------
    // UI STYLING & DYNAMIC TRANSLATION REFRESH
    // -------------------------------------------------------------------------
    private fun buildAppTitleSpan(): SpannableString {
        val base = "EntryNav2 Suite"
        val tag = tr(" (Unofficial)", " (Non ufficiale)")
        val full = "$base$tag"
        return SpannableString(full).apply {
            setSpan(RelativeSizeSpan(0.62f), base.length, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(COL_MUTED), base.length, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun applyTabUi() {
        appTitleView.text = buildAppTitleSpan()
        appSubtitleView.text = tr("BMW / MINI Installer & SSH Client", "BMW / MINI Installer & Client SSH")
        btnLang.text = "${currentLang.shortLabel} ▾"
        if (statusIsIdleReady && !isBusy) {
            statusBadge.text = tr("READY", "PRONTO")
            statusBadge.setTextColor(Color.parseColor("#93C5FD"))
            statusBadge.background = pillBg(Color.parseColor("#172554"), Color.parseColor("#2563EB"))
        }

        hostInput.hint = tr("Tap 'Scan IP' to detect Head Unit", "Premi 'Scan IP' per rilevare la Head Unit")
        passInput.hint = tr("SSH root password (requires unlocked SSH)", "Password root SSH (richiede SSH sbloccato)")
        btnTogglePass.contentDescription = tr("Show or hide password", "Mostra o nascondi password")
        chkRememberPass.text = tr("Remember password on this device", "Ricorda password su questo telefono")
        chkCleanInstall.text = tr("Clean residual files before install", "Pulizia preventiva prima dell'installazione")

        consoleTitleView.text = tr("CONSOLE LOG", "CONSOLE LOG")
        btnCopyLog.text = tr("Copy", "Copia")
        btnClearLog.text = tr("Clear", "Pulisci")
        btnTermCopy.text = tr("Copy", "Copia")
        btnTermClear.text = tr("Clear", "Pulisci")

        val aaActive = currentTab == ActiveTab.ANDROID_AUTO
        val cpActive = currentTab == ActiveTab.CARPLAY
        val termActive = currentTab == ActiveTab.TERMINAL

        styleTab(tabAndroidAuto, aaActive, Color.parseColor(Platform.ANDROID_AUTO.accentHex), Color.parseColor("#34D399"), Color.parseColor("#042F2E"))
        styleTab(tabCarPlay, cpActive, Color.parseColor(Platform.CARPLAY.accentHex), Color.parseColor("#60A5FA"), Color.WHITE)
        styleTab(tabTerminal, termActive, Color.parseColor(TERM_ACCENT_HEX), Color.parseColor("#FBBF24"), Color.parseColor("#1C1917"))

        platformCard.visibility = if (termActive) View.GONE else View.VISIBLE
        consoleCard.visibility = if (termActive) View.GONE else View.VISIBLE
        terminalCard.visibility = if (termActive) View.VISIBLE else View.GONE

        val p = currentPlatform
        val state = states.getValue(p)
        val hasLocalPkg = state.downloadedFile?.exists() == true
        val hasUpdate = hasLocalPkg && !state.remoteTag.isNullOrBlank() && state.remoteTag != state.releaseTag
        val accent = Color.parseColor(p.accentHex)

        platformTitle.text = p.label
        platformSubtitle.text = p.subtitle(currentLang)
        platformCard.background = roundedBg(COL_CARD, blendBorder(accent), 12)
        chkCleanInstall.buttonTintList = ColorStateList.valueOf(accent)
        progressBar.progressTintList = ColorStateList.valueOf(accent)
        progressBar.indeterminateTintList = ColorStateList.valueOf(accent)

        when {
            hasUpdate -> {
                releaseBadge.text = tr("UPDATE ${state.remoteTag} ⓘ", "AGGIORNA ${state.remoteTag} ⓘ")
                releaseBadge.setTextColor(Color.parseColor("#FDE68A"))
                releaseBadge.background = pillBg(Color.parseColor("#451A03"), Color.parseColor(TERM_ACCENT_HEX))
            }
            hasLocalPkg && state.releaseTag != null -> {
                releaseBadge.text = "${state.releaseTag} OFFLINE ⓘ"
                releaseBadge.setTextColor(Color.WHITE)
                releaseBadge.background = pillBg(blendDark(accent), accent)
            }
            !state.remoteTag.isNullOrBlank() -> {
                releaseBadge.text = tr("${state.remoteTag} AVAIL. ⓘ", "${state.remoteTag} DISP. ⓘ")
                releaseBadge.setTextColor(COL_TEXT)
                releaseBadge.background = pillBg(COL_BTN_SEC, accent)
            }
            else -> {
                releaseBadge.text = tr("NOT SAVED ⓘ", "DA SCARICARE ⓘ")
                releaseBadge.setTextColor(COL_MUTED)
                releaseBadge.background = pillBg(COL_BTN_SEC, COL_BORDER)
            }
        }

        btnDownload.text = when {
            hasUpdate -> tr(
                "1. Download update ${state.remoteTag} (local: ${state.releaseTag})",
                "1. Scarica aggiornamento ${state.remoteTag} (locale: ${state.releaseTag})"
            )
            hasLocalPkg && state.releaseTag != null -> tr(
                "1. Refresh ${p.label} release (saved: ${state.releaseTag})",
                "1. Aggiorna release ${p.label} (salvata: ${state.releaseTag})"
            )
            !state.remoteTag.isNullOrBlank() -> tr(
                "1. Download ${p.label} ${state.remoteTag}",
                "1. Scarica ${p.label} ${state.remoteTag}"
            )
            else -> tr(
                "1. Download latest ${p.label} release",
                "1. Scarica ultima release ${p.label}"
            )
        }

        btnVerify.text = if (hasLocalPkg) {
            val tagTxt = state.releaseTag ?: tr("local", "locale")
            if (p == Platform.ANDROID_AUTO) {
                tr("2. Connect ENET & Verify ($tagTxt)", "2. Connetti ENET e Verifica ($tagTxt)")
            } else {
                tr("2. Connect ENET: Compat + Dry-Run ($tagTxt)", "2. Connetti ENET: Compat + Dry-Run ($tagTxt)")
            }
        } else {
            tr(
                "2. Connect ENET & Test Head Unit (Read-Only)",
                "2. Connetti ENET e Testa Head Unit (Sola Lettura)"
            )
        }

        btnInstall.text = tr(
            "3. INSTALL ${p.label.uppercase(Locale.US)} & REBOOT",
            "3. INSTALLA ${p.label.uppercase(Locale.US)} E RIAVVIA"
        )
        btnExportLogs.text = tr("${p.label} Logs", "Log ${p.label}")
        btnUninstall.text = tr("Uninstall ${p.label}", "Disinstalla ${p.label}")

        val activeAccent = currentAccentColor()
        btnTogglePass.setImageDrawable(
            EyeDrawable(
                visible = isPasswordVisible,
                strokeColor = if (isPasswordVisible) activeAccent else COL_MUTED
            )
        )

        updateButtons()
        updateTerminalControls()
    }

    private fun styleTab(btn: Button, active: Boolean, fill: Int, stroke: Int, activeText: Int) {
        btn.background = roundedBg(
            if (active) fill else Color.TRANSPARENT,
            if (active) stroke else Color.TRANSPARENT,
            9
        )
        btn.setTextColor(if (active) activeText else COL_MUTED)
    }

    private fun setBusy(busy: Boolean, badgeText: String? = null) {
        isBusy = busy
        if (badgeText != null) statusIsIdleReady = false
        runOnUiThread {
            if (badgeText != null) {
                statusBadge.text = badgeText
                statusBadge.setTextColor(Color.parseColor("#FDE68A"))
                statusBadge.background = pillBg(Color.parseColor("#451A03"), Color.parseColor(TERM_ACCENT_HEX))
            }
            applyTabUi()
        }
    }

    private fun setStatus(text: String, fill: Int, stroke: Int, isReady: Boolean = false) {
        statusIsIdleReady = isReady
        runOnUiThread {
            statusBadge.text = text
            statusBadge.setTextColor(if (isReady) Color.parseColor("#93C5FD") else Color.WHITE)
            statusBadge.background = pillBg(fill, stroke)
        }
    }

    private fun setProgress(pct: Int?, hide: Boolean = false) {
        runOnUiThread {
            if (hide) {
                progressBar.visibility = View.GONE
                progressBar.isIndeterminate = false
                progressBar.progress = 0
            } else {
                progressBar.visibility = View.VISIBLE
                if (pct == null) {
                    progressBar.isIndeterminate = true
                } else {
                    progressBar.isIndeterminate = false
                    progressBar.progress = pct.coerceIn(0, 100)
                }
            }
        }
    }

    private fun updateButtons() {
        val state = states.getValue(currentPlatform)
        val hasLocalPkg = state.downloadedFile?.exists() == true
        val accent = Color.parseColor(currentPlatform.accentHex)

        btnInfo.isEnabled = !isBusy
        btnLang.isEnabled = !isBusy
        tabAndroidAuto.isEnabled = !isBusy
        tabCarPlay.isEnabled = !isBusy
        tabTerminal.isEnabled = !isBusy
        btnScanIp.isEnabled = !isBusy
        hostInput.isEnabled = !isBusy
        passInput.isEnabled = !isBusy
        chkRememberPass.isEnabled = !isBusy
        chkCleanInstall.isEnabled = !isBusy

        val canDownload = !isBusy
        val canVerify = !isBusy
        val canInstall = !isBusy && hasLocalPkg && state.checksPassed

        styleActionButton(btnDownload, canDownload, COL_BTN_SEC, accent, COL_TEXT)
        styleActionButton(btnVerify, canVerify, COL_BTN_SEC, accent, COL_TEXT)
        styleActionButton(
            btnInstall,
            canInstall,
            if (canInstall) blendDark(accent) else COL_BTN_DISABLED,
            if (canInstall) accent else COL_BORDER,
            if (canInstall) Color.WHITE else COL_MUTED
        )

        btnExportLogs.isEnabled = !isBusy
        btnExportLogs.background = roundedBg(if (!isBusy) COL_BTN_SEC else COL_BTN_DISABLED, COL_BORDER, 9)
        btnExportLogs.setTextColor(if (!isBusy) COL_TEXT else COL_MUTED)

        btnUninstall.isEnabled = !isBusy
        btnUninstall.background = roundedBg(
            if (!isBusy) Color.parseColor("#2A1215") else COL_BTN_DISABLED,
            if (!isBusy) COL_DANGER else COL_BORDER,
            9
        )
        btnUninstall.setTextColor(if (!isBusy) Color.parseColor("#FCA5A5") else COL_MUTED)
    }

    private fun styleActionButton(btn: Button, enabled: Boolean, bg: Int, stroke: Int, textColor: Int) {
        btn.isEnabled = enabled
        btn.background = roundedBg(if (enabled) bg else COL_BTN_DISABLED, if (enabled) stroke else COL_BORDER, 9)
        btn.setTextColor(if (enabled) textColor else Color.parseColor("#475569"))
    }

    private fun makeTabButton(label: String, marginEndDp: Int, onClick: () -> Unit): Button = Button(this).apply {
        isAllCaps = false
        text = label
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        minHeight = 0
        minWidth = 0
        minimumHeight = dp(35)
        minimumWidth = 0
        setPadding(dp(4), 0, dp(4), 0)
        layoutParams = LinearLayout.LayoutParams(0, dp(35), 1f).apply {
            if (marginEndDp > 0) marginEnd = dp(marginEndDp)
        }
        setOnClickListener { onClick() }
    }

    private fun makeActionButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
        isAllCaps = false
        text = label
        textSize = 13f
        setTypeface(null, Typeface.BOLD)
        minHeight = 0
        minimumHeight = dp(40)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(40)
        ).apply { bottomMargin = dp(6) }
        setOnClickListener { onClick() }
    }

    private fun makeMiniButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
        isAllCaps = false
        text = label
        textSize = 11f
        setTextColor(COL_TEXT)
        minHeight = 0
        minWidth = 0
        minimumHeight = dp(26)
        minimumWidth = 0
        setPadding(dp(9), 0, dp(9), 0)
        background = roundedBg(COL_BTN_SEC, COL_BORDER, 6)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            dp(26)
        ).apply { marginStart = dp(5) }
        setOnClickListener { onClick() }
    }

    private fun roundedBg(fill: Int, stroke: Int, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fill)
            if (stroke != Color.TRANSPARENT) {
                setStroke(dp(1), stroke)
            }
        }

    private fun pillBg(fill: Int, stroke: Int): GradientDrawable = roundedBg(fill, stroke, 20)

    private fun blendDark(color: Int): Int {
        val r = (Color.red(color) * 0.25f).toInt()
        val g = (Color.green(color) * 0.25f).toInt()
        val b = (Color.blue(color) * 0.25f).toInt()
        return Color.rgb(r, g, b)
    }

    private fun blendBorder(color: Int): Int {
        val r = (Color.red(color) * 0.45f + 20).toInt().coerceAtMost(255)
        val g = (Color.green(color) * 0.45f + 25).toInt().coerceAtMost(255)
        val b = (Color.blue(color) * 0.45f + 35).toInt().coerceAtMost(255)
        return Color.rgb(r, g, b)
    }

    private fun log(msg: String) {
        runOnUiThread {
            logView.append("$msg\n")
            scrollView.post { scrollView.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private class EyeDrawable(
        private val visible: Boolean,
        private val strokeColor: Int
    ) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.FILL
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val cx = b.exactCenterX()
            val cy = b.exactCenterY()
            val size = minOf(b.width(), b.height()).toFloat()
            paint.strokeWidth = (size * 0.085f).coerceAtLeast(2f)

            val rx = size * 0.42f
            val ry = size * 0.28f
            val path = Path().apply {
                moveTo(cx - rx, cy)
                quadTo(cx, cy - ry * 1.45f, cx + rx, cy)
                quadTo(cx, cy + ry * 1.45f, cx - rx, cy)
                close()
            }
            canvas.drawPath(path, paint)
            canvas.drawCircle(cx, cy, size * 0.13f, if (visible) fillPaint else paint)

            if (!visible) {
                canvas.drawLine(
                    cx - size * 0.34f, cy + size * 0.30f,
                    cx + size * 0.34f, cy - size * 0.30f,
                    paint
                )
            }
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
            fillPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
            fillPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
