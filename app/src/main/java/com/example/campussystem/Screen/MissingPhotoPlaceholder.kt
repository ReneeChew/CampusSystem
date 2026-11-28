package com.example.campussystem.Screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
fun MissingPhotoPlaceholder(modifier: Modifier = Modifier) {
    Canvas(modifier.background(Color(0xFFE0E4EC)).semantics { contentDescription = "No item photo" }) {
        val stroke = size.minDimension * 0.075f
        drawLine(Color.Black, Offset.Zero, Offset(size.width, size.height), stroke, StrokeCap.Square)
        drawLine(Color.Black, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Square)
    }
}
