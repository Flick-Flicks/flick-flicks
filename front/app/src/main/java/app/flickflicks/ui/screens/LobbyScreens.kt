package app.flickflicks.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.flickflicks.data.CatalogOption
import app.flickflicks.data.Filters
import app.flickflicks.data.Night
import app.flickflicks.data.NightStatus
import app.flickflicks.data.ProfileState
import app.flickflicks.data.Usernames
import app.flickflicks.ui.AppViewModel
import app.flickflicks.ui.Screen
import app.flickflicks.ui.components.BackArrow
import app.flickflicks.ui.components.Dropdown
import app.flickflicks.ui.components.FormField
import app.flickflicks.ui.components.FriendChip
import app.flickflicks.ui.components.GradientText
import app.flickflicks.ui.components.InfoCard
import app.flickflicks.ui.components.InitialAvatar
import app.flickflicks.ui.components.PillButton
import app.flickflicks.ui.components.PillStyle
import app.flickflicks.ui.components.SearchIcon
import app.flickflicks.ui.components.SectionHeader
import app.flickflicks.ui.components.SystemBarIcons
import app.flickflicks.ui.components.TwoColumnGrid
import app.flickflicks.ui.theme.Flick
import app.flickflicks.ui.theme.FlickType
import com.google.firebase.functions.FirebaseFunctionsException.Code
import java.util.UUID

