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
    @JvmStatic fun suggest(query:String,done:java.util.function.Consumer<List<String>>) { QuangYouTube.suggest(query){done.accept(it)} }
    private val warming=java.util.concurrent.ConcurrentHashMap<String,Long>()
    @JvmStatic fun prepare(context:Context,id:String) {
        if(!id.matches(Regex("[A-Za-z0-9_-]{11}")))return
        val now=android.os.SystemClock.elapsedRealtime()
        if(now-(warming[id] ?: -300000L)<30000)return
        warming[id]=now
        QuangYouTube.audioPlayback(context.applicationContext,"https://www.youtube.com/watch?v=$id") { item,error -> if(error==null)item?.get("title")?.toString()?.let{record(context,id,it)} }
    }
    @JvmStatic fun record(context:Context,id:String,title:String) { save(context,id,title,null) }
    private var savedProgressId="";private var savedProgressTitle="";private var savedProgressAt=0L
    @JvmStatic @Synchronized fun progress(context:Context,id:String,title:String,positionMs:Long) { val now=android.os.SystemClock.elapsedRealtime();if(id==savedProgressId&&title==savedProgressTitle&&now-savedProgressAt<5000)return;savedProgressId=id;savedProgressTitle=title;savedProgressAt=now;save(context,id,title,positionMs.coerceAtLeast(0)) }
    @Synchronized private fun save(context:Context,id:String,title:String,positionMs:Long?) {
        if(!id.matches(Regex("[A-Za-z0-9_-]{11}")))return
        val prefs=context.applicationContext.getSharedPreferences("quangtube_history",0)
        val old=try{JSONArray(prefs.getString("videos","[]"))}catch(_:Exception){JSONArray()}
        val prior=(0 until old.length()).mapNotNull{old.optJSONObject(it)}.firstOrNull{it.optString("id")==id}
        val label=if(title.isBlank()||title=="QuangTube"||title=="null"||title.equals("Video YouTube",ignoreCase=true))prior?.optString("title") ?: "QuangTube" else title.take(300)
        val item=JSONObject().put("id",id).put("title",label).put("positionMs",positionMs ?: prior?.optLong("positionMs",0) ?: 0)
        val next=JSONArray().put(item)
        for(i in 0 until old.length())old.optJSONObject(i)?.let { if(it.optString("id")!=id&&next.length()<100)next.put(it) }
        prefs.edit().putString("videos",next.toString()).apply()
    }
    @JvmStatic fun resumePosition(context:Context,id:String):Long {
        val rows=try{JSONArray(context.applicationContext.getSharedPreferences("quangtube_history",0).getString("videos","[]"))}catch(_:Exception){JSONArray()}
        return (0 until rows.length()).mapNotNull{rows.optJSONObject(it)}.firstOrNull{it.optString("id")==id}?.optLong("positionMs",0) ?: 0
    }
    private fun history(context:Context):List<Map<String,Any>> {
        val rows=try{JSONArray(context.getSharedPreferences("quangtube_history",0).getString("videos","[]"))}catch(_:Exception){JSONArray()}
        return (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }.filter { it.optString("id").matches(Regex("[A-Za-z0-9_-]{11}")) }.map { mapOf<String,Any>("url" to "https://www.youtube.com/watch?v=${it.optString("id")}","title" to it.optString("title","QuangTube"),"positionMs" to it.optLong("positionMs",0)) }
    }
}
