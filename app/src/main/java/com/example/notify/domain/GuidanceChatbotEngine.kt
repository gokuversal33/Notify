package com.example.notify.domain

enum class GuidanceShortcutAction {
    NONE,
    OPEN_NOTIFICATION_SETTINGS,
    OPEN_BATTERY_OPTIMIZATION
}

data class FaqEntry(
    val id: String,
    val category: String,
    val question: String,
    val answer: String,
    val keywords: List<String>,
    val shortcutAction: GuidanceShortcutAction = GuidanceShortcutAction.NONE
)

data class ChatbotReply(
    val matchedTopic: String,
    val answer: String,
    val suggestedFollowUps: List<String>,
    val shortcutAction: GuidanceShortcutAction = GuidanceShortcutAction.NONE
)

object GuidanceChatbotEngine {

    private val catalog = listOf(
        FaqEntry(
            id = "roles",
            category = "Roles & Groups",
            question = "What can a Creator, Admin, and Member do in an academic group?",
            answer = "• Creator: Owns the group, shares its Invite Code & QR Code, promotes/demotes Admins, removes members, posts/deletes group tasks, and approves 'Completed' status with remarks. If the Creator leaves, ownership transfers automatically to the earliest-joined remaining member.\n• Admin: Co-leader promoted by the Creator; can post/delete group tasks, update task statuses, and post remarks.\n• Member: Views group tasks and calendar deadlines, receives local Alerts, and moves assigned tasks between 'In progress' and 'To review'.",
            keywords = listOf("role", "creator", "admin", "member", "leader", "permission", "leave", "transfer", "promote")
        ),
        FaqEntry(
            id = "qr-join",
            category = "Joining Groups",
            question = "How do I join a group using a QR Code or Invite Code?",
            answer = "1. Open the Groups tab and tap 'Join Group'.\n2. Tap 'Scan Group QR Code' and point your camera at the QR Code shown on your Creator's Group Details screen.\n3. No camera or using an emulator? Tap 'Copy Code' on Group Details and paste the Invite Code directly into 'Join with Invite Code'.",
            keywords = listOf("qr", "scan", "join", "invite", "code", "uid", "camera")
        ),
        FaqEntry(
            id = "status-remarks",
            category = "Tasks, Statuses & Logs",
            question = "How do task assignment, 3-state statuses, remarks, and history logs work?",
            answer = "When creating a Group Task, a Creator or Admin can assign it to 'All Members' or specific members.\n• Every task tracks 3 states: 'In progress' → 'To review' → 'Completed'.\n• Assigned Members submit 'To review' with a note when ready.\n• A Creator or Admin reviews the task and sets 'Completed' (or returns it to 'In progress') with remarks.\n• Every creation, status change, interval edit, and remark is permanently recorded in the Task History & Remarks Log, and completed tasks automatically stop repeating local Alerts.",
            keywords = listOf("status", "in progress", "review", "completed", "remark", "history", "log", "assign", "task")
        ),
        FaqEntry(
            id = "personal",
            category = "Personal Tasks",
            question = "Are Personal Tasks kept separate from Group Tasks?",
            answer = "Yes. Personal Tasks are stored privately under your own account (/users/{uid}/personalReminders) and appear under the 'Personal' tab on your Dashboard. Group members cannot see your Personal Tasks, and they are excluded from Group Completion Insights.",
            keywords = listOf("personal", "private", "separate", "own")
        ),
        FaqEntry(
            id = "calendar",
            category = "Calendar & Phone Sync",
            question = "Does GroupSync sync with Google Calendar or my phone's calendar?",
            answer = "Per project scope, GroupSync does NOT synchronize with Google Calendar cloud APIs. Instead, open '+' → 'Calendar & Sync' to browse the built-in Monthly Calendar View and export deadlines directly to your phone's local Android Calendar Provider.",
            keywords = listOf("calendar", "sync", "google", "export", "schedule", "month")
        ),
        FaqEntry(
            id = "notifications",
            category = "Alerts & Permissions",
            question = "Why didn't my deadline Alert show up on Android 13 or 14?",
            answer = "Android 13+ requires explicit notification permission. Tap the shortcut below (or go to Settings → Notification Permission Settings) and allow notifications for GroupSync. Scheduled local Alerts also fire offline and automatically restore after a phone reboot.",
            keywords = listOf("notification", "alert", "alarm", "permission", "android 13", "android 14", "sound", "reboot"),
            shortcutAction = GuidanceShortcutAction.OPEN_NOTIFICATION_SETTINGS
        ),
        FaqEntry(
            id = "battery",
            category = "Battery Optimization",
            question = "How do I stop my phone's battery saver from delaying Alerts?",
            answer = "Some phone brands (Samsung, Xiaomi, Oppo/Realme, Vivo) restrict background alarms when battery saver is active. Tap the Battery Optimization shortcut below, select GroupSync, and set battery usage to 'Unrestricted' / 'Don't optimize'.",
            keywords = listOf("battery", "delay", "late", "background", "xiaomi", "samsung", "oppo", "vivo", "optimize", "saver"),
            shortcutAction = GuidanceShortcutAction.OPEN_BATTERY_OPTIMIZATION
        )
    )

    fun faqCatalog(): List<FaqEntry> = catalog

    fun quickPrompts(): List<String> = listOf(
        "Roles & permissions",
        "How to scan QR code",
        "Task statuses & remarks",
        "Personal vs Group tasks",
        "Sync to Phone Calendar",
        "Fix delayed Alerts / Battery"
    )

    fun reply(userQuery: String): ChatbotReply {
        val normalized = userQuery.trim().lowercase()
        if (normalized.isEmpty()) {
            return ChatbotReply(
                matchedTopic = "Welcome to GroupSync Guidance",
                answer = "Hi! Ask me anything about roles (Creator/Admin/Member), QR joining, task statuses & remarks, Personal Tasks, local Phone Calendar sync, or fixing Android notification & battery settings.",
                suggestedFollowUps = quickPrompts().take(4)
            )
        }

        val scored = catalog.map { entry ->
            val keywordHits = entry.keywords.count { kw -> normalized.contains(kw) }
            val questionOverlap = entry.question.lowercase().split(" ")
                .count { word -> word.length > 3 && normalized.contains(word.trim('?', ',', '.')) }
            entry to (keywordHits * 3 + questionOverlap)
        }.maxByOrNull { it.second }

        if (scored != null && scored.second > 0) {
            val best = scored.first
            val nextPrompts = catalog
                .filterNot { it.id == best.id }
                .take(3)
                .map { it.category }
            return ChatbotReply(
                matchedTopic = best.question,
                answer = best.answer,
                suggestedFollowUps = nextPrompts,
                shortcutAction = best.shortcutAction
            )
        }

        return ChatbotReply(
            matchedTopic = "General Guidance",
            answer = "I didn't catch an exact match for '$userQuery', so here is how GroupSync is organized:\n• Dashboard: Switch between Group Tasks and Personal Tasks, search, or filter by 'In progress', 'To review', and 'Completed'.\n• '+' Menu: Add a Task, view Completion & Workload Insights, or open the Monthly Calendar & Phone Calendar Sync.\n• Groups: Create an academic group or join via QR Code / Invite Code.\nTap one of the topics below for step-by-step instructions.",
            suggestedFollowUps = quickPrompts().take(4)
        )
    }
}