/** Cream page of the lobby screens, with an optional dark back arrow and safe-area padding. */
@Composable
fun CreamPage(onBack: (() -> Unit)?, scroll: Boolean = true, topBar: @Composable () -> Unit = {},
              content: @Composable ColumnScope.() -> Unit) {
    SystemBarIcons(dark = true)
    Column(Modifier.fillMaxSize().background(Flick.Cream).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) BackArrow(onBack, Flick.Ink)
            Spacer(Modifier.weight(1f))
            topBar()
        }
        Column(
            Modifier.fillMaxSize().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 24.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

fun statusLabel(night: Night, uid: String?) = buildString {
    append(when (night.status) {
        NightStatus.WAITING -> "Waiting room · ${night.members.size} in"
        NightStatus.VOTING -> "Voting" + if (night.round >= 2) " · round 2" else ""
        NightStatus.MATCHED -> "It's a match"
        NightStatus.FINISHED_NO_MATCH -> "No match yet"
        NightStatus.UNKNOWN -> "Movie night"
    })
    if (uid != null && night.isOwner(uid)) append(" · host")
}

/** "Landing" frame: LOBBY title, Create a lobby / Join a lobby, then the user's movie nights. */
@Composable
fun LandingScreen(vm: AppViewModel) {
    val nights by vm.nights.collectAsState()
    val invitations by vm.invitations.collectAsState()
    val profile by vm.profile.collectAsState()
    val uid by vm.uid.collectAsState()
    val username = (profile as? ProfileState.Ready)?.username.orEmpty()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        CreamPage(onBack = null, topBar = {
            Text("Friends", style = FlickType.Button, color = Flick.Brick,
                modifier = Modifier.clickable(role = Role.Button) { vm.navigate(Screen.Friends) }.padding(12.dp))
            Box(Modifier.padding(start = 4.dp, end = 10.dp).size(40.dp).background(Flick.Maroon, CircleShape)
                .clickable(role = Role.Button) { vm.navigate(Screen.Settings) }
                .semantics { contentDescription = "Settings" }, contentAlignment = Alignment.Center) {
                Text(username.firstOrNull()?.uppercase() ?: "", style = FlickType.BebasButton, color = Color.White)
            }
        }) {
            Spacer(Modifier.height(if (nights.isEmpty()) h * 0.25f else 24.dp))
            Column(Modifier.widthIn(max = 420.dp).padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("LOBBY", style = FlickType.Display, color = Flick.Brick, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("Create a group or join your friends.", style = FlickType.Body, color = Flick.Muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(32.dp))
                PillButton("Create a lobby", { vm.navigate(Screen.CreateNight) }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                PillButton(if (invitations.isEmpty()) "Join a lobby" else "Join a lobby (${invitations.size})",
                    { vm.navigate(Screen.Invitations()) }, Modifier.fillMaxWidth(), style = PillStyle.Outline)
                if (nights.isNotEmpty()) {
                    Spacer(Modifier.height(40.dp))
                    SectionHeader("Your movie nights")
                    Spacer(Modifier.height(16.dp))
                    nights.forEach { night ->
                        InfoCard(statusLabel(night, uid), night.name, Modifier.padding(bottom = 12.dp).testTag("night:${night.name}"),
                            onClick = { vm.navigate(Screen.Night(night.id)) })
                    }
                }
            }
        }
    }
}

/** "Group Creation" frame: name, category, mutual friends to invite, then CREATE A GROUP. */
@Composable
fun CreateNightScreen(vm: AppViewModel) {
    val connections by vm.connections.collectAsState()
    val friends = connections.filter { it.isFriend }
    var name by rememberSaveable { mutableStateOf("") }
    var genre by remember { mutableStateOf<CatalogOption?>(null) }
    val invited = remember { mutableStateListOf<String>() }
    val requestId = rememberSaveable { UUID.randomUUID().toString() }
    LaunchedEffect(Unit) { vm.loadGenres() }
    CreamPage(onBack = { vm.back() }) {
        GradientText("Create a group", FlickType.PageTitle, textAlign = TextAlign.Center)
        Spacer(Modifier.height(64.dp))
        val fieldWidth = Modifier.widthIn(max = 260.dp).fillMaxWidth()
        FormField(name, { name = it.take(60) }, "Group name", fieldWidth)
        Spacer(Modifier.height(25.dp))
        Dropdown("Category", genre, vm.genres, { it.name }, { genre = it }, fieldWidth, noneLabel = "Any category")
        Spacer(Modifier.height(64.dp))
        SectionHeader("Invite Friends", action = { SearchIcon({ vm.navigate(Screen.Friends) }) })
        Spacer(Modifier.height(26.dp))
        if (friends.isEmpty()) {
            Text("No friends yet. Tap the magnifier to find friends by username: you can invite someone once you follow each other.",
                style = FlickType.Small, color = Flick.Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp))
        } else {
            TwoColumnGrid(friends, Modifier.widthIn(max = 300.dp), rowGap = 22.dp) { friend, mod ->
                val selected = friend.username in invited
                FriendChip(friend.username, mod, selected = selected, onClick = {
                    if (selected) invited.remove(friend.username) else invited.add(friend.username)
                })
            }
        }
        Spacer(Modifier.height(48.dp))
        PillButton("Create a group", {
            val chosen = invited.toList()
            val category = genre
            vm.run(mapOf(Code.FAILED_PRECONDITION to "Choose a username before creating a movie night.")) {
                val id = vm.repo.createNight(name, requestId)
                val problems = mutableListOf<String>()
                if (category != null) runCatching { vm.repo.updateFilters(id, Filters(genres = listOf(category.id))) }
                    .onFailure { problems += "the category" }
                chosen.forEach { friend ->
                    runCatching { vm.repo.invite(id, friend) }.onSuccess { vm.markInvited(id, friend) }.onFailure { problems += friend }
                }
                vm.replace(Screen.Night(id))
                if (problems.isNotEmpty()) vm.message = "Could not set ${problems.joinToString()}. You can retry from the waiting room."
            }
        }, Modifier.fillMaxWidth().widthIn(max = 345.dp), style = PillStyle.Wine, enabled = name.isNotBlank(), loading = vm.busy)
    }
}

/** Find people by username, follow them and follow back. Two follows make a friendship. */
@Composable
fun FriendsScreen(vm: AppViewModel) {
    val connections by vm.connections.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var result by remember { mutableStateOf<app.flickflicks.data.SearchResult?>(null) }
    fun search() {
        val name = query.trim()
        if (!Usernames.isValid(name)) { vm.message = "Usernames have 3 to 24 letters, digits or underscores."; return }
        vm.run(mapOf(Code.NOT_FOUND to "Nobody uses the username \"$name\".")) { result = vm.repo.searchUser(name) }
    }
    CreamPage(onBack = { vm.back() }) {
        GradientText("Friends", FlickType.PageTitle, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        FormField(query, { query = it; result = null }, "Search a username", Modifier.widthIn(max = 345.dp).fillMaxWidth(),
            onDone = ::search, trailing = { SearchIcon(::search) })
        result?.let { found ->
            Spacer(Modifier.height(16.dp))
            PersonRow(found.username, when {
                found.isSelf -> "That's you"
                found.following && found.followsYou -> "Friends"
                found.following -> "Waiting for them to follow you back"
                found.followsYou -> "Follows you"
                else -> null
            }, action = if (found.isSelf) null else if (found.following) "Unfollow" else if (found.followsYou) "Follow back" else "Follow",
                primary = !found.following) {
                vm.follow(found.username, !found.following) { result = found.copy(following = !found.following) }
            }
        }
        val requests = connections.filter { it.followsYou && !it.following }
        val friends = connections.filter { it.isFriend }
        val pending = connections.filter { it.following && !it.followsYou }
        if (requests.isNotEmpty()) {
            Spacer(Modifier.height(32.dp)); SectionHeader("Friend requests"); Spacer(Modifier.height(12.dp))
            requests.forEach { PersonRow(it.username, "Follows you", "Follow back", primary = true) { vm.follow(it.username, true) } }
        }
        Spacer(Modifier.height(32.dp)); SectionHeader("Your friends"); Spacer(Modifier.height(12.dp))
        if (friends.isEmpty()) Text("Friends appear here once you follow each other.", style = FlickType.Small, color = Flick.Muted)
        friends.forEach { PersonRow(it.username, "Friends", "Unfollow", primary = false) { vm.follow(it.username, false) } }
        if (pending.isNotEmpty()) {
            Spacer(Modifier.height(32.dp)); SectionHeader("Waiting for them"); Spacer(Modifier.height(12.dp))
            pending.forEach { PersonRow(it.username, "You follow them", "Unfollow", primary = false) { vm.follow(it.username, false) } }
        }
    }
}

@Composable
private fun PersonRow(name: String, note: String?, action: String?, primary: Boolean, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).widthIn(max = 420.dp), verticalAlignment = Alignment.CenterVertically) {
        FriendChip(name, Modifier.weight(1f), note = note)
        if (action != null) {
            Spacer(Modifier.size(12.dp))
            PillButton(action, onAction, Modifier.widthIn(min = 112.dp), style = if (primary) PillStyle.Filled else PillStyle.Outline,
                height = 42.dp)
        }
    }
}

