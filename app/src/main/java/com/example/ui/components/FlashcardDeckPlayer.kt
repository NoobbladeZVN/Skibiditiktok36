package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.FormattedStudyText
import com.example.data.local.DeckWithCards
import com.example.data.local.FlashcardEntity
import com.example.model.EducationLevel
import com.example.model.FlashcardDeckType
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.OnEmeraldContainer

@Composable
fun FlashcardDeckPlayer(
    deckWithCards: DeckWithCards,
    currentIndex: Int,
    isFlipped: Boolean,
    onToggleFlip: () -> Unit,
    onGoToCard: (Int, Int) -> Unit,
    onSelectQuizOption: (FlashcardEntity, String) -> Unit,
    onToggleMastered: (FlashcardEntity, List<FlashcardEntity>) -> Unit,
    onResetProgress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val deck = deckWithCards.deck
    val deckType = FlashcardDeckType.fromStored(deck.deckType)
    val level = EducationLevel.fromStored(deck.educationLevel)
    val sortedCards = remember(deckWithCards.cards) {
        deckWithCards.cards.sortedBy { it.orderIndex }
    }

    if (sortedCards.isEmpty()) {
        Text(
            text = "Bộ thẻ này chưa có nội dung.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = modifier.padding(16.dp)
        )
        return
    }

    val safeIndex = currentIndex.coerceIn(0, sortedCards.lastIndex)
    val currentCard = sortedCards[safeIndex]

    val completedCount = remember(sortedCards, deckType) {
        if (deckType == FlashcardDeckType.QUIZ_MCQ) {
            sortedCards.count { it.selectedOption != null }
        } else {
            sortedCards.count { it.isMastered }
        }
    }
    val correctCount = remember(sortedCards, deckType) {
        if (deckType == FlashcardDeckType.QUIZ_MCQ) {
            sortedCards.count { it.selectedOption != null && it.selectedOption == it.correctOption }
        } else {
            0
        }
    }
    val progress = if (sortedCards.isNotEmpty()) {
        completedCount.toFloat() / sortedCards.size.toFloat()
    } else 0f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Deck info header + progress
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = deckType.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "${level.displayName} • ${deck.subject}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Text(
                    text = deck.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (deckType == FlashcardDeckType.QUIZ_MCQ) {
                            "Câu ${safeIndex + 1}/${sortedCards.size}  •  Đúng $correctCount/$completedCount"
                        } else {
                            "Thẻ ${safeIndex + 1}/${sortedCards.size}  •  Đã thuộc $completedCount/${sortedCards.size}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    TextButton(
                        onClick = onResetProgress,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reset_deck_progress_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.btn_reset_progress),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (progress >= 1f) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }
        }

        // Main card body
        if (deckType == FlashcardDeckType.QUIZ_MCQ) {
            QuizCardView(
                card = currentCard,
                displayNumber = currentCard.orderIndex,
                onSelectOption = { opt -> onSelectQuizOption(currentCard, opt) }
            )
        } else {
            FlipFlashcardView(
                card = currentCard,
                isFlipped = isFlipped,
                onToggleFlip = onToggleFlip,
                onToggleMastered = { onToggleMastered(currentCard, sortedCards) }
            )
        }

        // Completion banner
        AnimatedVisibility(visible = completedCount == sortedCards.size) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldContainer,
                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = EmeraldSuccess,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (deckType == FlashcardDeckType.QUIZ_MCQ) {
                                "Hoàn thành! Bạn đạt $correctCount/${sortedCards.size} câu đúng"
                            } else {
                                "Tuyệt vời! Bạn đã thuộc hết ${sortedCards.size} thẻ"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = OnEmeraldContainer
                        )
                        Text(
                            text = "Tiến độ đã được lưu tự động trong mục Lịch sử.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnEmeraldContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Prev / Next navigation row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { onGoToCard(safeIndex - 1, sortedCards.size) },
                enabled = safeIndex > 0,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("flashcard_prev_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.btn_prev_card))
            }

            Button(
                onClick = { onGoToCard(safeIndex + 1, sortedCards.size) },
                enabled = safeIndex < sortedCards.lastIndex,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("flashcard_next_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                )
            ) {
                Text(stringResource(R.string.btn_next_card))
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun QuizCardView(
    card: FlashcardEntity,
    displayNumber: Int,
    onSelectOption: (String) -> Unit
) {
    val answered = card.selectedOption != null
    val isCorrect = card.selectedOption == card.correctOption
    val options = listOf(
        "A" to card.optionA,
        "B" to card.optionB,
        "C" to card.optionC,
        "D" to card.optionD
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.testTag("quiz_card_container")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Câu $displayNumber",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                FormattedStudyText(
                    rawText = card.question,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    options.forEach { (key, text) ->
                        val isThisSelected = card.selectedOption == key
                        val isThisCorrect = card.correctOption == key

                        val containerColor = when {
                            !answered -> MaterialTheme.colorScheme.surfaceContainerLow
                            isThisCorrect -> EmeraldContainer
                            isThisSelected -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
                        }
                        val borderColor = when {
                            !answered -> MaterialTheme.colorScheme.outline
                            isThisCorrect -> EmeraldSuccess
                            isThisSelected -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                        val contentColor = when {
                            !answered -> MaterialTheme.colorScheme.onSurface
                            isThisCorrect -> OnEmeraldContainer
                            isThisSelected -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val badgeColor = when {
                            !answered -> MaterialTheme.colorScheme.primary
                            isThisCorrect -> EmeraldSuccess
                            isThisSelected -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.outline
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = !answered) { onSelectOption(key) }
                                .testTag("quiz_option_$key"),
                            shape = RoundedCornerShape(16.dp),
                            color = containerColor,
                            border = BorderStroke(if (answered && (isThisCorrect || isThisSelected)) 2.dp else 1.dp, borderColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.size(32.dp),
                                    shape = CircleShape,
                                    color = badgeColor
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                FormattedStudyText(
                                    rawText = text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor,
                                    modifier = Modifier.weight(1f)
                                )
                                if (answered && isThisCorrect) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Đáp án đúng",
                                        tint = EmeraldSuccess
                                    )
                                } else if (answered && isThisSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cancel,
                                        contentDescription = "Đáp án sai",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = answered) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isCorrect) EmeraldContainer.copy(alpha = 0.7f)
                    else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                ),
                border = BorderStroke(
                    1.dp,
                    if (isCorrect) EmeraldSuccess.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                ),
                modifier = Modifier.testTag("quiz_explanation_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = if (isCorrect) EmeraldSuccess else MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = if (isCorrect) {
                                stringResource(R.string.label_quiz_correct)
                            } else {
                                "${stringResource(R.string.label_quiz_wrong_prefix)} ${card.correctOption}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCorrect) OnEmeraldContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    FormattedStudyText(
                        rawText = card.answerExplanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isCorrect) OnEmeraldContainer else MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun FlipFlashcardView(
    card: FlashcardEntity,
    isFlipped: Boolean,
    onToggleFlip: () -> Unit,
    onToggleMastered: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "flashcardFlip"
    )
    val density = LocalDensity.current.density

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 270.dp)
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 14f * density
                }
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onToggleFlip)
                .testTag("flip_flashcard_surface"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            border = BorderStroke(
                width = if (card.isMastered) 2.dp else 1.dp,
                color = if (card.isMastered) EmeraldSuccess else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            if (rotation <= 90f) {
                // Front face: ONLY question / keyword
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 270.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surface,
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                )
                            )
                        )
                        .padding(22.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Mặt trước • Câu hỏi / Từ khóa",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (card.isMastered) {
                            Surface(
                                shape = CircleShape,
                                color = EmeraldContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Đã thuộc",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnEmeraldContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.Center)
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        FormattedStudyText(
                            rawText = card.question,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flip,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.label_tap_to_flip),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Back face: rotated another 180 so text reads left-to-right!
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 270.dp)
                        .graphicsLayer { rotationY = 180f }
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    EmeraldContainer.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldContainer
                        ) {
                            Text(
                                text = "Mặt sau • Đáp án & Giải thích",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnEmeraldContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        FormattedStudyText(
                            rawText = card.answerExplanation,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Button(
                            onClick = onToggleMastered,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("mark_mastered_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (card.isMastered) EmeraldSuccess else CrimsonRed,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (card.isMastered) R.string.btn_mastered_done else R.string.btn_mastered
                                ),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = stringResource(R.string.label_tap_to_front),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
