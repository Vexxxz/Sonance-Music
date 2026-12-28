package vex.sonance.innertube

import kotlinx.coroutines.runBlocking
import org.junit.Test
import vex.sonance.innertube.YouTube.SearchFilter

class SearchVideoTest {
  @Test
  fun testVideoSearch() {
    runBlocking {
      val result = YouTube.search("fakira", SearchFilter("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D"))
      println("Result: $result")
      if (result.isSuccess) {
        println("Items size: ${result.getOrNull()?.items?.size}")
        result.getOrNull()?.items?.forEach { println("Item: $it") }
      } else {
        println("Error: ${result.exceptionOrNull()}")
      }
    }
  }
}
