package com.huawenda.shift.domain.stats

import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.period.Period
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.domain.rules.LeaveRules
import com.huawenda.shift.domain.rules.OvertimeRules

enum class OvertimeKind(val rate: Double, val label: String, val payField: String) {
    WEEKDAY(1.5, "平日加班", "weekdayPay"),
    SPECIAL(2.0, "特勤加班", "specialPay"),
    LEGAL(3.0, "法定加班", "legalPay"),
}

const val MONTHLY_WORK_DAYS = 21.75
const val HOURS_PER_DAY = 8
const val NIGHT_ALLOWANCE_PER_DAY = 15

data class ShiftDayCounts(
    val day: Double = 0.0,
    val night: Double = 0.0,
    val rest: Double = 0.0,
    val daySpecial: Double = 0.0,
    val nightSpecial: Double = 0.0,
    val leave: Double = 0.0,
    val legal: Double = 0.0,
    val work: Double = 0.0,
)

data class LeaveSummary(val days: Double = 0.0, val hours: Double = 0.0)

data class OvertimeTotals(val weekday: Double = 0.0, val special: Double = 0.0, val legal: Double = 0.0, val total: Double = 0.0)

data class NightAllowance(val days: Int, val amount: Double)

data class SalaryBreakdown(
    val base: Double = 0.0,
    val performance: Double = 0.0,
    val position: Double = 0.0,
    val fixedTotal: Double = 0.0,
    val weekdayPay: Double = 0.0,
    val specialPay: Double = 0.0,
    val legalPay: Double = 0.0,
    val overtimePay: Double = 0.0,
    val nightAllowance: Double = 0.0,
    val nightDays: Int = 0,
    val socialFund: Double = 0.0,
    val leaveHours: Double = 0.0,
    val leaveDeduction: Double = 0.0,
    val gross: Double = 0.0,
    val net: Double = 0.0,
    val hourlyWage: Double = 0.0,
    val hasBase: Boolean = false,
)

data class OvertimeDay(
    val date: String,
    val shift: ShiftType,
    val hours: Double,
    val kind: OvertimeKind,
    val isLegal: Boolean,
    val pay: Double,
)

data class MonthStats(
    val days: ShiftDayCounts,
    val leave: LeaveSummary,
    val overtime: OvertimeTotals,
    val overtimeByGroup: Map<String, Double>,
    val nightAllowance: NightAllowance,
    val salary: SalaryBreakdown,
    val overtimeDays: List<OvertimeDay>,
)

object StatsCalculator {
    private val GROUP_KEYS = listOf("白班", "夜班", "休息", "白特", "夜特", "事假", "法定")
    const val LEGAL_GROUP = "法定"

    fun roundMoney(value: Double): Double = Math.round(value * 100) / 100.0

    fun payTier(pay: Double, maxPay: Double, minPay: Double): Int {
        if (!(pay > 0)) return 1
        if (!(maxPay > minPay)) return 2
        val ratio = (pay - minPay) / (maxPay - minPay)
        if (ratio >= 2.0 / 3.0) return 3
        if (ratio >= 1.0 / 3.0) return 2
        return 1
    }

    /** 法定优先，其次特勤，最后平日 */
    fun overtimeKindOf(shift: ShiftType, isLegal: Boolean): OvertimeKind? {
        if (!shift.isWork) return null
        if (isLegal) return OvertimeKind.LEGAL
        if (shift == ShiftType.DAY_SPECIAL || shift == ShiftType.NIGHT_SPECIAL) return OvertimeKind.SPECIAL
        return OvertimeKind.WEEKDAY
    }

    fun rawHourlyWage(baseSalary: String): Double {
        val base = SalaryRules.parseMoney(baseSalary)
        if (base <= 0) return 0.0
        return base / MONTHLY_WORK_DAYS / HOURS_PER_DAY
    }

    fun emptySalaryBreakdown(salary: SalaryInput?): SalaryBreakdown {
        val base = SalaryRules.parseMoney(salary?.baseSalary ?: "")
        val performance = SalaryRules.parseMoney(salary?.performanceAllowance ?: "")
        val position = SalaryRules.parseMoney(salary?.positionAllowance ?: "")
        val socialFund = SalaryRules.parseMoney(salary?.socialFund ?: "")
        val fixedTotal = roundMoney(base + performance + position)
        return SalaryBreakdown(
            base = base,
            performance = performance,
            position = position,
            fixedTotal = fixedTotal,
            socialFund = socialFund,
            gross = fixedTotal,
            net = roundMoney(fixedTotal - socialFund),
            hourlyWage = roundMoney(rawHourlyWage(salary?.baseSalary ?: "")),
            hasBase = base > 0,
        )
    }

    private fun addShiftDays(days: ShiftDayCounts, shift: ShiftType, amount: Double): ShiftDayCounts = when (shift) {
        ShiftType.DAY -> days.copy(day = days.day + amount)
        ShiftType.NIGHT -> days.copy(night = days.night + amount)
        ShiftType.REST -> days.copy(rest = days.rest + amount)
        ShiftType.DAY_SPECIAL -> days.copy(daySpecial = days.daySpecial + amount)
        ShiftType.NIGHT_SPECIAL -> days.copy(nightSpecial = days.nightSpecial + amount)
        ShiftType.LEAVE -> days.copy(leave = days.leave + amount)
    }

