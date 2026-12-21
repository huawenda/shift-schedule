package com.huawenda.shift.ui.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.OriginLargeHeader
import com.huawenda.shift.ui.components.OriginPrimaryButton
import com.huawenda.shift.ui.components.OriginSecondaryButton
import com.huawenda.shift.ui.components.OriginTextField
import com.huawenda.shift.ui.components.OriginTopBar
import com.huawenda.shift.ui.components.SectionCard
import com.huawenda.shift.ui.components.SectionTitle
import com.huawenda.shift.ui.theme.OriginTheme

private data class ColleagueDraft(val name: String, val patternId: String, val position: String)

@Composable
fun WizardScreen(viewModel: AppViewModel) {
    val c = OriginTheme.colors
    var step by remember { mutableIntStateOf(0) }
    var selfName by remember { mutableStateOf("") }
    var selfPattern by remember { mutableStateOf("4F") }
    var selfPosition by remember { mutableStateOf("") }
    val colleagues = remember { mutableStateListOf<ColleagueDraft>() }
    var error by remember { mutableStateOf<String?>(null) }

    val patternOptions = remember { Patterns.BUILTIN_PATTERNS.map { it.id } }

    Box(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Column(Modifier.fillMaxSize()) {
            OriginLargeHeader(
                title = "开始使用",
                subtitle = "第 ${step + 1} / 3 步 · " + when (step) {
                    0 -> "填写你自己"
                    1 -> "添加同事（可跳过）"
                    else -> "确认并进入"
                },
            )
            Row(
                modifier = Modifier.padding(start = 24.dp, top = 6.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(3) { i ->
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(if (i == step) 22.dp else 6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (i <= step) OriginTheme.colors.brand else OriginTheme.colors.divider)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
            ) {
                when (step) {
                    0 -> {
                        SectionTitle("本人信息")
                        SectionCard {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OriginTextField(
                                    value = selfName,
                                    onValueChange = { if (it.length <= 12) selfName = it },
                                    label = "姓名",
                                    placeholder = "你的名字",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                PatternDropdown("班序", selfPattern, patternOptions) { selfPattern = it }
                                OriginTextField(
                                    value = selfPosition,
                                    onValueChange = { if (it.length <= 12) selfPosition = it },
                                    label = "岗位（可选）",
                                    placeholder = "如 班长 / PNP",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    1 -> {
                        SectionTitle("同事（可跳过）")
                        SectionCard {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                colleagues.forEachIndexed { index, person ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OriginTextField(
                                            value = person.name,
                                            onValueChange = { if (it.length <= 12) colleagues[index] = person.copy(name = it) },
                                            label = "姓名",
                                            placeholder = "同事",
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.padding(horizontal = 4.dp))
                                        PatternDropdown("班序", person.patternId, patternOptions, Modifier.weight(1f)) {
                                            colleagues[index] = person.copy(patternId = it)
                                        }
                                        IconButton(onClick = { colleagues.removeAt(index) }) {
                                            Icon(Icons.Filled.Close, contentDescription = "移除", tint = c.textSecondary)
                                        }
                                    }
                                }
                                OriginSecondaryButton("添加同事", onClick = { colleagues.add(ColleagueDraft("", "4F", "")) })
                            }
                        }
                    }
                    else -> {
                        SectionTitle("确认")
                        SectionCard {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("本人：$selfName · $selfPattern" + if (selfPosition.isBlank()) "" else " · $selfPosition", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                Text("同事：${colleagues.count { it.name.isNotBlank() }} 位", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                                colleagues.filter { it.name.isNotBlank() }.forEach {
                                    Text("· ${it.name.trim()}（${it.patternId}）", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                                }
                            }
                        }
                    }
                }
                if (error != null) {
                    Text(
                        error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.danger,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (step > 0) {
                    OriginSecondaryButton("上一步", onClick = { error = null; step -= 1 }, modifier = Modifier.weight(1f))
                }
                if (step < 2) {
                    OriginPrimaryButton(
                        text = if (step == 1 && colleagues.none { it.name.isNotBlank() }) "跳过并继续" else "下一步",
                        onClick = {
                            error = null
                            if (step == 0) {
                                if (selfName.isBlank()) error = "请填本人姓名" else step = 1
                            } else {
                                val invalid = colleagues.withIndex().firstOrNull { it.value.name.isNotBlank() && it.value.name.trim().length > 12 }
                                if (invalid != null) error = "同事姓名请控制在 12 个字以内" else step = 2
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    OriginPrimaryButton(
                        text = "进入",
                        onClick = {
                            error = null
                            viewModel.completeWizard(
                                selfName = selfName,
                                selfPatternId = selfPattern,
                                selfPosition = selfPosition,
                                colleagues = colleagues.filter { it.name.isNotBlank() }.map {
                                    AppViewModel.ColleagueInput(it.name, it.patternId, it.position)
                                },
                            ) { errors ->
                                if (errors.isNotEmpty()) error = errors.joinToString("\n")
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun PatternDropdown(
    label: String,
    selected: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
) {
    val c = OriginTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            color = c.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Spacer(Modifier.height(2.dp))
                    Text(selected, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary, fontWeight = FontWeight.Medium)
                }
                Text("▾", style = MaterialTheme.typography.labelLarge, color = c.textTertiary)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { expanded = false; onSelect(option) })
            }
        }
    }
}
