package com.example.mainapp.Screens;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mainapp.Adapters.GameAdapter;
import com.example.mainapp.R;
import com.example.mainapp.Utils.DatabaseUtils.AppCache;
import com.example.mainapp.Utils.Game;
import com.example.mainapp.Utils.InternetUtils;
import com.example.mainapp.Utils.TeamUtils.TeamUtils;

import java.util.ArrayList;

/**
 * Shows a list of all games. Lets the user filter the list by team number.
 */
public class GamesListActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private GameAdapter gameAdapter;
    private EditText listFilter;
    private ArrayList<Game> gameList;
    private ArrayList<Game> filteredGameList;
    private Context context;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_games_list);

        if (!InternetUtils.checkConnection(this, this::finish)) return;

        init();

        setupRecyclerView();
        initGamesFromCache();

        listFilter.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
/**
 * Called when the user presses Done on the filter keyboard. Filters games
 * by the team number they typed, or restores the full list if empty.
 * @return true if the event was handled.
 */
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    String input = listFilter.getText().toString().trim();

                    if (input.isEmpty()) {
                        filteredGameList.clear();
                        filteredGameList.addAll(gameList);
                        gameAdapter.notifyDataSetChanged();
                        return true;
                    }

                    try {
                        int teamNumber = Integer.parseInt(input);
                        if (teamNumber < 0 || teamNumber > 10000) {
                            Toast.makeText(context, "מספר קבוצה לא חוקי", Toast.LENGTH_SHORT).show();
                            listFilter.setText("");
                        } else {
                            showFilteredGames(teamNumber);
                        }
                    } catch (NumberFormatException e) {
                        Toast.makeText(context, "תכניס מספר אמיתי", Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                return false;
            }
        });
    }

/**
 * Loads the cached games list into memory and shows it on screen.
 */
    private void initGamesFromCache(){
        gameList.clear();
        gameList.addAll(AppCache.getInstance().getGamesList());

        filteredGameList.clear();
        filteredGameList.addAll(gameList);

        gameAdapter.notifyDataSetChanged();
    }
/**
 * Shows only the games that include the given team number.
 */
    private void showFilteredGames(int teamNumber){
        filteredGameList.clear();
        for (Game game : gameList) {
            if (TeamUtils.containsTeam(game.getPlayingTeamsNumbers(), teamNumber)) {
                filteredGameList.add(game);
            }
        }
        gameAdapter.notifyDataSetChanged();
    }

/**
 * Finds the screen views and creates the list adapters.
 */
    private void init(){
        recyclerView = findViewById(R.id.gamesList);
        context = GamesListActivity.this;
        listFilter = findViewById(R.id.editTextTeamFilter);

        // FIXED: Create separate ArrayList instances
        gameList = new ArrayList<>();
        filteredGameList = new ArrayList<>();

        gameAdapter = new GameAdapter(filteredGameList);
    }

/**
 * Sets up what happens when a game is tapped, then attaches the adapter to the list.
 */
    private void setupRecyclerView() {
        gameAdapter.setOnItemClickListener(new GameAdapter.OnItemClickListener() {
            @Override
/**
 * Opens the GameDetail screen for the tapped game.
 */
            public void onItemClick(Game game, int position) {
                Intent intent = new Intent(context, GameDetailActivity.class);
                intent.putExtra("gameNumber", game.getGameNumber());
                intent.putExtra("redTeam1", game.getRedAlliance()[0].getTeamNumber());
                intent.putExtra("redTeam2", game.getRedAlliance()[1].getTeamNumber());
                intent.putExtra("redTeam3", game.getRedAlliance()[2].getTeamNumber());
                intent.putExtra("blueTeam1", game.getBlueAlliance()[0].getTeamNumber());
                intent.putExtra("blueTeam2", game.getBlueAlliance()[1].getTeamNumber());
                intent.putExtra("blueTeam3", game.getBlueAlliance()[2].getTeamNumber());
                startActivity(intent);
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(context));
        recyclerView.setAdapter(gameAdapter);
    }

}