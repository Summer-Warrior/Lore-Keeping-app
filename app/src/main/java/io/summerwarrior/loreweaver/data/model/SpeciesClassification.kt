package io.summerwarrior.loreweaver.data.model

/**
 * Canonical 3-tier species classification model for crossover world-building.
 *
 * Pure Kotlin (zero `android.*` imports) for Windows/Linux/macOS Compose Multiplatform portability.
 *
 * Tiers:
 * - [SpeciesTierType.OFFICIAL]: Official species dex number (`1..N`, auto-expanding with NO 1025 cap) + form label.
 * - [SpeciesTierType.FUSION]: Dual-species crossover fusion (`headDex` / `bodyDex`, both `1..N`, NO cap).
 * - [SpeciesTierType.UNIQUE_FAKEMON]: Original/custom species registry code (`F-001`, `F-042`, `F-1000`, ...).
 */
enum class SpeciesTierType(val label: String) {
    OFFICIAL("Official (1..N)"),
    FUSION("Fusion (Head/Body)"),
    UNIQUE_FAKEMON("Unique Fakemon (F-001+)")
}

sealed class SpeciesClassification {
    abstract val tier: SpeciesTierType

    /**
     * Canonical, lossless string representation persisted in Firestore, local drafts, and exports.
     */
    abstract fun serialize(): String

    /**
     * Human-readable badge suitable for chips, infoboxes, and Markdown exports.
     */
    abstract fun displayBadge(): String

    data class Official(
        val dex: Int,
        val form: String = DEFAULT_FORM
    ) : SpeciesClassification() {
        val normalizedForm: String = form.trim().ifBlank { DEFAULT_FORM }

        init {
            require(dex > 0) {
                "Official species dex number must be a positive integer (>= 1), got: $dex"
            }
        }

        override val tier: SpeciesTierType = SpeciesTierType.OFFICIAL

        override fun serialize(): String = "$PREFIX_OFFICIAL:$dex:$normalizedForm"

        override fun displayBadge(): String = "#${formatDex(dex)} ($normalizedForm)"
    }

    data class Fusion(
        val headDex: Int,
        val bodyDex: Int
    ) : SpeciesClassification() {
        init {
            require(headDex > 0) {
                "Fusion headDex must be a positive integer (>= 1), got: $headDex"
            }
            require(bodyDex > 0) {
                "Fusion bodyDex must be a positive integer (>= 1), got: $bodyDex"
            }
        }

        override val tier: SpeciesTierType = SpeciesTierType.FUSION

        override fun serialize(): String = "$PREFIX_FUSION:$headDex/$bodyDex"

        override fun displayBadge(): String = "Fusion #${formatDex(headDex)} / #${formatDex(bodyDex)}"
    }

    data class UniqueFakemon(
        val code: String
    ) : SpeciesClassification() {
        val normalizedCode: String = normalizeFakemonCode(code)
            ?: throw IllegalArgumentException(
                "UniqueFakemon code must match F-001+ format (e.g., F-001, F-1042), got: '$code'"
            )

        override val tier: SpeciesTierType = SpeciesTierType.UNIQUE_FAKEMON

        override fun serialize(): String = "$PREFIX_FAKEMON:$normalizedCode"

        override fun displayBadge(): String = "Fakemon $normalizedCode"
    }

