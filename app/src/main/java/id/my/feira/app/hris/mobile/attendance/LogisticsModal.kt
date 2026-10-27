package id.my.feira.app.hris.mobile.attendance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

private fun formatRupiah(value: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    return "Rp ${formatter.format(value.toLong())}"
}

@Composable
fun LogisticsReportModal(
    accountReference: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val runtime = remember { MobileRuntime.from(context) }
    var loading by remember { mutableStateOf(true) }
    var report by remember { mutableStateOf<LogisticsReport?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Semua, 1: Diterima, 2: Kekurangan

    LaunchedEffect(accountReference) {
        withContext(Dispatchers.IO) {
            val res = runtime.auth.authorized(accountReference) { session ->
                runtime.api.getLogisticsReport(session.accessToken, session.deviceSessionId)
            }
            when (res) {
                is MobileResult.Success -> {
                    report = res.value
                    if (res.value == null) {
                        errorMessage = "Belum ada catatan logistik terdaftar untuk akun Anda."
                    }
                }
                is MobileResult.Failure -> {
                    errorMessage = res.error.message
                }
            }
            loading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 24.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFFF8FAFC),
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                // Header Bar with Grabber & Close Button
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .size(36.dp, 4.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFCBD5E1))
                    )

                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "✕",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Title & Subtitle
                Text(
                    "Catatan Logistik & Registrasi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A),
                    fontSize = 18.sp
                )
                Text(
                    "Laporan tanda terima perlengkapan kerja & rincian pembayaran",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF64748B),
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(12.dp))

                if (loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Color(0xFF0D9488),
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                "Memuat catatan logistik…",
                                fontSize = 13.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                } else if (errorMessage != null && report == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                "📦",
                                fontSize = 36.sp
                            )
                            Text(
                                errorMessage ?: "Data tidak ditemukan",
                                textAlign = TextAlign.Center,
                                fontSize = 13.5.sp,
                                color = Color(0xFF64748B)
                            )
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Kembali", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (report != null) {
                    val r = report!!
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1. Status Banner Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (r.isComplete) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                            border = BorderStroke(1.dp, if (r.isComplete) Color(0xFFA7F3D0) else Color(0xFFFDE68A)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (r.isComplete) Color(0xFF10B981) else Color(0xFFF59E0B)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (r.isComplete) "✓" else "!",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            if (r.isComplete) "LOGISTIK LENGKAP" else "LOGISTIK BELUM LENGKAP",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.5.sp,
                                            color = if (r.isComplete) Color(0xFF065F46) else Color(0xFF92400E)
                                        )
                                    }
                                    Text(
                                        if (r.isComplete) "Seluruh barang operasional telah diterima lengkap."
                                        else "Terdapat ${r.shortageCount} item jatah yang masih kekurangan / belum diserahkan.",
                                        fontSize = 11.5.sp,
                                        color = if (r.isComplete) Color(0xFF047857) else Color(0xFFB45309)
                                    )
                                }
                            }
                        }

                        // 2. Info Pegawai & Penempatan
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Nama Calon / Karyawan", fontSize = 11.sp, color = Color(0xFF64748B))
                                    Text(r.candidateName.ifBlank { "-" }, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Project / Penempatan", fontSize = 11.sp, color = Color(0xFF64748B))
                                    Text(r.projectName.ifBlank { "-" }, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Jabatan", fontSize = 11.sp, color = Color(0xFF64748B))
                                    Text(r.positionName.ifBlank { "-" }, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Tanggal Tanda Terima", fontSize = 11.sp, color = Color(0xFF64748B))
                                    Text(r.formDate.ifBlank { "-" }, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0F172A))
                                }
                            }
                        }

                        // 3. Ringkasan Pembayaran & Hutang Registrasi
                        val fee = r.registrationFee
                        Text(
                            "Informasi Pembayaran & Hutang Registrasi",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = Color(0xFF0F172A)
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // 2x2 Grid Ringkasan Finansial
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Total Biaya
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFF1F5F9),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text("BIAYA REGISTRASI", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                                            Spacer(Modifier.height(2.dp))
                                            Text(formatRupiah(fee.totalFee), fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                                        }
                                    }
                                    // Sudah Dibayar (DP)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFECFDF5),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text("SUDAH DIBAYAR (DP)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                                            Spacer(Modifier.height(2.dp))
                                            Text(formatRupiah(fee.downPayment), fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF047857))
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Sisa Hutang Registrasi (Highlight Merah/Amber)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (fee.remainingBalance > 0) Color(0xFFFEF2F2) else Color(0xFFF0FDF4),
                                        border = BorderStroke(1.dp, if (fee.remainingBalance > 0) Color(0xFFFECACA) else Color(0xFFBBF7D0)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text(
                                                "SISA HUTANG REGISTRASI",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (fee.remainingBalance > 0) Color(0xFFDC2626) else Color(0xFF16A34A)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                formatRupiah(fee.remainingBalance),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (fee.remainingBalance > 0) Color(0xFFB91C1C) else Color(0xFF15803D)
                                            )
                                        }
                                    }
                                    // Skema Potongan
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFEFF6FF),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text("POTONGAN PER BULAN", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                "${formatRupiah(fee.monthlyInstallment)} (${fee.installmentCount}x)",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF1D4ED8)
                                            )
                                        }
                                    }
                                }

                                // Detail Tambahan Pembayaran
                                HorizontalDivider(color = Color(0xFFF1F5F9))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Mulai Potong Gaji", fontSize = 11.sp, color = Color(0xFF64748B))
                                    Text(fee.deductionStartPeriod.ifBlank { "-" }, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Mulai Tugas", fontSize = 11.sp, color = Color(0xFF64748B))
                                    Text(fee.dutyStartDate.ifBlank { "-" }, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF334155))
                                }
                                if (fee.cashierName.isNotBlank() || fee.receiverName.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Penerima / Kasir", fontSize = 11.sp, color = Color(0xFF64748B))
                                        Text("${fee.receiverName} / ${fee.cashierName}".trim(' ', '/'), fontSize = 11.sp, color = Color(0xFF334155))
                                    }
                                }
                            }
                        }

                        // 4. Daftar Barang Logistik Diterima vs Belum Diterima (2 rows: Row 1 = Title, Row 2 = Filter Buttons)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Daftar Barang Logistik",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = Color(0xFF0F172A)
                            )
                            // Filter Buttons Row (Semua / Diterima / Kekurangan)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val filterLabels = listOf("Semua", "Diterima", "Kekurangan")
                                filterLabels.forEachIndexed { idx, label ->
                                    val count = when (idx) {
                                        1 -> r.receivedCount
                                        2 -> r.shortageCount
                                        else -> r.items.size
                                    }
                                    Surface(
                                        onClick = { selectedTab = idx },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selectedTab == idx) Color(0xFF0D9488) else Color(0xFFE2E8F0)
                                    ) {
                                        Text(
                                            "$label ($count)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selectedTab == idx) Color.White else Color(0xFF475569),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        val filteredItems = remember(r.items, selectedTab) {
                            when (selectedTab) {
                                1 -> r.items.filter { it.hasQuota && it.isReceived }
                                2 -> r.items.filter { it.isShortage }
                                else -> r.items
                            }
                        }

                        if (filteredItems.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        if (selectedTab == 2) "Seluruh jatah logistik telah lengkap diterima."
                                        else "Tidak ada item pada kategori ini.",
                                        fontSize = 12.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                filteredItems.forEach { item ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        border = BorderStroke(
                                            1.dp,
                                            when {
                                                !item.hasQuota -> Color(0xFFE2E8F0)
                                                item.isReceived -> Color(0xFFE2E8F0)
                                                else -> Color(0xFFFED7AA)
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    item.itemName,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF0F172A)
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (item.size.isNotBlank() && item.size != "-") {
                                                        Text(
                                                            "Ukuran: ${item.size}",
                                                            fontSize = 11.sp,
                                                            color = Color(0xFF64748B)
                                                        )
                                                    }
                                                    Text(
                                                        if (item.hasQuota) "Jatah: ${item.quantity} unit" else "Tidak dijatah (0 unit)",
                                                        fontSize = 11.sp,
                                                        color = if (item.hasQuota) Color(0xFF64748B) else Color(0xFF94A3B8)
                                                    )
                                                    if (item.notes.isNotBlank()) {
                                                        Text(
                                                            "• ${item.notes}",
                                                            fontSize = 10.5.sp,
                                                            color = Color(0xFFD97706)
                                                        )
                                                    }
                                                }
                                            }

                                            // Badge Status Item
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = when {
                                                    !item.hasQuota -> Color(0xFFF1F5F9)
                                                    item.isReceived -> Color(0xFFECFDF5)
                                                    else -> Color(0xFFFFF7ED)
                                                },
                                                border = BorderStroke(
                                                    0.5.dp,
                                                    when {
                                                        !item.hasQuota -> Color(0xFFCBD5E1)
                                                        item.isReceived -> Color(0xFF10B981)
                                                        else -> Color(0xFFF97316)
                                                    }
                                                )
                                            ) {
                                                Text(
                                                    when {
                                                        !item.hasQuota -> "TIDAK DIJATAH"
                                                        item.isReceived -> "DITERIMA"
                                                        else -> "KEKURANGAN"
                                                    },
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = when {
                                                        !item.hasQuota -> Color(0xFF64748B)
                                                        item.isReceived -> Color(0xFF059669)
                                                        else -> Color(0xFFEA580C)
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Dokumen Administrasi Rekrutmen & Induksi
                        Text(
                            "Kelengkapan Dokumen & Induksi",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = Color(0xFF0F172A)
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Status Induksi Operasional
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Induksi Operasional", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                        Text("Memahami tugas & situasi penempatan", fontSize = 10.5.sp, color = Color(0xFF64748B))
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (r.operationalInductionPassed) Color(0xFFECFDF5) else Color(0xFFFEF2F2)
                                    ) {
                                        Text(
                                            if (r.operationalInductionPassed) "SUDAH INDUKSI" else "BELUM INDUKSI",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (r.operationalInductionPassed) Color(0xFF047857) else Color(0xFFB91C1C),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (r.adminDocs.isNotEmpty()) {
                                    HorizontalDivider(color = Color(0xFFF1F5F9))
                                    r.adminDocs.forEach { doc ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(doc.docName, fontSize = 11.5.sp, color = Color(0xFF334155))
                                            Text(
                                                if (doc.isChecked) "Lengkap ✓" else "Belum",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (doc.isChecked) Color(0xFF059669) else Color(0xFF94A3B8)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Tutup Laporan", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
            }
        }
    }
}

