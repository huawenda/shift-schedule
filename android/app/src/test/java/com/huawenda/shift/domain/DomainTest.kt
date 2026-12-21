package com.huawenda.shift.domain

import com.huawenda.shift.domain.backup.BackupCodec
import com.huawenda.shift.domain.backup.BackupParseException
import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.importer.MemberImportPreview
import com.huawenda.shift.domain.importer.MemberImportRules
import com.huawenda.shift.domain.importer.MemberPatternEntry
import com.huawenda.shift.domain.importer.SheetPerson
import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.model.SalaryRules.SelfIdentity
import com.huawenda.shift.domain.period.MonthKey
import com.huawenda.shift.domain.period.Periods
import com.huawenda.shift.domain.pattern.CustomPattern
import com.huawenda.shift.domain.pattern.CustomPatternDraft
import com.huawenda.shift.domain.pattern.PATTERN_CYCLE_LENGTH
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.domain.roster.*
import com.huawenda.shift.domain.rules.LeaveDuration
import com.huawenda.shift.domain.rules.LeaveRules
import com.huawenda.shift.domain.rules.OvertimeRules
import com.huawenda.shift.domain.stats.OvertimeKind
import com.huawenda.shift.domain.stats.StatsCalculator
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PeriodTest {
    @Test fun `结算月是上月20到本月19`() {
        val p = Periods.getPeriod(MonthKey(2026, 10))
        assertEquals("2026-09-20", p.startDate)
        assertEquals("2026-10-19", p.endDate)
        assertEquals(30, p.dates.size)
        assertEquals("2026-10", p.key)
    }

    @Test fun `跨年与闰月天数`() {
        val jan = Periods.getPeriod(MonthKey(2026, 1))
        assertEquals("2025-12-20", jan.startDate)
        assertEquals("2026-01-19", jan.endDate)
        assertEquals(31, jan.dates.size)
        val mar = Periods.getPeriod(MonthKey(2026, 3))
        assertEquals(28, mar.dates.size)
    }

    @Test fun `20日及以后算下个月`() {
        assertEquals(MonthKey(2026, 10), Periods.currentMonthKey(LocalDate.of(2026, 10, 19)))
        assertEquals(MonthKey(2026, 11), Periods.currentMonthKey(LocalDate.of(2026, 10, 20)))
        assertEquals(MonthKey(2027, 1), Periods.currentMonthKey(LocalDate.of(2026, 12, 20)))
    }

    @Test fun `翻月跨年`() {
        assertEquals(MonthKey(2025, 12), Periods.shiftMonth(MonthKey(2026, 1), -1))
        assertEquals(MonthKey(2027, 1), Periods.shiftMonth(MonthKey(2026, 12), 1))
        assertTrue(Periods.compareMonth(MonthKey(2026, 11), MonthKey(2026, 10)) > 0)
        assertEquals("2026-09", Periods.monthKeyToString(MonthKey(2026, 9)))
        assertEquals(MonthKey(2026, 9), Periods.parseMonthKey("2026-9"))
        assertNull(Periods.parseMonthKey("2026-13"))
    }

    @Test fun `日历网格补满整七列且前导用真实日期`() {
        val p = Periods.getPeriod(MonthKey(2026, 11)) // 2026-10-20（周二）~ 2026-11-19
        val grid = Periods.buildCalendarGrid(p)
        assertEquals(0, grid.size % 7)
        val leading = grid.takeWhile { !it.inPeriod }
        assertEquals(DateUtils.weekdayIndex(p.startDate), leading.size)
        assertEquals(2, leading.size)
        assertTrue(grid.any { it.key == "lead-1" && it.date == "2026-10-19" })
        assertTrue(grid.any { it.key == "tail-1" })
        assertEquals(p.dates.size, grid.count { it.inPeriod })
    }
}

class PatternsTest {
    @Test fun `内置20条每条24格`() {
        assertEquals(20, Patterns.BUILTIN_PATTERNS.size)
        assertEquals(20, Patterns.BUILTIN_PATTERN_IDS.distinct().size)
        assertTrue(Patterns.BUILTIN_PATTERNS.all { it.shifts.size == PATTERN_CYCLE_LENGTH })
        assertEquals(ShiftType.DAY, Patterns.getPatternShift("4A", "2026-06-14"))
        assertEquals(ShiftType.REST, Patterns.getPatternShift("4A", "2026-06-07"))
        // 锚点前一天回到第 24 格
        assertEquals(ShiftType.REST, Patterns.getPatternShift("4A", "2026-06-06"))
        assertNull(Patterns.getPatternShift("NOPE", "2026-06-07"))
    }

