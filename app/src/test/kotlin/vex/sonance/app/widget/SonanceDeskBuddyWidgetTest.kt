package vex.sonance.app.widget

import android.content.Context
import android.os.Parcel
import android.widget.RemoteViews
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import vex.sonance.app.R
import vex.sonance.app.buddy.CatAnimationState
import vex.sonance.app.buddy.CatFurPalette
import vex.sonance.app.buddy.CatMood
import vex.sonance.app.buddy.DeskBuddyController
import vex.sonance.app.buddy.DeskBuddyState
import vex.sonance.app.buddy.DeskBuddyUiState
import vex.sonance.app.buddy.PixelCatRenderer
import vex.sonance.app.buddy.PixelCatSprites
import vex.sonance.app.buddy.ResolvedCatProps

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SonanceDeskBuddyWidgetTest {
  @get:Rule val tempFolder = TemporaryFolder()

  @Test
  fun createDeskBuddyBuildsRemoteViewsWithSyncedCatBitmap() {
    val context: Context = RuntimeEnvironment.getApplication()
    val artwork = WidgetArtworkRenderer(context)
    val builders = SonanceWidgetViewBuilders(context, artwork, WidgetIntentFactory(context))
    val buddyUi = DeskBuddyUiState(
      state = DeskBuddyState(furPalette = CatFurPalette.OREN, xp = 180),
      level = 3,
      xpProgress = 0f,
      unlockedAccessories = emptySet(),
      resolvedProps = ResolvedCatProps(),
      animation = CatAnimationState.DANCE_BOB,
      mood = CatMood.GROOVY,
      heartBurstToken = 0L,
    )
    val catBitmap = PixelCatRenderer.renderToBitmap(
      animation = buddyUi.animation,
      palette = buddyUi.state.furPalette,
      props = buddyUi.resolvedProps,
      pixelScale = 6,
    )
    val views = builders.createDeskBuddy(
      title = "Track One",
      artist = "Artist",
      vinylDisc = artwork.createVinylDiscBitmap(null, 0f, 128, false),
      catBitmap = catBitmap,
      level = buddyUi.level,
      mood = buddyUi.mood,
      isPlaying = true,
      vinylAngle = 15f,
    )
    assertNotNull(views)
  }

  @Test
  fun createDeskBuddyTargetsDeskBuddyLayoutAndSurvivesParcelRoundTrip() {
    val context: Context = RuntimeEnvironment.getApplication()
    val artwork = WidgetArtworkRenderer(context)
    val builders = SonanceWidgetViewBuilders(context, artwork, WidgetIntentFactory(context))
    val vinylBitmap = artwork.createVinylDiscBitmap(null, 25f, 240, false)

    for (mood in CatMood.entries) {
      val catBitmap = PixelCatRenderer.renderToBitmap(
        animation = CatAnimationState.DANCE_BOB,
        palette = CatFurPalette.TUXEDO,
        props = ResolvedCatProps(),
        pixelScale = 8,
      )
      val views = builders.createDeskBuddy(
        title = "Midnight Echoes",
        artist = "Lumen Trio",
        vinylDisc = vinylBitmap,
        catBitmap = catBitmap,
        level = 4,
        mood = mood,
        isPlaying = mood == CatMood.GROOVY,
        vinylAngle = 25f,
      )
      assertEquals(R.layout.widget_desk_buddy, views.layoutId)

      val parcel = Parcel.obtain()
      try {
        views.writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        val restored = RemoteViews.CREATOR.createFromParcel(parcel)
        assertEquals(R.layout.widget_desk_buddy, restored.layoutId)
      } finally {
        parcel.recycle()
      }
    }
  }

  @Test
  fun widgetRendersChosenCatEvenWhenInAppOverlayIsHidden() = runTest {
    val context: Context = RuntimeEnvironment.getApplication()
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "widget_buddy_hidden.preferences_pb") },
    )
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_000_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )
    controller.setFurPalette(CatFurPalette.PUTIH)
    controller.setVisible(false)
    advanceUntilIdle()

    val snap = controller.currentSnapshot()
    assertFalse(snap.state.isVisible)
    assertEquals(CatFurPalette.PUTIH, snap.state.furPalette)
    val catBitmap = PixelCatRenderer.renderToBitmap(
      animation = snap.animation,
      palette = snap.state.furPalette,
      props = snap.resolvedProps,
      pixelScale = 8,
    )
    val artwork = WidgetArtworkRenderer(context)
    val builders = SonanceWidgetViewBuilders(context, artwork, WidgetIntentFactory(context))
    val views = builders.createDeskBuddy(
      title = "Calm Horizon",
      artist = "Acoustic",
      vinylDisc = artwork.createVinylDiscBitmap(null, 0f, 240, false),
      catBitmap = catBitmap,
      level = snap.level,
      mood = snap.mood,
      isPlaying = false,
      vinylAngle = 0f,
    )
    assertEquals(R.layout.widget_desk_buddy, views.layoutId)
    assertTrue(catBitmap.width >= PixelCatSprites.GRID_SIZE * 8)
    assertEquals(PixelCatSprites.GRID_SIZE * 8, catBitmap.height)
  }

  @Test
  fun receiverExtendsMusicWidgetReceiver() {
    assertTrue(MusicWidgetReceiver::class.java.isAssignableFrom(SonanceDeskBuddyWidgetReceiver::class.java))
  }

  @Test
  fun widgetLayoutProvidesDefaultAshTabbyCatPlaceholderDrawable() {
    assertTrue(R.drawable.ic_widget_desk_buddy_placeholder != 0)
    assertTrue(R.layout.widget_desk_buddy != 0)
    assertTrue(R.id.widget_buddy_cat != 0)

    val drawableFile =
      listOf(
        File("src/main/res/drawable/ic_widget_desk_buddy_placeholder.xml"),
        File("app/src/main/res/drawable/ic_widget_desk_buddy_placeholder.xml"),
      ).first { it.exists() }
    val layoutFile =
      listOf(
        File("src/main/res/layout/widget_desk_buddy.xml"),
        File("app/src/main/res/layout/widget_desk_buddy.xml"),
      ).first { it.exists() }

    val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val drawableDoc = factory.newDocumentBuilder().parse(drawableFile)
    val vectorRoot = drawableDoc.documentElement
    assertEquals("vector", vectorRoot.tagName)
    assertEquals("24", vectorRoot.getAttributeNS("http://schemas.android.com/apk/res/android", "viewportWidth"))
    assertEquals("24", vectorRoot.getAttributeNS("http://schemas.android.com/apk/res/android", "viewportHeight"))
    val paths = vectorRoot.getElementsByTagName("path")
    assertTrue(paths.length >= 5)

    val layoutDoc = factory.newDocumentBuilder().parse(layoutFile)
    val imageViews = layoutDoc.getElementsByTagName("ImageView")
    var foundCatImage = false
    for (i in 0 until imageViews.length) {
      val node = imageViews.item(i)
      val idAttr = node.attributes.getNamedItemNS("http://schemas.android.com/apk/res/android", "id")?.nodeValue
      if (idAttr == "@+id/widget_buddy_cat") {
        foundCatImage = true
        val srcAttr = node.attributes.getNamedItemNS("http://schemas.android.com/apk/res/android", "src")?.nodeValue
        assertEquals("@drawable/ic_widget_desk_buddy_placeholder", srcAttr)
      }
    }
    assertTrue("Expected @+id/widget_buddy_cat in widget_desk_buddy.xml", foundCatImage)
  }
}
