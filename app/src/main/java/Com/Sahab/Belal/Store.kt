package Com.Sahab.Belal

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object Store {
    private var items = JSONArray()
    private var ctx: Context? = null

    @Synchronized fun load(c: Context) {
        if (ctx != null) return
        ctx = c.applicationContext
        items = JSONArray(c.getSharedPreferences("s", 0).getString("items", "[]"))
        for (i in 0 until items.length()) items.getJSONObject(i).let {
            if (it.getString("state") in listOf("run", "wait")) it.put("state", "pause")
        }
    }
    @Synchronized fun save() { ctx?.getSharedPreferences("s", 0)?.edit()?.putString("items", items.toString())?.apply() }
    @Synchronized fun json() = items.toString()
    @Synchronized fun get(id: String): JSONObject? =
        (0 until items.length()).map { items.getJSONObject(it) }.find { it.getString("id") == id }
    @Synchronized fun add(url: String, audio: Boolean): String {
        val id = System.currentTimeMillis().toString()
        items.put(JSONObject().put("id", id).put("url", url).put("audio", audio).put("pct", 0).put("state", "wait").put("name", url))
        save()
        return id
    }
    @Synchronized fun set(id: String, k: String, v: Any) { get(id)?.put(k, v) }
}
