package com.avshishi.core.router

enum class RouterMode { LOCAL_ONLY, HYBRID, CLOUD_PREFERRED }
enum class Target { LOCAL, CLOUD }
enum class UnavailableReason { LOCAL_NOT_READY, OFFLINE, NO_CLOUD_KEY, LOCAL_NOT_READY_AND_OFFLINE }

data class RouterInput(
    val mode: RouterMode,
    val localReady: Boolean,
    val online: Boolean,
    val cloudConfigured: Boolean,
    val override: Target? = null,
)

sealed interface Route {
    data object Local : Route
    /** The cloud is never called directly: the exact payload is shown to the user first. */
    data object CloudNeedsApproval : Route
    data class Unavailable(val reason: UnavailableReason) : Route
}

object ModelRouter {
    fun route(input: RouterInput): Route {
        val cloudReason = when {
            !input.cloudConfigured -> UnavailableReason.NO_CLOUD_KEY
            !input.online -> UnavailableReason.OFFLINE
            else -> null
        }
        val cloud: Route = if (cloudReason == null) Route.CloudNeedsApproval else Route.Unavailable(cloudReason)
        val local: Route = if (input.localReady) Route.Local else Route.Unavailable(UnavailableReason.LOCAL_NOT_READY)

        return when (input.override) {
            Target.CLOUD -> cloud
            Target.LOCAL -> local
            null -> when (input.mode) {
                RouterMode.LOCAL_ONLY -> local
                RouterMode.HYBRID -> when {
                    input.localReady -> Route.Local
                    cloudReason == null -> Route.CloudNeedsApproval
                    cloudReason == UnavailableReason.OFFLINE -> Route.Unavailable(UnavailableReason.LOCAL_NOT_READY_AND_OFFLINE)
                    else -> Route.Unavailable(UnavailableReason.LOCAL_NOT_READY)
                }
                RouterMode.CLOUD_PREFERRED -> when {
                    cloudReason == null -> Route.CloudNeedsApproval
                    input.localReady -> Route.Local
                    else -> Route.Unavailable(cloudReason)
                }
            }
        }
    }
}
