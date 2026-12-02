package com.example.data

/**
 * Cloudflare Worker base URL for the GharBazar AI support chat and the
 * support-request email notification (`/api/chat` and `/api/support`).
 *
 * The Worker is NOT deployed yet, so this stays empty: the app shows the
 * "live chat is being set up" notice and the support form writes straight
 * to Firestore instead. After the Worker is deployed, set this to its
 * public URL (one line) — no other code change is needed.
 */
object SupportConfig {
  const val WORKER_BASE_URL: String = ""
}
