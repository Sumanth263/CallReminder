package com.callreminder.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object AppSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val screenHorizontal = 20.dp
    val section = 24.dp
    val xl = 32.dp
}

object AppShapes {
    val mainCard = RoundedCornerShape(24.dp)
    val secondaryCard = RoundedCornerShape(18.dp)
    val primaryButton = RoundedCornerShape(16.dp)
    val textInput = RoundedCornerShape(14.dp)
    val statusChip = RoundedCornerShape(50)
    val bottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}
