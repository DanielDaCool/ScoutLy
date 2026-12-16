package com.example.mainapp.Screens;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.mainapp.R;
import com.example.mainapp.Screens.AdminScreens.AdminMainActivity;
import com.example.mainapp.Screens.AuthenticationScreens.LoginScreen;
import com.example.mainapp.TBAHelpers.EVENTS;
import com.example.mainapp.TBAHelpers.TBAApiManager;
import com.example.mainapp.Utils.DatabaseUtils.AppCache;
import com.example.mainapp.Utils.DatabaseUtils.DataHelper;
import com.example.mainapp.Utils.Game;
import com.example.mainapp.Utils.InternetUtils;
import com.example.mainapp.Utils.SharedPrefHelper;
import com.example.mainapp.Utils.TeamUtils.Team;
import com.example.mainapp.Utils.TeamUtils.TeamStats;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;

/**
 * The app's first screen. Loads teams, stats, and games from the internet,
 * then opens the Login screen or the main screen for the user's role.
 */
public class LoadingScreen extends AppCompatActivity {

    private ProgressBar progressBar;
    private TextView tvStatus, tvPercent, tvNoInternet;
    private Button btnRetry;
    private SharedPrefHelper prefs;
    private EVENTS districtToLoad;

    @Override
/**
 * Called when the activity starts. Sets up the loading screen and begins loading data.
 */
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_loading_screen);

        progressBar = findViewById(R.id.progressBar);
        tvStatus = findViewById(R.id.tvStatus);
        tvPercent = findViewById(R.id.tvPercent);
        tvNoInternet = findViewById(R.id.tvNoInternet);
        btnRetry = findViewById(R.id.btnRetry);
        prefs = SharedPrefHelper.getInstance(this);
        progressBar.setMax(100);


        districtToLoad = prefs.getCurrentDistrict();
        if (districtToLoad == null) {
            startActivity(new Intent(this, LoginScreen.class));
            finish();
            return;
        }


        btnRetry.setOnClickListener(v -> {
            if (!InternetUtils.isInternetConnected(this)) {
                tvStatus.setText("עדיין אין חיבור...");
                return;
            }
            tvNoInternet.setVisibility(View.GONE);
            btnRetry.setVisibility(View.GONE);
            progressBar.setVisibility(View.VISIBLE);
            tvPercent.setVisibility(View.VISIBLE);
            setProgress(0, "מאתחל...");
            loadStep1_TBATeams();
        });

        boolean hasInternet = InternetUtils.isInternetConnected(this);
        boolean hasLaunchedBefore = prefs.hasLaunchedBefore();

        if (!hasInternet && !hasLaunchedBefore) {
            showNoInternetState();
            return;
        }
        if (!hasInternet) {
            navigateNext();
            return;
        }

        setProgress(0, "מאתחל...");
        loadStep1_TBATeams();
    }

/**
 * Hides the loading spinner and shows the "no internet" screen with a retry button.
 */
    private void showNoInternetState() {
        progressBar.setVisibility(View.GONE);
        tvPercent.setVisibility(View.GONE);
        tvStatus.setText("אין חיבור לאינטרנט");
        tvNoInternet.setVisibility(View.VISIBLE);
        btnRetry.setVisibility(View.VISIBLE);
    }



