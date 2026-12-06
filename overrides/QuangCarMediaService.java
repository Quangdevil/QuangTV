package app.tvviewer.player;

import android.app.*;
import android.content.*;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.*;
import android.os.*;
import android.service.media.MediaBrowserService;
import java.util.*;
import org.mozilla.geckoview.GeckoSession;

/** One AA media session: controls the current Gecko player, never a second URL decoder. */
public final class QuangCarMediaService extends MediaBrowserService {
    private static final String CHANNEL="quangtv_car_playback_v1";
    private static final int NOTICE=2701;
    private static QuangCarMediaService instance;
    private static QuangGeckoBrowser retained;
    private static org.mozilla.geckoview.MediaSession webMedia;
    private static GeckoSession owner;
    private static boolean webMode,playing;
    private static String title="Mây",artist="QuangTV";
    private static long position,duration,ownerId;
    private static String ownerToken="";
    private static float speed=1;
    private MediaSession system;
    private MediaBrowser legacy;
    private MediaController legacyController;
    private final ArrayList<Runnable> waiting=new ArrayList<>();
    private final Handler main=new Handler(Looper.getMainLooper());
    private boolean foreground;

    public static void observe(Context context,QuangGeckoBrowser browser,GeckoSession session,
            org.mozilla.geckoview.MediaSession media,String event) {
        if("play".equals(event)) {
            if(owner!=session) {owner=session;ownerId++;ownerToken=UUID.randomUUID().toString();position=0;duration=0;}
            retained=browser;webMedia=media;webMode=true;playing=true;
            if(!browser.carTitle().isEmpty())title=browser.carTitle();
            Context app=context.getApplicationContext();
            try {app.startForegroundService(new Intent(app,QuangCarMediaService.class));}
            catch(RuntimeException denied) {playing=false;media.pause();QuangAutoDiagnostics.record(app,"car.audio.foreground.denied",denied);}
            if(instance!=null&&instance.legacyController!=null)instance.legacyController.getTransportControls().stop();
        } else if(owner==session) {
            if("pause".equals(event)||"stop".equals(event)||"deactivate".equals(event))playing=false;
            if("stop".equals(event)||"deactivate".equals(event)) {position=0;}
        } else return;
        if(instance!=null)instance.publish();
    }
    public static void title(QuangGeckoBrowser browser,String value){if(owns(browser)&&value!=null&&!value.isEmpty()){title=value;if(instance!=null)instance.publish();}}
    public static void metadata(GeckoSession session,org.mozilla.geckoview.MediaSession.Metadata data) {
        if(owner!=session)return;
        if(retained!=null&&!retained.carTitle().isEmpty())title=retained.carTitle();else if(data.title!=null&&!data.title.trim().isEmpty())title=data.title;
        artist=data.artist==null||data.artist.isEmpty()?"QuangTV":data.artist;
        if(instance!=null)instance.publish();
    }
    public static void position(GeckoSession session,org.mozilla.geckoview.MediaSession.PositionState data) {
        if(owner!=session)return;
        if(Double.isFinite(data.position)&&data.position>=0)position=(long)(data.position*1000);
        duration=Double.isFinite(data.duration)&&data.duration>0?(long)(data.duration*1000):0;
        speed=Double.isFinite(data.playbackRate)?(float)data.playbackRate:1;
        if(instance!=null)instance.publishState();
    }
    public static boolean owns(QuangGeckoBrowser browser) {return retained==browser&&webMedia!=null;}
    public static boolean keep(QuangGeckoBrowser browser) {return owns(browser)&&playing;}
    public static QuangGeckoBrowser takeRetained() {return retained!=null&&retained.getParent()==null?retained:null;}
    public static String currentTitle() {return title;}
    public static boolean isPlaying() {return playing;}
    public static long currentOwnerId() {return ownerId;}
    public static void chooseChannels(Context context,java.util.function.Consumer<List<MediaBrowser.MediaItem>> ready) {
        final MediaBrowser[] client=new MediaBrowser[1];
        final Handler timer=new Handler(Looper.getMainLooper());final boolean[] done={false};
        final java.util.function.Consumer<List<MediaBrowser.MediaItem>> finish=items->{if(done[0])return;done[0]=true;client[0].disconnect();ready.accept(items);};
        client[0]=new MediaBrowser(context.getApplicationContext(),new ComponentName(context,QuangCarMediaService.class),new MediaBrowser.ConnectionCallback(){
            public void onConnected(){client[0].subscribe(client[0].getRoot(),new MediaBrowser.SubscriptionCallback(){
                public void onChildrenLoaded(String id,List<MediaBrowser.MediaItem> items){finish.accept(items);}
                public void onError(String id){finish.accept(Collections.emptyList());}
            });}
            public void onConnectionFailed(){finish.accept(Collections.emptyList());}
        },null);client[0].connect();timer.postDelayed(()->finish.accept(Collections.emptyList()),10000);
    }
    public static void selectChannel(Context context,String id) {
        final MediaBrowser[] client=new MediaBrowser[1];
        client[0]=new MediaBrowser(context.getApplicationContext(),new ComponentName(context,QuangCarMediaService.class),new MediaBrowser.ConnectionCallback(){
            public void onConnected(){new MediaController(context.getApplicationContext(),client[0].getSessionToken()).getTransportControls().playFromMediaId(id,null);new Handler(Looper.getMainLooper()).postDelayed(()->client[0].disconnect(),3000);}
        },null);client[0].connect();new Handler(Looper.getMainLooper()).postDelayed(()->client[0].disconnect(),10000);
    }
    public static void toggle() {if(webMedia!=null){if(playing)webMedia.pause();else webMedia.play();}}
    public static void stopWeb() {
        playing=false;
        org.mozilla.geckoview.MediaSession old=webMedia;
        QuangGeckoBrowser browser=retained;
        if(browser!=null)browser.cancelCarSelection();
        webMedia=null;retained=null;owner=null;position=0;
        if(old!=null)old.stop();
        if(browser!=null&&browser.getParent()==null)browser.close();
        if(instance!=null)instance.publish();
    }
    public static void forget(QuangGeckoBrowser browser) {if(owns(browser))stopWeb();}
    @Override public void onCreate() {
        super.onCreate();instance=this;
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Phát trên ô tô",NotificationManager.IMPORTANCE_LOW));
        system=new MediaSession(this,"QuangTV-shared-player");system.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);setSessionToken(system.getSessionToken());
        system.setCallback(new MediaSession.Callback(){
            public void onPlay(){if(webMode&&webMedia!=null)webMedia.play();else withLegacy(()->legacyController.getTransportControls().play());}
            public void onPause(){if(webMode&&webMedia!=null)webMedia.pause();else withLegacy(()->legacyController.getTransportControls().pause());}
            public void onStop(){if(webMode)stopWeb();else withLegacy(()->legacyController.getTransportControls().stop());}
            public void onSeekTo(long pos){if(webMode&&webMedia!=null)webMedia.seekTo(pos/1000.0,false);else withLegacy(()->legacyController.getTransportControls().seekTo(pos));}
            public void onSkipToNext(){if(webMode&&webMedia!=null)webMedia.nextTrack();else withLegacy(()->legacyController.getTransportControls().skipToNext());}
            public void onSkipToPrevious(){if(webMode&&webMedia!=null)webMedia.previousTrack();else withLegacy(()->legacyController.getTransportControls().skipToPrevious());}
            public void onPlayFromMediaId(String id,Bundle extras){if(!webMode&&legacyController!=null&&legacyController.getMetadata()!=null&&java.util.Objects.equals(id,legacyController.getMetadata().getString(MediaMetadata.METADATA_KEY_MEDIA_ID))){legacyController.getTransportControls().play();return;}if(webMode&&webMedia!=null&&("gecko:"+ownerToken).equals(id)){webMedia.play();return;}withLegacy(()->legacy.getItem(id,new MediaBrowser.ItemCallback(){
                public void onItemLoaded(MediaBrowser.MediaItem item){if(item==null||!item.isPlayable())return;
                    if(retained!=null)retained.selectCarChannel(String.valueOf(item.getDescription().getTitle()));
                    else {webMode=false;legacyController.getTransportControls().playFromMediaId(id,extras);}
                }
            }));}
        },main);
        legacy=new MediaBrowser(this,new ComponentName(this,"com.ryanheise.audioservice.AudioService"),new MediaBrowser.ConnectionCallback(){
            public void onConnected(){legacyController=new MediaController(QuangCarMediaService.this,legacy.getSessionToken());
                legacyController.registerCallback(new MediaController.Callback(){
                    public void onPlaybackStateChanged(PlaybackState state){if(state!=null&&state.getState()==PlaybackState.STATE_PLAYING&&webMode){stopWeb();webMode=false;system.setMetadata(legacyController.getMetadata());}if(!webMode&&state!=null){system.setActive(state.getState()!=PlaybackState.STATE_NONE&&state.getState()!=PlaybackState.STATE_STOPPED);system.setPlaybackState(state);}}
                    public void onMetadataChanged(MediaMetadata data){if(!webMode)system.setMetadata(data);}
                    public void onQueueChanged(List<MediaSession.QueueItem> queue){if(!webMode)system.setQueue(queue);}
                },main);
                if(webMode&&playing)legacyController.getTransportControls().stop();
                for(Runnable r:new ArrayList<>(waiting))r.run();waiting.clear();
            }
            public void onConnectionFailed(){waiting.clear();notifyChildrenChanged("root");}
        },null);legacy.connect();publish();
    }
    private void withLegacy(Runnable work){if(legacyController!=null&&legacy.isConnected())work.run();else if(waiting.size()<32)waiting.add(work);}
    @Override public BrowserRoot onGetRoot(String pkg,int uid,Bundle hints){
        if(uid!=android.os.Process.myUid()&&uid!=android.os.Process.SYSTEM_UID&&!"com.google.android.projection.gearhead".equals(pkg))return null;
        return new BrowserRoot("root",null);
    }
    @Override public void onLoadChildren(String parent,Result<List<MediaBrowser.MediaItem>> result){
        if(!"root".equals(parent)){result.sendResult(Collections.emptyList());return;}
        result.detach();final boolean[] done={false};
        final java.util.function.Consumer<List<MediaBrowser.MediaItem>> finish=items->{if(!done[0]){done[0]=true;result.sendResult(items);}};
        main.postDelayed(()->finish.accept(Collections.emptyList()),10000);
        withLegacy(()->{if(done[0])return;legacy.subscribe(legacy.getRoot(),new MediaBrowser.SubscriptionCallback(){
            public void onChildrenLoaded(String id,List<MediaBrowser.MediaItem> items){legacy.unsubscribe(id,this);finish.accept(items);}
            public void onError(String id){legacy.unsubscribe(id,this);finish.accept(Collections.emptyList());}
        });});
    }
    @Override public void onLoadItem(String id,Result<MediaBrowser.MediaItem> result){
        if(!webMode&&legacyController!=null&&legacyController.getMetadata()!=null){MediaMetadata current=legacyController.getMetadata();if(java.util.Objects.equals(id,current.getString(MediaMetadata.METADATA_KEY_MEDIA_ID))){result.sendResult(new MediaBrowser.MediaItem(current.getDescription(),MediaBrowser.MediaItem.FLAG_PLAYABLE));return;}}
        if(webMedia!=null&&("gecko:"+ownerToken).equals(id)){result.sendResult(new MediaBrowser.MediaItem(new android.media.MediaDescription.Builder().setMediaId(id).setTitle(title).setSubtitle(artist).build(),MediaBrowser.MediaItem.FLAG_PLAYABLE));return;}
        result.detach();final boolean[] done={false};
        final java.util.function.Consumer<MediaBrowser.MediaItem> finish=item->{if(!done[0]){done[0]=true;result.sendResult(item);}};
        main.postDelayed(()->finish.accept(null),10000);
        withLegacy(()->{if(!done[0])legacy.getItem(id,new MediaBrowser.ItemCallback(){public void onItemLoaded(MediaBrowser.MediaItem item){finish.accept(item);}public void onError(String ignored){finish.accept(null);}});});}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&"stop".equals(intent.getAction()))stopWeb();
        publish();if(!playing)stopSelf();return START_NOT_STICKY;
    }
    private void publishState(){if(system==null||!webMode)return;system.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_PLAY_FROM_MEDIA_ID).setState(webMedia==null?PlaybackState.STATE_STOPPED:playing?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED,position,playing?speed:0,SystemClock.elapsedRealtime()).build());}
    private void publish(){
        if(system==null)return;
        if(webMode){system.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_MEDIA_ID,"gecko:"+ownerToken).putString(MediaMetadata.METADATA_KEY_TITLE,title).putString(MediaMetadata.METADATA_KEY_ARTIST,artist).putLong(MediaMetadata.METADATA_KEY_DURATION,duration).build());system.setActive(webMedia!=null);publishState();}
        if(webMode&&playing&&webMedia!=null){
            PendingIntent stop=PendingIntent.getService(this,0,new Intent(this,QuangCarMediaService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification notice=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(title).setContentText("Mây · Đang phát âm thanh").setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setOnlyAlertOnce(true).setStyle(new Notification.MediaStyle().setMediaSession(system.getSessionToken())).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"Dừng",stop).build()).build();
            startForeground(NOTICE,notice);foreground=true;
        }else if(foreground){stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;stopSelf();}
    }
    @Override public void dump(java.io.FileDescriptor fd,java.io.PrintWriter writer,String[] args){
        writer.println("QUANGTV_SHARED_PLAYER owner="+ownerToken+" playing="+playing+" position="+position+" duration="+duration+" retained="+(retained!=null&&retained.getParent()==null)+" web="+webMode);
    }
    @Override public void onDestroy(){if(instance==this)instance=null;if(legacy!=null)legacy.disconnect();if(system!=null)system.release();super.onDestroy();}
}
