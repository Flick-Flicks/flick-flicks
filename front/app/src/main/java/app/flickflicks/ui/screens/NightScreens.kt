package app.flickflicks.ui.screens

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import app.flickflicks.R
import app.flickflicks.data.Availability
import app.flickflicks.data.CatalogOption
import app.flickflicks.data.Filters
import app.flickflicks.data.Movie
import app.flickflicks.data.Night
import app.flickflicks.data.NightStatus
import app.flickflicks.data.ProfileState
import app.flickflicks.data.userMessage
import app.flickflicks.ui.AppViewModel
import app.flickflicks.ui.Screen
import app.flickflicks.ui.components.BackArrow
import app.flickflicks.ui.components.Dropdown
import app.flickflicks.ui.components.FlickDialog
import app.flickflicks.ui.components.FormField
import app.flickflicks.ui.components.FriendChip
import app.flickflicks.ui.components.PillButton
import app.flickflicks.ui.components.PillStyle
import app.flickflicks.ui.components.SectionHeader
import app.flickflicks.ui.components.SystemBarIcons
import app.flickflicks.ui.components.TwoColumnGrid
import app.flickflicks.ui.theme.Flick
import app.flickflicks.ui.theme.FlickType
import coil.compose.SubcomposeAsyncImage
import com.google.firebase.functions.FirebaseFunctionsException.Code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlin.math.abs

private sealed interface Loaded<out T> {
    data object Loading : Loaded<Nothing>
    data class Value<T>(val value: T) : Loaded<T>
}

/** One movie night: the screen follows the status written by the backend. */
@Composable
fun NightScreen(vm: AppViewModel, id: String) {
    val state by produceState<Loaded<Night?>>(Loaded.Loading, id) {
        vm.repo.night(id).catch { vm.message = it.userMessage(); emit(null) }.collect { value = Loaded.Value(it) }
    }
    when (val s = state) {
        Loaded.Loading -> MaroonPage(onBack = { vm.back() }) { Spinner() }
        is Loaded.Value -> {
            val night = s.value
            when (night?.status) {
                null -> CreamPage(onBack = { vm.back() }) {
                    Spacer(Modifier.height(140.dp))
                    Text("GONE", style = FlickType.Display, color = Flick.Brick)
                    Text("This movie night was cancelled or you are not part of it.", style = FlickType.Body,
                        color = Flick.Muted, textAlign = TextAlign.Center)
                }
                NightStatus.WAITING, NightStatus.UNKNOWN -> WaitingRoom(vm, night)
                NightStatus.VOTING -> SwipeScreen(vm, night)
                NightStatus.MATCHED -> MatchScreen(vm, night)
                NightStatus.FINISHED_NO_MATCH -> NoMatchScreen(vm, night)
            }
        }
    }
}

@Composable
private fun Spinner(color: Color = Color.White) =
    Box(Modifier.fillMaxWidth().padding(top = 160.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = color, strokeWidth = 2.dp)
    }

/** Dark maroon page of the "Swipe" and "choose movie" frames. */
@Composable
private fun MaroonPage(onBack: (() -> Unit)?, trailing: @Composable () -> Unit = {}, scroll: Boolean = true,
                       content: @Composable ColumnScope.() -> Unit) {
    SystemBarIcons(dark = false)
    Column(Modifier.fillMaxSize().background(Flick.Maroon).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) BackArrow(onBack, Color.White)
            Spacer(Modifier.weight(1f))
            trailing()
        }
        Column(
            Modifier.fillMaxSize().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 24.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, content = content,
        )
    }
}

private fun genreName(genres: List<CatalogOption>, filters: Filters) =
    filters.genres.mapNotNull { id -> genres.firstOrNull { it.id == id }?.name }.joinToString().ifEmpty { "Any category" }

// ---------------------------------------------------------------- Waiting room