/**
 * Loads the teams at the current event from The Blue Alliance API.
 */
    private void loadStep1_TBATeams() {
        setProgress(10, "טוען  מידע...");
        try {
            TBAApiManager.getInstance().getEventTeams(districtToLoad,
                    new TBAApiManager.TeamCallback() {
                        @Override
/**
 * Called when the teams load. Saves them to the cache and loads team stats.
 */
                        public void onSuccess(ArrayList<Team> teams) {
                            AppCache.getInstance().setTeamsAtEvent(teams.toArray(new Team[0]));
                            loadStep2_TeamStats();
                        }

                        @Override
/**
 * Called if loading teams fails. Skips to the next load step anyway.
 */
                        public void onError(Exception e) {
                            loadStep2_TeamStats();
                        }
                    }
            );
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

/**
 * Loads all teams' stats from the database and counts the total games played.
 */
    private void loadStep2_TeamStats() {
        setProgressWithoutText(30);
        DataHelper.getInstance().readAllTeamStats(new DataHelper.DataCallback<ArrayList<TeamStats>>() {
            @Override
/**
 * Called when all team stats load. Saves them and the total game count.
 */
            public void onSuccess(ArrayList<TeamStats> data) {
                AppCache.getInstance().setAllTeamStats(data);
                int totalGames = 0;
                for (TeamStats t : data)
                    if (t.getAllGames() != null) totalGames += t.getAllGames().size();
                AppCache.getInstance().setTotalGames(totalGames);
                loadStep3_TeamCount();
            }

            @Override
/**
 * Called if loading stats fails. Skips to the next load step anyway.
 */
            public void onFailure(String error) {
                loadStep3_TeamCount();
            }
        });
    }

/**
 * Counts how many teams exist and saves that count to the cache.
 */
    private void loadStep3_TeamCount() {
        setProgressWithoutText(50);
        DataHelper.getInstance().countTeams(count -> {
            AppCache.getInstance().setTeamCount(count);
            loadStep4_Games();
        });
    }

/**
 * Loads the current event's games from The Blue Alliance API.
 */
    private void loadStep4_Games() {
        setProgressWithoutText(65);
        TBAApiManager.getInstance().getEventGames(districtToLoad,
                new TBAApiManager.GameCallback() {
                    @Override
/**
 * Called when the games load. Saves them to the cache.
 */
                    public void onSuccess(ArrayList<Game> games) {
                        AppCache.getInstance().setGamesList(games);
                        loadStep5_IsraeliTeams();
                    }

                    @Override
/**
 * Called if loading games fails. Skips to the next load step anyway.
 */
                    public void onError(Exception e) {
                        loadStep5_IsraeliTeams();
                    }
                }
        );
    }

/**
 * Loads the list of Israeli teams from The Blue Alliance API.
 */
    private void loadStep5_IsraeliTeams() {
        setProgressWithoutText(80);
        TBAApiManager.getInstance().getIsraeliTeams(new TBAApiManager.TeamCallback() {
            @Override
/**
 * Called when Israeli teams load. Saves them and initializes team records.
 */
            public void onSuccess(ArrayList<Team> teams) {
                AppCache.getInstance().setIsraeliTeams(teams);
                loadStep6_InitTeams(teams);
            }

            @Override
/**
 * Called if loading Israeli teams fails. Does nothing here.
 */
            public void onError(Exception e) {

            }
        });
    }

/**
 * Creates a database record for each Israeli team that does not have one yet.
 */
    private void loadStep6_InitTeams(ArrayList<Team> teams) {
        setProgressWithoutText(90);
        for (Team t : teams) {
            DataHelper.getInstance().isTeamDataExists(t, exists -> {
                if (!exists) DataHelper.getInstance().createTeamStats(new TeamStats(t), null);
            });
        }
        setProgress(100, "מוכן! ✓");
        prefs.markHasLaunched();
        new Handler(Looper.getMainLooper()).postDelayed(() -> navigateNext(), 400);
    }

/**
 * Keeps the current status text but updates only the progress bar percent.
 */
    private void setProgressWithoutText(int percent) {
        setProgress(percent, tvStatus.getText().toString());
    }

/**
 * Updates the progress bar and shows the given percent and message on screen.
 */
    private void setProgress(int percent, String message) {
        runOnUiThread(() -> {
            progressBar.setProgress(percent);
            tvStatus.setText(message);
            tvPercent.setText(percent + "%");
        });
    }

/**
 * Opens the screen for the user's role: Login if not logged in, Admin or Scouter main screen otherwise.
 */
    private void navigateNext() {
        if (!prefs.isUserLoggedIn()) {
            startActivity(new Intent(this, LoginScreen.class));
            finish();
            return;
        }
        Intent intent = prefs.isAdmin()
                ? new Intent(this, AdminMainActivity.class)
                : new Intent(this, ScouterMainActivity.class);
        startActivity(intent);
        finish();
    }
}