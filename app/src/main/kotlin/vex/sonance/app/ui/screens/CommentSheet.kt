package vex.sonance.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.comment.CommentRenderer
import vex.sonance.innertube.models.comment.CommentThreadRenderer

@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalMaterial3AdaptiveApi::class,
)
@Composable
fun CommentSheet(videoId: String, onDismiss: () -> Unit) {
  val colors = SonanceStageTokens.colors
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var comments by remember { mutableStateOf<List<CommentThreadRenderer>>(emptyList()) }
  var nextToken by remember { mutableStateOf<String?>(null) }
  var totalComments by remember { mutableStateOf<String?>(null) }
  var isLoading by remember { mutableStateOf(true) }
  var isError by remember { mutableStateOf(false) }

  val navigator = rememberListDetailPaneScaffoldNavigator<CommentThreadRenderer>()

  LaunchedEffect(videoId) {
    YouTube.comments(videoId)
      .onSuccess { (initialComments, token) ->
        comments = initialComments
        nextToken = token
        isLoading = false
      }
      .onFailure {
        it.printStackTrace()
        isLoading = false
        isError = true
      }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = SonanceStageTokens.shapes.sheet,
    containerColor = colors.tray,
    contentColor = colors.inkPrimary,
    dragHandle = {
      Box(
        modifier =
          Modifier.padding(top = 12.dp, bottom = 6.dp)
            .size(width = 38.dp, height = 4.dp)
            .clip(SonanceStageTokens.shapes.orb)
            .background(colors.borderStrong)
      )
    },
  ) {
    Column(modifier = Modifier.fillMaxHeight()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = stringResource(R.string.comments),
            style = SonanceStageTokens.type.stageDisplay,
            color = colors.inkPrimary,
          )
          if (totalComments != null) {
            Text(
              text = "$totalComments",
              style = SonanceStageTokens.type.microTag,
              color = colors.inkMuted,
            )
          }
        }
        StageKeyButton(
          onClick = {
            scope
              .launch { sheetState.hide() }
              .invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
          },
          size = 38.dp,
        ) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = stringResource(R.string.close),
            modifier = Modifier.size(18.dp),
          )
        }
      }

      HorizontalDivider(color = colors.border)

      when {
        isLoading && comments.isEmpty() -> {
          Box(
            modifier = Modifier.fillMaxWidth().height(300.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularWavyProgressIndicator(color = colors.accent)
          }
        }
        (isError || comments.isEmpty()) && !isLoading -> {
          Box(
            modifier = Modifier.fillMaxWidth().height(300.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                painter = painterResource(R.drawable.error),
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = colors.error,
              )
              Spacer(modifier = Modifier.height(14.dp))
              Text(
                text = stringResource(R.string.no_comments),
                style = SonanceStageTokens.type.body,
                color = colors.inkSecondary,
              )
            }
          }
        }
        else -> {
          ListDetailPaneScaffold(
            directive = navigator.scaffoldDirective,
            scaffoldState = navigator.scaffoldState,
            modifier = Modifier.fillMaxHeight(),
            listPane = {
              AnimatedPane {
                LazyColumn(
                  modifier = Modifier.fillMaxHeight(),
                  contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                  verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                  items(
                    comments,
                    key = { item ->
                      item.comment?.commentRenderer?.commentId ?: "comment-${item.hashCode()}"
                    },
                  ) { thread ->
                    val renderer = thread.comment?.commentRenderer ?: return@items
                    CommentItem(
                      renderer = renderer,
                      onShowReplies = {
                        scope.launch {
                          navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, thread)
                        }
                      },
                    )
                  }

                  if (nextToken != null) {
                    item(key = "pagination_loader") {
                      LaunchedEffect(nextToken) {
                        YouTube.commentContinuation(nextToken!!).onSuccess { (newComments, token) ->
                          comments = comments + newComments
                          nextToken = token
                        }
                      }
                      Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                      ) {
                        CircularWavyProgressIndicator(
                          modifier = Modifier.size(32.dp),
                          color = colors.accent,
                        )
                      }
                    }
                  }
                }
              }
            },
            detailPane = {
              AnimatedPane {
                val selectedThread = navigator.currentDestination?.contentKey
                if (selectedThread != null) {
                  CommentDetailPane(
                    thread = selectedThread,
                    onBack = {
                      scope.launch {
                        navigator.navigateBack(BackNavigationBehavior.PopUntilScaffoldValueChange)
                      }
                    },
                  )
                }
              }
            },
          )
        }
      }
    }
  }
}

