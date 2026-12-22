package id.my.feira.app.hris.mobile.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.feira.app.hris.mobile.R

/**
 * Native adaptation of the approved pastel geometric login reference.
 * Nullable actions remain visibly unavailable until their integration is authorized.
 * No business-registration surface, WebView, endpoint or credential persistence here.
 */
@Composable
fun HrisLoginScreen(
    state: AuthState,
    onEmailLogin: (String, String) -> Unit,
    onLogout: () -> Unit,
    onPhoneLogin: ((String, String) -> Unit)? = null,
    onEmployeeRegistration: (() -> Unit)? = null,
    onPasswordRecovery: (() -> Unit)? = null,
    initialDarkTheme: Boolean = false,
) {
    val dark = initialDarkTheme
    // Credentials stay in composition memory only, never Bundle/saveable state.
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var usePhone by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val passwordFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val busy = state == AuthState.Loading || submitting
    val available = state == AuthState.SignedOut || state is AuthState.SignInFailed
    val identifier = if (usePhone) phone else email

    LaunchedEffect(state) {
        if (state != AuthState.Loading) submitting = false
        if (state is AuthState.Ready) {
            email = ""
            phone = ""
            password = ""
        }
        if (state == AuthState.Loading || state is AuthState.SignInFailed) passwordVisible = false
    }

    fun submit() {
        if (!available || busy) return
        attempted = true
        localError = when {
            identifier.isBlank() -> if (usePhone) "Nomor telepon wajib diisi." else "Email wajib diisi."
            password.isBlank() -> "Kata sandi wajib diisi."
            else -> null
        }
        if (localError != null) return
        val action = if (usePhone) onPhoneLogin else onEmailLogin
        if (action != null) {
            submitting = true
            passwordVisible = false
            focusManager.clearFocus()
            action(identifier.trim(), password)
        }
    }

    HrisAuthTheme(dark) {
        val palette = MaterialTheme.colorScheme
        val background = Brush.linearGradient(
            if (dark) listOf(AuthColors.DarkBackground, AuthColors.DarkBackgroundEnd)
            else listOf(AuthColors.LightBackground, AuthColors.LightBackgroundEnd),
        )
        BoxWithConstraints(Modifier.fillMaxSize().background(background)) {
            val compactHeight = maxHeight < 700.dp
            val mediumHeight = maxHeight < 780.dp
            val outerVerticalPad = if (compactHeight) 6.dp else if (mediumHeight) 10.dp else 14.dp
            val logoToCardGap = if (compactHeight) 8.dp else if (mediumHeight) 12.dp else 18.dp
            val cardVerticalPad = if (compactHeight) 12.dp else if (mediumHeight) 16.dp else 20.dp
            val cardItemGap = if (compactHeight) 8.dp else if (mediumHeight) 10.dp else 12.dp
            val logoWidth = if (compactHeight) 111.dp else if (mediumHeight) 126.dp else 141.dp

            AuthBackdrop(Modifier.matchParentSize(), dark)
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = outerVerticalPad),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 440.dp).fillMaxWidth()) {
                    CompanyIdentity(logoWidth = logoWidth)
                    Spacer(Modifier.height(logoToCardGap))
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = if (dark) Color(0xFF112438).copy(alpha = .88f)
                            else lerp(Color(0xFFFFF1D6), Color.White, .15f).copy(alpha = .84f),
                        border = BorderStroke(1.dp, if (dark) Color.White.copy(alpha = .2f) else Color(0xFFE5CB91).copy(alpha = .65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.authFormPattern(dark)) {
                            Column(Modifier.padding(horizontal = 18.dp, vertical = cardVerticalPad), verticalArrangement = Arrangement.spacedBy(cardItemGap)) {
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    SingleLineAuthText("One-HR HRIS Mobile", style = TextStyle(
                                        brush = Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0D9488))),
                                        fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold,
                                    ), modifier = Modifier.semantics { heading() })
                                    Spacer(Modifier.height(8.dp))
                                    Box(Modifier.width(42.dp).height(2.dp).background(
                                        Brush.horizontalGradient(listOf(AuthColors.Gold, AuthColors.Green, AuthColors.Blue))))
                                    SingleLineAuthText("Portal Terpadu Karyawan & Klien",
                                        modifier = Modifier.padding(top = 10.dp, bottom = 3.dp),
                                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurfaceVariant))
                                    Text(
                                        "Masuk menggunakan akun HRIS yang terdaftar.",
                                        style = MaterialTheme.typography.bodySmall.copy(color = palette.onSurfaceVariant),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                                if (state is AuthState.Ready) {
                                    Text("Halo, ${state.bootstrap.displayName}", style = MaterialTheme.typography.titleMedium)
                                    if (state.stale) StatusNotice("Menampilkan informasi tersimpan. Memperbarui sesi…")
                                    OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Keluar") }
                                } else {
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = if (dark) .08f else .8f)).selectableGroup()) {
                                        LoginMethod("Email", R.drawable.auth_email, !usePhone, !busy, Modifier.weight(1f)) {
                                            usePhone = false; attempted = false; localError = null
                                        }
                                        LoginMethod("No. Telp", R.drawable.auth_phone, usePhone,
                                            !busy && onPhoneLogin != null, Modifier.weight(1f)) {
                                            usePhone = true; attempted = false; localError = null
                                        }
                                    }
                                    LoginField(
                                        value = identifier,
                                        onChange = {
                                            if (usePhone) phone = it.take(40) else email = it.take(254)
                                            localError = null
                                        },
                                        label = if (usePhone) "Nomor telepon" else "Email / Username",
                                        placeholder = if (usePhone) "08xx-xxxx-xxxx" else "nama@perusahaan.com",
                                        icon = if (usePhone) R.drawable.auth_phone else R.drawable.auth_email,
                                        enabled = available && !busy,
                                        error = attempted && identifier.isBlank(),
                                        keyboard = KeyboardOptions(
                                            keyboardType = if (usePhone) KeyboardType.Phone else KeyboardType.Email,
                                            imeAction = ImeAction.Next,
                                        ),
                                        actions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                                    )
                                    LoginField(
                                        value = password,
                                        onChange = { password = it.take(1024); localError = null },
                                        label = "Kata sandi", placeholder = "••••••••",
                                        icon = R.drawable.auth_lock,
                                        enabled = available && !busy,
                                        error = attempted && password.isBlank(),
                                        modifier = Modifier.focusRequester(passwordFocus),
                                        transformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                        actions = KeyboardActions(onDone = { submit() }),
                                        trailing = {
                                            IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = available && !busy) {
                                                Icon(painterResource(if (passwordVisible) R.drawable.auth_eye_off else R.drawable.auth_eye),
                                                    contentDescription = if (passwordVisible) "Sembunyikan kata sandi" else "Lihat kata sandi",
                                                    modifier = Modifier.size(22.dp))
                                            }
                                        },
                                    )
                                    val notice = localError ?: when (state) {
                                        is AuthState.SignInFailed -> state.message
                                        is AuthState.ConfigRequired -> "Layanan masuk belum tersedia. Silakan hubungi admin HR."
                                        is AuthState.UpdateRequired -> state.message
                                        else -> null
                                    }
                                    if (notice != null) StatusNotice(notice,
                                        error = localError != null || state is AuthState.SignInFailed)
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween) {
                                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(painterResource(R.drawable.auth_lock), null, Modifier.size(16.dp), tint = Color(0xFF438C75))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Sesi aman", style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
                                        }
                                        TextButton(
                                            onClick = { onPasswordRecovery?.invoke() },
                                            enabled = !busy && onPasswordRecovery != null,
                                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF087DBA),
                                                disabledContentColor = palette.onSurfaceVariant),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                                .semantics { if (onPasswordRecovery == null) stateDescription = "Belum tersedia di aplikasi" },
                                        ) { Text("Lupa Password?", fontSize = 12.sp) }
                                    }
                                    GradientLoginButton(
                                        busy = busy, enabled = available && !busy, dark = dark,
                                        label = if (busy) {
                                            if (submitting) "Sedang masuk…" else "Memeriksa sesi…"
                                        } else "Masuk",
                                        onClick = { submit() },
                                    )
                                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        HorizontalDivider(Modifier.weight(1f), color = palette.outlineVariant)
                                        Text("atau", Modifier.padding(horizontal = 14.dp),
                                            style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
                                        HorizontalDivider(Modifier.weight(1f), color = palette.outlineVariant)
                                    }
                                    OutlinedButton(
                                        onClick = { onEmployeeRegistration?.invoke() },
                                        enabled = !busy && onEmployeeRegistration != null,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, palette.outlineVariant),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.White.copy(alpha = if (dark) .06f else .82f),
                                            disabledContainerColor = Color.White.copy(alpha = if (dark) .04f else .64f),
                                            disabledContentColor = palette.onSurfaceVariant),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                            .semantics { if (onEmployeeRegistration == null) stateDescription = "Belum tersedia di aplikasi" },
                                    ) {
                                        Icon(painterResource(R.drawable.auth_person), null, Modifier.size(21.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text("Daftar Pegawai", fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.auth_lock), null, Modifier.size(13.dp), tint = palette.onSurfaceVariant)
                                    Spacer(Modifier.width(6.dp))
                                    SingleLineAuthText(
                                        "People Empower Business Forward",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 14.sp, lineHeight = 17.sp, color = palette.onSurfaceVariant),
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                    Column(Modifier.padding(start = 16.dp, top = 22.dp, bottom = 8.dp)) {
                        Box(Modifier.width(32.dp).height(1.dp).background(AuthColors.Gold))
                        SingleLineAuthText("Together We Build a Brighter Tomorrow",
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = palette.onSurfaceVariant, fontStyle = FontStyle.Italic))
                    }
                }
            }
        }
    }
}

