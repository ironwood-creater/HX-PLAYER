package com.mcplayer.app.ads

import android.annotation.SuppressLint
import android.app.Application
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.mcplayer.app.BuildConfig
import com.mcplayer.app.R

/**
 * Loads and keeps the ad cards shown between folders on the home screen.
 *
 * Each ad slot (see LibraryEntry.Ad) loads one ad the first time it scrolls
 * into view, and keeps it while you scroll up and down, so we never ask
 * Google for more ads than we show. Ads are refreshed after an hour
 * (Google's limit) and freed when the home screen closes.
 */
class NativeAdsViewModel(private val app: Application) : ViewModel() {

    private class LoadedAd(val ad: NativeAd, val loadedAtMs: Long)

    // A Compose "state" map: when an ad arrives, its card appears automatically.
    private val loaded = mutableStateMapOf<Int, LoadedAd>()
    private val loading = mutableSetOf<Int>()
    private val lastFailureMs = mutableMapOf<Int, Long>()
    private var cleared = false

    fun adFor(slot: Int): NativeAd? = loaded[slot]?.ad

    /** Loads an ad for [slot], unless it already has a fresh one (or is loading). */
    fun load(slot: Int) {
        val now = SystemClock.elapsedRealtime()
        val current = loaded[slot]
        if (current != null && now - current.loadedAtMs < AD_LIFETIME_MS) return
        if (slot in loading) return
        // After "no ad available", wait a minute before asking again.
        if (lastFailureMs[slot]?.let { now - it < RETRY_AFTER_MS } == true) return

        loading += slot
        AdLoader.Builder(app, BuildConfig.ADMOB_NATIVE_ID)
            .forNativeAd { ad ->
                loading -= slot
                if (cleared) {
                    ad.destroy()
                } else {
                    loaded.put(slot, LoadedAd(ad, SystemClock.elapsedRealtime()))?.ad?.destroy()
                }
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading -= slot
                    lastFailureMs[slot] = SystemClock.elapsedRealtime()
                }
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setMediaAspectRatio(NativeAdOptions.NATIVE_MEDIA_ASPECT_RATIO_LANDSCAPE)
                    .build(),
            )
            .build()
            .loadAd(AdRequest.Builder().build())
    }

    override fun onCleared() {
        cleared = true
        loaded.values.forEach { it.ad.destroy() }
        loaded.clear()
    }

    companion object {
        private const val AD_LIFETIME_MS = 60 * 60 * 1000L
        private const val RETRY_AFTER_MS = 60 * 1000L

        val Factory = viewModelFactory {
            initializer { NativeAdsViewModel(this[APPLICATION_KEY] as Application) }
        }
    }
}

/**
 * One ad slot in the folder list. Shows the ad card once an ad has loaded,
 * and takes no space at all if there is no ad.
 */
@Composable
fun NativeAdSlot(slot: Int, ads: NativeAdsViewModel, modifier: Modifier = Modifier) {
    LaunchedEffect(slot) { ads.load(slot) }
    val ad = ads.adFor(slot)
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        if (ad != null) NativeAdCard(ad, Modifier.widthIn(max = MAX_CARD_WIDTH))
    }
}

/** Colors for the ad card, taken from the app theme. */
private data class AdPalette(val card: Int, val title: Int, val text: Int, val accent: Int, val onAccent: Int)

/** Draws [ad] using the XML layout res/layout/native_ad_card.xml. */
// "InflateParams": AndroidView gives the inflated view its size itself, so no parent is needed.
@SuppressLint("InflateParams")
@Composable
fun NativeAdCard(ad: NativeAd, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val palette = AdPalette(
        card = colors.surfaceContainerHigh.toArgb(),
        title = colors.onSurface.toArgb(),
        text = colors.onSurfaceVariant.toArgb(),
        accent = colors.primary.toArgb(),
        onAccent = colors.onPrimary.toArgb(),
    )
    AndroidView(
        factory = { context -> LayoutInflater.from(context).inflate(R.layout.native_ad_card, null) as NativeAdView },
        update = { view -> view.bind(ad, palette) },
        onReset = { }, // lets the list reuse this view while scrolling
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Puts the ad's text and pictures into the card and registers them with Google. */
private fun NativeAdView.bind(ad: NativeAd, palette: AdPalette) {
    val shown = ad to palette
    if (getTag(R.id.ad_root) == shown) return // already showing this ad in these colors
    setTag(R.id.ad_root, shown)

    val density = resources.displayMetrics.density
    background = GradientDrawable().apply {
        cornerRadius = 16 * density
        setColor(palette.card)
    }

    val headline = findViewById<TextView>(R.id.ad_headline)
    headline.text = ad.headline
    headline.setTextColor(palette.title)
    headlineView = headline

    findViewById<TextView>(R.id.ad_badge).apply {
        setTextColor(palette.onAccent)
        background = GradientDrawable().apply {
            cornerRadius = 4 * density
            setColor(palette.accent)
        }
    }

    val advertiser = findViewById<TextView>(R.id.ad_advertiser)
    advertiser.text = ad.advertiser
    advertiser.setTextColor(palette.text)
    advertiser.showIf(!ad.advertiser.isNullOrBlank())
    advertiserView = advertiser

    val icon = findViewById<ImageView>(R.id.ad_icon)
    icon.setImageDrawable(ad.icon?.drawable)
    icon.showIf(ad.icon != null)
    iconView = icon

    val media = findViewById<AspectRatioMediaView>(R.id.ad_media)
    ad.mediaContent?.let { media.mediaContent = it }
    mediaView = media

    val body = findViewById<TextView>(R.id.ad_body)
    body.text = ad.body
    body.setTextColor(palette.text)
    body.showIf(!ad.body.isNullOrBlank())
    bodyView = body

    val cta = findViewById<TextView>(R.id.ad_call_to_action)
    cta.text = ad.callToAction
    cta.setTextColor(palette.onAccent)
    cta.background = GradientDrawable().apply {
        cornerRadius = 12 * density
        setColor(palette.accent)
    }
    cta.showIf(!ad.callToAction.isNullOrBlank())
    callToActionView = cta

    // Must come last: tells Google which views show the ad.
    setNativeAd(ad)
}

/** A look-alike of the ad card for previews and screenshot tests (no real ad). */
@Composable
fun NativeAdPlaceholder(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .widthIn(max = MAX_CARD_WIDTH)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp)))
                Text(
                    text = stringResource(R.string.ad_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp)),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
            )
        }
    }
}

/** Ad cards never get wider than this (on tablets they sit in the middle). */
private val MAX_CARD_WIDTH = 560.dp
