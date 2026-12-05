package app.pickset.data

import android.content.Context
import androidx.core.content.edit

/** Persists pick/reject decisions and exported photo ids. */
class DecisionStore(context: Context) {

    private val decisions = context.getSharedPreferences("decisions", Context.MODE_PRIVATE)
    private val exported = context.getSharedPreferences("exported", Context.MODE_PRIVATE)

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

    fun clear(ids: Collection<Long>) {
        decisions.edit { ids.forEach { remove(it.toString()) } }
        exported.edit { ids.forEach { remove(it.toString()) } }
    }

    fun isExported(id: Long): Boolean = exported.getBoolean(id.toString(), false)

    fun markExported(ids: Collection<Long>) = exported.edit {
        ids.forEach { putBoolean(it.toString(), true) }
    }
}
