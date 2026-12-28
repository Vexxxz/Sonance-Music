package vex.sonance.innertube

import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.Runs
import vex.sonance.innertube.models.Thumbnail
import vex.sonance.innertube.models.Thumbnails
import vex.sonance.innertube.models.comment.CommentRenderer
import vex.sonance.innertube.models.comment.CommentResponse
import vex.sonance.innertube.models.comment.CommentResponse.FrameworkUpdates.EntityBatchUpdate.Mutation.Payload
import vex.sonance.innertube.models.comment.CommentThreadRenderer
import vex.sonance.innertube.models.comment.ContinuationItemRenderer
import vex.sonance.innertube.models.response.NextResponse
import vex.sonance.metadata.cleaner.ApiText

/**
 * Extracts comment continuation tokens and merges legacy + framework-update comment payloads from
 * YouTube `next` responses.
 */
internal object YouTubeCommentParser {
  fun extractInitialCommentsToken(response: NextResponse): String? {
    val contentList = response.contents.twoColumnWatchNextResults?.results?.results?.content
    // Prioritize standard WEB comment section tokenizer so nested replies are available.
    val directToken =
      contentList
        ?.mapNotNull { it?.continuationItemRenderer }
        ?.firstOrNull()
        ?.continuationEndpoint
        ?.continuationCommand
        ?.token
    if (directToken != null) return directToken

    val sectionToken =
      contentList
        ?.mapNotNull { it?.itemSectionRenderer }
        ?.flatMap { it.contents.orEmpty() }
        ?.mapNotNull { it?.continuationItemRenderer }
        ?.firstOrNull()
        ?.continuationEndpoint
        ?.continuationCommand
        ?.token
    if (sectionToken != null) return sectionToken

    val commentsPanel =
      response.engagementPanels?.firstOrNull {
        it.engagementPanelSectionListRenderer?.panelIdentifier ==
          "engagement-panel-comments-section"
      }
    return commentsPanel
      ?.engagementPanelSectionListRenderer
      ?.content
      ?.sectionListRenderer
      ?.contents
      ?.mapNotNull { it.itemSectionRenderer }
      ?.flatMap { it.contents.orEmpty() }
      ?.mapNotNull { it?.continuationItemRenderer }
      ?.firstOrNull()
      ?.continuationEndpoint
      ?.continuationCommand
      ?.token
  }

