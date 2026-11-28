package com.example.campussystem.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SearchText = Color(0xFF17233A)

@Composable
fun SearchItemsScreen() {
    val examples = listOf(
        "Black wallet" to "Library L2",
        "Student ID card" to "Cafeteria",
        "Car key" to "Block A",
        "Laptop charger" to "Lab 3"
    )

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFFE8EEFA))
            .statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Search Items", color = SearchText, fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().height(36.dp)
                .wrapContentHeight(Alignment.CenterVertically))
        Surface(
            modifier = Modifier.fillMaxWidth().height(42.dp),
            color = Color.White, shape = RoundedCornerShape(7.dp),
            border = BorderStroke(1.dp, Color(0xFFD6DDEA))
        ) {
            Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                Text("Keyword", color = Color(0xFF687386), fontSize = 16.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Category", "Location", "Date").forEach { filter ->
                Surface(shape = RoundedCornerShape(12.dp), color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFD6DDEA))) {
                    Text(filter, color = SearchText, fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
        examples.forEach { (name, location) ->
            Surface(modifier = Modifier.fillMaxWidth().height(70.dp),
                shape = RoundedCornerShape(10.dp), color = Color.White) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    MissingPhotoPlaceholder(Modifier.size(48.dp).clip(RoundedCornerShape(7.dp)))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(name, color = SearchText, fontSize = 16.sp)
                        Text(location, color = Color.Gray, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
