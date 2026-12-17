package com.example.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AiProviderType
import com.example.domain.model.ModelPricingTier
import com.example.domain.model.ModelSpec
import com.example.domain.model.ProviderConnectionStatus
import com.example.domain.model.UserCustomProvider
import com.example.ui.theme.GlassCard
import com.example.ui.theme.MatrixBadge
import com.example.ui.theme.MatrixTheme
import com.example.ui.theme.PricingBadge
import com.example.ui.theme.SearchableModelPickerSheet

@Composable
fun SavedProviderCard(
    provider: UserCustomProvider,
    isBusy: Boolean,
    isBn: Boolean,
    onToggleEnabled: () -> Unit,
    onSelectModel: (String) -> Unit,
    onRefreshModels: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showModelPicker by remember { mutableStateOf(false) }

    val statusText = when {
        isBusy || provider.connectionStatus == ProviderConnectionStatus.CONNECTING ->
            if (isBn) "সংযোগ হচ্ছে..." else "Connecting..."
        provider.connectionStatus == ProviderConnectionStatus.CONNECTED ->
            if (isBn) "সংযুক্ত (${provider.detectedModels.size})" else "Connected (${provider.detectedModels.size})"
        provider.connectionStatus == ProviderConnectionStatus.ERROR ->
            if (isBn) "সংযোগ ত্রুটি" else "Error"
        else -> if (isBn) "অপরীক্ষিত" else "Untested"
    }
    val statusColor = when {
        isBusy || provider.connectionStatus == ProviderConnectionStatus.CONNECTING -> MatrixTheme.colors.primary
        provider.connectionStatus == ProviderConnectionStatus.CONNECTED -> MatrixTheme.colors.success
        provider.connectionStatus == ProviderConnectionStatus.ERROR -> MatrixTheme.colors.error
        else -> MatrixTheme.colors.textSecondary
    }

    val activeDetected = provider.detectedModels.firstOrNull { it.id == provider.modelName }

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = provider.providerName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MatrixTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${provider.providerType.displayName} • ${provider.baseUrl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MatrixTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = provider.enabled,
                onCheckedChange = { onToggleEnabled() }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MatrixBadge(text = statusText, color = statusColor)
            MatrixBadge(text = provider.maskedKey, color = MatrixTheme.colors.textSecondary)
            if (activeDetected != null) {
                PricingBadge(tier = activeDetected.pricingTier, isBn = isBn)
            }
        }

        if (!provider.lastError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = provider.lastError,
                style = MaterialTheme.typography.labelMedium,
                color = MatrixTheme.colors.error
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        // Searchable Detected Model Dropdown Button
        OutlinedButton(
            onClick = { showModelPicker = true },
            enabled = provider.detectedModels.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("provider_model_dropdown_${provider.id}")
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (provider.modelName.isNotBlank()) {
                        provider.modelName
                    } else if (provider.detectedModels.isNotEmpty()) {
                        if (isBn) "ডিটেক্টেড মডেল নির্বাচন করুন" else "Select detected model"
                    } else {
                        if (isBn) "কোনো মডেল পাওয়া যায়নি — রিফ্রেশ করুন" else "No models yet — tap Refresh"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Select provider model")
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRefreshModels,
                enabled = !isBusy,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("refresh_provider_${provider.id}")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.size(6.dp))
                Text(if (isBn) "টেস্ট ও রিফ্রেশ" else "Test & Refresh")
            }

            Row {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = if (isBn) "সম্পাদনা" else "Edit provider",
                        tint = MatrixTheme.colors.accent
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = if (isBn) "মুছুন" else "Delete provider",
                        tint = MatrixTheme.colors.error
                    )
                }
            }
        }
    }

    if (showModelPicker) {
        val providerModelSpecs = remember(provider) {
            provider.detectedModels.map { dm ->
                ModelSpec(
                    id = dm.id,
                    providerType = provider.providerType,
                    displayName = dm.displayName,
                    badgeBn = provider.providerName,
                    badgeEn = provider.providerName,
                    descriptionBn = dm.id,
                    descriptionEn = dm.id,
                    pricingTier = dm.pricingTier,
                    customConfigId = provider.id,
                    rawModelId = dm.id,
                    customProviderLabel = provider.providerName
                )
            }
        }
        SearchableModelPickerSheet(
            models = providerModelSpecs,
            selectedModelId = provider.modelName,
            isBn = isBn,
            isRefreshing = isBusy,
            onRefreshModels = onRefreshModels,
            onSelectModel = { spec -> onSelectModel(spec.rawModelId) },
            onDismiss = { showModelPicker = false }
        )
    }
}

@Composable
fun AddOrEditProviderDialog(
    existing: UserCustomProvider?,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        type: AiProviderType,
        baseUrl: String,
        apiKey: String,
        enabled: Boolean
    ) -> Unit
) {
    val externalTypes = remember { AiProviderType.entries.filter { !it.isBuiltInGemini } }
    var selectedType by remember(existing) {
        mutableStateOf(existing?.providerType ?: AiProviderType.OPENROUTER)
    }
    var name by remember(existing) {
        mutableStateOf(existing?.providerName ?: AiProviderType.OPENROUTER.displayName)
    }
    var baseUrl by remember(existing) {
        mutableStateOf(existing?.baseUrl ?: AiProviderType.OPENROUTER.defaultBaseUrl)
    }
    var apiKey by remember(existing) {
        mutableStateOf(existing?.apiKey.orEmpty())
    }
    var enabled by remember(existing) {
        mutableStateOf(existing?.enabled ?: true)
    }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing != null) {
                    if (isBn) "প্রোভাইডার সম্পাদনা করুন" else "Edit API Provider"
                } else {
                    if (isBn) "নতুন API প্রোভাইডার যুক্ত করুন" else "Add API Provider"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isBn) "প্রোভাইডার ধরন" else "Provider Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MatrixTheme.colors.textSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(externalTypes, key = { it.name }) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                if (existing == null) {
                                    name = type.displayName
                                    baseUrl = type.defaultBaseUrl
                                } else {
                                    baseUrl = type.defaultBaseUrl
                                }
                            },
                            label = { Text(type.displayName) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isBn) "প্রোভাইডারের নাম" else "Provider Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("provider_name_input")
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("provider_baseurl_input")
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Toggle key visibility"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("provider_apikey_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBn) "সক্রিয় রাখুন" else "Enable Provider",
                        color = MatrixTheme.colors.textPrimary
                    )
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Text(
                    text = if (isBn) {
                        "সংরক্ষণ করলে প্রোভাইডারের API থেকে উপলব্ধ সব মডেল ও মূল্য স্বয়ংক্রিয়ভাবে ডিটেক্ট হবে।"
                    } else {
                        "Saving automatically fetches available models and verified pricing from the provider API."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MatrixTheme.colors.accent
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && baseUrl.isNotBlank() && apiKey.isNotBlank(),
                onClick = {
                    onSave(existing?.id, name.trim(), selectedType, baseUrl.trim(), apiKey.trim(), enabled)
                },
                modifier = Modifier.testTag("save_provider_confirm_btn")
            ) {
                Text(if (isBn) "সংরক্ষণ ও ডিটেক্ট" else "Save & Detect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বাতিল" else "Cancel")
            }
        }
    )
}
