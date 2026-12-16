package com.example.mainapp.Screens.AuthenticationScreens;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.mainapp.R;
import com.example.mainapp.Utils.DatabaseUtils.DataHelper;
import com.example.mainapp.Utils.DatabaseUtils.User;
import com.example.mainapp.Utils.InternetUtils;

/**
 * Represents the SignupScreen component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class SignupScreen extends AppCompatActivity {

    private EditText etFullName, etEmail, etPassword, etConfirmPassword;
    private Button btnSignup;
    private TextView tvLoginLink;
    private Context context;

    @Override
/**
 * Sets up the signup UI, field validation, and the signup button click handler.
 * @param savedInstanceState the saved activity state.
 */
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup_screen);

        init();

        btnSignup.setOnClickListener(v -> {
            String fullName       = etFullName.getText().toString().trim();
            String email          = etEmail.getText().toString().trim();
            String password       = etPassword.getText().toString().trim();
            String confirmPassword = etConfirmPassword.getText().toString().trim();

            if (fullName.isEmpty() || email.isEmpty() ||
                    password.isEmpty() || confirmPassword.isEmpty()) {
                Toast.makeText(context, "אנא מלא את כל השדות", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etEmail.setError("אימייל לא תקין");
                etEmail.requestFocus();
                return;
            }

            if (password.length() < 8) {
                Toast.makeText(context, "הסיסמא חייבת להכיל לפחות 8 תווים", Toast.LENGTH_SHORT).show();
                return;
            }

            boolean hasDigit   = false;
            boolean hasLetter  = false;
            for (int i = 0; i < password.length(); i++) {
                char c = password.charAt(i);
                if (Character.isDigit(c))   hasDigit = true;
                if (Character.isLetter(c))  hasLetter = true;
            }
            if (!hasDigit || !hasLetter) {
                Toast.makeText(context, "הסיסמא חייבת להכיל ספרה ואות לפחות", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!password.equals(confirmPassword)) {
                Toast.makeText(context, "הסיסמאות אינן תואמות", Toast.LENGTH_SHORT).show();
                etConfirmPassword.setError("הסיסמאות אינן תואמות");
                return;
            }

            if (!InternetUtils.isInternetConnected(context)) {
                Toast.makeText(context, "אין חיבור לאינטרנט", Toast.LENGTH_LONG).show();
                return;
            }

            btnSignup.setEnabled(false);

            DataHelper.getInstance().registerUser(fullName, email, password, new DataHelper.DataCallback<User>() {
                @Override
                public void onSuccess(User user) {
                    runOnUiThread(() -> {
                        Toast.makeText(context,
                                "נרשמת בהצלחה! ברוך הבא " + user.getFullName(),
                                Toast.LENGTH_LONG).show();
                        finish();
                    });
                }

                @Override
                public void onFailure(String error) {
                    runOnUiThread(() -> {
                        btnSignup.setEnabled(true);
                        if (error != null && error.contains("email address is already in use")) {
                            Toast.makeText(context, "אימייל זה כבר רשום במערכת", Toast.LENGTH_LONG).show();
                            etEmail.setError("אימייל כבר קיים");
                            etEmail.requestFocus();
                        } else {
                            Toast.makeText(context, "שגיאה: " + error, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            });
        });

        tvLoginLink.setOnClickListener(v -> finish());
    }

/**
 * Initializes all signup form views (fields, buttons, links).
 */
    private void init() {
        etFullName       = findViewById(R.id.etFullName);
        etEmail          = findViewById(R.id.etEmail);
        etPassword       = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnSignup        = findViewById(R.id.btnSignup);
        tvLoginLink      = findViewById(R.id.tvLoginLink);
        context          = SignupScreen.this;
    }
}