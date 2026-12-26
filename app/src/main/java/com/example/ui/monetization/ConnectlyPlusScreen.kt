package com.example.ui.monetization

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.billing.ConnectlyBillingCatalog
import com.example.billing.PlanProduct
import com.example.data.model.BillingEntitlement
import com.example.data.model.SubscriptionPlan
import com.example.ui.theme.SignalAmber80
import com.example.ui.theme.SignalIndigo60
import com.example.ui.theme.SignalTeal60

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectlyPlusScreen(
    entitlement: BillingEntitlement,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
) {
    BackHandler { onBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("plus_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Connectly Plus & Monetization") },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Gradient Hero Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0D7C72), Color(0xFF312E81), Color(0xFF0B1220))
                            )
                        )
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = SignalAmber80)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Current Plan: ${entitlement.planEnum.name.replace("_", " ")}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                        Text(
                            text = "Built to scale sustainably without reading private chats.",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = "Status: ${if (entitlement.active) "Server-verified active" else "Free tier (Play Billing not configured in this build)"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = {
                                onNotify(
                                    if (entitlement.active) "Active ${entitlement.planEnum.name} entitlement verified."
                                    else "No server-verified subscription found. Connect Play Billing + backend receipt validation to enable live purchases."
                                )
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("restore_entitlement_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check / Restore Entitlement")
                        }
                    }
                }
            }

            // Plan Comparison Cards
            items(ConnectlyBillingCatalog.plans, key = { it.productId }) { plan ->
                PlanCard(
                    product = plan,
                    isCurrent = entitlement.planEnum == plan.plan && (plan.plan == SubscriptionPlan.FREE || entitlement.active),
                    onSelect = {
                        if (plan.plan == SubscriptionPlan.FREE) {
                            onNotify("You are on Connectly Free.")
                        } else {
                            onNotify(
                                "Live checkout for ${plan.productId} requires Google Play Billing Library, " +
                                    "Play Console subscription setup, and server receipt verification."
                            )
                        }
                    },
                )
            }

            // Creator Monetization Section
            item {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Icon(Icons.Rounded.MonetizationOn, null, tint = SignalAmber80)
                    Spacer(Modifier.width(8.dp))
                    Text("Creator & Channel Monetization", style = MaterialTheme.typography.titleLarge)
                }
            }

            items(ConnectlyBillingCatalog.creatorOptions, key = { it.title }) { opt ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(opt.title, style = MaterialTheme.typography.titleMedium)
                        Text(opt.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = opt.revenueShareNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalTeal60,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Honest Billing Compliance Disclosure
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Info, null, tint = SignalIndigo60)
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Play Billing & Entitlement Security", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Client apps cannot self-grant Plus or Teams plans. Your entitlement document " +
                                    "(/users/{uid}/billing/entitlement) is strictly read-only on device and can only " +
                                    "be written by a trusted backend after verifying a Google Play purchase token. " +
                                    "*Starred features also require Firebase Storage, LiveKit, or backend workers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun PlanCard(
    product: PlanProduct,
    isCurrent: Boolean,
    onSelect: () -> Unit,
) {
    val accent = when (product.plan) {
        SubscriptionPlan.FREE -> MaterialTheme.colorScheme.outline
        SubscriptionPlan.PLUS -> SignalTeal60
        SubscriptionPlan.PRO_TEAM -> SignalIndigo60
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (product.plan == SubscriptionPlan.PLUS || isCurrent) {
                    Modifier.border(1.5.dp, accent, RoundedCornerShape(20.dp))
                } else Modifier
            ),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(product.displayTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (product.plan != SubscriptionPlan.FREE) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.Verified, null, tint = accent, modifier = Modifier.size(18.dp))
                    }
                }
                product.badge?.let { badge ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(product.priceLabel, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = accent)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = product.billingCycle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                product.highlights.forEach { bullet ->
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(bullet, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            if (isCurrent) {
                OutlinedButton(
                    onClick = onSelect,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Current Active Plan")
                }
            } else {
                Button(
                    onClick = onSelect,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("select_plan_${product.productId}"),
                ) {
                    Text(
                        text = "Configure ${product.displayTitle}",
                        color = if (product.plan == SubscriptionPlan.PLUS) Color(0xFF0B1220) else Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
