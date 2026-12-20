/*
 * Artha - Db.kt
 *
 * Local SQLite database: accounts, categories, transactions, budgets, the SMS review queue and learned category rules.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

const val EXPENSE = 2
const val INCOME = 1
const val TRANSFER = 3

/** [icon] is only kept for .mbak files; [art] is the 1-based picked illustration in [AccountArt] (0 = guess from the name). */
data class Account(val id: Long, val name: String, val icon: Int, val initial: Long, val tail: String, val art: Int = 0)
/** [sym] and [color] are 1-based picks from [CategoryLook]; 0 means automatic. [icon] is only kept for .mbak files. */
data class Category(val id: Long, val name: String, val type: Int, val icon: Int, val sym: Int = 0, val color: Int = 0, val note: String = "")
data class Rec(
    val id: Long = 0, val time: Long = System.currentTimeMillis(), val type: Int = EXPENSE,
    val amount: Long = 0, val note: String = "", val accountId: Long = 0,
    val categoryId: Long = 0, val toAccountId: Long = 0, val ref: String = ""
)
/** A payment that repeats ([freq]: 0 daily, 1 weekly, 2 monthly, 3 yearly). [auto] adds it by itself; otherwise it waits in Review. */
data class Recurring(
    val id: Long, val type: Int, val amount: Long, val accountId: Long, val categoryId: Long, val note: String,
    val freq: Int, val nextDue: Long, val auto: Boolean, val active: Boolean
)
/** Money being put aside for something. [due] is 0 when there is no deadline. */
data class Goal(val id: Long, val name: String, val target: Long, val saved: Long, val due: Long)
private const val RECURRING_SQL = "CREATE TABLE recurring(id INTEGER PRIMARY KEY AUTOINCREMENT, type INTEGER NOT NULL, amount INTEGER NOT NULL, account_id INTEGER NOT NULL, category_id INTEGER NOT NULL DEFAULT 0, note TEXT NOT NULL DEFAULT '', freq INTEGER NOT NULL, next_due INTEGER NOT NULL, auto INTEGER NOT NULL DEFAULT 0, active INTEGER NOT NULL DEFAULT 1)"
/** Money lent to or borrowed from someone. [dir] 1 = they owe you, 2 = you owe them. [paid] is what has been settled so far. */
data class Loan(val id: Long, val person: String, val dir: Int, val amount: Long, val paid: Long, val note: String, val time: Long)
private const val LOANS_SQL = "CREATE TABLE loans(id INTEGER PRIMARY KEY AUTOINCREMENT, person TEXT NOT NULL, dir INTEGER NOT NULL, amount INTEGER NOT NULL, paid INTEGER NOT NULL DEFAULT 0, note TEXT NOT NULL DEFAULT '', time INTEGER NOT NULL)"
private const val GOALS_SQL = "CREATE TABLE goals(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, target INTEGER NOT NULL, saved INTEGER NOT NULL DEFAULT 0, due INTEGER NOT NULL DEFAULT 0)"
data class Pending(
    val id: Long, val sender: String, val body: String, val received: Long, val amount: Long,
    val debit: Boolean, val payee: String, val ref: String, val tail: String, val balance: Long,
    /** Set when the account is already known, as for rows from an imported statement; 0 for SMS. */
    val accountId: Long = 0
)

class Db private constructor(ctx: Context) : SQLiteOpenHelper(ctx, "artha.db", null, 6) {
    private val appCtx: Context = ctx.applicationContext
    companion object {
        @Volatile private var inst: Db? = null
        fun get(ctx: Context): Db = inst ?: synchronized(this) {
            inst ?: Db(ctx.applicationContext).also { inst = it }
        }

        val DEFAULT_EXPENSE = listOf(
            "Food", "Transportation", "Shopping", "Bills", "Telephone", "Health", "Education",
            "Entertainment", "Car", "Clothing", "Home", "Insurance", "Social", "Sport", "Tax", "Person"
        )
        val DEFAULT_INCOME = listOf("Salary", "Refunds", "Interest", "From Person", "Awards", "Rental", "Sale")
    }

