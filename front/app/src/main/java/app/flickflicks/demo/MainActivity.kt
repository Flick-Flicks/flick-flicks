package app.flickflicks.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = FlickRepository.demo(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFBC87), surface = Color(0xFF1D191A))) {
                Surface(modifier = Modifier.fillMaxSize()) { FlickApp(repo) }
            }
        }
    }
}

@Composable
private fun FlickApp(repo: FlickRepository) {
    var uid by remember { mutableStateOf(repo.auth.currentUser?.uid) }
    DisposableEffect(repo) {
        val sub = FirebaseAuth.AuthStateListener { uid = it.currentUser?.uid }
        repo.auth.addAuthStateListener(sub)
        onDispose { repo.auth.removeAuthStateListener(sub) }
    }
    val prefs = LocalContext.current.getSharedPreferences("soirees", 0)
    key(uid) {
        var open by remember { mutableStateOf(uid?.let { prefs.getString(it, null) }) }
        fun select(id: String?) {
            uid?.let { prefs.edit().putString(it, id).apply() }
            open = id
        }
        var message by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val run: (suspend () -> Unit) -> Unit = { action ->
            if (!busy) {
                busy = true
                message = null
                scope.launch {
                    try { action() }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { message = e.localizedMessage ?: "Opération impossible. Réessaie." }
                    finally { busy = false }
                }
            }
        }
        BackHandler(open != null) { select(null); message = null }
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Flick-Flicks", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            val user = uid
            val id = open
            when {
                user == null -> Login(repo, busy, run)
                id == null -> {
                    Home(repo, user, busy, run, ::select) { message = it }
                    TextButton(onClick = { repo.logout() }, enabled = !busy) { Text("Se déconnecter") }
                }
                else -> key(id) {
                    Room(repo, id, user, busy, run, { select(null) }) { message = it }
                    TextButton(onClick = { select(null); message = null }, enabled = !busy) { Text("Mes soirées") }
                }
            }
        }
    }
}

@Composable
private fun Login(repo: FlickRepository, busy: Boolean, run: (suspend () -> Unit) -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Text("Ta séance commence ici", style = MaterialTheme.typography.headlineMedium)
    OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Adresse e-mail") },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
    OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Mot de passe") },
        singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
    Button(onClick = { run { repo.login(email, password) } }, enabled = !busy && email.isNotBlank() && password.isNotEmpty()) { Text("Se connecter") }
    OutlinedButton(onClick = { run { repo.register(email, password) } }, enabled = !busy && email.isNotBlank() && password.length >= 6) { Text("Créer mon compte") }
    if (password.isNotEmpty() && password.length < 6) Text("Pour créer un compte, utilise au moins 6 caractères.")
}

@Composable
private fun Home(repo: FlickRepository, uid: String, busy: Boolean, run: (suspend () -> Unit) -> Unit, select: (String?) -> Unit, error: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var requestId by rememberSaveable(name) { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    val groups = remember(uid) { repo.myGroups(uid).catch { error(it.localizedMessage.orEmpty()) } }.collectAsState(initial = emptyList())
    Text("Mes soirées", style = MaterialTheme.typography.headlineMedium)
    groups.value.forEach { group -> OutlinedButton(onClick = { select(group.id) }) { Text(group.name) } }
    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nom de la nouvelle soirée") }, singleLine = true)
    Button(onClick = { run { select(repo.create(name, requestId)) } }, enabled = !busy && name.isNotBlank()) { Text("Créer la soirée") }
    HorizontalDivider()
    OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), label = { Text("Code d’invitation") }, singleLine = true)
    OutlinedButton(onClick = { run { select(repo.join(code)) } }, enabled = !busy && code.isNotBlank()) { Text("Rejoindre") }
}

@Composable
private fun Room(repo: FlickRepository, id: String, uid: String, busy: Boolean, run: (suspend () -> Unit) -> Unit, back: () -> Unit, error: (String) -> Unit) {
    val group by remember(id) { repo.group(id).catch { error(it.localizedMessage.orEmpty()) } }.collectAsState(initial = null)
    val g = group ?: return
    Text(g.name, style = MaterialTheme.typography.headlineMedium)
    when (g.status) {
        "WAITING" -> {
            Text("Code d’invitation", style = MaterialTheme.typography.labelLarge)
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(g.inviteCode, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text("Participants dans la soirée : " + g.members.size)
            if (uid == g.ownerUid) {
                Button(onClick = { run { repo.start(id) } }, enabled = !busy && g.members.size >= 2) { Text("Commencer le vote") }
                if (g.members.size < 2) Text("Partage le code avec un ami pour commencer.")
                var newName by rememberSaveable(g.name) { mutableStateOf(g.name) }
                OutlinedTextField(newName, { newName = it }, Modifier.fillMaxWidth(), label = { Text("Nom de la soirée") }, singleLine = true)
                OutlinedButton(onClick = { run { repo.rename(id, newName) } }, enabled = !busy && newName.isNotBlank() && newName != g.name) { Text("Renommer") }
                var confirm by remember { mutableStateOf(false) }
                TextButton(onClick = { confirm = true }, enabled = !busy) { Text("Annuler la soirée") }
                if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Annuler cette soirée ?") },
                    text = { Text("Le code d’invitation expirera pour tout le groupe.") },
                    confirmButton = { TextButton(onClick = { confirm = false; run { repo.delete(id); back() } }) { Text("Supprimer") } },
                    dismissButton = { TextButton(onClick = { confirm = false }) { Text("Garder") } })
            } else Text("Le vote commencera lorsque le propriétaire lancera la soirée.")
        }
        "VOTING" -> {
            val votes by remember(id, uid) { repo.myVotes(id, uid).catch { error(it.localizedMessage.orEmpty()) } }.collectAsState(initial = null)
            val seen = votes
            if (seen == null) { Text("Chargement de tes votes…"); return }
            val next = g.movies.firstOrNull { it.movieId !in seen }
            if (next == null) Text("Tous tes votes sont enregistrés. En attente du groupe.")
            else {
                Text("Film ${seen.size + 1} sur ${g.movies.size}", style = MaterialTheme.typography.labelLarge)
                val submit: (String) -> Unit = { choice -> run { repo.vote(id, next.movieId, choice) } }
                MovieCard(next, Modifier.pointerInput(next.movieId, busy) {
                    var distance = 0f
                    detectHorizontalDragGestures(onDragStart = { distance = 0f }, onDragEnd = {
                        if (!busy && kotlin.math.abs(distance) > 72.dp.toPx()) submit(if (distance > 0) "like" else "pass")
                    }) { _, amount -> distance += amount }
                })
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { submit("pass") }, enabled = !busy) { Text("Je passe") }
                    Button(onClick = { submit("like") }, enabled = !busy) { Text("J’aime") }
                }
            }
        }
        "MATCHED" -> {
            Text("Votre film de ce soir", color = MaterialTheme.colorScheme.primary)
            g.movies.firstOrNull { it.movieId == g.matchedMovieId }?.let { MovieCard(it) }
        }
        "FINISHED_NO_MATCH" -> Text("Aucun film en commun", style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun MovieCard(movie: Movie, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            movie.posterPath?.let {
                AsyncImage("https://image.tmdb.org/t/p/w342" + it, null, Modifier.fillMaxWidth().height(220.dp))
            }
            Text(movie.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(movie.overview, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
