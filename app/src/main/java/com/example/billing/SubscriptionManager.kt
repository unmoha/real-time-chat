package com.example.billing

import com.example.data.model.SubscriptionPlan

data class PlanProduct(
    val plan: SubscriptionPlan,
    val productId: String,
    val displayTitle: String,
    val priceLabel: String,
    val billingCycle: String,
    val badge: String? = null,
    val highlights: List<String>,
)

data class CreatorMonetizationOption(
    val title: String,
    val subtitle: String,
    val revenueShareNote: String,
)

/**
 * Play-policy-compliant subscription catalog & entitlement metadata.
 * IMPORTANT: No fake card charges or client-side self-granted entitlements.
 * Real purchases require enabling Google Play Billing Library, creating these
 * subscription product IDs in Play Console, and verifying purchase tokens on
 * a trusted backend that writes /users/{uid}/billing/entitlement.
 */
object ConnectlyBillingCatalog {
    const val PRODUCT_PLUS_MONTHLY = "connectly_plus_monthly"
    const val PRODUCT_PLUS_YEARLY = "connectly_plus_yearly"
    const val PRODUCT_TEAM_MONTHLY = "connectly_team_monthly"

    val plans: List<PlanProduct> = listOf(
        PlanProduct(
            plan = SubscriptionPlan.FREE,
            productId = "free",
            displayTitle = "Connectly Free",
            priceLabel = "$0",
            billingCycle = "forever",
            highlights = listOf(
                "Unlimited 1:1 chats, groups & public channels",
                "Rich formatting, replies, reactions & polls",
                "Voice notes with 1x–2x playback & live waveform",
                "Firestore call signaling & 24h stories",
            ),
        ),
        PlanProduct(
            plan = SubscriptionPlan.PLUS,
            productId = PRODUCT_PLUS_MONTHLY,
            displayTitle = "Connectly Plus",
            priceLabel = "$4.99",
            billingCycle = "per month · or $44.99/yr (save 25%)",
            badge = "Most Popular",
            highlights = listOf(
                "Verified Plus badge across chats & channels",
                "Premium chat wallpapers & custom app themes",
                "Expanded 10 GB cloud media storage tier*",
                "Extended voice-to-text & larger file limits*",
                "Advanced channel view & engagement stats",
            ),
        ),
        PlanProduct(
            plan = SubscriptionPlan.PRO_TEAM,
            productId = PRODUCT_TEAM_MONTHLY,
            displayTitle = "Connectly Teams",
            priceLabel = "$12.99",
            billingCycle = "per workspace / month",
            badge = "Creators & Orgs",
            highlights = listOf(
                "Multiple admin roles & moderation controls",
                "HD group video rooms via LiveKit backend*",
                "Paid subscriber channels & creator payouts*",
                "Dedicated webhook/bot integration quotas*",
            ),
        ),
    )

    val creatorOptions: List<CreatorMonetizationOption> = listOf(
        CreatorMonetizationOption(
            title = "Paid Broadcast Channels",
            subtitle = "Gate exclusive posts & polls behind monthly Play subscriptions.",
            revenueShareNote = "Requires Play Billing + backend receipt verification",
        ),
        CreatorMonetizationOption(
            title = "Creator Tips & Badges",
            subtitle = "Let subscribers support communities with one-time digital tips.",
            revenueShareNote = "Planned via Google Play consumable products",
        ),
        CreatorMonetizationOption(
            title = "Sponsored Discovery Slots",
            subtitle = "Opt-in promoted public channels (zero private-chat ads).",
            revenueShareNote = "Privacy-first: never scans message contents",
        ),
    )
}
