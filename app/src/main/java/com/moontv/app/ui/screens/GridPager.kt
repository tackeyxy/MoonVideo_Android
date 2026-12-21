package com.moontv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moontv.app.ui.theme.CardSurface
import com.moontv.app.ui.theme.CinemaRed
import com.moontv.app.ui.theme.Hairline
import com.moontv.app.ui.theme.HairlineStrong
import com.moontv.app.ui.theme.InkPrimary
import com.moontv.app.ui.theme.InkSecondary
import com.moontv.app.ui.theme.InkTertiary
import com.moontv.app.ui.theme.SoftSurface

@Composable
fun GridPager(
    pageIndex: Int,
    totalPages: Int?,
    hasPrevious: Boolean,
    hasNext: Boolean,
    loading: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PagerButton(
            text = "上一页",
            enabled = hasPrevious && !loading,
            onClick = onPrevious,
            modifier = Modifier.weight(1f)
        )
        Row(
            modifier = Modifier.weight(1.2f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = CinemaRed,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = if (totalPages != null) {
                    "${pageIndex + 1} / $totalPages"
                } else {
                    "第 ${pageIndex + 1} 页"
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = InkSecondary,
                maxLines = 1
            )
        }
        PagerButton(
            text = "下一页",
            enabled = hasNext && !loading,
            onClick = onNext,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PagerButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(if (enabled) CardSurface else SoftSurface.copy(alpha = 0.6f))
            .border(1.dp, if (enabled) HairlineStrong else Hairline, shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = if (enabled) InkPrimary else InkTertiary,
            maxLines = 1
        )
    }
}
