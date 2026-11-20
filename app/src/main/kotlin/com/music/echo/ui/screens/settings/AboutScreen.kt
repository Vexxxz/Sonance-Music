@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package echo.music.iad1tya.ui.screens.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceNavRow
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.utils.backToMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  onBack: (() -> Unit)? = null,
  highlightKey: String? = null
) {
  val uriHandler = LocalUriHandler.current
  val palette = LocalSonancePalette.current

  data class Contributor(val login: String, val avatarUrl: String, val htmlUrl: String)
  var contributors by remember {
    mutableStateOf<List<Contributor>>(
      listOf(
        Contributor(
          login = "Vexxxz",
          avatarUrl = "https://github.com/Vexxxz.png",
          htmlUrl = "https://github.com/Vexxxz"
        )
      )
    )
  }

  LaunchedEffect(Unit) {
    withContext(Dispatchers.IO) {
      try {
        val url = java.net.URL("https://api.github.com/repos/Vexxxz/Sonance/contributors")
        val json = url.openStream().bufferedReader().use { it.readText() }
        val array = JSONArray(json)
        val list = mutableListOf<Contributor>()
        list.add(
          Contributor(
            login = "Vexxxz",
            avatarUrl = "https://github.com/Vexxxz.png",
            htmlUrl = "https://github.com/Vexxxz"
          )
        )
        for (i in 0 until array.length()) {
          val obj = array.getJSONObject(i)
          val login = obj.getString("login")
          if (login != "Vexxxz") {
            list.add(
              Contributor(
                login,
                obj.getString("avatar_url"),
                obj.getString("html_url")
              )
            )
          }
        }
        contributors = list
      } catch (e: Exception) {
        // Fallback to static list if offline
      }
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = palette.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.about),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textHigh,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = { onBack?.invoke() ?: navController.navigateUp() },
            onLongClick = navController::backToMain,
          ) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = "Kembali",
              tint = palette.textHigh
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = palette.background,
          scrolledContainerColor = palette.surface,
        ),
        scrollBehavior = scrollBehavior,
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
        )
        .padding(
          start = 16.dp,
          top = innerPadding.calculateTopPadding() + 8.dp,
          end = 16.dp,
          bottom = 48.dp
        ),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Spacer(Modifier.height(8.dp))

      // App Logo Header Card
      var isEasterEggActive by remember { mutableStateOf(false) }
      val rotation by animateFloatAsState(
        targetValue = if (isEasterEggActive) 180f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "flip"
      )
      val interactionSource = remember { MutableInteractionSource() }
      val isPressed by interactionSource.collectIsPressedAsState()
      val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "scale"
      )

      Box(
        modifier = Modifier
          .size(92.dp)
          .graphicsLayer {
            rotationY = rotation
            scaleX = scale
            scaleY = scale
            cameraDistance = 12f * density
          }
          .clip(CircleShape)
          .background(palette.card)
          .border(1.dp, palette.border, CircleShape)
          .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = { isEasterEggActive = !isEasterEggActive }
          ),
        contentAlignment = Alignment.Center
      ) {
        if (rotation <= 90f) {
          Image(
            painter = painterResource(R.drawable.ic_launcher_nobg),
            contentDescription = "Logo",
            colorFilter = ColorFilter.tint(palette.textHigh),
            modifier = Modifier.size(54.dp)
          )
        } else {
          coil3.compose.AsyncImage(
            model = "https://avatars.githubusercontent.com/u/147871321?v=4",
            contentDescription = "Aditya",
            modifier = Modifier.fillMaxSize().graphicsLayer { rotationY = 180f },
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
          )
        }
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = if (rotation <= 90f) stringResource(R.string.app_name) else "Developed by Aditya",
          style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
          ),
          color = palette.textHigh
        )

        Spacer(Modifier.height(4.dp))

        Text(
          text = "Pemutar musik sumber terbuka yang cepat dan elegan",
          style = MaterialTheme.typography.bodySmall,
          color = palette.textLow,
          textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = palette.accent.copy(alpha = 0.12f),
            border = BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.35f)),
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { navController.navigate("settings/update") }
          ) {
            Text(
              text = "v${BuildConfig.VERSION_NAME} Beta",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
              ),
              color = palette.accent,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = palette.surface,
            border = BorderStroke(0.5.dp, palette.border)
          ) {
            Text(
              text = if (BuildConfig.DEBUG) "DEBUG" else BuildConfig.ARCHITECTURE.uppercase(),
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
              ),
              color = palette.textLow,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }
        }
      }

      // 1. KODE SUMBER & MASALAH
      SonanceSectionHeader("Kode Sumber dan Masalah", modifier = Modifier.fillMaxWidth())
      SonanceCard {
        SonanceNavRow(
          icon = painterResource(R.drawable.github),
          title = "GitHub Repository",
          subtitle = "github.com/Vexxxz/Sonance",
          onClick = { uriHandler.openUri("https://github.com/Vexxxz/Sonance") }
        )
        SonanceDivider()
        SonanceNavRow(
          icon = painterResource(R.drawable.bug_report),
          title = "Laporkan Bug atau Saran Fitur",
          subtitle = "Kirim isu ke pelacak masalah GitHub",
          onClick = { uriHandler.openUri("https://github.com/Vexxxz/Sonance/issues") }
        )
      }

      // 2. KONTRIBUTOR PROYEK
      if (contributors.isNotEmpty()) {
        SonanceSectionHeader("Kontributor Proyek", modifier = Modifier.fillMaxWidth())
        SonanceCard {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              contributors.forEach { contributor ->
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { uriHandler.openUri(contributor.htmlUrl) }
                    .padding(4.dp)
                ) {
                  coil3.compose.AsyncImage(
                    model = contributor.avatarUrl,
                    contentDescription = contributor.login,
                    modifier = Modifier
                      .size(46.dp)
                      .clip(CircleShape)
                      .border(1.dp, palette.border, CircleShape)
                  )
                  Spacer(Modifier.height(4.dp))
                  Text(
                    text = contributor.login,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = palette.textLow,
                    maxLines = 1
                  )
                }
              }
            }
          }
        }
      }

      // 3. INFORMASI & LISENSI
      SonanceSectionHeader("Lisensi Perangkat Lunak", modifier = Modifier.fillMaxWidth())
      SonanceCard {
        SonanceNavRow(
          icon = painterResource(R.drawable.info),
          title = "Lisensi Sumber Terbuka",
          subtitle = "GNU General Public License v3.0",
          onClick = { uriHandler.openUri("https://www.gnu.org/licenses/gpl-3.0.html") }
        )
      }

      Spacer(
        Modifier.windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
        )
      )
    }
  }
}
