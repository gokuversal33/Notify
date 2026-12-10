package com.example.notify.data

enum class AlarmStatus(val label: String) {
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed")
}

enum class GroupRole(val label: String) {
    LEADER("Leader"),
    MEMBER("Member")
}

// Mock values, derived from the id so they stay stable between recompositions.
// Replace these with real fields once the data classes have them.
fun mockStatusFor(alarm: Alarms): AlarmStatus =
    if (kotlin.math.abs(alarm.alarmId.toString().hashCode()) % 2 == 0) AlarmStatus.IN_PROGRESS
    else AlarmStatus.COMPLETED

fun mockRoleFor(group: Groups): GroupRole =
    if (kotlin.math.abs(group.groupId.toString().hashCode()) % 3 == 0) GroupRole.LEADER
    else GroupRole.MEMBER

fun mockActiveAlertsFor(group: Groups): Int =
    kotlin.math.abs(group.groupId.toString().hashCode()) % 4

data class MockRemark(val author: String, val time: String, val body: String)

fun mockRemarkFor(alarm: Alarms) = MockRemark(
    author = "Group Leader",
    time = "Yesterday, 4:15 PM",
    body = "Make sure everything is ready before the alarm goes off."
)

fun mockAssignedTo(alarm: Alarms) = "All Members"

fun mockGroupDescription(group: Groups) =
    "Group reminders and deadlines, check-ins and shared tasks for ${group.groupName}."