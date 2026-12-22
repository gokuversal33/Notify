package com.example.notify.screens.group

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.Chip
import com.example.notify.composables.DetailCard
import com.example.notify.composables.DetailHeader
import com.example.notify.composables.SectionLabel
import com.example.notify.data.Groups
import com.example.notify.domain.GroupMemberRole
import com.example.notify.ui.theme.fontFamily
import com.example.notify.uiState.LeaveGroupState
import com.example.notify.viewModels.GroupInfoViewModel
import com.google.firebase.auth.FirebaseAuth

@Composable
fun GroupInfoScreen(
    groupId: String,
    navController: NavController,
    viewModel: GroupInfoViewModel = hiltViewModel()
) {
    val groupDetails by viewModel.groupDetails.observeAsState()
    val leaveGroupState by viewModel.leaveGroupState.observeAsState(LeaveGroupState.Idle)

    LaunchedEffect(Unit) {
        viewModel.getGroupDetails(groupId)
    }

    Surface(
        color = colorResource(id = R.color.purpleMain),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailHeader(
                title = "Group Details",
                onBack = { navController.popBackStack() }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FC))
            ) {
                val group = groupDetails
                if (group == null) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = colorResource(id = R.color.purpleMain)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        GroupDetails(group)

                        // Leave group (existing behaviour)
                        if (leaveGroupState is LeaveGroupState.Loading) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = colorResource(id = R.color.purpleMain))
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFFFEE2E2))
                                    .border(1.dp, Color(0xFFFECACA), RoundedCornerShape(14.dp))
                                    .clickable { viewModel.leaveGroup(groupId, navController = navController) }
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Leave Group",
                                    color = Color(0xFFDC2626),
                                    fontSize = 15.sp,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GroupDetails(group: Groups) {
    val purple = colorResource(id = R.color.purpleMain)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val currentUserEmail = remember { FirebaseAuth.getInstance().currentUser?.email }
    val role = group.roleFor(currentUserEmail)
    val canManageGroup = role == GroupMemberRole.CREATOR

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {

        // Group info, invite code and QR
        DetailCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = group.groupName,
                    fontSize = 20.sp,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2937),
                    modifier = Modifier.weight(1f)
                )
                if (role != GroupMemberRole.MEMBER) {
                    Chip(role.label, purple.copy(alpha = 0.12f), purple)
                } else {
                    Chip(role.label, Color(0xFFF1F2F4), Color(0xFF6B7280))
                }
            }
            Text(
                text = group.summaryDescription(),
                fontSize = 13.sp,
                fontFamily = fontFamily,
                color = Color(0xFF6B7280),
                modifier = Modifier.padding(top = 8.dp)
            )

            // Invite code (the group id, which is what joining uses)
            Row(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF8F9FC))
                    .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "INVITE CODE",
                        fontSize = 11.sp,
                        fontFamily = fontFamily,
                        color = Color(0xFF6B7280)
                    )
                    Text(
                        text = group.groupId,
                        fontSize = 14.sp,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        color = purple,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Text(
                    text = "Copy Code",
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = purple,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(purple.copy(alpha = 0.10f))
                        .border(1.dp, purple.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString(group.groupId))
                            Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            // QR placeholder (decorative, not a real scannable code)
            Column(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFFAF5FF))
                    .border(1.dp, Color(0xFFE9D5FF), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.5.dp, Color(0xFFD8B4FE), RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    QrPlaceholder(seed = group.groupId, color = purple)
                }
                Text(
                    text = "Group QR Code",
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1F2937),
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    text = "Scan this QR code to join ${group.groupName}",
                    fontSize = 12.sp,
                    fontFamily = fontFamily,
                    color = Color(0xFF6B7280),
                    textAlign = TextAlign.Center
                )
            }
        }

        // Members
        DetailCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Members", modifier = Modifier.weight(1f))
                Text(
                    text = "${group.members.size} members",
                    fontSize = 12.sp,
                    fontFamily = fontFamily,
                    color = Color(0xFF6B7280)
                )
            }
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                group.members.forEach { member ->
                    val memberRole = group.roleFor(member)
                    MemberRow(
                        name = member,
                        memberRole = memberRole,
                        showAdminActions = canManageGroup && memberRole != GroupMemberRole.CREATOR
                    )
                }
            }
        }

        // Creator controls (shown only to group Creator)
        if (canManageGroup) {
            DetailCard {
                SectionLabel("Admin Privileges")
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF8F9FC))
                        .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(10.dp))
                        .clickable { /* TODO: edit group info */ }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Edit Group Info",
                        fontSize = 14.sp,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1F2937)
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFEE2E2))
                        .border(1.dp, Color(0xFFFECACA), RoundedCornerShape(10.dp))
                        .clickable { /* TODO: delete group */ }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Delete Group",
                        fontSize = 14.sp,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFEF4444)
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberRow(
    name: String,
    memberRole: GroupMemberRole,
    showAdminActions: Boolean
) {
    val purple = colorResource(id = R.color.purpleMain)
    val initials = name.trim().split(" ", ".", "_")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF8F9FC))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(purple.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                fontSize = 13.sp,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                color = purple
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
        ) {
            Text(
                text = name,
                fontSize = 14.sp,
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1F2937)
            )
            Text(
                text = memberRole.label,
                fontSize = 12.sp,
                fontFamily = fontFamily,
                color = Color(0xFF6B7280)
            )
        }
        if (memberRole == GroupMemberRole.CREATOR) {
            Chip("Creator", purple.copy(alpha = 0.12f), purple)
        } else if (memberRole == GroupMemberRole.ADMIN && !showAdminActions) {
            Chip("Admin", purple.copy(alpha = 0.12f), purple)
        } else if (showAdminActions) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallAction("Make Admin", Color.White, Color(0xFF1F2937), Color(0xFFE5E7EB)) { /* TODO */ }
                SmallAction("Remove", Color(0xFFFEE2E2), Color(0xFFEF4444), Color(0xFFFECACA)) { /* TODO */ }
            }
        }
    }
}

@Composable
private fun SmallAction(
    label: String,
    background: Color,
    textColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    Text(
        text = label,
        fontSize = 11.sp,
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        color = textColor,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    )
}

/** Draws a QR-looking pattern from the seed. Decorative only. */
@Composable
private fun QrPlaceholder(seed: String, color: Color) {
    Canvas(modifier = Modifier.size(104.dp)) {
        val n = 11
        val cell = size.width / n
        val rnd = java.util.Random(seed.hashCode().toLong())
        for (r in 0 until n) {
            for (c in 0 until n) {
                val inTopLeft = r < 3 && c < 3
                val inTopRight = r < 3 && c >= n - 3
                val inBottomLeft = r >= n - 3 && c < 3
                val filled = if (inTopLeft || inTopRight || inBottomLeft) {
                    val rr = if (r >= n - 3) r - (n - 3) else r
                    val cc = if (c >= n - 3) c - (n - 3) else c
                    !(rr == 1 && cc == 1)
                } else {
                    rnd.nextBoolean()
                }
                if (filled) {
                    drawRect(
                        color = color,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell)
                    )
                }
            }
        }
    }
}