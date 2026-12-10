package com.example

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.GestureDetector
import android.view.Menu
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.data.AppIconCache
import com.example.data.AppRepository
import com.example.data.PinnedAppsStore
import com.example.databinding.ActivityLauncherBinding
import com.example.model.AppEntry
import com.example.model.AppFilter
import com.example.model.HomeGridOrder
import com.example.model.HomeGridSlot
import com.example.receiver.PackageChangeReceiver
import com.example.ui.AppGridAdapter
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLauncherBinding
    private lateinit var repository: AppRepository
    private lateinit var pinnedStore: PinnedAppsStore
    private lateinit var dockAdapter: AppGridAdapter
    private lateinit var drawerAdapter: AppGridAdapter
    private lateinit var packageReceiver: PackageChangeReceiver

    private var allApps: List<AppEntry> = emptyList()
    private var allDrawerSlots: List<HomeGridSlot> = emptyList()
    private var loadJob: Job? = null
    private var appsDirty: Boolean = true
    private var isDrawerOpen: Boolean = false
    private var isReceiverRegistered: Boolean = false
    private var homeColumns: Int = 4
    private var initialDockSeedCount: Int = 4

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityLauncherBinding.inflate(layoutInflater)
        setContentView(binding.root)

        homeColumns = resources.getInteger(R.integer.home_grid_columns)
        initialDockSeedCount = resources.getInteger(R.integer.initial_dock_seed_count)
        repository = AppRepository(this, AppIconCache())
        pinnedStore = PinnedAppsStore(this)
        packageReceiver = PackageChangeReceiver { changedPackage ->
            if (changedPackage != null) {
                repository.evictPackageIcon(changedPackage)
            }
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                appsDirty = false
                reloadApps()
            } else {
                appsDirty = true
            }
        }

        setupWindowInsets()
        setupLists()
        setupInteractions()
        setupBackNavigation()
        updateSystemBarsAppearance(drawerVisible = false)
        registerPackageReceiver()
    }

    override fun onStart() {
        super.onStart()
        if (appsDirty) {
            appsDirty = false
            reloadApps()
        }
    }

    override fun onDestroy() {
        unregisterPackageReceiver()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isDrawerOpen) {
            closeDrawer()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            repository.clearIconCache()
        }
    }

    private fun setupWindowInsets() {
        val horizontalPadding = binding.homeContainer.paddingLeft
        val drawerHorizontalPadding = binding.drawerContainer.paddingLeft
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomInset = maxOf(systemBars.bottom, ime.bottom)

            binding.homeContainer.setPadding(
                horizontalPadding,
                systemBars.top,
                horizontalPadding,
                systemBars.bottom
            )
            binding.drawerContainer.setPadding(
                drawerHorizontalPadding,
                systemBars.top,
                drawerHorizontalPadding,
                bottomInset
            )
            insets
        }
    }

    private fun setupLists() {
        val iconSizePx = (56 * resources.displayMetrics.density).toInt().coerceAtLeast(56)
        val drawerColumns = resources.getInteger(R.integer.drawer_grid_columns)

        dockAdapter = AppGridAdapter(
            repository = repository,
            scope = lifecycleScope,
            iconSizePx = iconSizePx,
            onWallpaper = true,
            onAppClick = ::launchApp,
            onAppLongClick = ::showAppMenu
        )

        drawerAdapter = AppGridAdapter(
            repository = repository,
            scope = lifecycleScope,
            iconSizePx = iconSizePx,
            onWallpaper = false,
            onAppClick = { app ->
                hideKeyboard()
                launchApp(app)
            },
            onAppLongClick = ::showAppMenu
        )

        binding.dockRecyclerView.apply {
            layoutManager = GridLayoutManager(this@MainActivity, homeColumns)
            adapter = dockAdapter
            itemAnimator = null
        }

        binding.drawerRecyclerView.apply {
            layoutManager = GridLayoutManager(this@MainActivity, drawerColumns)
            adapter = drawerAdapter
            itemAnimator = null
            setHasFixedSize(true)
            setItemViewCacheSize(24)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupInteractions() {
        binding.homeSearchBar.setOnClickListener { openDrawer(focusSearch = true) }
        binding.btnOpenDrawer.setOnClickListener { openDrawer(focusSearch = false) }
        binding.drawerCloseHandle.setOnClickListener { closeDrawer() }

        binding.btnClearSearch.setOnClickListener {
            binding.drawerSearchInput.text?.clear()
        }

        binding.drawerSearchInput.doAfterTextChanged { editable ->
            val query = editable?.toString().orEmpty()
            binding.btnClearSearch.visibility = if (query.isEmpty()) View.GONE else View.VISIBLE
            applyDrawerFilter(query)
        }

        binding.drawerSearchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val firstMatch = drawerAdapter.currentList.firstOrNull()?.app
                if (firstMatch != null) {
                    hideKeyboard()
                    launchApp(firstMatch)
                }
                true
            } else {
                false
            }
        }

        val homeSwipeDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    if (e1 == null || isDrawerOpen) return false
                    val dy = e2.y - e1.y
                    val dx = e2.x - e1.x
                    val canScrollDown = binding.dockRecyclerView.canScrollVertically(1)
                    if (!canScrollDown && dy < -80 && abs(dy) > abs(dx) && velocityY < -500f) {
                        openDrawer(focusSearch = false)
                        return true
                    }
                    return false
                }
            }
        )

        binding.homeWallpaperArea.setOnTouchListener { _, event ->
            homeSwipeDetector.onTouchEvent(event)
            true
        }

        binding.homeDockContainer.setOnTouchListener { _, event ->
            homeSwipeDetector.onTouchEvent(event)
            true
        }

        binding.dockRecyclerView.addOnItemTouchListener(
            object : RecyclerView.SimpleOnItemTouchListener() {
                override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                    return homeSwipeDetector.onTouchEvent(e)
                }
            }
        )

        val drawerSwipeDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    if (e1 == null || !isDrawerOpen) return false
                    val dy = e2.y - e1.y
                    val dx = e2.x - e1.x
                    val atTop = !binding.drawerRecyclerView.canScrollVertically(-1)
                    if (atTop && dy > 100 && abs(dy) > abs(dx) && velocityY > 600f) {
                        closeDrawer()
                        return true
                    }
                    return false
                }
            }
        )

        binding.drawerRecyclerView.setOnTouchListener { _, event ->
            drawerSwipeDetector.onTouchEvent(event)
            false
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (isDrawerOpen) {
                        closeDrawer()
                    }
                }
            }
        )
    }

    private fun reloadApps() {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val loaded = repository.loadInstalledApps()
            allApps = loaded
            allDrawerSlots = loaded.map { HomeGridSlot(it.componentKey, it) }

            pinnedStore.seedDefaultsIfNeeded(loaded, packageManager, initialDockSeedCount)
            pinnedStore.pruneMissing(loaded.mapTo(HashSet(loaded.size)) { it.componentKey })

            refreshDock()
            applyDrawerFilter(binding.drawerSearchInput.text?.toString().orEmpty())
        }
    }

    private fun refreshDock() {
        val appByKey = allApps.associateBy { it.componentKey }
        val pinnedApps = pinnedStore.getPinnedKeys().mapNotNull { appByKey[it] }
        val arrangedApps = HomeGridOrder.arrangeBottomUp(pinnedApps, homeColumns)

        dockAdapter.submitList(arrangedApps) {
            if (arrangedApps.isNotEmpty()) {
                binding.dockRecyclerView.scrollToPosition(arrangedApps.lastIndex)
            }
        }
        val hasPinned = arrangedApps.isNotEmpty()
        binding.dockRecyclerView.visibility = if (hasPinned) View.VISIBLE else View.GONE
        binding.emptyDockHint.visibility = if (hasPinned) View.GONE else View.VISIBLE
    }

    private fun applyDrawerFilter(query: String) {
        val filtered = AppFilter.filterSlots(allDrawerSlots, query)
        drawerAdapter.submitList(filtered)
        binding.emptySearchText.visibility =
            if (allDrawerSlots.isNotEmpty() && filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun openDrawer(focusSearch: Boolean) {
        if (isDrawerOpen) {
            if (focusSearch) focusSearchInput()
            return
        }
        isDrawerOpen = true
        binding.drawerContainer.apply {
            animate().cancel()
            alpha = 0f
            translationY = 48f
            visibility = View.VISIBLE
            animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(150L)
                .withLayer()
                .start()
        }
        binding.drawerRecyclerView.scrollToPosition(0)
        updateSystemBarsAppearance(drawerVisible = true)

        if (focusSearch) {
            focusSearchInput()
        } else {
            hideKeyboard()
        }
    }

    private fun closeDrawer() {
        if (!isDrawerOpen) return
        isDrawerOpen = false
        hideKeyboard()
        binding.drawerSearchInput.text?.clear()
        binding.drawerSearchInput.clearFocus()
        updateSystemBarsAppearance(drawerVisible = false)

        binding.drawerContainer.apply {
            animate().cancel()
            animate()
                .alpha(0f)
                .translationY(48f)
                .setDuration(120L)
                .withLayer()
                .withEndAction {
                    if (!isDrawerOpen) {
                        visibility = View.GONE
                        alpha = 1f
                        translationY = 0f
                    }
                }
                .start()
        }
    }

    private fun focusSearchInput() {
        binding.drawerSearchInput.requestFocus()
        binding.drawerSearchInput.post {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(binding.drawerSearchInput, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.drawerSearchInput.windowToken, 0)
    }

    private fun launchApp(app: AppEntry) {
        try {
            startActivity(app.toLaunchIntent())
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                getString(R.string.app_launch_error, app.label),
                Toast.LENGTH_SHORT
            ).show()
        } catch (_: SecurityException) {
            Toast.makeText(
                this,
                getString(R.string.app_launch_error, app.label),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun showAppMenu(app: AppEntry, anchor: View) {
        val popup = PopupMenu(this, anchor)
        val isPinned = pinnedStore.isPinned(app.componentKey)

        popup.menu.add(
            Menu.NONE,
            MENU_PIN_TOGGLE,
            0,
            if (isPinned) R.string.action_unpin_from_home else R.string.action_pin_to_home
        )
        popup.menu.add(Menu.NONE, MENU_APP_INFO, 1, R.string.action_app_info)
        if (!app.isSystemApp) {
            popup.menu.add(Menu.NONE, MENU_UNINSTALL, 2, R.string.action_uninstall)
        }

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_PIN_TOGGLE -> {
                    if (isPinned) {
                        pinnedStore.unpin(app.componentKey)
                    } else {
                        pinnedStore.pin(app.componentKey)
                    }
                    refreshDock()
                    true
                }

                MENU_APP_INFO -> {
                    openAppInfo(app.packageName)
                    true
                }

                MENU_UNINSTALL -> {
                    requestUninstall(app.packageName)
                    true
                }

                else -> false
            }
        }
        popup.show()
    }

    private fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Ignored on stripped-down devices without Settings activity
        }
    }

    private fun requestUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.app_uninstall_error, Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.app_uninstall_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateSystemBarsAppearance(drawerVisible: Boolean) {
        val nightModeFlags = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isDarkMode = nightModeFlags == Configuration.UI_MODE_NIGHT_YES
        val useLightBars = drawerVisible && !isDarkMode
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = useLightBars
            isAppearanceLightNavigationBars = useLightBars
        }
    }

    private fun registerPackageReceiver() {
        if (isReceiverRegistered) return
        ContextCompat.registerReceiver(
            this,
            packageReceiver,
            PackageChangeReceiver.createIntentFilter(),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isReceiverRegistered = true
    }

    private fun unregisterPackageReceiver() {
        if (!isReceiverRegistered) return
        unregisterReceiver(packageReceiver)
        isReceiverRegistered = false
    }

    private companion object {
        const val MENU_PIN_TOGGLE = 1
        const val MENU_APP_INFO = 2
        const val MENU_UNINSTALL = 3
    }
}
