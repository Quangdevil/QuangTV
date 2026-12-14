package app.tvviewer.player;

/** Pure policy: limit session contention, and never treat a click as verification. */
public final class QuangDrivePolicy {
    private long windowStart = -1, lastAttempt = -1;
    private int attempts;
    public QuangDrivePolicy() {}
    public QuangDrivePolicy(long start,long last,int count){windowStart=start;lastAttempt=last;attempts=count;}
    public long windowStart(){return windowStart;}
    public long lastAttempt(){return lastAttempt;}
    public int attempts(){return attempts;}
    public boolean acquire(long now) {
        if(lastAttempt>=0&&now<lastAttempt)return false;
        if (windowStart < 0 || now - windowStart >= 900000) { windowStart=now; attempts=0; }
        if (attempts >= 3 || (lastAttempt >= 0 && now-lastAttempt < 120000)) return false;
        attempts++; lastAttempt=now; return true;
    }
    public static String normalize(String value){return value.replace('\u00a0',' ').replaceAll("\\s+"," ").trim().toLowerCase(java.util.Locale.ROOT);}
    public static boolean matches(String id, String label, String actualId, String actualLabel) {
        if (id.isEmpty() && label.isEmpty()) return false;
        return (id.isEmpty() || id.equals(actualId)) && (label.isEmpty() || normalize(label).equals(normalize(actualLabel)));
    }
}
