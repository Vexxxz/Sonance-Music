package vex.sonance.app.betterlyrics

import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node

/** Parses Apple/BetterLyrics TTML documents into timed lines, word spans, and LRC text. */
object TTMLParser {
  private const val TTML_METADATA_NS = "http://www.w3.org/ns/ttml#metadata"
  private val WHITESPACE_REGEX = Regex("\\s")
  private val IGNORED_ROLES = setOf("x-translation", "x-roman")

  data class ParsedLine(
    val text: String,
    val startTime: Double,
    val words: List<ParsedWord>,
    val agent: String? = null,
    val isBackground: Boolean = false,
    val backgroundLines: List<ParsedLine> = emptyList(),
  )

  data class ParsedWord(val text: String, val startTime: Double, val endTime: Double)

  private data class SpanInfo(
    val text: String,
    val startTime: Double,
    val endTime: Double,
    val hasTrailingSpace: Boolean,
  )

  private fun Element.getAttributeByLocalName(localName: String): String {
    val nsValue = getAttributeNS(TTML_METADATA_NS, localName)
    if (nsValue.isNotEmpty()) return nsValue

    val prefixedValue = getAttribute("ttm:$localName")
    if (prefixedValue.isNotEmpty()) return prefixedValue

    val attrs = attributes
    for (i in 0 until attrs.length) {
      val attr = attrs.item(i)
      val attrName = attr.nodeName ?: continue
      if (attrName == localName || attrName.endsWith(":$localName")) {
        return attr.nodeValue ?: ""
      }
    }
    return ""
  }

  fun parseTTML(ttml: String): List<ParsedLine> =
    try {
      val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
      val doc = factory.newDocumentBuilder().parse(ttml.byteInputStream())
      val pElements = doc.getElementsByTagName("p")

      buildList {
        for (i in 0 until pElements.length) {
          val pElement = pElements.item(i) as? Element ?: continue
          parseParagraph(pElement)?.let(::add)
        }
      }
    } catch (_: Exception) {
      emptyList()
    }

  private fun parseParagraph(pElement: Element): ParsedLine? {
    val begin = pElement.getAttribute("begin")
    if (begin.isNullOrEmpty()) return null

    val startTime = parseTime(begin)
    val agent = pElement.getAttributeByLocalName("agent").ifEmpty { null }
    val spanInfos = mutableListOf<SpanInfo>()
    val backgroundLines = mutableListOf<ParsedLine>()

    val childNodes = pElement.childNodes
    for (j in 0 until childNodes.length) {
      val span =
        (childNodes.item(j) as? Element)?.takeIf { it.tagName.equals("span", ignoreCase = true) }
          ?: continue
      when (span.getAttributeByLocalName("role")) {
        "x-bg" -> parseBackgroundSpan(span, startTime)?.let(backgroundLines::add)
        in IGNORED_ROLES -> Unit
        else -> span.toSpanInfo()?.let(spanInfos::add)
      }
    }

    val words = mergeSpansIntoWords(spanInfos)
    val finalText = resolveLineText(pElement, words)
    if (finalText.isEmpty()) return null

    return ParsedLine(
      text = finalText,
      startTime = startTime,
      words = words,
      agent = agent,
      isBackground = false,
      backgroundLines = backgroundLines,
    )
  }

  private fun parseBackgroundSpan(span: Element, parentStartTime: Double): ParsedLine? {
    val bgBegin = span.getAttribute("begin")
    val bgStartTime = if (bgBegin.isNotEmpty()) parseTime(bgBegin) else parentStartTime

    val spanInfos = buildList {
      val childNodes = span.childNodes
      for (j in 0 until childNodes.length) {
        val innerSpan =
          (childNodes.item(j) as? Element)?.takeIf { it.tagName.equals("span", ignoreCase = true) }
            ?: continue
        if (innerSpan.getAttributeByLocalName("role") in IGNORED_ROLES) continue
        innerSpan.toSpanInfo()?.let(::add)
      }
    }

    val words = mergeSpansIntoWords(spanInfos)
    val finalText = resolveLineText(span, words)
    if (finalText.isEmpty()) return null

    return ParsedLine(
      text = finalText,
      startTime = bgStartTime,
      words = words,
      agent = null,
      isBackground = true,
      backgroundLines = emptyList(),
    )
  }

