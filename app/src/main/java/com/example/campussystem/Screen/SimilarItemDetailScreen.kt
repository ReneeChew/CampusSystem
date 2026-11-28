package com.example.campussystem.Screen

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.ItemReport

private val SimilarBackground = Color(0xFFE8EEFA)
private val SimilarText = Color(0xFF17233A)
private val SimilarBlue = Color(0xFF2878BB)

@Composable
fun SimilarItemDetailScreen(report: ItemReport, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val image = remember(report.photo) {
        report.photo?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    Column(
        modifier = Modifier.fillMaxSize().background(SimilarBackground)
            .statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BackPageHeader("Item Details", onBack)
        if (image != null) {
            Image(
                bitmap = image, contentDescription = "Similar found item photo",
                modifier = Modifier.fillMaxWidth().aspectRatio(1.5f)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            MissingPhotoPlaceholder(
                Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(8.dp))
            )
        }
        Text(report.itemName, color = SimilarText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Card(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SimilarDetailField("Location", report.location)
                SimilarDetailField("Date found", report.happenedOn)
                SimilarDetailField("Description", report.description.ifBlank { "No description" })
            }
        }
        DisplayOnlyAction("Save item")
        DisplayOnlyAction("Schedule collection")
    }
}

@Composable
private fun SimilarDetailField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = SimilarText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = SimilarText, fontSize = 14.sp)
    }
}

@Composable
private fun DisplayOnlyAction(label: String) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(10.dp), color = Color.White,
        border = BorderStroke(1.dp, SimilarBlue)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = SimilarBlue, fontSize = 16.sp)
        }
    }
}
