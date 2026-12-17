package com.example.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.LedgerCard
import com.example.core.design.StatusBadge
import com.example.di.AppContainer
import com.example.feature.accounting.AccountingHubScreen
import com.example.feature.accounting.AccountingHubViewModel
import com.example.feature.accounting.ChartOfAccountsScreen
import com.example.feature.accounting.ChartOfAccountsViewModel
import com.example.feature.accounting.GeneralLedgerScreen
import com.example.feature.accounting.GeneralLedgerViewModel
import com.example.feature.accounting.JournalDetailScreen
import com.example.feature.accounting.JournalDetailViewModel
import com.example.feature.accounting.JournalEditorScreen
import com.example.feature.accounting.JournalEditorViewModel
import com.example.feature.accounting.JournalListScreen
import com.example.feature.accounting.JournalListViewModel
import com.example.feature.accounting.TrialBalanceScreen
import com.example.feature.accounting.TrialBalanceViewModel
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.dashboard.DashboardViewModel
import com.example.feature.modules.ModulesHubScreen
import com.example.feature.security.OfficeSecurityScreen
import com.example.feature.security.SecurityViewModel
import com.example.feature.workspace.CompanyDetailScreen
import com.example.feature.workspace.CompanyDetailViewModel
import com.example.feature.workspace.CompanyFormScreen
import com.example.feature.workspace.CompanyFormViewModel
import com.example.feature.workspace.WorkspaceViewModel
import com.example.feature.workspace.WorkspacesScreen