    override fun onCreate(d: SQLiteDatabase) {
        d.execSQL("CREATE TABLE accounts(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, icon INTEGER NOT NULL DEFAULT 325, initial INTEGER NOT NULL DEFAULT 0, tail TEXT NOT NULL DEFAULT '', art INTEGER NOT NULL DEFAULT 0)")
        d.execSQL("CREATE TABLE categories(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, type INTEGER NOT NULL, icon INTEGER NOT NULL DEFAULT 0, sym INTEGER NOT NULL DEFAULT 0, color INTEGER NOT NULL DEFAULT 0, note TEXT NOT NULL DEFAULT '')")
        d.execSQL("CREATE TABLE records(id INTEGER PRIMARY KEY, time INTEGER NOT NULL, type INTEGER NOT NULL, amount INTEGER NOT NULL, note TEXT NOT NULL DEFAULT '', account_id INTEGER NOT NULL, category_id INTEGER NOT NULL DEFAULT 0, to_account_id INTEGER NOT NULL DEFAULT 0, ref TEXT NOT NULL DEFAULT '')")
        d.execSQL("CREATE INDEX idx_rec_time ON records(time)")
        d.execSQL("CREATE INDEX idx_rec_ref ON records(ref)")
        d.execSQL("CREATE TABLE budgets(category_id INTEGER PRIMARY KEY, lim INTEGER NOT NULL)")
        d.execSQL("CREATE TABLE pending(id INTEGER PRIMARY KEY AUTOINCREMENT, hash TEXT UNIQUE NOT NULL, sender TEXT, body TEXT, received INTEGER, amount INTEGER, debit INTEGER, payee TEXT, ref TEXT, tail TEXT, balance INTEGER, account_id INTEGER NOT NULL DEFAULT 0, status INTEGER NOT NULL DEFAULT 0)")
        d.execSQL(RECURRING_SQL)
        d.execSQL(GOALS_SQL)
        d.execSQL(LOANS_SQL)
        d.execSQL("CREATE TABLE rules(key TEXT NOT NULL, type INTEGER NOT NULL, category_id INTEGER NOT NULL, PRIMARY KEY(key, type))")
        d.execSQL("INSERT INTO accounts(name, icon) VALUES('Cash', 301)")
        for (n in DEFAULT_EXPENSE) d.execSQL("INSERT INTO categories(name, type) VALUES(?, ?)", arrayOf(n, EXPENSE))
        for (n in DEFAULT_INCOME) d.execSQL("INSERT INTO categories(name, type) VALUES(?, ?)", arrayOf(n, INCOME))
    }

    override fun onUpgrade(d: SQLiteDatabase, o: Int, n: Int) {
        if (o < 2) {
            d.execSQL("ALTER TABLE categories ADD COLUMN sym INTEGER NOT NULL DEFAULT 0")
            d.execSQL("ALTER TABLE categories ADD COLUMN color INTEGER NOT NULL DEFAULT 0")
            d.execSQL("ALTER TABLE categories ADD COLUMN note TEXT NOT NULL DEFAULT ''")
        }
        if (o < 3) d.execSQL("ALTER TABLE accounts ADD COLUMN art INTEGER NOT NULL DEFAULT 0")
        if (o < 4) d.execSQL("ALTER TABLE pending ADD COLUMN account_id INTEGER NOT NULL DEFAULT 0")
        if (o < 5) { d.execSQL(RECURRING_SQL); d.execSQL(GOALS_SQL) }
        if (o < 6) d.execSQL(LOANS_SQL)
    }

    private fun <T> q(sql: String, args: Array<String> = emptyArray(), f: (Cursor) -> T): List<T> {
        val out = ArrayList<T>()
        readableDatabase.rawQuery(sql, args).use { c -> while (c.moveToNext()) out.add(f(c)) }
        return out
    }

    fun <T> inTx(block: () -> T): T {
        val d = writableDatabase
        d.beginTransaction()
        try {
            val r = block()
            d.setTransactionSuccessful()
            return r
        } finally {
            d.endTransaction()
        }
    }

