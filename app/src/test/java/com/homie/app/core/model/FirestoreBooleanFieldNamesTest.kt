package com.homie.app.core.model

import com.google.firebase.firestore.util.CustomClassMapper
import com.homie.app.feature.admin.data.AdminCategory
import com.homie.app.feature.coliving.data.HouseholdNote
import com.homie.app.feature.coliving.data.ShoppingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kotlin `val isX: Boolean` is serialized by the Firestore mapper as `x` unless annotated, while firestore.rules and
 * explicit updates use `isX`. These tests pin the stored field name by running the real Firestore mapper.
 */
class FirestoreBooleanFieldNamesTest {

    @Suppress("UNCHECKED_CAST")
    private fun toMap(model: Any): Map<String, Any?> =
        CustomClassMapper.convertToPlainJavaTypes(model) as Map<String, Any?>

    private fun <T> fromMap(map: Map<String, Any?>, cls: Class<T>): T =
        CustomClassMapper.convertToCustomClass(map, cls, null)

    @Test fun sharedExpense_isSettled() {
        val map = toMap(SharedExpense(isSettled = true))
        assertTrue(map["isSettled"] == true)
        assertFalse(map.containsKey("settled"))
        assertTrue(fromMap(map, SharedExpense::class.java).isSettled)
    }

    @Test fun chore_isCompleted() {
        val map = toMap(Chore(isCompleted = true))
        assertTrue(map["isCompleted"] == true)
        assertFalse(map.containsKey("completed"))
        assertTrue(fromMap(map, Chore::class.java).isCompleted)
    }

    @Test fun appNotification_isRead() {
        val map = toMap(AppNotification(isRead = true))
        assertTrue(map["isRead"] == true)
        assertFalse(map.containsKey("read"))
        assertTrue(fromMap(map, AppNotification::class.java).isRead)
    }

    @Test fun householdNote_isPinned() {
        val map = toMap(HouseholdNote(isPinned = true))
        assertTrue(map["isPinned"] == true)
        assertFalse(map.containsKey("pinned"))
        assertTrue(fromMap(map, HouseholdNote::class.java).isPinned)
    }

    @Test fun shoppingItem_isChecked_readsExplicitUpdate() {
        val map = toMap(ShoppingItem(isChecked = false))
        assertTrue(map["isChecked"] == false)
        assertFalse(map.containsKey("checked"))
        // A toggle written by update(doc, "isChecked", true) must be visible to the mapper.
        assertTrue(fromMap(map + ("isChecked" to true), ShoppingItem::class.java).isChecked)
    }

    @Test fun user_isProfileVisible() {
        val map = toMap(User(isProfileVisible = false))
        assertTrue(map["isProfileVisible"] == false)
        assertFalse(map.containsKey("profileVisible"))
        assertFalse(fromMap(map, User::class.java).isProfileVisible)
    }

    @Test fun conversation_isGroup_and_message_isRecalled() {
        val c = toMap(Conversation(isGroup = true))
        assertTrue(c["isGroup"] == true)
        assertFalse(c.containsKey("group"))
        assertTrue(fromMap(c, Conversation::class.java).isGroup)
        val m = toMap(ChatMessage(isRecalled = true))
        assertTrue(m["isRecalled"] == true)
        assertFalse(m.containsKey("recalled"))
        assertEquals(true, fromMap(m, ChatMessage::class.java).isRecalled)
    }

    @Test fun adminCategory_isActive_readsExplicitUpdate() {
        val map = toMap(AdminCategory(id = "c1", name = "Wifi", isActive = true))
        assertTrue(map["isActive"] == true)
        assertFalse(map.containsKey("active"))
        assertFalse(fromMap(map + ("isActive" to false), AdminCategory::class.java).isActive)
    }
}
