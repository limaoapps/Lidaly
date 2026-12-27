package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.AppLockGuard
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.EmeraldSecondary

object LegalLinks {
    const val PRIVACY_POLICY_URL = "https://gen-lang-client-0704550382.web.app/privacidade.html"
    const val ACCOUNT_DELETION_URL = "https://gen-lang-client-0704550382.web.app/excluir-conta.html"

    fun openExternalUrl(context: Context, url: String) {
        AppLockGuard.allowExternalLaunch()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.PrivacyTip,
                        contentDescription = null,
                        tint = EmeraldSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Política de Privacidade • Lidaly",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "Última atualização: 26/12/2026 • Aplicativo Lidaly",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "O Lidaly respeita a sua privacidade e trata dados pessoais em conformidade com a Lei Geral de Proteção de Dados (LGPD - Lei nº 13.709/2018).",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        LegalSectionCard(
            title = "1. Dados coletados",
            body = "• Conta Google (autenticação): nome, endereço de e-mail e identificador único (UID) para acesso seguro e sincronização.\n" +
                "• Dados profissionais e operacionais: informações da sua empresa, clientes (nome/razão social, CPF/CNPJ, telefone, endereço), catálogo, orçamentos, visitas técnicas, agendamentos, ordens de serviço e despesas.\n" +
                "• Fotos, assinaturas e comprovantes: imagens capturadas pela câmera ou escolhidas via seletor de mídia do Android ficam salvas localmente no aparelho. Solicitações enviadas por clientes nos links públicos transitam temporariamente pela nuvem até serem baixadas e podem ser limpas automaticamente.\n" +
                "• Google Drive (opcional, Plano Pro): quando autorizado por você, compacta e armazena fotos, comprovantes, assinaturas e logo na pasta oculta do aplicativo (drive.appdata) no seu próprio Google Drive.\n" +
                "• Assinaturas: compras do Lidaly Pro são processadas exclusivamente pela Google Play Billing; não armazenamos números de cartão.",
        )

        LegalSectionCard(
            title = "2. Finalidade e compartilhamento",
            body = "Seus dados são utilizados exclusivamente para operar o aplicativo, gerar orçamentos e PDFs, sincronizar seus registros entre dispositivos e processar backups autorizados por você.\n\n" +
                "O Lidaly não vende, aluga nem compartilha dados para fins de publicidade. O armazenamento e a autenticação utilizam infraestrutura segura do Google Firebase / Google Cloud.",
        )

        LegalSectionCard(
            title = "3. Retenção, direitos e exclusão de conta",
            body = "Você pode atualizar, exportar (PDF ou backup no Drive) ou excluir seus registros a qualquer momento. Também é possível excluir permanentemente sua conta e todos os dados na nuvem e neste dispositivo em Configurações → Privacidade, Termos e Conta → Excluir conta.",
        )

        LegalSectionCard(
            title = "4. Termos de Uso e Assinatura",
            body = "• O plano gratuito oferece limites mensais de orçamentos, clientes, materiais e visitas.\n" +
                "• O Lidaly Pro é uma assinatura mensal gerenciada e cobrada pela Google Play Store, com renovação automática salvo cancelamento nas configurações da Google Play até 24h antes do término do período vigente.\n" +
                "• Você é responsável pela veracidade dos dados fiscais, orçamentos, garantias e documentos emitidos aos seus clientes.",
        )

        OutlinedButton(
            onClick = { LegalLinks.openExternalUrl(context, LegalLinks.PRIVACY_POLICY_URL) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_external_privacy_url_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Abrir versão web completa")
        }

        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldSecondary,
                contentColor = Color.White,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("privacy_back_button"),
        ) {
            Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Entendi")
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LegalSectionCard(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun DeleteAccountDialog(
    userEmail: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    var confirmWord by remember { mutableStateOf("") }
    val canConfirm = confirmWord.trim().uppercase() == "EXCLUIR" && !isBusy

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Excluir conta permanentemente?",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Esta ação é irreversível para a conta ${userEmail.orEmpty().ifBlank { "conectada" }} e removerá imediatamente:\n" +
                        "• Seu perfil, link público e credenciais de acesso\n" +
                        "• Todos os clientes, orçamentos, OS, agenda, visitas, catálogo e despesas da nuvem\n" +
                        "• Fotos, assinaturas e comprovantes salvos neste aparelho\n\n" +
                        "Se você possui assinatura ativa do Lidaly Pro, lembre-se de cancelar também nas Assinaturas da Google Play Store.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = confirmWord,
                    onValueChange = { confirmWord = it },
                    label = { Text("Digite EXCLUIR para confirmar") },
                    placeholder = { Text("EXCLUIR") },
                    singleLine = true,
                    enabled = !isBusy,
                    colors = appTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_account_confirm_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = canConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_delete_account_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Excluindo...")
                } else {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Excluir tudo")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.testTag("cancel_delete_account_button"),
            ) {
                Text("Cancelar")
            }
        },
    )
}
