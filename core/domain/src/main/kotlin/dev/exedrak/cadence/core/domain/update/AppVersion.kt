package dev.exedrak.cadence.core.domain.update

/** A release version, `major.minor.patch`, ordered numerically (so 0.10.0 is newer than 0.9.0). */
public data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<AppVersion> {
    init {
        require(major >= 0 && minor >= 0 && patch >= 0) { "Version parts can't be negative: $major.$minor.$patch" }
    }

    override fun compareTo(other: AppVersion): Int =
        compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })

    override fun toString(): String = "$major.$minor.$patch"

    public companion object {
        private val pattern = Regex("""v?(\d{1,6})\.(\d{1,6})\.(\d{1,6})(?:[-+].*)?""")

        /**
         * Reads `0.2.0`, a tag such as `v0.2.0`, or a build name such as `0.2.0-debug` (the suffix is ignored).
         * Returns `null` for anything else.
         */
        public fun parse(text: String): AppVersion? =
            pattern.matchEntire(text.trim())?.destructured?.let { (major, minor, patch) ->
                AppVersion(major.toInt(), minor.toInt(), patch.toInt())
            }
    }
}
