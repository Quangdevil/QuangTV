package app.tvviewer.player;

import android.app.*;
import android.content.*;
import android.media.MediaMetadata;
import android.media.AudioManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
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
    private boolean foreground, nativeLoading, nativeSelected;private String noticeTitle="",publishedMetadata="",preloadedId="";
    private long lastProgress;
    private long nativeRequest;
    private String lastNativeId;
    private AudioFocusRequest webFocus;private boolean hasWebFocus,focusBlocked;
    private void releaseWebFocus(){if(webFocus!=null)getSystemService(AudioManager.class).abandonAudioFocusRequest(webFocus);hasWebFocus=false;}
    private boolean requestWebFocus(){if(hasWebFocus)return true;if(focusBlocked)return false;if(webFocus==null)webFocus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setOnAudioFocusChangeListener(change->{if(change<0){hasWebFocus=false;focusBlocked=true;pauseCurrent();QuangAutoDiagnostics.record(this,"audio.focus.lost="+change,null);}},main).build();hasWebFocus=getSystemService(AudioManager.class).requestAudioFocus(webFocus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;if(!hasWebFocus){focusBlocked=true;pauseCurrent();}return hasWebFocus;}
    private static QuangGeckoBrowser tubeBrowser;
    private static String tubeId="",tubeTitle="QuangTube";
    private static double tubePosition;
    private static boolean tubePlaying, tubeHandoff, tubeTyped, tubeStopped;
    private static long webPositionTime;
    private static long seekPendingUntil, seekTargetMs;
    private long nativeSeekPendingUntil, nativeSeekTargetMs;

    private static void rememberResume(Context context, String id, long positionMs) {
        context.getSharedPreferences("quangtv_car_resume", 0).edit()
                .putString("id", id).putLong("positionMs", Math.max(0, positionMs)).apply();
    }
    private boolean hasWeb(){return webMedia!=null||tubeBrowser!=null;}
    private static final String BACK_15 = "app.quangtv.seek.back15";
    private static final String FORWARD_15 = "app.quangtv.seek.forward15";
    private static PlaybackState.Builder withSeekButtons(PlaybackState.Builder builder) {
        if (seekDuration() > 0) {
            builder.addCustomAction(BACK_15, "Lùi 15 giây", android.R.drawable.ic_media_rew);
            builder.addCustomAction(FORWARD_15, "Tiến 15 giây", android.R.drawable.ic_media_ff);
        }
        return builder;
    }
    private void mirrorLegacy(){
        if(webMode||system==null||legacyController==null)return;publishedMetadata="";
        PlaybackState state=legacyController.getPlaybackState();
        if(nativeLoading&&(state==null||state.getState()==PlaybackState.STATE_NONE||state.getState()==PlaybackState.STATE_STOPPED)){if(legacyController.getMetadata()!=null)system.setMetadata(legacyController.getMetadata());return;}
        system.setMetadata(legacyController.getMetadata());system.setQueue(legacyController.getQueue());
        system.setPlaybackState(state==null?new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_FROM_SEARCH|PlaybackState.ACTION_PREPARE_FROM_SEARCH).setState(PlaybackState.STATE_NONE,0,0).build():withSeekButtons(new PlaybackState.Builder(state).setActions(state.getActions()|PlaybackState.ACTION_PLAY_FROM_SEARCH|PlaybackState.ACTION_PREPARE_FROM_SEARCH|(seekDuration()>0?PlaybackState.ACTION_FAST_FORWARD|PlaybackState.ACTION_REWIND:0))).build());
        system.setActive(state!=null&&state.getState()!=PlaybackState.STATE_NONE&&state.getState()!=PlaybackState.STATE_STOPPED&&state.getState()!=PlaybackState.STATE_ERROR);
    }
    private void nativePlay(String id,Bundle extras){
        final long request=++nativeRequest;nativeSeekPendingUntil=0;releaseWebFocus();
        if (!("tube:" + tubeId).equals(id)) tubeHandoff = false;
        if(webMedia!=null)webMedia.pause();if(tubeBrowser!=null)controlTube("pause",tubePosition);
        if(legacyController!=null)legacyController.getTransportControls().stop();
        withLegacy(()->legacy.getItem(id,new MediaBrowser.ItemCallback(){public void onItemLoaded(MediaBrowser.MediaItem item){
            if(request!=nativeRequest||item==null||!item.isPlayable())return;
            if(webMedia!=null)webMedia.pause();if(tubeBrowser!=null)controlTube("pause",tubePosition);
            if(!("tube:"+tubeId).equals(id))tubeHandoff=false;
            tubeStopped=false;nativeSelected=true;webMode=false;playing=false;lastNativeId=id;nativeLoading=true;
            long initial = extras != null && extras.containsKey("positionMs") ? extras.getLong("positionMs")
                    : id.startsWith("tube:") ? QuangAutoAudioBridge.resumePosition(QuangCarMediaService.this,id.substring(5)) : 0;
            rememberResume(QuangCarMediaService.this,id,initial);
            system.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_MEDIA_ID,id).putString(MediaMetadata.METADATA_KEY_TITLE,String.valueOf(item.getDescription().getTitle())).build());
            system.setActive(true);system.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_STOP).setState(PlaybackState.STATE_BUFFERING,0,0).build());
            try{startForegroundService(new Intent(QuangCarMediaService.this,QuangCarMediaService.class));}catch(RuntimeException denied){nativeLoading=false;QuangAutoDiagnostics.record(QuangCarMediaService.this,"audio.prepare.denied",denied);}
            Bundle playbackExtras = extras;
            if (id.startsWith("tube:")) {
                playbackExtras = extras == null ? new Bundle() : new Bundle(extras);
                playbackExtras.putLong("positionMs",initial);
            }
            publish();legacyController.getTransportControls().playFromMediaId(id,playbackExtras);
            main.postDelayed(()->{if(request==nativeRequest&&nativeLoading){nativeLoading=false;legacyController.getTransportControls().stop();publish();}},35000);
        }}));
    }
    public static void tubeFrame(Context context,QuangGeckoBrowser browser,String raw){
        try{
            java.net.URI uri=new java.net.URI(raw);
            if(!"https".equals(uri.getScheme())||!("www.youtube.com".equals(uri.getHost())||"www.youtube-nocookie.com".equals(uri.getHost())))return;
            String path=uri.getPath();if(path==null||!path.matches("/embed/[A-Za-z0-9_-]{11}"))return;
            String id=path.substring(7);if(tubeBrowser==browser&&id.equals(tubeId))return;
            tubeBrowser=browser;tubeId=id;seekPendingUntil=0;tubeTitle="QuangTube";tubeTyped=false;tubeStopped=false;tubePosition=0;tubePlaying=false;tubeHandoff=false;position=0;webPositionTime=SystemClock.elapsedRealtime();
            QuangAutoAudioBridge.record(context,id,tubeTitle);
        }catch(java.net.URISyntaxException ignored){}
    }
    private static void controlTube(String action,double seconds){
        if(tubeBrowser==null)return;
        tubeBrowser.controlTube(action,seconds);
        if(webMedia!=null){
            if("play".equals(action)||"seek".equals(action))webMedia.seekTo(seconds,false);
            if("play".equals(action))webMedia.play();else if("pause".equals(action))webMedia.pause();
        }
    }
    public static void tubeState(Context context,QuangGeckoBrowser browser,String id,String label,boolean active,double seconds,double totalSeconds){
        if(!id.matches("[A-Za-z0-9_-]{11}")||!Double.isFinite(seconds)||seconds<0||tubeStopped||(!webMode&&!active))return;
        boolean wasActive=webMode&&playing&&retained==browser;boolean changed=!id.equals(tubeId);
        long reportedMs = (long)(seconds * 1000);
        if(changed)seekPendingUntil=0;
        if(seekPendingUntil>0){
            if(SystemClock.elapsedRealtime()<seekPendingUntil && Math.abs(reportedMs-seekTargetMs)>1800)return;
            seekPendingUntil=0;
        }
        tubeBrowser=browser;tubeId=id;tubeTitle=label;tubePosition=seconds;tubePlaying=active;tubeTyped=true;
        if(Double.isFinite(totalSeconds)&&totalSeconds>0)duration=(long)(totalSeconds*1000);else if(changed)duration=0;
        QuangAutoAudioBridge.progress(context,id,label,(long)(seconds*1000));
        if(active&&(changed||instance==null||!id.equals(instance.preloadedId))){if(instance!=null)instance.preloadedId=id;QuangAutoAudioBridge.prepare(context,id);rememberResume(context,"tube:"+id,reportedMs);}
        if(tubeHandoff)return;
        retained=browser;webMode=true;playing=active;title=label;artist="QuangTube";position=(long)(seconds*1000);webPositionTime=SystemClock.elapsedRealtime();
        if(active&&(!wasActive||instance==null)){try{context.getApplicationContext().startForegroundService(new Intent(context,QuangCarMediaService.class));}catch(RuntimeException error){QuangAutoDiagnostics.record(context,"tube.foreground.denied",error);}}
        if(instance!=null)instance.publish();
    }
    public static void enterAudioOnly(QuangGeckoBrowser browser){
        if(instance==null||tubeBrowser!=browser||!tubePlaying||tubeHandoff)return;
        tubePosition=(position+(playing?Math.max(0,SystemClock.elapsedRealtime()-webPositionTime)*speed:0))/1000.0;
        instance.saveProgress(true);
        tubeHandoff=true;controlTube("pause",tubePosition);
        Bundle extras=new Bundle();extras.putLong("positionMs",(long)(tubePosition*1000));
        instance.nativePlay("tube:"+tubeId,extras);
    }
    public static boolean canKeepAudio(QuangGeckoBrowser browser) {
        return webMode && owns(browser) && !tubeStopped && !tubeHandoff;
    }

    public static boolean canRestoreVideo(QuangGeckoBrowser browser) {
        return owns(browser) && (webMode || tubeHandoff);
    }

    public static void resumeParkedTube(QuangGeckoBrowser browser) {
        QuangCarMediaService service = instance;
        if (service == null || !tubeHandoff || tubeBrowser != browser) return;
        MediaController controller = service.legacyController;
        MediaMetadata item = controller == null ? null : controller.getMetadata();
        PlaybackState state = controller == null || item == null
                || !("tube:" + tubeId).equals(item.getString(MediaMetadata.METADATA_KEY_MEDIA_ID))
                ? null : controller.getPlaybackState();
        boolean resume = state == null || state.getState() != PlaybackState.STATE_PAUSED;
        if (state != null && (state.getState() == PlaybackState.STATE_PLAYING
                || state.getState() == PlaybackState.STATE_PAUSED)) {
            long current = state.getPosition();
            if (state.getState() == PlaybackState.STATE_PLAYING) {
                current += (long)(Math.max(0, SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime())
                        * state.getPlaybackSpeed());
            }
            tubePosition = Math.max(0, current) / 1000.0;
        }
        resume &= service.getSystemService(AudioManager.class).getMode() == AudioManager.MODE_NORMAL;
        service.nativeRequest++;
        service.nativeLoading = false;
        service.nativeSelected = false;
        tubeHandoff = false;
        webMode = true;
        playing = resume;
        position = (long)(tubePosition * 1000);
        webPositionTime = SystemClock.elapsedRealtime();
        if (controller != null) controller.getTransportControls().stop();
        controlTube(resume ? "play" : "seek", tubePosition);
        service.publish();
    }
    public static long seekDuration() {
        if (webMode) return webMedia != null || tubeBrowser != null ? Math.max(0, duration) : 0;
        if (instance == null || instance.legacyController == null) return 0;
        MediaMetadata item = instance.legacyController.getMetadata();
        PlaybackState state = instance.legacyController.getPlaybackState();
        if (item == null || state == null || (state.getActions() & PlaybackState.ACTION_SEEK_TO) == 0) return 0;
        if (state.getState() != PlaybackState.STATE_PLAYING && state.getState() != PlaybackState.STATE_PAUSED) return 0;
        String id = item.getString(MediaMetadata.METADATA_KEY_MEDIA_ID);
        return id != null && (id.startsWith("tube:") || id.startsWith("aa:episode:"))
                ? Math.max(0, item.getLong(MediaMetadata.METADATA_KEY_DURATION)) : 0;
    }

    public static long seekPosition() {
        long total = seekDuration();
        if (total == 0) return 0;
        long current = position;
        if (webMode && playing) {
            current += (long)(Math.max(0, SystemClock.elapsedRealtime() - webPositionTime) * speed);
        } else if (!webMode) {
            PlaybackState state = instance.legacyController.getPlaybackState();
            current = state.getPosition();
            if (state.getState() == PlaybackState.STATE_PLAYING) {
                current += (long)(Math.max(0, SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime()) * state.getPlaybackSpeed());
            }
        }
        return Math.max(0, Math.min(total, current));
    }

    public static void seekBy(long delta) { seekTo(seekPosition() + delta); }

    public static void seekTo(long requested) {
        long total = seekDuration();
        if (total == 0) return;
        long target = Math.max(0, Math.min(total, requested));
        String id = currentMediaId();
        if (instance != null && id.startsWith("tube:")) rememberResume(instance,id,target);
        if (!webMode) {
            instance.nativeSeekTargetMs=target;
            instance.nativeSeekPendingUntil=SystemClock.elapsedRealtime()+3000;
            instance.legacyController.getTransportControls().seekTo(target);
            return;
        }
        position = target;
        webPositionTime = SystemClock.elapsedRealtime();
        if (tubeBrowser != null) {
            seekTargetMs = target;
            seekPendingUntil = SystemClock.elapsedRealtime()+3000;
            tubePosition = target / 1000.0;
            controlTube("seek", tubePosition);
        } else if (webMedia != null) {
            webMedia.seekTo(target / 1000.0, false);
        }
        if (instance != null) instance.publishState();
    }

    private void playCurrent(){
        if(webMode&&tubeBrowser!=null&&!tubeBrowser.isCarActive()){
            tubeHandoff=true;Bundle extras=new Bundle();extras.putLong("positionMs",(long)(tubePosition*1000));nativePlay("tube:"+tubeId,extras);return;
        }
        if(!webMode&&!nativeSelected&&webMedia!=null){webMode=true;}
        if(!webMode&&legacyController!=null){PlaybackState state=legacyController.getPlaybackState();if((state==null||state.getState()==PlaybackState.STATE_NONE||state.getState()==PlaybackState.STATE_STOPPED||state.getState()==PlaybackState.STATE_ERROR)&&lastNativeId!=null){nativePlay(lastNativeId,null);return;}}
if(webMode&&tubeBrowser!=null)controlTube("play",tubePosition);else if(webMode&&webMedia!=null)webMedia.play();else withLegacy(()->legacyController.getTransportControls().play());}
    private void pauseCurrent(){if(webMode&&tubeBrowser!=null)controlTube("pause",tubePosition);else if(webMode&&webMedia!=null)webMedia.pause();else withLegacy(()->legacyController.getTransportControls().pause());}
    public static void stopCurrent(){if(instance==null)return;instance.saveProgress(true);instance.nativeRequest++;instance.nativeLoading=false;if(webMode)stopWeb();else {tubeStopped=true;tubeHandoff=false;tubePlaying=false;instance.withLegacy(()->instance.legacyController.getTransportControls().stop());}}


    public static void observe(Context context,QuangGeckoBrowser browser,GeckoSession session,
            org.mozilla.geckoview.MediaSession media,String event) {
        if("play".equals(event)) {
            if(owner!=session&&webMedia!=null)webMedia.pause();
            if(owner!=session) {owner=session;ownerId++;ownerToken=UUID.randomUUID().toString();position=0;duration=0;}
            if(tubeHandoff)return;
            retained=browser;webMedia=media;if(instance!=null)instance.nativeSelected=false;webMode=true;playing=true;tubeStopped=false;webPositionTime=SystemClock.elapsedRealtime();if(tubeBrowser==browser){tubePlaying=true;QuangAutoAudioBridge.prepare(context,tubeId);}
            if(!browser.carTitle().isEmpty())title=browser.carTitle();
            Context app=context.getApplicationContext();
            try {app.startForegroundService(new Intent(app,QuangCarMediaService.class));}
            catch(RuntimeException denied) {playing=false;media.pause();QuangAutoDiagnostics.record(app,"car.audio.foreground.denied",denied);}
            if(instance!=null&&instance.legacyController!=null)instance.legacyController.getTransportControls().stop();
        } else if(owner==session) {
            if("pause".equals(event)||"stop".equals(event)||"deactivate".equals(event)){if(playing)position+=(long)(Math.max(0,SystemClock.elapsedRealtime()-webPositionTime)*speed);webPositionTime=SystemClock.elapsedRealtime();playing=false;if(tubeBrowser==browser){tubePlaying=false;if(!tubeHandoff)tubePosition=position/1000.0;}}
            if("stop".equals(event)||"deactivate".equals(event)) {position=0;}
        } else return;
        if(instance!=null){instance.publish();if("play".equals(event)){instance.focusBlocked=false;if(!instance.requestWebFocus())media.pause();}}
    }
    public static void title(QuangGeckoBrowser browser,String value){if(owns(browser)&&value!=null&&!value.isEmpty()){title=value;if(instance!=null)instance.publish();}}
    public static void metadata(GeckoSession session,org.mozilla.geckoview.MediaSession.Metadata data) {
        if(owner!=session)return;
        if(retained!=null&&!retained.carTitle().isEmpty())title=retained.carTitle();else if(data.title!=null&&!data.title.trim().isEmpty())title=data.title;
        artist=data.artist==null||data.artist.isEmpty()?"QuangTV":data.artist;
        if(tubeBrowser==retained&&!tubeTyped){tubeTitle=title;QuangAutoAudioBridge.record(retained.getContext(),tubeId,tubeTitle);}
        if(instance!=null)instance.publish();
    }
    public static void position(GeckoSession session,org.mozilla.geckoview.MediaSession.PositionState data) {
        if(owner!=session)return;
        if((tubeBrowser==null||!tubeTyped)&&Double.isFinite(data.position)&&data.position>=0){position=(long)(data.position*1000);webPositionTime=SystemClock.elapsedRealtime();}
        duration=Double.isFinite(data.duration)&&data.duration>0?(long)(data.duration*1000):0;
        speed=Double.isFinite(data.playbackRate)?(float)data.playbackRate:1;
        if(instance!=null)instance.publishState();
    }
    public static boolean owns(QuangGeckoBrowser browser) {return retained==browser&&(webMedia!=null||tubeBrowser==browser);}
    public static boolean keep(QuangGeckoBrowser browser) {return owns(browser)&&!tubeStopped;}
    public static QuangGeckoBrowser takeRetained() {return retained!=null&&retained.getParent()==null?retained:null;}
    public static String currentMediaId(){return webMode?(tubeBrowser!=null?"tube:"+tubeId:""):instance==null||instance.lastNativeId==null?"":instance.lastNativeId;}
    public static String currentGroup() {
        if(webMode)return tubeBrowser!=null?"aa:tube":"aa:tv";
        String id=instance==null?null:instance.lastNativeId;
        if(id==null)return null;
        if(id.startsWith("tube:"))return "aa:tube";
        if(id.startsWith("aa:radio:"))return "aa:radio";
        if(id.startsWith("aa:episode:"))return "aa:podcast";
        return id.startsWith("http://")||id.startsWith("https://")?"aa:tv":null;
    }
    public static String currentTitle() {if(!webMode&&instance!=null&&instance.legacyController!=null&&instance.legacyController.getMetadata()!=null)return instance.legacyController.getMetadata().getString(MediaMetadata.METADATA_KEY_TITLE);return title;}
    public static boolean isPlaying() {if(!webMode&&instance!=null&&instance.legacyController!=null){PlaybackState state=instance.legacyController.getPlaybackState();return state!=null&&state.getState()==PlaybackState.STATE_PLAYING;}return playing;}
    public static long currentOwnerId() {return ownerId;}
    public static void chooseChannels(Context context,java.util.function.Consumer<List<MediaBrowser.MediaItem>> ready) {chooseChildren(context,null,ready);}
    public static void chooseChildren(Context context,String parent,java.util.function.Consumer<List<MediaBrowser.MediaItem>> ready) {
        final MediaBrowser[] client=new MediaBrowser[1];
        final Handler timer=new Handler(Looper.getMainLooper());final boolean[] done={false};
        final java.util.function.Consumer<List<MediaBrowser.MediaItem>> finish=items->{if(done[0])return;done[0]=true;client[0].disconnect();ready.accept(items);};
        client[0]=new MediaBrowser(context.getApplicationContext(),new ComponentName(context,QuangCarMediaService.class),new MediaBrowser.ConnectionCallback(){
            public void onConnected(){client[0].subscribe(parent==null?client[0].getRoot():parent,new MediaBrowser.SubscriptionCallback(){
                public void onChildrenLoaded(String id,List<MediaBrowser.MediaItem> items){finish.accept(items);}
                public void onError(String id){finish.accept(Collections.emptyList());}
            });}
            public void onConnectionFailed(){finish.accept(Collections.emptyList());}
        },null);client[0].connect();timer.postDelayed(()->finish.accept(Collections.emptyList()),30000);
    }
    public static void selectChannel(Context context,String id) {
        final MediaBrowser[] client=new MediaBrowser[1];
        client[0]=new MediaBrowser(context.getApplicationContext(),new ComponentName(context,QuangCarMediaService.class),new MediaBrowser.ConnectionCallback(){
            public void onConnected(){new MediaController(context.getApplicationContext(),client[0].getSessionToken()).getTransportControls().playFromMediaId(id,null);new Handler(Looper.getMainLooper()).postDelayed(()->client[0].disconnect(),3000);}
        },null);client[0].connect();new Handler(Looper.getMainLooper()).postDelayed(()->client[0].disconnect(),10000);
    }
    public static void toggle() {if(instance!=null){if(isPlaying())instance.pauseCurrent();else instance.playCurrent();}}
    public static void stopWeb() {
        if(instance!=null)instance.releaseWebFocus();
        playing=false;
        org.mozilla.geckoview.MediaSession old=webMedia;
        QuangGeckoBrowser browser=retained;
        if(browser!=null)browser.cancelCarSelection();
        if(tubeBrowser!=null)controlTube("pause",tubePosition);
        tubeBrowser=null;tubeId="";seekPendingUntil=0;tubePlaying=false;tubeHandoff=false;tubeTyped=false;
        webMedia=null;retained=null;owner=null;position=0;
        if(old!=null)old.stop();
        if(browser!=null&&browser.getParent()==null)browser.close();
        if(instance!=null)instance.publish();
    }
    public static void forget(QuangGeckoBrowser browser) {if(owns(browser))stopWeb();}
    @Override public void onCreate() {
        super.onCreate();instance=this;QuangAutoAudioBridge.register(this);
        lastNativeId=getSharedPreferences("quangtv_car_resume",0).getString("id",null);
        main.post(new Runnable(){public void run(){if(instance!=QuangCarMediaService.this)return;saveProgress(false);main.postDelayed(this,5000);}});
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Phát trên ô tô",NotificationManager.IMPORTANCE_LOW));
        system=new MediaSession(this,"QuangTV-shared-player");system.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);setSessionToken(system.getSessionToken());
        system.setCallback(new MediaSession.Callback(){
            public void onPlay(){playCurrent();}
            public void onPause(){pauseCurrent();}
            public void onStop(){stopCurrent();}
            public void onSeekTo(long pos){seekTo(pos);}
            public void onFastForward(){seekBy(15000);}
            public void onRewind(){seekBy(-15000);}
            public void onCustomAction(String action, Bundle extras) {
                if (BACK_15.equals(action)) seekBy(-15000);
                else if (FORWARD_15.equals(action)) seekBy(15000);
            }
            public void onSkipToNext(){skipCurrent(1);}
            public void onSkipToPrevious(){skipCurrent(-1);}
            public void onPlayFromMediaId(String id,Bundle extras){if(id!=null&&webMedia!=null&&!nativeSelected&&(id.startsWith("gecko:")||id.equals("tube:"+tubeId))){playCurrent();return;}nativePlay(id,extras);}
            public void onPrepareFromSearch(String query,Bundle extras){QuangVoiceQuery parsed=QuangVoiceQuery.parse(query,extras==null?"":extras.getString("quangtv.source",""));Bundle opts=new Bundle();opts.putString("quangtv.source",parsed.source);searchItems(parsed.query,opts,items->{});}
            public void onPlayFromSearch(String query,Bundle extras){QuangVoiceQuery parsed=QuangVoiceQuery.parse(query,extras==null?"":extras.getString("quangtv.source",""));if(parsed.query.isEmpty()){playCurrent();return;}Bundle opts=new Bundle();opts.putString("quangtv.source",parsed.source);final long request=++nativeRequest;searchItems(parsed.query,opts,items->{if(instance==QuangCarMediaService.this&&request==nativeRequest&&!items.isEmpty())nativePlay(items.get(0).getMediaId(),extras);});}

        },main);
        legacy=new MediaBrowser(this,new ComponentName(this,"com.ryanheise.audioservice.AudioService"),new MediaBrowser.ConnectionCallback(){
            public void onConnected(){legacyController=new MediaController(QuangCarMediaService.this,legacy.getSessionToken());
                legacyController.registerCallback(new MediaController.Callback(){
                    public void onPlaybackStateChanged(PlaybackState state){
                        if(nativeSelected&&state!=null&&state.getState()==PlaybackState.STATE_PLAYING&&webMode){
                            if(webMedia!=null)webMedia.pause();if(tubeBrowser!=null)controlTube("pause",tubePosition);
                            webMode=false;playing=false;
                        }
                        if(!webMode&&state!=null){if(state.getState()==PlaybackState.STATE_PLAYING||state.getState()==PlaybackState.STATE_ERROR){nativeLoading=false;}mirrorLegacy();publish();}
                    }
                    public void onMetadataChanged(MediaMetadata data){if(!webMode)mirrorLegacy();}
                    public void onQueueChanged(List<MediaSession.QueueItem> queue){if(!webMode)mirrorLegacy();}

                },main);
                if(webMode&&playing)legacyController.getTransportControls().stop();else mirrorLegacy();
                for(Runnable r:new ArrayList<>(waiting))r.run();waiting.clear();
            }
            public void onConnectionFailed(){waiting.clear();notifyChildrenChanged("root");}
        },null);legacy.connect();publish();
    }
    private void saveProgress(boolean finalCheckpoint) {
        if (webMode && tubeBrowser != null) {
            long current = position + (playing ? (long)(Math.max(0,SystemClock.elapsedRealtime()-webPositionTime)*speed) : 0);
            if (finalCheckpoint) rememberResume(this,"tube:" + tubeId,current);
            QuangAutoAudioBridge.progress(this,tubeId,tubeTitle,current);
        } else if (!webMode && nativeSelected && !nativeLoading && legacyController != null) {
            MediaMetadata item = legacyController.getMetadata();
            PlaybackState state = legacyController.getPlaybackState();
            if (item == null || state == null) return;
            String id = item.getString(MediaMetadata.METADATA_KEY_MEDIA_ID);
            if (id == null || !id.equals(lastNativeId) || !id.startsWith("tube:")) return;
            if (state.getState()!=PlaybackState.STATE_PLAYING && state.getState()!=PlaybackState.STATE_PAUSED) return;
            long current = state.getPosition();
            if (state.getState()==PlaybackState.STATE_PLAYING) {
                current += (long)(Math.max(0,SystemClock.elapsedRealtime()-state.getLastPositionUpdateTime())*state.getPlaybackSpeed());
            }
            if (nativeSeekPendingUntil>0) {
                if (SystemClock.elapsedRealtime()<nativeSeekPendingUntil && Math.abs(current-nativeSeekTargetMs)>1800) {
                    if (!finalCheckpoint) return;
                    current = nativeSeekTargetMs;
                } else nativeSeekPendingUntil=0;
            }
            if (finalCheckpoint) rememberResume(this,id,current);
            QuangAutoAudioBridge.progress(this,id.substring(5),item.getString(MediaMetadata.METADATA_KEY_TITLE),current);
        }
    }
    public static void disconnectCar(){
        selectedQueue=Collections.emptyList();
        if(instance==null){stopWeb();return;}
        QuangCarMediaService service=instance;service.saveProgress(true);service.nativeRequest++;service.nativeLoading=false;service.nativeSelected=false;tubeStopped=true;
        stopWeb();service.withLegacy(()->service.legacyController.getTransportControls().stop());
        if(service.system!=null){service.system.setActive(false);service.system.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_STOPPED,0,0).build());}
        service.stopForeground(STOP_FOREGROUND_REMOVE);service.foreground=false;service.stopSelf();
    }
    private static List<MediaBrowser.MediaItem> selectedQueue = Collections.emptyList();

    public static void setSelectedQueue(List<MediaBrowser.MediaItem> items) {
        List<MediaBrowser.MediaItem> queue = new ArrayList<>();
        for (MediaBrowser.MediaItem item : items) if (item.isPlayable()) queue.add(item);
        selectedQueue = queue;
    }

    public static void skip(int direction, java.util.function.Predicate<MediaBrowser.MediaItem> playVideo) {
        if (instance != null) instance.skipCurrent(direction, playVideo);
    }
    private static String channelName(String value){return String.valueOf(value).replaceAll("\\([^)]*\\)|\\[[^]]*\\]","").replaceAll("(?i)\\b(HD|SD|FHD|4K)\\b","").replaceAll("[^\\p{L}\\p{N}]","").toLowerCase(java.util.Locale.ROOT);}
    private void skipCurrent(int direction){ skipCurrent(direction, item -> false); }
    private void skipCurrent(int direction, java.util.function.Predicate<MediaBrowser.MediaItem> playVideo){
        String current = currentMediaId();
        for (int index=0; index<selectedQueue.size(); index++) {
            if (!selectedQueue.get(index).getMediaId().equals(current)) continue;
            if (selectedQueue.size()==1) break;
            MediaBrowser.MediaItem item = selectedQueue.get(
                    Math.floorMod(index + direction, selectedQueue.size()));
            if (!playVideo.test(item)) nativePlay(item.getMediaId(), null);
            return;
        }
        if(!webMode&&legacyController!=null&&legacyController.getQueue()!=null&&legacyController.getQueue().size()>1){if(direction>0)legacyController.getTransportControls().skipToNext();else legacyController.getTransportControls().skipToPrevious();return;}
        String group=currentGroup();
        if("aa:podcast".equals(group)){
            String[] id=currentMediaId().split(":",4);
            if(id.length!=4)return;
            group="aa:podcast:"+id[2];
        }
        if(group==null)return;
        final long request=++nativeRequest;
        chooseChildren(this,group,items->{if(instance!=QuangCarMediaService.this||request!=nativeRequest)return;ArrayList<MediaBrowser.MediaItem> rows=new ArrayList<>();for(MediaBrowser.MediaItem row:items)if(row.isPlayable())rows.add(row);if(rows.isEmpty())return;int index=-1;for(int i=0;i<rows.size();i++)if(rows.get(i).getMediaId().equals(webMode&&tubeBrowser!=null?"tube:"+tubeId:lastNativeId)||channelName(String.valueOf(rows.get(i).getDescription().getTitle())).equals(channelName(currentTitle())))index=i;if(index<0&&direction<0)index=0;MediaBrowser.MediaItem item=rows.get((index+direction+rows.size())%rows.size());if(!playVideo.test(item))nativePlay(item.getMediaId(),null);});
    }
    private void searchItems(String query,java.util.function.Consumer<List<MediaBrowser.MediaItem>> ready){searchItems(query,null,ready);}
    private void searchItems(String query,Bundle options,java.util.function.Consumer<List<MediaBrowser.MediaItem>> ready){
        final android.support.v4.media.MediaBrowserCompat[] client=new android.support.v4.media.MediaBrowserCompat[1];final boolean[] done={false};
        java.util.function.Consumer<List<MediaBrowser.MediaItem>> finish=rows->{if(done[0])return;done[0]=true;client[0].disconnect();ready.accept(rows);};
        client[0]=new android.support.v4.media.MediaBrowserCompat(this,new ComponentName(this,"com.ryanheise.audioservice.AudioService"),new android.support.v4.media.MediaBrowserCompat.ConnectionCallback(){public void onConnected(){client[0].search(query,options,new android.support.v4.media.MediaBrowserCompat.SearchCallback(){public void onSearchResult(String q,Bundle extras,List<android.support.v4.media.MediaBrowserCompat.MediaItem> rows){ArrayList<MediaBrowser.MediaItem> items=new ArrayList<>();for(android.support.v4.media.MediaBrowserCompat.MediaItem row:rows)items.add(new MediaBrowser.MediaItem((android.media.MediaDescription)row.getDescription().getMediaDescription(),row.getFlags()));finish.accept(items);}public void onError(String q,Bundle extras){finish.accept(Collections.emptyList());}});}public void onConnectionFailed(){finish.accept(Collections.emptyList());}},null);
        client[0].connect();main.postDelayed(()->finish.accept(Collections.emptyList()),30000);
    }
    public static void search(Context context,String query,java.util.function.Consumer<List<MediaBrowser.MediaItem>> ready){
        chooseChildren(context,null,ignored->{if(instance!=null)instance.searchItems(query,ready);else ready.accept(Collections.emptyList());});
    }
    public static void search(Context context,String query,String scope,java.util.function.Consumer<List<MediaBrowser.MediaItem>> ready){Bundle options=new Bundle();options.putString("quangtv.source",scope);chooseChildren(context,null,ignored->{if(instance!=null)instance.searchItems(query,options,ready);else ready.accept(Collections.emptyList());});}
    public static Runnable pauseForVoice(){QuangCarMediaService owner=instance;if(owner==null||!isPlaying())return ()->{};long request=owner.nativeRequest,token=currentOwnerId();String id=currentMediaId();owner.pauseCurrent();return ()->{if(instance!=owner||owner.nativeRequest!=request||currentOwnerId()!=token||!id.equals(currentMediaId())||isPlaying())return;if(webMode&&!tubeStopped||!webMode&&owner.legacyController!=null&&owner.legacyController.getPlaybackState()!=null&&owner.legacyController.getPlaybackState().getState()==PlaybackState.STATE_PAUSED)owner.playCurrent();};}
    public static void playCurrentFromUi(){if(instance!=null)instance.playCurrent();}
    public static void playFromVoice(Context context,String query,String scope){final MediaBrowser[] client=new MediaBrowser[1];client[0]=new MediaBrowser(context.getApplicationContext(),new ComponentName(context,QuangCarMediaService.class),new MediaBrowser.ConnectionCallback(){public void onConnected(){Bundle options=new Bundle();options.putString("quangtv.source",scope);new MediaController(context,client[0].getSessionToken()).getTransportControls().playFromSearch(query,options);new Handler(Looper.getMainLooper()).postDelayed(()->client[0].disconnect(),35000);}public void onConnectionFailed(){client[0].disconnect();}},null);client[0].connect();new Handler(Looper.getMainLooper()).postDelayed(()->client[0].disconnect(),40000);}
    private void withLegacy(Runnable work){if(legacyController!=null&&legacy.isConnected())work.run();else if(waiting.size()<32)waiting.add(work);}
    @Override public BrowserRoot onGetRoot(String pkg,int uid,Bundle hints){
        if(uid!=android.os.Process.myUid()&&uid!=android.os.Process.SYSTEM_UID&&!"com.google.android.projection.gearhead".equals(pkg))return null;
        return new BrowserRoot("root",null);
    }
    @Override public void onLoadChildren(String parent,Result<List<MediaBrowser.MediaItem>> result){
        result.detach();final boolean[] done={false};
        final java.util.function.Consumer<List<MediaBrowser.MediaItem>> finish=items->{if(!done[0]){done[0]=true;result.sendResult(items);}};
        main.postDelayed(()->finish.accept(Collections.emptyList()),30000);
        withLegacy(()->{if(done[0])return;legacy.subscribe("root".equals(parent)?legacy.getRoot():parent,new MediaBrowser.SubscriptionCallback(){
            public void onChildrenLoaded(String id,List<MediaBrowser.MediaItem> items){legacy.unsubscribe(id,this);finish.accept(items);}
            public void onError(String id){legacy.unsubscribe(id,this);finish.accept(Collections.emptyList());}
        });});
    }
    @Override public void onLoadItem(String id,Result<MediaBrowser.MediaItem> result){
        if(!webMode&&legacyController!=null&&legacyController.getMetadata()!=null){MediaMetadata current=legacyController.getMetadata();if(java.util.Objects.equals(id,current.getString(MediaMetadata.METADATA_KEY_MEDIA_ID))){result.sendResult(new MediaBrowser.MediaItem(current.getDescription(),MediaBrowser.MediaItem.FLAG_PLAYABLE));return;}}
        if(webMode&&tubeBrowser!=null&&("tube:"+tubeId).equals(id)){result.sendResult(new MediaBrowser.MediaItem(new android.media.MediaDescription.Builder().setMediaId(id).setTitle(tubeTitle).build(),MediaBrowser.MediaItem.FLAG_PLAYABLE));return;}
        if(webMedia!=null&&("gecko:"+ownerToken).equals(id)){result.sendResult(new MediaBrowser.MediaItem(new android.media.MediaDescription.Builder().setMediaId(id).setTitle(title).setSubtitle(artist).build(),MediaBrowser.MediaItem.FLAG_PLAYABLE));return;}
        result.detach();final boolean[] done={false};
        final java.util.function.Consumer<MediaBrowser.MediaItem> finish=item->{if(!done[0]){done[0]=true;result.sendResult(item);}};
        main.postDelayed(()->finish.accept(null),10000);
        withLegacy(()->{if(!done[0])legacy.getItem(id,new MediaBrowser.ItemCallback(){public void onItemLoaded(MediaBrowser.MediaItem item){finish.accept(item);}public void onError(String ignored){finish.accept(null);}});});}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&"stop".equals(intent.getAction()))stopCurrent();
        publish();if(webMode&&playing)requestWebFocus();if(!playing&&!nativeLoading)stopSelf();return START_NOT_STICKY;
    }
    private void publishState(){if(system==null||!webMode)return;system.setPlaybackState(withSeekButtons(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_STOP|(seekDuration()>0?PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_FAST_FORWARD|PlaybackState.ACTION_REWIND:0)|PlaybackState.ACTION_PLAY_FROM_MEDIA_ID|PlaybackState.ACTION_PLAY_FROM_SEARCH|PlaybackState.ACTION_PREPARE_FROM_SEARCH|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS).setState(!hasWeb()?PlaybackState.STATE_STOPPED:playing?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED,position,playing?speed:0,SystemClock.elapsedRealtime())).build());}
    private void publish(){
        if(system==null)return;
        if(webMode){String meta=String.valueOf(tubeBrowser!=null?"tube:"+tubeId:"gecko:"+ownerToken)+"|"+title+"|"+artist+"|"+duration;if(!meta.equals(publishedMetadata)){publishedMetadata=meta;system.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_MEDIA_ID,tubeBrowser!=null?"tube:"+tubeId:"gecko:"+ownerToken).putString(MediaMetadata.METADATA_KEY_TITLE,title).putString(MediaMetadata.METADATA_KEY_ARTIST,artist).putLong(MediaMetadata.METADATA_KEY_DURATION,duration).build());}system.setActive(hasWeb());publishState();}
        if((webMode&&playing&&hasWeb())||nativeLoading){
            String nextTitle=nativeLoading?"Đang tải âm thanh…":title;if(foreground&&nextTitle.equals(noticeTitle))return;noticeTitle=nextTitle;
            PendingIntent stop=PendingIntent.getService(this,0,new Intent(this,QuangCarMediaService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification notice=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(nativeLoading?"Đang tải âm thanh…":title).setContentText("Mây · Điều khiển phát").setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setOnlyAlertOnce(true).setStyle(new Notification.MediaStyle().setMediaSession(system.getSessionToken())).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"Dừng",stop).build()).build();
            startForeground(NOTICE,notice);foreground=true;
        }else if(foreground){stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;noticeTitle="";publishedMetadata="";stopSelf();}
    }
    @Override public void dump(java.io.FileDescriptor fd,java.io.PrintWriter writer,String[] args){
        writer.println("QUANGTV_SHARED_PLAYER owner="+ownerToken+" playing="+playing+" position="+position+" duration="+duration+" retained="+(retained!=null&&retained.getParent()==null)+" web="+webMode);
    }
    @Override public void onDestroy(){releaseWebFocus();if(instance==this)instance=null;if(legacy!=null)legacy.disconnect();if(system!=null)system.release();super.onDestroy();}
}
