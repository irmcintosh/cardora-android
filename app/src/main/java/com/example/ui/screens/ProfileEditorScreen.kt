package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ImageStorageManager
import com.example.domain.ProfileValidator
import com.example.model.BusinessCardProfile
import com.example.ui.components.CardAvatar
import com.example.ui.components.CardCoverBanner
import com.example.ui.components.ImageCropDialog
import com.example.ui.theme.accentColor
import com.example.ui.theme.accentContainer
import kotlinx.coroutines.launch
import java.io.File

private enum class CropTarget { PROFILE_PHOTO, COVER_IMAGE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditorScreen(
    initialProfile: BusinessCardProfile,
    isNewProfile: Boolean,
    imageStorage: ImageStorageManager,
    onSave: (BusinessCardProfile) -> Unit,
    onCancel: () -> Unit,
    onFeedback: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember(initialProfile.id) { mutableStateOf(initialProfile) }
    var validationErrors by remember { mutableStateOf<List<String>>(emptyList()) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    // Track newly cropped files created during this editing session so Cancel discards cleanly
    val sessionCreatedImagePaths = remember(initialProfile.id) { mutableStateListOf<String>() }

    var activeSourceSheetTarget by remember { mutableStateOf<CropTarget?>(null) }
    var activePickerTarget by remember { mutableStateOf<CropTarget?>(null) }
    var isImportingImage by remember { mutableStateOf(false) }

    var pendingCameraTarget by remember { mutableStateOf<CropTarget?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCropTarget by remember { mutableStateOf<CropTarget?>(null) }

    val hasUnsavedChanges = draft != initialProfile

    fun cleanupAbandonedDraftFiles(keepPaths: Set<String>) {
        val toDelete = sessionCreatedImagePaths.filter { it !in keepPaths }
        if (toDelete.isEmpty()) return
        scope.launch {
            toDelete.forEach { imageStorage.deleteImageFile(it) }
        }
    }

    fun discardAndExit() {
        cleanupAbandonedDraftFiles(
            setOfNotNull(initialProfile.photoPath, initialProfile.coverPath)
        )
        onCancel()
    }

    fun requestCancel() {
        if (hasUnsavedChanges) showDiscardDialog = true else discardAndExit()
    }

    fun importSelectedUri(uri: Uri?, target: CropTarget?) {
        if (uri == null || target == null) return
        scope.launch {
            isImportingImage = true
            try {
                imageStorage.decodeSampledBitmap(uri).onSuccess { bitmap ->
                    pendingCropBitmap = bitmap
                    pendingCropTarget = target
                }.onFailure { err ->
                    onFeedback(err.localizedMessage ?: "Unable to open the selected image.", true)
                }
            } finally {
                isImportingImage = false
            }
        }
    }

    BackHandler { requestCancel() }

    // 1. Photos (Android Photo Picker — zero permissions required)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = activePickerTarget
        activePickerTarget = null
        importSelectedUri(uri, target)
    }

    // 2. Browse files (Storage Access Framework — local storage, Downloads, Drive, OneDrive, Dropbox)
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = activePickerTarget
        activePickerTarget = null
        importSelectedUri(uri, target)
    }

    // 3. Take photo (Camera capture via FileProvider temp URI)
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val target = pendingCameraTarget
        val file = pendingCameraFile
        pendingCameraTarget = null
        pendingCameraFile = null
        if (success && target != null && file != null) {
            scope.launch {
                isImportingImage = true
                try {
                    imageStorage.decodeCapturedPhoto(file).onSuccess { bitmap ->
                        pendingCropBitmap = bitmap
                        pendingCropTarget = target
                    }.onFailure { err ->
                        onFeedback(err.localizedMessage ?: "Unable to read captured photo.", true)
                    }
                } finally {
                    imageStorage.deleteTempFile(file)
                    isImportingImage = false
                }
            }
        } else {
            imageStorage.deleteTempFile(file)
        }
    }

