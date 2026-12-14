package app.tvviewer.player;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;

/** Phone setup. Calibration is performed once while parked, against the user's actual VML version. */
public final class QuangDriveActivity extends Activity {
    private TextView state;
    private EditText home,finish;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){public void run(){state.setText(QuangDriveAccessibilityService.prefs(QuangDriveActivity.this).getString("status","Chưa thiết lập"));handler.postDelayed(this,1000);}};
    private QuangDriveAccessibilityService service(){
        QuangDriveAccessibilityService s=QuangDriveAccessibilityService.instance;
        if(s==null)Toast.makeText(this,"Bật Trợ năng Lên xe · Vietmap trước",Toast.LENGTH_LONG).show();return s;
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setPadding(24,24,24,24);
        TextView title=new TextView(this);title.setText("Lên xe · Vietmap");title.setTextSize(24);body.addView(title);
        TextView intro=new TextView(this);intro.setText("Google Maps dẫn đường trên Android Auto; QuangTV phát nhạc; Vietmap cảnh báo nền. Chỉ học và thử cài đặt khi xe đã đỗ.\nQuyền Trợ năng chỉ đọc giao diện Vietmap để bấm các nút anh đã dạy. Bộ thao tác lưu trên máy, không lưu mật khẩu/OTP. Không thay ô thời tiết của Android Auto.");body.addView(intro);
        Switch enabled=new Switch(this);enabled.setText("Tự chạy khi kết nối Android Auto");enabled.setChecked(QuangDriveAccessibilityService.prefs(this).getBoolean("enabled",false));
        enabled.setOnCheckedChangeListener((v,on)->{QuangDriveAccessibilityService.prefs(this).edit().putBoolean("enabled",on).apply();if(QuangDriveAccessibilityService.instance!=null)QuangDriveAccessibilityService.instance.enabledChanged(on);});body.addView(enabled);
        Switch awake=new Switch(this);awake.setText("Giữ điện thoại thức trong phiên Android Auto");awake.setChecked(QuangDriveAccessibilityService.prefs(this).getBoolean("keep_awake",false));
        awake.setOnCheckedChangeListener((v,on)->QuangDriveAccessibilityService.prefs(this).edit().putBoolean("keep_awake",on).apply());body.addView(awake);
        TextView awakeNote=new TextView(this);awakeNote.setText("Tùy chọn này giữ màn hình điện thoại sáng khi đã mở khóa và nối xe. Để Vietmap ở phía trước trên điện thoại giúp nhận ra lúc bị đăng xuất; Google Maps vẫn dùng trên màn xe. Bấm nút nguồn khóa máy thì tự động hóa phải chờ mở khóa.");body.addView(awakeNote);
        state=new TextView(this);state.setMinHeight(180);body.addView(state);
        button(body,"1. Cấp quyền Trợ năng",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        button(body,"Cho phép thông báo",()->{if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},71);});
        button(body,"Cài đặt chạy nền của QuangTV",()->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))));
        TextView instructions=new TextView(this);instructions.setText("Học đăng nhập: mở sẵn trang có tài khoản đã lưu. Bấm Học, dùng bảng nổi Chọn bước để chọn lần lượt các nút đăng nhập. App lưu nút trước rồi mới bấm.\nHọc cài đặt: bắt đầu từ trang chính Vietmap. Dùng Chọn bước để đi qua các cảnh báo, ngưỡng vượt tốc và âm thanh. Dùng Cuộn lên/xuống trên bảng nổi nếu cần. Với công tắc đã bật, chọn hai lần để trạng thái cuối đúng ý anh. Cuối cùng chọn đường trở về trang chính, bấm Về QuangTV để lưu.\nĐiền hai nhãn xác nhận bên dưới. Nhãn phải xuất hiện riêng trên trang đã đăng nhập, không xuất hiện trên trang đăng nhập.");body.addView(instructions);
        home=new EditText(this);home.setHint("Nhãn xác nhận đăng nhập thành công (đúng chữ trên Vietmap)");body.addView(home);
        finish=new EditText(this);finish.setHint("Nhãn màn hình sau khi hoàn tất cài đặt");body.addView(finish);
        try{org.json.JSONObject p=new org.json.JSONObject(QuangDriveAccessibilityService.prefs(this).getString("profile","{}"));home.setText(p.optString("home"));finish.setText(p.optString("finish"));}catch(org.json.JSONException ignored){}
        button(body,"2. Học thao tác đăng nhập",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.startRecording("login");});
        button(body,"3. Học bộ cài đặt cảnh báo",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.startRecording("settings");});
        button(body,"Lưu lần học vừa thực hiện",()->{
            if(home.getText().toString().trim().isEmpty()||finish.getText().toString().trim().isEmpty()){Toast.makeText(this,"Điền hai nhãn xác nhận trước khi lưu",Toast.LENGTH_LONG).show();return;}
            QuangDriveAccessibilityService s=service();if(s!=null)s.stopRecording(home.getText().toString(),finish.getText().toString());});
        button(body,"Hủy lần học",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.discardRecording();});
        button(body,"Thử khôi phục bộ cài đặt (khi xe đỗ)",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.testSettings();});
        button(body,"Chạy mode ngay",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.request(true);});
        button(body,"Dừng mode",()->{QuangDriveAccessibilityService.prefs(this).edit().putBoolean("enabled",false).apply();enabled.setChecked(false);if(QuangDriveAccessibilityService.instance!=null)QuangDriveAccessibilityService.instance.enabledChanged(false);});
        TextView limits=new TextView(this);limits.setText("Khi điện thoại khóa, app chờ mở khóa; không tự vượt màn hình khóa. Mất phiên chỉ phát hiện khi Vietmap hiển thị giao diện hoặc phát thông báo nhận diện được. Chưa đảm bảo phát hiện đăng xuất âm thầm khi Vietmap bị ẩn. Âm thanh/GPS nền phải thử trên Samsung thật. Tối đa 3 lần đăng nhập/15 phút, cách nhau 2 phút; chỉ bật tự đăng nhập trên máy dùng lái xe.");body.addView(limits);
        ScrollView scroll=new ScrollView(this);scroll.addView(body);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{body.setPadding(24,24+insets.getSystemWindowInsetTop(),24,24+insets.getSystemWindowInsetBottom());return insets;});
        setContentView(scroll);
    }
    private void button(LinearLayout body,String text,Runnable action){Button b=new Button(this);b.setText(text);b.setOnClickListener(v->action.run());body.addView(b);}
    @Override protected void onResume(){super.onResume();handler.post(refresh);}
    @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}