    @Test fun `自定义班序可用且显示名取用户名字`() {
        val custom = CustomPattern("cp-1", "甲班", List(24) { if (it == 0) ShiftType.DAY else ShiftType.REST })
        val lookup = Patterns.resolvePatterns(listOf(custom))
        assertEquals(ShiftType.DAY, lookup.getShift("cp-1", "2026-06-07"))
        assertEquals("甲班", lookup.labelOf("cp-1"))
        assertEquals("4F", lookup.labelOf("4F"))
        assertEquals(21, lookup.all.size)
    }

    @Test fun `草稿校验`() {
        val existing = listOf(CustomPattern("cp-1", "甲班", List(24) { ShiftType.REST }))
        assertTrue(Patterns.validateCustomPattern(CustomPatternDraft(null, "甲班", List(24) { ShiftType.REST }), existing).isNotEmpty())
        assertTrue(Patterns.validateCustomPattern(CustomPatternDraft(null, "4A", List(24) { ShiftType.REST }), existing).isNotEmpty())
        assertTrue(Patterns.validateCustomPattern(CustomPatternDraft(null, "乙班", List(23) { ShiftType.REST }), existing).isNotEmpty())
        // 编辑自己时重名不算冲突
        assertTrue(Patterns.validateCustomPattern(CustomPatternDraft("cp-1", "甲班", List(24) { ShiftType.REST }), existing).isEmpty())
        val ten = (1..10).map { CustomPattern("cp-$it", "班$it", List(24) { ShiftType.REST }) }
        assertTrue(Patterns.validateCustomPattern(CustomPatternDraft(null, "新班", List(24) { ShiftType.REST }), ten).isNotEmpty())
    }

    @Test fun `归一化丢弃非法自定义班序`() {
        val raw = listOf(
            mapOf("id" to "cp-1", "name" to "甲班", "shifts" to List(24) { "白班" }),
            mapOf("id" to "4A", "name" to "冒名", "shifts" to List(24) { "休息" }),
            mapOf("id" to "cp-2", "name" to "坏班", "shifts" to List(23) { "休息" }),
            mapOf("id" to "cp-3", "name" to "甲班", "shifts" to List(24) { "休息" }),
        )
        val result = Patterns.normalizeCustomPatterns(raw)
        assertEquals(listOf("cp-1"), result.map { it.id })
        assertEquals(24, Patterns.createBlankCustomPattern().shifts.size)
    }
}

class RulesTest {
    @Test fun `加班归一化与预设`() {
        assertEquals(2.5, OvertimeRules.normalizeOvertimeHours(2.7), 1e-9)
        assertEquals(0.0, OvertimeRules.normalizeOvertimeHours(0.4), 1e-9)
        assertEquals(24.0, OvertimeRules.normalizeOvertimeHours(99), 1e-9)
        assertEquals(0.0, OvertimeRules.normalizeOvertimeHours(-3), 1e-9)
        assertEquals(0.0, OvertimeRules.normalizeOvertimeHours("abc"), 1e-9)
        assertEquals(listOf(2.0, 3.0, 3.5), OvertimeRules.getOvertimePresets(ShiftType.DAY, false))
        assertEquals(listOf(10.0, 11.0, 11.5), OvertimeRules.getOvertimePresets(ShiftType.DAY, true))
        assertEquals(listOf(10.0, 11.0, 11.5), OvertimeRules.getOvertimePresets(ShiftType.DAY_SPECIAL, false))
        assertTrue(OvertimeRules.getOvertimePresets(ShiftType.REST, false).isEmpty())
        assertEquals("3.5h", OvertimeRules.formatOvertimeHours(3.5))
        assertEquals("2h", OvertimeRules.formatOvertimeHours(2.0))
    }

    @Test fun `休息不可记加班但可标法定`() {
        val s = OvertimeRules.sanitizeOvertime(ShiftType.REST, hours = 3.0, isLegal = true)
        assertNull(s.overtimeHours)
        assertEquals(true, s.isLegal)
        val l = OvertimeRules.sanitizeOvertime(ShiftType.DAY, 2.7, false)
        assertEquals(2.5, l.overtimeHours!!, 1e-9)
        assertNull(l.isLegal)
        assertNull(OvertimeRules.sanitizeOvertime(ShiftType.LEAVE, 2.0, true).isLegal)
    }

    @Test fun `事假时长只有事假才有`() {
        assertEquals(LeaveDuration.HALF, LeaveRules.sanitizeLeave("事假", "4h"))
        assertEquals(LeaveDuration.FULL, LeaveRules.sanitizeLeave("事假", "bad"))
        assertNull(LeaveRules.sanitizeLeave("白班", "4h"))
        assertEquals(4, LeaveRules.leaveHoursOf(LeaveDuration.HALF))
        assertEquals(8, LeaveRules.leaveHoursOf(null))
    }

