@file:OptIn(ExperimentalMaterial3Api::class)

package echo.music.iad1tya.ui.screens.settings

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppIconTypeKey
import echo.music.iad1tya.utils.AppIconType
import echo.music.iad1tya.utils.IconUtils
import echo.music.iad1tya.utils.rememberEnumPreference
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.launch

@Composable
fun AppIconSettingsScreen(
  navController: NavController,
  activity: Activity,
  snackbarHostState: SnackbarHostState
) {
  val (appIconType, onAppIconTypeChange) =
    rememberEnumPreference(AppIconTypeKey, defaultValue = AppIconType.DEFAULT)
  val coroutineScope = rememberCoroutineScope()
  val context = LocalContext.current

  var customIconBitmap by remember { mutableStateOf<Bitmap?>(null) }

  LaunchedEffect(Unit) {
    val file = File(context.filesDir, "custom_app_icon.png")
    if (file.exists()) {
      try {
        customIconBitmap = BitmapFactory.decodeFile(file.absolutePath)
      } catch (e: Exception) {
        e.printStackTrace()
      }
    }
  }

  fun saveBitmapToDisk(context: android.content.Context, bitmap: Bitmap) {
    try {
      customIconBitmap = bitmap
      val file = File(context.filesDir, "custom_app_icon.png")
      FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
      }
    } catch (e: Exception) {
      e.printStackTrace()
    }
  }

  fun createHomeScreenShortcut(
    context: android.content.Context,
    bitmap: Bitmap,
    label: String = "Echo+"
  ) {
    if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
      val shortcut =
        ShortcutInfoCompat.Builder(context, "echo_plus_shortcut_${label.hashCode()}")
          .setShortLabel(label)
          .setLongLabel("Echo+ Music ($label)")
          .setIcon(IconCompat.createWithBitmap(bitmap))
          .setIntent(
            Intent(context, MainActivity::class.java).apply {
              action = Intent.ACTION_MAIN
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
          )
          .build()
      ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
      coroutineScope.launch {
        snackbarHostState.showSnackbar("Pintasan $label berhasil disematkan ke Beranda")
      }
    } else {
      coroutineScope.launch {
        snackbarHostState.showSnackbar("Peluncur sistem tidak mendukung penambahan pintasan kustom")
      }
    }
  }

  val galleryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        try {
          context.contentResolver.openInputStream(uri)?.use { stream ->
            val original = BitmapFactory.decodeStream(stream)
            if (original != null) {
              val dimen = minOf(original.width, original.height)
              val cropped =
                Bitmap.createBitmap(
                  original,
                  (original.width - dimen) / 2,
                  (original.height - dimen) / 2,
                  dimen,
                  dimen
                )
              val scaled = Bitmap.createScaledBitmap(cropped, 512, 512, true)
              saveBitmapToDisk(context, scaled)
              coroutineScope.launch {
                snackbarHostState.showSnackbar("Foto berhasil diunggah dan disimpan secara lokal")
              }
            }
          }
        } catch (e: Exception) {
          e.printStackTrace()
        }
      }
    }

  fun applyCustomShortcut() {
    val bitmap = customIconBitmap ?: return
    createHomeScreenShortcut(context, bitmap, "Echo+")
  }

  fun resetCustomIcon() {
    val file = File(context.filesDir, "custom_app_icon.png")
    if (file.exists()) {
      file.delete()
    }
    customIconBitmap = null
    coroutineScope.launch {
      snackbarHostState.showSnackbar("Ikon kustom di-reset")
    }
  }

  fun handleIconChange(iconType: AppIconType) {
    if (appIconType == iconType) return
    onAppIconTypeChange(iconType)
    IconUtils.setIcon(activity, iconType)
    coroutineScope.launch {
      val result =
        snackbarHostState.showSnackbar(
          message = "Ikon peluncur diperbarui, restart untuk menerapkan",
          actionLabel = "Restart"
        )
      if (result == SnackbarResult.ActionPerformed) {
        val packageManager = activity.packageManager
        val intent = packageManager.getLaunchIntentForPackage(activity.packageName)
        if (intent != null) {
          val componentName = intent.component
          val mainIntent = android.content.Intent.makeRestartActivityTask(componentName)
          activity.startActivity(mainIntent)
          Runtime.getRuntime().exit(0)
        }
      }
    }
  }


  Scaffold(
    containerColor = MaterialTheme.colorScheme.surface,
    topBar = {
      TopAppBar(
        title = { Text("Kustomisasi Ikon Peluncur", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { navController.navigateUp() }) {
            Icon(painter = painterResource(R.drawable.arrow_back), contentDescription = "Back")
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    }
  ) { innerPadding ->
    val defaultOption =
      AppIconOption(AppIconType.DEFAULT, "Sonance Default", "Ikon resmi Sonance Continuum", R.mipmap.ic_launcher)
    val otherIcons =
      listOf(
        AppIconOption(AppIconType.MICHIE_1, "Michie #1 - Classic", "Portrait natural Michie JKT48", R.mipmap.ic_michie_1),
        AppIconOption(AppIconType.MICHIE_2, "Michie #2 - Dark Glow", "Nuansa gelap dengan aksen ungu Sonance", R.mipmap.ic_michie_2),
        AppIconOption(AppIconType.MICHIE_3, "Michie #3 - Bright Smile", "Senyum cerah dan hangat", R.mipmap.ic_michie_3),
        AppIconOption(AppIconType.MICHIE_4, "Michie #4 - Neo-Glass Ring", "Aksen lingkaran modern launcher Android", R.mipmap.ic_michie_4),
        AppIconOption(AppIconType.MICHIE_5, "Michie #5 - Elegant Mood", "Pencahayaan lembut dan anggun", R.mipmap.ic_michie_5),
        AppIconOption(AppIconType.MICHIE_6, "Michie #6 - Casual Chic", "Gaya kasual natural dan autentik", R.mipmap.ic_michie_6),
        AppIconOption(AppIconType.MICHIE_7, "Michie #7 - Editorial Glow", "Framing estetik kontras sinematik", R.mipmap.ic_michie_7),
        AppIconOption(AppIconType.MICHIE_8, "Michie #8 - Special Signature", "Edisi spesial portrait Michie JKT48", R.mipmap.ic_michie_8)
      )
    val icons = listOf(defaultOption) + otherIcons

    Column(
      modifier =
        Modifier.fillMaxSize()
          .background(MaterialTheme.colorScheme.surface)
          .verticalScroll(rememberScrollState())
          .windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
          )
          .padding(innerPadding)
          .padding(horizontal = 16.dp)
    ) {
      Spacer(modifier = Modifier.height(8.dp))

      // Section 1: Custom Home Screen Shortcut
      Text(
        text = "Pintasan Kustom Layar Utama",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
      )

      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
          ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
          Text(
            text = "Kustomisasi Ikon Peluncur",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Unggah foto dari galeri untuk dipasang sebagai pintasan beranda langsung (1:1 crop).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Spacer(modifier = Modifier.height(16.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
          ) {
            Box(
              modifier =
                Modifier.size(72.dp)
                  .clip(RoundedCornerShape(18.dp))
                  .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
              contentAlignment = Alignment.Center
            ) {
              if (customIconBitmap != null) {
                Image(
                  bitmap = customIconBitmap!!.asImageBitmap(),
                  contentDescription = "Custom Icon Preview",
                  modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                )
              } else {
                val defaultBmp = remember {
                  ContextCompat.getDrawable(context, R.drawable.ic_launcher_nobg)
                    ?.toBitmap(width = 96, height = 96)
                    ?.asImageBitmap()
                }
                if (defaultBmp != null) {
                  Image(
                    bitmap = defaultBmp,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp)
                  )
                }
              }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { galleryLauncher.launch("image/*") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
              ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pilih dari Galeri")
              }

              if (customIconBitmap != null) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Button(
                    onClick = { applyCustomShortcut() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                  ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Terapkan")
                  }
                  OutlinedButton(
                    onClick = { resetCustomIcon() },
                    shape = RoundedCornerShape(12.dp)
                  ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset")
                  }
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))

      // Section 2: App Drawer Launcher Icons (Activity-alias presets)
      Text(
        text = "Ikon Peluncur Aplikasi",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
      )

      Column(modifier = Modifier.fillMaxWidth()) {
        icons.forEachIndexed { index, option ->
          val shape =
            when {
              icons.size == 1 -> RoundedCornerShape(24.dp)
              index == 0 ->
                RoundedCornerShape(
                  topStart = 24.dp,
                  topEnd = 24.dp,
                  bottomStart = 4.dp,
                  bottomEnd = 4.dp
                )
              index == icons.size - 1 ->
                RoundedCornerShape(
                  topStart = 4.dp,
                  topEnd = 4.dp,
                  bottomStart = 24.dp,
                  bottomEnd = 24.dp
                )
              else -> RoundedCornerShape(4.dp)
            }

          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            colors =
              CardDefaults.cardColors(
                containerColor =
                  if (appIconType == option.type)
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                  else MaterialTheme.colorScheme.surfaceContainerHigh
              ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
          ) {
            AppIconRow(
              option = option,
              isSelected = (appIconType == option.type),
              onClick = { handleIconChange(option.type) },
              onPinShortcut = {
                val drawable = ContextCompat.getDrawable(context, option.iconRes)
                val bmp = drawable?.toBitmap(512, 512)
                if (bmp != null) {
                  createHomeScreenShortcut(context, bmp, option.title)
                }
              }
            )
          }

          if (index < icons.size - 1) {
            Spacer(modifier = Modifier.height(2.dp))
          }
        }
      }

      Spacer(
        modifier =
          Modifier.windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
          )
      )
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

data class AppIconOption(
  val type: AppIconType,
  val title: String,
  val description: String,
  val iconRes: Int
)

@Composable
fun AppIconRow(
  option: AppIconOption,
  isSelected: Boolean,
  onClick: () -> Unit,
  onPinShortcut: () -> Unit
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 16.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    val context = LocalContext.current
    val bitmap =
      remember(option.iconRes) {
        val drawable = ContextCompat.getDrawable(context, option.iconRes)
        drawable?.toBitmap(width = 192, height = 192)?.asImageBitmap()
      }

    Box(
      modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)),
      contentAlignment = Alignment.Center
    ) {
      if (bitmap != null) {
        Image(
          bitmap = bitmap,
          contentDescription = null,
          modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
        )
      }
    }

    Spacer(modifier = Modifier.width(20.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = option.title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = option.description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }

    IconButton(
      onClick = onPinShortcut,
      modifier = Modifier.size(36.dp)
    ) {
      Icon(
        painter = painterResource(R.drawable.add),
        contentDescription = "Pin Shortcut",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp)
      )
    }

    Spacer(modifier = Modifier.width(4.dp))
    RadioButton(selected = isSelected, onClick = onClick)
  }
}
