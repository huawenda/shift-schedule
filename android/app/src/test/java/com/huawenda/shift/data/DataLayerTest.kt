package com.huawenda.shift.data

import com.huawenda.shift.data.importing.CsvParser
import com.huawenda.shift.data.importing.MemberSheetException
import com.huawenda.shift.data.importing.MemberSheetReader
import com.huawenda.shift.data.importing.XlsxReader
import com.huawenda.shift.data.local.LocalRosterCodec
import com.huawenda.shift.data.local.RosterStore
import com.huawenda.shift.domain.backup.BackupCodec
import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.roster.RosterCommands
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class LocalRosterCodecTest {
    @Test fun `本地编码与读回保持数据一致`() {
        val parsed = BackupCodec.parseBackup(
            javaClass.classLoader!!.getResource("fixtures/班组13人.json")!!.readText()
        ).roster
        val roster = parsed.copy(updatedAt = 1765000000000L)
        val text = LocalRosterCodec.encode(roster)
        val back = LocalRosterCodec.decode(text)
        assertEquals(roster.members, back.members)
        assertEquals(roster.overrides, back.overrides)
        assertEquals(roster.todos, back.todos)
        assertEquals(roster.profile, back.profile)
        assertEquals(roster.updatedAt, back.updatedAt)
        assertFalse(text.contains("\"groupId\":null"))
    }

    @Test fun `坏数据不崩溃`() {
        assertEquals(Roster(), LocalRosterCodec.decode(null))
        assertEquals(Roster(), LocalRosterCodec.decode(""))
        assertEquals(Roster(), LocalRosterCodec.decode("{not json"))
        assertEquals(Roster(), LocalRosterCodec.decode("[]"))
        // 损坏会被标记出来（空文本视为首次使用，不算损坏）
        assertFalse(LocalRosterCodec.decodeResult(null).corrupted)
        assertFalse(LocalRosterCodec.decodeResult("  ").corrupted)
        assertTrue(LocalRosterCodec.decodeResult("{not json").corrupted)
        assertTrue(LocalRosterCodec.decodeResult("[]").corrupted)
        assertFalse(LocalRosterCodec.decodeResult("{}").corrupted)
    }
}

private class FakeStore(var text: String? = null) : RosterStore {
    var writes = 0
    var corrupt: String? = null
    override suspend fun read(): String? = text
    override suspend fun write(text: String) { this.text = text; writes++ }
    override suspend fun keepCorrupt(text: String) { corrupt = text }
    override suspend fun readCorrupt(): String? = corrupt
}

private class FailingStore(var text: String? = null) : RosterStore {
    override suspend fun read(): String? = text
    override suspend fun write(text: String) = throw java.io.IOException("disk full")
}

class RosterRepositoryTest {
    @Test fun `加载归一化-更新落盘-重启读回`() = runTest {
        val store = FakeStore(
            """{"members":[{"id":"m-1","name":"甲","patternId":"4A"},{"id":"m-2","name":"乙","patternId":"无此班序"}],"updatedAt":5}"""
        )
        val repo = RosterRepository(store)
        val loaded = repo.load().roster
        assertEquals(listOf("甲"), loaded.members.map { it.name })
        assertEquals(5L, loaded.updatedAt)

        val updated = repo.update { RosterCommands.addTodo(it, "2026-06-07", "交班表") }
        assertEquals(1, updated.todos.size)
        assertEquals(1, store.writes)
        assertNotNull(store.text)

        // 模拟重启：新仓库从同一存储读回
        val repo2 = RosterRepository(store)
        val reloaded = repo2.load().roster
        assertEquals(reloaded.todos, repo.roster.value.todos)
        assertEquals("交班表", reloaded.todos[0].text)
    }

    @Test fun `返回原对象的事务不写盘`() = runTest {
        val store = FakeStore(LocalRosterCodec.encode(Roster()))
        val repo = RosterRepository(store)
        repo.load()
        val before = repo.current()
        val same = repo.update { it }
        assertSame(before, same)
        assertEquals(0, store.writes)
    }