@Composable
internal fun SingleLineAuthText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val availableWidth = with(density) { maxWidth.toPx() }
        if (maxLines == 1) {
            val measured = measurer.measure(text, style = style, softWrap = false, maxLines = 1)
            val scale = (availableWidth / measured.size.width.coerceAtLeast(1)).coerceAtMost(1f)
            Text(text, style = style.copy(fontSize = style.fontSize * scale),
                maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
        } else {
            Text(text, style = style, maxLines = maxLines, softWrap = true, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun CompanyIdentity(logoWidth: androidx.compose.ui.unit.Dp = 141.dp) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val logoShimmer = rememberInfiniteTransition(label = "auth-logo-shimmer")
        val logoSweep by logoShimmer.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "auth-logo-sweep",
        )
        Image(
            painterResource(R.drawable.gmi_logo),
            contentDescription = "Logo Group Mitra Indonesia",
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier
                .width(logoWidth)
                .height(logoWidth * 0.48f)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    val w = size.width
                    val h = size.height
                    val startX = logoSweep * w
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.65f),
                                Color.Transparent,
                            ),
                            start = Offset(startX - w * 0.35f, 0f),
                            end = Offset(startX + w * 0.35f, h),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                },
        )
        val shimmerTransition = rememberInfiniteTransition(label = "company-name-shimmer")
        val shimmerPosition by shimmerTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "company-name-shimmer-position",
        )
        val shimmerBrush = Brush.linearGradient(
            colors = listOf(Color(0xFF193B68), Color(0xFF56AA79), Color(0xFF193B68)),
            start = Offset(-360f + shimmerPosition * 720f, 0f),
            end = Offset(-20f + shimmerPosition * 720f, 0f),
        )
        Text("PT. GROUP MITRA INDONESIA", modifier = Modifier.padding(top = 10.dp),
            textAlign = TextAlign.Center, fontSize = 21.sp, lineHeight = 26.sp,
            fontWeight = FontWeight.Bold, style = TextStyle(brush = shimmerBrush))
        Text("ONE-HR  •  PEOPLE  •  PROCESS  •  PERFORMANCE", modifier = Modifier.padding(top = 5.dp),
            textAlign = TextAlign.Center, fontSize = 8.sp, letterSpacing = 1.2.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        SingleLineAuthText("One-HR Enterprise Workforce Platform",
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            style = TextStyle(fontSize = 10.sp, lineHeight = 13.sp,
                fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant))
    }
}

