package vex.sonance.app.ui.lyricsvideo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.utils.ComposeToImage

data class LyricVideoRenderAssets(
  val coverBitmap: Bitmap?,
  val blurredBgBitmap: Bitmap?,
  val customBgBitmap: Bitmap?,
  val paletteColors: List<Int>,
  val typeface: Typeface,
)

object LyricVideoRenderer {

  suspend fun prepareAssets(
    context: Context,
    coverUrl: String?,
    customBgUri: String?,
    font: LyricVideoFont,
    fontWeight: LyricVideoFontWeight,
  ): LyricVideoRenderAssets =
    withContext(Dispatchers.IO) {
      val coverBitmap = loadSoftwareBitmap(context, coverUrl)
      val customBgBitmap =
        if (!customBgUri.isNullOrBlank()) loadSoftwareBitmap(context, customBgUri) else null
      val bgSource = customBgBitmap ?: coverBitmap

      val blurredBgBitmap =
        bgSource?.let { bmp ->
          runCatching { ComposeToImage.fastBlur(bmp, 0.25f, 26) }.getOrNull()
        }

      val paletteColors =
        bgSource
          ?.let { bmp ->
            runCatching {
                Palette.from(bmp)
                  .generate()
                  .swatches
                  .sortedByDescending { it.population }
                  .map { it.rgb }
                  .distinct()
                  .take(6)
              }
              .getOrDefault(emptyList())
          }
          .orEmpty()

      val typeface = resolveTypeface(context, font, fontWeight)

      LyricVideoRenderAssets(
        coverBitmap = coverBitmap,
        blurredBgBitmap = blurredBgBitmap,
        customBgBitmap = customBgBitmap,
        paletteColors = paletteColors,
        typeface = typeface,
      )
    }

  private suspend fun loadSoftwareBitmap(context: Context, data: String?): Bitmap? {
    if (data.isNullOrBlank()) return null
    return runCatching {
        val request = ImageRequest.Builder(context).data(data).allowHardware(false).build()
        context.imageLoader.execute(request).image?.toBitmap()
      }
      .getOrNull()
  }

