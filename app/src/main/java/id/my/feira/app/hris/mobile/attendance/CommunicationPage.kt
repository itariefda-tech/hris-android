package id.my.feira.app.hris.mobile.attendance

import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

private fun JSONObject.optCommString(key: String): String {
    if (isNull(key)) return ""
    return optString(key).takeIf { it != "null" } ?: ""
}

private fun parseRooms(data: JSONObject): List<CommChatRoom> {
    val arr = data.optJSONArray("items") ?: JSONArray()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        CommChatRoom(
            id = obj.optLong("id"),
            title = obj.optCommString("title").ifBlank { obj.optCommString("name").ifBlank { "Room" } },
            roomType = obj.optCommString("room_type").ifBlank { obj.optCommString("type") }.lowercase(),
            targetRole = obj.optCommString("target_role").ifBlank { obj.optCommString("role_name") },
            lastMessage = obj.optCommString("last_message").ifBlank { obj.optCommString("last_message_preview") },
            lastMessageAt = obj.optCommString("last_message_at").takeIf { it.isNotBlank() },
            unreadCount = obj.optInt("unread_count", 0),
        )
    }
}

private fun parseThreads(data: JSONObject): List<CommThreadItem> {
    val arr = data.optJSONArray("items") ?: JSONArray()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        CommThreadItem(
            id = obj.optLong("id"),
            title = obj.optCommString("title").ifBlank { "Topik #${obj.optLong("id")}" },
            replyCount = obj.optInt("reply_count", obj.optInt("message_count", 0)),
            isLocked = obj.optBoolean("is_locked", false) || obj.optInt("is_locked", 0) == 1,
        )
    }
}

private fun parseMessages(data: JSONObject): List<CommChatMessage> {
    val arr = data.optJSONArray("messages") ?: JSONArray()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        CommChatMessage(
            id = obj.optLong("id"),
            senderName = obj.optCommString("sender_name").ifBlank { obj.optCommString("sender_email").ifBlank { "Pengguna" } },
            message = obj.optCommString("message"),
            createdAt = obj.optCommString("created_at"),
            isOwn = obj.optBoolean("is_own", false),
            canDelete = obj.optBoolean("can_delete", false),
        )
    }
}

private fun parseIncidents(data: JSONObject): List<CommIncidentItem> {
    val arr = data.optJSONArray("items") ?: JSONArray()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        CommIncidentItem(
            id = obj.optLong("id"),
            title = obj.optCommString("title").ifBlank { "Incident" },
            description = obj.optCommString("description"),
            status = obj.optCommString("status").ifBlank { "open" },
            chatRoomId = if (obj.has("chat_room_id") && !obj.isNull("chat_room_id")) obj.optLong("chat_room_id").takeIf { it > 0 } else null,
            roomName = obj.optCommString("room_name").takeIf { it.isNotBlank() },
            createdAt = obj.optCommString("created_at").takeIf { it.isNotBlank() },
        )
    }
}