    fun launchPhotosPicker(target: CropTarget) {
        activeSourceSheetTarget = null
        activePickerTarget = target
        runCatching {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure {
            activePickerTarget = null
            onFeedback("Unable to open photo library on this device.", true)
        }
    }

    fun launchDocumentBrowser(target: CropTarget) {
        activeSourceSheetTarget = null
        activePickerTarget = target
        runCatching {
            documentPickerLauncher.launch(arrayOf("image/*"))
        }.onFailure {
            activePickerTarget = null
            onFeedback("Unable to open the file browser on this device.", true)
        }
    }

    fun launchCameraCapture(target: CropTarget) {
        activeSourceSheetTarget = null
        val captureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        val hasCameraApp = captureIntent.resolveActivity(context.packageManager) != null
        if (!hasCameraApp) {
            onFeedback("No camera application is available on this device.", true)
            return
        }
        imageStorage.createCameraCaptureFileAndUri().onSuccess { (uri, file) ->
            pendingCameraTarget = target
            pendingCameraFile = file
            try {
                cameraCaptureLauncher.launch(uri)
            } catch (_: ActivityNotFoundException) {
                pendingCameraTarget = null
                pendingCameraFile = null
                imageStorage.deleteTempFile(file)
                onFeedback("No camera application is available on this device.", true)
            } catch (t: Throwable) {
                pendingCameraTarget = null
                pendingCameraFile = null
                imageStorage.deleteTempFile(file)
                onFeedback(t.localizedMessage ?: "Unable to open camera.", true)
            }
        }.onFailure {
            onFeedback("Unable to prepare temporary storage for camera capture.", true)
        }
    }

    if (isImportingImage) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.testTag("image_import_loading")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                    Text(
                        text = "Loading selected image…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    activeSourceSheetTarget?.let { sheetTarget ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val hasExisting = if (sheetTarget == CropTarget.PROFILE_PHOTO) {
            !draft.photoPath.isNullOrBlank()
        } else {
            !draft.coverPath.isNullOrBlank()
        }
        ModalBottomSheet(
            onDismissRequest = { activeSourceSheetTarget = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            ImageSourcePickerSheetContent(
                title = if (sheetTarget == CropTarget.PROFILE_PHOTO) {
                    "Select Profile Photograph"
                } else {
                    "Select Cover Image"
                },
                removeLabel = if (sheetTarget == CropTarget.PROFILE_PHOTO) {
                    "Remove photo"
                } else {
                    "Remove cover"
                },
                hasExistingImage = hasExisting,
                onDismiss = { activeSourceSheetTarget = null },
                onPickPhotos = { launchPhotosPicker(sheetTarget) },
                onBrowseFiles = { launchDocumentBrowser(sheetTarget) },
                onTakePhoto = { launchCameraCapture(sheetTarget) },
                onRemove = {
                    activeSourceSheetTarget = null
                    draft = if (sheetTarget == CropTarget.PROFILE_PHOTO) {
                        draft.copy(photoPath = null)
                    } else {
                        draft.copy(coverPath = null)
                    }
                }
            )
        }
    }

    if (pendingCropBitmap != null && pendingCropTarget != null) {
        val target = pendingCropTarget!!
        val bmp = pendingCropBitmap!!
        ImageCropDialog(
            bitmap = bmp,
            title = if (target == CropTarget.PROFILE_PHOTO) "Crop Profile Photograph" else "Crop Cover Image",
            targetAspectRatio = if (target == CropTarget.PROFILE_PHOTO) 1f else 16f / 9f,
            isCircularGuide = target == CropTarget.PROFILE_PHOTO,
            onConfirm = { spec ->
                scope.launch {
                    val saved = imageStorage.saveCroppedBitmap(
                        source = bmp,
                        cropSpec = spec,
                        maxOutputWidth = if (target == CropTarget.PROFILE_PHOTO) 640 else 1280,
                        prefix = if (target == CropTarget.PROFILE_PHOTO) "photo" else "cover"
                    )
                    bmp.recycle()
                    pendingCropBitmap = null
                    pendingCropTarget = null
                    saved.onSuccess { path ->
                        sessionCreatedImagePaths.add(path)
                        draft = if (target == CropTarget.PROFILE_PHOTO) {
                            draft.copy(photoPath = path)
                        } else {
                            draft.copy(coverPath = path)
                        }
                    }.onFailure { err ->
                        onFeedback("Could not save cropped image: ${err.localizedMessage}", true)
                    }
                }
            },
            onDismiss = {
                bmp.recycle()
                pendingCropBitmap = null
                pendingCropTarget = null
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard unsaved changes?") },
            text = { Text("Changes you made to this business card will not be saved.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        discardAndExit()
                    },
                    modifier = Modifier.testTag("editor_confirm_discard")
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNewProfile) "Create Business Card" else "Edit Business Card") },
                navigationIcon = {
                    IconButton(onClick = ::requestCancel, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel editing")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = ::requestCancel,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val result = ProfileValidator.validateProfile(draft)
                            if (result.isValid) {
                                validationErrors = emptyList()
                                cleanupAbandonedDraftFiles(
                                    setOfNotNull(
                                        draft.photoPath,
                                        draft.coverPath,
                                        initialProfile.photoPath,
                                        initialProfile.coverPath
                                    )
                                )
                                onSave(draft)
                            } else {
                                validationErrors = result.errors
                                onFeedback(result.errors.first(), true)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_save_button")
                    ) {
                        Text("Save Card")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (validationErrors.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Please check the following fields:",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            validationErrors.forEach { err ->
                                Text(
                                    text = "• $err",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // SECTION 1: PERSONAL INFORMATION & IMAGERY
                EditorSectionCard(
                    title = "Personal Information",
                    subtitle = "Supports international names, accented characters, and non-Latin scripts."
                ) {
                    // Live Full Name Preview
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "LIVE FULL-NAME PREVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = draft.fullName.ifBlank { "Enter your name below" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("editor_live_fullname_preview")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = draft.profileLabel,
                        onValueChange = { draft = draft.copy(profileLabel = it) },
                        label = { Text("Profile Label (e.g. Corporate, Consulting, Event)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_profile_label_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.namePrefix,
                            onValueChange = { draft = draft.copy(namePrefix = it) },
                            label = { Text("Prefix (Dr.)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.38f)
                        )
                        OutlinedTextField(
                            value = draft.firstName,
                            onValueChange = { draft = draft.copy(firstName = it) },
                            label = { Text("First Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.62f)
                                .testTag("editor_first_name_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.middleName,
                            onValueChange = { draft = draft.copy(middleName = it) },
                            label = { Text("Middle Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.lastName,
                            onValueChange = { draft = draft.copy(lastName = it) },
                            label = { Text("Last Name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_last_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = draft.nameSuffix,
                        onValueChange = { draft = draft.copy(nameSuffix = it) },
                        label = { Text("Suffix (PhD, MBA, Jr.)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Profile Photograph & Cover Image Controls
                    val accent = draft.appearance.accent.accentColor(isDark = true)
                    val accentBg = draft.appearance.accent.accentContainer(isDark = true)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CardAvatar(
                            profile = draft,
                            accent = accent,
                            accentContainer = accentBg,
                            size = 64.dp,
                            borderWidth = 2.dp,
                            borderColor = accent
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Profile Photograph", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { activeSourceSheetTarget = CropTarget.PROFILE_PHOTO },
                                    modifier = Modifier.testTag("editor_pick_photo_button")
                                ) {
                                    Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (draft.photoPath != null) "Replace" else "Choose")
                                }
                                if (draft.photoPath != null) {
                                    TextButton(
                                        onClick = { draft = draft.copy(photoPath = null) },
                                        modifier = Modifier.testTag("editor_remove_photo_button")
                                    ) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Cover Image", style = MaterialTheme.typography.titleSmall)
                        CardCoverBanner(
                            coverPath = draft.coverPath,
                            accentPreset = draft.appearance.accent,
                            isDark = true,
                            height = 96.dp,
                            modifier = Modifier.clip(RoundedCornerShape(14.dp))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { activeSourceSheetTarget = CropTarget.COVER_IMAGE },
                                modifier = Modifier.testTag("editor_pick_cover_button")
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (draft.coverPath != null) "Replace Cover" else "Choose Cover")
                            }
                            if (draft.coverPath != null) {
                                TextButton(
                                    onClick = { draft = draft.copy(coverPath = null) },
                                    modifier = Modifier.testTag("editor_remove_cover_button")
                                ) {
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // SECTION 2: PROFESSIONAL INFORMATION
                EditorSectionCard(title = "Professional Information") {
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { draft = draft.copy(title = it) },
                        label = { Text("Professional Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_title_input")
                    )
                    OutlinedTextField(
                        value = draft.organization,
                        onValueChange = { draft = draft.copy(organization = it) },
                        label = { Text("Organization / Company") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_organization_input")
                    )
                    OutlinedTextField(
                        value = draft.department,
                        onValueChange = { draft = draft.copy(department = it) },
                        label = { Text("Department") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.bio,
                        onValueChange = { draft = draft.copy(bio = it) },
                        label = { Text("Biography / Professional Introduction") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // SECTION 3: CONTACT INFORMATION
                EditorSectionCard(
                    title = "Phone Numbers",
                    subtitle = "Supports international calling codes and labels."
                ) {
                    PhonesEditorList(
                        phones = draft.phones,
                        onChange = { draft = draft.copy(phones = it) }
                    )
                }

                EditorSectionCard(title = "Email Addresses") {
                    EmailsEditorList(
                        emails = draft.emails,
                        onChange = { draft = draft.copy(emails = it) }
                    )
                }

                // SECTION 4: ADDRESS & LOCATION
                EditorSectionCard(
                    title = "Address & Location",
                    subtitle = "Precise street details are optional; you may provide only a general location."
                ) {
                    OutlinedTextField(
                        value = draft.address.generalLocation,
                        onValueChange = { draft = draft.copy(address = draft.address.copy(generalLocation = it)) },
                        label = { Text("General Professional Location (e.g. Greater London)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.address.street,
                        onValueChange = { draft = draft.copy(address = draft.address.copy(street = it)) },
                        label = { Text("Street Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.address.city,
                            onValueChange = { draft = draft.copy(address = draft.address.copy(city = it)) },
                            label = { Text("City") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.address.stateProvince,
                            onValueChange = { draft = draft.copy(address = draft.address.copy(stateProvince = it)) },
                            label = { Text("State / Province") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.address.postalCode,
                            onValueChange = { draft = draft.copy(address = draft.address.copy(postalCode = it)) },
                            label = { Text("Postal Code") },
                            singleLine = true,
                            modifier = Modifier.weight(0.45f)
                        )
                        OutlinedTextField(
                            value = draft.address.country,
                            onValueChange = { draft = draft.copy(address = draft.address.copy(country = it)) },
                            label = { Text("Country") },
                            singleLine = true,
                            modifier = Modifier.weight(0.55f)
                        )
                    }
                }

                // SECTION 5: WEBSITES
                EditorSectionCard(title = "Websites") {
                    WebsitesEditorList(
                        websites = draft.websites,
                        onChange = { draft = draft.copy(websites = it) }
                    )
                }

                // SECTION 6: SOCIAL & PROFESSIONAL PROFILES
                EditorSectionCard(
                    title = "Professional & Social Profiles",
                    subtitle = "Add multiple entries per platform and reorder as preferred."
                ) {
                    SocialLinksEditorList(
                        socials = draft.socialLinks,
                        onChange = { draft = draft.copy(socialLinks = it) }
                    )
                }

                // SECTION 7: CUSTOM FIELDS
                EditorSectionCard(
                    title = "Custom Fields",
                    subtitle = "Certifications, license numbers, office hours, memberships, or booking notes."
                ) {
                    CustomFieldsEditorList(
                        fields = draft.customFields,
                        onChange = { draft = draft.copy(customFields = it) }
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ImageSourcePickerSheetContent(
    title: String,
    removeLabel: String,
    hasExistingImage: Boolean,
    onDismiss: () -> Unit,
    onPickPhotos: () -> Unit,
    onBrowseFiles: () -> Unit,
    onTakePhoto: () -> Unit,
    onRemove: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
            .testTag("image_source_sheet")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("image_source_sheet_close")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close image source menu",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(4.dp))

        ImageSourceOptionRow(
            icon = Icons.Outlined.PhotoLibrary,
            title = "Photos",
            subtitle = "Choose from your photo library",
            onClick = onPickPhotos,
            testTag = "image_source_photos"
        )
        ImageSourceOptionRow(
            icon = Icons.Outlined.FolderOpen,
            title = "Browse files",
            subtitle = "Device folders, Google Drive, OneDrive & more",
            onClick = onBrowseFiles,
            testTag = "image_source_files"
        )
        ImageSourceOptionRow(
            icon = Icons.Outlined.PhotoCamera,
            title = "Take photo",
            subtitle = "Capture a new image with your camera",
            onClick = onTakePhoto,
            testTag = "image_source_camera"
        )

        if (hasExistingImage) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            ImageSourceOptionRow(
                icon = Icons.Outlined.Delete,
                title = removeLabel,
                subtitle = null,
                tint = MaterialTheme.colorScheme.error,
                showChevron = false,
                onClick = onRemove,
                testTag = "image_source_remove"
            )
        }
    }
}

@Composable
private fun ImageSourceOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    showChevron: Boolean = true,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