    @Test fun `金额清洗与格式化`() {
        assertEquals("8000", SalaryRules.sanitizeMoneyInput("8000"))
        assertEquals("0.", SalaryRules.sanitizeMoneyInput("."))
        assertEquals("123.45", SalaryRules.sanitizeMoneyInput("abc123.456"))
        assertEquals("8,000.00", SalaryRules.formatMoney(8000.0))
        assertEquals("-1,234.50", SalaryRules.formatMoney(-1234.5))
        assertEquals(0.0, SalaryRules.parseMoney("abc"), 0.0)
    }
}

class RosterCommandsTest {
    private fun baseRoster(): Roster {
        val self = Member("m-1", "本人", "4A")
        val other = Member("m-2", "同事", "4A")
        return Roster(
            members = listOf(self, other),
            profile = Profile("m-1", SalaryInput(baseSalary = "8000")),
        )
    }

    @Test fun `班次与模板相同但记了加班不能删记录`() {
        val r = baseRoster()
        // 2026-06-07 是 4A 的休息日；取 2026-06-08 白班? 4A 第 2 格是夜班，换用：先找一天模板是白班
        val day = "2026-06-14" // offset 7 -> 白班
        assertEquals(ShiftType.DAY, RosterQueries.getTemplateShift(r, r.members[0], day))
        val next = RosterCommands.applyDayRecord(r, "m-1", day, DayRecordInput(ShiftType.DAY, overtimeHours = 2.0))
        assertEquals(1, next.overrides.size)
        assertEquals(2.0, next.overrides[0].overtimeHours!!, 1e-9)
    }

    @Test fun `模板本身是白班且加了班同样保留记录`() {
        val r = baseRoster()
        val day = "2026-06-14"
        val next = RosterCommands.applyDayRecord(r, "m-1", day, DayRecordInput(ShiftType.DAY, overtimeHours = 2.0))
        assertEquals(1, next.overrides.size)
    }

    @Test fun `恢复默认连加班一起清空`() {
        val r = baseRoster()
        val day = "2026-06-14"
        val edited = RosterCommands.applyDayRecord(r, "m-1", day, DayRecordInput(ShiftType.NIGHT, 3.0, true))
        val restored = RosterCommands.restoreDay(edited, "m-1", day)
        assertTrue(restored.overrides.isEmpty())
    }

    @Test fun `矩阵改班到休息或事假清掉加班`() {
        val r = baseRoster()
        val day = "2026-06-14"
        val edited = RosterCommands.applyDayRecord(r, "m-1", day, DayRecordInput(ShiftType.NIGHT, 3.0, true))
        val rest = RosterCommands.applyShiftEdit(edited, "m-1", day, ShiftType.REST)
        assertEquals(1, rest.overrides.size)
        assertNull(rest.overrides[0].overtimeHours)
        // 休息仍允许标法定，所以法定保留
        assertEquals(true, rest.overrides[0].isLegal)
        val leaveEdit = RosterCommands.applyShiftEdit(edited, "m-1", day, ShiftType.LEAVE)
        assertNull(leaveEdit.overrides[0].overtimeHours)
        assertNull(leaveEdit.overrides[0].isLegal)
    }

    @Test fun `4小时事假即便与模板相同也保留`() {
        val r = baseRoster()
        val day = "2026-06-07" // 4A 休息日
        val leave = RosterCommands.applyDayRecord(r, "m-2", day, DayRecordInput(ShiftType.LEAVE, leaveDuration = LeaveDuration.HALF))
        assertEquals(1, leave.overrides.size)
        assertEquals(LeaveDuration.HALF, leave.overrides[0].leaveDuration)
    }

    @Test fun `换本人清空本人记录与薪资不动同事`() {
        var r = baseRoster()
        r = RosterCommands.applyDayRecord(r, "m-1", "2026-06-14", DayRecordInput(ShiftType.DAY, 2.0, true))
        r = RosterCommands.applyDayRecord(r, "m-2", "2026-06-14", DayRecordInput(ShiftType.NIGHT, 3.0))
        val result = SelfCommands.applySelf(r, SelfIdentity("新名字", "4C", "岗位"))
        assertFalse(result.created)
        assertEquals(1, result.clearedOverrides)
        assertEquals(listOf("m-2"), result.roster.overrides.map { it.memberId })
        assertEquals("新名字", result.roster.members.first { it.id == "m-1" }.name)
        assertEquals(EMPTY_SALARY, result.roster.profile!!.salary)
        assertTrue(SelfCommands.validateSelf(r, SelfIdentity("", "4A")).isNotEmpty())
        assertTrue(SelfCommands.validateSelf(r, SelfIdentity("同事", "4A")).isNotEmpty())
    }

