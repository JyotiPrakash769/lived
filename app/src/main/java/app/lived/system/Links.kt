package app.lived.system

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.lived.MainActivity

/** Where a notification or widget tap should land inside the app. */
sealed interface DeepLink {
    /** The map, with this memory's postcard open. */
    data class Memory(val itemId: String) : DeepLink
    /** A notebook page, scrolled to this item. */
    data class Page(val notebookId: String, val itemId: String?) : DeepLink

    companion object {
        private const val KIND = "lived.link.kind"
        private const val ITEM = "lived.link.item"
        private const val NOTEBOOK = "lived.link.notebook"

        fun from(intent: Intent?): DeepLink? = when (intent?.getStringExtra(KIND)) {
            "memory" -> intent.getStringExtra(ITEM)?.let(::Memory)
            "page" -> intent.getStringExtra(NOTEBOOK)?.let { Page(it, intent.getStringExtra(ITEM)) }
            else -> null
        }

        fun pendingIntent(context: Context, link: DeepLink, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            when (link) {
                is Memory -> intent.putExtra(KIND, "memory").putExtra(ITEM, link.itemId)
                is Page -> intent.putExtra(KIND, "page").putExtra(NOTEBOOK, link.notebookId).putExtra(ITEM, link.itemId)
            }
            return PendingIntent.getActivity(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
