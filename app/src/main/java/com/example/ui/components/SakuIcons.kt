package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DirectionsTransit
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.SakuTheme

object SakuIcons {
    fun forCategory(key: String): ImageVector = when (key) {
        "restaurant" -> Icons.Outlined.Restaurant
        "groceries", "shopping_bag" -> Icons.Outlined.ShoppingBag
        "transport", "directions_transit" -> Icons.Outlined.DirectionsTransit
        "bills", "bolt" -> Icons.Outlined.Bolt
        "shopping", "styler" -> Icons.Outlined.Checkroom
        "health" -> Icons.Outlined.HealthAndSafety
        "entertainment" -> Icons.Outlined.Movie
        "coffee" -> Icons.Outlined.LocalCafe
        "education" -> Icons.Outlined.School
        "home" -> Icons.Outlined.Home
        "salary", "payments" -> Icons.Outlined.Payments
        "investment" -> Icons.Outlined.TrendingUp
        "freelance" -> Icons.Outlined.WorkOutline
        "transfer" -> Icons.Outlined.SwapHoriz
        "laptop" -> Icons.Outlined.LaptopMac
        "travel" -> Icons.Outlined.FlightTakeoff
        "savings" -> Icons.Outlined.Savings
        else -> Icons.Outlined.Category
    }

    fun forAccount(type: String): ImageVector = when (type) {
        "BANK" -> Icons.Outlined.AccountBalance
        "EWALLET" -> Icons.Outlined.QrCode2
        "CASH" -> Icons.Outlined.Payments
        "CREDIT_CARD" -> Icons.Outlined.CreditCard
        "SAVINGS" -> Icons.Outlined.Savings
        else -> Icons.Outlined.AccountBalanceWallet
    }

    fun forGoal(key: String): ImageVector = when (key) {
        "savings", "emergency" -> Icons.Outlined.Savings
        "laptop" -> Icons.Outlined.LaptopMac
        "travel" -> Icons.Outlined.FlightTakeoff
        "home" -> Icons.Outlined.Home
        "education" -> Icons.Outlined.School
        else -> Icons.Outlined.TrendingUp
    }

    @Composable
    fun accentForKey(key: String): Color {
        val c = SakuTheme.colors
        return when (key) {
            "emerald", "positive" -> c.positive
            "coral", "negative" -> c.negative
            "amber", "warning" -> c.warning
            "slate", "info", "blue" -> c.info
            else -> c.textSecondary
        }
    }

    @Composable
    fun categoryStyle(key: String): Pair<Color, Color> {
        val c = SakuTheme.colors
        return when (key) {
            "salary", "payments", "investment", "freelance", "savings" -> c.positive to c.accentTint
            "restaurant", "coffee", "groceries", "shopping_bag", "shopping", "styler" -> c.negative to c.negativeTint
            "bills", "bolt", "home", "education" -> c.warning to c.warningTint
            "transport", "directions_transit", "travel", "laptop", "entertainment", "health" -> c.info to c.infoTint
            else -> c.textSecondary to c.surfaceElevated
        }
    }

    val colorKeys = listOf("emerald", "amber", "coral", "slate")
    val categoryIconKeys = listOf(
        "restaurant", "shopping_bag", "directions_transit", "bolt",
        "styler", "health", "entertainment", "coffee", "education",
        "home", "payments", "investment", "freelance"
    )
    val goalIconKeys = listOf("savings", "laptop", "travel", "home", "education")
}
