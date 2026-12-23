package com.example.notify.repositories

import android.util.Log
import com.example.notify.data.AlarmGroup
import com.example.notify.data.Alarms
import com.example.notify.data.Groups
import com.example.notify.data.generateUniqueId
import com.example.notify.domain.FirestoreSchema
import com.example.notify.domain.GroupMemberRole
import com.example.notify.domain.GroupOperationException
import com.example.notify.domain.HistoryAction
import com.example.notify.domain.ReminderLifecycleRulesEngine
import com.example.notify.domain.TaskHistoryEntry
import com.example.notify.domain.TaskStatus
import com.example.notify.uiState.GroupsResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class AlarmRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : AlarmRepository {

    private fun groupsCol() = firestore.collection(FirestoreSchema.GROUPS)

    private fun personalCol(uid: String) = firestore.collection(FirestoreSchema.USERS)
        .document(uid)
        .collection(FirestoreSchema.PERSONAL_REMINDERS)

    private fun isPersonalScope(groupId: String?): Boolean {
        return groupId == null || groupId.equals("personal", ignoreCase = true) || groupId.isBlank()
    }

    private fun resolveAlarmDocRef(groupId: String, alarmId: String): DocumentReference? {
        return if (isPersonalScope(groupId)) {
            val uid = auth.currentUser?.uid ?: return null
            personalCol(uid).document(alarmId)
        } else {
            groupsCol().document(groupId).collection(FirestoreSchema.ALARMS).document(alarmId)
        }
    }

    private fun DocumentSnapshot.toCanonicalAlarm(
        groupIdOverride: String,
        personalFlag: Boolean
    ): Alarms? {
        if (!exists()) return null
        val alarmId = getString("alarmId")?.takeIf { it.isNotBlank() } ?: id
        val title = getString("title") ?: ""
        val description = getString("description") ?: ""
        val hour = getLong("hour")?.toInt() ?: 0
        val minute = getLong("minute")?.toInt() ?: 0
        val endHour = getLong("endHour")?.toInt() ?: 0
        val endMinute = getLong("endMinute")?.toInt() ?: 0
        val dateDisplay = getString("dateDisplay") ?: ""
        val endDateDisplay = getString("endDateDisplay") ?: ""
        val dInMillis = getLong("dInMillis") ?: 0L
        val endDInMillis = getLong("endDInMillis") ?: 0L
        val groupDisp = if (personalFlag) "Personal" else (getString("groupDisp") ?: "")
        val resolvedGroupId = if (personalFlag) "personal" else (getString("currentGroupId")?.ifBlank { groupIdOverride } ?: groupIdOverride)
        val intervalDays = (getLong("intervalDays") ?: getLong("intervalDay"))?.toInt() ?: 0
        val intervalHours = (getLong("intervalHours") ?: getLong("intervalHour"))?.toInt() ?: 0
        val intervalMinutes = (getLong("intervalMinutes") ?: getLong("intervalMinute"))?.toInt() ?: 0
        val intervalInMillis = getLong("intervalInMillis") ?: 0L
        val startTimeInMillis = getLong("startTimeInMillis") ?: 0L
        val endTimeInMillis = getLong("endTimeInMillis") ?: 0L
        val status = getString("status") ?: TaskStatus.IN_PROGRESS.name
        val rawAssignees = get("assignees") as? List<*>
        val assignees = rawAssignees?.mapNotNull { it as? String } ?: emptyList()
        val latestRemark = getString("latestRemark") ?: ""
        val latestRemarkAuthor = getString("latestRemarkAuthor") ?: ""
        val latestRemarkTimeMillis = getLong("latestRemarkTimeMillis") ?: 0L
        val createdByEmail = getString("createdByEmail") ?: ""
        val createdAtMillis = getLong("createdAtMillis") ?: 0L
        val isPersonal = getBoolean("isPersonal") ?: personalFlag

        return Alarms(
            alarmId = alarmId,
            title = title,
            description = description,
            hour = hour,
            minute = minute,
            endHour = endHour,
            endMinute = endMinute,
            dateDisplay = dateDisplay,
            endDateDisplay = endDateDisplay,
            dInMillis = dInMillis,
            endDInMillis = endDInMillis,
            groupDisp = groupDisp,
            currentGroupId = resolvedGroupId,
            intervalDays = intervalDays,
            intervalHours = intervalHours,
            intervalMinutes = intervalMinutes,
            intervalInMillis = intervalInMillis,
            startTimeInMillis = startTimeInMillis,
            endTimeInMillis = endTimeInMillis,
            status = status,
            assignees = assignees,
            latestRemark = latestRemark,
            latestRemarkAuthor = latestRemarkAuthor,
            latestRemarkTimeMillis = latestRemarkTimeMillis,
            createdByEmail = createdByEmail,
            createdAtMillis = createdAtMillis,
            isPersonal = isPersonal
        )
    }

    override suspend fun saveAlarm(alarms: Alarms, selectedGroupId: String?) {
        val currentUser = auth.currentUser ?: throw GroupOperationException.Unauthenticated()
        val actorEmail = currentUser.email?.trim().orEmpty()
        val now = System.currentTimeMillis()
        val personal = alarms.isPersonal || isPersonalScope(selectedGroupId)
        val groupKey = if (personal) "personal" else selectedGroupId.orEmpty().trim()

        val validationError = ReminderLifecycleRulesEngine.validateDraft(
            title = alarms.title,
            startTimeInMillis = alarms.startTimeInMillis,
            endTimeInMillis = alarms.endTimeInMillis,
            intervalInMillis = alarms.intervalInMillis,
            isPersonal = personal,
            selectedGroupId = groupKey
        )
        if (validationError != null) {
            throw GroupOperationException.Validation(validationError)
        }

        val actorRole = if (personal) {
            GroupMemberRole.CREATOR
        } else {
            val role = getUserRoleInGroup(groupKey)
            if (!role.canManageReminders) {
                throw GroupOperationException.PermissionDenied("Only a group Creator or Admin can post group reminders.")
            }
            role
        }

        val enriched = alarms.copy(
            title = alarms.title.trim(),
            description = alarms.description.trim(),
            currentGroupId = groupKey,
            groupDisp = if (personal) "Personal" else alarms.groupDisp,
            createdByEmail = actorEmail,
            createdAtMillis = now,
            isPersonal = personal
        )

        val docRef = resolveAlarmDocRef(groupKey, enriched.alarmId)
            ?: throw GroupOperationException.Unauthenticated()
        docRef.set(enriched).await()

        val historyId = generateUniqueId()
        val historyEntry = ReminderLifecycleRulesEngine.buildCreationHistoryEntry(
            entryId = historyId,
            alarm = enriched,
            actorEmail = actorEmail,
            actorRole = actorRole,
            nowMillis = now
        )
        docRef.collection(FirestoreSchema.HISTORY).document(historyId).set(historyEntry).await()
    }

    override suspend fun getGroupsForUser(): GroupsResult {
        return try {
            val userEmail = auth.currentUser?.email?.trim()
            if (!userEmail.isNullOrEmpty()) {
                val querySnapshot = groupsCol()
                    .whereArrayContains(FirestoreSchema.FIELD_MEMBERS, userEmail)
                    .get()
                    .await()

                val manageableGroups = querySnapshot.documents.mapNotNull { doc ->
                    val group = doc.toObject(Groups::class.java) ?: return@mapNotNull null
                    val resolvedId = group.groupId.ifBlank { doc.id }
                    if (group.roleFor(userEmail).canManageReminders) {
                        AlarmGroup(resolvedId, group.groupName)
                    } else {
                        null
                    }
                }
                GroupsResult.Success(manageableGroups)
            } else {
                GroupsResult.Failure(IllegalStateException("User not authenticated"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting manageable groups", e)
            GroupsResult.Failure(e)
        }
    }

    override suspend fun getGroupMembers(groupId: String): List<String> {
        if (isPersonalScope(groupId)) return emptyList()
        return runCatching {
            val snap = groupsCol().document(groupId.trim()).get().await()
            val group = snap.toObject(Groups::class.java)
            group?.members ?: emptyList()
        }.getOrDefault(emptyList())
    }

    override suspend fun getAlarmsForUser(): List<Alarms> {
        val currentUserEmail = auth.currentUser?.email?.trim() ?: return emptyList()
        val alarms = mutableListOf<Alarms>()
        try {
            val groupsSnap = groupsCol()
                .whereArrayContains(FirestoreSchema.FIELD_MEMBERS, currentUserEmail)
                .get()
                .await()

            for (groupDoc in groupsSnap.documents) {
                val groupId = groupDoc.id
                val alarmsSnap = groupsCol().document(groupId)
                    .collection(FirestoreSchema.ALARMS)
                    .get()
                    .await()
                for (alarmDoc in alarmsSnap.documents) {
                    alarmDoc.toCanonicalAlarm(groupId, personalFlag = false)?.let { alarms.add(it) }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting group alarms", e)
        }
        return alarms.sortedBy { it.endTimeInMillis }
    }

    override suspend fun getPersonalAlarmsForUser(): List<Alarms> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        return runCatching {
            val snap = personalCol(uid).get().await()
            snap.documents.mapNotNull { it.toCanonicalAlarm("personal", personalFlag = true) }
                .sortedBy { it.endTimeInMillis }
        }.getOrDefault(emptyList())
    }

    override fun observeAlarmsForUser(): Flow<List<Alarms>> = callbackFlow {
        val email = auth.currentUser?.email?.trim()
        if (email.isNullOrEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val perGroupAlarms = linkedMapOf<String, List<Alarms>>()
        val subListeners = linkedMapOf<String, ListenerRegistration>()

        fun emitMerged() {
            val merged = perGroupAlarms.values.flatten().sortedBy { it.endTimeInMillis }
            trySend(merged)
        }

        val groupRegistration = groupsCol()
            .whereArrayContains(FirestoreSchema.FIELD_MEMBERS, email)
            .addSnapshotListener { groupSnapshot, error ->
                if (error != null || groupSnapshot == null) return@addSnapshotListener

                val activeGroupIds = groupSnapshot.documents.mapTo(linkedSetOf()) { it.id }
                val removedIds = subListeners.keys - activeGroupIds
                removedIds.forEach { removedId ->
                    subListeners.remove(removedId)?.remove()
                    perGroupAlarms.remove(removedId)
                }
                if (activeGroupIds.isEmpty()) {
                    emitMerged()
                }
                activeGroupIds.forEach { gid ->
                    if (!subListeners.containsKey(gid)) {
                        val reg = groupsCol().document(gid)
                            .collection(FirestoreSchema.ALARMS)
                            .addSnapshotListener { alarmsSnap, alarmErr ->
                                if (alarmErr != null || alarmsSnap == null) return@addSnapshotListener
                                perGroupAlarms[gid] = alarmsSnap.documents.mapNotNull {
                                    it.toCanonicalAlarm(gid, personalFlag = false)
                                }
                                emitMerged()
                            }
                        subListeners[gid] = reg
                    }
                }
            }

        awaitClose {
            groupRegistration.remove()
            subListeners.values.forEach { it.remove() }
            subListeners.clear()
        }
    }

    override fun observePersonalAlarmsForUser(): Flow<List<Alarms>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = personalCol(uid).addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) return@addSnapshotListener
            val items = snapshot.documents
                .mapNotNull { it.toCanonicalAlarm("personal", personalFlag = true) }
                .sortedBy { it.endTimeInMillis }
            trySend(items)
        }
        awaitClose { reg.remove() }
    }

    override suspend fun getAlarmById(currentGroupId: String, alarmId: String): Alarms? {
        return try {
            val personal = isPersonalScope(currentGroupId)
            val docRef = resolveAlarmDocRef(currentGroupId, alarmId) ?: return null
            val snap = docRef.get().await()
            snap.toCanonicalAlarm(currentGroupId, personalFlag = personal)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting alarm by ID", e)
            null
        }
    }

    override fun observeAlarmById(currentGroupId: String, alarmId: String): Flow<Alarms?> = callbackFlow {
        val personal = isPersonalScope(currentGroupId)
        val docRef = resolveAlarmDocRef(currentGroupId, alarmId)
        if (docRef == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            if (snapshot == null || !snapshot.exists()) {
                trySend(null)
            } else {
                trySend(snapshot.toCanonicalAlarm(currentGroupId, personalFlag = personal))
            }
        }
        awaitClose { reg.remove() }
    }

    override fun observeAlarmHistory(
        currentGroupId: String,
        alarmId: String
    ): Flow<List<TaskHistoryEntry>> = callbackFlow {
        val docRef = resolveAlarmDocRef(currentGroupId, alarmId)
        if (docRef == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = docRef.collection(FirestoreSchema.HISTORY)
            .orderBy("timestampMillis", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val entries = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(TaskHistoryEntry::class.java)?.copy(
                        entryId = doc.id
                    )
                }
                trySend(entries)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun updateStatusAndRemark(
        currentGroupId: String,
        alarmId: String,
        newStatus: TaskStatus,
        remark: String
    ) {
        val actorEmail = auth.currentUser?.email?.trim().orEmpty()
        if (actorEmail.isEmpty()) throw GroupOperationException.Unauthenticated()

        val existing = getAlarmById(currentGroupId, alarmId)
            ?: throw GroupOperationException.Validation("Reminder no longer exists.")
        val role = if (existing.isPersonal) {
            GroupMemberRole.CREATOR
        } else {
            getUserRoleInGroup(currentGroupId)
        }
        val now = System.currentTimeMillis()
        val entryId = generateUniqueId()
        val plan = ReminderLifecycleRulesEngine.planStatusAndRemarkUpdate(
            existing = existing,
            actorEmail = actorEmail,
            actorRole = role,
            targetStatus = newStatus,
            rawRemark = remark,
            entryId = entryId,
            nowMillis = now
        )

        val docRef = resolveAlarmDocRef(currentGroupId, alarmId)
            ?: throw GroupOperationException.Unauthenticated()

        if (existing.isPersonal || role.canManageReminders) {
            docRef.update(
                mapOf(
                    "status" to plan.updatedAlarm.status,
                    "latestRemark" to plan.updatedAlarm.latestRemark,
                    "latestRemarkAuthor" to plan.updatedAlarm.latestRemarkAuthor,
                    "latestRemarkTimeMillis" to plan.updatedAlarm.latestRemarkTimeMillis
                )
            ).await()
        } else {
            docRef.update(mapOf("status" to plan.updatedAlarm.status)).await()
        }

        docRef.collection(FirestoreSchema.HISTORY)
            .document(entryId)
            .set(plan.historyEntry)
            .await()
    }

    override suspend fun updateAlarmInterval(
        currentGroupId: String,
        alarmId: String,
        days: Int,
        hours: Int,
        minutes: Int
    ) {
        val actorEmail = auth.currentUser?.email?.trim().orEmpty()
        if (actorEmail.isEmpty()) throw GroupOperationException.Unauthenticated()
        val personal = isPersonalScope(currentGroupId)
        val role = if (personal) GroupMemberRole.CREATOR else getUserRoleInGroup(currentGroupId)
        if (!personal && !role.canManageReminders) {
            throw GroupOperationException.PermissionDenied("Only a Creator or Admin can edit alert intervals.")
        }

        val intervalMillis = (days * 24L * 3600_000L) + (hours * 3600_000L) + (minutes * 60_000L)
        val docRef = resolveAlarmDocRef(currentGroupId, alarmId)
            ?: throw GroupOperationException.Unauthenticated()

        docRef.update(
            mapOf(
                "intervalDays" to days,
                "intervalHours" to hours,
                "intervalMinutes" to minutes,
                "intervalInMillis" to intervalMillis
            )
        ).await()

        val entryId = generateUniqueId()
        val summary = if (intervalMillis <= 0L) {
            "Disabled repeat interval (single deadline Alert)"
        } else {
            "Set repeat interval to ${days}d ${hours}h ${minutes}m"
        }
        val historyEntry = TaskHistoryEntry(
            entryId = entryId,
            alarmId = alarmId,
            action = HistoryAction.EDITED.name,
            actorEmail = actorEmail,
            actorRole = if (personal) "Personal" else role.label,
            remark = summary,
            timestampMillis = System.currentTimeMillis()
        )
        docRef.collection(FirestoreSchema.HISTORY).document(entryId).set(historyEntry).await()
    }

    override suspend fun deleteAlarm(alarmId: String, groupId: String) {
        val personal = isPersonalScope(groupId)
        if (!personal && !getUserRoleInGroup(groupId).canManageReminders) {
            throw GroupOperationException.PermissionDenied("Only a Creator or Admin can delete group reminders.")
        }
        val docRef = resolveAlarmDocRef(groupId, alarmId) ?: return
        val historySnap = runCatching { docRef.collection(FirestoreSchema.HISTORY).get().await() }.getOrNull()
        historySnap?.documents?.forEach { it.reference.delete().await() }
        docRef.delete().await()
    }

    override suspend fun getUserRoleInGroup(currentGroupId: String): GroupMemberRole {
        if (isPersonalScope(currentGroupId)) return GroupMemberRole.CREATOR
        val email = auth.currentUser?.email?.trim() ?: return GroupMemberRole.MEMBER
        return try {
            val snap = groupsCol().document(currentGroupId.trim()).get().await()
            val group = snap.toObject(Groups::class.java)
            group?.roleFor(email) ?: GroupMemberRole.MEMBER
        } catch (e: Exception) {
            Log.e(TAG, "Error resolving user role in group", e)
            GroupMemberRole.MEMBER
        }
    }

    override suspend fun isUserAdmin(currentGroupId: String): Boolean {
        return getUserRoleInGroup(currentGroupId).canManageReminders
    }

    companion object {
        const val TAG = "AlarmRepositoryImpl"
    }
}
