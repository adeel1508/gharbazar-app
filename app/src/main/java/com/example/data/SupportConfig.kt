package com.example.data

/**
 * Cloudflare Worker base URL for the GharBazar AI support chat and the
 * support-request email notification (`/api/chat` and `/api/support`).
 *
 * Worker deployed and LIVE since 2 Dec 2026:
 * https://gharbazar-backend.adeel-arif0786.workers.dev
 * Chat + support email both verified live 2 Dec 2026. With this URL set,
 * the Contact Us screen shows the real AI chat (input enabled); if this
 * were empty again, the app falls back to the "live chat is being set up"
 * notice and the support form writes straight to Firestore instead.
 */
object SupportConfig {
  const val WORKER_BASE_URL: String = "https://gharbazar-backend.adeel-arif0786.workers.dev"
}
