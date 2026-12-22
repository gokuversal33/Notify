package com.example.notify.repositories

import com.example.notify.data.Groups
import kotlinx.coroutines.flow.Flow

interface GroupRepository {
    suspend fun createGroup(groupName: String, description: String = ""): String
    suspend fun joinGroup(groupId: String)
    suspend fun leaveGroup(groupId: String)
    suspend fun getGroupsForCurrentUser(): List<Groups>
    suspend fun getGroupDetails(groupId: String): Groups
    fun observeGroupsForCurrentUser(): Flow<List<Groups>>
    fun observeGroupDetails(groupId: String): Flow<Groups?>
    suspend fun setMemberAdminRole(groupId: String, targetEmail: String, makeAdmin: Boolean)
    suspend fun removeMember(groupId: String, targetEmail: String)
    suspend fun updateGroupInfo(groupId: String, groupName: String, description: String)
    suspend fun deleteGroup(groupId: String)
}
