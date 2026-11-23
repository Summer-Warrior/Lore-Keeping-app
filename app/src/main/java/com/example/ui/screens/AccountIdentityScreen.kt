package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.auth.clearCachedDiscordLink
import com.example.auth.launchDiscordOAuthBrowser
import com.example.auth.saveCachedDiscordLink
import com.example.data.model.LoreLink
import com.example.data.model.LoreNode
import com.example.data.model.UserProfile
import com.example.ui.theme.AstrolabeGold
import com.example.ui.theme.ConcordatEmerald
import com.example.ui.theme.CrimsonRift
import com.example.ui.theme.DeepTwilightSurface
import com.example.ui.theme.DiscordBlurple
import com.example.ui.theme.ElevatedCodexCard
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.MutedStarlight
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ParchmentWhite

@Composable
fun AccountIdentityScreen(
    userProfile: UserProfile?,
    googleEmail: String,
    googleDisplayName: String,
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    onBindDiscord: (handle: String, userId: String, guildName: String, webhookUrl: String) -> Unit,
    onUnlinkDiscord: () -> Unit,
    onShareToDiscordWebhook: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current

    var discordHandle by remember(userProfile) {
        mutableStateOf(userProfile?.discordHandle.orEmpty())
    }
    var discordUserId by remember(userProfile) {
        mutableStateOf(userProfile?.discordUserId.orEmpty())
    }
    var discordGuildName by remember(userProfile) {
        mutableStateOf(userProfile?.discordGuildName.orEmpty())
    }
    var discordWebhookUrl by remember(userProfile) {
        mutableStateOf(userProfile?.discordWebhookUrl.orEmpty())
    }
    var customDiscordClientId by remember { mutableStateOf("") }

    LaunchedEffect(userProfile?.discordConnected, userProfile?.discordHandle) {
        if (userProfile?.discordConnected == true && userProfile.discordHandle.isNotBlank()) {
            saveCachedDiscordLink(
                context = context,
                handle = userProfile.discordHandle,
                guildName = userProfile.discordGuildName,
                discordUserId = userProfile.discordUserId
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Primary Google Identity Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(AstrolabeGold.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = AstrolabeGold
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = googleDisplayName.ifBlank { userProfile?.displayName ?: "Chronicle Writer" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = googleEmail.ifBlank { userProfile?.email ?: "Authenticated via Google" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedStarlight
                                )
                            }
                        }

                        Surface(
                            color = ConcordatEmerald.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ConcordatEmerald)
                        ) {
                            Text(
                                text = "GOOGLE VERIFIED",
                                style = MaterialTheme.typography.labelSmall,
                                color = ConcordatEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button"),
                        border = BorderStroke(1.dp, CrimsonRift.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign Out",
                            tint = CrimsonRift
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out of Session", color = CrimsonRift)
                    }
                }
            }
        }

        // Discord Account Connection & OAuth2 Bridge Card
        item {
            val isConnected = userProfile?.discordConnected == true
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DeepTwilightSurface),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (isConnected) ConcordatEmerald else DiscordBlurple
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DiscordBlurple.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Forum,
                                    contentDescription = null,
                                    tint = DiscordBlurple
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Discord Account Integration",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isConnected) {
                                        "Linked to Google as @${userProfile?.discordHandle}"
                                    } else {
                                        "Bind your Discord identity to your Google account"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isConnected) ConcordatEmerald else MutedStarlight
                                )
                            }
                        }

                        if (isConnected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Discord Connected",
                                tint = ConcordatEmerald
                            )
                        }
                    }

                    Text(
                        text = "Once your Discord account is connected to your Google account, you can log in from the welcome screen using your linked Discord badge and push live world-building updates to your writers' server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedStarlight
                    )

                    OutlinedTextField(
                        value = discordHandle,
                        onValueChange = { discordHandle = it },
                        label = { Text("Discord Username / Handle") },
                        placeholder = { Text("e.g., kaelen_scribe#4020") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discord_handle_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = discordUserId,
                            onValueChange = { discordUserId = it },
                            label = { Text("Discord Snowflake ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = discordGuildName,
                            onValueChange = { discordGuildName = it },
                            label = { Text("Writers Guild / Server") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = discordWebhookUrl,
                        onValueChange = { discordWebhookUrl = it },
                        label = { Text("Optional Discord Channel Webhook URL") },
                        placeholder = { Text("https://discord.com/api/webhooks/...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discord_webhook_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                saveCachedDiscordLink(
                                    context = context,
                                    handle = discordHandle,
                                    guildName = discordGuildName,
                                    discordUserId = discordUserId
                                )
                                onBindDiscord(
                                    discordHandle,
                                    discordUserId,
                                    discordGuildName,
                                    discordWebhookUrl
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DiscordBlurple,
                                contentColor = ParchmentWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("connect_discord_button")
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isConnected) "Update Discord Link" else "Connect Discord to Google",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isConnected) {
                            OutlinedButton(
                                onClick = {
                                    clearCachedDiscordLink(context)
                                    onUnlinkDiscord()
                                },
                                modifier = Modifier.testTag("unlink_discord_button")
                            ) {
                                Icon(Icons.Default.LinkOff, contentDescription = "Unlink Discord", tint = CrimsonRift)
                            }
                        }
                    }

                    // Optional Browser OAuth2 Flow Launcher
                    Surface(
                        color = ElevatedCodexCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GlassBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Discord OAuth2 Browser Authorization",
                                style = MaterialTheme.typography.labelLarge,
                                color = ParchmentWhite
                            )
                            OutlinedTextField(
                                value = customDiscordClientId,
                                onValueChange = { customDiscordClientId = it },
                                label = { Text("Optional Discord OAuth2 Client ID") },
                                placeholder = { Text("Enter Discord Application Client ID for browser OAuth") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = { launchDiscordOAuthBrowser(context, customDiscordClientId) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Authorize via Discord Browser OAuth2")
                            }
                        }
                    }

                    // Live Webhook Dispatch Button
                    if (discordWebhookUrl.isNotBlank()) {
                        Button(
                            onClick = { onShareToDiscordWebhook(discordWebhookUrl) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AstrolabeGold,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Publish World Codex Digest (${nodes.size} Nodes) to Discord",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