@Composable
private fun WaitingRoom(vm: AppViewModel, night: Night) {
    val uid by vm.uid.collectAsState()
    val profile by vm.profile.collectAsState()
    val connections by vm.connections.collectAsState()
    val myName = (profile as? ProfileState.Ready)?.username.orEmpty()
    val owner = uid?.let(night::isOwner) == true
    val invitedNow = vm.invitedByNight[night.id].orEmpty()
    var renaming by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.loadGenres() }

    CreamPage(onBack = { vm.back() }) {
        Text(night.name.uppercase(), style = FlickType.Display, color = Flick.Brick, textAlign = TextAlign.Center,
            modifier = Modifier.testTag("nightTitle"))
        Spacer(Modifier.height(8.dp))
        Text(if (owner) "Invite your friends, then start the vote." else "Waiting for the host to start the vote.",
            style = FlickType.Body, color = Flick.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))

        val fieldWidth = Modifier.widthIn(max = 260.dp).fillMaxWidth()
        if (owner) {
            val selected = vm.genres.firstOrNull { it.id == night.filters.genres.singleOrNull() }
            Dropdown("Category", selected, vm.genres, { it.name }, { choice ->
                vm.run(mapOf(Code.FAILED_PRECONDITION to "The vote has already started.")) {
                    vm.repo.updateFilters(night.id, night.filters.copy(genres = listOfNotNull(choice?.id)))
                }
            }, fieldWidth, noneLabel = "Any category", enabled = !vm.busy)
        } else {
            Text("Category: ${genreName(vm.genres, night.filters)}", style = FlickType.Small, color = Flick.Muted)
        }

        Spacer(Modifier.height(40.dp))
        SectionHeader("Players (${night.members.size})")
        Spacer(Modifier.height(20.dp))
        TwoColumnGrid(night.members.map { memberName(it, uid, myName, connections) }, Modifier.widthIn(max = 300.dp)) { name, mod ->
            FriendChip(name, mod)
        }

        if (owner) {
            val candidates = connections.filter { it.isFriend && it.uid !in night.members }
            Spacer(Modifier.height(40.dp))
            SectionHeader("Invite Friends", action = {
                app.flickflicks.ui.components.SearchIcon({ vm.navigate(Screen.Friends) })
            })
            Spacer(Modifier.height(20.dp))
            if (candidates.isEmpty()) Text("All your friends are here or invited. Tap the magnifier to add more friends.",
                style = FlickType.Small, color = Flick.Muted, textAlign = TextAlign.Center)
            TwoColumnGrid(candidates, Modifier.widthIn(max = 300.dp)) { friend, mod ->
                val invited = friend.username in invitedNow
                FriendChip(friend.username, mod, selected = invited, note = if (invited) "Invited" else "Tap to invite", onClick = {
                    if (!invited) vm.run(mapOf(Code.PERMISSION_DENIED to "You can only invite friends who follow you back.")) {
                        vm.repo.invite(night.id, friend.username)
                        vm.markInvited(night.id, friend.username)
                    }
                })
            }
            Spacer(Modifier.height(40.dp))
            PillButton("Start the vote", {
                vm.run(mapOf(Code.FAILED_PRECONDITION to
                    if (night.members.size < 2) "At least two players are needed." else "No movie matches this category. Choose another one.")) {
                    vm.repo.startVoting(night.id)
                }
            }, Modifier.fillMaxWidth().widthIn(max = 345.dp), enabled = night.members.size >= 2, loading = vm.busy)
            if (night.members.size < 2) {
                Spacer(Modifier.height(8.dp))
                Text("Friends join when they accept your invitation. You need at least two players.",
                    style = FlickType.Small, color = Flick.Muted, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(12.dp))
            PillButton("Rename", { renaming = true }, Modifier.fillMaxWidth().widthIn(max = 345.dp), style = PillStyle.Outline,
                enabled = !vm.busy)
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { cancelling = true }, enabled = !vm.busy) {
                Text("Cancel this movie night", style = FlickType.Button, color = Flick.Brick)
            }
        }
    }

    if (renaming) {
        var name by rememberSaveable { mutableStateOf(night.name) }
        FlickDialog("Rename", onDismiss = { renaming = false }, confirm = "Save", confirmEnabled = name.isNotBlank(), onConfirm = {
            renaming = false
            vm.run { vm.repo.renameNight(night.id, name) }
        }) { FormField(name, { name = it.take(60) }, "Group name", Modifier.fillMaxWidth()) }
    }
    if (cancelling) {
        FlickDialog("Cancel this night?", onDismiss = { cancelling = false }, confirm = "Cancel night", dismiss = "Keep it",
            onConfirm = {
                cancelling = false
                vm.run { vm.repo.deleteNight(night.id); vm.back() }
            }) { Text("Pending invitations will expire for everyone.", style = FlickType.Body, color = Flick.Muted) }
    }
}

