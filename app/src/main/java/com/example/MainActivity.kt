package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.CaliperRed
import com.example.ui.theme.CarbonGray
import com.example.ui.theme.OffWhite
import com.example.ui.theme.SlateBlack
import com.example.ui.theme.DarkCharcoal
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.BackgroundLight
import com.example.ui.theme.SurfaceLight
import com.example.ui.theme.PrintBlue
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    WorkOrderApp(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

// AndroidViewModel for persistent auto-save state (mimicking localStorage)
class WorkOrderViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("quality_freios_pref", Context.MODE_PRIVATE)

    var clienteState = mutableStateOf(prefs.getString("cliente", "") ?: "")
    var telefoneState = mutableStateOf(prefs.getString("telefone", "") ?: "")
    var cpfState = mutableStateOf(prefs.getString("cpf", "") ?: "")
    var enderecoState = mutableStateOf(prefs.getString("endereco", "") ?: "")
    var veiculoState = mutableStateOf(prefs.getString("veiculo", "") ?: "")
    var placaState = mutableStateOf(prefs.getString("placa", "") ?: "")
    var kmState = mutableStateOf(prefs.getString("km", "") ?: "")
    var valorState = mutableStateOf(prefs.getString("valor", "") ?: "")
    var servicoState = mutableStateOf(prefs.getString("servico", "") ?: "")
    var pecasState = mutableStateOf(prefs.getString("pecas", "") ?: "")
    var observacoesState = mutableStateOf(prefs.getString("observacoes", "") ?: "")

    fun updateField(field: String, value: String) {
        val finalValue = if (field == "placa") value.uppercase() else value
        when (field) {
            "cliente" -> { clienteState.value = finalValue; prefs.edit().putString("cliente", finalValue).apply() }
            "telefone" -> { telefoneState.value = finalValue; prefs.edit().putString("telefone", finalValue).apply() }
            "cpf" -> { cpfState.value = finalValue; prefs.edit().putString("cpf", finalValue).apply() }
            "endereco" -> { enderecoState.value = finalValue; prefs.edit().putString("endereco", finalValue).apply() }
            "veiculo" -> { veiculoState.value = finalValue; prefs.edit().putString("veiculo", finalValue).apply() }
            "placa" -> { placaState.value = finalValue; prefs.edit().putString("placa", finalValue).apply() }
            "km" -> { kmState.value = finalValue; prefs.edit().putString("km", finalValue).apply() }
            "valor" -> { valorState.value = finalValue; prefs.edit().putString("valor", finalValue).apply() }
            "servico" -> { servicoState.value = finalValue; prefs.edit().putString("servico", finalValue).apply() }
            "pecas" -> { pecasState.value = finalValue; prefs.edit().putString("pecas", finalValue).apply() }
            "observacoes" -> { observacoesState.value = finalValue; prefs.edit().putString("observacoes", finalValue).apply() }
        }
    }

    fun clearAll() {
        clienteState.value = ""
        telefoneState.value = ""
        cpfState.value = ""
        enderecoState.value = ""
        veiculoState.value = ""
        placaState.value = ""
        kmState.value = ""
        valorState.value = ""
        servicoState.value = ""
        pecasState.value = ""
        observacoesState.value = ""
        prefs.edit().clear().apply()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkOrderApp(
    modifier: Modifier = Modifier,
    viewModel: WorkOrderViewModel = viewModel()
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var showValidationErrors by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var generatedPdfFile by remember { mutableStateOf<File?>(null) }
    var showPdfSuccessDialog by remember { mutableStateOf(false) }
    var showValidationWarningDialog by remember { mutableStateOf(false) }
    var missingFieldsList by remember { mutableStateOf<List<String>>(emptyList()) }

    // Helper functions for validating required fields
    fun getMissingRequiredFields(): List<String> {
        val missing = mutableListOf<String>()
        if (viewModel.clienteState.value.isBlank()) missing.add("Cliente")
        if (viewModel.telefoneState.value.isBlank()) missing.add("Telefone")
        if (viewModel.veiculoState.value.isBlank()) missing.add("Veículo")
        if (viewModel.placaState.value.isBlank()) missing.add("Placa")
        if (viewModel.servicoState.value.isBlank()) missing.add("Serviço Prestado")
        return missing
    }

    fun handleAction(onValid: () -> Unit) {
        val missing = getMissingRequiredFields()
        if (missing.isNotEmpty()) {
            missingFieldsList = missing
            showValidationErrors = true
            showValidationWarningDialog = true
        } else {
            showValidationErrors = false
            onValid()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Form Content ScrollArea
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.Transparent
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1E1E24), Color(0xFF0F0F13))
                            )
                        )
                        .padding(vertical = 24.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Brakes caliper icon logo",
                            tint = CaliperRed,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Quality Freios",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Sistema de Ordem de Serviço Automotivo",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFCFD8DC),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // 1. DADOS DO CLIENTE Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Client data icon",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "👤 Dados do Cliente",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Cliente *
                    OutlinedTextField(
                        value = viewModel.clienteState.value,
                        onValueChange = { viewModel.updateField("cliente", it) },
                        label = { Text("Cliente *") },
                        placeholder = { Text("Nome completo") },
                        modifier = Modifier.fillMaxWidth(),
                        isError = showValidationErrors && viewModel.clienteState.value.isBlank(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true
                    )
                    if (showValidationErrors && viewModel.clienteState.value.isBlank()) {
                        Text(
                            text = "Campo obrigatório",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    // Telefone *
                    OutlinedTextField(
                        value = viewModel.telefoneState.value,
                        onValueChange = { viewModel.updateField("telefone", it) },
                        label = { Text("Telefone *") },
                        placeholder = { Text("(00) 00000-0000") },
                        modifier = Modifier.fillMaxWidth(),
                        isError = showValidationErrors && viewModel.telefoneState.value.isBlank(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true
                    )
                    if (showValidationErrors && viewModel.telefoneState.value.isBlank()) {
                        Text(
                            text = "Campo obrigatório",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    // CPF
                    OutlinedTextField(
                        value = viewModel.cpfState.value,
                        onValueChange = { viewModel.updateField("cpf", it) },
                        label = { Text("CPF") },
                        placeholder = { Text("000.000.000-00") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true
                    )

                    // Endereço
                    OutlinedTextField(
                        value = viewModel.enderecoState.value,
                        onValueChange = { viewModel.updateField("endereco", it) },
                        label = { Text("Endereço") },
                        placeholder = { Text("Rua, número, bairro") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true
                    )
                }
            }

            // 2. DADOS DO VEÍCULO Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Vehicle Details Icon",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "🚗 Dados do Veículo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Veículo *
                    OutlinedTextField(
                        value = viewModel.veiculoState.value,
                        onValueChange = { viewModel.updateField("veiculo", it) },
                        label = { Text("Veículo *") },
                        placeholder = { Text("Marca / Modelo / Ano") },
                        modifier = Modifier.fillMaxWidth(),
                        isError = showValidationErrors && viewModel.veiculoState.value.isBlank(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true
                    )
                    if (showValidationErrors && viewModel.veiculoState.value.isBlank()) {
                        Text(
                            text = "Campo obrigatório",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    // Placa *
                    OutlinedTextField(
                        value = viewModel.placaState.value,
                        onValueChange = { viewModel.updateField("placa", it) },
                        label = { Text("Placa *") },
                        placeholder = { Text("ABC-1234") },
                        modifier = Modifier.fillMaxWidth(),
                        isError = showValidationErrors && viewModel.placaState.value.isBlank(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true
                    )
                    if (showValidationErrors && viewModel.placaState.value.isBlank()) {
                        Text(
                            text = "Campo obrigatório",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    // KM
                    OutlinedTextField(
                        value = viewModel.kmState.value,
                        onValueChange = { viewModel.updateField("km", it) },
                        label = { Text("KM") },
                        placeholder = { Text("Quilometragem atual") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true
                    )

                    // Valor OS
                    OutlinedTextField(
                        value = viewModel.valorState.value,
                        onValueChange = { viewModel.updateField("valor", it) },
                        label = { Text("Valor Total (R$)") },
                        placeholder = { Text("R$ 0,00") },
                        prefix = { Text("R$ ") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true
                    )
                }
            }

            // 3. DETALHES DO SERVIÇO Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Work description icon",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "🔧 Serviço e Detalhes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Serviço Prestado *
                    OutlinedTextField(
                        value = viewModel.servicoState.value,
                        onValueChange = { viewModel.updateField("servico", it) },
                        label = { Text("Serviço Prestado *") },
                        placeholder = { Text("Descreva os serviços realizados...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp),
                        isError = showValidationErrors && viewModel.servicoState.value.isBlank(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences
                        ),
                        maxLines = 5
                    )
                    if (showValidationErrors && viewModel.servicoState.value.isBlank()) {
                        Text(
                            text = "Campo obrigatório",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    // Peças Utilizadas
                    OutlinedTextField(
                        value = viewModel.pecasState.value,
                        onValueChange = { viewModel.updateField("pecas", it) },
                        label = { Text("Peças Utilizadas") },
                        placeholder = { Text("Liste as peças trocadas/reparadas...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(95.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences
                        ),
                        maxLines = 4
                    )

                    // Observações
                    OutlinedTextField(
                        value = viewModel.observacoesState.value,
                        onValueChange = { viewModel.updateField("observacoes", it) },
                        label = { Text("Observações") },
                        placeholder = { Text("Garantia, recomendações, etc.") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(85.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences
                        ),
                        maxLines = 3
                    )
                }
            }

            // Quality Freios Footer Label
            Text(
                text = "Quality Freios © 2026 - Qualidade e segurança em freios",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }

        // Action Buttons Row (Fixed Bottom)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 8.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Layout buttons nicely as a 2x2 grid to occupy the footer cleanly
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // WhatsApp
                    Button(
                        onClick = {
                            handleAction {
                                val text = generateWorkOrderFormattedText(viewModel)
                                shareTextWhatsApp(context, text)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Text("💬 WhatsApp", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    // Gerar PDF
                    Button(
                        onClick = {
                            handleAction {
                                val file = generatePdfFile(context, viewModel)
                                if (file != null) {
                                    generatedPdfFile = file
                                    showPdfSuccessDialog = true
                                } else {
                                    Toast.makeText(context, "Erro ao gerar PDF", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CaliperRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Text("📄 Gerar PDF", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Imprimir
                    Button(
                        onClick = {
                            handleAction {
                                val file = generatePdfFile(context, viewModel)
                                if (file != null) {
                                    printPdf(context, file)
                                } else {
                                    Toast.makeText(context, "Erro ao preparar impressão", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrintBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Text("🖨️ Imprimir", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    // Limpar
                    Button(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Text("🗑️ Limpar", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }

    // --- DIALOGS ---

    // 1. Validation Warning Dialog
    if (showValidationWarningDialog) {
        AlertDialog(
            onDismissRequest = { showValidationWarningDialog = false },
            title = { Text("⚠️ Campos Obrigatórios") },
            text = {
                Column {
                    Text("Por favor, preencha os campos obrigatórios marcados com *:")
                    Spacer(modifier = Modifier.height(12.dp))
                    missingFieldsList.forEach { field ->
                        Text("• $field", fontWeight = FontWeight.Bold, color = CaliperRed)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showValidationWarningDialog = false }) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 2. Clear Form Confirmation Dialog
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("🗑️ Limpar Formulário") },
            text = { Text("Tem certeza que deseja limpar todos os dados do formulário?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAll()
                        showClearDialog = false
                        showValidationErrors = false
                        Toast.makeText(context, "✅ Formulário limpo com sucesso!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sim, Limpar", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancelar")
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 3. PDF Success Actions Dialog
    if (showPdfSuccessDialog) {
        val file = generatedPdfFile
        AlertDialog(
            onDismissRequest = { showPdfSuccessDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = "Success icon", tint = Color(0xFF4CAF50))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PDF Gerado com Sucesso!")
                }
            },
            text = {
                Column {
                    Text("Ordem de serviço gerada com sucesso sob o arquivo:")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(file?.name ?: "", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Deseja abrir o arquivo gerado ou compartilhá-lo com outro aplicativo?")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPdfSuccessDialog = false
                        if (file != null) openPdfFile(context, file)
                    }
                ) {
                    Text("Abrir PDF")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showPdfSuccessDialog = false
                            if (file != null) sharePdfFile(context, file)
                        }
                    ) {
                        Text("Compartilhar")
                    }
                    TextButton(
                        onClick = { showPdfSuccessDialog = false }
                    ) {
                        Text("Fechar")
                    }
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }
}

// FORMAT TEXT & ACTIONS IMPLEMENTATIONS

fun generateWorkOrderFormattedText(viewModel: WorkOrderViewModel): String {
    val delimiter = "═══════════════════════════════════"
    val dateStr = SimpleDateFormat("dd/MM/yyyy - HH:mm", Locale.getDefault()).format(Date())
    
    val cliente = viewModel.clienteState.value.ifEmpty { "_____________________" }
    val telefone = viewModel.telefoneState.value.ifEmpty { "_____________________" }
    val cpf = viewModel.cpfState.value.ifEmpty { "_____________________" }
    val endereco = viewModel.enderecoState.value.ifEmpty { "_____________________" }
    
    val veiculo = viewModel.veiculoState.value.ifEmpty { "_____________________" }
    val placa = viewModel.placaState.value.ifEmpty { "_____________________" }
    val km = viewModel.kmState.value.ifEmpty { "_____________________" }
    val valor = viewModel.valorState.value.ifEmpty { "0,00" }
    
    val servico = viewModel.servicoState.value.ifEmpty { "_____________________" }
    val pecas = viewModel.pecasState.value.ifEmpty { "Nenhuma registrada" }
    val observacoes = viewModel.observacoesState.value.ifEmpty { "Nenhuma" }

    return """
🛠️ QUALITY FREIOS - ORDEM DE SERVIÇO
$delimiter

📅 DATA: $dateStr

👤 CLIENTE: $cliente
📞 TELEFONE: $telefone
🪪 CPF: $cpf
📍 ENDEREÇO: $endereco

🚗 VEÍCULO: $veiculo
🔢 PLACA: $placa
📏 KM: $km

$delimiter
🔧 SERVIÇO PRESTADO:
$servico

$delimiter
🧩 PEÇAS UTILIZADAS:
$pecas

$delimiter
💰 VALOR TOTAL: R$ $valor

$delimiter
📝 OBSERVAÇÕES:
$observacoes

$delimiter
👨🔧 TÉCNICO RESPONSÁVEL: _____________
📋 ASSINATURA DO CLIENTE: _____________

Quality Freios - Compromisso com sua segurança
""".trimIndent()
}

// Shares text directly to WhatsApp fallback to generic system chooser
fun shareTextWhatsApp(context: Context, text: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://api.whatsapp.com/send?text=${Uri.encode(text)}")
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar OS via"))
    }
}

// Opens the PDF using FileProvider
fun openPdfFile(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(
            context,
            "com.aistudio.qualityfreios.shzkwa.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Nenhum visualizador de PDF encontrado: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

// Shares the PDF using FileProvider
fun sharePdfFile(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(
            context,
            "com.aistudio.qualityfreios.shzkwa.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartilhar PDF da OS"))
    } catch (e: Exception) {
        Toast.makeText(context, "Erro ao compartilhar PDF: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

// Print Pdf file using Android PrintManager
fun printPdf(context: Context, file: File) {
    try {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val jobName = "Quality_Freios_OS_${System.currentTimeMillis()}"
        printManager.print(jobName, MyPrintDocumentAdapter(file), null)
    } catch (e: Exception) {
        Toast.makeText(context, "Erro ao iniciar impressão: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

// Simple Helper to obtain text wrap support inside Pdf canvas
fun createStaticLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout {
    return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.0f)
            .setIncludePad(false)
            .build()
    } else {
        @Suppress("DEPRECATION")
        StaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, false)
    }
}

// Native PDF drawing generator using Standard PdfDocument and standard system units
fun generatePdfFile(context: Context, viewModel: WorkOrderViewModel): File? {
    try {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 Size: 595 x 842 PS Points
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val dataAtual = SimpleDateFormat("dd/MM/yyyy - HH:mm", Locale.getDefault()).format(Date())

        // 1. Header block
        val headerPaint = Paint().apply {
            color = android.graphics.Color.parseColor("#121214")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, 595f, 100f, headerPaint)

        // Red Accent Line below header
        val caliperAccentPaint = Paint().apply {
            color = android.graphics.Color.parseColor("#D32F2F")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 100f, 595f, 104f, caliperAccentPaint)

        // Header text painting
        val titleTextPaint = TextPaint().apply {
            color = android.graphics.Color.WHITE
            textSize = 22f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subTextPaint = TextPaint().apply {
            color = android.graphics.Color.parseColor("#B0BEC5")
            textSize = 10f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        
        canvas.drawText("QUALITY FREIOS", 40f, 48f, titleTextPaint)
        canvas.drawText("Ordem de Serviço Automotivo", 40f, 72f, subTextPaint)

        // Header timestamp text on right
        val timestampPaint = Paint().apply {
            color = android.graphics.Color.parseColor("#90A4AE")
            textSize = 9f
            isAntiAlias = true
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Emitido: $dataAtual", 555f, 48f, timestampPaint)

        // Body drawing configuration
        var yPos = 135f
        val margin = 40f
        val contentWidth = 515

        val sectionHeadingPaint = TextPaint().apply {
            color = android.graphics.Color.parseColor("#121214")
            textSize = 11f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelTextPaint = TextPaint().apply {
            color = android.graphics.Color.parseColor("#546E7A")
            textSize = 8f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valTextPaint = TextPaint().apply {
            color = android.graphics.Color.BLACK
            textSize = 10f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val totalValueTextPaint = TextPaint().apply {
            color = android.graphics.Color.parseColor("#D32F2F")
            textSize = 13f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = android.graphics.Color.parseColor("#CFD8DC")
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }

        fun drawSection(title: String) {
            canvas.drawText(title, margin, yPos, sectionHeadingPaint)
            canvas.drawLine(margin, yPos + 4f, 555f, yPos + 4f, caliperAccentPaint)
            yPos += 20f
        }

        fun drawField(label: String, value: String) {
            val content = value.ifEmpty { "_____________________" }
            canvas.drawText(label.uppercase(), margin, yPos, labelTextPaint)
            
            val staticLayout = createStaticLayout(content, valTextPaint, contentWidth)
            canvas.save()
            canvas.translate(margin, yPos + 4f)
            staticLayout.draw(canvas)
            canvas.restore()
            
            yPos += 14f + staticLayout.height + 8f
        }

        // --- CLIENT ---
        drawSection("👤 INFORMAÇÕES DO CLIENTE")
        drawField("Cliente", viewModel.clienteState.value)
        drawField("Telefone", viewModel.telefoneState.value)
        if (viewModel.cpfState.value.isNotEmpty()) {
            drawField("CPF", viewModel.cpfState.value)
        }
        if (viewModel.enderecoState.value.isNotEmpty()) {
            drawField("Endereço", viewModel.enderecoState.value)
        }

        // Space separation
        yPos += 8f

        // --- VEHICLE ---
        drawSection("🚗 DADOS DO VEÍCULO")
        drawField("Veículo", viewModel.veiculoState.value)
        drawField("Placa", viewModel.placaState.value)
        if (viewModel.kmState.value.isNotEmpty()) {
            drawField("KM", viewModel.kmState.value)
        }

        yPos += 8f

        // --- WORK / SERVICES ---
        drawSection("🔧 DETALHES DA MANUTENÇÃO")
        drawField("Serviço Prestado", viewModel.servicoState.value)
        
        if (viewModel.pecasState.value.isNotEmpty()) {
            drawField("Peças Utilizadas", viewModel.pecasState.value)
        }
        if (viewModel.observacoesState.value.isNotEmpty()) {
            drawField("Observações", viewModel.observacoesState.value)
        }

        // Pricing Block
        canvas.drawText("VALOR TOTAL", margin, yPos, labelTextPaint)
        val rVal = if (viewModel.valorState.value.isEmpty()) "0,00" else viewModel.valorState.value
        canvas.drawText("R$ $rVal", margin, yPos + 18f, totalValueTextPaint)
        yPos += 50f

        // Handle signature positioning safely at bottom
        if (yPos < 710f) {
            yPos = 710f
        } else {
            // Give some buffer in case text is long
            yPos += 20f
        }

        // Draw signatures
        canvas.drawLine(margin, yPos, 230f, yPos, linePaint)
        canvas.drawText("TÉCNICO RESPONSÁVEL", margin, yPos + 12f, labelTextPaint)

        canvas.drawLine(340f, yPos, 555f, yPos, linePaint)
        canvas.drawText("ASSINATURA DO CLIENTE", 340f, yPos + 12f, labelTextPaint)

        // Footer Brand Info
        val footerPaint = Paint().apply {
            color = android.graphics.Color.parseColor("#90A4AE")
            textSize = 8.5f
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Quality Freios - Compromisso com sua segurança", 297.5f, 810f, footerPaint)

        pdfDocument.finishPage(page)

        // Write resulting bytes to the target file
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val plateName = viewModel.placaState.value.replace("[^a-zA-Z0-9]".toRegex(), "").ifEmpty { "OS" }
        val filename = "OS_${plateName}_$dateStamp.pdf"
        
        val pdfFile = File(context.cacheDir, filename)
        val fileOutputStream = FileOutputStream(pdfFile)
        pdfDocument.writeTo(fileOutputStream)
        pdfDocument.close()
        fileOutputStream.close()
        
        return pdfFile
    } catch (e: Exception) {
        e.printStackTrace()
        return null
    }
}

// Print adapter that streams generated PDF to system service
class MyPrintDocumentAdapter(private val file: File) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onLayoutCancelled()
            return
        }

        val info = PrintDocumentInfo.Builder(file.name)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
            .build()

        callback?.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out android.print.PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?
    ) {
        var input: FileInputStream? = null
        var output: FileOutputStream? = null

        try {
            input = FileInputStream(file)
            output = FileOutputStream(destination?.fileDescriptor)

            val buf = ByteArray(16384)
            var bytesRead: Int
            while (input.read(buf).also { bytesRead = it } >= 0) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    return
                }
                output.write(buf, 0, bytesRead)
            }

            callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback?.onWriteFailed(e.toString())
        } finally {
            try {
                input?.close()
                output?.close()
            } catch (e: Exception) {
                // ignore close errors securely
            }
        }
    }
}
