import app.tvviewer.player.QuangVoiceQuery;
public class QuangVoiceQueryTest {
 static void check(String raw,String scope,String query,String source,String action){QuangVoiceQuery v=QuangVoiceQuery.parse(raw,scope);if(!v.query.equals(query)||!v.source.equals(source)||!v.action.equals(action))throw new AssertionError(raw+" => "+v.query+" / "+v.source+" / "+v.action);}
 public static void main(String[] args){check("Tìm bài Nắng Ấm Xa Dần","aa:tube","Nắng Ấm Xa Dần","aa:tube","search");check("Phát nhạc Sơn Tùng trên QuangTube","aa:radio","Sơn Tùng","aa:tube","play");check("mở kênh VTV1","aa:tv","VTV1","aa:tv","play");check("bài tiếp theo","aa:tube","bài tiếp theo","aa:tube","next");check("dừng","aa:tube","dừng","aa:tube","stop");check("https://private.example/token","aa:tube","","aa:tube","search");System.out.println("Voice command normalization/source/privacy passed");}
}
