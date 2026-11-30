package io.summerwarrior.loreweaver.data.model

/**
 * Lightweight, platform-agnostic reference to a media plate stored in the local media vault
 * and published alongside `world_bible.json` under `media/<filename>`.
 *
 * Intentionally free of `android.*` and `org.json.*` imports for Compose Multiplatform portability
 * and plain JVM unit testing.
 */
data class LoreMediaRef(
    val slot: String,
    val filename: String,
    val caption: String = "",
    val sourceUrl: String = ""
)

/**
 * Sanitization, normalization, and compact lossless persistence codec for [LoreMediaRef] lists.
 *
 * Persisted string format: pipe-delimited records (`|`) of semicolon-separated key=value fields
 * (`s=<slot>;f=<filename>;c=<caption>;u=<sourceUrl>`) with percent-encoding for `%`, `|`, `;`, `=`,
 * `\r`, and `\n` so arbitrary punctuation in captions or URLs round-trips losslessly.
 */
object LoreMediaRefCodec {

    const val MAX_SERIALIZED_LENGTH = 1600
    const val MAX_FILENAME_LENGTH = 80
    private const val MAX_SLOT_LENGTH = 64

    /**
     * Strips directory paths (`/` or `\`), prevents traversal (`..`), replaces unsafe characters
     * with `_`, preserves safe alphanumeric/`._-`, and caps at [MAX_FILENAME_LENGTH] chars.
     * Returns `""` if blank or no valid filename characters remain.
     */
    fun sanitizeFilename(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val leaf = trimmed
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
        if (leaf.isEmpty()) return ""

        val cleanedBuilder = StringBuilder(leaf.length)
        for (ch in leaf) {
            if (ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '.' || ch == '_' || ch == '-') {
                cleanedBuilder.append(ch)
            } else {
                cleanedBuilder.append('_')
            }
        }

        // Neutralize dot-dot sequences, collapse runs of '_', and strip stray '_' right before extension
        var safe = cleanedBuilder.toString()
        while (safe.contains("..")) {
            safe = safe.replace("..", "_")
        }
        while (safe.contains("__")) {
            safe = safe.replace("__", "_")
        }
        safe = safe.replace("_.", ".")
        safe = safe.trimStart('.', '_', '-').trimEnd('.', '_')

        if (safe.isEmpty() || safe.none { it.isLetterOrDigit() }) {
            return ""
        }

        if (safe.length <= MAX_FILENAME_LENGTH) {
            return safe
        }

        // Preserve file extension cleanly when truncating to 80 chars
        val dotIndex = safe.lastIndexOf('.')
        if (dotIndex > 0 && dotIndex >= safe.length - 10) {
            val ext = safe.substring(dotIndex)
            val maxBase = (MAX_FILENAME_LENGTH - ext.length).coerceAtLeast(1)
            val base = safe.substring(0, dotIndex).take(maxBase).trimEnd('.', '_')
            return (base.ifEmpty { "media" } + ext).take(MAX_FILENAME_LENGTH)
        }
        return safe.take(MAX_FILENAME_LENGTH)
    }

    /**
     * Produces a lowercase `a-z0-9_-` slot identifier compatible with `AssetResolver.resolve(slot)`,
     * auto-derived from [fallbackFilename]'s base name when [raw] is blank.
     */
    fun normalizeSlot(raw: String, fallbackFilename: String): String {
        val candidate = raw.trim().ifBlank {
            val safeFile = sanitizeFilename(fallbackFilename)
            val dotIdx = safeFile.lastIndexOf('.')
            if (dotIdx > 0) safeFile.substring(0, dotIdx) else safeFile
        }
        if (candidate.isBlank()) return "plate"

        val sb = StringBuilder(candidate.length)
        var lastWasUnderscore = false
        for (ch in candidate.lowercase()) {
            val isAllowed = ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_'
            if (isAllowed) {
                if (ch == '_') {
                    if (!lastWasUnderscore) {
                        sb.append('_')
                        lastWasUnderscore = true
                    }
                } else {
                    sb.append(ch)
                    lastWasUnderscore = false
                }
            } else if (!lastWasUnderscore) {
                sb.append('_')
                lastWasUnderscore = true
            }
        }

        val normalized = sb.toString().trim('_', '-').take(MAX_SLOT_LENGTH)
        return normalized.ifBlank { "plate" }
    }

