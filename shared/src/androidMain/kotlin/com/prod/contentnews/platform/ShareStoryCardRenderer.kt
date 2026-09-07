package com.prod.contentnews.platform

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.SafeExternalUrl
import com.prod.contentnews.util.feedBodyText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.toSixtyWordSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

internal object ShareStoryCardRenderer {
    private const val CARD_WIDTH = 1080
    private const val HERO_HEIGHT = 607
    private const val HORIZONTAL_PAD = 56
    private const val BRAND_TEAL = 0xFF0F766E.toInt()
    private const val INK = 0xFF0F1419.toInt()
    private const val MUTED = 0xFF5B6570.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    suspend fun renderToCache(article: Article, apiBaseUrl: String): String? =
        withContext(Dispatchers.IO) {
            val context = AndroidAppContext.application ?: return@withContext null
            val heroUrl = article.heroImageModel(apiBaseUrl, widthPx = CARD_WIDTH)
            val hero = heroUrl?.let { downloadBitmap(it) }
            val summary = article.feedBodyText().toSixtyWordSummary()
            val bitmap = drawCard(
                headline = article.headline.trim(),
                summary = summary,
                hero = hero,
            )
            val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
            val outFile = File(dir, "story_${article.id.hashCode()}.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            if (!bitmap.isRecycled) bitmap.recycle()
            outFile.absolutePath.takeIf { outFile.exists() && outFile.length() > 0L }
        }

    private fun drawCard(
        headline: String,
        summary: String,
        hero: Bitmap?,
    ): Bitmap {
        val brandBlockTop = HERO_HEIGHT + 40
        val contentLeft = HORIZONTAL_PAD
        val contentWidth = CARD_WIDTH - HORIZONTAL_PAD * 2

        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 52f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val summaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val headlineLayout = StaticLayout.Builder
            .obtain(headline, 0, headline.length, headlinePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .setIncludePad(false)
            .build()
        val summaryLayout = StaticLayout.Builder
            .obtain(summary, 0, summary.length, summaryPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.2f)
            .setIncludePad(false)
            .build()

        val brandRowHeight = 56
        val afterBrandGap = 28
        val afterHeadlineGap = 24
        val bottomPad = 56
        val cardHeight = brandBlockTop +
            brandRowHeight +
            afterBrandGap +
            headlineLayout.height +
            afterHeadlineGap +
            summaryLayout.height +
            bottomPad

        val bitmap = Bitmap.createBitmap(CARD_WIDTH, cardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(WHITE)

        // Hero
        if (hero != null && !hero.isRecycled) {
            val dst = Rect(0, 0, CARD_WIDTH, HERO_HEIGHT)
            val scale = maxOf(
                CARD_WIDTH.toFloat() / hero.width,
                HERO_HEIGHT.toFloat() / hero.height,
            )
            val scaledW = hero.width * scale
            val scaledH = hero.height * scale
            val left = (CARD_WIDTH - scaledW) / 2f
            val top = (HERO_HEIGHT - scaledH) / 2f
            canvas.save()
            canvas.clipRect(dst)
            canvas.drawBitmap(hero, null, RectF(left, top, left + scaledW, top + scaledH), null)
            canvas.restore()
        } else {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_TEAL }
            canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), HERO_HEIGHT.toFloat(), fill)
        }

        // Brand row: red square + toobrief
        var y = brandBlockTop.toFloat()
        val chipSize = 44f
        val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_TEAL }
        val chipRect = RectF(
            contentLeft.toFloat(),
            y,
            contentLeft + chipSize,
            y + chipSize,
        )
        canvas.drawRoundRect(chipRect, 8f, 8f, chipPaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = WHITE }
        val dotR = 3.5f
        val chipCx = chipRect.centerX()
        val chipCy = chipRect.centerY()
        val gap = 11f
        for (row in -1..1) {
            for (col in -1..1) {
                canvas.drawCircle(chipCx + col * gap, chipCy + row * gap, dotR, dotPaint)
            }
        }
        canvas.drawText(
            "toobrief",
            contentLeft + chipSize + 16f,
            y + chipSize - 10f,
            brandPaint,
        )

        y += brandRowHeight + afterBrandGap
        canvas.save()
        canvas.translate(contentLeft.toFloat(), y)
        headlineLayout.draw(canvas)
        canvas.restore()

        y += headlineLayout.height + afterHeadlineGap
        canvas.save()
        canvas.translate(contentLeft.toFloat(), y)
        summaryLayout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    private suspend fun downloadBitmap(url: String): Bitmap? {
        val safeUrl = SafeExternalUrl.sanitizeMedia(url) ?: return null
        val context = AndroidAppContext.application ?: return downloadViaHttp(safeUrl)
        return runCatching {
            val loader = ImageLoader.Builder(context).build()
            val request = ImageRequest.Builder(context)
                .data(safeUrl)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                result.image.toBitmap()
            } else {
                downloadViaHttp(safeUrl)
            }
        }.getOrElse { downloadViaHttp(safeUrl) }
    }

    private fun downloadViaHttp(url: String): Bitmap? =
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            connection.inputStream.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
}