    @Test fun `删除自建班序连带删除成员而内置或本人所在班序拒绝`() {
        val custom = CustomPattern("cp-1", "甲班", List(24) { ShiftType.DAY })
        var r = baseRoster().copy(patterns = listOf(custom)).copy(
            members = listOf(Member("m-1", "本人", "4A"), Member("m-2", "同事", "cp-1"))
        )
        assertEquals("builtin", RosterCommands.removePattern(r, "4A").blocked)
        val removed = RosterCommands.removePattern(r, "cp-1")
        assertNull(removed.blocked)
        assertEquals(listOf("同事"), removed.removedMembers)
        assertEquals(1, removed.roster.members.size)

        r = r.copy(members = listOf(Member("m-1", "本人", "cp-1")))
        assertEquals("self", RosterCommands.removePattern(r, "cp-1").blocked)
    }

    @Test fun `删分组连同成员一起删除但保留本人`() {
        val group = MemberGroup("g-1", "生产部")
        val r = Roster(
            members = listOf(
                Member("m-0", "本人", "4A", groupId = "g-1"),
                Member("m-1", "甲", "4A", groupId = "g-1"),
                Member("m-2", "乙", "4A"),
            ),
            groups = listOf(group),
            overrides = listOf(
                DayOverride("m-0", "2026-06-20", ShiftType.DAY, overtimeHours = 2.0),
                DayOverride("m-1", "2026-06-20", ShiftType.DAY, overtimeHours = 2.0),
                DayOverride("m-1", "2026-06-21", ShiftType.NIGHT),
                DayOverride("m-2", "2026-06-20", ShiftType.NIGHT),
            ),
            profile = Profile("m-0", SalaryInput()),
        )
        val result = RosterCommands.removeGroup(r, "g-1")
        assertEquals(listOf("甲"), result.removedMembers)
        assertEquals(2, result.removedOverrides)
        assertEquals("本人", result.keptSelf)
        assertEquals(listOf("本人", "乙"), result.roster.members.map { it.name })
        // 本人保留并转为未分组
        assertNull(result.roster.members.first { it.id == "m-0" }.groupId)
        // 被删成员的记录清除，本人与组外成员的记录保留
        assertEquals(setOf("m-0", "m-2"), result.roster.overrides.map { it.memberId }.toSet())
        assertTrue(result.roster.groups.isEmpty())

        // 本人不在该分组时全部组内成员删除
        val noSelf = Roster(members = listOf(Member("m-1", "甲", "4A", groupId = "g-1")), groups = listOf(group))
        val r2 = RosterCommands.removeGroup(noSelf, "g-1")
        assertEquals(listOf("甲"), r2.removedMembers)
        assertTrue(r2.roster.members.isEmpty())
        assertNull(r2.keptSelf)
    }

    @Test fun `待办增删勾选与空文本忽略`() {
        val r = baseRoster()
        assertEquals(r, RosterCommands.addTodo(r, "2026-06-07", "   "))
        val added = RosterCommands.addTodo(r, "2026-06-07", "交班表")
        assertEquals(1, added.todos.size)
        val toggled = RosterCommands.toggleTodo(added, added.todos[0].id)
        assertTrue(toggled.todos[0].done)
        assertTrue(RosterCommands.removeTodo(toggled, toggled.todos[0].id).todos.isEmpty())
    }

    @Test fun `新增成员校验与分组落位`() {
        val group = MemberGroup("g-1", "甲组")
        val r = baseRoster().copy(groups = listOf(group))
        // 空名 / 超长 / 与本人或同事重名（忽略大小写）/ 无效班序 一律拒绝且不改动花名册
        assertTrue(RosterCommands.addMember(r, "  ", "4A").errors.isNotEmpty())
        assertTrue(RosterCommands.addMember(r, "一二三四五六七八九十十一十二", "4A").errors.isNotEmpty())
        assertTrue(RosterCommands.addMember(r, "本人", "4A").errors.isNotEmpty())
        val dup = RosterCommands.addMember(r, "同事", "4A")
        assertTrue(dup.errors.isNotEmpty())
        assertSame(r, dup.roster)
        assertTrue(RosterCommands.addMember(r, "新人", "不存在").errors.isNotEmpty())

        val ok = RosterCommands.addMember(r, " 新人 ", "4A", position = " 班长 ", groupId = "g-1")
        assertTrue(ok.ok)
        // 新人归入 g-1（排在未分组之前），未分组同事的顺序保持不变
        assertEquals(listOf("新人", "本人", "同事"), ok.roster.members.map { it.name })
        val added = ok.roster.members.first { it.id != "m-1" && it.id != "m-2" }
        assertEquals("g-1", added.groupId)
        assertEquals("班长", added.position)

        val en = Roster(members = listOf(Member("m-1", "Alice", "4A")))
        assertTrue(RosterCommands.addMember(en, "alice", "4A").errors.isNotEmpty())
        assertTrue(RosterNormalizer.validateMembers(
            listOf(MemberDraft(null, "alice", "4A")),
            emptyList(),
            ValidateOptions(selfId = "m-1", selfName = "Alice"),
        ).isNotEmpty())
    }

