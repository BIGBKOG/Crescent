package com.example.launcher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.SizeF
import android.view.MotionEvent
import com.example.model.CrescentItemKeys
import com.example.model.SystemWidgetProviderInfo
import kotlin.math.ceil

/**
 * Custom AppWidgetHostView that lets Crescent intercept touch events during Home Edit Mode
 * so dragging and editing system widgets feels seamless, while passing all touches natively
 * to the widget in normal mode.
 */
class CrescentAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    @Volatile
    var blockChildTouches: Boolean = false

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean {
        if (blockChildTouches) return true
        return super.onInterceptTouchEvent(ev)
    }
}

private class CrescentAppWidgetHost(context: Context, hostId: Int) : AppWidgetHost(context, hostId) {
    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?,
    ): AppWidgetHostView = CrescentAppWidgetHostView(context)
}

/**
 * Manages real Android system AppWidgets (provider discovery, ID allocation, binding,
 * configuration, view creation/caching, and lifecycle listening).
 */
class CrescentWidgetHostManager(context: Context) {

    private val appContext = context.applicationContext
    private val appWidgetManager: AppWidgetManager? = runCatching {
        AppWidgetManager.getInstance(appContext)
    }.getOrNull()
    private val appWidgetHost: CrescentAppWidgetHost? = runCatching {
        CrescentAppWidgetHost(appContext, HOST_ID)
    }.getOrNull()

    private val hostViewCache = mutableMapOf<Int, CrescentAppWidgetHostView>()
    private var isListening = false

    fun startListening() {
        if (isListening) return
        runCatching {
            appWidgetHost?.startListening()
            isListening = true
        }
    }

    fun stopListening() {
        if (!isListening) return
        runCatching {
            appWidgetHost?.stopListening()
        }
        isListening = false
    }

    fun clearViewCache() {
        hostViewCache.clear()
    }

    fun loadInstalledSystemWidgets(): List<SystemWidgetProviderInfo> {
        val mgr = appWidgetManager ?: return emptyList()
        val pm = appContext.packageManager
        val userManager = appContext.getSystemService(Context.USER_SERVICE) as? UserManager
        val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val profiles: List<UserHandle> = runCatching {
            userManager?.userProfiles?.takeIf { it.isNotEmpty() }
        }.getOrNull() ?: listOf(Process.myUserHandle())

        val collected = LinkedHashMap<String, AppWidgetProviderInfo>()
        fun addProvider(info: AppWidgetProviderInfo) {
            val provider = info.provider ?: return
            val profile = runCatching { info.profile }.getOrNull()
            val key = "${profile?.hashCode() ?: 0}/${provider.flattenToString()}"
            if (!collected.containsKey(key)) {
                collected[key] = info
            }
        }

        // 1. Default installed providers
        runCatching { mgr.installedProviders }.getOrDefault(emptyList()).forEach(::addProvider)

        // 2. All user profiles (e.g., personal, work / dual profiles)
        profiles.forEach { profile ->
            runCatching { mgr.getInstalledProvidersForProfile(profile) }
                .getOrDefault(emptyList())
                .forEach(::addProvider)
        }

        // 3. Explicit per-package lookup for Samsung Galaxy Buds/Wearable plugins & widget receivers
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val candidatePackages = LinkedHashSet<String>()
            candidatePackages.addAll(SAMSUNG_ACCESSORY_PACKAGES)
            listOf(
                AppWidgetManager.ACTION_APPWIDGET_UPDATE,
                SAMSUNG_APPWIDGET_UPDATE_ACTION,
            ).forEach { action ->
                val receivers = runCatching {
                    val intent = Intent(action)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryBroadcastReceivers(intent, PackageManager.ResolveInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryBroadcastReceivers(intent, 0)
                    }
                }.getOrDefault(emptyList())
                receivers.mapNotNullTo(candidatePackages) { it.activityInfo?.packageName }
            }

            profiles.forEach { profile ->
                candidatePackages.forEach { pkg ->
                    runCatching { mgr.getInstalledProvidersForPackage(pkg, profile) }
                        .getOrDefault(emptyList())
                        .forEach(::addProvider)
                }
            }
        }

        val densityDpi = appContext.resources.displayMetrics.densityDpi

        return collected.values.mapNotNull { info ->
            val provider = info.provider ?: return@mapNotNull null
            val pkg = provider.packageName ?: return@mapNotNull null
            val profile = runCatching { info.profile }.getOrNull()

            // Keep home-screen widgets, unspecified-category widgets, and Samsung accessory widgets
            // (in case a Buds Manager plugin uses a vendor widgetCategory flag on One UI).
            val isSamsungAccessory = pkg in SAMSUNG_ACCESSORY_PACKAGES ||
                pkg.startsWith("com.samsung.accessory.")
            val supportsHome = info.widgetCategory == 0 ||
                (info.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0
            if (!supportsHome && !isSamsungAccessory) {
                return@mapNotNull null
            }

            val appLabel = runCatching {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrElse {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && profile != null) {
                    runCatching {
                        val appInfo = launcherApps?.getApplicationInfo(pkg, 0, profile)
                        if (appInfo != null) pm.getApplicationLabel(appInfo).toString() else pkg
                    }.getOrDefault(pkg)
                } else {
                    pkg
                }
            }

            val label = runCatching {
                info.loadLabel(pm).orEmpty()
            }.getOrDefault("").ifBlank { appLabel }

            val icon = runCatching { info.loadIcon(appContext, densityDpi) }
                .getOrNull()
                ?: runCatching { pm.getApplicationIcon(pkg) }.getOrNull()

            val preview = runCatching { info.loadPreviewImage(appContext, densityDpi) }
                .getOrNull()

            val (spanCols, spanRows) = computeDefaultSpan(info)
            val needsConfig = checkNeedsConfiguration(info)
            val isResizable = info.resizeMode != AppWidgetProviderInfo.RESIZE_NONE

            SystemWidgetProviderInfo(
                provider = provider,
                label = label,
                appLabel = appLabel,
                packageName = pkg,
                icon = icon,
                preview = preview,
                spanCols = spanCols,
                spanRows = spanRows,
                needsConfiguration = needsConfig,
                isResizable = isResizable,
                profile = profile,
            )
        }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
    }

