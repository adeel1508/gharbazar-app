package com.example.ui.screens

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FirebaseClient
import com.example.data.SupportConfig
import com.example.ui.theme.AccentOrange
import com.google.firebase.firestore.FieldValue
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

private data class ChatMessage(
  val text: String,
  val isUser: Boolean,
)

/**
 * Contact Us / Support screen.
 *
 * Top: AI live chat. While [SupportConfig.WORKER_BASE_URL] is empty the chat
 * only shows the "being set up" notice and never fabricates a reply — no
 * fake AI answers, ever. Once the Worker is deployed, messages POST to
 * `$base/api/chat` and the real reply is shown.
 *
 * Bottom: support request form. Submit ALWAYS writes to the Firestore
 * `support_requests` collection (same schema as the website, see
 * js/support.js) — that write is the source of truth. When the Worker URL
 * is set, the request is also POSTed to `$base/api/support` best-effort for
 * email delivery; if that fails the customer still sees success.
 *
 * No WhatsApp number is shown anywhere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactScreen(
  onBack: () -> Unit,
  onOpenReturns: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val workerBaseUrl = SupportConfig.WORKER_BASE_URL.trim().trimEnd('/')
  val chatEnabled = workerBaseUrl.isNotEmpty()

  var messages by remember(chatEnabled) {
    mutableStateOf(
      if (chatEnabled) {
        emptyList()
      } else {
        listOf(
          ChatMessage(
            text = "Live chat is being set up — please use the form below.",
            isUser = false,
          )
        )
      }
    )
  }
  var chatInput by remember { mutableStateOf("") }
  var chatSending by remember { mutableStateOf(false) }

  var name by remember { mutableStateOf("") }
  var contact by remember { mutableStateOf("") }
  var orderNumber by remember { mutableStateOf("") }
  var issue by remember { mutableStateOf("") }
  var formStatus by remember { mutableStateOf<String?>(null) }
  var formStatusIsError by remember { mutableStateOf(false) }
  var formSending by remember { mutableStateOf(false) }

  fun sendChatMessage() {
    val text = chatInput.trim()
    if (!chatEnabled || chatSending || text.isEmpty()) return
    chatInput = ""
    chatSending = true
    messages = messages + ChatMessage(text = text, isUser = true)
    scope.launch {
      val reply =
        withContext(Dispatchers.IO) {
          postChatMessage(workerBaseUrl, text)
        }
      messages = messages + ChatMessage(text = reply, isUser = false)
      chatSending = false
    }
  }

  fun submitSupportRequest() {
    val cleanName = name.trim()
    val cleanContact = contact.trim()
    val cleanIssue = issue.trim()
    if (cleanName.isEmpty() || cleanContact.isEmpty() || cleanIssue.isEmpty()) {
      formStatus = context.getString(R.string.support_validation_error)
      formStatusIsError = true
      return
    }
    if (formSending) return
    formSending = true
    formStatus = null
    val cleanOrder = orderNumber.trim()
    scope.launch {
      val saved =
        withContext(Dispatchers.IO) {
          saveSupportRequest(
            context = context,
            name = cleanName,
            contact = cleanContact,
            orderNumber = cleanOrder,
            issue = cleanIssue,
          )
        }
      if (saved) {
        // Best-effort email notification via the Worker; a failure here
        // never changes the success shown to the customer.
        if (chatEnabled) {
          withContext(Dispatchers.IO) {
            runCatching {
              postSupportNotification(
                workerBaseUrl,
                cleanName,
                cleanContact,
                cleanOrder,
                cleanIssue,
              )
            }.onFailure { err ->
              Log.w(TAG, "Support email notification failed (request is saved): ${err.message}")
            }
          }
        }
        name = ""
        contact = ""
        orderNumber = ""
        issue = ""
        formStatus = context.getString(R.string.support_success)
        formStatusIsError = false
      } else {
        formStatus = context.getString(R.string.support_error)
        formStatusIsError = true
      }
      formSending = false
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.contact_title),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("contact_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.back),
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
          ),
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = stringResource(R.string.contact_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      // --- AI live chat ---
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
          ),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.support_chat_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )

          if (messages.isEmpty()) {
            Text(
              text = stringResource(R.string.support_chat_empty_hint),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            messages.forEach { message ->
              Surface(
                color =
                  if (message.isUser) {
                    MaterialTheme.colorScheme.primaryContainer
                  } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                  },
                shape = MaterialTheme.shapes.small,
                modifier =
                  Modifier.fillMaxWidth(0.92f)
                    .align(
                      if (message.isUser) Alignment.End else Alignment.Start
                    ),
              ) {
                Text(
                  text = message.text,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
              }
            }
          }

          if (chatSending) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
              )
              Text(
                text = "…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = chatInput,
              onValueChange = { chatInput = it },
              enabled = chatEnabled && !chatSending,
              placeholder = {
                Text(text = stringResource(R.string.support_chat_input_hint))
              },
              singleLine = true,
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Text,
                  imeAction = ImeAction.Send,
                ),
              modifier =
                Modifier.weight(1f).testTag("support_chat_input"),
            )
            IconButton(
              onClick = { sendChatMessage() },
              enabled = chatEnabled && !chatSending && chatInput.isNotBlank(),
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("support_chat_send_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.support_chat_send),
                // Safed Bright: chat send is an orange CTA accent.
                tint = AccentOrange,
              )
            }
          }
          if (!chatEnabled) {
            Text(
              text = stringResource(R.string.support_chat_setup_notice),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // --- Support request form ---
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
          ),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.support_form_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.support_form_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(text = stringResource(R.string.support_name_label)) },
            singleLine = true,
            keyboardOptions =
              KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("support_name_field"),
          )
          OutlinedTextField(
            value = contact,
            onValueChange = { contact = it },
            label = { Text(text = stringResource(R.string.support_contact_label)) },
            singleLine = true,
            keyboardOptions =
              KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("support_contact_field"),
          )
          OutlinedTextField(
            value = orderNumber,
            onValueChange = { orderNumber = it },
            label = { Text(text = stringResource(R.string.support_order_label)) },
            singleLine = true,
            keyboardOptions =
              KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("support_order_field"),
          )
          OutlinedTextField(
            value = issue,
            onValueChange = { issue = it },
            label = { Text(text = stringResource(R.string.support_issue_label)) },
            minLines = 4,
            keyboardOptions =
              KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().testTag("support_issue_field"),
          )

          formStatus?.let { status ->
            Text(
              text = status,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color =
                if (formStatusIsError) {
                  MaterialTheme.colorScheme.error
                } else {
                  MaterialTheme.colorScheme.primary
                },
            )
          }

          Button(
            onClick = { submitSupportRequest() },
            enabled = !formSending,
            modifier =
              Modifier.fillMaxWidth()
                .height(50.dp)
                .testTag("support_submit_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            if (formSending) {
              CircularProgressIndicator(
                modifier = Modifier.padding(end = 8.dp),
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
            Text(text = stringResource(R.string.support_submit))
          }
        }
      }

      TextButton(
        onClick = onOpenReturns,
        modifier = Modifier.align(Alignment.CenterHorizontally).testTag("contact_returns_link"),
      ) {
        Text(text = stringResource(R.string.returns_contact_link))
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

private const val TAG = "ContactScreen"

/**
 * POSTs a chat message to the Worker and returns the assistant's reply.
 * Never invents a reply: on any failure the caller shows the
 * "couldn't reach support" message instead.
 */
