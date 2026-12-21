package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ALL_DAILY_QUESTS
import com.example.data.DailyActivityLog
import com.example.data.GameIds
import com.example.data.PageEconomyCalculator
import com.example.data.UserProfile
import com.example.ui.components.DailyQuizGame
import com.example.ui.components.LogicPuzzleGame
import com.example.ui.components.MemoryCardsGame
import com.example.ui.components.NumberMatchGame
import com.example.ui.components.WordPuzzleGame
import com.example.ui.theme.LocalJournalColors
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings

private data class GameCatalogItem(
    val id: String,
    val titleTr: String,
    val titleEn: String,
    val descTr: String,
    val descEn: String,
    val points: Long,
    val icon: ImageVector
)

private val MINI_GAMES = listOf(
    GameCatalogItem(
        id = GameIds.MEMORY_CARDS,
        titleTr = "Hafıza Kartları",
        titleEn = "Memory Cards",
        descTr = "Kuş ve doğa kartlarını eşleştir, hafızanı güçlendir.",
        descEn = "Match bird and nature cards to sharpen memory.",
        points = 5L,
        icon = Icons.Filled.GridView
    ),
    GameCatalogItem(
        id = GameIds.WORD_PUZZLE,
        titleTr = "Kelime Bulmaca",
        titleEn = "Word Puzzle",
        descTr = "Karışık harflerden günlük kelimelerini çöz.",
        descEn = "Unscramble journal words from mixed letters.",
        points = 6L,
        icon = Icons.Filled.Abc
    ),
    GameCatalogItem(
        id = GameIds.NUMBER_MATCH,
        titleTr = "Sayı Eşleştirme",
        titleEn = "Number Match",
        descTr = "Toplamı 10 eden sayı çiftlerini bul ve tahtayı temizle.",
        descEn = "Pair numbers summing to 10 to clear the board.",
        points = 6L,
        icon = Icons.Filled.Calculate
    ),
    GameCatalogItem(
        id = GameIds.LOGIC_PUZZLE,
        titleTr = "Mantık Oyunu",
        titleEn = "Logic Puzzle",
        descTr = "Örüntü ve dizi mantık sorularını doğru yanıtla.",
        descEn = "Solve quick pattern and sequence deductions.",
        points = 7L,
        icon = Icons.Filled.Extension
    ),
    GameCatalogItem(
        id = GameIds.DAILY_QUIZ,
        titleTr = "Günlük Mini Test",
        titleEn = "Daily Mini Quiz",
        descTr = "3 soruluk günün kısa bilgi testini tamamla.",
        descEn = "Complete today's 3-question mini trivia quiz.",
        points = 5L,
        icon = Icons.Filled.Quiz
    )
)

