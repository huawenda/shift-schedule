package com.huawenda.shift.ui.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.WebButton
import com.huawenda.shift.ui.components.WebButtonKind
import com.huawenda.shift.ui.components.WebCard
import com.huawenda.shift.ui.components.WebSelectField
import com.huawenda.shift.ui.components.WebTextField
import com.huawenda.shift.ui.theme.OriginTheme

/**
 * 首次使用引导（登录页形态）：只保留一步，填好本人姓名、班序与可选岗位后直接进入应用。
 * 同事可在进入后到「设置 → 人员配置」添加或批量导入。
 */
@Composable
fun WizardScreen(viewModel: AppViewModel) {
    val c = OriginTheme.colors
    var name by remember { mutableStateOf("") }
    var pattern by remember { mutableStateOf("4F") }
    var position by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val patternOptions = remember { Patterns.BUILTIN_PATTERNS.map { it.id } }

    fun submit() {
        error = null
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            error = "请填写你的姓名"
            return
        }
        if (trimmed.length > 12) {
            error = "姓名请控制在 12 个字以内"
            return
        }
        viewModel.completeWizard(
            selfName = trimmed,
            selfPatternId = pattern,
            selfPosition = position,
            colleagues = emptyList(),
        ) { errors ->
            if (errors.isNotEmpty()) error = errors.joinToString("\n")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(72.dp))

            // 品牌标记
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.brand),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "昼",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "昼夜",
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, lineHeight = 34.sp),
                color = c.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "个人倒班记录本",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = c.textSecondary,
            )

            Spacer(Modifier.height(36.dp))

            WebCard(
                modifier = Modifier.fillMaxWidth(),
                padding = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WebTextField(
                        value = name,
                        onValueChange = {
                            if (it.length <= 12) {
                                name = it
                                error = null
                            }
                        },
                        label = "姓名",
                        placeholder = "你的名字",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )
                    WebSelectField(
                        value = pattern,
                        options = patternOptions,
                        onSelect = { pattern = it },
                        label = "班序",
                        dialogTitle = "选择班序",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    WebTextField(
                        value = position,
                        onValueChange = { if (it.length <= 12) position = it },
                        label = "岗位（可选）",
                        placeholder = "如 班长 / PNP",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                    )
                    if (error != null) {
                        Text(
                            error!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = c.danger,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    WebButton(
                        text = "开始使用",
                        onClick = { submit() },
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        kind = WebButtonKind.Primary,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "无需登录，数据只保存在本机",
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