    private fun computeDefaultSpan(info: AppWidgetProviderInfo): Pair<Int, Int> {
        val maxCols = CrescentItemKeys.GRID_COLUMNS
        val maxRows = CrescentItemKeys.GRID_ROWS_WITH_CLOCK

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cellW = info.targetCellWidth
            val cellH = info.targetCellHeight
            if (cellW > 0 && cellH > 0) {
                return cellW.coerceIn(1, maxCols) to cellH.coerceIn(1, maxRows)
            }
        }

        // Convert dp minimum dimensions using standard ~68dp cell metric for 5x6 phone grids
        val density = appContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val minWidthDp = info.minWidth / density
        val minHeightDp = info.minHeight / density
        val cols = ceil((minWidthDp + 24f) / 68f).toInt().coerceIn(1, maxCols)
        val rows = ceil((minHeightDp + 24f) / 76f).toInt().coerceIn(1, maxRows)
        return cols to rows
    }

    private fun checkNeedsConfiguration(info: AppWidgetProviderInfo): Boolean {
        if (info.configure == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if ((info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0) {
                return false
            }
        }
        return true
    }

    fun allocateWidgetId(): Int? = runCatching {
        appWidgetHost?.allocateAppWidgetId()
    }.getOrNull()

    fun deleteWidgetId(appWidgetId: Int) {
        hostViewCache.remove(appWidgetId)
        runCatching {
            appWidgetHost?.deleteAppWidgetId(appWidgetId)
        }
    }

    fun tryBindWidget(
        appWidgetId: Int,
        provider: ComponentName,
        profile: UserHandle? = null,
    ): Boolean {
        val mgr = appWidgetManager ?: return false
        return runCatching {
            if (profile != null) {
                mgr.bindAppWidgetIdIfAllowed(appWidgetId, profile, provider, null)
            } else {
                mgr.bindAppWidgetIdIfAllowed(appWidgetId, provider)
            }
        }.getOrDefault(false)
    }

    fun createBindIntent(
        appWidgetId: Int,
        provider: ComponentName,
        profile: UserHandle? = null,
    ): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
            if (profile != null) {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, profile)
            }
        }

    fun startConfigureActivity(
        activity: Activity,
        appWidgetId: Int,
        requestCode: Int,
    ): Boolean {
        val host = appWidgetHost ?: return false
        return runCatching {
            host.startAppWidgetConfigureActivityForResult(activity, appWidgetId, 0, requestCode, null)
            true
        }.getOrDefault(false)
    }

    fun getAppWidgetInfo(appWidgetId: Int): AppWidgetProviderInfo? = runCatching {
        appWidgetManager?.getAppWidgetInfo(appWidgetId)
    }.getOrNull()

    fun getOrCreateHostView(
        hostContext: Context,
        appWidgetId: Int,
    ): CrescentAppWidgetHostView? {
        val info = getAppWidgetInfo(appWidgetId) ?: return null
        val cached = hostViewCache[appWidgetId]
        if (cached != null) return cached

        val host = appWidgetHost ?: return null
        val created = runCatching {
            host.createView(hostContext, appWidgetId, info) as? CrescentAppWidgetHostView
        }.getOrNull() ?: return null

        created.setAppWidget(appWidgetId, info)
        hostViewCache[appWidgetId] = created
        return created
    }

    fun updateWidgetSize(view: CrescentAppWidgetHostView, widthDp: Float, heightDp: Float) {
        val w = widthDp.coerceAtLeast(32f)
        val h = heightDp.coerceAtLeast(32f)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.updateAppWidgetSize(Bundle(), listOf(SizeF(w, h)))
            } else {
                @Suppress("DEPRECATION")
                view.updateAppWidgetSize(Bundle(), w.toInt(), h.toInt(), w.toInt(), h.toInt())
            }
        }
    }

    companion object {
        const val HOST_ID = 0x4352_4553 // "CRES"
        const val REQUEST_CONFIGURE_APPWIDGET = 9042
        private const val SAMSUNG_APPWIDGET_UPDATE_ACTION = "com.samsung.android.appwidget.action.APPWIDGET_UPDATE"
        private val SAMSUNG_ACCESSORY_PACKAGES = setOf(
            "com.samsung.android.app.watchmanager",
            "com.samsung.android.app.wearable",
            "com.samsung.accessory",
            "com.samsung.accessory.budsunitemgr",
            "com.samsung.accessory.paranmgr",
            "com.samsung.accessory.pearlmgr",
            "com.samsung.accessory.jellymgr",
            "com.samsung.accessory.zenithmgr",
            "com.samsung.accessory.berrymgr",
            "com.samsung.accessory.atticmgr",
            "com.samsung.accessory.neobeanmgr",
            "com.samsung.accessory.popcornmgr",
            "com.samsung.accessory.fridaymgr",
            "com.samsung.android.heartplugin",
            "com.samsung.android.geargplugin",
        )
    }
}
