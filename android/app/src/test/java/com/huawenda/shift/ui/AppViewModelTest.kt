package com.huawenda.shift.ui

import com.huawenda.shift.data.RosterRepository
import com.huawenda.shift.data.local.RosterStore
import com.huawenda.shift.data.local.ThemeStore
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {
    private class MemoryStore(var text: String? = null) : RosterStore {
        var writes = 0
        var corrupt: String? = null
        override suspend fun read(): String? = text
        override suspend fun write(text: String) {
            this.text = text
            writes++
        }
        override suspend fun keepCorrupt(text: String) { corrupt = text }
        override suspend fun readCorrupt(): String? = corrupt
    }

    private class FailingStore : RosterStore {
        override suspend fun read(): String? = null
        override suspend fun write(text: String) = throw IOException("disk full")
    }

    private class FakeThemeStore(var value: String? = null) : ThemeStore {
        var writes = 0
        override suspend fun read(): String? = value
        override suspend fun write(mode: String) {
            value = mode
            writes++
        }
        override suspend fun migrateLegacyIfNeeded(): String? = value
    }

    private val dispatcher = UnconfinedTestDispatcher()

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        store: RosterStore = MemoryStore(),
        theme: ThemeStore = FakeThemeStore(),
    ) = AppViewModel(RosterRepository(store), theme)

    @Test fun `启动加载主题与花名册`() {
        val theme = FakeThemeStore("dark")
        val m = viewModel(theme = theme)
        assertTrue(m.loaded.value)
        assertEquals(ThemeMode.DARK, m.themeMode.value)
        assertFalse(m.startupCorrupt.value)

        m.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, m.themeMode.value)
        assertEquals("light", theme.value)
    }

    @Test fun `提交事务落盘并更新状态`() {
        val store = MemoryStore()
        val m = viewModel(store)
        m.commit { RosterCommands.addTodo(it, "2026-06-07", "交班表") }
        assertEquals(1, m.roster.value.todos.size)
        assertEquals(1, store.writes)
    }

    @Test fun `写盘失败不更新状态并发出提示`() {
        val m = viewModel(FailingStore())
        val messages = mutableListOf<String>()
        val job = CoroutineScope(dispatcher).launch { m.messages.collect { messages += it } }

        m.commit { RosterCommands.addTodo(it, "2026-06-07", "交班表") }

        assertEquals(1, messages.size)
        assertTrue(messages.single().contains("保存失败"))
        assertTrue(m.roster.value.todos.isEmpty())
        job.cancel()
    }

    @Test fun `向导创建本人与同事后重名被拒`() {
        val store = MemoryStore()
        val m = viewModel(store)
        var errors: List<String>? = null
        m.completeWizard("我", "4A", "班长", emptyList()) { errors = it }
        assertEquals(emptyList<String>(), errors)
        assertEquals("我", m.roster.value.members.single().name)
        assertEquals("班长", m.roster.value.members.single().position)

        val dup = m.addMember("我", "4A", null, null)
        assertTrue(dup.isNotEmpty())
        assertEquals(1, m.roster.value.members.size)

        val ok = m.addMember("同事", "4C", null, null)
        assertEquals(emptyList<String>(), ok)
        assertEquals(listOf("我", "同事"), m.roster.value.members.map { it.name })
    }

    @Test fun `本地数据损坏时标记并保留原文`() {
        val store = MemoryStore("{not json")
        val m = viewModel(store)
        assertTrue(m.startupCorrupt.value)
        assertEquals("{not json", store.corrupt)
        m.dismissStartupCorrupt()
        assertFalse(m.startupCorrupt.value)
    }
}