    @Test fun `编辑成员改分组后重排与按序重排`() {
        val r = Roster(
            members = listOf(
                Member("m-2", "甲一", "4A", groupId = "g-1"),
                Member("m-1", "本人", "4A", groupId = "g-2"),
                Member("m-3", "乙二", "4A", groupId = "g-2"),
            ),
            groups = listOf(MemberGroup("g-1", "甲组"), MemberGroup("g-2", "乙组")),
            profile = Profile("m-1", SalaryInput()),
        )
        // 把「乙二」从乙组挪到甲组：甲组成员连续，原乙组剩下的本人保持在后
        val moved = RosterCommands.updateMember(r, "m-3") { it.copy(groupId = "g-1") }
        assertEquals(listOf("甲一", "乙二", "本人"), moved.members.map { it.name })

        // 字段没有变化时返回原对象（仓库不会写盘）
        assertSame(r, RosterCommands.updateMember(r, "m-1") { it.copy(position = null) })

        // 按给定 id 顺序重排；未知 / 重复 id 或顺序无变化时原样返回
        val reordered = RosterCommands.reorderMembers(r, listOf("m-3", "m-2", "m-1"))
        assertEquals(listOf("乙二", "甲一", "本人"), reordered.members.map { it.name })
        assertSame(r, RosterCommands.reorderMembers(r, listOf("m-2", "m-1")))
        assertSame(r, RosterCommands.reorderMembers(r, listOf("m-1", "m-1")))
        assertSame(r, RosterCommands.reorderMembers(r, listOf("不存在")))
    }

    @Test fun `首开向导一次提交且失败整体不生效`() {
        val r = Roster()
        val ok = SelfCommands.completeWizard(
            roster = r,
            selfName = "Alice",
            selfPatternId = "4A",
            selfPosition = "班长",
            colleagues = listOf(ColleagueDraft("同事甲", "4A"), ColleagueDraft("同事乙", "4C")),
        )
        assertTrue(ok.ok)
        assertEquals(listOf("Alice", "同事甲", "同事乙"), ok.roster.members.map { it.name })
        assertEquals(ok.roster.members.first().id, ok.roster.profile?.memberId)

        // 同事与本人重名（忽略大小写）或班序无效 -> 两个错误都报出，且不产生部分写入
        val bad = SelfCommands.completeWizard(
            roster = r,
            selfName = "Alice",
            selfPatternId = "4A",
            selfPosition = null,
            colleagues = listOf(ColleagueDraft("alice", "4A"), ColleagueDraft("同事", "4Z")),
        )
        assertFalse(bad.ok)
        assertEquals(2, bad.errors.size)
        assertSame(r, bad.roster)
        assertFalse(SelfCommands.completeWizard(r, "", "4A", null).ok)
    }

    @Test fun `导入合并到花名册`() {
        val r = baseRoster()
        val preview = MemberImportPreview(
            members = listOf(Member("m-9", "新人", "4A", groupId = "g-9")),
            newGroups = listOf(MemberGroup("g-9", "新组")),
            duplicates = 0, unknownPatterns = 0, overGroups = 0, overLimit = 0, blankRows = 0,
        )
        val merged = MemberImportRules.applyImport(r, preview)
        // 新分组成员按分组顺序排在前，原有未分组同事顺序不变
        assertEquals(listOf("新人", "本人", "同事"), merged.members.map { it.name })
        assertEquals(listOf("g-9"), merged.groups.map { it.id })
        val empty = MemberImportPreview(emptyList(), emptyList(), 0, 0, 0, 0, 0)
        assertSame(r, MemberImportRules.applyImport(r, empty))
    }
}

class StatsTest {
    private val aMember = Member("m-1", "本人", "4A")

    private fun rosterWith(overrides: List<DayOverride>, salary: SalaryInput? = SalaryInput("8000", "1000", "500", "1000")) =
        Roster(
            members = listOf(aMember),
            overrides = overrides,
            profile = Profile("m-1", salary ?: EMPTY_SALARY),
        )

    @Test fun `六格天数互斥且法定优先`() {
        val period = Periods.getPeriod(MonthKey(2026, 7)) // 2026-06-20 ~ 07-19
        val base = period.dates.map { DayOverride("m-1", it, ShiftType.REST) }.toMutableList()
        base[0] = DayOverride("m-1", period.dates[0], ShiftType.DAY, overtimeHours = 2.0, isLegal = true)
        base[1] = DayOverride("m-1", period.dates[1], ShiftType.NIGHT, overtimeHours = 3.0)
        base[2] = DayOverride("m-1", period.dates[2], ShiftType.LEAVE, leaveDuration = LeaveDuration.HALF)
        val roster = rosterWith(base)
        val stats = StatsCalculator.computeMonthStats(roster, aMember, period)
        val total = stats.days.day + stats.days.night + stats.days.rest + stats.days.daySpecial + stats.days.nightSpecial + stats.days.leave + stats.days.legal
        assertEquals(period.dates.size.toDouble(), total, 1e-9)
        assertEquals(1.0, stats.days.legal, 1e-9)
        assertEquals(1.0, stats.days.night, 1e-9)
        // 半天事假 + 半天原生班次：2026-06-22 的 4A 模板是白班 -> 白班 0.5 + 事假 0.5
        assertEquals(0.5, stats.days.leave, 1e-9)
        assertEquals(0.5, stats.days.day, 1e-9)
        assertEquals(4.0, stats.leave.hours, 1e-9)
    }

