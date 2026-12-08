package com.mcplayer.app.ads

import android.content.Context
import android.util.AttributeSet
import android.view.View
import com.google.android.gms.ads.nativead.MediaView

/**
 * The picture/video area of the ad card. It is as wide as the card and its
 * height follows the ad's own shape (wide ads stay wide), kept between
 * 2:1 and 1:1 so the card never gets too tall in a list.
 */
class AspectRatioMediaView : MediaView {
    constructor(context: Context) : super(context)

    /** Used when the view is created from the XML layout. */
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val ratio = (mediaContent?.aspectRatio ?: 0f).takeIf { it > 0f } ?: DEFAULT_RATIO
        val height = maxOf((width / ratio.coerceIn(MIN_RATIO, MAX_RATIO)).toInt(), minimumHeight)
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
    }

    private companion object {
        const val DEFAULT_RATIO = 16f / 9f
        const val MIN_RATIO = 1f
        const val MAX_RATIO = 2f
    }
}

/** Shows or hides a view. */
internal fun View.showIf(visible: Boolean) {
    visibility = if (visible) View.VISIBLE else View.GONE
}
