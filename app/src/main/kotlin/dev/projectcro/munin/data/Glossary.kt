package dev.projectcro.munin.data

import android.content.Context
import org.json.JSONObject

/** One tap-to-learn definition. Content lives in assets/glossary.json (generated from prototype/glossary.js). */
data class Term(
    val key: String,
    val title: String,
    val short: String,
    val body: List<String>,
    val formula: String?,
    val related: List<String>,
)

object Glossary {
    fun load(context: Context): Map<String, Term> {
        val json = JSONObject(context.assets.open("glossary.json").bufferedReader().use { it.readText() })
        val out = LinkedHashMap<String, Term>()
        for (key in json.keys()) {
            val o = json.getJSONObject(key)
            val body = o.getJSONArray("body").let { a -> List(a.length()) { a.getString(it) } }
            val related = o.optJSONArray("related")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
            out[key] = Term(key, o.getString("title"), o.getString("short"), body, o.optString("formula").ifBlank { null }, related)
        }
        return out
    }
}
