package com.example.capstone2026;

import android.widget.EditText;
import android.widget.TextView;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;

final class AuthUi {
    static boolean email(EditText input) {
        if (android.util.Patterns.EMAIL_ADDRESS.matcher(input.getText().toString().trim()).matches()) return true;
        input.setError("올바른 이메일 주소를 입력해 주세요."); input.requestFocus(); return false;
    }
    static void status(AppCompatActivity activity, String message) {
        TextView view = activity.findViewById(R.id.authStatus);
        view.setText(message); view.setVisibility(View.VISIBLE);
    }
    static String error(Exception error) {
        if (error instanceof FirebaseNetworkException) return "인터넷 연결을 확인하고 다시 시도해 주세요.";
        if (error instanceof FirebaseTooManyRequestsException) return "요청이 많아 잠시 제한되었어요. 잠시 후 다시 시도해 주세요.";
        return "요청을 완료하지 못했어요. 입력 내용을 확인하고 다시 시도해 주세요.";
    }
}
