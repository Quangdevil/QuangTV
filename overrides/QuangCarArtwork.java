package app.tvviewer.player;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.net.*;
import java.io.*;
import java.util.concurrent.*;
/** Small public artwork cache; no cookies, credentials or UI-thread downloads. */
final class QuangCarArtwork {
 private static final ExecutorService workers=new ThreadPoolExecutor(2,2,30,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(32),new ThreadPoolExecutor.DiscardOldestPolicy());
 private static final Handler main=new Handler(Looper.getMainLooper());
 private static final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(3*1024*1024){protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
 static void load(ImageView target,String url){
  target.setTag(url);Bitmap hit=cache.get(url);if(hit!=null){target.setImageBitmap(hit);return;}
  if(!safe(url))return;
  workers.execute(()->{try{
   HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(4000);c.setReadTimeout(4000);c.setInstanceFollowRedirects(false);
   byte[] bytes;try{if(c.getResponseCode()!=200||c.getContentLength()>1024*1024)return;ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>1024*1024)return;out.write(buf,0,n);}}bytes=out.toByteArray();}finally{c.disconnect();}
   BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);if(opts.outWidth<=0||opts.outHeight<=0)return;int sample=1;while(opts.outWidth/sample>320||opts.outHeight/sample>320)sample*=2;opts.inSampleSize=sample;opts.inJustDecodeBounds=false;Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);if(bitmap==null)return;cache.put(url,bitmap);main.post(()->{if(url.equals(target.getTag()))target.setImageBitmap(bitmap);});
  }catch(Exception ignored){}});
 }
 private static boolean safe(String raw){try{URI u=URI.create(raw);String h=u.getHost();return "https".equals(u.getScheme())&&u.getUserInfo()==null&&h!=null&&(h.equals("i.ytimg.com")||h.endsWith(".mzstatic.com")||h.equals("may-viet-web-proxy.daquang.workers.dev"));}catch(Exception e){return false;}}
}