@Composable
fun CommentItem(
  renderer: CommentRenderer,
  onShowReplies: (() -> Unit)? = null,
  isReply: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.row)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
        .then(if (onShowReplies != null) Modifier.clickable { onShowReplies() } else Modifier)
        .padding(horizontal = 12.dp, vertical = if (isReply) 10.dp else 12.dp)
  ) {
    AsyncImage(
      model = renderer.authorThumbnail?.thumbnails?.lastOrNull()?.url,
      contentDescription = null,
      modifier =
        Modifier.size(if (isReply) 28.dp else 36.dp)
          .clip(CircleShape)
          .border(1.dp, colors.borderStrong, CircleShape),
      contentScale = ContentScale.Crop,
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
          text = renderer.authorText?.runs?.firstOrNull()?.text ?: "",
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = renderer.publishedTimeText?.runs?.firstOrNull()?.text ?: "",
          style = SonanceStageTokens.type.microTag,
          color = colors.inkMuted,
        )
      }

      Spacer(modifier = Modifier.height(3.dp))

      Text(
        text = renderer.contentText?.runs?.joinToString("") { it.text } ?: "",
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
        lineHeight = 20.sp,
      )

      Spacer(modifier = Modifier.height(8.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        val voteCount = renderer.voteCount
        if (voteCount != null) {
          Icon(
            painter = painterResource(R.drawable.thumb_up_like),
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = colors.accent,
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = voteCount.runs?.firstOrNull()?.text ?: "0",
            style = SonanceStageTokens.type.microTag,
            color = colors.inkSecondary,
          )
        }

        val replyCount = renderer.replyCount ?: 0
        if (replyCount > 0 && onShowReplies != null) {
          Spacer(modifier = Modifier.width(16.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.clip(SonanceStageTokens.shapes.tag)
                .background(colors.accent.copy(alpha = 0.12f))
                .padding(horizontal = 7.dp, vertical = 3.dp)
                .clickable(
                  indication = null,
                  interactionSource = remember { MutableInteractionSource() },
                ) {
                  onShowReplies()
                },
          ) {
            Icon(
              painter = painterResource(R.drawable.chat_msg),
              contentDescription = "Replies",
              modifier = Modifier.size(13.dp),
              tint = colors.accent,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = replyCount.toString(),
              style = SonanceStageTokens.type.microTag.copy(fontWeight = FontWeight.Bold),
              color = colors.accent,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CommentDetailPane(thread: CommentThreadRenderer, onBack: () -> Unit) {
  val colors = SonanceStageTokens.colors
  val mainComment = thread.comment?.commentRenderer ?: return
  var replies by remember { mutableStateOf<List<CommentRenderer>>(emptyList()) }
  var repliesNextToken by remember { mutableStateOf<String?>(null) }
  var isLoadingReplies by remember { mutableStateOf(false) }

  LaunchedEffect(thread) {
    val initialToken =
      thread.replies
        ?.commentRepliesRenderer
        ?.contents
        ?.firstOrNull()
        ?.continuationItemRenderer
        ?.continuationEndpoint
        ?.continuationCommand
        ?.token
        ?: thread.replies
          ?.commentRepliesRenderer
          ?.viewReplies
          ?.buttonRenderer
          ?.command
          ?.continuationCommand
          ?.token
        ?: thread.replies
          ?.commentRepliesRenderer
          ?.viewReplies
          ?.buttonRenderer
          ?.navigationEndpoint
          ?.continuationCommand
          ?.token

    if (initialToken != null) {
      isLoadingReplies = true
      YouTube.commentReplies(initialToken)
        .onSuccess { (newReplies, token) ->
          replies = replies + newReplies
          repliesNextToken = token
          isLoadingReplies = false
        }
        .onFailure {
          it.printStackTrace()
          isLoadingReplies = false
        }
    }
  }

  Column(modifier = Modifier.fillMaxHeight()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      StageKeyButton(onClick = onBack, size = 36.dp) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back",
          modifier = Modifier.size(18.dp),
        )
      }
      Text(
        text = "${mainComment.replyCount ?: 0} Replies",
        style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.Bold),
        color = colors.inkPrimary,
      )
    }

    HorizontalDivider(color = colors.border)

    LazyColumn(
      modifier = Modifier.fillMaxHeight(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item { CommentItem(renderer = mainComment, onShowReplies = null) }
      items(replies, key = { item -> item.commentId ?: "reply-${item.hashCode()}" }) { replyRenderer ->
        Row(modifier = Modifier.fillMaxWidth()) {
          Spacer(modifier = Modifier.width(24.dp))
          CommentItem(renderer = replyRenderer, isReply = true)
        }
      }

      if (repliesNextToken != null) {
        item(key = "replies_pagination") {
          Box(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            contentAlignment = Alignment.Center,
          ) {
            if (isLoadingReplies) {
              CircularWavyProgressIndicator(modifier = Modifier.size(24.dp), color = colors.accent)
            }
          }

          LaunchedEffect(repliesNextToken) {
            if (isLoadingReplies) return@LaunchedEffect

            kotlinx.coroutines.delay(500L)

            isLoadingReplies = true
            YouTube.commentReplies(repliesNextToken!!)
              .onSuccess { (newReplies, token) ->
                replies = (replies + newReplies).distinctBy { it.commentId ?: it.hashCode() }
                repliesNextToken = token
                isLoadingReplies = false
              }
              .onFailure { isLoadingReplies = false }
          }
        }
      }
    }
  }
}
