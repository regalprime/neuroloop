package com.neuroloop.neuroloop.navigation.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.map.NavMapRenderer

/**
 * Hình Mi Band 9 (dây đeo + thân + màn hình) chứa đúng ảnh đang / sẽ hiện trên vòng tay,
 * để người dùng thấy trước mặt đồng hồ trông thế nào.
 */
@Composable
fun BandMockup(screen: Bitmap?, modifier: Modifier = Modifier, version: Int = 0) {
    BandMockup(modifier) {
        if (screen != null) {
            androidx.compose.runtime.key(version, screen) {
                Image(
                    bitmap = screen.asImageBitmap(),
                    contentDescription = "Màn hình Mi Band",
                    contentScale = ContentScale.FillBounds,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            CircularProgressIndicator(color = Color(0xFF8AB4F8))
        }
    }
}

/**
 * Hình Mi Band 9 với nội dung màn hình tuỳ ý (vùng màn hình tỉ lệ 192:490, nền đen).
 * [dimmed]: vòng tay không kết nối → viền nhạt đi.
 */
@Composable
fun BandMockup(modifier: Modifier = Modifier, dimmed: Boolean = false, screen: @Composable BoxScope.() -> Unit) {
    val strap = Brush.verticalGradient(listOf(Color(0xFF2A2C30), Color(0xFF16171A)))
    val metal = if (dimmed) {
        listOf(Color(0xFF3C3E42), Color(0xFF5F6267), Color(0xFF3C3E42))
    } else {
        listOf(Color(0xFF55585E), Color(0xFF8C9097), Color(0xFF55585E))
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // Dây trên
        Canvas(Modifier.fillMaxWidth(0.86f).height(28.dp)) {
            drawRoundRect(strap, topLeft = Offset(0f, 0f), size = Size(size.width, size.height + 20f), cornerRadius = CornerRadius(18f, 18f))
        }
        // Thân: viền kim loại + màn hình tỉ lệ 192:490
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(percent = 34))
                .background(Brush.horizontalGradient(metal))
                .padding(5.dp)
                .clip(RoundedCornerShape(percent = 32))
                .background(Color.Black)
                .padding(horizontal = 7.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(NavMapRenderer.Layout.BAND.width / NavMapRenderer.Layout.BAND.height.toFloat())
                    .clip(RoundedCornerShape(percent = 28))
                    .background(Color.Black)
                    .border(0.5.dp, Color(0xFF202124), RoundedCornerShape(percent = 28)),
                contentAlignment = Alignment.Center,
                content = screen,
            )
        }
        // Dây dưới
        Canvas(Modifier.fillMaxWidth(0.86f).height(28.dp)) {
            drawRoundRect(strap, topLeft = Offset(0f, -20f), size = Size(size.width, size.height + 20f), cornerRadius = CornerRadius(18f, 18f))
        }
    }
}
