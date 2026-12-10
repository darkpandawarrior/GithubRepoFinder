package com.pandalai.trove.shared.nav

/** The scheme the app is named for, and the one it answered to when it was called GithubRepoFinder. Both work. */
val AppSchemes: Set<String> = setOf("trove", "githubrepofinder")

/**
 * Turns a link into the back stack to show. Accepted, under either scheme in [AppSchemes]:
 * `trove://repo/{owner}/{name}`, `trove://trove` (or `saved`), `trove://discover`, `trove://settings` and
 * `trove://under-the-hood` (or `modules`). Also `https://github.com/{owner}/{name}`, a repository page.
 * A repository link opens the repository page over Discover, so Back lands somewhere sensible.
 * Anything else returns null and the app opens normally.
 */
fun parseDeepLink(uri: String): List<Route>? {
    val trimmed =
        uri
            .trim()
            .substringBefore('#')
            .substringBefore('?')
            .trimEnd('/')
    val scheme = trimmed.substringBefore("://", missingDelimiterValue = "").lowercase()
    val rest = trimmed.substringAfter("://", missingDelimiterValue = "")
    val parts = rest.split('/').filter { it.isNotEmpty() }
    return when {
        scheme in AppSchemes -> appLink(parts)
        scheme == "https" && parts.firstOrNull() == "github.com" -> repoLink(parts.drop(1))
        else -> null
    }
}

private fun appLink(parts: List<String>): List<Route>? =
    when (parts.firstOrNull()?.lowercase()) {
        "repo" -> repoLink(parts.drop(1))
        "trove", "saved" -> listOf(TroveRoute)
        "discover" -> listOf(DiscoverRoute)
        "settings" -> listOf(SettingsRoute)
        "under-the-hood", "modules" -> listOf(SettingsRoute, AboutRoute, UnderTheHoodRoute)
        else -> null
    }

private fun repoLink(parts: List<String>): List<Route>? {
    val (owner, name) = parts.takeIf { it.size >= 2 } ?: return null
    // GitHub names are letters, digits, '-', '_' and '.'; anything else is not a repository link.
    val ok = Regex("[A-Za-z0-9_.-]+")
    return if (ok.matches(owner) && ok.matches(name)) listOf(DiscoverRoute, RepoRoute(owner, name)) else null
}
