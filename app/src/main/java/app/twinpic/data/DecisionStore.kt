package app.twinpic.data

import android.content.Context
import androidx.core.content.edit

/** Persists pick/reject decisions. */
class DecisionStore(context: Context) {

    private val decisions = context.getSharedPreferences("decisions", Context.MODE_PRIVATE)

    fun get(id: Long): Decision? = when (decisions.getString(id.toString(), null)) {
        "P" -> Decision.PICK
        "R" -> Decision.REJECT
        else -> null
    }

    fun set(values: Map<Long, Decision?>) = decisions.edit {
        values.forEach { (id, decision) ->
            when (decision) {
                null -> remove(id.toString())
                Decision.PICK -> putString(id.toString(), "P")
                Decision.REJECT -> putString(id.toString(), "R")
            }
        }
    }

    fun clear(ids: Collection<Long>) = decisions.edit { ids.forEach { remove(it.toString()) } }

    /** Forgets decisions about photos that no longer exist (deleted outside the app). */
    fun retainOnly(existing: Set<Long>) {
        val stale = decisions.all.keys.filter { it.toLongOrNull() !in existing }
        if (stale.isNotEmpty()) decisions.edit { stale.forEach { remove(it) } }
    }
}
