package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.servicelink.app.R;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.SessionManager;

/**
 * Welcome entry screen introducing ServiceLink and leading into Login or Registration.
 */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionManager sessionManager = new SessionManager(this);
        if (sessionManager.isLoggedIn()) {
            NavigationHelper.openDashboardForRole(this, sessionManager.getRole(), true);
            return;
        }

        setContentView(R.layout.activity_main);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        MaterialButton btnGetStarted = findViewById(R.id.btnGetStarted);
        MaterialButton btnCreateAccount = findViewById(R.id.btnCreateAccount);

        btnGetStarted.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, LoginActivity.class))
        );

        btnCreateAccount.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, RegisterActivity.class))
        );
    }
}
