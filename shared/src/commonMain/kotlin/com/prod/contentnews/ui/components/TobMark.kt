package com.prod.contentnews.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prod.contentnews.shared.generated.resources.Res
import com.prod.contentnews.shared.generated.resources.tob_mark
import org.jetbrains.compose.resources.painterResource

/** Official red TOB launcher mark — use for splash, welcome, and brand chrome. */
@Composable
fun TobMark(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    cornerRadius: Dp = 14.dp,
) {
    Image(
        painter = painterResource(Res.drawable.tob_mark),
        contentDescription = "TooBrief",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
    )
}
