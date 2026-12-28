package vex.sonance.app.listentogether

import com.google.protobuf.ByteString
import com.google.protobuf.MessageLite
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import timber.log.Timber
import vex.sonance.app.listentogether.proto.Listentogether

enum class MessageFormat {
  JSON,
  PROTOBUF,
}

/** Encodes and decodes Listen Together wire messages in JSON or gzip-compressed Protobuf format. */
class MessageCodec(
  var format: MessageFormat = MessageFormat.JSON,
  var compressionEnabled: Boolean = false,
) {
  companion object {
    private const val TAG = "MessageCodec"
    private const val COMPRESSION_THRESHOLD = 100
    private const val GZIP_MAGIC_0 = 0x1f.toByte()
    private const val GZIP_MAGIC_1 = 0x8b.toByte()

    fun detectMessageFormat(data: ByteArray): MessageFormat {
      if (data.isEmpty() || data[0] == '{'.code.toByte()) return MessageFormat.JSON
      return MessageFormat.PROTOBUF
    }
  }

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  fun encode(msgType: String, payload: Any?): ByteArray =
    if (format == MessageFormat.PROTOBUF) {
      encodeProtobuf(msgType, payload)
    } else {
      encodeJson(msgType, payload)
    }

  fun decode(data: ByteArray): Pair<String, ByteArray> =
    if (detectMessageFormat(data) == MessageFormat.PROTOBUF) {
      decodeProtobuf(data)
    } else {
      decodeJson(data)
    }

  fun decodePayload(msgType: String, payloadBytes: ByteArray, format: MessageFormat): Any? {
    if (payloadBytes.isEmpty()) return null
    return if (format == MessageFormat.PROTOBUF) {
      decodeProtobufPayload(msgType, payloadBytes)
    } else {
      decodeJsonPayload(msgType, payloadBytes)
    }
  }

  private fun encodeJson(msgType: String, payload: Any?): ByteArray {
    val msg =
      Message(
        type = msgType,
        payload = payload?.let { json.encodeToJsonElement(serializer(it), it) },
      )
    val rawBytes = json.encodeToString(msg).toByteArray()
    return maybeCompress(rawBytes).first
  }

  private fun decodeJson(data: ByteArray): Pair<String, ByteArray> {
    val isGzip =
      compressionEnabled && data.size > 2 && data[0] == GZIP_MAGIC_0 && data[1] == GZIP_MAGIC_1
    val actualData = if (isGzip) decompressData(data) ?: data else data
    val msg = json.decodeFromString<Message>(actualData.decodeToString())
    val payloadBytes = msg.payload?.toString()?.toByteArray() ?: byteArrayOf()
    return msg.type to payloadBytes
  }

  private fun encodeProtobuf(msgType: String, payload: Any?): ByteArray {
    val (payloadBytes, compressed) =
      if (payload != null) {
        maybeCompress(toProtoMessage(payload).toByteArray())
      } else {
        byteArrayOf() to false
      }

    return Listentogether.Envelope.newBuilder()
      .setType(msgType)
      .setPayload(ByteString.copyFrom(payloadBytes))
      .setCompressed(compressed)
      .build()
      .toByteArray()
  }

  private fun decodeProtobuf(data: ByteArray): Pair<String, ByteArray> {
    val envelope = Listentogether.Envelope.parseFrom(data)
    var payloadBytes = envelope.payload.toByteArray()
    if (envelope.compressed) {
      payloadBytes = decompressData(payloadBytes) ?: payloadBytes
    }
    return envelope.type to payloadBytes
  }

  private fun maybeCompress(data: ByteArray): Pair<ByteArray, Boolean> {
    if (!compressionEnabled || data.size <= COMPRESSION_THRESHOLD) return data to false
    val compressed = compressData(data)
    return if (compressed.size < data.size) compressed to true else data to false
  }

  private fun compressData(data: ByteArray): ByteArray =
    ByteArrayOutputStream().use { output ->
      GZIPOutputStream(output).use { gzip -> gzip.write(data) }
      output.toByteArray()
    }

  private fun decompressData(data: ByteArray): ByteArray? =
    try {
      GZIPInputStream(ByteArrayInputStream(data)).use { gzip -> gzip.readBytes() }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Failed to decompress data")
      null
    }

  private fun toProtoMessage(payload: Any): MessageLite =
    when (payload) {
      is CreateRoomPayload ->
        Listentogether.CreateRoomPayload.newBuilder().setUsername(payload.username).build()
      is JoinRoomPayload ->
        Listentogether.JoinRoomPayload.newBuilder()
          .setRoomCode(payload.roomCode)
          .setUsername(payload.username)
          .build()
      is ApproveJoinPayload ->
        Listentogether.ApproveJoinPayload.newBuilder().setUserId(payload.userId).build()
      is RejectJoinPayload ->
        Listentogether.RejectJoinPayload.newBuilder()
          .setUserId(payload.userId)
          .setReason(payload.reason.orEmpty())
          .build()
      is PlaybackActionPayload -> playbackActionToProto(payload)
      is BufferReadyPayload ->
        Listentogether.BufferReadyPayload.newBuilder().setTrackId(payload.trackId).build()
      is KickUserPayload ->
        Listentogether.KickUserPayload.newBuilder()
          .setUserId(payload.userId)
          .setReason(payload.reason.orEmpty())
          .build()
      is SuggestTrackPayload ->
        Listentogether.SuggestTrackPayload.newBuilder()
          .setTrackInfo(trackInfoToProto(payload.trackInfo))
          .build()
      is ApproveSuggestionPayload ->
        Listentogether.ApproveSuggestionPayload.newBuilder()
          .setSuggestionId(payload.suggestionId)
          .build()
      is RejectSuggestionPayload ->
        Listentogether.RejectSuggestionPayload.newBuilder()
          .setSuggestionId(payload.suggestionId)
          .setReason(payload.reason.orEmpty())
          .build()
      is ReconnectPayload ->
        Listentogether.ReconnectPayload.newBuilder().setSessionToken(payload.sessionToken).build()
      is TransferHostPayload ->
        Listentogether.TransferHostPayload.newBuilder().setNewHostId(payload.newHostId).build()
      is UpdateRoomSettingsPayload ->
        Listentogether.UpdateRoomSettingsPayload.newBuilder()
          .setAllowParticipantControl(payload.allowParticipantControl)
          .build()
      else ->
        throw IllegalArgumentException("Unsupported payload type: ${payload::class.simpleName}")
    }

  private fun playbackActionToProto(
    payload: PlaybackActionPayload
  ): Listentogether.PlaybackActionPayload {
    val builder =
      Listentogether.PlaybackActionPayload.newBuilder()
        .setAction(payload.action)
        .setPosition(payload.position ?: 0)
        .setInsertNext(payload.insertNext ?: false)
        .setVolume(payload.volume ?: 1f)
        .setServerTime(payload.serverTime ?: 0)

    payload.trackId?.let { builder.setTrackId(it) }
    payload.trackInfo?.let { builder.setTrackInfo(trackInfoToProto(it)) }
    payload.queueTitle?.let { builder.setQueueTitle(it) }
    payload.queue?.forEach { track -> builder.addQueue(trackInfoToProto(track)) }
    return builder.build()
  }

  private fun decodeJsonPayload(msgType: String, payloadBytes: ByteArray): Any? {
    val payloadString = payloadBytes.decodeToString()
    return when (msgType) {
      MessageTypes.ROOM_CREATED -> json.decodeFromString<RoomCreatedPayload>(payloadString)
      MessageTypes.JOIN_REQUEST -> json.decodeFromString<JoinRequestPayload>(payloadString)
      MessageTypes.JOIN_APPROVED -> json.decodeFromString<JoinApprovedPayload>(payloadString)
      MessageTypes.JOIN_REJECTED -> json.decodeFromString<JoinRejectedPayload>(payloadString)
      MessageTypes.USER_JOINED -> json.decodeFromString<UserJoinedPayload>(payloadString)
      MessageTypes.USER_LEFT -> json.decodeFromString<UserLeftPayload>(payloadString)
      MessageTypes.SYNC_PLAYBACK -> json.decodeFromString<PlaybackActionPayload>(payloadString)
      MessageTypes.BUFFER_WAIT -> json.decodeFromString<BufferWaitPayload>(payloadString)
      MessageTypes.BUFFER_COMPLETE -> json.decodeFromString<BufferCompletePayload>(payloadString)
      MessageTypes.ERROR -> json.decodeFromString<ErrorPayload>(payloadString)
      MessageTypes.HOST_CHANGED -> json.decodeFromString<HostChangedPayload>(payloadString)
      MessageTypes.KICKED -> json.decodeFromString<KickedPayload>(payloadString)
      MessageTypes.SYNC_STATE -> json.decodeFromString<SyncStatePayload>(payloadString)
      MessageTypes.RECONNECTED -> json.decodeFromString<ReconnectedPayload>(payloadString)
      MessageTypes.USER_RECONNECTED -> json.decodeFromString<UserReconnectedPayload>(payloadString)
      MessageTypes.USER_DISCONNECTED ->
        json.decodeFromString<UserDisconnectedPayload>(payloadString)
      MessageTypes.SUGGESTION_RECEIVED ->
        json.decodeFromString<SuggestionReceivedPayload>(payloadString)
      MessageTypes.SUGGESTION_APPROVED ->
        json.decodeFromString<SuggestionApprovedPayload>(payloadString)
      MessageTypes.SUGGESTION_REJECTED ->
        json.decodeFromString<SuggestionRejectedPayload>(payloadString)
      MessageTypes.CHAT -> json.decodeFromString<ChatMessagePayload>(payloadString)
      MessageTypes.ROOM_SETTINGS_CHANGED ->
        json.decodeFromString<UpdateRoomSettingsPayload>(payloadString)
      else -> null
    }
  }

  private fun decodeProtobufPayload(msgType: String, payloadBytes: ByteArray): Any? =
    when (msgType) {
      MessageTypes.ROOM_CREATED ->
        Listentogether.RoomCreatedPayload.parseFrom(payloadBytes).let {
          RoomCreatedPayload(it.roomCode, it.userId, it.sessionToken)
        }
      MessageTypes.JOIN_REQUEST ->
        Listentogether.JoinRequestPayload.parseFrom(payloadBytes).let {
          JoinRequestPayload(it.userId, it.username)
        }
      MessageTypes.JOIN_APPROVED ->
        Listentogether.JoinApprovedPayload.parseFrom(payloadBytes).let {
          JoinApprovedPayload(it.roomCode, it.userId, it.sessionToken, protoToRoomState(it.state))
        }
      MessageTypes.JOIN_REJECTED ->
        Listentogether.JoinRejectedPayload.parseFrom(payloadBytes).let {
          JoinRejectedPayload(it.reason)
        }
      MessageTypes.USER_JOINED ->
        Listentogether.UserJoinedPayload.parseFrom(payloadBytes).let {
          UserJoinedPayload(it.userId, it.username)
        }
      MessageTypes.USER_LEFT ->
        Listentogether.UserLeftPayload.parseFrom(payloadBytes).let {
          UserLeftPayload(it.userId, it.username)
        }
      MessageTypes.SYNC_PLAYBACK ->
        protoToPlaybackAction(Listentogether.PlaybackActionPayload.parseFrom(payloadBytes))
      MessageTypes.BUFFER_WAIT ->
        Listentogether.BufferWaitPayload.parseFrom(payloadBytes).let {
          BufferWaitPayload(it.trackId, it.waitingForList)
        }
      MessageTypes.BUFFER_COMPLETE ->
        Listentogether.BufferCompletePayload.parseFrom(payloadBytes).let {
          BufferCompletePayload(it.trackId)
        }
      MessageTypes.ERROR ->
        Listentogether.ErrorPayload.parseFrom(payloadBytes).let {
          ErrorPayload(it.code.toString(), it.message)
        }
      MessageTypes.HOST_CHANGED ->
        Listentogether.HostChangedPayload.parseFrom(payloadBytes).let {
          HostChangedPayload(it.newHostId, it.newHostName)
        }
      MessageTypes.KICKED ->
        Listentogether.KickedPayload.parseFrom(payloadBytes).let { KickedPayload(it.reason) }
      MessageTypes.SYNC_STATE ->
        protoToSyncState(Listentogether.SyncStatePayload.parseFrom(payloadBytes))
      MessageTypes.RECONNECTED ->
        Listentogether.ReconnectedPayload.parseFrom(payloadBytes).let {
          ReconnectedPayload(it.roomCode, it.userId, protoToRoomState(it.state), it.isHost)
        }
      MessageTypes.USER_RECONNECTED ->
        Listentogether.UserReconnectedPayload.parseFrom(payloadBytes).let {
          UserReconnectedPayload(it.userId, it.username)
        }
      MessageTypes.USER_DISCONNECTED ->
        Listentogether.UserDisconnectedPayload.parseFrom(payloadBytes).let {
          UserDisconnectedPayload(it.userId, it.username)
        }
      MessageTypes.SUGGESTION_RECEIVED ->
        Listentogether.SuggestionReceivedPayload.parseFrom(payloadBytes).let {
          SuggestionReceivedPayload(
            it.suggestionId,
            it.fromUserId,
            it.fromUsername,
            protoToTrackInfo(it.trackInfo),
          )
        }
      MessageTypes.SUGGESTION_APPROVED ->
        Listentogether.SuggestionApprovedPayload.parseFrom(payloadBytes).let {
          SuggestionApprovedPayload(it.suggestionId, protoToTrackInfo(it.trackInfo))
        }
      MessageTypes.SUGGESTION_REJECTED ->
        Listentogether.SuggestionRejectedPayload.parseFrom(payloadBytes).let {
          SuggestionRejectedPayload(it.suggestionId, it.reason.takeIf(String::isNotEmpty))
        }
      MessageTypes.ROOM_SETTINGS_CHANGED ->
        Listentogether.UpdateRoomSettingsPayload.parseFrom(payloadBytes).let {
          UpdateRoomSettingsPayload(it.allowParticipantControl)
        }
      else -> null
    }

  private fun protoToPlaybackAction(
    pb: Listentogether.PlaybackActionPayload
  ): PlaybackActionPayload =
    PlaybackActionPayload(
      action = pb.action,
      trackId = pb.trackId.takeIf(String::isNotEmpty),
      position = pb.position.takeIf { it > 0 },
      trackInfo = if (pb.hasTrackInfo()) protoToTrackInfo(pb.trackInfo) else null,
      insertNext = pb.insertNext,
      queue = pb.queueList.map(::protoToTrackInfo),
      queueTitle = pb.queueTitle.takeIf(String::isNotEmpty),
      volume = pb.volume.takeIf { it > 0f },
      serverTime = pb.serverTime.takeIf { it > 0 },
    )

  private fun protoToSyncState(pb: Listentogether.SyncStatePayload): SyncStatePayload =
    SyncStatePayload(
      currentTrack = if (pb.hasCurrentTrack()) protoToTrackInfo(pb.currentTrack) else null,
      isPlaying = pb.isPlaying,
      position = pb.position,
      lastUpdate = pb.lastUpdate,
      queue = pb.queueList.map(::protoToTrackInfo),
      volume = pb.volume.takeIf { it > 0f },
    )

  private fun trackInfoToProto(track: TrackInfo): Listentogether.TrackInfo =
    Listentogether.TrackInfo.newBuilder()
      .setId(track.id)
      .setTitle(track.title)
      .setArtist(track.artist)
      .setAlbum(track.album.orEmpty())
      .setDuration(track.duration)
      .setThumbnail(track.thumbnail.orEmpty())
      .setSuggestedBy(track.suggestedBy.orEmpty())
      .build()

  private fun protoToTrackInfo(proto: Listentogether.TrackInfo): TrackInfo =
    TrackInfo(
      id = proto.id,
      title = proto.title,
      artist = proto.artist,
      album = proto.album.takeIf(String::isNotEmpty),
      duration = proto.duration,
      thumbnail = proto.thumbnail.takeIf(String::isNotEmpty),
      suggestedBy = proto.suggestedBy.takeIf(String::isNotEmpty),
    )

  private fun protoToUserInfo(proto: Listentogether.UserInfo): UserInfo =
    UserInfo(
      userId = proto.userId,
      username = proto.username,
      isHost = proto.isHost,
      isConnected = proto.isConnected,
    )

  private fun protoToRoomState(proto: Listentogether.RoomState): RoomState =
    RoomState(
      roomCode = proto.roomCode,
      hostId = proto.hostId,
      users = proto.usersList.map(::protoToUserInfo),
      currentTrack = if (proto.hasCurrentTrack()) protoToTrackInfo(proto.currentTrack) else null,
      isPlaying = proto.isPlaying,
      position = proto.position,
      lastUpdate = proto.lastUpdate,
      volume = proto.volume,
      queue = proto.queueList.map(::protoToTrackInfo),
      allowParticipantControl = proto.allowParticipantControl,
    )

  @Suppress("UNCHECKED_CAST")
  private fun <T> serializer(value: T): KSerializer<T> =
    when (value) {
      is CreateRoomPayload -> CreateRoomPayload.serializer()
      is JoinRoomPayload -> JoinRoomPayload.serializer()
      is ApproveJoinPayload -> ApproveJoinPayload.serializer()
      is RejectJoinPayload -> RejectJoinPayload.serializer()
      is PlaybackActionPayload -> PlaybackActionPayload.serializer()
      is BufferReadyPayload -> BufferReadyPayload.serializer()
      is KickUserPayload -> KickUserPayload.serializer()
      is SuggestTrackPayload -> SuggestTrackPayload.serializer()
      is ApproveSuggestionPayload -> ApproveSuggestionPayload.serializer()
      is RejectSuggestionPayload -> RejectSuggestionPayload.serializer()
      is ReconnectPayload -> ReconnectPayload.serializer()
      is TransferHostPayload -> TransferHostPayload.serializer()
      is ChatPayload -> ChatPayload.serializer()
      is UpdateRoomSettingsPayload -> UpdateRoomSettingsPayload.serializer()
      else -> throw IllegalArgumentException("Unknown type: ${value!!::class.simpleName}")
    }
      as KSerializer<T>
}