@Composable
fun GamesAndShopScreen(
    profile: UserProfile?,
    dailyLog: DailyActivityLog?,
    initialTab: Int = 0,
    onCompleteGame: (gameId: String, rewardPoints: Long, alsoMemoryQuest: Boolean) -> Unit,
    onPurchasePagePack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val journalColors = LocalJournalColors.current

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var activeGame by remember { mutableStateOf<GameCatalogItem?>(null) }

    val completedQuests = dailyLog?.completedQuestIds ?: emptyList()
    val rewardedGames = dailyLog?.rewardedGameIds ?: emptyList()
    val pointsBalance = profile?.pointsBalance ?: 0L
    val purchasedPacks = (profile?.purchasedPackCount ?: 0L).toInt()
    val nextPackPrice = PageEconomyCalculator.priceForPack(purchasedPacks)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.gamesHubTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Points & Quota Summary Banner
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = strings.statPoints,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            )
                            Text(
                                text = "$pointsBalance",
                                style = MaterialTheme.typography.displaySmall,
                                color = journalColors.gold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = strings.statAvailablePages,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            )
                            Text(
                                text = "${profile?.remainingPages ?: 100} / ${profile?.totalPageQuota ?: 100}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                // Segmented Tabs: Quests | Mini-Games | Page Store
                val tabLabels = listOf(strings.questsTab, strings.gamesTab, strings.shopTab)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabLabels.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabLabels.size),
                            modifier = Modifier.testTag("games_tab_$idx")
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            // TAB 0: BIRD MASCOT DAILY QUESTS
            0 -> {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, journalColors.sage.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                border = BorderStroke(1.5.dp, journalColors.gold),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_bird_mascot_1797868284346),
                                    contentDescription = "Kuş Maskotu",
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Günlük görevler her gece sıfırlanır. Aynı görevden günde bir kez puan kazanılır.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(ALL_DAILY_QUESTS, key = { it.id }) { quest ->
                    val isDone = quest.id in completedQuests
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDone) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surfaceContainer
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isDone) journalColors.sage else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.Stars,
                                contentDescription = null,
                                tint = if (isDone) journalColors.sage else journalColors.gold,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = quest.title(language),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = quest.description(language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isDone) journalColors.sage else journalColors.gold.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (isDone) strings.completedBadge else "+${quest.rewardPoints}p",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isDone) MaterialTheme.colorScheme.onTertiary else journalColors.leather,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // TAB 1: PLAYABLE MINI-GAMES
            1 -> {
                items(MINI_GAMES, key = { it.id }) { game ->
                    val claimedToday = game.id in rewardedGames
                    Card(
                        onClick = { activeGame = game },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .testTag("game_card_${game.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = game.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (language == com.example.util.AppLanguage.EN) game.titleEn else game.titleTr,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (language == com.example.util.AppLanguage.EN) game.descEn else game.descTr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (claimedToday) strings.rewardClaimedToday else "+${game.points} puan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (claimedToday) journalColors.sage else journalColors.gold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = { activeGame = game },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.playNow)
                            }
                        }
                    }
                }
            }

            // TAB 2: PAGE ECONOMY STORE (+100 Permanent Pages, +2% ceil escalating)
            2 -> {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.5.dp, journalColors.gold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AutoStories,
                                    contentDescription = null,
                                    tint = journalColors.gold,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Paket #${purchasedPacks + 1} • +100 Kalıcı Sayfa",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = "Silinen sayfalar hak iadesi yapmaz; alınan paketler kalıcıdır.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Paket Fiyatı", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "$nextPackPrice puan",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = journalColors.gold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            val canAfford = pointsBalance >= nextPackPrice
                            Button(
                                onClick = onPurchasePagePack,
                                enabled = canAfford,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("buy_page_pack_button")
                            ) {
                                Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("${strings.buyPackButton} ($nextPackPrice p)")
                            }

                            if (!canAfford) {
                                Text(
                                    text = "${strings.notEnoughPoints} (${nextPackPrice - pointsBalance} puan daha gerekli)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Upcoming Pricing Schedule Preview (100, 102, 104, 106, 108, 111...)
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Sınırsız Paket Fiyat Tarifesi (~%2 Yukarı Yuvarlama)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            val schedule = PageEconomyCalculator.upcomingPacks(purchasedPacks, 6)
                            schedule.forEach { (packNum, price) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$packNum. Paket (100 sayfa)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "$price puan",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = journalColors.leather
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    // Active Mini-Game Modal Dialog
    val game = activeGame
    if (game != null) {
        AlertDialog(
            onDismissRequest = { activeGame = null },
            title = {
                Text(if (language == com.example.util.AppLanguage.EN) game.titleEn else game.titleTr)
            },
            text = {
                when (game.id) {
                    GameIds.MEMORY_CARDS -> MemoryCardsGame(
                        onWin = {
                            onCompleteGame(game.id, game.points, true)
                            activeGame = null
                        }
                    )
                    GameIds.WORD_PUZZLE -> WordPuzzleGame(
                        onWin = {
                            onCompleteGame(game.id, game.points, false)
                            activeGame = null
                        }
                    )
                    GameIds.NUMBER_MATCH -> NumberMatchGame(
                        onWin = {
                            onCompleteGame(game.id, game.points, false)
                            activeGame = null
                        }
                    )
                    GameIds.LOGIC_PUZZLE -> LogicPuzzleGame(
                        onWin = {
                            onCompleteGame(game.id, game.points, false)
                            activeGame = null
                        }
                    )
                    GameIds.DAILY_QUIZ -> DailyQuizGame(
                        onWin = {
                            onCompleteGame(game.id, game.points, false)
                            activeGame = null
                        }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { activeGame = null }) { Text(strings.cancelAction) }
            }
        )
    }
}
