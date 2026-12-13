package app.flickflicks.ui.swipe

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.flickflicks.R
import app.flickflicks.model.SwipeChoice
import app.flickflicks.ui.theme.FlickColors

@Composable
internal fun VoteControls(
    enabled: Boolean,
    pending: SwipeChoice?,
    onDecide: (SwipeChoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(48.dp)) {
        for (choice in listOf(SwipeChoice.PASS, SwipeChoice.LIKE)) {
            val like = choice == SwipeChoice.LIKE
            val label = stringResource(if (like) R.string.swipe_like else R.string.swipe_pass)
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val focused by interaction.collectIsFocusedAsState()
            val scale by animateFloatAsState(if (pressed) .91f else 1f, tween(110), label = "Vote button press")
            val iconScale by animateFloatAsState(
                if (focused || pending == choice) 1.12f else 1f,
                tween(120), label = "Vote icon emphasis",
            )
            Box(
                Modifier.size(74.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = if (enabled || pending == choice) 1f else .55f
                    }
                    .clip(CircleShape)
                    .background(if (like) FlickColors.SwipePink else FlickColors.White)
                    .border(4.dp, FlickColors.Black, CircleShape)
                    .clickable(enabled = enabled, role = Role.Button, interactionSource = interaction) { onDecide(choice) }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (like) R.drawable.ic_vote_like else R.drawable.ic_vote_pass),
                    contentDescription = null, tint = FlickColors.Ink,
                    modifier = Modifier.size(32.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                )
            }
        }
    }
}