    @Test fun `加班费按桶计价与夜班津贴口径`() {
        val period = Periods.getPeriod(MonthKey(2026, 7))
        // 模板 4A 在 2026-06-20 是第 13 格(索引13=白班)？直接用覆盖统一控制班次
        val overrides = (period.dates.mapIndexed { i, d ->
            when {
                i == 0 -> DayOverride("m-1", d, ShiftType.DAY, 2.0, false)
                i == 1 -> DayOverride("m-1", d, ShiftType.DAY_SPECIAL, 10.0, false)
                i == 2 -> DayOverride("m-1", d, ShiftType.NIGHT, 10.0, true)
                else -> DayOverride("m-1", d, ShiftType.REST)
            }
        })
        val stats = StatsCalculator.computeMonthStats(rosterWith(overrides), aMember, period)
        val hourly = 8000.0 / 21.75 / 8.0
        assertEquals(2.0, stats.overtime.weekday, 1e-9)
        assertEquals(10.0, stats.overtime.special, 1e-9)
        assertEquals(10.0, stats.overtime.legal, 1e-9)
        assertEquals(22.0, stats.overtime.total, 1e-9)
        assertEquals(StatsCalculator.roundMoney(hourly * 2 * 1.5), stats.salary.weekdayPay, 1e-9)
        assertEquals(StatsCalculator.roundMoney(hourly * 10 * 2.0), stats.salary.specialPay, 1e-9)
        assertEquals(StatsCalculator.roundMoney(hourly * 10 * 3.0), stats.salary.legalPay, 1e-9)
        // 夜班津贴：只算夜班/夜特（含法定夜班）
        assertEquals(1, stats.nightAllowance.days)
        assertEquals(15.0, stats.nightAllowance.amount, 1e-9)
        // 每日明细只列有加班的日子且金额相加等于总加班费
        assertEquals(3, stats.overtimeDays.size)
        assertEquals(stats.salary.overtimePay, stats.overtimeDays.sumOf { it.pay }, 1e-9)
        assertEquals(OvertimeKind.LEGAL, stats.overtimeDays[2].kind)
        // 法定日加班归到「法定」格
        assertEquals(10.0, stats.overtimeByGroup["法定"]!!, 1e-9)
        assertEquals(2.0, stats.overtimeByGroup["白班"]!!, 1e-9)
        // 应发 = 固定 + 加班费 + 夜班津贴；实发 = 应发 - 社保 - 事假扣款
        assertEquals(9500.0, stats.salary.fixedTotal, 1e-9)
        assertEquals(StatsCalculator.roundMoney(9500.0 + stats.salary.overtimePay + 15.0 - 1000.0), stats.salary.net, 1e-9)
    }

    @Test fun `没填基本工资也算得出夜班津贴`() {
        val period = Periods.getPeriod(MonthKey(2026, 7))
        val overrides = period.dates.map { DayOverride("m-1", it, ShiftType.NIGHT) }
        val stats = StatsCalculator.computeMonthStats(rosterWith(overrides, salary = null), aMember, period)
        assertFalse(stats.salary.hasBase)
        assertEquals(period.dates.size, stats.nightAllowance.days)
        assertEquals(period.dates.size * 15.0, stats.salary.nightAllowance, 1e-9)
        assertEquals(0.0, stats.salary.overtimePay, 1e-9)
    }

    @Test fun `payTier按相对区间分三档`() {
        assertEquals(1, StatsCalculator.payTier(0.0, 100.0, 10.0))
        assertEquals(2, StatsCalculator.payTier(65.0, 100.0, 40.0))
        assertEquals(3, StatsCalculator.payTier(90.0, 100.0, 40.0))
        assertEquals(2, StatsCalculator.payTier(90.0, 90.0, 90.0))
    }
}

class CurrentShiftTest {
    private val member = Member("m-1", "本人", "4A")
    private val roster = Roster(members = listOf(member))

    @Test fun `夜班跨零点仍算昨天的班`() {
        val now = LocalDateTime.of(2026, 6, 9, 1, 30) // 6/8 是 4A 第 2 格夜班
        val current = com.huawenda.shift.domain.shift.CurrentShift.currentWindow(roster, member, now)
        assertNotNull(current)
        assertEquals("2026-06-08", current!!.date)
        assertEquals(ShiftType.NIGHT, current.shift)
        assertEquals(LocalDateTime.of(2026, 6, 9, 8, 0), current.end)
    }

