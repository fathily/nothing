package com.israadev.nuxlauncher.core.feature

/**
 * Access flags for the standalone NUX fork.
 *
 * The original NUX backend is unavailable, so client-side subscription gates
 * are locally unlocked. This does not forge or modify a server-verified VIP
 * subscription record; it only enables features implemented on this device.
 */
object NuxFeatureAccess {
    /** Set to false to restore the original server-verified feature gates. */
    const val LOCAL_UNLIMITED_MODE: Boolean = true

    fun hasPremiumAccess(): Boolean {
        if (LOCAL_UNLIMITED_MODE) return true
        return com.israadev.nuxlauncher.core.account.AccountManager.isSessionActivated() ||
            com.israadev.nuxlauncher.core.account.AccountManager.launcherUser.value?.isActivated == true ||
            com.israadev.nuxlauncher.core.account.AccountManager.accounts.value.any { it.isActivated } ||
            com.israadev.nuxlauncher.core.account.AccountManager.currentAccount.value?.isActivated == true
    }

    fun isLocalUnlimitedMode(): Boolean = LOCAL_UNLIMITED_MODE
}