private data class TopLevelDestination(
    val route: AccountantRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = AccountantRoute.Overview,
        labelRes = R.string.nav_overview,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_tab_overview",
    ),
    TopLevelDestination(
        route = AccountantRoute.Workspaces,
        labelRes = R.string.nav_workspaces,
        selectedIcon = Icons.Filled.Business,
        unselectedIcon = Icons.Outlined.Business,
        testTag = "nav_tab_workspaces",
    ),
    TopLevelDestination(
        route = AccountantRoute.Accounting,
        labelRes = R.string.nav_accounting,
        selectedIcon = Icons.Filled.Book,
        unselectedIcon = Icons.Outlined.Book,
        testTag = "nav_tab_accounting",
    ),
    TopLevelDestination(
        route = AccountantRoute.Modules,
        labelRes = R.string.nav_modules,
        selectedIcon = Icons.Filled.Apps,
        unselectedIcon = Icons.Outlined.Apps,
        testTag = "nav_tab_modules",
    ),
    TopLevelDestination(
        route = AccountantRoute.Security,
        labelRes = R.string.nav_security,
        selectedIcon = Icons.Filled.Security,
        unselectedIcon = Icons.Outlined.Security,
        testTag = "nav_tab_security",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountantShell(
    container: AppContainer,
    onLockWorkspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(
            authRepository = container.ownerAuthRepository,
            companyRepository = container.companyRepository,
            auditRepository = container.auditRepository,
            reportService = container.accountingReportService,
        ),
    )
    val workspaceViewModel: WorkspaceViewModel = viewModel(
        factory = WorkspaceViewModel.Factory(container.companyRepository),
    )
    val accountingHubViewModel: AccountingHubViewModel = viewModel(
        factory = AccountingHubViewModel.Factory(
            companyRepository = container.companyRepository,
            chartRepository = container.chartOfAccountsRepository,
            journalRepository = container.journalRepository,
        ),
    )
    val securityViewModel: SecurityViewModel = viewModel(
        factory = SecurityViewModel.Factory(
            authRepository = container.ownerAuthRepository,
            auditRepository = container.auditRepository,
        ),
    )

    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val workspaceState by workspaceViewModel.uiState.collectAsStateWithLifecycle()
    val accountingHubState by accountingHubViewModel.uiState.collectAsStateWithLifecycle()
    val securityState by securityViewModel.uiState.collectAsStateWithLifecycle()

    var showSwitcherSheet by remember { mutableStateOf(false) }

    fun navigateTopLevel(route: AccountantRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isTopLevelRoute = topLevelDestinations.any { dest ->
        currentDestination?.hasRoute(dest.route::class) == true
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && isTopLevelRoute) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    Spacer(modifier = Modifier.size(12.dp))
                    topLevelDestinations.forEach { dest ->
                        val selected = currentDestination?.hasRoute(dest.route::class) == true
                        val label = stringResource(dest.labelRes)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = label,
                                )
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag(dest.testTag),
                        )
                    }
                }
                VerticalDivider(color = AccountantTheme.colors.border)
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    if (isTopLevelRoute) {
                        val active = dashboardState.activeWorkspace
                        Column {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showSwitcherSheet = true }
                                            .padding(vertical = 4.dp, horizontal = 2.dp),
                                    ) {
                                        Image(
                                            painter = painterResource(
                                                id = R.drawable.ic_accountant_emblem_1797518157034,
                                            ),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.app_name),
                                                style = MaterialTheme.typography.titleLarge,
                                            )
                                            Text(
                                                text = if (active != null) {
                                                    "${active.company.displayName} (${active.company.code})"
                                                } else {
                                                    stringResource(R.string.dashboard_no_workspace)
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (active != null) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    AccountantTheme.colors.textSecondary
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.testTag("topbar_active_workspace_label"),
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { showSwitcherSheet = true },
                                        modifier = Modifier.testTag("topbar_switch_workspace_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SwapHoriz,
                                            contentDescription = "Switch Workspace",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    IconButton(
                                        onClick = onLockWorkspace,
                                        modifier = Modifier.testTag("lock_workspace_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = stringResource(R.string.auth_lock_action),
                                            tint = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                },
                            )
                            HorizontalDivider(color = AccountantTheme.colors.border)
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && isTopLevelRoute) {
                        Column {
                            HorizontalDivider(color = AccountantTheme.colors.border)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                topLevelDestinations.forEach { dest ->
                                    val selected = currentDestination?.hasRoute(dest.route::class) == true
                                    val label = stringResource(dest.labelRes)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = label,
                                            )
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AccountantRoute.Overview,
                        modifier = Modifier
                            .widthIn(max = 1120.dp)
                            .fillMaxSize(),
                    ) {
                        composable<AccountantRoute.Overview> {
                            DashboardScreen(
                                uiState = dashboardState,
                                onNavigateToWorkspaces = { navigateTopLevel(AccountantRoute.Workspaces) },
                                onNavigateToAccounting = { navigateTopLevel(AccountantRoute.Accounting) },
                                onCreateCompany = { navController.navigate(AccountantRoute.CompanyCreate) },
                                onOpenWorkspaceDetail = { id ->
                                    navController.navigate(AccountantRoute.CompanyDetail(id))
                                },
                                onOpenWorkspaceSwitcher = { showSwitcherSheet = true },
                                onNavigateToModules = { navigateTopLevel(AccountantRoute.Modules) },
                                onNavigateToSecurity = { navigateTopLevel(AccountantRoute.Security) },
                            )
                        }
                        composable<AccountantRoute.Workspaces> {
                            WorkspacesScreen(
                                uiState = workspaceState,
                                onSearchQueryChanged = workspaceViewModel::onSearchQueryChanged,
                                onFilterChanged = workspaceViewModel::onFilterChanged,
                                onCreateCompany = { navController.navigate(AccountantRoute.CompanyCreate) },
                                onOpenCompanyDetail = { id ->
                                    navController.navigate(AccountantRoute.CompanyDetail(id))
                                },
                                onSelectWorkspace = workspaceViewModel::switchWorkspace,
                                onArchiveCompany = workspaceViewModel::archiveCompany,
                                onRestoreCompany = workspaceViewModel::restoreCompany,
                                onClearFeedback = workspaceViewModel::clearFeedback,
                            )
                        }
                        composable<AccountantRoute.Accounting> {
                            AccountingHubScreen(
                                uiState = accountingHubState,
                                onOpenChartOfAccounts = { cid ->
                                    navController.navigate(AccountantRoute.ChartOfAccounts(cid))
                                },
                                onOpenJournals = { cid ->
                                    navController.navigate(AccountantRoute.JournalList(cid))
                                },
                                onCreateJournal = { cid ->
                                    navController.navigate(AccountantRoute.JournalEditor(cid, null))
                                },
                                onOpenGeneralLedger = { cid ->
                                    navController.navigate(AccountantRoute.GeneralLedger(cid, null))
                                },
                                onOpenTrialBalance = { cid ->
                                    navController.navigate(AccountantRoute.TrialBalance(cid))
                                },
                                onOpenCompanyPeriods = { cid ->
                                    navController.navigate(AccountantRoute.CompanyDetail(cid))
                                },
                                onSwitchWorkspace = { showSwitcherSheet = true },
                                onCreateCompany = { navController.navigate(AccountantRoute.CompanyCreate) },
                            )
                        }
                        composable<AccountantRoute.Modules> {
                            ModulesHubScreen()
                        }
                        composable<AccountantRoute.Security> {
                            OfficeSecurityScreen(
                                uiState = securityState,
                                onRunIntegrityCheck = securityViewModel::runIntegrityCheck,
                                onBiometricChanged = securityViewModel::setBiometricEnabled,
                                onAutoLockMinutesChanged = securityViewModel::setAutoLockMinutes,
                                onChangePin = securityViewModel::changePin,
                                onClearPinMessage = securityViewModel::clearPinMessage,
                                onLockNow = onLockWorkspace,
                            )
                        }
                        composable<AccountantRoute.CompanyCreate> {
                            val formVm: CompanyFormViewModel = viewModel(
                                factory = CompanyFormViewModel.Factory(
                                    companyRepository = container.companyRepository,
                                    editingCompanyId = null,
                                ),
                            )
                            val formState by formVm.uiState.collectAsStateWithLifecycle()
                            CompanyFormScreen(
                                uiState = formState,
                                onUpdateDraft = formVm::updateDraft,
                                onSave = formVm::save,
                                onNavigateBack = { navController.popBackStack() },
                                onSaved = { createdId ->
                                    navController.navigate(AccountantRoute.CompanyDetail(createdId)) {
                                        popUpTo(AccountantRoute.CompanyCreate) { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable<AccountantRoute.CompanyEdit> { entry ->
                            val route = entry.toRoute<AccountantRoute.CompanyEdit>()
                            val formVm: CompanyFormViewModel = viewModel(
                                key = "edit_${route.companyId}",
                                factory = CompanyFormViewModel.Factory(
                                    companyRepository = container.companyRepository,
                                    editingCompanyId = route.companyId,
                                ),
                            )
                            val formState by formVm.uiState.collectAsStateWithLifecycle()
                            CompanyFormScreen(
                                uiState = formState,
                                onUpdateDraft = formVm::updateDraft,
                                onSave = formVm::save,
                                onNavigateBack = { navController.popBackStack() },
                                onSaved = { navController.popBackStack() },
                            )
                        }
                        composable<AccountantRoute.CompanyDetail> { entry ->
                            val route = entry.toRoute<AccountantRoute.CompanyDetail>()
                            val detailVm: CompanyDetailViewModel = viewModel(
                                key = "detail_${route.companyId}",
                                factory = CompanyDetailViewModel.Factory(
                                    companyId = route.companyId,
                                    companyRepository = container.companyRepository,
                                    postingEngine = container.accountingPostingEngine,
                                    journalRepository = container.journalRepository,
                                    auditRepository = container.auditRepository,
                                ),
                            )
                            val detailState by detailVm.uiState.collectAsStateWithLifecycle()
                            CompanyDetailScreen(
                                uiState = detailState,
                                onNavigateBack = { navController.popBackStack() },
                                onEditCompany = {
                                    navController.navigate(AccountantRoute.CompanyEdit(route.companyId))
                                },
                                onSwitchToWorkspace = detailVm::switchToThisWorkspace,
                                onArchiveCompany = detailVm::archiveCompany,
                                onRestoreCompany = detailVm::restoreCompany,
                                onAttemptDelete = detailVm::attemptDelete,
                                onCreatePeriod = detailVm::createPeriod,
                                onClosePeriod = detailVm::closePeriod,
                                onReopenPeriod = detailVm::reopenPeriod,
                                onSaveTaxProfile = detailVm::saveTaxProfile,
                                onOpenChartOfAccounts = {
                                    navController.navigate(AccountantRoute.ChartOfAccounts(route.companyId))
                                },
                                onOpenJournals = {
                                    navController.navigate(AccountantRoute.JournalList(route.companyId))
                                },
                                onOpenTrialBalance = {
                                    navController.navigate(AccountantRoute.TrialBalance(route.companyId))
                                },
                                onClearFeedback = detailVm::clearFeedback,
                            )
                        }
                        composable<AccountantRoute.ChartOfAccounts> { entry ->
                            val route = entry.toRoute<AccountantRoute.ChartOfAccounts>()
                            val coaVm: ChartOfAccountsViewModel = viewModel(
                                key = "coa_${route.companyId}",
                                factory = ChartOfAccountsViewModel.Factory(
                                    companyId = route.companyId,
                                    companyRepository = container.companyRepository,
                                    chartRepository = container.chartOfAccountsRepository,
                                ),
                            )
                            val coaState by coaVm.uiState.collectAsStateWithLifecycle()
                            ChartOfAccountsScreen(
                                uiState = coaState,
                                onNavigateBack = { navController.popBackStack() },
                                onSearchQueryChanged = coaVm::onSearchQueryChanged,
                                onTypeFilterChanged = coaVm::onTypeFilterChanged,
                                onIncludeInactiveChanged = coaVm::onIncludeInactiveChanged,
                                onInitializeStarterChart = coaVm::initializeStarterChart,
                                onSaveAccount = coaVm::saveAccount,
                                onSetAccountActive = coaVm::setAccountActive,
                                onDeleteAccount = coaVm::deleteAccount,
                                onOpenGeneralLedger = { accountId ->
                                    navController.navigate(AccountantRoute.GeneralLedger(route.companyId, accountId))
                                },
                                onClearFeedback = coaVm::clearFeedback,
                            )
                        }
                        composable<AccountantRoute.JournalList> { entry ->
                            val route = entry.toRoute<AccountantRoute.JournalList>()
                            val listVm: JournalListViewModel = viewModel(
                                key = "jlist_${route.companyId}",
                                factory = JournalListViewModel.Factory(
                                    companyId = route.companyId,
                                    companyRepository = container.companyRepository,
                                    journalRepository = container.journalRepository,
                                ),
                            )
                            val listState by listVm.uiState.collectAsStateWithLifecycle()
                            JournalListScreen(
                                uiState = listState,
                                onNavigateBack = { navController.popBackStack() },
                                onSearchQueryChanged = listVm::onSearchQueryChanged,
                                onStatusFilterChanged = listVm::onStatusFilterChanged,
                                onCreateJournal = {
                                    navController.navigate(AccountantRoute.JournalEditor(route.companyId, null))
                                },
                                onOpenDraft = { journalId ->
                                    navController.navigate(AccountantRoute.JournalEditor(route.companyId, journalId))
                                },
                                onOpenDetail = { journalId ->
                                    navController.navigate(AccountantRoute.JournalDetail(route.companyId, journalId))
                                },
                            )
                        }
                        composable<AccountantRoute.JournalEditor> { entry ->
                            val route = entry.toRoute<AccountantRoute.JournalEditor>()
                            val editorVm: JournalEditorViewModel = viewModel(
                                key = "jedit_${route.companyId}_${route.journalId ?: "new"}",
                                factory = JournalEditorViewModel.Factory(
                                    companyId = route.companyId,
                                    journalId = route.journalId,
                                    companyRepository = container.companyRepository,
                                    chartRepository = container.chartOfAccountsRepository,
                                    journalRepository = container.journalRepository,
                                    postingEngine = container.accountingPostingEngine,
                                ),
                            )
                            val editorState by editorVm.uiState.collectAsStateWithLifecycle()
                            JournalEditorScreen(
                                uiState = editorState,
                                onNavigateBack = { navController.popBackStack() },
                                onPeriodSelected = editorVm::onPeriodSelected,
                                onDateChanged = editorVm::onDateChanged,
                                onDescriptionChanged = editorVm::onDescriptionChanged,
                                onReferenceChanged = editorVm::onReferenceChanged,
                                onSourceTypeChanged = editorVm::onSourceTypeChanged,
                                onAddLine = editorVm::addLine,
                                onRemoveLine = editorVm::removeLine,
                                onUpdateLineAccount = editorVm::updateLineAccount,
                                onUpdateLineDescription = editorVm::updateLineDescription,
                                onUpdateLineDebit = editorVm::updateLineDebit,
                                onUpdateLineCredit = editorVm::updateLineCredit,
                                onValidate = editorVm::validateCurrentDraft,
                                onSaveDraft = editorVm::saveDraft,
                                onPostJournal = editorVm::saveAndPost,
                                onDeleteDraft = editorVm::deleteDraft,
                                onClearFeedback = editorVm::clearFeedback,
                                onPostedSuccess = { postedId ->
                                    navController.navigate(AccountantRoute.JournalDetail(route.companyId, postedId)) {
                                        popUpTo(AccountantRoute.JournalEditor(route.companyId, route.journalId)) {
                                            inclusive = true
                                        }
                                    }
                                },
                            )
                        }
                        composable<AccountantRoute.JournalDetail> { entry ->
                            val route = entry.toRoute<AccountantRoute.JournalDetail>()
                            val detailVm: JournalDetailViewModel = viewModel(
                                key = "jdetail_${route.companyId}_${route.journalId}",
                                factory = JournalDetailViewModel.Factory(
                                    companyId = route.companyId,
                                    journalId = route.journalId,
                                    companyRepository = container.companyRepository,
                                    chartRepository = container.chartOfAccountsRepository,
                                    journalRepository = container.journalRepository,
                                    postingEngine = container.accountingPostingEngine,
                                ),
                            )
                            val detailState by detailVm.uiState.collectAsStateWithLifecycle()
                            JournalDetailScreen(
                                uiState = detailState,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenEditor = { jid ->
                                    navController.navigate(AccountantRoute.JournalEditor(route.companyId, jid))
                                },
                                onOpenLinkedJournal = { linkedId ->
                                    navController.navigate(AccountantRoute.JournalDetail(route.companyId, linkedId))
                                },
                                onOpenGeneralLedger = { accountId ->
                                    navController.navigate(AccountantRoute.GeneralLedger(route.companyId, accountId))
                                },
                                onReverseEntry = detailVm::reverseEntry,
                                onClearFeedback = detailVm::clearFeedback,
                            )
                        }
                        composable<AccountantRoute.GeneralLedger> { entry ->
                            val route = entry.toRoute<AccountantRoute.GeneralLedger>()
                            val glVm: GeneralLedgerViewModel = viewModel(
                                key = "gl_${route.companyId}_${route.accountId ?: "all"}",
                                factory = GeneralLedgerViewModel.Factory(
                                    companyId = route.companyId,
                                    initialAccountId = route.accountId,
                                    companyRepository = container.companyRepository,
                                    chartRepository = container.chartOfAccountsRepository,
                                    reportService = container.accountingReportService,
                                ),
                            )
                            val glState by glVm.uiState.collectAsStateWithLifecycle()
                            GeneralLedgerScreen(
                                uiState = glState,
                                onNavigateBack = { navController.popBackStack() },
                                onAccountSelected = glVm::onAccountSelected,
                                onPeriodSelected = glVm::onPeriodSelected,
                                onDateRangeChanged = glVm::onDateRangeChanged,
                                onStatusFilterChanged = glVm::onStatusFilterChanged,
                                onOpenJournalDetail = { journalId ->
                                    navController.navigate(AccountantRoute.JournalDetail(route.companyId, journalId))
                                },
                            )
                        }
                        composable<AccountantRoute.TrialBalance> { entry ->
                            val route = entry.toRoute<AccountantRoute.TrialBalance>()
                            val tbVm: TrialBalanceViewModel = viewModel(
                                key = "tb_${route.companyId}",
                                factory = TrialBalanceViewModel.Factory(
                                    companyId = route.companyId,
                                    companyRepository = container.companyRepository,
                                    reportService = container.accountingReportService,
                                ),
                            )
                            val tbState by tbVm.uiState.collectAsStateWithLifecycle()
                            TrialBalanceScreen(
                                uiState = tbState,
                                onNavigateBack = { navController.popBackStack() },
                                onPeriodSelected = tbVm::onPeriodSelected,
                                onDateRangeChanged = tbVm::onDateRangeChanged,
                                onIncludeZeroChanged = tbVm::onIncludeZeroChanged,
                                onOpenAccountLedger = { accountId ->
                                    navController.navigate(AccountantRoute.GeneralLedger(route.companyId, accountId))
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSwitcherSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSwitcherSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Switch Client Workspace",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "Active workspace isolates all company settings, accounting periods, tax profiles, and audit logs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(4.dp))

                if (dashboardState.activeWorkspaces.isEmpty()) {
                    Text(
                        text = "No active client companies yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AccountantTheme.colors.textSecondary,
                    )
                } else {
                    dashboardState.activeWorkspaces.forEach { ws ->
                        val isCurrent = ws.company.id == dashboardState.activeWorkspace?.company?.id
                        LedgerCard(
                            onClick = {
                                dashboardViewModel.switchWorkspace(ws.company.id)
                                showSwitcherSheet = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("switcher_option_${ws.company.code}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ws.company.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "${ws.company.code} • ${ws.company.baseCurrencyCode}",
                                        style = AccountantTextStyles.NumericCode,
                                        color = AccountantTheme.colors.textSecondary,
                                    )
                                }
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = AccountantTheme.colors.success,
                                    )
                                } else {
                                    StatusBadge(text = "Select", tone = BadgeTone.Primary)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        showSwitcherSheet = false
                        navController.navigate(AccountantRoute.CompanyCreate)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create New Company")
                }
            }
        }
    }
}
