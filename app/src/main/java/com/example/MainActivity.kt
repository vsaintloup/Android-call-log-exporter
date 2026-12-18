package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.csv.LocalCsvStorage
import com.example.data.AppDatabase
import com.example.data.CallLogRepository
import com.example.data.ExportRecord
import com.example.data.SystemCallLogReader
import com.example.ui.screens.CallEntrySheet
import com.example.ui.screens.CallLogsScreen
import com.example.ui.screens.CsvPreviewDialog
import com.example.ui.screens.ExportStudioScreen
import com.example.ui.screens.SavedExportsScreen
import com.example.ui.state.CallLedgerViewModel
import com.example.ui.theme.CallLedgerTheme
import kotlinx.coroutines.launch

const val ROUTE_LOGS = "logs"
const val ROUTE_EXPORT = "export"
const val ROUTE_SAVED = "saved"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val repository = CallLogRepository(db.callLogDao(), db.exportRecordDao())
        val storage = LocalCsvStorage(applicationContext)
        val systemCallLogReader = SystemCallLogReader(applicationContext)
        val factory = CallLedgerViewModel.Factory(repository, storage, systemCallLogReader)

        setContent {
            CallLedgerTheme {
                CallLedgerApp(
                    viewModel = viewModel(factory = factory),
                    storage = storage
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallLedgerApp(
    viewModel: CallLedgerViewModel,
    storage: LocalCsvStorage
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LOGS

    var pendingSuggestedName by remember { mutableStateOf("call_logs.csv") }
    var pendingCopyRecord by remember { mutableStateOf<ExportRecord?>(null) }
    var requestedPermissionOnLaunch by rememberSaveable { mutableStateOf(false) }

    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onCallLogPermissionResult(granted)
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importCsvFromUri(it) }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { viewModel.saveExportToDeviceUri(it, pendingSuggestedName) }
    }

    val copyCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val record = pendingCopyRecord
        pendingCopyRecord = null
        if (uri != null && record != null) {
            viewModel.copyExportRecordToUri(record, uri)
        }
    }

    LaunchedEffect(Unit) {
        if (!uiState.hasCallLogPermission && !requestedPermissionOnLaunch) {
            requestedPermissionOnLaunch = true
            callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncPermissionStateOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun launchDialer(contactName: String, phoneNumber: String) {
        val clean = phoneNumber.trim()
        if (clean.isEmpty()) return
        viewModel.startQuickDialTimer(contactName, clean)
        viewModel.closeEntrySheet()
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(clean)}"))
        runCatching { context.startActivity(dialIntent) }
            .onFailure {
                viewModel.cancelQuickDialTimer()
                scope.launch { snackbarHostState.showSnackbar("No dialer app available on this device.") }
            }
    }

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val tabs = remember {
        listOf(
            NavTab(ROUTE_LOGS, R.string.nav_logs, Icons.Filled.Call, Icons.Outlined.Call, "nav_logs_tab"),
            NavTab(ROUTE_EXPORT, R.string.nav_export, Icons.Filled.Download, Icons.Outlined.Download, "nav_export_tab"),
            NavTab(ROUTE_SAVED, R.string.nav_saved, Icons.Filled.Folder, Icons.Outlined.Folder, "nav_saved_tab")
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = stringResource(id = R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentRoute == ROUTE_LOGS) {
                    ExtendedFloatingActionButton(
                        onClick = { viewModel.openNewEntrySheet() },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text(stringResource(id = R.string.action_log_call)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_log_call")
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(id = tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(id = tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(id = tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(id = tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_LOGS,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_LOGS) {
                        CallLogsScreen(
                            uiState = uiState,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectTypeFilter = viewModel::selectTypeFilter,
                            onSelectDateRange = viewModel::selectDateRangeFilter,
                            onToggleSelect = viewModel::toggleCallSelection,
                            onSelectAllFiltered = viewModel::selectAllFiltered,
                            onClearSelection = viewModel::clearSelection,
                            onDeleteSelected = viewModel::deleteSelectedCalls,
                            onExportSelected = {
                                viewModel.prepareExportForSelected()
                                navigateToTab(ROUTE_EXPORT)
                            },
                            onOpenNewEntry = { viewModel.openNewEntrySheet() },
                            onOpenEditEntry = viewModel::openEditEntrySheet,
                            onQuickDial = ::launchDialer,
                            onFinishQuickDial = viewModel::finishQuickDialAndOpenLog,
                            onCancelQuickDial = viewModel::cancelQuickDialTimer,
                            onImportCsvClick = {
                                importCsvLauncher.launch(
                                    arrayOf(
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "text/tab-separated-values",
                                        "text/plain",
                                        "*/*"
                                    )
                                )
                            },
                            onGoToExportTab = { navigateToTab(ROUTE_EXPORT) },
                            onRequestCallLogPermission = {
                                callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
                            },
                            onOpenAppSettings = ::openAppSettings,
                            onRefreshSystemCalls = { viewModel.refreshSystemCallLogs(showFeedback = true) }
                        )
                    }

                    composable(ROUTE_EXPORT) {
                        ExportStudioScreen(
                            uiState = uiState,
                            onSetScope = viewModel::setExportScope,
                            onToggleColumn = viewModel::toggleExportColumn,
                            onSetDelimiter = viewModel::setExportDelimiter,
                            onSetIncludeHeader = viewModel::setIncludeHeader,
                            onSetIncludeBom = viewModel::setIncludeUtf8Bom,
                            onOpenFullPreview = viewModel::openFullCsvPreview,
                            onSaveToDeviceFolder = {
                                val suggested = viewModel.suggestExportFileName()
                                pendingSuggestedName = suggested
                                createCsvLauncher.launch(suggested)
                            },
                            onSaveToLocalVault = viewModel::saveExportToLocalVault
                        )
                    }

                    composable(ROUTE_SAVED) {
                        SavedExportsScreen(
                            records = uiState.exportRecords,
                            onInspectRecord = viewModel::inspectSavedExport,
                            onSaveCopyToFolder = { record ->
                                pendingCopyRecord = record
                                copyCsvLauncher.launch(record.fileName)
                            },
                            onShareRecord = { record ->
                                val localPath = record.localFilePath
                                if (localPath == null) {
                                    scope.launch { snackbarHostState.showSnackbar("Local file unavailable to share.") }
                                } else {
                                    val shareIntent = storage.buildShareIntent(localPath, record.fileName)
                                    if (shareIntent != null) {
                                        context.startActivity(Intent.createChooser(shareIntent, "Share ${record.fileName}"))
                                    } else {
                                        scope.launch { snackbarHostState.showSnackbar("File missing on device.") }
                                    }
                                }
                            },
                            onDeleteRecord = viewModel::deleteExportRecord,
                            onGoToExportStudio = { navigateToTab(ROUTE_EXPORT) }
                        )
                    }
                }
            }
        }
    }

    uiState.entryDraft?.let { draft ->
        CallEntrySheet(
            draft = draft,
            onDismiss = viewModel::closeEntrySheet,
            onSave = viewModel::saveEntry,
            onDelete = if (draft.existingId != 0L) viewModel::deleteCall else null,
            onDialAndTrack = { name, number ->
                launchDialer(name, number)
            }
        )
    }

    uiState.csvPreviewDialog?.let { preview ->
        CsvPreviewDialog(
            preview = preview,
            onDismiss = viewModel::closeCsvPreviewDialog
        )
    }
}