@Composable
internal fun CommunicationPage(
    accountReference: String,
    canChat: Boolean = true,
    canAnnouncement: Boolean = true,
    canIncident: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }

    val availableTabs = buildList {
        if (canChat) add("chat" to "Chat Tim")
        if (canAnnouncement) add("announcement" to "Pengumuman")
        if (canIncident) add("incident" to "Incident")
    }
    var activeSection by remember { mutableStateOf(availableTabs.firstOrNull()?.first ?: "chat") }

    // Chat state
    var roomFilter by remember { mutableStateOf("site") } // site | shift | role | incident
    var rooms by remember(accountReference) { mutableStateOf<List<CommChatRoom>>(emptyList()) }
    var selectedRoomId by remember(accountReference) { mutableStateOf<Long?>(null) }
    var threads by remember(accountReference) { mutableStateOf<List<CommThreadItem>>(emptyList()) }
    var selectedThreadId by remember(accountReference) { mutableStateOf<Long?>(null) }
    var messages by remember(accountReference) { mutableStateOf<List<CommChatMessage>>(emptyList()) }
    var newThreadTitle by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }

    // Announcement state
    var announcements by remember(accountReference) { mutableStateOf<List<AttendanceAnnouncementItem>>(emptyList()) }

    // Incident state
    var incidents by remember(accountReference) { mutableStateOf<List<CommIncidentItem>>(emptyList()) }
    var incidentTitle by remember { mutableStateOf("") }
    var incidentDesc by remember { mutableStateOf("") }
    var incidentPhotoB64 by remember { mutableStateOf<String?>(null) }
    var incidentPhotoName by remember { mutableStateOf<String?>(null) }

    var isBusy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackErr by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            while (out.size() <= 5 * 1024 * 1024) {
                                val read = input.read(buf)
                                if (read < 0) break
                                out.write(buf, 0, read)
                            }
                            out.toByteArray()
                        } ?: error("Foto gagal dibaca.")
                        require(bytes.size <= 5 * 1024 * 1024) { "Maksimal lampiran 5 MB." }
                        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                        "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP) to "incident_${System.currentTimeMillis()}.jpg"
                    }
                }
                res.onSuccess { (b64, name) ->
                    incidentPhotoB64 = b64; incidentPhotoName = name
                    feedback = "Foto dilampirkan: $name"; feedbackErr = false
                }.onFailure { err ->
                    feedback = err.message ?: "Gagal membaca foto."; feedbackErr = true
                }
            }
        }
    }

    fun loadRoomDetails(roomId: Long, threadIdOverride: Long? = selectedThreadId) {
        scope.launch {
            val thRes = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.employeeRequest("GET", "/communication/rooms/$roomId/threads", null, it.accessToken, it.deviceSessionId)
                }
            }
            var resolvedThreadId = threadIdOverride
            if (thRes is MobileResult.Success) {
                val thList = parseThreads(thRes.value)
                threads = thList
                if (resolvedThreadId != null && thList.none { it.id == resolvedThreadId }) {
                    resolvedThreadId = thList.firstOrNull()?.id
                }
                selectedThreadId = resolvedThreadId
            }
            val query = resolvedThreadId?.let { "?thread_id=$it" }.orEmpty()
            val msgRes = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.employeeRequest("GET", "/communication/rooms/$roomId/messages$query", null, it.accessToken, it.deviceSessionId)
                }
            }
            if (msgRes is MobileResult.Success) {
                messages = parseMessages(msgRes.value)
            }
        }
    }

    fun loadAll() {
        if (isBusy) return
        isBusy = true
        scope.launch {
            if (canChat) {
                val rRes = withContext(Dispatchers.IO) {
                    runtime.auth.authorized(accountReference) {
                        runtime.api.employeeRequest("GET", "/communication/rooms", null, it.accessToken, it.deviceSessionId)
                    }
                }
                if (rRes is MobileResult.Success) {
                    val list = parseRooms(rRes.value)
                    rooms = list
                    val filtered = list.filter { it.roomType == roomFilter }
                    val targetId = selectedRoomId?.takeIf { id -> filtered.any { it.id == id } } ?: filtered.firstOrNull()?.id
                    selectedRoomId = targetId
                    if (targetId != null) loadRoomDetails(targetId, selectedThreadId)
                }
            }
            if (canAnnouncement) {
                val annRes = withContext(Dispatchers.IO) {
                    runtime.auth.authorized(accountReference) {
                        runtime.api.getAnnouncements(it.accessToken, it.deviceSessionId)
                    }
                }
                if (annRes is MobileResult.Success) announcements = annRes.value
            }
            if (canIncident) {
                val incRes = withContext(Dispatchers.IO) {
                    runtime.auth.authorized(accountReference) {
                        runtime.api.employeeRequest("GET", "/communication/incidents", null, it.accessToken, it.deviceSessionId)
                    }
                }
                if (incRes is MobileResult.Success) incidents = parseIncidents(incRes.value)
            }
            isBusy = false
        }
    }

    LaunchedEffect(accountReference) {
        loadAll()
    }

    val totalUnreadChat = rooms.sumOf { it.unreadCount }
    val totalUnreadAnn = announcements.count { !it.isRead }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header + Subtab Switcher
        AttendancePanel(warm = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("KOMUNIKASI OPERASIONAL", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = AttendanceColors.Teal, letterSpacing = 0.8.sp)
                        Text("Komunikasi Tim & Incident", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = AttendanceColors.Navy)
                        Text("Chat tim, topik diskusi, pengumuman, dan eskalasi incident.", fontSize = 12.sp, color = AttendanceColors.Muted)
                    }
                    OutlinedButton(onClick = { loadAll() }, enabled = !isBusy, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(if (isBusy) "Muat..." else "Refresh", fontSize = 11.5.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableTabs.forEach { (key, label) ->
                        val suffix = when {
                            key == "chat" && totalUnreadChat > 0 -> " ($totalUnreadChat)"
                            key == "announcement" && totalUnreadAnn > 0 -> " ($totalUnreadAnn)"
                            else -> ""
                        }
                        FilterChip(
                            selected = activeSection == key,
                            onClick = { activeSection = key; feedback = null },
                            label = { Text("$label$suffix", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        )
                    }
                }
            }
        }

        when (activeSection) {
            "chat" -> {
                // Room Category & Selector
                AttendancePanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Pilih Room Chat", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("site" to "Group Site", "shift" to "Group Shift", "role" to "Role", "incident" to "Kejadian").forEach { (k, lbl) ->
                                FilterChip(
                                    selected = roomFilter == k,
                                    onClick = {
                                        roomFilter = k
                                        val firstMatch = rooms.firstOrNull { it.roomType == k }
                                        selectedRoomId = firstMatch?.id
                                        selectedThreadId = null
                                        messages = emptyList()
                                        threads = emptyList()
                                        firstMatch?.id?.let { loadRoomDetails(it, null) }
                                    },
                                    label = { Text(lbl, fontSize = 11.5.sp) },
                                )
                            }
                        }
                        val filteredRooms = rooms.filter { it.roomType == roomFilter }
                        if (filteredRooms.isEmpty()) {
                            Text("Belum ada room operasional pada kategori ini.", fontSize = 12.sp, color = AttendanceColors.Muted)
                        } else {
                            filteredRooms.forEach { rm ->
                                val isSelected = rm.id == selectedRoomId
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) Color(0xFFE0F2FE) else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (isSelected) AttendanceColors.Blue else Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        selectedRoomId = rm.id
                                        selectedThreadId = null
                                        loadRoomDetails(rm.id, null)
                                    },
                                ) {
                                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(rm.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy)
                                            Text(rm.lastMessage.ifBlank { "Belum ada pesan" }, fontSize = 11.5.sp, color = AttendanceColors.Muted, maxLines = 1)
                                        }
                                        if (rm.unreadCount > 0) {
                                            Surface(shape = RoundedCornerShape(999.dp), color = AttendanceColors.Teal) {
                                                Text("${rm.unreadCount}", Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Threads & Messages
                val currentRoom = rooms.firstOrNull { it.id == selectedRoomId }
                if (currentRoom != null) {
                    AttendancePanel {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(currentRoom.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)

                            // Thread list + All Room Messages option
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = selectedThreadId == null,
                                    onClick = { selectedThreadId = null; loadRoomDetails(currentRoom.id, null) },
                                    label = { Text("Semua Pesan", fontSize = 11.sp) },
                                )
                                threads.forEach { th ->
                                    FilterChip(
                                        selected = selectedThreadId == th.id,
                                        onClick = { selectedThreadId = th.id; loadRoomDetails(currentRoom.id, th.id) },
                                        label = { Text("${th.title} (${th.replyCount})", fontSize = 11.sp) },
                                    )
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newThreadTitle,
                                    onValueChange = { if (it.length <= 160) newThreadTitle = it },
                                    label = { Text("Topik thread baru") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    enabled = newThreadTitle.isNotBlank() && !isBusy,
                                    onClick = {
                                        val clean = newThreadTitle.trim()
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                runtime.auth.authorized(accountReference) {
                                                    runtime.api.employeeRequest("POST", "/communication/threads", JSONObject().put("room_id", currentRoom.id).put("title", clean), it.accessToken, it.deviceSessionId)
                                                }
                                            }
                                            when (res) {
                                                is MobileResult.Success -> {
                                                    newThreadTitle = ""
                                                    val tid = res.value.optLong("id").takeIf { it > 0 }
                                                    loadRoomDetails(currentRoom.id, tid)
                                                }
                                                is MobileResult.Failure -> { feedback = res.error.message; feedbackErr = true }
                                            }
                                        }
                                    },
                                ) { Text("Buat", fontSize = 12.sp) }
                            }

                            HorizontalDivider()

                            if (messages.isEmpty()) {
                                Text("Belum ada pesan di ruang/topik ini.", fontSize = 12.sp, color = AttendanceColors.Muted)
                            } else {
                                messages.takeLast(50).forEach { msg ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (msg.isOwn) Color(0xFFECFDF5) else Color(0xFFF8FAFC),
                                        border = BorderStroke(1.dp, if (msg.isOwn) Color(0xFFA7F3D0) else Color(0xFFE2E8F0)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(msg.senderName, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = AttendanceColors.Navy)
                                                Text(msg.createdAt.takeLast(8), fontSize = 10.sp, color = AttendanceColors.Muted)
                                            }
                                            Text(msg.message, fontSize = 12.5.sp, color = AttendanceColors.Navy)
                                            if (msg.canDelete) {
                                                TextButton(
                                                    onClick = {
                                                        scope.launch {
                                                            val res = withContext(Dispatchers.IO) {
                                                                runtime.auth.authorized(accountReference) {
                                                                    runtime.api.employeeRequest("POST", "/communication/messages/${msg.id}/delete", JSONObject(), it.accessToken, it.deviceSessionId)
                                                                }
                                                            }
                                                            if (res is MobileResult.Success) loadRoomDetails(currentRoom.id, selectedThreadId)
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(0.dp),
                                                ) { Text("Hapus", fontSize = 11.sp, color = Color(0xFFDC2626)) }
                                            }
                                        }
                                    }
                                }
                            }

                            feedback?.let { msg ->
                                Text(msg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (feedbackErr) Color(0xFFDC2626) else Color(0xFF059669))
                            }

                            OutlinedTextField(
                                value = messageDraft,
                                onValueChange = { if (it.length <= 1000) messageDraft = it },
                                label = { Text("Tulis pesan operasional") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                enabled = messageDraft.isNotBlank() && !isBusy,
                                onClick = {
                                    val clean = messageDraft.trim()
                                    scope.launch {
                                        val body = JSONObject().put("room_id", currentRoom.id).put("message", clean)
                                        selectedThreadId?.let { body.put("thread_id", it) }
                                        val res = withContext(Dispatchers.IO) {
                                            runtime.auth.authorized(accountReference) {
                                                runtime.api.employeeRequest("POST", "/communication/messages", body, it.accessToken, it.deviceSessionId)
                                            }
                                        }
                                        when (res) {
                                            is MobileResult.Success -> {
                                                messageDraft = ""
                                                feedback = null
                                                loadRoomDetails(currentRoom.id, selectedThreadId)
                                            }
                                            is MobileResult.Failure -> { feedback = res.error.message; feedbackErr = true }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                            ) { Text("Kirim Pesan", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }

            "announcement" -> {
                AttendancePanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Pengumuman Perusahaan & Site", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                        if (announcements.isEmpty()) {
                            Text("Belum ada pengumuman aktif.", fontSize = 12.sp, color = AttendanceColors.Muted)
                        } else {
                            announcements.forEach { ann ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (ann.isRead) Color(0xFFF8FAFC) else Color(0xFFEFF6FF),
                                    border = BorderStroke(1.dp, if (ann.isRead) Color(0xFFE2E8F0) else AttendanceColors.Blue.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(ann.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy)
                                            Text(if (ann.isRead) "Dibaca" else "Baru", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (ann.isRead) AttendanceColors.Muted else AttendanceColors.Teal)
                                        }
                                        Text(ann.message, fontSize = 12.sp, color = AttendanceColors.Navy)
                                        if (!ann.isRead) {
                                            TextButton(
                                                onClick = {
                                                    scope.launch {
                                                        val res = withContext(Dispatchers.IO) {
                                                            runtime.auth.authorized(accountReference) {
                                                                runtime.api.ackAnnouncement(it.accessToken, it.deviceSessionId, ann.id)
                                                            }
                                                        }
                                                        if (res is MobileResult.Success) {
                                                            announcements = announcements.map { if (it.id == ann.id) it.copy(isRead = true) else it }
                                                        }
                                                    }
                                                },
                                                contentPadding = PaddingValues(0.dp),
                                            ) { Text("Tandai Dibaca", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "incident" -> {
                AttendancePanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Laporkan Kejadian (Incident)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                        Text("Otomatis membuat room koordinasi agar supervisor dapat follow-up cepat.", fontSize = 11.5.sp, color = AttendanceColors.Muted)
                        OutlinedTextField(incidentTitle, { if (it.length <= 160) incidentTitle = it }, label = { Text("Judul kejadian") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(incidentDesc, { if (it.length <= 3000) incidentDesc = it }, label = { Text("Deskripsi kondisi, dampak, & tindakan awal") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
                        OutlinedButton(onClick = { photoPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                            Text(incidentPhotoName?.let { "Foto: $it (Ganti)" } ?: "Lampirkan Foto (Opsional)")
                        }
                        feedback?.let { msg ->
                            Text(msg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (feedbackErr) Color(0xFFDC2626) else Color(0xFF059669))
                        }
                        Button(
                            enabled = !isBusy,
                            onClick = {
                                if (incidentTitle.trim().isBlank() || incidentDesc.trim().isBlank()) {
                                    feedback = "Judul dan deskripsi incident wajib diisi."; feedbackErr = true; return@Button
                                }
                                isBusy = true; feedback = null
                                scope.launch {
                                    val body = JSONObject().put("title", incidentTitle.trim()).put("description", incidentDesc.trim())
                                    incidentPhotoB64?.let { body.put("photo_base64", it).put("photo_filename", incidentPhotoName ?: "incident.jpg") }
                                    val res = withContext(Dispatchers.IO) {
                                        runtime.auth.authorized(accountReference) {
                                            runtime.api.employeeRequest("POST", "/communication/incidents", body, it.accessToken, it.deviceSessionId)
                                        }
                                    }
                                    isBusy = false
                                    when (res) {
                                        is MobileResult.Success -> {
                                            incidentTitle = ""; incidentDesc = ""; incidentPhotoB64 = null; incidentPhotoName = null
                                            feedback = res.value.optString("message", "Incident dilaporkan.")
                                            feedbackErr = false
                                            loadAll()
                                        }
                                        is MobileResult.Failure -> { feedback = res.error.message; feedbackErr = true }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        ) { Text("Laporkan Kejadian", fontWeight = FontWeight.Bold) }
                    }
                }

                AttendancePanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Incident Aktif", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                        if (incidents.isEmpty()) {
                            Text("Belum ada incident aktif.", fontSize = 12.sp, color = AttendanceColors.Muted)
                        } else {
                            incidents.forEach { inc ->
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(inc.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy, modifier = Modifier.weight(1f))
                                            Text(inc.status.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFD97706))
                                        }
                                        Text(inc.description, fontSize = 12.sp, color = AttendanceColors.Muted)
                                        inc.chatRoomId?.takeIf { canChat }?.let { cid ->
                                            TextButton(
                                                onClick = {
                                                    roomFilter = "incident"
                                                    selectedRoomId = cid
                                                    selectedThreadId = null
                                                    activeSection = "chat"
                                                    loadRoomDetails(cid, null)
                                                },
                                                contentPadding = PaddingValues(0.dp),
                                            ) { Text("Buka Room Chat Incident →", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Teal) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
