package com.example.notify.screens.Settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.Chip
import com.example.notify.composables.DetailCard
import com.example.notify.composables.DetailHeader
import com.example.notify.composables.NavigationBar
import com.example.notify.composables.SectionLabel
import com.example.notify.domain.GuidanceChatbotEngine
import com.example.notify.navigation.Screens
import com.example.notify.ui.theme.fontFamily

@Composable
fun FAQsScreen(navController: NavController) {
    val purple = colorResource(id = R.color.purpleMain)
    var search by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>("roles") }

    val faqs = remember(search) {
        val q = search.trim()
        val all = GuidanceChatbotEngine.faqCatalog()
        if (q.isEmpty()) all
        else all.filter {
            it.question.contains(q, ignoreCase = true) ||
                it.answer.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
        }
    }

    Surface(
        color = purple,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailHeader(
                title = "Instructions & FAQs",
                onBack = { navController.popBackStack() }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FC))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailCard {
                    SectionLabel("Quick-Start Academic Workflow")
                    Text(
                        text = "1. Create or join your academic project group via QR Code or Invite Code.\n" +
                            "2. Creators & Admins assign tasks to members with start/deadline times and repeat Alert intervals.\n" +
                            "3. Assigned Members move tasks to 'To review'; Creators/Admins review and mark 'Completed' with remarks.\n" +
                            "4. Monitor Completion Insights & export deadlines to your phone's local Calendar from the '+' menu.",
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        color = Color(0xFF374151),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Button(
                        onClick = { navController.navigate(Screens.ScreenGuideRoute.route) },
                        colors = ButtonDefaults.buttonColors(containerColor = purple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Text("Open Interactive Guidance Chatbot", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold)
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter FAQs (e.g., QR, battery, status)...", fontFamily = fontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                faqs.forEach { faq ->
                    val isOpen = expandedId == faq.id
                    DetailCard(
                        modifier = Modifier.clickable {
                            expandedId = if (isOpen) null else faq.id
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Chip(
                                text = faq.category,
                                background = purple.copy(alpha = 0.12f),
                                textColor = purple
                            )
                            Text(
                                text = if (isOpen) "Hide" else "Read",
                                fontSize = 12.sp,
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = purple
                            )
                        }
                        Text(
                            text = faq.question,
                            fontSize = 15.sp,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F2937),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        if (isOpen) {
                            Text(
                                text = faq.answer,
                                fontSize = 13.sp,
                                fontFamily = fontFamily,
                                color = Color(0xFF4B5563),
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            }

            NavigationBar(navController = navController)
        }
    }
}
