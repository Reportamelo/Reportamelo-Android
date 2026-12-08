package app.reportamelo.communityIssues.ui.components

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.reportamelo.commons.AvatarCreatedFrom
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.datamodel.ProfileDataModel
import app.reportamelo.communityIssues.helpers.fromHex
import app.reportamelo.communityIssues.helpers.toHex
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import androidx.compose.ui.res.stringResource
import app.reportamelo.communityIssues.helpers.DisableNavigationBarScrim
import app.reportamelo.communityIssues.ui.theme.toolbarButtonBackground
import kotlinx.coroutines.launch

@Composable
fun CustomBlurryOverlay(
    modifier: Modifier = Modifier,
    show: Boolean,
    onDismiss: () -> Unit
) {
    if (show) {
        val isDark = isSystemInDarkTheme()
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    if (isDark) Color.Black.copy(alpha = 0.2f)
                    else Color.White.copy(alpha = 0.08f)
                )
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    onDismiss()
                }
        )
    }
}

/** Lo que muestra el círculo principal. Cada cambio de valor dispara la transición. */
private sealed interface AvatarDisplay {
    data object Uploading : AvatarDisplay
    data class Local(val bitmap: Bitmap) : AvatarDisplay
    data object Guest : AvatarDisplay
    data class Remote(val url: String) : AvatarDisplay
    data class Monogram(val text: String, val color: Color) : AvatarDisplay
}

