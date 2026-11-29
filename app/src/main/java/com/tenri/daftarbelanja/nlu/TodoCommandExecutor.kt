package com.tenri.daftarbelanja.nlu

import com.tenri.daftarbelanja.data.TodoRepository
import com.tenri.daftarbelanja.data.normalizeItemName

/**
 * Menjalankan aksi hasil parsing AI untuk fitur tugas. Satu executor dipakai
 * untuk dua level — overview (daftar tugas) dan detail (tugas di dalam list) —
 * karena logika matching/klarifikasinya identik; yang berbeda hanya sumber data,
 * kata benda di pesan, dan dukungan status selesai.
 */
class TodoCommandExecutor(
    private val repository: TodoRepository,
) {
    suspend fun executeOnLists(
        actions: List<TodoAction>,
        lastAffectedTitle: String?,
    ): CommandResult = execute(actions, lastAffectedTitle, ListScope())

    suspend fun executeOnTasks(
        listId: Long,
        actions: List<TodoAction>,
        lastAffectedTitle: String?,
    ): CommandResult = execute(actions, lastAffectedTitle, TaskScope(listId))

    private data class Entry(
        val id: Long,
        val title: String,
        val normalizedTitle: String,
        val isDone: Boolean,
    )

    private interface Scope {
        val noun: String
        val supportsDone: Boolean
        suspend fun entries(): List<Entry>
        suspend fun insert(title: String)
        suspend fun save(id: Long, newTitle: String?, isDone: Boolean?): Boolean
        suspend fun remove(id: Long): Boolean
    }

    private inner class ListScope : Scope {
        override val noun = "daftar tugas"
        override val supportsDone = false

        override suspend fun entries(): List<Entry> = repository.getLists().map {
            Entry(it.id, it.title, it.normalizedTitle, isDone = false)
        }

        override suspend fun insert(title: String) {
            repository.addList(title)
        }

        override suspend fun save(id: Long, newTitle: String?, isDone: Boolean?): Boolean {
            val list = repository.getLists().firstOrNull { it.id == id } ?: return false
            return repository.updateList(list.copy(title = newTitle ?: list.title))
        }

        override suspend fun remove(id: Long): Boolean = repository.deleteList(id)
    }

    private inner class TaskScope(private val listId: Long) : Scope {
        override val noun = "tugas"
        override val supportsDone = true

        override suspend fun entries(): List<Entry> = repository.getTasks(listId).map {
            Entry(it.id, it.title, it.normalizedTitle, it.isDone)
        }

        override suspend fun insert(title: String) {
            repository.addTask(listId, title)
        }

        override suspend fun save(id: Long, newTitle: String?, isDone: Boolean?): Boolean {
            val task = repository.getTasks(listId).firstOrNull { it.id == id } ?: return false
            return repository.updateTask(
                task.copy(
                    title = newTitle ?: task.title,
                    isDone = isDone ?: task.isDone,
                ),
            )
        }

        override suspend fun remove(id: Long): Boolean = repository.deleteTask(id)
    }

    private suspend fun execute(
        actions: List<TodoAction>,
        lastAffectedTitle: String?,
        scope: Scope,
    ): CommandResult {
        if (actions.isEmpty()) return CommandResult.Clarification("Perintah belum bisa dipahami. Coba ulangi dengan lebih jelas.")

        val messages = mutableListOf<String>()
        var lastAffected = lastAffectedTitle

        for (action in actions) {
            when (action) {
                is TodoAction.Add -> {
                    if (action.titles.isEmpty()) {
                        return CommandResult.Clarification("Judulnya belum terdengar jelas.")
                    }
                    action.titles.forEach { scope.insert(it) }
                    messages += if (action.titles.size == 1) {
                        "${action.titles.single().sentenceCase()} ditambahkan."
                    } else {
                        "${action.titles.size} ${scope.noun} ditambahkan."
                    }
                    lastAffected = action.titles.last()
                }

                TodoAction.Read -> {
                    messages += readEntries(scope)
                }

                is TodoAction.Update -> {
                    val result = updateEntry(action, lastAffected, scope)
                    if (result !is CommandResult.Success) return result
                    messages += result.message
                    result.lastAffectedName?.let { lastAffected = it }
                }

                is TodoAction.Delete -> {
                    val result = deleteEntry(action, lastAffected, scope)
                    if (result !is CommandResult.Success) return result
                    messages += result.message
                    lastAffected = null
                }

                is TodoAction.Search -> {
                    val result = searchEntries(action.targetName, scope)
                    if (result !is CommandResult.Success) return result
                    messages += result.message
                }
            }
        }

        return CommandResult.Success(
            message = messages.joinToString(" "),
            lastAffectedName = lastAffected,
        )
    }

    private suspend fun updateEntry(
        action: TodoAction.Update,
        lastAffectedTitle: String?,
        scope: Scope,
    ): CommandResult {
        val effectiveDone = action.isDone.takeIf { scope.supportsDone }
        if (action.newName == null && effectiveDone == null) {
            return CommandResult.Clarification("Perubahan apa yang mau dilakukan?")
        }
        val entry = resolveEntry(action.targetName, lastAffectedTitle, scope)
            ?: return targetNotFoundOrUnclear(action.targetName, lastAffectedTitle, scope, "diubah")

        return runCatching { scope.save(entry.id, action.newName?.trim()?.takeIf { it.isNotEmpty() }, effectiveDone) }.fold(
            onSuccess = { updated ->
                if (!updated) return CommandResult.Failure("${entry.title} tidak ditemukan.")
                val message = when (effectiveDone) {
                    true -> "${entry.title.sentenceCase()} ditandai selesai."
                    false -> "${entry.title.sentenceCase()} dikembalikan ke belum selesai."
                    null -> "${entry.title.sentenceCase()} diubah."
                }
                CommandResult.Success(message, action.newName ?: entry.title)
            },
            onFailure = {
                CommandResult.Failure("Perubahan tidak valid. Cek judulnya.")
            },
        )
    }

    private suspend fun deleteEntry(
        action: TodoAction.Delete,
        lastAffectedTitle: String?,
        scope: Scope,
    ): CommandResult {
        val targetName = action.targetName?.takeIf { it.isNotBlank() } ?: lastAffectedTitle
        if (action.allMatches) {
            val matches = targetName?.let { findMatchingEntries(it, scope) }.orEmpty()
            if (matches.isEmpty()) {
                return CommandResult.Clarification(
                    targetName?.let { "$it tidak ditemukan." } ?: "${scope.noun.sentenceCase()} mana yang mau dihapus?",
                )
            }
            val deleted = matches.count { scope.remove(it.id) }
            if (deleted == 0) return CommandResult.Failure("${matches.first().title} gagal dihapus.")
            val message = if (deleted == 1) {
                "${matches.first().title.sentenceCase()} dihapus."
            } else {
                val names = matches.map { it.title.sentenceCase() }.distinct()
                "$deleted ${scope.noun} dihapus: ${names.joinToString(", ")}."
            }
            return CommandResult.Success(message, null)
        }

        val entry = resolveEntry(action.targetName, lastAffectedTitle, scope)
            ?: return targetNotFoundOrUnclear(action.targetName, lastAffectedTitle, scope, "dihapus")

        return if (scope.remove(entry.id)) {
            CommandResult.Success("${entry.title.sentenceCase()} dihapus.", null)
        } else {
            CommandResult.Failure("${entry.title} tidak ditemukan.")
        }
    }

    private suspend fun searchEntries(targetName: String?, scope: Scope): CommandResult {
        if (targetName.isNullOrBlank()) {
            return CommandResult.Clarification("${scope.noun.sentenceCase()} apa yang mau dicari?")
        }
        val matches = findMatchingEntries(targetName, scope)
        if (matches.isEmpty()) {
            return CommandResult.Success("$targetName tidak ditemukan.", null)
        }
        val details = matches.joinToString("; ") { entry ->
            if (scope.supportsDone) {
                val status = if (entry.isDone) "sudah selesai" else "belum selesai"
                "${entry.title.sentenceCase()} $status"
            } else {
                entry.title.sentenceCase()
            }
        }
        val message = if (matches.size == 1) {
            "$details."
        } else {
            "Ada ${matches.size} ${scope.noun} cocok: $details."
        }
        return CommandResult.Success(message, null)
    }

    private suspend fun readEntries(scope: Scope): String {
        val entries = scope.entries()
        if (!scope.supportsDone) {
            if (entries.isEmpty()) return "Belum ada daftar tugas."
            return "Daftar tugas: ${entries.joinToString(", ") { it.title.sentenceCase() }}."
        }
        if (entries.isEmpty()) return "Belum ada tugas."
        val pending = entries.filterNot { it.isDone }
        if (pending.isEmpty()) return "Semua tugas sudah selesai."
        return "Tugas belum selesai: ${pending.joinToString(", ") { it.title.sentenceCase() }}."
    }

    private suspend fun findMatchingEntries(targetName: String, scope: Scope): List<Entry> {
        val normalizedTarget = normalizeItemName(targetName)
        val allEntries = scope.entries()
        val exact = allEntries.filter { it.normalizedTitle == normalizedTarget }
        val matches = exact.ifEmpty {
            allEntries.filter { normalizedNameMatches(it.normalizedTitle, normalizedTarget) }
        }
        return matches.sortedBy { it.isDone }
    }

    // Entry belum selesai didahulukan saat resolve — aksi seperti hapus atau
    // rename hampir selalu ditujukan ke yang belum selesai.
    private suspend fun resolveEntry(
        targetName: String?,
        lastAffectedTitle: String?,
        scope: Scope,
    ): Entry? {
        val effectiveTarget = targetName?.takeIf { it.isNotBlank() } ?: lastAffectedTitle ?: return null
        val normalizedTarget = normalizeItemName(effectiveTarget)
        val allEntries = scope.entries()
        val pools = listOf(allEntries.filterNot { it.isDone }, allEntries.filter { it.isDone })
        for (pool in pools) {
            val exact = pool.filter { it.normalizedTitle == normalizedTarget }
            if (exact.size == 1) return exact.single()
            if (exact.size > 1) return null
            val partial = pool.filter { normalizedNameMatches(it.normalizedTitle, normalizedTarget) }
            if (partial.size == 1) return partial.single()
            if (partial.size > 1) return null
        }
        return null
    }

    private suspend fun targetNotFoundOrUnclear(
        targetName: String?,
        lastAffectedTitle: String?,
        scope: Scope,
        operation: String,
    ): CommandResult.Clarification {
        val effectiveTarget = targetName?.takeIf { it.isNotBlank() } ?: lastAffectedTitle
        if (effectiveTarget == null) {
            return CommandResult.Clarification("${scope.noun.sentenceCase()} mana yang mau $operation?")
        }
        val normalizedTarget = normalizeItemName(effectiveTarget)
        val matches = scope.entries()
            .filter { normalizedNameMatches(it.normalizedTitle, normalizedTarget) }
            .sortedBy { it.isDone }
        return if (matches.size > 1) {
            CommandResult.Clarification("Ada beberapa ${scope.noun} mirip: ${matches.joinToString(", ") { it.title }}. Yang mana yang dimaksud?")
        } else {
            CommandResult.Clarification("$effectiveTarget tidak ditemukan.")
        }
    }
}
