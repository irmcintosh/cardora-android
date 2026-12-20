package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.example.MainActivity
import com.example.R
import com.example.data.local.CardoraDatabase
import com.example.data.local.PreferencesStore
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.ui.theme.accentColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CardoraWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        // Snapshot-backed rendering runs directly in onUpdate(); no redundant DB pre-warm needed.
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val totalStartNs = System.nanoTime()
        val snapshot = WidgetSnapshotStore.loadSnapshot(context)
        val snapLoadMs = (System.nanoTime() - totalStartNs) / 1_000_000.0

        if (snapshot != null) {
            updateFromSnapshotSync(
                context = context,
                appWidgetManager = appWidgetManager,
                appWidgetIds = appWidgetIds,
                snapshot = snapshot,
                pathLabel = "SNAPSHOT_SYNC",
                snapLoadMs = snapLoadMs,
                totalStartNs = totalStartNs
            )
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                reconcileAndUpdateWidgets(
                    context = context,
                    appWidgetManager = appWidgetManager,
                    appWidgetIds = appWidgetIds,
                    snapLoadMs = snapLoadMs,
                    totalStartNs = totalStartNs
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val totalStartNs = System.nanoTime()
        val snapshot = WidgetSnapshotStore.loadSnapshot(context)
        val snapLoadMs = (System.nanoTime() - totalStartNs) / 1_000_000.0

        if (snapshot != null) {
            val bmpStartNs = System.nanoTime()
            val avatarBitmap = resolveSnapshotAvatarBitmap(snapshot)
            val bmpDecodeMs = (System.nanoTime() - bmpStartNs) / 1_000_000.0

            val buildStartNs = System.nanoTime()
            val views = buildRemoteViewsFromSnapshot(context, snapshot, newOptions, avatarBitmap)
            val buildMs = (System.nanoTime() - buildStartNs) / 1_000_000.0

            val submitStartNs = System.nanoTime()
            appWidgetManager.updateAppWidget(appWidgetId, views)
            val submitMs = (System.nanoTime() - submitStartNs) / 1_000_000.0

            WidgetSnapshotStore.recordMetrics(
                WidgetRenderMetrics(
                    path = "OPTIONS_SNAPSHOT_SYNC",
                    widgetCount = 1,
                    usedSnapshotFastPath = true,
                    snapshotLoadMs = snapLoadMs,
                    bitmapDecodeMs = bmpDecodeMs,
                    remoteViewsBuildMs = buildMs,
                    appWidgetSubmitMs = submitMs,
                    dbFallbackMs = 0.0,
                    totalMs = (System.nanoTime() - totalStartNs) / 1_000_000.0
                )
            )
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                reconcileAndUpdateWidgets(
                    context = context,
                    appWidgetManager = appWidgetManager,
                    appWidgetIds = intArrayOf(appWidgetId),
                    snapLoadMs = snapLoadMs,
                    totalStartNs = totalStartNs,
                    overrideOptions = mapOf(appWidgetId to newOptions)
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {

        internal suspend fun updateWidgetIds(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return
            val totalStartNs = System.nanoTime()
            val snapshot = WidgetSnapshotStore.loadSnapshot(context)
            val snapLoadMs = (System.nanoTime() - totalStartNs) / 1_000_000.0

            if (snapshot != null) {
                updateFromSnapshotSync(
                    context = context,
                    appWidgetManager = appWidgetManager,
                    appWidgetIds = appWidgetIds,
                    snapshot = snapshot,
                    pathLabel = "SNAPSHOT_REFRESH",
                    snapLoadMs = snapLoadMs,
                    totalStartNs = totalStartNs
                )
            } else {
                reconcileAndUpdateWidgets(
                    context = context,
                    appWidgetManager = appWidgetManager,
                    appWidgetIds = appWidgetIds,
                    snapLoadMs = snapLoadMs,
                    totalStartNs = totalStartNs
                )
            }
        }

        private suspend fun reconcileAndUpdateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            snapLoadMs: Double,
            totalStartNs: Long,
            overrideOptions: Map<Int, Bundle> = emptyMap()
        ) {
            val dbStartNs = System.nanoTime()
            val baseSeq = WidgetSnapshotStore.currentSequence(context)
            val (primary, themeMode) = loadPrimaryWidgetData(context)
            val syncedSnapshot = WidgetSnapshotStore.syncFromAuthoritative(
                context = context,
                primary = primary,
                themeMode = themeMode,
                expectedBaseSequence = baseSeq
            )
            val dbFallbackMs = (System.nanoTime() - dbStartNs) / 1_000_000.0

            updateFromSnapshotSync(
                context = context,
                appWidgetManager = appWidgetManager,
                appWidgetIds = appWidgetIds,
                snapshot = syncedSnapshot,
                pathLabel = "DB_FALLBACK",
                snapLoadMs = snapLoadMs,
                dbFallbackMs = dbFallbackMs,
                totalStartNs = totalStartNs,
                overrideOptions = overrideOptions
            )
        }

        private fun updateFromSnapshotSync(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            snapshot: WidgetSnapshot,
            pathLabel: String,
            snapLoadMs: Double,
            dbFallbackMs: Double = 0.0,
            totalStartNs: Long,
            overrideOptions: Map<Int, Bundle> = emptyMap()
        ) {
            val bmpStartNs = System.nanoTime()
            val avatarBitmap = resolveSnapshotAvatarBitmap(snapshot)
            val bmpDecodeMs = (System.nanoTime() - bmpStartNs) / 1_000_000.0

            var totalBuildNs = 0L
            var totalSubmitNs = 0L

            for (widgetId in appWidgetIds) {
                val options = overrideOptions[widgetId] ?: runCatching {
                    appWidgetManager.getAppWidgetOptions(widgetId)
                }.getOrDefault(Bundle.EMPTY)

                val buildStartNs = System.nanoTime()
                val views = buildRemoteViewsFromSnapshot(context, snapshot, options, avatarBitmap)
                totalBuildNs += System.nanoTime() - buildStartNs

                val submitStartNs = System.nanoTime()
                appWidgetManager.updateAppWidget(widgetId, views)
                totalSubmitNs += System.nanoTime() - submitStartNs
            }

            WidgetSnapshotStore.recordMetrics(
                WidgetRenderMetrics(
                    path = pathLabel,
                    widgetCount = appWidgetIds.size,
                    usedSnapshotFastPath = dbFallbackMs == 0.0,
                    snapshotLoadMs = snapLoadMs,
                    bitmapDecodeMs = bmpDecodeMs,
                    remoteViewsBuildMs = totalBuildNs / 1_000_000.0,
                    appWidgetSubmitMs = totalSubmitNs / 1_000_000.0,
                    dbFallbackMs = dbFallbackMs,
                    totalMs = (System.nanoTime() - totalStartNs) / 1_000_000.0
                )
            )
        }

        private fun resolveSnapshotAvatarBitmap(snapshot: WidgetSnapshot): Bitmap? {
            if (!snapshot.hasProfile) return null
            WidgetSnapshotStore.loadCachedThumbnailBitmap(snapshot)?.let { return it }
            return WidgetSnapshotStore.buildCircularThumbnailBitmapFromSource(
                path = snapshot.sourcePhotoPath,
                sizePx = WidgetSnapshotStore.THUMBNAIL_SIZE_PX
            )
        }

        internal suspend fun loadPrimaryWidgetData(context: Context): Pair<BusinessCardProfile?, AppThemeMode> {
            return runCatching {
                val dao = CardoraDatabase.getInstance(context).cardProfileDao()
                val prefs = PreferencesStore(context).getPreferencesOnce()
                val primary = prefs.primaryProfileId
                    ?.takeIf { it.isNotBlank() }
                    ?.let { id -> dao.getById(id)?.toDomain() }
                    ?: dao.getAllOnce().firstOrNull()?.toDomain()
                primary to prefs.themeMode
            }.getOrDefault(null to AppThemeMode.DARK)
        }

        internal fun buildRemoteViews(
            context: Context,
            profile: BusinessCardProfile?,
            themeMode: AppThemeMode = AppThemeMode.DARK,
            options: Bundle = Bundle.EMPTY
        ): RemoteViews {
            val snapshot = WidgetSnapshot.fromProfile(profile, themeMode)
            val preloaded = if (profile != null) {
                WidgetSnapshotStore.buildCircularThumbnailBitmapFromSource(
                    path = profile.photoPath,
                    sizePx = WidgetSnapshotStore.THUMBNAIL_SIZE_PX
                )
            } else {
                null
            }
            return buildRemoteViewsFromSnapshot(context, snapshot, options, preloaded)
        }

        internal fun buildRemoteViewsFromSnapshot(
            context: Context,
            snapshot: WidgetSnapshot,
            options: Bundle = Bundle.EMPTY,
            preloadedAvatarBitmap: Bitmap? = resolveSnapshotAvatarBitmap(snapshot)
        ): RemoteViews {
            val rawMinWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
            val minWidth = if (rawMinWidth > 0) rawMinWidth else 220
            val rawMinHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
            val minHeight = if (rawMinHeight > 0) rawMinHeight else 64

            val isCompact = minWidth < 160
            val isExpanded = !isCompact && (minHeight >= 110 || minWidth >= 280)

            val layoutId = when {
                isCompact -> R.layout.widget_cardora_compact
                isExpanded -> R.layout.widget_cardora_expanded
                else -> R.layout.widget_cardora_standard
            }

            val views = RemoteViews(context.packageName, layoutId)

            val isDark = when (snapshot.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> (context.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }

            val accentPreset = if (snapshot.hasProfile) snapshot.accentPreset else AccentPreset.SAPPHIRE
            val accentInt = accentPreset.accentColor(isDark = isDark).toArgb()
            val nameTextColor = if (isDark) 0xFFF1F5F9.toInt() else 0xFF0F172A.toInt()
            val secondaryTextColor = if (isDark) 0xFF94A3B8.toInt() else 0xFF475569.toInt()

            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                if (isDark) R.drawable.bg_widget_card else R.drawable.bg_widget_card_light
            )
            views.setInt(
                R.id.widget_avatar_container,
                "setBackgroundResource",
                if (isDark) R.drawable.bg_widget_avatar else R.drawable.bg_widget_avatar_light
            )
            views.setInt(R.id.widget_accent_bar, "setBackgroundColor", accentInt)
            views.setTextColor(R.id.widget_name, nameTextColor)
            views.setTextColor(R.id.widget_title, accentInt)
            views.setTextColor(R.id.widget_avatar_initials, accentInt)

            if (!isCompact) {
                views.setTextColor(R.id.widget_org, secondaryTextColor)
                views.setInt(
                    R.id.widget_qr_button,
                    "setBackgroundResource",
                    if (isDark) R.drawable.bg_widget_qr_pill else R.drawable.bg_widget_qr_pill_light
                )
                views.setInt(R.id.widget_qr_button, "setColorFilter", accentInt)
            }
            if (isExpanded) {
                views.setTextColor(R.id.widget_footer_hint, secondaryTextColor)
            }

            if (!snapshot.hasProfile) {
                views.setTextViewText(R.id.widget_name, context.getString(R.string.widget_empty_title))
                views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_empty_subtitle))
                views.setViewVisibility(R.id.widget_title, View.VISIBLE)
                if (!isCompact) {
                    views.setViewVisibility(R.id.widget_org, View.GONE)
                }
                views.setTextViewText(R.id.widget_avatar_initials, "C")
                views.setViewVisibility(R.id.widget_avatar_image, View.GONE)
                views.setViewVisibility(R.id.widget_avatar_initials, View.VISIBLE)
            } else {
                views.setTextViewText(R.id.widget_name, snapshot.fullName)

                if (isCompact) {
                    val compactSub = if (snapshot.title.length > 14 && snapshot.titleInitials.isNotBlank()) {
                        snapshot.titleInitials
                    } else {
                        snapshot.title.ifBlank { snapshot.organization.ifBlank { "Cardora" } }
                    }
                    views.setTextViewText(R.id.widget_title, compactSub)
                } else {
                    val titleText = snapshot.title
                    val orgText = if (isExpanded) {
                        snapshot.displayOrganizationLine
                    } else {
                        snapshot.displayCompactOrganization
                    }

                    if (titleText.isNotEmpty()) {
                        views.setTextViewText(R.id.widget_title, titleText)
                        views.setViewVisibility(R.id.widget_title, View.VISIBLE)
                    } else if (orgText.isEmpty()) {
                        views.setTextViewText(R.id.widget_title, "Cardora")
                        views.setViewVisibility(R.id.widget_title, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.widget_title, View.GONE)
                    }

                    if (orgText.isNotEmpty()) {
                        views.setTextViewText(R.id.widget_org, orgText)
                        views.setViewVisibility(R.id.widget_org, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.widget_org, View.GONE)
                    }
                }

                if (preloadedAvatarBitmap != null) {
                    views.setImageViewBitmap(R.id.widget_avatar_image, preloadedAvatarBitmap)
                    views.setViewVisibility(R.id.widget_avatar_image, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_avatar_initials, View.GONE)
                } else {
                    views.setTextViewText(R.id.widget_avatar_initials, snapshot.initials)
                    views.setViewVisibility(R.id.widget_avatar_image, View.GONE)
                    views.setViewVisibility(R.id.widget_avatar_initials, View.VISIBLE)
                }
            }

            // Tapping profile card area opens My Card for the Primary profile
            val myCardIntent = Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_PRIMARY_MY_CARD
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val myCardPendingIntent = PendingIntent.getActivity(
                context,
                2001,
                myCardIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, myCardPendingIntent)

            // Standard & Expanded layouts include a dedicated QR sharing tap target for the Primary profile
            if (!isCompact) {
                val qrIntent = Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_SHOW_PRIMARY_QR
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val qrPendingIntent = PendingIntent.getActivity(
                    context,
                    2002,
                    qrIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_qr_button, qrPendingIntent)
            }

            return views
        }

        suspend fun refreshWidgets(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, CardoraWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    updateWidgetIds(context, manager, ids)
                }
            }
        }

        fun notifyDataChanged(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, CardoraWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val snapshot = WidgetSnapshotStore.loadSnapshot(context)
                    if (snapshot != null) {
                        val totalStartNs = System.nanoTime()
                        updateFromSnapshotSync(
                            context = context,
                            appWidgetManager = manager,
                            appWidgetIds = ids,
                            snapshot = snapshot,
                            pathLabel = "SNAPSHOT_NOTIFY",
                            snapLoadMs = 0.0,
                            totalStartNs = totalStartNs
                        )
                    } else {
                        CoroutineScope(Dispatchers.IO).launch {
                            updateWidgetIds(context, manager, ids)
                        }
                    }
                }
            }
        }
    }
}
