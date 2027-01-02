package com.example.ui.material3.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.SupportedSchool
import com.example.ui.material3.components.M3TonalPill
import com.example.ui.screens.ServerConfigDialog
import com.example.ui.screens.SettingsNetworkDiagnosticDialog
import com.example.ui.viewmodel.LoginUiState
import com.example.ui.viewmodel.MainUiState

/**
 * Brand-new standalone Google Material 3 login screen.
 * Preserves full autofill, Google Password Manager, OCR captcha, diagnostics,
 * server config, and school selection functionality without any Miuix dependencies.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun M3LoginScreen(
    loginState: LoginUiState,
    uiState: MainUiState,
    onSelectSchool: (SupportedSchool) -> Unit,
    onStudentIdChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onValidateCodeChange: (String) -> Unit,
    onRefreshCaptcha: () -> Unit,
    onAutoRecognizeCaptcha: () -> Unit,
    onLoginClick: () -> Unit,
    onRunDiagnostics: () -> Unit,
    onDismissDiagnostics: () -> Unit,
    onUpdateServerConfig: (String, String) -> Unit,
    onFetchFromGooglePasswordManager: () -> Unit = {},
    onDismissCredentialMessage: () -> Unit = {},
    onOpenGuestHelpAbout: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val autofill = LocalAutofill.current
    val autofillTree = LocalAutofillTree.current
    var showPassword by remember { mutableStateOf(false) }
    var showServerConfigDialog by remember { mutableStateOf(false) }

    val usernameAutofillNode = remember {
        AutofillNode(
            autofillTypes = listOf(AutofillType.Username),
            onFill = { onStudentIdChange(it) }
        )
    }
    val passwordAutofillNode = remember {
        AutofillNode(
            autofillTypes = listOf(AutofillType.Password),
            onFill = { onPasswordChange(it) }
        )
    }
    LaunchedEffect(usernameAutofillNode, passwordAutofillNode) {
        autofillTree += usernameAutofillNode
        autofillTree += passwordAutofillNode
    }

    val currentSchool = loginState.selectedSchool

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "學伴 CampusFlow",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    IconButton(onClick = { showServerConfigDialog = true }) {
                        Icon(Icons.Default.Dns, contentDescription = "伺服器設定")
                    }
                    IconButton(onClick = onOpenGuestHelpAbout) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "協助與關於")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // School Hero Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = currentSchool.logoResId),
                            contentDescription = currentSchool.shortName,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "歡迎登入${currentSchool.shortName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = currentSchool.fullName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        M3TonalPill(
                            text = "Google Material 3",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                            contentColor = MaterialTheme.colorScheme.primary,
                            icon = Icons.Default.AutoAwesome
                        )
                    }
                }
            }

            // School Selector Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "選擇學校",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SupportedSchool.entries.forEach { school ->
                        val selected = school == currentSchool
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSchool(school) },
                            label = { Text(school.shortName) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag("school_chip_${school.code}")
                        )
                    }
                }
            }

            // Login Form Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = loginState.studentId,
                        onValueChange = onStudentIdChange,
                        label = { Text("學號") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_student_id_field")
                            .onGloballyPositioned { coords ->
                                usernameAutofillNode.boundingBox = coords.boundsInWindow()
                            }
                            .onFocusChanged { state ->
                                if (state.isFocused) {
                                    autofill?.requestAutofillForNode(usernameAutofillNode)
                                } else {
                                    autofill?.cancelAutofillForNode(usernameAutofillNode)
                                }
                            }
                    )

                    OutlinedTextField(
                        value = loginState.password,
                        onValueChange = onPasswordChange,
                        label = { Text("密碼") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPassword) "隱藏密碼" else "顯示密碼"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_password_field")
                            .onGloballyPositioned { coords ->
                                passwordAutofillNode.boundingBox = coords.boundsInWindow()
                            }
                            .onFocusChanged { state ->
                                if (state.isFocused) {
                                    autofill?.requestAutofillForNode(passwordAutofillNode)
                                } else {
                                    autofill?.cancelAutofillForNode(passwordAutofillNode)
                                }
                            }
                    )

                    FilledTonalButton(
                        onClick = onFetchFromGooglePasswordManager,
                        enabled = !loginState.isFetchingGoogleCredential,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (loginState.isFetchingGoogleCredential) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("從 Google 密碼管理員自動填入")
                    }

                    AnimatedVisibility(visible = !loginState.credentialHelperMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = loginState.credentialHelperMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onDismissCredentialMessage, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "關閉提示", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Captcha Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onRefreshCaptcha)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                when {
                                    loginState.isLoadingCaptcha -> {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    }
                                    loginState.captchaBitmap != null -> {
                                        Image(
                                            bitmap = loginState.captchaBitmap.asImageBitmap(),
                                            contentDescription = "驗證碼圖片，點擊重新載入",
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(4.dp)
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = "點擊載入驗證碼",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        FilledTonalIconButton(
                            onClick = onRefreshCaptcha,
                            enabled = !loginState.isLoadingCaptcha
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "重新整理驗證碼")
                        }

                        FilledTonalIconButton(
                            onClick = onAutoRecognizeCaptcha,
                            enabled = loginState.captchaBitmap != null && !loginState.isRecognizingCaptcha
                        ) {
                            if (loginState.isRecognizingCaptcha) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.DocumentScanner, contentDescription = "自動辨識驗證碼")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = loginState.validateCode,
                        onValueChange = onValidateCodeChange,
                        label = { Text("驗證碼") },
                        leadingIcon = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                onLoginClick()
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_captcha_field")
                    )

                    AnimatedVisibility(visible = !loginState.errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = loginState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onLoginClick,
                        enabled = !loginState.isLoggingIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("login_submit_button")
                    ) {
                        if (loginState.isLoggingIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("登入中…")
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("登入校務系統")
                        }
                    }
                }
            }

            // Secondary actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRunDiagnostics,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("連線診斷")
                }
                OutlinedButton(
                    onClick = { showServerConfigDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.SettingsEthernet, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("伺服器端點")
                }
            }

            Text(
                text = "帳密使用 Android Keystore AES-256 加密儲存於本機，不會傳送至第三方伺服器。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showServerConfigDialog) {
        ServerConfigDialog(
            currentSchool = currentSchool,
            serverUrl = uiState.serverUrl,
            schoolCode = uiState.schoolCode,
            onDismiss = { showServerConfigDialog = false },
            onSave = { url, code ->
                onUpdateServerConfig(url, code)
                showServerConfigDialog = false
            }
        )
    }

    if (uiState.isRunningDiagnostics || uiState.diagnosticResult != null) {
        SettingsNetworkDiagnosticDialog(
            isRunning = uiState.isRunningDiagnostics,
            result = uiState.diagnosticResult,
            onDismiss = onDismissDiagnostics
        )
    }
}
