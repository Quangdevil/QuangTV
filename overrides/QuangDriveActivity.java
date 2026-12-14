package app.tvviewer.player;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;

/** Phone setup. Calibration is performed once while parked, against the user's actual VML version. */
public final class QuangDriveActivity extends Activity {
    private TextView state;
    private TextView summary;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){public void run(){state.setText(QuangDriveAccessibilityService.prefs(QuangDriveActivity.this).getString("status","Chưa thiết lập"));summary.setText(QuangDriveAccessibilityService.profileSummary(QuangDriveActivity.this));handler.postDelayed(this,1000);}};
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
        Switch media=new Switch(this);media.setText("Khôi phục phát QuangTV khi nối Android Auto");media.setChecked(getSharedPreferences("quangtv_car_resume",0).getBoolean("resume_on_connect",false));
        media.setOnCheckedChangeListener((v,on)->getSharedPreferences("quangtv_car_resume",0).edit().putBoolean("resume_on_connect",on).apply());body.addView(media);
        TextView mediaNote=new TextView(this);mediaNote.setText("Bật để phát lại nội dung đã chọn trong QuangTV qua quyền Trợ năng hiện có. App yêu cầu quyền phát âm thanh bình thường; việc chọn ô media vẫn do Android Auto quản lý.");body.addView(mediaNote);
        Switch returnCall=new Switch(this);returnCall.setText("Tự trở lại VML sau cuộc gọi bị gián đoạn");returnCall.setChecked(QuangDriveAccessibilityService.prefs(this).getBoolean("return_after_call",true));
        returnCall.setOnCheckedChangeListener((v,on)->QuangDriveAccessibilityService.prefs(this).edit().putBoolean("return_after_call",on).apply());body.addView(returnCall);
        Switch awake=new Switch(this);awake.setText("Giữ điện thoại thức trong phiên Android Auto");awake.setChecked(QuangDriveAccessibilityService.prefs(this).getBoolean("keep_awake",false));
        awake.setOnCheckedChangeListener((v,on)->QuangDriveAccessibilityService.prefs(this).edit().putBoolean("keep_awake",on).apply());body.addView(awake);
        TextView awakeNote=new TextView(this);awakeNote.setText("Tùy chọn này giữ màn hình điện thoại sáng khi đã mở khóa và nối xe. Để Vietmap ở phía trước trên điện thoại giúp nhận ra lúc bị đăng xuất; Google Maps vẫn dùng trên màn xe. Bấm nút nguồn khóa máy thì tự động hóa phải chờ mở khóa.");body.addView(awakeNote);
        state=new TextView(this);state.setMinHeight(180);body.addView(state);
        button(body,"1. Cấp quyền Trợ năng",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        button(body,"Cho phép thông báo",()->{if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},71);});
        button(body,"Cài đặt chạy nền của QuangTV",()->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))));
        summary=new TextView(this);body.addView(summary);
        TextView instructions=new TextView(this);instructions.setText("Học một lần khi xe đỗ: mở sẵn trang đăng nhập Vietmap, chọn Học đăng nhập, rồi dùng Chọn bước trên bảng nổi để chọn nút đăng nhập đã lưu. Khi đã vào trang chính, bấm Hoàn tất và lưu ngay trên bảng nổi. Không cần nhập nhãn màn hình.\nHọc cảnh báo tương tự: bắt đầu từ trang chính, chọn đúng các cài đặt mong muốn rồi trở về trang chính và bấm Hoàn tất và lưu. Cuối cùng bấm Chạy mode ngay để kiểm tra; lưu được bước chưa đồng nghĩa đã chạy thành công.");body.addView(instructions);
        button(body,"2. Học thao tác đăng nhập",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.startRecording("login");});
        button(body,"3. Học bộ cài đặt cảnh báo",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.startRecording("settings");});
        button(body,"Hủy lần học",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.discardRecording();});
        button(body,"Thử khôi phục bộ cài đặt (khi xe đỗ)",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.testSettings();});
        button(body,"Chạy mode ngay",()->{QuangDriveAccessibilityService s=service();if(s!=null)s.request(true);});
        button(body,"Sao chép chẩn đoán",()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Vietmap",QuangDriveAccessibilityService.diagnostic(this)));Toast.makeText(this,"Đã sao chép trạng thái, không chứa mật khẩu hoặc OTP",Toast.LENGTH_LONG).show();});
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