/** "Join Group / Lobby" frame: YOU'RE INVITED, who invited you, the lobby card, Join lobby / Decline. */
@Composable
fun InvitationsScreen(vm: AppViewModel, focusId: String?) {
    val invitations by vm.invitations.collectAsState()
    val current = invitations.firstOrNull { it.id == focusId } ?: invitations.firstOrNull()
    CreamPage(onBack = { vm.back() }) {
        Spacer(Modifier.height(96.dp))
        Column(Modifier.widthIn(max = 420.dp).padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (current == null) {
                Text("NO INVITATION", style = FlickType.Display, color = Flick.Brick, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("When a friend invites you to a movie night, it shows up here.", style = FlickType.Body,
                    color = Flick.Muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                PillButton("Find friends", { vm.navigate(Screen.Friends) }, Modifier.fillMaxWidth(), style = PillStyle.Outline)
            } else {
                Text("YOU’RE INVITED", style = FlickType.Display, color = Flick.Brick, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("${current.senderUsername} invited you.", style = FlickType.Body, color = Flick.Muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                InfoCard("Lobby", current.groupName)
                Spacer(Modifier.height(24.dp))
                PillButton("Join lobby", { vm.respond(current, true) }, Modifier.fillMaxWidth(), loading = vm.busy)
                Spacer(Modifier.height(12.dp))
                PillButton("Decline", { vm.respond(current, false) }, Modifier.fillMaxWidth(), style = PillStyle.Outline, enabled = !vm.busy)
                if (invitations.size > 1) {
                    Spacer(Modifier.height(20.dp))
                    Text("${invitations.size - 1} more invitation${if (invitations.size > 2) "s" else ""} after this one.",
                        style = FlickType.Small, color = Flick.Muted)
                }
            }
        }
    }
}

/** Members of a night, named from the user's own connections when possible. */
fun memberName(uid: String, me: String?, myName: String, connections: List<app.flickflicks.data.Connection>) =
    if (uid == me) "$myName (you)" else connections.firstOrNull { it.uid == uid }?.username ?: "Guest"
