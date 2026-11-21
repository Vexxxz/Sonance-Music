package echo.music.iad1tya.echomusic.component

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.R
import echo.music.iad1tya.echomusic.updater.ChangelogSection
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.utils.parseMarkdownToSections
import echo.music.iad1tya.ui.utils.parseSimpleMarkdown

/**
 * Clean, typography-first update dialog for Sonance.
 * Free from AI-slop gradients, decorative glow orbs, emoji badges, or nested containers.
 */
@Composable
fun UpdateAvailableDialog(
  version: String,
  changelog: List<ChangelogSection>,
  description: String?,
  onDismiss: () -> Unit,
  onUpdate: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val palette = LocalSonancePalette.current
  val scrollState = rememberScrollState()

  val cleanVersion = remember(version) {
    version.removePrefix("v").removePrefix("V").trim().ifBlank { version }
  }

  val (effectiveDescription, effectiveSections) =
    remember(changelog, description) {
      if (changelog.isNotEmpty()) {
        Pair(description?.takeIf { it.isNotBlank() }, changelog)
      } else if (!description.isNullOrBlank()) {
        parseMarkdownToSections(description)
      } else {
        Pair(null, emptyList())
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .widthIn(max = 400.dp),
      shape = RoundedCornerShape(24.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      tonalElevation = 2.dp,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // 1. Clean Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Box(
            modifier = Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(palette.surface),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              painter = painterResource(R.drawable.update),
              contentDescription = null,
              tint = palette.accent,
              modifier = Modifier.size(20.dp)
            )
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Pembaruan Tersedia",
              style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
              ),
              color = palette.textHigh
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Sonance v$cleanVersion (saat ini: v${BuildConfig.VERSION_NAME})",
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
              color = palette.textMedium
            )
          }
        }

        HorizontalDivider(
          thickness = 0.5.dp,
          color = palette.border
        )

        // 2. Changelog Content
        Box(
          modifier = Modifier
            .weight(1f, fill = false)
            .heightIn(max = 300.dp)
            .fillMaxWidth()
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (!effectiveDescription.isNullOrBlank()) {
              Text(
                text = parseSimpleMarkdown(effectiveDescription, palette.accent),
                style = MaterialTheme.typography.bodyMedium.copy(
                  fontSize = 13.5.sp,
                  lineHeight = 19.sp
                ),
                color = palette.textMedium
              )
            }

            if (effectiveSections.isNotEmpty()) {
              effectiveSections.forEach { section ->
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Icon(
                      painter = painterResource(getSectionIcon(section.title)),
                      contentDescription = null,
                      tint = palette.accent,
                      modifier = Modifier.size(15.dp)
                    )
                    Text(
                      text = section.title.trim(),
                      style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                      ),
                      color = palette.textHigh
                    )
                  }

                  section.items.forEach { rawItem ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalAlignment = Alignment.Top
                    ) {
                      Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = palette.accent
                      )
                      Text(
                        text = parseSimpleMarkdown(rawItem.trim(), palette.accent),
                        style = MaterialTheme.typography.bodyMedium.copy(
                          fontSize = 13.sp,
                          lineHeight = 18.sp
                        ),
                        color = palette.textMedium,
                        modifier = Modifier.weight(1f)
                      )
                    }
                  }
                }
              }
            } else if (effectiveDescription.isNullOrBlank()) {
              Text(
                text = "Pembaruan ini mencakup perbaikan performa dan peningkatan stabilitas.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                color = palette.textMedium
              )
            }
          }
        }

        // 3. Ergonomic Actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End
        ) {
          TextButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(10.dp)
          ) {
            Text(
              text = "Nanti",
              style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp
              ),
              color = palette.textMedium
            )
          }

          Spacer(modifier = Modifier.width(8.dp))

          Button(
            onClick = {
              onDismiss()
              if (onUpdate != null) {
                onUpdate()
              } else {
                try {
                  val intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/Vexxxz/Sonance/releases")
                  )
                  context.startActivity(intent)
                } catch (e: Exception) {
                  // ignore
                }
              }
            },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = palette.accent,
              contentColor = Color.White
            )
          ) {
            Text(
              text = "Perbarui",
              style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
              )
            )
          }
        }
      }
    }
  }
}

private fun getSectionIcon(title: String): Int {
  val lower = title.lowercase()
  return when {
    lower.contains("playlist") || lower.contains("putar") || lower.contains("antrean") || lower.contains("playback") -> R.drawable.queue_music
    lower.contains("cocok") || lower.contains("trek") || lower.contains("track") || lower.contains("audio") || lower.contains("filter") -> R.drawable.auto_play
    lower.contains("canvas") -> R.drawable.ic_canvas
    lower.contains("pustaka") || lower.contains("library") || lower.contains("cari") -> R.drawable.search
    lower.contains("notifikasi") || lower.contains("background") || lower.contains("exit") -> R.drawable.notification
    lower.contains("pengaturan") || lower.contains("setting") -> R.drawable.sliders
    lower.contains("sistem") || lower.contains("pembaruan") || lower.contains("update") || lower.contains("stabilitas") -> R.drawable.settings
    else -> R.drawable.new_release
  }
}
