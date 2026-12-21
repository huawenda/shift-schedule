package com.huawenda.shift.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** 薪资四项一律用 string 存，避免浮点误差；统计时用未 round 的中间值。 */
data class SalaryInput(
    val baseSalary: String = "",
    val performanceAllowance: String = "",
    val positionAllowance: String = "",
    val socialFund: String = "",
)

val EMPTY_SALARY = SalaryInput()

enum class SalaryField(val key: String, val label: String) {
    BASE("baseSalary", "基本工资"),
    PERFORMANCE("performanceAllowance", "绩效津贴"),
    POSITION("positionAllowance", "岗位津贴"),
    SOCIAL_FUND("socialFund", "社保公积金"),
}

object SalaryRules {
    private const val MAX_INT_DIGITS = 7
    private val NON_NUMBER = Regex("[^\\d.]")
    private val LEADING_ZEROS = Regex("^0+(?=\\d)")

    fun sanitizeMoneyInput(raw: String): String {
        val cleaned = raw.replace(NON_NUMBER, "")
        if (cleaned.isEmpty()) return ""
        val parts = cleaned.split(".")
        val head = parts.first().replace(LEADING_ZEROS, "").take(MAX_INT_DIGITS)
        if (parts.size == 1) return head
        val decimal = parts.drop(1).joinToString("").take(2)
        return "${head.ifEmpty { "0" }}.$decimal"
    }

    fun normalizeSalary(raw: Map<*, *>?): SalaryInput {
        if (raw == null) return EMPTY_SALARY
        fun pick(key: String): String = (raw[key] as? String)?.let { sanitizeMoneyInput(it) } ?: ""
        return SalaryInput(
            baseSalary = pick("baseSalary"),
            performanceAllowance = pick("performanceAllowance"),
            positionAllowance = pick("positionAllowance"),
            socialFund = pick("socialFund"),
        )
    }

    fun parseMoney(value: String): Double {
        val parsed = value.trim().toDoubleOrNull() ?: return 0.0
        if (!parsed.isFinite() || parsed < 0) return 0.0
        return Math.round(parsed * 100) / 100.0
    }

    fun salaryFilledCount(salary: SalaryInput): Int =
        SalaryField.entries.count { valueOf(salary, it).isNotBlank() }

    private fun valueOf(salary: SalaryInput, field: SalaryField): String = when (field) {
        SalaryField.BASE -> salary.baseSalary
        SalaryField.PERFORMANCE -> salary.performanceAllowance
        SalaryField.POSITION -> salary.positionAllowance
        SalaryField.SOCIAL_FUND -> salary.socialFund
    }

    /** 千分位 + 两位小数 */
    fun formatMoney(value: Double): String {
        val v = if (value.isFinite()) value else 0.0
        val fixed = String.format(Locale.US, "%.2f", v)
        val negative = fixed.startsWith("-")
        val body = if (negative) fixed.substring(1) else fixed
        val dot = body.indexOf('.')
        val intPart = body.substring(0, dot)
        val decimal = body.substring(dot + 1)
        val grouped = intPart.reversed().chunked(3).joinToString(",").reversed()
        return "${if (negative) "-" else ""}$grouped.$decimal"
    }

    /** BigDecimal 精确解析，供需要精确到分的场合 */
    fun parseDecimal(value: String): BigDecimal =
        value.trim().toBigDecimalOrNull()?.setScale(2, RoundingMode.HALF_UP) ?: BigDecimal.ZERO

    data class SelfIdentity(val name: String, val patternId: String, val position: String? = null)
}