  fun parseCommentContinuation(
    response: CommentResponse
  ): Pair<List<CommentThreadRenderer>, String?> {
    val endpoints = response.onResponseReceivedEndpoints.orEmpty()
    val continuationItems = collectContinuationItems(endpoints)

    val legacyCommentsMap =
      continuationItems
        .mapNotNull { it.commentThreadRenderer }
        .filter {
          it.comment?.commentRenderer != null || it.commentViewModel?.commentViewModel != null
        }
        .associateBy { thread ->
          thread.comment?.commentRenderer?.commentId
            ?: thread.commentViewModel?.commentViewModel?.commentId
            ?: "legacy-${thread.hashCode()}"
        }

    val mutations = response.frameworkUpdates?.entityBatchUpdate?.mutations.orEmpty()
    val toolbarMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarStateEntityPayload }
        .associateBy { it.key }
    val surfaceMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarSurfaceEntityPayload }
        .associateBy { it.key }

    val commentsFromFramework = mutations.mapNotNull { mutation ->
      val payload = mutation.payload?.commentEntityPayload ?: return@mapNotNull null
      val commentId = payload.properties?.commentId ?: "framework-${mutation.hashCode()}"
      val legacyMatch = legacyCommentsMap[commentId]
      CommentThreadRenderer(
        comment =
          CommentThreadRenderer.Comment(
            commentRenderer =
              payload.toCommentRenderer(
                commentId = commentId,
                toolbarMap = toolbarMap,
                surfaceMap = surfaceMap,
                includeReplyCount = true,
              )
          ),
        replies = legacyMatch?.replies,
      )
    }

    val frameworkCommentsMap = commentsFromFramework.associateBy {
      it.comment?.commentRenderer?.commentId
    }
    val allIds = (legacyCommentsMap.keys + frameworkCommentsMap.keys).filterNotNull().distinct()

    val comments =
      allIds
        .mapNotNull { id -> frameworkCommentsMap[id] ?: legacyCommentsMap[id] }
        .distinctBy { it.comment?.commentRenderer?.commentId ?: it.hashCode() }

    val nextToken =
      extractNextToken(continuationItems, endpoints) { renderer ->
        renderer.continuationEndpoint?.continuationCommand?.token
      }

    return comments to nextToken
  }

  fun parseCommentReplies(response: CommentResponse): Pair<List<CommentRenderer>, String?> {
    val endpoints = response.onResponseReceivedEndpoints.orEmpty()
    val continuationItems = collectContinuationItems(endpoints)

    val legacyReplies = continuationItems.mapNotNull {
      it.commentRenderer ?: it.commentThreadRenderer?.comment?.commentRenderer
    }

    val mutations = response.frameworkUpdates?.entityBatchUpdate?.mutations.orEmpty()
    val toolbarMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarStateEntityPayload }
        .associateBy { it.key }
    val surfaceMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarSurfaceEntityPayload }
        .associateBy { it.key }

    val frameworkReplies = mutations.mapNotNull { mutation ->
      val payload = mutation.payload?.commentEntityPayload ?: return@mapNotNull null
      payload.toCommentRenderer(
        commentId = payload.properties?.commentId ?: "reply-${mutation.hashCode()}",
        toolbarMap = toolbarMap,
        surfaceMap = surfaceMap,
        includeReplyCount = false,
      )
    }

    val allRepliesMap = legacyReplies.associateBy { it.commentId }
    val allFrameworkRepliesMap = frameworkReplies.associateBy { it.commentId }
    val allIds = (allRepliesMap.keys + allFrameworkRepliesMap.keys).filterNotNull().distinct()

    val mergedReplies =
      allIds
        .mapNotNull { id ->
          val legacy = allRepliesMap[id]
          val modern = allFrameworkRepliesMap[id]
          if (legacy != null && modern != null) {
            legacy.copy(
              voteCount = modern.voteCount ?: legacy.voteCount,
              voteStatus = modern.voteStatus ?: legacy.voteStatus,
              replyCount = modern.replyCount ?: legacy.replyCount,
            )
          } else {
            modern ?: legacy
          }
        }
        .distinctBy { it.commentId ?: it.hashCode() }

    val nextToken =
      extractNextToken(continuationItems, endpoints) { renderer ->
        renderer.continuationEndpoint?.continuationCommand?.token
          ?: renderer.button?.buttonRenderer?.command?.continuationCommand?.token
          ?: renderer.button?.buttonRenderer?.navigationEndpoint?.continuationCommand?.token
      }

    return mergedReplies to nextToken
  }

  private fun collectContinuationItems(
    endpoints: List<CommentResponse.OnResponseReceivedEndpoint>
  ): List<CommentResponse.OnResponseReceivedEndpoint.ContinuationItem> =
    endpoints.flatMap { endpoint ->
      endpoint.reloadContinuationItemsCommand?.continuationItems.orEmpty() +
        endpoint.appendContinuationItemsAction?.continuationItems.orEmpty()
    }

  private inline fun extractNextToken(
    continuationItems: List<CommentResponse.OnResponseReceivedEndpoint.ContinuationItem>,
    endpoints: List<CommentResponse.OnResponseReceivedEndpoint>,
    fromRenderer: (ContinuationItemRenderer) -> String?,
  ): String? =
    continuationItems.firstNotNullOfOrNull { item ->
      item.continuationItemRenderer?.let(fromRenderer)
    }
      ?: endpoints
        .flatMap { it.appendContinuationItemsAction?.continuationItems.orEmpty() }
        .firstNotNullOfOrNull {
          it.continuationItemRenderer?.continuationEndpoint?.continuationCommand?.token
        }

  private fun Payload.CommentEntityPayload.toCommentRenderer(
    commentId: String,
    toolbarMap: Map<String?, Payload.EngagementToolbarStateEntityPayload>,
    surfaceMap: Map<String?, Payload.EngagementToolbarSurfaceEntityPayload>,
    includeReplyCount: Boolean,
  ): CommentRenderer {
    val toolbarState = toolbarMap[properties?.toolbarStateKey]
    val surface = surfaceMap[properties?.toolbarSurfaceKey]
    val likeCount = toolbar?.likeCountNotliked ?: surface?.toolbar?.likeCountNotliked ?: "0"
    val replyCount = toolbar?.replyCount ?: surface?.toolbar?.replyCount ?: "0"

    return CommentRenderer(
      authorText = singleRunText(ApiText.clean(author?.displayName ?: "Unknown")),
      authorThumbnail =
        Thumbnails(
          thumbnails =
            listOf(Thumbnail(url = author?.avatarThumbnailUrl ?: "", width = 0, height = 0))
        ),
      contentText = singleRunText(ApiText.clean(properties?.content?.content ?: "")),
      publishedTimeText = singleRunText(properties?.publishedTime ?: ""),
      commentId = commentId,
      voteCount = singleRunText(likeCount),
      voteStatus =
        when (toolbarState?.likeState) {
          "TOOLBAR_LIKE_STATE_LIKE" -> "UPVOTE"
          "TOOLBAR_LIKE_STATE_INDIFFERENT" -> "INDIFFERENT"
          else -> "INDIFFERENT"
        },
      replyCount = if (includeReplyCount) replyCount.toIntOrNull() ?: 0 else null,
    )
  }

  private fun singleRunText(text: String): Runs =
    Runs(runs = listOf(Run(text = text, navigationEndpoint = null)))
}