    companion object {
        const val DEFAULT_FORM = "Base"
        private const val PREFIX_OFFICIAL = "OFFICIAL"
        private const val PREFIX_FUSION = "FUSION"
        private const val PREFIX_FAKEMON = "FAKEMON"
        private const val ALT_PREFIX_FAKEMON = "UNIQUE_FAKEMON"

        private val FAKEMON_CODE_REGEX = Regex("""^F-(\d{3,})$""", RegexOption.IGNORE_CASE)
        private val OFFICIAL_SHORTHAND_REGEX = Regex("""^#?(\d+)(?:\s*(?:\(([^)]+)\)|:\s*(.+)))?$""")
        private val FUSION_SHORTHAND_REGEX = Regex("""^#?(\d+)\s*[/+:]\s*#?(\d+)$""")

        /**
         * Formats any positive dex number (`1..N`) without ever truncating or imposing an upper cap.
         * Numbers under 1000 are zero-padded to 3 digits (`001`..`999`); `1000+` expand naturally (`1025`, `1026`, `99999`).
         */
        fun formatDex(dex: Int): String {
            require(dex > 0) { "Dex number must be positive (>= 1), got: $dex" }
            return if (dex < 1000) dex.toString().padStart(3, '0') else dex.toString()
        }

        /**
         * Normalizes and validates a Fakemon code (`F-001+`, positive index >= 1).
         * Returns `null` if invalid (e.g., `F-000`, `F-12`, blank, or non-numeric).
         */
        fun normalizeFakemonCode(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            val stripped = when {
                trimmed.startsWith("$PREFIX_FAKEMON:", ignoreCase = true) ->
                    trimmed.substring(PREFIX_FAKEMON.length + 1).trim()
                trimmed.startsWith("$ALT_PREFIX_FAKEMON:", ignoreCase = true) ->
                    trimmed.substring(ALT_PREFIX_FAKEMON.length + 1).trim()
                else -> trimmed
            }
            val match = FAKEMON_CODE_REGEX.matchEntire(stripped) ?: return null
            val digits = match.groupValues[1]
            val numericValue = digits.toIntOrNull() ?: return null
            if (numericValue <= 0) return null
            val formattedDigits = if (numericValue < 1000 && digits.length == 3) {
                digits
            } else if (numericValue < 1000) {
                numericValue.toString().padStart(3, '0')
            } else {
                numericValue.toString()
            }
            return "F-$formattedDigits"
        }

        fun isValidFakemonCode(raw: String?): Boolean = normalizeFakemonCode(raw) != null

        /**
         * Safely parses either a canonical serialized string (`OFFICIAL:25:Base`, `FUSION:6/150`, `FAKEMON:F-001`)
         * or user-friendly shorthands (`#25`, `1200 (Mega)`, `6/150`, `F-001`).
         * Returns `null` for blank or malformed input without throwing.
         */
        fun parse(raw: String?): SpeciesClassification? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()

            // 1. Canonical OFFICIAL:<dex>[:<form>]
            if (trimmed.startsWith("$PREFIX_OFFICIAL:", ignoreCase = true)) {
                val remainder = trimmed.substring(PREFIX_OFFICIAL.length + 1).trim()
                val colonIdx = remainder.indexOf(':')
                val dexPart = if (colonIdx >= 0) remainder.substring(0, colonIdx).trim() else remainder
                val formPart = if (colonIdx >= 0) remainder.substring(colonIdx + 1).trim() else DEFAULT_FORM
                val dex = dexPart.toIntOrNull() ?: return null
                if (dex <= 0) return null
                return Official(dex = dex, form = formPart.ifBlank { DEFAULT_FORM })
            }

            // 2. Canonical FUSION:<headDex>/<bodyDex>
            if (trimmed.startsWith("$PREFIX_FUSION:", ignoreCase = true)) {
                val remainder = trimmed.substring(PREFIX_FUSION.length + 1).trim()
                val match = FUSION_SHORTHAND_REGEX.matchEntire(remainder) ?: return null
                val head = match.groupValues[1].toIntOrNull() ?: return null
                val body = match.groupValues[2].toIntOrNull() ?: return null
                if (head <= 0 || body <= 0) return null
                return Fusion(headDex = head, bodyDex = body)
            }

            // 3. Canonical FAKEMON:<code`> / UNIQUE_FAKEMON:<code>
            if (trimmed.startsWith("$PREFIX_FAKEMON:", ignoreCase = true) ||
                trimmed.startsWith("$ALT_PREFIX_FAKEMON:", ignoreCase = true)
            ) {
                val normalized = normalizeFakemonCode(trimmed) ?: return null
                return UniqueFakemon(normalized)
            }

            // 4. Shorthand Fakemon code (`F-001`)
            normalizeFakemonCode(trimmed)?.let { normalized ->
                return UniqueFakemon(normalized)
            }

            // 5. Shorthand Fusion (`6/150`, `#6 / #150`, `1200+1500`)
            FUSION_SHORTHAND_REGEX.matchEntire(trimmed)?.let { match ->
                val head = match.groupValues[1].toIntOrNull() ?: return null
                val body = match.groupValues[2].toIntOrNull() ?: return null
                if (head > 0 && body > 0) {
                    return Fusion(headDex = head, bodyDex = body)
                }
                return null
            }

            // 6. Shorthand Official (`25`, `#25`, `#1200 (Alolan)`)
            OFFICIAL_SHORTHAND_REGEX.matchEntire(trimmed)?.let { match ->
                val dex = match.groupValues[1].toIntOrNull() ?: return null
                if (dex <= 0) return null
                val form = match.groupValues[2].ifBlank { match.groupValues[3] }.trim().ifBlank { DEFAULT_FORM }
                return Official(dex = dex, form = form)
            }

            return null
        }

        /**
         * Scans existing species codes across the workspace and generates the next sequential
         * unique Fakemon registry code (`F-001`, `F-002`, ..., `F-999`, `F-1000`, ...).
         */
        fun nextUniqueFakemonCode(existingCodes: Iterable<String>): String {
            var maxIndex = 0
            for (raw in existingCodes) {
                val parsed = parse(raw) as? UniqueFakemon ?: continue
                val num = parsed.normalizedCode.removePrefix("F-").toIntOrNull() ?: continue
                if (num > maxIndex) {
                    maxIndex = num
                }
            }
            val next = maxIndex + 1
            val digits = if (next < 1000) next.toString().padStart(3, '0') else next.toString()
            return "F-$digits"
        }
    }
}
