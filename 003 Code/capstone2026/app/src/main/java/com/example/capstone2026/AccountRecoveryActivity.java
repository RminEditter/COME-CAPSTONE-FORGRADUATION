package com.example.capstone2026;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Button;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;

public class AccountRecoveryActivity extends AppCompatActivity {
    private boolean busy;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_account_recovery);
        ProfileUi.applyInsets(findViewById(R.id.authRoot));
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        EditText email=findViewById(R.id.recoveryEmail);
        if (state==null) email.setText(getIntent().getStringExtra("email"));
        TabLayout tabs=findViewById(R.id.recoveryTabs);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            public void onTabSelected(TabLayout.Tab tab) { showTab(tab.getPosition()); }
            public void onTabUnselected(TabLayout.Tab tab) { }
            public void onTabReselected(TabLayout.Tab tab) { }
        });
        int selected=state==null ? 0 : state.getInt("tab",0);
        tabs.selectTab(tabs.getTabAt(selected)); showTab(selected);
        Button send=findViewById(R.id.btnSendReset);
        send.setOnClickListener(v -> {
            if (busy || !AuthUi.email(email)) return;
            busy=true; send.setEnabled(false); send.setText("메일 전송 중…");
            FirebaseAuth.getInstance().sendPasswordResetEmail(email.getText().toString().trim()).addOnCompleteListener(task -> {
                if (isDestroyed() || isFinishing()) return;
                busy=false; send.setEnabled(true); send.setText("재설정 메일 보내기");
                if (((TabLayout)findViewById(R.id.recoveryTabs)).getSelectedTabPosition()==1)
                    AuthUi.status(this, task.isSuccessful() ? "입력한 이메일로 가입된 계정이 있다면 재설정 메일이 발송됩니다. 메일함과 스팸함을 확인해 주세요." : AuthUi.error(task.getException()));
            });
        });
        email.setOnEditorActionListener((v,action,event) -> { if (action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE) { send.performClick(); return true; } return false; });
    }
    private void showTab(int position) {
        ((TextView)findViewById(R.id.recoveryGuide)).setText(position==0 ? "CAFE FIT의 아이디는 가입한 이메일이에요.\n\n자주 사용하는 메일함에서 ‘CAFE FIT’ 또는 ‘이메일 주소 인증’ 메일을 검색해 보세요.\n\n현재 이름이나 전화번호로 가입 이메일을 조회하는 기능은 제공하지 않아요." : "가입한 이메일을 입력해 주세요.\n비밀번호를 새로 설정할 수 있는 링크를 보내드려요.");
        findViewById(R.id.resetForm).setVisibility(position==0 ? View.GONE : View.VISIBLE);
        findViewById(R.id.authStatus).setVisibility(View.GONE);
    }
    @Override protected void onSaveInstanceState(Bundle state) { state.putInt("tab", ((TabLayout)findViewById(R.id.recoveryTabs)).getSelectedTabPosition()); super.onSaveInstanceState(state); }
}