    /**
     * Serializes [refs] into a compact, lossless pipe-delimited string strictly bounded to
     * [MAX_SERIALIZED_LENGTH] characters without ever cutting a record mid-token.
     */
    fun serializeList(refs: List<LoreMediaRef>): String {
        if (refs.isEmpty()) return ""

        val seenFilenames = HashSet<String>()
        val seenSlots = HashSet<String>()
        val result = StringBuilder()

        for (ref in refs) {
            val safeFile = sanitizeFilename(ref.filename)
            if (safeFile.isEmpty()) continue

            val baseSlot = normalizeSlot(ref.slot, safeFile)
            val fileKey = safeFile.lowercase()
            if (!seenFilenames.add(fileKey)) continue

            var uniqueSlot = baseSlot
            var suffix = 2
            while (!seenSlots.add(uniqueSlot.lowercase())) {
                uniqueSlot = "${baseSlot.take(MAX_SLOT_LENGTH - 4)}_$suffix"
                suffix++
            }

            val record = buildString {
                append("s=").append(escapeToken(uniqueSlot))
                append(";f=").append(escapeToken(safeFile))
                val trimmedCaption = ref.caption.trim()
                if (trimmedCaption.isNotEmpty()) {
                    append(";c=").append(escapeToken(trimmedCaption))
                }
                val trimmedUrl = ref.sourceUrl.trim()
                if (trimmedUrl.isNotEmpty()) {
                    append(";u=").append(escapeToken(trimmedUrl))
                }
            }

            val separatorLen = if (result.isEmpty()) 0 else 1
            if (result.length + separatorLen + record.length > MAX_SERIALIZED_LENGTH) {
                break
            }
            if (result.isNotEmpty()) {
                result.append('|')
            }
            result.append(record)
        }

        return result.toString()
    }

    /**
     * Parses a serialized media reference string back into a deduplicated list of [LoreMediaRef],
     * skipping blank or malformed tokens gracefully without throwing.
     */
    fun parseList(raw: String?): List<LoreMediaRef> {
        if (raw.isNullOrBlank()) return emptyList()

        val parsed = ArrayList<LoreMediaRef>()
        val seenFilenames = HashSet<String>()
        val seenSlots = HashSet<String>()

        for (record in raw.split('|')) {
            val trimmedRecord = record.trim()
            if (trimmedRecord.isEmpty()) continue

            var slot = ""
            var filename = ""
            var caption = ""
            var sourceUrl = ""

            for (field in trimmedRecord.split(';')) {
                val eqIdx = field.indexOf('=')
                if (eqIdx <= 0) continue
                val key = field.substring(0, eqIdx).trim()
                val value = unescapeToken(field.substring(eqIdx + 1))
                when (key) {
                    "s" -> slot = value
                    "f" -> filename = value
                    "c" -> caption = value
                    "u" -> sourceUrl = value
                }
            }

            val safeFile = sanitizeFilename(filename)
            if (safeFile.isEmpty()) continue
            val normalizedSlot = normalizeSlot(slot, safeFile)

            val fileKey = safeFile.lowercase()
            val slotKey = normalizedSlot.lowercase()
            if (fileKey in seenFilenames || slotKey in seenSlots) continue

            seenFilenames.add(fileKey)
            seenSlots.add(slotKey)
            parsed.add(
                LoreMediaRef(
                    slot = normalizedSlot,
                    filename = safeFile,
                    caption = caption.trim(),
                    sourceUrl = sourceUrl.trim()
                )
            )
        }

        return parsed
    }

    private fun escapeToken(value: String): String {
        val sb = StringBuilder(value.length + 8)
        for (ch in value) {
            when (ch) {
                '%' -> sb.append("%25")
                '|' -> sb.append("%7C")
                ';' -> sb.append("%3B")
                '=' -> sb.append("%3D")
                '\n' -> sb.append("%0A")
                '\r' -> sb.append("%0D")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescapeToken(value: String): String {
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%' && i + 2 < value.length) {
                val code = value.substring(i + 1, i + 3).uppercase()
                val decoded = when (code) {
                    "25" -> '%'
                    "7C" -> '|'
                    "3B" -> ';'
                    "3D" -> '='
                    "0A" -> '\n'
                    "0D" -> '\r'
                    else -> null
                }
                if (decoded != null) {
                    sb.append(decoded)
                    i += 3
                    continue
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }
}
