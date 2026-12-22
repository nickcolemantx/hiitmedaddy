package com.hiitmedaddy.core.sync

import com.hiitmedaddy.core.model.HrSample
import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.PhaseSegment
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.StepSample
import com.hiitmedaddy.core.timer.SyncSnapshot
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Wearable Data Layer paths and capability names shared by the phone and watch apps. */
object DataLayerPaths {
    /** DataItem (DataClient) holding the preset list for the watch. */
    const val PRESETS = "/hiit/presets"
    const val KEY_PRESETS_JSON = "presets_json"
    /** Stride-length calibration in cm (0 = use Health Services' own estimate). */
    const val KEY_STRIDE_CM = "stride_cm"
    /** [com.hiitmedaddy.core.model.DistanceUnit] name chosen on the phone. */
    const val KEY_UNITS = "units"

    /** Message (MessageClient): [ControlMessage] JSON, both directions. */
    const val CONTROL = "/hiit/control"

    /** Message watch → phone: [LiveStats] JSON, about once a second. */
    const val LIVE_STATS = "/hiit/live"

    /** Message phone → watch asking for the current workout state (e.g. after the phone app restarts). */
    const val REQUEST_STATE = "/hiit/request-state"

    /** Channel (ChannelClient) watch → phone: one [WorkoutUpload] JSON at the end of a workout. */
    const val UPLOAD = "/hiit/upload"

    /** Message phone → watch: upload received and stored, the watch can delete its copy. */
    const val UPLOAD_ACK = "/hiit/upload-ack"

    /** Declared in res/values/wear.xml of each app. */
    const val CAPABILITY_PHONE = "hiit_phone_app"
    const val CAPABILITY_WEAR = "hiit_wear_app"

    /** Deep link that opens the watch app to follow a workout started on the phone. */
    const val FOLLOW_URI = "hiitmedaddy://workout/follow"
}

@Serializable
enum class Device { PHONE, WATCH }

@Serializable
enum class ControlAction { PAUSE, RESUME, SKIP_FORWARD, SKIP_BACK, END, HEARTBEAT }

@Serializable
sealed interface ControlMessage {
    val sessionId: String

    /** A workout started on [origin]. Carries the full interval list so both devices run the same plan. */
    @Serializable
    @SerialName("start")
    data class Start(
        override val sessionId: String,
        val preset: Preset,
        val intervals: List<IntervalStep>,
        val startedAtWallMs: Long,
        val snapshot: SyncSnapshot,
        val origin: Device,
        val sentAtWallMs: Long,
    ) : ControlMessage

    /** Pause/resume/skip/end on [origin], with the sender's timer state right after the action. */
    @Serializable
    @SerialName("update")
    data class Update(
        override val sessionId: String,
        val action: ControlAction,
        val snapshot: SyncSnapshot,
        val origin: Device,
        val sentAtWallMs: Long,
    ) : ControlMessage
}

/** Live sensor values from the watch. */
@Serializable
data class LiveStats(
    val sessionId: String,
    val heartRate: Int? = null,
    val steps: Int? = null,
    val distanceMeters: Double? = null,
    val calories: Double? = null,
    val timestampMs: Long,
)

/** Everything the watch recorded, sent to the phone at the end of a workout. */
@Serializable
data class WorkoutUpload(
    val sessionId: String,
    val preset: Preset,
    val startWallMs: Long,
    val endWallMs: Long,
    val activeMs: Long,
    val completed: Boolean,
    val segments: List<PhaseSegment>,
    val hrSamples: List<HrSample>,
    val stepSamples: List<StepSample>,
    val steps: Int? = null,
    val distanceMeters: Double? = null,
    val calories: Double? = null,
)

object SyncJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind"
    }

    fun encodeControl(msg: ControlMessage): ByteArray =
        json.encodeToString(ControlMessage.serializer(), msg).encodeToByteArray()

    fun decodeControl(bytes: ByteArray): ControlMessage? = runCatching {
        json.decodeFromString(ControlMessage.serializer(), bytes.decodeToString())
    }.getOrNull()

    fun encodeLive(stats: LiveStats): ByteArray =
        json.encodeToString(LiveStats.serializer(), stats).encodeToByteArray()

    fun decodeLive(bytes: ByteArray): LiveStats? = runCatching {
        json.decodeFromString(LiveStats.serializer(), bytes.decodeToString())
    }.getOrNull()

    fun encodeUpload(upload: WorkoutUpload): String =
        json.encodeToString(WorkoutUpload.serializer(), upload)

    fun decodeUpload(text: String): WorkoutUpload? = runCatching {
        json.decodeFromString(WorkoutUpload.serializer(), text)
    }.getOrNull()

    fun encodePresets(presets: List<Preset>): String =
        json.encodeToString(ListSerializer(Preset.serializer()), presets)

    fun decodePresets(text: String): List<Preset> = runCatching {
        json.decodeFromString(ListSerializer(Preset.serializer()), text)
    }.getOrDefault(emptyList())
}

/** Presets as sent to the watch: images stay on the phone in v1. */
fun Preset.forWatch(): Preset = copy(
    work = work.copy(imageUri = null),
    rest = rest.copy(imageUri = null),
    customIntervals = customIntervals?.map { it.copy(imageUri = null) },
)

/** Same, for the interval list in a [ControlMessage.Start]. */
fun List<IntervalStep>.forWatch(): List<IntervalStep> = map { it.copy(imageUri = null) }

/**
 * Moves a received snapshot forward by the time the message spent in transit, using the two
 * devices' wall clocks (normally NTP-synced to well under a second). Ignores implausible deltas.
 */
fun SyncSnapshot.compensated(sentAtWallMs: Long, nowWallMs: Long, totalMs: Long): SyncSnapshot {
    val delta = nowWallMs - sentAtWallMs
    if (paused || finished || delta <= 0 || delta > MAX_TRANSIT_COMPENSATION_MS) return this
    return copy(positionMs = (positionMs + delta).coerceAtMost(totalMs), elapsedMs = elapsedMs + delta)
}

const val MAX_TRANSIT_COMPENSATION_MS = 3_000L