    // ---------- accounts ----------
    fun accounts(): List<Account> =
        q("SELECT id,name,icon,initial,tail,art FROM accounts ORDER BY id") {
            Account(it.getLong(0), it.getString(1), it.getInt(2), it.getLong(3), it.getString(4), it.getInt(5))
        }

    fun accountByName(name: String): Account? = accounts().firstOrNull { it.name.equals(name, true) }

    fun addAccount(name: String, icon: Int, initial: Long, tail: String, art: Int = 0): Long {
        val cv = ContentValues().apply { put("name", name); put("icon", icon); put("initial", initial); put("tail", tail); put("art", art) }
        return writableDatabase.insert("accounts", null, cv)
    }

    fun updateAccount(a: Account) {
        val cv = ContentValues().apply { put("name", a.name); put("initial", a.initial); put("tail", a.tail); put("art", a.art) }
        writableDatabase.update("accounts", cv, "id=?", arrayOf(a.id.toString()))
    }

    /** Only allowed when the account has no transactions. */
    fun accountCounts(): Map<Long, Int> {
        val m = HashMap<Long, Int>()
        q("SELECT account_id, to_account_id FROM records") { it.getLong(0) to it.getLong(1) }.forEach { (a, b) ->
            m[a] = (m[a] ?: 0) + 1
            if (b > 0 && b != a) m[b] = (m[b] ?: 0) + 1
        }
        return m
    }

    fun deleteAccount(id: Long): Boolean {
        val n = q("SELECT COUNT(*) FROM records WHERE account_id=? OR to_account_id=?", arrayOf(id.toString(), id.toString())) { it.getInt(0) }[0]
        if (n > 0) return false
        writableDatabase.delete("accounts", "id=?", arrayOf(id.toString()))
        writableDatabase.delete("recurring", "account_id=?", arrayOf(id.toString()))
        return true
    }