  private fun Element.toSpanInfo(): SpanInfo? {
    val wordBegin = getAttribute("begin")
    val wordEnd = getAttribute("end")
    val wordText = textContent?.trim().orEmpty()
    if (wordText.isEmpty() || wordBegin.isEmpty() || wordEnd.isEmpty()) return null

    val hasTrailingSpace =
      nextSibling?.nodeType == Node.TEXT_NODE &&
        nextSibling.textContent?.contains(WHITESPACE_REGEX) == true

    return SpanInfo(
      text = wordText,
      startTime = parseTime(wordBegin),
      endTime = parseTime(wordEnd),
      hasTrailingSpace = hasTrailingSpace,
    )
  }

  private fun resolveLineText(element: Element, words: List<ParsedWord>): String =
    words.joinToString(" ") { it.text }.ifEmpty { getDirectTextContent(element).trim() }

  private fun getDirectTextContent(element: Element): String = buildString {
    val childNodes = element.childNodes
    for (i in 0 until childNodes.length) {
      val node = childNodes.item(i)
      when (node.nodeType) {
        Node.TEXT_NODE -> append(node.textContent)
        Node.ELEMENT_NODE -> {
          val el = node as? Element ?: continue
          val role = el.getAttributeByLocalName("role")
          if (
            role != "x-bg" && role !in IGNORED_ROLES && el.tagName.equals("span", ignoreCase = true)
          ) {
            append(el.textContent.orEmpty())
          }
        }
      }
    }
  }

  private fun mergeSpansIntoWords(spanInfos: List<SpanInfo>): List<ParsedWord> {
    if (spanInfos.isEmpty()) return emptyList()

    val words = mutableListOf<ParsedWord>()
    var currentText = StringBuilder(spanInfos[0].text)
    var currentStartTime = spanInfos[0].startTime
    var currentEndTime = spanInfos[0].endTime

    for (index in 1 until spanInfos.size) {
      val span = spanInfos[index]
      if (spanInfos[index - 1].hasTrailingSpace) {
        if (currentText.isNotEmpty()) {
          words.add(ParsedWord(currentText.toString().trim(), currentStartTime, currentEndTime))
        }
        currentText = StringBuilder(span.text)
        currentStartTime = span.startTime
        currentEndTime = span.endTime
      } else {
        // Consecutive spans without intervening whitespace belong to the same syllable-split word.
        currentText.append(span.text)
        currentEndTime = span.endTime
      }
    }

    if (currentText.isNotEmpty()) {
      words.add(ParsedWord(currentText.toString().trim(), currentStartTime, currentEndTime))
    }

    return words
  }

  fun toLRC(lines: List<ParsedLine>): String = buildString {
    lines.forEach { line ->
      val agentPrefix = line.agent?.takeIf { it.isNotEmpty() }?.let { "{agent:$it}" }.orEmpty()
      appendLrcEntry(line.startTime, agentPrefix, line.text, line.words)
      line.backgroundLines.forEach { bgLine ->
        appendLrcEntry(bgLine.startTime, "{bg}", bgLine.text, bgLine.words)
      }
    }
  }

  private fun StringBuilder.appendLrcEntry(
    startTime: Double,
    prefix: String,
    text: String,
    words: List<ParsedWord>,
  ) {
    val timeMs = (startTime * 1000).toLong()
    val minutes = timeMs / 60_000
    val seconds = (timeMs % 60_000) / 1000
    val centiseconds = (timeMs % 1000) / 10

    appendLine(
      String.format(Locale.US, "[%02d:%02d.%02d]%s%s", minutes, seconds, centiseconds, prefix, text)
    )
    if (words.isNotEmpty()) {
      val wordsData = words.joinToString("|") { "${it.text}:${it.startTime}:${it.endTime}" }
      appendLine("<$wordsData>")
    }
  }

  private fun parseTime(timeStr: String): Double =
    try {
      if (!timeStr.contains(":")) {
        timeStr.toDoubleOrNull() ?: 0.0
      } else {
        val parts = timeStr.split(":")
        when (parts.size) {
          2 -> parts[0].toDouble() * 60 + parts[1].toDouble()
          3 -> parts[0].toDouble() * 3600 + parts[1].toDouble() * 60 + parts[2].toDouble()
          else -> timeStr.toDoubleOrNull() ?: 0.0
        }
      }
    } catch (_: Exception) {
      0.0
    }
}
