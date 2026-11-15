package com.example.capstone2026;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Button;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class LoginActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private EditText email, password;
    private Button login;
    private SharedPreferences prefs;
    private boolean busy;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_login);
        ProfileUi.applyInsets(findViewById(R.id.authRoot));
        auth = FirebaseAuth.getInstance(); prefs = getSharedPreferences("CafeFitLogin", MODE_PRIVATE);
        email = findViewById(R.id.editId); password = findViewById(R.id.editPassword); login = findViewById(R.id.btnLogin);
        CheckBox auto = findViewById(R.id.cbAutoLogin); auto.setChecked(prefs.getBoolean("auto_login", false));
        FirebaseUser user = auth.getCurrentUser();
        if (auto.isChecked() && user != null && user.isEmailVerified()) { openMain(); return; }
        login.setOnClickListener(v -> signIn());
        password.setOnEditorActionListener((v, action, event) -> { if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) { signIn(); return true; } return false; });
        findViewById(R.id.btnSignup).setOnClickListener(v -> startActivity(new Intent(this, SignupActivity.class)));
        findViewById(R.id.tvFindAccount).setOnClickListener(v -> startActivity(new Intent(this, AccountRecoveryActivity.class).putExtra("email", email.getText().toString().trim())));
    }
    private void signIn() {
        if (busy || !AuthUi.email(email)) return;
        String secret = password.getText().toString();
        if (secret.isEmpty()) { password.setError("비밀번호를 입력해 주세요."); password.requestFocus(); return; }
        setBusy(true); AuthUi.status(this, "로그인하고 있어요…");
        auth.signInWithEmailAndPassword(email.getText().toString().trim(), secret).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) return;
            setBusy(false);
            if (!task.isSuccessful()) { AuthUi.status(this, AuthUi.error(task.getException())); return; }
            FirebaseUser user = auth.getCurrentUser();
            if (user != null && user.isEmailVerified()) {
                prefs.edit().putBoolean("auto_login", ((CheckBox)findViewById(R.id.cbAutoLogin)).isChecked()).apply(); openMain();
            } else if (user != null) {
                auth.signOut(); AuthUi.status(this, "이메일 인증이 필요해요. 메일함과 스팸함을 확인해 주세요.");
                new AlertDialog.Builder(this).setTitle("이메일 인증이 필요해요")
                    .setMessage("가입할 때 받은 인증 링크를 눌러 주세요. 메일이 없다면 다시 받을 수 있어요.")
                    .setNegativeButton("닫기", null).setPositiveButton("인증 메일 재전송", (d, w) -> {
                        setBusy(true);
                        auth.signInWithEmailAndPassword(email.getText().toString().trim(), secret).addOnCompleteListener(signIn -> {
                            FirebaseUser pending = signIn.isSuccessful() ? auth.getCurrentUser() : null;
                            if (pending == null) { auth.signOut(); if (!isDestroyed()) { setBusy(false); AuthUi.status(this, AuthUi.error(signIn.getException())); } return; }
                            pending.sendEmailVerification().addOnCompleteListener(sent -> {
                                auth.signOut(); if (isDestroyed() || isFinishing()) return;
                                setBusy(false); AuthUi.status(this, sent.isSuccessful() ? "인증 메일을 보냈어요. 메일함과 스팸함을 확인해 주세요." : AuthUi.error(sent.getException()));
                            });
                        });
                    }).show();
            }
        });
    }
    private void setBusy(boolean value) { busy=value; login.setEnabled(!value); login.setText(value ? "로그인 중…" : "로그인"); email.setEnabled(!value); password.setEnabled(!value); findViewById(R.id.btnSignup).setEnabled(!value); findViewById(R.id.tvFindAccount).setEnabled(!value); }
    private void openMain() { startActivity(new Intent(this, MainActivity.class)); finish(); }
}