    @Test fun `replaceAll整体替换`() = runTest {
        val store = FakeStore()
        val repo = RosterRepository(store)
        repo.load()
        val roster = BackupCodec.parseBackup(
            javaClass.classLoader!!.getResource("fixtures/展示样例6人.json")!!.readText()
        ).roster
        repo.replaceAll(roster)
        assertEquals(6, repo.current().members.size)
        assertEquals(6, RosterRepository(store).load().roster.members.size)
    }

    @Test fun `写盘失败保留旧内存态并抛出写盘异常`() = runTest {
        val store = FailingStore(LocalRosterCodec.encode(Roster()))
        val repo = RosterRepository(store)
        repo.load()
        val before = repo.current()
        try {
            repo.update { RosterCommands.addTodo(it, "2026-06-07", "交班表") }
            fail("应抛出 RosterWriteException")
        } catch (e: RosterWriteException) {
            assertTrue(e.cause is java.io.IOException)
        }
        assertSame(before, repo.current())
        try {
            repo.replaceAll(Roster(members = listOf(Member("m-1", "甲", "4A"))))
            fail("应抛出 RosterWriteException")
        } catch (e: RosterWriteException) {
        }
        assertSame(before, repo.current())
    }

    @Test fun `损坏数据保留原文并标记`() = runTest {
        val store = FakeStore("{not json")
        val loaded = RosterRepository(store).load()
        assertTrue(loaded.corrupted)
        assertTrue(loaded.roster.members.isEmpty())
        assertEquals("{not json", store.corrupt)
        assertEquals(0, store.writes)

        val normal = FakeStore(LocalRosterCodec.encode(Roster()))
        assertFalse(RosterRepository(normal).load().corrupted)
        val firstRun = FakeStore(null)
        assertFalse(RosterRepository(firstRun).load().corrupted)
    }
}

class SheetImportTest {
    private fun fixture(name: String): ByteArray =
        javaClass.classLoader!!.getResource("fixtures/excel-import/$name")!!.readBytes()

    @Test fun `CSV支持引号换行BOM`() {
        val rows = CsvParser.parse("\uFEFF姓名,岗位\r\n\"张,三\",\"班长\"\r\n李四,\"他说\"\"好\"\"\"\n")
        assertEquals(3, rows.size)
        assertEquals(listOf("姓名", "岗位"), rows[0])
        assertEquals(listOf("张,三", "班长"), rows[1])
        assertEquals(listOf("李四", "他说\"好\""), rows[2])
    }

    @Test fun `xlsx首表读取与线上样例一致`() {
        val table = XlsxReader.readFirstSheet(fixture("成员导入-10人-生产部.xlsx"))
        assertEquals(11, table.size)
        assertEquals(listOf("姓名", "分组", "班序", "岗位"), table[0])
        assertEquals(listOf("赵国强", "生产部", "4F", "班长"), table[1])
        val result = MemberSheetReader.read("成员导入-10人-生产部.xlsx", fixture("成员导入-10人-生产部.xlsx"))
        assertEquals(10, result.people.size)
        assertEquals(0, result.blankRows)
        assertEquals("赵国强", result.people[0].name)
        assertEquals("生产部", result.people[0].group)
    }

    @Test fun `三个部门样例都能解析出10人`() {
        for (name in listOf("生产部", "研发部", "质量部")) {
            val result = MemberSheetReader.read("成员导入-10人-$name.xlsx", fixture("成员导入-10人-$name.xlsx"))
            assertEquals(10, result.people.size)
            assertTrue(result.people.all { it.group == name })
        }
    }

    @Test fun `csv走完整导入规则`() {
        val csv = "姓名,分组,班序,岗位\n王小明,生产部,4F,操作工\n李小红,,甲班,\n".toByteArray()
        val result = MemberSheetReader.read("成员.csv", csv)
        assertEquals(listOf("王小明", "李小红"), result.people.map { it.name })
        assertEquals("甲班", result.people[1].pattern)
    }

    @Test fun `旧版xls明确提示另存`() {
        try {
            MemberSheetReader.read("旧表.xls", ByteArray(4))
            fail("应抛错")
        } catch (e: MemberSheetException) {
            assertTrue(e.message!!.contains("另存为"))
        }
    }
}
