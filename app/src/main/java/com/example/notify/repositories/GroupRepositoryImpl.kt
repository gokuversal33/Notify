package com.example.notify.repositories

import com.example.notify.alarmManager.AlarmScheduler
import com.example.notify.data.Groups
import com.example.notify.data.generateUniqueId
import com.example.notify.domain.FirestoreSchema
import com.example.notify.domain.GroupMembershipRulesEngine
import com.example.notify.domain.GroupMemberRole
import com.example.notify.domain.GroupOperationException
import com.example.notify.domain.LeaveGroupPlan
import com.example.notify.domain.TaskStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class GroupRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val alarmScheduler: AlarmScheduler
) : GroupRepository {

    private fun groupsCollection() = firestore.collection(FirestoreSchema.GROUPS)

    private fun requireCurrentUserEmail(): String {
        return auth.currentUser?.email?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw GroupOperationException.Unauthenticated()
    }

    private suspend fun countActiveReminders(groupId: String): Int {
        return runCatching {
            val alarmsSnap = groupsCollection()
                .document(groupId)
                .collection(FirestoreSchema.ALARMS)
                .get()
                .await()
            alarmsSnap.documents.count { doc ->
                TaskStatus.fromWire(doc.getString("status")) != TaskStatus.COMPLETED
            }
        }.getOrDefault(0)
    }

    private fun DocumentSnapshot.toCanonicalGroup(activeCount: Int = 0): Groups? {
        if (!exists()) return null
        val parsed = toObject(Groups::class.java) ?: return null
        val resolvedId = parsed.groupId.ifBlank { id }
        val resolvedCount = parsed.members.size.toLong().coerceAtLeast(parsed.memberCount)
        return parsed.copy(
            groupId = resolvedId,
            memberCount = if (parsed.members.isNotEmpty()) parsed.members.size.toLong() else resolvedCount,
            activeReminderCount = activeCount
        )
    }

    private suspend fun findGroupSnapshot(groupId: String): DocumentSnapshot? {
        val cleanId = groupId.trim()
        if (cleanId.isEmpty()) return null
        val direct = groupsCollection().document(cleanId).get().await()
        if (direct.exists()) return direct

        val queried = groupsCollection()
            .whereEqualTo(FirestoreSchema.FIELD_GROUP_ID, cleanId)
            .get()
            .await()
        return queried.documents.firstOrNull()
    }

    override suspend fun getGroupDetails(groupId: String): Groups {
        val cleanId = groupId.trim()
        val snap = findGroupSnapshot(cleanId)
            ?: throw GroupOperationException.GroupNotFound(cleanId)
        val activeCount = countActiveReminders(snap.id)
        return snap.toCanonicalGroup(activeCount)
            ?: throw GroupOperationException.GroupNotFound(cleanId)
    }

    override fun observeGroupDetails(groupId: String): Flow<Groups?> = callbackFlow {
        val cleanId = groupId.trim()
        if (cleanId.isEmpty()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val docRef = groupsCollection().document(cleanId)
        val groupListener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(null)
                return@addSnapshotListener
            }
            launch {
                val count = countActiveReminders(cleanId)
                trySend(snapshot.toCanonicalGroup(count))
            }
        }
        val alarmsListener = docRef.collection(FirestoreSchema.ALARMS)
            .addSnapshotListener { _, _ ->
                launch {
                    val freshSnap = runCatching { docRef.get().await() }.getOrNull()
                    if (freshSnap != null && freshSnap.exists()) {
                        val count = countActiveReminders(cleanId)
                        trySend(freshSnap.toCanonicalGroup(count))
                    }
                }
            }
        awaitClose {
            groupListener.remove()
            alarmsListener.remove()
        }
    }

    override suspend fun createGroup(groupName: String, description: String): String {
        val user = auth.currentUser ?: throw GroupOperationException.Unauthenticated()
        val email = requireCurrentUserEmail()
        val groupId = generateUniqueId()
        val newGroup = GroupMembershipRulesEngine.buildNewGroup(
            groupId = groupId,
            rawName = groupName,
            creatorEmail = email,
            creatorUsername = user.displayName ?: email.substringBefore("@"),
            rawDescription = description
        )
        groupsCollection().document(groupId).set(newGroup).await()
        return groupId
    }

    override suspend fun joinGroup(groupId: String) {
        val email = requireCurrentUserEmail()
        val cleanCode = groupId.trim()
        if (cleanCode.isEmpty()) {
            throw GroupOperationException.Validation("Please enter a Group Invite Code.")
        }
        val snapshot = findGroupSnapshot(cleanCode)
        val existing = snapshot?.toCanonicalGroup()
        val updated = GroupMembershipRulesEngine.planJoinGroup(existing, cleanCode, email)
        val targetDocId = snapshot?.id ?: updated.groupId

        groupsCollection().document(targetDocId).update(
            mapOf(
                FirestoreSchema.FIELD_MEMBERS to updated.members,
                FirestoreSchema.FIELD_MEMBER_COUNT to updated.memberCount
            )
        ).await()
    }

    private suspend fun deleteGroupSubcollections(docId: String) {
        val alarmsRef = groupsCollection().document(docId).collection(FirestoreSchema.ALARMS)
        val alarmsSnap = alarmsRef.get().await()
        for (alarmDoc in alarmsSnap.documents) {
            val historySnap = alarmDoc.reference.collection(FirestoreSchema.HISTORY).get().await()
            for (histDoc in historySnap.documents) {
                histDoc.reference.delete().await()
            }
            alarmDoc.reference.delete().await()
        }
    }

    override suspend fun leaveGroup(groupId: String) {
        val email = requireCurrentUserEmail()
        val snapshot = findGroupSnapshot(groupId)
        val existing = snapshot?.toCanonicalGroup()
        val plan = GroupMembershipRulesEngine.planLeaveGroup(existing, email)
        val docId = snapshot?.id ?: groupId.trim()

        alarmScheduler.cancelGroupAlarms(docId)

        when (plan) {
            is LeaveGroupPlan.DeleteEntireGroup -> {
                deleteGroupSubcollections(docId)
                groupsCollection().document(docId).delete().await()
            }
            is LeaveGroupPlan.UpdateGroup -> {
                val g = plan.updatedGroup
                groupsCollection().document(docId).update(
                    mapOf(
                        FirestoreSchema.FIELD_MEMBERS to g.members,
                        FirestoreSchema.FIELD_MEMBER_COUNT to g.memberCount,
                        FirestoreSchema.FIELD_CREATOR_EMAIL to g.creatorEmail,
                        FirestoreSchema.FIELD_ADMIN_EMAILS to g.adminEmails
                    )
                ).await()
            }
        }
    }

    override suspend fun setMemberAdminRole(
        groupId: String,
        targetEmail: String,
        makeAdmin: Boolean
    ) {
        val actorEmail = requireCurrentUserEmail()
        val snapshot = findGroupSnapshot(groupId)
            ?: throw GroupOperationException.GroupNotFound(groupId)
        val existing = snapshot.toCanonicalGroup()
            ?: throw GroupOperationException.GroupNotFound(groupId)
        val updated = GroupMembershipRulesEngine.planSetAdminRole(
            existing = existing,
            actorEmail = actorEmail,
            targetEmail = targetEmail,
            makeAdmin = makeAdmin
        )
        groupsCollection().document(snapshot.id)
            .update(FirestoreSchema.FIELD_ADMIN_EMAILS, updated.adminEmails)
            .await()
    }

    override suspend fun removeMember(groupId: String, targetEmail: String) {
        val actorEmail = requireCurrentUserEmail()
        val snapshot = findGroupSnapshot(groupId)
            ?: throw GroupOperationException.GroupNotFound(groupId)
        val existing = snapshot.toCanonicalGroup()
            ?: throw GroupOperationException.GroupNotFound(groupId)
        val updated = GroupMembershipRulesEngine.planRemoveMember(
            existing = existing,
            actorEmail = actorEmail,
            targetEmail = targetEmail
        )
        groupsCollection().document(snapshot.id).update(
            mapOf(
                FirestoreSchema.FIELD_MEMBERS to updated.members,
                FirestoreSchema.FIELD_MEMBER_COUNT to updated.memberCount,
                FirestoreSchema.FIELD_ADMIN_EMAILS to updated.adminEmails
            )
        ).await()
    }

    override suspend fun updateGroupInfo(groupId: String, groupName: String, description: String) {
        val actorEmail = requireCurrentUserEmail()
        val snapshot = findGroupSnapshot(groupId)
            ?: throw GroupOperationException.GroupNotFound(groupId)
        val existing = snapshot.toCanonicalGroup()
            ?: throw GroupOperationException.GroupNotFound(groupId)
        if (existing.roleFor(actorEmail) != GroupMemberRole.CREATOR) {
            throw GroupOperationException.PermissionDenied("Only the group Creator can edit group details.")
        }
        val cleanName = GroupMembershipRulesEngine.validateGroupName(groupName)
        groupsCollection().document(snapshot.id).update(
            mapOf(
                FirestoreSchema.FIELD_GROUP_NAME to cleanName,
                "description" to description.trim()
            )
        ).await()
    }

    override suspend fun deleteGroup(groupId: String) {
        val actorEmail = requireCurrentUserEmail()
        val snapshot = findGroupSnapshot(groupId)
            ?: throw GroupOperationException.GroupNotFound(groupId)
        val existing = snapshot.toCanonicalGroup()
            ?: throw GroupOperationException.GroupNotFound(groupId)
        if (existing.roleFor(actorEmail) != GroupMemberRole.CREATOR) {
            throw GroupOperationException.PermissionDenied("Only the group Creator can delete this group.")
        }
        alarmScheduler.cancelGroupAlarms(snapshot.id)
        deleteGroupSubcollections(snapshot.id)
        groupsCollection().document(snapshot.id).delete().await()
    }

    override suspend fun getGroupsForCurrentUser(): List<Groups> {
        val email = requireCurrentUserEmail()
        val querySnapshot = groupsCollection()
            .whereArrayContains(FirestoreSchema.FIELD_MEMBERS, email)
            .get()
            .await()

        return querySnapshot.documents.mapNotNull { doc ->
            val activeCount = countActiveReminders(doc.id)
            doc.toCanonicalGroup(activeCount)
        }
    }

    override fun observeGroupsForCurrentUser(): Flow<List<Groups>> = callbackFlow {
        val email = auth.currentUser?.email?.trim()
        if (email.isNullOrEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = groupsCollection()
            .whereArrayContains(FirestoreSchema.FIELD_MEMBERS, email)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    return@addSnapshotListener
                }
                launch {
                    val groups = snapshot.documents.mapNotNull { doc ->
                        val activeCount = countActiveReminders(doc.id)
                        doc.toCanonicalGroup(activeCount)
                    }
                    trySend(groups)
                }
            }
        awaitClose { registration.remove() }
    }
}