private const val AVATAR_FADE_MS = 260
private const val SHEET_SWAP_MS = 240

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileImage(
    modifier: Modifier = Modifier,
    profile: ProfileDataModel,
    isPro: Boolean = false
) {
    val context = LocalContext.current
    val profileImage by profile.profileImage.collectAsState()
    val userName by profile.userName.collectAsState()
    val isUploading by profile.isUploading.collectAsState()
    val showPicker by profile.showPicker.collectAsState()
    val isGuest by profile.isGuest.collectAsState()
    val avatarURL by profile.avatarURL.collectAsState()
    val googleAvatarURL by profile.googleAvatarURL.collectAsState()
    val selectedOption by profile.selectedAvatarOptionView.collectAsState()
    val selectedColorHex by profile.selectedAvatarColor.collectAsState()

    LaunchedEffect(Unit) {
        profile.setDefaultAvatar()
    }

    val monogramColor = remember(selectedColorHex) {
        Color.fromHex(selectedColorHex)
    }

    val googleFallbackColor = Color(0xFFEC6B00)

    val mainAvatarBgColor = remember(selectedOption, monogramColor) {
        when (selectedOption) {
            AvatarCreatedFrom.MONOGRAM, AvatarCreatedFrom.INITIALS -> monogramColor
            else -> googleFallbackColor
        }
    }

    val fallbackText = remember(userName, selectedOption) {
        when (selectedOption) {
            AvatarCreatedFrom.INITIALS -> profile.getInitials().ifEmpty { "TE" }
            AvatarCreatedFrom.MONOGRAM -> profile.getMonogram().ifEmpty { "T" }
            else -> userName.trim().take(1).lowercase().ifEmpty { "t" }
        }
    }

    // Se mantiene fuera del `if (showPicker)` para poder animar el cierre antes de quitar el sheet.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()

    /** Cierra el sheet con su animación y después lo saca de la composición. */
    fun dismissPicker() {
        sheetScope.launch { sheetState.hide() }.invokeOnCompletion {
            // Aunque la animación se cancele (la pantalla se fue), el picker no debe reabrirse.
            profile.setShowPicker(false)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                if (bitmap != null) {
                    profile.setSelectedAvatarOptionView(AvatarCreatedFrom.PHOTO)
                    profile.uploadProfilePicture(bitmap, AvatarCreatedFrom.PHOTO)
                    dismissPicker()
                }
            } catch (_: Exception) {
            }
        }
    }

    // `CAMERA` está declarado en el manifiesto: sin el permiso concedido, abrir la cámara crashea.
    val takePhoto = rememberCameraCapture { bitmap ->
        profile.setSelectedAvatarOptionView(AvatarCreatedFrom.CAMERA)
        profile.uploadProfilePicture(bitmap, AvatarCreatedFrom.CAMERA)
        dismissPicker()
    }

    val isDark = isSystemInDarkTheme()
    val localImage = profileImage
    val avatarDisplay: AvatarDisplay = when {
        isUploading -> AvatarDisplay.Uploading
        localImage != null -> AvatarDisplay.Local(localImage)
        isGuest -> AvatarDisplay.Guest
        avatarURL != null &&
            selectedOption != AvatarCreatedFrom.MONOGRAM &&
            selectedOption != AvatarCreatedFrom.INITIALS -> AvatarDisplay.Remote(avatarURL.toString())
        else -> AvatarDisplay.Monogram(fallbackText, mainAvatarBgColor)
    }

    Box(
        modifier = modifier.size(130.dp)
    ) {
        // Sin borde: en iOS el aro claro viene del glassEffect(), que en Android se ve como un contorno.
        AnimatedContent(
            targetState = avatarDisplay,
            transitionSpec = {
                (fadeIn(tween(AVATAR_FADE_MS)) +
                    scaleIn(tween(AVATAR_FADE_MS, easing = FastOutSlowInEasing), initialScale = 0.92f))
                    .togetherWith(fadeOut(tween(AVATAR_FADE_MS)))
            },
            modifier = Modifier
                .fillMaxSize()
                .shadow(elevation = 8.dp, shape = CircleShape)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
            label = "avatarContent"
        ) { display ->
            when (display) {
                AvatarDisplay.Uploading -> {
                    // Igual que iOS: círculo neutro con indicador discreto mientras sube.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (isDark) Color(0xFF2C2C2E) else Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF8E8E93),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                is AvatarDisplay.Local -> {
                    Image(
                        bitmap = display.bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.profile_image),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                AvatarDisplay.Guest -> {
                    Image(
                        painter = painterResource(id = R.drawable.user_b),
                        contentDescription = stringResource(R.string.guest_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFE5E5EA))
                    )
                }
                is AvatarDisplay.Remote -> {
                    SubcomposeAsyncImage(
                        model = display.url,
                        contentDescription = stringResource(R.string.profile_image),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = {
                            AvatarMonogramCircle(
                                text = fallbackText,
                                backgroundColor = mainAvatarBgColor
                            )
                        },
                        error = {
                            AvatarMonogramCircle(
                                text = fallbackText,
                                backgroundColor = mainAvatarBgColor
                            )
                        }
                    )
                }
                is AvatarDisplay.Monogram -> {
                    AvatarMonogramCircle(
                        text = display.text,
                        backgroundColor = display.color
                    )
                }
            }
        }

        // Edit pencil button at BottomEnd (matching iOS overlay(alignment: .bottomTrailing))
        val editBgColor = if (isGuest) Color(0xFF48484A) else Color(0xFFF57C00)
        val editIconTint = if (isGuest) Color.White.copy(alpha = 0.55f) else Color.White

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-4).dp, y = (-2).dp)
                .size(34.dp)
                .shadow(elevation = 3.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(editBgColor)
                .clickable(enabled = !isGuest, role = Role.Button) {
                    profile.setShowPicker(true)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = stringResource(R.string.edit_profile_picture),
                tint = editIconTint,
                modifier = Modifier.size(16.dp)
            )
        }

        if (isPro) {
            Surface(
                color = MaterialTheme.colorScheme.secondary,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp),
                shadowElevation = 4.dp
            ) {
                Text(
                    text = "Pro",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }

    if (showPicker && !isGuest) {
        var currentView by remember {
            mutableStateOf(AvatarCreatedFrom.OPTIONS_SELECTOR)
        }
        var currentColor by remember(selectedColorHex) {
            mutableStateOf(Color.fromHex(selectedColorHex))
        }

        // Scrim por defecto de Material (como en MyReportsSubView): tapa lo que queda debajo
        // en lugar del desenfoque de iOS.
        ModalBottomSheet(
            onDismissRequest = { profile.setShowPicker(false) },
            sheetState = sheetState,
            dragHandle = null,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = if (isDark) Color(0xFF1C1C1E) else Color(0xFFF9F9FB)
        ) {
            DisableNavigationBarScrim()
            // Cambio de vista dentro del sheet: fundido con desenfoque y la altura se ajusta,
            // como la transición de iOS entre "Create your Avatar from" y "Edit your Monogram".
            AnimatedContent(
                targetState = currentView,
                transitionSpec = {
                    (fadeIn(tween(SHEET_SWAP_MS, delayMillis = SHEET_SWAP_MS / 3)) +
                        scaleIn(
                            tween(SHEET_SWAP_MS, delayMillis = SHEET_SWAP_MS / 3),
                            initialScale = 0.96f
                        ))
                        .togetherWith(
                            fadeOut(tween(SHEET_SWAP_MS / 2)) +
                                scaleOut(tween(SHEET_SWAP_MS / 2), targetScale = 1.02f)
                        )
                        .using(
                            SizeTransform(clip = false) { _, _ ->
                                tween(SHEET_SWAP_MS + SHEET_SWAP_MS / 3, easing = FastOutSlowInEasing)
                            }
                        )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter,
                label = "avatarSheetContent"
            ) { view ->
                // Modifier.blur solo tiene efecto en API 31+; antes queda el fundido.
                val blurRadius by transition.animateDp(
                    transitionSpec = { tween(SHEET_SWAP_MS) },
                    label = "avatarSheetBlur"
                ) { state -> if (state == EnterExitState.Visible) 0.dp else 10.dp }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .blur(blurRadius, BlurredEdgeTreatment.Unbounded),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (view) {
                        AvatarCreatedFrom.OPTIONS_SELECTOR -> {
                            AvatarSheetHeaderView(
                                title = stringResource(R.string.create_your_avatar_from),
                                onClose = { dismissPicker() }
                            )

                            Spacer(modifier = Modifier.height(28.dp))

                            val googleInitial = userName.trim().take(1).lowercase().ifEmpty { "t" }
                            val monogramText = profile.getMonogram().ifEmpty { "T" }
                            val initialsText = profile.getInitials().ifEmpty { "TE" }

                            // Row 1: Google Auth, Monogram, Initials
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Top
                            ) {
                                AvatarOptionItem(
                                    label = "Google Auth",
                                    isSelected = selectedOption == AvatarCreatedFrom.GOOGLE_AUTH,
                                    onClick = {
                                        profile.applyGoogleAvatar { dismissPicker() }
                                    }
                                ) {
                                    val targetUrl = googleAvatarURL ?: avatarURL
                                    if (targetUrl != null) {
                                        SubcomposeAsyncImage(
                                            model = targetUrl.toString(),
                                            contentDescription = stringResource(R.string.google_auth_avatar),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                            loading = {
                                                AvatarPreviewCircle(
                                                    text = googleInitial,
                                                    backgroundColor = googleFallbackColor,
                                                    fontWeight = FontWeight.Normal
                                                )
                                            },
                                            error = {
                                                AvatarPreviewCircle(
                                                    text = googleInitial,
                                                    backgroundColor = googleFallbackColor,
                                                    fontWeight = FontWeight.Normal
                                                )
                                            }
                                        )
                                    } else {
                                        AvatarPreviewCircle(
                                            text = googleInitial,
                                            backgroundColor = googleFallbackColor,
                                            fontWeight = FontWeight.Normal
                                        )
                                    }
                                }

                                AvatarOptionItem(
                                    label = stringResource(R.string.monogram),
                                    isSelected = selectedOption == AvatarCreatedFrom.MONOGRAM,
                                    onClick = {
                                        currentView = AvatarCreatedFrom.MONOGRAM
                                    }
                                ) {
                                    AvatarPreviewCircle(
                                        text = monogramText,
                                        backgroundColor = currentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                AvatarOptionItem(
                                    label = stringResource(R.string.initials),
                                    isSelected = selectedOption == AvatarCreatedFrom.INITIALS,
                                    onClick = {
                                        currentView = AvatarCreatedFrom.INITIALS
                                    }
                                ) {
                                    AvatarPreviewCircle(
                                        text = initialsText,
                                        backgroundColor = currentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Row 2: Photo, Camera, empty slot (3-column alignment matching iOS LazyVGrid)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Top
                            ) {
                                AvatarOptionItem(
                                    label = stringResource(R.string.photo),
                                    isSelected = selectedOption == AvatarCreatedFrom.PHOTO,
                                    onClick = {
                                        galleryLauncher.launch("image/*")
                                    }
                                ) {
                                    AvatarIconPreviewCircle(
                                        icon = Icons.Outlined.PhotoLibrary,
                                        contentDescription = stringResource(R.string.photo),
                                        backgroundColor = googleFallbackColor
                                    )
                                }

                                AvatarOptionItem(
                                    label = stringResource(R.string.camera),
                                    isSelected = selectedOption == AvatarCreatedFrom.CAMERA,
                                    onClick = takePhoto
                                ) {
                                    AvatarIconPreviewCircle(
                                        icon = Icons.Outlined.CameraAlt,
                                        contentDescription = stringResource(R.string.camera),
                                        backgroundColor = googleFallbackColor
                                    )
                                }

                                Spacer(modifier = Modifier.width(88.dp))
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        AvatarCreatedFrom.MONOGRAM, AvatarCreatedFrom.INITIALS -> {
                            // `view`, no `currentView`: durante la salida se dibuja el estado anterior.
                            val activeOption = view
                            val previewText = if (activeOption == AvatarCreatedFrom.INITIALS) {
                                profile.getInitials().ifEmpty { "TE" }
                            } else {
                                profile.getMonogram().ifEmpty { "T" }
                            }

                            AvatarSheetHeaderView(
                                title = stringResource(R.string.edit_your_monogram),
                                onClose = {
                                    currentView = AvatarCreatedFrom.OPTIONS_SELECTOR
                                }
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            MonogramView(
                                text = previewText,
                                backgroundColor = currentColor,
                                mode = MonogramMode.PREVIEW
                            )

                            Spacer(modifier = Modifier.height(28.dp))

                            ColorGrid(
                                selectedColor = currentColor,
                                colors = profile.backgroundColors,
                                onColorSelected = { color ->
                                    currentColor = color
                                    profile.setSelectedAvatarColor(color.toHex())
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            ThemedButton(
                                message = stringResource(R.string.save),
                                type = ThemedButtonType.OUTLINE,
                                style = ThemedButtonStyle.NORMAL,
                                isLoading = isUploading,
                                onClick = {
                                    profile.setSelectedAvatarOptionView(activeOption)
                                    profile.setSelectedAvatarColor(currentColor.toHex())
                                    val generatedBitmap = profile.createAvatarBitmap(
                                        text = previewText,
                                        backgroundColorInt = currentColor.toArgb()
                                    )
                                    // Igual que iOS: el sheet baja mientras el avatar pasa a "subiendo"
                                    // y luego aparece el nuevo con fundido.
                                    profile.uploadProfilePicture(generatedBitmap, activeOption)
                                    dismissPicker()
                                }
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarSheetHeaderView(
    modifier: Modifier = Modifier,
    title: String,
    onClose: () -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        // Mismo botón de cerrar que el toolbar de DetailView.
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(40.dp)
                .clip(CircleShape)
                .toolbarButtonBackground()
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.close),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AvatarOptionItem(
    modifier: Modifier = Modifier,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Column(
        modifier = modifier
            .width(88.dp)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(86.dp),
            contentAlignment = Alignment.Center
        ) {
            // Outer white ring with soft shadow (matching Screenshot 3)
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .shadow(elevation = 4.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(
                        width = 1.dp,
                        color = Color.Black.copy(alpha = 0.08f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center,
                    content = content
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-4).dp, y = (-4).dp)
                        .size(24.dp)
                        .shadow(elevation = 2.dp, shape = CircleShape)
                        .clip(CircleShape)
                        .background(Color(0xFF0088FF))
                        .border(width = 1.5.dp, color = Color.White, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.selected_text),
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AvatarPreviewCircle(
    modifier: Modifier = Modifier,
    text: String,
    backgroundColor: Color,
    fontWeight: FontWeight = FontWeight.Bold
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 32.sp,
            fontWeight = fontWeight
        )
    }
}

@Composable
private fun AvatarIconPreviewCircle(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    contentDescription: String,
    backgroundColor: Color
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(34.dp)
        )
    }
}

@Composable
private fun AvatarMonogramCircle(
    modifier: Modifier = Modifier,
    text: String,
    backgroundColor: Color
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 64.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
fun ProfileImage(
    modifier: Modifier = Modifier,
    url: String?,
    isUploading: Boolean = false,
    isPro: Boolean = false,
    onEditClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(130.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (isUploading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center)
            )
        } else if (!url.isNullOrEmpty()) {
            AsyncImage(
                model = url,
                contentDescription = stringResource(R.string.profile_image),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().background(Color.Gray))
        }

        IconButton(
            onClick = onEditClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .background(MaterialTheme.colorScheme.background, CircleShape)
                .size(36.dp)
        ) {
            Icon(
                Icons.Filled.Edit,
                contentDescription = stringResource(R.string.edit_profile),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
