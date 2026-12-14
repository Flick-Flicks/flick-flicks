package app.flickflicks

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flickflicks.data.FlickRepository
import app.flickflicks.model.GroupStatus
import app.flickflicks.model.SwipeChoice
import com.google.firebase.FirebaseApp
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MovieNightTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun friendsJoinByInvitationAndMatchAfterSwiping() {
        assumeTrue("Run this scenario with the local Firebase emulators.", FirebaseApp.getApps(context).none {
            it.name == FirebaseApp.DEFAULT_APP_NAME
        })

        val tag = UUID.randomUUID().toString().take(8)
        val ownerName = "alice_$tag"
        val guestName = "sam_$tag"
        val groupName = "Movie Night $tag"
        val password = "Demo-Films-123"
        val owner = FlickRepository.create(context)
        val guest = FlickRepository.localClient(context, "guest-$tag")

        try {
            inFirebase { owner.signOut() }
            waitForText(label(R.string.auth_sign_up))
            click(R.string.auth_sign_up)
            enter(R.string.auth_username, ownerName)
            enter(R.string.auth_email, "$ownerName@example.test")
            enter(R.string.auth_password, password)
            enter(R.string.auth_confirm_password, password)
            click(R.string.auth_sign_up)
            waitForText(label(R.string.lobby_create))

            val ownerUid = inFirebase { requireNotNull(owner.session.first { it != null }).uid }
            val guestUid = inFirebase {
                guest.signUp(guestName, "$guestName@example.test", password)
                guest.setFollow(ownerName, true)
                requireNotNull(guest.session.first { it != null }).uid
            }

            click(R.string.lobby_create)
            enter(R.string.lobby_group_name, groupName)
            ui.waitUntil(TIMEOUT_MS) {
                ui.onAllNodes(hasText(label(R.string.lobby_category)) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            click(R.string.lobby_category)
            ui.onNodeWithText("Documentary").performScrollTo().performClick()
            ui.onNodeWithText("Documentary").performScrollTo().performClick()
            ui.onNodeWithText("Romance").performScrollTo().performClick()
            ui.onNodeWithText("Romance").performScrollTo().performClick()
            val selectedRomance = hasText("Romance") and
                SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)
            ui.onNode(selectedRomance).performScrollTo().performClick()

            ui.onNodeWithContentDescription(label(R.string.lobby_friend_search)).performScrollTo().performClick()
            enter(R.string.lobby_friend_username, guestName)
            click(R.string.lobby_search)
            val accept = context.getString(R.string.friend_accept_named, guestName)
            ui.waitUntil(TIMEOUT_MS) {
                ui.onAllNodesWithContentDescription(accept).fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithContentDescription(accept).performScrollTo().performClick()
            waitForText(label(R.string.lobby_friend_mutual))
            ui.onNodeWithText(label(R.string.lobby_done)).performClick()
            waitForText(guestName)
            ui.onNodeWithText(guestName).performScrollTo().performClick()
            click(R.string.lobby_create_group)
            waitForText(groupName)

            val groupId = inFirebase {
                val invitation = guest.invitations(guestUid).first { list -> list.any { it.groupName == groupName } }
                    .single { it.groupName == groupName }
                val waiting = requireNotNull(owner.group(invitation.groupId).first { it != null })
                assertEquals(listOf(ownerUid), waiting.members)
                assertEquals(listOf(10749), waiting.filters.genres)
                guest.respondToInvitation(invitation.id, accept = true)
            }
            waitForText(context.resources.getQuantityString(R.plurals.lobby_member_count, 2, 2))
            click(R.string.lobby_start_vote)

            val votingGroup = inFirebase {
                requireNotNull(guest.group(groupId).first { it?.status == GroupStatus.VOTING })
            }
            val firstMovie = votingGroup.votingOrder(ownerUid).first()
            ui.waitUntil(TIMEOUT_MS) {
                ui.onAllNodesWithContentDescription(firstMovie.title, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithContentDescription(firstMovie.title, substring = true).performTouchInput { swipeRight() }
            inFirebase {
                owner.votes(groupId, ownerUid, 1).first { firstMovie.movieId in it }
                val guestDeck = votingGroup.votingOrder(guestUid)
                if (guestDeck.size > 1) assertTrue(guestDeck.first().movieId != firstMovie.movieId)
                for (movie in guestDeck.takeWhile { it.movieId != firstMovie.movieId }) {
                    guest.submitSwipe(groupId, movie.movieId, SwipeChoice.PASS)
                }
                guest.submitSwipe(groupId, firstMovie.movieId, SwipeChoice.LIKE)
                val matched = requireNotNull(guest.group(groupId).first { it?.status == GroupStatus.MATCHED })
                assertEquals(firstMovie.movieId, matched.matchedMovieId)
            }
            waitForText(label(R.string.lobby_match_title).uppercase(Locale.ROOT))
            ui.onNodeWithText(firstMovie.title).assertIsDisplayed()

            ui.onNodeWithContentDescription(label(R.string.back)).performClick()
            waitForText(label(R.string.lobby_join))
            ui.onNodeWithContentDescription(label(R.string.lobby_yours)).performClick()
            ui.onNodeWithText(groupName).performTouchInput { swipeLeft() }
            ui.onNodeWithContentDescription(context.getString(R.string.lobby_remove_named, groupName)).performClick()
            ui.onNodeWithText(label(R.string.lobby_remove)).performClick()
            inFirebase { guest.groups(guestUid).first { rooms -> rooms.none { it.id == groupId } } }
            ui.waitUntil(TIMEOUT_MS) { ui.onAllNodesWithText(groupName).fetchSemanticsNodes().isEmpty() }
        } finally {
            try {
                inFirebase { if (guest.session.value?.email == "$guestName@example.test") guest.deleteAccount(password) }
            } finally {
                inFirebase { if (owner.session.value?.email == "$ownerName@example.test") owner.deleteAccount(password) }
            }
        }
    }

    @Test
    fun guestSignsInWithUsernameAndAcceptsPrivateInvitation() {
        assumeTrue("Run this scenario with the local Firebase emulators.", FirebaseApp.getApps(context).none {
            it.name == FirebaseApp.DEFAULT_APP_NAME
        })

        val tag = UUID.randomUUID().toString().take(8)
        val ownerName = "host_$tag"
        val guestName = "guest_$tag"
        val ownerEmail = "$ownerName@example.test"
        val guestEmail = "$guestName@example.test"
        val groupName = "Private Night $tag"
        val password = "Demo-Films-123"
        val owner = FlickRepository.localClient(context, "host-$tag")
        val guest = FlickRepository.create(context)
        var ownerCreated = false
        var guestCreated = false

        try {
            inFirebase { guest.signOut() }
            inFirebase { owner.signUp(ownerName, ownerEmail, password) }
            ownerCreated = true
            inFirebase { guest.signUp(guestName, guestEmail, password) }
            guestCreated = true
            inFirebase {
                owner.setFollow(guestName, true)
                guest.setFollow(ownerName, true)
                guest.signOut()
            }
            val groupId = inFirebase {
                val id = owner.createGroup(groupName, UUID.randomUUID().toString())
                owner.inviteFriend(id, guestName)
                id
            }

            waitForText(label(R.string.auth_sign_in))
            click(R.string.auth_sign_in)
            enter(R.string.auth_login, guestName)
            enter(R.string.auth_password, password)
            click(R.string.auth_sign_in)
            waitForText(label(R.string.lobby_join))
            click(R.string.lobby_join)
            waitForText(groupName)
            ui.onNodeWithText(groupName).performScrollTo().performClick()
            waitForText(label(R.string.lobby_invitation_title).uppercase(Locale.ROOT))
            ui.onNodeWithText(context.getString(R.string.lobby_invitation_sender, ownerName)).assertIsDisplayed()
            click(R.string.lobby_invitation_join)
            waitForText(label(R.string.lobby_waiting_hint))
            ui.onNodeWithText(groupName).assertIsDisplayed()
            inFirebase {
                val guestUid = requireNotNull(guest.session.value).uid
                owner.group(groupId).first { it?.members?.contains(guestUid) == true }
            }

            ui.onNodeWithContentDescription(label(R.string.back)).performClick()
            waitForText(label(R.string.lobby_join))
            ui.onNodeWithContentDescription(label(R.string.lobby_settings)).performClick()
            click(R.string.settings_edit_profile)
            val displayName = "Movie Guest $tag"
            ui.onNode(hasText(label(R.string.settings_display_name)) and hasSetTextAction())
                .performTextInput(displayName)
            ui.onNodeWithText(label(R.string.settings_save)).performClick()
            waitForText(displayName)
            assertEquals(displayName, guest.session.value?.displayName)
        } finally {
            inFirebase {
                try {
                    if (guestCreated) {
                        if (guest.session.value?.email != guestEmail) guest.signIn(guestEmail, password)
                        guest.deleteAccount(password)
                    }
                } finally {
                    if (ownerCreated) owner.deleteAccount(password)
                }
            }
        }
    }

    @Test
    fun hostFollowsBackTracksDeclineAndMatchesWithTheLikeButton() {
        assumeTrue(FirebaseApp.getApps(context).none { it.name == FirebaseApp.DEFAULT_APP_NAME })
        val tag = UUID.randomUUID().toString().take(8)
        val ownerName = "host_$tag"
        val guestName = "guest_$tag"
        val email = "$ownerName@example.test"
        val password = "Demo-Films-123"
        val owner = FlickRepository.create(context)
        val guest = FlickRepository.localClient(context, "friend-$tag")
        try {
            val guestUid = inFirebase {
                owner.signOut()
                owner.signUp(ownerName, email, password)
                owner.signOut()
                guest.signUp(guestName, "$guestName@example.test", password)
                guest.setFollow(ownerName, true)
                requireNotNull(guest.session.first { it != null }).uid
            }
            waitForText(label(R.string.auth_sign_in))
            click(R.string.auth_sign_in)
            enter(R.string.auth_login, email)
            enter(R.string.auth_password, password)
            click(R.string.auth_sign_in)
            val requests = context.getString(R.string.friends_shortcut, 1)
            waitForText(requests)
            waitForText(label(R.string.invitation_banner_accept))
            ui.onNodeWithText(label(R.string.invitation_banner_accept)).performClick()
            waitForText(label(R.string.friends_title))

            fun invite(name: String, accept: Boolean): String {
                if (accept) {
                    click(R.string.lobby_create)
                    waitForText(guestName)
                    ui.onNodeWithText(guestName).performScrollTo().performClick()
                } else {
                    ui.onNodeWithText(label(R.string.friends_title)).performClick()
                    waitForText(label(R.string.friends_invite_lobby))
                    click(R.string.friends_invite_lobby)
                }
                enter(R.string.lobby_group_name, name)
                click(R.string.lobby_create_group)
                waitForText(label(R.string.invite_pending))
                return inFirebase {
                    val invite = guest.invitations(guestUid).first { list -> list.any { it.groupName == name } }
                        .single { it.groupName == name }
                    guest.respondToInvitation(invite.id, accept)
                    invite.groupId
                }
            }
            invite("Friday $tag", false)
            waitForText(label(R.string.invite_declined))
            ui.onNodeWithContentDescription(label(R.string.back)).performClick()
            waitForText(label(R.string.lobby_create))
            val groupId = invite("Saturday $tag", true)
            waitForText(context.resources.getQuantityString(R.plurals.lobby_member_count, 2, 2))
            ui.onNodeWithText(guestName).assertIsDisplayed()
            click(R.string.lobby_start_vote)
            val votingGroup = inFirebase {
                requireNotNull(guest.group(groupId).first { it?.status == GroupStatus.VOTING })
            }
            val movie = votingGroup.votingOrder(votingGroup.ownerUid).first()
            val guestDeck = votingGroup.votingOrder(guestUid)
            assertTrue(guestDeck.size > 1)
            assertNotEquals(movie.movieId, guestDeck.first().movieId)
            ui.waitUntil(TIMEOUT_MS) {
                ui.onAllNodesWithContentDescription(label(R.string.swipe_like)).fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithContentDescription(label(R.string.swipe_like)).performClick()
            inFirebase {
                for (other in guestDeck.takeWhile { it.movieId != movie.movieId }) {
                    guest.submitSwipe(groupId, other.movieId, SwipeChoice.PASS)
                }
                guest.submitSwipe(groupId, movie.movieId, SwipeChoice.LIKE)
            }
            waitForText(label(R.string.lobby_match_title).uppercase(Locale.ROOT))
            ui.onNodeWithText(movie.title).assertIsDisplayed()
            click(R.string.night_back)
            waitForText(label(R.string.lobby_create))
        } finally {
            try {
                inFirebase { if (guest.session.value?.email == "$guestName@example.test") guest.deleteAccount(password) }
            } finally {
                inFirebase { if (owner.session.value?.email == email) owner.deleteAccount(password) }
            }
        }
    }

    private fun label(@StringRes id: Int) = context.getString(id)

    private fun click(@StringRes id: Int) {
        ui.onNodeWithText(label(id)).performScrollTo().performClick()
    }

    private fun enter(@StringRes id: Int, text: String) {
        ui.onNodeWithContentDescription(label(id)).performScrollTo().performTextInput(text)
    }

    private fun waitForText(text: String) = ui.waitUntil(TIMEOUT_MS) {
        ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun <T> inFirebase(action: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT_MS) { action() } }

    private companion object {
        const val TIMEOUT_MS = 60_000L
    }
}
