package com.getdownandcode.snapspend

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.getdownandcode.snapspend.ui.addexpense.AddExpenseRoute
import com.getdownandcode.snapspend.ui.dashboard.DashboardRoute
import com.getdownandcode.snapspend.ui.expensedetails.ExpenseDetailsRoute
import com.getdownandcode.snapspend.ui.expenses.ExpenseListRoute
import com.getdownandcode.snapspend.ui.navigation.SnapSpendDestinations
import com.getdownandcode.snapspend.ui.scanreceipt.ReceiptScanRoute

@Composable
fun SnapSpendApp(
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = SnapSpendDestinations.DASHBOARD_ROUTE,
        enterTransition = { fadeIn(tween(200)) },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(200)) },
        popExitTransition = { fadeOut(tween(200)) },
    ) {
        composable(route = SnapSpendDestinations.DASHBOARD_ROUTE) {
            DashboardRoute(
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
                onUploadImageClick = {
                    navController.navigate(SnapSpendDestinations.scanReceiptRoute(autoPick = true)) {
                        launchSingleTop = true
                    }
                },
                onViewAllExpensesClick = {
                    navController.navigate(SnapSpendDestinations.EXPENSES_ROUTE) {
                        launchSingleTop = true
                    }
                },
                onExpenseClick = { expenseId ->
                    navController.navigate(SnapSpendDestinations.expenseDetailsRoute(expenseId)) {
                        launchSingleTop = true
                    }
                },
            )
        }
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
                onExpenseClick = { expenseId ->
                    navController.navigate(SnapSpendDestinations.expenseDetailsRoute(expenseId)) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(
            route = SnapSpendDestinations.SCAN_RECEIPT_ROUTE_PATTERN,
            arguments = listOf(
                navArgument(SnapSpendDestinations.SCAN_RECEIPT_ARG_AUTO_PICK) {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) { backStackEntry ->
            val autoPickImage = backStackEntry.arguments
                ?.getBoolean(SnapSpendDestinations.SCAN_RECEIPT_ARG_AUTO_PICK)
                ?: false
            ReceiptScanRoute(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onUseText = {
                    navController.navigate(SnapSpendDestinations.ADD_EXPENSE_ROUTE) {
                        launchSingleTop = true
                    }
                },
                autoPickImage = autoPickImage,
            )
        }
        composable(route = SnapSpendDestinations.ADD_EXPENSE_ROUTE) {
            AddExpenseRoute(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onSaved = {
                    navController.popBackStack(
                        SnapSpendDestinations.DASHBOARD_ROUTE,
                        inclusive = false,
                    )
                },
            )
        }
        composable(
            route = SnapSpendDestinations.EDIT_EXPENSE_ROUTE,
            arguments = listOf(
                navArgument(SnapSpendDestinations.EXPENSE_ID_ARG) {
                    type = NavType.LongType
                },
            ),
        ) { backStackEntry ->
            val expenseId = backStackEntry.arguments
                ?.getLong(SnapSpendDestinations.EXPENSE_ID_ARG)
            AddExpenseRoute(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onSaved = {
                    navController.popBackStack()
                },
                editExpenseId = expenseId,
            )
        }
        composable(
            route = SnapSpendDestinations.EXPENSE_DETAILS_ROUTE,
            arguments = listOf(
                navArgument(SnapSpendDestinations.EXPENSE_ID_ARG) {
                    type = NavType.LongType
                },
            ),
        ) {
            ExpenseDetailsRoute(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onEditClick = { expenseId ->
                    navController.navigate(SnapSpendDestinations.editExpenseRoute(expenseId)) {
                        launchSingleTop = true
                    }
                },
                onDeleted = {
                    navController.popBackStack()
                },
            )
        }
    }
}
