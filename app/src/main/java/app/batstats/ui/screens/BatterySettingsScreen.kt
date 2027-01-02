package app.batstats.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.batstats.R
import app.batstats.battery.BatteryGraph
import app.batstats.battery.util.BatteryCurrentReader
import app.batstats.settings.AppSettings
import app.batstats.settings.AppSettingsSchema
import app.batstats.settings.Data
import app.batstats.settings.Display
import app.batstats.settings.General
import app.batstats.settings.Notifications
import app.batstats.viewmodel.SettingsViewModel
import io.github.mlmgames.settings.core.SettingField
import io.github.mlmgames.settings.core.SettingMeta
import io.github.mlmgames.settings.core.backup.ImportResult
import io.github.mlmgames.settings.core.resources.StringResourceProvider
import io.github.mlmgames.settings.core.types.Dropdown
import io.github.mlmgames.settings.core.types.Slider
import io.github.mlmgames.settings.core.types.Toggle
import io.github.mlmgames.settings.ui.ProvideStringResources
import io.github.mlmgames.settings.ui.components.SettingsAction
import io.github.mlmgames.settings.ui.components.SettingsItem
import io.github.mlmgames.settings.ui.components.SettingsSection
import io.github.mlmgames.settings.ui.components.SettingsToggle
import io.github.mlmgames.settings.ui.dialogs.DropdownSettingDialog
import io.github.mlmgames.settings.ui.dialogs.SliderSettingDialog
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import kotlin.reflect.KClass

private data class SettingsCategory(val category: KClass<*>, val key: String, val titleRes: Int)

