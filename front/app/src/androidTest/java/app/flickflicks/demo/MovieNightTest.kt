package app.flickflicks.demo

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MovieNightTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @After fun signOutTestAccount() {
        FlickRepository.demo(InstrumentationRegistry.getInstrumentation().targetContext).logout()
    }

    private fun waitFor(text: String) = ui.waitUntil(45_000) {
        ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun twoAccountsChooseAMovie() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val owner = FlickRepository.demo(context)
        val other = FlickRepository.localClient(context, "guest-" + UUID.randomUUID())
        val tag = UUID.randomUUID().toString().take(8)
        owner.logout()
        waitFor("Créer mon compte")
        ui.onNodeWithText("Adresse e-mail").performTextInput("alice-$tag@example.test")
        ui.onNodeWithText("Mot de passe").performTextInput("Demo-Films-123")
        ui.onNodeWithText("Créer mon compte").performScrollTo().performClick()
        waitFor("Créer la soirée")
        ui.onNodeWithText("Nom de la nouvelle soirée").performTextInput("Ciné $tag")
        ui.onNodeWithText("Créer la soirée").performScrollTo().performClick()
        waitFor("Code d’invitation")
        val id = runBlocking {
            withTimeout(45_000) {
                val lobby = owner.myGroups(owner.auth.currentUser!!.uid).first { it.isNotEmpty() }.single()
                val room = owner.group(lobby.id).first { it != null }!!
                other.register("sam-$tag@example.test", "Demo-Films-123")
                other.join(room.inviteCode)
            }
        }
        waitFor("Participants dans la soirée : 2")
        ui.onNodeWithText("Commencer le vote").performScrollTo().performClick()
        waitFor("J’aime")
        ui.onNodeWithText("J’aime").performScrollTo().performClick()
        runBlocking {
            withTimeout(45_000) {
                val film = owner.myVotes(id, owner.auth.currentUser!!.uid).first { it.isNotEmpty() }.single()
                other.vote(id, film, "like")
                assertEquals(film, other.group(id).first { it?.status == "MATCHED" }!!.matchedMovieId)
            }
        }
        waitFor("Votre film de ce soir")
        ui.onNodeWithText("Le Dernier Tram").assertExists()
    }
}
