package com.example.capstone2026;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Button;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class SignupActivity extends AppCompatActivity {
    private EditText email, password, confirm;
    private Button register;
    private boolean busy;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_signup);
        ProfileUi.applyInsets(findViewById(R.id.authRoot));
        email=findViewById(R.id.editSignupId); password=findViewById(R.id.editSignupPassword); confirm=findViewById(R.id.editSignupPasswordCheck); register=findViewById(R.id.btnRegister);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnBackLogin).setOnClickListener(v -> finish());
        findViewById(R.id.btnFindPassword).setOnClickListener(v -> startActivity(new Intent(this, AccountRecoveryActivity.class).putExtra("email", email.getText().toString().trim())));
        register.setOnClickListener(v -> register());
        confirm.setOnEditorActionListener((v, action, event) -> { if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) { register(); return true; } return false; });
    }
    private void register() {
        if (busy || !AuthUi.email(email)) return;
        String secret=password.getText().toString();
        if (secret.length()<6) { password.setError("비밀번호는 6자 이상 입력해 주세요."); password.requestFocus(); return; }
        if (!secret.equals(confirm.getText().toString())) { confirm.setError("비밀번호가 일치하지 않아요."); confirm.requestFocus(); return; }
        setBusy(true); AuthUi.status(this, "계정을 만들고 있어요…");
        FirebaseAuth auth=FirebaseAuth.getInstance();
        auth.createUserWithEmailAndPassword(email.getText().toString().trim(), secret).addOnCompleteListener(task -> {
            FirebaseUser user=task.isSuccessful() ? auth.getCurrentUser() : null;
            if (user==null) { if (!isDestroyed()) { setBusy(false); AuthUi.status(this, AuthUi.error(task.getException())); } return; }
            user.sendEmailVerification().addOnCompleteListener(sent -> {
                auth.signOut(); if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                new AlertDialog.Builder(this).setTitle(sent.isSuccessful() ? "인증 메일을 보냈어요" : "계정이 생성되었어요")
                    .setMessage(sent.isSuccessful() ? "메일함의 인증 링크를 누른 후 로그인해 주세요. 메일이 보이지 않으면 스팸함도 확인해 주세요." : "인증 메일을 보내지 못했어요. 로그인 화면에서 로그인하면 인증 메일을 다시 요청할 수 있어요.")
                    .setPositiveButton("로그인으로 이동", (d,w) -> { startActivity(new Intent(this, LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)); finish(); }).setCancelable(false).show();
            });
        });
    }
    private void setBusy(boolean value) { busy=value; register.setEnabled(!value); register.setText(value ? "가입 처리 중…" : "가입하고 인증 메일 받기"); email.setEnabled(!value); password.setEnabled(!value); confirm.setEnabled(!value); findViewById(R.id.btnFindPassword).setEnabled(!value); }
}
