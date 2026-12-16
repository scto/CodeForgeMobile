package com.codeforge.plugin.versionlens

/** Versionsvergleich (numerische Teile, Vorabversionen wie `-alpha`, `-rc1`, `-SNAPSHOT` niedriger als die Version). */
object Versions {
    private val PRE = Regex("""(?i)(alpha|beta|rc|cr|m\d|milestone|preview|eap|snapshot|dev|-pre)""")

    fun isPreRelease(v: String): Boolean = PRE.containsMatchIn(v)

    fun compare(a: String, b: String): Int {
        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until maxOf(pa.first.size, pb.first.size)) {
            val x = pa.first.getOrElse(i) { 0 }
            val y = pb.first.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        // Gleiche Zahlen: Version ohne Zusatz ist neuer als die mit Zusatz (1.0 > 1.0-rc1).
        return when {
            pa.second.isEmpty() && pb.second.isNotEmpty() -> 1
            pa.second.isNotEmpty() && pb.second.isEmpty() -> -1
            else -> pa.second.compareTo(pb.second, ignoreCase = true)
        }
    }

    private fun parts(v: String): Pair<List<Long>, String> {
        val numeric = v.takeWhile { it.isDigit() || it == '.' }.trim('.')
        val nums = numeric.split('.').filter { it.isNotEmpty() }.map { it.toLongOrNull() ?: 0L }
        return nums to v.substring(numeric.length).trimStart('-', '.', '+')
    }

    /** Neueste Version aus [candidates]; Vorabversionen nur, wenn [current] selbst eine ist. */
    fun latest(current: String, candidates: Collection<String>): String? {
        val allowPre = isPreRelease(current)
        return candidates.filter { allowPre || !isPreRelease(it) }.maxWithOrNull(::compare)
    }

    /** Ob [latest] neuer als [current] ist. */
    fun isNewer(latest: String, current: String): Boolean = compare(latest, current) > 0
}
