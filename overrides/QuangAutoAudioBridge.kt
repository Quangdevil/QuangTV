package app.tvviewer.player

import android.content.Context
import com.ryanheise.audioservice.AudioServicePlugin
import io.flutter.plugin.common.MethodChannel
import org.json.JSONArray
import org.json.JSONObject

/** Available from the AudioService engine even without a phone Activity. */
object QuangAutoAudioBridge {
    private var channel: MethodChannel? = null
    private var messenger: io.flutter.plugin.common.BinaryMessenger? = null
    @JvmStatic fun register(context: Context) {
        val app=context.applicationContext
        val current=AudioServicePlugin.getFlutterEngine(app).dartExecutor.binaryMessenger
        if(channel!=null&&messenger===current)return
        channel?.setMethodCallHandler(null);messenger=current
        channel=MethodChannel(current,"quangtv/auto_audio").also { c ->
            c.setMethodCallHandler { call,result ->
                when(call.method) {
                    "history" -> result.success(history(app))
                    "tubeCatalog" -> QuangYouTube.catalog(app,call.argument<String>("query") ?: "") { rows,error -> if(rows!=null)result.success(rows)else result.error("TUBE",error,null) }
                    "tubeSource" -> {
                        val id=call.argument<String>("id") ?: ""
                        if(!id.matches(Regex("[A-Za-z0-9_-]{11}")))result.error("ID","Video không hợp lệ",null)
                        else QuangYouTube.audioPlayback(app,"https://www.youtube.com/watch?v=$id",call.argument<Boolean>("fresh")==true) { item,error -> if(item!=null)result.success(item)else result.error("TUBE",error,null) }
                    }
                    else -> result.notImplemented()
                }
            }
        }
    }
    @JvmStatic fun record(context:Context,id:String,title:String) {
        if(!id.matches(Regex("[A-Za-z0-9_-]{11}")))return
        val prefs=context.getSharedPreferences("quangtube_history",0)
        val old=try{JSONArray(prefs.getString("videos","[]"))}catch(_:Exception){JSONArray()}
        val next=JSONArray().put(JSONObject().put("id",id).put("title",title.take(300)))
        for(i in 0 until old.length())old.optJSONObject(i)?.let { if(it.optString("id")!=id&&next.length()<100)next.put(it) }
        prefs.edit().putString("videos",next.toString()).apply()
    }
    private fun history(context:Context):List<Map<String,String>> {
        val rows=try{JSONArray(context.getSharedPreferences("quangtube_history",0).getString("videos","[]"))}catch(_:Exception){JSONArray()}
        return (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }.filter { it.optString("id").matches(Regex("[A-Za-z0-9_-]{11}")) }.map { mapOf("url" to "https://www.youtube.com/watch?v=${it.optString("id")}","title" to it.optString("title","Video YouTube")) }
    }
}
