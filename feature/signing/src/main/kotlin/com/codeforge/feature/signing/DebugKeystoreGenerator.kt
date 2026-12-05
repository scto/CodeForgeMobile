// Modul: :feature:signing
package com.codeforge.feature.signing

import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Erzeugt einen Android-Debug-Keystore (PKCS12) ohne `keytool` – auch beim ersten App-Start, bevor ein JDK installiert
 * ist. Werte wie bei Android Studio: Alias [ALIAS], Store- und Key-Passwort [PASSWORD], Zertifikat „CN=Android Debug,
 * O=Android, C=US“, RSA 2048, SHA256withRSA, [VALIDITY_YEARS] Jahre gültig. Das selbstsignierte X.509-Zertifikat wird
 * direkt als DER kodiert (Android bringt keine Zertifikats-Erzeugung mit).
 */
object DebugKeystoreGenerator {
    /** Alias des Debug-Schlüssels (Android-Standard). */
    const val ALIAS = "androiddebugkey"

    /** Store- und Key-Passwort (Android-Standard; keytool und AGP verlangen ein Passwort). */
    const val PASSWORD = "android"

    /** Gültigkeit in Jahren. */
    const val VALIDITY_YEARS = 30

    private const val KEY_SIZE = 2048
    private const val SERIAL_BITS = 63
    private const val UTC_TIME_LAST_YEAR = 2049
    private const val OID_SHA256_RSA = "1.2.840.113549.1.1.11"
    private const val OID_COUNTRY = "2.5.4.6"
    private const val OID_ORGANIZATION = "2.5.4.10"
    private const val OID_COMMON_NAME = "2.5.4.3"

    /** Schreibt einen neuen Debug-Keystore nach [target]. */
    fun generate(target: File, now: Date = Date()) {
        val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_SIZE, SecureRandom()) }.generateKeyPair()
        val certificate = selfSigned(keyPair, now)
        val store = KeyStore.getInstance("PKCS12").apply { load(null, null) }
        store.setKeyEntry(ALIAS, keyPair.private, PASSWORD.toCharArray(), arrayOf(certificate))
        target.parentFile?.mkdirs()
        target.outputStream().use { store.store(it, PASSWORD.toCharArray()) }
    }

    /** Ob [file] ein mit den Standardwerten lesbarer Debug-Keystore ist. */
    fun isReadable(file: File): Boolean = runCatching {
        listOf("PKCS12", "JKS").any { type ->
            runCatching {
                val store = KeyStore.getInstance(type)
                file.inputStream().use { store.load(it, PASSWORD.toCharArray()) }
                store.isKeyEntry(ALIAS)
            }.getOrDefault(false)
        }
    }.getOrDefault(false)

    private fun selfSigned(keyPair: KeyPair, now: Date): X509Certificate {
        val until = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            time = now
            add(Calendar.YEAR, VALIDITY_YEARS)
        }.time
        val name = Der.seq(
            Der.set(Der.seq(Der.oid(OID_COUNTRY), Der.printable("US"))),
            Der.set(Der.seq(Der.oid(OID_ORGANIZATION), Der.utf8("Android"))),
            Der.set(Der.seq(Der.oid(OID_COMMON_NAME), Der.utf8("Android Debug"))),
        )
        val algorithm = Der.seq(Der.oid(OID_SHA256_RSA), Der.NULL)
        val tbs = Der.seq(
            Der.explicit0(Der.integer(BigInteger.valueOf(2))),
            Der.integer(BigInteger(SERIAL_BITS, SecureRandom()).add(BigInteger.ONE)),
            algorithm,
            name,
            Der.seq(time(now), time(until)),
            name,
            keyPair.public.encoded,
        )
        val signature = Signature.getInstance("SHA256withRSA").run {
            initSign(keyPair.private)
            update(tbs)
            sign()
        }
        val der = Der.seq(tbs, algorithm, Der.bitString(signature))
        return CertificateFactory.getInstance("X.509").generateCertificate(der.inputStream()) as X509Certificate
    }

    // Bis 2049 UTCTime, danach GeneralizedTime (RFC 5280).
    private fun time(date: Date): ByteArray {
        val year = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = date }.get(Calendar.YEAR)
        val utc = year <= UTC_TIME_LAST_YEAR
        val format = SimpleDateFormat(if (utc) "yyMMddHHmmss'Z'" else "yyyyMMddHHmmss'Z'", Locale.ROOT)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
        return Der.tlv(if (utc) Der.UTC_TIME else Der.GENERALIZED_TIME, format.format(date).toByteArray(Charsets.US_ASCII))
    }
}

/** Minimaler DER-Kodierer für das Debug-Zertifikat. */
internal object Der {
    const val UTC_TIME = 0x17
    const val GENERALIZED_TIME = 0x18
    private const val INTEGER = 0x02
    private const val BIT_STRING = 0x03
    private const val OBJECT_ID = 0x06
    private const val UTF8 = 0x0C
    private const val PRINTABLE = 0x13
    private const val SEQUENCE = 0x30
    private const val SET = 0x31
    private const val CONTEXT_0 = 0xA0
    private const val SHORT_LENGTH_MAX = 0x7F
    private const val LONG_LENGTH_FLAG = 0x80
    private const val BYTE_MASK = 0xFF
    private const val BITS_PER_BYTE = 8
    private const val BASE128 = 7
    private const val LOW7 = 0x7F
    private const val OID_FIRST_ARC = 40

    /** ASN.1 NULL. */
    val NULL = byteArrayOf(0x05, 0x00)

    fun seq(vararg parts: ByteArray) = tlv(SEQUENCE, concat(parts))
    fun set(vararg parts: ByteArray) = tlv(SET, concat(parts))
    fun explicit0(inner: ByteArray) = tlv(CONTEXT_0, inner)
    fun integer(value: BigInteger) = tlv(INTEGER, value.toByteArray())
    fun utf8(text: String) = tlv(UTF8, text.toByteArray(Charsets.UTF_8))
    fun printable(text: String) = tlv(PRINTABLE, text.toByteArray(Charsets.US_ASCII))
    fun bitString(bits: ByteArray) = tlv(BIT_STRING, byteArrayOf(0) + bits)

    fun oid(dotted: String): ByteArray {
        val arcs = dotted.split('.').map { it.toLong() }
        val out = ByteArrayOutputStream()
        out.write((arcs[0] * OID_FIRST_ARC + arcs[1]).toInt())
        arcs.drop(2).forEach { arc ->
            val groups = generateSequence(arc) { (it shr BASE128).takeIf { rest -> rest > 0 } }
                .map { (it and LOW7.toLong()).toInt() }
                .toList()
                .reversed()
            groups.forEachIndexed { i, g -> out.write(if (i < groups.lastIndex) g or LONG_LENGTH_FLAG else g) }
        }
        return tlv(OBJECT_ID, out.toByteArray())
    }

    fun tlv(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val n = content.size
        if (n <= SHORT_LENGTH_MAX) {
            out.write(n)
        } else {
            val bytes = generateSequence(n) { (it shr BITS_PER_BYTE).takeIf { rest -> rest > 0 } }
                .map { it and BYTE_MASK }
                .toList()
                .reversed()
            out.write(LONG_LENGTH_FLAG or bytes.size)
            bytes.forEach { out.write(it) }
        }
        out.write(content)
        return out.toByteArray()
    }

    private fun concat(parts: Array<out ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        parts.forEach { out.write(it) }
        return out.toByteArray()
    }
}
