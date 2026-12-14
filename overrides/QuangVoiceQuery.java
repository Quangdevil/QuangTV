package app.tvviewer.player;
import java.text.Normalizer;
import java.util.Locale;
/** Public-media voice commands only. No URLs, scripts or private queries. */
public final class QuangVoiceQuery {
 public final String query,source,action;
 private QuangVoiceQuery(String q,String s,String a){query=q;source=s;action=a;}
 public static String fold(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").replace('đ','d').replace('Đ','D').toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]"," ").replaceAll("\\s+"," ").trim();}
 public static QuangVoiceQuery parse(String raw,String source){
  String q=raw==null?"":raw.trim().replaceAll("\\s+"," ");if(q.length()>300)q=q.substring(0,300);String n=fold(q);
  String action="search";
  if(n.matches("(tam dung|dung phat|pause|dung nhac)"))action="pause";
  else if(n.matches("(dung|stop)"))action="stop";
  else if(n.matches("(phat tiep|tiep tuc|resume)"))action="resume";
  else if(n.matches("(bai (tiep theo|ke tiep|sau)|kenh (tiep theo|sau)|next)"))action="next";
  else if(n.matches("(bai truoc|kenh truoc|previous)"))action="previous";
  else if(n.matches("^(phat|mo|nghe|play) .*"))action="play";
  String suffix="(?iu)\\s+(?:trên|trong|bằng|với)\\s+(?:ứng dụng\\s+)?(?:quang\\s*tube|youtube|quangtv|quang\\s*tv|radio|podcast)[.!?]*$";
  if(n.matches(".*(?:tren|trong|bang|voi) (?:ung dung )?(?:quang ?tube|youtube)[ ]*$"))source="aa:tube";
  else if(n.matches(".*(?:tren|trong) radio[ ]*$"))source="aa:radio";
  else if(n.matches(".*(?:tren|trong) podcast[ ]*$"))source="aa:podcast";
  q=q.replaceFirst(suffix,"").replaceFirst("(?iu)^(?:tìm(?: kiếm)?|phát|mở|nghe|play)\\s+(?:(?:bài(?: hát)?|nhạc|kênh|video)\\s+)?","").trim();
  if(q.contains("://"))q="";
  if(!java.util.Arrays.asList("aa:tube","aa:tv","aa:radio","aa:podcast").contains(source))source="";
  return new QuangVoiceQuery(q,source,action);
 }
}
