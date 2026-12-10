package com.avshishi.core.router

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelRouterTest {
    private fun route(
        mode: RouterMode = RouterMode.HYBRID,
        localReady: Boolean = true,
        online: Boolean = true,
        cloudConfigured: Boolean = true,
        override: Target? = null,
    ) = ModelRouter.route(RouterInput(mode, localReady, online, cloudConfigured, override))

    @Test fun hybridPrefersLocal() = assertEquals(Route.Local, route())
    @Test fun hybridFallsBackToCloudWithApproval() = assertEquals(Route.CloudNeedsApproval, route(localReady = false))
    @Test fun hybridOfflineWithoutLocalIsUnavailable() =
        assertEquals(Route.Unavailable(UnavailableReason.LOCAL_NOT_READY_AND_OFFLINE), route(localReady = false, online = false))
    @Test fun hybridNoKeyNoLocal() =
        assertEquals(Route.Unavailable(UnavailableReason.LOCAL_NOT_READY), route(localReady = false, cloudConfigured = false))
    @Test fun localOnlyNeverUsesCloud() =
        assertEquals(Route.Unavailable(UnavailableReason.LOCAL_NOT_READY), route(mode = RouterMode.LOCAL_ONLY, localReady = false))
    @Test fun cloudPreferredUsesCloudWithApproval() = assertEquals(Route.CloudNeedsApproval, route(mode = RouterMode.CLOUD_PREFERRED))
    @Test fun cloudPreferredOfflineFallsBackToLocal() = assertEquals(Route.Local, route(mode = RouterMode.CLOUD_PREFERRED, online = false))
    @Test fun overrideCloudOffline() =
        assertEquals(Route.Unavailable(UnavailableReason.OFFLINE), route(override = Target.CLOUD, online = false))
    @Test fun overrideCloudWithoutKey() =
        assertEquals(Route.Unavailable(UnavailableReason.NO_CLOUD_KEY), route(override = Target.CLOUD, cloudConfigured = false))
    @Test fun overrideCloudNeedsApprovalEvenInLocalOnly() =
        assertEquals(Route.CloudNeedsApproval, route(mode = RouterMode.LOCAL_ONLY, override = Target.CLOUD))
    @Test fun overrideLocal() = assertEquals(Route.Local, route(mode = RouterMode.CLOUD_PREFERRED, override = Target.LOCAL))
}