  fun resolveTypeface(
    context: Context,
    font: LyricVideoFont,
    fontWeight: LyricVideoFontWeight = LyricVideoFontWeight.BOLD,
  ): Typeface {
    val base =
      when (font) {
        LyricVideoFont.SERIF -> Typeface.SERIF
        LyricVideoFont.MONOSPACE -> Typeface.MONOSPACE
        else ->
          font.fontResId?.let { resId ->
            runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
          } ?: Typeface.DEFAULT
      }
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      Typeface.create(base, fontWeight.weight, false)
    } else {
      val style =
        if (fontWeight.weight >= LyricVideoFontWeight.BOLD.weight) Typeface.BOLD
        else Typeface.NORMAL
      Typeface.create(base, style)
    }
  }

  fun drawFrame(
    canvas: Canvas,
    width: Int,
    height: Int,
    relativeTimeMs: Long,
    config: LyricVideoConfig,
    clip: LyricVideoClip,
    assets: LyricVideoRenderAssets,
  ) {
    if (width <= 0 || height <= 0) return
    val clampedTimeMs = relativeTimeMs.coerceIn(0L, clip.durationMs)
    val scale = min(width, height) / 1080f

    val isLightBg =
      config.backgroundStyle == LyricVideoBackgroundStyle.SOLID &&
        ColorUtils.calculateLuminance(config.backgroundColor) > 0.55

    val resolvedActiveColor =
      config.activeTextColorOverride ?: if (isLightBg) 0xFF111318.toInt() else 0xFFFFFFFF.toInt()
    val resolvedSecondaryColor =
      ColorUtils.setAlphaComponent(resolvedActiveColor, if (isLightBg) 160 else 172)

    drawOuterCanvasBackground(canvas, width, height, clampedTimeMs, clip.durationMs, config, assets)

    // Compute inner card bounds framing the card elegantly for Glass / Player Card / Lyric cards
    val cardRect =
      computeCardRect(width.toFloat(), height.toFloat(), config.aspectRatio, config.cardStyle)
    val cardRadius = if (config.cardStyle == LyricVideoCardStyle.PLAYER_CARD) 52f * scale else 44f * scale
    drawInnerCardContainer(canvas, cardRect, cardRadius, scale, config, assets)

    canvas.withClip(
      Path().apply { addRoundRect(cardRect, cardRadius, cardRadius, Path.Direction.CW) }
    ) {
      when (config.cardStyle) {
        LyricVideoCardStyle.FOCUS,
        LyricVideoCardStyle.LYRICS ->
          drawLyricCardContent(
            canvas = this,
            cardRect = cardRect,
            relativeTimeMs = clampedTimeMs,
            scale = scale,
            config = config,
            clip = clip,
            assets = assets,
            activeColor = resolvedActiveColor,
            secondaryColor = resolvedSecondaryColor,
          )

        LyricVideoCardStyle.PLAYER_CARD ->
          drawPlayerCardContent(
            canvas = this,
            cardRect = cardRect,
            relativeTimeMs = clampedTimeMs,
            scale = scale,
            config = config,
            clip = clip,
            assets = assets,
            activeColor = resolvedActiveColor,
            secondaryColor = resolvedSecondaryColor,
          )
      }
    }

    if (
      config.cardStyle == LyricVideoCardStyle.PLAYER_CARD &&
        width - cardRect.right >= 48f * scale
    ) {
      drawSideStudioAccents(
        canvas = canvas,
        cardRect = cardRect,
        relativeTimeMs = clampedTimeMs,
        scale = scale,
        tint = ColorUtils.setAlphaComponent(resolvedActiveColor, 155),
      )
    }
  }

  private fun computeCardRect(
    width: Float,
    height: Float,
    aspectRatio: LyricAspectRatio,
    cardStyle: LyricVideoCardStyle,
  ): RectF {
    if (cardStyle == LyricVideoCardStyle.PLAYER_CARD) {
      return when (aspectRatio) {
        LyricAspectRatio.PORTRAIT_9_16 -> {
          val cardW = width * 0.58f
          val cardH = min(height * 0.57f, cardW * 1.70f)
          val left = (width - cardW) * 0.5f
          val top = (height - cardH) * 0.5f
          RectF(left, top, left + cardW, top + cardH)
        }
        LyricAspectRatio.PORTRAIT_4_5 -> {
          val cardW = width * 0.56f
          val cardH = min(height * 0.77f, cardW * 1.70f)
          val left = (width - cardW) * 0.5f
          val top = (height - cardH) * 0.5f
          RectF(left, top, left + cardW, top + cardH)
        }
        LyricAspectRatio.SQUARE_1_1 -> {
          val cardW = width * 0.52f
          val cardH = min(height * 0.85f, cardW * 1.66f)
          val left = (width - cardW) * 0.5f
          val top = (height - cardH) * 0.5f
          RectF(left, top, left + cardW, top + cardH)
        }
        LyricAspectRatio.LANDSCAPE_16_9 -> {
          val cardW = width * 0.68f
          val cardH = min(height * 0.52f, cardW * 0.42f)
          val left = (width - cardW) * 0.5f
          val top = (height - cardH) * 0.5f
          RectF(left, top, left + cardW, top + cardH)
        }
      }
    }
    return when (aspectRatio) {
      LyricAspectRatio.PORTRAIT_9_16 -> {
        val marginX = width * 0.10f
        val marginY = height * 0.08f
        RectF(marginX, marginY, width - marginX, height - marginY)
      }
      LyricAspectRatio.PORTRAIT_4_5 -> {
        val marginX = width * 0.10f
        val marginY = height * 0.07f
        RectF(marginX, marginY, width - marginX, height - marginY)
      }
      LyricAspectRatio.SQUARE_1_1 -> {
        val marginX = width * 0.11f
        val marginY = height * 0.065f
        RectF(marginX, marginY, width - marginX, height - marginY)
      }
      LyricAspectRatio.LANDSCAPE_16_9 -> {
        val marginX = width * 0.08f
        val marginY = height * 0.10f
        RectF(marginX, marginY, width - marginX, height - marginY)
      }
    }
  }

  private fun drawOuterCanvasBackground(
    canvas: Canvas,
    width: Int,
    height: Int,
    relativeTimeMs: Long,
    durationMs: Long,
    config: LyricVideoConfig,
    assets: LyricVideoRenderAssets,
  ) {
    val wf = width.toFloat()
    val hf = height.toFloat()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val basePalette = assets.paletteColors.getOrNull(0) ?: config.backgroundColor
    val secondPalette =
      assets.paletteColors.getOrNull(1) ?: ColorUtils.blendARGB(basePalette, Color.BLACK, 0.45f)

    when (config.backgroundStyle) {
      LyricVideoBackgroundStyle.SOLID -> {
        paint.color = config.backgroundColor
        canvas.drawRect(0f, 0f, wf, hf, paint)
      }

      LyricVideoBackgroundStyle.GRADIENT -> {
        val topC = ColorUtils.blendARGB(basePalette, Color.WHITE, 0.14f)
        val botC = ColorUtils.blendARGB(secondPalette, Color.BLACK, 0.48f)
        paint.shader = LinearGradient(0f, 0f, wf * 0.3f, hf, topC, botC, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, wf, hf, paint)
      }

      LyricVideoBackgroundStyle.BLUR -> {
        paint.color = ColorUtils.blendARGB(basePalette, Color.BLACK, 0.35f)
        canvas.drawRect(0f, 0f, wf, hf, paint)
        val bgBmp = assets.blurredBgBitmap ?: assets.customBgBitmap ?: assets.coverBitmap
        if (bgBmp != null) {
          drawCenterCropBitmap(canvas, bgBmp, wf, hf, alpha = 255)
          paint.shader = null
          paint.color = 0x55000000
          canvas.drawRect(0f, 0f, wf, hf, paint)
        }
      }

      LyricVideoBackgroundStyle.GLASS -> {
        val phase =
          (relativeTimeMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()) * (2f * PI.toFloat())
        val topC = ColorUtils.blendARGB(basePalette, Color.BLACK, 0.46f)
        val midC = ColorUtils.blendARGB(secondPalette, Color.BLACK, 0.62f)
        val botC = ColorUtils.blendARGB(basePalette, 0xFF0A0D12.toInt(), 0.72f)
        paint.shader =
          LinearGradient(
            wf * (0.2f + 0.12f * sin(phase)),
            0f,
            wf * (0.8f - 0.12f * sin(phase)),
            hf,
            intArrayOf(topC, midC, botC),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
          )
        canvas.drawRect(0f, 0f, wf, hf, paint)
        val bgBmp = assets.blurredBgBitmap ?: assets.customBgBitmap
        if (bgBmp != null) {
          drawCenterCropBitmap(canvas, bgBmp, wf, hf, alpha = 72)
        }
      }
    }
  }

  private fun drawInnerCardContainer(
    canvas: Canvas,
    cardRect: RectF,
    radius: Float,
    scale: Float,
    config: LyricVideoConfig,
    assets: LyricVideoRenderAssets,
  ) {
    val primaryColor = assets.paletteColors.getOrNull(0) ?: config.backgroundColor
    val secondaryColor =
      assets.paletteColors.getOrNull(1) ?: ColorUtils.blendARGB(primaryColor, Color.BLACK, 0.35f)

    when (config.backgroundStyle) {
      LyricVideoBackgroundStyle.GLASS -> {
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          val cTop = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(primaryColor, Color.WHITE, 0.24f), 118)
          val cBot = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(secondaryColor, 0xFF1A2229.toInt(), 0.45f), 148)
          shader = LinearGradient(
            cardRect.left,
            cardRect.top,
            cardRect.right,
            cardRect.bottom,
            cTop,
            cBot,
            Shader.TileMode.CLAMP,
          )
        }
        canvas.drawRoundRect(cardRect, radius, radius, cardFill)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 2.2f * scale
          shader = LinearGradient(
            cardRect.left,
            cardRect.top,
            cardRect.right,
            cardRect.bottom,
            0x66FFFFFF,
            0x1EFFFFFF,
            Shader.TileMode.CLAMP,
          )
        }
        canvas.drawRoundRect(cardRect, radius, radius, borderPaint)
      }

      LyricVideoBackgroundStyle.GRADIENT -> {
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          val cTop = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(primaryColor, Color.WHITE, 0.20f), 196)
          val cBot = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(secondaryColor, Color.BLACK, 0.22f), 210)
          shader = LinearGradient(
            cardRect.left,
            cardRect.top,
            cardRect.left,
            cardRect.bottom,
            cTop,
            cBot,
            Shader.TileMode.CLAMP,
          )
        }
        canvas.drawRoundRect(cardRect, radius, radius, cardFill)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 1.6f * scale
          color = 0x2EFFFFFF
        }
        canvas.drawRoundRect(cardRect, radius, radius, borderPaint)
      }

      LyricVideoBackgroundStyle.BLUR -> {
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = ColorUtils.setAlphaComponent(0xFF14181E.toInt(), 110)
        }
        canvas.drawRoundRect(cardRect, radius, radius, cardFill)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 1.6f * scale
          color = 0x33FFFFFF
        }
        canvas.drawRoundRect(cardRect, radius, radius, borderPaint)
      }

      LyricVideoBackgroundStyle.SOLID -> {
        val tint =
          ColorUtils.blendARGB(
            config.backgroundColor,
            if (ColorUtils.calculateLuminance(config.backgroundColor) > 0.5) Color.BLACK else Color.WHITE,
            0.08f,
          )
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint }
        canvas.drawRoundRect(cardRect, radius, radius, cardFill)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 1.5f * scale
          color =
            if (ColorUtils.calculateLuminance(config.backgroundColor) > 0.55) 0x22000000
            else 0x22FFFFFF
        }
        canvas.drawRoundRect(cardRect, radius, radius, borderPaint)
      }
    }
  }

  private fun drawLyricCardContent(
    canvas: Canvas,
    cardRect: RectF,
    relativeTimeMs: Long,
    scale: Float,
    config: LyricVideoConfig,
    clip: LyricVideoClip,
    assets: LyricVideoRenderAssets,
    activeColor: Int,
    secondaryColor: Int,
  ) {
    val pad = 44f * scale
    val contentLeft = cardRect.left + pad
    val contentWidth = (cardRect.width() - pad * 2f).coerceAtLeast(80f).roundToInt()

    // Compact track header inside top-left
    val headerBottom =
      drawCompactHeader(
        canvas = canvas,
        left = contentLeft,
        top = cardRect.top + pad,
        contentWidth = contentWidth,
        scale = scale,
        clip = clip,
        assets = assets,
        activeColor = activeColor,
        secondaryColor = secondaryColor,
      )

    var lyricsTop = headerBottom + 26f * scale
    if (config.cardStyle == LyricVideoCardStyle.LYRICS) {
      val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(activeColor, 95)
        strokeWidth = 2.4f * scale
        strokeCap = Paint.Cap.ROUND
      }
      canvas.drawLine(
        contentLeft,
        lyricsTop,
        contentLeft + contentWidth * 0.28f,
        lyricsTop,
        rulePaint,
      )
      lyricsTop += 18f * scale
      drawQuoteMark(canvas, contentLeft, lyricsTop, scale, activeColor)
      lyricsTop += 54f * scale
    }

    val footerReserve = if (config.showWatermark) 74f * scale else 28f * scale
    val lyricsBottom = (cardRect.bottom - footerReserve).coerceAtLeast(lyricsTop + 80f * scale)

    val activeGap = clip.instrumentalGaps.firstOrNull { relativeTimeMs in it.startMs..it.endMs }
    if (activeGap != null) {
      drawInstrumentalPulse(
        canvas = canvas,
        centerX = cardRect.centerX(),
        centerY = (lyricsTop + lyricsBottom) * 0.5f,
        relativeTimeMs = relativeTimeMs,
        scale = scale,
        activeColor = activeColor,
      )
    } else if (clip.lines.isNotEmpty()) {
      drawStackedLyrics(
        canvas = canvas,
        left = contentLeft,
        contentWidth = contentWidth,
        stageTop = lyricsTop,
        stageBottom = lyricsBottom,
        relativeTimeMs = relativeTimeMs,
        scale = scale,
        config = config,
        clip = clip,
        assets = assets,
        activeColor = activeColor,
        secondaryColor = secondaryColor,
        applyDepthBlur = config.cardStyle == LyricVideoCardStyle.FOCUS,
      )
    }

    if (config.showWatermark) {
      drawBrandBadge(
        canvas = canvas,
        left = contentLeft,
        centerY = cardRect.bottom - 38f * scale,
        scale = scale,
        tint = activeColor,
        centered = false,
        withPill = false,
      )
    }
  }

  private fun drawCompactHeader(
    canvas: Canvas,
    left: Float,
    top: Float,
    contentWidth: Int,
    scale: Float,
    clip: LyricVideoClip,
    assets: LyricVideoRenderAssets,
    activeColor: Int,
    secondaryColor: Int,
  ): Float {
    val artSize = 72f * scale
    val artRect = RectF(left, top, left + artSize, top + artSize)
    if (assets.coverBitmap != null) {
      val path = Path().apply { addRoundRect(artRect, 12f * scale, 12f * scale, Path.Direction.CW) }
      canvas.withClip(path) {
        drawBitmap(
          assets.coverBitmap,
          null,
          artRect,
          Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )
      }
    } else {
      val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(activeColor, 36)
      }
      canvas.drawRoundRect(artRect, 12f * scale, 12f * scale, ph)
    }

    val textX = left + artSize + 18f * scale
    val textW = (contentWidth - artSize - 18f * scale).coerceAtLeast(40f).roundToInt()

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = activeColor
      textSize = 27f * scale
      typeface = Typeface.create(assets.typeface, Typeface.BOLD)
    }
    val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = secondaryColor
      textSize = 22f * scale
      typeface = assets.typeface
    }

    val titleLayout =
      StaticLayout.Builder.obtain(clip.songTitle, 0, clip.songTitle.length, titlePaint, textW)
        .setMaxLines(1)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
    val artistLayout =
      StaticLayout.Builder.obtain(clip.artistName, 0, clip.artistName.length, artistPaint, textW)
        .setMaxLines(1)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()

    val totalH = titleLayout.height + 2f * scale + artistLayout.height
    val textY = top + (artSize - totalH) * 0.5f
    canvas.withTranslation(textX, textY) { titleLayout.draw(this) }
    canvas.withTranslation(textX, textY + titleLayout.height + 2f * scale) {
      artistLayout.draw(this)
    }

    return top + artSize
  }

  internal data class ActiveLyricSelection(
    val primaryIdx: Int,
    val coActiveIndices: List<Int> = emptyList(),
  )

  internal fun resolveActiveLyricSelection(
    lines: List<LyricVideoLine>,
    relativeTimeMs: Long,
  ): ActiveLyricSelection? {
    val nonBlankIndices = lines.indices.filter { lines[it].text.isNotBlank() }
    if (nonBlankIndices.isEmpty()) return null

    val started = nonBlankIndices.filter { lines[it].startMs <= relativeTimeMs }
    if (started.isEmpty()) {
      return ActiveLyricSelection(primaryIdx = nonBlankIndices.first())
    }

    val lastStarted = started.last()
    var primaryIdx =
      started.lastOrNull { !lines[it].isBackground } ?: lastStarted

    // If an earlier non-background line shares the exact same startMs, keep the earliest
    // as primary and treat the simultaneous followers as co-active so none get skipped.
    while (true) {
      val prevPos = started.indexOf(primaryIdx) - 1
      if (prevPos < 0) break
      val prevIdx = started[prevPos]
      val prevLine = lines[prevIdx]
      val currLine = lines[primaryIdx]
      if (prevLine.isBackground) break
      val sameStart = prevLine.startMs == currLine.startMs
      val prevWordsEndMs =
        prevLine.words?.takeIf { it.isNotEmpty() }?.maxOf { (it.endTime * 1000.0).toLong() }
      val untaggedOverlap =
        currLine.startMs - prevLine.startMs < 350L &&
          prevWordsEndMs != null &&
          prevWordsEndMs - currLine.startMs > 700L
      if (sameStart || untaggedOverlap) {
        primaryIdx = prevIdx
      } else {
        break
      }
    }

    val primaryLine = lines[primaryIdx]
    val primaryWordsEndMs =
      primaryLine.words?.takeIf { it.isNotEmpty() }?.maxOf { (it.endTime * 1000.0).toLong() }

    val trailingStarted = started.filter { it > primaryIdx }
    if (trailingStarted.isNotEmpty()) {
      // Only let a later background line take over as primary if it started after the lead line
      // finished singing; otherwise keep lead as primary and show active background lines below it.
      val sequentialBgTakeover =
        trailingStarted.lastOrNull { idx ->
          val line = lines[idx]
          if (!line.isBackground) {
            false
          } else if (primaryWordsEndMs != null) {
            line.startMs >= primaryWordsEndMs - 150L
          } else {
            line.startMs - primaryLine.startMs >= 600L
          }
        }
      if (sequentialBgTakeover != null && sequentialBgTakeover == lastStarted) {
        return ActiveLyricSelection(primaryIdx = sequentialBgTakeover)
      }
    }

    val coActive =
      trailingStarted.filter { idx ->
        val line = lines[idx]
        val lineEnd =
          max(
            line.endMs,
            line.words?.takeIf { it.isNotEmpty() }?.maxOf { (it.endTime * 1000.0).toLong() } ?: line.endMs,
          )
        relativeTimeMs < lineEnd || line.startMs == primaryLine.startMs
      }
    return ActiveLyricSelection(primaryIdx = primaryIdx, coActiveIndices = coActive)
  }

  private fun drawStackedLyrics(
    canvas: Canvas,
    left: Float,
    contentWidth: Int,
    stageTop: Float,
    stageBottom: Float,
    relativeTimeMs: Long,
    scale: Float,
    config: LyricVideoConfig,
    clip: LyricVideoClip,
    assets: LyricVideoRenderAssets,
    activeColor: Int,
    secondaryColor: Int,
    applyDepthBlur: Boolean,
  ) {
    val selection = resolveActiveLyricSelection(clip.lines, relativeTimeMs) ?: return
    val activeIdx = selection.primaryIdx
    val coActiveSet = selection.coActiveIndices.toSet()
    val layoutAlign =
      when (config.textAlign) {
        LyricTextAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
        LyricTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
        LyricTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
      }

    val baseTextSize =
      when (config.aspectRatio) {
        LyricAspectRatio.PORTRAIT_9_16 -> 48f
        LyricAspectRatio.PORTRAIT_4_5 -> 44f
        LyricAspectRatio.SQUARE_1_1 -> 38f
        LyricAspectRatio.LANDSCAPE_16_9 -> 36f
      } * scale * config.textScale.multiplier

    val activeLine = clip.lines[activeIdx]
    val transitionMs = 340f
    val elapsedInLine = (relativeTimeMs - activeLine.startMs).coerceAtLeast(0L)
    val eased =
      if (activeIdx > 0 && elapsedInLine < transitionMs.toLong()) {
        val t = (elapsedInLine / transitionMs).coerceIn(0f, 1f)
        1f - (1f - t) * (1f - t) * (1f - t)
      } else {
        1f
      }

    val activeAlpha = (145 + (110 * eased)).roundToInt().coerceIn(0, 255)
    val baseActivePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = ColorUtils.setAlphaComponent(activeColor, activeAlpha)
      textSize = baseTextSize
      typeface = assets.typeface
      if (applyDepthBlur && eased < 0.99f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val blurPx = ((1f - eased) * 3.2f * scale)
        if (blurPx >= 0.4f) {
          maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        }
      }
    }
    val progressChar = computeKaraokeProgressChar(activeLine, relativeTimeMs)
    val activeSeq =
      buildKaraokeSpannable(
        line = activeLine,
        relativeTimeMs = relativeTimeMs,
        activeColor = ColorUtils.setAlphaComponent(activeColor, activeAlpha),
        inactiveColor = ColorUtils.setAlphaComponent(activeColor, (136 * activeAlpha / 255f).roundToInt()),
      )
    val (activeLayout, activePanX) =
      buildSingleLineLyricLayout(
        source = activeSeq,
        rawText = activeLine.text,
        paint = baseActivePaint,
        contentWidth = contentWidth,
        preferredAlign = layoutAlign,
        progressChar = progressChar,
        minScaleRatio = 0.62f,
      )

    val coActiveLayouts =
      selection.coActiveIndices.map { coIdx ->
        val coLine = clip.lines[coIdx]
        val coElapsed = (relativeTimeMs - coLine.startMs).coerceAtLeast(0L)
        val coEased =
          if (coElapsed < 240L) {
            val t = (coElapsed / 240f).coerceIn(0f, 1f)
            1f - (1f - t) * (1f - t) * (1f - t)
          } else {
            1f
          }
        val coAlpha = ((if (coLine.isBackground) 215 else 240) * coEased).roundToInt().coerceIn(0, 255)
        val coPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = ColorUtils.setAlphaComponent(activeColor, coAlpha)
          textSize = baseTextSize * (if (coLine.isBackground) 0.74f else 0.86f)
          typeface =
            if (coLine.isBackground) Typeface.create(assets.typeface, Typeface.ITALIC)
            else assets.typeface
        }
        val coProgress = computeKaraokeProgressChar(coLine, relativeTimeMs)
        val coSeq =
          buildKaraokeSpannable(
            line = coLine,
            relativeTimeMs = relativeTimeMs,
            activeColor = ColorUtils.setAlphaComponent(activeColor, coAlpha),
            inactiveColor = ColorUtils.setAlphaComponent(activeColor, (124 * coAlpha / 255f).roundToInt()),
          )
        buildSingleLineLyricLayout(
          source = coSeq,
          rawText = coLine.text,
          paint = coPaint,
          contentWidth = contentWidth,
          preferredAlign = layoutAlign,
          progressChar = coProgress,
          minScaleRatio = 0.65f,
        )
      }

    val subLayouts = mutableListOf<StaticLayout>()
    if (config.showRomanization && !activeLine.romanizedText.isNullOrBlank()) {
      val romPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(secondaryColor, (Color.alpha(secondaryColor) * eased).roundToInt())
        textSize = baseTextSize * 0.52f
        typeface = Typeface.create(assets.typeface, Typeface.ITALIC)
      }
      val rom = activeLine.romanizedText
      subLayouts.add(
        StaticLayout.Builder.obtain(rom, 0, rom.length, romPaint, contentWidth)
          .setAlignment(layoutAlign)
          .build()
      )
    }
    if (config.showTranslation && !activeLine.translatedText.isNullOrBlank()) {
      val transPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(secondaryColor, (Color.alpha(secondaryColor) * eased).roundToInt())
        textSize = baseTextSize * 0.55f
        typeface = assets.typeface
      }
      val tr = activeLine.translatedText
      subLayouts.add(
        StaticLayout.Builder.obtain(tr, 0, tr.length, transPaint, contentWidth)
          .setAlignment(layoutAlign)
          .build()
      )
    }

    val coHeight =
      if (coActiveLayouts.isEmpty()) 0f
      else coActiveLayouts.sumOf { it.first.height } + (8f * scale * coActiveLayouts.size)
    val subHeight =
      if (subLayouts.isEmpty()) 0f else subLayouts.sumOf { it.height } + (10f * scale * subLayouts.size)
    val activeBlockH = activeLayout.height + coHeight + subHeight
    val activeTop = stageTop + ((stageBottom - stageTop - activeBlockH) * 0.46f)
    val slideDistance = (activeLayout.height + 24f * scale).coerceAtMost(104f * scale)
    val slideOffsetY = (1f - eased) * slideDistance

    val stageClip =
      RectF(
        left - 8f * scale,
        stageTop - 4f * scale,
        left + contentWidth + 8f * scale,
        stageBottom + 4f * scale,
      )
    canvas.withClip(stageClip) {
      canvas.withTranslation(0f, slideOffsetY) {
        // Draw surrounding lines above activeIdx (d = 1, 2)
        var upCursorY = activeTop - 22f * scale
        var upIdx = activeIdx - 1
        var upDrawn = 0
        while (upIdx >= 0 && upDrawn < 2) {
          val text = clip.lines[upIdx].text
          if (text.isNotBlank() && upIdx !in coActiveSet) {
            val dist = upDrawn + 1
            val paint =
              createContextLinePaint(
                typeface = assets.typeface,
                baseTextSize = baseTextSize,
                scale = scale,
                activeColor = activeColor,
                distance = dist,
                applyDepthBlur = applyDepthBlur,
                transitionProgress = eased,
                isJustPassed = (dist == 1),
              )
            val layout = buildContextSingleLineLayout(text, paint, contentWidth, layoutAlign)
            val y = upCursorY - layout.height
            if (y < stageTop - slideDistance - 8f * scale) break
            canvas.withClip(left, y, left + contentWidth, y + layout.height) {
              canvas.withTranslation(left, y) { layout.draw(this) }
            }
            upCursorY = y - 18f * scale
            upDrawn++
          }
          upIdx--
        }

        // Draw active line (strictly single-line, auto-fit + smooth horizontal pan if ultra-long)
        canvas.withClip(left, activeTop - 4f * scale, left + contentWidth, activeTop + activeLayout.height + 4f * scale) {
          canvas.withTranslation(left + activePanX, activeTop) { activeLayout.draw(this) }
        }
        var coY = activeTop + activeLayout.height + 8f * scale
        for ((coLayout, coPanX) in coActiveLayouts) {
          canvas.withClip(left, coY - 2f * scale, left + contentWidth, coY + coLayout.height + 2f * scale) {
            canvas.withTranslation(left + coPanX, coY) { coLayout.draw(this) }
          }
          coY += coLayout.height + 8f * scale
        }
        var subY = activeTop + activeLayout.height + coHeight + 10f * scale
        for (sub in subLayouts) {
          canvas.withTranslation(left, subY) { sub.draw(this) }
          subY += sub.height + 8f * scale
        }

        // Draw surrounding lines below activeIdx (d = 1, 2, 3)
        var downCursorY = activeTop + activeBlockH + 22f * scale
        var downIdx = activeIdx + 1
        var downDrawn = 0
        while (downIdx < clip.lines.size && downDrawn < 3) {
          val text = clip.lines[downIdx].text
          if (text.isNotBlank() && downIdx !in coActiveSet) {
            val dist = downDrawn + 1
            val paint =
              createContextLinePaint(
                typeface = assets.typeface,
                baseTextSize = baseTextSize,
                scale = scale,
                activeColor = activeColor,
                distance = dist,
                applyDepthBlur = applyDepthBlur,
                transitionProgress = eased,
                isEnteringBottom = (dist == 3),
              )
            val layout = buildContextSingleLineLayout(text, paint, contentWidth, layoutAlign)
            if (downCursorY + layout.height > stageBottom + slideDistance + 8f * scale) break
            canvas.withClip(left, downCursorY, left + contentWidth, downCursorY + layout.height) {
              canvas.withTranslation(left, downCursorY) { layout.draw(this) }
            }
            downCursorY += layout.height + 18f * scale
            downDrawn++
          }
          downIdx++
        }
      }
    }
  }

  private fun createContextLinePaint(
    typeface: Typeface,
    baseTextSize: Float,
    scale: Float,
    activeColor: Int,
    distance: Int,
    applyDepthBlur: Boolean,
    transitionProgress: Float = 1f,
    isJustPassed: Boolean = false,
    isEnteringBottom: Boolean = false,
  ): TextPaint {
    val baseAlpha =
      when (distance) {
        1 -> if (isJustPassed) (255 - (123 * transitionProgress)).roundToInt() else 132
        2 -> 76
        else -> if (isEnteringBottom) (44 * transitionProgress).roundToInt() else 44
      }
    return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = ColorUtils.setAlphaComponent(activeColor, baseAlpha.coerceIn(0, 255))
      textSize = baseTextSize * 0.88f
      this.typeface = typeface
      if (applyDepthBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val blurScale = if (isJustPassed) transitionProgress else 1f
        val blurPx = (distance * 3.4f * scale * blurScale)
        if (blurPx >= 0.4f) {
          maskFilter = BlurMaskFilter(blurPx.coerceIn(0.4f, 11f), BlurMaskFilter.Blur.NORMAL)
        }
      }
    }
  }

  private fun drawPlayerCardContent(
    canvas: Canvas,
    cardRect: RectF,
    relativeTimeMs: Long,
    scale: Float,
    config: LyricVideoConfig,
    clip: LyricVideoClip,
    assets: LyricVideoRenderAssets,
    activeColor: Int,
    secondaryColor: Int,
  ) {
    val pad =
      when (config.aspectRatio) {
        LyricAspectRatio.PORTRAIT_9_16 -> 32f
        LyricAspectRatio.PORTRAIT_4_5 -> 30f
        LyricAspectRatio.SQUARE_1_1 -> 28f
        LyricAspectRatio.LANDSCAPE_16_9 -> 32f
      } * scale
    val isLandscape = config.aspectRatio == LyricAspectRatio.LANDSCAPE_16_9

    val selection = resolveActiveLyricSelection(clip.lines, relativeTimeMs)
    val activeIdx = selection?.primaryIdx ?: 0
    val activeLine = selection?.let { clip.lines.getOrNull(it.primaryIdx) }
    val textScaleFactor = config.textScale.multiplier.coerceIn(0.92f, 1.14f)

    if (isLandscape) {
      val artSize = (cardRect.height() - pad * 2f).coerceAtLeast(80f)
      val artRect = RectF(cardRect.left + pad, cardRect.top + pad, cardRect.left + pad + artSize, cardRect.top + pad + artSize)
      drawAlbumArtSquare(canvas, artRect, 24f * scale, assets.coverBitmap, activeColor, scale)

      val rightLeft = artRect.right + 34f * scale
      val rightWidth = (cardRect.right - pad - rightLeft).coerceAtLeast(100f).roundToInt()
      drawPlayerMetadataAndControls(
        canvas = canvas,
        left = rightLeft,
        top = artRect.top + 8f * scale,
        bottom = artRect.bottom - 8f * scale,
        contentWidth = rightWidth,
        relativeTimeMs = relativeTimeMs,
        scale = scale,
        clip = clip,
        activeIdx = activeIdx,
        activeLine = activeLine,
        assets = assets,
        activeColor = activeColor,
        secondaryColor = secondaryColor,
        showWatermark = config.showWatermark,
        scrubberStyle = config.scrubberStyle,
        compact = false,
        textScaleFactor = textScaleFactor,
      )
      return
    }

    val compact = config.aspectRatio == LyricAspectRatio.SQUARE_1_1
    val contentLeft = cardRect.left + pad
    val contentWidth = (cardRect.width() - pad * 2f).coerceAtLeast(100f).roundToInt()
    val footerReserve = (if (compact) 335f else 380f) * scale
    val maxArtHeight = (cardRect.height() - pad - footerReserve).coerceAtLeast(120f)
    val artSize = min(contentWidth.toFloat(), maxArtHeight)
    val artLeft = cardRect.centerX() - artSize * 0.5f
    val artRect = RectF(artLeft, cardRect.top + pad, artLeft + artSize, cardRect.top + pad + artSize)
    drawAlbumArtSquare(canvas, artRect, 18f * scale, assets.coverBitmap, activeColor, scale)

    drawPlayerMetadataAndControls(
      canvas = canvas,
      left = contentLeft,
      top = artRect.bottom + (if (compact) 18f else 22f) * scale,
      bottom = cardRect.bottom - (if (compact) 18f else 22f) * scale,
      contentWidth = contentWidth,
      relativeTimeMs = relativeTimeMs,
      scale = scale,
      clip = clip,
      activeIdx = activeIdx,
      activeLine = activeLine,
      assets = assets,
      activeColor = activeColor,
      secondaryColor = secondaryColor,
      showWatermark = config.showWatermark,
      scrubberStyle = config.scrubberStyle,
      compact = compact,
      textScaleFactor = textScaleFactor,
    )
  }

  private fun drawAlbumArtSquare(
    canvas: Canvas,
    artRect: RectF,
    radius: Float,
    coverBitmap: Bitmap?,
    fallbackTint: Int,
    scale: Float,
  ) {
    if (coverBitmap != null) {
      val path = Path().apply { addRoundRect(artRect, radius, radius, Path.Direction.CW) }
      canvas.withClip(path) {
        drawCenterCropBitmapInRect(this, coverBitmap, artRect)
      }
      val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * scale
        color = 0x38FFFFFF
      }
      canvas.drawRoundRect(artRect, radius, radius, rimPaint)
    } else {
      val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(fallbackTint, 40)
      }
      canvas.drawRoundRect(artRect, radius, radius, paint)
    }
  }

  private fun drawPlayerMetadataAndControls(
    canvas: Canvas,
    left: Float,
    top: Float,
    bottom: Float,
    contentWidth: Int,
    relativeTimeMs: Long,
    scale: Float,
    clip: LyricVideoClip,
    activeIdx: Int,
    activeLine: LyricVideoLine?,
    assets: LyricVideoRenderAssets,
    activeColor: Int,
    secondaryColor: Int,
    showWatermark: Boolean,
    scrubberStyle: LyricScrubberStyle = LyricScrubberStyle.LINE,
    compact: Boolean,
    textScaleFactor: Float = 1f,
  ) {
    val waveformWidth = 44f * scale
    val titleW = (contentWidth - waveformWidth - 12f * scale).coerceAtLeast(60f).roundToInt()

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = activeColor
      textSize = (if (compact) 31f else 34f) * scale
      typeface = Typeface.create(assets.typeface, Typeface.BOLD)
    }
    val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = secondaryColor
      textSize = (if (compact) 23f else 25f) * scale
      typeface = assets.typeface
    }
    val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = activeColor
      textSize = (if (compact) 27f else 30f) * scale * textScaleFactor
      typeface = Typeface.create(assets.typeface, Typeface.BOLD)
    }

    val titleLayout =
      StaticLayout.Builder.obtain(clip.songTitle, 0, clip.songTitle.length, titlePaint, titleW)
        .setMaxLines(1)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
    val artistLayout =
      StaticLayout.Builder.obtain(clip.artistName, 0, clip.artistName.length, artistPaint, titleW)
        .setMaxLines(1)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()

    canvas.withTranslation(left, top) { titleLayout.draw(this) }
    canvas.withTranslation(left, top + titleLayout.height + 2f * scale) {
      artistLayout.draw(this)
    }

    // Mini 5-bar waveform indicator on right of title block
    drawMiniWaveform(
      canvas = canvas,
      rightX = left + contentWidth,
      centerY = top + titleLayout.height,
      relativeTimeMs = relativeTimeMs,
      scale = scale,
      color = activeColor,
    )

    var cursorY = top + titleLayout.height + artistLayout.height + 16f * scale

    if (activeLine != null && activeLine.text.isNotBlank()) {
      val transitionMs = 260f
      val elapsedInLine = (relativeTimeMs - activeLine.startMs).coerceAtLeast(0L)
      val eased =
        if (activeIdx > 0 && elapsedInLine < transitionMs.toLong()) {
          val t = (elapsedInLine / transitionMs).coerceIn(0f, 1f)
          1f - (1f - t) * (1f - t) * (1f - t)
        } else {
          1f
        }
      val fadeFraction = 0.25f + 0.75f * eased
      val progressChar = computeKaraokeProgressChar(activeLine, relativeTimeMs)
      val highlighted =
        buildKaraokeSpannable(
          line = activeLine,
          relativeTimeMs = relativeTimeMs,
          activeColor = ColorUtils.setAlphaComponent(activeColor, (255 * fadeFraction).roundToInt()),
          inactiveColor = ColorUtils.setAlphaComponent(activeColor, (138 * fadeFraction).roundToInt()),
        )
      val (lyricLayout, panX) =
        buildSingleLineLyricLayout(
          source = highlighted,
          rawText = activeLine.text,
          paint = lyricPaint,
          contentWidth = contentWidth,
          preferredAlign = Layout.Alignment.ALIGN_NORMAL,
          progressChar = progressChar,
          minScaleRatio = 0.68f,
        )
      val clipRect =
        RectF(
          left,
          cursorY - 8f * scale,
          left + contentWidth,
          cursorY + lyricLayout.height + 4f * scale,
        )
      val slideY = (1f - eased) * 14f * scale
      canvas.withClip(clipRect) {
        canvas.withTranslation(left + panX, cursorY + slideY) { lyricLayout.draw(this) }
      }
      cursorY += lyricLayout.height + 18f * scale
    }

    // Honest progress scrubber bar + elapsed / remaining timestamps
    val totalSongMs = clip.songDurationMs.takeIf { it > 0L } ?: clip.durationMs
    val songElapsedMs = (clip.startMs + relativeTimeMs).coerceIn(0L, totalSongMs)
    val fraction = (songElapsedMs.toFloat() / totalSongMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = ColorUtils.setAlphaComponent(activeColor, 65)
      strokeCap = Paint.Cap.ROUND
      strokeWidth = 5f * scale
    }
    val activeTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = activeColor
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
      strokeWidth = 5f * scale
    }
    val barY = cursorY + 8f * scale
    val barRight = left + contentWidth
    val fillX = left + contentWidth * fraction

    when (scrubberStyle) {
      LyricScrubberStyle.LINE -> {
        canvas.drawLine(left, barY, barRight, barY, trackPaint)
        canvas.drawLine(left, barY, fillX, barY, activeTrackPaint)
        canvas.drawCircle(
          fillX,
          barY,
          5.5f * scale,
          Paint(Paint.ANTI_ALIAS_FLAG).apply { color = activeColor },
        )
      }

      LyricScrubberStyle.WAVE -> {
        canvas.drawLine(fillX, barY, barRight, barY, trackPaint)
        val spanX = fillX - left
        if (spanX > 2f * scale) {
          val wavePath = Path()
          val step = (2.5f * scale).coerceAtLeast(1f)
          val waveLen = 32f * scale
          val maxAmp = 5.0f * scale
          val phase = (relativeTimeMs / 150.0).toFloat()
          var x = 0f
          var firstPoint = true
          while (x <= spanX) {
            val distFromEnd = spanX - x
            val endTaper = (distFromEnd / (10f * scale)).coerceIn(0f, 1f)
            val startTaper = (x / (6f * scale)).coerceIn(0f, 1f)
            val amp = maxAmp * min(endTaper, startTaper)
            val y = barY + amp * sin(((x / waveLen) * (2f * PI.toFloat())) - phase)
            if (firstPoint) {
              wavePath.moveTo(left + x, y)
              firstPoint = false
            } else {
              wavePath.lineTo(left + x, y)
            }
            if (x == spanX) break
            x = min(spanX, x + step)
          }
          canvas.drawPath(wavePath, activeTrackPaint)
        }
        val thumbW = 4.2f * scale
        val thumbHalfH = 7f * scale
        canvas.drawRoundRect(
          RectF(fillX - thumbW * 0.5f, barY - thumbHalfH, fillX + thumbW * 0.5f, barY + thumbHalfH),
          thumbW * 0.5f,
          thumbW * 0.5f,
          Paint(Paint.ANTI_ALIAS_FLAG).apply { color = activeColor },
        )
      }
    }

    val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = secondaryColor
      textSize = 20f * scale
      typeface = Typeface.MONOSPACE
    }
    val elapsedLabel = formatTimeMmSs(songElapsedMs)
    val remainLabel = "-${formatTimeMmSs((totalSongMs - songElapsedMs).coerceAtLeast(0L))}"
    val timeY = barY + 24f * scale
    canvas.drawText(elapsedLabel, left, timeY, timePaint)
    timePaint.textAlign = Paint.Align.RIGHT
    canvas.drawText(remainLabel, barRight, timeY, timePaint)

    // Minimalist transport icons centered symmetrically between scrubber timestamps and brand badge
    val watermarkY = bottom - 20f * scale
    val topGapAnchor = timeY + 6f * scale
    val bottomGapAnchor = if (showWatermark) watermarkY - 22f * scale else bottom - 12f * scale
    val transportY =
      ((topGapAnchor + bottomGapAnchor) * 0.5f).coerceAtLeast(topGapAnchor + 18f * scale)
    drawTransportControls(canvas, left + contentWidth * 0.5f, transportY, scale, activeColor)

    if (showWatermark) {
      drawBrandBadge(
        canvas = canvas,
        left = left + contentWidth * 0.5f,
        centerY = watermarkY,
        scale = scale,
        tint = activeColor,
        centered = true,
        withPill = true,
      )
    }
  }

  private fun drawTransportControls(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    scale: Float,
    color: Int,
  ) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    // Center pause bars (||)
    val barW = 10f * scale
    val barH = 30f * scale
    val barGap = 10f * scale
    canvas.drawRoundRect(
      RectF(cx - barGap * 0.5f - barW, cy - barH * 0.5f, cx - barGap * 0.5f, cy + barH * 0.5f),
      4f * scale,
      4f * scale,
      paint,
    )
    canvas.drawRoundRect(
      RectF(cx + barGap * 0.5f, cy - barH * 0.5f, cx + barGap * 0.5f + barW, cy + barH * 0.5f),
      4f * scale,
      4f * scale,
      paint,
    )

    // Left rewind (<<) & right forward (>>) triangles
    val offset = 84f * scale
    val triW = 18f * scale
    val triH = 18f * scale
    for (i in 0..1) {
      val rx = cx - offset + i * (triW * 0.85f)
      val revPath = Path().apply {
        moveTo(rx - triW * 0.5f, cy)
        lineTo(rx + triW * 0.5f, cy - triH * 0.55f)
        lineTo(rx + triW * 0.5f, cy + triH * 0.55f)
        close()
      }
      canvas.drawPath(revPath, paint)

      val fx = cx + offset - i * (triW * 0.85f)
      val fwdPath = Path().apply {
        moveTo(fx + triW * 0.5f, cy)
        lineTo(fx - triW * 0.5f, cy - triH * 0.55f)
        lineTo(fx - triW * 0.5f, cy + triH * 0.55f)
        close()
      }
      canvas.drawPath(fwdPath, paint)
    }
  }

  private fun drawMiniWaveform(
    canvas: Canvas,
    rightX: Float,
    centerY: Float,
    relativeTimeMs: Long,
    scale: Float,
    color: Int,
  ) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.color = ColorUtils.setAlphaComponent(color, 210)
    }
    val w = 3.2f * scale
    val gap = 6f * scale
    for (i in 0..4) {
      val wave = sin((relativeTimeMs / 160.0) + i * 1.1).toFloat() * 0.5f + 0.5f
      val h = (8f + 18f * wave) * scale
      val cx = rightX - (4 - i) * gap
      canvas.drawRoundRect(
        RectF(cx - w * 0.5f, centerY - h * 0.5f, cx + w * 0.5f, centerY + h * 0.5f),
        w * 0.5f,
        w * 0.5f,
        paint,
      )
    }
  }

  private fun drawSideStudioAccents(
    canvas: Canvas,
    cardRect: RectF,
    relativeTimeMs: Long,
    scale: Float,
    tint: Int,
  ) {
    val cx = cardRect.right + 28f * scale
    val centerY = cardRect.top + cardRect.height() * 0.48f
    val spacing = 36f * scale

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = tint
      style = Paint.Style.STROKE
      strokeWidth = 1.9f * scale
      strokeCap = Paint.Cap.ROUND
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = tint
      style = Paint.Style.FILL
    }

    // 1. Minimalist rotating vinyl disc glyph
    val vinylY = centerY - spacing
    val vinylR = 9f * scale
    canvas.drawCircle(cx, vinylY, vinylR, strokePaint)
    val startAngle = (relativeTimeMs / 18f) % 360f
    val groovePaint = Paint(strokePaint).apply { strokeWidth = 1.4f * scale }
    canvas.drawArc(
      RectF(cx - 5f * scale, vinylY - 5f * scale, cx + 5f * scale, vinylY + 5f * scale),
      startAngle,
      115f,
      false,
      groovePaint,
    )
    canvas.drawCircle(cx, vinylY, 1.9f * scale, fillPaint)

    // 2. Subtle animated 3-bar studio acoustic pulse
    val barW = 2.6f * scale
    val barGap = 5.2f * scale
    for (i in 0..2) {
      val wave = sin((relativeTimeMs / 210.0) + i * 1.15).toFloat() * 0.5f + 0.5f
      val barH = (7f + 10f * wave) * scale
      val bx = cx + (i - 1) * barGap
      canvas.drawRoundRect(
        RectF(bx - barW * 0.5f, centerY - barH * 0.5f, bx + barW * 0.5f, centerY + barH * 0.5f),
        barW * 0.5f,
        barW * 0.5f,
        fillPaint,
      )
    }

    // 3. Minimalist dual studio EQ / console faders
    val faderY = centerY + spacing
    val railHalfH = 8.5f * scale
    val railOffset = 4.4f * scale
    val railPaint = Paint(strokePaint).apply { strokeWidth = 1.6f * scale }
    canvas.drawLine(cx - railOffset, faderY - railHalfH, cx - railOffset, faderY + railHalfH, railPaint)
    canvas.drawLine(cx + railOffset, faderY - railHalfH, cx + railOffset, faderY + railHalfH, railPaint)
    val knobW = 4.8f * scale
    val knobH = 2.6f * scale
    val leftKnobY = faderY - 3.4f * scale
    val rightKnobY = faderY + 3.2f * scale
    canvas.drawRoundRect(
      RectF(cx - railOffset - knobW * 0.5f, leftKnobY - knobH * 0.5f, cx - railOffset + knobW * 0.5f, leftKnobY + knobH * 0.5f),
      1.3f * scale,
      1.3f * scale,
      fillPaint,
    )
    canvas.drawRoundRect(
      RectF(cx + railOffset - knobW * 0.5f, rightKnobY - knobH * 0.5f, cx + railOffset + knobW * 0.5f, rightKnobY + knobH * 0.5f),
      1.3f * scale,
      1.3f * scale,
      fillPaint,
    )
  }

  private fun drawQuoteMark(
    canvas: Canvas,
    left: Float,
    topY: Float,
    scale: Float,
    tint: Int,
  ) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = ColorUtils.setAlphaComponent(tint, 125)
    }
    val r = 9f * scale
    for (i in 0..1) {
      val cx = left + r + i * (r * 2.5f)
      val cy = topY + r * 1.6f
      canvas.drawCircle(cx, cy, r, paint)
      val tail = Path().apply {
        moveTo(cx - r, cy)
        quadTo(cx - r, cy - r * 1.9f, cx + r * 0.35f, cy - r * 2.2f)
        lineTo(cx + r * 0.65f, cy - r * 1.4f)
        quadTo(cx - r * 0.1f, cy - r * 1.2f, cx, cy)
        close()
      }
      canvas.drawPath(tail, paint)
    }
  }

  private fun drawBrandBadge(
    canvas: Canvas,
    left: Float,
    centerY: Float,
    scale: Float,
    tint: Int,
    centered: Boolean,
    withPill: Boolean,
  ) {
    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = ColorUtils.setAlphaComponent(tint, 225)
      textSize = (if (withPill) 20f else 22f) * scale
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val label = "Sonance"
    val textW = textPaint.measureText(label)
    val iconSize = (if (withPill) 19f else 21f) * scale
    val iconGap = 7f * scale
    val iconSpace = iconSize + iconGap
    val totalW = iconSpace + textW

    val startX = if (centered) left - totalW * 0.5f else left
    if (withPill) {
      val pillRect =
        RectF(
          startX - 14f * scale,
          centerY - 18f * scale,
          startX + totalW + 14f * scale,
          centerY + 18f * scale,
        )
      val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(tint, 34)
      }
      canvas.drawRoundRect(pillRect, 18f * scale, 18f * scale, pillPaint)
    }

    // Full-white Sonance 5-pill mark (adapts to dark ink only if light surface forces dark tint)
    val markColor = if (ColorUtils.calculateLuminance(tint) < 0.2) tint else Color.WHITE
    drawSonanceMark(
      canvas = canvas,
      left = startX,
      top = centerY - iconSize * 0.5f,
      size = iconSize,
      color = markColor,
    )

    val baselineY = centerY - (textPaint.ascent() + textPaint.descent()) * 0.5f
    canvas.drawText(label, startX + iconSpace, baselineY, textPaint)
  }

  private fun drawSonanceMark(
    canvas: Canvas,
    left: Float,
    top: Float,
    size: Float,
    color: Int,
  ) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    val unit = size / 168f
    val cornerRadius = 11.25f * unit
    val pills =
      arrayOf(
        floatArrayOf(43.5f, 7.9f, 137.4f, 30.4f),
        floatArrayOf(22.4f, 40.3f, 67.97f, 62.8f),
        floatArrayOf(35.35f, 72.6f, 132.67f, 95.1f),
        floatArrayOf(100.3f, 104.95f, 145.59f, 127.45f),
        floatArrayOf(30.55f, 137.6f, 124.49f, 160.1f),
      )
    for (p in pills) {
      canvas.drawRoundRect(
        RectF(left + p[0] * unit, top + p[1] * unit, left + p[2] * unit, top + p[3] * unit),
        cornerRadius,
        cornerRadius,
        paint,
      )
    }
  }

  private fun buildKaraokeSpannable(
    line: LyricVideoLine,
    relativeTimeMs: Long,
    activeColor: Int,
    inactiveColor: Int,
  ): CharSequence {
    val text = line.text
    if (text.isEmpty()) return ""

    val featherChars = 1.6f
    val progressChar = computeKaraokeProgressChar(line, relativeTimeMs, featherChars)

    // Soft feathered character sweep avoids discrete 1-by-1 character popping at video frame boundaries
    val solidEnd = (progressChar - featherChars).toInt().coerceIn(0, text.length)
    val tailStart = kotlin.math.ceil(progressChar.toDouble()).toInt().coerceIn(solidEnd, text.length)

    return SpannableString(text).apply {
      if (solidEnd > 0) {
        setSpan(
          ForegroundColorSpan(activeColor),
          0,
          solidEnd,
          Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
      }
      for (idx in solidEnd until tailStart) {
        val rawT = ((progressChar - idx) / featherChars).coerceIn(0f, 1f)
        val smoothT = rawT * rawT * (3f - 2f * rawT)
        val blended = ColorUtils.blendARGB(inactiveColor, activeColor, smoothT)
        setSpan(
          ForegroundColorSpan(blended),
          idx,
          idx + 1,
          Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
      }
      if (tailStart < text.length) {
        setSpan(
          ForegroundColorSpan(inactiveColor),
          tailStart,
          text.length,
          Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
      }
    }
  }

  private data class KaraokeWordSpan(
    val startChar: Int,
    val endChar: Int,
    val startSec: Double,
    val endSec: Double,
    val completedBeforeClip: Boolean = false,
  )

  internal fun computeKaraokeProgressChar(
    line: LyricVideoLine,
    relativeTimeMs: Long,
    featherChars: Float = 1.6f,
  ): Float {
    val text = line.text
    if (text.isEmpty()) return 0f
    val words = line.words
    if (words.isNullOrEmpty()) {
      val rawSpan = (line.endMs - line.startMs).coerceAtLeast(1L)
      val span = min(rawSpan, (700L + text.length * 68L).coerceAtLeast(1400L))
      val fraction = ((relativeTimeMs - line.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
      return if (fraction <= 0f) 0f else fraction * (text.length + featherChars)
    }

    val spans = ArrayList<KaraokeWordSpan>(words.size)
    var searchCursor = 0
    var prevStartSec = Double.NEGATIVE_INFINITY
    for (word in words) {
      val wText = word.text.trim()
      if (wText.isEmpty()) continue
      val foundIdx = text.indexOf(wText, startIndex = searchCursor, ignoreCase = true)
      val wordStartChar =
        if (foundIdx >= 0) foundIdx else searchCursor.coerceAtMost(text.length)
      val wordEndChar =
        if (foundIdx >= 0) foundIdx + wText.length
        else (wordStartChar + wText.length).coerceAtMost(text.length)
      searchCursor = wordEndChar
      val normStart = if (prevStartSec.isFinite()) max(prevStartSec, word.startTime) else word.startTime
      val normEnd = max(normStart + 0.01, word.endTime)
      prevStartSec = normStart
      spans.add(
        KaraokeWordSpan(
          startChar = wordStartChar,
          endChar = wordEndChar,
          startSec = normStart,
          endSec = normEnd,
          completedBeforeClip = word.endTime <= 0.0,
        )
      )
    }

    if (spans.isEmpty()) return 0f

    val currentSec = relativeTimeMs / 1000.0
    var progress = 0f
    for (i in spans.indices) {
      val span = spans[i]
      if (span.completedBeforeClip && currentSec >= 0.0) {
        val nextStartChar = (spans.getOrNull(i + 1)?.startChar ?: text.length).coerceAtLeast(span.endChar)
        progress = max(progress, nextStartChar.toFloat())
        continue
      }
      if (currentSec <= span.startSec) break
      val nextStartChar = (spans.getOrNull(i + 1)?.startChar ?: text.length).coerceAtLeast(span.endChar)
      if (currentSec >= span.endSec) {
        val gapLead =
          if (i == spans.lastIndex) {
            val finishFrac = ((currentSec - span.endSec) / 0.15).toFloat().coerceIn(0f, 1f)
            (text.length - span.endChar) + finishFrac * featherChars
          } else {
            val settleFrac = ((currentSec - span.endSec) / 0.10).toFloat().coerceIn(0f, 1f)
            (nextStartChar - span.endChar) * settleFrac
          }
        progress = max(progress, span.endChar.toFloat() + gapLead)
      } else {
        val fraction = ((currentSec - span.startSec) / (span.endSec - span.startSec)).toFloat().coerceIn(0f, 1f)
        val wordLen = (span.endChar - span.startChar).coerceAtLeast(1)
        progress = max(progress, span.startChar + fraction * wordLen)
      }
    }

    return progress.coerceIn(0f, text.length + featherChars)
  }

  internal fun fitSingleLineTextSize(
    text: String,
    paint: TextPaint,
    maxWidthPx: Int,
    minScaleRatio: Float,
  ): Float {
    val baseSize = paint.textSize
    if (text.isBlank() || maxWidthPx <= 0) return baseSize
    val measured = paint.measureText(text)
    if (measured <= maxWidthPx.toFloat()) return baseSize
    val ratio = (maxWidthPx.toFloat() / measured).coerceIn(minScaleRatio, 1f)
    return baseSize * ratio
  }

  internal fun buildSingleLineLyricLayout(
    source: CharSequence,
    rawText: String,
    paint: TextPaint,
    contentWidth: Int,
    preferredAlign: Layout.Alignment,
    progressChar: Float,
    minScaleRatio: Float = 0.62f,
  ): Pair<StaticLayout, Float> {
    val fittedSize = fitSingleLineTextSize(rawText, paint, contentWidth, minScaleRatio)
    paint.textSize = fittedSize
    val fullWidth = paint.measureText(rawText)
    val overflows = fullWidth > contentWidth.toFloat() + 1f
    val layoutWidth =
      if (overflows) {
        kotlin.math.ceil(fullWidth.toDouble()).toInt().coerceAtLeast(contentWidth) + 8
      } else {
        contentWidth
      }
    val effectiveAlign = if (overflows) Layout.Alignment.ALIGN_NORMAL else preferredAlign
    val layout =
      StaticLayout.Builder.obtain(source, 0, source.length, paint, layoutWidth)
        .setAlignment(effectiveAlign)
        .setMaxLines(1)
        .build()
    val panX =
      if (!overflows || rawText.isEmpty()) {
        0f
      } else {
        val safeCharIdx = progressChar.roundToInt().coerceIn(0, rawText.length)
        val activeX =
          runCatching { layout.getPrimaryHorizontal(safeCharIdx) }
            .getOrElse { (progressChar / rawText.length.toFloat()).coerceIn(0f, 1f) * fullWidth }
        val anchorX = contentWidth * 0.45f
        val maxScroll = (fullWidth - contentWidth.toFloat()).coerceAtLeast(0f)
        -(activeX - anchorX).coerceIn(0f, maxScroll)
      }
    return layout to panX
  }

  private fun buildContextSingleLineLayout(
    text: String,
    paint: TextPaint,
    contentWidth: Int,
    preferredAlign: Layout.Alignment,
  ): StaticLayout {
    paint.textSize = fitSingleLineTextSize(text, paint, contentWidth, minScaleRatio = 0.72f)
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
      .setAlignment(preferredAlign)
      .setMaxLines(1)
      .setEllipsize(TextUtils.TruncateAt.END)
      .build()
  }

  private fun drawInstrumentalPulse(
    canvas: Canvas,
    centerX: Float,
    centerY: Float,
    relativeTimeMs: Long,
    scale: Float,
    activeColor: Int,
  ) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val barWidth = 14f * scale
    val spacing = 28f * scale
    val startX = centerX - spacing
    for (i in 0..2) {
      val wave = (sin((relativeTimeMs / 240.0) + (i * 0.9)).toFloat() * 0.5f + 0.5f)
      val barHeight = (22f + 44f * wave) * scale
      val alpha = (110 + (145 * wave).roundToInt()).coerceIn(0, 255)
      paint.color = ColorUtils.setAlphaComponent(activeColor, alpha)
      val cx = startX + i * spacing
      val rect =
        RectF(
          cx - barWidth * 0.5f,
          centerY - barHeight * 0.5f,
          cx + barWidth * 0.5f,
          centerY + barHeight * 0.5f,
        )
      canvas.drawRoundRect(rect, barWidth * 0.5f, barWidth * 0.5f, paint)
    }
  }

  private fun drawCenterCropBitmap(
    canvas: Canvas,
    bmp: Bitmap,
    targetW: Float,
    targetH: Float,
    alpha: Int,
  ) {
    val bmpW = bmp.width.toFloat().coerceAtLeast(1f)
    val bmpH = bmp.height.toFloat().coerceAtLeast(1f)
    val s = max(targetW / bmpW, targetH / bmpH)
    val drawnW = bmpW * s
    val drawnH = bmpH * s
    val left = (targetW - drawnW) * 0.5f
    val top = (targetH - drawnH) * 0.5f
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha }
    canvas.drawBitmap(bmp, null, RectF(left, top, left + drawnW, top + drawnH), paint)
  }

  private fun drawCenterCropBitmapInRect(canvas: Canvas, bmp: Bitmap, dst: RectF) {
    val bmpW = bmp.width.toFloat().coerceAtLeast(1f)
    val bmpH = bmp.height.toFloat().coerceAtLeast(1f)
    val s = max(dst.width() / bmpW, dst.height() / bmpH)
    val drawnW = bmpW * s
    val drawnH = bmpH * s
    val left = dst.left + (dst.width() - drawnW) * 0.5f
    val top = dst.top + (dst.height() - drawnH) * 0.5f
    canvas.drawBitmap(
      bmp,
      null,
      RectF(left, top, left + drawnW, top + drawnH),
      Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
    )
  }

  private fun formatTimeMmSs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
  }
}
