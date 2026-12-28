package vex.sonance.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.listentogether.ChatMessagePayload
import vex.sonance.app.listentogether.RepliedMessage
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentTogetherScreen(navController: NavController) {
  val colors = SonanceStageTokens.colors
  val manager = LocalListenTogetherManager.current ?: return
  val messages by manager.chatMessages.collectAsState()
  val userId by manager.userId.collectAsState()
  val roomState by manager.roomState.collectAsState()
  val windowInsets = LocalPlayerAwareWindowInsets.current

  var textInput by remember { mutableStateOf("") }
  var replyingTo by remember { mutableStateOf<ChatMessagePayload?>(null) }
  val lazyListState = rememberLazyListState()
  val focusManager = LocalFocusManager.current

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      lazyListState.animateScrollToItem(messages.size - 1)
    }
  }

  val topPad =
    WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()

  Scaffold(
    containerColor = colors.canvas,
    contentWindowInsets = windowInsets,
    topBar = {
      Surface(color = colors.tray, border = BorderStroke(1.dp, colors.border)) {
        StageTopHeader(
          kicker = roomState?.roomCode?.let { "ROOM $it" } ?: "SESI BERSAMA",
          title = stringResource(R.string.comments),
          onBack = { navController.navigateUp() },
          actions = {
            Surface(
              shape = SonanceStageTokens.shapes.tag,
              color = colors.accent.copy(alpha = 0.14f),
            ) {
              Text(
                text = "${messages.size} PESAN",
                style = SonanceStageTokens.type.microTag,
                color = colors.accent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          },
          modifier = Modifier.padding(top = topPad + 8.dp, bottom = 10.dp),
        )
      }
    },
    bottomBar = {
      Surface(
        color = colors.dock,
        border = BorderStroke(1.dp, colors.border),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .navigationBarsPadding()
              .imePadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AnimatedVisibility(
            visible = replyingTo != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            replyingTo?.let { replyMsg ->
              Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.sleeve,
                shape = SonanceStageTokens.shapes.control,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
              ) {
                Row(
                  modifier = Modifier.padding(10.dp).height(IntrinsicSize.Min),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .fillMaxHeight()
                        .width(3.5.dp)
                        .clip(SonanceStageTokens.shapes.orb)
                        .background(colors.accent)
                  )
                  Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(
                      text = "Membalas ${replyMsg.username}",
                      style = SonanceStageTokens.type.microTag,
                      color = colors.accent,
                    )
                    Text(
                      text = replyMsg.message,
                      style = SonanceStageTokens.type.caption,
                      maxLines = 1,
                      color = colors.inkSecondary,
                    )
                  }
                  StageKeyButton(
                    contentDescription = "Batalkan balasan",
                    onClick = { replyingTo = null },
                    size = 32.dp,
                    shape = SonanceStageTokens.shapes.tag,
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.close),
                      contentDescription = null,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StageInputField(
              value = textInput,
              onValueChange = { textInput = it },
              placeholder = stringResource(R.string.type_message),
              singleLine = false,
              keyboardOptions =
                KeyboardOptions(imeAction = ImeAction.Send, keyboardType = KeyboardType.Text),
              keyboardActions =
                KeyboardActions(
                  onSend = {
                    val trimmed = textInput.trim()
                    if (trimmed.isNotEmpty()) {
                      val replyData = replyingTo?.let { RepliedMessage(it.username, it.message) }
                      manager.sendChatMessage(trimmed, replyData)
                      textInput = ""
                      replyingTo = null
                      focusManager.clearFocus()
                    }
                  }
                ),
              modifier =
                Modifier.weight(1f).onPreviewKeyEvent { keyEvent ->
                  if (keyEvent.type == KeyEventType.KeyUp && keyEvent.key == Key.Escape && replyingTo != null) {
                    replyingTo = null
                    true
                  } else {
                    false
                  }
                },
            )

            StageKeyButton(
              contentDescription = stringResource(R.string.send),
              onClick = {
                val trimmed = textInput.trim()
                if (trimmed.isNotEmpty()) {
                  val replyData = replyingTo?.let { RepliedMessage(it.username, it.message) }
                  manager.sendChatMessage(trimmed, replyData)
                  textInput = ""
                  replyingTo = null
                  focusManager.clearFocus()
                }
              },
              enabled = textInput.isNotBlank(),
              size = 48.dp,
              shape = CircleShape,
              containerColor = colors.accent,
              contentColor = colors.onAccent,
            ) {
              Icon(
                painter = painterResource(R.drawable.send_chat),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    },
  ) { padding ->
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
      ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
      if (messages.isEmpty()) {
        EmptyChatPlaceholder()
      } else {
        LazyColumn(
          state = lazyListState,
          modifier =
            Modifier
              .fillMaxSize()
              .semantics { liveRegion = LiveRegionMode.Polite },
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(
            items = messages,
            key = { "${it.timestamp}_${it.userId}" },
            contentType = { "chat_message" },
          ) { message ->
            MessageItem(
              message = message,
              isMe = message.userId == userId,
              onReply = { replyingTo = it },
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageItem(
  message: ChatMessagePayload,
  isMe: Boolean,
  onReply: (ChatMessagePayload) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val alignment = if (isMe) Alignment.End else Alignment.Start
  val bubbleShape =
    RoundedCornerShape(
      topStart = 18.dp,
      topEnd = 18.dp,
      bottomStart = if (isMe) 18.dp else 4.dp,
      bottomEnd = if (isMe) 4.dp else 18.dp,
    )

  Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = alignment) {
    if (!isMe) {
      Text(
        text = message.username,
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
        modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
      )
    }

    Surface(
      color = if (isMe) colors.accent.copy(alpha = 0.18f) else colors.sleeve,
      shape = bubbleShape,
      border =
        BorderStroke(
          1.dp,
          if (isMe) colors.accent.copy(alpha = 0.48f) else colors.border,
        ),
      modifier =
        Modifier
          .widthIn(max = 310.dp)
          .combinedClickable(
            onClick = { onReply(message) },
            onLongClick = { onReply(message) },
          ),
    ) {
      Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
        message.replyTo?.let { reply ->
          Surface(
            color = colors.tray.copy(alpha = 0.72f),
            shape = SonanceStageTokens.shapes.tag,
            modifier = Modifier.padding(bottom = 6.dp).fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(8.dp).height(IntrinsicSize.Min)) {
              Box(
                modifier =
                  Modifier
                    .fillMaxHeight()
                    .width(3.dp)
                    .clip(SonanceStageTokens.shapes.orb)
                    .background(colors.accent)
              )
              Column(modifier = Modifier.padding(start = 8.dp)) {
                Text(
                  text = reply.username,
                  style = SonanceStageTokens.type.microTag,
                  color = colors.accent,
                  maxLines = 1,
                )
                Text(
                  text = formatMessageWithLinks(reply.message),
                  style = SonanceStageTokens.type.caption,
                  maxLines = 2,
                  color = colors.inkSecondary,
                )
              }
            }
          }
        }

        Text(
          text = formatMessageWithLinks(message.message),
          style = SonanceStageTokens.type.body,
          color = colors.inkPrimary,
        )

        Text(
          text = formatTime(message.timestamp),
          style = SonanceStageTokens.type.numericTabular.copy(fontSize = 10.sp),
          color = colors.inkMuted,
          textAlign = TextAlign.End,
          modifier = Modifier.align(Alignment.End).padding(top = 4.dp),
        )
      }
    }
  }
}

@Composable
private fun EmptyChatPlaceholder() {
  val colors = SonanceStageTokens.colors
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Surface(
      modifier = Modifier.size(92.dp),
      shape = CircleShape,
      color = colors.accent.copy(alpha = 0.14f),
      border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.42f)),
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        Icon(
          painter = painterResource(R.drawable.chat_msg),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(40.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(18.dp))
    Text(
      text = "Belum ada obrolan",
      style = SonanceStageTokens.type.stageHeadline,
      color = colors.inkPrimary,
    )
    Text(
      text = "Kirim pesan atau bagikan tautan trek ke teman satu room.",
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp),
    )
  }
}

@Composable
private fun formatMessageWithLinks(text: String): AnnotatedString {
  val context = LocalContext.current
  val colors = SonanceStageTokens.colors
  val ytMusicRegex = Regex("(https?://music\\.youtube\\.com/[\\w\\-\\.\\?&=\\%/]*)")
  val matches = ytMusicRegex.findAll(text)

  if (matches.none()) return AnnotatedString(text)

  return buildAnnotatedString {
    var lastIdx = 0
    for (match in matches) {
      append(text.substring(lastIdx, match.range.first))

      val url = match.value
      val linkAnnotation =
        LinkAnnotation.Url(
          url = url,
          styles =
            TextLinkStyles(
              style =
                SpanStyle(
                  color = colors.accent,
                  textDecoration = TextDecoration.Underline,
                  fontWeight = FontWeight.Bold,
                )
            ),
          linkInteractionListener = {
            try {
              val intent =
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { `package` = context.packageName }
              context.startActivity(intent)
              Toast.makeText(context, "Playing now", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
              context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
          },
        )

      withLink(linkAnnotation) { append(url) }
      lastIdx = match.range.last + 1
    }
    if (lastIdx < text.length) {
      append(text.substring(lastIdx))
    }
  }
}

private fun formatTime(timestamp: Long): String {
  val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
  return sdf.format(Date(timestamp))
}
