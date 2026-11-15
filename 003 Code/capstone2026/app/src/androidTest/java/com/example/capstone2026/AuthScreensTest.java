package com.example.capstone2026;

import android.view.View;
import android.widget.EditText;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.tabs.TabLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Validation tests never create accounts or send email. */
@RunWith(AndroidJUnit4.class)
public class AuthScreensTest {
    @Test public void signupRejectsMismatchedPasswords() {
        try (ActivityScenario<SignupActivity> scenario = ActivityScenario.launch(SignupActivity.class)) {
            scenario.onActivity(a -> {
                ((EditText)a.findViewById(R.id.editSignupId)).setText("test@example.com");
                ((EditText)a.findViewById(R.id.editSignupPassword)).setText("abcdef");
                EditText confirm = a.findViewById(R.id.editSignupPasswordCheck);
                confirm.setText("different");
                a.findViewById(R.id.btnRegister).performClick();
                assertNotNull(confirm.getError());
                assertTrue(a.findViewById(R.id.btnRegister).isEnabled());
            });
        }
    }
    @Test public void recoveryTabsValidateEmailAndSurviveRecreation() {
        try (ActivityScenario<AccountRecoveryActivity> scenario = ActivityScenario.launch(AccountRecoveryActivity.class)) {
            scenario.onActivity(a -> {
                assertEquals(View.GONE, a.findViewById(R.id.resetForm).getVisibility());
                TabLayout tabs = a.findViewById(R.id.recoveryTabs);
                tabs.selectTab(tabs.getTabAt(1));
                assertEquals(View.VISIBLE, a.findViewById(R.id.resetForm).getVisibility());
                EditText email = a.findViewById(R.id.recoveryEmail);
                email.setText("invalid");
                a.findViewById(R.id.btnSendReset).performClick();
                assertNotNull(email.getError());
            });
            scenario.recreate();
            scenario.onActivity(a -> {
                assertEquals(1, ((TabLayout)a.findViewById(R.id.recoveryTabs)).getSelectedTabPosition());
                assertEquals(View.VISIBLE, a.findViewById(R.id.resetForm).getVisibility());
            });
        }
    }
}
