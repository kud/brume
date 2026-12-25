package app.beansontoast.brume.core.sound

/**
 * A mix kept under a name. Its [levels] are those it had when it was kept, for the output it was kept
 * on ([output]): elsewhere each sound starts at that output's own level, so a mix made on a speaker
 * never comes out loud in headphones. They stay on this phone: a file or a sync carries the mix without them.
 */
data class SavedMix(
    val id: String,
    val name: String,
    val mix: Mix,
    val levels: Map<Sound, Float> = emptyMap(),
    val output: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deleted: Boolean = false,
) {
    /** The level to give [sound] on [now], or null to leave it to that output. */
    fun levelOn(now: String?, sound: Sound): Float? = if (output != null && output == now) levels[sound]?.let(LevelRules::clampLevel) else null

    /** « Too loud » while it played: no level of its own is above what is left of it. */
    fun softened(now: Map<Sound, Float>): SavedMix = copy(levels = levels.mapValues { (s, l) -> now[s]?.let { minOf(l, it) } ?: l })

    /** What stays of a removed mix, so that a sync never brings it back. */
    fun tombstone(at: Long) = SavedMix(id, "", Mix(emptyList()), createdAt = createdAt, updatedAt = at, deleted = true)

    companion object {
        /** [name], or « [name] 2 », « [name] 3 »… when it is taken. */
        fun freeName(name: String, taken: Collection<String>): String =
            if (name !in taken) name else generateSequence(2) { it + 1 }.map { "$name $it" }.first { it !in taken }

        fun encodeLevels(levels: Map<Sound, Float>): String = levels.entries.joinToString(",") { "${it.key.key}=${it.value}" }

        fun decodeLevels(text: String): Map<Sound, Float> = text.split(',').mapNotNull { part ->
            val (key, level) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            Sound.parse(key)?.let { s -> level.toFloatOrNull()?.takeIf { it in 0f..1f }?.let { s to it } }
        }.toMap()
    }
}
