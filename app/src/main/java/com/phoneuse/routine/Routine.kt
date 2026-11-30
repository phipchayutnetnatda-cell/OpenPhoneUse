package com.phoneuse.routine

import java.time.DayOfWeek
import java.time.LocalTime

/** A place trigger fires on arriving ([ENTER]) or leaving ([EXIT]). */
enum class PlaceEdge(val wire: String) {
    ENTER("enter"),
    EXIT("exit"),
    ;

    companion object {
        fun fromWire(s: String?): PlaceEdge? = entries.firstOrNull { it.wire == s?.trim()?.lowercase() || it.name == s?.trim() }
    }
}

/** Device states a routine can start on; [wire] is the name in routine JSON. */
enum class DeviceKind(val wire: String) {
    CHARGER_CONNECTED("charger"),
    BLUETOOTH_CONNECTED("bluetooth"),
    HEADSET_PLUGGED("headset"),
    WIFI_CONNECTED("wifi"),
    ;

    companion object {
        fun fromWire(s: String?): DeviceKind? = entries.firstOrNull { it.wire == s?.trim()?.lowercase() || it.name == s?.trim() }
    }
}

/** What starts a routine. */
sealed interface Trigger {
    data class Time(val hour: Int, val minute: Int, val days: Set<DayOfWeek> = emptySet()) : Trigger
    data class Place(val name: String, val lat: Double, val lng: Double, val radiusM: Int = Routine.DEFAULT_RADIUS_M, val on: PlaceEdge = PlaceEdge.ENTER) : Trigger
    data class Notification(val packageName: String? = null, val keyword: String? = null) : Trigger
    data class Device(val kind: DeviceKind, val detail: String? = null) : Trigger
    data class BeforeEvent(val minutes: Int) : Trigger
}

/**
 * When a triggered routine may actually run. [days]/[timeFrom]–[timeTo] narrow it (the window may wrap past
 * midnight); [cooldownMin] keeps a trigger that fires again soon from repeating it.
 */
data class Conditions(
    val days: Set<DayOfWeek>? = null,
    val timeFrom: LocalTime? = null,
    val timeTo: LocalTime? = null,
    val onlyWhenUnlocked: Boolean = false,
    val cooldownMin: Int = DEFAULT_COOLDOWN_MIN,
) {
    companion object {
        const val DEFAULT_COOLDOWN_MIN = 60
        const val ONCE_A_DAY = 24 * 60
        const val MAX_COOLDOWN_MIN = 7 * 24 * 60
    }
}

data class RoutineStep(val text: String, val device: Boolean = false)

sealed interface RoutineAction {
    data class Ask(val prompt: String, val needsDevice: Boolean = false, val steps: List<RoutineStep> = emptyList()) : RoutineAction
    data class Notify(val text: String) : RoutineAction
    data class OpenApp(val packageName: String, val label: String? = null) : RoutineAction
}

/**
 * A saved routine. sendWithoutConfirm/sendTo/sendBody remain in the data model for backward-compatible
 * deserialization, but are deliberately ignored: every outbound send must pass the normal confirmation gate.
 */
data class Routine(
    val id: Long = 0,
    val title: String,
    val trigger: Trigger,
    val conditions: Conditions = Conditions(),
    val action: RoutineAction,
    val enabled: Boolean = true,
    val lastRunAt: Long? = null,
    val cooldownFrom: Long? = null,
    val lastResult: String? = null,
    val conversationId: Long? = null,
    val sendWithoutConfirm: Boolean = false,
    val sendTo: String? = null,
    val sendBody: String? = null,
    val sentence: String? = null,
    val cardKey: String? = null,
) {
    /** Always null: routines cannot bypass confirmation for outbound messages. */
    val fixedSend: com.phoneuse.agent.FixedSend?
        get() = null

    val needsDevice: Boolean
        get() = when (action) {
            is RoutineAction.Ask -> action.needsDevice
            is RoutineAction.OpenApp -> true
            is RoutineAction.Notify -> false
        }

    companion object {
        const val MIN_RADIUS_M = 150
        const val DEFAULT_RADIUS_M = 200
        const val MAX_RADIUS_M = 5000
        const val MAX_TITLE = 40
        const val MAX_PROMPT = 1000
        const val MAX_PLACES = 100
    }
}

/** A one-shot app notification (remind_at), kept so it survives a reboot. */
data class Reminder(val id: Long, val at: Long, val text: String)
