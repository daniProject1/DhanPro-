package com.example.ui.components

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.notifications.DhanProReminderManager
import com.example.ui.theme.LocalDhanProColors

private val DAILY_PRESET_TIMES = listOf(
    7 to 0,
    8 to 0,
    13 to 0,
    19 to 0,
    21 to 0,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderSettingsDialog(
    initialEnabled: Boolean,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
) {
    val context = LocalContext.current
    val semantic = LocalDhanProColors.current

    var enabled by remember(initialEnabled) { mutableStateOf(initialEnabled) }
    var hour by remember(initialHour) { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember(initialMinute) { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
    var hasPermission by remember { mutableStateOf(DhanProReminderManager.canPostNotifications(context)) }
    var pendingTestAfterGrant by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || DhanProReminderManager.canPostNotifications(context)
        if (hasPermission) {
            if (pendingTestAfterGrant) {
                pendingTestAfterGrant = false
                DhanProReminderManager.sendTestNotification(context)
                Toast.makeText(context, "Notifikasi tes dikirim!", Toast.LENGTH_SHORT).show()
            } else {
                enabled = true
            }
        } else {
            pendingTestAfterGrant = false
            Toast.makeText(
                context,
                "Izin notifikasi ditolak. Aktifkan di Pengaturan sistem bila diperlukan.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
        title = {
            Text("Notifikasi & Pengingat", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.warningContainer,
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsOff,
                                    contentDescription = null,
                                    tint = semantic.warning,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Izin notifikasi belum aktif agar pengingat dapat tampil di layar Anda.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Button(
                                onClick = {
                                    pendingTestAfterGrant = false
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_notification_permission_button"),
                            ) {
                                Text("Izinkan Notifikasi")
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pengingat Harian DhanPro",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Ingatkan jadwal, roadmap & catatan setiap hari.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                if (checked && !hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingTestAfterGrant = false
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    enabled = checked
                                }
                            },
                            modifier = Modifier.testTag("daily_reminder_switch"),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Jam Pengingat Harian",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { hour = (hour + 23) % 24 },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Kurangi Jam")
                                }
                                Text(
                                    text = DhanProReminderManager.formatTime(hour, minute),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                )
                                IconButton(
                                    onClick = { hour = (hour + 1) % 24 },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Tambah Jam")
                                }
                            }
                            TextButton(
                                onClick = { minute = (minute + 15) % 60 },
                            ) {
                                Text("+15 Menit")
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DAILY_PRESET_TIMES.forEach { (presetH, presetM) ->
                            val selected = hour == presetH && minute == presetM
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    hour = presetH
                                    minute = presetM
                                },
                                label = { Text(DhanProReminderManager.formatTime(presetH, presetM)) },
                            )
                        }
                    }
                }

                HorizontalDivider(color = semantic.border)

                OutlinedButton(
                    onClick = {
                        if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pendingTestAfterGrant = true
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val sent = DhanProReminderManager.sendTestNotification(context)
                            Toast.makeText(
                                context,
                                if (sent) "Notifikasi tes dikirim!" else "Notifikasi belum diizinkan.",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("send_test_notification_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Kirim Notifikasi Tes Sekarang")
                }

                Text(
                    text = "Tip: Anda juga bisa mengaktifkan pengingat otomatis pada tiap jadwal baru di menu Jadwal & To-Do.",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.mutedText,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(enabled, hour, minute) },
                modifier = Modifier.testTag("save_reminder_settings_button"),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DhanProWelcomeNoticeCard(
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    BentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dhanpro_welcome_notice_card"),
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(
            alpha = if (semantic.isDark) 0.35f else 0.55f
        ),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
        accentBarColor = MaterialTheme.colorScheme.primary,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Column {
                    SectionEyebrow(
                        text = "Pemberitahuan Awal • DhanProductivity",
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "DhanPro adalah singkatan dari DhanProductivity",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Text(
                text = "Aplikasi workspace multitasking untuk menangani berbagai kerjaan dalam satu tempat—mulai dari Learning Roadmap, Mind Mapping, Notes berfoto, Jadwal & Pengingat Harian, Kalender Target, Pohon Harapan, hingga Asisten AI.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPillBadge(
                    text = "Multitasking Kerja",
                    textColor = MaterialTheme.colorScheme.primary,
                    backgroundColor = MaterialTheme.colorScheme.surface,
                )
                StatusPillBadge(
                    text = "8 Modul Terintegrasi",
                    textColor = semantic.success,
                    backgroundColor = semantic.successContainer,
                )
                StatusPillBadge(
                    text = "Online & Offline",
                    textColor = semantic.info,
                    backgroundColor = semantic.infoContainer,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DhanProWelcomeNoticeDialog(
    onDismiss: () -> Unit,
    onOpenReminders: (() -> Unit)? = null,
) {
    val semantic = LocalDhanProColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Image(
                painter = painterResource(id = R.drawable.dhanpro_icon_1796390682026),
                contentDescription = "Logo DhanPro",
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SectionEyebrow(
                    text = "Selamat Datang di DhanProductivity",
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tentang DhanPro",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "DhanPro adalah singkatan dari DhanProductivity — ruang kerja pribadi serbaguna yang dirancang untuk membantu Anda multitasking di berbagai kerjaan dan target belajar dalam satu aplikasi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WelcomeBulletRow(
                            title = "Rencana & Peta Ide",
                            desc = "Susun Learning Roadmap bertahap dan Mind Map bebas untuk memecah proyek kompleks.",
                        )
                        WelcomeBulletRow(
                            title = "Catatan, Jadwal & Pengingat",
                            desc = "Simpan catatan lengkap dengan foto, atur to-do harian, dan aktifkan notifikasi pengingat.",
                        )
                        WelcomeBulletRow(
                            title = "Asisten AI & Mode Offline",
                            desc = "Diskusi dengan Gemini AI saat online, dan tetap akses seluruh data saat perangkat offline.",
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPillBadge(
                        text = "DhanProductivity",
                        textColor = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    )
                    StatusPillBadge(
                        text = "Multitasking Hub",
                        textColor = semantic.success,
                        backgroundColor = semantic.successContainer,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("welcome_notice_continue_button"),
            ) {
                Text("Mulai Bekerja")
            }
        },
        dismissButton = {
            if (onOpenReminders != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenReminders()
                    },
                ) {
                    Text("Atur Pengingat")
                }
            }
        },
    )
}

@Composable
private fun WelcomeBulletRow(
    title: String,
    desc: String,
) {
    val semantic = LocalDhanProColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "• $title",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = semantic.mutedText,
        )
    }
}
