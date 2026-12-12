/*
 * Artha - MbakCodec.kt
 *
 * Reading and writing of .mbak backup files (import and export).
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class ImportResult(val accounts: Int, val categories: Int, val records: Int, val skipped: Int)

/**
 * Reads and writes ".mbak" backup files, a format used by some Android expense apps, so people can
 * move their own data in and out of Artha. Artha contains no code from any other app.
 *
 * File layout (one line, no newline): base64(iv) ":" base64(hmac) ":" base64(AES-128-CBC ciphertext of a JSON document).
 * Keys come from PBKDF2-HMAC-SHA1 (10000 rounds, 48 bytes): the first 16 bytes are the AES key and the last 32 the
 * HMAC-SHA256 key. The password and salt are fixed values defined by the format itself; they protect nothing secret,
 * and files are not private against anyone who has them. Keep backups somewhere safe.
 */
object MbakCodec {
    /** Fixed password of the .mbak format, stored as Base64. */
    private const val FORMAT_PASSWORD = "bXlfbW9uZXlfcGFzc3dvcmQ="
    private val SALT = byteArrayOf(0x9b.toByte(), 0x29, 0xa8.toByte(), 0x9d.toByte(), 0xec.toByte(), 0xac.toByte(), 0x6a, 0x5b)

    private fun keys(): Pair<ByteArray, ByteArray> {
        val spec = PBEKeySpec(String(Base64.getDecoder().decode(FORMAT_PASSWORD)).toCharArray(), SALT, 10000, 384)
        val k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        return k.copyOfRange(0, 16) to k.copyOfRange(16, 48)
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray {
        val m = Mac.getInstance("HmacSHA256")
        m.init(SecretKeySpec(key, "HmacSHA256"))
        return m.doFinal(data)
    }

    fun decrypt(text: String): String {
        val parts = text.trim().split(":")
        require(parts.size == 3) { "This is not a .mbak backup file" }
        val dec = Base64.getDecoder()
        val iv = dec.decode(parts[0]); val mac = dec.decode(parts[1]); val ct = dec.decode(parts[2])
        val (aesKey, macKey) = keys()
        require(MessageDigest.isEqual(hmac(macKey, iv + ct), mac)) { "The backup is damaged or in an unsupported format" }
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), IvParameterSpec(iv))
        return String(c.doFinal(ct), Charsets.UTF_8)
    }

    fun encrypt(plain: String): String {
        val (aesKey, macKey) = keys()
        val iv = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKey, "AES"), IvParameterSpec(iv))
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        val enc = Base64.getEncoder()
        return enc.encodeToString(iv) + ":" + enc.encodeToString(hmac(macKey, iv + ct)) + ":" + enc.encodeToString(ct)
    }

    private fun paise(o: JSONObject, key: String): Long =
        if (!o.has(key) || o.isNull(key)) 0L
        else BigDecimal(o.get(key).toString()).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()

    private fun num(p: Long): Any = if (p % 100 == 0L) (p / 100) else BigDecimal.valueOf(p, 2)

    /** Merge a .mbak backup into the database. Records already present (same id) are skipped. */
    fun importText(db: Db, text: String): ImportResult {
        val root = JSONObject(decrypt(text))
        var na = 0; var nc = 0; var nr = 0; var skipped = 0
        db.inTx {
            val accMap = HashMap<Long, Long>()
            val catMap = HashMap<Long, Long>()

            fun mapAccount(o: JSONObject): Long {
                val oldId = o.getLong("id")
                accMap[oldId]?.let { return it }
                val name = o.getString("name")
                val existing = db.accountByName(name)
                val id = existing?.id ?: db.addAccount(name, o.optInt("icon", 325), paise(o, "initial"), "").also { na++ }
                accMap[oldId] = id
                return id
            }

            fun mapCategory(o: JSONObject): Long {
                val oldId = o.getLong("id")
                catMap[oldId]?.let { return it }
                val name = o.getString("name"); val type = o.getInt("type")
                val existing = db.categoryByNameType(name, type)
                val id = existing?.id ?: db.addCategory(name, type, o.optInt("icon", 0)).also { nc++ }
                catMap[oldId] = id
                return id
            }

            root.optJSONArray("accounts")?.let { a -> for (i in 0 until a.length()) mapAccount(a.getJSONObject(i)) }
            root.optJSONArray("categories")?.let { a -> for (i in 0 until a.length()) mapCategory(a.getJSONObject(i)) }

            root.optJSONArray("records")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.getLong("id")
                    if (db.hasRecord(id)) { skipped++; continue }
                    val type = o.getInt("type")
                    val rec = if (type == TRANSFER) {
                        Rec(id, o.getLong("time"), type, paise(o, "amount"), o.optString("note", ""),
                            mapAccount(o.getJSONObject("transferFrom")), 0, mapAccount(o.getJSONObject("transferTo")))
                    } else {
                        Rec(id, o.getLong("time"), type, paise(o, "amount"), o.optString("note", ""),
                            mapAccount(o.getJSONObject("account")), mapCategory(o.getJSONObject("category")))
                    }
                    db.saveRecord(rec)
                    nr++
                }
            }

            root.optJSONArray("budgets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val cat = o.optJSONObject("category") ?: continue
                    db.setBudget(mapCategory(cat), paise(o, "limit"))
                }
            }
        }
        db.relearnFromHistory()
        return ImportResult(na, nc, nr, skipped)
    }

    /** Export in the .mbak layout, so the file can be restored in apps that read this format. */
    fun exportText(db: Db): String {
        val accounts = db.accounts()
        val bal = db.balances()
        val cats = db.categories()
        val accBy = accounts.associateBy { it.id }
        val catBy = cats.associateBy { it.id }

        fun accJson(a: Account) = JSONObject().put("amount", num(bal[a.id] ?: 0L)).put("icon", a.icon)
            .put("id", a.id).put("initial", num(a.initial)).put("name", a.name)
        fun catJson(c: Category) = JSONObject().put("icon", c.icon).put("id", c.id).put("name", c.name).put("type", c.type)

        val recs = JSONArray()
        for (r in db.allRecords()) {
            val o = JSONObject().put("amount", num(r.amount)).put("id", r.id).put("note", r.note)
                .put("time", r.time).put("type", r.type)
            if (r.type == TRANSFER) {
                accBy[r.accountId]?.let { o.put("transferFrom", accJson(it)) }
                accBy[r.toAccountId]?.let { o.put("transferTo", accJson(it)) }
            } else {
                accBy[r.accountId]?.let { o.put("account", accJson(it)) }
                catBy[r.categoryId]?.let { o.put("category", catJson(it)) }
            }
            recs.put(o)
        }
        val budgets = JSONArray()
        db.budgets().forEach { (catId, lim) ->
            catBy[catId]?.let {
                budgets.put(JSONObject().put("amount", 0).put("category", catJson(it)).put("id", catId)
                    .put("limit", num(lim)).put("time", System.currentTimeMillis()))
            }
        }
        val root = JSONObject()
            .put("accounts", JSONArray().also { a -> accounts.forEach { a.put(accJson(it)) } })
            .put("budgets", budgets)
            .put("categories", JSONArray().also { a -> cats.forEach { a.put(catJson(it)) } })
            .put("records", recs)
        return encrypt(root.toString())
    }
}