private val SETTINGS_CATEGORIES = listOf(
    SettingsCategory(General::class, "general", R.string.category_general),
    SettingsCategory(Notifications::class, "notifications", R.string.category_notifications),
    SettingsCategory(Display::class, "display", R.string.category_display),
    SettingsCategory(Data::class, "data", R.string.category_data)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatterySettingsScreen(
    onBack: () -> Unit,
    onExportData: () -> Unit,
    initialCategory: String? = null,
    vm: SettingsViewModel = koinViewModel(),
    stringProvider: StringResourceProvider = koinInject(),
    currentReader: BatteryCurrentReader = koinInject()
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val suggestedMultiplier by currentReader.suggestedMultiplierIndex.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val snackbarHost = remember { SnackbarHostState() }

    var showResetDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    var showDropdown by remember { mutableStateOf(false) }
    var showSlider by remember { mutableStateOf(false) }
    var currentField by remember { mutableStateOf<SettingField<AppSettings, *>?>(null) }

    val schema = AppSettingsSchema
    val grouped = remember { schema.groupedByCategory() }

    // Launcher for exporting settings (backup)
    val createSettingsBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val message = vm.exportToFile(uri)
                snackbarHost.showSnackbar(message)
            }
        }
    }

    val listState = rememberLazyListState()

    LaunchedEffect(initialCategory) {
        if (initialCategory != null) {
            val idx = SETTINGS_CATEGORIES.indexOfFirst { it.key == initialCategory }
            if (idx >= 0) {
                val target = idx * 2
                // delay to allow LazyColumn to be composed
                kotlinx.coroutines.delay(100)
                listState.animateScrollToItem(target)
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.batstats))
                        Text(
                            stringResource(R.string.customize_behavior),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { createSettingsBackup.launch("BatStats_Settings_Backup.json") }) {
                        Icon(Icons.Outlined.Backup, contentDescription = stringResource(R.string.export_settings))
                    }
                    IconButton(onClick = { showImportDialog = true }) {
                        Icon(Icons.Outlined.Restore, contentDescription = stringResource(R.string.import_settings_desc))
                    }
                    IconButton(onClick = { showResetDialog = true }) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = stringResource(R.string.reset_settings_desc))
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) }
    ) { padding ->
        ProvideStringResources(stringProvider) {
            LazyColumn(
                state = listState,
                modifier = Modifier.padding(padding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SETTINGS_CATEGORIES.forEach { entry ->
                    val fields = grouped[entry.category].orEmpty()
                    if (fields.isEmpty()) return@forEach

                    item(key = "header_${entry.key}") {
                        Text(
                            text = stringResource(entry.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    item(key = "section_${entry.key}") {
                        SettingsSection(title = "") {
                            fields.forEach { field ->
                                val meta = field.meta ?: return@forEach
                                val enabled = schema.isEnabled(settings, field)

                                RenderSettingField(
                                    field = field,
                                    meta = meta,
                                    settings = settings,
                                    enabled = enabled,
                                    stringProvider = stringProvider,
                                    onToggle = { value ->
                                        vm.updateSetting(field.name, value)
                                    },
                                    onOpenDropdown = {
                                        currentField = field
                                        showDropdown = true
                                    },
                                    onOpenSlider = {
                                        currentField = field
                                        showSlider = true
                                    }
                                )
                            }

                            val suggestion = suggestedMultiplier
                            if (entry.category == General::class && suggestion != null &&
                                suggestion != settings.currentMultiplierIndex
                            ) {
                                SettingsAction(
                                    title = stringResource(
                                        R.string.current_multiplier_suggestion,
                                        stringArrayResource(R.array.current_multiplier_options)[suggestion]
                                    ),
                                    description = stringResource(R.string.current_multiplier_suggestion_desc),
                                    onClick = {
                                        vm.updateSetting(AppSettings::currentMultiplierIndex.name, suggestion)
                                    }
                                )
                            }

                            if (entry.category == Data::class) {
                                SettingsAction(
                                    title = stringResource(R.string.export_battery_data),
                                    description = stringResource(R.string.export_battery_data_desc),
                                    onClick = onExportData
                                )

                                SettingsAction(
                                    title = stringResource(R.string.clear_all_data_action),
                                    description = stringResource(R.string.clear_all_data_action_desc),
                                    onClick = { showClearDataDialog = true }
                                )
                            }
                        }
                    }
                }

            }
        }
    }

    ProvideStringResources(stringProvider) {
        // Dropdown Dialog
        val cf = currentField
        if (showDropdown && cf?.meta != null) {
            val meta = cf.meta!!
            @Suppress("UNCHECKED_CAST")
            val anyField = cf as SettingField<AppSettings, Any?>
            val index = anyField.toUiDropdownIndex(settings) ?: 0

            val options = meta.dropdownLabels(cf, stringProvider)
            if (options.isNotEmpty()) {
                DropdownSettingDialog(
                    title = meta.resolvedTitle(stringProvider),
                    options = options,
                    selectedIndex = index,
                    onDismiss = { showDropdown = false },
                    onOptionSelected = { idx ->
                        anyField.fromUiDropdownIndex(idx)?.let { vm.updateSetting(cf.name, it) }
                        showDropdown = false
                    }
                )
            } else {
                showDropdown = false
            }
        }

        // Slider Dialog
        if (showSlider && cf?.meta != null) {
            val meta = cf.meta!!
            @Suppress("UNCHECKED_CAST")
            val anyField = cf as SettingField<AppSettings, Any?>
            val value = anyField.get(settings)

            val currentVal = when (value) {
                is Float -> value
                is Int -> value.toFloat()
                is Long -> value.toFloat()
                is Double -> value.toFloat()
                else -> 0f
            }

            SliderSettingDialog(
                title = meta.resolvedTitle(stringProvider),
                currentValue = currentVal,
                min = meta.min,
                max = meta.max,
                step = meta.step,
                onDismiss = { showSlider = false },
                onValueSelected = { v ->
                    when (value) {
                        is Float -> vm.updateSetting(cf.name, v)
                        is Int -> vm.updateSetting(cf.name, v.toInt())
                        is Long -> vm.updateSetting(cf.name, v.toLong())
                        is Double -> vm.updateSetting(cf.name, v.toDouble())
                    }
                    showSlider = false
                }
            )
        }
    }

    // Reset Dialog
    if (showResetDialog) {
        val uiSettingsResetMsg = stringResource(R.string.ui_settings_reset)
        val allSettingsResetMsg = stringResource(R.string.all_settings_reset)
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_settings)) },
            text = {
                Column {
                    Text(stringResource(R.string.choose_reset))
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.reset_ui_settings), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.reset_all_settings), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        scope.launch {
                            vm.resetUISettings()
                            snackbarHost.showSnackbar(uiSettingsResetMsg)
                            showResetDialog = false
                        }
                    }) { Text(stringResource(R.string.reset_ui)) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            scope.launch {
                                vm.resetAll()
                                snackbarHost.showSnackbar(allSettingsResetMsg)
                                showResetDialog = false
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text(stringResource(R.string.reset_all)) }
                }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    // Import Dialog
    if (showImportDialog) {
        var jsonInput by remember { mutableStateOf("") }
        val importFailedMsg = stringResource(R.string.import_failed)
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(stringResource(R.string.import_settings)) },
            text = {
                Column {
                    Text(stringResource(R.string.paste_json))
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                        placeholder = { Text(stringResource(R.string.paste_json_hint)) }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            when (val result = vm.import(jsonInput)) {
                                is ImportResult.Success -> snackbarHost.showSnackbar(
                                    context.resources.getQuantityString(
                                        R.plurals.settings_imported_count,
                                        result.appliedCount,
                                        result.appliedCount
                                    )
                                )
                                is ImportResult.Error -> snackbarHost.showSnackbar("$importFailedMsg: ${result.error}")
                            }
                            showImportDialog = false
                        }
                    },
                    enabled = jsonInput.isNotBlank()
                ) { Text(stringResource(R.string.import_action)) }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    // Clear Data Dialog
    if (showClearDataDialog) {
        val dataClearedMsg = stringResource(R.string.data_cleared)
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            icon = { Icon(Icons.Outlined.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.clear_all_data)) },
            text = { Text(stringResource(R.string.clear_data_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            BatteryGraph.repo.clearAllData()
                            snackbarHost.showSnackbar(dataClearedMsg)
                            showClearDataDialog = false
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.delete_all)) }
            },
            dismissButton = { TextButton(onClick = { showClearDataDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun RenderSettingField(
    field: SettingField<AppSettings, *>,
    meta: SettingMeta,
    settings: AppSettings,
    enabled: Boolean,
    stringProvider: StringResourceProvider,
    onToggle: (Boolean) -> Unit,
    onOpenDropdown: () -> Unit,
    onOpenSlider: () -> Unit
) {
    val title = meta.resolvedTitle(stringProvider)
    val description = meta.resolvedDescription(stringProvider).takeIf { it.isNotBlank() }
    when (meta.type) {
        Toggle::class -> {
            @Suppress("UNCHECKED_CAST")
            val boolField = field as? SettingField<AppSettings, Boolean>
            if (boolField != null) {
                SettingsToggle(
                    title = title,
                    description = description,
                    checked = boolField.get(settings),
                    enabled = enabled,
                    onCheckedChange = onToggle
                )
            }
        }
        Dropdown::class -> {
            @Suppress("UNCHECKED_CAST")
            val anyField = field as SettingField<AppSettings, Any?>
            val index = anyField.toUiDropdownIndex(settings) ?: 0
            val options = meta.dropdownLabels(field, stringProvider)
            if (options.isNotEmpty()) {
                SettingsItem(
                    title = title,
                    subtitle = options.getOrNull(index) ?: stringResource(R.string.unknown),
                    description = description,
                    enabled = enabled,
                    onClick = onOpenDropdown
                )
            }
        }
        Slider::class -> {
            val currentLocale = LocalConfiguration.current.locales[0]
            @Suppress("UNCHECKED_CAST")
            val anyField = field as SettingField<AppSettings, Any?>
            val subtitle = when (val value = anyField.get(settings)) {
                is Float, is Double -> String.format(currentLocale, "%.1f", (value as Number).toDouble())
                is Int, is Long -> value.toString()
                else -> ""
            }
            SettingsItem(
                title = title,
                subtitle = subtitle,
                description = description,
                enabled = enabled,
                onClick = onOpenSlider
            )
        }
    }
}
