package android.util

/** Shadows the android.jar stub, which returns null in unit tests. */
object Base64 {
    @JvmStatic
    fun encodeToString(input: ByteArray, flags: Int): String = java.util.Base64.getEncoder().withoutPadding().encodeToString(input)

    @JvmStatic
    fun decode(input: String, flags: Int): ByteArray = java.util.Base64.getDecoder().decode(input)
}
