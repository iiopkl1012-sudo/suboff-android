package com.suboff.android.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.MenuItemCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import com.suboff.android.R
import com.suboff.android.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lightBars = SystemBarStyle.light(Color.TRANSPARENT, getColor(R.color.surface))
        enableEdgeToEdge(statusBarStyle = lightBars, navigationBarStyle = lightBars)
        val binding = ActivityMainBinding.inflate(layoutInflater)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val safeArea = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(safeArea.left, safeArea.top, safeArea.right, maxOf(safeArea.bottom, keyboard.bottom))
            WindowInsetsCompat.CONSUMED
        }
        setContentView(binding.root)

        val host = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        val nav = host.navController
        val tabs = setOf(R.id.homeFragment, R.id.subscriptionListFragment, R.id.expenseAnalysisFragment)
        if (resources.configuration.needsRoomForText) {
            val listItem = binding.bottomNav.menu.findItem(R.id.subscriptionListFragment)
            MenuItemCompat.setContentDescription(listItem, getString(R.string.subscriptions))
            listItem.setTitle(R.string.nav_subscriptions_short)
            val analysisItem = binding.bottomNav.menu.findItem(R.id.expenseAnalysisFragment)
            MenuItemCompat.setContentDescription(analysisItem, getString(R.string.analysis))
            analysisItem.setTitle(R.string.nav_analysis_short)
        }
        binding.navHost.setBackgroundColor(getColor(R.color.background))
        binding.bottomNav.setOnItemSelectedListener { item ->
            val current = nav.currentDestination?.id
            if (current == item.itemId) return@setOnItemSelectedListener true
            if (current !in tabs || !nav.canNavigate()) return@setOnItemSelectedListener false
            nav.navigate(item.itemId, null, navOptions {
                launchSingleTop = true
                restoreState = true
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            })
            true
        }
        binding.bottomNav.setOnItemReselectedListener { }
        nav.addOnDestinationChangedListener { _, destination, _ ->
            binding.bottomNav.isVisible = destination.id in tabs
            binding.root.setBackgroundColor(getColor(
                if (destination.id in tabs) R.color.surface else R.color.background
            ))
            binding.bottomNav.menu.findItem(destination.id)?.isChecked = true
        }
    }
}

