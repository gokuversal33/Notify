package com.example.notify.screens.group

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.DetailCard
import com.example.notify.composables.DetailHeader
import com.example.notify.composables.SectionLabel
import com.example.notify.domain.QrInviteCodec
import com.example.notify.navigation.Screens
import com.example.notify.ui.theme.fontFamily
import com.example.notify.uiState.JoinGroupState
import com.example.notify.viewModels.JoinGroupViewModel
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

@Composable
fun JoinGroupScreen(
    navController: NavController,
    viewModel: JoinGroupViewModel = hiltViewModel()
) {
    var groupId by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val purple = colorResource(id = R.color.purpleMain)

    val joinGroupState by viewModel.joinGroupState.collectAsState()
    val isLoading = joinGroupState is JoinGroupState.Loading
    val errorMsg = (joinGroupState as? JoinGroupState.Error)?.message

    LaunchedEffect(joinGroupState) {
        when (val state = joinGroupState) {
            is JoinGroupState.NavigateToGroupScreen -> {
                Toast.makeText(context, "Joined group!", Toast.LENGTH_SHORT).show()
                viewModel.resetState()
                navController.navigate(Screens.ScreenGroupRoute.route) {
                    popUpTo(Screens.ScreenGroupRoute.route) { inclusive = true }
                }
            }
            is JoinGroupState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
            }
            else -> Unit
        }
    }

    Surface(
        color = purple,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailHeader(
                title = "Join Academic Group",
                onBack = { navController.popBackStack() }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FC))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DetailCard {
                    SectionLabel("Option 1 — Scan Group QR Code")
                    Text(
                        text = "Point your camera at the Group QR Code displayed on your Creator's Group Details screen.",
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        color = Color(0xFF6B7280),
                        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
                    )
                    OutlinedButton(
                        enabled = !isLoading,
                        onClick = {
                            val options = GmsBarcodeScannerOptions.Builder()
                                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                .enableAutoZoom()
                                .build()
                            val scanner = GmsBarcodeScanning.getClient(context, options)
                            scanner.startScan()
                                .addOnSuccessListener { barcode ->
                                    val code = QrInviteCodec.extractInviteCode(barcode.rawValue)
                                    if (!code.isNullOrBlank()) {
                                        groupId = code
                                        viewModel.joinGroup(code)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Invalid QR code scanned.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .addOnFailureListener { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "QR scanner unavailable on this device; paste the Invite Code below.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                        },
                        border = BorderStroke(1.5.dp, purple),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = "Scan Group QR Code",
                            color = purple,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                DetailCard {
                    SectionLabel("Option 2 — Enter Invite Code")
                    OutlinedTextField(
                        value = groupId,
                        onValueChange = {
                            groupId = it
                            if (errorMsg != null) viewModel.resetState()
                        },
                        label = { Text("Invite Code (Group UID)", fontFamily = fontFamily) },
                        placeholder = { Text("Paste Invite Code shared by Creator", fontFamily = fontFamily) },
                        isError = errorMsg != null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                    if (errorMsg != null) {
                        Text(
                            text = errorMsg,
                            color = Color(0xFFDC2626),
                            fontSize = 12.sp,
                            fontFamily = fontFamily,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    Button(
                        onClick = { viewModel.joinGroup(groupId) },
                        enabled = !isLoading && groupId.trim().isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = purple),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .height(50.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = Color.White)
                        } else {
                            Text(
                                text = "Join with Invite Code",
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
