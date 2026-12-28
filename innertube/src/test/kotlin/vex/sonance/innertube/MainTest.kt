package vex.sonance.innertube

import kotlinx.coroutines.runBlocking
import vex.sonance.innertube.YouTube.SearchFilter

fun main() = runBlocking {
  val result = YouTube.search("fakira", SearchFilter("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D"))
  println("Result: $result")
  if (result.isSuccess) {
    val items = result.getOrNull()?.items
    println("Items size: ${items?.size}")
    items?.forEach { println("Item: $it") }
  } else {
    println("Error: ${result.exceptionOrNull()}")
  }
}
