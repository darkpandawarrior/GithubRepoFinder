package com.pandalai.githubrepofinder.shared.nav

/**
 * Turns a link into the back stack to show. Accepted:
 * `githubrepofinder://repo/{owner}/{name}`, `https://github.com/{owner}/{name}` (a repository page),
 * and `githubrepofinder://saved`, `.../modules`, `.../settings`.
 * A repository link opens the detail screen over the search tab, so Back lands somewhere sensible.
 * Anything else returns null and the app opens normally.
 */
fun parseDeepLink(uri: String): List<Route>? {
    val trimmed =
        uri
            .trim()
            .substringBefore('#')
            .substringBefore('?')
            .trimEnd('/')
    val scheme = trimmed.substringBefore("://", missingDelimiterValue = "")
    val rest = trimmed.substringAfter("://", missingDelimiterValue = "")
    val parts = rest.split('/').filter { it.isNotEmpty() }
    return when {
        scheme == "githubrepofinder" -> appLink(parts)
        scheme == "https" && parts.firstOrNull() == "github.com" -> repoLink(parts.drop(1))
        else -> null
    }
}

private fun appLink(parts: List<String>): List<Route>? =
    when (parts.firstOrNull()) {
        "repo" -> repoLink(parts.drop(1))
        "saved" -> listOf(SavedRoute)
        "modules" -> listOf(ModulesRoute)
        "settings" -> listOf(SettingsRoute)
        else -> null
    }

private fun repoLink(parts: List<String>): List<Route>? {
    val (owner, name) = parts.takeIf { it.size >= 2 } ?: return null
    // GitHub names are letters, digits, '-', '_' and '.'; anything else is not a repository link.
    val ok = Regex("[A-Za-z0-9_.-]+")
    return if (ok.matches(owner) && ok.matches(name)) listOf(SearchRoute, DetailRoute(owner, name)) else null
}
