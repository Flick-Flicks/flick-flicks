package app.flickflicks.ui.swipe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Movie
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import kotlin.math.roundToInt

@Composable
fun FilmPoster(movie: Movie, modifier: Modifier = Modifier, announce: Boolean = true) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier
            .clearAndSetSemantics {
                if (announce) contentDescription = listOf(movie.title, movie.overview)
                    .filter(String::isNotBlank).joinToString(". ")
            }
            .clip(shape)
            .background(Color(0xFF221718))
            .border(2.dp, FlickColors.Black, shape),
    ) {
        val url = movie.posterUrl
        if (url != null) {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            ) {
                when (painter.state) {
                    is AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
                    else -> PosterWithoutRemoteArtwork(movie)
                }
            }
        } else {
            PosterWithoutRemoteArtwork(movie)
        }
    }
}

@Composable
private fun PosterWithoutRemoteArtwork(movie: Movie) {
    Box(Modifier.fillMaxSize()) {
        if (movie.isDemo && movie.movieId in 1L..4L) {
            FixtureArtwork(movie.movieId.toInt() - 1, Modifier.matchParentSize())
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xDE140D0D))),
            ),
        )
        Text(
            text = movie.title.uppercase(java.util.Locale.ROOT),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(22.dp),
            color = FlickColors.White,
            fontFamily = FlickType.Display,
            fontSize = 34.sp,
            lineHeight = 35.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FixtureArtwork(index: Int, modifier: Modifier) {
    val sheet = ImageBitmap.imageResource(R.drawable.demo_posters)
    val cell = IntSize(sheet.width / 2, sheet.height / 2)
    Canvas(modifier) {
        val destination = IntSize(size.width.roundToInt(), size.height.roundToInt())
        if (destination.width == 0 || destination.height == 0) return@Canvas
        drawImage(
            image = sheet,
            srcOffset = IntOffset(index % 2 * cell.width, index / 2 * cell.height),
            srcSize = cell,
            dstSize = destination,
        )
    }
}