// ---------------------------------------------------------------- Swipe

/** Poster card: 325 x 478, radius 15, 2 dp black border. Without a poster it shows the title on a gradient. */
@Composable
fun PosterCard(movie: Movie, modifier: Modifier = Modifier, showDetails: Boolean = false) {
    val shape = RoundedCornerShape(15.dp)
    Box(modifier.aspectRatio(325f / 478f).clip(shape).background(Flick.ButtonGradient, shape).border(2.dp, Color.Black, shape)) {
        val fallback = @Composable {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.logo_film), null, Modifier.size(52.dp))
                Spacer(Modifier.height(14.dp))
                Text(movie.title.uppercase(), style = FlickType.AuthTitle, color = Color.White, textAlign = TextAlign.Center)
                if (movie.overview.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(movie.overview, style = FlickType.Small, color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center,
                        maxLines = 6, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val url = movie.posterUrl
        if (url == null) fallback()
        else SubcomposeAsyncImage(url, movie.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            loading = { Spinner() }, error = { fallback() })
        if (showDetails && url != null) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                    .padding(start = 18.dp, end = 18.dp, top = 48.dp, bottom = 18.dp),
            ) {
                Text(movie.title.uppercase(), style = FlickType.Brand, color = Color.White)
                if (movie.overview.isNotBlank()) Text(movie.overview, style = FlickType.Small, color = Color.White.copy(alpha = 0.9f),
                    maxLines = 6, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SwipeScreen(vm: AppViewModel, night: Night) {
    val uid by vm.uid.collectAsState()
    val me = uid ?: return
    val votes by produceState<Set<Long>?>(null, night.id, night.round, me) {
        vm.repo.myVotes(night.id, me, night.round).catch { vm.message = it.userMessage(); emit(emptySet()) }.collect { value = it }
    }
    val sent = remember(night.id, night.round) { mutableStateListOf<Long>() }
    val seen = votes?.plus(sent) ?: run { MaroonPage(onBack = { vm.back() }) { Spinner() }; return }
    val remaining = night.movies.filter { it.movieId !in seen }
    if (remaining.isEmpty()) { WaitingForFriends(vm, night); return }

    val scope = rememberCoroutineScope()
    var voting by remember { mutableStateOf(false) }
    val movie = remaining.first()
    val offset = remember(movie.movieId) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var details by remember(movie.movieId) { mutableStateOf(false) }
    val widthPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    fun submit(like: Boolean) {
        if (voting) return
        voting = true
        scope.launch {
            try {
                offset.animateTo(Offset(if (like) widthPx * 1.4f else -widthPx * 1.4f, offset.value.y), tween(220))
                vm.repo.vote(night.id, movie.movieId, like)
                sent += movie.movieId
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                vm.message = e.userMessage(mapOf(Code.FAILED_PRECONDITION to "The vote is closed."))
                offset.animateTo(Offset.Zero)
            } finally { voting = false }
        }
    }
    val position = night.movies.size - remaining.size + 1
    MaroonPage(onBack = { vm.back() }, scroll = false, trailing = {
        Text("${if (night.round >= 2) "Round 2 · " else ""}$position / ${night.movies.size}", style = FlickType.Button,
            color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(end = 16.dp))
    }) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val cardWidth = minOf(maxWidth - 20.dp, (maxHeight - 72.dp) * (325f / 478f), 360.dp)
            // Cards waiting behind, slightly tilted and peeking out at the top, as in the "Swipe" frame.
            remaining.getOrNull(2)?.let {
                PosterCard(it, Modifier.width(cardWidth).graphicsLayer {
                    scaleX = 0.84f; scaleY = 0.84f; translationY = -60.dp.toPx(); rotationZ = 3f })
            }
            remaining.getOrNull(1)?.let {
                PosterCard(it, Modifier.width(cardWidth).graphicsLayer {
                    scaleX = 0.92f; scaleY = 0.92f; translationY = -34.dp.toPx(); rotationZ = -2.5f })
            }
            PosterCard(movie, showDetails = details, modifier = Modifier.width(cardWidth)
                .graphicsLayer {
                    translationX = offset.value.x; translationY = offset.value.y + 24.dp.toPx()
                    rotationZ = offset.value.x / widthPx * 14f
                }
                .testTag("movieCard")
                .semantics { contentDescription = movie.title }
                .clickable(role = Role.Button) { details = !details }
                .pointerInput(movie.movieId) {
                    detectDragGestures(
                        onDragEnd = {
                            val x = offset.value.x
                            if (abs(x) > 110.dp.toPx()) submit(x > 0) else scope.launch { offset.animateTo(Offset.Zero) }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(Offset.Zero) } },
                    ) { change, amount ->
                        change.consume()
                        if (!voting) scope.launch { offset.snapTo(offset.value + amount) }
                    }
                })
            // Like / pass stamp while the card is dragged.
            val drag = offset.value.x / (widthPx / 3)
            if (abs(drag) > 0.15f) {
                Text(if (drag > 0) "LIKE" else "PASS", style = FlickType.Display, color = if (drag > 0) Flick.Like else Color.White,
                    modifier = Modifier.align(Alignment.TopCenter).graphicsLayer { alpha = minOf(1f, abs(drag)) })
            }
        }
        Spacer(Modifier.height(28.dp))
        VoteButtons(enabled = !voting, onPass = { submit(false) }, onLike = { submit(true) })
        Spacer(Modifier.height(32.dp))
    }
}

/** The two round buttons of the "Swipe" frame: white to pass, pink to like (74 dp, 4 dp black ring). */
@Composable
private fun VoteButtons(enabled: Boolean, onPass: () -> Unit, onLike: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(52.dp)) {
        RoundVote(Color.White, "Pass", enabled, onPass) { c ->
            val s = size.width * 0.3f
            drawLine(c, Offset(center.x - s, center.y - s), Offset(center.x + s, center.y + s), 4.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(center.x + s, center.y - s), Offset(center.x - s, center.y + s), 4.dp.toPx(), StrokeCap.Round)
        }
        RoundVote(Flick.Like, "Like", enabled, onLike) { c ->
            val w = size.width; val h = size.height
            val heart = Path().apply {
                moveTo(w / 2, h * 0.95f)
                cubicTo(w * -0.25f, h * 0.45f, w * 0.1f, h * -0.12f, w / 2, h * 0.2f)
                cubicTo(w * 0.9f, h * -0.12f, w * 1.25f, h * 0.45f, w / 2, h * 0.95f)
                close()
            }
            drawPath(heart, c, style = Stroke(3.5.dp.toPx()))
        }
    }
}