private suspend fun postChatMessage(baseUrl: String, message: String): String {
  return runCatching {
    val body = JSONObject().put("message", message).toString()
    val response = postJson("$baseUrl/api/chat", body)
    parseChatReply(response)
  }.onFailure { err ->
    Log.w(TAG, "Chat request failed: ${err.message}")
  }.getOrElse { "Couldn't reach support right now — please use the form below." }
}

/** Best-effort support email notification; the Firestore write is the source of truth. */
private suspend fun postSupportNotification(
  baseUrl: String,
  name: String,
  contact: String,
  orderNumber: String,
  issue: String,
) {
  val body =
    JSONObject()
      .put("name", name)
      .put("contact", contact)
      .put("orderNumber", orderNumber)
      .put("issue", issue)
      .toString()
  postJson("$baseUrl/api/support", body)
}

private fun parseChatReply(responseBody: String): String {
  val trimmed = responseBody.trim()
  if (trimmed.isEmpty()) {
    return "Couldn't reach support right now — please use the form below."
  }
  if (!trimmed.startsWith("{")) return trimmed
  val json = runCatching { JSONObject(trimmed) }.getOrNull()
    ?: return "Couldn't reach support right now — please use the form below."
  for (key in listOf("reply", "message", "text", "answer")) {
    val value = json.optString(key, "").trim()
    if (value.isNotEmpty()) return value
  }
  return "Couldn't reach support right now — please use the form below."
}

private fun postJson(urlString: String, jsonBody: String): String {
  val connection = URL(urlString).openConnection() as HttpURLConnection
  return try {
    connection.requestMethod = "POST"
    connection.setRequestProperty("Content-Type", "application/json")
    connection.connectTimeout = 15_000
    connection.readTimeout = 60_000 // 2026-12-02: raised from 30s — Gemini flash took ~51s per chat reply, the 30s timeout showed the fallback before the reply arrived; lite model now answers in ~3s, 60s is the safety net
    connection.doOutput = true
    OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
      writer.write(jsonBody)
    }
    val code = connection.responseCode
    if (code !in 200..299) {
      throw IllegalStateException("Worker returned HTTP $code")
    }
    connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
  } finally {
    connection.disconnect()
  }
}

/**
 * Writes the support request to Firestore `support_requests` (same schema
 * as the website): {name, contact, orderNumber, issue, createdAt, status}.
 */
private suspend fun saveSupportRequest(
  context: android.content.Context,
  name: String,
  contact: String,
  orderNumber: String,
  issue: String,
): Boolean {
  val db = FirebaseClient.getFirestore(context) ?: return false
  return runCatching {
    val payload =
      mutableMapOf<String, Any>(
        "name" to name,
        "contact" to contact,
        "issue" to issue,
        "createdAt" to FieldValue.serverTimestamp(),
        "status" to "new",
      )
    if (orderNumber.isNotBlank()) {
      payload["orderNumber"] = orderNumber
    }
    db.collection("support_requests").add(payload).await()
  }.onFailure { err ->
    Log.w(TAG, "saveSupportRequest failed: ${err.message}")
  }.isSuccess
}
