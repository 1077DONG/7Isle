package com.qihaodao.xdnmb.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 发新串的草稿。 */
@Serializable
data class NewThreadDraft(
    val title: String = "",
    val content: String = "",
    val name: String = "",
    val savedAt: Long = 0L,
) {
    val isEmpty: Boolean get() = content.isBlank() && title.isBlank()
}

/**
 * 「发新串」的草稿（1.3.1b）。
 *
 * ## 为什么回复有草稿、发新串没有
 * 回复的草稿（[ReplyDraftStore]）只活在内存里，够用：它绑在串号上，
 * 只要进程还在、只要还在同一个串里，切来切去都不会丢。
 * 发新串不一样——它是**手机里一个独立的入口**，写完一段长文、切出去查个资料、
 * 回来进程被系统回收，内容就没了。所以它要落盘。
 *
 * ## 为什么只存一份
 * 发新串一次只能写一条，多份草稿没有意义，反而要在入口处选「续写哪一份」。
 * 只留最后一份，语义是「上次没写完的那条」。
 *
 * ## 存在记录库
 * 正文可能几 KB，属于用户内容而不是设置项，跟着 [StoreFiles.RECORD_KEYS] 走。
 * 但它**不参与导入导出**（见 `BackupStore.SKIP_KEYS`）：草稿是半成品，
 * 搬到另一台机器上接着写没有意义，还会把那台机器的草稿顶掉。
 */
class NewThreadDraftStore(private val dataStore: DataStore<Preferences>) {

    companion object {
        val KEY_DRAFT = stringPreferencesKey("new_thread_draft")

        /** 草稿正文的字符上限，防止异常内容把文件撑大。 */
        private const val MAX_CHARS = 60_000
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    suspend fun load(): NewThreadDraft {
        val raw = dataStore.data.first()[KEY_DRAFT] ?: return NewThreadDraft()
        val draft = runCatching { json.decodeFromString<NewThreadDraft>(raw) }.getOrNull()
        return draft ?: NewThreadDraft()
    }

    /**
     * 存一份。正文与标题都空时**直接清掉**——否则「什么都没写就退出」也会留下一份空草稿，
     * 下次进来看到一张有草稿却空无一物的表单。
     */
    suspend fun save(draft: NewThreadDraft) {
        if (draft.isEmpty) {
            clear()
            return
        }
        dataStore.edit { prefs ->
            prefs[KEY_DRAFT] = json.encodeToString(
                draft.copy(
                    title = draft.title.take(MAX_CHARS),
                    content = draft.content.take(MAX_CHARS),
                    savedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(KEY_DRAFT) }
    }
}