@Composable
private fun RoundVote(fill: Color, label: String, enabled: Boolean, onClick: () -> Unit,
                      icon: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit) {
    Box(
        Modifier.size(74.dp).clip(CircleShape).background(fill, CircleShape).border(4.dp, Color.Black, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Canvas(Modifier.size(30.dp)) { icon(Color.Black) } }
}

@Composable
private fun WaitingForFriends(vm: AppViewModel, night: Night) {
    MaroonPage(onBack = { vm.back() }) {
        Spacer(Modifier.height(120.dp))
        Text("WAITING FOR YOUR FRIENDS", style = FlickType.Display, color = Color.White, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text("Your votes are in. The match shows up as soon as everyone has voted.", style = FlickType.Body,
            color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
        val expected = night.movies.size.toFloat() * night.members.size
        if (expected > 0) {
            Spacer(Modifier.height(32.dp))
            LinearProgressIndicator(progress = { (night.totalVotes / expected).coerceIn(0f, 1f) },
                Modifier.widthIn(max = 280.dp).fillMaxWidth().height(6.dp).clip(CircleShape),
                color = Color.White, trackColor = Color.White.copy(alpha = 0.25f), drawStopIndicator = {})
            Spacer(Modifier.height(8.dp))
            Text("${night.totalVotes} of ${expected.toInt()} votes", style = FlickType.Small, color = Color.White.copy(alpha = 0.7f))
        }
    }
}

// ---------------------------------------------------------------- Results

/** "choose movie" frame: the winning poster on maroon, then where to watch it. */
@Composable
private fun MatchScreen(vm: AppViewModel, night: Night) {
    val movie = night.matchedMovie
    var attempt by remember { mutableStateOf(0) }
    val availability by produceState<Result<Availability>?>(null, night.id, attempt) {
        value = runCatching { vm.repo.availability(night.id) }
    }
    val context = LocalContext.current
    MaroonPage(onBack = { vm.back() }) {
        if (movie != null) PosterCard(movie, Modifier.widthIn(max = 325.dp).fillMaxWidth().padding(horizontal = 10.dp))
        Spacer(Modifier.height(28.dp))
        Text("TONIGHT'S MOVIE", style = FlickType.Label, color = Color.White.copy(alpha = 0.7f))
        Text((movie?.title ?: "Your match").uppercase(), style = FlickType.AuthTitle, color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.testTag("matchTitle"))
        if (movie?.posterUrl != null && movie.overview.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(movie.overview, style = FlickType.Small, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(28.dp))
        Text("WHERE TO WATCH", style = FlickType.BebasButton, color = Color.White)
        Spacer(Modifier.height(12.dp))
        when (val a = availability) {
            null -> CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            else -> a.fold(onSuccess = { offers ->
                if (offers.providers.isEmpty()) Text("No offer listed in ${offers.region} for now.", style = FlickType.Small,
                    color = Color.White.copy(alpha = 0.85f))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    offers.providers.forEach { p ->
                        Column(Modifier.background(Color.White, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(p.name, style = FlickType.Chip, color = Flick.Maroon)
                            Text(p.typeLabel, style = FlickType.BrawlerTiny, color = Flick.Muted)
                        }
                    }
                }
                offers.attribution?.let {
                    Spacer(Modifier.height(10.dp))
                    Text("Offers in ${offers.region} · source: $it", style = FlickType.BrawlerTiny, color = Color.White.copy(alpha = 0.7f))
                }
                offers.link?.let { link ->
                    Spacer(Modifier.height(20.dp))
                    PillButton("See all offers", { context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri())) },
                        Modifier.widthIn(max = 246.dp).fillMaxWidth(), style = PillStyle.WhiteOutline, height = 41.dp)
                }
            }, onFailure = { error ->
                Text(error.userMessage(), style = FlickType.Small, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                PillButton("Retry", { attempt++ }, Modifier.widthIn(max = 246.dp).fillMaxWidth(), style = PillStyle.WhiteOutline, height = 41.dp)
            })
        }
        Spacer(Modifier.height(24.dp))
        PillButton("Back to lobby", { vm.back() }, Modifier.widthIn(max = 246.dp).fillMaxWidth(), style = PillStyle.White, height = 40.dp)
    }
}

@Composable
private fun NoMatchScreen(vm: AppViewModel, night: Night) {
    val uid by vm.uid.collectAsState()
    val owner = uid?.let(night::isOwner) == true
    val canRetry = night.round < 2
    var genre by remember(night.id) { mutableStateOf<CatalogOption?>(null) }
    var touched by remember(night.id) { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.loadGenres() }
    MaroonPage(onBack = { vm.back() }) {
        Spacer(Modifier.height(96.dp))
        Text("NO MATCH THIS TIME", style = FlickType.Display, color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.testTag("noMatch"))
        Spacer(Modifier.height(12.dp))
        Text(when {
            !canRetry -> "Even after two rounds, nobody agreed. Create a new movie night with other filters."
            owner -> "Nobody liked the same movie. Start a second round with new movies, and change the category if you want."
            else -> "Nobody liked the same movie. The host can start a second round with new movies."
        }, style = FlickType.Body, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        if (canRetry && owner) {
            Dropdown("Same category", genre, vm.genres, { it.name }, { genre = it; touched = true },
                Modifier.widthIn(max = 260.dp).fillMaxWidth(), noneLabel = "Any category")
            Spacer(Modifier.height(24.dp))
            PillButton("Start round 2", {
                val filters = if (touched) night.filters.copy(genres = listOfNotNull(genre?.id)) else null
                vm.run(mapOf(Code.FAILED_PRECONDITION to "No new movie matches. Choose another category.")) {
                    vm.repo.startNextRound(night.id, filters)
                }
            }, Modifier.widthIn(max = 246.dp).fillMaxWidth(), style = PillStyle.White, height = 40.dp, loading = vm.busy)
        } else {
            PillButton("Back to lobby", { vm.back() }, Modifier.widthIn(max = 246.dp).fillMaxWidth(), style = PillStyle.White, height = 40.dp)
        }
    }
}

