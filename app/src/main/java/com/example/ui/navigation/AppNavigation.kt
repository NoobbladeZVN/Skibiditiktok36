package com.example.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.repository.StudyRepository
import com.example.ui.screens.FlashcardDetailScreen
import com.example.ui.screens.FlashcardsScreen
import com.example.ui.screens.HistoryDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SolveScreen
import com.example.ui.screens.WritingDetailScreen
import com.example.ui.screens.WritingScreen
import com.example.ui.viewmodel.FlashcardDetailViewModel
import com.example.ui.viewmodel.FlashcardViewModel
import com.example.ui.viewmodel.HistoryDetailViewModel
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.SolveViewModel
import com.example.ui.viewmodel.WritingViewModel
import kotlinx.coroutines.launch

const val ROUTE_SOLVE = "solve"
const val ROUTE_FLASHCARDS = "flashcards"
const val ROUTE_WRITING = "writing"
const val ROUTE_HISTORY = "history"
const val ROUTE_HISTORY_DETAIL = "history_detail/{sessionId}"
const val ROUTE_DECK_DETAIL = "deck_detail/{deckId}"
const val ROUTE_WRITING_DETAIL = "writing_detail/{draftId}"

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val repository = remember(application) {
        StudyRepository(AppDatabase.getInstance(application).studyDao())
    }

    val solveViewModel: SolveViewModel = viewModel(
        factory = SolveViewModel.Factory(application, repository)
    )
    val flashcardViewModel: FlashcardViewModel = viewModel(
        factory = FlashcardViewModel.Factory(application, repository)
    )
    val writingViewModel: WritingViewModel = viewModel(
        factory = WritingViewModel.Factory(repository)
    )
    val historyViewModel: HistoryViewModel = viewModel(
        factory = HistoryViewModel.Factory(repository)
    )

    val historyCount by historyViewModel.totalCount.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val topLevelRoutes = remember {
        setOf(ROUTE_SOLVE, ROUTE_FLASHCARDS, ROUTE_WRITING, ROUTE_HISTORY)
    }
    val isTopLevelRoute = currentDestination?.hierarchy?.any {
        it.route in topLevelRoutes
    } ?: true

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer
    )

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.statusBars,
        bottomBar = {
            if (isTopLevelRoute) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    val solveSelected = currentDestination?.hierarchy?.any { it.route == ROUTE_SOLVE } == true
                    NavigationBarItem(
                        selected = solveSelected,
                        onClick = { navigateTopLevel(ROUTE_SOLVE) },
                        icon = {
                            Icon(
                                imageVector = if (solveSelected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                contentDescription = stringResource(R.string.nav_solve)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_solve),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = itemColors,
                        modifier = Modifier.testTag("nav_tab_solve")
                    )

                    val flashcardsSelected = currentDestination?.hierarchy?.any { it.route == ROUTE_FLASHCARDS } == true
                    NavigationBarItem(
                        selected = flashcardsSelected,
                        onClick = { navigateTopLevel(ROUTE_FLASHCARDS) },
                        icon = {
                            Icon(
                                imageVector = if (flashcardsSelected) Icons.Rounded.Style else Icons.Outlined.Style,
                                contentDescription = stringResource(R.string.cd_nav_flashcards)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_flashcards),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = itemColors,
                        modifier = Modifier.testTag("nav_tab_flashcards")
                    )

                    val writingSelected = currentDestination?.hierarchy?.any { it.route == ROUTE_WRITING } == true
                    NavigationBarItem(
                        selected = writingSelected,
                        onClick = { navigateTopLevel(ROUTE_WRITING) },
                        icon = {
                            Icon(
                                imageVector = if (writingSelected) Icons.Rounded.EditNote else Icons.Outlined.EditNote,
                                contentDescription = stringResource(R.string.nav_writing)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_writing),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = itemColors,
                        modifier = Modifier.testTag("nav_tab_writing")
                    )

                    val historySelected = currentDestination?.hierarchy?.any { it.route == ROUTE_HISTORY } == true
                    NavigationBarItem(
                        selected = historySelected,
                        onClick = { navigateTopLevel(ROUTE_HISTORY) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (historyCount > 0) {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ) {
                                            Text(if (historyCount > 99) "99+" else historyCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (historySelected) Icons.Rounded.History else Icons.Outlined.History,
                                    contentDescription = stringResource(R.string.nav_history)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_history),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = itemColors,
                        modifier = Modifier.testTag("nav_tab_history")
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_SOLVE,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(ROUTE_SOLVE) {
                SolveScreen(
                    viewModel = solveViewModel,
                    onShowMessage = { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            }
            composable(ROUTE_FLASHCARDS) {
                FlashcardsScreen(
                    viewModel = flashcardViewModel,
                    onShowMessage = { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            }
            composable(ROUTE_WRITING) {
                WritingScreen(
                    viewModel = writingViewModel,
                    onShowMessage = { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            }
            composable(ROUTE_HISTORY) {
                HistoryScreen(
                    viewModel = historyViewModel,
                    onOpenSession = { sessionId ->
                        navController.navigate("history_detail/$sessionId")
                    },
                    onOpenDeck = { deckId ->
                        navController.navigate("deck_detail/$deckId")
                    },
                    onOpenWriting = { draftId ->
                        navController.navigate("writing_detail/$draftId")
                    }
                )
            }
            composable(
                route = ROUTE_HISTORY_DETAIL,
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
            ) { backStackEntry ->
                val sessionId = backStackEntry.arguments?.getLong("sessionId") ?: return@composable
                val detailViewModel: HistoryDetailViewModel = viewModel(
                    key = "detail_$sessionId",
                    factory = HistoryDetailViewModel.Factory(sessionId, repository)
                )
                HistoryDetailScreen(
                    viewModel = detailViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(
                route = ROUTE_DECK_DETAIL,
                arguments = listOf(navArgument("deckId") { type = NavType.LongType })
            ) { backStackEntry ->
                val deckId = backStackEntry.arguments?.getLong("deckId") ?: return@composable
                val detailViewModel: FlashcardDetailViewModel = viewModel(
                    key = "deck_detail_$deckId",
                    factory = FlashcardDetailViewModel.Factory(deckId, repository)
                )
                FlashcardDetailScreen(
                    viewModel = detailViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(
                route = ROUTE_WRITING_DETAIL,
                arguments = listOf(navArgument("draftId") { type = NavType.LongType })
            ) { backStackEntry ->
                val draftId = backStackEntry.arguments?.getLong("draftId") ?: return@composable
                WritingDetailScreen(
                    draftId = draftId,
                    repository = repository,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
