package id.my.feira.app.hris.mobile.attendance

internal data class ProfileArchiveField(
    val label: String,
    val value: String,
    val isFullWidth: Boolean = false,
)

internal sealed class ProfileArchiveRow {
    abstract val fieldCount: Int

    data class Single(val field: ProfileArchiveField) : ProfileArchiveRow() {
        override val fieldCount: Int = 1
    }

    data class Pair(val first: ProfileArchiveField, val second: ProfileArchiveField) : ProfileArchiveRow() {
        override val fieldCount: Int = 2
    }
}

private fun archiveValue(value: String): String =
    value.trim().takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) } ?: "-"

private fun archiveCategory(value: String): String {
    val normalized = archiveValue(value)
    if (normalized == "-") return normalized
    return normalized.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)
}

/** Bounded to 5 visual rows (baris) initially before expanding with Read more. */
internal fun profileArchiveCollapsedCount(totalRows: Int): Int = when {
    totalRows <= 0 -> 0
    else -> minOf(5, totalRows)
}

internal fun buildProfileArchiveRows(fields: List<ProfileArchiveField>): List<ProfileArchiveRow> {
    val rows = mutableListOf<ProfileArchiveRow>()
    var i = 0
    while (i < fields.size) {
        val current = fields[i]
        val isCurrentFull = current.isFullWidth || current.value.length > 25 || current.value.contains("\n")
        if (isCurrentFull) {
            rows.add(ProfileArchiveRow.Single(current))
            i++
        } else {
            if (i + 1 < fields.size) {
                val next = fields[i + 1]
                val isNextFull = next.isFullWidth || next.value.length > 25 || next.value.contains("\n")
                if (!isNextFull) {
                    rows.add(ProfileArchiveRow.Pair(current, next))
                    i += 2
                } else {
                    rows.add(ProfileArchiveRow.Single(current))
                    i++
                }
            } else {
                rows.add(ProfileArchiveRow.Single(current))
                i++
            }
        }
    }
    return rows
}

internal fun PersonalArchivePayload.profileArchiveFields(): List<ProfileArchiveField> = listOf(
    ProfileArchiveField("NIK", archiveValue(nik)),
    ProfileArchiveField("No HP", archiveValue(phone)),
    ProfileArchiveField("Email", archiveValue(email), isFullWidth = true),
    ProfileArchiveField("Jenis Kelamin", archiveCategory(gender)),
    ProfileArchiveField("Status Pernikahan", archiveCategory(maritalStatus)),
    ProfileArchiveField("Tempat Lahir", archiveValue(birthPlace)),
    ProfileArchiveField("Tanggal Lahir", archiveValue(birthDate)),
    ProfileArchiveField("Agama", archiveCategory(religion)),
    ProfileArchiveField("Golongan Darah", archiveValue(bloodType)),
    ProfileArchiveField("Kewarganegaraan", archiveValue(nationality)),
    ProfileArchiveField("No. KTP", archiveValue(ktpNumber)),
    ProfileArchiveField("No. NPWP", archiveValue(npwpNumber)),
    ProfileArchiveField("Jumlah Tanggungan", archiveValue(numberOfDependents)),
    ProfileArchiveField("Tanggal Bergabung", archiveValue(firstJoinDate)),
    ProfileArchiveField("Address", archiveValue(address), isFullWidth = true),
    ProfileArchiveField("Provinsi", archiveValue(province)),
    ProfileArchiveField("Kota / Kabupaten", archiveValue(city)),
    ProfileArchiveField("Kecamatan", archiveValue(district)),
    ProfileArchiveField("Kelurahan", archiveValue(village)),
    ProfileArchiveField("Kode Pos", archiveValue(postalCode)),
    ProfileArchiveField("Kontak Darurat", archiveValue(emergencyContact), isFullWidth = true),
    ProfileArchiveField("Jabatan", archiveValue(jobTitle)),
    ProfileArchiveField("Pos / Area Tugas", archiveValue(post)),
    ProfileArchiveField("Client / Perusahaan", archiveValue(client), isFullWidth = true),
    ProfileArchiveField("Site / Penempatan", archiveValue(site), isFullWidth = true),
    ProfileArchiveField("Shift Hari Ini", archiveValue(shift)),
    ProfileArchiveField("Duty Status", archiveValue(dutyStatus)),
    ProfileArchiveField("Catatan", archiveValue(notes), isFullWidth = true),
)