    fun computeMonthStats(roster: Roster, member: Member, period: Period): MonthStats {
        val recordMap = RosterQueries.getRecordMap(roster)
        var days = ShiftDayCounts()
        var leave = LeaveSummary()
        var weekday = 0.0
        var special = 0.0
        var legal = 0.0
        var nightDays = 0
        val overtimeByGroup = GROUP_KEYS.associateWith { 0.0 }.toMutableMap()
        val overtimeDays = ArrayList<OvertimeDay>()

        val salaryInput = roster.profile?.salary
        val hourly = rawHourlyWage(salaryInput?.baseSalary ?: "")

        for (date in period.dates) {
            val record = recordMap[overrideKey(member.id, date)]
            val templateShift = RosterQueries.getTemplateShift(roster, member, date)
            val shift = record?.shift ?: templateShift ?: continue
            val isLegal = record?.isLegal == true
            val asLegal = isLegal && OvertimeRules.canMarkLegal(shift)

            if (shift == ShiftType.NIGHT || shift == ShiftType.NIGHT_SPECIAL) nightDays += 1

            val hours = record?.overtimeHours ?: 0.0
            val leaveHours = if (shift == ShiftType.LEAVE) LeaveRules.leaveHoursOf(record?.leaveDuration).toDouble() else 0.0

            val halfLeaveBase: ShiftType? =
                if (shift == ShiftType.LEAVE && leaveHours == 4.0 && templateShift != null && templateShift.isWork) {
                    nativeShiftOf(templateShift)
                } else null

            when {
                asLegal -> days = days.copy(legal = days.legal + 1.0)
                halfLeaveBase != null -> {
                    days = addShiftDays(days, halfLeaveBase, 0.5)
                    days = days.copy(leave = days.leave + 0.5)
                }
                else -> days = addShiftDays(days, shift, 1.0)
            }

            if (shift.isWork && (!asLegal || hours > 0)) days = days.copy(work = days.work + 1.0)
            if (halfLeaveBase != null) days = days.copy(work = days.work + 0.5)

            if (shift == ShiftType.LEAVE) {
                leave = leave.copy(days = leave.days + if (halfLeaveBase != null) 0.5 else 1.0, hours = leave.hours + leaveHours)
            }

            if (hours <= 0) continue
            val kind = overtimeKindOf(shift, isLegal) ?: continue
            when (kind) {
                OvertimeKind.WEEKDAY -> weekday += hours
                OvertimeKind.SPECIAL -> special += hours
                OvertimeKind.LEGAL -> legal += hours
            }
            val groupKey = if (asLegal) LEGAL_GROUP else shift.label
            overtimeByGroup[groupKey] = (overtimeByGroup[groupKey] ?: 0.0) + hours
            overtimeDays.add(
                OvertimeDay(
                    date = date,
                    shift = shift,
                    hours = hours,
                    kind = kind,
                    isLegal = isLegal,
                    pay = roundMoney(hourly * kind.rate * hours),
                )
            )
        }

        val weekdayR = roundMoney(weekday)
        val specialR = roundMoney(special)
        val legalR = roundMoney(legal)
        val overtime = OvertimeTotals(weekdayR, specialR, legalR, roundMoney(weekdayR + specialR + legalR))
        val groupRounded = overtimeByGroup.mapValues { roundMoney(it.value) }
        val leaveRounded = leave.copy(hours = roundMoney(leave.hours))

        val nightAllowance = NightAllowance(nightDays, roundMoney(nightDays * NIGHT_ALLOWANCE_PER_DAY.toDouble()))

        var salary = emptySalaryBreakdown(salaryInput).copy(
            leaveHours = leaveRounded.hours,
            nightDays = nightAllowance.days,
            nightAllowance = nightAllowance.amount,
        )

        if (salary.hasBase) {
            val weekdayPay = roundMoney(hourly * overtime.weekday * OvertimeKind.WEEKDAY.rate)
            val specialPay = roundMoney(hourly * overtime.special * OvertimeKind.SPECIAL.rate)
            val legalPay = roundMoney(hourly * overtime.legal * OvertimeKind.LEGAL.rate)
            salary = salary.copy(
                weekdayPay = weekdayPay,
                specialPay = specialPay,
                legalPay = legalPay,
                overtimePay = roundMoney(weekdayPay + specialPay + legalPay),
            )
        }
        salary = salary.copy(leaveDeduction = roundMoney(hourly * leaveRounded.hours))
        val gross = roundMoney(salary.fixedTotal + salary.overtimePay + salary.nightAllowance)
        salary = salary.copy(
            gross = gross,
            net = roundMoney(gross - salary.socialFund - salary.leaveDeduction),
        )

        return MonthStats(
            days = days,
            leave = leaveRounded,
            overtime = overtime,
            overtimeByGroup = groupRounded,
            nightAllowance = nightAllowance,
            salary = salary,
            overtimeDays = overtimeDays,
        )
    }
}
