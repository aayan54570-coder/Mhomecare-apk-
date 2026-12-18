package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Carpenter
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.localization.AppStrings
import com.example.model.AppNotification
import com.example.model.BookingMessage
import com.example.model.BookingStatus
import com.example.model.ServiceBooking
import com.example.model.formatInr
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

fun categoryIconFor(iconKey: String): ImageVector = when (iconKey) {
    "ac_unit" -> Icons.Default.AcUnit
    "bolt" -> Icons.Default.Bolt
    "water_drop" -> Icons.Default.WaterDrop
    "kitchen" -> Icons.Default.Kitchen
    "carpenter" -> Icons.Default.Carpenter
    "format_paint" -> Icons.Default.FormatPaint
    else -> Icons.Default.Build
}

fun dialPhone(context: Context, phone: String) {
    if (phone.isBlank()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.trim()}")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

@Composable
fun StatusPill(status: BookingStatus, strings: AppStrings, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        BookingStatus.PENDING_ADMIN -> StatusWarning.copy(alpha = 0.14f) to StatusWarning
        BookingStatus.ASSIGNED, BookingStatus.ACCEPTED -> StatusInfo.copy(alpha = 0.14f) to StatusInfo
        BookingStatus.ON_THE_WAY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        BookingStatus.ARRIVED, BookingStatus.WORK_STARTED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        BookingStatus.WORK_COMPLETED -> StatusSuccess.copy(alpha = 0.15f) to StatusSuccess
        BookingStatus.CANCELLED -> StatusError.copy(alpha = 0.14f) to StatusError
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(99.dp),
        modifier = modifier
    ) {
        Text(
            text = if (strings.isHindi) status.labelHi else status.labelEn,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun InvoiceDialog(
    booking: ServiceBooking,
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = strings.t("Digital Invoice", "डिजिटल चालान")) },
        title = {
            Text(
                text = strings.t("AMhomecare Digital Invoice", "AMhomecare डिजिटल बिल"),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${strings.t("Booking ID", "बुकिंग आईडी")}: #${booking.id.take(8).uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = booking.serviceName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${strings.t("Customer", "ग्राहक")}: ${booking.customerName}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (booking.technicianName.isNotBlank()) {
                    Text(
                        text = "${strings.t("Technician", "टेक्नीशियन")}: ${booking.technicianName}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                InvoiceRow(strings.t("Base Service Charge", "बेस सेवा शुल्क"), formatInr(booking.basePrice))
                if (booking.extraServiceCharge > 0) {
                    InvoiceRow(strings.t("Extra Labor / Visit", "अतिरिक्त सेवा शुल्क"), formatInr(booking.extraServiceCharge))
                }
                if (booking.sparePartsTotal > 0) {
                    InvoiceRow(strings.t("Spare Parts", "स्पेयर पार्ट्स"), formatInr(booking.sparePartsTotal))
                    if (booking.sparePartsSummary.isNotBlank()) {
                        Text(
                            text = booking.sparePartsSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (booking.discountAmount > 0) {
                    InvoiceRow(
                        "${strings.t("Promo", "प्रोमो")} (${booking.promoCode})",
                        "-${formatInr(booking.discountAmount)}"
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.t("Total Payable", "कुल देय राशि"), fontWeight = FontWeight.Bold)
                    Text(
                        text = formatInr(booking.totalAmount),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strings.t("Payment", "भुगतान")}: ${booking.paymentStatus} (${booking.paymentMethod})",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_invoice_button")) {
                Text(strings.t("Close", "बंद करें"))
            }
        }
    )
}

@Composable
private fun InvoiceRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun BookingChatDialog(
    booking: ServiceBooking,
    messages: List<BookingMessage>,
    currentUid: String,
    strings: AppStrings,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.t("Live Booking Chat", "लाइव बुकिंग चैट"), style = MaterialTheme.typography.titleLarge)
                    Text(booking.serviceName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = strings.t("Close chat", "चैट बंद करें"))
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Text(
                                text = strings.t("Start chatting about arrival or job details.", "आगमन या काम के विवरण के लिए संदेश भेजें।"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(messages, key = { it.id }) { msg ->
                        val isMe = msg.senderUid == currentUid
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
                        ) {
                            Surface(
                                color = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "${msg.senderName} • ${msg.senderRole}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text(strings.t("Type message...", "संदेश लिखें...")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                        singleLine = true
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSendMessage(draft)
                                draft = ""
                            }
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("send_chat_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.t("Send message", "संदेश भेजें"),
                            tint = Color.White
                        )
                    }
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
fun NotificationsDialog(
    notifications: List<AppNotification>,
    strings: AppStrings,
    onMarkRead: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Notifications, contentDescription = strings.notifications) },
        title = { Text(strings.notifications) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (notifications.isEmpty()) {
                    item {
                        Text(
                            strings.t("No notifications yet.", "अभी कोई सूचना नहीं है।"),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                items(notifications, key = { it.id }) { note ->
                    Card(
                        onClick = { if (!note.read) onMarkRead(note.id) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (note.read) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(note.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                if (!note.read) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(note.body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(strings.t("Done", "ठीक है"))
            }
        }
    )
}