    @Test fun `白班窗口与下一班`() {
        val day = LocalDateTime.of(2026, 6, 14, 9, 0) // 4A 第 8 格白班
        val cur = com.huawenda.shift.domain.shift.CurrentShift.currentWindow(roster, member, day)
        assertEquals(ShiftType.DAY, cur!!.shift)
        val later = LocalDateTime.of(2026, 6, 14, 21, 0)
        val next = com.huawenda.shift.domain.shift.CurrentShift.nextWindow(roster, member, later)
        assertNotNull(next)
        assertTrue(next!!.start.isAfter(later))
    }

    @Test fun `休息与事假不产生班次窗口`() {
        val rest = LocalDateTime.of(2026, 6, 7, 10, 0)
        assertNull(com.huawenda.shift.domain.shift.CurrentShift.currentWindow(roster, member, rest))
    }
}

class BackupAndImportTest {
    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResource("fixtures/$name")!!.readText()

    @Test fun `解析13人样例并可往返导出`() {
        val result = BackupCodec.parseBackup(fixture("班组13人.json"))
        assertEquals(13, result.memberCount)
        assertEquals(26, result.overrideCount)
        assertEquals(3, result.todoCount)
        assertTrue(result.droppedMembers.isEmpty())
        assertEquals("华文达", result.roster.members.first().name)
        val text = BackupCodec.backupText(result.roster, "2026-10-29T02:46:37.879Z")
        val again = BackupCodec.parseBackup(text)
        assertEquals(result.roster.members, again.roster.members)
        assertEquals(result.roster.overrides, again.roster.overrides)
        assertEquals(result.roster.todos, again.roster.todos)
        assertEquals(result.roster.profile, again.roster.profile)
    }

    @Test fun `展示样例含法定事假待办`() {
        val result = BackupCodec.parseBackup(fixture("展示样例6人.json"))
        assertEquals(6, result.memberCount)
        assertEquals(10, result.overrideCount)
        assertTrue(result.roster.overrides.any { it.isLegal == true })
        assertTrue(result.roster.overrides.any { it.shift == ShiftType.LEAVE })
        assertEquals(3, result.roster.todos.size)
    }

    @Test fun `旧格式与非v5一律拒绝`() {
        fun expectError(text: String, part: String) {
            try {
                BackupCodec.parseBackup(text)
                fail("应抛错：$text")
            } catch (e: BackupParseException) {
                assertTrue(e.message!!.contains(part))
            }
        }
        expectError("not json", "不是合法的 JSON")
        expectError("[1,2]", "旧版本")
        expectError("{\"app\":\"other\",\"version\":5}", "不是「昼夜」")
        expectError("{\"dayRecords\":[]}", "旧版本")
        expectError("{\"version\":4,\"roster\":{}}", "v4")
        expectError("{\"version\":5}", "没有可恢复的数据")
        expectError("{\"version\":5,\"roster\":{\"members\":[]}}", "没有成员")
    }

    @Test fun `归一化保留引用自建班序的成员并丢悬空分组`() {
        val raw = mapOf(
            "patterns" to listOf(mapOf("id" to "cp-1", "name" to "甲班", "shifts" to List(24) { "白班" })),
            "groups" to listOf(mapOf("id" to "g-1", "name" to "生产部")),
            "members" to listOf(
                mapOf("id" to "m-1", "name" to "甲", "patternId" to "cp-1", "groupId" to "g-1"),
                mapOf("id" to "m-2", "name" to "乙", "patternId" to "cp-1", "groupId" to "g-x"),
                mapOf("id" to "m-3", "name" to "丙", "patternId" to "4A"),
                mapOf("id" to "m-4", "name" to "缺班序", "patternId" to "不存在"),
            ),
            "overrides" to listOf(
                mapOf("memberId" to "m-1", "date" to "2026-10-20", "shift" to "休息", "overtimeHours" to 3, "isLegal" to true),
                mapOf("memberId" to "m-1", "date" to "bad", "shift" to "白班"),
            ),
            "profile" to mapOf("memberId" to "m-1", "salary" to mapOf("baseSalary" to "abc8000.129", "socialFund" to "1500")),
        )
        val result = RosterNormalizer.normalizeRosterDetailed(raw)
        assertEquals(listOf("缺班序"), result.droppedMembers)
        assertEquals(3, result.roster.members.size)
        assertEquals("g-1", result.roster.members.first { it.id == "m-1" }.groupId)
        assertNull(result.roster.members.first { it.id == "m-2" }.groupId)
        assertEquals(1, result.roster.overrides.size)
        // 休息：加班被清掉，法定保留
        assertNull(result.roster.overrides[0].overtimeHours)
        assertEquals(true, result.roster.overrides[0].isLegal)
        assertEquals("8000.12", result.roster.profile!!.salary.baseSalary)
        assertEquals("1500", result.roster.profile!!.salary.socialFund)
    }

