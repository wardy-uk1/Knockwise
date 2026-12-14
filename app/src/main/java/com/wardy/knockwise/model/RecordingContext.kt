package com.wardy.knockwise.model

import kotlinx.serialization.Serializable

@Serializable
enum class Where(val label: String) {
    ENGINE_BAY("Engine bay"), WHEEL_AREA("Wheel area"), UNDER_CAR("Under the car"),
    CABIN("Inside the cabin"), NOT_SURE("Not sure"),
}

@Serializable
enum class When(val label: String) {
    IDLE("Idle"), REVVING("Revving"), DRIVING("Driving"), BRAKING("Braking"),
    TURNING("Turning"), COLD_START("Cold start"), STARTING("Starting"),
}

@Serializable
enum class ChangesWith(val label: String) {
    ENGINE_SPEED("Engine speed"), ROAD_SPEED("Road speed"), NEITHER("Neither"), NOT_SURE("Not sure"),
}

@Serializable
data class RecordingContext(
    val where: Where? = null,
    val whenHeard: Set<When> = emptySet(),
    val changesWith: ChangesWith? = null,
    val note: String = "",
) {
    /** Human-readable lines for the prompt; skipped answers are left out. */
    fun describe(): List<String> = buildList {
        where?.let { add("Location: ${it.label.lowercase()}") }
        if (whenHeard.isNotEmpty()) {
            add("Heard when: " + When.entries.filter { it in whenHeard }.joinToString(", ") { it.label.lowercase() })
        }
        changesWith?.let { add("Changes with: ${it.label.lowercase()}") }
        if (note.isNotBlank()) add("Note: ${note.trim()}")
    }
}