    /**
     * Deletes an account and deals with its transactions: moves them to [moveTo] when it is above 0, otherwise
     * deletes them. A transfer that would end up between one account and itself is removed.
     */
    fun deleteAccountWith(id: Long, moveTo: Long) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            val a = arrayOf<Any>(id)
            if (moveTo > 0) {
                d.execSQL("UPDATE records SET account_id=? WHERE account_id=?", arrayOf<Any>(moveTo, id))
                d.execSQL("UPDATE records SET to_account_id=? WHERE to_account_id=?", arrayOf<Any>(moveTo, id))
                d.execSQL("DELETE FROM records WHERE type=$TRANSFER AND account_id=to_account_id")
            } else {
                d.execSQL("DELETE FROM records WHERE account_id=? OR to_account_id=?", arrayOf<Any>(id, id))
            }
            if (moveTo > 0) d.execSQL("UPDATE recurring SET account_id=? WHERE account_id=?", arrayOf<Any>(moveTo, id))
            else d.execSQL("DELETE FROM recurring WHERE account_id=?", a)
            d.execSQL("DELETE FROM accounts WHERE id=?", a)
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
    }

    fun balances(): Map<Long, Long> {
        val m = HashMap<Long, Long>()
        accounts().forEach { m[it.id] = it.initial }
        q("SELECT account_id,type,SUM(amount) FROM records GROUP BY account_id,type") {
            Triple(it.getLong(0), it.getInt(1), it.getLong(2))
        }.forEach { (a, t, s) ->
            m[a] = (m[a] ?: 0L) + (if (t == INCOME) s else -s)
        }
        q("SELECT to_account_id,SUM(amount) FROM records WHERE type=3 GROUP BY to_account_id") {
            it.getLong(0) to it.getLong(1)
        }.forEach { (a, s) -> m[a] = (m[a] ?: 0L) + s }
        return m
    }

    // ---------- categories ----------
    fun categories(): List<Category> =
        q("SELECT id,name,type,icon,sym,color,note FROM categories ORDER BY type DESC, name") {
            Category(it.getLong(0), it.getString(1), it.getInt(2), it.getInt(3), it.getInt(4), it.getInt(5), it.getString(6))
        }

    fun categoryByNameType(name: String, type: Int): Category? =
        categories().firstOrNull { it.name.equals(name, true) && it.type == type }

    fun addCategory(name: String, type: Int, icon: Int = 0): Long {
        val cv = ContentValues().apply { put("name", name); put("type", type); put("icon", icon) }
        return writableDatabase.insert("categories", null, cv)
    }

    fun addCategoryFull(name: String, type: Int, sym: Int, color: Int, note: String): Long {
        val cv = ContentValues().apply { put("name", name); put("type", type); put("sym", sym); put("color", color); put("note", note) }
        return writableDatabase.insert("categories", null, cv)
    }

    fun updateCategory(id: Long, name: String, sym: Int, color: Int, note: String) {
        val cv = ContentValues().apply { put("name", name); put("sym", sym); put("color", color); put("note", note) }
        writableDatabase.update("categories", cv, "id=?", arrayOf(id.toString()))
    }

    /** Number of transactions per category id. */
    fun categoryCounts(): Map<Long, Int> =
        q("SELECT category_id, COUNT(*) FROM records GROUP BY category_id") { it.getLong(0) to it.getInt(1) }.toMap()

    /**
     * Deletes a category. Its transactions move to [moveTo] (0 means no category), learned rules follow
     * them (or are dropped), and its budget is removed.
     */
    fun deleteCategory(id: Long, moveTo: Long) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            d.execSQL("UPDATE records SET category_id=? WHERE category_id=?", arrayOf(moveTo, id))
            if (moveTo > 0) d.execSQL("UPDATE rules SET category_id=? WHERE category_id=?", arrayOf(moveTo, id))
            else d.execSQL("DELETE FROM rules WHERE category_id=?", arrayOf(id))
            d.execSQL("DELETE FROM budgets WHERE category_id=?", arrayOf(id))
            d.execSQL("DELETE FROM categories WHERE id=?", arrayOf(id))
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
    }

    // ---------- records ----------
    private fun toRec(c: Cursor) = Rec(
        c.getLong(0), c.getLong(1), c.getInt(2), c.getLong(3), c.getString(4),
        c.getLong(5), c.getLong(6), c.getLong(7), c.getString(8)
    )
    private val recCols = "id,time,type,amount,note,account_id,category_id,to_account_id,ref"

    fun records(from: Long, to: Long, search: String = ""): List<Rec> =
        q(
            "SELECT $recCols FROM records WHERE time>=? AND time<? AND (?='' OR lower(note) LIKE ?) ORDER BY time DESC",
            arrayOf(from.toString(), to.toString(), search, "%${search.lowercase()}%")
        ) { toRec(it) }

    fun recent(limit: Int): List<Rec> =
        q("SELECT $recCols FROM records ORDER BY time DESC LIMIT $limit") { toRec(it) }

    /** Number of records per category since [since], most used first. */
    fun categoryUse(since: Long, type: Int): List<Long> =
        q("SELECT category_id,COUNT(*) c FROM records WHERE time>=? AND type=? GROUP BY category_id ORDER BY c DESC",
            arrayOf(since.toString(), type.toString())) { it.getLong(0) }

    fun allRecords(): List<Rec> = q("SELECT $recCols FROM records ORDER BY time") { toRec(it) }

    fun hasRecord(id: Long): Boolean = q("SELECT 1 FROM records WHERE id=?", arrayOf(id.toString())) { 1 }.isNotEmpty()

    /** Inserts or updates. A new record (id == 0) gets a unique id based on its timestamp. */
    fun saveRecord(r: Rec): Long {
        var id = r.id
        if (id == 0L) {
            id = r.time
            while (hasRecord(id)) id++
        }
        val cv = ContentValues().apply {
            put("id", id); put("time", r.time); put("type", r.type); put("amount", r.amount)
            put("note", r.note); put("account_id", r.accountId); put("category_id", r.categoryId)
            put("to_account_id", r.toAccountId); put("ref", r.ref)
        }
        writableDatabase.insertWithOnConflict("records", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        return id
    }

    fun deleteRecord(id: Long) {
        writableDatabase.delete("records", "id=?", arrayOf(id.toString()))
        Bills.delete(appCtx, id)
    }

    /** Pair(income, expense) in paise. */
    fun monthTotals(from: Long, to: Long): Pair<Long, Long> {
        var inc = 0L
        var exp = 0L
        q("SELECT type,SUM(amount) FROM records WHERE time>=? AND time<? AND type IN (1,2) GROUP BY type", arrayOf(from.toString(), to.toString())) {
            it.getInt(0) to it.getLong(1)
        }.forEach { (t, s) -> if (t == INCOME) inc = s else exp = s }
        return inc to exp
    }

    fun categoryTotals(from: Long, to: Long, type: Int): List<Pair<Long, Long>> =
        q(
            "SELECT category_id,SUM(amount) s FROM records WHERE time>=? AND time<? AND type=? GROUP BY category_id ORDER BY s DESC",
            arrayOf(from.toString(), to.toString(), type.toString())
        ) { it.getLong(0) to it.getLong(1) }

    fun refSeen(ref: String): Boolean =
        q("SELECT 1 FROM records WHERE ref=? UNION SELECT 1 FROM pending WHERE ref=?", arrayOf(ref, ref)) { 1 }.isNotEmpty()

    // ---------- budgets ----------
    fun budgets(): Map<Long, Long> =
        q("SELECT category_id,lim FROM budgets") { it.getLong(0) to it.getLong(1) }.toMap()

    fun setBudget(categoryId: Long, limit: Long) {
        if (limit <= 0) {
            writableDatabase.delete("budgets", "category_id=?", arrayOf(categoryId.toString()))
        } else {
            val cv = ContentValues().apply { put("category_id", categoryId); put("lim", limit) }
            writableDatabase.insertWithOnConflict("budgets", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    // ---------- recurring and goals ----------
    fun recurringList(): List<Recurring> =
        q("SELECT id,type,amount,account_id,category_id,note,freq,next_due,auto,active FROM recurring ORDER BY next_due") {
            Recurring(it.getLong(0), it.getInt(1), it.getLong(2), it.getLong(3), it.getLong(4), it.getString(5) ?: "",
                it.getInt(6), it.getLong(7), it.getInt(8) == 1, it.getInt(9) == 1)
        }

    fun saveRecurring(r: Recurring) {
        val cv = ContentValues().apply {
            put("type", r.type); put("amount", r.amount); put("account_id", r.accountId); put("category_id", r.categoryId)
            put("note", r.note); put("freq", r.freq); put("next_due", r.nextDue)
            put("auto", if (r.auto) 1 else 0); put("active", if (r.active) 1 else 0)
        }
        if (r.id == 0L) writableDatabase.insert("recurring", null, cv)
        else writableDatabase.update("recurring", cv, "id=?", arrayOf(r.id.toString()))
    }

    fun setRecurringNext(id: Long, next: Long) {
        val cv = ContentValues().apply { put("next_due", next) }
        writableDatabase.update("recurring", cv, "id=?", arrayOf(id.toString()))
    }

    fun deleteRecurring(id: Long) {
        writableDatabase.delete("recurring", "id=?", arrayOf(id.toString()))
    }

    fun loans(): List<Loan> =
        q("SELECT id,person,dir,amount,paid,note,time FROM loans ORDER BY time DESC, id DESC") {
            Loan(it.getLong(0), it.getString(1) ?: "", it.getInt(2), it.getLong(3), it.getLong(4), it.getString(5) ?: "", it.getLong(6))
        }

    fun saveLoan(l: Loan) {
        val cv = ContentValues().apply {
            put("person", l.person); put("dir", l.dir); put("amount", l.amount)
            put("paid", l.paid.coerceIn(0, l.amount)); put("note", l.note); put("time", l.time)
        }
        if (l.id == 0L) writableDatabase.insert("loans", null, cv)
        else writableDatabase.update("loans", cv, "id=?", arrayOf(l.id.toString()))
    }

    /** Records [delta] more settled on a loan, never beyond the amount or below zero. */
    fun payLoan(id: Long, delta: Long) {
        writableDatabase.execSQL("UPDATE loans SET paid = MIN(amount, MAX(0, paid + ?)) WHERE id=?", arrayOf<Any>(delta, id))
    }

    fun deleteLoan(id: Long) {
        writableDatabase.delete("loans", "id=?", arrayOf(id.toString()))
    }

    fun goals(): List<Goal> =
        q("SELECT id,name,target,saved,due FROM goals ORDER BY id") { Goal(it.getLong(0), it.getString(1) ?: "", it.getLong(2), it.getLong(3), it.getLong(4)) }

    fun saveGoal(g: Goal) {
        val cv = ContentValues().apply { put("name", g.name); put("target", g.target); put("saved", g.saved); put("due", g.due) }
        if (g.id == 0L) writableDatabase.insert("goals", null, cv)
        else writableDatabase.update("goals", cv, "id=?", arrayOf(g.id.toString()))
    }

    /** Adds [delta] to what is saved for a goal (negative takes money out, never below zero). */
    fun addToGoal(id: Long, delta: Long) {
        writableDatabase.execSQL("UPDATE goals SET saved = MAX(0, saved + ?) WHERE id=?", arrayOf<Any>(delta, id))
    }

    fun deleteGoal(id: Long) {
        writableDatabase.delete("goals", "id=?", arrayOf(id.toString()))
    }

    // ---------- SMS queue ----------
    fun insertPending(p: Pending, hash: String): Boolean {
        val cv = ContentValues().apply {
            put("hash", hash); put("sender", p.sender); put("body", p.body); put("received", p.received)
            put("amount", p.amount); put("debit", if (p.debit) 1 else 0); put("payee", p.payee)
            put("ref", p.ref); put("tail", p.tail); put("balance", p.balance); put("account_id", p.accountId)
        }
        return writableDatabase.insertWithOnConflict("pending", null, cv, SQLiteDatabase.CONFLICT_IGNORE) != -1L
    }

    fun pendingList(): List<Pending> =
        q("SELECT id,sender,body,received,amount,debit,payee,ref,tail,balance,account_id FROM pending WHERE status=0 ORDER BY received") {
            Pending(it.getLong(0), it.getString(1) ?: "", it.getString(2) ?: "", it.getLong(3), it.getLong(4),
                it.getInt(5) == 1, it.getString(6) ?: "", it.getString(7) ?: "", it.getString(8) ?: "", it.getLong(9), it.getLong(10))
        }

    fun pendingCount(): Int = q("SELECT COUNT(*) FROM pending WHERE status=0") { it.getInt(0) }[0]

    fun setPendingStatus(id: Long, status: Int) {
        val cv = ContentValues().apply { put("status", status) }
        writableDatabase.update("pending", cv, "id=?", arrayOf(id.toString()))
    }

    /** Confirm a queued SMS: create the record, mark it done and remember the category for this payee. */
    fun approve(p: Pending, r: Rec, payeeKey: String) = inTx {
        saveRecord(r.copy(ref = p.ref))
        setPendingStatus(p.id, 1)
        if (r.type != TRANSFER && payeeKey.length >= 4 && r.categoryId > 0) learn(payeeKey, r.type, r.categoryId)
    }

    // ---------- learned rules ----------
    fun rules(): Map<Pair<String, Int>, Long> =
        q("SELECT key,type,category_id FROM rules") { (it.getString(0) to it.getInt(1)) to it.getLong(2) }.toMap()

    fun learn(key: String, type: Int, categoryId: Long) {
        val cv = ContentValues().apply { put("key", key); put("type", type); put("category_id", categoryId) }
        writableDatabase.insertWithOnConflict("rules", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Rebuild rules from past transactions: the most common category per payee wins. */
    fun relearnFromHistory(): Int {
        val counts = HashMap<Pair<String, Int>, HashMap<Long, Int>>()
        q("SELECT note,type,category_id FROM records WHERE type IN (1,2) AND category_id>0 AND note!=''") {
            Triple(it.getString(0), it.getInt(1), it.getLong(2))
        }.forEach { (note, type, cat) ->
            val key = Suggest.keyFromNote(note)
            if (key.length >= 4) {
                val m = counts.getOrPut(key to type) { HashMap() }
                m[cat] = (m[cat] ?: 0) + 1
            }
        }
        inTx {
            counts.forEach { (k, m) -> learn(k.first, k.second, m.maxByOrNull { it.value }!!.key) }
        }
        return counts.size
    }
}