    @Test fun `成员批量导入规则`() {
        val table = listOf(
            listOf("岗位", "姓名", "班序", "分组"),
            listOf("班长", "张三", "4F", "生产部"),
            listOf("", "李四", "甲班", "生产部"),
            listOf("", "张三", "4A", "质检部"),
            listOf("", "王五", "不存在", ""),
            listOf("", "", "", ""),
            listOf("", "", "4A", "x"),
        )
        val read = MemberImportRules.parseSheetRows(table)
        assertEquals(4, read.people.size)
        assertEquals(1, read.blankRows)
        val patterns = listOf(MemberPatternEntry("4F", "4F"), MemberPatternEntry("cp-1", "甲班"), MemberPatternEntry("4A", "4A"))
        val preview = MemberImportRules.mergeImportedMembers(
            read.people,
            existingNames = listOf("本人", "张三"),
            patterns = patterns,
            defaultPatternId = "4A",
            existingGroups = emptyList(),
        )
        // 张三重名跳过；李四新建 生产部；王五兜底 4A
        assertEquals(listOf("李四", "王五"), preview.members.map { it.name })
        // 张三与现有成员重名、文件内又出现一次 -> 两条都跳过
        assertEquals(2, preview.duplicates)
        assertEquals(1, preview.unknownPatterns)
        assertEquals(listOf("生产部"), preview.newGroups.map { it.name })
        assertEquals("cp-1", preview.members[0].patternId)
        assertEquals("4A", preview.members[1].patternId)
        val desc = MemberImportRules.describeImport(preview)
        assertTrue(desc.contains("已导入 2 位成员"))
    }

    @Test fun `导入姓名与岗位超长截断到12字`() {
        val people = listOf(
            SheetPerson(
                name = "一二三四五六七八九十十一十二十三",
                pattern = "4F",
                position = "高级自动化设备维护工程师助理",
                group = "",
            ),
        )
        val preview = MemberImportRules.mergeImportedMembers(
            people,
            existingNames = emptyList(),
            patterns = listOf(MemberPatternEntry("4F", "4F")),
            defaultPatternId = "4F",
        )
        assertEquals(1, preview.members.size)
        assertEquals(12, preview.members[0].name.length)
        assertEquals("一二三四五六七八九十十一", preview.members[0].name)
        assertEquals(12, preview.members[0].position!!.length)
    }
}

class MemberMoveTest {
    private val builtin = Patterns.BUILTIN_PATTERN_IDS.first()
    private fun member(id: String, groupId: String?) = Member(id = id, name = id, patternId = builtin, groupId = groupId)

    private val roster = Roster(
        groups = listOf(MemberGroup("g1", "甲组"), MemberGroup("g2", "乙组")),
        members = listOf(
            member("a1", "g1"), member("a2", "g1"), member("a3", "g1"),
            member("b1", "g2"), member("b2", "g2"),
            member("u1", null), member("u2", null),
        ),
    )

    @Test fun `同组相邻移动成功`() {
        val next = RosterCommands.moveMember(roster, "a1", 1)
        assertEquals(listOf("a2", "a1", "a3"), next.members.take(3).map { it.id })
        assertTrue(next.updatedAt >= roster.updatedAt)
    }

    @Test fun `跨组边界拒绝移动且原样返回`() {
        // a3 是甲组最后一位，下一位 b1 属于乙组
        assertFalse(RosterCommands.canMoveMember(roster, "a3", 1))
        assertSame(roster, RosterCommands.moveMember(roster, "a3", 1))
        // b1 往上同样是跨组
        assertFalse(RosterCommands.canMoveMember(roster, "b1", -1))
        assertSame(roster, RosterCommands.moveMember(roster, "b1", -1))
    }

    @Test fun `首尾越界拒绝`() {
        assertFalse(RosterCommands.canMoveMember(roster, "a1", -1))
        assertFalse(RosterCommands.canMoveMember(roster, "u2", 1))
        assertSame(roster, RosterCommands.moveMember(roster, "u2", 1))
        assertFalse(RosterCommands.canMoveMember(roster, "不存在", 1))
    }

    @Test fun `未分组视为同一块可互相换位但不与分组相邻换位`() {
        assertTrue(RosterCommands.canMoveMember(roster, "u1", 1))
        val next = RosterCommands.moveMember(roster, "u1", 1)
        assertEquals(listOf("u2", "u1"), next.members.takeLast(2).map { it.id })
        // b2 在乙组末尾，下一位 u1 属于未分组，跨组拒绝
        assertFalse(RosterCommands.canMoveMember(roster, "b2", 1))
    }
}
