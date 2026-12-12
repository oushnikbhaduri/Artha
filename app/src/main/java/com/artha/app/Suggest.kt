/*
 * Artha - Suggest.kt
 *
 * Category and account suggestions for a queued SMS, using learned payee rules and keyword fallbacks.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

/** Guesses a category (and account) for a queued SMS. */
object Suggest {
    fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** Key for a saved note such as "Somdipta Panja - Laptop". */
    fun keyFromNote(note: String) = norm(note.substringBefore(" - "))

    /** Key for an SMS payee: a UPI id uses only the part before the @. */
    fun keyFromPayee(payee: String) = norm(payee.substringBefore("@"))

    /** Readable note: UPI id -> its first part. */
    fun noteFromPayee(payee: String) = payee.substringBefore("@").trim()

    private val keywords: List<Pair<List<String>, String>> = listOf(
        listOf("blinkit", "zepto", "bigbasket", "grofers", "swiggy", "zomato", "dominos", "restaurant", "cafe", "bakery", "sweets", "juice", "tea") to "Food",
        listOf("irctc", "railway", "uber", "ola", "metro", "redbus", "rapido", "parking") to "Transportation",
        listOf("amazon", "flipkart", "myntra", "meesho", "ajio", "bazaar", "bazar", "mart") to "Shopping",
        listOf("jio", "airtel", "vodafone", "bsnl", "recharge") to "Telephone",
        listOf("pharma", "medic", "hospital", "apollo", "clinic", "diagnos") to "Health",
        listOf("bookmyshow", "netflix", "spotify", "hotstar", "google play", "bigtree") to "Entertainment",
        listOf("school", "college", "institut", "university", "academy", "ramakrishna", "rkm") to "Education",
        listOf("petrol", "hpcl", "bpcl", "iocl", "fuel", "carfil") to "Car",
        listOf("electric", "wbsedcl", "cesc", "broadband", "laundry", "gas") to "Bills",
    )

    /** Category learned from earlier approvals/history, or null. */
    fun fromRules(rules: Map<Pair<String, Int>, Long>, payee: String, type: Int): Long? {
        val key = keyFromPayee(payee)
        if (key.length < 4) return null
        var bestLen = 0
        var best: Long? = null
        for ((k, v) in rules) {
            if (k.second != type) continue
            val rk = k.first
            if (rk.length >= 4 && (key.startsWith(rk) || rk.startsWith(key)) && rk.length > bestLen) {
                bestLen = rk.length
                best = v
            }
        }
        return best
    }

    /** Rules first, then keywords, then a person/other fallback. Returns 0 if nothing fits. */
    fun category(db: Db, payee: String, body: String, type: Int, cats: List<Category>): Long {
        fromRules(db.rules(), payee, type)?.let { return it }
        val text = (payee + " " + body).lowercase()
        if (type == EXPENSE) {
            for ((words, name) in keywords) {
                if (words.any { text.contains(it) }) cats.firstOrNull { it.name == name && it.type == type }?.let { return it.id }
            }
        } else if (type == INCOME) {
            if (text.contains("refund") || text.contains("reversal")) cats.firstOrNull { it.name == "Refunds" }?.let { return it.id }
            if (text.contains("interest")) cats.firstOrNull { it.name == "Interest" }?.let { return it.id }
        }
        val fallback = if (type == INCOME) "From Person" else "Person"
        return cats.firstOrNull { it.name == fallback && it.type == type }?.id
            ?: cats.firstOrNull { it.type == type }?.id ?: 0L
    }

    /** Account whose "SMS digits" match the SMS, else the default account, else the first one. */
    fun account(p: Pending, accounts: List<Account>, defaultId: Long): Long {
        if (p.tail.isNotEmpty()) {
            accounts.firstOrNull { it.tail.isNotEmpty() && it.tail.takeLast(4) == p.tail }?.let { return it.id }
        }
        return accounts.firstOrNull { it.id == defaultId }?.id ?: accounts.firstOrNull()?.id ?: 0L
    }

    private val emojis = mapOf(
        "food" to "🍔", "transportation" to "🚆", "shopping" to "🛍️", "bills" to "🧾", "telephone" to "📱",
        "health" to "💊", "education" to "🎓", "entertainment" to "🎬", "car" to "🚗", "clothing" to "👕",
        "home" to "🏠", "insurance" to "🛡️", "social" to "👥", "sport" to "⚽", "tax" to "🏛️", "person" to "🧑",
        "salary" to "💼", "refunds" to "↩️", "interest" to "🏦", "from person" to "🤝", "awards" to "🏆",
        "rental" to "🏘️", "sale" to "🏷️", "baby" to "🍼", "beauty" to "💄", "electronics" to "🔌",
        "coupons" to "🎟️", "grants" to "🎁", "lottery" to "🎰"
    )

    fun emoji(categoryName: String?): String = emojis[categoryName?.lowercase()] ?: "💰"
}
