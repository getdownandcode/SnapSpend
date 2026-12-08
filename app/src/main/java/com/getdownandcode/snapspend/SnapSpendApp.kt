package com.getdownandcode.snapspend

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.getdownandcode.snapspend.ui.addexpense.AddExpenseRoute
import com.getdownandcode.snapspend.ui.expenses.ExpenseListRoute
import com.getdownandcode.snapspend.ui.navigation.SnapSpendDestinations

@Composable
fun SnapSpendApp(
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = SnapSpendDestinations.EXPENSES_ROUTE,
    ) {
        composable(route = SnapSpendDestinations.EXPENSES_ROUTE) {
            ExpenseListRoute(
                onAddExpenseClick = {
                    navController.navigate(SnapSpendDestinations.ADD_EXPENSE_ROUTE) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(route = SnapSpendDestinations.ADD_EXPENSE_ROUTE) {
            AddExpenseRoute(
                onNavigateBack = {
                    navController.popBackStack(
                        route = SnapSpendDestinations.EXPENSES_ROUTE,
                        inclusive = false,
                    )
                },
            )
        }
    }
}
