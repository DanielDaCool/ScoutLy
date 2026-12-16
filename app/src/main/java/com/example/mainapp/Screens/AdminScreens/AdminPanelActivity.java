package com.example.mainapp.Screens.AdminScreens;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mainapp.Adapters.ScouterAdapter;
import com.example.mainapp.R;
import com.example.mainapp.Screens.AuthenticationScreens.LoginScreen;
import com.example.mainapp.TBAHelpers.EVENTS;
import com.example.mainapp.Utils.DatabaseUtils.AppCache;
import com.example.mainapp.Utils.DatabaseUtils.Assignment;
import com.example.mainapp.Utils.DatabaseUtils.DataHelper;
import com.example.mainapp.Utils.DatabaseUtils.User;
import com.example.mainapp.Utils.DatabaseUtils.UserRole;
import com.example.mainapp.Utils.InternetUtils;
import com.example.mainapp.Utils.SharedPrefHelper;
import com.example.mainapp.Utils.TeamUtils.TeamUtils;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Represents the AdminPanelActivity component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class AdminPanelActivity extends AppCompatActivity {

    private RecyclerView   rvScouters;
    private ScouterAdapter scouterAdapter;
    private ArrayList<User> scouterList = new ArrayList<>();
    private ProgressBar progressBar;
    private TextView    tvBack, tvEmpty;
    private Context     context;

    @Override
/**
 * Starts the admin authorization gate before showing any UI.
 * setContentView is delayed until admin status is confirmed against Firebase.
 * @param savedInstanceState the saved activity state.
 */
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        context = this;
        // Authorization gate: only a verified admin may reach the admin panel.
        // SharedPreferences is a UI hint only; the real check happens against Firebase.
        // The check is asynchronous, so we delay setContentView() until admin is confirmed.
        verifyAdminAndGate(new AdminGateCallback() {
            @Override public void onAdminConfirmed() {
                setContentView(R.layout.activity_admin_panel);
                init();
                tvBack.setOnClickListener(v -> finish());
            }

            @Override public void onAccessDenied() {
                finish();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Re-verify on resume so a returning user is still a verified admin.
        verifyAdminAndGate(new AdminGateCallback() {
            @Override public void onAdminConfirmed() {
                // Already showing; just refresh data.
                if (InternetUtils.checkConnection(AdminPanelActivity.this,
                        AdminPanelActivity.this::finish)) {
                    loadScouters();
                }
            }

            @Override public void onAccessDenied() {
                finish();
            }
        });
    }

/**
 * Loads all non-admin scouters from Firebase and populates the RecyclerView.
 * Also loads pending assignment counts for each scouter.
 */
    private void loadScouters() {
        progressBar.setVisibility(View.VISIBLE);
        DataHelper.getInstance().getAllUsers(new DataHelper.DataCallback<ArrayList<User>>() {
            @Override public void onSuccess(ArrayList<User> users) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    scouterList.clear();
                    for (User u : users) if (!u.isAdmin()) scouterList.add(u);
                    scouterAdapter.updateData(scouterList);
                    tvEmpty.setVisibility(scouterList.isEmpty() ? View.VISIBLE : View.GONE);
                    loadPendingCounts();
                });
            }
            @Override public void onFailure(String error) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(context, "שגיאה בטעינת משתמשים", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }


/**
 * Loads the count of pending assignments for each scouter across all districts.
 * Updates the adapter with the counts once every district has been checked.
 */
    private void loadPendingCounts() {
        EVENTS[] districts = EVENTS.values();
        for (User scouter : scouterList) {
            AtomicInteger total   = new AtomicInteger(0);
            AtomicInteger checked = new AtomicInteger(0);
            for (EVENTS district : districts) {
                DataHelper.getInstance().getPendingAssignments(
                        scouter.getUserId(), district,
                        new DataHelper.DataCallback<ArrayList<Assignment>>() {
                            @Override public void onSuccess(ArrayList<Assignment> list) {
                                total.addAndGet(list.size());
                                if (checked.incrementAndGet() == districts.length)
                                    runOnUiThread(() -> scouterAdapter.setPendingCount(
                                            scouter.getUserId(), total.get()));
                            }
                            @Override public void onFailure(String error) {
                                if (checked.incrementAndGet() == districts.length)
                                    runOnUiThread(() -> scouterAdapter.setPendingCount(
                                            scouter.getUserId(), total.get()));
                            }
                        }
                );
            }
        }
    }

/**
 * Shows a dialog for assigning a game/team to a scouter.
 * Validates input and checks the team competes at the selected event before saving.
 * @param scouter the scouter to assign the task to.
 */
    private void showAssignDialog(User scouter) {
        View     dialogView = getLayoutInflater().inflate(R.layout.dialog_assign, null);
        EditText etGame     = dialogView.findViewById(R.id.etAssignGame);
        EditText etTeam     = dialogView.findViewById(R.id.etAssignTeam);
        Spinner  spDistrict = dialogView.findViewById(R.id.spDistrict);

        EVENTS[] events     = EVENTS.values();
        String[] eventNames = new String[events.length];
        for (int i = 0; i < events.length; i++) eventNames[i] = events[i].toString();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                context, android.R.layout.simple_spinner_item, eventNames);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spDistrict.setAdapter(adapter);

        new AlertDialog.Builder(context, R.style.DarkAlertDialog)
                .setTitle("הקצה משימה ל-" + scouter.getFullName())
                .setView(dialogView)
                .setPositiveButton("הקצה", (dialog, which) -> {
                    String gameStr = etGame.getText().toString().trim();
                    String teamStr = etTeam.getText().toString().trim();
                    if (gameStr.isEmpty() || teamStr.isEmpty()) {
                        Toast.makeText(context, "אנא מלא את כל השדות", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        int    gameNumber     = Integer.parseInt(gameStr);
                        int    teamNumber     = Integer.parseInt(teamStr);
                        EVENTS chosenDistrict = events[spDistrict.getSelectedItemPosition()];

                        if (!TeamUtils.containsTeam(AppCache.getInstance().getTeamsAtEvent(), teamNumber)) {
                            Toast.makeText(context, "הכנס קבוצה שמתחרה בתחרות", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        saveAssignment(scouter, new Assignment(gameNumber, teamNumber), chosenDistrict);
                    } catch (NumberFormatException e) {
                        Toast.makeText(context, "הכנס מספרים בלבד", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

/**
 * Saves an assignment for a scouter under the selected district.
 * @param scouter the scouter receiving the assignment
 * @param assignment the assignment to save
 * @param district the event district
 */
    private void saveAssignment(User scouter, Assignment assignment, EVENTS district) {
        DataHelper.getInstance().saveAssignment(scouter.getUserId(), district, assignment,
                new DataHelper.DatabaseCallback() {
                    @Override public void onSuccess(String id) {
                        runOnUiThread(() -> {
                            Toast.makeText(context,
                                    "משימה הוקצתה ל-" + scouter.getFullName() + " | " + district,
                                    Toast.LENGTH_SHORT).show();
                            loadPendingCounts(); // refresh counts
                        });
                    }
                    @Override public void onFailure(String error) {
                        runOnUiThread(() ->
                                Toast.makeText(context, "שגיאה: " + error, Toast.LENGTH_SHORT).show());
                    }
                }
        );
    }

/**
 * Initializes the admin panel views: RecyclerView, adapter, and click listener.
 */
    private void init() {
        tvBack      = findViewById(R.id.tvBackBtn);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty     = findViewById(R.id.tvEmpty);
        rvScouters  = findViewById(R.id.rvScouters);
        rvScouters.setLayoutManager(new LinearLayoutManager(context));
        scouterAdapter = new ScouterAdapter(scouterList);
        rvScouters.setAdapter(scouterAdapter);
        scouterAdapter.setOnScouterClickListener(scouter -> showAssignDialog(scouter));
    }

    /**
     * Verifies admin status against Firebase (users/{uid}/role) before allowing access to
     * the admin panel. SharedPreferences.isAdmin() is treated as a UI hint only and is NOT
     * sufficient for authorization.
     * @param callback invoked with onAdminConfirmed() when the caller is a verified admin,
     *                 or onAccessDenied() otherwise (caller should finish the activity).
     */
    private void verifyAdminAndGate(final AdminGateCallback callback) {
        String uid = DataHelper.getInstance().getCurrentUserId();
        if (uid == null || uid.isEmpty()) {
            // No authenticated user — cannot be an admin. Send to login.
            startActivity(new Intent(this, LoginScreen.class));
            callback.onAccessDenied();
            return;
        }
        // Quick client-side hint: if prefs say not admin, don't even hit the network.
        if (!SharedPrefHelper.getInstance(this).isAdmin()) {
            startActivity(new Intent(this, LoginScreen.class));
            callback.onAccessDenied();
            return;
        }
        // Server-side verification: read the user's role from Firebase Realtime Database.
        // NOTE: getUser() invokes its callback on a background thread, so all UI work here
        // is dispatched back to the main thread via runOnUiThread().
        DataHelper.getInstance().getUser(uid, new DataHelper.DataCallback<User>() {
            @Override
            public void onSuccess(User user) {
                runOnUiThread(() -> {
                    boolean isServerAdmin = user != null && user.getRole() == UserRole.ADMIN;
                    if (!isServerAdmin) {
                        Toast.makeText(AdminPanelActivity.this,
                                "אין הרשאת מנהל", Toast.LENGTH_SHORT).show();
                        startActivity(new Intent(AdminPanelActivity.this, LoginScreen.class));
                        callback.onAccessDenied();
                    } else {
                        callback.onAdminConfirmed();
                    }
                });
            }

            @Override
            public void onFailure(String error) {
                // Cannot verify admin status server-side — fail closed, do not show admin UI.
                runOnUiThread(() -> {
                    Toast.makeText(AdminPanelActivity.this,
                            "לא ניתן לאמת הרשאות מנהל", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(AdminPanelActivity.this, LoginScreen.class));
                    callback.onAccessDenied();
                });
            }
        });
    }

    /**
     * Simple callback for the admin authorization gate.
     */
    private interface AdminGateCallback {
        void onAdminConfirmed();
        void onAccessDenied();
    }
}