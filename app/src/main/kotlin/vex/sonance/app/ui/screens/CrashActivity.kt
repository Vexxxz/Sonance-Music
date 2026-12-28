package vex.sonance.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.SonanceTheme
import vex.sonance.app.utils.CrashHandler

/** Displays uncaught exception diagnostics and allows copying or sharing the crash report. */
class CrashActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val crashLog =
      intent.getStringExtra(CrashHandler.EXTRA_CRASH_LOG) ?: getString(R.string.crash_no_log)

    setContent {
      SonanceTheme(darkTheme = isSystemInDarkTheme()) {
        CrashScreen(
          crashLog = crashLog,
          onClose = ::finishAffinity,
          onShare = { shareCrashLog(crashLog) },
          onCopy = { copyToClipboard(crashLog) },
        )
      }
    }
  }

  private fun copyToClipboard(crashLog: String) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Sonance Crash Log", crashLog))
    Toast.makeText(this, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
  }

  private fun shareCrashLog(crashLog: String) {
    val shareTitle = getString(R.string.crash_share_title)
    val subject = getString(R.string.crash_report_subject)

    val fileShareIntent = runCatching {
      val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
      val crashFile = File(cacheDir, "sonance_crash_$timestamp.txt").apply { writeText(crashLog) }
      val uri = FileProvider.getUriForFile(this, "$packageName.FileProvider", crashFile)
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, subject)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    }
      .getOrNull()

    val intent =
      fileShareIntent
        ?: Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, crashLog)
          putExtra(Intent.EXTRA_SUBJECT, subject)
        }
    startActivity(Intent.createChooser(intent, shareTitle))
  }
}

/** Crash diagnostics UI presenting the stack trace with copy, close, and share actions. */
@Composable
fun CrashScreen(crashLog: String, onClose: () -> Unit, onShare: () -> Unit, onCopy: () -> Unit) {
  val stage = SonanceStageTokens.colors
  Scaffold(
    topBar = { CrashTopBar(onCopy = onCopy, onClose = onClose) },
    floatingActionButton = {
      StageActionButton(
        label = stringResource(R.string.crash_share_logs),
        leadingIconRes = R.drawable.share,
        onClick = onShare,
        modifier = Modifier.navigationBarsPadding(),
      )
    },
    contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
    containerColor = stage.canvas,
  ) { paddingValues ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(paddingValues)
          .padding(horizontal = 16.dp)
          .verticalScroll(rememberScrollState())
    ) {
      Text(
        text = stringResource(R.string.crash_description),
        style = SonanceStageTokens.type.body,
        color = stage.inkSecondary,
      )
      Spacer(modifier = Modifier.height(16.dp))
      CrashLogBox(crashLog = crashLog)
      Spacer(modifier = Modifier.height(96.dp).navigationBarsPadding())
    }
  }
}

@Composable
private fun CrashTopBar(onCopy: () -> Unit, onClose: () -> Unit) {
  val stage = SonanceStageTokens.colors
  StageTopHeader(
    title = stringResource(R.string.crash_title),
    kicker = "DIAGNOSTICS",
    modifier = Modifier.statusBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).displayCutoutPadding(),
    actions = {
      StageKeyButton(onClick = onCopy) {
        Icon(
          painter = painterResource(R.drawable.content_copy),
          contentDescription = stringResource(R.string.copy_logs),
          tint = stage.inkPrimary,
        )
      }
      StageKeyButton(onClick = onClose) {
        Icon(
          painter = painterResource(R.drawable.close),
          contentDescription = stringResource(R.string.crash_close),
          tint = stage.error,
        )
      }
    },
  )
}

@Composable
private fun CrashLogBox(crashLog: String) {
  val stage = SonanceStageTokens.colors
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(stage.sleeve)
        .padding(16.dp)
  ) {
    Text(
      text = crashLog,
      style =
        SonanceStageTokens.type.microTag.copy(
          fontFamily = FontFamily.Monospace,
          fontSize = 11.sp,
          lineHeight = 16.sp,
        ),
      color = stage.inkPrimary,
      modifier = Modifier.horizontalScroll(rememberScrollState()),
    )
  }
}
