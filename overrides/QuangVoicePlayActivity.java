package app.tvviewer.player;
import android.app.Activity;import android.app.SearchManager;import android.os.Bundle;
/** Standard Assistant media-play intent; deliberately has no launcher category. */
public final class QuangVoicePlayActivity extends Activity {
 public void onCreate(Bundle saved){super.onCreate(saved);if("android.media.action.MEDIA_PLAY_FROM_SEARCH".equals(getIntent().getAction())){String raw=getIntent().getStringExtra(SearchManager.QUERY);QuangVoiceQuery query=QuangVoiceQuery.parse(raw,"");if(!query.query.isEmpty())QuangCarMediaService.playFromVoice(getApplicationContext(),query.query,query.source);}finish();}
}
