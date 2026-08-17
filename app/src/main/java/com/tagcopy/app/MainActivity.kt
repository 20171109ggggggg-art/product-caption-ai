package com.tagcopy.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayOutputStream

private val InkColor = Color(0xFF1C2331)
private val PaperColor = Color(0xFFFBF7F0)
private val AccentColor = Color(0xFFE8622C)
private val SageColor = Color(0xFF8A9A87)
private val MutedColor = Color(0xFF8C8880)

class MainActivity : ComponentActivity() {
    private val viewModel: CaptionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AppRoot(viewModel)
            }
        }
    }
}

private enum class Screen { MAIN, SETTINGS, SAVED }

@Composable
fun AppRoot(viewModel: CaptionViewModel) {
    var screen by remember { mutableStateOf(Screen.MAIN) }
    when (screen) {
        Screen.SETTINGS -> SettingsScreen(viewModel, onBack = { screen = Screen.MAIN })
        Screen.SAVED -> SavedCaptionsScreen(viewModel, onBack = { screen = Screen.MAIN })
        Screen.MAIN -> MainScreen(
            viewModel,
            onOpenSettings = { screen = Screen.SETTINGS },
            onOpenSaved = { screen = Screen.SAVED }
        )
    }
}

@Composable
fun MainScreen(viewModel: CaptionViewModel, onOpenSettings: () -> Unit, onOpenSaved: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val provider by viewModel.selectedProvider.collectAsState()
    val style by viewModel.selectedStyle.collectAsState()
    val outputLanguage by viewModel.outputLanguage.collectAsState()
    val productName by viewModel.productName.collectAsState()
    val productInfo by viewModel.productInfo.collectAsState()
    val imageBase64 by viewModel.imageBase64.collectAsState()
    val state by viewModel.state.collectAsState()
    val apiKeys by viewModel.apiKeys.collectAsState()

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        context.contentResolver.openInputStream(uri)?.use { input ->
            val original = BitmapFactory.decodeStream(input)
            if (original != null) {
                val scaled = scaleBitmap(original, 1024)
                previewBitmap = scaled
                viewModel.onImageSelected(bitmapToBase64(scaled))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaperColor)
            .verticalScroll(rememberScrollState())
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp, 28.dp, 20.dp, 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("聯盟行銷 · 文案產生器", fontSize = 12.sp, color = MutedColor, letterSpacing = 1.sp)
                Spacer(Modifier.height(4.dp))
                Text("出貨前，先貼上標籤", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = InkColor)
            }
            Row {
                IconButtonLike(text = "已存文案", onClick = onOpenSaved)
                Spacer(Modifier.width(4.dp))
                IconButtonLike(text = "設定", onClick = onOpenSettings)
            }
        }
        Divider(color = InkColor, thickness = 2.dp)

        Column(modifier = Modifier.padding(20.dp)) {

            SectionLabel("商品圖片（選填）")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (previewBitmap != null) 220.dp else 160.dp)
                    .background(Color.White)
                    .clickable { pickImageLauncher.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "商品預覽",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("+", fontSize = 32.sp, color = MutedColor)
                        Spacer(Modifier.height(6.dp))
                        Text("點擊上傳商品照片", fontSize = 13.sp, color = MutedColor)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("商品名稱")
            OutlinedTextField(
                value = productName,
                onValueChange = viewModel::onProductNameChange,
                placeholder = { Text("例如：BONJOUR 遠紅外線循環機能鞋") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(0.dp)
            )

            Spacer(Modifier.height(16.dp))
            SectionLabel("商品資訊／賣點（選填）")
            OutlinedTextField(
                value = productInfo,
                onValueChange = viewModel::onProductInfoChange,
                placeholder = { Text("材質、特色、價格、適用場合……") },
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = RoundedCornerShape(0.dp)
            )

            Spacer(Modifier.height(20.dp))
            SectionLabel("AI 供應商")
            FlowRowChips(
                options = AiProvider.entries.map { it.label },
                selected = provider.label,
                onSelect = { label -> viewModel.onProviderChange(AiProvider.entries.first { it.label == label }) }
            )
            if (!provider.supportsVision) {
                Spacer(Modifier.height(6.dp))
                Text("此供應商不支援讀圖，將只依商品名稱／賣點文字生成", fontSize = 12.sp, color = MutedColor)
            }
            if (apiKeys[provider].isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text("尚未設定 ${provider.label} 的 API Key，請先到設定頁填入", fontSize = 12.sp, color = AccentColor)
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("文案風格")
            FlowRowChips(
                options = CaptionStyle.entries.map { it.label },
                selected = style.label,
                onSelect = { label -> viewModel.onStyleChange(CaptionStyle.fromLabel(label)) }
            )

            Spacer(Modifier.height(20.dp))
            SectionLabel("輸出語言／市場風格")
            FlowRowChips(
                options = OutputLanguage.entries.map { it.label },
                selected = outputLanguage.label,
                onSelect = { label -> viewModel.onOutputLanguageChange(OutputLanguage.fromLabel(label)) }
            )

            Spacer(Modifier.height(26.dp))
            val isLoading = state is GenerateState.Loading
            Button(
                onClick = { viewModel.generate() },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (isLoading) MutedColor else AccentColor)
            ) {
                Text(if (isLoading) "產生中…" else "產生貼文文案", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            val currentState = state
            if (currentState is GenerateState.Error) {
                Spacer(Modifier.height(14.dp))
                Text(
                    currentState.message,
                    color = AccentColor,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AccentColor.copy(alpha = 0.1f))
                        .padding(12.dp)
                )
            }

            if (currentState is GenerateState.Success) {
                Spacer(Modifier.height(28.dp))
                Text("產出結果 · ${currentState.results.size} 則", fontSize = 12.sp, color = MutedColor, letterSpacing = 1.sp)
                Spacer(Modifier.height(12.dp))
                currentState.results.forEach { result ->
                    ResultCard(
                        result,
                        onCopy = { clipboard.setText(AnnotatedString(result.caption)) },
                        onSave = { viewModel.saveCaption(result) }
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = InkColor)
    Spacer(Modifier.height(8.dp))
}

@Composable
fun IconButtonLike(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(Color.Transparent)
            .clickable { onClick() }
            .padding(6.dp)
    ) {
        Text(text, fontSize = 13.sp, color = InkColor, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FlowRowChips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    // 簡易換行排列，避免額外依賴 accompanist flowlayout
    val rows = remember(options) { options.chunked(2) }
    Column {
        rows.forEach { row ->
            Row(modifier = Modifier.padding(bottom = 8.dp)) {
                row.forEach { opt ->
                    val isSelected = opt == selected
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .background(if (isSelected) InkColor else Color.Transparent)
                            .clickable { onSelect(opt) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            opt,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) PaperColor else InkColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ResultCard(result: CaptionResult, onCopy: () -> Unit, onSave: () -> Unit) {
    var copied by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(18.dp)
    ) {
        Text(result.title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SageColor, letterSpacing = 0.5.sp)
        Spacer(Modifier.height(10.dp))
        Text(result.caption, fontSize = 15.sp, lineHeight = 24.sp, color = InkColor)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    onCopy()
                    copied = true
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (copied) SageColor else Color.Transparent,
                    contentColor = if (copied) Color.White else InkColor
                )
            ) {
                Text(if (copied) "已複製 ✓" else "複製文案", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = {
                    onSave()
                    saved = true
                },
                enabled = !saved,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (saved) AccentColor else Color.Transparent,
                    contentColor = if (saved) Color.White else InkColor,
                    disabledContainerColor = AccentColor,
                    disabledContentColor = Color.White
                )
            ) {
                Text(if (saved) "已存檔 ⭐" else "存檔", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SettingsScreen(viewModel: CaptionViewModel, onBack: () -> Unit) {
    val apiKeys by viewModel.apiKeys.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaperColor)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("← 返回", fontSize = 14.sp, color = InkColor, modifier = Modifier.clickable { onBack() })
        }
        Spacer(Modifier.height(16.dp))
        Text("API Key 設定", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = InkColor)
        Spacer(Modifier.height(6.dp))
        Text(
            "Key 只會儲存在你自己的手機裡，直接呼叫各家官方 API，不會經過任何第三方伺服器。",
            fontSize = 12.sp,
            color = MutedColor,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(24.dp))

        AiProvider.entries.forEach { provider ->
            Text(provider.label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = InkColor)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = apiKeys[provider] ?: "",
                onValueChange = { viewModel.onApiKeyChange(provider, it) },
                placeholder = { Text("貼上 API Key") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(0.dp),
                singleLine = true
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedCaptionsScreen(viewModel: CaptionViewModel, onBack: () -> Unit) {
    val allSaved by viewModel.savedCaptions.collectAsState()
    val clipboard = LocalClipboardManager.current
    var query by remember { mutableStateOf("") }

    val filtered = remember(allSaved, query) {
        if (query.isBlank()) allSaved
        else allSaved.filter { it.productName.contains(query, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaperColor)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("← 返回", fontSize = 14.sp, color = InkColor, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.height(16.dp))
            Text("已存文案", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = InkColor)
            Spacer(Modifier.height(6.dp))
            Text("共 ${allSaved.size} 則，左滑可刪除", fontSize = 12.sp, color = MutedColor)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜尋商品名稱") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(0.dp),
                singleLine = true
            )
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (allSaved.isEmpty()) "還沒有存檔的文案" else "找不到符合的商品",
                    fontSize = 13.sp,
                    color = MutedColor
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, 20.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    SavedCaptionRow(
                        item = item,
                        onCopy = { clipboard.setText(AnnotatedString(item.caption)) },
                        onDelete = { viewModel.deleteSavedCaption(item) }
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedCaptionRow(item: SavedCaption, onCopy: () -> Unit, onDelete: () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AccentColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text("刪除", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    ) {
        var copied by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(16.dp)
                .clickable {
                    onCopy()
                    copied = true
                }
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(item.productName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = InkColor)
                Text(item.style, fontSize = 11.sp, color = SageColor)
            }
            Spacer(Modifier.height(8.dp))
            Text(item.caption, fontSize = 14.sp, lineHeight = 21.sp, color = InkColor, maxLines = 4)
            Spacer(Modifier.height(8.dp))
            Text(if (copied) "已複製到剪貼簿 ✓" else "點擊卡片複製文案", fontSize = 11.sp, color = if (copied) SageColor else MutedColor)
        }
    }
}

private fun scaleBitmap(bitmap: Bitmap, maxDim: Int): Bitmap {
    val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
    val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, w, h, true)
}

private fun bitmapToBase64(bitmap: Bitmap): String {
    val stream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
    return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
}
