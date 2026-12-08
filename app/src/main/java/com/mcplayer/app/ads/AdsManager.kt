package com.mcplayer.app.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Handles everything ads need BEFORE an ad can be shown:
 *
 *  1. Privacy consent. In Europe, the UK and some other places, the law says
 *     we must ask before showing personalised ads. Google's "User Messaging
 *     Platform" (UMP) shows that form only to people who need to see it, and
 *     remembers their answer. We check at every app launch, as Google requires.
 *  2. Starting the Google Mobile Ads SDK, on a background thread so the app's
 *     first screen is never slowed down.
 *
 * Screens watch [canShowAds]: it becomes true once ads may be requested.
 */
class AdsManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val consentInformation: ConsentInformation by lazy {
        UserMessagingPlatform.getConsentInformation(appContext)
    }
    private val sdkStarted = AtomicBoolean(false)

    private val _canShowAds = MutableStateFlow(false)

    /** True once the user's privacy choice allows ad requests and the SDK has started. */
    val canShowAds: StateFlow<Boolean> = _canShowAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)

    /**
     * True for users who must be able to change their ad privacy choice later.
     * The home screen then shows a "Privacy and ads choices" menu item.
     */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    /**
     * Call once when the app opens. Shows the consent form if (and only if)
     * this user needs to see it, then starts the ads SDK.
     */
    fun gatherConsent(activity: Activity) {
        val params = ConsentRequestParameters.Builder().build()
        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                // Shows the form only if needed; otherwise this finishes immediately.
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    onConsentKnown()
                }
            },
            {
                // No network, for example. We may still use a choice saved on an earlier launch.
                onConsentKnown()
            },
        )
        // A choice saved on an earlier launch lets ads start right away,
        // without waiting for the check above.
        if (consentInformation.canRequestAds()) startSdk()
    }

    /** Opens the form where users can change their ad privacy choice. */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            onConsentKnown()
        }
    }

    private fun onConsentKnown() {
        _privacyOptionsRequired.value = consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (consentInformation.canRequestAds()) startSdk()
    }

    private fun startSdk() {
        if (!sdkStarted.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            MobileAds.initialize(appContext) {
                // Called on the main thread when the SDK is ready.
                _canShowAds.value = true
            }
        }
    }
}
