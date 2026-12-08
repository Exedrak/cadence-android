package dev.exedrak.cadence.core.update

import android.content.Context
import android.content.pm.ApplicationInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.exedrak.cadence.core.domain.update.AppVersion
import javax.inject.Inject

/** The running app as the system sees it. */
internal interface InstalledApp {
    val version: AppVersion?

    /**
     * Whether this build can update itself from GitHub releases. Debug builds can't: they have their own package
     * name and signing key, so a release would install beside them instead of replacing them.
     */
    val canSelfUpdate: Boolean
}

internal class AndroidInstalledApp
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : InstalledApp {
        override val version: AppVersion? by lazy {
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
                ?.let(AppVersion::parse)
        }

        override val canSelfUpdate: Boolean
            get() = version != null && context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0
    }
