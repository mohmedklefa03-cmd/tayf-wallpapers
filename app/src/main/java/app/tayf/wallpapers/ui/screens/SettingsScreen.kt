package app.tayf.wallpapers.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tayf.wallpapers.BuildConfig
import app.tayf.wallpapers.UiState
import app.tayf.wallpapers.data.AutoChangeSettings
import app.tayf.wallpapers.data.AutoInterval
import app.tayf.wallpapers.data.SOURCE_FAVORITES
import app.tayf.wallpapers.data.formatBytes
import app.tayf.wallpapers.ui.icons.TayfIcons
import app.tayf.wallpapers.ui.theme.NumericStyle
import app.tayf.wallpapers.ui.theme.Readex
import app.tayf.wallpapers.ui.theme.Tayf

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: UiState,
    onUpdateAutoChange: ((AutoChangeSettings) -> AutoChangeSettings) -> Unit,
    onRotateNow: () -> Unit,
    onRefreshFeed: () -> Unit,
    onClearCache: () -> Unit,
) {
    val s = state.settings

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(Tayf.Obsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        item(key = "title") {
            Column(
                modifier = Modifier.padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "الإعدادات",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Tayf.TextPrimary,
                )
                Text(
                    text = "تحكّم بالتغيير التلقائي والذاكرة المؤقتة",
                    style = MaterialTheme.typography.bodySmall,
                    color = Tayf.TextSecondary,
                )
            }
        }

        // --- Section 1: Auto-change via WorkManager ---
        item(key = "auto-change") {
            SectionTitle("التغيير التلقائي للخلفية")
            Spacer(Modifier.height(10.dp))

            Text(
                text = "معدل التبديل",
                style = MaterialTheme.typography.labelLarge,
                color = Tayf.TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AutoInterval.entries.forEach { interval ->
                    val selected = s.interval == interval
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(0x2B8FB4FF) else Tayf.Surface)
                            .border(
                                1.dp,
                                if (selected) Tayf.Accent else Tayf.Stroke,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable { onUpdateAutoChange { it.copy(interval = interval) } }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = interval.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) Tayf.TextPrimary else Tayf.TextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "مصدر الخلفيات",
                style = MaterialTheme.typography.labelLarge,
                color = Tayf.TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChoiceChip(
                    label = "المفضلة فقط",
                    selected = s.source == SOURCE_FAVORITES,
                    onClick = { onUpdateAutoChange { it.copy(source = SOURCE_FAVORITES) } },
                )
                state.feed.categories.forEach { cat ->
                    ChoiceChip(
                        label = cat.title,
                        selected = s.source == cat.id,
                        onClick = { onUpdateAutoChange { it.copy(source = cat.id) } },
                    )
                }
            }

            if (s.source == SOURCE_FAVORITES && state.favorites.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "ملاحظة: لا توجد خلفيات في المحفوظات حالياً. أضف خلفية واحدة على الأقل أو اختر إحدى المجموعات.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Tayf.Accent,
                )
            }

            Spacer(Modifier.height(14.dp))
            ToggleRow(
                title = "عبر Wi-Fi فقط",
                subtitle = "تجنّب استهلاك باقة البيانات عند تحميل الدقة الكاملة",
                checked = s.wifiOnly,
                onCheckedChange = { checked -> onUpdateAutoChange { it.copy(wifiOnly = checked) } },
            )
            HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
            ToggleRow(
                title = "تفضيل خلفيات AMOLED",
                subtitle = "إعطاء الأولوية للخلفيات الداكنة المناسبة لشاشات OLED",
                checked = s.preferAmoled,
                onCheckedChange = { checked -> onUpdateAutoChange { it.copy(preferAmoled = checked) } },
            )

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onRotateNow,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Tayf.Accent,
                    contentColor = Tayf.AccentInk,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(TayfIcons.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تغيير الخلفية الآن", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(26.dp))
            HorizontalDivider(color = Tayf.Stroke, thickness = 1.dp)
            Spacer(Modifier.height(22.dp))
        }

        // --- Section 2: Feed & Cache ---
        item(key = "cache") {
            SectionTitle("البيانات والذاكرة المؤقتة")
            Spacer(Modifier.height(12.dp))

            InfoRow(
                label = "عدد الخلفيات المتاحة",
                value = "${state.feed.wallpapers.size}",
            )
            HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
            InfoRow(
                label = "آخر تحديث للقائمة",
                value = state.feed.generatedAt.take(10).ifBlank { "—" },
            )
            HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
            InfoRow(
                label = "حجم الصور المحفوظة مؤقتاً",
                value = formatBytes(state.cacheBytes),
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onRefreshFeed,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Tayf.Stroke),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Tayf.TextPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Icon(TayfIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تحديث القائمة", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onClearCache,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Tayf.Stroke),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Tayf.Danger),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Icon(TayfIcons.Trash, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مسح الذاكرة", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }

            Spacer(Modifier.height(26.dp))
            HorizontalDivider(color = Tayf.Stroke, thickness = 1.dp)
            Spacer(Modifier.height(22.dp))
        }

        // --- Section 3: About ---
        item(key = "about") {
            SectionTitle("عن طَيْف")
            Spacer(Modifier.height(10.dp))
            InfoRow(label = "الإصدار", value = BuildConfig.VERSION_NAME)
            HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
            InfoRow(label = "الحد الأدنى للدقة", value = "1256 × 2808")
            Spacer(Modifier.height(12.dp))
            Text(
                text = "تطبيق خلفيات عربي مجاني بالكامل، بدون إعلانات، بدون حسابات، وبلا أي مفاتيح API داخل التطبيق. " +
                    "تُفحص الخلفيات يومياً عبر قائمة ثابتة نقية تخلو تماماً من البشر أو الحيوانات أو الطيور أو أي محتوى غير لائق.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tayf.TextSecondary,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = Readex),
        color = Tayf.TextPrimary,
    )
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Color(0x2B8FB4FF) else Tayf.Surface)
            .border(1.dp, if (selected) Tayf.Accent else Tayf.Stroke, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) Tayf.TextPrimary else Tayf.TextSecondary,
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = Tayf.TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = Tayf.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Tayf.AccentInk,
                checkedTrackColor = Tayf.Accent,
                uncheckedThumbColor = Tayf.TextSecondary,
                uncheckedTrackColor = Tayf.SurfaceHigh,
                uncheckedBorderColor = Tayf.Stroke,
            ),
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = Tayf.TextSecondary)
        Text(
            text = value,
            style = NumericStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
            color = Tayf.TextPrimary,
        )
    }
}
