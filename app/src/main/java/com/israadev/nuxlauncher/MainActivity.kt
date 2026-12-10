package com.israadev.nuxlauncher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.announcement.AnnouncementManager
import com.israadev.nuxlauncher.core.announcement.NuxAnnouncement
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.mods.NuxAddonImportManager
import com.israadev.nuxlauncher.core.mods.PendingAddonImport
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.dialogs.NuxAnnouncementDialog
import com.israadev.nuxlauncher.ui.screens.AuthScreen
import com.israadev.nuxlauncher.ui.screens.DashboardScreen
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxResponsiveTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        hideSystemBars()
        checkAndRequestStoragePermissions()

        handleIncomingAddonIntent(intent)

        // Initialize core engines
        AccountManager.init(this)

        // Local Guest profile for this fork.
        // Guest gets the fork's local premium feature set without contacting or modifying
        // the NUX license/activation server.
        val activeUser = AccountManager.getActiveUser()
        if (activeUser == null) {
            AccountManager.saveAuthUser(
                this,
                com.israadev.nuxlauncher.core.auth.AuthUser(
                    uid = "guest-${java.util.UUID.randomUUID()}",
                    email = "guest@local",
                    username = "Guest",
                    photoURL = "",
                    platform = "android",
                    isActivated = true,
                    tier = "premium"
                )
            )
        } else if (activeUser.email.equals("guest@local", ignoreCase = true)) {
            // Upgrade old locally-created Guest sessions from the previous "cracked"
            // marker so the new premium feature gates recognize Guest too.
            if (!activeUser.isActivated || !activeUser.tier.equals("premium", ignoreCase = true)) {
                AccountManager.saveAuthUser(
                    this,
                    activeUser.copy(
                        isActivated = true,
                        tier = "premium"
                    )
                )
            }
        }

        InstanceManager.init(this)
        SettingsManager.init(this)
        com.israadev.nuxlauncher.core.controls.ControlLayoutManager.init(this)
        com.israadev.nuxlauncher.core.renderer.NuxRendererPluginManager.scanPlugins(this)
        com.israadev.nuxlauncher.core.crash.CrashManager.checkAndNotify(this)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1002)
        }

        setContent {
            var showCreatorNotice by remember { mutableStateOf(true) }
            var announcement by remember { mutableStateOf<NuxAnnouncement?>(null) }
            val launcherUser by AccountManager.launcherUser.collectAsState()

            // Fetch only after a launcher user exists. Empty configuration and network
            // failures return null, so cloud services never block local launcher use.
            LaunchedEffect(launcherUser?.uid) {
                announcement = if (launcherUser == null) {
                    null
                } else {
                    AnnouncementManager.fetchAnnouncement()
                        ?.takeIf { AnnouncementManager.shouldDisplay(this@MainActivity, it) }
                }
            }

            // Keep the original launcher login flow. Once authenticated, open the full launcher UI.
            NuxResponsiveTheme {
                MaterialTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = NuxColors.Background
                    ) {
                        if (launcherUser == null) {
                            AuthScreen(onAuthSuccess = { })
                        } else {
                            DashboardScreen()
                        }
                    }

                    if (showCreatorNotice) {
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { showCreatorNotice = false },
                            shape = RoundedCornerShape(20.dp),
                            containerColor = NuxColors.SurfaceElevated,
                            titleContentColor = NuxColors.TextPrimary,
                            textContentColor = NuxColors.GrayNeutral,
                            title = {
                                androidx.compose.material3.Text(
                                    "Alfaa X NuxLauncher",
                                    color = NuxColors.MintGreen,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Black
                                )
                            },
                            text = {
                                androidx.compose.material3.Text(
                                    "Launcher ini menambahkan sedikit fitur baru untuk pengembangan NuxLauncher yang dimodif ulang oleh Alfaa ( TikTok : @alfathgpp )\n\n" +
                                        "Credit Launcher diberikan kepada NuxLauncher\n" +
                                        "Site : nuxlauncher.site\n" +
                                        "TikTok : @nux.launcher",
                                    color = NuxColors.GrayNeutral
                                )
                            },
                            confirmButton = {
                                androidx.compose.material3.TextButton(
                                    onClick = { showCreatorNotice = false }
                                ) {
                                    androidx.compose.material3.Text(
                                        "MENGERTI",
                                        color = NuxColors.MintGreen,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Black
                                    )
                                }
                            }
                        )
                    } else {
                        announcement?.let { activeAnnouncement ->
                            NuxAnnouncementDialog(
                                announcement = activeAnnouncement,
                                onDismiss = { announcement = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        // Re-init instances in case storage permission was just granted
        InstanceManager.init(this)
        com.israadev.nuxlauncher.core.crash.CrashManager.checkAndNotify(this)
        com.israadev.nuxlauncher.core.social.NuxSocialManager.setInGame(false)
        com.israadev.nuxlauncher.core.social.NuxSocialManager.onAppForeground()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    override fun onStop() {
        super.onStop()
        com.israadev.nuxlauncher.core.social.NuxVoiceManager.keepAliveInBackground()
        com.israadev.nuxlauncher.core.social.NuxSocialManager.onAppBackground()
    }

    override fun onDestroy() {
        super.onDestroy()
        com.israadev.nuxlauncher.core.skin.OfflineSkinServerManager.stopServer()
        com.israadev.nuxlauncher.core.social.NuxSocialManager.onAppBackground()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val params = window.attributes
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
            window.attributes = params
        }

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_FULLSCREEN
        )
    }

    private fun checkAndRequestStoragePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                try {
                    val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } catch (e: Exception) {
                    val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                    startActivity(intent)
                }
            }
        } else {
            val permissions = arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
            val needed = permissions.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (needed.isNotEmpty()) {
                ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1001)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingAddonIntent(intent)
    }

    private fun handleIncomingAddonIntent(intent: Intent?) {
        if (intent == null) return
        val uri = intent.data ?: (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        }) ?: return

        val aliasClass = intent.component?.className
        val fileName = NuxAddonImportManager.getFileName(this, uri)
        val resolvedType = NuxAddonImportManager.resolveTypeFromAliasOrFile(this, uri, aliasClass)

        NuxAddonImportManager.setPendingImport(
            PendingAddonImport(
                uri = uri,
                fileName = fileName,
                suggestedType = resolvedType
            )
        )
    }
}
