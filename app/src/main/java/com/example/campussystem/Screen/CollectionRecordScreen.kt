package com.example.campussystem.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.ViewModel.CollectionRecordUiState
import com.example.campussystem.ViewModel.CollectionRecordViewModel
import com.example.campussystem.ViewModel.ItemReportUiState
import com.example.campussystem.ViewModel.ItemReportViewModel

private val CollectionBackground = Color(0xFFE8EEFA)
private val CollectionText = Color(0xFF17233A)
private val CollectionBlue = Color(0xFF2878BB)
private val CollectionSuccess = Color(0xFF167347)
private val CollectionError = Color(0xFFB42318)

@Composable
fun AdminCollectionScreen(
    reportState: ItemReportUiState,
    reportVm: ItemReportViewModel,
    collectionState: CollectionRecordUiState,
    collectionVm: CollectionRecordViewModel,
    initialTab: Int = 0
) {
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab) } // 0 = New Record, 1 = History

    LaunchedEffect(Unit) {
        collectionVm.loadCollectionRecords()
    }

    DisposableEffect(Unit) {
        onDispose {
            collectionVm.clearFeedback()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CollectionBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            Text(
                "Collection Records",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = CollectionText
            )

            // Tab Selector: New Collection vs History
            @Suppress("DEPRECATION")
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.White,
                    contentColor = CollectionBlue,
                    indicator = { tabPositions ->
                        TabRowDefaults.Indicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = CollectionBlue
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            collectionVm.clearFeedback()
                        },
                        text = {
                            Text(
                                "New Collection",
                                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            collectionVm.clearFeedback()
                        },
                        text = {
                            Text(
                                "Collection History",
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    )
                }
            }

            collectionState.error?.let { err ->
                Surface(
                    color = Color(0xFFFDE8E8),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CollectionError),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(err, color = CollectionError, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
                }
            }

            collectionState.message?.let { msg ->
                Surface(
                    color = Color(0xFFE8F5E9),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CollectionSuccess),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, color = CollectionSuccess, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
                }
            }

            if (selectedTab == 0) {
                AdminNewCollectionScreen(
                    reportState = reportState,
                    reportVm = reportVm,
                    collectionState = collectionState,
                    collectionVm = collectionVm,
                    onSuccess = {
                        selectedTab = 1
                    }
                )
            } else {
                AdminCollectionHistoryScreen(
                    reportVm = reportVm,
                    collectionState = collectionState,
                    collectionVm = collectionVm
                )
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
