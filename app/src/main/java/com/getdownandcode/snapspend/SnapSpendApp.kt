package com.getdownandcode.snapspend

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.getdownandcode.snapspend.ui.addexpense.AddExpenseRoute
import com.getdownandcode.snapspend.ui.expenses.ExpenseListRoute
import com.getdownandcode.snapspend.ui.navigation.SnapSpendDestinations
import com.getdownandcode.snapspend.ui.scanreceipt.ReceiptScanRoute

private const val MAX_PREFILLED_NOTE_LENGTH = 500
private const val MAX_PREFILLED_MERCHANT_LENGTH = 60

@Composable
fun SnapSpendApp(
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = SnapSpendDestinations.EXPENSES_ROUTE,
        enterTransition = { fadeIn(tween(200)) },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(200)) },
        popExitTransition = { fadeOut(tween(200)) },
    ) {
        composable(route = SnapSpendDestinations.EXPENSES_ROUTE) {
            ExpenseListRoute(
                onAddExpenseClick = {
                    navController.navigate(SnapSpendDestinations.ADD_EXPENSE_ROUTE) {
                        launchSingleTop = true
                    }
                },
                onScanReceiptClick = {
                    navController.navigate(SnapSpendDestinations.SCAN_RECEIPT_ROUTE) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(route = SnapSpendDestinations.SCAN_RECEIPT_ROUTE) {
            ReceiptScanRoute(
                onNavigateBack = {
                    navController.popBackStack(
                        route = SnapSpendDestinations.EXPENSES_ROUTE,
                        inclusive = false,
                    )
                },
                onUseText = { merchant, totalAmountMinor, currencyCode, note ->
                    val truncatedNote = note.take(MAX_PREFILLED_NOTE_LENGTH)
                    val truncatedMerchant = merchant?.take(MAX_PREFILLED_MERCHANT_LENGTH)
                    navController.navigate(
                        SnapSpendDestinations.addExpenseRoute(
                            note = truncatedNote,
                            merchant = truncatedMerchant,
                            totalAmountMinor = totalAmountMinor,
                            currencyCode = currencyCode,
                        ),
                    ) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(
            route = SnapSpendDestinations.ADD_EXPENSE_ROUTE_PATTERN,
            arguments = listOf(
                navArgument(SnapSpendDestinations.NOTE_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(SnapSpendDestinations.MERCHANT_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(SnapSpendDestinations.AMOUNT_ARG) {
                    type = NavType.LongType
                    defaultValue = -1L
                },
                navArgument(SnapSpendDestinations.CURRENCY_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            val prefilledNote = args?.getString(SnapSpendDestinations.NOTE_ARG)
            val prefilledMerchant = args?.getString(SnapSpendDestinations.MERCHANT_ARG)
            val prefilledAmountMinor = args?.getLong(SnapSpendDestinations.AMOUNT_ARG, -1L)
                ?.takeIf { it >= 0L }
            val prefilledCurrencyCode = args?.getString(SnapSpendDestinations.CURRENCY_ARG)
            AddExpenseRoute(
                onNavigateBack = {
                    navController.popBackStack(
                        route = SnapSpendDestinations.EXPENSES_ROUTE,
                        inclusive = false,
                    )
                },
                prefilledNote = prefilledNote,
                prefilledMerchant = prefilledMerchant,
                prefilledAmountMinor = prefilledAmountMinor,
                prefilledCurrencyCode = prefilledCurrencyCode,
            )
        }
    }
}
