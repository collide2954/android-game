package emberwood.client

object ServerAddress {
    const val DEFAULT = "ws://10.0.2.2:8080/ws"
    private const val DEFAULT_PORT = 8080

    fun normalize(input: String): String {
        var s = input.trim()
        if (s.isEmpty()) return DEFAULT
        var secure = false
        when {
            s.startsWith("https://") -> { secure = true; s = s.removePrefix("https://") }
            s.startsWith("http://") -> s = s.removePrefix("http://")
            s.startsWith("wss://") -> { secure = true; s = s.removePrefix("wss://") }
            s.startsWith("ws://") -> s = s.removePrefix("ws://")
        }
        val slash = s.indexOf('/')
        val hostPort = if (slash >= 0) s.substring(0, slash) else s
        val path = if (slash >= 0) s.substring(slash) else "/ws"
        val withPort = if (':' in hostPort || secure) hostPort else "$hostPort:$DEFAULT_PORT"
        return (if (secure) "wss://" else "ws://") + withPort + path
    }

    fun display(url: String): String = url.removePrefix("wss://").removePrefix("ws://").removeSuffix("/ws")
}
