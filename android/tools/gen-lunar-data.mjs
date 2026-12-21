/**
 * 生成 Android 端农历查表数据与对拍夹具。
 *
 * 数据源：npm 包 lunar-javascript（可选的一次性生成工具，不参与 Gradle 构建）。
 * 准备：在仓库根目录临时安装依赖 `npm install --no-save lunar-javascript`（需 Node 18+）。
 * 用法：`node android/tools/gen-lunar-data.mjs`
 *
 * 产出：
 *  - android/app/src/main/java/com/huawenda/shift/domain/calendar/LunarData.kt
 *  - android/app/src/test/resources/fixtures/lunar-meta-2025-2036.txt
 */
import fs from 'node:fs'
import path from 'node:path'
import { createRequire } from 'node:module'
import { fileURLToPath } from 'node:url'

const require = createRequire(import.meta.url)
const { Solar, Lunar, LunarYear } = require('lunar-javascript')

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const ROOT = path.resolve(__dirname, '../..')
const YEAR_FROM = 1900
const YEAR_TO = 2100
const BASE = Date.UTC(1900, 0, 31) / 86400000 // 农历 1900 年正月初一 = 1900-01-31

const dayNum = (y, m, d) => Date.UTC(y, m - 1, d) / 86400000

const TERMS = [
  '小寒', '大寒', '立春', '雨水', '惊蛰', '春分', '清明', '谷雨',
  '立夏', '小满', '芒种', '夏至', '小暑', '大暑', '立秋', '处暑',
  '白露', '秋分', '寒露', '霜降', '立冬', '小雪', '大雪', '冬至',
]

// ── 1. 农历年表 ──────────────────────────────────────────────
const yearStarts = []
const yearInfos = []

for (let y = YEAR_FROM; y <= YEAR_TO; y++) {
  const ly = LunarYear.fromYear(y)
  const months = ly.getMonths().filter(m => m.getYear() === y)
  if (months.length !== 12 && months.length !== 13) {
    throw new Error(`lunar year ${y} has ${months.length} months`)
  }
  const starts = months.map(m => {
    const s = Lunar.fromYmd(y, m.getMonth(), 1).getSolar()
    return dayNum(s.getYear(), s.getMonth(), s.getDay())
  })
  const first = starts[0]
  let leap = 0
  let bits = 0
  for (let i = 0; i < months.length; i++) {
    const month = months[i].getMonth()
    const expected = leap === 0
      ? i + 1 // 闰月未知时先按普通月份校验；遇到负数时记录闰月后再校验
      : (i < leap ? i + 1 : i === leap ? -leap : i)
    if (month < 0) {
      if (leap !== 0) throw new Error(`lunar year ${y} has two leap months`)
      leap = -month
      if (i !== leap) throw new Error(`lunar year ${y} leap month ${leap} at index ${i}`)
    } else if (expected !== 0 && month !== expected && !(leap === 0 && month === i + 1)) {
      throw new Error(`lunar year ${y} month order mismatch at ${i}: ${month} vs ${expected}`)
    }
    const nextStart = i + 1 < starts.length ? starts[i + 1] : null
    const len = nextStart !== null ? nextStart - starts[i] : months[i].getDayCount()
    if (len !== 29 && len !== 30) throw new Error(`lunar year ${y} month ${month} len ${len}`)
    if (len === 30) bits |= (1 << i)
  }
  // 最后一月长度用 LunarMonth.getDayCount() 已校验；与下一年的正月初一对齐再验一次
  const nextYearFirst = Lunar.fromYmd(y + 1, 1, 1).getSolar()
  if (y + 1 <= YEAR_TO) {
    const nextStart = dayNum(nextYearFirst.getYear(), nextYearFirst.getMonth(), nextYearFirst.getDay())
    const lastLen = nextStart - starts[starts.length - 1]
    if (lastLen !== months[months.length - 1].getDayCount()) {
      throw new Error(`lunar year ${y} last month length mismatch`)
    }
  }
  yearStarts.push(first - BASE)
  yearInfos.push(bits | (leap << 13))
  if (leap === 0 && months.some(m => m.getMonth() < 0)) throw new Error('leap flag missing')
}

// ── 2. 节气表（每年 24 个日号） ──────────────────────────────
const jieQiDays = []
for (let y = YEAR_FROM; y <= YEAR_TO; y++) {
  const table = Solar.fromYmd(y, 6, 1).getLunar().getJieQiTable()
  for (let i = 0; i < 24; i++) {
    const name = TERMS[i]
    const s = name === '冬至' ? table['DONG_ZHI'] : table[name]
    if (!s || s.getYear() !== y) throw new Error(`jieqi ${name} ${y} missing`)
    const month = Math.floor(i / 2) + 1
    if (s.getMonth() !== month) throw new Error(`jieqi ${name} ${y} month ${s.getMonth()}`)
    const d = s.getDay()
    if ((i % 2 === 0 && d > 15) || (i % 2 === 1 && d <= 15)) {
      throw new Error(`jieqi ${name} ${y} day ${d} not in expected half`)
    }
    jieQiDays.push(d)
    // 抽样校验 getJieQi() 当天返回同名
    const back = Solar.fromYmd(y, month, d).getLunar().getJieQi()
    if (back !== name) throw new Error(`getJieQi mismatch ${y}-${month}-${d}: ${back} vs ${name}`)
  }
}

