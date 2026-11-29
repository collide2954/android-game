package emberwood.server

class ChatFilter(private val now: () -> Long = System::currentTimeMillis) {
    companion object {
        const val MAX_LENGTH = 120
        const val BURST = 5
        const val WINDOW_MS = 5_000L
    }

    private val history = mutableMapOf<Int, ArrayDeque<Long>>()

    fun accept(senderId: Int, raw: String): String? {
        val text = raw.filter { !it.isISOControl() }.trim().take(MAX_LENGTH)
        if (text.isEmpty()) return null
        val t = now()
        val recent = history.getOrPut(senderId) { ArrayDeque() }
        while (recent.isNotEmpty() && t - recent.first() >= WINDOW_MS) recent.removeFirst()
        if (recent.size >= BURST) return null
        recent.addLast(t)
        return text
    }

    fun forget(senderId: Int) {
        history.remove(senderId)
    }
}
