package com.nuvio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.painterResource

private val friendshipFrames by lazy {
    listOf(
        Res.drawable.friendship_01_inicio,
        Res.drawable.friendship_02_verde_0,
        Res.drawable.friendship_02_verde_1,
        Res.drawable.friendship_02_verde_2,
        Res.drawable.friendship_02_verde_3,
        Res.drawable.friendship_03_turquesa_0,
        Res.drawable.friendship_03_turquesa_1,
        Res.drawable.friendship_03_turquesa_2,
        Res.drawable.friendship_03_turquesa_3,
        Res.drawable.friendship_04_safira_0,
        Res.drawable.friendship_04_safira_1,
        Res.drawable.friendship_04_safira_2,
        Res.drawable.friendship_04_safira_3,
        Res.drawable.friendship_05_ametista_0,
        Res.drawable.friendship_05_ametista_1,
        Res.drawable.friendship_05_ametista_2,
        Res.drawable.friendship_05_ametista_3,
        Res.drawable.friendship_06_rubi
    )
}

// Preserve the starting frame and award Ruby only at the server cap.
internal fun friendshipFrameIndex(level: Int): Int = level.coerceIn(0, 20) * 17 / 20

@Composable
internal fun FriendshipAvatar(person: SocialPerson, friendship: FriendshipLevel, size: Dp, modifier: Modifier = Modifier) {
    val index = friendshipFrameIndex(friendship.level)
    val mask = remember(index) {
        GenericShape { bounds, _ ->
            val unit = bounds.width / 640f
            val x = if (index == 0) 319f else 320f
            val rx = if (index == 17) 184f else 172f
            val top = if (index == 17) 173f else 172f
            val bottom = when (index) {
                17 -> 199f
                in 13..16 -> 193f
                in 9..12 -> 192f
                else -> 172f
            }
            fun oval(r: Float) = Rect((x-rx)*unit, (320-r)*unit, (x+rx)*unit, (320+r)*unit)
            arcTo(oval(top), 180f, 180f, true)
            arcTo(oval(bottom), 0f, 180f, false)
            close()
        }
    }
    BoxWithConstraints(modifier.size(size).aspectRatio(1f), contentAlignment = Alignment.Center) {
        val canvas = minOf(maxWidth, maxHeight)
        Box(Modifier.size(canvas).clip(mask), contentAlignment = Alignment.Center) {
            val portrait = LocalDemoPortraits.current[person.name]
            if (portrait != null) {
                Image(portrait, null, Modifier.size(canvas * .63f),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            } else if (person.photo.isBlank()) {
                val initials = person.displayName.split(" ").filter(String::isNotBlank)
                    .take(2).joinToString("") { it.take(1).uppercase() }
                val base = when (index) {
                    17 -> Color(0xFF863848)
                    in 13..16 -> Color(0xFF674585)
                    in 9..12 -> Color(0xFF345590)
                    else -> Color(0xFF36616A)
                }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    listOf(base, Color(0xFF17151F)))), contentAlignment = Alignment.Center) {
                    Text(initials, color = Color.White, fontSize = with(LocalDensity.current) { (canvas * .16f).toSp() },
                        fontWeight = FontWeight.SemiBold)
                }
            } else SocialAvatar(person, canvas * .65f)
        }
        Image(painterResource(friendshipFrames[index]), null, Modifier.size(canvas))
    }
}

internal val LocalDemoPortraits = androidx.compose.runtime.staticCompositionLocalOf<Map<String, androidx.compose.ui.graphics.ImageBitmap>> { emptyMap() }
