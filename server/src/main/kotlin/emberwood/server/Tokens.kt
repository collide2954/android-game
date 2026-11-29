package emberwood.server

import java.security.MessageDigest
import java.security.SecureRandom

object Tokens {
    private val random = SecureRandom()

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    fun generate(): String = hex(ByteArray(32).also { random.nextBytes(it) })

    fun hash(token: String): String = hex(MessageDigest.getInstance("SHA-256").digest(token.toByteArray()))
}
