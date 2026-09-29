package id.my.feira.app.hris.mobile.attendance

import kotlin.math.ceil

internal data class ProfileArchiveField(
    val label: String,
    val value: String,
)

private fun archiveValue(value: String): String =
    value.trim().takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) } ?: "-"

private fun archiveCategory(value: String): String {
    val normalized = archiveValue(value)
    if (normalized == "-") return normalized
    return normalized.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)
}

/** About 60% is visible initially; the remaining fields are available through Read more. */
internal fun profileArchiveCollapsedCount(total: Int): Int = when {
    total <= 0 -> 0
    else -> ceil(total * 0.60).toInt().coerceIn(1, total)
}

internal fun PersonalArchivePayload.profileArchiveFields(): List<ProfileArchiveField> = listOf(
    ProfileArchiveField("NIK", archiveValue(nik)),
    ProfileArchiveField("Email", archiveValue(email)),
    ProfileArchiveField("No HP", archiveValue(phone)),
    ProfileArchiveField("Jenis Kelamin", archiveCategory(gender)),
    ProfileArchiveField("Status Pernikahan", archiveCategory(maritalStatus)),
    ProfileArchiveField("Address", archiveValue(address)),
    ProfileArchiveField("Jabatan", archiveValue(jobTitle)),
    ProfileArchiveField("Client / Perusahaan", archiveValue(client)),
    ProfileArchiveField("Site / Penempatan", archiveValue(site)),
    ProfileArchiveField("Pos / Area Tugas", archiveValue(post)),
    ProfileArchiveField("Shift Hari Ini", archiveValue(shift)),
    ProfileArchiveField("Duty Status", archiveValue(dutyStatus)),
    ProfileArchiveField("Catatan", archiveValue(notes)),
)
