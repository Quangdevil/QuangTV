package app.tvviewer.player;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

public final class QuangDriveActivity extends Activity {
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(24, 24, 24, 24);
        TextView explanation = new TextView(this);
        explanation.setText("Tiếp tục bài đã nghe khi Android Auto kết nối.");
        body.addView(explanation);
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
