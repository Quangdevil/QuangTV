package app.tvviewer.player;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public final class QuangDriveActivity extends Activity {
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(24, 24, 24, 24);
        TextView explanation = new TextView(this);
        explanation.setText("Mở Vietmap Live và đăng nhập trực tiếp trong ứng dụng Vietmap.");
        body.addView(explanation);
        Button vietmap = new Button(this);
        vietmap.setText("Mở Vietmap Live");
        vietmap.setOnClickListener(v -> {
            Intent launch = getPackageManager().getLaunchIntentForPackage("vn.vietmap.live");
            if (launch == null) Toast.makeText(this, "Chưa cài Vietmap Live", Toast.LENGTH_SHORT).show();
            else startActivity(launch);
        });
        body.addView(vietmap);
        android.content.SharedPreferences prefs = getSharedPreferences("quangtv_car_resume", 0);
        Switch resume = new Switch(this);
        resume.setText("Khôi phục phát QuangTV khi nối Android Auto");
        resume.setChecked(prefs.getBoolean("resume_on_connect", false));
        resume.setOnCheckedChangeListener((v, enabled) -> prefs.edit().putBoolean("resume_on_connect", enabled).apply());
        body.addView(resume);
        Button access = new Button(this);
        access.setText("Quyền Trợ năng cho khôi phục phát");
        access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        body.addView(access);
        body.setOnApplyWindowInsetsListener((v, insets) -> {
            body.setPadding(24, 24 + insets.getSystemWindowInsetTop(), 24, 24 + insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(body);
    }
}
