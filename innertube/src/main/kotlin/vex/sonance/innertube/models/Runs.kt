package vex.sonance.innertube.models

import kotlinx.serialization.Serializable

@Serializable data class Runs(val runs: List<Run>?)

@Serializable
data class Run(
  val text: String,
  val navigationEndpoint: NavigationEndpoint?,
)

private const val COMPACT_COUNT_SUFFIX_PATTERN =
  "KkMmBbTt\\u4e07\\u842c\\u5104\\u4ebf\\u5146\\u5343\\ucc9c\\ub9cc\\uc5b5"
private val countTextRegex =
  Regex("""\p{Nd}[\p{Nd}\s,.\uFF0C\uFF0E]*[$COMPACT_COUNT_SUFFIX_PATTERN]*""")
private val separatedSuffixRegex = Regex("""\s+(?=[$COMPACT_COUNT_SUFFIX_PATTERN]$)""")
private val multiArtistSeparatorRegex = Regex("[&,]")

fun Runs?.extractCountText(): String? {
  val texts = this?.runs?.map { it.text.trim() }?.filter { it.isNotEmpty() }.orEmpty()
  return texts.joinToString(separator = "").extractCountValue()
    ?: texts.firstNotNullOfOrNull { it.extractCountValue() }
}

private fun String.extractCountValue(): String? =
  countTextRegex.find(this)?.value?.trim()?.replace(separatedSuffixRegex, "")?.takeIf { value ->
    value.any(Char::isDigit)
  }

fun List<Run>.splitBySeparator(): List<List<Run>> = buildList {
  var current = mutableListOf<Run>()
  for (run in this@splitBySeparator) {
    if (run.text == " • ") {
      add(current)
      current = mutableListOf()
    } else {
      current.add(run)
    }
  }
  add(current)
}

fun List<List<Run>>.clean(): List<List<Run>> =
  if (
    getOrNull(0)?.getOrNull(0)?.navigationEndpoint != null ||
      getOrNull(0)?.getOrNull(0)?.text?.contains(regex = multiArtistSeparatorRegex) != false
  ) {
    this
  } else {
    drop(1)
  }

fun List<Run>.oddElements() = filterIndexed { index, _ -> index % 2 == 0 }
