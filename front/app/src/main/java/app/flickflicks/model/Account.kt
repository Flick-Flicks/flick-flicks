package app.flickflicks.model

data class Session(val uid: String, val email: String?, val displayName: String? = null)

data class Profile(val username: String)

data class Connection(
    val username: String,
    val following: Boolean = false,
    val followsYou: Boolean = false,
    val isSelf: Boolean = false,
    val uid: String? = null,
) {
    val isFriend: Boolean get() = following && followsYou
}