// ── 3. 写 LunarData.kt ──────────────────────────────────────
const b64 = Buffer.from(jieQiDays).toString('base64')
const b64Lines = []
for (let i = 0; i < b64.length; i += 96) b64Lines.push(b64.slice(i, i + 96))

function intArrayLiteral(arr, perLine = 12) {
  const lines = []
  for (let i = 0; i < arr.length; i += perLine) {
    lines.push('        ' + arr.slice(i, i + perLine).join(', ') + ',')
  }
  return lines.join('\n')
}

const kt = `package com.huawenda.shift.domain.calendar

/**
 * 农历与节气查表数据（${YEAR_FROM}–${YEAR_TO}）。
 *
 * 由 \`android/tools/gen-lunar-data.mjs\` 从 lunar-javascript 导出生成，请勿手改。
 * - YEAR_START[i]：农历 ${YEAR_FROM}+i 年正月初一相对 1900-01-31 的天数偏移
 * - YEAR_INFO[i]：低 13 位为各农历月天数（1=30 天，0=29 天；顺序为 1..闰月..12，含闰月），
 *   bit 13..16 为闰月月份（0=无闰月）
 * - JIEQI_B64：每年 24 个节气在对应月内的日号（字节），按 ${TERMS.join('、')} 排列
 */
internal object LunarData {
    const val FIRST_YEAR = ${YEAR_FROM}
    const val LAST_YEAR = ${YEAR_TO}
    const val BASE_EPOCH_DAY = ${dayNum(1900, 1, 31)}L // LocalDate.of(1900, 1, 31).toEpochDay()

    val YEAR_START = intArrayOf(
${intArrayLiteral(yearStarts)}
    )

    val YEAR_INFO = intArrayOf(
${intArrayLiteral(yearInfos)}
    )

    const val JIEQI_B64 =
${b64Lines.map((l, i) => '        "' + l + '"' + (i < b64Lines.length - 1 ? ' +' : '')).join('\n')}
}
`
const ktPath = path.join(ROOT, 'android/app/src/main/java/com/huawenda/shift/domain/calendar/LunarData.kt')
fs.mkdirSync(path.dirname(ktPath), { recursive: true })
fs.writeFileSync(ktPath, kt, 'utf8')

// ── 4. 写对拍夹具（逐日农历标签基准） ────────────────────────
function formatFestival(festival) {
  return festival.endsWith('节') && festival.length === 3 ? festival.slice(0, -1) : festival
}
function getCalendarMeta(dateKey) {
  const [year, month, day] = dateKey.split('-').map(Number)
  try {
    const solar = Solar.fromYmd(year, month, day)
    const lunar = solar.getLunar()
    const lunarDay = lunar.getDayInChinese()
    const lunarMonth = `${lunar.getMonthInChinese()}月`
    const lunarLabel = `${lunarMonth}${lunarDay}`
    const festival = [...solar.getFestivals(), ...lunar.getFestivals()]
      .find(name => name.length <= 3)
    if (festival) return { label: formatFestival(festival), lunarLabel, isFestival: true }
    const jieQi = lunar.getJieQi()
    if (jieQi) return { label: jieQi, lunarLabel, isFestival: true }
    return {
      label: lunarDay === '初一' ? lunarMonth : lunarDay,
      lunarLabel,
      isFestival: false,
    }
  } catch {
    return { label: '', lunarLabel: '', isFestival: false }
  }
}

const FIX_FROM = '2025-01-01'
const FIX_TO = '2036-12-31'
const lines = []
for (let t = Date.parse(FIX_FROM + 'T00:00:00Z'); t <= Date.parse(FIX_TO + 'T00:00:00Z'); t += 86400000) {
  const d = new Date(t)
  const key = `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, '0')}-${String(d.getUTCDate()).padStart(2, '0')}`
  const m = getCalendarMeta(key)
  lines.push(`${key}|${m.label}|${m.lunarLabel}|${m.isFestival ? 1 : 0}`)
}
const fixPath = path.join(ROOT, 'android/app/src/test/resources/fixtures/lunar-meta-2025-2036.txt')
fs.mkdirSync(path.dirname(fixPath), { recursive: true })
fs.writeFileSync(fixPath, lines.join('\n') + '\n', 'utf8')

console.log(`LunarData.kt: ${yearStarts.length} years, jieqi bytes ${jieQiDays.length}, b64 ${b64.length} chars`)
console.log(`fixture: ${lines.length} days`)
