package com.hardyfinn.todotxt

import androidx.compose.runtime.mutableStateListOf
import java.io.File
import java.time.LocalDate

/** One line of the list. */
data class Item(
    val id: Long,
    val text: String,
    val tag: String,
    val done: Boolean,
    val doneDate: String,
)

/**
 * The whole list, kept in a plain todo.txt-style file on the phone:
 *   open item #tag
 *   x 2026-12-13 done item #tag
 * Open items come first in list order, then done items, newest first.
 */
class Store(private val file: File) {
    val items = mutableStateListOf<Item>()
    private var nextId = 1L

    /** Called after every save, for the optional copy in Google Drive. */
    var onSaved: () -> Unit = {}

    val openItems: List<Item> get() = items.filter { !it.done }
    val doneItems: List<Item> get() = items.filter { it.done }
    val allTags: List<String> get() = items.map { it.tag }.filter { it.isNotEmpty() }.distinct().sorted()

    fun firstDoneIndex(): Int = items.indexOfFirst { it.done }.let { if (it < 0) items.size else it }

    fun load() {
        items.clear()
        if (file.exists()) {
            val parsed = file.readLines().mapNotNull { if (it.isBlank()) Item(nextId++, "", "", false, "") else parse(it) }
            items.addAll(parsed.filter { !it.done })
            items.addAll(parsed.filter { it.done })
        }
    }

    fun save() {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(asText())
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
        onSaved()
    }

    fun asText(): String = items.joinToString("") { format(it) + "\n" }

    fun snapshot(): List<Item> = items.toList()

    fun restore(snap: List<Item>) {
        items.clear()
        items.addAll(snap)
        save()
    }

    /** Adds at the top; [defaultTag] is used when the text has no #tag. Returns the new item's id. */
    fun add(raw: String, defaultTag: String = ""): Long? {
        val (text, tag) = splitTag(raw)
        if (text.isEmpty()) return null
        val id = nextId++
        items.add(0, Item(id, text, tag.ifEmpty { cleanTag(defaultTag) }, false, ""))
        save()
        return id
    }

    /** Tick moves an item to the top of Done; untick moves it to the top of the list. */
    fun toggle(id: Long) {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0 || items[idx].text.isEmpty()) return
        val item = items.removeAt(idx)
        if (item.done) {
            items.add(0, item.copy(done = false, doneDate = ""))
        } else {
            items.add(firstDoneIndex(), item.copy(done = true, doneDate = today()))
        }
        save()
    }

    /** Adds a blank line (a divider) at the top. */
    fun addBlank(): Long {
        val id = nextId++
        items.add(0, Item(id, "", "", false, ""))
        save()
        return id
    }

    /** Drag-to-reorder step: put [fromId] where [toId] is. Only between open items; saved when the drag ends. */
    fun move(fromId: Long, toId: Long) {
        val from = items.indexOfFirst { it.id == fromId }
        val to = items.indexOfFirst { it.id == toId }
        if (from < 0 || to < 0 || items[from].done || items[to].done) return
        items.add(to, items.removeAt(from))
    }

    fun moveToTop(id: Long) {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0 || items[idx].done) return
        items.add(0, items.removeAt(idx))
        save()
    }

    /** Bottom of the open items (just above Done). */
    fun moveToBottom(id: Long) {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0 || items[idx].done) return
        val item = items.removeAt(idx)
        items.add(firstDoneIndex(), item)
        save()
    }

    fun delete(id: Long) {
        items.removeAll { it.id == id }
        save()
    }

    fun update(id: Long, text: String, tag: String) {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0 || text.isBlank()) return
        items[idx] = items[idx].copy(text = text.trim(), tag = cleanTag(tag))
        save()
    }

    /** Swap two neighbouring open items while dragging (saved when the drag ends). */
    fun swap(a: Int, b: Int) {
        if (a !in items.indices || b !in items.indices) return
        val t = items[a]
        items[a] = items[b]
        items[b] = t
    }

    /** days < 0 means never. days == 0 clears every done item. */
    fun clearDone(days: Int) {
        if (days < 0) return
        val today = LocalDate.now()
        val before = items.size
        items.removeAll { item ->
            item.done && (days == 0 || runCatching {
                !LocalDate.parse(item.doneDate).plusDays(days.toLong()).isAfter(today)
            }.getOrDefault(false))
        }
        if (items.size != before) save()
    }

    /** Adds the lines of a text file: open ones at the top, done ones at the top of Done. Returns how many. */
    fun import(text: String): Int {
        val parsed = text.lines().mapNotNull { parse(it) }
        val open = parsed.filter { !it.done }
        val done = parsed.filter { it.done }
        items.addAll(0, open)
        items.addAll(firstDoneIndex(), done)
        save()
        return parsed.size
    }

    private fun parse(raw: String): Item? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        var done = false
        var date = ""
        // Friendly to lists copied from other apps.
        for (p in listOf("- [ ] ", "* [ ] ", "[ ] ", "☐ ")) if (s.startsWith(p)) s = s.removePrefix(p).trim()
        for (p in listOf("- [x] ", "- [X] ", "* [x] ", "[x] ", "[X] ", "☑ ", "☒ ")) {
            if (s.startsWith(p)) { s = s.removePrefix(p).trim(); done = true }
        }
        if (s.startsWith("x ")) {
            done = true
            s = s.substring(2).trim()
            val first = s.substringBefore(' ')
            if (DATE_RE.matches(first)) {
                date = first
                s = s.substringAfter(' ', "").trim()
            }
        }
        val (text, tag) = splitTag(s)
        if (text.isEmpty()) return null
        return Item(nextId++, text, tag, done, if (done && date.isEmpty()) today() else date)
    }

    private fun format(i: Item): String = if (i.text.isEmpty()) "" else buildString {
        if (i.done) append("x ").append(i.doneDate).append(' ')
        append(i.text)
        if (i.tag.isNotEmpty()) append(" #").append(i.tag)
    }

    companion object {
        private val DATE_RE = Regex("""\d{4}-\d{2}-\d{2}""")
        private val TAG_RE = Regex("""\s#(\S+)\s*$""")

        fun today(): String = LocalDate.now().toString()

        fun cleanTag(t: String): String = t.trim().removePrefix("#").replace(Regex("""\s+"""), "")

        /** "Buy oil #car" -> ("Buy oil", "car"). A tag only counts at the very end. */
        fun splitTag(raw: String): Pair<String, String> {
            val s = " " + raw.trim()
            val m = TAG_RE.find(s) ?: return raw.trim() to ""
            return s.substring(0, m.range.first).trim() to m.groupValues[1]
        }
    }
}