/** Decorative underlay only: cached geometry, clipped by the card, no input/semantics. */
internal fun Modifier.authFormPattern(dark: Boolean): Modifier = drawWithCache {
    val step = 28.dp.toPx()
    val fine = .54.dp.toPx()
    val medium = 1.08.dp.toPx()
    val bold = 1.8.dp.toPx()
    val ink = if (dark) Color(0xFFBEC8CE) else Color(0xFF7A858C)
    val green = if (dark) Color(0xFFA8E6C4) else Color(0xFF539B80)
    val gridAlpha = if (dark) .08f else .07f
    val lineAlpha = if (dark) .32f else .28f
    val groups = listOf(
        listOf(.015f to .12f, .065f to .035f, .20f to .065f, .265f to .18f, .12f to .235f),
        listOf(.75f to .035f, .92f to .08f, .98f to .21f, .83f to .255f, .72f to .15f),
        listOf(.01f to .64f, .14f to .71f, .075f to .86f, .24f to .96f, .025f to .98f),
        listOf(.99f to .67f, .84f to .74f, .93f to .87f, .78f to .97f, .99f to .95f),
    ).map { points -> points.map { (x, y) -> Offset(size.width * x, size.height * y) } }
    val polygons = groups.map { points ->
        Path().apply {
            moveTo(points[0].x, points[0].y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
    }
    val squares = listOf(
        Offset(step * .55f, size.height * .32f) to step * .65f,
        Offset(size.width - step * 1.55f, size.height * .43f) to step * .85f,
        Offset(step * .7f, size.height * .90f) to step * .45f,
    )
    val clearCenter = Brush.radialGradient(
        listOf((if (dark) Color(0xFF112438) else lerp(Color(0xFFFFF5E3), Color.White, .15f))
            .copy(alpha = .64f), Color.Transparent),
        center = Offset(size.width * .5f, size.height * .40f), radius = size.width * .62f,
    )
    onDrawBehind {
        // Square drafting grid with a slightly stronger line every third cell.
        for (column in 0..(size.width / step).toInt()) {
            val major = column % 3 == 0
            drawLine((if (major) green else ink).copy(alpha = gridAlpha * if (major) 1.7f else 1f),
                Offset(column * step, 0f), Offset(column * step, size.height),
                strokeWidth = if (major) medium else fine)
        }
        for (row in 0..(size.height / step).toInt()) {
            val major = row % 3 == 0
            drawLine((if (major) green else ink).copy(alpha = gridAlpha * if (major) 1.7f else 1f),
                Offset(0f, row * step), Offset(size.width, row * step),
                strokeWidth = if (major) medium else fine)
        }
        groups.forEachIndexed { index, points ->
            val tint = if (index % 2 == 0) green else ink
            drawPath(polygons[index], tint.copy(alpha = .025f))
            drawPath(polygons[index], tint.copy(alpha = lineAlpha * .5f), style = Stroke(fine))
            points.zipWithNext().forEachIndexed { edge, (from, to) ->
                drawLine(tint.copy(alpha = lineAlpha), from, to,
                    strokeWidth = if (edge % 2 == 0) bold else fine, cap = StrokeCap.Round)
            }
            drawLine((if (index % 2 == 0) ink else green).copy(alpha = lineAlpha), points[0], points[2], medium)
            drawLine(tint.copy(alpha = lineAlpha * .65f), points[1], points[4], fine)
            points.forEachIndexed { pointIndex, point ->
                val radius = if (pointIndex % 2 == 0) 2.1.dp.toPx() else 1.2.dp.toPx()
                drawCircle(tint.copy(alpha = .07f), radius * 2.8f, point)
                drawCircle(tint.copy(alpha = if (dark) .5f else .38f), radius, point)
            }
            // Small four-point star on the outer anchor of each constellation.
            val star = points[1]
            val ray = 4.dp.toPx()
            drawLine(tint.copy(alpha = lineAlpha), star - Offset(ray, 0f), star + Offset(ray, 0f), fine)
            drawLine(tint.copy(alpha = lineAlpha), star - Offset(0f, ray), star + Offset(0f, ray), fine)
        }
        squares.forEach { (origin, side) ->
            drawRect(ink.copy(alpha = lineAlpha * .6f), origin, Size(side, side), style = Stroke(medium))
            drawRect(green.copy(alpha = lineAlpha * .45f), origin + Offset(4.dp.toPx(), 4.dp.toPx()),
                Size(side, side), style = Stroke(fine))
        }
        // Keep the heading and central reading area quiet; fields paint above this layer.
        drawRect(clearCenter)
    }
}

/** Animated vector facets + flowing silhouette lines backdrop. */
@Composable
internal fun AuthBackdrop(modifier: Modifier, dark: Boolean) {
    val lineTransition = rememberInfiniteTransition(label = "auth-silhouette-lines")
    val drift by lineTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "auth-silhouette-drift",
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val opacity = if (dark) .22f else 1f
        fun facet(color: Color, vararg points: Pair<Float, Float>) {
            val path = Path().apply {
                moveTo(points[0].first * w, points[0].second * h)
                points.drop(1).forEach { lineTo(it.first * w, it.second * h) }
                close()
            }
            drawPath(path, color.copy(alpha = color.alpha * opacity))
        }
        drawRect(Brush.linearGradient(listOf(Color(0xFFF9F8F3), Color(0xFFEDF6FA), Color(0xFFF2F0E6))))
        drawCircle(Brush.radialGradient(listOf(Color(0xFFB6D8CC).copy(alpha = .65f), Color.Transparent),
            center = Offset(w * .07f, h * .4f), radius = w * .65f), radius = w * .65f,
            center = Offset(w * .07f, h * .4f))
        // Left upper crystal.
        facet(Color(0xFF92BCC7), 0f to .01f, .09f to .085f, 0f to .19f)
        facet(Color(0xFF669FAE), 0f to .19f, .09f to .085f, .06f to .21f)
        facet(Color(0xFFDDD7BC), .09f to .085f, .06f to .21f, .14f to .135f)
        facet(Color(0xFFB1D0BF), .06f to .21f, .14f to .135f, .22f to .185f)
        facet(Color(0xFFD7E7DA), .06f to .21f, .22f to .185f, .16f to .225f)
        facet(Color(0xFFE5E0CC), 0f to .26f, .06f to .21f, .16f to .225f)
        // Floating upper and right facets.
        facet(Color(0xFF9CCDC4), .57f to 0f, .76f to 0f, .62f to .065f)
        facet(Color(0xFF6EADB6), .76f to 0f, .62f to .065f, .84f to .035f)
        facet(Color(0xFFD4EAF4), .62f to .065f, .84f to .035f, .68f to .11f)
        facet(Color(0xFF9BC9B9), 1f to .13f, .85f to .24f, 1f to .225f)
        facet(Color(0xFF58A0B6), 1f to .225f, .85f to .24f, 1f to .36f)
        facet(Color(0xFFD6C9A2), .85f to .24f, .91f to .3f, 1f to .36f)
        facet(Color(0xFF9BD0C8), .8f to .18f, .86f to .19f, .82f to .225f)
        // Bottom crystalline frame.
        facet(Color(0xFF8EBEC9), 0f to .88f, .13f to .79f, .16f to .94f)
        facet(Color(0xFFC5DDDE), 0f to .88f, .16f to .94f, 0f to 1f)
        facet(Color(0xFF9EC9D1), .37f to 1f, .61f to .91f, .77f to 1f)
        facet(Color(0xFF679FAE), .37f to 1f, .61f to .91f, .55f to 1f)
        facet(Color(0xFFBFD9C6), .61f to .91f, .67f to .85f, .77f to 1f)
        facet(Color(0xFFE2D7B7), .55f to 1f, .67f to .85f, .64f to 1f)
        facet(Color(0xFF83BFB6), .64f to 1f, 1f to .83f, .86f to .92f)
        facet(Color(0xFF408FA9), 1f to .83f, .86f to .92f, 1f to 1f)
        facet(Color(0xFF68AAAE), .64f to 1f, .86f to .92f, 1f to 1f)
        drawLine(Color(0xFFCEA94A).copy(alpha = .7f), Offset(w * .64f, h), Offset(w * .86f, h * .92f), 1.dp.toPx())
        drawLine(Color(0xFFCEA94A).copy(alpha = .7f), Offset(w * .86f, h * .92f), Offset(w, h * .83f), 1.dp.toPx())
        drawLine(Color(0xFFCEA94A).copy(alpha = .6f), Offset(w * .06f, h * .21f), Offset(w * .14f, h * .135f), 1.dp.toPx())
        // Gentle white veil keeps form and branding legible without an expensive blur.
        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = .72f), Color.Transparent),
            center = Offset(w * .5f, h * .35f), radius = h * .62f))
        if (dark) drawRect(Color(0xFF07182D).copy(alpha = .85f))

        // Animated flowing silhouette lines across the login backdrop.
        val wavePhase = drift * (2.0 * Math.PI).toFloat()
        val lineColors = if (dark) {
            listOf(Color(0xFF38BDF8), Color(0xFF2DD4BF), Color(0xFF818CF8))
        } else {
            listOf(Color(0xFF1D4ED8), Color(0xFF0D9488), Color(0xFF0F2942))
        }
        for (i in 0 until 7) {
            val ratio = i / 6f
            val baseY = h * (0.12f + ratio * 0.78f)
            val amp = (18f + (i % 3) * 10f).dp.toPx()
            val shift = kotlin.math.sin(wavePhase + ratio * 2.4f) * amp
            val shift2 = kotlin.math.cos(wavePhase * 0.85f + ratio * 1.9f) * amp
            val path = Path().apply {
                moveTo(-w * 0.1f, baseY + shift)
                cubicTo(
                    w * 0.28f, baseY - shift2 * 1.4f,
                    w * 0.68f, baseY + shift * 1.3f,
                    w * 1.1f, baseY - shift2 * 0.8f,
                )
            }
            val color = lineColors[i % lineColors.size].copy(alpha = if (dark) 0.16f else 0.10f)
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = (1.1f + (i % 2) * 0.7f).dp.toPx(), cap = StrokeCap.Round),
            )
        }
        val diagShift = drift * w * 0.45f
        for (j in 0 until 4) {
            val startX = ((j * w * 0.34f + diagShift) % (w * 1.35f)) - w * 0.2f
            drawLine(
                color = lineColors[j % lineColors.size].copy(alpha = if (dark) 0.14f else 0.08f),
                start = Offset(startX, 0f),
                end = Offset(startX - w * 0.28f, h),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
internal fun LoginMethod(label: String, icon: Int, selected: Boolean, enabled: Boolean,
                        modifier: Modifier, onClick: () -> Unit) {
    val selectedBrush = Brush.linearGradient(listOf(Color(0xFFCBE8CC), Color(0xFFB5E0ED)))
    Surface(shape = RoundedCornerShape(50), color = Color.Transparent,
        border = null, modifier = modifier) {
        Row(Modifier.then(if (selected) Modifier.background(selectedBrush) else Modifier)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            val color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled || selected) 1f else .6f)
            Icon(painterResource(icon), null, Modifier.size(18.dp), tint = color)
            Spacer(Modifier.width(8.dp))
            Text(label, color = color, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun LoginField(value: String, onChange: (String) -> Unit, label: String,
                       placeholder: String, icon: Int, enabled: Boolean, error: Boolean,
                       keyboard: KeyboardOptions, actions: KeyboardActions,
                       modifier: Modifier = Modifier, transformation: VisualTransformation = VisualTransformation.None,
                       trailing: (@Composable () -> Unit)? = null) {
    OutlinedTextField(value = value, onValueChange = onChange,
        placeholder = { Text(placeholder) }, singleLine = true, enabled = enabled, isError = error,
        leadingIcon = { Icon(painterResource(icon), null, Modifier.size(21.dp)) }, trailingIcon = trailing,
        visualTransformation = transformation, keyboardOptions = keyboard, keyboardActions = actions,
        shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth().heightIn(min = 54.dp).semantics { contentDescription = label },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = .9f),
            disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = .7f),
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ))
}

@Composable
internal fun StatusNotice(message: String, error: Boolean = false) {
    Surface(color = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(message, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall,
            color = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun GradientLoginButton(
    busy: Boolean,
    enabled: Boolean,
    dark: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    trailingIcon: Int? = R.drawable.auth_arrow,
    onClick: () -> Unit
) {
    val colors = if (dark) listOf(AuthColors.Blue, AuthColors.Green) else listOf(AuthColors.Green, AuthColors.Blue)
    val foreground = if (dark) AuthColors.Ink else Color.White
    Button(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = foreground,
            disabledContainerColor = Color.Transparent, disabledContentColor = foreground.copy(alpha = .65f)),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        modifier = modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(50))
            .background(Brush.linearGradient(colors.map { it.copy(alpha = if (enabled || busy) 1f else .35f) }))
            .semantics { liveRegion = LiveRegionMode.Polite }) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = foreground, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        }
        Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        if (!busy && trailingIcon != null) {
            Spacer(Modifier.width(12.dp))
            Icon(painterResource(trailingIcon), null, Modifier.size(20.dp))
        }
    }
}

@Preview(name = "Login terang", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun LoginLightPreview() {
    HrisLoginScreen(AuthState.SignedOut, { _, _ -> }, {})
}

@Preview(name = "Login gelap", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun LoginDarkPreview() {
    HrisLoginScreen(AuthState.SignedOut, { _, _ -> }, {}, initialDarkTheme = true)
}

@Preview(name = "Login gagal - layar kecil", widthDp = 320, heightDp = 640, showBackground = true)
@Composable
private fun LoginErrorPreview() {
    HrisLoginScreen(AuthState.SignInFailed("Email atau kata sandi tidak sesuai. Silakan coba lagi."), { _, _ -> }, {})
}

@Preview(name = "Memeriksa sesi", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun LoginLoadingPreview() {
    HrisLoginScreen(AuthState.Loading, { _, _ -> }, {})
}

@Preview(name = "Akses belum tersedia", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun LoginUnavailablePreview() {
    HrisLoginScreen(AuthState.ConfigRequired(""), { _, _ -> }, {})
}
