package com.example.notify.screens.Settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.DetailHeader
import com.example.notify.composables.NavigationBar
import com.example.notify.composables.openAppNotificationSettings
import com.example.notify.composables.openBatteryOptimizationSettings
import com.example.notify.domain.GuidanceChatbotEngine
import com.example.notify.domain.GuidanceShortcutAction
import com.example.notify.ui.theme.fontFamily

private data class ChatBubbleMessage(
    val fromUser: Boolean,
    val title: String,
    val body: String,
    val shortcut: GuidanceShortcutAction = GuidanceShortcutAction.NONE
)

@Composable
fun GuideScreen(navController: NavController) {
    val context = LocalContext.current
    val purple = colorResource(id = R.color.purpleMain)
    var inputText by remember { mutableStateOf("") }

    val welcome = remember { GuidanceChatbotEngine.reply("") }
    val messages = remember {
        mutableStateListOf(
            ChatBubbleMessage(
                fromUser = false,
                title = welcome.matchedTopic,
                body = welcome.answer
            )
        )
    }

    val listState = rememberLazyListState()

    // Each question adds two messages. Scroll to the question so its answer starts in view.
    LaunchedEffect(messages.size) {
        if (messages.size > 1) listState.animateScrollToItem(messages.lastIndex - 1)
    }

    fun sendQuery(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        messages.add(ChatBubbleMessage(fromUser = true, title = "You", body = clean))
        val botReply = GuidanceChatbotEngine.reply(clean)
        messages.add(
            ChatBubbleMessage(
                fromUser = false,
                title = botReply.matchedTopic,
                body = botReply.answer,
                shortcut = botReply.shortcutAction
            )
        )
    }

    Surface(
        color = purple,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailHeader(
                title = "System Guidance Assistant",
                onBack = { navController.popBackStack() }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FC))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GuidanceChatbotEngine.quickPrompts().forEach { prompt ->
                        Text(
                            text = prompt,
                            fontSize = 12.sp,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = purple,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(1.dp, purple.copy(alpha = 0.35f), CircleShape)
                                .clickable { sendQuery(prompt) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages) { msg ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (msg.fromUser) Alignment.End else Alignment.Start
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.88f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (msg.fromUser) purple else Color.White)
                                    .border(
                                        width = 1.dp,
                                        color = if (msg.fromUser) purple else Color(0xFFE5E7EB),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .padding(12.dp)
                            ) {
                                if (!msg.fromUser) {
                                    Text(
                                        text = msg.title,
                                        fontSize = 12.sp,
                                        fontFamily = fontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = purple,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                                Text(
                                    text = msg.body,
                                    fontSize = 13.sp,
                                    fontFamily = fontFamily,
                                    color = if (msg.fromUser) Color.White else Color(0xFF1F2937)
                                )
                                when (msg.shortcut) {
                                    GuidanceShortcutAction.OPEN_NOTIFICATION_SETTINGS -> {
                                        OutlinedButton(
                                            onClick = { openAppNotificationSettings(context) },
                                            modifier = Modifier.padding(top = 8.dp)
                                        ) {
                                            Text("Open Notification Settings", fontSize = 12.sp)
                                        }
                                    }
                                    GuidanceShortcutAction.OPEN_BATTERY_OPTIMIZATION -> {
                                        OutlinedButton(
                                            onClick = { openBatteryOptimizationSettings(context) },
                                            modifier = Modifier.padding(top = 8.dp)
                                        ) {
                                            Text("Open Battery Optimization Settings", fontSize = 12.sp)
                                        }
                                    }
                                    GuidanceShortcutAction.NONE -> Unit
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text("Ask about QR join, roles, tasks, battery...", fontSize = 13.sp, fontFamily = fontFamily)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = inputText.trim().isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = purple),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            sendQuery(inputText)
                            inputText = ""
                        }
                    ) {
                        Text("Ask", fontFamily = fontFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }

            NavigationBar(navController = navController)
        }
    }
}
