package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.ContactLabel
import com.example.model.CountryCallingCodes
import com.example.model.CustomFieldEntry
import com.example.model.EmailEntry
import com.example.model.PhoneEntry
import com.example.model.SocialLinkEntry
import com.example.model.SocialPlatform
import com.example.model.WebsiteEntry

@Composable
internal fun EditorSectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
internal fun PhonesEditorList(
    phones: List<PhoneEntry>,
    onChange: (List<PhoneEntry>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        phones.forEachIndexed { idx, entry ->
            var showLabelMenu by remember(entry.id) { mutableStateOf(false) }
            var showCodeMenu by remember(entry.id) { mutableStateOf(false) }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            OutlinedButton(onClick = { showLabelMenu = true }) {
                                Text(entry.label.displayName)
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(expanded = showLabelMenu, onDismissRequest = { showLabelMenu = false }) {
                                ContactLabel.entries.forEach { label ->
                                    DropdownMenuItem(
                                        text = { Text(label.displayName) },
                                        onClick = {
                                            val next = phones.toMutableList()
                                            next[idx] = entry.copy(label = label)
                                            onChange(next)
                                            showLabelMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(onClick = {
                            onChange(phones.filterIndexed { i, _ -> i != idx })
                        }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove phone number",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    if (entry.label == ContactLabel.CUSTOM) {
                        OutlinedTextField(
                            value = entry.customLabel,
                            onValueChange = { value ->
                                val next = phones.toMutableList()
                                next[idx] = entry.copy(customLabel = value)
                                onChange(next)
                            },
                            label = { Text("Custom Label") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            OutlinedButton(onClick = { showCodeMenu = true }) {
                                Text(entry.countryCode)
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Calling code", modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(expanded = showCodeMenu, onDismissRequest = { showCodeMenu = false }) {
                                CountryCallingCodes.all.forEach { code ->
                                    DropdownMenuItem(
                                        text = { Text("${code.iso} · ${code.countryName} (${code.dialCode})") },
                                        onClick = {
                                            val next = phones.toMutableList()
                                            next[idx] = entry.copy(countryCode = code.dialCode)
                                            onChange(next)
                                            showCodeMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = entry.number,
                            onValueChange = { value ->
                                val next = phones.toMutableList()
                                next[idx] = entry.copy(number = value)
                                onChange(next)
                            },
                            label = { Text("Phone Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { onChange(phones + PhoneEntry()) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Phone Number")
        }
    }
}

@Composable
internal fun EmailsEditorList(
    emails: List<EmailEntry>,
    onChange: (List<EmailEntry>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        emails.forEachIndexed { idx, entry ->
            var showLabelMenu by remember(entry.id) { mutableStateOf(false) }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            OutlinedButton(onClick = { showLabelMenu = true }) {
                                Text(entry.label.displayName)
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(expanded = showLabelMenu, onDismissRequest = { showLabelMenu = false }) {
                                ContactLabel.entries.forEach { label ->
                                    DropdownMenuItem(
                                        text = { Text(label.displayName) },
                                        onClick = {
                                            val next = emails.toMutableList()
                                            next[idx] = entry.copy(label = label)
                                            onChange(next)
                                            showLabelMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(onClick = {
                            onChange(emails.filterIndexed { i, _ -> i != idx })
                        }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove email",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    if (entry.label == ContactLabel.CUSTOM) {
                        OutlinedTextField(
                            value = entry.customLabel,
                            onValueChange = { value ->
                                val next = emails.toMutableList()
                                next[idx] = entry.copy(customLabel = value)
                                onChange(next)
                            },
                            label = { Text("Custom Label") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = entry.address,
                        onValueChange = { value ->
                            val next = emails.toMutableList()
                            next[idx] = entry.copy(address = value)
                            onChange(next)
                        },
                        label = { Text("Email Address") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        OutlinedButton(
            onClick = { onChange(emails + EmailEntry()) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Email Address")
        }
    }
}

@Composable
internal fun WebsitesEditorList(
    websites: List<WebsiteEntry>,
    onChange: (List<WebsiteEntry>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        websites.forEachIndexed { idx, entry ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Website #${idx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(onClick = { onChange(websites.filterIndexed { i, _ -> i != idx }) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove website",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    OutlinedTextField(
                        value = entry.label,
                        onValueChange = { v ->
                            val next = websites.toMutableList()
                            next[idx] = entry.copy(label = v)
                            onChange(next)
                        },
                        label = { Text("Label (e.g. Company Website, Portfolio)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = entry.url,
                        onValueChange = { v ->
                            val next = websites.toMutableList()
                            next[idx] = entry.copy(url = v)
                            onChange(next)
                        },
                        label = { Text("URL") },
                        placeholder = { Text("https://example.com") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        OutlinedButton(
            onClick = { onChange(websites + WebsiteEntry(label = "")) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Website")
        }
    }
}

@Composable
internal fun SocialLinksEditorList(
    socials: List<SocialLinkEntry>,
    onChange: (List<SocialLinkEntry>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        socials.forEachIndexed { idx, entry ->
            var showPlatformMenu by remember(entry.id) { mutableStateOf(false) }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            OutlinedButton(onClick = { showPlatformMenu = true }) {
                                Text(entry.platform.displayName)
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(expanded = showPlatformMenu, onDismissRequest = { showPlatformMenu = false }) {
                                SocialPlatform.entries.forEach { platform ->
                                    DropdownMenuItem(
                                        text = { Text(platform.displayName) },
                                        onClick = {
                                            val next = socials.toMutableList()
                                            next[idx] = entry.copy(platform = platform)
                                            onChange(next)
                                            showPlatformMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val next = socials.toMutableList()
                                        val moved = next.removeAt(idx)
                                        next.add(idx - 1, moved)
                                        onChange(next)
                                    }
                                },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up")
                            }
                            IconButton(
                                onClick = {
                                    if (idx < socials.lastIndex) {
                                        val next = socials.toMutableList()
                                        val moved = next.removeAt(idx)
                                        next.add(idx + 1, moved)
                                        onChange(next)
                                    }
                                },
                                enabled = idx < socials.lastIndex
                            ) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down")
                            }
                            IconButton(onClick = { onChange(socials.filterIndexed { i, _ -> i != idx }) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove social profile",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    if (entry.platform == SocialPlatform.OTHER) {
                        OutlinedTextField(
                            value = entry.customPlatformName,
                            onValueChange = { v ->
                                val next = socials.toMutableList()
                                next[idx] = entry.copy(customPlatformName = v)
                                onChange(next)
                            },
                            label = { Text("Platform Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = entry.handleOrUrl,
                        onValueChange = { v ->
                            val next = socials.toMutableList()
                            next[idx] = entry.copy(handleOrUrl = v)
                            onChange(next)
                        },
                        label = { Text("Username or Full URL") },
                        placeholder = { Text(entry.platform.baseUrlHint) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        OutlinedButton(
            onClick = { onChange(socials + SocialLinkEntry()) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Social / Professional Profile")
        }
    }
}

@Composable
internal fun CustomFieldsEditorList(
    fields: List<CustomFieldEntry>,
    onChange: (List<CustomFieldEntry>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        fields.forEachIndexed { idx, entry ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Custom Field #${idx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(onClick = { onChange(fields.filterIndexed { i, _ -> i != idx }) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove custom field",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    OutlinedTextField(
                        value = entry.label,
                        onValueChange = { v ->
                            val next = fields.toMutableList()
                            next[idx] = entry.copy(label = v)
                            onChange(next)
                        },
                        label = { Text("Label (e.g. License #, Office Hours)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = entry.value,
                        onValueChange = { v ->
                            val next = fields.toMutableList()
                            next[idx] = entry.copy(value = v)
                            onChange(next)
                        },
                        label = { Text("Value") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        OutlinedButton(
            onClick = { onChange(fields + CustomFieldEntry()) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Custom Field")
        }
    }
}
