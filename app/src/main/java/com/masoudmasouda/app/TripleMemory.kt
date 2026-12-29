package com.masoudmasouda.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * ذاكرة ثلاثية مشفرة (ملف جيميني الرابع، مجمع بلا مكتبات إضافية):
 * خاصة بمسعود، خاصة بمسعودة، ومشتركة. سر الواحد لا يعرفه الآخر
 * إلا بمشاركة صريحة من المستخدم. التشفير AES-GCM بمفتاح Keystore.
 */

enum class MemoryScope { MASOUD_PRIVATE, MASOUDA_PRIVATE, SHARED }
enum class PrivacyMode { NORMAL, SECRET_CHAT, GUEST, CHILD }

data class MemoryItem(
    val id: String = UUID.randomUUID().toString(),
    val scope: MemoryScope,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val dateKey: String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE),
    val sharedByUserPermission: Boolean = false
)

class TripleMemory(context: Context) {
    private val prefs = context.getSharedPreferences("masoud_triple_memory", Context.MODE_PRIVATE)

    @Volatile var privacyMode: PrivacyMode = PrivacyMode.NORMAL

    fun canSave(scope: MemoryScope): Boolean = when (privacyMode) {
        PrivacyMode.NORMAL -> true
        PrivacyMode.SECRET_CHAT, PrivacyMode.GUEST -> false
        PrivacyMode.CHILD -> scope == MemoryScope.SHARED
    }

    @Synchronized
    fun save(scope: MemoryScope, text: String): MemoryItem? {
        val clean = text.trim()
        if (clean.isEmpty() || !canSave(scope)) return null
        val item = MemoryItem(scope = scope, text = clean)
        persist(loadAll() + item)
        return item
    }

    fun memoriesFor(character: CharacterType): List<MemoryItem> {
        val privateScope = when (character) {
            CharacterType.MASOUD -> MemoryScope.MASOUD_PRIVATE
            CharacterType.MASOUDA -> MemoryScope.MASOUDA_PRIVATE
        }
        return loadAll()
            .filter { it.scope == privateScope || it.scope == MemoryScope.SHARED }
            .sortedByDescending { it.createdAt }
    }

    fun listAllForManagement(): List<MemoryItem> =
        loadAll().sortedByDescending { it.createdAt }

    @Synchronized
    fun update(id: String, newText: String): Boolean {
        val clean = newText.trim()
        if (clean.isEmpty()) return false
        val items = loadAll().toMutableList()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return false
        items[index] = items[index].copy(text = clean)
        persist(items)
        return true
    }

    @Synchronized
    fun delete(id: String): Boolean {
        val items = loadAll().toMutableList()
        val removed = items.removeAll { it.id == id }
        if (removed) persist(items)
        return removed
    }

    @Synchronized
    fun shareWithOtherByUserPermission(id: String): MemoryItem? {
        val original = loadAll().firstOrNull { it.id == id } ?: return null
        if (original.scope == MemoryScope.SHARED) return original
        val copy = MemoryItem(
            scope = MemoryScope.SHARED, text = original.text,
            sharedByUserPermission = true
        )
        persist(loadAll() + copy)
        return copy
    }

    @Synchronized
    fun forgetLast(): Boolean {
        val items = loadAll()
        val last = items.maxByOrNull { it.createdAt } ?: return false
        persist(items.filter { it.id != last.id })
        return true
    }

    @Synchronized
    fun forgetToday(): Int {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val items = loadAll()
        val kept = items.filter { it.dateKey != today }
        persist(kept)
        return items.size - kept.size
    }

    @Synchronized
    fun deleteEverything() {
        prefs.edit().remove(KEY_ITEMS).apply()
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv, Base64.NO_WRAP) + "." +
            Base64.encodeToString(data, Base64.NO_WRAP)
    }

    private fun decrypt(payload: String): String? = runCatching {
        val parts = payload.split(".")
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val data = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        cipher.doFinal(data).toString(Charsets.UTF_8)
    }.getOrNull()

    @Synchronized
    private fun loadAll(): List<MemoryItem> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        val plain = decrypt(raw) ?: return emptyList()
        return runCatching {
            val array = JSONArray(plain)
            buildList {
                for (i in 0 until array.length()) add(fromJson(array.getJSONObject(i)))
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    private fun persist(items: List<MemoryItem>) {
        val array = JSONArray().apply { items.forEach { put(it.toJson()) } }
        prefs.edit().putString(KEY_ITEMS, encrypt(array.toString())).apply()
    }

    private fun MemoryItem.toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("scope", scope.name); put("text", text)
        put("createdAt", createdAt); put("dateKey", dateKey)
        put("sharedByUserPermission", sharedByUserPermission)
    }

    private fun fromJson(obj: JSONObject): MemoryItem = MemoryItem(
        id = obj.optString("id", UUID.randomUUID().toString()),
        scope = runCatching { MemoryScope.valueOf(obj.getString("scope")) }
            .getOrDefault(MemoryScope.SHARED),
        text = obj.optString("text", ""),
        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
        dateKey = obj.optString(
            "dateKey", LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        ),
        sharedByUserPermission = obj.optBoolean("sharedByUserPermission", false)
    )

    companion object {
        private const val KEY_ITEMS = "memory_items_encrypted"
        private const val KEY_ALIAS = "masoud_memory_key"
    }
}
